"""
A pintura do Fire Lurker: couro vermelho em placas de poucos tons, sempre no mesmo desenho (nenhum grão solto), a barriga em anéis, a garganta em escudos, e o
abdômen, os chifres e os dedos pretos. `brilho` é a outra textura, a do que acende: os olhos, sempre, e a boca e a garganta antes do fogo.
O lado direito é o espelho do esquerdo.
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
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 4000, U, 1248, 832), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 22, 0), 312, CHAO - 22 * U, 4000, U, 1248, 832),
                cima=lambda: Camera((0, 0, 1), (0, -1, 0), (0, 0, 0), Z0 - 623, 624.5, 4000, U, 1248, 832), baixo=lambda: Camera((0, 0, 1), (0, 1, 0), (0, 0, 0), Z0, 624.5, 4000, U, 1248, 832))[v]()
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


# couro: A a mais escura até E a mais clara; preto do abdômen: p q r s; chifre: h H i; dedo: k K; unha: u; dente: d D; boca: X fundo, g gengiva, t T língua
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(A="6b1516", B="851c1a", C="9c2520", D="ae2e27", E="c23a31", F="50100f", p="191414", q="241c1d", r="2f2627", s="40383d", h="1c1317", H="281c21", i="3a2e35",
        k="131211", K="1f1d1d", l="2c2a2b", u="35312f", U="4a4541", d="96654c", D_="b78768", X="3c0a0c", g="7a2328", t="a83c40", T="c9565a", O="ffe343", o="f3c81f", n="350506").items()}
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k: T[y, x, :3] = CORES[k]
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x


# as placas: duas por duas, cada fila deslocada; os tons se repetem numa ordem fixa
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 1, -1, 0, 1, 0, -1, 1)
for i in range(9): a, b = CORES["ABCDE"[i // 2]], CORES["ABCDE"[min(4, i // 2 + 1)]]; CORES["c%d" % i] = (a + b) / 2 if i % 2 else a
for i in range(7): a, b = CORES["pqrs"[i // 2]], CORES["pqrs"[min(3, i // 2 + 1)]]; CORES["b%d" % i] = (a + b) / 2 if i % 2 else a
def placa(x, y, semente): fila = (y + semente) // 2; return ORDEM[((x + fila + semente * 3) // 2 * 5 + fila * 7 + semente) % 17]
def couro(x, y, tom=2.0, semente=0): """`tom`: 0 o mais escuro, 4 o mais claro."""; return "c%d" % max(0, min(8, round(2 * tom) + placa(x, y, semente)))
def negro(x, y, tom=1.0, semente=0): return "b%d" % max(0, min(6, round(2 * tom) + placa(x, y, semente)))
def semente(n): return sum(map(ord, n)) % 13


def aneis(x, y, w, h, passo=3, fase=0):
    """A barriga: anéis de lado a lado, com um sulco escuro entre eles, mais claros no meio."""
    m = min(x, w - 1 - x); return ("A" if m else "F") if (y + fase) % passo == passo - 1 else "B" if m == 0 else "C" if m < 3 or (x // 2 + y // passo) % 3 == 0 else "D"
def tronco(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "down": return aneis(x, y, w, h, 3)
        if f == "up": return couro(x, y, 2.6 if 0 < x < w - 1 else 2, s)
        if f in ("north", "south"): return couro(x, y, 1.5, s)
        return couro(x, y, 2.4 if y < h * .3 else 2 if y < h * .62 else 1.2 if y < h - 1 else .7, s)
    pinta(F, cor)
def cintura(n, F): pinta(F, lambda f, x, y, w, h: aneis(x, y, w, h, 3, 1) if f in ("down", "north") else couro(x, y, 1.0, 4))
def peito(n, F):
    """Embaixo, que é a frente do peito: duas placas largas em cima e os anéis abaixo delas. O topo, de onde saem os pescoços, é claro."""
    def cor(f, x, y, w, h):
        if f == "down":
            y = h - 1 - y; m = abs(x - (w - 1) / 2)          # 0 = junto dos pescoços
            if y == 0: return "B"
            if y < 7: return "F" if m < 1 else "A" if m > w / 2 - 1.1 or y in (1, 6) else "C" if 1.6 < m < w / 2 - 2.2 and 2 < y < 5 else "B"
            return "A" if m > w / 2 - 3.1 else "F" if (y - 7) % 3 == 0 else "B" if m > w / 2 - 4.1 or (x // 2 + y) % 3 == 0 else "C"
        if f == "north": return "E" if y == 0 or x in (0, w - 1) else couro(x, y, 3.2, 2)
        if f == "up": return couro(x, y, 2.7 if y > 1 else 3, 3)
        if f == "south": return couro(x, y, 1.4, 3)
        return couro(x, y, 2.5 if y < 4 else 2 if y < h - 3 else 1.2, 5)
    pinta(F, cor)
def abdomen(n, F):
    s = semente(n); um = n == "abdomen1"
    def cor(f, x, y, w, h):
        if f == "north": return negro(x, y, .7, s)
        if f == "south": return negro(x, y, 1 if y < h // 2 else .5, s)
        z = y if f == "up" else h - 1 - y if f == "down" else frente(f, x, w); fundo = h if f in ("up", "down") else w
        if um and z in (7, 8): return "p" if z == 7 else "q"          # o sulco no meio do gomo maior
        if z == fundo - 1 and not um: return "p"
        return negro(x, y, 1.5, s) if f == "up" else negro(x, y, .5, s) if f == "down" else negro(z, y, 1.6 if y < h * .25 else 1.05 if y < h * .6 else .4, s)
    pinta(F, cor)


def pescoco(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return "D"
        if f == "down": return "A"
        if f == "north":          # os escudos da garganta
            m = min(x, w - 1 - x); return "D" if y == 0 and n == "pescoco1" else "A" if y % 4 == 3 and m else "B" if m == 0 or m == 1 and (y // 4) % 2 else "C"
        z = (0 if f == "south" else frente(f, x, w)); return "D" if y == 0 and n == "pescoco1" else couro(x, y, 2.3, s) if f == "south" else couro(z, y, 2.2 if z < 3 else 1.7 if z < w - 2 else 1.1, s)
    pinta(F, cor)
def cranio(n, F):
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 3.3 if y < h - 3 else 2.6, 2)
        if f == "north": return couro(x, y, 1.6, 4)
        if f == "down": return "X" if y > h - 4 else "A"
        if f == "south": return couro(x, y, 1.6, 2)
        z = frente(f, x, w)
        if y == 3 and z in (2, 3): return "Oo"[z - 2]
        if y == 2 and 2 <= z <= 4 or y == 3 and z == 4: return "F"
        if y == 4 and z in (2, 3) or y == 1 and 2 <= z <= 4: return "B"
        return "A" if y == h - 1 else couro(z, y, 2.6 if y == 0 else 2, 5)
    pinta(F, cor)
def focinho(n, F):
    def cor(f, x, y, w, h):
        if f == "down": return "g" if x in (0, w - 1) or y == h - 1 else "t" if (h - 1 - y) % 3 else "g"          # o céu da boca
        if f == "north": return "n" if y == 1 and x in (0, w - 1) else "A" if y == h - 1 else "D" if y == 0 else "C" if 1 < x < w - 2 else "B"
        if f == "up": return couro(x, y, 3.2 if 0 < x < w - 1 else 2.8, 1)
        if f == "south": return "A"
        z = frente(f, x, w); return "n" if y == 1 and z == 0 else "A" if y == h - 1 else couro(z, y, 2.5 if y == 0 else 2, 7)
    pinta(F, cor)
def mandibula(n, F):
    s = semente("mandibula")
    pinta(F, lambda f, x, y, w, h: "X" if f == "up" else couro(x, y, 1.6, s) if f == "down" else "A" if y == 0 else couro(x, y, 2 if y == 1 else 1.5, s))
def queixo(n, F): pinta(F, lambda f, x, y, w, h: ("g" if x in (0, w - 1) or y == 0 else "X") if f == "up" else couro(x, y, 1.8, 3) if f == "down" else "C" if y == 0 else "B")
def lingua(n, F): pinta(F, lambda f, x, y, w, h: "t" if f != "up" or x == 1 and y > 1 else "T")
def dente(n, F): pinta(F, lambda f, x, y, w, h: "d" if f in ("up", "down") else "D_")
def palpebra(n, F): pinta(F, lambda *a: "B")
def chifre(n, F): pinta(F, lambda f, x, y, w, h: "i" if f == "up" else "h" if y == h - 1 else "i" if f in ("north", "west") and x == 0 and y < h - 2 else "H" if (x + y // 2) % 2 == 0 or y == 0 else "h")


def braco(n, F):
    s = semente(n); pinta(F, lambda f, x, y, w, h: couro(x, y, 1.6, s) if f in ("up", "down") else couro(x, y, (2.5 if 0 < x < w - 1 else 1.9) if 0 < y < h - 2 else 1.1, s))
def palma(n, F): pinta(F, lambda f, x, y, w, h: "A" if f == "up" else "B" if f == "down" else ("E" if 0 < x < w - 1 and y < h - 1 else "D") if f == "north" else ("C" if 0 < x < w - 1 and 0 < y < h - 1 else "B") if f == "south" else "C" if y < h - 1 else "B")
def dedo(n, F): pinta(F, lambda f, x, y, w, h: "k" if f in ("up", "down") else "l" if y == 1 and f != "south" else "K" if y == 0 else "k")
def unha(n, F): pinta(F, lambda f, x, y, w, h: "U" if y == 0 and f not in ("up", "down") else "u")
def pata(n, F):
    """Cada trecho: escuro nas juntas, claro no meio."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("up", "down"): return couro(x, y, 2.4 if f == "up" else 1, s)
        return couro(x, y, 1.0 if y >= h - 2 else 1.7 if y == 0 or x == w - 1 else 2.6, s)
    pinta(F, cor)
def pe(n, F): pinta(F, lambda f, x, y, w, h: couro(x, y, 2.6, 3) if f == "up" else ("A" if x in (0, w - 1) else "B" if (x // 2 + y) % 2 else "C") if f == "down" else "C" if y == 0 else "B")
REGRA = dict(tronco=tronco, cintura=cintura, peito=peito, abdomen=abdomen, pescoco=pescoco, cranio=cranio, focinho=focinho, mandibula=mandibula, queixo=queixo, lingua=lingua, dente=dente, palpebra=palpebra, chifre=chifre, braco=braco, palma=palma, dedo=dedo, unha=unha, pata=pata, pe=pe)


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
    """O que acende, preto no resto: cada osso é desenhado com a força que o jogo der (ver FireLurkerRenderer)."""
    olho = dict(O=(255, 226, 70), o=(240, 190, 30)); fogo = dict(D=(255, 150, 44), C=(255, 120, 26), B=(200, 64, 12), A=(110, 22, 4)); boca = dict(T=(255, 176, 70), t=(255, 128, 34), g=(190, 56, 12), X=(255, 104, 20)); out = []
    for c, F in zip(m.cubos, T):
        g = {}
        for f, t in F.items():
            regra = olho if c["tipo"] == "cranio" else boca if c["tipo"] == "lingua" or c["tipo"] in ("queixo", "mandibula") and f == "up" else fogo if c["tipo"] == "pescoco" and f == "north" else {}; acha = {tuple(CORES[k].astype(int)): v for k, v in regra.items()}; q = np.zeros_like(t)
            for y in range(t.shape[0]):
                for x in range(t.shape[1]):
                    v = acha.get(tuple(int(a) for a in t[y, x, :3]))
                    if v: q[y, x] = (*v, 255)
            g[f] = q
        out.append(g)
    return out
