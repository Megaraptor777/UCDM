"""Monster Update VIII (Mesozoic): gera os modelos Java (src/main/java/net/megonha/ucdm/client/*Model.java) a partir
dos .bbmodel de Recursos/monster8/modelos, com as animações escritas à mão. Usa o conversor de Recursos/monster4.

Antes de converter, os modelos são rearmados para as animações (a geometria e as UVs dos cubos não mudam; só alguns
pivôs de grupo mudam de lugar, para as articulações ficarem onde a perna ou o pescoço se dobram):
- Sauronyx: a mandíbula vira um osso próprio; a cauda vira dois ossos e os bracinhos, dois;
- Shogalla: a mandíbula (com os dentes de baixo) vira um osso; a cauda, três; as pernas articulam no quadril;
- Stegas: a cauda (com as placas e os espinhos da ponta) vira dois ossos;
- Ulliemurus: o pescoço carrega a cabeça; a cauda vira dois ossos; o corpo, o pescoço e as patas da frente ficam
  num osso "front" articulado no quadril, para ele empinar sobre as patas de trás; as pernas articulam no ombro e no
  quadril, e não mais no pé.
Os planos sem espessura (cristas, espinhos) desenham uma face só: as entidades são desenhadas sem descartar o verso,
então ela aparece dos dois lados, sem as duas faces piscarem uma sobre a outra. (Dar espessura ao plano deslocava a
textura e a borda pegava pixels vizinhos, uma linha solta atrás dos espinhos do Shogalla.)
Rode com:  python Recursos/monster8/gerar_modelos.py
"""
import json, os, re, sys, uuid
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import bb2java
OUT = os.path.join(HERE, "..", "..", "src", "main", "java", "net", "megonha", "ucdm", "client")
HEADER = open(os.path.join(HERE, "..", "monster6", "modelo.java.txt"), encoding="utf-8").read().replace("monster6/gerar_modelos.py", "monster8/gerar_modelos.py")

def load(name): return json.load(open(os.path.join(HERE, "modelos", name + ".bbmodel"), encoding="utf-8"))
def groups(d): return {g["uuid"]: g for g in d.get("groups", [])}
def named(d, entry): return groups(d).get(entry["uuid"], entry)["name"]
def new_group(d, name, origin, seed, children):
    g = {"uuid": str(uuid.UUID(int=seed)), "name": name, "origin": origin, "rotation": [0, 0, 0]}
    if "groups" in d: d["groups"].append(g); return {"uuid": g["uuid"], "children": children}
    return dict(g, children=children)
def find(d, name, nodes=None):
    for n in (nodes if nodes is not None else d["outliner"]):
        if isinstance(n, dict):
            if named(d, n).lower() == name: return n
            r = find(d, name, n.get("children", []))
            if r: return r
    return None
def take(d, group, test):
    """Pulls the cubes of a group that pass the test out of it."""
    els = {e["uuid"]: e for e in d["elements"]}
    picked = [c for c in group["children"] if isinstance(c, str) and test(els[c])]
    group["children"] = [c for c in group["children"] if c not in picked]
    return picked
def move_origin(d, name, origin): groups(d)[find(d, name)["uuid"]]["origin"] = origin
def detach(d, node):
    def strip(nodes):
        for n in nodes:
            if isinstance(n, dict) and n is not node:
                if node in n.get("children", []): n["children"].remove(node); return True
                if strip(n.get("children", [])): return True
        return False
    if node in d["outliner"]: d["outliner"].remove(node)
    else: strip(d["outliner"])
def rig_sauronyx(d):
    head, body = find(d, "head"), find(d, "body")
    jaw = take(d, head, lambda e: e["to"][1] <= 22.8 and e["to"][0] - e["from"][0] > 1)
    head["children"].append(new_group(d, "jaw", [0, 22, -20.5], 0x8a01, jaw))
    tail_tip = take(d, body, lambda e: e["from"][2] >= 25)
    tail = take(d, body, lambda e: e["from"][2] >= 6)
    body["children"].append(new_group(d, "tail", [0, 15, 7], 0x8a02, tail + [new_group(d, "tail2", [0, 9, 26], 0x8a03, tail_tip)]))
    for side, name, seed in ((1, "arm1", 0x8a04), (-1, "arm2", 0x8a05)):
        arm = take(d, body, lambda e, s=side: min(e["from"][0] * s, e["to"][0] * s) >= 2.8 and e["to"][1] <= 17.4 and e["to"][2] <= -3.7)
        body["children"].append(new_group(d, name, [5 * side, 16, -5.3], seed, arm))
    return d

def rig_shogalla(d):
    head, body = find(d, "head"), find(d, "body")
    jaw = take(d, head, lambda e: e["from"][1] >= 51.9 and e["to"][1] <= 60.1 and e["from"][2] < -17.9 and not (e["from"][1] >= 56.9 and e["to"][0] - e["from"][0] > 2))
    head["children"].append(new_group(d, "jaw", [0, 55, -17], 0x8b01, jaw))
    t3 = take(d, body, lambda e: e["from"][2] >= 34)
    t2 = take(d, body, lambda e: e["from"][2] >= 17.9)
    t1 = take(d, body, lambda e: e["from"][2] >= 5.9 and e["to"][0] - e["from"][0] > 1)
    body["children"].append(new_group(d, "tail", [0, 18, 6], 0x8b02, t1 + [new_group(d, "tail2", [0, 18, 18], 0x8b03, t2 + [new_group(d, "tail3", [0, 15, 34], 0x8b04, t3)])]))
    move_origin(d, "leg1", [16, 22, -5]); move_origin(d, "leg2", [-16, 22, -5])
    return d

def rig_stegas(d):
    body = find(d, "body")
    t2 = take(d, body, lambda e: e["from"][2] >= 33 or e.get("origin", [0, 0, 0])[2] >= 40)
    t1 = take(d, body, lambda e: e["from"][2] >= 21)
    body["children"].append(new_group(d, "tail", [0, 20, 21], 0x8c01, t1 + [new_group(d, "tail2", [0, 20, 34], 0x8c02, t2)]))
    return d

def rig_ulliemurus(d):
    head, body = find(d, "head"), find(d, "body")
    neck = take(d, body, lambda e: e["from"][1] >= 44.9)
    detach(d, head)
    body["children"].append(new_group(d, "neck", [0, 45, -5], 0x8d01, neck + [head]))
    t2 = take(d, body, lambda e: e["from"][2] >= 35.9)
    t1 = take(d, body, lambda e: e["from"][2] >= 27.9)
    body["children"].append(new_group(d, "tail", [0, 20, 30], 0x8d02, t1 + [new_group(d, "tail2", [0, 10, 38], 0x8d03, t2)]))
    for name, o in (("leg1", [5, 32, -2]), ("leg2", [-5, 32, -2]), ("leg3", [5, 28, 11]), ("leg4", [-5, 28, 11])): move_origin(d, name, o)
    leg1, leg2 = find(d, "leg1"), find(d, "leg2")
    for n in (body, leg1, leg2): detach(d, n)
    d["outliner"].insert(0, new_group(d, "front", [0, 28, 11], 0x8d04, [body, leg1, leg2]))
    return d

def geometry(name, rig):
    d = rig(load(name))
    path = os.path.join(HERE, f"_{name}_rig.bbmodel")
    json.dump(d, open(path, "w", encoding="utf-8"))
    code, bones, w, h = bb2java.convert(path)
    os.remove(path)
    return only_plane_faces(code.replace("\t\t", "        ").replace("\t", "    "), os.path.join(HERE, "originais", name + ".png"), w), w, h

def plane_faces(axis, u, v, dx, dy, dz):
    """The two faces of a plane flat along an axis, and where box UV puts them on the texture, as ModelPart.Cube lays
    them out: (face, u from, u to, v from, v to)."""
    if axis == 0: return [("WEST", u, u + dz, v + dz, v + dz + dy), ("EAST", u + dz, u + 2 * dz, v + dz, v + dz + dy)]
    if axis == 1: return [("DOWN", u + dz, u + dz + dx, v, v + dz), ("UP", u + dz + dx, u + dz + 2 * dx, v, v + dz)]
    return [("NORTH", u + dz, u + dz + dx, v + dz, v + dz + dy), ("SOUTH", u + 2 * dz + dx, u + 2 * dz + 2 * dx, v + dz, v + dz + dy)]

def only_plane_faces(code, texture, uv_width):
    """A plane (a box with no thickness) draws one face only: entities are drawn without back-face culling, so it shows
    from both sides, and two faces in the same place would flicker over each other. The face kept is the one painted
    on the texture: a plane painted on one side only (the Sauronyx's face, on the sides of its head) shows nothing
    with the other."""
    img = Image.open(texture).convert("RGBA"); k = img.width / uv_width
    def painted(face):
        _, u0, u1, v0, v1 = face
        return sum(1 for x in range(round(u0 * k), round(u1 * k)) for y in range(round(v0 * k), round(v1 * k))
                   if x < img.width and y < img.height and img.getpixel((x, y))[3] > 0)
    def fix(m):
        dims = [m.group(i) for i in (7, 8, 9)]
        flat = [d in ("0F", "0.0F") for d in dims]
        if not any(flat): return m.group(0)
        faces = plane_faces(flat.index(True), int(m.group(1)), int(m.group(2)), *[float(d.rstrip("F")) for d in dims])
        args = ", ".join(m.group(i) for i in range(4, 10))
        return "texOffs(%s, %s)%saddBox(%s, java.util.EnumSet.of(net.minecraft.core.Direction.%s))" % (m.group(1), m.group(2), m.group(3), args, max(faces, key=painted)[0])
    arg = r"([^,()]+)"
    return re.sub(r"texOffs\((\d+), (\d+)\)(\s*(?:\.mirror\(\))?\s*\.)addBox\(" + ", ".join([arg] * 6) + r", new CubeDeformation\(0\.0F\)\)", fix, code)

MODELS = [
dict(name="sauronyx", model="SauronyxModel", entity="SauronyxEntity", id="sauronyx", rig=rig_sauronyx,
     doc=""" * Sauronyx: a raptor with a neon sail on its back (model by the author). It runs on two legs, body level, tail
 * stiff and swaying; hunting, it lowers its head and snaps its jaw; to break a wall it ducks its head and rams.""",
     fields="root, bounce, head, jaw, body, tail, tail2, arm1, arm2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); jaw = head.getChild("jaw"); body = bounce.getChild("body");
        tail = body.getChild("tail"); tail2 = tail.getChild("tail2"); arm1 = body.getChild("arm1"); arm2 = body.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        // A bird-like run: long strides, the body bobbing, the tail stiff and swaying against the stride.
        float gait = swing * 0.7F;
        leg1.xRot = Mth.cos(gait) * 0.9F * amount; leg2.xRot = -Mth.cos(gait) * 0.9F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.2F * amount;
        tail.yRot = Mth.sin(gait) * 0.12F * amount + Mth.sin(age * 0.08F) * 0.1F * still; tail2.yRot = tail.yRot * 1.4F;
        tail.xRot = Mth.sin(age * 0.06F) * 0.03F;
        arm1.xRot = Mth.sin(age * 0.1F) * 0.08F - 0.2F * amount; arm2.xRot = Mth.sin(age * 0.1F + 1) * 0.08F - 0.2F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.7F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F + Mth.sin(age * 0.06F) * 0.03F * still;
        jaw.xRot = Math.max(0, Mth.sin(age * 0.05F)) * 0.06F;
        // Hunting: head low and forward, the jaw snapping now and then.
        if (entity.isAggressive()) { head.xRot += 0.15F; head.z -= 1; jaw.xRot += Math.max(0, Mth.sin(age * 0.35F)) * 0.25F; }
        // The bite: jaw wide, head lunging.
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); jaw.xRot += 0.7F * s; head.xRot += 0.25F * s; head.z -= 2.5F * s; arm1.xRot -= 0.6F * s; arm2.xRot -= 0.6F * s; }
        // The ram: the head ducks, then drives forward with the whole body behind it.
        float ram = entity.ram(age - entity.tickCount);
        if (ram > 0) {
            float duck = ram < 0.4F ? ram / 0.4F : 1, drive = ram < 0.4F ? 0 : Mth.sin((ram - 0.4F) / 0.6F * Mth.PI);
            head.xRot += 0.55F * duck; head.z -= 4 * drive; bounce.z -= 3 * drive; bounce.y += 1.5F * duck;
            tail.xRot += 0.2F * duck; leg1.xRot -= 0.4F * duck; leg2.xRot += 0.3F * duck;
        }"""),
dict(name="shogalla", model="ShogallaModel", entity="ShogallaEntity", id="shogalla", rig=rig_shogalla,
     doc=""" * Shogalla: a giant upright reptile with a spined back (model by the author). It stomps on two legs swinging
 * its heavy tail; breathing fire it thrusts the head forward, jaw wide, and shakes; spitting fireballs it rears back and
 * snaps forward once for each; and in its fits of chaos it throws its head up and roars.""",
     fields="root, bounce, head, jaw, body, tail, tail2, tail3, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); jaw = head.getChild("jaw"); body = bounce.getChild("body");
        tail = body.getChild("tail"); tail2 = tail.getChild("tail2"); tail3 = tail2.getChild("tail3");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        // A heavy two-legged stomp: the body rolls over each step, the tail swings wide behind.
        float gait = swing * 0.45F;
        leg1.xRot = Mth.cos(gait) * 0.6F * amount; leg2.xRot = -Mth.cos(gait) * 0.6F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.6F * amount;
        body.zRot = Mth.sin(gait) * 0.05F * amount; head.zRot = -body.zRot * 0.5F;
        float sway = Mth.sin(gait) * 0.15F * amount + Mth.sin(age * 0.05F) * 0.12F * still;
        tail.yRot = sway; tail2.yRot = sway * 1.3F; tail3.yRot = sway * 1.6F;
        tail.xRot = Mth.sin(age * 0.04F) * 0.03F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F;
        float breath = Mth.sin(age * 0.07F);
        body.xRot = breath * 0.02F * still; jaw.xRot = Math.max(0, breath) * 0.05F;
        // Breathing fire: head thrust forward, jaw wide, shuddering.
        if (entity.breathing()) { head.xRot += 0.2F + Mth.sin(age * 2.2F) * 0.04F; head.z -= 2; jaw.xRot += 0.75F; head.yRot += Mth.sin(age * 1.4F) * 0.06F; }
        // The fireballs: rear back with the jaw open, then snap forward once for each fireball of the volley.
        float back = entity.spitBack(age - entity.tickCount), snap = entity.spitSnap(age - entity.tickCount);
        if (back > 0 || snap > 0) {
            head.xRot += -0.45F * back + 0.5F * snap; jaw.xRot += 0.6F * back + 0.3F * snap; head.z -= 3 * snap; body.xRot -= 0.1F * back - 0.04F * snap;
        }
        // The roar: head flung up, jaw wide, the whole body shaking.
        float roar = entity.roar(age - entity.tickCount);
        if (roar > 0) {
            float w = Math.min(1, Math.min(roar / 0.15F, (1 - roar) / 0.2F));
            head.xRot -= 0.7F * w; jaw.xRot += 0.8F * w; body.xRot -= 0.12F * w; head.zRot += Mth.sin(age * 1.9F) * 0.06F * w;
            tail.xRot += 0.2F * w;
        }
        // The bite: a downward lunge of the head.
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); head.xRot += 0.4F * s; jaw.xRot += 0.6F * s; head.z -= 2 * s; }"""),
dict(name="stegas", model="StegasModel", entity="StegasEntity", id="stegas", rig=rig_stegas,
     doc=""" * Stegas: a plated dinosaur with a spiked tail (model by the author). It plods on four legs, grazes with its head
 * to the ground, and to shoot its spikes it lifts the tail high, shivers and whips it forward.""",
     fields="root, bounce, head, body, tail, tail2, leg1, leg2, leg3, leg4",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        tail = body.getChild("tail"); tail2 = tail.getChild("tail2");
        leg1 = bounce.getChild("right_arm"); leg2 = bounce.getChild("left_arm"); leg3 = bounce.getChild("right_leg"); leg4 = bounce.getChild("left_leg");""",
     anim="""        // A plodding four-legged walk, legs in diagonal pairs; the tail sways low behind.
        float gait = swing * 0.8F;
        leg1.xRot = Mth.cos(gait) * 0.6F * amount; leg4.xRot = Mth.cos(gait) * 0.6F * amount;
        leg2.xRot = -Mth.cos(gait) * 0.6F * amount; leg3.xRot = -Mth.cos(gait) * 0.6F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.6F * amount;
        float sway = Mth.sin(gait) * 0.1F * amount + Mth.sin(age * 0.06F) * 0.08F * still;
        tail.yRot = sway; tail2.yRot = sway * 1.5F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F;
        // Grazing: the head down to the grass, chewing.
        float graze = entity.grazing(age - entity.tickCount);
        if (graze > 0) { head.xRot += 0.9F * graze + Mth.sin(age * 1.3F) * 0.08F * graze; head.y += 3 * graze; }
        // The spikes: tail up high, a shiver, then whipped forward to fling them.
        float throwing = entity.tailThrow(age - entity.tickCount);
        if (throwing > 0) {
            float raise = throwing < 0.6F ? throwing / 0.6F : 1 - (throwing - 0.6F) / 0.4F, whip = throwing < 0.6F ? 0 : Mth.sin((throwing - 0.6F) / 0.4F * Mth.PI);
            tail.xRot += 0.9F * raise + 0.3F * whip; tail2.xRot += 0.6F * raise - 0.9F * whip;
            tail.yRot += Mth.sin(age * 2.5F) * 0.06F * raise;
            leg3.xRot -= 0.15F * raise; leg4.xRot -= 0.15F * raise; bounce.y += 0.8F * raise;
        }
        // The blow: a swing of the tail to the side.
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); tail.yRot += 0.7F * s; tail2.yRot += 0.5F * s; body.yRot = -0.08F * s; head.xRot += 0.15F * s; }"""),
dict(name="ulliemurus", model="UlliemurusModel", entity="UlliemurusEntity", id="ulliemurus", rig=rig_ulliemurus,
     doc=""" * Ulliemurus: a long-necked giant (model by the author). It walks slow and heavy, its neck swaying high; it
 * stretches up to browse on the leaves of trees, swings its neck down to strike, and rears up on its hind legs to
 * bring its front feet crashing down.""",
     fields="root, bounce, front, body, neck, head, tail, tail2, leg1, leg2, leg3, leg4",
     ctor="""        bounce = root.getChild("bounce"); front = bounce.getChild("front"); body = front.getChild("body"); neck = body.getChild("neck");
        head = neck.getChild("head"); tail = body.getChild("tail"); tail2 = tail.getChild("tail2");
        leg1 = front.getChild("leg1"); leg2 = front.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");""",
     anim="""        // A slow, heavy walk, legs in diagonal pairs, the neck bobbing with each step and the tail swaying.
        float gait = swing * 0.5F;
        leg1.xRot = Mth.cos(gait) * 0.45F * amount; leg4.xRot = Mth.cos(gait) * 0.45F * amount;
        leg2.xRot = -Mth.cos(gait) * 0.45F * amount; leg3.xRot = -Mth.cos(gait) * 0.45F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.8F * amount;
        neck.xRot = Mth.sin(gait * 2) * 0.04F * amount + Mth.sin(age * 0.04F) * 0.04F * still;
        neck.yRot = yaw * Mth.DEG_TO_RAD * 0.4F + Mth.sin(age * 0.03F) * 0.06F * still;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.3F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.4F;
        float sway = Mth.sin(gait) * 0.1F * amount + Mth.sin(age * 0.05F) * 0.08F * still;
        tail.yRot = sway; tail2.yRot = sway * 1.5F;
        // Browsing: the neck stretched up into the treetop, the head pulling at the leaves.
        float browse = entity.browsing(age - entity.tickCount);
        if (browse > 0) { neck.xRot -= 0.3F * browse; head.xRot -= 0.25F * browse; head.xRot += Mth.sin(age * 0.9F) * 0.12F * browse; head.z += Mth.sin(age * 0.9F) * 0.5F * browse; }
        // The stomp: rearing up on the hind legs, front legs pawing, then crashing down.
        float stomp = entity.stomp(age - entity.tickCount);
        if (stomp > 0) {
            float rise = stomp < 0.55F ? Mth.sin(stomp / 0.55F * Mth.HALF_PI) : Math.max(0, 1 - (stomp - 0.55F) / 0.15F);
            front.xRot -= 0.55F * rise; tail.xRot += 0.5F * rise; neck.xRot += 0.25F * rise;
            leg1.xRot -= 0.5F * rise + Mth.sin(age * 0.8F) * 0.25F * rise; leg2.xRot -= 0.5F * rise - Mth.sin(age * 0.8F) * 0.25F * rise;
            leg3.xRot += 0.2F * rise; leg4.xRot += 0.2F * rise;
        }
        // The blow: the neck swung down like a club.
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); neck.xRot += 0.5F * s; head.xRot += 0.3F * s; }"""),
]

for m in MODELS:
    geo, w, h = geometry(m["name"], m["rig"])
    code = HEADER % dict(entity=m["entity"], model=m["model"], doc=m["doc"], id=m["id"], fields=m["fields"], ctor=m["ctor"], geometry=geo, w=w, h=h, anim=m["anim"])
    open(os.path.join(OUT, m["model"] + ".java"), "w", encoding="utf-8").write(code)
    print("ok", m["model"])
