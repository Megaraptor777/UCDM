"""
Leva o Penasyd do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  penasyd.bbmodel  ->  assets/ucdm/bbmodel/penasyd.json  e  penasyd.png

Saem daqui também:
- penasyd_glow.png: os olhos, que brilham no escuro;
- `garra_m`, o golpe de garras espelhado;
- `parada_bracos`, `andar_bracos` e `correr_bracos`: a parte dos braços de cada andadura, à parte, para um golpe tomar os braços sem
  parar as pernas;
- assets/ucdm/bbmodel/penasyd_paths.json (lido por entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde
  estão as quatro palmas, a boca e as partes do corpo a cada tick de cada animação, para feixes, lanças e sopro saírem mesmo das mãos e da boca e as caixas
  de acerto acompanharem o modelo; e quantos blocos ele anda em cada volta de `andar` e `correr`.

Rode com:  python Recursos/penasyd/exportar_modelo.py [confere]
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__)); RAIZ = os.path.join(AQUI, "..", "..")
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import BRACOS, MAO, MAOS, PASSADA
from modelo import M as MEDIDAS

ESCALA = 1.1 / 16        # PenasydEntity.SCALE
# palma: um pouco à frente do centro de cada mão, na ordem de PenasydEntity.armEmitter
PALMAS = {"palma" + k: ("mao" + k, np.array((MEDIDAS["mao" + k[0]] if MAO[k]["s"] < 0 else MEDIDAS["mao" + k[0]]["d"])["c"]) + MAO[k]["palma"] * 1.4 + MAO[k]["dedos"]) for k in MAOS}
PALMAS["boca"] = ("cabeca", np.array((0, 69.5, -35.0)))       # de onde sai o sopro dourado
# parte: osso, centro no modelo parado (y do Blockbench) e altura da caixa em blocos (ela é posta pela base)
PARTES = {"cabeca": ("cabeca", (0, 74, -26), 1.3), "cauda": ("cauda4", (-1.2, 14.2, 33.5), .8), "clava": ("clava", (-12.3, 9.2, 62.5), .8)}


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
        n = round(a["length"] * 20); d = dict(loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), pontos={k: [] for k in (*PALMAS, *PARTES)}); q = d["pontos"]
        for tick in range(n + 1):
            pose = e.pose(a, tick / 20)
            for k, (o, c) in PALMAS.items(): q[k] += blocos(e.ponto(pose, o, c))
            for k, (osso, c, alt) in PARTES.items(): x, y, z = blocos(e.ponto(pose, osso, c)); q[k] += [x, round(max(0, y - alt / 2), 3), z]
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "penasyd_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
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
    animations["garra_m"] = espelhada(animations["garra"]); tabelas(bones, animations)
    for n in ("parada", "andar", "correr"):
        a = animations[n]; animations[n + "_bracos"] = dict(a, bones={o: c for o, c in a["bones"].items() if o in BRACOS}); a["bones"] = {o: c for o, c in a["bones"].items() if o not in BRACOS}
    if "confere" in sys.argv: confere(bones, animations)


def brilho():
    pele = np.array(Image.open(os.path.join(AQUI, "penasyd.png")).convert("RGBA")); c = pele[..., :3].astype(int); m = (c[..., 0] - c[..., 2] > 146) & (c[..., 2] < 60) & (pele[..., 3] > 0)
    pele[~m] = 0; pele[m, :3] = np.clip(pele[m, :3] * 1.12, 0, 255); Image.fromarray(pele).save(os.path.join(AQUI, "penasyd_glow.png")); print("texels que brilham:", int(m.sum()))


if __name__ == "__main__":
    export(os.path.join(AQUI, "penasyd.bbmodel"), "penasyd", AQUI, edita, -1); brilho()
