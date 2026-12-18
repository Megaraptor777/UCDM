"""
Animações novas de Sageki Kyiozaki, gravadas dentro de Recursos/sageki/Sageki.bbmodel (as 10 originais do modelo ficam
intactas; as daqui são substituídas a cada execução, então rodar de novo é seguro):

  portal_sink, portal_emerge  - mergulha na poça-portal e irrompe de outra
  spears                      - empina e abre a coroa de lanças de sangue
  invisible_slash             - aponta a mão direita por 1,3 s enquanto os cortes invisíveis saem
  telekinesis                 - Manipulação Óssea: mão esquerda erguida, garra aberta, tentáculos se contorcendo
  bone_spikes                 - empina e bate as duas garras no chão
  summon                      - ruge para o céu, chamando os chupacabras
  transfigure                 - estende a garra e toca a vítima
  puddle, reform              - derrete numa poça de sangue (Defesa Perfeita) e se refaz
  amalgam                     - puxa os chupacabras com as garras e os tentáculos para fundi-los
  domain_seal                 - Ato Final: fica de pé e junta as mãos num selo, tentáculos abertos como auréola
  fly                         - os tentáculos das costas viram asas e batem (laço)
  death                       - desaba, tentáculos murchos

Convenção (a mesma do Blockbench e das animações originais): rotação X positiva abaixa o que aponta para a frente e
joga para trás o que aponta para baixo; Z positiva inclina para a esquerda do bicho (o lado -X do Blockbench);
posição Y positiva sobe e Z positiva vai para trás.

Rode com:  python Recursos/sageki/animacoes.py   (depois rode exportar.py)
"""
import json, math, os, uuid

HERE = os.path.dirname(os.path.abspath(__file__))
MODEL = os.path.join(HERE, "Sageki.bbmodel")
PREFIX = "animation.sageki_kyozaki."
SIDES = ("l", "r")


def tentacles(side):
    for i in range(1, 6):
        yield i, f"tentacle_{side}_{i}", f"tentacle_{side}_{i}_b", f"tentacle_{side}_{i}_c"


class Anim:
    def __init__(self, name, length, loop):
        self.name, self.length, self.loop = name, length, loop
        self.channels = {}   # bone -> channel -> [(t, x, y, z)]

    def key(self, bone, channel, *frames):
        self.channels.setdefault(bone, {}).setdefault(channel, []).extend(frames)
        return self

    def rot(self, bone, *frames): return self.key(bone, "rotation", *frames)
    def pos(self, bone, *frames): return self.key(bone, "position", *frames)
    def scale(self, bone, *frames): return self.key(bone, "scale", *frames)

    def pair(self, bone, channel, *frames):
        """The left bone with these frames, the right one mirrored (y and z rotations, x position, flip sign)."""
        self.key(bone % "l", channel, *frames)
        mirrored = [(t, x, -y, -z) if channel == "rotation" else (t, -x, y, z) if channel == "position" else (t, x, y, z) for t, x, y, z in frames]
        return self.key(bone % "r", channel, *mirrored)

    def wave(self, bone, channel, axis, amplitude, period, phase=0.0, base=(0, 0, 0), steps=8):
        """A looping sine on one axis, sampled at `steps` keyframes across the animation (closed: first == last)."""
        frames = []
        for s in range(steps + 1):
            t = self.length * s / steps
            v = list(base)
            v[axis] += amplitude * math.sin(2 * math.pi * (t / period) + phase)
            frames.append((round(t, 4), *[round(c, 3) for c in v]))
        return self.key(bone, channel, *frames)


ANIMS = []
def anim(name, length, loop):
    a = Anim(name, length, loop); ANIMS.append(a); return a


# --- Portais de Sangue ---------------------------------------------------------------------------------------------
a = anim("portal_sink", 0.7, "hold")
a.pos("root", (0, 0, 0, 0), (0.25, 0, -5, 0), (0.7, 0, -8, 0))
a.rot("body", (0, 0, 0, 0), (0.25, 8, 0, 0), (0.7, 14, 0, 0))
a.rot("neck_1", (0, 0, 0, 0), (0.3, 18, 0, 0), (0.7, 26, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.7, 10, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.3, -18, 0, 0), (0.7, -10, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 0, 0, 0), (0.3, 25, 0, -10), (0.7, 40, 0, -18))
a.pair("forearm_%s", "rotation", (0, 0, 0, 0), (0.7, -35, 0, 0))
a.pair("thigh_%s", "rotation", (0, 0, 0, 0), (0.3, -15, 0, 8), (0.7, -25, 0, 12))
a.pair("shin_%s", "rotation", (0, 0, 0, 0), (0.7, 30, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.3, 0, 0, -12), (0.7, 0, 0, -22))
for i, t1, tb, tc in tentacles("l"):
    a.pair(t1.replace("_l_", "_%s_"), "rotation", (0, 0, 0, 0), (0.7, 20 + i * 3, 0, 0))
    a.pair(tb.replace("_l_", "_%s_"), "rotation", (0, 0, 0, 0), (0.7, 15, 0, 0))
for i in range(1, 5):
    a.rot(f"tail_{i}", (0, 0, 0, 0), (0.7, 6, 0, 0))

a = anim("portal_emerge", 0.8, "once")
a.pos("root", (0, 0, -10, 0), (0.25, 0, 3, 0), (0.5, 0, 1, 0), (0.8, 0, 0, 0))
a.rot("body", (0, -28, 0, 0), (0.25, -18, 0, 0), (0.55, 4, 0, 0), (0.8, 0, 0, 0))
a.rot("neck_1", (0, -10, 0, 0), (0.3, 12, 0, 0), (0.8, 0, 0, 0))
a.rot("head", (0, -14, 0, 0), (0.3, 8, 0, 0), (0.8, 0, 0, 0))
a.rot("jaw", (0, -30, 0, 0), (0.35, -32, 0, 0), (0.8, 12, 0, 0))
a.pair("shoulder_%s", "rotation", (0, -60, 0, -25), (0.3, -45, 0, -15), (0.6, 5, 0, 0), (0.8, 0, 0, 0))
a.pair("forearm_%s", "rotation", (0, -20, 0, 0), (0.4, -10, 0, 0), (0.8, 0, 0, 0))
a.pair("claw_%s", "rotation", (0, -25, 0, 0), (0.5, 8, 0, 0), (0.8, 0, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 30), (0.3, 0, 0, 38), (0.8, 0, 0, 0))
for i, t1, tb, tc in tentacles("l"):
    a.pair(tb.replace("_l_", "_%s_"), "rotation", (0, -15, 0, 0), (0.35, -20, 0, 6), (0.8, 0, 0, 0))

# --- Lanças de Sangue ----------------------------------------------------------------------------------------------
a = anim("spears", 1.6, "hold")
a.pos("root", (0, 0, 0, 0), (0.4, 0, 3, 0), (1.6, 0, 3, 0))
a.rot("body", (0, 0, 0, 0), (0.4, -16, 0, 0), (1.0, -18, 0, 0), (1.6, -15, 0, 0))
a.rot("neck_1", (0, 0, 0, 0), (0.4, 8, 0, 0), (1.6, 10, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.4, 4, 0, 0), (1.6, 6, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.4, -22, 0, 0), (1.6, -16, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 0, 0, 0), (0.4, -55, 0, -38), (1.0, -60, 0, -42), (1.6, -58, 0, -40))
a.pair("forearm_%s", "rotation", (0, 0, 0, 0), (0.4, -25, 0, 0), (1.6, -28, 0, 0))
a.pair("claw_%s", "rotation", (0, 0, 0, 0), (0.4, -30, 0, 0), (1.6, -34, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.4, 0, 0, 34), (1.0, 0, 0, 40), (1.6, 0, 0, 36))
for i, t1, tb, tc in tentacles("l"):
    spread = (i - 3) * 9
    a.pair(t1.replace("_l_", "_%s_"), "rotation", (0, 0, 0, 0), (0.4, -10 + spread, 0, 6), (1.6, -12 + spread, 0, 8))
    a.pair(tb.replace("_l_", "_%s_"), "rotation", (0, 0, 0, 0), (0.5, -18, 0, 4), (1.0, -14, 0, 8), (1.6, -18, 0, 4))
    a.pair(tc.replace("_l_", "_%s_"), "rotation", (0, 0, 0, 0), (0.5, -20, 0, 0), (1.6, -24, 0, 0))
a.pair("thigh_%s", "rotation", (0, 0, 0, 0), (0.4, 14, 0, 0), (1.6, 14, 0, 0))
a.pair("shin_%s", "rotation", (0, 0, 0, 0), (0.4, -6, 0, 0), (1.6, -6, 0, 0))
for i in range(1, 5):
    a.rot(f"tail_{i}", (0, 0, 0, 0), (0.4, 5, 0, 0), (1.6, 6, 0, 0))

# --- Cortes Invisíveis Dimensionais (1,3 s apontando a mão) --------------------------------------------------------
a = anim("invisible_slash", 1.5, "once")
a.rot("body", (0, 0, 0, 0), (0.2, -10, -6, 0), (1.3, -10, -6, 0), (1.5, 0, 0, 0))
a.pos("body", (0, 0, 0, 0), (0.2, 0, 1, 1), (1.3, 0, 1, 1), (1.5, 0, 0, 0))
a.rot("neck_1", (0, 0, 0, 0), (0.2, 6, -8, 0), (1.3, 6, -8, 0), (1.5, 0, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.2, 4, -6, 0), (1.3, 4, -6, 0), (1.5, 0, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.2, -8, 0, 0), (1.3, -8, 0, 0), (1.5, 12, 0, 0))
jerks = [(0.2, -78, 8, 22)]
for s in range(10):   # the hand jerks a little with every cut
    t = 0.3 + s * 0.1
    jerks.append((round(t, 2), -78 + (4 if s % 2 else -3), 8 + (3 if s % 2 else -2), 22 + (-4 if s % 2 else 4)))
jerks += [(1.3, -78, 8, 22), (1.5, 0, 0, 0)]
a.rot("shoulder_r", (0, 0, 0, 0), *jerks)
a.rot("forearm_r", (0, 0, 0, 0), (0.2, -30, 0, 0), (1.3, -30, 0, 0), (1.5, 0, 0, 0))
a.rot("claw_r", (0, 0, 0, 0), (0.2, -28, 0, 0), (1.3, -28, 0, 0), (1.5, 0, 0, 0))
a.rot("shoulder_l", (0, 0, 0, 0), (0.2, 10, 0, 6), (1.3, 10, 0, 6), (1.5, 0, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.25, 0, 0, -8), (1.3, 0, 0, -8), (1.5, 0, 0, 0))

# --- Manipulação Óssea (telecinese, laço) --------------------------------------------------------------------------
a = anim("telekinesis", 2.0, "loop")
a.rot("body", (0, -8, 4, 0), (1.0, -10, 2, 0), (2.0, -8, 4, 0))
a.rot("neck_1", (0, 4, 4, 0), (1.0, 6, 6, 0), (2.0, 4, 4, 0))
a.rot("head", (0, 2, 0, 8), (1.0, 4, 0, 12), (2.0, 2, 0, 8))
a.rot("jaw", (0, -6, 0, 0), (1.0, -12, 0, 0), (2.0, -6, 0, 0))
a.rot("shoulder_l", (0, -62, -6, -18), (0.5, -66, -8, -20), (1.0, -60, -4, -16), (1.5, -66, -8, -20), (2.0, -62, -6, -18))
a.rot("forearm_l", (0, -20, 0, 0), (1.0, -24, 0, 0), (2.0, -20, 0, 0))
a.rot("claw_l", (0, -30, 0, 0), (0.5, -36, 0, 0), (1.0, -26, 0, 0), (1.5, -36, 0, 0), (2.0, -30, 0, 0))
a.rot("shoulder_r", (0, 8, 0, 4), (2.0, 8, 0, 4))
for side in SIDES:
    for i, t1, tb, tc in tentacles(side):
        a.wave(t1, "rotation", 0, 10, 1.0, phase=i * 1.1 + (0 if side == "l" else 0.6))
        a.wave(tb, "rotation", 0, 14, 1.0, phase=i * 1.1 + 0.8 + (0 if side == "l" else 0.6))
        a.wave(tc, "rotation", 2, 12, 2.0, phase=i * 0.9)

# --- Espinhos Ósseos -----------------------------------------------------------------------------------------------
a = anim("bone_spikes", 1.4, "once")
a.pos("root", (0, 0, 0, 0), (0.45, 0, 5, 1), (0.62, 0, -2, -2), (1.0, 0, -2, -2), (1.4, 0, 0, 0))
a.rot("body", (0, 0, 0, 0), (0.45, -30, 0, 0), (0.62, 12, 0, 0), (1.0, 10, 0, 0), (1.4, 0, 0, 0))
a.rot("neck_1", (0, 0, 0, 0), (0.45, 10, 0, 0), (0.62, -14, 0, 0), (1.0, -10, 0, 0), (1.4, 0, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.45, 6, 0, 0), (0.62, -10, 0, 0), (1.4, 0, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.45, -10, 0, 0), (0.62, -34, 0, 0), (1.0, -28, 0, 0), (1.4, 12, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 0, 0, 0), (0.45, -85, 0, -12), (0.62, 12, 0, -4), (1.0, 10, 0, -4), (1.4, 0, 0, 0))
a.pair("forearm_%s", "rotation", (0, 0, 0, 0), (0.45, -30, 0, 0), (0.62, 8, 0, 0), (1.4, 0, 0, 0))
a.pair("claw_%s", "rotation", (0, 0, 0, 0), (0.45, -20, 0, 0), (0.62, 14, 0, 0), (1.4, 0, 0, 0))
a.pair("thigh_%s", "rotation", (0, 0, 0, 0), (0.45, 22, 0, 0), (0.62, -10, 0, 0), (1.4, 0, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.45, 0, 0, 20), (0.62, 0, 0, -10), (1.4, 0, 0, 0))
for i in range(1, 5):
    a.rot(f"tail_{i}", (0, 0, 0, 0), (0.45, 8, 0, 0), (0.62, -10, 0, 0), (1.4, 0, 0, 0))

# --- Invocação de Chupacabras --------------------------------------------------------------------------------------
a = anim("summon", 2.0, "once")
a.rot("body", (0, 0, 0, 0), (0.4, 6, 0, 0), (0.8, -14, 0, 0), (1.6, -14, 0, 0), (2.0, 0, 0, 0))
a.pos("body", (0, 0, 0, 0), (0.4, 0, -2, 2), (0.8, 0, 2, -1), (1.6, 0, 2, -1), (2.0, 0, 0, 0))
a.rot("neck_1", (0, 0, 0, 0), (0.4, 14, 0, 0), (0.8, -28, 0, 0), (1.2, -30, 4, 0), (1.6, -28, -4, 0), (2.0, 0, 0, 0))
a.rot("neck_2", (0, 0, 0, 0), (0.8, -14, 0, 0), (1.6, -14, 0, 0), (2.0, 0, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.4, 10, 0, 0), (0.8, -22, 0, 0), (1.6, -22, 0, 0), (2.0, 0, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.4, 18, 0, 0), (0.8, -38, 0, 0), (1.6, -36, 0, 0), (2.0, 12, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 0, 0, 0), (0.8, -10, 0, -16), (1.6, -10, 0, -16), (2.0, 0, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.4, 0, 0, -10), (0.8, 0, 0, 34), (1.6, 0, 0, 30), (2.0, 0, 0, 0))
for side in SIDES:
    for i, t1, tb, tc in tentacles(side):
        sign = 1 if side == "l" else -1
        a.rot(tb, (0, 0, 0, 0), (0.8, -16, 0, 6 * sign), (1.0, -10, 0, 12 * sign), (1.2, -18, 0, 4 * sign), (1.4, -10, 0, 12 * sign), (1.6, -16, 0, 6 * sign), (2.0, 0, 0, 0))
for i in range(1, 5):
    a.rot(f"tail_{i}", (0, 0, 0, 0), (0.8, -6, 8, 0), (1.2, -6, -8, 0), (1.6, -6, 8, 0), (2.0, 0, 0, 0))

# --- Transfiguração Hematófaga (o toque) ---------------------------------------------------------------------------
a = anim("transfigure", 1.0, "once")
a.rot("body", (0, 0, 0, 0), (0.35, 8, -4, 0), (0.7, 8, -4, 0), (1.0, 0, 0, 0))
a.pos("body", (0, 0, 0, 0), (0.35, 0, -2, -4), (0.7, 0, -2, -4), (1.0, 0, 0, 0))
a.rot("neck_1", (0, 0, 0, 0), (0.35, 12, -6, 0), (0.7, 12, -6, 0), (1.0, 0, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.35, 10, 0, 0), (1.0, 0, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.35, -12, 0, 0), (0.7, -14, 0, 0), (1.0, 12, 0, 0))
a.rot("shoulder_r", (0, 0, 0, 0), (0.35, -42, 6, 10), (0.55, -36, 6, 8), (0.7, -40, 6, 10), (1.0, 0, 0, 0))
a.rot("forearm_r", (0, 0, 0, 0), (0.35, -22, 0, 0), (1.0, 0, 0, 0))
a.rot("claw_r", (0, 0, 0, 0), (0.35, 16, 0, 0), (0.5, 26, 0, 0), (0.7, 10, 0, 0), (1.0, 0, 0, 0))

# --- Defesa Perfeita: derrete numa poça e se refaz -----------------------------------------------------------------
a = anim("puddle", 0.6, "hold")
a.scale("root", (0, 1, 1, 1), (0.25, 1.15, 0.55, 1.1), (0.6, 1.5, 0.04, 1.35))
a.rot("body", (0, 0, 0, 0), (0.3, 10, 0, 0), (0.6, 0, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.3, 0, 0, -30), (0.6, 0, 0, -40))
a.rot("neck_1", (0, 0, 0, 0), (0.3, 24, 0, 0), (0.6, 30, 0, 0))

a = anim("reform", 0.6, "once")
a.scale("root", (0, 1.5, 0.04, 1.35), (0.35, 1.1, 0.7, 1.05), (0.6, 1, 1, 1))
a.rot("neck_1", (0, 30, 0, 0), (0.4, -8, 0, 0), (0.6, 0, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.35, -24, 0, 0), (0.6, 12, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, -40), (0.35, 0, 0, 16), (0.6, 0, 0, 0))

# --- Amálgama Bizarro ----------------------------------------------------------------------------------------------
a = anim("amalgam", 2.0, "hold")
a.rot("body", (0, 0, 0, 0), (0.4, 6, 0, 0), (2.0, 6, 0, 0))
a.pos("body", (0, 0, 0, 0), (0.4, 0, -1, -2), (2.0, 0, -1, -2))
a.rot("neck_1", (0, 0, 0, 0), (0.4, 14, 0, 0), (2.0, 14, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.4, -20, 0, 0), (1.2, -26, 0, 0), (2.0, -20, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 0, 0, 0), (0.4, -48, 0, 14), (0.8, -40, 0, 18), (1.2, -50, 0, 12), (1.6, -40, 0, 18), (2.0, -48, 0, 14))
a.pair("forearm_%s", "rotation", (0, 0, 0, 0), (0.4, -18, 0, 0), (1.2, -10, 0, 0), (2.0, -18, 0, 0))
a.pair("claw_%s", "rotation", (0, 0, 0, 0), (0.4, -24, 0, 0), (0.8, 6, 0, 0), (1.2, -24, 0, 0), (1.6, 6, 0, 0), (2.0, -24, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.4, 0, 0, 10), (2.0, 0, 0, 10))
for side in SIDES:
    for i, t1, tb, tc in tentacles(side):
        a.rot(t1, (0, 0, 0, 0), (0.4, -34, 0, 0), (2.0, -34, 0, 0))
        a.wave(tb, "rotation", 0, 10, 0.5, phase=i, base=(-20, 0, 0))
        a.wave(tc, "rotation", 0, 14, 0.5, phase=i + 1, base=(-18, 0, 0))

# --- Ato Final: Forma Ideal (o selo) -------------------------------------------------------------------------------
a = anim("domain_seal", 2.0, "hold")
a.pos("root", (0, 0, 0, 0), (0.6, 0, 7, 4), (2.0, 0, 7, 4))
a.rot("body", (0, 0, 0, 0), (0.6, -50, 0, 0), (2.0, -52, 0, 0))
a.rot("neck_1", (0, 0, 0, 0), (0.6, 30, 0, 0), (2.0, 32, 0, 0))
a.rot("neck_2", (0, 0, 0, 0), (0.6, 12, 0, 0), (2.0, 12, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.6, 10, 0, 0), (2.0, 12, 0, 0))
a.rot("jaw", (0, 12, 0, 0), (0.6, -6, 0, 0), (1.0, -30, 0, 0), (2.0, -30, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 0, 0, 0), (0.6, -40, 0, 38), (1.0, -44, 0, 46), (2.0, -44, 0, 46))
a.pair("forearm_%s", "rotation", (0, 0, 0, 0), (0.6, -40, 0, 0), (1.0, -48, 0, 0), (2.0, -48, 0, 0))
a.pair("claw_%s", "rotation", (0, 0, 0, 0), (0.6, -40, 0, 0), (1.0, -55, 0, 0), (2.0, -55, 0, 0))
a.pair("thigh_%s", "rotation", (0, 0, 0, 0), (0.6, 42, 0, 4), (2.0, 44, 0, 4))
a.pair("shin_%s", "rotation", (0, 0, 0, 0), (0.6, -16, 0, 0), (2.0, -16, 0, 0))
a.pair("paw_%s", "rotation", (0, 0, 0, 0), (0.6, 22, 0, 0), (2.0, 22, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.6, 0, 0, 30), (1.0, 0, 0, 52), (2.0, 0, 0, 52))
for side in SIDES:
    sign = 1 if side == "l" else -1
    for i, t1, tb, tc in tentacles(side):
        a.rot(t1, (0, 0, 0, 0), (1.0, (i - 3) * 14, 0, 6 * sign), (2.0, (i - 3) * 14, 0, 6 * sign))
        a.rot(tb, (0, 0, 0, 0), (1.0, -8, 0, 10 * sign), (2.0, -8, 0, 10 * sign))
for i in range(1, 5):
    a.rot(f"tail_{i}", (0, 0, 0, 0), (0.6, 16 if i == 1 else 4, 0, 0), (2.0, 16 if i == 1 else 4, 0, 0))

# --- Voo: os tentáculos das costas viram asas ----------------------------------------------------------------------
a = anim("fly", 1.0, "loop")
a.wave("root", "position", 1, 2.2, 1.0, phase=math.pi)
a.rot("body", (0, -4, 0, 0), (0.5, -2, 0, 0), (1.0, -4, 0, 0))
a.rot("neck_1", (0, -8, 0, 0), (1.0, -8, 0, 0))
a.rot("head", (0, 10, 0, 0), (1.0, 10, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 40, 0, -6), (0.5, 46, 0, -6), (1.0, 40, 0, -6))
a.pair("forearm_%s", "rotation", (0, -50, 0, 0), (1.0, -50, 0, 0))
a.pair("claw_%s", "rotation", (0, 30, 0, 0), (1.0, 30, 0, 0))
a.pair("thigh_%s", "rotation", (0, 48, 0, 0), (0.5, 52, 0, 0), (1.0, 48, 0, 0))
a.pair("shin_%s", "rotation", (0, 30, 0, 0), (1.0, 30, 0, 0))
a.pair("paw_%s", "rotation", (0, 40, 0, 0), (1.0, 40, 0, 0))
# the wingbeat: the whole fan of tentacles raised high, then swept down below the body
# (they already lean ~40 degrees outward and reach back: a yaw first swings them out to the side, then the roll beats)
a.pair("tentacles_%s", "rotation", (0, 0, 50, 22), (0.3, 0, 50, -6), (0.65, 0, 50, 52), (1.0, 0, 50, 22))
for side in SIDES:
    sign = 1 if side == "l" else -1
    for i, t1, tb, tc in tentacles(side):
        fan = (i - 3) * 16           # spread front-to-back like the fingers of a bat wing
        a.rot(t1, (0, fan, 0, 10 * sign), (1.0, fan, 0, 10 * sign))
        a.rot(tb, (0, 0, 0, 14 * sign), (0.3, 0, 0, -4 * sign), (0.65, 0, 0, 26 * sign), (1.0, 0, 0, 14 * sign))
        a.rot(tc, (0, 0, 0, 10 * sign), (0.35, 0, 0, -6 * sign), (0.7, 0, 0, 22 * sign), (1.0, 0, 0, 10 * sign))
for i in range(1, 5):
    a.wave(f"tail_{i}", "rotation", 1, 6, 1.0, phase=i * 0.7, base=(-6 if i == 1 else 0, 0, 0))

# --- Morte ---------------------------------------------------------------------------------------------------------
a = anim("death", 3.0, "hold")
a.rot("body", (0, 0, 0, 0), (0.3, -8, 0, 6), (1.4, 8, 0, -4), (3.0, 10, 0, -6))
a.rot("neck_1", (0, 0, 0, 0), (0.3, -24, 6, 0), (1.4, 26, 0, 0), (3.0, 34, 0, 0))
a.rot("head", (0, 0, 0, 0), (0.3, -10, 0, 0), (1.4, 18, 0, 8), (3.0, 24, 0, 12))
a.rot("jaw", (0, 12, 0, 0), (0.3, -40, 0, 0), (1.4, -24, 0, 0), (3.0, -30, 0, 0))
a.pair("shoulder_%s", "rotation", (0, 0, 0, 0), (0.4, -30, 0, -20), (1.4, 30, 0, -24), (3.0, 40, 0, -30))
a.pair("forearm_%s", "rotation", (0, 0, 0, 0), (1.4, -20, 0, 0), (3.0, -26, 0, 0))
a.pair("thigh_%s", "rotation", (0, 0, 0, 0), (0.6, 6, 0, 0), (1.4, -20, 0, 10), (3.0, -28, 0, 14))
a.pair("shin_%s", "rotation", (0, 0, 0, 0), (1.4, 24, 0, 0), (3.0, 30, 0, 0))
a.pair("tentacles_%s", "rotation", (0, 0, 0, 0), (0.3, 0, 0, 24), (1.4, 0, 0, -26), (3.0, 0, 0, -34))
for side in SIDES:
    for i, t1, tb, tc in tentacles(side):
        a.rot(t1, (0, 0, 0, 0), (1.4, 22 + i * 4, 0, 0), (3.0, 30 + i * 4, 0, 0))
        a.rot(tb, (0, 0, 0, 0), (0.4, -14, 0, 0), (1.4, 24, 0, 0), (3.0, 32, 0, 0))
        a.rot(tc, (0, 0, 0, 0), (1.4, 20, 0, 0), (3.0, 26, 0, 0))
for i in range(1, 5):
    a.rot(f"tail_{i}", (0, 0, 0, 0), (0.5, 4, 10, 0), (1.4, 6, -6, 0), (3.0, 8, 0, 0))


def build(model):
    groups = {g["name"]: g["uuid"] for g in model["groups"]}
    names = {PREFIX + a.name for a in ANIMS}
    model["animations"] = [x for x in model["animations"] if x["name"] not in names]
    for a in ANIMS:
        animators = {}
        for bone, channels in a.channels.items():
            if bone not in groups: raise SystemExit(f"{a.name}: unknown bone {bone}")
            frames = []
            for channel, keys in channels.items():
                seen = {}
                for t, x, y, z in keys: seen[round(t, 4)] = (x, y, z)   # a later key at the same time wins
                for t in sorted(seen):
                    x, y, z = seen[t]
                    frames.append({"channel": channel, "data_points": [{"x": str(round(x, 3)), "y": str(round(y, 3)), "z": str(round(z, 3))}],
                                   "uuid": str(uuid.uuid4()), "time": t, "color": -1, "interpolation": "catmullrom"})
            animators[groups[bone]] = {"name": bone, "type": "bone", "rotation_global": False, "quaternion_interpolation": False, "keyframes": frames}
        model["animations"].append({"uuid": str(uuid.uuid4()), "name": PREFIX + a.name, "loop": a.loop, "override": False, "length": a.length,
                                    "snapping": 100, "selected": False, "group_name": "", "scope": 0, "anim_time_update": "", "blend_weight": "",
                                    "start_delay": "", "loop_delay": "", "animators": animators})


if __name__ == "__main__":
    model = json.load(open(MODEL, encoding="utf-8"))
    build(model)
    with open(MODEL, "w", encoding="utf-8") as f: json.dump(model, f, ensure_ascii=False)
    print(len(model["animations"]), "animações:", ", ".join(x["name"].split(".")[-1] for x in model["animations"]))
