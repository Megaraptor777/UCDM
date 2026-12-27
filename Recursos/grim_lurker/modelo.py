"""
Grim Lurker: ossos e caixas. As medidas são da imagem de referência (referencia.png: de cima, de baixo, de perfil e de frente, na mesma escala), em unidades de 7
pixels dela, que são também os quadradinhos da textura: x para o lado, y para cima, z para a cauda, com z = 0 no par de patas da frente. Frente = -z; o lado direito
dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: a cintura é mais grossa e as mãos têm garras pretas como as dos pés (pedidos do autor); as peças entram umas nas outras nas juntas; os dentes
têm todos o mesmo passo e a raiz na gengiva. O `papo` fica escondido dentro da garganta e se enche antes do cuspe.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 7.0; Z0, CHAO = 354.0, 745.0; ESCALA = 4.0 / 54.2          # blocos por unidade: 4 até a ponta dos chifres


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


def px(X, Y, x=0.0): """Um ponto do perfil da imagem, em pixels, para o modelo."""; return np.array((x, (CHAO - Y) / U, (X - Z0) / U))


# as patas, no plano de cada uma: `s` para fora a partir do quadril, `y` para cima. m = as da frente (retas para o lado), t = as de trás (um pouco viradas para a cauda)
PATA = dict(quadril=(0.0, 16.3), coxa=(8.0, 16.1), joelho=(14.0, 21.0), canela=(14.8, 12.9), tarso=(12.7, 6.8), pe=(13.9, 1.3)); PERNA = dict(m=((5.6, 0.0), 0.0), t=((5.6, 7.3), 11.0))
BRACO = dict(ombro=px(287, 598, 8.1), cotovelo=px(253, 652, 9.1), pulso=px(205, 621, 9.4)); PESCOCO = dict(base=px(226, 574), meio=px(207, 511), cabeca=px(173, 461))
G_CAB = -6.0; O_CAB = px(182, 425.5)          # a cabeça: a quina de cima e de trás do crânio, e quanto o focinho desce
def na_cabeca(x, s, t): """Do eixo da cabeça (para o lado, para a frente, para baixo do alto do crânio) para o modelo."""; return O_CAB + rot(G_CAB, 0, 0) @ np.array([x, -t, -s], float)
G_QUE = -5.0; EIXO = (1.6, 6.9)          # a mandíbula, um pouco aberta como na imagem, e a dobradiça dela (para a frente, para baixo)
def na_pata(k, s, y, w=0.0):
    (x0, z0), g = PERNA[k]; a = math.radians(g); return np.array([x0 + s * math.cos(a) - w * math.sin(a), y, z0 + s * math.sin(a) + w * math.cos(a)])


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "grim_lurker"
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


def corpo(m):
    m.osso("corpo", None, (0, 17.4, 0)); m.osso("peito", "corpo", (0, 18.0, -9.0)); m.bloco("corpo", "torax", (-5.95, 5.95), (12.05, 22.5), (-12.7, 11.6), tipo="tronco")
    m.tubo("peito", "peito", px(220, 557.5), px(301, 634), 12.35, 10.2, tras=(0, 1, 1), tipo="peito")
    b, j, c = (PESCOCO[k] for k in ("base", "meio", "cabeca")); m.osso("pescoco1", "peito", b); m.osso("pescoco2", "pescoco1", j)
    m.tubo("pescoco1", "pescoco1", j, b, 8.4, 8.1, (.45, 1.6), tipo="pescoco"); m.tubo("pescoco2", "pescoco2", c, j, 7.2, 7.2, (2.3, 2.2), tipo="pescoco")
    for n, a, z, l, f in (("1", j, b, 5.6, 1.5), ("2", c, j, 4.8, .55)):          # o papo, um palmo para dentro da pele
        o = "papo" + n; d = uni(a - z); fr = uni(np.array((0, 0, -1.0)) - d * -d[2]); q = (a + z) / 2 + fr * f - d * .3; m.osso(o, "pescoco" + n, q); m.tubo(o, o, q + d * 2.7, q - d * 2.7, l, 4.4, tipo="papo")


def abdomen(m):
    # a cintura e três gomos, cada um entrando no anterior: (junta (z, y), centro, largura, altura, fundura)
    pai = "corpo"; m.osso("cintura", pai, px(424, 604)); m.caixa("cintura", "cintura", px(437, 600), (8.6, 8.6, 8.4), rx=-35, tipo="cintura"); pai = "cintura"
    for i, (j, x, y, l) in enumerate((((446, 602), (447, 560), (545, 657), 17.4), ((556, 601), (552, 607.5), (549, 651.5), 15.9), ((605, 600), (600, 646), (563, 637), 11.4))):
        n = f"abdomen{i + 1}"; m.osso(n, pai, px(*j)); pai = n; a, b = px(x[0], y[1]), px(x[1], y[0]); m.caixa(n, n, (a + b) / 2, (l, b[1] - a[1], b[2] - a[2]), tipo="abdomen")


def cabeca(m):
    m.osso("cabeca", "pescoco2", PESCOCO["cabeca"]); m.osso("mandibula", "cabeca", na_cabeca(0, *EIXO)); m.osso("lingua", "mandibula", na_cabeca(0, 7.0, 7.2)); m.osso("palpebra", "cabeca", na_cabeca(0, 6.2, 2.5))
    def cx(osso, nome, x, s, t, **k): x = x if isinstance(x, tuple) else (-x, x); m.caixa(osso, nome, na_cabeca(sum(x) / 2, sum(s) / 2, sum(t) / 2), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_CAB, **k)
    J = rot(G_QUE - G_CAB, 0, 0); q0 = np.array((0, -EIXO[1], -EIXO[0]))          # no eixo da cabeça, girado na dobradiça
    def jx(osso, nome, x, s, t, **k):
        x = x if isinstance(x, tuple) else (-x, x); q = q0 + J @ (np.array((sum(x) / 2, -sum(t) / 2, -sum(s) / 2)) - q0); m.caixa(osso, nome, na_cabeca(q[0], -q[2], -q[1]), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_QUE, **k)
    cx("cabeca", "cranio", 4.6, (0, 9.3), (0, 6.0), tipo="cranio", tex=(9, 6, 9)); cx("cabeca", "bochecha", 4.52, (.15, 6.5), (5.5, 7.35), tipo="bochecha", tex=(9, 2, 6))
    cx("cabeca", "focinho", 3.4, (8.8, 12.75), (2.1, 5.98), tipo="focinho", tex=(7, 4, 4)); cx("cabeca", "nariz", 3.32, (12.3, 16.4), (3.1, 6.05), tipo="nariz", tex=(7, 3, 4)); cx("cabeca", "palato", 2.75, (6.0, 16.0), (5.6, 6.35), tipo="ceu", tex=(5, 1, 10))
    for l, s in (("_d", 1), ("_e", -1)): cx("palpebra", "palpebra" + l, tuple(sorted((s * 4.22, s * 4.54))), (5.1, 7.3), (1.95, 3.05), tipo="palpebra", tex=(1, 1, 2))
    jx("mandibula", "mandibula", 4.44, (.5, 9.05), (6.95, 8.78), tipo="mandibula", tex=(9, 2, 9)); jx("mandibula", "queixo", 3.0, (8.5, 16.0), (7.02, 8.69), tipo="queixo", tex=(6, 2, 8)); jx("lingua", "lingua", 1.5, (6.4, 14.4), (6.6, 7.2), tipo="lingua", tex=(3, 1, 8))
    d = dict(tipo="dente", tex=(1, 2, 1)); g = .5
    for i, s in enumerate((15.75, 13.7, 11.65, 9.6)):
        for l, k in (("_d", 1), ("_e", -1)): cx("cabeca", f"dente_c{i}{l}", tuple(sorted((k * 2.55, k * 3.5))), (s - g, s + g), (5.75, 7.75), **d); jx("mandibula", f"dente_b{i}{l}", tuple(sorted((k * 1.6, k * 2.45))), (s - 1.02 - .42, s - 1.02 + .42), (6.5, 7.3), **dict(d, tex=(1, 1, 1)))
    for l, k in (("_d", 1), ("_e", -1)):
        cx("cabeca", "dente_cg" + l, tuple(sorted((k * 3.75, k * 4.7))), (7.05 - g, 7.05 + g), (5.75, 7.3), **dict(d, tex=(1, 1, 1))); cx("cabeca", "dente_cf" + l, tuple(sorted((k * .95, k * 1.95))), (15.75, 16.62), (5.75, 7.75), **d)
        jx("mandibula", "dente_bf" + l, tuple(sorted((k * .05, k * .85))), (15.0, 15.8), (6.2, 7.3), **dict(d, tex=(1, 1, 1)))
    p = [px(*a) for a in ((152, 438, 3.1), (189, 405, 6.5), (237, 401, 8.5), (256.5, 370, 9.9))]          # os chifres: três trechos, sempre mais finos
    for k, e in enumerate((3.2, 2.55, 2.05)): m.tubo("cabeca", f"chifre{k}", p[k + 1], p[k], e, e, ((.8, .9, 0)[k], (1.0, 1.1, .9)[k]), (0, -.4, 1.0), dois=True, tipo="chifre")


def bracos(m):
    B = BRACO; o, c, p = (np.array(B[k]) for k in ("ombro", "cotovelo", "pulso")); m.par("braco", "peito", o); m.par("antebraco", "braco", c); m.par("mao", "antebraco", p); e = uni(c - o)
    m.tubo("braco", "ombro", o - e * 2.4, o + e * 3.6, 4.4, 5.0, dois=True, tipo="braco"); m.tubo("braco", "braco", o, c, 2.9, 2.75, (0, 1.3), dois=True, tipo="braco"); m.tubo("antebraco", "antebraco", c, p, 2.65, 2.55, (1.2, .6), (0, 1, 0), dois=True, tipo="braco")
    d = uni((.02, -.74, -.67)); cima = uni((0, .67, -.74)); m.tubo("mao", "palma", p - d * .9, p + d * 3.7, 4.4, 2.9, tras=-cima, dois=True, tipo="palma", tex=(5, 5, 3))
    # três dedos na ponta da palma, em dois trechos que se fecham para dentro, e o polegar no lado de dentro; cada um com a sua garra
    for i, (x, g) in enumerate(((1.62, 6), (0, 0), (-1.62, -6))):
        G = rot(0, 0, g); a = p + d * 3.5 + cima * .55 + np.array((x, 0, 0)); d1, d2, d3 = (G @ uni(v) for v in ((0, -.92, -.38), (0, -.96, .28), (0, -.84, .54))); b = a + d1 * 2.2; f = b + d2 * 1.7; n = f"dedo{i}"; m.par(n, "mao", a); m.par(n + "p", n, b)
        m.tubo(n, n, a, b, 1.15, 1.3, (.8, .45), dois=True, tipo="dedo"); m.tubo(n + "p", n + "p", b, f, 1.02, 1.16, (.4, .2), dois=True, tipo="dedo"); m.tubo(n + "p", f"unha{i}", f, f + d3 * 1.75, 1.25, 1.42, (.35, -.7), (0, .6, .8), dois=True, tipo="unha"); m.tubo(n + "p", f"ponta{i}", f + d3 * .9, f + d3 * 2.1, .8, .85, (0, 0), (0, .6, .8), dois=True, tipo="unha")
    a = p + d * 1.0 - cima * .35 + np.array((-1.9, 0, 0)); d1 = uni((-.62, -.68, -.12)); b = a + d1 * 1.9; d2 = uni((-.1, -.98, .18)); f = b + d2 * 1.5; m.par("polegar", "mao", a)
    m.tubo("polegar", "polegar", a, b, 1.35, 1.4, (.6, .4), dois=True, tipo="dedo"); m.tubo("polegar", "polegar_p", b, f, 1.2, 1.25, (.35, .1), dois=True, tipo="dedo"); m.tubo("polegar", "unha_p", f, f + d2 * 1.15, 1.38, 1.42, (.3, 0), dois=True, tipo="unha"); m.tubo("polegar", "ponta_p", f + d2 * .9, f + d2 * 1.8, .8, .85, dois=True, tipo="unha")


def patas(m):
    for k, ((_, _), g) in PERNA.items():
        P = {n: na_pata(k, *v) for n, v in PATA.items()}; w = na_pata(k, 0, 0, 1) - na_pata(k, 0, 0); q = dict(dois=True, tras=w, tipo="pata")
        m.par("coxa_" + k, "corpo", P["quadril"]); m.par("femur_" + k, "coxa_" + k, P["coxa"]); m.par("canela_" + k, "femur_" + k, P["joelho"]); m.par("pe_" + k, "canela_" + k, P["pe"])
        m.caixa("coxa_" + k, "anca_" + k, na_pata(k, 1.9, 16.4), (5.4, 5.0, 5.0), ry=-g, dois=True, tipo="anca"); m.tubo("coxa_" + k, "coxa_" + k, na_pata(k, 3.4, 16.2), P["coxa"], 2.2, 2.25, (0, .85), **q); m.tubo("femur_" + k, "femur_" + k, P["joelho"], P["coxa"], 2.08, 2.08, (.6, .85), **q)
        m.tubo("canela_" + k, "canela_" + k, P["joelho"], P["canela"], 2.4, 2.4, (1.1, .7), **q); m.tubo("canela_" + k, "tarso_" + k, P["canela"], P["tarso"], 2.55, 2.26, (.65, .7), **q); m.tubo("canela_" + k, "tornozelo_" + k, P["tarso"], P["pe"], 2.4, 2.12, (.75, .9), **q)
        # o pé, chato no chão, com duas garras para fora
        m.caixa("pe_" + k, "pe_" + k, na_pata(k, 15.1, .78), (3.0, 1.5, 3.1), ry=-g, dois=True, tipo="pe")
        for i, x in enumerate((-1.0, 1.0)): m.tubo("pe_" + k, f"dedao{i}_{k}", na_pata(k, 17.9, 1.0, x), na_pata(k, 16.0, .95, x), .82, .8, (0, .4), w, dois=True, tipo="pe"); m.tubo("pe_" + k, f"garra{i}_{k}", na_pata(k, 17.5, 1.35, x), na_pata(k, 18.25, .05, x), .74, 1.0, (0, 0), w, dois=True, tipo="unha")


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
