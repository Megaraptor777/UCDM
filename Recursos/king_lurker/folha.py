"""Folhas de contato das animações: python folha.py <saida.png> <animação[@vista]> ... (cada linha é uma animação, da esquerda para a direita no tempo)"""
import hashlib, os, pickle, sys, tempfile
import numpy as np
from PIL import Image, ImageDraw
import camera
from modelo import cubos
from pintura import amostrar, pintar
from animacoes import LISTA, pose
VISTAS = dict(lado=(90, 4), frente=(0, 6), tres=(40, 8), tras=(205, 22), direita=(-90, 4), outro=(-40, 8), cima=(0, 75))
_a = os.path.join(tempfile.gettempdir(), "ucdm_king_tex_%s.pkl" % hashlib.sha1(open("pintura.py", "rb").read() + open("modelo.py", "rb").read()).hexdigest()[:12])
if os.path.exists(_a): T = pickle.load(open(_a, "rb"))
else: T = pintar(cubos, amostrar(cubos)); pickle.dump(T, open(_a, "wb"))
N, W, H = 8, 300, 230
if __name__ == "__main__":
    camera.tela(W, H); o = Image.new("RGB", (N * W, H * (len(sys.argv) - 2)), (150, 172, 192)); d = ImageDraw.Draw(o)
    for j, arg in enumerate(sys.argv[2:]):
        nome, _, v = arg.partition("@"); f, dur, modo = LISTA[nome]; g, e = VISTAS[v or "tres"]
        for i in range(N):
            t = dur * i / (N if modo == "loop" else N - 1); cx = camera.posar(pose(nome, t)); camera.mirar(g, e, 420, 900, (0, 27, -3)); q = camera.projeta(np.array([[-60, 0, 0], [60, 0, 0], [0, 0, -60], [0, 0, 60]], float)); im = Image.fromarray(camera.desenha(T, camera.tracar(cx, T), cx)); d.line([(i * W + q[0][0], j * H + q[0][1]), (i * W + q[1][0], j * H + q[1][1])], fill=(90, 110, 90)); d.line([(i * W + q[2][0], j * H + q[2][1]), (i * W + q[3][0], j * H + q[3][1])], fill=(90, 110, 90)); o.paste(im, (i * W, j * H), im); d.text((i * W + 4, j * H + 2), f"{nome} {t:.2f}", fill="black")
    o.save(sys.argv[1])
