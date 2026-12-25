"""
As animações do Pyrotitan. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do
Blockbench 5: ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente e leva para a frente o que pende; y+ vira para a
esquerda dele; z+ tomba para a esquerda dele.

Nem braços nem pernas são animados ângulo por ângulo: cada punho e cada casco tem um alvo e as juntas são resolvidas até ele (cinemática
inversa), então o que está no chão não escorrega. As asas têm uma pose fechada (a da imagem) e uma aberta, com os cinco ossos em
leque, e batem com a ponta atrasada em relação à raiz. `walk` e `run` são tocados pela distância percorrida (PASSADA), não pelo relógio.

Os tempos dos golpes e das habilidades são os do PyrotitanEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ASA, PALMA, cubos, ossos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
LADOS = ("_e", "_d")
AP, DUR_P, AG, DUR_G = 7.0, .60, 9.6, .40       # meia passada (unidades) e fração da volta com o casco no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G)
ESP = np.diag([-1.0, 1, 1])
SOLA = {c["osso"][-2:]: np.array([c["c"] - PIVO[c["osso"]] + rot(*c["rot"]) @ (c["tam"] / 2 * (x, y, z)) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) for c in cubos if c["osso"][:3] == "pe_"}      # os cantos do pé, para ele nunca entrar no chão
PERTO = 15.0           # o mais perto que o punho chega do ombro
F0, N0 = -PALMA.R[:, 1], PALMA.R[:, 0]            # para onde os dedos da mão esquerda apontam parados, e para onde olha a palma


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



# ============================================================= pose ============================================================
# a asa aberta, para onde aponta cada osso do lado esquerdo (para fora = -x)
ABERTA = {"asa": (-.80, .52, .30), "asa2": (-.90, .42, -.06), "dedo1a": (-.95, -.14, .28), "dedo1b": (-.78, -.58, .22), "dedo2a": (-.52, -.80, .30), "dedo2b": (-.20, -.95, .24)}
FECHADA = {"asa": ASA["cotovelo"] - ASA["raiz"], "asa2": ASA["punho"] - ASA["cotovelo"], "dedo1a": ASA["d1"] - ASA["punho"], "dedo1b": ASA["p1"] - ASA["d1"], "dedo2a": ASA["d2"] - ASA["punho"], "dedo2b": ASA["p2"] - ASA["d2"]}
ATRASO = dict(asa=0.0, asa2=.35, dedo1a=.8, dedo1b=1.25, dedo2a=.7, dedo2b=1.05)
class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]. `alvo`: onde fica cada punho em (para fora, y, z), nas medidas do modelo parado e preso ao tórax; `solo`: o punho preso ao mundo; `pes`: desvio de cada casco."""
    def __init__(self):
        super().__init__(); self.pes = {k: [0.0, 0.0, 0.0, 0.0, 0.0] for k in LADOS}; self.escala = {}; self.volta = 0.0; r = PIVO["mao_d"]
        self.alvo = {k: r.copy() for k in LADOS}; self.solo = {}; self.cotovelo = {k: 0.0 for k in LADOS}; self.dir = {k: [] for k in LADOS}; self.punho = {k: [0.0, 0.0, 0.0] for k in LADOS}; self.fecha = {k: 0.0 for k in LADOS}
        self.abre = {k: 0.0 for k in LADOS}; self.bate = {k: (0.0, 0.0, 0.0) for k in LADOS}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def tronco(self, x=0, y=0, z=0, px=0, py=0, pz=0, curva=0.0):
        """Inclina o corpo a partir do quadril; `curva` dobra a coluna (cintura e tórax) além disso."""
        self.soma("corpo", x, y * .4, z, px, py, pz); self.soma("cintura", curva * .5, y * .25); return self.soma("torax", curva * .5, y * .35)
    def olha(self, x=0, y=0, z=0): self.soma("pescoco", x * .45, y * .45, z * .4); return self.soma("cabeca", x * .55, y * .55, z * .6)
    def boca(self, a): return self.soma("mandibula", -a)
    def cauda(self, f, base=0, amp=4.0, lado=7.0, y=0):
        """Uma onda que corre da raiz ao tufo; `base` positivo ergue a cauda, `y` a joga para o lado."""
        for i, o in enumerate(("cauda1", "cauda2", "cauda3", "tufo")): self.soma(o, -base * (.45, .3, .15, .1)[i] + amp * onda(f * 2, .8 * i) * (.5 + .25 * i), y * (.3, .3, .25, .15)[i] + lado * onda(f, .75 * i) * (.6 + .3 * i))
        return self
    def pano(self, frente=0.0, costas=0.0): self.soma("tanga_frente", frente); return self.soma("tanga_costas", costas)
    def pe(self, qual, dx=0, dy=0, dz=0, giro=0, abre=0):
        for i, a in enumerate((dx, dy, dz, giro, abre)): self.pes[qual][i] += a
        return self
    def mao(self, k, alvo, w=1.0): self.alvo[k] = self.alvo[k] * (1 - w) + np.array(alvo, float) * w; return self
    def maos(self, alvo, w=1.0):
        for k in LADOS: self.mao(k, alvo, w)
        return self
    def move(self, k, x=0, y=0, z=0): self.alvo[k] = self.alvo[k] + np.array([x, y, z], float); return self
    def prende(self, k, alvo, w=1.0): self.solo[k] = (np.array(alvo, float), w); return self
    def aponta(self, k, dedos, palma, w=1.0): self.dir[k].append((np.array(dedos, float), np.array(palma, float), w)); return self
    def vira(self, k, dobra=0, gira=0, abre=0):
        for i, a in enumerate((dobra, gira, abre)): self.punho[k][i] += a
        return self
    def punhos(self, w=1.0, lados=LADOS):
        for k in lados: self.fecha[k] = self.fecha[k] * (1 - w) + 100 * w
        return self
    def asas(self, abre, raiz=0.0, ponta=0.0, tras=0.0, lados=LADOS):
        """`abre` de 0 (fechada) a 1; `raiz` e `ponta`: graus que cada parte sobe; `tras`: puxa as duas para trás."""
        for k in lados: self.abre[k] = abre; self.bate[k] = (raiz, ponta, tras)
        return self
    def batida(self, f, amp=34.0, meio=6.0, abre=1.0, tras=0.0):
        """Uma batida de asas na volta `f`: desce rápida e aberta, sobe dobrada; a ponta segue a raiz com atraso."""
        def sobe(d): u = (f - d / (2 * math.pi)) % 1; return math.cos(math.pi * u / .42) if u < .42 else -math.cos(math.pi * (u - .42) / .58)
        for k in LADOS: self.abre[k] = abre * (1 - .30 * max(0, -math.sin(2 * math.pi * (f + .10)))); self.bate[k] = (sobe, amp, meio, tras)
        return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3)
        return A @ rot(*v[:3]), V + A @ (PIVO[osso] - base + v[3:])
    def _soma(self, osso, R): self.soma(osso, *euler(R))

    def resolve_bracos(self):
        T, VT = self.mundo("torax")
        for k in LADOS:
            s = 1 if k == "_d" else -1; E = (lambda R: R) if k == "_e" else (lambda R: ESP @ R @ ESP); fora = np.array([s, 1, 1]); br, an, ma = "braco" + k, "antebraco" + k, "mao" + k; p = VT + T @ (PIVO[br] - PIVO["torax"])
            alvo = VT + T @ (self.alvo[k] * fora - PIVO["torax"])
            if k in self.solo: q, w = self.solo[k]; alvo = alvo * (1 - w) + q * fora * w
            fr = uni(T @ np.array([s * .35, -.1, -1])); d = alvo - p; e = d @ fr; falta = PERTO ** 2 - d @ d
            if falta > 0: alvo = alvo + fr * (-e + math.sqrt(e * e + falta))      # a mão nunca passa por dentro do ombro: contorna pela frente
            a, b = PIVO[an] - PIVO[br], PIVO[ma] - PIVO[an]; r = a + b; cot = menor(fr, alvo - p) @ menor(T @ r, fr) @ T @ (a - r * (a @ r) / (r @ r) + np.array([s * .9, 0, 2.4]))      # o cotovelo aponta para trás e um pouco para fora; o braço sempre sobe pela frente, então ele não vira de repente
            if self.cotovelo[k]: cot = eixo(alvo - p, self.cotovelo[k] * s) @ cot
            R1, R2 = dobra(p, alvo, a, b, cot); x, y, z = self.punho[k]; H = R2 @ E(rot(x, 0, 0) @ rot(0, -y, 0) @ rot(0, 0, -z)); f0, n0 = F0 * (-s, 1, 1), N0 * (-s, 1, 1)
            for f, n, w in self.dir[k]: f, n = uni(f * fora), n * fora; n = uni(n - f * (n @ f)); G = quadro(f, n) @ quadro(f0, n0).T; H = entre(H, G, max(0, min(1, w)))
            self._soma(br, T.T @ R1); self._soma(an, R1.T @ R2); self._soma(ma, R2.T @ H); g = self.fecha[k]; z0 = PALMA.R[:, 2]
            self._soma("dedos" + k, E(eixo(z0, .58 * g))); self._soma("dedos2" + k, E(eixo(z0, .34 * g))); self._soma("polegar" + k, E(eixo(PALMA.R[:, 0], .22 * g) @ eixo(z0, -.12 * g))); self._soma("polegar2" + k, E(eixo(z0, -.30 * g) @ eixo(PALMA.R[:, 0], .26 * g)))
        return self

    def resolve_asas(self):
        for k in LADOS:
            s = 1 if k == "_d" else -1; E = (lambda R: R) if k == "_e" else (lambda R: ESP @ R @ ESP); b = self.bate[k]; acima = {"torax": np.eye(3)}
            for o in ABERTA:
                if len(b) == 3: g = b[0] + (b[1] - b[0]) * ATRASO[o] / 1.25; tras = b[2]
                else: g = b[0](ATRASO[o] * .8) * b[1] + b[2]; tras = b[3]
                R = rot(0, tras, 0) @ rot(0, 0, -g) @ entre(np.eye(3), menor(FECHADA[o], np.array(ABERTA[o])), self.abre[k]); pai = PAI[o + "_e"]; pai = pai[:-2] if pai != "torax" else pai
                self._soma(o + k, E(acima[pai].T @ R)); acima[o] = R
        return self

    def resolve_pernas(self):
        G = rot(0, self.volta, 0)
        for l in LADOS:
            s = 1 if l == "_d" else -1; cx, pn, cn, pe = ("coxa" + l, "perna" + l, "canela" + l, "pe" + l); dx, dy, dz, giro, abre = self.pes[l]; F = G @ rot(0, -s * abre, 0) @ rot(giro, 0, 0)
            B, V = self.mundo("bacia"); q = V + B @ (PIVO[cx] - PIVO["bacia"]); alvo = G @ (PIVO[pe] + (dx * s, 0, dz)) + (0, dy, 0); alvo[1] += max(0, -((SOLA[l] @ F.T)[:, 1].min() + alvo[1])); c = PIVO[pe] - PIVO[cn]
            a, b = PIVO[pn] - PIVO[cx], PIVO[cn] - PIVO[pn]; alcance = (np.linalg.norm(a) + np.linalg.norm(b)) * .985; g = .55 * min(0, giro) + .35 * max(0, giro)
            for _ in range(16):      # se o joelho não alcança, a canela se endireita na direção dele
                C = G @ rot(0, -s * abre * .5, 0) @ rot(g, 0, 0); j = alvo - C @ c
                if np.linalg.norm(j - q) <= alcance: break
                g += 2.5 if (rot(g + 1, 0, 0) @ -c - (rot(g, 0, 0) @ -c)) @ (G.T @ (q - j)) > 0 else -2.5
            r = a + b; cot = G @ (a - r * (a @ r) / (r @ r)); cot = menor(G @ r, j - q) @ cot
            R1, R2 = dobra(q, j, a, b, cot); self._soma(cx, B.T @ R1); self._soma(pn, R1.T @ R2); self._soma(cn, R2.T @ C); self._soma(pe, C.T @ F)
            if giro < 0 and dy < 4: self.soma("cascos" + l, -giro * .85 * (1 - max(0, dy) / 4))
        return self
    def resolve(self): return self.resolve_bracos().resolve_asas().resolve_pernas()


def K(t, *ks): return float(curva(t, *ks))
def V3(t, *ks): return np.array(curva(t, *ks), float)
R = PIVO["mao_d"]            # o punho parado: (para fora, y, z)
def base(t, f=None, r=1.0):
    """Respiração e um leve balanço em tudo: o corpo de onde as outras poses partem."""
    f = t / 4 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f * 2, a)
    p.tronco(.6 * o(.4), 0, r * .5 * onda(f), r * .35 * onda(f, .2), .45 * o(.5) - .3 * r, 0, 1.3 * o()); p.olha(-1.8 * o(1.0), r * 4 * onda(f, 1.1), r * 1.2 * onda(f, 2)); p.boca(1.2 * r + 1.6 * o(1.4)); p.pano(-1.5 * o(.8), 1.5 * o(.8))
    for k, d in zip(LADOS, (0, .9)): p.move(k, .35 * o(.6 + d), .6 * o(.2 + d), .7 * o(1.1 + d)); p.vira(k, 0, 3 * o(1.5 + d)); p.fecha[k] += 6 * o(2 + d) - 4 * r
    p.asas(.05 * r + .035 * o(1.2), 2.5 * o(1.0), 4 * o(1.7)); return p.cauda(f, 0, 3 * r, 8 * r)
def impacto(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 7) * math.cos((t - t0) * 24) if t >= t0 else 0.0
def finca(p, a, b, m, dx=1.6, dz=0.0):
    """Abre a base: os dois cascos dão um passo para fora de `a` a `b` (e voltam com `m` caindo); m de 0 a 1."""
    p.pe("_e", dx * m, a, dz * m); p.pe("_d", dx * m, b, -dz * m); return p


# ======================================================= parado e andando =======================================================
def idle(t):
    """Imponente: respira fundo, bufa pelas narinas, abre e fecha os punhos e sacode as asas."""
    p = base(t); s = linha(t, (1.5, 0), (1.95, 1), (2.5, 1), (3.1, 0)); b = morro(t, 2.0, 2.45); q = linha(t, (.4, 0), (.8, 1), (1.2, 1), (1.6, 0)); w = linha(t, (2.7, 0), (3.0, 1), (3.35, .3), (3.8, 0))
    p.olha(8 * s - 13 * b, -16 * s, -3 * s); p.boca(7 * b); p.tronco(0, -4 * s, 0, 0, 0, 0, 2 * s - 2.5 * b)
    for k, d in (("_e", 0), ("_d", .18)): u = linha(t - d, (.4, 0), (.8, 1), (1.2, 1), (1.6, 0)); p.fecha[k] += 62 * u; p.move(k, .8 * u, 1.6 * u, -1.6 * u)
    f = (t / 4); o = onda(f * 2, 1.2); p.asas(.05 + .035 * o + .16 * w, 2.5 * onda(f * 2, 1.0) + 9 * w, 4 * onda(f * 2, 1.7) + 12 * w); return p


def ciclo(p, k, f, meia, chao, ergue, centro, bico):
    """Um casco na volta `f`: no chão vai para trás na velocidade do corpo, soltando o calcanhar; no ar volta para a frente em arco."""
    f %= 1
    if f < chao: u = f / chao; p.pe(k, 0, .05 * bico * max(0, u - .62) / .38, centro - meia + 2 * meia * u, -bico * .5 * max(0, (u - .62) / .38) ** 1.4 + 9 * max(0, 1 - u * 6)); return
    u = (f - chao) / (1 - chao); h = math.sin(math.pi * u ** .8); v = 2 * meia / chao * (1 - chao); a, b = centro + meia, centro - meia
    z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(k, 0, ergue * h + .05 * bico * (1 - u) ** 2, z, K(u, (0, -bico * .5), (.3, -bico), (.68, -bico * .25), (.88, 14), (1, 9)))
def walk(t):
    """Passos de gigante: o peso cai de um lado para o outro, os ombros giram contra o quadril e os braços pesados balançam."""
    f = t / 1.8; p = base(t, f, .3)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AP, DUR_P, 4.8, 0, 38)
    b = onda(2 * f, .5); p.soma("corpo", -3 + 1.2 * onda(2 * f, 1.1), 0, 2.2 * onda(f, -1.2), 1.3 * onda(f, -1.2), -1.7 + .9 * b, 0); p.soma("bacia", 0, 6 * onda(f, 1.75), 2 * onda(f, -1.2)); p.soma("torax", 1.2 * onda(2 * f, 1.8), -8 * onda(f, 1.75), -2.5 * onda(f, -1.2))
    p.olha(2 + 2 * onda(2 * f, 2.4), 5 * onda(f, 1.75)); p.pano(10 * onda(2 * f, 2.0) + 2, -7 * onda(2 * f, 2.0)); p.asas(.07, 3 * onda(2 * f, 1.4), 7 * onda(2 * f, 2.0))
    for k, s in (("_e", 1), ("_d", -1)): o = s * onda(f, 1.75); p.move(k, .5 * abs(o), 1.6 * abs(o) + .6 * o, 7.0 * o); p.vira(k, -8 * o); p.fecha[k] += 22
    return p.cauda(f, 2, 3, 9)
def run(t):
    """A carga: curvado, chifres à frente, punhos cerrados bombeando e as asas presas para trás."""
    f = t / .9; p = Pose(); a = onda(2 * f, .9)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AG, DUR_G, 9.0, -2.0, 62)
    p.tronco(-19 + 2.5 * a, 0, 2.5 * onda(f, -1.2), 1.2 * onda(f, -1.2), -4.0 + 1.6 * onda(2 * f, 2.6), 0, -9 + 2 * a); p.soma("bacia", 0, 9 * onda(f, 1.4)); p.soma("torax", 0, -17 * onda(f, 1.4)); p.olha(9 - 3 * a, 8 * onda(f, 1.4)); p.boca(9 + 5 * a); p.punhos(.85)
    for k, s in (("_e", 1), ("_d", -1)): o = s * onda(f, 1.4); p.mao(k, (17.5 - 2.0 * max(0, -o), 44 - 4.0 * o, -6 + 15 * o)); p.cotovelo[k] = 6
    p.asas(.12, -6 + 5 * a, -14 + 9 * onda(2 * f, 1.7), 16); p.pano(26 + 14 * a, -22 + 12 * a); return p.cauda(f, 26, 5, 7)


# ============================================================= voo ==============================================================
def _voo(p, f, amp=36.0, meio=8.0):
    p.batida(f, amp, meio); u = -math.cos(2 * math.pi * (f - .06)); p.soma("corpo", 0, 0, 0, 0, 1.9 * u, 0); return u
def fly_idle(t):
    """Paira de pé: a cada batida o corpo sobe e as pernas balançam um pouco depois."""
    f = t / 1.2; p = Pose(); _voo(p, f); g = onda(f, 1.2); p.tronco(-3 + 1.5 * g, 0, 0, 0, 0, 0, 2 * g); p.olha(1 - 2 * g); p.boca(3 + 2 * g); p.pano(8 + 6 * onda(f, 2.2), -7 - 6 * onda(f, 2.2))
    for k, d in (("_e", 0), ("_d", 1)): o = onda(f, 1.7 + .3 * d); p.pe(k, -.6, 3.4 + .8 * o + 2.2 * d, 3.5 + 1.2 * o - 5.5 * d, -34 + 5 * o + 8 * d); p.move(k, 1.8 + .6 * o, 2.0 + .8 * o, -2.6 + .8 * o); p.fecha[k] = 14 + 9 * o
    return p.cauda(f, 8, 5, 5)
def fly(t):
    """Voa para a frente: deitado sobre o ar, punhos à frente do peito e cauda de leme."""
    f = t / .8; p = Pose(); _voo(p, f, 38, 10); g = onda(f, 1.2); p.tronco(-44 + 2 * g, 0, 0, 0, -1, 2, -8 + 2 * g); p.olha(38 - 3 * g); p.boca(6 + 2 * g); p.punhos(.8); p.pano(34 + 6 * onda(f, 2), -24 + 8 * onda(f, 2))
    for k, d in (("_e", 0), ("_d", 1)): o = onda(f, 1.7 + .4 * d); p.pe(k, -1.5, 9.5 + .8 * o + 1.4 * d, 19 + 1.0 * o - 2.5 * d, -72 + 4 * o); p.mao(k, (15.5, 42 + .8 * o, -11 + .8 * o))
    return p.cauda(f, 34, 5, 4)


# ============================================================ golpes ============================================================
def _passo(p, k, t, a, b, c, d, dz, alto=3.2, dx=0.0): m = linha(t, (a, 0), (b, 1), (c, 1), (d, 0)); return p.pe(k, dx * m, alto * morro(t, a, b) + alto * .7 * morro(t, c, d), dz * m, -20 * morro(t, a, b))
def attack_hook(t):
    """Gancho de direita: torce o corpo com o punho lá atrás e o traz por fora, com o corpo inteiro atrás dele, em 0,5 s."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.30, v[0]), (.50, v[1]), (.64, v[2]), (.82, v[3]), (1.10, 0)); p.tronco(k(3, -9, -11, -4), k(-34, 30, 44, 16), k(-4, 5, 6, 2), 0, k(-2.0, -3.0, -3.2, -1), k(2.0, -5, -5.5, -2), k(4, -5, -6, -2)); p.olha(k(2, 4, 5, 2), k(24, -22, -32, -11)); p.boca(k(10, 30, 22, 6))
    p.mao("_d", V3(t, (0, R), (.14, (24, 44, 6)), (.30, (27, 54, 9)), (.40, (28, 54, -7)), (.50, (15, 51, -25)), (.62, (-1, 49, -23)), (.82, (6, 40, -13)), (1.10, R))); p.cotovelo["_d"] = k(-20, -34, -26, -8); p.fecha["_d"] = linha(t, (0, 0), (.22, 100), (.85, 100), (1.08, 0)); p.vira("_d", 0, k(0, 20, 26, 6))
    p.mao("_e", (R[0] + k(0, 2, 2, 1), R[1] + k(14, 8, 6, 2), R[2] + k(-13, 6, 7, 2))); p.fecha["_e"] = 80 * linha(t, (0, 0), (.25, 1), (.8, 1), (1.05, 0)); _passo(p, "_d", t, .28, .50, .84, 1.08, -7); p.pe("_e", 0, 0, 0, -16 * linha(t, (.34, 0), (.54, 1), (.8, 1), (1.0, 0)))
    w = k(.10, .22, .16, .05); p.asas(.06 + w, k(4, 14, 8, 2), k(-6, 26, 12, 2)); p.pano(k(4, 12, 6, 0), k(-4, -10, -5, 0)); return p.cauda(0, k(4, 8, 6, 2), 0, 0, k(18, -22, -28, -10))
def attack_slam(t):
    """Martelada: junta os dois punhos atrás da cabeça e os desce no alvo em 0,65 s, dobrando-se até o chão."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.40, v[0]), (.54, v[1]), (.65, v[2]), (.86, v[3]), (1.25, 0)); i = impacto(t, .65); p.tronco(k(9, 4, -30, -26), 0, 0, 0, k(.6, .4, -8, -7) - .7 * i, k(1.5, -1, -5, -4), k(16, 10, -22, -18)); p.olha(k(6, 8, 22, 16) - 4 * i); p.boca(k(24, 34, 20, 8))
    a = linha(t, (0, 0), (.16, 1), (.94, 1), (1.22, 0))
    for l in LADOS: p.mao(l, V3(t, (0, R), (.20, (13, 58, -20)), (.40, (3.6, 80, -3)), (.54, (3.4, 71, -25)), (.65, (3.6, 45, -26)), (.86, (3.8, 44, -25)), (1.25, R))); p.cotovelo[l] = k(-14, -10, 4, 2)
    p.punhos(linha(t, (.04, 0), (.26, 1), (.92, 1), (1.2, 0))); finca(p, 2.2 * morro(t, .08, .32) + 1.8 * morro(t, 1.0, 1.24), 2.2 * morro(t, .16, .40) + 1.8 * morro(t, .96, 1.2), a, 1.8, -2.0)
    p.asas(k(.30, .26, .10, .08), k(20, 24, -4, -2), k(6, 30, -16, 0)); p.pano(k(-8, -4, 30, 24), k(8, 4, -14, -10)); return p.cauda(0, k(-6, 0, 30, 22) - 6 * i, 0, 0)
def attack_horns(t):
    """Chifrada: baixa a cabeça até a cintura do alvo e em 0,55 s a joga para o alto com o corpo todo."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.28, v[0]), (.38, v[1]), (.56, v[2]), (.74, v[3]), (1.10, 0)); p.tronco(k(-24, -34, 4, 9), k(6, 0, -6, -4), 0, 0, k(-7, -8, -2, -1), k(5, -7, -7, -4), k(-14, -20, 9, 12)); p.olha(k(-26, -30, 26, 26), 0, k(6, 0, -8, -5)); p.boca(k(4, 6, 24, 20)); p.punhos(linha(t, (0, 0), (.25, 1), (.85, 1), (1.08, 0)))
    for l, d in (("_e", 0), ("_d", 1)): p.mao(l, (R[0] + k(3, 4, 6, 4), R[1] + k(5, 6, 13, 8), R[2] + k(9, 14, 2, 0)))
    _passo(p, "_e", t, .32, .52, .82, 1.06, -8); p.pe("_d", 0, 0, 0, -20 * linha(t, (.36, 0), (.54, 1), (.8, 1), (1.0, 0))); p.asas(k(.10, .10, .34, .22), k(-6, -10, 22, 14), k(-10, -18, 26, 16)); p.pano(k(20, 26, -6, -6), k(-10, -14, 8, 6)); return p.cauda(0, k(20, 28, -4, -6), 0, 0)
def clear(t, l):
    """Tapa de mão aberta que derruba a parede sem parar de andar: o braço sobe por fora do ombro e varre a frente do peito. O jogo só usa o tronco e esse braço,
    por cima da passada; o impacto é aos 0,2 s. 0,5 s."""
    s = 1 if l == "_d" else -1; p = Pose(); a = K(t, (0, 0), (.10, 1), (.20, 0)) if t < .2 else 0; m = K(t, (.08, 0), (.22, 1), (.32, .85), (.50, 0)) if t > .08 else 0
    p.tronco(2 * a - 5 * m, s * (-10 * a + 13 * m), s * (-2 * a + 2 * m), 0, 0, 0, 2 * a - 3 * m); p.olha(4 * m, s * (8 * a - 11 * m)); p.boca(12 * m); p.mao(l, V3(t, (0, R), (.05, (24, 46, 0)), (.11, (26, 57, -8)), (.20, (14, 52, -26)), (.28, (0, 45, -23)), (.38, (6, 38, -14)), (.50, R)))
    p.cotovelo[l] = -18 * a - 10 * m; p.fecha[l] = 25 * m - 10 * a; p.vira(l, 0, 14 * m); return p
def fly_claw(t):
    """No ar: recua com as duas garras abertas e rasga em X em 0,4 s, com um golpe de asas."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.24, v[0]), (.40, v[1]), (.54, v[2]), (.90, 0)); f = t / .9; p.asas(1, K(t, (0, 8), (.24, 46), (.42, -30), (.66, 0), (.90, 8)), K(t, (0, 0), (.24, 22), (.42, 10), (.62, -30), (.90, 0))); p.tronco(-3 + k(12, -20, -16), 0, 0, 0, k(2, -1, -2), k(4, -6, -5), k(8, -12, -10)); p.olha(1 + k(-4, 12, 10)); p.boca(3 + k(20, 34, 18))
    for l, d in (("_e", 0), ("_d", 1)):
        p.mao(l, V3(t, (0, R + (1.8, 2, -2.6)), (.24, (23, 68, -4)), (.34, (17, 62, -21)), (.44, (1 - 2 * d, 46, -23)), (.58, (-3, 40, -17)), (.90, R + (1.8, 2, -2.6)))); p.aponta(l, (0, k(.6, -.5, -.8), -.8), (-.6, -.3, .4), linha(t, (.06, 0), (.24, 1), (.5, 1), (.75, 0))); p.fecha[l] = 14 + k(-52, -30, 40)
        p.pe(l, -.6, 3.4 + 2.2 * d + k(1, 2, 1), 3.5 - 5.5 * d + k(3, -6, -3), -34 + 8 * d)
    p.pano(8 + k(-6, 20, 12), -7); return p.cauda(0, 8 + k(-10, 18, 12), 0, 0)


# ========================================================== habilidades =========================================================
def _lanca(t, ar):
    """Lança-chamas: recolhe o fogo nas palmas junto ao peito, estende os dois braços em 1 s, firma e varre até 4 s, com o recuo sacudindo tudo."""
    p = Pose(); c = linha(t, (0, 0), (.45, 1), (.72, 1.06), (.95, 0)); e = linha(t, (.74, 0), (.98, 1), (4.0, 1), (4.45, 0)); tr = treme(t, 7) * linha(t, (.95, 0), (1.1, 1), (3.95, 1), (4.1, 0)); o = onda(t / 1.5) * e
    p.tronco(5 * c - 8 * e + .4 * tr, 0, .5 * tr, .15 * tr, -1.2 * c - 2.6 * e * (1 - ar), 1.5 * c + 1.2 * e, 7 * c - 7 * e); p.olha(-8 * c + 11 * e + .5 * tr, 3 * o); p.boca(5 * c + 24 * e + 1.5 * tr)
    for k, d in (("_e", 0), ("_d", 1)): r = 1.0 * tr * (1 if d else -1); p.mao(k, (7.5, 47, -13), c); p.mao(k, (12.0 + .3 * r, 57 + .5 * o + .3 * r, -26 + .5 * abs(r)), e); p.aponta(k, (.1, .8, -.5), (-.9, 0, -.4), c); p.aponta(k, (.25, 1, -.22), (-.05, .1, -1), e); p.fecha[k] = 34 * c - 44 * e + 5 * tr; p.cotovelo[k] = -8 * c - 4 * e
    return p, c, e, tr, o
def skill_flame(t):
    p, c, e, tr, o = _lanca(t, 0); m = linha(t, (.4, 0), (.75, 1), (4.05, 1), (4.45, 0)); finca(p, 2.4 * (morro(t, .4, .66) + morro(t, 4.05, 4.35)), 2.4 * (morro(t, .56, .84) + morro(t, 4.15, 4.45)), m, 2.4, -3.4); p.asas(.10 * c + .34 * e, 10 * c + 14 * e + 2 * tr, 4 * c + 20 * e + 4 * tr); p.pano(14 * e + 3 * tr, -14 * e); return p.cauda(t / 1.5, 6 * e, 3 * e, 5 * e)
def fly_flame(t): return voando(_lanca(t, 1)[0], t)
def voando(p, t, w=1.0, dur=1.2, amp=36.0):
    """As pernas soltas e as asas batendo, com peso `w`."""
    f = t / dur; g = -math.cos(2 * math.pi * (f - .06)); p.batida(f, amp, 8, max(.001, w)); p.soma("corpo", 0, 0, 0, 0, 1.9 * g * w, 0); p.pano((8 + 6 * onda(f, 2.2)) * w, -(7 + 6 * onda(f, 2.2)) * w)
    for k, d in (("_e", 0), ("_d", 1)): o = onda(f, 1.7 + .3 * d); p.pe(k, -.6 * w, (3.4 + .8 * o + 2.2 * d) * w, (3.5 + 1.2 * o - 5.5 * d) * w, (-34 + 5 * o + 8 * d) * w)
    return p.cauda(f, 8 * w, 5 * w, 5 * w)


def _bolas(t, ar):
    """Bolas de Fogo: ergue os braços abertos enquanto o anel se acende às suas costas (1,5 s) e então atira uma a uma, um braço de cada vez."""
    p = Pose(); a = linha(t, (0, 0), (.70, 1), (1.30, 1.05), (1.55, .55), (3.35, .55), (3.75, 0)); s = treme(t, 5) * linha(t, (.5, 0), (.8, 1), (1.3, 1), (1.45, 0)); g = 0.0; l = {k: 0.0 for k in LADOS}
    for n in range(12):
        h = 1.5 + .15 * n; k = LADOS[1 - n % 2]
        if h - .15 < t < h + .22: l[k] += K(t, (h - .15, 0), (h, 1), (h + .22, 0))
    g = l["_d"] - l["_e"]; f = linha(t, (1.38, 0), (1.5, 1), (3.3, 1), (3.7, 0)); p.tronco(7 * a - 9 * f, -13 * -g, 0, 0, -.8 * a - 1.0 * f, 1.5 * a - 1 * f, 7 * a - 8 * f); p.olha(5 * a - 2 * f + .5 * s, 9 * -g); p.boca(16 * a + 8 * f + s)
    for k, d in (("_e", 0), ("_d", 1)): p.mao(k, (23.5, 69 + .5 * s, -5), min(1, a)); q = l[k]; p.mao(k, (9.5, 57, -26), q); p.aponta(k, (.35, 1, 0), (-.3, .2, -1), min(1, a)); p.aponta(k, (0, .15, -1), (-.2, -1, -.1), q); p.fecha[k] = -36 * a + 10 * s + 26 * q; p.cotovelo[k] = -10 * a
    return p, a, f
def skill_fireballs(t):
    p, a, f = _bolas(t, 0); m = min(1, linha(t, (.1, 0), (.42, 1), (3.35, 1), (3.72, 0))); finca(p, 2.4 * (morro(t, .1, .36) + morro(t, 3.4, 3.68)), 2.4 * (morro(t, .22, .48) + morro(t, 3.45, 3.74)), m, 2.0, -2.2); p.asas(.42 * a, 22 * a, 26 * a + 5 * onda(t / 1.1) * a); return p.cauda(t / 2, -4 * a, 3, 6)
def fly_fireballs(t): return voando(_bolas(t, 1)[0], t)


def skill_pyrodama(t):
    """Pyrodama: no ar, ergue os dois braços sustentando o sol que cresce, treme com o peso dele e em 4,5 s o arremessa com o corpo todo."""
    p = Pose(); a = linha(t, (0, 0), (.80, 1), (4.0, 1)) if t < 4 else 1 - linha(t, (4.36, 0), (4.56, 1)); c = linha(t, (3.85, 0), (4.22, 1), (4.34, 1), (4.50, 0)); j = linha(t, (4.28, 0), (4.52, 1), (4.80, 1), (5.45, 0)); g = linha(t, (.8, 0), (4.2, 1), (4.5, 0)); tr = treme(t, 6) * g
    voando(p, t, 1, 1.2, 36 + 6 * g); p.tronco(6 * a + 8 * c - 34 * j, 0, .5 * tr, .15 * tr, -2.0 * g - 2 * c, 2 * a + 3 * c - 5 * j, 10 * a + 9 * c - 24 * j); p.olha(24 * a - 4 * c + 26 * j + .6 * tr); p.boca(18 * a + 18 * g + 14 * j + tr)
    for k, d in (("_e", 0), ("_d", 1)): p.mao(k, (12.5 + .3 * tr, 84 - 2.5 * g - 2 * c + .3 * tr, -13 + 7 * c), a); p.mao(k, (9.5, 49, -27), j); p.aponta(k, (.8, .35, -.2), (-.1, 1, 0), a); p.aponta(k, (0, -.2, -1), (0, -1, .2), j); p.fecha[k] = -30 * a + 5 * tr - 26 * j; p.pe(k, 0, 1.5 * c, -3 * c + 7 * j, -14 * j)
    return p


def drag_rush(t):
    """Passeio no Asfalto, a investida: voa rente ao chão, garras abertas à frente."""
    f = t / .5; p = Pose(); g = onda(f, 1.0); p.asas(.75, 6 + 10 * onda(f), -4 + 18 * onda(f, 1.1), 14); p.tronco(-40 + 2 * g, 0, 1.5 * onda(f / 1, .4), 0, -3 + .5 * g, 0, -9); p.olha(32); p.boca(28 + 4 * g); p.pano(36 + 8 * g, -28 + 8 * g)
    for k, d in (("_e", 0), ("_d", 1)): o = onda(f, 2.2 * d); p.mao(k, (13, 60 + .8 * o, -25 - .6 * o)); p.aponta(k, (.1, .25, -1), (-.5, -.6, 0)); p.fecha[k] = -40 + 8 * o; p.pe(k, -1, 8.5 + .8 * o + 1.6 * d, 17 + 1.0 * o - 3 * d, -70 + 4 * o)
    return p.cauda(f, 34, 5, 6)
def drag(t):
    """Passeio no Asfalto, arrastando: dobrado, com os punhos cravados no chão à frente e a presa neles, empurra com as pernas alternadas."""
    f = t / .4; p = Pose(); g = onda(2 * f); w = onda(f); p.tronco(-36, 3 * w, 2.0 * w, .5 * w, -10.5 + .5 * g, 5, -26 + 1.5 * g); p.olha(30 - 2 * g, 4 * w); p.boca(26 + 5 * g); p.punhos()
    for k, d in (("_e", 0), ("_d", 1)): s = 1 if d else -1; p.prende(k, (17.0, 9.2 + .35 * onda(f, 2.5 * d), -31.0 + .5 * w * s)); p.aponta(k, (0, -1, -.12), (-1, 0, 0)); u = (f + .5 * d) % 1; p.pe(k, 1.6, 4.0 * max(0, math.sin(2 * math.pi * u)), 2.5 + 7 * math.cos(2 * math.pi * u), -26 * max(0, math.sin(2 * math.pi * u + 1.2)))
    p.asas(.45, 26 + 6 * g, 12 + 16 * onda(2 * f, 1.2), 10); p.pano(34 + 6 * g, -8); return p.cauda(f, 34, 6, 8)
def drag_throw(t):
    """Passeio no Asfalto, o fim: arranca os punhos do chão e joga a presa para longe, erguendo-se em 0,2 s."""
    p = Pose(); q = linha(t, (0, 1), (.20, 0)); k = lambda *v: K(t, (0, 0), (.20, v[0]), (.34, v[1]), (.80, 0)); p.tronco(-36 * q + k(6, 9), 0, 0, 0, -10.5 * q, 5 * q - k(3, 3), -26 * q + k(10, 12)); p.olha(30 * q + k(4, 2)); p.boca(26 * q + k(30, 22)); p.fecha = {l: 100 * linha(t, (0, 1), (.16, 0)) + k(-40, -34) for l in LADOS}
    for l, d in (("_e", 0), ("_d", 1)): p.mao(l, V3(t, (0, (17, 44, -24)), (.12, (15, 58, -27)), (.24, (16, 78, -17)), (.42, (20, 72, -8)), (.80, R))); p.prende(l, (17.0, 9.2, -31), linha(t, (0, 1), (.12, 0))); p.pe(l, 1.6 * linha(t, (0, 1), (.7, 0)), 1.8 * morro(t, .45 + .1 * d, .70 + .1 * d), 2.5 * q)
    p.asas(.45 * q + k(.55, .5), 26 * q + k(30, 10), 12 * q + k(6, 26)); p.pano(34 * q - k(8, 6), -8 * q); return p.cauda(0, 34 * q - k(4, 6), 0, 0)


def dive_rise(t):
    """Mergulho Nuclear, a subida: um golpe de asas atrás do outro, com o punho direito recolhido e em brasa."""
    f = t / .5; p = Pose(); p.batida(f, 44, 6); w = linha(t, (0, 0), (.35, 1)); a = linha(t, (.7, 0), (1.35, 1)); p.tronco(6 * w - 8 * a, -20 * a, 0, 0, 1.5 * onda(f), 0, 6 * w); p.olha(-10 * w - 8 * a, 16 * a); p.boca(12 * w + 10 * a); p.punhos(w)
    p.mao("_d", (21, 62, 9), a); p.cotovelo["_d"] = -20 * a; p.mao("_e", (8, 52, -21), a); o = onda(f, 1.7)
    for k, d in (("_e", 0), ("_d", 1)): p.pe(k, -.8 * w, (2.0 + 8 * a * (1 if d else .4)) * w, (4 + 3 * a) * w, (-40 + 6 * o) * w)
    p.pano(-14 * w, 14 * w); return p.cauda(f, -14 * w, 5, 4)
def dive_fall(t):
    """Mergulho Nuclear, a queda: de cabeça, punho direito à frente, asas coladas ao corpo, girando de leve."""
    f = t / .6; p = Pose(); g = onda(f); p.tronco(-104 + 1.5 * g, 0, 3 * g, 0, 10, 0, -6); p.olha(34, 0, 3 * g); p.boca(30); p.punhos(); p.mao("_d", (9, 78 + .4 * onda(f * 2), -16)); p.mao("_e", (13, 44, 8)); p.asas(.45, -58 + 3 * g, -96 + 6 * onda(f, 1), 20)
    for k, d in (("_e", 0), ("_d", 1)): p.pe(k, -2.5, 44 + 1.0 * g + 3 * d, 30 - 2 * d, -140)
    p.pano(40 + 8 * onda(f * 2), -40 + 8 * onda(f * 2)); return p.cauda(f * 2, 14, 6, 6)
def dive_land(t):
    """Mergulho Nuclear, o impacto: de joelho, com o punho direito cravado no fundo da cratera, ergue a cabeça devagar e se levanta."""
    p = Pose(); q = linha(t, (0, .9), (.06, 1), (.50, 1), (1.15, 0)); i = impacto(t, .04, 1.4); h = linha(t, (.25, 0), (.55, 1), (.85, 1), (1.15, 0)); p.tronco(-26 * q, 12 * q, 0, 0, -13.5 * q - i, 1.5 * q, -22 * q); p.olha(2 * q + 22 * h - 5 * i, -8 * q); p.boca(8 * q + 14 * h); p.punhos(q)
    p.prende("_d", (12.0, 9.4, -23), linha(t, (0, 1), (.55, 1), (.95, 0))); p.aponta("_d", (0, -1, -.1), (-1, 0, 0), q); p.mao("_e", (25, 58, 5), q); p.cotovelo["_e"] = -14 * q
    p.pe("_e", 2.4 * q, 1.8 * morro(t, .85, 1.12), -9 * q); p.pe("_d", 1.2 * q, .5 * q + 1.8 * morro(t, .7, .98), 9 * q, -48 * q); p.asas(.10 * (1 - q) + .85 * q * linha(t, (0, .4), (.16, 1), (.6, 1), (1.1, .6)), 34 * q - 10 * i, 10 * q + 20 * i); p.pano(30 * q, -10 * q); return p.cauda(0, 30 * q - 12 * i, 0, 0)


def skill_piston(t):
    """Punho Pistão: recolhe o braço direito como um êmbolo, armando o corpo (1 s), e o dispara reto à frente num tick, com o corpo travado atrás."""
    p = Pose(); c = linha(t, (0, 0), (.55, 1), (.90, 1.08), (.98, .9), (1.03, 0)); s = linha(t, (.95, 0), (1.03, 1), (1.40, 1), (1.95, 0)); r = impacto(t, 1.03, 1.2); tr = treme(t, 8) * linha(t, (.35, 0), (.9, 1), (.98, 0))
    p.tronco(-4 * c - 13 * s + 2 * r, -40 * c + 34 * s, 0, 0, -4.5 * c - 4.0 * s, 4 * c - 7 * s + 1.2 * r, -5 * c - 5 * s); p.olha(3 * c + 9 * s, 30 * c - 24 * s); p.boca(8 * c + 30 * s); p.punhos(linha(t, (0, 0), (.3, 1), (1.5, 1), (1.85, 0)))
    p.mao("_d", (17.5 + .4 * tr, 49 + .4 * tr, 10.5), min(1, c)); p.mao("_d", (17.0, 58, -26.5 + 2 * r), s); p.cotovelo["_d"] = -16 * c; p.aponta("_d", (0, 0, -1), (-1, 0, 0), max(min(1, c) * .8, s)); p.mao("_e", (9, 54, -20), min(1, c)); p.mao("_e", (18, 46, 8), s)
    m = linha(t, (.10, 0), (.42, 1), (1.5, 1), (1.92, 0)); p.pe("_e", 1.8 * m, 2.6 * morro(t, .10, .40) + 2.2 * morro(t, 1.55, 1.85), -8 * m); p.pe("_d", 1.6 * m, 2.0 * morro(t, .24, .50) + 2.2 * morro(t, 1.65, 1.95), 6 * m, -22 * s)
    p.asas(.10 * c + .46 * s, 8 * c + 18 * s - 6 * r, -10 * c + 34 * s, 10 * s); p.pano(8 * c + 20 * s, -14 * s); return p.cauda(0, 6 * c + 14 * s, 0, 0, 16 * c - 14 * s)


def skill_seismic(t):
    """Martelo Sísmico: ergue os dois punhos lá no alto, sobe na ponta dos cascos e os crava no chão em 0,75 s."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.46, v[0]), (.62, v[1]), (.75, 0)) if t < .75 else 0; q = linha(t, (.60, 0), (.75, 1), (1.45, 1), (2.35, 0)); i = impacto(t, .75, 1.5); tr = treme(t, 6) * linha(t, (.8, 0), (.9, 1), (1.3, 1), (1.6, 0))
    p.tronco(k(10, 13) - 40 * q, 0, .3 * tr, 0, k(1.2, 2.2) - 11.5 * q - i, k(1, 0) + 3 * q, k(18, 20) - 26 * q); p.olha(k(14, 12) + 26 * q - 6 * i + .4 * tr); p.boca(k(34, 38) + 26 * q + tr); p.punhos(linha(t, (.02, 0), (.28, 1), (1.6, 1), (2.2, 0))); s = linha(t, (.53, 0), (.75, 1), (1.50, 1), (2.05, 0))
    for l in LADOS: p.mao(l, (7, 84, 0), linha(t, (0, 0), (.42, 1), (.75, 1), (1.4, 0))); p.prende(l, (9.5, 9.4, -28), s); p.aponta(l, (0, -1, -.12), (-1, 0, 0), s)
    m = linha(t, (.08, 0), (.40, 1), (1.9, 1), (2.32, 0)); u = k(1, 1.3); finca(p, 2.2 * morro(t, .08, .34) + 2.0 * morro(t, 1.92, 2.2) + .6 * max(0, u), 2.2 * morro(t, .14, .40) + 2.0 * morro(t, 2.02, 2.32) + .6 * max(0, u), m, 2.6, -1.5)
    p.asas(k(.5, .55) + .34 * q, k(34, 30) + 20 * q - 14 * i, k(10, 30) + 4 * q + 20 * i); p.pano(k(-10, -8) + 34 * q, -10 * q); return p.cauda(0, k(-10, -6) + 34 * q - 12 * i, 0, 0)


def skill_mountain(t):
    """Arremesso de Montanha: crava as garras no chão (0,75 s), arranca a rocha até acima da cabeça com as pernas e a arremessa em 2 s."""
    p = Pose(); g = linha(t, (.10, 0), (.55, 1), (.80, 1), (1.45, 0)); a = linha(t, (.85, 0), (1.45, 1), (1.72, 1), (1.98, 0)) if t < 1.98 else 0; c = linha(t, (1.62, 0), (1.84, 1), (2.0, 0)); j = linha(t, (1.86, 0), (2.02, 1), (2.22, 1), (2.75, 0)); tr = treme(t, 7) * linha(t, (.5, 0), (.7, 1), (1.3, 1), (1.6, 0))
    p.tronco(-38 * g + 6 * a + 7 * c - 24 * j + .3 * tr, 0, .4 * tr, 0, -11 * g - 2.5 * a - 4 * j, 4 * g + 1.5 * a + 2 * c - 5 * j, -26 * g + 10 * a + 8 * c - 18 * j); p.olha(24 * g + 12 * a + 18 * j + .4 * tr); p.boca(14 * g + 20 * a + 30 * j + tr)
    for l in LADOS: p.mao(l, (12.5, 82, -12), max(a, c)); p.mao(l, (12, 52, -26), j); p.aponta(l, (.75, .45, -.2), (-.1, 1, 0), max(a, c)); p.aponta(l, (.1, .1, -1), (-.2, -1, 0), j); p.prende(l, (12.5, 9.0, -27), g); p.aponta(l, (-.1, -.9, -.45), (-1, .1, 0), g); p.fecha[l] = 26 * g - 22 * a - 30 * j + 3 * tr
    m = linha(t, (.06, 0), (.36, 1), (2.3, 1), (2.72, 0)); finca(p, 2.2 * morro(t, .06, .32) + 2.2 * morro(t, 2.3, 2.6), 2.2 * morro(t, .14, .40) + 2.2 * morro(t, 2.42, 2.72), m, 2.8, -2.0)
    p.asas(.3 * g + .5 * max(a, c) + .3 * j, 18 * g + 24 * a - 6 * j, 4 * g + 12 * a + 24 * j); p.pano(32 * g - 4 * a + 20 * j, -10 * g); return p.cauda(0, 32 * g - 6 * a + 20 * j, 0, 0)


# ---------------------------------------------- Investida do Minotauro ----------------------------------------------
def _curvo(p, q, a=0.0):
    """A postura da investida, com peso `q`: dobrado para a frente, os chifres baixos apontando o caminho, os punhos para trás."""
    p.tronco((-27 + 2 * a) * q, 0, 0, 0, -6.0 * q, 2.0 * q, (-13 + 2 * a) * q); p.olha((-9 - 2 * a) * q); p.punhos(q)
    for k in LADOS: p.mao(k, (20.0, 43, 9), q)
    p.asas(.05 + .09 * q, -8 * q, -16 * q, 16 * q); p.pano(24 * q, -16 * q); return p
def charge_wind(t):
    """Investida, o aviso: baixa os chifres, bufa e raspa o casco direito no chão duas vezes, levantando terra, e se encolhe para partir."""
    p = Pose(); q = linha(t, (0, 0), (.36, 1)); b = morro(t, .34, .56) + morro(t, .74, .96); e = linha(t, (1.0, 0), (1.2, 1)); g = treme(t, 6) * linha(t, (.2, 0), (.5, 1)); _curvo(p, q); p.tronco(-3 * b + 5 * e, 5 * q - 5 * e, 1.5 * q, .8 * q * (1 - e), -1.5 * b - 1.8 * e, 2.5 * e, -4 * b)
    p.olha(-7 * b + 5 * e + .5 * g, -4 * q * (1 - e)); p.boca(6 * q + 16 * b); p.pe("_e", 1.6 * q, 1.8 * morro(t, .02, .24), -4 * q)
    p.pe("_d", 1.0 * q, 4.2 * (morro(t, .12, .36) + morro(t, .56, .76)) + 2.4 * morro(t, .96, 1.16), K(t, (0, 0), (.32, -8), (.56, 11), (.74, -8), (.96, 11), (1.16, 6)), -34 * (morro(t, .40, .64) + morro(t, .82, 1.04)) - 14 * e)
    p.cauda(t / 1.2, 26 * q, 3 * q, 10 * q); return p
def charge(t):
    """Investida, a corrida: a carga mais baixa e mais comprida, com a cabeça como aríete e as asas coladas."""
    f = t / .5; p = Pose(); a = onda(2 * f, .9); _curvo(p, 1, a); p.boca(12 + 4 * a); p.soma("corpo", 0, 0, 2.0 * onda(f, -1.2), 1.0 * onda(f, -1.2), 1.4 * onda(2 * f, 2.6)); p.soma("bacia", 0, 7 * onda(f, 1.4)); p.soma("torax", 0, -9 * onda(f, 1.4)); p.olha(0, 3 * onda(f, 1.4)); p.pano(6 * a, 8 * a)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AG, DUR_G, 9.0, -1.0, 62)
    for k, s in (("_e", 1), ("_d", -1)): o = s * onda(f, 1.4); p.move(k, 0, -1.2 * o, 3.2 * o)
    return p.cauda(f, 30, 4, 5)
def charge_toss(t):
    """Investida, o fim: trava os cascos, derrapando, e joga a cabeça para o alto com o que estiver nos chifres."""
    p = Pose(); q = linha(t, (0, 1), (.10, 1), (.30, 0)); u = linha(t, (.10, 0), (.30, 1), (.48, 1), (.90, 0)); i = impacto(t, .30, .8); m = linha(t, (0, 0), (.14, 1), (.55, 1), (.88, 0)); _curvo(p, q); p.tronco(9 * u + 2 * i, 0, 0, 0, -3.2 * u, 3 * u, 13 * u); p.olha(27 * u + 3 * i); p.boca(12 * q + 36 * u)
    for k, d in (("_e", 0), ("_d", 1)): p.mao(k, (26, 53, 2), u); p.cotovelo[k] = -8 * u; p.pe(k, 1.8 * m, 1.6 * morro(t, .55 + .1 * d, .78 + .1 * d), (-7 if d else -2) * m, 20 * morro(t, 0, .34))
    p.punhos(linha(t, (0, 0), (.3, 1), (.5, 1), (.85, 0))); p.asas(.05 + .09 * q + .60 * u, -8 * q + 24 * u, -16 * q + 28 * u, 16 * q); p.pano(24 * q - 10 * u, -16 * q + 8 * u); return p.cauda(0, 30 * q - 14 * u, 0, 0)
def dazed(t):
    """Tonto: bateu de cabeça no que não quebra. O tranco o joga para trás; cambaleia com a mão na testa, a cabeça girando, e por fim a sacode e volta a si."""
    p = Pose(); r = linha(t, (0, 0), (.10, 1), (.42, 0)); q = linha(t, (.12, 0), (.55, 1), (2.45, 1), (2.95, 0)); f = t / 1.15; x, z = onda(f) * q, onda(f, math.pi / 2) * q; s = linha(t, (2.30, 0), (2.45, 1), (2.75, 1), (2.95, 0)) * onda((t - 2.3) / .2); c = linha(t, (.25, 0), (.65, 1), (2.15, 1), (2.45, 0))
    p.tronco(16 * r - 7 * q + 4 * z, 5 * x, 6 * x, 2.4 * x, -1 * r - 4.0 * q, 6 * r + 1.0 * q, 13 * r - 9 * q + 4 * z); p.olha(24 * r - 12 * q + 8 * z - 4 * c, 9 * x + 17 * s, 11 * x); p.boca(34 * r + 15 * q + 5 * z)
    for k in LADOS: p.mao(k, (27, 56, -2), r)
    p.mao("_d", (6.5 + .5 * x, 62.5 + .8 * z, -23), c); p.aponta("_d", (-.55, .75, .15), (0, -.1, 1), c); p.fecha["_d"] = 22 * c - 20 * r; p.mao("_e", (22 + 1.5 * x, 38 + z, -4 + 2 * z), q); p.fecha["_e"] = -20 * r + 12 * q; p.cotovelo["_d"] = -10 * c
    m = q; p.pe("_e", 2.4 * m + .8 * x, 2.6 * morro(t, .06, .30) + 1.8 * morro(t, 1.0, 1.28) + 1.8 * morro(t, 2.6, 2.86), K(t, (0, 0), (.30, 9), (1.0, 9), (1.28, 3), (2.6, 3), (2.86, 0))); p.pe("_d", 2.4 * m - .8 * x, 2.6 * morro(t, .24, .50) + 1.8 * morro(t, 1.6, 1.88) + 1.8 * morro(t, 2.7, 2.95), K(t, (0, 0), (.24, 0), (.50, -3), (1.6, -3), (1.88, 5), (2.7, 5), (2.95, 0)))
    p.asas(.12 + .5 * r + .10 * q, 14 * r - 14 * q + 4 * z, 22 * r - 22 * q + 6 * x); p.pano(-10 * r + 8 * q, 6 * r - 4 * q); return p.cauda(t / 1.5, 6 * r + 6 * q, 3 * q, 12 * q)


# ------------------------------------------------- Vendaval de Cinzas -------------------------------------------------
def _vendaval(t, ar):
    """Ergue as duas asas inteiras atrás de si, abrindo os braços e enchendo o peito (0,85 s), e as bate de uma vez para a frente, com o corpo todo."""
    p = Pose(); c = linha(t, (0, 0), (.62, 1), (.84, 1.06), (.98, 0)); b = linha(t, (.84, 0), (1.0, 1), (1.32, 1), (1.85, 0)); i = impacto(t, 1.0, 1.0); tr = treme(t, 6) * linha(t, (.4, 0), (.7, 1), (.86, 1), (.94, 0))
    p.tronco(13 * c - 24 * b + .3 * tr, 0, .3 * tr, 0, (1.2 * c - 6.0 * b) * (1 - .6 * ar), 3 * c - 3 * b, 14 * c - 19 * b); p.olha(5 * c + 22 * b - 2 * i); p.boca(14 * c + 38 * b)
    for k in LADOS: p.mao(k, (28.5 + .3 * tr, 61, 5), min(1, c)); p.mao(k, (15, 45, -25), b); p.aponta(k, (.8, .2, -.2), (0, -.2, -1), min(1, c)); p.aponta(k, (.1, .2, -1), (-.5, -.8, 0), b); p.fecha[k] = -34 * c - 20 * b; p.cotovelo[k] = -8 * c
    p.asas(min(1, .06 + 1.0 * c) if t < .84 else .06 + .94 * linha(t, (.84, 1), (1.36, 1), (1.85, 0)), 46 * c - 34 * b + 6 * i, 34 * c - 22 * b * linha(t, (.9, 0), (1.06, 1)) + 26 * morro(t, .84, 1.06), 24 * c - 52 * b); p.pano(-12 * c + 30 * b, 14 * c - 12 * b); p.cauda(0, -12 * c + 26 * b, 0, 0); return p, c, b
def skill_gale(t):
    p, c, b = _vendaval(t, 0); m = linha(t, (.08, 0), (.40, 1), (1.45, 1), (1.82, 0)); finca(p, 2.2 * (morro(t, .08, .32) + morro(t, 1.45, 1.70)), 2.2 * (morro(t, .16, .42) + morro(t, 1.55, 1.82)), m, 2.8, -4.0); return p
def fly_gale(t):
    p, c, b = _vendaval(t, 1); g = 1.0
    for k, d in (("_e", 0), ("_d", 1)): p.pe(k, -.6 * g, (3.4 + 2.2 * d + 2 * b) * g, (3.5 - 5.5 * d - 6 * c + 9 * b) * g, (-34 + 8 * d - 14 * b) * g)
    p.soma("corpo", 0, 0, 0, 0, 3.5 * b - 1.5 * c, 3 * b); return p


# -------------------------------------------------- Coluna Vulcânica --------------------------------------------------
def skill_column(t):
    """Coluna Vulcânica: ergue as garras, crava as duas no chão em 0,7 s e bombeia três vezes, empurrando o magma por baixo da terra; no fim as arranca para o alto, rugindo."""
    p = Pose(); c = linha(t, (0, 0), (.42, 1), (.54, 1), (.70, 0)); q = linha(t, (.54, 0), (.70, 1), (2.42, 1), (2.62, 0)); u = linha(t, (2.42, 0), (2.66, 1), (2.84, 1), (3.25, 0)); i = impacto(t, .70, 1.4); b = sum(morro(t, h - .10, h + .30) for h in (.72, 1.30, 1.90)); v = morro(t, 1.02, 1.30) + morro(t, 1.62, 1.90) + linha(t, (2.2, 0), (2.42, 1), (2.6, 0)); tr = treme(t, 7) * linha(t, (.7, 0), (.85, 1), (2.4, 1), (2.6, 0))
    p.tronco(9 * c - 37 * q - 3 * b + 3 * v + 9 * u, 0, .4 * tr, .15 * tr, 1 * c - 11.0 * q - 1.6 * b + 1.4 * v - i, 1 * c + 3.5 * q, 14 * c - 25 * q - 3 * b + 4 * v + 14 * u); p.olha(6 * c + 27 * q + 4 * b + 20 * u + .4 * tr - 4 * i); p.boca(22 * c + 14 * q + 18 * b + 36 * u + tr)
    for k in LADOS: p.mao(k, V3(t, (0, R), (.40, (17, 74, -13)), (.54, (17, 66, -25)), (.64, (15.5, 50, -27)), (.72, (15, 42, -25))), linha(t, (0, 1), (.8, 1), (1.0, 0))); p.mao(k, (22, 78, -9), u); p.prende(k, (14.0, 7.6 - .7 * b, -28.5), linha(t, (.54, 0), (.70, 1), (2.42, 1), (2.56, 0))); p.aponta(k, (.15, .5, -.8), (0, -1, -.4), c); p.aponta(k, (.10, -.97, -.22), (-.35, .1, 1), linha(t, (.42, 0), (.70, 1), (2.42, 1), (2.62, 0))); p.aponta(k, (.5, .8, -.1), (-.2, 0, -1), u); p.fecha[k] = -34 * c + 12 * q + 10 * b - 34 * u; p.cotovelo[k] = -12 * q
    m = linha(t, (.06, 0), (.38, 1), (2.7, 1), (3.15, 0)); finca(p, 2.2 * morro(t, .06, .30) + 2.0 * morro(t, 2.72, 2.98), 2.2 * morro(t, .14, .38) + 2.0 * morro(t, 2.86, 3.15), m, 2.8, -1.5)
    p.asas(.06 + .40 * c + .26 * q + .10 * b + .60 * u, 26 * c + 14 * q + 12 * b + 26 * u - 8 * i, 12 * c + 2 * q + 14 * b + 30 * u); p.pano(-8 * c + 33 * q - 8 * u, -10 * q + 6 * u); return p.cauda(0, -8 * c + 32 * q + 6 * b - 8 * u - 8 * i, 0, 0)


# ------------------------------------------------- Correntes de Magma -------------------------------------------------
PUXOES = ((.86, 1.18), (1.30, 1.62), (1.74, 2.10))
def skill_chains(t):
    """Correntes de Magma: recolhe os punhos em brasa, lança os dois braços (0,6 s), puxa as correntes em três trancos e, com as presas à frente, desce os dois punhos nelas em 2,65 s."""
    p = Pose(); c = linha(t, (0, 0), (.38, 1), (.46, 1), (.60, 0)); l = linha(t, (.44, 0), (.60, 1), (.76, 1), (2.16, 1), (2.30, 0)); h = sum(linha(t, (a, 0), (b, 1)) for a, b in PUXOES) / 3; e = sum(morro(t, a, b + .10) for a, b in PUXOES); o = linha(t, (2.10, 0), (2.38, 1), (2.52, 1), (2.65, 0)); s = linha(t, (2.50, 0), (2.65, 1), (2.95, 1), (3.45, 0)); i = impacto(t, 2.65, 1.2); g = l * (1 - max(o, s)); tr = treme(t, 7) * linha(t, (.7, 0), (.9, 1), (2.0, 1), (2.2, 0))
    f = linha(t, (.44, 0), (.60, 1), (.82, 1), (1.0, 0)); d = 7 * math.sin(3 * math.pi * h) * g
    p.tronco(8 * c - 11 * f + (4 + 5 * e) * g * (1 - f) + 10 * o - 40 * s + .4 * tr, d, .3 * tr, 0, -.8 * c - 3.2 * g - 1.6 * e * g + .8 * o - 11.5 * s - i, 2 * c - 4 * f + (3.0 + 1.6 * e) * g + 3 * s, 10 * c - 8 * f + 8 * e * g + 16 * o - 26 * s); p.olha(-2 * c + 9 * f + (2 - 5 * e) * g + 8 * o + 26 * s - 4 * i, -d); p.boca(10 * c + 26 * f + (10 + 18 * e) * g + 32 * o + 20 * s)
    for n, k in enumerate(LADOS):
        w = -1 if n else 1; z = -26.5 + 30.5 * h + 2.4 * w * math.sin(3 * math.pi * h); p.mao(k, (22, 50, 11), c); p.mao(k, (13.5 + 5.0 * h, 56 - 13.0 * h + .4 * tr, z), g if t < 2.10 else l * (1 - o) * (t < 2.4)); p.mao(k, (3.8, 79, -4), o); p.mao(k, (3.6, 45, -26), s); p.prende(k, (6.5, 9.4, -28.5), linha(t, (2.54, 0), (2.65, 1), (2.95, 1), (3.25, 0))); p.aponta(k, (0, .1, -1), (-1, 0, 0), max(g, f)); p.aponta(k, (0, -1, -.12), (-1, 0, 0), s); p.cotovelo[k] = -14 * c - 10 * o; p.fecha[k] = 100 * linha(t, (.02, 0), (.24, 1), (.50, 1), (.60, 0), (.70, 0), (.84, 1), (2.95, 1), (3.35, 0)) - 26 * morro(t, .50, .84)
    m = linha(t, (.06, 0), (.36, 1), (2.95, 1), (3.4, 0)); p.pe("_e", 2.6 * m, 2.2 * (morro(t, .06, .30) + morro(t, 2.95, 3.22)), -7 * m, 0); p.pe("_d", 2.0 * m, 2.2 * (morro(t, .14, .38) + morro(t, 3.1, 3.4)), 5 * m, 0)
    p.asas(.06 + .14 * c + .24 * g + .12 * e * g + .30 * o + .08 * s, 8 * c + 14 * g + 12 * e * g + 26 * o - 6 * i, 4 * c + 8 * g + 16 * e * g + 14 * o - 10 * s); p.pano(-4 * c + 8 * f + 28 * s, 4 * c - 10 * s); return p.cauda(0, 4 * c + 12 * g + 8 * e * g - 4 * o + 28 * s - 6 * i, 0, 0, 10 * math.sin(3 * math.pi * h) * g)


def skill_supernova(t):
    """Supernova: no ar, encolhe-se em volta do núcleo, envolto nas próprias asas, tremendo cada vez mais (8 s); aos 8 s abre tudo de uma vez."""
    p = Pose(); c = linha(t, (0, 0), (1.1, 1), (7.55, 1), (7.95, 1.12), (8.05, 0)); b = linha(t, (7.95, 0), (8.06, 1), (8.45, 1), (8.75, .0)); g = max(0, min(1, (t - 1) / 6.9)) * linha(t, (7.9, 1), (8.0, 0)); tr = treme(t, 5 + 4 * g) * (.25 + .9 * g) * c; r = onda(t / (1.6 - .8 * g)) * c
    p.tronco(-7 * c + 16 * b, 0, .8 * tr, .3 * tr, 2 + 1.2 * onda(t / 2) - 1.5 * c, 0, -20 * c + 28 * b + 1.5 * r); p.olha(-26 * c + 30 * b + 1.2 * tr); p.boca(10 * c * g + 44 * b)
    for k, d in (("_e", 0), ("_d", 1)): s = 1 if d else -1; p.mao(k, (3.5 + .5 * r, 52 + 3.0 * s + .3 * tr, -14.5), min(1, c)); p.mao(k, (28, 74, -3), b); p.aponta(k, (-.8, .5, -.1), (0, -.1, 1), min(1, c)); p.aponta(k, (1, .5, 0), (0, .2, -1), b); p.fecha[k] = 30 * c + 6 * tr - 42 * b; p.pe(k, -1.2 * c + 2.5 * b, 10.5 * c + .5 * r + 1.0 * b, -4 * c + 3 * b, -40 * c * .6 - 30 * b)
    # as asas se fecham à frente dele como um casulo e, na explosão, abrem até o alto
    ab = linha(t, (0, .6), (1.1, .52), (7.9, .50), (8.06, 1)) if t < 8.1 else 1 - .3 * linha(t, (8.4, 0), (8.75, 1)); p.asas(ab, -30 * c + 40 * b + 2 * r, -46 * c + 46 * b + 3 * r + 2 * tr, -76 * c + 6 * b); p.pano(-24 * c + 10 * b, 20 * c - 10 * b); return p.cauda(0, -40 * c - 10 * b, 0, 0)
def exposed(t):
    """Supernova interrompida: desaba de joelhos, com o peito aberto e os braços bambos, arfa por 3 s e se força de pé."""
    p = Pose(); q = linha(t, (0, 0), (.35, 1), (3.15, 1), (3.85, 0)); i = impacto(t, .35, 1.2); o = onda(t / .75) * q; s = linha(t, (2.9, 0), (3.2, 1), (3.5, 1), (3.8, 0)) * onda((t - 2.9) / .22); r = linha(t, (0, 0), (.12, 1), (.35, 0)); x = onda(t / 1.5) * q
    p.tronco(10 * r - 5 * q + 2 * o, 4 * x, 2.5 * x, 0, -14.5 * q - i, 3 * r + 2 * q, 14 * r - 11 * q + 5 * o); p.olha(18 * r - 20 * q + 5 * o - 5 * i, 8 * x + 12 * s, 9 * x); p.boca(30 * r + 18 * q + 6 * o)
    for k, d in (("_e", 0), ("_d", 1)): w = 1 if d else -1; p.mao(k, (24, 58, 0), r); p.mao(k, (18.5 + .5 * x * w, 36.5 + .8 * o, -6 + 1.2 * x * w), q); p.fecha[k] = -20 * r + 6 * o; p.pe(k, 2.6 * q, .6 * q + 2 * morro(t, 3.2 + .2 * d, 3.55 + .2 * d), (-7 if d else 8) * q, 0 if d else -52 * q)
    p.asas(.16 * q + .4 * r, -26 * q + 10 * r + 3 * o, -34 * q + 5 * o); p.pano(16 * q, -8 * q); return p.cauda(t / 3, 18 * q, 2, 6 * q)


def skill_roar(t):
    """Rugido da mudança de fase: curva-se cerrando os punhos e em 0,5 s abre peito, braços e asas de uma vez, rugindo para o alto."""
    p = Pose(); c = linha(t, (0, 0), (.32, 1), (.42, 1), (.52, 0)); b = linha(t, (.40, 0), (.55, 1), (1.45, 1), (1.98, 0)); tr = treme(t, 7) * linha(t, (.5, 0), (.6, 1), (1.35, 1), (1.6, 0)); i = impacto(t, .54)
    p.tronco(-20 * c + 10 * b, 0, .4 * tr, 0, -6 * c - .8 * b - .5 * i, 2 * c, -18 * c + 20 * b); p.olha(-14 * c + 20 * b + tr, 5 * onda((t - .5) / .9) * b, 1.5 * tr); p.boca(6 * c + 44 * b + 2 * tr); p.punhos(max(c, b))
    for k, d in (("_e", 0), ("_d", 1)): p.mao(k, (9, 44, -15), c); p.mao(k, (24.5 + .3 * tr, 50 + .3 * tr, 2), b); p.cotovelo[k] = -10 * b
    m = linha(t, (.08, 0), (.36, 1), (1.6, 1), (1.95, 0)); finca(p, 2.2 * morro(t, .08, .32) + 2 * morro(t, 1.6, 1.86), 2.2 * morro(t, .14, .38) + 2 * morro(t, 1.7, 1.96), m, 2.8, -1.5); p.asas(.10 * c + .95 * b, 24 * b - 8 * i, -8 * c + 34 * b + 4 * tr); p.pano(14 * c - 8 * b, 6 * b); return p.cauda(t / .9, 14 * c - 8 * b, 3 * b, 9 * b)


def death(t):
    """Cambaleia com o peito em brasa, cai de joelhos, tenta erguer um punho e tomba para a frente sobre as asas. 3 s, como o BossDeath."""
    p = Pose(); s = linha(t, (0, 0), (.24, 1), (.70, 0)); j = linha(t, (.50, 0), (.90, 1), (1.75, 1), (2.35, 0)); u = linha(t, (1.0, 0), (1.40, 1), (1.70, 1), (2.10, 0)); c = linha(t, (1.72, 0), (2.34, 1)); i = impacto(t, .90, .9) + impacto(t, 2.34, .9); tr = treme(t, 4) * linha(t, (.9, 0), (1.1, 1), (1.7, 1), (1.9, 0))
    p.tronco(12 * s - 6 * j - 77 * c, 8 * s, 4 * s + .5 * tr - 2 * c, 0, -14.5 * j - 23.0 * c - .6 * i, 3 * s + 2 * j - 6 * c, 14 * s - 14 * j + 8 * u + 3 * c); p.olha(18 * s - 18 * j + 30 * u + 64 * c + tr, 10 * s + 14 * c, 6 * c); p.boca(34 * s + 16 * j + 20 * u + 6 * c)
    for k, d in (("_e", 0), ("_d", 1)):
        w = 1 if d else -1; p.mao(k, (22, 54, -3), s); p.mao(k, (18, 37, -6), j); p.fecha[k] = -26 * s
        if d: p.mao(k, (13, 66, -20), u); p.fecha[k] += 80 * u
        p.prende(k, (20 + 4 * d, 7.5, -26 + 7 * d), c); p.cotovelo[k] = 70 * c; p.aponta(k, (.2, -.05, -1), (0, -1, 0), c)
        p.pe(k, 2.6 * j + 3 * c, .6 * j + 1.6 * c, (-7 if d else 8) * j + (15 - 3 * d) * c, (0 if d else -52) * j - 82 * c)
    p.asas(.3 * s + .14 * j + .72 * c, 14 * s - 26 * j + 2 * c, 20 * s - 34 * j - 12 * c, 4 * c); p.pano(16 * j + 4 * c, -8 * j); return p.cauda(0, 18 * j - 64 * c, 0, 0, 22 * c)


LISTA = [("idle", 4, "loop", idle), ("walk", 1.8, "loop", walk), ("run", .9, "loop", run), ("fly_idle", 1.2, "loop", fly_idle), ("fly", .8, "loop", fly),
         ("attack_hook", 1.10, "once", attack_hook), ("attack_slam", 1.25, "once", attack_slam), ("attack_horns", 1.10, "once", attack_horns), ("fly_claw", .90, "once", fly_claw), ("clear", .5, "once", lambda t: clear(t, "_d")), ("clear_m", .5, "once", lambda t: clear(t, "_e")),
         ("skill_flame", 4.5, "once", skill_flame), ("fly_flame", 4.5, "once", fly_flame), ("skill_fireballs", 3.75, "once", skill_fireballs), ("fly_fireballs", 3.75, "once", fly_fireballs), ("skill_pyrodama", 5.5, "once", skill_pyrodama),
         ("drag_rush", .5, "loop", drag_rush), ("drag", .4, "loop", drag), ("drag_throw", .8, "once", drag_throw), ("dive_rise", 1.5, "hold", dive_rise), ("dive_fall", .6, "loop", dive_fall), ("dive_land", 1.15, "once", dive_land),
         ("skill_piston", 2.0, "once", skill_piston), ("skill_seismic", 2.5, "once", skill_seismic), ("skill_mountain", 2.75, "once", skill_mountain), ("charge_wind", 1.2, "hold", charge_wind), ("charge", .5, "loop", charge), ("charge_toss", .9, "once", charge_toss), ("dazed", 3, "once", dazed),
         ("skill_gale", 1.85, "once", skill_gale), ("fly_gale", 1.85, "once", fly_gale), ("skill_column", 3.25, "once", skill_column), ("skill_chains", 3.5, "once", skill_chains),
         ("skill_supernova", 8.75, "once", skill_supernova), ("exposed", 4, "once", exposed), ("skill_roar", 2, "once", skill_roar), ("death", 3, "hold", death)]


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


def pose(nome, t): return next(l[3] for l in LISTA if l[0] == nome)(t).resolve()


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
                limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.45, position=.08, scale=.01)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


if __name__ == "__main__": print({k: (len(a["ossos"]), sum(len(c) for o in a["ossos"].values() for c in o.values())) for k, a in montar().items()})
