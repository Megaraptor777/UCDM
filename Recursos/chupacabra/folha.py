"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import hashlib, os, pickle, sys, tempfile
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
def texturas(m):
    h = hashlib.sha1(pickle.dumps([(c["nome"], np.round(c["c"], 3).tolist(), np.round(c["tam"], 3).tolist(), c["tex"]) for c in m.cubos]) + open(pintura.__file__, "rb").read()).hexdigest()[:16]; a = os.path.join(tempfile.gettempdir(), f"ucdm_chupacabra_{h}.pkl")
    if os.path.exists(a): return pickle.load(open(a, "rb"))
    T = pintura.pintar(m); pickle.dump(T, open(a, "wb")); return T
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; T = {o: p.tamanho(o) for o in m.PIVO}
    return [dict(c, c=V + R @ (T[c["osso"]] * (c["c"] - m.PIVO[c["osso"]])), M=R @ rot(*c["rot"]), tam=c["tam"] * T[c["osso"]]) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def quadro(T, cs, g, e, L, A, esc, alvo, k=2):
    cam = pintura.girada(g, e, L * k, A * k, esc * k, alvo); im = pintura.desenha(T, pintura.tracar(cam, cs), cs); f = Image.new("RGBA", (L * k, A * k), (206, 210, 214, 255)); d = np.array(f); y = int(cam.projeta((0, 0, 0))[0][1]); d[max(0, y):] = (176, 184, 170, 255); f = Image.fromarray(d); f.alpha_composite(Image.fromarray(im)); a = np.array(f.convert("RGB")).astype(float); return Image.fromarray((255 * (a / 255) ** .75).astype(np.uint8)).resize((L, A), Image.BOX)
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col)))
    for i, q in enumerate(qs): o.paste(q, (i % col * L, i // col * A))
    o.save(saida)
if __name__ == "__main__":
    m = Modelo(); T = texturas(m); o, saida = sys.argv[1:3]
    if o == "ref":
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); s = Image.new("RGB", (1650, 840)); x = 0
        for v, (x0, x1) in dict(S=(240, 845), F=(25, 235), B=(850, 1070)).items():
            im = Image.fromarray(pintura.desenha(T, pintura.tracar(pintura.da_imagem(v), m.cubos), m.cubos)); f = Image.new("RGBA", im.size, (255, 255, 255, 255)); f.alpha_composite(im)
            for k, q in enumerate((ref, f.convert("RGB"))): q = q.crop((x0, 170, x1, 590)); s.paste(q, (x + (k * q.width if v != "S" else 0), k * 420 if v == "S" else 0 if v == "F" else 420))
            x += 610 if v == "S" else 0
        s.save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 620, 480, 9.5, (0, 18, 0)) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); z = float(os.environ.get("ZOOM", 1)); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]
        junta([quadro(T, posar(m, b.pose(o, t)), g, e, int(340 * z), int(250 * z), 4.5 * z, (0, 18, 0), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
