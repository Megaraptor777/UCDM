"""Sageki Kyiozaki: a barra de chefe, os ovos, o bloco de sangue-osso e o rabisco do Bestiário Torto.

- ../bossbar_sageki_kyiozaki.png (atlas 256x64 lido por client/BossBarStyles): trilhos de osso marfim com juntas de
  vértebra, gotas de sangue preto escorrendo, uma garra de cada lado e, no meio, um crânio de chupacabra de boca aberta;
  o preenchimento (256x8 em v=32, que rola) é sangue preto com veios carmesim em faixas; o vazio (182x8 em v=42) é
  carne escura;
- itens/sageki_kyiozaki_spawn_egg.png e itens/amalgam_spawn_egg.png: no formato dos ovos do mod (o do Bogaras);
- bloco/bloodbone.png: o casco do Ato Final, tijolos de osso assentados com sangue;
- ../boss_guide.png, célula 20 (coluna 0, linha 5; o atlas cresce para 384x384): o monstro de pescoço comprido com os
  tentáculos abertos, uma poça e um bonequinho.
Só padrões regulares, nunca ruído. Rode com:  python Recursos/sageki/gerar_extras.py
"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
BONE, BONE_L, BONE_D, BONE_DD = (232, 224, 200), (250, 246, 232), (204, 194, 168), (150, 138, 110)
RED, RED_L, RED_D, RED_DD = (178, 34, 42), (214, 70, 72), (126, 18, 28), (80, 8, 16)
BLACK, BLACK_L = (14, 4, 8), (40, 10, 18)
OUTLINE = (34, 10, 14)

# ---------------------------------------------------------------- boss bar
img = Image.new("RGBA", (256, 64), (0, 0, 0, 0)); p = img.load()
def put(x, y, c):
    if 0 <= x < 256 and 0 <= y < 64: p[x, y] = c + (255,)
for x in range(10, 200):   # bone rails, a vertebra joint every 10 px
    for y in list(range(10, 13)) + list(range(21, 24)):
        c = BONE
        if y in (10, 23): c = OUTLINE
        elif y in (11, 22): c = BONE_L if y == 11 else BONE_D
        if x % 10 == 0 and y not in (10, 23): c = BONE_DD
        put(x, y, c)
    if x % 14 == 7:   # black blood dripping from the lower rail
        for k in range(1 + (x // 14) % 3):
            put(x, 24 + k, BLACK if k < 2 else BLACK_L)
for y in range(13, 21):
    for x in (11, 12, 13, 196, 197, 198):
        put(x, y, OUTLINE if x in (11, 198) else BONE)
def claw(cx, side):   # three hooked talons at each end
    for k in range(3):
        y0 = 9 + k * 6
        for i in range(8):
            x, y = cx + side * i, y0 + (i * i) // 14
            put(x, y, OUTLINE); put(x, y + 1, BONE_L if i < 6 else BONE); put(x, y + 2, BONE_D); put(x, y + 3, OUTLINE)
    for y in range(8, 30): put(cx, y, RED_D if y % 3 else RED)
claw(9, -1); claw(200, 1)
cx, cy = 105, 16   # the skull: a long snout pointing down, jaws wide open, fangs and red eyes
for y in range(0, 33):
    for x in range(cx - 15, cx + 16):
        dx, dy = (x - cx) / 13.5, (y - cy + 3) / 12.5
        if dx * dx + dy * dy > 1 or y > 26: continue
        r = dx * dx + dy * dy
        put(x, y, OUTLINE if r > 0.84 else BONE_L if dy < -0.3 else BONE)
for y in range(18, 33):   # the open mouth: red inside, white fangs on both jaws
    half = 9 - (y - 18) // 3
    for x in range(cx - half, cx + half + 1):
        c = RED_DD if abs(x - cx) == half else RED if y < 30 else RED_D
        if y in (18, 19) and (x - cx) % 3 == 0: c = BONE_L
        if y in (31, 32) and (x - cx) % 3 == 1: c = BONE_L
        put(x, y, c)
for ex in (cx - 6, cx + 5):
    for y in range(10, 13):
        for x in range(ex, ex + 2): put(x, y, (230, 30, 36) if y < 12 else (140, 10, 20))
for x in range(256):   # the fill: black blood with crimson veins flowing in bands
    for y in range(8):
        band = (x + y * 3) % 20
        c = BLACK if band < 9 else BLACK_L if band < 12 else (110, 8, 20) if band < 15 else (160, 16, 30)
        if band == 15: c = (206, 40, 50)
        if y in (0, 7): c = (70, 6, 14)
        put(x, 32 + y, c)
for x in range(182):   # the empty slot: dark flesh
    for y in range(8):
        put(x, 42 + y, (30, 6, 10) if y in (0, 7) else (58, 12, 18) if (x + (y // 4) * 4) % 8 else (44, 8, 14))
img.save(os.path.join(HERE, "..", "bossbar_sageki_kyiozaki.png"))

# ---------------------------------------------------------------- spawn eggs (the mod's egg shape)
def egg(name, paint):
    shape = Image.open(os.path.join(HERE, "..", "bogaras_spawn_egg.png")).convert("RGBA"); s = shape.load()
    out = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); q = out.load()
    for x in range(16):
        for y in range(16):
            if s[x, y][3] == 0: continue
            edge = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or s[x + dx, y + dy][3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            q[x, y] = (OUTLINE if edge else paint(x, y)) + (255,)
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    out.save(os.path.join(HERE, "itens", name + "_spawn_egg.png"))

def sageki_egg(x, y):
    if y in (6, 7) and x in (5, 10): return (236, 40, 40)       # red eyes
    if y == 9 and 5 <= x <= 10: return BONE_L if x % 2 else RED_DD   # bared fangs
    if y >= 11 and (x + y) % 4 == 0: return BLACK              # black tentacles coiling round the bottom
    if y <= 3: return BLACK_L
    return RED if (x + y) % 5 else RED_D
egg("sageki_kyiozaki", sageki_egg)

def amalgam_egg(x, y):
    if y % 4 == 0: return RED_D if y < 12 else (116, 16, 26)  # the steps of flesh
    if (x, y) in ((5, 6), (10, 6), (7, 10), (8, 10)): return BONE_L   # teeth of the heads poking out
    if (x, y) in ((6, 6), (9, 6), (7, 9), (8, 9)): return RED_DD
    if (x - y) % 6 == 0 and y < 11: return BONE                # bones through the flesh
    return RED if x % 4 else RED_L
egg("amalgam", amalgam_egg)

# ---------------------------------------------------------------- bloodbone (16x16): bone bricks set in blood
block = Image.new("RGBA", (16, 16)); b = block.load()
for y in range(16):
    for x in range(16):
        row = y // 4
        offset = 4 if row % 2 else 0
        if y % 4 == 3 or (x + offset) % 8 == 7: c = RED_D if (x + y) % 3 else RED_DD   # the blood mortar
        elif y % 4 == 0: c = BONE_L
        elif (x + offset) % 8 == 0: c = BONE_D
        else: c = BONE if (x + offset) % 8 != 3 else BONE_D                         # a joint in each bone
        b[x, y] = c + (255,)
os.makedirs(os.path.join(HERE, "bloco"), exist_ok=True)
block.save(os.path.join(HERE, "bloco", "bloodbone.png"))

# ---------------------------------------------------------------- the Crooked Bestiary doodle
path = os.path.join(HERE, "..", "boss_guide.png")
atlas = Image.open(path).convert("RGBA")
if atlas.size[1] < 384:
    grown = Image.new("RGBA", (384, 384), (0, 0, 0, 0)); grown.paste(atlas, (0, 0)); atlas = grown
d = ImageDraw.Draw(atlas)
ox, oy = 0, 320
d.rectangle([ox, oy, ox + 95, oy + 63], fill=(0, 0, 0, 0))
K, R, Bk, W, Rd = (20, 20, 20, 255), (190, 30, 40, 255), (30, 20, 26, 255), (250, 250, 240, 255), (120, 10, 20, 255)
def L(points, colour, width=2): d.line([(ox + x, oy + y) for x, y in points], fill=colour, width=width)
d.ellipse([ox + 6, oy + 52, ox + 90, oy + 62], fill=Rd, outline=K)                                    # the pool
for k, (tx, ty) in enumerate(((20, 6), (30, 2), (64, 2), (76, 8))):                                    # tentacles fanned out
    L([(46, 26), ((46 + tx) // 2, ty + 10), (tx, ty)], Bk, 3)
d.ellipse([ox + 28, oy + 22, ox + 64, oy + 42], fill=R, outline=K)                                    # the body
L([(34, 40), (30, 54)], K, 3); L([(42, 40), (42, 54)], K, 3); L([(54, 40), (56, 54)], K, 3); L([(60, 38), (64, 54)], K, 3)   # legs
L([(62, 30), (72, 22), (80, 24)], R, 5)                                                               # the long neck
d.polygon([(ox + 78, oy + 18), (ox + 92, oy + 24), (ox + 78, oy + 30)], fill=R, outline=K)            # the head
L([(80, 26), (92, 28)], W, 1)                                                                         # teeth
d.point([(ox + 82, oy + 21)], fill=(255, 220, 40, 255))
L([(28, 30), (14, 36), (8, 34)], R, 3)                                                                # the tail
L([(12, 44), (12, 52)], K, 1); d.ellipse([ox + 9, oy + 38, ox + 15, oy + 44], outline=K)              # the little man
L([(12, 46), (8, 49)], K, 1); L([(12, 46), (16, 43)], K, 1); L([(12, 52), (9, 57)], K, 1); L([(12, 52), (15, 57)], K, 1)
atlas.save(path)
print("ok")
