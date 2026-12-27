"""
Megahorn: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente e de perfil, na mesma escala),
em unidades de 6,6 pixels dela (um quadradinho da pele): x para o lado, y para cima, z para as costas. Frente = -z; o lado direito dele é +x; um giro em x positivo
levanta o que aponta para a frente.

O modelo parado é a pose da imagem, com os élitros erguidos; em terra as animações os fecham sobre as costas, a pedido do autor. O que difere da imagem: a ponta das
lâminas, que era um pedaço torto e solto, afina em degraus até uma ponta reta (também a pedido); as asas de membrana, que a imagem não mostra, ficam dobradas dentro
dos élitros; e o punho sai inteiro do antebraço (é ele que voa no Míssil de Punho), deixando ver o bocal.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 6.6; D = 9000.0; ZC, YC = 2.4, 69.4; FX, FY, PX, PY = 289.0, 560.0, 768.0, 565.0          # unidade, distância da câmera (longe: sem perspectiva), onde ela mira e o meio das duas vistas
ALTURA = 139.2; ESCALA = 3.5 / ALTURA


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def eixos(cima, tras=(0, 0, 1)): """A base de uma peça em pé rumo a `cima`, com as costas para `tras`."""; d = uni(cima); t = np.array(tras, float); t = uni(t - d * (t @ d)); return np.stack([np.cross(d, t), d, t], 1)
def P(f, x, y):
    """Um ponto do modelo pela coluna na vista de frente e pelo lugar na de perfil, desfeita a perspectiva."""
    l = z = 0.0
    for _ in range(6): k = 1 - abs(l) / D; z = ZC + (x - PX) / U * k; l = (FX - f) / U * (1 + (z - ZC) / D)
    return np.array([l, YC + (PY - y) / U * (1 - abs(l) / D), z])


OMBRO, COTOVELO, PULSO = P(157, 755, 420), P(114, 783, 558), P(97, 724, 712)
QUADRIL, JOELHO, JARRETE, TORNOZELO = P(216, 757, 640), P(190, 700, 802), P(210, 789, 880), P(196, 748, 988)
PESCOCO, CABECA, ELITRO = P(289, 728, 385), P(289, 712, 358), P(245, 768, 316)
AZ, EL, ROLA = 26.0, 11.0, 30.0          # o élitro erguido: aberto para fora, para cima e tombado para fora
INCL = -22.0          # o tronco se inclina para a frente


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "megahorn"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; tronco(self); abdome(self); cabeca(self); elitros(self); bracos(self); pernas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="casca", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(float(v))) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def giro(self, osso, nome, c, tam, R, **k): self.caixa(osso, nome, c, tam, *euler(R), **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), desvio=(0, 0), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta; `desvio`: para fora e para trás do eixo."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; E = eixos(d, tras); self.caixa(osso, nome, (a + b) / 2 + E @ np.array([desvio[0], 0, desvio[1]]), (larg, np.linalg.norm(a - b), fund), *euler(E), **k)


def tronco(m):
    m.osso("corpo", None, P(289, 768, 628)); m.osso("barriga", "corpo", P(289, 768, 600)); m.osso("peito", "barriga", P(289, 762, 530))
    k = dict(dois=True); I = rot(INCL, 0, 0)
    # peito: o bloco de trás, as duas chapas do peitoral (cada uma virada para o meio, como uma quilha) e as costelas, em dois meios que se fecham para a cintura
    m.giro("peito", "torso", P(289, 757, 430), (29.2, 18.0, 18.0), I, tipo="torso", tex=(30, 18, 19))
    m.giro("peito", "peitoral", P(241, 706, 459), (15.6, 14.6, 8.6), I @ rot(0, -23, 0), tipo="peitoral", tex=(16, 15, 9), **k)
    m.giro("peito", "costela", P(249, 763, 508), (12.8, 10.6, 17.6), rot(0, 0, -4) @ rot(-16, 0, 0), tipo="costela", tex=(13, 11, 18), **k)
    # a gola: dois degraus na frente do pescoço, e o capuz atrás da cabeça
    m.caixa("peito", "gola", P(289, 694, 409), (9.4, 5.4, 6.0), 10, tipo="gola", tex=(9, 5, 6)); m.caixa("peito", "gola2", P(289, 705, 401), (17.4, 5.4, 8.0), 10, tipo="gola", tex=(17, 5, 8))
    m.caixa("peito", "capuz", P(289, 713, 352), (18.4, 12.4, 11.6), 0, tipo="capuz", tex=(18, 12, 12)); m.caixa("peito", "crista", P(289, 716.5, 334), (9.4, 10.0, 9.9), 0, tipo="crista", tex=(9, 10, 10))
    # as costas: a corcova e as duas abas que descem dela
    m.giro("peito", "corcova", P(289, 821, 398), (25.0, 12.4, 12.4), rot(-21, 0, 0), tipo="corcova", tex=(25, 12, 12)); m.giro("peito", "aba", P(247, 859, 481), (11.4, 15.2, 8.6), rot(-20, 0, 0), tipo="aba", tex=(11, 15, 9), **k)
    # os espinhos do ombro do tronco
    m.tubo("peito", "espinho_t", P(203, 734, 338), P(208, 736, 372), 2.0, 2.4, (0, 1.6), tipo="osso", tex=(2, 7, 2), **k); m.tubo("peito", "espinho_t2", P(195, 733, 316), P(203, 734, 342), 1.8, 2.1, (0, .8), tipo="osso", tex=(2, 5, 2), **k)
    # cintura listrada, os ossos da bacia e a placa da frente
    m.caixa("barriga", "cintura", P(289, 769, 566), (15.6, 13.6, 13.4), 3, tipo="cintura", tex=(16, 14, 13)); m.caixa("corpo", "bacia", P(289, 768, 622), (13.0, 11.0, 12.4), 0, tipo="bacia", tex=(13, 11, 12))
    m.giro("corpo", "ilio", P(232, 767, 604), (9.8, 4.6, 14.2), rot(0, 0, 33), tipo="osso", tex=(10, 5, 14), **k); m.giro("corpo", "ilio2", P(224, 769, 627), (9.0, 4.4, 13.0), rot(0, 0, 7), tipo="osso", tex=(9, 4, 13), **k)
    m.caixa("corpo", "placa", P(289, 728, 652), (10.4, 12.4, 7.4), 4, tipo="placa", tex=(10, 12, 7))
def abdome(m):
    """O abdome de besouro, atrás das pernas: quatro anéis que encolhem para baixo."""
    m.osso("abdome", "corpo", P(289, 790, 618)); m.osso("abdome2", "abdome", P(289, 806, 662)); m.osso("abdome3", "abdome2", P(289, 814, 698))
    for o, n, y, x, l, h, f, g in (("abdome", "anel1", 616, 805, 15.6, 6.2, 9.0, -7), ("abdome", "anel2", 645, 808, 15.0, 6.0, 10.2, -4), ("abdome2", "anel3", 676, 811, 13.8, 5.8, 9.6, -2), ("abdome3", "anel4", 703, 815, 12.2, 5.4, 8.2, 0), ("abdome3", "anel5", 723, 826, 9.0, 4.0, 4.6, 0)):
        m.caixa(o, n, P(289, x, y), (l, h, f), g, tipo="anel", tex=(round(l), round(h), round(f)))


def cabeca(m):
    m.osso("pescoco", "peito", PESCOCO); m.osso("cabeca", "pescoco", CABECA); m.osso("chifre", "cabeca", P(289, 646, 322))
    m.caixa("pescoco", "pescoco", P(289, 706, 389), (8.8, 7.0, 9.6), 12, tipo="junta", tex=(9, 7, 10))
    m.caixa("cabeca", "cranio", P(289, 681, 349.5), (12.0, 11.0, 12.0), tipo="cranio", tex=(12, 11, 12)); m.caixa("cabeca", "queixo", P(289, 639.5, 377), (11.6, 2.8, 2.4), tipo="queixo", tex=(12, 3, 2)); m.caixa("cabeca", "beico", P(272, 641.5, 364), (3.6, 2.2, 1.6), tipo="queixo", tex=(4, 2, 2), dois=True)
    k = dict(tipo="osso", dois=True)          # quatro chifres nas bochechas: a base, a dobra e a ponta
    for o, n, s, y in (("quel_c", "quel_c", 1, 339), ("quel_b", "quel_b", -1, 370)):
        a = P(248, 663, y); m.par(o, "cabeca", a); x = lambda f, dy, x_=663: P(f, x_, y - s * dy); g = -s * 5
        m.caixa(o, n + "1", x(236, 0), (4.4, 4.1, 3.0), g, tipo="osso", tex=(4, 4, 3), dois=True); m.tubo(o, n + "2", x(208, 7), x(226, -2), 3.1, 2.8, (0, 1.0), tex=(3, 3, 3), **k); m.tubo(o, n + "3", x(200, 31, 662 if s > 0 else 660), x(212, 9), 2.2, 2.6, (0, 1.0), tex=(2, 4, 3), **k)
    B, M, T = P(289, 643, 340), P(289, 610, 196), P(289, 627, 107); m.osso("chifre2", "chifre", M)          # o chifre: dois lances e o espinho da base, por onde sai o veneno
    m.tubo("chifre", "chifre1", M, B, 6.0, 5.3, (1.0, .6), tipo="chifre", tex=(6, 23, 5)); m.tubo("chifre2", "chifre2", T, M, 5.2, 4.4, (0, 1.2), tipo="chifre", tex=(5, 15, 4)); m.tubo("chifre", "espora", P(289, 623, 262), P(289, 612, 300), 3.0, 3.1, tipo="osso", tex=(3, 6, 3))


def elitros(m):
    """Cada élitro: duas chapas, a de baixo mais larga e curta; dentro, a asa dobrada em duas."""
    R = rot(0, AZ, 0) @ rot(-EL, 0, 0) @ rot(0, 0, -ROLA); m.par("elitro", "peito", ELITRO); k = dict(dois=True); em = lambda *v: ELITRO + R @ np.array(v, float)
    m.giro("elitro", "elitro_b", em(0, -1.3, 8.4), (15.4, 3.2, 19.0), R, tipo="elitro_b", tex=(15, 3, 19), **k); m.giro("elitro", "elitro_a", em(-.2, .6, 14.0), (13.4, 3.0, 25.4), R, tipo="elitro", tex=(13, 3, 25), **k)
    m.par("asa", "elitro", em(-3.0, -.7, 2.0)); m.par("asa2", "asa", em(0, -.7, 24.4))
    m.giro("asa", "asa1", em(0, -.6, 13.0), (12.4, .3, 23.0), R, tipo="asa", tex=(25, 1, 46), **k); m.giro("asa2", "asa2", em(0, -1.1, 13.6), (12.0, .3, 21.6), R, tipo="asa", tex=(24, 1, 43), **k)


def bracos(m):
    k = dict(dois=True); m.par("braco", "peito", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO); m.par("lamina", "antebraco", P(52, 752, 630)); O, C, W = OMBRO, COTOVELO, PULSO
    m.tubo("braco", "junta_o", P(162, 752, 408), P(150, 760, 462), 9.6, 11.0, tipo="junta", tex=(10, 8, 11), **k)
    m.tubo("braco", "ombreira", P(152, 749, 376), P(133, 757, 442), 10.0, 12.6, tipo="ombreira", tex=(10, 10, 13), **k); m.tubo("braco", "ombreira2", P(127, 754, 398), P(108, 763, 459), 9.7, 14.8, tipo="ombreira2", tex=(10, 10, 15), **k)
    m.tubo("braco", "no_f", P(162, 706, 428), P(155, 709, 455), 6.8, 2.8, tipo="osso", tex=(7, 5, 3), **k); m.tubo("braco", "no_t", P(158, 811, 404), P(148, 814, 440), 6.4, 2.2, tipo="osso", tex=(6, 5, 2), **k)
    m.tubo("braco", "espinho_o", P(121, 717, 336), P(135, 722, 376), 2.0, 2.0, tipo="osso", tex=(2, 6, 2), **k); m.tubo("braco", "espinho_o2", P(130, 754, 330), P(141, 757, 376), 2.0, 2.0, tipo="osso", tex=(2, 6, 2), **k)
    m.tubo("braco", "braco", O, C, 8.4, 9.0, (-4, -1.6), tipo="braco", tex=(8, 15, 9), **k)
    m.tubo("antebraco", "junta_c", C, W, 7.2, 8.4, (1.6, -4), tipo="junta", tex=(7, 6, 8), **k); m.tubo("antebraco", "espinho_c", P(94, 824, 546), P(100, 797, 570), 2.6, 3.2, tras=(0, 1, 0), tipo="osso", tex=(3, 5, 3), **k)
    m.tubo("antebraco", "manga", P(115, 777, 570), P(104, 752, 638), 11.0, 12.4, tipo="manga", tex=(11, 11, 12), **k); m.tubo("antebraco", "manga2", P(106, 757, 637), P(96, 728, 713), 13.2, 14.0, tipo="manga2", tex=(13, 12, 14), **k); m.tubo("antebraco", "bocal", P(98, 731, 706), P(97, 728, 716), 8.4, 9.0, tipo="bocal", tex=(8, 2, 9), **k)
    # a lâmina do antebraço: a bainha, a cunha do pulso e a folha, que afina em degraus
    m.tubo("lamina", "bainha", P(54, 760.5, 626), P(41, 727, 721), 3.4, 4.4, tipo="lamina", tex=(3, 15, 4), **k); m.tubo("lamina", "cunha", P(63, 738, 690), P(59, 718, 738), 3.0, 3.4, tipo="osso", tex=(3, 8, 3), **k)
    a, b = P(46, 727, 716), P(31, 660, 911); v = b - a
    for i, (p, q, l, f) in enumerate(((-.02, .60, 4.6, 2.1), (.57, .78, 3.3, 1.8), (.75, .90, 2.1, 1.5), (.87, 1.0, 1.0, 1.2))): m.tubo("lamina", f"folha{i + 1}", a + v * p, a + v * q, l, f, tipo="lamina", tex=(max(1, round(l)), max(2, round(30.6 * (q - p))), max(1, round(f))), **k)
    mao(m)
def mao(m):
    """O punho fechado: as costas da mão, a base, quatro dedos enrolados e o polegar por cima."""
    k = dict(dois=True); G = rot(12, 0, 5); O = P(103, 712, 742); em = lambda *v: O + G @ np.array(v, float)
    m.giro("mao", "dorso", em(3.7, 0, 0), (3.8, 11.8, 11.2), G, tipo="dorso", tex=(4, 12, 11), **k); m.giro("mao", "palma", em(-.8, 3.9, 0), (6.4, 4.0, 10.4), G, tipo="palma", tex=(6, 4, 10), **k); m.giro("mao", "vao", em(.1, 0, 0), (4.6, 6.0, 9.6), G, tipo="vao", tex=(5, 6, 10), **k)
    for i in range(4): z = -4.2 + 2.8 * i; m.giro("mao", f"dedo{i + 1}", em(-1.2, -3.9, z), (7.4, 3.8, 2.5), G, tipo="dedo", tex=(7, 4, 2), **k)
    m.giro("mao", "polegar", em(-5.0, .6, -1.6), (3.6, 7.2, 4.4), G @ rot(0, 0, -40), tipo="polegar", tex=(4, 7, 4), **k)


def pernas(m):
    k = dict(dois=True); m.par("coxa", "corpo", QUADRIL); m.par("perna", "coxa", JOELHO); m.par("canela", "perna", JARRETE); m.par("pe", "canela", TORNOZELO)
    m.tubo("coxa", "coxa", P(212, 772, 645), P(192, 694, 790), 11.5, 13.6, tipo="coxa", tex=(12, 24, 14), **k); m.tubo("coxa", "coxa_t", P(212, 813, 622), P(200, 750, 763), 8.6, 9.4, tipo="coxa_t", tex=(9, 23, 9), **k)
    m.tubo("perna", "junta_j", P(190, 694, 783), P(191, 704, 822), 7.0, 8.4, tipo="junta", tex=(7, 6, 8), **k); m.tubo("perna", "joelheira", P(189, 660, 780), P(188, 676, 829), 8.6, 4.2, tipo="osso", tex=(9, 8, 4), **k)
    m.tubo("perna", "perna", P(191, 712, 806), JARRETE, 7.8, 8.6, (.6, 2.4), tipo="perna", tex=(8, 17, 9), **k); m.tubo("perna", "espinho_j", P(231, 828, 836), P(221, 797, 861), 1.9, 2.0, tras=(0, 1, 0), tipo="osso", tex=(2, 6, 2), **k)
    m.tubo("canela", "canela", JARRETE, TORNOZELO, 7.0, 8.2, (1.8, .8), tipo="canela", tex=(7, 17, 8), **k)
    G = rot(0, -6, 0); O = P(196, 746.5, 1002); em = lambda *v: O + G @ np.array(v, float)
    m.giro("pe", "pe", em(0, 0, 0), (9.6, 6.6, 13.2), G, tipo="pe", tex=(10, 7, 13), **k); m.par("garra_t", "pe", em(0, -1.4, 6.2)); m.giro("garra_t", "garra_t", em(0, -1.32, 8.8), (4.0, 3.7, 6.6), G, tipo="garra", tex=(4, 4, 7), **k)
    for n, x, g, c in (("garra1", 2.7, -20, 0), ("garra2", -2.6, 5, 0)):
        Q = G @ rot(0, g, 0); a = em(x, 0, -5.4); m.par(n, "pe", a); m.giro(n, n + "a", a + Q @ np.array([0, -.47, -3.4]), (4.8, 5.5, 8.2), Q, tipo="garra", tex=(5, 6, 8), **k); m.giro(n, n + "b", a + Q @ np.array([0, -1.5, -8.0]), (4.4, 3.6, 3.2), Q, tipo="garra", tex=(4, 4, 3), **k)


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
def nu(m, fechado=False): """Os cubos que aparecem na pose da imagem."""; return [i for i, c in enumerate(m.cubos) if c["tipo"] != "asa"]
if __name__ == "__main__":
    m = Modelo(); Q = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = Q.max(0) - Q.min(0); print("unidades", Q.min(0).round(2), Q.max(0).round(2), "blocos", (d * m.escala).round(2))
    for c in m.cubos:
        if c["lado"] >= 0 and (cy := (c["c"][1] - (np.abs(rot(*c["rot"])[1]) @ c["tam"]) / 2)) < .6: print("  chão", c["nome"], round(cy, 2))
