"""
Lê os desenhos da imagem de referência, quadradinho por quadradinho, na vista de perfil (o lado direito dele) e nas de frente, do alto e por baixo: cada face do modelo
tem o seu lugar na folha, ajustado pelo contraste das linhas da grade. Cada quadradinho vira a letra da paleta mais próxima (ver pintura.py) e tudo vai para telas_ref.json.
python extrair.py [folha.png] [medir]
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import gaussian_filter, map_coordinates
import pintura
from modelo import AQUI, U, Modelo
IMG = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"), float)
CZ = gaussian_filter(IMG, (.6, .6, 0)); GX, GY = np.zeros(IMG.shape[:2]), np.zeros(IMG.shape[:2]); GX[:, 1:-1] = np.abs(CZ[:, 2:] - CZ[:, :-2]).sum(2); GY[1:-1] = np.abs(CZ[2:] - CZ[:-2]).sum(2); G = np.minimum(GX + GY, 60)
def pega(A, P): return map_coordinates(A, [P[..., 1] - .5, P[..., 0] - .5], order=1, mode="nearest")
def malha(o, a, b, u, v): return o + u[..., None] * a + v[..., None] * b
def nota(o, a, b, w, h, livre=None):
    t = 0; n = 6
    for p, q, tr in ((w, h, 0), (h, w, 1)):
        if p < 2: continue
        for i, s in ((np.arange(1, p) / p, 1), ((np.arange(p) + .5) / p, -1)): j = (np.arange(q * n) + .5) / (q * n); I, J = np.meshgrid(i, j); P = malha(o, a, b, *((J, I) if tr else (I, J))); g = pega(G, P); t += s * (np.nanmean(np.where(livre(P), g, np.nan)) if livre else g.mean())
    return t
def ajusta(o, a, b, w, h, folga=2.5, livre=None):
    """Pequenos deslocamentos e esticões que melhor assentam a grade."""
    m = (nota(o, a, b, w, h, livre), o, a, b); r = np.random.RandomState(7); ua, ub = a / np.linalg.norm(a), b / np.linalg.norm(b)
    for k in range(260):
        s = folga * (.95 ** (k / 8)); d = r.uniform(-s, s, 4); o2 = m[1] + ua * d[0] + ub * d[1]; a2, b2 = m[2] + ua * d[2], m[3] + ub * d[3]
        if abs((o2 - o) @ ua) > folga or abs((o2 - o) @ ub) > folga or abs((a2 - a) @ ua) > folga or abs((b2 - b) @ ub) > folga: continue
        n = nota(o2, a2, b2, w, h, livre)
        if n > m[0]: m = (n, o2, a2, b2)
    return m
def ler(o, a, b, w, h):
    k = 8; I, J = np.meshgrid((np.arange(w * k) + .5) / (w * k), (np.arange(h * k) + .5) / (h * k)); P = malha(o, a, b, I, J); R = np.stack([pega(IMG[..., c], P) for c in range(3)], -1).reshape(h, k, w, k, 3)[:, 2:-2, :, 2:-2].transpose(0, 2, 1, 3, 4).reshape(h, w, -1, 3); return np.median(R, 2)
if __name__ == "__main__":
    m = Modelo(); cam = pintura.da_imagem("perfil"); T = pintura.tracar(cam, m.cubos); out = {}
    for i, c in enumerate(m.cubos):
        if c["lado"] == -1 or c["tipo"] in ("dente", "gengiva", "goela", "lingua", "palpebra"): continue
        o, a, b, n = pintura.face(c, "east"); q = cam.projeta([o, o + a, o + b]); o, a, b = q[0], q[1] - q[0], q[2] - q[0]; dono = T[1]
        livre = lambda P, i=i: dono[np.clip(P[..., 1].astype(int), 0, 1124), np.clip(P[..., 0].astype(int), 0, 1999)] == i
        vis = livre(malha(o, a, b, *np.meshgrid((np.arange(20) + .5) / 20, (np.arange(20) + .5) / 20))); la, lb = np.linalg.norm(a), np.linalg.norm(b)
        if vis.mean() < .15: continue
        if "medir" in sys.argv:
            cand = []
            for w in range(max(2, round(la / 10.2)), round(la / 7.2) + 1):
                for h in range(max(2, round(lb / 10.2)), round(lb / 7.2) + 1): cand.append((round(float(ajusta(o, a, b, w, h, 2.5, livre)[0]), 1), w, h, round(la / w, 1), round(lb / h, 1)))
            print(c["nome"], "agora", c["tex"][2], c["tex"][1], "px", round(la), round(lb), sorted(cand, reverse=True)[:3]); continue
        w, h = c["tex"][2], c["tex"][1]; s, o, a, b = ajusta(o, a, b, w, h, 2.5, livre); cor = ler(o, a, b, w, h); I, J = np.meshgrid((np.arange(w) + .5) / w, (np.arange(h) + .5) / h); out[c["nome"]] = dict(cor=cor.round().astype(int).tolist(), livre=livre(malha(o, a, b, I, J)).astype(int).tolist())
    if "medir" not in sys.argv: json.dump(out, open(os.path.join(AQUI, "telas_ref.json"), "w")); print(len(out), "faces")
