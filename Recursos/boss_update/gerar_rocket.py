"""Boss Update: Rocket Tyrant's textures and the Black Fire Rock Cave's blocks.

- entity/rocket_tyrant.png: the skin sent by the author (Recursos/boss_update/rocket_tyrant_original.png), unchanged;
  entity/rocket_tyrant_eyes.png: only its red eyes, glowing in the dark;
- block/: the runes (Minecraft's polished blackstone carved with a purple or white glyph, glowing, and the same glyph
  gone dark) and the sealed rock (chiseled polished blackstone with a ring of runes around a glowing seal, and the
  same rock cracked open) - derived from Mojang's blackstone textures;
- item/: the seal fragment and Rocket Tyrant's spawn egg;
- ../bossbar_rocket_tyrant.png: his boss bar (black stone veined with purple and white runes, a hooded face in the middle);
- ../boss_guide.png: his doodle for the Crooked Bestiary (cell 18).
Only regular patterns, no noise. Run:  python Recursos/boss_update/gerar_rocket.py <minecraft resources jar>
"""
import io, os, sys, zipfile
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__))
jar = zipfile.ZipFile(sys.argv[1])
def vanilla(path): return Image.open(io.BytesIO(jar.read("assets/minecraft/textures/" + path + ".png"))).convert("RGBA")
def save(img, folder, name):
    os.makedirs(os.path.join(HERE, folder), exist_ok=True); img.save(os.path.join(HERE, folder, name + ".png"))

# --- Rocket Tyrant ---
skin = Image.open(os.path.join(HERE, "rocket_tyrant_original.png")).convert("RGBA")
save(skin, "entity", "rocket_tyrant")
eyes = Image.new("RGBA", skin.size, (0, 0, 0, 0)); pe, ps = eyes.load(), skin.load()
for x in range(skin.width):
    for y in range(skin.height):
        r, g, b, a = ps[x, y]
        if a > 0 and r > 150 and g < 80 and b < 80: pe[x, y] = (255, 60, 60, 255)
save(eyes, "entity", "rocket_tyrant_eyes")

# --- The runes: a glyph carved in polished blackstone ---
GLYPH = ["................",
         "................",
         ".......XX.......",
         "......X..X......",
         ".....X.XX.X.....",
         "....X..XX..X....",
         "...X...XX...X...",
         "...XXXXXXXXXX...",
         "...X...XX...X...",
         "....X..XX..X....",
         ".....X.XX.X.....",
         "......X..X......",
         ".......XX.......",
         "................",
         "................",
         "................"]
def carve(base, colour, glow):
    img = base.copy(); p = img.load()
    for y, row in enumerate(GLYPH):
        for x, ch in enumerate(row):
            if ch != "X": continue
            p[x, y] = colour + (255,)
            if glow and y + 1 < 16 and GLYPH[y + 1][x] != "X": p[x, y + 1] = tuple(int(c * 0.45) for c in colour) + (255,)   # the glow spilling under the line
    return img
stone = vanilla("block/polished_blackstone")
for name, colour in (("purple", (186, 92, 255)), ("white", (240, 236, 255))):
    save(carve(stone, colour, True), "block", f"black_fire_rune_{name}")
    save(carve(stone, (44, 38, 52), False), "block", f"black_fire_rune_{name}_off")

# --- The sealed rock: a ring of runes round a seal, glowing; then cracked and dark ---
chiseled = vanilla("block/chiseled_polished_blackstone")
seal = chiseled.copy(); p = seal.load()
for x in range(16):
    for y in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        if 5.6 < d < 6.6: p[x, y] = ((186, 92, 255) if (x + y) % 3 else (240, 236, 255)) + (255,)   # the ring of runes
        elif d < 2.2: p[x, y] = (240, 236, 255, 255)                                                 # the seal's white heart
        elif d < 3.2: p[x, y] = (120, 50, 190, 255)
save(seal, "block", "sealed_rock")
broken = chiseled.copy(); p = broken.load()
for i in range(16):   # a crack running across the dead seal
    x, y = i, 7 + (1 if (i // 2) % 2 else -1) * (i % 2)
    p[x, y] = (10, 8, 12, 255)
    if 0 < i < 15 and i % 4 == 0: p[x, y + 1] = (10, 8, 12, 255)
save(broken, "block", "sealed_rock_broken")

# --- Items ---
frag = ["................",
        "................",
        "......KKK.......",
        ".....KSSSK......",
        "....KSSPSSK.....",
        "...KSSPWPSSK....",
        "...KSPWWWPSK....",
        "....KSPWPSSK....",
        ".....KSSPSK.....",
        "......KSSSK.....",
        ".......KSK......",
        "........K.......",
        "................",
        "................",
        "................",
        "................"]
cols = {"K": (16, 12, 18), "S": (52, 46, 58), "P": (170, 80, 240), "W": (240, 236, 255)}
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
for y, row in enumerate(frag):
    for x, ch in enumerate(row):
        if ch in cols: p[x, y] = cols[ch] + (255,)
save(img, "item", "seal_fragment")
shape = Image.open(os.path.join(HERE, "..", "bogaras_spawn_egg.png")).convert("RGBA"); s = shape.load()
egg = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = egg.load()
for x in range(16):
    for y in range(16):
        if s[x, y][3] == 0: continue
        edge = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or s[x + dx, y + dy][3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        c = (90, 90, 96) if edge else (22, 20, 26) if (x + y) % 5 else (60, 58, 66)
        if not edge and y == 6 and x in (6, 9): c = (230, 40, 40)          # the red eyes
        if not edge and y >= 10 and x % 3 == 0: c = (170, 80, 240)         # runes
        p[x, y] = c + (255,)
save(egg, "item", "rocket_tyrant_spawn_egg")

# --- Boss bar atlas (256x64: frame 210x30 with the slot at 14,13; fill at v=32; empty at v=42) ---
bar = Image.new("RGBA", (256, 64), (0, 0, 0, 0)); p = bar.load()
def put(x, y, c):
    if 0 <= x < 256 and 0 <= y < 64: p[x, y] = c + (255,)
ROCK, LIGHT, EDGE = (30, 28, 34), (58, 54, 64), (10, 9, 12)
for x in range(10, 200):
    for y in list(range(10, 13)) + list(range(21, 24)):
        c = EDGE if y in (10, 23) else LIGHT if y in (11, 21) else ROCK
        if x % 12 == 6 and y in (11, 12, 21, 22): c = (170, 80, 240) if (x // 12) % 2 else (230, 226, 245)   # runes in the stone
        put(x, y, c)
for y in range(13, 21):
    for x in (11, 12, 13, 196, 197, 198): put(x, y, EDGE if x in (11, 198) else ROCK)
for cx in (7, 202):   # the end seals: a stone disc with a rune
    for y in range(8, 26):
        for x in range(cx - 5, cx + 6):
            d = ((x - cx) / 5.5) ** 2 + ((y - 16.5) / 8.5) ** 2
            if d <= 1: put(x, y, EDGE if d > 0.75 else ROCK)
    for dy in range(-2, 3): put(cx, 16 + dy, (170, 80, 240))
    put(cx - 1, 16, (230, 226, 245)); put(cx + 1, 16, (230, 226, 245))
cx = 105   # the medallion: a black hood with two red eyes
for y in range(2, 31):
    for x in range(cx - 12, cx + 13):
        d = ((x - cx) / 11) ** 2 + ((y - 16) / 13) ** 2
        if d <= 1: put(x, y, EDGE if d > 0.8 else (16, 14, 18) if d < 0.45 else ROCK)
for y in range(5, 12):   # the hood's point
    for x in range(cx - (y - 5), cx + (y - 5) + 1): put(x, y, (40, 38, 46))
for x in (cx - 3, cx - 2, cx + 2, cx + 3): put(x, 16, (230, 30, 30)); put(x, 17, (150, 10, 10))
for x in range(256):   # the fill: purple energy between black seams, tiling every 16 px
    for y in range(8):
        c = [(40, 10, 70), (100, 40, 170), (160, 80, 240), (210, 170, 255), (160, 80, 240), (100, 40, 170), (70, 24, 120), (40, 10, 70)][y]
        if x % 16 in (0, 1): c = (20, 8, 30)
        elif x % 16 == 8 and 2 <= y <= 5: c = (245, 240, 255)
        put(x, 32 + y, c)
for x in range(182):
    for y in range(8): put(x, 42 + y, (14, 12, 16) if y in (0, 7) else (24, 22, 28) if x % 8 else (40, 30, 52))
bar.save(os.path.join(HERE, "..", "bossbar_rocket_tyrant.png"))

# --- The Crooked Bestiary's doodle (cell 18: column 2, row 4 of the 96x64 cells) ---
atlas = Image.open(os.path.join(HERE, "..", "boss_guide.png")).convert("RGBA"); d = ImageDraw.Draw(atlas)
ox, oy = 192, 256
K, G, R, P, W = (20, 20, 20, 255), (70, 70, 80, 255), (220, 30, 30, 255), (150, 70, 220, 255), (255, 255, 255, 255)
def L(points, colour, width=2): d.line([(ox + x, oy + y) for x, y in points], fill=colour, width=width)
d.polygon([(ox + 40, oy + 12), (ox + 56, oy + 12), (ox + 60, oy + 58), (ox + 36, oy + 58)], fill=G, outline=K)   # the robe
d.polygon([(ox + 48, oy + 2), (ox + 58, oy + 16), (ox + 38, oy + 16)], fill=K)                                     # the hood
d.point([(ox + 45, oy + 12), (ox + 51, oy + 12)], fill=R)
L([(40, 22), (28, 10)], K); L([(56, 22), (68, 10)], K)                                                              # arms raised
L([(24, 6), (28, 10), (32, 6)], P); L([(64, 6), (68, 10), (72, 6)], P)                                              # dark magic in his hands
for x in (16, 24, 72, 80):                                                                                            # the dead rising
    d.ellipse([ox + x - 3, oy + 44, ox + x + 3, oy + 50], outline=K, fill=W); L([(x, 50), (x, 58)], K, 1); L([(x - 4, 53), (x + 4, 53)], K, 1)
L([(88, 50), (88, 57)], K, 1); d.ellipse([ox + 86, oy + 46, ox + 90, oy + 50], outline=K); L([(85, 52), (91, 52)], K, 1)   # the stick man
L([(88, 57), (86, 61)], K, 1); L([(88, 57), (90, 61)], K, 1)
atlas.save(os.path.join(HERE, "..", "boss_guide.png"))
print("ok")
