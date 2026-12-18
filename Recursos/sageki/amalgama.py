"""
Gera Recursos/sageki/Amalgama.bbmodel: o Amálgama Bizarro de Sageki Kyiozaki, oito chupacabras fundidos num monte de
carne vermelha em degraus, com as cabeças ainda mordendo para fora (dentes brancos, bocas vermelhas), ossos
atravessando a carne e dois braços-tentáculo caídos dos lados, como na referência.

Formato livre do Blockbench com UV por face. A textura é montada aqui mesmo: cada face ganha o seu retângulo no atlas
(1 pixel de textura por pixel de modelo) pintado com o padrão do seu material, todos regulares, sem ruído:
  carne        vermelho com fibras horizontais a cada 4 px e veias em tijolo a cada 8 px
  carne dos degraus  mais escura, com a borda de cima clara e faixas a cada 3 px
  pele         a pelagem do chupacabra (as mesmas cores da textura dele), listras a cada 3 px
  boca         vermelho vivo com a borda escura; dentes marfim; osso marfim com anéis a cada 4 px

Animações: idle, walk, launch (dispara um chupacabra como morteiro), pull (os braços puxam um animal), hurt, death,
form (surge da fusão). Convenção igual à do Sageki: rotação X positiva abaixa o que aponta para a frente, Z positiva
inclina para a esquerda do bicho, posição Y positiva sobe.

Rode com:  python Recursos/sageki/amalgama.py   (depois rode exportar.py)
"""
import base64, io, json, math, os, uuid
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "Amalgama.bbmodel")
SIZE = 256


_COUNTER = [0]
def uid():
    """Fixed ids (the n-th one is always the same), so generating again gives the very same file."""
    _COUNTER[0] += 1
    return str(uuid.uuid5(uuid.NAMESPACE_URL, f"ucdm:amalgam:{_COUNTER[0]}"))


# --- Materials: pixel colour from the texel inside the face (x, y), the face size and which face it is ---------------
def flesh(x, y, w, h, face):
    offset = (y // 4) % 2 * 4
    if y % 4 == 3: return (148, 24, 34)
    if (x + offset) % 8 == 0: return (126, 18, 28)
    if y % 4 == 1 and (x + offset) % 8 == 4: return (206, 64, 68)
    return (178, 34, 42)

def flesh_step(x, y, w, h, face):
    if face in ("up", "down"): return flesh(x, y, w, h, face)
    if y == 0: return (198, 52, 58)   # the lip of each step
    offset = (y // 3) % 2 * 3
    if y % 3 == 2: return (116, 16, 26)
    if (x + offset) % 6 == 0: return (124, 18, 28)
    return (152, 26, 36)

def skin(x, y, w, h, face):
    if face == "up" and x == w // 2: return (64, 48, 48)   # the dark ridge down the back of the head
    if y % 3 == 0: return (88, 31, 29)
    return (104, 35, 35)

def mouth(x, y, w, h, face):
    if x == 0 or y == 0 or x == w - 1 or y == h - 1: return (112, 12, 22)
    if x == w // 2: return (150, 18, 30)
    return (200, 34, 46)

def tooth(x, y, w, h, face):
    return (210, 202, 184) if y == h - 1 and h > 1 else (240, 236, 220)

def bone(x, y, w, h, face):
    if face in ("up", "down"): return (214, 206, 180)
    return (204, 194, 168) if y % 4 == 3 else (232, 224, 200)

def eye(x, y, w, h, face): return (232, 44, 36)

def nose(x, y, w, h, face): return (48, 26, 26)

def arm(x, y, w, h, face):
    if face in ("east", "west"): return flesh(x, y, w, h, face)
    if x % 3 == 0: return (138, 22, 32)   # the rings of the tentacle
    if y == 0 or y == h - 1: return (156, 28, 38)
    return (184, 38, 46)

def claw(x, y, w, h, face):
    if face in ("north", "south", "up", "down") and x == 0: return (226, 216, 192)   # the ivory tip
    return (56, 30, 30)

MATERIALS = dict(flesh=flesh, step=flesh_step, skin=skin, mouth=mouth, tooth=tooth, bone=bone, eye=eye, nose=nose, arm=arm, claw=claw)
FACES = ("north", "east", "south", "west", "up", "down")


class Model:
    def __init__(self):
        self.groups, self.elements, self.outliner, self.faces = [], [], [], []
        self.nodes = {}

    def group(self, name, origin, rotation=(0, 0, 0), parent=None):
        g = {"name": name, "uuid": uid(), "export": True, "locked": False, "scope": 0, "selected": False, "visibility": True,
             "origin": list(origin), "rotation": list(rotation), "color": 0, "children": [], "reset": False, "shade": True,
             "mirror_uv": False, "autouv": 0, "isOpen": False, "primary_selected": False}
        self.groups.append(g)
        node = {"uuid": g["uuid"], "isOpen": False, "children": []}
        (self.nodes[parent]["children"] if parent else self.outliner).append(node)
        self.nodes[name] = node
        return name

    def cube(self, parent, name, a, b, material, rotation=(0, 0, 0), origin=None, faces=None):
        e = {"name": name, "box_uv": False, "render_order": "default", "locked": False, "export": True, "scope": 0,
             "allow_mirror_modeling": True, "from": [round(v, 4) for v in a], "to": [round(v, 4) for v in b], "autouv": 0, "color": 1,
             "rotation": list(rotation), "origin": list(origin if origin is not None else ((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, (a[2] + b[2]) / 2)),
             "faces": {}, "type": "cube", "uuid": uid()}
        dx, dy, dz = (b[i] - a[i] for i in range(3))
        for face in FACES:
            w, h = {"north": (dx, dy), "south": (dx, dy), "east": (dz, dy), "west": (dz, dy), "up": (dx, dz), "down": (dx, dz)}[face]
            mat = (faces or {}).get(face, material)
            rect = {"face": face, "w": w, "h": h, "mat": mat, "uv": None}
            e["faces"][face] = {"uv": rect, "texture": 0}
            self.faces.append(rect)
        self.elements.append(e)
        self.nodes[parent]["children"].append(e["uuid"])

    def pack_and_paint(self):
        """Shelf-packs every face into the atlas (1 texel per model pixel) and paints it with its material."""
        image = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
        order = sorted(self.faces, key=lambda r: (-math.ceil(max(r["h"], 1)), -math.ceil(max(r["w"], 1))))
        x = y = shelf = 0
        for r in order:
            w, h = max(1, math.ceil(r["w"] - 1e-6)), max(1, math.ceil(r["h"] - 1e-6))
            if x + w > SIZE: x, y, shelf = 0, y + shelf, 0
            if y + h > SIZE: raise SystemExit("o atlas encheu")
            paint = MATERIALS[r["mat"]]
            for py in range(h):
                for px in range(w):
                    image.putpixel((x + px, y + py), paint(px, py, w, h, r["face"]) + (255,))
            r["uv"] = [x, y, x + max(r["w"], 0.01), y + max(r["h"], 0.01)]
            x += w; shelf = max(shelf, h)
        for e in self.elements:
            for face in e["faces"].values(): face["uv"] = [round(v, 4) for v in face["uv"]["uv"]]
        print(f"atlas: {y + shelf} de {SIZE} linhas usadas")
        return image


m = Model()
m.group("root", (0, 0, 0))
m.group("base", (0, 0, 0), parent="root")
m.group("body", (0, 18, 0), parent="root")

# --- The stepped base: three slabs of flesh, each narrower than the one below ----------------------------------------
m.cube("base", "step_1", (-17, 0, -15), (17, 6, 15), "step")
m.cube("base", "step_2", (-14, 6, -12), (14, 12, 12), "step")
m.cube("base", "step_3", (-11, 12, -10), (11, 18, 10), "step")
for i, (x, z, h) in enumerate(((-9, -15.4, 3), (4, -15.4, 2), (13, -9, 3), (-12, 12.4, 2), (-3, -12.4, 2))):   # flesh sagging over the lips
    if abs(z) > 14: m.cube("base", f"drip_{i}", (x, 6 - h, z), (x + 2, 6.4, z + 0.6), "flesh")
    else: m.cube("base", f"drip_{i}", (x, 12 - h, z), (x + 2, 12.4, z + 0.6), "flesh")

# --- The upper mass ----------------------------------------------------------------------------------------------------
m.cube("body", "core", (-10, 18, -9), (10, 30, 9), "flesh")
m.cube("body", "crown", (-7, 30, -6), (7, 36, 6), "flesh")
m.cube("body", "lump_left", (-12, 19, -5), (-9, 27, 5), "flesh")
m.cube("body", "lump_right", (9, 18, -6), (12, 25, 3), "flesh")
m.cube("body", "lump_back", (-6, 29, 4), (5, 33, 9.5), "flesh")
m.cube("body", "lump_belly", (-4, 18, -11), (4, 22, -9), "flesh")


def head(index, parent, origin, yaw, pitch, gape):
    """A chupacabra head facing out of the flesh (it is built facing -Z and turned): skull, open jaw, teeth, eyes, ears."""
    ox, oy, oz = origin
    name = m.group(f"head_{index}", origin, (pitch, yaw, 0), parent)
    m.cube(name, "skull", (ox - 3, oy, oz - 6), (ox + 3, oy + 4, oz + 1), "skin", faces={"down": "mouth"})
    m.cube(name, "nose", (ox - 1, oy + 3, oz - 6.5), (ox + 1, oy + 4, oz - 6), "nose")
    for side in (-1, 1):
        m.cube(name, "ear", (ox + side * 3 - (1.5 if side > 0 else 0), oy + 4, oz - 1), (ox + side * 3 + (0 if side > 0 else 1.5), oy + 6, oz + 0.5), "skin")
        x0 = ox + 2.3 if side > 0 else ox - 3.3
        m.cube(name, "eye", (x0, oy + 2, oz - 4.5), (x0 + 1, oy + 3, oz - 3.5), "eye")
    for cx in (-2.25, -0.75, 0.75, 2.25):   # upper fangs
        m.cube(name, "fang", (ox + cx - 0.4, oy - 1.3, oz - 6), (ox + cx + 0.4, oy, oz - 5.2), "tooth")
    for cx in (-2.6, 2.6):
        for cz in (-4.2, -2.4):
            m.cube(name, "fang", (ox + cx - 0.4, oy - 1.1, oz + cz - 0.4), (ox + cx + 0.4, oy, oz + cz + 0.4), "tooth")
    jaw = m.group(f"jaw_{index}", (ox, oy, oz + 0.5), (-gape, 0, 0), name)
    m.cube(jaw, "jaw", (ox - 2.6, oy - 2, oz - 5.8), (ox + 2.6, oy, oz + 0.5), "skin", faces={"up": "mouth"})
    for cx in (-1.8, -0.6, 0.6, 1.8):
        m.cube(jaw, "fang", (ox + cx - 0.35, oy, oz - 5.6), (ox + cx + 0.35, oy + 1.2, oz - 4.9), "tooth")
    for cx in (-2.2, 2.2):
        for cz in (-3.8, -2.2):
            m.cube(jaw, "fang", (ox + cx - 0.35, oy, oz + cz - 0.35), (ox + cx + 0.35, oy + 1, oz + cz + 0.35), "tooth")


head(1, "body", (0, 33.5, -1), 0, 55, 38)      # on top, howling at the sky: the mortar mouth
head(2, "body", (-5, 23, -7), 20, 5, 30)
head(3, "body", (5, 25, -7), -20, 10, 40)
head(4, "body", (-8, 24, 2), 90, 10, 30)
head(5, "body", (8, 21, -2), -90, 0, 26)
head(6, "body", (0, 24, 7), 180, 15, 34)
head(7, "base", (-6, 14, -8), 15, -5, 30)
head(8, "base", (7, 7, -10), -25, -5, 32)


def spur(parent, index, origin, rotation, length):
    """A bone driven through the flesh, ending in a knuckle."""
    ox, oy, oz = origin
    m.cube(parent, f"bone_{index}", (ox - 0.75, oy - 1, oz - 0.75), (ox + 0.75, oy + length, oz + 0.75), "bone", rotation, origin)
    m.cube(parent, f"bone_{index}_end", (ox - 1.25, oy + length - 1, oz - 1.25), (ox + 1.25, oy + length + 1, oz + 1.25), "bone", rotation, origin)


for i, (o, r, length) in enumerate((((-6, 30, -3), (-20, 0, 35), 9), ((6, 31, 2), (15, 0, -40), 10), ((3, 33, 4), (35, 0, -10), 8),
                                     ((-9, 20, -6), (-50, 0, 50), 7), ((0, 20, 8), (60, 0, 0), 8), ((-3, 35, -4), (-35, 0, 15), 6))):
    spur("body", i + 1, o, r, length)
for i, (o, r, length) in enumerate((((10, 15, -6), (-40, 0, -60), 7), ((-13, 8, 5), (30, 0, 60), 7), ((12, 4, 8), (40, 0, -55), 6))):
    spur("base", i + 7, o, r, length)


# --- The two tentacle arms, drooping from the sides and curling in at the claws ----------------------------------------
def tentacle_arm(side):
    s = -1 if side == "l" else 1   # the creature's left is -X in Blockbench
    def x(v): return v * s
    def box(a, b): return (min(x(a[0]), x(b[0])), a[1], a[2]), (max(x(a[0]), x(b[0])), b[1], b[2])
    yaw, droop = -20 * -s, 30 * -s
    g1 = m.group(f"arm_{side}_1", (x(10), 27, -1), (0, -20 if side == "l" else 20, 30 if side == "l" else -30), "body")
    m.cube(g1, "arm", *box((9, 24.5, -3.5), (16.5, 29.5, 1.5)), "arm")
    g2 = m.group(f"arm_{side}_2", (x(16), 27, -1), (0, 0, 25 if side == "l" else -25), g1)
    m.cube(g2, "arm", *box((15.5, 25, -3), (22.5, 29, 1)), "arm")
    g3 = m.group(f"arm_{side}_3", (x(22), 27, -1), (0, 0, 25 if side == "l" else -25), g2)
    m.cube(g3, "arm", *box((21.5, 25.5, -2.5), (27.5, 28.5, 0.5)), "arm")
    g4 = m.group(f"claw_{side}", (x(27), 27, -1), (0, 0, 20 if side == "l" else -20), g3)
    for z0 in (-3, -1.5, 0):
        m.cube(g4, "claw", *box((27, 26.5, z0), (31.5, 27.5, z0 + 1)), "claw")
    return yaw, droop


tentacle_arm("l")
tentacle_arm("r")


# --- Animations ----------------------------------------------------------------------------------------------------------
PREFIX = "animation.amalgam."
ANIMS = []


class Anim:
    def __init__(self, name, length, loop):
        self.name, self.length, self.loop, self.channels = name, length, loop, {}
        ANIMS.append(self)
    def key(self, bone, channel, *frames):
        self.channels.setdefault(bone, {}).setdefault(channel, []).extend(frames); return self
    def rot(self, bone, *frames): return self.key(bone, "rotation", *frames)
    def pos(self, bone, *frames): return self.key(bone, "position", *frames)
    def scale(self, bone, *frames): return self.key(bone, "scale", *frames)
    def pair(self, bone, channel, *frames):
        self.key(bone % "l", channel, *frames)
        mirrored = [(t, x, -y, -z) if channel == "rotation" else (t, -x, y, z) if channel == "position" else (t, x, y, z) for t, x, y, z in frames]
        return self.key(bone % "r", channel, *mirrored)
    def wave(self, bone, channel, axis, amplitude, period, phase=0.0, base=(0, 0, 0), steps=8, mirror=False):
        frames = []
        for s in range(steps + 1):
            t = self.length * s / steps
            v = list(base); v[axis] += amplitude * math.sin(2 * math.pi * t / period + phase)
            frames.append((round(t, 4), *[round(c, 3) for c in v]))
        if mirror: return self.pair(bone, channel, *frames)
        return self.key(bone, channel, *frames)


HEADS = range(1, 9)

a = Anim("idle", 3.0, "loop")   # the heap breathes, the heads look around and the jaws keep snapping
a.scale("body", (0, 1, 1, 1), (1.5, 1.02, 1.04, 1.02), (3.0, 1, 1, 1))
a.scale("base", (0, 1, 1, 1), (1.5, 1.01, 0.99, 1.01), (3.0, 1, 1, 1))
for i in HEADS:
    a.wave(f"head_{i}", "rotation", 1, 7, 3.0, i * 0.9)
    a.wave(f"jaw_{i}", "rotation", 0, 10, 1.5, i * 1.3, base=(3, 0, 0), steps=12)
a.wave("arm_%s_1", "rotation", 2, 5, 3.0, 0, mirror=True)
a.wave("arm_%s_2", "rotation", 2, 6, 3.0, 0.8, mirror=True)
a.wave("arm_%s_3", "rotation", 2, 8, 3.0, 1.6, mirror=True)
a.wave("claw_%s", "rotation", 2, 10, 1.5, 0, mirror=True)

a = Anim("walk", 2.0, "loop")   # it drags itself along, lurching from side to side
a.pos("root", (0, 0, 0, 0), (0.5, 0, 1.2, 0), (1.0, 0, 0, 0), (1.5, 0, 1.2, 0), (2.0, 0, 0, 0))
a.rot("body", (0, 0, 0, -4), (1.0, 0, 0, 4), (2.0, 0, 0, -4))
a.rot("root", (0, 0, -3, 0), (1.0, 0, 3, 0), (2.0, 0, -3, 0))
a.scale("base", (0, 1, 1, 1), (0.5, 1.05, 0.94, 1.05), (1.0, 1, 1, 1), (1.5, 1.05, 0.94, 1.05), (2.0, 1, 1, 1))
a.wave("arm_%s_1", "rotation", 1, 12, 2.0, 0, mirror=True)
a.wave("arm_%s_2", "rotation", 2, 10, 2.0, 1.0, mirror=True)

a = Anim("launch", 1.2, "once")   # it squeezes down, then the top mouth spits a chupacabra into the sky
a.scale("body", (0, 1, 1, 1), (0.35, 1.1, 0.82, 1.1), (0.55, 0.92, 1.18, 0.92), (0.8, 1.03, 0.97, 1.03), (1.2, 1, 1, 1))
a.scale("base", (0, 1, 1, 1), (0.35, 1.05, 0.9, 1.05), (0.55, 1, 1.05, 1), (1.2, 1, 1, 1))
a.rot("head_1", (0, 0, 0, 0), (0.35, 15, 0, 0), (0.55, -30, 0, 0), (0.9, -20, 0, 0), (1.2, 0, 0, 0))
a.rot("jaw_1", (0, 0, 0, 0), (0.35, -12, 0, 0), (0.55, 40, 0, 0), (0.9, 30, 0, 0), (1.2, 0, 0, 0))
a.pair("arm_%s_1", "rotation", (0, 0, 0, 0), (0.35, 0, 0, 12), (0.55, 0, 0, -35), (1.2, 0, 0, 0))
for i in (2, 3, 4, 5, 6):
    a.rot(f"jaw_{i}", (0, 0, 0, 0), (0.55, 18, 0, 0), (1.2, 0, 0, 0))

a = Anim("pull", 1.6, "once")   # both arms lash forward, seize the animal and haul it into the mouths
a.rot("body", (0, 0, 0, 0), (0.3, 8, 0, 0), (1.1, -4, 0, 0), (1.6, 0, 0, 0))
a.pair("arm_%s_1", "rotation", (0, 0, 0, 0), (0.3, 0, 55, -25), (0.6, 0, 60, -15), (1.1, 0, 20, 10), (1.6, 0, 0, 0))
a.pair("arm_%s_2", "rotation", (0, 0, 0, 0), (0.3, 0, 0, -20), (0.6, 0, 0, -10), (1.1, 0, 0, 15), (1.6, 0, 0, 0))
a.pair("arm_%s_3", "rotation", (0, 0, 0, 0), (0.3, 0, 0, -20), (0.6, 0, 0, 5), (1.1, 0, 0, 20), (1.6, 0, 0, 0))
a.pair("claw_%s", "rotation", (0, 0, 0, 0), (0.3, 0, 0, -30), (0.6, 0, 0, 35), (1.6, 0, 0, 0))
for i in (2, 3, 7, 8):
    a.rot(f"jaw_{i}", (0, 0, 0, 0), (0.6, 10, 0, 0), (1.1, 28, 0, 0), (1.3, -8, 0, 0), (1.6, 0, 0, 0))

a = Anim("hurt", 0.5, "once")
a.rot("body", (0, 0, 0, 0), (0.1, -8, 0, 0), (0.5, 0, 0, 0))
a.scale("body", (0, 1, 1, 1), (0.1, 1.05, 0.95, 1.05), (0.5, 1, 1, 1))
for i in HEADS:
    a.rot(f"head_{i}", (0, 0, 0, 0), (0.1, -10, 0, 0), (0.5, 0, 0, 0))
    a.rot(f"jaw_{i}", (0, 0, 0, 0), (0.1, 25, 0, 0), (0.5, 0, 0, 0))

a = Anim("death", 2.0, "hold")   # it slumps into a puddle of flesh, the heads drooping
a.scale("root", (0, 1, 1, 1), (1.2, 1.15, 0.6, 1.15), (2.0, 1.25, 0.35, 1.25))
a.rot("body", (0, 0, 0, 0), (1.0, 0, 0, 6), (2.0, 4, 0, 8))
for i in HEADS:
    a.rot(f"head_{i}", (0, 0, 0, 0), (1.0, 35, 0, 0), (2.0, 45, 0, 0))
    a.rot(f"jaw_{i}", (0, 0, 0, 0), (1.0, 30, 0, 0), (2.0, 30, 0, 0))
a.pair("arm_%s_1", "rotation", (0, 0, 0, 0), (1.0, 0, 0, 30), (2.0, 0, 0, 45))
a.pair("arm_%s_2", "rotation", (0, 0, 0, 0), (2.0, 0, 0, 25))

a = Anim("form", 1.5, "once")   # it rises out of the fused chupacabras
a.scale("root", (0, 0.2, 0.2, 0.2), (0.6, 0.8, 1.2, 0.8), (1.0, 1.1, 0.9, 1.1), (1.5, 1, 1, 1))
a.rot("root", (0, 0, -40, 0), (1.5, 0, 0, 0))
for i in HEADS:
    a.rot(f"jaw_{i}", (0, 0, 0, 0), (0.8, 35, 0, 0), (1.5, 0, 0, 0))


def animations():
    groups = {g["name"]: g["uuid"] for g in m.groups}
    out = []
    for a in ANIMS:
        animators = {}
        for bone, channels in a.channels.items():
            if bone not in groups: raise SystemExit(f"{a.name}: osso desconhecido {bone}")
            frames = []
            for channel, keys in channels.items():
                seen = {}
                for t, x, y, z in keys: seen[round(t, 4)] = (x, y, z)
                for t in sorted(seen):
                    x, y, z = seen[t]
                    frames.append({"channel": channel, "data_points": [{"x": str(round(x, 3)), "y": str(round(y, 3)), "z": str(round(z, 3))}],
                                   "uuid": uid(), "time": t, "color": -1, "interpolation": "catmullrom"})
            animators[groups[bone]] = {"name": bone, "type": "bone", "rotation_global": False, "quaternion_interpolation": False, "keyframes": frames}
        out.append({"uuid": uid(), "name": PREFIX + a.name, "loop": a.loop, "override": False, "length": a.length, "snapping": 100,
                    "selected": False, "group_name": "", "scope": 0, "anim_time_update": "", "blend_weight": "", "start_delay": "",
                    "loop_delay": "", "animators": animators})
    return out


if __name__ == "__main__":
    texture = m.pack_and_paint()
    buffer = io.BytesIO(); texture.save(buffer, "PNG")
    model = {
        "meta": {"format_version": "5.0", "model_format": "free", "box_uv": False},
        "name": "amalgam", "model_identifier": "amalgam", "visible_box": [4, 4, 0], "variable_placeholders": "",
        "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {},
        "resolution": {"width": SIZE, "height": SIZE},
        "elements": m.elements, "groups": m.groups, "outliner": m.outliner,
        "textures": [{"name": "amalgam.png", "path": "", "folder": "", "namespace": "", "id": "0", "group": "", "scope": 0,
                      "width": SIZE, "height": SIZE, "uv_width": SIZE, "uv_height": SIZE, "particle": False, "use_as_default": False,
                      "layers_enabled": False, "sync_to_project": "", "file_format": "png", "render_mode": "default", "render_sides": "auto",
                      "wrap_mode": "limited", "pbr_channel": "color", "fps": 7, "force_translucent": False, "frame_time": 1,
                      "frame_order_type": "loop", "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True,
                      "saved": False, "uuid": uid(), "source": "data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode()}],
        "animations": animations(),
    }
    with open(OUT, "w", encoding="utf-8") as f: json.dump(model, f, ensure_ascii=False)
    print(f"Amalgama.bbmodel: {len(m.groups)} grupos, {len(m.elements)} cubos, {len(ANIMS)} animações")
