"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import hashlib, os, pickle, sys, tempfile
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
def texturas(m):
    h = hashlib.sha1(pickle.dumps([(c["nome"], np.round(c["c"], 3).tolist(), np.round(c["tam"], 3).tolist(), c["tex"]) for c in m.cubos]) + open(pintura.__file__, "rb").read() + open(os.path.join(AQUI, "peles.py"), "rb").read() + open(os.path.join(AQUI, "modelo.py"), "rb").read()).hexdigest()[:16]; a = os.path.join(tempfile.gettempdir(), f"ucdm_speedon_{h}.pkl")
    if os.path.exists(a): return pickle.load(open(a, "rb"))
    T = pintura.pintar(m); pickle.dump(T, open(a, "wb")); return T
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    escondidos = p.escondidos(); T = {o: T[o] * (o not in escondidos) + 1e-4 * (o in escondidos) for o in T}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs, T), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1]); d[max(0, y):] = (176, 184, 170, 255); f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); a = np.array(f.convert("RGB")).astype(float); return Image.fromarray((255 * (a / 255) ** .9).astype(np.uint8)).resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    m = Modelo(); T = texturas(m); o, saida = sys.argv[1:3]
    b = [i for i, c in enumerate(m.cubos) if not c["nome"].split("_e")[0].split("_d")[0].startswith("arco") or "_a" in c["nome"]]; parado, TP = [m.cubos[i] for i in b], [T[i] for i in b]          # dos dois desenhos de cada arco, um
    if o == "ref":          # a imagem, o modelo na mesma vista, os dois juntos, e de três quartos
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); im = Image.fromarray(pintura.desenha(TP, pintura.tracar(pintura.da_imagem(), parado, TP), parado)); f = Image.new("RGBA", im.size, (221, 221, 221, 255)); f.alpha_composite(im); r = (95, 585, 1010, 1082); a, b = ref.crop(r), f.convert("RGB").crop(r); s = Image.new("RGB", (1830, 994 + 700))
        s.paste(a, (0, 0)); s.paste(b, (915, 0)); s.paste(Image.fromarray(((np.array(a).astype(int) + np.array(b)) // 2).astype(np.uint8)), (0, 497)); s.paste(quadro(TP, parado, 0, 2, 915, 497, 8.0, (0, 27, 4)), (915, 497)); q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")); w = Image.new("RGBA", q.size, (206, 210, 214, 255)); w.alpha_composite(q); s.paste(w.convert("RGB").resize((915, 630)), (0, 994)); s.paste(quadro(TP, parado, -40, 18, 915, 700, 9.4, (0, 27, 6), 2), (915, 994)); s.save(saida)
    elif o == "modelo": junta([quadro(TP, parado, *map(float, a.split(":")), 700, 520, 6.6, (0, 26, 5)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(330 * z), int(220 * z), 2.9 * z, (0, 26, 4), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
