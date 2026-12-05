"""Monster Update VII (Ice, Wind and Fire): gera os modelos Java (src/main/java/net/megonha/ucdm/client/*Model.java) a
partir dos .bbmodel de Recursos/monster7/modelos, com as animações escritas à mão. Usa o conversor de Recursos/monster4.

Antes de converter, alguns modelos são rearmados para as animações não soltarem nada (a geometria, as UVs e os pivôs
dos cubos não mudam):
- Boongalong: a cauda vira um osso próprio, em duas partes;
- Megaloraptor: a cabeça passa a ser filha do pescoço;
- Berinkong: o tronco dobra no quadril e carrega a cabeça e os braços;
- Mogger: as duas abas da cabeça viram asas articuladas.
Rode com:  python Recursos/monster7/gerar_modelos.py
"""
import json, os, sys, uuid
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import bb2java
OUT = os.path.join(HERE, "..", "..", "src", "main", "java", "net", "megonha", "ucdm", "client")
HEADER = open(os.path.join(HERE, "..", "monster6", "modelo.java.txt"), encoding="utf-8").read().replace("monster6/gerar_modelos.py", "monster7/gerar_modelos.py")

def load(name): return json.load(open(os.path.join(HERE, "modelos", name + ".bbmodel"), encoding="utf-8"))
def named(d, entry):
    groups = {g["uuid"]: g for g in d.get("groups", [])}
    return groups.get(entry["uuid"], entry)["name"]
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

def rig_boongalong(d):
    els = {e["uuid"]: e for e in d["elements"]}
    body = find(d, "body")
    tail_cubes = [c for c in body["children"] if isinstance(c, str) and els[c]["from"][2] >= 8 and els[c]["to"][0] - els[c]["from"][0] > 0]
    tip_cubes = [c for c in tail_cubes if els[c]["from"][2] >= 16]
    body["children"] = [c for c in body["children"] if c not in tail_cubes]
    tip = new_group(d, "tail2", [0, 9.5, 16], 0x7a11, tip_cubes)
    body["children"].append(new_group(d, "tail", [0, 10, 8], 0x7a10, [c for c in tail_cubes if c not in tip_cubes] + [tip]))
    return d
def rig_megaloraptor(d):
    root = find(d, "megaloraptor"); head = find(d, "head"); neck = find(d, "neck")
    root["children"] = [c for c in root["children"] if c is not head]
    neck["children"].append(head)
    return d
def rig_berinkong(d):
    groups = {g["uuid"]: g for g in d["groups"]}
    root = find(d, "berinkong"); body = find(d, "body")
    groups[body["uuid"]]["origin"] = [0, 13, 0]
    for part in ("head", "arm1", "arm2"):
        node = find(d, part); root["children"] = [c for c in root["children"] if c is not node]; body["children"].append(node)
    return d
def thicken_planes(d, t=0.04):
    """Flat (zero-thickness) cubes render their two opposite faces on the same plane, and with the mob's no-cull render
    type the two fight and flicker. A hair of thickness (0.04 px, under a twentieth of a texel of UV) parts them."""
    for e in d["elements"]:
        for i in range(3):
            if abs(e["to"][i] - e["from"][i]) < 1e-6:
                e["from"][i] -= t / 2; e["to"][i] += t / 2
    return d

def rig_lurker(d):
    return thicken_planes(d)

def rig_mogger(d):
    """The two plates on its head become wings, moved 2 px out so they hinge on the edges of the head and flap beside it
    instead of through it."""
    thicken_planes(d)
    els = {e["uuid"]: e for e in d["elements"]}
    head = find(d, "head")
    plates = [c for c in head["children"] if isinstance(c, str) and els[c]["from"][1] >= 15.9]
    head["children"] = [c for c in head["children"] if c not in plates]
    for i, c in enumerate(plates):
        e = els[c]
        side = 1 if e["from"][0] > 0 else -1
        for k in ("from", "to"): e[k][0] += 2 * side
        head["children"].append(new_group(d, "wing1" if side > 0 else "wing2", [4 * side, 16, 0], 0x7a20 + i, [c]))
    return d

def geometry(name, rig):
    d = load(name)
    if rig: d = rig(d)
    path = os.path.join(HERE, f"_{name}_rig.bbmodel")
    json.dump(d, open(path, "w", encoding="utf-8"))
    code, bones, w, h = bb2java.convert(path)
    os.remove(path)
    return code.replace("\t\t", "        ").replace("\t", "    "), w, h

LURKER_WALK = """        float climb = Mth.lerp(Mth.frac(age), entity.climbBlendO, entity.climbBlend);
        float walk = amount * (1 - climb), idle = Math.max(0, 1 - amount - climb);
        // Two gaits mixed by weight: the stride follows limbSwing, the scramble up a wall runs on its own clock.
        float gait = swing * 0.7F, scramble = age * 0.45F;
        stride(leg1, gait, walk, true); stride(leg4, gait, walk, false); stride(leg3, gait + Mth.PI, walk, false); stride(leg2, gait + Mth.PI, walk, true);
        stride(leg1, scramble, 0.8F * climb, true); stride(leg4, scramble, 0.8F * climb, false); stride(leg3, scramble + Mth.PI, 0.8F * climb, false); stride(leg2, scramble + Mth.PI, 0.8F * climb, true);
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.4F * walk; bounce.zRot = Mth.sin(gait) * 0.04F * walk; bounce.xRot = -0.35F * climb;
        body.yScale = 1 + Mth.sin(age * 0.1F) * 0.04F * idle;   // the abdomen pulses
        float flex = Mth.sin(age * 0.11F) * 0.08F * idle;
        arm1.xRot = Mth.sin(age * 0.08F) * 0.06F - flex + Mth.sin(gait) * 0.2F * walk;
        arm2.xRot = Mth.sin(age * 0.08F + 1) * 0.06F - flex - Mth.sin(gait) * 0.2F * walk;
        // The swipe: both claws raised, then hammered down.
        if (attackTime > 0) {
            float a = attackTime, raise = a < 0.35F ? a / 0.35F : 1 - (a - 0.35F) / 0.65F, slam = a < 0.35F ? 0 : Mth.sin((a - 0.35F) / 0.65F * Mth.PI);
            arm1.xRot += -0.9F * raise + 0.8F * slam; arm2.xRot += -0.9F * raise + 0.8F * slam; bounce.z -= 2.5F * slam;
        }"""
def lurker_head(var, index, sway_phase):
    return f"""        // Head {index + 1}: sways like a cobra; breathing, it juts forward and shudders, the jaw wide.
        {var}.yRot += yaw * Mth.DEG_TO_RAD * 0.7F + Mth.sin(age * 0.04F + {sway_phase}F) * 0.12F * idle;
        {var}.xRot += pitch * Mth.DEG_TO_RAD * 0.5F + Mth.sin(age * 0.07F + {sway_phase}F) * 0.06F;
        if (entity.breathing({index})) {{ {var}.xRot += 0.15F + Mth.sin(age * 2.1F) * 0.04F; {var}.z -= 2.5F; {var}.yRot += Mth.sin(age * 1.3F) * 0.05F; }}
        if (attackTime > 0) {var}.xRot += 0.3F * Mth.sin(attackTime * Mth.PI);"""
STRIDE = """
    private static void stride(ModelPart leg, float phase, float amount, boolean minusX) {
        float side = minusX ? 1 : -1;
        leg.yRot += Mth.sin(phase) * 0.38F * amount * side;
        leg.zRot += Math.max(0, Mth.cos(phase)) * 0.4F * amount * side;
    }
"""

MODELS = [
dict(name="firelurker", model="FireLurkerModel", entity="FireLurkerEntity", id="fire_lurker", rig=rig_lurker,
     doc=""" * Fire Lurker: a two-headed Lurker of the Nether (model by the author). It walks and climbs like the Grim Lurker,
 * and each head sways, bites and breathes fire on its own: a breathing head juts forward and shudders.""",
     fields="root, bounce, head, head2, body, arm1, arm2, leg1, leg2, leg3, leg4",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); head2 = bounce.getChild("head2"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");""",
     anim=LURKER_WALK + "\n" + lurker_head("head", 0, 0) + "\n" + lurker_head("head2", 1, 1.7)),
dict(name="icelurker", model="IceLurkerModel", entity="IceLurkerEntity", id="ice_lurker", rig=rig_lurker,
     doc=""" * Ice Lurker: a frost-blue Lurker of the frozen biomes (model by the author). It walks and climbs like the Grim
 * Lurker; breathing its freezing gust, the head juts forward and shudders.""",
     fields="root, bounce, head, body, arm1, arm2, leg1, leg2, leg3, leg4",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");""",
     anim=LURKER_WALK + "\n" + lurker_head("head", 0, 0)),
dict(name="boongalong", model="BoongalongModel", entity="BoongalongEntity", id="boongalong", rig=rig_boongalong,
     doc=""" * Boongalong: a pink, fin-backed salamander (model by the author), drawn at 1.5 times its size. It scuttles with
 * its body and tail weaving side to side like a lizard, and spitting flame it rears its head back and shakes.""",
     fields="root, bounce, head, body, tail, tail2, leg1, leg2, leg3, leg4",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        tail = body.getChild("tail"); tail2 = tail.getChild("tail2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");""",
     anim="""        // A lizard's scuttle: legs in diagonal pairs swinging out to the sides, body and tail weaving in an S.
        float gait = swing * 1.1F;
        leg1.yRot = Mth.cos(gait) * 0.6F * amount; leg4.yRot = Mth.cos(gait) * 0.6F * amount;
        leg2.yRot = -Mth.cos(gait) * 0.6F * amount; leg3.yRot = -Mth.cos(gait) * 0.6F * amount;
        leg1.zRot = Math.max(0, Mth.sin(gait)) * 0.4F * amount; leg2.zRot = -Math.max(0, -Mth.sin(gait)) * 0.4F * amount;
        float weave = Mth.sin(gait) * 0.15F * amount + Mth.sin(age * 0.08F) * 0.05F * still;
        body.yRot = weave; head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F - weave;
        tail.yRot = -weave * 1.6F + Mth.sin(age * 0.1F) * 0.1F; tail2.yRot = -weave * 2F + Mth.sin(age * 0.1F - 0.8F) * 0.15F;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F;
        if (entity.spitting()) { head.xRot -= 0.25F + Mth.sin(age * 2.4F) * 0.05F; head.yRot += Mth.sin(age * 1.5F) * 0.06F; }
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); head.xRot += 0.35F * s; head.z -= 1.5F * s; }"""),
dict(name="megaloraptor", model="MegaloraptorModel", entity="MegaloraptorEntity", id="megaloraptor", rig=rig_megaloraptor,
     doc=""" * Megaloraptor: a lean green raptor (model by the author). It runs with its tail stiff behind it and its neck
 * craned forward; for the dash it crouches low, then streaks forward flat out, arms back.""",
     fields="root, bounce, raptor, head, body, neck, tail, arm1, arm2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); raptor = bounce.getChild("megaloraptor"); body = raptor.getChild("body");
        neck = body.getChild("neck"); head = neck.getChild("head"); tail = body.getChild("tail");
        arm1 = raptor.getChild("arm1"); arm2 = raptor.getChild("arm2"); leg1 = raptor.getChild("leg1"); leg2 = raptor.getChild("leg2");""",
     anim="""        // A bird-like run: long strides, the body level, the neck forward and the tail stiff.
        float gait = swing * 0.8F;
        leg1.xRot = Mth.cos(gait) * 1.0F * amount; leg2.xRot = -Mth.cos(gait) * 1.0F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.2F * amount;
        body.xRot = 0.08F * amount; neck.xRot = 0.2F * amount + Mth.sin(age * 0.06F) * 0.04F * still;
        tail.yRot = Mth.sin(age * 0.09F) * 0.12F * still + Mth.sin(gait) * 0.08F * amount; tail.xRot = -0.08F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F - 0.2F * amount;
        arm1.xRot = -0.3F + Mth.sin(age * 0.1F) * 0.08F; arm2.xRot = -0.3F + Mth.sin(age * 0.1F + 1) * 0.08F;
        int state = entity.state();
        if (state == MegaloraptorEntity.CROUCH) {   // crouched to spring, quivering
            bounce.y += 3; body.xRot += 0.25F; neck.xRot += 0.3F; head.xRot -= 0.3F;
            leg1.xRot = -0.5F; leg2.xRot = -0.5F; tail.xRot += 0.2F; body.zRot = Mth.sin(age * 2.5F) * 0.03F;
        }
        if (state == MegaloraptorEntity.DASH) {   // flat out, arms swept back
            body.xRot += 0.35F; neck.xRot += 0.4F; head.xRot -= 0.35F; tail.xRot -= 0.25F;
            arm1.xRot = 1.1F; arm2.xRot = 1.1F; leg1.xRot = 0.9F; leg2.xRot = 0.9F;
        }
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); neck.xRot += 0.4F * s; head.xRot += 0.3F * s; arm1.xRot -= 0.8F * s; arm2.xRot -= 0.8F * s; }"""),
dict(name="berinkong", model="BerinkongModel", entity="BerinkongEntity", id="berinkong", rig=rig_berinkong,
     doc=""" * Berinkong: a purple ape that walks upright (model by the author), drawn at twice its size. It stomps along
 * swinging its huge arms, hunches forward to hunt, beats its chest when it spots prey and brings both fists down on it.
 * The torso bends at the hips and carries the head and both arms.""",
     fields="root, bounce, ape, body, head, arm1, arm2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); ape = bounce.getChild("berinkong"); body = ape.getChild("body");
        head = body.getChild("head"); arm1 = body.getChild("arm1"); arm2 = body.getChild("arm2");
        leg1 = ape.getChild("leg1"); leg2 = ape.getChild("leg2");""",
     anim="""        // A heavy two-legged stomp: arms swinging wide against the legs, the body rolling.
        float gait = swing * 0.6F;
        leg1.xRot = Mth.cos(gait) * 0.8F * amount; leg2.xRot = -Mth.cos(gait) * 0.8F * amount;
        arm1.xRot = -Mth.cos(gait) * 0.7F * amount; arm2.xRot = Mth.cos(gait) * 0.7F * amount;
        arm1.zRot = -0.1F; arm2.zRot = 0.1F;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.5F * amount;
        body.zRot = Mth.sin(gait) * 0.06F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F;
        float breath = Mth.sin(age * 0.08F);
        body.xRot = -breath * 0.03F * still; head.y += breath * 0.3F * still;
        // Hunting: hunched forward, head jerking about.
        if (entity.isAggressive()) { body.xRot += 0.25F; head.xRot -= 0.25F; head.zRot += Mth.sin(age * 0.9F) * 0.1F; head.yRot += Mth.sin(age * 0.53F) * 0.2F; }
        // The blow: both fists raised high over the head, then brought down together.
        if (attackTime > 0) {
            float t = attackTime, raise = t < 0.45F ? t / 0.45F : Math.max(0, 1 - (t - 0.45F) / 0.2F), slam = t < 0.45F ? 0 : Mth.sin(Math.min(1, (t - 0.45F) / 0.55F) * Mth.PI);
            arm1.xRot += -2.8F * raise + 0.5F * slam; arm2.xRot += -2.8F * raise + 0.5F * slam;
            body.xRot += -0.25F * raise + 0.4F * slam; bounce.y += 1.5F * slam;
        }
        // The roar: it rears up and beats its chest, fist after fist.
        if (entity.roarAnimation.isStarted()) {
            float t = seconds(entity.roarAnimation, age);
            if (t > 1.6F) entity.roarAnimation.stop();
            else {
                float w = Math.min(1, Math.min(t / 0.2F, (1.6F - t) / 0.25F)), beat = Mth.sin(t * 22);
                body.xRot -= 0.3F * w; head.xRot -= 0.5F * w;
                arm1.xRot += (-1.5F + 0.5F * beat) * w; arm2.xRot += (-1.5F - 0.5F * beat) * w;
                arm1.zRot += 0.7F * w; arm2.zRot -= 0.7F * w;
            }
        }"""),
dict(name="mogger", model="MoggerModel", entity="MoggerEntity", id="mogger", rig=rig_mogger,
     doc=""" * Mogger: a little ice-blue imp (model by the author) that flies on the two fins of its head: they flap fast, the
 * body bobs in the air and the arms dangle; throwing, an arm winds up and flings.""",
     fields="root, bounce, head, wing1, wing2, body, arm1, arm2",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        wing1 = head.getChild("wing1"); wing2 = head.getChild("wing2"); arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2");""",
     anim="""        // Flying: the head fins flap fast, the whole body bobs, the arms dangle and sway.
        float flap = Mth.sin(age * 1.6F) * 0.6F;
        wing1.zRot = -0.2F - flap; wing2.zRot = 0.2F + flap;
        bounce.y += Mth.sin(age * 0.2F) * 1.2F;
        arm1.zRot += Mth.sin(age * 0.15F) * 0.1F; arm2.zRot -= Mth.sin(age * 0.15F + 1) * 0.1F;
        arm1.xRot = Mth.cos(swing * 0.6F) * 0.5F * amount; arm2.xRot = -Mth.cos(swing * 0.6F) * 0.5F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F;
        body.zRot = Mth.sin(age * 0.2F + 0.5F) * 0.05F;
        // Throwing: the right arm wound back over the head, then flung forward.
        if (entity.isAggressive()) {
            float t = (age % 25) / 25F, wind = t < 0.6F ? t / 0.6F : 0, fling = t < 0.6F ? 0 : Mth.sin((t - 0.6F) / 0.4F * Mth.PI);
            arm1.xRot += -2.4F * wind + 1.0F * fling;
        }"""),
]

for m in MODELS:
    geo, w, h = geometry(m["name"], m["rig"])
    code = HEADER % dict(entity=m["entity"], model=m["model"], doc=m["doc"], id=m["id"], fields=m["fields"], ctor=m["ctor"], geometry=geo, w=w, h=h, anim=m["anim"])
    if "stride(" in m["anim"]: code = code.replace("    @Override public ModelPart root() { return root; }", STRIDE + "\n    @Override public ModelPart root() { return root; }")
    open(os.path.join(OUT, m["model"] + ".java"), "w", encoding="utf-8").write(code)
    print("ok", m["model"])
