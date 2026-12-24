"""
Leva o Royal Saurophaganax do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  saurophaganax.bbmodel  ->  assets/ucdm/bbmodel/saurophaganax.json  e  saurophaganax.png

Saem daqui também:
- saurophaganax_glow.png: os olhos verdes, que brilham no escuro;
- saurophaganax_gold.png: o ouro da crista e das barras do manto, que se acende quando ele usa o fogo;
- `attack_claw_m`, `attack_tail_m` e `attack_stomp_m`, os golpes espelhados;
- assets/ucdm/bbmodel/saurophaganax_paths.json (lido por entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés,
  onde estão a boca, a crista, a mão, o pé, a ponta da cauda e as partes do corpo a cada tick de cada animação, para o fogo sair mesmo
  da boca e as caixas de acerto acompanharem o modelo; e quantos blocos ele anda em cada volta de `walk`, `run` e `sprint`.

Rode com:  python Recursos/saurophaganax/exportar_modelo.py [confere]
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__)); RAIZ = os.path.join(AQUI, "..", "..")
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA
from pintura import familia

ESCALA = 2.39 / 16        # SaurophaganaxEntity.SCALE
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"boca": ("cabeca", (0, 34.5, -43)), "crista": ("cabeca", (0, 44, -41)), "ponta": ("cauda4", (0, 16.3, 61.5)), "mao_d": ("dedos_d", (7.2, 12, -23)), "pe_d": ("artelhos_d", (9, 1, -4))}
# partes: as mesmas, com a altura da caixa em blocos (ela é posta pela base)
PARTES = {"cabeca": ("cabeca", (0, 37, -38), 2.1), "pescoco": ("pescoco_2", (0, 37, -24.5), 2.2), "peito": ("torax", (0, 30, -12.5), 2.7), "cauda_1": ("cauda1", (0, 28.2, 20), 1.8), "cauda_2": ("cauda2", (0, 27.2, 33), 1.5), "cauda_3": ("cauda3", (0, 24.8, 44), 1.3), "cauda_4": ("cauda4", (0, 20.2, 56), 1.1)}


def lado(nome): return nome[:-2] + {"_e": "_d", "_d": "_e"}.get(nome[-2:], nome[-2:])
def espelhada(a):
    return dict(length=a["length"], loop=a["loop"], bones={lado(o): {c: [[t, x, -y, -z, i] if c == "rotation" else [t, -x, y, z, i] if c == "position" else [t, x, y, z, i] for t, x, y, z, i in ks]
                for c, ks in cs.items()} for o, cs in a["bones"].items()})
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


def blocos(p): return [round(-p[0] * ESCALA, 3), round((24 - p[1]) * ESCALA, 3), round(-p[2] * ESCALA, 3)]


def tabelas(bones, animations):
    e = Esqueleto(bones); out = {}
    for nome, a in animations.items():
        n = round(a["length"] * 20); d = dict(loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), pontos={k: [] for k in (*PONTOS, *PARTES)}); q = d["pontos"]
        for tick in range(n + 1):
            pose = e.pose(a, tick / 20)
            for k, (o, c) in PONTOS.items(): q[k] += blocos(e.ponto(pose, o, c))
            for k, (osso, c, alt) in PARTES.items(): x, y, z = blocos(e.ponto(pose, osso, c)); q[k] += [x, round(max(0, y - alt / 2), 3), z]
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "saurophaganax_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    print({k: v["passada"] for k, v in out.items() if v["passada"]})


def confere(bones, animations):
    """O ponto mais baixo de cada animação, em unidades (0 = chão), e em que osso ele está."""
    e = Esqueleto(bones)
    for nome, a in animations.items():
        pior = {}
        for t in np.arange(0, a["length"] + .01, .05):
            pose = e.pose(a, t)
            for b, (m, v) in zip(bones, pose):
                q = np.array(b["quads"]).reshape(-1, 23)
                if len(q): y = round(24 - float((m[1] @ q[:, :20].reshape(-1, 5)[:, :3].T + v[1]).max()), 1); pior[b["name"]] = min(pior.get(b["name"], (99, 0)), (y, round(float(t), 2)))
        print(f"{nome:12}", {k: v for k, v in sorted(pior.items(), key=lambda x: x[1])[:5] if v[0] < -.35} or f"chão em {min(v[0] for v in pior.values())}")


def edita(bones, animations):
    for n in ("attack_claw", "attack_tail", "attack_stomp"): animations[n + "_m"] = espelhada(animations[n])
    tabelas(bones, animations)
    if "confere" in sys.argv: confere(bones, animations)


def peles():
    pele = np.array(Image.open(os.path.join(AQUI, "saurophaganax.png")).convert("RGBA")); c = pele[..., :3].astype(int); vivo = pele[..., 3] > 0
    olho = vivo & (c[..., 1] > 1.4 * c[..., 0]) & (c[..., 1] > 90) & (c[..., 1] > 1.4 * c[..., 2]); ouro = vivo & (familia(c.astype(float)) == 2) & (c[..., 0] > 110); print("texels do olho:", int(olho.sum()), " do ouro:", int(ouro.sum()))
    for nome, m in (("glow", olho), ("gold", ouro)): Image.fromarray(np.where(m[..., None], pele, 0).astype(np.uint8)).save(os.path.join(AQUI, f"saurophaganax_{nome}.png"))


if __name__ == "__main__":
    export(os.path.join(AQUI, "saurophaganax.bbmodel"), "saurophaganax", AQUI, edita, -1); peles()
