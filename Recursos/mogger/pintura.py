"""
A pintura do Mogger: cada texel é lido no ponto da imagem onde ele aparece (sem a sombra do Blockbench e sem os degradês) e levado para uma paleta curta de
gelo. O rosto é copiado à mão, texel por texel. O que a imagem não mostra (topo e base da cabeça, embaixo, por dentro dos braços) continua as bordas vizinhas.
O lado direito é o espelho do esquerdo.
"""
import os
import numpy as np
from PIL import Image
from modelo import AQUI, Modelo, projeta, rot
FACES = ("north", "south", "west", "east", "up", "down")
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)), west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west"); OPOSTA = dict(north="south", south="north", west="east", east="west", up="down", down="up"); PARA = dict(frente=(0, 0, -1), tras=(0, 0, 1), lado=(-1, 0, 0))
# do gelo mais fundo ao branco da geada; olhos e boca
GELO = np.array([(50, 146, 194), (58, 164, 214), (70, 184, 230), (88, 212, 238), (116, 220, 240), (142, 224, 240), (170, 230, 242), (198, 236, 245), (222, 242, 248), (240, 249, 253)], float); PUPILA = (14, 38, 56); BOCA = (26, 60, 82)
def tamanho(tex, f): w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def face(c, f):
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2; return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def tapado(cubos, i, P, d):
    """Se outra caixa fica na frente de cada ponto, olhando na direção -d."""
    t = np.zeros(len(P), bool)
    for j, c in enumerate(cubos):
        if j == i: continue
        R = rot(*c["rot"]); a = (P - c["c"]) @ R; b = d @ R; b = np.where(np.abs(b) < 1e-9, 1e-9, b); t0, t1 = (-c["tam"] / 2 - a) / b, (c["tam"] / 2 - a) / b; t |= np.maximum(np.minimum(t0, t1).max(1), .02) < np.maximum(t0, t1).min(1)
    return t


def amostrar(m):
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.jpg")).convert("RGB")).astype(float); out = []; g = (np.arange(5) + .5) / 5; G = np.array([(a, b) for b in g for a in g])
    for i, c in enumerate(m.cubos):
        F = {}
        for f in FACES:
            w, h = tamanho(c["tex"], f); T = np.full((h, w, 3), np.nan); F[f] = T; o, a, b, n = face(c, f)
            for vista, d in sorted(PARA.items(), key=lambda k: -(n @ np.array(k[1], float))):
                d = np.array(d, float)
                if n @ d < .42: continue
                for y in range(h):
                    for x in range(w):
                        if not np.isnan(T[y, x, 0]): continue
                        P = o + a * ((x + .2 + .6 * G[:, :1]) / w) + b * ((y + .2 + .6 * G[:, 1:]) / h); P = P[~tapado(m.cubos, i, P, d)]
                        if len(P) < 9: continue
                        q = np.floor(projeta(vista, P)).astype(int); T[y, x] = np.median(ref[q[:, 1], q[:, 0]], 0) if (ref[q[:, 1], q[:, 0]].min(1) < 246).mean() > .6 else np.nan
        out.append(F)
    return out


def tom(T):
    """Cor da imagem -> degrau da paleta: pelo quanto há de branco nela, que a sombra não muda."""
    s = T.min(-1) / np.maximum(T.max(-1), 1); return np.interp(s, (.22, .30, .36, .42, .50, .60, .70, .79, .87, .94), range(10))
def completa(F, c):
    S = {f: np.where(np.isnan(T[..., 0]), np.nan, tom(np.nan_to_num(T))) for f, T in F.items()}
    for f in ("north", "south", "west", "east"):
        T, O = S[f], S[OPOSTA[f]]; v = np.isnan(T)
        if v.mean() > .5 and np.isnan(O).mean() < v.mean(): T[v] = O[:, ::-1][v]
    def fecha(T):
        ys, xs = np.nonzero(~np.isnan(T))
        for y, x in zip(*np.nonzero(np.isnan(T))): k = (np.abs(ys - y) * 1.5 + np.abs(xs - x)).argmin(); T[y, x] = T[ys[k], xs[k]]
    lados = ("north", "south", "west", "east"); tem = [f for f in lados if (~np.isnan(S[f])).any()]
    if not tem: return {f: np.full(T.shape, 3) for f, T in S.items()}
    for f in tem: fecha(S[f])
    for f in lados:
        if f not in tem: G = S[max(tem, key=lambda g: S[g].shape[1])]; h, w = S[f].shape; S[f][:] = G[:, (np.arange(w) * 2) % G.shape[1]]
    for f, y0 in (("up", 0), ("down", -1)):
        T = S[f]; h, w = T.shape
        for j in range(h):
            for i in range(w):
                if not np.isnan(T[j, i]): continue
                ds = dict(north=j if y0 == 0 else h - 1 - j, south=h - 1 - j if y0 == 0 else j, west=i, east=w - 1 - i); g = min(ds, key=lambda k: ds[k]); G = S[g]; u = dict(north=w - 1 - i, south=i, west=j if y0 == 0 else h - 1 - j, east=h - 1 - j if y0 == 0 else j)[g]; k = min(ds[g], G.shape[0] - 1); T[j, i] = G[k if y0 == 0 else G.shape[0] - 1 - k, min(u, G.shape[1] - 1)]
    return {f: np.round(T).astype(int) for f, T in S.items()}


def pintar(m):
    am = amostrar(m); nome = {c["nome"]: i for i, c in enumerate(m.cubos)}; saida = []
    for i, c in enumerate(m.cubos):
        if c["lado"] == 1: E = saida[nome[c["nome"][:-2] + "_e"]]; saida.append({f: E[TROCA.get(f, f)][:, ::-1].copy() for f in FACES}); continue
        S = completa(am[i], c)
        if not c["lado"]: S["east"] = S["west"][:, ::-1].copy()
        saida.append(retoca(c, S))
    return saida
def retoca(c, S):
    n = c["nome"][:-2] if c["lado"] else c["nome"]
    if n == "tronco": S["north"][:4, :3] = [[7, 7, 5], [4, 6, 4], [3, 8, 3], [3, 4, 2]]
    if n == "palpebra":          # a mesma pele do rosto, com o risco do olho fechado embaixo
        for f in FACES: S[f][:] = 3
        S["north"][0] = 4
    if n == "umero":
        for f in ("north", "south"): S[f][:] = np.array([[9, 8], [8, 7], [6, 7], [5, 6], [4, 3], [3, 2], [2, 2]])[:, ::-1 if f == "north" else 1]
        for f in ("west", "east"): S[f][:] = np.array([8, 7, 6, 5, 3, 2, 2])[:, None]
    if n.startswith("dentro"):          # a membrana: funda junto do osso, com a nervura clara e as pontas geladas
        for f in FACES:
            T = S[f]; h, w = T.shape
            for y in range(h):
                k = h - 1 - y if f not in ("up", "down") else 0; T[y] = {0: 7, 1: 5, 2: 3}.get(k, 2 + (y % 3 == 1)) if n == "dentro0" else {0: 5, 1: 4}.get(k, 2 + (y % 2)) if n != "dentro1" else T[y]
        if n == "dentro1":          # a coluna de fora é a nervura
            for f in ("north", "south"): h, w = S[f].shape; fora = (w - 1 if f == "north" else 0); S[f][:, fora] = np.array(([6, 7, 8, 7, 6, 7, 8] + [9, 9])[-h:]); S[f][:, w - 1 - fora] = np.array([2, 2, 3, 3, 4, 3, 5, 6, 8][-h:])
            S["west"][:] = np.array([6, 7, 8, 7, 6, 7, 8, 9, 9][-S["west"].shape[0]:])[:, None]; S["east"][:] = 5
    if n == "dedo":
        for f in ("north", "south", "west", "east"): S[f][:] = np.array([6, 7, 8, 9, 8])[:, None]
    T = {f: np.concatenate([GELO[np.clip(k, 0, 9)], np.full((*k.shape, 1), 255.0)], -1).astype(np.uint8) for f, k in S.items()}
    if n == "palpebra": T["north"][2, :, :3] = PUPILA
    if n == "cabeca":
        N = T["north"]
        for x in (3, 8): N[5:8, x, :3] = PUPILA; N[9, x, :3] = BOCA
        for x in (2, 9): N[5, x, :3] = GELO[7]; N[6:8, x, :3] = GELO[9]
        N[10, 4:8, :3] = PUPILA; N[11, 5:7, :3] = BOCA
    return T
if __name__ == "__main__":
    m = Modelo(); am = amostrar(m)
    for i, c in enumerate(m.cubos):
        if c["lado"] != 1:
            S = completa(am[i], c); print("##", c["nome"], c["tex"], {f: round(float(np.isnan(am[i][f][..., 0]).mean()), 2) for f in FACES})
            for f in ("north", "south", "west"): print(f, "/".join("".join("0123456789"[max(0, min(9, k))] for k in l) for l in S[f]))
