"""
As animações do Zasworder. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do
Blockbench 5: ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente e leva para a frente o que pende; y+ vira para
a esquerda dele; z+ tomba para a esquerda dele.

As pernas são resolvidas por cinemática inversa: cada pé tem um alvo e fica cravado no chão. Os braços das lâminas são apontados: `frente`
(0 = para o lado, 90 = para a frente, negativo = para trás), `sobe` e `gira` de cada junta. `walk` e `run` são tocados pela distância
percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e habilidades são os do ZasworderEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ossos, cubos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
PES = ("_e", "_d")
AP, DUR_P, AG, DUR_G = 7.2, .60, 11.0, .36       # meia passada (unidades) e fração da volta com o pé no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G)
ESP = np.diag([-1.0, 1, 1])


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
    """osso -> [rx, ry, rz, px, py, pz]; `arma`: para onde aponta cada junta dos braços das lâminas; `pes`: desvio de cada pé."""
    def __init__(self): super().__init__(); self.pes = {k: [0.0, 0.0, 0.0, 0.0] for k in PES}; self.escala = {}; self.volta = 0.0; self.arma = {o + k: [0.0, 0.0, 0.0] for o in ("braco", "antebraco", "lamina") for k in PES}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def pe(self, qual, dx=0, dy=0, dz=0, giro=0):
        for i, a in enumerate((dx, dy, dz, giro)): self.pes[qual][i] += a
        return self
    def pescoco(self, x=0, cabeca=0, y=0, z=0):
        for o, w in (("pescoco_1", .55), ("pescoco_2", .45)): self.soma(o, x * w, y * w * .7, z * w * .4)
        return self.soma("cabeca", cabeca, y * .3, z * .6)
    def boca(self, a): return self.soma("mandibula", -a)
    def cauda(self, f, base=0, amp=1.2, lado=4.0, y=0):
        """Uma onda que corre da raiz à ponta; `base` negativo ergue, `y` encurva toda para o lado."""
        for i in range(4): self.soma(f"cauda{i + 1}", base * (1.4, 1.1, .9, .6)[i] / 4 + amp * onda(f * 2, .8 * i) * (.6 + .16 * i), y / 4 + lado * onda(f, .75 * i) * (.5 + .22 * i))
        return self
    def braco(self, k, frente=0, sobe=0, gira=0, w=1.0): return self._arma("braco" + k, frente, sobe, gira, w)
    def cotovelo(self, k, frente=0, sobe=0, gira=0, w=1.0): return self._arma("antebraco" + k, frente, sobe, gira, w)
    def lamina(self, k, frente=0, sobe=0, gira=0, w=1.0): return self._arma("lamina" + k, frente, sobe, gira, w)
    def _arma(self, o, *v):
        for i, a in enumerate(v[:3]): self.arma[o][i] += a * v[3]
        return self
    def gancho(self, k, ombro=0, cotovelo=0, punho=0, abre=0):
        """O braço do gancho: `ombro` o leva para a frente, `cotovelo` e `punho` erguem o que vem depois, `abre` o afasta do corpo."""
        s = -1 if k == "_e" else 1; self.soma("umero" + k, ombro, 0, s * abre); self.soma("radio" + k, cotovelo); self.soma("gancho" + k, punho); return self
    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3)
        return A @ rot(*v[:3]), V + A @ (PIVO[osso] - base + v[3:])
    def _soma(self, osso, R): self.soma(osso, *euler(R))
    def resolve_bracos(self):
        """Do lado esquerdo o braço aponta para -x: `frente` o gira em volta do eixo vertical, `sobe` o ergue na direção para onde ele aponta."""
        for o, (f, s, g) in self.arma.items():
            y = math.radians(-f); d = np.array([-math.cos(y), 0, math.sin(y)]); R = eixo(np.cross(d, [0, 1, 0]), s) @ rot(0, -f, 0) @ rot(g, 0, 0); self._soma(o, R if o.endswith("_e") else ESP @ R @ ESP)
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
def lados(): return (("_e", 1), ("_d", -1))
def impacto(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 7) * math.cos((t - t0) * 24) if t >= t0 else 0.0


def base(t, f=None, r=1.0):
    """Respiração e um leve balanço em tudo: o corpo de onde as outras poses partem."""
    f = t / 4 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f * 2, a)
    p.soma("corpo", .5 * o(.4), 0, r * .6 * onda(f), r * .4 * onda(f, .2), .5 * o(.5), 0); p.soma("torax", .9 * o()); p.pescoco(2.6 * o(.9), -2.0 * o(1.3), r * 4 * onda(f, 1.1), r * 1.6 * onda(f, 2)); p.boca(r * (2 + 2 * o(1.4)))
    for k, d in zip(PES, (0, 1.1)): p.braco(k, 2 * o(.6 + d), 2.6 * o(.2 + d)); p.cotovelo(k, 3 * o(1.1 + d), -2 * o(.8 + d)); p.lamina(k, 5 * o(1.7 + d), 2 * o(1.2 + d)); p.gancho(k, 2 * o(.7 + d), 3 * o(1.3 + d), 5 * o(1.9 + d))
    return p.cauda(f, 0, r, 5 * r)
def agacha(p, w=1.0, y=6.0, x=8.0): p.soma("corpo", -x * w, 0, 0, 0, -y * w, 1.0 * w); p.pescoco(x * .6 * w, x * .4 * w); return p.cauda(0, x * w, 0, 0)
def finca(p, w, abre=2.2, recua=2.0):
    """Os pés se afastam para aguentar o golpe."""
    p.pe("_e", -abre * w, 0, -recua * w); p.pe("_d", abre * w, 0, recua * w); return p


# =================================================== parado e andando ===================================================
def idle(t):
    p = base(t); s = linha(t, (1.2, 0), (1.6, 1), (2.6, 1), (3.0, 0)); r = onda(t * 2.5) * s
    # olha para uma lâmina e raspa a outra nela, afiando a ferrugem
    p.pescoco(-3 * s, 2 * s, 22 * s, 6 * s); p.braco("_e", 62 * s, -6 * s); p.braco("_d", 48 * s, 0); p.cotovelo("_e", 40 * s, 10 * s); p.cotovelo("_d", 52 * s + 6 * r, 8 * s); p.lamina("_d", 10 * r, 6 * r); p.lamina("_e", -4 * r)
    for k, d in (("_e", .0), ("_d", .2)): q = morro(t - d, .3, 1.1); p.gancho(k, 6 * q, 16 * q, -26 * q)
    return p


def ciclo(p, k, f, meia, chao, ergue, centro, bico):
    """Um pé na volta `f`: no chão vai para trás na velocidade do corpo, soltando o calcanhar; no ar volta para a frente em arco."""
    f %= 1
    if f < chao: u = f / chao; p.pe(k, 0, .055 * bico * max(0, u - .62) / .38, centro - meia + 2 * meia * u, -bico * .55 * max(0, (u - .62) / .38) ** 1.4 + 9 * max(0, 1 - u * 6)); return
    u = (f - chao) / (1 - chao); h = math.sin(math.pi * u ** .8); v = 2 * meia / chao * (1 - chao); a, b = centro + meia, centro - meia
    z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(k, 0, ergue * h + .055 * bico * (1 - u) ** 2, z, curva(u, (0, -bico * .55), (.3, -bico), (.68, -bico * .25), (.88, 14), (1, 9)))

def walk(t):
    """Pesado e balançado: o quadril gira com a perna, o peito compensa, a cabeça fica firme e as lâminas pendem para os lados."""
    f = t / 1.5; p = base(t, f, .35)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AP, DUR_P, 4.6, 0, 42)
    p.soma("corpo", -1 + 1.2 * onda(2 * f, 1.1), 0, 0, 1.0 * onda(f, -1.2), -1.0 + .8 * onda(2 * f, .5), 0); p.soma("bacia", 0, 5 * onda(f, 1.75), 2.2 * onda(f, -1.2)); p.soma("torax", 1.2 * onda(2 * f, 1.8), -5 * onda(f, 1.75), -1.4 * onda(f, -1.2))
    p.pescoco(1 + 3.5 * onda(2 * f, 2.2), 1 - 3 * onda(2 * f, 2.6), 5 * onda(f, 1.75), 0)
    for k, s in lados(): o = s * onda(f, 1.75); p.braco(k, 8 + 9 * o, -8 + 3 * onda(2 * f, 1.2)); p.cotovelo(k, 8 + 8 * s * onda(f, 2.3)); p.lamina(k, 7 * s * onda(f, 2.8), -5 * onda(2 * f, 1.9)); p.gancho(k, -7 * o, 6 * s * onda(f, 2.5), 7 * s * onda(f, 3.1))
    return p.cauda(f, -2, 1, 6)


def run(t):
    """Corre baixo como um raptor: o corpo na horizontal, as lâminas varridas para trás e os ganchos prontos na frente."""
    f = t / .64; p = Pose()
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AG, DUR_G, 8.5, 1.0, 62)
    p.soma("corpo", -9 + 2.0 * onda(2 * f, 1.0), 0, 0, .8 * onda(f, -1.2), -1.8 + 1.7 * onda(2 * f, .3), -.5); p.soma("bacia", 0, 7 * onda(f, 1.75), 2 * onda(f, -1.2)); p.soma("torax", -2 + 1.5 * onda(2 * f, 1.6), -7 * onda(f, 1.75), 0)
    p.pescoco(5 - 4 * onda(2 * f, 1.8), 7 + 2.5 * onda(2 * f, 2.4), 5 * onda(f, 1.75), 0); p.boca(9 + 4 * onda(2 * f, 1.3))
    for k, s in lados(): o = s * onda(f, 1.75); p.braco(k, -34 + 7 * o, 4 + 4 * onda(2 * f, 1.4)); p.cotovelo(k, -22 + 5 * o, 6); p.lamina(k, -16 + 6 * s * onda(f, 2.6), 5 * onda(2 * f, 2.0)); p.gancho(k, 10 - 12 * o, 14 + 8 * s * onda(f, 2.5), -8 + 8 * s * onda(f, 3.1))
    return p.cauda(f, 6, 2.5, 6)


def jump(t):
    """O salto pequeno: estica as pernas, abre as lâminas e recolhe os pés para cair."""
    p = Pose(); e = K(t, (0, 0), (.14, 1), (.34, .35), (.75, 0)); r = linha(t, (.16, 0), (.60, 1)); p.soma("corpo", 12 * e - 7 * r); p.pescoco(-6 * e + 5 * r, -5 * e + 3 * r); p.boca(5 + 10 * e)
    for k, s in (("_e", 0), ("_d", 1)): p.braco(k, -20 * e + 12 * r, 22 * e + 26 * r); p.cotovelo(k, 0, 10 * r); p.gancho(k, -16 * e + 8 * r, -10 * e + 14 * r); p.pe(k, 0, 1.0 * e + 7.0 * r, 5 * e - 1.5 * r + 1.5 * s * r, -44 * e - 20 * r)
    return p.cauda(0, -6 * e - 6 * r, 0, 0)
def land(t):
    """Os joelhos engolem a queda e as lâminas batem para baixo; o contato é em 0,1 s."""
    p = Pose(); q = K(t, (0, .1), (.10, .3), (.24, 1), (.42, .8), (.95, 0)); i = impacto(t, .1); agacha(p, q, 7.5, 9); p.soma("corpo", 0, 0, 0, 0, -.6 * i); w = linha(t, (0, 1), (.12, 0))
    for k in PES: p.braco(k, 12 * w - 6 * q, 26 * w - 20 * q - 6 * i); p.lamina(k, 0, -10 * i); p.gancho(k, 4 * q, 10 * q); p.pe(k, 0, 6.5 * w, 0, -18 * w)
    return finca(p, q, 1.6, 0)


# ================================================== golpes corpo a corpo ================================================
def golpe(t):
    """Uma foiçada larga com a lâmina esquerda, da ponta de trás até cruzar a frente: o fio passa pelo alvo em 0,4 s."""
    p = base(t, t / 3, .2); a = K(t, (0, 0), (.24, 1), (.33, .85), (.40, 0), (.9, 0)); c = K(t, (.27, 0), (.40, .72), (.50, 1), (.62, .95), (.90, 0)); i = impacto(t, .42, .5)
    p.soma("corpo", -2 * a - 7 * c, 5 * a - 9 * c, 2 * a - 3 * c, 0, -1.4 * a - 3 * c - .5 * i, 1.5 * a - 4 * c); p.soma("torax", 0, 12 * a - 26 * c, 0); p.pescoco(6 * c, 4 * c, -12 * a + 24 * c); p.boca(8 * a + 18 * c); p.cauda(0, 4 * c, 0, 0, -16 * a + 26 * c)
    p.braco("_e", -52 * a + 88 * c, 26 * a - 12 * c, -10 * a); p.cotovelo("_e", -26 * a + 34 * c, 10 * a - 4 * c); p.lamina("_e", -24 * a + 34 * c, 0, 0); p.braco("_d", 14 * a - 36 * c, 6 * a + 14 * c); p.cotovelo("_d", -14 * c); p.gancho("_e", -8 * a - 14 * c, 10 * a); p.gancho("_d", 10 * a, 12 * a + 10 * c)
    p.pe("_e", 0, 2.6 * morro(t, .16, .40), -6 * linha(t, (.16, 0), (.40, 1), (.62, 1), (.88, 0))); p.pe("_e", 0, 1.6 * morro(t, .62, .88)); return p
def tesoura(t):
    """As duas lâminas abrem para trás e fecham como uma tesoura em volta do alvo: as pontas se cruzam em 0,45 s."""
    p = base(t, t / 3, .2); a = K(t, (0, 0), (.28, 1), (.37, .9), (.45, 0), (1.0, 0)); c = K(t, (.30, 0), (.45, .85), (.55, 1), (.70, .9), (1.0, 0)); i = impacto(t, .47, .6)
    p.soma("corpo", 7 * a - 12 * c, 0, 0, 0, .6 * a - 4 * c - .6 * i, 3 * a - 5 * c); p.soma("torax", 7 * a - 6 * c); p.pescoco(8 * a - 3 * c, -8 * a + 14 * c); p.boca(20 * a + 8 * c); p.cauda(0, -8 * a + 14 * c, 0, 0)
    for k, s in lados(): p.braco(k, -48 * a + (74 + 6 * s) * c, 30 * a - 14 * c, 0); p.cotovelo(k, -24 * a + 42 * c, 12 * a); p.lamina(k, -20 * a + 30 * c, (4 * s) * c); p.gancho(k, -14 * a - 10 * c, -10 * a + 8 * c, 0, 10 * a)
    return finca(p, linha(t, (.10, 0), (.40, 1), (.75, 1), (1.0, 0)), 1.6, 2.4)
def rasga(t):
    """Os dois ganchos sobem, cravam no alvo e o rasgam para baixo, com a cabeça indo junto: o contato é em 0,4 s."""
    p = base(t, t / 3, .2); a = K(t, (0, 0), (.24, 1), (.32, .95), (.42, .1), (.6, 0)); c = K(t, (.28, 0), (.40, .8), (.50, 1), (.66, .8), (.95, 0)); i = impacto(t, .42, .6)
    p.soma("corpo", 11 * a - 13 * c, 0, 0, 0, 1.0 * a - 3.4 * c - .5 * i, 2 * a - 4 * c); p.soma("torax", 8 * a - 8 * c); p.pescoco(10 * a - 9 * c, -10 * a + 6 * c); p.boca(28 * a + 10 * c); p.cauda(0, -12 * a + 15 * c, 0, 0)
    for k, s in lados(): p.gancho(k, 62 * a + 10 * c, 44 * a - 4 * c, 24 * a - 30 * c, 9 * a - 5 * c); p.braco(k, -22 * a - 10 * c, 20 * a + 8 * c); p.cotovelo(k, -10 * a, 8 * a)
    return finca(p, linha(t, (.08, 0), (.36, 1), (.7, 1), (.94, 0)), 1.2, 2.0)


# ====================================================== habilidades =====================================================
def corte(t, alto):
    """O Corte de Ferrugem: mira por 0,6 s com a lâmina armada, corta em 1,0 s e devolve com a outra em 1,5 s."""
    p = base(t, t / 3, .2)
    for k, s, t0, ini in (("_e", 1, 1.0, .0), ("_d", -1, 1.5, 1.05)):
        o = "_d" if k == "_e" else "_e"; a = K(t, (ini, 0), (t0 - .38, 1), (t0 - .12, 1.08), (t0 + .02, 0), (2.0, 0)) if t < t0 + .02 else 0; c = K(t, (t0 - .10, 0), (t0, .7), (t0 + .10, 1), (t0 + .24, .92), (min(2.0, t0 + .5), 0)) if t > t0 - .1 else 0; i = impacto(t, t0 + .02, .5)
        if alto:       # de cima para baixo, até o fio morder o chão
            p.soma("corpo", 9 * a - 14 * c, 0, 0, 0, 1.0 * a - 4.5 * c - .6 * i, 2 * a - 4 * c); p.soma("torax", 7 * a - 7 * c, s * (4 * a - 6 * c)); p.pescoco(-3 * a + 4 * c, -6 * a + 12 * c); p.braco(k, 34 * a + 82 * c, 66 * a - 16 * c); p.cotovelo(k, 12 * a + 6 * c, 34 * a - 6 * c); p.lamina(k, 0, 24 * a - 8 * c, -40 * a - 74 * c); p.braco(o, -12 * a - 26 * c, 10 * a)
        else:       # de lado a lado, rente
            p.soma("corpo", -5 * a - 8 * c, s * (8 * a - 12 * c), 0, 0, -2.4 * a - 4.2 * c - .4 * i, 2 * a - 4 * c); p.soma("torax", 0, s * (20 * a - 34 * c)); p.pescoco(4 * a + 6 * c, 3 * a + 4 * c, s * (-20 * a + 32 * c)); p.braco(k, -66 * a + 92 * c, 14 * a - 14 * c); p.cotovelo(k, -34 * a + 38 * c, 6 * a); p.lamina(k, -26 * a + 34 * c); p.braco(o, 22 * a - 34 * c, 4 * a + 10 * c); p.cauda(0, 0, 0, 0, s * (-20 * a + 30 * c))
        p.boca(8 * a + 22 * c); p.gancho(k, -10 * a - 8 * c, 14 * a); p.gancho(o, 8 * a, 14 * a + 6 * c)
    p.cauda(0, 6 * linha(t, (.3, 0), (.6, 1), (1.7, 1), (2.0, 0)), 0, 0); return finca(p, linha(t, (.10, 0), (.45, 1), (1.65, 1), (1.95, 0)), 2.2, 3.4)
def corte_h(t): return corte(t, False)
def corte_v(t): return corte(t, True)


def portal(t):
    """Fecha as lâminas no peito e mergulha (1 s); sai rasgando para cima, com o corte em 1,7 s."""
    p = base(t, t / 3, .2); d = linha(t, (0, 0), (.30, 1), (1.45, 1), (1.62, 0)); b = linha(t, (1.0, 0), (1.35, 1), (1.56, 1), (1.70, 0)); c = K(t, (1.54, 0), (1.70, .8), (1.82, 1), (2.02, .85), (2.5, 0)) if t > 1.54 else 0; tr = treme(t, 6) * morro(t, .1, 1.0)
    p.soma("corpo", -12 * d + 13 * c, 0, 0, .2 * tr, -5 * d + 1.4 * c, 0); p.soma("torax", -8 * d + 10 * c); p.pescoco(-14 * d + 12 * c, -12 * d - 6 * c); p.boca(34 * c); p.cauda(0, 16 * d - 14 * c, 0, 0)
    for k, s in lados(): p.braco(k, 58 * d + 34 * c, -26 * d - 10 * b + 58 * c); p.cotovelo(k, 62 * d - 14 * c, 4 * d + 18 * c); p.lamina(k, 26 * d - 12 * c, 10 * c, 24 * c); p.gancho(k, 14 * d + 26 * c, 24 * d + 18 * c, -20 * d); p.pe(k, -s * 1.4 * c, 0, 0)
    return p


def pavor(t):
    """O Vício de Pavor: ergue a cabeça, abre as quatro armas e ruge (1,0 s); encara o alvo preso, se agacha e avança com o corte cruzado em 2,3 s."""
    p = base(t, t / 3, .2); a = linha(t, (0, 0), (.55, 1), (.85, 1), (1.0, 0)); r = linha(t, (.84, 0), (1.0, 1), (1.55, 1), (1.85, 0)); f = linha(t, (1.62, 0), (1.92, 1), (2.06, 1), (2.20, 0)); c = K(t, (2.12, 0), (2.30, .85), (2.42, 1), (2.60, .9), (3.1, 0)) if t > 2.12 else 0; tr = treme(t, 7) * r; i = impacto(t, 2.32, .6)
    p.soma("corpo", 10 * a - 4 * r - 11 * f - 12 * c, 0, 0, .15 * tr, 1.2 * a - 1.5 * r - 6 * f - 4 * c - .5 * i, 2 * a - 1.5 * r + 2 * f - 4 * c); p.soma("torax", 9 * a - 2 * r - 4 * c); p.pescoco(12 * a - 12 * r + .7 * tr + 8 * f + 2 * c, -20 * a + 14 * r + .8 * tr + 7 * f + 10 * c, 0, 2 * tr); p.boca(10 * a + 44 * r + 2 * tr + 6 * f + 14 * c); p.cauda(t, -10 * a + 6 * r + 14 * f + 12 * c, .6 * r, 5 * r)
    for k, s in lados(): p.braco(k, -12 * a - 18 * r - 46 * f + (76 + 5 * s) * c, 26 * a + 34 * r + 12 * f - 14 * c); p.cotovelo(k, 10 * a - 8 * r - 26 * f + 40 * c, 16 * a + 22 * r + 6 * f); p.lamina(k, 4 * tr - 18 * f + 28 * c, 14 * r); p.gancho(k, 20 * a + 34 * r + 6 * f - 10 * c, 20 * a + 34 * r + 12 * f, 10 * r + 3 * tr, 14 * r)
    return finca(p, linha(t, (.3, 0), (.6, 1), (1.6, 1), (1.75, 0)) + linha(t, (2.1, 0), (2.28, 1), (2.75, 1), (3.05, 0)), 2.2, 1.6)


def salto(t):
    """Junta força rente ao chão e dispara em 1,0 s."""
    p = base(t, t / 3, .2); q = K(t, (0, 0), (.5, .8), (.86, 1.05), (.97, .2), (1.1, 0)); e = linha(t, (.88, 0), (1.0, 1)); tr = treme(t, 6) * linha(t, (.4, 0), (.8, 1), (.95, 0)); agacha(p, q, 10, 13); p.soma("corpo", 14 * e, 0, 0, .15 * tr, 0, 0); p.pescoco(-8 * e, -8 * e + .6 * tr); p.boca(10 * q + 26 * e)
    for k in PES: p.braco(k, -38 * q - 16 * e, 22 * q - 8 * e); p.cotovelo(k, -20 * q); p.lamina(k, -14 * q + 2 * tr); p.gancho(k, -12 * q - 20 * e, 16 * q); p.pe(k, 0, 1.6 * e, 4 * e, -40 * e)
    return finca(p, q, 1.8, 0)
def salto_ar(t):
    """No ar por 2 s: estica-se, recolhe as pernas no alto e cai com as duas lâminas erguidas acima da cabeça."""
    p = Pose(); e = linha(t, (0, 1), (.55, 0)); r = linha(t, (.25, 0), (.9, 1)); q = linha(t, (.85, 0), (1.5, 1)); o = onda(t * 1.6)
    p.soma("corpo", 14 * e + 4 * r - 20 * q); p.soma("torax", 8 * q); p.pescoco(-8 * e + 2 * r - 8 * q, -8 * e + 6 * q); p.boca(26 * e + 10 * r + 20 * q)
    for k, s in lados(): p.braco(k, -54 * e + 24 * r + 26 * q, 14 * e + 30 * r + 40 * q + 3 * o); p.cotovelo(k, 10 * r + 6 * q, 14 * r + 30 * q); p.lamina(k, 0, 24 * q, -46 * q); p.gancho(k, -32 * e + 14 * r + 10 * q, 16 * e + 18 * r); p.pe(k, 0, 1.6 * e + 9 * r - 3.5 * q, 4 * e - 2 * r - s * 1.2 * r, -40 * e - 24 * r + 14 * q)
    return p.cauda(t, -8 * e - 10 * r + 26 * q, 1, 2)
def salto_pouso(t):
    """Cai com tudo: as lâminas descem de cima e mordem o chão no instante do impacto (0,1 s)."""
    p = Pose(); w = linha(t, (0, 1), (.10, 0)); q = K(t, (0, .2), (.10, .8), (.22, 1.05), (.62, .95), (1.2, 0)); i = impacto(t, .1, 1.2); p.soma("corpo", -16 * w - 14 * q, 0, 0, 0, -8.5 * q - 1.0 * i, -1 * q); p.soma("torax", 8 * w - 4 * q); p.pescoco(-6 * w + 8 * q - 4 * i, 6 * w + 12 * q); p.boca(20 * w + 26 * q); p.cauda(0, 16 * w + 18 * q - 10 * i, 0, 0)
    for k, s in lados(): p.braco(k, 50 * w + 72 * q, 70 * w - 20 * q); p.cotovelo(k, 16 * w - 4 * q, 44 * w - 4 * q); p.lamina(k, 0, 24 * w - 4 * i, -46 * w - 66 * q); p.gancho(k, 24 * w - 24 * q, 18 * w + 14 * q, 0, 8 * q); p.pe(k, 0, 5.5 * w, -2 * w, -10 * w)
    return finca(p, q, 2.6, 0)


def primordial(t, voltas=1):
    """O Corte Primordial: enrola-se nas próprias lâminas por 3 s, tremendo cada vez mais, e as solta numa volta inteira. Na fase final, duas."""
    fim = 3.0 + .8 * (voltas - 1); p = base(t, t / 3, .2); d = linha(t, (0, 0), (.7, .8), (2.75, 1), (2.98, 0)); s_ = linha(t, (2.90, 0), (3.02, 1), (fim + .55, 1), (fim + 1.2, 0)); g = 0.0
    for n in range(voltas): g += 360 * linha(t, (2.90 + .8 * n, 0), (3.45 + .8 * n, 1))
    tr = treme(t, 7) * linha(t, (.6, 0), (2.8, 1), (2.95, 0)); entre_ = morro(t, 3.45, 3.78) if voltas > 1 else 0
    p.soma("corpo", -12 * d - 5 * s_, -38 * d + g, 0, .22 * tr, -8.5 * d - 4 * s_ - 2 * entre_, .5 * d); p.volta = g; p.soma("torax", -7 * d, -14 * d); p.pescoco(-8 * d + 5 * s_ + .5 * tr, -8 * d + 5 * s_ + .7 * tr, 30 * d); p.boca(6 * d + 1.5 * tr + 40 * s_); p.cauda(t, 12 * d + 8 * s_, .4, 1.5, 34 * d - 18 * s_)
    for k, s in lados(): p.braco(k, (72 - 6 * s) * d - 8 * s_, -20 * d + 3 * s_); p.cotovelo(k, 62 * d - 8 * s_, 8 * d + 2 * tr * d); p.lamina(k, 40 * d - 12 * s_ + 1.5 * tr); p.gancho(k, -8 * d + 12 * s_, 20 * d + 18 * s_, -16 * d + 2 * tr, 6 * s_)
    return finca(p, d * .9 + s_ * .5, 2.4, 1.5)
def primordial_2(t): return primordial(t, 2)


def cleave_rush(t):
    """Cleave Rush: finca os pés e despeja seis cortes, um a cada 0,25 s a partir de 0,6 s, com as lâminas se revezando."""
    p = base(t, t / 3, .2); w = linha(t, (0, 0), (.45, 1), (1.95, 1), (2.4, 0)); p.soma("corpo", -8 * w, 0, 0, 0, -4.5 * w, -1.5 * w); p.pescoco(5 * w, 6 * w); p.boca(24 * w + 3 * treme(t, 6) * w); p.cauda(t * 2, 9 * w, .6 * w, 5 * w)
    for n in range(6):
        t0 = .60 + .25 * n; k, s = lados()[n % 2]; o = "_d" if k == "_e" else "_e"
        if n < 2: a = K(t, (.05 + .2 * n, 0), (.40 + .22 * n, 1), (t0, 0))
        else: a = K(t, (t0 - .30, 0), (t0 - .13, 1), (t0, 0)) if t0 - .30 < t < t0 else 0
        if t >= t0: a = 0
        c = K(t, (t0 - .08, 0), (t0, .75), (t0 + .07, 1), (t0 + (.21 if n < 4 else .55), 0)) if t0 - .08 < t < t0 + (.21 if n < 4 else .55) else 0; v = (14, -12, 40, 30, -10, 46)[n]
        p.soma("torax", -3 * c, s * (13 * a - 17 * c)); p.soma("corpo", -2.5 * c, 0, 0, 0, -.8 * c, -1.2 * c); p.pescoco(2 * c, 0, s * (-9 * a + 13 * c)); p.braco(k, -44 * a + 84 * c, (26 + .5 * v) * a - .35 * v * c); p.cotovelo(k, -24 * a + 30 * c, 12 * a); p.lamina(k, -20 * a + 26 * c, 0, -.6 * v * c); p.cauda(0, 0, 0, 0, s * (-9 * a + 12 * c))
    for k in PES: p.gancho(k, 14 * w, 24 * w, -8 * w + 3 * treme(t, 5) * w, 6 * w)
    return finca(p, w, 2.8, 2.6)


def colheita(t):
    """Colheita de Ferrugem: crava as duas lâminas no chão (0,7 s) e as arranca em 1,25 s, puxando a ferrugem junto."""
    p = base(t, t / 3, .2); a = K(t, (0, 0), (.42, 1), (.56, 1), (.70, 0)) if t < .7 else 0; q = linha(t, (.54, 0), (.70, 1), (1.12, 1.04), (1.27, 0)); c = K(t, (1.12, 0), (1.27, .85), (1.42, 1), (1.62, .9), (2.1, 0)) if t > 1.12 else 0; i = impacto(t, .70, 1) + impacto(t, 1.27, .5); tr = treme(t, 7) * linha(t, (.72, 0), (1.1, 1), (1.2, 0))
    p.soma("corpo", 10 * a - 15 * q + 13 * c, 0, 0, .18 * tr, 1.2 * a - 9 * q + .8 * c - .7 * i, 2 * a - 2 * q + 2 * c); p.soma("torax", 8 * a - 5 * q + 9 * c); p.pescoco(6 * a + 8 * q + 6 * c + .5 * tr, -10 * a + 13 * q - 12 * c); p.boca(16 * a + 8 * q + 36 * c); p.cauda(0, -10 * a + 18 * q - 14 * c, 0, 0)
    for k, s in lados(): p.braco(k, 26 * a + 46 * q + 10 * c, 62 * a - 26 * q + 46 * c); p.cotovelo(k, 6 * a + 6 * q, 36 * a - 14 * q + 20 * c); p.lamina(k, 0, 16 * a - 16 * q + 14 * c + 2 * tr, -40 * a - 58 * q - 16 * c); p.gancho(k, 14 * a - 18 * q + 40 * c, 10 * a + 22 * q + 30 * c, 0, 6 * c)
    return finca(p, linha(t, (.1, 0), (.5, 1), (1.7, 1), (2.05, 0)), 2.6, 0)


def guarda(t):
    """O Contra-Corte: cruza as lâminas na frente do corpo e espera, quase imóvel, por 1,5 s."""
    p = base(t, t / 3, .15); w = linha(t, (0, 0), (.22, 1), (1.42, 1), (1.7, 0)); b = onda(t * 1.6) * w; agacha(p, w, 4.5, 6); p.soma("torax", -3 * w); p.pescoco(-4 * w, 2 * w, 5 * b); p.boca(4 * w)
    for k, s in lados(): p.braco(k, (66 + 5 * s) * w, 2 * w + 1.5 * b); p.cotovelo(k, 44 * w, (18 + 4 * s) * w); p.lamina(k, 26 * w, (16 + 6 * s) * w + 1.5 * b, 26 * w); p.gancho(k, 6 * w, 16 * w, -14 * w + 4 * b)
    return finca(p, w, 2.0, 2.4)
def contra_golpe(t):
    """A resposta: a guarda se abre num estalo e as duas lâminas rasgam para fora, com o corte em 0,2 s."""
    p = Pose(); g = linha(t, (0, 1), (.10, 1.05), (.20, 0)); c = K(t, (.08, 0), (.20, .85), (.30, 1), (.48, .9), (.9, 0)); i = impacto(t, .2, .8); agacha(p, g, 4.5, 6); p.soma("corpo", -11 * c, 0, 0, 0, -3.4 * c - .5 * i, -3 * c); p.soma("torax", -3 * g + 7 * c); p.pescoco(-4 * g + 2 * c, 2 * g + 10 * c); p.boca(4 * g + 40 * c); p.cauda(0, 12 * c, 0, 0)
    for k, s in lados(): p.braco(k, (66 + 5 * s) * g - 26 * c, 2 * g + (12 + 8 * s) * c); p.cotovelo(k, 44 * g - 14 * c, (18 + 4 * s) * g + 4 * c); p.lamina(k, 26 * g - 16 * c, (16 + 6 * s) * g, 26 * g); p.gancho(k, 6 * g + 24 * c, 16 * g + 26 * c, -14 * g + 10 * c, 10 * c)
    return finca(p, linha(t, (0, 1), (.5, 1), (.88, 0)), 2.0, 2.4)
def atordoado(t):
    """O projétil fura a guarda: cambaleia para trás com as lâminas caídas e a cabeça rodando, por 2 s."""
    p = Pose(); w = K(t, (0, 0), (.18, 1), (1.5, .9), (2.0, 0)); r = onda(t * .9) * w; h = K(t, (0, 0), (.12, 1), (.45, 0)); p.soma("corpo", 12 * h - 9 * w, 3 * r, 4 * r, 1.2 * r, -5 * w, 3 * h + 1.5 * w); p.soma("torax", 8 * h - 5 * w, 0, 3 * r); p.pescoco(16 * h - 13 * w, -14 * h - 9 * w + 5 * onda(t * 1.8) * w, 14 * r, 12 * onda(t * .9, .9) * w); p.boca(26 * w); p.cauda(t * .6, 14 * w, 1, 6 * w)
    for k, s in lados(): p.braco(k, -20 * h + 14 * w, 30 * h - 24 * w + 3 * s * r); p.cotovelo(k, 6 * w, -8 * w); p.lamina(k, 5 * r, -6 * w); p.gancho(k, -16 * h - 8 * w + 5 * s * r, -4 * w); p.pe(k, -s * 1.5 * w, 2.4 * morro(t, .05 + .15 * (s < 0), .28 + .15 * (s < 0)) + 1.6 * morro(t, 1.65, 1.95), (3 if s < 0 else 1) * w)
    return p


def magnetismo(t):
    """Magnetismo Corrosivo: abre as lâminas como polos e chama o metal com os ganchos, em três puxões, por 3 s."""
    p = base(t, t / 3, .2); w = linha(t, (0, 0), (.5, 1), (2.6, 1), (3.0, 0)); x = sum(morro(t, .6 + .7 * n, 1.25 + .7 * n) for n in range(3)); tr = treme(t, 7) * w; p.soma("corpo", 6 * w + 5 * x, 0, 0, .12 * tr, -3.5 * w - 1.2 * x, 1 * w + 1.4 * x); p.soma("torax", 7 * w + 4 * x); p.pescoco(4 * w + 5 * x + .3 * tr, -8 * w - 4 * x + .4 * tr); p.boca(20 * w + 16 * x); p.cauda(t, -6 * w - 5 * x, .8, 4)
    for k, s in lados(): p.braco(k, (22 - 14 * x) * w, 34 * w + 5 * x); p.cotovelo(k, 30 * w - 10 * x, 26 * w); p.lamina(k, 14 * w + 1.5 * tr, 24 * w, -20 * w); p.gancho(k, 44 * w - 30 * x, 34 * w + 22 * x, 16 * w - 34 * x, 12 * w)
    return finca(p, w, 2.6, 1.0)


def emergir(t):
    """Rasga a carcaça do golem de dentro para fora e se ergue dela em 4 s: finca as lâminas, puxa o corpo, sacode-se e ruge."""
    p = base(t, t / 3, .2); d = linha(t, (0, 1), (.5, 1), (1.6, .5), (2.7, 0)); u = linha(t, (.10, 0), (.45, 1), (.95, 1), (1.3, 0)); f = linha(t, (.95, 0), (1.35, 1), (2.3, 1), (2.75, 0)); r = linha(t, (2.75, 0), (3.05, 1), (3.6, 1), (4.0, 0)); x = onda(t * 3.2) * morro(t, 2.3, 3.1); tr = treme(t, 7) * (.5 * f + r)
    p.soma("corpo", -7 * d - 5 * f + 6 * r, 5 * x, 4 * x, .2 * tr, -6 * d - 3 * f - 1.2 * r, 0); p.soma("torax", 6 * u - 4 * f + 8 * r, 6 * x); p.pescoco(-10 * d + 10 * u + 6 * f + 2 * r + .5 * tr, 8 * u + 5 * f - 6 * r, 10 * x, 8 * x); p.boca(14 * u + 10 * f + 46 * r + 2 * tr); p.cauda(t, 8 * d - 8 * r, .5, 4)
    for k, s in lados(): p.braco(k, 26 * d - 12 * u + 34 * f - 18 * r, 10 * d + 58 * u - 24 * f + 46 * r + 4 * x * s); p.cotovelo(k, 46 * d - 20 * u - 12 * f - 6 * r, 10 * d + 26 * u - 20 * f + 24 * r); p.lamina(k, 14 * d - 10 * u, 18 * u - 14 * f + 12 * r + 2 * tr, -44 * f); p.gancho(k, 24 * u - 14 * f + 36 * r, 18 * d + 26 * u + 32 * r, 0, 10 * r)
    return finca(p, linha(t, (2.4, 0), (2.8, 1), (3.7, 1), (4.0, 0)), 2.2, 1.0)


def fase(t):
    """A ferrugem toma o corpo: curva-se sobre si mesmo, treme e a solta num rugido em 1,2 s."""
    p = base(t, t / 3, .2); d = linha(t, (0, 0), (.45, 1), (1.02, 1), (1.2, 0)); r = linha(t, (1.02, 0), (1.2, 1), (1.85, 1), (2.3, 0)); tr = treme(t, 8) * (d + .8 * r); i = impacto(t, 1.2, .8); agacha(p, d, 9, 14); p.soma("corpo", 12 * r, 0, 0, .25 * tr, .8 * r - .5 * i, 2 * r); p.soma("torax", -7 * d + 11 * r); p.pescoco(-16 * d + 10 * r + tr, -14 * d - 10 * r + tr, 0, 3 * tr); p.boca(6 * d + 48 * r + 2 * tr); p.cauda(t, -14 * r, .8, 4)
    for k, s in lados(): p.braco(k, 56 * d - 26 * r, -10 * d + 50 * r); p.cotovelo(k, 66 * d - 10 * r, 10 * d + 26 * r); p.lamina(k, 30 * d + 3 * tr, 14 * r + 2 * tr); p.gancho(k, 10 * d + 44 * r, 34 * d + 34 * r, -20 * d + 4 * tr, 14 * r)
    return finca(p, d + r - d * r, 2.4, 1.2)


def death(t):
    """Trava inteiro, tenta mais um corte que não sai, os joelhos cedem e ele tomba sobre as lâminas."""
    p = base(t, t / 3, .2 * (1 - min(1, t / 2))); h = K(t, (0, 0), (.16, 1), (.5, .5), (.9, 0)); a = K(t, (.5, 0), (.95, 1), (1.25, .8), (1.6, 0)); q = linha(t, (1.15, 0), (1.75, .75), (2.2, 1)); f = linha(t, (1.7, 0), (2.35, 1)); tr = treme(t, 7) * linha(t, (.2, 0), (.9, 1), (1.6, 0)); i = impacto(t, 2.35, .9)
    p.soma("corpo", 10 * h + 5 * a - 15 * q - 8 * f, 0, 5 * f, .2 * tr, -4 * a * .3 - 10.5 * q - 1.5 * f - .4 * i, 2 * h - 2 * q); p.soma("torax", 7 * h + 4 * a - 8 * q - 4 * f, 0, 4 * f); p.pescoco(14 * h + 4 * a - 14 * q - 3 * f + tr, -14 * h + 14 * q + 16 * f, 0, 14 * f + 2 * tr); p.boca(30 * h + 12 * a + 20 * f); p.cauda(t * .5, -8 * h + 26 * q + 6 * f, .5, 3)
    for k, s in lados(): p.braco(k, -16 * h + (30 if s > 0 else 0) * a + 34 * q, 20 * h + (52 if s > 0 else 10) * a - 14 * q - 14 * f + 2 * tr); p.cotovelo(k, 10 * q, 14 * h + (30 if s > 0 else 0) * a - 6 * q); p.lamina(k, 2 * tr, -6 * f, -30 * q); p.gancho(k, -10 * h - 26 * q - 6 * f, 10 * h + 34 * q + 8 * f, 0, 16 * q); p.pe(k, -s * 2.4 * q, 0, 2 * q)
    return p


LISTA = [("idle", 4.0, "loop", idle), ("walk", 1.5, "loop", walk), ("run", .64, "loop", run), ("jump", .75, "hold", jump), ("land", .95, "once", land), ("golpe", .9, "once", golpe), ("tesoura", 1.0, "once", tesoura), ("rasga", .95, "once", rasga),
         ("corte_h", 2.0, "once", corte_h), ("corte_v", 2.0, "once", corte_v), ("portal", 2.5, "once", portal), ("pavor", 3.1, "once", pavor), ("salto", 1.1, "once", salto), ("salto_ar", 2.0, "hold", salto_ar), ("salto_pouso", 1.2, "once", salto_pouso), ("primordial", 4.2, "once", primordial), ("primordial_2", 5.0, "once", primordial_2),
         ("cleave_rush", 2.4, "once", cleave_rush), ("colheita", 2.1, "once", colheita), ("guarda", 1.7, "once", guarda), ("contra_golpe", .9, "once", contra_golpe), ("atordoado", 2.0, "once", atordoado), ("magnetismo", 3.0, "once", magnetismo), ("emergir", 4.0, "once", emergir), ("fase", 2.3, "once", fase), ("death", 3.0, "hold", death)]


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


CANTOS = {o + k: np.concatenate([c["c"] + (np.indices((2, 2, 2)).reshape(3, -1).T - .5) * c["tam"] @ rot(*c["rot"]).T for c in cubos if c["osso"] == o + k]) - PIVO[o + k] for o in ("lamina", "gancho") for k in PES}
FUNDO = dict(corte_v=-2.4, salto_pouso=-2.4, colheita=-3.0, emergir=-2.0, death=-1.5)       # onde a lâmina morde o chão de propósito


def erguer(altura, minimo, maximo=95.0):
    """O menor giro que tira a ponta do chão: `altura(giro)` sobe com ele."""
    if altura(0) >= minimo: return 0.0
    a, b = 0.0, 5.0
    while altura(b) < minimo and b < maximo: a, b = b, b + 10
    for _ in range(7): m = (a + b) / 2; a, b = (a, m) if altura(m) >= minimo else (m, b)
    return b
def pose(nome, t):
    """A pose pronta: braços e pernas resolvidos, e nenhum gancho ou lâmina dentro do chão."""
    p = next(l[3] for l in LISTA if l[0] == nome)(t)
    for k in PES:
        def lamina(g):
            q = Pose(); q.update({o: list(v) for o, v in p.items()}); q.arma = {o: list(v) for o, v in p.arma.items()}; q.arma["braco" + k][1] += g * .7; q.arma["antebraco" + k][1] += g * .3; q.resolve_bracos(); A, V = q.mundo("lamina" + k)
            return float((CANTOS["lamina" + k] @ A[1] + V[1]).min())
        g = erguer(lamina, FUNDO.get(nome, .5)); p.arma["braco" + k][1] += g * .7; p.arma["antebraco" + k][1] += g * .3
        def gancho(g):
            q = Pose(); q.update({o: list(v) for o, v in p.items()}); q.soma("umero" + k, g * .4); q.soma("radio" + k, g * .6); A, V = q.mundo("gancho" + k); return float((CANTOS["gancho" + k] @ A[1] + V[1]).min())
        g = erguer(gancho, .4); p.soma("umero" + k, g * .4); p.soma("radio" + k, g * .6)
    return p.resolve_bracos().resolve_pernas()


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
