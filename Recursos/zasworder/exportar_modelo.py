"""
Leva o Zasworder do Blockbench para o jogo, com as funções de Recursos/sageki/exportar.py:

  zasworder.bbmodel  ->  assets/ucdm/bbmodel/zasworder.json  e  zasworder.png

Saem daqui também:
- zasworder_glow.png: os oito olhos, que brilham no escuro;
- zasworder_rust_01.png a zasworder_rust_16.png: a ferrugem da fase final, descendo dos chifres aos pés numa beira recortada;
- `golpe_m`, a foiçada com a outra lâmina;
- assets/ucdm/bbmodel/zasworder_paths.json (lido por entity/ModelPaths.java): em blocos à direita, acima e à frente dos pés, onde estão
  as pontas das lâminas, os ganchos, a boca e as partes do corpo a cada tick de cada animação, para os cortes saírem mesmo das lâminas e
  as caixas de acerto acompanharem o modelo; e quantos blocos ele anda em cada volta de `walk` e `run`.

Rode com:  python Recursos/zasworder/exportar_modelo.py [confere]
"""
import json, math, os, sys
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__)); RAIZ = os.path.join(AQUI, "..", "..")
sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from exportar import export, rotation_matrix, mc, ASSETS
from animacoes import PASSADA
from modelo import cubos, rot

ESCALA = 1.65 / 16        # ZasworderEntity.SCALE
ESTAGIOS = 16             # ZasworderRenderer.RUST
def centro(nome): return next(tuple(map(float, c["c"])) for c in cubos if c["nome"] == nome)
# pontos: osso e lugar no modelo parado (y do Blockbench)
PONTOS = {n + k: (o + k, centro(c + k)) for k in ("_e", "_d") for n, o, c in (("ponta", "lamina", "ponta4"), ("fio", "lamina", "lamina"), ("gancho", "gancho", "gancho4"))}; PONTOS["boca"] = ("cabeca", tuple(np.array(centro("focinho")) + (0, -1.5, -6)))
# partes: as mesmas, com a altura da caixa em blocos (ela é posta pela base)
PARTES = {"cabeca": ("cabeca", tuple(np.array(centro("focinho")) + (0, 1, 3)), 1.3), "pescoco": ("pescoco_1", centro("pescoco_baixo"), 1.6), "cauda_1": ("cauda1", centro("cauda1"), 1.1), "cauda_2": ("cauda3", centro("cauda3"), .8)}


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
    with open(os.path.join(ASSETS, "bbmodel", "zasworder_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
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
    animations["golpe_m"] = espelhada(animations["golpe"])
    tabelas(bones, animations)
    if "confere" in sys.argv: confere(bones, animations)


def peles():
    """O brilho dos olhos e a ferrugem que desce: cada texel enferruja quando a beira, recortada em degraus, passa pela altura dele."""
    from construir_modelo import empacotar
    from pintura import BASE, FACES, amostrar, pintar, enferrujar, tamanho
    tex, _ = pintar(cubos, amostrar(cubos, os.path.join(AQUI, "referencia.png"))); brilho, altura = [], []
    for c, t in zip(cubos, tex):
        A = rot(*c["rot"]); b, a = {}, {}
        for k, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f); y, x = np.mgrid[0:h, 0:w]; o, u, v, _n = (np.array(q, float) for q in BASE[f])
            p = (o + u * (x[..., None] + .5) / w * 2 + v * (y[..., None] + .5) / h * 2) * np.array(c["tam"]) / 2; m = p @ A.T + c["c"]
            degrau = np.array([0, 2.2, .8, 3.4, 1.4, 2.8, .2, 1.8])[(np.floor((m[..., 0] + 200) / 1.6) + np.floor((m[..., 2] + 200) / 1.6)).astype(int) % 8]
            a[f] = np.repeat(np.clip(np.round((m[..., 1] - degrau) * 3 + 20), 0, 255)[..., None], 4, -1).astype(np.uint8); a[f][..., 3] = 255
            q = t[f][..., :3].astype(int); olho = c["nome"] == "cranio"; olho = olho & ((q[..., 2] > q[..., 0] * 1.25) | (q[..., 2] > q[..., 1] * 1.5)); b[f] = np.where(np.asarray(olho)[..., None], t[f], 0).astype(np.uint8)
        brilho.append(b); altura.append(a)
    ferro = np.array(empacotar([enferrujar(t, c) for t, c in zip(tex, cubos)])[0]); alt = np.array(empacotar(altura)[0])[..., 0].astype(float); g = empacotar(brilho)[0]
    print("texels que brilham:", int((np.array(g)[..., 3] > 0).sum())); peles = {"glow": g}
    usados = alt[ferro[..., 3] > 0]; topo, base = usados.max(), usados.min()
    for n in range(1, ESTAGIOS + 1):
        r = ferro.copy(); r[alt < topo - (topo - base) * n / ESTAGIOS - .01] = 0; r[np.array(g)[..., 3] > 0] = 0; peles[f"rust_{n:02}"] = Image.fromarray(r)
    for nome, im in peles.items(): im.save(os.path.join(AQUI, f"zasworder_{nome}.png"), optimize=True)


if __name__ == "__main__":
    export(os.path.join(AQUI, "zasworder.bbmodel"), "zasworder", AQUI, edita, -1); peles()
