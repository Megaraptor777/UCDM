"""King Lurker: ovo gerador, emblema da barra de chefe e o rabisco do Bestiário Torto, acertados com o modelo novo.

- ../king_lurker_spawn_egg.png: a pele verde em cima, a quitina com os anéis embaixo e a coroa com os rubis na volta;
- ../bossbar_king_lurker.png: o medalhão passa a ter a coroa dele no lugar da espiral (o resto da barra não muda);
- ../boss_guide.png, célula 13 (coluna 1, linha 3): pescoço comprido, coroa, galhada, vela, quatro pernas e o ferrão, e um bonequinho
  ajoelhado.
Só padrões regulares, nunca ruído. Rode com:  python Recursos/king_lurker/gerar_extras.py
"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__)); UP = os.path.join(HERE, "..")
OURO, CLARO, ESCURO, RUBI = (228, 172, 40, 255), (250, 214, 92, 255), (164, 104, 22, 255), (190, 24, 40, 255)

# --- Ovo ---
velho = Image.open(os.path.join(HERE, "antigo", "king_lurker_spawn_egg.png")).convert("RGBA"); ovo = velho.copy(); p = ovo.load(); q = velho.load()
def fora(x, y): return not (0 <= x < 16 and 0 <= y < 16) or q[x, y][3] == 0
for y in range(16):
    linha = [x for x in range(16) if not fora(x, y)]
    for x in linha:
        borda = fora(x - 1, y) or fora(x + 1, y) or fora(x, y - 1) or fora(x, y + 1); u = (x - linha[0]) / max(1, len(linha) - 1)
        base = (62, 84, 76) if y < 7 else (62, 62, 66)
        if y >= 9 and (y - 9) % 3 == 0: base = (34, 34, 38)                                         # os anéis do abdome
        k = 0.55 if borda else 1.25 if u < 0.35 and y < 12 else 0.85 if u > 0.7 else 1
        p[x, y] = tuple(min(255, int(c * k)) for c in base) + (255,)
for x in range(16):                                                                                # a coroa dá a volta no ovo
    for y in (6, 7):
        if not fora(x, y): p[x, y] = ESCURO if fora(x - 1, y) or fora(x + 1, y) else RUBI if y == 7 and x % 3 == 1 else CLARO if y == 6 else OURO
    if not fora(x, 5) and x % 3 != 0: p[x, 5] = OURO
    if not fora(x, 4) and x % 3 == 1: p[x, 4] = CLARO
ovo.save(os.path.join(UP, "king_lurker_spawn_egg.png"))

# --- Barra ---
barra = Image.open(os.path.join(HERE, "antigo", "bossbar_king_lurker.png")).convert("RGBA"); b = barra.load()
COROA = ["......C......", "..C...C...C..", "C.CC.COC.CC.C", "COCCCCOCCCCOC", "COOOCOOOCOOOC", "OOOOOOOOOOOOO", "OROOROROROORO", "OOOOOOOOOOOOO", "EEEEEEEEEEEEE"]
for y in range(17):
    for x in range(96, 116):
        r, g, bl, a = b[x, y]
        if a and r > 90 and r - bl > 40: b[x, y] = (24, 30, 28, 255)                               # sai a espiral
for j, linha in enumerate(COROA):
    for i, c in enumerate(linha):
        if c != ".": b[99 + i, 4 + j] = {"C": CLARO, "O": OURO, "E": ESCURO, "R": RUBI}[c]
barra.save(os.path.join(UP, "bossbar_king_lurker.png"))

# --- Rabisco ---
atlas = Image.open(os.path.join(UP, "boss_guide.png")).convert("RGBA"); d = ImageDraw.Draw(atlas); ox, oy = 96, 192
d.rectangle([ox, oy, ox + 95, oy + 63], fill=(0, 0, 0, 0))
K, S, Q, V, B, A = (20, 20, 20, 255), (62, 96, 84, 255), (92, 92, 100, 255), (44, 78, 68, 255), (240, 240, 235, 255), (92, 62, 50, 255)
def L(pts, c=K, w=1): d.line([(ox + x, oy + y) for x, y in pts], fill=c, width=w)
def poly(pts, f): d.polygon([(ox + x, oy + y) for x, y in pts], fill=f, outline=K)
poly([(34, 36), (38, 22), (46, 13), (53, 24), (54, 36)], V); L([(43, 34), (45, 17)]); L([(49, 34), (48, 19)])       # a vela
for x in (38, 46, 54, 62): L([(x, 40), (x + 3, 50), (x + 1, 61), (x + 4, 61)], K, 2)                              # quatro pernas
poly([(56, 33), (70, 28), (80, 31), (85, 38), (76, 46), (58, 45)], Q)                                              # abdome
for x in (63, 70, 77): L([(x, 31), (x, 45)])
L([(84, 38), (91, 32), (93, 24)], K, 2)                                                                            # ferrão
poly([(28, 34), (58, 33), (60, 45), (34, 46)], Q); poly([(26, 14), (34, 14), (38, 36), (28, 38)], S)               # tronco e pescoço
L([(31, 40), (24, 46), (20, 43)], K, 2); L([(20, 43), (17, 47)]); L([(20, 43), (21, 48)])                          # braço e garras
poly([(5, 15), (17, 10), (34, 10), (34, 21), (18, 22), (5, 22)], S); L([(5, 18), (22, 18)])                        # cabeça
for x in range(6, 21, 3): d.rectangle([ox + x, oy + 19, ox + x + 1, oy + 20], fill=B)                              # dentes
d.rectangle([ox + 23, oy + 13, ox + 26, oy + 14], fill=(230, 30, 30, 255))                                        # olho vermelho
poly([(17, 10), (16, 2), (20, 6), (23, 0), (26, 6), (30, 2), (29, 10)], (246, 190, 40, 255))                       # a coroa
for x in (19, 23, 27): d.point([ox + x, oy + 8], fill=(200, 20, 40, 255))
L([(32, 11), (40, 5), (44, 0)], A, 2); L([(38, 6), (37, 0)], A, 2)                                                 # galhada
d.ellipse([ox + 2, oy + 46, ox + 8, oy + 52], outline=K); L([(6, 52), (8, 57), (13, 57), (13, 62)]); L([(8, 57), (4, 62)]); L([(7, 54), (12, 53)])   # o bonequinho, ajoelhado
atlas.save(os.path.join(UP, "boss_guide.png"))
