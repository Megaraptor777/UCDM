"""
Lê os desenhos da imagem de referência, quadradinho por quadradinho, nas vistas de frente e de perfil (e o que só aparece do alto): cada face do modelo tem o seu lugar na folha, ajustado pelo
contraste das linhas da grade. A cor sai sem a sombra da vista e vai para telas_ref.json, de onde saíram as letras de pintura.py.
python extrair.py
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
    m = Modelo(); out = {}
    for v, f, lado in (("frente", "north", 1), ("perfil", "west", -1)):
        cam = pintura.da_imagem(v); T = pintura.tracar(cam, m.cubos)
        for i, c in enumerate(m.cubos):
            if c["lado"] == -lado: continue
            o, a, b, n = pintura.face(c, f); q = cam.projeta([o, o + a, o + b]); o, a, b = q[0], q[1] - q[0], q[2] - q[0]; dono = T[1]; w, h = pintura.tamanho(c["tex"], f)
            livre = lambda P, i=i: dono[np.clip(P[..., 1].astype(int), 0, 1124), np.clip(P[..., 0].astype(int), 0, 1999)] == i
            vis = livre(malha(o, a, b, *np.meshgrid((np.arange(20) + .5) / 20, (np.arange(20) + .5) / 20)))
            if vis.mean() < .12 or min(np.linalg.norm(a), np.linalg.norm(b)) < 5: continue
            s, o, a, b = ajusta(o, a, b, w, h, 3.0, livre); cor = ler(o, a, b, w, h) / pintura.luz(n); I, J = np.meshgrid((np.arange(w) + .5) / w, (np.arange(h) + .5) / h); L = livre(malha(o, a, b, I, J))
            if lado == -1: cor, L = cor[:, ::-1], L[:, ::-1]          # sempre como no lado direito dele
            out[(c["nome"][:-2] if c["lado"] else c["nome"]) + ("/frente" if v == "frente" else "/lado")] = dict(cor=np.clip(cor, 0, 255).round().astype(int).tolist(), livre=L.astype(int).tolist())
    # do alto, a imagem não está na mesma posição: os cantos de cada peça foram medidos nela (o da frente e de dentro, o da frente e de fora, o de trás e de dentro)
    for n, p, q, r in (("elitro_a", (1186, 492), (1104, 534), (1108, 336)), ("capuz", (1262, 622), (1140, 622), (1262, 540)), ("ombreira", (1093, 604), (1020, 604), (1093, 523))):
        c = next(c for c in m.cubos if c["nome"] in (n, n + "_d")); w, h = pintura.tamanho(c["tex"], "up"); p, q, r = (np.array(k, float) for k in (p, q, r)); s, o, a, b = ajusta(p, q - p, r - p, w, h, 3.0); cor = ler(o, a, b, w, h)
        L = np.ones((h, w), int)
        if n == "capuz": L[:3, 6:12] = 0          # o chifre passa na frente
        out[n + "/cima"] = dict(cor=np.clip(cor, 0, 255).round().astype(int).tolist(), livre=L.tolist())
    json.dump(out, open(os.path.join(AQUI, "telas_ref.json"), "w")); print(len(out), "faces")
