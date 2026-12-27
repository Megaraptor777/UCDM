"""
Harker: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente, de perfil, de cima e de baixo, na mesma escala), em unidades de 14,25
pixels dela, que são também os quadradinhos da textura e os pixels do modelo (16 por bloco): x para o lado, y para cima, z para a cauda, com z = 0 no par de patas da
frente. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: a juba e a cauda são tufos inteiros, com dentes presos neles (lá há quadradinhos soltos no ar e folhas sem espessura); os dentes têm todos o
mesmo passo e a raiz na gengiva; e as garras são três bainhas, um pouco mais grossas que o dedo.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 14.25; Z0, CHAO = 690.0, 819.0; ESCALA = 1 / 16


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def px(x, y, lado=0.0): """Um ponto da vista de perfil da imagem, em pixels."""; return np.array((lado, (CHAO - y) / U, (x - Z0) / U))


# as patas, de perfil, em pixels da imagem; o primeiro número é o quanto cada uma fica para o lado
FRENTE = dict(ombro=(668, 545), cotovelo=(716, 671), pulso=(684, 793)); LADO_F = 6.2
TRAS = dict(quadril=(926, 548), joelho=(916, 645), calcanhar=(1007, 706), tornozelo=(1014, 793)); LADO_T = 5.35
QUEIXO = (0, 16.3, -11.8); ABERTA = 15.0          # a mandíbula, aberta como na imagem
BOCA = (0, 16.4, -18.6)          # onde os dentes se fecham


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "harker"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; tronco(self); cabeca(self); juba(self); cauda(self); patas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pelo", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def bloco(self, osso, nome, x, y, z, **k):
        """Uma caixa reta, de um canto ao outro."""
        q = np.array([x, y, z], float); self.caixa(osso, nome, q.mean(1), q[:, 1] - q[:, 0], **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta; `tras`: para onde ficam as costas dela, e `fund` é a medida nesse rumo."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; t = np.array(tras, float); t = uni(t - d * (t @ d)); self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(np.stack([np.cross(d, t), d, t], 1)), **k)
    def no(self, osso, nome, O, R, x, y, z, **k):
        """Uma caixa reta no eixo `R`, com a origem em `O`."""
        q = np.array([x, y, z], float); self.caixa(osso, nome, np.array(O, float) + R @ q.mean(1), q[:, 1] - q[:, 0], *euler(R), **k)


def tronco(m):
    m.osso("corpo", None, (0, 19.0, 7.5)); m.osso("peito", "corpo", (0, 19.6, 5.4)); m.osso("quadril", "corpo", (0, 18.8, 9.8))
    m.bloco("peito", "peito", (-6.6, 6.6), (13.1, 25.6), (-4.55, 5.4), tipo="tronco", tex=(13, 12, 10)); m.bloco("peito", "barriga", (-4.1, 4.1), (11.0, 13.6), (-3.8, 5.15), tipo="ventre", tex=(8, 3, 9))
    m.bloco("corpo", "lombo", (-5.45, 5.45), (13.35, 24.45), (.6, 9.55), tipo="tronco", tex=(11, 11, 9)); m.bloco("quadril", "quadril", (-5.0, 5.0), (14.1, 23.15), (6.6, 20.35), tipo="tronco", tex=(10, 9, 14))
    m.osso("pescoco", "peito", (0, 20.0, -3.6)); m.bloco("pescoco", "pescoco", (-4.1, 4.1), (14.8, 24.35), (-8.4, -2.2), tipo="pescoco", tex=(8, 10, 6))


def cabeca(m):
    m.osso("cabeca", "pescoco", (0, 20.0, -7.2)); m.osso("mandibula", "cabeca", QUEIXO); m.osso("lingua", "mandibula", (0, 15.9, -13.8))
    m.bloco("cabeca", "cranio", (-5, 5), (15.0, 24.7), (-13.9, -6.45), tipo="cranio", tex=(10, 10, 7)); m.bloco("cabeca", "focinho", (-2.55, 2.55), (17.05, 20.85), (-20.3, -13.4), tipo="focinho", tex=(5, 4, 7))
    J = rot(-ABERTA, 0, 0); c = np.array((0, 15.07, -15.35))
    m.no("mandibula", "queixo", c, J, (-2.15, 2.15), (-.93, .93), (-3.9, 3.9), tipo="queixo", tex=(4, 2, 8)); m.no("lingua", "lingua", c, J, (-1.3, 1.3), (.7, 1.3), (-3.0, 3.2), tipo="lingua", tex=(3, 1, 6))
    m.caixa("cabeca", "sobrancelha", (2.7, 22.85, -14.0), (3.9, 2.0, 1.1), rz=10, dois=True, tipo="sobrancelha", tex=(4, 2, 1))
    m.par("palpebra", "cabeca", (3, 21.3, -13.4)); m.bloco("palpebra", "palpebra", (1.95, 4.05), (20.8, 21.85), (-13.8, -13.1), dois=True, tipo="palpebra", tex=(2, 1, 1))
    # as orelhas: a da frente, com o miolo claro, e a de trás, mais baixa e mais para fora
    o = np.array((3.0, 24.5, -9.3)); R = rot(0, 0, -14); m.par("orelha", "cabeca", o)
    m.no("orelha", "orelha_a", o, R, (-1.4, 1.4), (-1.3, 5.3), (-.75, .55), dois=True, tipo="orelha", tex=(3, 7, 1)); m.no("orelha", "orelha_b", o, R, (-.7, 2.3), (-2.4, 2.6), (-.4, 1.5), dois=True, tipo="orelha_b", tex=(3, 5, 2))
    # os tufos das bochechas: fileiras em degrau, viradas para fora e para trás
    m.par("bochecha", "cabeca", (4.8, 18.4, -10.8)); R = rot(0, 42, 0)
    for k, (z, topo, fila) in enumerate(((-10.75, 20.85, (1.6, 2.5, 3.4, 2.5, 1.6)), (-9.35, 19.4, (1.5, 2.4, 1.5)))):
        for i, n in enumerate(fila): m.no("bochecha", f"tufo{k}{i}", (4.75, 0, z), R, (-.33, .3), (topo - .99 * (i + 1), topo - .99 * i), (-.55, n), dois=True, tipo="tufo", tex=(1, 1, max(2, round(n + .5))))
    # os dentes: todos do mesmo passo; os de baixo entre os de cima
    d = dict(tipo="dente", tex=(1, 1, 1)); L = .36
    for i, x in enumerate((-.98, 0, .98)): m.bloco("cabeca", f"dente_c{i}", (x - L, x + L), (16.25, 17.4), (-20.18, -19.55), **d); m.no("mandibula", f"dente_b{i}", c, J, (x - L, x + L), (.5, 1.55), (-3.72, -3.05), **d)
    m.bloco("cabeca", "canino", (1.6, 2.45), (15.05, 17.4), (-18.95, -18.12), dois=True, tipo="dente", tex=(1, 2, 1))
    for i, z in enumerate((-16.7, -14.6)): m.bloco("cabeca", f"dente_l{i}", (1.7, 2.43), (16.2, 17.4), (z - L, z + L), dois=True, **d)
    for i, z in enumerate((-2.35, -.25, 1.85)[1:2]): m.no("mandibula", f"dente_m{i}", c, J, (1.22, 1.95), (.5, 1.6), (z - L, z + L), dois=True, **d)


def juba(m):
    """Três tufos, um atrás do outro; cada um é uma crista no meio e duas mais baixas ao lado, com dentes no alto."""
    m.osso("juba1", "peito", (0, 25.2, -2.5)); m.osso("juba2", "peito", (0, 25.2, 3.6)); m.osso("juba3", "corpo", (0, 24.2, 6.6))
    def crista(osso, n, O, g, x, base, dentes, dois=False):
        """No eixo inclinado: `base` e cada dente são (de, até, altura) ao longo dele; tudo desce para dentro do corpo."""
        R = rot(g, 0, 0)
        for i, (a, b, h, f) in enumerate((base, *dentes)): e = .08 * (i > 0); m.no(osso, f"{n}{i}", O, R, (x[0] + e, x[1] - e), (f, h), (a, b), dois=dois, tipo="juba", tex=(max(1, round(x[1] - x[0])), max(1, round(h - f)), max(1, round(b - a))))
    O = px(623, 466)
    crista("juba1", "crista1", O, -20, (-.75, .75), (0, 9.2, 1.75, -2.6), ((.1, 1.1, 2.75, 1.0), (2.9, 3.95, 3.7, 1.0), (3.9, 5.0, 2.7, 1.1), (8.05, 9.1, 2.85, 1.02)))
    crista("juba1", "franja1", O, -20, (.86, 3.5), (1.0, 7.9, .75, -2.4), ((6.75, 7.8, 1.7, .2),), True)
    O = np.array((0, 25.0, 3.4))
    crista("juba2", "crista2", O, 7, (-.62, .62), (-1.4, 2.85, 2.45, -1.8), ((1.72, 2.76, 3.35, 1.62),)); crista("juba2", "franja2", O, 7, (.74, 3.2), (-.9, 2.2, 1.3, -1.8), (), True)
    O = np.array((0, 24.0, 6.2))
    crista("juba3", "crista3", O, 10, (-.5, .5), (-1.2, 3.35, 1.5, -1.6), ((2.2, 3.25, 2.4, .82),)); crista("juba3", "franja3", O, 10, (.62, 2.9), (-.6, 2.4, .8, -1.6), (), True)


def cauda(m):
    a, b = np.array((0, 19.55, 20.0)), np.array((0, 15.25, 28.3)); d = uni(b - a); g = -math.degrees(math.atan2(a[1] - b[1], b[2] - a[2])); R = rot(-g, 0, 0)          # desce para trás
    m.osso("rabo1", "quadril", (0, 19.55, 19.6)); m.osso("rabo2", "rabo1", a + d * 5.1); m.osso("rabo3", "rabo2", b)
    m.no("rabo1", "rabo1", a, R, (-2.05, 2.05), (-2.4, 2.4), (-1.6, 5.7), tipo="cauda", tex=(4, 5, 7)); m.no("rabo2", "rabo2", a, R, (-1.97, 1.97), (-2.32, 2.32), (4.5, 9.9), tipo="cauda", tex=(4, 5, 5))
    R = rot(7, 0, 0); q = lambda n, x, y, z, **k: m.no("rabo3", n, b, R, x, y, z, tipo="ponta", **k)
    q("ponta", (-2.15, 2.15), (-2.4, 2.4), (-.6, 7.3), tex=(4, 5, 8)); q("ponta2", (-1.5, 1.5), (-1.3, 1.5), (6.5, 8.5), tex=(3, 3, 2)); q("ponta3", (-.6, .6), (-.05, 1.05), (8.0, 9.7), tex=(1, 1, 2))
    q("tufo_c", (-1.0, 1.0), (1.8, 3.15), (2.0, 4.3), tex=(2, 1, 2)); q("tufo_c2", (-.55, .55), (1.8, 3.0), (5.3, 6.4), tex=(1, 1, 1)); q("tufo_b", (-1.0, 1.0), (-3.1, -1.8), (3.0, 4.6), tex=(2, 1, 2))
    for i, (z, y) in enumerate(((2.6, .5), (5.0, -.4))): m.no("rabo3", f"tufo_l{i}", b, R, (1.7, 2.75), (y - .55, y + .55), (z - .55, z + .55), dois=True, tipo="ponta", tex=(1, 1, 1))


def patas(m):
    P = {k: px(*v, LADO_F) for k, v in FRENTE.items()}; m.par("braco", "peito", P["ombro"]); m.par("antebraco", "braco", P["cotovelo"]); m.par("pata_f", "antebraco", P["pulso"])
    m.caixa("braco", "braco", px(691, 606, 6.15), (3.8, 10.0, 5.0), rx=-19, dois=True, tipo="braco", tex=(4, 10, 5)); m.tubo("antebraco", "antebraco", px(712, 671, LADO_F), px(682.5, 797, LADO_F), 3.3, 3.2, (1.4, 0), dois=True, tipo="canela", tex=(3, 10, 3))
    pata(m, "pata_f", LADO_F, px(631, 0)[2], "f")
    P = {k: px(*v, LADO_T) for k, v in TRAS.items()}; m.par("coxa", "quadril", P["quadril"]); m.par("canela", "coxa", P["joelho"]); m.par("tarso", "canela", P["calcanhar"]); m.par("pata_t", "tarso", P["tornozelo"])
    m.caixa("coxa", "coxa", px(926, 597.5, 5.1), (4.2, 10.0, 5.8), rx=1.3, dois=True, tipo="coxa", tex=(4, 10, 6)); m.tubo("canela", "canela", P["joelho"], P["calcanhar"], 3.15, 3.65, (.6, 1.1), dois=True, tipo="canela_t", tex=(3, 9, 4)); m.tubo("tarso", "tarso", px(1008, 692, LADO_T), px(1016, 799, LADO_T), 3.3, 3.0, (.1, 0), dois=True, tipo="canela", tex=(3, 8, 3))
    pata(m, "pata_t", LADO_T, px(970, 0)[2], "t")


def pata(m, osso, x, z, l):
    """O pé, com três garras: bainhas que cobrem a ponta do dedo."""
    m.bloco(osso, "pe_" + l, (x - 2.42, x + 2.42), (.07, 2.0), (z + .25, z + 4.25), dois=True, tipo="pe", tex=(5, 2, 4))
    for i in range(3): c = x + 1.97 * (i - 1); m.bloco(osso, f"garra{i}_{l}", (c - .55, c + .55), (0, 2.08), (z - .15, z + 1.0), dois=True, tipo="garra", tex=(1, 2, 1))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
