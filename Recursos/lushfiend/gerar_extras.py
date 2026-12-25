"""Lushfiend: o troféu e o rabisco do Bestiário Torto, acertados com o modelo novo (a flor do pescoço tem miolo verde).

- ../lushfiend_flower.png: a Flor do Lushfiend, com o miolo da juba dele;
- ../bossbar_lushfiend.png: só o miolo da flor do emblema muda de cor;
- ../boss_guide.png, célula 6 (coluna 2, linha 1): um dinossauro corcunda, com placas nas costas e uma flor enorme no pescoço, e
  um bonequinho com uma tesoura.
Só padrões regulares, nunca ruído. Rode com:  python Recursos/lushfiend/gerar_extras.py
"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__)); UP = os.path.join(HERE, "..")
def recolore(nome, x0, y0, x1, y1):
    """O amarelo do miolo vira o verde da flor do modelo, o claro mais claro que o escuro."""
    im = Image.open(os.path.join(UP, nome)).convert("RGBA"); p = im.load()
    for x in range(x0, x1):
        for y in range(y0, y1):
            r, g, b, a = p[x, y]
            if a and r > 200 and g > 190 and b < 240 and r - b > 40: p[x, y] = (178, 255, 120, a) if b > 150 else (96, 214, 52, a)
    im.save(os.path.join(UP, nome))
recolore("lushfiend_flower.png", 0, 0, 16, 16); recolore("bossbar_lushfiend.png", 92, 0, 119, 14)

atlas = Image.open(os.path.join(UP, "boss_guide.png")).convert("RGBA"); d = ImageDraw.Draw(atlas)
ox, oy = 192, 64
d.rectangle([ox, oy, ox + 95, oy + 63], fill=(0, 0, 0, 0))
K, S, M, P, G, Y = (20, 20, 20, 255), (120, 120, 132, 255), (74, 150, 52, 255), (232, 96, 206, 255), (96, 214, 52, 255), (235, 214, 60, 255)
def L(pts, c=K, w=1): d.line([(ox + x, oy + y) for x, y in pts], fill=c, width=w)
def poly(pts, f): d.polygon([(ox + x, oy + y) for x, y in pts], fill=f, outline=K)
poly([(2, 52), (18, 40), (30, 22), (44, 16), (54, 22), (54, 38), (44, 46), (28, 46), (14, 52)], S)              # corpo e cauda
for x, y in ((8, 44), (16, 37), (22, 28), (30, 18), (38, 12)): poly([(x, y + 5), (x + 1, y - 7), (x + 9, y + 2)], M)   # placas
for x in (28, 42): L([(x, 45), (x - 2, 61), (x + 5, 61)], K, 2)                                                    # pernas
L([(48, 32), (58, 40), (56, 46)], K, 2); L([(58, 40), (61, 45)]); L([(58, 40), (64, 42)])                          # braço e garras
import math
for k in range(8):                                                                                                 # a flor
    a = k * math.pi / 4; x, y = 53 + 11 * math.cos(a), 20 + 11 * math.sin(a)
    d.ellipse([ox + x - 5, oy + y - 5, ox + x + 5, oy + y + 5], fill=P, outline=K)
poly([(48, 12), (62, 10), (74, 18), (74, 25), (60, 28), (48, 26)], S); L([(60, 23), (74, 22)])                     # cabeça e boca
d.rectangle([ox + 61, oy + 14, ox + 64, oy + 17], fill=Y, outline=K)                                               # olho
d.rectangle([ox + 47, oy + 33, ox + 51, oy + 37], fill=G, outline=K)                                               # a gema do peito
d.ellipse([ox + 80, oy + 44, ox + 86, oy + 50], outline=K); L([(83, 50), (83, 57), (80, 62)]); L([(83, 57), (86, 62)]); L([(83, 52), (77, 48)]); L([(83, 52), (88, 50)])
L([(77, 48), (72, 44)]); L([(77, 48), (71, 48)])                                                                   # a tesoura
atlas.save(os.path.join(UP, "boss_guide.png"))
