"""Monster Update III: gera as texturas 16x16 dos ovos geradores, dos itens (pele de Arkarnis, chiclete, banana,
fragmento de asa) e dos blocos da bananeira (tronco, folhas, muda e os quatro estágios do cacho) em Recursos/monster3/itens.

Rode com:  python Recursos/monster3/gerar_itens.py
Os ovos usam o mesmo formato dos ovos do mod (copiado de Recursos/bogaras_spawn_egg.png). Sem aleatoriedade.
"""
import math, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, 'itens')
os.makedirs(OUT, exist_ok=True)
T = (0, 0, 0, 0)


def new(): return Image.new('RGBA', (16, 16), T)
def px(im, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16: im.putpixel((int(x), int(y)), c if len(c) == 4 else c + (255,))
def rect(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1): px(im, x, y, c)
def h(x, y, s=0):
    n = (x * 374761393 + y * 668265263 + s * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0
def save(im, name): im.save(os.path.join(OUT, name + '.png'))


# --- spawn eggs: the mod's egg outline, the creature's colours and spots ---
shape = Image.open(os.path.join(HERE, '..', 'bogaras_spawn_egg.png')).convert('RGBA')
mask = [[shape.getpixel((x, y))[3] > 0 for x in range(16)] for y in range(16)]
def edge(x, y): return any(not (0 <= x + dx < 16 and 0 <= y + dy < 16 and mask[y + dy][x + dx]) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))

def egg(name, base, dark, spots, spot_shape=lambda x, y: h(x, y, 3) > 0.8):
    im = new()
    for y in range(16):
        for x in range(16):
            if not mask[y][x]: continue
            if edge(x, y): px(im, x, y, dark); continue
            k = 1.08 - 0.22 * (y / 15) - 0.1 * (x / 15)
            c = tuple(max(0, min(255, int(v * k))) for v in base)
            if spot_shape(x, y): c = spots[int(h(x, y, 4) * len(spots)) % len(spots)]
            px(im, x, y, c)
    for x, y in ((5, 3), (4, 4), (5, 4)):   # glossy highlight
        if mask[y][x] and not edge(x, y): px(im, x, y, (235, 235, 235))
    save(im, name + '_spawn_egg')

egg('arkarnis', (28, 26, 34), (8, 8, 12), [(226, 214, 188), (170, 30, 30)], lambda x, y: (x + y) % 5 == 0 and y % 3 == 1)
egg('arvoris', (46, 104, 44), (20, 52, 22), [(110, 80, 46), (150, 184, 80), (88, 150, 62)], lambda x, y: h(x, y, 5) > 0.8)
egg('mm', (214, 30, 30), (110, 10, 10), [(250, 250, 250)], lambda x, y: y == 8 and 6 <= x <= 10 or y in (9, 10) and x in (6, 8, 10))
egg('bananosaurus', (236, 200, 50), (130, 96, 20), [(112, 72, 28), (90, 150, 50)], lambda x, y: h(x, y, 6) > 0.78)
egg('terrashark', (120, 168, 196), (44, 80, 104), [(232, 240, 244), (58, 98, 128)], lambda x, y: y > 9 and h(x, y, 7) > 0.35 or h(x, y, 8) > 0.9)
egg('flighter', (122, 66, 64), (60, 30, 32), [(70, 38, 48), (200, 60, 50)], lambda x, y: h(x, y, 9) > 0.8)

# --- items ---
im = new()   # arkarnis hide: a ragged black pelt with a bone stud
for y in range(3, 14):
    for x in range(2, 14):
        if (x in (2, 13) or y in (3, 13)) and h(x, y, 10) > 0.55: continue
        v = 20 + int(30 * h(x, y // 2, 11))
        px(im, x, y, (v, v - 4, v + 10))
for x, y in ((6, 6), (9, 9), (7, 11)): px(im, x, y, (214, 204, 180))
for x, y in ((4, 5), (11, 7)): px(im, x, y, (150, 30, 30))
save(im, 'arkarnis_hide')

im = new()   # chewing gum: a pink bubble with a wrapped stick under it
for y in range(16):
    for x in range(16):
        d = math.hypot(x - 8, y - 6.5)
        if d < 5: px(im, x, y, (246, 140, 190) if d < 4 else (214, 96, 150))
for x, y in ((6, 4), (7, 4), (6, 5)): px(im, x, y, (255, 214, 236))
rect(im, 4, 11, 12, 13, (236, 236, 236)); rect(im, 5, 12, 11, 12, (246, 140, 190)); rect(im, 4, 13, 12, 13, (190, 190, 200))
save(im, 'chewing_gum')

im = new()   # banana: a plump curved yellow fruit with a brown stem and tip, outlined
body = set()
for i in range(13):
    t = i / 12
    cx, cy = 2 + i, 12.5 - 8 * math.sin(t * math.pi * 0.85) * 0.85
    for dy in range(-1, 2 if 3 < i < 10 else 1):
        body.add((round(cx), round(cy + dy)))
for x, y in body:
    up = (x, y - 1) not in body
    px(im, x, y, (255, 238, 130) if up else (246, 212, 60))
for x, y in body:
    for dx, dy in ((0, 1), (1, 0), (-1, 0)):
        if (x + dx, y + dy) not in body and 0 <= x + dx < 16 and 0 <= y + dy < 16 and im.getpixel((x + dx, y + dy))[3] == 0:
            px(im, x + dx, y + dy, (170, 120, 30))
rect(im, 1, 11, 2, 13, (110, 80, 36)); px(im, 15, 4, (70, 52, 26)); px(im, 14, 4, (70, 52, 26))
for x, y in ((6, 9), (9, 7)): px(im, x, y, (160, 116, 40))
save(im, 'banana')

im = new()   # wing fragment: a torn piece of leathery membrane with a finger bone
for y in range(2, 15):
    for x in range(3, 14):
        if x - 3 > (y - 2) * 1.0 + 4 or (h(x, y, 12) > 0.85 and (x in (3, 13) or y in (2, 14))): continue
        px(im, x, y, (112, 62, 66) if (x + y) % 3 else (96, 52, 58))
for i in range(11): px(im, 4 + i * 0.8, 3 + i, (196, 150, 128))
save(im, 'flighter_wing_fragment')

# --- banana tree blocks ---
im = new()   # stem side: fibrous green-brown sheaths
for y in range(16):
    for x in range(16):
        v = 0.85 + 0.15 * h(x, y // 3, 13)
        base = (96, 120, 52) if (x // 4) % 2 == 0 else (110, 98, 52)
        if x % 4 == 0: base = (70, 80, 40)
        px(im, x, y, tuple(int(c * v) for c in base))
save(im, 'banana_stem')
im = new()   # stem top: concentric rings
for y in range(16):
    for x in range(16):
        d = math.hypot(x - 7.5, y - 7.5)
        c = (104, 128, 60) if int(d) % 3 else (150, 170, 90)
        if d > 7: c = (80, 96, 44)
        px(im, x, y, c)
save(im, 'banana_stem_top')
im = new()   # leaves: broad banana leaf panels with midribs and tears
for y in range(16):
    for x in range(16):
        if h(x, y, 14) > 0.93: continue   # torn gaps, like real banana leaves
        c = (52, 140, 46) if (x + y // 2) % 5 else (74, 164, 60)
        if x in (3, 11): c = (150, 196, 100)   # the midribs
        px(im, x, y, tuple(int(v * (0.9 + 0.12 * h(x // 2, y, 15))) for v in c))
save(im, 'banana_leaves')
im = new()   # sapling: a short green stem with two unfurling leaves
rect(im, 7, 9, 8, 15, (96, 120, 52))
for i in range(6):
    px(im, 7 - i, 9 - i * 0.6, (60, 150, 50)); px(im, 6 - i, 9 - i * 0.6, (80, 170, 60))
    px(im, 8 + i, 7 - i * 0.8, (60, 150, 50)); px(im, 9 + i, 7 - i * 0.8, (80, 170, 60))
save(im, 'banana_sapling')
for stage in range(4):   # bunch: from a green bud of tiny fingers to a ripe yellow bunch, all curving upwards
    im = new()
    rect(im, 7, 0, 8, 15, (96, 120, 52))   # the stalk it hangs from, running through the bunch
    colour = [(96, 150, 56), (110, 160, 60), (190, 196, 64), (244, 210, 60)][stage]
    shade = tuple(int(c * 0.78) for c in colour)
    hands = 1 + stage   # rows ("hands") of fingers, more as it grows
    for r in range(hands):
        y0 = 2 + r * 3
        reach = 2 + min(r, 2) + (1 if stage == 3 else 0)
        for side in (-1, 1):
            for k in range(1, reach + 1):
                x = 7 + side * k if side < 0 else 8 + side * k
                if not 0 <= x < 16: continue
                for yy in range(y0, y0 + 3): px(im, x, yy, colour if (x + yy) % 2 else shade)
                px(im, x, y0 - 1, shade)   # tips curl up
    tip = 2 + hands * 3
    rect(im, 6, tip, 9, tip + 2, (120, 40, 70)); rect(im, 7, tip + 3, 8, min(15, tip + 4), (150, 50, 90))   # the purple flower bud
    save(im, 'banana_bunch_stage%d' % stage)
print('itens gerados em', OUT)
