"""
As texturas do que as habilidades do Kakareko deixam no mundo (client/KakarekoSpellRenderers.java) e a do clone:

  kakareko_spells.png / kakareko_spells_glow.png   o olho da escuridão com as pálpebras, a adaga curvada e o fragmento de sonho
  kakareko_clone.png                               a pele dele com o olho e a carne apagados: só o verdadeiro tem o olho aceso

Cada face é lisa, com uma borda clara e outra escura. Rode com:  python Recursos/kakareko/gerar_textura_das_habilidades.py
"""
import os
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
im, br = Image.new("RGBA", (64, 64), (0, 0, 0, 0)), Image.new("RGBA", (64, 64), (0, 0, 0, 0)); px, gx = im.load(), br.load()


def tom(c, k): return tuple(max(0, min(255, int(v * k))) for v in c) + (255,)
def face(x, y, w, h, c, k, desce=0.0):
    for j in range(h):
        for i in range(w): px[x + i, y + j] = tom(c, k * (1 - desce * j / max(1, h - 1)) * (1.12 if w > 2 and i == 0 else .84 if w > 2 and i == w - 1 else 1))
def caixa(u, v, w, h, d, c, desce=0.0):
    face(u + d, v, w, d, c, 1.12); face(u + d + w, v, w, d, c, .7)
    for x, l, k in ((u, d, .86), (u + d, w, 1.0), (u + d + w, d, .86), (u + 2 * d + w, w, .95)): face(x, v + d, l, h, c, k, desce)
def acende(x, y, c): px[x, y] = gx[x, y] = tom(c, 1)


CARNE, PELE, OSSO, ACO, FIO, LUZ = (96, 14, 18), (52, 48, 54), (206, 196, 176), (74, 70, 82), (150, 146, 162), (236, 242, 255)
caixa(0, 0, 6, 6, 6, CARNE, .2)
IRIS = ["..rr..", ".rRRr.", "rRkkRr", "rRkkRr", ".rRRr.", "..rr.."]      # olha para a frente (face norte)
for j, l in enumerate(IRIS):
    for i, c in enumerate(l):
        if c == "r": acende(6 + i, 6 + j, (190, 16, 20))
        if c == "R": acende(6 + i, 6 + j, (255, 62, 48))
        if c == "k": px[6 + i, 6 + j] = (12, 2, 4, 255)
caixa(0, 12, 7, 4, 7, PELE, -.25); caixa(28, 12, 7, 4, 7, PELE, .25)
for x in range(0, 28): px[x, 22] = tom(CARNE, 1.1); px[28 + x, 19] = tom(CARNE, 1.1)      # a borda da pálpebra é carne viva
caixa(24, 0, 2, 6, 2, PELE, .2); caixa(32, 0, 5, 1, 2, OSSO)
for j in (3, 5): face(24, 2 + j, 8, 1, CARNE, 1)                                          # o cabo enrolado
for u, w, h in ((0, 3, 4), (8, 3, 4), (16, 2, 4), (22, 2, 3), (28, 1, 3)):
    caixa(u, 24, w, h, 1, ACO)
    for y in range(25, 25 + h): px[u + 1, y] = px[u + 2 + 2 * w - 1 + 0, y] = FIO + (255,)       # o fio, do lado de dentro da curva
for u, w, h in ((0, 3, 7), (12, 2, 5)):
    caixa(u, 32, w, h, w, LUZ, .12)
    for y in range(32, 32 + h + w):
        for x in range(u, u + 4 * w):
            if px[x, y][3]: gx[x, y] = tom(px[x, y][:3], .85)
im.save(os.path.join(AQUI, "kakareko_spells.png")); br.save(os.path.join(AQUI, "kakareko_spells_glow.png"))

pele = np.array(Image.open(os.path.join(AQUI, "kakareko.png")).convert("RGBA")); aceso = np.array(Image.open(os.path.join(AQUI, "kakareko_glow.png")).convert("RGBA"))[..., 3] > 0
luz = pele[aceso, :3].mean(-1); pele[aceso, :3] = np.stack([luz * .34, luz * .27, luz * .30], -1).astype(np.uint8)
Image.fromarray(pele).save(os.path.join(AQUI, "kakareko_clone.png"))
