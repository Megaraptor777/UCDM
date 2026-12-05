"""Banana tree stem and leaves, built on Minecraft's own jungle log and jungle leaves textures.

Usage: python texturas_bananeira.py <minecraft resources jar>
(the jar is build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar after a Gradle build).
Writes banana_stem.png, banana_stem_top.png and banana_leaves.png next to the other items in itens/.
"""
import io, os, sys, zipfile
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'itens')
jar = zipfile.ZipFile(sys.argv[1])
def vanilla(name):
    return Image.open(io.BytesIO(jar.read('assets/minecraft/textures/block/' + name + '.png'))).convert('RGBA')

def gradient(stops, t):
    """Colour at t (0..1) along a list of (t, (r, g, b)) stops."""
    for (t0, c0), (t1, c1) in zip(stops, stops[1:]):
        if t <= t1:
            f = (t - t0) / (t1 - t0) if t1 > t0 else 0
            return tuple(round(a + (b - a) * f) for a, b in zip(c0, c1))
    return stops[-1][1]

def remap(image, stops):
    """Keeps the vanilla texture's light and shade, recoloured along the palette."""
    pixels = [p for p in (image.getpixel((x, y)) for y in range(image.height) for x in range(image.width)) if p[3]]
    lums = [0.299 * r + 0.587 * g + 0.114 * b for r, g, b, a in pixels]
    lo, hi = min(lums), max(lums)
    out = Image.new('RGBA', image.size)
    for y in range(image.height):
        for x in range(image.width):
            r, g, b, a = image.getpixel((x, y))
            t = ((0.299 * r + 0.587 * g + 0.114 * b) - lo) / (hi - lo or 1)
            out.putpixel((x, y), (*gradient(stops, t), a))
    return out

# Stem: the jungle log's bark, turned into the green, fibrous sheaths of a banana pseudostem; two columns keep the
# vanilla bark's brown, like dried-out outer sheaths.
log = vanilla('jungle_log')
stem = remap(log, [(0, (46, 62, 26)), (0.45, (92, 118, 46)), (0.8, (138, 160, 70)), (1, (170, 184, 96))])
for y in range(16):
    for x in (4, 11):
        r, g, b, a = log.getpixel((x, y))
        stem.putpixel((x, y), (min(255, r + 10), min(255, g + 4), b, a))
stem.save(os.path.join(OUT, 'banana_stem.png'))

# Stem top: the jungle log's rings in pale, juicy green.
top = remap(vanilla('jungle_log_top'), [(0, (70, 96, 38)), (0.5, (140, 168, 78)), (1, (196, 210, 130))])
top.save(os.path.join(OUT, 'banana_stem_top.png'))

# Leaves: the jungle leaves (grey, normally tinted by the biome) dyed a fixed bright banana-leaf green.
leaves = vanilla('jungle_leaves')
dyed = Image.new('RGBA', leaves.size)
for y in range(16):
    for x in range(16):
        r, g, b, a = leaves.getpixel((x, y))
        v = r / 255
        tint = (88, 168, 46) if (x * 7 + y * 3) % 11 else (120, 176, 52)   # a few yellower specks
        dyed.putpixel((x, y), (*(round(c * v) for c in tint), a))
dyed.save(os.path.join(OUT, 'banana_leaves.png'))
print('ok')
