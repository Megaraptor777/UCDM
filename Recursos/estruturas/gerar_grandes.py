"""Leva 4 das construcoes dos mobs do UCDM: as grandes (SurfaceSiteStructure).

- pepper_factory        (Fabrica de Molho de Pimenta, Pipimentox)     - flooded_power_plant (Usina Inundada, Bogaras)
- strawberry_greenhouse (Estufa de Morangos, Morangoceratops)         - stone_arena         (Arena de Pedra, Stonestake)
- jungle_winery         (Vinicola Abandonada, Berinkong)              - saurian_sanctuary   (Santuario dos Ulliemurus)
- beach_resort          (Resort Abandonado, Bananossauro)

A estufa e o santuario tem os donos ja la, em numero fixo; os outros cinco tem geradores. As regras sao as de
gerar_construcoes.py: sem sorteio, frente em z = 0, e este script escreve o json de cada uma.

Rode da raiz do projeto: python Recursos/estruturas/gerar_grandes.py [fabrica estufa vinicola resort usina arena santuario]
(sem nomes, faz todas)
"""
import copy
import math
import sys

from gerar_estruturas import AR, STRING, escolher, onda
from gerar_construcoes import Obra, alcapao, conferir, elipse, escada, laje
from gerar_subterraneos import acaso, bola, deitado, escrever
from gerar_ninhos import AGUA, CESPEDE, bicho, caberia, conferir_piscina, mancha, mato, relevo, topo

MOLHO, VINHO, PARREIRA, MORANGO, BOBINA = 'ucdm:pepper_sauce', 'ucdm:wine', 'ucdm:grape_vine', 'ucdm:strawberry_block', 'ucdm:electric_coil'
FERRUGEM = 'ucdm:rusted_metal_block'
FOLHA_DE_BANANA = 'ucdm:banana_leaves[distance=7,persistent=true,waterlogged=false]'


def folha(tipo):
    return tipo + '[distance=7,persistent=true,waterlogged=false]'


def disco(m, cx, cz, r, ys, bloco, furo=-1.0):
    """Um cilindro em pe (um anel, se houver furo); bloco e um estado ou f(x, y, z, distancia)."""
    n = math.ceil(r)
    for x in range(math.floor(cx) - n, math.ceil(cx) + n + 1):
        for z in range(math.floor(cz) - n, math.ceil(cz) + n + 1):
            d = math.hypot(x - cx, z - cz)
            if furo < d <= r:
                for y in range(min(ys), max(ys) + 1):
                    b = bloco(x, y, z, d) if callable(bloco) else bloco
                    if b:
                        m.por(x, y, z, b)


def rombo(m, cx, cy, cz, r, sal, chao, achata=1.0):
    """Arranca uma mordida irregular da construcao, sem tocar no chao."""
    n = math.ceil(r) + 1
    for x in range(cx - n, cx + n + 1):
        for y in range(max(chao + 1, cy - n), min(m.tam[1], cy + n + 1)):
            for z in range(cz - n, cz + n + 1):
                d = math.hypot(x - cx, (y - cy) * achata, z - cz)
                if d + 0.9 * onda(x * 2.3, y * 2.3, z * 2.3, sal) + acaso(x, y, z, sal) * 0.8 <= r and m.cheio(x, y, z):
                    m.por(x, y, z, AR)


def entulho(m, cx, cz, r, sal, blocos, quanto=0.5, alto=2):
    """Um monte baixo de restos sobre o que houver embaixo."""
    for x in range(cx - r, cx + r + 1):
        for z in range(cz - r, cz + r + 1):
            d = math.hypot(x - cx, z - cz)
            if d <= r and acaso(x, 0, z, sal) < quanto * (1.3 - d / r):
                for k in range(1 + int(alto * (1 - d / r) * acaso(x, 1, z, sal))):
                    if m.ar(x, m.g + 1 + k, z) and m.cheio(x, m.g + k, z):
                        m.por(x, m.g + 1 + k, z, blocos[int(acaso(x, k, z, sal + 1) * len(blocos))])


def desenho(m, x0, y0, z, linhas, cores):
    """Um letreiro em pixels na parede: a primeira linha e a de cima; quem olha da frente (norte) ve x crescer para a esquerda."""
    for i, linha in enumerate(linhas):
        for k, c in enumerate(linha):
            if c in cores:
                m.por(x0 - k, y0 - i, z, cores[c])


def liquens(m, onde, sal, quanto):
    """Liquens brilhantes nas paredes (luz 7, que nao impede os geradores): so uma penumbra, para se enxergar o caminho."""
    for x, y, z in [p for p, e in m.b.items() if e == AR and onde(*p) and acaso(*p, sal) < quanto]:
        for lado, (dx, dz) in (('north', (0, -1)), ('south', (0, 1)), ('west', (-1, 0)), ('east', (1, 0))):
            if str(m.ver(x + dx, y, z + dz)).split('[')[0] in ('stone_bricks', 'mossy_stone_bricks', 'cracked_stone_bricks', 'polished_andesite'):
                m.por(x, y, z, 'glow_lichen[%s,waterlogged=false]' % ','.join('%s=%s' % (f, str(f == lado).lower()) for f in ('down', 'east', 'north', 'south', 'up', 'west')))
                break


def arvore(m, x, z, base, alto, copa, tronco='jungle_log[axis=y]', folhas='jungle_leaves', sal=0, grossa=True):
    """Tronco reto (2x2 se grossa), raizes no pe e tres camadas de copa, larga e baixa."""
    lados = ((0, 0), (1, 0), (0, 1), (1, 1)) if grossa else ((0, 0),)
    for y in range(base, base + alto):
        for dx, dz in lados:
            m.por(x + dx, y, z + dz, tronco)
    for dy, r in ((-3, copa * 0.55), (0, copa), (2, copa * 0.7)):
        bola(m, x + 0.5 * grossa, base + alto + dy, z + 0.5 * grossa, r, 1.7, r, lambda a, b, c, d: folha(folhas) if (m.ver(a, b, c) in (None, AR)) and d < 0.75 + 0.3 * acaso(a, b, c, sal) else None)


def palmeira(m, x, z, alto, rumo, base=None):
    """Bananeira alta, um pouco curva: seis folhas que caem e cachos maduros embaixo delas."""
    y0 = m.g + 1 if base is None else base
    a = math.radians(rumo)
    for k in range(alto):
        q = 2.2 * (k / alto) ** 2
        px, pz = round(x + math.cos(a) * q), round(z + math.sin(a) * q)
        m.por(px, y0 + k, pz, 'ucdm:banana_stem[axis=y]')
    y = y0 + alto
    m.por(px, y, pz, FOLHA_DE_BANANA)
    for i in range(6):
        b = a + math.pi / 3 * i
        for k in range(1, 5):
            fx, fz, fy = round(px + math.cos(b) * k), round(pz + math.sin(b) * k), y + (0, 0, 0, -1, -2)[k]
            if m.ver(fx, fy, fz) in (None, AR):
                m.por(fx, fy, fz, FOLHA_DE_BANANA)
    for dx, dz in ((1, 0), (0, 1), (-1, 0), (0, -1)):
        if acaso(px + dx, 0, pz + dz, 900) < 0.6 and str(m.ver(px + dx, y, pz + dz)).startswith('ucdm:banana_leaves') and m.ver(px + dx, y - 1, pz + dz) in (None, AR):
            m.por(px + dx, y - 1, pz + dz, 'ucdm:banana_bunch[age=%d]' % (3 if acaso(px + dx, 1, pz + dz, 900) < 0.7 else 2))


# ------------------------------------------------------------------------------------ Fabrica de Molho de Pimenta
PIMENTA = ('......GG.',
           '.....GG..',
           '..RRRRR..',
           '.RRORRR..',
           '.ROORR...',
           'RRRRR....',
           'RRR......',
           'R........')


def fabrica():
    g, alto = 4, 11
    m = Obra(61, 34, 57, g, (30, 3))
    x0, x1, z0, z1 = 12, 48, 16, 42

    def solo(x, y, z, fundo):
        if fundo:
            return 'dirt'
        if x0 - 1 <= x <= x1 + 1 and z0 - 1 <= z <= z1 + 1:
            return 'smooth_stone' if (x - x0) % 6 and (z - z0) % 6 else 'polished_andesite'
        if abs(x - 30) <= 2 and z < z0:
            return 'gravel' if mancha(x, z, 401) < 0.6 else 'coarse_dirt'
        return escolher(mancha(x, z, 402), (0.22, 'coarse_dirt'), (0.1, 'gravel'), (1, CESPEDE))

    relevo(m, elipse(30, 28, 29, 27, 403, 2.0), lambda x, z: g, solo, g + 5, 4)

    def tijolo(x, y, z):
        return escolher(mancha(x + z, y * 2, 404), (0.16, 'mossy_cobblestone' if y < g + 3 else 'terracotta'), (1, 'bricks'))

    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(g + 1, g + alto + 1):
                borda = x in (x0, x1) or z in (z0, z1)
                h, k = y - g, (x - x0 if z in (z0, z1) else z - z0) % 6
                if not borda:
                    b = AR
                elif h in (1, alto):
                    b = 'polished_blackstone_bricks'
                elif k == 0:
                    b = 'stone_bricks'
                elif 2 <= k <= 4 and 3 <= h <= 8:
                    b = 'glass_pane' if acaso(x, y, z, 405) < 0.7 else AR
                else:
                    b = tijolo(x, y, z)
                m.por(x, y, z, b)
    # telhado em dente de serra: tres aguas de cobre, cada uma com a face de vidro para o norte
    for z in range(z0, z1 + 1):
        k = (z - z0) % 9
        h = alto + 5 - k // 2
        for x in range(x0, x1 + 1):
            for y in range(alto + 1, h):
                if x in (x0, x1):
                    m.por(x, g + y, z, 'bricks')
                elif k == 0:
                    m.por(x, g + y, z, 'waxed_exposed_copper' if (x - x0) % 6 == 0 else 'glass' if acaso(x, y, z, 406) < 0.72 else AR)
                else:
                    m.por(x, g + y, z, AR)
            m.por(x, g + h, z, 'waxed_weathered_cut_copper' if mancha(x, z, 407) < 0.4 else 'waxed_exposed_cut_copper')
    for x in range(x0 + 6, x1, 6):                        # as tesouras do telhado
        for z in range(z0 + 1, z1):
            m.por(x, g + alto, z, 'dark_oak_log[axis=z]')
    # a fachada: portao, marquise e a pimenta em letreiro
    m.caixa((27, 33), (g + 1, g + 4), (z0, z0), AR)
    for x in (26, 34):
        m.caixa((x, x), (g + 1, g + 4), (z0, z0), 'polished_blackstone_bricks')
    for x in range(25, 36):
        m.por(x, g + 5, z0 - 1, laje('waxed_exposed_cut_copper', 'top'))
        m.por(x, g + 5, z0, 'polished_blackstone_bricks')
    m.caixa((25, 35), (g + 6, g + 14), (z0, z0), 'white_concrete')
    m.caixa((25, 35), (g + 15, g + 15), (z0, z0), 'polished_blackstone_bricks')
    desenho(m, 34, g + 14, z0, PIMENTA, {'R': 'red_concrete', 'O': 'orange_concrete', 'G': 'green_concrete'})
    # as tres cubas: cobre em volta, fogo embaixo, o molho rente a borda
    for i, cx in enumerate((20, 30, 40)):
        cz = 33
        disco(m, cx, cz, 4.3, (g + 1, g + 3), lambda x, y, z, d: ('magma_block' if (x + z) % 3 == 0 else 'polished_blackstone') if y == g + 1 else 'waxed_cut_copper' if y == g + 2 else 'waxed_copper_block')
        disco(m, cx, cz, 3.2, (g + 1, g + 3), MOLHO if i < 2 else AR)
        for y in range(g + 7, g + alto):                 # o misturador, preso no telhado
            m.por(cx, y, cz, 'waxed_copper_block' if y > g + 7 else 'iron_block')
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            m.por(cx + dx, g + 7, cz + dz, 'iron_bars')
        for y in range(g + 1, g + alto):                 # o cano de cada cuba desce na parede dos fundos
            m.por(cx + 5, y, z1 - 1, 'waxed_oxidized_copper' if y % 4 else 'waxed_copper_block')
    # a cuba do leste estourou: esta vazia, e o molho empocou no chao, dentro dela e na frente
    for x in range(35, 47):
        for z in range(24, 38):
            if ((x - 40.5) / 5.2) ** 2 + ((z - 28) / 3.4) ** 2 + 0.35 * onda(x * 2, 0, z * 2, 408) < 1 or math.hypot(x - 40, z - 33) <= 3.2:
                m.por(x, g, z, MOLHO)
    m.caixa((38, 42), (g + 1, g + 3), (28, 31), AR)
    for x, y in ((38, g + 1), (42, g + 1), (42, g + 2)):  # os cacos que ficaram de pe na beira
        m.por(x, y, 29, 'waxed_cut_copper')
        m.por(x, g, 29, 'smooth_stone')
    # passarela nos fundos, na altura das bordas
    m.caixa((x0 + 1, x1 - 1), (g + 4, g + 4), (39, 40), lambda x, y, z: laje('waxed_oxidized_cut_copper', 'top') if x not in (28, 29) else None)
    for x in range(x0 + 1, x1):
        if x not in (27, 28, 29, 30) and x % 6:
            m.por(x, g + 5, 39, 'iron_bars' if acaso(x, 0, 0, 409) < 0.75 else AR)
        if x % 9 == 4:
            m.caixa((x, x), (g + 1, g + 3), (39, 39), 'iron_bars')
    for x, lado in ((x0 + 1, 'east'), (x1 - 1, 'west')):
        for y in range(g + 1, g + 5):
            m.por(x, y, 38, 'ladder[facing=%s,waterlogged=false]' % lado)
        m.por(x, g + 5, 39, AR)
    # a esteira dos vidros
    for x in range(23, 46):
        for z in (20, 21):
            m.por(x, g + 1, z, 'polished_blackstone' if x % 4 == 3 else laje('polished_blackstone', 'top'))
        if x % 3 == 0 and x < 41:
            m.por(x, g + 2, 20 + x // 3 % 2, 'red_stained_glass')
    for x, z in ((46, 19), (45, 23), (44, 18), (37, 23), (28, 23)):
        m.solto(x, z, 'red_stained_glass')
    for x, z in ((46, 20), (46, 21), (46, 22), (45, 22), (47, 21)):
        m.por(x, g, z, MOLHO)
    # o escritorio, no canto noroeste
    for x in range(x0 + 1, 20):
        for y in range(g + 1, g + 6):
            for z in range(z0 + 1, 24):
                if y == g + 5:
                    m.por(x, y, z, 'spruce_planks')
                elif x == 19 or z == 23:
                    m.por(x, y, z, 'spruce_planks' if y != g + 3 or (x + z) % 3 == 0 else 'glass_pane')
    m.caixa((16, 17), (g + 1, g + 3), (23, 23), AR)
    for x, y, z, b in ((13, g + 1, 18, 'bookshelf'), (13, g + 2, 18, 'bookshelf'), (13, g + 1, 19, 'bookshelf'), (15, g + 1, 19, 'spruce_planks'), (16, g + 1, 19, 'crafting_table'), (15, g + 1, 20, escada('spruce', 'south')),
                       (14, g + 1, 22, 'cobweb'), (18, g + 4, 17, 'cobweb'), (16, g + 1, 21, 'red_carpet'), (17, g + 1, 21, 'red_carpet'), (16, g + 1, 22, 'red_carpet'), (17, g + 1, 22, 'red_carpet')):
        m.por(x, y, z, b)
    m.bau_em(18, g + 1, 17, 'south', 'ucdm:chests/pepper_factory')
    # caixotes empilhados e o estoque
    for x, z, h in ((14, 26, 2), (14, 27, 3), (15, 27, 1), (14, 28, 1), (14, 30, 2), (24, 18, 1), (25, 18, 2), (26, 18, 1), (46, 36, 3), (46, 37, 2), (45, 37, 1), (25, 38, 2), (35, 38, 1)):
        for k in range(h):
            if (x + z + k) % 3:
                m.por(x, g + 1 + k, z, 'red_glazed_terracotta[facing=north]' if (x + k) % 4 == 0 else 'spruce_planks')
            else:
                m.barril(x, g + 1 + k, z)
    m.bau_em(46, g + 5, 40, 'west', 'ucdm:chests/pepper_factory')
    m.bau_em(14, g + 5, 40, 'east', 'ucdm:chests/pepper_factory')
    m.bau_em(15, g + 1, 31, 'east', 'ucdm:chests/pepper_factory')
    m.gerador(25, g + 1, 27, 'ucdm:pipimentox', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    m.gerador(34, g + 1, 25, 'ucdm:pipimentox', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    # duas chamines a oeste; a de tras caiu
    for cz, fim in ((23, 28), (36, 13)):
        cx = 7
        disco(m, cx, cz, 3.3, (g + 1, g + fim), lambda x, y, z, d: ('polished_blackstone_bricks' if (y - g) % 7 == 0 or y - g <= 2 else 'bricks') if fim == 28 and d <= 3.4 - 0.03 * (y - g) or fim == 13 and y - g <= 9 + 4 * onda(x * 3, 0, z * 3, 410) else None, 1.6)
        disco(m, cx, cz, 1.6, (g + 1, g + fim), AR)
        m.caixa((10, 12), (g + 7, g + 8), (cz, cz), 'waxed_oxidized_copper')
    m.por(7, g + 26, 23, 'hay_block[axis=y]')
    disco(m, 7, 23, 1.6, (g + 26, g + 26), 'polished_blackstone_bricks')
    m.por(7, g + 26, 23, 'hay_block[axis=y]')
    m.por(7, g + 27, 23, 'campfire[facing=north,lit=true,signal_fire=true,waterlogged=false]')
    entulho(m, 6, 43, 4, 411, ('bricks', 'terracotta', 'polished_blackstone_bricks'), 0.8, 3)
    # o rombo da parede leste, por onde eles saem para a plantacao
    rombo(m, x1, g + 4, 27, 5.0, 412, g, 0.8)
    entulho(m, 51, 27, 3, 413, ('bricks', 'stone_bricks'), 0.45, 1)
    rombo(m, 24, g + alto + 3, 30, 3.4, 414, g + 6)
    # a plantacao: canteiros a leste e na frente
    for xs, zs in (((51, 57), (17, 24)), ((51, 57), (30, 39)), ((9, 22), (6, 11)), ((38, 51), (6, 11))):
        for x in range(xs[0], xs[1] + 1):
            for z in range(zs[0], zs[1] + 1):
                if not m.ver(x, g, z) or any(m.ver(x + dx, g, z + dz) is None for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1))) or m.cheio(x, g + 1, z):
                    continue
                comprido = xs[1] - xs[0] > zs[1] - zs[0]
                if (z if comprido else x) == (sum(zs) // 2 if comprido else sum(xs) // 2):
                    m.por(x, g, z, AGUA)
                else:
                    m.por(x, g, z, 'farmland[moisture=7]')
                    if acaso(x, 0, z, 415) < 0.82:
                        m.por(x, g + 1, z, 'ucdm:peppers[age=%d]' % (3 + int(acaso(x, 1, z, 415) * 5)))
    for x, z in ((24, 7), (24, 10), (36, 7), (36, 10), (24, 13), (36, 13)):
        m.solto(x, z, 'polished_blackstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]')
        m.solto(x, z, 'lantern[hanging=false,waterlogged=false]', g + 2) if z == 13 else None
    # a carroca do entreposto
    for x in range(37, 41):
        for z in (13, 14):
            m.solto(x, z, 'spruce_planks')
    m.solto(37, 13, 'hay_block[axis=x]', g + 2)
    if m.ar(38, g + 2, 14):
        m.barril(38, g + 2, 14)
    mato(m, 416, 0.2, lambda x, z: not (abs(x - 30) < 4 and z < z0))
    return m, 'pepper_factory', (3, 7), 3


# ------------------------------------------------------------------------------------------------ Estufa de Morangos
def morangao(m, x, y, z, r, alto):
    """Um morango gigante de pe: a ponta embaixo, enterrada, e a coroa de folhas em cima."""
    for k in range(-1, alto + 1):
        t = (k + 1) / (alto + 1)
        raio = r * min(1, 0.28 + 1.05 * t ** 0.75) * (1 if t < 0.8 else math.sqrt(max(0.1, 1 - ((t - 0.8) / 0.24) ** 2 * 0.6)))
        disco(m, x, z, raio, (y + k, y + k), MORANGO)
    for i in range(8):
        a = math.pi / 4 * i
        for k in range(0, math.ceil(r) + (i % 2 == 0)):
            m.por(round(x + math.cos(a) * k), y + alto + 1 - (k >= r), round(z + math.sin(a) * k), folha('azalea_leaves'))
    for k in range(1, 2 + int(r > 2) * 2):
        m.por(x, y + alto + k, z, 'moss_block' if k == 1 else 'stripped_jungle_log[axis=y]')


def estufa():
    g, c, cz = 4, 27, 33
    m = Obra(55, 32, 63, g, (27, 3))

    def solo(x, y, z, fundo):
        if fundo:
            return 'dirt'
        return escolher(mancha(x, z, 431), (0.2, 'moss_block'), (0.12, 'podzol[snowy=false]'), (1, CESPEDE))

    relevo(m, elipse(27, 31, 26, 30, 432, 2.0), lambda x, z: g, solo, g + 5, 4)

    def dentro(x, h, z):
        if h < 1:
            return h > -1 and dentro(x, 1, z)
        nave = 12 <= z <= 54 and (abs(x - c) / 13.4) ** 2 + (max(0, h - 5) / 8.6) ** 2 <= 1
        braco = abs(x - c) <= 21 and (abs(z - cz) / 7.4) ** 2 + (max(0, h - 5) / 6.4) ** 2 <= 1
        cupula = math.hypot(x - c, (h - 9) * 0.84, z - cz) <= 11.6
        return nave or braco or cupula

    canteiros = {}
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if not dentro(x, 1, z):
                continue
            for h in range(1, 25):
                if not dentro(x, h, z):
                    m.por(x, g + h, z, AR) if (x, g + h, z) not in m.b else None
                    continue
                casca = not all(dentro(x + a, h + b, z + d) for a, b, d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1)))
                if not casca:
                    b = AR
                elif h <= 1:
                    b = 'mossy_stone_bricks' if mancha(x, z, 433) < 0.4 else 'stone_bricks'
                else:
                    gomo = abs((math.degrees(math.atan2(z - cz, x - c)) + 11.25) % 22.5 - 11.25) * math.hypot(x - c, z - cz) < 26 and math.hypot(x - c, z - cz) > 4 or math.hypot(x - c, z - cz) < 1.5
                    na_cupula = h > 11 or h > 6 and math.hypot(x - c, z - cz) < 11.7 and not (12 <= z <= 54 and (abs(x - c) / 13.4) ** 2 + (max(0, h - 4) / 8.6) ** 2 <= 1)
                    nervura = h in (2, 6) or (gomo if na_cupula else (x - c) % 5 == 0 if abs(x - c) > 13 and abs(z - cz) < 7 else (z - 12) % 6 == 0 or x == c)
                    if z in (12, 54) or abs(x - c) == 21:         # as empenas: montantes e o arco da borda
                        nervura = h in (2, 6) or (x - c if z in (12, 54) else z - cz) % 4 == 0 or not (dentro(x + (1 if x > c else -1), h, z) if z in (12, 54) else dentro(x, h, z + (1 if z > cz else -1))) or not dentro(x, h + 1, z)
                    b = ('waxed_oxidized_cut_copper' if h != 6 else 'waxed_oxidized_copper') if nervura else 'glass' if acaso(x, h, z, 434) > 0.12 + 0.3 * max(0, onda(x * 1.4, h * 1.4, z * 1.4, 435)) else AR
                m.por(x, g + h, z, b)
            # o piso: passeio em cruz, canteiros e um rego de cada lado
            passeio = abs(x - c) <= 2 or abs(z - cz) <= 2 or math.hypot(x - c, z - cz) < 8.5
            if passeio:
                m.por(x, g, z, 'mossy_cobblestone' if mancha(x, z, 436) < 0.42 else 'mud_bricks')
            elif abs(x - c) <= 11 and 14 <= z <= 52 or abs(z - cz) <= 5 and abs(x - c) <= 19:
                canteiros[x, z] = True
    for x, z in canteiros:
        rego = abs(x - c) == 7
        if rego and all(m.ver(x + a, g, z + b) not in (None, AR) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            m.por(x, g, z, AGUA)
        elif abs(x - c) in (3, 11) and acaso(x, 0, z, 437) < 0.6:
            m.por(x, g, z, 'moss_block')
        else:
            m.por(x, g, z, 'farmland[moisture=7]')
            v = acaso(x, 0, z, 438)
            if m.ar(x, g + 1, z) and v < 0.85:
                m.por(x, g + 1, z, 'ucdm:strawberries[age=%d]' % (4 + int(acaso(x, 1, z, 438) * 4)))
    # portas: a da frente e a dos fundos
    for z in (12, 54):
        m.caixa((c - 1, c + 1), (g + 1, g + 3), (z, z), AR)
        for x in (c - 2, c + 2):
            m.caixa((x, x), (g + 1, g + 4), (z, z), 'waxed_oxidized_cut_copper')
        m.caixa((c - 1, c + 1), (g + 4, g + 4), (z, z), 'waxed_oxidized_cut_copper')
    # os morangos que cresceram demais; o maior fica no meio, debaixo da cupula, num canteiro redondo
    disco(m, c, cz, 5.4, (g + 1, g + 1), lambda x, y, z, d: 'mossy_stone_bricks' if d > 4.4 else 'moss_block')
    morangao(m, c, g + 2, cz, 3.9, 8)
    for x, z, r, h in ((19, 19, 1.8, 3), (36, 47, 2.0, 4), (45, cz, 1.7, 3), (17, 43, 1.4, 2)):
        disco(m, x, z, r + 0.8, (g, g), 'moss_block')
        for a in range(-4, 5):
            for b in range(-4, 5):
                if math.hypot(a, b) <= r + 0.8 and str(m.ver(x + a, g + 1, z + b)).startswith('ucdm:strawberries'):
                    m.por(x + a, g + 1, z + b, AR)
        morangao(m, x, g + 1, z, r, h)
    # o rombo por onde a selva saiu, e dois buracos no alto
    rombo(m, 41, g + 3, 21, 4.4, 439, g + 0, 0.9)
    rombo(m, 16, g + 9, 46, 3.6, 440, g + 3)
    rombo(m, 34, g + 18, 28, 3.6, 441, g + 8)
    for x, z in ((43, 20), (44, 23), (42, 18), (45, 21), (12, 47), (11, 45), (10, 48)):
        for a, b in ((0, 0), (1, 0), (0, 1), (-1, 0), (0, -1)):
            m.solto(x + a, z + b, folha('azalea_leaves' if (x + a) % 2 else 'flowering_azalea_leaves'))
    # trepadeiras com frutos que brilham, penduradas no vidro e no cobre
    for x in range(m.tam[0]):
        for z in range(13, 54):
            if acaso(x, 0, z, 442) > 0.055 or abs(x - c) < 2:
                continue
            tetos = [y for y in range(g + 7, g + 25) if m.ar(x, y, z) and str(m.ver(x, y + 1, z)).split('[')[0] in ('glass', 'waxed_oxidized_cut_copper', 'waxed_oxidized_copper')]
            if tetos:
                n = 2 + int(acaso(x, 1, z, 442) * 5)
                for k in range(n):
                    y = tetos[-1] - k
                    if y < g + 6 or not m.ar(x, y, z):
                        break
                    fruto = 'true' if acaso(x, y, z, 443) < 0.35 else 'false'
                    ultimo = k == n - 1 or y - 1 < g + 6 or not m.ar(x, y - 1, z)
                    m.por(x, y, z, 'cave_vines[age=25,berries=%s]' % fruto if ultimo else 'cave_vines_plant[berries=%s]' % fruto)
    # bancadas de trabalho e baus
    for x, z, b in ((22, 14, 'composter[level=6]'), (21, 14, 'spruce_planks'), (20, 14, 'spruce_planks'), (32, 14, 'water_cauldron[level=3]'), (33, 14, 'composter[level=2]'), (22, 52, 'composter[level=4]'), (33, 52, 'spruce_planks'), (32, 52, 'crafting_table')):
        m.por(x, g + 1, z, b)
    m.por(20, g + 2, 14, 'potted_red_tulip')
    m.por(21, g + 2, 14, 'potted_azalea_bush')
    m.por(33, g + 2, 52, 'potted_fern')
    for x, z, lado in ((34, 14, 'south'), (21, 52, 'north'), (8, cz, 'east'), (46, cz + 4, 'west')):
        m.por(x, g, z, 'mossy_stone_bricks')
        m.bau_em(x, g + 1, z, lado, 'ucdm:chests/strawberry_greenhouse')
    # por fora: tanque de agua, canteiros de flores e morangos pequenos na grama
    disco(m, 9, 13, 2.4, (g + 1, g + 3), lambda x, y, z, d: 'spruce_planks' if d > 1.5 or y == g + 1 else AGUA)
    for x, z in ((44, 47), (8, 23)):
        morangao(m, x, g + 1, z, 1.3, 2)
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if m.ver(x, g, z) == 'mud_bricks' or not (abs(x - c) <= 1 and z < 12 and m.ver(x, g, z)):
                continue
            m.por(x, g, z, 'mud_bricks' if mancha(x, z, 444) > 0.3 else 'coarse_dirt')
    mato(m, 445, 0.3, lambda x, z: not dentro(x, 1, z), ((0.45, 'short_grass'), (0.2, 'fern'), (0.12, 'oxeye_daisy'), (0.1, 'poppy'), (1, 'large_fern')))
    # a familia: um casal e o filhote
    for x, z, rumo, filhote in ((c, 20, 20, False), (c, 46, 190, False), (c - 1, 24, 60, True)):
        m.por(x, g + 1, z, AR)
        caberia(m, 'morangoceratops', x, g + 1, z, 1.4 if filhote else 2.7, 3 if filhote else 5)
        bicho(m, 'morangoceratops', x, g + 1, z, rumo, filhote)
    return m, 'strawberry_greenhouse', (3, 5), 3


# ---------------------------------------------------------------------------------------------- Vinicola Abandonada
def tonel(m, cx, cy, cz, r, x0, x1, frente, aberto=False):
    """Um tonel gigante deitado no eixo x; `frente` e o x do tampo com a torneira."""
    for x in range(x0, x1 + 1):
        gordo = r + 0.35 * math.sin(math.pi * (x - x0) / (x1 - x0))
        for y in range(cy - r - 1, cy + r + 2):
            for z in range(cz - r - 1, cz + r + 2):
                d = math.hypot(y - cy, z - cz)
                if d > gordo:
                    continue
                if x == (x1 if frente == x0 else x0) or x == frente and not aberto:
                    b = 'dark_oak_planks' if abs(z - cz) == 1 or d > gordo - 0.8 else 'spruce_planks'
                elif d > gordo - 1:
                    b = 'polished_blackstone' if (x - x0) in (1, x1 - x0 - 1) else 'stripped_spruce_log[axis=x]'
                else:
                    b = AR
                m.por(x, y, z, b)


def vinicola():
    g, F = 13, 2
    m = Obra(61, 38, 59, g, (30, 3))
    x0, x1, z0, z1, alto = 16, 44, 13, 37, 6
    cx = 30

    def solo(x, y, z, fundo):
        if fundo:
            return 'dirt'
        if x0 <= x <= x1 and z0 <= z <= z1:
            return 'mossy_cobblestone' if mancha(x, z, 461) < 0.3 else 'terracotta' if (x + z) % 2 else 'smooth_sandstone'
        if abs(x - cx) <= 2 and z < z0 or math.hypot(x - cx, z - 8) < 5:
            return 'mud_bricks' if mancha(x, z, 462) > 0.35 else 'moss_block'
        return escolher(mancha(x, z, 463), (0.2, 'moss_block'), (0.16, 'podzol[snowy=false]'), (0.1, 'coarse_dirt'), (1, CESPEDE))

    relevo(m, elipse(30, 29, 29, 28, 464, 2.0), lambda x, z: g, solo, g + 5, 4)

    # --- a adega: um salao de pedra, com colunas e arcos
    def pedra(x, y, z):
        return escolher(mancha(x + z, y * 2, 465), (0.3, 'mossy_stone_bricks'), (0.14, 'cracked_stone_bricks'), (1, 'stone_bricks'))

    ax0, ax1, az0, az1, teto = 13, 47, 22, 52, g - 1
    for x in range(ax0, ax1 + 1):
        for z in range(az0, az1 + 1):
            for y in range(F - 1, teto + 1):
                if y >= teto - 1:
                    arco = min(abs((z - az0) % 10 - 5), 5)
                    dentro_ = y == teto - 1 and arco < 4 and ax0 < x < ax1 and az0 < z < az1
                else:
                    dentro_ = y > F and ax0 < x < ax1 and az0 < z < az1
                m.por(x, y, z, AR if dentro_ else ('polished_andesite' if (x // 2 + z // 2) % 2 else 'stone_bricks') if y == F and ax0 < x < ax1 and az0 < z < az1 else pedra(x, y, z))
    for z in (az0 + 10, az0 + 20):
        for x in (23, 37):
            m.caixa((x, x), (F + 1, teto - 2), (z, z), pedra)
            for lado, dx in (('west', 1), ('east', -1)):
                m.por(x + dx, teto - 2, z, escada('stone_brick', lado, 'top'))
    # os toneis: tres de cada lado; dois vazaram e um esta aberto, com um bau dentro
    for i, cz in enumerate((27, 37, 47)):
        tonel(m, 17, F + 4, cz, 3, ax0 + 1, 20, 20, aberto=i == 1)
        tonel(m, 43, F + 4, cz, 3, 40, ax1 - 1, 40, aberto=False)
        for x in (15, 19, 41, 45):                       # os calcos
            for dz in (-2, 2):
                m.por(x, F + 1, cz + dz, 'dark_oak_log[axis=x]')
        for x, lado in ((21, 'east'), (39, 'west')):
            if (i, x) != (1, 21):
                m.por(x, F + 3, cz, 'tripwire_hook[attached=false,facing=%s,powered=false]' % lado)
    m.bau_em(16, F + 2, 37, 'east', 'ucdm:chests/jungle_winery')
    for px, pz, rx, rz in ((24, 47, 3.4, 2.4), (36, 28, 3.0, 2.2)):
        for x in range(int(px - rx) - 1, int(px + rx) + 2):
            for z in range(int(pz - rz) - 1, int(pz + rz) + 2):
                if ((x - px) / rx) ** 2 + ((z - pz) / rz) ** 2 + 0.3 * onda(x * 2, 0, z * 2, 466) < 1 and m.ar(x, F + 1, z):
                    m.por(x, F, z, VINHO)
    for x, z in ((14, 32), (15, 32), (14, 42), (46, 32), (46, 31), (46, 42), (46, 41)):
        m.barril(x, F + 1, z)
        if (x + z) % 2:
            m.barril(x, F + 2, z)
    m.bau_em(46, F + 1, 43, 'west', 'ucdm:chests/jungle_winery')
    m.bau_em(cx, F + 1, az1 - 1, 'north', 'ucdm:chests/jungle_winery')

    # --- a sede: paredes caiadas, janelas em arco e telhado de telhas
    def reboco(x, y, z):
        return escolher(mancha(x + z, y * 2, 467), (0.18, 'mossy_cobblestone' if y < g + 3 else 'brown_terracotta'), (0.14, 'smooth_sandstone'), (1, 'white_terracotta'))

    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            borda = x in (x0, x1) or z in (z0, z1)
            k = (x - x0 if z in (z0, z1) else z - z0) % 4
            for h in range(1, alto + 1):
                if not borda:
                    b = AR
                elif k == 0 or h == alto:
                    b = 'stripped_dark_oak_log[axis=y]' if k == 0 and h < alto else 'stripped_dark_oak_log[axis=%s]' % ('x' if z in (z0, z1) else 'z')
                elif k == 2 and 2 <= h <= 4:
                    b = 'iron_bars' if acaso(x, h, z, 468) < 0.5 else AR
                else:
                    b = reboco(x, g + h, z)
                m.por(x, g + h, z, b)
    meio = (z0 + z1) // 2
    for z in range(z0 - 2, z1 + 3):
        k = min(z - (z0 - 2), z1 + 2 - z)
        h = alto + k // 2
        for x in range(x0 - 1, x1 + 2):
            if x in (x0, x1) and z0 <= z <= z1:
                for y in range(alto + 1, h + 1):
                    m.por(x, g + y, z, reboco(x, g + y, z))
            elif x0 < x < x1 and z0 < z < z1:
                for y in range(alto + 1, h + 1):
                    m.por(x, g + y, z, AR)
            m.por(x, g + h + 1, z, 'bricks' if z == meio else laje('brick', 'top' if k % 2 else 'bottom'))
    m.caixa((cx - 2, cx + 2), (g + 1, g + 4), (z0, z0), AR)
    for x in (cx - 3, cx + 3):
        m.caixa((x, x), (g + 1, g + 5), (z0, z0), 'stripped_dark_oak_log[axis=y]')
    m.caixa((cx - 2, cx + 2), (g + 5, g + 5), (z0, z0), 'stripped_dark_oak_log[axis=x]')
    # a escadaria larga da sede ate a adega
    for k in range(0, g - F + 1):
        z, y = 18 + k, g - k
        for x in range(cx - 2, cx + 3):
            for w in range(y + 1, y + 6):
                m.por(x, w, z, AR) if w <= g + 5 else None
            m.por(x, y, z, escada('stone_brick', 'north') if k else 'stone_bricks')
            for w in range(F, y):
                m.por(x, w, z, pedra(x, w, z))
        for x in (cx - 3, cx + 3):
            for w in range(y, min(g, y + 7)):
                if z < az0:
                    m.por(x, w, z, pedra(x, w, z))
            if k < 7:
                m.por(x, g + 1, z, 'dark_oak_fence')
    for x in range(cx - 3, cx + 4):
        m.por(x, g + 1, 25, 'dark_oak_fence')
    # dentro da sede: balcao, estantes de garrafas e barris
    for x, y, z, b in ((18, g + 1, 16, 'dark_oak_planks'), (18, g + 1, 17, 'dark_oak_planks'), (18, g + 1, 18, 'dark_oak_planks'), (19, g + 1, 16, 'dark_oak_planks'), (42, g + 1, 16, 'chiseled_bookshelf[facing=west,slot_0_occupied=false,slot_1_occupied=false,slot_2_occupied=false,slot_3_occupied=false,slot_4_occupied=false,slot_5_occupied=false]'),
                       (43, g + 1, 18, 'bookshelf'), (43, g + 2, 18, 'bookshelf'), (43, g + 1, 19, 'bookshelf'), (18, g + 2, 17, 'purple_stained_glass'), (18, g + 2, 18, 'cobweb'), (20, g + 1, 34, 'dark_oak_planks'), (21, g + 1, 34, 'dark_oak_planks'), (20, g + 2, 34, 'purple_stained_glass')):
        m.por(x, y, z, b)
    for x, y, z in ((17, g + 1, 22), (17, g + 1, 23), (17, g + 2, 22), (17, g + 1, 30), (43, g + 1, 24), (43, g + 1, 25), (43, g + 2, 24)):
        m.barril(x, y, z, 'east' if x < 30 else 'west')
    m.bau_em(18, g + 1, 35, 'north', 'ucdm:chests/jungle_winery')
    liquens(m, lambda x, y, z: F + 1 < y < g - 1 and z > 20, 479, 0.035)
    # --- a selva: a arvore grande nasce na adega e atravessa a casa
    ax, az = 37, 33
    disco(m, ax + 0.5, az + 0.5, 4.2, (teto - 1, g), lambda x, y, z, d: AR if d + 0.7 * onda(x * 2, y * 2, z * 2, 469) < 3.6 else None)
    rombo(m, ax, g + 9, az, 6.0, 470, g + 1)
    arvore(m, ax, az, F + 1, 26, 8.4, sal=471)
    for i in range(7):                                   # as raizes na adega e no assoalho
        a = 2 * math.pi * i / 7
        for k in range(1, 6):
            x, z = round(ax + 0.5 + math.cos(a) * (k + 0.6)), round(az + 0.5 + math.sin(a) * (k + 0.6))
            for y in range(F + 1, F + 1 + max(1, 4 - k)):
                if m.ar(x, y, z):
                    m.por(x, y, z, 'jungle_wood[axis=y]')
    for x, z, h, copa in ((9, 47, 11, 4.6), (52, 48, 13, 5.0), (8, 12, 9, 4.0), (24, 45, 12, 4.6)):
        arvore(m, x, z, g + 1, h, copa, sal=472 + x, grossa=False)
    rombo(m, x0, g + 5, 32, 3.6, 473, g)
    entulho(m, 13, 32, 3, 474, ('white_terracotta', 'bricks', 'mossy_cobblestone'), 0.5, 1)
    for x in range(m.tam[0]):                            # folhas por cima do telhado e das paredes
        for z in range(m.tam[2]):
            if x0 - 1 <= x <= x1 + 1 and z0 - 2 <= z <= z1 + 2 and mancha(x, z, 475) < 0.27:
                y = topo(m, x, z)
                if g + 6 < y < g + 17 and str(m.ver(x, y - 1, z)).startswith(('brick', 'white_t')):
                    m.por(x, y, z, folha('jungle_leaves') if not str(m.ver(x, y - 1, z)).startswith('brick_slab[type=bottom') else 'moss_carpet')
    # --- o parreiral, em fileiras de cercas dos dois lados
    for x in (4, 7, 10, 13, 47, 50, 53, 56):
        for z in range(15, 45):
            if m.ver(x, g, z) not in (CESPEDE, 'moss_block', 'podzol[snowy=false]', 'coarse_dirt') or not m.ar(x, g + 1, z) or not m.ar(x, g + 2, z):
                continue
            if z % 5 == 0:
                m.por(x, g + 1, z, 'dark_oak_fence')
                m.por(x, g + 2, z, 'dark_oak_fence')
                m.por(x, g + 3, z, PARREIRA)
            elif mancha(x * 3, z, 476) > 0.22:
                m.por(x, g, z, 'coarse_dirt')
                m.por(x, g + 1, z, PARREIRA if acaso(x, 1, z, 477) < 0.7 else AR)
                m.por(x, g + 2, z, PARREIRA)
                if acaso(x, 2, z, 477) < 0.4 and m.ar(x, g + 3, z):
                    m.por(x, g + 3, z, PARREIRA)
    # --- a fonte de vinho no patio da frente
    disco(m, cx, 8, 3.3, (g + 1, g + 1), 'smooth_sandstone', 2.3)
    disco(m, cx, 8, 2.3, (g, g), 'mud_bricks')
    disco(m, cx, 8, 2.3, (g + 1, g + 1), VINHO)
    m.caixa((cx, cx), (g + 1, g + 3), (8, 8), 'chiseled_sandstone')
    m.por(cx, g + 4, 8, VINHO)
    m.por(cx, g + 3, 8, 'smooth_sandstone')
    # o vinho do alto do pilar corre sozinho para a bacia assim que o jogo acorda o liquido
    for z in (31, 43):
        m.gerador(cx, F + 1, z, 'ucdm:berinkong', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    mato(m, 478, 0.4, lambda x, z: not (x0 <= x <= x1 and z0 <= z <= z1) and not (abs(x - cx) < 3 and z < z0))
    return m, 'jungle_winery', (3, 7), 4


# -------------------------------------------------------------------------------------------------- Resort Abandonado
BANANA = ('......YB.',
          'YY....YY.',
          'YYY..YYY.',
          '.YYYYYY..',
          '..YYYY...')


def guarda_sol(m, x, z, cor, sal):
    m.caixa((x, x), (m.g + 1, m.g + 3), (z, z), 'spruce_fence')
    for dx in range(-2, 3):
        for dz in range(-2, 3):
            if abs(dx) + abs(dz) < 4 and acaso(x + dx, 0, z + dz, sal) < 0.86:
                m.por(x + dx, m.g + 4 - (max(abs(dx), abs(dz)) == 2), z + dz, '%s_wool' % (cor if (dx == 0 or dz == 0 or abs(dx) != abs(dz)) and (dx + dz) % 2 == 0 else 'white'))
    m.por(x, m.g + 4, z, '%s_wool' % cor)


def espreguicadeira(m, x, z):
    m.solto(x, z, escada('smooth_quartz', 'south'))
    m.solto(x, z - 1, laje('smooth_quartz'))


def resort():
    g = 5
    m = Obra(61, 24, 57, g, (30, 3))
    px, pz = 28, 24                                      # a piscina

    def piscina(x, z):
        return min(math.hypot((x - px) / 9.0, (z - pz) / 5.4), math.hypot((x - px - 7) / 4.6, (z - pz + 3) / 4.4))

    def solo(x, y, z, fundo):
        if fundo > 1:
            return 'sandstone'
        return 'sand'

    relevo(m, elipse(30, 28, 29, 27, 501, 2.2), lambda x, z: g, solo, g + 7, 5)
    # caminhos de tabuas meio enterrados e o deque
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if not m.ver(x, g, z):
                continue
            p = piscina(x, z)
            if p < 1:
                fundo = 1 if p < 0.72 else 2
                for y in range(1, g + 1):
                    if y <= fundo:
                        b = 'light_blue_concrete' if (x + z) % 4 else 'cyan_concrete'
                    else:
                        b = AGUA
                    m.por(x, y, z, b)
            elif p < 1.32:
                for y in range(1, g + 1):
                    m.por(x, y, z, 'smooth_quartz' if y == g and mancha(x, z, 502) > 0.22 else 'sandstone' if y < g else 'sand')
            elif abs(x - 30) <= 1 and z < 20 and mancha(x, z, 503) > 0.25 or 32 <= z <= 34 and 9 <= x <= 51 and mancha(x, z, 504) > 0.2:
                m.por(x, g, z, 'spruce_planks')
    # a duna que entrou na piscina
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            d = math.hypot((x - 20) / 4.2, (z - 26) / 4.0)
            if d < 1 and m.ver(x, g, z) == AGUA:
                for y in range(1, min(g, g + 1 - int(d * 4)) + 1):
                    if m.ver(x, y, z) == AGUA:
                        m.por(x, y, z, 'sand')
    # o toboga: torre com escada, e a calha amarela que desce em curva ate a agua
    tx, tz = 42, 25
    m.caixa((tx, tx + 2), (g + 1, g + 7), (tz, tz + 2), lambda x, y, z: 'spruce_fence' if x != tx + 1 and z != tz + 1 and y < g + 7 else 'spruce_planks' if y == g + 7 else None)
    m.caixa((tx + 1, tx + 1), (g + 1, g + 6), (tz + 1, tz + 1), 'stripped_spruce_log[axis=y]')
    for y in range(g + 1, g + 8):
        m.por(tx + 1, y, tz + 2, 'ladder[facing=south,waterlogged=false]')
    for k in range(0, 17):
        t = k / 16
        x, z, y = tx - 1 - 6.5 * t, tz + 1 - 4.0 * math.sin(math.pi * t * 0.9), g + 7 - round(6 * t)
        x, z = round(x), round(z)
        for a, b in ((0, 0), (0, 1), (0, -1)):
            m.por(x + a, y + abs(b), z + b, 'yellow_concrete' if b == 0 else 'orange_concrete')
    # o trampolim
    m.caixa((17, 18), (g + 1, g + 1), (21, 21), 'smooth_quartz')
    m.caixa((17, 21), (g + 2, g + 2), (21, 21), 'smooth_quartz_slab[type=bottom,waterlogged=false]')
    # guarda-sois e espreguicadeiras
    for x, z, cor in ((17, 15, 'red'), (24, 14, 'yellow'), (36, 13, 'cyan'), (43, 17, 'red'), (13, 30, 'yellow'), (53, 28, 'cyan')):
        guarda_sol(m, x, z, cor, 505)
        for dx in (-1, 1):
            espreguicadeira(m, x + dx, z + 1)

    # --- o hotel, ao fundo: dois andares de sacadas viradas para a piscina
    x0, x1, z0, z1 = 11, 49, 38, 48
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            quarto = (x - x0) % 8
            for h in range(0, 13):
                piso = h in (0, 6, 12)
                borda = x in (x0, x1) or z == z1 or quarto == 0
                if piso:
                    b = 'smooth_quartz' if h != 0 else 'spruce_planks' if z > z0 + 2 else 'smooth_quartz'
                elif z < z0 + 3:                         # a sacada
                    pilar = z == z0 and quarto == 0
                    b = 'smooth_quartz' if pilar else 'iron_bars' if h == 7 and z == z0 and acaso(x, h, z, 506) < 0.8 else AR
                elif z == z0 + 3 and quarto:
                    b = 'glass_pane' if quarto in (1, 2, 6, 7) and h % 6 in (1, 2, 3) and acaso(x, h, z, 507) < 0.6 else AR if quarto in (3, 4, 5) and h % 6 <= 4 or quarto in (1, 2, 6, 7) and h % 6 <= 3 else 'orange_terracotta'
                elif borda:
                    b = ('orange_terracotta' if h % 6 == 5 else 'white_concrete') if x in (x0, x1) or z == z1 else 'white_terracotta'
                    if z == z1 and quarto == 4 and h % 6 in (2, 3):
                        b = 'glass_pane'
                else:
                    b = AR
                m.por(x, g + h, z, b)
    for x in range(x0, x1 + 1):                          # a platibanda e o letreiro
        m.por(x, g + 13, z0, 'orange_terracotta')
        m.por(x, g + 13, z1, 'orange_terracotta')
    for z in range(z0, z1 + 1):
        m.por(x0, g + 13, z, 'orange_terracotta')
        m.por(x1, g + 13, z, 'orange_terracotta')
    m.caixa((24, 36), (g + 14, g + 18), (z0, z0), AR)
    desenho(m, 34, g + 18, z0, BANANA, {'Y': 'yellow_concrete', 'B': 'brown_concrete'})
    for x in (26, 34):
        m.por(x, g + 14, z0, 'iron_bars')
    # os corredores entre os quartos e as escadas de mao de servico
    for x in range(x0 + 8, x1, 8):
        for h in (1, 2, 3, 7, 8, 9):
            m.por(x, g + h, z1 - 2, AR)
    for x in (x0 + 1, x1 - 1):
        for h in range(1, 13):
            m.por(x, g + h, z1 - 1, 'ladder[facing=north,waterlogged=false]')
            if h in (6, 12):
                m.por(x, g + h, z1 - 2, 'smooth_quartz')
    # a mobilia: cama, tapete e criado-mudo em cada quarto
    for i in range(4):
        for andar in (0, 6):
            qx = x0 + 8 * i + 2
            cor = ('cyan', 'yellow', 'red', 'orange')[(i + andar // 6) % 4]
            for dx, parte in ((0, 'head'), (1, 'foot')):
                m.por(qx + dx if i else qx + 1 + dx, g + andar + 1, z1 - 4, '%s_bed[facing=west,occupied=false,part=%s]' % (cor, parte))
            m.por(qx + 4, g + andar + 1, z1 - 1, 'spruce_planks')
            m.por(qx + 4, g + andar + 2, z1 - 1, 'potted_%s' % ('cactus', 'bamboo', 'red_tulip', 'dead_bush')[i])
            for dx in (1, 2, 3):
                for dz in (4, 5):
                    if m.ar(qx + dx, g + andar + 1, z0 + dz):
                        m.por(qx + dx, g + andar + 1, z0 + dz, cor + '_carpet')
    # a areia entrou no terreo, e um pedaco do canto leste desabou
    rombo(m, 45, g + 10, 40, 6.4, 508, g, 0.9)
    rombo(m, 17, g + 13, 46, 3.6, 509, g + 6)
    entulho(m, 47, 36, 4, 510, ('smooth_quartz', 'white_concrete', 'orange_terracotta'), 0.7, 2)
    for x in range(x0 + 1, x1):
        for z in range(z0, z1):
            if m.ver(x, g, z) in ('smooth_quartz', 'spruce_planks') and mancha(x, z, 511) < 0.42 - (z - z0) * 0.04:
                m.por(x, g, z, 'sand')
    m.bau_em(22, g + 1, z1 - 1, 'north', 'ucdm:chests/beach_resort')
    m.bau_em(38, g + 7, z1 - 1, 'north', 'ucdm:chests/beach_resort')
    m.bau_em(14, g + 7, z1 - 1, 'north', 'ucdm:chests/beach_resort')

    # --- o quiosque de sapé, com o balcao em volta
    kx, kz = 47, 11
    for x in range(kx - 3, kx + 4):
        for z in range(kz - 3, kz + 4):
            if abs(x - kx) == 3 and abs(z - kz) == 3:
                m.caixa((x, x), (g + 1, g + 3), (z, z), 'ucdm:banana_stem[axis=y]')
            elif max(abs(x - kx), abs(z - kz)) == 2:
                m.por(x, g + 1, z, 'ucdm:banana_planks' if x != kx + 2 or z != kz else AR)
                m.por(x, g, z, 'ucdm:banana_planks')
    for k in range(5):
        r = 4 - k
        for x in range(kx - r, kx + r + 1):
            for z in range(kz - r, kz + r + 1):
                if max(abs(x - kx), abs(z - kz)) == r and acaso(x, k, z, 512) < 0.93:
                    m.por(x, g + 4 + k, z, 'hay_block[axis=%s]' % ('x' if abs(z - kz) == r else 'z'))
    for x, z, b in ((kx - 2, kz - 1, 'yellow_stained_glass'), (kx - 2, kz + 1, 'orange_stained_glass'), (kx, kz - 2, 'potted_bamboo')):
        m.por(x, g + 2, z, b)
    m.barril(kx + 1, g + 1, kz + 1)
    m.bau_em(kx, g + 1, kz + 1, 'north', 'ucdm:chests/beach_resort')
    for x, z in ((kx - 4, kz - 1), (kx - 4, kz + 1)):
        m.solto(x, z, 'spruce_fence')
        m.solto(x, z, 'red_carpet', g + 2)
    # --- o bangalo sobre estacas
    bx, bz = 11, 11
    for x in range(bx - 3, bx + 4):
        for z in range(bz - 3, bz + 4):
            borda = abs(x - bx) == 3 or abs(z - bz) == 3
            m.por(x, g + 1, z, 'ucdm:banana_planks')
            for h in range(2, 6):
                m.por(x, g + h, z, ('ucdm:banana_stem[axis=y]' if abs(x - bx) == 3 and abs(z - bz) == 3 else 'ucdm:banana_planks' if h != 3 or (x + z) % 3 else AR) if borda and h < 5 else AR)
    for k in range(5):
        r = 4 - k
        for x in range(bx - r, bx + r + 1):
            for z in range(bz - r, bz + r + 1):
                if max(abs(x - bx), abs(z - bz)) == r:
                    m.por(x, g + 5 + k, z, 'hay_block[axis=%s]' % ('x' if abs(z - bz) == r else 'z'))
                elif k < 4:
                    m.por(x, g + 5 + k, z, AR)
    m.caixa((bx + 3, bx + 3), (g + 2, g + 4), (bz, bz + 1), AR)
    m.por(bx + 4, g + 1, bz, escada('ucdm:banana', 'west'))
    m.por(bx + 4, g + 1, bz + 1, escada('ucdm:banana', 'west'))
    m.por(bx - 2, g + 2, bz + 2, 'cyan_bed[facing=west,occupied=false,part=head]')
    m.por(bx - 1, g + 2, bz + 2, 'cyan_bed[facing=west,occupied=false,part=foot]')
    m.bau_em(bx - 2, g + 2, bz - 2, 'south', 'ucdm:chests/beach_resort')
    # --- bananeiras, a rede de volei e o que o mar trouxe
    for x, z, h, rumo in ((5, 21, 8, 30), (8, 34, 9, 340), (22, 8, 7, 80), (37, 7, 8, 120), (55, 22, 9, 190), (56, 35, 8, 210), (21, 33, 7, 270), (37, 33, 9, 250), (6, 42, 8, 10), (54, 43, 7, 160)):
        if m.ver(x, g, z):
            palmeira(m, x, z, h, rumo)
    for z in (18, 24):
        m.caixa((9, 9), (g + 1, g + 3), (z, z), 'spruce_fence')
    for z in range(19, 24):
        if z != 21:
            m.caixa((9, 9), (g + 2, g + 3), (z, z), 'white_stained_glass_pane')
    m.solto(12, 22, 'white_wool')
    for x, z in ((34, 5), (26, 10), (50, 20), (15, 36), (56, 28)):
        m.solto(x, z, 'dead_bush')
    for x, z in ((15, 24), (54, 38)):
        m.por(x, g, z, 'sand')
        m.gerador(x, g + 1, z, 'ucdm:bananosaurus', corrente=False, quantos=1, limite=2, espera=(600, 1800), de_dia=True)
    return m, 'beach_resort', (5, 8), 4


# ---------------------------------------------------------------------------------------------------- Usina Inundada
def usina():
    g, F = 13, 2                                         # a agua fica rente ao passadico, na camada g
    m = Obra(61, 36, 57, g, (30, 3))
    x0, x1, z0, z1, alto = 7, 53, 11, 36, 12

    def concreto(x, y, z):
        return escolher(mancha(x + z, y * 2, 521), (0.2, 'gray_concrete' if y > g else 'mossy_cobblestone'), (0.16, 'cyan_terracotta'), (1, 'light_gray_concrete'))

    # a esplanada
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if 2 <= x <= 58 and 3 <= z <= 54:
                canto = min(x - 2, 58 - x) + min(z - 3, 54 - z)
                if canto < 3:
                    continue
                m.por(x, g - 1, z, 'light_gray_concrete')
                m.por(x, g, z, 'moss_block' if mancha(x, z, 522) < 0.16 else 'smooth_stone' if (x % 6 == 0 or z % 6 == 0) else 'polished_andesite')
                for y in range(g + 1, m.tam[1] if z > z1 else g + 7):
                    m.por(x, y, z, AR)
    # o salao das turbinas
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            borda = x in (x0, x1) or z in (z0, z1)
            k = (x - x0 if z in (z0, z1) else z - z0 - 1) % 6
            beira = x - x0 < 5 or x1 - x < 5 or z - z0 < 5 or z1 - z < 5
            for y in range(F - 1, g + alto + 1):
                h = y - g
                if borda:
                    b = 'gray_concrete' if k == 0 or h in (0, 1, alto) else ('glass_pane' if acaso(x, y, z, 523) < 0.55 else AR) if 3 <= h <= 9 and 2 <= k <= 4 else concreto(x, y, z)
                elif y <= F:
                    b = concreto(x, y, z) if y < F else 'dark_prismarine' if (x // 3 + z // 3) % 2 else 'gray_concrete'
                elif h <= 0:
                    b = 'waxed_oxidized_cut_copper' if h == 0 and beira else AGUA
                elif h == alto:
                    b = 'light_gray_concrete' if (x - x0) % 6 == 0 or (z - z0) % 6 in (0, 1) or z in (z0 + 1, z1 - 1) else 'glass' if acaso(x, y, z, 524) < 0.55 else AR
                else:
                    b = AR
                m.por(x, y, z, b)
    # partes do passadico cederam: ali so ha agua
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if m.ver(x, g, z) == 'waxed_oxidized_cut_copper' and mancha(x, z, 525) < 0.2 and (x - x0 > 1 and x1 - x > 1 and z - z0 > 2 and z1 - z > 1):
                m.por(x, g, z, AGUA)
    for x in range(x0 + 1, x1):                          # o guarda-corpo
        for z in range(z0 + 1, z1):
            if m.ver(x, g, z) == 'waxed_oxidized_cut_copper' and m.ar(x, g + 1, z) and (x - x0 == 4 or x1 - x == 4 or z - z0 == 4 or z1 - z == 4) and x0 + 4 <= x <= x1 - 4 and z0 + 4 <= z <= z1 - 4 and acaso(x, 0, z, 526) < 0.62 and (x - x0) % 12:
                m.por(x, g + 1, z, 'iron_bars')
    # as tres turbinas: caracol e palhetas no fundo, eixo, e o gerador de bobinas acima da agua
    cz = 24
    for cx in (17, 30, 43):
        disco(m, cx, cz, 4.4, (F + 1, F + 3), lambda x, y, z, d: 'waxed_cut_copper' if d > 3.3 and not (z < cz - 2 and abs(x - cx) < 2) else AGUA)
        for i in range(8):
            a = math.pi / 4 * i
            for k in (1, 2, 3):
                m.por(round(cx + math.cos(a) * k), F + 1 + (i + k) % 2, round(cz + math.sin(a) * k), 'iron_block')
        disco(m, cx, cz, 1.5, (F + 1, g - 2), lambda x, y, z, d: 'iron_block' if d < 0.5 else 'waxed_weathered_copper' if y % 4 == 0 else AGUA if d > 1.1 else 'waxed_copper_block')
        disco(m, cx, cz, 3.4, (g - 1, g + 3), lambda x, y, z, d: ('waxed_cut_copper' if y == g - 1 else 'yellow_concrete' if (x + z) % 4 < 2 else 'black_concrete') if y in (g - 1, g) else 'gray_concrete' if d < 2.2 else BOBINA if y < g + 3 else 'waxed_copper_block')
        disco(m, cx, cz, 1.5, (g + 4, g + 5), 'iron_block')
        m.por(cx, g + 6, cz, 'lightning_rod[facing=up,powered=false,waterlogged=false]')
        # a ponte ate o passadico da frente
        for z in range(z0 + 5, cz - 3):
            for x in (cx - 1, cx, cx + 1):
                if m.ver(x, g, z) == AGUA:
                    m.por(x, g, z, 'waxed_oxidized_cut_copper')
    # a do meio esta quebrada: bobinas caidas no fundo e na ponte
    rombo(m, 32, g + 3, cz - 2, 2.4, 527, g)
    for x, y, z in ((26, F + 1, 18), (27, F + 1, 18), (34, F + 1, 19), (34, F + 2, 19), (24, F + 1, 31), (49, F + 1, 20), (11, F + 1, 29), (12, F + 1, 29)):
        m.por(x, y, z, BOBINA)
    # a ponte rolante amarela, parada no alto
    for z in (z0 + 1, z1 - 1):
        m.caixa((x0 + 1, x1 - 1), (g + 9, g + 9), (z, z), 'gray_concrete')
    for x in (36, 38):
        m.caixa((x, x), (g + 10, g + 10), (z0 + 1, z1 - 1), 'yellow_concrete')
    m.caixa((36, 38), (g + 10, g + 11), (26, 28), 'yellow_concrete')
    for y in range(g + 6, g + 10):
        m.por(37, y, 27, 'chain[axis=y,waterlogged=false]')
    m.por(37, g + 5, 27, 'iron_block')
    # algas e limo
    for x in range(x0 + 1, x1):
        for z in range(z0 + 1, z1):
            if m.ver(x, F, z) and m.ver(x, F + 1, z) == AGUA and m.ver(x, g, z) == AGUA:
                v = acaso(x, 0, z, 528)
                if v < 0.12:
                    topo_ = F + 2 + int(acaso(x, 1, z, 528) * 6)
                    if all(m.ver(x, y, z) == AGUA for y in range(F + 1, topo_ + 2)):
                        for y in range(F + 1, topo_):
                            m.por(x, y, z, 'kelp_plant')
                        m.por(x, topo_, z, 'kelp[age=25]')
                elif v < 0.36:
                    m.por(x, F + 1, z, 'seagrass')
    # entrada e sala de controle, num mezanino a oeste
    m.caixa((28, 32), (g + 1, g + 5), (z0, z0), AR)
    for x in (27, 33):
        m.caixa((x, x), (g + 1, g + 6), (z0, z0), 'yellow_concrete')
    m.caixa((27, 33), (g + 6, g + 6), (z0, z0), lambda x, y, z: 'yellow_concrete' if x % 2 else 'black_concrete')
    m.caixa((x0 + 1, x0 + 7), (g + 5, g + 5), (17, 31), 'gray_concrete')
    m.caixa((x0 + 7, x0 + 7), (g + 6, g + 8), (17, 31), lambda x, y, z: 'gray_concrete' if y == g + 6 else 'cyan_stained_glass' if acaso(x, y, z, 529) < 0.6 else AR)
    m.caixa((x0 + 4, x0 + 4), (g + 1, g + 4), (17, 17), 'gray_concrete')
    m.caixa((x0 + 4, x0 + 4), (g + 1, g + 4), (31, 31), 'gray_concrete')
    for y in range(g + 1, g + 6):
        m.por(x0 + 1, y, 16, 'ladder[facing=east,waterlogged=false]')
    for z in range(20, 29):                              # os paineis
        m.por(x0 + 6, g + 6, z, ('observer[facing=west,powered=false]', 'redstone_lamp[lit=false]', 'waxed_copper_block')[z % 3])
        if z % 3 != 1:
            m.por(x0 + 1, g + 6, z, 'polished_blackstone')
            m.por(x0 + 1, g + 7, z, 'redstone_lamp[lit=false]' if z % 2 else 'observer[facing=west,powered=false]')
    m.por(x0 + 4, g + 6, 24, escada('waxed_cut_copper', 'west'))
    m.bau_em(x0 + 2, g + 6, 30, 'north', 'ucdm:chests/flooded_power_plant')
    # baus: um no passadico, dois no fundo
    m.por(x1 - 1, g, 30, 'waxed_oxidized_cut_copper')
    m.bau_em(x1 - 1, g + 1, 30, 'west', 'ucdm:chests/flooded_power_plant')
    for x, z in ((23, 30), (37, 18)):
        for y in range(F + 1, g + 1):
            if (m.ver(x, y, z) or '').split('[')[0] in ('kelp', 'kelp_plant', 'seagrass'):
                m.por(x, y, z, AGUA)
        m.por(x, F + 1, z, 'chest[facing=north,type=single,waterlogged=true]', {'id': (STRING, 'minecraft:chest'), 'LootTable': (STRING, 'ucdm:chests/flooded_power_plant')})
    # --- a barragem, em curva, com tres comportas e os condutos que descem ate as turbinas
    crista = g + 17

    def eixo(x):
        return 41 + round(5 * ((x - 30) / 28) ** 2)

    for x in range(3, 58):
        for y in range(g + 1, crista + 1):
            for z in range(eixo(x) - (crista - y) // 6, eixo(x) + 4 + (crista - y) // 6):
                m.por(x, y, z, 'gray_concrete' if (x - 3) % 9 == 0 or y in (crista, crista - 1) else concreto(x, y, z))
        for z in (eixo(x), eixo(x) + 3):                 # o parapeito
            if x % 3:
                m.por(x, crista + 1, z, 'iron_bars')
            else:
                m.por(x, crista + 1, z, 'gray_concrete')
    for cx in (17, 30, 43):
        for dx in (-3, 3):                               # as torres das comportas
            for z in (eixo(cx + dx), eixo(cx + dx) + 3):
                m.caixa((cx + dx, cx + dx), (crista + 1, crista + 4), (z, z), 'yellow_concrete')
        m.caixa((cx - 3, cx + 3), (crista + 5, crista + 5), (eixo(cx), eixo(cx) + 3), 'gray_concrete')
        for x in range(cx - 2, cx + 3):
            m.por(x, crista + 1, eixo(x), AR)
            m.por(x, crista + 1, eixo(x) + 3, 'iron_bars')
        for k in range(0, 9):                            # o conduto: da barragem, por cima do telhado baixo, para dentro
            y, z = g + 7 - k // 2, eixo(cx) - k
            for a in range(-2, 3):
                for b in range(-2, 3):
                    d = math.hypot(a, b)
                    if d < 2.6 and z > z1 - 3 and y + b > g:
                        m.por(cx + a, y + b, z, ('waxed_oxidized_copper' if k % 3 else 'waxed_weathered_copper') if d > 1.5 else AR)
    for y in range(g + 1, crista + 1):                   # escada de servico ate a crista, na face da frente
        m.por(8, y, eixo(8) - (crista - g - 1) // 6 - 1, 'ladder[facing=north,waterlogged=false]')
        for z in range(eixo(8) - (crista - g - 1) // 6, eixo(8)):
            m.por(8, y, z, 'gray_concrete')
    m.por(8, crista + 1, eixo(8), AR)
    m.bau_em(50, crista + 1, eixo(50) + 1, 'west', 'ucdm:chests/flooded_power_plant')
    # --- o patio da frente: transformadores e a torre de transmissao enferrujada
    for x, z in ((10, 6), (14, 6), (46, 6), (50, 6)):
        m.caixa((x, x + 1), (g + 1, g + 1), (z, z + 1), 'gray_concrete')
        m.caixa((x, x + 1), (g + 2, g + 3), (z, z + 1), BOBINA)
        m.por(x, g + 4, z, 'lightning_rod[facing=up,powered=false,waterlogged=false]')
        m.por(x + 1, g + 4, z + 1, 'lightning_rod[facing=up,powered=false,waterlogged=false]')
    for y in range(g + 1, g + 19):
        r = max(0, 3 - (y - g) // 5)
        for dx in (-r, r):
            for dz in (-r, r):
                m.por(20 + dx, y, 6 + dz if 6 + dz > 3 else 4, FERRUGEM)
        if (y - g) % 5 == 0:
            for a in range(-r - 1, r + 2):
                m.por(20 + a, y, 6 - min(r, 2), 'iron_bars') if abs(a) < r else None
                m.por(20 + a, y, 6 + r, 'iron_bars') if abs(a) < r else None
    for y in (g + 13, g + 17):
        for a in range(-4, 5):
            m.por(20 + a, y, 6, FERRUGEM)
        for a in (-4, 4):
            m.por(20 + a, y - 1, 6, 'chain[axis=y,waterlogged=false]')
            m.por(20 + a, y - 2, 6, BOBINA)
    rombo(m, x1, g + 5, 20, 4.6, 530, g)
    entulho(m, 55, 21, 3, 531, ('light_gray_concrete', 'gray_concrete'), 0.6, 1)
    for x, z in ((23, 20), (37, 28), (13, 20), (48, 28)):
        for y in range(F + 1, g + 1):
            if (m.ver(x, y, z) or '').split('[')[0] in ('kelp', 'kelp_plant', 'seagrass'):
                m.por(x, y, z, AGUA)
        if x in (23, 37):
            m.por(x, F + 1, z, 'mossy_cobblestone')
            m.por(x, F + 2, z, 'mossy_cobblestone')
            m.gerador(x, F + 3, z, 'ucdm:bogaras', corrente=False, quantos=2, limite=4, espera=(200, 800), de_dia=True, luz=15)
    return m, 'flooded_power_plant', (3, 4), 3


# --------------------------------------------------------------------------------------------------- Arena de Pedra
def arena():
    g, c = 5, 31
    m = Obra(63, 26, 63, g, (31, 2))

    def dist(x, z):
        return math.hypot(x - c, z - c)

    def solo(x, y, z, fundo):
        if fundo:
            return 'dirt'
        d = dist(x, z)
        if d < 14.5:
            return escolher(mancha(x * 2, z * 2, 541), (0.42, 'coarse_dirt'), (0.22, 'gravel'), (0.18, 'packed_mud'), (1, 'sand'))
        if d <= 27:
            return escolher(mancha(x * 2, z * 2, 540), (0.3, 'mossy_cobblestone'), (0.14, 'gravel'), (1, 'polished_andesite'))
        return escolher(mancha(x, z, 542), (0.3, 'coarse_dirt'), (0.1, 'gravel'), (1, CESPEDE))

    relevo(m, elipse(c, c, 30.5, 30.5, 543, 1.4), lambda x, z: g, solo, m.tam[1], 4)

    def pedra(x, y, z):
        v = mancha(x + z, y * 2, 544)
        return 'mossy_stone_bricks' if v < 0.24 else 'cracked_stone_bricks' if v < 0.38 else 'stone_bricks' if (y - g) % 4 else 'polished_andesite'

    def tunel(x, z):
        """As quatro entradas, de cinco de largura."""
        return min(abs(x - c), abs(z - c)) <= 2

    def arquibancada(d):
        return 4 + int((d - 14.5) / 1.25)

    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            d = dist(x, z)
            if not 14.5 <= d <= 27:
                continue
            graus = math.degrees(math.atan2(z - c, x - c)) % 360
            vao = abs(graus % 15 - 7.5) * math.radians(1) * d        # distancia ao meio do vao de cada arco
            if d <= 25:
                alto = arquibancada(d)
                corredor = 18.6 <= d <= 21.6
                for h in range(1, alto + 1):
                    b = pedra(x, g + h, z)
                    if h == alto:
                        b = 'smooth_stone' if d > 15.6 and mancha(x, z, 545) > 0.25 else 'mossy_stone_bricks' if d > 15.6 else 'chiseled_stone_bricks'
                    if corredor and h <= 4 or tunel(x, z) and h <= 6 - (min(abs(x - c), abs(z - c)) == 2):
                        b = AR if h < alto else b
                    m.por(x, g + h, z, b)
                if d < 15.6:                              # a mureta da primeira fila
                    m.por(x, g + alto + 1, z, 'stone_brick_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]' if (x + z) % 2 else AR)
            else:
                for h in range(1, 17):                    # a fachada: dois andares de arcos
                    piso = h in (7, 14, 15)
                    arco = vao < 1.9 and (h <= 5 or 9 <= h <= 12) or vao < 1.1 and h in (6, 13)
                    b = 'polished_andesite' if piso else AR if arco else pedra(x, g + h, z)
                    if tunel(x, z) and h <= 6:
                        b = AR
                    if h == 16 and not (int(graus / 3.6) % 2):
                        b = AR
                    m.por(x, g + h, z, b)
    # escadas de mao: do corredor para as arquibancadas
    for x, z in ((45, 45), (17, 17)):
        s = 1 if x > c else -1
        for y in range(g + 1, g + arquibancada(dist(x, z + s)) + 1):
            m.por(x, y, z + s, 'stone_bricks')
            m.por(x, y, z, 'ladder[facing=%s,waterlogged=false]' % ('north' if s > 0 else 'south'))
        for w in range(1, 4):
            m.por(x, g + arquibancada(dist(x, z)) + w, z, AR)
    # os muros quebrados: tres brechas de cima a baixo e mordidas na fachada
    for graus, r, h in ((35, 7.0, 9), (205, 8.0, 10), (325, 5.4, 11)):
        a = math.radians(graus)
        rombo(m, round(c + math.cos(a) * 22), g + h, round(c + math.sin(a) * 22), r, 546 + graus, g)
        entulho(m, round(c + math.cos(a) * 14), round(c + math.sin(a) * 14), 5, 547 + graus, ('stone_bricks', 'cobblestone', 'mossy_stone_bricks', 'cracked_stone_bricks'), 0.6, 3)
        entulho(m, round(c + math.cos(a) * 25), round(c + math.sin(a) * 25), 5, 548 + graus, ('stone_bricks', 'cobblestone', 'mossy_stone_bricks', 'cracked_stone_bricks'), 0.7, 4)
    for graus, r in ((70, 3.4), (110, 2.8), (160, 3.6), (250, 3.0), (290, 3.6), (345, 2.8)):
        a = math.radians(graus)
        rombo(m, round(c + math.cos(a) * 26), g + 15, round(c + math.sin(a) * 26), r, 549 + graus, g + 7)
    # marcas de chifrada no muro de dentro
    for graus in (15, 60, 125, 150, 235, 300):
        a = math.radians(graus)
        rombo(m, round(c + math.cos(a) * 15), g + 2, round(c + math.sin(a) * 15), 1.8, 550 + graus, g)
    # o camarote, no sul: dossel sobre colunas e o trono
    for x in range(c - 4, c + 5):
        for z in range(50, 55):
            m.por(x, g + 9, z, 'polished_andesite')
            for h in range(10, 16):
                m.por(x, g + h, z, AR)
            m.por(x, g + 15, z, 'red_wool' if (x - c) % 2 == 0 else 'white_wool') if mancha(x * 2, z * 2, 551) > 0.2 else None
            for h in range(7, 9):
                m.por(x, g + h, z, pedra(x, g + h, z))
    for x in (c - 4, c + 4):
        for z in (50, 54):
            m.caixa((x, x), (g + 10, g + 14), (z, z), 'quartz_pillar[axis=y]')
    m.caixa((c - 1, c + 1), (g + 10, g + 10), (53, 54), 'chiseled_stone_bricks')
    m.por(c, g + 11, 54, 'chiseled_quartz_block')
    m.por(c, g + 11, 53, escada('stone_brick', 'south'))
    m.bau_em(c + 3, g + 10, 53, 'north', 'ucdm:chests/stone_arena')
    m.bau_em(c - 3, g + 10, 53, 'north', 'ucdm:chests/stone_arena')
    # os degraus que levam a ele, dos dois lados
    for x in list(range(c - 7, c - 4)) + list(range(c + 5, c + 8)):
        for z in range(48, 55):
            h = arquibancada(dist(x, z))
            for w in range(1, 4):
                if m.dentro((x, g + h + w, z)) and dist(x, z) <= 25:
                    m.por(x, g + h + w, z, AR)
    # baus no corredor
    for graus, lado in ((68, 'north'), (248, 'south')):
        a = math.radians(graus)
        x, z = round(c + math.cos(a) * 20.2), round(c + math.sin(a) * 20.2)
        for y in (g + 1, g + 2):
            m.por(x, y, z, AR)
        m.bau_em(x, g + 1, z, lado, 'ucdm:chests/stone_arena')
    # no meio da areia: um altar baixo com chifres de osso e oito pedras em pe, algumas tombadas
    disco(m, c, c, 2.6, (g, g), 'chiseled_stone_bricks')
    for lado in (-1, 1):
        for k, (dx, h) in enumerate(((2, 1), (3, 2), (4, 3), (4, 4), (4, 5), (3, 6), (3, 7))):
            m.por(c + lado * dx, g + h, c, deitado('y' if k > 1 else 'x'))
            if k < 3:
                m.por(c + lado * dx, g + h - 1, c, deitado('y'))
    m.gerador(c, g + 1, c, 'ucdm:stonestake', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    for i in range(8):
        a = math.pi / 4 * i + math.pi / 8
        x, z = round(c + math.cos(a) * 9.5), round(c + math.sin(a) * 9.5)
        if i in (2, 5):                                  # tombada
            for k in range(5):
                m.por(x + k - 2, g + 1, z, pedra(x + k, g + 1, z))
        else:
            for k in range(1, (6, 5, 0, 7, 4, 0, 6, 3)[i] + 1):
                m.por(x, g + k, z, pedra(x, g + k, z))
                if k < 3:
                    m.por(x + 1, g + k, z, pedra(x + 1, g + k, z))
    m.gerador(c + 6, g + 1, c + 1, 'ucdm:stonestake', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    for x, z in ((24, 27), (38, 36), (27, 38), (36, 23)):
        m.solto(x, z, deitado('x' if x % 2 else 'z'))
    liquens(m, lambda x, y, z: g + 1 < y < g + 5 and 17 < dist(x, z) < 23, 554, 0.05)
    # musgo e capim pelas arquibancadas
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            y = topo(m, x, z)
            if 15.6 < dist(x, z) < 25 and y < m.tam[1] and str(m.ver(x, y - 1, z)).startswith('mossy') and m.ar(x, y, z) and acaso(x, 0, z, 552) < 0.4:
                m.por(x, y, z, 'moss_carpet')
    mato(m, 553, 0.25, lambda x, z: dist(x, z) > 27.5 and not tunel(x, z))
    return m, 'stone_arena', (3, 4), 5


# ----------------------------------------------------------------------------------------- Santuario dos Ulliemurus
def santuario():
    g, c = 5, 33
    m = Obra(67, 36, 67, g, (33, 2))
    alto = 17                                            # a altura do pescoco: os cochos ficam la em cima

    def dist(x, z):
        return math.hypot(x - c, z - c)

    def solo(x, y, z, fundo):
        d = dist(x, z)
        if fundo:
            return 'dirt'
        if d > 27 and not (abs(x - c) <= 3 and z < c):
            return escolher(mancha(x, z, 561), (0.16, 'moss_block'), (0.12, 'coarse_dirt'), (1, CESPEDE))
        if mancha(x, z, 562) < 0.24:
            return 'moss_block' if mancha(x, z, 562) < 0.12 else CESPEDE
        if int(d) % 7 == 6:
            return 'orange_terracotta'
        raio = abs((math.degrees(math.atan2(z - c, x - c)) + 22.5) % 45 - 22.5) * math.radians(1) * d
        return 'cut_sandstone' if raio < 1.1 else 'smooth_sandstone'

    relevo(m, elipse(c, c, 32.5, 32.5, 563, 1.6), lambda x, z: g, solo, m.tam[1], 4)

    def pedra(x, y, z):
        v = mancha(x + z, y * 2, 564)
        return 'mossy_cobblestone' if v < 0.12 else 'cut_sandstone' if v < 0.4 else 'smooth_sandstone'

    # as oito torres; duas cairam
    torres = {}
    for i in range(8):
        a = math.pi / 4 * i + math.pi / 8
        torres[i] = (round(c + math.cos(a) * 25), round(c + math.sin(a) * 25), {1: 8, 4: 11}.get(i, alto))
    for i, (tx, tz, h) in torres.items():
        inteira = h == alto
        disco(m, tx, tz, 3.4, (g + 1, g + h), lambda x, y, z, d: None if not inteira and y - g > h - 3 * abs(onda(x * 3, 0, z * 3, 565 + i)) - 1 else
              'orange_terracotta' if (y - g) in (5, 6, 12) else AR if (y - g) in (8, 9, 10) and min(abs(x - tx), abs(z - tz)) == 0 else pedra(x, y, z), 2.3)
        disco(m, tx, tz, 2.3, (g + 1, g + h), AR)
        # a porta, virada para o centro
        n = math.hypot(c - tx, c - tz)
        ux, uz = (c - tx) / n, (c - tz) / n
        for x in range(tx - 4, tx + 5):
            for z in range(tz - 4, tz + 5):
                t, w = (x - tx) * ux + (z - tz) * uz, abs((x - tx) * uz - (z - tz) * ux)
                if t > 1.5 and w < 1.3 and math.hypot(x - tx, z - tz) <= 3.5:
                    for y in range(g + 1, g + 4):
                        m.por(x, y, z, AR)
        # a escada fica do lado de fora do miolo, encostada na parede oposta a porta
        sx, sz = (0, 1 if uz < 0 else -1) if abs(uz) > abs(ux) else (1 if ux < 0 else -1, 0)
        ex, ez = tx + 2 * sx, tz + 2 * sz
        face = {(0, 1): 'north', (0, -1): 'south', (1, 0): 'west', (-1, 0): 'east'}[sx, sz]
        for y in range(g + 1, g + h + 1):
            if m.cheio(ex + sx, y, ez + sz) or inteira:
                if y <= g + h - (0 if inteira else 3):
                    m.por(ex + sx, y, ez + sz, pedra(ex + sx, y, ez + sz))
                    m.por(ex, y, ez, 'ladder[facing=%s,waterlogged=false]' % face)
        if not inteira:
            entulho(m, round(tx + ux * 6), round(tz + uz * 6), 4, 566 + i, ('smooth_sandstone', 'cut_sandstone', 'orange_terracotta'), 0.6, 3)
            continue
        # o alto: um prato largo com a borda, e o cocho de feno e folhas no meio
        disco(m, tx, tz, 4.5, (g + alto, g + alto), lambda x, y, z, d: None if (x, z) == (ex, ez) else 'cut_sandstone' if d > 3.5 else 'smooth_sandstone')
        disco(m, tx, tz, 3.4, (g + alto - 1, g + alto - 1), lambda x, y, z, d: pedra(x, y, z) if d > 2.3 else None)
        disco(m, tx, tz, 4.5, (g + alto + 1, g + alto + 1), lambda x, y, z, d: 'chiseled_sandstone' if (x + z) % 2 else laje('smooth_sandstone'), 3.7)
        disco(m, tx, tz, 3.7, (g + alto + 1, g + alto + 3), AR)
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                if (tx + dx, tz + dz) != (ex, ez):
                    m.por(tx + dx, g + alto + 1, tz + dz, 'hay_block[axis=y]' if (dx + dz) % 2 == 0 else folha('azalea_leaves'))
        m.por(tx, g + alto + 2, tz, folha('flowering_azalea_leaves'))
        if i in (0, 3, 5, 6):
            bx, bz = tx + sz * 3 - (0 if sz else 0), tz + sx * 3
            m.bau_em(bx, g + alto + 1, bz, {(0, 1): 'north', (0, -1): 'south', (1, 0): 'west', (-1, 0): 'east'}[sx, sz], 'ucdm:chests/saurian_sanctuary')
    # os arcos altos entre as torres vizinhas (menos na entrada), com trepadeiras penduradas; dois ruiram no meio
    for i in range(8):
        j = (i + 1) % 8
        if {i, j} == {5, 6}:
            continue
        (ax, az, ah), (bx, bz, bh) = torres[i], torres[j]
        n = 60
        for k in range(n + 1):
            t = k / n
            if ah != alto and t < 0.62 or bh != alto and t > 0.38:
                continue
            x, z = ax + (bx - ax) * t, az + (bz - az) * t
            if math.hypot(x - ax, z - az) < 3.2 or math.hypot(x - bx, z - bz) < 3.2:
                continue
            desce = round(5 * abs(2 * t - 1) ** 2.2)
            nx, nz = -(bz - az) / math.hypot(bx - ax, bz - az), (bx - ax) / math.hypot(bx - ax, bz - az)
            for w in (-0.9, 0, 0.9):
                px, pz = round(x + nx * w), round(z + nz * w)
                for y in range(g + 14 - desce, g + 16):
                    m.por(px, y, pz, 'orange_terracotta' if y == g + 15 else pedra(px, y, pz))
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if acaso(x, 0, z, 567) < 0.17 and dist(x, z) > 18:
                tetos = [y for y in range(g + 7, g + 16) if m.ar(x, y, z) and str(m.ver(x, y + 1, z)).split('[')[0] in ('smooth_sandstone', 'cut_sandstone', 'mossy_cobblestone')]
                if tetos and not any(math.hypot(x - tx, z - tz) < 2.6 for tx, tz, _ in torres.values()):
                    n = 2 + int(acaso(x, 1, z, 567) * 5)
                    for k in range(n):
                        y = tetos[-1] - k
                        if not m.ar(x, y, z):
                            break
                        fruto = 'true' if acaso(x, y, z, 568) < 0.3 else 'false'
                        m.por(x, y, z, 'cave_vines[age=25,berries=%s]' % fruto if k == n - 1 or not m.ar(x, y - 1, z) else 'cave_vines_plant[berries=%s]' % fruto)
    # no centro: um espelho d'agua redondo e a estatua de um Ulliemurus, so o dorso e o pescoco fora da agua
    disco(m, c, c, 9.4, (g - 3, g), lambda x, y, z, d: 'prismarine_bricks' if d > 8.2 and y == g else 'cut_sandstone' if d > 8.2 else 'dark_prismarine' if y == g - 3 else AGUA)
    marmore = lambda x, y, z, d=0: 'mossy_stone_bricks' if mancha(x + z, y * 3, 569) < 0.3 else 'polished_andesite' if (y + x) % 5 else 'polished_diorite'
    bola(m, c, g - 0.5, c + 2, 3.2, 3.4, 5.0, marmore)
    for k in range(0, 41):                               # o pescoco sobe para a frente em S e a cabeca olha para a entrada
        t = k / 40
        z = c - 2 - 4.2 * math.sin(math.pi * 0.62 * t) + 1.0 * t
        bola(m, c, g + 1 + 14 * t, z, 1.9 - 0.9 * t, 1.2, 1.9 - 0.9 * t, marmore)
    hz = c - 2 - 4.2 * math.sin(math.pi * 0.62) + 1.0
    bola(m, c, g + 15.6, hz - 1.4, 1.3, 1.3, 2.6, marmore)
    for dx in (-1, 1):
        m.por(c + dx, g + 16, round(hz - 1.6), 'ucdm:green_crystal_block')
    for k in range(1, 7):                                # a cauda
        bola(m, c, g - 0.4, c + 6 + k * 0.4, 1.1, 1.0, 1.1, marmore)
    for x in range(c - 9, c + 10):
        for z in range(c - 9, c + 10):
            if m.ver(x, g, z) == AGUA and m.ar(x, g + 1, z) and acaso(x, 0, z, 570) < 0.09:
                m.por(x, g + 1, z, 'lily_pad')
    # o portal da entrada: dois pilares mais altos que um adulto, sem verga
    for dx in (-6, 6):
        for h in range(1, 23):
            r = 1 if h < 20 else 0
            for a in range(-r, r + 1):
                for b in range(-r, r + 1):
                    m.por(c + dx + a, g + h, 6 + b, 'orange_terracotta' if h in (6, 13, 19) else 'chiseled_sandstone' if h == 20 else pedra(c + dx + a, g + h, 6 + b))
        m.por(c + dx, g + 23, 6, 'ucdm:green_crystal_block')
    # cochos e bebedouros no chao, para o filhote
    for x, z in ((17, 33), (49, 33)):
        m.caixa((x - 1, x + 1), (g + 1, g + 1), (z - 2, z + 2), lambda a, y, b: 'hay_block[axis=z]' if a == x and abs(b - z) < 2 else laje('smooth_sandstone') if (a + b) % 2 else 'cut_sandstone')
    mato(m, 571, 0.3, lambda x, z: dist(x, z) > 28 and not (abs(x - c) <= 3 and z < c), ((0.5, 'short_grass'), (0.2, 'fern'), (0.12, 'oxeye_daisy'), (1, 'large_fern')))
    for x, z, rumo, filhote in ((c - 13, c + 7, 200, False), (c + 14, c - 7, 60, False), (c - 1, c + 15, 150, True)):
        for i in range(-3, 4):
            for k in range(-3, 4):
                if str(m.ver(x + i, g + 1, z + k)).split('[')[0] in ('short_grass', 'large_fern', 'moss_carpet'):
                    m.por(x + i, g + 1, z + k, AR)
        caberia(m, 'ulliemurus', x, g + 1, z, 2.3 if filhote else 4.6, 9 if filhote else 17)
        bicho(m, 'ulliemurus', x, g + 1, z, rumo, filhote)
    return m, 'saurian_sanctuary', (5, 17), 3


def conferir_usina(m, nome, corpo):
    """A parte seca se confere a pe, sem os baus e os geradores do fundo; a inundada, a nado."""
    seco = copy.copy(m)
    seco.b = {p: e for p, e in m.b.items() if not (p[1] <= m.g and (e == 'spawner' or e.startswith('chest')))}
    conferir(seco, nome, corpo)
    conferir_piscina(m, nome)


OBRAS = (fabrica, estufa, vinicola, resort, usina, arena, santuario)


def main():
    for obra in OBRAS:
        if sys.argv[1:] and obra.__name__ not in sys.argv[1:]:
            continue
        m, nome, corpo, degrau = obra()
        (conferir_usina if obra is usina else conferir)(m, nome, corpo)
        # acima do que o terreno pode ter de desnivel ja e ceu: esse ar nao precisa ir no molde
        m.b = {p: e for p, e in m.b.items() if e != AR or p[1] <= m.g + 8}
        m.gravar(nome)
        dados = {'type': 'ucdm:surface_site', 'biomes': '#ucdm:has_structure/' + nome, 'step': 'surface_structures', 'terrain_adaptation': 'none', 'spawn_overrides': {},
                 'template': 'ucdm:' + nome, 'size': list(m.tam), 'entrance': [m.entrada[0], 0, m.entrada[1]], 'ground_layer': m.g, 'max_step': degrau}
        if obra is usina:
            dados['max_water'] = 8
        elif obra is resort:
            dados['max_water'] = 18                       # um lado pode avancar sobre o mar
        escrever(nome, dados)


if __name__ == '__main__':
    main()
