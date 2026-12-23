"""Texturas dos blocos das construcoes dos mobs: os doces da casa do MM (biscoito, glace e bengala doce), as teias congelada
e em brasa e o veneno do Giga Lurker (animado). So padroes regulares, sem ruido.

Rode da raiz do projeto: python Recursos/estruturas/gerar_texturas.py
"""
import math
import os
from PIL import Image

SAIDA = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'block')
N = 16


def cor(h):
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def pintar(nome, f):
    im = Image.new('RGBA', (N, N))
    for x in range(N):
        for y in range(N):
            im.putpixel((x, y), cor(f(x, y)))
    im.save(os.path.join(SAIDA, nome + '.png'))


def biscoito(x, y):
    """Placas de biscoito de 16x8 desencontradas, com borda tostada e furinhos."""
    fila = y // 8
    px, py = (x + 8 * fila) % 16, y % 8
    if py == 7 or px == 15:
        return '6E3B1A'                                  # emenda
    if py == 0 or px == 0:
        return 'C98146'                                  # borda clara em cima e a esquerda
    if py == 6 or px == 14:
        return '94552A'
    if (px, py) in ((3, 3), (7, 3), (11, 3)):
        return '8A4D25'
    return 'B06A35' if (px + py) % 4 else 'B87340'


CONFEITOS = {(2, 3): 'F0567A', (3, 3): 'F0567A', (10, 1): '4FC3E8', (10, 2): '4FC3E8', (6, 7): 'F6C945', (7, 7): 'F6C945',
             (13, 6): '7BD06A', (13, 7): '7BD06A', (2, 11): 'A674E0', (2, 12): 'A674E0', (9, 12): 'F0567A', (10, 12): 'F0567A',
             (14, 14): 'F6C945', (15, 14): 'F6C945', (6, 15): '4FC3E8', (6, 14): '4FC3E8'}


def glace(x, y):
    if (x, y) in CONFEITOS:
        return CONFEITOS[x, y]
    if (x, y - 1) in CONFEITOS:
        return 'E3D3DE'                                  # sombra do confeito
    return ('FFFFFF', 'FBF4F9', 'F6ECF3', 'FBF4F9')[(x + y * 3) // 4 % 4]


def bengala(x, y):
    """Listras diagonais que continuam no bloco de cima e no do lado."""
    d = (x + y) % 16
    claro = 1 if 3 <= x <= 5 else -1 if x >= 13 or x == 0 else 0      # brilho e volta do cilindro
    if d < 8:
        return {1: 'F0525B', 0: 'D62D3A', -1: 'AE1F2D'}[claro] if d not in (0, 7) else 'B92434'
    return {1: 'FFFFFF', 0: 'F7F0F0', -1: 'DCCFD2'}[claro]


def topo_da_bengala(x, y):
    """Fatias de vermelho e branco em volta do centro."""
    dx, dy = x - 7.5, y - 7.5
    r = max(abs(dx), abs(dy))
    if r > 7:
        return 'AE1F2D' if (x + y) % 16 < 8 else 'DCCFD2'
    giro = (math.atan2(dy, dx) / (2 * math.pi) + math.hypot(dx, dy) * 0.03) * 4 % 1
    return 'D62D3A' if giro < 0.5 else 'F7F0F0'


def teia(fio, brilho, no):
    """Uma teia redonda: oito fios a partir do centro e tres voltas, com um brilho em cada cruzamento."""
    im = Image.new('RGBA', (N, N))
    c = 7.5
    pontos = {}
    for k in range(8):
        a = math.pi / 4 * k
        for i in range(0, 48):
            r = i / 4
            x, y = round(c + math.cos(a) * r), round(c + math.sin(a) * r)
            pontos[x, y] = fio
    for r in (2.6, 5.0, 7.4):
        for k in range(8):
            a, b = math.pi / 4 * k, math.pi / 4 * (k + 1)
            p, q = ((c + math.cos(t) * r, c + math.sin(t) * r) for t in (a, b))
            for i in range(17):
                t = i / 16
                puxa = 1 - 0.18 * math.sin(math.pi * t)          # o fio cede para o centro
                x, y = ((p[j] + (q[j] - p[j]) * t - c) * puxa + c for j in (0, 1))
                pontos.setdefault((round(x), round(y)), brilho)
            pontos[round(p[0]), round(p[1])] = no
    for (x, y), h in pontos.items():
        if 0 <= x < N and 0 <= y < N:
            im.putpixel((x, y), cor(h))
    return im


BOLHAS = ((3, 4, 0), (12, 13, 3), (8, 9, 6))        # x, y e o quadro em que comeca


def veneno(q, quadros=8):
    """Ondas diagonais que andam um ciclo por volta da animacao, e bolhas que crescem e estouram."""
    im = Image.new('RGBA', (N, N))
    tons = ('57A315', '62B418', '6DC11D', '62B418')
    for x in range(N):
        for y in range(N):
            f = (x + y + 1.4 * math.sin(2 * math.pi * (x - y) / 16) + 16 * q / quadros) % 16
            im.putpixel((x, y), cor(tons[int(f // 4)])[:3] + (225,))
    for bx, by, inicio in BOLHAS:
        idade = (q - inicio) % quadros
        r = {0: 0, 1: 1, 2: 1, 3: 2, 4: 2, 5: 2}.get(idade)
        if r is None:
            continue
        for dx in range(-r, r + 1):
            for dy in range(-r, r + 1):
                d = math.hypot(dx, dy)
                if d <= r + 0.3:
                    borda = d > r - 0.7
                    if idade == 5 and not borda:
                        continue                         # estourou: fica so o anel
                    h = 'D6FF7A' if (dx, dy) == (-(r > 1), -(r > 1)) else 'A8EC45' if borda else '8ADB30'
                    im.putpixel(((bx + dx) % N, (by + dy) % N), cor(h)[:3] + (240,))
    return im


if __name__ == '__main__':
    os.makedirs(SAIDA, exist_ok=True)
    pintar('gingerbread_block', biscoito)
    pintar('icing_block', glace)
    pintar('candy_cane_block', bengala)
    pintar('candy_cane_block_top', topo_da_bengala)
    teia('A9DDF5', '7FC4EC', 'FFFFFF').save(os.path.join(SAIDA, 'frozen_web.png'))
    teia('FF9A2E', 'E0541A', 'FFE07A').save(os.path.join(SAIDA, 'ember_web.png'))
    tira = Image.new('RGBA', (N, N * 8))
    for q in range(8):
        tira.paste(veneno(q), (0, N * q))
    tira.save(os.path.join(SAIDA, 'venom.png'))
