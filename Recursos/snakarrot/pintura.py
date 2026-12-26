"""
A pintura da Snakarrot. As cores são as medidas na imagem de referência; o corpo (faixas, sulcos e manchas largas), a cabeça, os brotos e as raízes são
postos à mão, texel por texel, e as folhas da juba saem da vista de frente: cada texel é a mediana dos pixels que cobre, levada para uma paleta curta.
O lado direito é o espelho do esquerdo. Alfa 0 recorta: só a juba e a ponta de cima da face do olho usam.
"""
import os, zlib
import numpy as np
np.seterr(invalid="ignore")
from PIL import Image
from modelo import AQUI, CHAO, JUBA, U, Z0, Modelo, nervura, rot
FACES = ("north", "south", "west", "east", "up", "down")
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)), west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
def tamanho(tex, f): w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n): """A sombra das folhas de conferência, por face."""; return .86 + .16 * max(0, n[1]) + .16 * min(0, n[1]) - .05 * max(0, n[2])


class Camera:
    """Perspectiva: `di`, `ci` e `fr` são a direita, o alto da tela e para onde ela olha; `alvo` cai em (cx, cy), a D unidades do olho; `esc` pixels por unidade ali."""
    def __init__(self, di, fr, alvo, cx, cy, D, esc, L, A): self.di, self.fr = np.array(di, float), np.array(fr, float); self.ci = np.cross(self.di, self.fr); self.alvo = np.array(alvo, float); self.cx, self.cy, self.D, self.esc, self.L, self.A = cx, cy, D, esc, L, A; self.olho = self.alvo - self.fr * D
    def raios(self): X, Y = np.meshgrid(np.arange(self.L) + .5, np.arange(self.A) + .5); return self.fr * self.D + ((X - self.cx) / self.esc)[..., None] * self.di + ((self.cy - Y) / self.esc)[..., None] * self.ci
    def projeta(self, P): v = np.atleast_2d(P) - self.olho; s = self.D / (v @ self.fr) * self.esc; return np.stack([self.cx + s * (v @ self.di), self.cy - s * (v @ self.ci)], 1)
def de_lado(): return Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 1e5, U, 1344, 756)          # o lado esquerdo dela; a imagem não tem perspectiva
def de_frente(): return Camera((-1, 0, 0), (0, 0, 1), (0, 0, 0), 146, CHAO, 1e5, U, 290, 756)
def girada(guinada, altura, L, A, esc, alvo, D=170):
    """guinada 0 = de frente; positiva mostra o lado direito dela."""
    g, e = np.radians([-guinada, altura]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); return Camera(di / np.linalg.norm(di), fr, alvo, L / 2, A / 2, D, esc, L, A)


def face(c, f):
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2; return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def tracar(cam, cubos, T=None):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece; com as texturas, o que é transparente não conta."""
    L, A = cam.L, cam.A; prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2)); D = cam.raios()
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            o, a, b, n = face(c, f)
            if n @ (o - cam.olho) >= -1e-6: continue
            q = cam.projeta([o, o + a, o + b, o + a + b]); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(q.max(0)).astype(int) + 1, (L, A))
            if x1 <= x0 or y1 <= y0: continue
            d = D[y0:y1, x0:x1]; t = (n @ (o - cam.olho)) / np.minimum(d @ n, -1e-9); P = cam.olho + d * t[..., None] - o; s, r = P @ a / (a @ a), P @ b / (b @ b); ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1) & (t < prof[y0:y1, x0:x1])
            if T is not None and T[i][f][..., 3].min() < 255: h, w = T[i][f].shape[:2]; ok &= T[i][f][np.clip((r * h).astype(int), 0, h - 1), np.clip((s * w).astype(int), 0, w - 1), 3] > 100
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


H = lambda c: tuple(int(c[i:i + 2], 16) for i in (0, 2, 4))
COR = {k: H(v) for k, v in dict(P="f57e1e", L="e9660d", M="da5507", D="c84604", S="a83703", N="6f2306", K="230a02", A="e59a1c", B="f3b93a", V="8a2a08", R="561a1e", r="43121a", G="8c3a3e", g="762e34",
         w="efece6", c="d6d2ca", T="cf9c68", t="b5875a", d="1c4a1e", e="256627", m="30752f", l="409340", i="5db052", y="86e03a", Y="b8f56a").items()}
CRANIO = """
LLPPLLMLLM
LPPLLLLLLM
MLLLLPPLMM
LLPPLPPLMD
LLPPLLLMMD
LLLLLLMMDD
MLLLMMDDDD
MMMDDDDDDD""".split()
CRANIO_CIMA = """
LLLPPPPPPLLL
MLLPPPPPPLLM
MLLLPPPPLLLM
LLMLLPPLLMLL
LLMLLLLLLMLL
LLLLMLLMLLLL
MLLLLLLLLLLM
MLLLMMMMLLLM
MMLLLLLLLLMM
DMMMMMMMMMMD""".split()
# a face do olho, da frente para trás: a sobrancelha preta desce para o focinho e o olho dourado fica por baixo dela
OLHO = """
....LL
...LLL
..LKKN
.LKKKN
.KKABN
MMDMMD
MLLLMM
MMMLLM""".split()
SULCO = 3


def acaso(*n): return zlib.crc32("/".join(map(str, n)).encode()) / 2 ** 32
def anel(nome, lado, i, j, n, w):
    """Um gomo: `i` ao longo dele, `j` em volta. Sulcos escuros a cada três texels e, entre eles, faixas claras com uma mancha larga cada."""
    if i in (0, n - 1): return "M"
    if i % SULCO == 0: return "D"
    k = i // SULCO; larg = 2 + (acaso(nome, lado, k, "l") > .45) + (w > 7); a = 1 + int(acaso(nome, lado, k, "a") * max(1, w - larg - 1)); alto = 2 if acaso(nome, lado, k, "h") > .5 else 1
    return "P" if a <= j < a + larg and i % SULCO <= alto else "L"


def folhas(m, saida, cubos):
    """As folhas da juba, da vista de frente da imagem."""
    ref = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); dirs = [nervura(i) for i in range(len(JUBA))]; bruto = {}; ang = lambda v: np.degrees(np.arctan2(v[..., 1], v[..., 0])); ribs = [ang(d) for d in dirs]
    for i, c in enumerate(cubos):
        if c["tipo"] != "juba" or c["lado"] != 1: continue
        k = int(c["nome"][5]); O, a, b, _ = face(c, "north"); w, h = tamanho(c["tex"], "north"); T = np.zeros((h, w, 4)); o = m.PIVO[c["osso"]]
        base = lambda x, y: (168, 148, 58) if x == w // 2 else COR["m" if (x + y // 2) % 3 == 0 else "e"]
        for y in range(h):
            for x in range(w):
                cores = []
                for q in (.28, .5, .72):
                    for s in (.28, .5, .72): P = O + a * (x + s) / w + b * (y + q) / h; cores.append(ref[min(755, max(0, int(CHAO - P[1] * U))), int(146 + abs(P[0]) * U)])
                P = O + a * (x + .5) / w + b * (y + .5) / h - o; r = np.linalg.norm(P); g = ang(P); viz = min((abs(g - q), j) for j, q in enumerate(ribs)); cor = np.median(cores, 0); vazio = lum(cor) > 150 and np.ptp(cor) < 70 or cor[0] > 150 and cor[2] > .55 * cor[0]
                longe = min(abs(g - ribs[j]) for j in (k - 1, k + 1) if 0 <= j < len(ribs)); meu = abs(g - ribs[k]); lateral = np.radians(meu - longe) / 2 * r          # quanto passa da metade do caminho até a nervura vizinha
                if r < 5.5: T[y, x] = (*base(x, y), 255 if abs(x + .5 - w / 2) < 1.6 + r * .32 else 0); continue
                if vazio or lateral > 1.1 or abs(P0 := (O + a * (x + .5) / w + b * (y + .5) / h)[0]) * U < (28 if g < 0 else 22) and r > 8 and meu > 7: continue          # o que o pescoço e o tufo tapam na imagem
                if r < 13 and abs(x + .5 - w / 2) > 1.2 + r * .3: continue          # a base afina até a junta
                T[y, x] = (*(base(x, y) if cor[1] < cor[0] * .7 or r < 13 and lum(cor) < 75 else cor), 255)
        bruto[k] = T
    v = np.concatenate([T[T[..., 3] > 0][:, :3] for T in bruto.values()]); ouro = v[:, 0] > v[:, 1] * 1.02; pal = np.concatenate([paleta(v[~ouro], 10), paleta(v[ouro], 3)])
    for i, c in enumerate(cubos):
        if c["tipo"] != "juba": continue
        T = bruto[int(c["nome"][5])].copy(); q = T[..., 3] > 0; T[q, :3] = np.minimum(pal[((T[q][:, None, :3] - pal) ** 2).sum(-1).argmin(1)] * 1.16, 255); h, w = T.shape[:2]
        for x in range(w):          # o alto e o baixo de cada folha sem texel solto
            for y in range(h):
                if q[y, x] and sum(0 <= y + b < h and 0 <= x + a < w and q[y + b, x + a] for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) == 0: T[y, x] = 0
        T = T.round().astype(np.uint8); T = T if c["lado"] == 1 else T[:, ::-1]; saida[i] = {f: np.zeros((*tamanho(c["tex"], f)[::-1], 4), np.uint8) for f in FACES}; saida[i]["north"] = T.copy(); saida[i]["south"] = T[:, ::-1].copy()
def paleta(v, n):
    k = v[np.argsort(lum(v))]; cent = k[(np.linspace(.02, .98, n) * (len(v) - 1)).astype(int)]
    for _ in range(60): g = ((v[:, None] - cent) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent, 0, 255)


def pintar(m):
    cubos = m.cubos; saida = [None] * len(cubos); nome = {c["nome"]: i for i, c in enumerate(cubos)}
    for i, c in enumerate(cubos):
        if c["tipo"] == "juba" or c["lado"] == 1 and c["nome"][:-2] + "_e" in nome: continue
        saida[i] = {f: np.array([[(*COR[k], 255) if (k := cor(m, c, f, x, y, *tamanho(c["tex"], f))) != "." else (0, 0, 0, 0) for x in range(tamanho(c["tex"], f)[0])] for y in range(tamanho(c["tex"], f)[1])], np.uint8) for f in FACES}
    folhas(m, saida, cubos)
    for i, c in enumerate(cubos):
        if saida[i] is None: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida


def cor(m, c, f, x, y, w, h):
    """A letra de COR deste texel."""
    n = c["nome"][:-2] if c["lado"] else c["nome"]; t = c["tipo"]; tras = {"west": x, "east": w - 1 - x, "up": y, "down": h - 1 - y}.get(f, 0)          # da frente para trás
    if t in ("gomo", "miolo"):
        deita = c["osso"].startswith("corpo"); pontas = ("north", "south") if deita else ("up", "down")
        if f in pontas: return "D" if t == "miolo" or x in (0, w - 1) or y in (0, h - 1) else "M"
        i, k, j = (tras, c["tex"][2], y if f in ("west", "east") else x) if deita else (y, c["tex"][1], x)
        if t == "miolo": return "S" if i % 2 == 0 else "D"
        return anel(n, "l" if f in ("west", "east") else f, i, j, k, h if deita and f in ("west", "east") else w)
    if t == "raiz": return "T" if (x + (n[-1] == "b")) % 3 else "t"
    if t == "veneno": return "Y" if y == 0 and h > 1 or f == "up" else "y"
    if t == "dente": return "c" if f in ("south", "up", "down") or y == (0 if c["osso"] == "cabeca" else h - 1) else "w"
    if t == "gengiva": return ("R" if n == "goela" else "r" if 0 < x < w - 1 and f in ("up", "down") else "G" if (x + 2 * y) % 3 else "g")
    if t == "broto":
        b = int(n[-1]); return "d" if b == 0 and y == h - 1 and f not in ("up", "down") else "m" if f in ("west", "east") and x == w // 2 or f == "up" else "l" if b == 1 and y == 0 else "e"
    if t == "tufo":
        k = int(n[-1]); ponta = "_p" in n; meio = f in ("north", "south", "up", "down") and x in ((w - 1) // 2, w // 2)
        if f in ("west", "east"): return "l" if ponta else "e"
        return ("i" if k and y == 0 else "l" if meio else "m") if ponta else "m" if meio else "e" if k and x in (0, w - 1) else "d"
    if t == "face": return OLHO[y][x if f == "north" else w - 1 - x] if f in ("north", "south") else "."
    if n == "cranio":
        if f in ("west", "east"): return CRANIO[y][tras]
        if f == "up": return CRANIO_CIMA[y][x]
        return ("r" if 0 < x < w - 1 else "D") if f == "down" else "D" if y > 4 else "M"
    if n in ("testa", "testa2"): return "MPPLPPLPPM"[x % 10] if f == "up" and y % 3 else "M" if f == "up" else "L"
    if n == "focinho":
        if f == "north": return "V" if y == 0 and x in (0, w - 1) else "M" if y == 0 else "L"
        if f in ("west", "east"): return "V" if tras == 0 and y == 0 else "M" if tras == 0 else "L" if (tras // 2 + y) % 3 else "P"
        return ("L" if x in (0, w - 1) or y in (0, 4) else "P") if f == "up" else "M"
    if n == "beico":
        if f == "north": return "M" if y == 2 else "L"
        if f == "down": return "D" if x in (0, w - 1) or y == h - 1 else "r"
        return "M" if tras == 0 or y == 2 else "P" if 5 <= tras <= 7 and y < 2 else "L"
    if n.startswith("queixo"):
        if f == "up": return ("L" if n != "queixo_fundo" else "M") if x in (0, w - 1) or n == "queixo" and y == 0 else "R" if (x + y) % 2 else "r"
        if f == "down": return "D" if x in (0, w - 1) or y % 3 == 2 else "M"
        if f == "north": return "M" if y == 0 else "D"
        return "D" if y == h - 1 or n == "queixo_fundo" and tras > 3 else "L" if n == "queixo" and 2 <= tras <= 4 else "M"
    return "L"
