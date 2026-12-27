"""
Asas de Flighter: o ícone. Vestidas, elas são as próprias asas do modelo (a animação `worn` de animacoes.py). python Recursos/flighter/gerar_itens.py
"""
import os
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
# a metade esquerda; a direita é o espelho dela
ASAS = """
........
...c....
..cBk...
..kBBk..
.kBbBBkk
.kBdbBBB
kBbmdbbB
kBdmmdbb
kBmdmmdk
kBmmdmmk
kbmmdmdk
kbmdkmk.
kmmk.kk.
kmk...k.
kk......
k......."""
CORES = dict(k="2a1315", c="120b0d", B="a8646a", b="834a4f", m="64343a", d="4a2529")


def grava(nome, metade):
    im = Image.new("RGBA", (16, 16)); ls = metade.strip("\n").split("\n"); assert len(ls) == 16 and all(len(l) == 8 for l in ls)
    for y, l in enumerate(ls):
        for x, c in enumerate(l + l[::-1]):
            if c != ".": im.putpixel((x, y), tuple(int(CORES[c][i:i + 2], 16) for i in (0, 2, 4)) + (255,))
    im.save(os.path.join(AQUI, "itens", nome + ".png")); return im


if __name__ == "__main__": grava("flighter_wings", ASAS)
