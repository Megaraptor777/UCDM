"""
King Lurker: ossos e caixas do modelo. As medidas saíram da imagem de referência: ela mostra um lado só, e a câmera dela foi achada pelas quinas
das caixas do meio do corpo (que são simétricas) e pelos pés dos dois lados; ver camera.py. Com ela, cada peça da imagem dá um número inteiro de
texels, e a vela cai exata na grade.

1 unidade = 1 texel. Frente = -z; o lado esquerdo dele (o que a imagem mostra) é -x; o chão é y = 0. Tudo é simétrico.

O que difere da imagem: os dentes são cubos com raiz na gengiva, a boca abre, cada garra sai reta da ponta do seu dedo, a coroa e os chifres são
os mesmos dos dois lados e as peças entram umas nas outras para nada se soltar nas animações.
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


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def par_de_ossos(nome, pai, p):
    for l, s in (("_e", 1), ("_d", -1)): osso(nome + l, pai + l if pai + l in {o["nome"] for o in ossos} else pai, np.array(p, float) * (s, 1, 1))
def peca(pai, nome, q, tam, c=(0, 0, 0), r=(0, 0, 0), tex=None, par=False, tipo="escama"):
    """Caixa de tamanho `tam` com o centro em `c` do quadro `q`. `par`: cria também o lado direito, no espelho exato e com a mesma textura espelhada."""
    k = q.em(c, r); e = euler(k.R); tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=k.c, tam=np.array(tam, float), tex=tex, rot=e, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=k.c * (-1, 1, 1), rot=(e[0], -e[1], -e[2]), lado=-1))


# ======================================================== quadros =======================================================
CAB = Quadro((0, 50.0, -44.3), (-6.1, 0, 0)); FOC = Quadro((0, 49.8, -54.6), (-6.2, 0, 0)); COR = CAB.em((0, 4.0, 2.15))
P1 = Quadro((0, 47.4, -36.1), (25.2, 0, 0)); P2 = Quadro((0, 42.0, -30.4), (-23.5, 0, 0)); P3 = Quadro((0, 34.3, -27.8), (-20.4, 0, 0)); PEI = Quadro((0, 27.7, -23.5), (-45.6, 0, 0))
TOR = Quadro((0, 22.0, -5.3), (-1, 0, 0)); VEN = Quadro((0, 18.2, -9.0)); ANCA = Quadro((0, 18.9, 0))
BAIXA = 3.4       # quanto os braços descem em relação à imagem, para o ombro nunca passar por cima do dorso
OMB = Quadro((-8.0, 23.6 - BAIXA, -15.2), (36, 0, 0)); BRA = Quadro((-7.9, 17.6 - BAIXA, -19.2), (35, 0, 0)); ANT = Quadro((-8.0, 17.3 - BAIXA, -24.7), (34, 0, 0)); MAO = Quadro((-7.9, 20.2 - BAIXA, -31.4), (38, 0, 0))
AB = [Quadro((0, 23.9, 13.2), (1, 0, 0)), Quadro((0, 24.2, 22.7)), Quadro((0, 23.9, 33.4), (3.8, 0, 0)), Quadro((0, 23.3, 38.4), (10, 0, 0)), Quadro((0, 22.4, 42.6), (20, 0, 0))]
VEL = Quadro((0, 26.6, -2.4), (19, 0, 0)).em((0, -5.0, -6.65))

# ========================================================= ossos ========================================================
osso("corpo", None, (0, 18, 0)); osso("torax", "corpo", (0, 20, 2)); osso("peito", "torax", (0, 23, -17)); osso("pescoco_3", "peito", (0, 31.6, -26.4)); osso("pescoco_2", "pescoco_3", (0, 38.2, -28.6)); osso("pescoco_1", "pescoco_2", (0, 45.0, -31.8))
osso("cabeca", "pescoco_1", CAB.p(0, -.4, 4.6)); osso("mandibula", "cabeca", FOC.p(0, -2.6, 7.6)); osso("coroa", "cabeca", COR.p(0, 0, 0)); par_de_ossos("chifre", "cabeca", (-3.4, 53.0, -43.6))
VELA_L, VELA_LIN, VELA_COL, VELA_TU, VELA_TV = (0, 7, 12, 17, 22), 27, 29, 1.015, 1.03       # em que linha cada faixa começa, linhas, colunas e o tamanho do texel dela
for i, y in enumerate(VELA_L): osso(f"vela{i + 1}", f"vela{i}" if i else "torax", VEL.p(0, max(y, 3.5) * VELA_TV, 0))
for i, p in enumerate(((0, 23.5, 9.4), (0, 23.8, 14.6), (0, 23.6, 30.4), (0, 23.0, 36.2), (0, 22.6, 40.2))): osso(f"abdome{i + 1}", f"abdome{i}" if i else "corpo", p)
osso("ferrao1", "abdome5", (0, 21.4, 46.0)); osso("ferrao2", "ferrao1", (0, 18.3, 51.0))
par_de_ossos("braco", "peito", OMB.p(.2, .6, .4)); par_de_ossos("ante", "braco", (-8.0, 14.9 - BAIXA, -20.8)); par_de_ossos("mao", "ante", (-7.9, 22.0 - BAIXA, -29.8))
PERNAS = (("1", -3.9, -6.9), ("2", 5.9, 3.5))       # onde cada par sai do corpo e onde pisa
for n, a, z in PERNAS:
    par_de_ossos("femur" + n, "torax", (-7.6, 17.6, a)); par_de_ossos("coxa" + n, "femur" + n, (-23.6, 23.8, z)); par_de_ossos("canela" + n, "coxa" + n, (-26.2, 15.2, z)); par_de_ossos("pe" + n, "canela" + n, (-24.6, 4.0, z))

# ========================================================= cabeça =======================================================
peca("cabeca", "cranio", CAB, (8, 8, 11)); peca("cabeca", "focinho", FOC, (6, 4, 10.6), (0, 0, .55), tex=(6, 4, 10)); peca("mandibula", "queixo", FOC, (6, 2.1, 10.6), (0, -3.95, .4), tex=(6, 2, 10), r=(-.4, 0, 0))
peca("cabeca", "ceu", FOC, (5.0, .5, 9.6), (0, -2.1, .8), tex=(5, 1, 10), tipo="boca"); peca("mandibula", "lingua", FOC, (4.4, .7, 9.0), (0, -2.8, 1.0), tex=(4, 1, 9), tipo="lingua")
def dente(pai, nome, x, z, s, alto, larg=.8, par=True):
    """Dente com a raiz dentro da gengiva: s = -1 desce do focinho, +1 sobe do queixo."""
    y = -1.75 if s < 0 else -3.2; peca(pai, nome, FOC, (larg, alto + .3, larg), (x, y + s * (alto / 2 - .1), z), tex=(1, 2, 1), par=par, tipo="dente")
for k, x in enumerate((-2.45, -.85)): dente("cabeca", f"dente_cf{k}", x, -4.45, -1, (1.9, 1.5)[k])
dente("mandibula", "dente_bf0", 0, -4.35, 1, 1.2, par=False); dente("mandibula", "dente_bf1", -1.65, -4.35, 1, 1.35)
for k in range(5): dente("cabeca", f"dente_cl{k}", -2.52, -2.75 + 1.7 * k, -1, (1.45, 1.7, 1.5, 1.3, 1.1)[k])
for k in range(5): dente("mandibula", f"dente_bl{k}", -2.5, -3.6 + 1.7 * k, 1, (1.2, 1.45, 1.25, 1.1, .95)[k])
# a coroa: um anel de 7 x 7 texels, cada coluna na altura que tem na imagem, com a primeira fiada enterrada um fio na cabeça
COLUNAS = (5, 3, 6, 7, 6, 3, 5)
for i in range(4):
    for j in range(7):
        if i and 0 < j < 6: continue
        k = COLUNAS[j if i == 0 else i]; peca("coroa", f"coroa_{i}{j}", COR, (1, k * .95 + .1, 1), (i - 3, (k * .95 - .1) / 2, j - 3), tex=(1, k, 1), par=i < 3, tipo="coroa")
# a galhada: o tronco, a volta, a ponta de trás e a da frente
def galho(nome, a, b, g, frente=(0, 1, 0), tex=None): q, n = entre(b, a, frente); peca("chifre_e", nome, q, (g[0], n, g[1]), tex=tex or (round(g[0]), max(1, round(n)), round(g[1])), par=True, tipo="chifre")
A0, A1, A2, A3 = V(-3.5, 52.2, -42.9), V(-4.3, 56.6, -37.7), V(-6.2, 57.7, -33.3), V(-7.0, 62.7, -31.4)
galho("chifre1", A0, A1 + V(-.1, .2, .3), (2.6, 2.9)); galho("chifre2", A1 + V(.1, -.3, -.9), A2 + V(-.1, .5, .2), (2.4, 2.7)); galho("chifre3", A2 + V(.1, -.9, -.5), A3, (1.7, 1.9)); galho("chifre4", V(-4.0, 56.3, -38.7), V(-4.0, 60.3, -36.8), (1.5, 1.6))

# ================================================== pescoço e tronco ====================================================
peca("pescoco_1", "pesc1", P1, (7.6, 8.2, 11.4), (0, 0, -.7), tex=(8, 8, 11)); peca("pescoco_2", "pesc2", P2, (9, 11.0, 8.4), (0, -1.3, 0), tex=(9, 11, 8)); peca("pescoco_3", "pesc3", P3, (9.9, 11.4, 9.4), (0, -1.9, 0), tex=(10, 11, 9))
peca("peito", "peito", PEI, (12.6, 15.4, 12.6), (0, -1.7, 0), tex=(13, 15, 13))
peca("torax", "torax", TOR, (15, 9.0, 28.5), tex=(15, 9, 29)); peca("torax", "ventre", VEN, (14.2, 9.2, 13.6), (0, .1, -.6), tex=(14, 9, 14)); peca("torax", "ventre2", ANCA, (12.4, 7.8, 21.0), tex=(12, 8, 21))

# ========================================================= vela =========================================================
# uma folha só, sem espessura, cortada em cinco faixas de altura: cada uma dobra sobre a de baixo
for i, y in enumerate(VELA_L): h = (VELA_L + (VELA_LIN,))[i + 1] - y; peca(f"vela{i + 1}", f"vela{i + 1}", VEL, (.02, h * VELA_TV + (.08 if i else 0), VELA_COL * VELA_TU), ((.014, -.014)[i % 2], (y + h / 2) * VELA_TV - (.04 if i else 0), 0), tex=(1, h, VELA_COL), tipo="vela")   # cada faixa entra um fio na de baixo: sem fresta entre elas

# ======================================================== abdome ========================================================
peca("abdome1", "juncao", Quadro((0, 20.8, 9.6)), (11.4, 7.0, 8.4), tex=(11, 7, 8)); peca("abdome1", "anel1", AB[0], (13.5, 13.0, 9.0), (0, 0, 2.0), tex=(14, 13, 9)); peca("abdome2", "anel2a", AB[1], (19, 17.0, 3.0), (0, -.45, -6.2), tex=(19, 17, 3)); peca("abdome2", "anel2", AB[1], (19, 18, 14.6), tex=(19, 18, 15))
peca("abdome3", "anel3", AB[2], (17, 16.3, 7.0), (0, 0, -.6), tex=(17, 16, 7)); peca("abdome4", "anel4", AB[3], (14.4, 13.2, 7.4), (0, 0, -.7), tex=(14, 13, 7)); peca("abdome5", "anel5", AB[4], (11.2, 9.2, 8.8), (0, 0, -.2), tex=(11, 9, 9))
F1 = Quadro((0, 19.6, 49.4), (50, 0, 0)); F2 = Quadro((0, 17.6, 52.9), (66, 0, 0)); peca("ferrao1", "ferrao1", F1, (4.6, 4.6, 9.0), (0, 0, -1.2), tex=(5, 5, 9), tipo="ferrao"); peca("ferrao2", "ferrao2", F2, (2.4, 2.4, 5.8), (0, 0, -.6), tex=(2, 2, 6), tipo="ferrao")

# ========================================================= braços =======================================================
peca("braco_e", "ombro", OMB, (4.6, 6.4, 6.0), tex=(5, 6, 6), par=True); peca("braco_e", "braco", BRA, (3.0, 8.4, 4.0), (0, .1, 0), tex=(3, 8, 4), par=True); peca("ante_e", "ante", ANT, (2.9, 3.4, 11.4), (0, 0, .1), tex=(3, 3, 11), par=True)
peca("mao_e", "palma", MAO, (4.4, 6.2, 3.3), (0, 0, 0), tex=(4, 6, 3), par=True, tipo="dedo")
def corrente(nome, pai, pts, grossura, garra, frente):
    """Um dedo: um osso e uma caixa por trecho; a garra segue reta da ponta do último."""
    n = len(pts) - 1
    for i in range(n):
        o = nome + "abc"[i]; par_de_ossos(o, pai if i == 0 else nome + "abc"[i - 1], pts[i])
        a, b = pts[i], pts[i + 1]; d = (b - a) / np.linalg.norm(b - a); q, m = entre(a - d * (.8 if i else 1.2), b + d * .3, frente); g = grossura - .14 * i; peca(o + "_e", o, q, (g, m, g + .1), tex=(2, max(2, round(m)), 2), par=True, tipo="dedo")
    q, m = entre(b - d * .3, b + d * garra, frente); peca(o + "_e", "unha_" + nome, q, (grossura - .95, m, grossura - .9), tex=(1, 3, 1), par=True, tipo="garra")
for k, x in enumerate((-9.45, -7.9, -6.35)):
    p0 = MAO.p(x + 7.9, -2.7, -.5 - .3 * (k == 1)); p1 = p0 + V(-.3 * (1 - k), -3.3, -1.2 - .5 * (k == 1)); p2 = p1 + V(.1 * (1 - k), -1.6, 1.8); corrente(f"dedo{k + 1}", "mao", [p0, p1, p2], 1.95, 2.5, (0, 0, -1))
p0 = V(-5.9, 21.2 - BAIXA, -31.6); p1 = p0 + V(.5, -3.7, -1.0); corrente("polegar", "mao", [p0, p1], 1.8, 2.3, (0, 0, -1))

# ========================================================= pernas =======================================================
for n, a, z in PERNAS:
    peca("torax", "quadril" + n, Quadro((-6.6, 18.5, a)), (4.4, 6.4, 6.2), tex=(4, 6, 6), par=True)
    q, m = entre((-23.4, 23.4, z), (-7.4, 17.2, a)); peca(f"femur{n}_e", "femur" + n, q, (3.2, m + 2.6, 3.2), tex=(3, round(m + 2), 3), par=True, tipo="perna")
    q, m = entre((-23.5, 25.4, z), (-26.4, 14.8, z)); peca(f"coxa{n}_e", "coxa" + n, q, (2.8, m, 4.3), tex=(3, 11, 4), par=True, tipo="perna")
    q, m = entre((-26.2, 15.6, z), (-24.0, 4.4, z)); peca(f"canela{n}_e", "canela" + n, q, (2.8, m, 2.7), tex=(3, 11, 3), par=True, tipo="perna")
    peca(f"pe{n}_e", "tornozelo" + n, Quadro((-24.7, 2.7, z)), (2.3, 5.4, 2.35), tex=(2, 5, 2), par=True, tipo="perna"); peca(f"pe{n}_e", "pe" + n, Quadro((-26.1, 1.05, z)), (5.2, 2.1, 2.3), tex=(5, 2, 2), par=True, tipo="perna")
    for k, dz in (("a", -.72), ("b", .72)): peca(f"pe{n}_e", f"artelho{n}{k}", Quadro((-28.9, .55, z + dz)), (1.5, 1.05, .8), tex=(1, 1, 1), par=True, tipo="unha")


# ================================================= sem faces no mesmo plano ===============================================
def para_separar():
    par = lambda c: None if c["lado"] == 0 else c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")
    return [dict(nome=c["nome"], c=c["c"], M=rot(*c["rot"]), h=np.maximum(c["tam"], .02) / 2, faces=tuple("north south east west up down".split()), par=par(c)) for c in cubos if c["tipo"] not in ("vela", "coroa")]


sys.path.insert(1, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from sem_conflito import separar
def _separado():
    """O resultado da separação, guardado num arquivo temporário enquanto as caixas não mudam."""
    import hashlib, pickle, tempfile
    cx = para_separar(); arq = os.path.join(tempfile.gettempdir(), "ucdm_kinglurker_%s.pkl" % hashlib.sha1(pickle.dumps([(c["nome"], c["c"].tolist(), c["M"].tolist(), c["h"].tolist()) for c in cx])).hexdigest()[:16])
    if os.path.exists(arq): return pickle.load(open(arq, "rb"))
    m = separar(cx); pickle.dump(m, open(arq, "wb")); return m
if not os.environ.get("SEM_SEPARAR"):
    _mov = _separado()
    for c in cubos:
        if c["nome"] in _mov: m = _mov[c["nome"]]; c["c"] = c["c"] + rot(*c["rot"]) @ ((m["min"] + m["max"]) / 2 + m["anda"]); c["tam"] = c["tam"] + m["max"] - m["min"]
