"""
Shogalla: ossos e caixas. As medidas são da imagem de referência (referencia.png), em unidades de 8,55 pixels dela: x para o lado, y para cima, z para a cauda, com
z = 0 sobre o tornozelo. As larguras são as da vista de frente. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: os espinhos soltos no ar foram ligados aos outros; são uma fileira no meio da cabeça e do pescoço e duas nas costas e na cauda, como o autor
escolheu (a imagem mostra uma de lado e duas de cima); e os dentes têm todos o mesmo passo, com as presas nos cantos.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 8.55; Z0, CHAO, MEIO = 1160.0, 893.0, 1765.0
ESCALA = 14.71 / 76.76          # blocos por unidade: o porte de antes (a média de altura e comprimento), 10% maior que o Giga Lurker
PIXEL = 1.2                     # unidades por quadradinho de textura, como na imagem


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


# as juntas da perna direita: quadril, joelho, tornozelo, raiz dos dedos
PERNA = dict(quadril=(13.4, 25.0, .4), joelho=(14.9, 15.2, -7.0), tornozelo=(15.0, 4.6, -1.4), dedos=(15.2, 1.7, -7.2))
# os espinhos, tirados da imagem quadradinho por quadradinho (# base quase preta, o meio, + ponta avermelhada), da cabeça para a cauda; a última linha encosta no corpo.
# nome: (osso, de onde sai (z, y), para onde aponta em graus (90 = para cima), distância do meio do corpo, desenho)
ESPINHOS = dict(
    crista=("cabeca", (-15.6, 73.5), 90, 0, ("...+.", ".+.oo", "oo##o")),
    nuca=("pescoco3", (-10.2, 71.0), 49, 0, (".+....", ".oo...", ".oo..+", ".#o.oo", "##o##o")),
    nuca_b=("pescoco2", (-4.75, 66.0), 25, 0, ("...+..", ".+oo.+", ".o#+oo", "o##o#o")),
    pescoco=("pescoco1", (-2.35, 59.4), 13.5, 0, ("...+...", ".+.oo..", ".ooo#.+", "..##ooo", "o####o#")),
    costas_a=("tronco", (.35, 52.2), 14.5, 4.9, ("...+...", "...oo..", ".+.oo.+", ".oooo.o", "+oo#ooo", "oo###oo", "o#####o", "#######")),
    costas_b=("tronco", (2.45, 44.05), 14.5, 4.9, ("....+....", "....+....", "....oo..+", ".+.ooo.oo", ".ooooo.oo", "+oo#oooo+", ".oo##oooo", "oo####oo.", "oo#####oo", "o#######o", "#########")),
    costas_c=("tronco", (5.15, 33.6), 14.5, 4.9, ("...+...", "...o..+", ".+.oo.o", ".oooooo", "+oo#oo.", ".oo##oo", "oo###oo", "o#####o", "#######")),
    cauda_a=("cauda1", (10.2, 26.0), 88.5, 4.3, ("....+..", ".+.+o.+", ".oo#o.o", "o#####o")),
    cauda_b=("cauda2", (19.9, 23.1), 76.5, 3.2, ("..+..+.", ".oo.oo.", "oo#o##o")),
    cauda_c=("cauda3", (28.7, 21.0), 74, 2.6, ("...+.", "..oo.", "+o##o")),
    cauda_d=("cauda4", (35.7, 17.95), 66.3, 1.95, ("..+...", ".oo..+", "o##oo#")),
    cauda_e=("cauda5", (41.4, 14.05), 61.4, 1.2, ("..+.", "+oo.", "o##o")))


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "shogalla"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); cabeca(self); cauda(self); pernas(self); espinhos(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None, **k):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v / PIXEL)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(k, osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def bloco(self, osso, nome, x, y, z, **k):
        """Uma caixa reta, de um canto ao outro."""
        q = np.array([x, y, z], float); self.caixa(osso, nome, q.mean(1), q[:, 1] - q[:, 0], **k)
    def lamina(self, osso, nome, larg, a, b, meia, sobra=(0, 0), **k):
        """Uma caixa inclinada, vista de perfil: o meio vai de `a` (z, y; embaixo) a `b` (em cima), `meia` para cada lado; `sobra`: quanto passa de cada ponta."""
        a, b = np.array(a, float), np.array(b, float); d = uni(b - a); a, b = a - d * sobra[0], b + d * sobra[1]; c = (a + b) / 2; self.caixa(osso, nome, (k.pop("x", 0), c[1], c[0]), (larg, np.linalg.norm(b - a), 2 * meia), rx=math.degrees(math.atan2(d[0], d[1])), **k)


def corpo(m):
    m.osso("corpo", None, (0, 25.0, 0)); m.osso("tronco", "corpo", (0, 30.0, -1.6)); m.osso("pescoco1", "tronco", (0, 45.6, -6.4)); m.osso("pescoco2", "pescoco1", (0, 57.4, -7.9)); m.osso("pescoco3", "pescoco2", (0, 64.2, -10.6))
    m.bloco("corpo", "quadril", (-11, 11), (16.3, 30.8), (-11.9, 9.5), tipo="tronco"); m.bloco("corpo", "ventre", (-9.7, 9.7), (13.1, 17.5), (-9.6, 6.6), tipo="ventre")
    m.lamina("tronco", "peito", 19.2, (-2.3, 27.6), (-6.6, 45.0), 9.2, tipo="tronco")
    m.lamina("pescoco1", "pescoco", 14.4, (-3.35, 41.2), (-7.35, 57.35), 5.5, tipo="pescoco"); m.bloco("pescoco1", "papo", (-6.05, 6.05), (41.6, 55.4), (-14.5, -6.4), tipo="papo")
    m.lamina("pescoco2", "pescoco_m", 13.0, (-6.6, 56.0), (-10.0, 66.2), 5.2, tipo="pescoco"); m.lamina("pescoco2", "papo_m", 11.2, (-11.3, 54.1), (-13.9, 62.3), 3.3, tipo="papo")
    m.lamina("pescoco3", "pescoco_c", 12.3, (-7.2, 63.0), (-13.4, 69.0), 5.6, (.5, .8), tipo="pescoco")


def cabeca(m):
    m.osso("cabeca", "pescoco3", (0, 67.0, -12.4)); m.osso("mandibula", "cabeca", (0, 64.2, -13.2)); m.osso("lingua", "mandibula", (0, 63.6, -18.6)); m.par("palpebra", "cabeca", (5.4, 70.6, -19.9))
    b = lambda *a, **k: m.bloco("cabeca", *a, **k)
    b("cranio", (-6, 6), (65.3, 73.6), (-21.1, -10.5), tipo="cranio", tex=(10, 7, 9)); b("focinho", (-4.72, 4.72), (65.55, 71.05), (-29.4, -20.6), tipo="focinho", tex=(8, 5, 7))
    m.caixa("cabeca", "sobrancelha", (4.0, 73.0, -19.0), (4.5, 2.4, 6.6), rx=3.5, ry=15, rz=24, dois=True, tipo="sobrancelha"); m.caixa("palpebra", "palpebra", (5.25, 70.55, -19.7), (1.3, 1.36, 2.5), dois=True, tipo="palpebra", tex=(1, 1, 2))
    R = lambda *p: np.array([0, 64.2, -13.2]) + rot(-7.2, 0, 0) @ np.array(p, float)          # a mandíbula, no eixo dela: 0 na junta, reta para a frente
    j = lambda osso, n, x, y, z, **k: m.caixa(osso, n, R((x[0] + x[1]) / 2, (y[0] + y[1]) / 2, (z[0] + z[1]) / 2), (x[1] - x[0], y[1] - y[0], z[1] - z[0]), rx=-7.2, **k)
    j("mandibula", "mandibula_t", (-7, 7), (-3.3, 1.55), (-7.6, 1.2), tipo="mandibula"); j("mandibula", "mandibula_f", (-4.7, 4.7), (-3.1, .15), (-15.9, -7.0), tipo="queixo", tex=(8, 3, 7)); j("mandibula", "bochecha", (6.15, 7.1), (1.2, 3.35), (-5.5, .4), dois=True, tipo="mandibula")
    j("lingua", "lingua", (-2.9, 2.9), (.05, 1.15), (-14.2, -5.0), tipo="lingua")
    # os dentes: as presas nos cantos e os outros no mesmo passo, todos com a raiz dentro da gengiva
    d = dict(tipo="dente", tex=(1, 1, 1)); t = 1.1
    for i, z in enumerate((-28.6, -26.2, -23.8, -21.4)): m.bloco("cabeca", f"dente_c{i}", (4.25 - t / 2, 4.25 + t / 2), (64.0 if i == 0 else 64.5, 66.4), (z - t / 2, z + t / 2), dois=True, **d); j("mandibula", f"dente_b{i}", (4.25 - t / 2, 4.25 + t / 2), (-.7, 1.1), (-15.1 + 2.35 * i - t / 2, -15.1 + 2.35 * i + t / 2), dois=True, **d)
    m.bloco("cabeca", "dente_cf", (1.4 - t / 2, 1.4 + t / 2), (64.5, 66.4), (-28.6 - t / 2, -28.6 + t / 2), dois=True, **d); j("mandibula", "dente_bf", (1.4 - t / 2, 1.4 + t / 2), (-.7, 1.1), (-15.1 - t / 2, -15.1 + t / 2), dois=True, **d)


def cauda(m):
    # cada anel entra um pouco no anterior: (raiz, ponta) do meio dele em (z, y), meia altura, largura
    C = (((7.0, 19.2), (18.5, 18.65), 7.0, 15.0), ((17.9, 17.7), (26.1, 15.85), 5.65, 12.4), ((25.6, 16.05), (33.9, 13.85), 5.4, 10.1), ((33.0, 14.45), (40.2, 11.35), 4.3, 7.6), ((39.4, 11.35), (45.55, 8.2), 3.3, 5.2)); pai = "corpo"
    for i, (a, b, meia, larg) in enumerate(C):
        a, b = np.array(a), np.array(b); d = uni(b - a); n = f"cauda{i + 1}"; m.osso(n, pai, (0, a[1], a[0] + .6)); pai = n; c = (a - d * (1.4 if i else .2) + b) / 2
        m.caixa(n, n, (0, c[1], c[0]), (larg, 2 * meia, np.linalg.norm(b - a) + (1.4 if i else .2)), rx=-math.degrees(math.atan2(d[1], d[0])), tipo="cauda")


def pernas(m):
    P = PERNA; m.par("coxa", "corpo", P["quadril"]); m.par("canela", "coxa", P["joelho"]); m.par("pe", "canela", P["tornozelo"]); m.par("dedos", "pe", P["dedos"])
    m.caixa("coxa", "coxa", (14.55, 21.2, -3.3), (9.1, 16.2, 11.2), rx=35, ry=-9, rz=5, dois=True, tipo="coxa")
    m.caixa("canela", "canela", (14.75, 10.6, -4.5), (8.7, 14.6, 9.0), rx=-31, ry=-3, dois=True, tipo="canela"); m.bloco("pe", "tornozelo", (10.8, 18.9), (3.6, 8.1), (-6.0, 2.5), dois=True, tipo="tornozelo")
    m.bloco("pe", "pe", (9.75, 20.35), (0, 4.6), (-7.5, 3.25), dois=True, tipo="pe")
    for i, (x, g, z) in enumerate(((10.95, 9, -12.2), (15.1, 0, -13.1), (19.25, -9, -12.2))): m.caixa("dedos", f"dedo{i}", (x, 1.76, (z - 5.6) / 2), (2.9, 3.32 - .1 * i, -5.6 - z), ry=g, dois=True, tipo="dedo", tex=(2, 3, 6))


def retalhos(D):
    """O desenho em poucas caixas: retângulos cheios, os maiores primeiro. Devolve (coluna, linha, largura, altura)."""
    livre = np.array([[c != "." for c in l] for l in D]); out = []
    while livre.any():
        melhor = (0,)
        for y in range(livre.shape[0]):
            for x in range(livre.shape[1]):
                w = livre.shape[1] - x
                for h in range(1, livre.shape[0] - y + 1):
                    l = livre[y + h - 1, x:x + w]; w = int(np.argmin(l)) if not l.all() else w
                    if not w: break
                    melhor = max(melhor, (w * h, h, x, y, w))
        _, h, x, y, w = melhor; livre[y:y + h, x:x + w] = False; out.append((x, y, w, h))
    return out
def ligado(D):
    """Se todo quadradinho chega à última linha pelos lados."""
    P = {(y, x) for y, l in enumerate(D) for x, c in enumerate(l) if c != "."}; V = [p for p in P if p[0] == len(D) - 1]; F = set(V)
    while V:
        y, x = V.pop()
        for q in ((y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)):
            if q in P and q not in F: F.add(q); V.append(q)
    return F == P
def espinhos(m):
    for n, (osso, (z, y), g, x, D) in ESPINHOS.items():
        assert ligado(D) and len({len(l) for l in D}) == 1, n
        base = [("#" if c != "." else ".") for c in D[-1]]; D = [*D, "".join(base), "".join(base)]; g = math.radians(g); fora = np.array([math.cos(g), math.sin(g)]); ao = np.array([math.sin(g), -math.cos(g)])          # duas linhas a mais, enterradas na pele
        m.osso("esp_" + n, osso, (0, y, z)) if not x else m.par("esp_" + n, osso, (x, y, z))
        for i, (c, l, w, h) in enumerate(retalhos(D)):
            p = np.array([z, y]) + ao * (c + w / 2) * PIXEL + fora * (len(D) - 2 - l - h / 2) * PIXEL
            m.caixa("esp_" + n, f"esp_{n}{i}", (x, p[1], p[0]), (1.1, h * PIXEL, w * PIXEL), rx=90 - math.degrees(g), dois=bool(x), tipo="espinho", tex=(1, h, w), desenho=[D[k][c:c + w] for k in range(l, l + h)])


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2), "porte", round(float(math.sqrt(d[1] * d[2]) * m.escala), 3))
