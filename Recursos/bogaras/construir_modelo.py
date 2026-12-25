"""
Monta o Bogaras no Blockbench pelo MCP (porta 3000), grava bogaras.bbmodel e o leva para o jogo: assets/ucdm/bbmodel/bogaras.json e
bogaras_paths.json (onde estão a boca, a cabeça, o peito e o leque da cauda a cada tick, em blocos; e quanto ele anda por volta de `walk`, `run` e `swim`),
a textura (com as manchas elétricas apagadas) e quatro brilhos: o olho e as manchas de cada carga, da cauda para a cabeça.
Com o Blockbench aberto:  python Recursos/bogaras/construir_modelo.py [so_exportar]
"""
import base64, io, json, math, os, sys
import numpy as np
from PIL import Image
from modelo import AQUI, Modelo
from pintura import FACES
sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
LARG = 128


def empacotar(m, texturas):
    """Cada face no atlas; a face idêntica à do outro lado do corpo é aproveitada, espelhada."""
    telas, faces = [], []
    for i, c in enumerate(m.cubos):
        f_ = {}
        for f in FACES:
            T = texturas[i][f]; g = dict(west="east", east="west").get(f, f); j = faces[i - 1].get(g) if c["lado"] == -1 else None
            if j and np.array_equal(telas[j[0]], T[:, ::-1]): f_[f] = (j[0], True)
            else: telas.append(T); f_[f] = (len(telas) - 1, False)
        faces.append(f_)
    lugar = [None] * len(telas); x = y = alt = 0
    for i in sorted(range(len(telas)), key=lambda i: (-telas[i].shape[0], -telas[i].shape[1])):
        h, w = telas[i].shape[:2]
        if x + w > LARG: x, y, alt = 0, y + alt, 0
        lugar[i] = (x, y); x += w; alt = max(alt, h)
    H = 32
    while H < y + alt: H *= 2
    atlas = np.zeros((H, LARG, 4), np.uint8); uvs = []
    for T, (x, y) in zip(telas, lugar): atlas[y:y + T.shape[0], x:x + T.shape[1]] = T
    for f_ in faces:
        u = {}
        for f, (i, esp) in f_.items(): (x, y), (h, w) = lugar[i], telas[i].shape[:2]; u[f] = [x + w, y, x, y + h] if esp else [x, y, x + w, y + h]
        uvs.append(u)
    return Image.fromarray(atlas, "RGBA"), uvs


MONTAR = r"""
(() => {
  const D = __DADOS__;
  for (const p of [...ModelProject.all]) if (p.name === D.nome + '_revamp') { p.saved = true; p.close(true); }
  newProject(Formats.free);
  Project.name = D.nome + '_revamp'; Project.texture_width = D.tex[0]; Project.texture_height = D.tex[1];
  const t = new Texture({name: D.nome + '.png'}).fromDataURL('data:image/png;base64,' + D.png.split('_').join('/')).add(false);
  t.uv_width = D.tex[0]; t.uv_height = D.tex[1];
  const G = {};
  for (const b of D.ossos) { const g = new Group({name: b.nome, origin: b.pivo}); g.addTo(b.pai ? G[b.pai] : undefined).init(); G[b.nome] = g; }
  for (const c of D.cubos) {
    const faces = {};
    for (const f of ['north','south','east','west','up','down']) faces[f] = {uv: c.faces[f], texture: t.uuid};
    new Cube({name: c.nome, from: c.de, to: c.ate, origin: c.origem, rotation: c.rot, box_uv: false, autouv: 0, faces}).addTo(G[c.osso]).init();
  }
  Canvas.updateAll();
  return {cubos: Cube.all.length, ossos: Group.all.length};
})()
"""
ANIMAR = r"""
(() => {
  const D = __DADOS__, G = {}, nome_ = D.nome + '_revamp';
  const minha = ModelProject.all.find(p => p.name === nome_); if (minha && Project !== minha) minha.select();
  if (Project.name !== nome_) throw new Error('outro projeto em frente: ' + Project.name);
  for (const g of Group.all) G[g.name] = g;
  for (const [nome, a] of Object.entries(D.anim)) {
    const an = new Animation({name: nome, length: a.duracao, loop: a.modo, snapping: 40}).add(false);
    for (const [osso, canais] of Object.entries(a.ossos)) {
      const ba = an.getBoneAnimator(G[osso]);
      for (const [canal, ks] of Object.entries(canais)) for (const k of ks) ba.addKeyframe({channel: canal, time: k[0], interpolation: 'linear', data_points: [{x: k[1], y: k[2], z: k[3]}]});
    }
  }
  return Animation.all.length;
})()
"""
def monta(m):
    import blockbench
    from animacoes import montar
    from folha import texturas
    atlas, uvs = empacotar(m, texturas(m)); b = io.BytesIO(); atlas.save(b, "PNG"); r4 = lambda v: [round(float(x), 4) for x in v]
    cubos = [dict(osso=c["osso"], nome=c["nome"], de=r4(c["c"] - c["tam"] / 2), ate=r4(c["c"] + c["tam"] / 2), origem=r4(c["c"]), rot=r4(c["rot"]), faces=u) for c, u in zip(m.cubos, uvs)]
    js = lambda cod, d: blockbench.js(cod.replace("__DADOS__", json.dumps(dict(d, nome=m.nome))))
    print(m.nome, atlas.size, js(MONTAR, dict(tex=list(atlas.size), png=base64.b64encode(b.getvalue()).decode().replace("/", "_"), ossos=[dict(nome=o["nome"], pai=o["pai"], pivo=r4(o["pivo"])) for o in m.ossos], cubos=cubos)))
    for nome, a in montar(m)[0].items(): n = js(ANIMAR, dict(anim={nome: a}))
    print("animações:", n); texto = blockbench.js("Codecs.project.compile({compressed: false})")
    with open(os.path.join(AQUI, m.nome + ".bbmodel"), "w", encoding="utf-8", newline="\n") as f: f.write(texto if isinstance(texto, str) else json.dumps(texto))


def exporta(m):
    from exportar import export, rotation_matrix, mc, ASSETS
    from animacoes import Bicho
    e = m.escala; meio = lambda n: next(c["c"] for c in m.cubos if c["nome"] == n); valor = lambda ks, t: [float(np.interp(t, [k[0] for k in ks], [k[c] for k in ks])) for c in (1, 2, 3)]
    P = {"boca": ("cabeca", (meio("presa_meio_d") + meio("presa_meio_e")) / 2 + (0, -1.2, .8)), "cabeca": ("cabeca", meio("cranio")), "peito": ("torax", meio("peito")), "leque": ("leque", meio("leque_m"))}
    def edita(bones, animations):
        i = {b["name"]: n for n, b in enumerate(bones)}; abso = []
        for b in bones: abso.append(np.array(b["pivot"]) + (abso[b["parent"]] if b["parent"] >= 0 else 0))
        passada = Bicho(m).passada; out = {}
        for nome, a in animations.items():
            d = dict(loop=a["loop"] == "loop", passada=round(passada.get(nome, 0) * e, 3), pontos={k: [] for k in P})
            for tick in range(round(a["length"] * 20) + 1):
                pose = []
                for b in bones:
                    c = a["bones"].get(b["name"], {}); r = valor(c["rotation"], tick / 20) if "rotation" in c else [0, 0, 0]; p = valor(c["position"], tick / 20) if "position" in c else [0, 0, 0]; M = np.array(rotation_matrix([math.degrees(b["rot"][k]) + r[k] for k in range(3)])); v = np.array(b["pivot"]) + p
                    if b["parent"] >= 0: A, V = pose[b["parent"]]; M, v = A @ M, V + A @ v
                    pose.append((M, v))
                for k, (o, c) in P.items(): M, v = pose[i[o]]; q = M @ (np.array(mc(c)) - abso[i[o]]) + v; d["pontos"][k] += [round(float(x), 3) for x in (-q[0] * e, (24 - q[1]) * e, -q[2] * e)]
            out[nome] = d
        with open(os.path.join(ASSETS, "bbmodel", m.nome + "_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
        em = lambda n, t: out[n]["pontos"]["boca"][3 * t:3 * t + 3]; print({k: v["passada"] for k, v in out.items() if v["passada"]}, "boca: parado", em("idle", 0), "mordida", em("bite_r", 7), "nadando", em("swim", 0))
    export(os.path.join(AQUI, m.nome + ".bbmodel"), m.nome, AQUI, edita, -1)
    brilhos(m)


REGIAO = dict(anca=1, cauda1=1, cauda2=1, cauda3=1, lombo=2, peito=3, nuca=3)          # que carga acende as manchas de cada peça
def brilhos(m):
    from pintura import MANCHA, OLHO
    arq = os.path.join(AQUI, m.nome); a = np.array(Image.open(arq + ".png").convert("RGBA")); g = [np.zeros_like(a) for _ in range(4)]; d = json.load(open(arq + ".bbmodel", encoding="utf-8"))
    for e in d["elements"]:
        k = 0 if e["name"] == "cranio" else REGIAO.get(e["name"])
        if k is None: continue
        for f in e["faces"].values():
            x0, x1 = sorted((round(f["uv"][0]), round(f["uv"][2]))); y0, y1 = sorted((round(f["uv"][1]), round(f["uv"][3]))); q = a[y0:y1, x0:x1]; h = g[k][y0:y1, x0:x1]
            if k: s = (q[..., :3] == MANCHA[1]).all(-1); h[s] = (*MANCHA[0], 255)
            else: s = (q[..., :3] == OLHO["G"]).all(-1) | (q[..., :3] == OLHO["g"]).all(-1); h[s] = q[s]
    a[(a[..., :3] == MANCHA[1]).all(-1)] = (*APAGADA, 255); Image.fromarray(a).save(arq + ".png")
    for k, h in enumerate(g): Image.fromarray(h).save(f"{arq}_{'olho' if not k else 'carga%d' % k}.png")
    print("brilho (olho, cargas 1 a 3):", [int((h[..., 3] > 0).sum()) for h in g])
APAGADA = (40, 104, 110)


if __name__ == "__main__":
    m = Modelo()
    if "so_exportar" not in sys.argv: monta(m)
    exporta(m)          # sempre logo depois de gravar o projeto, para o jogo nunca ficar com as animações de antes
