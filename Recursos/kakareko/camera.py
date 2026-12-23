"""Câmera calibrada da imagem de referência e um desenhista simples (z-buffer), para comparar o modelo com ela sem abrir nada."""
import os
import numpy as np
from PIL import Image
from modelo import cubos, rot
from pintura import BASE, FACES, tamanho

# posição, guinada, inclinação, foco, centro (x, y) e razão altura/largura do pixel
P = (-135.895964, 44.765026, -98.9754, 0.8871, 0.275661, 3288.215657, 589.311741, 1251.998491, 0.924655)
L, A = 830, 1248
POS = np.array(P[:3]); FR = np.array([np.cos(P[4]) * np.sin(P[3]), -np.sin(P[4]), np.cos(P[4]) * np.cos(P[3])])
DI = np.cross(FR, [0, 1, 0]); DI /= np.linalg.norm(DI); CI = np.cross(DI, FR)
_x, _y = np.meshgrid(np.arange(L) + .5, np.arange(A) + .5)
RAIOS = FR * P[5] + (_x - P[6])[..., None] * DI - ((_y - P[7]) / P[8])[..., None] * CI


def mirar(guinada, altura=12.0, dist=170.0, foco=2600.0, alvo=(0, 31, 2)):
    """Troca a câmera por uma que gira em volta do modelo (graus; 0 = de frente), para olhar os lados que a imagem não mostra."""
    global P, POS, FR, DI, CI, RAIOS
    g, e = np.radians(guinada), np.radians(altura); FR = np.array([-np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)])
    POS = np.array(alvo) - FR * dist; DI = np.cross(FR, [0, 1, 0]); DI /= np.linalg.norm(DI); CI = np.cross(DI, FR); P = (*POS, 0, 0, foco, L / 2, A / 2, 1.0)
    RAIOS = FR * foco + (_x - L / 2)[..., None] * DI - (_y - A / 2)[..., None] * CI


def projeta(X):
    d = np.atleast_2d(X) - POS; z = d @ FR
    return np.stack([P[6] + P[5] * (d @ DI) / z, P[7] - P[8] * P[5] * (d @ CI) / z], 1)


def face_mundo(c, f):
    """Canto, vetor u inteiro, vetor v inteiro e normal da face no mundo."""
    o, u, v, n = (np.array(k, float) for k in BASE[f]); M = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2
    return c["c"] + M @ (o * m), M @ (u * m * 2), M @ (v * m * 2), M @ n


def tela(l, a):
    global L, A, _x, _y
    L, A = l, a; _x, _y = np.meshgrid(np.arange(L) + .5, np.arange(A) + .5)


def posar(p):
    """Os cubos na pose `p` de animacoes.py."""
    from animacoes import PIVO
    mundo = {o: p.mundo(o) for o in PIVO}; out = []
    for c in cubos: M, V = mundo[c["osso"]]; e = p.escala.get(c["osso"], 1); out.append(dict(c, c=V + M @ ((c["c"] - PIVO[c["osso"]]) * e), tam=c["tam"] * e, M=M @ rot(*c["rot"])))
    return out


def tracar(cubos=cubos):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece."""
    prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2))
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f)
            if not w or not h: continue
            o, U, V, n = face_mundo(c, f)
            if min(c["tam"]) > 0 and n @ (o - POS) >= 0: continue
            q = projeta(np.array([o, o + U, o + V, o + U + V])); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.ceil(q.max(0)).astype(int) + 1
            x1, y1 = min(x1, L), min(y1, A)
            if x1 <= x0 or y1 <= y0: continue
            R = RAIOS[y0:y1, x0:x1]; den = R @ n; den = np.where(np.abs(den) < 1e-9, 1e-9, den); t = ((o - POS) @ n) / den
            X = POS + R * t[..., None] - o; a, b = X @ U / (U @ U), X @ V / (V @ V)
            ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t > 0) & (t < prof[y0:y1, x0:x1])
            if c["mascara"]:
                m = np.array([[ch == "#" for ch in l] for l in c["mascara"]])
                if f == "east": m = m[:, ::-1]
                if c["lado"] == -1 and f == "north": m = m[:, ::-1]
                ok &= m[np.clip((b * h).astype(int), 0, h - 1), np.clip((a * w).astype(int), 0, w - 1)]
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([a, b], -1)[ok]
    return prof, dono, lado, uv


def desenha(texturas, traco):
    _, dono, lado, uv = traco; img = np.zeros((A, L, 4), np.uint8)
    for i in range(len(cubos)):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            T = texturas[i][f]; h, w = T.shape[:2]; q = uv[s]
            img[s] = T[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)]
    return img
