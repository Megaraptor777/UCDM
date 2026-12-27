"""
A pintura do Grim Lurker: couro verde em placas de poucos tons, sempre no mesmo desenho (nenhum grão solto), a garganta em escudos claros, uma listra escura de cada
lado do pescoço, o queixo oliva, e a cintura, o abdômen, os chifres e os pés pretos. `brilho` é a outra textura, a do que acende. O lado direito é o espelho do esquerdo.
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
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 4000, U, 1344, 756), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 22, 0), 1007.5, CHAO - 22 * U, 4000, U, 1344, 756),
                cima=lambda: Camera((0, 0, 1), (0, -1, 0), (0, 0, 0), Z0, 190, 4000, U, 1344, 756), baixo=lambda: Camera((0, 0, 1), (0, 1, 0), (0, 0, 0), Z0 + 676, 190.5, 4000, U, 1344, 756))[v]()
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


# couro: F a mais escura, depois A até E; oliva do queixo: 1 a 4; barriga: v w y z; preto: p q r s; chifre: h H i; unha: u U; dente: d D_; boca: X fundo, g gengiva, t T língua
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(F="16261b", A="1e3224", B="273f2c", C="305036", D="3b603f", E="477049", v="26392a", w="314a31", y="3d5a3a", z="486641",
        _1="4b6041", _2="5a714d", _3="69815a", _4="7a9168", p="121114", q="1c1b1e", r="28262b", s="36333b", h="17161a", H="222126", i="302e36", u="2a282e", U="3d3a43", d="a99a86", D_="d3c5aa", X="35100f", g="5a2221", t="8a3f3c", T="a85650", O="8f0d0a", o="d8322c", n="0b140f", P="3f5e3c", Q="567a4c").items()}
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
def semente(n): return sum(map(ord, n)) % 13


def escudos(x, y, w, h, passo=4):
    """Os escudos claros da garganta e do peito: um retângulo claro por gomo, com a borda escura."""
    m = min(x, w - 1 - x); k = y % passo
    return "B" if m == 0 else ("A" if m > 1 else "B") if k == passo - 1 else "w" if m == 1 else "z" if k in (0, 1) and m > 1 else "y"
def aneis(x, y, w, h, passo=4, fase=0): m = min(x, w - 1 - x); return ("v" if m else "A") if (y + fase) % passo == passo - 1 else "A" if m == 0 else "v" if m == 1 else "w" if m < 4 or (x // 2 + y // passo) % 3 == 0 else "y"
def escamas(x, y, s):
    """As escamas em losango das costas do pescoço e do peito, claras em fundo escuro."""
    k = (x + y) % 4 == 0 or (x - y) % 4 == 0; return "D" if (x + s) % 4 == 0 and (y + s) % 4 == 2 else "B" if k else "C"
def tronco(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "down": return aneis(x, y, w, h, 4)
        if f == "up": return ("A" if 0 < x < w - 1 else "B") if y % 6 == 5 else couro(x, y, 3.0 if 1 < x < w - 2 else 2.4, s)          # as costas, em três gomos
        if f in ("north", "south"): return "D" if y == 0 and f == "north" else couro(x, y, 1.3, s)
        z = frente(f, x, w)
        if y == h - 1: return "B"
        return "A" if y > h * .3 and z % 6 == 5 else couro(z, y, 2.7 if y < 2 else 2.1 if y < h * .5 else 1.1 if y < h * .8 else 1.7, s)
    pinta(F, cor)
def couraca(n, F, passo, listra):
    """O pescoço e o peito: escudos na frente, uma listra escura de lado e as escamas para trás dela."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return "D" if x in (0, w - 1) or y in (0, h - 1) else "C"
        if f == "down": return "A"
        if f == "north": return aneis(x, y, w, h, passo, 1) if n == "peito" else escudos(x, y, w, h, passo)
        if f == "south": return "D" if y == 0 else couro(x, y, 2.3, s)
        z = frente(f, x, w)
        if y == 0: return "D"
        return "F" if z == listra else "A" if z == listra + 1 and (y + s) % 5 < 2 else couro(z, y, 2.4 if z else 2.9, s) if z < listra else "B" if z == w - 1 else escamas(z, y, s)
    pinta(F, cor)
def pescoco(n, F): couraca(n, F, 5 if n == "pescoco1" else 4, 3)
def peito(n, F): couraca(n, F, 4, 3)
def papo(n, F): pinta(F, lambda f, x, y, w, h: "Q" if f == "north" and 0 < x < w - 1 and 0 < y < h - 1 else "P")
def cintura(n, F): pinta(F, lambda f, x, y, w, h: "p" if (f in ("up", "down") and y or f in ("west", "east") and frente(f, x, w)) in (0, 5) else negro(x, y, 1.8 if f == "up" else .6 if f == "down" else 1.5 if y < 3 else 1, 3))
def abdomen(n, F):
    s = semente(n); um = n == "abdomen1"
    def cor(f, x, y, w, h):
        if f == "north": return negro(x, y, 1.4 if y < 3 else 1.0 if y < 9 else .5, s)
        if f == "south": return negro(x, y, 1.2 if y < h // 2 else .6, s)
        z = y if f == "up" else h - 1 - y if f == "down" else frente(f, x, w); fundo = h if f in ("up", "down") else w
        if um and z in (7, 8): return "p" if z == 7 else "q"          # o sulco no meio do gomo maior
        if z == fundo - 1: return "p" if n != "abdomen3" else "q"
        return negro(x, y, 1.7, s) if f == "up" else negro(x, y, .5, s) if f == "down" else negro(z, y, 1.8 if y < h * .25 else 1.3 if y < h * .55 else .7 if y < h * .8 else .2, s)
    pinta(F, cor)


def cranio(n, F):
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 3.0 if 0 < x < w - 1 else 2.5, 2)
        if f == "north": return "X" if y == h - 1 else couro(x, y, 2.6 if y < 2 else 1.9, 4)
        if f == "down": return "X" if y < 4 else "A"
        if f == "south": return couro(x, y, 1.6, 2)
        z = frente(f, x, w)
        if y == 2 and z in (2, 3): return "Oo"[z - 2]
        if y == 1 and z in (2, 3) or y == 2 and z == 4: return "F"
        if y == 3 and z in (2, 3) or y == 2 and z == 1: return "A"
        if z == 0: return "D" if y < 5 else "C"
        if y >= 4 and z >= 4: return ("_1", "_2", "_1", "_2", "A")[z - 4] if y == 5 else ("C", "_1", "_2", "_1", "B")[z - 4]          # a bochecha clara
        return couro(z, y, 2.5 if y == 0 else 1.6 if y == 5 else 2.1, 5)
    pinta(F, cor)
def bochecha(n, F): pinta(F, lambda f, x, y, w, h: "A" if f in ("up", "south") else "X" if f == "north" else "_1" if f == "down" else ("_2", "_3", "_2", "_1", "_2", "A")[frente(f, x, w)] if y == 0 else ("_1", "_2", "_2", "_1", "_1", "B")[frente(f, x, w)])
def focinho(n, F):
    pinta(F, lambda f, x, y, w, h: "g" if f == "down" else ("D" if y < 2 else "C") if f == "north" else ("E" if 1 < x < w - 2 else "D") if f == "up" else "A" if f == "south" else "D" if y == 0 else couro(frente(f, x, w), y, 1.9 if y < 3 else 1.4, 7))
def nariz(n, F):
    def cor(f, x, y, w, h):
        if f == "down": return "g"
        if f == "north": return "n" if y == 1 and x in (2, 4) else "D" if y == 0 else "B" if y == h - 1 else "C"
        if f == "up": return "E" if 1 < x < w - 2 and y else "D"
        if f == "south": return "A"
        z = frente(f, x, w); return "n" if y == 1 and z == 1 else "D" if y == 0 else "B" if y == h - 1 else "C"
    pinta(F, cor)
def ceu(n, F): pinta(F, lambda f, x, y, w, h: "g" if f != "down" or x in (0, w - 1) or y % 3 == 0 else "t")
def mandibula(n, F): pinta(F, lambda f, x, y, w, h: ("X" if y > 2 else "g") if f == "up" else ("_2" if (x + y // 2) % 3 else "_1") if f == "down" else "_1" if f == "south" else ("_3" if y == 0 else "_2") if f == "north" else ("_3" if (frente(f, x, w) // 2) % 2 == 0 else "_2") if y == 0 else ("_2" if (frente(f, x, w) // 2) % 2 == 0 else "_1"))
def queixo(n, F): pinta(F, lambda f, x, y, w, h: ("g" if x in (0, w - 1) or y == 0 else "X") if f == "up" else ("_2" if (x + y // 2) % 3 else "_1") if f == "down" else ("_4" if y else "_3") if f == "north" else ("_3" if (frente(f, x, w) // 2) % 2 == 0 else "_2"))
def lingua(n, F): pinta(F, lambda f, x, y, w, h: "t" if f != "up" or x == 1 and y > 1 else "T")
def dente(n, F): pinta(F, lambda f, x, y, w, h: "D_" if f == "north" or f in ("west", "east") and y == 0 else "d")
def palpebra(n, F): pinta(F, lambda *a: "B")
def chifre(n, F): pinta(F, lambda f, x, y, w, h: negro(x, y, 1.9 if f == "up" else 1.5 if f == "south" else .5 if f == "down" else .9, semente(n) + (f == "south")))


def braco(n, F): s = semente(n); pinta(F, lambda f, x, y, w, h: couro(x, y, 2.8 if f == "up" else 1.2, s) if f in ("up", "down") else couro(x, y, 2.7 if y < h * .4 else 2.1 if y < h - 2 else 1.3, s))
def palma(n, F):
    """`north`: o dorso da mão, com os três tendões; `south`: a palma, lisa."""
    pinta(F, lambda f, x, y, w, h: "D" if f == "up" else "B" if f == "down" else ("E" if y == 0 else "D" if y == 1 else "A" if x in (1, 3) else "D" if y < h - 1 else "C") if f == "north" else ("B" if 0 < x < w - 1 and 0 < y < h - 1 else "A") if f == "south" else "C" if y < h - 2 else "B")
def dedo(n, F): pinta(F, lambda f, x, y, w, h: "A" if f in ("up", "down", "south") else "D" if y == 0 and f == "north" else "C" if y == 0 else "B")
def unha(n, F): pinta(F, lambda f, x, y, w, h: "U" if y == 0 and f not in ("up", "down") else "u")
def anca(n, F): s = semente(n); pinta(F, lambda f, x, y, w, h: "E" if f == "up" and x in (0, w - 1) else couro(x, y, 3.0 if f == "up" else .8 if f == "down" else 2.2 if y < h - 2 else 1.3, s))
def pata(n, F):
    """Cada trecho: escuro nas juntas, claro no meio."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("up", "down"): return couro(x, y, 2.6 if f == "up" else 1, s)
        return couro(x, y, 1.3 if y >= h - 1 else 1.9 if y == 0 or f in ("west", "east") and x == w - 1 else 2.6, s)
    pinta(F, cor)
def pe(n, F): pinta(F, lambda f, x, y, w, h: ("s" if (x + y) % 2 == 0 else "U") if f == "up" else ("q" if x in (0, w - 1) else "r") if f == "down" else "s" if y == 0 else "r")
REGRA = dict(tronco=tronco, cintura=cintura, peito=peito, abdomen=abdomen, pescoco=pescoco, papo=papo, cranio=cranio, bochecha=bochecha, focinho=focinho, nariz=nariz, ceu=ceu, mandibula=mandibula, queixo=queixo, lingua=lingua, dente=dente, palpebra=palpebra, chifre=chifre, braco=braco, palma=palma, dedo=dedo, unha=unha, anca=anca, pata=pata, pe=pe)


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
    """O que acende, preto no resto: os olhos, sempre, e a garganta e a boca antes do cuspe (a força é o jogo que dá: ver GrimLurkerRenderer)."""
    olho = dict(O=(150, 14, 10), o=(255, 62, 48)); papo = dict(P=(96, 150, 40), Q=(150, 230, 70)); boca = dict(T=(0, 150, 14), t=(0, 112, 10), g=(10, 84, 8), X=(0, 96, 8)); out = []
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
