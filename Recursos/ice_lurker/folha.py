"""Folhas de conferência. python folha.py ref <saida.png>  |  tres <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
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
    """A câmera de cada vista da imagem: as quatro de lado são retas (ler_imagem.py); a de três quartos foi ajustada pelo contorno (camera.json)."""
    if v != "tres": from ler_imagem import vista; return vista(v)
    g, e, x, y, z, cx, cy, D, esc = json.load(open(os.path.join(AQUI, "camera.json"))); g, e = np.radians([g, e]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); return pintura.Camera(di / np.linalg.norm(di), fr, (x, y, z), cx, cy, D, esc, 2000, 1625)
if __name__ == "__main__":
    m = Modelo(); T, B = pintura.pintar(m); o, saida = sys.argv[1:3]; vis = [i for i, c in enumerate(m.cubos) if c["tipo"] != "palpebra" or "PISCA" in os.environ]; m.cubos = [m.cubos[i] for i in vis]; T = [T[i] for i in vis]
    if o == "ref":          # as vistas da imagem, as do modelo e as duas sobrepostas
        from ler_imagem import vista
        rec = dict(perfil=(1070, 110, 1940, 580), frente=(210, 110, 790, 580), cima=(90, 650, 950, 1050), baixo=(1070, 650, 1930, 1050), tres=(0, 90, 2000, 1625)); quais = sys.argv[3:] or ["perfil"]; z = float(os.environ.get("ZOOM", 1))
        for a in quais:
            v, *r = a.split(":"); r = tuple(map(int, r)) or rec[v]; ref = Image.open(os.path.join(AQUI, "referencia_tres_quartos.png" if v == "tres" else "referencia.png")).convert("RGBA"); fundo = Image.new("RGBA", ref.size, (255, 255, 255, 255)); fundo.alpha_composite(ref); ref = fundo.convert("RGB"); cam = camera(v); w = Image.new("RGBA", ref.size, (255, 255, 255, 255)); w.alpha_composite(Image.fromarray(pintura.desenha(T, pintura.tracar(cam, m.cubos, T), m.cubos))); w = w.convert("RGB")
            A, C = ref.crop(r), w.crop(r); qs = [c.resize((int(c.width * z), int(c.height * z)), 0 if z >= 1 else Image.BOX) for c in (A, C, Image.blend(A, C, .5))]; junta(qs, 1 if v != "tres" else 3, saida if len(quais) == 1 else saida[:-4] + f"_{v}.png")
    else:
        z = float(os.environ.get("ZOOM", 1)); alvo = tuple(map(float, os.environ.get("ALVO", "0,28,5").split(",")))
        if o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 640, 560, 6.6 * z, alvo) for a in sys.argv[3:]], min(4, len(sys.argv[3:])), saida); sys.exit()
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]; w = float(os.environ.get("TAM", 1))
        junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(330 * w), int(280 * w), 3.0 * z * w, alvo, 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
