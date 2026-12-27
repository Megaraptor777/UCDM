"""
Bananossauro: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente, de perfil, do alto e por baixo, na mesma escala), em unidades de
8 pixels dela: x para o lado, y para cima, z para as costas. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o que aponta para a frente.

O que difere da imagem, a pedido do autor: a mandíbula de baixo também tem dentes, nos vãos dos de cima; e o pescoço continua em duas peças, mas a de baixo termina
rente à de cima, sem a quina clara solta no ar. As pálpebras só aparecem com o olho fechado.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.0; X0, Z0, CHAO = 195.0, 745.0, 804.0; ESCALA = 11.8 / (866 / U)          # meio da vista de frente, da de perfil e o chão; blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def px(l, x, y): """Um ponto da vista de perfil: pixels para o lado do meio, e a posição na folha."""; return np.array([l / U, (CHAO - y) / U, (Z0 - x) / U])
def eixos(cima, tras=(0, 0, 1)): """A base de uma peça em pé rumo a `cima`, com as costas para `tras`."""; d = uni(cima); t = np.array(tras, float); t = uni(t - d * (t @ d)); return np.stack([np.cross(d, t), d, t], 1)

QUADRIL, JOELHO, JARRETE, TORNOZELO = px(68, 716, 585), px(69, 744, 664), px(68.5, 711.5, 715.5), px(68.5, 732.5, 785)
OMBRO, COTOVELO, PULSO = px(64, 883, 592), px(65, 861, 641), px(66, 899, 684)
# cada banana da vela, da garupa para o ombro: raiz, junta e fim do corpo dela, meio do talo (na folha) e largura de perfil
VELA = (((684, 535), None, (651, 513.5), (643, 510.5), 18), ((703, 519), (688, 496), (658.5, 481), (648, 478.5), 21), ((726, 511), (704.5, 462.5), (675.5, 437.5), (662.5, 429.5), 27), ((756, 507), (736.5, 431.5), (709.5, 400.5), (697.5, 388.5), 29), ((788, 505), (778.5, 412), (759.5, 370.5), (750.5, 356.5), 30.5),
        ((819, 508), (829, 420), (821, 377), (815.5, 360), 30.5), ((848, 510), (867.5, 453), (871, 410), (870, 392.5), 29.5), ((886, 512), None, (898.7, 452.5), (902.3, 440), 21))
CAB_G = -13.5; CAB_O, CAB_R = px(0, 1080, 438), rot(CAB_G, 0, 0)          # a cabeça: a quina de cima da testa, inclinada para baixo
def na_cabeca(l, f, d): """Do eixo da cabeça (pixels: para o lado, para a frente da testa, para baixo do alto dela) para o modelo."""; return CAB_O + CAB_R @ (np.array([l, -d, -f], float) / U)
QUEIXO, BOCA = na_cabeca(0, -26, 55), na_cabeca(0, 118, 53)


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "bananosaurus"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); vela(self); cabeca(self); pernas(self); bracos(self); cauda(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="casca", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(float(v))) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def perfil(self, osso, nome, lat, meio, larg, alt, giro=0, **k):
        """Uma caixa medida na vista de perfil: meia largura (ou de-até), o meio na folha, comprimento, altura e quanto a frente sobe."""
        a, b = lat if isinstance(lat, tuple) else (-lat, lat); self.caixa(osso, nome, px((a + b) / 2, *meio), ((b - a) / U, alt / U, larg / U), giro, **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta (tudo em unidades)."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(eixos(d, tras)), **k)
    def cab(self, osso, nome, l, f, d, **k):
        """Uma caixa no eixo da cabeça, em pixels: lado, para a frente da testa, para baixo do alto."""
        l = l if isinstance(l, tuple) else (-l, l); self.caixa(osso, nome, na_cabeca(sum(l) / 2, sum(f) / 2, sum(d) / 2), ((l[1] - l[0]) / U, (d[1] - d[0]) / U, (f[1] - f[0]) / U), CAB_G, **k)


def corpo(m):
    m.osso("corpo", None, px(0, 716, 575)); m.osso("peito", "corpo", px(0, 822, 562))
    m.perfil("corpo", "anca", 62, (752, 571.5), 146, 130, 8, tipo="anca", tex=(15, 14, 17))
    m.perfil("peito", "torax", 51, (866, 563), 111, 122, 0, tipo="torax", tex=(12, 13, 12))
def vela(m):
    """Oito bananas em leque: cada uma gira na raiz, e as dobradas também na junta."""
    for i, (a, j, b, t, w) in enumerate(VELA, 1):
        pai = "corpo" if i <= 5 else "peito"; o = f"vela{i}"; A, B, T_ = px(0, *a), px(0, *b), px(0, *t); m.osso(o, pai, A); lat = (20.2 if w > 22 else 17.4) / U; n = max(3, round(w / 7.4)); lt = 15.4 if w > 22 else 11.8
        if j:
            J = px(0, *j); m.osso(o + "b", o, J); c = max(5, round(np.linalg.norm(A - J) * U / 9.4) + 1); m.tubo(o, f"banana{i}a", J, A, lat, w / U, (.5, 1.2), tipo="banana_a", tex=(3, c, n)); o += "b"
            m.tubo(o, f"banana{i}b", B, J, lat + .14, w * .99 / U, (0, .55), tipo="banana_b", tex=(3, max(4, round(np.linalg.norm(B - J) * U / 8.2)), n))
        else: m.tubo(o, f"banana{i}b", B, A, lat, w / U, (0, 1.2), tipo="banana_b", tex=(3, max(4, round(np.linalg.norm(B - A) * U / 8)), n))
        d = uni(T_ - B); m.tubo(o, f"cabinho{i}", T_, B, (lt - 1.8) / U, (lt - 1.4) / U, (0, .3), tipo="cabinho", tex=(2, 2, 2)); m.tubo(o, f"talo{i}", T_ + d * lt * .52 / U, T_ - d * lt * .52 / U, lt / U, (lt + .5) / U, tipo="talo", tex=(2, 2, 2))


def cabeca(m):
    m.osso("pescoco", "peito", px(0, 905, 550)); m.osso("nuca", "pescoco", px(0, 957, 510)); m.osso("cabeca", "nuca", na_cabeca(0, -58, 48)); m.osso("mandibula", "cabeca", QUEIXO); m.osso("lingua", "mandibula", na_cabeca(0, 2, 58)); m.osso("chifre", "cabeca", na_cabeca(0, -62, 10)); m.osso("chifreb", "chifre", px(0, 980, 407))
    m.perfil("pescoco", "pescoco", 36.5, (927.5, 541.5), 102, 77, 28, tipo="pescoco", tex=(8, 8, 11)); m.perfil("nuca", "nuca", 31, (990, 495), 98, 76, 52, tipo="nuca", tex=(7, 8, 11))
    c = m.cab; c("cabeca", "cranio", 38, (-82, 0), (0, 77), tipo="cranio", tex=(8, 8, 8)); c("cabeca", "focinho", 27, (-3, 127), (11.5, 50), tipo="focinho", tex=(5, 4, 13)); c("cabeca", "gengiva_c", 26.3, (-3, 126.2), (48, 54.6), tipo="gengiva", tex=(5, 1, 13)); c("cabeca", "goela", 23, (-14, 2), (44, 72), tipo="goela", tex=(5, 3, 2))
    c("mandibula", "queixo", 26.8, (-24, 120), (54.8, 75.4), tipo="queixo", tex=(5, 2, 15)); c("mandibula", "gengiva_b", 25.6, (-20, 119.2), (52.2, 57), tipo="gengiva", tex=(5, 1, 14)); c("lingua", "lingua", 13, (0, 84), (49.5, 54), tipo="lingua", tex=(3, 1, 8))
    d = 4.8; k = dict(tipo="dente", dois=True, tex=(1, 1, 1))          # dentes iguais e à mesma distância, presos na gengiva
    for i in range(6): f = 15 + 19.3 * i; c("cabeca", f"dente_c{i}", (23.8, 27.7), (f - d, f + d), (50.4, 60.2), **k)
    for i in range(5): f = 24.65 + 19.3 * i; c("mandibula", f"dente_b{i}", (24, 27.35), (f - 2.9, f + 2.9), (48.6, 56.6), **k)
    c("cabeca", "dente_cf", (17, 26.6), (122.4, 126.9), (50.4, 60.2), **k); c("cabeca", "dente_cm", (-d, d), (122.4, 126.9), (50.4, 60.2), tipo="dente", tex=(1, 1, 1)); c("mandibula", "dente_bf", (7.2, 14.6), (115.2, 119.3), (48.6, 56.6), **k)
    m.par("palpebra", "cabeca", na_cabeca(38, -28, 18)); c("palpebra", "palpebra", (34, 38.7), (-46.2, -17.4), (18.6, 29.5), tipo="palpebra", dois=True, tex=(1, 1, 3))
    # a banana da cabeça: dois gomos, o cabinho e o talo, que se curva para a frente
    A, J, B, S, Q = px(0, 1022, 440), px(0, 980.5, 407), px(0, 968.5, 367), px(0, 973.5, 351), px(0, 988.5, 332)
    m.tubo("chifre", "chifre1", J, A, 33.4 / U, 36.5 / U, (.9, .5), tipo="chifre_a", tex=(4, 6, 4)); m.tubo("chifreb", "chifre2", B, J, 34.8 / U, 35.6 / U, (0, .9), tipo="chifre_b", tex=(4, 5, 4)); m.tubo("chifreb", "cabinho_c", S, B, 17.2 / U, 17.4 / U, (0, .4), tipo="cabinho", tex=(2, 2, 2)); m.tubo("chifreb", "talo_c", Q, S, 18.6 / U, 19 / U, (.1, .55), tipo="talo", tex=(2, 3, 2))


def pernas(m):
    k = dict(dois=True); m.par("coxa", "corpo", QUADRIL); m.par("perna", "coxa", JOELHO); m.par("canela", "perna", JARRETE); m.par("pe", "canela", TORNOZELO)
    m.caixa("coxa", "coxa", px(68.5, 734.5, 608.5), np.array([53.0, 121.0, 68.0]) / U, rx=14, tipo="coxa", tex=(6, 13, 8), **k)
    m.tubo("perna", "perna", JOELHO, JARRETE, 41 / U, 40.5 / U, (1.7, 1.2), tipo="perna", tex=(5, 9, 5), **k); m.tubo("canela", "canela", JARRETE, TORNOZELO, 38 / U, 33 / U, (1.4, .8), tipo="canela", tex=(5, 9, 4), **k)
    m.caixa("pe", "calcanhar", px(68.5, 732, 794.6), np.array([33.0, 17.6, 37.0]) / U, tipo="pe", tex=(4, 2, 5), **k)
    for i, (g, comp) in enumerate(((40, 50), (0, 62), (-40, 50))):          # três dedos em leque, com a garra calçada na ponta
        R = rot(0, g, 0); o = f"dedo{i + 1}"; a = px(68.5, 737, 794.4); m.par(o, "pe", px(68.5, 744, 796) + R @ np.array([0, 0, -1.0])); y = (1.2, 0, 2.4)[i]
        m.caixa(o, o, a + R @ np.array([0, 0, -(comp - 11) / 2 / U]), np.array([16.2, 17.0 - y, comp - 11]) / U, *euler(R), tipo="pe", tex=(2, 2, 5), **k); g_ = 19.0 if i == 1 else 15.5; m.caixa(o, "garra" + o, a + R @ np.array([0, .05 / U, -(comp + 3.5 - g_ / 2) / U]), np.array([18.2 if i == 1 else 17.4, 18.8 - .9 * (i != 1), g_]) / U, *euler(R), tipo="talo", tex=(2, 2, 2), **k)


def bracos(m):
    k = dict(dois=True); m.par("braco", "peito", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO)
    m.tubo("braco", "braco", OMBRO, COTOVELO, 30.5 / U, 34 / U, (1.5, 1.0), tipo="braco", tex=(4, 8, 4), **k); m.tubo("antebraco", "antebraco", COTOVELO, PULSO, 28.5 / U, 27 / U, (1.5, .3), tipo="antebraco", tex=(4, 8, 4), **k)
    for i, (a, b) in enumerate(((px(55, 903, 679), px(41, 919, 703)), (px(66, 901, 684), px(61, 913, 714)), (px(76, 895, 688), px(78, 898, 719)))):
        o = f"unha{i + 1}"; d = uni(b - a); m.par(o, "mao", a); m.tubo(o, "dedinho" + o[-1], b - d * .2, a, 11.4 / U, 11.4 / U, (0, 1.2), tipo="dedo", tex=(2, 4, 2), **k); m.tubo(o, o, b + d * .35, b - d * 1.2, 12.9 / U, 12.9 / U, tipo="talo", tex=(2, 2, 2), **k)


def cauda(m):
    m.osso("rabo1", "corpo", px(0, 686, 584)); m.osso("rabo2", "rabo1", px(0, 572, 595)); m.osso("rabo3", "rabo2", px(0, 468, 577)); m.osso("rabo4", "rabo3", px(0, 398, 533))
    m.perfil("rabo1", "rabo1", 47, (635, 586), 128, 90, 8.3, tipo="rabo1", tex=(11, 10, 16)); m.perfil("rabo2", "rabo2", 37.5, (522, 586.5), 114, 69.5, -8.3, tipo="rabo2", tex=(9, 8, 14)); m.perfil("rabo3", "rabo3", 31, (440, 557), 75, 56, -25, tipo="rabo3", tex=(7, 7, 10))
    G = rot(-27, 0, 0)          # a ponta da banana, que afina em dois degraus até o talo
    for n, f, w, h, c in (("ponta1", (38, 24), 52, 46, 14), ("ponta2", (50, 36), 41, 36, 14)): O = px(0, 438, 556); m.caixa("rabo3", n, O + G @ np.array([0, (h - 46) * .04 / U, sum(f) / 2 / U]), np.array([w, h, c + 2]) / U, -27, tipo="ponta", tex=(6 if n == "ponta1" else 5, 6 if n == "ponta1" else 5, 2))
    m.perfil("rabo4", "talo_r", 14, (372, 514.2), 66, 27.5, -36, tipo="talo", tex=(3, 3, 7))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
def nu(m, fechado=False): """Só os cubos que aparecem: a pálpebra só existe com o olho fechado."""; return [i for i, c in enumerate(m.cubos) if fechado or c["tipo"] != "palpebra"]
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
