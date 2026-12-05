"""Ore Update V textures: lightning, uranium, californium, the nuclear combiner and the nuclear generator.

Californium is made like the other netherite-based metals (the seven-tone polished-metal palette of
Recursos/brilho_metal.py), in a pale yellow with a golden shine on every piece (gold light on the lit edges, golden
highlights and a golden glint across the metal) and golden handles.
Lightning is a pale electric blue (the shard from the amethyst shard, the ingot from netherite's), uranium a saturated,
fluorescent lime green (its ores are Minecraft's iron ores with lime flecks, its ingot and raw metal from iron's).
The two machines are drawn pixel by pixel, like the crusher and the compressor.

Usage: python Recursos/update5/gerar_texturas.py <minecraft resources jar>
(the jar is build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar after a Gradle build).
Writes into item/, block/ and armor/ next to this script; the build copies them into the mod. Always the same result.
"""
import colorsys
import io
import os
import sys
import zipfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.dirname(HERE))
from brilho_metal import palette, repaint
jar = zipfile.ZipFile(sys.argv[1])

CALIFORNIUM = palette(0.14, saturation=0.45, value=1.25)
LIGHTNING = palette(0.53, saturation=0.85, value=1.05)
URANIUM = palette(0.25, drift=0.5, saturation=1.2, value=1.1)
GOLD = [(0, (60, 34, 4)), (0.45, (196, 140, 26)), (0.8, (250, 212, 80)), (1, (255, 246, 190))]


def vanilla(path):
    return Image.open(io.BytesIO(jar.read('assets/minecraft/textures/' + path + '.png'))).convert('RGBA')


def save(im, folder, name):
    os.makedirs(os.path.join(HERE, folder), exist_ok=True)
    im.save(os.path.join(HERE, folder, name + '.png'))


def pixels(im):
    for y in range(im.height):
        for x in range(im.width):
            yield x, y, im.getpixel((x, y))


def gradient(stops, t):
    t = max(0.0, min(1.0, t))
    for (t0, c0), (t1, c1) in zip(stops, stops[1:]):
        if t <= t1:
            f = (t - t0) / (t1 - t0) if t1 > t0 else 0
            return tuple(round(a + (b - a) * f) for a, b in zip(c0, c1))
    return stops[-1][1]


def luminance(r, g, b):
    return (0.299 * r + 0.587 * g + 0.114 * b) / 255


def hsv(r, g, b):
    return colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)


def is_stick(r, g, b):
    h, s, v = hsv(r, g, b)
    return 0.04 <= h <= 0.17 and s >= 0.3


def outline(im, colour, metal=lambda x, y: True):
    """Every metal pixel on the edge of the item (next to nothing) turns ``colour``: californium's glowing white rim."""
    out = im.copy()
    w, h = im.size
    for x, y, (r, g, b, a) in pixels(im):
        if not a or not metal(x, y): continue
        if any(not (0 <= x + dx < w and 0 <= y + dy < h) or im.getpixel((x + dx, y + dy))[3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            out.putpixel((x, y), (*colour, a))
    return out


def golden(im, metal=lambda x, y: True, edges=True, block=False):
    """Californium's golden shine: its two lightest tones turn gold, the edges facing the light (top and left) catch a
    golden rim, and a band of gold crosses the metal diagonally (on a block, a soft golden wash from the top-left corner)."""
    out = im.copy()
    w, h = im.size
    cells = [(x, y) for x, y, (r, g, b, a) in pixels(im) if a and metal(x, y)]
    if not cells: return out
    inside = set(cells)
    centre = round(sum(x - y for x, y in cells) / len(cells))
    LIGHT_GOLD, GOLD_WHITE, RIM = (255, 226, 110), (255, 246, 196), (255, 208, 64)
    def mix(c, t, k): return tuple(round(c[i] + (t[i] - c[i]) * k) for i in range(3))
    for x, y in cells:
        r, g, b, a = im.getpixel((x, y))
        c = (r, g, b)
        if c == CALIFORNIUM[6]: c = GOLD_WHITE
        elif c == CALIFORNIUM[5]: c = LIGHT_GOLD
        if edges and ((x - 1, y) not in inside or (x, y - 1) not in inside) and (x + 1, y) in inside and (x, y + 1) in inside: c = mix(c, RIM, 0.7)
        if block: c = mix(c, LIGHT_GOLD, max(0.0, 1 - (x + y) / (w + h - 2) * 1.6) * 0.45)
        elif (x - y) - centre in (0, 1): c = mix(c, LIGHT_GOLD if (x - y) - centre else GOLD_WHITE, 0.55)
        out.putpixel((x, y), (*c, a))
    return out


def californium_tool(name):
    netherite, diamond = vanilla('item/netherite_' + name), vanilla('item/diamond_' + name)
    handle = {(x, y) for x, y, (r, g, b, a) in pixels(diamond) if a and is_stick(r, g, b)}
    metal = lambda x, y: (x, y) not in handle
    out = golden(repaint(netherite, CALIFORNIUM, metal=metal), metal)
    for x, y, (r, g, b, a) in pixels(diamond):
        if (x, y) in handle: out.putpixel((x, y), (*gradient(GOLD, luminance(r, g, b) * 1.6), a))   # golden handle
    return out


for name in ('sword', 'shovel', 'pickaxe', 'axe', 'hoe'):
    save(californium_tool(name), 'item', 'californium_' + name)
for name in ('helmet', 'chestplate', 'leggings', 'boots'):
    save(golden(repaint(vanilla('item/netherite_' + name), CALIFORNIUM)), 'item', 'californium_' + name)
save(golden(repaint(vanilla('item/netherite_ingot'), CALIFORNIUM)), 'item', 'californium_ingot')
save(golden(repaint(vanilla('block/netherite_block'), CALIFORNIUM, lift=0.05), edges=False, block=True), 'block', 'californium_block')
save(golden(repaint(vanilla('models/armor/netherite_layer_1'), CALIFORNIUM), edges=False, block=True), 'armor', 'californium_layer_1')
save(golden(repaint(vanilla('models/armor/netherite_layer_2'), CALIFORNIUM), edges=False, block=True), 'armor', 'californium_layer_2')

# lightning: pale electric blue
save(repaint(vanilla('item/amethyst_shard'), LIGHTNING), 'item', 'lightning_shard')   # no white outline (0.23.1)
save(repaint(vanilla('item/netherite_ingot'), LIGHTNING), 'item', 'lightning_ingot')
save(repaint(vanilla('item/glowstone_dust'), LIGHTNING), 'item', 'lightning_dust')

# uranium: fluorescent lime
save(repaint(vanilla('item/raw_iron'), URANIUM), 'item', 'raw_uranium')
save(repaint(vanilla('item/iron_ingot'), URANIUM), 'item', 'uranium_ingot')
save(repaint(vanilla('item/glowstone_dust'), URANIUM), 'item', 'uranium_dust')
save(repaint(vanilla('block/iron_block'), URANIUM, lift=0.1), 'block', 'uranium_block')
VEIN = [(0, (40, 90, 0)), (0.4, (150, 236, 20)), (0.75, (206, 255, 60)), (1, (246, 255, 190))]
for source, name in (('block/iron_ore', 'uranium_ore'), ('block/deepslate_iron_ore', 'deepslate_uranium_ore')):
    ore = vanilla(source)
    for x, y, (r, g, b, a) in pixels(ore):
        if hsv(r, g, b)[1] >= 0.15:
            ore.putpixel((x, y), (*gradient(VEIN, luminance(r, g, b) * 1.6), a))
    save(ore, 'block', name)

# --- the machines ---
T = (0, 0, 0, 0)
STEEL = (122, 130, 140); STEEL_L = (170, 178, 188); STEEL_D = (80, 88, 98); STEEL_O = (40, 44, 50); DARK = (24, 26, 30); GREY = (70, 76, 84)
LIME, LIME_D, YELLOW, YELLOW_D = (170, 255, 40), (60, 140, 10), (255, 236, 90), (170, 130, 20)


def new():
    return Image.new('RGBA', (16, 16), T)


def rect(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            im.putpixel((x, y), c + (255,))


def frame(im):
    rect(im, 0, 0, 15, 15, STEEL)
    rect(im, 0, 0, 15, 0, STEEL_O); rect(im, 0, 15, 15, 15, STEEL_O); rect(im, 0, 0, 0, 15, STEEL_O); rect(im, 15, 0, 15, 15, STEEL_O)
    rect(im, 1, 1, 14, 1, STEEL_L); rect(im, 1, 1, 1, 14, STEEL_L)
    rect(im, 1, 14, 14, 14, STEEL_D); rect(im, 14, 1, 14, 14, STEEL_D)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)): im.putpixel((x, y), STEEL_D + (255,))


def trefoil(im, cx, cy, c, background):
    """The radiation sign: three blades around a dot, on a round plate."""
    for x in range(16):
        for y in range(16):
            dx, dy = x - cx + 0.5, y - cy + 0.5
            d = (dx * dx + dy * dy) ** 0.5
            if d > 4.2: continue
            im.putpixel((x, y), background + (255,))
            import math
            angle = (math.degrees(math.atan2(dy, dx)) + 360) % 360
            if d < 1.0 or (1.6 < d <= 3.8 and int((angle + 30) // 60) % 2 == 0): im.putpixel((x, y), c + (255,))


def hazard_band(im, y, c, dark):
    for x in range(1, 15): im.putpixel((x, y), (c if x % 4 in (0, 1) else dark) + (255,))


# nuclear generator: a shielded reactor with the radiation sign, its core window glowing lime when it runs
im = new(); frame(im); trefoil(im, 8, 7, LIME_D, YELLOW); hazard_band(im, 12, YELLOW, DARK); save(im, 'block', 'nuclear_generator_side')
im = new(); frame(im); rect(im, 4, 4, 11, 11, DARK)
for x, y in ((5, 5), (8, 5), (5, 8), (8, 8)): rect(im, x, y, x + 2, y + 2, GREY)   # four fuel rods seen from above
save(im, 'block', 'nuclear_generator_top')
for lit in (False, True):
    im = new(); frame(im); rect(im, 3, 3, 12, 11, STEEL_O); rect(im, 4, 4, 11, 10, DARK)
    for x in range(5, 11, 2): rect(im, x, 5, x, 9, LIME if lit else LIME_D)       # the rods, glowing when it runs
    if lit:
        for x in range(4, 12, 2): im.putpixel((x, 4), (230, 255, 160, 255))
    hazard_band(im, 13, YELLOW, DARK)
    save(im, 'block', 'nuclear_generator_front' + ('_on' if lit else ''))
# nuclear combiner: a sealed chamber with the radiation sign on top, its window glowing yellow-white as it fuses
im = new(); frame(im)
for y in (4, 8):
    rect(im, 3, y, 12, y, YELLOW_D); rect(im, 3, y + 1, 12, y + 1, YELLOW)
rect(im, 1, 12, 14, 12, LIME_D)
save(im, 'block', 'nuclear_combiner_side')
im = new(); frame(im); trefoil(im, 8, 8, DARK, YELLOW); save(im, 'block', 'nuclear_combiner_top')
for lit in (False, True):
    im = new(); frame(im); rect(im, 3, 3, 12, 11, STEEL_O); rect(im, 4, 4, 11, 10, DARK)
    if lit:
        for x in range(4, 12):
            for y in range(4, 11):
                d = ((x - 7.5) ** 2 + (y - 7) ** 2) ** 0.5
                if d < 3.5: im.putpixel((x, y), ((255, 255, 230) if d < 1.5 else YELLOW if d < 2.5 else YELLOW_D) + (255,))
    else:
        rect(im, 6, 6, 9, 8, GREY)
    rect(im, 3, 13, 8, 13, YELLOW_D)
    rect(im, 11, 13, 12, 13, (255, 236, 90) if lit else (90, 80, 40))
    save(im, 'block', 'nuclear_combiner_front' + ('_on' if lit else ''))
print('texturas geradas em', HERE)
