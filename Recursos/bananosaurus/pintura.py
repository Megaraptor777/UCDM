"""
A pintura do Bananossauro. Os desenhos do lado dele são os da imagem de referência, lidos quadradinho por quadradinho (extrair.py) e limpos à mão (LADO: a coluna da
esquerda é a das costas); os de cima, de frente e de baixo seguem as outras vistas dela. O que a imagem não mostra (solas, boca por dentro, pontas das peças) é
pintado no mesmo jeito. O lado esquerdo é o espelho do direito. `madura` dá as manchas da banana passada e `brilhos` o que acende quando ele se cura.
"""
import numpy as np
from modelo import CHAO, U, X0, Z0, rot
FACES = ("north", "south", "west", "east", "up", "down")
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)), west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
def tamanho(tex, f): w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def luz(n): """A sombra da imagem, por face (a das folhas de conferência)."""; return .80 + .20 * max(0, n[1]) + .16 * min(0, n[1]) - .08 * max(0, n[2])


class Camera:
    """Perspectiva: `di`, `ci` e `fr` são a direita, o alto da tela e para onde ela olha; `alvo` cai em (cx, cy), a D unidades do olho; `esc` pixels por unidade ali."""
    def __init__(self, di, fr, alvo, cx, cy, D, esc, L, A): self.di, self.fr = np.array(di, float), np.array(fr, float); self.ci = np.cross(self.di, self.fr); self.alvo = np.array(alvo, float); self.cx, self.cy, self.D, self.esc, self.L, self.A = cx, cy, D, esc, L, A; self.olho = self.alvo - self.fr * D
    def raios(self): X, Y = np.meshgrid(np.arange(self.L) + .5, np.arange(self.A) + .5); return self.fr * self.D + ((X - self.cx) / self.esc)[..., None] * self.di + ((self.cy - Y) / self.esc)[..., None] * self.ci
    def projeta(self, P): v = np.atleast_2d(P) - self.olho; s = self.D / (v @ self.fr) * self.esc; return np.stack([self.cx + s * (v @ self.di), self.cy - s * (v @ self.ci)], 1)
def da_imagem(v):
    """As vistas de frente e de perfil da imagem, na mesma escala."""
    return dict(perfil=lambda: Camera((0, 0, -1), (-1, 0, 0), (0, 0, 0), Z0, CHAO, 9000, U, 2000, 1125), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 0, 0), X0, CHAO, 9000, U, 2000, 1125))[v]()
def girada(guinada, altura, L, A, esc, alvo, D=330):
    """guinada 0 = de frente; positiva mostra o lado direito dele."""
    g, e = np.radians([-guinada, altura]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); return Camera(di / np.linalg.norm(di), fr, alvo, L / 2, A / 2, D, esc, L, A)


def face(c, f):
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2; return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def tracar(cam, cubos, T=None):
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


# amarelo (y o mais escuro, z a b c, d o mais claro), barriga (q r s t), verde da ponta (o g h), talo (K k j), olho (W E), boca (M N gengiva, B goela, L l língua), dente (T U)
def _c(t): return {n: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for n, v in (x.split("=") for x in t.split())}
CORES = _c("y=8a6418 z=bb8d22 a=d0a228 b=dfb22c c=eabf32 d=f2d050 e=f9e06c q=c79e52 r=dab56a s=e9cc82 t=f3dfa0 o=8f8430 g=abac3a h=c3bc42 K=281b18 k=38292a j=4a3a37 W=ececf0 E=341d13 M=b4624a N=93473a B=3a1614 L=cf7f72 l=b9685e T=f1f0ea U=d6d5cf")
LADO = dict(
    anca="ddddddcccdddddddc dddccccccccdcdcdc ccccccccccccdcdcc bccccccbbccccdddb bccccccccdccccccb bbcccccccccccccbb bbccccccccbccccbb bcccccccccbccccbb bcccccccccdcbcbbb bbccccccbcbccbbab rbbabbccbbbccabas rraabbabbababasrr rrraaaaaaaaarrssr rrrrrrrrrrrrrrrrr",
    torax="cdddddcccccb cccccddcdcbb ccccccccdccb cccccccccccb cccccccccccb bcccccccccbb bbcccccccccb bbcccccbcccb bbcbcdcbbcca rabbbbbccbba raaaaaaabbas rrrraaaaarrr rrrrrrrrrrrr",
    pescoco="ccccccccddb ccccccbcddb ccccccbcccb bccccccbccb bbcccbbbbar baaaaaaarss rrabbccrssr rrrrrrrrrrr",
    nuca="bccddddcdcb bcccdbbbccb bbcccbccccb bbabccccccb baaabbccccb qrazaabbbbb qrrssaaaaaa rrrrrrssrrr",
    cranio="ccbdcccc dddaazbc cdczWEac cddbzbcc ddddbabb rsssddaa rrrssssr rrrrrrrr",
    focinho="bcccccccccccb bbbbbbbbbbzyb bbbbbbbbzbbab azzaazzzazzaa", queixo="rrssrsssrssrrss rrrrrrrrrrrrrrr",
    chifre_a="bccb bdcb bddb bcdb bccb abbb", chifre_b="ghhg cdbh cddb cddb bdda",
    coxa="acccdccc acbcdddc addddddc acddzddc acddcddc acdddcdc acdddcdc acdddcdb abcddcbb aabcdccb aabcddca aaabdcba aaaabbaa",
    perna="bbccb bcccb bccdb acdcb acccb bcccb abccb abcca aabba", canela="bbcb bccb bccb bcdb bbdc bbcc abab aaac bccb",
    braco="ddsd ddcd cddc cddb cccb cccb dcbb abbb", antebraco="bccb bccb bdcb cdcb cdbc acab aaab abab",
    rabo1="cddddddddddddddc ccdcdcdddcddddcc cccdcdcccccccccc cccccccccccccccc bcccccccccccbccb bcccccccccbcbccb abccbcccccbcbacb raaaaacccbcbaaaa rrrrraaaaaarrraa rrrrrrrrrrrrrrrr",
    rabo2="ccdddddddddddc ccccccdddccccb bccccccccccccb aaccccccccbaaa rsaaaaaaaaassr rsssdssssssssr rrssssssssssrr rrrrrrrrrrrrrr",
    rabo3="hccddddddc hccccdddcb gccbcccccb hcaaaabbbb cbccccaaaa hcbccccccb gabbccccbb", ponta1="hh gc gh hh gc gg", ponta2="gh hc gh gh gg", talo_r="KkkKkkg kKKkKoh KKkkKkh")
BANANA = dict(banana_a="zbda acda abca abba zbca abba zabz zaba abbz zbba zabz abba zbba abba", banana_b="ghhg hcdb bcdc acdb abdb zbdb abdb zbdb abda")
CIMA = dict(          # a linha de cima é a frente
    focinho="acbca bcccb ccdcc ccdcb cdddc cdedc cdddc bdddc ccdcc bcdcb ccdcb bcccb bcccb", cranio="bccaaccb bdcaacdb bddccddb cdddcddc cddccddc bdccccdb bccccccb abbbbbba",
    pescoco="bccccccb bcdccdcb cccccccc bcdccdcb bccccccb", nuca="bcccccb bcdddcb bccdccb abcccba")
def vira(L): return [l[::-1] for l in L]
def dado(n, f, x, y): """Uma variação pequena e sempre igual, em manchas de dois por dois."""; v = (sum(map(ord, n + f)) * 31 + (x // 2) * 73 + (y // 2) * 151 + (x // 2) * (y // 2) * 17) % 101; return (v < 20) - (v > 82)
def cabe(L, w, h):
    """O desenho no tamanho da face: as linhas e colunas que faltam repetem as do meio."""
    p = lambda i, n, m: i if n <= m and i < n // 2 else m - n + i if n <= m else i if i < (m + 1) // 2 else m - (n - i) if n - i <= m // 2 else (m + 1) // 2 - 1 + (i - (m + 1) // 2) % 2
    return ["".join(L[p(y, h, len(L))][p(x, w, len(L[0]))] for x in range(w)) for y in range(h)]


def costas(n, w, d):
    """As costas vistas do alto: a borda mais escura, o meio liso e duas listras claras de cada lado do espinhaço."""
    q = []
    for y in range(d):
        l = ""
        for x in range(w):
            b = min(x, w - 1 - x); k = "b" if b == 0 or y in (0, d - 1) and b < 2 else "d" if b == round(w * .2) and 1 < y < d - 2 and (y // 3) % 3 != 2 else "c"
            if k == "c" and dado(n, "up", x, y) > 0 and 0 < b: k = "d" if b > 1 else "b"
            l += k
        q.append(l)
    return q
def ventre(n, w, d):
    return ["".join("r" if min(x, w - 1 - x) == 0 or y in (0, d - 1) else "t" if dado(n, "down", x, y) > 0 and min(x, w - 1 - x) > 1 else "s" if min(x, w - 1 - x) > 1 or dado(n, "down", x, y) >= 0 else "r" for x in range(w)) for y in range(d)]
def testa(n, col, w, h):
    """A ponta de uma peça do corpo, a partir da coluna do lado que encosta nela: a barriga clara sobe em arco no meio."""
    claro = sum(k in "qrst" for k in col); q = []
    for y in range(h):
        l = ""
        for x in range(w):
            b = min(x, w - 1 - x); r = claro + (b > w * .12) + (b > w * .3)
            if h - 1 - y < r: k = "r" if b == 0 or y == h - 1 else "s" if h - 1 - y < r - 1 or b > w * .3 else "r"
            else: k = "b" if b == 0 or y == 0 else "a" if h - 1 - y == r and b < w * .3 else "c" if dado(n, "n", x, y) <= 0 else "d"
            l += k
        q.append(l)
    return q
def regra(t, n, f, w, h):
    """O desenho de uma face, vista do lado direito dele (`east` é o de fora; `west`, o espelho)."""
    if f == "west": return vira(regra(t, n, "east", w, h))
    if t == "dente": return ["T" * w] * h if f != ("up" if "dente_c" in n else "down") else ["U" * w] * h
    if t == "gengiva": return ["".join("M" if (x + y) % 5 else "N" for x in range(w)) for y in range(h)] if f in ("up", "down") else ["".join("N" if x % 4 == 3 else "M" for x in range(w))] * h
    if t == "goela": return ["B" * w] * h
    if t == "lingua": return ["".join("l" if x == w // 2 and y > 0 else "L" for x in range(w)) if f == "up" else "l" * w for y in range(h)]
    if t == "palpebra": return ["z" * w] * h if f != "east" else ["bab"] * h
    if t == "talo":
        if n == "talo_r" and f == "east": return LADO["talo_r"].split()
        p = {"up": "j", "south": "k", "down": "K"}.get(f, "k"); return ["".join("K" if p != "K" and (x * 3 + y * 5 + len(n)) % 4 == 0 else p if (x + y) % 3 else "k" for x in range(w)) for y in range(h)]
    if t == "cabinho": return ["".join("g" if (x + y) % 2 else "o" for x in range(w)) for y in range(h)]
    if t == "dedo": return ["".join("r" if x in (0,) and y > 0 else "s" if y < h - 1 else "t" for x in range(w)) if f != "down" else "r" * w for y in range(h)]
    if t in BANANA:
        if f == "east": L = BANANA[t].split()[:max(h, 1)]; k = int(n[6]) % 3; L = L[:1] + L[1 + k:] + L[1:1 + k] if t == "banana_a" else L; return [l if w == 4 else l[0] + l[2] + l[3] for l in (L * 3)[:h]]
        if f in ("up", "down"): return ["g" * w] * h if f == "up" and t == "banana_b" else ["b" * w] * h
        q = ["bdb", "bcb", "ada", "bcb", "aca"] if f == "south" else ["bcb", "aca", "bcb", "aba"]; L = [q[y % len(q)] for y in range(h)]; return ["ghg"] + L[1:] if t == "banana_b" else L
    if t in ("chifre_a", "chifre_b"):
        if f == "east": return LADO[t].split()
        if f in ("up", "down"): return ["g" * w if t == "chifre_b" and f == "up" else "bccb"[:w] for y in range(h)]
        L = (["bddb", "cedc", "cddc", "bddb", "bccb", "bccb"] if f == "north" else ["bccb", "abba", "bccb", "abba", "bccb", "abba"])[:h]; return ["gddg", "gedg"] + L[2:] if t == "chifre_b" else L
    if t == "pe":
        if f == "down": return ["r" * w] * h
        if f == "up": return ["".join("d" if 0 < x < w - 1 and y % 3 else "c" for x in range(w)) for y in range(h)]
        return ["".join("c" if (x + len(n)) % 3 else "d" for x in range(w)) if y == 0 else "".join("a" if x % 3 == 1 else "b" for x in range(w)) for y in range(h)]
    if t in ("ponta",):
        if f == "east": return LADO[n].split()
        if f == "up": return ["hdeedh"[:w] if w == 6 else "gheh" + "g" for y in range(h)]
        return ["".join("g" if min(x, w - 1 - x) == 0 or y == 0 or (x + y) % 3 == 0 else "h" for x in range(w)) for y in range(h)]
    if f == "east": return cabe(LADO[t].split(), w, h)
    if t in ("coxa", "perna", "canela", "braco", "antebraco"):
        if f == "up": return ["".join("c" if min(x, w - 1 - x, y, h - 1 - y) == 0 else "d" if (x + y) % 3 else "e" for x in range(w)) for y in range(h)]
        if f == "down": return ["a" * w] * h
        L = []
        for y in range(h):
            l = ""
            for x in range(w): b = min(x, w - 1 - x); k = "abcd".index("b" if b == 0 else "d" if 0 < y < h * .7 and (x + y // 3) % 3 else "c") - (y >= h - 2) - (f == "south"); l += "zabcd"[max(1, min(4, k + 1 + (dado(n, f, x, y) if b and y % 5 == 2 else 0)))]
            L.append(l)
        return L
    if t == "focinho" and f in ("north", "south"): return "acdca zbcbz zbcbz zaaaz".split()
    if t == "queixo" and f in ("north", "south"): return ["rsssr", "rrrrr"]
    if t == "queixo" and f == "up" or t == "focinho" and f == "down": return ["".join("M" if min(x, w - 1 - x) == 0 or y == 0 else "N" if (y % 3 == 0) else "M" for x in range(w)) for y in range(h)]
    if t == "cranio" and f == "north": return "bbbaabbb bcccccca bccccccb bcccccca abccccba aabbbbaa qraaaarq rrrrrrrr".split()
    if f == "up":
        if t in CIMA: return cabe(CIMA[t].split(), w, h)
        if t == "rabo3": return ["".join("g" if y == h - 1 and min(x, w - 1 - x) > 0 else "h" if y >= h - 2 - (min(x, w - 1 - x) == 0) and min(x, w - 1 - x) < 2 else "b" if min(x, w - 1 - x) == 0 else "e" if x == w // 2 or dado(n, f, x, y) > 0 else "d" for x in range(w)) for y in range(h)]
        return costas(n, w, h)
    if f == "down":
        if t == "rabo3": return ["".join("g" if y > h - 3 else "a" if min(x, w - 1 - x) == 0 or y % 4 == 3 else "b" for x in range(w)) for y in range(h)]
        return ventre(n, w, h)
    col = [l[-1 if f == "north" else 0] for l in cabe(LADO[t].split(), max(2, 9), h)]
    if t == "rabo3": return ["".join("b" if min(x, w - 1 - x, y, h - 1 - y) else "a" for x in range(w)) for y in range(h)]
    return testa(n, col, w, h)


PINTAVEL = "yzabcdeqrstogh"
def mancha(n, f, x, y, w, h):
    """Quanto aquele quadradinho escurece na banana passada: 0 nada, 1 a beira da mancha, 2 o miolo."""
    s = sum((i + 3) * ord(k) for i, k in enumerate(n + f)); v = 0
    for i in range(max(1, w * h // 14)):
        a, b = (s * (i * 7 + 3) + i * 131) % 997 / 997 * w, (s * (i * 5 + 11) + i * 379) % 991 / 991 * h; r = .75 + ((s + i * 53) % 7) / 7 * 1.0; d = ((x + .5 - a) ** 2 + ((y + .5 - b) * .8) ** 2) ** .5; v = max(v, 2 if d < r * .62 else 1 if d < r else 0)
    return v
def pintar(m, extras=False):
    """As texturas de cada cubo; com `extras`, também as manchas da banana passada e a máscara do que acende (a vela e o chifre)."""
    saida, passada, luz_ = [], [], []
    for c in m.cubos:
        F, P, B = {}, {}, {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esq = c["lado"] == -1; g = TROCA.get(f, f) if esq else f; L = regra(c["tipo"], n, g, w, h)
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), L))
            if esq: L = vira(L)
            T = np.zeros((h, w, 4), np.uint8); Q = np.zeros((h, w, 4), np.uint8); G = np.zeros((h, w, 4), np.uint8)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    T[y, x] = (*(CORES[k] * (.74 if n == "anca" and f in ("north", "south") else 1)).round(), 255);   # dali só aparece o degrau em volta do peito e da cauda: na sombra, para não riscar o flanco
                    v = mancha(n, g, w - 1 - x if esq else x, y, w, h) if k in PINTAVEL else 0
                    if v: Q[y, x] = (104, 62, 22, 235) if v == 2 else (148, 96, 34, 200)
                    elif k in PINTAVEL: Q[y, x] = (150, 104, 40, 70)
                    if c["tipo"].startswith(("banana", "cabinho", "chifre")): G[y, x] = (*np.clip(np.array([96, 236, 74]) * (.45 + .55 * CORES[k].mean() / 190), 0, 255).round(), 255)
            F[f], P[f], B[f] = T, Q, G
        saida.append(F); passada.append(P); luz_.append(B)
    return (saida, passada, luz_) if extras else saida
