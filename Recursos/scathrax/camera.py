"""As câmeras das quatro vistas da imagem de referência (sem perspectiva) e um desenhista simples (z-buffer) para comparar o modelo com ela sem abrir nada."""
import numpy as np
from modelo import cubos, rot, S, MEIO, CHAO, LZ0, COSTAS, LZ1
from pintura import BASE, FACES

VISTAS = dict(frente=((-1, 0, 0), (0, 0, 1), MEIO, (0, 440)), esquerda=((0, 0, 1), (1, 0, 0), LZ0, (450, 760)), costas=((1, 0, 0), (0, 0, -1), COSTAS, (762, 1245)), direita=((0, 0, -1), (-1, 0, 0), LZ1, (1240, 1540)))
class Camera:
    """Projeção reta: `di` é a direita da tela, `fr` para onde ela olha, `cx`, `cy` onde cai a origem do modelo e `esc` pixels por unidade."""
    def __init__(self, di, fr, cx, cy, esc, L, A): self.di, self.fr = np.array(di, float), np.array(fr, float); self.ci = np.cross(self.di, self.fr); self.cx, self.cy, self.esc, self.L, self.A = cx, cy, esc, L, A
    def projeta(self, X): X = np.atleast_2d(X); return np.stack([self.cx + self.esc * (X @ self.di), self.cy - self.esc * (X @ self.ci)], 1)
def da_imagem(v): di, fr, cx, _ = VISTAS[v]; return Camera(di, fr, cx, CHAO, S, 2000, 1125)
def girada(guinada, altura, L, A, esc, alvo=(0, 60, 0)):
    """guinada 0 = de frente; positiva mostra o lado esquerdo dele."""
    g, e = np.radians([guinada, altura]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); di /= np.linalg.norm(di); c = Camera(di, fr, 0, 0, esc, L, A); p = c.projeta(alvo)[0]; c.cx, c.cy = L / 2 - p[0], A / 2 - p[1]; return c


def face_mundo(c, f):
    """Canto, vetor u inteiro, vetor v inteiro e normal da face no mundo."""
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2
    return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def posar(p):
    """Os cubos na pose `p` de animacoes.py."""
    from animacoes import PIVO
    mundo = {o: p.mundo(o) for o in PIVO}; T = {o: p.tamanho(o) for o in PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in cubos for R, V in (mundo[c["osso"]],)]


FURADO = ("membrana", "pano")
def tracar(cam, cubos=cubos, texturas=None):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece. Com `texturas`, membranas e panos são furados."""
    L, A = cam.L, cam.A; prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2))
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            if c["tipo"] in FURADO and f not in ("north", "south"): continue
            o, U, V, n = face_mundo(c, f)
            if n @ cam.fr >= -1e-6: continue
            q = cam.projeta(np.array([o, o + U, o + V, o + U + V])); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.ceil(q.max(0)).astype(int) + 1; x1, y1 = min(x1, L), min(y1, A)
            if x1 <= x0 or y1 <= y0: continue
            M = np.stack([q[1] - q[0], q[2] - q[0]], 1); det = M[0, 0] * M[1, 1] - M[0, 1] * M[1, 0]
            if abs(det) < 1e-6: continue
            X, Y = np.meshgrid(np.arange(x0, x1) + .5 - q[0][0], np.arange(y0, y1) + .5 - q[0][1]); a = (X * M[1, 1] - Y * M[0, 1]) / det; b = (Y * M[0, 0] - X * M[1, 0]) / det; t = (o @ cam.fr) + a * (U @ cam.fr) + b * (V @ cam.fr)
            ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t < prof[y0:y1, x0:x1])
            if texturas is not None and c["tipo"] in FURADO: T = texturas[i][f]; h, w = T.shape[:2]; ok &= T[np.clip((b * h).astype(int), 0, h - 1), np.clip((a * w).astype(int), 0, w - 1), 3] > 0
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([a, b], -1)[ok]
    return prof, dono, lado, uv
def desenha(texturas, traco, cubos=cubos, sombra=True):
    from pintura import luz
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            T = texturas[i][f]; h, w = T.shape[:2]; q = uv[s]; cor = T[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra: cor[:, :3] *= luz(face_mundo(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img
