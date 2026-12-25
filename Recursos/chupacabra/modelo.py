"""
Chupacabra: ossos e caixas. As medidas são da vista de lado da imagem de referência (referencia.png), em pixels dela: x cresce para a frente dele e y
para baixo; as larguras vêm das vistas de frente e de cima. Aqui viram unidades do modelo (U pixels cada, um texel da pele), com o chão em y = 0.
Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho e leva a ponta de baixo de um membro para a frente.

O que difere da imagem: as quatro patas estão no chão (nela ele anda) e os degraus dos espinhos se sobrepõem, em vez de só encostar pelas quinas.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 9.0; Z0, CHAO = 565.0, 570.0; DORSO = 1.9          # blocos, do chão ao alto das costas


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def p(x, y, lado=0.0): """Pixel da vista de lado -> modelo."""; return np.array([lado, (CHAO - y) / U, -(x - Z0) / U])


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "chupacabra"
    def __init__(self):
        self.ossos, self.cubos = [], []; corpo(self); cabeca(self); pernas(self); espinhos(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
        t = next(c for c in self.cubos if c["nome"] == "torax"); self.escala = DORSO / max((t["c"] + rot(*t["rot"]) @ (np.array([0, 1, z]) * t["tam"] / 2))[1] for z in (-1, 1))
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, tex, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele"):
        """`c`: centro, já no modelo; `tam`: largura, altura e fundura; `dois`: os dois lados."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def eixo(self, osso, nome, tex, a, b, larg, fund, lado, sobra=0.0, **k):
        """Um membro que vai do ponto `a` ao `b` (pixels)."""
        a, b = np.array(a, float), np.array(b, float); d = b - a; n = np.hypot(*d); self.caixa(osso, nome, tex, p(*(a + b) / 2, lado), (larg, n / U + sobra, fund), rx=math.degrees(math.atan2(d[0], d[1])), dois=True, **k)


def corpo(m):
    m.osso("corpo", None, p(468, 352)); m.osso("ventre", "corpo", p(500, 325)); m.osso("torax", "ventre", p(556, 312)); m.osso("pescoco", "torax", p(646, 318)); m.osso("nuca", "pescoco", p(692, 322))
    m.osso("cauda1", "corpo", p(422, 376)); m.osso("cauda2", "cauda1", p(378, 402)); m.osso("cauda3", "cauda2", p(340, 419)); m.osso("cauda4", "cauda3", p(291, 422))
    m.caixa("corpo", "quadril", (9, 9, 8), p(460.8, 361.6), (9.3, 9.3, 8.2), rx=30); m.caixa("ventre", "ventre", (9, 9, 8), p(511.8, 331), (8.8, 8.55, 8), rx=28.5)
    m.caixa("ventre", "ventre2", (9, 10, 8), p(557.8, 310.6), (9.05, 9.6, 8), rx=14); m.caixa("torax", "torax", (11, 13, 10), p(600.5, 323.7), (11.8, 13.1, 10), rx=-8)
    m.caixa("pescoco", "pescoco", (7, 8, 7), p(664.2, 320.7), (7.1, 7.9, 6.6), rx=-7.7); m.caixa("nuca", "nuca", (5, 7, 6), p(706.2, 325.8), (5.5, 7, 6), rx=-14.5)
    m.caixa("cauda1", "cauda1", (5, 5, 7), p(399.5, 389.5), (5, 5, 7.8), rx=29); m.caixa("cauda2", "cauda2", (5, 4, 6), p(359, 410), (4.7, 4.2, 5.8), rx=21); m.caixa("cauda3", "cauda3", (4, 3, 6), p(315, 422.5), (3.6, 3.2, 6.1), rx=6); m.caixa("cauda4", "cauda4", (2, 2, 6), p(269.5, 418.5), (1.9, 1.9, 5.8), rx=-9)


F20, N20 = np.array([math.cos(math.radians(20)), math.sin(math.radians(20))]), np.array([-math.sin(math.radians(20)), math.cos(math.radians(20))])
F33, N33 = np.array([math.cos(math.radians(33)), math.sin(math.radians(33))]), np.array([-math.sin(math.radians(33)), math.cos(math.radians(33))])
def cabeca(m):
    m.osso("cabeca", "nuca", p(728, 322)); m.osso("queixo", "cabeca", p(739, 352)); m.par("orelha", "cabeca", p(741, 308, 2.9))
    m.caixa("cabeca", "cranio", (7, 6, 7), p(753.2, 328.6), (7, 6, 7), rx=-20); m.caixa("cabeca", "focinho", (5, 4, 6), p(801.3, 348.2), (5, 4.1, 6), rx=-20)
    m.caixa("queixo", "bochecha", (7, 3, 5), p(737.7, 360.8), (7.3, 2.8, 5.4), rx=-25.5); m.caixa("queixo", "queixo", (5, 2, 7), p(777.5, 388.3), (4.9, 1.95, 6.7), rx=-33)
    # os dentes: cada um nasce da sua gengiva; os de baixo caem nos vãos dos de cima
    cima, baixo = np.array([822.0, 375.0]), np.array([807.0, 398.0])
    def dente(osso, nome, base, f, n, atras, alt, x, rx): q = base - f * atras * U + n * (alt / 2 - .35) * U; m.caixa(osso, nome, (1, max(1, round(alt)), 1), p(*q, x), (.88, alt, .88), rx=rx, dois=x > 0, tipo="dente")
    for i, (s, a) in enumerate(((.55, 2.3), (2.2, 1.35), (3.85, 1.35), (5.5, 1.35))): dente("cabeca", f"presa{i}", cima, F20, N20, s, a, 1.98, -20)
    dente("cabeca", "presa_meio", cima, F20, N20, .55, 1.35, 0, -20)
    for i, (s, a) in enumerate(((1.0, 1.8), (2.95, 1.35), (4.6, 1.35))): dente("queixo", f"dente{i}", baixo, F33, -N33, s, a, 1.9, -33)
    dente("queixo", "dente_meio", baixo, F33, -N33, 1.0, 1.35, 0, -33)
    rx, rz = 35, -30; R = rot(rx, 0, rz); b = p(741, 308, 2.9)
    for nome, tex, c, t in (("orelha", (1, 4, 3), (0, 2.1, 0), (1.2, 4.6, 3.3)), ("orelha_ponta", (1, 3, 1), (0, 5.8, 1.1), (1, 3.2, 1.05)), ("orelha_ponta2", (1, 1, 1), (0, 4.9, .05), (.9, 1.6, 1.05))): m.caixa("orelha", nome, tex, b + R @ np.array(c), t, rx=rx, rz=rz, dois=True)


def pernas(m):
    B, H = 7.7, 6.85
    m.par("braco", "torax", p(606, 350, B - 1.2)); m.par("ante", "braco", p(592, 438, B)); m.par("mao", "ante", p(652, 523, B)); m.par("dedos", "mao", p(671, 553, B))
    m.eixo("braco", "braco", (4, 12, 5), (609, 336), (590, 441), 4, 4.8, B); m.eixo("ante", "cotovelo", (4, 5, 4), (590, 440), (616.5, 474), 3.6, 4.2, B, .2); m.eixo("ante", "ante", (3, 9, 3), (607, 462), (653, 530), 3.05, 3.05, B); m.eixo("mao", "mao", (4, 5, 3), (649, 515), (672, 553), 4.05, 3.3, B)
    m.caixa("dedos", "palma", (4, 3, 4), p(676, 556.5, B), (4.3, 2.5, 3.7), rx=-4, dois=True)
    def garra(osso, nome, c, ry, l=1.42): R = rot(-6, ry, 0); m.caixa(osso, nome, (1, 2, 2), c, (l, 1.78, 1.9), rx=-6, ry=ry, dois=True, tipo="garra"); m.caixa(osso, nome + "_ponta", (1, 1, 1), c + R @ np.array([0, -1.05, -.3]), (l - .3, 1.2, 1.0), rx=-6, ry=ry, dois=True, tipo="garra")
    for i, (x, ry, z) in enumerate(((-1.6, 13, 0), (0, 0, .5), (1.6, -13, 0))):
        R = rot(-6, ry, 0); c = p(692, 551.5, B + x) + (0, 0, -z); m.caixa("dedos", f"dedo{i}", (1, 1, 3), c, (1.15, 1.45, 3.4), rx=-6, ry=ry, dois=True); garra("dedos", f"garra{i}", c + R @ np.array([0, -.05, -2.35]), ry)
    R = rot(-14, 48, 0); c = p(666, 548, B - 2.6); m.caixa("dedos", "polegar", (1, 1, 3), c, (1.2, 1.4, 2.9), rx=-14, ry=48, dois=True); m.caixa("dedos", "polegar_garra", (1, 2, 1), c + R @ np.array([0, -.12, -1.85]), (1.46, 1.8, 1.4), rx=-14, ry=48, dois=True, tipo="garra")
    m.par("coxa", "corpo", p(456, 362, H - 1)); m.par("canela", "coxa", p(481, 436, H)); m.par("tarso", "canela", p(426, 482, H)); m.par("pe", "tarso", p(439, 545, H))
    m.eixo("coxa", "coxa", (4, 10, 6), (437, 343), (466, 429), 4.6, 6.2, H); m.eixo("coxa", "joelho", (4, 4, 5), (462, 412), (473, 443), 4.4, 5.3, H); m.eixo("canela", "canela", (4, 9, 5), (487, 432), (424, 484), 3.7, 4.7, H); m.eixo("tarso", "tarso", (3, 7, 4), (424, 480), (440, 545), 3.3, 3.6, H)
    m.caixa("pe", "pe", (4, 3, 4), p(443.5, 554.5, H), (4, 2.65, 4.3), rx=-2, dois=True); m.caixa("pe", "peito_pe", (3, 1, 3), p(456, 543.5, H), (3.65, 1.5, 2.6), rx=-8, dois=True)
    for i, (x, ry, z) in enumerate(((-1.5, 13, .15), (0, 0, .7), (1.5, -13, 0))):
        R = rot(-6, ry, 0); c = p(465, 551.5, H + x) + (0, 0, -z); m.caixa("pe", f"dedo_pe{i}", (1, 1, 3), c, (1.15, 1.4, 2.9), rx=-6, ry=ry, dois=True); garra("pe", f"garra_pe{i}", c + R @ np.array([0, -.1, -2.1]), ry)


# osso, pé do espinho (pixels), inclinação para trás e os degraus: (quanto recua, de que altura sai, comprimento), do pé à ponta
ESPINHOS = (("pescoco", (690, 288), -4, ((0, -.6, 2.6), (.75, 1.7, 2.2))), ("pescoco", (665, 285), 0, ((-.8, -.6, 1.3), (0, -.6, 4.4), (.75, 3.5, 2.3), (1.5, 5.5, 1.4))),
            ("torax", (627, 268), 1, ((-.9, -.6, 2.7), (0, -.6, 5.6), (.75, 4.7, 2.4))), ("torax", (594, 263), 9, ((-1, -.8, 4.3), (0, -.7, 5.9), (.8, 4.9, 2.4), (1.6, 7, 1.5))), ("ventre2", (568, 263), 21, ((-1, -.9, 3.1), (0, -.9, 4.9), (.8, 3.7, 2.4), (1.6, 5.8, 1.4))),
            ("ventre2", (541, 272), 31, ((-.9, -.8, 2.9), (0, -.8, 4), (.8, 2.9, 2.2), (1.6, 4.8, 1.3))), ("ventre2", (514, 281), 45, ((0, -.8, 3), (.75, 1.8, 1.7))), ("ventre", (498, 295), 66, ((0, -.8, 5),)),
            ("corpo", (461, 313), 28, ((0, -.5, 1.9), (.75, 1.1, 1.3), (1.5, 2.1, 1.3))), ("corpo", (434, 328), 28, ((0, -.5, 1.4), (.75, .6, 1.3))),
            ("cauda1", (410, 360), 26, ((0, -.5, 1.9), (.75, 1.1, 1.3))), ("cauda1", (391, 370), 24, ((0, -.5, 1.6), (.75, .8, 1.3))), ("cauda1", (373, 380), 18, ((0, -.5, 2.1), (.75, 1.3, 1.3))),
            ("cauda2", (353, 394), 18, ((0, -.5, 1.6), (.75, .8, 1.3))), ("cauda2", (337, 401), 10, ((0, -.5, 1.6),)), ("cauda3", (316, 409), 7, ((0, -.5, 1.9), (.7, 1.1, 1.2))), ("cauda3", (303, 410), 4, ((0, -.5, 1.2),)), ("cauda4", (287, 413), 5, ((0, -.4, 1.5), (.7, .8, 1.1))), ("cauda4", (270, 410), -8, ((0, -.4, 1.5),)))
def espinhos(m):
    for i, (osso, pe, t, partes) in enumerate(ESPINHOS):
        R = rot(t, 0, 0); b = p(*pe)
        for j, (z, y, n) in enumerate(partes): m.caixa("ventre" if osso == "ventre2" else osso, f"espinho{i}_{j}", (1, max(1, round(n)), 1), b + R @ np.array([0, y + n / 2, z]), (max(.18, .58 - .13 * j), n, 1), rx=t, tipo="espinho")


if __name__ == "__main__":
    m = Modelo(); print(len(m.cubos), "cubos", len(m.ossos), "ossos, escala", round(m.escala, 4), "blocos por unidade =", round(m.escala * 16, 3)); P = np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos]); print("blocos: de", (P.min(0) * m.escala).round(2), "a", (P.max(0) * m.escala).round(2))
