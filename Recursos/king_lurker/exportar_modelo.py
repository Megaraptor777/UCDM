"""
Leva o King Lurker do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  king_lurker.bbmodel  ->  assets/ucdm/bbmodel/king_lurker.json  e  king_lurker.png

Saem daqui também:
- king_lurker_glow.png (olhos e rubis), king_lurker_sail.png (a luz que sobe pela vela na Explosão Monstruosa) e king_lurker_throat.png
  (o Raio Gama na garganta), que brilham no escuro;
- `attack_claw_m`, `attack_trample_m` e `attack_sweep_m`, os golpes espelhados;
- assets/ucdm/bbmodel/king_lurker_paths.json (entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão a boca, a coroa,
  as garras, os pés, o ferrão e as caixas de dano a cada tick de cada animação, e quantos blocos ele anda em cada volta de `walk`, `run` e `climb`.

Rode com:  python Recursos/king_lurker/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA

ESCALA = 2.27 / 16        # KingLurkerEntity.SCALE: 9 blocos do chão à ponta da galhada
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"boca": ("cabeca", (0, 47.9, -57)), "garganta": ("cabeca", (0, 46.8, -48.9)), "olho_e": ("cabeca", (-4, 51.8, -47)), "olho_d": ("cabeca", (4, 51.8, -47)), "cabeca": ("cabeca", (0, 50, -48)), "coroa": ("coroa", (0, 57, -42)), "galhada": ("cabeca", (0, 60, -33)),
          "pescoco": ("pescoco_2", (0, 41, -30)), "peito": ("peito", (0, 28, -23)), "vela": ("vela4", (0, 44, -5)),
          "mao_e": ("mao_e", (-7.9, 20.2, -31.4)), "mao_d": ("mao_d", (7.9, 20.2, -31.4)), "garra_e": ("dedo2b_e", (-7.9, 11.5, -32.5)), "garra_d": ("dedo2b_d", (7.9, 11.5, -32.5)), "pe1_e": ("pe1_e", (-26, 0, -6.9)), "pe1_d": ("pe1_d", (26, 0, -6.9)),
          "abdome_1": ("abdome2", (0, 24.2, 22.7)), "abdome_2": ("abdome4", (0, 23.3, 38)), "ferrao": ("ferrao2", (0, 15.2, 54.2))}


def valor(ks, t): ts = [k[0] for k in ks]; return [float(np.interp(t, ts, [k[c] for k in ks])) for c in (1, 2, 3)]
class Esqueleto:
    def __init__(self, bones):
        self.b = bones; self.i = {b["name"]: n for n, b in enumerate(bones)}; self.abs = []
        for b in bones: self.abs.append(np.array(b["pivot"]) + (self.abs[b["parent"]] if b["parent"] >= 0 else 0))
    def pose(self, anim, t):
        out = []
        for b in self.b:
            c = anim["bones"].get(b["name"], {}); r = valor(c["rotation"], t) if "rotation" in c else [0, 0, 0]; p = valor(c["position"], t) if "position" in c else [0, 0, 0]
            m = np.array(rotation_matrix([math.degrees(b["rot"][k]) + r[k] for k in range(3)])); v = np.array(b["pivot"]) + p
            if b["parent"] >= 0: M, V = out[b["parent"]]; m, v = M @ m, V + M @ v
            out.append((m, v))
        return out
    def ponto(self, pose, osso, p): n = self.i[osso]; m, v = pose[n]; return m @ (np.array(mc(p)) - self.abs[n]) + v
def blocos(p): return [round(float(v), 3) for v in (-p[0] * ESCALA, (24 - p[1]) * ESCALA, -p[2] * ESCALA)]


def lado(nome): return nome[:-2] + {"_e": "_d", "_d": "_e"}.get(nome[-2:], nome[-2:])
def espelhada(a):
    return dict(length=a["length"], loop=a["loop"], bones={lado(o): {c: [[t, x, -y, -z, i] if c == "rotation" else [t, -x, y, z, i] if c == "position" else [t, x, y, z, i] for t, x, y, z, i in ks] for c, ks in cs.items()} for o, cs in a["bones"].items()})


def edita(bones, animations):
    for n in ("attack_claw", "attack_trample", "attack_sweep"): animations[n + "_m"] = espelhada(animations[n])
    e = Esqueleto(bones); out = {}
    for nome, a in animations.items():
        d = dict(loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), pontos={k: [] for k in PONTOS})
        for tick in range(round(a["length"] * 20) + 1):
            pose = e.pose(a, tick / 20)
            for k, (o, c) in PONTOS.items(): d["pontos"][k] += blocos(e.ponto(pose, o, c))
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "king_lurker_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    em = lambda n, k, t: out[n]["pontos"][k][3 * t:3 * t + 3]
    print({k: v["passada"] for k, v in out.items() if v["passada"]}, "idle:", {k: v[:3] for k, v in out["idle"]["pontos"].items()})
    print("mordida", em("attack_bite", "boca", 10), "garras", em("attack_claw", "garra_d", 9), em("attack_claw", "garra_e", 16), "galhada", [em("attack_antler", "galhada", t) for t in (11, 13, 14, 15)], "pes", em("attack_trample", "pe1_d", 10), em("attack_trample", "pe1_e", 16), "varrida", [em("attack_sweep", "ferrao", t) for t in range(10, 20)], "acido", em("skill_sting", "ferrao", 20), "gama", em("skill_gamma", "boca", 30), "ovo", em("skill_eggs", "ferrao", 14))


def peles():
    base = np.array(Image.open(os.path.join(AQUI, "king_lurker.png")).convert("RGBA")); c = base[..., :3].astype(float); U = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8")); l = c @ (.299, .587, .114)
    def salva(nome, T): Image.fromarray(T.astype(np.uint8)).save(os.path.join(AQUI, f"king_lurker_{nome}.png"))
    def area(cubo, f): u = U[cubo][f]; return slice(min(u[1], u[3]), max(u[1], u[3])), slice(min(u[0], u[2]), max(u[0], u[2]))
    vermelho = (c[..., 0] > 170) & (c[..., 1] < 110) & (c[..., 2] < 110); G = np.zeros_like(base)
    for n in U:
        if n == "cranio" or n.startswith("coroa"):
            for f in U[n]: s = area(n, f); m = vermelho[s]; G[s][m] = base[s][m]
    salva("glow", G); print("texels que brilham:", int((G[..., 3] > 0).sum()))
    V = np.zeros_like(base)
    for n in U:
        if n.startswith("vela"):
            for f in ("west", "east"): s = area(n, f); m = base[s][..., 3] > 0; k = np.clip((l[s] - 45) / 40, 0, 1)[..., None]; V[s] = np.concatenate([(np.array([255, 96, 14]) * (1 - k) + np.array([255, 206, 92]) * k) * m[..., None], np.where(m, 255, 0)[..., None]], -1)       # os raios escuros viram brasa e a membrana, ouro
    salva("sail", V)
    B = np.zeros_like(base)
    for n, fs in (("ceu", ("down", "north")), ("lingua", ("up", "north")), ("queixo", ("up",)), ("focinho", ("down",))):
        for f in fs: s = area(n, f); h, w = l[s].shape; y, x = np.mgrid[0:h, 0:w]; k = 1 - np.abs(x - (w - 1) / 2) / w; B[s] = np.stack([k * 176, k * 92, k * 255, 0 * k + 255], -1)
    salva("throat", B)


if __name__ == "__main__": export(os.path.join(AQUI, "king_lurker.bbmodel"), "king_lurker", AQUI, edita, -1); peles()
