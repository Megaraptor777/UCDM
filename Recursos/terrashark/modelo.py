"""
Terrashark: ossos e caixas. As medidas são da vista de lado da imagem de referência (referencia.png), em pixels dela: ele olha para a esquerda, então x
cresce para a cauda e y para baixo; as larguras vêm das vistas de frente, de trás e de cima. Aqui viram unidades do modelo (U pixels cada, um texel da pele).
Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: três garras em cada pata (a quarta da vista de frente é a da pata de trás, mais para dentro), os dentes em duas fileiras certas
que saem da gengiva, e as peças se sobrepõem nas juntas, em vez de só encostar.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.0; Z0, CHAO = 519.0, 356.0; ESCALA = .082          # blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def p(x, y, lado=0.0): """Pixel da vista de lado -> modelo."""; return np.array([lado, (CHAO - y) / U, (x - Z0) / U])


# as juntas de cada pata, em pixels, e a distância do meio do corpo: da frente (ombro, cotovelo, pulso) e de trás (quadril, joelho, calcanhar, dedos)
FRENTE = ((443, 205), (474, 269), (464, 340)); ATRAS = ((582, 200), (557, 270), (585, 305), (573, 340)); LADO = {1: 8.0, 2: 6.9}
CABECA = 24.3; NARIZ = np.array([257.0, 199.0])          # quanto a cabeça aponta para baixo e onde começa o alto do focinho


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "terrashark"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); cauda(self); patas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, tex, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele"):
        """`c`: centro, já no modelo; `tam`: largura, altura e fundura; `dois`: os dois lados."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def deitada(self, osso, nome, a, b, larg, alt, tex=None, **k):
        """Uma caixa cujo meio vai do ponto `a` (na frente) ao `b` (atrás)."""
        a, b = np.array(a, float), np.array(b, float); d = b - a; self.caixa(osso, nome, tex, p(*(a + b) / 2), (larg, alt, np.hypot(*d) / U), rx=math.degrees(math.atan2(d[1], d[0])), **k)
    def em_pe(self, osso, nome, a, b, larg, fundo, lado, sobra=(0, 0), tex=None, **k):
        """Uma caixa cuja altura vai da junta `a` (em cima) à `b` (embaixo), sobrando um pouco (unidades) para cada lado."""
        a, b = np.array(a, float), np.array(b, float); d = (b - a) / np.hypot(*(b - a)); a, b = a - d * sobra[0] * U, b + d * sobra[1] * U; self.caixa(osso, nome, tex, p(*(a + b) / 2, lado), (larg, np.hypot(*(b - a)) / U, fundo), rx=math.degrees(math.atan2(-d[0], d[1])), dois=True, **k)
    def nadadeira(self, osso, nome, o, d, linhas, larg):
        """Tiras paralelas à borda da frente, que sai de `o` na direção `d`: cada uma vai de uma distância dela à outra e tem o seu começo e fim."""
        d = np.array(d, float) / np.hypot(*d); n = np.array([-d[1], d[0]]); n = n if n[0] > 0 else -n
        for i, (n0, n1, a, b) in enumerate(linhas): c = np.array(o, float) + d * (a + b) / 2 + n * (n0 + n1) / 2; self.caixa(osso, f"{nome}{i}", (round(larg), round((n1 - n0) / U) or 1, round((b - a) / U)), p(*c), (larg - .16 * (i % 2), (n1 - n0) / U + (.12 if i else 0), (b - a) / U), rx=math.degrees(math.atan2(d[1], d[0])), tipo="fin")


def corpo(m):
    m.osso("corpo", None, p(490, 205)); m.osso("dorsal", "corpo", p(495, 143)); m.osso("anca", "corpo", p(548, 200)); m.osso("pescoco", "corpo", p(418, 198))
    m.deitada("corpo", "tronco", (412, 197.5), (541, 197.5), 14.25, 14.65, (14, 15, 16))
    m.deitada("pescoco", "guelras", (351.5, 200.3), (419, 193), 12.25, 11.75, (12, 12, 8)); m.deitada("anca", "anca", (532, 193.4), (622, 204.6), 11.7, 11.45, (12, 12, 11))
    m.nadadeira("dorsal", "dorsal", (456, 139), (55, -81), ((0, 33, -7, 97), (33, 40, 10, 72), (40, 48, 14, 56), (48, 64, 24, 47)), 2.1)


def cabeca(m):
    a = math.radians(CABECA); d, n = np.array([math.cos(a), -math.sin(a)]), np.array([math.sin(a), math.cos(a)]); em = lambda s, t: NARIZ + d * s + n * t          # ao longo da cabeça e para baixo, em pixels
    m.osso("cabeca", "pescoco", p(358, 192)); m.osso("queixo", "cabeca", p(354, 214))
    m.deitada("cabeca", "focinho", em(0, 22.5), em(43, 22.5), 9.25, 5.6, (9, 6, 5)); m.deitada("cabeca", "cranio", em(40, 23.4), em(113, 23.4), 10.35, 5.675, (10, 6, 10))
    m.deitada("cabeca", "gengiva_cima", em(5, 46), em(86, 46), 8.1, 1.3, (8, 1, 10), tipo="gengiva")
    q = math.radians(31); f, u = np.array([math.cos(q), -math.sin(q)]), np.array([math.sin(q), math.cos(q)]); jj = lambda s, t: np.array([298.0, 249.0]) + f * s + u * t
    m.deitada("queixo", "queixo", jj(0, 9.7), jj(70, 9.7), 8.5, 2.42, (8, 2, 9)); m.deitada("queixo", "gengiva_baixo", jj(3, -1.2), jj(62, -1.2), 6.9, 1.0, (7, 1, 7), tipo="gengiva")
    # os dentes, uma fileira em cada gengiva: os de baixo fecham por dentro dos de cima
    def dente(osso, nome, q, x, alt, ang): m.caixa(osso, nome, (1, max(1, round(alt)), 1), p(*q, x), (.86, alt, .9), rx=-ang, dois=True, tipo="dente")
    for i in range(5): dente("cabeca", f"presa{i}", em(9.5 + 14.6 * i, 52), 3.72, 1.75 if i == 0 else 1.5, CABECA)
    for i, x in enumerate((.93, 2.55)): dente("cabeca", f"presa_f{i}", em(9.5, 51.5), x, 1.5, CABECA)
    for i in range(4): dente("queixo", f"dente{i}", jj(5.4 + 14.4 * i, -5.6), 2.88, 1.45, 31)
    dente("queixo", "dente_f", jj(5.4, -5.4), .98, 1.4, 31)


def cauda(m):
    m.osso("cauda1", "anca", p(625, 207)); m.osso("cauda2", "cauda1", p(680, 219)); m.osso("cauda3", "cauda2", p(733, 240)); m.osso("leque", "cauda3", p(776, 259))
    m.deitada("cauda1", "cauda1", (611, 205), (680, 220.5), 8.5, 8.85, (8, 9, 9)); m.deitada("cauda2", "cauda2", (671, 218.5), (734, 240.5), 6.4, 6.65, (6, 7, 8)); m.deitada("cauda3", "cauda3", (723, 238.5), (783, 260.5), 4.25, 4.75, (4, 5, 8))
    m.nadadeira("cauda2", "dorsal2_", (697, 199), (28, -15), ((0, 14, -9, 31), (14, 22, -4, 24)), 1.0); m.nadadeira("cauda2", "ventral", (677, 252), (26, 33), ((0, 8.5, -7, 42), (8.5, 16.5, 0, 35), (16.5, 24, 8, 27)), 1.0)
    m.nadadeira("leque", "leque_a", (773, 239), (82, -38), ((0, 22.6, -8, 89), (22.6, 30, -12, 61.5), (30, 37.5, -12, 41.5), (37.5, 44.5, -12, 28), (44.5, 56, -10, 14)), 2.05); m.nadadeira("leque", "leque_b", (762, 277), (20, 47), ((0, 5.5, -10, 51), (5.5, 26.5, -22, 63), (26.5, 33.5, -22, 34), (33.5, 40.5, -22, 26)), 1.66)


def patas(m):
    a, b, c = FRENTE; x = LADO[1]; m.par("braco", "corpo", p(*a, x)); m.par("antebraco", "braco", p(*b, x)); m.par("mao", "antebraco", p(*c, x))
    m.em_pe("braco", "braco", a, b, 4.5, 6.3, x, (1.05, .95), (5, 11, 6)); m.em_pe("antebraco", "antebraco", b, c, 4.25, 4.45, x - .05, (1.2, .55), (4, 11, 4)); pe(m, "mao", 427, 478, x)
    a, b, c, d = ATRAS; x = LADO[2]; m.par("coxa", "anca", p(*a, x)); m.par("canela", "coxa", p(*b, x)); m.par("tarso", "canela", p(*c, x)); m.par("pe", "tarso", p(*d, x))
    m.em_pe("coxa", "coxa", a, b, 4.55, 6.5, x, (1.2, .85), (5, 11, 6)); m.em_pe("canela", "canela", b, c, 4.3, 5.0, x, (1.1, .9), (4, 8, 5)); m.em_pe("tarso", "tarso", c, d, 4.05, 4.4, x, (1.1, .7), (4, 6, 4)); pe(m, "pe", 537, 589, x)
def pe(m, osso, x0, x1, lado):
    m.caixa(osso, osso, (5, 2, 5), p((x0 + 10.5 + x1) / 2, 347.3, lado), (5.0, 2.14, (x1 - x0 - 10.5) / U), dois=True)
    for i in (-1, 0, 1): m.caixa(osso, f"{osso}_garra{i + 1}", (1, 2, 2), p(x0 + 8, 347.3, lado + 2.03 * i), (1.16, 2.0, 2.0), dois=True, tipo="garra")


if __name__ == "__main__":
    m = Modelo(); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); P = np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos]); print("blocos: de", (P.min(0) * m.escala).round(2), "a", (P.max(0) * m.escala).round(2))
