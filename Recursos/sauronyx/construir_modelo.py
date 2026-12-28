"""
Monta o Sauronyx no Blockbench pelo MCP (porta 3000), ou grava o mesmo projeto direto (sem_blockbench), em sauronyx.bbmodel, e o leva para o jogo:
assets/ucdm/bbmodel/sauronyx.json e sauronyx_paths.json (onde estão, a cada tick, em blocos, a boca, a testa, o pescoço, o tronco, a cauda, as mãos e os pés; e quanto
ele anda por volta de `walk` e `run`). O Rusted é o mesmo modelo: só mudam as texturas, com cada face no mesmo lugar. De cada um saem a pele, com o neon apagado; `_glow`,
todo o neon aceso; e, para o brilho que corre quando ele ruge ou cospe, `_luz1` a `_luz5`, da nuca à ponta da cauda, e `_papo`.
python Recursos/sauronyx/construir_modelo.py [sem_blockbench | so_exportar]
"""
import base64, io, json, math, os, sys
import numpy as np
from PIL import Image
from modelo import AQUI, Modelo, cab, px
from pintura import FACES
sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
LARG = 256


def empacotar(m, texturas, brilhos=None):
    """Cada face no atlas; a face idêntica à do outro lado do corpo é aproveitada, espelhada."""
    telas, luzes, faces, par = [], [], [], {}
    for i, c in enumerate(m.cubos):
        f_ = {}
        for f in FACES:
            T = texturas[i][f]; g = dict(west="east", east="west").get(f, f); j = par.get(c["nome"][:-2], {}).get(g) if c["lado"] == 1 else None
            if not T[..., 3].any(): f_[f] = None          # toda transparente: não existe
            elif j and np.array_equal(telas[j[0]], T[:, ::-1]): f_[f] = (j[0], True)
            else: telas.append(T); luzes.append(brilhos[i][f] if brilhos else T); f_[f] = (len(telas) - 1, False)
        faces.append(f_); par[c["nome"][:-2]] = f_
    lugar = [None] * len(telas); x = y = alt = 0
    for i in sorted(range(len(telas)), key=lambda i: (-telas[i].shape[0], -telas[i].shape[1])):
        h, w = telas[i].shape[:2]
        if x + w > LARG: x, y, alt = 0, y + alt, 0
        lugar[i] = (x, y); x += w; alt = max(alt, h)
    H = 32
    while H < y + alt: H *= 2
    atlas = np.zeros((H, LARG, 4), np.uint8); uvs = []
    if brilhos: telas = luzes
    for T, (x, y) in zip(telas, lugar): atlas[y:y + T.shape[0], x:x + T.shape[1]] = T
    for f_ in faces:
        u = {}
        for f, k in f_.items():
            if k is None: u[f] = [0, 0, 0, 0]; continue
            i, esp = k; (x, y), (h, w) = lugar[i], telas[i].shape[:2]; u[f] = [x + w, y, x, y + h] if esp else [x, y, x + w, y + h]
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
    from pintura import aceso, pintar
    atlas, uvs = empacotar(m, aceso(*pintar(m, "verde", True))); b = io.BytesIO(); atlas.save(b, "PNG"); r4 = lambda v: [round(float(x), 4) for x in v]
    cubos = [dict(osso=c["osso"], nome=c["nome"], de=r4(c["c"] - c["tam"] / 2), ate=r4(c["c"] + c["tam"] / 2), origem=r4(c["c"]), rot=r4(c["rot"]), faces=u) for c, u in zip(m.cubos, uvs)]
    js = lambda cod, d: blockbench.js(cod.replace("__DADOS__", json.dumps(dict(d, nome=m.nome))))
    print(m.nome, atlas.size, js(MONTAR, dict(tex=list(atlas.size), png=base64.b64encode(b.getvalue()).decode().replace("/", "_"), ossos=[dict(nome=o["nome"], pai=o["pai"], pivo=r4(o["pivo"])) for o in m.ossos], cubos=cubos)))
    for nome, a in montar(m)[0].items(): n = js(ANIMAR, dict(anim={nome: a}))
    print("animações:", n); texto = blockbench.js("Codecs.project.compile({compressed: false})")
    with open(os.path.join(AQUI, m.nome + ".bbmodel"), "w", encoding="utf-8", newline="\n") as f: f.write(texto if isinstance(texto, str) else json.dumps(texto))


def grava(m):
    """O mesmo projeto, escrito sem o Blockbench (ele abre o arquivo normalmente); os identificadores saem dos nomes, para o arquivo ser sempre igual."""
    import uuid
    from animacoes import montar
    from pintura import aceso, pintar
    atlas, uvs = empacotar(m, aceso(*pintar(m, "verde", True))); b = io.BytesIO(); atlas.save(b, "PNG"); r4 = lambda v: [round(float(x), 4) for x in v]; L, A = atlas.size; uid = lambda *n: str(uuid.uuid5(uuid.NAMESPACE_URL, "ucdm/" + "/".join(map(str, (m.nome, *n)))))
    elementos = [dict(name=c["nome"], box_uv=False, render_order="default", locked=False, export=True, scope=0, allow_mirror_modeling=True, **{"from": r4(c["c"] - c["tam"] / 2)}, to=r4(c["c"] + c["tam"] / 2), autouv=0, color=0, rotation=r4(c["rot"]), origin=r4(c["c"]), faces={f: dict(uv=v, texture=0) for f, v in u.items()}, type="cube", uuid=uid("cubo", c["nome"])) for c, u in zip(m.cubos, uvs)]
    grupos = [dict(name=o["nome"], uuid=uid("osso", o["nome"]), export=True, locked=False, scope=0, visibility=True, origin=r4(o["pivo"]), rotation=[0, 0, 0], color=0, children=[], reset=False, shade=True, mirror_uv=False, autouv=0, isOpen=False) for o in m.ossos]
    ramo = lambda n: dict(uuid=uid("osso", n), isOpen=False, children=[uid("cubo", c["nome"]) for c in m.cubos if c["osso"] == n] + [ramo(o["nome"]) for o in m.ossos if o["pai"] == n])
    anim = [dict(uuid=uid("anim", nome), name=nome, loop=a["modo"], override=False, length=a["duracao"], snapping=40, anim_time_update="", blend_weight="", start_delay="", loop_delay="", animators={uid("osso", o): dict(name=o, type="bone", rotation_global=False, quaternion_interpolation=False, keyframes=[dict(channel=canal, data_points=[dict(x=str(k[1]), y=str(k[2]), z=str(k[3]))], uuid=uid("k", nome, o, canal, i), time=k[0], color=-1, interpolation="linear") for canal, ks in canais.items() for i, k in enumerate(ks)]) for o, canais in a["ossos"].items()}) for nome, a in montar(m)[0].items()]
    tex = dict(name=m.nome + ".png", path="", folder="", namespace="", id="0", group="", scope=0, width=L, height=A, uv_width=L, uv_height=A, particle=False, file_format="png", render_mode="default", render_sides="auto", visible=True, internal=True, saved=False, uuid=uid("textura"), source="data:image/png;base64," + base64.b64encode(b.getvalue()).decode())
    d = dict(meta=dict(format_version="5.0", model_format="free", box_uv=False), name=m.nome + "_revamp", model_identifier="", resolution=dict(width=L, height=A), elements=elementos, groups=grupos, outliner=[ramo(o["nome"]) for o in m.ossos if o["pai"] is None], textures=[tex], animations=anim)
    with open(os.path.join(AQUI, m.nome + ".bbmodel"), "w", encoding="utf-8", newline="\n") as f: json.dump(d, f, ensure_ascii=False, separators=(",", ":"))
    print(m.nome, atlas.size, len(elementos), "cubos", len(grupos), "ossos", len(anim), "animações")


def exporta(m):
    from exportar import export, rotation_matrix, mc, ASSETS
    from animacoes import Bicho
    e = m.escala; meio = lambda n: next(c["c"] for c in m.cubos if c["nome"] == n); valor = lambda ks, t: [float(np.interp(t, [k[0] for k in ks], [k[c] for k in ks])) for c in (1, 2, 3)]
    L = ("_d", "_e"); O = m.PIVO; P = dict(boca=("cabeca", cab(12, 41)), goela=("cabeca", cab(62, 42)), testa=("cabeca", cab(24, 2)), cabeca=("cabeca", cab(56, 18)), pescoco=("pescoco1", px(552, 230)), peito=("torax", px(612, 270)), garupa=("quadril", px(706, 280)), papo=("papo", px(491, 246)),
             cauda1=("rabo1", px(779, 292)), cauda2=("rabo2", px(832, 300)), cauda3=("rabo4", px(905, 306)), cauda4=("rabo5", px(985, 345)), dorso=("torax", px(640, 180)), **{f"mao{l}": (f"dedinho2{l}", O[f"dedinho2{l}"] + (0, -5, 0)) for l in L}, **{f"pe{l}": (f"pe{l}", O[f"pe{l}"] * (1, 0, 1)) for l in L}); passada = Bicho(m).passada
    def edita(bones, animations):
        i = {b["name"]: n for n, b in enumerate(bones)}; abso = []; out = {}
        for b in bones: abso.append(np.array(b["pivot"]) + (abso[b["parent"]] if b["parent"] >= 0 else 0))
        for nome, a in animations.items():
            d = dict(loop=a["loop"] == "loop", passada=round(passada.get(nome, 0) * e, 3), pontos={k: [] for k in P})
            for tick in range(round(a["length"] * 20) + 1):
                pose = []
                for b in bones:
                    c = a["bones"].get(b["name"], {}); r = valor(c["rotation"], tick / 20) if "rotation" in c else [0, 0, 0]; p = valor(c["position"], tick / 20) if "position" in c else [0, 0, 0]; M = np.array(rotation_matrix([math.degrees(b["rot"][k]) + r[k] for k in range(3)])); v = np.array(b["pivot"]) + p
                    if b["parent"] >= 0: R, V = pose[b["parent"]]; M, v = R @ M, V + R @ v
                    pose.append((M, v))
                for k, (o, c) in P.items(): M, v = pose[i[o]]; q = M @ (np.array(mc(c)) - abso[i[o]]) + v; d["pontos"][k] += [round(float(x), 3) for x in (-q[0] * e, (24 - q[1]) * e, -q[2] * e)]
            out[nome] = d
        with open(os.path.join(ASSETS, "bbmodel", m.nome + "_paths.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(out, f, separators=(",", ":"))
        em = lambda n, p, t: out[n]["pontos"][p][3 * t:3 * t + 3]; print({k: v["passada"] for k, v in out.items() if v["passada"]}, {p: em("idle", p, 0) for p in P}, "perto:", em("bite_near", "boca", 9), "longe:", em("bite_far", "boca", 9), "alto:", em("bite_up", "boca", 9), "garras:", em("claws", "mao_d", 7), em("claws", "mao_e", 14), "cabeçada:", em("ram", "testa", 0), "cauda:", em("tail_r", "cauda4", 12), "cuspe:", em("spit", "boca", 18))
    export(os.path.join(AQUI, m.nome + ".bbmodel"), m.nome, AQUI, edita, -1)


def trecho(c):
    """Em que trecho do brilho que corre está o neon deste cubo: 1 (nuca) a 5 (ponta da cauda); 0, o papo; None, o olho, que não corre."""
    n = c["nome"][:-2] if c["lado"] else c["nome"]
    if n[:5] == "papo1" or c["tipo"] == "papo": return 0
    if c["tipo"] != "folha": return dict(pescoco2=1, pescoco1=2, torax=3).get(n)
    n = n[6:]; k = int("".join(x for x in n if x.isdigit()))
    return 1 if n[:4] == "nuca" else 3 if n[:3] == "cot" else (2 if k <= 3 else 3 if k <= 6 else 4) if n[:5] == "dorso" else (2 if k == 1 else 3 if k <= 4 else 4) if n[:4] == "lado" else 4 if k <= 3 else 5
def peles(m):
    """As mesmas faces nos mesmos lugares, nas duas cores: a pele com o neon apagado e só o neon, aceso, inteiro e por trechos."""
    from pintura import aceso, pintar
    base = aceso(*pintar(m, "verde", True)); onde = [trecho(c) for c in m.cubos]
    for nome, cor in ((m.nome, "verde"), ("rusted", "laranja")):
        T, luz = pintar(m, cor, True); so = lambda k: [L if onde[i] == k else {f: np.zeros_like(v) for f, v in L.items()} for i, L in enumerate(luz)]
        for sufixo, v in (("", T), ("_glow", luz), ("_papo", so(0)), *((f"_luz{k}", so(k)) for k in range(1, 6))): empacotar(m, base, v)[0].save(os.path.join(AQUI, f"{nome}{sufixo}.png"))


if __name__ == "__main__":
    m = Modelo()
    if "so_exportar" not in sys.argv: (grava if "sem_blockbench" in sys.argv else monta)(m)
    exporta(m); peles(m)          # a exportação grava a pele do projeto por cima, então as peles vêm depois; e sempre logo depois de gravar o projeto, para o jogo nunca ficar com as animações de antes
