"""
Boongalong: ossos e caixas. As medidas são da imagem de referência (referencia.png: de cima, de baixo, de perfil e de frente), em unidades de 8,1 pixels do perfil dela,
que são também os quadradinhos da textura: x para o lado, y para cima, z para a cauda, com z = 0 no meio da barriga. Frente = -z; o lado direito dele é +x; um giro em
x positivo levanta o focinho. Os comprimentos e as alturas são os do perfil e as larguras, as vistas de cima e de frente.

Aqui a boca está fechada, como quando ele está calmo; na imagem a mandíbula está a ABERTA graus. A vela e as chamas da cauda são folhas finas, recortadas pela textura,
tiradas do perfil da imagem (ver pintura.py); a vela tem seis, uma por nervura, cada uma no seu osso e no seu plano, para ondular e se fechar como um leque sem que uma pisque na outra. O que difere da imagem: os dentes têm a raiz na
gengiva, sem nenhum solto no ar, e são iguais dos dois lados; as peças entram umas nas outras nas juntas.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.1; Z0, CHAO = 300.0, 811.0; ESCALA = .056          # blocos por unidade: 2,6 de altura (com a vela) e 4,6 de comprimento
ABERTA = 23.5


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


def px(X, Y, x=0.0): """Um ponto do perfil da imagem, em pixels, para o modelo."""; return np.array((x, (CHAO - Y) / U, (X - Z0) / U))
# a cabeça tem os seus próprios eixos, inclinados como na imagem: `s` da ponta do focinho para trás e `h` do alto para baixo, em pixels
CAI = 14.3; _c, _s = math.cos(math.radians(CAI)), math.sin(math.radians(CAI))
def cab(s, h, x=0.0): return px(49 + s * _c + h * _s, 629 - s * _s + h * _c, x)
def pesc(s, d=0.0, x=0.0): """No pescoço: `s` da nuca para trás, `d` para baixo."""; c, q = math.cos(math.radians(19.5)), math.sin(math.radians(19.5)); return px(143.5 + s * c - d * q, 643 + s * q + d * c, x)

EIXO = cab(98, 40.5)          # a dobradiça da mandíbula
# os quatro membros, do lado direito dele: f = os da frente (cotovelo para trás), t = os de trás (joelho para a frente e para fora)
MEMBRO = dict(f=dict(raiz=px(233, 684, 7.5), meio=px(254.5, 744, 8.9), pe=px(231, 793, 9.0), giro=8.0), t=dict(raiz=px(398, 668, 6.0), meio=px(374, 741, 8.4), pe=px(394, 791, 8.0), giro=30.0))
# as folhas recortadas: osso, pé (em pixels), quanto se inclina para trás, colunas, fileiras para cima e para baixo do pé
VELA = [("vela1", "peito", (231, 625), -14, 9, 12, 2), ("vela2", "peito", (262, 622), -5, 9, 20, 2), ("vela3", "corpo", (290, 621), 5, 9, 24, 2), ("vela4", "corpo", (326, 622), 14, 9, 21, 2), ("vela5", "quadril", (360, 630), 18, 9, 16, 2), ("vela6", "quadril", (390, 637), 24, 11, 10, 2)]
CHAMA = [("chama1", "rabo1", (463, 668), 18, 5, 4, 2), ("chama2", "rabo1", (489, 677), 18, 3, 2, 2), ("chama3", "rabo2", (520, 696), 11.5, 4, 2, 2), ("chama4", "rabo3", (577, 710), 2, 8, 5, 2), ("chama5", "rabo4", (645, 730), 12, 10, 6, 1)]


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "boongalong"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); membros(self); cauda(self); folhas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta; `tras`: para onde ficam as costas dela, e `fund` é a medida nesse rumo."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; t = np.array(tras, float); t = uni(t - d * (t @ d)); self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(np.stack([np.cross(d, t), d, t], 1)), **k)


def corpo(m):
    m.osso("corpo", None, px(305, 680)); m.osso("peito", "corpo", px(264, 676)); m.osso("quadril", "corpo", px(345, 674))
    m.caixa("corpo", "barriga", px(307, 673), (12.0, 12.6, 11.2), tipo="tronco", tex=(12, 12, 11)); m.caixa("peito", "torax", px(236.5, 675.2), (11.7, 12.35, 7.7), tipo="tronco", tex=(12, 12, 8)); m.caixa("quadril", "garupa", px(382.6, 678.7), (9.5, 10.0, 10.6), rx=13, tipo="garupa", tex=(10, 10, 11))
    m.osso("pescoco1", "peito", pesc(74)); m.osso("pescoco2", "pescoco1", pesc(36)); m.caixa("pescoco1", "pescoco1", pesc(60), (8.3, 9.25, 6.6), rx=19.5, tipo="pescoco", tex=(8, 9, 7)); m.caixa("pescoco2", "pescoco2", pesc(18), (6.7, 8.9, 5.2), rx=19.5, tipo="pescoco", tex=(7, 9, 5))
    m.caixa("pescoco2", "nuca", pesc(-6, 3), (5.5, 6.4, 4.0), rx=10, tipo="nuca")          # por dentro: quando a cabeça se move não abre vão


def cabeca(m):
    m.osso("cabeca", "pescoco2", pesc(-2, -4)); m.osso("mandibula", "cabeca", EIXO); m.osso("lingua", "mandibula", cab(60, 42)); m.osso("palpebra", "cabeca", cab(73, 17))
    def cx(osso, nome, w, s, h, **k): m.caixa(osso, nome, cab(sum(s) / 2, sum(h) / 2), (w, (h[1] - h[0]) / U, (s[1] - s[0]) / U), rx=-CAI, **k)
    cx("cabeca", "cranio", 8.1, (47.5, 99), (-.9, 40.6), tipo="cranio", tex=(16, 10, 12)); cx("cabeca", "focinho", 6.4, (0, 50), (0, 40.2), tipo="focinho", tex=(6, 5, 6)); cx("cabeca", "bochecha", 7.3, (64, 97), (36, 51), tipo="bochecha", tex=(7, 2, 4))
    cx("mandibula", "queixada", 8.8, (52.5, 100.5), (39.4, 63.8), tipo="queixada", tex=(9, 3, 6)); cx("mandibula", "queixo", 5.55, (3.5, 56), (40.6, 62.4), tipo="queixo", tex=(6, 3, 6)); cx("lingua", "lingua", 2.5, (14, 62), (36.4, 43), tipo="lingua", tex=(3, 1, 6))
    for l, s in (("_d", 1), ("_e", -1)): m.caixa("palpebra", "palpebra" + l, cab(73, 17, s * 3.65), (.5, 2.05, 2.3), rx=-CAI, tipo="palpebra", tex=(1, 2, 2))
    # os dentes: um passo só dos dois lados; os de cima por fora do queixo, os de baixo por dentro do focinho
    d = dict(tipo="dente", tex=(1, 1, 1)); e = (("_d", 1), ("_e", -1))
    for l, k in e:
        for i in range(4): c = 4.4 + 12.8 * i; m.caixa("cabeca", f"dente_c{i}{l}", cab(c, 43.6, k * 2.9), (.36, 1.5, .92), rx=-CAI, **d)
        for i in range(3): c = 11.6 + 12.8 * i; m.caixa("mandibula", f"dente_b{i}{l}", cab(c, 38, k * 2.42), (.44, 1.4, .92), rx=-CAI, **d)
        m.caixa("cabeca", "dente_cf" + l, cab(2.7, 43.6, k * 1.15), (.92, 1.5, .36), rx=-CAI, **d); m.caixa("mandibula", "dente_bf" + l, cab(6.2, 38, k * .85), (.92, 1.4, .44), rx=-CAI, **d)
    # as presas: saem do canto da boca para fora e viram para a frente e para cima
    r, c, p = px(108, 655, 3.2), px(93, 668.5, 5.15), px(37, 638, 7.75); f = uni(c - r); g = uni(p - c)
    m.tubo("cabeca", "presa1", c + f * .75, r, 2.2, 2.2, tras=(.7, 0, -.7), dois=True, tipo="presa", tex=(2, 3, 2)); m.tubo("cabeca", "presa2", p, c - g * 1.0, 2.4, 2.4, tras=(1, 1, 0), dois=True, tipo="presa", tex=(2, 9, 2))


def membros(m):
    for k, v in MEMBRO.items():
        a, b, c, g = v["raiz"], v["meio"], v["pe"], math.radians(v["giro"]); tras = (-math.sin(g), 0, math.cos(g)); n = lambda s: s + "_" + k; q = dict(dois=True, tras=tras, tipo="perna"); w = ((4.5, 4.5), (4.0, 4.1)) if k == "f" else ((4.6, 5.0), (4.05, 4.3))
        m.par(n("braco"), "corpo" if k == "f" else "quadril", a); m.par(n("canela"), n("braco"), b); m.par(n("pe"), n("canela"), c)
        m.tubo(n("braco"), n("braco"), a, b, *w[0], (.9 if k == "f" else 1.6, .5), **q); m.tubo(n("canela"), n("canela"), b, c, *w[1], (.95, .55), **q)
        R = rot(0, -v["giro"], 0); o = np.array((c[0], 0, c[2])); m.caixa(n("pe"), n("pe"), o + R @ np.array((0, 1.3, -.35)), (5.2, 2.6, 4.5), ry=-v["giro"], dois=True, tipo="pe", tex=(5, 3, 5))
        # três dedos abertos em leque, cada um com a sua unha, um pouco mais larga do que ele
        for i, (x, ab) in enumerate(((1.75, 34), (0, 0), (-1.75, -32))):
            y = v["giro"] + ab; D = rot(0, -y, 0); p = o + R @ np.array((x, 0, -2.0 if i == 1 else -1.7)); f = D @ np.array((0, 0, -1.0)); L = (3.0, 3.1, 2.7)[i]
            m.caixa(n("pe"), n(f"dedo{i}"), p + f * L / 2 + (0, .96, 0), (1.3, 1.64, L), ry=-y, dois=True, tipo="dedo", tex=(1, 2, 3)); m.caixa(n("pe"), n(f"unha{i}"), p + f * (L + .42) + (0, .99, 0), (1.46, 1.85, 1.3), ry=-y, dois=True, tipo="unha", tex=(1, 2, 1))


def cauda(m):
    for n, pai, piv, fim, sobe, L, w, h in (("rabo1", "quadril", (430, 690), (487, 712), 18, 75, 6.8, 8.0), ("rabo2", "rabo1", (482, 710), (539.5, 725), 11.5, 66, 5.2, 6.05), ("rabo3", "rabo2", (536, 724), (604.5, 728), 1.8, 72, 3.5, 4.05), ("rabo4", "rabo3", (602, 728), (683.5, 746), 12, 84, 1.95, 2.1)):
        a = math.radians(sobe); m.osso(n, pai, px(*piv)); m.caixa(n, n, px(fim[0] - math.cos(a) * L / 2, fim[1] - math.sin(a) * L / 2), (w, h, L / U), rx=sobe, tipo="rabo")


def folhas(m):
    """A vela e as chamas da cauda: em cada uma a coluna 0 é a da frente e a fileira 0, a de cima."""
    m.FOLHAS = {}
    for i, (n, pai, pe, g, col, cima, baixo) in enumerate(VELA + CHAMA):
        a = math.radians(g); alto = np.array((math.sin(a), -math.cos(a))); c = np.array(pe) + alto * U * (cima - baixo) / 2; m.osso(n, pai, px(*pe)); m.FOLHAS[n] = (np.array(pe, float), a, col, cima, baixo)
        m.caixa(n, n, px(*c, (-.30, .06, -.18, .18, -.06, .30)[i] if i < len(VELA) else (-.07, .07)[i % 2]), (.1, cima + baixo, col), rx=g, tipo="folha", tex=(1, cima + baixo, col))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
