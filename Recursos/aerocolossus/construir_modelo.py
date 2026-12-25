"""
Aerocolossus: junta as caixas e as membranas (modelo.py), a pintura (pintura.py) e as animações (animacoes.py) e monta tudo num projeto novo do
Blockbench pelo MCP (porta 3000), que grava o aerocolossus.bbmodel.

No Blockbench as membranas são malhas presas ao osso `asa2_*` (o patágio, ao `asa_*`), só para mostrar o modelo parado: no jogo quem as desenha é o
client/AerocolossusWings.java, com cada vértice seguindo o seu osso (aerocolossus_wings.json, do exportar_modelo.py).

Rode com o Blockbench aberto:  python Recursos/aerocolossus/construir_modelo.py
Depois:                        python Recursos/aerocolossus/exportar_modelo.py
"""
import base64, io, json, os
import numpy as np
from PIL import Image
from modelo import ossos, cubos, malhas
from pintura import FACES, amostrar, membrana, pintar

AQUI = os.path.dirname(os.path.abspath(__file__))
LARG = 128
GANHO = 1.0       # quanto a tinta clareia para, já com a luz do jogo, terminar igual à imagem


def empacotar(texturas):
    """Põe cada face no atlas; o lado direito usa a mesma textura do esquerdo, espelhada."""
    telas, faces = [], []
    for i, c in enumerate(cubos):
        f_ = {}
        for f in FACES:
            T = texturas[i][f]
            if T is None: continue
            if c["lado"] == -1: f_[f] = (faces[i - 1][dict(west="east", east="west").get(f, f)][0], True)
            else: telas.append(T); f_[f] = (len(telas) - 1, False)
        faces.append(f_)
    pele = len(telas); telas += [membrana(m) for m in malhas[::2]]      # uma pintura por par: os vértices da direita já são o espelho da esquerda
    lugar = [None] * len(telas); x = y = alt = 0
    for i in sorted(range(len(telas)), key=lambda i: (-telas[i].shape[0], -telas[i].shape[1])):
        h, w = telas[i].shape[:2]
        if x + w > LARG: x, y, alt = 0, y + alt, 0
        lugar[i] = (x, y); x += w; alt = max(alt, h)
    H = 64
    while H < y + alt: H *= 2
    atlas = np.zeros((H, LARG, 4), np.uint8)
    for T, (x, y) in zip(telas, lugar): atlas[y:y + T.shape[0], x:x + T.shape[1]] = T
    uvs = []
    for f_ in faces:
        u = {}
        for f, (i, esp) in f_.items(): (x, y), (h, w) = lugar[i], telas[i].shape[:2]; u[f] = [x + w, y, x, y + h] if esp else [x, y, x + w, y + h]
        uvs.append(u)
    return Image.fromarray(atlas, "RGBA"), uvs, [[*lugar[pele + i], *m.tex] for i, m in enumerate(malhas[::2])]


MONTAR = r"""
(() => {
  const D = __DADOS__;
  for (const p of [...ModelProject.all]) if (p.name === 'aerocolossus_revamp') { p.saved = true; p.close(true); }
  newProject(Formats.free);
  Project.name = 'aerocolossus_revamp'; Project.texture_width = D.tex[0]; Project.texture_height = D.tex[1];
  const t = new Texture({name: 'aerocolossus.png'}).fromDataURL('data:image/png;base64,' + D.png.split('_').join('/')).add(false);
  t.uv_width = D.tex[0]; t.uv_height = D.tex[1];
  const G = {};
  for (const b of D.ossos) { const g = new Group({name: b.nome, origin: b.pivo}); g.addTo(b.pai ? G[b.pai] : undefined).init(); G[b.nome] = g; }
  for (const c of D.cubos) {
    const faces = {};
    for (const f of ['north','south','east','west','up','down']) faces[f] = c.faces[f] ? {uv: c.faces[f], texture: t.uuid} : {uv: [0,0,0,0], texture: null};
    new Cube({name: c.nome, from: c.de, to: c.ate, origin: c.origem, rotation: c.rot, box_uv: false, autouv: 0, faces}).addTo(G[c.osso]).init();
  }
  for (const m of D.malhas) {
    const mesh = new Mesh({name: m.nome, vertices: {}, origin: [0,0,0]}), keys = m.pontos.map(p => mesh.addVertices(p)[0]);
    for (const f of m.faces) { const uv = {}; f.v.forEach((k, i) => uv[keys[k]] = f.uv[i]); mesh.addFaces(new MeshFace(mesh, {vertices: f.v.map(k => keys[k]), uv, texture: t.uuid})); }
    mesh.addTo(G[m.osso]).init();
  }
  Canvas.updateAll();
  return {cubos: Cube.all.length, malhas: Mesh.all.length, ossos: Group.all.length, animacoes: Animation.all.length};
})()
"""
# as animações vão uma a uma: todas juntas são um pacote grande demais para a janela do Blockbench
ANIMAR = r"""
(() => {
  const D = __DADOS__, G = {};
  if (Project.name !== 'aerocolossus_revamp') throw new Error('outro projeto em frente: ' + Project.name);
  for (const g of Group.all) G[g.name] = g;
  for (const [nome, a] of Object.entries(D.anim)) {
    const an = new Animation({name: nome, length: a.duracao, loop: a.modo, snapping: 20}).add(false);
    for (const [osso, canais] of Object.entries(a.ossos)) {
      const ba = an.getBoneAnimator(G[osso]);
      for (const [canal, ks] of Object.entries(canais)) for (const k of ks)
        ba.addKeyframe({channel: canal, time: k[0], interpolation: 'linear', data_points: [{x: k[1], y: k[2], z: k[3]}]});
    }
  }
  return Animation.all.length;
})()
"""
if __name__ == "__main__":
    from animacoes import montar
    texturas = pintar(cubos, amostrar(cubos)[0]); atlas, uvs, pele = empacotar(texturas)
    t = np.array(atlas); t[..., :3] = np.clip(np.round(t[..., :3] * GANHO), 0, 255); atlas = Image.fromarray(t, "RGBA"); b = io.BytesIO(); atlas.save(b, "PNG"); print("atlas", atlas.size)
    lista = []
    for c, u in zip(cubos, uvs):
        t = np.maximum(c["tam"], .02)      # as lâminas têm só um fio de espessura
        lista.append(dict(osso=c["osso"], nome=c["nome"], de=[round(float(v), 4) for v in c["c"] - t / 2], ate=[round(float(v), 4) for v in c["c"] + t / 2],
                          origem=[round(float(v), 4) for v in c["c"]], rot=[round(float(v), 3) for v in c["rot"]], faces=u))
    peles = []
    for i, m in enumerate(malhas):
        V = m.vertices().reshape(-1, 3); n = m.col + 1; q = []; x, y, w, h = pele[i // 2]
        for j in range(m.lin):
            for k in range(m.col): q.append(dict(v=[j * n + k, j * n + k + 1, (j + 1) * n + k + 1, (j + 1) * n + k], uv=[[x + w * a / m.col, y + h * b / m.lin] for a, b in ((k, j), (k + 1, j), (k + 1, j + 1), (k, j + 1))]))
        peles.append(dict(nome=m.nome, osso=("asa" if m.nome.startswith("patagio") else "asa2") + m.nome[-2:], pontos=[[round(float(c), 3) for c in p] for p in V], faces=q))
    with open(os.path.join(AQUI, "atlas.json"), "w", encoding="utf-8", newline="\n") as arq: json.dump(dict(tamanho=list(atlas.size), membranas=pele, faces=[{f: [int(v) for v in u] for f, u in k.items()} for k in uvs]), arq, separators=(",", ":"))
    dados = dict(malhas=peles, tex=list(atlas.size), png=base64.b64encode(b.getvalue()).decode().replace("/", "_"), ossos=ossos, cubos=lista)
    import blockbench
    print(blockbench.js(MONTAR.replace("__DADOS__", json.dumps(dados))))
    for nome, a in montar().items(): n = blockbench.js(ANIMAR.replace("__DADOS__", json.dumps(dict(anim={nome: a}))))
    print("animações:", n)
    texto = blockbench.js("Codecs.project.compile({compressed: false})")
    with open(os.path.join(AQUI, "aerocolossus.bbmodel"), "w", encoding="utf-8", newline="\n") as arq: arq.write(texto if isinstance(texto, str) else json.dumps(texto))
