"""Boss Update textures: ultracarbon, the carbon ingot, the carbon transformer and its blueprint.

Ultracarbon (items and worn armour) is titanium's drawings (Recursos/update2) repainted: the metal pitch black, shaded
in greys by the original's light, and every pixel on the outline pure white, handles included. The carbon ingot is the
titanium ingot in charcoal greys. The carbon transformer is the nuclear combiner (Recursos/update5) in black and white:
its glow turns white. The blueprint is drawn pixel by pixel. Always the same result, no noise.

The block of ultracarbon is the titanium block repainted the same way, inside a white frame.

Usage: python Recursos/boss_update/gerar_texturas.py   (writes item/, armor/ and block/ next to this script)
"""
import colorsys, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
UP2, UP5 = os.path.join(HERE, "..", "update2"), os.path.join(HERE, "..", "update5")
WHITE = (255, 255, 255, 255)

def lum(c): return (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255

def outline(img, x, y):
    w, h = img.size; p = img.load()
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        nx, ny = x + dx, y + dy
        if not (0 <= nx < w and 0 <= ny < h) or p[nx, ny][3] == 0: return True
    return False

def repaint(src, lo, hi, edge):
    """Opaque pixels: the outline in {@code edge}, the rest a grey from lo to hi by the original's light."""
    img = Image.open(src).convert("RGBA"); out = img.copy(); p, q = img.load(), out.load()
    w, h = img.size
    for x in range(w):
        for y in range(h):
            c = p[x, y]
            if c[3] == 0: continue
            if edge is not None and outline(img, x, y): q[x, y] = edge; continue
            g = int(lo + (hi - lo) * lum(c))
            q[x, y] = (g, g, g + 4 if g < 250 else g, c[3])
    return out

def save(img, folder, name):
    os.makedirs(os.path.join(HERE, folder), exist_ok=True); img.save(os.path.join(HERE, folder, name + ".png"))

for piece in ("sword", "shovel", "pickaxe", "axe", "hoe", "helmet", "chestplate", "leggings", "boots", "ingot"):
    save(repaint(os.path.join(UP2, "item", f"titanium_{piece}.png"), 8, 78, WHITE), "item", f"ultracarbon_{piece}")
save(repaint(os.path.join(UP2, "item", "titanium_ingot.png"), 46, 140, (28, 28, 30, 255)), "item", "carbon_ingot")
for layer in (1, 2):
    save(repaint(os.path.join(UP2, "armor", f"titanium_layer_{layer}.png"), 8, 78, WHITE), "armor", f"ultracarbon_layer_{layer}")

# The block of ultracarbon: the titanium block (Minecraft's netherite block, repainted in Update II) in the same black
# and greys as the ingot, framed by a ring of white pixels like the white outline of the items.
block = repaint(os.path.join(UP2, "block", "titanium_block.png"), 6, 120, None); p = block.load()
for i in range(16):
    for x, y in ((i, 0), (i, 15), (0, i), (15, i)): p[x, y] = (236, 236, 240, 255)
save(block, "block", "ultracarbon_block")

# The carbon transformer: the combiner's body in near-black, its yellow glow turned white.
for part in ("front", "front_on", "side", "top"):
    img = Image.open(os.path.join(UP5, "block", f"nuclear_combiner_{part}.png")).convert("RGBA"); p = img.load()
    for x in range(img.width):
        for y in range(img.height):
            r, g, b, a = p[x, y]
            hh, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s > 0.35 and v > 0.55: k = int(150 + 105 * v) if "on" in part else int(90 + 70 * v)   # the glow
            else: k = int(10 + 70 * v)
            p[x, y] = (k, k, min(255, k + 6), a)
    save(img, "block", f"carbon_transformer_{part}")

# The blueprint: a sheet of blue drafting paper, rolled at the top, with the transformer drawn in white lines.
rows = ["................",
        ".OOOOOOOOOOOOOO.",
        ".ORRRRRRRRRRRRO.",
        ".OBBBBBBBBBBBBO.",
        ".OBWWWWWWWWWWBO.",
        ".OBWBBBBBBBBWBO.",
        ".OBWBWWWWWWBWBO.",
        ".OBWBWBBBBWBWBO.",
        ".OBWBWBWWBWBWBO.",
        ".OBWBWBBBBWBWBO.",
        ".OBWBWWWWWWBWBO.",
        ".OBWBBBBBBBBWBO.",
        ".OBWWWWWWWWWWBO.",
        ".OBBLBLBLBLBBBO.",
        ".OOOOOOOOOOOOOO.",
        "................"]
colours = {"O": (18, 42, 92), "R": (210, 220, 240), "B": (40, 86, 170), "W": (236, 244, 255), "L": (120, 160, 220)}
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
for y, row in enumerate(rows):
    for x, ch in enumerate(row):
        if ch in colours: p[x, y] = colours[ch] + (255,)
save(img, "item", "carbon_transformer_blueprint")
print("ok")
