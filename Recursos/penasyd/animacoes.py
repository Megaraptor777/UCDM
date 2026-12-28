"""
As animações do Penasyd. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do
Blockbench 5: ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente e leva para a frente o que pende;
y+ vira para a esquerda dele; z+ tomba para a esquerda dele.

Nem braços nem pernas são animados ângulo por ângulo. Cada mão tem um alvo (para fora, altura, z), nas medidas do modelo parado e
preso ao tórax, e cada pé um alvo no chão; as juntas são resolvidas até eles (cinemática inversa). As mãos fazem arcos no espaço,
o tronco gira levando os braços e os pés não escorregam. `andar` e `correr` são tocados pela distância percorrida (PASSADA, em
unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e habilidades são os do PenasydEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import M as MEDIDAS, ossos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
MAOS = ("1_e", "1_d", "2_e", "2_d"); PES = ("_e", "_d")
AP, DUR_P, AG, DUR_G = 8.0, .62, 14.0, .36       # meia passada (unidades) e fração da volta com o pé no chão
PASSADA = dict(andar=2 * AP / DUR_P, correr=2 * AG / DUR_G)
BRACOS = tuple(p + k for k in MAOS for p in ("braco", "antebraco", "mao", "dedos", "pontas", "polegar")) + ("ombro_e", "ombro_d")


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def linha(t, *ks):
    """Valor em t passando pelos pares (tempo, valor), com partida e chegada macias em cada trecho."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def curva(t, *ks):
    """Como `linha`, mas sem parar em cada ponto (Catmull-Rom); aceita também pontos no espaço."""
    ks = [(a, np.array(v, float)) for a, v in ks]
    if t <= ks[0][0]: return ks[0][1]
    if t >= ks[-1][0]: return ks[-1][1]
    i = max(k for k in range(len(ks)) if ks[k][0] <= t); a, b = ks[i], ks[i + 1]; d = b[0] - a[0]; u = (t - a[0]) / d
    m = lambda k: 0 if k in (0, len(ks) - 1) else (ks[k + 1][1] - ks[k - 1][1]) / (ks[k + 1][0] - ks[k - 1][0])
    return a[1] * (2 * u ** 3 - 3 * u * u + 1) + m(i) * d * (u ** 3 - 2 * u * u + u) + b[1] * (3 * u * u - 2 * u ** 3) + m(i + 1) * d * (u ** 3 - u * u)
def onda(f, atraso=0.0): return math.sin(2 * math.pi * f - atraso)
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def treme(t, f=4.7, d=0.0): return math.sin(2 * math.pi * f * t + d) * .7 + math.sin(2 * math.pi * f * 1.63 * t + 1.3 + d) * .3

def uni(v): return v / np.linalg.norm(v)
def eixo(v, g):
    """Giro de `g` graus em volta de `v`."""
    x, y, z = uni(v); a = math.radians(g); K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + math.sin(a) * K + (1 - math.cos(a)) * K @ K
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def menor(a, b):
    """O menor giro que leva a direção `a` até `b`."""
    a, b = uni(a), uni(b); v = np.cross(a, b); s = np.linalg.norm(v)
    return np.eye(3) if s < 1e-6 else eixo(v, math.degrees(math.atan2(s, a @ b)))
def entre(A, B, w):
    """Do giro `A` ao giro `B`, w de 0 a 1."""
    D = A.T @ B; c = max(-1, min(1, (np.trace(D) - 1) / 2)); g = math.degrees(math.acos(c))
    if w <= 0 or g < .01: return A
    v = np.array([D[2, 1] - D[1, 2], D[0, 2] - D[2, 0], D[1, 0] - D[0, 1]])
    return B if np.linalg.norm(v) < 1e-6 and w >= .5 else A if np.linalg.norm(v) < 1e-6 else A @ eixo(v, g * w)
def dobra(p, alvo, a, b, cot):
    """Duas peças em corrente (`a`, `b`, como estão paradas) de `p` até `alvo`, com a junta do meio para o lado `cot`: os dois giros."""
    la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - p; D = min(max(np.linalg.norm(d), abs(la - lb) + 1.0), (la + lb) * .992); u = uni(d); e = uni(cot - u * (cot @ u))
    x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-6, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n, n2 = np.cross(a, b), np.cross(a2, b2)
    return quadro(a2, n2) @ quadro(a, n).T, quadro(b2, n2) @ quadro(b, n).T


# a mão parada: para onde apontam os dedos, a palma e o eixo de fechar (o lado direito é o espelho)
MAO = {}
for _k in MAOS:
    _m = MEDIDAS["mao" + _k[0]]; _s = -1 if _k.endswith("e") else 1; _R = rot(*(_m["d"]["r"] if _s > 0 else _m["r"]))
    MAO[_k] = dict(s=_s, dedos=-_R[:, 1], palma=-_s * _R[:, 0], z=_R[:, 2], y=_R[:, 1], repouso=np.array([_s, 1, 1]) * PIVO["mao" + _k])


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `alvo`: onde fica cada mão; `pes`: desvio de cada pé; `escala`: osso -> tamanho."""
    def __init__(self):
        super().__init__(); self.pes = {k: [0.0, 0.0, 0.0, 0.0] for k in PES}; self.escala = {}; self.volta = 0.0
        self.alvo = {k: MAO[k]["repouso"].copy() for k in MAOS}; self.chao = {}; self.vira = {}; self.cotovelo = {k: 0.0 for k in MAOS}; self.punho = {k: [0.0, 0.0, 0.0] for k in MAOS}; self.fecha = {k: 0.0 for k in MAOS}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def pe(self, qual, dx=0, dy=0, dz=0, giro=0):
        for i, a in enumerate((dx, dy, dz, giro)): self.pes[qual][i] += a
        return self
    def coluna(self, cintura=0, torax=0, p1=0, p2=0, cabeca=0, y=0, z=0):
        """Inclina o tronco de baixo para cima; `y`/`z` são repartidos entre todos."""
        for o, x, w in (("cintura", cintura, .25), ("torax", torax, .3), ("pescoco_1", p1, .1), ("pescoco_2", p2, .1), ("pescoco_3", p2, .05), ("cabeca", cabeca, .2)): self.soma(o, x, y * w, z * w)
        return self
    def cauda(self, f, base=0, amp=1.6, lado=3.5, ponta=1.0, y=0):
        """Uma onda que corre da raiz à clava; `base` negativo ergue, `y` encurva toda para o lado."""
        for i in range(10): self.soma(f"cauda{i}", base * (1.6, 1.3, 1, .9, .8, .7, .6, .6, .5, .5)[i] / 4 + amp * onda(f * 2, .55 * i) * (.5 + .08 * i * ponta), y / 10 + lado * onda(f, .5 * i) * (.35 + .11 * i * ponta))
        return self
    def mao(self, k, alvo, w=1.0):
        """Leva a mão `k` até `alvo` = (para fora, altura, z), nas medidas do modelo parado."""
        self.alvo[k] = self.alvo[k] * (1 - w) + np.array(alvo, float) * w; return self
    def move(self, k, x=0, y=0, z=0): self.alvo[k] = self.alvo[k] + np.array([x, y, z], float); return self
    def aponta(self, k, dedos, palma, w=1.0, mundo=False): self.vira[k] = (np.array(dedos, float), np.array(palma, float), w, mundo); return self
    def apoia(self, k, ponto, w): self.chao[k] = (np.array(ponto, float), w); return self      # mão num ponto do mundo, não do tórax

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3)
        return A @ rot(*v[:3]), V + A @ (PIVO[osso] - base + v[3:])
    def _soma(self, osso, R): self.soma(osso, *euler(R))

    def resolve_bracos(self):
        T, VT = self.mundo("torax")
        for k in MAOS:
            m = MAO[k]; s = m["s"]; br, an, ma = "braco" + k, "antebraco" + k, "mao" + k; E, V = self.mundo(PAI[br]); p = V + E @ (PIVO[br] - PIVO[PAI[br]])
            alvo = VT + T @ (self.alvo[k] * (s, 1, 1) - PIVO["torax"])
            if k in self.chao: q, w = self.chao[k]; alvo = alvo * (1 - w) + q * (s, 1, 1) * w
            a, b = PIVO[an] - PIVO[br], PIVO[ma] - PIVO[an]; r = a + b; cot = menor(T @ r, alvo - p) @ T @ (a - r * (a @ r) / (r @ r))
            if self.cotovelo[k]: cot = eixo(alvo - p, self.cotovelo[k] * s) @ cot      # + ergue o cotovelo para fora
            R1, R2 = dobra(p, alvo, a, b, cot); self._soma(br, E.T @ R1); self._soma(an, R1.T @ R2)
            x, y, z = self.punho[k]; H = R2 @ eixo(m["z"], -s * x) @ eixo(m["palma"], s * y) @ eixo(m["y"], -s * z)
            if k in self.vira:
                d, f, w, mundo = self.vira[k]; B = np.eye(3) if mundo else T; H = entre(H, B @ quadro(d * (s, 1, 1), f * (s, 1, 1)) @ quadro(m["dedos"], m["palma"]).T, w)
            self._soma(ma, R2.T @ H); c = self.fecha[k]
            self._soma("dedos" + k, eixo(m["z"], -s * c)); self._soma("pontas" + k, eixo(m["z"], -s * c * .8)); self._soma("polegar" + k, eixo(m["y"], s * c * .7))
        return self

    def resolve_pernas(self):
        G = rot(0, self.volta, 0)
        for l in PES:
            cx, pn, cn, pe = ("coxa" + l, "perna" + l, "canela" + l, "pe" + l); dx, dy, dz, giro = self.pes[l]; F = G @ rot(giro, 0, 0)
            B, V = self.mundo("bacia"); q = V + B @ (PIVO[cx] - PIVO["bacia"]); alvo = G @ (PIVO[pe] + (dx, 0, dz)) + (0, dy, 0); c = PIVO[pe] - PIVO[cn]
            a, b = PIVO[pn] - PIVO[cx], PIVO[cn] - PIVO[pn]; alcance = (np.linalg.norm(a) + np.linalg.norm(b)) * .985; g = .55 * min(0, giro) + .35 * max(0, giro)
            for _ in range(14):      # se o joelho não alcança, a canela se endireita na direção dele
                C = G @ rot(g, 0, 0); j = alvo - C @ c
                if np.linalg.norm(j - q) <= alcance: break
                g += 2.5 if (rot(g + 1, 0, 0) @ -c - (rot(g, 0, 0) @ -c)) @ (G.T @ (q - j)) > 0 else -2.5
            r = a + b; cot = G @ (a - r * (a @ r) / (r @ r)); cot = menor(G @ r, j - q) @ cot
            R1, R2 = dobra(q, j, a, b, cot); self._soma(cx, B.T @ R1); self._soma(pn, R1.T @ R2); self._soma(cn, R2.T @ C); self._soma(pe, C.T @ F)
            if giro < 0 and dy < 4: self.soma("artelhos" + l, -giro * .85 * (1 - dy / 4))
        return self


def base(t, f=None, r=1.0):
    """Respiração e um leve balanço em tudo: o corpo de onde as outras poses partem."""
    f = t / 4 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f * 2, a)
    p.soma("corpo", .4 * o(.4), 0, r * .9 * onda(f), r * .5 * onda(f, .2), .35 * o(.5), 0); p.coluna(.9 * o(.4), 1.5 * o(), 1.2 * o(1), 1.0 * o(1.5), -2 * o(1.1), r * 6 * onda(f, 1.1), r * 3 * onda(f, 2)); p.soma("mandibula", -2 - 2.5 * o(1.4))
    for k, d in zip(MAOS, (0, .8, 1.9, 2.7)): p.move(k, .9 * o(.6 + d), .8 * o(.2 + d), 1.1 * o(1.1 + d)); p.punho[k][0] += 5 * o(1.5 + d); p.fecha[k] += r * 7 * onda(f, 1 + d) + 3 * o(2 + d)
    return p.cauda(f, 0, 1.2 * r, 3.2 * r)


# =================================================== parado e andando ===================================================
def parada(t):
    p = base(t); s = linha(t, (1.9, 0), (2.25, 1), (2.9, 1), (3.35, 0))
    # de tempos em tempos vira a cabeça e estala os dedos das mãos de cima
    p.soma("cabeca", 0, 9 * s, 13 * s); p.soma("mandibula", -7 * morro(t, 2.2, 3.0))
    for k, d in (("1_e", 0), ("1_d", .12)):
        for j in range(3): p.fecha[k] += 26 * morro(t, 2.2 + d + .18 * j, 2.44 + d + .18 * j)
    return p


def ciclo(p, k, f, meia, chao, ergue, centro, bico):
    """Um pé na volta `f`: no chão vai para trás na velocidade do corpo, soltando o calcanhar; no ar volta para a frente em arco."""
    f %= 1
    if f < chao: u = f / chao; p.pe(k, 0, .088 * bico * max(0, u - .62) / .38, centro - meia + 2 * meia * u, -bico * .55 * max(0, (u - .62) / .38) ** 1.4 + 9 * max(0, 1 - u * 6)); return
    u = (f - chao) / (1 - chao); h = math.sin(math.pi * u ** .8); v = 2 * meia / chao * (1 - chao); a, b = centro + meia, centro - meia
    z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(k, 0, ergue * h + .088 * bico * (1 - u) ** 2, z, curva(u, (0, -bico * .55), (.3, -bico), (.68, -bico * .25), (.88, 14), (1, 9)))


def andar(t):
    f = t / 1.5; p = base(t, f, .45)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AP, DUR_P, 4.6, 1.2, 46)
    p.soma("corpo", 0, 0, 0, 1.0 * onda(f, -1.2), -1.7 + .9 * onda(2 * f, .5), 0); p.soma("bacia", 0, 6 * onda(f, 1.75), 2.5 * onda(f, -1.2))
    p.coluna(-3 + 1.4 * onda(2 * f, 1.2), -3 + 1.6 * onda(2 * f, 1.7), 1.5 * onda(2 * f, 2.2), 0, 5 - 3 * onda(2 * f, 2.3), 0, 0); p.soma("torax", 0, -8 * onda(f, 1.75)); p.soma("cabeca", 0, 6 * onda(f, 1.75))
    for k, s, d in (("1_e", 1, 0), ("1_d", -1, 0), ("2_e", -1, .5), ("2_d", 1, .5)): o = s * onda(f, 1.75 + d); p.move(k, 0, 2.5 * abs(o), 8 * o); p.punho[k][0] += 12 * s * onda(f, 2.5 + d)
    return p.cauda(f, -5, 1, 5)


def correr(t):
    """Corrida de caça: tronco deitado, cabeça firme no alvo, garras para trás e a cauda de contrapeso."""
    f = t / 1.0; p = Pose()
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AG, DUR_G, 11.5, 1.0, 78)
    b = onda(2 * f, .9)
    p.soma("corpo", 1.5 * onda(2 * f, 1.6), 0, 0, 0, -3.6 + 2.1 * b, 0); p.soma("bacia", 0, 11 * onda(f, 1.2), 3 * onda(f, -1)); p.coluna(-10 + 2 * onda(2 * f, 1.8), -12 + 2.5 * onda(2 * f, 2.2), 1 + 2 * onda(2 * f, 2.6), 4, 15 - 5 * onda(2 * f, 2.3), 0, 0)
    p.soma("torax", 0, -15 * onda(f, 1.2)); p.soma("cabeca", 0, 9 * onda(f, 1.2)); p.soma("mandibula", -10 - 4 * onda(2 * f, 3))
    for k, s, r in (("1_e", 1, (27, 42, 6)), ("1_d", -1, (27, 42, 6)), ("2_e", -1, (17, 36, -9)), ("2_d", 1, (17, 36, -9))):
        o = s * onda(f, 1.2 + (.4 if k[0] == "2" else 0)); w = 15 if k[0] == "1" else 10; p.mao(k, (r[0] - 3 * o, r[1] + 5 * max(0, -o) + 1.5 * b, r[2] + w * o)); p.cotovelo[k] += 14; p.punho[k][0] += 14 * s * onda(f, 2.1) - 6; p.fecha[k] += 10 + 14 * s * onda(f, 2.4)
    return p.cauda(f, -30, 1.8, 5)


# ======================================================== golpes ========================================================
def garra(t):
    """As duas garras da esquerda, uma atrás da outra, de fora e do alto para dentro; a primeira acerta em 0,35 s."""
    p = Pose(); K = lambda *v: float(curva(t, (0, 0), (.20, v[0]), (.35, v[1]), (.46, v[2]), (.63, v[3]), (.90, 0)))
    p.soma("cintura", K(4, -8, -10, -3), K(16, -15, -20, -7)); p.soma("torax", K(6, -10, -11, -3), K(26, -24, -32, -11), K(6, -7, -9, -2)); p.soma("pescoco_1", K(3, -4, -4, 0), K(-13, 12, 16, 5)); p.soma("cabeca", K(2, 9, 8, 1), K(-22, 20, 28, 10), K(-7, 7, 7, 1)); p.soma("mandibula", K(-10, -26, -20, -6))
    p.soma("ombro_e", 0, 0, K(-9, 5, 6, 0)); r = MAO["1_e"]["repouso"]; q = MAO["2_e"]["repouso"]
    p.mao("1_e", curva(t, (0, r), (.10, (35, 62, 2)), (.20, (31, 83, 4)), (.28, (27, 78, -20)), (.35, (6, 60, -37)), (.42, (-13, 44, -31)), (.55, (-10, 40, -24)), (.90, r))); p.cotovelo["1_e"] = K(20, 30, 10, 0); p.punho["1_e"][0] = K(-34, 12, 26, 8); p.fecha["1_e"] = K(-30, -12, 30, 12)
    p.mao("2_e", curva(t, (0, q), (.12, (27, 40, -2)), (.25, (29, 54, 4)), (.34, (22, 52, -22)), (.41, (3, 42, -34)), (.50, (-11, 32, -26)), (.62, (-4, 32, -20)), (.90, q))); p.punho["2_e"][0] = K(-26, -10, 24, 8); p.fecha["2_e"] = K(-26, -20, 24, 10)
    for k, a, b in (("1_d", (27, 38, -14), (36, 54, 6)), ("2_d", (16, 34, -18), (25, 38, 3))): r = MAO[k]["repouso"]; p.mao(k, curva(t, (0, r), (.20, a), (.38, b), (.60, b), (.90, r))); p.fecha[k] = K(10, -14, -12, 0)
    return p


def mordida(t):
    """Recolhe o pescoço com os braços abertos e dá o bote; a mandíbula fecha em 0,35 s."""
    p = Pose(); K = lambda *v: float(curva(t, (0, 0), (.20, v[0]), (.33, v[1]), (.42, v[2]), (.58, v[3]), (.80, 0)))
    p.soma("cintura", K(9, -14, -13, -4)); p.soma("torax", K(11, -13, -12, -4)); p.soma("pescoco_1", K(17, -19, -18, -6)); p.soma("pescoco_2", K(15, -15, -14, -5)); p.soma("pescoco_3", K(10, -10, -9, -3)); p.soma("cabeca", K(-32, 66, 58, 18), 0, K(0, 0, 14, -8)); p.soma("mandibula", linha(t, (0, 0), (.16, -34), (.27, -40), (.35, 6), (.5, 4), (.8, 0)))
    for k, a, b in (("1", (30, 56, -20), (37, 58, 14)), ("2", (20, 42, -24), (27, 46, 10))):
        for l in PES: r = MAO[k + l]["repouso"]; p.mao(k + l, curva(t, (0, r), (.20, a), (.36, b), (.50, b), (.80, r))); p.fecha[k + l] = K(22, -26, -20, -4); p.punho[k + l][0] = K(10, -24, -18, -4)
    return p


def tesoura(t):
    """Ergue os braços de cima e corta em X; os de baixo fecham logo atrás. Acerta em 0,4 s."""
    p = Pose(); K = lambda *v: float(curva(t, (0, 0), (.26, v[0]), (.40, v[1]), (.50, v[2]), (.70, v[3]), (1.0, 0)))
    p.soma("cintura", K(10, -14, -15, -5)); p.soma("torax", K(14, -17, -18, -6)); p.soma("pescoco_1", K(6, -7, -7, -2)); p.soma("cabeca", K(-16, 26, 26, 8)); p.soma("mandibula", K(-14, -34, -30, -8))
    for l, a in (("_e", 2.6), ("_d", -2.6)):
        p.soma("ombro" + l, 0, 0, (1 if l == "_e" else -1) * K(-14, 6, 7, 2)); r = MAO["1" + l]["repouso"]; q = MAO["2" + l]["repouso"]
        p.mao("1" + l, curva(t, (0, r), (.12, (35, 66, 2)), (.26, (25, 90, 2)), (.33, (20, 82, -26)), (.40, (2, 60 + a, -37)), (.48, (-14, 42 + a, -28 + a)), (.62, (-11, 40, -24 + a)), (1.0, r))); p.cotovelo["1" + l] = K(18, 26, 14, 0); p.punho["1" + l][0] = K(-36, 10, 26, 6); p.fecha["1" + l] = K(-30, -14, 30, 10)
        p.mao("2" + l, curva(t, (0, q), (.16, (28, 42, 0)), (.32, (30, 50, -2)), (.40, (22, 46, -24)), (.47, (4, 40 - a, -33)), (.58, (-8, 34 - a, -24 + a)), (.72, (0, 34, -19 + a)), (1.0, q))); p.punho["2" + l][0] = K(-22, -16, 22, 6); p.fecha["2" + l] = K(-24, -24, 22, 8)
    return p


def rabada(t):
    """Gira o corpo e varre tudo em volta com a clava da cauda; ela passa pela frente em 0,7 s."""
    p = base(t, t / 1.5, .4); v = float(curva(t, (0, 0), (.24, 20), (.46, -52), (.70, -128), (.84, -140), (1.10, -72), (1.38, 0), (1.5, 0))); p.volta = v
    p.soma("corpo", 0, v, float(curva(t, (0, 0), (.3, -3), (.68, 8), (1.0, 3), (1.4, 0))), 0, -4.5 * linha(t, (0, 0), (.3, 1), (.95, 1), (1.4, 0)), 0)
    a = float(curva(t, (0, 0), (.24, -52), (.48, -46), (.62, 20), (.74, 66), (.90, 44), (1.2, -12), (1.45, 0), (1.5, 0))); p.cauda(t / 1.5, linha(t, (0, 0), (.3, -26), (.8, -30), (1.4, 0)), .5, 1.5, 1, -a)
    for o, w in (("cintura", .10), ("torax", .16), ("pescoco_1", .12), ("pescoco_2", .12), ("cabeca", .30)): p.soma(o, 0, -v * w)      # a cabeça fica no alvo por cima do ombro
    c = linha(t, (.1, 0), (.5, 1), (.9, 1), (1.4, 0)); p.coluna(-10 * c, -8 * c, 0, 0, 8 * c); p.soma("mandibula", -26 * morro(t, .4, 1.1))
    for k, r in (("1", (36, 60, -4)), ("2", (26, 44, -8))):
        for l in PES: p.mao(k + l, r, c); p.fecha[k + l] -= 18 * c
    # os pés acompanham o giro em passos curtos
    p.pe("_d", 0, 5 * morro(t, .22, .46) + 4.5 * morro(t, .95, 1.22), 0, -24 * morro(t, .22, .46)); p.pe("_e", 0, 5 * morro(t, .44, .70) + 4.5 * morro(t, 1.15, 1.42), 0, -24 * morro(t, .44, .70))
    return p


# ====================================================== habilidades =====================================================
def tempestade(t):
    """Tempestade de areia: junta a areia baixo, de um lado, com as quatro mãos, e a varre para a frente em 1 s."""
    p = base(t, t / 2, .5); g = float(curva(t, (0, 0), (.45, 34), (.80, 44), (1.0, -26), (1.2, -40), (1.5, -26), (2.0, 0))); a = float(curva(t, (0, 0), (.45, .9), (.80, 1.05), (1.0, .1), (1.2, -.2), (1.55, 0), (2.0, 0))); tr = treme(t, 5) * linha(t, (.3, 0), (.7, 1), (.86, 0))
    p.soma("corpo", -3 * a, .22 * g, .10 * g, .05 * g, -8 * max(0, a) - 1.5 * morro(t, 1, 1.8), 0); p.soma("cintura", -13 * a, .30 * g); p.soma("torax", -15 * a, .52 * g, -.12 * g); p.soma("pescoco_1", 5 * a, -.3 * g); p.soma("cabeca", 20 * a, -.55 * g, .1 * g); p.soma("mandibula", linha(t, (0, 0), (.7, -6), (1.0, -36), (1.35, -26), (1.8, 0)))
    # E é o lado para onde ele torce: as mãos dela saem de trás e varrem por baixo; as da direita cruzam pela frente
    for k, c1, c2, c3, c4 in (("1_e", (34, 34, 2), (33, 30, 9), (14, 54, -36), (-9, 72, -30)), ("2_e", (23, 26, -4), (24, 22, 4), (8, 44, -33), (-8, 54, -28)),
                              ("1_d", (6, 34, -30), (-6, 28, -28), (22, 58, -34), (36, 78, -10)), ("2_d", (2, 26, -26), (-9, 24, -20), (15, 46, -32), (27, 60, -14))):
        r = MAO[k]["repouso"]; d = .05 if k[0] == "2" else 0; p.mao(k, curva(t, (0, r), (.45, c1), (.80, c2), (1.0 + d, c3), (1.18 + d, c4), (1.42 + d, c4), (2.0, r))); p.move(k, .5 * tr, .8 * tr, 0)
        p.punho[k][0] += float(curva(t, (0, 0), (.6, 18), (.85, 24), (1.0, -10), (1.2, -34), (1.5, -20), (2, 0))); p.fecha[k] += float(curva(t, (0, 0), (.6, 24), (.85, 30), (1.02, -26), (1.4, -24), (2, 0)))
    m = linha(t, (.05, 0), (.35, 1), (1.55, 1), (1.9, 0)); p.pe("_e", 2.2 * -m, 3 * (morro(t, .05, .35) + morro(t, 1.55, 1.9)), 4 * m); p.pe("_d", 2.2 * m, 3 * morro(t, .84, 1.04) + 2.5 * morro(t, 1.6, 1.95), -6 * linha(t, (.84, 0), (1.04, 1), (1.6, 1), (1.95, 0)))
    return p.cauda(t / 2, -10 * abs(a), 1, 2, 1, -.8 * g)


ORDEM = ("1_e", "1_d", "2_e", "2_d")
def lancas(t):
    """Lanças douradas: ergue as mãos e elas surgem em 0,5 s; depois um braço por lança, uma a cada 0,4 s a partir de 1,25 s."""
    p = base(t, t / 3.85, .5); s = linha(t, (0, 0), (.42, 1), (.56, 1.06), (.75, 1)) * linha(t, (3.55, 1), (3.85, 0)); abre = linha(t, (.32, 0), (.52, 1), (.95, 0)); p.soma("corpo", 0, 0, 0, 0, -3 * linha(t, (0, 0), (.24, 1), (.5, 0)) - 1.6 * s, 0)
    p.coluna(4 * s + 4 * abre, 6 * s + 6 * abre, 3 * abre, 2 * abre, -9 * s - 8 * abre); p.soma("mandibula", -5 * s - 24 * abre)
    alto = {"1": (30, 86, -3), "2": (29, 55, -10)}
    for i, k in enumerate(MAOS):
        r = MAO[k]["repouso"]; p.mao(k, curva(t, (0, r), (.22, (r[0] - 5, r[1] - 8, r[2] - 2)), (.50, alto[k[0]])) if t < .5 else alto[k[0]]); p.alvo[k] = r * (1 - min(1, s)) + p.alvo[k] * min(1, s) if t > 3.5 else p.alvo[k]
        p.move(k, 1.2 * s * onda(t / 1.6, i * 1.5), 1.6 * s * onda(t / 1.6, i * 1.5 + 1), 0); p.punho[k][0] -= 30 * s; p.fecha[k] += -24 * s + 16 * s * (1 - abre)
    for n in range(6):
        h = 1.25 + .4 * n; u = t - h
        if not -.34 < u < .46: continue
        k = ORDEM[n % 4]; q = 1 if k.endswith("e") else -1; A = np.array(alto[k[0]], float); C = lambda *v: float(curva(u, (-.34, 0), (-.10, v[0]), (0, v[1]), (.12, v[2]), (.46, 0)))
        frente = (7, 66, -39) if k[0] == "1" else (6, 50, -35); fim = (-2, 50, -34) if k[0] == "1" else (0, 38, -29)
        p.alvo[k] = curva(u, (-.34, p.alvo[k]), (-.10, A + ((2, 1, 13) if k[0] == "1" else (4, 4, 12))), (0, frente), (.12, fim), (.46, p.alvo[k])); p.punho[k][0] += C(-22, 30, 44); p.fecha[k] += C(34, -14, -20)
        p.soma("cintura", C(3, -5, -6), q * C(8, -9, -10)); p.soma("torax", C(4, -7, -8), q * C(16, -17, -18)); p.soma("cabeca", C(-3, 8, 8), q * C(-15, 16, 17)); p.soma("mandibula", C(0, -14, -8)); p.soma("corpo", 0, 0, 0, 0, C(0, -1, -1.4), C(.8, -1.4, -1.4))
    m = linha(t, (.1, 0), (.4, 1), (3.5, 1), (3.8, 0)); h = morro(t, .1, .4) + morro(t, 3.5, 3.8); p.pe("_e", -2 * m, 2.6 * h, 3.4 * m); p.pe("_d", 2 * m, 0, -1.5 * m)
    return p.cauda(t / 2.3, -9 * s, 1, 3)


def feixe(t):
    """Feixe dourado: recolhe as quatro mãos ao peito, 1 s carregando, e as empurra para a frente; feixe de 1 s a 5 s."""
    p = base(t, t / 5.5, .4); carga = linha(t, (0, 0), (.62, 1), (.88, 1.08), (1.02, 0)); fogo = linha(t, (.88, 0), (1.02, 1), (4.95, 1), (5.45, 0)); tranco = 0 if t < 1 else math.exp(-(t - 1) * 5) * math.cos((t - 1) * 17); tr = treme(t, 4.6)
    p.soma("corpo", 3 * carga - 2 * fogo, 0, .5 * fogo * onda(t / 1.3), 0, -3 * carga - 5 * fogo + .15 * fogo * tr, 3 * carga + 1.5 * tranco); p.coluna(8 * carga - 8 * fogo + 4 * tranco, 12 * carga - 6 * fogo + 5 * tranco, 4 * carga - 2 * fogo, 2 * carga, -12 * carga + 10 * fogo + .8 * fogo * tr, 0, 0); p.soma("mandibula", -7 * carga - 27 * fogo - 2 * fogo * tr)
    for i, k in enumerate(MAOS):
        r = MAO[k]["repouso"]; junto = (6, 57, -25) if k[0] == "1" else (5.5, 47, -22); frente = (15, 66, -36.5) if k[0] == "1" else (11.5, 49, -35); q = treme(t, 4.1, i * 1.7)
        p.alvo[k] = r * (1 - min(1, carga + fogo)) + np.array(junto) * carga + np.array(frente) * fogo if carga + fogo <= 1 else (np.array(junto) * carga + np.array(frente) * fogo) / (carga + fogo)
        p.move(k, .35 * q * (carga + fogo), .35 * q * fogo + .5 * tr * carga, 2.6 * tranco); cima = 1 if k[0] == "1" else -1
        d = np.array([.55, .8 * cima, -.25]) * fogo + np.array([-.25, .9 * cima, -.35]) * (1 - fogo); f = np.array([0, 0, -1.0]) * fogo + np.array([-1.0, -.35 * cima, -.1]) * (1 - fogo); p.aponta(k, d, f, min(1, carga + fogo), True)
        p.cotovelo[k] += 24 * fogo if k[0] == "1" else -10 * fogo; p.fecha[k] += 14 * carga - 34 * fogo + 3 * q * fogo
    a = linha(t, (.2, 0), (.55, 1), (5.05, 1), (5.4, 0)); h = morro(t, .2, .55) + morro(t, 5.05, 5.4); p.pe("_e", -2.2 * a, 2.8 * h, -4.5 * a); p.pe("_d", 2.2 * a, 2 * morro(t, .5, .8) + 2 * morro(t, 5.1, 5.45), 5.5 * linha(t, (.5, 0), (.8, 1), (5.1, 1), (5.45, 0)))
    return p.cauda(t / 2.75, -18 * fogo - 7 * carga, 1.2 + fogo, 4)


def verme(t):
    """Verme da areia: agacha, mergulha de garras juntas (afunda de 0,5 a 1,25 s) e irrompe ao lado do alvo com um gancho duplo."""
    p = base(t, t / 2, .3); ag = linha(t, (0, 0), (.36, 1), (.60, 0)); cai = linha(t, (.36, 0), (.74, 1), (1.18, 1), (1.24, 0)); sobe = linha(t, (1.18, 0), (1.24, 1), (1.52, 1), (1.98, 0)); abre = linha(t, (1.52, 0), (1.76, 1), (2.0, .55)); f = t < 1.21
    p.soma("corpo", -52 * cai + 5 * sobe, 0, 0, 0, -11 * ag + 7 * morro(t, .36, .74) - 3 * linha(t, (1.55, 0), (1.80, 1), (2.0, .4)), 0); p.coluna(-10 * ag - 8 * cai + 7 * sobe + 3 * abre, -12 * ag - 6 * cai + 9 * sobe + 4 * abre, -4 * ag - 10 * cai + 4 * sobe, -10 * cai + 3 * sobe, 14 * ag - 2 * cai - 20 * sobe + 6 * abre, 0, 0); p.soma("mandibula", -6 * ag - 8 * sobe - 34 * abre)
    rosca = 40 * cai * onda(t * 1.6) * (1 if f else 0); p.soma("torax", 0, .35 * rosca, .3 * rosca)
    for k in MAOS:
        r = MAO[k]["repouso"]; c = k[0] == "1"; atras = (28, 44, 14) if c else (20, 34, 8); junta = (4, 88, -26) if c else (4.5, 74, -30); alto = (8, 94, -14) if c else (9, 78, -27); largo = (38, 72, -4) if c else (29, 52, -8)
        w = (ag, cai, sobe * (1 - abre), abre); z = max(0.0, 1 - sum(w)); T = z + sum(w); p.alvo[k] = (r * z + np.array(atras) * w[0] + np.array(junta) * w[1] + np.array(alto) * w[2] + np.array(largo) * w[3]) / T
        p.fecha[k] += 10 * ag - 6 * cai + 16 * sobe - 30 * abre; p.punho[k][0] += -14 * ag - 24 * abre
    for l, s in (("_e", -1), ("_d", 1)): p.pe(l, 0, 12 * cai * (1 if f else 0) * (.7 + .3 * s * onda(t * 1.6)), 11 * cai * (1 if f else 0), -52 * cai * (1 if f else 0)); p.pe(l, s * 2.5 * abre, 2.4 * morro(t, 1.52, 1.76), 0)
    return p.cauda(t, -16 * ag - 14 * cai + -9 * sobe - 10 * abre, 1.4, 4)


def teia(t):
    """Teia da ganância: sobe as quatro mãos e as crava no chão em 1 s, de onde a teia se espalha."""
    p = base(t, t / 2, .4); s = linha(t, (0, 0), (.50, 1), (.72, 1.06), (.98, 0)); b = linha(t, (.76, 0), (1.0, 1), (1.42, 1), (1.98, 0)); tr = treme(t, 6) * linha(t, (1.0, 1), (1.4, 0)) * (t >= 1)
    p.soma("corpo", 3 * s - 24 * b, 0, 0, 0, 1.2 * s - 13 * b + .4 * tr, 1.5 * s + 4.5 * b); p.coluna(9 * s - 17 * b, 11 * s - 16 * b, 3 * s - 2 * b, 2 * s, -14 * s + 40 * b, 0, 0); p.soma("mandibula", -8 * s - 32 * b * (1 - .5 * linha(t, (1.2, 0), (1.5, 1))))
    for k in MAOS:
        r = MAO[k]["repouso"]; c = k[0] == "1"; alto = np.array((22, 93, -2) if c else (24, 70, -12), float); p.alvo[k] = r * (1 - min(1, s)) + alto * min(1, s); no = (25, 4.0, -26) if c else (9, 4.2, -39)
        p.apoia(k, no, b); p.aponta(k, (.35, -.25, -.9), (0, -1, -.15), b, True); p.fecha[k] += -18 * s - 26 * b; p.punho[k][0] -= 26 * s; p.cotovelo[k] += 30 * b
    a = linha(t, (.1, 0), (.4, 1), (1.6, 1), (1.95, 0)); h = morro(t, .1, .4) + morro(t, 1.6, 1.95); p.pe("_e", -3 * a, 2.6 * h, 1 * a); p.pe("_d", 3 * a, 2 * morro(t, .25, .5) + 2 * morro(t, 1.65, 1.98), 1 * a)
    return p.cauda(t / 2, -4 * s - 34 * b, 1, 3)


def ganancia(t):
    """Ganância: chama o ouro com as mãos e o engole, um bocado a cada meio segundo, por 3 s."""
    p = base(t, t / 3, .5); s = linha(t, (0, 0), (.45, 1), (2.65, 1), (3, 0)); u = (t % .5) / .5; g = s * (math.sin(math.pi * u ** .7) if t > .45 else 0); q = s * onda(t / 2)
    p.soma("corpo", 0, 0, 1.5 * q, 0, -3 * s - .8 * g, 0); p.coluna(6 * s + 1.5 * g, 9 * s + 2 * g, 5 * s, 4 * s, 2 * s + 5 * g, 5 * q, 4 * q); p.soma("mandibula", linha(u, (0, -30), (.35, -34), (.62, -6), (.75, -8), (1, -30)) * s)
    for i, k in enumerate(MAOS):
        r = MAO[k]["repouso"]; f = (t / 1.0 + (0, .5, .5, 0)[i]) % 1; c = k[0] == "1"; longe, perto = ((29, 70, -26), (12, 72, -27)) if c else ((27, 42, -24), (9, 60, -29)); w = .5 - .5 * math.cos(2 * math.pi * f)
        a = np.array(longe) * (1 - w) + np.array(perto) * w + np.array((0, 5 if c else -3, 0)) * math.sin(2 * math.pi * f); p.alvo[k] = r * (1 - s) + a * s; p.punho[k][0] += s * (-26 + 54 * w); p.fecha[k] += s * (-26 + 58 * w)
    p.pe("_e", -1.8 * s, 2 * (morro(t, .05, .4) + morro(t, 2.65, 2.95)), 0); p.pe("_d", 1.8 * s, 0, 0)
    return p.cauda(t / 3, -8 * s, 1.5, 5)


def irromper(t):
    """A saída do verme da areia: sobe de gancho duplo (acerta nos primeiros instantes) e abre os braços ao pousar, em 0,9 s."""
    return verme(1.24 + .76 * min(1, t / .9))


def segura(p, k, w, forca=1.0):
    """Fecha a mão `k` em volta de um cabo que passa pela palma."""
    p.fecha[k] = p.fecha[k] * (1 - w) + 46 * forca * w; return p


GOLPES_LANCA = (1.10, 2.10, 3.10)      # quando cada estocada chega
def lanca_rei(t):
    """Lança do Rei: empunha a lança do lado direito com as mãos de cima e dá três estocadas longas, cada uma recolhida e mirada antes."""
    p = base(t, t / 3.9, .35); e = linha(t, (0, 0), (.45, 1), (3.5, 1), (3.9, 0))
    r = f = 0.0      # recolhe, finca
    for h in GOLPES_LANCA:
        r = max(r, linha(t, (h - .72, 0), (h - .30, 1), (h - .09, 1), (h, 0))); f = max(f, linha(t, (h - .10, 0), (h, 1), (h + .20, 1), (h + .48, 0)))
    p.soma("corpo", -2 * r - 4 * f, 0, 0, 0, -3.5 * e - 2 * r - 3 * f, 4 * r - 9 * f); p.coluna(4 * r - 5 * f, 5 * r - 5 * f, 2 * r - 2 * f, 0, -5 * r + 8 * f); p.soma("cintura", 0, -5 * r + 8 * f); p.soma("torax", 0, -9 * r + 16 * f); p.soma("cabeca", 0, 11 * r - 19 * f); p.soma("mandibula", -5 * r - 30 * f)
    frente = np.array((-5, 44, -24.0)) + np.array((2, 0, 6)) * r + np.array((-3, -7, -22)) * f; tras = np.array((15, 52, 1.0)) + np.array((4, 2, 7)) * r + np.array((-4, 1, -18)) * f
    p.apoia("1_e", frente, e); p.apoia("1_d", tras, e); p.cotovelo["1_d"] += 26 * e * (1 - f) - 34 * f; p.cotovelo["1_e"] += 10 * e
    for k in ("1_e", "1_d"): segura(p, k, e)
    # as de baixo ficam em guarda e abrem para trás na estocada, de contrapeso
    for k in ("2_e", "2_d"): g = MAO[k]["repouso"]; p.mao(k, g * (1 - e) + (np.array((20, 40, -20)) * (1 - f) + np.array((27, 40, 8)) * f) * e); p.fecha[k] += e * (14 - 34 * f)
    a = linha(t, (.12, 0), (.42, 1), (3.5, 1), (3.86, 0)); p.pe("_e", -2 * a, 3 * morro(t, .1, .42) + 3 * morro(t, 3.5, 3.86), -9 * a); p.pe("_d", 2.4 * a, 2.4 * morro(t, .25, .55) + 2 * morro(t, 3.6, 3.9), 8 * linha(t, (.25, 0), (.55, 1), (3.6, 1), (3.9, 0)))
    return p.cauda(t / 2, -9 * e - 12 * f + 6 * r, 1.2, 3)


def roubo(t):
    """Mão Leve: agacha esfregando os dedos, dá o bote com a mão direita de cima (chega em 1 s) e ergue o que pegou diante dos olhos."""
    p = base(t, t / 2.4, .4); c = linha(t, (0, 0), (.45, 1), (.82, 1), (.98, 0)); b = linha(t, (.84, 0), (1.0, 1), (1.12, 1), (1.42, 0)); v = linha(t, (1.2, 0), (1.55, 1), (2.05, 1), (2.4, 0)); tr = treme(t, 6)
    p.soma("corpo", -5 * c - 14 * b, 0, 0, 0, -8 * c - 8 * b - 1.5 * v, 4 * c - 9 * b); p.coluna(-5 * c - 12 * b + 4 * v, -4 * c - 12 * b + 6 * v, -4 * c + 3 * v, 2 * v, 13 * c + 26 * b - 6 * v); p.soma("torax", 0, -14 * c + 24 * b); p.soma("cabeca", 0, 12 * c - 18 * b - 9 * v, 9 * c - 12 * v); p.soma("mandibula", -8 * c - 20 * b - 13 * v - 2 * tr * v)
    r = MAO["1_d"]["repouso"]; z = max(0.0, 1 - c - b - v); s = z + c + b + v
    p.alvo["1_d"] = (r * z + np.array((20, 62, 5)) * c + np.array((2, 58, -41)) * b + np.array((21, 68, -29)) * v) / s; p.fecha["1_d"] += 20 * c + 12 * c * tr + linha(t, (.84, 0), (.94, -34), (1.02, 44), (2.05, 44), (2.4, 0)); p.punho["1_d"][0] += -26 * c + 20 * b - 18 * v
    q = MAO["1_e"]["repouso"]; p.alvo["1_e"] = (q * z + np.array((16, 58, -18)) * c + np.array((36, 58, 12)) * b + np.array((16, 62, -30)) * v) / s; p.fecha["1_e"] += 18 * c - 14 * c * tr - 22 * b - 16 * v
    for i, k in enumerate(("2_e", "2_d")): g = MAO[k]["repouso"]; p.alvo[k] = (g * z + np.array((6, 44, -26)) * c + np.array((27, 42, 6)) * b + np.array((5, 46 + 1.6 * tr * (1 - 2 * i), -27)) * v) / s; p.fecha[k] += 10 * c + 12 * v      # esfrega as de baixo, satisfeito
    a = linha(t, (.8, 0), (.98, 1), (1.45, 1), (1.8, 0)); p.pe("_d", 0, 3.4 * morro(t, .8, .98) + 2.6 * morro(t, 1.45, 1.8), -13 * a); p.pe("_e", 0, .5 * a, 5 * a, -8 * a)
    return p.cauda(t / 2.4, -8 * c - 14 * b - 6 * v, 1.4, 4)


def sopro(t):
    """Estátua de Ouro: inspira de braços abertos por 1 s e sopra para a frente até 1,7 s."""
    p = base(t, t / 2.3, .4); i = linha(t, (0, 0), (.62, 1), (.84, 1.06), (.99, 0)); s = linha(t, (.86, 0), (1.0, 1), (1.72, 1), (2.2, 0)); tr = treme(t, 6) * s
    p.soma("corpo", 6 * i - 8 * s, 0, 0, 0, 1.0 * i - 5 * s, 4 * i - 4 * s); p.coluna(10 * i - 11 * s, 14 * i - 12 * s, 9 * i - 7 * s, 8 * i - 8 * s, 10 * i + 27 * s + .7 * tr); p.soma("mandibula", -8 * i - 40 * s - 1.6 * tr)
    for k in MAOS:
        c = k[0] == "1"; r = MAO[k]["repouso"]; z = max(0.0, 1 - i - s); p.alvo[k] = (r * z + np.array((39, 66, 2) if c else (29, 50, -2)) * i + np.array((33, 44, 17) if c else (24, 33, 11)) * s) / (z + i + s); p.fecha[k] += -26 * i + 30 * s; p.punho[k][0] += -20 * i + 16 * s
    a = linha(t, (.1, 0), (.4, 1), (1.8, 1), (2.15, 0)); h = morro(t, .1, .4) + morro(t, 1.8, 2.15); p.pe("_e", -2.4 * a, 2.6 * h, -5 * a); p.pe("_d", 2.4 * a, 0, 4 * a, -8 * a)
    return p.cauda(t / 1.2, -11 * i - 20 * s, 1.2 + s, 3.5)


def voz(t):
    """Voz da Ganância: estende as mãos de palmas para cima e chama com os dedos, a cabeça balançando ao falar; 3,25 s."""
    p = base(t, t / 3.25, .5); s = linha(t, (0, 0), (.55, 1), (2.9, 1), (3.25, 0)); o = s * onda(t / 1.7); fala = s * (.5 + .5 * onda(t * 2.1)) * (.6 + .4 * onda(t * .9))
    p.soma("corpo", 0, 0, 1.6 * o, .8 * o, -2.5 * s, -1 * s); p.coluna(-4 * s, -5 * s, 3 * s, 3 * s, 6 * s, 7 * o, 5 * o); p.soma("cabeca", 3 * s * onda(t * 1.05), 0, 7 * s * onda(t / 1.7, .8)); p.soma("mandibula", -5 * s - 22 * fala)
    for n, k in enumerate(MAOS):
        c = k[0] == "1"; f = (t * 1.15 + (0, .5, .25, .75)[n]) % 1; w = .5 - .5 * math.cos(2 * math.pi * f); r = MAO[k]["repouso"]
        a = np.array((17, 60, -37) if c else (13, 43, -34)) * (1 - w) + np.array((16, 66, -29) if c else (12, 48, -27)) * w; p.alvo[k] = r * (1 - s) + a * s; p.aponta(k, (-.1, .1 + .3 * w, -1), (0, 1, .15), .85 * s); p.fecha[k] += s * (-16 + 66 * w)
    a = linha(t, (.1, 0), (.45, 1), (2.9, 1), (3.2, 0)); h = morro(t, .1, .45) + morro(t, 2.9, 3.2); p.pe("_e", -1.6 * a, 2.4 * h, -3 * a); p.pe("_d", 1.6 * a, 0, 2 * a)
    return p.cauda(t / 3.25 * 2, -7 * s, 1, 6)


def funil(t):
    """Funil de Areia: mexe o ar rente ao chão em dois círculos cada vez mais largos e empurra a areia para baixo em 1 s."""
    p = base(t, t / 1.75, .4); s = linha(t, (0, 0), (.30, 1), (1.36, 1), (1.75, 0)); f = linha(t, (.84, 0), (1.0, 1), (1.32, 1), (1.7, 0)); a = 2 * math.pi * 2 * suave(min(1, t / .92)); g = s * (1 - f)
    p.soma("corpo", -9 * s - 7 * f, 0, 0, 2.2 * g * math.cos(a), -6 * s - 5 * f, 1.6 * g * math.sin(a)); p.coluna(-10 * s - 5 * f, -10 * s - 5 * f, -2 * s, 0, 20 * s + 7 * f, 8 * g * math.cos(a), 5 * g * math.sin(a)); p.soma("mandibula", -8 * s - 24 * f)
    for n, k in enumerate(MAOS):
        c = k[0] == "1"; q = -1 if k.endswith("e") else 1; r = MAO[k]["repouso"]; b = a + (0, math.pi, math.pi / 2, 3 * math.pi / 2)[n]; raio = 7 + 5 * suave(t / .9)
        x = np.array(((17 if c else 9) + q * raio * .8 * math.cos(b), (37 if c else 29) + 2 * math.sin(b), (-31 if c else -28) + raio * .6 * math.sin(b))); no = np.array((25, 28.5, -31) if c else (10, 22.5, -35)); p.alvo[k] = r * (1 - s) + (x * (1 - f) + no * f) * s
        p.aponta(k, (.2, -.25, -.95), (0, -1, -.1), .8 * s, True); p.fecha[k] += s * (4 - 30 * f)
    b = linha(t, (.08, 0), (.32, 1), (1.4, 1), (1.72, 0)); h = morro(t, .08, .32) + morro(t, 1.4, 1.72); p.pe("_e", -3 * b, 2.4 * h, -1 * b); p.pe("_d", 3 * b, 1.6 * morro(t, .2, .42) + 1.6 * morro(t, 1.45, 1.75), 1 * b)
    return p.cauda(t / 1.75 * 2, -14 * s - 6 * f, 1.2, 4)


def tolo(t):
    """Ouro de Tolo: junta as moedas ao peito com as quatro mãos e as espalha para os dois lados em 0,7 s."""
    p = base(t, t / 1.5, .4); j = linha(t, (0, 0), (.38, 1), (.54, 1), (.68, 0)); l = linha(t, (.54, 0), (.70, 1), (.98, 1), (1.5, 0))
    p.soma("corpo", 2 * j - 4 * l, 0, 0, 0, -4 * j - 2 * l, 2 * j - 3 * l); p.coluna(-6 * j + 5 * l, -8 * j + 8 * l, -4 * j + 3 * l, 0, -4 * j + 2 * l); p.soma("mandibula", -6 * j - 30 * l)
    for k in MAOS:
        c = k[0] == "1"; r = MAO[k]["repouso"]; z = max(0.0, 1 - j - l); w = suave((t - .54) / .16) if t < .7 else 1
        junto = np.array((5, 52, -23) if c else (5, 43, -22)); arco = np.array((6 + (32 if c else 24) * w, (52 if c else 40) + 16 * math.sin(math.pi * w * .75), -24 - 13 * math.sin(math.pi * w)))
        p.alvo[k] = (r * z + junto * j + arco * l) / (z + j + l); p.aponta(k, (.35 + .6 * w, .1, -.9 + .5 * w), (-.1, 1, 0), .8 * max(j, l * (1 - suave((t - .9) / .3)))); p.fecha[k] += 30 * j - 26 * l
    a = linha(t, (.1, 0), (.36, 1), (1.1, 1), (1.45, 0)); h = morro(t, .1, .36) + morro(t, 1.1, 1.45); p.pe("_e", -2.2 * a, 2.4 * h, -2 * a); p.pe("_d", 2.2 * a, 0, 2 * a)
    return p.cauda(t / 1.5, -5 * j - 10 * l, 1.2, 4)


def chuva(t):
    """Chuva de Lanças: ergue as quatro mãos ao céu e as puxa para baixo de punhos fechados em 1,25 s."""
    p = base(t, t / 2.2, .4); s = linha(t, (0, 0), (.48, 1), (1.06, 1.04), (1.25, 0)); b = linha(t, (1.08, 0), (1.25, 1), (1.62, 1), (2.2, 0)); tr = treme(t, 5) * s
    p.soma("corpo", 4 * s - 9 * b, 0, 0, 0, 1.4 * s - 7 * b, 2 * s - 2 * b); p.coluna(8 * s - 11 * b, 11 * s - 12 * b, 7 * s - 2 * b, 6 * s, 9 * s + 21 * b); p.soma("mandibula", -26 * morro(t, .3, 1.0) - 30 * b)
    for n, k in enumerate(MAOS):
        c = k[0] == "1"; r = MAO[k]["repouso"]; z = max(0.0, 1 - s - b); alto = np.array((23, 97, -6) if c else (30, 74, -9)) + np.array((.5, .7, 0)) * tr; baixo = np.array((23, 38, -22) if c else (17, 28, -22)); p.alvo[k] = (r * z + alto * s + baixo * b) / (z + s + b)
        p.fecha[k] += -30 * s * (1 - suave((t - .8) / .25)) + 44 * max(b, s * suave((t - .8) / .25)); p.punho[k][0] += -16 * s + 14 * b
    a = linha(t, (.1, 0), (.4, 1), (1.7, 1), (2.1, 0)); h = morro(t, .1, .4) + morro(t, 1.7, 2.1); p.pe("_e", -2.6 * a, 2.6 * h, -2 * a); p.pe("_d", 2.6 * a, 1.6 * morro(t, .25, .5), 2 * a)
    return p.cauda(t / 2.2 * 1.5, -5 * s - 16 * b, 1.2, 3.5)


def runas(t):
    """Runas Acesas: cruza os braços de cima, põe os de baixo na cintura e se exibe de queixo erguido, chamando o golpe; 4 s."""
    p = base(t, t / 4, .7); s = linha(t, (0, 0), (.55, 1), (3.55, 1), (4.0, 0)); o = s * onda(t / 2.0, .6); ri = s * (morro(t, 1.0, 1.9) + morro(t, 2.4, 3.3)) * (.5 + .5 * onda(t * 4))
    p.soma("corpo", 1 * s, 0, 1.4 * o, 1.2 * o, .6 * s, 1.5 * s); p.soma("bacia", 0, 4 * o, 2 * o); p.coluna(6 * s, 8 * s + 1.6 * ri, 5 * s, 4 * s, 4 * s + 4 * ri, 5 * o, 3 * o); p.soma("cabeca", 0, 12 * s * onda(t / 4, .9), 4 * o); p.soma("mandibula", -6 * s - 18 * ri)
    for k in MAOS:
        d = k.endswith("d"); r = MAO[k]["repouso"]
        if k[0] == "1": p.alvo[k] = r * (1 - s) + np.array((-8, 56 + 2.4 * d + .8 * ri, -19 - 4.2 * d)) * s; p.fecha[k] += 26 * s
        else: p.alvo[k] = r * (1 - s) + np.array((14.5, 41, 0)) * s; p.cotovelo[k] += 26 * s; p.fecha[k] += 34 * s
    a = linha(t, (.12, 0), (.45, 1), (3.55, 1), (3.9, 0)); h = morro(t, .12, .45) + morro(t, 3.55, 3.9); p.pe("_e", -2.4 * a, 2.6 * h, 0); p.pe("_d", 2 * a, 0, -4 * a, 0)
    return p.cauda(t / 2, -10 * s, 1, 7)


def olho(t):
    """Olho da Tempestade: varre o ar em volta com as quatro mãos, cada vez mais alto, e ergue a tempestade em 1,6 s."""
    p = base(t, t / 2.4, .4); s = linha(t, (0, 0), (.4, 1), (1.95, 1), (2.4, 0)); b = linha(t, (1.36, 0), (1.6, 1), (1.98, 1), (2.4, 0)); u = suave(t / 1.45); a = 2 * math.pi * 1.5 * u; tr = treme(t, 5) * b; g = s * (1 - b)
    p.soma("corpo", -3 * g + 3 * b, 0, 0, 1.6 * g * math.sin(a), -5 * g - 1 * b, 0); p.coluna(-5 * g + 8 * b, -6 * g + 12 * b, 6 * b, 5 * b, 8 * g + 9 * b + tr, 26 * g * math.sin(a), 5 * g * math.cos(a)); p.soma("cabeca", 0, -14 * g * math.sin(a)); p.soma("mandibula", -10 * g - 42 * b)
    for n, k in enumerate(MAOS):
        c = k[0] == "1"; q = -1 if k.endswith("e") else 1; r = MAO[k]["repouso"]; v = math.sin(a) * q
        x = np.array(((27 if c else 20) + 6 * abs(v), (42 if c else 32) + 30 * u, (-15 if c else -17) - 17 * v)); alto = np.array((32, 92, -2) if c else (34, 66, -8)) + np.array((.4, .8, 0)) * tr; p.alvo[k] = r * (1 - s) + (x * (1 - b) + alto * b) * s; p.fecha[k] += -8 * g - 32 * b; p.punho[k][0] += -14 * b - 10 * g
    w = linha(t, (.1, 0), (.4, 1), (2.0, 1), (2.35, 0)); h = morro(t, .1, .4) + morro(t, 2.0, 2.35); p.pe("_e", -3 * w, 2.6 * h, 0); p.pe("_d", 3 * w, 1.8 * morro(t, .22, .5) + 1.8 * morro(t, 2.05, 2.38), 0)
    return p.cauda(t / 1.6, -9 * g - 16 * b, 1.4, 6)


def descanso(t):
    """Ofega curvado, com as mãos de cima nos joelhos e as de baixo soltas; 3 s."""
    p = base(t, t / 3, .3); s = linha(t, (0, 0), (.5, 1), (2.5, 1), (3.0, 0)); o = s * onda(t / .9, .3)
    p.soma("corpo", -8 * s, 0, 0, 0, -9 * s + .9 * o, 3 * s); p.coluna(-12 * s + 2 * o, -16 * s + 3 * o, -4 * s + 1.5 * o, -2 * s, 13 * s - 3 * o, 0, 0); p.soma("mandibula", -20 * s - 6 * o)
    for k in MAOS:
        r = MAO[k]["repouso"]
        if k[0] == "1": p.apoia(k, (17.5, 25, -11), s); p.aponta(k, (-.35, -.6, -.7), (-.15, -.7, .7), .8 * s, True); p.fecha[k] += 12 * s; p.cotovelo[k] += 22 * s
        else: p.apoia(k, (11, 13.5 - .5 * o, -23), s); p.fecha[k] += 14 * s
    a = linha(t, (.1, 0), (.45, 1), (2.55, 1), (2.95, 0)); h = morro(t, .1, .45) + morro(t, 2.55, 2.95); p.pe("_e", -3.5 * a, 2.2 * h, -2 * a); p.pe("_d", 3.5 * a, 1.6 * morro(t, .25, .6) + 1.6 * morro(t, 2.6, 2.98), 1 * a)
    return p.cauda(t / 3, -7 * s, 1.2, 2.5)


def engasgo(t):
    """Interrompido na Ganância: leva as mãos à garganta, engasga três vezes e cospe o ouro; 1,5 s."""
    p = base(t, t / 1.5, .2); s = linha(t, (0, 0), (.14, 1), (1.1, 1), (1.5, 0)); g = s * (morro(t, .12, .40) + morro(t, .42, .70) + 1.35 * morro(t, .74, 1.12)); tr = treme(t, 7) * s
    p.soma("corpo", 5 * s - 12 * g, 0, 2 * tr, 0, -4 * s - 3 * g, 5 * s - 3 * g); p.coluna(8 * s - 14 * g, 9 * s - 16 * g, 5 * s - 8 * g, 4 * s - 7 * g, 2 * s + 8 * g, 0, 4 * tr); p.soma("mandibula", -14 * s - 28 * g)
    for k in MAOS:
        c = k[0] == "1"; r = MAO[k]["repouso"]; a = np.array((4.5, 65, -23) if c else (6, 45, -21)); p.alvo[k] = r * (1 - s) + a * s; p.move(k, .5 * tr, .6 * tr, 0); p.fecha[k] += 34 * s; p.cotovelo[k] += 16 * s if c else 0
    p.pe("_d", 1 * s, 3 * morro(t, .02, .22) + 2.4 * morro(t, 1.1, 1.45), 9 * linha(t, (.02, 0), (.22, 1), (1.1, 1), (1.45, 0)), 0)
    return p.cauda(t / .8, -14 * s + 8 * g, 2, 4)


def emergir(t):
    """O ritual: sobe da areia de braços cruzados (2 s) e, já fora, abre os quatro com um rugido."""
    p = base(t, t / 3, .3); c = linha(t, (0, 1), (1.72, 1), (2.05, 0)); b = linha(t, (1.86, 0), (2.10, 1), (2.62, 1), (3.0, 0)); tr = treme(t, 5) * b; e = linha(t, (.1, 0), (1.6, 1))
    p.soma("corpo", 0, 0, 0, 0, -4 * c - 3.5 * b, 0); p.coluna(-10 * c + 8 * b, -14 * c + 12 * b, -8 * c + 6 * b, -8 * c + 5 * b, -16 * c + 14 * c * e + 12 * b + tr, 0, 2 * tr); p.soma("mandibula", -42 * b - 2 * tr)
    for k in MAOS:
        r = MAO[k]["repouso"]; d = k.endswith("d"); x = ((-7, 62, -22 - 3.5 * d) if k[0] == "1" else (-6, 47, -20 - 3.5 * d)); l = (37, 70, -6) if k[0] == "1" else (28, 48, -10); z = max(0, 1 - c - b); p.alvo[k] = (r * z + np.array(x) * c + np.array(l) * b) / (z + c + b)
        p.move(k, 0, .5 * tr, 0); p.fecha[k] += 18 * c - 32 * b; p.punho[k][0] += 10 * c - 28 * b
    p.pe("_e", -2.4 * b, 2.4 * morro(t, 1.86, 2.08), 0); p.pe("_d", 2.4 * b, 0, 0)
    return p.cauda(t / 3, -6 * c - 12 * b, 1, 3)


def morte(t):
    """Vacila, tenta segurar o peito, cai de joelhos e desaba para a frente sobre as mãos. 3 s, como o BossDeath."""
    p = Pose(); susto = linha(t, (0, 0), (.20, 1), (.66, 0)); jo = linha(t, (.50, 0), (1.12, 1)); to = linha(t, (1.40, 0), (2.18, 1)); q = math.exp(-(t - 2.18) * 7) * abs(math.sin((t - 2.18) * 11)) if t > 2.18 else 0; tr = treme(t, 3.4) * linha(t, (.3, 0), (.7, 1), (1.4, 1), (1.7, 0)); b = to - .05 * q
    p.soma("corpo", 7 * susto - 6 * jo - 40 * b, 0, 4 * susto - 3 * jo - 5 * to, 0, -19 * jo - 9 * b, 3 * susto + 4 * jo - 5 * b); p.soma("bacia", 26 * b)
    p.soma("cintura", 9 * susto - 9 * jo - 7 * b, 0, 3 * to); p.soma("torax", 13 * susto - 11 * jo + 2 * b + tr, 8 * to, 2 * tr); p.soma("pescoco_1", 7 * susto - 8 * jo + 17 * b); p.soma("pescoco_2", 6 * susto - 8 * jo + 17 * b); p.soma("pescoco_3", -5 * jo + 12 * b); p.soma("cabeca", 18 * susto - 12 * jo + 46 * b + 2 * tr, 0, 7 * jo + 14 * to); p.soma("mandibula", -36 * susto - 10 * jo + 9 * to)
    for k in MAOS:
        r = MAO[k]["repouso"]; c = k[0] == "1"; l = 0 if k.endswith("e") else .07; j = linha(t - l, (.45, 0), (1.0, 1)); a = (37, 64, 6) if c else (27, 46, 4); peito = (5, 52, -24) if c else (17, 38, -14); w = susto * (1 - j); p.alvo[k] = r * (1 - w - j) + np.array(a) * w + np.array(peito) * j
        d = linha(t - l, (1.42, 0), (1.95, 1)); p.apoia(k, (30, 2.6 + 9 * (1 - d), -39) if c else (17, 2.6 + 9 * (1 - d), -27), d); p.aponta(k, (.3, -.1, -.95), (0, -1, 0), d, True); p.fecha[k] = -24 * w + 16 * j - 24 * d
    for l, s, a in (("_e", -1, .50), ("_d", 1, .60)): g = linha(t, (a, 0), (a + .62, 1)); p.pe(l, s * 3 * g, 1.6 * g, 12 * g, -58 * g)
    p.pe("_d", 0, 2.6 * morro(t, .1, .42), 3.4 * morro(t, .1, .6))
    for i in range(10): p.soma(f"cauda{i}", (-6 * (i < 4) * susto + (-22, -9, -5, 0, 2, 3, 3, 2, 1, 1)[i] * jo + (12, -3, -2, 2, 4, 6, 6, 6, 4, 3)[i] * to), 2.2 * to * (i > 3))
    return p


LISTA = [("parada", 4, "loop", parada), ("andar", 1.5, "loop", andar), ("correr", 1.0, "loop", correr), ("garra", .9, "once", garra), ("mordida", .8, "once", mordida), ("tesoura", 1.0, "once", tesoura), ("rabada", 1.5, "once", rabada),
         ("tempestade", 2, "once", tempestade), ("lancas", 3.85, "once", lancas), ("feixe", 5.5, "once", feixe), ("verme", 2, "once", verme), ("irromper", .9, "once", irromper), ("teia", 2, "once", teia), ("ganancia", 3, "once", ganancia), ("lanca_rei", 3.9, "once", lanca_rei),
         ("roubo", 2.4, "once", roubo), ("sopro", 2.3, "once", sopro), ("voz", 3.25, "once", voz), ("funil", 1.75, "once", funil), ("tolo", 1.5, "once", tolo), ("chuva", 2.2, "once", chuva), ("runas", 4, "once", runas), ("olho", 2.4, "once", olho),
         ("descanso", 3, "once", descanso), ("engasgo", 1.5, "once", engasgo), ("emergir", 3, "once", emergir), ("morte", 3, "hold", morte)]
SEM_PERNAS = {"garra", "mordida", "tesoura"}      # somam-se à corrida: não mexem nas pernas


def enxuga(ks, tol):
    """Tira os quadros que a reta entre os vizinhos já reproduz."""
    if len(ks) < 3: return ks
    a, b = ks[0], ks[-1]; pior, onde = 0, 0
    for i in range(1, len(ks) - 1):
        w = (ks[i][0] - a[0]) / (b[0] - a[0]); e = max(abs(ks[i][c] - a[c] - (b[c] - a[c]) * w) for c in (1, 2, 3))
        if e > pior: pior, onde = e, i
    return [a, b] if pior <= tol else enxuga(ks[:onde + 1], tol)[:-1] + enxuga(ks[onde:], tol)
def perto(v, u):
    """O mesmo giro `v` (rx, ry, rz) escrito com os números mais próximos de `u`, para a passagem entre dois quadros ser curta."""
    ops = [[c + 360 * round((r - c) / 360) for c, r in zip(o, u)] for o in (v, (v[0] + 180, 180 - v[1], v[2] + 180))]
    return min(ops, key=lambda o: sum((a - b) ** 2 for a, b in zip(o, u)))


def pose(nome, t):
    p = next(l[3] for l in LISTA if l[0] == nome)(t).resolve_bracos()
    return p if nome in SEM_PERNAS else p.resolve_pernas()


def montar():
    out = {}
    for nome, dur, modo, f in LISTA:
        n = round(dur * 20); ossos = {}
        for i in range(n + 1):
            p = pose(nome, i / 20)
            for o, v in p.items():
                q = ossos.setdefault(o, {"rotation": [], "position": [], "scale": []}); r = q["rotation"]
                r.append([i / 20, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([i / 20, *v[3:]])
        limpo = {}
        for o, cs in ossos.items():
            for c, ks in cs.items():
                rep = 1 if c == "scale" else 0
                if not ks or all(abs(x - rep) < .02 for k in ks for x in k[1:]): continue
                limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.05, scale=.01)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


if __name__ == "__main__": print({k: (len(a["ossos"]), sum(len(c) for o in a["ossos"].values() for c in o.values())) for k, a in montar().items()})
