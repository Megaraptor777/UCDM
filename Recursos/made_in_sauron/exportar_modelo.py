"""
Exporta o modelo novo (0.46.0) do Made In Sauron, feito no Blockbench 5 com as próprias animações, para o renderizador
do UCDM (client/bb/BbModel.java), com as funções de Recursos/sageki/exportar.py:

  made_in_sauron.bbmodel  ->  assets/ucdm/bbmodel/made_in_sauron.json  e  made_in_sauron.png (sem nenhuma alteração)

Saem daqui também:
- made_in_sauron_glow.png (olhos e as rachaduras de magma mais quentes, brilham no escuro) e made_in_sauron_frost.png (o
  gelo por cima dele na câmara criogênica);
- `attack_claw_m` e `attack_tail_m`, os golpes espelhados, para o lado em que o alvo está;
- `death`, que o arquivo não tinha: cambaleia, ruge, desaba de barriga e fica. As pernas são resolvidas para os pés não
  saírem do chão;
- src/main/java/net/megonha/ucdm/entity/SauronPaths.java: onde estão a cabeça e a cauda a cada tick de cada animação e
  para onde o focinho aponta no lança-chamas, para o servidor acertar o que o modelo encosta, no tick em que encosta.

Rode com:  python Recursos/made_in_sauron/exportar_modelo.py
"""
import math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..", "..")
sys.path.insert(0, os.path.join(HERE, "..", "sageki")); sys.path.insert(0, os.path.join(HERE, "..", "monster6"))
from exportar import export, rotation_matrix, apply
from exportar_modelos import mirrored, sample, bone_path

SCALE = 1.3 / 16   # MadeInSauronEntity.SCALE
EYES = {(34, 172, 50), (80, 224, 72), (14, 96, 34), (214, 255, 190)}
LAVA = {(250, 138, 32), (255, 162, 48)}


# --- a morte ---
def leg_angles(bones, side, drop):
    """Ângulos (perna, joelho, tornozelo) que mantêm o pé no lugar, e reto, com o quadril `drop` px mais baixo."""
    by = {b["name"]: b["pivot"] for b in bones}
    knee, ankle, foot = by["knee_" + side], by["ankle_" + side], by["foot_" + side]
    def reach(a, b):
        m, n = rotation_matrix([a, 0, 0]), rotation_matrix([a + b, 0, 0])
        p, q = apply(m, knee), apply(n, ankle)
        return p[1] + q[1] + foot[1], p[2] + q[2] + foot[2]
    want = (knee[1] + ankle[1] + foot[1] - drop, knee[2] + ankle[2] + foot[2])
    a, b = (-1.5 * drop, 3.2 * drop)
    for _ in range(80):
        y, z = reach(a, b); ey, ez = want[0] - y, want[1] - z
        if abs(ey) + abs(ez) < 1e-4: break
        ya, za = reach(a + .01, b); yb, zb = reach(a, b + .01)
        j = ((ya - y) / .01, (yb - y) / .01, (za - z) / .01, (zb - z) / .01)
        det = j[0] * j[3] - j[1] * j[2]
        if abs(det) < 1e-6: a += 1; continue
        da, db = (ey * j[3] - j[1] * ez) / det, (j[0] * ez - ey * j[2]) / det
        size = max(1, (abs(da) + abs(db)) / 8)
        a += da / size; b += db / size
    y, z = reach(a, b)
    assert abs(want[0] - y) + abs(want[1] - z) < 0.05, (side, drop, y, z, want)
    return a, b, -a - b


def death(bones):
    #        t   desce  rola  pesc1 pesc2 cabeça(x, y, z)  mandíbula  caudas(x)   vela
    keys = [(0.0,  0.0,  0,    0,    0,   (0, 0, 0),        0,   (0, 0, 0, 0),    1.0),
            (0.3,  6.0, -4,  -14,  -10,   (-8, 12, 6),     34,   (6, 5, 4, 3),    1.05),
            (0.6,  2.0,  5,  -18,  -14,   (-14, -12, -6),  42,   (-4, -5, -5, -4), 1.08),
            (1.0,  4.0, -4,  -16,  -16,   (-18, 6, 4),     44,   (4, 4, 4, 4),    1.05),
            (1.35, 9.0,  2,    6,    2,   (-4, 4, 6),      30,   (6, 6, 6, 5),    0.95),
            (1.7, 16.5,  0,   28,   14,   (-26, 0, 8),     16,   (2, 5, 8, 8),    0.85),
            (1.85, 15.0, 0,   25,   11,   (-24, 0, 8),     22,   (-1, 0, 3, 5),   0.88),
            (2.1, 16.5,  0,   31,   14,   (-41, 0, 10),     8,   (-3, -3, -2, 0),  0.8),
            (3.0, 17.0,  0,   32,   14,   (-42, 0, 11),     6,   (-3, -3, -2, 0),  0.72)]
    out = {"length": 3.0, "loop": "hold", "bones": {}}
    def key(bone, kind, t, v): out["bones"].setdefault(bone, {}).setdefault(kind, []).append([t] + [round(c, 4) for c in v] + [1])
    for t, drop, roll, n1, n2, head, jaw, tails, sail in keys:
        key("body", "position", t, (0, drop, 0)); key("body", "rotation", t, (0, 0, roll))
        key("neck_1", "rotation", t, (n1, 0, 0)); key("neck_2", "rotation", t, (n2, 0, 0))
        key("head", "rotation", t, head); key("jaw", "rotation", t, (jaw, 0, 0))
        key("sail_group", "scale", t, (1, sail, 1))
        for i, x in enumerate(tails): key(f"tail_{i + 1}", "rotation", t, (x, 0, 0))
    for side in ("fl", "fr", "bl", "br"):   # mais quadros: entre eles o pé não pode sair do chão
        for k in range(61):
            t = round(k / 20, 3)
            drop = sample(out["bones"]["body"]["position"], t)[1]
            a, b, c = leg_angles(bones, side, max(0, drop))
            key("leg_" + side, "position", t, (0, drop, 0)); key("leg_" + side, "rotation", t, (a, 0, 0))
            key("knee_" + side, "rotation", t, (b, 0, 0)); key("ankle_" + side, "rotation", t, (c, 0, 0))
    return out


# --- as tabelas do servidor ---
def aim(bones, animation):
    """Para onde o focinho aponta a cada tick: graus à direita."""
    index = {b["name"]: b for b in bones}
    out = []
    for tick in range(round(animation["length"] * 20) + 1):
        v, bone = (0, 0, -1), index["head"]
        while True:
            channels = animation["bones"].get(bone["name"], {})
            turn = sample(channels["rotation"], tick / 20) if "rotation" in channels else [0, 0, 0]
            v = apply(rotation_matrix([math.degrees(bone["rot"][c]) + turn[c] for c in range(3)]), v)
            if bone["parent"] < 0: break
            bone = bones[bone["parent"]]
        out.append(math.degrees(math.atan2(-v[0], -v[2])))
    return out


def write_paths(bones, animations):
    names = ["attack_bite", "attack_horns", "attack_claw", "attack_tail", "attack_stomp", "dash", "skill_flame", "skill_fireballs", "skill_quake",
             "skill_pull", "skill_push", "skill_thunder", "skill_meteors", "skill_leap", "skill_leap_land"]
    rows = []
    for name in names:
        head, jaw = (bone_path(bones, animations[name], bone, SCALE) for bone in ("head", "jaw"))
        rows.append((name.replace("attack_", "").replace("skill_", "").upper(), [(a + b) / 2 for a, b in zip(head, jaw)]))
    rows.append(("TAIL_TIP", bone_path(bones, animations["attack_tail"], "tail_4", SCALE)))
    rows.append(("FLAME_AIM", aim(bones, animations["skill_flame"])))
    with open(os.path.join(ROOT, "src", "main", "java", "net", "megonha", "ucdm", "entity", "SauronPaths.java"), "w", encoding="utf-8", newline="\n") as f:
        f.write("package net.megonha.ucdm.entity;\n\n/**\n * Where Made In Sauron's head is on each tick of each of its animations, measured on the model itself: blocks to its\n"
                " * right, up and ahead, in threes. TAIL_TIP is the end of the tail in its tail attack, and FLAME_AIM how many degrees to its\n"
                " * right the snout points while it breathes fire. Generated by Recursos/made_in_sauron/exportar_modelo.py.\n */\n"
                "final class SauronPaths {\n    private SauronPaths() { }\n")
        for constant, values in rows:
            f.write(f"    static final float[] {constant} = {{{', '.join('0F' if abs(v) < 0.005 else f'{v:.2f}F' for v in values)}}};\n")
        f.write("}\n")


def edit(bones, animations):
    write_paths(bones, animations)
    for name in ("attack_claw", "attack_tail"): animations[name + "_m"] = mirrored(animations[name])
    animations["death"] = death(bones)


# --- as texturas ---
def overlays():
    skin = Image.open(os.path.join(HERE, "made_in_sauron.png")).convert("RGBA")
    glow, frost = Image.new("RGBA", skin.size), Image.new("RGBA", skin.size)
    for x in range(skin.width):
        for y in range(skin.height):
            c = skin.getpixel((x, y))
            if not c[3]: continue
            if c[:3] in EYES or c[:3] in LAVA: glow.putpixel((x, y), c)
            # o gelo: uma camada azul translúcida, lisa, com riscos de geada na diagonal a cada 8 px
            frost.putpixel((x, y), (196, 232, 255, 225) if (x + y) % 8 == 0 else (96, 176, 236, 200))
    glow.save(os.path.join(HERE, "made_in_sauron_glow.png"))
    frost.save(os.path.join(HERE, "made_in_sauron_frost.png"))


if __name__ == "__main__":
    export(os.path.join(HERE, "made_in_sauron.bbmodel"), "made_in_sauron", HERE, edit, -1)
    overlays()
