"""Pyrotitan: gera o modelo (Blockbench, UV em caixa), as texturas e o modelo Java.

Um minotauro alado de pele vermelha, chifres pretos curvados para baixo e asas de dragão, desenhado do zero a partir da
referência enviada pelo autor e das proporções do modelo antigo (que tinha 296 px e virou 84 px aqui, desenhado em
escala 3 pelo renderizador, um pouco maior que a Mater Natura Gaia).

Saídas (todas nesta pasta, menos o modelo Java):
- Pyrotitan.bbmodel: o modelo com a textura comum embutida, editável no Blockbench;
- pyrotitan.png, pyrotitan_blue.png, pyrotitan_green.png, pyrotitan_black.png: a pele em cada cor de fogo;
- pyrotitan_eyes.png e pyrotitan_veins1..3.png: máscaras brancas de brilho (olhos e narinas; veios de magma que
  surgem em três estágios conforme ele perde vida), tingidas pelo renderizador com a cor do fogo;
- itens/pyrotitan_spawn_egg.png (o Orbe Caótico sai de gerar_orbe.py);
- src/main/java/net/megonha/ucdm/client/PyrotitanModel.java, a partir de modelo.java.txt.

Só padrões regulares, nunca ruído. Rode com:  python Recursos/pyrotitan/gerar_modelo.py
"""
import math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, os.path.join(HERE, "..", "monster6"))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
from construtor import Model, SHADE, mul, mix, clamp   # noqa: E402
import bb2java   # noqa: E402

PALETTES = {
    "": dict(skin=(196, 44, 36), dark=(128, 24, 22), light=(232, 96, 74), membrane=(150, 28, 30), vein=(96, 14, 16)),
    "_blue": dict(skin=(150, 48, 104), dark=(94, 26, 70), light=(194, 96, 156), membrane=(112, 30, 92), vein=(68, 14, 58)),
    "_green": dict(skin=(116, 30, 42), dark=(70, 16, 26), light=(158, 62, 70), membrane=(86, 22, 32), vein=(50, 10, 18)),
    "_black": dict(skin=(54, 46, 50), dark=(28, 22, 26), light=(88, 78, 84), membrane=(42, 32, 36), vein=(22, 16, 18)),
}
HORN, HORN_TIP, HOOF, BONE, CLOTH, TUFT = (62, 56, 58), (18, 16, 18), (34, 30, 32), (74, 40, 38), (72, 46, 40), (40, 22, 22)
EYE = (255, 214, 96)

# ---------------------------------------------------------------- geometry
def build():
    m = Model("pyrotitan", 256, 128)
    def c(parent, frm, to, role, meta=None, rotation=(0, 0, 0), origin=None, name="cube"):
        e = m.cube(parent, frm, to, role, rotation, origin, name)
        e["_meta"] = meta
        return e
    body = m.group("body", (0, 32, 0))
    c(body, (-9, 30, -5), (9, 37, 6), "skin", {"region": "waist", "stage": 3}, name="waist")
    c(body, (-9.5, 37, -5.5), (9.5, 48, 5.5), "skin", {"region": "abs", "stage": 1}, name="abdomen")
    c(body, (-13, 48, -7), (13, 61, 6), "skin", {"region": "chest", "stage": 1}, name="chest")
    c(body, (-8, 61, -3), (8, 65, 5), "skin", {"region": "neck", "stage": 3}, name="neck")
    front = m.group("cloth_front", (0, 32, -6), parent=body)
    c(front, (-6, 18, -6.5), (6, 32, -5.5), "cloth", name="cloth")
    back = m.group("cloth_back", (0, 32, 6), parent=body)
    c(back, (-7, 20, 5.5), (7, 32, 6.5), "cloth", name="cloth")

    head = m.group("head", (0, 63, -4), parent=body)
    c(head, (-6, 64, -11), (6, 76, 0), "skin", {"region": "skull", "stage": 3}, name="skull")
    c(head, (-6.5, 72, -12), (6.5, 75, -10), "skin", {"region": "brow"}, name="brow")
    c(head, (-5, 63, -17), (5, 70, -11), "skin", {"region": "snout"}, name="snout")
    c(head, (-4, 64, -18), (4, 68, -17), "skin", {"region": "nose"}, name="nose")
    jaw = m.group("jaw", (0, 64, -8), parent=head)
    c(jaw, (-4.5, 61, -16), (4.5, 64, -8), "skin", {"region": "jaw"}, name="jaw")
    for side in (1, -1):
        sx = lambda a, b: (min(a * side, b * side), max(a * side, b * side))
        # No two faces may share a plane where both show (the mob is drawn without back-face culling, and coinciding
        # faces fight and flicker): the ear sinks half a pixel into the skull, under the horn instead of inside it.
        x0, x1 = sx(5.5, 9.5)
        c(head, (x0, 68, -6), (x1, 70, -3), "skin", {"region": "ear"}, name="ear")
        # The horns: four segments in a straight line outwards, each hinged to the last, curled down and forward.
        names = ("horn1", "horn2", "horn3", "horn4") if side > 0 else ("horn5", "horn6", "horn7", "horn8")
        segs = [(5, 11, 4, 0, 0),   # the root sunk a pixel into the skull, so their sides never coincide
                 (11, 16, 3, -38, 0), (16, 20, 2, -42, 28), (20, 23, 1, -34, 18)]
        parent = head
        for i, (a, b, t, rz, ry) in enumerate(segs):
            g = m.group(names[i], (a * side, 73, -5), (0, ry * side, rz * side), parent=parent)
            lo, hi = sx(a, b)
            c(g, (lo, 73 - t / 2, -5 - t / 2), (hi, 73 + t / 2, -5 + t / 2), "horn", {"segment": i}, name="horn")
            parent = g

    for side, arm, fore in ((1, "arm2", "forearm2"), (-1, "arm1", "forearm1")):
        sx = lambda a, b: (min(a * side, b * side), max(a * side, b * side))
        g = m.group(arm, (14 * side, 60, 0), parent=body)
        x0, x1 = sx(12, 21); c(g, (x0, 54, -5), (x1, 64, 5), "skin", {"region": "shoulder", "stage": 2}, name="shoulder")
        x0, x1 = sx(14.5, 20.5); c(g, (x0, 42, -4), (x1, 55, 4), "skin", {"region": "arm", "stage": 2}, name="upper_arm")   # inside the shoulder's sides
        f = m.group(fore, (17.5 * side, 43, 0), parent=g)
        x0, x1 = sx(13.5, 21.5); c(f, (x0, 30, -4.5), (x1, 43, 4.5), "skin", {"region": "arm", "stage": 2}, name="forearm")
        x0, x1 = sx(13, 22); c(f, (x0, 22, -5), (x1, 30, 4), "skin", {"region": "fist", "stage": 3}, name="fist")

    for side, wing, tip in ((1, "wing2", "wing2b"), (-1, "wing1", "wing1b")):
        sx = lambda a, b: (min(a * side, b * side), max(a * side, b * side))
        # The wing stands a little off the back (its bone never touches the chest's back face), and its outer half
        # lies a pixel and a bit further back: folded, it turns in its own plane, so it would otherwise land exactly
        # on the inner half.
        g = m.group(wing, (4 * side, 58, 7.4), (0, 0, 22 * side), parent=body)
        x0, x1 = sx(4, 22); c(g, (x0, 57, 6.4), (x1, 59, 8.4), "bone", name="bone")
        x0, x1 = sx(5, 22); c(g, (x0, 37, 6.9), (x1, 57, 7.9), "membrane", {"part": "inner", "side": side}, name="membrane")
        t = m.group(tip, (22 * side, 58, 8.6), (0, 0, 12 * side), parent=g)
        x0, x1 = sx(22, 40); c(t, (x0, 57.5, 7.6), (x1, 59.5, 9.6), "bone", name="bone")
        x0, x1 = sx(39, 42); c(t, (x0, 59, 8.1), (x1, 63, 9.1), "horn", {"segment": 2}, name="claw")
        x0, x1 = sx(22, 41); c(t, (x0, 23, 8.1), (x1, 57.5, 9.1), "membrane", {"part": "outer", "side": side}, name="membrane")

    t1 = m.group("tail1", (0, 33, 5), (40, 0, 0), parent=body)
    c(t1, (-1.5, 31.5, 5), (1.5, 34.5, 15), "skin", {"region": "tail"}, name="tail")
    t2 = m.group("tail2", (0, 33, 15), (-25, 0, 0), parent=t1)
    c(t2, (-1, 32, 15), (1, 34, 24), "skin", {"region": "tail"}, name="tail")
    t3 = m.group("tail3", (0, 33, 24), (-15, 0, 0), parent=t2)
    c(t3, (-2, 31, 24), (2, 35, 30), "tuft", name="tuft")

    for side, leg, shin in ((1, "leg2", "shin2"), (-1, "leg1", "shin1")):
        sx = lambda a, b: (min(a * side, b * side), max(a * side, b * side))
        g = m.group(leg, (7 * side, 33, 0))
        x0, x1 = sx(3, 12); c(g, (x0, 19, -4.5), (x1, 33, 5.5), "skin", {"region": "thigh", "stage": 2}, name="thigh")
        s = m.group(shin, (7.5 * side, 19, 0.5), parent=g)
        x0, x1 = sx(4, 11); c(s, (x0, 6, -2), (x1, 20, 5), "skin", {"region": "shin", "stage": 3}, name="shin")
        x0, x1 = sx(3.5, 11.5); c(s, (x0, 0, -4), (x1, 6, 4), "hoof", name="hoof")
    for e in m.elements:
        e.setdefault("_meta", None)
    m.pack()
    return m

# ---------------------------------------------------------------- painting
def face_shade(face, j, h):
    k = SHADE[face]
    if face not in ("up", "down"): k *= 1.06 - 0.12 * j / max(1, h - 1)   # a soft vertical gradient for volume
    return k

def skin_painter(pal):
    base, dark, light = pal["skin"], pal["dark"], pal["light"]
    def paint(p, face, rect, e):
        u, v, w, h = rect
        meta = e["_meta"] or {}
        region = meta.get("region")
        for x in range(u, u + w):
            for y in range(v, v + h):
                i, j = x - u, y - v
                col = base
                if face == "north" and region == "chest":
                    line = int(h * 0.62 + abs(i - (w - 1) / 2) * 0.12)
                    if i in (w // 2 - 1, w // 2) and j > 1: col = dark          # the cleft between the pectorals
                    elif j == line: col = dark                                  # their lower edge
                    elif j == line - 1 or (j == 1 and 2 < i < w - 3): col = light
                elif face == "north" and region == "abs":
                    if i in (w // 2 - 1, w // 2): col = dark
                    elif j in (h // 3, 2 * h // 3) and 1 < i < w - 2: col = dark
                    elif j in (h // 3 + 1, 2 * h // 3 + 1, 1) and 1 < i < w - 2: col = light
                elif face == "south" and region == "chest":
                    if i in (w // 2 - 1, w // 2): col = dark                    # the spine
                    elif j == h // 2 and (i < w // 2 - 3 or i > w // 2 + 2): col = dark   # the shoulder blades
                elif region in ("arm", "shoulder", "thigh", "shin") and face in ("north", "south", "east", "west"):
                    if i == w // 2 and h * 0.2 < j < h * 0.8: col = dark        # the split between two muscles
                    elif i == w // 2 - 1 and h * 0.2 < j < h * 0.8: col = light
                elif region == "fist" and face == "north":
                    if j == 2 and 0 < i < w - 1: col = light                     # the knuckles
                    elif j == 3 and i % 2 == 1: col = dark
                elif region == "brow" and face == "north":
                    col = dark if j == 2 - min(2, abs(i - (w - 1) / 2) // 2) else mix(base, dark, 0.35)   # a scowl
                elif region == "skull" and face == "north" and j in (5, 6) and (i in (2, 3) or i in (w - 4, w - 3)):
                    col = EYE                                                   # the eyes, under the brow
                elif region == "nose" and face == "north" and j in (1, 2) and i in (1, 2, w - 3, w - 2):
                    col = (36, 10, 10)                                          # the nostrils
                elif region == "nose": col = mix(base, dark, 0.45)
                elif region == "ear" and face == "north" and 0 < i < w - 1: col = dark
                elif region == "jaw" and face == "down": col = mix(base, dark, 0.5)
                elif region == "tail" and face in ("east", "west", "up") and i % 3 == 2: col = dark   # rings along the tail
                c = mul(col, face_shade(face, j, h))
                if col is not EYE and (x in (u, u + w - 1) or y in (v, v + h - 1)): c = mul(c, 0.86)
                p[x, y] = c + (255,)
    return paint

def horn(p, face, rect, e):
    u, v, w, h = rect
    seg = (e["_meta"] or {}).get("segment", 0)
    for x in range(u, u + w):
        for y in range(v, v + h):
            i, j = x - u, y - v
            t = (seg + (i + 0.5) / max(1, w)) / 4 if face not in ("east", "west") else seg / 4
            col = mix(HORN, HORN_TIP, min(1, t))
            if face not in ("east", "west") and i % 3 == 0: col = mix(col, (110, 100, 100), 0.35)   # growth rings
            c = mul(col, SHADE[face])
            if y in (v, v + h - 1): c = mul(c, 0.8)
            p[x, y] = c + (255,)

def hoof(p, face, rect, e):
    u, v, w, h = rect
    for x in range(u, u + w):
        for y in range(v, v + h):
            i, j = x - u, y - v
            col = HOOF
            if j == 0 and face not in ("up", "down"): col = (70, 64, 66)        # the rim under the fur
            if face == "north" and i in (w // 2 - 1, w // 2) and j > 0: col = (12, 10, 12)   # cloven
            if face == "down" and i in (w // 2 - 1, w // 2): col = (12, 10, 12)
            c = mul(col, SHADE[face])
            if x in (u, u + w - 1) or y in (v, v + h - 1): c = mul(c, 0.8)
            p[x, y] = c + (255,)

def bone(p, face, rect, e):
    u, v, w, h = rect
    for x in range(u, u + w):
        for y in range(v, v + h):
            i, j = x - u, y - v
            col = BONE if face != "up" else mix(BONE, (120, 80, 76), 0.4)
            if face in ("north", "south") and i % 6 == 5: col = mul(BONE, 0.7)   # the joints of the bone
            p[x, y] = mul(col, SHADE[face]) + (255,)

def membrane_painter(pal):
    base, vein = pal["membrane"], pal["vein"]
    def inside(meta, s, t):
        """s: 0 at the body side, 1 at the far end; t: 0 at the top, 1 at the bottom."""
        if meta["part"] == "inner": return t <= 0.96 - 0.3 * math.sin(math.pi * s)
        if s >= 0.7: return t <= (1 - s) / 0.3 * 0.97                           # the leading edge, from the last finger to the wrist
        a, b = (0.0, 0.35) if s < 0.35 else (0.35, 0.7)
        return t <= 0.98 - 0.2 * math.sin(math.pi * (s - a) / (b - a))          # scallops between the fingers
    def finger(meta, s, t, w, h):
        if meta["part"] != "outer": return False
        for end in (0.0, 0.35, 0.7):   # straight lines from the wrist (s=1, t=0) to each finger's tip on the bottom edge
            ss = 1 + (end - 1) * t
            if abs((s - ss) * w) < 0.75: return True
        return False
    def paint(p, face, rect, e):
        u, v, w, h = rect
        meta = e["_meta"]
        if face not in ("north", "south"):
            for x in range(u, u + w):
                for y in range(v, v + h): p[x, y] = (0, 0, 0, 0)
            return
        # Which side of the face's texture holds the far end of the wing (see the box UV of a Minecraft cube).
        tip_left = (face == "north") == (meta["side"] > 0)
        for x in range(u, u + w):
            for y in range(v, v + h):
                i, j = x - u, y - v
                s = 1 - i / max(1, w - 1) if tip_left else i / max(1, w - 1)
                t = j / max(1, h - 1)
                if not inside(meta, s, t): p[x, y] = (0, 0, 0, 0); continue
                col = base
                if finger(meta, s, t, w, h): col = BONE
                elif j % 5 == 4 and meta["part"] == "inner": col = mix(base, vein, 0.5)   # the stretch of the skin
                elif meta["part"] == "outer" and (i + j) % 7 == 0: col = mix(base, vein, 0.45)
                if not inside(meta, s, t + 2 / h): col = mix(col, vein, 0.6)    # a darker hem along the edge
                p[x, y] = mul(col, 1.0 if face == "north" else 0.9) + (255,)
    return paint

def cloth(p, face, rect, e):
    u, v, w, h = rect
    for x in range(u, u + w):
        for y in range(v, v + h):
            i, j = x - u, y - v
            if face in ("north", "south") and j >= h - 1 - (i % 4 in (1, 2)) * 2: p[x, y] = (0, 0, 0, 0); continue   # torn hem
            col = CLOTH if i % 3 else mul(CLOTH, 0.75)                          # folds
            p[x, y] = mul(col, SHADE[face]) + (255,)

def tuft(p, face, rect, e):
    u, v, w, h = rect
    for x in range(u, u + w):
        for y in range(v, v + h):
            i, j = x - u, y - v
            col = TUFT if (i + j) % 3 else mix(TUFT, (110, 40, 20), 0.6)
            p[x, y] = mul(col, SHADE[face]) + (255,)

def painters(pal):
    return {"skin": skin_painter(pal), "horn": horn, "hoof": hoof, "bone": bone, "membrane": membrane_painter(pal), "cloth": cloth, "tuft": tuft}

# ---------------------------------------------------------------- glow masks
def masks(m):
    eyes = Image.new("RGBA", (m.width, m.height), (0, 0, 0, 0)); pe = eyes.load()
    stages = [Image.new("RGBA", (m.width, m.height), (0, 0, 0, 0)) for _ in range(3)]
    ps = [s.load() for s in stages]
    for e in m.elements:
        meta = e["_meta"] or {}
        region = meta.get("region")
        for face, (u, v, w, h) in m.faces(e).items():
            if w <= 0 or h <= 0: continue
            if region == "skull" and face == "north":
                for i in (2, 3, w - 4, w - 3):
                    for j in (5, 6): pe[u + i, v + j] = (255, 255, 255, 255)
            if region == "nose" and face == "north":
                for i in (1, 2, w - 3, w - 2):
                    for j in (1, 2): pe[u + i, v + j] = (255, 255, 255, 170)
            if e["_role"] == "tuft":
                for x in range(u, u + w):
                    for y in range(v, v + h):
                        if (x - u + y - v) % 3 == 0: pe[x, y] = (255, 255, 255, 200)   # embers in the tuft
            stage = meta.get("stage")
            if not stage or face in ("up", "down") or w < 4 or h < 5: continue
            # Magma veins: regular zig-zags running down the face, with a short branch every five rows.
            lines = max(1, w // 7)
            for k in range(lines):
                x0 = u + int(w * (k + 1) / (lines + 1))
                for j in range(1, h - 1):
                    x = x0 + (1 if (j // 2) % 2 else 0)
                    for s in range(stage - 1, 3): ps[s][x, v + j] = (255, 255, 255, 255)
                    if j % 5 == 3:
                        for dx in (1, 2):
                            bx = x + dx * (1 if k % 2 == 0 else -1)
                            if u < bx < u + w - 1:
                                for s in range(stage - 1, 3): ps[s][bx, v + j] = (255, 255, 255, 200)
    return eyes, stages

# ---------------------------------------------------------------- items
def egg():
    shape = Image.open(os.path.join(HERE, "..", "bogaras_spawn_egg.png")).convert("RGBA"); s = shape.load()
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    shell, horn_c, ember = (178, 34, 28), (26, 22, 24), (255, 170, 50)
    for x in range(16):
        for y in range(16):
            if s[x, y][3] == 0: continue
            edge = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or s[x + dx, y + dy][3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            c = mul(shell, 0.55) if edge else mul(shell, 1.12 - 0.3 * (x + y) / 30)
            if not edge and y in (4, 5) and x in (4, 5, 10, 11): c = horn_c          # two black horns
            if not edge and y == 6 and x in (5, 10): c = horn_c
            if not edge and y >= 9 and (x + y) % 4 == 0: c = ember                     # cracks of magma
            p[x, y] = c + (255,)
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    img.save(os.path.join(HERE, "itens", "pyrotitan_spawn_egg.png"))

# ---------------------------------------------------------------- Java
def java(m):
    path = os.path.join(HERE, "_pyrotitan_rig.bbmodel")
    m.save(path, m.paint(painters(PALETTES[""])))
    code, bones, w, h = bb2java.convert(path)
    os.remove(path)
    code = code.replace("\t\t", "        ").replace("\t", "    ")
    template = open(os.path.join(HERE, "modelo.java.txt"), encoding="utf-8").read()
    out = template.replace("//GEOMETRY", code).replace("WIDTH", str(w)).replace("HEIGHT", str(h))
    open(os.path.join(ROOT, "src", "main", "java", "net", "megonha", "ucdm", "client", "PyrotitanModel.java"), "w", encoding="utf-8", newline="\n").write(out)

if __name__ == "__main__":
    model = build()
    for suffix, pal in PALETTES.items():
        model.paint(painters(pal)).save(os.path.join(HERE, "pyrotitan" + suffix + ".png"))
    model.save(os.path.join(HERE, "Pyrotitan.bbmodel"), model.paint(painters(PALETTES[""])))
    eyes, stages = masks(model)
    eyes.save(os.path.join(HERE, "pyrotitan_eyes.png"))
    for i, s in enumerate(stages): s.save(os.path.join(HERE, f"pyrotitan_veins{i + 1}.png"))
    egg()
    java(model)
    print("ok", len(model.elements), "cubos")
