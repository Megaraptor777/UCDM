"""
Lushfiend: ossos e caixas do modelo. As medidas saíram da imagem de referência, que mostra o mesmo bicho de frente, de lado, de costas e em
três quartos: as quatro câmeras foram achadas juntas pelas quinas que aparecem em várias vistas (ver camera.py) e cada caixa foi ajustada às
suas quinas. `lado` devolve o ponto do modelo que cai num pixel da vista de lado.

1 unidade = 1 texel. Frente = -z; o lado esquerdo dele (o da direita na vista de frente) é -x. Tudo é simétrico.

O que difere da imagem: os dentes são cubos com raiz na gengiva (lá são pintados), a boca abre, cada garra sai reta da ponta do seu dedo, a
cauda é reta em repouso (na imagem ela está virada para a direita dele) e as peças entram umas nas outras para nada se soltar nas animações.
"""
import math, os, sys
import numpy as np

ossos, cubos = [], []


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def V(*p): return np.array(p, float)


class Quadro:
    """Um lugar com direção: as peças são postas nele com `peca`, e outros quadros saem dele com `em`."""
    def __init__(self, c, r=(0, 0, 0)): self.c = np.array(c, float); self.R = r if isinstance(r, np.ndarray) else rot(*r)
    def p(self, x=0, y=0, z=0): return self.c + self.R @ np.array([x, y, z], float)
    def em(self, c=(0, 0, 0), r=(0, 0, 0)): return Quadro(self.p(*c), self.R @ rot(*r))
def entre(a, b, frente=(0, 0, -1)):
    """Quadro no meio de `a` e `b`, com o y ao longo deles (de b para a) e o -z o mais perto possível de `frente`; devolve também o comprimento."""
    a, b = np.array(a, float), np.array(b, float); y = a - b; n = np.linalg.norm(y); y = y / n; z = -np.array(frente, float); z = z - y * (z @ y); z /= np.linalg.norm(z)
    return Quadro((a + b) / 2, np.stack([np.cross(y, z), y, z], 1)), n


# a câmera da vista de lado (a mesma de camera.py)
FOCO = 947.23
def camera_de(yaw, pit, D, tx, ty):
    a, b = math.sin(yaw), math.cos(yaw); fr = V(a * math.cos(pit), -math.sin(pit), b * math.cos(pit)); di = V(-b, 0, a); return V(0, 42, 0) - fr * D - di * tx - np.cross(di, fr) * ty, fr, di, np.cross(di, fr)
CAMERAS = dict(F=((-.00803, .12248, math.exp(5.13114), -.12257, -2.47119), 182), L=((1.62384, .15267, math.exp(5.15746), 1.13977, -1.59834), 520), C=((3.14146, .14846, math.exp(5.12855), .12971, -2.02747), 831), T=((.58369, .1971, math.exp(5.13545), -3.76284, -1.46151), 1190))
def raio(v, px, py): c, cx = CAMERAS[v]; o, fr, di, ci = camera_de(*c); return o, fr * FOCO + di * (px - cx) - ci * (py - 378)
def lado(px, py, x=0.0): o, d = raio("L", px, py); return o + d * (x - o[0]) / d[0]


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def peca(pai, nome, q, tam, c=(0, 0, 0), r=(0, 0, 0), tex=None, par=False, tipo="pele"):
    """Caixa de tamanho `tam` com o centro em `c` do quadro `q`. `par`: cria também o lado direito, no espelho exato e com a mesma textura espelhada."""
    k = q.em(c, r); e = euler(k.R); tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=k.c, tam=np.array(tam, float), tex=tex, rot=e, mascara=None, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=k.c * (-1, 1, 1), rot=(e[0], -e[1], -e[2]), lado=-1))
def lateral(a, b, x, larg, alto):
    """Quadro e comprimento da caixa cuja aresta de cima vai do pixel `a` ao `b` na vista de lado, com `larg` de largura e `alto` de altura."""
    A, B = lado(*a, x), lado(*b, x); A[0] = B[0] = 0; d = B - A; n = np.linalg.norm(d); q = Quadro((A + B) / 2, (-math.degrees(math.atan2(d[1], d[2])), 0, 0)); return q.em((0, -alto / 2, 0)), n

# ======================================================== quadros =======================================================
CAB = Quadro((0, 73.3, -28.6), (-12.5, 0, 0)); NUCA = Quadro((0, 74.3, -22.6), (-12, 0, 0)); FLOR = Quadro(lado(413.5, 206), (18.4, 0, 0))
P1 = Quadro((0, 73.4, -14.4), (17, 0, 0)); P2 = Quadro((0, 70.6, -8.6), (32, 0, 0)); G1 = Quadro((0, 69.6, -15.6), (33.5, 0, 0)); G2 = Quadro((0, 65.6, -11.6), (33, 0, 0))
CORCOVA = Quadro((0, 65.3, 1.0), (24, 0, 0)); TORAX = Quadro((0, 57.0, 1.6), (-4, 0, 0)); COST = Quadro((0, 47.2, -1.6), (-7, 0, 0)); ABD = Quadro((0, 45.0, 1.2), (-7, 0, 0)); BACIA = Quadro((0, 38.2, 2.3), (-6, 0, 0)); ANCA = Quadro((0, 35.6, 5.6), (-5, 0, 0)); VIR = Quadro((0, 32.4, .6), (0, 0, 0))
PEIT = Quadro((-6.75, 54.6, -9.6), (-21, 15, -8)); OMB = Quadro((-15.9, 61.8, -2.8), (-3, 3, 18.7))
BRACO = Quadro((-18.3, 53.6, -2.0), (-4, -1, -16)); ANTE = Quadro((-20.2, 44.0, -4.6), (43, 8, -8)); PUNHO = Quadro((-21.4, 39.1, -9.4), (40, 6, -9)); MAO = Quadro((-22.6, 33.6, -14.2), (39, 8, -7))
COXA = Quadro((-10.2, 27.4, -2.6), (26, 30, -5)); JOELHO = Quadro((-12.6, 16.3, -4.2), (-31, 16, -4)); CANELA = Quadro((-13.1, 11.0, -1.2), (-3, 16, 1)); PE = Quadro((-12.9, 2.4, -.9), (0, 15, 0))
# a cauda: comprimento, inclinação, largura e altura de cada parte; o topo da raiz fica em (0, 40.7, 9.7)
CAUDA = ((11.6, 67, 11.6, 12.4), (8.9, 52, 10.8, 11.9), (11.0, 36, 9.8, 10.6), (8.4, 20, 8.7, 9.2), (8.4, 1, 7.4, 7.6), (7.4, -10, 6.1, 6.0), (6.6, -16, 4.8, 4.5))
QC, _p = [], V(0, 40.7, 9.7)
for n, a, w, h in CAUDA: R = rot(a, 0, 0); QC.append(Quadro(_p + R @ V(0, 0, n / 2), R)); _p = _p + R @ V(0, 0, n)      # o meio do topo de cada parte
PONTA = Quadro(_p, (-19, 0, 0))

# ========================================================= ossos ========================================================
osso("corpo", None, (0, 36, 2)); osso("bacia", "corpo", (0, 36, 2)); osso("tronco", "corpo", (0, 40.5, 2.2)); osso("torax", "tronco", (0, 49.5, 1.5))
osso("pescoco_1", "torax", (0, 66.0, -4.5)); osso("pescoco_2", "pescoco_1", (0, 70.2, -11.5)); osso("cabeca", "pescoco_2", (0, 73.6, -19.8)); osso("mandibula", "cabeca", CAB.p(0, -1.2, 4.4)); osso("gema", "torax", (0, 53.6, -12.6)); osso("peito_e", "torax", (-12.6, 54.6, -7.0)); osso("peito_d", "torax", (12.6, 54.6, -7.0))
osso("flor", "pescoco_2", FLOR.c)
for k in range(8): osso(f"petala{k + 1}", "flor", FLOR.em(r=(0, 0, -45 * k)).p(0, 3.4, 0))
for i, q in enumerate(QC): osso(f"cauda{i + 1}", f"cauda{i}" if i else "bacia", q.p(0, -CAUDA[i][3] * .5, -CAUDA[i][0] / 2 + .6))
osso("ponta", "cauda7", PONTA.p(0, -2.2, .4))
DEDOS = {}
for l in ("_e", "_d"):
    s = (1, 1, 1) if l == "_e" else (-1, 1, 1)
    for n, pai, p in (("braco", "torax", (-15.6, 60.8, -2.4)), ("ante", "braco", (-20.2, 47.0, -2.6)), ("mao", "ante", PUNHO.p(0, -3.0, 0)), ("coxa", "bacia", (-8.4, 34.6, 1.6)), ("joelho", "coxa", (-11.9, 20.4, -4.6)), ("pe", "joelho", (-13.2, 4.8, -.6)), ("artelhos", "pe", (-13.6, 1.8, -4.4))):
        osso(n + l, pai if pai in ("torax", "bacia") else pai + l, np.array(p) * s)

# ========================================================= cabeça =======================================================
peca("cabeca", "cara", CAB, (8.0, 6.2, 11.8), (0, 1.75, 0), tex=(8, 6, 12)); peca("mandibula", "queixo", CAB, (8.0, 3.45, 11.6), (0, -3.125, .1), tex=(8, 4, 12))
peca("cabeca", "ceu", CAB, (6.4, .5, 9.6), (0, -1.5, .5), tex=(7, 1, 10), tipo="boca"); peca("mandibula", "lingua", CAB, (5.0, .5, 8.6), (0, -1.3, .8), tex=(5, 1, 9), tipo="lingua")
peca("cabeca", "cranio", CAB, (8.5, 2.7, 9.4), (0, 4.85, 2.3), tex=(8, 3, 9)); peca("cabeca", "nuca", NUCA, (8.9, 9.6, 6.2), (0, .2, 0), tex=(9, 10, 6))
def dente(pai, nome, x, z, s, alto, larg=.84, fundo=.84, par=True):
    """Dente com a raiz dentro da gengiva: s = -1 desce do focinho, +1 sobe do queixo."""
    peca(pai, nome, CAB, (larg, alto + .3, fundo), (x, -1.38 + s * (alto / 2 - .15), z), tex=(1, 2, 1), par=par, tipo="dente")
# de tantos em tantos: os de baixo sobem nos vãos dos de cima, na frente e dos lados
dente("cabeca", "presa", -2.85, -5.62, -1, 1.7, .95); dente("cabeca", "dente_cm", -.95, -5.6, -1, 1.05)
dente("mandibula", "dente_bm", 0, -5.5, 1, .95, par=False); dente("mandibula", "presa_b", -1.9, -5.5, 1, 1.2)
for k in range(4): dente("cabeca", f"dente_cl{k}", -3.68, -4.2 + 1.9 * k, -1, (1.15, 1.3, 1.1, .85)[k]); dente("mandibula", f"dente_bl{k}", -3.64, -3.25 + 1.9 * k, 1, (1.05, 1.15, .95, .7)[k])

# ========================================================== flor ========================================================
# oito pétalas iguais, cada uma num plano fino que nasce de dentro do pescoço; a textura recorta o contorno em degraus
for k in range(8): peca(f"petala{k + 1}", f"petala{k + 1}", FLOR.em(r=(0, 0, -45 * k)), (10.1, 15.4, .24), (0, 7.8, .2 * (0, 4, 2, 6, 1, 5, 3, 7)[k] - .7), tex=(13, 20, 1), tipo="petala")
peca("flor", "gola", FLOR, (7.4, 7.4, .9), tex=(8, 8, 2), tipo="gola")

# ================================================== pescoço e tronco ====================================================
peca("pescoco_2", "pesc1", P1, (8.7, 8.5, 11.8), (0, 0, -.5)); peca("pescoco_1", "pesc2", P2, (10.1, 9.6, 11.4), (0, 0, 1.0)); peca("pescoco_2", "garganta1", G1, (7.4, 6.2, 9.4), (0, -.2, 0)); peca("pescoco_1", "garganta2", G2, (9.1, 6.6, 10.0), (0, 0, 1.6))
peca("torax", "corcova", CORCOVA, (23.4, 8.1, 13.0)); peca("torax", "torax", TORAX, (21.8, 15.4, 14.6)); peca("torax", "clavicula", Quadro((0, 61.2, -5.4), (-24, 0, 0)), (17.0, 4.6, 8.0))
peca("peito_e", "peitoral", PEIT, (12.9, 12.4, 7.4), (0, 0, .6), par=True); peca("tronco", "costela", COST, (19.4, 7.8, 10.6)); peca("tronco", "abdome", ABD, (15.8, 13.0, 11.6)); peca("bacia", "bacia", BACIA, (18.0, 5.2, 15.8)); peca("bacia", "anca", ANCA, (17.8, 9.4, 8.8)); peca("bacia", "virilha", VIR, (10.8, 9.4, 11.6))
# a gema: um cristal cravado no sulco entre as placas do peito
GEMA = Quadro((0, 53.4, -13.0), (-20, 0, 0)); peca("gema", "gema1", GEMA, (3.1, 5.0, 2.6), (0, .4, .2), tex=(3, 5, 3), tipo="gema"); peca("gema", "gema2", GEMA, (1.2, 9.2, 2.2), (0, -.8, -.2), tex=(1, 9, 2), tipo="gema")

# ========================================================= braços =======================================================
peca("braco_e", "ombreira", OMB, (10.4, 8.7, 12.0), par=True); peca("braco_e", "placa", OMB, (7.2, 2.6, 11.2), (-7.0, 1.3, .2), (0, 0, 3), par=True, tex=(7, 3, 11))
peca("braco_e", "braco", BRACO, (7.3, 14.4, 9.3), (0, 1.0, 0), tex=(7, 14, 9), par=True); peca("ante_e", "ante1", ANTE, (9.2, 9.2, 9.6), (0, .2, .3), tex=(9, 9, 10), par=True); peca("ante_e", "ante2", PUNHO, (8.1, 8.4, 8.3), (0, .6, 0), tex=(8, 8, 8), par=True)
peca("ante_e", "cotovelo", Quadro((-22.8, 47.4, 1.6), (43, 8, -8)), (2.7, 11.0, 2.7), (0, 1.8, 1.0), tex=(3, 11, 3), par=True)
peca("mao_e", "palma", MAO, (4.9, 8.2, 8.4), (0, .2, 0), tex=(5, 8, 8), par=True)
def corrente(nome, pai, pts, grossura, garra, frente):
    """Um dedo: um osso e uma caixa por trecho; a garra segue reta da ponta do último."""
    n = len(pts) - 1
    for i in range(n):
        o = nome + "abc"[i]
        for l, s in (("_e", (1, 1, 1)), ("_d", (-1, 1, 1))): osso(o + l, (pai if i == 0 else nome + "abc"[i - 1]) + l, pts[i] * s)
        a, b = pts[i], pts[i + 1]; d = (b - a) / np.linalg.norm(b - a); q, m = entre(a - d * (.9 if i else 1.4), b + d * .35, frente); g = grossura - .22 * i; peca(o + "_e", o, q, (g, m, g + .15), tex=(3, max(2, round(m)), 3), par=True, tipo="dedo")
    q, m = entre(b - d * .3, b + d * garra, frente); peca(o + "_e", "unha_" + nome, q, (grossura - .75, m, grossura - .7), tex=(2, 3, 2), par=True, tipo="garra")
B = MAO.p
for k, z in enumerate((-2.8, .1, 2.95)): p0 = B(-.2, -3.4, z); d1 = MAO.R @ V(-.05, -1, .16 * (k - 1) - .06); p1 = p0 + d1 * 3.3; d2 = d1 * .62 + V(.80, -.22, 0); d2 /= np.linalg.norm(d2); corrente(f"dedo{k + 1}", "mao", [p0, p1, p1 + d2 * 3.0], 2.7, 2.1, MAO.R @ V(1, 0, 0))
p0 = B(1.3, 2.2, -3.2); p1 = p0 + V(3.0, -1.5, -2.0); p2 = p1 + V(1.9, -3.5, -.5); corrente("polegar", "mao", [p0, p1, p2], 2.9, 2.6, (0, 0, -1))

# ========================================================= pernas =======================================================
peca("coxa_e", "coxa", COXA, (11.4, 17.2, 9.6), (0, 0, 0), tex=(11, 17, 10), par=True); peca("joelho_e", "joelho", JOELHO, (9.0, 11.6, 9.0), (0, 0, .4), tex=(9, 12, 9), par=True); peca("joelho_e", "canela", CANELA, (7.4, 17.0, 7.6), (0, .4, .4), tex=(7, 17, 8), par=True)
peca("pe_e", "pe", PE, (9.3, 4.8, 9.6), (0, 0, .3), tex=(9, 5, 10), par=True)
for nome, x, g, n in (("fora", -16.4, 17, 7.6), ("meio", -13.1, 9, 8.8), ("dentro", -10.0, -6, 7.6)):
    q = Quadro((x, 0, -3.6), (0, g, 0)); peca("artelhos_e", "art_" + nome, q, (3.0, 3.7, n), (0, 1.86, -n / 2 + 1.2), tex=(3, 4, round(n)), par=True, tipo="dedo"); peca("artelhos_e", "garra_" + nome, q, (2.5, 3.1, 3.0), (0, 1.56, -n + .3), tex=(2, 3, 3), par=True, tipo="garra")

# ========================================================= cauda ========================================================
for i, (n, a, w, h) in enumerate(CAUDA): peca(f"cauda{i + 1}", f"cauda{i + 1}", QC[i], (w, h, n + 2.4), (0, -h / 2, 0), tex=(round(w), round(h), round(n + 2.4)))
for k, (y0, y1, z0, z1, g) in enumerate(((-4.2, -.3, -1.6, 4.6, 2.6), (-3.4, -.1, 2.4, 7.4, 2.2), (-2.4, .3, 5.4, 10.4, 1.8), (-1.2, .8, 8.6, 13.2, 1.4), (-4.8, -2.8, 1.4, 6.4, 1.7), (-3.9, -2.2, 4.8, 8.8, 1.4))):
    peca("ponta", f"ponta{k + 1}", PONTA, (g, y1 - y0, z1 - z0), (0, (y0 + y1) / 2, (z0 + z1) / 2), tex=(max(1, round(g)), max(1, round(y1 - y0)), round(z1 - z0)), tipo="placa")

# ==================================================== placas das costas =================================================
PLACAS = []
def placa(nome, pai, base, ang, alturas, passo, grossa, x=0.0, abre=0.0, vira=0.0, tipo="placa"):
    """
    Uma placa das costas em ripas, como na imagem: `base` é o ponto do lombo, `ang` a inclinação para trás (0 = para cima, 90 = para trás) e
    `alturas` o tamanho de cada ripa, da de trás-baixo... para a de cima; todas têm o pé dentro do corpo. `x`/`abre`: fileira de lado, inclinada para fora.
    """
    q = Quadro(np.array(base, float) + (-x, 0, 0), rot(0, vira, 0) @ rot(0, 0, abre) @ rot(ang, 0, 0)); n = len(alturas); par = x > 0; o = nome + ("_e" if par else ""); PLACAS.append(nome)
    if par:
        for l, s in (("_e", 1), ("_d", -1)): osso(nome + l, pai, q.c * (s, 1, 1))
    else: osso(nome, pai, q.c)
    for i, h in enumerate(alturas):
        z = (i - (n - 1) / 2) * passo; g = grossa - .1 * (i % 2) - .03 * i; peca(o, f"{nome}_r{i + 1}", q, (g, h + 3.0, passo + .3), (0, h / 2 - 1.5, z), tex=(max(1, round(g)), max(2, round(h + 3)), max(1, round(passo))), par=par, tipo=tipo)
L_ = lado
placa("placa1", "pescoco_2", L_(451, 189), 12, (2.2, 3.4, 4.6, 2.6), 1.75, 1.7)
placa("placa2", "pescoco_1", L_(487, 206), 15, (5.0, 6.6, 8.4, 9.6, 4.2), 1.9, 1.8)
placa("placa3", "torax", L_(527, 226), 25, (5.6, 9.4, 12.2, 14.6, 7.0), 2.5, 2.0)
placa("placa4", "torax", L_(563, 256), 49, (6.4, 10.0, 14.2, 17.6, 8.2), 2.6, 2.0)
placa("placa5", "torax", L_(574, 292), 80, (8.0, 12.2, 15.0, 11.6, 6.0), 2.7, 2.0)
placa("placa6", "tronco", L_(577, 338), 90, (6.6, 10.4, 13.2, 9.6, 5.6), 2.6, 1.9)
placa("placa7", "tronco", L_(578, 394), 88, (4.6, 7.4, 9.6, 6.4), 2.6, 1.6)
placa("lado1", "torax", (0, 67.4, 1.5), 34, (4.6, 8.0, 11.0, 6.6), 2.4, 1.7, 6.6, 26, -16)
placa("lado2", "torax", (0, 61.0, 6.6), 68, (4.6, 8.0, 11.4, 8.2, 4.6), 2.5, 1.7, 7.4, 26, -26)
placa("lado3", "tronco", (0, 47.6, 6.4), 86, (3.8, 6.6, 8.4, 5.0), 2.4, 1.6, 5.4, 14, -20)
for i, (alt, passo, inc) in enumerate((((3.4, 5.2, 6.6, 4.0), 2.0, 8), ((3.0, 4.6, 5.8, 3.6), 2.0, 8), ((2.6, 4.0, 5.2, 3.2), 2.0, 6), ((2.4, 3.8, 4.8, 2.8), 1.9, 4), ((2.0, 3.4, 4.2, 2.4), 1.7, 4), ((1.6, 2.8, 3.4, 1.8), 1.5, 4))): placa(f"serra{i + 1}", f"cauda{i + 1}", QC[i].p(0, 0, .6), CAUDA[i][1] + inc, alt, passo, 1.46 - .08 * i)

# ========================================================= cipós ========================================================
def cipo(nome, pai, a, b, larg, mapa=None, balanca=True):
    """Fita de cipó recortada pela textura, do ponto `a` ao `b`; a de balançar tem osso próprio na ponta de cima."""
    a, b = np.array(a, float), np.array(b, float)
    if balanca: osso(nome, pai, a); pai = nome
    q, n = entre(a, b, (-1, 0, 0)); peca(pai, nome, q, (larg, n, .16), tex=(max(3, round(larg)), max(3, round(n)), 1), tipo="cipo")
cipo("cipo1", "placa4", L_(634, 200), L_(637, 262), 3.4); cipo("cipo2", "placa5", L_(642, 270), L_(645, 326), 3.4); cipo("cipo3", "placa6", L_(633, 334), L_(636, 377), 3.2); cipo("cipo4", "placa7", L_(610, 392), L_(613, 415), 2.4)
cipo("cipo5", "placa2", L_(499, 168), L_(530, 181), 1.9, balanca=False); cipo("cipo6", "placa3", L_(562, 172), L_(604, 199), 2.6, balanca=False)
for nome, pai, y, z, w, n in (("guirlanda1", "torax", 60.6, 10.9, 9.2, 5.0), ("guirlanda2", "tronco", 46.6, 9.4, 7.0, 5.6)): peca(pai, nome, Quadro((-w / 2 - .6, y, z), (0, 0, 0)), (w, n, .16), tex=(round(w), round(n), 1), par=True, tipo="cipo")


# ================================================= sem faces no mesmo plano ===============================================
def para_separar():
    par = lambda c: None if c["lado"] == 0 else c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")
    return [dict(nome=c["nome"], c=c["c"], M=rot(*c["rot"]), h=np.maximum(c["tam"], .02) / 2, faces=tuple("north south east west up down".split()), par=par(c)) for c in cubos]


sys.path.insert(1, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from sem_conflito import separar
def _separado():
    """O resultado da separação, guardado num arquivo temporário enquanto as caixas não mudam."""
    import hashlib, pickle, tempfile
    cx = para_separar(); arq = os.path.join(tempfile.gettempdir(), "ucdm_lushfiend_%s.pkl" % hashlib.sha1(pickle.dumps([(c["nome"], c["c"].tolist(), c["M"].tolist(), c["h"].tolist()) for c in cx])).hexdigest()[:16])
    if os.path.exists(arq): return pickle.load(open(arq, "rb"))
    m = separar(cx); pickle.dump(m, open(arq, "wb")); return m
if not os.environ.get("SEM_SEPARAR"):
    _mov = _separado()
    for c in cubos:
        if c["nome"] in _mov: m = _mov[c["nome"]]; c["c"] = c["c"] + rot(*c["rot"]) @ ((m["min"] + m["max"]) / 2 + m["anda"]); c["tam"] = c["tam"] + m["max"] - m["min"]
    # o que a separação não resolve sozinha: ripas vizinhas de placas diferentes e a emenda dos dois lados do peito
    for c in cubos:
        c["tam"][0] = dict(placa7_r1=1.3, placa7_r2=.9, placa7_r3=1.3, placa7_r4=.9, serra1_r1=1.66).get(c["nome"], c["tam"][0])
        if c["nome"] == "peitoral_d": c["tam"][1] -= .3; c["c"] = c["c"] - rot(*c["rot"]) @ (0, .15, 0)
