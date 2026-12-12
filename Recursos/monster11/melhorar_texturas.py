"""Monster Update XI (Swamp): improves the author's textures (Recursos/monster11/originais, taken from the .bbmodel
files) without moving any UV and without noise, copies the built ones (construir_modelos.py), and draws the eggs and
items.

Each face of each cube (box UV) gets a little lighter at the top and darker at the bottom, with darker edges; eyes,
black lines and pure colours stay as drawn. Then a regular detail per creature:
- Tattletoad: rounded darker spots on the green skin, in staggered rows;
- Turcrab: lighter ridges across the orange carapace, and fine dots on the blue underside;
- Lushzard: small scales in a checker on the grey hide, and lighter drips under the moss.
The Lushzard's chest flower glows in the dark, like the lush caves it lives in.

Items (drawn here, pixel by pixel): purple chitin, the Gigahorn's nasal horn, and a piece of Turcrab
carapace; and the five spawn eggs (the egg's outline is the one already used by the mod's other eggs).
Run with:  python Recursos/monster11/melhorar_texturas.py   (after construir_modelos.py)
"""
import json, os, shutil
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
SHADE = {"up": 1.1, "down": 0.74, "north": 1.0, "south": 0.95, "east": 0.9, "west": 0.9}

def clamp(c): return tuple(max(0, min(255, int(round(v)))) for v in c)
def mul(c, k): return clamp((c[0] * k, c[1] * k, c[2] * k))
def mix(a, b, t): return clamp(tuple(a[i] + (b[i] - a[i]) * t for i in range(3)))
def special(c): return c == (0, 0, 0) or c == (255, 255, 255) or max(c) == 255

def faces(e):
    frm, to = e["from"], e["to"]
    w, h, d = (int(round(abs(to[i] - frm[i]))) for i in range(3))
    u, v = e.get("uv_offset", [0, 0])
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "east": (u, v + d, d, h), "north": (u + d, v + d, w, h),
            "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}

def enhance(name, detail=None):
    d = json.load(open(os.path.join(HERE, "modelos", name + ".bbmodel"), encoding="utf-8"))
    src = Image.open(os.path.join(HERE, "originais", name + ".png")).convert("RGBA")
    out = src.copy(); p, s = out.load(), src.load()
    W, H = src.size
    k = W // d["resolution"]["width"]   # the Turcrab's texture has two pixels per UV unit
    done = set()
    for e in d["elements"]:
        for face, (u, v, w, h) in faces(e).items():
            u, v, w, h = u * k, v * k, w * k, h * k
            if w <= 0 or h <= 0 or (u, v, w, h) in done: continue
            done.add((u, v, w, h))
            for x in range(u, min(u + w, W)):
                for y in range(v, min(v + h, H)):
                    c = s[x, y]
                    if c[3] == 0 or special(c[:3]): continue
                    t = (y - v) / max(1, h - 1)
                    f = SHADE[face] * (1.06 - 0.12 * t if face not in ("up", "down") else 1)
                    if x < u + k or x >= u + w - k or y < v + k or y >= v + h - k: f *= 0.88
                    p[x, y] = mul(c[:3], f) + (255,)
            if detail: detail(p, s, face, (u, v, min(w, W - u), min(h, H - v)), k)
    return out

def toad_spots(p, s, face, rect, k):
    """Rounded spots (a plus of five pixels) on the green, in staggered rows, never on the belly."""
    u, v, w, h = rect
    if face == "down": return
    for x in range(u, u + w):
        for y in range(v, v + h):
            i, j = x - u, y - v
            centre = lambda a, b: a % 6 == 2 and b % 6 == (2 if (a // 6) % 2 == 0 else 5)
            spot = centre(i, j) or centre(i - 1, j) or centre(i + 1, j) or centre(i, j - 1) or centre(i, j + 1)
            if spot and s[x, y][:3] in ((64, 123, 84), (53, 102, 70)): p[x, y] = mul(p[x, y][:3], 0.84) + (255,)

def crab_ridges(p, s, face, rect, k):
    u, v, w, h = rect
    for x in range(u, u + w):
        for y in range(v, v + h):
            c, i, j = s[x, y][:3], (x - u) // k, (y - v) // k
            if c == (211, 95, 33) and face != "down" and j % 3 == 1 and (y - v) % k == 0: p[x, y] = mix(p[x, y][:3], (245, 150, 80), 0.45) + (255,)
            elif c == (52, 75, 126) and (x - u) % 4 == 1 and (y - v) % 4 == 1: p[x, y] = mul(p[x, y][:3], 0.82) + (255,)

def lizard_scales(p, s, face, rect, k):
    u, v, w, h = rect
    for x in range(u, u + w):
        for y in range(v, v + h):
            c, i, j = s[x, y][:3], x - u, y - v
            if c == (58, 58, 58) and face != "down" and i % 2 == 0 and j % 2 == 0 and ((i // 2) + (j // 2)) % 2 == 0:
                p[x, y] = mul(p[x, y][:3], 0.86) + (255,)
            elif c == (0, 124, 49) and j % 2 == 1: p[x, y] = mix(p[x, y][:3], (60, 170, 80), 0.3) + (255,)

FLOWER = ((189, 85, 197), (188, 77, 197))
def lushzard_glow(src):
    """The flower on its chest: the petals and the white heart they surround."""
    out = Image.new("RGBA", src.size, (0, 0, 0, 0)); s = src.load()
    for x in range(src.width):
        for y in range(src.height):
            c = s[x, y][:3]
            near = any(0 <= x + dx < src.width and 0 <= y + dy < src.height and s[x + dx, y + dy][:3] in FLOWER for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if c in FLOWER or (c == (255, 255, 255) and near): out.putpixel((x, y), s[x, y])
    return out

# --- items ---
def terrachio_glow(src):
    """The Terrachio's eyes (the red pixels of the author's texture) glow in the dark."""
    out = Image.new("RGBA", src.size, (0, 0, 0, 0))
    for x in range(src.width):
        for y in range(src.height):
            c = src.getpixel((x, y))
            if c[3] and c[0] > 150 and c[1] < 60 and c[2] < 60: out.putpixel((x, y), c)
    return out

def item(rows, palette, name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": p[x, y] = palette[c] + (255,)
    img.save(os.path.join(HERE, "itens", name + ".png"))

CHITIN = [
    "................",
    "................",
    ".....oooooo.....",
    "...ooLLLLLLoo...",
    "..oLLPPPPPPLLo..",
    "..oPPdPPPPdPPo..",
    ".oLLLLLLLLLLLLo.",
    ".oPPPPPPPPPPPPo.",
    ".oPPdPPPPPPdPPo.",
    ".oLLLLLLLLLLLLo.",
    "..oPPPPPPPPPPo..",
    "..oPPdPPPPdPPo..",
    "...ooPPPPPPoo...",
    ".....oooooo.....",
    "................",
    "................"]
HORN = [
    "................",
    "....oo..........",
    "...oLLo.........",
    "...oLGooooo.....",
    "...oLGLLLLGo....",
    "...oLGooooo.....",
    "...oLGo.........",
    "...oLGooo.......",
    "...oLGLLGo......",
    "...oLGooo.......",
    "...oLGGo........",
    "..oLLGGGo.......",
    "..oLGGGGdo......",
    "..oooooooo......",
    "................",
    "................"]
CARAPACE = [
    "................",
    "................",
    "................",
    "......oooo......",
    "....ooLLLLoo....",
    "...oLLOOOOLLo...",
    "..oLOOOdOOOOLo..",
    "..oLLLLLLLLLLo..",
    ".oOOOOOOOOOOOOo.",
    ".oOOdOOOOOOdOOo.",
    ".oLLLLLLLLLLLLo.",
    "..oOOOOOOOOOOo..",
    "...ooOOdOOOoo...",
    ".....oooooo.....",
    "................",
    "................"]

def egg(name, shell, spots, pattern):
    shape = Image.open(os.path.join(HERE, "..", "bogaras_spawn_egg.png")).convert("RGBA"); s = shape.load()
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for x in range(16):
        for y in range(16):
            if s[x, y][3] == 0: continue
            border = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or s[x + dx, y + dy][3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            c = mul(shell, 0.6) if border else mul(shell, 1.12 - 0.3 * (x + y) / 30)
            if not border and pattern(x, y): c = spots
            p[x, y] = c + (255,)
    img.save(os.path.join(HERE, "itens", name + "_spawn_egg.png"))

if __name__ == "__main__":
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    enhance("tattletoad", toad_spots).save(os.path.join(HERE, "tattletoad.png"))
    enhance("turcrab", crab_ridges).save(os.path.join(HERE, "turcrab.png"))
    enhance("lushzard", lizard_scales).save(os.path.join(HERE, "lushzard.png"))
    lushzard_glow(Image.open(os.path.join(HERE, "originais", "lushzard.png")).convert("RGBA")).save(os.path.join(HERE, "lushzard_glow.png"))
    enhance("terrachio").save(os.path.join(HERE, "terrachio.png"))
    terrachio_glow(Image.open(os.path.join(HERE, "originais", "terrachio.png")).convert("RGBA")).save(os.path.join(HERE, "terrachio_glow.png"))
    for built in ("gigahorn", "tattletoad_clothes"):
        shutil.copy(os.path.join(HERE, "originais", built + ".png"), os.path.join(HERE, built + ".png"))
    item(CHITIN, {"o": (44, 16, 74), "L": (150, 92, 206), "P": (104, 48, 164), "d": (74, 30, 120)}, "purple_chitin")
    item(HORN, {"o": (70, 70, 78), "L": (238, 238, 242), "G": (190, 190, 198), "d": (140, 140, 150)}, "gigahorn_horn")
    item(CARAPACE, {"o": (110, 44, 12), "L": (246, 150, 84), "O": (211, 95, 33), "d": (160, 64, 20)}, "turcrab_carapace")
    egg("gigahorn", (96, 42, 156), (200, 200, 206), lambda x, y: (x + 2 * y) % 6 == 0)
    egg("lushzard", (58, 58, 58), (0, 150, 60), lambda x, y: y <= 5 or (x * 3 + y) % 8 == 0)
    egg("tattletoad", (64, 123, 84), (72, 88, 136), lambda x, y: y >= 10 or (x + y) % 7 == 0)
    egg("terrachio", (92, 76, 60), (232, 24, 20), lambda x, y: y == 6 and x in (5, 6, 9, 10))
    egg("turcrab", (211, 95, 33), (52, 75, 126), lambda x, y: y >= 11 or (x - y) % 6 == 0)
    print("ok")
