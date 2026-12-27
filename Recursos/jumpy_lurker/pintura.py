"""
A pintura do Jumpy Lurker: couro roxo em placas de poucos tons, sempre no mesmo desenho (nenhum grão solto), a cabeça quadriculada em escamas, o pescoço com um escudo
claro na frente, riscos escuros no peito, a barriga em gomos, o abdômen preto e liso, os dedos quase pretos e os olhos azuis. `brilho` é a outra textura, a do que
acende. O lado direito é o espelho do esquerdo.
"""
import numpy as np
from modelo import CHAO, U, Z0, rot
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
    """As quatro vistas da imagem, todas na mesma escala."""
    q = lambda di, fr, alvo, cx, cy: (lambda: Camera(di, fr, alvo, cx, cy, 4000, U, 2000, 1500))
    return dict(perfil=q((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO), frente=q((-1, 0, 0), (0, 0, 1), (0, 22, 0), 1498, CHAO - 22 * U), cima=q((0, 0, 1), (0, -1, 0), (0, 0, 0), Z0, 451), baixo=q((0, 0, 1), (0, 1, 0), (0, 0, 0), Z0 + 963, 451))[v]()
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


# couro: F a mais escura, depois A até E; barriga: v w y z; preto do abdômen: p q r s; dedo: h H i; unha: u U; dente: d D_; boca: X fundo, g gengiva, t T língua
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(F="32173a", A="4a2351", B="5c2d64", C="6d3876", D="7b4284", E="8d5096", v="452049", w="5f3067", y="744080", z="814b8c",
        p="191a19", q="252525", r="2d2d2e", s="373738", h="2a1630", H="371d3e", i="462650", u="141016", U="272029", d="b3af9c", D_="dbd8c8", X="4a1a1e", g="7a3033", t="a8474a", T="c2605f", O="0f3f86", o="2a86ec", n="160c1a", P="7a4a86", Q="96609f").items()}
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k: T[y, x, :3] = CORES[k]
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x


# as placas: duas por duas, cada fila deslocada; os tons se repetem numa ordem fixa
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 2, -1, 0, 1, 0, -2, 1)
for i in range(9): a, b = CORES["ABCDE"[i // 2]], CORES["ABCDE"[min(4, i // 2 + 1)]]; CORES["c%d" % i] = (a + b) / 2 if i % 2 else a
for i in range(7): a, b = CORES["pqrs"[i // 2]], CORES["pqrs"[min(3, i // 2 + 1)]]; CORES["b%d" % i] = (a + b) / 2 if i % 2 else a
def placa(x, y, semente): fila = (y + semente) // 2; return ORDEM[((x + fila + semente * 3) // 2 * 5 + fila * 7 + semente) % 17]
def couro(x, y, tom=2.0, semente=0): """`tom`: 0 o mais escuro, 4 o mais claro."""; return "c%d" % max(0, min(8, round(2 * tom) + placa(x, y, semente)))
def negro(x, y, tom=1.0, semente=0): return "b%d" % max(0, min(6, round(2 * tom) + placa(x, y, semente)))
def escama(x, y, tom=2.0, s=0): """A cabeça: um quadriculado miúdo."""; return "c%d" % max(0, min(8, round(2 * tom) + ((x + y + s) % 2) * 2 - 1 + (placa(x, y, s) > 1)))
def semente(n): return sum(map(ord, n)) % 13
def mapa(linhas): return [l.split() for l in linhas.strip().split("\n")]


def tronco(n, F):
    """Gomos de cinco quadradinhos com um sulco entre eles, e as duas fileiras de baixo, já da barriga, escuras."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("north", "south"): return couro(x, y, 1.4, s)
        z = y if f == "up" else h - 1 - y if f == "down" else frente(f, x, w); sulco = z in (8, 13, 18)
        if f == "up": return ("A" if sulco else "B" if z < 8 and z > 6 else couro(x, y, 2.6 if x in (0, w - 1) else 3.1, s))
        if f == "down": m = min(x, w - 1 - x); return "A" if m == 0 else "F" if sulco or z == 3 else "v" if m == 1 or z in (4, 9, 14, 19) else "y" if m > 2 and (x // 2 + z // 3) % 3 else "w"
        if y >= h - 2: return "F" if y == h - 1 and z % 5 == 3 else "A"
        return ("A" if y else "B") if sulco else couro(z, y, 2.7 if y == 0 else 2.3 if y < h * .45 else 1.7, s)
    pinta(F, cor)
def peito(n, F):
    """Na frente três gomos escuros; de lado, a parte de baixo com quatro riscos, uma listra ao comprido e as escamas das costas."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return "D" if x in (0, w - 1) or y in (0, h - 1) else "C"
        if f == "down": return "A"
        if f == "north": m = min(x, w - 1 - x); return "D" if y == 0 else "F" if y % 4 == 0 else "A" if m == 0 or y % 4 == 1 and m == 1 else "v" if m == 1 or y % 4 == 3 else "w" if m < 4 else "y" if y % 4 == 2 else "w"
        if f == "south": return "D" if y == 0 else couro(x, y, 2.6, s)
        z = frente(f, x, w)
        if y == 0: return "E" if z > 5 else "D"
        if z == 5: return "F"
        if z < 5: return "A" if 1 <= z <= 3 and y % 2 == 0 and y < 10 else couro(z, y, 2.3 if z else 2.7, s)
        return "B" if z == 6 else couro(z, y, 2.5 if z < w - 1 else 3.0, s + 3)
    pinta(F, cor)
def pescoco(n, F):
    """Na frente um escudo só, claro no meio; de lado, liso, a listra escura e as placas das costas."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return "D" if x in (0, w - 1) or y in (0, h - 1) else "C"
        if f == "down": return "A"
        if f == "north": m = min(x, w - 1 - x, y, h - 1 - y); return "A" if min(x, w - 1 - x) == 0 or y == h - 1 else "w" if m == 0 or m == 1 else "y" if m == 2 else "z"
        if f == "south": return "D" if y == 0 else couro(x, y, 2.6, s)
        z = frente(f, x, w); return ("D" if z > 3 else "C") if y == 0 else "F" if z == 3 else couro(z, y, 2.0 if z else 2.4, s) if z < 3 else couro(z, y, 2.4 if z < w - 1 else 3.0, s + 2)
    pinta(F, cor)
def cernelha(n, F): pinta(F, lambda f, x, y, w, h: couro(x, y, 2.8 if f == "up" else 1.6, 5))
def papo(n, F): pinta(F, lambda f, x, y, w, h: "Q" if f == "north" and 0 < x < w - 1 and 0 < y < h - 1 else "P")
def cintura(n, F): pinta(F, lambda f, x, y, w, h: "A" if f in ("up", "west", "east") else "F")
def abdomen(n, F):
    """Preto e liso: claro no alto, um só tom escuro embaixo, um sulco no meio do gomo maior e um filete claro na borda de trás."""
    s = semente(n); um = n == "gomo2"
    def cor(f, x, y, w, h):
        if f == "north": return negro(x, y, 1.3 if y < h * .3 else .8 if y < h * .7 else .3, s)
        if f == "south": m = min(x, w - 1 - x, y, h - 1 - y); return "q" if m == 0 else negro(x, y, 1.4 if y < h // 2 else .9, s) if y < h * .8 else "q"
        z = y if f == "up" else h - 1 - y if f == "down" else frente(f, x, w); fundo = h if f in ("up", "down") else w
        if f == "down": return "p" if um and z == 6 else "q" if (x // 3 + z // 3) % 4 == 0 else "p"
        if um and z == 6: return "p"
        alto = f == "up" or y < h * .55
        if z == fundo - 1 and alto: return "s" if n in ("gomo2", "gomo3") else "q"
        if f == "up": return negro(x, y, 1.9, s)
        return "p" if y >= h * .76 else negro(z, y, 1.7 if y < h * .25 else 1.3 if y < h * .5 else .8, s)
    pinta(F, cor)


CRANIO = mapa("""
C C C C D C C C C B
A A A A A B D C D B
n F o F A C B D C C
B A A B D E D C B C
C C D D D D C B C C
C C C B A A A C C C
A A A A D D C C D B""")
JAW = mapa("""
D D D D D C D C C B
D D C D C D C D B B
C C D C C C C B B B""")
FOCINHO = mapa("""
C D C B C B C C C B
C B C C B D B C A B
D B C C B C C A C B
B D B C B C A C B B
A F B A B B A A A A""")
def cranio(n, F):
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 3.0 if 0 < x < w - 1 else 2.6, 2)
        if f == "north": return "X" if y == h - 1 else "D" if y == 0 else escama(x, y, 2.1, 1)
        if f == "down": return "X" if y < 6 else "A"
        if f == "south": return couro(x, y, 1.7, 2)
        return CRANIO[y][frente(f, x, w)]
    pinta(F, cor)
def focinho(n, F):
    """As narinas só na ponta: nenhuma mancha dos lados."""
    def cor(f, x, y, w, h):
        if f == "down": return "g"
        if f == "north": return "n" if y == 1 and x in (1, 5) else "A" if y == 2 and x in (1, 5) else ("D", "D", "C", "C", "B")[y] if 0 < x < w - 1 else ("C", "C", "C", "B", "A")[y]
        if f == "up": return "D" if y == 0 or x in (0, w - 1) else couro(x, y, 3.1, 4)
        if f == "south": return "A"
        return FOCINHO[y][frente(f, x, w)]
    pinta(F, cor)
def ceu(n, F): pinta(F, lambda f, x, y, w, h: "g" if f != "down" or x in (0, w - 1) or y % 3 == 0 else "t")
def mandibula(n, F): pinta(F, lambda f, x, y, w, h: ("X" if y > 3 else "g") if f == "up" else couro(x, y, 1.6, 6) if f == "down" else "B" if f == "south" else ("C" if y else "B") if f == "north" else JAW[y][frente(f, x, w)])
def queixo(n, F): pinta(F, lambda f, x, y, w, h: ("g" if x in (0, w - 1) or y == 0 else "X") if f == "up" else ("B" if x in (0, w - 1) else couro(x, y, 2.0, 1)) if f == "down" else ("D" if y == 0 else "C") if f == "north" else escama(frente(f, x, w), y, 2.2 if y else 1.8, 1))
def lingua(n, F): pinta(F, lambda f, x, y, w, h: "t" if f != "up" or x == 1 and y > 1 else "T")
def dente(n, F): pinta(F, lambda f, x, y, w, h: "D_" if f == "north" or f in ("west", "east") and y == 0 else "d")
def palpebra(n, F): pinta(F, lambda *a: "B")
def chifre(n, F): pinta(F, lambda f, x, y, w, h: "D" if f == "up" else "A" if f == "down" else ("C" if y == 0 else "B") if f in ("west", "east") else "D" if y == 0 else "C")


def braco(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("up", "down"): return "D" if f == "up" and (x in (0, w - 1) or y in (0, h - 1)) else couro(x, y, 2.7 if f == "up" else 1.0, s)
        return "B" if y == h - 1 else ("D" if 0 < x < w - 1 else "C") if f == "north" and n != "ombro" and y < h - 2 else couro(x, y, 2.8 if y < h * .35 else 2.1, s)
    pinta(F, cor)
def palma(n, F):
    """`north`: o dorso da mão, claro no meio; `south`: a palma, lisa."""
    pinta(F, lambda f, x, y, w, h: "D" if f == "up" else "H" if f == "down" else ("D" if y == 0 else "E" if 0 < x < w - 1 and y < h - 1 else "C") if f == "north" else ("B" if 0 < x < w - 1 and 0 < y < h - 1 else "A") if f == "south" else "C" if y < h - 1 else "B")
def dedo(n, F): p = n.startswith("polegar"); pinta(F, lambda f, x, y, w, h: "A" if f in ("up", "down") else (("C" if y == 0 else "B") if f != "south" else "B") if p else ("i" if y == 0 else "H") if f != "south" else "H")
def unha(n, F): pinta(F, lambda f, x, y, w, h: "U" if y == 0 and f not in ("up", "down") else "u")
def anca(n, F):
    """Uma moldura escura em volta de um miolo claro."""
    s = semente(n); pinta(F, lambda f, x, y, w, h: couro(x, y, 2.9, s) if f == "up" else "F" if f == "down" else "A" if y == h - 1 else "B" if min(x, w - 1 - x) == 0 or y == h - 2 else "D" if y == 0 else "C")
def pata(n, F):
    s = semente(n); pinta(F, lambda f, x, y, w, h: couro(x, y, 2.4 if f == "up" else 1, s) if f in ("up", "down") else "B" if y == h - 1 else ("D" if x == 0 else "C" if (y + s) % 5 else "B") if f in ("east", "north") else ("C" if x == 0 and (y + s) % 4 else "B"))
def joelho(n, F):
    """O joelho alto: claro em cima, escurecendo para baixo, com as quinas marcadas."""
    s = semente(n); pinta(F, lambda f, x, y, w, h: ("E" if x in (0, w - 1) or y in (0, h - 1) else "D") if f == "up" else "F" if f == "down" else "A" if y == h - 1 else ("C" if y < h - 3 else "B") if x in (0, w - 1) else couro(x, y, 3.0 if y < 3 else 2.4 if y < 5 else 1.7, s))
def tornozelo(n, F): pinta(F, lambda f, x, y, w, h: "n" if f == "down" or y >= h - 1 and f != "up" else "C" if f == "up" else "h" if y == h - 2 else "B" if x else "C")
def pe(n, F): pinta(F, lambda f, x, y, w, h: ("H" if (x + y) % 3 == 0 else "h") if f == "up" else "u" if f == "down" else "h")
REGRA = {k: globals()[k] for k in "tronco peito pescoco cernelha papo cintura abdomen cranio focinho ceu mandibula queixo lingua dente palpebra chifre braco palma dedo unha anca pata joelho tornozelo pe".split()}


def espelha(m, saida):
    nome = {c["nome"]: i for i, c in enumerate(m.cubos)}
    for i, c in enumerate(m.cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida
def pintar(m):
    saida = []
    for c in m.cubos:
        if c["lado"] == 1: saida.append(None); continue
        F = {f: np.full((*tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in FACES}; REGRA[c["tipo"]](c["nome"][:-2] if c["lado"] else c["nome"], F); saida.append(F)
    return espelha(m, saida)


def brilho(m, T):
    """O que acende, preto no resto: os olhos, sempre, e a garganta e a boca antes do cuspe (a força é o jogo que dá: ver JumpyLurkerRenderer)."""
    olho = dict(o=(46, 150, 255)); papo = dict(P=(96, 150, 40), Q=(150, 230, 70)); boca = dict(T=(0, 150, 14), t=(0, 112, 10), g=(10, 84, 8), X=(0, 96, 8)); out = []
    for c, F in zip(m.cubos, T):
        g = {}
        for f, t in F.items():
            regra = olho if c["tipo"] == "cranio" else papo if c["tipo"] == "papo" else boca if c["tipo"] == "lingua" or c["tipo"] in ("queixo", "mandibula") and f == "up" else {}; acha = {tuple(CORES[k].astype(int)): v for k, v in regra.items()}; q = np.zeros_like(t)
            for y in range(t.shape[0]):
                for x in range(t.shape[1]):
                    v = acha.get(tuple(int(a) for a in t[y, x, :3]))
                    if v: q[y, x] = (*v, 255)
            g[f] = q
        out.append(g)
    return out
