"""
A pintura do Ulliemurus: cada texel visto na vista de lado da imagem é a mediana dos pixels que cobre, sem a sombra que o Blockbench põe em cada face; o
peito e as frentes e costas das patas vêm das vistas de frente e de trás (RET). As listras do lado continuam por cima do dorso; garganta, barriga, solas,
rosto, unhas e o lado de dentro das patas são pintados à mão na mesma paleta. O filhote usa a mesma pele.
"""
import os
import numpy as np
from PIL import Image
from modelo import AQUI, CHAO, U, Z0, Modelo, rot
FACES = ("north", "south", "west", "east", "up", "down")
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)), west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west"); OPOSTA = dict(north="south", south="north", west="east", east="west")
def tamanho(tex, f): w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n): return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def fundo(c): c = np.asarray(c, float); return (lum(c) > 165) & (np.ptp(c, axis=-1) < 26)
def engorda(m, n):
    for _ in range(n): k = m.copy(); k[1:] |= m[:-1]; k[:-1] |= m[1:]; k[:, 1:] |= m[:, :-1]; k[:, :-1] |= m[:, 1:]; m = k
    return m


class Camera:
    """Perspectiva: `di`, `ci` e `fr` são a direita, o alto da tela e para onde ela olha; `alvo` cai em (cx, cy), a D unidades do olho; `esc` pixels por unidade ali."""
    def __init__(self, di, fr, alvo, cx, cy, D, esc, L, A): self.di, self.fr = np.array(di, float), np.array(fr, float); self.ci = np.cross(self.di, self.fr); self.alvo = np.array(alvo, float); self.cx, self.cy, self.D, self.esc, self.L, self.A = cx, cy, D, esc, L, A; self.olho = self.alvo - self.fr * D
    def raios(self): X, Y = np.meshgrid(np.arange(self.L) + .5, np.arange(self.A) + .5); return self.fr * self.D + ((X - self.cx) / self.esc)[..., None] * self.di + ((self.cy - Y) / self.esc)[..., None] * self.ci
    def projeta(self, P): v = np.atleast_2d(P) - self.olho; s = self.D / (v @ self.fr) * self.esc; return np.stack([self.cx + s * (v @ self.di), self.cy - s * (v @ self.ci)], 1)
def da_imagem(): return Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 1e5, U, 1190, 900)          # o lado esquerdo dele; a imagem não tem perspectiva
def girada(guinada, altura, L, A, esc, alvo, D=170):
    """guinada 0 = de frente; positiva mostra o lado direito dele."""
    g, e = np.radians([-guinada, altura]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); return Camera(di / np.linalg.norm(di), fr, alvo, L / 2, A / 2, D, esc, L, A)


def face(c, f):
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2; return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def tracar(cam, cubos):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece."""
    L, A = cam.L, cam.A; prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2)); D = cam.raios()
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            o, a, b, n = face(c, f)
            if n @ (o - cam.olho) >= -1e-6: continue
            q = cam.projeta([o, o + a, o + b, o + a + b]); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(q.max(0)).astype(int) + 1, (L, A))
            if x1 <= x0 or y1 <= y0: continue
            d = D[y0:y1, x0:x1]; t = (n @ (o - cam.olho)) / np.minimum(d @ n, -1e-9); P = cam.olho + d * t[..., None] - o; s, r = P @ a / (a @ a), P @ b / (b @ b); ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1) & (t < prof[y0:y1, x0:x1])
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([s, r], -1)[ok]
    return prof, dono, lado, uv
def desenha(T, traco, cubos, sombra=True):
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            t = T[i][f]; h, w = t.shape[:2]; q = uv[s]; cor = t[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra: cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img

# onde estão, nas vistas de frente e de trás, as faces que a de lado não mostra: (x0, y0, x1, y1)
RET = {("torax", "north"): (106, 561, 237.7, 699), ("coxa1", "north"): (81.3, 640, 133, 765), ("canela1", "north"): (82.7, 766, 135, 843), ("pe1", "north"): (80, 845, 135.7, 893), ("coxa2", "south"): (1209, 676, 1261.7, 790), ("canela2", "south"): (1211.7, 791, 1259.3, 859), ("pe2", "south"): (1210.7, 860, 1258.7, 895)}
CLARO = ((190, 134, 84), (172, 118, 72), (152, 102, 60)); PELE = ((190, 100, 36), (174, 88, 30), (158, 78, 26)); ESCURO = ((134, 62, 24), (116, 52, 20), (98, 42, 16)); UNHA = ((206, 180, 134), (182, 156, 112), (150, 124, 86)); BOCA = ((92, 34, 26), (70, 24, 20)); LINGUA = ((176, 84, 76), (150, 66, 62)); FENDA = (58, 24, 10)
DORSO = ("torax", "barriga", "pescoco1", "pescoco2", "pescoco3", "pescoco4", "cauda1", "cauda2", "cauda3", "cauda4", "cauda5")
def amostrar(m):
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); halo = engorda(fundo(ref), 1)[:900, :1190]; cubos = m.cubos
    saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]
    _, dono, lado, uv = tracar(da_imagem(), cubos); D = dono * 6 + lado; borda = np.zeros(D.shape, bool); h, w = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]; borda[:, 1:] |= h; borda[:, :-1] |= h; borda[1:] |= w; borda[:-1] |= w; borda = engorda(borda, 1)
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k) & ~borda
            if s.sum() < 6: continue
            w, h = tamanho(c["tex"], f); q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w + cel[:, 0]; ys, xs = np.nonzero(s); bom = ~halo[ys, xs]; idx, d, cor = idx[bom], d[bom], ref[ys[bom], xs[bom]]; som = luz(face(c, f)[3])
            for a in np.unique(idx):
                g = idx == a
                if g.sum() < 9: continue
                b = g & (d < .3); b = b if b.sum() >= 4 else g; saida[i][f][a // w, a % w] = np.minimum(np.median(cor[b], 0) / som, 255)
    nome = {c["nome"]: i for i, c in enumerate(cubos)}
    for (n, f), (x0, y0, x1, y1) in RET.items():
        i = nome.get(n, nome.get(n + "_e")); T = saida[i][f]; h, w = T.shape[:2]; som = luz(face(cubos[i], f)[3])
        for y in range(h):
            for x in range(w): a, b, s, t = x0 + (x1 - x0) * (x + .25) / w, x0 + (x1 - x0) * (x + .75) / w, y0 + (y1 - y0) * (y + .25) / h, y0 + (y1 - y0) * (y + .75) / h; T[y, x] = np.minimum(np.median(ref[int(s):int(t) + 1, int(a):int(b) + 1].reshape(-1, 3), 0) / som, 255)
        if n == "torax": T[:, w - w // 2:] = T[:, :w // 2][:, ::-1]
    return saida
def completa(a):
    a = {f: T.copy() for f, T in a.items()}
    def dentro(T):
        m = ~np.isnan(T[..., 0]); ys, xs = np.nonzero(m)
        for y, x in zip(*np.nonzero(~m)): k = (np.abs(ys - y) + 1.4 * np.abs(xs - x)).argmin(); T[y, x] = T[ys[k], xs[k]]
    lados = ("north", "south", "west", "east"); sabe = {f: (~np.isnan(a[f][..., 0])).mean() for f in FACES}
    if not any(sabe[f] for f in FACES): return None
    for f in lados:
        o = OPOSTA[f]
        if sabe[f] < .35 and sabe[o] > sabe[f]: v = np.isnan(a[f][..., 0]); a[f][v] = a[o][:, ::-1][v]
    for f in lados:
        if (~np.isnan(a[f][..., 0])).any(): dentro(a[f])
    bons = [f for f in lados if not np.isnan(a[f]).any()]
    if not bons: T = a["up"] if sabe["up"] else a["down"]; dentro(T); bons = []
    for f in lados:
        if np.isnan(a[f]).all(): T = a[max(bons, key=lambda g: sabe[g])] if bons else a["up" if sabe["up"] else "down"]; h, w = a[f].shape[:2]; a[f][:] = T[(np.arange(h) % T.shape[0])[:, None], ((np.arange(w) * 3 + 1) % T.shape[1])[None]]
    for f, y in (("up", 0), ("down", -1)):
        T = a[f]; h, w = T.shape[:2]
        if np.isnan(T).any():          # a tampa continua as faces: cada texel copia a borda da face mais próxima, umas fileiras para dentro
            for j in range(h):
                for i in range(w):
                    if not np.isnan(T[j, i, 0]) : continue
                    ds = dict(north=j if y == 0 else h - 1 - j, south=h - 1 - j if y == 0 else j, west=i, east=w - 1 - i); g = min(ds, key=lambda k: (ds[k], -sabe[k])); G = a[g]; u = dict(north=w - 1 - i, south=i, west=j if y == 0 else h - 1 - j, east=h - 1 - j if y == 0 else j)[g]; T[j, i] = G[min(ds[g], G.shape[0] - 1) if y == 0 else max(0, G.shape[0] - 1 - ds[g]), min(u, G.shape[1] - 1)]
    return a


def paleta(v, n):
    k = v[np.argsort(lum(v) + 1.5 * (v[:, 0] - v[:, 1]))]; cent = k[(np.linspace(.004, .996, n) * (len(v) - 1)).astype(int)]
    for _ in range(80): g = ((v[:, None] - cent) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent, 0, 255)

def pintar(m, am=None):
    am = am or amostrar(m); cubos = m.cubos; nome = {c["nome"]: i for i, c in enumerate(cubos)}; a = []
    for i, c in enumerate(cubos): a.append({f: T.copy() for f, T in (am[nome[c["nome"][:-2] + "_e"]] if c["lado"] else am[i]).items()})          # a de lado mostra o esquerdo
    v = np.concatenate([T.reshape(-1, 3) for x, c in zip(a, cubos) if c["tipo"] in ("pele", "crista") for T in x.values()]); v = v[~np.isnan(v[:, 0])]; P = paleta(v, 40); saida = []
    for i, c in enumerate(cubos):
        k = completa(a[i]) if c["tipo"] in ("pele", "crista") else None
        if k is None: k = {f: np.array([[PELE[1]] * T.shape[1]] * T.shape[0], float) for f, T in a[i].items()}
        F = {f: np.concatenate([P[((T[..., None, :] - P) ** 2).sum(-1).argmin(-1)], np.full((*T.shape[:2], 1), 255.0)], -1).round().astype(np.uint8) for f, T in k.items()}
        if not c["lado"]: F["east"] = F["west"][:, ::-1].copy()
        saida.append(F)
    for i, c in enumerate(cubos):
        if c["lado"] != 1: retoca(c, saida[i])
    for i, c in enumerate(cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida


def retoca(c, F):
    n = c["nome"][:-2] if c["lado"] else c["nome"]; t = c["tipo"]
    def tudo(cor, faces=FACES):
        for f in faces:
            T = F[f]
            for y in range(T.shape[0]):
                for x in range(T.shape[1]):
                    k = cor(f, x, y, T.shape[1], T.shape[0])
                    if k is not None: T[y, x, :3] = k
    if t == "unha": tudo(lambda f, x, y, w, h: UNHA[0 if f == "up" or f != "down" and y == 0 else 2 if f == "down" else 1]); return
    if t == "palpebra": tudo(lambda f, x, y, w, h: ESCURO[0] if y == h - 1 and f != "up" else PELE[2]); return
    if n == "ceu": tudo(lambda f, x, y, w, h: BOCA[(x + y) % 2]); return
    if n == "lingua": tudo(lambda f, x, y, w, h: LINGUA[1 if f != "up" or x == w // 2 and y > 0 else 0]); return
    if t == "crista": tudo(lambda f, x, y, w, h: ESCURO[1 if y >= 4 or (x * 2 + y * 3) % 7 == 0 else 0]); return
    dente = lambda y: (0, 1, 1, 2, 1, 0, 1, 2)[y % 8]          # a borda irregular do creme
    if n in DORSO:
        W = F["west"][..., :3].astype(float); L = W.shape[1]; topo = lum(W[:3]).mean(0); corte = np.median(lum(W[:max(3, W.shape[0] // 2)])) - 9          # as listras do lado atravessam o dorso, mais escuras e puxadas para trás no meio
        def dorso(f, x, y, w, h):
            d = min(x, w - 1 - x); meio = d >= w * .4; esc = topo[y] < corte or d >= w * .3 and not meio and y > 0 and topo[y - 1] < corte
            return ESCURO[1 if meio else 0] if esc else (152, 73, 25) if meio else PELE[1 if (x * 5 + y * 3) % 11 == 0 else 0]
        tudo(dorso, ("up",))
        lim = 1 if W.shape[0] < 8 else 2
        def ventre(f, x, y, w, h):
            d = min(x, w - 1 - x); e = dente(y + len(n)) * (w > 5)
            return np.minimum(np.array(CLARO[2] if d < e else CLARO[1] if d < e + 1 or (x * 3 + y * 5) % 13 == 0 else CLARO[0]) * 1.24, 255)          # mais claro, porque o jogo quase não ilumina o que olha para baixo
        tudo(ventre, ("down",))
        def topo_de(f, x, y, w, h):          # as pontas das caixas, que aparecem nos degraus
            d = min(x, w - 1 - x); return CLARO[1] if y >= h - lim else ESCURO[1] if d >= w * .36 and y < h * .3 else ESCURO[0] if y < 1 else PELE[2 if (x // 2 + y // 2) % 3 else 1]
        tudo(topo_de, ("south",) if n == "torax" else ("north", "south"))
    if n == "torax":          # sob o pescoço, o creme do peito sobe até a garganta
        T = F["north"]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                d = min(x, w - 1 - x)
                if d >= 4 and y < h * .56: T[y, x, :3] = CLARO[1 if d > 5 else 2] if y > h * .3 else PELE[2]
    if n == "cranio":
        W = F["west"]
        for y, l in enumerate((".......", ".eeee..", ".eKB...", ".ppp...")):
            for x, k in enumerate(l):
                if k != ".": W[y, x, :3] = dict(e=ESCURO[0], p=PELE[1], K=(22, 14, 20), B=(236, 228, 226))[k]
        F["east"][:] = W[:, ::-1]
        tudo(lambda f, x, y, w, h: CLARO[2] if y >= h - 2 and x in (0, w - 1) else ESCURO[0] if x in (3, 4) and y < 4 else PELE[0 if x in (0, w - 1) or y == 0 else 1], ("north",)); tudo(lambda f, x, y, w, h: ESCURO[0] if x in (3, 4) else PELE[0 if (x + y) % 5 else 1], ("up",)); tudo(lambda f, x, y, w, h: CLARO[2 if x in (0, w - 1) else 1], ("down",)); tudo(lambda f, x, y, w, h: CLARO[1] if y >= h - 2 else ESCURO[0] if y in (2, 5) else PELE[1], ("south",))
    if n == "focinho":
        tudo(lambda f, x, y, w, h: ESCURO[2] if y == 1 and x in (1, w - 2) else ESCURO[0] if y == h - 1 else PELE[0 if y == 0 else 1], ("north",)); tudo(lambda f, x, y, w, h: PELE[0 if x not in (2, 3) else 1], ("up",)); tudo(lambda f, x, y, w, h: ESCURO[0] if x in (0, w - 1) or y == h - 1 else BOCA[0], ("down",)); tudo(lambda f, x, y, w, h: ESCURO[0], ("south",))
    if n == "queixo":
        tudo(lambda f, x, y, w, h: PELE[2] if y == 0 else CLARO[1], ("north", "south", "west", "east")); tudo(lambda f, x, y, w, h: ESCURO[0] if x in (0, w - 1) or y == 0 else BOCA[y % 2], ("up",)); tudo(lambda f, x, y, w, h: CLARO[2 if x in (0, w - 1) else 1], ("down",))
    if n in ("coxa1", "canela1", "pe1", "coxa2", "canela2", "pe2"):          # por dentro, a pele de fora, um pouco mais escura; o lado que a imagem não mostra segue a borda da de lado
        g = int(n[-1]); W = F["west"][..., :3].copy(); w1 = W.shape[1]
        F["east"][..., :3] = (W[:, ::-1] * .94).astype(np.uint8); falta = ("south",) if g == 1 else ("north",)
        for f in falta:
            T = F[f]; w = T.shape[1]
            for x in range(w): T[:, x, :3] = W[:, (w1 - 1 - (x * 2) % w1) if f == "south" else (x * 2) % w1]
        if n == "canela2": rugas = {h: 1 for h in (6, 8)}; tudo(lambda f, x, y, w, h: PELE[2] if y in rugas and 1 <= x + (y == 8) <= w - 2 else None, ("north",))
        tudo(lambda f, x, y, w, h: PELE[0 if n[:2] != "pe" else 1], ("up",)); tudo(lambda f, x, y, w, h: PELE[2] if n[:2] != "pe" else ESCURO[0] if x in (0, w - 1) or y in (0, h - 1) else CLARO[2 if (x // 2 + y // 2) % 2 else 1], ("down",))
        if n[:2] == "pe":          # os vãos entre os três dedos, na frente e virando um texel para a sola
            T = F["north"]; h = T.shape[0]; T[h - 3:, :, :3] = PELE[2]; T[h - 3:, (2, 4), :3] = ESCURO[2]; T[h - 4, 2:5, :3] = ESCURO[0]; T[h - 1, :, :3] = np.where(np.isin(np.arange(7), (2, 4))[:, None], ESCURO[2], ESCURO[0]); F["down"][0, (2, 4), :3] = ESCURO[2]
