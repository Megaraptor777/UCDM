"""
A câmera da imagem de referência (três quartos, do lado esquerdo) e um desenhista simples (z-buffer), para comparar o modelo com ela sem abrir
nada. Ela saiu das quinas das caixas do meio do corpo e dos pés dos dois lados; o erro médio ficou perto de 1 pixel numa imagem de 2000.
"""
import numpy as np
from modelo import cubos, rot
from pintura import BASE, FACES

L, A = 2000, 1492
YAW, PIT, FOCOREF, CXR, CYR, DIST = 1.05620274, .16073364, 2953.30492, 1000.78843, 925.3484, 145.310315
CENTRO = np.array([0, 45 - 23.5, -14.0])       # para onde ela aponta, já com o chão em y = 0


def tela(l, a):
    global L, A, _x, _y
    L, A = l, a; _x, _y = np.meshgrid(np.arange(L) + .5, np.arange(A) + .5)
tela(L, A)
def por(olho, frente, foco, cx, cy):
    global POS, FR, DI, CI, FOCO, CX, CY, RAIOS
    POS, FR, FOCO, CX, CY = np.array(olho, float), np.array(frente, float), foco, cx, cy
    DI = np.cross(FR, [0, 1, 0]); DI /= np.linalg.norm(DI); CI = np.cross(DI, FR); RAIOS = FR * FOCO + (_x - CX)[..., None] * DI - (_y - CY)[..., None] * CI
def direcao(g, e): g, e = np.radians([g, e]); return np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)])
def imagem(esc=1): tela(int(2000 * esc), int(1492 * esc)); f = np.array([np.sin(YAW) * np.cos(PIT), -np.sin(PIT), np.cos(YAW) * np.cos(PIT)]); por(CENTRO - f * DIST, f, FOCOREF * esc, CXR * esc, CYR * esc)
def mirar(guinada, altura=12.0, dist=420.0, foco=2400.0, alvo=(0, 30, -5)): f = direcao(guinada, altura); por(np.array(alvo) - f * dist, f, foco, L / 2, A / 2)


def projeta(X):
    d = np.atleast_2d(X) - POS; z = d @ FR; return np.stack([CX + FOCO * (d @ DI) / z, CY - FOCO * (d @ CI) / z], 1)
def face_mundo(c, f):
    """Canto, vetor u inteiro, vetor v inteiro e normal da face no mundo."""
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2
    return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def posar(p):
    """Os cubos na pose `p` de animacoes.py."""
    from animacoes import PIVO
    mundo = {o: p.mundo(o) for o in PIVO}; S = {o: p.tamanho(o) for o in PIVO}
    return [dict(c, c=V + R @ (S[c["osso"]] * (c["c"] - PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * S[c["osso"]]) for c in cubos for R, V in (mundo[c["osso"]],)]


FURADO = ("vela", "coroa")
def tracar(cubos=cubos, texturas=None):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece. Com `texturas`, o recorte da vela e da coroa é furado."""
    prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2))
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            if texturas is not None and texturas[i][f] is None: continue
            o, U, V, n = face_mundo(c, f)
            if n @ (o - POS) >= 0: continue
            q = projeta(np.array([o, o + U, o + V, o + U + V])); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.ceil(q.max(0)).astype(int) + 1; x1, y1 = min(x1, L), min(y1, A)
            if x1 <= x0 or y1 <= y0 or min(U @ U, V @ V) < 1e-9: continue
            R = RAIOS[y0:y1, x0:x1]; den = R @ n; den = np.where(np.abs(den) < 1e-9, 1e-9, den); t = ((o - POS) @ n) / den; X = POS + R * t[..., None] - o; a, b = X @ U / (U @ U), X @ V / (V @ V)
            ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t > 0) & (t < prof[y0:y1, x0:x1])
            if texturas is not None and c["tipo"] in FURADO: T = texturas[i][f]; h, w = T.shape[:2]; ok &= T[np.clip((b * h).astype(int), 0, h - 1), np.clip((a * w).astype(int), 0, w - 1), 3] > 0
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([a, b], -1)[ok]
    return prof, dono, lado, uv
def desenha(texturas, traco, cubos=cubos, sombra=True):
    from pintura import luz
    _, dono, lado, uv = traco; img = np.zeros((A, L, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            T = texturas[i][f]; h, w = T.shape[:2]; q = uv[s]; cor = T[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra: cor[:, :3] *= luz(face_mundo(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img
