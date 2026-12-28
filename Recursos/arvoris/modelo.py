"""
Arvoris: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente e de perfil na mesma escala, de cima e de baixo a 0,855 dela), em unidades de
U pixels, que são também os quadradinhos da pele: x para o lado, y para cima, z para a cauda, com z = 0 entre os pés. Frente = -z; o lado direito dele é +x; um giro em x
positivo levanta o que aponta para a frente.

Aqui a boca está fechada, como quando ele está calmo; na imagem a mandíbula está a ABERTA graus. As folhas são lâminas finas recortadas pela textura (FOLHAS), como na
imagem, cada uma no seu osso, para balançar e se eriçar. O que difere da imagem: os dentes são fileiras certas presas na gengiva, as peças entram umas nas outras nas
juntas, as folhas são iguais dos dois lados e as da cauda têm a largura da vista de cima (na de frente elas saem maiores do que são).
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.6; Z0, CHAO, MEIO = 585.0, 626.0, 156.5; ESCALA = .0382          # blocos por unidade: 2,2 de altura (com a galhada) e 3,2 de comprimento
ABERTA = 7.5


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


def px(X, Y, x=0.0): """Um ponto do perfil da imagem (e quanto ele está para o lado), em pixels, para o modelo."""; return np.array((x / U, (CHAO - Y) / U, (X - Z0) / U))
# a cabeça tem os seus próprios eixos, inclinados como na imagem: `s` da ponta do focinho para trás e `h` do alto do focinho para baixo, em pixels
CAI = -4.5; _c, _s = math.cos(math.radians(CAI)), math.sin(math.radians(CAI))
def cab(s, h, x=0.0): return px(274.5 + s * _c - h * _s, 218 + s * _s + h * _c, x)
EIXO = cab(147, 30)          # a dobradiça da mandíbula: onde o queixo da imagem encontra a linha da boca
# as juntas do lado direito dele, em pixels: X e Y do perfil, e quanto estão para o lado (da vista de frente)
QUADRIL, JOELHO, JARRETE, TORNOZELO = px(602, 408, 50), px(570, 489, 57), px(609, 545, 56), px(594, 608, 55)
OMBRO, COTOVELO, PULSO = px(472, 402, 51), px(484, 449, 53), px(421, 478, 53)
ABRE = 5.0          # os pés apontam um pouco para fora
# as folhas: osso, onde a grade encosta (canto da frente e de baixo, em pixels do perfil), quanto estão para o lado, para onde correm (graus abaixo do horizonte, para trás), quanto a ponta de trás se abre para o lado, quanto elas tombam para
# fora, o passo da grade e o desenho: ver pintura.py para as cores; `.` é vazio. A última fileira é a raiz, por dentro do corpo
FOLHAS = dict(
    crista=("folha_crista", (298, 232), 0, -4, 0, 0, 8.3, """
........3..
.....2..4..
....34.33.4
...34323444
C.233232333
4C42233333x
DC323xxxxxx
xxxxxxxxxxx"""),
    barba=("folha_barba", (320.5, 295.5), 0, -11, 0, 0, 8.3, """
xxxxxxxx
22222223
.32.2323
..2..32.
.....4.."""),
    juba=("folha_juba", (411.5, 271), 34.4, -4, 19, 0, 8.1, """
334455...
4335665..
322344556
34544....
433222...
3455322..
35665432.
455424..2
3344443..
3444445.."""),
    nuca1=("folha_nuca1", (441, 301), 0, -14, 0, 0, 8.0, """
x.2...
xx.23.
xx23..
xx.23.
xx3233
xx23.."""),
    nuca2=("folha_nuca2", (452, 326), 0, 26, 0, 0, 8.3, """
.34..
x3455
xx44.
xxx.."""),
    dorso1=("folha_dorso1", (488, 345), 0, 15, 0, 0, 8.0, """
...33.
.12..2
12313.
321121
xxxxxx"""),
    dorso2=("folha_dorso2", (530, 357), 15, 15, 14, 30, 8.6, """
..33..
.33..3
2332.2
323322
xxxxxx"""),
    dorso3=("folha_dorso3", (566, 366), 0, 15, 0, 0, 8.0, """
...33.
.132..
3221.2
212321
xxxxxx"""),
    dorso4=("folha_dorso4", (613, 378), 15, 15, 14, 30, 8.6, """
..33..
.32...
32233.
231221
xxxxxx"""),
    cauda=("folha_rabo", (666, 400), 11, 9, 10, 30, 8.6, """
..34..
.43..3
3344.2
343232
xxxxxx"""),
    cotovelo=("folha_antebraco", (443.6, 509), 57, -26.5, 6, 0, 8.3, """
xxxxxxxxxx.
xxxxxxxxxx3
.432132343.
..43.323434
...4..5..5."""),
    cotovelo2=("folha_antebraco", (448, 498), 47, -26.5, -6, 0, 8.3, """
xxxxxxxxxx
xxxxxxxxxx
..32.23432
...4..43.."""),
    braco=("folha_braco", (478, 444), 58, -8, 14, 0, 8.6, """
x4...
x566.
xx565
x3445"""))
# a cauda em leque, da vista de cima: 16 quadradinhos de comprimento por 12 de largura; o miolo passa por dentro da cauda
LEQUE = """
..5..45..5......
.4..54..4..45...
44.3345.34.45...
3.42423.3.34.445
34232433434224..
xxxxxxxxxxx.....
xxxxxxxxxxx.....
34232433434224..
3.42423.3.34.445
44.3345.34.45...
.4..54..4..45...
..5..45..5......""".split()


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "arvoris"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); pernas(self); bracos(self); folhas(self)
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
    """Do pescoço à cauda, cada peça com a sua inclinação; nenhuma acaba onde a outra começa."""
    m.osso("corpo", None, QUADRIL * (0, 1, 1)); m.osso("quadril", "corpo", QUADRIL * (0, 1, 1)); m.osso("torax", "corpo", px(562, 402)); m.osso("pescoco1", "torax", px(462, 366)); m.osso("pescoco2", "pescoco1", px(430, 312))
    c, s = math.cos(math.radians(15)), math.sin(math.radians(15)); m.tora("torax", "torax", 462, 321, 15, 108, 106.5, 83, tex=(9, 12, 13)); m.tora("quadril", "quadril", 462 + 93 * c + .5 * s, 321 + 93 * s - .5 * c, 15, 96.5, 107.5, 81.6, tex=(9, 12, 11))
    m.tora("pescoco1", "pescoco", 454, 293, 57, 112, 68, 63, tex=(7, 8, 13)); m.tora("pescoco2", "nuca", 436, 246, 76, 104, 54, 55.4, tex=(6, 6, 12))
    for n, X, Y, g, comp, t, w, p, pai, tx in (("rabo1", 620, 379.4, 9, 94, 67, 61, (636, 415), "quadril", (7, 8, 11)), ("rabo2", 700, 402.4, -2, 90, 50.6, 43.4, (706, 428), "rabo1", (5, 6, 11)), ("rabo3", 780, 403.8, -14.5, 83, 39.6, 31, (786, 424), "rabo2", (4, 5, 10)), ("rabo4", 838, 391.8, -19.7, 104.5, 20.4, 28.4, (850, 398), "rabo3", (3, 2, 12))): m.osso(n, pai, px(*p)); m.tora(n, n, X, Y, g, comp, t, w, tex=tx)


def cabeca(m):
    m.osso("cabeca", "pescoco2", px(420, 254)); m.osso("bochecha", "cabeca", EIXO); m.osso("mandibula", "cabeca", EIXO); m.osso("lingua", "mandibula", cab(84, 38)); m.osso("palpebra", "cabeca", cab(103, 1))
    def cx(osso, nome, w, s, h, x=0.0, **k): m.caixa(osso, nome, cab(sum(s) / 2, sum(h) / 2, x), (w / U, (h[1] - h[0]) / U, (s[1] - s[0]) / U), CAI, **k)
    cx("cabeca", "focinho", 47, (0, 84), (0, 34), tex=(5, 4, 10)); cx("cabeca", "ponte", 50.4, (46, 90), (-9.5, 33.2), tex=(6, 5, 5)); cx("cabeca", "miolo", 66.6, (76, 118), (-17.6, 34.6), tex=(8, 6, 5)); cx("cabeca", "cranio", 71, (108, 143), (-20.6, 40.4), tex=(8, 7, 4))
    cx("cabeca", "olho", 5, (95, 111.6), (.9, 10.2), x=34.4, dois=True, tipo="olho", tex=(1, 1, 2)); cx("palpebra", "palpebra", 5, (93.6, 113), (0, 11.2), x=30.0, dois=True, tipo="palpebra", tex=(1, 1, 2))          # a pálpebra fica guardada dentro do crânio: só sai dele, alargada, quando pisca
    cx("cabeca", "ceu", 40, (4, 100), (28, 34.8), tipo="gengiva", tex=(5, 1, 11)); cx("cabeca", "goela", 52, (100, 139), (26, 52), tipo="goela", tex=(6, 3, 5)); cx("bochecha", "bochecha", 69.4, (77.4, 144.4), (24, 60.4), tex=(8, 4, 8))
    # a mandíbula, por dentro do focinho e da bochecha
    cx("mandibula", "queixo", 41, (9, 130), (35.4, 52.6), tex=(5, 2, 14)); cx("mandibula", "gengiva", 34, (13, 122), (34.6, 40), tipo="gengiva", tex=(4, 1, 12)); cx("lingua", "lingua", 17, (20, 98), (31.6, 38), tipo="lingua", tex=(2, 1, 9))
    # os dentes: um passo só dos dois lados; os de cima por fora do queixo, os de baixo por dentro do focinho
    d = dict(tipo="dente", tex=(1, 1, 1), dois=True)
    for i in range(5): s = 13 + 14.4 * i; cx("cabeca", f"dente_c{i}", 2.4, (s - 4, s + 4), (31, 43.4), x=21.8, **d)
    for i in range(5): s = 20.2 + 14.4 * i; cx("mandibula", f"dente_b{i}", 2.4, (s - 4, s + 4), (26.4, 38), x=18.6, **d)
    cx("cabeca", "dente_cf0", 8, (.8, 3.4), (31, 43.4), x=6.4, **d); cx("cabeca", "dente_cf1", 8, (.8, 3.4), (31, 43.4), x=19, **d); cx("mandibula", "dente_bf1", 8, (9.8, 12.4), (26.4, 38), x=13.4, **d); d.pop("dois"); cx("mandibula", "dente_bf0", 8, (9.8, 12.4), (26.4, 38), **d)
    # a galhada: o tronco grosso, a ponta comprida e o galho de baixo
    k = dict(dois=True, tipo="chifre"); m.par("galhada", "cabeca", px(406, 192, 23))          # osso próprio: nos filhotes ela ainda é pequena
    m.vara("galhada", "chifre1", px(396, 194.5, 20.5), px(442, 162.5, 36), 23, 32, tex=(3, 7, 4), **k); m.vara("galhada", "chifre2", px(428, 171.5, 31.5), px(476.5, 138, 47.4), 15, 17, tex=(2, 7, 2), **k); m.vara("galhada", "galho", px(432, 176, 34), px(469, 168.4, 45), 13.6, 15.4, tex=(2, 5, 2), **k)


def pernas(m):
    k = dict(dois=True); m.par("coxa", "quadril", QUADRIL); m.par("canela", "coxa", JOELHO); m.par("tarso", "canela", JARRETE); m.par("pe", "tarso", TORNOZELO)
    m.pix("coxa", "coxa", 582, 439.5, 55, 38, 112, 66.5, 18.5, ry=-ABRE, rz=4, tex=(4, 13, 8), **k); m.pix("canela", "canela", 589.5, 511.5, 56.6, 32.4, 86, 40, -36, ry=-ABRE, tex=(4, 10, 5), **k); m.pix("tarso", "tarso", 603, 578.5, 55.4, 29, 74, 33.5, 15.5, ry=-ABRE, tex=(3, 9, 4), **k)
    m.pix("pe", "pe", 594, 616.3, 55, 32.4, 19.2, 34, 0, ry=-ABRE, tex=(4, 2, 4), **k)
    for i, (r, x, t, tx) in enumerate((((589, 61), 0, (537, 92.5), 0), ((584, 53.5), 0, (523, 56.5), 0)), 1):          # os dois dedos do chão (o de fora e o do meio), com a garra que sai reta da ponta e desce
        a, b = px(r[0], 626, r[1]), px(t[0], 626, t[1]); f = uni(b - a); g = math.degrees(math.atan2(f[0], -f[2])); comp = np.linalg.norm(b - a) * U; n = f"dedo{i}"; m.par(n, "pe", a + (0, 9 / U, 0) + f * 6 / U)
        m.caixa(n, n, a + (0, (7.6 + 1.3 * i) / U, 0) + f * (comp - 15) / 2 / U, ((14.6 + .3 * i) / U, (15.2 + 1.0 * i) / U, (comp - 15) / U), 0, -g, tipo="dedo", tex=(2, 2, round((comp - 15) / U)), **k)
        m.caixa(n, f"garra{i}", a + (0, 11.8 / U, 0) + f * (comp - 11) / U, (9 / U, 9 / U, 22 / U), 0, -g, tipo="garra", tex=(1, 1, 3), **k); m.caixa(n, f"garra{i}p", a + (0, 5.2 / U, 0) + f * (comp - 4.5) / U, (7.6 / U, 10.4 / U, 7.6 / U), 0, -g, tipo="garra", tex=(1, 1, 1), **k)
    # a garra-foice, erguida do lado de dentro
    m.par("foice", "pe", px(571, 612, 45)); m.vara("foice", "foice", px(571, 616, 45), px(557.5, 586.5, 39.5), 12.6, 14.4, tipo="dedo", tex=(1, 4, 2), **k); m.vara("foice", "garra_f1", px(562, 594, 41), px(546.4, 584.4, 38), 10.8, 10, tipo="garra", tex=(1, 2, 1), **k); m.vara("foice", "garra_f2", px(552, 583.6, 38.8), px(537, 596, 36.6), 9.2, 9, tipo="garra", tex=(1, 2, 1), **k)


def bracos(m):
    k = dict(dois=True); m.par("braco", "torax", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO)
    m.vara("braco", "braco", px(482.5, 461, 53), px(471.5, 383, 51), 23.4, 32, tex=(3, 9, 4), **k); m.vara("antebraco", "antebraco", px(418, 480.4, 53.4), px(494.5, 442.6, 53.2), 26.4, 23.4, tex=(3, 10, 3), **k)
    # a mão: a palma verde atrás e, na frente dela, os três dedos, que se dobram para trás e acabam em garras
    m.vara("mao", "palma", px(414.4, 512, 53.4), px(425.6, 474, 53.4), 24, 10.4, tex=(3, 5, 1), **k)
    for n, (x0, x1, x2) in enumerate(((44.4, 37.2, 34.4), (53.4, 52.6, 52.2), (62.4, 69, 70)), 1):          # o de dentro, o do meio e o de fora
        r, j, p = px(419.4, 474, x0), px(407.4, 511.4, x1), px(419.6, 537, x2); v = uni(p - j); L = np.linalg.norm(p - j) * U; o = f"dedinho{n}"
        m.vara("mao", f"dorso_mao{n}", r, j, 9.4 - .1 * n, 10.4, tipo="dedinho", tex=(1, 5, 1), **k); m.par(o, "mao", j + v * 2 / U); m.vara(o, f"falange{n}", j - v * 4 / U, j + v * (L - 11) / U, 10.8 - .1 * n, 14.6, tipo="dedinho", tex=(1, 2, 2), **k); m.vara(o, f"unha{n}", p - v * 15 / U, p, 12 - .1 * n, 16, tipo="garra", tex=(1, 2, 2), **k)


def folhas(m):
    """As lâminas recortadas: só têm os dois lados, sem beiradas."""
    O = {}; pai = dict(crista="cabeca", barba="mandibula", juba="cabeca", nuca1="pescoco2", nuca2="pescoco1", dorso1="torax", dorso2="torax", dorso3="quadril", dorso4="quadril", cauda="rabo1", cotovelo="antebraco", braco="braco")
    for n, (osso, (X, Y), x, g, abre, tomba, w, mapa) in FOLHAS.items():
        L = mapa.split(); cols, lin = len(L[0]), len(L); assert all(len(l) == cols for l in L), (n, [len(l) for l in L])
        # `z` corre pelas colunas, `y` sobe pelas fileiras; o canto de baixo e da frente fica em (X, Y)
        R = rot(g, 0, 0) @ rot(0, abre, 0) @ rot(0, 0, -tomba); d, u, l = R @ (0, 0, 1.0), R @ (0, 1.0, 0), R @ (1.0, 0, 0); alto = (w if n in ("dorso1", "dorso3") or not tomba else w * 1.14); o = px(X, Y, x); c = o + (d * cols * w / 2 + u * lin * alto / 2) / U; dois = x > 0
        if osso not in O:
            raiz = {"crista": px(350, 215), "barba": px(350, 276), "juba": px(414, 232, 34), "cotovelo": px(470, 470, 52), "braco": px(486, 425, 56)}.get(n, o + (d * cols * w / 2 + u * w) / U); O[osso] = 1; (m.par if dois else m.osso)(osso, pai[n], raiz)
        m.caixa(osso, "f_" + n, c + (.1 * (n == "nuca2"), 0, 0), (.1, lin * alto / U, cols * w / U), *euler(np.stack([l, u, d], 1)), dois=dois, tipo="folha", tex=(1, lin, cols))
    g = -19.7; c, s = math.cos(math.radians(g)), math.sin(math.radians(g)); X, Y = 838 + 104.5 * c, 391.8 + 104.5 * s; m.osso("folha_leque", "rabo4", px(862, 398)); C = np.array((X, Y)) + np.array((-s, c)) * 13.6 + np.array((c, s)) * (46 - 151 / 2); m.caixa("folha_leque", "f_leque", px(*C), (12 * 9.2 / U, .1, 151 / U), g, tipo="leque", tex=(12, 1, 16))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
