"""Folhas de conferência. python folha.py ref <saida.png>  |  tres <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, nu, rot
FUNDO = (206, 210, 214, 255)
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs, T), cs); f = Image.new("RGBA", (L * k, A * k), FUNDO); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1])
    if e > -5: d[max(0, y):] = (176, 184, 170, 255)
    f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); return f.convert("RGB").resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    m = Modelo(); T = pintura.pintar(m); o, saida = sys.argv[1:3]; vis = nu(m, bool(os.environ.get("CEGO"))); m.cubos = [m.cubos[i] for i in vis]; T = [T[i] for i in vis]
    if o == "ref":          # as vistas de frente e de perfil da imagem ao lado das do modelo
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); s = Image.new("RGB", (1560, 1120), "white")
        for j, (v, r) in enumerate(dict(frente=(10, 130, 375, 665), perfil=(372, 130, 770, 665)).items()):
            im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), m.cubos), m.cubos)); w = Image.new("RGBA", im.size, (255, 255, 255, 255)); w.alpha_composite(im); w = w.convert("RGB"); a, b = ref.crop(r), w.crop(r); x = 0
            for q in (a, b, Image.blend(a, b, .5)): s.paste(q, (x, j * 555)); x += 400
        s.save(saida)
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")).convert("RGBA"); w = Image.new("RGBA", q.size, FUNDO); w.alpha_composite(q); w = w.convert("RGB").resize((825, 1100)); s = Image.new("RGB", (1650, 1100)); s.paste(w, (0, 0))
        g, e = map(float, (sys.argv[3] if len(sys.argv) > 3 else "-29:12").split(":")); s.paste(quadro(T, m.cubos, g, e, 825, 1100, 7.9, (-3, 55, 6)), (825, 0)); s.save(saida)
    else:
        z = float(os.environ.get("ZOOM", 1)); alvo = tuple(map(float, os.environ.get("ALVO", "0,56,8").split(",")))
        if o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 520, 620, 4.3 * z, alvo) for a in sys.argv[3:]], min(4, len(sys.argv[3:])), saida); sys.exit()
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]; w = float(os.environ.get("TAM", 1))
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(270 * w), int(280 * w), 1.75 * z * w, alvo, 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
