"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import hashlib, os, pickle, sys, tempfile
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
def texturas(m):
    h = hashlib.sha1(pickle.dumps([(c["nome"], np.round(c["c"], 3).tolist(), np.round(c["tam"], 3).tolist(), c["tex"]) for c in m.cubos]) + open(pintura.__file__, "rb").read()).hexdigest()[:16]; a = os.path.join(tempfile.gettempdir(), f"ucdm_terrashark_{h}.pkl")
    if os.path.exists(a): return pickle.load(open(a, "rb"))
    T = pintura.pintar(m); pickle.dump(T, open(a, "wb")); return T
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1]); d[max(0, y):] = (176, 184, 170, 255); f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); a = np.array(f.convert("RGB")).astype(float); return Image.fromarray((255 * (a / 255) ** .9).astype(np.uint8)).resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    m = Modelo(); T = texturas(m); o, saida = sys.argv[1:3]
    if o == "ref":          # a imagem, o modelo na mesma vista, os dois juntos, e de três quartos
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(), m.cubos), m.cubos)); f = Image.new("RGBA", im.size, (221, 221, 221, 255)); f.alpha_composite(im); r = (245, 45, 875, 362); a, b = ref.crop(r), f.convert("RGB").crop(r); s = Image.new("RGB", (1260, 634 + 380))
        s.paste(a, (0, 0)); s.paste(b, (630, 0)); s.paste(Image.fromarray(((np.array(a).astype(int) + np.array(b)) // 2).astype(np.uint8)), (0, 317)); s.paste(quadro(T, m.cubos, -45, 14, 630, 317, 7.4, (0, 16, 4)), (630, 317)); s.paste(ref.crop((305, 380, 840, 740)).resize((565, 380)), (0, 634)); s.paste(quadro(T, m.cubos, -48, 18, 630, 380, 7.6, (0, 16, 2)), (630, 634)); s.save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 620, 420, 7.2, (0, 17, 4)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(330 * z), int(190 * z), 3.9 * z, (0, 16, 5), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
