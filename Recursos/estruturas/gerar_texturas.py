"""Texturas dos blocos das construcoes dos mobs: os doces da casa do MM (biscoito, glace e bengala doce), as teias congelada
e em brasa e o veneno do Giga Lurker (animado). Da leva 3: o cristal verde dos Megaloraptors, o neon (animado) dos
Sauronyx, a couraca fossilizada dos Ankers e o vidro derretido (animado) da Shogalla. E os ovos de monstro, inteiros e com as
duas fases de rachadura. Da leva 4: o molho de pimenta e o vinho (animados), a parreira, o morango gigante e a bobina eletrica
(animada). So padroes regulares, sem ruido.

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


# --- leva 3 ---
def cristal(x, y):
    """Facetas largas em losango (duas por bloco), cada uma com quatro lados de tons diferentes e as arestas claras."""
    a, b = (x + y) % 16 - 8, (x - y) % 16 - 8            # a cresce para baixo a direita, b para cima a direita
    if a == -8 or b == -8:
        return 'C9FFD0' if a == -8 else '7DF58E'
    if a == 7 or b == 7:
        return '148A34'
    if a == b or a == -b - 1:
        return '4FE067' if a < 0 else '1C9C3F'
    return ('3BD960' if b > 0 else '2CC653') if a < -abs(b) or a < 0 and abs(b) < -a else '178F3A' if a > abs(b) else '22B048' if b > 0 else '1FA544'


def drusa():
    """Tres prismas que saem do mesmo pe: o do meio reto, os dos lados inclinados; metade clara, metade na sombra."""
    im = Image.new('RGBA', (N, N))
    for cx, altura, inclina, meio in ((3.0, 8, -0.22, 1.5), (12.4, 9, 0.24, 1.5), (7.5, 14, 0.0, 2.5)):
        for k in range(altura):
            y = 15 - k
            largura = meio * min(1, (altura - k) / 4)      # a ponta afina
            c = cx + inclina * k
            for x in range(N):
                d = x - c
                if abs(d) <= largura:
                    h = 'E4FFE8' if abs(d + largura * 0.45) < 0.5 and k > 1 else '5BEB72' if d < 0 else '1FA845' if d < largura - 0.9 else '117A2E'
                    im.putpixel((x, y), cor(h))
    return im


# --- os ovos dos monstros: a cor de cada um, com o desenho da pele dele ---
def tom(h, x):
    """A volta da casca: mais clara a esquerda, mais escura nas beiras."""
    k = (0.74, 0.86, 0.96, 1.05, 1.12, 1.14, 1.1, 1.05, 1.0, 0.97, 0.93, 0.89, 0.85, 0.8, 0.74, 0.68)[x]
    return ''.join('%02X' % min(255, int(int(h[i:i + 2], 16) * k)) for i in (0, 2, 4))


def ovo_de_megaloraptor(x, y):
    return tom('1E7A25' if x % 5 == 2 else '39C93B', x)


def ovo_de_sauronyx(x, y):
    """Pintas de neon em diagonal, cada uma com o seu halo."""
    dx, dy = (x + 4 * (y // 4 % 2) + 6) % 8, y % 4
    if dx in (3, 4) and dy in (1, 2):
        return 'B8FF9A' if (dx, dy) == (3, 1) else '00F000'
    return tom('2E8F35' if dx in (2, 5) and dy in (1, 2) or dx in (3, 4) else '3F7A43', x)


def ovo_de_giga_lurker(x, y):
    """Verde-escuro com faixas vermelhas em volta e os olhos amarelos entre elas."""
    f = y % 8
    if f in (2, 3):
        return tom('A81414' if f == 2 else '7E0C0C', x)
    if f == 6 and x % 4 == 1:
        return 'F2E21A'
    return tom('2C5F40' if f in (4, 5, 6) else '244D33', x)


def ovo_de_ice_lurker(x, y):
    dx, dy = (x + 2 * (y // 4 % 2)) % 4, y % 4
    return 'F2FFFD' if (dx, dy) == (1, 1) else tom('8AD6CE' if (dx, dy) in ((0, 1), (2, 1), (1, 0), (1, 2)) else '6CB8B0', x)


def ovo_de_fire_lurker(x, y):
    """Casca preta e vermelha com veios de brasa em ziguezague."""
    f = (y + abs(x % 8 - 4)) % 8
    return 'FFB02E' if f == 0 else 'F0500E' if f == 1 else tom('8C0B0B' if f < 5 else '4A0505', x)


def ovo_de_boongalong(x, y):
    f = (y - abs(x % 8 - 4)) % 8
    return tom('FFC9D6' if f == 0 else 'C00542' if f in (4, 5) else 'F01464', x)


RACHADURA = [[(4, 6), (5, 7), (6, 6), (7, 7), (8, 8), (9, 7), (7, 8), (7, 9)],
             [(1, 5), (2, 6), (3, 5), (9, 6), (10, 5), (11, 6), (12, 7), (13, 6), (14, 7), (6, 10), (7, 11), (8, 12), (5, 5), (5, 4), (6, 3), (11, 8), (11, 9), (12, 10)]]


def ovo(nome, f):
    for fase in range(3):
        abertas = {p for linha in RACHADURA[:fase] for p in linha}
        pintar(nome + '_egg' + ('_%d' % fase if fase else ''),
               lambda x, y: '140E0A' if (x, y) in abertas else tom(f(x, y), 4) if (x, y - 1) in abertas else f(x, y))


def neon(q, quadros=8):
    """Aneis que saem do meio e somem na borda; a poca emenda com as vizinhas porque tudo repete de 16 em 16."""
    im = Image.new('RGBA', (N, N))
    tons = ('00C21A', '00DB1E', '00F024', '5CFF5C')
    for x in range(N):
        for y in range(N):
            v = math.sin(2 * math.pi * (x / 16 - q / quadros)) + math.sin(2 * math.pi * (y / 16 + q / quadros)) + math.sin(2 * math.pi * ((x + y) / 16 + q / quadros))
            h = 'D8FFC8' if v > 2.35 else tons[min(3, int((v + 3) / 5.4 * 4))]
            im.putpixel((x, y), cor(h)[:3] + (225,))
    return im


def couraca(x, y):
    """Placas osseas ovais em fileiras desencontradas, com quilha no meio e sulco escuro em volta."""
    fila = y // 8
    px, py = (x + 4 * fila) % 8 - 3.5, y % 8 - 3.5
    d = math.hypot(px / 3.6, py / 3.7)
    if d > 1.06:
        return '6B5F4A'
    if d > 0.86:
        return '948667' if px + py > 0 else 'B5A683'
    if abs(px) < 1 and py < 2.5:
        return 'F1E7CB' if px < 0 else 'C9BA95'          # a quilha
    return 'DCCFAC' if px + py < 0 else 'C0B18B'


def vidro_derretido(q, quadros=8):
    """Veios claros que escorrem devagar numa massa laranja."""
    im = Image.new('RGBA', (N, N))
    for x in range(N):
        for y in range(N):
            f = (y - 16 * q / quadros + 2.4 * math.sin(2 * math.pi * x / 16) + 1.2 * math.sin(4 * math.pi * x / 16 + 2 * math.pi * q / quadros)) % 16
            h = 'FFF3B0' if f < 1.3 else 'FFD34D' if f < 3 else 'FFA526' if f < 6 else 'F57A14' if f < 10 else 'E0590C' if f < 14 else 'FFA526'
            im.putpixel((x, y), cor(h))
    return im


# --- leva 4 ---
def caldo(tons, brilho, alfa):
    """Redemoinhos lentos: duas ondas cruzadas que repetem de 16 em 16."""
    def quadro(q, quadros=8):
        im = Image.new('RGBA', (N, N))
        t = 2 * math.pi * q / quadros
        for x in range(N):
            for y in range(N):
                a, b = 2 * math.pi * x / 16, 2 * math.pi * y / 16
                v = math.sin(a + 1.2 * math.sin(b + t)) + math.sin(b + 1.2 * math.sin(a - t))
                h = brilho if v > 1.72 else tons[min(3, int((v + 2) / 3.72 * 4))]
                im.putpixel((x, y), cor(h)[:3] + (alfa,))
        return im
    return quadro


def molho(q):
    """O caldo vermelho com sementes amarelas que boiam no lugar."""
    im = caldo(('9E1408', 'BE1E0C', 'D62A10', 'E63C16'), 'FF7A2E', 245)(q)
    for i, (x, y) in enumerate(((2, 3), (10, 1), (6, 8), (13, 10), (3, 13), (9, 14))):
        s = (q + i) % 8 // 4                             # sobem e descem um pixel
        im.putpixel((x, (y + s) % N), cor('FFD84A'))
        im.putpixel((x + 1, (y + s) % N), cor('E8A81E'))
    return im


def parreira():
    """Folhas em losango, com vaos, e dois cachos de uva pendurados."""
    im = Image.new('RGBA', (N, N))
    for x in range(N):
        for y in range(N):
            px, py = (x + 4 * (y // 4 % 2)) % 8, y % 4
            d = abs(px - 3.5) + abs(py - 1.5) * 1.6
            if d < 3.9:
                im.putpixel((x, y), cor('2E5B1C' if d > 3 else '7DB548' if px in (3, 4) else '56902F' if px < 4 else '437A26'))
            elif (x + 5 * y) % 8:
                im.putpixel((x, y), cor('24491A'))         # as folhas de tras, com poucos vaos
    for cx, cy in ((4, 3), (12, 7)):
        for fila, largura in enumerate((5, 5, 4, 3, 2, 1)):
            for k in range(largura):
                x, y = cx - largura // 2 + k, cy + fila
                h = 'C79BEB' if (k + fila) % 2 == 0 and k == 0 else '8A45C4' if (k + fila) % 2 == 0 else '5E2391'
                im.putpixel((x % N, y % N), cor(h))
        im.putpixel((cx, cy - 1), cor('6B4A22'))
    return im


def morango_gigante(x, y):
    """Casca vermelha com sementes amarelas em fileiras desencontradas, cada uma na sua covinha."""
    px, py = (x + 4 * (y // 8)) % 8, y % 8
    if px == 3 and py in (2, 3, 4):
        return ('FFF08A', 'F6CF3E', 'D79A22')[py - 2]
    if px in (2, 4) and py in (2, 3, 4) or px == 3 and py in (1, 5):
        return 'A3121E'
    return 'F0444A' if py == 6 and px in (2, 3, 4) else 'D92632' if (px + py) % 8 < 5 else 'CB1D2B'


def bobina(q, quadros=4):
    """Voltas de cobre em volta de um nucleo escuro, e um arco azul que salta entre elas."""
    im = Image.new('RGBA', (N, N))
    luz = (0.62, 0.78, 0.9, 1.0, 1.1, 1.18, 1.2, 1.16, 1.08, 1.0, 0.94, 0.88, 0.82, 0.75, 0.68, 0.58)
    for x in range(N):
        for y in range(N):
            f = (y + (x >= 8)) % 4                       # a volta desce meio passo de um lado ao outro
            base = ('F09A5A', 'D4743A', '9C4A20', '2A1D1A')[f]
            im.putpixel((x, y), tuple(min(255, int(c * luz[x])) for c in cor(base)[:3]) + (255,))
    for y in range(N):
        x = 7 + round(3.2 * math.sin(2 * math.pi * (y / 16 * 2 + q / quadros))) + (1 if (y + q) % 4 == 0 else 0)
        for dx, h in ((-1, '4FA8FF'), (0, 'E8F8FF'), (1, '4FA8FF')):
            if (y + q * 3) % 8 < 6:
                im.putpixel(((x + dx) % N, y), cor(h))
    return im


def topo_da_bobina(x, y):
    d = math.hypot(x - 7.5, y - 7.5)
    if d < 2.2:
        return 'BFEBFF' if d < 1.2 else '4FA8FF'
    return '2A1D1A' if d < 3.2 or d > 8.2 else ('F09A5A', 'D4743A', '9C4A20')[int(d) % 3]


def corrente(nome):
    """A textura de quando o liquido corre, de 32x32 como a da agua: o desenho parado, repetido, descendo um pixel por quadro."""
    parado = Image.open(os.path.join(SAIDA, nome + '.png')).convert('RGBA').crop((0, 0, N, N))
    tira = Image.new('RGBA', (2 * N, 2 * N * N))
    for q in range(N):
        for x in range(0, 2 * N, N):
            for y in range(-N, 2 * N, N):
                quadro = parado.crop((0, max(0, -(y + q)), N, min(N, 2 * N - (y + q))))
                if quadro.height > 0:
                    tira.paste(quadro, (x, 2 * N * q + max(0, y + q)))
    tira.save(os.path.join(SAIDA, nome + '_flow.png'))


def animada(nome, quadro, quadros=8):
    tira = Image.new('RGBA', (N, N * quadros))
    for q in range(quadros):
        tira.paste(quadro(q), (0, N * q))
    tira.save(os.path.join(SAIDA, nome + '.png'))


if __name__ == '__main__':
    os.makedirs(SAIDA, exist_ok=True)
    pintar('gingerbread_block', biscoito)
    pintar('icing_block', glace)
    pintar('candy_cane_block', bengala)
    pintar('candy_cane_block_top', topo_da_bengala)
    teia('A9DDF5', '7FC4EC', 'FFFFFF').save(os.path.join(SAIDA, 'frozen_web.png'))
    teia('FF9A2E', 'E0541A', 'FFE07A').save(os.path.join(SAIDA, 'ember_web.png'))
    animada('venom', veneno)
    pintar('green_crystal_block', cristal)
    drusa().save(os.path.join(SAIDA, 'green_crystal_cluster.png'))
    for bicho, f in (('megaloraptor', ovo_de_megaloraptor), ('sauronyx', ovo_de_sauronyx), ('giga_lurker', ovo_de_giga_lurker),
                     ('ice_lurker', ovo_de_ice_lurker), ('fire_lurker', ovo_de_fire_lurker), ('boongalong', ovo_de_boongalong)):
        ovo(bicho, f)
    animada('neon_pool', neon)
    pintar('fossil_armor', couraca)
    animada('molten_glass', vidro_derretido)
    animada('pepper_sauce', molho)
    animada('wine', caldo(('3E0A2A', '561038', '701848', '862258'), 'C45A92', 235))
    parreira().save(os.path.join(SAIDA, 'grape_vine.png'))
    pintar('strawberry_block', morango_gigante)
    animada('electric_coil', bobina, 4)
    pintar('electric_coil_top', topo_da_bobina)
    for liquido in ('venom', 'neon_pool', 'molten_glass', 'pepper_sauce', 'wine'):
        corrente(liquido)
