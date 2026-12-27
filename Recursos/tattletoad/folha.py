"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, PEGA, Modelo, nu, rot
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
    if o == "ref":          # as vistas de frente e de perfil da imagem ao lado das do modelo
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); q = Image.new("RGB", ref.size, (214, 214, 214)); vis = nu(m); cs = [m.cubos[i] for i in vis]; Tv = [T[i] for i in vis]
        for v, r in dict(frente=(0, 0, 360, 694), perfil=(365, 0, 600, 694)).items(): im = Image.fromarray(pintura.desenha(Tv, pintura.tracar(pintura.da_imagem(v), cs), cs)); w = Image.new("RGBA", im.size, (214, 214, 214, 255)); w.alpha_composite(im); q.paste(w.convert("RGB").crop(r), r[:2])
        s = Image.new("RGB", (1800, 694)); [s.paste(x.crop((0, 0, 600, 694)), (600 * k, 0)) for k, x in enumerate((ref, q, Image.blend(ref, q, .5)))]; s.save(saida)
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")).convert("RGBA"); w = Image.new("RGBA", q.size, (206, 210, 214, 255)); w.alpha_composite(q); w = w.convert("RGB").resize((479, 1000)); s = Image.new("RGB", (1200, 1000)); s.paste(w, (0, 0)); vis = nu(m); s.paste(quadro([T[i] for i in vis], [m.cubos[i] for i in vis], float(sys.argv[3]) if sys.argv[3:] else -32, float(sys.argv[4]) if sys.argv[4:] else 14, 720, 1000, 18.6, (0, 25, 0), 1), (480, 0)); s.save(saida)
    else:
        roupa = os.environ.get("ROUPA"); vis = nu(m, roupa, bool(os.environ.get("PISCA"))); m.cubos = [m.cubos[i] for i in vis]; T = [T[i] for i in vis]
        if o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 420, 560, 9.6, (0, 26, 0)) for a in sys.argv[3:]], min(4, len(sys.argv[3:])), saida); sys.exit()
        from animacoes import Bicho
        if os.environ.get("ARMA"):          # um cabo e uma lâmina na mão, para ver por onde passam
            for n, a, b_ in (("cabo", -3, 3), ("lamina", 3, 17)): m.cubos.append(dict(m.cubos[0], nome=n, osso="mao_d", c=np.array(PEGA, float) + (0, 0, -(a + b_) / 2), rot=(0, 0, 0), tam=np.array((.7, 1.0 + 1.4 * (a > 0), b_ - a)))); T.append({f: np.full((1, 1, 4), 150 + 60 * (a > 0), np.uint8) | np.array((0, 0, 0, 255), np.uint8) for f in pintura.FACES})
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(230 * z), int(250 * z), 3.9 * z, (0, 25, 0), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
