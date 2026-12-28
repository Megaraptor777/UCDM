"""
Ice Lurker: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente, de perfil, de cima e de baixo, na mesma escala), em unidades de 8,4
pixels dela, que são também os quadradinhos da textura: x para o lado, y para cima, z para a cauda, com z = 0 no par de patas da frente. Frente = -z; o lado direito
dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: as peças entram umas nas outras nas juntas; os dentes têm todos o mesmo passo e a raiz na gengiva; a ponta de cada dedo é uma garra um pouco
mais larga que ele; e nas vistas de cima e de baixo as patas estão mais curtas que na de frente e na de perfil, que são as que valem aqui.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.4; Z0, CHAO = 1492.5, 564.0; ESCALA = 3.6 / 52.4          # blocos por unidade: 3,6 até o alto dos chifres


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def px(X, Y, x=0.0): """Um ponto do perfil da imagem, em pixels, para o modelo."""; return np.array((x, (CHAO - Y) / U, (X - Z0) / U))


# as patas, no plano de cada uma: `s` para fora, `y` para cima. m = as da frente (retas para o lado), t = as de trás (viradas para a cauda)
PATA = dict(quadril=(7.6, 15.2), coxa=(10.4, 14.9), joelho=(24.6, 19.0), canela=(26.8, 9.2), pe=(28.3, 1.55)); PERNA = dict(m=((0.0, 0.0), 0.0), t=((.5, 1.8), 40.0))
BRACO = dict(ombro=px(1404, 392, 8.7), cotovelo=px(1345, 462, 11.0), pulso=px(1279, 413.5, 10.9))
PESCOCO = dict(base=px(1313, 347), j2=px(1294, 301), j3=px(1277, 249), cabeca=px(1238, 203))
DOBRA = px(1171, 222)          # a dobradiça da mandíbula
G_CAB, G_FOC, G_QUE = -5.0, -8.0, -10.2          # quanto descem o crânio, o focinho e a mandíbula, que na imagem está um dedo aberta
FOCINHO = px(1085, 205.5); FD = np.array((0, math.sin(math.radians(8)), math.cos(math.radians(8)))); FC = np.array((0, math.cos(math.radians(8)), -math.sin(math.radians(8))))          # o meio da ponta do focinho; dali para trás e para cima
def no_focinho(x, z, y): """Do eixo do focinho (para o lado, para trás da ponta, para cima do meio dele) para o modelo."""; return FOCINHO + FD * z + FC * y + np.array((x, 0, 0), float)
def na_pata(k, s, y, w=0.0):
    (x0, z0), g = PERNA[k]; a = math.radians(g); return np.array([x0 + s * math.cos(a) - w * math.sin(a), y, z0 + s * math.sin(a) + w * math.cos(a)])


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "ice_lurker"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); abdomen(self); pescoco(self); cabeca(self); bracos(self); patas(self)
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
    def crista(self, osso, nome, quina, rumo, s0, s1, sai, larg=1.1):
        """Uma placa de gelo nas costas de um gomo: `quina` é o canto de cima e de trás dele no perfil, `rumo` desce pelas costas; vai de s0 a s1 e sai `sai` para trás."""
        u = uni((0, -rumo[1], rumo[0])); n = np.array((0, u[2], -u[1])); n = n if n[2] > 0 else -n; q = px(*quina) + u * s0; self.tubo(osso, nome, q + u * 0 + n * (sai - 1.2) / 2 + u * (s1 - s0) / 2 + n * (sai + 1.2) / 2, q + u * (s1 - s0) / 2 - n * 1.2, larg, s1 - s0, tras=-u, tipo="crista", tex=(1, max(1, round(sai + 1.2)), max(1, round(s1 - s0))))


def corpo(m):
    m.osso("corpo", None, px(1492.5, 425)); a, b = px(1370, 472.5), px(1602, 372); m.caixa("corpo", "torax", (a + b) / 2, (13.0, b[1] - a[1], b[2] - a[2]), tipo="ler")
    m.osso("peito", "corpo", px(1392, 414)); m.tubo("peito", "peito", px(1304, 329.3), px(1404.4, 429.7), 13.4, 12.83, tras=(0, 1, 1), tipo="ler", tex=(13, 17, 13))
    q, r = (1342, 291), (1, 1)
    for i, (s0, s1, sai) in enumerate(((2.3, 4.2, 2.0), (6.25, 8.1, 3.9), (8.1, 9.9, 5.4), (11.7, 13.5, 2.7))): m.crista("peito", f"crista_p{i}", q, r, s0, s1, sai, 1.1 + .12 * (i == 2))
    m.tubo("corpo", "crista_c", px(1498.7, 351.6), px(1471, 379), 1.3, 2.8, tras=(0, .7, .7), tipo="crista", tex=(1, 5, 3))
    # as escamas de gelo saltadas de cada lado do peito: quanto descem pelas costas dele e quanto vão para a frente
    for i, (s, d) in enumerate(((5.1, 2.1), (2.5, 4.1), (3.95, 6.0), (9.4, 2.0))): c = np.array((1342 + (s - d) * U * .7071, 291 + (s + d) * U * .7071)); m.caixa("peito", f"escama{i}", px(*c, 6.7), (.9, 1.02, 1.02), rx=45, dois=True, tipo="escama")


def abdomen(m):
    # a cintura e quatro gomos, cada um entrando no anterior: (junta, centro, largura, altura, fundura, quanto a ponta desce)
    pai = "corpo"
    for n, j, c, t, g in (("cintura", (1603, 405), (1626, 399), (7.4, 7.4, 9.0), -15), ("abdomen1", (1648, 395), (1685, 387.4), (16.2, 14.2, 9.5), -12), ("abdomen2", (1698, 386), (1742.5, 384.5), (20.0, 18.0, 13.2), 0),
                          ("abdomen3", (1798, 386), (1815.7, 385.1), (16.4, 14.8, 11.9), 3.3), ("abdomen4", (1864, 388), (1879.9, 389.4), (11.7, 9.8, 8.9), 13)):
        m.osso(n, pai, px(*j)); pai = n; m.caixa(n, n, px(*c), t, rx=g, tipo="ler")


def pescoco(m):
    P = PESCOCO; m.osso("pescoco1", "peito", P["base"]); m.osso("pescoco2", "pescoco1", P["j2"]); m.osso("pescoco3", "pescoco2", P["j3"])
    m.tubo("pescoco1", "pescoco1", px(1291, 297.7), px(1325, 375.6), 9.4, 9.35, tipo="ler"); m.tubo("pescoco2", "pescoco2", px(1279.5, 244.5), px(1297, 298.7), 8.5, 8.9, (0, 1.7), tipo="ler"); m.tubo("pescoco3", "pescoco3", px(1235.5, 191), px(1275, 245), 6.8, 7.9, (0, 1.9), tipo="ler")
    for i, (s0, s1, sai) in enumerate(((1.35, 2.4, 1.1), (2.4, 4.3, 2.45), (4.3, 5.85, .75))): m.crista("pescoco2", f"crista_m{i}", (1315, 233), (.308, .951), s0, s1, sai, 1.1 + .12 * (i == 1))
    for i, (s0, s1, sai) in enumerate(((1.9, 3.7, 1.8), (3.7, 5.8, 4.0), (6.3, 7.7, 1.5))): m.crista("pescoco3", f"crista_a{i}", (1262, 171), (.59, .807), s0, s1, sai, 1.1 + .12 * (i == 1))


def cabeca(m):
    m.osso("cabeca", "pescoco3", PESCOCO["cabeca"]); m.osso("mandibula", "cabeca", DOBRA); C = px(1203.1, 195.5); R = rot(G_CAB, 0, 0); m.caixa("cabeca", "cranio", C, (9.6, 8.65, 10.75), G_CAB, tipo="ler", tex=(10, 9, 11))
    m.caixa("cabeca", "focinho", no_focinho(0, 5.05, 0), (6.2, 4.45, 10.1), G_FOC, tipo="ler", tex=(6, 4, 10)); m.caixa("cabeca", "ponte", px(1144.6, 188.6), (5.1, 3.0, 6.0), -16.7, tipo="ler")
    q = math.radians(-G_QUE); d, c = np.array((0, math.sin(q), math.cos(q))), np.array((0, math.cos(q), -math.sin(q))); t = px(1092, 238.7); m.caixa("mandibula", "mandibula", t + d * 5.0, (5.84, 2.12, 10.0), G_QUE, tipo="ler"); m.osso("lingua", "mandibula", t + d * 7.2 + c * 1.0); m.caixa("lingua", "lingua", t + d * 4.6 + c * 1.0, (3.0, .7, 7.0), G_QUE, tipo="lingua", tex=(3, 1, 7))
    m.caixa("cabeca", "ceu", no_focinho(0, 6.1, -2.4), (4.3, .95, 7.9), G_FOC, tipo="ceu", tex=(4, 1, 8))
    k = dict(tipo="dente", tex=(1, 2, 1))          # quatro dentes de cada lado e três na frente, todos com o mesmo passo
    for i in range(4): m.caixa("cabeca", f"dente{i}", no_focinho(2.53, 2.1 + 1.9 * i, -2.95), (1.0, 2.4, 1.0), G_FOC, dois=True, **k)
    for i, x in enumerate((-1.95, 0, 1.95)): m.caixa("cabeca", f"dente_f{i}", no_focinho(x, .62, -2.92), (1.0, 2.3, .95), G_FOC, **k)
    m.osso("palpebra", "cabeca", C + R @ np.array((0, 1.3, -1.9))); m.caixa("palpebra", "palpebra", C + R @ np.array((4.6, 1.33, -1.95)), (.28, 2.0, 3.05), G_CAB, dois=True, tipo="palpebra", tex=(1, 2, 3))
    m.tubo("cabeca", "crista_t", px(1192, 149.3), px(1177, 167.5), 1.7, 1.45, tras=(0, .7, .7), tipo="crista", tex=(2, 3, 1))
    for i, (X, Y) in enumerate(((1240, 181.5), (1233, 199.5), (1227, 218))): m.caixa("cabeca", f"espinho{i}", px(X, Y, 4.8), (1.9, 1.05, 1.95), G_CAB, dois=True, tipo="espinho", tex=(2, 1, 2))
    p = [px(*a) for a in ((1208, 168.5, 3.6), (1242, 134.5, 6.4), (1273, 134.5, 7.8), (1299, 167.5, 8.6), (1298, 208, 8.7), (1271, 228, 7.8))]          # os chifres: cinco trechos, cada vez mais finos
    for i, e in enumerate((2.8, 2.58, 2.4, 2.25, 1.9)): m.tubo("cabeca", f"chifre{i}", p[i], p[i + 1], e, e, ((.9, .75, .75, .7, .5)[i], (1.05, .95, .95, .75, 0)[i]), (0, 1, .01) if i in (0, 1, 2) else (0, .3, 1), dois=True, tipo="chifre")


def bracos(m):
    B = BRACO; o, c, p = (np.array(B[k]) for k in ("ombro", "cotovelo", "pulso")); m.par("braco", "peito", o); m.par("antebraco", "braco", c); m.par("mao", "antebraco", p)
    m.tubo("braco", "ombro", px(1417.5, 376, 8.85), px(1386, 414.4, 9.75), 4.9, 4.9, dois=True, tipo="ler"); m.tubo("braco", "braco", o, c, 3.1, 2.9, (0, 1.5), dois=True, tipo="ler"); m.tubo("antebraco", "antebraco", c, p, 2.9, 3.0, (1.35, .5), (0, 1, 0), dois=True, tipo="ler")
    a, b = px(1284.3, 412, 10.9), px(1251, 430.5, 10.8); d = uni(b - a); baixo = np.array((0, -d[2], d[1])); baixo = baixo if baixo[1] < 0 else -baixo; m.tubo("mao", "palma", a, b, 4.3, 2.9, tras=baixo, dois=True, tipo="ler", tex=(4, 5, 3))
    # dois dedos pretos na ponta da palma, em dois trechos, e o polegar no lado de dentro; a ponta de cada um é uma garra, um pouco mais larga, com o bico
    for i, x in enumerate((1.45, -1.45)):
        q, r, f = px(1248.5, 430, 10.8 + x), px(1232, 447, 10.8 + x), px(1233, 467, 10.8 + x); n = f"dedo{i}"; e = uni(f - r); m.par(n, "mao", q); m.par(n + "p", n, r)
        m.tubo(n, n, q, r, 1.25, 1.5, (.55, .4), dois=True, tipo="dedo", tex=(1, 4, 2)); m.tubo(n + "p", f"garra{i}", r, f, 1.45, 1.55, (.4, 0), dois=True, tipo="garra", tex=(2, 3, 2)); m.tubo(n + "p", f"bico{i}", f - e * .4, f + e * .85, .92, 1.0, dois=True, tipo="garra", tex=(1, 1, 1))
    q, r, f = px(1275, 423, 8.55), px(1271.5, 438, 7.75), px(1259.5, 451, 7.6); e = uni(f - r); m.par("polegar", "mao", q); m.par("polegarp", "polegar", r); m.tubo("polegar", "polegar", q, r, 1.6, 1.6, (.8, .5), dois=True, tipo="ler", tex=(2, 3, 2))
    m.tubo("polegarp", "garra_p", r, f, 1.72, 1.5, (.2, 0), (0, 1, 1), dois=True, tipo="garra", tex=(2, 2, 2)); m.tubo("polegarp", "bico_p", f - e * .4, f + e * .8, 1.1, 1.1, (0, 0), (0, 1, 1), dois=True, tipo="garra", tex=(1, 1, 1))


def patas(m):
    for k, (_, g) in PERNA.items():
        P = {n: na_pata(k, *v) for n, v in PATA.items()}; w = na_pata(k, 0, 0, 1) - na_pata(k, 0, 0); q = dict(dois=True, tras=w, tipo="pata")
        m.par("coxa_" + k, "corpo", P["quadril"]); m.par("femur_" + k, "coxa_" + k, P["coxa"]); m.par("canela_" + k, "femur_" + k, P["joelho"]); m.par("pe_" + k, "canela_" + k, P["pe"])
        m.caixa("coxa_" + k, "anca_" + k, na_pata(k, 8.3, 15.3), (5.2, 5.4, 5.0), ry=-g, dois=True, tipo="anca"); m.tubo("femur_" + k, "femur_" + k, na_pata(k, 24.9, 19.4), na_pata(k, 9.6, 14.55), 3.5, 3.5, **q)
        m.tubo("canela_" + k, "canela_" + k, na_pata(k, 24.35, 20.0), na_pata(k, 26.9, 9.05), 3.3, 3.72, **q); m.tubo("canela_" + k, "tarso_" + k, P["canela"], na_pata(k, 28.2, 1.35), 2.75, 2.85, (1.5, 0), **q)
        # o pé, chato no chão, e o casco preto fendido em duas pontas
        m.caixa("pe_" + k, "pe_" + k, na_pata(k, 28.75, 1.0), (3.6, 1.75, 2.66), ry=-g, dois=True, tipo="pe", tex=(4, 2, 3)); m.caixa("pe_" + k, "casco_" + k, na_pata(k, 31.0, 1.26), (1.75, 1.5, 2.95), ry=-g, dois=True, tipo="casco", tex=(2, 2, 3))
        for i, x in enumerate((-1.02, 1.02)): m.caixa("pe_" + k, f"unha{i}_{k}", na_pata(k, 32.1, .95, x), (1.95, 1.9, 1.1), ry=-g, dois=True, tipo="casco", tex=(2, 2, 1))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
