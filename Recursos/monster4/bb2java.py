"""Blockbench (modded_entity, box UV, flipped Y) -> Mojang-mapped Java model geometry, like Blockbench's 1.17+ export.

Everything sits inside a "bounce" pivot at the model's feet (offset 0, 24, 0), as in the mod's other monster models.
Blockbench space: Y up, X right; model space: Y down, X mirrored. A point p maps to (-p.x, -p.y, p.z) under bounce.
"""
import json, math, re, sys

def f(v):
    v = round(v, 4)
    if v == 0: v = 0.0
    return f"{v}F"

def mc(p): return (-p[0], -p[1], p[2])
def sub(a, b): return tuple(a[i] - b[i] for i in range(3))

def convert(path):
    d = json.load(open(path, encoding="utf-8"))
    elements = {e["uuid"]: e for e in d["elements"]}
    groups = {g["uuid"]: g for g in d.get("groups", [])}
    tw, th = d["resolution"]["width"], d["resolution"]["height"]
    lines, bones, used = [], [], set()

    def unique(name):
        base = re.sub(r"[^a-z0-9_]", "_", name.lower()) or "part"
        n, i = base, 1
        while n in used: i += 1; n = f"{base}{i}"
        used.add(n); return n

    def cube(builder, e, pivot_mc):
        frm, to = e["from"], e["to"]
        size = [to[i] - frm[i] for i in range(3)]
        mn = sub((-to[0], -to[1], frm[2]), pivot_mc)
        uv = e.get("uv_offset", [0, 0])
        infl = e.get("inflate", 0)
        mirror = ".mirror()" if e.get("mirror_uv") else ""
        unmirror = ".mirror(false)" if e.get("mirror_uv") else ""
        return (f"{builder}.texOffs({uv[0]}, {uv[1]}){mirror}.addBox({f(mn[0])}, {f(mn[1])}, {f(mn[2])}, {f(size[0])}, {f(size[1])}, {f(size[2])}, "
                f"new CubeDeformation({f(infl)})){unmirror}")

    def emit_group(entry, parent_var, parent_origin):
        info = groups.get(entry["uuid"], entry)
        name = unique(info["name"])
        origin = info.get("origin", [0, 0, 0]); rot = info.get("rotation", [0, 0, 0])
        off = sub(mc(origin), mc(parent_origin))
        plain = [c for c in entry.get("children", []) if isinstance(c, str) and c in elements and not any(elements[c].get("rotation", [0, 0, 0]))]
        rotated = [c for c in entry.get("children", []) if isinstance(c, str) and c in elements and any(elements[c].get("rotation", [0, 0, 0]))]
        builder = "CubeListBuilder.create()" + "".join("\n\t\t\t\t" + cube("", elements[c], mc(origin)) for c in plain)
        pose = (f"PartPose.offsetAndRotation({f(off[0])}, {f(off[1])}, {f(off[2])}, {f(math.radians(-rot[0]))}, {f(math.radians(-rot[1]))}, {f(math.radians(rot[2]))})"
                if any(rot) else f"PartPose.offset({f(off[0])}, {f(off[1])}, {f(off[2])})")
        lines.append(f"\t\tPartDefinition {name} = {parent_var}.addOrReplaceChild(\"{name}\", {builder}, {pose});")
        bones.append((name, parent_var))
        for i, c in enumerate(rotated):
            e = elements[c]; r = e["rotation"]; o = e.get("origin", [0, 0, 0])
            roff = sub(mc(o), mc(origin))
            lines.append(f"\t\t{name}.addOrReplaceChild(\"{name}_r{i + 1}\", CubeListBuilder.create(){cube('', e, mc(o))}, "
                         f"PartPose.offsetAndRotation({f(roff[0])}, {f(roff[1])}, {f(roff[2])}, {f(math.radians(-r[0]))}, {f(math.radians(-r[1]))}, {f(math.radians(r[2]))}));")
        for c in entry.get("children", []):
            if isinstance(c, dict): emit_group(c, name, origin)

    loose = [c for c in d["outliner"] if isinstance(c, str)]
    if loose:
        emit_group({"uuid": "_loose", "name": "loose", "origin": [0, 0, 0], "children": loose}, "bounce", [0, 0, 0])
    for entry in d["outliner"]:
        if isinstance(entry, dict): emit_group(entry, "bounce", [0, 0, 0])
    return "\n".join(lines), bones, tw, th

if __name__ == "__main__":
    code, bones, tw, th = convert(sys.argv[1])
    print(code); print(bones, tw, th)
