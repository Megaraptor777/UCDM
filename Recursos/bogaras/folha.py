"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import hashlib, os, pickle, sys, tempfile
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
def texturas(m):
    h = hashlib.sha1(pickle.dumps([(c["nome"], np.round(c["c"], 3).tolist(), np.round(c["tam"], 3).tolist(), c["tex"]) for c in m.cubos]) + open(pintura.__file__, "rb").read()).hexdigest()[:16]; a = os.path.join(tempfile.gettempdir(), f"ucdm_bogaras_{h}.pkl")
    if os.path.exists(a): return pickle.load(open(a, "rb"))
    T = pintura.pintar(m); pickle.dump(T, open(a, "wb")); return T
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1]); d[max(0, y):] = (176, 184, 170, 255); f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); a = np.array(f.convert("RGB")).astype(float); return Image.fromarray((255 * (a / 255) ** .75).astype(np.uint8)).resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    m = Modelo(); T = texturas(m); o, saida = sys.argv[1:3]
    if o == "ref":
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); g = Modelo(True); im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(), g.cubos), g.cubos)); f = Image.new("RGBA", im.size, (221, 221, 221, 255)); f.alpha_composite(im); s = Image.new("RGB", (1540, 1130))
        for k, q in enumerate((ref, f.convert("RGB"))): s.paste(q.crop((365, 295, 1135, 860)).resize((1540, 1130), Image.LANCZOS).crop((0, 0, 1540, 1130)).resize((1540, 1130)) if False else q.crop((365, 295, 1135, 860)).resize((770 * 2 // 2, 565)), (k * 770, 0))
        x = np.array(ref.crop((365, 295, 1135, 860))).astype(int); y = np.array(f.convert("RGB").crop((365, 295, 1135, 860))).astype(int); s.paste(Image.fromarray(((x + y) // 2).astype(np.uint8)), (0, 565)); s.paste(quadro(T, m.cubos, 40, 14, 770, 565, 8.6, (0, 27, 4)), (770, 565)); s.save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 700, 560, 8.2, (0, 30, 6)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(380 * z), int(270 * z), 3.6 * z, (0, 27, 5), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
