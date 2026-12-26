"""
A pintura do Turcrab: placas lisas, com a borda escura e um contorno claro por dentro, como na imagem de referência, sem grão nenhum. Cada tipo de peça tem a
sua regra; a cabeça é desenhada quadradinho por quadradinho. O lado direito é o espelho do esquerdo.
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
    """As quatro vistas da imagem: perfil, frente, cima e baixo."""
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 15, 0), Z0, CHAO - 15 * U, 600, U, 2000, 1125), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 15, 0), 509, CHAO - 15 * 12.7, 170, 12.2, 2000, 1125),
                cima=lambda: Camera((0, 0, 1), (0, -1, 0), (0, 15, 0), 541, 811, 600, 11, 2000, 1125), baixo=lambda: Camera((0, 0, 1), (0, 1, 0), (0, 15, 0), 1501, 811, 600, 11, 2000, 1125))[v]()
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


# casco: k sulco, d borda, m meio, l claro, L brilho; azul: B escuro, b, c claro; creme: e, E, f; garra: P Q R a ponta; X preto, W branco
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(k="743620", d="904228", m="a85133", l="ba603f", L="c97150", B="33446f", b="3c4f7f", c="455b8f", e="c3a782", E="ceb592", f="ab8e70", P="2c1b18", Q="3d2521", R="50302b", X="111114", x="1d1d22", W="efece4").items()}
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k: T[y, x, :3] = CORES[k]


def placa(x, y, w, h):
    """Borda escura; por dentro dela, um contorno claro que se interrompe em dois cantos; o meio liso."""
    b = min(x, y, w - 1 - x, h - 1 - y)
    if b == 0 or min(w, h) < 4: return "d" if b == 0 and min(w, h) > 2 else "m"
    if b == 1 and min(w, h) >= 6: return "L" if (x == 1) == (y < h / 2) and (x in (1, w - 2)) != (y in (1, h - 2)) else "l"
    return "m"
def parede(x, y, w, h):
    """Escurece para baixo, com as beiradas escuras e um quadrado claro de cada lado."""
    if y == h - 1: return "k"
    if x in (0, w - 1) or y == 0: return "d"
    return "l" if y in (1, 2) and x in (1, w - 2) and w > 6 else "d" if y >= h - 2 else "m"
def tira(x, y, w, h):
    """A aba, vista de fora: uma linha de luz em cima, a sombra embaixo."""
    return "k" if y == h - 1 else "l" if 1 < x < w - 2 and y == 0 else "m" if 0 < x < w - 1 else "d"
def casco(n, F):
    if n.startswith(("miolo", "fundo")): return pinta(F, lambda *a: "k")
    if n.startswith("aba"): return pinta(F, lambda f, x, y, w, h: "d" if f == "down" else "l" if f == "up" else tira(x, y, w, h))
    if n.startswith(("topo", "telha")): return pinta(F, lambda f, x, y, w, h: placa(x, y, w, h) if f == "up" else "k" if f == "down" else "d" if y == 0 or x in (0, w - 1) else "k" if y == h - 1 and h > 2 else "m")
    pinta(F, lambda f, x, y, w, h: ("l" if 0 < x < w - 1 else "m") if f == "up" else "k" if f == "down" else parede(x, y, w, h))


# o lado esquerdo da cabeça e do pescoço (a primeira coluna fica na frente) e o rosto; d m l o gorro, X a boca e as narinas, W o olho
LADO = ("dmmmmmmmdd", "mmmmmmmmmd", "mddddddmmd", "bbBbbbbdmd", "bbbXWbbbbd", "bbbWWbbbbb", "bbbbbbbbbb", "bbbbbbbbbb", "XXXXXXbbbb", "bbbbbbXbbb", "bbbbbbbbbb", "BbbbbbbbbB")
ROSTO = ("dmmmmmmmmd", "mmllllllmm", "mbbbbbbbbm", "bbXbbbbXbb", "bbXbbbbXbb", "bbbbbbbbbb", "bbbbbbbbbb", "bbXXXXXXbb", "XXbbbbbbXX", "bbbbbbbbbb", "bbbbbbbbbb", "BbbbbbbbbB")
NUCA = ("ddddddd", "mmmmmdd", "bmmmmdd", "bbmmmdd", "bbbmmdd", "bbbbmBB", "bbbbbbB", "bbbbbbb", "bbbbbbb", "BBBBBBB")
def do_mapa(M): return np.array([[CORES[k] for k in l] for l in M])
def cabeca(n, F):
    if n == "cabeca":
        F["west"][..., :3] = do_mapa(LADO); F["east"][..., :3] = do_mapa(LADO)[:, ::-1]; F["north"][..., :3] = do_mapa(ROSTO); pinta(F, lambda f, x, y, w, h: placa(x, y, w, h), ("up",)); pinta(F, lambda f, x, y, w, h: "B" if x in (0, w - 1) and y in (0, h - 1) else "b", ("down",)); pinta(F, lambda f, x, y, w, h: "d" if y < 4 else "B", ("south",))
    else: F["west"][..., :3] = do_mapa(NUCA); F["east"][..., :3] = do_mapa(NUCA)[:, ::-1]; pinta(F, lambda f, x, y, w, h: "d" if x in (0, w - 1) or y in (0, h - 1) else "m", ("up",)); pinta(F, lambda *a: "B", ("north", "south", "down"))


def azul(n, F):
    """Quase liso: só as beiradas mais fundas."""
    if n in ("corpo", "flancos"): return pinta(F, lambda f, x, y, w, h: "B" if f not in ("up", "down") and (y < h // 2 and n == "corpo" or y == 0 or x in (0, w - 1) and f != "north") else "b")
    pinta(F, lambda f, x, y, w, h: "c" if f == "up" and 0 < x < w - 1 else "B" if f == "down" else "b")
def perna(n, F): pinta(F, lambda f, x, y, w, h: ("c" if 0 < x < w - 1 else "b") if f == "up" else ("B" if x in (0, w - 1) or y in (0, h - 1) else "b") if f == "down" else "b" if y < h - 1 or f in ("north", "south") else "B")
def joelho(n, F): pinta(F, lambda f, x, y, w, h: "d" if f == "down" else ("L" if 0 < x < w - 1 and 0 < y < h - 1 else "m") if f in ("up", "north") else "m" if y < h - 1 else "d")
def creme(n, F):
    """O plastrão em três placas."""
    cortes = lambda d: (round(d * .32), round(d * .67)); borda = lambda x, y, w, h: x in (0, w - 1) or y in (0, h - 1)
    pinta(F, lambda f, x, y, w, h: "f" if h - 1 - y in cortes(h) else "e" if borda(x, y, w, h) else "E" if min((abs(h - 1 - y - c) for c in cortes(h))) > 1 and 2 < x < w - 3 and 1 < y < h - 2 else "e", ("down",)); pinta(F, lambda f, x, y, w, h: ("f" if (x if f == "west" else w - 1 - x) in cortes(w) else "e") if f in ("west", "east") else "e", ("west", "east", "north", "south", "up"))
def cauda(n, F):
    """Anéis: cada um começa claro e termina escuro; por baixo, o creme da barriga."""
    anel = lambda z: "mld"[z % 3]
    def cor(f, x, y, w, h):
        if f in ("north", "south"): return "f" if y >= h - 2 and h > 3 else "d" if x in (0, w - 1) or y == 0 else "m"
        if f == "up": return "d" if x in (0, w - 1) and w > 3 else anel(y)
        if f == "down": return "f" if (h - 1 - y) % 3 == 2 or x in (0, w - 1) and w > 3 else "e"
        z = x if f == "west" else w - 1 - x; return ("f" if z % 3 == 2 else "e") if y >= h - (2 if h > 6 else 1) and h > 3 else {"l": "m", "m": "m", "d": "d"}[anel(z)] if y < h - 3 else "d"
    pinta(F, cor)
def leque(n, F): i = int(n[-1]); pinta(F, lambda f, x, y, w, h: ("d" if y < 2 or i in (0, 3) else "l" if i == 2 and y > 2 else "m") if f == "up" else ("m" if i in (1, 2) else "d") if f == "down" else "d" if x < 2 or i == 3 else "m")


def garra(n, F):
    """Placa: a borda escura, um contorno claro interrompido e o meio liso; embaixo, a sombra."""
    def cor(f, x, y, w, h):
        b = min(x, y, w - 1 - x, h - 1 - y); mao = n == "mao"
        if f == "up": return "d" if b == 0 and not mao else "l" if (0 < x < w - 1 and (y == h - 3 or y == 2) and x < w - 2) else "m"
        if f == "down": return "d" if b == 0 else "m"
        return "k" if y == h - 1 else "d" if x in (0, w - 1) and not (mao and f in ("west", "east") and y < 3) or y == h - 2 and mao else "l" if y == 1 and 1 < x < w - 2 else "m"
    pinta(F, cor)
def dedo(n, F):
    """Os dedos da pinça: a ponta e o gume escuros. De lado, a primeira coluna fica na frente."""
    cima = n == "dedo_c"
    def cor(f, x, y, w, h):
        if f == "north": return ("PQQP"[y % 4] if y >= 3 else "ml"[0 < x < w - 1 and y == 1]) if cima else "QP"[y == h - 1]
        if f == "south": return "d"
        if f in ("up", "down"):
            z = y if f == "up" else h - 1 - y; dentro = (f == "down") == cima; b = x in (0, w - 1)          # `dentro`: o lado que morde
            if dentro: return ("RQ"[b] if 0 < z < 3 else "P") if z < 4 else ("Q" if b and z < 6 else "m") if cima else "ml"[2 <= x < w - 2 and z < 7]
            return ("d" if b else "l" if 1 < z < 8 else "m") if cima else ("Q" if z < 2 else "d" if b else "m")
        z = x if f == "west" else w - 1 - x
        if cima: return ("P" if z < 2 else "Q") if y >= 3 and z < 3 or y == h - 1 and z < 6 else "l" if y == 1 and 5 <= z < 8 else "d" if y == h - 1 and z < 8 else "m"
        return ("P" if z < 1 else "Q") if z < 2 or y == 0 and z < 4 else "d" if y == h - 1 else "m"
    pinta(F, cor)
def unha(n, F): pinta(F, lambda f, x, y, w, h: "x" if f == "up" else "X")
def palpebra(n, F): pinta(F, lambda f, x, y, w, h: "B" if y == h - 1 else "b")
REGRA = dict(azul=azul, casco=casco, cabeca=cabeca, pescoco=cabeca, creme=creme, cauda=cauda, leque=leque, garra=garra, dedo_c=dedo, dedo_b=dedo, perna=perna, joelho=joelho, unha=unha, palpebra=palpebra)


def pintar(m):
    cubos = m.cubos; nome = {c["nome"]: i for i, c in enumerate(cubos)}; saida = []
    for c in cubos:
        if c["lado"] == 1: saida.append(None); continue
        F = {f: np.full((*tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in FACES}; REGRA[c["tipo"]](c["nome"][:-2] if c["lado"] else c["nome"], F); saida.append(F)
    for i, c in enumerate(cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida
