"""Dryoskel: ovo gerador, emblema da barra de chefe e o rabisco do Bestiário Torto, acertados com o modelo novo.

- ../dryoskel_spawn_egg.png: o ovo de casca com veios em pé, o capuz de musgo no alto, os dois olhos e o coração na fresta das costelas;
- ../bossbar_dryoskel.png: no medalhão, o capuz com os dois olhos e a galhada; veios de casca e folhas em ritmo certo no lugar das manchas;
- ../boss_guide.png, célula 9 (coluna 1, linha 2): galhada, capuz, os quatro olhos do corpo, o coração e as mãos de garra, com a foice de duas lâminas.
Só padrões regulares, nunca ruído. Rode com:  python Recursos/dryoskel/gerar_extras.py
"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__)); UP = os.path.join(HERE, "..")
PRETO, FUNDO, ESCURA, CASCA, CLARA, LUME = (20, 18, 13, 255), (32, 23, 12, 255), (49, 33, 20, 255), (74, 48, 31, 255), (99, 66, 45, 255), (137, 99, 70, 255)
MUSGO0, MUSGO, MUSGO2, FOLHA, VERDE, OLHO, BRILHO = (23, 29, 16, 255), (41, 51, 28, 255), (62, 76, 43, 255), (92, 118, 64, 255), (84, 190, 52, 255), (136, 220, 114, 255), (214, 250, 176, 255)

# --- Ovo ---
velho = Image.open(os.path.join(HERE, "antigo", "dryoskel_spawn_egg.png")).convert("RGBA"); q = velho.load(); ovo = velho.copy(); p = ovo.load()
def fora(x, y): return not (0 <= x < 16 and 0 <= y < 16) or q[x, y][3] == 0
for y in range(16):
    for x in range(16):
        if fora(x, y): continue
        borda = fora(x - 1, y) or fora(x + 1, y) or fora(x, y - 1) or fora(x, y + 1); lado = abs(x - 7.5)
        capuz = y <= 3 or y <= 9 - lado * 0 and lado >= 3.4 + (y - 3) * .25 and y <= 8      # o capuz desce pelos lados
        veio = (x + (y // 5)) % 3
        p[x, y] = PRETO if borda else (MUSGO2 if (x + y) % 3 == 0 else MUSGO) if capuz else PRETO if y <= 6 else (CASCA, CLARA, ESCURA)[veio]
for x, y, c in ((6, 5, BRILHO), (9, 5, BRILHO), (6, 6, VERDE), (9, 6, VERDE), (7, 9, OLHO), (8, 9, VERDE), (7, 10, BRILHO), (8, 10, OLHO), (7, 11, VERDE), (8, 11, VERDE), (6, 9, PRETO), (9, 9, PRETO), (6, 11, PRETO), (9, 11, PRETO)): p[x, y] = c
ovo.save(os.path.join(UP, "dryoskel_spawn_egg.png"))

# --- Barra ---
barra = Image.open(os.path.join(HERE, "antigo", "bossbar_dryoskel.png")).convert("RGBA"); b = barra.load()
VEIO = (CASCA, CLARA, CASCA, ESCURA, CASCA, CLARA, LUME, CASCA, ESCURA)
for y in range(32):
    for x in range(barra.width):
        r, g, a_, al = b[x, y]
        if not al or 96 <= x <= 115 and y <= 17: continue
        ponta = x < 14 or x >= 196
        if g > r + 20 and not ponta: b[x, y] = MUSGO2 if (x // 2) % 2 == 0 else FOLHA                       # as folhinhas penduradas
        elif ponta: b[x, y] = PRETO if (x in (0, 209)) else VEIO[(x * 2 + (y // 4)) % 9]
        elif 9 <= y <= 24: b[x, y] = VEIO[(x // 2 + y * 3) % 9]
for x0 in (4, 203):                                                                                          # um oco com olho em cada ponta
    for y in range(12, 18):
        for x in range(x0, x0 + 4): b[x, y] = PRETO
    for x, y, c in ((x0 + 1, 14, BRILHO), (x0 + 2, 14, BRILHO), (x0 + 1, 15, VERDE), (x0 + 2, 15, VERDE)): b[x, y] = c
ROSTO = ["g...g.....g...g", ".g.gg.....gg.g.", "..gg.kkkkk.gg..", "...gkMmMmMkg...", "....kmMMMmk....", "...kMMKKKMMk...", "...kmKKKKKmk...", "...kMOKKKOMk...", "...kmVKKKVmk...", "...kMKKKKKMk...", "....kmKKKmk....", "....cMkkkMc....", ".....cmMmc.....", "......ccc......"]
limpo = [[b[92, y] if b[92, y][3] else (0, 0, 0, 0) for x in range(96, 116)] for y in range(18)]
for y in range(18):
    for x in range(95, 116): b[x, y] = limpo[y][0]
for j, l in enumerate(ROSTO):
    for i, c in enumerate(l):
        if c != ".": b[98 + i, 1 + j] = {"g": CLARA, "k": PRETO, "M": MUSGO2, "m": MUSGO, "K": FUNDO, "O": BRILHO, "V": VERDE, "c": CASCA}[c]
F, F2, F3 = (52, 128, 34, 255), (74, 164, 46, 255), (118, 208, 74, 255)
for y in range(32, 40):                                                                                      # a seiva: ondas certas no lugar dos pontos
    for x in range(barra.width):
        if b[x, y][3]: k = (x + 2 * y) % 16; b[x, y] = F3 if y == 32 or k < 2 else F2 if k < 8 else F
barra.save(os.path.join(UP, "bossbar_dryoskel.png"))

# --- Rabisco ---
atlas = Image.open(os.path.join(UP, "boss_guide.png")).convert("RGBA"); d = ImageDraw.Draw(atlas); ox, oy = 96, 128
d.rectangle([ox, oy, ox + 95, oy + 63], fill=(0, 0, 0, 0))
K, B, C, M, O = (24, 18, 12, 255), (92, 62, 40, 255), (58, 38, 24, 255), (58, 80, 40, 255), (120, 230, 90, 255)
def L(pts, c=K, w=1): d.line([(ox + x, oy + y) for x, y in pts], fill=c, width=w)
def poly(pts, f, o=K): d.polygon([(ox + x, oy + y) for x, y in pts], fill=f, outline=o)
for s in (-1, 1):
    X = lambda v: 42 + s * v
    L([(X(4), 9), (X(9), 4), (X(10), 0)], B); L([(X(8), 5), (X(16), 3), (X(18), 0)], B); L([(X(13), 4), (X(15), 7)], B)              # galhada
    poly([(X(4), 33), (X(8), 33), (X(9), 47), (X(10), 59), (X(4), 59), (X(5), 46)], B); L([(X(3), 60), (X(12), 60)]); L([(X(7), 36), (X(7), 57)], C)   # pernas de tronco
    poly([(X(10), 17), (X(17), 19), (X(20), 32), (X(19), 44), (X(15), 44), (X(15), 32), (X(10), 26)], B); L([(X(16), 22), (X(17), 42)], C)            # braços
    poly([(X(7), 14), (X(18), 14), (X(21), 21), (X(14), 23), (X(8), 20)], M)                                                                           # folhas do ombro
    for a in (-3, 0, 3): L([(X(17 + a // 2), 44), (X(17 + a), 53)])                                                                                   # garras
poly([(32, 17), (52, 17), (50, 30), (47, 37), (37, 37), (34, 30)], B)
for y in (23, 27, 31): L([(36, y), (48, y)], C)
d.ellipse([ox + 40, oy + 23, ox + 44, oy + 28], fill=O, outline=K)
for x, y in ((35, 19), (48, 20), (27, 18), (56, 18)): d.rectangle([ox + x, oy + y, ox + x + 1, oy + y + 1], fill=O, outline=None)
poly([(42, 5), (49, 9), (51, 18), (46, 21), (42, 23), (38, 21), (33, 18), (35, 9)], M); poly([(42, 10), (46, 13), (46, 18), (42, 20), (38, 18), (38, 13)], K)
for x in (39, 44): d.rectangle([ox + x, oy + 14, ox + x + 1, oy + 15], fill=O)
L([(62, 40), (66, 46), (70, 40)], B); L([(66, 46), (66, 62)], B)
for y in (30, 38): L([(64, y + 10), (70, y + 4), (80, y), (90, y + 2)], K); L([(65, y + 11), (72, y + 6), (81, y + 2), (90, y + 2)], O)                 # a foice de duas lâminas
d.ellipse([ox + 78, oy + 46, ox + 83, oy + 51], outline=K); L([(80, 51), (80, 57)]); L([(80, 57), (77, 62)]); L([(80, 57), (84, 62)]); L([(80, 53), (75, 50)]); L([(80, 53), (86, 50)])   # o bonequinho, agachado
atlas.save(os.path.join(UP, "boss_guide.png"))
