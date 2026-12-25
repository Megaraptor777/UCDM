"""
Bogaras: ossos e caixas. As medidas são da vista de lado da imagem de referência (referencia.png), em pixels dela: ele olha para a esquerda, então x cresce
para a cauda e y para baixo; as larguras vêm das vistas de frente e de trás. Aqui viram unidades do modelo (U pixels cada, um texel da pele).
Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: as patas do meio e as de trás são um pouco mais compridas, para as seis alcançarem o chão em terra; as peças das patas se
sobrepõem nas juntas, em vez de deixar um vão. `Modelo(fiel=True)` tem as patas do tamanho da imagem: é dele que a pintura tira as cores.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.0; Z0, CHAO = 690.0, 838.0; ESCALA = .07          # blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def p(x, y, lado=0.0): """Pixel da vista de lado -> modelo."""; return np.array([lado, (CHAO - y) / U, (x - Z0) / U])
def ao_longo(d, perto=(0, 0, 1)):
    """Um quadro com o y contra `d` (do pé para a junta de cima) e o z o mais perto de `perto`."""
    y = -uni(d); z = np.asarray(perto, float); z = uni(z - y * (z @ y)); return np.stack([np.cross(y, z), y, z], 1)


# quadril, joelho, tornozelo e a ponta do leque de cada pata: (de lado, pixel x, pixel y); quanto estica; espessura e largura da coxa e da canela; tamanho do pé
PATAS = {1: (((7.0, 630, 596), (12.4, 631, 668), (18.2, 602, 765), (25.4, 607, 828)), 1.0, (4.5, 4.9), (4.7, 5.4), 1.0),
         2: (((6.2, 727, 611), (11.2, 741, 674), (16.6, 748, 756), (23.0, 768, 798)), 1.07, (4.0, 4.1), (4.2, 4.9), .9),
         3: (((5.6, 808, 613), (10.4, 831, 667), (15.6, 866, 717), (20.5, 902, 745)), 1.17, (3.8, 4.1), (3.9, 4.5), .84)}
DEDOS = ((-13, 9.6), (6, 9.3), (26, 8.2)); POLEGAR = (-37, 4.9)          # graus dentro do leque, comprimento


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "bogaras"
    def __init__(self, fiel=False):
        self.fiel, self.escala = fiel, ESCALA; self.ossos, self.cubos = [], []; self.pontos = {}; corpo(self); cabeca(self); cauda(self); [pata(self, n) for n in PATAS]
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, tex, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele"):
        """`c`: centro, já no modelo; `tam`: largura, altura e fundura; `dois`: os dois lados."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def quadro(self, osso, nome, tex, c, tam, R, **k): rx, ry, rz = euler(R); self.caixa(osso, nome, tex, c, tam, rx, ry, rz, **k)
    def reta(self, osso, nome, tex, a, b, larg, alt, lado=0.0, sobra=0.0, **k):
        """Uma caixa cuja fundura vai do ponto `a` ao `b` (pixels), da frente para trás."""
        a, b = np.array(a, float), np.array(b, float); d = b - a; self.caixa(osso, nome, tex, p(*(a + b) / 2, lado), (larg, alt, np.hypot(*d) / U + sobra), rx=math.degrees(math.atan2(d[1], d[0])), **k)


def corpo(m):
    m.osso("corpo", None, p(712, 596)); m.osso("torax", "corpo", p(672, 588)); m.osso("anca", "corpo", p(764, 604))
    m.osso("pescoco1", "torax", p(620, 566)); m.osso("pescoco2", "pescoco1", p(592, 538)); m.osso("pescoco3", "pescoco2", p(570, 508)); m.osso("nuca", "pescoco3", p(552, 442)); m.osso("cabeca", "nuca", p(512, 380))
    m.caixa("torax", "peito", (16, 17, 9), p(633.5, 572.5), (16, 16.8, 8.6), rx=13.5); m.caixa("corpo", "lombo", (15, 16, 13), p(713, 591), (14.8, 15.9, 12.8), rx=15.5)
    m.caixa("anca", "anca", (13, 12, 11), p(798, 604.5), (12.8, 11.8, 10.6), rx=12.5)
    m.caixa("pescoco1", "gola", (12, 8, 11), p(608, 564), (11.6, 8.3, 11.2), rx=-45); m.caixa("pescoco2", "gola2", (10, 9, 10), p(583, 536), (9.8, 8.8, 9.9), rx=-30); m.caixa("pescoco3", "pescoco", (9, 11, 8), p(562, 476.5), (8.6, 11.9, 8.3), rx=-13)
    m.caixa("nuca", "nuca", (8, 6, 10), p(538, 397), (7.7, 6.2, 11.0), rx=46); m.reta("nuca", "garganta", (7, 6, 9), (481, 390), (541, 447), 7.4, 5.8)
    m.par("guelra", "nuca", p(492, 402, 3.4))
    # os leques de pele do canto da boca: cada tira sai um pouco mais para fora
    for i, (a, b, fora) in enumerate((((495, 400), (546, 413), 17), ((491, 400), (538, 438), 21), ((486, 405), (531, 444), 15), ((481, 409), (520, 441), 9))):
        a, b = np.array(a, float), np.array(b, float); d = b - a; n = np.hypot(*d) / U; rx = math.degrees(math.atan2(d[1], d[0])); R = rot(rx, 0, 0) @ rot(0, fora, 0); c = p(*a, 3.45 - .12 * i) + R @ np.array([0, 0, n / 2]); m.quadro("guelra", f"guelra{i}", (1, 1, round(n)), c, (.5, 1.12, n), R, dois=True, tipo="leque")


def cabeca(m):
    FR, NC = np.array([-math.cos(math.radians(15.5)), -math.sin(math.radians(15.5))]), np.array([-math.sin(math.radians(15.5)), math.cos(math.radians(15.5))])          # para o focinho e para o céu da boca, em pixels
    FB, NB = np.array([-math.cos(math.radians(16)), math.sin(math.radians(16))]), np.array([-math.sin(math.radians(16)), -math.cos(math.radians(16))])
    m.osso("queixo", "cabeca", p(494, 391)); m.osso("barba", "queixo", p(434, 422))
    m.caixa("cabeca", "cranio", (10, 7, 10), p(479, 361), (9.6, 6.5, 9.6), rx=16); m.caixa("cabeca", "focinho", (8, 6, 8), p(418.5, 348), (7.7, 5.9, 8.4), rx=15.5)
    m.caixa("queixo", "queixo", (8, 4, 9), p(425, 410), (7.6, 3.6, 8.9), rx=-16); m.caixa("queixo", "bochecha", (8, 4, 6), p(476.5, 395.3), (8.2, 3.75, 5.6), rx=-16)
    # os dentes nascem da borda da gengiva; os de baixo fecham por dentro dos de cima
    cima, baixo = np.array([381.5, 361.5]), np.array([386.5, 405.5])
    def dente(osso, nome, base, f, n, atras, alt, x, rx): q = base - f * atras * U + n * (alt / 2 - .5) * U; m.caixa(osso, nome, (1, max(1, round(alt)), 1), p(*q, x), (.85, alt, .9), rx=rx, dois=x > 0, tipo="dente")
    for i, (s, a) in enumerate(((.55, 1.9), (2.3, 2.0), (4.1, 2.0), (5.9, 2.0), (7.5, 2.5))): dente("cabeca", f"presa{i}", cima, FR, NC, s, a, 3.33, 15.5)
    dente("cabeca", "presa_meio", cima, FR, NC, .55, 1.7, 1.13, 15.5)
    for i, (s, a) in enumerate(((.65, 2.0), (2.4, 2.1), (4.2, 2.1), (6.0, 2.1), (7.6, 2.1))): dente("queixo", f"dente{i}", baixo, FB, NB, s, a, 2.62, -16)
    dente("queixo", "dente_meio", baixo, FB, NB, .65, 1.9, .88, -16)
    R = rot(-16, 0, 0)
    for i, (z, y, a) in enumerate(((-1.25, 0, 3.0), (-.35, 0, 2.2), (.55, 0, 2.6), (1.4, 0, 3.1))): m.caixa("barba", f"barba{i}", (1, round(a), 1), p(434, 421) + R @ np.array([0, .45 - a / 2, z]), (.5 + .15 * (i % 2), a, .93), rx=-16, tipo="leque")


# as nadadeiras em degraus: de que altura (pixel) sai cada fileira e de onde a onde ela vai
DORSAL = ((579, 914, 967), (572, 921, 967), (565, 927, 963), (558, 933, 958), (551, 940, 958)); VENTRAL = ((645, 914, 963), (651.5, 921, 961), (658, 927, 960), (664.5, 934, 960), (671, 947, 960))
LEQUE = ((578, 1011, 1078), (570.8, 1014, 1082), (563.6, 1018, 1085), (556.4, 1023, 1085), (549.2, 1028, 1090), (542, 1031, 1091), (534.8, 1036, 1097), (527.6, 1042, 1097), (520.4, 1049, 1103), (513.2, 1057, 1105), (506, 1066, 1110), (498.8, 1074, 1116), (491.6, 1086, 1118))
LEQUE2 = ((619.4, 1008, 1083), (626.6, 1014, 1086), (633.8, 1021, 1091), (641, 1028, 1094), (648.2, 1034, 1098), (655.4, 1041, 1104), (662.6, 1053, 1108), (669.8, 1066, 1115), (677, 1087, 1120))
def cauda(m):
    m.osso("cauda1", "anca", p(842, 607)); m.osso("cauda2", "cauda1", p(880, 611)); m.osso("cauda3", "cauda2", p(918, 612)); m.osso("cauda4", "cauda3", p(986, 607)); m.osso("leque", "cauda4", p(1050, 602))
    m.caixa("cauda1", "cauda1", (10, 9, 7), p(858, 608.5), (10, 9.1, 6.4), rx=6); m.caixa("cauda2", "cauda2", (8, 8, 7), p(896, 611), (7.9, 7.8, 6.2), rx=3.5)
    m.caixa("cauda3", "cauda3", (6, 6, 10), p(951, 612), (6.2, 6.3, 9.8), rx=-4.5); m.caixa("cauda4", "cauda4", (5, 5, 10), p(1023, 603.5), (4.6, 5.3, 9.9), rx=-4.5)
    def fileiras(osso, nome, lista, px, alt, ang=-4.5):
        s = 1 if lista[-1][0] < lista[0][0] else -1
        for i, (y, a, b) in enumerate(lista): x = (a + b) / 2; raiz = i == 0; y += s * raiz * 4; m.caixa(osso, f"{nome}{i:02d}", (1, 1, round((b - a) / U)), p(x, y + (x - px) * math.tan(math.radians(ang))), (.58 + .15 * (i % 2), alt + raiz, (b - a) / U), rx=ang, tipo="fin")
    fileiras("cauda3", "dorsal", DORSAL, 940, .96); fileiras("cauda3", "ventral", VENTRAL, 940, .9); fileiras("leque", "leque_a", LEQUE, 1060, .97); fileiras("leque", "leque_b", LEQUE2, 1060, .97)
    m.caixa("leque", "leque_m", (1, 4, 2), p(1066, 601), (.89, 4.6, 2.0), rx=-4.5, tipo="fin")


def pata(m, n):
    pts, est, coxa, canela, pe = PATAS[n]; q = [p(x, y, l) for l, x, y in pts]; e = 1 if m.fiel else est; H = q[0]; K = H + (q[1] - q[0]) * e; A = K + (q[2] - q[1]) * e; T = A + uni(q[3] - q[2]) * 9 * pe
    m.pontos[n] = (H, K, A, T); base = {1: "torax", 2: "corpo", 3: "anca"}[n]; m.par(f"coxa{n}", base, H); m.par(f"canela{n}", f"coxa{n}", K); m.par(f"pe{n}", f"canela{n}", A)
    R = ao_longo(K - H); L = np.linalg.norm(K - H); m.quadro(f"coxa{n}", f"coxa{n}", (5 if n == 1 else 4, 9, 5 if n == 1 else 4), (H + K) / 2 - R @ np.array([0, .1, 0]), (coxa[0], L + 1.2, coxa[1]), R, dois=True)
    R = ao_longo(A - K); L = np.linalg.norm(A - K); C = (K + A) / 2; m.quadro(f"canela{n}", f"canela{n}", (5 if n == 1 else 4, 14 if n == 1 else 12 if n == 2 else 9, 5), C + R @ np.array([.12, .35, 0]), (canela[0], L + 1.1, canela[1]), R, dois=True)
    if n == 1:          # a nadadeira do braço: três raios escuros e a pele entre eles
        m.par("aba", "canela1", C + R @ np.array([0, 0, canela[1] / 2 - .3])); topo = L / 2; z0 = canela[1] / 2 - .3
        for i, (a, b, w) in enumerate(((1.2, 4.2, 3.3), (4.2, 7.4, 3.9), (7.4, 10.4, 3.3), (10.4, 12.0, 2.1), (12.0, 13.0, 1.1))): m.quadro("aba", f"aba{i}", None, C + R @ np.array([0, topo - (a + b) / 2, z0 + w / 2]), (.38 + .15 * (i % 2), b - a + .06, w), R, dois=True, tipo="membrana")
        for i, (y, w) in enumerate(((4.0, 4.9), (7.5, 5.0), (10.9, 3.6))): S = R @ rot(10, 0, 0); m.quadro("aba", f"raio{i}", (1, 1, round(w)), C + R @ np.array([0, topo - y, z0]) + S @ np.array([0, 0, w / 2]), (.95, .95, w), S, dois=True, tipo="raio")
    # o pé: um leque de três dedos e o polegar, com a pele entre eles
    F = ao_longo(T - A); m.quadro(f"pe{n}", f"palma{n}", (2, 2, 4), A + F @ np.array([0, -.55, 0]), (2.5 * pe, 2.7, 4.4 * pe), F, dois=True)
    def dedo(nome, g, l, z, y0=.6):
        S = F @ rot(-g, 0, 0); b = A + F @ np.array([0, -y0, z * pe]); l = l * pe; m.quadro(f"pe{n}", nome, (1, max(2, round(l)), 1), b + S @ np.array([0, -l / 2, 0]), (1.15, l, 1.15), S, dois=True, tipo="dedo"); m.quadro(f"pe{n}", nome + "_garra", (1, 2, 1), b + S @ np.array([0, -l - .62, 0]), (.78, 1.9, .78), S, dois=True, tipo="garra")
    for i, (g, l) in enumerate(DEDOS): dedo(f"dedo{n}{i}", g, l, (-1.3, 0, 1.3)[i])
    dedo(f"polegar{n}", *POLEGAR, -1.7, .2); h = 1.06 * pe; za, zb = (math.tan(math.radians(DEDOS[k][0])) for k in (0, 2))
    for i in range(6): y = (2.3 + 1.06 * i) * pe; a, b = -1.3 * pe + za * y, (1.3 * pe + zb * y) - (.0, .0, .0, .0, .4, 1.6)[i] * pe; m.quadro(f"pe{n}", f"pele{n}{i}", (1, 1, max(1, round(b - a))), A + F @ np.array([0, -.6 - y, (a + b) / 2]), (.36 + .15 * (i % 2), h + .04, b - a), F, dois=True, tipo="membrana")


if __name__ == "__main__":
    m = Modelo(); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); P = np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos]); print("blocos: de", (P.min(0) * m.escala).round(2), "a", (P.max(0) * m.escala).round(2))
