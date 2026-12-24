"""
Monochromatic: ossos e caixas do modelo. As medidas saíram da imagem de referência: cada face que ela mostra foi endireitada e os pixels
contados (1 pixel = 1 unidade). O corpo é uma corrente de gomos, parada em linha reta; quem o entorta são as animações.

1 unidade = 1/16 de bloco antes da escala. Frente = -z; o lado esquerdo dele (o que aparece na imagem) é -x. As cristas têm a ordem de
cores da imagem. A pedido, a coroa tem paredes grossas e os olhos são só amarelos. Toda peça entra na vizinha: nenhuma fica solta.
"""
import math
import numpy as np

ossos, cubos = [], []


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


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def peca(pai, nome, q, tam, c=(0, 0, 0), r=(0, 0, 0), tex=None, par=False, tipo="couro", **dados):
    """Caixa de tamanho `tam` com o centro em `c` do quadro `q`. `par`: cria também o lado direito, no espelho exato e com a mesma textura espelhada."""
    k = q.em(c, r); e = euler(k.R); tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=k.c, tam=np.array(tam, float), tex=tex, rot=e, mascara=None, tipo=tipo, lado=0, **dados); cubos.append(base)
    if par:
        base["lado"] = 1; base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=k.c * (-1, 1, 1), rot=(e[0], -e[1], -e[2]), lado=-1))


# ========================================================= corpo =========================================================
ALTURA = 23.0        # do chão ao meio do peito: na pose enrolada a barriga encosta no chão
CORPO = 24           # gomos atrás do peito
# (nome, passo, largura, altura); vizinhos nunca têm a mesma medida, senão as faces piscariam onde um entra no outro
PESCOCO = [("pescoco1", 11.0, 9.0, 10.0), ("pescoco2", 8.0, 8.7, 9.7), ("pescoco3", 8.0, 9.0, 10.0), ("pescoco4", 8.0, 8.7, 9.7)]
PEITO = ("peito", 10.0, 9.5, 10.5)
def medida(i):
    k = max(0, i - 12) / 12; v = 0 if i % 2 and i < 13 else .3; return 9 - 5.3 * k ** 1.1 - v, 10 - 6.0 * k ** 1.1 - v
CAUDA = [(f"corpo{i}", 10.0, *medida(i)) for i in range(1, CORPO + 1)]
ENTRA = .7           # quanto cada gomo passa da junta, de cada lado
COMPRIDO = {n: p for n, p, _, _ in PESCOCO + [PEITO] + CAUDA}

CORES = ("vermelho", "laranja", "laranja", "ouro", "ouro", "verde", "verde", "ciano_escuro", "azul", "roxo", "magenta_escuro", "azul_claro", "ciano", "verde_claro", "verde_claro", "verde",
         "ciano_escuro", "azul_claro", "violeta", "magenta", "rosa", "rosa", "rosa", "violeta", "ciano", "azul_claro", "violeta", "magenta", "rosa")
# a crista em degraus da imagem, inclinada para trás; 0 (escuro) a 3 (claro) em cada pixel
CRISTA = (".....11", "...2211", "..1322.", "..1332.", ".113221", "1113121", "0003010"); FAIXAS = ((0, 1), (1, 2), (2, 4), (4, 5), (5, 7))
def crista(osso_, i, z, topo, k, alto=1.0):
    """Crista `i` de `k` unidades por pixel (`alto`: quanto mais alta que larga), com o pé dentro do gomo e mais fina na ponta: cada degrau é uma caixa cheia."""
    n = len(CRISTA)
    for j, (a, b) in enumerate(FAIXAS):
        col = [c for c, ch in enumerate(CRISTA[a]) if ch != "."]; x0, x1 = min(col), max(col) + 1; pe = .8 if b == n else 0
        peca(osso_, f"crista{i + 1}_{j + 1}", Quadro((0, topo, z)), ((.62 + .16 * j) * min(1, k + .15), (b - a) * k * alto + pe, (x1 - x0) * k), (0, (n - (a + b) / 2) * k * alto - pe / 2, ((x0 + x1) / 2 - 3.5) * k),
             tex=(1, b - a + (pe > 0), x1 - x0), tipo="crista", cor=CORES[i], desenho=tuple(l[x0:x1] for l in CRISTA[a:b]))


osso("raiz", None, (0, ALTURA, 0)); osso("peito", "raiz", (0, ALTURA, 0))
def gomo(nome, z0, passo, larg, alt, parte):
    peca(nome, nome, Quadro((0, ALTURA, z0 + passo / 2)), (larg, alt, passo + 2 * ENTRA), tex=(max(3, round(larg)), max(3, round(alt)), round(passo) + 1), tipo="gomo", parte=parte)
gomo("peito", -5, *PEITO[1:], "peito"); crista("peito", 5, 0, ALTURA + 5.25, .95, 1.1)
z = -5.0; pai = "peito"
for k in range(3, -1, -1):
    n, passo, larg, alt = PESCOCO[k]; osso(n, pai, (0, ALTURA, z)); pai = n; z -= passo; gomo(n, z, passo, larg, alt, "pescoco"); topo = ALTURA + alt / 2
    if k: crista(n, k + 1, z + passo / 2, topo, 1.05, 1.25)
    else: crista(n, 0, z + 2.7, topo, .84, 1.65); crista(n, 1, z + 8.52, topo, .8, 1.6)
FRENTE = z           # onde a cabeça encaixa
z = 5.0; pai = "peito"
for i, (n, passo, larg, alt) in enumerate(CAUDA):
    osso(n, pai, (0, ALTURA, z)); pai = n; gomo(n, z, passo, larg, alt, "corpo" if i < 17 else "cauda")
    if i + 6 < len(CORES): crista(n, i + 6, z + passo / 2, ALTURA + alt / 2, .62 + .33 * min(1, (alt - 3.7) / 5))
    z += passo

# ========================================================= cabeça ========================================================
osso("cabeca", "pescoco1", (0, ALTURA, FRENTE)); CR = Quadro((0, ALTURA + 1.25, FRENTE - 5.2)); FO = Quadro((0, ALTURA + 1.45, FRENTE - 14.7))
peca("cabeca", "cranio", CR, (10, 8, 13), tipo="cabeca"); peca("cabeca", "focinho", FO, (6, 5, 8), (0, .2, .5), tex=(6, 5, 8), tipo="cabeca")
peca("cabeca", "ceu", FO, (5.4, .3, 6.6), (0, -2.4, .2), tex=(5, 1, 7), tipo="boca"); peca("cabeca", "presa", FO, (1.0, 1.7, 1.0), (-2.62, -2.65, .55), tex=(1, 2, 1), tipo="dente", par=True)
osso("mandibula", "cabeca", FO.p(0, -2.5, 3.6)); peca("mandibula", "queixo", FO, (5.6, 2.0, 7.6), (0, -3.55, 1.15), tex=(6, 2, 8), tipo="cabeca"); peca("mandibula", "chao_da_boca", FO, (4.6, .3, 6.8), (0, -2.52, 1.0), tex=(5, 1, 7), tipo="boca")
# a língua sai do meio da boca, desce, vira para a frente e se abre em duas pontas
osso("lingua", "mandibula", FO.p(0, -2.36, -1.0)); L1 = FO.em((0, -2.36, -1.0)); peca("lingua", "lingua1", L1, (1.3, .26, 3.9), (0, 0, -1.55), tex=(1, 1, 4), tipo="lingua")
L2 = L1.em((0, .05, -3.4), (-68, 0, 0)); peca("lingua", "lingua2", L2, (1.24, .3, 2.5), (0, 0, -1.1), tex=(1, 1, 3), tipo="lingua")
osso("lingua_ponta", "lingua", L2.p(0, 0, -2.2)); L3 = L2.em((0, 0, -2.2), (42, 0, 0)); peca("lingua_ponta", "lingua3", L3, (1.18, .26, 2.0), (0, 0, -.85), tex=(1, 1, 2), tipo="lingua")
peca("lingua_ponta", "forquilha", L3.em((-.25, 0, -1.6), (0, 24, 0)), (.8, .14, 2.5), (0, 0, -1.05), tex=(1, 1, 3), tipo="lingua", par=True)

# ========================================================= coroa =========================================================
# Paredes de verdade, com duas camadas de pixels. Quantas fileiras cada coluna sobe, em cada lado (de fora, da esquerda para a direita)
COROA = CR.em((0, 3.9, .9)); osso("coroa", "cabeca", COROA.p()); CX, CY, CZ, GROSSA = .9, .95, .96, 1.8
SOBE = dict(north=(5, 4, 4, 7, 8, 8, 7, 4, 4, 5), west=(5, 3, 3, 4, 5, 5, 4, 4, 4, 5), south=(5, 4, 4, 5, 6, 6, 5, 4, 4, 5)); SOBE["east"] = SOBE["west"][::-1]
def trechos(s):
    a = 0
    for i in range(1, len(s) + 1):
        if i == len(s) or s[i] != s[a]: yield a, i, s[a]; a = i
for lado_, s in SOBE.items():
    for a, b, h in trechos(s):
        if lado_ in ("north", "south"):       # frente e trás tomam as quinas inteiras; na frente a coluna 0 é a do lado direito dele
            x0, x1 = (5 - a) * CX, (5 - b) * CX
            if lado_ == "south": x0, x1 = -x0, -x1
            peca("coroa", f"coroa_{lado_}{a}", COROA, (abs(x1 - x0), (h + 1) * CY, GROSSA), ((x0 + x1) / 2, (h - 1) * CY / 2, (-5 * CZ + GROSSA / 2) * (1 if lado_ == "north" else -1)), tex=(b - a, h + 1, 2), tipo="coroa", face=lado_, col=(a, b))
        else:
            z0, z1 = (a - 5) * CZ, (b - 5) * CZ
            if lado_ == "east": z0, z1 = -z0, -z1
            lim = 5 * CZ - GROSSA; z0, z1 = np.clip([z0, z1], -lim, lim)
            if abs(z1 - z0) < .02: continue
            peca("coroa", f"coroa_{lado_}{a}", COROA, (GROSSA, (h + 1) * CY, abs(z1 - z0)), ((-5 * CX + GROSSA / 2) * (1 if lado_ == "west" else -1), (h - 1) * CY / 2, (z0 + z1) / 2), tex=(2, h + 1, max(1, round(abs(z1 - z0) / CZ))), tipo="coroa", face=lado_, col=(a, b))

# ========================================================= braços ========================================================
# o ombro fica no lado do peito; o braço desce, o antebraço vai para a frente e dele saem três dedos, cada um com a sua garra
OMBRO = Quadro((-5.0, ALTURA - .4, -1.6), (14, 0, -7)); COTOVELO = OMBRO.em((0, -6.7, 0), (-22, 0, 1.5))
osso("braco_e", "peito", OMBRO.p()); osso("braco_d", "peito", OMBRO.p() * (-1, 1, 1)); osso("antebraco_e", "braco_e", COTOVELO.p()); osso("antebraco_d", "braco_d", COTOVELO.p() * (-1, 1, 1))
peca("braco_e", "braco", OMBRO, (2.1, 8.6, 3.6), (0, -2.9, 0), tex=(2, 9, 4), tipo="braco", par=True); peca("antebraco_e", "antebraco", COTOVELO, (2.44, 3.2, 8.2), (0, -.16, -2.7), tex=(2, 3, 8), tipo="braco", par=True)
MAO = COTOVELO.em((0, .1, -6.5), (-6, 0, 0)); osso("mao_e", "antebraco_e", MAO.p()); osso("mao_d", "antebraco_d", MAO.p() * (-1, 1, 1))
for j, (x, y, g) in enumerate(((-.8, -.14, 27), (0, .24, 0), (.8, -.06, -27))):
    D = MAO.em((x, y, .5), (-10, g, 0)); osso(f"dedo{j + 1}_e", "mao_e", D.p()); osso(f"dedo{j + 1}_d", "mao_d", D.p() * (-1, 1, 1))
    peca(f"dedo{j + 1}_e", f"dedo{j + 1}", D, (1.2, 1.2, 5.0), (0, 0, -2.1), tex=(1, 1, 5), tipo="dedo", par=True)
    peca(f"dedo{j + 1}_e", f"garra{j + 1}", D, (1.6, 1.8, 2.5), (0, -.12, -5.3), tex=(2, 2, 3), tipo="garra", par=True)
