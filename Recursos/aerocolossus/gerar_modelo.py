"""Aerocolossus: pinta as texturas sobre o modelo do autor e gera o modelo Java.

O modelo (Aerocolossus.bbmodel, nesta pasta) é o do autor, editável no Blockbench: um dragão celeste de corpo longo,
cabeça de focinho comprido com crista, um único olho na testa, espinhos no dorso, cauda em cinco segmentos, duas pernas
de garras e duas asas largas de penas-lâmina. Este script não mexe na geometria nem no UV: só lê o modelo, pinta cada
face de cada cubo pelo papel dele e grava:
- aerocolossus.png: a pele branco-celestial (escamas peroladas, barriga de marfim, marcas douradas, asas de aço);
- aerocolossus_eye.png: o brilho do olho roxo (camada emissiva, sempre acesa);
- aerocolossus_wings.png: o brilho das asas (linhas das lâminas), acesa durante as Asas de Aço;
- itens/aerocolossus_spawn_egg.png;
- a textura embutida de volta no Aerocolossus.bbmodel;
- src/main/java/net/megonha/ucdm/client/AerocolossusModel.java, a partir de modelo.java.txt.

Só padrões regulares, nunca ruído. Rode com:  python Recursos/aerocolossus/gerar_modelo.py
Se editar o modelo no Blockbench, salve por cima de Aerocolossus.bbmodel e rode de novo (cubos novos recebem a pintura
do papel indicado pelo nome: veja ROLES).
"""
import base64, io, json, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import bb2java   # noqa: E402

MODEL = os.path.join(HERE, "Aerocolossus.bbmodel")

def clamp(c): return tuple(max(0, min(255, int(round(v)))) for v in c)
def mul(c, k): return clamp((c[0] * k, c[1] * k, c[2] * k))
def mix(a, b, t): return clamp(tuple(a[i] + (b[i] - a[i]) * t for i in range(3)))

# --- palette: branco celestial ---
PEARL, PEARL_L, PEARL_D, PEARL_DD = (236, 234, 246), (252, 252, 255), (212, 208, 230), (180, 172, 204)
IVORY, IVORY_L, IVORY_D = (242, 230, 204), (252, 244, 226), (212, 194, 156)
GOLD, GOLD_L, GOLD_D = (230, 184, 70), (252, 226, 136), (166, 116, 34)
STEEL, STEEL_L, STEEL_D, STEEL_DD = (160, 170, 188), (208, 216, 230), (108, 116, 136), (70, 76, 94)
EDGE = (246, 250, 255)
VIOLET_D, VIOLET, VIOLET_L, EYE_CORE, PUPIL = (86, 26, 140), (156, 70, 236), (206, 150, 255), (246, 230, 255), (34, 6, 60)
MOUTH, TOOTH = (92, 78, 118), (250, 248, 238)
GLOW = (190, 236, 255)

# which painter each cube gets, by its name in the model
ROLES = {"skull": "skull", "snout": "snout", "jaw": "jaw", "throat": "belly", "crest": "crest",
         "neck": "scales", "torso": "scales", "chest": "scales", "tail1": "tail", "tail2": "tail", "tail3": "tail", "tail4": "tail", "tail5": "tail",
         "spine1": "spine", "spine2": "spine", "spine3": "spine", "spine4": "spine", "spine5": "spine", "spine6": "spine", "spine7": "spine", "spine8": "spine",
         "thigh": "scales", "shin": "shin", "claw": "claw",
         "shoulder": "plate", "arm": "plate", "blade": "blade", "feathers": "feathers", "underfeathers": "feathers", "trailing": "feathers", "tip": "tip"}

# ---------------------------------------------------------------- face geometry
def faces(e):
    """Each face of a box-UV cube: (kind, x, y, w, h) in the texture. Orientation, as Minecraft draws it:
    top/bottom: columns across the cube (x), rows along it, the top row at the back (+z) and the bottom row at the front;
    front/back: columns across, rows top to bottom; west (Blockbench +x side): columns back to front; east: front to back."""
    w, h, d = (int(round(e["to"][i] - e["from"][i])) for i in range(3))
    u, v = e.get("uv_offset", [0, 0])
    return [("top", u + d, v, w, d), ("bottom", u + d + w, v, w, d), ("west", u, v + d, d, h), ("front", u + d, v + d, w, h),
            ("east", u + d + w, v + d, d, h), ("back", u + 2 * d + w, v + d, w, h)], (w, h, d)

def along(kind, i, j, fw, fh):
    """For side faces: (position from the front 0..1, row from the top). For top/bottom: (column, position from the front)."""
    if kind == "west": return (fw - 1 - i) / max(1, fw - 1), j
    if kind == "east": return i / max(1, fw - 1), j
    return i, j

# ---------------------------------------------------------------- painters
def scale_pattern(i, j, base=PEARL, light=PEARL_L, dark=PEARL_D, notch=PEARL_DD):
    """Staggered scales 4 wide and 3 tall: a lit top row, the body, a shaded lower row with a notch."""
    band = j // 3; a, b = (i + 2 * (band % 2)) % 4, j % 3
    if b == 0: return light if a in (1, 2) else base
    if b == 1: return base
    return notch if a == 0 else dark

def belly_plates(i, j, fh):
    """Ivory plates across the belly, 3 rows each: lit, plain, seam."""
    b = j % 3
    return IVORY_L if b == 0 else IVORY if b == 1 else IVORY_D

def shade_side(c, j, fh):
    """Side faces: rim light on top, a little shadow toward the belly."""
    if j == 0: return mix(c, PEARL_L, 0.5)
    if j >= fh - 1: return mul(c, 0.9)
    return c

def paint_scales(kind, i, j, fw, fh, gold_line=True):
    if kind == "bottom": return belly_plates(i, j, fh)
    if kind == "top":
        mid = (fw - 1) / 2
        if gold_line and abs(i - mid) < 0.6 + (fw % 2 == 0) * 0.0 and fw >= 6:
            return GOLD_L if j % 4 == 0 else GOLD
        return scale_pattern(i, j)
    c = scale_pattern(i, j)
    # a celestial gold line along the sides, studded every 6 px
    if kind in ("west", "east") and gold_line and fh >= 6 and j == fh // 2:
        c = GOLD_L if i % 6 == 3 else GOLD
    elif kind in ("west", "east") and gold_line and fh >= 6 and j in (fh // 2 - 1, fh // 2 + 1) and i % 6 == 3:
        c = GOLD
    return shade_side(c, j, fh)

def paint_tail(kind, i, j, fw, fh):
    if kind == "bottom": return belly_plates(i, j, fh)
    if kind == "top":
        mid = (fw - 1) / 2
        if abs(i - mid) <= 0.5 and fw % 2 == 0 or abs(i - mid) < 0.5:
            return GOLD_L if j % 4 == 1 else GOLD   # the dorsal gold line, continuing from the body
        return scale_pattern(i, j)
    c = scale_pattern(i, j)
    if kind in ("west", "east"):
        t, _ = along(kind, i, j, fw, fh)
        # a gold chevron in the middle of each segment
        cx, cy = fw // 2, fh // 2
        if abs(i - cx) + abs(j - cy) == 2 and j <= cy: c = GOLD
        if i == cx and j == cy - 1: c = GOLD_L
    return shade_side(c, j, fh)

def paint_skull(kind, i, j, fw, fh):
    if kind == "front":   # the forehead: the single eye above the snout, under a golden brow
        if j == 0 and 1 <= i <= fw - 2: return GOLD_L if i in (fw // 2 - 1, fw // 2) else GOLD
        ex0 = (fw - 6) // 2
        if 1 <= j <= 3 and ex0 <= i < ex0 + 6:
            return EYE[j - 1][i - ex0]
        if 1 <= j <= 3 and i in (ex0 - 1, ex0 + 6): return PEARL_DD
        return shade_side(scale_pattern(i, j), j, fh)
    if kind == "top":
        mid = (fw - 1) / 2
        if abs(i - mid) <= 0.5: return GOLD_L if j % 3 == 0 else GOLD     # the crown line, running to the crest
        if j >= fh - 2 and 1 <= i <= fw - 2: return GOLD                    # the brow's top
        return scale_pattern(i, j)
    if kind == "bottom": return belly_plates(i, j, fh)
    if kind in ("west", "east"):
        t, _ = along(kind, i, j, fw, fh)
        # a gold line sweeping back from the brow along the side of the skull
        if j == 2 and t > 0.1: return GOLD_L if (round(t * (fw - 1))) % 5 == 0 else GOLD
        return shade_side(scale_pattern(i, j), j, fh)
    return shade_side(scale_pattern(i, j), j, fh)

EYE = [[VIOLET_D, VIOLET, VIOLET_L, VIOLET_L, VIOLET, VIOLET_D],
       [VIOLET, VIOLET_L, PUPIL, PUPIL, VIOLET_L, VIOLET],
       [VIOLET_D, VIOLET, VIOLET_L, EYE_CORE, VIOLET, VIOLET_D]]

def paint_snout(kind, i, j, fw, fh):
    if kind == "front":   # the tip: two nostrils
        if j == 1 and i in (1, fw - 2): return PEARL_DD
        if j == fh - 1: return MOUTH
        return shade_side(PEARL if j % 2 else PEARL_L, j, fh)
    if kind == "top":
        mid = (fw - 1) / 2
        if abs(i - mid) <= 0.5: return GOLD if j % 2 else GOLD_L
        return scale_pattern(i, j)
    if kind == "bottom": return MOUTH   # the roof of the mouth
    if kind in ("west", "east"):
        if j == fh - 1: return TOOTH if i % 3 == 0 else PEARL_DD   # the upper teeth, along the lip line
        return shade_side(scale_pattern(i, j), j, fh)
    return shade_side(scale_pattern(i, j), j, fh)

def paint_jaw(kind, i, j, fw, fh):
    if kind == "top": return MOUTH if j % 4 else mul(MOUTH, 0.85)    # the tongue's bed
    if kind == "bottom": return belly_plates(i, j, fh)
    if kind in ("west", "east"):
        if j == 0: return TOOTH if i % 3 == 1 else PEARL_DD           # the lower teeth, between the upper ones
        return shade_side(scale_pattern(i, j), j, fh)
    if kind == "front":
        if j == 0: return TOOTH if i in (1, fw - 2) else MOUTH      # two fangs at the tip
        return shade_side(PEARL, j, fh)
    return shade_side(scale_pattern(i, j), j, fh)

def paint_crest(kind, i, j, fw, fh):
    """The crest: a thin golden fan with ribs, paler between them."""
    if kind in ("west", "east"):
        if j == 0 or i in (0, fw - 1): return GOLD_L
        if i % 3 == 1: return GOLD_D if j > 1 else GOLD
        return mix(IVORY_L, GOLD_L, j / fh * 0.6)
    return GOLD_L if (i + j) % 2 == 0 else GOLD

def paint_spine(kind, i, j, fw, fh):
    tip = max(2, round(fh * 0.35))
    if kind == "top": return GOLD_L
    if kind == "bottom": return PEARL_D
    if j < tip: return GOLD_L if j == 0 or (i % 4 == 1) else GOLD
    if j == tip: return GOLD_D
    return PEARL_D if (j - tip) % 3 == 0 else (PEARL_L if i % 4 == 1 else PEARL)

def paint_shin(kind, i, j, fw, fh):
    if kind in ("top", "bottom"): return PEARL_D
    if j >= fh - 2: return GOLD_L if j == fh - 2 else GOLD            # a gold band at the ankle
    return shade_side(scale_pattern(i, j), j, fh)

def paint_claw(kind, i, j, fw, fh):
    if kind == "front": return EDGE                                    # the sharp tip
    if kind == "top": return STEEL_L if j >= fh - 1 else STEEL_D
    return STEEL_DD if j == fh - 1 else STEEL_D

def paint_plate(kind, i, j, fw, fh):
    """The wing's shoulder and arm, where it meets the body: pearl scales in a gold-rimmed steel frame."""
    if kind == "top" or kind == "bottom":
        if i in (0, fw - 1) or j in (0, fh - 1): return GOLD if kind == "top" else STEEL_D
        if i in (1, fw - 2) or j in (1, fh - 2): return STEEL_L if kind == "top" else STEEL
        return scale_pattern(i, j) if kind == "top" else (IVORY if (j % 3) else IVORY_D)
    if j == 0: return GOLD_L
    if j == fh - 1: return STEEL_D
    return GOLD if (i % 5 == 2) else STEEL_L

def paint_blade(kind, i, j, fw, fh):
    """The wing's long bone: armoured steel segments, rivets of gold, a bright leading edge."""
    seg = 9
    if kind in ("top", "bottom"):
        t = j / max(1, fh - 1)                         # 1 at the front (leading) row, 0 at the back
        if j == fh - 1: return EDGE if kind == "top" else STEEL_L
        if j == fh - 2: return GOLD_L if kind == "top" else STEEL_L
        if i % seg == 0: return STEEL_DD                # the seams between plates
        if i % seg == seg // 2 and j % 4 == 2: return GOLD_L if kind == "top" else STEEL_L   # rivets
        if kind == "top": return mix(STEEL, STEEL_L, t * 0.7) if (i % seg) != 1 else STEEL_L
        return mix(STEEL_D, STEEL, t)
    if kind == "front": return EDGE if j in (0, fh - 1) else STEEL_L
    if kind == "back": return STEEL_D if j else STEEL
    return GOLD if j == 0 else STEEL

def feather_shape(i, j, fw, fh, width=4):
    """Feather-blades side by side along the span, each pointed at the trailing edge (the top rows): returns None
    where the notch between two tips is cut out, else (index across the feather 0..width-1, rows from the trailing edge)."""
    a = i % width
    back = j                                            # row 0 is the trailing edge
    if back == 0 and a in (0, width - 1): return None
    if back == 1 and a == 0: return None
    return a, back

def paint_feathers(kind, i, j, fw, fh):
    if kind in ("top", "bottom"):
        shape = feather_shape(i, j, fw, fh)
        if shape is None: return None
        a, back = shape
        if j >= fh - 1: return EDGE if kind == "top" else STEEL_L      # the leading edge
        if a == 0: return STEEL_DD if kind == "top" else STEEL_D       # the seam between feathers
        if a == 1: return STEEL_L if kind == "top" else STEEL           # each feather's shine
        if back <= 1: return EDGE if kind == "top" else STEEL_L        # the honed tip
        return STEEL if kind == "top" else mix(STEEL, STEEL_L, 0.35)
    if kind == "back": return None                     # the serrated trailing edge has no flat back
    if kind == "front": return EDGE
    return STEEL_L

def paint_tip(kind, i, j, fw, fh):
    """The wingtip: a heavier steel blade with a gold band."""
    if kind in ("top", "bottom"):
        if j >= fh - 1: return EDGE
        if j == fh - 3: return GOLD if kind == "top" else STEEL_D
        if i % 4 == 0: return STEEL_DD if kind == "top" else STEEL_D
        return STEEL_L if (i % 4 == 1) else STEEL
    if kind == "front": return EDGE if j in (0, fh - 1) else STEEL_L
    return STEEL_D if j == fh - 1 else STEEL

PAINTERS = {"scales": paint_scales, "tail": paint_tail, "skull": paint_skull, "snout": paint_snout, "jaw": paint_jaw,
            "belly": lambda k, i, j, fw, fh: belly_plates(i, j, fh) if k in ("bottom", "west", "east", "front", "back") else scale_pattern(i, j),
            "crest": paint_crest, "spine": paint_spine, "shin": paint_shin, "claw": paint_claw, "plate": paint_plate,
            "blade": paint_blade, "feathers": paint_feathers, "tip": paint_tip}

# ---------------------------------------------------------------- glow masks
def glow_eye(name, kind, i, j, fw, fh):
    if name != "skull" or kind != "front": return None
    ex0 = (fw - 6) // 2
    if 1 <= j <= 3 and ex0 <= i < ex0 + 6:
        c = EYE[j - 1][i - ex0]
        return None if c == PUPIL else c
    return None

def glow_wings(name, kind, i, j, fw, fh):
    role = ROLES.get(name)
    if role not in ("blade", "feathers", "tip"): return None
    if kind not in ("top", "bottom", "front"): return None
    if kind == "front": return GLOW
    if role == "feathers":
        shape = feather_shape(i, j, fw, fh)
        if shape is None: return None
        a, back = shape
        if j >= fh - 1 or back <= 1 or a == 1: return GLOW
        return None
    if j >= fh - 2: return GLOW
    if role == "blade" and i % 9 == 0: return mul(GLOW, 0.7)
    if role == "tip" and i % 4 == 1: return mul(GLOW, 0.8)
    return None

# ---------------------------------------------------------------- painting
def paint(model, painter, size):
    img = Image.new("RGBA", size, (0, 0, 0, 0)); p = img.load()
    for e in model["elements"]:
        fl, (w, h, d) = faces(e)
        for kind, x, y, fw, fh in fl:
            for i in range(fw):
                for j in range(fh):
                    c = painter(e["name"], kind, i, j, fw, fh)
                    if c is not None and 0 <= x + i < size[0] and 0 <= y + j < size[1]: p[x + i, y + j] = c + (255,)
    return img

def skin(name, kind, i, j, fw, fh):
    role = ROLES.get(name, "scales")
    return PAINTERS[role](kind, i, j, fw, fh)

def egg():
    shape = Image.open(os.path.join(HERE, "..", "bogaras_spawn_egg.png")).convert("RGBA"); s = shape.load()
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for x in range(16):
        for y in range(16):
            if s[x, y][3] == 0: continue
            edge = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or s[x + dx, y + dy][3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            c = PEARL_DD if edge else mix(PEARL_L, PEARL_D, (x + y) / 30)
            if not edge and y in (6, 7) and x in (7, 8): c = VIOLET            # the single violet eye
            if not edge and y == 6 and x == 8: c = VIOLET_L
            if not edge and y >= 10 and (x - y) % 4 == 0: c = STEEL            # bands of steel feathers
            if not edge and y == 4 and 5 <= x <= 10: c = GOLD
            p[x, y] = c + (255,)
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    img.save(os.path.join(HERE, "itens", "aerocolossus_spawn_egg.png"))

def java():
    code, bones, w, h = bb2java.convert(MODEL)
    code = code.replace("\t\t", "        ").replace("\t", "    ")
    template = open(os.path.join(HERE, "modelo.java.txt"), encoding="utf-8").read()
    out = template.replace("//GEOMETRY", code).replace("WIDTH", str(w)).replace("HEIGHT", str(h))
    open(os.path.join(ROOT, "src", "main", "java", "net", "megonha", "ucdm", "client", "AerocolossusModel.java"), "w", encoding="utf-8", newline="\n").write(out)
    return bones

if __name__ == "__main__":
    model = json.load(open(MODEL, encoding="utf-8"))
    size = (model["resolution"]["width"], model["resolution"]["height"])
    texture = paint(model, skin, size)
    texture.save(os.path.join(HERE, "aerocolossus.png"))
    paint(model, glow_eye, size).save(os.path.join(HERE, "aerocolossus_eye.png"))
    paint(model, glow_wings, size).save(os.path.join(HERE, "aerocolossus_wings.png"))
    # the painted skin goes back into the model, so Blockbench opens it textured
    buffer = io.BytesIO(); texture.save(buffer, "PNG")
    tex = model["textures"][0]
    tex.update({"name": "aerocolossus.png", "relative_path": "aerocolossus.png", "source": "data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode(),
                "width": size[0], "height": size[1], "uv_width": size[0], "uv_height": size[1], "folder": "", "saved": True})
    json.dump(model, open(MODEL, "w", encoding="utf-8"), indent=1)
    egg()
    if os.path.exists(os.path.join(HERE, "modelo.java.txt")): print("partes:", java())
    print("ok", len(model["elements"]), "cubos")
