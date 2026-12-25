"""Folhas de conferência. python folha.py modelo <saida.png> [guinada:altura ...]  |  python folha.py ref <saida.png>  |  python folha.py <anim> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys, pickle, tempfile, hashlib
import numpy as np
from PIL import Image
import camera, pintura
from modelo import cubos
def texturas():
    h = hashlib.sha1(pickle.dumps([(c["nome"], np.round(c["c"], 3).tolist(), np.round(c["tam"], 3).tolist(), c["tex"]) for c in cubos]) + open(pintura.__file__, "rb").read()).hexdigest()[:16]; a = os.path.join(tempfile.gettempdir(), f"ucdm_scathrax_tex_{h}.pkl")
    if os.path.exists(a): return pickle.load(open(a, "rb"))
    T = pintura.pintar(cubos); pickle.dump(T, open(a, "wb")); return T
def quadro(T, cs, g, e, L=520, A=620, esc=4.4, alvo=(0, 58, 0), k=2):
    cam = camera.girada(g, e, L * k, A * k, esc * k, alvo); im = camera.desenha(T, camera.tracar(cam, cs, T), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); f.alpha_composite(Image.fromarray(im)); a = np.array(f.convert("RGB")).astype(float); return Image.fromarray((255 * (a / 255) ** .8).astype(np.uint8)).resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; lin = -(-len(qs) // col); o = Image.new("RGB", (L * col, A * lin))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    T = texturas(); m, saida = sys.argv[1:3]
    if m == "ref":
        ref = Image.open(os.path.join(pintura.AQUI, "referencia.png")).convert("RGB"); qs = []
        for v in camera.VISTAS: cam = camera.da_imagem(v); im = Image.fromarray(camera.desenha(T, camera.tracar(cam, texturas=T))); x0, x1 = camera.VISTAS[v][3]; f = Image.new("RGBA", im.size, (218, 220, 218, 255)); f.alpha_composite(im); qs += [ref.crop((x0, 50, x1, 1085)), f.convert("RGB").crop((x0, 50, x1, 1085))]
        o = Image.new("RGB", (sum(q.width for q in qs), 1035)); x = 0
        for q in qs: o.paste(q, (x, 0)); x += q.width
        o.save(saida)
    elif m == "modelo": junta([quadro(T, cubos, *map(float, a.split(":"))) for a in (sys.argv[3:] or ["25:12", "90:5", "155:12", "180:5"])], min(4, max(1, len(sys.argv[3:]) or 4)), saida)
    else:
        from animacoes import pose
        t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, camera.posar(pose(m, t)), g, e, 290, 360, 2.35, (0, 62, 0), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
