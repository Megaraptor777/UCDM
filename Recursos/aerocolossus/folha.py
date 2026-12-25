"""Folhas de contato das animações: python folha.py <saida.png> <animação[@lado]> ... (cada linha é uma animação, da esquerda para a direita no tempo)"""
import sys
import numpy as np
from PIL import Image, ImageDraw
import camera
from modelo import cubos
from pintura import amostrar, pintar
from animacoes import LISTA
VISTAS = dict(lado=(90, 4), frente=(0, 6), tres=(40, 8), tras=(205, 22), direita=(-90, 4), baixo=(30, -22), cima=(0, 75))
import os, pickle, tempfile, hashlib
_a = os.path.join(tempfile.gettempdir(), "ucdm_aero_tex_%s.pkl" % hashlib.sha1(open("pintura.py", "rb").read() + open("modelo.py", "rb").read()).hexdigest()[:12])
if os.path.exists(_a): T = pickle.load(open(_a, "rb"))
else: T = pintar(cubos, amostrar(cubos)[0]); pickle.dump(T, open(_a, "wb"))
N, W, H = 7, 330, 250
if __name__ == "__main__":
    camera.tela(W, H); o = Image.new("RGB", (N * W, H * (len(sys.argv) - 2)), (72, 112, 152)); d = ImageDraw.Draw(o)
    for j, arg in enumerate(sys.argv[2:]):
        nome, _, v = arg.partition("@"); f, dur, modo = LISTA[nome]; g, e = VISTAS[v or "tres"]
        for i in range(N):
            t = dur * i / (N if modo == "loop" else N - 1); cx, peles = camera.posar(f(t).resolve()); camera.mirar(g, e, 420, 700); im = Image.fromarray(camera.desenha(T, camera.tracar(cx, peles), cx)); o.paste(im, (i * W, j * H), im); d.text((i * W + 4, j * H + 2), f"{nome} {t:.2f}", fill="white")
    o.save(sys.argv[1])
