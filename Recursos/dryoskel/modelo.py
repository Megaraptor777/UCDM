"""
Dryoskel: ossos e caixas do modelo. A imagem de referência traz frente, lado esquerdo e costas quase sem perspectiva, na mesma escala, e uma vista
grande de três quartos (referencia2.png): cada peça foi medida nelas em pixels. `pt(dx, y, lz)` junta as vistas num ponto do espaço: `dx` é a
distância ao meio do corpo na frente, `y` a altura e `lz` a coluna na vista do lado esquerdo. `p(x, y, lz)` faz o mesmo com a coluna da frente.

1 unidade = 1 texel da imagem: 106 do chão à ponta dos galhos, 8 blocos no jogo (ESCALA em exportar_modelo.py). Frente = -z; o lado esquerdo dele
é -x; o chão é y = 0.

O que difere da imagem: os dentes têm raiz e espaço igual, a boca é oca e a mandíbula abre, cada dedo e cada artelho acaba reto na própria ponta,
os raminhos de pixels soltos são ramos inteiros e as peças entram umas nas outras para nada se soltar nas animações.
"""
import math, os, sys
import numpy as np

S = 606 / 106                                                        # pixels por unidade
MEIO, CHAO, LZ0, COSTAS = 198.6, 688.0, 522.0, 803.6                 # o meio do corpo na frente, o chão, z = 0 à esquerda, o meio nas costas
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



def p(x, y, lz): return pt(MEIO - x, y, lz)
def placa(pai, nome, a, b, c, fundo, par=True, tex=None, tipo="pele", sobe=0):
    """Caixa cuja face da frente tem os cantos `a` (de dentro, em cima), `b` (de fora, em cima) e `c` (de dentro, embaixo); `fundo` para trás e `sobe` para a frente."""
    a, b, c = (np.array(v, float) for v in (a, b, c)); u = a - b; w = np.linalg.norm(u); u /= w; v = a - c; v -= u * (v @ u); h = np.linalg.norm(v); v /= h; n = np.cross(u, v)
    q = Quadro((b + a) / 2 - v * h / 2 + n * (fundo - sobe) / 2, np.stack([u, v, n], 1)); peca(pai, nome, q, (w, h, fundo + sobe), par=par, tex=tex, tipo=tipo); return q
def folha(pai, nome, a, b, larg, normal, par=True, tex=None):
    """Folha sem espessura de `a` (a raiz) a `b`, com `larg` de largura; `normal` é para onde ela olha."""
    a, b = np.array(a, float), np.array(b, float); q, n = entre(a, b, normal); peca(pai, nome, q, (larg, n, .02), par=par, tex=tex or (max(1, round(larg)), max(1, round(n)), 1), tipo="folha")


# ========================================================= ossos ========================================================
osso("corpo", None, pt(0, 436, 534)); osso("bacia", "corpo", pt(0, 436, 534)); osso("abdome", "corpo", pt(0, 420, 536)); osso("peito", "abdome", pt(0, 352, 540)); osso("coracao", "peito", pt(0, 314, 470))
osso("pescoco", "peito", pt(0, 238, 500)); osso("cabeca", "pescoco", pt(0, 205, 436)); osso("mandibula", "cabeca", pt(0, 232, 428)); par_de_ossos("galhada", "cabeca", pt(34, 178, 420)); par_de_ossos("veu", "cabeca", pt(34, 214, 420))
par_de_ossos("costelas", "peito", pt(56, 325, 535)); par_de_ossos("galho", "peito", pt(24, 232, 530)); par_de_ossos("copa", "peito", pt(18, 240, 552)); par_de_ossos("capa", "peito", pt(14, 266, 580)); osso("cortina", "peito", pt(0, 258, 580)); osso("cortina2", "cortina", pt(0, 318, 588))
par_de_ossos("ombreira", "peito", pt(88, 258, 530)); par_de_ossos("braco", "peito", pt(92, 262, 532)); par_de_ossos("ante", "braco", pt(124, 368, 558)); par_de_ossos("mao", "ante", pt(143, 510, 492))
D = {1: ((466, 562), (454, 595), (444, 622), (441, 646)), 2: ((481, 565), (477, 600), (473, 630), (472, 653)), 3: ((497, 566), (497, 598), (496, 624), (501, 650))}       # os dedos na vista do lado
DF = {1: ((53, 562), (51, 594), (72, 617), (100, 631)), 2: ((53, 564), (51, 597), (67, 624), (94, 645)), 3: ((53, 564), (51, 596), (60, 626), (80, 652))}                 # e na da frente
def dd(k, i): return p(DF[k][i][0], (DF[k][i][1] + D[k][i][1]) / 2, D[k][i][0])
for k in (1, 2, 3):
    for i, l in enumerate("abc"): par_de_ossos(f"dedo{k}{l}", "mao" if not i else f"dedo{k}{'abc'[i - 1]}", dd(k, i))
POL = (p(60, 512, 470), p(79, 531, 452), p(94, 562, 443), p(104, 591, 444))
for i, l in enumerate("abc"): par_de_ossos("polegar" + l, "mao" if not i else "polegar" + "abc"[i - 1], POL[i])
QUA, JOE, JAR, TOR = p(155, 424, 534), p(134, 519, 486), p(140, 584, 552), p(136, 657, 521)
par_de_ossos("coxa", "bacia", QUA); par_de_ossos("canela", "coxa", JOE); par_de_ossos("meta", "canela", JAR); par_de_ossos("pe", "meta", TOR); par_de_ossos("dedos", "pe", p(136, 668, 488))
osso("cipo", "abdome", pt(-20, 366, 489)); osso("cipo2", "cipo", pt(-26, 392, 490))

# ========================================================= cabeça =======================================================
caixa("cabeca", "capuz", -34, 34, 162, 213, 378.3, 441.7, tex=(12, 9, 11), tipo="musgo")
folha("veu", "veu", pt(34.7, 206, 410), pt(34.7, 291, 410), 63.4 / S, (-1, 0, 0), tex=(11, 15, 1))
caixa("cabeca", "focinho", -26, 26, 210, 223.5, 379.6, 432, tex=(9, 2, 9)); caixa("cabeca", "goela", -23, 23, 216, 240, 404, 434, tex=(8, 4, 5), tipo="escuro")
caixa("mandibula", "queixo", -26, 26, 247, 258.5, 386, 432, tex=(9, 2, 8)); caixa("mandibula", "queixo2", -21, 21, 256, 262, 389, 430, tex=(7, 1, 7)); caixa("mandibula", "goela2", -22.6, 22.6, 222, 249, 412, 434.5, tex=(8, 5, 4), tipo="escuro")
caixa("mandibula", "gengiva", -23.5, 23.5, 243.5, 249, 388, 430, tex=(8, 1, 7), tipo="escuro"); caixa("mandibula", "bochecha", 21, 26.4, 236, 252, 402, 433, tex=(1, 3, 5), par=True)
DT = ((4.2, 228.5, 4.2), (12.6, 237, 4.6), (21, 230, 4.2))
for k, (x, y, w) in enumerate(DT): caixa("cabeca", f"dente_c{k}", x - w / 2, x + w / 2, 219, y, 380.6, 385.6, tex=(1, max(2, round((y - 219) / S)), 1), par=True, tipo="dente")
for k, z in enumerate((393, 403)): caixa("cabeca", f"dente_cl{k}", 20.2, 25, 219, 231 - k * 2, z - 2.4, z + 2.4, tex=(1, 2, 1), par=True, tipo="dente")
caixa("mandibula", "dente_b0", -2.3, 2.3, 242, 252, 388.6, 393.4, tex=(1, 2, 1), tipo="dente")
for k, (x, y, w) in enumerate(((7.8, 239.5, 4.2), (15.6, 236.5, 4.2))): caixa("mandibula", f"dente_b{k + 1}", x - w / 2, x + w / 2, y, 252, 388.6, 393.4, tex=(1, 3, 1), par=True, tipo="dente")
for k, z in enumerate((398, 407)): caixa("mandibula", f"dente_bl{k}", 21.4, 25, 235 + k * 2, 250, z - 1.9, z + 1.9, tex=(1, 3, 1), par=True, tipo="dente")
# a galhada da cabeça
def ramo(osso_, nome, a, b, w, d=None, mais=(0, 0), giro=0, tex=None, tipo="pele"): barra(osso_, nome, a, b, w, d or w, mais, giro=giro, tex=tex, tipo=tipo)
G0, G1, G2, G3, G4 = p(165, 181, 415), p(140, 152, 426), p(132, 118, 430), p(134, 99, 434), p(141, 82, 436)
ramo("galhada", "g1", G1, G0, 4.0, 4.3, (.5, 0)); ramo("galhada", "g2", G2, G1, 3.1, 3.1, (0, 1.2)); ramo("galhada", "g3", G3, G2, 2.2, 2.2, (0, 1.1)); ramo("galhada", "g4", G4, G3, 1.35, 1.35, (0, .8))
I0, I1, I2 = p(147, 151, 428), p(158, 136, 436), p(167, 119.5, 440); ramo("galhada", "g5", I1, I0, 2.0, 2.0, (0, .6)); ramo("galhada", "g6", I2, I1, 1.4, 1.4, (0, .8))
O0, O1, O2 = p(138, 157, 427), p(107, 149, 428), p(95, 129, 428); ramo("galhada", "g7", O1, O0, 2.5, 2.5, (0, .6)); ramo("galhada", "g8", O2, O1, 1.6, 1.6, (0, .9))

# ==================================================== pescoço e tronco ===================================================
barra("pescoco", "pescoco", pt(0, 200.5, 424), pt(0, 247, 504), 10.4, 10.4, par=False, frente=(0, -1, 0), tex=(10, 16, 10), tipo="pele"); folha("pescoco", "raminhos", pt(15, 200, 465), pt(15, 163, 465), 44 / S, (-1, 0, 0), tex=(15, 13, 1))
placa("peito", "gola", p(196, 197.5, 493), p(133, 197.5, 511), p(196, 262, 464), 9.0, tex=(11, 12, 9))
barra("peito", "torax", pt(0, 214, 528), pt(0, 356, 552), 100 / S, 11.5, par=False, tex=(17, 25, 12)); barra("abdome", "ventre", pt(0, 338, 537), pt(0, 416, 537), 64 / S, 9.6, par=False, tex=(11, 14, 10))
PL = placa("peito", "peitoral", p(193, 274, 444), p(131, 256, 470), p(181, 320, 465), 7.5, tex=(11, 8, 8)); barra("peito", "esterno", pt(0, 262, 474), pt(0, 366, 515), 5.2, 6.5, par=False, tex=(5, 19, 8))
CQ = entre(pt(0, 293, 457), pt(0, 335, 474))[0]; peca("coracao", "coracao", CQ, (4.0, 7.3, 2.2), (0, 0, .3), tex=(4, 7, 2), tipo="gema"); peca("coracao", "coracao2", CQ, (5.8, 5.2, 1.7), (0, -.45, .3), tex=(6, 5, 2), tipo="gema")
for k, (i, o, b) in enumerate(((p(182, 331, 470), p(138, 341, 487), p(142, 318, 552)), (p(181, 352, 481), p(150, 363, 500), p(152, 345, 556)))):
    barra("costelas", f"costela{k}a", i, o, 2.5, 2.4, (.4, .9), frente=(0, -1, 0)); barra("costelas", f"costela{k}b", o, b, 2.5, 2.4, (0, 0), frente=(0, -1, 0)); c = b + (np.array(pt(18, (326, 350)[k], 574)) - b) * .62; barra("costelas", f"costela{k}c", b, c, 2.4, 2.3, (.8, 0), frente=(0, -1, 0))
# a espinha
E = [(198, 541), (216, 549), (237, 560), (262, 570), (293, 578), (320, 581), (346, 578), (372, 570), (396, 566)]
for k, ((y0, z0), (y1, z1)) in enumerate(zip(E, E[1:])):
    o = "abdome" if y0 > 350 else "peito"; barra(o, f"vertebra{k}", pt(0, y0, z0), pt(0, y1 - 5, z1 - 2 * np.sign(z1 - z0)), 3.0, 3.4, par=False, frente=(0, 0, 1), tex=(3, 3, 3)); barra(o, f"disco{k}", pt(0, y0 + 6, z0 - 4), pt(0, y1 + 6, z1 - 4), 5.6 if 1 <= k <= 4 else 2.2, 2.6, par=False, frente=(0, 0, 1), tex=(6 if 1 <= k <= 4 else 2, 4, 3))
# os galhos das costas
B0, B1, B2, B3 = pt(20, 236, 532), pt(83, 160, 559), pt(82, 127, 566), pt(116, 104, 590)
ramo("galho", "b1", B1, B0, 4.2, 4.2, (.4, 0)); ramo("galho", "b2", B2, B1, 3.3, 3.3, (0, 1.4)); ramo("galho", "b3", B3, pt(84, 131, 567), 1.0, 1.0, (0, 0)); ramo("galho", "b4", pt(82, 132, 601), pt(82, 160, 570), 1.1, 1.1); ramo("galho", "b5", pt(62, 167, 594), pt(64, 183, 565), 2.0, 2.0); ramo("galho", "b6", pt(62, 155, 610), pt(62, 170, 590), 1.0, 1.0)
ramo("galho", "b7", pt(96, 164, 560), pt(80, 162, 560), 1.0, 1.0); ramo("galho", "b8", pt(105, 156, 561), pt(95, 164.5, 560), 1.0, 1.0, (0, .3)); ramo("galho", "b9", pt(76, 110, 556), pt(78, 130, 560), 1.0, 1.0)
folha("peito", "leque", pt(15, 226, 530), pt(29, 134, 527), 4.4, (0, 0, -1), tex=(9, 32, 1))
# folhagem
folha("copa", "copa", pt(20, 246, 552), pt(139, 175, 618), 8.4, (0, 0, 1), tex=(15, 48, 1)); folha("capa", "capa", pt(12, 262, 578), pt(68, 322, 634), 7.6, (0, 0, 1), tex=(13, 30, 1))
folha("cortina", "cortina", pt(0, 256, 578), pt(0, 320, 589), 150 / S, (0, 0, 1), par=False, tex=(26, 11, 1)); folha("cortina2", "cortina2", pt(0, 318, 589), pt(0, 387, 592), 150 / S, (0, 0, 1), par=False, tex=(26, 12, 1)); folha("ombreira_d", "tufo", pt(-56, 248, 572), pt(-112, 246, 577), 30 / S, (0, 0, 1), par=False, tex=(5, 10, 1))
folha("cipo", "cipo1", pt(-26, 362, 488), pt(-20, 392, 490), 14 / S, (0, 0, -1), par=False, tex=(5, 11, 1)); folha("cipo2", "cipo2", pt(-20, 391, 490), pt(-16, 416, 493), 14 / S, (0, 0, -1), par=False, tex=(5, 9, 1))

# os quatro ocos com olhos, cada um no seu osso: fechar é achatar
def oco(osso_, pai, q, tam, w, h, x, y, tex):
    """Um oco de `w` por `h` na face da frente da peça de quadro `q`, onde a vista da frente mostra o ponto (x, y)."""
    f = q.p(0, 0, -tam / 2); n = q.R @ (0, 0, 1); a = pt(x - MEIO, y, 0); a = a + (0, 0, ((f - a) @ n) / n[2]); osso(osso_, pai, a); peca(osso_, osso_, Quadro(a, q.R), (w, h, .5), (0, 0, .12), tex=tex, tipo="olho")
ESPQ = lambda q: Quadro(q.c * (-1, 1, 1), np.diag([-1.0, 1, 1]) @ q.R @ np.diag([-1.0, 1, 1]))
oco("olho_pe", "peito", PL, 7.5, 4.0, 3.9, 242.6, 298, (6, 5, 1)); oco("olho_pd", "peito", ESPQ(PL), 7.5, 2.9, 2.9, 152, 282, (6, 5, 1))

# ======================================================== quadril =======================================================
caixa("bacia", "bacia", -32, 32, 413, 456, 500, 567, tex=(11, 7, 12)); caixa("bacia", "iliaco", 27, 53.5, 394.5, 430, 503, 565, tex=(5, 6, 11), par=True); barra("bacia", "chanfro", p(161, 401, 534), p(184, 419, 534), 2.6, 10.6, (0, 0), frente=(0, 0, -1), tex=(3, 5, 11))

# ===================================================== ombros e braços ==================================================
OM = placa("ombreira", "ombro", p(136.6, 243, 481), p(84, 231, 499), p(122, 306, 496), 12.0, tex=(9, 13, 12))
oco("olho_oe", "ombreira_e", OM, 12.0, 4.6, 4.4, 293.6, 272.5, (6, 5, 1)); oco("olho_od", "ombreira_d", ESPQ(OM), 12.0, 4.6, 4.4, 102.6, 272.5, (6, 5, 1))
ramo("ombreira", "o1", p(50, 227, 536), p(82, 247, 526), 2.6, 2.6, (0, 3)); ramo("ombreira", "o2", p(37, 195, 539), p(50, 229, 536), 1.75, 1.75, (0, .9))
ramo("ombreira", "o3", p(47, 240, 597), p(82, 251, 556), 2.6, 2.6, (0, 3)); ramo("ombreira", "o4", p(26, 213, 614), p(47, 241, 597), 1.4, 1.4, (0, .8)); ramo("ombreira", "o5", p(43, 257, 605), p(54, 244, 594), 1.0, 1.0); ramo("ombreira", "o6", p(35, 266, 613), p(44, 256, 604), .9, .9, (0, .2))
ramo("ombreira", "r1", pt(100, 283, 583), pt(49, 262, 572), 2.4, 2.4); ramo("ombreira", "r2", pt(131, 296, 591), pt(99, 283, 583), 1.8, 1.8, (0, .5)); ramo("ombreira", "r3", pt(150, 305, 600), pt(130, 296, 591), 1.0, 1.0, (0, .4))
barra("braco", "braco", p(104, 256, 526), p(77, 384, 558), 7.0, 7.6, tex=(7, 23, 8)); barra("ante", "ante1", p(69, 377, 559), p(65, 440, 528), 7.6, 8.4, frente=(-.14, 0, -.99), tex=(8, 12, 8)); barra("ante", "cotovelo", p(55, 337, 589), p(49, 440, 541), 2.8, 5.0, tex=(3, 19, 5)); barra("ante", "ante2", p(68, 428, 535), p(57, 510, 489), 7.0, 8.5, frente=(-.14, 0, -.99), tex=(7, 16, 9))
ramo("ante", "a1", p(24, 401, 560), p(48, 430, 536), 2.0, 2.0); ramo("ante", "a2", p(25, 377, 566), p(26, 403, 559), 1.6, 1.6, (0, .3)); ramo("ante", "a3", p(12, 364, 570), p(24, 378, 566), 1.0, 1.0, (0, .2)); ramo("ante", "a4", p(30, 447, 545), p(44, 449, 534), 1.3, 1.3); ramo("ante", "a5", p(20, 434, 551), p(31, 446, 545), .9, .9, (0, .2)); ramo("ante", "a6", p(34, 468, 527), p(44, 474, 518), 1.3, 1.3); ramo("ante", "a7", p(25, 459, 533), p(35, 468, 527), .9, .9, (0, .2))
PAL = entre(p(55, 504, 494), p(53, 566, 482))[0]; barra("mao", "palma", p(55, 503, 494), p(53, 563, 482), 4.7, 8.5, tex=(5, 11, 9))
for k in (1, 2, 3):
    for i, (l, w) in enumerate(zip("abc", (2.5, 2.35, 1.6))): barra(f"dedo{k}{l}", f"dedo{k}{l}", dd(k, i), dd(k, i + 1), w, w, (.9 if not i else .7, .15 if i < 2 else 0))
for i, (l, w) in enumerate(zip("abc", (3.7, 3.0, 1.9))): barra("polegar" + l, "polegar" + l, POL[i], POL[i + 1], w, w, (.6, .2 if i < 2 else 0))

# ========================================================= pernas =======================================================
barra("coxa", "coxa", p(154, 423, 530), p(134.5, 517, 488), 7.8, 8.6, tex=(8, 18, 9)); barra("canela", "canela", p(133, 512, 479), p(141, 589, 556), 6.7, 7.2, tex=(6, 18, 7)); barra("meta", "meta", p(141, 580, 552), p(136, 661, 519), 6.6, 7.0, (.9, 0), tex=(6, 15, 7))
caixa("pe", "tornozelo", 35.6, 91.6, 653.5, 664.5, 484.5, 542.5, tex=(10, 2, 10), par=True); caixa("pe", "sola", 44, 84, 660, 684, 487, 541, tex=(7, 4, 9), par=True)
for k, (a, b, c) in enumerate(((p(116, 672, 500), p(100, 671, 488), p(88, 686, 477)), (p(130, 672, 490), p(125, 671, 458), p(122, 686, 444)), (p(146, 672, 498), p(157, 671, 482), p(168, 686, 471)))):
    barra("dedos", f"artelho{k}a", a, b, 3.0, 2.9, (.3, .3), frente=(0, 1, 0), tex=(3, max(3, round(np.linalg.norm(a - b))), 3)); barra("dedos", f"artelho{k}b", b, c, 2.2, 2.3, (.8, 0), frente=(0, 1, 0), tex=(2, 4, 2))
barra("pe", "artelho_t1", p(136, 671, 538), p(135, 670, 557), 2.8, 2.7, (.3, .2), frente=(0, 1, 0)); barra("pe", "artelho_t2", p(135, 670, 557), p(134, 686, 569), 2.1, 2.1, (.7, 0), frente=(0, 1, 0), tex=(2, 4, 2))


# =================================== a Foice de Duas Lâminas: cresce do antebraço direito e só aparece durante o golpe ==================================
NA_IMAGEM = len(cubos)                                               # daqui em diante nada está na imagem
_e, _w = pt(-124, 368, 558), pt(-143, 510, 492); _u = (_w - _e) / np.linalg.norm(_w - _e); _f = V(0, 0, -1) - _u * -_u[2]; _f /= np.linalg.norm(_f); _p = np.cross(_f, _u); _p *= -np.sign(_p[0])        # ao longo do braço, para o lado do polegar e para dentro da palma
osso("foice", "mao_d", _w); osso("foice_raiz", "ante_d", _w - _u * 5); osso("fio_a", "foice", _w); osso("fio_b", "foice", _w)      # cada lâmina no seu osso: na Colheita só uma delas brilha
barra("foice", "haste", _w - _u * 3 - _p * 6.5, _w - _u * 3 + _p * 11.5, 3.0, 3.4, par=False, frente=_f, tex=(3, 18, 3), tipo="cabo"); barra("foice_raiz", "raiz", _w - _u * 24 - _p * 4.2 - _f * 1.5, _w - _u * 1.5 - _p * 5.2, 2.4, 3.0, par=False, frente=_f, tex=(2, 22, 3), tipo="cabo")
for k, o in enumerate((-5.5, 10.5)):
    q = _w - _u * 3 + _p * o - _f * .6
    for i, (g, n, l) in enumerate(((-24, 13, 6.4), (-6, 13, 7.4), (14, 12, 6.6), (34, 11, 5.2), (54, 10, 3.2))):
        g = math.radians(g); d = _u * math.cos(g) + _f * math.sin(g); h = _f * math.cos(g) - _u * math.sin(g); q2 = q + d * n; barra("fio_" + "ab"[k], f"lamina{k}{i}", q2, q, 2.4 - .45 * i, l, (0, 1.6 if i else 0), par=False, frente=h, tex=(1, round(n + (1.6 if i else 0)), max(2, round(l))), tipo="lamina"); q = q2


# ================================================= sem faces no mesmo plano ===============================================
FOLHA = ("folha",)
def para_separar():
    par = lambda c: None if c["lado"] == 0 else c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")
    return [dict(nome=c["nome"], c=c["c"], M=rot(*c["rot"]), h=np.maximum(c["tam"], .02) / 2, faces=tuple("north south east west up down".split()), par=par(c)) for c in cubos if c["tipo"] not in FOLHA]


sys.path.insert(1, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from sem_conflito import separar
def _separado():
    """O resultado da separação, guardado num arquivo temporário enquanto as caixas não mudam."""
    import hashlib, pickle, tempfile
    cx = para_separar(); arq = os.path.join(tempfile.gettempdir(), "ucdm_dryoskel_%s.pkl" % hashlib.sha1(pickle.dumps([(c["nome"], c["c"].tolist(), c["M"].tolist(), c["h"].tolist()) for c in cx])).hexdigest()[:16])
    if os.path.exists(arq): return pickle.load(open(arq, "rb"))
    m = separar(cx); pickle.dump(m, open(arq, "wb")); return m
if not os.environ.get("SEM_SEPARAR"):
    _mov = _separado()
    for c in cubos:
        if c["nome"] in _mov: m = _mov[c["nome"]]; c["c"] = c["c"] + rot(*c["rot"]) @ ((m["min"] + m["max"]) / 2 + m["anda"]); c["tam"] = c["tam"] + m["max"] - m["min"]
