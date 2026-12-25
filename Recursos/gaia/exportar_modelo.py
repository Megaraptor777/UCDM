"""
Leva a Mater Natura Gaia do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  mater_natura_gaia.bbmodel  ->  assets/ucdm/bbmodel/mater_natura_gaia.json  e  mater_natura_gaia.png

Saem daqui também:
- mater_natura_gaia_glow.png: os olhos em brasa, que brilham no escuro;
- mater_natura_gaia_throat.png: a luz do Raio Solar no céu da boca e no queixo;
- `ataque_garra_m` e `chao_ataque_garra_m`, a patada espelhada;
- assets/ucdm/bbmodel/mater_natura_gaia_paths.json (lido por entity/GaiaPaths.java): em blocos à direita, acima e à frente dos pés, onde
  estão a boca, a base da cabeça e cada parte do corpo a cada tick de cada animação, para o servidor soltar o raio e as
  bombas da boca e pôr as caixas de acerto em cima do modelo. `mira`: quantos graus o focinho aponta para baixo.

Rode com:  python Recursos/gaia/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.join(AQUI, "..", "..")
sys.path.insert(0, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
sys.path.insert(0, AQUI)
from animacoes import PASSADA

ESCALA = 1.4 / 16        # MaterNaturaGaiaEntity.SCALE
OLHOS = {(84, 16, 12), (206, 40, 14), (246, 92, 22), (255, 176, 74)}
# parte: osso, centro no modelo parado (y do Blockbench) e altura da caixa em blocos (ela é posta pela base)
PARTES = {"cabeca": ("cabeca", (0, 113, -71), 1.7), "pescoco_alto": ("pescoco_3", (0, 95, -43), 2.0), "pescoco_baixo": ("pescoco_1", (0, 66, -34), 2.2),
          "peito": ("corpo", (0, 45, -14), 3.2), "quadril": ("corpo", (0, 42, 25), 3.0), "patas_frente": ("canela_f_e", (0, 13, -18), 2.3), "patas_tras": ("joelho_t_e", (0, 13, 26), 2.3),
          "cauda_1": ("cauda_2", (0, 27, 62), 1.6), "cauda_2": ("cauda_4", (0, 23, 92), 1.3), "cauda_3": ("cauda_6", (0, 34, 128), 1.6)}
BOCA = (0, 107, -83)


def lado(nome): return nome[:-2] + {"_e": "_d", "_d": "_e"}.get(nome[-2:], nome[-2:])


def espelhada(a):
    return dict(length=a["length"], loop=a["loop"], bones={lado(o): {c: [[t, x, -y, -z, i] if c == "rotation" else [t, -x, y, z, i] for t, x, y, z, i in ks] for c, ks in cs.items()} for o, cs in a["bones"].items()})


def valor(ks, t):
    ts = [k[0] for k in ks]; return [float(np.interp(t, ts, [k[c] for k in ks])) for c in (1, 2, 3)]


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
    def ponto(self, pose, osso, p):
        n = self.i[osso]; m, v = pose[n]; return m @ (np.array(mc(p)) - self.abs[n]) + v


def blocos(p): return [round(-p[0] * ESCALA, 2), round((24 - p[1]) * ESCALA, 2), round(-p[2] * ESCALA, 2)]


def tabelas(bones, animations):
    e = Esqueleto(bones); out = {}
    for nome, a in animations.items():
        n = round(a["length"] * 20); linhas = dict(boca=[], pescoco=[], partes={k: [] for k in PARTES}); miras = []
        for tick in range(n + 1):
            pose = e.pose(a, tick / 20); linhas["boca"] += blocos(e.ponto(pose, "cabeca", BOCA)); linhas["pescoco"] += blocos(e.ponto(pose, "cabeca", (0, 110, -56)))
            f = pose[e.i["cabeca"]][0] @ np.array([0, math.sin(math.radians(12)), -math.cos(math.radians(12))]); miras.append(math.degrees(math.atan2(f[1], -f[2])))
            for k, (osso, c, alt) in PARTES.items(): x, y, z = blocos(e.ponto(pose, osso, c)); linhas["partes"][k] += [0.0 if osso[-2:] == "_e" else x, round(y - alt / 2, 2), z]
        usa = range(20, 101) if nome.endswith("raio_solar") else (25, 35, 45) if nome.endswith("bomba_floral") else range(n + 1)
        out[nome] = dict(mira=round(float(np.mean([miras[i] for i in usa])), 1), loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), **linhas)
    with open(os.path.join(ASSETS, "bbmodel", "mater_natura_gaia_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))


def confere(bones, animations):
    """O ponto mais baixo de cada animação, em unidades (0 = chão), e de que osso é."""
    e = Esqueleto(bones)
    for nome, a in animations.items():
        pior = []
        for t in np.arange(0, a["length"] + .01, .1 if a["length"] < 3 else .25):
            pose = e.pose(a, t)
            for b, (m, v) in zip(bones, pose):
                q = np.array(b["quads"]).reshape(-1, 23)
                if len(q): pior.append((round(24 - float((m[1] @ q[:, :20].reshape(-1, 5)[:, :3].T + v[1]).max()), 1), b["name"], round(float(t), 2)))
        print(f"{nome:16}", sorted(pior)[0], *([x for x in sorted(pior) if x[2] >= 2.9][:7] if nome == "morte" else []))


def edita(bones, animations):
    
    for n in ("ataque_garra", "chao_ataque_garra"): animations[n + "_m"] = espelhada(animations[n])
    tabelas(bones, animations)
    if "confere" in sys.argv: confere(bones, animations)


def brilho():
    pele = np.array(Image.open(os.path.join(AQUI, "mater_natura_gaia.png")).convert("RGBA")); m = np.isin(pele[..., 0].astype(int) * 65536 + pele[..., 1].astype(int) * 256 + pele[..., 2], [a * 65536 + b * 256 + c for a, b, c in OLHOS])
    pele = pele.copy(); pele[~m] = 0
    # mais clara que a pele: o jogo soma esta camada ao que já está desenhado, e a brasa apagada sumiria à noite
    pele[m, :3] = np.clip(pele[m, :3] * 1.35 + (70, 34, 12), 0, 255); Image.fromarray(pele).save(os.path.join(AQUI, "mater_natura_gaia_glow.png")); print("texels que brilham:", int(m.sum()))


def goela():
    d = json.load(open(os.path.join(AQUI, "mater_natura_gaia.bbmodel"), encoding="utf-8")); U = {e["name"]: e["faces"] for e in d["elements"]}
    pele = np.array(Image.open(os.path.join(AQUI, "mater_natura_gaia.png")).convert("RGBA")); T = np.zeros_like(pele); e = pele.shape[1] / d["resolution"]["width"]
    for n, f in (("focinho", "down"), ("cranio", "down"), ("queixo", "up"), ("queixo_tras", "up")):
        u = [round(v * e) for v in U[n][f]["uv"]]; s = slice(min(u[1], u[3]), max(u[1], u[3])), slice(min(u[0], u[2]), max(u[0], u[2]))
        h, w = T[s].shape[:2]; y, x = np.mgrid[0:h, 0:w]; k = 1 - np.abs(x - (w - 1) / 2) / w; T[s] = np.stack([k * 255, k * 176, k * 48, 0 * k + 255], -1)
    Image.fromarray(T).save(os.path.join(AQUI, "mater_natura_gaia_throat.png"))


if __name__ == "__main__":
    export(os.path.join(AQUI, "mater_natura_gaia.bbmodel"), "mater_natura_gaia", AQUI, edita, -1); brilho(); goela()
