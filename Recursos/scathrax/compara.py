"""Compara o modelo com a imagem: python compara.py <saida.png> <vista> x0 y0 x1 y1 zoom [so_contorno]"""
import sys, numpy as np
from PIL import Image
import camera
from modelo import cubos
v, x0, y0, x1, y1, k = sys.argv[2], *map(int, sys.argv[3:8]); cam = camera.da_imagem(v); ref = np.array(Image.open("referencia.png").convert("RGB"))
_, dono, lado, _ = camera.tracar(cam); D = dono * 6 + lado; e = np.zeros(D.shape, bool); e[:, 1:] |= D[:, 1:] != D[:, :-1]; e[1:] |= D[1:] != D[:-1]
cl = lambda a: (255 * (a / 255) ** .6).astype(np.uint8)
im = np.kron(cl(ref[y0:y1, x0:x1]), np.ones((k, k, 1), np.uint8))
from pintura import FACES
for i, c in enumerate(cubos):
    if c["tipo"] in camera.FURADO: continue
    for f in FACES:
        o, U, V, n = camera.face_mundo(c, f)
        if n @ cam.fr > -1e-6: continue
        q = (cam.projeta(np.array([o, o + U, o + U + V, o + V])) - (x0, y0)) * k
        from PIL import ImageDraw
        I = Image.fromarray(im); ImageDraw.Draw(I).polygon([tuple(p) for p in q], outline=(0, 255, 90) if f in ("north", "south", "west", "east") else (0, 200, 255)); im = np.array(I)
Image.fromarray(im).save(sys.argv[1])
