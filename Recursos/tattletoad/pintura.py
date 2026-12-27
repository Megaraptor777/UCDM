"""
A pintura do Tattletoad: os quadradinhos vêm da imagem (TELAS, lidos dela um por um e acertados numa paleta curta); o que ela não mostra (costas, solas, palmas, boca
por dentro, roupas dos ofícios) é pintado à mão no mesmo jeito. O lado direito é a medida do esquerdo.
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
    return dict(perfil=lambda: Camera((0, 0, -1), (-1, 0, 0), (0, 0, 0), Z0, CHAO, 9000, U, 924, 694), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 0, 0), X0, CHAO, 9000, U, 924, 694))[v]()
def girada(guinada, altura, L, A, esc, alvo, D=130):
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



# a paleta: pele (a a mais escura, h a mais clara), boca e barriga claras (m n o), camiseta (s t u v x), jeans (i j k l q r), cinto (B C), fivela (y z Y Z), olhos (W w P Q), membrana (M N O),
# boca por dentro (A D) e língua (E U); palha (1 2 3), fita (4 5), couro (6 7 8 9), vinho (R S T), casco (F G H I) e a borda dele (L J K)
def _c(t, k=1.0): return {n: np.minimum(np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) / k, 255) for n, v in (x.split("=") for x in t.split())}
CORES = {**_c("a=2f582d b=3a663a c=3f6c3b d=447341 e=487743 f=4c7b45 g=508048 h=54854a m=6d8c52 n=759457 o=84a35d s=414140 t=4b4b4b u=525252 v=5b5b5a x=666666 i=303c55 j=364761 k=3c4b6b l=3e4e6e q=455878 r=4f6488 B=4b3622 C=3a2b1a y=d3b244 z=cca21c Y=c09318 Z=b17d1a", .8),
         **_c("W=f1f1ef w=dcd9dc P=070708 Q=17171a M=8cb069 N=7ea35f O=6f9553 A=5e2430 D=7a3340 E=cf6f7e U=e08b97 1=b98d3c 2=d2aa54 3=e6c675 4=8f3329 5=ab4336 6=56351c 7=6e4626 8=855832 9=c7a069 R=5d1f30 S=752a3e T=8d374d F=3b5529 G=527536 H=6b9145 I=86ab58 L=86703f J=a48c53 K=c4ab6b")}


def liso(k, w, h): return [k * w] * h
def manchas(w, h, base, clara, escura, s):
    """A pele: uma cor, com manchas pequenas de duas por uma, sempre no mesmo desenho."""
    q = [[base] * w for _ in range(h)]; r = np.random.RandomState(s)
    for k, n in ((clara, w * h // 14), (escura, w * h // 11)):
        for _ in range(n):
            x, y, d = r.randint(w), r.randint(h), r.randint(2)
            for i in range(2): X, Y = min(w - 1, x + i * (1 - d)), min(h - 1, y + i * d); q[Y][X] = k
    return ["".join(l) for l in q]
def vira(L): return [l[::-1] for l in L]
def degrau(w, h, *ks): """Faixas de cima para baixo."""; return [ks[min(len(ks) - 1, y * len(ks) // h)] * w for y in range(h)]
def moldura(w, h, dentro, fora): return [fora * w if y in (0, h - 1) else fora + dentro * (w - 2) + fora for y in range(h)]


# lidos da imagem; `east` é o lado direito dele, com a frente na última coluna
TELAS = dict(
    testa=dict(north=["ddddddchcdddddd", "ccccccdddcccccc"], east=["cddbcccccb", "ccbbbbbbbb"], south=["cddccdccccdccdc", "ccccbcccccbcccc"], up=["eeeeeeefeeeeeee"] * 2 + ["eeeeeedfdeeeeee"] * 2 + ["eeeeeedddeeeeee", "eeeeeeefeeeeeee", "eedeefffffeedee", "edeefffffffeede", "eeeeffffffeeeee", "deeeeeffeeeeeed"]),
    cranio=dict(north=["eggeegghhhggeegge", "dgeeecaeheaceeegd", "eddeeeeeeeeeeedde", "bbbceeeeeeeeecbbb", "bbbbbbbbbbbbbbbbb"], east=["dedddddddddfdd", "dfdddfdddddbfd", "dddddddbbddddd", "ddbbdddmbbeddd", "bcdeedbmmnbbbb"],
                south=["ddeddddddddddeddd", "dfddddcddddfdddfd", "dddcddddddddcdddd", "cddddfdddddddddbc", "bccddddcccddddccb"]),
    nuca=dict(north=liso("b", 17, 2), east=["bbbccccm", "bbbbbbbb"], south=["bcccccccccccccccb", "bbbbcccccccccbbbb"], down=liso("b", 17, 8)),
    labio=dict(north=["nooocccbbbbcccooon"], east=["bbbbb"], up=["gfffeeeeeeeeeefffg"] + ["eeeeeeeeeeeeeeeeee"] * 4, down=liso("D", 18, 5), south=liso("b", 18, 1)), beico=dict(north=["nnooonnnnnnnnooonn"], east=["mmnnnnnn"], south=liso("m", 18, 1), down=liso("m", 18, 8)),
    queixo=dict(north=["nnooooooooooonn", "nnnnnnnnnnnnnnn"], east=["mmmmmmbhoonnn", "mmmmmmmmmmmmm"], south=liso("m", 15, 2), down=["nnnnnnnnnnnnnnn"] * 3 + ["nnnoooooooooonn"] * 5 + ["mnnnnnnnnnnnnnm"] * 3 + ["mmmmmmmmmmmmmmm"] * 2),
    olho=dict(north=["efffge", "eWWWWe", "WWWWWe", "WWWWWe", "dWWWwc", "bddddb"], east=["eggggd", "deegge", "cdddfW", "bcdddW", "bbcddb", "bbbbbb"], west=["deeddd", "dddcdd", "cddddc", "ccdddc", "bbcccb", "bbbbbb"], south=["deeeed", "ddeddd", "cddddc", "cdddcc", "bccccb", "bbbbbb"], up=["eeffee", "efggfe", "eggggf", "egggge", "effgfe", "deeeed"]),
    pescoco=dict(north=["ccccc", "bcccb", "bcccb", "bbbbb"], east=["bbccc"] * 3 + ["bbbbb"], south=["ccccc", "bcccb", "bcccb", "bbbbb"]),
    peito=dict(north=["buseeeeeeesub", "cuseemnmeesuc", "dusenooonesud", "duvsooooosvud", "suvvsssssvvus", "svvvvvvvvvvvs", "tuvvvvvvvvvut", "ttsuuvvvuustt", "ttuvvvvvvvutt", "ttuvvvvvvvutt"], east=["bbbccccbc", "cccccccbc", "bcccccccc", "bbcccccbc", "bbcccccbc", "sbbcccbbs", "tssbbbsst", "tttsssttt", "tuttttuts", "tuttttuts"],
               south=["buscccccccsub", "cuscccdcccsuc", "cuvscccccsvuc", "cuvvscccsvvuc", "suvvvsssvvvus", "svvvvvvvvvvvs", "tuvvvvvvvvvut", "ttuuvvvvvuutt", "ttuvvvvvvvutt", "ttuvvvvvvvutt"], up=["evueeeeeeeuve", "evudeeeeeduve"] + ["evuddddddduve"] * 5 + ["evudeeeeeduve", "evueeeeeeeuve"], down=liso("t", 13, 9)),
    barriga=dict(north=["uuuxxxxxxxxuuu", "uuvvvvvvvvvvuu", "suvvvvvvvvvvus", "suuvvvvvvvvuus", "ssstuuuuuutsss"], east=["uuuuuuuuuvu", "uuuuvvvvvuu", "suuuvvvvvus", "suuuuuuuuts", "sssttttttss"], south=["uuuuvvvvvvuuuu", "uuvvvvvvvvvvuu", "suuvvvvvvvvuus", "suuuuvvvvuuuus", "sssttuuuuttsss"], up=moldura(14, 11, "v", "x"), down=liso("s", 14, 11)),
    quadril=dict(north=["BBlBBBBBBBBlBB", "CCjCCCCCCCCjCC", "kkijkkkkkkjikk", "iijlkkijkkljii", "kkkkkkijkkkkkk", "lkkkkkijkkkkkl"], east=["BBBlBBBlBBB", "CCCjCCCjCCC", "jkjkkkkkiij", "jkkkkkkkkji", "kkklkkkkkjj", "kkkkkkkkjjj"], south=["BBlBBBllBBBlBB", "CCjCCCjjCCCjCC", "kkkkkkijkkkkkk", "kiiiikijkiiiik", "kjllljijjllljk", "kkjjkkijkkjjkk"], up=liso("k", 14, 11), down=moldura(14, 11, "i", "j")),
    fivela=dict(north=["zyyz", "YBBY", "ZZzY"], east=["Y", "Z", "Y"], up=["zyyz"], down=["ZZZZ"], south=liso("Y", 4, 3)),
    braco=dict(east=["ccdc", "ffhh", "fggg", "edgg", "ddfd", "degd", "deed", "bdde", "ccdc", "cccc"], north=["fed", "ffd", "ged", "eec", "dec", "edc", "ddc", "dcc", "dcb", "ccb"], south=["dfe", "dfd", "cde", "ced", "cdd", "bde", "cdd", "bcd", "bcc", "bbc"], west=["dccc", "dcdc", "ccdc", "ccbc", "cccc", "bccc", "cccb", "bccc", "bccb", "bbbb"], up=["gfe", "ggf", "gff", "fed"], down=liso("b", 3, 4)),
    antebraco=dict(east=["bccc", "ddcd", "dedd", "dfed", "dddc", "ddbd", "bddd", "bbdc", "bbcb"], north=["ccb", "edb", "eec", "eec", "dec", "eec", "eec", "dec", "ccb"], south=["bcc", "cdd", "cde", "bdd", "ced", "cdd", "bdc", "bcc", "bbc"], west=["cbbb", "cccc", "ccdc", "cccc", "bccc", "cdcc", "cccb", "cccb", "bbbb"], up=liso("d", 3, 4), down=liso("b", 3, 4)),
    palma=dict(east=["bccdc", "cddcc", "cdddc", "ccddc", "ccbdb"], north=["dec", "eed", "ddc", "ddc", "dcc"], south=["cdd", "ced", "cdd", "bcd", "bcc"], west=["deeed", "efffe", "efgfe", "deffe", "ddeed"], up=["eee", "eff", "eff", "efe", "eee"], down=["dcc"] * 5),
    coxa=dict(north=["kkkkkj", "kkkkkj", "lkkkkj", "llkkki", "lkllli", "lqqqli", "qqqqli", "qrqqqi", "qqqqli"], east=["jkkkj", "jkkkj", "kkkkj", "kklkk", "kkkkk", "kkkkj", "jkkkj", "jkjji", "jjjji"], south=["jkkkkj", "jkkkkj", "ikkkkj", "ikklkj", "ijkkkj", "ijkkjj", "iijjjj", "ijkkji", "iijjii"], west=["ijjji", "jjjji", "jjjij", "ijjji", "ijjii", "jjjii", "ijjii", "iijii", "iiiii"], up=liso("l", 6, 5), down=liso("i", 6, 5)),
    canela=dict(north=["qrrqj", "jjjjj", "jjjji", "kjjji", "jjjji", "jjjii", "iijii"], east=["qqqq", "kkjj", "lkkj", "kkkj", "kkjj", "kjji", "jjii"], south=["kllkj", "jkkkj", "jkkjj", "ijkjj", "ijjkj", "ijjji", "iiiii"], west=["kkkj", "iiji", "ijii", "ijji", "iiji", "iiii", "iiii"], up=liso("r", 5, 4), down=liso("i", 5, 4)),
    barra=dict(north=["qrrrrq", "kllllk"], east=["qqrrq", "klllk"], south=["qrrrrq", "kllllk"], west=["lqqql", "jkkkj"], up=liso("r", 6, 5), down=liso("i", 6, 5)))


def regra(tipo, n, f, w, h):
    """O que não está em TELAS."""
    s = sum(map(ord, n + f)) % 97
    if tipo == "queixo" and f == "up": return moldura(15, 13, "A", "D")
    if tipo == "beico" and f == "up": return ["nooooooooooooooooon"[:w]] + ["n" + "D" * (w - 2) + "n"] * (h - 1)
    if tipo == "cranio" and f == "up": return manchas(w, h, "e", "g", "d", 5)
    if tipo == "cranio" and f == "down": return ["D" * w] * 3 + ["A" * w] * (h - 3)          # o céu da boca
    if tipo == "papo": return moldura(w, h, "o", "n") if f == "down" else liso("n", w, h)
    if tipo == "pupila": return [("PQ" * w)[y % 2:y % 2 + w] for y in range(h)]
    if tipo == "palpebra": return liso(dict(up="f", down="b").get(f, "e"), w, h)
    if tipo == "lingua": return liso("U" if f == "up" else "E", w, h)
    if tipo == "dedo": return degrau(w, h, "d", "c") if f in ("north", "east") else liso("c", w, h)
    if tipo == "ventosa": return liso("g", w, h) if f == "up" else liso("n", w, h) if f == "down" else ["g" * w, "e" * w][:h] if f != "west" else ["e" * w, "f" * w][:h]
    if tipo == "pe": return moldura(w, h, "n", "m") if f == "down" else manchas(w, h, "e", "f", "d", s) if f == "up" else degrau(w, h, "d", "c")
    if tipo == "pedo": return liso("n", w, h) if f == "down" else [("f" if y < 2 else "e" if y < 4 else "d") * w for y in range(h)] if f == "up" else liso("d", w, h)
    if tipo == "pventosa": return liso("o", w, h) if f == "down" else ["gh"[:w].ljust(w, "g"), "g" * w][:h] if f == "up" else liso("e", w, h)
    if tipo == "membrana": return [("M" if y < h - 3 else "N" if y < h - 1 else "O") * w for y in range(h)] if f in ("up", "down") else liso("O", w, h)
    # --- as roupas
    if tipo == "palha":          # palha trançada: anéis na aba, voltas na copa
        if f in ("up", "down"): return ["".join("1" if (d := min(x, w - 1 - x, y, h - 1 - y)) == 0 or d % 4 == 3 else "3" if d % 4 == 1 and f == "up" else "2" for x in range(w)) for y in range(h)]
        return ["32123"[y % 5] * w for y in range(h)]
    if tipo == "carneira": return liso("1", w, h)
    if tipo == "fita": return liso("5" if f in ("north", "up") else "4", w, h)
    if tipo == "colete":          # couro liso com costura clara na beira
        q = [["7"] * w for _ in range(h)]
        if f == "south" and w > 6:
            for x in range(2, w - 2): q[1][x] = "8"
            q[-1] = ["6"] * w; q[-2] = ["7" if x % 2 else "8" for x in range(w)]
        elif f == "north" and w == 4: q = [["8", "7", "7", "9"] for _ in range(h)]; q[-1] = ["6", "6", "6", "9"]
        elif f == "north": q = [["6"] * w for _ in range(h)]
        elif n == "colete_lado" and f == "east": q[0] = ["9"] * w
        elif n == "colete_bl": q[-1] = ["6"] * w
        elif f == "up": q = [["8"] * w for _ in range(h)]
        return ["".join(l) for l in q]
    if tipo == "manto": return ["T" * w] + ["S" * w for y in range(h - 2)] + ["yz" * (w // 2) + "y" * (w % 2)] if f not in ("up", "down") else moldura(w, h, "T", "S") if f == "up" else liso("R", w, h)
    if tipo == "broche": return ["yz", "zY"][:h] if w == 2 else liso("Y", w, h)
    if tipo == "gola": return ["T" * w, "S" * w][:h] if f not in ("up", "down") else liso("S", w, h)
    if tipo == "capa":
        if f in ("up", "down"): return liso("R" if f == "up" else "z", w, h)
        q = ["".join("R" if x % 6 == 4 else "T" if x % 6 in (0, 1) else "S" for x in range(w)) for y in range(h)] if f == "south" else ["R" * w] * h
        return q[:-2] + ["y" * w, "z" * w] if n == "capa2" else q
    if tipo == "bolsa": return ["7" * w] * (h - 1) + ["6" * w] if f not in ("up", "down") else liso("6", w, h)
    if tipo == "aba_bolsa":
        q = [["8"] * w for _ in range(h)]
        if f not in ("up", "down"):
            q[-1] = ["9" if (x % 2 == 0) else "7" for x in range(w)]
            if f == "east": q[1][w // 2] = "y"; q[2][w // 2] = "z"
        return ["".join(l) for l in q]
    if tipo == "alca": return liso("7", w, h) if h < 3 else ["8" * w if y % 4 == 1 else "7" * w for y in range(h)]
    if tipo == "casco":          # escudos de tartaruga: linha escura em volta, luz em cima
        L = 5; T = h if h < 5 else 5
        return ["".join("F" if (y % T == T - 1) or (x + (y // T % 2) * 2) % L == L - 1 else "I" if y % T == 0 else "H" if y % T < T - 2 else "G" for x in range(w)) for y in range(h)]
    if tipo == "borda": return ["".join("L" if (x + (f in ("east", "west"))) % 3 == 2 else "K" if y == 0 else "J" for x in range(w)) for y in range(h)] if f != "down" else liso("L", w, h)
    return manchas(w, h, "d", "e", "c", s)


def pintar(m):
    saida = []
    for c in m.cubos:
        F = {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); g, esp = f, False; t = TELAS.get(c["tipo"], {})
            if c["lado"] == -1: g, esp = TROCA.get(f, f), True          # o esquerdo é o espelho do direito
            elif c["lado"] == 0 and f == "west" and "west" not in t: g, esp = "east", True
            L = t.get(g) or regra(c["tipo"], n, g, w, h); L = vira(L) if esp else L
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), [len(l) for l in L], len(L)))
            T = np.zeros((h, w, 4), np.uint8)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    if k != ".": T[y, x, :3] = CORES[k].round(); T[y, x, 3] = 255
            F[f] = T
        saida.append(F)
    return saida
