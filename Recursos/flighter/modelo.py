"""
Flighter: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente e de perfil, na mesma escala), em unidades de 7 pixels dela, que são também
os quadradinhos da textura: x para o lado, y para cima, z para a cauda. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O modelo parado é a pose da imagem: o tronco inclinado para a frente (`T` graus), as asas abertas. No quadro do tronco, `a` desce pela barriga e `b` vai para as costas.
Cada asa tem três trechos; as dobras entre eles (cotovelo e punho) são paralelas ao tronco, então a pele, uma placa fina por trecho, nunca se abre: a asa bate, se
fecha como leque e serve de perna.

O que difere da imagem: a garra do punho e as dos pés têm volume e nascem do osso, e a mandíbula só é vermelha por dentro (pedido do autor).
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 7.0; Z0, CHAO, XC = 1000.0, 358.0, 336.0; ESCALA = 5.25 / 74.9          # blocos por unidade: 5,25 de envergadura
T = 27.5


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def px(X, Y, x=0.0): """Um ponto do perfil da imagem (em terços de pixel, a partir de 820, 20) para o modelo."""; return np.array((x, (CHAO - 20 - Y / 3) / U, (820 + X / 3 - Z0) / U))


A = np.array((0, -math.cos(math.radians(T)), math.sin(math.radians(T)))); B = np.array((0, math.sin(math.radians(T)), math.cos(math.radians(T)))); O = px(413, 492)          # a quina de cima e da frente do peito
def tr(x, a, b): """Do quadro do tronco para o modelo."""; return O + np.array((x, 0, 0)) + a * A + b * B
def da_frente(X, Y, b): """Um ponto da vista de frente, a `b` unidades da barriga."""; y = (CHAO - Y) / U; return tr((X - XC) / U, (O[1] - y + b * B[1]) / -A[1], b)
G_CAB = -3.5; O_CAB = px(305, 121)
def na_cabeca(x, s, t): """Do eixo da cabeça (para o lado, para a frente, para baixo do alto do crânio) para o modelo."""; return O_CAB + rot(G_CAB, 0, 0) @ np.array([x, -t, -s], float)
G_QUE = -21.0; EIXO = px(188, 270)          # a mandíbula, aberta como na imagem, e a dobradiça dela
# as juntas da asa direita dele
ASA = dict(S=da_frente(470 / 5 + 280, 189, 4.6) * (1, 1, 1), E=da_frente(432, 203, 6.8), W=da_frente(497.5, 172.5, 8.6), F=da_frente(583, 191, 9.6)); ASA["S"] = tr(4.6, *((lambda q: ((q - O) @ A, (q - O) @ B))(ASA["S"])))
PERNA = dict(quadril=px(684, 812, 4.55), joelho=px(669, 893, 4.6), tornozelo=px(742, 958, 4.6))


class Modelo:
    """ossos, cubos e escala (blocos por unidade). PRONTO: os cubos como estão na imagem; `cubos`: os mesmos, dentro do osso `corpo` desvirado."""
    nome = "flighter"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; tronco(self); pescoco(self); cabeca(self); cauda(self); asas(self); pernas(self)
        # o osso `corpo` guarda a inclinação da imagem e tudo dentro dele fica com o tronco em pé: assim as asas batem e se dobram só no y dos seus ossos
        self.PAI = {o["nome"]: o["pai"] for o in self.ossos}; self.GIRO = {o: (-T, 0.0, 0.0) if o == "corpo" else (0.0, 0.0, 0.0) for o in self.PAI}; V = np.array(self.ossos[0]["pivo"]); R = rot(T, 0, 0); self.PRONTO = self.cubos
        for o in self.ossos: o["pivo"] = [round(float(v), 3) for v in V + R @ (np.array(o["pivo"]) - V)]; o["giro"] = self.GIRO[o["nome"]]
        self.cubos = [dict(c, c=V + R @ (c["c"] - V), rot=euler(R @ rot(*c["rot"]))) for c in self.PRONTO]; self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def quina(self, osso, nome, p, rx, larg, comp, fund, **k): """Uma caixa do perfil: `p` é a quina de cima e da frente, `rx` a inclinação."""; self.caixa(osso, nome, np.array(p) + rot(rx, 0, 0) @ np.array((0, -comp / 2, fund / 2)), (larg, comp, fund), rx, **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta; `tras`: para onde ficam as costas dela, e `fund` é a medida nesse rumo."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; t = np.array(tras, float); t = uni(t - d * (t @ d)); self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(np.stack([np.cross(d, t), d, t], 1)), **k)
    def espinho(self, osso, nome, base, d, alto, fundo=.85, larg=.72, **k): """Um espinho fino em pé, com o pé dentro do corpo."""; d = uni(d); self.tubo(osso, nome, base + d * alto, base - d * .7, larg, fundo, **k)


def tronco(m):
    m.osso("corpo", None, tr(0, 11, 4.4)); m.osso("peito", "corpo", tr(0, 11, 4.4)); m.osso("ventre", "corpo", tr(0, 11, 4.4))
    m.quina("peito", "peito", O, -T, 11.3, 11.6, 9.4, tipo="peito", tex=(11, 12, 9)); m.quina("ventre", "ventre", tr(0, 10.2, .95), -T, 10.0, 10.7, 7.9, tipo="ventre", tex=(10, 11, 8))
    for i, (a, h) in enumerate(((1.4, 3.5), (4.6, 3.6), (7.8, 3.3), (11.2, 3.2), (14.4, 2.6))):          # a crista das costas: cada espinho em dois degraus
        o = "peito" if i < 3 else "ventre"; b = 9.4 if i < 3 else 8.85
        for k, (da, q) in enumerate(((0, h), (1.15, h * .58))): m.tubo(o, f"crista{i}{'ab'[k]}", tr(0, a + da, b + q), tr(0, a + da, b - .7), .82 - .26 * k, 1.25, tras=A, tipo="crista", tex=(1, max(1, round(q + .7)), 1))


def pescoco(m):
    m.osso("pescoco1", "peito", tr(0, .6, 4.4)); m.osso("pescoco2", "pescoco1", px(452, 330)); m.quina("pescoco1", "pescoco1", px(392, 345), -25, 6.1, 7.6, 6.5, tipo="pescoco", tex=(6, 8, 6)); m.quina("pescoco2", "pescoco2", px(290, 256), -51, 4.8, 8.2, 5.1, tipo="pescoco", tex=(5, 8, 5))
    d2 = rot(-51, 0, 0) @ (0, 0, 1.0); u2 = rot(-51, 0, 0) @ (0, -1.0, 0); c2 = px(290, 256) + d2 * 5.1; d1 = rot(-25, 0, 0) @ (0, 0, 1.0); u1 = rot(-25, 0, 0) @ (0, -1.0, 0); c1 = px(392, 345) + d1 * 6.5
    for i, (s, h) in enumerate(((1.2, 2.2), (2.75, 1.7), (4.3, 2.5), (5.8, 2.3), (7.2, 2.2))): m.espinho("pescoco2", f"espinho{i}", c2 + u2 * s, d2 - u2 * .55, h, tras=u2, tipo="espinho", tex=(1, 3, 1))
    for i, (s, h) in enumerate(((.7, 2.2), (2.5, 2.8), (4.3, 2.9))): m.espinho("pescoco1", f"espinho{i + 5}", c1 + u1 * s, d1 - u1 * .3, h, tras=u1, tipo="espinho", tex=(1, 3, 1))


def cabeca(m):
    m.osso("cabeca", "pescoco2", px(338, 235)); m.osso("mandibula", "cabeca", EIXO); m.osso("palpebra", "cabeca", na_cabeca(0, 4.4, 3.2))
    def cx(osso, nome, x, s, t, **k): x = x if isinstance(x, tuple) else (-x, x); m.caixa(osso, nome, na_cabeca(sum(x) / 2, sum(s) / 2, sum(t) / 2), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_CAB, **k)
    cx("cabeca", "cranio", 4.2, (0, 7.6), (0, 7.4), tipo="cranio", tex=(8, 9, 9)); cx("cabeca", "focinho", 2.85, (6.8, 13.0), (2.6, 6.85), tipo="focinho", tex=(6, 5, 6)); cx("cabeca", "palato", 2.35, (6.4, 12.7), (6.3, 6.98), tipo="ceu", tex=(5, 1, 6))
    for l, s in (("_d", 1), ("_e", -1)):
        cx("cabeca", "presa" + l, tuple(sorted((s * 1.72, s * 2.7))), (11.55, 12.5), (6.2, 11.0), tipo="presa", tex=(1, 5, 1)); cx("palpebra", "palpebra" + l, tuple(sorted((s * 3.8, s * 4.14))), (3.35, 5.25), (3.0, 4.35), tipo="palpebra", tex=(1, 1, 2))
    # a mandíbula: uma concha rasa, com a borda de pele em volta do vermelho
    J = rot(G_QUE, 0, 0); f = px(63, 317); j = lambda nome, x, s, t, **k: m.caixa("mandibula", nome, f + np.array((sum(x) / 2, 0, 0)) + J @ np.array((0, -sum(t) / 2, sum(s) / 2)), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_QUE, **k)
    j("queixo", (-2.5, 2.5), (0, 8.3), (0, 1.5), tipo="queixo", tex=(5, 2, 8)); j("lingua", (-1.0, 1.0), (1.3, 7.4), (-.28, .5), tipo="lingua", tex=(2, 1, 6))
    # as orelhas: a concha em quatro colunas, cada uma mais baixa do que a anterior, e a borda grossa do lado de dentro
    u = uni((.38, 1.0, .46)); w = np.array((.78, 0, .51)); w[1] = -(u[0] * w[0] + u[2] * w[2]) / u[1]; w = uni(w); n = np.cross(w, u); q = na_cabeca(0, 1.7, 1.7) + (1.75, 0, 0); m.par("orelha", "cabeca", q + w * 1.4 + u * .5); R = np.stack([w, u, n], 1); e = euler(R)
    for i, h in enumerate((8.0, 7.5, 6.9, 6.1)): m.caixa("orelha", f"orelha{i}", q + w * (1.12 * (i + .5)) + u * (h / 2 - .3), (1.12, h, 1.05), *e, dois=True, tipo="orelha", tex=(1, round(h), 1))
    m.caixa("orelha", "orla", q + w * .25 + u * 2.7 + n * -1.0, (1.5, 5.8, 1.7), *e, dois=True, tipo="orla", tex=(1, 6, 1))


def cauda(m):
    d = rot(27.5, 0, 0); c1 = px(905, 800); m.osso("cauda1", "ventre", px(752, 770)); m.osso("cauda2", "cauda1", px(880, 838)); m.osso("cauda3", "cauda2", px(966, 878))
    def parte(osso, nome, topo, g, larg, alto, comp, **k): R = rot(g, 0, 0); m.caixa(osso, nome, topo + R @ np.array((0, -alto / 2, -comp / 2)), (larg, alto, comp), g, **k)
    parte("cauda1", "cauda1", c1, 27.5, 4.3, 4.2, 9.2, tipo="cauda", tex=(4, 4, 9)); parte("cauda2", "cauda2", px(977, 856), 23, 2.9, 2.5, 5.2, tipo="cauda", tex=(3, 3, 5)); parte("cauda3", "cauda3", px(1042, 896), 23, 1.5, 1.2, 4.9, tipo="cauda", tex=(1, 1, 5))
    for i, (s, h) in enumerate(((5.0, 1.9), (3.1, 1.7), (1.2, 1.3))): m.espinho("cauda1", f"espinho{i + 8}", c1 - d @ np.array((0, 0, s)), d @ np.array((0, 1.0, -.1)), h, tras=(0, 0, 1), tipo="espinho", tex=(1, 3, 1))


def coluna(p): q = np.array(p, float) - O; return q[0], q @ A, q @ B
def asas(m):
    S, E, W, F = (ASA[k] for k in "SEWF"); m.par("asa1", "peito", S); m.par("asa2", "asa1", E); m.par("asa3", "asa2", W); m.PLACAS = {}
    d = uni(F - W); G = F + d * 2.2          # a ponta do dedo, que passa da pele
    for i, (o, p, q, h, f, so) in enumerate((("asa1", S, E, 3.0, 2.7, (.8, 1.1)), ("asa2", E, W, 2.55, 2.4, (.9, 1.0)), ("asa3", W, F, 2.1, 2.0, (.7, .2)))):
        (x0, a0, b0), (x1, a1, b1) = coluna(p), coluna(q); e = uni((x1 - x0) * np.array((1.0, 0, 0)) + (b1 - b0) * B); R = np.stack([e, -A, np.cross(e, -A)], 1); L = math.hypot(x1 - x0, b1 - b0); t = uni(q - p); n = R[:, 2]; c = np.cross(n, t)
        m.caixa(o, "osso_" + o, (p + q) / 2 + t * (so[1] - so[0]) / 2 - n * .25, (np.linalg.norm(q - p) + sum(so), h, f), *euler(np.stack([t, c, n], 1)), dois=True, tipo="osso_asa", tex=(round(np.linalg.norm(q - p) + sum(so)), round(h), round(f)))
        topo, fundo = min(a0, a1) - .5, (24.5, 21.5, 19.5)[i]; ini, fim = (0, -.24, -.24)[i], L + (.24, .24, .9)[i]          # a placa da pele; o que sobra dela é transparente
        m.PLACAS["pele" + str(i + 1)] = (p, e, a0, a1, L, topo, fundo, ini, fim); m.caixa(o, "pele" + str(i + 1), p - A * (a0 - (topo + fundo) / 2) + e * (ini + fim) / 2 + n * (.14, .0, .14)[i], (fim - ini, fundo - topo, .16), *euler(R), dois=True, tipo="membrana", tex=(round(fim - ini), round(fundo - topo), 1))
        if i == 1:          # a garra do punho: a mão dele, quando anda
            g = uni(e * .28 - A * .95 - n * .12); k = uni(e * .8 - A * .62 - n * .3); r = q - A * .6; m.par("polegar", "asa2", r); m.tubo("polegar", "polegar", r + g * 2.5, r - g * .5, 1.15, 1.2, tras=n, dois=True, tipo="osso_asa", tex=(1, 3, 1)); m.tubo("polegar", "unha_polegar", r + g * 2.1 + k * 1.4, r + g * 2.1 - k * .45, 1.35, 1.35, tras=n, dois=True, tipo="garra", tex=(1, 3, 1)); m.tubo("polegar", "ponta_polegar", r + g * 2.1 + k * 2.3, r + g * 2.1 + k * 1.4, .75, .75, tras=n, dois=True, tipo="garra", tex=(1, 1, 1))
    m.tubo("asa3", "dedo", F - d * .6, G, 1.5, 1.24, tras=B, dois=True, tipo="osso_asa", tex=(1, 3, 1)); k = uni(d * .35 + A * .9); m.tubo("asa3", "unha_dedo", G - d * .5 - k * .4, G - d * .5 + k * 2.3, 1.05, 1.6, tras=B, dois=True, tipo="garra", tex=(1, 3, 1))


def pernas(m):
    q, j, t = (PERNA[k] for k in ("quadril", "joelho", "tornozelo")); m.par("coxa", "ventre", q); m.par("canela", "coxa", j); m.par("pe", "canela", t)
    m.tubo("coxa", "coxa", px(676, 788, 4.6), px(669, 905, 4.6), 3.1, 3.9, dois=True, tipo="coxa", tex=(3, 6, 4)); u = uni(px(753, 955) - px(669, 889)); m.tubo("canela", "canela", j - u * 1.0, t + u * .45, 2.84, 2.5, tras=(0, 1, 0), dois=True, tipo="canela", tex=(3, 5, 2))
    for i, x in enumerate((-1.0, 1.0)):          # dois dedos: um nó para a frente e a garra, que se fecha para trás
        r = t + (x, -.2, .1); a = r + np.array((0, -1.05, -1.7)); f = a + np.array((0, -1.9, .55)); n = f"dedo{i}"; m.par(n, "pe", r); m.tubo(n, n, r, a, 1.05, 1.2, (.5, .35), tras=(0, 1, 0), dois=True, tipo="dedo", tex=(1, 3, 1)); m.tubo(n, f"unha{i}", a + (0, .5, -.15), f, 1.28, 1.35, dois=True, tipo="garra", tex=(1, 2, 1)); m.tubo(n, f"ponta{i}", f + (0, .3, -.1), f + (0, -.75, .35), .75, .8, dois=True, tipo="garra", tex=(1, 1, 1))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.PRONTO])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2)); print({k: [round(float(x), 1) for x in coluna(v)] for k, v in ASA.items()})
