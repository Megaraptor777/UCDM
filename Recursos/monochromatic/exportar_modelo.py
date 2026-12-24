"""
Leva o Monochromatic do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  monochromatic.bbmodel  ->  assets/ucdm/bbmodel/monochromatic.json  e  monochromatic.png

Saem daqui também:
- monochromatic_glow.png: os olhos amarelos e as pedras da coroa, que brilham no escuro;
- assets/ucdm/bbmodel/monochromatic_paths.json (lido por entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão
  as mãos, a boca e as partes do corpo a cada tick de cada animação, para os raios saírem mesmo das mãos e as caixas de acerto
  acompanharem o corpo; e quantos blocos ele voa em cada volta de `fly`.

Rode com:  python Recursos/monochromatic/exportar_modelo.py
"""
import json, math, os, sys
import numpy as np

AQUI = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA
from modelo import cubos

ESCALA = 3 / 16        # MonochromaticEntity.SCALE
def centro(nome): return next(tuple(map(float, c["c"])) for c in cubos if c["nome"] == nome)
# pontos: osso e lugar no modelo parado (y do Blockbench); as mãos ficam na ponta das garras do meio
PONTOS = {"mao_e": ("dedo2_e", centro("garra2_e")), "mao_d": ("dedo2_d", centro("garra2_d")), "boca": ("cabeca", tuple(np.array(centro("focinho")) + (0, -2.4, -4))), "olhos": ("cabeca", tuple(np.array(centro("cranio")) + (0, 1, -4))), "cauda": ("corpo24", centro("corpo24")), "coroa": ("cabeca", tuple(np.array(centro("cranio")) + (0, 7, .9)))}
# partes: osso e a altura da caixa em blocos (ela é posta pela base); as mesmas de MonochromaticEntity.PARTS
PARTES = {"cabeca": 2.2, "pescoco2": 2.0, "pescoco4": 2.0, **{f"corpo{i}": h for i, h in ((3, 2.0), (6, 2.0), (9, 2.0), (12, 2.0), (15, 1.8), (18, 1.5), (21, 1.2), (24, .9))}}


def valor(ks, t): ts = [k[0] for k in ks]; return [float(np.interp(t, ts, [k[c] for k in ks])) for c in (1, 2, 3)]
class Esqueleto:
    def __init__(self, bones):
        self.b = bones; self.i = {b["name"]: n for n, b in enumerate(bones)}; self.abs = []
        for b in bones: self.abs.append(np.array(b["pivot"]) + (self.abs[b["parent"]] if b["parent"] >= 0 else 0))
    def pose(self, anim, t):
        out = []
        for b in self.b:
            c = anim["bones"].get(b["name"], {}); r = valor(c["rotation"], t) if "rotation" in c else [0, 0, 0]; p = valor(c["position"], t) if "position" in c else [0, 0, 0]; e = valor(c["scale"], t)[0] if "scale" in c else 1
            m = np.array(rotation_matrix([math.degrees(b["rot"][k]) + r[k] for k in range(3)])) * e; v = np.array(b["pivot"]) + p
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
            for k, alt in PARTES.items(): x, y, z = blocos(e.ponto(pose, k, centro("cranio" if k == "cabeca" else k))); q[k] += [x, round(y - alt / 2, 3), z]
        out[nome] = d
    with open(os.path.join(ASSETS, "bbmodel", "monochromatic_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
    i = out["idle"]["pontos"]; print({k: v["passada"] for k, v in out.items() if v["passada"]}, {k: i[k][:3] for k in ("mao_e", "mao_d", "olhos", "cabeca", "corpo3", "cauda")}); print("raio", {k: out["raio"]["pontos"][k][180:183] for k in ("mao_e", "mao_d")})


def brilho():
    """Só o que tem luz própria: os olhos e as pedras."""
    from construir_modelo import empacotar
    from pintura import AMARELO, PEDRAS, pintar
    luzes = np.array([AMARELO, *PEDRAS.values()]).round().astype(int); tex = []
    for c, t in zip(cubos, pintar(cubos)):
        q = {}
        for f, T in t.items():
            aceso = (np.abs(T[..., None, :3].astype(int) - luzes).max(-1) <= 1).any(-1) if c["tipo"] in ("cabeca", "coroa") else np.zeros(T.shape[:2], bool)
            q[f] = np.where(aceso[..., None], T, 0).astype(np.uint8)
            if c["tipo"] == "coroa": q[f][..., :3] = q[f][..., :3] * .55       # as pedras brilham menos que os olhos
        tex.append(q)
    return tex, empacotar


def glow():
    """Mesmo atlas da pele, só com os pixels acesos."""
    import construir_modelo as cm
    from pintura import pintar
    base = pintar(cubos); atlas, uvs = cm.empacotar(base); tex, _ = brilho(); g = np.zeros_like(np.array(atlas)); n = 0
    for c, t, u in zip(cubos, tex, uvs):
        if c["lado"] == -1: continue
        for f, T in t.items(): x, y, x2, y2 = u[f]; g[y:y2, x:x2] = np.maximum(g[y:y2, x:x2], T); n += int((T[..., 3] > 0).sum())
    from PIL import Image
    Image.fromarray(g).save(os.path.join(AQUI, "monochromatic_glow.png"), optimize=True); print("texels que brilham:", n)


if __name__ == "__main__": export(os.path.join(AQUI, "monochromatic.bbmodel"), "monochromatic", AQUI, tabelas, -1); glow()
