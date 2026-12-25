"""Aerocolossus: a Pipa da Tempestade (o item e a pipa no ar) e as penas douradas da Chuva de Penas.

- itens/storm_kite.png (16x16): a pipa de membrana de phantom, com varetas e um olho do Ender no meio;
- storm_kite.png (32x48): a pipa no ar (32x32), quatro laços da rabiola (32x8) e, embaixo, a cor da linha;
- golden_feather.png (8x24): a pena dourada, ponta em cima e cálamo embaixo.
Só padrões regulares, nunca ruído. Rode com:  python Recursos/aerocolossus/gerar_pipa.py
"""
import os
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
PELE, PELE_L, PELE_D, PELE_DD = (92, 102, 164), (126, 138, 200), (68, 74, 130), (44, 48, 92)
PAU, PAU_D = (164, 118, 66), (110, 74, 40)
OURO, OURO_L, OURO_D = (230, 184, 70), (252, 226, 136), (166, 116, 34)
OLHO, OLHO_L, OLHO_D, FENDA = (44, 150, 128), (134, 232, 196), (20, 82, 78), (10, 30, 34)
LINHA = (222, 220, 232)


def pipa(n, borda):
    """Losango de lado cheio, com a cruz de varetas e o olho no meio."""
    img = Image.new("RGBA", (n, n)); p = img.load(); c = (n - 1) / 2; meio = c * .8   # as varetas se cruzam acima do meio
    for y in range(n):
        for x in range(n):
            larg = (y / meio if y < meio else (n - 1 - y) / (n - 1 - meio)) * c
            dx = abs(x - c)
            if dx > larg + .5: continue
            if dx > larg - borda: cor = PELE_DD
            elif dx < (1 if n > 16 else .6): cor = PAU if y % 4 else PAU_D
            elif abs(y - meio) < (1 if n > 16 else .6): cor = PAU if x % 4 else PAU_D
            else:
                dentro = larg - dx   # dobras da membrana, paralelas à borda
                cor = PELE_L if int(dentro) % (6 if n > 16 else 4) == 2 else PELE_D if y > meio and (x > c) else PELE
            p[x, y] = cor + (255,)
    r = n * .17
    for y in range(n):
        for x in range(n):
            d = ((x - c) ** 2 + (y - meio) ** 2) ** .5
            if d <= r + .3:
                cor = OLHO_D if d > r - .8 else OLHO_L if y < meio - r * .3 and x < c else OLHO
                if abs(x - c) < max(.6, n * .035) and d < r * .72: cor = FENDA
                p[x, y] = cor + (255,)
    return img


# --- no ar
ar = Image.new("RGBA", (32, 48)); ar.paste(pipa(32, 1.2), (0, 0)); p = ar.load()
for k in range(4):   # laços: dois triângulos de membrana presos num nó
    a, b = [(PELE_L, PELE_D), (OURO_L, OURO_D)][k % 2]
    for y in range(8):
        for x in range(8):
            dx = abs(x - 3.5)
            if dx < 1: cor = LINHA if y not in (3, 4) else OURO_D
            elif abs(y - 3.5) <= dx * .9: cor = a if y < 4 else b
            else: continue
            p[k * 8 + x, 32 + y] = cor + (255,)
for y in range(40, 48):
    for x in range(32): p[x, y] = LINHA + (255,)
ar.save(os.path.join(AQUI, "storm_kite.png"))

# --- o item: a pipa inclinada, com um pedaço de rabiola
item = Image.new("RGBA", (16, 16)); base = pipa(11, .9); item.paste(base, (0, 0)); q = item.load()
p11 = base.load()
for x, y, c in [(5, 11, LINHA), (6, 12, LINHA), (7, 12, PELE_L), (7, 13, LINHA), (6, 13, PELE_D), (8, 13, LINHA), (9, 12, LINHA), (10, 12, OURO_L), (10, 13, LINHA), (11, 13, OURO_D), (11, 14, LINHA), (12, 14, LINHA), (13, 13, LINHA), (14, 12, LINHA), (13, 14, PELE_L), (12, 13, PELE_D)]:
    q[x, y] = c + (255,)
item.save(os.path.join(AQUI, "itens", "storm_kite.png"))

# --- a pena dourada
pena = Image.new("RGBA", (8, 24)); p = pena.load()
MEIA = [0, 1, 1, 2, 2, 3, 3, 3, 3, 3, 3, 3, 3, 3, 3, 2, 2, 2, 1]
for y, m in enumerate(MEIA):
    for x in range(8):
        d = x - 3.5; lado = int(abs(d))
        if lado > m: continue
        barba = (y + lado) % 4   # as barbas descem para fora, em espinha
        cor = OURO_L if lado == 0 else OURO_D if lado == m or barba == 0 else OURO if d > 0 else (242, 204, 100)
        p[x, y] = cor + (255,)
for y in range(len(MEIA), 24): p[3, y] = OURO_L + (255,); p[4, y] = OURO_D + (255,)
pena.save(os.path.join(AQUI, "golden_feather.png"))
