"""Monster Update IV: gera os modelos Java (src/main/java/net/megonha/ucdm/client/*Model.java) a partir dos .bbmodel
de Recursos/monster4/modelos, com as animações escritas à mão.

Antes de converter, alguns modelos são rearmados para nada se soltar nas animações: a cabeça do Speedon passa a ser
filha do pescoço e a cauda dele ganha uma ponta articulada. A geometria em si (cubos, UVs, pivôs) não muda.
O tronco do Killer Kazuo passa a dobrar no quadril e carregar a cabeça e os braços.
Rode com:  python Recursos/monster4/gerar_modelos.py
"""
import json, os, sys, uuid
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import bb2java

OUT = os.path.join(HERE, "..", "..", "src", "main", "java", "net", "megonha", "ucdm", "client")

def load(name): return json.load(open(os.path.join(HERE, "modelos", name + ".bbmodel"), encoding="utf-8"))

def rig_speedon(d):
    """The head hangs from the neck, and the second half of the tail becomes its own bone."""
    groups = {g["uuid"]: g for g in d["groups"]}
    top = {groups[n["uuid"]]["name"]: n for n in d["outliner"]}
    body = top["body"]
    neck = next(c for c in body["children"] if isinstance(c, dict) and groups[c["uuid"]]["name"] == "neck")
    tail = next(c for c in body["children"] if isinstance(c, dict) and groups[c["uuid"]]["name"] == "tail")
    neck["children"].append(top["head"])
    d["outliner"] = [n for n in d["outliner"] if n is not top["head"]]
    elements = {e["uuid"]: e for e in d["elements"]}
    tip = [c for c in tail["children"] if isinstance(c, str) and elements[c]["from"][2] >= 23]
    tail["children"] = [c for c in tail["children"] if c not in tip]
    g = {"uuid": str(uuid.UUID(int=0x5eed0)), "name": "tail_tip", "origin": [0, 15, 23], "rotation": [0, 0, 0]}
    d["groups"].append(g)
    tail["children"].append({"uuid": g["uuid"], "children": tip})
    return d

def rig_kazuo(d):
    """The torso bends at the hips and carries the head and both arms, so they follow it when it rears, leaps or slams."""
    groups = {g["uuid"]: g for g in d["groups"]}
    top = {groups[n["uuid"]]["name"]: n for n in d["outliner"]}
    groups[top["body"]["uuid"]]["origin"] = [0, 12, 4]
    for part in ("head", "arm1", "arm2"): top["body"]["children"].append(top[part])
    d["outliner"] = [n for n in d["outliner"] if groups[n["uuid"]]["name"] not in ("head", "arm1", "arm2")]
    return d

def geometry(name, rig=None):
    d = load(name)
    if rig: d = rig(d)
    path = os.path.join(HERE, f"_{name}_rig.bbmodel")
    json.dump(d, open(path, "w", encoding="utf-8"))
    code, bones, w, h = bb2java.convert(path)
    os.remove(path)
    return code.replace("\t\t", "        ").replace("\t", "    "), w, h

HEADER = """package net.megonha.ucdm.client;

import net.megonha.ucdm.entity.%(entity)s;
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
import net.minecraft.util.Mth;

/**
%(doc)s
 */
public class %(model)s extends HierarchicalModel<%(entity)s> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("ucdm", "%(id)s"), "main");
    final ModelPart %(fields)s;

    public %(model)s(ModelPart root) {
        this.root = root;
%(ctor)s
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition bounce = partdefinition.addOrReplaceChild("bounce", CubeListBuilder.create(), PartPose.offset(0.0F, 24.0F, 0.0F));
%(geometry)s
        return LayerDefinition.create(meshdefinition, %(w)d, %(h)d);
    }

    @Override public ModelPart root() { return root; }

    private static float seconds(net.minecraft.world.entity.AnimationState state, float age) {
        state.updateTime(age, 1); return state.getAccumulatedTime() / 1000F;
    }

    @Override public void setupAnim(%(entity)s entity, float swing, float amount, float age, float yaw, float pitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        amount = Math.min(amount, 1);
        float still = 1 - amount;
%(anim)s
    }
}
"""

MODELS = [
dict(name="applenite", model="AppleniteModel", entity="AppleniteEntity", rig=None,
     doc=""" * Applenite: a little apple on two stubby legs, with a stem and two leaves on top (model by the author). It waddles,
 * rocking from side to side, and its leaves flutter; when it is in love it hops on the spot.""",
     fields="root, bounce, body, leafLeft, leafRight, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); body = bounce.getChild("body");
        leafLeft = body.getChild("body_r1"); leafRight = body.getChild("body_r2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        float gait = swing * 0.9F;
        // A waddle: short quick steps, the whole apple rocking from side to side and bobbing.
        leg1.xRot = Mth.cos(gait) * 1.1F * amount; leg2.xRot = -Mth.cos(gait) * 1.1F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.4F * amount;
        body.zRot = Mth.sin(gait) * 0.12F * amount;
        // The leaves flutter, faster when it walks; idle, it sways gently.
        float flutter = Mth.sin(age * (0.12F + 0.25F * amount)) * (0.08F + 0.12F * amount);
        leafLeft.zRot += flutter; leafRight.zRot -= flutter;
        body.zRot += Mth.sin(age * 0.05F) * 0.04F * still;
        body.yRot = yaw * Mth.DEG_TO_RAD * 0.3F;
        if (entity.isInLove()) bounce.y -= Math.abs(Mth.sin(age * 0.45F)) * 2.5F;   // little happy hops"""),
dict(name="beterabix", model="BeterabixModel", entity="BeterabixEntity", rig=None,
     doc=""" * Beterabix: a beetroot on two legs, with a crown of leaves (model by the author). It waddles like its apple cousin;
 * angry, it leans forward with its leaves bristling, and it attacks with a headbutt.""",
     fields="root, bounce, body, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); body = bounce.getChild("headbody");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        float gait = swing * 0.8F;
        leg1.xRot = Mth.cos(gait) * 1.1F * amount; leg2.xRot = -Mth.cos(gait) * 1.1F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.2F * amount;
        body.zRot = Mth.sin(gait) * 0.1F * amount;
        body.yRot = yaw * Mth.DEG_TO_RAD * 0.3F;
        // Its leaves sway; angry, they bristle (spread out and shiver) and it leans into the charge.
        boolean angry = entity.isAggressive();
        float bristle = angry ? 0.25F + Mth.sin(age * 1.3F) * 0.05F : Mth.sin(age * 0.08F) * 0.05F;
        for (int i = 1; i <= 4; i++) {
            ModelPart leaf = body.getChild("headbody_r" + i);
            float side = i % 2 == 0 ? -1 : 1;
            if (i <= 2) leaf.zRot += side * bristle; else leaf.xRot += side * bristle;
        }
        if (angry) body.xRot += 0.18F;
        // The headbutt: it rears back, then slams its whole body forward.
        if (attackTime > 0) {
            float t = attackTime, rear = t < 0.4F ? t / 0.4F : 0, slam = t < 0.4F ? 0 : Mth.sin((t - 0.4F) / 0.6F * Mth.PI);
            body.xRot += -0.35F * rear + 0.7F * slam;
            bounce.z -= 2.5F * slam;
        }"""),
dict(name="killer_kazuo", model="KillerKazuoModel", entity="KillerKazuoEntity", rig=rig_kazuo,
     doc=""" * Killer Kazuo: a hulking red ape of the jungle (model by the author), drawn at 3.6 times its size. It runs on its
 * knuckles, hammers its chest when it spots prey, leaps at it with its arms thrown back and brings both fists down
 * on it in a crushing slam. The torso bends at the hips and carries the head and both arms, so nothing comes apart.""",
     fields="root, bounce, head, body, arm1, arm2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); body = bounce.getChild("body"); head = body.getChild("head");
        arm1 = body.getChild("arm1"); arm2 = body.getChild("arm2"); leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        float gait = swing * 0.6F;
        // A knuckle-walk: the arms swing with the legs on the other side, the body heaving up and down.
        arm1.xRot = Mth.cos(gait) * 0.8F * amount; arm2.xRot = -Mth.cos(gait) * 0.8F * amount;
        leg1.xRot = -Mth.cos(gait) * 0.9F * amount; leg2.xRot = Mth.cos(gait) * 0.9F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 1.6F * amount;
        body.zRot = Mth.sin(gait) * 0.05F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.8F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.6F;
        // Idle: heavy breathing; hunting, it twitches and jerks its head around, never still.
        float breath = Mth.sin(age * 0.08F);
        body.xRot = -breath * 0.03F * still; head.y += breath * 0.3F * still;
        if (entity.isAggressive()) { head.zRot += Mth.sin(age * 0.9F) * 0.12F; head.yRot += Mth.sin(age * 0.53F) * 0.25F; }
        // The leap: arms thrown back, legs tucked, chest out.
        float leap = entity.leapBlend(age - entity.tickCount);
        arm1.xRot += 1.1F * leap; arm2.xRot += 1.1F * leap; arm1.zRot -= 0.5F * leap; arm2.zRot += 0.5F * leap;
        leg1.xRot += 0.7F * leap; leg2.xRot += 0.7F * leap; body.xRot -= 0.25F * leap; head.xRot -= 0.3F * leap;
        // The slam: both fists raised high over the head, then brought down together.
        if (attackTime > 0) {
            float t = attackTime, raise = t < 0.45F ? t / 0.45F : Math.max(0, 1 - (t - 0.45F) / 0.2F), slam = t < 0.45F ? 0 : Mth.sin(Math.min(1, (t - 0.45F) / 0.55F) * Mth.PI);
            arm1.xRot += -2.8F * raise + 0.5F * slam; arm2.xRot += -2.8F * raise + 0.5F * slam;
            body.xRot += -0.25F * raise + 0.3F * slam; head.xRot += 0.3F * slam;
            bounce.y += 1.5F * slam;
        }
        // The roar: it rears up and beats its chest, fist after fist.
        if (entity.roarAnimation.isStarted()) {
            float t = seconds(entity.roarAnimation, age);
            if (t > 1.6F) entity.roarAnimation.stop();
            else {
                float w = Math.min(1, Math.min(t / 0.2F, (1.6F - t) / 0.25F)), beat = Mth.sin(t * 22);
                body.xRot -= 0.35F * w; head.xRot -= 0.5F * w;
                arm1.xRot += (-1.4F + 0.5F * beat) * w; arm2.xRot += (-1.4F - 0.5F * beat) * w;
                arm1.zRot += 0.6F * w; arm2.zRot -= 0.6F * w;
            }
        }"""),
dict(name="giga_lurker", model="GigaLurkerModel", entity="GigaLurkerEntity", rig=None,
     doc=""" * Giga Lurker: a Grim Lurker grown to monstrous size (model by the author), drawn at 2.75 times its size. Its four
 * long legs step in pairs like a spider's, the fangs in front strike, and the head rears back and lunges to spit.""",
     fields="root, bounce, head, body, arm1, arm2, leg1, leg2, leg3, leg4",
     ctor="""        bounce = root.getChild("bounce"); head = bounce.getChild("head"); body = bounce.getChild("body");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2");
        leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2"); leg3 = bounce.getChild("leg3"); leg4 = bounce.getChild("leg4");""",
     anim="""        float gait = swing * 0.5F;
        // A spider's gait: the legs move in diagonal pairs, swinging forward and lifting off the ground as they do.
        ModelPart[] legs = {leg1, leg2, leg3, leg4};
        float[] phase = {0, Mth.PI, Mth.PI, 0};
        for (int i = 0; i < 4; i++) {
            float side = legs[i].x < 0 ? 1 : -1;   // the lift is a roll toward the body, so its sign follows the side
            legs[i].yRot = Mth.cos(gait + phase[i]) * 0.35F * amount * side;
            legs[i].zRot = side * Math.max(0, Mth.sin(gait + phase[i])) * 0.3F * amount;
        }
        bounce.y -= Math.abs(Mth.sin(gait * 2)) * 0.8F * amount;
        // Idle: the fangs work slowly and the head sways, scenting the air.
        float idle = Mth.sin(age * 0.07F);
        arm1.xRot = idle * 0.08F; arm2.xRot = -idle * 0.08F;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.25F + Mth.sin(age * 0.03F) * 0.06F * still;
        head.xRot = pitch * Mth.DEG_TO_RAD * 0.2F;
        body.xRot = idle * 0.015F;
        // The bite: the fangs rear up and stab down.
        if (attackTime > 0) {
            float t = attackTime, rear = t < 0.4F ? t / 0.4F : 0, stab = t < 0.4F ? 0 : Mth.sin((t - 0.4F) / 0.6F * Mth.PI);
            arm1.xRot += -0.6F * rear + 0.7F * stab; arm2.xRot += -0.6F * rear + 0.7F * stab;
            head.xRot += 0.12F * stab;
        }
        // The spit: the head rears back, then lunges forward as the venom flies.
        if (entity.spitAnimation.isStarted()) {
            float t = seconds(entity.spitAnimation, age);
            if (t > 1.0F) entity.spitAnimation.stop();
            else {
                float rear = Math.min(1, t / 0.6F) * (t < 0.6F ? 1 : 0), lunge = t >= 0.6F ? Mth.sin((t - 0.6F) / 0.4F * Mth.PI) : 0;
                head.xRot += -0.25F * rear + 0.2F * lunge; body.xRot += -0.04F * rear + 0.03F * lunge;
            }
        }"""),
dict(name="speedon", model="SpeedonModel", entity="SpeedonEntity", rig=rig_speedon,
     doc=""" * Speedon: a lean, golden, supersonic runner traced with glowing orange (model by the author). It gallops with its
 * whole body, neck stretched and tail streaming straight back, faster the faster it goes; it strikes with a snapping
 * lunge. The head hangs from the neck and the tail has a jointed tip, so nothing comes apart.""",
     fields="root, bounce, body, neck, head, tail, tailTip, arm1, arm2, leg1, leg2",
     ctor="""        bounce = root.getChild("bounce"); body = bounce.getChild("body"); neck = body.getChild("neck"); head = neck.getChild("head");
        tail = body.getChild("tail"); tailTip = tail.getChild("tail_tip");
        arm1 = bounce.getChild("arm1"); arm2 = bounce.getChild("arm2"); leg1 = bounce.getChild("leg1"); leg2 = bounce.getChild("leg2");""",
     anim="""        float gait = swing * 0.75F;
        // A gallop: the front and back legs of each side swing opposite, the body pitching with every stride.
        arm1.xRot = Mth.cos(gait) * 1.1F * amount; arm2.xRot = Mth.cos(gait + Mth.PI) * 1.1F * amount;
        leg1.xRot = Mth.cos(gait + Mth.PI) * 1.2F * amount; leg2.xRot = Mth.cos(gait) * 1.2F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 2F * amount;
        body.xRot = Mth.sin(gait * 2) * 0.05F * amount;
        // At speed the neck stretches forward and the tail streams straight back; idle, the tail sways.
        neck.xRot = 0.35F * amount + Mth.sin(age * 0.06F) * 0.04F * still;
        head.xRot = -0.3F * amount + pitch * Mth.DEG_TO_RAD * 0.5F;
        neck.yRot = yaw * Mth.DEG_TO_RAD * 0.4F; head.yRot = yaw * Mth.DEG_TO_RAD * 0.3F;
        tail.xRot = 0.25F * amount + Mth.sin(age * 0.07F) * 0.05F * still;
        tail.yRot = Mth.sin(gait) * 0.15F * amount + Mth.sin(age * 0.05F) * 0.12F * still;
        tailTip.yRot = Mth.sin(gait - 0.8F) * 0.2F * amount + Mth.sin(age * 0.05F - 0.6F) * 0.15F * still;
        // The strike: the neck snaps forward and the head darts at its prey.
        if (attackTime > 0) {
            float strike = Mth.sin(attackTime * Mth.PI);
            neck.xRot += 0.5F * strike; head.xRot += 0.3F * strike; body.xRot += 0.1F * strike;
        }"""),
]

for m in MODELS:
    geo, w, h = geometry(m["name"], m["rig"])
    code = HEADER % dict(entity=m["entity"], model=m["model"], doc=m["doc"], id=m["name"], fields=m["fields"], ctor=m["ctor"], geometry=geo, w=w, h=h, anim=m["anim"])
    open(os.path.join(OUT, m["model"] + ".java"), "w", encoding="utf-8").write(code)
    print("ok", m["model"])
