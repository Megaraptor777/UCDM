"""
Leva o Made In Sauron do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  made_in_sauron.bbmodel  ->  assets/ucdm/bbmodel/made_in_sauron.json  e  made_in_sauron.png

Saem daqui também:
- made_in_sauron_glow.png: os olhos verdes, que brilham no escuro;
- made_in_sauron_frost.png: a pele de gelo da câmara criogênica;
- `attack_claw_m` e `attack_tail_m`, os golpes espelhados;
- assets/ucdm/bbmodel/made_in_sauron_paths.json (lido por entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés,
  onde estão a boca, as mãos e as partes do corpo a cada tick de cada animação, para o fogo sair mesmo da boca e as caixas de acerto
  acompanharem o modelo; e quantos blocos ele anda em cada volta de `walk` e `run`.

Rode com:  python Recursos/made_in_sauron/exportar_modelo.py [confere]
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__)); RAIZ = os.path.join(AQUI, "..", "..")
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA

ESCALA = 2.15 / 16        # MadeInSauronEntity.SCALE
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"boca": ("cabeca", (0, 45, -38)), "mira": ("cabeca", (0, 43.2, -48)), "mao_d": ("dedos_d", (7.4, 6, -9.5)), "mao_e": ("dedos_e", (-7.4, 6, -9.5)), "chifres": ("cabeca", (0, 60, -17)), "ponta": ("cauda6", (0, 18.5, 81))}
# partes: as mesmas, com a altura da caixa em blocos (ela é posta pela base)
PARTES = {"cabeca": ("cabeca", (0, 47.5, -30), 2.2), "pescoco": ("pescoco_2", (0, 36.5, -16), 2.9), "cauda_1": ("cauda2", (0, 23, 34), 1.8), "cauda_2": ("cauda4", (0, 24.3, 56), 1.4), "cauda_3": ("cauda6", (0, 21, 75), 1.2)}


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
    with open(os.path.join(ASSETS, "bbmodel", "made_in_sauron_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    print({k: v["passada"] for k, v in out.items() if v["passada"]})


def confere(bones, animations):
    """O ponto mais baixo de cada animação, em unidades (0 = chão), e quanto cada casco escorrega enquanto está no chão."""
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
    for n in ("attack_claw", "attack_tail"): animations[n + "_m"] = espelhada(animations[n])
    tabelas(bones, animations)
    if "confere" in sys.argv: confere(bones, animations)


def peles():
    pele = np.array(Image.open(os.path.join(AQUI, "made_in_sauron.png")).convert("RGBA")); c = pele[..., :3].astype(int); m = (c[..., 1] > 1.4 * c[..., 0]) & (c[..., 1] > 90) & (pele[..., 3] > 0); print("texels que brilham:", int(m.sum()))
    glow = np.where(m[..., None], pele, 0).astype(np.uint8); y, x = np.mgrid[0:pele.shape[0], 0:pele.shape[1]]; gelo = np.where(((x + y) % 8 == 0)[..., None], (196, 232, 255, 225), (96, 176, 236, 200)) * (pele[..., 3:] > 0)
    for nome, im in (("glow", glow), ("frost", gelo.astype(np.uint8))): Image.fromarray(im).save(os.path.join(AQUI, f"made_in_sauron_{nome}.png"))


if __name__ == "__main__":
    export(os.path.join(AQUI, "made_in_sauron.bbmodel"), "made_in_sauron", AQUI, edita, -1); peles()
