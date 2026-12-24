"""
Leva o Pyrotitan do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  pyrotitan.bbmodel  ->  assets/ucdm/bbmodel/pyrotitan.json  e  pyrotitan.png

Saem daqui também:
- `attack_hook_m`, o gancho de esquerda;
- pyrotitan_blue.png, _green.png e _black.png: a mesma pintura, recolorida para cada fogo dele;
- pyrotitan_eyes.png: os olhos, e pyrotitan_veins1 a 3.png: as rachaduras acesas (primeiro as do peito, depois os braços e o ventre, por
  fim pernas, costas e asas); todos em tons de cinza, porque o jogo os tinge com a cor do fogo;
- assets/ucdm/bbmodel/pyrotitan_wings.json (client/PyrotitanWings.java): as membranas das asas, cada ponto preso ao seu osso;
- assets/ucdm/bbmodel/pyrotitan_paths.json (entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão as mãos,
  os punhos, a boca, o peito e os chifres a cada tick de cada animação, e quantos blocos ele anda em cada volta de `walk` e `run`.

Rode com:  python Recursos/pyrotitan/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA
from modelo import cubos, malhas, D1, PALMA
from pintura import RACHA, LINHA_OLHO

ESCALA = 3.5 / 16         # PyrotitanEntity.SCALE
palma, no = PALMA.p(3.0, -1.5, 0), D1.p(0, -3.6, 0)      # à frente da palma esquerda e os nós dos dedos dela
D = lambda p: (-p[0], p[1], p[2])
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {"palma_d": ("mao_d", D(palma)), "palma_e": ("mao_e", palma), "punho_d": ("dedos_d", D(no)), "punho_e": ("dedos_e", no), "boca": ("cabeca", (0, 60.5, -20)), "peito": ("torax", (0, 53, -8.5)), "chifres": ("cabeca", (0, 69, -16)), "cabeca": ("cabeca", (0, 64, -12))}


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
    return dict(length=a["length"], loop=a["loop"], bones={lado(o): {c: [[t, x, -y, -z, i] if c == "rotation" else [t, -x, y, z, i] if c == "position" else [t, x, y, z, i] for t, x, y, z, i in ks]
                for c, ks in cs.items()} for o, cs in a["bones"].items()})


def edita(bones, animations):
    animations["attack_hook_m"] = espelhada(animations["attack_hook"])      # o gancho de esquerda
    e = Esqueleto(bones); out = {}
    for nome, a in animations.items():
        d = dict(loop=a["loop"] == "loop", passada=round(PASSADA.get(nome, 0) * ESCALA, 3), pontos={k: [] for k in PONTOS})
        for tick in range(round(a["length"] * 20) + 1):
            pose = e.pose(a, tick / 20)
            for k, (o, c) in PONTOS.items(): d["pontos"][k] += blocos(e.ponto(pose, o, c))
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "pyrotitan_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    A = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8")); (W, H), (x, y, w, h) = A["tamanho"], A["membrana"]; lista = []
    for m in malhas: lista.append(dict(columns=m.col, a=[[o, *(round(float(v), 3) for v in p)] for o, p in m.a], b=[[o, *(round(float(v), 3) for v in p)] for o, p in m.b]))
    with open(os.path.join(ASSETS, "bbmodel", "pyrotitan_wings.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(dict(uv=[round(v, 6) for v in (x / W, y / H, (x + w) / W, (y + h) / H)], membranes=lista), f, separators=(",", ":"))
    print({k: v["passada"] for k, v in out.items() if v["passada"]})


# ========================================================= peles ========================================================
# de cada fogo, a pele do escuro ao claro e a cor dos olhos
FOGOS = dict(blue=([(24, 10, 32), (62, 20, 78), (108, 36, 122), (156, 66, 164)], (150, 214, 255)), green=([(22, 10, 14), (56, 18, 30), (92, 34, 50), (132, 62, 76)], (160, 255, 170)), black=([(15, 13, 17), (36, 31, 38), (62, 55, 64), (98, 89, 100)], (206, 130, 255)))
def peles():
    base = np.array(Image.open(os.path.join(AQUI, "pyrotitan.png")).convert("RGBA")); c = base[..., :3].astype(float); r, g, b = c[..., 0], c[..., 1], c[..., 2]
    pele = (base[..., 3] > 0) & (r > 1.45 * np.maximum(g, b)) & (r > 40); olho = (base[..., 3] > 0) & (r > 150) & (g > 120) & (b < 110); l = c @ (.45, .35, .2); lo, hi = np.percentile(l[pele], (1, 99)); u = np.clip((l - lo) / (hi - lo), 0, 1)
    for nome, (tons, vista) in FOGOS.items():
        T = base.copy(); n = np.stack([np.interp(u, np.linspace(0, 1, 4), [t[k] for t in tons]) for k in range(3)], -1); T[pele, :3] = n[pele].round(); T[olho, :3] = vista; Image.fromarray(T).save(os.path.join(AQUI, f"pyrotitan_{nome}.png"))
    print("texels de pele:", int(pele.sum()), "de olho:", int(olho.sum()))
    E = np.zeros_like(base); E[olho] = 255; Image.fromarray(E).save(os.path.join(AQUI, "pyrotitan_eyes.png"))


def traco(w, h, fase, ramos=True):
    """Um veio que desce pela face em zigue-zague regular, com um ramo curto a cada volta: 1 no miolo, .45 na borda."""
    T = np.zeros((h, w)); m = (w - 1) / 2; amp = min(1.5, m) if w > 4 else 0; xs = [int(round(m + amp * (abs((y + fase) % 8 - 4) / 2 - 1))) for y in range(h)]
    for y, x in enumerate(xs):
        T[y, x] = 1
        if y and abs(xs[y] - xs[y - 1]) > 1: T[y, (xs[y] + xs[y - 1]) // 2] = 1
        if ramos and (y + fase) % 4 == 0 and w > 5:
            s = 1 if (y + fase) % 8 else -1
            for k in (1, 2): T[max(0, min(h - 1, y + k)), max(0, min(w - 1, x + s * k))] = max(T[max(0, min(h - 1, y + k)), max(0, min(w - 1, x + s * k))], (.8, .5)[k - 1])
    return T
BRACOS = {"ombro": 0, "braco": 2, "manga": 5, "pulso": 1, "abdome": 0}
RESTO = {"coxa": 0, "perna": 3, "canela": 6, "umero": 0, "radio": 4, "falange1a": 0, "falange1b": 4, "falange2a": 2, "falange2b": 6, "nuca": 0, "cauda1": 0, "cauda2": 4, "cauda3": 0, "costelas": 3, "costelas_baixas": 5}
def veios():
    A = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8")); W, H = A["tamanho"]; acum = np.zeros((H, W))
    def poe(i, f, T):
        u = A["faces"][i].get(f)
        if not u: return
        x0, x1 = sorted((u[0], u[2])); R = acum[u[1]:u[3], x0:x1]; np.maximum(R, T, out=R)
    nome = lambda c: c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; lados = ("north", "south", "west", "east")
    def dims(c, f): w, h, d = c["tex"]; return (d if f in ("west", "east") else w), h
    for n in (1, 2, 3):
        for i, c in enumerate(cubos):
            if c["lado"] == -1: continue
            k = nome(c)
            if n == 1 and k == "peito":
                w, h = dims(c, "north"); T = np.zeros((h, w))
                for y, xs in RACHA.items():
                    for x in xs: T[y, x] = T[y, w - 1 - x] = 1
                poe(i, "north", T)
            fam = {2: BRACOS, 3: RESTO}.get(n, {})
            if k in fam:
                for j, f in enumerate(lados):
                    w, h = dims(c, f); T = traco(w, h, fam[k] + 4 * (j % 2))
                    if c["lado"] == 0: T = np.maximum(T, T[:, ::-1])      # no tronco, simétrico
                    poe(i, f, T)
            if n == 3 and k == "peito":
                w, h = dims(c, "south"); T = traco(w, h, 0); poe(i, "south", np.maximum(T, T[:, ::-1]))
        v = (acum * 255).round().astype(np.uint8); Image.fromarray(np.stack([v, v, v, np.where(v > 0, 255, 0).astype(np.uint8)], -1)).save(os.path.join(AQUI, f"pyrotitan_veins{n}.png")); print("veios", n, int((acum > 0).sum()), "texels")


if __name__ == "__main__":
    if "peles" not in sys.argv: export(os.path.join(AQUI, "pyrotitan.bbmodel"), "pyrotitan", AQUI, edita, -1)
    peles(); veios()
