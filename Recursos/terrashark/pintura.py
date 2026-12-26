"""
A pintura do Terrashark: cada texel visto na vista de lado da imagem é a mediana dos pixels que cobre, sem a sombra que ela tem em cada face; as frentes e o
alto vêm das vistas de frente e de cima (RET). O que a imagem não mostra continua as faces vizinhas. O azul e o creme viram duas paletas curtas; olhos,
narinas, guelras, boca, dentes, garras, barriga, solas e nadadeiras são acertados à mão. O lado direito é o espelho do esquerdo.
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
def luz(n): """A sombra da imagem, por face (e a das folhas de conferência)."""; return .80 + .20 * max(0, n[1]) + .16 * min(0, n[1]) - .08 * max(0, n[2])
def fundo(c): c = np.asarray(c, float); return (lum(c) > 205) & (np.ptp(c, axis=-1) < 12)
def engorda(m, n):
    for _ in range(n): k = m.copy(); k[1:] |= m[:-1]; k[:-1] |= m[1:]; k[:, 1:] |= m[:, :-1]; k[:, :-1] |= m[:, 1:]; m = k
    return m


class Camera:
    """Perspectiva: `di`, `ci` e `fr` são a direita, o alto da tela e para onde ela olha; `alvo` cai em (cx, cy), a D unidades do olho; `esc` pixels por unidade ali."""
    def __init__(self, di, fr, alvo, cx, cy, D, esc, L, A): self.di, self.fr = np.array(di, float), np.array(fr, float); self.ci = np.cross(self.di, self.fr); self.alvo = np.array(alvo, float); self.cx, self.cy, self.D, self.esc, self.L, self.A = cx, cy, D, esc, L, A; self.olho = self.alvo - self.fr * D
    def raios(self): X, Y = np.meshgrid(np.arange(self.L) + .5, np.arange(self.A) + .5); return self.fr * self.D + ((X - self.cx) / self.esc)[..., None] * self.di + ((self.cy - Y) / self.esc)[..., None] * self.ci
    def projeta(self, P): v = np.atleast_2d(P) - self.olho; s = self.D / (v @ self.fr) * self.esc; return np.stack([self.cx + s * (v @ self.di), self.cy - s * (v @ self.ci)], 1)
def da_imagem(): return Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 1e5, U, 1344, 756)          # o lado esquerdo dele; a imagem não tem perspectiva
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


# onde estão, nas vistas de frente e de cima, as faces que a de lado não mostra: (x0, y0, x1, y1), todas simétricas
RET = {("focinho", "north"): (100, 195, 176, 236), ("queixo", "north"): (104, 249, 172, 265), ("braco", "north"): (57, 207, 80, 283), ("antebraco", "north"): (58, 284, 91, 338), ("tronco", "up"): (1143, 234, 1257, 362), ("guelras", "up"): (1151, 175, 1249, 234), ("cranio", "up"): (1158, 111, 1242, 175),
       ("focinho", "up"): (1163, 78, 1237, 111), ("anca", "up"): (1154, 362, 1247, 438), ("cauda1", "up"): (1166, 438, 1234, 498), ("cauda2", "up"): (1174, 498, 1226, 564), ("cauda3", "up"): (1183, 564, 1217, 610)}
MEIO = dict(tronco=2, cauda2=1, cauda3=1)          # no meio destes, a vista de cima mostra as nadadeiras
def amostrar(m):
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); halo = engorda(fundo(ref), 1); cubos = m.cubos
    saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]
    _, dono, lado, uv = tracar(da_imagem(), cubos); D = dono * 6 + lado; borda = np.zeros(D.shape, bool); h, w = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]; borda[:, 1:] |= h; borda[:, :-1] |= h; borda[1:] |= w; borda[:-1] |= w
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k) & ~borda
            if s.sum() < 6: continue
            w, h = tamanho(c["tex"], f); q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w + cel[:, 0]; ys, xs = np.nonzero(s); bom = ~halo[ys, xs]; idx, d, cor = idx[bom], d[bom], ref[ys[bom], xs[bom]]; som = luz(face(c, f)[3])
            for a in np.unique(idx):
                g = idx == a
                if g.sum() < 9: continue
                b = g & (d < .33); b = b if b.sum() >= 4 else g; saida[i][f][a // w, a % w] = np.minimum(np.median(cor[b], 0) / som, 255)
    nome = {c["nome"]: i for i, c in enumerate(cubos)}
    for (n, f), (x0, y0, x1, y1) in RET.items():
        i = nome.get(n, nome.get(n + "_e")); T = saida[i][f]; h, w = T.shape[:2]; som = luz(face(cubos[i], f)[3])
        for y in range(h):
            for x in range(w):
                a, b, s, t = x0 + (x1 - x0) * x / w, x0 + (x1 - x0) * (x + 1) / w, y0 + (y1 - y0) * y / h, y0 + (y1 - y0) * (y + 1) / h; mx, my = (b - a) / 4, (t - s) / 4; r = ref[int(s + my):max(int(s + my) + 1, int(t - my)), int(a + mx):max(int(a + mx) + 1, int(b - mx))].reshape(-1, 3); T[y, x] = np.minimum(np.median(r, 0) / som, 255)
        k = w // 2; j = MEIO.get(n, 0)
        if j and f == "up": T[:, k - j:k + j] = T[:, k - j - 1:k - j]
        if not cubos[i]["lado"]: T[:, w - k:] = T[:, :k][:, ::-1]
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




P = lambda *cs: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in cs], float)
GENGIVA = P("8e3a44", "a94a54", "74303a"); CEU = P("5a2029", "6d2832"); DENTE = P("f1ede6", "dcd6cb"); GARRA = P("1a1c22", "262931", "343842"); PRETO, BRANCO = P("0a0b0e", "eceef0"); NARINA = P("2b4c59")[0]; SOLA = P("4c7c87", "426c77")
def paleta(v, n):
    k = v[np.argsort(lum(v))]; cent = k[(np.linspace(.01, .99, n) * (len(v) - 1)).astype(int)]
    for _ in range(60): g = ((v[:, None] - cent) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent, 0, 255)
def azulada(c): return c[..., 2] - c[..., 0] > 30
PATAS = ("braco", "antebraco", "mao", "coxa", "canela", "tarso", "pe"); CORPO = ("tronco", "guelras", "anca", "cauda1", "cauda2", "cauda3")
def pintar(m):
    am = amostrar(m); cubos = m.cubos; nome = {c["nome"]: i for i, c in enumerate(cubos)}; a = []
    for i, c in enumerate(cubos): a.append({f: T.copy() for f, T in (am[nome[c["nome"][:-2] + "_e"]] if c["lado"] else am[i]).items()})          # a de lado mostra o esquerdo
    v = np.concatenate([T.reshape(-1, 3) for x, c in zip(a, cubos) if c["tipo"] in ("pele", "fin") for T in x.values()]); v = v[~np.isnan(v[:, 0])]; v = v[np.ptp(v, axis=1) < 90]; s = azulada(v); azul, creme = paleta(v[s], 12), paleta(v[~s & (lum(v) > 130)], 6); m.azul, m.creme = azul, creme; saida = []
    def leva(T, so_azul=False): k = azulada(T) | so_azul; perto_ = lambda p: p[((T[..., None, :] - p) ** 2).sum(-1).argmin(-1)]; return np.where(k[..., None], np.where(azulada(T)[..., None], perto_(azul[:9] if so_azul else azul), azul[5]), perto_(creme))
    for i, c in enumerate(cubos):
        if c["lado"] == 1: saida.append(None); continue
        k = completa(a[i]) if c["tipo"] in ("pele", "fin") else None
        if k is None: k = {f: np.tile(azul[6], (*T.shape[:2], 1)) for f, T in a[i].items()}
        pele_azul = c["nome"][:-2] in PATAS or c["tipo"] == "fin"; F = {f: np.concatenate([leva(T, pele_azul), np.full((*T.shape[:2], 1), 255.0)], -1).round().astype(np.uint8) for f, T in k.items()}
        if not c["lado"]:
            F["east"] = F["west"][:, ::-1].copy()
            for f in ("north", "south", "down", "up"): T = F[f]; w = T.shape[1]; T[:, w - w // 2:] = T[:, :w // 2][:, ::-1]
        retoca(m, c, F); saida.append(F)
    for i, c in enumerate(cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida


def retoca(m, c, F):
    """O que é miúdo demais para a amostragem, o que a imagem não mostra e o que ela traz com defeito."""
    n = c["nome"][:-2] if c["lado"] else c["nome"]; t = c["tipo"]; A, C = m.azul, m.creme
    def tudo(cor, faces=FACES):
        for f in faces:
            T = F[f]
            for y in range(T.shape[0]):
                for x in range(T.shape[1]):
                    k = cor(f, x, y, T.shape[1], T.shape[0])
                    if k is not None: T[y, x, :3] = k
    borda = lambda x, w: x in (0, w - 1)
    if t == "dente": return tudo(lambda f, x, y, w, h: DENTE[0 if f in ("north", "west", "east") else 1])
    if t == "garra": return tudo(lambda f, x, y, w, h: GARRA[2 if f == "up" else 1 if f != "down" and y == 0 else 0])
    if t == "gengiva": return tudo(lambda f, x, y, w, h: CEU[(x + y) % 2] if f in ("up", "down") and 0 < x < w - 1 and y > 0 else GENGIVA[1 if (x + 2 * y) % 3 else 0])
    if t == "fin":
        i = int(n[-1])
        return tudo(lambda f, x, y, w, h: A[7] if f == "up" else A[3] if f in ("south", "down") else A[5] if f == "north" else None)
    if n in CORPO:          # as frentes e as costas repetem as fileiras do lado: azul em cima, creme embaixo, com manchas largas
        W = F["west"][..., :3].astype(float); claro = [(~azulada(W[y])).mean() > .4 for y in range(W.shape[0])]
        tudo(lambda f, x, y, w, h: (C[3 + (x // 3 + y) % 2] if claro[y] else A[5 + (x // 3 + y // 3) % 2]), ("north", "south"))
        tudo(lambda f, x, y, w, h: C[3] if borda(x, w) else C[4], ("down",))
    if n in ("focinho", "cranio"): tudo(lambda f, x, y, w, h: C[2] if borda(x, w) or n == "focinho" and y == h - 1 else CEU[(x + y) % 2], ("down",))
    if n in ("focinho", "cranio"):          # a luz da quina, na imagem, não é da pele
        T = F["west"]; k = ~azulada(T[:3].astype(float)); T[:3][k, :3] = A[6]; T[0, :, :3] = np.where(np.arange(T.shape[1])[:, None] % 4 < 2, A[6], A[7])
    if n == "cranio":
        F["west"][3, 1:3, :3] = PRETO, BRANCO; tudo(lambda f, x, y, w, h: A[6], ("north", "south"))
    if n == "focinho": F["west"][3, 0, :3] = NARINA; F["north"][3, 0, :3] = F["north"][3, -1, :3] = NARINA
    if n == "focinho": tudo(lambda f, x, y, w, h: A[7], ("south",))          # o degrau de trás, que aparece um fio acima do crânio
    if n in ("focinho", "cranio"): F["east"] = F["west"][:, ::-1].copy()
    if n == "queixo":
        tudo(lambda f, x, y, w, h: C[2] if borda(x, w) or y == h - 1 else CEU[(x + y) % 2], ("up",)); tudo(lambda f, x, y, w, h: C[3] if borda(x, w) else C[4], ("down",))
    if n in ("mao", "pe"): tudo(lambda f, x, y, w, h: SOLA[1] if y == 0 or borda(x, w) else SOLA[0], ("down",))
    if n in ("braco", "antebraco", "coxa", "canela", "tarso"):
        base = F["west"][..., :3].copy(); w1 = base.shape[1]          # por dentro e por trás, a mesma pele
        for f in ("south", "east") + (("north",) if n not in ("braco", "antebraco") else ()):
            T = F[f]
            for y in range(T.shape[0]):
                for x in range(T.shape[1]): T[y, x, :3] = base[y, (x + (f == "east")) % w1]
        F["up"][..., :3] = A[7]; F["down"][..., :3] = A[4]
