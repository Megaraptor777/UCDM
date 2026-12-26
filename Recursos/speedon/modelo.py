"""
Speedon: ossos e caixas. As medidas são da vista de perfil da imagem de referência (referencia.png), em pixels dela: ele olha para a esquerda, então x cresce
para a cauda e y para baixo; as larguras vêm das vistas de frente, de cima e de baixo. Aqui viram unidades do modelo (U pixels cada, um texel da pele).
Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

As plumas e os arcos elétricos são folhas finas com o desenho recortado (PLUMAS): uma letra por quadradinho, as cores estão em pintura.py.
O que difere da imagem: uma garra inteira por dedo, que sai da ponta dele, no lugar dos quadradinhos soltos; os dentes são fileiras certas de cubos que saem
da gengiva; e as peças se sobrepõem nas juntas, em vez de só encostar.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.6; Z0, CHAO = 500.0, 1070.0; ESCALA = 2.1 / ((1070 - 655) / U)          # blocos por unidade: 2,1 até o alto da cabeça


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def p(x, y, lado=0.0): """Pixel do perfil -> modelo."""; return np.array([lado, (CHAO - y) / U, (x - Z0) / U])


# as juntas, em pixels, e a distância do meio do corpo: braço (ombro, cotovelo, pulso) e perna (quadril, joelho, calcanhar, pé)
BRACO = ((377, 830), (396, 889), (339, 919)); PERNA = ((527, 812), (495, 911), (546, 974), (519, 1050)); LADO = dict(braco=7.55, perna=7.45)
TINTA = dict(o="laranja", r="ferrugem", g="ouro", y="amarelo", Y="palido", W="branco", C="ciano", c="claro", D="azul", G="gelo")
PLUMAS = {          # cada linha é uma fileira; a primeira coluna fica na frente e a última linha, na pele
    "crista": (".......D", "......C.", "..D..CC.", ".CC..CYD", "CyDyCWYD", "yyyyYWYy"),
    "bochecha": ("...CDD......", ".CCDYyo.....", ".WD...oyyo..", "DYCD.D....o.", ".YWCCD.o....", ".GCD..Yyoo..", ".C.......o..", ".YD........."),
    "torax": ("................o", "...............o.", "..............y..", "............yoo..", "..........oyyo...", ".........oYyo....", "....o....yYCo....", "...o....oyYCD....", "..oy...DyYcC.....", ".oYo..DoYYccD....", "ooYcDDoyYWccC....", "yyYccDyYYWWcC...."),
    "bacia": ("..........o....", ".........o.....", "....oyyyo......", "....oyYo.....o.", "...oYYc..D.oy..", ".cDcYccDDDDyoD.", "ccccYWcccDDyyD."),
    "cauda1": ("......o.", ".....o..", "....o...", "..oyo...", "DyYCC...", "DyYCCyo."),
    "cauda2": (".........o", "...o....o.", ".oyy..oy..", "oYyo.ooYo.", "oYyyooyYo."),
    "leque": ("...........o.....", "..........o......", "....ooooyyo......", "...ooyyYyo.......", "...oyYYcD..c....o", "..oyYYcD..cc..oo.", ".ooyYcDD..cooyo..", "ooyYYcCD.CcYyo...", "ooyYYcCDDCcYyoo.."),
    "pena": ("ogggggg........", "yyYyyyyg.......", "YWyorrryyyyyoog", "oo...rgggggr..."),
    "peninha": ("roooog....", "yyYyyygoog", ".oyYYyg..."),
    "calca": (".oogo.....", "yYYyggoo..", "YWyoryyyoo", ".oo..rooo."),
    "braco": ("oyYCDDCYyyoo.", ".oyYcCcDy.oyo", "..oyYYcc.....", "...ooyYyo....", ".....ooyyo...", ".......oroo..", "...........o."),
    "coxa": (".......y", "...y.yW.", "..y..Y..", "...WYy..", "..CYy...", "..C.....", ".yCy....", "..C.....", ".YC.....", ".C......", ".D......"),
    "arco_cauda_a": ("....DccC....", "...DD..CcCD.", "..CD......Dc", ".DD........c", ".D.......cC.", "CD....CcCc..", "DCcc.CC.....", "...cCc......"),
    "arco_cauda_b": ("..CcD.......", ".DD.CcD.....", ".C....DCc...", "CD......cC..", "CD.......cD.", "DC......cC..", ".DcC..CcD...", "...CCcC....."),
    "arco_dorso_a": ("..c.", "...C", "..c.", ".C..", "c...", "D..."), "arco_dorso_b": (".C..", "c...", ".C..", "..c.", ".c..", "C..."),
    "arco_braco_a": ("...c", "..C.", ".cD.", ".C..", "CD.."), "arco_braco_b": (".c..", "..C.", "..c.", ".D..", "CC.."),
    "arco_pe_a": ("CD...", ".cC..", "..DC.", "...CD", "...cG", "..Gc.", ".cG..", "DC..."), "arco_pe_b": ("DC...", "..Cc.", ".cD..", "..CC.", "...cD", "..CG.", ".GC..", "CD..."),
}


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "speedon"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); cauda(self); bracos(self); pernas(self); plumas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, tex, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", mapa=None):
        """`c`: centro, já no modelo; `tam`: largura, altura e fundura; `dois`: os dois lados."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s, mapa=mapa))
    def deitada(self, osso, nome, a, b, larg, alt, tex=None, lado=0.0, **k):
        """Uma caixa cujo meio vai do ponto `a` (na frente) ao `b` (atrás)."""
        a, b = np.array(a, float), np.array(b, float); d = b - a; self.caixa(osso, nome, tex, p(*(a + b) / 2, lado), (larg, alt, np.hypot(*d) / U), rx=math.degrees(math.atan2(d[1], d[0])), **k)
    def em_pe(self, osso, nome, a, b, larg, fundo, lado=0.0, sobra=(0, 0), tex=None, **k):
        """Uma caixa cuja altura vai de `a` (em cima) a `b` (embaixo), sobrando um pouco (unidades) para cada lado."""
        a, b = np.array(a, float), np.array(b, float); d = (b - a) / np.hypot(*(b - a)); a, b = a - d * sobra[0] * U, b + d * sobra[1] * U; self.caixa(osso, nome, tex, p(*(a + b) / 2, lado), (larg, np.hypot(*(b - a)) / U, fundo), rx=math.degrees(math.atan2(-d[0], d[1])), **k)
    def folha(self, osso, nome, mapa, o, u, v, cel=1.0, dois=False):
        """O desenho `mapa` numa folha fina: `o` é o canto de baixo da frente, `u` para onde vão as colunas e `v` para onde sobem as fileiras."""
        M = PLUMAS[mapa]; n, m = len(M[0]), len(M); assert all(len(l) == n for l in M), mapa; u = uni(u); v = uni(np.array(v, float) - u * (np.array(v, float) @ u)); R = np.stack([u, v, np.cross(u, v)], 1); L, A = n * cel, m * cel
        self.caixa(osso, nome, (n, m, 1), np.array(o, float) + u * L / 2 + v * A / 2, (L, A, .26), *euler(R), dois=dois, tipo="arco" if mapa.startswith("arco") else "pluma", mapa=mapa)


def corpo(m):
    m.osso("bacia", None, p(*PERNA[0])); m.osso("torax", "bacia", p(472, 806)); m.osso("pescoco1", "torax", p(352, 800)); m.osso("pescoco2", "pescoco1", p(314, 770))
    # o alto de cada um segue a inclinação das costas; a barriga é reta
    m.deitada("torax", "torax", (353, 803.5), (468.5, 789.5), 11.75, 10.1, (12, 10, 14)); m.deitada("torax", "barriga", (346.5, 852.5), (467, 852.5), 11.35, 3.75, (11, 4, 14))
    m.deitada("bacia", "bacia", (455, 799), (590, 814.5), 10.1, 10.7, (10, 11, 16)); m.deitada("bacia", "ventre", (459, 854), (583, 854), 9.7, 3.75, (10, 4, 14))
    m.em_pe("pescoco1", "pescoco1", (354, 751), (303, 818), 8.05, 7.6, tex=(8, 10, 8)); m.em_pe("pescoco2", "pescoco2", (266, 694), (322, 777), 7.0, 8.15, tex=(7, 12, 8))


def cabeca(m):
    a = math.radians(13.3); d, n = np.array([math.cos(a), -math.sin(a)]), np.array([math.sin(a), math.cos(a)]); em = lambda s, t: np.array([105.0, 696.5]) + d * s + n * t          # ao longo do focinho e para baixo, em pixels
    m.osso("cabeca", "pescoco2", p(262, 700)); m.osso("queixo", "cabeca", p(246, 722))
    m.deitada("cabeca", "focinho", em(0, 23), em(86, 23), 6.6, 5.35, (7, 5, 10)); t0 = (np.array([175.0, 668.0]) - em(0, 0)) @ n; s0 = (np.array([175.0, 668.0]) - em(0, 0)) @ d
    m.deitada("cabeca", "cranio", em(s0, t0 + 31), em(s0 + 84, t0 + 31), 8.7, 7.2, (9, 7, 10)); m.em_pe("cabeca", "nuca", (252, 676), (261, 733), 8.25, 2.6, tex=(8, 7, 3)); m.deitada("cabeca", "gengiva_cima", em(4, 45.8), em(84, 45.8), 5.6, .5, (6, 1, 9), tipo="gengiva")
    m.caixa("cabeca", "goela", (8, 3, 4), p(226, 719), (7.7, 2.6, 5.4), rx=-14, tipo="gengiva")
    q = math.radians(18.6); f, g = np.array([math.cos(q), -math.sin(q)]), np.array([math.sin(q), math.cos(q)]); jj = lambda s, t: np.array([131.0, 775.0]) + f * s + g * t          # ao longo do queixo, com a sola em t = 0
    m.deitada("queixo", "queixo", jj(0, -9.4), jj(66, -9.4), 5.0, 2.02, (5, 2, 8)); m.deitada("queixo", "queixo_fundo", jj(58, -12.6), jj(139, -12.6), 8.95, 2.95, (9, 3, 9)); m.deitada("queixo", "gengiva_baixo", jj(3, -19.4), jj(72, -19.4), 4.3, .75, (4, 1, 8), tipo="gengiva")
    def dente(osso, nome, q_, x, alt, ang, larg=.78): m.caixa(osso, nome, (1, max(1, round(alt)), 1), p(*q_, x), (larg, alt, larg), rx=-ang, dois=True, tipo="dente")
    for i in range(4): dente("cabeca", f"dente{i}", em(5.0 + 16.2 * i, 51.5), 2.86, 1.75, 13.3)
    dente("cabeca", "dente_f", em(5.0, 51.2), .98, 1.6, 13.3)
    for i in range(4): dente("queixo", f"dente_b{i}", jj(12.1 + 16.2 * i, -24.4), 1.94, 1.25, 18.6, .74)
    dente("queixo", "dente_bf", jj(5.0, -24.2), 0.9, 1.2, 18.6, .72)


def cauda(m):
    m.osso("cauda1", "bacia", p(586, 811)); m.osso("cauda2", "cauda1", p(663, 809)); m.osso("cauda3", "cauda2", p(732, 796)); m.osso("cauda4", "cauda3", p(801, 774))
    m.deitada("cauda1", "cauda1", (571, 814.5), (668, 812.5), 6.75, 9.0, (7, 9, 11)); m.deitada("cauda2", "cauda2", (653, 810.5), (737, 799.5), 6.4, 7.75, (6, 8, 10)); m.deitada("cauda3", "cauda3", (724, 800), (804.5, 777.5), 4.8, 6.2, (5, 6, 9)); m.deitada("cauda4", "cauda4", (792, 777), (912, 738), 3.15, 4.15, (3, 4, 14))


def bracos(m):
    a, b, c = BRACO; x = LADO["braco"]; m.par("braco", "torax", p(*a, x)); m.par("antebraco", "braco", p(*b, x)); m.par("mao", "antebraco", p(*c, x))
    m.em_pe("braco", "braco", a, b, 3.75, 4.2, x, (1.1, .75), (4, 9, 4), dois=True); m.em_pe("antebraco", "antebraco", b, c, 3.45, 3.45, x, (1.25, .65), (3, 9, 3), dois=True)
    m.em_pe("mao", "palma", (334, 907), (339, 932), 4.1, 2.85, x, tex=(4, 3, 3), dois=True)
    for i, s in enumerate((-1.13, 1.13)):          # dois dedos, cada um com a sua garra
        m.em_pe("mao", f"dedo{i}", (338, 927), (343.5, 956), 1.7, 2.65, x + s, tex=(2, 3, 3), dois=True); m.em_pe("mao", f"garra{i}a", (344, 951), (349, 967), 1.36, 2.2, x + s, tex=(1, 2, 2), dois=True, tipo="garra"); m.em_pe("mao", f"garra{i}b", (349, 962), (361, 973), 1.12, 1.5, x + s, tex=(1, 2, 2), dois=True, tipo="garra"); m.em_pe("mao", f"garra{i}c", (358, 971.5), (372, 972.5), .84, .95, x + s, tex=(1, 2, 1), dois=True, tipo="garra")


def pernas(m):
    a, b, c, d = PERNA; x = LADO["perna"]; m.par("coxa", "bacia", p(*a, x)); m.par("perna", "coxa", p(*b, x)); m.par("tarso", "perna", p(*c, x)); m.par("pe", "tarso", p(*d, x)); m.par("dedos", "pe", p(488, 1060, x))
    e = np.array([-.33, .944]); n = np.array([.944, .33]); q = lambda s, t: np.array([500.0, 781.0]) + e * s + n * t          # ao longo da coxa e para trás, em pixels
    m.em_pe("coxa", "coxa", q(0, 36), q(137, 36), 5.35, 8.3, x, tex=(5, 16, 8), dois=True); m.em_pe("coxa", "coxa_tras", q(6, 60), q(80, 60), 4.95, 5.3, x, tex=(5, 9, 5), dois=True)
    m.em_pe("perna", "perna", b, c, 4.35, 5.4, x, (1.1, .75), (4, 11, 5), dois=True); m.em_pe("tarso", "tarso", c, d, 3.95, 4.7, x, (.95, .55), (4, 11, 5), dois=True)
    m.caixa("pe", "pe", (5, 3, 6), p(512.5, 1056.6, x), (4.7, 3.08, 5.95), dois=True)
    # os dois dedos que pisam e o do esporão, erguido, do lado de dentro
    def dedo(osso, nome, o, ry, comp, larg):
        R = rot(0, -ry, 0); f = R @ np.array([0, 0, -1.0]); o = np.array(o, float); y0 = o[1]; k = lambda nome_, s, alt, tam, tex, tipo, rx=0.0: m.caixa(osso, nome + nome_, tex, (o + f * s) * (1, 0, 1) + (0, alt, 0), tam, rx=rx, ry=-ry, dois=True, tipo=tipo)
        k("", comp / 2 - .6, 1.17 + ry * .003, (larg, 2.2, comp + 1.2), (2, 2, round(comp) + 1), "pele"); k("_unha", comp + .8, 1.2 + ry * .004, (larg + .42, 2.4 + ry * .008, 1.9), (2, 2, 2), "unha"); k("_garra_a", comp + 2.35, 1.25, (1.1, 1.3, 1.7), (1, 1, 2), "garra", -8); k("_garra_b", comp + 3.6, .86, (.8, .92, 1.6), (1, 1, 2), "garra", -24)
    dedo("dedos", "dedo_m", p(489, 0, x + .15) * (1, 0, 1), 3, 2.6, 2.0); dedo("dedos", "dedo_f", p(492, 0, x + 1.75) * (1, 0, 1), 27, 2.6, 2.0)
    x2 = x - 2.3; m.par("esporao", "pe", p(500, 1048, x2)); m.em_pe("esporao", "esporao", (504, 1056), (482, 1034), 1.95, 2.3, x2, tex=(2, 3, 2), dois=True); m.em_pe("esporao", "esporao_unha", (486.5, 1038.5), (474.5, 1026.5), 2.3, 2.6, x2, tex=(2, 2, 2), dois=True, tipo="unha")
    m.em_pe("esporao", "esporao_a", (479, 1031), (467.5, 1014), 1.3, 1.75, x2, tex=(1, 2, 2), dois=True, tipo="garra"); m.em_pe("esporao", "esporao_b", (471, 1016), (457, 1012.5), 1.06, 1.3, x2, tex=(1, 2, 1), dois=True, tipo="garra"); m.em_pe("esporao", "esporao_c", (459.5, 1012), (449, 1021), .8, .88, x2, tex=(1, 2, 1), dois=True, tipo="garra")


def plumas(m):
    """`o`: o ponto da pele de onde a primeira coluna sai; a última fileira fica enfiada nela."""
    c = 1.0; tr = lambda g: (np.array([0, -math.sin(math.radians(g)), math.cos(math.radians(g))]), np.array([0, math.cos(math.radians(g)), math.sin(math.radians(g))]))          # deitado para trás, descendo `g` graus
    u, v = tr(-13.3); m.osso("crista", "cabeca", p(222, 657)); m.folha("crista", "crista", "crista", p(185, 673), u, v)
    s = math.radians(31); e = math.radians(36); d = np.array([math.sin(s) * math.cos(e) * .95, math.sin(e), math.cos(e)]); m.par("orelha", "cabeca", p(246, 662, 3.1)); w = np.array([.0, .72, -.62]); m.folha("orelha", "orelha", "pena", p(246, 668, 3.25) - uni(w) * .4, d, w, 1.0, True)
    s = math.radians(24); d = np.array([math.sin(s), .2, math.cos(s)]); m.par("bochecha", "cabeca", p(258, 694, 4.2)); m.folha("bochecha", "bochecha", "bochecha", p(256, 735, 3.95), d, (0, 1, -.21), .98, True)
    u, v = tr(-6.9); m.osso("crista_torax", "torax", p(410, 756)); m.folha("crista_torax", "crista_torax", "torax", p(366, 769), u, v)
    u, v = tr(6.6); m.osso("crista_bacia", "bacia", p(530, 762)); m.folha("crista_bacia", "crista_bacia", "bacia", p(470, 767, .1), u, v)
    u, v = tr(-1.2); m.osso("crista_cauda1", "cauda1", p(625, 775)); m.folha("crista_cauda1", "crista_cauda1", "cauda1", p(603, 782), u, v, .97); u, v = tr(-7.5); m.osso("crista_cauda2", "cauda2", p(692, 772)); m.folha("crista_cauda2", "crista_cauda2", "cauda2", p(657, 785.5, .1), u, v, .97)
    m.par("leque", "cauda1", p(650, 808, 3.2)); u, _ = tr(-3.5); m.folha("leque", "leque", "leque", p(627, 811, 2.35), u, (1, .04, 0), .96, True)
    g = math.radians(52); m.osso("pena", "cauda4", p(860, 746)); m.folha("pena", "pena", "pena", p(863, 752), (0, math.sin(g), math.cos(g)), (0, math.cos(g), -math.sin(g)), .98)
    s = math.radians(41); a = math.radians(13); d = np.array([math.sin(s), math.sin(a) * math.cos(s), math.cos(a) * math.cos(s)]); w = np.array([math.cos(s), -math.sin(a) * math.sin(s), -math.cos(a) * math.sin(s)])
    m.par("penas", "cauda4", p(862, 758, 1.4)); m.folha("penas", "pena_a", "pena", p(880, 751, 1.05), d, w, .98, True); m.folha("penas", "pena_b", "peninha", p(842, 761, 1.05), d, w, .98, True)
    x = LADO["braco"]; f = uni(np.array(BRACO[1], float) - BRACO[2]); u = np.array([0, -f[1], f[0]]); w = np.array([0, -f[0], -f[1]]); m.par("pluma_braco", "antebraco", p(374, 913, x)); o = np.array([347.0, 928.0]); m.folha("pluma_braco", "pluma_braco", "braco", p(*o, x) + w * 5.9, u, -w, 1.0, True)
    x = LADO["perna"]; g = math.radians(44); m.par("calca", "tarso", p(560, 968, x)); m.folha("calca", "calca", "calca", p(561, 976, x), (0, math.sin(g), math.cos(g)), (0, math.cos(g), -math.sin(g)), .96, True)
    m.par("risco", "coxa", p(527, 812, x)); g = math.radians(18); m.folha("risco", "risco", "coxa", p(502, 866, x + 2.86), (0, -math.sin(g), math.cos(g)), (0, math.cos(g), math.sin(g)), 1.0, True)
    # a eletricidade: dois desenhos para cada arco, que o jogo alterna
    for l, k in (("a", .2), ("b", .3)):          # cada folha num plano só seu
        g = math.radians(24); m.osso(f"arco_cauda_{l}", "cauda4", p(908, 738)); m.folha(f"arco_cauda_{l}", f"arco_cauda_{l}", f"arco_cauda_{l}", p(900, 748, k), (0, -math.sin(g) * .1, 1), (0, 1, 0), .95)
        m.osso(f"arco_dorso_{l}", "bacia", p(505, 750)); m.folha(f"arco_dorso_{l}", f"arco_dorso_{l}", f"arco_dorso_{l}", p(496, 738, k), (0, 0, 1), (0, 1, .1), 1.0)
        x = LADO["braco"]; m.par(f"arco_braco_{l}", "antebraco", p(412, 893, x)); m.folha(f"arco_braco_{l}", f"arco_braco_{l}", f"arco_braco_{l}", p(410, 902, x + k), (0, .1, 1), (0, 1, -.1), .95, True)
        x = LADO["perna"]; m.par(f"arco_pe_{l}", "tarso", p(558, 990, x)); m.folha(f"arco_pe_{l}", f"arco_pe_{l}", f"arco_pe_{l}", p(546, 1024, x + k), (0, -.12, 1), (0, 1, .12), 1.0, True)


if __name__ == "__main__":
    m = Modelo(); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); P = np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos]); print("blocos: de", (P.min(0) * m.escala).round(2), "a", (P.max(0) * m.escala).round(2), "escala", m.escala)
