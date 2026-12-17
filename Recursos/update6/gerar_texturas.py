"""Transcendental Ore Update VI textures: niobium, the Megalomania Reactor and nuclear waste.

Niobium (items, tools, armour, worn layers and block) is titanium's drawings (Recursos/update2) repainted: each of the
seven pinks becomes the matching shade of a green ramp built around #29782b, and the tools' dark handles turn gold. The nugget is Minecraft's gold nugget in the ingot's greens, like the other
nuggets (Recursos/update_032). The reactor's faces are 32x32: the formed 2x2x2 cube shows one picture across each
side, four blocks to a face (each block's model takes its quarter); the loose block has its own 16x16 casing. The
waste barrel is drawn pixel by pixel. Always the same result, no noise.

Usage: python Recursos/update6/gerar_texturas.py   (writes item/, block/, armor/ and previews next to this script)
"""
import glob, io, os, zipfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
R = os.path.dirname(HERE)
UP2 = os.path.join(R, "update2")

PINK = [(38, 8, 23), (89, 19, 54), (140, 36, 86), (194, 66, 124), (214, 88, 145), (240, 129, 174), (255, 215, 214)]
GREEN = [(9, 32, 12), (20, 66, 23), (31, 96, 33), (41, 120, 43), (60, 146, 58), (92, 178, 84), (176, 228, 164)]   # #29782b in the middle
GOLD = [(74, 52, 14), (138, 100, 30), (190, 148, 52), (226, 190, 84), (240, 210, 110), (250, 228, 150), (255, 248, 214)]
HANDLE = {(13, 13, 16): GOLD[0], (20, 20, 23): GOLD[1], (29, 29, 34): GOLD[2], (43, 43, 49): GOLD[3]}

def lum(c): return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]
def save(img, folder, name):
    os.makedirs(os.path.join(HERE, folder), exist_ok=True); img.save(os.path.join(HERE, folder, name + ".png"))

def niobium(src, handles=True):
    img = Image.open(src).convert("RGBA"); p = img.load()
    for x in range(img.width):
        for y in range(img.height):
            r, g, b, a = p[x, y]
            if not a: continue
            c = (r, g, b)
            if c in PINK: p[x, y] = GREEN[PINK.index(c)] + (a,)
            elif handles and c in HANDLE: p[x, y] = HANDLE[c] + (a,)
    return img

TOOLS = ("sword", "shovel", "pickaxe", "axe", "hoe")
for piece in TOOLS + ("helmet", "chestplate", "leggings", "boots", "ingot"):
    save(niobium(os.path.join(UP2, "item", f"titanium_{piece}.png")), "item", f"niobium_{piece}")
save(niobium(os.path.join(UP2, "block", "titanium_block.png")), "block", "niobium_block")
for layer in (1, 2):
    save(niobium(os.path.join(UP2, "armor", f"titanium_layer_{layer}.png")), "armor", f"niobium_layer_{layer}")

# The nugget: Minecraft's gold nugget, its tones swapped for the ingot's colours (as Recursos/update_032 does).
JAR = sorted(glob.glob(os.path.join(R, "..", "build", "moddev", "artifacts", "*client-extra-aka-minecraft-resources.jar")))[-1]
gold = Image.open(io.BytesIO(zipfile.ZipFile(JAR).read("assets/minecraft/textures/item/gold_nugget.png"))).convert("RGBA")
tones = sorted({c[:3] for c in gold.get_flattened_data() if c[3]}, key=lum)
ingot = Image.open(os.path.join(HERE, "item", "niobium_ingot.png")).convert("RGBA")
colours = sorted({c[:3] for c in ingot.get_flattened_data() if c[3] and c[:3] in GREEN}, key=lum)
p = gold.load()
for x in range(16):
    for y in range(16):
        if p[x, y][3]: p[x, y] = colours[round(tones.index(p[x, y][:3]) / (len(tones) - 1) * (len(colours) - 1))] + (255,)
save(gold, "item", "niobium_nugget")

# --- The Megalomania Reactor ---
STEEL = [(22, 28, 26), (38, 48, 44), (58, 70, 64), (84, 98, 90), (118, 134, 124)]
HAZARD = [(232, 194, 30), (30, 30, 30)]
def rect(p, x0, y0, x1, y1, c):
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1): p[x, y] = c + (255,)

def side(on):
    """One side of the formed cube: a steel frame with hazard stripes, rivets, and a big round core window."""
    img = Image.new("RGBA", (32, 32)); p = img.load()
    rect(p, 0, 0, 31, 31, STEEL[2])
    for i in range(32):   # hazard stripes on the rim
        for x, y in ((i, 0), (i, 1), (i, 30), (i, 31), (0, i), (1, i), (30, i), (31, i)):
            p[x, y] = HAZARD[((x + y) // 3) % 2] + (255,)
    rect(p, 2, 2, 29, 2, STEEL[4]); rect(p, 2, 2, 2, 29, STEEL[3]); rect(p, 2, 29, 29, 29, STEEL[0]); rect(p, 29, 2, 29, 29, STEEL[1])
    for x, y in ((4, 4), (27, 4), (4, 27), (27, 27)): rect(p, x, y, x, y, STEEL[4]); rect(p, x + 1, y + 1, x + 1, y + 1, STEEL[0])
    # panel seams (also where the four blocks meet)
    for i in range(3, 29):
        if i not in range(8, 24): p[i, 15] = STEEL[1] + (255,); p[15, i] = STEEL[1] + (255,)
    # the core window: rings of steel, then the glowing core
    core = [(16, 60, 18), (26, 96, 28), (41, 120, 43), (60, 146, 58)] if not on else [(60, 190, 50), (110, 230, 80), (180, 255, 120), (236, 255, 200)]
    for x in range(32):
        for y in range(32):
            d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5
            if d < 8.6:
                if d >= 7.4: p[x, y] = (STEEL[0] if x + y > 31 else STEEL[4]) + (255,)
                elif d >= 6.4: p[x, y] = STEEL[1] + (255,)
                else: p[x, y] = core[min(3, int((6.4 - d) / 1.7))] + (255,)
    # a gold band through the window, the niobium the reactor makes
    for x in range(10, 22):
        for y in (15, 16):
            d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5
            if d < 6.4: p[x, y] = (GOLD[3] if on else GOLD[1]) + (255,)
    return img

def top(on):
    """The top: a heavy hatch with a vent grate and a glowing seal ring."""
    img = Image.new("RGBA", (32, 32)); p = img.load()
    rect(p, 0, 0, 31, 31, STEEL[2])
    for i in range(32):
        for x, y in ((i, 0), (i, 31), (0, i), (31, i)): p[x, y] = STEEL[0] + (255,)
    rect(p, 1, 1, 30, 1, STEEL[4]); rect(p, 1, 1, 1, 30, STEEL[3])
    ring = (150, 250, 110) if on else (36, 110, 38)
    for x in range(32):
        for y in range(32):
            d = ((x - 15.5) ** 2 + (y - 15.5) ** 2) ** 0.5
            if 9.6 <= d < 10.8: p[x, y] = ring + (255,)
            elif d < 9.6:
                p[x, y] = STEEL[1] + (255,)
                if abs(x - 15.5) < 7 and (y % 3 == 0) and d < 8.5: p[x, y] = STEEL[0] + (255,)   # the grate's slots
    for x, y in ((4, 4), (27, 4), (4, 27), (27, 27)): rect(p, x, y, x + 1, y + 1, HAZARD[0])
    return img

def bottom():
    img = Image.new("RGBA", (32, 32)); p = img.load()
    rect(p, 0, 0, 31, 31, STEEL[1])
    for i in range(32):
        p[i, 0] = p[i, 31] = p[0, i] = p[31, i] = STEEL[0] + (255,)
        if i % 4 == 0: rect(p, i, 2, i, 29, STEEL[0])
    return img

def casing():
    """A loose reactor block: a steel casing with hazard corners and the core symbol, waiting for seven more."""
    img = Image.new("RGBA", (16, 16)); p = img.load()
    rect(p, 0, 0, 15, 15, STEEL[2])
    rect(p, 0, 0, 15, 0, STEEL[4]); rect(p, 0, 0, 0, 15, STEEL[3]); rect(p, 0, 15, 15, 15, STEEL[0]); rect(p, 15, 0, 15, 15, STEEL[1])
    for x, y in ((1, 1), (2, 1), (1, 2), (14, 1), (13, 1), (14, 2), (1, 14), (2, 14), (1, 13), (14, 14), (13, 14), (14, 13)): p[x, y] = HAZARD[0] + (255,)
    for x in range(16):
        for y in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if 3.2 <= d < 4.4: p[x, y] = STEEL[0] + (255,)
            elif d < 3.2: p[x, y] = ((41, 120, 43) if d >= 1.6 else GOLD[2]) + (255,)
    return img

save(side(False), "block", "megalomania_reactor_side"); save(side(True), "block", "megalomania_reactor_side_on")
save(top(False), "block", "megalomania_reactor_top"); save(top(True), "block", "megalomania_reactor_top_on")
save(bottom(), "block", "megalomania_reactor_bottom"); save(casing(), "block", "megalomania_reactor")

# --- Nuclear waste: a small yellow drum with the trefoil, green sludge running over its lip ---
rows = ["................",
        "....OOOOOOOO....",
        "...OgGGgGgGGO...",
        "...OYgYYYYYyO...",
        "...OYYYgYYYyO...",
        "...OHHHHHHHHO...",
        "...OYYYKKYYyO...",
        "...OYKYKKYKyO...",
        "...OYKKYYKKyO...",
        "...OYYYKKYYyO...",
        "...OHHHHHHHHO...",
        "...OYYYYYYYyO...",
        "...OYYYYYYYyO...",
        "...OyyyyyyyyO...",
        "....OOOOOOOO....",
        "................"]
colours = {"O": (40, 34, 12), "Y": (232, 194, 30), "y": (176, 140, 16), "H": (120, 100, 20), "K": (28, 28, 28),
           "G": (120, 230, 70), "g": (60, 170, 40)}
img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
for y, row in enumerate(rows):
    for x, ch in enumerate(row):
        if ch in colours: p[x, y] = colours[ch] + (255,)
save(img, "item", "nuclear_waste")

# Previews (not copied into the mod): the items enlarged next to titanium's, and the formed reactor's faces.
names = [f"niobium_{n}" for n in TOOLS + ("helmet", "chestplate", "leggings", "boots", "ingot", "nugget")] + ["nuclear_waste"]
sheet = Image.new("RGBA", (len(names) * 100, 200), (110, 110, 110, 255))
for i, n in enumerate(names):
    sheet.alpha_composite(Image.open(os.path.join(HERE, "item", n + ".png")).resize((96, 96), Image.NEAREST), (i * 100, 0))
    src = os.path.join(UP2, "item", n.replace("niobium", "titanium") + ".png")
    if os.path.exists(src): sheet.alpha_composite(Image.open(src).convert("RGBA").resize((96, 96), Image.NEAREST), (i * 100, 100))
sheet.save(os.path.join(HERE, "preview_items.png"))
faces = ["megalomania_reactor_side", "megalomania_reactor_side_on", "megalomania_reactor_top", "megalomania_reactor_top_on", "megalomania_reactor_bottom"]
sheet = Image.new("RGBA", (len(faces) * 200 + 200, 192), (110, 110, 110, 255))
for i, n in enumerate(faces): sheet.alpha_composite(Image.open(os.path.join(HERE, "block", n + ".png")).resize((192, 192), Image.NEAREST), (i * 200, 0))
sheet.alpha_composite(Image.open(os.path.join(HERE, "block", "megalomania_reactor.png")).resize((96, 96), Image.NEAREST), (len(faces) * 200, 0))
sheet.alpha_composite(Image.open(os.path.join(HERE, "block", "niobium_block.png")).resize((96, 96), Image.NEAREST), (len(faces) * 200 + 100, 0))
sheet.alpha_composite(Image.open(os.path.join(HERE, "armor", "niobium_layer_1.png")).resize((192, 96), Image.NEAREST), (len(faces) * 200, 96))
sheet.save(os.path.join(HERE, "preview_reactor.png"))
print("ok")
