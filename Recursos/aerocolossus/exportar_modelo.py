"""
Leva o Aerocolossus do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  aerocolossus.bbmodel  ->  assets/ucdm/bbmodel/aerocolossus.json  e  aerocolossus.png

Saem daqui também:
- aerocolossus_eye.png, o olho, e aerocolossus_gold.png, tudo o que é de ouro, em cinza (o jogo tinge os dois quando brilham);
- assets/ucdm/bbmodel/aerocolossus_wings.json (client/WingSheets.java): as peles das asas, cada ponto preso ao seu osso;
- assets/ucdm/bbmodel/aerocolossus_paths.json (entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão o olho, a
  boca, as garras, a pena da cauda, as pontas das asas e as caixas de dano a cada tick de cada animação, e quantos blocos ele anda em cada
  volta de `walk` e `run`.

Rode com:  python Recursos/aerocolossus/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA
from modelo import malhas, ASA

ESCALA = 1.9 / 16         # AerocolossusEntity.SCALE
D = lambda p: (-p[0], p[1], p[2]); T1 = tuple(float(v) for v in ASA["T1"])
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"olho": ("cabeca", (0, 52.5, -56.5)), "boca": ("cabeca", (0, 45.5, -60)), "cabeca": ("cabeca", (0, 52, -51)), "peito": ("torax", (0, 37, -15)), "garra_e": ("artelhos_e", (-12, 1.5, -10)), "garra_d": ("artelhos_d", (12, 1.5, -10)),
          "pena": ("cauda7", (0, 21, 63)), "cauda": ("cauda4", (0, 15, 27)), "asa_e": ("dedo1b_e", T1), "asa_d": ("dedo1b_d", D(T1)), "punho_e": ("asa2_e", tuple(float(v) for v in ASA["W"])), "punho_d": ("asa2_d", D([float(v) for v in ASA["W"]]))}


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
    with open(os.path.join(ASSETS, "bbmodel", "aerocolossus_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    A = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8")); (W, H), lista = A["tamanho"], []
    for i, m in enumerate(malhas): x, y, w, h = A["membranas"][i // 2]; lista.append(dict(uv=[round(v, 6) for v in (x / W, y / H, (x + w) / W, (y + h) / H)], columns=m.col, a=[[o, *(round(float(v), 3) for v in p)] for o, p in m.a], b=[[o, *(round(float(v), 3) for v in p)] for o, p in m.b]))
    with open(os.path.join(ASSETS, "bbmodel", "aerocolossus_wings.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(dict(membranes=lista), f, separators=(",", ":"))
    print({k: v["passada"] for k, v in out.items() if v["passada"]}, "idle:", {k: v[:3] for k, v in out["idle"]["pontos"].items()})


def brilhos():
    base = np.array(Image.open(os.path.join(AQUI, "aerocolossus.png")).convert("RGBA")); c = base[..., :3].astype(float); r, g, b = c[..., 0], c[..., 1], c[..., 2]; v = base[..., 3] > 0
    olho = v & (b > 1.35 * g) & (b > 90); ouro = v & (r - b > .3 * r)
    E = np.zeros_like(base); E[olho] = base[olho]; Image.fromarray(E).save(os.path.join(AQUI, "aerocolossus_eye.png"))
    n = np.clip(c @ (.45, .45, .1) / 230 * 255, 0, 255).round().astype(np.uint8); O = np.zeros_like(base); O[ouro] = np.stack([n, n, n, np.full_like(n, 255)], -1)[ouro]; Image.fromarray(O).save(os.path.join(AQUI, "aerocolossus_gold.png"))
    print("texels do olho:", int(olho.sum()), "de ouro:", int(ouro.sum()))


if __name__ == "__main__": export(os.path.join(AQUI, "aerocolossus.bbmodel"), "aerocolossus", AQUI, edita, -1); brilhos()
