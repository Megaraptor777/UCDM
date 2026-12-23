"""
Exporta os modelos novos (0.45.0) do Anker e do Terrachio, feitos no Blockbench 5 com as próprias animações, para o
renderizador do UCDM (client/bb/BbModel.java), com as funções de Recursos/sageki/exportar.py:

  Recursos/monster6/modelos/anker.bbmodel        ->  assets/ucdm/bbmodel/anker.json      e Recursos/monster6/anker.png
  Recursos/monster11/modelos/terrachio.bbmodel   ->  assets/ucdm/bbmodel/terrachio.json  e Recursos/monster11/terrachio.png

As texturas saem sem nenhuma alteração; daqui saem também as de brilho (só os olhos). Além das animações do arquivo:

- Anker: `attack_tail_swipe_m`, `attack_tail_spin_m` e `attack_claw_m`, as mesmas espelhadas, para golpear do lado em que o alvo está.
- Terrachio: `punch` e `punch_m`, o soco: o arremesso (`throw`) sem a parte de cavar a lama e mais rápido, com a mão
  direita ou a esquerda. O braço que estica ganha 12 elos no lugar dos 4 do modelo, para não abrir vãos a 8 blocos.

Escreve também, em src/main/java/net/megonha/ucdm/entity, AnkerClub.java (por onde a clava passa em cada golpe, tick a
tick) e TerrachioReach.java (onde estão os punhos no agarrão), para o servidor acertar o que o modelo encosta e no
momento em que encosta.

Os modelos antigos ficaram em modelos/anker_0.32.bbmodel e modelos/terrachio_0.31.bbmodel.
Rode com:  python Recursos/monster6/exportar_modelos.py
"""
import copy, math, os, sys
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SWAMP = os.path.join(HERE, "..", "monster11")
sys.path.insert(0, os.path.join(HERE, "..", "sageki"))
from exportar import export, rotation_matrix, apply

LINKS = 12   # elos do braço esticado


def other_side(name):
    """O osso do outro lado: _l <-> _r, também em leg_fl, foot_br e link_l_3."""
    parts = name.split("_")
    swap = {"l": "r", "r": "l", "fl": "fr", "fr": "fl", "bl": "br", "br": "bl"}
    return "_".join(swap.get(p, p) for p in parts)


def mirrored(animation):
    out = {"length": animation["length"], "loop": animation["loop"], "bones": {}}
    for bone, channels in animation["bones"].items():
        out["bones"][other_side(bone)] = {
            kind: [[t, x if kind != "position" else -x, y if kind != "rotation" else -y, z if kind != "rotation" else -z, i] for t, x, y, z, i in frames]
            for kind, frames in channels.items()}
    return out


def sample(frames, t):
    """Catmull-Rom entre os quadros, como o BbModel.java."""
    if t <= frames[0][0] or len(frames) == 1: return frames[0][1:4]
    if t >= frames[-1][0]: return frames[-1][1:4]
    i = max(k for k in range(len(frames) - 1) if frames[k][0] <= t)
    a, b = frames[i], frames[i + 1]
    p, q = frames[max(0, i - 1)], frames[min(len(frames) - 1, i + 2)]
    u = (t - a[0]) / (b[0] - a[0])
    return [0.5 * (2 * a[c] + (b[c] - p[c]) * u + (2 * p[c] - 5 * a[c] + 4 * b[c] - q[c]) * u * u + (3 * a[c] - p[c] - 3 * b[c] + q[c]) * u ** 3) for c in (1, 2, 3)]


def punch(throw):
    """O arremesso, do braço subindo em diante, em 1 s: bate aos 0,5 s."""
    times = [(0, 0.55), (0.15, 0.72), (0.3, 0.98), (0.4, 1.1), (0.45, 1.15), (0.5, 1.22), (0.6, 1.32), (0.75, 1.5), (1, 1.8)]
    out = {"length": 1.0, "loop": "once", "bones": {}}
    for bone, channels in throw["bones"].items():
        out["bones"][bone] = {}
        for kind, frames in channels.items():
            keys = []
            for k in range(21):
                t = k / 20
                a, b = next((a, b) for a, b in zip(times, times[1:]) if a[0] <= t <= b[0])
                weight = min(1, t / 0.15)   # entra a partir da pose parada
                keys.append([t] + [round(v * weight, 4) for v in sample(frames, a[1] + (b[1] - a[1]) * (t - a[0]) / (b[0] - a[0]))] + [1])
            out["bones"][bone][kind] = keys
    return out


def bone_path(bones, animation, name, scale):
    """O centro de um osso a cada tick: blocos à direita, acima e à frente dos pés do bicho."""
    index = {b["name"]: b for b in bones}
    chain, bone = [], index[name]
    while True:
        chain.append(bone)
        if bone["parent"] < 0: break
        bone = bones[bone["parent"]]
    quads = index[name]["quads"]
    points = [quads[q + c * 5:q + c * 5 + 3] for q in range(0, len(quads), 23) for c in range(4)]
    out = []
    for tick in range(round(animation["length"] * 20) + 1):
        moved = points
        for bone in chain:
            channels = animation["bones"].get(bone["name"], {})
            turn = sample(channels["rotation"], tick / 20) if "rotation" in channels else [0, 0, 0]
            shift = sample(channels["position"], tick / 20) if "position" in channels else [0, 0, 0]
            m = rotation_matrix([math.degrees(bone["rot"][c]) + turn[c] for c in range(3)])
            moved = [[v + bone["pivot"][c] + shift[c] for c, v in enumerate(apply(m, p))] for p in moved]
        x, y, z = ((min(p[c] for p in moved) + max(p[c] for p in moved)) / 2 for c in range(3))
        out += [-x * scale, (24 - y) * scale, -z * scale]
    return out


def write_table(name, comment, rows):
    text = [f"    static final float[] {constant} = {{{', '.join('0F' if abs(v) < 0.005 else f'{v:.2f}F' for v in values)}}};" for constant, values in rows]
    with open(os.path.join(HERE, "..", "..", "src", "main", "java", "net", "megonha", "ucdm", "entity", name + ".java"), "w", encoding="utf-8", newline="\n") as f:
        f.write("package net.megonha.ucdm.entity;\n\n/**\n" + "".join(f" * {line}\n" for line in comment) + f" */\nfinal class {name} {{\n    private {name}() {{ }}\n" + "\n".join(text) + "\n}\n")


def write_club(bones, animations):
    write_table("AnkerClub", ["Where the Anker's club is on each tick of its tail attacks, measured on the model's own animations: blocks to its",
                              "right, up and ahead, in threes. Generated by Recursos/monster6/exportar_modelos.py."],
                [(constant, bone_path(bones, animations[name], "tail_hammer", 2.5 / 16)) for constant, name in (("SWIPE", "attack_tail_swipe"), ("SMASH", "attack_tail_smash"), ("SPIN", "attack_tail_spin"))])


def write_grab(bones, animations):
    """O punho no agarrão: onde estaria sem esticar e quanto avança a cada tick por unidade de alcance."""
    scale = 48 / 58 / 16
    double = copy.deepcopy(animations["grab"])
    fist = double["bones"]["fist_claws_l"]["position"]
    double["bones"]["fist_claws_l"]["position"] = [[t, x * 2, y * 2, z * 2, i] for t, x, y, z, i in fist]
    one, two = bone_path(bones, animations["grab"], "fist_claws_l", scale), bone_path(bones, double, "fist_claws_l", scale)
    write_table("TerrachioReach", ["How far ahead (blocks) the Terrachio's fists are on each tick of its grab, measured on the model's own animation:",
                                   "BASE without stretching, STRETCH what each unit of stretching adds, UP their height. Generated by",
                                   "Recursos/monster6/exportar_modelos.py."],
                [("BASE", [a * 2 - b for a, b in zip(one[2::3], two[2::3])]), ("STRETCH", [b - a for a, b in zip(one[2::3], two[2::3])]), ("UP", one[1::3])])


def edit_anker(bones, animations):
    write_club(bones, animations)
    for name in ("attack_tail_swipe", "attack_claw", "attack_tail_spin"): animations[name + "_m"] = mirrored(animations[name])


def edit_terrachio(bones, animations):
    grab = animations["grab"]["bones"]
    for side in "lr":
        names = [b["name"] for b in bones]
        first, fist = f"link_{side}_0", grab[f"fist_claws_{side}"]["position"]
        own = [b for b in bones if b["name"].startswith(f"link_{side}_")]
        assert len(own) == 4 and all(b["pivot"] == own[0]["pivot"] for b in own), names
        for k in range(LINKS):
            name = f"link_{side}_{k}"
            if k >= 4: bones.append({**copy.deepcopy(own[k % 4]), "name": name})
            part = (k + 1) / LINKS   # o último elo acompanha o punho
            grab.setdefault(name, {})["position"] = [[t, round(x * part, 4), round(y * part, 4), round(z * part, 4), i] for t, x, y, z, i in fist]
        assert first in names
    write_grab(bones, animations)
    animations["punch"] = punch(animations["throw"])
    animations["punch_m"] = mirrored(animations["punch"])


def glow(source, target, eyes):
    """Só os olhos: brilham no escuro."""
    src = Image.open(source).convert("RGBA")
    out = Image.new("RGBA", src.size, (0, 0, 0, 0))
    count = 0
    for x in range(src.width):
        for y in range(src.height):
            c = src.getpixel((x, y))
            if c[:3] in eyes and c[3]: out.putpixel((x, y), c); count += 1
    assert count, "nenhum pixel de olho em " + source
    out.save(target)


if __name__ == "__main__":
    export(os.path.join(HERE, "modelos", "anker.bbmodel"), "anker", HERE, edit_anker, -1)
    export(os.path.join(SWAMP, "modelos", "terrachio.bbmodel"), "terrachio", SWAMP, edit_terrachio, -1)
    glow(os.path.join(HERE, "anker.png"), os.path.join(HERE, "anker_glow.png"), {(214, 232, 62)})
    glow(os.path.join(SWAMP, "terrachio.png"), os.path.join(SWAMP, "terrachio_glow.png"), {(255, 138, 112), (224, 42, 28), (168, 15, 15)})
