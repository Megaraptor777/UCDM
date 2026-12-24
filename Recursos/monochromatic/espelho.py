"""Textura dos espelhos de luz do Prisma Vivo do Monochromatic (0.57.0).

Gera light_mirror.png nesta pasta (o build a leva para textures/entity): a lâmina de luz em 0,0-32,48, a chapa de ouro da
moldura em 32,0-48,16 e as sete pedras, de 8x8, a partir de 32,16.  Rode com:  python Recursos/monochromatic/espelho.py
"""
import os
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
OURO = [(122, 78, 20), (176, 118, 30), (222, 164, 48), (250, 208, 92), (255, 240, 176)]
PEDRAS = [(232, 48, 60), (244, 124, 28), (244, 200, 44), (88, 210, 58), (68, 220, 246), (42, 108, 232), (174, 60, 255)]

img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
for y in range(48):                      # a lâmina: faixas diagonais regulares, com uma borda clara
    for x in range(32):
        borda = min(x, y, 31 - x, 47 - y)
        faixa = (x + y) % 16
        if borda == 0: cor = (255, 255, 255, 255)
        elif borda == 1: cor = (214, 240, 255, 235)
        elif faixa < 3: cor = (255, 255, 255, 215)
        elif faixa < 5: cor = (226, 246, 255, 190)
        else: cor = (176, 222, 250, 165)
        img.putpixel((x, y), cor)
for y in range(16):                      # o ouro: bisel de fora para dentro
    for x in range(16):
        a, b = min(x, y), min(15 - x, 15 - y)
        cor = OURO[4] if a == 0 and b > 0 else OURO[0] if b == 0 else OURO[3] if a == 1 else OURO[1] if b == 1 else OURO[2]
        img.putpixel((32 + x, y), cor + (255,))
for i, (r, g, b) in enumerate(PEDRAS):   # as pedras, lapidadas
    for y in range(8):
        for x in range(8):
            luz = 0.5 if x in (0, 7) or y in (0, 7) else 1.5 if x + y < 6 else 1.0 if x + y < 9 else 0.75
            img.putpixel((32 + i % 4 * 8 + x, 16 + i // 4 * 8 + y), tuple(min(255, int(c * luz + (30 if luz > 1 else 0))) for c in (r, g, b)) + (255,))
img.save(os.path.join(AQUI, "light_mirror.png"), optimize=True)
