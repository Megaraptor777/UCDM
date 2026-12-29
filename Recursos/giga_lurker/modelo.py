"""
Giga Lurker: ossos e caixas. As medidas são da imagem de referência (referencia.png: de cima, de baixo, de perfil e de frente, na mesma escala), em unidades de 5,5
pixels dela, que são também os quadradinhos da textura: x para o lado, y para cima, z para a cauda. Frente = -z; o lado direito dele é +x; um giro em x positivo
levanta o focinho.

O que difere da imagem: cada pé tem três garras grossas, cada uma na ponta do seu dedo (na imagem são dois fiapos); os espinhos têm espessura, e a ponta de cada um
encosta no resto; os dentes têm todos o mesmo passo e a raiz na gengiva; as peças entram umas nas outras nas juntas. O `papo` fica escondido dentro da garganta: é o
que incha antes do cuspe, e o que desce quando ele engole.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 5.5; Z0, CHAO = 350.0, 735.0; ESCALA = .17          # blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


def px(X, Y, x=0.0): """Um ponto do perfil da imagem, em pixels, para o modelo."""; return np.array((x, (CHAO - Y) / U, (X - Z0) / U))


# as patas, no plano de cada uma: `s` para fora a partir do quadril, `y` para cima. PERNA: o quadril, quanto se vira para a cauda e quanto se alonga. f = da frente, m = do meio, t = de trás
PATA = dict(quadril=(0.0, 17.3), coxa=(7.9, 17.0), joelho=(14.4, 23.6), canela=(18.7, 14.4), tarso=(17.5, 7.0), pe=(19.0, 1.7)); PERNA = dict(f=((5.2, -4.5), -22.6, 1.0), m=((4.6, 2.2), 7.0, 1.0), t=((4.2, 8.5), 43.0, 1.27)); PARES = "fmt"
BRACO = dict(ombro=px(270, 618, 8.9), cotovelo=px(247, 657, 10.6), pulso=px(206, 630, 10.7))
PESCOCO = dict(base=px(244, 585), a=px(234, 552), b=px(222, 521), c=px(201, 499), cabeca=px(172, 481))          # as juntas, do peito para a cabeça
G_CAB = -8.0; O_CAB = px(164.5, 453.8)          # a cabeça: a quina de cima e de trás do crânio, e quanto o focinho desce
def na_cabeca(x, s, t): """Do eixo da cabeça (para o lado, para a frente, para baixo do alto do crânio) para o modelo."""; return O_CAB + rot(G_CAB, 0, 0) @ np.array([x, -t, -s], float)
G_QUE = -28.0; EIXO = (1.0, 6.4)          # a mandíbula, aberta como na imagem, e a dobradiça dela (para a frente, para baixo)
def na_pata(k, s, y, w=0.0):
    (x0, z0), g, e = PERNA[k]; a = math.radians(g); s = s * e; return np.array([x0 + s * math.cos(a) - w * math.sin(a), y, z0 + s * math.sin(a) + w * math.cos(a)])


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "giga_lurker"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); abdomen(self); cabeca(self); bracos(self); patas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def bloco(self, osso, nome, x, y, z, **k):
        """Uma caixa reta, de um canto ao outro."""
        q = np.array([x, y, z], float); self.caixa(osso, nome, q.mean(1), q[:, 1] - q[:, 0], **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta; `tras`: para onde ficam as costas dela, e `fund` é a medida nesse rumo."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; t = np.array(tras, float); t = uni(t - d * (t @ d)); self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(np.stack([np.cross(d, t), d, t], 1)), **k)
    def espinho(self, osso, nome, X, Y, alturas, w, ponta=None, giro=0.0, raiz=1.2, esp=.76):
        """
        Um espinho em degraus no plano do meio. (X, Y), em pixels: a ponta da frente da base; `alturas`: as das colunas, da frente para trás, cada uma com `w` de largura
        (tudo em pixels); `ponta`: de onde a onde vai o último degrau, que sobra para trás; `giro`: quanto ele se deita para trás; `raiz`: quanto entra na pele.
        """
        o = px(X, Y); R = rot(giro, 0, 0); w /= U
        def col(i, z, y0, y1, e): c = o + R @ np.array((0, (y0 + y1) / 2, z)); self.caixa(osso, f"{nome}_{i}", c, (e, y1 - y0, w), giro, tipo="espinho", tex=(1, max(1, round(y1 - y0)), 1))
        for i, h in enumerate(alturas): col(i, (i + .5) * w, -raiz, h / U, esp)
        if ponta: col(len(alturas), (len(alturas) + .5) * w, ponta[0] / U, ponta[1] / U, esp)
    def de_lado(self, osso, nome, X, Y, x0, saidas, w, ponta):
        """O mesmo, deitado dos dois lados do abdômen; `x0`: a pele, em unidades; `saidas`: quanto cada coluna sai dela, em pixels."""
        z, y = (X - Z0) / U, (CHAO - Y) / U; w /= U
        for i, (a, b) in enumerate([(-1.0 * U, v) for v in saidas] + [ponta]): a, b = x0 + a / U, x0 + b / U; self.caixa(osso, f"{nome}_{i}", ((a + b) / 2, y, z + (i + .5) * w), (b - a, .76, w), dois=True, tipo="farpa", tex=(max(1, round(b - a)), 1, 1))


def corpo(m):
    m.osso("corpo", None, (0, 18.5, 0)); m.osso("peito", "corpo", px(300, 628))
    for n, l, x, y in (("1", 13.4, (285, 341.5), (594, 662)), ("2", 11.8, (338, 381), (599, 661)), ("3", 10.9, (378, 418), (603, 659.7))): a, b = px(x[0], y[1]), px(x[1], y[0]); m.caixa("corpo", "tronco" + n, (a + b) / 2, (l, b[1] - a[1], b[2] - a[2]), tipo="tronco")
    m.tubo("peito", "peito", px(240, 581), px(300, 637), 13.0, 10.6, tras=(0, 1, 1), tipo="peito")
    J = [PESCOCO[k] for k in ("base", "a", "b", "c", "cabeca")]
    for i, (l, f, s) in enumerate(((10.2, 9.1, (.3, 3.0)), (9.4, 8.7, (.2, 2.6)), (8.9, 8.4, (.25, 2.8)), (8.2, 8.0, (.6, 2.8)))):          # cada trecho entra no de baixo
        n = f"pescoco{i + 1}"; m.osso(n, f"pescoco{i}" if i else "peito", J[i]); m.tubo(n, n, J[i + 1], J[i], l, f, s, tipo="pescoco")
        if i < 3:          # o papo, um palmo para dentro da pele
            o = f"papo{i + 1}"; a, b = J[i + 1], J[i]; d = uni(a - b); fr = uni(np.array((0, 0, -1.0)) + d * d[2]); q = (a + b) / 2 + fr * (f / 2 - 3.2); m.osso(o, n, q); m.tubo(o, o, q + d * 3.1, q - d * 3.1, l - 1.8, 5.4, tipo="papo")
    for i, (o, X, Y, g, h) in enumerate((("pescoco4", 192, 468, 36, (10, 17, 23, 27)), ("pescoco3", 218, 485, 49, (11, 18, 24, 29)), ("pescoco2", 240, 508, 63.4, (11, 18, 24, 29)), ("pescoco1", 253, 537, 69.6, (10, 17, 23, 29)), ("peito", 270, 568, 51, (11, 19, 26, 32)))): m.espinho(o, f"leque{i}", X, Y, h, 5.0, giro=g, raiz=1.6)
    for i, (X, Y, h, w, p) in enumerate(((303, 594, (13, 19, 24, 29, 33), 4.9, (24, 34)), (334, 598, (11, 16, 21, 27, 32), 4.6, (21, 32)), (362.5, 599.5, (8, 15, 21, 27), 4.8, (17, 28)), (388, 603, (9, 14, 19), 4.4, (18, 23)))): m.espinho("corpo", f"dorso{i}", X, Y, h, w, p, raiz=.8)


def abdomen(m):
    # a cintura e seis gomos, cada um entrando no anterior: (junta, x, y, largura, giro)
    m.osso("cintura", "corpo", px(410, 628)); a, b = px(401, 652.5), px(431, 591); m.caixa("cintura", "cintura", px(417, 622), (9.0, 10.4, 6.0), rx=-28, tipo="cintura"); pai = "cintura"
    for i, (x, y, l) in enumerate((((425, 467), (570, 658.5), 17.7), ((465.5, 516.5), (570.4, 658), 17.5), ((514, 553), (571, 654), 16.8), ((550, 589.5), (582, 641.5), 12.2))):
        n = f"abdomen{i + 1}"; m.osso(n, pai, px(x[0] + (0 if i else 4), sum(y) / 2)); pai = n; a, b = px(x[0], y[1]), px(x[1], y[0]); m.caixa(n, n, (a + b) / 2, (l, b[1] - a[1], b[2] - a[2]), tipo="abdomen")
    m.osso("abdomen5", "abdomen4", px(589, 614)); m.caixa("abdomen5", "abdomen5", px(601, 617.5), (9.5, 6.4, 6.4), rx=16, tipo="abdomen"); m.osso("abdomen6", "abdomen5", px(613, 623)); m.caixa("abdomen6", "abdomen6", px(620, 627), (5.4, 3.7, 5.2), rx=20, tipo="abdomen")
    for i, (o, X, Y, h, w, p, g) in enumerate((("abdomen1", 417.5, 570, (-5.5, 2, 7, 12), 4.6, None, 0), ("abdomen1", 442, 570, (7, 17, 23, 28), 4.4, None, 0), ("abdomen2", 470, 570.4, (10, 19, 25, 30), 4.7, (20, 30), 0), ("abdomen2", 497.5, 570.4, (5, 14, 20, 25), 4.4, (15, 25), 0),
        ("abdomen3", 529, 571, (3, 9, 14), 4.8, (12, 17), 0), ("abdomen4", 557.5, 582, (7, 13, 18), 4.3, (15, 22), 0), ("abdomen4", 578, 582, (5, 10, 14), 4.0, (12, 18), 12), ("abdomen5", 600, 599.5, (9, 15, 20), 4.2, (17, 23), 16))): m.espinho(o, f"cauda{i}", X, Y, h, w, p, g, raiz=4.2 if i == 0 else 1.2)
    for i, (o, X, x0, h, p) in enumerate((("abdomen1", 446, 8.85, (11, 20, 26, 26), (23, 33)), ("abdomen2", 489, 8.75, (11, 21, 28, 28), (24, 34)), ("abdomen3", 527, 8.4, (6, 13, 20, 20), (19, 27)), ("abdomen4", 563, 6.1, (8, 13, 13), (11, 18)))): m.de_lado(o, f"farpa{i}", X, 590, x0, h, 4.7 if i < 3 else 4.2, p)
    m.de_lado("abdomen5", "farpa4", 595, 613, 4.75, (6, 10), 4.0, (8, 14))


def cabeca(m):
    m.osso("cabeca", "pescoco4", PESCOCO["cabeca"]); m.osso("mandibula", "cabeca", na_cabeca(0, *EIXO)); m.osso("lingua", "mandibula", na_cabeca(0, 5.0, 6.8)); m.osso("palpebra", "cabeca", na_cabeca(0, 4.4, 2.4))
    def cx(osso, nome, x, s, t, **k): x = x if isinstance(x, tuple) else (-x, x); m.caixa(osso, nome, na_cabeca(sum(x) / 2, sum(s) / 2, sum(t) / 2), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_CAB, **k)
    J = rot(G_QUE - G_CAB, 0, 0); q0 = np.array((0, -EIXO[1], -EIXO[0]))          # no eixo da cabeça, girado na dobradiça
    def jx(osso, nome, x, s, t, **k):
        x = x if isinstance(x, tuple) else (-x, x); q = q0 + J @ (np.array((sum(x) / 2, -sum(t) / 2, -sum(s) / 2)) - q0); m.caixa(osso, nome, na_cabeca(q[0], -q[2], -q[1]), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_QUE, **k)
    cx("cabeca", "cranio", 4.5, (0, 8.2), (0, 6.2), tipo="cranio", tex=(9, 6, 8)); cx("cabeca", "focinho", 3.1, (7.9, 12.3), (2.0, 6.15), tipo="focinho", tex=(6, 4, 4)); cx("cabeca", "nariz", 3.04, (12.0, 15.0), (2.95, 6.2), tipo="nariz", tex=(6, 3, 3)); cx("cabeca", "ceu", 2.6, (6.0, 14.6), (5.8, 6.45), tipo="ceu", tex=(5, 1, 9))
    for l, s in (("_d", 1), ("_e", -1)):
        cx("cabeca", "olho" + l, tuple(sorted((s * 4.2, s * 4.74))), (3.4, 5.4), (2.15, 3.35), tipo="olho", tex=(1, 1, 2)); cx("palpebra", "palpebra" + l, tuple(sorted((s * 4.0, s * 4.42))), (3.25, 5.55), (2.0, 3.5), tipo="palpebra", tex=(1, 1, 2))
    # a mandíbula: a bochecha clara, que gira com ela por fora do crânio, o corpo e o queixo
    jx("mandibula", "bochecha", 4.62, (-.3, 2.9), (5.0, 8.75), tipo="bochecha", tex=(9, 4, 3)); jx("mandibula", "mandibula", 4.3, (2.6, 6.9), (6.6, 8.9), tipo="mandibula", tex=(9, 2, 4)); jx("mandibula", "queixo", 2.95, (6.5, 14.7), (6.68, 8.8), tipo="queixo", tex=(6, 2, 8)); jx("lingua", "lingua", 1.5, (3.6, 12.2), (6.2, 6.85), tipo="lingua", tex=(3, 1, 9))
    g = .44; PASSO = 2.15
    for l, k in (("_d", 1), ("_e", -1)):
        lado = lambda a, b: tuple(sorted((k * a, k * b)))
        for i, c in enumerate((1.95, 1.95, 1.7, 1.45)): s = 14.3 - i * PASSO; a = (2.3, 3.2) if s > 8.2 else (3.2, 4.1); cx("cabeca", f"dente_c{i}{l}", lado(*a), (s - g, s + g), (5.8, 6.2 + c), tipo="dente", tex=(1, 2, 1))
        cx("cabeca", "dente_cf" + l, lado(.6, 1.48), (14.2, 15.12), (5.85, 7.75), tipo="dente", tex=(1, 2, 1))
        for i, c in enumerate((2.9, 2.6, 2.2, 1.7)): s = 14.3 - (i + .5) * PASSO + (.62 if i == 0 else 0); jx("mandibula", f"dente_b{i}{l}", lado(1.95, 2.83), (s - g, s + g), (6.75 - c, 7.1), tipo="dente", tex=(1, 3 if c > 2.4 else 2, 1))
        jx("mandibula", "dente_bf" + l, lado(.4, 1.25), (13.75, 14.6), (4.6, 7.1), tipo="dente", tex=(1, 2, 1))
        # três espinhos atrás de cada bochecha, em dois trechos, abertos em leque
        for i, (t, y, f) in enumerate(((3.3, .34, 1.0), (5.0, .02, 1.0), (6.9, -.2, .85))):
            a = na_cabeca(k * 4.0, .7, t) ; d = uni((k * .62, y, .78)); m.tubo("cabeca", f"aba{i}a{l}", a + d * 3.7 * f, a, .9, 1.75, tras=(0, 1, 0), tipo="espinho", tex=(1, 4, 2)); m.tubo("cabeca", f"aba{i}b{l}", a + d * 6.1 * f, a + d * 3.3 * f, .68, 1.1, tras=(0, 1, 0), tipo="espinho_ponta", tex=(1, 3, 1))
    p = [px(*a) for a in ((149, 465, 3.2), (178, 437, 6.0), (218, 432, 8.1), (235, 398, 10.4))]          # os chifres: três trechos, sempre mais finos
    for k, (e, f) in enumerate(((3.5, 3.8), (3.0, 3.0), (2.65, 2.75))): m.tubo("cabeca", f"chifre{k}", p[k + 1], p[k], e, f, ((.7, .9, 0)[k], (.6, 1.2, 1.1)[k]), (0, -.4, 1.0), dois=True, tipo="chifre")
    # os dois espinhos do focinho, no meio
    m.espinho("cabeca", "nasal0", 87.5, 480.5, (12.5, 18, 6), 4.9, giro=-7, raiz=.8); m.espinho("cabeca", "nasal1", 110, 471, (17, 20), 5.0, (14, 26), giro=-9, raiz=.8)


def bracos(m):
    B = BRACO; o, c, p = (np.array(B[k]) for k in ("ombro", "cotovelo", "pulso")); m.par("braco", "peito", o); m.par("antebraco", "braco", c); m.par("mao", "antebraco", p); e = uni(c - o)
    m.tubo("braco", "ombro", o - e * 3.6, o + e * 3.6, 5.4, 6.4, dois=True, tipo="ombro"); m.tubo("braco", "braco", o, c, 3.7, 3.9, (0, 1.75), dois=True, tipo="braco"); m.tubo("antebraco", "antebraco", c, p, 3.3, 3.4, (1.6, .7), (0, 1, 0), dois=True, tipo="braco")
    d = uni((-.02, -.72, -.70)); cima = uni((0, .70, -.72)); m.tubo("mao", "palma", p - d * 1.3, p + d * 4.2, 5.2, 3.3, tras=-cima, dois=True, tipo="palma", tex=(5, 6, 3))
    # três dedos na ponta da palma, em dois trechos que se fecham para dentro, e o polegar no lado de dentro; cada um com a sua garra
    for i, (x, g) in enumerate(((1.86, 7), (0, 0), (-1.86, -7))):
        G = rot(0, 0, g); a = p + d * 4.0 + cima * .6 + np.array((x, 0, 0)); d1, d2, d3 = (G @ uni(v) for v in ((0, -.90, -.42), (0, -.97, .25), (0, -.82, .57))); b = a + d1 * 2.5; f = b + d2 * 1.9; n = f"dedo{i}"; m.par(n, "mao", a); m.par(n + "p", n, b)
        m.tubo(n, n, a, b, 1.35, 1.5, (.9, .5), dois=True, tipo="dedo"); m.tubo(n + "p", n + "p", b, f, 1.2, 1.34, (.45, .2), dois=True, tipo="dedo"); m.tubo(n + "p", f"unha{i}", f, f + d3 * 2.0, 1.46, 1.62, (.4, -.8), (0, .6, .8), dois=True, tipo="unha"); m.tubo(n + "p", f"ponta{i}", f + d3 * 1.0, f + d3 * 2.6, .92, 1.0, (0, 0), (0, .6, .8), dois=True, tipo="unha")
    a = p + d * .9 - cima * .4 + np.array((-2.2, 0, 0)); d1 = uni((-.55, -.72, .05)); b = a + d1 * 2.2; d2 = uni((-.08, -.97, .24)); f = b + d2 * 1.6; m.par("polegar", "mao", a)
    m.tubo("polegar", "polegar", a, b, 1.6, 1.65, (.7, .45), dois=True, tipo="dedo"); m.tubo("polegar", "polegar_p", b, f, 1.42, 1.48, (.4, .1), dois=True, tipo="dedo"); m.tubo("polegar", "unha_p", f, f + d2 * 1.35, 1.64, 1.66, (.35, 0), dois=True, tipo="unha"); m.tubo("polegar", "ponta_p", f + d2 * 1.05, f + d2 * 2.4, .95, 1.0, dois=True, tipo="unha")


def patas(m):
    for k, ((_, _), g, e) in PERNA.items():
        P = {n: na_pata(k, *v) for n, v in PATA.items()}; w = na_pata(k, 0, 0, 1) - na_pata(k, 0, 0); q = dict(dois=True, tras=w, tipo="pata")
        m.par("coxa_" + k, "corpo", P["quadril"]); m.par("femur_" + k, "coxa_" + k, P["coxa"]); m.par("canela_" + k, "femur_" + k, P["joelho"]); m.par("tarso_" + k, "canela_" + k, P["tarso"]); m.par("pe_" + k, "tarso_" + k, P["pe"])
        m.caixa("coxa_" + k, "anca_" + k, na_pata(k, 3.1, 17.2), (8.4, 4.4, 4.1), ry=-g, dois=True, tipo="anca"); m.tubo("coxa_" + k, "coxa_" + k, na_pata(k, 5.5, 17.1), P["coxa"], 2.7, 2.9, (0, 1.15), **q); m.tubo("femur_" + k, "femur_" + k, P["joelho"], P["coxa"], 2.62, 2.75, (.75, 1.1), **q)
        m.tubo("canela_" + k, "canela_" + k, P["joelho"], P["canela"], 3.1, 3.05, (1.3, .9), **q); m.tubo("canela_" + k, "perna_" + k, P["canela"], P["tarso"], 3.3, 2.9, (.8, .8), **q); m.tubo("tarso_" + k, "tarso_" + k, P["tarso"], P["pe"], 3.1, 2.76, (.9, .8), **q)
        # o pé, chato no chão, com três dedos: cada garra sai da ponta do seu
        s_ = lambda v: 19.0 + (v - 19.0) / e          # (do mesmo tamanho nas três)
        m.caixa("pe_" + k, "pe_" + k, na_pata(k, s_(20.3), 1.0), (4.6, 1.9, 4.0), ry=-g, dois=True, tipo="pe")
        for i, (x, a) in enumerate(((-1.45, -13), (0, 0), (1.45, 13))):
            u = lambda s, y: na_pata(k, s_(22.2 + s * math.cos(math.radians(a))), y, x + s * math.sin(math.radians(a))); lw = na_pata(k, 0, 0, 1) - na_pata(k, 0, 0); lw = rot(0, -a, 0) @ lw; z = .06 * (i == 1)
            m.tubo("pe_" + k, f"artelho{i}_{k}", u(2.0 + (i == 1) * .5, 1.02 + z), u(-.6, 1.02 + z), 1.45, 1.3, (0, 0), lw, dois=True, tipo="artelho"); m.tubo("pe_" + k, f"garra{i}_{k}", u(1.5 + (i == 1) * .5, 1.12 + z), u(3.5 + (i == 1) * .5, 1.3), 1.0, 1.1, (0, 0), lw, dois=True, tipo="unha"); m.tubo("pe_" + k, f"bico{i}_{k}", u(3.2 + (i == 1) * .5, 1.7), u(4.35 + (i == 1) * .5, .2), .84, .92, (0, 0), lw, dois=True, tipo="unha")


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
