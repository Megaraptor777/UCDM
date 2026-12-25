"""Desenha o modelo ao lado da imagem de referência, para conferir medidas e pintura: python ver.py <prefixo> [voltas]"""
import os, sys
import numpy as np
from PIL import Image
import camera
from modelo import cubos
from pintura import amostrar, pintar
AQUI = os.path.dirname(os.path.abspath(__file__)); SAI = sys.argv[1]; FUNDO = (220, 221, 220, 255)
def quadro(T, cx=cubos): return Image.alpha_composite(Image.new("RGBA", (camera.L, camera.A), FUNDO), Image.fromarray(camera.desenha(T, camera.tracar(cx, T), cx))).convert("RGB")
if __name__ == "__main__":
    T = pintar(cubos, amostrar(cubos))
    if len(sys.argv) < 3:
        r = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); cx = camera.virados(); o = Image.new("RGB", (1344, 1200), FUNDO[:3]); o.paste(r.crop((0, 100, 1344, 700)), (0, 0)); z = Image.new("RGB", (1500, 1500), FUNDO[:3])
        for v, (x0, x1) in dict(F=(0, 330), L=(318, 690), C=(690, 990), T=(1000, 1344)).items(): camera.vista(v); q = quadro(T, cx); o.paste(q.crop((x0, 100, x1, 700)), (x0, 600)); (v in "FL") and [z.paste(im.crop(b).resize((750, 750), 0), (k * 750, 750 * (v == "L"))) for k, im in enumerate((r, q)) for b in [dict(F=(60, 100, 310, 350), L=(315, 105, 665, 455))[v]]]
        o.save(SAI + "_igual.png"); z.save(SAI + "_perto.png")
    else:
        camera.tela(800, 700); o = Image.new("RGB", (2400, 1400))
        for k, (g, e) in enumerate(((0, 0), (90, 0), (180, 10), (40, -25), (215, 30), (0, 80))): camera.mirar(g, e, 420, 2500); o.paste(quadro(T), (k % 3 * 800, k // 3 * 700))
        o.save(SAI + "_voltas.png")
