"""Texture of the Forbidden Book, which summons Xal'thurion.

The book is Minecraft's book with its leather turned to a cursed black-violet and a gold pentagon tooled on the cover.

Usage: python Recursos/invocacoes/gerar_texturas.py <minecraft resources jar>
(the jar is build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar after a Gradle build).
Writes into item/ next to this script; the build copies it into the mod. Always the same result.
"""
import colorsys
import io
import math
import os
import sys
import zipfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
jar = zipfile.ZipFile(sys.argv[1])


def vanilla(path):
    return Image.open(io.BytesIO(jar.read('assets/minecraft/textures/' + path + '.png'))).convert('RGBA')


def save(im, folder, name):
    os.makedirs(os.path.join(HERE, folder), exist_ok=True)
    im.save(os.path.join(HERE, folder, name + '.png'))


# --- the Forbidden Book: black-violet leather, a gold pentagon on the cover ---
book = vanilla('item/book')
out = book.copy()
for y in range(16):
    for x in range(16):
        r, g, b, a = book.getpixel((x, y))
        if not a: continue
        h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
        if s > 0.25 and 0.0 <= h <= 0.12:   # the brown leather
            nr, ng, nb = colorsys.hsv_to_rgb(0.78, 0.55, v * 0.55)
            out.putpixel((x, y), (round(nr * 255), round(ng * 255), round(nb * 255), a))
cover = [(x, y) for y in range(16) for x in range(16) if out.getpixel((x, y))[3] and colorsys.rgb_to_hsv(*[c / 255 for c in out.getpixel((x, y))[:3]])[0] > 0.7
         and colorsys.rgb_to_hsv(*[c / 255 for c in out.getpixel((x, y))[:3]])[1] > 0.3]
cx = sum(x for x, _ in cover) / len(cover); cy = sum(y for _, y in cover) / len(cover)
for i in range(5):   # the pentagon's five points, and a gold dot at the centre
    a = -math.pi / 2 + i * 2 * math.pi / 5
    px, py = round(cx + math.cos(a) * 2.6), round(cy + math.sin(a) * 2.6)
    if (px, py) in cover: out.putpixel((px, py), (250, 206, 60, 255))
if (round(cx), round(cy)) in cover: out.putpixel((round(cx), round(cy)), (255, 236, 140, 255))
save(out, 'item', 'forbidden_book')
print('texturas geradas em', HERE)
