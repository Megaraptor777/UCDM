"""
Tattletoad: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente, de perfil e do alto, na mesma escala), em unidades de 11,75 pixels
dela, que são também os quadradinhos da textura: x para o lado, y para cima, z para as costas. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta
o que aponta para a frente.

O que difere da imagem, a pedido do autor: não há a peça preta no pé (o calcanhar é dele mesmo) e as duas pupilas são iguais. As roupas dos ofícios (chapéu e colete
do pescador, manto, capa e bolsa do mercador, casco e ombreiras do guerreiro) são ossos à parte: o jogo só mostra os do ofício de cada um.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 11.75; X0, Z0, CHAO = 183.5, 472.0, 644.0; ALTURA = 50.3; ESCALA = 2.4 / ALTURA          # centro da vista de frente e da de perfil; blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)

# braço e perna direitos: (para o lado, altura, para trás)
OMBRO, COTOVELO, PULSO = (7.75, 33.0, -.45), (9.65, 24.3, 1.0), (10.95, 15.4, .05)
QUADRIL, JOELHO, TORNOZELO = (4.35, 16.6, .1), (5.35, 9.3, -1.6), (5.0, 2.3, .75)
PEGA = (10.2, 10.1, -1.0)          # onde o cabo passa na mão direita
BOCA = (0, 38.6, -8.0); QUEIXO = (0, 38.2, 1.2)
ROUPAS = dict(pescador=("chapeu", "colete", "colete_b"), mercador=("manto", "capa1", "bolsa", "alca", "alca_p"), guerreiro=("casco", "ombreira_d", "ombreira_e"))


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "tattletoad"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; tronco(self); cabeca(self); bracos(self); pernas(self); roupas(self)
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
    m.osso("corpo", None, (0, 16.6, .1)); m.osso("quadril", "corpo", (0, 16.6, .1)); m.osso("barriga", "corpo", (0, 20.0, .1)); m.osso("peito", "barriga", (0, 25.4, .1))
    m.bloco("quadril", "quadril", (-6.95, 6.95), (14.2, 20.3), (-5.5, 5.42), tipo="quadril", tex=(14, 6, 11)); m.bloco("quadril", "fivela", (-2, 2), (17.2, 20.12), (-6.0, -5.2), tipo="fivela", tex=(4, 3, 1))
    m.bloco("barriga", "barriga", (-7.07, 7.07), (20.0, 25.25), (-5.62, 5.55), tipo="barriga", tex=(14, 5, 11)); m.bloco("peito", "peito", (-6.45, 6.45), (24.6, 34.4), (-4.5, 4.55), tipo="peito", tex=(13, 10, 9))
    m.osso("pescoco", "peito", (0, 34.0, 0)); m.bloco("pescoco", "pescoco", (-2.5, 2.5), (33.6, 37.6), (-2.5, 2.5), tipo="pescoco", tex=(5, 4, 5))


def cabeca(m):
    m.osso("cabeca", "pescoco", (0, 36.6, .4)); m.osso("mandibula", "cabeca", QUEIXO)
    m.bloco("cabeca", "cranio", (-8.55, 8.55), (39.35, 44.42), (-7.55, 6.45), tipo="cranio", tex=(17, 5, 14)); m.bloco("cabeca", "nuca", (-8.55, 8.55), (37.2, 39.6), (-1.5, 6.45), tipo="nuca", tex=(17, 2, 8)); m.bloco("cabeca", "testa", (-7.48, 7.48), (44.0, 46.25), (-5.3, 4.5), tipo="testa", tex=(15, 2, 10))
    m.bloco("cabeca", "labio", (-8.92, 8.92), (39.3, 40.35), (-8.6, -3.4), tipo="labio", tex=(18, 1, 5))
    m.bloco("mandibula", "beico", (-8.9, 8.9), (38.2, 39.36), (-8.55, -.6), tipo="beico", tex=(18, 1, 8)); m.bloco("mandibula", "queixo", (-7.62, 7.62), (36.2, 38.55), (-7.5, 5.5), tipo="queixo", tex=(15, 2, 13)); m.osso("papo", "mandibula", (0, 37.7, -1.4)); m.bloco("papo", "papo", (-5.6, 5.6), (36.32, 37.7), (-6.4, 3.4), tipo="papo", tex=(11, 1, 10))          # o papo, guardado dentro do queixo: o jogo o incha
    # os olhos: a pupila é uma placa que desliza sobre o branco, e a pálpebra uma casca que desce por cima
    m.bloco("cabeca", "olho", (1.57, 7.62), (44.2, 50.3), (-5.55, .55), dois=True, tipo="olho", tex=(6, 6, 6)); m.par("pupila", "cabeca", (5.6, 47.3, -5.5)); m.bloco("pupila", "pupila", (4.6, 6.6), (46.28, 48.32), (-5.68, -5.3), dois=True, tipo="pupila", tex=(2, 2, 1))
    m.par("palpebra", "cabeca", (4.6, 50.42, -5)); m.bloco("palpebra", "palpebra", (1.45, 7.75), (49.42, 50.42), (-5.86, -4.3), dois=True, tipo="palpebra", tex=(6, 1, 2))
    # a língua, dobrada em gomos: ela sai esticando um de dentro do outro
    pai = "mandibula"
    for i in range(5): m.osso(f"lingua{i + 1}", pai, (0, 38.75, -1.5)); pai = f"lingua{i + 1}"; e = .07 * i; m.bloco(pai, pai, (-1.5 + e, 1.5 - e), (38.45 + e, 39.05 - e), (-6.4 + e, -1.2 - e), tipo="lingua", tex=(3, 1, 5))
    m.bloco("lingua5", "lingua_p", (-2.0, 2.0), (38.36, 39.14), (-7.3, -5.4), tipo="lingua", tex=(4, 1, 2))


def bracos(m):
    m.par("braco", "peito", OMBRO); m.par("antebraco", "braco", COTOVELO); m.par("mao", "antebraco", PULSO)
    m.tubo("braco", "braco", OMBRO, COTOVELO, 3.3, 3.9, (.75, .7), dois=True, tipo="braco", tex=(3, 10, 4)); m.tubo("antebraco", "antebraco", COTOVELO, PULSO, 3.22, 3.8, (.35, .5), dois=True, tipo="antebraco", tex=(3, 9, 4))
    m.bloco("mao", "palma", (9.4, 12.65), (11.15, 15.75), (-2.65, 2.45), dois=True, tipo="palma", tex=(3, 5, 5))
    # três dedos para baixo, abertos em leque, e o polegar para a frente; cada um dobra no meio e acaba numa ventosa
    for i, (a, b) in enumerate((((11.6, 11.7, 1.45), (12.0, 7.0, 2.25)), ((11.6, 11.7, -.5), (12.05, 6.75, -1.1)), ((11.6, 11.7, -2.0), (12.0, 7.4, -4.1)), ((10.3, 14.3, -2.0), (9.95, 11.0, -5.1)))):
        a, b = np.array(a), np.array(b); d = uni(b - a); n = np.linalg.norm(b - a); j = a + d * (n * .5); m.par(f"dedo{i}", "mao", a); m.par(f"ponta{i}", f"dedo{i}", j); w = 1.1 + .03 * i
        m.tubo(f"dedo{i}", f"dedo{i}", a, j, w, w, (.8, .3), dois=True, tipo="dedo", tex=(1, 3, 1)); m.tubo(f"ponta{i}", f"falange{i}", j, b, w - .12, w - .12, (.2, -.4), dois=True, tipo="dedo", tex=(1, 2, 1)); m.tubo(f"ponta{i}", f"ventosa{i}", b - d * 1.55, b + d * .2, 1.72, 1.75, dois=True, tipo="ventosa", tex=(2, 2, 2))


def pernas(m):
    m.par("coxa", "quadril", QUADRIL); m.par("canela", "coxa", JOELHO); m.par("pe", "canela", TORNOZELO)
    m.tubo("coxa", "coxa", QUADRIL, JOELHO, 5.62, 5.3, (.9, .55), dois=True, tipo="coxa", tex=(6, 9, 5)); m.tubo("canela", "canela", JOELHO, TORNOZELO, 5.4, 4.5, (.75, -.6), dois=True, tipo="canela", tex=(5, 7, 4)); a, b = np.array(JOELHO), np.array(TORNOZELO); d = uni(b - a)
    m.tubo("canela", "barra", b - d * 1.75, b + d * .15, 6.2, 5.3, dois=True, tipo="barra", tex=(6, 2, 5))
    x = TORNOZELO[0]; m.bloco("pe", "tornozelo", (x - 1.9, x + 1.9), (.6, 4.2), (-1.1, 2.5), dois=True, tipo="pe", tex=(4, 4, 4)); m.bloco("pe", "calcanhar", (x - 2.15, x + 2.15), (0.02, 1.85), (-1.5, 3.3), dois=True, tipo="pe", tex=(4, 2, 5)); m.bloco("pe", "peito_pe", (x - 2.3, x + 2.3), (.2, 1.1), (-3.0, .4), dois=True, tipo="pe", tex=(5, 1, 3))
    # os três dedos em leque, com ventosas chatas, e a membrana entre eles
    m.par("dedos", "pe", (x, .5, -1.8))
    for i, (a, g, n, w, v) in enumerate((((3.35, -1.4), 0, 5.9, 1.05, 2.05), ((5.2, -1.6), 15, 6.6, 1.5, 1.95), ((6.45, -1.0), 45, 5.9, 1.05, 2.1))):
        R = rot(0, -g, 0); O = np.array((a[0], 0, a[1])); m.no("dedos", f"pedo{i}", O, R, (-w / 2, w / 2), (.12, .78 - .03 * i), (-n, .6), dois=True, tipo="pedo", tex=(1 + (i == 1), 1, 6)); m.no("dedos", f"pventosa{i}", O, R, (-v / 2, v / 2), (.05, .9), (-n - 1.2, -n + .8), dois=True, tipo="pventosa", tex=(2, 1, 2))
    for i, (o, g, ks) in enumerate((((4.2, -1.6), 7, ((1.5, 5.3), (2.1, 3.9))), ((5.75, -1.4), 30, ((1.9, 5.5), (2.9, 4.6))))):
        for j, (w, n) in enumerate(ks): m.no("dedos", f"membrana{i}{j}", np.array((o[0], 0, o[1])), rot(0, -g, 0), (-w / 2, w / 2), (.27 + .07 * j + .03 * i, .55 - .07 * j - .03 * i), (-n, 0), dois=True, tipo="membrana", tex=(2 + (i and j), 1, 4 + (j == 0)))


def roupas(m):
    # pescador: chapéu de palha pousado nos olhos e caído para trás, e colete de couro em painéis, aberto na frente e cavado nos braços
    m.osso("chapeu", "cabeca", (0, 50.3, -4)); R = rot(15, 0, 0); O = np.array((0, 50.62, -2.6)); k = dict(tipo="palha")
    m.no("chapeu", "aba", O, R, (-10.6, 10.6), (-.1, .75), (-6.6, 11.4), tex=(21, 1, 18), **k); m.no("chapeu", "copa", O, R, (-5.2, 5.2), (.5, 4.6), (-2.6, 7.4), tex=(10, 4, 10), **k); m.no("chapeu", "copa2", O, R, (-4.2, 4.2), (4.4, 5.5), (-1.6, 6.4), tex=(8, 1, 8), **k)
    m.no("chapeu", "fita", O, R, (-5.42, 5.42), (.6, 1.95), (-2.82, 7.62), tipo="fita", tex=(11, 1, 10)); m.bloco("chapeu", "carneira", (-5.0, 5.0), (45.9, 49.2), (.9, 4.2), tipo="carneira", tex=(10, 3, 3))
    m.osso("colete", "peito", (0, 30, 0)); m.osso("colete_b", "barriga", (0, 23, 0)); k = dict(dois=True, tipo="colete")
    m.bloco("colete", "colete_costas", (-6.8, 6.8), (24.9, 34.8), (4.2, 4.95), tipo="colete", tex=(14, 10, 1)); m.bloco("colete", "colete_f", (3.0, 6.8), (24.9, 34.8), (-4.92, -4.2), tex=(4, 10, 1), **k); m.bloco("colete", "colete_ombro", (3.05, 6.1), (34.1, 34.85), (-4.5, 4.6), tex=(3, 1, 9), **k); m.bloco("colete", "colete_lado", (6.2, 6.94), (24.9, 29.6), (-4.6, 4.7), tex=(1, 5, 9), **k)
    m.bloco("colete_b", "colete_bc", (-7.45, 7.45), (20.4, 25.6), (5.2, 5.95), tipo="colete", tex=(15, 5, 1)); m.bloco("colete_b", "colete_bf", (3.4, 7.45), (20.4, 25.6), (-6.02, -5.3), tex=(4, 5, 1), **k); m.bloco("colete_b", "colete_bl", (6.8, 7.6), (20.3, 25.5), (-5.8, 5.8), tex=(1, 5, 12), **k)
    # mercador: manto nos ombros com broche, capa em dois panos e bolsa a tiracolo
    m.osso("manto", "peito", (0, 34, 0)); m.bloco("manto", "manto", (-8.3, 8.3), (30.9, 35.0), (-5.35, 5.45), tipo="manto", tex=(17, 4, 11)); m.bloco("manto", "gola", (-4.4, 4.4), (34.2, 36.1), (-3.9, 4.1), tipo="gola", tex=(9, 2, 8)); m.bloco("manto", "broche", (-1.0, 1.0), (32.2, 34.2), (-5.85, -5.1), tipo="broche", tex=(2, 2, 1))
    m.osso("capa1", "peito", (0, 34.2, 5.2)); m.bloco("capa1", "capa1", (-7.48, 7.48), (23.6, 34.6), (5.05, 5.85), tipo="capa", tex=(15, 11, 1)); m.osso("capa2", "capa1", (0, 24.2, 5.6)); m.bloco("capa2", "capa2", (-7.9, 7.9), (10.8, 24.4), (5.62, 6.38), tipo="capa", tex=(16, 14, 1))
    m.osso("bolsa", "quadril", (7, 19.4, -.4)); m.bloco("bolsa", "bolsa", (6.7, 8.75), (13.0, 18.6), (-3.5, 2.7), tipo="bolsa", tex=(2, 6, 6)); m.bloco("bolsa", "aba_bolsa", (6.6, 9.0), (16.2, 18.9), (-3.72, 2.92), tipo="aba_bolsa", tex=(2, 3, 7))
    m.osso("alca", "barriga", (0, 23, 0)); m.osso("alca_p", "peito", (0, 30, 0)); g = 48          # a correia desce do ombro esquerdo ao quadril direito, na frente e nas costas
    for z, n in ((-5.62, "f"), (5.5, "t")): m.no("alca", f"alca_{n}", np.array((3.6, 21.6, z)), rot(0, 0, g), (-.75, .75), (-4.2, 5.7), (-.28, .28), tipo="alca", tex=(1, 10, 1))
    for z, n in ((-4.36, "f"), (4.42, "t")): m.no("alca_p", f"alca_p{n}", np.array((-2.6, 27.2, z)), rot(0, 0, g), (-.75, .75), (-3.2, 5.6), (-.27, .27), tipo="alca", tex=(1, 9, 1))
    # guerreiro: capacete fechado de casco de tartaruga, que engole os olhos até a metade (eles espiam por baixo da aba), e ombreiras do mesmo casco
    m.osso("casco", "cabeca", (0, 45, 1)); m.bloco("casco", "aba", (-9.6, 9.6), (47.3, 48.7), (-7.3, 7.9), tipo="borda", tex=(19, 1, 15)); m.bloco("casco", "domo", (-9.05, 9.05), (48.5, 51.6), (-6.6, 7.2), tipo="casco", tex=(18, 3, 14)); m.bloco("casco", "domo2", (-7.1, 7.1), (51.4, 53.3), (-4.8, 5.5), tipo="casco", tex=(14, 2, 10))
    m.bloco("casco", "atras", (-9.15, 9.15), (42.0, 47.5), (.75, 7.45), tipo="casco", tex=(18, 5, 6)); m.bloco("casco", "face", (7.85, 9.25), (42.9, 47.5), (-6.0, 1.2), dois=True, tipo="casco", tex=(1, 5, 7)); m.bloco("casco", "nasal", (-1.2, 1.2), (44.7, 47.6), (-6.7, 1.1), tipo="borda", tex=(2, 3, 8))
    m.par("ombreira", "braco", OMBRO); a, b = np.array(OMBRO), np.array(COTOVELO); d = uni(a - b)
    m.tubo("ombreira", "ombreira", a + d * 1.5, a - d * 2.6, 4.7, 5.2, dois=True, tipo="casco", tex=(5, 4, 5)); m.tubo("ombreira", "ombreira_b", a - d * 2.3, a - d * 3.2, 5.2, 5.7, dois=True, tipo="borda", tex=(5, 1, 6))


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
def nu(m, roupa=None, piscando=False):
    """Só os cubos que aparecem com essa roupa (ou sem nenhuma); a pálpebra só existe enquanto pisca."""
    fora = {o for k, v in ROUPAS.items() if k != roupa for o in v}
    def some(o): return o is not None and (o in fora or some(m.PAI[o]))
    return [i for i, c in enumerate(m.cubos) if not some(c["osso"]) and (piscando or c["tipo"] != "palpebra")]
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
