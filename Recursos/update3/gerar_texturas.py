"""Ore & Tech Update textures: cobalt, tungsten and the tungsten compressor.

Cobalt and tungsten are made the way adamantite, platinum and titanium are (Minecraft's netherite textures snapped to
a seven-tone polished-metal palette, Recursos/brilho_metal.py, tool handles plain black): cobalt in a deep blue, darker
and more saturated than adamantite's navy; tungsten in a blue-grey. The cobalt ore is Nether gold ore with its gold
flecks turned to cobalt. The compressor is a heavy steel press drawn pixel by pixel, like the crusher.

Usage: python Recursos/update3/gerar_texturas.py <minecraft resources jar>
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

TONES = {'cobalt': palette(0.655, saturation=1.3, value=0.7), 'tungsten': palette(0.6, drift=0.3, saturation=0.5, value=0.85)}
DUST = {'cobalt': (30, 60, 200)}
BLACK = [(0, (4, 4, 6)), (0.5, (24, 24, 28)), (1, (62, 62, 70))]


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


def tool(metal, name):
    """The netherite tool in the metal's palette, its handle (where the diamond tool has its stick) solid black."""
    netherite, diamond = vanilla('item/netherite_' + name), vanilla('item/diamond_' + name)
    handle = {(x, y) for x, y, (r, g, b, a) in pixels(diamond) if a and is_stick(r, g, b)}
    out = repaint(netherite, TONES[metal], metal=lambda x, y: (x, y) not in handle)
    for x, y, (r, g, b, a) in pixels(diamond):
        if (x, y) in handle: out.putpixel((x, y), (*gradient(BLACK, luminance(r, g, b) * 1.8), a))
    return out


for metal, tones in TONES.items():
    for name in ('sword', 'shovel', 'pickaxe', 'axe', 'hoe'):
        save(tool(metal, name), 'item', metal + '_' + name)
    for name in ('helmet', 'chestplate', 'leggings', 'boots'):
        save(repaint(vanilla('item/netherite_' + name), tones), 'item', metal + '_' + name)
    save(repaint(vanilla('item/netherite_ingot'), tones), 'item', metal + '_ingot')
    save(repaint(vanilla('block/netherite_block'), tones, lift=0.05), 'block', metal + '_block')
    save(repaint(vanilla('models/armor/netherite_layer_1'), tones), 'armor', metal + '_layer_1')
    save(repaint(vanilla('models/armor/netherite_layer_2'), tones), 'armor', metal + '_layer_2')

# cobalt only: raw metal, dust and the Nether ore
save(repaint(vanilla('item/raw_iron'), TONES['cobalt']), 'item', 'raw_cobalt')
color = DUST['cobalt']
heap = vanilla('item/glowstone_dust')
stops = [(0, tuple(round(c * 0.3) for c in color)), (0.55, color), (1, tuple(round(c + (255 - c) * 0.55) for c in color))]
dust = heap.copy()
for x, y, (r, g, b, a) in pixels(heap):
    if a: dust.putpixel((x, y), (*gradient(stops, luminance(r, g, b) * 1.15), a))
save(dust, 'item', 'cobalt_dust')
ore = vanilla('block/nether_gold_ore')
VEIN = [(0, (6, 10, 60)), (0.45, (24, 54, 190)), (1, (130, 170, 255))]
for x, y, (r, g, b, a) in pixels(ore):
    h, s, v = hsv(r, g, b)
    if 0.09 <= h <= 0.2 and s >= 0.35 and v >= 0.45:   # the gold flecks, not the reddish netherrack around them
        ore.putpixel((x, y), (*gradient(VEIN, luminance(r, g, b) * 1.3), a))
save(ore, 'block', 'cobalt_ore')

# --- the tungsten compressor: a heavy steel press, a hydraulic ram on top, a window onto the glowing press at the front ---
T = (0, 0, 0, 0)
STEEL = (122, 130, 140, 255); STEEL_L = (170, 178, 188, 255); STEEL_D = (80, 88, 98, 255); STEEL_O = (40, 44, 50, 255)
DARK = (24, 26, 30, 255); GREY = (70, 76, 84, 255)
TUNG = TONES['tungsten']


def new(color=T):
    return Image.new('RGBA', (16, 16), color)


def rect(im, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            im.putpixel((x, y), c if len(c) == 4 else c + (255,))


def frame(im):
    rect(im, 0, 0, 15, 15, STEEL)
    rect(im, 0, 0, 15, 0, STEEL_O); rect(im, 0, 15, 15, 15, STEEL_O); rect(im, 0, 0, 0, 15, STEEL_O); rect(im, 15, 0, 15, 15, STEEL_O)
    rect(im, 1, 1, 14, 1, STEEL_L); rect(im, 1, 1, 1, 14, STEEL_L)
    rect(im, 1, 14, 14, 14, STEEL_D); rect(im, 14, 1, 14, 14, STEEL_D)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)): im.putpixel((x, y), STEEL_D)


# side: heavy plating with four bands of tungsten-grey and two pressure pipes
im = new(); frame(im)
for y in (4, 8):
    rect(im, 3, y, 12, y, TUNG[2]); rect(im, 3, y + 1, 12, y + 1, TUNG[4])
rect(im, 4, 11, 4, 13, GREY); rect(im, 11, 11, 11, 13, GREY)
rect(im, 1, 12, 14, 12, TUNG[3])
save(im, 'block', 'tungsten_compressor_side')
# top: the hydraulic ram, a round steel piston in a dark well
im = new(); frame(im)
rect(im, 3, 3, 12, 12, DARK)
for x in range(4, 12):
    for y in range(4, 12):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        if d <= 3.6: im.putpixel((x, y), (TUNG[5] if d < 1.6 else TUNG[4] if d < 2.6 else TUNG[2]) + (255,))
im.putpixel((6, 6), TUNG[6] + (255,))
save(im, 'block', 'tungsten_compressor_top')
# front: a window onto the press; working, the ingot between the plates glows white-hot
for lit in (False, True):
    im = new(); frame(im)
    rect(im, 3, 3, 12, 11, STEEL_O)
    rect(im, 4, 4, 11, 10, DARK)
    rect(im, 4, 4, 11, 5, GREY); rect(im, 4, 9, 11, 10, GREY)          # the upper and lower press plates
    if lit:
        rect(im, 5, 6, 10, 8, (255, 140, 40)); rect(im, 6, 7, 9, 7, (255, 236, 170))   # the metal, white-hot
    else:
        rect(im, 5, 7, 10, 8, TUNG[3]); rect(im, 5, 7, 10, 7, TUNG[5])               # an ingot waiting
    rect(im, 3, 13, 8, 13, TUNG[2])
    rect(im, 11, 13, 12, 13, (255, 150, 40) if lit else (90, 60, 40))           # running light
    save(im, 'block', 'tungsten_compressor_front' + ('_on' if lit else ''))
print('texturas geradas em', HERE)
