"""Desenha o modelo ao lado das imagens de referência, para conferir medidas e pintura."""
import os, sys
import numpy as np
from PIL import Image
import camera
from modelo import cubos, rot
from pintura import amostrar, pintar, luz, BASE
AQUI = os.path.dirname(os.path.abspath(__file__)); R1 = os.path.join(AQUI, "referencia.png"); R2 = os.path.join(AQUI, "referencia_vistas.png")
SAI = sys.argv[1]
T, pal = pintar(cubos, amostrar(cubos, R2)); L = lambda i, f: luz(rot(*cubos[i]["rot"]) @ np.array(BASE[f][3], float))
def quadro(cam, cx=cubos): return Image.alpha_composite(Image.new("RGBA", (cam.L, cam.A), (255, 255, 255, 255)), Image.fromarray(camera.desenha(cam, T, camera.tracar(cam, cx), L))).convert("RGB")
if __name__ == "__main__":
    ims = {v: quadro(camera.vista(v)) for v in (("perspectiva", "lado", "frente", "topo", "tras") if len(sys.argv) < 3 else ("perspectiva",))}; ref = Image.open(R2).convert("RGB")
    f = Image.new("RGB", (1344, 1512), "white"); f.paste(Image.alpha_composite(Image.new("RGBA", (1344, 756), "white"), Image.open(R1).convert("RGBA")).convert("RGB"), (0, 0)); f.paste(ims["perspectiva"], (0, 756)); f.save(SAI + "_persp.png")
    z = Image.new("RGB", (1590, 1980)); z.paste(f.crop((70, 20, 600, 350)).resize((1590, 990), 0), (0, 0)); z.paste(f.crop((70, 776, 600, 1106)).resize((1590, 990), 0), (0, 990)); z.save(SAI + "_cabeca.png")
    if len(sys.argv) > 2: sys.exit()
    g = Image.new("RGB", (1344, 1512), "white"); g.paste(ref, (0, 0))
    for v, (a, b, c, d) in dict(frente=(40, 230, 232, 535), lado=(232, 240, 908, 535), tras=(908, 230, 1090, 535), topo=(1110, 30, 1310, 730)).items(): g.paste(ims[v].crop((a, b, c, d)), (a, b + 756))
    g.save(SAI + "_vistas.png"); o = Image.new("RGB", (2200, 1440), "white")
    for k, (gu, al) in enumerate(((28, 8), (135, 14), (0, 4), (-50, -12))): o.paste(quadro(camera.olhando(gu, al)), (k % 2 * 1100, k // 2 * 720))
    for n, cam, cx in (("lado_zoom", camera.vista("lado"), (232, 240, 600, 535)),):
        z = Image.new("RGB", (1472, 2360)); z.paste(ref.crop(cx).resize((1472, 1180), 0), (0, 0)); z.paste(ims["lado"].crop(cx).resize((1472, 1180), 0), (0, 1180)); z.save(SAI + "_zoom.png")
    o.save(SAI + "_voltas.png"); print({k: v.round().astype(int).tolist() for k, v in pal.items()})
