"""Aerocolossus: a barra de chefe, o rabisco do Bestiário Torto e o troféu (a Pena de Aço).

- ../bossbar_aerocolossus.png (atlas 256x64 lido por client/BossBarStyles): a moldura de pérola com filetes de ouro, uma
  asa de pérola com pontas de ouro em cada ponta e, no meio, um medalhão com o olho roxo; o preenchimento (256x8 em v=32, que se
  repete e rola) é vento violeta-claro correndo em faixas diagonais; o espaço vazio (182x8 em v=42) é céu de tempestade;
- ../boss_guide.png, célula 19 (coluna 3, linha 4): um dragão de asas abertas com um olho só, e um bonequinho empinando pipa;
- itens/steel_feather.png: a pena da ponta da cauda: aço por dentro, ouro por fora.
Só padrões regulares, nunca ruído. Rode com:  python Recursos/aerocolossus/gerar_extras.py
"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
PEARL, PEARL_L, PEARL_D, PEARL_DD = (236, 234, 246), (252, 252, 255), (212, 208, 230), (150, 142, 176)
GOLD, GOLD_L, GOLD_D = (230, 184, 70), (252, 226, 136), (166, 116, 34)
STEEL, STEEL_L, STEEL_D, STEEL_DD = (160, 170, 188), (208, 216, 230), (108, 116, 136), (70, 76, 94)
VIOLET_D, VIOLET, VIOLET_L, EDGE = (86, 26, 140), (156, 70, 236), (206, 150, 255), (246, 250, 255)
OUTLINE = (52, 46, 70)

# ---------------------------------------------------------------- boss bar
img = Image.new("RGBA", (256, 64), (0, 0, 0, 0)); p = img.load()
def put(x, y, c):
    if 0 <= x < 256 and 0 <= y < 64: p[x, y] = c + (255,)
# the rails above and below the slot (14..195, 13..20)
for x in range(10, 200):
    for y in list(range(10, 13)) + list(range(21, 24)):
        c = PEARL
        if y in (10, 23): c = OUTLINE
        elif y in (11, 22): c = PEARL_L if y == 11 else PEARL_D
        if y in (12, 21): c = GOLD if x % 12 else GOLD_L              # a gold fillet with bright studs
        put(x, y, c)
for y in range(13, 21):
    for x in (11, 12, 13, 196, 197, 198):
        put(x, y, OUTLINE if x in (11, 198) else PEARL)
# the wings at both ends: fingers of pearl fanning out, tipped with gold, longest in the middle
def wing(cx, side):
    for k, length in enumerate((5, 8, 10, 8, 5)):
        y0 = 8 + k * 4
        for i in range(length):
            x = cx + side * i
            put(x, y0, OUTLINE); put(x, y0 + 1, PEARL_L if i < length - 2 else GOLD_L); put(x, y0 + 2, PEARL_D if i < length - 2 else GOLD); put(x, y0 + 3, OUTLINE)
        put(cx + side * length, y0 + 1, OUTLINE); put(cx + side * length, y0 + 2, OUTLINE)
    for y in range(8, 28): put(cx, y, GOLD if y % 3 else GOLD_L)    # the golden quill they hang from
wing(9, -1); wing(200, 1)
# the medallion: a pearl disc with a gold ring and the violet eye
cx, cy = 105, 16
for y in range(0, 33):
    for x in range(cx - 16, cx + 17):
        dx, dy = (x - cx) / 14.5, (y - cy) / 15.5
        r = dx * dx + dy * dy
        if r > 1: continue
        c = OUTLINE if r > 0.86 else GOLD if r > 0.7 else (GOLD_L if r > 0.64 and (x + y) % 3 == 0 else PEARL_L if dy < -0.2 else PEARL)
        put(x, y, c)
for y in range(11, 22):   # the eye: an almond of violet with a slit pupil
    for x in range(cx - 9, cx + 10):
        dx, dy = (x - cx) / 9.5, (y - cy) / 5.5
        r = dx * dx + dy * dy
        if r > 1: continue
        c = OUTLINE if r > 0.8 else VIOLET_L if r > 0.55 else VIOLET
        if abs(x - cx) <= 1 and r <= 0.8: c = (34, 6, 60)
        put(x, y, c)
put(cx + 3, cy - 2, EDGE); put(cx + 4, cy - 2, EDGE)                  # the glint
# the fill (v = 32): pale violet wind in diagonal bands, tiling every 256 px
for x in range(256):
    for y in range(8):
        band = (x + y * 2) % 16
        c = (196, 170, 255) if band < 6 else (226, 214, 255) if band < 9 else (170, 136, 240)
        if band == 6: c = (250, 246, 255)
        if y in (0, 7): c = (140, 104, 214)
        put(x, 32 + y, c)
# the empty slot (v = 42): a stormy sky, slate with faint streaks
for x in range(182):
    for y in range(8):
        put(x, 42 + y, (24, 26, 40) if y in (0, 7) else (52, 56, 78) if (x + y * 3) % 14 else (74, 80, 108))
img.save(os.path.join(HERE, "..", "bossbar_aerocolossus.png"))

# ---------------------------------------------------------------- the Crooked Bestiary's doodle (cell 19)
atlas = Image.open(os.path.join(HERE, "..", "boss_guide.png")).convert("RGBA"); d = ImageDraw.Draw(atlas)
ox, oy = 288, 256
d.rectangle([ox, oy, ox + 95, oy + 63], fill=(0, 0, 0, 0))
K, W, G, S, P = (20, 20, 20, 255), (250, 250, 255, 255), (230, 180, 60, 255), (150, 160, 180, 255), (150, 70, 220, 255)
def L(points, colour, width=2): d.line([(ox + x, oy + y) for x, y in points], fill=colour, width=width)
d.polygon([(ox + 48, oy + 24), (ox + 8, oy + 10), (ox + 14, oy + 22), (ox + 6, oy + 26), (ox + 40, oy + 32)], fill=S, outline=K)   # left wing
d.polygon([(ox + 48, oy + 24), (ox + 88, oy + 10), (ox + 82, oy + 22), (ox + 90, oy + 26), (ox + 56, oy + 32)], fill=S, outline=K)  # right wing
d.ellipse([ox + 40, oy + 20, ox + 56, oy + 38], fill=W, outline=K)                                                                   # the body
L([(48, 38), (52, 48), (46, 56), (50, 62)], K, 3); L([(48, 38), (52, 48), (46, 56), (50, 62)], W, 1)                                  # the tail
d.ellipse([ox + 42, oy + 6, ox + 54, oy + 20], fill=W, outline=K)                                                                    # the head
d.ellipse([ox + 45, oy + 10, ox + 51, oy + 15], fill=P, outline=K)                                                                   # ONE eye
L([(48, 6), (46, 1), (50, 1), (48, 6)], G, 1)                                                                                         # the crest
for x in (20, 30, 66, 76): L([(x, 15), (x + 2, 20)], K, 1)                                                                           # the feather lines
L([(12, 52), (12, 58)], K, 1); d.ellipse([ox + 10, oy + 48, ox + 14, oy + 52], outline=K)                                            # the stick man...
L([(9, 54), (15, 54)], K, 1); L([(12, 58), (10, 62)], K, 1); L([(12, 58), (14, 62)], K, 1)
L([(12, 54), (18, 48), (24, 46)], K, 1)                                                                                               # ...flying a kite
d.polygon([(ox + 24, oy + 46), (ox + 27, oy + 38), (ox + 33, oy + 40), (ox + 31, oy + 47)], fill=P, outline=K)
for x in (70, 80): L([(x, 40), (x + 3, 44), (x, 48)], (120, 120, 150, 255), 1)                                               # the wind
atlas.save(os.path.join(HERE, "..", "boss_guide.png"))

# ---------------------------------------------------------------- the Steel Feather
item = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); q = item.load()
# the feather at the end of his tail, from the bottom-left to the top-right: the vane of steel, its rim and its shaft of gold
HALF = {3: 1, 4: 2, 5: 3, 6: 4, 7: 4, 8: 4, 9: 4, 10: 3, 11: 3, 12: 2, 13: 1}   # how broad it is on each side, along the shaft
for y in range(16):
    for x in range(16):
        along, across = (x + 15 - y) / 2, x - (15 - y)      # along the shaft, and off it
        half = HALF.get(int(along), 0); off = abs(across)
        if off > half * 1.4: continue
        rim = off + 1.4 > HALF.get(int(along + .5), 0) * 1.4 or off + 1.4 > HALF.get(int(along - .5), 0) * 1.4
        c = (GOLD_D if across > 0 else GOLD) if rim else (STEEL_L if across < 0 else STEEL) if int(along * 2 + off) % 4 else STEEL_D
        q[x, y] = c + (255,)
for t in range(16): q[t, 15 - t] = (GOLD_D if t < 1 else GOLD if t < 3 else GOLD_L) + (255,)
os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
item.save(os.path.join(HERE, "itens", "steel_feather.png"))
# ---------------------------------------------------------------- the egg: its scales are gold now, not steel
p = os.path.join(HERE, "itens", "aerocolossus_spawn_egg.png"); egg = Image.open(p).convert("RGBA"); q = egg.load()
for y in range(16):
    for x in range(16):
        r, g, b, a = q[x, y]
        if a and b > r and max(r, g, b) < 200 and b - g < 30: q[x, y] = GOLD + (255,)
egg.save(p)
print("ok")
