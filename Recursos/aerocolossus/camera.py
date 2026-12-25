"""
A câmera da imagem de referência e um desenhista simples (z-buffer), para comparar o modelo com ela sem abrir nada.

A imagem é uma só, em perspectiva. A câmera saiu das quinas das caixas do meio do corpo (que são simétricas) e dos pontos que aparecem nos
dois lados; o erro médio ficou perto de 1 pixel. A cauda da imagem está virada para a esquerda dele: CURVA é essa virada, usada só aqui.
"""
import os
import numpy as np
from modelo import cubos, malhas, rot, QC, CAUDA
from pintura import BASE, FACES, tamanho

L, A = 1439, 672
OLHO, FRENTE, FOCOREF = (-131.95, 54.74, -188.53), (.55604, -.08516, .82678), 2015.2
CURVA = ((7.4, -24.6), (-13.4, 3.2), (.6, -1.9), (5.1, -9.2), (.8, -9.5), (3.5, -3.7), (-.1, .1))      # quanto cada parte da cauda desce e vira


def tela(l, a):
    global L, A, _x, _y
    L, A = l, a; _x, _y = np.meshgrid(np.arange(L) + .5, np.arange(A) + .5)
tela(L, A)
def por(olho, frente, foco, cx, cy):
    global POS, FR, DI, CI, FOCO, CX, CY, RAIOS
    POS, FR, FOCO, CX, CY = np.array(olho, float), np.array(frente, float), foco, cx, cy
    DI = np.cross(FR, [0, 1, 0]); DI /= np.linalg.norm(DI); CI = np.cross(DI, FR); RAIOS = FR * FOCO + (_x - CX)[..., None] * DI - (_y - CY)[..., None] * CI
def direcao(g, e): g, e = np.radians([g, e]); return np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)])
def vista(): tela(1439, 672); por(OLHO, FRENTE, FOCOREF, 719.5, 336)
def virados():
    """Os cubos com a cauda virada como na imagem."""
    R, t, giro = np.eye(3), np.zeros(3), {}
    for i, (a, b) in enumerate(CURVA): p = QC[i].p(0, 0, -CAUDA[i][5] / 2 + .8); c = R @ p + t; R = R @ (QC[i].R @ rot(a, b, 0) @ QC[i].R.T); t = c - R @ p; giro[f"cauda{i + 1}"] = (R, t)
    return [dict(c, c=giro[c["osso"]][0] @ c["c"] + giro[c["osso"]][1], M=giro[c["osso"]][0] @ rot(*c["rot"])) if c["osso"] in giro else c for c in cubos]
def mirar(guinada, altura=12.0, dist=420.0, foco=2400.0, alvo=(0, 36, 0)): f = direcao(guinada, altura); por(np.array(alvo) - f * dist, f, foco, L / 2, A / 2)


def projeta(X):
    d = np.atleast_2d(X) - POS; z = d @ FR; return np.stack([CX + FOCO * (d @ DI) / z, CY - FOCO * (d @ CI) / z], 1)
def face_mundo(c, f):
    """Canto, vetor u inteiro, vetor v inteiro e normal da face no mundo."""
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2
    return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def posar(p):
    """Os cubos e as membranas na pose `p` de animacoes.py."""
    from animacoes import PIVO
    mundo = {o: p.mundo(o) for o in PIVO}
    return [dict(c, c=V + R @ (c["c"] - PIVO[c["osso"]]), M=R @ rot(*c["rot"])) for c in cubos for R, V in (mundo[c["osso"]],)], [m.vertices(lambda o, q: mundo[o][1] + mundo[o][0] @ (q - PIVO[o])) for m in malhas]


def tracar(cubos=cubos, peles=None, recorte=True):
    """Para cada pixel: qual cubo (as membranas vêm depois deles), qual face e que ponto (u, v de 0 a 1) aparece."""
    prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2))
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            o, U, V, n = face_mundo(c, f)
            if n @ (o - POS) >= 0: continue
            q = projeta(np.array([o, o + U, o + V, o + U + V])); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.ceil(q.max(0)).astype(int) + 1; x1, y1 = min(x1, L), min(y1, A)
            if x1 <= x0 or y1 <= y0: continue
            R = RAIOS[y0:y1, x0:x1]; den = R @ n; den = np.where(np.abs(den) < 1e-9, 1e-9, den); t = ((o - POS) @ n) / den; X = POS + R * t[..., None] - o; a, b = X @ U / (U @ U), X @ V / (V @ V)
            ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t > 0) & (t < prof[y0:y1, x0:x1])
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([a, b], -1)[ok]
    from pintura import membrana
    for i, (m, W) in enumerate(zip(malhas, peles or [m.vertices() for m in malhas])):
        T = membrana(m) if recorte else np.full((m.tex[1], m.tex[0], 4), 255); h, w = T.shape[:2]
        for j in range(m.lin):
            for k in range(m.col):
                P = [W[j, k], W[j, k + 1], W[j + 1, k + 1], W[j + 1, k]]; Q = [(k / m.col, j / m.lin), ((k + 1) / m.col, j / m.lin), ((k + 1) / m.col, (j + 1) / m.lin), (k / m.col, (j + 1) / m.lin)]
                for t3 in ((0, 1, 2), (0, 2, 3)):
                    a, b, c = (P[t] for t in t3); n = np.cross(b - a, c - a); N = n @ n
                    if N < 1e-9: continue
                    q = projeta(np.array([a, b, c])); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.ceil(q.max(0)).astype(int) + 1; x1, y1 = min(x1, L), min(y1, A)
                    if x1 <= x0 or y1 <= y0: continue
                    R = RAIOS[y0:y1, x0:x1]; den = R @ n; den = np.where(np.abs(den) < 1e-9, 1e-9, den); t = ((a - POS) @ n) / den; X = POS + R * t[..., None]
                    wb = np.cross(X - a, c - a) @ n / N; wc = np.cross(b - a, X - a) @ n / N; wa = 1 - wb - wc
                    U = np.stack([wa * Q[t3[0]][s] + wb * Q[t3[1]][s] + wc * Q[t3[2]][s] for s in (0, 1)], -1)
                    ok = (wa >= -1e-6) & (wb >= -1e-6) & (wc >= -1e-6) & (t > 0) & (t < prof[y0:y1, x0:x1]) & (T[np.clip((U[..., 1] * h).astype(int), 0, h - 1), np.clip((U[..., 0] * w).astype(int), 0, w - 1), 3] > 0)
                    prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = len(cubos) + i; lado[y0:y1, x0:x1][ok] = 0; uv[y0:y1, x0:x1][ok] = U[ok]
    return prof, dono, lado, uv
def desenha(texturas, traco, cubos=cubos, sombra=True):
    from pintura import luz, membrana
    _, dono, lado, uv = traco; img = np.zeros((A, L, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            T = texturas[i][f] if i < len(cubos) else membrana(malhas[i - len(cubos)]); h, w = T.shape[:2]; q = uv[s]; cor = T[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra: cor[:, :3] *= luz(face_mundo(cubos[i], f)[3]) if i < len(cubos) else .75
            img[s] = np.clip(cor, 0, 255)
    return img
