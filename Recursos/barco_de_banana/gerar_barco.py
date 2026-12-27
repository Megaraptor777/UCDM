"""
O barco e o barco com baú de madeira de bananeira: os do jogo (as texturas do carvalho, da Mojang), com cada tom de madeira trocado pelo da
tábua de bananeira (Recursos/update_032/wood); o baú fica como é. python gerar_barco.py <pasta com oak.png, chest_oak.png, item_oak.png e item_chest_oak.png>
"""
import os, sys
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
TABUA = [(30, 32, 14), (62, 64, 28), (104, 108, 50), (145, 148, 77), (171, 173, 99), (195, 194, 121), (206, 204, 134), (220, 216, 150), (238, 234, 178)]
LUZ = [28, 58, 84, 104, 122, 136, 146, 160, 190]
def tom(c):
    v = .3 * c[0] + .59 * c[1] + .11 * c[2]
    if v <= LUZ[0]: return TABUA[0]
    for i in range(1, len(LUZ)):
        if v <= LUZ[i]: t = (v - LUZ[i - 1]) / (LUZ[i] - LUZ[i - 1]); return tuple(round(a + (b - a) * t) for a, b in zip(TABUA[i - 1], TABUA[i]))
    return TABUA[-1]
def pinta(de, para, fica=lambda x, y, c: False):
    im = Image.open(de).convert("RGBA")
    for y in range(im.height):
        for x in range(im.width):
            c = im.getpixel((x, y))
            if c[3] and not fica(x, y, c): im.putpixel((x, y), tom(c) + (c[3],))
            elif not c[3]: im.putpixel((x, y), (0, 0, 0, 0))
    im.save(os.path.join(AQUI, para))
if __name__ == "__main__":
    p = lambda n: os.path.join(sys.argv[1], n)
    pinta(p("oak.png"), "entity/boat/banana.png"); pinta(p("chest_oak.png"), "entity/chest_boat/banana.png", lambda x, y, c: y >= 58)
    bau = lambda x, y, c: c[0] - c[2] > 90 or (y < 11 and 1 < x < 12 and sum(c[:3]) < 170)          # o laranja e o escuro do baú
    pinta(p("item_oak.png"), "item/banana_boat.png"); pinta(p("item_chest_oak.png"), "item/banana_chest_boat.png", bau)
