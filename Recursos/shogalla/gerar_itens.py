"""
Os ícones do Shogalla, com as cores dele: o ovo, o Bife de Shogalla e a Glândula de Fogo; a Upscale, o Químico U e o Fragmento de Asa de Flighter, redesenhados; a casca da bola de fogo que ele cospe; e as escamas de todos os
monstros que as deixam, cada uma do tamanho do dono (da do Boongalong, a menor, à do Ulliemurus, que enche o ícone), com as cores que já tinham.
python Recursos/shogalla/gerar_itens.py
"""
import math
import os
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
OVO = """
................
......kkkk......
.....kLDDlk.....
....kLDDDDmk....
....kLlDDlmk....
...kLlDDDDmmk...
...klDDDDDDmk...
..kLlllDDllmmk..
..kLllDDDDlmmk..
..kllDDDDDDmmk..
..klllleellmdk..
..klleEEEEemdk..
...kleEEEEedk...
...kmeeeeeedk...
....kkffffkk....
......kkkk......
"""
BIFE = """
................
.......kkkkk....
.....kkAAAaakk..
....kAAAsaaaabk.
...kAAAsaaaasbk.
..kAAAsaaaasabbk
..kAAsaaaasaabbk
.kAAsaaaasaabbck
.kAAaaaasaabbck.
.kPAaaasaabbck..
.kPPaasaabbck...
.kBPpaaabbck....
kWBkPppbbkk.....
kwWBkkkkk.......
.kwkk...........
..k.............
"""
GLANDULA = """
......kkk.......
.....kPpqk......
.....kPpqk......
....kkpqkk......
...kPPppqqkk....
..kPPpppppqqk...
.kPPpoooopqqqk..
.kPpoyyyyopqqk..
kPPoyYYYYyopqqk.
kPpoyYWWYyopqqk.
kPpoyYWWYyopqqk.
kPppoyYYyoppqqk.
.kPppoyyoppqqk..
.kqpppooppqqqk..
..kkqqqqqqqkk...
....kkkkkkk.....
"""
FRASCO = """
......kkkk......
......kBbk......
.....kkbckk.....
.....kWggsk.....
......kgsk......
....kkWggskk....
...kWWgggggsk...
..kWgggggggssk..
.kWLLLLLLLLLLsk.
.kglUUllllUUlsk.
.kgmUUmmmmUUmsk.
.kgmUUmmmmUUdsk.
.kgmuUUmmUUudsk.
..kgduUUUUuddk..
...kkdduudddk...
.....kkkkkkk....
"""
ASA = """
...kk...........
..kCckk.........
..kkCBBkk.......
..kbBbbBBkk.....
..kBdkkbbBBkkk..
.kmBmMkkkbbBBbkk
.kmBmMMmmkkkbbBk
.kMmBmMMmBmmkkck
.kMmBmMMmBmMMmk.
.kMmBdmMMmBmMmk.
..kMmBmMMmBmmdk.
..kMmBmmMmdBmdk.
..kmdBmdkmdBdk..
...kdBkk.kdBk...
....kBk...kBk...
.....k.....k....
"""
CORES = dict(k=(34, 10, 12), L=(150, 58, 52), l=(118, 38, 38), m=(98, 29, 30), d=(80, 24, 24), D=(44, 14, 18), s=(66, 20, 24), E=(176, 104, 84), e=(152, 84, 70), f=(122, 62, 54), w=(240, 234, 220), R=(255, 96, 24))
ASSADO = dict(k=(58, 22, 14), a=(164, 82, 42), A=(204, 122, 66), b=(136, 62, 32), c=(104, 44, 24), s=(84, 32, 18), P=(226, 146, 122), p=(196, 104, 86), B=(214, 202, 178), W=(250, 244, 230), w=(228, 216, 194))
FOGO = dict(k=(46, 12, 14), P=(196, 84, 66), p=(158, 52, 44), q=(116, 32, 32), v=(92, 22, 26), o=(236, 92, 24), y=(255, 142, 36), Y=(255, 204, 84), W=(255, 246, 206))

LIQUIDO = dict(k=(38, 12, 58), B=(172, 124, 76), b=(130, 88, 50), c=(92, 58, 32), W=(246, 250, 255), g=(196, 206, 226), s=(138, 146, 172), L=(196, 140, 244), l=(138, 66, 188), m=(104, 42, 150), d=(74, 26, 110), U=(250, 214, 255), u=(196, 128, 236))
MEMBRANA = dict(k=(58, 28, 34), C=(238, 216, 184), c=(196, 152, 122), B=(214, 172, 138), b=(166, 120, 98), M=(146, 82, 84), m=(118, 62, 66), d=(92, 46, 52))


def grava(nome, desenho, cores, n=16):
    ls = [l[:n].ljust(n, ".") for l in desenho.strip("\n").splitlines()]; assert len(ls) == n, (nome, len(ls)); im = Image.new("RGBA", (n, n))
    for y, l in enumerate(ls):
        for x, c in enumerate(l):
            if c != ".": im.putpixel((x, y), (*cores[c], 255))
    im.save(os.path.join(AQUI, "itens", nome + ".png"))


# nome, largura, altura, onde é mais larga (0 = no alto, 1 = na ponta), quão pontuda é, onde ficam as linhas de crescimento (a quantos pixels da beira), e as cores: contorno, sombra, cor, luz, brilho
ESCAMAS = [("boongalong_scale", 8, 10, .42, 1.0, (), ((129, 25, 61), (200, 20, 80), (255, 60, 120), (255, 110, 156), (255, 186, 210))),
           ("bogaras_scale", 10, 10, .50, .8, (), ((28, 58, 86), (82, 149, 183), (108, 176, 208), (150, 210, 240), (214, 240, 252))),
           ("frozen_scale", 10, 12, .36, 1.5, (), ((40, 90, 110), (90, 160, 190), (130, 205, 225), (176, 228, 242), (232, 250, 255))),
           ("sauronyx_scale", 10, 12, .36, 1.25, (2,), ((34, 70, 34), (50, 105, 50), (74, 142, 74), (100, 176, 98), (142, 218, 138))),
           ("made_in_sauron_scale", 12, 14, .30, 1.4, (3,), ((112, 0, 0), (174, 0, 0), (221, 0, 0), (255, 40, 40), (255, 112, 104))),
           ("shogalla_scale", 14, 15, .34, 1.15, (3,), ((40, 10, 10), (80, 24, 24), (111, 36, 36), (142, 56, 50), (184, 92, 80))),
           ("ulliemurus_scale", 16, 16, .32, .95, (3, 6), ((60, 32, 0), (96, 52, 0), (126, 69, 0), (156, 96, 26), (200, 142, 72)))]


def escama(nome, L, A, meio, ponta, linhas, cores):
    """Uma placa que se estreita até a ponta; as linhas de crescimento seguem a beira de baixo, e a luz vem do alto, à esquerda."""
    im = Image.new("RGBA", (16, 16)); y0 = (16 - A) // 2; dentro = np.zeros((18, 18), bool)
    for y in range(A):
        t = (y + .5) / A; w = (1 - ((meio - t) / meio) ** 2 * .72) ** .5 if t < meio else max(0, 1 - ((t - meio) / (1 - meio)) ** (2.2 / ponta)) ** (.62 * ponta ** .5); n = max(1, round(w * L / 2)); dentro[y0 + y + 1, 9 - n:9 + n] = True
    beira = {(x, y) for y in range(16) for x in range(16) if dentro[y + 1, x + 1] and not (dentro[y, x + 1] and dentro[y + 2, x + 1] and dentro[y + 1, x] and dentro[y + 1, x + 2])}
    baixo = [(x, y) for x, y in beira if y > y0 + A * .2 or not dentro[y + 1, x] or not dentro[y + 1, x + 2]]          # tudo, menos o alto, por onde ela se prendia na pele
    for y in range(16):
        for x in range(16):
            if not dentro[y + 1, x + 1]: continue
            if (x, y) in beira: v = 0
            else:
                d = round(min(math.hypot(x - a, y - b) for a, b in baixo) - .2); claro = (x - 7.5) / L + (y - y0 - A * .5) / A * .7 < -.04
                v = 1 if d in linhas else 3 if claro else 2
                if not linhas and not claro and d == 1: v = 1          # as pequenas só têm a sombra da beira
            im.putpixel((x, y), (*cores[v], 255))
    x1 = min(x for x, y in beira if y == y0 + 1 + (A > 9)); y1 = y0 + 1 + (A > 9)          # o brilho, no alto, à esquerda
    for i in range(max(1, L // 4)): im.putpixel((x1 + 1 + (L > 8) + i, y1), (*cores[4], 255))
    if L > 9: im.putpixel((x1 + 1 + (L > 8), y1 + 1), (*cores[4], 255))
    if nome == "bogaras_scale":          # a beirada amarela que ela tinha
        for x, y in sorted((x, y) for y in range(16) for x in range(16) if dentro[y + 1, x + 1] and (x, y) not in beira and (x, y + 1) in beira): im.putpixel((x, y), (244, 212, 60, 255))
    im.save(os.path.join(AQUI, "itens", nome + ".png"))


def maior():
    """A Upscale: uma escama roxa maior que todas, com outra dentro, de beira dourada, no lugar em que as que a formam se juntaram."""
    escama("upscale", 16, 16, .32, .95, (3,), ((38, 12, 58), (74, 26, 110), (112, 48, 158), (146, 84, 200), (232, 170, 255))); fora = Image.open(os.path.join(AQUI, "itens", "upscale.png"))
    escama("upscale", 8, 9, .34, 1.1, (), ((244, 212, 60), (112, 48, 158), (176, 120, 230), (232, 170, 255), (255, 244, 255))); fora.alpha_composite(Image.open(os.path.join(AQUI, "itens", "upscale.png")).copy()); fora.save(os.path.join(AQUI, "itens", "upscale.png"))


def bola():
    """A bola de fogo: rocha queimada, rachada, e o que arde dentro das rachas (64x32, um cubo de 10)."""
    n = 10; r = np.random.default_rng(7); P = r.random((20, 3)) * 2 - 1; P /= np.abs(P).max(1)[:, None]; casca, brasa = np.zeros((32, 64, 4), np.uint8), np.zeros((32, 64, 4), np.uint8)
    faces = dict(up=(10, 0, (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=(20, 0, (1, 0, 0), (0, 0, 1), (0, -1, 0)), west=(0, 10, (0, 0, 1), (0, -1, 0), (-1, 0, 0)), north=(10, 10, (1, 0, 0), (0, -1, 0), (0, 0, -1)), east=(20, 10, (0, 0, -1), (0, -1, 0), (1, 0, 0)), south=(30, 10, (-1, 0, 0), (0, -1, 0), (0, 0, 1)))
    for u0, v0, a, b, c in faces.values():
        for j in range(n):
            for i in range(n):
                q = np.array(a) * ((i + .5) / n * 2 - 1) + np.array(b) * ((j + .5) / n * 2 - 1) + np.array(c); d = np.sort(np.linalg.norm(P - q, axis=1)); k = int(np.linalg.norm(P - q, axis=1).argmin()); racha = d[1] - d[0]
                if racha < .10: cor = (255, 214, 96) if racha < .04 else (255, 138, 30); brasa[v0 + j, u0 + i] = (*cor, 255)
                else: cor = ((62, 20, 20), (82, 26, 24), (48, 15, 17))[k % 3]
                casca[v0 + j, u0 + i] = (*cor, 255)
    brasa[..., 3] = 255; Image.fromarray(casca).save(os.path.join(AQUI, "shogalla_fireball.png")); Image.fromarray(brasa).save(os.path.join(AQUI, "shogalla_fireball_glow.png"))


if __name__ == "__main__":
    os.makedirs(os.path.join(AQUI, "itens"), exist_ok=True)
    grava("shogalla_spawn_egg", OVO, CORES); grava("shogalla_steak", BIFE, ASSADO); grava("fire_gland", GLANDULA, FOGO)
    for e in ESCAMAS: escama(*e)
    maior(); grava("chemical_u", FRASCO, LIQUIDO); grava("flighter_wing_fragment", ASA, MEMBRANA)
    bola()
