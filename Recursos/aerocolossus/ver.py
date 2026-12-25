"""Desenha o modelo ao lado da imagem de referência, para conferir medidas e pintura: python ver.py <prefixo> [volta]"""
import os, sys
import numpy as np
from PIL import Image
import camera
from modelo import cubos
from pintura import amostrar, pintar
AQUI = os.path.dirname(os.path.abspath(__file__)); SAI = sys.argv[1]; FUNDO = (72, 112, 152, 255)
def quadro(T, cx=cubos): return Image.alpha_composite(Image.new("RGBA", (camera.L, camera.A), FUNDO), Image.fromarray(camera.desenha(T, camera.tracar(cx), cx))).convert("RGB")
if __name__ == "__main__":
    T = pintar(cubos, amostrar(cubos)[0])
    if len(sys.argv) < 3:
        camera.vista(); a = quadro(T, camera.virados()); r = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGBA"); r = Image.alpha_composite(Image.new("RGBA", r.size, FUNDO), r).convert("RGB")
        o = Image.new("RGB", (1439, 1344)); o.paste(r, (0, 0)); o.paste(a, (0, 672)); o.save(SAI + "_igual.png"); z = Image.new("RGB", (1440, 1840))
        for k, im in enumerate((r, a)): z.paste(im.crop((230, 0, 710, 460)).resize((960, 920), 0), (0, 920 * k)); z.paste(im.crop((500, 330, 740, 672)).resize((480, 684), 0), (960, 920 * k))
        z.save(SAI + "_perto.png")
    else:
        camera.tela(1000, 640); o = Image.new("RGB", (2000, 1920))
        for k, (g, e) in enumerate(((0, 0), (90, 0), (180, 10), (40, -25), (215, 30), (0, 80))): camera.mirar(g, e, 420, 1900); o.paste(quadro(T), (k % 2 * 1000, k // 2 * 640))
        o.save(SAI + "_voltas.png")
