"""Folhas de conferência (COR=vermelha para o Ultravenator). python folha.py ref <saida.png>  |  tres <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import json, os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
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
def camera(v):
    """A câmera de cada vista da imagem, ajustada pelos cantos das peças. As do Ultravenator são as mesmas, 560 pixels acima."""
    d = json.load(open(os.path.join(AQUI, "cameras.json")))[v]; return pintura.Camera(d["di"], d["fr"], (0, 22, -2), d["cx"], d["cy"], d["D"], d["esc"], 2000, 1500 if v == "tres" else 1125)
if __name__ == "__main__":
    cor = os.environ.get("COR", "verde"); m = Modelo(); T = pintura.aceso(*pintura.pintar(m, cor, True)); o, saida = sys.argv[1:3]; vis = [i for i, c in enumerate(m.cubos) if cor == "vermelha" or c["osso"] != "recheio"]; m.cubos = [m.cubos[i] for i in vis]; T = [T[i] for i in vis]
    if o == "ref":          # as vistas da imagem, as do modelo e as duas sobrepostas
        rec = dict(perfil=(340, 600, 1160, 1100), frente=(30, 590, 340, 1090), alto=(1290, 565, 1470, 1115), baixo=(1690, 565, 1880, 1115), tres=(960, 340, 1990, 1220)); quais = sys.argv[3:] or ["perfil"]; qs = []; z = int(os.environ.get("ZOOM", 1))
        for a in quais:
            v, *r = a.split(":"); r = tuple(map(int, r)) or rec[v]; ref = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png" if v == "tres" else "referencia.png")).convert("RGB"); w = Image.new("RGBA", ref.size, (255, 255, 255, 255)); w.alpha_composite(Image.fromarray(pintura.desenha(T, pintura.tracar(camera(v), m.cubos, T), m.cubos))); w = w.convert("RGB")
            r0 = (r[0], r[1] - 560, r[2], r[3] - 560) if cor == "vermelha" and v != "tres" else r; a, b = ref.crop(r0), w.crop(r)
            for c in (a, b, Image.blend(a, b, .5)): qs.append(c.resize((c.width * z, c.height * z), 0))
        n = 3 if len(quais) > 1 else 1 if qs[0].width > 700 else 3; junta(qs, n, saida) if len(quais) == 1 else [junta(qs[3 * i:3 * i + 3], 3, saida[:-4] + f"_{a.split(':')[0]}.png") for i, a in enumerate(quais)]
    else:
        z = float(os.environ.get("ZOOM", 1)); alvo = tuple(map(float, os.environ.get("ALVO", "0,25,0").split(",")))
        if o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 640, 480, 7.4 * z, alvo) for a in sys.argv[3:]], min(4, len(sys.argv[3:])), saida); sys.exit()
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]; w = float(os.environ.get("TAM", 1))
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(330 * w), int(230 * w), 3.0 * z * w, alvo, 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
