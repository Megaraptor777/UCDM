"""O ícone do efeito Salamandra: só a vela do Boongalong para fora da lava, como quando ele está de emboscada. python gerar_itens.py"""
import os
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
SALAMANDRA = """
.........k........
........kdk.......
.....k..kdk..k....
....kdk.kdkkkdk...
....kdkkdadkkdk...
....kdkdakadkdk...
..k.kdkdakadkdk.k.
.kdkkakaakaakakkdk
.kddkakabkbakakddk
.kdakbkabkbakbkadk
.kdakbkbbkbbkbkadk
.kdabbkbbkbbkbbadk
wllwwlllwwlllwwllw
lyylllyylllyylllyy
yooyyyooyyyooyyyoo
ooroooorooooroooor
.orroorrooorroorr.
...rrrrrrrrrrrr...
"""
CORES = dict(k=(92, 10, 36), d=(204, 30, 80), a=(226, 82, 74), b=(246, 160, 96), w=(255, 246, 190), l=(255, 214, 92), y=(255, 168, 40), o=(240, 108, 22), r=(196, 58, 14))
ls = SALAMANDRA.strip().splitlines(); assert len(ls) == 18 and all(len(l) == 18 for l in ls), [len(l) for l in ls]; im = Image.new("RGBA", (18, 18)); os.makedirs(os.path.join(AQUI, "itens"), exist_ok=True)
[im.putpixel((x, y), (*CORES[c], 255)) for y, l in enumerate(ls) for x, c in enumerate(l) if c != "."]; im.save(os.path.join(AQUI, "itens", "salamander.png"))
