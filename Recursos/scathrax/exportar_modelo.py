"""
Leva o Scathrax do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  scathrax.bbmodel  ->  assets/ucdm/bbmodel/scathrax.json  e  scathrax.png

Saem daqui também:
- scathrax_glow.png (os olhos), scathrax_heart.png (o coração e os coágulos, que acendem com as costelas abertas) e scathrax_fury.png (todo o
  sangue do corpo, aceso no Frenesi de Sede), que brilham no escuro;
- `attack_claw_m`, a garra esquerda;
- assets/ucdm/bbmodel/scathrax_paths.json (entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão as palmas, as
  garras, o bico, o coração e o vão da galhada a cada tick de cada animação, e quantos blocos ele anda em cada volta de `walk` e `run`.

Rode com:  python Recursos/scathrax/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA

ESCALA = 1 / 16        # 7,5 blocos do chão à ponta da galhada
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"bico": ("cabeca", (0, 86, -18.7)), "olho_e": ("cabeca", (-4.6, 91.6, -7.6)), "olho_d": ("cabeca", (4.6, 91.6, -7.6)), "cabeca": ("cabeca", (0, 92, -6)), "galhada": ("cabeca", (0, 110, 2)),
          "coracao": ("peito", (0, 72.1, -6)), "peito": ("peito", (0, 70, 0)), "palma_e": ("mao_e", (-21, 37.6, -3.6)), "palma_d": ("mao_d", (21, 37.6, -3.6)), "garra_e": ("dedo2b_e", (-24.4, 22.6, -5.4)), "garra_d": ("dedo2b_d", (24.4, 22.6, -5.4)),
          "asa_e": ("asa2_e", (-21.6, 42, 11.9)), "asa_d": ("asa2_d", (21.6, 42, 11.9)), "pe_e": ("pe_e", (-11, 0, -4)), "pe_d": ("pe_d", (11, 0, -4))}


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
    animations["attack_claw_m"] = espelhada(animations["attack_claw"])
    e = Esqueleto(bones); out = {}
    for nome, a in animations.items():
        d = dict(loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), pontos={k: [] for k in PONTOS})
        for tick in range(round(a["length"] * 20) + 1):
            pose = e.pose(a, tick / 20)
            for k, (o, c) in PONTOS.items(): d["pontos"][k] += blocos(e.ponto(pose, o, c))
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "scathrax_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    em = lambda n, k, t: out[n]["pontos"][k][3 * t:3 * t + 3]
    print({k: v["passada"] for k, v in out.items() if v["passada"]}, "idle:", {k: v[:3] for k, v in out["idle"]["pontos"].items()})
    print("garra", em("attack_claw", "garra_d", 8), "duas", em("attack_claws", "garra_d", 11), "bico", em("attack_peck", "bico", 9), "asa", em("attack_wings", "asa_d", 9), "jato", em("skill_jet", "palma_d", 30), "cortes", em("skill_slash", "garra_d", 8), em("skill_slash", "garra_e", 16), "galhada", em("skill_spears", "galhada", 20), "dreno", em("skill_drain", "palma_d", 40), em("skill_drain", "bico", 40), "coracao", [em(n, "coracao", 20) for n in ("skill_jet", "skill_spears", "skill_tentacles", "stagger")], "rasante", em("skill_glide", "garra_d", 24))


def peles():
    base = np.array(Image.open(os.path.join(AQUI, "scathrax.png")).convert("RGBA")); c = base[..., :3].astype(float); U = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8"))
    def area(cubo, f): u = U[cubo][f]; return slice(min(u[1], u[3]), max(u[1], u[3])), slice(min(u[0], u[2]), max(u[0], u[2]))
    def salva(nome, T): Image.fromarray(T.astype(np.uint8)).save(os.path.join(AQUI, f"scathrax_{nome}.png")); print(nome, int((T[..., 3] > 0).sum()))
    G = np.zeros_like(base)
    for n, f in (("face_e", "west"), ("face_d", "east")): s = area(n, f); m = (c[s] == (255, 92, 74)).all(-1); G[s][m] = base[s][m]
    salva("glow", G)
    sangue = (c[..., 0] > 95) & (c[..., 0] > 2.1 * c[..., 1]) & (base[..., 3] > 0); H = np.zeros_like(base)
    for n in U:
        if n.startswith(("coracao", "coagulo")):
            for f in U[n]: s = area(n, f); m = c[s][..., 0] > 1.7 * c[s][..., 1]; H[s][m] = base[s][m]
    salva("heart", H); F = np.zeros_like(base); F[sangue] = base[sangue]; salva("fury", F)


if __name__ == "__main__": export(os.path.join(AQUI, "scathrax.bbmodel"), "scathrax", AQUI, edita, -1); peles()
