"""
Exporta modelos do Blockbench (formato livre, UV por face) para o renderizador próprio do UCDM (client/bb/BbModel.java):

  src/main/resources/assets/ucdm/bbmodel/<nome>.json   ossos, quads já rotacionados e as animações
  Recursos/sageki/texturas/<nome>.png   a textura embutida, sem nenhuma alteração (o build.gradle copia para
                                        assets/ucdm/textures/entity)

O modelo vanilla (ModelPart) não aceita UV por face nem cubos girados em mais de um eixo, que o Sageki usa muito; aqui
cada cubo vira 6 quads já girados (rotação do próprio cubo, ordem ZYX como no Blockbench) e com o inflate aplicado,
em coordenadas do espaço de modelo do Minecraft (x e y invertidos, chão em y=24) relativas ao pivô do osso. Os ossos
guardam o pivô relativo ao pai e a rotação de repouso; as animações vão com os valores no padrão das animações
vanilla (rotação como no Blockbench, posição com y invertido), para o Java só somar e interpolar.

As animações feitas no próprio Blockbench 5 têm os sinais trocados em relação ao padrão vanilla (rotação X e Y, posição
X): `flip=-1` desfaz a troca. As do Sageki e do Amálgama são exportadas como estão (`flip=1`).

Rode com:  python Recursos/sageki/exportar.py   (exporta o Sageki e o Amálgama)
O Anker e o Terrachio usam estas mesmas funções: Recursos/monster6/exportar_modelos.py.
"""
import base64, io, json, math, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "ucdm")


def mc(p): return (-p[0], 24 - p[1], p[2])
def sub(a, b): return tuple(a[i] - b[i] for i in range(3))


def rotation_matrix(deg):
    """Blockbench/three.js Euler 'ZYX': M = Rz * Ry * Rx (x applied first)."""
    x, y, z = (math.radians(v) for v in deg)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    rx = ((1, 0, 0), (0, cx, -sx), (0, sx, cx))
    ry = ((cy, 0, sy), (0, 1, 0), (-sy, 0, cy))
    rz = ((cz, -sz, 0), (sz, cz, 0), (0, 0, 1))
    def mul(a, b): return tuple(tuple(sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)) for i in range(3))
    return mul(rz, mul(ry, rx))


def apply(m, v): return tuple(sum(m[i][k] * v[k] for k in range(3)) for i in range(3))


# Corners of each face as seen from outside: top-left, top-right, bottom-right, bottom-left; and its outward normal.
def face_corners(face, a, b):
    x0, y0, z0 = a; x1, y1, z1 = b
    return {
        "north": (((x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)), (0, 0, -1)),
        "south": (((x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)), (0, 0, 1)),
        "east": (((x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)), (1, 0, 0)),
        "west": (((x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)), (-1, 0, 0)),
        "up": (((x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)), (0, 1, 0)),
        "down": (((x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)), (0, -1, 0)),
    }[face]


def number(v):
    try: return float(v)
    except (TypeError, ValueError): return 0.0


def export(path, name, textures=None, edit=None, flip=1):
    """`textures`: pasta da textura (padrão: texturas/ aqui); `edit(bones, animations)`: ajustes antes de gravar."""
    # `flip`: sinal das rotações X/Y e da posição X das animações; um número, ou uma função nome da animação -> sinal
    sign_of = flip if callable(flip) else lambda _: flip
    model = json.load(open(path, encoding="utf-8"))
    tw, th = model["resolution"]["width"], model["resolution"]["height"]
    texture = model["textures"][0]
    uw, uh = texture.get("uv_width", tw), texture.get("uv_height", th)
    groups = {g["uuid"]: g for g in model.get("groups", [])}
    elements = {e["uuid"]: e for e in model["elements"]}
    bones, quads_total = [], 0

    def cube_quads(e, pivot_mc):
        inflate = e.get("inflate", 0)
        a = tuple(e["from"][i] - inflate for i in range(3)); b = tuple(e["to"][i] + inflate for i in range(3))
        rot = e.get("rotation", [0, 0, 0]); origin = e.get("origin", [0, 0, 0])
        m = rotation_matrix(rot)
        out = []
        for face, data in e.get("faces", {}).items():
            if data.get("texture") is None or "uv" not in data: continue
            u1, v1, u2, v2 = data["uv"]
            if u1 == u2 or v1 == v2: continue   # a zero-area face is not drawn in Blockbench either
            corners, normal = face_corners(face, a, b)
            uvs = [(u1, v1), (u2, v1), (u2, v2), (u1, v2)]
            turns = int(data.get("rotation", 0)) // 90 % 4
            uvs = uvs[-turns:] + uvs[:-turns] if turns else uvs
            quad = []
            for corner, (u, v) in zip(corners, uvs):
                p = tuple(apply(m, sub(corner, origin))[i] + origin[i] for i in range(3))
                rel = sub(mc(p), pivot_mc)
                quad += [round(rel[0], 4), round(rel[1], 4), round(rel[2], 4), round(u / uw, 6), round(v / uh, 6)]
            n = apply(m, normal)
            quad += [round(-n[0], 4), round(-n[1], 4), round(n[2], 4)]
            out.append(quad)
        return out

    def walk(entry, parent_index, parent_origin):
        nonlocal quads_total
        info = groups.get(entry["uuid"], entry)
        origin = info.get("origin", [0, 0, 0]); rot = info.get("rotation", [0, 0, 0])
        pivot = mc(origin)
        offset = pivot if parent_index < 0 else sub(pivot, mc(parent_origin))
        quads = []
        for child in entry.get("children", []):
            if isinstance(child, str) and child in elements and elements[child].get("type", "cube") == "cube" and elements[child].get("visibility", True) is not False:
                quads += cube_quads(elements[child], pivot)
        index = len(bones)
        bones.append({"name": info["name"], "parent": parent_index, "pivot": [round(c, 4) for c in offset],
                      "rot": [round(math.radians(-rot[0]), 6), round(math.radians(-rot[1]), 6), round(math.radians(rot[2]), 6)],
                      "quads": [v for q in quads for v in q]})
        quads_total += len(quads)
        for child in entry.get("children", []):
            if isinstance(child, dict): walk(child, index, origin)

    loose = [c for c in model["outliner"] if isinstance(c, str)]
    if loose: walk({"uuid": "_loose", "name": "loose", "origin": [0, 0, 0], "children": loose}, -1, [0, 0, 0])
    for entry in model["outliner"]:
        if isinstance(entry, dict): walk(entry, -1, [0, 0, 0])

    animations = {}
    for a in model.get("animations", []):
        short = a["name"].split(".")[-1]
        channels, sign = {}, sign_of(short)
        for animator in a.get("animators", {}).values():
            keyframes = animator.get("keyframes", [])
            if not keyframes or animator.get("type", "bone") != "bone": continue
            bone = {}
            for channel in ("rotation", "position", "scale"):
                keys = sorted((k for k in keyframes if k["channel"] == channel), key=lambda k: k["time"])
                if not keys: continue
                frames = []
                for k in keys:
                    p = k["data_points"][0]
                    x, y, z = number(p.get("x")), number(p.get("y")), number(p.get("z"))
                    if channel == "position": x, y = x * sign, -y
                    elif channel == "rotation": x, y = x * sign, y * sign
                    interp = {"linear": 0, "catmullrom": 1, "step": 2}.get(k.get("interpolation", "linear"), 0)
                    frames.append([round(k["time"], 4), round(x, 4), round(y, 4), round(z, 4), interp])
                bone[channel] = frames
            if bone: channels[animator["name"]] = bone
        animations[short] = {"length": a["length"], "loop": a.get("loop", "once"), "bones": channels}

    if edit: edit(bones, animations)
    os.makedirs(os.path.join(ASSETS, "bbmodel"), exist_ok=True)
    with open(os.path.join(ASSETS, "bbmodel", name + ".json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({"texture": [tw, th], "bones": bones, "animations": animations}, f, separators=(",", ":"))
    source = texture.get("source", "")
    if source.startswith("data:image"):
        data = base64.b64decode(source.split(",", 1)[1])
        textures = textures or os.path.join(HERE, "texturas")
        os.makedirs(textures, exist_ok=True)
        with open(os.path.join(textures, name + ".png"), "wb") as f: f.write(data)
    print(f"{name}: {len(bones)} ossos, {quads_total} quads, {len(animations)} animações")


# As dez animações que vieram com o modelo estão na convenção do Blockbench 5 (sinais opostos aos das feitas por animacoes.py)
ORIGINAIS = {"idle", "walk", "run", "hurt", "attack_claw", "attack_bite", "attack_tentacles", "breath", "rush", "leap"}

if __name__ == "__main__":
    export(os.path.join(HERE, "Sageki.bbmodel"), "sageki_kyiozaki", flip=lambda name: -1 if name in ORIGINAIS else 1)
    amalgam = os.path.join(HERE, "Amalgama.bbmodel")
    if os.path.exists(amalgam): export(amalgam, "amalgam")
