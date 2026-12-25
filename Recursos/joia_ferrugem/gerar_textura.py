"""Jóia da Ferrugem (0.68.0): uma gema lapidada cor de âmbar, com as facetas claras em cima e à esquerda, o miolo aceso
e uma crosta de ferrugem subindo pela ponta de baixo. Uso: python Recursos/joia_ferrugem/gerar_textura.py"""
import os
from PIL import Image

CORES = {
    'K': '3a1408', 'k': '5a200c',                                   # contorno (claro em cima, escuro embaixo)
    'a': 'ffd98a', 'b': 'ffb04a', 'c': 'f58a24', 'd': 'dd6a14', 'e': 'b84e0e', 'f': '8f390b',   # facetas, da luz para a sombra
    'W': 'fff6d8',                                                  # brilho
    'r': '7a4a2c', 's': '5e3620', 't': '9a6238',                    # crosta de ferrugem
}
DESENHO = [
    '................',
    '....kkkkkkkk....',
    '...kaabbbbcdk...',
    '..kaWabbbbcddk..',
    '.kbaaWaaabcdddk.',
    '.kbbaabbbcddeek.',
    'kcccbccccdeeeffK',
    '.KcccbbbccdeefK.',
    '.KccdbaabcdeefK.',
    '..KcddbbcdeefK..',
    '..KtddcccdeffK..',
    '...KrtdcdefsK...',
    '....KrrtfsrK....',
    '.....KstrsK.....',
    '......KssK......',
    '.......KK.......',
]
img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
for y, linha in enumerate(DESENHO):
    assert len(linha) == 16, (y, len(linha))
    for x, c in enumerate(linha):
        if c != '.': img.putpixel((x, y), tuple(int(CORES[c][i:i + 2], 16) for i in (0, 2, 4)) + (255,))
img.save(os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'rust_gem.png'))
