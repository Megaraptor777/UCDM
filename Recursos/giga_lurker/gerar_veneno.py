"""O veneno do Giga Lurker: a bola que ele cospe (32x32) e a poça (112x112, quatro quadros um embaixo do outro, 16 pixels por bloco). python gerar_veneno.py"""
import math, os
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); N, Q, B = 112, 4, 32
P = [tuple(bytes.fromhex(h)) + (255,) for h in ("1c3308", "2f540c", "457a11", "5f9d18", "82c424", "c4ee74")]
def beira(a): return 44.5 + 3.4 * math.sin(3 * a + .4) + 2.8 * math.sin(5 * a + 1.3) + 1.8 * math.sin(9 * a + .6)
GOTAS = ((.35, 53, 2.6), (1.3, 52, 3.2), (2.2, 53, 2.2), (3.4, 52, 2.8), (4.5, 53, 2.4), (5.6, 52, 3))
BOLHAS = ((36, 40, 5.4, 0), (70, 32, 4.2, 2), (78, 66, 5.6, 1), (42, 76, 4.6, 3), (58, 56, 3.6, 2), (28, 60, 3.4, 1), (60, 86, 3.8, 0))          # x, y, raio e o quadro em que estoura
def poca():
    im = np.zeros((N * Q, N, 4), np.uint8)
    for q in range(Q):
        for y in range(N):
            for x in range(N):
                dx, dy = x - N / 2 + .5, y - N / 2 + .5; d, a = math.hypot(dx, dy), math.atan2(dy, dx) % (2 * math.pi); f = beira(a) - d
                if f < 0: f = max(r - math.hypot(dx - b * math.cos(g), dy - b * math.sin(g)) for g, b, r in GOTAS)
                if f < 0: continue
                onda = math.sin(d * .34 - 2 * math.pi * q / Q + 1.3 * math.sin(2 * a)); k = 0 if f < 1.5 else 1 if f < 3 else 2 if onda < -.3 else 3
                for bx, by, r, e in BOLHAS:
                    t = (q - e) % Q; b = math.hypot(x + .5 - bx, y + .5 - by)
                    if t == 0: k = 4 if abs(b - r) < .7 else k          # estourou: só o anel
                    elif b < r * t / 3 + .3: k = 5 if x + .5 < bx and y + .5 < by and b > r * t / 3 - 1.6 else 4
                im[q * N + y, x] = P[k]
    return Image.fromarray(im)
def bola():
    im = Image.new("RGBA", (B, B)); w = 2 * math.pi / B
    for y in range(B):
        for x in range(B):
            v = math.sin(w * x) + math.sin(w * y + 1.2) + math.sin(w * (x + y)) + .8 * math.sin(w * (2 * x - y) + .7); im.putpixel((x, y), P[5 if v > 2.7 else 4 if v > 1.4 else 3 if v > -.3 else 2 if v > -1.9 else 1])
    return im
poca().save(os.path.join(AQUI, "venom_pool.png")); bola().save(os.path.join(AQUI, "venom_ball.png"))
