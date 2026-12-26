"""
A pintura do Sukito. Roupa, tampa e braços são lidos no ponto da imagem onde cada texel aparece e levados para paletas curtas; o que a imagem não mostra
continua as bordas vizinhas. O rosto, o rótulo, a rodela, o canudo e o vidro são desenhados texel por texel, e o lado direito é o espelho do esquerdo.
"""
import os
import numpy as np
from PIL import Image
from modelo import AQUI, CHAO, FACES, PIXEL, RODELA, TEXEL, VISTAS, Modelo, normal, ponto, projeta, quina, rot
TROCA = dict(west="east", east="west"); OPOSTA = dict(north="south", south="north", west="east", east="west")
P = lambda *cs: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in cs], float)
CALCA = P("1b1c38", "22243f", "272a4c", "2d3158", "343a63", "3b4470"); COURO = P("1c0f04", "2a1706", "391e0a", "4a2911"); CINTO = P("2c1a0c", "3a2413", "4a3020"); PLASTICO = P("a9b6b7", "b8c3c2", "c9cfca", "d5d3c9", "dedcd6", "e6e4df")
PANO = P("cdbcae", "d9cdc0", "dcd8cb", "e3dfd4", "ebe7dd"); PELE = P("c3a390", "d3b6a2", "dec4b0", "e8d3c1"); SUCO = P("d95a12", "e06716", "e57718", "e88719", "e79a24", "ecad48", "f2cc84"); ESPUMA = (238, 200, 124)
CASCA = P("cf6a14", "dd7a1a"); GOMO = P("e27a16", "e88e1d", "eca02c"); BRANCO = (244, 218, 158); VERMELHO = P("a8151c", "d02027"); LISTRA = P("b9b8b8", "dedddc"); PRETO = (8, 6, 8); BOCA = P("2e0c04", "571d08", "7c2e0a")
PALETA = dict(quadril=CALCA, perna=CALCA, sapato=COURO, bico=COURO, cinto=CINTO, aba=PLASTICO, disco=PLASTICO, manga=PANO, antebraco=PANO, punho=PANO, mao=PELE)
ROTULO = """
............D...
...........CCD..
..........COOCD.
.........COODCD.
........CCCCCCD.
.......CCCOODCD.
......COCOCDDCD.
.....CDOCOOCCD..
.....CDDCDDCD...
.....DCCCCCD....
......DDDDD.....
"""          # do topo (y = 34,6) para baixo; a primeira coluna é a coluna 1 do texel do copo


def tamanho(tex, f): w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def base(c): return c["nome"][:-2] if c["lado"] else c["nome"]
def tapado(pecas, i, Q, d):
    """Se outra peça fica na frente de cada ponto, para quem olha do lado d. As malhas contam pela caixa em volta delas, um pouco menor."""
    t = np.zeros(len(Q), bool)
    for j, c in enumerate(pecas):
        if j == i or c["nome"].startswith(("palpebra", "suco")): continue
        R = rot(*(c["rot"] or (0, 0, 0))); m = c["tam"] / 2 * (1 if c["rot"] else .9); a = (Q - c["c"]) @ R; b = d @ R; b = np.where(np.abs(b) < 1e-9, 1e-9, b); t0, t1 = (-m - a) / b, (m - a) / b; t |= np.maximum(np.minimum(t0, t1).max(1), .02) < np.maximum(t0, t1).min(1)
    return t
def amostra(m, i, ref):
    """Cor de cada texel na vista que mostra a face mais de frente; nan onde nada a mostra."""
    c = m.pecas[i]; out = {}; g = (np.arange(5) + .5) / 5; G = np.array([(a, b) for b in g for a in g])
    olho = dict(frente=(0, 0, -1), tras=(0, 0, 1), esq=(-1, 0, 0), dir=(1, 0, 0))
    for f in FACES:
        w, h = tamanho(c["tex"], f); T = np.full((h, w, 3), np.nan); out[f] = T; Q = quina(c, f); n = normal(Q); v, d = max(olho.items(), key=lambda k: n @ np.array(k[1], float)); d = np.array(d, float)
        if n @ d < .5: continue
        for y in range(h):
            for x in range(w):
                q = ponto(Q, (x + .2 + .6 * G[:, 0]) / w, (y + .2 + .6 * G[:, 1]) / h); q = q[~tapado(m.pecas, i, q, d)]
                if len(q) < 10: continue
                k = np.floor(projeta(v, q)).astype(int); k = ref[k[:, 1], k[:, 0]]
                if (k.min(1) < 244).mean() > .7: T[y, x] = np.median(k, 0)
    return out
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def degraus(F, pal):
    """Cada face vira degraus da paleta, sem a luz que a imagem põe em cada lado: compara com a mediana da própria face."""
    alvo = lum(pal); out = {}
    for f, T in F.items():
        v = ~np.isnan(T[..., 0]); S = np.full(T.shape[:2], np.nan); out[f] = S
        if v.sum() < 3: continue
        L = lum(np.nan_to_num(T)); k = np.median(alvo) / max(8.0, np.median(L[v])); S[v] = np.abs(L[v][:, None] * k - alvo).argmin(1)
    return out
def completa(S):
    lados = ("north", "south", "west", "east")
    for f in lados:
        v = np.isnan(S[f]); O = S[OPOSTA[f]]
        if v.mean() > .3 and np.isnan(O).mean() < v.mean(): S[f][v] = O[:, ::-1][v]
    tem = [f for f in lados if (~np.isnan(S[f])).any()]
    for f in lados:
        if f not in tem: G = S[tem[0]]; S[f][:] = G[:, np.arange(S[f].shape[1]) * G.shape[1] // S[f].shape[1]]
        T = S[f]; ys, xs = np.nonzero(~np.isnan(T))
        for y, x in zip(*np.nonzero(np.isnan(T))): k = (np.abs(ys - y) * 4 + np.abs(xs - x)).argmin(); T[y, x] = T[ys[k], xs[k]]
    for f, l in (("up", 0), ("down", -1)): S[f][:] = np.median(np.concatenate([S[g][l] for g in lados]))
    return {f: np.round(T).astype(int) for f, T in S.items()}
def cor(S, pal): return {f: np.concatenate([pal[np.clip(k, 0, len(pal) - 1)], np.full((*k.shape, 1), 255.0)], -1).astype(np.uint8) for f, k in S.items()}
def liso(c, rgb): return {f: np.tile(np.array((*rgb, 255), np.uint8), (*tamanho(c["tex"], f)[::-1], 1)) for f in FACES}


def rodela(p):
    """A cor da rodela num ponto dela: casca, a parte branca e os gomos."""
    i, j = (np.floor(np.abs(p - RODELA)[:2] / TEXEL + .5)).astype(int); a, b = max(i, j), min(i, j)
    if a >= 8 or a + b >= 11: return CASCA[1]
    if a == 7 and b <= 3 or (a, b) in ((6, 4), (5, 5)) or a + b >= 10: return BRANCO
    if b == 0 or a == b: return BRANCO
    return GOMO[2 if (a, b) in ((3, 1), (4, 2)) else 0 if a >= 5 else 1]
def vidro(c, f):
    """Quase invisível no meio; as quinas, duas colunas de plástico claro."""
    w, h = tamanho(c["tex"], f); T = np.zeros((h, w, 4)); n = c["nome"]; T[:] = (255, 250, 240, 14)
    if f in ("up", "down"):          # só o degrau de baixo, em volta
        T[:] = 0
        if f == "down": T[:2] = T[-2:] = (224, 214, 200, 150); T[:, :2] = T[:, -2:] = (224, 214, 200, 150)
        return T.astype(np.uint8)
    T[:, 1] = T[:, -2] = (238, 220, 198, 104); T[:, 0] = T[:, -1] = (224, 222, 214, 214); T[-1, 0] = T[-1, -1] = (226, 210, 192, 220); T[-1, 1:-1] = (236, 214, 188, 60)
    if n == "vidro_cima":
        T[0, 1:-1] = (150, 164, 168, 120); T[1:3, 2:-2] = (208, 222, 228, 70); T[-3:, 0] = T[-3:, -1] = (226, 210, 192, 220)
        for y, x in ((3, 3), (3, 4), (4, 3)): T[y, x if f != "north" else x] = (255, 246, 220, 96)
    return T.astype(np.uint8)
def rosto(T, n):
    """Olhos, boca e rótulo, impressos no vidro da frente (a coluna 0 é a da direita dele)."""
    o = lambda c: (*map(int, c), 255); H = T.shape[0]
    if n == "vidro_cima":
        T[4:8, 6:8] = T[4:8, 16:18] = o((226, 226, 226)); T[4, 6:8] = T[4, 16:18] = o((204, 208, 214)); T[4:8, 8:10] = T[4:8, 14:16] = o(PRETO)
        T[H - 2:, 6:8] = T[H - 2:, 16:18] = o(BOCA[0]); T[H - 1, 6] = T[H - 1, 17] = o(BOCA[1])
    if n == "vidro_meio":
        T[0, 6:14] = o(PRETO); T[1, 7:13] = o(PRETO); T[1, 6] = T[1, 13] = T[2, 7] = T[2, 12] = o(BOCA[1]); T[2, 8] = T[2, 11] = o(BOCA[0]); T[2, 9:11] = o(BOCA[1]); T[3, 8:12] = o(BOCA[2])
        T[4:7, 4:7] = (240, 206, 132, 150); T[4, 4:6] = T[5, 4] = (248, 226, 176, 200)
        for y, l in enumerate(ROTULO.strip("\n").splitlines()):
            for x, k in enumerate(l):
                if k != ".": T[4 + y, 1 + x] = o(dict(C=(236, 206, 138), D=SUCO[0], O=SUCO[4])[k])
def suco(c, f):
    """Do laranja claro em cima ao forte embaixo, com as bordas mais fortes e algumas bolhas; a espuma da superfície é do jogo."""
    w, h = tamanho(c["tex"], f); y0 = dict(suco_baixo=26, suco_meio=10, suco_cima=0)[c["nome"]]; S = np.zeros((h, w), int)
    if f in ("up", "down"): T = np.zeros((h, w, 4), np.uint8); T[:] = (*ESPUMA, 255) if f == "up" else (*map(int, SUCO[0]), 255); return T
    for y in range(h):
        a = y + y0; S[y] = 4 if a < 3 else 3 if a < 16 else 2 if a < 22 else 1 if a < 28 else 0; b = 0 if a < 4 else 1 if a < 18 else 2
        if b: S[y, 0] = S[y, -1] = max(0, S[y, 1] - 2); S[y, 1] = S[y, -2] = max(0, S[y, 2] - 1)
        if b == 2 and w > 14: S[y, 2] = S[y, -3] = max(0, S[y, 3] - (a % 2))
    bolhas = dict(suco_cima=((2, 3, 2), (3, 14, 2), (7, 8, 2), (5, 5, 1), (6, 13, 1), (3, 9, 1)), suco_meio=((1, 3, 1), (1, 12, 1), (4, 4, 1), (8, 11, 1), (7, 3, 1), (12, 5, 1), (13, 9, 1)), suco_baixo=((1, 6, 1),))[c["nome"]]
    for y, x, t in bolhas:
        x = x * w // {"suco_cima": 19, "suco_meio": 16, "suco_baixo": 12}[c["nome"]]; x = x if f in ("south", "east") else w - t - x; S[y:y + t, x:x + t] = 5; S[y, x + t - 1] = 6 if t == 2 else 5
    return np.concatenate([SUCO[S], np.full((h, w, 1), 255.0)], -1).astype(np.uint8)
def canudo(c, f):
    w, h = tamanho(c["tex"], f); T = np.zeros((h, w, 4), np.uint8); T[..., 3] = 255; longo = c["nome"] == "canudo"
    if f in ("up", "down"):
        T[..., :3] = LISTRA[1]; T[1:-1, 1:-1, :3] = (112, 26, 30) if not longo and f == "up" else LISTRA[0]; return T
    for y in range(h):
        s = 13 - y - .5 if longo else 14.6 - y - .5          # distância até o furo da tampa, ou até a dobra
        v = (0 < s < 4 or 8 < s < 12 or -11.4 < s < -7.4 or s < -15) if longo else (2.1 < s < 5.6 or 9.2 < s < 12.8); T[y, :, :3] = (VERMELHO if v else LISTRA)[1]; T[y, 0, :3] = T[y, -1, :3] = (VERMELHO if v else LISTRA)[0]
    return T


def pintar(m):
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); nome = {c["nome"]: i for i, c in enumerate(m.pecas)}; saida = []
    for i, c in enumerate(m.pecas):
        n = base(c)
        if c["lado"] == 1: E = saida[nome[n + "_e"]]; saida.append({f: E[TROCA.get(f, f)][:, ::-1].copy() for f in FACES}); continue
        if n.startswith("vidro"):
            T = {f: vidro(c, f) for f in FACES}; rosto(T["north"], n)
        elif n.startswith("suco"): T = {f: suco(c, f) for f in FACES}
        elif n.startswith("canudo"): T = {f: canudo(c, f) for f in FACES}
        elif n.startswith(("rodela", "casca")):
            T = {}
            for f in FACES:
                w, h = tamanho(c["tex"], f); Q = quina(c, f); T[f] = np.full((h, w, 4), 255, np.uint8)
                for y in range(h):
                    for x in range(w): p = ponto(Q, (x + .5) / w, (y + .5) / h); T[f][y, x, :3] = CASCA[int((y + x) % 7 == 0 or f == "up")] if f in ("west", "east", "up", "down") or n.startswith("casca") else rodela(p)
        elif n == "palpebra": T = liso(c, SUCO[3]); T["north"][-1, :, :3] = SUCO[0]; T["north"][0, :, :3] = SUCO[4]
        else:
            S = completa(degraus(amostra(m, i, ref), PALETA[n]))
            if not c["lado"]:          # as duas metades iguais
                for f in ("north", "south"): w = S[f].shape[1]; S[f][:, w // 2:] = S[f][:, :(w + 1) // 2][:, ::-1][:, -(w - w // 2):]
                S["east"] = S["west"][:, ::-1].copy()
            T = retoca(n, cor(S, PALETA[n]), S)
        saida.append(T)
    return saida
def retoca(n, T, S):
    if n == "cinto":
        N = T["north"]; N[:, 6:10, :3] = (214, 158, 20); N[0, 7:9, :3] = (244, 214, 92); N[1, 6:10, :3] = (188, 128, 14); N[0, 6, :3] = N[0, 9, :3] = (226, 176, 36)
    if n == "aba": T["down"][..., :3] = PLASTICO[1]; T["down"][:2, :, :3] = T["down"][-2:, :, :3] = T["down"][:, :2, :3] = T["down"][:, -2:, :3] = PLASTICO[0]; T["up"][..., :3] = PLASTICO[4]; T["up"][0, :, :3] = T["up"][-1, :, :3] = T["up"][:, 0, :3] = T["up"][:, -1, :3] = PLASTICO[3]
    if n == "disco": T["up"][..., :3] = PLASTICO[4]; T["up"][0, :, :3] = T["up"][-1, :, :3] = T["up"][:, 0, :3] = T["up"][:, -1, :3] = PLASTICO[5]; T["up"][3:-3, 3:-3, :3] = PLASTICO[3]; T["up"][4:-4, 4:-4, :3] = PLASTICO[4]
    if n in ("sapato", "bico"): T["down"][..., :3] = COURO[0]; T["up"][..., :3] = COURO[2]
    if n == "sapato": T["down"][:, 0, :3] = T["down"][:, -1, :3] = T["down"][0, :, :3] = T["down"][-1, :, :3] = COURO[1]
    if n == "quadril": T["up"][..., :3] = CALCA[2]; T["down"][..., :3] = CALCA[1]
    if n == "mao":          # os quatro dedos fechados, embaixo e dos lados
        D = T["down"]; D[..., :3] = PELE[1]
        for y in (1, 4): D[y, 1:5, :3] = PELE[0]
        for f in ("west", "east"): F = T[f]; F[:, :, :3] = PELE[2]; F[1:, (1, 3), :3] = PELE[1]; F[0, :, :3] = PELE[3]
    if n == "punho": T["up"][..., :3] = PANO[3]; T["down"][..., :3] = PANO[0]
    return T
