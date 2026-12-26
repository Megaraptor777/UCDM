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
    if o == "ref":          # cada vista da imagem ao lado da mesma vista do modelo
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); s = Image.new("RGB", (1400, 1440), (221, 221, 221))
        for i, (v, r) in enumerate(dict(perfil=(890, 210, 1590, 930), frente=(1565, 210, 1965, 930)).items()):
            im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), m.cubos), m.cubos)); w = Image.new("RGBA", im.size, (221, 221, 221, 255)); w.alpha_composite(im); x = i * 700; s.paste(ref.crop(r), (x, 0)); s.paste(w.convert("RGB").crop(r), (x, 720))
        s.save(saida)
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")); w = Image.new("RGBA", q.size, (206, 210, 214, 255)); w.alpha_composite(q); w = w.convert("RGB").resize((900, 1200)); s = Image.new("RGB", (1800, 1200)); s.paste(w, (0, 0)); s.paste(quadro(T, m.cubos, -38, 14, 900, 1200, 14.2, (0, 38, 2), 1), (900, 0)); s.save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 600, 620, 7.0, (0, 37, 6)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(330 * z), int(300 * z), 2.9 * z, (0, 33, 0), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
