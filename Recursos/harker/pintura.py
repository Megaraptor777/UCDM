"""
A pintura do Harker: pelo verde em mechas de poucos tons, sempre no mesmo desenho (nenhum grão solto), mais escuro no dorso e nas juntas e claro na barriga, no
focinho e nas patas. `brilho` é a outra textura, a do que acende: os olhos. `alfa=True` é o líder da alcateia: a juba e o dorso mais escuros.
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
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 9000, U, 2000, 1125), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 0, 0), 223, CHAO, 9000, U, 2000, 1125),
                cima=lambda: Camera((1, 0, 0), (0, -1, 0), (0, 0, 0), 1384, 433, 9000, U, 2000, 1125), baixo=lambda: Camera((-1, 0, 0), (0, 1, 0), (0, 0, 0), 1750, 433, 9000, U, 2000, 1125))[v]()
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


# o pelo, do mais escuro (0) ao mais claro (8); olho: r pupila, o branco rosado; nariz: n N; narina: v; lábio: l L; boca: X fundo, g gengiva, t T língua; dente: d D; garra: k K
TONS = "25362e 2c4137 344d3f 3b5a48 466751 547262 627f6e 708d7b 82a690".split()
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict({str(i): c for i, c in enumerate(TONS)}, r="b8120c", o="e08c92", n="4d5a33", N="414c2b", v="27281b", l="1b2822", L="22322a", X="1d2820", g="33402f", t="5f6b41", T="6d7a4b", d="b9ae98", D="d6cbb6", k="151a18", K="232c28", h="354a3c").items()}
def tom(k): k = max(0, min(8, round(2 * k) / 2)); a = int(k); return CORES[str(a)] if a == k else (CORES[str(a)] + CORES[str(a + 1)]) / 2
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k is not None: T[y, x, :3] = CORES[k] if isinstance(k, str) else tom(k)
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x


def _mechas():
    """O desenho do pelo: mechas de uma por duas e de duas por uma, sempre as mesmas, num quadro de 16 por 16 que se repete."""
    q = np.zeros((16, 16)); r = np.random.RandomState(29); livre = np.ones((16, 16), bool)
    for v, n in ((-1.0, 17), (-.5, 16), (.5, 22)):
        while n:
            x, y, d = r.randint(16), r.randint(16), r.randint(3); c = [(y, x), ((y + (d < 2)) % 16, (x + (d == 2)) % 16)]
            if all(livre[k] for k in c):
                for k in c: q[k] = v; livre[k] = False
                n -= 1
    return q
MECHAS = _mechas()
def mecha(x, y, s): return MECHAS[(y + s * 5) % 16, (x + s * 3) % 16]
def semente(n): return sum(map(ord, n)) % 13
def pelo(x, y, tom, s): return tom + mecha(x, y, s)
DENTES = (0, 1, 0, 0, 1, 1, 0, 1, 0, 0, 1)          # onde o claro da barriga sobe mais um quadradinho


def tronco(n, F, a=0):
    s = semente(n); claro = dict(peito=2, lombo=3, quadril=2)[n]
    def cor(f, x, y, w, h):
        if f == "down": return pelo(x, y, 6 if 0 < x < w - 1 else 5, s)
        if f == "up": m = abs(x - (w - 1) / 2); return pelo(x, y, (2 if m < 2 else 2.5) - a * (m < 4), s)
        z = x if f in ("north", "south") else frente(f, x, w); k = claro + DENTES[(z + s) % 11]
        if y >= h - k: return 5 - (y == h - k) + mecha(x, y, s)
        return pelo(z, y, (3 if y < h * .55 else 2) - a * (y < 2), s)
    pinta(F, cor)
def ventre(n, F, a=0): pinta(F, lambda f, x, y, w, h: 6 + mecha(x, y, 3) if f == "down" else 4 + mecha(x, y, 5) - (y == h - 1 and x % 3 == 0))
def pescoco(n, F, a=0):
    def cor(f, x, y, w, h):
        if f == "down": return 7 + mecha(x, y, 2) * .6
        if f == "up": return pelo(x, y, 2 - a, 4)
        z = frente(f, x, w); return 5 + mecha(z, y, 1) if y >= h - 3 - DENTES[(z + 2) % 11] else pelo(z, y, (3 if y < 5 else 2) - a * (y < 3), 1)
    pinta(F, cor)
def cranio(n, F, a=0):
    def cor(f, x, y, w, h):
        if f == "up": return pelo(x, y, 2.5 - (y > h - 3) * .5 - a * (y > h - 4), 6)
        if f == "down": return 2 if y > h - 3 and 2 < x < w - 3 else 5.5 + mecha(x, y, 8) * .6 - (x in (0, w - 1))
        if f == "south": return pelo(x, y, 2, 2)
        if f == "north":
            m = min(x, w - 1 - x)          # 0 = a borda
            if y < 3: return 3 if y == 0 or m < 3 else 2
            if y == 3: return {1: "o", 2: "r"}.get(m, 1)
            if y < 8: return (3 if y == 4 else 5) if m < 2 else 3 if m == 2 and y < 7 else "X"
            return 2 if m == 0 else 1 if m == 1 else "X"
        z = frente(f, x, w)
        if y < 4: return pelo(z, y, 3 - (y == 3) - (z > w - 3), 3)
        if y == 4: return 3 if z else 2
        if y < 8: return 5 - (z > 3) + (z < 2 and y == 5) if (z + y) % 5 else 4
        return (2 if z < 2 else 3) if y == h - 1 else 3 if z in (0, 1) else 4
    pinta(F, cor)
def focinho(n, F, a=0):
    def cor(f, x, y, w, h):
        if f == "down": return "l" if x in (0, w - 1) or y == h - 1 else "g" if (h - 1 - y) % 2 else "X"          # o céu da boca
        if y == h - 1 and f != "up": return "l" if (x + 1) % 3 else "L"
        if f == "north": return ("n" if x % 2 == 0 else "N") if y == 0 else "n" if x == 2 else "v" if y == 1 and x in (1, 3) else 6 if y == 2 else 5
        if f == "up": return ("N" if x in (1, 3) else "n") if y == 0 else 5.5 + mecha(x, y, 4) * .7 - .5 * (y == h - 1)
        z = frente(f, x, w); return "n" if y == 0 and z == 0 else 6 + mecha(z, y, 2) * .6
    pinta(F, cor)
def queixo(n, F, a=0): pinta(F, lambda f, x, y, w, h: ("l" if x in (0, w - 1) or y == 0 else "X") if f == "up" else 5 + mecha(x, y, 3) if f == "down" else ("l" if (x + 1) % 3 else "L") if y == 0 else 5 - (x % 4 == 1))
def lingua(n, F, a=0): pinta(F, lambda f, x, y, w, h: "T" if f == "up" and x != 1 else "t")
def dente(n, F, a=0): pinta(F, lambda f, x, y, w, h: "D" if h == 1 or y == 0 else "d")
def sobrancelha(n, F, a=0): pinta(F, lambda f, x, y, w, h: 5 if f == "up" else 2 if f == "down" else (6 if 0 < x < w - 1 else 5) if y == 0 else 4)
def palpebra(n, F, a=0): pinta(F, lambda *k: 2)
def orelha(n, F, a=0):
    def cor(f, x, y, w, h):
        if f == "north": return (8 if y == 1 else 7) if x == 1 and 0 < y < h - 1 else 6 if x == (0 if n.endswith("_d") else 2) and 2 < y < h - 1 else 4 if y == 0 else 3
        return 4 if f == "up" else 3 if y < 2 else 2
    pinta(F, cor)
def orelha_b(n, F, a=0): pinta(F, lambda f, x, y, w, h: 4 if f == "up" else 3 if y == 0 else 1 + (y < 3))
def tufo(n, F, a=0):
    """A fileira: escura junto da cabeça e clara na ponta."""
    k = int(n[-1]) + int(n[-2])
    def cor(f, x, y, w, h):
        if f == "south": return 7
        if f == "north": return 5
        z = (y if f == "up" else w - 1 - y if f == "down" else frente(f, x, w)) if f in ("up", "down") else frente(f, x, w); return 7 if z == (h if f in ("up", "down") else w) - 1 else 5 - (z + k) % 2
    pinta(F, cor)
def juba(n, F, a=0):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return (4 if (y + s) % 3 else 5) - 2 * a
        return (4 if y == 0 and (x + s) % 3 else 3 if y == 0 else pelo(x, y, 2, s)) - (2 if y == 0 else 1) * a
    pinta(F, cor)
def cauda(n, F, a=0):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "down": return 5 + mecha(x, y, s)
        if f == "up": return pelo(x, y, 2, s)
        if f in ("north", "south"): return 3 if y < h - 2 else 5
        z = frente(f, x, w); return 5 + mecha(z, y, s) if y >= h - 1 - DENTES[(z + s) % 11] else pelo(z, y, 3 if y < 2 else 2, s)
    pinta(F, cor)
def ponta(n, F, a=0):
    s = semente(n)
    def cor(f, x, y, w, h):
        if h <= 2 and w <= 2: return 5 if n.startswith("tufo_b") else 3 if n != "ponta3" else 2
        if f == "down": return 5 + mecha(x, y, s)
        if f == "up": return pelo(x, y, 2, s)
        if f in ("north", "south"): return 3 if y < h // 2 else 4
        z = frente(f, x, w); return 5 - (z + y) % 2 if y >= h - 2 and z > 2 else 5 + mecha(z, y, s) if y >= h - 2 else pelo(z, y, 2 + (y == 0), s)
    pinta(F, cor)


def braco(n, F, a=0):
    s = semente(n); alto = 3 if n == "braco" else 2
    def cor(f, x, y, w, h):
        if f == "up": return 4
        if f == "down": return 1
        borda = x in (0, w - 1); return (1 if borda or y == h - 1 else 2) if y >= h - 2 else pelo(x, y, 3 - (y > h - 5) - (borda and y > h * .4) + (f == "north" and y < 4), s)
    pinta(F, cor)
def canela(n, F, a=0):
    """Escura na junta de cima, clareando até a pata."""
    s = semente(n); pinta(F, lambda f, x, y, w, h: 4 if f in ("up", "down") else (1 if y == 0 else 2 if y == 1 else 3 if y < 4 else 4 if y < h - 2 else 5) + (mecha(x, y, s) if y > 1 else 0))
def pe(n, F, a=0): pinta(F, lambda f, x, y, w, h: ("h" if 0 < x < w - 1 and 1 < y < h - 1 or 0 < x < w - 1 and h < 4 else 5) if f == "down" else 6 - (y == 0 and x % 2 == 0) if f == "up" else 6 - (y == h - 1))
def garra(n, F, a=0): pinta(F, lambda f, x, y, w, h: "K" if f == "up" or y == 0 and f != "down" else "k")
REGRA = dict(tronco=tronco, ventre=ventre, pescoco=pescoco, cranio=cranio, focinho=focinho, queixo=queixo, lingua=lingua, dente=dente, sobrancelha=sobrancelha, palpebra=palpebra, orelha=orelha, orelha_b=orelha_b, tufo=tufo, juba=juba, cauda=cauda, ponta=ponta, braco=braco, coxa=braco, canela=canela, canela_t=canela, pe=pe, garra=garra)


def espelha(m, saida):
    nome = {c["nome"]: i for i, c in enumerate(m.cubos)}
    for i, c in enumerate(m.cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida
def pintar(m, alfa=False):
    saida = []
    for c in m.cubos:
        if c["lado"] == 1: saida.append(None); continue
        F = {f: np.full((*tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in FACES}; REGRA[c["tipo"]](c["nome"][:-2] if c["lado"] else c["nome"], F, int(alfa)); saida.append(F)
    return espelha(m, saida)


def brilho(m, T):
    """O que acende, preto no resto."""
    acha = {tuple(CORES[k].astype(int)): v for k, v in dict(r=(255, 24, 14), o=(214, 96, 100)).items()}; out = []
    for c, F in zip(m.cubos, T):
        g = {}
        for f, t in F.items():
            q = np.zeros_like(t)
            for y in range(t.shape[0]):
                for x in range(t.shape[1]):
                    v = acha.get(tuple(int(a) for a in t[y, x, :3])) if c["tipo"] == "cranio" else None
                    if v: q[y, x] = (*v, 255)
            g[f] = q
        out.append(g)
    return out
