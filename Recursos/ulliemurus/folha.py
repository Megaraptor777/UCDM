"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import hashlib, os, pickle, sys, tempfile
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
def texturas(m):
    h = hashlib.sha1(pickle.dumps([(c["nome"], np.round(c["c"], 3).tolist(), np.round(c["tam"], 3).tolist(), c["tex"]) for c in m.cubos]) + open(pintura.__file__, "rb").read()).hexdigest()[:16]; a = os.path.join(tempfile.gettempdir(), f"ucdm_ulliemurus_{h}.pkl")
    if os.path.exists(a): return pickle.load(open(a, "rb"))
    T = pintura.pintar(Modelo()); pickle.dump(T, open(a, "wb")); return T
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1]); d[max(0, y):] = (176, 184, 170, 255); f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); a = np.array(f.convert("RGB")).astype(float); return Image.fromarray((255 * (a / 255) ** .75).astype(np.uint8)).resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
def olho(m): return (0, 30, 9) if m.bebe else (0, 41, 6)
if __name__ == "__main__":
    m = Modelo(os.environ.get("TIPO", "adulto")); T = texturas(m); o, saida = sys.argv[1:3]
    if o == "ref":
        q = (285, 255, 1185, 895); ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(), m.cubos), m.cubos)); f = Image.new("RGBA", im.size, (240, 240, 240, 255)); f.alpha_composite(im); a, b = ref.crop(q), f.convert("RGB").crop(q)
        s = Image.new("RGB", (1800, 1280)); s.paste(a, (0, 0)); s.paste(b, (900, 0)); s.paste(Image.blend(a, b, .5), (0, 640)); s.paste(quadro(T, m.cubos, -40, 6, 900, 640, 6.6, olho(m)), (900, 640)); s.save(saida)
    elif o == "modelo": z = float(os.environ.get("ZOOM", 1)); al = tuple(map(float, os.environ["ALVO"].split(","))) if "ALVO" in os.environ else olho(m); junta([quadro(T, m.cubos, *map(float, a.split(":")), 620, 620, 6.4 * z, al) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(300 * z), int(270 * z), 2.35 * z, (0, 42, 0), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
