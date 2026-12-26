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
    if o == "ref":          # cada vista da imagem ao lado da mesma vista do modelo, e as duas de três quartos
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); s = Image.new("RGB", (1960, 2160), (221, 221, 221)); y = 0
        for v, r in dict(perfil=(980, 70, 1960, 490), frente=(20, 70, 1000, 490), cima=(20, 560, 1000, 1060), baixo=(980, 560, 1960, 1060)).items():
            im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), m.cubos), m.cubos)); f = Image.new("RGBA", im.size, (221, 221, 221, 255)); f.alpha_composite(im); s.paste(ref.crop(r), (0, y)); s.paste(f.convert("RGB").crop(r), (980, y)); y += r[3] - r[1]
        s.crop((0, 0, 1960, y)).save(saida)
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")); w = Image.new("RGBA", q.size, (206, 210, 214, 255)); w.alpha_composite(q); w = w.convert("RGB").resize((1000, 560)); s = Image.new("RGB", (1000, 1120)); s.paste(w, (0, 0)); s.paste(quadro(T, m.cubos, 55, 16, 1000, 560, 12.6, (-1, 12.5, -2), 2), (0, 560)); s.save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 700, 460, 9.0, (0, 13, 0)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(330 * z), int(220 * z), 4.0 * z, (0, 12, -2), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
