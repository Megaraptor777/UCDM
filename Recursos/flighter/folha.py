"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs, T), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1])
    if e > -5: d[max(0, y):] = (176, 184, 170, 255)
    f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); return f.convert("RGB").resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    m = Modelo(); T = pintura.pintar(m); o, saida = sys.argv[1:3]
    if o == "ref":          # as duas vistas da imagem ao lado das do modelo
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); L, H = ref.size; q = Image.new("RGB", (L, 376), "white"); ref = ref.crop((0, 0, L, 376)); s = Image.new("RGB", (L, 3 * 376), "white"); s.paste(ref, (0, 0))
        for v, r in dict(frente=(0, 0, 672, 376), perfil=(672, 0, L, 376)).items():
            cs = m.PRONTO; im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), cs, T), cs)); w = Image.new("RGBA", im.size, "white"); w.alpha_composite(im); q.paste(w.convert("RGB").crop(r), r[:2])
        s.paste(q, (0, 376)); s.paste(Image.blend(ref, q, .5), (0, 752)); s.resize((L * 3 // 2, 3 * 376 * 3 // 2)).save(saida)
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")).convert("RGBA"); w = Image.new("RGBA", q.size, (206, 210, 214, 255)); w.alpha_composite(q); w = w.convert("RGB").resize((1122, 1000)); s = Image.new("RGB", (2300, 1000)); s.paste(w, (0, 0)); s.paste(quadro(T, m.PRONTO, float(sys.argv[3]) if sys.argv[3:] else 35, float(sys.argv[4]) if sys.argv[4:] else 10, 1150, 1000, 19.0, (0, 24, 0), 1), (1150, 0)); s.save(saida)
    elif o == "modelo": junta([quadro(T, m.PRONTO, *map(float, a.split(":")), 640, 480, 8.0, (0, 23, 0)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(300 * z), int(230 * z), float(os.environ.get("PERTO", 3.7)) * z, (0, float(os.environ.get("ALTO", 24)), -2), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
