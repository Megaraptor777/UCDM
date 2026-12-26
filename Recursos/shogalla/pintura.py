"""
A pintura do Shogalla: couro vermelho em placas de poucos tons, sempre no mesmo desenho (nenhum grão solto), a barriga e o papo claros em faixas, as pernas que
escurecem até o preto e os espinhos quase pretos na raiz. `brilho` é a outra textura, a do que acende: os olhos, e com o fogo os espinhos, o papo e a língua.
O lado direito é o espelho do esquerdo.
"""
import numpy as np
from modelo import CHAO, MEIO, U, Z0, rot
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
    """As quatro vistas da imagem: perfil, frente, cima e baixo (de cima e de baixo ela o desenha mais comprido do que de perfil)."""
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 38, 0), Z0, CHAO - 38 * U, 900, U, 2000, 1125), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 38, -8), MEIO, CHAO - 38 * U, 420, U, 2000, 1125),
                cima=lambda: Camera((-1, 0, 0), (0, -1, 0), (0, 38, 0), 280, 520, 600, U, 2000, 1125), baixo=lambda: Camera((1, 0, 0), (0, 1, 0), (0, 38, 0), 723, 520, 600, U, 2000, 1125))[v]()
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


# couro: A a mais escura até E a mais clara; barriga: l clara, m meio, s sulco, b beirada; preto: k K, unha u U; espinho: 1 raiz, 2 meio, 3 ponta
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(A="4c161b", B="611d22", C="702527", D="7c2a2b", E="8d3233", l="b46c62", m="a3554f", s="8b3f3f", b="85343a", k="1c1213", K="261819", u="5c4848", U="7a6262", X="2a0d10",
        W="e3e2dc", w="c9c8c2", T="d9544f", t="b8403f", O="ff6a18", R="f01c08", r="c80c04").items()}
CORES.update({"1": np.array([36, 19, 20.]), "2": np.array([76, 27, 33.]), "3": np.array([116, 41, 45.])})
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k: T[y, x, :3] = CORES[k]
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x


# as placas do couro: dois por dois quadradinhos, cada fila deslocada; os tons se repetem numa ordem fixa
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 1, -1, 0, 1, 0, -1, 1)
for i in range(9): a, b = CORES["ABCDE"[i // 2]], CORES["ABCDE"[min(4, i // 2 + 1)]]; CORES["c%d" % i] = (a + b) / 2 if i % 2 else a
def couro(x, y, tom=2, semente=0):
    """`tom`: 0 o mais escuro, 4 o mais claro."""
    fila = (y + semente) // 2; placa = (x + fila + semente * 3) // 2; return "c%d" % max(0, min(8, 2 * tom + ORDEM[(placa * 5 + fila * 7 + semente) % 17]))
def semente(n): return sum(map(ord, n)) % 13


def faixas(x, y, w, h, passo=4, desvio=0):
    """A barriga: placas claras com um sulco entre uma e outra; o sulco some perto das beiradas."""
    b = min(x, w - 1 - x); k = (y + desvio) % passo
    if b == 0: return "b"
    if k == passo - 1: return "s" if 1 < b else "b"
    if b == 1: return "m" if k == 1 else "b"
    return "m" if k == 0 and b < w // 4 + 1 or b == 2 and k != 1 else "l"
def tronco(n, F):
    s = semente(n); peito = n == "peito"
    def cor(f, x, y, w, h):
        if f == "north":
            if not peito: return faixas(x, y, w, h, 4, 1)
            m = abs(x - (w - 1) / 2)          # os dois peitos, com o sulco no meio
            if y < 1 or m > w / 2 - 1.1: return "b"
            if y >= h - 2: return faixas(x, y, w, h, 4, 2)
            if m < 1: return "s" if y > 1 else "m"
            return "b" if m > w / 2 - 2.1 and y in (1, 5, 9) else "m" if y in (1, 5, 9) or m > w / 2 - 2.1 or m < 2 and y in (2, 10) else "s" if y == 8 and m > 3 else "l"
        if f == "up": return couro(x, y, 4 if y < 4 else 3, s)
        if f == "down": return couro(x, y, 1, s) if peito else faixas(x, y, w, h)          # a de baixo do peito aparece no lombo quando ele se deita
        if f == "south": return couro(x, y, 1, s)
        z = frente(f, x, w)
        if z < (2 if peito else 3) - (y < h - 5) and y >= h - (5 if peito else 9): return "m" if y % 4 else "s"
        return couro(z, y, 3 if z < 2 else 1 if 3 < z < 7 and y > 1 else 2, s)
    pinta(F, cor)
def ventre(n, F): pinta(F, lambda f, x, y, w, h: "C" if f == "north" else faixas(x, y, w, h) if f == "down" else "m" if f in ("west", "east") and y >= h - 2 else "B")
def pescoco(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("up", "south"): return couro(x, y, 3 if f == "up" else 2 if min(x, w - 1 - x) < 3 else 1, s)
        if f in ("north", "down"): return "B"
        z = frente(f, x, w); return "A" if y % 5 == 4 and 1 < z < w - 2 else couro(z, y, 1 if z < 2 else 2, s)          # os sulcos, atravessados
    pinta(F, cor)
def papo(n, F): pinta(F, lambda f, x, y, w, h: faixas(x, y, w, h, 4, 1) if f == "north" else ("s" if y % 4 == 2 else "m") if f in ("west", "east") and frente(f, x, w) < 2 else "b" if f in ("west", "east") and frente(f, x, w) < 4 else "m" if f == "up" else "B")


def cranio(n, F):
    def cor(f, x, y, w, h):
        if f == "north": return "r" if y == 2 and x in (0, w - 1) else "A" if y in (1, 3) else couro(x, y, 1, 4)
        if f == "up": return couro(x, y, 3 if y < 7 else 2, 2)
        if f == "down": return "t" if y > h - 4 and 1 < x < w - 2 else "X"
        if f == "south": return couro(x, y, 1, 2)
        z = frente(f, x, w)
        if y == 2 and z < 2: return "OR"[z]
        if y == 1 and z < 5 or y == 2 and z < 4 or y == 3 and z < 2: return "A"
        return "A" if y == h - 1 and z < 5 else couro(z, y, 1 if y > 3 and 3 < z < 7 else 2, 5)
    pinta(F, cor)
def focinho(n, F):
    def cor(f, x, y, w, h):
        if f == "down": return "X" if x in (0, w - 1) or y == h - 1 else "t"          # o céu da boca
        if f == "north": return "X" if y == 1 and x in (2, w - 3) else "A" if y == h - 1 else "E" if y == 0 else "C" if y == 2 else "D"
        if f == "up": return couro(x, y, 3, 1)
        if f == "south": return "A"
        z = frente(f, x, w); return "A" if y == h - 1 else couro(z, y, 3 if y == 0 else 2, 7)
    pinta(F, cor)
def sobrancelha(n, F): pinta(F, lambda f, x, y, w, h: ("E" if 0 < y < h - 1 and (x + y) % 3 else "D") if f == "up" else "A" if f == "down" else "D" if y == 0 else "B")
def mandibula(n, F):
    s = semente("mandibula")
    def cor(f, x, y, w, h):
        if f == "up": return "X" if n.startswith("mandibula") and 0 < x < w - 1 else "D"
        if f == "down": return "m" if 2 < x < w - 3 and y > 0 else "C"
        if f in ("north", "south"): return couro(x, y, 1, s)
        z = frente(f, x, w); return couro(z, y, 3 if y == 0 else 1 if y == h - 1 else 2, s)
    pinta(F, cor)
def queixo(n, F): pinta(F, lambda f, x, y, w, h: ("X" if x in (0, w - 1) or y == 0 else "t") if f == "up" else ("m" if 1 < x < w - 2 and y < h - 1 else "C") if f == "down" else ("A" if x % 2 else "C") if y == 0 else "C" if y == 1 else "B")
def lingua(n, F): pinta(F, lambda f, x, y, w, h: "t" if f != "up" or abs(x - (w - 1) / 2) < 1 and y > 1 else "T")
def dente(n, F): pinta(F, lambda f, x, y, w, h: "w" if f in ("up", "down") else "W")
def palpebra(n, F): pinta(F, lambda *a: "B")


def cauda(n, F):
    """Couro em cima, com o fim de cada anel escuro; embaixo, as faixas da barriga."""
    s = semente(n); baixo = 3 if n in ("cauda1", "cauda2") else 2
    def cor(f, x, y, w, h):
        if f == "up": return "B" if y == h - 1 and n != "cauda5" else couro(x, y, 3, s)
        if f == "down": return "b" if x in (0, w - 1) else "s" if (h - 1 - y) % 4 == 3 else "l" if 1 < x < w - 2 else "m"
        if f in ("north", "south"): return ("m" if 0 < x < w - 1 else "b") if y >= h - baixo else couro(x, y, 2, s)
        z = frente(f, x, w)
        if y >= h - baixo: return "b" if z % 4 == 3 else "l" if y == h - 1 else "m"
        return "A" if y == h - baixo - 1 else "B" if z == w - 1 and n != "cauda5" else couro(z, y, 3 if y == 0 else 2, s)
    pinta(F, cor)


def coxa(n, F):
    def cor(f, x, y, w, h):
        if f in ("north", "up"): return "C" if f == "north" and y in (4, 9) else couro(x, y, 4, 3)
        if f == "south": return couro(x, y, 1 if y < h - 3 else 0, 3)
        if f == "down": return "A"
        z = frente(f, x, w); return "D" if z == 0 else couro(z, y, 1 if z > w - 3 or y > h - 3 else 3 if z < 4 else 2, 3)
    pinta(F, cor)
def canela(n, F):
    """Vermelha no joelho e preta no pé, em degraus."""
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 3, 6)
        if f == "down": return "k"
        z = x if f in ("north", "south") else frente(f, x, w); q = y + (z // 2) % 2 + (0 if f == "north" else z // 3 if f != "south" else 2)          # atrás escurece antes
        return "D" if f == "north" and y == 0 else couro(z, y, 2, 6) if q < 4 else couro(z, y, 1, 6) if q < 6 else "A" if q < 8 else "X" if q < 10 else "K" if q < 11 else "k"
    pinta(F, cor)
def tornozelo(n, F): pinta(F, lambda f, x, y, w, h: "k")
def pe(n, F): pinta(F, lambda f, x, y, w, h: ("K" if (x // 2 + y // 2) % 2 else "X" if y == h - 1 else "k") if f == "up" else ("K" if 1 < x < w - 2 and 1 < y < h - 2 and (x // 2 + y // 3) % 2 else "k") if f == "down" else "K" if y == 1 and x % 4 < 2 else "k")
def dedo(n, F):
    """A unha é a ponta clara do dedo."""
    def cor(f, x, y, w, h):
        if f == "north": return "U" if y == 0 else "u" if y == 1 else "K"
        if f == "up": return "U" if y == 0 else "u" if y == 1 else "K"
        if f == "down": return "K" if y < 2 else "k"
        if f == "south": return "k"
        z = frente(f, x, w); return ("u" if y == 0 else "K") if z < 2 and y < h - 1 else "k"
    pinta(F, cor)
def espinho(n, F, D):
    c = lambda k: {"#": "1", "o": "2", "+": "3"}[k]; pinta(F, lambda f, x, y, w, h: c(D[y][x if f == "west" else w - 1 - x]), ("west", "east")); pinta(F, lambda f, x, y, w, h: c(D[0][y]), ("up",)); pinta(F, lambda f, x, y, w, h: c(D[-1][y]), ("down",)); pinta(F, lambda f, x, y, w, h: c(D[y][0 if f == "north" else -1]), ("north", "south"))
REGRA = dict(tronco=tronco, ventre=ventre, pescoco=pescoco, papo=papo, cranio=cranio, focinho=focinho, sobrancelha=sobrancelha, mandibula=mandibula, queixo=queixo, lingua=lingua, dente=dente, palpebra=palpebra, cauda=cauda, coxa=coxa, canela=canela, tornozelo=tornozelo, pe=pe, dedo=dedo)


def espelha(m, saida):
    nome = {c["nome"]: i for i, c in enumerate(m.cubos)}
    for i, c in enumerate(m.cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida
def pintar(m):
    saida = []
    for c in m.cubos:
        if c["lado"] == 1: saida.append(None); continue
        F = {f: np.full((*tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in FACES}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        if c["tipo"] == "espinho": espinho(n, F, c["desenho"])
        else: REGRA[c["tipo"]](n, F)
        saida.append(F)
    return espelha(m, saida)


BRASA = {"1": (150, 22, 4), "2": (242, 78, 14), "3": (255, 196, 92)}
def brilho(m, T):
    """O que acende, preto no resto: cada osso é desenhado com a força que o jogo der (ver ShogallaRenderer)."""
    acha = {tuple(CORES[k].astype(int)): v for k, v in {**{k: v for k, v in BRASA.items()}, "O": (255, 120, 30), "R": (240, 28, 8), "r": (200, 12, 4)}.items()}; ardente = {tuple(CORES[k].astype(int)): v for k, v in dict(s=(255, 128, 26), l=(96, 22, 4), m=(150, 44, 8), b=(40, 8, 2), T=(255, 110, 30), t=(220, 70, 14)).items()}; out = []
    for c, F in zip(m.cubos, T):
        g = {}
        for f, t in F.items():
            q = np.zeros_like(t)
            for y in range(t.shape[0]):
                for x in range(t.shape[1]):
                    v = (ardente if c["tipo"] in ("papo", "lingua") else acha if c["tipo"] in ("espinho", "cranio") else {}).get(tuple(int(a) for a in t[y, x, :3]))
                    if v: q[y, x] = (*v, 255)
            g[f] = q
        out.append(g)
    return out
