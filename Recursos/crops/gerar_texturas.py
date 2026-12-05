"""Gera as texturas 16x16 das plantações de repolho, morango e pimenta e da bromélia de abacaxi nesta pasta.

Rode com:  python Recursos/crops/gerar_texturas.py
São vistas de lado (o modelo de plantação as cruza em planos). O resultado é sempre o mesmo, sem aleatoriedade.
"""
import math
import os
from PIL import Image

OUT = os.path.dirname(os.path.abspath(__file__))
T = (0, 0, 0, 0)


def new():
    return Image.new('RGBA', (16, 16), T)


def px(im, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        im.putpixel((int(x), int(y)), c)


def line(im, x0, y0, x1, y1, c0, c1):
    steps = int(max(abs(x1 - x0), abs(y1 - y0)) * 2) + 1
    for i in range(steps + 1):
        t = i / steps
        c = tuple(int(a + (b - a) * t) for a, b in zip(c0, c1))
        px(im, round(x0 + (x1 - x0) * t), round(y0 + (y1 - y0) * t), c)


# --- cabbages: like carrots, a low row of leaves that closes into a round head ---
DARK = (34, 100, 38, 255); MID = (72, 150, 58, 255); LIGHT = (140, 204, 104, 255); PALE = (196, 232, 156, 255)


def leaf(im, cx, base, height, spread):
    """A broad leaf: a small fan of strokes."""
    for dx in range(-spread, spread + 1):
        top = base - height + abs(dx)
        line(im, cx, base, cx + dx, top, DARK, MID if abs(dx) < spread else LIGHT)


for stage in range(4):
    im = new()
    if stage == 0:
        for cx in (4, 11):
            line(im, cx, 15, cx - 1, 13, DARK, MID); line(im, cx, 15, cx + 1, 13, DARK, LIGHT)
    elif stage == 1:
        for cx in (4, 11):
            leaf(im, cx, 15, 4, 2)
    elif stage == 2:
        for cx in (4, 11):
            leaf(im, cx, 15, 6, 3)
        for x in range(6, 10):
            for y in range(12, 16):
                px(im, x, y, MID if (x + y) % 3 else LIGHT)
    else:
        # The head: a pale green ball with veins, cupped by the outer leaves.
        for x in range(16):
            for y in range(16):
                d = math.hypot(x - 7.5, y - 10.5)
                if d < 4.8:
                    c = PALE if d < 2.2 else LIGHT if d < 3.8 else MID
                    if (x == 7 or x == 8) and y > 7 and d > 1: c = (120, 186, 92, 255)   # the central vein
                    px(im, x, y, c)
        for cx, h in ((2, 7), (13, 7)):
            leaf(im, cx, 15, h, 2)
        line(im, 3, 15, 5, 11, DARK, MID); line(im, 12, 15, 10, 11, DARK, MID)
    im.save(os.path.join(OUT, 'cabbages_stage%d.png' % stage))

# --- pineapple bromeliad: a rosette of spiky leaves, a flower, then the fruit in the middle ---
LEAF_D = (44, 96, 52, 255); LEAF = (86, 148, 86, 255); LEAF_L = (150, 196, 120, 255); TIP = (176, 92, 70, 255)


def rosette(im, height, count):
    """Leaves fanning out of the base, the outer ones lower and longer, all ending in a reddish tip."""
    for i in range(count):
        t = i / max(1, count - 1)
        angle = math.radians(-80 + 160 * t)                   # from the left to the right
        length = height * (1.0 - 0.35 * abs(math.sin(angle)))
        x1, y1 = 8 + math.sin(angle) * length * 0.95, 15.5 - math.cos(angle) * length
        line(im, 8 if i % 2 else 7, 15, x1, y1, LEAF_D, LEAF_L if i % 3 else LEAF)
        px(im, round(x1), round(y1), TIP)


for stage, (height, count) in enumerate(((4, 5), (7, 7), (10, 9), (11, 9), (11, 9))):
    im = new()
    rosette(im, height, count)
    if stage == 3:
        # A small pink flower spike with a green bud.
        for y in range(6, 10): px(im, 7, y, (96, 150, 80, 255)); px(im, 8, y, (110, 160, 90, 255))
        for x, y in ((6, 6), (9, 6), (7, 5), (8, 5), (6, 8), (9, 8)): px(im, x, y, (226, 96, 150, 255))
    if stage == 4:
        # The golden fruit with its diamond pattern and a crown of leaves.
        for x in range(5, 11):
            for y in range(4, 11):
                if (x in (5, 10)) and (y in (4, 10)): continue
                c = (236, 192, 64, 255) if (x + y) % 2 else (196, 132, 36, 255)
                if (x + y) % 4 == 0: c = (150, 96, 30, 255)
                px(im, x, y, c)
        for x, y in ((6, 3), (7, 2), (8, 2), (9, 3), (7, 1), (8, 0), (6, 1), (9, 1), (7, 3), (8, 3)): px(im, x, y, (60, 140, 60, 255))
    im.save(os.path.join(OUT, 'pineapple_bromeliad_stage%d.png' % stage))
# --- strawberries: a low bush of three-lobed leaves, white flowers, then red berries hanging under the leaves ---
# (the berry's colours are the strawberry item's)
BERRY, BERRY_D, BERRY_DD, SEED = (222, 40, 50, 255), (170, 22, 36, 255), (110, 12, 24, 255), (245, 220, 100, 255)
PETAL, POLLEN = (244, 242, 232, 255), (240, 204, 70, 255)


def trefoil(im, x, y):
    """A strawberry leaf seen from the side: three small lobes around a dark middle."""
    for dx, dy in ((-1, 0), (1, 0), (-2, -1), (2, -1), (0, -2), (-1, -1), (1, -1)):
        px(im, x + dx, y + dy, LIGHT if dy == -2 or abs(dx) == 2 else MID)
    px(im, x, y - 1, MID); px(im, x, y, DARK)


def flower(im, x, y):
    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)): px(im, x + dx, y + dy, PETAL)
    px(im, x, y, POLLEN)


def berry(im, x, y, size):
    """A berry hanging from (x, y): a green cap, then rows narrowing to the tip, shaded on the right, seeds in a grid."""
    px(im, x - 1, y, DARK); px(im, x, y, MID); px(im, x + 1, y, DARK)
    rows = (3, 3, 1) if size == 2 else (3, 3, 3, 1)
    for i, width in enumerate(rows):
        for dx in range(-(width // 2), width // 2 + 1):
            c = BERRY_D if dx == width // 2 and width > 1 else BERRY
            if i == len(rows) - 1: c = BERRY_DD
            if width > 1 and dx == -1 and i % 2 == 0: c = SEED
            px(im, x + dx, y + 1 + i, c)


for stage in range(4):
    im = new()
    if stage == 0:
        for cx in (4, 11):
            line(im, cx, 15, cx, 13, DARK, MID); trefoil(im, cx, 13)
    elif stage == 1:
        for cx, top in ((3, 12), (8, 10), (13, 12)):
            line(im, cx, 15, cx, top, DARK, MID); trefoil(im, cx, top)
    else:
        for cx, top in ((2, 11), (6, 9), (10, 10), (14, 11)):
            line(im, cx, 15, cx, top, DARK, MID); trefoil(im, cx, top)
        line(im, 8, 15, 8, 12, DARK, MID); trefoil(im, 8, 12)
        if stage == 2:
            flower(im, 4, 12); flower(im, 12, 12); flower(im, 8, 7)
        else:
            berry(im, 4, 11, 2); berry(im, 12, 11, 3); berry(im, 8, 9, 2)
    im.save(os.path.join(OUT, 'strawberries_stage%d.png' % stage))

# --- peppers: an upright plant with paired leaves, white flowers, then long red peppers hanging from its branches ---
# (the pepper's colours are the pepper item's)
PEP, PEP_D, PEP_DD, PEP_L = (210, 20, 16, 255), (150, 8, 8, 255), (95, 4, 4, 255), (255, 140, 120, 255)
STEM = (52, 112, 40, 255)


def pair(im, x, y, length):
    """Two leaves out of the stem at (x, y), rising a little towards their tips."""
    for side in (-1, 1):
        for i in range(1, length + 1):
            px(im, x + side * i, y - (1 if i == length else 0), LIGHT if i == length else MID)
        px(im, x + side, y + 1, DARK)


def pepper(im, x, y, length):
    """A pepper hanging from (x, y): a green cap, a two-pixel body with a light streak, narrowing to a dark tip."""
    px(im, x, y, DARK); px(im, x + 1, y, MID)
    for i in range(1, length + 1):
        if i < length - 1:
            px(im, x, y + i, PEP_L if i == 2 else PEP); px(im, x + 1, y + i, PEP_D)
        else:
            px(im, x, y + i, PEP_D if i == length - 1 else PEP_DD)


for stage, top in enumerate((12, 7, 3, 3)):
    im = new()
    line(im, 7, 15, 7, top, STEM, STEM)
    if stage == 0:
        pair(im, 7, 12, 2)
    else:
        for y in range(13, top - 1, -3):
            pair(im, 7, y, 3 if y > top + 2 else 2)
    if stage >= 2:
        line(im, 7, 9, 11, 5, STEM, STEM); line(im, 7, 11, 3, 8, STEM, STEM)   # the side branches
        px(im, 12, 4, LIGHT); px(im, 2, 7, LIGHT)
    if stage == 2:
        flower(im, 11, 4); flower(im, 3, 7); flower(im, 8, 2)
    if stage == 3:
        pepper(im, 10, 6, 5); pepper(im, 3, 9, 5); pepper(im, 8, 12, 3)
    im.save(os.path.join(OUT, 'peppers_stage%d.png' % stage))
print('texturas geradas em', OUT)
