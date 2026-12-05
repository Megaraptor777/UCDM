"""Tech Update II assets: processor icons (16x16 chips, one colour scheme per tier), the Wi-Fi Router and Map Tracker
textures, and their block/item models, blockstates, recipes and loot. Run from anywhere: paths are absolute."""
import json, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "..", "src", "main", "resources")
A, D = os.path.join(RES, "assets", "ucdm"), os.path.join(RES, "data", "ucdm")

def dump(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f: json.dump(obj, f, indent=2); f.write("\n")
def shade(c, k): return tuple(max(0, min(255, int(v * k))) for v in c[:3]) + (255,)

# ---------------------------------------------------------------- processors
TIERS = {   # die colour, pin colour, core colour, core highlight
    "basic_processor": ((40, 92, 56), (196, 120, 70), (150, 156, 160), (210, 214, 218)),
    "advanced_processor": ((32, 64, 120), (230, 186, 60), (60, 200, 230), (190, 245, 255)),
    "elite_processor": ((30, 30, 36), (240, 196, 70), (240, 190, 50), (255, 250, 200)),
    "nexus_processor": ((44, 20, 70), (190, 196, 210), (160, 80, 255), (240, 220, 255)),
}
def chip(name, die, pins, core, glow):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for i in range(3, 13, 2):   # pins on all four sides
        for j in (1, 2): p[i, j] = shade(pins, 1.1); p[i, 15 - j] = shade(pins, 0.85); p[j, i] = shade(pins, 1.0); p[15 - j, i] = shade(pins, 0.9)
    for x in range(3, 13):
        for y in range(3, 13):
            edge = x in (3, 12) or y in (3, 12)
            p[x, y] = shade(die, 0.6 if edge else 1.05 - 0.25 * (x + y - 6) / 18)
    for x in range(5, 11):
        for y in range(5, 11):
            p[x, y] = shade(core, 1.15 - 0.35 * (x + y - 10) / 10)
    p[6, 6] = p[7, 6] = p[6, 7] = glow + (255,)
    for x, y in ((4, 4), (11, 4), (4, 11), (11, 11)): p[x, y] = shade(die, 1.4)
    if name == "nexus_processor":   # a violet eye glowing in the core, like the Drake's own
        for x, y in ((7, 8), (8, 8), (8, 7), (9, 8)): p[x, y] = (240, 220, 255, 255)
        p[8, 8] = (255, 255, 255, 255)
    if name == "elite_processor": p[9, 9] = (130, 230, 255, 255)
    img.save(os.path.join(HERE, name + ".png"))
for name, colours in TIERS.items():
    chip(name, *colours)
    dump(os.path.join(A, "models", "item", name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "ucdm:item/" + name}})

# ---------------------------------------------------------------- devices
def router_texture():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 255)); p = img.load()
    for x in range(10):
        for y in range(8): p[x, y] = shade((205, 210, 215), 1.0 - 0.1 * y / 7)                 # top of the case
        for y in range(8, 11): p[x, y] = shade((175, 182, 190), 0.95)                            # sides
        for y in range(11, 14): p[x, y] = shade((175, 182, 190), 0.9)                            # front panel
    for x in (2, 4, 6): p[x, 12] = (90, 220, 255, 255)                                            # status LEDs
    p[8, 12] = (120, 255, 140, 255)
    for x in range(10): p[x, 8] = shade((150, 156, 164), 1)
    for y in range(8): p[12, y] = (40, 44, 50, 255); p[13, y] = (60, 64, 70, 255)                # antennas
    p[12, 0] = p[13, 0] = (90, 220, 255, 255)
    img.save(os.path.join(HERE, "wifi_router.png"))
def tracker_texture():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 255)); p = img.load()
    for x in range(8):
        for y in range(8): p[x, y] = shade((120, 126, 134), 1.0 - 0.15 * y / 7)                 # base
    for x in range(8, 10):
        for y in range(8): p[x, y] = shade((150, 156, 164), 1.0 - 0.1 * y)                       # mast
    for x in range(10):
        for y in range(8, 14):
            r = ((x - 4.5) ** 2 + (y - 10.5) ** 2) ** 0.5
            p[x, y] = shade((225, 228, 232), 1.05 - r * 0.06) if r < 5.5 else (190, 194, 200, 255)  # dish
    p[4, 10] = p[5, 10] = p[4, 11] = p[5, 11] = (60, 64, 70, 255)
    p[12, 0] = p[13, 0] = p[12, 1] = p[13, 1] = (255, 70, 60, 255)                                # receiver light
    img.save(os.path.join(HERE, "map_tracker.png"))
router_texture(); tracker_texture()

def face(uv, texture="#t"): return {"uv": uv, "texture": texture}
def cube(frm, to, top, side, front=None):
    return {"from": frm, "to": to, "faces": {"up": face(top), "down": face(top), "north": face(front or side), "south": face(side), "east": face(side), "west": face(side)}}
router = {"parent": "minecraft:block/block", "textures": {"particle": "ucdm:block/wifi_router", "t": "ucdm:block/wifi_router"}, "elements": [
    cube([3, 0, 4], [13, 3, 12], [0, 0, 10, 8], [0, 8, 10, 11], [0, 11, 10, 14]),
    cube([4, 3, 10], [5, 9, 11], [12, 0, 13, 1], [12, 0, 13, 6]),
    cube([11, 3, 10], [12, 9, 11], [13, 0, 14, 1], [13, 0, 14, 6])]}
tracker = {"parent": "minecraft:block/block", "textures": {"particle": "ucdm:block/map_tracker", "t": "ucdm:block/map_tracker"}, "elements": [
    cube([4, 0, 4], [12, 2, 12], [0, 0, 8, 8], [0, 6, 8, 8]),
    cube([7, 2, 7], [9, 8, 9], [8, 0, 10, 2], [8, 0, 10, 6]),
    {"from": [3, 7, 6], "to": [13, 13, 7], "rotation": {"angle": 22.5, "axis": "x", "origin": [8, 8, 7]},
     "faces": {"north": face([0, 8, 10, 14]), "south": face([0, 8, 10, 14]), "up": face([0, 8, 10, 9]), "down": face([0, 13, 10, 14]),
               "east": face([0, 8, 1, 14]), "west": face([9, 8, 10, 14])}},
    cube([7.5, 10, 4], [8.5, 11, 6], [12, 0, 13, 1], [12, 0, 14, 2])]}
for name, model in (("wifi_router", router), ("map_tracker", tracker)):
    dump(os.path.join(A, "models", "block", name + ".json"), model)
    dump(os.path.join(A, "models", "item", name + ".json"), {"parent": "ucdm:block/" + name})
    dump(os.path.join(A, "blockstates", name + ".json"), {"variants": {f"facing={f}": {"model": "ucdm:block/" + name, **({"y": y} if y else {})}
                                                                    for f, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
    dump(os.path.join(D, "loot_table", "blocks", name + ".json"), {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "ucdm:" + name}],
                                                                                                         "conditions": [{"condition": "minecraft:survives_explosion"}]}]})

# ---------------------------------------------------------------- recipes
def shaped(name, pattern, key, category="redstone"):
    dump(os.path.join(D, "recipe", name + ".json"), {"type": "minecraft:crafting_shaped", "category": category, "pattern": pattern,
                                                     "key": {k: {"item": v} for k, v in key.items()}, "result": {"id": "ucdm:" + name, "count": 1}})
shaped("basic_processor", ["CRC", "RIR", "CRC"], {"C": "minecraft:copper_ingot", "R": "minecraft:redstone", "I": "minecraft:iron_ingot"})
shaped("advanced_processor", ["GQG", "QPQ", "GLG"], {"G": "minecraft:gold_ingot", "Q": "minecraft:quartz", "P": "ucdm:basic_processor", "L": "minecraft:lapis_lazuli"})
shaped("elite_processor", ["DAD", "EPE", "DRD"], {"D": "minecraft:diamond", "A": "minecraft:amethyst_shard", "E": "minecraft:emerald", "P": "ucdm:advanced_processor",
                                                  "R": "minecraft:redstone_block"})
shaped("wifi_router", [" E ", "IRI", "ICI"], {"E": "minecraft:ender_pearl", "I": "minecraft:iron_ingot", "R": "minecraft:redstone", "C": "minecraft:comparator"})
shaped("map_tracker", ["GMG", " I ", "IRI"], {"G": "minecraft:glass_pane", "M": "minecraft:map", "I": "minecraft:iron_ingot", "R": "minecraft:redstone"})

# Mined with a pickaxe.
tag = os.path.join(RES, "data", "minecraft", "tags", "block", "mineable", "pickaxe.json")
data = json.load(open(tag, encoding="utf-8")) if os.path.exists(tag) else {"values": []}
for name in ("ucdm:wifi_router", "ucdm:map_tracker"):
    if name not in data["values"]: data["values"].append(name)
dump(tag, data)
print("ok")
