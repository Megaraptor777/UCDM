"""Update I textures, built on Minecraft's own: meganium from the diamond ones (lime green), adamantite from the
netherite ones (navy blue, with plain black handles), the crusher's dusts and the carbon fibre. The adamantite ore is the
deepslate iron ore with navy flecks.

Usage: python Recursos/update1/gerar_texturas.py <minecraft resources jar>
(the jar is build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar after a Gradle build).
Writes into item/, block/ and armor/ next to this script; the build copies them into the mod. Always the same result.
The adamantite items, block and armour use a seven-tone polished-metal palette (Recursos/brilho_metal.py), so they are not just netherite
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

TONES = palette(0.63)   # adamantite: navy blue, its lights leaning toward violet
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


# --- meganium: diamond's cyan turned lime green ---
def is_diamond(r, g, b):
    h, s, v = hsv(r, g, b)
    return 0.40 <= h <= 0.60 and s >= 0.12


def to_lime(im):
    out = im.copy()
    for x, y, (r, g, b, a) in pixels(im):
        if a and is_diamond(r, g, b):
            h, s, v = hsv(r, g, b)
            nr, ng, nb = colorsys.hsv_to_rgb(0.24, min(1, s * 1.15 + 0.08), min(1, v * 1.02))
            out.putpixel((x, y), (round(nr * 255), round(ng * 255), round(nb * 255), a))
    return out


for name in ('sword', 'shovel', 'pickaxe', 'axe', 'hoe', 'helmet', 'chestplate', 'leggings', 'boots'):
    save(to_lime(vanilla('item/diamond_' + name)), 'item', 'meganium_' + name)
save(to_lime(vanilla('item/diamond')), 'item', 'meganium')
save(to_lime(vanilla('block/diamond_ore')), 'block', 'meganium_ore')
save(to_lime(vanilla('block/deepslate_diamond_ore')), 'block', 'deepslate_meganium_ore')
save(to_lime(vanilla('block/diamond_block')), 'block', 'meganium_block')
save(to_lime(vanilla('models/armor/diamond_layer_1')), 'armor', 'meganium_layer_1')
save(to_lime(vanilla('models/armor/diamond_layer_2')), 'armor', 'meganium_layer_2')

# --- adamantite: netherite's grey turned navy blue; tool handles plain black ---
NAVY = [(0, (6, 8, 24)), (0.18, (14, 22, 62)), (0.36, (26, 42, 110)), (0.55, (48, 74, 160)), (0.8, (96, 128, 206)), (1, (170, 196, 245))]
BLACK = [(0, (4, 4, 6)), (0.5, (24, 24, 28)), (1, (62, 62, 70))]


def navy(im, scale=1.5):
    out = im.copy()
    for x, y, (r, g, b, a) in pixels(im):
        if a: out.putpixel((x, y), (*gradient(NAVY, luminance(r, g, b) * scale), a))
    return out


def is_stick(r, g, b):
    h, s, v = hsv(r, g, b)
    return 0.04 <= h <= 0.17 and s >= 0.3


def adamantite_tool(name):
    """The netherite tool in navy, its handle (where the diamond tool has its stick) solid black."""
    netherite, diamond = vanilla('item/netherite_' + name), vanilla('item/diamond_' + name)
    out = navy(netherite)
    handle = set()
    for x, y, (r, g, b, a) in pixels(diamond):
        if a and is_stick(r, g, b):
            out.putpixel((x, y), (*gradient(BLACK, luminance(r, g, b) * 1.8), a))
            handle.add((x, y))
    out = repaint(out, TONES, metal=lambda x, y: (x, y) not in handle)
    return out


for name in ('sword', 'shovel', 'pickaxe', 'axe', 'hoe'):
    save(adamantite_tool(name), 'item', 'adamantite_' + name)
for name in ('helmet', 'chestplate', 'leggings', 'boots'):
    save(repaint(vanilla('item/netherite_' + name), TONES), 'item', 'adamantite_' + name)
save(repaint(vanilla('item/netherite_ingot'), TONES), 'item', 'adamantite_ingot')
save(repaint(vanilla("item/raw_iron"), TONES), 'item', 'raw_adamantite')
save(repaint(vanilla('block/netherite_block'), TONES, lift=0.05), 'block', 'adamantite_block')
save(repaint(vanilla('models/armor/netherite_layer_1'), TONES), 'armor', 'adamantite_layer_1')
save(repaint(vanilla('models/armor/netherite_layer_2'), TONES), 'armor', 'adamantite_layer_2')
# The ore: deepslate iron ore, its iron flecks turned navy blue.
ore = vanilla('block/deepslate_iron_ore')
VEIN = [(0, (10, 16, 52)), (0.45, (32, 52, 128)), (1, (120, 152, 236))]
for x, y, (r, g, b, a) in pixels(ore):
    if hsv(r, g, b)[1] >= 0.15:
        ore.putpixel((x, y), (*gradient(VEIN, luminance(r, g, b) * 1.25), a))
save(ore, 'block', 'adamantite_ore')

# --- dusts: the glowstone dust heap, tinted for each material ---
DUSTS = {'iron': (206, 196, 186), 'gold': (250, 212, 70), 'copper': (226, 124, 82), 'diamond': (96, 226, 214), 'emerald': (46, 206, 96),
         'lapis': (52, 84, 206), 'quartz': (236, 230, 222), 'netherite_scrap': (104, 80, 78), 'meganium': (156, 232, 64), 'adamantite': (52, 76, 168),
         'carbon': (54, 54, 58)}
heap = vanilla('item/glowstone_dust')
for name, color in DUSTS.items():
    stops = [(0, tuple(round(c * 0.3) for c in color)), (0.55, color), (1, tuple(round(c + (255 - c) * 0.55) for c in color))]
    out = heap.copy()
    for x, y, (r, g, b, a) in pixels(heap):
        if a: out.putpixel((x, y), (*gradient(stops, luminance(r, g, b) * 1.15), a))
    save(out, 'item', name + '_dust')

# --- carbon fibre rod: the stick, black with a woven sheen ---
stick = vanilla('item/stick')
rod = stick.copy()
for x, y, (r, g, b, a) in pixels(stick):
    if a:
        weave = 0.25 if (x + y) % 2 == 0 else 0
        rod.putpixel((x, y), (*gradient([(0, (10, 10, 12)), (0.5, (36, 38, 44)), (1, (92, 98, 110))], luminance(r, g, b) * 1.3 + weave), a))
save(rod, 'item', 'carbon_fiber_rod')
print('texturas geradas em', HERE)
