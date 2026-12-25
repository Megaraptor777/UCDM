"""
Aerocolossus: ossos, caixas e membranas do modelo. As medidas saíram da imagem de referência: a câmera dela foi achada pelas quinas das
caixas e pela simetria dos dois lados (ver camera.py), e cada junta da asa é o ponto que cai no lugar certo nas duas asas ao mesmo tempo.

1 unidade = 1 texel. Frente = -z; o lado esquerdo dele (o da direita da imagem) é -x. Tudo é simétrico.

O que difere da imagem: os dentes são cubos com raiz na gengiva (lá são pintados), cada garra sai do meio da ponta do seu dedo, a coxa e a
canela entram uma na outra, e a cauda é reta em repouso (na imagem ela está virada para a esquerda dele).
"""
import math, os, sys
import numpy as np

ossos, cubos, malhas = [], [], []


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))


class Quadro:
    """Um lugar com direção: as peças são postas nele com `peca`, e outros quadros saem dele com `em`."""
    def __init__(self, c, r=(0, 0, 0)): self.c = np.array(c, float); self.R = r if isinstance(r, np.ndarray) else rot(*r)
    def p(self, x=0, y=0, z=0): return self.c + self.R @ np.array([x, y, z], float)
    def em(self, c=(0, 0, 0), r=(0, 0, 0)): return Quadro(self.p(*c), self.R @ rot(*r))
def entre(a, b, frente=(0, 0, -1)):
    """Quadro no meio de `a` e `b`, com o y ao longo deles (de b para a) e o -z o mais perto possível de `frente`; devolve também o comprimento."""
    a, b = np.array(a, float), np.array(b, float); y = a - b; n = np.linalg.norm(y); y = y / n; z = -np.array(frente, float); z = z - y * (z @ y); z /= np.linalg.norm(z)
    return Quadro((a + b) / 2, np.stack([np.cross(y, z), y, z], 1)), n


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def peca(pai, nome, q, tam, c=(0, 0, 0), r=(0, 0, 0), tex=None, par=False, tipo="pele"):
    """Caixa de tamanho `tam` com o centro em `c` do quadro `q`. `par`: cria também o lado direito, no espelho exato e com a mesma textura espelhada."""
    k = q.em(c, r); e = euler(k.R); tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=k.c, tam=np.array(tam, float), tex=tex, rot=e, mascara=None, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=k.c * (-1, 1, 1), rot=(e[0], -e[1], -e[2]), lado=-1))
def V(*p): return np.array(p, float)

# ======================================================== quadros =======================================================
CAB = Quadro((0, 54.2, -50.4), (-21.7, 0, 0)); FOC = Quadro((0, 48.3, -58.7), (-25, 0, 0)); QUEIXO = Quadro((0, 44.6, -55.4), (-32.5, 0, 0)); QUEIXADA = Quadro((0, 48.9, -49.6), (-28, 0, 0))
P0 = Quadro((0, 56.0, -41.6), (4, 0, 0)); P1 = Quadro((0, 55.3, -37.4), (14, 0, 0)); P2 = Quadro((0, 51.4, -30.9), (27.8, 0, 0)); P3 = Quadro((0, 46.9, -26.9), (40.8, 0, 0))
PEITO = Quadro((0, 40.3, -19.4), (31.4, 0, 0)); ABD = Quadro((0, 34.0, -10.6), (29.8, 0, 0)); PELVE = Quadro((0, 27.8, -1.6), (27.2, 0, 0))
COXA = Quadro((-9.7, 25.0, -4.4), (14.8, 10.6, -2.3)); PERNA = Quadro((-10.1, 15.7, -4.5), (-54.4, 11, -4)); CANELA = Quadro((-9.9, 8.3, -.1), (17.2, 16.3, -1.1))
# a cauda: centro (y, z), inclinação, largura, altura e comprimento de cada parte
CAUDA = ((21.6, 7.4, 29, 10.2, 9.6, 10.4), (17.3, 14.6, 25, 8.4, 8.2, 9.4), (14.2, 21.6, 17, 7.1, 7.4, 9.2), (12.6, 28.7, 7, 6.0, 6.3, 9.2), (12.5, 35.8, -5, 5.0, 5.3, 9.2), (14.0, 42.6, -17, 4.0, 4.1, 9.2), (17.9, 50.4, -27, 2.8, 2.6, 12.4))
QC = [Quadro((0, y, z), (a, 0, 0)) for y, z, a, *_ in CAUDA]; LAMINA = QC[-1].em((0, 0, -6.0))
# a asa: ombro, cotovelo, punho e, de cada dedo, a junta e a ponta
ASA = dict(S=(-7.4, 43.2, -18.9), E=(-28.6, 48.6, -22.0), W=(-39.8, 62.1, -32.6), J1=(-68.4, 57.9, -30.9), T1=(-87.0, 46.7, -24.5), J2=(-57.8, 53.3, -25.0), T2=(-67.6, 42.8, -14.5),
           J3=(-46.0, 51.3, -20.6), T3=(-46.6, 41.4, -7.2), E4=(-29.8, 48.0, -20.4), T4=(-31.4, 39.6, -6.8), C1=(-7.6, 34.4, -1.0))
ASA = {k: V(*v) for k, v in ASA.items()}

# ========================================================= ossos ========================================================
osso("corpo", None, (0, 28, -3)); osso("bacia", "corpo", (0, 28, -3)); osso("torax", "corpo", (0, 33.5, -9))
osso("pescoco_1", "torax", (0, 43.2, -22.4)); osso("pescoco_2", "pescoco_1", (0, 49.0, -28.4)); osso("pescoco_3", "pescoco_2", (0, 53.6, -34.4)); osso("cabeca", "pescoco_3", (0, 56.0, -43.2)); osso("mandibula", "cabeca", QUEIXADA.p(0, .6, 4.0))
for i, q in enumerate(QC): osso(f"cauda{i + 1}", f"cauda{i}" if i else "bacia", q.p(0, 0, -CAUDA[i][5] / 2 + .8))
for l in ("_e", "_d"):
    s = (1, 1, 1) if l == "_e" else (-1, 1, 1)
    for n, pai, p in (("asa", "torax", ASA["S"]), ("asa2", "asa", ASA["E"]), ("dedo1a", "asa2", ASA["W"]), ("dedo1b", "dedo1a", ASA["J1"]), ("dedo2a", "asa2", ASA["W"]), ("dedo2b", "dedo2a", ASA["J2"]), ("dedo3a", "asa2", ASA["W"]), ("dedo3b", "dedo3a", ASA["J3"]), ("dedo4", "asa2", ASA["E4"]),
                      ("coxa", "bacia", COXA.p(0, 5.2, .6)), ("perna", "coxa", COXA.p(0, -6.4, -1.4)), ("canela", "perna", (PERNA.p(0, -5.0, 0) + CANELA.p(0, 4.2, 0)) / 2), ("pe", "canela", (-10.4, 3.0, -1.5)), ("artelhos", "pe", (-11.2, 1.6, -3.4))):
        osso(n + l, pai if pai in ("torax", "bacia") else pai + l, np.array(p) * s)

# ========================================================= cabeça =======================================================
peca("cabeca", "cranio", CAB, (10.6, 8.6, 12.4), (0, -.1, .8), tex=(11, 9, 12))
peca("cabeca", "focinho", FOC, (7.0, 3.9, 13.0), (0, 0, 1.6), tex=(7, 4, 13)); peca("cabeca", "ceu", FOC, (6.0, .5, 9.0), (0, -1.95, .3), tex=(6, 1, 9), tipo="boca")
peca("mandibula", "queixo", QUEIXO, (5.6, 2.6, 13.0), (0, 0, .9), tex=(5, 3, 13)); peca("mandibula", "lingua", QUEIXO, (4.4, .7, 10.6), (0, 1.25, 1.2), tex=(4, 1, 11), tipo="lingua")
peca("mandibula", "queixada", QUEIXADA, (11.4, 3.2, 7.4), (0, -.1, 0), tex=(11, 3, 7)); peca("mandibula", "queixada2", QUEIXADA, (11.0, 4.6, 5.0), (0, .7, 2.3), tex=(11, 5, 5))
def dente(pai, nome, q, x, z, s, alto, larg, fundo, par=True):
    """Dente com a raiz dentro da gengiva: s = -1 desce do focinho, +1 sobe do queixo."""
    base = (3.9 if s < 0 else 2.6) / 2; peca(pai, nome, q, (larg, alto + .7, fundo), (x, s * (base + alto / 2 - .35), z), tex=(1, 2, 1), par=par, tipo="dente")
dente("cabeca", "dente_c0", FOC, -2.0, -4.45, -1, 1.1, .9, .9); dente("cabeca", "dente_cm", FOC, 0, -4.45, -1, 1.0, .9, .9, False)
for k in range(5): dente("cabeca", f"dente_cl{k}", FOC, -3.02, -3.4 + 2.0 * k, -1, (1.2, 1.15, 1.05, .95, .8)[k], .85, .95)
for k, x in enumerate((-2.25, )): dente("mandibula", f"dente_b{k}", QUEIXO, x, -5.05, 1, 1.0, .9, .9)
dente("mandibula", "dente_bm", QUEIXO, 0, -5.05, 1, .9, .9, .9, False)
for k in range(4): dente("mandibula", f"dente_bl{k}", QUEIXO, -2.3, -3.1 + 2.0 * k, 1, (.8, .75, .7, .6)[k], .85, .95)
# chifres: três partes, cada uma mais fina, e dois bigodes de ouro de cada lado
def haste(pai, nome, a, b, larg, alto, frente, tipo="ouro", folga=.5, y=0, **k): q, n = entre(a, b, frente); peca(pai, nome, q, (larg, n + 2 * folga, alto), (0, 0, y), tex=(max(1, round(larg)), round(n + 2 * folga), max(1, round(alto))), par=True, tipo=tipo, **k)
CH = (V(-3.7, 56.6, -52.1), V(-6.1, 64.0, -44.8), V(-6.65, 67.0, -42.7), V(-7.2, 69.9, -40.5)); FC = (0, .62, -.78)
haste("cabeca", "chifre1", CH[1], CH[0], 2.9, 3.4, FC, folga=.2); haste("cabeca", "chifre2", CH[2], CH[1] - (CH[2] - CH[1]) * .5, 2.0, 2.7, FC, y=.3, folga=.1); haste("cabeca", "chifre3", CH[3], CH[2] - (CH[3] - CH[2]) * .5, 1.7, 1.9, FC, y=0, folga=0)
B1 = (V(-5.3, 53.4, -51.4), V(-6.5, 57.0, -45.0), V(-7.0, 59.2, -41.0)); haste("cabeca", "bigode1a", B1[1], B1[0], 1.7, 2.6, (0, .85, -.5)); haste("cabeca", "bigode1b", B1[2], B1[1] - (B1[2] - B1[1]) * .3, 1.5, 1.9, (0, .85, -.5), y=-.4)
B2 = (V(-5.4, 51.4, -48.8), V(-6.7, 52.6, -44.2), V(-7.0, 53.3, -41.4)); haste("cabeca", "bigode2a", B2[1], B2[0], 1.8, 2.3, (0, .95, -.3)); haste("cabeca", "bigode2b", B2[2], B2[1] - (B2[2] - B2[1]) * .3, 1.4, 1.5, (0, .95, -.3), y=-.3)

# ================================================== pescoço e tronco ====================================================
peca("cabeca", "nuca", P0, (6.6, 7.4, 7.4), tex=(7, 7, 7)); peca("pescoco_3", "pesc1", P1, (7.2, 8.4, 8.0)); peca("pescoco_2", "pesc2", P2, (8.0, 9.8, 9.4)); peca("pescoco_1", "pesc3", P3, (10.0, 10.2, 11.6))
peca("torax", "peito", PEITO, (16.0, 13.7, 14.6), (0, 0, .2))
peca("torax", "abdome", ABD, (16.7, 10.6, 11.0), (0, .3, .6)); peca("bacia", "pelve", PELVE, (15.6, 10.2, 13.6), (0, .7, 1.0))
# a quilha em V: duas placas por baixo de cada parte do tronco
def quilha(pai, nome, q, larg, comp, y, z, desce, grossa=2.6):
    a = math.degrees(math.atan2(desce, larg / 2)); L = math.hypot(desce, larg / 2); m = q.em((-larg / 4, y - desce / 2, z), (0, 0, -a)); peca(pai, nome, m, (L + .5, grossa, comp), (.25, grossa / 2, 0), tex=(round(L), 3, round(comp)), par=True, tipo="barriga")
quilha("torax", "quilha1", PEITO, 16.0, 15.3, -6.9, .1, 3.4); quilha("torax", "quilha2", ABD, 15.8, 10.8, -5.0, .6, 2.6); quilha("bacia", "quilha3", PELVE, 14.6, 13.2, -4.3, 1.0, 1.5)

# ========================================================= cauda ========================================================
for i, (y, z, a, w, h, n) in enumerate(CAUDA): peca(f"cauda{i + 1}", f"cauda{i + 1}", QC[i], (w, h, n))
for i, (y0, y1, z0, z1, g) in enumerate(((-1.6, 1.6, 3.4, 17.6, 1.5), (1.4, 3.3, 3.2, 15.2, 1.15), (3.1, 4.5, 4.7, 13.4, .85), (4.3, 5.7, 6.2, 11.4, .55), (-2.9, -1.4, 3.0, 19.6, 1.2), (-3.9, -2.7, 3.8, 17.2, .95), (-4.9, -3.7, 5.0, 14.6, .7), (-6.0, -4.7, 5.9, 12.4, .5), (-1.2, .8, 17.0, 22.0, 1.3))):
    peca("cauda7", f"lamina{i + 1}", LAMINA, (g, y1 - y0, z1 - z0), (0, (y0 + y1) / 2, (z0 + z1) / 2), tex=(1, 2, round(z1 - z0)), tipo="lamina")

# ======================================================== espinhos ======================================================
def espinho(pai, nome, q, y, z, comp, alto, n=3, larg=1.3, r=0):
    """Escadinha de ouro que sobe para trás, com o pé dentro do corpo (`y` = altura do couro no quadro)."""
    b = q.em((0, y, z), (r, 0, 0))
    for k in range(n): z0, z1, topo = (.6 * k if n == 2 else k / n) * comp, comp - k * .06, alto * ((.58, 1)[k] if n == 2 else (k + 1.4) / (n + .4)); peca(pai, f"{nome}_{k + 1}", b, (larg - .12 * k, topo + .9, z1 - z0), (0, topo / 2 - .45, (z0 + z1) / 2), tex=(max(1, round(larg - .12 * k)), max(1, round(topo + .9)), max(1, round(z1 - z0))), tipo="espinho")
espinho("cabeca", "esp_testa", CAB, 4.2, -4.2, 4.2, 4.0); espinho("cabeca", "esp_nuca", CAB, 4.2, 3.6, 4.4, 3.6, 4)
espinho("pescoco_3", "esp_p1", P1, 4.2, -3.1, 4.8, 4.7, r=6); espinho("pescoco_2", "esp_p2", P2, 4.9, -3.6, 4.8, 4.8, r=10); espinho("pescoco_1", "esp_p3", P3, 5.1, -3.6, 4.4, 6.4, r=13)
espinho("torax", "esp_t1", PEITO, 6.85, -5.5, 4.8, 7.7, 4, 1.6, r=-5); espinho("torax", "esp_t2", PEITO, 6.85, -.2, 5.2, 12.2, 4, 1.7, r=15); espinho("torax", "esp_t3", ABD, 5.6, -2.0, 5.0, 9.6, 4, 1.6, r=13); espinho("bacia", "esp_b", PELVE, 5.8, -1.6, 4.8, 7.0, r=13)
for i in range(6): espinho(f"cauda{i + 1}", f"esp_c{i + 1}", QC[i], CAUDA[i][4] / 2, -1.6, (4.6, 4.2, 3.9, 3.7, 3.5, 3.3)[i], (5.8, 4.4, 3.6, 3.2, 3.0, 2.7)[i], 2, (1.4, 1.3, 1.25, 1.2, 1.15, 1.1)[i], r=(10, 6, 4, 2, 0, 0)[i])

# ========================================================= pernas =======================================================
peca("coxa_e", "coxa", COXA, (6.8, 15.4, 8.8), (0, -.2, .1), tex=(6, 15, 9), par=True); peca("perna_e", "perna", PERNA, (5.0, 12.6, 5.0), (0, -.1, .3), tex=(5, 12, 5), par=True); peca("canela_e", "canela", CANELA, (4.3, 11.4, 5.2), (0, 0, .1), tex=(4, 11, 5), par=True)
peca("pe_e", "peito_pe", Quadro((-10.7, 1.75, -2.2), (0, 16, 0)), (5.4, 3.0, 5.4), tex=(5, 3, 5), par=True)
for nome, x, z, g, n in (("meio", -11.2, -2.4, 13, 7.0), ("dentro", -9.5, -2.6, -9.5, 6.0), ("fora", -12.3, -2.9, 41, 5.0)):
    q = Quadro((x, 0, z), (0, g, 0)); peca("artelhos_e", "dedo_" + nome, q, (2.3, 3.2, n), (0, 1.85, -n / 2), tex=(2, 3, 6), par=True, tipo="dedo")
    peca("artelhos_e", f"garra_{nome}1", q, (1.35, 1.35, 3.4), (0, 2.3, -n - 1.0), tex=(1, 1, 3), par=True, tipo="garra"); peca("artelhos_e", f"garra_{nome}2", q, (1.2, 2.9, 1.2), (0, 1.45, -n - 2.3), tex=(1, 2, 1), par=True, tipo="garra")
q = Quadro((-9.9, 0, .3), (0, 184, 0)); peca("pe_e", "dedo_tras", q, (2.2, 2.9, 3.4), (0, 1.75, -1.4), tex=(2, 3, 4), par=True, tipo="dedo"); peca("pe_e", "garra_tras1", q, (1.3, 1.3, 2.8), (0, 2.1, -3.9), tex=(1, 1, 3), par=True, tipo="garra"); peca("pe_e", "garra_tras2", q, (1.15, 2.6, 1.15), (0, 1.35, -4.9), tex=(1, 2, 1), par=True, tipo="garra")

# ========================================================== asas ========================================================
FR = dict(S=(-.17, -.68, -.71), E=(-.06, -.66, -.75), W=(.06, -.84, -.54), J1=(.19, -.74, -.65), J2=(.18, -.75, -.63), J3=(.1, -.75, -.65), E4=(0, -.75, -.66))      # para onde olha a frente de cada osso
def barra(pai, nome, a, b, larg, alto, folga=.8, tipo="vareta", c=(0, 0, 0), FR2=None): q, n = entre(ASA[a] if isinstance(a, str) else a, ASA[b] if isinstance(b, str) else b, FR2 or FR[a]); peca(pai, nome, q, (larg, n + 2 * folga, alto), c, tex=(max(1, round(larg)), round(n + 2 * folga), max(1, round(alto))), par=True, tipo=tipo)
barra("asa_e", "umero", "S", "E", 4.6, 5.2, 1.0, "braco"); barra("asa2_e", "ante", "E", "W", 4.2, 3.9, 1.2, "braco")
barra("dedo1a_e", "falange1a", "W", "J1", 2.4, 2.5, .9, "falange"); barra("dedo1b_e", "falange1b", "J1", "T1", 2.6, 2.7, .9, "falange")
barra("dedo2a_e", "falange2a", "W", "J2", 2.4, 1.7, .8, FR2=(-.03, -.59, -.81)); barra("dedo2b_e", "falange2b", "J2", "T2", 2.3, 1.6, .9); barra("dedo3a_e", "falange3a", "W", "J3", 2.2, 1.55, .7); barra("dedo3b_e", "falange3b", "J3", "T3", 2.1, 1.5, .9); barra("dedo4_e", "falange4", "E4", "T4", 2.0, 1.5, .6)
def gancho(pai, nome, a, d, cai, g, n):
    """Garra em gancho: uma peça na direção `d` e outra que dobra para `cai`."""
    d = V(*d) / np.linalg.norm(d); cai = V(*cai) / np.linalg.norm(cai); f = np.cross(d, cai); f = np.cross(f, d); b = a + d * n
    q, m = entre(a - d * .9, b, f); peca(pai, nome + "a", q, (g, m, g), tex=(1, round(m), 1), par=True, tipo="garra"); d2 = d * .45 + cai * .9; d2 /= np.linalg.norm(d2); q, m = entre(b - d * .5 - d2 * .3, b - d * .5 + d2 * n * .85, f); peca(pai, nome + "b", q, (g * .8, m, g * .8), tex=(1, round(m), 1), par=True, tipo="garra")
for k, a, b, g in (("1", "J1", "T1", 1.7), ("2", "J2", "T2", 1.45), ("3", "J3", "T3", 1.3)): gancho(f"dedo{k}b_e", "unha" + k, ASA[b], ASA[b] - ASA[a], (.25, -.8, .55), g, 3.0)
for k, a, d in (("1", (-38.4, 63.0, -34.0), (-.1, .42, -.9)), ("2", (-41.6, 62.8, -33.8), (-.42, .62, -.66))):
    a, d = V(*a), V(*d) / np.linalg.norm(d); q, n = entre(a - d * 1.2, a + d * 2.5, (0, 1, 0)); peca("asa2_e", "polegar" + k, q, (2.3, n, 2.2), tex=(2, 4, 2), par=True, tipo="ouro"); gancho("asa2_e", "unhao" + k, a + d * 2.5, d, (0, -.9, -.3), 1.4, 2.3)


# ======================================================= membranas ======================================================
class Malha:
    """
    Pele entre dois caminhos: `a` e `b` são listas de (osso, ponto) e a pele é uma grade de `col` por `lin` quadros entre elas. Cada vértice
    é (1-u) do ponto de `a` + u do ponto de `b`: as bordas ficam sempre dentro dos ossos.
    """
    def __init__(self, nome, a, b, tex, col=2, lin=12): self.nome, self.tex, self.col, self.lin, self.a, self.b = nome, tex, col, lin, self.reparte(a, lin), self.reparte(b, lin)
    @staticmethod
    def reparte(nos, lin):
        """`lin` + 1 pontos no caminho, igualmente espaçados; cada um guarda o osso do trecho em que caiu."""
        p = [np.array(k[1], float) for k in nos]; s = np.concatenate([[0], np.cumsum([np.linalg.norm(y - x) for x, y in zip(p, p[1:])])]); out = []
        for v in np.linspace(0, s[-1], lin + 1): i = min(max(int(np.searchsorted(s, v, "right")) - 1, 0), len(p) - 2); u = (v - s[i]) / (s[i + 1] - s[i]); out.append((nos[i][0], p[i] + (p[i + 1] - p[i]) * u))
        return out
    def vertices(self, mundo=lambda o, p: p):
        A, B = [mundo(o, p) for o, p in self.a], [mundo(o, p) for o, p in self.b]
        return np.array([[A[j] + (B[j] - A[j]) * i / self.col for i in range(self.col + 1)] for j in range(self.lin + 1)])
def par_malha(nome, a, b, tex, **k):
    m = lambda c: [(o[:-2] + "_d" if o.endswith("_e") else o, p * (-1, 1, 1)) for o, p in c]; malhas.extend((Malha(nome + "_e", a, b, tex, **k), Malha(nome + "_d", m(a), m(b), tex, **k)))
def quase(a, b, u=.96): return ASA[a] + (ASA[b] - ASA[a]) * u
D1 = [("dedo1a_e", ASA["W"]), ("dedo1b_e", ASA["J1"]), ("dedo1b_e", quase("J1", "T1"))]; D2 = [("dedo2a_e", ASA["W"]), ("dedo2b_e", ASA["J2"]), ("dedo2b_e", quase("J2", "T2"))]; D3 = [("dedo3a_e", ASA["W"]), ("dedo3b_e", ASA["J3"]), ("dedo3b_e", quase("J3", "T3"))]
D4 = [("asa2_e", ASA["W"]), ("asa2_e", ASA["E"]), ("dedo4_e", quase("E4", "T4"))]
par_malha("membrana1", D1, D2, (26, 44)); par_malha("membrana2", D2, D3, (20, 38)); par_malha("membrana3", D3, D4, (18, 36))
par_malha("membrana4", [("asa2_e", ASA["E"]), ("dedo4_e", quase("E4", "T4"))], [("asa_e", ASA["S"] + (0, -.5, 1)), ("torax", ASA["C1"])], (24, 18), lin=8)
par_malha("patagio", [("asa_e", quase("S", "E", .42)), ("asa_e", ASA["E"])], [("asa2_e", quase("E", "W", .62)), ("asa2_e", ASA["E"])], (12, 12), lin=6)
# o meio de cada pele junto das juntas acompanha os dois ossos vizinhos, então nada se abre quando a asa dobra


# ================================================= sem faces no mesmo plano ===============================================
def para_separar():
    par = lambda c: None if c["lado"] == 0 else c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")
    return [dict(nome=c["nome"], c=c["c"], M=rot(*c["rot"]), h=np.maximum(c["tam"], .02) / 2, faces=tuple("north south east west up down".split()), par=par(c)) for c in cubos]


sys.path.insert(1, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from sem_conflito import separar
def _separado():
    """O resultado da separação, guardado num arquivo temporário enquanto as caixas não mudam."""
    import hashlib, pickle, tempfile
    cx = para_separar(); arq = os.path.join(tempfile.gettempdir(), "ucdm_aerocolossus_%s.pkl" % hashlib.sha1(pickle.dumps([(c["nome"], c["c"].tolist(), c["M"].tolist(), c["h"].tolist()) for c in cx])).hexdigest()[:16])
    if os.path.exists(arq): return pickle.load(open(arq, "rb"))
    m = separar(cx); pickle.dump(m, open(arq, "wb")); return m
if not os.environ.get("SEM_SEPARAR"):
    _mov = _separado()
    for c in cubos:
        if c["nome"] in _mov: m = _mov[c["nome"]]; c["c"] = c["c"] + rot(*c["rot"]) @ ((m["min"] + m["max"]) / 2 + m["anda"]); c["tam"] = c["tam"] + m["max"] - m["min"]
