"""Monster Update VI (Heavy Impact): builds the Stonestake model from scratch. (The Anker has been the author's own model since
0.45.0, exported by exportar_modelos.py; the one built here before is kept in modelos/anker_0.32.bbmodel.)

- Stonestake: a rhinoceros of stone (from the reference art), in plain grey rock (Minecraft's stone texture, 0.32.1), with a long nasal horn (its own
  bone, which the model scales when the horn grows) and a small one above it.

Writes modelos/stonestake.bbmodel (open it in Blockbench), the textures stonestake.png and stonestake_glow.png next to
this script, and the Java model src/main/java/net/megonha/ucdm/client/StonestakeModel.java (with its animations).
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
    for builder in (stonestake,):
        m, tex, glow = builder()
        m.save(os.path.join(HERE, "modelos", m.name + ".bbmodel"), tex)
        tex.save(os.path.join(HERE, m.name + ".png"))
        glow.save(os.path.join(HERE, m.name + "_glow.png"))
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
