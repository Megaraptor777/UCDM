"""Monster Update XI (Swamp): builds the model drawn here from the author's picture (the Gigahorn) and the
Tattletoad's clothes, as .bbmodel files with their textures embedded (Recursos/monster11/modelos), and saves
the textures used by the game (Recursos/monster11/*.png).

- Gigahorn: a purple insect-lizard on four legs, chitin in segments across its back, a row of grey spikes along it, a
  tall grey nasal horn in the shape of a "t" rising from its snout, a black stripe of a mouth and white claws.
(The Terrachio is the author's own model, in Recursos/monster11/modelos; ../monster6/exportar_modelos.py exports it.)
- Tattletoad's clothes, worn over its main outfit: the fisher's straw hat and leather vest, the merchant's mantle,
  cape and bag, and the warrior's turtle-shell helmet and pauldrons. They share the Tattletoad's bones.
Textures are flat colours, per-face shading and regular patterns only (no noise), like the other generated models.
Run with:  python Recursos/monster11/construir_modelos.py
"""
import os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster6"))
from construtor import Model, SHADE, mul, mix, flat, stone, plates

def edge(x, y, rect, k=0.84):
    u, v, w, h = rect
    return k if x in (u, u + w - 1) or y in (v, v + h - 1) else 1

# --- Gigahorn ---
PURPLE, PURPLE_LINE, PURPLE_LIGHT = (96, 42, 156), (76, 32, 126), (112, 56, 172)
GREY, WHITE, BLACK = (196, 196, 202), (238, 238, 232), (16, 12, 20)

def segments(base, line, light, step=3):
    """Chitin in segments across the length of the body: on the sides and the top, a dark seam every few pixels along
    the creature (front to back), and a lit row just behind each seam."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                i, j = x - u, y - v
                along = i if face in ("east", "west") else j if face in ("up", "down") else None
                c = base
                if along is not None:
                    if along % step == 0: c = line
                    elif along % step == 1: c = light
                p[x, y] = mul(c, k * edge(x, y, rect)) + (255,)
    return paint

def gigahorn_head(p, face, rect, e):
    """The head: chitin, a black stripe of a mouth all round the snout, and a black eye with a white glint."""
    flat(PURPLE, PURPLE_LIGHT)(p, face, rect, e)
    u, v, w, h = rect
    k = SHADE[face]
    if face == "north":
        for x in range(u, u + w): p[x, v + 3] = mul(BLACK, k) + (255,)
    if face in ("east", "west"):
        for i in range(int(w * 0.7)):
            x = u + w - 1 - i if face == "east" else u + i   # from the front edge back
            p[x, v + 3] = mul(BLACK, k) + (255,)
        ex = u + w - 4 if face == "east" else u + 2
        for dx in range(2):
            for dy in range(2): p[ex + dx, v + 1 + dy] = BLACK + (255,)
        p[ex + (0 if face == "east" else 1), v + 1] = WHITE + (255,)

def build_gigahorn():
    m = Model("gigahorn", 64, 64)
    body = m.group("body", (0, 11, 2))
    m.cube(body, (-3, 8, -4), (3, 14, 8), "chitin", name="torso")
    m.cube(body, (-2.5, 9.5, -7), (2.5, 13.5, -4), "chitin", name="neck")
    for z in (-2, 1, 4, 7): m.cube(body, (-1, 14, z), (1, 16, z + 1), "spike", name="spike")
    head = m.group("head", (0, 12, -6))
    m.cube(head, (-3, 10, -15), (3, 15, -6), "head", name="skull")
    m.cube(head, (-2, 15, -11), (2, 17, -7), "horn", name="horn_base")
    m.cube(head, (-1, 17, -10), (1, 32, -8), "horn", name="horn")
    m.cube(head, (-1, 29, -8), (1, 31, -2), "horn", name="horn_top")
    m.cube(head, (-1, 23, -8), (1, 25, -5), "horn", name="horn_middle")
    m.cube(head, (-1, 15, -7), (1, 16, -6), "spike", name="crest")
    tail = m.group("tail", (0, 12, 8), parent=body)
    m.cube(tail, (-2, 10, 8), (2, 13, 15), "chitin", name="tail")
    tail2 = m.group("tail2", (0, 11, 15), parent=tail)
    m.cube(tail2, (-1, 10, 15), (1, 12, 22), "chitin", name="tail_tip")
    for name, s, front in (("leg1", 1, True), ("leg2", -1, True), ("leg3", 1, False), ("leg4", -1, False)):
        def x(a, b): return (min(a * s, b * s), max(a * s, b * s))
        if front:
            g = m.group(name, (3 * s, 9, -2))
            xa, xb = x(2, 4)
            m.cube(g, (xa, 1, -3), (xb, 9, -1), "leg", name="shin")
            m.cube(g, (xa, 0, -4), (xb, 1, -1), "claw", name="claws")
        else:
            g = m.group(name, (3.5 * s, 10, 6))
            xa, xb = x(2, 5); xc, xd = x(2.5, 4.5)
            m.cube(g, (xa, 4, 4), (xb, 10, 8), "chitin", name="thigh")
            m.cube(g, (round(xc - 0.5), 1, 5), (round(xc - 0.5) + 2, 4, 7), "leg", name="shin")
            m.cube(g, (round(xc - 0.5), 0, 4), (round(xc - 0.5) + 2, 1, 7), "claw", name="claws")
    m.pack()
    tex = m.paint({"chitin": segments(PURPLE, PURPLE_LINE, PURPLE_LIGHT), "head": gigahorn_head, "leg": flat(PURPLE, PURPLE_LIGHT),
                   "horn": flat(GREY, (226, 226, 230)), "spike": flat((172, 172, 180)), "claw": flat(WHITE)})
    return m, tex

# --- Tattletoad's clothes ---
STRAW, STRAW_DARK, RIBBON = (218, 184, 100), (178, 142, 66), (150, 36, 30)
LEATHER, LEATHER_DARK = (122, 86, 48), (88, 60, 32)
CLOTH, CLOTH_DARK, GOLD = (118, 38, 40), (84, 24, 28), (214, 170, 62)
SHELL, SHELL_LINE, SHELL_LIGHT = (72, 122, 52), (40, 76, 30), (104, 158, 72)

def straw(band=False):
    """Woven straw: a regular weave of light and dark pixels; the crown has a red ribbon round its base."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                c = STRAW_DARK if (x - u + y - v) % 2 == 0 and (x - u) % 2 == 0 else STRAW
                if band and face not in ("up", "down") and y == v + h - 1: c = RIBBON
                p[x, y] = mul(c, k * edge(x, y, rect, 0.88)) + (255,)
    return paint

def vest(p, face, rect, e):
    """A leather vest, open in front: the two middle columns of the front stay empty, and it has no top or bottom."""
    u, v, w, h = rect
    if face in ("up", "down"): return
    k = SHADE[face]
    for x in range(u, u + w):
        for y in range(v, v + h):
            i = x - u
            if face == "north" and w // 2 - 1 <= i <= w // 2: continue
            c = LEATHER
            if face == "north" and i in (w // 2 - 2, w // 2 + 1): c = LEATHER_DARK   # the opening's hem
            if y == v + h - 1: c = LEATHER_DARK
            if face == "north" and y == v + 3 and i == w // 2 - 2: c = GOLD   # a button
            p[x, y] = mul(c, k) + (255,)

def cloth(trim=True):
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                c = CLOTH_DARK if (x - u) % 3 == 2 and face not in ("up", "down") else CLOTH
                if trim and face not in ("up", "down") and y == v + h - 1: c = GOLD
                p[x, y] = mul(c, k * edge(x, y, rect, 0.9)) + (255,)
    return paint

def bag(p, face, rect, e):
    u, v, w, h = rect
    k = SHADE[face]
    for x in range(u, u + w):
        for y in range(v, v + h):
            c = LEATHER_DARK if y - v < 2 and face not in ("up", "down") else LEATHER
            if face == "south" and x == u + w // 2 and y == v + 2: c = GOLD   # the buckle on the flap
            p[x, y] = mul(c, k * edge(x, y, rect)) + (255,)

def build_clothes():
    m = Model("tattletoad_clothes", 64, 64)
    head = m.group("head", (0, 16, 1))
    hat = m.group("hat", (0, 24, 0), parent=head)
    m.cube(hat, (-7, 24, -6), (7, 25, 7), "brim", name="brim")
    m.cube(hat, (-3, 25, -2), (3, 28, 4), "crown", name="crown")
    helmet = m.group("helmet", (0, 21, 0), parent=head)
    m.cube(helmet, (-6, 21, -5), (6, 22, 4), "shell", name="shell")
    m.cube(helmet, (-1, 22, -4), (1, 24, 4), "shell", name="ridge")
    m.cube(helmet, (-6, 17, 3), (6, 21, 4), "shell", name="nape")
    body = m.group("body", (0, 12, 0))
    vest_group = m.group("vest", (0, 12, 0), parent=body)
    e = m.cube(vest_group, (-3, 9, -2), (3, 16, 3), "vest", name="vest"); e["inflate"] = 0.35
    mantle = m.group("mantle", (0, 15, 0), parent=body)
    m.cube(mantle, (-6, 13, -3), (6, 16, 4), "mantle", name="mantle")
    m.cube(mantle, (-5, 3, 4), (5, 13, 5), "cape", name="cape")
    m.cube(mantle, (-3, 7, 5), (3, 12, 8), "bag", name="bag")
    for name, s in (("arm1", 1), ("arm2", -1)):
        arm = m.group(name, (3 * s, 14, 0))
        pad = m.group("pauldron" + name[-1], (3 * s, 14, 0), parent=arm)
        m.cube(pad, (2 if s > 0 else -6, 13, -2), (6 if s > 0 else -2, 17, 3), "shell", name="pauldron")
    m.pack()
    tex = m.paint({"brim": straw(), "crown": straw(True), "vest": vest, "mantle": cloth(False), "cape": cloth(), "bag": bag,
                   "shell": plates(SHELL, SHELL_LINE, SHELL_LIGHT, cell=4)})
    return m, tex

if __name__ == "__main__":
    for build in (build_gigahorn, build_clothes):
        m, tex = build()
        m.save(os.path.join(HERE, "modelos", m.name + ".bbmodel"), tex)
        tex.save(os.path.join(HERE, "originais", m.name + ".png"))
        print("ok", m.name)
    from PIL import Image
