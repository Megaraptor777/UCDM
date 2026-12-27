"""Folhas de conferência. python folha.py ref <saida.png>  |  tres <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys
import numpy as np
from PIL import Image
import pintura
from animacoes import Bicho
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
    m = Modelo(); T = pintura.pintar(m); o, saida = sys.argv[1:3]; vis = range(len(m.cubos)) if o in Bicho.VOA + ("takeoff", "land") else nu(m); m.cubos = [m.cubos[i] for i in vis]; T = [T[i] for i in vis]
    if o == "ref":          # as vistas de frente e de perfil da imagem ao lado das do modelo
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); qs = []; z = int(os.environ.get("ZOOM", 1))
        rec = dict(frente=(20, 80, 560, 1040), perfil=(580, 80, 960, 1040), alto=(1010, 320, 1395, 760), baixo=(1500, 280, 1980, 860)); quais = sys.argv[3:] or ["frente", "perfil"]
        for a in quais:
            v, *r = a.split(":"); r = tuple(map(int, r)) or rec[v]; im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), m.cubos), m.cubos)); w = Image.new("RGBA", im.size, (255, 255, 255, 255)); w.alpha_composite(im); w = w.convert("RGB")
            for q in (ref, w, Image.blend(ref, w, .5)): c = q.crop(r); qs.append(c.resize((c.width * z, c.height * z), 0))
        s = Image.new("RGB", (sum(q.width for q in qs) + 6 * len(qs), max(q.height for q in qs)), "red"); x = 0
        for q in qs: s.paste(q, (x, 0)); x += q.width + 6
        s.save(saida)
    elif o == "tres":
        q = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png")).convert("RGB").resize((750, 1000)); s = Image.new("RGB", (1500, 1000)); s.paste(q, (0, 0))
        g, e = map(float, (sys.argv[3] if len(sys.argv) > 3 else "-35:8").split(":")); s.paste(quadro(T, m.cubos, g, e, 750, 1000, 6.3, (0, 68, 0)), (750, 0)); s.save(saida)
    else:
        z = float(os.environ.get("ZOOM", 1)); alvo = tuple(map(float, os.environ.get("ALVO", "0,68,0").split(",")))
        if o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 520, 720, 4.6 * z, alvo) for a in sys.argv[3:]], min(4, len(sys.argv[3:])), saida); sys.exit()
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]; w = float(os.environ.get("TAM", 1))
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(230 * w), int(290 * w), 1.75 * z * w, alvo, 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
