"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import hashlib, os, pickle, sys, tempfile
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
def texturas(m):
    h = hashlib.sha1(pickle.dumps([(c["nome"], np.round(c["c"], 3).tolist(), np.round(c["tam"], 3).tolist(), c["tex"]) for c in m.cubos]) + open(pintura.__file__, "rb").read()).hexdigest()[:16]; a = os.path.join(tempfile.gettempdir(), f"ucdm_snakarrot_{h}.pkl")
    if os.path.exists(a): return pickle.load(open(a, "rb"))
    T = pintura.pintar(m); pickle.dump(T, open(a, "wb")); return T
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs, T), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1]); d[max(0, y):] = (176, 184, 170, 255); f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); a = np.array(f.convert("RGB")).astype(float); return Image.fromarray((255 * (a / 255) ** .9).astype(np.uint8)).resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    m = Modelo(); T = texturas(m); o, saida = sys.argv[1:3]
    if o == "ref":          # a imagem e o modelo nas mesmas vistas, com o corpo em S como na de cima
        from animacoes import Bicho
        b = Bicho(m); cs = posar(m, b.mostra("imagem", 0)); ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")
        def vista(cam, r, k): im = Image.fromarray(pintura.desenha(T, pintura.tracar(cam, cs, T), cs)); f = Image.new("RGBA", im.size, (255, 255, 255, 255)); f.alpha_composite(im); a, c = ref.crop(r), f.convert("RGB").crop(r); q = Image.new("RGB", (a.size[0] * 2, a.size[1])); q.paste(a, (0, 0)); q.paste(c, (a.size[0], 0)); return q.resize((q.size[0] * k, q.size[1] * k), Image.NEAREST)
        a, c = vista(pintura.de_lado(), (285, 180, 570, 530), 2), vista(pintura.de_frente(), (0, 180, 290, 530), 2); s = Image.new("RGB", (a.size[0] + c.size[0], a.size[1] + 760), "white"); s.paste(a, (0, 0)); s.paste(c, (a.size[0], 0)); t = ref.crop((555, 180, 850, 530)); s.paste(t.resize((640, 760)), (0, 700)); s.paste(quadro(T, cs, -38, 10, 760, 760, 10.2, (0, 29, 12)), (640, 700)); s.paste(quadro(T, cs, 0, 89, 860, 760, 7.5, (0, 20, 32)), (1400, 700)); s.save(saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); z = float(os.environ.get("ZOOM", 1)); Y = float(os.environ.get("ALVO", 24)); L, A = map(int, os.environ.get("TAM", "330x260").split("x")); vs = lambda q: [tuple(map(float, a.split(":"))) for a in q]
        if o == "modelo": junta([quadro(T, posar(m, b.mostra("imagem", 0)), g, e, int(620 * z), int(620 * z), 7.5 * z, (0, Y, 10)) for g, e in vs(sys.argv[3:])], min(3, len(sys.argv[3:])), saida)
        else: t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(L * z), int(A * z), 3.4 * z, (0, Y, 6), 1) for g, e in vs(sys.argv[6:]) for t in np.linspace(t0, t1, n)], n, saida)
