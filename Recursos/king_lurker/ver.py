"""Desenha o modelo ao lado da imagem de referência, para conferir medidas e pintura: python ver.py <prefixo> [voltas]"""
import os, sys
import numpy as np
from PIL import Image
import camera
from modelo import cubos
from pintura import amostrar, pintar
AQUI = os.path.dirname(os.path.abspath(__file__)); FUNDO = (196, 204, 222, 255)
def quadro(T, cx=cubos): return Image.alpha_composite(Image.new("RGBA", (camera.L, camera.A), FUNDO), Image.fromarray(camera.desenha(T, camera.tracar(cx, T), cx))).convert("RGB")
def claro(im): return Image.fromarray((255 * (np.array(im) / 255) ** .7).astype(np.uint8))
if __name__ == "__main__":
    SAI = sys.argv[1]; T = pintar(cubos, amostrar(cubos))
    if len(sys.argv) < 3:
        r = Image.open(os.path.join(AQUI, "referencia.png")); r = Image.alpha_composite(Image.new("RGBA", r.size, FUNDO), r).convert("RGB"); camera.imagem(); q = quadro(T); o = Image.new("RGB", (2000, 2984)); o.paste(r, (0, 0)); o.paste(q, (0, 1492)); claro(o.resize((1100, 1641), 1)).save(SAI + "_igual.png")
        z = Image.new("RGB", (1600, 1500))
        for k, b in enumerate(((0, 0, 800, 480), (440, 840, 1240, 1240))):
            for j, im in enumerate((r, q)): z.paste(im.crop(b).resize((800, int(800 * (b[3] - b[1]) / 800)), 1), (j * 800, k * 500))
        claro(z.crop((0, 0, 1600, 900))).save(SAI + "_perto.png")
    else:
        camera.tela(800, 600); o = Image.new("RGB", (2400, 1200))
        for k, (g, e) in enumerate(((0, 0), (90, 0), (180, 10), (-40, 15), (215, 30), (0, 80))): camera.mirar(g, e, 420, 1900); o.paste(quadro(T), (k % 3 * 800, k // 3 * 600))
        claro(o).save(SAI + "_voltas.png")
