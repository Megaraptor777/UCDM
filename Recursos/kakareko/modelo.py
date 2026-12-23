"""
Kakareko: ossos e caixas do modelo. As medidas saíram da imagem de referência: a câmera dela foi calibrada pela cabeça, pela
garupa e pelos quatro cascos, e cada caixa foi ajustada pelos próprios cantos (os pares esquerdo/direito dão a profundidade).

1 unidade = 1 texel. Frente = -z; o lado esquerdo do demônio (o que aparece na imagem) é -x e o direito é o espelho dele.
"""
import math
import numpy as np

ossos, cubos = [], []


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))


def caixa(pai, nome, c, tam, tex=None, rx=0.0, rz=0.0, ry=0.0, par=False, mascara=None, tipo="pele"):
    """
    Caixa de centro `c` e tamanho `tam`, girada em torno do próprio centro. `tex` = texels por lado (o tamanho real pode ser quebrado).
    `par`: cria o lado direito espelhado, com a mesma textura. `mascara`: texels que existem numa lâmina (linhas de cima para baixo).
    """
    tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=np.array(c, float), tam=np.array(tam, float), tex=tex, rot=(rx, ry, rz), mascara=mascara, tipo=tipo, lado=0)
    cubos.append(base)
    if par:
        base["lado"] = 1
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome[:-2] + "_d" if nome.endswith("_e") else nome + "_d",
                          c=base["c"] * (-1, 1, 1), rot=(rx, -ry, -rz), lado=-1))
    return base


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X


def membro(pai, nome, x, larg, frente_cima, frente_baixo, prof, tex, **k):
    """Caixa comprida vista de lado: a aresta da frente vai de `frente_cima` a `frente_baixo`, em (y, z); `prof` vai para trás."""
    a, b = np.array(frente_cima, float), np.array(frente_baixo, float); d = b - a; n = np.linalg.norm(d); d /= n
    m = (a + b) / 2 + np.array([d[1], -d[0]]) * prof / 2
    return caixa(pai, nome, (x, *m), (larg, n, prof), tex, rx=math.degrees(math.atan2(-d[1], -d[0])), **k)


def barra(pai, nome, x, larg, a, b, alt, tex, **k):
    """Caixa vista de lado: `a` -> `b` são (y, z) da aresta de cima; `alt` desce em ângulo reto com ela."""
    a, b = np.array(a, float), np.array(b, float); d = b - a; n = np.linalg.norm(d); d /= n; baixo = np.array([-d[1], d[0]])
    if baixo[0] > 0: baixo = -baixo
    m = (a + b) / 2 + baixo * alt / 2
    return caixa(pai, nome, (x, *m), (larg, alt, n), tex, rx=-math.degrees(math.atan2(d[0], d[1])), **k)


def lamina(pai, nome, topo, tras, texel, linhas, x=0.0, **k):
    """
    Lâmina de espinhos em pé no plano x: `linhas` são textos ('#' = texel), da frente para trás. `topo` = (y, z) do canto de cima
    da coluna 0; `tras` = graus que a direção "para trás" sobe.
    """
    w, h = max(map(len, linhas)), len(linhas); tw, th = texel; a = math.radians(tras)
    u, v = np.array([math.sin(a), math.cos(a)]), np.array([-math.cos(a), math.sin(a)])
    m = np.array(topo, float) + u * w * tw / 2 + v * h * th / 2
    return caixa(pai, nome, (x, *m), (0.0, h * th, w * tw), (0, h, w), rx=-tras, mascara=[l.ljust(w) for l in linhas], tipo="lamina", **k)


# ======================================================== ossos ========================================================
osso("corpo", None, (0, 26, 8)); osso("peitoral", "corpo", (0, 26, 5)); osso("garupa", "corpo", (0, 26, 13))
osso("cintura", "peitoral", (0, 31.5, -1.5)); osso("torax", "cintura", (0, 36, -2.5))
osso("pescoco_1", "torax", (0, 45.5, 0.5)); osso("pescoco_2", "pescoco_1", (0, 49.3, -1.5)); osso("cabeca", "pescoco_2", (0, 53.3, -4.6))
osso("mandibula", "cabeca", (0, 53.2, -6.2)); osso("olho", "cabeca", (0, 58, -9.4))
osso("juba_1", "cabeca", (0, 56.5, -3)); osso("juba_2", "pescoco_2", (0, 52, 0.5)); osso("juba_3", "pescoco_1", (0, 48.5, 2.5)); osso("espinhos", "garupa", (0, 31.4, 13))
osso("carne", "torax", (0, 38, -2.5))
osso("cauda_1", "garupa", (0, 29, 23)); osso("cauda_2", "cauda_1", (0, 19.2, 26.5)); osso("cauda_3", "cauda_2", (0, 12.2, 27))
for l, s in (("_e", -1), ("_d", 1)):
    osso("chifre" + l, "cabeca", (s * 4.4, 57.5, -8))
    osso("ombro" + l, "torax", (s * 7.5, 43.5, 0.5)); osso("braco" + l, "ombro" + l, (s * 8.5, 40, 0)); osso("antebraco" + l, "braco" + l, (s * 8.6, 29, -4.8))
    osso("mao" + l, "antebraco" + l, (s * 8.8, 32.2, -12.4)); osso("garras" + l, "mao" + l, (s * 8.8, 27.6, -15.2))
    osso("perna_f" + l, "peitoral", (s * 6, 25.5, 1.5)); osso("canela_f" + l, "perna_f" + l, (s * 6, 13.2, -5)); osso("casco_f" + l, "canela_f" + l, (s * 6, 3, -1.8))
    osso("perna_t" + l, "garupa", (s * 6, 26.5, 17.5)); osso("canela_t" + l, "perna_t" + l, (s * 6, 13, 13.4)); osso("casco_t" + l, "canela_t" + l, (s * 6, 3, 16.6))

# ======================================================== cabeça =======================================================
caixa("cabeca", "cranio", (0, 55.86, -8.1), (8, 4.1, 7.2), (8, 4, 7))
caixa("cabeca", "focinho", (0, 55, -15.82), (5.1, 2.9, 7.15), (5, 3, 7), rx=2)
caixa("cabeca", "cranio_baixo", (0, 52.7, -7.2), (5.9, 2.4, 5.6), (6, 2, 5), tipo="goela")
caixa("mandibula", "queixo", (0, 50.85, -15.4), (4.2, 1.95, 7.2), (4, 2, 7), rx=0.5)
caixa("mandibula", "queixo_tras", (0, 50.9, -8.3), (5.5, 2.0, 7.2), (6, 2, 7))
caixa("cabeca", "boca", (0, 52.8, -10.6), (4.6, 1.85, 3.0), (5, 2, 3), tipo="boca")
caixa("olho", "olho", (0, 59.49, -9.39), (3.9, 3.02, 3.0), (4, 3, 3), rx=1, tipo="olho")
caixa("cabeca", "dentes_lado_e", (-2.5, 52.26, -15.8), (0.0, 2.8, 7.0), (0, 3, 7), par=True, tipo="dente", mascara=["## # # ", "#      ", "#      "])
caixa("cabeca", "dentes_frente", (0, 52.26, -19.45), (5.0, 2.8, 0.0), (5, 3, 0), tipo="dente", mascara=["# # #", "#   #", "#   #"])
caixa("mandibula", "dentes_baixo_e", (-2.05, 52.3, -15.4), (0.0, 1.0, 7.0), (0, 1, 7), par=True, tipo="dente", mascara=["  # # #"])
caixa("mandibula", "dentes_baixo_frente", (0, 52.3, -18.95), (4.0, 1.0, 0.0), (4, 1, 0), tipo="dente", mascara=["  # "])
barra("chifre_e", "chifre_1_e", -3.35, 2.0, (57.86, -8.53), (61.05, -4.1), 2.1, (2, 2, 5), ry=-5, par=True)
barra("chifre_e", "chifre_2_e", -3.75, 1.98, (60.5, -5.4), (61.82, -2.15), 2.0, (2, 2, 3), ry=-5, par=True)
barra("chifre_e", "chifre_3_e", -4.2, 1.0, (61.15, -2.57), (63.62, .08), 1.05, (1, 1, 3), par=True)
lamina("juba_1", "crista_1", (55.77, -3.76), 43.4, (1.12, 1.15), ["####", "#####", "### ", "##"])

# ======================================================= pescoço =======================================================
membro("pescoco_2", "garganta_2", 0, 5, (52.2, -7.2), (48.3, -4.32), 5, (5, 5, 5))
membro("pescoco_1", "garganta_1", 0, 4.96, (48.05, -4.26), (43.6, -3.1), 5, (5, 5, 5))
caixa("pescoco_2", "gola_2", (0, 51.5, -2.45), (6, 4.95, 5.2), (6, 5, 5), rx=-38)
caixa("pescoco_1", "gola_1", (0, 47.4, -0.45), (6.2, 4.2, 5.7), (6, 4, 5), rx=-18)
lamina("juba_2", "crista_2", (53.85, 0.1), 20.4, (1.1, 1.18), ["###  ", "#### ", "##  #"])
lamina("juba_3", "crista_3", (49.0, 1.7), 17.5, (1.1, 1.2), ["### ", "####", "#####", "## #"])

# ======================================================== tronco =======================================================
caixa("torax", "peito_e", (-3.95, 42.72, -3.6), (6.9, 5.3, 4.2), (7, 5, 4), rx=27.6, par=True)
caixa("torax", "costas_torax", (0, 42.4, -0.7), (11, 6, 5.2), (11, 6, 5), rx=28, tipo="escuro")
membro("torax", "trapezio_e", -5.8, 2.8, (47.63, -2.81), (43.12, -5.21), 5.5, (3, 5, 5), par=True)
caixa("ombro_e", "ombro_e", (-9.16, 43.0, 0.95), (5.04, 7.85, 6.5), (5, 7, 6), rx=29, par=True)
caixa("torax", "esterno", (0, 38.0, -5.48), (3.0, 5.9, 1.0), (3, 6, 1), rx=5.1)
for i, (x, yc, z, yt, comp, cai) in enumerate(((6.5, 39.55, -5.85, 40.85, 6, 13), (6.2, 37.2, -6.0, 38.45, 6, 8), (5.2, 35.0, -6.2, 36.2, 5, 5))):
    # cada costela: um pedaço desce do esterno para fora e outro, com a mesma inclinação, vira para trás
    dx = x - 1.3; g = math.atan2(yt - yc, dx); n = math.hypot(dx, yt - yc); fora, baixo = np.array([-math.cos(g), -math.sin(g)]), np.array([math.sin(g), -math.cos(g)])
    m = np.array([-(1.3 + x) / 2, (yt + yc) / 2]) + baixo * .525; e = m + fora * (n / 2 - .5); q = math.radians(cai)
    caixa("torax", f"costela_{i}_e", (*m, z + .5), (n, 1.05, 1.0), (5, 1, 1), rz=math.degrees(g), par=True)
    caixa("torax", f"costela_{i}l_e", (e[0], e[1] - math.sin(q) * comp / 2, z + math.cos(q) * comp / 2 + .1), (.99, 1.04, comp), (1, 1, comp), rx=cai, rz=math.degrees(g), par=True)
# as costas não aparecem na imagem: a coluna, e a volta de cada costela até ela
caixa("torax", "coluna", (0, 37.0, 1.35), (2.6, 9.0, 1.7), (3, 9, 2), rx=6)
for i, (x, y) in enumerate(((6.3, 37.9), (6.0, 36.0), (5.0, 34.4))):
    caixa("torax", f"costela_{i}t_e", (-(x + 1.2) / 2, y + .55, .75), (math.hypot(x - 1.2, 1.3), 1.05, 1.0), (5, 1, 1), rz=math.degrees(math.atan2(1.3, x - 1.2)), par=True)
    caixa("torax", f"vertebra_{i}", (0, y + 1.6, 2.4 - .1 * i), (1.0, 1.0, 1.2), (1, 1, 1), rx=-20)
caixa("carne", "carne", (0, 38.1, -1.9), (8.6, 7.6, 5.4), (9, 8, 6), rx=8, tipo="carne")
caixa("ombro_e", "carne_ombro_e", (-8.6, 39.7, -0.6), (3.8, 1.2, 4.2), (4, 1, 4), rx=29, par=True, tipo="carne")
caixa("pescoco_1", "carne_pescoco", (0, 48.6, -1.7), (4.7, .8, 4.7), (5, 1, 5), rx=-18, tipo="carne")
caixa("cintura", "cintura", (0, 32.6, -1.7), (5.1, 7.4, 4.2), (5, 7, 4))

# ======================================================== corpo ========================================================
caixa("peitoral", "peito_cavalo", (0, 26.22, 1.16), (13, 12.75, 8.05), (13, 12, 8), rx=1)
caixa("corpo", "lombo_alto", (0, 29.7, 9.9), (11, 3.3, 9), (11, 3, 8))
caixa("corpo", "lombo_baixo", (0, 24.7, 9.9), (10.5, 7.2, 9), (11, 7, 8))
caixa("garupa", "garupa", (0, 26.43, 18.29), (11.1, 12.4, 9.24), (11, 11, 9))
COLUNAS = {0: "34", 1: "234", 2: "34", 4: "234", 5: "1234", 6: "04", 8: "34", 9: "1234", 10: "04", 12: "34", 13: "4"}     # fileiras de cada coluna de espinhos
lamina("espinhos", "espinhos_costas", (39.45, 5.45), 0, (1.265, 1.355), ["".join("#" if l == 5 or str(l) in COLUNAS.get(c, "") else " " for c in range(14)) for l in range(6)])

# ======================================================== braços =======================================================
membro("braco_e", "umero_e", -8.82, 4.0, (42.0, -1.66), (28.6, -8.78), 4.27, (4, 14, 4), par=True)
membro("antebraco_e", "cotovelo_e", -8.6, 4.8, (31.12, -7.8), (27.99, -9.24), 4.4, (5, 3, 4), par=True)
membro("antebraco_e", "radio_e", -8.8, 3.3, (34.19, -13.46), (31.09, -14.85), 9.0, (3, 3, 8), par=True)
caixa("mao_e", "mao_e", (-8.82, 29.99, -14.21), (3.4, 8.24, 2.85), (3, 8, 3), rx=28.9, par=True)
for nome, x in (("garra_fora_e", -10.46), ("garra_dentro_e", -7.18)): lamina("garras_e", nome, (26.5, -14.5), -28.9, (1.0, 1.03), ["##"], x=x, par=True)

# ======================================================== pernas =======================================================
membro("perna_f_e", "coxa_f_e", -6.1, 4.8, (28.95, .87), (21.32, -3.32), 4.7, (5, 9, 5), par=True)
membro("perna_f_e", "perna_f_e", -6.02, 4.45, (22.4, -2.7), (13.98, -7.48), 4.6, (4, 9, 5), par=True)
caixa("canela_f_e", "joelho_f_e", (-6.05, 12.7, -5.2), (2.9, 2.2, 2.6), (3, 2, 3), rx=6, par=True)
caixa("canela_f_e", "canela_f_e", (-6.05, 8.14, -3.37), (4.12, 10.98, 3.66), (4, 11, 4), rx=-19.6, par=True)
caixa("casco_f_e", "casco_f_e", (-6.09, 1.5, -1.36), (4, 3, 4), par=True)
membro("perna_t_e", "coxa_t_e", -6.1, 4.6, (29.6, 15.34), (20.82, 12.94), 6.0, (5, 9, 6), par=True)
membro("perna_t_e", "perna_t_e", -6.0, 4.4, (22.2, 15.4), (13.83, 10.69), 4.5, (4, 9, 5), par=True)
caixa("canela_t_e", "joelho_t_e", (-6.0, 12.6, 13.1), (2.9, 2.2, 2.6), (3, 2, 3), rx=6, par=True)
caixa("canela_t_e", "canela_t_e", (-6.0, 7.98, 14.88), (4.08, 10.84, 3.68), (4, 11, 4), rx=-20, par=True)
caixa("casco_t_e", "casco_t_e", (-6.07, 1.5, 16.93), (4, 3, 4), par=True)

# ======================================================== cauda ========================================================
# uma lâmina só, em três pedaços; a coluna 0 fica do lado da garupa
CT, INC = np.array([23.87, 28.30]), 11.3
def ponta_cauda(u, v): a = math.radians(INC); return CT + np.array([math.sin(a), math.cos(a)]) * u + np.array([-math.cos(a), math.sin(a)]) * v
lamina("cauda_1", "cauda_1", ponta_cauda(-6.6, -5.7), INC, (1.0, 1.13), ["####   ", "#####  ", "###### ", "###### ", "#######", "#######", "#######", "#######", "####   "][:9])
lamina("cauda_2", "cauda_2", ponta_cauda(-6.6, 4.3), INC, (1.0, 1.13), ["####  ", "######", "######", "######", "##### ", "##### ", "##### "])
lamina("cauda_3", "cauda_3", ponta_cauda(-6.6, 12.05), INC, (1.0, 1.13), ["  ## ", " # # ", "  ## "])
