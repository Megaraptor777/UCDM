"""Monster Update VI: the Anker Mace's all-green texture and the Grappling Hook as a 3D launcher.

- anker_mace.png: Minecraft's mace (a Mojang texture) entirely in the olive green of an Anker's club: the head
  in the club's stone tones and the handle in darker olive. None of the mace's blue or grey is left.
- The grappling hook is a 3D item model: a grapple gun with a dark iron body and barrel, a grip and stock wrapped in
  leather, a drum of rope under the barrel and the hook of Stonestake horn loaded at the muzzle (gone from the muzzle
  while the hook is out: the item's "ucdm:launched" property). Its texture, grappling_hook_gun.png, is a 16x16 sheet
  of material swatches drawn pixel by pixel.

Usage: python Recursos/monster6/gerar_gancho.py <minecraft resources jar>
Writes the textures into itens/ next to this script and the models into src/main/resources/assets/ucdm/models/item.
"""
import colorsys, io, json, os, sys, zipfile
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
ITEMS = os.path.join(HERE, "itens")
MODELS = os.path.join(HERE, "..", "..", "src", "main", "resources", "assets", "ucdm", "models", "item")

def mace(jar):
    im = Image.open(io.BytesIO(zipfile.ZipFile(jar).read("assets/minecraft/textures/item/mace.png"))).convert("RGBA"); p = im.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = p[x, y]
            if not a: continue
            v = max(r, g, b) / 255
            handle = x + y < 13
            # olive throughout: the head as the club's stone, the handle darker
            h, s, value = (0.2, 0.55, min(1, v * 0.95 + 0.05)) if not handle else (0.19, 0.6, min(1, v * 0.75 + 0.06))
            nr, ng, nb = colorsys.hsv_to_rgb(h, s, value)
            p[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    im.save(os.path.join(ITEMS, "anker_mace.png"))

# --- the launcher's texture: four 8x8 swatches ---
METAL, HORN, ROPE, LEATHER = (0, 0), (8, 0), (0, 8), (8, 8)
def gun_texture():
    img = Image.new("RGBA", (16, 16)); p = img.load()
    for y in range(8):
        for x in range(8):
            # iron: dark, with a lighter rivet line and a bright edge on top
            p[x, y] = (88, 92, 100, 255) if y == 0 else (52, 55, 62, 255) if y == 7 else (150, 154, 162, 255) if (x == 2 and y % 3 == 1) else (70, 74, 82, 255)
            # horn: pale grey stone, faint bands
            p[8 + x, y] = (204, 204, 210, 255) if y % 3 == 0 else (172, 172, 180, 255) if x not in (0, 7) else (140, 140, 148, 255)
            # rope: tan with darker twists on the diagonal
            p[x, 8 + y] = (122, 90, 56, 255) if (x + y) % 3 == 0 else (164, 126, 82, 255)
            # leather: brown with a stitched line
            p[8 + x, 8 + y] = (196, 168, 120, 255) if (x == 3 and y % 2 == 0) else (96, 62, 38, 255) if y not in (0, 7) else (70, 44, 26, 255)
    img.save(os.path.join(ITEMS, "grappling_hook_gun.png"))

def faces(swatch):
    u, v = swatch
    uv = [u, v, u + 8, v + 8]
    return {f: {"uv": [c / 1 for c in uv], "texture": "#gun"} for f in ("north", "south", "east", "west", "up", "down")}

def box(frm, to, swatch, rotation=None):
    e = {"from": frm, "to": to, "faces": faces(swatch)}
    if rotation: e["rotation"] = rotation
    return e

def model(loaded):
    # Built along Z: the muzzle at the front (z = 0), the stock at the back (z = 16); x is the width, y the height.
    els = [
        box([7, 8, 3], [9, 11, 13], METAL),                      # the body
        box([7.25, 8.5, 0.5], [8.75, 10.5, 3], METAL),           # the barrel
        box([6.5, 8.25, 2.5], [9.5, 10.75, 3.5], METAL),         # a ring at the barrel's base
        box([7.5, 11, 8], [8.5, 12, 10], METAL),                 # the sight
        box([6.5, 6, 5], [9.5, 8, 9], ROPE),                     # the rope drum under the barrel
        box([7.25, 3, 10], [8.75, 8, 12], LEATHER, {"angle": -22.5, "axis": "x", "origin": [8, 8, 11]}),   # the grip, raked back
        box([7.5, 6, 8.5], [8.5, 7, 10], METAL),                 # the trigger guard
        box([7.25, 7.5, 13], [8.75, 10.5, 16], LEATHER),         # the stock
    ]
    if loaded:   # the hook of Stonestake horn in the muzzle: a shaft and two barbs
        els += [
            box([7.5, 9, -1.5], [8.5, 10, 0.5], HORN),
            box([7.5, 10, -2], [8.5, 12, -1], HORN, {"angle": 22.5, "axis": "x", "origin": [8, 10, -1.5]}),
            box([7.5, 7, -2], [8.5, 9, -1], HORN, {"angle": -22.5, "axis": "x", "origin": [8, 9, -1.5]}),
        ]
    return els

DISPLAY = {
    # In third person the hand turns the item so that its up is the way the player faces: tipping the model 90 degrees
    # forward lays the barrel along it, pointing ahead.
    "thirdperson_righthand": {"rotation": [90, 0, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    "thirdperson_lefthand": {"rotation": [90, 0, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
    "firstperson_righthand": {"rotation": [0, -4, 0], "translation": [-1, 2, -2], "scale": [0.6, 0.6, 0.6]},
    "firstperson_lefthand": {"rotation": [0, 4, 0], "translation": [1, 2, -2], "scale": [0.6, 0.6, 0.6]},
    "gui": {"rotation": [20, -135, 0], "translation": [0, -1, 0], "scale": [1.05, 1.05, 1.05]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "fixed": {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 10, 0], "scale": [1, 1, 1]},
}

if __name__ == "__main__":
    os.makedirs(ITEMS, exist_ok=True)
    mace(sys.argv[1])
    gun_texture()
    base = {"textures": {"gun": "ucdm:item/grappling_hook_gun", "particle": "ucdm:item/grappling_hook_gun"}, "display": DISPLAY}
    launched = dict(base, elements=model(False))
    loaded = dict(base, elements=model(True), overrides=[{"predicate": {"ucdm:launched": 1}, "model": "ucdm:item/grappling_hook_launched"}])
    for name, data in (("grappling_hook", loaded), ("grappling_hook_launched", launched)):
        open(os.path.join(MODELS, name + ".json"), "w", encoding="utf-8", newline="\n").write(json.dumps(data, indent=1) + "\n")
    print("ok")
