"""
Jumpy Lurker: ossos e caixas. As medidas são da imagem de referência (referencia.png: de cima, de baixo, de perfil e de frente, na mesma escala), em unidades de 10,7
pixels dela, que são também os quadradinhos da textura: x para o lado, y para cima, z para a cauda, com z = 0 no par de patas da frente. Frente = -z; o lado direito
dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: só o par de chifres da frente, sem o de trás, e nenhuma mancha escura do lado do focinho (pedidos do autor); as mãos têm dois dedos e o polegar,
com garras pretas; as peças entram umas nas outras nas juntas; os dentes têm todos o mesmo passo e a raiz na gengiva, sem vãos por onde se veja o outro lado. O `papo`
fica escondido dentro da garganta e se enche antes do cuspe.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 10.7; Z0, CHAO = 550.0, 1374.0; ESCALA = .0335          # blocos por unidade: 1,65 de altura e 2,87 de comprimento


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


def px(X, Y, x=0.0): """Um ponto do perfil da imagem, em pixels, para o modelo."""; return np.array((x, (CHAO - Y) / U, (X - Z0) / U))


# as patas, no plano de cada uma: `s` para fora a partir do quadril, `y` para cima. m = as da frente (retas para o lado), t = as de trás (um pouco viradas para a cauda)
PATA = dict(quadril=(0.0, 17.4), curva=(9.4, 17.4), joelho=(13.0, 21.3), canela=(13.2, 9.9), tarso=(12.2, 5.0), pe=(13.4, 1.0)); PERNA = dict(m=((5.4, 0.0), 0.0), t=((5.4, 7.7), 9.0))
BRACO = dict(ombro=px(447, 1144, 8.15), cotovelo=px(393, 1222, 8.6), pulso=px(299, 1167, 8.8)); PESCOCO = dict(base=px(341, 1088), meio=px(316, 1003), cabeca=px(277, 912))
EIXO = px(272, 921)          # a dobradiça da mandíbula
def na_pata(k, s, y, w=0.0):
    (x0, z0), g = PERNA[k]; a = math.radians(g); return np.array([x0 + s * math.cos(a) - w * math.sin(a), y, z0 + s * math.sin(a) + w * math.cos(a)])


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "jumpy_lurker"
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
    m.osso("corpo", None, (0, 18.2, 0)); m.osso("peito", "corpo", px(436, 1160)); m.bloco("corpo", "torax", (-5.6, 5.6), (12.71, 23.74), (-12.9, 11.6), tipo="tronco")
    m.tubo("peito", "peito", px(333, 1065), px(436, 1168), 11.38, 11.2, tras=(0, 1, 1), tipo="peito"); m.bloco("corpo", "cernelha", (-5.2, 5.2), (20.5, 26.4), (-11.6, -7.57), tipo="cernelha")
    b, j, c = (PESCOCO[k] for k in ("base", "meio", "cabeca")); m.osso("pescoco1", "peito", b); m.osso("pescoco2", "pescoco1", j)
    m.tubo("pescoco1", "pescoco1", px(314, 1002.5), px(341, 1092), 7.8, 8.5, (0, .9), tipo="pescoco"); m.tubo("pescoco2", "pescoco2", px(272.5, 901.5), px(322, 1016), 6.8, 7.7, (0, 1.2), tipo="pescoco")
    for n, a, z, l, f in (("1", px(314, 1002.5), b, 5.6, 1.9), ("2", px(280, 925), j, 4.8, 1.5)):          # o papo, um palmo para dentro da pele
        o = "papo" + n; d = uni(a - z); fr = uni(np.array((0, 0, -1.0)) - d * -d[2]); q = (a + z) / 2 + fr * f - d * .3; m.osso(o, "pescoco" + n, q); m.tubo(o, o, q + d * 2.7, q - d * 2.7, l, 4.2, tipo="papo")


def abdomen(m):
    # a cintura, roxa, e os gomos pretos, cada um entrando no anterior e os de trás cada vez mais caídos
    m.osso("cintura", "corpo", px(664, 1156)); m.bloco("cintura", "cintura", (-3.35, 3.35), (16.95, 23.55), (9.6, 14.2), tipo="cintura"); m.osso("abdomen1", "cintura", px(684, 1150))
    m.bloco("abdomen1", "gomo1", (-6.8, 6.8), (15.3, 28.5), (12.24, 17.6), tipo="abdomen"); m.bloco("abdomen1", "gomo2", (-8.3, 8.3), (14.1, 30.0), (16.82, 29.8), tipo="abdomen")
    m.osso("abdomen2", "abdomen1", px(866, 1140)); m.osso("abdomen3", "abdomen2", px(925, 1145))
    for o, n, a, b, l, h in (("abdomen2", "gomo3", (858, 1136), (929, 1145.5), 14.0, 13.85), ("abdomen3", "gomo4", (915, 1142), (951.5, 1149), 9.6, 9.85), ("abdomen3", "gomo5", (935, 1150), (991, 1165), 8.3, 8.1)):
        a, b = px(*a), px(*b); m.caixa(o, n, (a + b) / 2, (l, h, np.linalg.norm(b - a)), rx=math.degrees(math.atan2(a[1] - b[1], b[2] - a[2])), tipo="abdomen")


def cabeca(m):
    m.osso("cabeca", "pescoco2", PESCOCO["cabeca"]); m.osso("mandibula", "cabeca", EIXO); m.osso("lingua", "mandibula", px(196, 938)); m.osso("palpebra", "cabeca", px(211, 875))
    def cx(osso, nome, x, X, Y, **k): a, b = px(X[0], Y[1]), px(X[1], Y[0]); m.bloco(osso, nome, x if isinstance(x, tuple) else (-x, x), (a[1], b[1]), (a[2], b[2]), **k)
    cx("cabeca", "cranio", 4.6, (189, 291), (849, 922.5), tipo="cranio", tex=(9, 7, 10)); cx("cabeca", "focinho", 3.55, (87, 194), (870, 922), tipo="focinho", tex=(7, 5, 10)); cx("cabeca", "palato", 2.9, (90, 215), (917, 925), tipo="ceu", tex=(5, 1, 11))
    cx("mandibula", "mandibula", 4.52, (190, 290.4), (921, 954), tipo="mandibula", tex=(9, 3, 10)); cx("mandibula", "queixo", 3.3, (92, 196), (933, 953.4), tipo="queixo", tex=(7, 2, 10)); cx("lingua", "lingua", 1.55, (106, 200), (929.5, 935.5), tipo="lingua", tex=(3, 1, 9))
    for l, s in (("_d", 1), ("_e", -1)): cx("palpebra", "palpebra" + l, tuple(sorted((s * 4.22, s * 4.54))), (204.5, 217.5), (868.5, 881.5), tipo="palpebra", tex=(1, 1, 1))
    # os dentes: um passo só, de 1,55 quadradinho; as presas têm o dobro
    d = dict(tipo="dente"); g = .41; X0 = 87 + .52 * U; passo = 1.55 * U
    for l, k in (("_d", 1), ("_e", -1)):
        for i in range(5):
            X = X0 + i * passo; y = 944.5 if i == 1 else 934; cx("cabeca", f"dente_c{i}{l}", tuple(sorted((k * 2.85, k * 3.62))), (X - g * U, X + g * U), (919, y), **d, tex=(1, 2 if i == 1 else 1, 1))
            if i > 1: cx("mandibula", f"dente_b{i}{l}", tuple(sorted((k * 2.1, k * 2.75))), (X - .5 * passo - .33 * U, X - .5 * passo + .33 * U), (924.5, 936), **d, tex=(1, 1, 1))
        cx("cabeca", "dente_cf" + l, tuple(sorted((k * .5, k * 1.35))), (86.2, 95.0), (919, 934), **d, tex=(1, 1, 1)); cx("mandibula", "dente_bf" + l, tuple(sorted((k * 1.65, k * 2.35))), (93.5, 100.5), (924.5, 936), **d, tex=(1, 1, 1))
    # o par de chifres da frente: baixos, da testa para trás, abrindo um pouco
    m.caixa("cabeca", "chifre1", px(178.5, 860.5, 1.72), (1.25, 2.5, 2.8), rx=-17, ry=8, dois=True, tipo="chifre"); m.caixa("cabeca", "chifre2", px(193, 850.0, 1.98), (.96, 1.55, 3.3), rx=-7, ry=8, dois=True, tipo="chifre")


def bracos(m):
    B = BRACO; o, c, p = (np.array(B[k]) for k in ("ombro", "cotovelo", "pulso")); m.par("braco", "peito", o); m.par("antebraco", "braco", c); m.par("mao", "antebraco", p); r = uni(px(447, 1144) - px(405, 1184))          # o ombro é um cubo a 45 graus
    m.tubo("braco", "ombro", o + r * 2.7, o - r * 2.75, 4.9, 5.5, dois=True, tipo="braco"); m.tubo("braco", "braco", o, c, 3.25, 3.15, (0, 1.35), dois=True, tipo="braco"); m.tubo("antebraco", "antebraco", c, p, 2.65, 2.4, (1.3, .7), (0, 1, 0), dois=True, tipo="braco")
    d = uni(px(256, 1206) - px(300, 1150)); cima = uni((0, .62, -.785)); m.tubo("mao", "palma", p - d * 1.0, p + d * 4.0, 3.95, 2.35, tras=-cima, dois=True, tipo="palma", tex=(4, 5, 2))
    # dois dedos na ponta da palma, cada um em dois trechos que se fecham para dentro, e o polegar no lado de dentro; cada um com a sua garra
    for i, (x, g) in enumerate(((1.3, 4), (-1.3, -4))):
        G = rot(0, 0, g); a = p + d * 3.8 + cima * .3 + np.array((x, 0, 0)); d1, d2, d3 = (G @ uni(v) for v in ((0, -.82, -.57), (0, -.96, -.02), (0, -.82, .57))); b = a + d1 * 1.75; f = b + d2 * 1.15; n = f"dedo{i}"; m.par(n, "mao", a); m.par(n + "p", n, b)
        m.tubo(n, n, a, b, 1.2, 1.45, (.8, .5), dois=True, tipo="dedo"); m.tubo(n + "p", n + "p", b, f, 1.06, 1.28, (.4, .2), dois=True, tipo="dedo"); m.tubo(n + "p", f"unha{i}", f, f + d3 * 1.6, 1.34, 1.52, (.4, -.55), (0, .6, .8), dois=True, tipo="unha"); m.tubo(n + "p", f"ponta{i}", f + d3 * .85, f + d3 * 2.0, .86, .92, (0, 0), (0, .6, .8), dois=True, tipo="unha")
    a = p + d * 1.1 - cima * .5 + np.array((-1.6, 0, 0)); d1 = uni((-.5, -.84, .08)); b = a + d1 * 1.7; d2 = uni((-.08, -.95, .28)); f = b + d2 * 1.1; m.par("polegar", "mao", a)
    m.tubo("polegar", "polegar", a, b, 1.3, 1.35, (.7, .4), dois=True, tipo="dedo"); m.tubo("polegar", "polegar_p", b, f, 1.16, 1.2, (.35, .1), dois=True, tipo="dedo"); m.tubo("polegar", "unha_p", f, f + d2 * 1.1, 1.36, 1.4, (.35, 0), dois=True, tipo="unha"); m.tubo("polegar", "ponta_p", f + d2 * .85, f + d2 * 1.7, .8, .85, dois=True, tipo="unha")


def patas(m):
    for k, ((_, _), g) in PERNA.items():
        P = {n: na_pata(k, *v) for n, v in PATA.items()}; w = na_pata(k, 0, 0, 1) - na_pata(k, 0, 0); q = dict(dois=True, tras=w, tipo="pata")
        m.par("coxa_" + k, "corpo", P["quadril"]); m.par("femur_" + k, "coxa_" + k, P["curva"]); m.par("canela_" + k, "femur_" + k, P["joelho"]); m.par("pe_" + k, "canela_" + k, P["pe"])
        # o quadril, a haste que sai dele e sobe, o joelho grosso lá no alto e a canela em três trechos
        m.caixa("coxa_" + k, "anca_" + k, na_pata(k, 1.0, 17.4), (4.8, 5.3, 4.5), ry=-g, dois=True, tipo="anca"); m.tubo("coxa_" + k, "coxa_" + k, na_pata(k, 2.6, 17.4), P["curva"], 2.5, 2.2, (0, .95), **q); m.tubo("femur_" + k, "femur_" + k, P["joelho"], P["curva"], 2.36, 2.05, (.8, .95), **q)
        m.caixa("canela_" + k, "joelho_" + k, na_pata(k, 13.2, 19.9), (5.0, 7.6, 3.9), ry=-g, dois=True, tipo="joelho"); m.caixa("canela_" + k, "canela_" + k, na_pata(k, 13.3, 13.3), (3.0, 7.2, 2.4), ry=-g, dois=True, tipo="pata")
        m.tubo("canela_" + k, "tarso_" + k, (P["canela"] + na_pata(k, 13.3, 10.5)) / 2, P["tarso"], 2.24, 1.96, (.3, .45), **q); m.tubo("canela_" + k, "tornozelo_" + k, P["tarso"], P["pe"], 2.12, 2.1, (.45, .4), dois=True, tras=w, tipo="tornozelo")
        # o pé, chato no chão e comprido para fora
        m.caixa("pe_" + k, "pe_" + k, na_pata(k, 14.8, .66), (5.0, 1.32, 2.3), ry=-g, dois=True, tipo="pe")


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
