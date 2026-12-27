"""
O que o Xal'Thurion põe no mundo e o que leva o nome dele, tudo no ouro e no preto do corpo:

- obras/xal_metal.png: quatro ladrilhos de 16x16 (ferro escuro das correntes, ouro, cera preta das velas, página do Livro Proibido);
- obras/xal_star.png e xal_sigil.png: a estrela do Pentágono e o pentagrama dos Cinco Sinais (nas pontas, a marca de cada demônio);
- obras/xal_weight.png (Peso da Mente), xal_pit.png (a fenda para a Sexta Dimensão), xal_shadow.png (sombra com chifres), xal_echo.png (a silhueta do Salto Temporal), xal_ice.png (aviso do gelo);
- obras/xal_man.png e xal_man_cracks.png: o humano comum que sorri e as rachaduras de ouro por onde ele se rasga;
- itens/: o ovo, o chifre e a barra de chefe; efeitos/: os ícones de Controle Mental, Terror e Peso da Mente.

Só padrões regulares, nunca ruído. Rode:  python Recursos/xalthurion/gerar_obras.py
"""
import os
import numpy as np
from PIL import Image, ImageDraw
AQUI = os.path.dirname(os.path.abspath(__file__))
hexa = lambda v: tuple(int(v[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
OURO = [hexa(v) for v in "8d5f18 b57d1f cd942c dfa93e ecba4d f7c95b ffd668".split()]; PRETO = [hexa(v) for v in "14110f 201e1e 2e2b2b 3e3a39 544f4c 6d6764".split()]; LUZ = [hexa(v) for v in "d88503 f0a90c f7c71c f8ea74".split()]
def grava(img, *onde): p = os.path.join(AQUI, *onde); os.makedirs(os.path.dirname(p), exist_ok=True); (img if isinstance(img, Image.Image) else Image.fromarray(img.astype(np.uint8), "RGBA")).save(p)
def ascii_(texto, cores):
    L = [l for l in texto.strip("\n").split("\n")]; img = np.zeros((len(L), max(map(len, L)), 4), np.uint8)
    for y, l in enumerate(L):
        for x, c in enumerate(l):
            if c in cores: img[y, x] = cores[c]
    return img


# --- ladrilhos ---
def metal():
    img = np.zeros((16, 64, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            beira = min(x, y, 15 - x, 15 - y); img[y, x] = PRETO[[1, 4, 3][min(beira, 2)]] if (x // 4 + y // 4) % 2 or beira < 2 else PRETO[2]
            img[y, 16 + x] = OURO[[1, 5, 4][min(beira, 2)]] if (x // 4 + y // 4) % 2 or beira < 2 else OURO[3]
            img[y, 32 + x] = PRETO[[1, 2, 3, 2][x // 4]] if y > 2 else PRETO[4]
            img[y, 48 + x] = hexa("5a4a2a") if 2 <= x <= 13 and y in (3, 6, 9, 12) and not (y == 12 and x > 8) else hexa(["d8c89a", "e6d8ae"][beira > 0])
    # na página, a estrela no lugar da terceira linha
    grava(img, "obras", "xal_metal.png")


# --- desenhos do chão ---
def linhas(n, traços, largura, fundo=None):
    """Desenha 4x maior sem suavizar e reduz por vizinho: pixels cheios, sem borrão."""
    k = 4; im = Image.new("L", (n * k, n * k)); d = ImageDraw.Draw(im); traços(d, n * k, largura * k); return np.asarray(im.resize((n, n), Image.BOX)) > 110
ponta = lambda c, r, i: (c + r * np.sin(np.radians(i * 72)), c - r * np.cos(np.radians(i * 72)))     # a ponta 0 fica no alto da textura (à frente dele)
def estrela(d, n, l, r, i0=0):
    c = n / 2; P = [ponta(c, r, i) for i in range(5)]
    for i in range(5): d.line([P[i], P[(i + 2) % 5]], fill=255, width=round(l))
def circulo(d, n, r, l): c = n / 2; d.ellipse([c - r, c - r, c + r, c + r], outline=255, width=round(l))
def runas(n, r, quantas, tam):
    """Pequenas marcas quadradas em volta, como as das tatuagens: gancho, espiral e traço, sempre nessa ordem."""
    M = ["###\n#..\n###\n..#\n###", "###\n#.#\n#.#\n..#\n###", "#.#\n###\n.#.\n.#.\n###", "###\n..#\n.##\n.#.\n.#."]
    out = np.zeros((n, n), bool); c = n / 2
    for i in range(quantas):
        a = np.radians(360 / quantas * (i + .5)); g = [list(l) for l in M[i % 4].split("\n")]
        for y in range(-3 * tam, 3 * tam + 1):
            for x in range(-2 * tam, 2 * tam + 1):
                gx, gy = int(np.floor((x + 1.5 * tam) / tam)), int(np.floor((y + 2.5 * tam) / tam))
                if 0 <= gx < 3 and 0 <= gy < 5 and g[gy][gx] == "#": px, py = c + (r - 0) * np.sin(a) + x * np.cos(a) + y * -np.sin(a) * -1 * -1, c - r * np.cos(a) + x * np.sin(a) + y * np.cos(a); out[int(np.clip(py, 0, n - 1)), int(np.clip(px, 0, n - 1))] = True
    return out
def ouro_no_chao(n, m, fundo_r, alfa=150):
    """Linhas de ouro com o miolo claro e a beira escura, sobre um fundo preto translúcido."""
    y, x = np.mgrid[0:n, 0:n] + .5; r = np.hypot(x - n / 2, y - n / 2); img = np.zeros((n, n, 4), np.uint8); img[r < fundo_r] = (*PRETO[0][:3], alfa); dentro = m & np.roll(m, 1, 0) & np.roll(m, -1, 0) & np.roll(m, 1, 1) & np.roll(m, -1, 1)
    img[m] = OURO[3]; img[dentro] = OURO[6]; return img
def estrela_do_pentagono():
    n = 128; R = n / 2 / 1.2          # a textura cobre 1,2 vez o tamanho: as pontas caem onde estão as velas
    m = linhas(n, lambda d, N, l: (circulo(d, N, R * 1.02 * 4, l), circulo(d, N, R * 1.18 * 4, l), estrela(d, N, l, R * 4)), 2.6) | runas(n, R * 1.10, 20, 1)
    grava(ouro_no_chao(n, m, R * 1.19), "obras", "xal_star.png")
def sinais():
    n = 256; R = n / 2 / 1.2; c = n / 2
    m = linhas(n, lambda d, N, l: (circulo(d, N, R * 1.0 * 4, l), circulo(d, N, R * 1.18 * 4, l), circulo(d, N, R * .36 * 4, l), estrela(d, N, l, R * 4)), 3) | runas(n, R * 1.09, 30, 2)
    img = ouro_no_chao(n, m, R * 1.19, 120)
    # em cada ponta, um medalhão com a marca do demônio: redemoinho, aranha de ouro, gota de sangue, folha e floco de neve
    MARCA = ["...###...\n.##...##.\n.#..#..#.\n#..#.#..#\n#..#..#.#\n#...##..#\n.#.....#.\n.##...##.\n...###...", "#...#...#\n.#..#..#.\n..#.#.#..\n...###...\n####.####\n...###...\n..#.#.#..\n.#..#..#.\n#...#...#",
             "....#....\n....#....\n...###...\n...###...\n..#####..\n.#######.\n.###.###.\n.#######.\n..#####..", "......###\n....#####\n..######.\n.####.##.\n.###.###.\n.##.###..\n.#.###...\n.#.......\n#........", "....#....\n.#..#..#.\n..#.#.#..\n...###...\n#########\n...###...\n..#.#.#..\n.#..#..#.\n....#...."]
    COR = [hexa(v) for v in ("c9c2d8", "ffd668", "d01428", "9be04a", "8fe6ff")]; y, x = np.mgrid[0:n, 0:n] + .5
    for i in range(5):
        px, py = ponta(c, R, i); r = np.hypot(x - px, y - py); img[r < 13] = OURO[2]; img[r < 11.5] = PRETO[0]
        for gy, l in enumerate(MARCA[i].split("\n")):
            for gx, k in enumerate(l):
                if k == "#": X, Y = int(px) - 9 + gx * 2, int(py) - 9 + gy * 2; img[Y:Y + 2, X:X + 2] = COR[i]
    grava(img, "obras", "xal_sigil.png")
def peso():
    """Anéis apertados que descem para o meio, com setas que apontam para dentro."""
    n = 96; c = n / 2; R = n / 2 - 1; m = linhas(n, lambda d, N, l: [circulo(d, N, R * k * 4, l) for k in (.99, .72, .45, .2)], 2.2)
    for i in range(12):
        a = np.radians(i * 30)
        for k in range(6):
            for s in (-1, 1): r = R * .62 + k; x, y = c + np.sin(a) * r + s * k * np.cos(a) * .8, c - np.cos(a) * r + s * k * np.sin(a) * .8; m[int(y), int(x)] = True
    grava(ouro_no_chao(n, m, R, 135), "obras", "xal_weight.png")
def fenda():
    """O buraco para a Sexta Dimensão: preto cheio, com a beira de ouro quebrada em degraus."""
    n = 64; y, x = np.mgrid[0:n, 0:n] + .5; a = np.arctan2(y - n / 2, x - n / 2); r = np.hypot(x - n / 2, y - n / 2) + 1.6 * np.sign(np.sin(a * 9)) + 1.2 * np.sign(np.sin(a * 5 + 1)); img = np.zeros((n, n, 4), np.uint8)
    img[r < 27.5] = OURO[1]; img[r < 26.5] = LUZ[1]; img[r < 25] = LUZ[3]; img[r < 23.5] = OURO[0]; img[r < 22] = PRETO[1]; img[r < 19.5] = (4, 3, 2, 255); grava(img, "obras", "xal_pit.png")
def gelo():
    n = 64; m = linhas(n, lambda d, N, l: (circulo(d, N, (n / 2 - 1) * 4, l), *[d.line([(N / 2 - np.cos(k * np.pi / 3) * N * .45, N / 2 - np.sin(k * np.pi / 3) * N * .45), (N / 2 + np.cos(k * np.pi / 3) * N * .45, N / 2 + np.sin(k * np.pi / 3) * N * .45)], fill=255, width=round(l)) for k in range(3)]), 2)
    y, x = np.mgrid[0:n, 0:n] + .5; img = np.zeros((n, n, 4), np.uint8); img[np.hypot(x - 32, y - 32) < 31] = (60, 120, 170, 90); img[m] = hexa("bff2ff"); grava(img, "obras", "xal_ice.png")
def sombra():
    """A sombra de quem tem chifres: um homem de braços caídos e, na cabeça, os chifres do Xal'Thurion."""
    S = """
#..............#
##............##
.#............#.
.##..........##.
.##...####...##.
..##..####..##..
..############..
....########....
......####......
......####......
.......##.......
....########....
...##########...
...##.####.##...
...##.####.##...
...##.####.##...
...##.####.##...
...##.####.##...
......####......
......####......
......####......
......#..#......
.....##..##.....
.....##..##.....
.....##..##.....
.....##..##.....
"""
    grava(ascii_(S, {"#": (0, 0, 0, 190)}), "obras", "xal_shadow.png")


# --- o humano ---
def homem():
    P, P2, P3 = hexa("d9a066"), hexa("c68c54"), hexa("ad7644"); C, C2 = hexa("4a2f1b"), hexa("37220f"); B, B2, B3 = hexa("e9e2d0"), hexa("d3cab4"), hexa("b8ae97"); V, V2 = hexa("3a3230"), hexa("2b2523"); K, K2 = hexa("4b4438"), hexa("3a3429"); S = hexa("1e1a18")
    img = np.zeros((64, 64, 4), np.uint8); r = lambda x, y, w, h, c: img.__setitem__((slice(y, y + h), slice(x, x + w)), c)
    # cabeça: cabelo curto, rosto comum, um sorriso largo demais
    r(8, 0, 8, 8, C); r(16, 0, 8, 8, P2)
    for x in (0, 8, 16, 24): r(x, 8, 8, 8, P)
    r(24, 8, 8, 6, C); r(24, 14, 8, 2, P2)
    for x in (0, 16): r(x, 8, 8, 3, C); r(x + (0 if x == 0 else 4), 11, 4, 2, C); r(x, 15, 8, 1, P2)
    for x in range(8, 16): img[8, x] = C; img[9, x] = C if x not in (11, 12) else C2
    img[10, 8] = img[10, 15] = C; img[8, 10:14] = C2
    img[12, 9] = img[12, 14] = hexa("ffffff"); img[12, 10] = img[12, 13] = hexa("2a1a0c"); img[11, 9:11] = img[11, 13:15] = C; img[13, 11:13] = P2
    img[14, 9:15] = hexa("ffffff"); img[14, 9] = img[14, 14] = hexa("7a3b2c"); img[15, 10:14] = hexa("7a3b2c"); img[15, 8] = img[15, 15] = P2; img[13, 8] = img[13, 15] = P2
    # corpo: camisa clara, colete escuro e cinto
    r(20, 16, 8, 4, B); r(28, 16, 8, 4, V2); r(16, 20, 4, 12, V); r(28, 20, 4, 12, V); r(20, 20, 8, 12, V); r(32, 20, 8, 12, V); r(23, 20, 2, 9, B); r(22, 20, 4, 1, B); r(22, 21, 1, 1, B); r(25, 21, 1, 1, B)
    for y in (23, 25, 27): img[y, 25] = OURO[4]
    for x in (16, 20, 28, 32): r(x, 30, 4 if x in (16, 28) else 8, 1, S)
    img[30, 23:25] = OURO[4]; r(16, 31, 24, 1, K); r(32, 20, 1, 10, V2); r(39, 20, 1, 10, V2)
    def braco(ox, oy):
        r(ox + 4, oy, 4, 4, B); r(ox + 8, oy, 4, 4, P2); r(ox, oy + 4, 16, 9, B); r(ox, oy + 12, 16, 1, B3); r(ox, oy + 13, 16, 3, P); r(ox, oy + 15, 16, 1, P2)
        for x in (3, 7, 11, 15): r(ox + x, oy + 4, 1, 8, B2)
    def perna(ox, oy):
        r(ox + 4, oy, 4, 4, K); r(ox + 8, oy, 4, 4, S); r(ox, oy + 4, 16, 12, K); r(ox, oy + 13, 16, 3, S); r(ox, oy + 13, 16, 1, PRETO[3])
        for x in (3, 7, 11, 15): r(ox + x, oy + 4, 1, 9, K2)
    braco(40, 16); braco(32, 48); perna(0, 16); perna(16, 48)
    grava(img, "obras", "xal_man.png")
    # as rachaduras: riscos em degraus que partem do rosto e do peito
    g = np.zeros((64, 64, 4), np.uint8)
    def risco(x, y, passos, c=LUZ[2]):
        g[y, x] = LUZ[3]
        for p in passos: dx, dy = dict(d=(1, 0), e=(-1, 0), b=(0, 1), c=(0, -1))[p]; x += dx; y += dy; g[y, x] = c
    risco(11, 8, "bbdbbebb"); risco(14, 9, "bebbb"); g[12, 10] = g[12, 13] = LUZ[3]; risco(23, 20, "bbdbbebbdbb"); risco(26, 22, "bebbdbb"); risco(21, 24, "bbdb"); risco(17, 21, "bbdbbeb"); risco(30, 21, "bdbbebb"); risco(35, 21, "bbdbbdbbeb"); risco(26, 9, "bdbbeb"); risco(3, 9, "bbdbb"); risco(20, 9, "bdbbeb")
    for ox, oy in ((40, 20), (32, 52), (0, 20), (16, 52)): risco(ox + 5, oy, "bbdbbebbb"); risco(ox + 13, oy + 2, "bbebbdb"); risco(ox + 1, oy + 1, "bdbbbeb"); risco(ox + 9, oy + 3, "bdbbeb")
    grava(g, "obras", "xal_man_cracks.png")


# --- itens, ícones e a barra ---
COR = {"k": PRETO[0], "n": PRETO[1], "o": PRETO[2], "p": PRETO[3], "q": PRETO[4], "r": PRETO[5], "1": OURO[0], "2": OURO[1], "3": OURO[2], "4": OURO[3], "5": OURO[4], "6": OURO[5], "7": OURO[6], "V": LUZ[0], "W": LUZ[1], "X": LUZ[2], "Y": LUZ[3], "e": hexa("5c3c0c"), "R": hexa("a01820"), "S": hexa("d8323a"), "w": hexa("f4ead0")}
OVO = """
.k............k.
.pk...eeee...kp.
.qpk.e6654e.kpq.
..qpe665443epq..
...e66554443e...
..e6XY6554YX3e..
..e65WX55XW43e..
..eXY665544YXe..
.e65WX5544XW43e.
.eXY6555444YX3e.
.e6WX555444XW3e.
.e5n5n5n4n4n32e.
.e5nnn5n4nnn32e.
..e54n4n4n322e..
...e44333222e...
....eeeeeeee....
"""
CHIFRE = """
............nn..
...........nrpn.
...........nqpn.
..........nrqon.
..........nqpon.
.........nrqpn..
.........nqpon..
........nrqpn...
.......nrqpon...
..nnnnnrqqpn....
.erqqqrqqpon....
.e7rqqqppon.....
e76epppoon......
e65eoonnn.......
.e4en...........
..ee............
"""
def bosses_bar():
    img = np.zeros((64, 256, 4), np.uint8); r = lambda x, y, w, h, c: img.__setitem__((slice(y, y + h), slice(x, x + w)), c)
    # o molde: duas réguas de ouro chanfrado com bandas pretas, como as tatuagens das pernas dele
    for y0, inv in ((10, 0), (21, 1)):
        for k, c in enumerate((1, 5, 0) if not inv else (0, 4, 1)): r(10, y0 + k, 190, 1, OURO[c])
        for x in range(26, 190, 24):
            if not 84 < x < 118: r(x, y0, 5, 3, PRETO[1]); r(x + 1, y0 + 1, 3, 1, PRETO[4]); r(x + 7, y0, 2, 3, PRETO[2])
    # os cantos: placas de ouro com a espiral dele
    ESP = ["#####", "#....", "#.###", "#...#", "#####"]
    for x0 in (1, 197):
        r(x0, 6, 13, 22, PRETO[0]); r(x0 + 1, 7, 11, 20, OURO[1]); r(x0 + 2, 8, 9, 18, OURO[4]); r(x0 + 2, 8, 9, 1, OURO[6]); r(x0 + 2, 25, 9, 1, OURO[2])
        for y in range(5):
            for x in range(5):
                if ESP[y][x if x0 == 1 else 4 - x] == "#": img[12 + y, x0 + 4 + x] = PRETO[1]
        r(x0 + 2, 19, 9, 2, PRETO[1]); r(x0 + 2, 22, 9, 1, PRETO[2])
    # o rosto no meio, com os seis olhos, a grade da boca e os chifres abertos
    H = """
.nn..........................nn.
.np..........................pn.
.nqn........................nqn.
.nqp........................pqn.
..nqpn...eeeeeeeeeeeeee...npqn..
..nqqpnnne666666555555ennnpqqn..
...npqqqpe6XY6655554YX4epqqqpn...
....nnppoe5WXY66555YXW4eoppnn....
.......nne666665555554enn.......
.........e6XY6655554YX4e.........
.........e5WXY66554YXW4e.........
.........e655555444443e.........
.........e6XY5555444YX3e.........
.........e5WXY55544YXW3e.........
.........e5n5n5n5n4n4n3e.........
.........e5nnn5n5n4nnn3e.........
.........e44n4n4n3n3n32e.........
..........eeeeeeeeeeeeee..........
"""
    h = ascii_("\n".join(l.ljust(33, ".")[:33] for l in H.strip("\n").split("\n")), COR); a = h[..., 3] > 0; x0 = 105 - 16; img[5:5 + h.shape[0], x0:x0 + 33][a] = h[a]
    # a vida: ouro com as bandas pretas em diagonal, que correm; e o fundo vazio
    for y in range(8):
        for x in range(256):
            f = (x + y) % 32; img[32 + y, x] = PRETO[[2, 3, 2, 1][f // 2 % 4]] if f < 6 else PRETO[1] if f in (8, 9) else OURO[[5, 6, 5, 4, 4, 3, 2, 1][y]]
        img[42 + y, :182] = PRETO[0] if y in (0, 7) else hexa("1c1812")
    img[13:21, 14:196] = np.where(img[13:21, 14:196], img[13:21, 14:196], 0); face = img[13:21, 84:127]     # o rosto fica por cima da barra
    grava(img, "itens", "bossbar_xalthurion.png")
CONTROLE = """
..................
.....eeeeeeee.....
...ee44555544ee...
..e4eeeeeeeee44e..
..e4e6666666ee4e..
.e44e6eeeee66e44e.
.e4ee6e444e66e44e.
.e4e66e4e4e66ee4e.
.e4e66e4eee666e4e.
.e4e66e444466ee4e.
.e4ee66eeeee6e44e.
.e44ee666666ee4e..
..e44eeeeeeeee4e..
...ee4455554e4X...
.....eeeeeee.X....
..............X...
...............X..
..............X...
"""
TERROR = """
..................
.nn............nn.
.npn..........npn.
.nqpn.nnnnnn.npqn.
..nqpnoooooonpqn..
...nnoooooooonn...
....noooooooon....
...noXXoooXXoon...
...noXYXoXYXoon...
...nooXXoXXooon...
...nooooooooon....
...noXXXXXXXXon...
...nowXwXwXwXon...
...nooXwXwXXoon...
....nooXXXXoon....
.....nnoooonn.....
.......nnnn.......
..................
"""
PESO = """
........WW........
........XX........
....W...XX...W....
....X...XX...X....
....X.XXXXXX.X....
..XXXX.XXXX.XXXX..
...XX...XX...XX...
....X...XX...X....
..................
.....nnnnnnnn.....
....nqqqqqqqpn....
...nqppppppppon...
...nqpp3pp3ppon...
...npppppppppon...
..nppp333333ppon..
..nooooooooooonn..
.eeeeeeeeeeeeeeee.
..................
"""
def eco():
    """A silhueta do Salto Temporal: a pele dele, claro por claro, só em ouro."""
    pele = np.asarray(Image.open(os.path.join(AQUI, "xalthurion.png")).convert("RGBA")); claro = pele[..., :3].mean(-1); tons = np.array([OURO[2], OURO[3], OURO[4], OURO[5], OURO[6], LUZ[3]], np.uint8)
    img = tons[np.clip((claro / 200 * 6).astype(int), 0, 5)]; img[..., 3] = pele[..., 3]; grava(img, "obras", "xal_echo.png")


if __name__ == "__main__":
    metal(); estrela_do_pentagono(); sinais(); peso(); fenda(); gelo(); sombra(); eco(); homem(); bosses_bar()
    grava(ascii_(OVO, COR), "itens", "xalthurion_spawn_egg.png"); grava(ascii_(CHIFRE, COR), "itens", "xalthurion_horn.png")
    for n, t in dict(mind_control=CONTROLE, terror=TERROR, crushed=PESO).items(): grava(ascii_(t, COR)[:18, :18], "efeitos", n + ".png")
