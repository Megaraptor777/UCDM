"""Contornos do modelo sobre a imagem, para acertar medidas: python ver.py <saida.png> <vista> x0 y0 x1 y1 zoom [parte do nome ...]"""
import os, sys
os.environ.setdefault("SEM_SEPARAR", "1")
import numpy as np
from PIL import Image, ImageDraw
import camera
from modelo import cubos
from pintura import FACES
def desenha(saida, v, x0, y0, x1, y1, k, so=()):
    cam = camera.da_imagem(v); ref = Image.open("referencia2.png" if v == "tres" else "referencia.png").convert("RGB").crop((x0, y0, x1, y1)); im = Image.eval(ref, lambda a: int(255 * (a / 255) ** .6)).resize(((x1 - x0) * k, (y1 - y0) * k), 0); d = ImageDraw.Draw(im)
    for i, c in enumerate(cubos):
        if so and not any(s in c["nome"] for s in so): continue
        cor = [(0, 255, 90), (0, 200, 255), (255, 80, 220), (255, 230, 0), (255, 120, 40)][i % 5]
        for f in FACES:
            o, U, V, n = camera.face_mundo(c, f)
            if n @ (cam.fr if v != "tres" else o + U / 2 + V / 2 - cam.olho) > -1e-6: continue
            q = (cam.projeta(np.array([o, o + U, o + U + V, o + V])) - (x0, y0)) * k; d.polygon([tuple(a) for a in q], outline=cor)
    im.save(saida)
if __name__ == "__main__": desenha(sys.argv[1], sys.argv[2], *map(int, sys.argv[3:8]), sys.argv[8:])
