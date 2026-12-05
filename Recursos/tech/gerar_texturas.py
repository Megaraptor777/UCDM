"""Gera as texturas 16x16 da Tech Update (blocos e itens) nesta pasta.

Rode com:  python Recursos/tech/gerar_texturas.py
O build copia os PNGs gerados para assets/ucdm/textures/{block,item}. O resultado é sempre o mesmo (sem aleatoriedade).
"""
import math
import os
from PIL import Image

OUT = os.path.dirname(os.path.abspath(__file__))
T = (0, 0, 0, 0)

STEEL = (150, 158, 166, 255); STEEL_L = (192, 199, 206, 255); STEEL_D = (100, 108, 116, 255); STEEL_O = (58, 64, 70, 255)
BLUE = (34, 140, 204, 255); CYAN = (96, 232, 255, 255); CYAN_D = (30, 120, 160, 255)
WHITE = (232, 235, 238, 255); WHITE_D = (196, 202, 208, 255); WHITE_O = (140, 148, 156, 255)
BLACK = (24, 26, 30, 255); GRAY = (70, 76, 84, 255)


def new(color=T):
    return Image.new('RGBA', (16, 16), color)


def rect(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            im.putpixel((x, y), c)


def frame(im, base, light, dark, outline):
    """A bevelled metal plate."""
    rect(im, 0, 0, 15, 15, base)
    rect(im, 0, 0, 15, 0, outline); rect(im, 0, 15, 15, 15, outline); rect(im, 0, 0, 0, 15, outline); rect(im, 15, 0, 15, 15, outline)
    rect(im, 1, 1, 14, 1, light); rect(im, 1, 1, 1, 14, light)
    rect(im, 1, 14, 14, 14, dark); rect(im, 14, 1, 14, 14, dark)


def rivets(im, c):
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        im.putpixel((x, y), c)


def save(im, name):
    im.save(os.path.join(OUT, name + '.png'))


# --- shared machine casing ---
def machine_side(stripe):
    im = new(); frame(im, STEEL, STEEL_L, STEEL_D, STEEL_O); rivets(im, STEEL_D)
    for y in (5, 7, 9):
        rect(im, 4, y, 11, y, STEEL_D)
        rect(im, 4, y + 1, 11, y + 1, STEEL_L)
    rect(im, 1, 12, 14, 12, stripe)
    return im


def machine_top(accent):
    im = new(); frame(im, STEEL, STEEL_L, STEEL_D, STEEL_O); rivets(im, STEEL_D)
    rect(im, 4, 4, 11, 11, STEEL_O)
    for y in range(5, 11, 2):
        rect(im, 5, y, 10, y, GRAY)
    rect(im, 4, 4, 11, 4, accent)
    return im


def machine_bottom():
    im = new(); frame(im, STEEL_D, STEEL, STEEL_O, STEEL_O)
    return im


save(machine_bottom(), 'machine_bottom')

# --- tier 1: combustion generator ---
save(machine_side(BLUE), 'combustion_generator_side')
save(machine_top(BLUE), 'combustion_generator_top')
for lit in (False, True):
    im = new(); frame(im, STEEL, STEEL_L, STEEL_D, STEEL_O); rivets(im, STEEL_D)
    rect(im, 3, 6, 12, 13, STEEL_O)
    for y in range(7, 13):
        for x in range(4, 12):
            if lit:
                heat = (y - 7) / 5
                c = (255, int(220 - 120 * heat + (x % 3) * 10), int(80 - 60 * heat), 255) if (x + y) % 4 else (255, 240, 150, 255)
            else:
                c = (36, 32, 30, 255)
            im.putpixel((x, y), c)
    for x in (5, 8, 11):
        rect(im, x, 7, x, 12, GRAY)                      # grate bars
    rect(im, 4, 3, 11, 4, STEEL_O)
    rect(im, 5, 3, 5 + (5 if lit else 1), 3, (120, 220, 90, 255) if lit else (150, 60, 50, 255))   # gauge
    save(im, 'combustion_generator_front' + ('_on' if lit else ''))

# --- tier 2: geothermal generator ---
COPPER = (196, 108, 66, 255); COPPER_L = (226, 146, 98, 255); COPPER_D = (132, 70, 44, 255)
save(machine_side(COPPER), 'geothermal_generator_side')
im = machine_top(COPPER)
for x in range(4, 12, 2):
    rect(im, x, 4, x, 11, COPPER_D)                       # heat-sink fins
save(im, 'geothermal_generator_top')
for lit in (False, True):
    im = new(); frame(im, COPPER, COPPER_L, COPPER_D, (84, 44, 28, 255)); rivets(im, COPPER_D)
    for x in (4, 7, 10):
        rect(im, x, 3, x + 1, 12, (40, 24, 18, 255))
        if lit:
            for y in range(3, 13):
                glow = (255, max(60, 200 - (12 - y) * 14), 30, 255) if (y + x) % 3 else (255, 230, 120, 255)
                im.putpixel((x, y), glow); im.putpixel((x + 1, y), (230, 90, 20, 255) if y % 2 else glow)
    rect(im, 2, 13, 13, 13, (84, 44, 28, 255))
    save(im, 'geothermal_generator_front' + ('_on' if lit else ''))

# --- tier 3: fusion generator ---
VOID = (44, 34, 64, 255); VOID_L = (82, 64, 118, 255); VOID_D = (26, 20, 40, 255); VIOLET = (170, 92, 255, 255)
im = new(); frame(im, VOID, VOID_L, VOID_D, (14, 10, 22, 255)); rivets(im, VIOLET)
rect(im, 1, 7, 14, 8, VIOLET); rect(im, 3, 7, 12, 8, (210, 160, 255, 255))
save(im, 'fusion_generator_side')
im = new(); frame(im, VOID, VOID_L, VOID_D, (14, 10, 22, 255)); rivets(im, VIOLET)
for x in range(16):
    for y in range(16):
        d = math.hypot(x - 7.5, y - 7.5)
        if 3.0 <= d < 4.2: im.putpixel((x, y), VIOLET)
        elif d < 3.0: im.putpixel((x, y), VOID_D)
save(im, 'fusion_generator_top')
for lit in (False, True):
    im = new(); frame(im, VOID, VOID_L, VOID_D, (14, 10, 22, 255)); rivets(im, VIOLET)
    for x in range(16):
        for y in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if 4.4 <= d < 5.6: im.putpixel((x, y), (120, 128, 140, 255) if (x + y) % 2 else (90, 96, 106, 255))   # containment ring
            elif d < 4.4:
                if lit:
                    t = d / 4.4
                    im.putpixel((x, y), (int(230 - 120 * t), int(250 - 150 * t), 255, 255))
                else:
                    im.putpixel((x, y), (30, 26, 44, 255) if d > 1.5 else (60, 50, 90, 255))
    save(im, 'fusion_generator_front' + ('_on' if lit else ''))

# --- battery ---
for level in range(5):
    im = new(); frame(im, STEEL, STEEL_L, STEEL_D, STEEL_O)
    rect(im, 5, 2, 10, 13, STEEL_O)
    rect(im, 6, 3, 9, 12, (28, 40, 46, 255))
    for cell in range(4):
        y0 = 10 - cell * 2 - (cell * 0)   # bottom cell first
        top = 12 - cell * 2 - 1
        color = (90, 230, 120, 255) if cell < level else (40, 60, 66, 255)
        rect(im, 6, top, 9, top + 1, color)
        if cell < level: rect(im, 6, top, 6, top + 1, (170, 255, 190, 255))
    rect(im, 2, 4, 3, 5, BLUE); rect(im, 12, 4, 13, 5, BLUE)
    rect(im, 2, 10, 3, 11, STEEL_D); rect(im, 12, 10, 13, 11, STEEL_D)
    save(im, 'battery_side_%d' % level)
im = new(); frame(im, STEEL, STEEL_L, STEEL_D, STEEL_O); rivets(im, STEEL_D)
rect(im, 3, 6, 6, 9, (180, 40, 40, 255)); rect(im, 4, 7, 5, 8, (240, 90, 80, 255))      # + terminal
rect(im, 9, 6, 12, 9, BLACK); rect(im, 10, 7, 11, 8, GRAY)                            # - terminal
rect(im, 4, 3, 5, 3, (240, 240, 240, 255)); rect(im, 4, 2, 4, 4, (240, 240, 240, 255)) # "+"
rect(im, 10, 3, 11, 3, (240, 240, 240, 255))                                          # "-"
save(im, 'battery_top')

# --- UCDM computer ---
def casing():
    im = new(); frame(im, WHITE, (250, 251, 252, 255), WHITE_D, WHITE_O)
    return im


im = casing()
for y in (4, 7, 10):
    rect(im, 3, y, 12, y, WHITE_D)
rect(im, 1, 13, 14, 13, BLUE)
save(im, 'ucdm_computer_side')
im = casing()
for x in range(4, 12, 2):
    rect(im, x, 4, x, 11, WHITE_D)
save(im, 'ucdm_computer_top')
for on in (False, True):
    im = casing()
    rect(im, 2, 2, 13, 10, (60, 66, 74, 255))
    rect(im, 3, 3, 12, 9, (10, 14, 20, 255))
    if on:
        rect(im, 3, 3, 12, 9, (10, 36, 58, 255))
        rect(im, 4, 4, 6, 6, CYAN)                                 # Foundation badge
        im.putpixel((5, 5), (10, 36, 58, 255))
        rect(im, 8, 4, 11, 4, CYAN); rect(im, 8, 6, 10, 6, CYAN_D)
        rect(im, 4, 8, 9, 8, CYAN_D); rect(im, 11, 8, 11, 8, (120, 255, 150, 255))
    else:
        im.putpixel((11, 4), (40, 46, 54, 255))                    # dark glass glare
    rect(im, 3, 12, 9, 12, WHITE_D)
    rect(im, 11, 12, 12, 12, (90, 230, 120, 255) if on else (200, 70, 60, 255))   # power LED
    save(im, 'ucdm_computer_front' + ('_on' if on else ''))

# --- crusher (Update I): hazard-striped casing, toothed rollers on top, a window onto the jaws at the front ---
HAZARD = (232, 184, 40, 255); HAZARD_D = (40, 36, 30, 255)
im = machine_side(HAZARD)
for x in range(1, 15):
    if x % 4 in (0, 1): im.putpixel((x, 12), HAZARD_D)          # black-and-yellow stripe
save(im, 'crusher_side')
im = new(); frame(im, STEEL, STEEL_L, STEEL_D, STEEL_O); rivets(im, STEEL_D)
rect(im, 3, 3, 12, 12, BLACK)                                    # the grinding mouth
for x in range(3, 13):
    for y in (4, 5, 10, 11):
        roller = (y < 8 and (x + y) % 3 != 0) or (y > 8 and (x + y) % 3 != 1)
        im.putpixel((x, y), (120, 126, 134, 255) if roller else GRAY)   # two toothed rollers
for x in range(3, 13):
    im.putpixel((x, 6 if x % 2 else 7), (150, 156, 164, 255))       # teeth meeting in the middle
    im.putpixel((x, 9 if x % 2 == 0 else 8), (150, 156, 164, 255))
rect(im, 3, 3, 12, 3, HAZARD)
save(im, 'crusher_top')
for lit in (False, True):
    im = new(); frame(im, STEEL, STEEL_L, STEEL_D, STEEL_O); rivets(im, STEEL_D)
    rect(im, 3, 4, 12, 11, STEEL_O)                              # window frame
    rect(im, 4, 5, 11, 10, (30, 34, 40, 255))
    for x in range(4, 12):                                       # jaw teeth, top and bottom; shifted when running
        shift = 1 if lit else 0
        if (x + shift) % 2 == 0: im.putpixel((x, 5), (150, 156, 164, 255)); im.putpixel((x, 10), (150, 156, 164, 255))
        else: im.putpixel((x, 6), (110, 116, 124, 255)); im.putpixel((x, 9), (110, 116, 124, 255))
    if lit:
        for x, y in ((5, 7), (7, 8), (9, 7), (10, 8), (6, 8)): im.putpixel((x, y), (190, 170, 130, 255))   # grit
    rect(im, 3, 13, 6, 13, HAZARD_D)
    for x in range(3, 7):
        if x % 2: im.putpixel((x, 13), HAZARD)
    rect(im, 11, 13, 12, 13, (255, 150, 40, 255) if lit else (90, 60, 40, 255))   # running light
    save(im, 'crusher_front' + ('_on' if lit else ''))

# --- items ---
im = new()
rect(im, 2, 5, 13, 12, (44, 46, 52, 255)); rect(im, 2, 5, 13, 5, (84, 88, 96, 255))
rect(im, 1, 6, 1, 11, (30, 32, 36, 255)); rect(im, 14, 6, 14, 11, (30, 32, 36, 255)); rect(im, 2, 13, 13, 13, (30, 32, 36, 255))
rect(im, 4, 3, 7, 4, (60, 62, 70, 255)); rect(im, 11, 4, 12, 4, (240, 240, 230, 255))   # viewfinder bump, flash
rect(im, 2, 7, 13, 7, (150, 110, 60, 255))                                               # leather band
for x in range(16):
    for y in range(16):
        d = math.hypot(x - 8, y - 9)
        if d < 3.6:
            im.putpixel((x, y), (150, 156, 164, 255) if d >= 2.6 else (24, 40, 70, 255) if d >= 1.2 else (70, 110, 170, 255))
im.putpixel((7, 8), (200, 230, 255, 255))
save(im, 'camera')

im = new()
rect(im, 2, 1, 13, 14, (246, 244, 236, 255)); rect(im, 2, 14, 13, 14, (214, 210, 198, 255)); rect(im, 13, 1, 13, 14, (214, 210, 198, 255))
rect(im, 3, 2, 12, 10, (126, 178, 217, 255)); rect(im, 3, 8, 12, 10, (110, 139, 79, 255))
rect(im, 3, 2, 12, 3, (160, 200, 230, 255))
rect(im, 6, 6, 9, 8, (40, 36, 40, 255)); rect(im, 5, 7, 5, 9, (40, 36, 40, 255)); rect(im, 10, 7, 10, 9, (40, 36, 40, 255)); im.putpixel((8, 6), (230, 60, 60, 255))
rect(im, 4, 12, 9, 12, (190, 186, 176, 255))
save(im, 'photograph')

im = new()
rect(im, 3, 2, 12, 14, (52, 58, 66, 255)); rect(im, 3, 2, 12, 2, (92, 100, 110, 255)); rect(im, 3, 14, 12, 14, (34, 38, 44, 255))
rect(im, 2, 3, 2, 13, (34, 38, 44, 255)); rect(im, 13, 3, 13, 13, (34, 38, 44, 255))
rect(im, 11, 0, 11, 1, (150, 156, 164, 255)); im.putpixel((11, 0), (255, 90, 80, 255))   # antenna
rect(im, 4, 3, 11, 8, (12, 40, 60, 255))
rect(im, 5, 4, 7, 4, CYAN); rect(im, 5, 6, 10, 6, CYAN_D); rect(im, 9, 4, 10, 4, (120, 255, 150, 255)); rect(im, 5, 7, 8, 7, CYAN_D)
rect(im, 5, 10, 6, 11, BLUE); rect(im, 9, 10, 10, 11, (200, 70, 60, 255)); rect(im, 7, 12, 8, 12, (150, 156, 164, 255))
save(im, 'ucdm_terminal')
print('texturas geradas em', OUT)


# --- cables: a thick line along each face with a cross-shaped stripe, a dot in the middle (the core and cable ends) ---
def cable(base, light, dark, stripe, stripe_light):
    im = new(base)
    for i in range(16):
        im.putpixel((i, 5), light); im.putpixel((5, i), light)
        im.putpixel((i, 10), dark); im.putpixel((10, i), dark)
    for i in list(range(0, 5)) + list(range(11, 16)):
        for j in (7, 8):
            im.putpixel((i, j), stripe if j == 8 else stripe_light)   # along the arms that run sideways
            im.putpixel((j, i), stripe if j == 8 else stripe_light)   # and those that run up and down
    rect(im, 7, 7, 8, 8, stripe); im.putpixel((7, 7), stripe_light)
    return im


save(cable((44, 44, 50, 255), (72, 72, 80, 255), (24, 24, 28, 255), COPPER, COPPER_L), 'energy_cable')
save(cable(STEEL, STEEL_L, STEEL_D, (52, 70, 84, 255), (120, 170, 196, 255)), 'item_cable')
# The flange of a pulling arm: orange and black, like a warning sign.
im = new((232, 140, 36, 255))
for x in range(16):
    for y in range(16):
        if (x + y) % 6 < 2: im.putpixel((x, y), (40, 36, 30, 255))
for i in range(16):
    for x, y in ((i, 4), (i, 11), (4, i), (11, i)): im.putpixel((x, y), (150, 84, 20, 255))
save(im, 'item_cable_extract')
# The energy cable's flange: yellow and black.
im = new((236, 196, 40, 255))
for x in range(16):
    for y in range(16):
        if (x + y) % 6 < 2: im.putpixel((x, y), (40, 36, 30, 255))
for i in range(16):
    for x, y in ((i, 4), (i, 11), (4, i), (11, i)): im.putpixel((x, y), (160, 120, 18, 255))
save(im, 'energy_cable_extract')

# --- the wrench: a thick steel handle from the bottom left, an open jaw at the top right, outlined all round ---
def wrench():
    inside = set()
    for x in range(16):
        for y in range(16):
            u, v = (x + y - 15) / math.sqrt(2), (x - y) / math.sqrt(2)   # u across the handle, v along it
            handle = abs(u) <= 1.5 and -9 <= v <= 3
            head = math.hypot(x - 11, y - 4) <= 4.4
            jaw = abs(u) <= 1.3 and v >= 5.2   # the slot that opens toward the top right corner
            if (handle or head) and not jaw: inside.add((x, y))
    im = new()
    for x, y in inside:
        edge = any((x + dx, y + dy) not in inside for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        shade = STEEL_L if x + y < 14 else STEEL if x + y < 17 else STEEL_D
        im.putpixel((x, y), STEEL_O if edge else shade)
    return im


save(wrench(), 'wrench')
