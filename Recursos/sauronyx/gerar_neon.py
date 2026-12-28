"""O neon que o Sauronyx (verde) e o Rusted (laranja) cospem: a gota (16x16) e a poça (64x64, quatro quadros um embaixo do outro, 16 pixels por bloco). python gerar_neon.py"""
import math, os
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); N, Q = 64, 4
CORES = dict(sauronyx=("2f7a08", "5cb80e", "68de08", "88f216", "a8fc3c", "e6ffb0"), rusted=("8a2606", "e2430c", "fa5a04", "fc7f0c", "ffab14", "ffe9a8"))
c = lambda h: tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
# a beira da poça: o raio em cada direção, e as gotas soltas em volta (ângulo, distância, raio)
def beira(a): return 24.5 + 2.6 * math.sin(3 * a + .7) + 2.2 * math.sin(5 * a + 2.1) + 1.3 * math.sin(8 * a + .3)
GOTAS = ((.5, 29, 2.2), (1.9, 29.5, 1.6), (2.7, 28.6, 2.6), (4.1, 29, 1.8), (5.3, 28.4, 2.4))
BOLHAS = ((22, 24, 3.4, 0), (40, 20, 2.6, 2), (43, 39, 3.6, 1), (25, 43, 2.8, 3), (33, 31, 2.2, 2))          # x, y, raio e o quadro em que estoura
def poca(cores):
    P = [c(h) for h in cores]; im = np.zeros((N * Q, N, 4), np.uint8)
    for q in range(Q):
        for y in range(N):
            for x in range(N):
                dx, dy = x - N / 2 + .5, y - N / 2 + .5; d, a = math.hypot(dx, dy), math.atan2(dy, dx) % (2 * math.pi); f = beira(a) - d
                if f < 0: f = max(r - math.hypot(dx - b * math.cos(g), dy - b * math.sin(g)) for g, b, r in GOTAS)
                if f < 0: continue
                onda = math.sin(d * .55 - 2 * math.pi * q / Q + 1.2 * math.sin(2 * a)); k = 1 if f < 1.3 else 4 if f < 2.6 else 2 if onda < -.35 else 3
                for bx, by, r, e in BOLHAS:
                    t = (q - e) % Q; b = math.hypot(x + .5 - bx, y + .5 - by)
                    if t == 0: k = 4 if abs(b - r) < .6 else k          # estourou: só o anel
                    elif b < r * t / 3 + .3: k = 5 if x + .5 - bx < 0 and y + .5 - by < 0 and b > r * t / 3 - 1.1 else 4
                im[q * N + y, x] = P[k]
    return Image.fromarray(im)
def gota(cores):
    P = [c(h) for h in cores]; im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            v = math.sin(2 * math.pi * x / 16) + math.sin(2 * math.pi * (y / 16 + .2)) + math.sin(2 * math.pi * (x + y) / 16); im.putpixel((x, y), P[5 if v > 1.9 else 4 if v > .8 else 3 if v > -.4 else 2 if v > -1.7 else 1])
    return im
for n, k in CORES.items(): poca(k).save(os.path.join(AQUI, n + "_puddle.png")); gota(k).save(os.path.join(AQUI, n + "_spit.png"))
