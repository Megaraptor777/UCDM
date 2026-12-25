"""
Leva o Lushfiend do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  lushfiend.bbmodel  ->  assets/ucdm/bbmodel/lushfiend.json  e  lushfiend.png

Saem daqui também:
- lushfiend_gem.png, a gema do peito; lushfiend_plates.png, a luz que sobe pelas placas (as duas brilham no escuro);
- lushfiend_throat.png, a luz do Coração de Esmeralda no céu da boca, na língua e no queixo;
- lushfiend_burnt.png, a pele com o musgo queimado;
- `attack_claw_m`, `attack_tail_m` e `attack_stomp_m`, os golpes espelhados;
- assets/ucdm/bbmodel/lushfiend_paths.json (entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão a boca, a gema,
  as garras, os pés, a ponta da cauda e as caixas de dano a cada tick de cada animação, e quantos blocos ele anda em cada volta de `walk` e `run`.

Rode com:  python Recursos/lushfiend/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA

ESCALA = 1.44 / 16        # LushfiendEntity.SCALE: 8 blocos do chão à ponta das placas
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"olho": ("cabeca", (0, 74, -35)), "boca": ("cabeca", (0, 72, -35)), "cabeca": ("cabeca", (0, 74, -26)), "flor": ("flor", (0, 74.6, -20)), "gema": ("gema", (0, 53.8, -14)), "peito": ("torax", (0, 56, -2)), "dorso": ("torax", (0, 72, 12)), "bacia": ("bacia", (0, 36, 2)),
          "garra_e": ("dedo2b_e", (-21.7, 26.1, -20)), "garra_d": ("dedo2b_d", (21.7, 26.1, -20)), "mao_e": ("mao_e", (-22.6, 33.8, -14.1)), "mao_d": ("mao_d", (22.6, 33.8, -14.1)), "pe_d": ("artelhos_d", (14, 0, -6)), "pe_e": ("artelhos_e", (-14, 0, -6)),
          "cauda_1": ("cauda2", (0, 22.9, 12.3)), "cauda_2": ("cauda4", (0, 10.8, 31)), "cauda_3": ("cauda6", (0, 11.2, 49)), "ponta": ("ponta", (0, 18, 66))}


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
    for n in ("attack_claw", "attack_tail", "attack_stomp"): animations[n + "_m"] = espelhada(animations[n])
    e = Esqueleto(bones); out = {}
    for nome, a in animations.items():
        d = dict(loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), pontos={k: [] for k in PONTOS})
        for tick in range(round(a["length"] * 20) + 1):
            pose = e.pose(a, tick / 20)
            for k, (o, c) in PONTOS.items(): d["pontos"][k] += blocos(e.ponto(pose, o, c))
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "lushfiend_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    print({k: v["passada"] for k, v in out.items() if v["passada"]}, "idle:", {k: v[:3] for k, v in out["idle"]["pontos"].items()})


def peles():
    base = np.array(Image.open(os.path.join(AQUI, "lushfiend.png")).convert("RGBA")); c = base[..., :3].astype(float); U = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8")); l = c @ (.299, .587, .114)
    def salva(nome, T): Image.fromarray(T.astype(np.uint8)).save(os.path.join(AQUI, f"lushfiend_{nome}.png"))
    def area(cubo, f): u = U[cubo][f]; return slice(min(u[1], u[3]), max(u[1], u[3])), slice(min(u[0], u[2]), max(u[0], u[2]))
    gema = np.zeros_like(base)
    for n in ("gema1", "gema2"):
        for f in U[n]: s = area(n, f); k = (l[s] / max(1, l[s].max()))[..., None]; gema[s] = np.concatenate([np.clip(np.array([70, 235, 50]) * k + 90 * k ** 4, 0, 255), np.full_like(k, 255)], -1)
    salva("gem", gema)
    placas = np.zeros_like(base)
    for n in U:
        if not n.startswith(("placa", "lado", "serra")): continue
        for f in U[n]:
            s = area(n, f); h, w = l[s].shape; y = np.mgrid[0:h, 0:w][0]; k = np.ones((h, w)) if f == "up" else np.zeros((h, w)) if f == "down" else np.clip(1 - y / max(3, h * .72), 0, 1) ** 1.3
            k = np.round(k * 4) / 4 * (.72 + .28 * l[s] / max(1, l[s].max())); placas[s] = np.stack([k * 95, k * 255, k * 70, np.where(k > 0, 255, 0)], -1)
    salva("plates", placas)
    # o musgo queimado: preto e cinza, com alguma brasa onde ele era mais claro
    verde = (base[..., 3] > 0) & (c[..., 1] > 1.12 * c[..., 0]) & (c[..., 1] > 1.35 * c[..., 2]); q = base.copy(); cinza = np.array([(30, 25, 22), (42, 33, 27), (56, 43, 33), (74, 54, 38)]); n = np.clip(((l - 35) / 22).astype(int), 0, 3); q[..., :3][verde] = cinza[n][verde]
    for g in ("gema1", "gema2"):
        for f in U[g]: q[area(g, f)] = base[area(g, f)]
    B = np.zeros_like(base)
    for n, fs in (("ceu", ("down", "north")), ("lingua", ("up", "north")), ("queixo", ("up",)), ("cara", ("down",))):
        for f in fs: s = area(n, f); h, w = l[s].shape; y, x = np.mgrid[0:h, 0:w]; k = 1 - np.abs(x - (w - 1) / 2) / w; B[s] = np.stack([k * 84, k * 255, k * 64, 0 * k + 255], -1)
    salva("throat", B)
    salva("burnt", q); print("texels de musgo:", int(verde.sum()))


if __name__ == "__main__": export(os.path.join(AQUI, "lushfiend.bbmodel"), "lushfiend", AQUI, edita, -1); peles()
