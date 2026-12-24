"""
As animações do Made In Sauron. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção
do Blockbench 5: ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente e leva para a frente o que pende;
y+ vira para a esquerda dele; z+ tomba para a esquerda dele.

Nem braços nem pernas são animados ângulo por ângulo: cada punho e cada pé tem um alvo e as juntas são resolvidas até ele
(cinemática inversa). Ele fica de pé, com as mãos de lado; onde é semi-quadrúpede (galope, investida, aterrissagens, vários golpes e
habilidades) o corpo se abaixa e as mãos viram para a frente e se apoiam espalmadas no chão, sem escorregar. `walk` e `run` são
tocados pela distância percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e habilidades são os do MadeInSauronEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import M as MEDIDAS, ossos, rot, euler, MAO, CURVA

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
PES = ("_e", "_d")
AP, DUR_P, AG, DUR_G, DUR_M = 6.6, .60, 11.6, .34, .30       # meia passada (unidades) e fração da volta com o pé (ou a mão) no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G)
ESP = np.diag([-1.0, 1, 1])
GARRAS = [(np.array(MEDIDAS[f"mao_garra{j}"]["c"]) + rot(*MEDIDAS[f"mao_garra{j}"]["r"]) @ (0, -.95, 0)) * (-1, 1, 1) for j in "123"]      # as pontas, no lado direito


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


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `alvo`: onde fica cada punho, preso ao tórax; `chao`: a mão espalmada no chão; `pes`: desvio de cada pé."""
    def __init__(self):
        super().__init__(); self.pes = {k: [0.0, 0.0, 0.0, 0.0] for k in PES}; self.escala = {}; self.volta = 0.0
        self.alvo = {k: PIVO["mao_e"].copy() * (-1, 1, 1) for k in PES}; self.chao = {}; self.cotovelo = {k: 0.0 for k in PES}; self.punho = {k: [0.0, 0.0, 0.0] for k in PES}; self.fecha = {k: 0.0 for k in PES}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def pe(self, qual, dx=0, dy=0, dz=0, giro=0):
        for i, a in enumerate((dx, dy, dz, giro)): self.pes[qual][i] += a
        return self
    def pescoco(self, x=0, cabeca=0, y=0, z=0):
        """Curva o pescoço todo (`x` repartido entre as quatro peças) e a cabeça; `y`/`z` vão até o focinho."""
        for o, w in (("pescoco_1", .3), ("pescoco_2", .28), ("pescoco_3", .24), ("pescoco_4", .18)): self.soma(o, x * w, y * w * .7, z * w * .4)
        return self.soma("cabeca", cabeca, y * .3, z * .6)
    def boca(self, a): return self.soma("mandibula", -a)
    def cauda(self, f, base=0, amp=1.2, lado=4.0, y=0):
        """Uma onda que corre da raiz à ponta; `base` negativo ergue, `y` encurva toda para o lado."""
        for i in range(6): self.soma(f"cauda{i + 1}", base * (1.5, 1.2, 1, .9, .8, .6)[i] / 6 + amp * onda(f * 2, .7 * i) * (.6 + .12 * i), y / 6 + lado * onda(f, .62 * i) * (.45 + .17 * i))
        return self
    def mao(self, k, alvo, w=1.0):
        """Leva o punho `k` até `alvo` = (para fora, altura, z), nas medidas do modelo parado."""
        self.alvo[k] = self.alvo[k] * (1 - w) + np.array(alvo, float) * w; return self
    def maos(self, alvo, w=1.0):
        for k in PES: self.mao(k, alvo, w)
        return self
    def move(self, k, x=0, y=0, z=0): self.alvo[k] = self.alvo[k] + np.array([x, y, z], float); return self
    def vira(self, k, gira=0, dobra=0, abre=0):
        """O punho: `gira` leva a palma de dentro para trás e para o chão, `dobra` ergue os dedos para a frente, `abre` os afasta do corpo."""
        for i, a in enumerate((dobra, gira, abre)): self.punho[k][i] += a
        return self
    def apoia(self, k, x, z, w=1.0, y=0.0, solta=0.0, dedo=0.0):
        """A mão espalmada no chão em (x para fora, z), dedos para a frente; `solta` ergue o punho sobre os dedos, `y` a tira do chão."""
        self.chao[k] = (np.array([x, y, z], float), w, solta, dedo); return self
    def quatro(self, w=1.0, z=-15.0, x=7.6, baixa=6.0, inclina=17.0):
        """Semi-quadrúpede: o corpo desce, o peito inclina, a cabeça continua olhando em frente e as duas mãos vão ao chão."""
        self.soma("corpo", -inclina * w, 0, 0, 0, -baixa * w, 1.5 * w); self.soma("torax", -2 * w); self.pescoco(inclina * .75 * w, inclina * .35 * w); self.cauda(0, inclina * 1.0 * w, 0, 0)
        for k in PES: self.apoia(k, x, z, w)
        return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3)
        return A @ rot(*v[:3]), V + A @ (PIVO[osso] - base + v[3:])
    def _soma(self, osso, R): self.soma(osso, *euler(R))

    def resolve_bracos(self):
        T, VT = self.mundo("torax"); PALMA = rot(MAO, 0, 0); DEDO = PALMA @ rot(0, 0, CURVA)
        for k in PES:
            s = 1 if k == "_d" else -1; E = (lambda R: R) if k == "_e" else (lambda R: ESP @ R @ ESP); br, an, ma = "braco" + k, "antebraco" + k, "mao" + k; p = VT + T @ (PIVO[br] - PIVO["torax"])
            alvo = VT + T @ (self.alvo[k] * (s, 1, 1) - PIVO["torax"]); w = 0
            if k in self.chao:
                # `q` + 3 para a frente é onde fincam as pontas das garras; os dedos sobem delas até o punho
                q, w, solta, dedo = self.chao[k]; e = 20 + .55 * solta - dedo; H = E(rot(-solta, 0, 0) @ rot(0, -90, 0) @ PALMA.T); F = E(rot(-e, 0, 0) @ rot(0, -90, 0) @ rot(0, 0, -90) @ DEDO.T)
                nos = PIVO["dedos" + k] - PIVO[ma]; g = math.radians(e); punho = q * (s, 1, 1) + (0, .75 + 6.6 * math.sin(g), 6.6 * math.cos(g) - 3) - H @ nos; w = suave(w); alvo = alvo * (1 - w) + punho * w
            a, b = PIVO[an] - PIVO[br], PIVO[ma] - PIVO[an]; r = a + b; x, y, z = self.punho[k]; vira = E(rot(x, 0, 0) @ rot(0, -y, 0) @ rot(0, 0, -z)); fecha = E(DEDO @ rot(0, 0, self.fecha[k]) @ DEDO.T)
            for _ in range(9):      # solta, a mão nunca atravessa o chão: o punho sobe até as garras rasparem nele
                cot = menor(T @ r, alvo - p) @ T @ (a - r * (a @ r) / (r @ r))
                if self.cotovelo[k]: cot = eixo(alvo - p, self.cotovelo[k] * s) @ cot      # + abre o cotovelo para fora
                R1, R2 = dobra(p, alvo, a, b, cot); L, D = R2 @ vira, fecha
                if w: G = entre(L, H, w); D = entre(D, H.T @ F, w); L = G
                baixo = min((p + R1 @ a + R2 @ b + L @ (PIVO["dedos" + k] - PIVO[ma] + D @ (g_ * (s, 1, 1) - PIVO["dedos" + k])))[1] for g_ in GARRAS)
                if baixo > .35 or w > .999: break
                alvo = alvo + (0, .45 - baixo, 0)
            self._soma(br, T.T @ R1); self._soma(an, R1.T @ R2)
            self._soma(ma, R2.T @ L); self._soma("dedos" + k, D)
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


def K(t, *ks): return float(curva(t, *ks))


def base(t, f=None, r=1.0):
    """Respiração e um leve balanço em tudo: o corpo de onde as outras poses partem."""
    f = t / 4 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f * 2, a)
    p.soma("corpo", .5 * o(.4), 0, r * .7 * onda(f), r * .4 * onda(f, .2), .4 * o(.5), 0); p.soma("torax", .8 * o()); p.pescoco(3.0 * o(.9), -2.2 * o(1.3), r * 5 * onda(f, 1.1), r * 2 * onda(f, 2)); p.boca(1.5 + 1.8 * o(1.4))
    for k, d in zip(PES, (0, 1.1)): p.move(k, .4 * o(.6 + d), .5 * o(.2 + d), .8 * o(1.1 + d)); p.vira(k, 0, 4 * o(1.5 + d)); p.fecha[k] += 5 * r + 6 * o(2 + d)
    return p.cauda(f, 0, r, 4.5 * r)
def passo(p, k, t, a, b, alto=3.0): h = morro(t, a, b); return p.pe(k, 0, alto * h, 0, -26 * h)
def impacto(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 7) * math.cos((t - t0) * 24) if t >= t0 else 0.0


# =================================================== parado e andando ===================================================
def idle(t):
    p = base(t); s = linha(t, (1.7, 0), (2.15, 1), (2.8, 1), (3.3, 0)); a = linha(t, (.5, 0), (.8, 1), (1.1, 1), (1.45, 0))
    # fareja o ar de um lado e estala os dedos das duas mãos, um pouco depois da outra
    p.pescoco(7 * s, 5 * s + 2 * s * onda(t * 3), -20 * s, -6 * s); p.boca(5 * morro(t, 2.1, 2.9))
    for k, d in (("_e", 0), ("_d", .16)): q = linha(t - d, (.5, 0), (.8, 1), (1.1, 1), (1.45, 0)); p.fecha[k] += 38 * q; p.vira(k, 14 * q, 8 * q); p.move(k, 0, 1.0 * q, -.8 * q)
    return p


def ciclo(p, k, f, meia, chao, ergue, centro, bico):
    """Um pé na volta `f`: no chão vai para trás na velocidade do corpo, soltando o calcanhar; no ar volta para a frente em arco."""
    f %= 1
    if f < chao: u = f / chao; p.pe(k, 0, .055 * bico * max(0, u - .62) / .38, centro - meia + 2 * meia * u, -bico * .55 * max(0, (u - .62) / .38) ** 1.4 + 9 * max(0, 1 - u * 6)); return
    u = (f - chao) / (1 - chao); h = math.sin(math.pi * u ** .8); v = 2 * meia / chao * (1 - chao); a, b = centro + meia, centro - meia
    z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(k, 0, ergue * h + .055 * bico * (1 - u) ** 2, z, curva(u, (0, -bico * .55), (.3, -bico), (.68, -bico * .25), (.88, 14), (1, 9)))


def walk(t):
    """De pé, pesado: o quadril gira com a perna, o peito compensa, a cabeça fica firme e as mãos balançam de lado."""
    f = t / 1.6; p = base(t, f, .35)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AP, DUR_P, 4.4, 0, 44)
    p.soma("corpo", -2 + 1.2 * onda(2 * f, 1.1), 0, 0, 1.0 * onda(f, -1.2), -1.3 + .8 * onda(2 * f, .5), 0); p.soma("bacia", 0, 6 * onda(f, 1.75), 2.5 * onda(f, -1.2)); p.soma("torax", 1.2 * onda(2 * f, 1.8), -6 * onda(f, 1.75), -1.5 * onda(f, -1.2))
    p.pescoco(2 + 3.5 * onda(2 * f, 2.2), 1 - 3 * onda(2 * f, 2.6), 6 * onda(f, 1.75), 0)
    for k, s in (("_e", 1), ("_d", -1)): o = s * onda(f, 1.75); p.move(k, .4 * abs(o), 1.0 * abs(o), 4.0 * o); p.vira(k, 0, 10 * s * onda(f, 2.6)); p.fecha[k] += 8
    return p.cauda(f, -3, 1, 6)


def run(t):
    """O galope, semi-quadrúpede: as pernas empurram quase juntas, o corpo se estica e cai sobre as mãos espalmadas, que o puxam."""
    f = t / .8; p = Pose()
    for k, fase in (("_e", 0), ("_d", .11)): ciclo(p, k, f - fase, AG, DUR_G, 8.5, -1.5, 66)
    a = onda(f, .55)       # + peito alto, com as mãos no ar; - peito baixo, com elas no chão
    p.soma("corpo", -15.5 + 6.5 * a, 0, 0, 0, -5.6 + 1.5 * onda(f, 2.4) + .9 * onda(2 * f, .6), 0); p.soma("bacia", -5 * onda(f, 1.0)); p.soma("torax", -2 + 3 * onda(f, .9))
    p.pescoco(9 - 8 * onda(f, 1.0), 8 - 3 * onda(f, 1.5)); p.boca(9 + 6 * onda(f, 1.2))
    meia = DUR_M * PASSADA["run"] / 2
    for k, fase in (("_e", .50), ("_d", .61)):
        g = (f - fase) % 1; c = -9.0
        if g < DUR_M: u = g / DUR_M; p.apoia(k, 7.4, c - meia + 2 * meia * u, 1, 0, 58 * max(0, (u - .5) / .5) ** 1.3); continue
        u = (g - DUR_M) / (1 - DUR_M); v = 2 * meia / DUR_M * (1 - DUR_M); h = math.sin(math.pi * u ** .85); A, B = c + meia, c - meia
        p.apoia(k, 7.4 + .5 * h, A * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + B * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u), 1, 7.0 * h, K(u, (0, 58), (.35, 74), (.75, 12), (1, 0)), K(u, (0, 0), (.4, -58), (.8, 14), (1, 0)))
    return p.cauda(f, 10, 4, 3)


def jump(t):
    """O salto: estica-se inteiro ao sair do chão e, no ar, recolhe as pernas e estende as mãos para onde vai cair."""
    p = Pose(); e = K(t, (0, 0), (.14, 1), (.34, .35), (.75, 0)); r = linha(t, (.16, 0), (.60, 1))
    p.soma("corpo", 16 * e - 8 * r); p.soma("torax", 5 * e - 2 * r); p.pescoco(-8 * e + 6 * r, -6 * e + 4 * r); p.boca(6 + 10 * e)
    for k, s in (("_e", 0), ("_d", 1)): p.mao(k, (8.6, 13, -13 - 2 * s), r); p.move(k, .5 * e, -1.0 * e, 5 * e); p.vira(k, 80 * r, 26 * r - 14 * e); p.fecha[k] -= 30 * r; p.pe(k, 0, 1.0 * e + 7.0 * r, 5 * e - 1.5 * r + 1.5 * s * r, -44 * e - 22 * r)
    return p.cauda(0, -6 * e - 6 * r, 0, 0)


def land(t):
    """Aterrissa: as mãos e os pés tocam o chão em 0,1 s, o corpo afunda de quatro e se ergue."""
    p = Pose(); q = K(t, (0, .75), (.10, 1), (.24, 1.12), (.50, .9), (.80, .3), (1.1, 0)); ar = linha(t, (0, 1), (.10, 0)); m = linha(t, (0, .9), (.08, 1), (.52, 1), (.80, 0)); i = impacto(t, .10)
    p.quatro(0); p.soma("corpo", -17 * q, 0, 0, 0, -7 * q + 6 * ar - .6 * i, 1.5 * q); p.soma("torax", -3 * q); p.pescoco(11 * q - 6 * i, 7 * q + 5 * i); p.boca(10 * q); p.cauda(0, 20 * q - 14 * i, 0, 0)
    for k in PES: p.apoia(k, 8.4, -12, m, 7 * ar, 30 * linha(t, (.5, 0), (.8, 1))); p.pe(k, 0, 5 * ar, 0, -14 * ar)
    return p


def dash(t):
    """A investida: encolhe de quatro, dispara em 0,25 s com chifres à frente e freia com as mãos cravadas no chão em 0,7 s."""
    p = Pose(); a = linha(t, (0, 0), (.20, 1), (.30, 0)); v = linha(t, (.22, 0), (.36, 1), (.58, 1), (.70, 0)); q = linha(t, (.56, 0), (.70, 1), (.82, 1), (1.13, 0)); i = impacto(t, .70)
    p.soma("corpo", -19 * a - 13 * v - 18 * q, 0, 0, 0, -8 * a - 5 * v - 7.5 * q - .5 * i, 5 * a - 5 * v - 1.5 * q); p.soma("torax", -2 * a - 4 * v - 2 * q); p.pescoco(24 * a - 24 * v + 10 * q - 5 * i, 2 * a - 20 * v + 9 * q); p.boca(8 * a + 4 * v + 20 * q)
    for k, d in (("_e", 0), ("_d", 1)):
        chao = max(a, q) if v < .5 else q; p.apoia(k, 7.8, -11 - 1.5 * d - 3 * q, chao, 0, 24 * a); p.mao(k, (7.6, 15, 3), v); p.vira(k, 10 * v, -34 * v); p.fecha[k] += 30 * v
        p.pe(k, 0, 5.5 * v + 1.5 * morro(t, .20, .34), 12 * v * (1 if d else .75) - 3 * q * d, -62 * v)
    return p.cauda(0, 20 * a + 15 * v + 24 * q - 12 * i, 0, 0)


def dazed(t):
    """A investida acabou de cabeça num bloco denso: do voo é jogado para trás, senta-se quase, com a cabeça rodando e os braços bambos, e aos 1,7 s a sacode e volta a si."""
    p = Pose(); v = linha(t, (0, 1), (.16, 0)); r = linha(t, (0, 0), (.16, 1), (.42, .25), (.60, 0)); g = linha(t, (.25, 0), (.55, 1), (1.50, 1), (1.80, 0)); s = linha(t, (1.55, 0), (1.68, 1), (1.95, 1), (2.12, 0)) * onda((t - 1.55) / .19)
    x, y = onda(t / .82), onda(t / .82, math.pi / 2); i = impacto(t, .05, 1.3)
    p.soma("corpo", -13 * v + 17 * r - 4 * g + 2 * y * g, 3 * x * g, 3.5 * x * g, .8 * x * g, -5 * v - 2.5 * r - 3.2 * g - .5 * i, -5 * v + 5 * r + 1.5 * g); p.soma("torax", -4 * v + 6 * r - 4 * g, 0, 2.5 * x * g)
    p.pescoco(-24 * v + 26 * r - 12 * g + 7 * y * g + 5 * i, -20 * v + 8 * r - 12 * g + 5 * y * g, 15 * x * g + 20 * s, 15 * x * g + 13 * s); p.boca(4 * v + 26 * r + 17 * g)
    for k, d in (("_e", 0), ("_d", 1)):
        o = -1 if d else 1; p.mao(k, (7.6, 15, 3), v); p.mao(k, (12.5, 21, -11), r * (1 - v)); p.mao(k, (8.6 + .9 * o * x, 10.6 + .5 * y, -9.0 + 1.2 * o * x), g); p.vira(k, 10 * v + 50 * r + 14 * g, -34 * v + 20 * r - 16 * g); p.fecha[k] += 30 * v - 26 * r + 12 * g
        p.pe(k, 0, 5.5 * v, 12 * v * (1 if d else .75), -62 * v)
    p.pe("_d", -1.2 * linha(t, (.16, 0), (.34, 1), (1.85, 1), (2.10, 0)), 2.6 * morro(t, .16, .36) + 2 * morro(t, 1.85, 2.12), 5 * linha(t, (.16, 0), (.36, 1), (1.85, 1), (2.12, 0)))
    p.pe("_e", 1.0 * linha(t, (.62, 0), (.82, 1), (1.62, 1), (1.84, 0)), 1.8 * morro(t, .62, .82) + 1.6 * morro(t, 1.62, 1.84), -2.5 * linha(t, (.62, 0), (.82, 1), (1.62, 1), (1.84, 0)))
    return p.cauda(0, 15 * v - 10 * r + 13 * g, 0, 0, 9 * x * g)


# ======================================================== golpes ========================================================
def attack_bite(t):
    """Arma o pescoço em S, dá o bote com um passo e fecha a mandíbula em 0,55 s; sacode a presa e solta."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.30, v[0]), (.52, v[1]), (.66, v[2]), (.88, v[3]), (1.15, 0)); s = linha(t, (.56, 0), (.64, 1), (.86, 1), (.98, 0)) * onda((t - .56) / .17)
    p.soma("corpo", k(7, -15, -14, -9), 0, 0, 0, k(-2.5, -3.5, -3.5, -2), k(4.5, -8, -7.5, -4)); p.soma("torax", k(5, -6, -6, -3)); p.pescoco(k(34, -36, -31, -15), k(-34, 41, 35, 17), 20 * s, 14 * s); p.boca(linha(t, (0, 0), (.28, 26), (.46, 44), (.55, -3), (.9, -2), (1.1, 0)))
    for l, d in (("_e", 0), ("_d", 1)): p.mao(l, (7.4 + k(1.6, 2.2, 1.6, .5), 12.7 + k(2.5, 3.4, 2.5, 1), -8.5 + k(3.4, -3.2, -2.4, -1))); p.vira(l, k(10, 50, 44, 16), k(-14, 26, 20, 6)); p.fecha[l] = k(18, -26, 10, 6)
    p.pe("_e", 0, 3.4 * morro(t, .30, .52) + 2.4 * morro(t, .90, 1.13), -8 * linha(t, (.30, 0), (.52, 1), (.90, 1), (1.13, 0)), -22 * morro(t, .30, .52)); p.pe("_d", 0, 0, 0, -20 * linha(t, (.36, 0), (.55, 1), (.80, 1), (1.05, 0)))
    return p.cauda(0, k(-6, 13, 12, 7), 0, 0, 14 * s * .5)


def attack_horns(t):
    """Abaixa-se de quatro com os chifres à frente, arranca com as pernas em 0,7 s e joga a cabeça para o alto em 0,85 s."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.42, v[0]), (.54, v[0]), (.70, v[1]), (.86, v[2]), (1.02, v[3]), (1.40, 0)); m = linha(t, (.10, 0), (.34, 1), (.70, 1), (.80, 0))
    p.soma("corpo", k(-19, -20, 11, 13), 0, 0, 0, k(-8, -7, -2, -1.5), k(6, -14, -11, -6)); p.soma("torax", k(-3, -5, 7, 6)); p.pescoco(k(-13, -24, 34, 30), k(-32, -23, 34, 24)); p.boca(k(6, 4, 30, 34))
    r = .5 * onda((t - .3) / .12) * linha(t, (.30, 0), (.38, 1), (.5, 1), (.58, 0)); p.pescoco(0, 0, 8 * r, 6 * r)
    for l, d in (("_e", 0), ("_d", 1)): p.apoia(l, 8.2, -10.5 - 2 * d, m, 0, 34 * linha(t, (.54, 0), (.70, 1))); a = linha(t, (.70, 0), (.88, 1), (1.0, 1), (1.32, 0)); p.mao(l, (10.0, 19, -13), a); p.vira(l, 60 * a, 40 * a); p.fecha[l] = -28 * a
    p.pe("_d", 0, 3 * morro(t, .54, .70) + 2.2 * morro(t, 1.14, 1.38), -12 * linha(t, (.54, 0), (.70, 1), (1.14, 1), (1.38, 0))); p.pe("_e", 0, 0, 0, -26 * linha(t, (.54, 0), (.70, 1), (.90, 1), (1.2, 0)))
    return p.cauda(0, k(24, 14, -8, -10), 0, 0)


def attack_claw(t):
    """Ergue-se torcendo para a direita com a garra no alto e a desce de fora para dentro em 0,6 s, até quase o chão."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.36, v[0]), (.60, v[1]), (.72, v[2]), (.90, v[3]), (1.15, 0)); r = PIVO["mao_d"]
    p.soma("corpo", k(12, -15, -18, -8), k(-8, 9, 13, 5), k(-4, 5, 6, 2), 0, k(-1, -4, -5, -2), k(2.5, -11, -11, -5)); p.soma("torax", k(5, -7, -8, -3), k(-15, 17, 23, 9), k(-5, 4, 5, 2)); p.pescoco(k(6, 4, 7, 4), k(-14, 16, 17, 6), k(17, -15, -24, -9)); p.boca(k(16, 32, 24, 8))
    p.mao("_d", curva(t, (0, r), (.16, (10.5, 18, -8)), (.36, (11.0, 33, -10)), (.48, (9.0, 31, -18)), (.60, (5.0, 20, -21)), (.70, (-1.0, 14, -17)), (.90, (3.0, 11, -12)), (1.15, r))); p.vira("_d", k(70, 74, 60, 20), k(30, 20, -12, -4), k(10, 0, -20, -6)); p.cotovelo["_d"] = k(24, 16, 6, 0); p.fecha["_d"] = k(-32, -14, 34, 16)
    p.mao("_e", (7.4 + k(.6, 1.8, 2, .8), 12.7 + k(1, 2.6, 3, 1), -8.5 + k(-3, 4, 5, 2))); p.vira("_e", k(20, 0, 0, 0), k(10, -18, -20, -8)); p.fecha["_e"] = k(10, 26, 26, 10)
    p.pe("_d", 0, 3.6 * morro(t, .36, .58) + 2.4 * morro(t, .92, 1.13), -12 * linha(t, (.36, 0), (.58, 1), (.92, 1), (1.13, 0)), -20 * morro(t, .36, .58)); p.pe("_e", 0, 0, 0, -18 * linha(t, (.42, 0), (.62, 1), (.80, 1), (1.05, 0)))
    return p.cauda(0, k(-4, 13, 16, 7), 0, 0, k(10, -16, -20, -6))


def attack_tail(t):
    """De costas para a presa: crava as mãos no chão, recolhe a cauda para a esquerda e a varre até a direita, no meio em 0,8 s."""
    p = Pose(); q = linha(t, (.08, 0), (.40, 1), (1.02, 1), (1.40, 0)); y = -K(t, (0, 0), (.46, 34), (.60, 30), (.80, -8), (.94, -42), (1.06, -46), (1.45, 0)); r = -K(t, (0, 0), (.46, 60), (.62, 78), (.80, 12), (.94, -56), (1.08, -72), (1.26, -22), (1.45, 0))
    p.soma("corpo", -15 * q, .55 * y, .10 * y, 0, -6 * q, 1.5 * q); p.soma("bacia", 0, .40 * y, .12 * y); p.soma("torax", -2 * q, -.45 * y); p.pescoco(9 * q, 6 * q, .75 * y, 0); p.boca(18 * morro(t, .4, 1.2)); p.cauda(0, 21 * q, 0, 0, r)
    for l, s in (("_e", -1), ("_d", 1)): p.apoia(l, 9.2, -10.5 + 1.8 * s, linha(t, (.10, 0), (.36, 1), (1.05, 1), (1.32, 0)))
    p.pe("_e", 1.2 * -q, 3 * morro(t, .12, .38) + 2.4 * morro(t, 1.12, 1.4), 3 * linha(t, (.12, 0), (.38, 1), (1.12, 1), (1.4, 0))); p.pe("_d", 1.2 * q, 3 * morro(t, .50, .74) + 2.4 * morro(t, 1.2, 1.43), -3 * linha(t, (.50, 0), (.74, 1), (1.2, 1), (1.43, 0)))
    return p


def empina(p, w, alto=1.0):
    """De pé sobre as pernas, peito aberto e mãos para o alto."""
    p.soma("corpo", 24 * w, 0, 0, 0, 1.0 * w, 1.0 * w); p.soma("torax", 7 * w); p.pescoco(-7 * w, -17 * w); p.cauda(0, -26 * w, 0, 0)
    for k in PES: p.mao(k, (10.5, 30 * alto, -15), min(1, max(0, w))); p.vira(k, 78 * w, 34 * w); p.cotovelo[k] += 16 * w; p.fecha[k] -= 26 * w
    return p
def attack_stomp(t):
    """Empina com um rugido e despenca com as duas mãos em 1 s; o chão responde pelo corpo todo."""
    p = Pose(); w = K(t, (0, 0), (.20, -.15), (.62, 1), (.80, 1.05), (1.0, 0)) if t < 1 else 0; q = linha(t, (.84, 0), (1.0, 1), (1.34, 1), (1.76, 0)); i = impacto(t, 1.0); tr = treme(t, 7) * linha(t, (.45, 0), (.6, 1), (.8, 1), (.9, 0))
    empina(p, w); p.soma("corpo", -19 * q, 0, 0, 0, -8 * q - .8 * i - 3 * max(0, -w * 6), 1.5 * q); p.soma("torax", -4 * q); p.pescoco(11 * q - 9 * i + tr, 9 * q + 6 * i, 0, 2 * tr); p.boca(34 * linha(t, (.3, 0), (.55, 1), (.88, 1), (1.0, .35), (1.5, 0))); p.cauda(0, 24 * q - 16 * i, 0, 0)
    for k in PES: p.apoia(k, 8.6, -13, linha(t, (.80, 0), (.99, 1), (1.40, 1), (1.70, 0)), 0, 0); p.fecha[k] += -10 * q
    for k, s in (("_e", -1), ("_d", 1)): p.pe(k, s * 1.4 * linha(t, (.1, 0), (.35, 1), (1.5, 1), (1.76, 0)), 2 * morro(t, .1, .35) + 1.8 * morro(t, 1.5, 1.76), 0)
    return p


# ====================================================== habilidades =====================================================
def skill_flame(t):
    """Sopro de fogo: enche o peito para trás (1 s), crava as mãos no chão e sopra de 1,1 a 2,9 s, varrendo de um lado ao outro."""
    p = Pose(); a = linha(t, (0, 0), (.62, 1), (.90, 1.06), (1.10, 0)); q = linha(t, (.88, 0), (1.10, 1), (2.95, 1), (3.50, 0)); s = linha(t, (1.10, 0), (1.35, 1), (2.65, 1), (2.95, 0)) * onda((t - 1.10) / 1.8); tr = treme(t, 6) * linha(t, (1.08, 0), (1.2, 1), (2.85, 1), (3.0, 0)); f = morro(t, 2.98, 3.5)
    p.soma("corpo", 13 * a - 17 * q, 4 * s, 0, 0, -1.5 * a - 6.5 * q + .12 * tr, 3 * a + 1.0 * q); p.soma("torax", 8 * a - 3 * q, 6 * s)
    p.pescoco(26 * a - 7 * q + .5 * tr + 5 * f, -21 * a + 23 * q + .6 * tr + 6 * f, 44 * s, 5 * s); p.boca(5 * a + 40 * q + 1.5 * tr); p.cauda(t / 1.8, -9 * a + 21 * q, .6, 2, -14 * s)
    for k in PES: p.apoia(k, 8.8, -12, linha(t, (.86, 0), (1.08, 1), (3.0, 1), (3.4, 0))); p.mao(k, (10.2, 16, -5), min(1, a) if t < 1.1 else 0); p.vira(k, 30 * a, -10 * a); p.fecha[k] = -24 * a
    p.pe("_e", -1.2 * q, 2.4 * (morro(t, .82, 1.08) + morro(t, 3.1, 3.4)), 0); p.pe("_d", 1.2 * q, 2.2 * (morro(t, .9, 1.12) + morro(t, 3.2, 3.5)), 0)
    return p


def skill_fireballs(t):
    """Três cusparadas (0,95 s, 1,4 s e 1,85 s): a cada uma recolhe o pescoço e o estala para a frente; a última sai com o corpo todo."""
    p = base(t, t / 2.5, .3); w = linha(t, (0, 0), (.35, 1), (2.0, 1), (2.45, 0)); p.soma("corpo", -2 * w, 0, 0, 0, -2 * w, 0)
    for h, g, ini in ((.95, 1.0, .40), (1.40, 1.0, 1.08), (1.85, 1.55, 1.53)):
        c = lambda *v: K(t, (ini, 0), (h - .12, v[0]), (h, v[1]), (h + .10, v[2]), (h + .36, 0)) * g if ini < t < h + .36 else 0.0
        p.soma("corpo", c(5, -7, -5), 0, 0, 0, c(-1.2, -.8, 0), c(2.5, -3.5, -2.2)); p.soma("torax", c(4, -5, -3)); p.pescoco(c(25, -22, -13), c(-23, 28, 15)); p.boca(c(9, 34, 26) if g == 1 else c(6, 25, 20)); p.cauda(0, c(-6, 9, 5), 0, 0)
        for k in PES: p.move(k, c(.7, 1.2, .8), c(1.6, 1.0, .6), c(-2.2, 3.0, 2)); p.vira(k, c(24, 10, 4), c(16, -14, -8)); p.fecha[k] += c(26, -26, -12)
    a = linha(t, (.08, 0), (.36, 1), (2.1, 1), (2.42, 0)); h = morro(t, .08, .36) + morro(t, 2.1, 2.42); p.pe("_e", -1.0 * a, 2.6 * h, -4.5 * a, -18 * h); p.pe("_d", 1.0 * a, 0, 3.0 * a, -10 * a)
    return p


def skill_quake(t):
    """Terremoto: bate um pé (0,65 s) e o outro (1,25 s), empina rugindo e desaba com as mãos no chão em 2,3 s."""
    p = Pose(); w = K(t, (1.38, 0), (1.86, 1.0), (2.08, 1.08), (2.30, 0)) if 1.38 < t < 2.3 else 0; q = linha(t, (2.10, 0), (2.30, 1), (2.62, 1), (3.15, 0)); i = impacto(t, 2.30, 1.2) + impacto(t, .65, .7) + impacto(t, 1.25, .7); tr = treme(t, 7) * linha(t, (1.65, 0), (1.8, 1), (2.05, 1), (2.2, 0))
    for k, s, a, b in (("_d", 1, .18, .65), ("_e", -1, .78, 1.25)):
        u = math.sin(math.pi * ((t - a) / (b - a)) ** .62) if a < t < b else 0; p.pe(k, 1.2 * s * u, 10 * u, -5 * u, 14 * u); p.soma("corpo", 4 * u, 0, 7 * s * u, -s * 1.8 * u, .4 * u, 0); p.pescoco(3 * u, 2 * u, 0, -7 * s * u); p.cauda(0, 0, 0, 0, 14 * s * u)
        for l in PES: p.move(l, 1.8 * u, 3 * u, -2 * u); p.vira(l, 40 * u, 18 * u); p.fecha[l] -= 20 * u
    empina(p, w); p.soma("corpo", -20 * q, 0, 0, 0, -8.5 * q - 1.0 * i, 1.5 * q); p.soma("torax", -4 * q); p.pescoco(12 * q - 6 * i + tr, 9 * q + 4 * i, 0, 2 * tr); p.boca(12 * linha(t, (.3, 0), (.6, 1), (1.3, 1), (1.5, 0)) + 38 * linha(t, (1.5, 0), (1.75, 1), (2.2, 1), (2.6, .4), (3.0, 0))); p.cauda(0, 24 * q - 14 * i, 0, 0)
    for k in PES: p.apoia(k, 9.0, -13, linha(t, (2.08, 0), (2.29, 1), (2.70, 1), (3.08, 0)))
    return p


def skill_pull(t):
    """Atração: estende as mãos, puxa o ar com a boca aberta e em 1,6 s fecha as garras e as arranca para o peito."""
    p = base(t, t / 3, .3); e = linha(t, (0, 0), (.42, 1), (1.42, 1), (1.62, 0)); a = K(t, (1.40, 0), (1.62, 1), (1.90, .85), (2.35, .5), (2.95, 0)) if t > 1.4 else 0; g = linha(t, (.3, 0), (1.45, 1), (1.6, 0)); tr = treme(t, 6) * g
    p.soma("corpo", -8 * e + 13 * a, 0, .25 * tr, 0, -3.5 * e - 1.5 * a, -3 * e - 2 * g + 4.5 * a); p.soma("torax", -5 * e + 8 * a); p.pescoco(-13 * e + 22 * a + .6 * tr, 16 * e - 19 * a + .5 * tr, 3 * onda(t * 1.3) * e, 0); p.boca(38 * e + 2 * tr + 4 * a); p.cauda(t / 1.5, 12 * e - 10 * a, 1, 3)
    for k, s in (("_e", 0), ("_d", 1)):
        o = onda(t * 1.3, 1.6 * s) * e; r = PIVO["mao_d"]; z = max(0, 1 - e - a); p.alvo[k] = (r * z + np.array((8.4, 20.5, -20.5)) * e + np.array((4.6, 17, -10.5)) * a) / (z + e + a) + (0, .8 * o, .4 * tr); p.vira(k, 86 * e + 10 * a, 62 * e - 14 * a, 0); p.fecha[k] = -30 * e + 10 * o + 62 * a; p.cotovelo[k] = 18 * a
    h = morro(t, .05, .36) + morro(t, 2.5, 2.9); m = linha(t, (.05, 0), (.36, 1), (2.5, 1), (2.9, 0)); p.pe("_e", -1.0 * m, 2.6 * h, -5.5 * m, -18 * h); p.pe("_d", 1.0 * m, 0, 3 * m, -12 * m)
    return p


def skill_push(t):
    """Repulsão: encolhe-se com as garras cruzadas no peito e em 0,9 s abre tudo de uma vez, com um rugido."""
    p = Pose(); c = linha(t, (0, 0), (.55, 1), (.78, 1.08), (.90, 0)); b = K(t, (.76, 0), (.90, 1), (1.04, 1.12), (1.45, .95), (2.25, 0)) if t > .76 else 0; tr = treme(t, 6) * (c * .7 + linha(t, (.9, 0), (1.0, 1), (1.5, 1), (1.9, 0)))
    p.soma("corpo", -12 * c + 13 * b, 0, .2 * tr, 0, -6.5 * c - 1.0 * b, 3 * c - 2 * b); p.soma("torax", -8 * c + 9 * b); p.pescoco(-20 * c + 4 * b + .5 * tr, -26 * c + 7 * b + .6 * tr); p.boca(4 * c + 42 * b + 1.5 * tr); p.cauda(0, 8 * c - 14 * b, 0, 0, 0)
    for k, s in (("_e", 0), ("_d", 1)): r = PIVO["mao_d"]; z = max(0, 1 - c - min(1, b)); p.alvo[k] = (r * z + np.array((1.6 - .4 * s, 18.5 + 2.4 * s, -15.5 - 1.6 * s)) * c + np.array((17.5, 24, -8)) * b) / (z + c + b); p.vira(k, 30 * c + 70 * b, 34 * c + 30 * b, 40 * b); p.fecha[k] = 46 * c - 36 * b; p.cotovelo[k] = 20 * c + 10 * b
    m = linha(t, (.72, 0), (.90, 1), (1.85, 1), (2.2, 0)); h = morro(t, .72, .90) + morro(t, 1.85, 2.2); p.pe("_e", -2.2 * m, 1.8 * h, -3 * m); p.pe("_d", 2.2 * m, 1.6 * morro(t, .74, .92) + 2 * morro(t, 1.9, 2.25), 2 * m)
    return p


def skill_thunder(t):
    """Trovão: ruge para o céu de braços abertos (0,4 a 1,8 s) e em 2 s crava os dois punhos no chão, chamando os raios."""
    p = Pose(); a = linha(t, (0, 0), (.46, 1), (1.72, 1), (1.98, 0)); q = linha(t, (1.78, 0), (2.0, 1), (2.32, 1), (2.85, 0)); i = impacto(t, 2.0, 1.1); tr = treme(t, 7) * linha(t, (.45, 0), (.7, 1), (1.6, 1), (1.8, 0)); s = a * onda(t / 1.1)
    p.soma("corpo", 13 * a - 19 * q, 0, .25 * tr, 0, -1.0 * a - 8 * q - .8 * i, a + 1.5 * q); p.soma("torax", 7 * a - 4 * q); p.pescoco(24 * a + 9 * q - 8 * i + tr, 30 * a + 9 * q + 5 * i, 5 * s, 3 * s + tr); p.boca(40 * a + 14 * q); p.cauda(t / 2, -12 * a + 24 * q - 12 * i, 1 * a, 3 * a)
    for k, d in (("_e", 0), ("_d", 1)): p.mao(k, (15.0, 28 + 1.2 * onda(t / 1.1, d), -8), a); p.vira(k, 96 * a, 40 * a, 30 * a); p.cotovelo[k] = 12 * a; p.fecha[k] = -30 * a + 8 * a * onda(t / .7, d); p.apoia(k, 8.6, -13, linha(t, (1.78, 0), (1.99, 1), (2.42, 1), (2.80, 0)))
    m = linha(t, (.1, 0), (.4, 1), (2.5, 1), (2.84, 0)); h = morro(t, .1, .4) + morro(t, 2.5, 2.84); p.pe("_e", -1.6 * m, 2.4 * h, -2 * m); p.pe("_d", 1.6 * m, 2 * morro(t, .2, .46) + 2 * morro(t, 2.55, 2.87), 1.5 * m)
    return p


CHAMADAS = (1.2, 2.0, 2.8, 3.6, 4.4)
def skill_meteors(t):
    """Meteoros: canta para o céu e, a cada chamada (1,2 s e depois a cada 0,8 s), puxa um do alto com uma garra e bate o pé."""
    p = base(t, t / 5.4, .3); a = linha(t, (0, 0), (.60, 1), (4.75, 1), (5.35, 0)); tr = treme(t, 5) * a; c = {k: 0.0 for k in PES}; g = 0.0; pisa = {k: 0.0 for k in PES}
    for n, h in enumerate(CHAMADAS):
        k = PES[1 - n % 2]; o = PES[n % 2]; v = K(t, (h - .40, 0), (h - .14, 1), (h, -1), (h + .12, -.8), (h + .40, 0)) if h - .4 < t < h + .4 else 0; c[k] += v; g += v
        if h - .34 < t < h: pisa[o] = math.sin(math.pi * ((t - h + .34) / .34) ** .7)
    i = sum(impacto(t, h, .55) for h in CHAMADAS if h <= t < h + .7)
    p.soma("corpo", 10 * a + 4 * g, 0, 2.5 * (pisa["_d"] - pisa["_e"]), 0, -1.5 * a + .6 * g - .8 * i, a); p.soma("torax", 6 * a + 3 * g, 6 * (c["_e"] - c["_d"])); p.pescoco(24 * a + 5 * g + .5 * tr, 27 * a + 7 * g + .5 * tr, 3 * onda(t / 1.6) * a, 4 * (c["_e"] - c["_d"])); p.boca(30 * a + 8 * g + tr); p.cauda(t / 2.7, -9 * a, 1, 4)
    for k in PES:
        v = c[k]; alto = np.array((11.5, 30, -10.5), float); p.mao(k, alto, a); p.alvo[k] = p.alvo[k] + np.array((1.2, 2.5, 1.5)) * max(0, v) + np.array((3.0, -13.5, -5.5)) * -min(0, v) * np.array((-1, 1, 1)); p.vira(k, 84 * a, (38 + 14 * max(0, v)) * a - 34 * -min(0, v)); p.fecha[k] += -26 * a + 58 * -min(0, v); p.cotovelo[k] = 14 * a
        u = pisa[k]; p.pe(k, 0, 6 * u, -3 * u, 8 * u)
    return p


def skill_leap(t):
    """O salto devastador: encolhe de quatro e dispara em 0,9 s; em 1,3 s está todo estendido no ar."""
    p = Pose(); q = linha(t, (0, 0), (.56, 1), (.76, 1.12), (.90, .3), (.98, 0)); v = linha(t, (.84, 0), (1.02, 1)); r = linha(t, (.98, 0), (1.30, 1)); tr = treme(t, 7) * linha(t, (.4, 0), (.6, 1), (.78, 1), (.86, 0))
    p.soma("corpo", -18 * q + 24 * v - 18 * r, 0, .2 * tr, 0, -10 * q + 4 * v - 2 * r, 5 * q); p.soma("torax", -3 * q + 6 * v - 6 * r); p.pescoco(17 * q - 14 * v + 4 * r + .4 * tr, 6 * q - 2 * v + .5 * tr); p.boca(8 * q + 24 * v - 8 * r); p.cauda(0, 25 * q - 14 * v + 12 * r, 0, 0)
    for k, d in (("_e", 0), ("_d", 1)): p.apoia(k, 8.2, -9.5 - 1.5 * d, linha(t, (.06, 0), (.34, 1), (.80, 1), (.92, 0)), 0, 30 * linha(t, (.7, 0), (.9, 1))); voo(p, k, v, r, d)
    return p
def voo(p, k, v, r, d, o=0.0):
    """Mãos e pés no ar: `v` estica tudo na decolagem, `r` abre as mãos à frente e recolhe as pernas."""
    p.mao(k, (9.5, 17, -4), v * (1 - r)); p.mao(k, (12.0, 20 + .8 * o, -15.5), r); p.vira(k, 82 * r, 30 * r - 16 * v * (1 - r), 14 * r); p.fecha[k] += -34 * r + 6 * o
    p.pe(k, 0, 1.0 * v * (1 - r) + (7.5 + .6 * o) * r, 6 * v * (1 - r) + (9 + 3 * d) * r, -58 * v)
def skill_leap_air(t):
    """No ar, em laço de 1 s: planando de garras abertas, com a cauda de leme."""
    f = t; p = Pose(); o = onda(f); p.soma("corpo", 6 + 1.5 * o, 0, 1.5 * onda(f, 1), 0, 2 + .6 * onda(f, .6), 0); p.pescoco(-10 + 2 * onda(f, .8), -2 - 2 * onda(f, 1.3)); p.boca(16 + 3 * onda(f, 2)); p.cauda(0, -2, 0, 0)
    for i in range(6): p.soma(f"cauda{i + 1}", 2.2 * onda(f, .7 * i), 3 * onda(f, .6 * i + 1.2))
    for k, d in (("_e", 0), ("_d", 1)): voo(p, k, 1, 1, d, onda(f, .9 * d))
    return p
def skill_leap_land(t):
    """Cai de quatro em 0,2 s, afunda, arrasta as garras e se ergue rugindo sobre o que sobrou (1,15 s)."""
    p = Pose(); ar = linha(t, (0, 1), (.20, 0)); q = linha(t, (0, .2), (.20, 1), (.75, 1), (1.12, 0)); f = K(t, (.20, 0), (.30, 1), (.60, .5), (1.0, 0)) if t > .2 else 0; w = linha(t, (.88, 0), (1.20, 1), (1.78, 1), (2.35, 0)); i = impacto(t, .20, 1.3); tr = treme(t, 7) * linha(t, (1.1, 0), (1.25, 1), (1.7, 1), (1.9, 0))
    p.soma("corpo", 6 * ar - 19 * q + 10 * w, 0, .25 * tr, 0, 2 * ar - 8 * q - 3 * f - 1.0 * i - 1.5 * w, 1.5 * q); p.soma("torax", -4 * q + 6 * w); p.pescoco(-10 * ar + 12 * q - 5 * f - 9 * i + 8 * w + .7 * tr, -2 * ar + 8 * q + 5 * i + 9 * w + .6 * tr, 7 * w * onda((t - 1.2) / .6), 0); p.boca(16 * ar + 12 * q + 42 * w + 1.5 * tr); p.cauda(0, -2 * ar + 24 * q - 15 * i - 9 * w, 0, 0)
    for k, d in (("_e", 0), ("_d", 1)):
        voo(p, k, ar, ar, d); m = linha(t, (0, 0), (.17, 1), (.80, 1), (1.08, 0)); p.apoia(k, 9.2, -13.5 + 2.0 * linha(t, (.25, 0), (.75, 1)), m, 8 * ar)
        if t > .3: p.mao(k, (14.0, 21, -9), w); p.vira(k, 84 * w, 34 * w, 26 * w); p.fecha[k] += -32 * w + 7 * w * onda(t / .5, d); p.cotovelo[k] = 12 * w
        s = 1 if d else -1; p.pe(k, s * 1.6 * linha(t, (0, 0), (.2, 1), (2.0, 1), (2.35, 0)), 1.8 * morro(t, 2.0 - .06 * d, 2.35 - .06 * d), 0)
    return p


def death(t):
    """Vacila, cai sobre as mãos, tenta erguer a cabeça uma última vez e desaba de lado. 3 s, como o BossDeath."""
    p = Pose(); s = linha(t, (0, 0), (.22, 1), (.62, 0)); q = linha(t, (.48, 0), (.86, 1)); u = morro(t, 1.0, 1.85); c = linha(t, (1.52, 0), (2.24, 1)); i = impacto(t, .86, .9) + impacto(t, 2.24, .8); tr = treme(t, 3.6) * linha(t, (.9, 0), (1.1, 1), (1.6, 1), (1.9, 0))
    p.soma("corpo", 9 * s - 18 * q * (1 - c) - 4 * c, 0, 4 * s + tr * .6 - 14 * c, 0, -7.5 * q * (1 - c) - 17.2 * c - .5 * i, 2 * s + 1.5 * q); p.soma("torax", 6 * s - 3 * q * (1 - c) - 2 * c, 0, -3 * c)
    p.pescoco(14 * s - 2 * q * (1 - c) + 24 * u - 34 * c - 3 * i, 12 * s + 2 * q * (1 - c) + 13 * u + 10 * c + tr, 6 * s + 26 * c, 10 * c); p.boca(34 * s + 10 * q + 14 * u + 2 * c); p.cauda(0, 24 * q * (1 - c) + 1 * c - 8 * i, 0, 0, -26 * c)
    for k, d in (("_e", 0), ("_d", 1)):
        x = 1 if d else -1; p.move(k, 2.5 * s, 4 * s, 1.5 * s); p.vira(k, 40 * s, 20 * s); p.fecha[k] = -26 * s
        p.apoia(k, 8.4 + 5.5 * c, -12.5 - 5.5 * c + 1.5 * d, linha(t - .05 * d, (.50, 0), (.82, 1)), 0, 0, 0)
        p.pe(k, x * (1.0 * q + 6.5 * c), 1.8 * morro(t, 1.62 + .1 * d, 2.05 + .1 * d), -6.0 * c - 2.0 * d * c, 0)
    p.pe("_d", 0, 2.8 * morro(t, .10, .42), 3.5 * linha(t, (.10, 0), (.42, 1)))
    return p


LISTA = [("idle", 4, "loop", idle), ("walk", 1.6, "loop", walk), ("run", .8, "loop", run), ("jump", .75, "hold", jump), ("land", 1.1, "once", land), ("dash", 1.15, "once", dash), ("dazed", 2.2, "once", dazed),
         ("attack_bite", 1.15, "once", attack_bite), ("attack_horns", 1.4, "once", attack_horns), ("attack_claw", 1.15, "once", attack_claw), ("attack_tail", 1.45, "once", attack_tail), ("attack_stomp", 1.8, "once", attack_stomp),
         ("skill_flame", 3.6, "once", skill_flame), ("skill_fireballs", 2.5, "once", skill_fireballs), ("skill_quake", 3.2, "once", skill_quake), ("skill_pull", 3, "once", skill_pull), ("skill_push", 2.3, "once", skill_push), ("skill_thunder", 2.9, "once", skill_thunder),
         ("skill_meteors", 5.4, "once", skill_meteors), ("skill_leap", 1.3, "once", skill_leap), ("skill_leap_air", 1, "loop", skill_leap_air), ("skill_leap_land", 2.4, "once", skill_leap_land), ("death", 3, "hold", death)]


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


def pose(nome, t): return next(l[3] for l in LISTA if l[0] == nome)(t).resolve_bracos().resolve_pernas()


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
