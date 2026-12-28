"""
Sauronyx e Rusted: ossos e caixas (o corpo é o mesmo; só as peles mudam). As medidas são da imagem de referência (referencia.png: de frente, de perfil, de cima e de
baixo, as quatro na mesma escala), em unidades de 6 pixels dela, que são também os quadradinhos da pele: x para o lado, y para cima, z para a cauda, com z = 0 entre
os pés. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o que aponta para a frente.

Aqui a boca está fechada, como quando ele está calmo; na imagem a mandíbula está a ABERTA graus. Os espinhos são folhas finas, recortadas pela textura, em quadradinhos
de CEL pixels tirados do perfil da imagem (ver espinhos.py). O que difere da imagem: os espinhos do cotovelo estão nos dois braços (de frente ela os mostra soltos na
barriga); três dedos em cada mão; os dentes são fileiras certas presas na gengiva; as peças entram umas nas outras nas juntas; e os oito pares de espinhos das costas
nascem do flanco, como no perfil, no lugar e com o tamanho da vista de cima.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 6.0; CEL = 4.5; Z0, CHAO, MEIO = 697.0, 490.0, 212.0; ESCALA = .1495          # blocos por unidade: 9,1 de altura (com os espinhos) e 15,8 de comprimento
ABERTA = 20.9


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


def px(X, Y, x=0.0): """Um ponto do perfil da imagem (e quanto ele está para o lado), em pixels, para o modelo."""; return np.array((x / U, (CHAO - Y) / U, (X - Z0) / U))
# a cabeça tem os seus próprios eixos, inclinados como na imagem: `s` da ponta do focinho para trás e `h` do alto do focinho para baixo, em pixels
CAI = 13.0; _c, _s = math.cos(math.radians(CAI)), math.sin(math.radians(CAI))
def cab(s, h, x=0.0): return px(371 + s * _c + h * _s, 191 - s * _s + h * _c, x)
EIXO = cab(104, 38)          # a dobradiça da mandíbula
# as juntas do lado direito dele, em pixels: X e Y do perfil, e quanto estão para o lado (da vista de frente)
QUADRIL, JOELHO, JARRETE, TORNOZELO = px(706, 283, 60), px(682, 364, 61), px(728, 415, 61), px(717, 467, 61)
OMBRO, COTOVELO, PULSO = px(585, 290, 54), px(608, 331, 57), px(565, 368, 57)
ABRE = 9.0          # os pés e as pernas apontam um pouco para fora
# as folhas do meio das costas: nome, osso, pé (em pixels), quanto se inclina para trás, colunas, fileiras acima do pé
MEDIO = [("nuca1", "cabeca", (474, 154), 12, 3, 3), ("nuca2", "pescoco2", (484, 158), 17, 3, 7), ("nuca3", "pescoco2", (506, 157), 30, 5, 8), ("nuca4", "pescoco2", (528, 166), 44, 5, 8), ("nuca5", "pescoco2", (545, 177), 52, 4, 5),
         ("dorso1", "torax", (576, 206), 4, 4, 7), ("dorso2", "torax", (595, 210), 4, 5, 12), ("dorso3", "torax", (618, 213), 13, 7, 17), ("dorso4", "torax", (642, 218), 22, 8, 22), ("dorso5", "torax", (668, 222), 33, 8, 21), ("dorso6", "quadril", (693, 228), 43, 8, 17), ("dorso7", "quadril", (715, 235), 52, 7, 13), ("dorso8", "quadril", (737, 241), 51, 5, 9), ("dorso9", "quadril", (759, 246), 53, 4, 7),
         ("cauda1", "rabo1", (772, 257), 30, 3, 3), ("cauda2", "rabo1", (787, 261), 42, 4, 7), ("cauda3", "rabo1", (808, 266), 38, 3, 5), ("cauda4", "rabo2", (828, 272), 38, 3, 4), ("cauda5", "rabo2", (848, 276), 26, 3, 3), ("cauda6", "rabo3", (867, 281), 20, 3, 5), ("cauda7", "rabo3", (884, 281), 27, 4, 6),
         ("cauda8", "rabo4", (904, 288), 40, 4, 9), ("cauda9", "rabo4", (926, 295), 47, 5, 10), ("cauda10", "rabo4", (948, 304), 58, 4, 9), ("cauda11", "rabo5", (967, 320), 68, 3, 7), ("cauda12", "rabo5", (985, 333), 76, 2, 4)]
# os oito pares dos lados, os três da frente no flanco e os outros na beira das costas: osso, pé, quanto está para o lado, quanto cai para trás e para fora, colunas e fileiras
LADO = [("torax", (597, 227), 44, 19, 9, 4, 9), ("torax", (625, 233), 44, 37, 23, 4, 10), ("torax", (654, 239), 44, 44, 37, 4, 11), ("quadril", (678, 226), 25, 49, 36, 4, 11), ("quadril", (708, 233), 24, 43, 28, 4, 8), ("quadril", (737, 240), 23, 54, 32, 3, 6), ("rabo1", (772, 257), 22, 52, 22, 3, 4), ("rabo1", (797, 263), 21, 52, 22, 3, 3)]
# os três de trás de cada antebraço
COTOVELOS = [((611, 342), 76, 3, 5), ((603, 356), 80, 3, 7), ((590, 367), 104, 3, 7)]


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "sauronyx"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos, self.FOLHAS = [], [], {}; corpo(self); cabeca(self); pernas(self); bracos(self); folhas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(float(v))) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def pix(self, osso, nome, X, Y, x, w, h, d, cai=0.0, **k): """Uma caixa do perfil, em pixels: centro, largura, altura e fundura, e quanto as costas dela caem (graus)."""; self.caixa(osso, nome, px(X, Y, x), (w / U, h / U, d / U), cai, **k)


def corpo(m):
    """Do pescoço à cauda, cada peça com a sua inclinação; as de trás são sempre um pouco mais estreitas, e nenhuma acaba onde a outra começa."""
    m.osso("corpo", None, px(706, 283)); m.osso("quadril", "corpo", px(706, 283)); m.osso("torax", "corpo", px(664, 278)); m.osso("pescoco1", "torax", px(580, 250)); m.osso("pescoco2", "pescoco1", px(541, 220))
    m.pix("torax", "torax", 615.5, 271, 0, 89, 104, 104, 13.8); m.pix("quadril", "quadril", 706, 284.5, 0, 78, 96, 100, 13.4)
    m.pix("pescoco1", "pescoco1", 571, 247, 0, 72, 74.5, 76, 37.5); m.pix("pescoco2", "pescoco2", 524.6, 207.6, 0, 63, 70.5, 70, 31.7); m.pix("pescoco2", "nuca", 503.5, 180, 0, 57, 50, 46, 19)
    # o papo de veneno, um saco redondo debaixo da garganta: três camadas
    m.osso("papo", "pescoco2", px(496, 228)); m.pix("papo", "papo1", 492, 240, 0, 41, 22, 55, 14, tipo="papo"); m.pix("papo", "papo2", 490, 248, 0, 33, 22, 42, 12, tipo="papo"); m.pix("papo", "papo3", 491, 243, 0, 28, 15, 64, 14, tipo="papo")
    a = [("rabo1", 779, 292.5, 64.6, 74, 74, 10.3, (748, 288)), ("rabo2", 824, 299.5, 52, 57.5, 58, 6.2, (806, 297)), ("rabo3", 872, 303, 43, 44, 58, -.6, (849, 302)), ("rabo4", 924, 309, 30, 30.5, 63, 17.5, (898, 302)), ("rabo5", 969, 335, 21.5, 17, 62, 37, (948, 318))]
    for i, (n, X, Y, w, h, d, g, p) in enumerate(a): m.osso(n, "quadril" if i == 0 else f"rabo{i}", px(*p)); m.pix(n, n, X, Y, 0, w, h, d, g)


def cabeca(m):
    m.osso("cabeca", "pescoco2", px(494, 184)); m.osso("mandibula", "cabeca", EIXO); m.osso("lingua", "mandibula", cab(84, 42)); m.osso("palpebra", "cabeca", cab(82, 6))
    def cx(osso, nome, w, s, h, cai=0.0, x=0.0, **k): m.caixa(osso, nome, cab(sum(s) / 2, sum(h) / 2, x), (w / U, (h[1] - h[0]) / U, (s[1] - s[0]) / U), -CAI - cai, **k)
    cx("cabeca", "cranio", 67, (66, 112), (-14, 40), tex=(11, 9, 8)); cx("cabeca", "cachaco", 58, (104, 128), (-9, 34), tex=(10, 7, 4)); cx("cabeca", "focinho", 52, (0, 74), (0, 40), tex=(8, 7, 12)); m.caixa("cabeca", "ponte", cab(37, 6.6), (49 / U, 28 / U, 73 / U), -CAI - 11.0, tex=(7, 5, 12))
    cx("cabeca", "gengiva_c", 46, (3, 72), (38, 43), tipo="gengiva"); cx("cabeca", "goela", 52, (72, 101), (36, 57), tipo="goela")
    # as saliências: duas fileiras no focinho e uma sobrancelha em degraus de cada lado
    for i, (a, b, h) in enumerate(((12, 24, -25), (28, 46, -17.5), (33, 40, -23.5))): cx("cabeca", f"calo{i}", 7, (a, b), (h, 8 - 1.4 * i), x=12.5 + .5 * i, dois=True, tipo="calo")
    for i, (a, b, h, w) in enumerate(((57, 101, -18, 11), (63, 92, -24, 9.6), (69, 84, -29.5, 8.2))): cx("cabeca", f"brasa{i}", w, (a, b), (h, -6 + 1.5 * i), x=29.6, dois=True, tipo="calo")
    cx("palpebra", "palpebra", 3, (74, 91), (-3, 15), x=31.2, dois=True, tipo="palpebra", tex=(1, 3, 3))          # guardada dentro do crânio: só sai dele, alargada, quando pisca
    # a mandíbula, por dentro do focinho; o papo fica atrás dela
    cx("mandibula", "queixo", 43, (3.7, 68), (40.6, 61.5), tex=(6, 4, 11)); cx("mandibula", "queixada", 57, (62, 114), (37.5, 64.5), tex=(9, 5, 9)); cx("mandibula", "gengiva_b", 38, (5.6, 70), (37.6, 43), tipo="gengiva"); cx("lingua", "lingua", 24, (16, 84), (35.4, 41.5), tipo="lingua")
    # os dentes: um passo só dos dois lados; os de cima por fora do queixo, os de baixo por dentro do focinho
    d = dict(tipo="dente", tex=(1, 2, 1), dois=True)
    for i in range(6): s = 4.5 + 11.6 * i; k = (13.5, 13, 12, 11, 9.5, 8)[i]; cx("cabeca", f"dente_c{i}", 3.6, (s - 3, s + 3), (37, 39 + k), x=23.8, **d)
    for i in range(6): s = 11.5 + 11.0 * i; k = (12, 11.5, 11, 10, 9, 8)[i]; cx("mandibula", f"dente_b{i}", 3.6, (s - 2.9, s + 2.9), (43 - k, 43), x=19.0, **d)
    for i, x in enumerate((5.6, 15.4)): cx("cabeca", f"dente_cf{i}", 4.8, (.7, 3.3), (37, 50), x=x, **d); cx("mandibula", f"dente_bf{i}", 4.6, (4.4, 8), (33, 43), x=x * .84, **d)


def pernas(m):
    k = dict(dois=True); m.par("coxa", "quadril", QUADRIL); m.par("canela", "coxa", JOELHO); m.par("tarso", "canela", JARRETE); m.par("pe", "tarso", TORNOZELO)
    m.pix("coxa", "coxa", 701, 308.5, 63, 51, 122, 73, 15.5, ry=-ABRE, **k); m.pix("canela", "canela", 700.5, 385, 61, 44, 88, 44.5, -43, ry=-ABRE * .7, **k); m.pix("tarso", "tarso", 721.5, 439, 61, 38, 68, 40.5, 12.6, ry=-ABRE, tex=(6, 11, 7), **k)
    m.pix("pe", "pe", 717, 475.7, 61, 47, 23.4, 49, 0, ry=-ABRE, **k)
    o = px(712, 490, 61)
    for i, (x, dz, g, comp, w) in enumerate(((13.5, 0, 29, 47, 14), (0, 0, 3, 65, 15), (-13.5, 0, -28, 47, 13.5)), 1):          # três dedos em leque (o de fora, o do meio e o de dentro), com a garra na ponta
        R = rot(0, -g, 0); a = o + rot(0, -ABRE, 0) @ np.array((x, 0, dz)) / U; n = f"dedo{i}"; f = R @ np.array((0, 0, -1.0)); m.par(n, "pe", a + (0, 7 / U, 0) + f * 14 / U)
        m.caixa(n, n, a + (0, (8.2 + 1.0 * i) / U, 0) + f * (comp - 13) / 2 / U, (w / U, (16.4 + .6 * i) / U, (comp - 13) / U), 0, -g, tipo="dedo", tex=(2, 3, round((comp - 13) / U)), **k)
        m.caixa(n, f"garra{i}", a + (0, (9.6 + .25 * i) / U, 0) + f * (comp - 7.5) / U, ((w + 1.6) / U, (19.2 + .5 * i) / U, 17 / U), 0, -g, tipo="garra", tex=(3, 3, 3), **k)
    m.par("esporao", "tarso", px(724, 430, 43)); m.pix("esporao", "esporao", 727, 440, 39.5, 10.5, 28, 12, 10, rz=-22, tex=(2, 5, 2), **k); m.pix("esporao", "garra_e", 725, 456.5, 33, 11.8, 13, 13.4, 6, rz=-14, tipo="garra", tex=(2, 2, 2), **k)


def bracos(m):
    k = dict(dois=True); m.par("braco", "torax", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO)
    m.pix("braco", "braco", 595.5, 307.5, 55.5, 25, 63, 29.5, -26, **k); m.pix("antebraco", "antebraco", 588, 350.5, 57, 23.4, 66, 27, 49, **k); m.pix("mao", "palma", 562.5, 374, 57, 25, 21, 15.5, 12, **k)
    for i, (x, dz, g, comp, larg) in enumerate(((8, 0, 6, 37, 8.8), (-2.6, 0, -8, 39, 9), (-9.6, 5, -32, 33, 8.6)), 1):          # o de fora, o do meio e, virado para dentro, o polegar
        n = f"dedinho{i}"; a = px(560 + dz, 376, 57 + x); S = rot(16, 0, g); d = S @ np.array((0, -1.0, 0)); m.par(n, "mao", a)
        m.caixa(n, n, a + d * (comp / 2 - 6) / U, (larg / U, comp / U, 10.5 / U), 16, 0, g, tipo="dedinho", tex=(2, 5, 2), **k)
        G = S @ rot(-46, 0, 0); u = G @ np.array((0, -1.0, 0)); b = a + d * (comp - 9) / U; m.caixa(n, f"unha{i}", b + u * 5.5 / U, ((larg + 1.6) / U, 14 / U, 12.2 / U), *euler(G), tipo="garra", tex=(2, 2, 2), **k)
        H = G @ rot(-34, 0, 0); v = H @ np.array((0, -1.0, 0)); m.caixa(n, f"ponta{i}", b + u * 10 / U + v * 5 / U, ((larg - 1.5) / U, 12 / U, 8 / U), *euler(H), tipo="garra", tex=(1, 2, 1), **k)


def folhas(m):
    """Os espinhos: em cada folha a coluna 0 é a da frente e a fileira 0, a de cima; duas fileiras ficam dentro da pele."""
    ce = CEL / U
    for i, (n, pai, pe, g, col, cima) in enumerate(MEDIO):
        o = px(*pe); R = rot(g, 0, 0); m.FOLHAS["folha_" + n] = (np.array(pe, float), math.radians(g), col, cima); osso = pai if n.startswith("cauda") else "espinho_" + n
        if osso != pai: m.osso(osso, pai, o)
        m.caixa(osso, "folha_" + n, o + R @ np.array((0, (cima - 2) * ce / 2, 0)) + ((-.09, .09)[i % 2], 0, 0), (.1, (cima + 2) * ce, col * ce), g, tipo="folha", tex=(1, cima + 2, col))
    for i, (pai, pe, lado, tras, fora, col, cima) in enumerate(LADO, 1):
        o = px(*pe, lado); R = rot(0, 0, -fora) @ rot(tras, 0, 0); m.par(f"lateral{i}", pai, o); m.caixa(f"lateral{i}", f"folha_lado{i}", o + R @ np.array((0, (cima - 2) * ce / 2, 0)), (.1, (cima + 2) * ce, col * ce), *euler(R), dois=True, tipo="folha", tex=(1, cima + 2, col))
    for i, (pe, tras, col, cima) in enumerate(COTOVELOS, 1): o = px(*pe, 57); m.caixa("antebraco", f"folha_cot{i}", o + ((i - 2) * .08, 0, 0) + rot(tras, 0, 0) @ np.array((0, (cima - 2) * ce / 2, 0)), (.1, (cima + 2) * ce, col * ce), tras, dois=True, tipo="folha", tex=(1, cima + 2, col))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
