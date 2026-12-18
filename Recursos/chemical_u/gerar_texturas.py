"""Chemical U Update: texturas do Upscale, do Quimico U e do icone da Transcendencia Cosmica.
Padroes regulares, sem ruido. Rode da raiz do projeto: python Recursos/chemical_u/gerar_texturas.py"""
import os
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
os.makedirs(os.path.join(AQUI, 'itens'), exist_ok=True)
os.makedirs(os.path.join(AQUI, 'efeito'), exist_ok=True)

ROXO_ESCURO = (38, 12, 58, 255)     # contorno
ROXO = (74, 26, 110, 255)           # escama
ROXO_MEDIO = (112, 48, 158, 255)    # borda de cada placa
LILAS = (176, 120, 230, 255)        # brilho
ROSA = (232, 170, 255, 255)         # brilho forte
DOURADO = (244, 212, 60, 255)


def upscale():
    """Uma escama maior que as outras (ocupa quase todo o quadro), roxa-escura, com placas em fileiras regulares."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = im.load()
    larguras = {1: 4, 2: 8, 3: 10, 4: 12, 5: 14, 6: 14, 7: 14, 8: 14, 9: 14, 10: 12, 11: 12, 12: 10, 13: 8, 14: 4}
    for y, w in larguras.items():
        x0 = 8 - w // 2
        for x in range(x0, x0 + w):
            px[x, y] = ROXO
    # placas: fileiras de arcos que se alternam como telhas
    for y in range(3, 14):
        linha = (y - 3) % 3
        for x in range(16):
            if px[x, y][3] == 0:
                continue
            desloc = 0 if ((y - 3) // 3) % 2 == 0 else 2
            if linha == 2 and (x + desloc) % 4 != 1:
                px[x, y] = ROXO_MEDIO
            if linha == 0 and (x + desloc) % 4 == 1:
                px[x, y] = LILAS
    # contorno
    cheio = [[px[x, y][3] > 0 for y in range(16)] for x in range(16)]
    for x in range(16):
        for y in range(16):
            if not cheio[x][y]:
                continue
            borda = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or not cheio[x + dx][y + dy] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            if borda:
                px[x, y] = ROXO_ESCURO
    # brilho no topo e o nucleo dourado das quatro escamas que a formam
    for x, y in ((6, 2), (7, 2), (5, 3), (4, 4)):
        px[x, y] = ROSA
    for x, y in ((7, 7), (8, 7), (7, 8), (8, 8)):
        px[x, y] = DOURADO
    px[7, 7] = (255, 240, 150, 255)
    im.save(os.path.join(AQUI, 'itens', 'upscale.png'))


def chemical_u():
    """Um frasco redondo e grosso, rolha escura, liquido roxo com estrelas em grade e um U claro no meio."""
    im = Image.new('RGBA', (16, 16), (0, 0, 0, 0)); px = im.load()
    VIDRO = (210, 220, 235, 255); VIDRO_ESC = (120, 130, 150, 255)
    ROLHA = (92, 60, 34, 255); ROLHA_C = (140, 98, 58, 255)
    for x in range(6, 10):
        px[x, 1] = ROLHA_C; px[x, 2] = ROLHA
    for y in (3, 4):
        px[6, y] = VIDRO_ESC; px[9, y] = VIDRO_ESC
        px[7, y] = VIDRO; px[8, y] = VIDRO
    corpo = {5: (4, 11), 6: (3, 12), 7: (2, 13), 8: (2, 13), 9: (2, 13), 10: (2, 13), 11: (2, 13), 12: (3, 12), 13: (4, 11), 14: (5, 10)}
    for y, (a, b) in corpo.items():
        for x in range(a, b + 1):
            px[x, y] = VIDRO_ESC if x in (a, b) or y in (5, 14) else (ROXO if y >= 7 else VIDRO)
    for y in range(7, 14):
        for x in range(corpo[y][0] + 1, corpo[y][1]):
            if (x + y) % 4 == 0 and y % 2 == 1:
                px[x, y] = LILAS
    for x, y in ((6, 8), (6, 9), (6, 10), (7, 11), (8, 11), (9, 10), (9, 9), (9, 8)):   # o U
        px[x, y] = ROSA
    px[4, 6] = (255, 255, 255, 255); px[3, 8] = (255, 255, 255, 255)
    im.save(os.path.join(AQUI, 'itens', 'chemical_u.png'))


def transcendencia():
    """Icone 18x18: um anel roxo com quatro pontas de estrela e o centro dourado."""
    im = Image.new('RGBA', (18, 18), (0, 0, 0, 0)); px = im.load()
    c = 8.5
    for x in range(18):
        for y in range(18):
            d = ((x - c) ** 2 + (y - c) ** 2) ** 0.5
            if 5.2 <= d <= 7.2:
                px[x, y] = ROXO_ESCURO if d > 6.6 or d < 5.6 else ROXO_MEDIO
    for i in range(0, 9):
        for x, y in ((8, i), (9, i), (8, 17 - i), (9, 17 - i), (i, 8), (i, 9), (17 - i, 8), (17 - i, 9)):
            if i <= 3:
                px[x, y] = LILAS if i < 2 else ROSA
    for x in range(7, 11):
        for y in range(7, 11):
            px[x, y] = DOURADO
    px[8, 8] = (255, 245, 190, 255)
    im.save(os.path.join(AQUI, 'efeito', 'cosmic_transcendence.png'))


upscale(); chemical_u(); transcendencia()
print('ok')
