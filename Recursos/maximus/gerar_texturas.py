"""Sauron Update: textures of the Laboratório Maximus's blocks.

- The chamber's computer is the Vortex Labs workstation (Recursos/vortex) repainted as an old lab machine: grey,
  slightly warm metal instead of white, and amber instead of violet on the screen and keys (the screen keeps its
  animation).
- The cryogenic glass is Minecraft's glass (a Mojang texture) tinted icy blue, frosted on the inside: a pale blue
  haze over the whole pane and white frost growing in from the corners, in a regular pattern (no noise).

Usage: python Recursos/maximus/gerar_texturas.py <minecraft resources jar>
(the jar is build/moddev/artifacts/neoforge-*-client-extra-aka-minecraft-resources.jar after a Gradle build).
Writes next to this script; the build copies the files into the mod. Always the same result.
"""
import colorsys, io, os, shutil, sys, zipfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
VORTEX = os.path.join(HERE, "..", "vortex")

def repaint(name, out):
    im = Image.open(os.path.join(VORTEX, name + ".png")).convert("RGBA"); p = im.load()
    for y in range(im.size[1]):
        for x in range(im.size[0]):
            r, g, b, a = p[x, y]
            if not a: continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s > 0.3:        # violet -> amber, as bright as it was
                nr, ng, nb = colorsys.hsv_to_rgb(0.085, min(1, s * 0.95), min(1, v * 1.02))
            elif v > 0.5:      # white casing -> grey, warm metal
                nr, ng, nb = colorsys.hsv_to_rgb(0.08, 0.06, v * 0.66)
            else:              # the dark parts stay dark, a little warmer
                nr, ng, nb = colorsys.hsv_to_rgb(0.07, min(0.15, s), v)
            p[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    im.save(os.path.join(HERE, out + ".png"))
    meta = os.path.join(VORTEX, name + ".png.mcmeta")
    if os.path.exists(meta): shutil.copy(meta, os.path.join(HERE, out + ".png.mcmeta"))

def cryo_glass(jar):
    glass = Image.open(io.BytesIO(zipfile.ZipFile(jar).read("assets/minecraft/textures/block/glass.png"))).convert("RGBA")
    out = Image.new("RGBA", (16, 16)); p = out.load(); g = glass.load()
    for y in range(16):
        for x in range(16):
            r, gg, b, a = g[x, y]
            corner = min(x, 15 - x) + min(y, 15 - y)   # 0 at the corners, growing inward
            if a > 0:          # the frame and the streaks: tinted icy blue
                p[x, y] = (int(r * 0.75), int(gg * 0.9), min(255, int(b * 1.0) + 10), max(a, 200))
            elif corner <= 3 and (x + y) % 2 == 0 or corner <= 1:
                p[x, y] = (235, 248, 255, 190)   # frost creeping in from the corners
            else:
                p[x, y] = (170, 215, 245, 70)    # the frozen haze inside
    out.save(os.path.join(HERE, "cryo_glass.png"))

def frost_overlay():
    """The ice over the frozen Made In Sauron: pale blue, see-through, with white frost lines in a regular diagonal lattice."""
    size = Image.open(os.path.join(HERE, "..", "Made_In_Sauron.png")).size
    out = Image.new("RGBA", size); p = out.load()
    for y in range(size[1]):
        for x in range(size[0]):
            if (x + y) % 6 == 0 or (x - y) % 9 == 0: p[x, y] = (236, 248, 255, 205)
            elif (x + 2 * y) % 13 == 0: p[x, y] = (205, 235, 255, 180)
            else: p[x, y] = (160, 210, 245, 150)
    os.makedirs(os.path.join(HERE, "entity"), exist_ok=True)
    out.save(os.path.join(HERE, "entity", "made_in_sauron_frost.png"))

if __name__ == "__main__":
    frost_overlay()
    for name, out in (("vortex_casing", "maximus_casing"), ("vortex_dark", "maximus_dark"), ("vortex_screen", "maximus_screen"), ("vortex_keyboard", "maximus_keyboard")):
        repaint(name, out)
    cryo_glass(sys.argv[1])
    print("ok")
