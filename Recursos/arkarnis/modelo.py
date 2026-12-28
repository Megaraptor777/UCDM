"""
Arkarnis: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente, de perfil, de cima e de baixo, as quatro na mesma escala), em unidades de
U pixels dela, que são também os quadradinhos da pele: x para o lado, y para cima, z para a cauda, com z = 0 entre os pés. Frente = -z; o lado direito dele é +x; um
giro em x positivo levanta o que aponta para a frente.

Aqui a boca está fechada, como quando ele está calmo; na imagem a mandíbula está a ABERTA graus. O que difere da imagem: os dentes são fileiras certas presas na
gengiva; cada garra é uma bainha mais larga do que o dedo e sai reta da ponta dele; as peças entram umas nas outras nas juntas; os espinhos das costas têm a espessura da
vista de cima (na de três quartos eles parecem folhas de papel); e o leque da cauda é igual dos dois lados e nasce dela.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 10.7; CEL = 10.7; Z0, CHAO, MEIO = 745.0, 952.0, 258.5; ESCALA = .0757          # blocos por unidade: 5,5 de altura (com os chifres) e 5,7 de comprimento
ABERTA = 24.1


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


def px(X, Y, x=0.0): """Um ponto do perfil da imagem (e quanto ele está para o lado), em pixels, para o modelo."""; return np.array((x / U, (CHAO - Y) / U, (X - Z0) / U))
# a cabeça tem os seus próprios eixos, inclinados como na imagem: `s` da ponta do focinho para trás e `h` do alto do focinho para baixo, em pixels
CAI = -8.3; _c, _s = math.cos(math.radians(CAI)), math.sin(math.radians(CAI))
def cab(s, h, x=0.0): return px(440.5 + s * _c - h * _s, 298.5 + s * _s + h * _c, x)
EIXO = cab(158.9, 45.7)          # a dobradiça da mandíbula: onde o queixo da imagem encontra a linha da boca
ABRE_BRACO = 31.0; TB = math.tan(math.radians(ABRE_BRACO))
def braco_x(Y): """Quanto o braço está para o lado, na altura Y."""; return 77.5 + (Y - 460) * TB
# as juntas do lado direito dele, em pixels: X e Y do perfil, e quanto estão para o lado (da vista de frente)
QUADRIL, JOELHO, JARRETE, TORNOZELO = px(806, 660, 84), px(738, 750, 96), px(796, 834, 86), px(758, 920, 95)
OMBRO, COTOVELO, PULSO = px(694, 474, braco_x(474)), px(727, 572, braco_x(572)), px(640, 611, braco_x(611))
ABRE = 22.0          # os pés apontam para fora
# o contorno das costas: por onde passam as linhas de cada peça (um ponto, em pixels, e a inclinação)
COSTAS = dict(nuca=((697.5, 340), 45), pescoco=((703, 357), 59), torax=((740, 402), 56), barriga=((819, 533), 60), quadril=((842, 576), 60.3), rabo1=((940, 767), 55), rabo2=((1005, 839), 41), rabo3=((1081.5, 882), 25.5), rabo4=((1176, 881), -1.8))
# os espinhos do meio das costas: nome, osso, peça em que nascem, ponta da coluna da frente (em pixels), para onde apontam (graus acima do horizonte), e, em quadradinhos, quanto cada coluna passa da primeira (e onde ela começa, se não chega à pele)
MEDIO = [("nuca1", "pescoco2", "nuca", (647, 264), 45, (0, 1)), ("nuca2", "pescoco2", "nuca", (683, 299.5), 38, (0, 1)), ("nuca3", "pescoco1", "pescoco", (716, 341), 30, (0, 1)), ("nuca4", "pescoco1", "pescoco", (742, 377.5), 33, (0, 1)),
         ("dorso1", "torax", "torax", (772, 396), 35, (0, 2.2, 3.2)), ("dorso2", "torax", "torax", (804, 428), 30, (0, 2.2, 3.2, (4.2, 1.2))), ("dorso3", "torax", "torax", (826, 471), 27, (0, 1.2, 3.3, (3.3, 1.2))),
         ("dorso4", "quadril", "barriga", (840, 516), 30, (0, 1, 2)), ("dorso5", "quadril", "barriga", (850, 559), 28, (0, 1)), ("dorso6", "quadril", "quadril", (868, 593), 28, (0, 0)), ("dorso7", "quadril", "quadril", (886, 625), 27, (0, 1)),
         ("cauda1", "rabo1", "rabo1", (912, 687), 30, (0, 1)), ("cauda2", "rabo1", "rabo1", (928, 728), 31, (0, 1)), ("cauda3", "rabo2", "rabo2", (950, 773), 50, (0, 1)), ("cauda4", "rabo2", "rabo2", (974, 802), 48, (0, 1)),
         ("cauda5", "rabo3", "rabo3", (1016, 839), 62, (0, 1)), ("cauda6", "rabo3", "rabo3", (1050, 855), 62, (0, 1)), ("cauda7", "rabo4", "rabo4", (1096.5, 863), 90, (0, 1)), ("cauda8", "rabo4", "rabo4", (1145.5, 862), 90, (0, 1))]
# as rachaduras: osso, dois pontos do perfil, e quanto estão para o lado
RACHAS = [("pescoco2", (632, 359), (640, 351), 42), ("pescoco2", (646.5, 373), (658, 362), 42), ("pescoco1", (656, 388), (666, 381.5), 48), ("pescoco1", (661.5, 413.5), (673.5, 406.5), 48), ("pescoco1", (672.7, 405.5), (680, 420), 48), ("torax", (697, 464), (711, 445), 70.5)]


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "arkarnis"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); pernas(self); bracos(self); espinhos(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(float(v))) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def pix(self, osso, nome, X, Y, x, w, h, d, cai=0.0, **k): """Uma caixa do perfil, em pixels: centro, largura, altura e fundura, e quanto ela gira em x (graus)."""; self.caixa(osso, nome, px(X, Y, x), (w / U, h / U, d / U), cai, **k)
    def tora(self, osso, nome, X, Y, g, comp, grossa, larga, x=0.0, **k):
        """Uma peça do tronco: o canto de cima e da frente do dorso (X, Y), a queda `g`, o comprimento ao longo dele, a grossura até o ventre e a largura."""
        c, s = math.cos(math.radians(g)), math.sin(math.radians(g)); self.pix(osso, nome, X + c * comp / 2 - s * grossa / 2, Y + s * comp / 2 + c * grossa / 2, x, larga, grossa, comp, g, **k)
    def vara(self, osso, nome, a, b, larga, funda, **k):
        """Uma caixa comprida de `a` até `b` (pontos do modelo): chifres, dedos e garras. O alto dela (y) aponta para `b`."""
        a, b = np.array(a, float), np.array(b, float); y = uni(b - a); x = np.array((1.0, 0, 0)); x = uni(x - y * (x @ y)); self.caixa(osso, nome, (a + b) / 2, (larga / U, np.linalg.norm(b - a), funda / U), *euler(np.stack([x, y, np.cross(x, y)], 1)), **k)


def corpo(m):
    """Da nuca à cauda, cada peça com a sua inclinação; nenhuma acaba onde a outra começa."""
    m.osso("corpo", None, QUADRIL * (0, 1, 1)); m.osso("quadril", "corpo", QUADRIL * (0, 1, 1)); m.osso("torax", "corpo", px(752, 548)); m.osso("pescoco1", "torax", px(698, 442)); m.osso("pescoco2", "pescoco1", px(666, 380))
    m.tora("quadril", "quadril", 842, 576, 60.3, 112, 125.5, 134); m.tora("quadril", "barriga", 805.5, 509.6, 60, 92, 121, 127)
    m.tora("torax", "torax", 740, 402, 56, 151, 128, 141)
    g = 66.5; c, s = math.cos(math.radians(g)), math.sin(math.radians(g)); X, Y = 637, 480          # o peito, mais em pé do que o dorso
    m.tora("torax", "peito", X + s * 90, Y - c * 90, g, 112, 90, 146)
    c2, s2 = math.cos(math.radians(56)), math.sin(math.radians(56))
    for i, (a, l) in enumerate(((27, 78), (62, 84), (98, 92), (131, 96))): m.tora("torax", f"costela{i + 1}", 740 + c2 * a + s2 * 1.6, 402 + s2 * a - c2 * 1.6, 56, 18.5, l, 149 + .9 * i, tex=(14, round(l / U), 2), tipo="costela")          # as costelas dão a volta pelas costas
    for i, a in enumerate((28, 52, 78)): m.tora("torax", f"esterno{i + 1}", X + c * a + s * 34, Y + s * a - c * 34, g, 16.5, 38, 39, x=57.3 - .7 * i, dois=True, tipo="costela", tex=(4, 4, 2))          # e, na frente, dobram a quina do peito
    m.tora("pescoco1", "pescoco", 703, 357, 59, 100, 96, 97); m.tora("pescoco1", "gola", 682, 351, 53, 52, 80, 82, tipo="gola"); m.tora("pescoco2", "nuca", 623.3, 265.8, 45, 105, 92, 85)
    for n, X, Y, g, comp, t, w, p, pai in (("rabo1", 862.6, 656.4, 55, 135, 85, 87, (846, 700), "quadril"), ("rabo2", 911, 757, 41, 125, 64, 68, (896, 778), "rabo1"), ("rabo3", 982, 834.6, 25.5, 110, 46, 55, (978, 858), "rabo2"), ("rabo4", 1066, 884.4, -1.8, 110.5, 37, 35, (1070, 902), "rabo3")): m.osso(n, pai, px(*p)); m.tora(n, n, X, Y, g, comp, t, w)


def cabeca(m):
    m.osso("cabeca", "pescoco2", px(612, 304)); m.osso("mandibula", "cabeca", EIXO); m.osso("lingua", "mandibula", cab(118, 48)); m.osso("palpebra", "cabeca", cab(113, 2))
    def cx(osso, nome, w, s, h, x=0.0, **k): m.caixa(osso, nome, cab(sum(s) / 2, sum(h) / 2, x), (w / U, (h[1] - h[0]) / U, (s[1] - s[0]) / U), CAI, **k)
    cx("cabeca", "focinho", 72, (0, 100), (0, 45.7), tex=(6, 4, 10)); cx("cabeca", "miolo", 95, (69.5, 132), (-10, 46.6), tex=(9, 5, 6)); cx("cabeca", "cranio", 109, (124, 166.5), (-10.6, 45.6), tex=(10, 5, 4))
    cx("cabeca", "ponte", 107, (77, 128), (-11.4, 1.5), tex=(10, 1, 5)); cx("cabeca", "face", 105.6, (91, 130), (23, 47.6), tex=(10, 2, 4))
    cx("cabeca", "testa", 35, (98, 143), (-21.6, -1), x=38, dois=True, tex=(3, 2, 4)); cx("cabeca", "coroa", 46, (108, 150), (-19.6, -4), tex=(4, 1, 4))
    cx("cabeca", "olho", 3.6, (99, 127), (1.5, 23.4), x=47.6, dois=True, tipo="olho", tex=(1, 2, 4)); cx("palpebra", "palpebra", 5, (98, 128), (.8, 24), x=42, dois=True, tipo="palpebra", tex=(1, 2, 3))          # a pálpebra fica guardada dentro do crânio: só sai dele, alargada, quando pisca
    cx("cabeca", "ceu", 62, (4, 100), (40, 46.4), tipo="gengiva", tex=(6, 1, 9)); cx("cabeca", "goela", 80, (104, 157), (38, 73), tipo="goela", tex=(7, 3, 5))
    # a mandíbula, por dentro do focinho na frente e da largura do crânio atrás
    cx("mandibula", "queixo", 60, (10, 95), (46.6, 74), tex=(6, 3, 8)); cx("mandibula", "queixada", 107, (81, 165), (46.2, 81), tex=(10, 3, 8)); cx("mandibula", "gengiva", 52, (14, 96), (45.8, 52), tipo="gengiva", tex=(5, 1, 8)); cx("lingua", "lingua", 27, (24, 122), (42.6, 50), tipo="lingua", tex=(3, 1, 9))
    # os dentes: um passo só dos dois lados; os de cima por fora do queixo, os de baixo por dentro do focinho
    d = dict(tipo="dente", tex=(1, 2, 1), dois=True)
    for i, k in enumerate((14, 21, 14, 13, 12)): s = 16 + 17 * i; cx("cabeca", f"dente_c{i}", 3.6, (s - 5, s + 5), (42, 45.7 + k), x=33.3, **d)
    for i, k in enumerate((16, 14, 13, 12, 11)): s = 24.5 + 17 * i; cx("mandibula", f"dente_b{i}", 3.6, (s - 5, s + 5), (46 - k, 49), x=25, **d)
    cx("cabeca", "dente_cf0", 9.6, (.9, 4.5), (42, 57), x=8.8, **d); cx("cabeca", "dente_cf1", 9.6, (.9, 4.5), (42, 69), x=26.4, **d); cx("mandibula", "dente_bf1", 9.6, (11, 14.6), (33, 49), x=21.5, **d); d.pop("dois"); cx("mandibula", "dente_bf0", 9.6, (11, 14.6), (34.5, 49), **d)
    # os chifres: o grande em três partes, o do meio em duas e o pequeno, atrás do queixo
    k = dict(dois=True, tipo="chifre")
    m.vara("cabeca", "chifre1", px(568, 272.8, 35), px(651, 223, 52), 31, 32, tex=(3, 9, 3), **k); m.vara("cabeca", "chifre2", px(638, 233, 51), px(715.5, 221.5, 69), 21, 21.5, tex=(2, 7, 2), **k); m.vara("cabeca", "chifre3", px(708.5, 226, 67.4), px(744.5, 181.5, 78), 19, 19.8, tex=(2, 5, 2), **k)
    m.vara("cabeca", "galho1", px(597, 301, 43), px(657, 296, 70), 21, 22, tex=(2, 6, 2), **k); m.vara("cabeca", "galho2", px(650, 298.5, 67.5), px(688, 275, 80.5), 19, 19.8, tex=(2, 4, 2), **k); m.vara("cabeca", "farpa", px(598, 327, 37), px(646, 342.5, 66), 19, 20.5, tex=(2, 5, 2), **k)


def pernas(m):
    k = dict(dois=True); m.par("coxa", "quadril", QUADRIL); m.par("canela", "coxa", JOELHO); m.par("tarso", "canela", JARRETE); m.par("pe", "tarso", TORNOZELO)
    m.pix("coxa", "coxa", 775, 698, 83, 62, 153, 85, 38.9, ry=-15, rz=2, **k); m.pix("canela", "canela", 760, 786, 88, 53, 123, 61, -36.4, ry=-11, **k); m.pix("tarso", "tarso", 779, 875, 89, 48, 110, 53.5, 26.9, ry=-11, rz=1, **k)
    m.pix("pe", "pe", 753, 934.2, 97, 57, 35.6, 72, 0, ry=-ABRE, tex=(5, 3, 7), **k)
    for i, (r, x, t, tx) in enumerate((((722, 122), 0, (683, 168), 0), ((716, 106), 0, (641, 123), 0), ((718, 86), 0, (654, 67), 0)), 1):          # três dedos em leque (o de fora, o do meio e o de dentro), com a garra na ponta
        a, b = px(r[0], 952, r[1]), px(t[0], 952, t[1]); f = uni(b - a); g = math.degrees(math.atan2(f[0], -f[2])); comp = np.linalg.norm(b - a) * U; n = f"dedo{i}"; m.par(n, "pe", a + (0, 14 / U, 0) + f * 6 / U)
        m.caixa(n, n, a + (0, (14 + .5 * i) / U, 0) + f * (comp - 24) / 2 / U, ((18.6 + .3 * i) / U, (26 + i) / U, (comp - 24) / U), 0, -g, tipo="dedo", tex=(2, 3, round((comp - 24) / U)), **k)
        m.caixa(n, f"garra{i}", a + (0, 15.5 / U, 0) + f * (comp - 16.5) / U, (21.6 / U, 31 / U, 33 / U), 0, -g, tipo="garra", tex=(2, 3, 3), **k)
    m.par("esporao", "pe", px(784, 930, 82)); m.vara("esporao", "esporao", px(772, 931, 87), px(797, 929, 76.5), 17, 17, tipo="dedo", tex=(2, 2, 2), **k); m.vara("esporao", "garra_e1", px(792, 928.6, 78.6), px(810, 932, 71), 19.4, 19.4, tipo="garra", tex=(2, 2, 2), **k); m.vara("esporao", "garra_e2", px(804, 929, 73.5), px(817, 946, 68), 16.4, 16.4, tipo="garra", tex=(2, 2, 2), **k)


def bracos(m):
    k = dict(dois=True); m.par("braco", "torax", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO)
    def reta(osso, nome, a, b, w, d, **q):
        """Um trecho do braço, no plano em que ele se abre para o lado."""
        R = rot(0, 0, ABRE_BRACO); a, b = px(*a, braco_x(a[1])), px(*b, braco_x(b[1])); v = R.T @ (b - a); m.caixa(osso, nome, (a + b) / 2, (w / U, np.linalg.norm(b - a), d / U), math.degrees(math.atan2(-v[2], -v[1])), 0, ABRE_BRACO, dois=True, **q)
    reta("braco", "braco", (691, 460), (731, 585), 43, 48); reta("antebraco", "antebraco", (734, 569), (630, 615.5), 41, 44)
    # a mão: a palma e, virados para baixo, os três dedos (o de dentro, o do meio e o de fora) e o polegar, cada um com a falange dobrada e a garra na ponta
    a, b = px(650, 607, braco_x(609)), px(592, 631, 182); m.vara("mao", "palma", a, b, 52, 46, tex=(5, 6, 4), **k)
    for n, r, j, p in ((1, (600, 618, 166), (560, 622, 166), (542, 655, 155)), (2, (600, 634, 184), (565, 655, 191), (553, 686, 184)), (3, (606, 642, 200), (590, 668, 213), (587, 700, 204)), (4, (622, 624, 164), (600, 630, 135), (586, 655, 118))):
        r, j, p = px(*r), px(*j), px(*p); u, v = uni(j - r), uni(p - j); L = np.linalg.norm(p - j) * U; o = f"dedinho{n}"; m.par(o, "mao", r + u * 5 / U)
        m.vara(o, o, r - u * 6 / U, j + u * 5 / U, 17.6 - .3 * n, 17.6 - .3 * n, tipo="dedinho", tex=(2, max(3, round(np.linalg.norm(j - r) + 1)), 2), **k); m.vara(o, f"falange{n}", j - v * 6 / U, j + v * (L - 20) / U, 15.2, 15.2, tipo="dedinho", tex=(2, 2, 2), **k)
        m.vara(o, f"unha{n}", p - v * 27 / U, p, 17.2, 17.2, tipo="garra", tex=(2, 3, 2), **k)


def coluna(m, osso, nome, o, d, n, l, cols, h0, esp, dois=False, w=CEL, tipo="espinho", lado=0.0, dentro=11.0):
    """Um espinho feito de colunas lado a lado: `o`, a quina de cima da ponta da primeira; `d`, para onde ele cresce; `n`, para onde vão as colunas; `l`, a espessura; `h0`, quanto a primeira sai da pele."""
    for i, k in enumerate(cols):
        t, base = k if isinstance(k, tuple) else (k, None); a = t * CEL; b = -h0 - dentro if base is None else base * CEL; c = o + (n * (i + .5) * w + d * (a + b) / 2) / U
        m.caixa(osso, f"{nome}_{i + 1}", c, (esp / U, (a - b) / U, w / U), *euler(np.stack([l, d, np.cross(l, d)], 1)), dois=dois, tipo=tipo, tex=(1, max(2, round((a - b) / CEL)), 1))


def espinhos(m):
    X = np.array((1.0, 0, 0))
    for nome, osso, peca, p, g, cols in MEDIO:
        (cx, cy), q = COSTAS[peca]; q = math.radians(q); h0 = (p[0] - cx) * math.sin(q) - (p[1] - cy) * math.cos(q); g = math.radians(g); d, n = np.array((0, math.sin(g), math.cos(g))), np.array((0, -math.cos(g), math.sin(g)))
        if nome[:5] != "cauda": o = "espinho_" + nome; m.osso(o, osso, px(p[0] - math.cos(g) * h0 + math.sin(g) * CEL, p[1] + math.sin(g) * h0 + math.cos(g) * CEL)); osso = o
        coluna(m, osso, "osso_" + nome, px(*p), d, n, X, cols, h0, 9.4)
    # as escápulas: dois pares, inclinados para fora
    c, s = math.cos(math.radians(56)), math.sin(math.radians(56)); fora = 47.0
    for i, (ao, x, cols, h) in enumerate(((22, 25, (0, 1.1), 26), (51, 33, (0, .5), 28)), 1):
        d = rot(0, 0, -fora) @ np.array((0, 1.0, 0)); R = rot(56, 0, 0); l, d, n = R @ rot(0, 0, -fora) @ X, R @ d, R @ np.array((0, 0, 1.0)); o = px(740 + c * ao, 402 + s * ao, x) + d * h / U; m.par(f"escapula{i}", "torax", px(740 + c * (ao + 10), 402 + s * (ao + 10), x)); coluna(m, f"escapula{i}", f"osso_escapula{i}", o, d, n, l, cols, h, 9.4, dois=True)
    # os esporões dos cotovelos, no plano do braço
    R = rot(0, 0, ABRE_BRACO); g = math.radians(27); d, n = R @ np.array((0, math.sin(g), math.cos(g))), R @ np.array((0, -math.cos(g), math.sin(g))); coluna(m, "antebraco", "osso_cotovelo", px(764, 543, braco_x(556)), d, n, R @ X, (0, -.35), 40, 9.4, dois=True)
    # a ponta da cauda, uma folha em pé, e o leque dos lados: três folhas de cada lado, deitadas e viradas um pouco para cima
    g = math.radians(17); d, n = np.array((0, math.sin(g), math.cos(g))), np.array((0, -math.cos(g), math.sin(g))); coluna(m, "rabo4", "osso_ponta", px(1221, 866), d, n, X, (0, 2.3, .1), 46, 4.4, w=9.2)
    for i, (z, alto, sobe, cols, h) in enumerate(((1102, 893, 32, (0, .8, 1.6), 16), (1132, 899, 20, (0, .85, 1.75), 17), (1166, 896, 26, (0, 1.1, 3.0), 24)), 1):
        R = rot(0, 0, sobe); a = math.radians(14); l = R @ np.array((0, 1.0, 0)); n0, d0 = R @ np.array((1.0, 0, 0)), np.array((0, 0, 1.0)); d = uni(d0 + n0 * .12); n = np.cross(d, l) if np.cross(d, l) @ n0 > 0 else -np.cross(d, l)
        for j, t in enumerate(cols): c0 = px(z + 11 + t * CEL, alto, 16.2) + n * (9.6 * j + 3) / U; L = (h + (3 if j == 2 else 0)); m.caixa("rabo4", f"osso_leque{i}_{j + 1}", c0, ((3.8, 5.4, 3.8, 5.4)[j] / U, L / U, 11 / U), *euler(np.stack([l, d, np.cross(l, d)], 1)), dois=True, tipo="espinho", tex=(1, 2, 1))
    for i, (osso, a, b, x) in enumerate(RACHAS, 1): a, b = px(*a, x + .1), px(*b, x + .1); m.vara(osso, f"racha{i}", a, b, 2.0, 3.2, dois=True, tipo="racha", tex=(1, 2, 1))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
