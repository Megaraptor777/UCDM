"""
A pintura dos macacos: cada texel visto numa das três vistas da imagem é a mediana dos pixels que cobre, sem a sombra que o Blockbench põe em cada face.
O que a imagem não mostra vem do outro lado do corpo, da face oposta ou da face vizinha. Boca e língua são carimbadas. No fim, uma paleta só.
"""
import os
import numpy as np
from PIL import Image
from modelo import AQUI, U, rot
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
VISTA = dict(F=((-1, 0, 0), (0, 0, 1)), S=((0, 0, -1), (-1, 0, 0)), B=((1, 0, 0), (0, 0, -1))); FAIXA = dict(F=(0, 500), S=(500, 1018), B=(1000, 1475))
def da_imagem(m, v):
    di, fr = (np.array(k, float) for k in VISTA[v]); a = np.radians(m.cam["inc"]); f = fr * np.cos(a) - np.array([0, 1, 0]) * np.sin(a); cx, cy = m.cam[v]; return Camera(di, f, m.p(0, 0, 0), cx, cy, m.cam["D"] / U, U, 2000, 1125)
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


def amostrar(m):
    ref = np.array(Image.open(os.path.join(AQUI, m.nome + "_ref.png")).convert("RGB")).astype(float); halo = engorda(fundo(ref), 2); cubos = m.cubos
    saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]; soma = [{f: np.zeros(tamanho(c["tex"], f)[::-1]) for f in FACES} for c in cubos]
    for v in VISTA:
        _, dono, lado, uv = tracar(da_imagem(m, v), cubos); D = dono * 6 + lado; borda = np.zeros(D.shape, bool)
        for k in (0, 1):
            h, w = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]; borda[:, 1 + k:] |= h[:, :h.shape[1] - k]; borda[:, :-1 - k] |= h[:, k:]; borda[1 + k:] |= w[:w.shape[0] - k]; borda[:-1 - k] |= w[k:]
        x0, x1 = FAIXA[v]; dono[:, :x0] = -1; dono[:, x1:] = -1
        for i, c in enumerate(cubos):
            for k, f in enumerate(FACES):
                s = (dono == i) & (lado == k) & ~borda
                if s.sum() < 6: continue
                w, h = tamanho(c["tex"], f); q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w + cel[:, 0]; dx, dy = c["desvio"].get(v, (0, 0)); ys, xs = np.nonzero(s); ys, xs = np.clip(np.round(ys + dy).astype(int), 0, 1124), np.clip(np.round(xs + dx).astype(int), 0, 1999); bom = ~halo[ys, xs]; idx, d, cor = idx[bom], d[bom], ref[ys[bom], xs[bom]]; som = luz(face(c, f)[3])
                for a in np.unique(idx):
                    g = idx == a
                    if g.sum() < 12: continue
                    b = g & (d < .33); b = b if b.sum() >= 6 else g; y, x = a // w, a % w
                    if g.sum() > soma[i][f][y, x]: saida[i][f][y, x] = np.minimum(np.median(cor[b], 0) / som, 255); soma[i][f][y, x] = g.sum()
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


BOCA = dict(killer_kazuo=((16, 12, 13), (30, 18, 20)), berinkong=((22, 4, 8), (40, 8, 12))); LINGUA = ((172, 52, 44), (150, 40, 38))
def paleta(v, n):
    k = v[np.argsort(lum(v) + 1.5 * (v[:, 0] - v[:, 1]))]; cent = k[(np.linspace(.004, .996, n) * (len(v) - 1)).astype(int)]
    for _ in range(80): g = ((v[:, None] - cent) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent, 0, 255)
def pintar(m, am=None):
    am = am or amostrar(m); cubos = m.cubos; nome = {c["nome"]: i for i, c in enumerate(cubos)}; a = []
    for i, c in enumerate(cubos):
        a.append({f: T.copy() for f, T in am[i].items()})
        if c["lado"]:
            j = nome[c["nome"][:-2] + ("_e" if c["lado"] == 1 else "_d")]
            for f, T in a[i].items(): v = np.isnan(T[..., 0]); T[v] = am[j][TROCA.get(f, f)][:, ::-1][v]
    v = np.concatenate([T.reshape(-1, 3) for x, c in zip(a, cubos) if c["tipo"] == "pele" for T in x.values()]); v = v[~np.isnan(v[:, 0])]; P = paleta(v, 40); saida = []; om = am[nome["ombro_d"]]["north"].reshape(-1, 3); om = om[~np.isnan(om[:, 0])]; om = om[np.argsort(lum(om))]; tons = [om[int(q * len(om))] for q in (.45, .2, .7)]
    for i, c in enumerate(cubos):
        k = completa(a[i]) if c["tipo"] == "pele" else None
        if k is None:
            if c["tipo"] == "pele": print("sem amostra:", c["nome"])
            A, B = LINGUA if c["tipo"] == "lingua" else BOCA[m.nome]; k = {f: np.array([[A if (x + y) % 3 or c["tipo"] == "boca" and y == 0 else B for x in range(T.shape[1])] for y in range(T.shape[0])], float) for f, T in a[i].items()}; saida.append({f: np.concatenate([T, np.full((*T.shape[:2], 1), 255.0)], -1).astype(np.uint8) for f, T in k.items()}); continue
        saida.append({f: np.concatenate([P[((T[..., None, :] - P) ** 2).sum(-1).argmin(-1)], np.full((*T.shape[:2], 1), 255.0)], -1).round().astype(np.uint8) for f, T in k.items()}); retoca(m.nome, c, saida[-1], tons)
    return saida


def retoca(nome, c, F, P):
    """O que é miúdo demais para a amostragem ou que a imagem traz com defeito."""
    def carimba(f, mapa, x0, y0, cores):
        for y, l in enumerate(mapa):
            for x, k in enumerate(l):
                if k in cores: F[f][y0 + y, x0 + x, :3] = cores[k]
    n = c["nome"]
    def pelo(f, so=None):
        T = F[f]
        for y in range(T.shape[0]):
            for x in range(T.shape[1]):
                if so is None or so(T[y, x, :3].astype(float)): T[y, x, :3] = P[(x * 2 + y * 3 + x * y) % 3]
    def sola(tons, pontas=None):
        """A sola da mão ou do pé, de trás (linha 0) para a frente: calcanhar claro, cava mais escura e, separados por uma dobra, os dedos com as `pontas` por baixo."""
        T = F["down"]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w): b = h - 1 - y; T[y, x, :3] = pontas[x] if b == 0 and pontas else tons[0] if b < 2 else tons[2] if b == 2 else tons[1] if 0 < x < w - 1 and y > 0 else tons[0]
    def forro(f="down"):
        """Pelo por baixo, em manchas largas: sem o pontilhado, que de perto parecia sujeira."""
        T = F[f]
        for y in range(T.shape[0]):
            for x in range(T.shape[1]): T[y, x, :3] = P[((x // 2) * 2 + (y // 2) * 3 + (x // 4) * (y // 3)) % 2]
    base = n[:-2] if c["lado"] else n
    if base in ("ombro", "braco", "ante", "coxa", "canela", "cabeca", "cranio", "crista", "rosto", "sobr", "garupa", "abdome", "pescoco", "nuca") and not (nome == "berinkong" and base == "sobr"): forro()
    if nome == "killer_kazuo":
        if base in ("focinho", "queixo", "pulso", "polegar"): T = F["down"]; T[:, :, :3] = [[CARNE[(x // 2 + y // 2) % 2] for x in range(T.shape[1])] for y in range(T.shape[0])]
        if base == "mao": sola(CARNE, [UNHA[1] if (x if c["lado"] == 1 else 5 - x) % 2 == 0 else CARNE[1] for x in range(5, -1, -1)])
        if base == "pe": sola(CARNE, [UNHA[1] if k == "K" else CARNE[1] for k in UNHAS])
        if n == "cabeca": carimba("north", ("RK.KR",), 2, 3, dict(R=OLHO, K=(8, 4, 4))); pelo("up", lambda c: c[1] > .5 * c[0])
        if n.startswith("pe_"):
            for f in ("west", "east", "up"): pelo(f)
            cor = dict(K=UNHA[0], P=CARNE[0]); carimba("north", (UNHAS,) * 2, 0, 0, cor); carimba("up", (UNHAS,), 0, 0, cor); carimba("west", ("K",) * 2, 0, 0, cor); carimba("east", ("K",) * 2, 7, 0, cor)
        if n == "focinho": carimba("north", (".K.K.", ".k.k."), 0, 0, dict(K=(52, 34, 36), k=(86, 58, 62)))
        if n == "torax" or n == "peito":           # a imagem mistura aqui o cinza do peito
            for f in FACES:
                if n == "torax": pelo(f, lambda c: c[1] > .5 * c[0])
                elif f not in ("north", "down"): pelo(f)
        if n == "torax":                           # o peito continua por baixo: é ele que aparece quando ele se empina
            F["down"][:, :, :3] = [[P[(x * 2 + y * 3 + x * y) % 3] if x < 2 or x > 12 else CARNE[2] if x == 7 or y in (4, 9) else CARNE[(x // 2 + y // 2) % 2] for x in range(15)] for y in range(12)]
        if n == "quadril" or n == "barriga": T = F["down"]; T[:, :, :3] = [[CARNE[(x // 2 + y // 2) % 2] for x in range(T.shape[1])] for y in range(T.shape[0])]
        if n == "torax": F["south"][-3:, 2:13, :3] = CARNE[1]
        if n == "peito": F["down"][:, :, :3] = [[CARNE[1 if x in (5, 6) else (x // 3) % 2] for x in range(12)] for y in range(4)]
        if n.startswith("mao"): F["north"][:, :, :3] = [[UNHA[y] if (x if c["lado"] == 1 else 5 - x) % 2 == 0 else CARNE[(x // 2 + y) % 2] for x in range(6)] for y in range(2)]; F["south"][:, :, :3] = [[CARNE[(x + y) % 2] for x in range(6)] for y in range(2)]
    else:
        LILAS = ((132, 80, 134), (116, 68, 120), (94, 54, 100))
        if base in ("mao", "pe"): sola(LILAS)
        if base in ("pulso", "polegar", "halux", "focinho", "queixo", "canto"): F["down"][:, :, :3] = LILAS[1]
        if n == "cranio": carimba("north", ("WWKK....KKWW",) * 2, 3, 6, dict(W=(250, 250, 250), K=(14, 6, 16)))
        if n == "nariz": carimba("north", ("N.N",), 0, 0, dict(N=(56, 22, 56)))
        if n == "torax": forro()
        if n == "garupa":
            meio = F["south"][:-3].copy(); [forro(f) for f in ("west", "east", "up", "south")]; F["south"][:-3] = meio   # a borda de baixo vinha com riscos claros
        if n in ("torax", "abdome"): pelo("up")
        if n.startswith("pe_"):
            # três dedos lilases separados por vãos escuros, com o hálux ao lado; do peito do pé para trás é pelo
            for f in ("west", "east", "up", "south"): forro(f)
            dedo, vao = ((160, 100, 164), (140, 84, 144), (112, 66, 116)), (62, 32, 70)
            F["north"][:, :, :3] = [[vao if x % 2 else dedo[y] for x in range(5)] for y in range(3)]
            F["up"][:2, :, :3] = [[vao if x % 2 else dedo[y] for x in range(5)] for y in (0, 1)]
            F["west"][:, :2, :3] = [[dedo[y]] * 2 for y in range(3)]; F["east"][:, -2:, :3] = [[dedo[y]] * 2 for y in range(3)]
        if base == "halux":
            for f in ("north", "south", "west", "east", "up"): T = F[f]; T[:, :, :3] = [[(150, 92, 154) if y == 0 else (122, 72, 126)] * T.shape[1] for y in range(T.shape[0])]
        PELE = ((150, 92, 154), (134, 80, 138), (118, 70, 122))
        if base == "mao":                          # a pele dá a volta na mão inteira; na frente ficam os dedos da imagem
            for f in ("west", "east", "south"): T = F[f]; T[:, :, :3] = [[PELE[y] for x in range(T.shape[1])] for y in range(T.shape[0])]
            F["south"][:, 0, :3] = F["south"][:, -1, :3] = PELE[2]; F["up"][:, :, :3] = PELE[0]
        if base == "pulso":                        # o pelo do antebraço acaba em pontas curtas, iguais dos quatro lados
            for f in ("north", "south", "west", "east"): forro(f); T = F[f]; h, w = T.shape[:2]; T[h - 1, :, :3] = PELE[1]; T[h - 2, 1:w:2, :3] = PELE[1]
            forro("up")
        if base == "polegar":
            for f in ("north", "south", "west", "east", "up"): T = F[f]; T[:, :, :3] = [[PELE[0 if y < 2 else 1]] * T.shape[1] for y in range(T.shape[0])]
OLHO = (255, 0, 0); UNHA = ((48, 32, 34), (38, 24, 26)); CARNE = ((138, 96, 100), (126, 86, 90), (104, 68, 72)); UNHAS = "KPKPK"
