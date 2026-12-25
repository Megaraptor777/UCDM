"""
As quatro câmeras da imagem de referência (frente, lado, costas e três quartos) e um desenhista simples (z-buffer), para comparar o modelo com
ela sem abrir nada. Elas saíram das quinas das caixas que aparecem em mais de uma vista, com o corpo simétrico; o erro médio ficou perto de 2
pixels. A cauda da imagem está virada para a direita dele: CURVA é essa virada, usada só aqui.
"""
import numpy as np
from modelo import cubos, rot, QC, CAUDA, CAMERAS, camera_de, FOCO as FOCOREF
from pintura import BASE, FACES

L, A = 1344, 756
CURVA = (0, 7, 18, 33, 45, 55, 67, 72)      # quanto cada parte da cauda está virada
RECORTE = dict(F=(10, 100, 355, 660), L=(315, 105, 760, 695), C=(670, 105, 1080, 700), T=(970, 95, 1344, 670))


def tela(l, a):
    global L, A, _x, _y
    L, A = l, a; _x, _y = np.meshgrid(np.arange(L) + .5, np.arange(A) + .5)
tela(L, A)
def por(olho, frente, foco, cx, cy):
    global POS, FR, DI, CI, FOCO, CX, CY, RAIOS
    POS, FR, FOCO, CX, CY = np.array(olho, float), np.array(frente, float), foco, cx, cy
    DI = np.cross(FR, [0, 1, 0]); DI /= np.linalg.norm(DI); CI = np.cross(DI, FR); RAIOS = FR * FOCO + (_x - CX)[..., None] * DI - (_y - CY)[..., None] * CI
def direcao(g, e): g, e = np.radians([g, e]); return np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)])
def vista(v): c, cx = CAMERAS[v]; o, fr, _, _ = camera_de(*c); tela(1344, 756); por(o, fr, FOCOREF, cx, 378)
def virados():
    """Os cubos com a cauda virada como na imagem."""
    giro, P = {}, None
    for i in range(8):
        n, a = (CAUDA[i][0], CAUDA[i][1]) if i < 7 else (0, -19); R0 = rot(a, 0, 0); p0 = (QC[i].p(0, 0, -n / 2) if i < 7 else QC[6].p(0, 0, CAUDA[6][0] / 2)); P = p0 if P is None else P
        R = rot(a, CURVA[i], 0) @ R0.T; giro[f"cauda{i + 1}" if i < 7 else "ponta"] = (R, P - R @ p0)
        if i < 6: giro[f"serra{i + 1}"] = giro[f"cauda{i + 1}"]
        P = P + rot(a, CURVA[i], 0) @ np.array([0, 0, n])
    return [dict(c, c=giro[c["osso"]][0] @ c["c"] + giro[c["osso"]][1], M=giro[c["osso"]][0] @ rot(*c["rot"])) if c["osso"] in giro else c for c in cubos]
def mirar(guinada, altura=12.0, dist=420.0, foco=2400.0, alvo=(0, 42, 6)): f = direcao(guinada, altura); por(np.array(alvo) - f * dist, f, foco, L / 2, A / 2)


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


def tracar(cubos=cubos, texturas=None):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece. Com `texturas`, o recorte das pétalas e dos cipós é furado."""
    prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2))
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            o, U, V, n = face_mundo(c, f)
            if n @ (o - POS) >= 0: continue
            q = projeta(np.array([o, o + U, o + V, o + U + V])); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.ceil(q.max(0)).astype(int) + 1; x1, y1 = min(x1, L), min(y1, A)
            if x1 <= x0 or y1 <= y0 or min(U @ U, V @ V) < 1e-9: continue
            R = RAIOS[y0:y1, x0:x1]; den = R @ n; den = np.where(np.abs(den) < 1e-9, 1e-9, den); t = ((o - POS) @ n) / den; X = POS + R * t[..., None] - o; a, b = X @ U / (U @ U), X @ V / (V @ V)
            ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t > 0) & (t < prof[y0:y1, x0:x1])
            if texturas is not None and c["tipo"] in ("petala", "cipo"): T = texturas[i][f]; h, w = T.shape[:2]; ok &= T[np.clip((b * h).astype(int), 0, h - 1), np.clip((a * w).astype(int), 0, w - 1), 3] > 0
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
