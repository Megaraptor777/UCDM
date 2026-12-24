"""
Pyrotitan: ossos, caixas e membranas do modelo. As medidas saíram das quatro vistas da imagem de referência (frente, lado, costas e
três quartos): 1 unidade = 1 pixel da pintura dela = 5,9 pixels da imagem, e cada peça foi posta onde as vistas a mostram.

1 unidade = 1/16 de bloco antes da escala. Frente = -z; o lado esquerdo dele é -x ("_e"). Tudo é simétrico. Toda peça entra na vizinha:
nenhuma fica solta. As garras saem retas da ponta de cada dedo. As membranas das asas são malhas presas aos ossos dos dedos: no jogo cada
vértice segue o seu osso, então elas esticam e dobram com a asa sem nunca se soltar.
"""
import math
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
def peca(pai, nome, q, tam, c=(0, 0, 0), r=(0, 0, 0), tex=None, par=False, tipo="pele", mascara=None):
    """Caixa de tamanho `tam` com o centro em `c` do quadro `q`. `par`: cria também o lado direito, no espelho exato e com a mesma textura espelhada."""
    k = q.em(c, r); e = euler(k.R); tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=k.c, tam=np.array(tam, float), tex=tex, rot=e, mascara=mascara, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=k.c * (-1, 1, 1), rot=(e[0], -e[1], -e[2]), lado=-1))


# ================================================== quadros (lado esquerdo) ===============================================
CAB = Quadro((0, 65.0, -11.3), (-15, 0, 0))                                   # crânio, de nariz um pouco baixo
FOC = Quadro((0, 62.3, -15.5), (-19, 0, 0)); QUEIXO = Quadro((0, 58.4, -14.3), (-23, 0, 0))
PESC = Quadro((0, 62.6, -2.6), (22, 0, 0)); TRAP = Quadro((0, 60.8, -1.0), (-15, 0, 0))
PEITO = Quadro((0, 52.8, -1.0), (-11, 0, 0)); COST = Quadro((0, 45.0, .6), (-4, 0, 0)); ABD = Quadro((0, 42.0, .3), (-1, 0, 0)); BACIA = Quadro((0, 33.0, .5))
OMBRO = Quadro((-14.6, 57.4, .2), (-13, 0, -14)); BRACO = Quadro((-17.0, 49.4, 2.0), (-10, 0, -13))
MANGA = Quadro((-20.2, 42.3, 2.0), (17, 0, -10)); PULSO = Quadro((-21.3, 36.6, -.5), (17, 0, -8)); PALMA = Quadro((-22.8, 30.6, -2.6), (17, 0, -5))
COXA = Quadro((-8.8, 28.0, -2.9), (30, 13, -15)); PERNA = Quadro((-10.5, 16.4, -3.0), (-48, 13, -2)); CANELA = Quadro((-10.3, 8.4, 1.2), (25, 15, -10)); PE = Quadro((-10.8, 2.2, -1.2), (0, 28, 0))
# a asa: ombro, cotovelo, punho e os dois dedos (junta e ponta de cada um)
ASA = dict(raiz=(-3.6, 61.0, 3.6), cotovelo=(-10.6, 67.6, 9.0), punho=(-14.4, 80.0, 7.6), d1=(-22.9, 67.0, 20.5), p1=(-24.7, 52.0, 26.0), d2=(-14.7, 65.0, 14.2), p2=(-13.6, 51.4, 17.4), costas=(-5.2, 50.6, 6.2))
ASA = {k: np.array(v, float) for k, v in ASA.items()}
CAUDA = ((0, 35.0, 5.6), (0, 24.2, 10.4), (0, 19.0, 18.0), (0, 18.6, 24.4))

# ========================================================= ossos ========================================================
osso("corpo", None, (0, 34, 1)); osso("bacia", "corpo", (0, 34, 1)); osso("cintura", "corpo", (0, 38, 1)); osso("torax", "cintura", (0, 46.5, 1.4))
osso("pescoco", "torax", (0, 60.4, .8)); osso("cabeca", "pescoco", (0, 64.0, -7.6)); osso("mandibula", "cabeca", QUEIXO.p(0, .8, 3.6))
osso("tanga_frente", "bacia", (0, 34.4, -5.9)); osso("tanga_costas", "bacia", (0, 34.4, 6.9))
for i in range(3): osso(f"cauda{i + 1}", f"cauda{i}" if i else "bacia", CAUDA[i])
osso("tufo", "cauda3", CAUDA[3])
for l in ("_e", "_d"):
    s = (1, 1, 1) if l == "_e" else (-1, 1, 1)
    for n, pai, p in (("braco", "torax", OMBRO.p(1.0, 2.6, 0)), ("antebraco", "braco", (BRACO.p(0, -3.6, 0) + MANGA.p(0, 3.2, 0)) / 2), ("mao", "antebraco", PULSO.p(0, -2.9, 0)),
                      ("coxa", "bacia", COXA.p(0, 6.0, 0)), ("perna", "coxa", COXA.p(0, -5.6, 0)), ("canela", "perna", (PERNA.p(0, -4.4, 0) + CANELA.p(0, 4.0, 0)) / 2), ("pe", "canela", CANELA.p(0, -4.3, 0) * (1, 0, 1) + (0, 3.4, 0)), ("cascos", "pe", PE.p(0, -1.9, -2.4)),
                      ("asa", "torax", ASA["raiz"]), ("asa2", "asa", ASA["cotovelo"]), ("dedo1a", "asa2", ASA["punho"]), ("dedo1b", "dedo1a", ASA["d1"]), ("dedo2a", "asa2", ASA["punho"]), ("dedo2b", "dedo2a", ASA["d2"])):
        osso(n + l, pai if pai in ("torax", "bacia") else pai + l, np.array(p) * s)

# ========================================================= cabeça =======================================================
peca("cabeca", "cranio", CAB, (10, 9.0, 7.0), (0, 1.2, .6)); peca("cabeca", "rosto", CAB, (10.6, 9.0, 7.4), (0, -1.9, -1.3), tex=(10, 9, 7))
peca("cabeca", "sobrancelha", CAB, (4.3, 1.5, 2.0), (-3.0, 2.55, -4.7), (0, 0, 9), tex=(4, 1, 2), par=True, tipo="sobrancelha")
peca("cabeca", "focinho", FOC, (6, 4.3, 8.8), (0, 0, .2), tex=(6, 4, 9), tipo="focinho")
peca("mandibula", "queixo", QUEIXO, (5.5, 2.4, 8.0), (0, 0, .4), tex=(6, 2, 8)); peca("mandibula", "chao_da_boca", QUEIXO, (4.4, .3, 6.6), (0, 1.22, 0), tex=(4, 1, 6), tipo="boca")
peca("cabeca", "ceu", FOC, (5.0, .3, 7.0), (0, -2.14, .3), tex=(5, 1, 7), tipo="boca")
ORELHA = Quadro((-5.2, 65.0, -9.0), (-15, 12, 4)); peca("cabeca", "orelha", ORELHA, (6.0, 2.6, 2.2), (-2.4, 0, 0), par=True)
CHIFRE = ((-4.2, 67.4, -9.4), (-9.4, 67.6, -9.2), (-12.3, 67.0, -12.4), (-12.6, 67.7, -16.2), (-12.1, 70.0, -19.3))
for i, (a, b) in enumerate(zip(CHIFRE, CHIFRE[1:])):
    g = (4.6, 4.3, 3.5, 2.6)[i]; q, n = entre(a, b, (0, 1, 0)); fim = g * .42 if i < 3 else .5
    peca("cabeca", f"chifre{i + 1}", q, (g, n + fim * 2, g), tex=(round(g), round(n + fim * 2), round(g)), par=True, tipo="chifre")
peca("cabeca", "chifre5", entre(CHIFRE[3], CHIFRE[4], (0, 1, 0))[0], (1.7, 2.6, 1.7), (0, -3.3, 0), tex=(2, 2, 2), par=True, tipo="chifre_ponta")

# ==================================================== pescoço e tronco ==================================================
peca("pescoco", "nuca", PESC, (11, 8.6, 13.0), (0, 0, -.4)); peca("torax", "trapezio", TRAP, (22, 6.6, 10.8), (0, .2, .4))
peca("torax", "peito", PEITO, (22.4, 11.6, 14.4), (0, 0, .2)); peca("cintura", "costelas", COST, (20.4, 4.4, 12.8), (0, .9, 0)); peca("cintura", "costelas_baixas", COST, (18.4, 5.6, 12.5), (0, -.9, 0)); peca("cintura", "abdome", ABD, (16, 13.4, 12.2)); peca("bacia", "quadril", BACIA, (15.4, 6.0, 11.4))
peca("bacia", "cinto", BACIA, (17, 3.1, 13.0), (0, 2.9, .1), tex=(17, 3, 13), tipo="cinto"); peca("bacia", "fivela", BACIA, (6.4, 4.4, 1.2), (0, 2.2, -6.6), tex=(6, 4, 1), tipo="fivela")

# ========================================================= pernas =======================================================
peca("coxa_e", "coxa", COXA, (8.2, 13.6, 9.0), par=True); peca("perna_e", "perna", PERNA, (6.8, 12.4, 5.8), (0, .4, 0), par=True)
peca("canela_e", "canela", CANELA, (6.5, 10.6, 5.6), par=True); peca("pe_e", "pe", PE, (8.0, 4.4, 5.8), (0, 0, .2), tex=(8, 4, 6), par=True, tipo="pe")
for j, x in ((1, -2.15), (2, 2.15)): peca("cascos_e", f"casco{j}", PE, (3.9, 4.3, 3.6), (x, -.05, -4.0), tex=(4, 4, 4), par=True, tipo="casco")

# ========================================================= braços =======================================================
peca("braco_e", "ombro", OMBRO, (8.0, 9.6, 9.6), par=True); peca("braco_e", "braco", BRACO, (7.4, 9.4, 8.6), (0, -.2, 0), par=True)
peca("antebraco_e", "manga", MANGA, (9.4, 8.2, 8.8), par=True); peca("antebraco_e", "pulso", PULSO, (7.6, 7.0, 7.4), (0, 0, .2), par=True)
peca("mao_e", "palma", PALMA, (4.6, 7.0, 7.4), par=True)

# ========================================================= asas =========================================================
def barra(osso_, nome, a, b, g, folga=.6, tipo="pele", **k): q, n = entre(a, b); peca(osso_, nome, q, (g, n + 2 * folga, g), par=True, tipo=tipo, **k)
barra("asa_e", "umero", ASA["raiz"], ASA["cotovelo"], 2.9, .9); barra("asa2_e", "radio", ASA["cotovelo"], ASA["punho"], 2.8, .9)
barra("dedo1a_e", "falange1a", ASA["punho"], ASA["d1"], 2.3, .7); barra("dedo1b_e", "falange1b", ASA["d1"], ASA["p1"], 2.2, .7); barra("dedo2a_e", "falange2a", ASA["punho"], ASA["d2"], 1.7, .5); barra("dedo2b_e", "falange2b", ASA["d2"], ASA["p2"], 1.6, .5)

# ================================================ mãos: dedos, garras e polegar ===========================================
D1 = PALMA.em((-.35, -3.3, 0), (0, 0, 2)); D2 = D1.em((-.1, -4.2, 0), (0, 0, 72))
for l, s in (("_e", 1), ("_d", -1)): osso("dedos" + l, "mao" + l, D1.c * (s, 1, 1)); osso("dedos2" + l, "dedos" + l, D2.c * (s, 1, 1))
for j, z in ((1, -2.55), (2, 0), (3, 2.55)):
    peca("dedos_e", f"dedo{j}a", D1, (2.7, 5.6, 2.2), (0, -2.0, z), tex=(3, 5, 2), par=True, tipo="dedo"); peca("dedos2_e", f"dedo{j}b", D2, (2.3, 4.6, 2.06), (0, -1.6, z), tex=(2, 4, 2), par=True, tipo="dedo")
    peca("dedos2_e", f"garra{j}", D2, (1.4, 2.4, 1.4), (0, -4.6, z), tex=(1, 3, 1), par=True, tipo="garra")
POL = PALMA.em((1.6, 1.6, -2.9), (32, 0, 40)); POL2 = POL.em((0, -4.2, 0), (-26, 0, -26))
for l, s in (("_e", 1), ("_d", -1)): osso("polegar" + l, "mao" + l, POL.c * (s, 1, 1)); osso("polegar2" + l, "polegar" + l, POL2.c * (s, 1, 1))
peca("polegar_e", "polegar_a", POL, (2.6, 5.4, 2.6), (0, -1.9, 0), par=True); peca("polegar2_e", "polegar_b", POL2, (2.2, 4.4, 2.2), (0, -1.5, 0), tex=(2, 4, 2), par=True, tipo="dedo"); peca("polegar2_e", "polegar_garra", POL2, (1.4, 2.4, 1.4), (0, -4.4, 0), tex=(1, 2, 1), par=True, tipo="garra")

# ================================================ garras das asas ======================================================
DIR = np.array([0, .88, -.47]); q, n = entre(ASA["punho"] + DIR * 3.1, ASA["punho"] - DIR * .2); peca("asa2_e", "polegar_asa", q, (2.5, n, 2.5), tex=(2, 3, 2), par=True, tipo="chifre")
for k, a, b, g in (("1", "d1", "p1", 1.2), ("2", "d2", "p2", .95)):
    d = ASA[b] - ASA[a]; d = d / np.linalg.norm(d); q, n = entre(ASA[b] - d * .4, ASA[b] + d * 4.4); peca(f"dedo{k}b_e", f"garra_asa{k}", q, (g, n, g), tex=(1, 5, 1), par=True, tipo="garra")

# ========================================================= cauda ========================================================
for i in range(3): g = (2.8, 2.6, 2.4)[i]; q, n = entre(CAUDA[i], CAUDA[i + 1], (0, 1, 0)); peca(f"cauda{i + 1}", f"cauda{i + 1}", q, (g, n + 1.5, g), tex=(3, round(n + 1.5), 3))
TUFO = Quadro(CAUDA[3]); peca("tufo", "tufo", TUFO, (2.9, 2.9, 4.4), (0, 0, 1.9), tex=(3, 3, 4), tipo="pelo")
for i in range(8): a = i * 45 + 22.5; k = i % 2; peca("tufo", f"mecha{i + 1}", TUFO.em((0, 0, 0), (0, 0, a)).em((0, .7, 2.4), (-(20, 11)[k], 0, 0)), (1.1, 1.1, (5.4, 7.0)[k]), (0, 0, (2.2, 3.0)[k]), tex=(1, 1, (5, 7)[k]), tipo="pelo")
peca("tufo", "mecha9", TUFO, (2.0, 2.0, 7.4), (0, 0, 5.4), tex=(2, 2, 7), tipo="pelo")

# ===================================================== tanga em tiras ===================================================
def tira(osso_, nome, x, z, larg, comp, i, par=False): peca(osso_, nome, Quadro((x, 34.6 - comp / 2, z + (.12 if i % 2 else -.12))), (larg, comp, 1.0), tex=(2, round(comp), 1), par=par, tipo="pano")
for i, (x, comp) in enumerate(((-1.05, 13.4), (-3.15, 11.6))): tira("tanga_frente", f"tira_f{i + 1}", x, -6.2, 2.1, comp, i, True)
for i, (x, comp) in enumerate(((-5.25, 5.2), (-7.35, 4.0))): tira("bacia", f"tira_f{i + 3}", x, -6.2, 2.1, comp, i, True)
for i, (x, comp) in enumerate(((-1.05, 11.4), (-3.15, 10.0), (-5.25, 11.0), (-7.35, 9.0))): tira("tanga_costas", f"tira_c{i + 1}", x, 6.5, 2.1, comp, i, True)

# ====================================================== espinhos ========================================================
def espinho(osso_, nome, q, y, z, inc, comp): peca(osso_, nome, q.em((0, y, z), (inc, 0, 0)), (1.15, comp + .9, 1.15), (0, comp / 2 - .45, 0), tex=(1, round(comp + .9), 1), tipo="espinho")
for i in range(5): espinho("pescoco", f"espinho{i + 1}", PESC, 4.3, -5.5 + 2.6 * i, 8 + 5 * i, (1.7, 1.9, 2.0, 1.9, 1.8)[i])
for i in range(4): espinho("torax", f"espinho{i + 6}", PEITO, 5.2 - 2.75 * i, 7.4, 62, 1.6)
for i in range(3): espinho("cintura", f"espinho{i + 10}", ABD, 3.6 - 2.75 * i, 6.1, 66, 1.4)

# ====================================================== membranas =======================================================
class Malha:
    """
    Pele entre dois caminhos que descem juntos do punho da asa: `a` e `b` são listas de (osso, ponto) e a pele é uma grade de `col` por
    `lin` quadros entre elas. Cada vértice é (1-u) do ponto de `a` + u do ponto de `b`: as bordas ficam sempre dentro dos ossos.
    """
    def __init__(self, nome, a, b, tex, col=2, lin=12):
        self.nome, self.tex, self.col, self.lin, self.a, self.b = nome, tex, col, lin, self.reparte(a, lin), self.reparte(b, lin)
    @staticmethod
    def reparte(nos, lin):
        """`lin` + 1 pontos no caminho, igualmente espaçados; cada um guarda o osso do trecho em que caiu."""
        p = [np.array(k[1], float) for k in nos]; s = np.concatenate([[0], np.cumsum([np.linalg.norm(y - x) for x, y in zip(p, p[1:])])]); out = []
        for v in np.linspace(0, s[-1], lin + 1): i = min(max(int(np.searchsorted(s, v, "right")) - 1, 0), len(p) - 2); u = (v - s[i]) / (s[i + 1] - s[i]); out.append((nos[i][0], p[i] + (p[i + 1] - p[i]) * u))
        return out
    def vertices(self, mundo=lambda o, p: p):
        A, B = [mundo(o, p) for o, p in self.a], [mundo(o, p) for o, p in self.b]
        return np.array([[A[j] + (B[j] - A[j]) * i / self.col for i in range(self.col + 1)] for j in range(self.lin + 1)])
def par_malha(nome, a, b, tex): e = Malha(nome + "_e", a, b, tex); d = Malha(nome + "_d", [(o[:-2] + "_d" if o.endswith("_e") else o, p * (-1, 1, 1)) for o, p in a], [(o[:-2] + "_d" if o.endswith("_e") else o, p * (-1, 1, 1)) for o, p in b], tex); malhas.extend((e, d))
DEDO2 = [("dedo2a_e", ASA["punho"]), ("dedo2b_e", ASA["d2"]), ("dedo2b_e", ASA["p2"])]
par_malha("membrana1", [("dedo1a_e", ASA["punho"]), ("dedo1b_e", ASA["d1"]), ("dedo1b_e", ASA["p1"])], DEDO2, (14, 34))
par_malha("membrana2", DEDO2, [("asa2_e", ASA["punho"]), ("asa_e", ASA["cotovelo"]), ("torax", ASA["raiz"]), ("torax", ASA["costas"])], (14, 34))
