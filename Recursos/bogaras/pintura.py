"""
A pintura do Bogaras: cada texel visto na vista de lado da imagem é a mediana dos pixels que cobre, sem a sombra que o Blockbench põe em cada face; as
frentes do pescoço e do peito e o alto do dorso vêm das vistas de frente e de trás (RET). O que a imagem não mostra vem do outro lado do corpo ou da face
vizinha, numa paleta só. Olhos, boca, dentes, garras, dedos, nadadeiras, barriga e solas são pintados à mão; as manchas elétricas têm cor própria.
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
def da_imagem(): return Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 1e5, U, 1130, 860)          # o lado esquerdo dele; a imagem não tem perspectiva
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


# onde estão, nas vistas de frente e de trás, as faces que a de lado não mostra: (x0, y0, x1, y1), todas simétricas
RET = {("focinho", "north"): (210, 311, 271, 355), ("pescoco", "north"): (207, 452, 275, 531), ("gola2", "north"): (202, 537, 281, 584), ("gola", "north"): (195, 592, 288, 628), ("peito", "up"): (1217, 531, 1348, 556), ("lombo", "up"): (1223, 565, 1341, 580), ("anca", "up"): (1232, 588, 1334, 606),
       ("cauda1", "up"): (1244, 615, 1321, 638), ("cauda2", "up"): (1257, 646, 1308, 662), ("cauda3", "up"): (1260, 662, 1304, 681), ("pescoco", "south"): (1251, 424, 1315, 482), ("nuca", "up"): (1254, 402, 1312, 421), ("gola2", "south"): (1247, 486, 1318, 508), ("focinho", "up"): (1255, 336, 1311, 342), ("cranio", "up"): (1255, 357, 1311, 397)}
MANCHAS = ((628, 518), (636, 520), (648, 524), (618, 583), (690, 528), (683, 536), (681, 545), (712, 544), (705, 556), (728, 551), (728, 561), (736, 561), (752, 556), (750, 564), (748, 572), (747, 580), (739, 587), (732, 592), (732, 599), (779, 569), (779, 577), (795, 566), (795, 574), (814, 574), (814, 582), (831, 574), (831, 583), (872, 588), (872, 595), (909, 594), (550, 394), (556, 401))
def amostrar(m):
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); halo = engorda(fundo(ref), 1)[:860, :1130]; fiel = Modelo(True).cubos; cubos = m.cubos
    saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]
    _, dono, lado, uv = tracar(da_imagem(), fiel); D = dono * 6 + lado; borda = np.zeros(D.shape, bool); h, w = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]; borda[:, 1:] |= h; borda[:, :-1] |= h; borda[1:] |= w; borda[:-1] |= w
    for i, c in enumerate(fiel):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k) & ~borda
            if s.sum() < 6: continue
            w, h = tamanho(cubos[i]["tex"], f); q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w + cel[:, 0]; ys, xs = np.nonzero(s); bom = ~halo[ys, xs]; idx, d, cor = idx[bom], d[bom], ref[ys[bom], xs[bom]]; som = luz(face(c, f)[3])
            for a in np.unique(idx):
                g = idx == a
                if g.sum() < 9: continue
                b = g & (d < .33); b = b if b.sum() >= 4 else g; saida[i][f][a // w, a % w] = np.minimum(np.median(cor[b], 0) / som, 255)
    for x, y in MANCHAS:          # as manchas elétricas, texel por texel
        i = dono[y, x]
        if i >= 0 and lado[y, x] == 2: w, h = tamanho(cubos[i]["tex"], "west"); u, v = uv[y, x]; saida[i]["west"][int(v * h), int(u * w)] = MANCHA[1]
    nome = {c["nome"]: i for i, c in enumerate(cubos)}
    for (n, f), (x0, y0, x1, y1) in RET.items():
        T = saida[nome[n]][f]; h, w = T.shape[:2]; som = luz(face(cubos[nome[n]], f)[3])
        for y in range(h):
            for x in range(w):
                a, b, s, t = x0 + (x1 - x0) * x / w, x0 + (x1 - x0) * (x + 1) / w, y0 + (y1 - y0) * y / h, y0 + (y1 - y0) * (y + 1) / h; mx, my = min(1.5, (b - a) / 4), min(1.5, (t - s) / 4); r = ref[int(s + my):max(int(s + my) + 1, int(t - my)), int(a + mx):max(int(a + mx) + 1, int(b - mx))].reshape(-1, 3); T[y, x] = np.minimum(np.median(r, 0) / som, 255)
        k = w // 2
        if f == "up" and n not in ("focinho", "cranio", "nuca"): T[:, k - 1:k + 1] = T[:, k - 2:k - 1]          # no meio a imagem mostra as nadadeiras de trás
        T[:, w - k:] = T[:, :k][:, ::-1]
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
VENTRE = ((132, 172, 172), (112, 150, 152), (94, 130, 134)); AZUL = ((74, 148, 176), (60, 126, 152), (48, 104, 128), (38, 84, 106)); FUNDO = ((34, 72, 92), (27, 58, 76), (21, 46, 62)); MEMBRANA = ((134, 194, 194), (116, 174, 176), (98, 152, 156)); RAIO = ((44, 84, 108), (34, 66, 88)); NADA = ((104, 164, 170), (84, 142, 152))
CEU = ((30, 54, 76), (22, 40, 58)); BAIXO = ((66, 130, 156), (54, 110, 134)); DENTE = ((226, 218, 210), (206, 194, 186)); GARRA = ((150, 178, 172), (122, 150, 146), (100, 126, 124)); MANCHA = ((92, 236, 214), (62, 206, 188), (48, 176, 164)); LISTRA = (22, 30, 40); OLHO = dict(K=(8, 10, 14), G=(74, 240, 222), g=(44, 190, 178), S=(40, 86, 106))
def eh_mancha(c): return (np.asarray(c, float) == MANCHA[1]).all(-1)
def esverdeada(c): return (c[..., 1] > .925 * c[..., 2]) & (c[..., 1] > 1.8 * c[..., 0]) & (c[..., 1] > 118)          # as que a amostragem pegou pela metade
CORPO = ("peito", "lombo", "anca", "cauda1", "cauda2", "cauda3", "nuca")
def pintar(m, am=None):
    am = am or amostrar(m); cubos = m.cubos; nome = {c["nome"]: i for i, c in enumerate(cubos)}; a = []
    for i, c in enumerate(cubos): a.append({f: T.copy() for f, T in (am[nome[c["nome"][:-2] + "_e"]] if c["lado"] else am[i]).items()})          # a de lado mostra o esquerdo
    v = np.concatenate([T.reshape(-1, 3) for x, c in zip(a, cubos) if c["tipo"] == "pele" for T in x.values()]); v = v[~np.isnan(v[:, 0])]; v = v[~esverdeada(v)]; P = paleta(v, 44); saida = []
    for i, c in enumerate(cubos):
        marca = {f: eh_mancha(np.nan_to_num(T)) for f, T in a[i].items()} if c["nome"] in CORPO else {}
        for f, k in marca.items(): a[i][f][k] = np.nan          # as manchas não se espalham para as faces vizinhas
        k = completa(a[i]) if c["tipo"] == "pele" else None
        if k is None: k = {f: np.array([[AZUL[2]] * T.shape[1]] * T.shape[0], float) for f, T in a[i].items()}
        F = {f: np.concatenate([P[((T[..., None, :] - P) ** 2).sum(-1).argmin(-1)], np.full((*T.shape[:2], 1), 255.0)], -1).round().astype(np.uint8) for f, T in k.items()}
        for f, k in marca.items(): F[f][k, :3] = MANCHA[1]
        if not c["lado"]:
            F["east"] = F["west"][:, ::-1].copy()
            for f in ("north", "south", "down", "up"): T = F[f]; w = T.shape[1]; T[:, w - w // 2:] = T[:, :w // 2][:, ::-1]
        saida.append(F)
    for i, c in enumerate(cubos):
        if c["lado"] != 1: retoca(c, saida[i])
    for i, c in enumerate(cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida


def retoca(c, F):
    """O que é miúdo demais para a amostragem, o que a imagem não mostra e o que ela traz com defeito."""
    n = c["nome"][:-2] if c["lado"] else c["nome"]; t = c["tipo"]
    def tudo(cor, faces=FACES):
        for f in faces:
            T = F[f]
            for y in range(T.shape[0]):
                for x in range(T.shape[1]):
                    k = cor(f, x, y, T.shape[1], T.shape[0])
                    if k is not None: T[y, x, :3] = k
    if t == "dente": tudo(lambda f, x, y, w, h: DENTE[0 if f in ("north", "up") or y == 0 else 1]); return
    if t == "garra": tudo(lambda f, x, y, w, h: GARRA[min(y, 2) if h > 1 else 1]); return
    if t == "raio": tudo(lambda f, x, y, w, h: RAIO[0 if f in ("up", "west", "east") and x < w - 1 else 1]); return
    if t == "dedo": tudo(lambda f, x, y, w, h: AZUL[2] if h > 1 and y < h * .35 else AZUL[3] if h > 1 and y < h * .75 else FUNDO[0]); return
    if t == "membrana":
        k = int(n[-1])
        if n.startswith("aba"): tudo(lambda f, x, y, w, h: MEMBRANA[2 if x == 0 and f == "west" or x == w - 1 and f == "east" else 0 if (x + y + k) % 3 else 1])
        else: tudo(lambda f, x, y, w, h: MEMBRANA[2 if k < 2 else 1 if k < 4 else 0])
        return
    if t == "leque":
        if n.startswith("guelra"): k = int(n[-1]); tudo(lambda f, x, y, w, h: (lambda u: MEMBRANA[0] if u >= w - 1 else MEMBRANA[1] if u >= w - 3 else (FUNDO[0], RAIO[0], MEMBRANA[2], FUNDO[0])[k])(x if f == "west" else w - 1 - x if f == "east" else 0) if w > 1 else MEMBRANA[1] if f == "south" else RAIO[0])
        else: tudo(lambda f, x, y, w, h: FUNDO[0] if n == "barba0" and y < h - 1 else VENTRE[2] if y < h - 1 else MEMBRANA[2])
        return
    if t == "fin":
        i = int(n[-2:]) if n[-2:].isdigit() else 0
        def pele(f, x, y, w, h):
            u = x if f in ("west", "up") else w - 1 - x          # da borda da frente para a de trás
            if n == "leque_m": return NADA[1]
            if f in ("north",): return FUNDO[0]
            if f in ("south",): return NADA[0]
            k = 1 + (w > 6); ponta = i >= len(LISTAS[n[:-2]]) - 1
            if u < k or ponta: return FUNDO[0 if u % 2 else 1]
            if i % 3 == 1 and k < u < w - 1 and (u - i // 3) % 4 < 2: return RAIO[0]
            return AZUL[3] if u <= k + (w > 7) else NADA[1] if u < w - 2 else NADA[0]
        tudo(pele); return
    listrado = lambda f, x, y, w, h: VENTRE[2] if y % 3 == 0 and 0 < x < w - 1 else VENTRE[1 if x in (0, 1, w - 2, w - 1) else 0]
    if n in ("peito", "lombo", "anca", "cauda1", "cauda2", "cauda3", "cauda4", "gola", "gola2", "garganta", "pescoco"): tudo(listrado, ("down",))
    if n == "garganta": tudo(lambda f, x, y, w, h: VENTRE[2 if y % 3 == 0 and x in (1, 2, w - 2, w - 3) else 1 if x in (0, w - 1) else 0], ("down", "north"))
    if n == "peito":          # a moldura clara em volta do pescoço
        tudo(lambda f, x, y, w, h: VENTRE[0] if y >= h - 5 else AZUL[1] if x in (0, w - 1) else AZUL[2 if (x // 2 + y // 3) % 2 else 1], ("north",))
        tudo(lambda f, x, y, w, h: AZUL[2 if (x // 3 + y // 3) % 2 else 3], ("south",))
    if n == "cranio":
        for y, l in enumerate(("SSSSS.", "SKGKSS", ".KKgg.", ".aaaaa")):
            for x, k in enumerate(l):
                if k == "a": F["west"][y + 1, x, :3] = F["east"][y + 1, 9 - x, :3] = AZUL[2]
                if k in OLHO: F["west"][y + 1, x, :3] = F["east"][y + 1, 9 - x, :3] = OLHO[k]
        tudo(lambda f, x, y, w, h: CEU[(x + y) % 2 if y < 2 else 1] if 0 < x < w - 1 else AZUL[3], ("down",))
    if n == "focinho":
        tudo(lambda f, x, y, w, h: CEU[y % 2] if 0 < x < w - 1 else AZUL[3], ("down",))
        tudo(lambda f, x, y, w, h: AZUL[0] if y < 1 or x in (0, w - 1) and y < h - 1 else FUNDO[0] if y == h - 1 and x % 2 == 0 else AZUL[2] if x in (1, w - 2) and y < 2 else AZUL[1], ("north",))
    if n in ("cranio", "focinho", "nuca"): tudo(lambda f, x, y, w, h: AZUL[2 if x in (0, w - 1) else 0 if x in (w // 2 - 1, w // 2 - w % 2) and y % 5 else 1], ("up",))
    if n in ("queixo", "bochecha"):
        tudo(lambda f, x, y, w, h: AZUL[2] if x in (0, w - 1) or f == "up" and n == "queixo" and y == 0 else BAIXO[y % 2], ("up",)); tudo(lambda f, x, y, w, h: VENTRE[2 if x in (0, w - 1) or y % 4 == 3 else 1], ("down",))
        if n == "queixo": tudo(lambda f, x, y, w, h: AZUL[3] if y == 0 else FUNDO[0] if y == 1 and x % 2 else VENTRE[1 if y < 3 else 2], ("north",))
    if n.startswith(("coxa", "canela", "palma")):          # claras no alto, escuras perto do pé; por dentro e atrás, a mesma pele
        w1, h1 = F["west"].shape[1], F["west"].shape[0]; base = F["west"][:, :, :3].copy()
        for f in ("north", "south", "east"):
            T = F[f]
            for y in range(T.shape[0]):
                for x in range(T.shape[1]): T[y, x, :3] = base[y, (x * 2 + (f == "east")) % w1] * (1 if f != "east" else .93)
        F["up"][..., :3] = AZUL[1]; F["down"][..., :3] = AZUL[2] if n.startswith("coxa") else AZUL[3] if n.startswith("canela") else VENTRE[2]
from modelo import DORSAL, LEQUE, LEQUE2, VENTRAL
LISTAS = dict(dorsal=DORSAL, ventral=VENTRAL, leque_a=LEQUE, leque_b=LEQUE2)
