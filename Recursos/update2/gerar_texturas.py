"""Ore Update II textures, built on Minecraft's own netherite ones, the same way as adamantite in Update I: platinum in
aqua green (verde-água), titanium in hot pink (rosa-choque), the netherite details left out (each pixel is recoloured by
its brightness alone) and the tool handles plain black. The ores are the deepslate iron ore with flecks of each colour;
the raw metals come from raw iron, the dusts from the glowstone dust heap.

Usage: python Recursos/update2/gerar_texturas.py <minecraft resources jar>
(the jar is build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar after a Gradle build).
Writes into item/, block/ and armor/ next to this script; the build copies them into the mod. Always the same result.
Every metal item, block and armour uses a seven-tone polished-metal palette (Recursos/brilho_metal.py), so they are not just netherite
painted over.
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


PALETTES = {
    'platinum': [(0, (2, 22, 20)), (0.18, (6, 58, 52)), (0.36, (14, 108, 96)), (0.55, (34, 168, 148)), (0.8, (98, 220, 200)), (1, (196, 252, 240))],
    'titanium': [(0, (28, 2, 14)), (0.18, (78, 6, 44)), (0.36, (146, 14, 86)), (0.55, (222, 34, 132)), (0.8, (252, 112, 188)), (1, (255, 206, 232))],
}
VEINS = {
    'platinum': [(0, (6, 44, 40)), (0.45, (28, 150, 132)), (1, (140, 240, 222))],
    'titanium': [(0, (60, 4, 34)), (0.45, (200, 30, 120)), (1, (255, 150, 206))],
}
DUST = {'platinum': (52, 196, 172), 'titanium': (236, 52, 146)}
TONES = {'platinum': palette(0.47), 'titanium': palette(0.915)}   # aqua green; hot pink, lights leaning toward rose-white
BLACK = [(0, (4, 4, 6)), (0.5, (24, 24, 28)), (1, (62, 62, 70))]


def tint(im, stops, scale=1.5):
    out = im.copy()
    for x, y, (r, g, b, a) in pixels(im):
        if a: out.putpixel((x, y), (*gradient(stops, luminance(r, g, b) * scale), a))
    return out


def is_stick(r, g, b):
    h, s, v = hsv(r, g, b)
    return 0.04 <= h <= 0.17 and s >= 0.3


def tool(metal, name):
    """The netherite tool in the metal's colour, its handle (where the diamond tool has its stick) solid black."""
    netherite, diamond = vanilla('item/netherite_' + name), vanilla('item/diamond_' + name)
    out = tint(netherite, PALETTES[metal])
    handle = set()
    for x, y, (r, g, b, a) in pixels(diamond):
        if a and is_stick(r, g, b):
            out.putpixel((x, y), (*gradient(BLACK, luminance(r, g, b) * 1.8), a))
            handle.add((x, y))
    out = repaint(out, TONES[metal], metal=lambda x, y: (x, y) not in handle)
    return out


for metal, stops in PALETTES.items():
    for name in ('sword', 'shovel', 'pickaxe', 'axe', 'hoe'):
        save(tool(metal, name), 'item', metal + '_' + name)
    for name in ('helmet', 'chestplate', 'leggings', 'boots'):
        save(repaint(vanilla('item/netherite_' + name), TONES[metal]), 'item', metal + '_' + name)
    save(repaint(vanilla('item/netherite_ingot'), TONES[metal]), 'item', metal + '_ingot')
    save(repaint(vanilla('item/raw_iron'), TONES[metal]), 'item', 'raw_' + metal)
    save(repaint(vanilla('block/netherite_block'), TONES[metal], lift=0.05), 'block', metal + '_block')
    save(repaint(vanilla('models/armor/netherite_layer_1'), TONES[metal]), 'armor', metal + '_layer_1')
    save(repaint(vanilla('models/armor/netherite_layer_2'), TONES[metal]), 'armor', metal + '_layer_2')
    ore = vanilla('block/deepslate_iron_ore')
    for x, y, (r, g, b, a) in pixels(ore):
        if hsv(r, g, b)[1] >= 0.15:
            ore.putpixel((x, y), (*gradient(VEINS[metal], luminance(r, g, b) * 1.25), a))
    save(ore, 'block', metal + '_ore')
    color = DUST[metal]
    heap = vanilla('item/glowstone_dust')
    dust_stops = [(0, tuple(round(c * 0.3) for c in color)), (0.55, color), (1, tuple(round(c + (255 - c) * 0.55) for c in color))]
    save(tint(heap, dust_stops, 1.15), 'item', metal + '_dust')
print('texturas geradas em', HERE)
