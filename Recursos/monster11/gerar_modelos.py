"""Monster Update XI (Swamp): gera os modelos Java (src/main/java/net/megonha/ucdm/client/*Model.java) a partir dos
.bbmodel de Recursos/monster11/modelos, com as animações escritas à mão. Usa o conversor de Recursos/monster4.

O Lushzard, o Tattletoad, o Terrachio e o Turcrab são modelos do autor; o Gigahorn e as roupas do Tattletoad são
construídos por construir_modelos.py. Antes de converter, alguns modelos são rearmados (a geometria e as UVs não
mudam):
- Lushzard: a cauda vira um osso próprio, e o corpo articula no quadril;
- Turcrab: a pinça de cima de cada garra vira um osso, para abrir e fechar;
- Terrachio: a cabeça e os braços passam para dentro do corpo, e cada braço articula no ombro.
O Tattletoad segura itens na mão direita (ArmedModel), e as roupas usam os mesmos ossos dele, copiando a pose.
Rode com:  python Recursos/monster11/gerar_modelos.py
"""
import json, os, sys, uuid
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import bb2java
OUT = os.path.join(HERE, "..", "..", "src", "main", "java", "net", "megonha", "ucdm", "client")
HEADER = open(os.path.join(HERE, "..", "monster6", "modelo.java.txt"), encoding="utf-8").read().replace("monster6/gerar_modelos.py", "monster11/gerar_modelos.py")

# The rig helpers are the ones of Monster Update VIII (copied, so that running this script does not run that one).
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
    els = {e["uuid"]: e for e in d["elements"]}
    picked = [c for c in group["children"] if isinstance(c, str) and test(els[c])]
    group["children"] = [c for c in group["children"] if c not in picked]
    return picked
def set_origin(d, node, origin):
    if "groups" in d: groups(d)[node["uuid"]]["origin"] = origin
    else: node["origin"] = origin

def rig_none(d): return d
def rig_lushzard(d):
    body = find(d, "body")
    tail = take(d, body, lambda e: e["from"][2] >= 0.9 and e["to"][1] <= 7.6)
    body["children"].append(new_group(d, "tail", [0, 6, 2], 0xb101, tail))
    set_origin(d, body, [0, 6, 0])
    return d
def rig_turcrab(d):
    for i, s in ((1, 1), (2, -1)):
        arm = find(d, "arm" + str(i))
        pincer = take(d, arm, lambda e: any(e.get("rotation", [0, 0, 0])))
        arm["children"].append(new_group(d, "pincer" + str(i), [4 * s, 4, -4], 0xb200 + i, pincer))
    return d

def rig_terrachio(d):
    """The author's Terrachio: head, body and the two arms are loose groups. The head and the arms go under the body
    (so they rock with it), the body pivots at its base and each arm at its top, where it meets the shoulder."""
    body = find(d, "body")
    for name, origin in (("head", None), ("arm1", [9, 16, 0]), ("arm2", [-9, 16, 0])):
        node = find(d, name)
        d["outliner"].remove(node)
        body["children"].append(node)
        if origin: set_origin(d, node, origin)
    set_origin(d, body, [0, 2, 0])
    return d

def geometry(name, rig):
    d = rig(load(name))
    path = os.path.join(HERE, f"_{name}_rig.bbmodel")
    json.dump(d, open(path, "w", encoding="utf-8"))
    code, bones, w, h = bb2java.convert(path)
    os.remove(path)
    return code.replace("\t\t", "        ").replace("\t", "    "), w, h

ARMED = """
    /** The weapon sits in its big right hand (a little lower than a person's: its arms are long). */
    @Override public void translateToHand(net.minecraft.world.entity.HumanoidArm arm, com.mojang.blaze3d.vertex.PoseStack pose) {
        bounce.translateAndRotate(pose);
        (arm == net.minecraft.world.entity.HumanoidArm.RIGHT ? arm1 : arm2).translateAndRotate(pose);
        pose.translate(0, 3 / 16F, 0);
    }
"""

MODELS = [
dict(name="gigahorn", model="GigahornModel", entity="GigahornEntity", id="gigahorn", rig=rig_none,
     doc=""" * Gigahorn: a purple insect-lizard on four legs with a tall grey horn on its snout (model built from the author's
 * picture). It trots with its legs in diagonal pairs, the tail swaying; it jabs with the horn by dipping its head; and
 * gathering to fuse it rears up and quivers.""",
     fields="root, bounce, body, tail, tail2, head, leg1, leg2, leg3, leg4",
     ctor="""        bounce = root.getChild("bounce"); body = bounce.getChild("body"); tail = body.getChild("tail"); tail2 = tail.getChild("tail2");
        head = bounce.getChild("head"); leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");""",
     anim="""        // A quick trot, legs in diagonal pairs; the body bobs and the tail swings against the stride.
        float gait = swing * 0.9F;
        leg1.xRot = Mth.cos(gait) * 0.8F * amount; leg4.xRot = Mth.cos(gait) * 0.8F * amount;
        leg2.xRot = -Mth.cos(gait) * 0.8F * amount; leg3.xRot = -Mth.cos(gait) * 0.8F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.8F * amount;
        float sway = Mth.sin(gait) * 0.2F * amount + Mth.sin(age * 0.07F) * 0.15F * still;
        tail.yRot = sway; tail2.yRot = sway * 1.5F; tail.xRot = -0.08F + Mth.sin(age * 0.05F) * 0.05F; tail2.xRot = 0.1F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.5F + Mth.sin(gait * 2) * 0.05F * amount + Mth.sin(age * 0.06F) * 0.03F * still;
        if (entity.isAggressive()) head.xRot += 0.12F;
        // The jab: the head dips and drives the horn forward.
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); head.xRot += 0.55F * s; head.z -= 2 * s; bounce.z -= s; }
        // Gathering to fuse: it rears up on its hind legs, the tail lifted, quivering.
        float fuse = entity.fusing(age - entity.tickCount);
        if (fuse > 0) {
            bounce.xRot -= 0.35F * fuse; bounce.x += Mth.sin(age * 2.6F) * 0.35F * fuse;
            head.xRot -= 0.3F * fuse; tail.xRot += 0.35F * fuse;
            leg1.xRot -= 0.6F * fuse + Mth.sin(age * 0.9F) * 0.3F * fuse; leg2.xRot -= 0.6F * fuse - Mth.sin(age * 0.9F) * 0.3F * fuse;
            leg3.xRot += 0.35F * fuse; leg4.xRot += 0.35F * fuse;
        }"""),
dict(name="lushzard", model="LushzardModel", entity="LushzardEntity", id="lushzard", rig=rig_lushzard,
     doc=""" * Lushzard: an upright lizard of slate grey with a cap of moss and a flower on its chest (model by the author). It
 * walks on two legs swinging its tail, climbs walls hand over hand, and bites with a lunge.""",
     fields="root, bounce, head, body, tail, arm1, arm2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body"); tail = body.getChild("tail");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2"); leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        // A waddling walk: short strides, the body rolling from side to side and the tail swinging wide.
        float gait = swing * 0.8F;
        leg1.xRot = Mth.cos(gait) * 1.0F * amount; leg2.xRot = -Mth.cos(gait) * 1.0F * amount;
        arm1.xRot = -Mth.cos(gait) * 0.7F * amount; arm2.xRot = Mth.cos(gait) * 0.7F * amount;
        arm1.zRot = -0.08F; arm2.zRot = 0.08F;
        float roll = Mth.sin(gait) * 0.08F * amount;
        body.zRot = roll; head.zRot = -roll * 0.5F;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.6F * amount;
        tail.yRot = Mth.sin(gait) * 0.3F * amount + Mth.sin(age * 0.06F) * 0.2F * still;
        tail.xRot = Mth.sin(age * 0.05F) * 0.04F;
        head.yRot = yaw * Mth.DEG_TO_RAD; head.xRot = pitch * Mth.DEG_TO_RAD;
        // Its tongue-flick of a head twitch, now and then while standing.
        head.yRot += Mth.sin(age * 0.5F) * 0.05F * Math.max(0, Mth.sin(age * 0.04F)) * still;
        // Climbing: arms reaching up in turn, legs pushing.
        if (entity.isClimbing()) {
            float c = age * 0.5F;
            arm1.xRot = -2.6F + Mth.sin(c) * 0.5F; arm2.xRot = -2.6F - Mth.sin(c) * 0.5F;
            leg1.xRot = -0.4F - Mth.sin(c) * 0.4F; leg2.xRot = -0.4F + Mth.sin(c) * 0.4F;
            head.xRot -= 0.4F; tail.xRot += 0.3F;
        }
        // The bite: a lunge, both hands grabbing.
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); head.xRot += 0.4F * s; head.z -= 2 * s; arm1.xRot -= 1.2F * s; arm2.xRot -= 1.2F * s; body.xRot += 0.15F * s; }"""),
dict(name="tattletoad", model="TattletoadModel", entity="TattletoadEntity", id="tattletoad", rig=rig_none, armed=True,
     doc=""" * Tattletoad: a big toad in shirt and trousers that walks upright (model by the author). It strides with its arms
 * swinging, carries its weapon ready, swings it overhead, draws a bow with both hands, springs into the air with its
 * legs tucked, and swims flat with a frog's kick.""",
     fields="root, bounce, head, body, arm1, arm2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2"); leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        float gait = swing * 0.6662F;
        leg1.xRot = Mth.cos(gait) * 1.1F * amount; leg2.xRot = -Mth.cos(gait) * 1.1F * amount;
        arm1.xRot = -Mth.cos(gait) * 0.7F * amount; arm2.xRot = Mth.cos(gait) * 0.7F * amount;
        arm1.zRot = -0.06F - Mth.sin(age * 0.067F) * 0.04F; arm2.zRot = 0.06F + Mth.sin(age * 0.067F) * 0.04F;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.8F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD; head.xRot = pitch * Mth.DEG_TO_RAD;
        // Its throat swells as it breathes.
        head.y += Mth.sin(age * 0.12F) * 0.15F;
        boolean armed = !entity.getMainHandItem().isEmpty();
        if (armed) arm1.xRot = arm1.xRot * 0.5F - 0.35F;
        if (entity.isAggressive() && armed && !entity.isUsingItem()) { arm1.xRot -= 0.5F; arm1.yRot = -0.15F; }
        // Drawing a bow: both arms out at the target, the left one pulling back.
        if (entity.isUsingItem()) {
            arm1.xRot = -Mth.HALF_PI + head.xRot; arm1.yRot = -0.1F + head.yRot;
            arm2.xRot = -Mth.HALF_PI + head.xRot; arm2.yRot = 0.45F + head.yRot;
        }
        // The swing: overhead and down, the body turning with it.
        if (attackTime > 0) {
            float s = Mth.sin(attackTime * Mth.PI), t = Mth.sin(Mth.sqrt(attackTime) * Mth.PI);
            body.yRot = Mth.sin(Mth.sqrt(attackTime) * Mth.TWO_PI) * 0.2F;
            arm1.xRot -= t * 1.4F + s * 0.4F; arm1.yRot += body.yRot * 2; arm2.xRot += s * 0.3F;
        }
        // A spring: legs tucked under it, arms flung up.
        float air = entity.airborne(age - entity.tickCount);
        if (air > 0) {
            leg1.xRot = leg1.xRot * (1 - air) - 0.9F * air; leg2.xRot = leg2.xRot * (1 - air) - 0.5F * air;
            if (!armed) { arm1.xRot -= 0.8F * air; } arm2.xRot -= 0.8F * air;
            arm1.zRot -= 0.3F * air; arm2.zRot += 0.3F * air;
        }
        // Swimming (only in water deep enough): treading water upright when still, leaning forward into a frog's kick
        // as it swims. The whole body tilts about its waist, not its feet, so it stays inside its own hitbox.
        float swim = entity.swimming(age - entity.tickCount);
        if (swim > 0) {
            float move = Math.min(1, amount * 2.5F), tilt = swim * (0.15F + 1.05F * move), kick = Mth.sin(age * (0.22F + 0.2F * move));
            bounce.xRot += tilt;
            bounce.y -= 12 * (1 - Mth.cos(tilt));
            bounce.z += 12 * Mth.sin(tilt);
            head.xRot -= tilt * 0.75F;
            float legs = move * kick * 0.6F + (1 - move) * Mth.sin(age * 0.2F) * 0.35F;
            leg1.xRot = Mth.lerp(swim, leg1.xRot, legs); leg2.xRot = Mth.lerp(swim, leg2.xRot, move > 0.5F ? legs : -legs);
            leg1.zRot = Mth.lerp(swim, leg1.zRot, -Math.max(0, -kick) * 0.4F * move); leg2.zRot = Mth.lerp(swim, leg2.zRot, Math.max(0, -kick) * 0.4F * move);
            if (!entity.isUsingItem()) {
                // Arms: a breaststroke sweep when swimming, a slow side-to-side scull when treading water.
                float stroke = Mth.lerp(move, -0.4F + Mth.sin(age * 0.2F) * 0.25F, -1.6F + kick * 0.7F);
                arm1.xRot = Mth.lerp(swim, arm1.xRot, stroke); arm2.xRot = Mth.lerp(swim, arm2.xRot, stroke);
                arm1.zRot = Mth.lerp(swim, arm1.zRot, -0.5F - Mth.sin(age * 0.2F) * 0.25F * (1 - move));
                arm2.zRot = Mth.lerp(swim, arm2.zRot, 0.5F + Mth.sin(age * 0.2F) * 0.25F * (1 - move));
            }
        }"""),
dict(name="terrachio", model="TerrachioModel", entity="TerrachioEntity", id="terrachio", rig=rig_terrachio,
     doc=""" * Terrachio: a golem of packed mud (the author's model): a big square head with angry red eyes, a grill of teeth and
 * two thin sticks poking out of its sides, on a stout body with no legs, held up by two thick arms at its sides that
 * reach the ground. It walks on its arms like crutches, swinging them in turn while the body rocks between them; it
 * punches by swinging an arm up to the front, stretches both arms like rubber straight at its prey, winds one arm
 * overhead to hurl mud, and leaps by shoving off the ground with them.""",
     fields="root, bounce, body, head, arm1, arm2",
     ctor="""        bounce = root.getChild("bounce"); body = bounce.getChild("body"); head = body.getChild("head");
        arm1 = body.getChild("arm1"); arm2 = body.getChild("arm2");""",
     anim="""        // Walking on its arms: each arm swings forward in turn, the body rocks and bobs between them. It stands 3 blocks
        // tall, so its strides are long and slow, and the body leans into each one.
        float gait = swing * 0.36F;
        arm1.xRot = Mth.cos(gait) * 0.5F * amount; arm2.xRot = -Mth.cos(gait) * 0.5F * amount;
        body.zRot = Mth.sin(gait) * 0.06F * amount;
        body.yRot = Mth.sin(gait) * 0.05F * amount;
        body.xRot = 0.06F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.8F * amount;
        // Idle: a slow, heavy breath; the head looks around.
        head.y += Mth.sin(age * 0.08F) * 0.3F * still;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.4F;
        // The punch: the right arm swings up to the front and drives out.
        if (attackTime > 0) { float s = Mth.sin(attackTime * Mth.PI); arm1.xRot -= 1.8F * s; arm1.yScale += 0.15F * s; body.yRot -= 0.25F * s; body.xRot += 0.12F * s; }
        // The stretch: both arms come up to the front and shoot out like rubber, then snap back.
        float stretch = entity.stretch(age - entity.tickCount);
        if (stretch > 0) {
            float aim = Math.min(1, stretch * 4), reach = stretch < 0.5F ? stretch / 0.5F : Math.max(0, 1 - (stretch - 0.5F) / 0.5F);
            arm1.xRot = Mth.lerp(aim, arm1.xRot, -Mth.HALF_PI); arm2.xRot = Mth.lerp(aim, arm2.xRot, -Mth.HALF_PI);
            arm1.yScale = 1 + 4 * reach; arm2.yScale = 1 + 4 * reach;   // five arm-lengths: 8 blocks at its size
            body.xRot -= 0.1F * aim;
        }
        // The throw: the left arm winds up overhead, then whips forward.
        float toss = entity.throwing(age - entity.tickCount);
        if (toss > 0) {
            float up = toss < 0.6F ? toss / 0.6F : Math.max(0, 1 - (toss - 0.6F) / 0.15F), whip = toss < 0.6F ? 0 : Mth.sin((toss - 0.6F) / 0.4F * Mth.PI);
            arm2.xRot = Mth.lerp(up, arm2.xRot, -2.9F) - 1.6F * whip; body.yRot += 0.3F * up - 0.4F * whip;
        }
        // The leap: both arms shove back against the ground, then spread out as it flies.
        float leap = entity.leap(age - entity.tickCount);
        if (leap > 0) {
            float push = leap < 0.3F ? leap / 0.3F : Math.max(0, 1 - (leap - 0.3F) / 0.3F), fly = leap < 0.3F ? 0 : Mth.sin((leap - 0.3F) / 0.7F * Mth.PI);
            arm1.xRot += 0.6F * push; arm2.xRot += 0.6F * push; bounce.y += 1.5F * push; body.xRot += 0.15F * push;
            arm1.zRot += 0.8F * fly; arm2.zRot -= 0.8F * fly;
        }
        // Swimming (only in deep water): the arms paddle in turn, faster and wider when it is going somewhere.
        float swim = entity.swimming(age - entity.tickCount);
        if (swim > 0) {
            float move = Math.min(1, amount * 2.5F), beat = Mth.sin(age * (0.2F + 0.2F * move)) * (0.4F + 0.6F * move);
            arm1.xRot = Mth.lerp(swim, arm1.xRot, -0.6F + beat); arm2.xRot = Mth.lerp(swim, arm2.xRot, -0.6F - beat);
            arm1.zRot = Mth.lerp(swim, arm1.zRot, 0.25F); arm2.zRot = Mth.lerp(swim, arm2.zRot, -0.25F);
            body.xRot += 0.2F * move * swim;
        }"""),
dict(name="turcrab", model="TurcrabModel", entity="TurcrabEntity", id="turcrab", rig=rig_turcrab,
     doc=""" * Turcrab: an orange crab with blue legs and claws (model by the author). It scuttles on its hind legs, snaps its
 * pincers now and then, lunges with both claws to attack, holds one claw out trembling as it shoots a jet of water from
 * it, and paddles fast in water.""",
     fields="root, bounce, head, body, arm1, pincer1, arm2, pincer2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); pincer1 = arm1.getChild("pincer1"); arm2 = bounce.getChild("arm2"); pincer2 = arm2.getChild("pincer2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        boolean swimming = entity.isInWater() && !entity.onGround();
        float gait = swing * 1.1F;
        leg1.xRot = Mth.cos(gait) * 0.9F * amount; leg2.xRot = -Mth.cos(gait) * 0.9F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.5F * amount;
        body.zRot = Mth.sin(gait) * 0.05F * amount;
        arm1.xRot = Mth.sin(age * 0.07F) * 0.05F + Mth.cos(gait) * 0.12F * amount; arm2.xRot = -Mth.sin(age * 0.07F) * 0.05F - Mth.cos(gait) * 0.12F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.5F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.3F;
        // Idle snapping: the pincers open and shut in little bursts.
        float snap = Math.max(0, Mth.sin(age * 0.09F)) * Math.max(0, Mth.sin(age * 0.9F));
        pincer1.xRot = -0.35F * snap; pincer2.xRot = -0.35F * Math.max(0, Mth.sin(age * 0.09F + 2)) * Math.max(0, Mth.sin(age * 0.9F));
        // The lunge: both claws thrust forward, pincers wide, then clamp.
        if (attackTime > 0) {
            float s = Mth.sin(attackTime * Mth.PI);
            arm1.xRot -= 0.5F * s; arm2.xRot -= 0.5F * s; arm1.z -= 2 * s; arm2.z -= 2 * s;
            pincer1.xRot = attackTime < 0.5F ? -0.6F : 0; pincer2.xRot = pincer1.xRot; bounce.z -= s;
        }
        // The water jet: one claw raised and aimed, trembling, the pincer wide open.
        int jet = entity.jetClaw();
        if (jet != 0) {
            ModelPart arm = jet == 1 ? arm1 : arm2, pincer = jet == 1 ? pincer1 : pincer2;
            arm.xRot = -0.35F + pitch * Mth.DEG_TO_RAD * 0.5F + Mth.sin(age * 3.1F) * 0.04F;
            arm.yRot = (jet == 1 ? 1 : -1) * 0.12F + yaw * Mth.DEG_TO_RAD * 0.4F;
            pincer.xRot = -0.65F;
        }
        // Swimming: the hind legs paddle hard, the claws tucked forward.
        if (swimming) {
            float move = Math.min(1, amount * 2.5F), paddle = Mth.sin(age * (0.3F + 0.5F * move)) * (0.3F + 0.6F * move);
            leg1.xRot = paddle; leg2.xRot = -paddle;
        }"""),
]

CLOTHES = """package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.TattletoadEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * The Tattletoad's clothes, worn over its main outfit: the fisher's straw hat and leather vest, the merchant's mantle,
 * cape and bag, and the warrior's turtle-shell helmet and pauldrons. They hang on the same bones as the Tattletoad and
 * copy its pose; only the outfit's pieces are shown.
 * Generated by Recursos/monster11/gerar_modelos.py.
 */
public class TattletoadClothesModel extends HierarchicalModel<TattletoadEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "tattletoad_clothes"), "main");
    final ModelPart root, bounce, head, hat, helmet, body, vest, mantle, arm1, pauldron1, arm2, pauldron2;

    public TattletoadClothesModel(ModelPart root) {
        this.root = root;
        bounce = root.getChild("bounce"); head = bounce.getChild("head"); hat = head.getChild("hat"); helmet = head.getChild("helmet");
        body = bounce.getChild("body"); vest = body.getChild("vest"); mantle = body.getChild("mantle");
        arm1 = bounce.getChild("arm1"); pauldron1 = arm1.getChild("pauldron1"); arm2 = bounce.getChild("arm2"); pauldron2 = arm2.getChild("pauldron2");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
%(geometry)s
        return LayerDefinition.create(meshdefinition, %(w)d, %(h)d);
    }

    @Override public ModelPart root() { return root; }

    /** Takes the Tattletoad's pose and shows the pieces of its outfit. */
    public void dress(TattletoadModel toad, int outfit) {
        bounce.copyFrom(toad.bounce); head.copyFrom(toad.head); body.copyFrom(toad.body); arm1.copyFrom(toad.arm1); arm2.copyFrom(toad.arm2);
        hat.visible = vest.visible = outfit == TattletoadEntity.FISHER;
        mantle.visible = outfit == TattletoadEntity.MERCHANT;
        helmet.visible = pauldron1.visible = pauldron2.visible = outfit == TattletoadEntity.WARRIOR;
    }

    @Override public void setupAnim(TattletoadEntity entity, float swing, float amount, float age, float yaw, float pitch) { }
}
"""

if __name__ == "__main__":
    for m in MODELS:
        geo, w, h = geometry(m["name"], m["rig"])
        code = HEADER % dict(entity=m["entity"], model=m["model"], doc=m["doc"], id=m["id"], fields=m["fields"], ctor=m["ctor"], geometry=geo, w=w, h=h, anim=m["anim"])
        if m.get("armed"):
            code = code.replace("extends HierarchicalModel<%s> {" % m["entity"], "extends HierarchicalModel<%s> implements net.minecraft.client.model.ArmedModel {" % m["entity"])
            code = code.replace("    @Override public ModelPart root() { return root; }\n", "    @Override public ModelPart root() { return root; }\n" + ARMED)
        open(os.path.join(OUT, m["model"] + ".java"), "w", encoding="utf-8").write(code)
        print("ok", m["model"])
    geo, w, h = geometry("tattletoad_clothes", rig_none)
    open(os.path.join(OUT, "TattletoadClothesModel.java"), "w", encoding="utf-8").write(CLOTHES % dict(geometry=geo, w=w, h=h))
    print("ok TattletoadClothesModel")
