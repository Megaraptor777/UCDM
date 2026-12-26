"""Os ícones da Carne de Ulliemurus, crua e assada: um corte grosso do pescoço, com o osso redondo no meio e a borda de pele. python gerar_itens.py"""
import os
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
DESENHO = """
................
.....ssssss.....
...sPffffffPs...
..sPfMMMMMMfPs..
..sfMLLMMMMMfs..
.sPfMLMOOMMMfPt.
.sfMMMOooOMMMft.
.sfMMMOohOMMMft.
.sfMMMMOOMMmMft.
.tPfMMMMMMmmfPt.
..tfMMmMMmmMft..
..kPfMMmmMMfPk..
..kkPffffffPkk..
...kkkttttkkk...
.....kkkkkk.....
................
"""
# contorno claro e escuro da pele, pele, gordura, carne clara e escura, osso e tutano
CORES = dict(crua=dict(s=(134, 62, 24), t=(116, 50, 20), k=(74, 30, 14), P=(190, 100, 36), f=(240, 206, 178), M=(206, 74, 66), L=(226, 104, 92), m=(172, 52, 50), O=(238, 226, 200), o=(214, 190, 156), h=(150, 60, 56)),
             assada=dict(s=(98, 48, 22), t=(82, 38, 18), k=(52, 24, 12), P=(140, 74, 30), f=(206, 152, 92), M=(150, 84, 44), L=(178, 106, 58), m=(120, 62, 32), O=(232, 214, 178), o=(200, 170, 128), h=(104, 58, 38)))
for tipo, nome in (("crua", "ulliemurus_meat"), ("assada", "cooked_ulliemurus_meat")):
    im = Image.new("RGBA", (16, 16)); [im.putpixel((x, y), (*CORES[tipo][c], 255)) for y, l in enumerate(DESENHO.strip().splitlines()) for x, c in enumerate(l) if c != "."]
    if tipo == "assada": [im.putpixel(p, (84, 40, 20, 255)) for p in ((5, 10), (6, 9), (4, 11), (10, 3), (9, 4), (8, 5), (11, 7), (10, 8), (9, 9), (8, 10), (7, 11), (4, 6), (5, 5), (6, 4), (7, 3))]          # as marcas da grelha
    im.save(os.path.join(AQUI, "itens", nome + ".png"))
