"""
Stegas: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente, de perfil, de cima e de baixo, na mesma escala), em unidades de 7 pixels
dela, que são também os quadradinhos da textura: x para o lado, y para cima, z para a cauda. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o
focinho.

O que difere da imagem: os quatro espetos da cauda são iguais dos dois lados (no perfil da imagem os de lá saem para outro rumo), cada pé tem três garras, cada uma no
seu dedo, e as peças entram umas nas outras nas juntas.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 7.0; Z0, CHAO = 995.0, 328.0; ESCALA = .15          # blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def px(X, Y, x=0.0): """Um ponto do perfil da imagem, em pixels, para o modelo."""; return np.array((x, (CHAO - Y) / U, (X - Z0) / U))


# as juntas das patas, do lado direito: f = da frente, t = de trás
PATA = dict(f=(px(921, 234, 7.5), px(938, 279, 7.6), px(934, 316, 7.7)), t=(px(1062, 188, 7.4), px(1041, 257, 7.6), px(1047, 312, 7.9)))
# os espetos da cauda: a base e a ponta, do lado direito
ESPETO = {1: (px(1232, 181, 1.0), px(1250, 138, 10.2)), 2: (px(1262, 159, .9), px(1298, 109, 10.5))}
# as placas: centro no perfil, comprimento e altura (pixels), giro, a que distância do meio e quanto se deitam para fora; e em que osso
PLACA = {1: ("pescoco2", (808, 150), (30, 30), 45, 1.9, 6), 2: ("pescoco1", (860, 154), (36, 37), -29, 2.1, 7), 3: ("corpo", (906, 158), (45, 51), 33, 3.7, 11), 4: ("corpo", (965, 125), (59, 74), 33, 4.7, 12),
         5: ("corpo", (1044, 122), (59, 56), -28, 4.3, 12), 6: ("corpo", (1096, 150), (48, 45), -28, 3.2, 10), 7: ("cauda1", (1143, 166), (32, 32), 46, 1.9, 6), 8: ("cauda2", (1193, 164), (28, 27), 33, 0, 0)}


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "stegas"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); cauda(self); placas(self); patas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def lado(self, osso, nome, canto, larg, comp, alt, giro, x=0.0, **k):
        """Uma caixa medida no perfil: o canto de cima e da frente, o comprimento e a altura, em pixels; `giro` positivo desce para a cauda; `larg` e `x` em unidades."""
        a = math.radians(giro); c = np.array(canto, float) + np.array((math.cos(a), math.sin(a))) * comp / 2 + np.array((-math.sin(a), math.cos(a))) * alt / 2; self.caixa(osso, nome, px(*c, x), (larg, alt / U, comp / U), giro, **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta; `tras`: para onde ficam as costas dela, e `fund` é a medida nesse rumo."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; t = np.array(tras, float); t = uni(t - d * (t @ d)); self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(np.stack([np.cross(d, t), d, t], 1)), **k)


def corpo(m):
    m.osso("corpo", None, px(1040, 205)); q = dict(tipo="corpo")          # gira no quadril: é ele que abaixa a frente
    m.lado("corpo", "tronco", (932, 155), 15, 78, 122, -8.5, **q); m.lado("corpo", "ventre", (948.6, 215), 11.3, 126, 60, -11, tipo="ventre")
    m.lado("corpo", "garupa", (1002, 139), 13, 62, 92, 9, **q); m.lado("corpo", "quadril", (1030.7, 155.6), 10.7, 60, 68, 9, **q)
    m.lado("corpo", "ombro", (895, 186), 13.1, 52, 58, -20, **q); m.lado("corpo", "peito", (885, 181), 11, 74, 70, 14.5, **q)


def cabeca(m):
    m.osso("pescoco1", "corpo", px(884, 212)); m.lado("pescoco1", "pescoco1", (856, 165.5), 7.4, 56, 56, 30, tipo="corpo")
    m.osso("pescoco2", "pescoco1", px(846, 190)); m.lado("pescoco2", "pescoco2", (797, 158), 6.2, 60, 49, 8, tipo="corpo")
    m.osso("cabeca", "pescoco2", px(800, 184)); m.lado("cabeca", "cranio", (752, 166), 7, 52, 44, -8, tipo="cranio"); m.lado("cabeca", "focinho", (713, 179), 5, 44, 29, -8, tipo="focinho", tex=(5, 4, 6))
    for l, s in (("_d", 1), ("_e", -1)): m.lado("cabeca", "olho" + l, (768.3, 180.7), .5, 14, 7.2, -8, s * 3.36, tipo="olho", tex=(1, 1, 2))
    m.osso("palpebra", "cabeca", px(775, 183))
    for l, s in (("_d", 1), ("_e", -1)): m.lado("palpebra", "palpebra" + l, (767.4, 179.9), .5, 15.6, 9, -8, s * 3.2, tipo="palpebra", tex=(1, 1, 2))
    m.osso("mandibula", "cabeca", px(762, 203)); m.lado("mandibula", "mandibula", (722.6, 205), 4.3, 42, 10.5, -8, tipo="mandibula", tex=(4, 2, 6)); m.osso("lingua", "mandibula", px(750, 204)); m.lado("lingua", "lingua", (728, 203), 2.2, 26, 3.5, -8, tipo="lingua", tex=(2, 1, 4))


def cauda(m):
    q = dict(tipo="corpo")
    for i, (j, c, l, comp, alt, g) in enumerate((((1084, 202), (1057.6, 167.4), 9, 62, 60, 8), ((1116, 203), (1103, 181), 7.1, 77, 46.5, -3), ((1178, 199), (1159.3, 183.3), 5.2, 56, 40, -18), ((1222, 182), (1203.6, 176.4), 3.4, 58, 28, -36), ((1258, 152), (1247, 152), 2.2, 58, 16, -60))):
        n = f"cauda{i}"; m.osso(n, f"cauda{i - 1}" if i else "corpo", px(*j)); m.lado(n, n, c, l, comp, alt, g, **q)
    for i, (a, b) in ESPETO.items():
        n = f"espeto{i}"; m.par(n, "cauda3", a); d = uni(b - a); L = np.linalg.norm(b - a); m.tubo(n, n + "a", a + d * L * .62, a - d * .6, 1.75, 1.75, dois=True, tipo="espeto", tex=(2, 6, 2)); m.tubo(n, n + "b", b, a + d * L * .56, 1.0, 1.0, dois=True, tipo="ponta", tex=(1, 5, 1))


def placas(m):
    for i, (o, (X, Y), (comp, alt), g, x, t) in PLACA.items():
        c = px(X, Y, x); a = math.radians(t); base = c - np.array((math.sin(a), math.cos(a), 0)) * (comp + alt) / U * .3          # a raiz dela, já dentro do corpo
        (m.par if x else m.osso)(f"placa{i}", o, base); m.caixa(f"placa{i}", f"placa{i}", c, (1.25, alt / U, comp / U), g, 0, -t, dois=x > 0, tipo="placa")


def patas(m):
    f, t = PATA["f"], PATA["t"]; m.par("braco", "corpo", f[0]); m.par("antebraco", "braco", f[1]); m.par("mao", "antebraco", f[2]); m.par("coxa", "corpo", t[0]); m.par("canela", "coxa", t[1]); m.par("pe", "canela", t[2])
    q = dict(dois=True, tipo="pata"); m.lado("braco", "braco", (904, 228), 4.2, 35, 62, -17, 7.4, **q); m.lado("antebraco", "antebraco", (921.4, 273.5), 4.5, 34, 47, 9, 7.72, **q)
    m.lado("coxa", "coxa", (1038, 171), 5.2, 50, 82, 14.7, 7.65, **q); m.lado("canela", "canela", (1022, 252), 4.6, 34, 57, -9.3, 7.75, **q)
    for o, x0, x1, x in (("mao", 918.5, 949.5, 7.7), ("pe", 1032, 1064.5, 7.9)):
        m.caixa(o, o, px((x0 + x1) / 2, 328 - 10.95, x), (5, 2.9, (x1 - x0) / U), dois=True, tipo="pe", tex=(5, 3, 4))
        for i, k in enumerate((-2.0, 0, 2.0)): m.caixa(o, f"garra{i}_{o}", px(x0 - 1.4, 328 - 6.9, x + k), (1.16, 1.96, 1.5), dois=True, tipo="garra", tex=(1, 2, 1))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
