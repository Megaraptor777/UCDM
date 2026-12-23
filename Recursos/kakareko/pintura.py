"""
Kakareko: a pintura. Os texels que aparecem na imagem de referência saem dela (cada um é projetado pela câmera calibrada e vira a
mediana dos pixels que cobre); os escondidos vêm do lado espelhado ou de um degradê em degraus com os mesmos tons.
"""
import json, os
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
FACES = ("north", "south", "west", "east", "up", "down")
# canto 0 da textura, direção u, direção v e normal de cada face, em meias medidas da caixa
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)),
            west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]


TROCA = dict(west="east", east="west")
CARNE = [(74, 10, 12), (112, 16, 17), (150, 26, 24), (188, 40, 34), (214, 66, 54)]
DENTE = [(118, 116, 114), (146, 144, 141), (174, 172, 169), (203, 201, 198), (228, 227, 225)]


def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)


def amostrar(cubos, traco, imagem):
    """Cor de cada texel que aparece na imagem (nan nos outros), já juntando o que o lado direito mostra ao esquerdo."""
    _, dono, lado, uv = traco; ref = np.array(Image.open(imagem).convert("RGBA")).astype(float); H, W = dono.shape; saida = []
    for i, c in enumerate(cubos):
        faces = {}
        for k, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f); T = np.full((h, w, 3), np.nan) if w and h else None; faces[f] = T
            if T is None: continue
            s = (dono == i) & (lado == k) & (ref[..., 3] > 250)
            if not s.any(): continue
            q = uv[s] * (w, h); cel = np.floor(q).astype(int); d = np.abs(q - cel - .5).max(1); cor = ref[s][:, :3]
            for y in range(h):
                for x in range(w):
                    m = (cel[:, 0] == x) & (cel[:, 1] == y)
                    for folga in (.26, .36, .44):
                        n = m & (d < folga)
                        if n.sum() >= 6: T[y, x] = np.median(cor[n], 0); break
        saida.append(faces)
    for i, c in enumerate(cubos):       # o par direito vem logo depois do esquerdo
        if c["lado"] != 1: continue
        for f in FACES:
            a, b = saida[i][f], saida[i + 1][TROCA.get(f, f)]
            if a is not None: a[:] = np.where(np.isnan(a), b[:, ::-1], a)
    return saida


def niveis(amostras, cubos, n=16):
    """Os tons da pele: `n` degraus de claridade tirados da própria imagem, cada um com a cor média dele."""
    v = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] in ("pele", "lamina", "escuro") for T in a.values() if T is not None])
    v = v[~np.isnan(v[:, 0])]; v = v[(v.max(1) - v.min(1) < 22) & (lum(v) < 75)]; l = lum(v); cent = np.quantile(l, np.linspace(.002, .998, n))
    for _ in range(40): g = np.abs(l[:, None] - cent).argmin(1); cent = np.array([l[g == k].mean() if (g == k).any() else cent[k] for k in range(n)])
    # o cinza puxa de leve para o roxo; os desvios de cor da compressão da imagem ficam de fora
    tom = np.median(v / l[:, None], 0)
    return np.clip(np.round(np.sort(cent)[:, None] * tom), 0, 255).astype(np.uint8)


def degraus(w, h, base, n, claro=0):
    """Preenchimento das faces escondidas: placas em degraus, claras em cima e escuras embaixo, como nas faces que aparecem."""
    y, x = np.mgrid[0:h, 0:w]; d = (y + (x + 1) // 2) / max(1, h + w // 2 - 1); t = np.round(base + claro + 2.4 - 4.8 * np.floor(d * 5) / 4).astype(int)
    return np.clip(t, 0, n - 1)


def pintar(cubos, amostras):
    """Textura RGBA de cada face de cada cubo."""
    pele = niveis(amostras, cubos); n = len(pele); lp = lum(pele); media = int(np.abs(lp - np.median(lp)).argmin()); saida = []
    for i, c in enumerate(cubos):
        if c["lado"] == -1:
            e = saida[-1]; saida.append({f: (None if e[TROCA.get(f, f)] is None else e[TROCA.get(f, f)][:, ::-1]) for f in FACES}); continue
        a, tex = amostras[i], {}
        meio = c["lado"] == 0
        for f in FACES:
            T = a[f]
            if T is None: tex[f] = None; continue
            T = T.copy(); esp = a[TROCA.get(f, f)] if meio else None
            if esp is not None and c["rot"][1] == c["rot"][2] == 0: T = np.where(np.isnan(T), esp[:, ::-1], T)
            tex[f] = T
        pronto = {}
        for f in FACES:
            T = tex[f]
            if T is None: pronto[f] = None; continue
            h, w = T.shape[:2]; falta = np.isnan(T[..., 0]); tipo = c["tipo"]
            if tipo in ("olho", "carne", "dente"):
                pal = np.array(DENTE if tipo == "dente" else CARNE, float)
                if tipo == "olho": pronto[f] = pintar_olho(f, T); continue
                if tipo == "carne": pronto[f] = pintar_carne(f, w, h, T, pele); continue
                I = np.where(falta, 2, np.abs(lum(np.nan_to_num(T))[..., None] - lum(pal)).argmin(-1)); img = pal[I]
            else:
                G = np.where(falta, -1, np.abs(lum(np.nan_to_num(T))[..., None] - lp).argmin(-1))
                longe = falta.all() or falta.mean() > .8
                if longe:
                    viz = [tex[g] for g in (("north", "west") if f in ("up", "down", "south") else ("west", "north", "south")) if tex[g] is not None and not np.isnan(tex[g]).all()]
                    base = np.mean([np.nanmean(np.abs(lum(np.nan_to_num(v))[..., None] - lp).argmin(-1)[~np.isnan(v[..., 0])]) for v in viz]) if viz else media
                    D = degraus(w, h, base, n, dict(up=2, down=-2, south=1).get(f, 0) + (-3 if tipo == "escuro" else 0)); G = np.where(falta, D, G)
                else:
                    ys, xs = np.nonzero(~falta)
                    for y, x in zip(*np.nonzero(falta)): 
                        dist = np.abs(ys - y) * 1.01 + np.abs(xs - x); k = dist.argmin(); G[y, x] = G[ys[k], xs[k]]
                        # longe do que a imagem mostra, repetir o vizinho viraria uma placa lisa
                        if dist[k] > 2.5: G[y, x] = degraus(w, h, G[ys, xs].mean(), n)[y, x]
                img = pele[G].astype(float)
                verm = ~falta & (np.nan_to_num(T[..., 0]) - np.nan_to_num(T[..., 1]) > 45)       # o vermelho do olho escorre para a testa
                img[verm] = [CARNE[int(np.abs(lum(T[y, x]) - lum(CARNE)).argmin())] for y, x in zip(*np.nonzero(verm))] if verm.any() else img[verm]
            alfa = np.full((h, w, 1), 255.0)
            if c["mascara"]:
                m = np.array([[ch == "#" for ch in l] for l in c["mascara"]]); alfa = (m[:, ::-1] if f in ("east", "south") else m)[..., None] * 255.0
            pronto[f] = np.concatenate([img, alfa], -1).round().astype(np.uint8)
        saida.append(pronto)
    return saida, pele


def pintar_olho(f, T):
    h, w = T.shape[:2]; falta = np.isnan(T[..., 0])
    if falta.mean() > .5:
        t = [(196, 32, 30), (214, 52, 46), (226, 96, 90), (238, 146, 140)]; I = np.ones((h, w), int); I[0, 1:w - 1] = 2; I[h // 2, w // 2] = 3; I[h - 1] = 0
        if f == "up": I[:] = 1; I[1:h - 1, 1:w - 1] = 2; I[0, 0] = I[-1, -1] = 0
        if f == "down": I[:] = 0
        T = np.array(t, float)[I]
    return np.concatenate([np.nan_to_num(T, nan=170.0), np.full((h, w, 1), 255.0)], -1).round().astype(np.uint8)


def pintar_carne(f, w, h, T, pele):
    """Carne acesa entre as costelas: o que a imagem mostra, e no resto veios claros em fundo escuro."""
    y, x = np.mgrid[0:h, 0:w]; I = ((x + y // 2) % 4 < 2).astype(int) + ((x + 2 * y) % 5 == 0) * 2 + (y % 3 == 1)
    if f == "north" and w > 6: I[:, w // 2 - 1:w // 2 + 2] = 0; I[:, 0] = I[:, w - 1] = 0
    if f in ("up", "down", "south"): I = np.maximum(I - 1, 0)
    img = np.array(CARNE)[np.clip(I, 0, 4)].astype(float); vale = ~np.isnan(T[..., 0])
    for j, i in zip(*np.nonzero(vale)):
        c = T[j, i]; img[j, i] = CARNE[int(np.abs(lum(CARNE) - lum(c)).argmin())] if c[0] - c[1] > 25 else (52, 9, 12)
    return np.concatenate([img, np.full((h, w, 1), 255)], -1).astype(np.uint8)
