"""
Lê as tatuagens da vista de três quartos: cada face é um quadrilátero marcado a olho (cantos: alto-esquerdo, alto-direito, baixo-direito, baixo-esquerdo, como a textura
fica virada); a grade de quadradinhos é achada sozinha, pelo contraste nas linhas dela, e os cantos se ajustam. Grava telas_ref.json.
python extrair.py <folha.png> [nome ...]
"""
import json, os, sys
import numpy as np
from PIL import Image, ImageDraw
from scipy.optimize import minimize
AQUI = os.path.dirname(os.path.abspath(__file__))
q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")).convert("RGBA"); w_ = Image.new("RGB", q.size, "white"); w_.paste(q, mask=q.split()[3]); IMG = np.array(w_, float)
from scipy.ndimage import gaussian_filter, map_coordinates
CZ = gaussian_filter(IMG, (0.8, 0.8, 0)); GX = np.abs(CZ[:, 2:] - CZ[:, :-2]).sum(2); GY = np.abs(CZ[2:] - CZ[:-2]).sum(2); G = np.zeros(IMG.shape[:2]); G[:, 1:-1] += GX; G[1:-1] += GY; G = np.minimum(G, 120)
# nome: (cantos, larguras possíveis, alturas possíveis)
F = json.load(open(os.path.join(AQUI, "faces_ref.json"), encoding="utf-8"))
def homo(c):
    A = []; 
    for (u, v), (x, y) in zip(((0, 0), (1, 0), (1, 1), (0, 1)), c): A += [[u, v, 1, 0, 0, 0, -x * u, -x * v, x], [0, 0, 0, u, v, 1, -y * u, -y * v, y]]
    A = np.array(A, float); h = np.linalg.solve(A[:, :8], A[:, 8]); return np.append(h, 1).reshape(3, 3)
def pontos(H, u, v): p = H @ np.stack([u.ravel(), v.ravel(), np.ones(u.size)]); return (p[:2] / p[2]).reshape(2, *u.shape)
def pega(A, p): return map_coordinates(A, [p[1], p[0]], order=1, mode="nearest")
def nota(c, w, h, n=7):
    H = homo(np.reshape(c, (4, 2))); t = 0
    for a, b, eixo in ((w, h, 0), (h, w, 1)):
        for k, s in ((0, 1), (.5, -1)):
            i = (np.arange(1, a) if s > 0 else np.arange(a) + .5) / a; j = (np.arange(b * n) + .5) / (b * n); I, J = np.meshgrid(i, j); g = pega(G, pontos(H, I, J) if eixo == 0 else pontos(H, J, I)); t += s * g.mean() * (1 if s > 0 else 1)
    return t
def acha(cantos, ws, hs, folga=7):
    c0 = np.array(cantos, float).ravel(); best = None; cand = sorted(((nota(c0, w, h), w, h) for w in ws for h in hs), reverse=True)[:4] if len(ws) * len(hs) > 1 else [(0, ws[0], hs[0])]
    for _, w, h in cand:
        f = lambda d: -nota(c0 + np.clip(d, -folga, folga), w, h) + .004 * (d @ d); m = None
        for s in range(3):
            r = minimize(f, np.random.RandomState(s).randn(8) * (0, 2, 3)[s], method="Powell", options=dict(maxiter=4, xtol=.2, ftol=.01))
            if m is None or r.fun < m.fun: m = r
        if best is None or -m.fun > best[0]: best = (-m.fun, w, h, c0 + np.clip(m.x, -folga, folga))
    return best
if __name__ == "__main__":
    nomes = sys.argv[2:] or list(F); arq = os.path.join(AQUI, "telas_ref.json"); out = json.load(open(arq)) if os.path.exists(arq) else {}; ims = []
    from concurrent.futures import ThreadPoolExecutor
    for n in nomes:
        c, ws, hs = F[n]; s, w, h, c = acha(c, ws, hs); H = homo(c.reshape(4, 2)); k = 22; U, V = np.meshgrid((np.arange(w * k) + .5) / (w * k), (np.arange(h * k) + .5) / (h * k)); p = pontos(H, U, V); ret = np.stack([pega(IMG[..., i], p) for i in range(3)], -1)
        tex = np.median(ret.reshape(h, k, w, k, 3)[:, 6:-6, :, 6:-6].transpose(0, 2, 1, 3, 4).reshape(h, w, -1, 3), 2); out[n] = dict(w=w, h=h, nota=round(s, 1), cor=tex.round().astype(int).tolist()); print(n, w, h, round(s, 1), c.round().astype(int).reshape(4, 2).tolist())
        a = Image.fromarray(ret.astype(np.uint8)); d = ImageDraw.Draw(a); [d.line([(x * k, 0), (x * k, h * k)], fill=(0, 255, 255)) for x in range(1, w)]; [d.line([(0, y * k), (w * k, y * k)], fill=(0, 255, 255)) for y in range(1, h)]
        b = Image.fromarray(tex.astype(np.uint8)).resize((w * k, h * k), 0); o = Image.new("RGB", (w * k * 2 + 12, h * k + 16), "white"); ImageDraw.Draw(o).text((2, 2), f"{n} {w}x{h} {s:.0f}", fill=(200, 0, 0)); o.paste(a, (0, 14)); o.paste(b, (w * k + 6, 14)); ims.append(o)
    json.dump(out, open(arq, "w")); x = y = al = 0; pos = []
    for o in ims:
        if x + o.width > 2000: x, y, al = 0, y + al, 0
        pos.append((x, y)); x += o.width + 8; al = max(al, o.height)
    S = Image.new("RGB", (2000, y + al), "white"); [S.paste(o, p) for o, p in zip(ims, pos)]; S.save(sys.argv[1])
