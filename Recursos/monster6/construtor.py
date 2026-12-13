"""A tiny Blockbench model builder (modded_entity, box UV) used by Monster Update VI.

Cubes are given in Blockbench space (Y up, the front of the creature towards -Z), each with a role that says how to
paint it. The builder packs every cube's box-UV net into the texture, paints the faces with the role's painter (flat
colours, per-face shading and regular patterns only: never noise) and writes a .bbmodel with the texture embedded,
so the model opens and can be edited in Blockbench like any other.
"""
import base64, io, json, uuid
from PIL import Image

SHADE = {"up": 1.12, "down": 0.7, "north": 1.0, "south": 0.92, "east": 0.86, "west": 0.86}

def clamp(c): return tuple(max(0, min(255, int(round(v)))) for v in c)
def mul(c, k): return clamp((c[0] * k, c[1] * k, c[2] * k))
def mix(a, b, t): return clamp(tuple(a[i] + (b[i] - a[i]) * t for i in range(3)))

class Model:
    def __init__(self, name, width=256, height=256):
        self.name, self.width, self.height = name, width, height
        self.elements, self.groups, self.outliner = [], [], []
        self._seed = 0

    def _uuid(self):
        self._seed += 1
        return str(uuid.uuid5(uuid.NAMESPACE_URL, f"ucdm:{self.name}:{self._seed}"))

    def group(self, name, origin, rotation=(0, 0, 0), parent=None):
        g = {"name": name, "origin": list(origin), "rotation": list(rotation), "uuid": self._uuid(), "export": True, "isOpen": True,
             "locked": False, "visibility": True, "autouv": 0, "color": 0, "mirror_uv": False, "children": []}
        self.groups.append(g)
        node = {"uuid": g["uuid"], "isOpen": True, "children": []}
        (parent["children"] if parent else self.outliner).append(node)
        g["_node"] = node
        return node

    def cube(self, parent, frm, to, role, rotation=(0, 0, 0), origin=None, name="cube"):
        size = [int(round(to[i] - frm[i])) for i in range(3)]
        assert all(s >= 1 for s in size), (frm, to)
        e = {"name": name, "box_uv": True, "rescale": False, "locked": False, "render_order": "default", "allow_mirror_modeling": True,
             "from": list(frm), "to": [frm[i] + size[i] for i in range(3)], "autouv": 0, "color": 0,
             "origin": list(origin if origin else frm), "rotation": list(rotation), "uuid": self._uuid(), "type": "cube", "_role": role}
        self.elements.append(e)
        parent["children"].append(e["uuid"])
        return e

    # --- texture ---
    def pack(self):
        """Shelf-packs every cube's box-UV net (2(w+d) x (d+h)) into the texture, tallest first."""
        cubes = sorted(self.elements, key=lambda e: -(self._size(e)[2] + self._size(e)[1]))
        x = y = shelf = 0
        for e in cubes:
            w, h, d = self._size(e)
            nw, nh = 2 * (w + d), d + h
            if x + nw > self.width: x, y, shelf = 0, y + shelf, 0
            assert y + nh <= self.height, f"texture too small for {self.name}"
            e["uv_offset"] = [x, y]
            x += nw; shelf = max(shelf, nh)

    @staticmethod
    def _size(e): return tuple(int(round(e["to"][i] - e["from"][i])) for i in range(3))

    @staticmethod
    def faces(e):
        w, h, d = Model._size(e)
        u, v = e["uv_offset"]
        return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "east": (u, v + d, d, h), "north": (u + d, v + d, w, h),
                "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}

    def paint(self, painters):
        """Paints each face with painters[role](pixels, face, (u, v, w, h), cube); returns the texture."""
        img = Image.new("RGBA", (self.width, self.height), (0, 0, 0, 0))
        p = img.load()
        for e in self.elements:
            for face, rect in self.faces(e).items():
                if rect[2] > 0 and rect[3] > 0: painters[e["_role"]](p, face, rect, e)
        return img

    def save(self, path, texture):
        buf = io.BytesIO(); texture.save(buf, "PNG")
        groups = [{k: v for k, v in g.items() if k not in ("children", "_node")} for g in self.groups]
        elements = []
        for e in self.elements:
            out = {k: v for k, v in e.items() if not k.startswith("_")}
            w, h, d = self._size(e)
            out["faces"] = {f: {"uv": [r[0], r[1], r[0] + r[2], r[1] + r[3]], "texture": 0} for f, r in self.faces(e).items()}
            elements.append(out)
        data = {"meta": {"format_version": "4.10", "model_format": "modded_entity", "box_uv": True}, "name": self.name, "model_identifier": "",
                "modded_entity_entity_class": "", "modded_entity_version": "1.17", "modded_entity_flip_y": True, "visible_box": [1, 1, 0],
                "variable_placeholders": "", "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {},
                "resolution": {"width": self.width, "height": self.height}, "elements": elements, "groups": groups, "outliner": self.outliner,
                "textures": [{"path": "", "name": self.name + ".png", "folder": "", "namespace": "", "id": "0", "width": self.width,
                              "height": self.height, "uv_width": self.width, "uv_height": self.height, "particle": False, "render_mode": "default",
                              "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop", "frame_order": "", "frame_interpolate": False,
                              "visible": True, "internal": True, "saved": True, "uuid": self._uuid(), "relative_path": self.name + ".png",
                              "source": "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()}]}
        json.dump(data, open(path, "w", encoding="utf-8"))

# --- painters: each returns a function(pixels, face, rect, cube) ---

def plates(base, line, light, cell=5, edge=0.82):
    """Armour plates: a grid of cells outlined in a darker colour, each lit along its top and left edges."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                i, j = x - u, y - v
                c = mul(base, k)
                if i % cell == 0 or j % cell == 0: c = mul(line, k)
                elif i % cell == 1 or j % cell == 1: c = mul(light, k)
                if x in (u, u + w - 1) or y in (v, v + h - 1): c = mul(c, edge)
                p[x, y] = c + (255,)
    return paint

def rings(base, line, step=3, edge=0.85):
    """Skin with transverse folds: a darker line every few pixels, running across each face."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                j = (y - v) if face not in ("up", "down") else (x - u)
                c = mul(line if j % step == step - 1 else base, k)
                if x in (u, u + w - 1) or y in (v, v + h - 1): c = mul(c, edge)
                p[x, y] = c + (255,)
    return paint

def flat(base, highlight=None, edge=0.8):
    """A plain colour with shaded faces and darker edges, and a lighter streak down one side if asked."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                c = mul(base, k)
                if highlight and w > 1 and x == u + 1: c = mul(highlight, k)
                if x in (u, u + w - 1) or y in (v, v + h - 1): c = mul(c, edge)
                p[x, y] = c + (255,)
    return paint

def stone(base, dark, light, cell=6):
    """Rock in big flat facets: a grid of cells, each with a lit top-left corner, a darker border, and a short crack
    across every third cell (always the same way, so the pattern repeats cleanly)."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                i, j = x - u, y - v
                ci, cj, a, b = i // cell, j // cell, i % cell, j % cell
                c = base
                if a == 0 or b == 0: c = dark
                elif a + b <= 3: c = light
                elif (ci + 2 * cj) % 3 == 0 and a == b and a > 1: c = mix(base, dark, 0.75)   # a crack
                c = mul(c, k)
                if x in (u, u + w - 1) or y in (v, v + h - 1): c = mul(c, 0.84)
                p[x, y] = c + (255,)
    return paint

def with_eyes(painter, eye, pupil, at, glow=None):
    """A painter that also draws an eye on the side faces (east and west): 2x2 at (at[0], at[1]) from the face's
    front-top corner, with a pupil. The front of the creature is -Z, which is the right edge of the east face and the
    left edge of the west face. Records the eye pixels in glow (a list) if given."""
    def paint(p, face, rect, e):
        painter(p, face, rect, e)
        if face not in ("east", "west"): return
        u, v, w, h = rect
        dx, dy = at
        x0 = u + w - dx - 2 if face == "east" else u + dx
        for i in range(2):
            for j in range(2):
                x, y = x0 + i, v + dy + j
                front = (i == 1) if face == "east" else (i == 0)
                p[x, y] = (pupil if (j == 1 and front) else eye) + (255,)
                if glow is not None: glow.append((x, y))
    return paint

def smooth(base, light, dark, edge=0.86):
    """Bare hide (0.32.1): one plain colour, lighter towards the top of each side face and darker towards the bottom,
    with no lines or cells at all; the top faces take the light colour, the bottoms the dark one."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face]
        for x in range(u, u + w):
            for y in range(v, v + h):
                if face == "up": c = light
                elif face == "down": c = dark
                else:
                    t = (y - v) / max(1, h - 1)
                    c = mix(light, base, t * 2) if t < 0.5 else mix(base, dark, (t - 0.5) * 2)
                c = mul(c, k)
                if x in (u, u + w - 1) or y in (v, v + h - 1): c = mul(c, edge)
                p[x, y] = c + (255,)
    return paint

_STONE = None
def _vanilla_stone():
    """Minecraft's stone texture (a Mojang asset), read from the resources jar the NeoForge build downloads."""
    global _STONE
    if _STONE is None:
        import glob, os, zipfile
        root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", "build", "moddev", "artifacts")
        jar = sorted(glob.glob(os.path.join(root, "*client-extra-aka-minecraft-resources.jar")))[-1]
        _STONE = Image.open(io.BytesIO(zipfile.ZipFile(jar).read("assets/minecraft/textures/block/stone.png"))).convert("RGB")
    return _STONE

def vanilla_stone(brightness=1.0, tint=(1.0, 1.0, 1.02), edge=0.86):
    """Plain rock (0.32.1): Minecraft's own stone texture tiled across every face, no grid of cells, shaded per face
    and darker along the edges. The tile starts at each cube's own corner, so neighbouring faces line up."""
    def paint(p, face, rect, e):
        u, v, w, h = rect
        k = SHADE[face] * brightness
        stone = _vanilla_stone()
        ox, oy = int(e["from"][0]) % 16, int(e["from"][1] + e["from"][2]) % 16
        for x in range(u, u + w):
            for y in range(v, v + h):
                r, g, b = stone.getpixel(((x - u + ox) % 16, (y - v + oy) % 16))
                c = clamp((r * k * tint[0], g * k * tint[1], b * k * tint[2]))
                if x in (u, u + w - 1) or y in (v, v + h - 1): c = mul(c, edge)
                p[x, y] = c + (255,)
    return paint
