"""Rebuilds Blockbench projects (.bbmodel, Modded Entity, box UV) from the mod's own Java entity models, with the
current skin embedded, so every mob has an editable model here even when no original file was kept (Scathrax...)
or the model was changed in code (re-rigs, the Royal Saurophaganax's jaw, Lord Golem's rolling cube...).

It reads createBodyLayer() exactly as Blockbench exports it: every part becomes a group with its pivot and rotation,
every box a cube with its UV offset, size, inflation and mirroring. Part offsets are relative to the parent's pivot,
so absolute pivots are their sums; Java model space has Y down and X mirrored, Blockbench's pivot height is 24:
    blockbench = (-x, 24 - y, z), rotation = (-xRot, -yRot, zRot) in degrees.
Usage: python java2bbmodel.py   (from the project folder; writes Recursos/<Name>.bbmodel)
"""
import base64, json, math, os, re, uuid

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "src", "main", "java", "net", "megonha", "ucdm", "client")
GEN = os.path.join(ROOT, "build", "generated", "sources", "blockbench", "net", "megonha", "ucdm", "client")
TEX = os.path.join(ROOT, "build", "resources", "main", "assets", "ucdm", "textures", "entity")
OUT = os.path.join(ROOT, "Recursos")

MODELS = [  # (output name, Java model, skin)
    ("Bogaras", "BogarasModel", "bogaras"), ("JumpyLurker", "JumpyLurkerModel", "jumpy_lurker"),
    ("KingLurker", "KingLurkerModel", "king_lurker"), ("KokoSeko", "KokoSekoModel", "koko_seko"),
    ("LordGolem", "LordGolemModel", "lord_golem"), ("MadeInSauron", "MadeInSauronModel", "made_in_sauron"),
    ("MaterNaturaGaia", "MaterNaturaGaiaModel", "mater_natura_gaia"), ("Megahorn", "MegahornModel", "megahorn"),
    ("Monochromatic", "MonochromaticModel", "monochromatic"), ("NexusDrone", "NexusDroneModel", "nexus_drone"),
    ("Pancake", "PancakeModel", "pancake"), ("Penasyd", "PenasydModel", "penasyd"),
    ("RoyalSaurophaganax", "SaurophaganaxModel", "saurophaganax"), ("Scathrax", "ScathraxModel", "scathrax"),
    ("Sukito", "SukitoModel", "sukito"), ("Xalthurion", "XalthurionModel", "xalthurion"), ("Zasworder", "ZasworderModel", "zasworder"),
]

def number(text):
    text = text.strip().replace("Mth.PI", str(math.pi)).replace("(float) Math.PI", str(math.pi)).replace("Math.PI", str(math.pi))
    text = re.sub(r"(\d)[Ff]\b", r"\1", re.sub(r"\(float\)", "", text))
    return float(eval(text, {"__builtins__": {}}))

def split_args(text):
    """Splits a call's arguments at the commas outside any parentheses."""
    parts, depth, current = [], 0, ""
    for ch in text:
        if ch == "(" : depth += 1
        elif ch == ")": depth -= 1
        if ch == "," and depth == 0: parts.append(current); current = ""
        else: current += ch
    parts.append(current)
    return [p.strip() for p in parts]

def call_args(text, start):
    """The text inside the parentheses that open at text[start]."""
    depth = 0
    for i in range(start, len(text)):
        if text[i] == "(": depth += 1
        elif text[i] == ")":
            depth -= 1
            if depth == 0: return text[start + 1:i]
    raise ValueError("unbalanced")

def body_of(source):
    start = source.index("createBodyLayer()")
    brace = source.index("{", start); depth = 0
    for i in range(brace, len(source)):
        if source[i] == "{": depth += 1
        elif source[i] == "}":
            depth -= 1
            if depth == 0: return source[brace + 1:i]

def cubes(builder):
    out, u, v, mirror = [], 0, 0, False
    for m in re.finditer(r"\.(texOffs|mirror|addBox)\(", builder):
        args = split_args(call_args(builder, m.end() - 1))
        if m.group(1) == "texOffs": u, v = int(number(args[0])), int(number(args[1]))
        elif m.group(1) == "mirror": mirror = args == [""] or args[0] == "true"
        else:
            if args[0].startswith('"'): args = args[1:]   # addBox("name", ...) variant
            x, y, z, w, h, d = (number(a) for a in args[:6])
            inflate = 0.0
            for extra in args[6:]:
                if "CubeDeformation" in extra: inflate = number(call_args(extra, extra.index("(")).split(",")[0])
                elif extra in ("true", "false"): mirror = mirror or extra == "true"
            out.append(dict(u=u, v=v, box=(x, y, z, w, h, d), inflate=inflate, mirror=mirror))
    return out

def pose(text):
    text = text.strip()
    if text.startswith("PartPose.ZERO"): return (0, 0, 0), (0, 0, 0)
    args = [number(a) for a in split_args(call_args(text, text.index("(")))]
    if text.startswith("PartPose.offsetAndRotation"): return tuple(args[:3]), tuple(args[3:6])
    if text.startswith("PartPose.offset"): return tuple(args[:3]), (0, 0, 0)
    if text.startswith("PartPose.rotation"): return (0, 0, 0), tuple(args[:3])
    raise ValueError("unknown pose " + text[:40])

def unroll(body):
    """Hand-written models may place parts in a loop over a small table, like Nexus Drone's four rotors:
    float[][] spots = {{...}, ...}; for (int i = 0; i < 4; i++) hull.addOrReplaceChild("rotor" + i, ..., spots[i][0] ...);
    each such loop is written out once per turn, with the table's numbers in place."""
    tables = {m.group(1): [[c.strip() for c in row.split(",")] for row in re.findall(r"\{([^{}]*)\}", m.group(2))]
              for m in re.finditer(r"float\[\]\[\] (\w+) = \{(.*?)\};", body, flags=re.S)}
    body = re.sub(r"float\[\]\[\] \w+ = \{.*?\};", "", body, flags=re.S)
    def expand(m):
        var, count, statement = m.group(1), int(m.group(2)), m.group(3)
        out = []
        for i in range(count):
            s = re.sub(r'"([^"]*)" \+ ' + var + r"\b", lambda q: f'"{q.group(1)}{i}"', statement)
            s = re.sub(r"(\w+)\[" + var + r"\]\[(\d+)\]", lambda q: tables[q.group(1)][i][int(q.group(2))], s)
            out.append(s)
        return ";".join(out) + ";"
    return re.sub(r"for \(int (\w+) = 0; \1 < (\d+); \1\+\+\)\s*([^;]*);", expand, body, flags=re.S)

def parse(source):
    """Parts in declaration order: index, name, parent index (None at the root), pivot offset, rotation, cubes."""
    parts, variables = [], {}
    body = re.sub(r"/\*.*?\*/", "", re.sub(r"//[^\n]*", "", body_of(source)), flags=re.S)   # comments may hold commas
    body = unroll(body)
    for statement in body.split(";"):
        statement = " ".join(statement.split())
        found = re.search(r"(?:PartDefinition (\w+) = )?(\w+)\.addOrReplaceChild\(", statement)
        if not found:
            alias = re.search(r"PartDefinition (\w+) = (\w+)\.getRoot\(\)", statement)
            if alias: variables[alias.group(1)] = None
            continue
        args = split_args(call_args(statement, found.end() - 1))
        name = args[0].strip('"')
        parent = variables.get(found.group(2))
        offset, rotation = pose(args[2])
        parts.append(dict(id=len(parts), name=name, parent=parent, offset=offset, rotation=rotation, cubes=cubes(args[1])))
        if found.group(1): variables[found.group(1)] = len(parts) - 1
    return parts

def box_faces(u, v, w, h, d):
    return {"north": {"uv": [u + d, v + d, u + d + w, v + d + h], "texture": 0}, "east": {"uv": [u, v + d, u + d, v + d + h], "texture": 0},
            "south": {"uv": [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h], "texture": 0}, "west": {"uv": [u + d + w, v + d, u + 2 * d + w, v + d + h], "texture": 0},
            "up": {"uv": [u + d + w, v + d, u + d, v], "texture": 0}, "down": {"uv": [u + d + 2 * w, v, u + d + w, v + d], "texture": 0}}

def r(x): return round(x, 5) + 0.0

def convert(name, model, skin):
    path = os.path.join(SRC, model + ".java")
    if not os.path.exists(path): path = os.path.join(GEN, model + ".java")
    source = open(path, encoding="utf-8").read()
    width, height = (int(n) for n in re.search(r"LayerDefinition\.create\(\w+, (\d+), (\d+)\)", source).groups())
    parts = parse(source)
    absolute, groups, elements, nodes, outliner = {}, [], [], {}, []
    for part in parts:
        base = absolute[part["parent"]] if part["parent"] is not None else (0, 0, 0)
        pivot = tuple(base[i] + part["offset"][i] for i in range(3)); absolute[part["id"]] = pivot
        gid = str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/{part['id']}"))
        rx, ry, rz = part["rotation"]
        groups.append({"name": part["name"], "uuid": gid, "export": True, "locked": False, "scope": 0, "visibility": True,
                       "origin": [r(-pivot[0]), r(24 - pivot[1]), r(pivot[2])],
                       "rotation": [r(-math.degrees(rx)), r(-math.degrees(ry)), r(math.degrees(rz))],
                       "color": 0, "reset": False, "shade": True, "mirror_uv": False, "autouv": 0, "isOpen": False})
        node = {"uuid": gid, "isOpen": False, "children": []}; nodes[part["id"]] = node
        for i, c in enumerate(part["cubes"]):
            x, y, z, w, h, d = c["box"]
            lo = (pivot[0] + x, pivot[1] + y, pivot[2] + z)
            eid = str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/{part['id']}/{i}"))
            elements.append({"name": part["name"] if len(part["cubes"]) == 1 else f"{part['name']}_{i + 1}", "box_uv": True, "render_order": "default",
                             "locked": False, "export": True, "scope": 0, "allow_mirror_modeling": True,
                             "from": [r(-(lo[0] + w)), r(24 - (lo[1] + h)), r(lo[2])], "to": [r(-lo[0]), r(24 - lo[1]), r(lo[2] + d)],
                             "autouv": 0, "color": len(elements) % 8, "inflate": c["inflate"], "rotation": [0, 0, 0],
                             "origin": [r(-pivot[0]), r(24 - pivot[1]), r(pivot[2])], "uv_offset": [c["u"], c["v"]], "mirror_uv": c["mirror"],
                             "faces": box_faces(c["u"], c["v"], w, h, d), "type": "cube", "uuid": eid})
            node["children"].append(eid)
        (nodes[part["parent"]]["children"] if part["parent"] is not None else outliner).append(node)
    png = open(os.path.join(TEX, skin + ".png"), "rb").read()
    texture = {"name": skin + ".png", "relative_path": skin + ".png", "folder": "entity", "namespace": "ucdm", "id": "0", "scope": 0,
               "width": width, "height": height, "uv_width": width, "uv_height": height, "particle": False, "render_mode": "default",
               "render_sides": "auto", "wrap_mode": "limited", "visible": True, "internal": True, "saved": True,
               "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, name + "/texture")), "source": "data:image/png;base64," + base64.b64encode(png).decode()}
    project = {"meta": {"format_version": "5.0", "model_format": "modded_entity", "box_uv": True}, "name": name, "model_identifier": "",
               "modded_entity_entity_class": "", "modded_entity_version": "1.17", "modded_entity_flip_y": True, "visible_box": [1, 1, 0],
               "variable_placeholders": "", "variable_placeholder_buttons": [], "timeline_setups": [], "unhandled_root_fields": {},
               "resolution": {"width": width, "height": height}, "elements": elements, "groups": groups, "outliner": outliner, "textures": [texture]}
    json.dump(project, open(os.path.join(OUT, name + ".bbmodel"), "w", encoding="utf-8"))
    boxes = source[source.index("createBodyLayer()"):].count(".addBox(")
    return len(elements), boxes

if __name__ == "__main__":
    for name, model, skin in MODELS:
        made, expected = convert(name, model, skin)
        print(f"{name}: {made} cubes" + ("" if made == expected else f"  (Java has {expected} addBox calls!)"))
