"""
Leva o Dryoskel do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  dryoskel.bbmodel  ->  assets/ucdm/bbmodel/dryoskel.json  e  dryoskel.png

Saem daqui também:
- dryoskel_glow.png (os olhos do capuz e os dos quatro ocos) e dryoskel_heart.png (o coração e o fio da foice), que brilham no escuro;
- assets/ucdm/bbmodel/dryoskel_paths.json (entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão as palmas, as garras,
  a boca, o coração, os quatro olhos, o oco das costas e as pontas da foice a cada tick de cada animação, e quantos blocos ele anda em cada volta
  de `walk` e `run`.

Rode com:  python Recursos/dryoskel/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA
from modelo import PAL, cubos, ossos, pt, rot
from pintura import ACESO

ESCALA = 1.21 / 16        # DryoskelEntity.SCALE: 8 blocos do chão à ponta dos galhos
ESP = np.array([-1.0, 1, 1]); PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; CUBO = {c["nome"]: c for c in cubos}
def fim(n): c = CUBO[n]; return c["c"] + rot(*c["rot"]) @ (0, -c["tam"][1] / 2, 0)
def ponta(n): c = CUBO[n]; return c["c"] + rot(*c["rot"]) @ (0, c["tam"][1] / 2, 0)
PALMA = PAL.p(2.4, -2, 0)
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"palma_e": ("mao_e", PALMA), "palma_d": ("mao_d", PALMA * ESP), "garra_e": ("dedo2c_e", fim("dedo2c_e")), "garra_d": ("dedo2c_d", fim("dedo2c_d")), "boca": ("cabeca", pt(0, 234, 386)), "cabeca": ("cabeca", pt(0, 200, 410)), "galhada": ("cabeca", pt(0, 90, 430)), "coracao": ("coracao", pt(0, 314, 462)),
          **{o: (o, PIVO[o]) for o in ("olho_pe", "olho_pd", "olho_oe", "olho_od")}, "oco": ("peito", pt(0, 330, 588)), "peito": ("peito", pt(0, 300, 520)), "foice_a": ("fio_a", ponta("lamina04")), "foice_b": ("fio_b", ponta("lamina14")), "pe_e": ("pe_e", pt(63, 688, 510)), "pe_d": ("pe_d", pt(-63, 688, 510))}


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


def edita(bones, animations):
    e = Esqueleto(bones); out = {}
    for nome, a in animations.items():
        d = dict(loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), pontos={k: [] for k in PONTOS})
        for tick in range(round(a["length"] * 20) + 1):
            pose = e.pose(a, tick / 20)
            for k, (o, c) in PONTOS.items(): d["pontos"][k] += blocos(e.ponto(pose, o, c))
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "dryoskel_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    em = lambda n, k, t: out[n]["pontos"][k][3 * t:3 * t + 3]
    print({k: v["passada"] for k, v in out.items() if v["passada"]}, "idle:", {k: v[:3] for k, v in out["idle"]["pontos"].items()})
    print("garra", em("attack_claw", "garra_d", 11), "mãos", em("attack_slam", "garra_d", 16), "costas", em("attack_back", "garra_d", 12), "cipó", em("skill_vines", "garra_d", 14), "jato", em("skill_jet", "palma_d", 30), "foice", [em("skill_scythe", k, t) for t in (26, 28, 29, 30, 31, 33, 46, 50, 53) for k in ("foice_a", "foice_b")], "sopro", em("skill_spores", "boca", 25), "árvore", em("tree", "olho_oe", 0), "abraço", em("tree_pull", "palma_d", 12), "ombro", em("tree_pull", "palma_d", 32), em("tree_pull", "palma_e", 32))


def peles():
    base = np.array(Image.open(os.path.join(AQUI, "dryoskel.png")).convert("RGBA")); U = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8"))
    def area(cubo, f): u = U[cubo][f]; return slice(min(u[1], u[3]), max(u[1], u[3])), slice(min(u[0], u[2]), max(u[0], u[2]))
    def salva(nome, T): Image.fromarray(T.astype(np.uint8)).save(os.path.join(AQUI, f"dryoskel_{nome}.png")); print(nome, int((T[..., 3] > 0).sum()))
    G, H = np.zeros_like(base), np.zeros_like(base)
    for n in ("capuz", "olho_pe", "olho_pd", "olho_oe", "olho_od"): s = area(n, "north"); m = np.any([(base[s][..., :3] == a).all(-1) for a in ACESO], 0); G[s][m] = base[s][m]
    for n in U:
        for f in U[n]:
            s = area(n, f)
            if n.startswith("coracao"): H[s] = base[s]
            if n.startswith("lamina"): m = base[s][..., 1] > 190; H[s][m] = base[s][m]
    salva("glow", G); salva("heart", H)


if __name__ == "__main__": export(os.path.join(AQUI, "dryoskel.bbmodel"), "dryoskel", AQUI, edita, -1); peles()
