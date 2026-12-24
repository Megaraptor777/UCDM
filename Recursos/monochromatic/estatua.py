"""
A Estátua Sem Cor: o Monochromatic inteiro esculpido em pedra, na mesma pose da imagem de referência (NAJA, com os braços à frente),
do tamanho de um bloco. Sai dos mesmos ossos, caixas e desenhos do modelo dele, virados em malha OBJ:

  assets/ucdm/models/block/colorless_statue.obj e .mtl     (a estátua sobre meia laje de pedra lisa cravejada de pepitas)
  colorless_statue.png, nesta pasta (o build a leva para textures/block; os desenhos dele em tons de pedra; olhos e pedras da coroa em califórnio)

As cristas ficam em sete materiais com índice de cor (0 a 6, do vermelho ao roxo): cada uma toma cor quando a estátua recebe o corante.
As texturas da base são do Minecraft (pedra lisa). Rode com:  python Recursos/monochromatic/estatua.py
"""
import os
import numpy as np
from modelo import cubos, rot
from pintura import BASE, FACES, AMARELO, PEDRAS, pintar
from construir_modelo import empacotar
from animacoes import Pose, NAJA, PIVO, MINIATURA, bracos_calmos

AQUI = os.path.dirname(os.path.abspath(__file__)); ASSETS = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "ucdm")
ESCALA = MINIATURA * 3 / 16; BASE_ALTA = .5; GIRO = -46       # na diagonal do bloco é onde ela cabe maior
PEDRA = np.array([[84, 84, 86], [104, 104, 106], [120, 120, 122], [134, 134, 136], [150, 150, 152]], float); CALIFORNIO = np.array([[196, 164, 88], [236, 212, 132], [252, 240, 184]], float)
SETE = dict(vermelho=0, laranja=1, ouro=2, verde=3, verde_claro=3, ciano_escuro=4, ciano=4, azul=5, azul_claro=5, roxo=6, violeta=6, magenta=6, magenta_escuro=6, rosa=0)


def esculpe(c, T):
    """O desenho dele em pedra: a mesma claridade em cinco tons; nas cristas, quase branco, para o corante tingir por cima."""
    T = T.astype(float); l = T[..., :3] @ (.3, .59, .11); q = np.zeros(T.shape, np.uint8); q[..., 3] = 255
    if c["tipo"] == "crista":
        lo, hi = l.min(), l.max(); n = np.round((l - lo) / max(1, hi - lo) * 3) / 3; q[..., :3] = (170 + 85 * n)[..., None]; return q
    if c["tipo"] in ("gomo", "cabeca", "braco", "dedo"): n = np.digitize(l, (185, 226, 236, 246))
    else: n = np.digitize(l, (50, 105, 160, 215))
    q[..., :3] = PEDRA[n]
    if c["tipo"] in ("cabeca", "coroa"):
        luzes = np.array([AMARELO, *PEDRAS.values()]).round(); aceso = (np.abs(T[..., None, :3] - luzes).max(-1) <= 1).any(-1); q[..., :3][aceso] = CALIFORNIO[np.digitize(l[aceso], (80, 170))]
    return q


def malha():
    p = Pose(NAJA.copia()); bracos_calmos(p, 0, 6.0); m = p.resolve().mundos(); G = rot(0, GIRO, 0); tex = [{f: esculpe(c, T) for f, T in t.items()} for c, t in zip(cubos, pintar(cubos))]; atlas, uvs = empacotar(tex); W, H = atlas.size
    faces = []; pontos = []
    for c, u in zip(cubos, uvs):
        A, V = m[c["osso"]]; R = rot(*c["rot"]); mat = f"crista{SETE[c['cor']]}" if c["tipo"] == "crista" else "pedra"
        for f in FACES:
            o, du, dv, n = (np.array(v, float) for v in BASE[f]); q = []
            for a, b in ((0, 0), (0, 1), (1, 1), (1, 0)):       # anti-horário visto de fora
                w = G @ (A @ (c["c"] + R @ ((o + 2 * a * du + 2 * b * dv) * c["tam"] / 2) - PIVO[c["osso"]]) + V); q.append((w, (u[f][2 if a else 0] / W, u[f][3 if b else 1] / H)))
            if np.dot(np.cross(q[1][0] - q[0][0], q[2][0] - q[0][0]), G @ A @ R @ n) < 0: q.reverse()
            faces.append([mat, q, G @ A @ R @ n]); pontos += [w for w, _ in q]
    P = np.array(pontos); lo, hi = P.min(0), P.max(0); meio = (lo + hi) / 2; desl = np.array([.5 - meio[0] * ESCALA, BASE_ALTA - .004 - lo[1] * ESCALA, .5 - meio[2] * ESCALA])
    for f in faces: f[1] = [(w * ESCALA + desl, uv) for w, uv in f[1]]
    # os pés dele (a origem do modelo) dentro do bloco: é de lá que ele nasce
    print("tamanho", ((hi - lo) * ESCALA).round(3), "origem no bloco", desl.round(4)); return faces, atlas


def caixa(faces, mat, a, b, uv):
    a, b = np.array(a, float), np.array(b, float)
    for f in FACES:
        o, du, dv, n = (np.array(v, float) for v in BASE[f]); c, t = (a + b) / 2, (b - a) / 2
        q = [(c + (o + 2 * i * du + 2 * j * dv) * t, (uv[f][2 if i else 0], uv[f][3 if j else 1])) for i, j in ((0, 0), (0, 1), (1, 1), (1, 0))]
        if np.dot(np.cross(q[1][0] - q[0][0], q[2][0] - q[0][0]), n) < 0: q.reverse()
        faces.append([mat(f) if callable(mat) else mat, q, n])


if __name__ == "__main__":
    faces, atlas = malha(); atlas.save(os.path.join(AQUI, "colorless_statue.png"), optimize=True)
    caixa(faces, lambda f: "topo" if f in ("up", "down") else "lado", (0, 0, 0), (1, BASE_ALTA, 1), {f: (0, 0, 1, 1) if f in ("up", "down") else (0, .5, 1, 1) for f in FACES})
    k = 1 / 16; n = {f: (.375, .375, .625, .625) for f in FACES}
    for i in (3, 8, 13):       # três pepitas cravadas em cada lado da base
        x0, x1, y0, y1 = (i - 1) * k, (i + 1) * k, 3 * k, 5 * k; e = .5 * k
        for a, b in (((x0, y0, -e), (x1, y1, e)), ((x0, y0, 1 - e), (x1, y1, 1 + e)), ((-e, y0, x0), (e, y1, x1)), ((1 - e, y0, x0), (1 + e, y1, x1))): caixa(faces, "pepita", a, b, n)
    v, vt, vn, linhas = {}, {}, {}, []; idx = lambda d, k: d.setdefault(k, len(d) + 1)
    for mat in ("topo", "lado", "pepita", "pedra", *(f"crista{i}" for i in range(7))):
        linhas.append(f"usemtl {mat}")
        for m_, q, nn in faces:
            if m_ == mat: linhas.append("f " + " ".join(f"{idx(v, tuple(np.round(w, 5)))}/{idx(vt, (round(float(s), 5), round(1 - float(t), 5)))}/{idx(vn, tuple(np.round(nn / np.linalg.norm(nn), 4)))}" for w, (s, t) in q))
    with open(os.path.join(ASSETS, "models", "block", "colorless_statue.obj"), "w", encoding="utf-8", newline="\n") as a:
        a.write("# gerado por Recursos/monochromatic/estatua.py\nmtllib colorless_statue.mtl\no estatua\n" + "".join("v %g %g %g\n" % k for k in v) + "".join("vt %g %g\n" % k for k in vt) + "".join("vn %g %g %g\n" % k for k in vn) + "\n".join(linhas) + "\n")
    tex = dict(topo="minecraft:block/smooth_stone", lado="minecraft:block/smooth_stone_slab_side", pepita="ucdm:block/californium_block")
    with open(os.path.join(ASSETS, "models", "block", "colorless_statue.mtl"), "w", encoding="utf-8", newline="\n") as a:
        for mat in ("topo", "lado", "pepita", "pedra", *(f"crista{i}" for i in range(7))): a.write(f"newmtl {mat}\nKd 1 1 1\nmap_Kd {tex.get(mat, 'ucdm:block/colorless_statue')}\n" + (f"forge_TintIndex {mat[-1]}\n" if mat.startswith("crista") else "") + "\n")
    print(len(faces), "faces", len(v), "vértices")
