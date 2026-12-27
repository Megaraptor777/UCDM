"""
Megaloraptor e Ultravenator: ossos e caixas (o corpo é o mesmo; só a pele e o enchimento dourado da crista mudam). As medidas são da imagem de referência
(referencia.png e referencia_tres_quartos.png): a câmera de cada vista foi ajustada pelos cantos das peças, porque a de perfil está girada 19 graus. Uma unidade é um
quadradinho da pele: x para o lado, y para cima, z para as costas. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o que aponta para a frente.

O que difere da imagem, a pedido do autor: três dedos em cada mão. E cada garra sai reta da ponta do dedo, os dentes são fileiras certas presas na gengiva, e as peças
se sobrepõem nas juntas em vez de só encostar. Os espinhos são folhas finas com o desenho recortado (ESPINHOS): `a` mais escuro, na pele, `b` o meio e `c` a ponta.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); ESCALA = 2.4 / 49.1          # blocos por unidade: 2,4 até o alto da crista


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def eixos(cima, tras=(0, 0, 1)): """A base de uma peça em pé rumo a `cima`, com as costas para `tras`."""; d = uni(cima); t = np.array(tras, float); t = uni(t - d * (t @ d)); return np.stack([np.cross(d, t), d, t], 1)


# as juntas do lado direito
QUADRIL, JOELHO, JARRETE, TORNOZELO = (np.array(v) for v in ((7.0, 27.5, 1.2), (7.55, 17.2, -1.2), (7.75, 11.0, 6.2), (8.15, 3.4, 4.6)))
OMBRO, COTOVELO, PULSO = (np.array(v) for v in ((7.0, 24.6, -14.6), (7.1, 19.0, -13.6), (7.1, 14.2, -17.3)))
G_CAB = -12.0; O_CAB = np.array([0, 47.38, -28.93])          # a cabeça: a quina de cima e de trás do crânio, e quanto ela desce para a frente
def na_cabeca(x, s, t): """Do eixo da cabeça (para o lado, para a frente, para baixo do alto do crânio) para o modelo."""; return O_CAB + rot(G_CAB, 0, 0) @ np.array([x, -t, -s], float)
G_QUE = -19.0; O_QUE = np.array([0, 33.62, -44.45])          # o queixo: a quina de cima da ponta
def no_queixo(x, s, t): """Do eixo do queixo (para o lado, para trás da ponta, para cima)."""; return O_QUE + rot(G_QUE, 0, 0) @ np.array([x, t, s], float)
BOCA = na_cabeca(0, 1.5, 7.6)
DEGRAUS = (.8, 1.45, 2.1, 2.75, 3.35, 3.95)          # a altura de cada degrau da crista, do focinho para trás
# os espinhos: osso em que nascem, z, altura da pele ali, inclinação da pele (graus) e desenho; a primeira coluna fica na frente e a última linha, na pele
ESPINHOS = {
    "testa": ("cabeca", -31.4, 46.7, -12, ("..c", ".b.", ".b.", "aa.")), "nuca1": ("pescoco2", -27.6, 46.3, 31, ("...cc", "..bb.", ".ab..", "aa...")), "nuca2": ("pescoco2", -24.6, 44.5, 33, ("...cc", "..bb.", "aab..", "aa...")),
    "nuca3": ("pescoco2", -22.0, 42.6, 64, ("..cc", ".bb.", "aa..")), "nuca4": ("pescoco2", -20.7, 39.6, 72, ("..c", ".b.", "aa.")),
    "dorso1": ("torax", -16.2, 33.85, 0, ("..c", ".b.", "aa.")), "dorso2": ("torax", -12.6, 33.85, 0, ("..c", ".b.", ".b.", "ab.", "aab")), "dorso3": ("torax", -8.6, 33.85, 0, ("...c", "..b.", ".b..", ".b..", "aa..", "aab.")),
    "dorso4": ("corpo", -4.4, 34.45, 2, ("...c", "..b.", ".bb.", ".ab.", "aaa.")), "dorso5": ("corpo", 0.0, 34.35, 2, ("..c.", ".b..", "aab.")), "dorso6": ("corpo", 4.0, 34.2, 2, (".c", "ab")),
    "cauda1": ("rabo1", 10.6, 31.8, 2, (".c", "b.")), "cauda2": ("rabo1", 14.2, 31.7, 2, (".c", "b.")), "cauda3": ("rabo2", 19.0, 30.6, -6, (".c", "b.")), "cauda4": ("rabo2", 22.2, 30.95, -6, (".c", "b.")), "cauda5": ("rabo2", 25.6, 31.3, -6, (".c", "b.")),
    "cauda6": ("rabo3", 30.8, 30.5, 6, (".c", "b.")), "cauda7": ("rabo3", 34.2, 30.15, 6, (".c", "a.")), "cauda8": ("rabo3", 37.8, 29.75, 6, (".c", "a.")), "cauda9": ("rabo4", 41.6, 27.4, 22, ("c",)), "cauda10": ("rabo4", 44.2, 26.35, 22, ("c",)), "cauda11": ("rabo4", 46.8, 25.3, 22, ("c",)),
}


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "megaloraptor"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); pernas(self); bracos(self); espinhos(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(float(v))) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(eixos(d, tras)), **k)
    def cab(self, osso, nome, x, s, t, **k):
        """Uma caixa no eixo da cabeça: de-até para o lado, para a frente e para baixo."""
        x = x if isinstance(x, tuple) else (-x, x); self.caixa(osso, nome, na_cabeca(sum(x) / 2, sum(s) / 2, sum(t) / 2), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_CAB, **k)
    def que(self, osso, nome, x, s, t, **k): x = x if isinstance(x, tuple) else (-x, x); self.caixa(osso, nome, no_queixo(sum(x) / 2, sum(s) / 2, sum(t) / 2), (x[1] - x[0], t[1] - t[0], s[1] - s[0]), G_QUE, **k)


def corpo(m):
    m.osso("corpo", None, (0, 27.6, 1.8)); m.osso("torax", "corpo", (0, 27.6, -6.0)); m.osso("pescoco1", "torax", (0, 28.4, -16.6)); m.osso("pescoco2", "pescoco1", (0, 34.0, -23.0))
    m.osso("rabo1", "corpo", (0, 27.8, 8.4)); m.osso("rabo2", "rabo1", (0, 28.0, 17.9)); m.osso("rabo3", "rabo2", (0, 28.5, 29.6)); m.osso("rabo4", "rabo3", (0, 27.2, 39.8))
    m.caixa("corpo", "quadril", (0, 27.4, 1.35), (12.3, 13.9, 14.6), 2, tex=(12, 14, 14)); m.caixa("torax", "torax", (0, 27.0, -11.9), (12.0, 13.65, 12.4), tex=(12, 14, 12))
    m.caixa("pescoco1", "pescoco1", (0, 30.45, -19.5), (7.8, 10.1, 9.8), -53, tex=(8, 10, 10)); m.caixa("pescoco2", "pescoco2", (0, 36.7, -24.4), (7.05, 10.6, 9.35), -26, tex=(7, 11, 9)); m.caixa("pescoco2", "nuca", (0, 42.7, -27.2), (7.3, 6.0, 7.6), 31, tex=(7, 6, 8))
    m.caixa("rabo1", "rabo1", (0, 27.4, 12.75), (8.9, 8.8, 10.3), 1.7, tex=(9, 9, 10)); m.caixa("rabo2", "rabo2", (0, 28.0, 23.3), (6.55, 5.95, 12.2), -6, tex=(7, 6, 12)); m.caixa("rabo3", "rabo3", (0, 28.0, 34.9), (4.5, 4.2, 11.0), 6, tex=(5, 4, 11)); m.caixa("rabo4", "rabo4", (0, 25.6, 43.9), (2.75, 2.3, 9.9), 22, tex=(3, 2, 10))


def cabeca(m):
    m.osso("cabeca", "pescoco2", (0, 42.4, -28.6)); m.osso("queixo", "cabeca", BOCA); m.osso("recheio", "cabeca", na_cabeca(0, 10, 1)); c, q = m.cab, m.que
    c("cabeca", "cranio", 4.6, (0, 9.2), (0, 7.3), tex=(8, 7, 9)); c("cabeca", "focinho", 3.3, (8.7, 19.0), (1.05, 7.42), tex=(6, 6, 10)); c("cabeca", "palato", 2.72, (7.4, 18.3), (7.0, 7.8), tipo="gengiva", tex=(5, 1, 11)); c("cabeca", "goela", 4.0, (3.4, 8.6), (6.6, 9.3), tipo="goela", tex=(8, 3, 5))
    for i, h in enumerate(DEGRAUS): s = 17.55 - 2.05 * i; c("cabeca", f"crista{i}", (1.42, 2.8), (s - 2.05, s), (1.05 - h, 1.4 if i < 4 else .6), dois=True, tipo="crista", tex=(1, round(h + .6), 2)); c("recheio", f"recheio{i}", 1.42, (s - 2.05, s), (1.05 - max(.3, h - 1.9), 1.4 if i < 4 else .6), tipo="crista", tex=(3, 2, 2))
    c("cabeca", "crista6", (1.42, 2.8), (3.6, 5.25), (-1.65, .6), dois=True, tipo="crista", tex=(1, 2, 2)); c("recheio", "recheio6", 1.42, (3.6, 5.25), (-.35, .6), tipo="crista", tex=(3, 1, 2))
    q("queixo", "queixo", 2.85, (0, 10.6), (-2.05, 0), tex=(5, 2, 11)); q("queixo", "gengiva_b", 2.45, (.35, 10.2), (-.6, .32), tipo="gengiva", tex=(5, 1, 10)); q("queixo", "lingua", 1.5, (1.7, 11.5), (-.4, .8), tipo="lingua", tex=(3, 1, 10))
    q("queixo", "mandibula", 4.72, (9.15, 17.3), (-2.2, 1.0), tex=(9, 3, 8)); c("queixo", "lobo", 4.84, (-.75, 5.35), (6.2, 10.0), tex=(9, 4, 6))
    # dentes iguais e à mesma distância, presos na gengiva; os de baixo ficam nos vãos dos de cima
    k = dict(tipo="dente", tex=(1, 1, 1))
    for i in range(5): s = 18.35 - 2.06 * i; c("cabeca", f"dente_c{i}", (2.12, 3.12), (s - .5, s + .5), (7.2, 8.6), dois=True, **k)
    c("cabeca", "dente_cf", (.36, 1.36), (17.85, 18.85), (7.2, 8.5), dois=True, **k)
    for i in range(5): s = .62 + (0 if i == 0 else 1.0 + 2.06 * (i - .5)); q("queixo", f"dente_b{i}", (1.72, 2.62), (s - .45, s + .45), (-.1, 1.1), dois=True, **k)
    q("queixo", "dente_bf", .45, (.17, 1.07), (-.1, 1.05), **k)


def pernas(m):
    k = dict(dois=True); m.par("coxa", "corpo", QUADRIL); m.par("perna", "coxa", JOELHO); m.par("tarso", "perna", JARRETE); m.par("pe", "tarso", TORNOZELO)
    m.caixa("coxa", "coxa", (7.25, 22.9, .95), (4.9, 15.4, 8.4), 11.8, -14, 3, tex=(5, 15, 8), **k); m.caixa("perna", "perna", (7.4, 14.55, 2.1), (4.35, 10.2, 4.9), -53, -13, tex=(4, 10, 5), **k); m.caixa("tarso", "tarso", (7.95, 7.0, 5.75), (4.05, 9.0, 3.7), 9, -12.5, tex=(4, 9, 4), **k)
    m.caixa("pe", "pe", (8.15, 1.62, 4.55), (5.3, 3.24, 4.7), 0, -12, tex=(5, 3, 5), **k)
    for i, (g, comp) in enumerate(((39, 8.2), (11, 8.6), (-19, 7.2)), 1):          # três dedos em leque (o de fora, o do meio e o de dentro), com a garra na ponta
        R = rot(0, -g, 0); a = np.array([8.15, 0, 3.7]); o = f"dedo{i}"; alt = (2.35, 2.5, 2.2)[i - 1]; m.par(o, "pe", a * (1, 0, 1) + (0, 1.2, 0) + R @ np.array([0, 0, -2.2])); e = euler(R)
        m.caixa(o, o, a + (0, alt / 2 + .07 * i, 0) + R @ np.array([0, 0, -(comp - 1.6) / 2]), (2.0, alt, comp - 1.6), *e, tex=(2, 2, 6), **k); m.caixa(o, "garra" + str(i), a + (0, (alt + .2) / 2 + .07 * (i - 1), 0) + R @ np.array([0, 0, -(comp - .75)]), (2.3, alt + .2, 2.2), *e, tipo="garra", tex=(2, 3, 2), **k)
    m.par("esporao", "tarso", (6.0, 10.2, 7.6)); m.caixa("esporao", "esporao", (6.05, 8.6, 7.75), (1.4, 3.6, 1.7), 9, -12.5, tex=(1, 4, 2), **k); m.caixa("esporao", "garra_e", (6.05, 6.4, 7.4), (1.75, 1.5, 1.95), 9, -12.5, tipo="garra", tex=(2, 1, 2), **k)


def bracos(m):
    k = dict(dois=True); m.par("braco", "torax", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO)
    m.caixa("braco", "braco", (7.05, 22.6, -14.2), (2.9, 7.8, 4.1), -10, -7, 2.6, tex=(3, 8, 4), **k); m.caixa("antebraco", "antebraco", (7.1, 16.75, -15.4), (2.75, 7.4, 3.85), 38, 0, 0, tex=(3, 7, 4), **k); m.caixa("mao", "palma", (7.0, 12.95, -18.35), (3.7, 3.7, 2.3), 18, -8, -3, tex=(4, 4, 2), **k)
    for i, (x, dz, giro, larg, comp) in enumerate(((1.12, 0, 5, 1.55, 2.6), (-1.08, 0, -9, 1.55, 2.6), (-1.0, 1.25, -30, 1.2, 1.9)), 1):          # o de fora, o do meio e, atrás, o menor
        o = f"dedinho{i}"; a = np.array([7.0 + x, 11.35, -18.85 + dz]); S = rot(8 if i < 3 else -12, 0, giro); d = S @ np.array([0, -1.0, 0]); m.par(o, "mao", a); e = euler(S)
        m.caixa(o, o, a + d * (comp / 2 - .7), (larg, comp, 1.75 if i < 3 else 1.3), *e, tex=(2, 3, 2) if i < 3 else (1, 2, 1), **k)
        g = S @ rot(-22, 0, 0); u = g @ np.array([0, -1.0, 0]); b = a + d * (comp - 1.0); m.caixa(o, f"unha{i}", b + u * .85, (larg + .28, 1.7, 1.95 if i < 3 else 1.5), *euler(g), tipo="garra", tex=(2, 2, 2) if i < 3 else (1, 2, 1), **k)
        h = g @ rot(-16, 0, 0); v = h @ np.array([0, -1.0, 0]); m.caixa(o, f"ponta{i}", b + u * 1.55 + v * .55, (larg * .62, 1.3, 1.2 if i < 3 else .9), *euler(h), tipo="garra", tex=(1, 1, 1), **k)


def espinhos(m):
    for n, (pai, z, y, g, mapa) in ESPINHOS.items():
        h, w = len(mapa), len(mapa[0]); cel = .98 if n[:5] != "cauda" else .8; R = rot(g, 0, 0); o = np.array([0, y, z]); m.osso("espinho_" + n, pai, o); m.caixa("espinho_" + n, "folha_" + n, o + R @ np.array([0, h * cel / 2 - .35, w * cel / 2 - .9 * cel]), (.18 + .13 * (list(ESPINHOS).index(n) % 3), h * cel, w * cel), *euler(R), tipo="espinho", tex=(1, h, w))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); d = P.max(0) - P.min(0); print(len(m.cubos), "cubos", len(m.ossos), "ossos; unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
