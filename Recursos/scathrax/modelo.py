"""
Scathrax: ossos e caixas do modelo. A imagem de referência traz frente, lado esquerdo, costas e lado direito sem perspectiva, todos na mesma
escala: cada peça foi medida nelas em pixels. `pt(dx, y, lz)` junta as vistas num ponto do espaço: `dx` é a distância ao meio do corpo na frente,
`y` a altura e `lz` a coluna na vista do lado esquerdo.

1 unidade = 1/16 de bloco no jogo: 120 unidades do chão à ponta dos chifres, 7,5 blocos. Frente = -z; o lado esquerdo dele é -x; o chão é y = 0.

O que difere da imagem: os dedos acabam em garras retas (os ganchinhos soltos da ponta eram erro dela), os dentes têm raiz na gengiva, as membranas são ossos à parte,
que esticam quando a asa abre, e as peças entram umas nas outras para nada se soltar nas animações.
"""
import math, os, sys
import numpy as np

S = 999.5 / 120                                                      # pixels por unidade
MEIO, CHAO, LZ0, COSTAS, LZ1 = 243.3, 1069.0, 630.0, 1000.5, 1369.5  # o meio do corpo na frente, o chão, z = 0 à esquerda, o meio nas costas, z = 0 à direita
ossos, cubos = [], []


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def V(*p): return np.array(p, float)
def pt(dx, y, lz): return V(-dx / S, (CHAO - y) / S, (lz - LZ0) / S)


class Quadro:
    """Um lugar com direção: as peças são postas nele com `peca`."""
    def __init__(self, c, r=(0, 0, 0)): self.c = np.array(c, float); self.R = r if isinstance(r, np.ndarray) else rot(*r)
    def p(self, x=0, y=0, z=0): return self.c + self.R @ np.array([x, y, z], float)
    def em(self, c=(0, 0, 0), r=(0, 0, 0)): return Quadro(self.p(*c), self.R @ rot(*r))
def entre(a, b, frente=(0, 0, -1)):
    """Quadro no meio de `a` e `b`, com o y de b para a e o -z o mais perto possível de `frente`; devolve também o comprimento."""
    a, b = np.array(a, float), np.array(b, float); y = a - b; n = np.linalg.norm(y); y = y / n; z = -np.array(frente, float); z = z - y * (z @ y); z /= np.linalg.norm(z)
    return Quadro((a + b) / 2, np.stack([np.cross(y, z), y, z], 1)), n


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def par_de_ossos(nome, pai, p):
    nomes = {o["nome"] for o in ossos}
    for l, s in (("_e", 1), ("_d", -1)): osso(nome + l, pai + l if pai + l in nomes else pai, np.array(p, float) * (s, 1, 1))
def peca(pai, nome, q, tam, c=(0, 0, 0), r=(0, 0, 0), tex=None, par=False, tipo="pele", giro=0):
    """Caixa de tamanho `tam` com o centro em `c` do quadro `q`. `par`: cria também o lado direito, no espelho exato."""
    k = q.em(c, r); R = k.R @ rot(0, giro, 0); e = euler(R); tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai + "_e" if par and pai + "_e" in {o["nome"] for o in ossos} else pai, nome=nome, c=k.c, tam=np.array(tam, float), tex=tex, rot=e, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=base["osso"][:-2] + "_d" if base["osso"].endswith("_e") else pai, nome=nome + "_d", c=k.c * (-1, 1, 1), rot=(e[0], -e[1], -e[2]), lado=-1))
def caixa(pai, nome, x0, x1, y0, y1, z0, z1, **k):
    """Caixa reta dada pelos limites em pixels: x a partir do meio do corpo na frente, y e lz como em `pt`."""
    a, b = pt(x0, y0, z0), pt(x1, y1, z1); peca(pai, nome, Quadro((a + b) / 2), np.abs(b - a), **k)
def barra(pai, nome, a, b, w, d, mais=(0, 0), par=True, frente=(0, 0, -1), **k):
    """Caixa comprida de `a` a `b` (pontos), com `mais` para esticar cada ponta, `w` de largura e `d` de fundura."""
    a, b = np.array(a, float), np.array(b, float); u = (a - b) / np.linalg.norm(a - b); q, n = entre(a + u * mais[0], b - u * mais[1], frente); peca(pai, nome, q, (w, n, d), par=par, **k)


# ========================================================= ossos ========================================================
osso("corpo", None, pt(0, 622, 632)); osso("bacia", "corpo", pt(0, 622, 632)); osso("abdome", "corpo", pt(0, 610, 632)); osso("peito", "abdome", pt(0, 535, 634)); osso("coracao", "peito", pt(0, 466, 584))
osso("pescoco", "peito", pt(0, 388, 628)); osso("cabeca", "pescoco", pt(0, 318, 614)); osso("mandibula", "cabeca", pt(0, 340, 594)); par_de_ossos("galhada", "cabeca", pt(27, 266, 606)); par_de_ossos("galhada2", "cabeca", pt(36, 290, 612))
par_de_ossos("gola", "cabeca", pt(33, 322, 607)); par_de_ossos("costelas", "peito", pt(66, 485, 612)); par_de_ossos("ombreira", "peito", pt(84, 418, 638)); par_de_ossos("espinho", "peito", pt(60, 392, 652))
par_de_ossos("braco", "peito", pt(86, 432, 638)); par_de_ossos("ante", "braco", pt(128, 578, 642)); par_de_ossos("mao", "ante", pt(177, 722, 616))
for k, (z, y) in enumerate(((579, 780), (597, 787), (620, 790))): par_de_ossos(f"dedo{k + 1}a", "mao", pt(202, y - 2, z)); par_de_ossos(f"dedo{k + 1}b", f"dedo{k + 1}a", pt(217, y + 41, z - (14, 6, 0)[k]))
par_de_ossos("polegara", "mao", pt(177, 738, 575)); par_de_ossos("polegarb", "polegara", pt(160, 759, 547))
par_de_ossos("asa", "peito", pt(48, 424, 672)); par_de_ossos("asa1", "asa", pt(110, 414, 681)); par_de_ossos("asa2", "asa1", pt(171, 546, 713)); par_de_ossos("unhas", "asa2", pt(180, 720, 729))
par_de_ossos("coxa", "bacia", pt(48, 640, 630)); par_de_ossos("canela", "coxa", pt(77, 815, 557)); par_de_ossos("meta", "canela", pt(76, 914, 664)); par_de_ossos("pe", "meta", pt(85, 1030, 621)); par_de_ossos("dedos", "pe", pt(98, 1048, 582))
osso("saia_f", "bacia", pt(0, 640, 580)); osso("saia_f2", "saia_f", pt(0, 790, 580)); osso("saia_t", "bacia", pt(0, 634, 670)); osso("saia_t2", "saia_t", pt(0, 780, 700))
par_de_ossos("saia_l", "bacia", pt(66, 622, 612)); par_de_ossos("saia_l2", "saia_l", pt(108, 780, 614)); par_de_ossos("saia_m", "bacia", pt(66, 622, 650)); par_de_ossos("saia_m2", "saia_m", pt(108, 780, 682))

# ========================================================= cabeça =======================================================
q, n = entre(pt(0, 294.5, 604.5), pt(0, 294.5 + 26, 604.5 + 13.7), (0, -.5, -1)); CR = Quadro(pt(0, 295.6, 582.8), (-27.8, 0, 0))       # o crânio, com o focinho para baixo
peca("cabeca", "cranio", CR, (6.9, 5.3, 6.1), tex=(7, 5, 6), tipo="osso"); peca("cabeca", "face", CR.em((-3.35, 0, 0), (0, 4.7, -7)), (2.2, 5.4, 6.2), tex=(2, 5, 6), par=True, tipo="osso")
caixa("cabeca", "nuca", -36, 36, 284, 332, 598, 626, tex=(9, 6, 3))
caixa("cabeca", "focinho", -21, 21, 289.7, 330, 518, 578, tex=(5, 5, 7), tipo="osso"); barra("cabeca", "bico1", pt(0, 311, 520), pt(0, 335.5, 477.5), 2.6, 2.7, (1, .4), par=False, frente=(0, 1, 0), tex=(3, 6, 3), tipo="osso")
barra("cabeca", "bico2", pt(0, 324, 480.3), pt(0, 353.2, 475.8), 2.5, 1.25, (.2, 0), par=False, tex=(3, 4, 1), tipo="osso")
for k, (z, h, x) in enumerate(((517.5, 338, 17.5), (537.5, 340.4, 18.5), (561.5, 338, 18.5))): caixa("cabeca", f"dente_c{k}", x - 5.0, x + 3.0, 326, h, z - 4.2, z + 4.2, tex=(1, 2, 1), par=True, tipo="dente")
MA = Quadro(pt(0, 367, 558), (-29.3, 0, 0)); peca("mandibula", "queixo", MA, (3.9, 2.2, 11.4), (0, 0, -.1), tex=(4, 2, 11), tipo="osso"); peca("mandibula", "junta", MA, (4.9, 2.6, 4.2), (0, .1, 5.2), tex=(5, 3, 4), tipo="osso")
peca("mandibula", "dente_b0", MA, (3.3, 2.0, 1.2), (0, 1.05, -5.35), tex=(3, 2, 1), tipo="osso"); peca("mandibula", "dente_b1", MA, (.9, 1.9, 1.5), (-1.35, 1.2, 2.6), tex=(1, 2, 1), par=True, tipo="dente"); peca("mandibula", "dente_b2", MA, (.8, 1.5, 1.2), (-1.4, 1.1, -1.0), tex=(1, 2, 1), par=True, tipo="dente")
peca("mandibula", "lingua", MA, (1.9, .7, 7.6), (0, 1.25, 0), tex=(2, 1, 8), tipo="sangue")
# a galhada da frente e a de trás, cada gomo com um miolo mais fino que o prende no seguinte
def galho(osso_, nome, a, b, w, d=None, mais=(0, 0), giro=0, tex=None): barra(osso_, nome, a, b, w, d or w, mais, tipo="chifre", giro=giro, tex=tex)
def g(xf, yf, xl, yl): return pt((xf - 732) / 4, 60 + (yf + yl) / 8, 460 + xl / 4)        # um ponto medido nos recortes da cabeça (4x) da frente e do lado
galho("galhada", "g1", g(980, 585, 729, 590), g(840, 800, 590, 830), 4.0, 3.9, (0, .8), tex=(4, 7, 4)); galho("galhada", "g1n", g(990, 540, 742, 540), g(975, 610, 722, 620), 2.3, None, (.4, .6))
galho("galhada", "g2", g(1016, 295, 806, 295), g(987, 548, 745, 545), 4.1, 3.9, tex=(4, 7, 4)); galho("galhada", "g3", g(910, 101, 802, 90), g(985, 282, 798, 290), 2.15, None, (0, .7), giro=45, tex=(2, 6, 2))
galho("galhada2", "h1", g(1045, 805, 785, 815), g(890, 900, 630, 910), 3.3, None, (0, .8), tex=(3, 5, 3)); galho("galhada2", "h2", g(1085, 685, 872, 690), g(1032, 812, 785, 812), 3.2, None, (0, .9), tex=(3, 4, 3))
galho("galhada2", "h2p", g(1110, 595, 915, 588), g(1098, 690, 885, 700), 1.6, None, (0, .6), tex=(2, 3, 2)); galho("galhada2", "h3", g(1100, 400, 932, 402), g(1055, 650, 850, 645), 1.9, None, (.3, .8), tex=(2, 7, 2))
galho("galhada2", "h4", g(1047, 228, 950, 222), g(1097, 390, 933, 393), 2.1, None, (0, .2), tex=(2, 5, 2)); galho("galhada2", "h5", g(989, 42, 964, 38), g(1038, 222, 952, 222), .9, None, (0, .8), tex=(1, 5, 1))
galho("cabeca", "crista1", g(780, 656, 712, 656), g(761, 800, 640, 800), 1.75, None, (0, 1.2), tex=(2, 4, 2)); galho("cabeca", "crista2", g(781, 557, 762, 557), g(778, 660, 710, 660), .95, None, (0, .4), tex=(1, 3, 1))
# a gola de penas de sangue
galho("gola", "pena1", g(988, 1010, 714, 1010), g(880, 1012, 583, 1010), 1.9, 2.0, (0, .8), tex=(2, 4, 2)); galho("gola", "pena1p", g(1040, 1026, 772, 1030), g(985, 1022, 712, 1020), .85, None, (0, .5), tex=(1, 2, 1))
for k, (a, b, m) in enumerate(((g(983, 1106, 690, 1102), g(862, 1062, 600, 1068), .6), (g(960, 1140, 665, 1138), g(842, 1068, 562, 1068), .55), (g(905, 1195, 583, 1190), g(832, 1112, 532, 1128), .55))): galho("gola", f"pena{k + 2}", a, b, 1.35, 1.1, (0, .9), tex=(1, 3, 1))
galho("gola", "pena3p", g(1004, 1180, 708, 1196), g(955, 1138, 660, 1135), .85, None, (0, .4), tex=(1, 2, 1)); galho("gola", "pena4p", g(944, 1244, 604, 1240), g(903, 1193, 582, 1190), .8, None, (0, .4), tex=(1, 2, 1))

# ================================================== pescoço e tronco ====================================================
caixa("pescoco", "pescoco", -20.6, 20.6, 296, 392, 599, 648, tex=(4, 10, 5)); caixa("cabeca", "garganta", -28, 28, 326, 356, 588, 618, tex=(6, 4, 4))
caixa("peito", "ombros", -70.5, 70.5, 386.5, 436, 588, 674, tex=(12, 4, 7)); caixa("peito", "torax", -62, 62, 430, 545, 585.5, 672, tex=(13, 12, 7)); caixa("abdome", "ventre", -39, 39, 536, 612, 592.5, 666.5, tex=(8, 8, 6))
caixa("bacia", "bacia", -44, 44, 600, 652, 592, 668, tex=(9, 5, 8)); caixa("peito", "pele_ombro", 54, 67, 389, 406, 586.2, 599, tex=(1, 1, 1), par=True, tipo="sangue")
caixa("coracao", "coracao", -18, 18, 437, 500, 580, 600, tex=(4, 7, 2), tipo="sangue"); caixa("abdome", "coagulo1", -8, 18, 541, 576, 579.5, 600, tex=(3, 4, 2), tipo="sangue"); caixa("abdome", "coagulo2", 0, 18, 572, 584, 586, 600, tex=(2, 1, 2), tipo="sangue")
# a espinha e as costelas de trás
caixa("pescoco", "vertebra_p", -20.6, 20.6, 352, 392, 640, 654, tex=(4, 4, 1), tipo="osso")
for k in range(4): caixa("peito", f"vertebra{k}", -20.6, 20.6, 386 + 38 * k, 424 + 38 * k, 664, 676.5, tex=(4, 4, 1), tipo="osso"); caixa("peito", f"processo{k}", -10.6, 10.6, 399 + 31 * k, 417 + 31 * k, 672, 681, tex=(2, 2, 1), tipo="osso")
for k in range(2): caixa("abdome", f"vertebra{k + 4}", -20.6, 20.6, 536 + 36 * k, 574 + 38 * k, 660, 670.5, tex=(4, 4, 1), tipo="osso"); caixa("abdome", f"processo{k + 4}", -10.6, 10.6, 529 + 29 * k, 547 + 29 * k, 666, 675, tex=(2, 2, 1), tipo="osso")
for k, (y, x0, x1) in enumerate(((436, 18, 50), (463, 14, 49), (492, 14, 46), (520, 14, 44))): barra("peito", f"costela_t{k}", pt(x0, y - 4, 674), pt(x1, y + 3, 672), 1.95, 1.3, frente=(0, 0, 1), tex=(2, 4, 1), tipo="osso")
# as clavículas e as costelas da frente: cada uma vem do lado e dobra na quina
barra("peito", "clavicula", pt(1, 419.5, 565), pt(57, 407.5, 588), 2.35, 1.6, (0, .3), tex=(2, 7, 2), tipo="osso", frente=(0, 0, -1))
COST = ((19, 450, 559, 72, 460, 586, 451), (20, 478, 559, 72, 488, 586, 478), (15, 505.5, 560.5, 70, 515, 586, 507), (13, 528, 563, 65, 541, 582, 533))
for k, (xi, yi, zi, xo, yo, zo, yb) in enumerate(COST):
    i, o, b = pt(xi, yi, zi + 4), pt(xo - 3, yo, zo + 3), pt(xo - 3, yb, 622); barra("costelas", f"costela{k}a", i, o, 1.95, 1.6, (0, .55), tex=(2, 6, 2), tipo="osso"); barra("costelas", f"costela{k}b", o, b, 1.9, 1.55, (.3, 0), frente=(-1, 0, 0), tex=(2, 4, 2), tipo="osso")
# o cinto: quatro barras em V, a fivela na frente e a de trás
H = pt(64, 608, 632)
barra("bacia", "cinto_f", pt(14, 625, 578), pt(63, 607, 596), 2.1, 1.9, (.6, .5), tex=(2, 7, 2), tipo="osso"); barra("bacia", "cinto_l", pt(62, 607, 594), pt(62, 607, 666), 2.05, 1.8, (.4, .4), frente=(-1, 0, 0), tex=(2, 9, 2), tipo="osso"); barra("bacia", "cinto_t", pt(14, 621, 675), pt(63, 607, 664), 2.1, 1.9, (.6, .5), frente=(0, 0, 1), tex=(2, 7, 2), tipo="osso")
caixa("bacia", "fivela", -20.5, 20.5, 617, 651, 567, 582, tex=(4, 4, 2), tipo="osso"); peca("bacia", "fivela_p", Quadro(pt(0, 653, 574.2), (0, 0, 45)), (3.1, 3.1, 1.6), tex=(3, 3, 2), tipo="osso")
caixa("bacia", "fivela_t", -21, 21, 611, 652, 666, 681, tex=(4, 5, 2), tipo="osso"); peca("bacia", "fivela_tp", Quadro(pt(0, 653, 673.6), (0, 0, 45)), (3.1, 3.1, 1.6), tex=(3, 3, 2), tipo="osso")

# ================================================== ombreiras e espinhos ================================================
OM = Quadro(pt(96, 420, 641), (0, 0, 18.6))       # inclinada para fora
peca("ombreira", "ombreira1", OM.em((1.95, .35, 0)), (4.6, 7.7, 8.5), tex=(4, 7, 8), par=True, tipo="osso"); peca("ombreira", "ombreira2", OM.em((-2.3, -1.0, 0)), (6.8, 5.0, 7.9), tex=(7, 5, 8), par=True, tipo="osso")
def esp(osso_, nome, a, b, w, mais=(0, 0), tex=None): barra(osso_, nome, a, b, w, w, mais, tipo="espinho", tex=tex)
def f(xf, yf, lz): return pt((xf - 732) / 4, 60 + yf / 4, lz)
esp("espinho", "e1", g(1130, 1080, 813, 1085), g(985, 1318, 775, 1318), 3.15, (0, 1.0), tex=(3, 8, 3)); esp("espinho", "e1b", g(1178, 982, 843, 970), g(1130, 1082, 818, 1092), 2.05, (0, .6), tex=(2, 3, 2)); esp("espinho", "e1c", g(1239, 863, 871, 850), g(1184, 984, 848, 974), .9, (0, .5), tex=(1, 4, 1))
esp("ombreira", "e2", f(1312, 1210, 645), f(1212, 1332, 645), 1.95, (0, 1.2), tex=(2, 5, 2)); esp("ombreira", "e2b", f(1381, 1106, 646), f(1310, 1212, 645), .9, (0, .5), tex=(1, 4, 1)); esp("ombreira", "e2c", f(1232, 1250, 655), f(1180, 1320, 655), 1.7, (0, .8), tex=(2, 3, 2))
esp("ombreira", "e3", f(1346, 1344, 644), f(1250, 1398, 644), 1.7, (0, 1.2), tex=(2, 4, 2)); esp("ombreira", "e3b", f(1416, 1317, 644), f(1344, 1346, 644), .85, (0, .5), tex=(1, 3, 1))
esp("ombreira", "e4", f(1360, 1542, 640), f(1280, 1530, 640), 1.75, (0, 1.2), tex=(2, 3, 2)); esp("ombreira", "e4b", f(1452, 1554, 640), f(1358, 1541, 640), .9, (0, .5), tex=(1, 4, 1))

# ========================================================= braços =======================================================
barra("braco", "braco", pt(97, 440, 639), pt(134, 578, 640), 4.75, 6.6, (.3, 0), tex=(3, 9, 4)); barra("ante", "bracal", pt(132, 573, 644), pt(155, 648, 630), 4.0, 5.7, (1.0, 0), tex=(3, 6, 4), tipo="osso"); barra("ante", "punho", pt(153, 640, 629), pt(177, 727, 614), 3.35, 4.4, (.4, 0), tex=(3, 8, 4))
PAL = entre(pt(177, 722, 611), pt(202, 779, 600))[0]; barra("mao", "palma", pt(176, 720, 612), pt(202, 780, 599.5), 3.1, 7.2, (0, 0), tex=(3, 7, 7), tipo="mao")
def dedo(nome, pts, w, par_osso):
    """Três trechos: dois gomos e a garra, reta na ponta do segundo."""
    a, b, c, d = pts; barra(par_osso + "a", nome + "a", a, b, w, w, (1.0, .25), tex=(2, 5, 2), tipo="dedo"); barra(par_osso + "b", nome + "b", b, c, w - .15, w - .15, (.35, .1), tex=(2, 4, 2), tipo="dedo"); u = (c - b) / np.linalg.norm(c - b); v = (d - c) / np.linalg.norm(d - c); v = u * .6 + v * .4; barra(par_osso + "b", nome + "g", c, c + v / np.linalg.norm(v) * 4.3, 1.05, 1.05, (.5, 0), tex=(1, 4, 1), tipo="garra")
F3 = lambda xf, yf, lx: pt((xf - 715) / 3, 640 + yf / 3, 510 + lx / 4)       # um ponto medido no recorte das mãos (3x) da frente e na coluna do recorte do lado (4x)
dedo("dedo1", (F3(1322, 412, 272), F3(1364, 515, 218), F3(1312, 606, 187), F3(1232, 660, 166)), 1.85, "dedo1"); dedo("dedo2", (F3(1326, 420, 355), F3(1370, 520, 331), F3(1348, 622, 312), F3(1322, 706, 290)), 1.85, "dedo2"); dedo("dedo3", (F3(1324, 420, 444), F3(1368, 520, 437), F3(1336, 620, 436), F3(1290, 706, 438)), 1.85, "dedo3")
barra("polegara", "polegara", pt(177, 737, 576), pt(161, 758, 548), 1.95, 2.1, (.8, .3), tex=(2, 5, 2), tipo="dedo"); barra("polegarb", "polegarb", pt(160, 757, 547.5), pt(155, 792, 541), 1.85, 1.9, (.4, 0), tex=(2, 4, 2), tipo="dedo"); barra("polegarb", "polegarg", pt(155, 791, 541), pt(152, 819, 539), 1.0, 1.0, (.4, 0), tex=(1, 3, 1), tipo="garra")

# ========================================================== asas ========================================================
A0, A1, A2, A3 = pt(44, 424, 673), pt(114, 415, 682.5), pt(171, 545, 713.5), pt(180, 722, 729.5)
barra("asa", "asa0", A0, A1, 1.7, 2.2, (0, .4), frente=(0, 0, 1), tex=(2, 9, 2)); barra("asa1", "asa1", A1, A2, 2.05, 2.35, (.2, .3), tex=(2, 9, 2)); barra("asa2", "asa2", A2, A3, 2.0, 2.5, (.2, 0), tex=(2, 12, 2))
for k, (x, z, y) in enumerate(((172.5, 726, 765), (179, 731, 775), (185, 734, 762))): barra("unhas", f"unha_asa{k}", pt(x + 1.5, 718, z), pt(x, y, z + 2), .95, .95, tex=(1, 6, 1), tipo="garra_asa")
def membrana(osso_, nome, y0, y1, x0, x1, za, zb, zd, tex):
    """Folha sem espessura entre as alturas y0 e y1, do osso (a x1 do meio, em lz de za a zb) até x0, em lz zd, dentro do tronco: parada, a borda de trás some atrás dele."""
    a, b = pt(x1, y0, za - 5), pt(x1, y1, zb - 5); c = pt(x0, (y0 + y1) / 2, zd); u = c - (a + b) / 2; v = (a - b) / np.linalg.norm(a - b); u = u - v * (u @ v); L = np.linalg.norm(u); n = np.cross(u / L, v)
    peca(osso_, nome, Quadro((a + b) / 2 + u / 2, np.stack([u / L, v, n], 1)), (L, np.linalg.norm(a - b), .02), tex=tex, par=True, tipo="membrana")
par_de_ossos("mem1", "asa1", pt(172, 414, 681)); par_de_ossos("mem2", "asa2", pt(180, 546, 713)); membrana("mem1", "membrana1", 420, 552, 14, 172, 683, 715, 652, (19, 16, 1)); membrana("mem2", "membrana2", 540, 757, 10, 180, 712, 731, 655, (21, 26, 1))
barra("asa2", "tala", pt(112, 560, 712), pt(92, 705, 724), 1.2, .9, tex=(1, 14, 1))

# ========================================================= pernas =======================================================
JOE, JAR, TOR = pt(77, 812, 560), pt(76, 912, 664), pt(85, 1030, 621)
barra("coxa", "coxa", pt(47, 640, 628), pt(76, 806, 566), 4.6, 6.2, (.6, .4), tex=(3, 13, 4)); barra("canela", "canela", JOE, JAR, 4.7, 4.0, (0, 1.5), tex=(4, 11, 3)); barra("meta", "meta", pt(76, 906, 667), TOR, 4.5, 4.7, (.3, .6), tex=(3, 10, 3))
JO = Quadro(JOE, entre(JOE, JAR)[0].R); peca("canela", "joelheira1", JO, (7.3, 2.3, 5.5), (0, -1.7, -.35), tex=(7, 2, 5), par=True, tipo="osso"); peca("canela", "joelheira2", JO, (5.9, 2.8, 4.7), (0, .75, .12), tex=(6, 3, 5), par=True, tipo="osso")
peca("canela", "encaixe", JO, (3.8, 1.5, 3.5), (0, 2.75, -.35), tex=(4, 2, 4), par=True, tipo="osso"); peca("canela", "esporao_j", JO, (1.0, 2.6, 1.0), (0, 4.2, -.6), tex=(1, 3, 1), par=True, tipo="espinho")
barra("meta", "esporao1", pt(63, 916, 674), pt(59, 893, 686), 2.0, 2.0, (.9, 0), frente=(0, 0, 1), tex=(2, 3, 2), tipo="espinho"); barra("meta", "esporao2", pt(59, 895, 685), pt(56, 874, 693), 1.3, 1.3, (.3, 0), frente=(0, 0, 1), tex=(1, 3, 1), tipo="espinho")
caixa("pe", "tornozeleira", 57, 117, 1030, 1042, 585, 643, tex=(7, 2, 7), par=True); caixa("pe", "calcanhar", 60, 109, 1036, 1059.5, 582, 662.5, tex=(6, 3, 10), par=True)
for k, (x0, x1, z) in enumerate(((69, 72, 0), (89, 99, 0), (107, 123, 4))):
    p0, p1 = pt(x0, 1046.5, 594), pt(x1, 1047.5, 559 + z); barra("dedos", f"artelho{k}", p0, p1, 2.2, 2.5, (.6, 0), frente=(0, 1, 0), tex=(2, 5, 2)); u = (p1 - p0) / np.linalg.norm(p1 - p0); c0 = p1 + V(0, .1, 0); c1 = c0 + u * 3.2 + V(0, -1.0, 0); c2 = c1 + u * .35 + V(0, -1.75, 0); c2[1] = 0
    barra("dedos", f"unha{k}a", c0, c1, 1.05, 1.15, (.7, .3), frente=(0, 1, 0), tex=(1, 3, 1), tipo="garra"); barra("dedos", f"unha{k}b", c1 + V(0, .3, 0), c2, 1.0, 1.0, tex=(1, 2, 1), tipo="garra")
c0 = pt(80, 1046, 660); c1 = pt(79, 1046, 677); c2 = pt(78, 1052, 687.5); barra("pe", "unha_t1", c0, c1, 1.6, 1.5, (.3, .3), frente=(0, 1, 0), tex=(2, 2, 2), tipo="garra"); barra("pe", "unha_t2", c1 + V(0, .15, -.2), c2, 1.1, 1.15, frente=(0, 1, 0), tex=(1, 2, 1), tipo="garra"); barra("pe", "unha_t3", c2 + V(0, .35, 0), pt(78, 1062, 688.5), 1.0, 1.0, tex=(1, 1, 1), tipo="garra")

# ========================================================== saia ========================================================
def pano(o1, nome, cima, meio, baixo, larg, tex1, tex2, frente, par=False):
    """Um pano sem espessura em dois trechos."""
    for o, n, a, b, t in ((o1, "1", cima, meio, tex1), (o1 + "2", "2", meio, baixo, tex2)): barra(o, nome + n, a, b, larg, .02, par=par, frente=frente, tex=(t[0], t[1], 1), tipo="pano")
pano("saia_f", "pano_f", pt(0, 630, 580.5), pt(0, 790, 580), pt(0, 927, 580), 88 / S, (11, 19), (11, 17), (0, 0, -1)); pano("saia_t", "pano_t", pt(0, 630, 672), pt(0, 780, 700.5), pt(0, 935, 731), 98 / S, (12, 19), (12, 20), (0, 0, 1))
pano("saia_l", "pano_l", pt(54, 620, 616), pt(100, 780, 616), pt(149, 966, 616), 81 / S, (10, 20), (10, 23), (-1, 0, -.28), True); pano("saia_m", "pano_m", pt(45, 620, 654), pt(82, 780, 670), pt(125, 956, 685), 74 / S, (9, 20), (9, 22), (-.75, 0, .66), True)


# ================================================= sem faces no mesmo plano ===============================================
FOLHA = ("membrana", "pano")
def para_separar():
    par = lambda c: None if c["lado"] == 0 else c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")
    return [dict(nome=c["nome"], c=c["c"], M=rot(*c["rot"]), h=np.maximum(c["tam"], .02) / 2, faces=tuple("north south east west up down".split()), par=par(c)) for c in cubos if c["tipo"] not in FOLHA]


sys.path.insert(1, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from sem_conflito import separar
def _separado():
    """O resultado da separação, guardado num arquivo temporário enquanto as caixas não mudam."""
    import hashlib, pickle, tempfile
    cx = para_separar(); arq = os.path.join(tempfile.gettempdir(), "ucdm_scathrax_%s.pkl" % hashlib.sha1(pickle.dumps([(c["nome"], c["c"].tolist(), c["M"].tolist(), c["h"].tolist()) for c in cx])).hexdigest()[:16])
    if os.path.exists(arq): return pickle.load(open(arq, "rb"))
    m = separar(cx); pickle.dump(m, open(arq, "wb")); return m
if not os.environ.get("SEM_SEPARAR"):
    _mov = _separado()
    for c in cubos:
        if c["nome"] in _mov: m = _mov[c["nome"]]; c["c"] = c["c"] + rot(*c["rot"]) @ ((m["min"] + m["max"]) / 2 + m["anda"]); c["tam"] = c["tam"] + m["max"] - m["min"]
