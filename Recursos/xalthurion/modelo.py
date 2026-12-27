"""
Xal'Thurion: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente e de perfil, na mesma escala), em unidades de 4,2 pixels dela, que são
também os quadradinhos da textura: x para o lado, y para cima, z para as costas. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o que aponta
para a frente.

O que difere da imagem, a pedido do autor: a boca é a mesma quando fechada, mas o queixo abre e tem dentes de verdade; as mãos têm três dedos e um polegar, as patas
três dedos; as costas têm espinhos em pares no tronco e uma fileira só do lombo à cauda; a cauda acaba num ferrão com um par de espinhos de cada lado.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 4.2; X0, Z0, CHAO = 192.5, 490.0, 652.0; ALTURA = (CHAO - 147) / U; ESCALA = 12.4 / ALTURA          # centro da vista de frente e da de perfil; blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def px(l, y, z): """Um ponto medido na folha: pixels para o lado do meio, altura na folha e posição no perfil."""; return np.array([l / U, (CHAO - y) / U, (z - Z0) / U])
def eixos(cima, tras=(0, 0, 1)): """A base de uma peça em pé rumo a `cima`, com as costas para `tras`."""; d = uni(cima); t = np.array(tras, float); t = uni(t - d * (t @ d)); return np.stack([np.cross(d, t), d, t], 1)

INCL = 18.0; PEITO_R = rot(-INCL, 0, 0); PEITO_O = px(0, 300, 455)          # o tronco inclina para a frente
def no_peito(x, h, d): """Do eixo do tronco (pixels) para o modelo."""; return PEITO_O + PEITO_R @ (np.array([x, h, d], float) / U)
# braços direitos: ombro, cotovelo e pulso; e as pernas
OMBRO, COTOVELO, PULSO = px(65, 267, 456), px(106, 336, 471), px(139, 390, 432)
OMBRO_B, COTOVELO_B, PULSO_B = px(42, 338, 462), px(72, 385, 474), px(92, 410, 444)
QUADRIL_F, JOELHO_F, TORNOZELO_F = px(63, 478, 461), px(61, 552, 470), px(63, 627, 424)
QUADRIL_T, JOELHO_T, JARRETE, TORNOZELO_T = px(49, 498, 580), px(49, 556, 572), px(48, 592, 610), px(48, 632, 610)
QUEIXO = no_peito(0, 0, 0) * 0 + px(0, 250, 446); BOCA = px(0, 251, 400)
OLHOS = [(n, 1 + 4 * i) for i, n in enumerate("123")]          # a primeira linha de cada olho na testa, de cima para baixo


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "xalthurion"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); tronco(self); cabeca(self); bracos(self); pernas(self); cauda(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="ouro", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(float(v))) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def bloco(self, osso, nome, lat, y, z, **k):
        """Uma caixa reta, medida na folha: de um lado ao outro, de cima a baixo, da frente às costas."""
        a, b = px(lat[0], y[1], z[0]), px(lat[1], y[0], z[1]); self.caixa(osso, nome, (a + b) / 2, b - a, **k)
    def peito(self, osso, nome, x, h, d, R=None, **k):
        """Uma caixa no eixo inclinado do tronco, em pixels a partir do meio dele: lado, altura, fundura."""
        q = np.array([x, h, d], float); self.caixa(osso, nome, no_peito(*q.mean(1)), (q[:, 1] - q[:, 0]) / U, *euler(PEITO_R if R is None else PEITO_R @ R), **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta (tudo em unidades)."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(eixos(d, tras)), **k)
    def no(self, osso, nome, O, R, x, y, z, **k):
        """Uma caixa reta no eixo `R`, com a origem em `O` (em unidades)."""
        q = np.array([x, y, z], float); self.caixa(osso, nome, np.array(O, float) + R @ q.mean(1), q[:, 1] - q[:, 0], *euler(R), **k)
    def espinho(self, osso, nome, lat, base, ponta, larg, grosso=1.7, lado=1, raiz=3.0, abre=0, **k):
        """Espinho em degraus, com um lado reto: `base` e `ponta` (z, y) na folha; `larg` na base, em unidades; `lado`: +1 = o lado reto é o de trás; `abre`: quanto a ponta se afasta do meio."""
        a, b = px(lat, base[1], base[0]), px(lat + abre, ponta[1], ponta[0]); R = eixos(b - a); L = np.linalg.norm(b - a)
        for i, (y0, y1, w) in enumerate(((-raiz, .50 * L, 1), (.46 * L, .78 * L, .68), (.74 * L, L, .38))):
            w *= larg; e = .09 * i; z = (larg / 2 - w - e, larg / 2 - e) if lado > 0 else (-larg / 2 + e, w - larg / 2 + e); self.no(osso, f"{nome}{'abc'[i]}", a, R, (-grosso / 2 + e, grosso / 2 - e), (y0, y1), z, tipo="negro", **k)


def corpo(m):
    """O corpo de quatro patas: a frente, o lombo em gomos inclinados e a anca."""
    m.osso("corpo", None, px(0, 490, 490)); m.osso("tanga", "corpo", px(0, 440, 416)); m.osso("lombo", "corpo", px(0, 488, 512)); m.osso("anca", "lombo", px(0, 495, 556))
    m.bloco("corpo", "frente", (-43.5, 43.5), (437, 524), (420, 492), tipo="frente", tex=(21, 21, 17)); m.bloco("corpo", "ventre", (-41.5, 41.5), (518, 532), (429, 486), tipo="ventre", tex=(20, 3, 14))
    m.bloco("tanga", "tanga", (-26.5, 26.5), (426, 511), (411.5, 430), tipo="tanga", tex=(12, 20, 4))
    G = lambda g: rot(g, 0, 0)          # gomo inclinado: a parte de cima vai para trás
    def gomo(osso, nome, meio, g, x, h, d, **k): q = np.array([(-x, x), h, d], float) / U; m.no(osso, nome, px(0, *meio[::-1]), G(g), *q, **k)
    gomo("corpo", "gomo1", (505, 492), 20, 42.2, (-47, 46), (-34, 2), tipo="gomo", tex=(20, 22, 9)); gomo("corpo", "faixa1", (505, 492), 20, 42.6, (-6, 46.6), (1, 9), tipo="faixa", tex=(20, 13, 2)); gomo("lombo", "gomo1b", (505, 492), 20, 40.8, (-51, 45), (-6, 25), tipo="gomo", tex=(19, 23, 7))
    gomo("lombo", "gomo2", (530, 498), 17, 38.2, (-41, 39), (-14, 28), tipo="gomo", tex=(18, 19, 10)); gomo("lombo", "faixa2", (530, 498), 17, 38.7, (-23, 39.6), (0, 8.5), tipo="faixa", tex=(18, 15, 2))
    gomo("lombo", "gomo3", (548, 503), 9, 36, (-37, 38), (-16, 26), tipo="gomo", tex=(17, 18, 10))
    m.no("anca", "anca", px(0, 506, 579), G(4), (-33.6 / U, 33.6 / U), (-38 / U, 35 / U), (-28.5 / U, 28.5 / U), tipo="anca", tex=(16, 17, 14))


def tronco(m):
    m.osso("bacia", "corpo", px(0, 446, 456)); m.osso("cintura", "bacia", px(0, 432, 456)); m.osso("peito", "cintura", px(0, 368, 458)); m.bloco("bacia", "bacia", (-34.5, 34.5), (425, 470), (428, 488), tipo="miolo", tex=(16, 11, 14)); m.bloco("cintura", "miolo", (-30.5, 30.5), (336, 374), (437, 480), tipo="miolo", tex=(15, 9, 10))
    m.bloco("cintura", "cinto", (-37, 37), (418, 443), (426, 491), tipo="cinto", tex=(18, 6, 15)); m.bloco("cintura", "abdomen", (-33.6, 33.6), (364, 420), (430, 484), tipo="abdomen", tex=(16, 13, 13))
    p = m.peito
    p("peito", "torax", (-45, 45), (-44, 22), (-34, 34), tipo="torax", tex=(21, 16, 16)); p("peito", "dorso", (-42.5, 42.5), (-54, 20), (28, 38.5), tipo="dorso", tex=(20, 18, 3))
    p("peito", "alca", (27, 47.5), (18, 35.5), (-35.5, 37.5), dois=True, tipo="alca", tex=(5, 4, 17)); p("peito", "gola_t", (-27.6, 27.6), (18, 34.5), (27, 36.8), tipo="gola", tex=(13, 4, 2)); p("peito", "gola_f", (-27.6, 27.6), (17, 27), (-35, -26), tipo="gola", tex=(13, 2, 2)); p("peito", "gola_g", (-24, 24), (8, 19), (-38.5, -33), tipo="gola", tex=(11, 3, 1))
    # as duas placas do peito, abertas para os lados, e a faixa preta entre elas
    for s, l in ((1, "_d"), (-1, "_e")):
        G = rot(0, -5.5 * s, 0); c = np.array([30.6 * s, -5.5, -42.0]); O = no_peito(*c)
        m.caixa("peito", "placa" + l, O, np.array([50.0, 53.0, 27.0]) / U, *euler(PEITO_R @ G), tipo="placa", tex=(12, 13, 6)); m.cubos[-1]["lado"] = s
    p("peito", "esterno", (-7.5, 7.5), (-34, 21), (-47, -33), tipo="esterno", tex=(3, 13, 3))
    # costelas: dois arcos com faixa preta embaixo e o meio dourado; por baixo, os flancos
    for s, l in ((1, "_d"), (-1, "_e")):
        G = rot(0, 0, 9 * s) @ rot(0, 5 * s, 0); m.caixa("peito", "costela" + l, no_peito(29.5 * s, -41, -23), np.array([32.0, 20.0, 52.0]) / U, *euler(PEITO_R @ G), tipo="costela", tex=(8, 5, 12)); m.cubos[-1]["lado"] = s
    p("peito", "costela_m", (-17, 17), (-56, -30), (-43.5, 26), tipo="costela_m", tex=(8, 6, 16))
    p("peito", "flanco", (26.5, 43.6), (-73, -44), (-45.5, 18), dois=True, tipo="flanco", tex=(4, 7, 14)); p("peito", "flanco_t", (-39, 39), (-70, -46), (8, 28), tipo="flanco", tex=(18, 6, 5))
    # espinhos em pares nas costas: cinco pares, maiores no meio
    for i, (b, t, w, l) in enumerate((((472, 254), (471, 238), 4.0, 1), ((484, 262), (502, 236), 5.6, 1), ((492, 284), (527, 273), 5.6, -1), ((497, 308), (520, 305), 4.6, -1), ((499, 330), (514, 334), 3.6, -1))): m.espinho("peito", f"crista{i + 1}", 27 + (0, 5, 3, 1, 0)[i], b, t, w, 2.2, l, 4.2, (2, 5, 5, 3, 2)[i], dois=True)


def cabeca(m):
    m.osso("pescoco", "peito", px(0, 292, 448)); m.osso("cabeca", "pescoco", px(0, 258, 440)); m.osso("mandibula", "cabeca", QUEIXO)
    m.tubo("pescoco", "pescoco", px(0, 252, 438), px(0, 298, 452), 39 / U, 34 / U, tipo="pescoco", tex=(9, 11, 8))
    m.bloco("cabeca", "cranio", (-27.5, 27.5), (195, 250), (402, 450), tipo="cranio", tex=(13, 13, 11)); m.bloco("mandibula", "queixo", (-27.5, 27.5), (250, 262.4), (402, 450), tipo="queixo", tex=(13, 3, 11))
    # por dentro: a goela escura, a língua e os dentes, que somem um maxilar no outro quando a boca fecha
    m.bloco("cabeca", "goela", (-22, 22), (240, 259), (425, 447), tipo="goela", tex=(10, 5, 5)); m.osso("lingua", "mandibula", px(0, 251, 428)); m.bloco("lingua", "lingua", (-8.5, 8.5), (246.5, 253), (408.5, 430), tipo="lingua", tex=(4, 2, 5))
    d = 3.9          # dentes iguais e à mesma distância, presos na gengiva
    for i in range(3):
        x = 4.2 + i * 8.4; m.bloco("cabeca", f"dente_c{i}", (x - d / 2, x + d / 2), (247, 256.5), (404, 407.6), dois=True, tipo="dente", tex=(1, 2, 1))
    for i in range(3): z = 412.5 + i * 8.4; m.bloco("cabeca", f"dente_cl{i}", (21.4, 25), (247, 255.5), (z - d / 2, z + d / 2), dois=True, tipo="dente", tex=(1, 2, 1))
    m.bloco("mandibula", "dente_b0", (-d / 2, d / 2), (244.5, 253), (404.4, 408), tipo="dente", tex=(1, 2, 1))
    for i in range(1, 3): x = i * 8.4; m.bloco("mandibula", f"dente_b{i}", (x - d / 2, x + d / 2), (244.5 - 2.2 * (i == 2), 253), (404.4, 408), dois=True, tipo="dente", tex=(1, 2, 1))
    for i in range(2): z = 416.7 + i * 8.4; m.bloco("mandibula", f"dente_bl{i}", (21, 24.6), (245, 253), (z - d / 2, z + d / 2), dois=True, tipo="dente", tex=(1, 2, 1))
    # pálpebras: só existem com o olho fechado; cada uma cobre um olho inteiro
    u = 55 / 13
    for n, l in OLHOS: y = 195 + l * u; m.par(f"palpebra{n}", "cabeca", px(17.5, y, 402)); m.bloco(f"palpebra{n}", f"palpebra{n}", (27.5 - 5 * u, 27.5 - u + .3), (y - .4, y + 3 * u + .4), (399.6, 404), dois=True, tipo="palpebra", tex=(4, 3, 1))
    # chifres: cinco gomos que saem de lado e sobem
    P = [px(x, y, z) for x, y, z in ((22, 212, 425), (61, 223.5, 425), (90, 211.5, 426), (103, 192, 427), (103.5, 169, 427), (91.5, 149, 427))]; m.par("chifre", "cabeca", P[0]); T = ((26, 26), (22.5, 24), (19, 20), (15.5, 16), (11.5, 11.5)); C = (7, 7, 5, 6, 6)
    for i in range(5): m.tubo("chifre", f"chifre{i + 1}", P[i + 1], P[i], T[i][0] / U, T[i][1] / U, (.35 if i < 4 else 0, .7 if i else 0), dois=True, tipo="chifre", tex=(round(T[i][0] / U), C[i] + (2 if i == 0 else 0), round(T[i][1] / U)))


def mao(m, n, W, d, tras, k):
    """A mão no eixo do antebraço: as costas dela para fora, três dedos em leque que dobram para dentro e o polegar na borda da frente."""
    R = eixos(-np.array(d, float), tras); O = np.array(W, float); s = dict(dois=True, tipo="dedo"); L = 6.2 * k; q = lambda *v: O + R @ (np.array(v, float) * k)
    m.no("mao" + n, "palma" + n, O, R, (-3.55 * k, 3.65 * k), (-L, .9 * k), (-4.05 * k, 4.05 * k), dois=True, tipo="mao", tex=(7, 6, 9))
    for i, z in enumerate((-2.8, 0, 2.8)):
        a = q(.5, -5.8, z); r1 = R @ rot(11 * (1 - i), 0, 0) @ rot(0, 0, -14); L1, L2 = (4.8 + .5 * (i == 1)) * k, 5.6 * k; b = a - r1[:, 1] * L1; r2 = r1 @ rot(0, 0, -50); g = 1.22 * k
        m.par(f"dedo{n}{i + 1}", "mao" + n, a); m.no(f"dedo{n}{i + 1}", f"dedo{n}{i + 1}", a, r1, (-1.55 * k, 1.55 * k), (-L1 - .8 * k, .9 * k), (-g, g), tex=(3, 6, 3), **s)
        m.par(f"ponta{n}{i + 1}", f"dedo{n}{i + 1}", b); m.no(f"ponta{n}{i + 1}", f"ponta{n}{i + 1}", b, r2, (-1.45 * k, 1.62 * k), (-L2, .75 * k), (-g - .07, g + .07), tex=(3, 6, 3), **s)
    a = q(-1.3, -2.0, -3.6); r1 = eixos(R @ -uni((-.72, -.38, -.58)), R[:, 2]); L1, L2 = 4.4 * k, 5.2 * k; b = a - r1[:, 1] * L1; r2 = eixos(R @ -uni((-.18, -1, .06)), R[:, 2]); m.par("polegar" + n, "mao" + n, a); m.no("polegar" + n, "polegar" + n, a, r1, (-1.5 * k, 1.5 * k), (-L1 - .9 * k, .8 * k), (-1.5 * k, 1.5 * k), tex=(3, 6, 3), **s)
    m.par("polegarp" + n, "polegar" + n, b); m.no("polegarp" + n, "polegarp" + n, b, r2, (-1.58 * k, 1.58 * k), (-L2, 1.0 * k), (-1.58 * k, 1.58 * k), tex=(3, 6, 3), **s)
def bracos(m):
    m.par("braco", "peito", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO); D, k = uni(OMBRO - COTOVELO), dict(dois=True)
    m.tubo("braco", "ombro", OMBRO + D * 3.2, OMBRO - D * 7.6, 10.2, 11.4, tipo="ombro", tex=(9, 11, 11), **k); m.tubo("braco", "braco", OMBRO - D * 6, COTOVELO, 8.7, 9.8, (0, 1.6), tipo="braco", tex=(7, 11, 9), **k)
    m.tubo("antebraco", "antebraco", COTOVELO, PULSO, 9.7, 10.4, (1.7, -.4), tipo="ante", tex=(8, 15, 8), **k); mao(m, "", PULSO, uni(PULSO - COTOVELO), (0, 0, 1), 1.2)
    m.par("bracob", "peito", OMBRO_B); m.par("antebracob", "bracob", COTOVELO_B); m.par("maob", "antebracob", PULSO_B)
    m.tubo("bracob", "bracob", OMBRO_B, COTOVELO_B, 7.2, 8.4, (1.6, 1.5), tipo="abraco", tex=(6, 12, 7), **k); m.tubo("antebracob", "antebracob", COTOVELO_B, PULSO_B, 7.6, 7.9, (1.2, -.3), tipo="aante", tex=(7, 11, 7), **k); mao(m, "b", PULSO_B, uni(PULSO_B - COTOVELO_B), (0, 0, 1), .93)


def pernas(m):
    k = dict(dois=True); m.par("coxaf", "corpo", QUADRIL_F); m.par("canelaf", "coxaf", JOELHO_F); m.par("pef", "canelaf", TORNOZELO_F); m.par("dedosf", "pef", px(63, 645, 408))
    m.caixa("coxaf", "coxaf", px(62.5, 487, 460.5), np.array([39.0, 51.0, 51.0]) / U, rx=5, tipo="coxaf", tex=(9, 12, 12), **k); m.caixa("coxaf", "joelhof", px(60, 532, 465), np.array([34.4, 52.0, 42.0]) / U, rx=3.5, tipo="joelhof", tex=(7, 12, 9), **k)
    m.tubo("canelaf", "canelaf", JOELHO_F, TORNOZELO_F, 37.6 / U, 39.5 / U, (2.6, 1.0), tipo="canelaf", tex=(8, 19, 9), **k)
    m.bloco("pef", "pef", (42.5, 86.5), (621, 651.2), (402.5, 443.5), tipo="pe", tex=(10, 7, 10), **k); m.bloco("pef", "peitof", (44.5, 84.5), (618.8, 634), (400.8, 421), tipo="pe", tex=(9, 4, 5), **k)
    for i in range(3): x = 49.2 + 18.2 * i; m.bloco("dedosf", f"dedof{i + 1}", (x - 8.0, x + 8.0), (632.5, 652), (380, 409), tipo="negro", tex=(4, 5, 7), **k)
    m.par("coxat", "anca", QUADRIL_T); m.par("pernat", "coxat", JOELHO_T); m.par("canelat", "pernat", JARRETE); m.par("pet", "canelat", TORNOZELO_T); m.par("dedost", "pet", px(48, 645, 600))
    m.caixa("coxat", "coxat", px(49.5, 522, 577.5), np.array([34.5, 71.0, 54.0]) / U, rx=3, tipo="coxat", tex=(9, 17, 12), **k)
    m.tubo("pernat", "pernat", JOELHO_T, JARRETE, 32.6 / U, 33.5 / U, (1.6, 1.9), tipo="pernat", tex=(8, 13, 8), **k); m.tubo("canelat", "canelat", JARRETE, TORNOZELO_T, 30 / U, 33 / U, (1.7, .2), tipo="canelat", tex=(7, 11, 8), **k)
    m.bloco("pet", "pet", (31, 65), (629, 651.2), (590, 627.8), tipo="pe", tex=(8, 5, 9), **k); m.bloco("pet", "peitot", (32.5, 63.5), (626.6, 638), (588, 602), tipo="pe", tex=(7, 3, 3), **k)
    for i in range(3): x = 36.9 + 13.1 * i - 2; m.bloco("dedost", f"dedot{i + 1}", (x - 5.8, x + 5.8), (633.5, 652), (573, 599), tipo="negro", tex=(3, 4, 6), **k)


GOMOS = (((600, 511), (636, 526), 50, 22), ((632, 524.5), (657, 534.5), 38.5, 18), ((654, 533.5), (687, 540), 30.5, 14.6), ((684, 538), (718, 534), 23.5, 11.6), ((712, 533.5), (744, 517.5), 24.5, 10.2))
def cauda(m):
    """Cinco gomos cada vez mais finos com anéis pretos, e na ponta o ferrão com dois pares de espinhos; a fileira de espinhos do lombo segue por ela."""
    pai = "anca"; e = lambda o, n, b, t, w: m.espinho(o, n, 0, b, t, w, 1.55, 1, 2.6)
    for i, (a, b, alt, lat) in enumerate(GOMOS):
        A, B = px(0, a[1], a[0]), px(0, b[1], b[0]); m.osso(f"rabo{i + 1}", pai, A); pai = f"rabo{i + 1}"; f = uni(B - A); R = np.stack([(1, 0, 0), np.cross(f, (1, 0, 0)), f], 1); L = np.linalg.norm(B - A); h, l = alt / U / 2, lat / U
        m.no(pai, pai, A, R, (-l, l), (-h, h), (0, L), tipo="rabo" if i < 3 else pai, tex=(round(l * 2), round(alt / U), max(1, round(L))))
        for j, z in enumerate({0: (L - 1.35,), 1: (L - 1.55,), 2: (L * .42, L - 1.3), 3: (), 4: (0.0,)}[i]): m.no(pai, f"anel{i + 1}{j}", A, R, (-l - .16, l + .16), (-h - .16, h + .16), (z, z + 1.45), tipo="negro", tex=(round(l * 2), round(alt / U), 1))
    e("corpo", "fio1", (503, 440), (523, 416), 4.6); e("lombo", "fio2", (526, 453), (540, 434), 4.4); e("lombo", "fio3", (550, 465), (562, 449), 4.4); e("anca", "fio4", (575, 471), (584, 454), 3.8); e("anca", "fio5", (600, 473), (605, 466), 3.0)
    e("rabo1", "fio6", (621, 491), (634, 478), 4.0); e("rabo2", "fio7", (646, 509), (653, 498), 3.2); e("rabo3", "fio8", (670, 522), (674, 510), 3.0); e("rabo4", "fio9", (697, 525), (699, 515), 2.8)
    for i, (b, t, w) in enumerate((((720, 520), (722, 495), 3.2), ((737, 516), (757, 501), 3.0))): m.espinho("rabo5", f"farpa{i + 1}", 7.0 + 0 * i, b, t, w, 1.5, 1, 1.8, 14 - 2 * i, dois=True)
    m.osso("ferrao", "rabo5", px(0, 518, 743)); m.espinho("ferrao", "ferrao", 0, (742, 519), (774, 500), 3.6, 2.4, 1, 2.2)


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
def nu(m, fechado=False): """Só os cubos que aparecem: a pálpebra só existe com o olho fechado."""; return [i for i, c in enumerate(m.cubos) if fechado or c["tipo"] != "palpebra"]
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
