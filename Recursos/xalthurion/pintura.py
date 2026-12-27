"""
A pintura do Xal'Thurion: ouro chanfrado (a beira escura, o meio claro) e, por cima, as tatuagens pretas, transcritas da imagem quadradinho por quadradinho (MARCAS). O
que ela não mostra (costas, solas, palmas, boca por dentro) é pintado no mesmo jeito. Os desenhos são os do lado esquerdo dele, que é o da vista de três quartos; o
direito é o espelho. `brilhos` dá a máscara das tatuagens e a dos olhos, que acendem no jogo.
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
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 9000, U, 1344, 756), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 0, 0), X0, CHAO, 9000, U, 1344, 756))[v]()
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



# a paleta: pele (a a mais escura, h a mais clara), boca e barriga claras (m n o), camiseta (s t u v x), jeans (i j k l q r), cinto (B C), fivela (y z Y Z), olhos (W w P Q), membrana (M N O),
# boca por dentro (A D) e língua (E U); palha (1 2 3), fita (4 5), couro (6 7 8 9), vinho (R S T), casco (F G H I) e a borda dele (L J K)
# ouro (a o mais escuro, g o mais claro), preto (n a s), olho (V W X Y), órbita (h), boca por dentro (A gengiva, B goela, L língua), dente (T U)
def _c(t): return {n: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for n, v in (x.split("=") for x in t.split())}
CORES = _c("a=8d5f18 b=b57d1f c=cd942c d=dfa93e e=ecba4d f=f7c95b g=ffd668 h=a96f1a n=201e1e o=2e2b2b p=3e3a39 q=544f4c r=6d6764 s=857e7a V=d88503 W=f0a90c X=f7c71c Y=f8ea74 A=5a2a1c B=1e0d0b L=8a3a30 M=a34c3e T=efe3c0 U=cdbb8c")
OURO, PRETO = "abcdefg", "nopqrs"
def vira(L): return [l[::-1] for l in L]
def espiral(w, h):
    """A espiral quadrada das tatuagens: começa embaixo à direita, sobe, dá a volta e se enrola para dentro."""
    q = [["."] * w for _ in range(h)]; x0, y0, x1, y1 = 0, 0, w - 1, h - 1; x, y = x1, y1 - 1; cam = [(x1, 0), (0, 0), (0, y1), (x1 - 2, y1), (x1 - 2, 2), (2, 2), (2, min(4, y1 - 2))]
    for X, Y in cam:
        if X < 0 or Y < 0: break
        while (x, y) != (X, Y): q[y][x] = "#"; x += int(np.sign(X - x)); y += int(np.sign(Y - y))
        q[y][x] = "#"
    return ["".join(l) for l in q]
ESP = espiral
# por tipo e face: lista de (coluna, linha, desenho); as faixas inteiras vêm em FAIXAS (linhas) e COLUNAS
T_ = ["####", "#..#", "#.##", "#...", "####"]
MARCAS = dict(
    placa=dict(north=[(1, 2, [".#..#.##.", "##.##..#."]), (2, 5, [".#####", "#....#", "#.#..#", "#....#", ".####."])], west=[(1, 2, ["#.", ".."]), (1, 5, ["#..", "##.", ".#.", "..#"])], up=[]),
    ombro=dict(north=[(3, 1, ["####", "#..#", "##.#", "...#", "#..#", ".#.#", "..#."])], west=[(1, 1, ESP(9, 7))], up=[(1, 2, ESP(7, 8))], south=[(1, 1, ESP(7, 7))]),
    ante=dict(north=[(2, 2, ["...#", "###."]), (3, 5, ["#", "#"]), (3, 12, ["#..", "###"])], west=[(1, 1, ["#####", "#...#", "#.#.#", "#...#", "#####", "..#.."]), (1, 12, ["#..#.#", "######"])], south=[(1, 2, ESP(6, 5)), (2, 12, ["####"])], east=[(2, 1, ["####", "...#", ".###", ".#..", ".###"])]),
    mao=dict(west=[(1, 1, ["#.###.#", "#.#.#.#", "#.....#", "#######"])], south=[(2, 2, ["###", "#.#"])]),
    abraco=dict(north=[(2, 2, [".#.", ".##", "##."])], west=[(1, 2, ["#####", "#...#", "#.#.#", "###.#"])], south=[(1, 2, ["####", "#..#", "#.##"])], east=[(3, 2, [".#", "##"])]),
    aante=dict(west=[(1, 1, ["#####", "#...#", "#####", "..#.."]), (1, 8, ["#.#.#", "#####"])], north=[(1, 1, ["#####", "#...#", "###.#"]), (2, 8, ["#..", "###"])], south=[(1, 1, ["####.", "#..#."])], east=[(2, 1, ["###", "..#", ".##", ".#."])]),
    tanga=dict(north=[(1, 5, ["###..###", "#.#..#.#", "..#..#..", ".##..##.", ".#....#.", ".#....#.", "##.##.##", "#..##..#", "#..##..#", "#......#", "##....##", ".##..##.", ".#....#."])]),
    coxaf=dict(north=[(4, 2, ["###", "#.#", "###", "..#", "#.#", ".#."])], west=[(1, 1, ESP(9, 8))], up=[(2, 2, ESP(6, 8))], south=[(3, 2, ["####", "#..#", "#.##"])], east=[]),
    joelhof=dict(north=[(0, 4, ["###.###", ".......", "##.#.##"])], west=[(0, 4, ["###..####", "..#..#...", "..#####..", "....#...."])], south=[(0, 4, ["##...##"])], east=[(0, 4, ["##....###"])]),
    canelaf=dict(north=[(3, 2, ["##"]), (2, 5, ["####", ".##.", ".#..", ".#..", ".#..", ".#.."])], west=[(1, 2, ["..###..", "....#..", "...##..", ".##....", ".##....", "##..#..", "#...##.", "#####.."])], south=[(3, 3, ["##", "##"]), (3, 7, ["##"])], east=[(2, 5, ["..##", ".##.", "...."]), (3, 9, ["##"])]),
    anca=dict(west=[(1, 2, ["##.####.##.", "#.........#", "#.........#", "#..........", "#..........", "#..........", "#.........."]), (1, 11, ["#", "#"])], up=[(7, 3, ["##"] * 4), (7, 9, ["##"] * 4)]),
    coxat=dict(north=[(2, 3, [".######", "#......", "#......", ".###...", ".......", ".......", "#......", ".......", "#......", "#......", ".######"])], west=[(0, 3, ["#"]), (2, 3, ESP(8, 7)), (4, 10, ["##", "##", "#."]), (0, 13, ["##"])], south=[(2, 3, ESP(6, 7)), (3, 11, ["##", "#."])], up=[(1, 2, ESP(7, 8))]),
    pernat=dict(west=[(1, 3, ESP(6, 6))], north=[(1, 4, ESP(6, 5))], south=[(2, 4, ["####", "#..#", "#.##"])]),
    abdomen=dict(), frente=dict(west=[(3, 15, ["#"]), (12, 12, ["##", "#."])], up=[(10, 11, ["#"] * 5)]),
    gomo1=dict(west=[(2, 10, [".#", "#."]), (4, 17, ["#"])], up=[(9, 2, ["##"] * 5)]), gomo1b=dict(west=[(3, 14, ["#"])]), gomo2=dict(west=[(7, 14, ["#"])], up=[(8, 2, ["##"] * 3)]), gomo3=dict(west=[(4, 5, ["#"])], up=[(8, 2, ["##"] * 6)]),
    rabo1=dict(west=[(1, 2, ["#.", "##"])], up=[(4, 2, ["##"] * 4)]), rabo2=dict(up=[(4, 1, ["#"] * 3)], west=[(2, 4, ["#"])]), rabo3=dict(up=[(3, 2, ["#"] * 3)], west=[]), rabo4=dict(west=[(1, 2, [".####.", "##..##"])], up=[(3, 2, ["#"] * 4)]), rabo5=dict(west=[(2, 1, ["...##", ".###.", "###.."])], up=[(2, 1, ["#"] * 6)]),
    torax=dict(west=[(4, 5, ["#.", ".#", ".#"]), (9, 6, [".#", "#.", "##"]), (6, 11, ["##", ".#"])], down=[]), dorso=dict(south=[(9, 0, ["##"] * 16)]),
    flanco=dict(west=[(5, 2, [".##", "##."])]), costela=dict())
FAIXAS = dict(placa=(11, 12), ombro=(9, 10), braco=(3, 4, 6, 7), ante=(7, 8, 10, 11), abraco=(5, 6, 8, 9), aante=(5, 7), abdomen=(0, 1, 3, 4, 6, 7), cinto=(2, 3), tanga=(2, 3), coxaf=(10, 11), canelaf=(11, 12, 14, 15), canelat=(5, 6, 8, 9), costela=(3, 4), dorso=(16, 17), rabo3=())
COLUNAS = dict(ombro=dict(north=(0, 1), south=(7, 8)), coxaf=dict(north=(0, 1)))          # as faixas que descem pelo lado de dentro
OLHO = ["VVh.", "WXXh", "hWYY", "hhhh", "VWh.", "WXYY", "hWXh", "hhhh", "hVYY", "WXXh", "VWh.", "hh.."]
def dado(n, f, x, y): """Uma variação pequena e sempre igual, em manchas de dois por dois."""; v = (sum(map(ord, n + f)) * 31 + (x // 2) * 73 + (y // 2) * 151 + (x // 2) * (y // 2) * 17) % 101; return (v < 22) - (v > 80)


def ouro(n, f, w, h, base=0):
    """O chanfro: a beira escura, um degrau, e o meio claro, com manchas suaves."""
    q = []
    for y in range(h):
        l = ""
        for x in range(w):
            d = min(x, w - 1 - x, y, h - 1 - y) if min(w, h) > 3 else min(x, w - 1 - x) if w > 3 else min(y, h - 1 - y); k = (1, 3)[min(d, 1)] + (d >= 2) + base + (dado(n, f, x, y) if d >= 1 and min(w, h) > 4 else 0); l += OURO[max(0, min(6, k))]
        q.append(l)
    return q
def preto(n, f, w, h, claro=0):
    return ["".join(PRETO[(0 if y == h - 1 and h > 2 else 1) + claro + (dado(n, f, x // 2 * 2 + 1, y // 2 * 2) > 0) + (f == "up")] for x in range(w)) for y in range(h)]
def tinta(n, f, x, y, w, cheia):
    """O tom de um quadradinho tatuado: cinza no meio das faixas, quase preto nas pontas."""
    d = abs((x + .5) / w - .5) * 2; k = (4.3 - 4.0 * d) if cheia else 2.0 + 1.0 * ((x * 5 + y * 3 + len(n)) % 3 == 0); return PRETO[max(0, min(5, round(k + .6 * dado(n, f, x, y))))]


def regra(t, n, f, w, h):
    """(desenho, máscara da tatuagem) de uma face."""
    lado = f in ("north", "south", "west", "east"); M = [[0] * w for _ in range(h)]
    if t == "negro" or t == "esterno": return preto(n, f, w, h, 1 if t == "esterno" else 0), M
    if t == "dedo": return ["".join("o" if y == h - 1 or f in ("east", "down") else "q" if f == "west" and x == w // 2 and y < h - 2 else "p" for x in range(w)) for y in range(h)], M
    if t == "chifre":
        q = [list(l) for l in preto(n, f, w, h)]
        if n == "chifre1" and lado:
            for y in (h - 4, h - 6): q[y] = list("".join("r" if (x + y) % 3 else "q" for x in range(w)))
        return ["".join(l) for l in q], M
    if t == "dente": return ["U" * w if y == 0 and n.startswith("dente_c") or y == h - 1 and not n.startswith("dente_c") else "T" * w for y in range(h)], M
    if t == "goela": return ["B" * w] * h, M
    if t == "lingua": return ["M" * w if f == "up" else "L" * w] * h, M
    if t == "palpebra": return [("c" if y == 0 else "o" if y == 1 else "b") * w for y in range(h)] if f == "north" else ["b" * w] * h, M
    if t == "queixo" and f == "up" or t == "cranio" and f == "down": return ["".join("c" if min(x, w - 1 - x, y, h - 1 - y) == 0 and y < h - 1 else "A" if min(x, w - 1 - x) == 1 or y == (1 if t == "queixo" else h - 2) else "B" for x in range(w)) for y in range(h)], M
    q = [list(l) for l in ouro(n, f, w, h, -1 if f == "down" or t in ("gola", "ventre", "pescoco", "dorso", "torax") else 0)]
    if t == "cranio":
        if f == "north":
            for y in range(h):
                for x in range(1, w - 1): q[y][x] = "d" if 4 < x < 8 else "c"
            for y, l in enumerate(OLHO):
                for x, k in enumerate(l):
                    if k != ".": q[y + 1][x + 1] = q[y + 1][w - 2 - x] = k
            for x in (5, 7): q[12][x] = "n"
        if f == "west": q[10][2] = q[11][2] = q[10][5] = "n"
        return ["".join(l) for l in q], M
    if t == "queixo":
        if f == "north": q = [list(l) for l in ("b#c#c#c#c#c#b", "bb##c#c#c##bb", "bbb#b#b#b#bbb")]
        if f == "west":
            for x, y in ((1, 0), (4, 0), (5, 0), (1, 1), (2, 1), (3, 1)): q[y][x] = "#"
        if f == "down": q[1] = list("bcc#c#c#c#ccb")
        return ["".join(l).replace("#", "n") for l in q], M
    if t == "alca" and f in ("up", "north", "south"):
        for y in range(h):
            for x in range(w): q[y][x] = PRETO[1 + (dado(n, f, x, y) != 0) + (y % 4 == 1)] if x in (1, 2) else ("g" if f == "up" else "d") if x in (0, 3) else ("e" if f == "up" else "c"); M[y][x] = int(x in (1, 2))
        return ["".join(l) for l in q], M
    if t == "faixa": return [["o", "p", "n"][(y // 3 + len(f)) % 3] * w for y in range(h)], [[1] * w for _ in range(h)]
    marcas = MARCAS.get(n, MARCAS.get(t, {})); lista = marcas.get(f); esp = False
    if lista is None and f == "east" and t in ("anca", "frente", "gomo", "torax", "rabo"): lista = marcas.get("west", [])
    for x0, y0, D in lista or []:
        for y, l in enumerate(D):
            for x, k in enumerate(l):
                if k == "#" and y0 + y < h and x0 + x < w: X, Y = x0 + x, y0 + y; q[Y][X] = tinta(n, f, X, Y, w, False); M[Y][X] = 1
    if lado:
        for y in FAIXAS.get(n, FAIXAS.get(t, ())):
            if y < h: q[y] = [tinta(n, f, x, y, w, True) for x in range(w)]; M[y] = [1] * w
            for z in (y - 1, y + 1):
                if 0 < z < h - 1 and not M[z][0] and t in ("abdomen", "ante", "canelaf", "braco", "canelat", "aante", "abraco"): q[z][1:-1] = ["e"] * (w - 2)
        for x in COLUNAS.get(t, {}).get(f, ()):
            for y in range(h):
                if not M[y][x]: q[y][x] = "o" if x in (0, w - 1) else "q"; M[y][x] = 1
    elif t == "abdomen" or t == "ombro" and f == "down" or t == "coxaf" and f == "down" or t == "placa" and f == "down": q = [list("n" * w) for _ in range(h)]
    return ["".join(l) for l in q], M


def pintar(m, brilho=False):
    """As texturas de cada cubo; com `brilho`, devolve também a máscara das tatuagens e a dos olhos."""
    saida, tatus, olhos = [], [], []
    for c in m.cubos:
        F, G, O = {}, {}, {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esp = c["lado"] == 1 or c["lado"] == 0 and f == "east"; g = TROCA.get(f, f) if esp else f; L, M = regra(c["tipo"], n, g, w, h)
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), [len(l) for l in L], len(L)))
            if esp: L = vira(L); M = [l[::-1] for l in M]
            T = np.zeros((h, w, 4), np.uint8); B = np.zeros((h, w, 4), np.uint8); E = np.zeros((h, w, 4), np.uint8)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    T[y, x, :3] = CORES[k].round(); T[y, x, 3] = 255
                    if M[y][x]: B[y, x] = (255, 206, 84, 255)
                    if k in "VWXY": E[y, x] = T[y, x]
            F[f], G[f], O[f] = T, B, E
        saida.append(F); tatus.append(G); olhos.append(O)
    return (saida, tatus, olhos) if brilho else saida
