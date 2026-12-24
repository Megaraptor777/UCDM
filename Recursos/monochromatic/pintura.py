"""
Monochromatic: a pintura. Os desenhos foram transcritos pixel a pixel das faces da imagem de referência, já sem a sombra que o Blockbench
põe em cada face, porque o jogo sombreia de novo. O couro é branco, em xadrez regular de poucos tons; a barriga, de placas creme; a coroa,
de ouro com as pedras no lugar delas. O que a imagem não mostra (o outro lado, as costas, o topo dos gomos por dentro, o avesso da coroa,
a boca) continua o mesmo desenho: nenhuma face fica lisa. Os olhos são um amarelo só, sem pupila.
"""
import numpy as np

FACES = ("north", "south", "west", "east", "up", "down")
# canto 0 da textura, direção u, direção v e normal de cada face, em meias medidas da caixa
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)),
            west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
BRANCO = np.array([[176, 175, 177], [225, 225, 228], [232, 232, 235], [241, 241, 243], [250, 250, 252]], float)      # 0 = cinza das linhas do rosto, 4 = branco
CREME = np.array([[205, 188, 158], [226, 212, 184], [243, 233, 206], [253, 249, 236]], float); TAUPE = np.array([222, 213, 207], float)
AMARELO = np.array([255, 221, 0], float)
CORES = dict(vermelho=(208, 28, 40), laranja=(232, 116, 24), ouro=(232, 184, 36), verde=(88, 202, 44), verde_claro=(108, 236, 62), ciano_escuro=(38, 206, 218), azul=(26, 98, 214), azul_claro=(42, 128, 255),
             ciano=(56, 226, 250), roxo=(140, 42, 222), violeta=(166, 48, 255), magenta_escuro=(200, 50, 168), magenta=(240, 72, 252), rosa=(255, 66, 176))
OURO = dict(D=(198, 134, 30), d=(216, 150, 28), g=(238, 182, 44), G=(252, 208, 54), P=(255, 228, 104), s=(202, 152, 38))
PEDRAS = {"R": (250, 66, 54), "r": (212, 40, 42), "Q": (172, 24, 30), "q": (148, 20, 18), "B": (128, 157, 255), "b": (68, 90, 190), "N": (61, 86, 186), "n": (36, 53, 148), "E": (190, 255, 194), "e": (40, 206, 72), "F": (62, 216, 86), "f": (8, 152, 46),
          "H": (8, 160, 45), "h": (4, 124, 28), "V": (233, 167, 255), "v": (188, 57, 232), "W": (168, 42, 211), "w": (123, 10, 190), "T": (198, 250, 252), "t": (82, 236, 240), "U": (66, 218, 224), "u": (8, 182, 162), "K": (150, 188, 255), "k": (86, 123, 245),
          "L": (76, 108, 236), "l": (38, 46, 190), "M": (52, 62, 188), "m": (34, 36, 150), "C": (255, 134, 188), "c": (244, 54, 86), "Z": (226, 42, 80), "z": (166, 32, 72)}
# a coroa vista de fora, de cima para baixo; a última fileira é o aro
COROA = dict(north=("....PP....", "...GRrG...", "...GQqG...", "P..GPPG..P", "GGsGEeGsGG", "GBbGFfGVvG", "gNngHhgWwg", "DDddggdDDD"), west=("P...PP...P", "G..GKkGGGG", "GTtGLlGCcG", "gUugMmgZzg", "DDDDgGdDDD"),
             south=("....PP....", "P..GRrG..P", "GGsGQqGsGG", "GTtGPPGCcG", "gUugggggZzg"[:7] + "Zzg", "DDDdggdDDD")); COROA["east"] = tuple(l[::-1] for l in COROA["west"])
CRANIO = ((263, 263, 268, 264, 270, 255, 255, 272, 267, 273, 271, 273, 259), (261, 240, 181, 187, 235, 279, 268, 250, 274, 266, 260, 275, 261), (245, 0, 0, 0, 200, 205, 262, 274, 257, 273, 270, 260, 273), (243, 0, 0, 0, 268, 248, 218, 272, 275, 264, 274, 265, 272),
          (259, 253, 251, 265, 236, 184, 273, 280, 247, 273, 260, 270, 260), (183, 184, 188, 179, 178, 248, 262, 266, 255, 262, 267, 259, 251), (250, 241, 243, 249, 248, 250, 250, 246, 261, 249, 259, 248, 248), (256, 254, 253, 251, 249, 250, 255, 248, 248, 250, 245, 247, 248))
FOCINHO_LADO = ((251, 263, 260, 270, 266, 255, 262, 262), (155, 153, 268, 270, 250, 271, 262, 262), (266, 254, 261, 255, 270, 255, 255, 262), (254, 250, 262, 246, 250, 255, 262, 262), (184, 184, 184, 243, 178, 183, 183, 183))
FOCINHO_FRENTE = ((250, 262, 262, 262, 262, 250), (160, 240, 262, 262, 240, 160), (248, 250, 262, 262, 250, 248), (250, 232, 240, 240, 232, 250), (178, 184, 178, 178, 184, 178))


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def tons(v):
    """Do cinza lido na imagem ao tom da paleta."""
    v = np.array(v, float); return BRANCO[np.select([v < 215, v < 238, v < 250, v < 262], [0, 1, 2, 3], 4)]
def cheio(c, forma): return np.broadcast_to(np.array(c, float), forma + (3,)).copy()


# ================================================= os gomos do corpo =================================================
def placas(d, a, periodo):
    """A barriga: `d` = distância da beira, `a` = pixels desde a ponta da frente. Placas creme com moldura e um sulco entre elas."""
    k = a % periodo; fim = periodo - 1
    return np.select([d == 0, k == 0, k == fim, k == fim - 1], [1, np.where(d >= 2, 0, 1), np.select([d == 1, d == 2], [0, 2], 3), np.where(d == 1, 2, 3)], 2)
def gomo(f, x, y, w, h, c):
    parte = c["parte"]; miudo = parte != "corpo"; listras = 3 if parte != "cauda" else 0; W, H, D = c["tex"]
    if f == "down":
        d = np.minimum(x, w - 1 - x)
        if parte == "cauda": return BRANCO[np.where(d == 0, 3, np.where((x + y) % 2 == 0, 2, 4))]
        return CREME[placas(d, h - 1 - y, 5 if parte == "corpo" else 4)]
    if f == "up":
        d = np.minimum(x, w - 1 - x); return BRANCO[np.select([d == 0, d == 1, d == 2, d == 3], [4, np.where(y % 2 == 0, 3, 4), np.where(y % 2 == 1, 1 + 1, 4), np.where(y % 2 == 0, 2, 4)], 4)]
    a = (x if f == "west" else w - 1 - x) if f in ("west", "east") else np.minimum(x, w - 1 - x)
    claro = (a + y) % 2 == 0 if miudo or f in ("north", "south") else np.where(y == 3, ~np.isin(a % 4, (1, 2)), ~(np.isin(a % 4, (3, 0)) & (a > 0))); fundo = h - 1 - y
    n = np.select([y == 0, y == 1, y <= 4], [4, np.where(a % 4 == 1, 2, 4), np.where(claro, 4, 1)], np.where(y == 5, np.where(np.isin(a % 4, (3, 0)), 4, 3), np.where(a % 8 == 1, 2, 3)))
    T = BRANCO[n]
    if listras:
        meio = (a > 0) & (x > 0) & (x < w - 1)
        T = np.where((fundo == 2)[..., None], TAUPE, T); T = np.where((fundo == 1)[..., None], CREME[np.where(meio, 2, 1)], T); T = np.where((fundo == 0)[..., None], CREME[np.where(f in ("north", "south"), 1, 0)], T)
    return T


# ======================================================== cabeça =======================================================
def cabeca(f, x, y, w, h, nome):
    d = np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)); xadrez = (x + y) % 2 == 0
    if nome == "cranio":
        if f in ("west", "east"):
            T = tons(CRANIO); T[2:4, 1:4] = AMARELO; return T if f == "west" else T[:, ::-1]
        if f == "north": return np.where(((y == 5) & (np.minimum(x, w - 1 - x) < 2))[..., None], BRANCO[0], BRANCO[np.where((y <= 1) & (x % 2 == 1), 3, 4)])
        if f == "up": return BRANCO[np.where((d == 1) & xadrez, 2, np.where((d == 2) & ~xadrez, 3, 4))]
        if f == "down": return CREME[placas(np.minimum(x, w - 1 - x), h - 1 - y, 4)]
        return BRANCO[np.where((d >= 1) & xadrez, 2, 4)]
    if nome == "focinho":
        if f in ("west", "east"): T = tons(FOCINHO_LADO); return T if f == "west" else T[:, ::-1]
        if f == "north": return tons(FOCINHO_FRENTE)
        if f == "up": return BRANCO[np.where((np.minimum(x, w - 1 - x) == 1) & (y >= 2), 2, np.where((y == 1) | (y == 5) & (d >= 1), 3, 4))]
        if f == "down": return cheio(BRANCO[0], (h, w))
        return BRANCO[np.where(xadrez, 3, 4)]
    # queixo
    if f == "down": return CREME[placas(np.minimum(x, w - 1 - x), h - 1 - y, 4)]
    if f == "up": return BRANCO[np.where(xadrez, 2, 3)]
    return BRANCO[np.where(y == 0, np.where(x % 2 == 0, 3, 4), np.where(x % 3 == 1, 2, 3))]


def coroa(f, x, y, w, h, c):
    lado, (a, b) = c["face"], c["col"]; dentro = dict(north="south", south="north", west="east", east="west")[lado]; fila = h - 2 - y       # 0 = o aro; -1 = o que entra na cabeça
    ouro = lambda k: np.array([OURO[l] for l in "DdgGPs"], float)[k]
    if f == lado:
        D = COROA[lado]; T = np.zeros((h, w, 3)); cor = {**OURO, **PEDRAS}
        for j in range(h):
            for i in range(w): T[j, i] = cor[D[len(D) - 1 - max(0, h - 2 - j)][a + i]]
        return T
    if f == "up": return ouro(np.where((x + y) % 2 == 0, 4, 3))
    if f == "down": return ouro(np.where((x + y) % 2 == 0, 0, 1))
    if f == dentro: return ouro(np.where(fila <= 0, 0, np.where(y == 0, 3, np.where((x + a + y) % 2 == 0, 2, 5))))
    return ouro(np.where(fila <= 0, 0, np.where(y == 0, 4, np.where(x % 2 == 0, 3, 2))))


def crista(f, x, y, w, h, c):
    base = np.array(CORES[c["cor"]], float); D = c["desenho"]; n = len(D); rampa = np.stack([base * .72, base * .9, base, base + (255 - base) * .24]); H = c["tex"][1]
    if f in ("west", "east"): k = np.array([[int(ch) for ch in D[min(j, n - 1)]] for j in range(h)]); return rampa[k if f == "west" else k[:, ::-1]]
    if f == "up": k = np.array([int(ch) for ch in D[0]]); return rampa[np.minimum(k + 1, 3)][:, None]
    if f == "down": return cheio(rampa[0], (h, w))
    k = np.array([int(D[min(j, n - 1)][0 if f == "north" else -1]) for j in range(h)]); return np.repeat(rampa[np.maximum(k - (f == "south"), 0)][:, None], w, 1)


def textura(c, f):
    w, h = tamanho(c["tex"], f); y, x = np.mgrid[0:h, 0:w]; tipo = c["tipo"]; nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; par = (x + y) % 2 == 0
    if tipo == "gomo": return gomo(f, x, y, w, h, c)
    if tipo == "cabeca": return cabeca(f, x, y, w, h, nome)
    if tipo == "coroa": return coroa(f, x, y, w, h, c)
    if tipo == "crista": return crista(f, x, y, w, h, c)
    if tipo == "braco": return BRANCO[np.where(par, 4, 3) if f in ("up", "north") else np.where(par, 1 if f == "west" and 0 < x.shape[1] else 2, 4) * (np.minimum(y, h - 1 - y) > 0) + 3 * (np.minimum(y, h - 1 - y) == 0)]
    if tipo == "dedo": return BRANCO[np.where((x if f in ("west", "east") else y) % 2 == 0, 4, 3)]
    if tipo == "garra": p = np.array([[24, 24, 28], [40, 40, 46], [60, 60, 68]], float); return p[np.where(f == "up", np.where(par, 2, 1), np.where((x + y * 2) % 3 == 0, 1, 0))]
    if tipo == "dente": return CREME[np.where(y == h - 1, 3, 2)] if f not in ("up", "down") else cheio(CREME[3 if f == "down" else 1], (h, w))
    if tipo == "boca": p = np.array([[120, 18, 26], [150, 28, 36], [182, 48, 54]], float); return p[np.where(np.minimum(x, w - 1 - x) == 0, 0, np.where(y % 2 == 0, 2, 1))]
    if tipo == "lingua": p = np.array([[208, 144, 28], [238, 180, 50], [255, 220, 92]], float); return p[np.where(nome == "lingua2", 0, np.where(f in ("up", "down"), 1 + y % 2, 1))]
    raise ValueError(tipo)
def pintar(cubos):
    """Textura RGBA de cada face de cada cubo; o lado direito é o espelho do esquerdo."""
    saida = []
    for c in cubos:
        if c["lado"] == -1: e = saida[-1]; saida.append({f: e[TROCA.get(f, f)][:, ::-1] for f in FACES}); continue
        t = {f: textura(c, f) for f in FACES}
        for f, T in t.items(): assert T.shape[:2] == tamanho(c["tex"], f)[::-1], (c["nome"], f, T.shape)
        saida.append({f: np.concatenate([np.clip(T, 0, 255), np.full(T.shape[:2] + (1,), 255.0)], -1).round().astype(np.uint8) for f, T in t.items()})
    return saida
