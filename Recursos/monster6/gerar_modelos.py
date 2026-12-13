"""Monster Update VI (Heavy Impact): builds the Anker and Stonestake models from scratch.

- Anker: a new model based on the old one (Backup/.../Anker.bbmodel, kept in modelos/anker_antigo.bbmodel) and the
  reference art: a low, broad ankylosaur in olive armour plates, with big dark spikes along its back and sides, a
  beaked head with little horns and glowing green eyes, thick clawed legs, and a long spiked tail ending in a stone
  club (the old model's tail went straight up; this one is carried level, as the reference shows).
- Stonestake: a rhinoceros of stone (from the reference art), in plain grey rock (Minecraft's stone texture, 0.32.1), with a long nasal horn (its own
  bone, which the model scales when the horn grows) and a small one above it.

Writes modelos/anker.bbmodel and modelos/stonestake.bbmodel (open them in Blockbench), the textures anker.png,
anker_glow.png, stonestake.png and stonestake_glow.png next to this script, and the Java models
src/main/java/net/megonha/ucdm/client/AnkerModel.java and StonestakeModel.java (with their animations).
Rode com:  python Recursos/monster6/gerar_modelos.py
"""
import json, os, sys
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE); sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import bb2java
from construtor import Model, plates, rings, flat, stone, smooth, vanilla_stone, with_eyes

OUT = os.path.join(HERE, "..", "..", "src", "main", "java", "net", "megonha", "ucdm", "client")
os.makedirs(os.path.join(HERE, "modelos"), exist_ok=True)

# ============================== Anker ==============================
def anker():
    m = Model("anker")
    body = m.group("body", (0, 14, 0))
    # The armour covers only the back; the flanks below the side spikes are bare, smooth and lighter (0.32.1).
    m.cube(body, (-11, 16, -13), (11, 22, 13), "armour", name="torso")
    m.cube(body, (-11, 9, -13), (11, 16, 13), "hide", name="flank")
    m.cube(body, (-9, 22, -11), (9, 26, 11), "armour", name="dome")
    m.cube(body, (-6, 26, -8), (6, 28, 8), "armour", name="dome_top")
    m.cube(body, (-10, 8, -11), (10, 9, 11), "belly", name="belly")
    # The big dark spikes along the back, in pairs, raked backwards and splayed out; a row of small ones down the spine.
    for z, size in ((-8, 6), (0, 8), (8, 6)):
        for s in (-1, 1):
            x = 5 * s
            # sunk four pixels into the dome, so no edge of the base shows when the spike leans
            m.cube(body, (x - 1.5, 22, z - 1.5), (x + 1.5, 26 + size, z + 1.5), "spike", rotation=(20, 0, -15 * s), origin=(x, 26, z), name="dorsal")
            m.cube(body, (x - 0.5, 26 + size, z - 0.5), (x + 0.5, 30 + size, z + 0.5), "spike_tip", rotation=(20, 0, -15 * s), origin=(x, 26, z), name="dorsal_tip")
    for z in (-11, -4, 4, 11):
        m.cube(body, (-1, 25 if abs(z) < 9 else 23, z - 1), (1, 32 if abs(z) < 9 else 29, z + 1), "spike", rotation=(25, 0, 0), origin=(0, 27, z), name="spine")
    # Side spikes, pointing out and back, the biggest over the shoulders.
    for z, length in ((-9, 9), (0, 7), (8, 6)):
        for s in (-1, 1):
            x0 = 11 if s > 0 else -11
            # the root runs four pixels into the body
            m.cube(body, (x0 - 4 if s > 0 else x0 - length, 16, z - 1.5), (x0 + length if s > 0 else x0 + 4, 19, z + 1.5), "spike", rotation=(0, -25 * s, 0), origin=(x0, 17.5, z), name="side")
            tip = x0 + length if s > 0 else x0 - length
            m.cube(body, (tip if s > 0 else tip - 3, 17, z - 0.5), (tip + 3 if s > 0 else tip, 18, z + 0.5), "spike_tip", rotation=(0, -25 * s, 0), origin=(x0, 17.5, z), name="side_tip")

    head = m.group("head", (0, 14, -13))
    m.cube(head, (-6, 10, -18), (6, 19, -13), "hide", name="neck")
    m.cube(head, (-6, 9, -27), (6, 17, -18), "head", name="skull")
    # A helmet of armour plates over the top of the skull and the neck (0.32.1), a pixel proud of the bare hide.
    m.cube(head, (-7, 15, -28), (7, 18, -17), "armour", name="helmet")
    m.cube(head, (-7, 16, -18), (7, 20, -12), "armour", name="neck_guard")
    m.cube(head, (-4, 9, -31), (4, 14, -27), "beak", name="beak")
    for s in (-1, 1):
        m.cube(head, (3 if s > 0 else -9, 17, -20), (9 if s > 0 else -3, 19, -18), "spike", rotation=(0, 30 * s, 15 * s), origin=(6 * s, 18, -19), name="horn")
        m.cube(head, (4 if s > 0 else -9, 9, -24), (9 if s > 0 else -4, 11, -22), "spike", rotation=(0, -20 * s, 0), origin=(6 * s, 10, -23), name="cheek")

    legs = {}
    for name, x, z, w, h in (("front_right", -7, -7, 7, 10), ("front_left", 7, -7, 7, 10), ("back_right", -7.5, 8, 8, 11), ("back_left", 7.5, 8, 8, 11)):
        g = m.group(name, (x, h, z))
        m.cube(g, (x - w / 2, 0, z - w / 2), (x + w / 2, h, z + w / 2), "skin", name="leg")
        for i in (-1, 0, 1):   # three claws in front
            cx = x + i * (w / 2 - 1)
            m.cube(g, (cx - 0.5, 0, z - w / 2 - 2), (cx + 0.5, 1, z - w / 2), "claw", name="claw")
        legs[name] = g

    tail1 = m.group("tail", (0, 16, 13))
    m.cube(tail1, (-5, 16, 13), (5, 20, 25), "armour", name="tail1")
    m.cube(tail1, (-5, 12, 13), (5, 16, 25), "hide", name="tail1_under")
    tail2 = m.group("tail2", (0, 16, 25), parent=tail1)
    m.cube(tail2, (-3.5, 16, 25), (3.5, 19, 37), "armour", name="tail2")
    m.cube(tail2, (-3.5, 13, 25), (3.5, 16, 37), "hide", name="tail2_under")
    tail3 = m.group("tail3", (0, 16, 37), parent=tail2)
    m.cube(tail3, (-2.5, 16, 37), (2.5, 18, 47), "armour", name="tail3")
    m.cube(tail3, (-2.5, 14, 37), (2.5, 16, 47), "hide", name="tail3_under")
    for group, z, x in ((tail1, 19, 5), (tail2, 31, 3.5)):
        for s in (-1, 1):
            m.cube(group, (x - 2 if s > 0 else -x - 3, 15, z - 1), (x + 3 if s > 0 else -x + 2, 17, z + 1), "spike", rotation=(0, -30 * s, 0), origin=(x * s, 16, z), name="tail_spike")
    club = m.group("club", (0, 16, 47), parent=tail3)
    m.cube(club, (-6, 11, 47), (6, 21, 55), "club", name="club")
    for s in (-1, 1):
        m.cube(club, (6 if s > 0 else -8, 13, 48), (8 if s > 0 else -6, 19, 54), "club", name="lobe")
    m.cube(club, (-4, 21, 48), (4, 22, 54), "club", name="ridge")
    m.cube(club, (-4, 10, 48), (4, 11, 54), "club", name="keel")

    glow = []
    painters = {
        "armour": plates((112, 130, 50), (66, 80, 30), (146, 164, 74)),
        "head": with_eyes(smooth((150, 162, 92), (172, 182, 112), (122, 134, 70)), (150, 255, 40), (40, 70, 10), (3, 3), glow),
        "hide": smooth((150, 162, 92), (172, 182, 112), (122, 134, 70)),
        "belly": rings((156, 150, 96), (124, 118, 72)),
        "skin": rings((102, 120, 46), (78, 94, 34)),
        "spike": flat((50, 60, 34), highlight=(84, 98, 58)),
        "spike_tip": flat((38, 46, 26)),
        "claw": flat((40, 44, 30)),
        "beak": flat((62, 68, 52), highlight=(92, 98, 80)),
        "club": stone((120, 134, 62), (78, 90, 36), (150, 164, 86)),
    }
    m.pack()
    tex = m.paint(painters)
    g = Image.new("RGBA", tex.size, (0, 0, 0, 0))
    for x, y in glow: g.putpixel((x, y), tex.getpixel((x, y))[:3] + (255,))
    return m, tex, g

# ============================== Stonestake ==============================
def stonestake():
    m = Model("stonestake")
    body = m.group("body", (0, 13, 0))
    m.cube(body, (-9, 9, -10), (9, 24, 14), "stone", name="torso")
    m.cube(body, (-8, 24, -9), (8, 27, 3), "stone", name="hump")
    m.cube(body, (-8, 24, 5), (8, 25, 13), "stone", name="haunch")
    m.cube(body, (-8, 11, -13), (8, 23, -10), "stone", name="chest")
    m.cube(body, (-8, 8, -8), (8, 9, 12), "belly", name="belly")
    tail = m.group("tail", (0, 21, 14), parent=body)
    m.cube(tail, (-1, 15, 14), (1, 21, 16), "stone", name="tail")
    m.cube(tail, (-1.5, 12, 14.5), (1.5, 15, 15.5), "toe", name="tassel")

    head = m.group("head", (0, 17, -12))
    m.cube(head, (-6, 10, -22), (6, 22, -12), "face", name="skull")
    m.cube(head, (-5, 9, -30), (5, 18, -22), "stone", name="snout")
    m.cube(head, (-4, 8, -30), (4, 9, -24), "belly", name="lip")
    for s in (-1, 1):
        m.cube(head, (4.5 if s > 0 else -6.5, 21, -15), (6.5 if s > 0 else -4.5, 26, -13), "stone", rotation=(0, 0, -20 * s), origin=(5.5 * s, 21, -14), name="ear")
    m.cube(head, (-1.5, 16, -25), (1.5, 22, -22), "horn", rotation=(-20, 0, 0), origin=(0, 18, -23.5), name="small_horn")
    # The nasal horn: built upright inside its own bone, which is tilted forward; growing it scales that bone from the base.
    # A socket of horn sunk into the snout under the base, so the tilted horn never shows a gap (0.32.1); it stays
    # its size when the horn grows.
    m.cube(head, (-3, 15, -30), (3, 20, -24), "horn", rotation=(-30, 0, 0), origin=(0, 18, -27), name="horn_socket")
    horn = m.group("horn", (0, 17, -27), rotation=(-30, 0, 0), parent=head)
    m.cube(horn, (-2.5, 16, -29.5), (2.5, 23, -24.5), "horn", name="horn_base")
    m.cube(horn, (-1.5, 23, -28.5), (1.5, 30, -25.5), "horn", name="horn_mid")
    m.cube(horn, (-1, 30, -28), (1, 35, -26), "horn", name="horn_upper")
    m.cube(horn, (-0.5, 35, -27.5), (0.5, 38, -26.5), "horn", name="horn_tip")

    for name, x, z, w in (("front_right", -5.5, -6, 6), ("front_left", 5.5, -6, 6), ("back_right", -5.5, 9, 7), ("back_left", 5.5, 9, 7)):
        g = m.group(name, (x, 10, z))
        m.cube(g, (x - w / 2, 0, z - w / 2), (x + w / 2, 10, z + w / 2), "stone", name="leg")
        for i in (-1, 1):
            cx = x + i * (w / 2 - 1.5)
            m.cube(g, (cx - 1, 0, z - w / 2 - 1), (cx + 1, 2, z - w / 2), "toe", name="toe")

    horn_pixels = []
    painters = {
        # plain rock, Minecraft's stone (0.32.1: no more grid of facets)
        "stone": vanilla_stone(1.05),
        "face": with_eyes(vanilla_stone(1.05), (230, 226, 214), (60, 40, 26), (2, 3)),
        "belly": vanilla_stone(0.85),
        "toe": vanilla_stone(0.72),
        "horn": vanilla_stone(1.3, (1.0, 1.0, 0.97)),
    }
    m.pack()
    tex = m.paint(painters)
    # The glow: the horn's faces in bright white, drawn only while the horn is grown.
    g = Image.new("RGBA", tex.size, (0, 0, 0, 0))
    for e in m.elements:
        if e["_role"] != "horn" or e["name"] in ("small_horn", "horn_socket"): continue
        for face, (u, v, w, h) in Model.faces(e).items():
            for x in range(u, u + w):
                for y in range(v, v + h): g.putpixel((x, y), (255, 255, 250, 255))
    return m, tex, g

def java(m, path_rig, model_name, entity, doc, fields, ctor, anim):
    bb = os.path.join(HERE, "modelos", m.name + ".bbmodel")
    code, bones, w, h = bb2java.convert(bb)
    code = code.replace("\t\t", "        ").replace("\t", "    ")
    header = open(os.path.join(HERE, "modelo.java.txt"), encoding="utf-8").read()
    out = header % dict(entity=entity, model=model_name, doc=doc, id=m.name, fields=fields, ctor=ctor, geometry=code, w=w, h=h, anim=anim)
    open(os.path.join(OUT, model_name + ".java"), "w", encoding="utf-8").write(out)

ANKER_ANIM = """        // A heavy four-legged walk: legs in diagonal pairs, the armoured body rolling a little, the tail swaying in a wave.
        float gait = swing * 0.6F;
        frontRight.xRot = Mth.cos(gait) * 0.6F * amount; backLeft.xRot = Mth.cos(gait) * 0.6F * amount;
        frontLeft.xRot = -Mth.cos(gait) * 0.6F * amount; backRight.xRot = -Mth.cos(gait) * 0.6F * amount;
        bounce.y -= Math.abs(Mth.sin(gait)) * 0.5F * amount;
        body.zRot = Mth.sin(gait) * 0.04F * amount;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.5F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.4F;
        float wave = age * 0.07F + gait * 0.5F, sway = 0.12F * still + 0.18F * amount;
        tail.yRot = Mth.sin(wave) * sway; tail2.yRot = Mth.sin(wave - 0.7F) * sway; tail3.yRot = Mth.sin(wave - 1.4F) * sway;
        club.yRot = Mth.sin(wave - 2.1F) * sway * 0.6F;
        float breath = Mth.sin(age * 0.06F);
        body.y += breath * 0.2F * still; head.y += breath * 0.2F * still;
        // Grazing: the head goes down to the grass and nibbles.
        float graze = entity.grazing(age - entity.tickCount);
        if (graze > 0) { head.xRot = 0.9F * graze + Mth.sin(age * 1.1F) * 0.1F * graze; head.y += 3 * graze; }
        // The tail swing: the club swept hard to one side and back, the body twisting into it.
        float swingT = entity.tailSwing(age - entity.tickCount);
        if (swingT > 0) {
            float arc = Mth.sin(swingT * Mth.PI) * entity.tailSide();
            tail.yRot += 0.7F * arc; tail2.yRot += 0.6F * arc; tail3.yRot += 0.5F * arc; club.yRot += 0.4F * arc;
            body.yRot -= 0.18F * arc; head.yRot -= 0.15F * arc;
            tail.xRot -= 0.15F * Mth.sin(swingT * Mth.PI);
        }
        // The headbutt: the head drawn back, then rammed forward and up.
        if (attackTime > 0) {
            float t = attackTime, back = t < 0.35F ? t / 0.35F : 0, ram = t < 0.35F ? 0 : Mth.sin((t - 0.35F) / 0.65F * Mth.PI);
            head.xRot += 0.35F * back - 0.4F * ram; head.z += 2.5F * back - 3.5F * ram; bounce.z -= 1.5F * ram;
        }"""

STONESTAKE_ANIM = """        int state = entity.state();
        boolean charging = state == net.megonha.ucdm.entity.StonestakeEntity.CHARGE;
        // Walking, the legs in diagonal pairs; charging, a pounding gallop whatever its real speed.
        float gait = charging ? age * 0.95F : swing * 0.65F, stride = charging ? 1 : amount;
        frontRight.xRot = Mth.cos(gait) * 0.7F * stride; backLeft.xRot = Mth.cos(gait) * 0.7F * stride;
        frontLeft.xRot = -Mth.cos(gait) * 0.7F * stride; backRight.xRot = -Mth.cos(gait) * 0.7F * stride;
        bounce.y -= Math.abs(Mth.sin(gait)) * (charging ? 1.4F : 0.6F) * stride;
        head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F; head.xRot = pitch * Mth.DEG_TO_RAD * 0.4F;
        // Idle: slow breaths, ears flicking now and then, the tail swishing.
        float breath = Mth.sin(age * 0.07F);
        body.y += breath * 0.15F * still; head.y += breath * 0.15F * still;
        float flick = Math.max(0, Mth.sin(age * 0.21F) - 0.9F) * 4;
        for (int i = 1; i <= 2; i++) head.getChild("head_r" + i).zRot += (i == 1 ? -1 : 1) * 0.3F * flick;
        tail.zRot = Mth.sin(age * 0.15F) * 0.25F;
        if (state == net.megonha.ucdm.entity.StonestakeEntity.WINDUP) {   // head down, horn levelled, a forefoot pawing the dirt
            head.xRot = 0.35F; head.yRot *= 0.3F;
            frontRight.xRot = -0.5F + Mth.sin(age * 0.8F) * 0.55F;
            bounce.y += 0.4F;
        }
        if (charging) { head.xRot = 0.45F; head.yRot = 0; }
        if (state == net.megonha.ucdm.entity.StonestakeEntity.GROW) {   // head thrown up, shaking, while the horn swells
            head.xRot = -0.45F + Mth.sin(age * 1.4F) * 0.06F; head.zRot = Mth.sin(age * 0.9F) * 0.08F;
        }
        // The horn: its length grows with its level (smoothed), and it thickens a little.
        float horn = entity.hornScale(age - entity.tickCount);
        this.horn.yScale = horn; this.horn.xScale = this.horn.zScale = 1 + (horn - 1) * 0.35F;
        // A gore up close: head dipped, then hooked upward.
        if (attackTime > 0) {
            float t = attackTime, dip = t < 0.35F ? t / 0.35F : 0, hook = t < 0.35F ? 0 : Mth.sin((t - 0.35F) / 0.65F * Mth.PI);
            head.xRot += 0.4F * dip - 0.7F * hook;
        }"""

if __name__ == "__main__":
    for builder in (anker, stonestake):
        m, tex, glow = builder()
        m.save(os.path.join(HERE, "modelos", m.name + ".bbmodel"), tex)
        tex.save(os.path.join(HERE, m.name + ".png"))
        glow.save(os.path.join(HERE, m.name + "_glow.png"))
    java(Model("anker"), None, "AnkerModel", "AnkerEntity",
         """ * Anker: a low, broad ankylosaur in olive armour (a new model, after the author's first one and the reference art),
 * drawn at 2.5 times its size: 10% shorter than the Bananosaurus. It plods on thick clawed legs swaying its spiked
 * tail, grazes, rams with its head and sweeps the stone club at the end of its tail around in a wide arc.""",
         "root, bounce, body, head, tail, tail2, tail3, club, frontRight, frontLeft, backRight, backLeft",
         """        bounce = root.getChild("bounce"); body = bounce.getChild("body"); head = bounce.getChild("head");
        tail = bounce.getChild("tail"); tail2 = tail.getChild("tail2"); tail3 = tail2.getChild("tail3"); club = tail3.getChild("club");
        frontRight = bounce.getChild("front_right"); frontLeft = bounce.getChild("front_left");
        backRight = bounce.getChild("back_right"); backLeft = bounce.getChild("back_left");""", ANKER_ANIM)
    java(Model("stonestake"), None, "StonestakeModel", "StonestakeEntity",
         """ * Stonestake: a rhinoceros of stone with a long nasal horn (from the reference art), drawn at 2.2 times its size.
 * It trots and gallops, paws the ground before it charges, and with its head thrown up it makes its horn swell to
 * twice and three times its length (the horn is its own bone, scaled from its base).""",
         "root, bounce, body, tail, head, horn, frontRight, frontLeft, backRight, backLeft",
         """        bounce = root.getChild("bounce"); body = bounce.getChild("body"); tail = body.getChild("tail");
        head = bounce.getChild("head"); horn = head.getChild("horn");
        frontRight = bounce.getChild("front_right"); frontLeft = bounce.getChild("front_left");
        backRight = bounce.getChild("back_right"); backLeft = bounce.getChild("back_left");""", STONESTAKE_ANIM)
    print("ok")
