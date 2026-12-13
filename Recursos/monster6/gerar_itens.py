"""Monster Update VI: item textures and spawn eggs.

- Anker club fragment and Stonestake horn shard (redrawn in 0.32.0, curved with growth rings): drawn pixel by pixel.
- The Anker Mace and the grappling hook launcher are made by gerar_gancho.py.
- Spawn eggs: the mod's egg shape (Recursos/bogaras_spawn_egg.png) in each creature's colours.

Usage: python Recursos/monster6/gerar_itens.py <minecraft resources jar>
Writes into itens/ next to this script; the build copies them into the mod. Always the same result.
"""
import colorsys, io, os, sys, zipfile
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import melhorar_texturas as m4
m4.HERE = HERE
OUT = os.path.join(HERE, "itens")
os.makedirs(OUT, exist_ok=True)

def mace(jar):
    im = Image.open(io.BytesIO(zipfile.ZipFile(jar).read("assets/minecraft/textures/item/mace.png"))).convert("RGBA"); p = im.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = p[x, y]
            if not a or x + y < 13: continue   # the handle (the lower-left diagonal) keeps its colours
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            nr, ng, nb = colorsys.hsv_to_rgb(0.2, 0.55, min(1, v * 0.95 + 0.05))
            p[x, y] = (round(nr * 255), round(ng * 255), round(nb * 255), a)
    im.save(os.path.join(OUT, "anker_mace.png"))

def draw(rows, palette, name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": p[x, y] = palette[c] + (255,)
    img.save(os.path.join(OUT, name + ".png"))

FRAGMENT = [
    "................",
    "................",
    ".....oooo.......",
    "....oLLLGoo.....",
    "...oLGGGGGGo....",
    "..oLGGdGGGGGo...",
    "..oGGGdGGGLGGo..",
    "..oGddddGGGGGo..",
    "...oGGGdGGGddo..",
    "...oGGGGdddGGo..",
    "....oGGGGGGGo...",
    ".....ooGGGGo....",
    ".......oooo.....",
    "................",
    "................",
    "................",
]
HORN = [   # a curved horn broken off at the base: growth rings across it, a pale tip, a jagged stump
    "................",
    "...........oo...",
    "..........oWLo..",
    "..........oLLo..",
    ".........oLGLo..",
    "........oLGRdo..",
    ".......oLGRGdo..",
    "......oLGRGdo...",
    ".....oLGRGGdo...",
    "....oLGRGGddo...",
    "....oGRGGddo....",
    "...oGRGGdddo....",
    "...okbGddkko....",
    "...okbkbkko.....",
    "....o.okoo......",
    "................",
]
HOOK = [
    "................",
    "....oL....oL....",
    "....oLo..oLo....",
    ".....oLooLo.....",
    "......oLLo......",
    ".......oL.......",
    ".......oG.......",
    ".......rr.......",
    "......rR........",
    ".....rR.........",
    "....rR..........",
    "...rR...........",
    "..rR............",
    "..R.............",
    "................",
    "................",
]

if __name__ == "__main__":
    olive = {"o": (54, 66, 26), "G": (120, 134, 62), "L": (156, 170, 90), "d": (80, 92, 40)}
    draw(FRAGMENT, olive, "anker_club_fragment")
    grey = {"o": (58, 56, 62), "W": (238, 236, 230), "L": (206, 204, 200), "G": (160, 158, 156), "R": (128, 126, 128), "d": (110, 108, 112),
            "b": (96, 88, 84), "k": (72, 66, 64)}
    draw(HORN, grey, "stonestake_horn_shard")
    m4.egg("anker", (112, 130, 50), (50, 60, 34), lambda x, y: (x + y) % 5 == 0 or y <= 3 and x % 3 == 0)
    m4.egg("stonestake", (134, 134, 140), (178, 178, 184), lambda x, y: (x % 4 == 0) != (y % 4 == 0) and (x + y) % 2 == 0)
    print("ok")
