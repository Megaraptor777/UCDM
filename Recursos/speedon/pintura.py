"""
A pintura do Speedon: cada texel visto no perfil da imagem é a mediana dos pixels que cobre, sem a sombra que ela tem em cada face; as frentes, o alto e a nuca
vêm das vistas de frente e de cima (RET). O que a imagem não mostra continua as faces vizinhas. O dourado e o creme viram duas paletas curtas; as linhas azuis,
os olhos, as narinas, a boca, os dentes, as unhas, as garras, a barriga e as solas são acertados à mão. As plumas saem do desenho em PLUMAS. O lado direito é
o espelho do esquerdo.
"""
import os
import numpy as np
from PIL import Image
from modelo import AQUI, CHAO, PLUMAS, U, Z0, Modelo, rot
from peles import LADO as PELE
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
def da_imagem(): return Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 1e5, U, 2000, 1125)          # o lado esquerdo dele; a imagem quase não tem perspectiva
def girada(guinada, altura, L, A, esc, alvo, D=170):
    """guinada 0 = de frente; positiva mostra o lado direito dele."""
    g, e = np.radians([-guinada, altura]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); return Camera(di / np.linalg.norm(di), fr, alvo, L / 2, A / 2, D, esc, L, A)


def face(c, f):
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2; return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def tracar(cam, cubos, T=None):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece. Com as pinturas, o que uma folha tem de transparente deixa ver o que está atrás."""
    L, A = cam.L, cam.A; prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2)); D = cam.raios()
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            o, a, b, n = face(c, f)
            if n @ (o - cam.olho) >= -1e-6: continue
            q = cam.projeta([o, o + a, o + b, o + a + b]); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(q.max(0)).astype(int) + 1, (L, A))
            if x1 <= x0 or y1 <= y0: continue
            d = D[y0:y1, x0:x1]; t = (n @ (o - cam.olho)) / np.minimum(d @ n, -1e-9); P = cam.olho + d * t[..., None] - o; s, r = P @ a / (a @ a), P @ b / (b @ b); ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1) & (t < prof[y0:y1, x0:x1])
            if T is not None and c["mapa"]: h, w = T[i][f].shape[:2]; ok[ok] = T[i][f][(r[ok] * h).astype(int), (s[ok] * w).astype(int), 3] > 0
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([s, r], -1)[ok]
    return prof, dono, lado, uv
def desenha(T, traco, cubos, sombra=True):
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            t = T[i][f]; h, w = t.shape[:2]; q = uv[s]; cor = t[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra and cubos[i]["tipo"] not in ("pluma", "arco"): cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img


# onde estão, nas vistas de frente e de cima, as faces que o perfil não mostra: (x0, y0, x1, y1). As da vista de cima estão deitadas: o focinho aponta para a esquerda
FRENTE = {("focinho", "north"): (1449, 677, 1500, 735), ("cranio", "north"): (1436, 657, 1515, 740), ("coxa", "north"): (1387, 784, 1427, 911), ("braco", "north"): (1394, 827, 1422, 888), ("perna", "north"): (1392, 920, 1426, 983), ("tarso", "north"): (1391, 984, 1424, 1040)}
CIMA = {("focinho", "up"): (107, 305, 181, 360), ("cranio", "up"): (181, 295, 255, 370), ("pescoco2", "south"): (262, 304, 297, 361), ("pescoco1", "south"): (297, 298, 351, 367), ("torax", "up"): (366, 283, 474, 382), ("bacia", "up"): (484, 290, 597, 375), ("cauda1", "up"): (606, 305, 664, 360), ("cauda2", "up"): (664, 305, 727, 360), ("cauda3", "up"): (731, 313, 797, 352), ("cauda4", "up"): (806, 320, 911, 345)}
P = lambda *cs: np.array([[int(c[i:i + 2], 16) for i in (0, 2, 4)] for c in cs], float)
TINTAS = {k: np.array([*P(v)[0], 255], np.uint8) for k, v in dict(o="e8a53c", r="cf6a24", g="e3b22c", y="fbe35a", Y="fdf6a4", W="fbfdf2", C="5ceaf0", c="a8f6f4", D="35b3cf", G="cfeeee").items()}
BRILHA = "yYWCcDG"          # as cores que acendem
GENGIVA, CEU, DENTE = P("a5323f", "c0454f", "8d2a37"), P("7a2230", "8a2a38"), P("f4f1ea", "dfdad0"); UNHA = P("15171b", "202329", "2c3038"); GARRA = P("2f9fb8", "45bdd2", "7fdbe4", "d6ecec"); PRETO, BRANCO, NARINA = P("08080a")[0], P("f3efe6")[0], P("6b4a10")[0]
LINHA = P("5ceaf0", "a8f6f4", "35b3cf", "fdf6a4")          # as linhas de luz pintadas na pele
def azulada(c): return (c[..., 2] > c[..., 0] + 14) & (c[..., 1] > c[..., 0])
def cremosa(c): return (c[..., 2] > .52 * c[..., 0]) & ~azulada(c)
CORES = {k: P(v)[0] for k, v in dict(a="ebb81d", b="f5cd3c", d="dea21b", l="d08a1c", L="e07f1e", e="dcc383", E="e9d49b", f="cdab62", C="5ceaf0", c="a8f6f4", D="35b3cf", Y="fdf6a4").items()} | dict(K=PRETO, W=BRANCO, N=NARINA)


def folha(c):
    """O recorte de uma pluma ou de um arco: a face sul mostra o desenho, a norte o espelho dele."""
    M = PLUMAS[c["mapa"]]; h, w = len(M), len(M[0]); T = np.zeros((h, w, 4), np.uint8)
    for y, l in enumerate(M):
        for x, k in enumerate(l):
            if k != ".": T[y, x] = TINTAS[k]
    if c["lado"] == -1: T = T[:, ::-1]          # do lado esquerdo as colunas correm ao contrário
    return {f: (T if f == "south" else T[:, ::-1]).copy() if f in ("north", "south") else np.zeros((*tamanho((w, h, 1), f)[::-1], 4), np.uint8) for f in FACES}


def do_mapa(L): return np.array([[CORES[k] for k in l] for l in L])
def assenta(T, cores): """Cada texel na cor mais próxima das que valem."""; p = np.array([CORES[k] for k in cores]); return p[((T[..., None, :] - p) ** 2).sum(-1).argmin(-1)]
def da_vista(ref, r, h, w, deitada, som):
    """Uma face lida na vista de frente ou na de cima (nesta o focinho aponta para a esquerda), igual dos dois lados do meio quando ela é do corpo."""
    x0, y0, x1, y1 = r; q = ref[y0:y1, x0:x1]; q = q.transpose(1, 0, 2) if deitada else q; H, W = q.shape[:2]; A = np.zeros((h, w, 3))
    for y in range(h):
        for x in range(w): a, b, s, t = W * x / w, W * (x + 1) / w, H * y / h, H * (y + 1) / h; mx, my = (b - a) / 4, (t - s) / 4; A[y, x] = np.minimum(np.median(q[int(s + my):max(int(s + my) + 1, int(t - my)), int(a + mx):max(int(a + mx) + 1, int(b - mx))].reshape(-1, 3), 0) / som, 255)
    return A
def espelha(T): w = T.shape[1]; T[:, w - w // 2:] = T[:, :w // 2][:, ::-1]


CREMES = "eEf"; LUZES = "CcDY"
def pintar(m):
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); cubos = m.cubos; nome = {c["nome"]: i for i, c in enumerate(cubos)}; saida = []
    for c in cubos:
        if c["lado"] == 1: saida.append(None); continue
        if c["mapa"]: saida.append(folha(c)); continue
        F = {f: np.full((*tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in FACES}
        if c["tipo"] == "pele": pele(c, F, ref)
        else: miudo(c, F)
        saida.append(F)
    for i, c in enumerate(cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida


def pele(c, F, ref):
    n = c["nome"][:-2] if c["lado"] else c["nome"]; L = PELE[n]; h, w = F["west"].shape[:2]; assert len(L) == h and all(len(l) == w for l in L), (n, h, w, len(L), [len(l) for l in L]); liso = [l.translate(str.maketrans("CcDYKWN", "LLLLLLa")) for l in L]          # sem as linhas de luz
    F["west"][..., :3] = do_mapa(L); F["east"][..., :3] = do_mapa(L if not c["lado"] else liso)[:, ::-1]          # do lado de dentro dos membros não há linhas
    for f, k in (("north", 0), ("south", -1)):          # a frente e as costas continuam as fileiras do lado
        T = F[f]; T[..., :3] = do_mapa([l[k] * T.shape[1] for l in liso])
    for f, k in (("up", 0), ("down", -1)):          # o alto e o fundo, as colunas
        T = F[f]; q = liso[k] if f == "up" else liso[k][::-1]; T[..., :3] = do_mapa([[a] * T.shape[1] for a in q])
    for (V, deitada) in ((FRENTE, False), (CIMA, True)):
        for (nn, f), r in V.items():
            if nn == n: T = F[f]; T[..., :3] = assenta(da_vista(ref, r, *T.shape[:2], deitada, 1.0 if deitada else .92), "abdL"); deitada and T.shape[1] % 2 and n != "focinho" and T.__setitem__((slice(None), T.shape[1] // 2), T[:, T.shape[1] // 2 - 1]); (deitada or not c["lado"]) and espelha(T)
    retoca(n, F)


def tudo(F, cor, faces=FACES):
    for f in faces:
        T = F[f]
        for y in range(T.shape[0]):
            for x in range(T.shape[1]):
                k = cor(f, x, y, T.shape[1], T.shape[0])
                if k is not None: T[y, x, :3] = CORES[k] if isinstance(k, str) else k
def meio(x, w): """0 na borda, 1 ao lado dela, 2 no meio."""; return min(x, w - 1 - x, 2)
def retoca(n, F):
    """O que o lado não diz: gargantas, barrigas, solas, narinas e o avesso do queixo."""
    claro = lambda f, x, y, w, h: "eeE"[meio(x, w)] if 0 < y < h - 1 else "e"
    if n in ("barriga", "ventre", "queixo", "queixo_fundo", "torax", "bacia", "cauda1", "cauda2", "cauda3", "cauda4"): tudo(F, claro, ("down",))
    if n in ("pescoco1",): tudo(F, claro, ("down",))
    if n == "pescoco2": tudo(F, lambda f, x, y, w, h: "eEe"[(x - 1) % 3] if 0 < x < w - 1 else "f", ("north",))          # a garganta, em listras compridas
    if n == "pescoco1": tudo(F, lambda f, x, y, w, h: "b" if y < 4 else "L" if y < 6 else "f" if meio(x, w) == 0 else "eE"[x % 2], ("north",))
    if n in ("barriga", "ventre"): tudo(F, lambda f, x, y, w, h: "E" if 0 < y < h - 1 and meio(x, w) else "e", ("north", "south"))
    if n == "focinho":
        tudo(F, lambda f, x, y, w, h: "d" if y == h - 1 else "N" if x in (2, 4) and y == 1 else "L" if x in (2, 4) and y == 2 else "b" if y == 0 else "a", ("north",)); tudo(F, lambda f, x, y, w, h: "d", ("down",)); tudo(F, lambda f, x, y, w, h: "aba"[meio(x, w)] if y < 2 or meio(x, w) < 2 else "d", ("up",))
    if n == "cranio": tudo(F, lambda f, x, y, w, h: "L" if y < 2 or meio(x, w) == 0 else "l", ("north",)); tudo(F, lambda f, x, y, w, h: "d", ("down",)); tudo(F, lambda f, x, y, w, h: "a", ("south",))
    if n == "queixo": tudo(F, lambda f, x, y, w, h: "e" if y == 0 else "E", ("north",)); tudo(F, lambda f, x, y, w, h: "f", ("up",))
    if n == "queixo_fundo": tudo(F, lambda f, x, y, w, h: "e", ("north", "south")); tudo(F, lambda f, x, y, w, h: "f" if meio(x, w) == 0 else CEU[(x + y) % 2], ("up",))
    if n in ("pe", "dedo_m", "dedo_f"): tudo(F, lambda f, x, y, w, h: "d" if meio(x, w) == 0 or y in (0, h - 1) else "f", ("down",))
    if n in ("pe", "dedo_m", "dedo_f"): tudo(F, lambda f, x, y, w, h: "b" if meio(x, w) and y else "a", ("up",))


def miudo(c, F):
    n = c["nome"][:-2] if c["lado"] else c["nome"]; t = c["tipo"]
    if t == "dente": return tudo(F, lambda f, x, y, w, h: DENTE[0 if f in ("north", "west", "east") else 1])
    if t == "unha": return tudo(F, lambda f, x, y, w, h: UNHA[2 if f == "up" else 0 if f == "down" else 1])
    if t == "gengiva": return tudo(F, lambda f, x, y, w, h: CEU[(x + y) % 2] if f in ("up", "down") and 0 < x < w - 1 and y > 0 else GENGIVA[1])
    k = dict(a=0, b=2, c=3)[n[-1]]; tudo(F, lambda f, x, y, w, h: GARRA[min(3, k + (f == "up") + (k == 2 and y == h - 1 and n[:4] != "dedo"))])          # as garras: azuis, com a ponta clara
