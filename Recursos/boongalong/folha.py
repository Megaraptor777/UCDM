"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import ABERTA, AQUI, Modelo, rot
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def aberta(m):
    """Como na imagem: de boca aberta."""
    R = rot(-ABERTA, 0, 0); o = m.PIVO["mandibula"]; return [dict(c, c=o + R @ (c["c"] - o), M=R @ rot(*c["rot"])) if c["osso"] in ("mandibula", "lingua") else c for c in m.cubos]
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
    cs = aberta(m)
    if o == "ref":          # as quatro vistas da imagem ao lado das do modelo
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); L, A = ref.size; s = Image.new("RGB", (2 * L, 2 * A), "white"); s.paste(ref, (0, 0)); q = Image.new("RGB", (L, A), "white")
        for v, r in dict(cima=(0, 60, 582, 380), baixo=(582, 60, L, 380), perfil=(0, 400, 720, A), frente=(720, 400, L, A)).items():
            im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), cs, T), cs)); w = Image.new("RGBA", im.size, "white"); w.alpha_composite(im); q.paste(w.convert("RGB").crop(r), r[:2])
        s.paste(q, (L, 0)); s.paste(Image.blend(ref, q, .5), (0, A)); s.save(saida)
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")).convert("RGBA"); w = Image.new("RGBA", q.size, (206, 210, 214, 255)); w.alpha_composite(q); w = w.convert("RGB").resize((1100, 844)); s = Image.new("RGB", (2200, 844)); s.paste(w, (0, 0)); s.paste(quadro(T, cs, float(sys.argv[3]) if sys.argv[3:] else -58, float(sys.argv[4]) if sys.argv[4:] else 12, 1100, 844, 14.5, (0, 21, 6), 1), (1100, 0)); s.save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 640, 480, 7.6, (0, 21, 6)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(360 * z), int(230 * z), 3.7 * z, (0, 21, 6), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
