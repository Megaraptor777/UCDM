"""
As câmeras das imagens de referência (a em perspectiva e as quatro vistas), calibradas pelas quinas das caixas, e um desenhista simples
(z-buffer), para comparar o modelo com elas e tirar delas a cor de cada texel sem abrir nada.

Rode com:  python Recursos/saurophaganax/camera.py     para calibrar de novo (grava cameras.json)
"""
import json, os
import numpy as np
from PIL import Image
from modelo import cubos, rot
from pintura import BASE, FACES, tamanho

AQUI = os.path.dirname(os.path.abspath(__file__)); ARQ = os.path.join(AQUI, "cameras.json")


def rodrigues(v):
    a = np.linalg.norm(v)
    if a < 1e-9: return np.eye(3)
    x, y, z = np.array(v) / a; K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + np.sin(a) * K + (1 - np.cos(a)) * K @ K
# para onde olha cada vista (linhas: direita, baixo e frente da imagem, no modelo)
OLHAR = dict(lado=[[0, 0, 1], [0, -1, 0], [1, 0, 0]], frente=[[-1, 0, 0], [0, -1, 0], [0, 0, 1]], tras=[[1, 0, 0], [0, -1, 0], [0, 0, -1]], topo=[[1, 0, 0], [0, 0, 1], [0, -1, 0]])


class Vista:
    """Câmera de furo: `p` = giro (3), posição (3) e foco, a partir do olhar `base`; centro em (cx, cy)."""
    def __init__(self, p, cx, cy, L, A, base=None):
        self.R = (np.eye(3) if base is None else np.array(base, float)) @ rodrigues(p[:3]).T; self.pos, self.f, self.cx, self.cy, self.L, self.A = np.array(p[3:6], float), p[6], cx, cy, L, A
        self.x, self.y = np.meshgrid(np.arange(L) + .5, np.arange(A) + .5)
        self.raios = np.stack([self.x - cx, self.y - cy, np.full_like(self.x, self.f)], -1) @ self.R
    def projeta(self, X):
        q = (np.atleast_2d(X) - self.pos) @ self.R.T; return np.stack([self.cx + self.f * q[:, 0] / q[:, 2], self.cy + self.f * q[:, 1] / q[:, 2]], 1)


def olhando(guinada, altura=12.0, dist=230.0, foco=1900.0, alvo=(0, 22, 4), L=1100, A=720):
    """Uma câmera que gira em volta do modelo (graus; 0 = de frente, 90 = do lado esquerdo dele)."""
    g, e = np.radians(guinada), np.radians(altura); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); di /= np.linalg.norm(di)
    v = Vista([0, 0, 0, *(np.array(alvo) - fr * dist), foco], L / 2, A / 2, L, A, [di, np.cross(fr, di), fr]); return v


def face_mundo(c, f):
    """Canto, vetor u inteiro, vetor v inteiro e normal da face no mundo."""
    o, u, v, n = (np.array(k, float) for k in BASE[f]); M = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2
    return c["c"] + M @ (o * m), M @ (u * m * 2), M @ (v * m * 2), M @ n


def posar(p):
    """Os cubos na pose `p` de animacoes.py."""
    from animacoes import PIVO
    mundo = {o: p.mundo(o) for o in PIVO}; out = []
    for c in cubos: M, V = mundo[c["osso"]]; e = p.escala.get(c["osso"], 1); out.append(dict(c, c=V + M @ ((c["c"] - PIVO[c["osso"]]) * e), tam=c["tam"] * e, M=M @ rot(*c["rot"])))
    return out


def tracar(cam, cubos=cubos):
    """Para cada pixel: profundidade, qual cubo, qual face e que ponto (u, v de 0 a 1) aparece."""
    A, L = cam.A, cam.L; prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2))
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f); o, U, V, n = face_mundo(c, f)
            if n @ (o - cam.pos) >= 0: continue
            q = cam.projeta(np.array([o, o + U, o + V, o + U + V])); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.ceil(q.max(0)).astype(int) + 1; x1, y1 = min(x1, L), min(y1, A)
            if x1 <= x0 or y1 <= y0: continue
            R = cam.raios[y0:y1, x0:x1]; den = R @ n; den = np.where(np.abs(den) < 1e-9, 1e-9, den); t = ((o - cam.pos) @ n) / den
            X = cam.pos + R * t[..., None] - o; a, b = X @ U / (U @ U), X @ V / (V @ V)
            ok = (a >= 0) & (a < 1) & (b >= 0) & (b < 1) & (t > 0) & (t < prof[y0:y1, x0:x1])
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([a, b], -1)[ok]
    return prof, dono, lado, uv


def desenha(cam, texturas, traco, luz=None):
    _, dono, lado, uv = traco; img = np.zeros((cam.A, cam.L, 4), np.uint8)
    ch = np.argsort(dono, axis=None, kind="stable"); orde = dono.ravel()[ch]
    for i in np.unique(dono[dono >= 0]):
        p = np.unravel_index(ch[slice(*np.searchsorted(orde, (i, i + 1)))], dono.shape); aqui = (p, lado[p])
        for k, f in enumerate(FACES):
            s = np.nonzero(aqui[1] == k)[0]
            if not len(s): continue
            s = (aqui[0][0][s], aqui[0][1][s]); T = texturas[i][f]; h, w = T.shape[:2]; q = uv[s]; cor = T[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if luz: cor[:, :3] *= luz(i, f)
            img[s] = np.clip(cor, 0, 255)
    return img


# quinas marcadas nas imagens: caixa, canto (em meias medidas) e pixel
QUINAS = dict(
    perspectiva=[("focinho", (-1, -1, -1), (151, 240.7)), ("focinho", (1, -1, -1), (105, 243.3)), ("focinho", (1, 1, -1), (82.7, 155)), ("focinho", (-1, 1, -1), (129, 148.3)), ("cranio", (-1, 1, -1), (294, 81)),
        ("queixo", (1, -1, -1), (146.7, 332)), ("queixo", (-1, -1, -1), (185.7, 332.3)), ("queixo", (-1, 1, -1), (171.7, 299.3)), ("queixo", (1, 1, -1), (127.3, 285)), ("pesc1", (-1, 1, 1), (474.3, 76)), ("pesc2", (-1, 1, -1), (482.3, 95.3)),
        ("pesc3", (-1, -1, -1), (470, 297.7)), ("pesc3", (1, -1, -1), (402.3, 300)), ("peito", (-1, 1, -1), (579.3, 184)), ("peito", (-1, -1, -1), (561.7, 416)), ("peito", (1, -1, -1), (447.3, 409)), ("quadril", (-1, 1, -1), (753.3, 216)),
        ("quadril", (-1, 1, 1), (883.7, 244)), ("quadril", (-1, -1, -1), (742.7, 402.3)), ("coxa_e", (-1, 1, -1), (812, 249.7)), ("coxa_e", (-1, -1, -1), (786, 466.7)), ("cauda1", (-1, 1, 1), (975, 279)), ("cauda2", (-1, 1, 1), (1096, 309)),
        ("cauda3", (-1, 1, 1), (1198, 364)), ("cauda4", (-1, 1, 1), (1269, 438)), ("cauda4", (-1, -1, 1), (1258, 478))],
    lado=[("focinho", (-1, 1, -1), (236.5, 291.5)), ("queixo", (-1, 1, -1), (250.5, 337)), ("queixo", (-1, -1, -1), (257.5, 354)), ("pesc2", (-1, 1, -1), (382.5, 260)), ("peito", (-1, 1, -1), (418, 292.5)), ("peito", (-1, -1, -1), (405, 388)), ("quadril", (-1, 1, 1), (593.5, 311.5)),
        ("coxa_e", (-1, -1, -1), (500, 411.5)), ("joelho_e", (-1, 1, -1), (506.5, 421)), ("cauda1", (-1, 1, 1), (668.5, 325)), ("cauda1", (-1, -1, 1), (662, 390)), ("cauda2", (-1, 1, 1), (760, 339)), ("cauda3", (-1, 1, 1), (841, 370)), ("cauda4", (-1, 1, 1), (904, 414)), ("cauda4", (-1, -1, 1), (893, 437)), ("tornozelo_e", (-1, 1, -1), (532.5, 505))],
    frente=[("peito", (1, -1, -1), (99, 388.5)), ("peito", (-1, -1, -1), (172, 388.5)), ("quadril", (1, 1, -1), (91, 301.5)), ("quadril", (-1, 1, -1), (181, 301.5)), ("cranio", (1, 1, -1), (107, 256)), ("cranio", (-1, 1, -1), (164, 256)), ("focinho", (1, -1, -1), (118, 313)), ("focinho", (-1, -1, -1), (153, 313)),
        ("coxa_d", (1, 1, -1), (71.5, 317.5)), ("coxa_e", (-1, 1, -1), (200, 317.5)), ("coxa_d", (1, -1, -1), (66.5, 411.5)), ("coxa_e", (-1, -1, -1), (205.5, 411.5)), ("tornozelo_d", (1, 1, -1), (66, 505)), ("tornozelo_e", (-1, 1, -1), (206, 505)), ("cauda4", (1, -1, 1), (126, 437.5)), ("cauda4", (-1, -1, 1), (145.5, 437.5))],
    topo=[("peito", (-1, 1, -1), (1161.5, 224)), ("peito", (1, 1, -1), (1236, 224)), ("quadril", (-1, 1, 1), (1154.5, 410)), ("quadril", (1, 1, 1), (1243, 410)), ("cauda1", (-1, 1, 1), (1168, 482)), ("cauda1", (1, 1, 1), (1229.5, 482)), ("cauda2", (-1, 1, 1), (1175, 567)), ("cauda2", (1, 1, 1), (1222, 567)), ("cauda3", (-1, 1, 1), (1183, 647)), ("cauda4", (-1, 1, 1), (1188, 724)), ("cauda4", (1, 1, 1), (1209, 724)),
        ("focinho", (-1, 1, -1), (1181, 40)), ("focinho", (1, 1, -1), (1216, 40)), ("pesc1", (-1, 1, 1), (1178.5, 177)), ("pesc1", (1, 1, 1), (1219, 177))],
    tras=[("cauda4", (-1, 1, 1), (981, 415)), ("cauda4", (1, 1, 1), (1002, 415)), ("quadril", (-1, 1, 1), (947, 311)), ("quadril", (1, 1, 1), (1035.5, 311)), ("coxa_e", (-1, -1, 1), (921, 418)), ("coxa_d", (1, -1, 1), (1062.5, 418)), ("tornozelo_e", (-1, 1, 1), (920, 505)), ("tornozelo_d", (1, 1, 1), (1063, 505))])
CENTRO = dict(perspectiva=(672, 378), lado=(570, 385), frente=(135.5, 385), topo=(1198, 382), tras=(991.5, 385))
def quina(n, k): c = next(c for c in cubos if c["nome"] == n); return c["c"] + rot(*c["rot"]) @ (c["tam"] / 2 * k)


def calibrar():
    from scipy.optimize import least_squares
    out = {}
    for v, qs in QUINAS.items():
        X = np.array([quina(n, k) for n, k, _ in qs]); Y = np.array([p for *_, p in qs], float); cx, cy = CENTRO[v]; base = OLHAR.get(v); melhor = None
        for f in ((900., 1450., 2200.) if v == "perspectiva" else (3000., 1500.)):
            if v == "perspectiva":
                g, e = np.radians(50), np.radians(8); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); di /= np.linalg.norm(di); base = [di, np.cross(fr, di), fr]; esc = 14.0
            else: esc = 6.0
            B = np.array(base, float); p0 = np.array([0, 0, 0, *(X.mean(0) - B[2] * f / esc), f]); fun = lambda p: (Vista(p, cx, cy, 2, 2, base).projeta(X) - Y).ravel()
            if v != "perspectiva": reg = lambda p: np.append(fun(p), [p[0] * 60, p[1] * 60, p[2] * 60, (p[6] - f) / 2000])
            else: reg = fun
            r = least_squares(reg, p0, x_scale=[.01] * 3 + [1] * 3 + [50], loss="soft_l1", f_scale=2.0, max_nfev=4000)
            if melhor is None or r.cost < melhor[0].cost: melhor = (r, base)
        r, base = melhor; e = fun(r.x).reshape(-1, 2); print(v, "erro médio %.2f px" % np.linalg.norm(e, axis=1).mean(), "foco %.0f" % r.x[6], "pior", [(qs[i][0], qs[i][1], e[i].round(1).tolist()) for i in np.linalg.norm(e, axis=1).argsort()[::-1][:7]])
        out[v] = dict(p=[float(k) for k in r.x], c=[cx, cy], base=np.array(base).tolist())
    json.dump(out, open(ARQ, "w"), indent=1); return out
def vista(v):
    d = json.load(open(ARQ))[v]; return Vista(d["p"], *d["c"], 1344, 756, d["base"])


if __name__ == "__main__": calibrar()
