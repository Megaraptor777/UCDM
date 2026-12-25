"""
Aerocolossus: a pintura. Cada texel que aparece na imagem de referência sai dela: a câmera calibrada o projeta lá e ele vira a mediana dos
pixels que cobre, sem a sombra que o Blockbench põe em cada face (o jogo sombreia de novo). Os dois lados são o mesmo desenho, os tons são
reunidos em duas paletas curtas (escama e ouro) e o que a imagem não mostra continua o desenho da face vizinha. Olho, narinas, placas da
barriga, chifres, emblemas das pernas e membranas têm lugar certo e são desenhados por nome, copiando o que se lê na imagem.
"""
import os
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
FACES = ("north", "south", "west", "east", "up", "down")
# canto 0 da textura, direção u, direção v e normal de cada face, em meias medidas da caixa
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)),
            west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def dourado(T): return (T[..., 0] - T[..., 2]) > .3 * T[..., 0]


def amostrar(cubos, imagem=os.path.join(AQUI, "referencia.png")):
    """Cor de cada texel que aparece na imagem (nan nos outros), sem sombra e simétrica; e a de cada quadro das membranas."""
    import camera
    from modelo import malhas
    ref = np.array(Image.open(imagem).convert("RGBA")).astype(float); fundo = ref[..., 3] < 250; ref = ref[..., :3]; camera.vista(); cx = camera.virados(); _, dono, lado, uv = camera.tracar(cx, recorte=False)
    def le(s, w, h, sombra, minimo=5):
        T = np.full((h, w, 3), np.nan); P = np.zeros((h, w)); q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); cor = ref[s]; idx = cel[:, 1] * w + cel[:, 0]
        for t in np.unique(idx):
            m = idx == t; n = int(m.sum())
            if n < minimo: continue
            b = m & (d < .34); b = b if b.sum() >= 3 else m; T[t // w, t % w] = np.median(cor[b], 0) / sombra; P[t // w, t % w] = n
        return T, P
    saida, peso = [], []
    for i, c in enumerate(cx):
        a, p = {}, {}
        for k, f in enumerate(FACES): w, h = tamanho(c["tex"], f); s = (dono == i) & (lado == k) & ~fundo; a[f], p[f] = le(s, w, h, luz(camera.face_mundo(c, f)[3]))
        saida.append(a); peso.append(p)
    peles = [le((dono == len(cx) + i) & ~fundo, *m.tex, .62, 3)[0] for i, m in enumerate(malhas)]
    for i, c in enumerate(cubos):
        def junta(A, B, a, b):       # o texel do lado que o mostra maior
            p = np.where(np.isnan(A[..., 0]), 0, a), np.where(np.isnan(B[..., 0]), 0, b); return np.where((p[0] >= p[1])[..., None], A, B)
        if c["lado"] == 1:
            for f in FACES: g = TROCA.get(f, f); saida[i][f] = junta(saida[i][f], saida[i + 1][g][:, ::-1], peso[i][f], peso[i + 1][g][:, ::-1])
        elif c["lado"] == 0:
            a, p = dict(saida[i]), dict(peso[i])
            for f in FACES: g = TROCA.get(f, f); saida[i][f] = junta(a[f], a[g][:, ::-1], p[f], p[g][:, ::-1])
    return saida, peles


PELE = np.array([(150, 145, 160), (176, 170, 184), (196, 192, 204), (212, 210, 218), (226, 225, 230), (238, 237, 241), (250, 250, 252)], float)
OURO = np.array([(118, 78, 22), (156, 104, 28), (190, 132, 36), (216, 160, 52), (236, 184, 66), (248, 208, 96), (255, 230, 138)], float)
ROXO = dict(k=(12, 8, 18), a=(66, 26, 128), b=(104, 48, 178), c=(140, 78, 214), d=(172, 104, 240), e=(204, 142, 252), B=(224, 172, 255))
def limpa(T):
    """Joga fora o texel que na verdade é de outra peça que passa na frente (escuro demais para a sua face)."""
    T = T.copy(); m = ~np.isnan(T[..., 0]); v = np.nan_to_num(T); T[m & (lum(v) < np.where(dourado(v), 112, 150))] = np.nan; T[m & (v[..., 1] > .84 * v[..., 0]) & (v[..., 2] < .62 * v[..., 0]) & (lum(v) < 165)] = np.nan; return T
def quantiza(T):
    ouro = dourado(T); out = np.empty_like(T)
    for m, P in ((ouro, OURO), (~ouro, PELE)): out[m] = P[(((T[m][:, None] - P) * (1, 1.2, 1)) ** 2).sum(-1).argmin(-1)] if m.any() else out[m]
    return out


def membrana(m):
    """
    A pele da asa, como na imagem: cinza-claro no meio com veios no sentido dos dedos, cinza-arroxeado junto dos ossos, um filete de ouro ao
    longo dos dois dedos, uma pequena pirâmide de ouro em cada canto de baixo e a barra roxa recortada em degraus.
    """
    w, h = m.tex; y, x = np.mgrid[0:h, 0:w]; nome = m.nome[:-2]; out = np.zeros((h, w, 3)); fica = np.ones((h, w), bool)
    if nome == "patagio":        # o triângulo entre o braço e o antebraço: moldura e losango de ouro
        borda = (x < 2) | (x >= w - 2) | (y >= h - 2) | (y < 2); los = np.abs(x - w / 2 + .5) + np.abs(y - h * .4) ; n = np.where(borda, 2 + (x + y) // 2 % 2, 0); out = np.where(borda[..., None], OURO[n], PELE[2 + (x + y) // 3 % 2]); m2 = (los > 1.6) & (los < 3) & ~borda; out[m2] = OURO[2]
        return np.concatenate([out, np.full((h, w, 1), 255.0)], -1).round().astype(np.uint8)
    if nome == "membrana4": a, b, base = x, np.full_like(x, 99), y            # do cotovelo ao corpo: um só dedo, na borda x = 0
    else: a, b, base = x, w - 1 - x, y
    k = np.minimum(a, b); f = y / (h - 1); veio = np.array([4, 4, 5, 5, 4, 3, 3, 4])[(a // 2 + y // 7) % 8]
    roxo = np.where(nome == "membrana4", 2 + (y % 5 == 0), 2.2 + 3.2 * (1 - f) + ((y // 2) % 2)); n = np.where(k < roxo + 1, 2, veio); n = np.where(k < roxo - 1, 1, n); n = np.where(f < .22, 1, n); out = PELE[np.clip(n, 0, 6)]
    tri = np.array([list(r) for r in ("...o...", "..ool..", ".oo.oo.", ".o...o.", "oooloou")])      # a pirâmide
    alto = h - 4
    for lado in (a, b):
        fil = (lado < 2 + (f > .55)) & (lado >= 1) & (f > .1); out[fil] = OURO[np.where(lado[fil] == 1, 2 + (y[fil] // 5) % 2, 3 + (y[fil] // 4) % 2)]
        for r in range(5):
            for c in range(7):
                if tri[r, c] != ".": s = (y == alto - 6 + r) & (lado == 4 + c); out[s] = OURO[dict(o=2, l=5, u=1)[tri[r, c]]]
    barra = y >= h - 5; out[barra & (k >= 1)] = PELE[1 + (x + y) % 5 // 4][barra & (k >= 1)]; recorte = np.array([0, 1, 1, 2, 3, 2, 2, 1])[(x // 2) % 8] + (np.minimum(k, 8) > 5) * 1; fica = y < h - recorte
    return np.concatenate([np.clip(out, 0, 255), np.where(fica, 255.0, 0)[..., None]], -1).round().astype(np.uint8)


def fundo(f, w, h):
    """O couro onde a imagem não mostra: escamas largas em fiadas desencontradas, mais claras em cima."""
    y, x = np.mgrid[0:h, 0:w]; n = np.array([4, 5, 4, 3])[((x + (y // 2 % 2) * 2) // 3 + (y // 2)) % 4]; return PELE[np.clip(n + (1 if f in ("up", "north") else 0) - (f == "down"), 0, 6)]


def pintar(cubos, amostras=None):
    """Textura RGBA de cada face de cada cubo."""
    amostras = amostras or amostrar(cubos)[0]; saida = []
    for i, c in enumerate(cubos):
        if c["lado"] == -1: e = saida[-1]; saida.append({f: e[TROCA.get(f, f)][:, ::-1] for f in FACES}); continue
        nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; tipo = c["tipo"]; pronto = {}
        if tipo in ("pele", "braco", "falange", "vareta", "dedo", "barriga"): a = {f: limpa(T) for f, T in amostras[i].items()}
        for f in FACES:
            w, h = tamanho(c["tex"], f); y, x = np.mgrid[0:h, 0:w]; lado = f in ("north", "south", "west", "east"); k = np.minimum(x, w - 1 - x)
            if tipo == "ouro": img = OURO[np.where(y % 2 == 0, 5, 3) + (k > 0) * 1 - (f == "south")] if lado else np.full((h, w, 3), OURO[5 if f == "up" else 2])
            elif tipo in ("garra", "dente"): img = (OURO[np.clip(6 - np.floor(y / h * 3).astype(int), 0, 6)] if tipo == "garra" else np.array([(250, 226, 150), (252, 238, 188), (255, 249, 226)])[np.clip((y if nome.startswith("dente_c") else h - 1 - y) + (h < 2), 0, 2)]) if lado else np.full((h, w, 3), OURO[5])
            elif tipo == "espinho": img = OURO[np.clip(5 - (h - 1 - y < 2) * 2 - (x + y) % 2, 1, 6)] if lado else np.full((h, w, 3), OURO[6])
            elif tipo == "lamina":       # pena: haste escura e barbas claras em faixas inclinadas
                n = int(nome[-1]); d = (x if f == "west" else w - 1 - x) if lado else (y if f == "up" else h - 1 - y); t = d / max((w if lado else h) - 1, 1); img = OURO[np.clip((1 if n == 1 else 4 if n == 9 else 3) + np.floor(t * (3.4 if n == 1 else 1.6)).astype(int) + (n in (3, 4, 7, 8)) + (d // 2 % 2) * (n > 1), 0, 6)]
            elif tipo == "boca": img = OURO[np.where((k + y) % 2, 2, 1)]
            elif tipo == "lingua": img = OURO[np.where(np.abs(x - (w - 1) / 2) < 1, 4, 3)]
            else: T = a[f]; img = quantiza(np.where(np.isnan(T), fundo(f, w, h), T))
            pronto[f] = np.concatenate([np.clip(img, 0, 255), np.full((h, w, 1), 255.0)], -1).round().astype(np.uint8)
        detalhes(nome, c, pronto, amostras[i]); saida.append(pronto)
    return saida


def desenho(T, linhas, mapa, x0=0, y0=0):
    """Pinta `linhas` de letras em `T`; quando a linha é mais curta que a face, ela é a metade da esquerda e a outra é o seu espelho."""
    for j, l in enumerate(linhas):
        for i, q in enumerate(l):
            if q in mapa:
                T[y0 + j, x0 + i, :3] = mapa[q]
                if x0 == 0 and len(l) == (T.shape[1] + 1) // 2: T[y0 + j, T.shape[1] - 1 - i, :3] = mapa[q]
M = {**ROXO, "O": tuple(OURO[2]), "o": tuple(OURO[3]), "l": tuple(OURO[5]), "L": tuple(OURO[6]), "m": tuple(OURO[4]), "s": tuple(OURO[1]), "p": tuple(PELE[4]), "P": tuple(PELE[6]), "q": tuple(PELE[3]), "r": tuple(PELE[2]), "t": tuple(PELE[1]), "n": (112, 104, 126)}
def placas(T, desloca=0):
    """Placas de ouro da barriga: uma linha escura atravessada a cada 5 texels e o meio de cada placa mais claro."""
    h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; k = np.minimum(x, w - 1 - x); r = (y + desloca) % 5; T[..., :3] = OURO[np.where(r == 0, 2 + (k < 2), np.where((r == 1) | (r == 4), 5, 6) - (k == 0) * 1)]


def detalhes(nome, c, t, amostra=None):
    """O que tem lugar certo na imagem."""
    if nome == "cranio":
        desenho(t["north"], ("ppPloo", "PqObeB", "pmbdBk", "oobeBk", "qqmcde", "Pqpppp", "pqpqpp", "rrqqqq", "PPPPPP"), M)
        T = t["up"]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; k = np.abs(x - w // 2); T[..., :3] = PELE[np.where((x + y // 2) % 4 == 0, 4, 6)]; m = k <= 1; T[m, :3] = OURO[np.where(k == 0, 5, 3)[m]]; m = (k == 1 + (h - y) // 2) & (y > 3); T[m, :3] = OURO[4]
        for f in ("west", "east"):       # o filete de ouro que sai do olho e sobe para trás
            T = t[f]; h, w = T.shape[:2]; T[4:, (slice(7, None) if f == "west" else slice(0, w - 7)), :3] = PELE[3]
            for a, b, n in ((0, 3, 3), (1, 3, 3), (2, 3, 4), (3, 3, 3), (3, 2, 3), (4, 2, 4), (5, 2, 3), (6, 1, 3), (7, 1, 3)): T[b, a if f == "west" else w - 1 - a, :3] = OURO[n]
    if nome == "focinho":
        desenho(t["north"], ("PPPP", "ptpP", "pqqp", "plrl"), M)
        for f in ("west", "east"):       # a raiz dourada de cada dente, um texel sim, um não
            for d in range(t[f].shape[1]): t[f][3, d if f == "west" else -1 - d, :3] = OURO[4] if d % 2 and d < 11 else PELE[3]
        T = t["up"]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; T[..., :3] = PELE[np.where((x * 3 + y) % 5 == 0, 4, 6)]; m = np.abs(x - 3) == 1; T[m & (y > 1), :3] = OURO[4]; T[m & (y > 1) & (y < 5) , :3] = OURO[6]; T[(x == 3) & (y > 1), :3] = OURO[5]; T[(x == 3) & (y > 6), :3] = OURO[6]; T[(np.abs(x - 3) == 2) & (y > 7), :3] = OURO[5]
    if nome == "queixo":
        desenho(t["north"], ("mPm", "mpl", "pPq"), M); placas(t["down"], 1); T = t["up"]; T[..., :3] = OURO[3]; T[:, 1:-1, :3] = OURO[4]
        for f in ("west", "east"):
            for d in range(t[f].shape[1]): t[f][0, d if f == "west" else -1 - d, :3] = OURO[4] if d % 2 and d < 9 else PELE[4]
    if nome == "chifre1":
        for f in ("north", "west", "east", "south"): t[f][-2:, :, :3] = PELE[5]
    if nome.startswith("queixada"): placas(t["down"], 1); t["down"][:, :2, :3] = t["down"][:, -2:, :3] = PELE[4]
    if nome in ("nuca", "pesc1", "pesc2", "pesc3"): placas(t["down"], 1); t["north"][...,:3] = PELE[6]; t["north"][-1, :, :3] = OURO[6]
    if nome == "nuca" or nome.startswith("pesc"): espinha(t["up"])
    if nome in ("nuca", "pesc1", "pesc2", "pesc3", "peito", "abdome", "pelve", "cauda1"):
        for f in ("west", "east"):       # borda branca na frente e o losango de ouro do lado
            T = t[f]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; d = x if f == "west" else w - 1 - x; sei = ~np.isnan(amostra[f][..., 0]); g = dourado(T[..., :3].astype(float)) & (y < h - 1); T[g & ((np.pad(g, 1)[:-2, 1:-1] * 1 + np.pad(g, 1)[2:, 1:-1] + np.pad(g, 1)[1:-1, :-2] + np.pad(g, 1)[1:-1, 2:] + np.pad(g, 1)[2:, 2:] + np.pad(g, 1)[:-2, :-2] + np.pad(g, 1)[2:, :-2] + np.pad(g, 1)[:-2, 2:]) == 0), :3] = PELE[3]
            meio = w / 2 + .5; v = np.abs(d - meio); base = h - 1 - y; m = (np.abs(base - (1 + (w / 2 - v) * .55 + 1)) < .55) | ((base < 2) & (v > w / 2 - 2)); m &= (d > 0) & ~(sei & (nome != "cauda1")); T[m, :3] = OURO[np.where((d + y) % 3 == 0, 2, 3)[m]]; T[(base == 0) & (d > 0), :3] = OURO[np.where(d % 3 == 0, 4, 5)[(base == 0) & (d > 0)]]; T[(d == 0), :3] = PELE[6]
    if nome == "peito":
        T = t["north"]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; k = np.minimum(x, w - 1 - x); T[..., :3] = PELE[np.where((x // 2 + y // 2) % 3 == 0, 5, 6)]; m = (h - 1 - y <= 2) & (k == 0) | (h - 1 - y == 0) & (k < 2); T[m, :3] = OURO[4 + (x + y) % 2][m]
    if nome in ("abdome", "pelve"): t["north"][..., :3] = PELE[6]; t["north"][-2:, :, :3] = OURO[5]
    if nome in ("peito", "abdome", "pelve"): espinha(t["up"]); placas(t["down"], 1)
    if nome.startswith("quilha"):
        placas(t["down"], 1)
        for f in ("north", "south", "west", "east", "up"): t[f][..., :3] = OURO[2]
        if nome == "quilha1": t["north"][..., :3] = PELE[6]; t["north"][-1, :, :3] = OURO[5]
    if nome.startswith("cauda"):
        i = int(nome[-1]); espinha(t["up"])
        if i < 7:
            placas(t["down"], 1); t["down"][..., :3] = np.clip(t["down"][..., :3] * .5 + np.array((250, 224, 160)) * .5, 0, 255)
            for f in ("west", "east"):       # escamas em cima, zigue-zague de ouro e a barriga clara
                T = t[f]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; d = x if f == "west" else w - 1 - x
                for r in range(h - 1): T[r][dourado(T[r, :, :3].astype(float)), :3] = PELE[3]
                z = h - 2 - (h >= 7) - (np.array([0, 1, 2, 3, 2, 1])[d % 6] if h >= 7 else np.array([0, 1, 2, 1])[d % 4] if h > 4 else 0 * d); T[y == z, :3] = OURO[np.where(d % 4 == 2, 4, 2)[y == z]]; T[y == h - 1, :3] = (250, 224, 160); T[(y == h - 2) & (h >= 7), :3] = (240, 212, 146)
    if nome == "coxa":
        T = t["north"]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; k = np.minimum(x, w - 1 - x); m = (y == h - 1) | ((y == h - 2) & (k < 2)); T[m, :3] = OURO[np.where((x + y) % 2, 5, 4)[m]]
        for f in ("west", "east"):       # o emblema do lado da coxa
            T = t[f]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; d = x if f == "west" else w - 1 - x; T[dourado(T[..., :3].astype(float)), :3] = PELE[4]
            for a, b, n in ((4, 1, 2), (4, 2, 3), (4, 3, 3), (4, 4, 4), (3, 4, 2), (5, 4, 2), (2, 5, 2), (3, 5, 4), (4, 5, 5), (5, 5, 4), (6, 5, 2), (3, 6, 3), (4, 6, 4), (5, 6, 3), (4, 7, 3), (4, 8, 3), (4, 10, 2), (4, 11, 3), (0, 13, 3), (1, 13, 2), (0, 14, 4), (1, 14, 4), (2, 14, 3), (3, 14, 2)): T[b, a if f == "west" else w - 1 - a, :3] = OURO[n]
    if nome == "perna": T = t["north"]; T[..., :3] = PELE[4]; T[::3, :, :3] = PELE[3]; T[-2:, :, :3] = PELE[2]; T[0, :, :3] = OURO[5]; T[1, 1:-1, :3] = OURO[3]; t["up"][..., :3] = OURO[4]
    if nome == "canela": desenho(t["north"], ("PP", "PP", "PP", "Pl", "Pm", "Po", "Po", "Pm", "lP", "PP", "Pq"), M)
    if nome == "umero":
        T = t["west"]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; T[..., :3] = PELE[np.where((x // 2 + y // 3) % 3 == 0, 5, 6)]; T[y < 4, :3] = OURO[np.where((x + y) % 3 == 0, 4, 5)[y < 4]]; m = (x == 2) & (y < 12); T[m, :3] = OURO[4]
        T = t["north"]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; T[dourado(T[..., :3].astype(float)), :3] = PELE[3]; m = (y < 4) | ((np.abs(x - 2) == 0) & (y < 11)); T[m, :3] = OURO[np.where(y % 3 == 2, 2, 3)[m]]
    if nome == "ante":
        for f in ("north", "south", "west", "east"): T = t[f]; T[dourado(T[..., :3].astype(float)), :3] = PELE[3]
        T = t["east"]; T[:, -1, :3] = OURO[2]; T[2::4, -1, :3] = OURO[3]; t["west"][:3, :, :3] = PELE[5]
    if nome.startswith("falange"):
        fino = c["tipo"] == "vareta"; h = t["north"].shape[0]
        for f in ("north", "south", "west", "east"):
            T = t[f]; w = T.shape[1]; y, x = np.mgrid[0:h, 0:w]; T[..., :3] = PELE[np.where((x + y // 3) % 3 == 0, 5, 6)] if f == "west" else PELE[np.where((x + y // 2) % 4 == 0, 3, 4)]
            p = 1 + (not fino); pontas = (y < 1 + p) | (y >= h - 1 - p); 
            if nome != "falange4": T[pontas, :3] = OURO[np.where((x + y) % 3 == 0, 3, 5 if f == "west" else 3)[pontas]]
            if not fino and f == "north": T[:, 0, :3] = OURO[3]; T[1::4, 0, :3] = OURO[2]
            if not fino and f == "west": T[2:7, 0, :3] = OURO[6]; T[-6:-2, 0, :3] = OURO[6]
    if nome in ("dedo_meio", "dedo_dentro", "dedo_fora", "dedo_tras"):
        for f in FACES: t[f][..., :3] = PELE[5 if f == "up" else 4]
        t["north"][..., :3] = OURO[3]; t["north"][0, :, :3] = OURO[5]; t["up"][0:2, :, :3] = OURO[5]; t["west"][:, 0, :3] = OURO[3]; t["east"][:, -1, :3] = OURO[3]; t["west"][0, 1, :3] = t["east"][0, -2, :3] = OURO[4]
    if nome == "peito_pe": t["up"][..., :3] = PELE[5]; t["north"][..., :3] = PELE[4]
def espinha(T):
    """O dorso: escamas brancas com uma faixa mais escura no meio, onde nascem os espinhos."""
    h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; k = np.minimum(x, w - 1 - x); T[..., :3] = PELE[np.where((k + y) % 4 == 0, 4, np.where(k >= (w - 1) // 2, 4, 6))]
