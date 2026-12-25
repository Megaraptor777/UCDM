"""
A pintura do Chupacabra: cada texel visto numa das vistas da imagem é a mediana dos pixels que cobre, sem a sombra que o Blockbench põe em cada face.
O que a imagem não mostra vem do outro lado do corpo, da face oposta ou da vizinha, numa paleta só. Olhos, narinas, boca, dentes, garras, espinhos,
orelhas, barriga, solas e palmas são pintados à mão.
"""
import os
import numpy as np
from PIL import Image
from modelo import AQUI, CHAO, U, Z0, rot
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
VISTA = dict(F=((-1, 0, 0), (0, 0, 1)), S=((0, 0, -1), (-1, 0, 0)), B=((1, 0, 0), (0, 0, -1))); FAIXA = dict(F=(20, 240), S=(240, 845), B=(850, 1070)); CENTRO = dict(F=131, S=Z0, B=958)
def da_imagem(v): return Camera(*VISTA[v], (0, 0, 0), CENTRO[v], CHAO, 1e5, U, 1344, 756)          # a imagem não tem perspectiva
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


# a vista de cima está noutra escala: onde cai o tampo de cada caixa do dorso (x0, y0, x1, y1), com o focinho para o alto
TAMPO = dict(focinho=(1179, 57, 1224, 108), cranio=(1170, 108, 1234, 172), nuca=(1177, 172, 1227, 210), pescoco=(1170, 207, 1234, 252), torax=(1151, 252, 1253, 355), ventre2=(1161, 355, 1243, 420), ventre=(1161, 372, 1243, 432), quadril=(1161, 431, 1243, 506), cauda1=(1179, 506, 1224, 575), cauda2=(1186, 575, 1218, 640), cauda3=(1186, 590, 1218, 637), cauda4=(1194, 642, 1210, 690))
def amostrar(m):
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); halo = engorda(fundo(ref), 1); cubos = m.cubos
    saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]; soma = [{f: np.zeros(tamanho(c["tex"], f)[::-1]) for f in FACES} for c in cubos]
    for v in VISTA:
        _, dono, lado, uv = tracar(da_imagem(v), cubos); D = dono * 6 + lado; borda = np.zeros(D.shape, bool); h, w = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]; borda[:, 1:] |= h; borda[:, :-1] |= h; borda[1:] |= w; borda[:-1] |= w
        x0, x1 = FAIXA[v]; dono[:, :x0] = -1; dono[:, x1:] = -1
        for i, c in enumerate(cubos):
            for k, f in enumerate(FACES):
                s = (dono == i) & (lado == k) & ~borda
                if s.sum() < 6 or f == "up" and c["nome"] in TAMPO: continue
                w, h = tamanho(c["tex"], f); q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w + cel[:, 0]; ys, xs = np.nonzero(s); bom = ~halo[ys, xs]; idx, d, cor = idx[bom], d[bom], ref[ys[bom], xs[bom]]; som = luz(face(c, f)[3])
                for a in np.unique(idx):
                    g = idx == a
                    if g.sum() < 8: continue
                    b = g & (d < .33); b = b if b.sum() >= 4 else g; y, x = a // w, a % w
                    if g.sum() > soma[i][f][y, x]: saida[i][f][y, x] = np.minimum(np.median(cor[b], 0) / som, 255); soma[i][f][y, x] = g.sum()
    for i, c in enumerate(cubos):
        if c["nome"] not in TAMPO: continue
        x0, y0, x1, y1 = TAMPO[c["nome"]]; T = saida[i]["up"]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                a, b, s, t = x0 + (x1 - x0) * x / w, x0 + (x1 - x0) * (x + 1) / w, y0 + (y1 - y0) * y / h, y0 + (y1 - y0) * (y + 1) / h; T[y, x] = np.minimum(np.median(ref[round(s + 2):round(t - 2), round(a + 2):round(b - 2)].reshape(-1, 3), 0) / luz(np.array([0, 1, 0])), 255)
        if c["nome"] not in ("focinho", "cranio"):          # no meio a imagem mostra os espinhos, não a pele; e os dois lados são iguais
            k = w // 2
            for y in range(h): T[y, k] = T[y, k - 1] if w % 2 else T[y, k]
        T[:, w - w // 2:] = T[:, :w // 2][:, ::-1]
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
BEGE = ((150, 122, 94), (136, 109, 83), (122, 97, 73)); PELE = ((104, 38, 41), (92, 32, 35), (80, 27, 30)); COURO = ((74, 26, 30), (62, 22, 26), (50, 18, 22)); GENGIVA = ((158, 24, 20), (134, 18, 16)); CEU = ((118, 18, 26), (96, 12, 22)); LINGUA = ((176, 58, 62), (150, 44, 50))
DENTE = ((246, 246, 244), (226, 226, 224)); GARRA = ((44, 48, 47), (32, 35, 35), (23, 25, 25)); ESPINHO = ((84, 50, 58), (68, 40, 47), (50, 29, 35)); LISTRA = ((60, 36, 38), (50, 30, 32)); OLHO = dict(W=(255, 255, 255), K=(6, 4, 5), S=(48, 14, 18), s=(62, 20, 24))
def pintar(m, am=None):
    am = am or amostrar(m); cubos = m.cubos; nome = {c["nome"]: i for i, c in enumerate(cubos)}; a = []
    for i, c in enumerate(cubos):
        a.append({f: T.copy() for f, T in am[i].items()})
        if c["lado"]:
            j = nome[c["nome"][:-2] + ("_e" if c["lado"] == 1 else "_d")]
            for f, T in a[i].items(): v = np.isnan(T[..., 0]); T[v] = am[j][TROCA.get(f, f)][:, ::-1][v]
    v = np.concatenate([T.reshape(-1, 3) for x, c in zip(a, cubos) if c["tipo"] == "pele" for T in x.values()]); v = v[~np.isnan(v[:, 0])]; P = paleta(v, 40); saida = []
    for i, c in enumerate(cubos):
        k = completa(a[i]) if c["tipo"] == "pele" else None
        if k is None: k = {f: np.array([[PELE[1]] * T.shape[1]] * T.shape[0], float) for f, T in a[i].items()}
        saida.append({f: np.concatenate([P[((T[..., None, :] - P) ** 2).sum(-1).argmin(-1)], np.full((*T.shape[:2], 1), 255.0)], -1).round().astype(np.uint8) for f, T in k.items()})
    for i, c in enumerate(cubos):          # as duas metades do corpo são iguais: o lado esquerdo copia o direito
        if c["lado"] == -1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_d"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
        elif c["lado"] == 0 and c["tipo"] == "pele":
            saida[i]["west"] = saida[i]["east"][:, ::-1].copy()
            for f in ("north", "south", "down"): T = saida[i][f]; w = T.shape[1]; T[:, w - w // 2:] = T[:, :w // 2][:, ::-1]
    for i, c in enumerate(cubos):
        if c["lado"] != -1: retoca(c, saida[i])
        else: saida[i] = {f: saida[nome[c["nome"][:-2] + "_d"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida


def retoca(c, F):
    """O que é miúdo demais para a amostragem, o que a imagem não mostra e o que ela traz com defeito."""
    n = c["nome"][:-2] if c["lado"] else c["nome"]
    def tudo(cor, faces=FACES):
        for f in faces:
            T = F[f]
            for y in range(T.shape[0]):
                for x in range(T.shape[1]): T[y, x, :3] = cor(f, x, y, T.shape[1], T.shape[0])
    manchas = lambda tons, k=2: lambda f, x, y, w, h: tons[((x // 2) * 2 + (y // 2) * 3 + (x // 4) * (y // 3)) % k]
    if c["tipo"] == "dente": tudo(lambda f, x, y, w, h: DENTE[0]); return
    if c["tipo"] == "garra": tudo(lambda f, x, y, w, h: GARRA[0 if f == "up" else 2 if f == "down" or y else 1]); return
    if c["tipo"] == "espinho": tudo(lambda f, x, y, w, h: ESPINHO[0 if f == "up" else 2 if f == "down" else min(2, y // 2)]); return
    if n.startswith("orelha"): tudo(lambda f, x, y, w, h: ESPINHO[0 if y == 0 else 1] if n != "orelha" or f == "up" or f in ("west", "east", "north", "south") and y < 1 + (f == "west") else PELE[1] if f in ("east", "north") else COURO[1]); return
    if n in ("ventre", "ventre2", "torax", "pescoco", "nuca", "bochecha", "queixo", "quadril", "cauda1", "cauda2", "cauda3"): tudo(lambda f, x, y, w, h: BEGE[2 if y % 3 == 0 else (x // 2 + y // 3) % 2], ("down",))
    if n in ("braco", "cotovelo", "ante", "coxa", "joelho", "canela", "tarso", "cauda4"): tudo(manchas(COURO), ("down",))
    if n.startswith("dedo") or n in ("polegar", "palma"): tudo(lambda f, x, y, w, h: (112, 42, 45) if f == "up" else PELE[0 if y == 0 else 1])          # miúdos demais: a amostragem pega o preto da garra vizinha
    if n in ("mao", "palma", "pe") or n.startswith("dedo") or n == "polegar": tudo(lambda f, x, y, w, h: COURO[1 if x in (0, w - 1) else 0], ("down",))
    if n == "focinho": tudo(manchas(CEU), ("down",)); F["north"][:, :, :3] = [[OLHO["K"] if x in (1, 3) and y == 1 else OLHO["S"] if x != 2 and y < 2 else GENGIVA[x % 2] if y == 3 else PELE[1] for x in range(5)] for y in range(4)]; F["east"][:2, -1, :3] = OLHO["S"]; F["west"][:2, 0, :3] = OLHO["S"]
    if n == "queixo": tudo(lambda f, x, y, w, h: LINGUA[y % 2] if 0 < x < w - 1 and y > 1 else CEU[0], ("up",)); F["north"][0, :, :3] = GENGIVA[1]; F["north"][1, :, :3] = BEGE[1]
    if n == "bochecha": tudo(manchas(CEU), ("up", "north"))
    if n == "cranio":
        for y, l in enumerate((".......", "..sSSs.", "..SKWKS", "..sSSSs")):
            for x, k in enumerate(l):
                if k in OLHO: F["east"][y, x, :3] = F["west"][y, 6 - x, :3] = OLHO[k]
