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
    if o == "ref":          # as quatro vistas da imagem ao lado das do modelo
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); q = Image.new("RGB", ref.size, (214, 215, 217))
        for v, r in dict(frente=(60, 370, 370, 850), perfil=(380, 370, 1245, 850), cima=(1250, 120, 1520, 1050), baixo=(1600, 120, 1900, 1050)).items():
            im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), m.cubos), m.cubos)); w = Image.new("RGBA", im.size, (214, 215, 217, 255)); w.alpha_composite(im); q.paste(w.convert("RGB").crop(r), r[:2])
        s = Image.new("RGB", (ref.width, 1500), (214, 215, 217)); s.paste(ref.crop((0, 370, 2000, 850)), (0, 0)); s.paste(q.crop((0, 370, 2000, 850)), (0, 490)); s.paste(Image.blend(ref, q, .5).crop((0, 370, 2000, 850)), (0, 980)); s.save(saida); u = Image.new("RGB", (1300, 930)); u.paste(ref.crop((1250, 120, 1900, 1050)), (0, 0)); u.paste(q.crop((1250, 120, 1900, 1050)), (650, 0)); u.save(saida.replace(".png", "_cima.png"))
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")).convert("RGBA"); w = Image.new("RGBA", q.size, (206, 210, 214, 255)); w.alpha_composite(q); w = w.convert("RGB").resize((1150, 886)); s = Image.new("RGB", (2300, 886)); s.paste(w, (0, 0)); s.paste(quadro(T, m.cubos, float(sys.argv[3]) if sys.argv[3:] else -40, float(sys.argv[4]) if sys.argv[4:] else 10, 1150, 886, 27, (0, 14, -2), 1), (1150, 0)); s.save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 600, 460, 10.5, (0, 15, 6)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(330 * z), int(220 * z), 4.6 * z, (0, 14, 6), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
