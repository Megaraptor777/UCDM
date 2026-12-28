"""Construcoes dos mobs do UCDM na superficie (SurfaceSiteStructure). Leva 1: as construcoes pequenas.

- flighter_mill  (Moinho Abandonado, Flighter)          - candy_house    (Casa de Doces, MM)
- hunter_cabin   (Cabana do Cacador, Harker)            - roadside_diner (Lanchonete de Estrada, Pancake)
- carrot_farm    (Horta Abandonada, Snakarrot)          - explorer_camp  (Acampamento dos Exploradores, Killer Kazuo)

Cada molde e calculado, sem sorteio: rodar de novo da o mesmo arquivo. A frente fica sempre em z = 0 (norte). A camada G de
cada um e a do gramado, e precisa bater com "ground_layer" em data/ucdm/worldgen/structure; "size" e "entrance" tambem. Este
script escreve esses tres campos la. O que o molde nao define fica como o terreno estiver. Nada de pedra, diorito, andesito
ou granito comuns: os veios de terra e de minerio sao gerados depois e os trocam.

Rode da raiz do projeto: python Recursos/estruturas/gerar_construcoes.py
"""
import json
import math
import os

from gerar_estruturas import AR, DOUBLE, BYTE, FLOAT, INT, LIST, STRING, AQUI, Molde, acaso, alcance, escolher, onda

DADOS = os.path.join(AQUI, '..', '..', 'src', 'main', 'resources', 'data', 'ucdm', 'worldgen', 'structure')
LADOS = {'north': (0, -1), 'south': (0, 1), 'west': (-1, 0), 'east': (1, 0)}


class Obra(Molde):
    def __init__(self, x, y, z, g, entrada):
        super().__init__(x, y, z)
        self.g, self.entrada = g, entrada

    def caixa(self, xs, ys, zs, bloco):
        """Preenche de..ate (inclusive) em cada eixo; bloco e um estado ou f(x, y, z), que pode devolver None (nao mexe)."""
        for x in range(min(xs), max(xs) + 1):
            for y in range(min(ys), max(ys) + 1):
                for z in range(min(zs), max(zs) + 1):
                    b = bloco(x, y, z) if callable(bloco) else bloco
                    if b:
                        self.por(x, y, z, b)

    def terreno(self, dentro, chao, ceu):
        """O patio: chao na camada G, o que o sustenta embaixo e ar ate a altura ceu."""
        for x in range(self.tam[0]):
            for z in range(self.tam[2]):
                if not dentro(x, z):
                    continue
                b = chao(x, z)
                if b:
                    self.por(x, self.g, z, b)
                for y in range(self.g + 1, min(ceu + 1, self.tam[1])):
                    self.por(x, y, z, AR)

    def cheio(self, x, y, z):
        return self.ver(x, y, z) not in (None, AR)

    def solto(self, x, z, estado, y=None):
        """Um bloco sobre o chao, se o lugar estiver livre."""
        y = self.g + 1 if y is None else y
        if self.ar(x, y, z) and self.cheio(x, y - 1, z):
            self.por(x, y, z, estado)

    def bau_em(self, x, y, z, lado, saque):
        self.por(x, y, z, 'chest[facing=%s,type=single,waterlogged=false]' % lado, {'id': (STRING, 'minecraft:chest'), 'LootTable': (STRING, saque)})

    def barril(self, x, y, z, lado='up'):
        self.por(x, y, z, 'barrel[facing=%s,open=false]' % lado, {'id': (STRING, 'minecraft:barrel')})


def elipse(cx, cz, rx, rz, sal, torto=1.6):
    return lambda x, z: math.hypot((x - cx) / rx, (z - cz) / rz) + onda(x, 0, z, sal) * torto / max(rx, rz) <= 1


def escada(tipo, lado, meia='bottom'):
    return '%s_stairs[facing=%s,half=%s,shape=straight,waterlogged=false]' % (tipo, lado, meia)


def laje(tipo, meia='bottom'):
    return '%s_slab[type=%s,waterlogged=false]' % (tipo, meia)


def folhas(tipo):
    return tipo + '_leaves[distance=7,persistent=true,waterlogged=false]'


def alcapao(tipo, lado, aberto='true', meia='bottom'):
    return '%s_trapdoor[facing=%s,half=%s,open=%s,powered=false,waterlogged=false]' % (tipo, lado, meia, aberto)


# ------------------------------------------------------------------------------------------------ Moinho Abandonado
def moinho():
    g = 2
    m = Obra(35, 36, 35, g, (17, 6))
    cx, cz = 17, 19
    m.terreno(elipse(17, 17, 15.5, 15.5, 1), lambda x, z: escolher(acaso(x, 0, z, 1), (0.16 + 0.14 * onda(x, 0, z, 2), 'coarse_dirt'), (0.06, 'gravel'), (1, 'grass_block[snowy=false]')), g + 5)

    def raio(h):
        return 6.6 - 0.12 * h

    def pedra(x, y, z):
        return escolher(acaso(x, y, z, 2), (0.34, 'stone_bricks'), (0.2 + 0.12 * onda(x, y, z, 3), 'mossy_stone_bricks'), (0.16, 'cracked_stone_bricks'), (0.14, 'cobblestone'), (1, 'mossy_cobblestone'))

    def reboco(x, y, z):
        return escolher(acaso(x, y, z, 3), (0.8, 'calcite'), (1, 'polished_diorite'))

    topo = 21
    for h in range(-g, topo + 1):
        y, r = g + h, raio(max(h, 0))
        for x in range(m.tam[0]):
            for z in range(m.tam[2]):
                d = math.hypot(x - cx, z - cz)
                if d > r:
                    continue
                if d > r - 1.15:
                    if h <= 5:
                        b = pedra(x, y, z)
                    elif h in (7, 14, topo):
                        b = 'stripped_dark_oak_log[axis=y]'
                    else:
                        b = reboco(x, y, z)
                    # o abandono: falhas espalhadas no reboco e o rombo do lado leste, por onde os Flighters saem
                    if h > 7 and onda(x * 2, y * 2, z * 2, 5) > 0.62 or math.hypot(y - (g + 17), z - cz) < 2.6 and x > cx:
                        b = AR
                elif h <= 0:
                    b = 'cobblestone' if h < 0 or acaso(x, y, z, 4) < 0.4 else 'spruce_planks'
                elif h in (7, 14):
                    b = 'spruce_planks' if not (abs(x - cx) <= 1 and abs(z - cz) <= 1) and acaso(x, y, z, 5) > 0.07 else AR
                else:
                    b = AR
                m.por(x, y, z, b)
    # a cupula
    for h in range(topo + 1, topo + 9):
        r = 5.3 - (h - topo - 1) * 0.72
        for x in range(m.tam[0]):
            for z in range(m.tam[2]):
                d = math.hypot(x - cx, z - cz)
                if d <= r:
                    casca = d > r - 1.5
                    m.por(x, g + h, z, ('dark_oak_planks' if (h + (x + z) % 2) % 3 else 'spruce_planks') if casca else AR)
    # escada de mao pela coluna dos fundos
    for y in range(g + 1, g + 20):
        m.por(cx, y, cz + 3, 'spruce_log[axis=y]')
        if y <= g + 14:
            m.por(cx, y, cz + 2, 'ladder[facing=north,waterlogged=false]')
    # porta arrombada e janelas
    m.caixa((cx - 1, cx + 1), (g + 1, g + 4), (cz - 7, cz - 5), AR)
    for x in (cx - 2, cx + 2):
        m.caixa((x, x), (g + 1, g + 4), (cz - 6, cz - 6), 'dark_oak_log[axis=y]')
    m.caixa((cx - 2, cx + 2), (g + 5, g + 5), (cz - 6, cz - 6), 'dark_oak_log[axis=x]')
    m.por(cx + 1, g + 1, cz - 7, alcapao('spruce', 'north'))
    for y in (g + 10, g + 11):
        m.por(cx - 5, y, cz, 'iron_bars')
        m.por(cx - 6, y, cz, AR)
    # o eixo, a engrenagem e as pas em cruz
    ey, pz = g + 17, cz - 8
    for z in range(pz, cz + 1):
        m.por(cx, ey, z, 'stripped_spruce_log[axis=z]')
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if 1.5 < math.hypot(dx, dy) < 2.7 or (dx == 0) != (dy == 0):
                m.por(cx + dx, ey + dy, cz - 2, 'spruce_planks')
    m.por(cx, ey, pz - 1, 'dark_oak_log[axis=z]')
    pano = lambda a, b: acaso(a, b, 7, 6) < 0.55 + 0.3 * onda(a, b, 0, 7)
    for i, (ux, uy) in enumerate(((0, 1), (1, 0), (0, -1), (-1, 0))):
        fim = 5 if i == 1 else 12                         # a pa quebrada
        px, py = -uy, ux                                  # para que lado fica a lona
        for k in range(1, fim + 1):
            m.por(cx + ux * k, ey + uy * k, pz, 'stripped_dark_oak_log[axis=%s]' % ('x' if ux else 'y'))
            if k >= 3:
                for w in (1, 2, 3):
                    p = (cx + ux * k + px * w, ey + uy * k + py * w, pz)
                    m.por(*p, 'spruce_fence' if w == 3 or k in (3, 8, 13) or not pano(p[0], p[1]) else 'white_wool')
    for k in range(8):                                    # o pedaco que caiu
        m.solto(24 + k // 2, 6 + k, 'stripped_dark_oak_log[axis=z]')
        if k in (1, 2, 5):
            m.solto(25 + k // 2, 6 + k, 'white_wool' if k != 2 else 'spruce_fence')
    # terreo: a mo, sacos e palha
    for x, z in ((14, 18), (14, 19), (15, 18), (15, 19)):
        m.por(x, g + 1, z, 'smooth_stone')
        m.por(x, g + 2, z, laje('smooth_stone'))
    for x, z, b in ((21, 17, 'hay_block[axis=y]'), (21, 18, 'hay_block[axis=x]'), (20, 22, 'hay_block[axis=y]'), (13, 22, 'composter[level=4]'), (19, 23, 'cobweb'), (12, 18, 'cobweb')):
        m.solto(x, z, b)
    m.solto(21, 18, 'hay_block[axis=y]', g + 2)
    m.barril(14, g + 1, 23)
    m.bau_em(20, g + 1, 15, 'west', 'ucdm:chests/flighter_mill')
    m.barril(21, g + 8, 18)
    m.bau_em(13, g + 8, 20, 'east', 'ucdm:chests/flighter_mill')
    m.bau_em(18, g + 15, 22, 'north', 'ucdm:chests/flighter_mill')
    for x, z in ((14, 17), (15, 16), (14, 19)):          # o ninho do sótão: ovos de Flighter na palha
        m.por(x, g + 14, z, 'hay_block[axis=y]')
        m.por(x, g + 15, z, 'ucdm:flighter_egg[hatch=0]')
    for x, y, z in ((14, g + 13, 17), (20, g + 13, 21), (15, g + 20, 21), (19, g + 6, 15), (14, g + 6, 22), (20, g + 12, 17), (19, g + 20, 17)):
        if m.ar(x, y, z):
            m.por(x, y, z, 'cobweb')
    m.gerador(14, g + 10, 17, 'ucdm:flighter', quantos=2, limite=4, de_dia=True)
    m.gerador(20, g + 17, 20, 'ucdm:flighter', quantos=2, limite=5, de_dia=True)
    # patio: caminho, cerca caida, trigo e carroca
    for z in range(3, 13):
        for x in range(16, 19):
            if m.ver(x, g, z) and acaso(x, 0, z, 8) < 0.8:
                m.por(x, g, z, 'dirt_path')
    for x in range(5, 12):
        for z in range(22, 30):
            if m.ver(x, g, z):
                agua = x == 8
                m.por(x, g, z, 'water[level=0]' if agua else 'farmland[moisture=7]')
                if not agua and acaso(x, 0, z, 9) < 0.7:
                    m.por(x, g + 1, z, 'wheat[age=%d]' % (3 + int(acaso(x, 1, z, 9) * 5)))
    for x in range(4, 13):
        if acaso(x, 0, 0, 10) < 0.7:
            m.solto(x, 30, 'spruce_fence')
            m.solto(x, 21, 'spruce_fence')
    for z in range(21, 31):
        if acaso(0, 0, z, 10) < 0.7:
            m.solto(4, z, 'spruce_fence')
    for x, z in ((26, 24), (27, 24), (28, 24), (26, 25), (27, 25), (28, 25)):
        m.solto(x, z, 'spruce_planks')
    for x in (26, 28):
        for z, lado in ((23, 'north'), (26, 'south')):
            m.solto(x, z, alcapao('dark_oak', lado))
    m.solto(26, 24, 'hay_block[axis=x]', g + 2)
    m.solto(29, 24, 'spruce_fence')
    matinho(m, 11)
    return m, 'flighter_mill', (1, 2), 3


def matinho(m, sal, flores=('dandelion',)):
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if m.ver(x, m.g, z) == 'grass_block[snowy=false]' and m.ar(x, m.g + 1, z):
                v = acaso(x, 0, z, sal)
                if v < 0.2:
                    m.por(x, m.g + 1, z, 'short_grass')
                elif v < 0.22:
                    m.por(x, m.g + 1, z, flores[int(v * 1e5) % len(flores)])


# ------------------------------------------------------------------------------------------------ Cabana do Cacador
def cabana():
    g = 6
    m = Obra(33, 21, 33, g, (16, 4))
    m.terreno(elipse(16, 16, 14.8, 14.8, 2), lambda x, z: escolher(acaso(x, 0, z, 21), (0.14 + 0.2 * onda(x, 0, z, 4), 'podzol[snowy=false]'), (0.12, 'coarse_dirt'), (1, 'grass_block[snowy=false]')), g + 5)
    x0, x1, z0, z1, alto = 8, 23, 12, 24, 5
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            borda = x in (x0, x1) or z in (z0, z1)
            m.por(x, g - 1, z, 'cobblestone')
            m.por(x, g, z, 'cobblestone' if borda else 'spruce_planks')
            for h in range(1, alto + 1):
                canto = x in (x0, x1) and z in (z0, z1)
                m.por(x, g + h, z, ('spruce_log[axis=y]' if canto else 'spruce_log[axis=x]' if z in (z0, z1) else 'spruce_log[axis=z]') if borda else AR)
    # telhado de duas aguas com a cumeeira em x
    meio = (z0 + z1) // 2
    for z in range(z0 - 1, z1 + 2):
        sobe = alto + 1 + (z - z0 if z <= meio else z1 - z)
        for x in range(x0 - 1, x1 + 2):
            lado = 'south' if z < meio else 'north'
            m.por(x, g + sobe, z, laje('dark_oak') if z == meio else escada('dark_oak', lado))
            if x in (x0, x1):
                for h in range(alto + 1, sobe):
                    m.por(x, g + h, z, 'spruce_planks')
            elif x0 < x < x1:
                for h in range(alto + 1, sobe):
                    m.por(x, g + h, z, AR)
    for x in (12, 19):
        for z in range(z0 + 1, z1):
            m.por(x, g + alto + 1, z, 'stripped_spruce_log[axis=z]')
    # chamine e lareira na parede oeste
    for h in range(-1, 15):
        for z in (17, 18, 19):
            m.por(x0 - 1, g + h, z, escolher(acaso(0, h, z, 22), (0.5, 'cobblestone'), (0.25, 'mossy_cobblestone'), (1, 'cobblestone')) if z != 18 or h < 14 else AR)
    m.caixa((x0, x0), (g + 1, g + 4), (17, 19), 'cobblestone')
    m.caixa((x0, x0), (g + 1, g + 2), (18, 18), AR)
    m.por(x0, g + 1, 18, 'campfire[facing=east,lit=false,signal_fire=false,waterlogged=false]')
    m.por(x0, g + 3, 18, 'chiseled_stone_bricks')
    # porta, janelas e varanda
    m.caixa((15, 16), (g + 1, g + 3), (z0, z0), AR)
    m.por(15, g + 1, z0, 'spruce_door[facing=south,half=lower,hinge=left,open=true,powered=false]')
    m.por(15, g + 2, z0, 'spruce_door[facing=south,half=upper,hinge=left,open=true,powered=false]')
    for xs, z in (((11, 12), z0), ((19, 20), z0), ((11, 12), z1)):
        for x in range(xs[0], xs[1] + 1):
            for h in (2, 3):
                m.por(x, g + h, z, 'glass_pane' if acaso(x, h, z, 23) < 0.5 else AR)
    for x in range(x0, x1 + 1):
        for z in range(z0 - 4, z0):
            m.por(x, g, z, 'spruce_planks' if acaso(x, 0, z, 24) > 0.08 else 'coarse_dirt')
            if acaso(x, 0, z, 25) > 0.12 and x < 21:
                m.por(x, g + 5 + (z - z0 + 4) // 3, z, laje('dark_oak', 'top' if (z - z0 + 4) % 3 else 'bottom'))
        if x in (8, 12, 19, 23):
            m.caixa((x, x), (g + 1, g + 4 if x < 23 else g + 2), (z0 - 4, z0 - 4), 'stripped_spruce_log[axis=y]')
        elif x not in (15, 16) and acaso(x, 0, 0, 26) > 0.25:
            m.por(x, g + 1, z0 - 4, 'spruce_fence')
    # o canto sudeste arrombado: a alcateia entrou por ali
    for x in range(14, x1 + 3):
        for y in range(g + 1, m.tam[1]):
            for z in range(13, z1 + 3):
                if math.sqrt(((x - 24) / 6.5) ** 2 + ((y - g - 4) / 6.5) ** 2 + ((z - 25) / 6.5) ** 2) + 0.18 * onda(x, y, z, 5) < 1 and m.cheio(x, y, z):
                    m.por(x, y, z, AR)
    for x, z, b in ((21, 24, 'spruce_log[axis=x]'), (22, 24, 'spruce_log[axis=x]'), (24, 22, 'spruce_log[axis=z]'), (24, 25, 'dark_oak_planks'), (20, 22, escada('dark_oak', 'west')),
                    (25, 23, laje('dark_oak')), (22, 26, 'spruce_log[axis=z]'), (22, 27, 'spruce_log[axis=z]'), (26, 26, laje('dark_oak')), (19, 23, laje('dark_oak'))):
        m.solto(x, z, b)
    # por dentro
    for x, z, b in ((9, 13, 'crafting_table'), (10, 13, 'fletching_table'), (9, 15, 'bookshelf'), (9, 21, 'bookshelf'), (22, 13, 'smithing_table'), (12, 18, 'brown_carpet'), (13, 18, 'brown_carpet'),
                    (12, 17, 'brown_carpet'), (13, 17, 'white_carpet'), (12, 19, 'white_carpet'), (13, 19, 'brown_carpet'), (14, 18, 'brown_carpet')):
        m.solto(x, z, b)
    m.por(9, g + 1, 23, 'green_bed[facing=west,occupied=false,part=head]')
    m.por(10, g + 1, 23, 'green_bed[facing=west,occupied=false,part=foot]')
    m.barril(12, g + 1, 23)
    m.bau_em(21, g + 1, 13, 'south', 'ucdm:chests/hunter_cabin')
    for z, cranio in ((15, 'skeleton_wall_skull'), (21, 'skeleton_wall_skull')):
        m.por(9, g + 3, z, cranio + '[facing=east,powered=false]')
    for x, y, z in ((9, g + 5, 13), (22, g + 5, 13), (9, g + 5, 23), (15, g + 9, 18)):
        if m.ar(x, y, z):
            m.por(x, y, z, 'cobweb')
    # a adega, com o alcapao debaixo do tapete da mesa
    for x in range(9, 17):
        for z in range(12, 19):
            borda = x in (9, 16) or z in (12, 18)
            for y in range(1, g):
                m.por(x, y, z, escolher(acaso(x, y, z, 27), (0.6, 'cobblestone'), (0.25, 'mossy_cobblestone'), (1, 'cobblestone')) if borda or y in (1, g - 1) else AR)
    m.por(15, g, 14, alcapao('spruce', 'west', 'false', 'top'))
    for y in range(2, g):
        m.por(15, y, 14, 'ladder[facing=west,waterlogged=false]')
    m.barril(10, 2, 13)
    m.barril(11, 2, 13)
    m.barril(10, 3, 13)
    m.bau_em(10, 2, 16, 'east', 'ucdm:chests/hunter_cabin')
    m.por(12, 2, 17, 'bone_block[axis=x]')
    m.por(14, 4, 17, 'cobweb')
    # patio: varal de peles, lenha, jaula arrombada, fogueira e ossada
    for x in range(3, 8):
        m.solto(x, 9 if m.ver(x, g, 9) else 10, 'spruce_fence') if x in (3, 7) else None
    for x in (4, 7):
        m.caixa((x, x), (g + 1, g + 3), (10, 10), 'spruce_fence')
    for x in range(4, 8):
        m.por(x, g + 3, 10, 'spruce_fence')
    for x in (5, 6):
        m.por(x, g + 2, 10, 'brown_wool' if x == 5 else 'white_wool')
    for z in (24, 25, 26):
        for x, h in ((4, 1), (5, 1), (6, 1), (4, 2), (5, 2)):
            if m.ver(x, g, z):
                m.por(x, g + h, z, 'spruce_log[axis=z]')
    for x in range(12, 17):
        for z in range(27, 31):
            if (x in (12, 16) or z in (27, 30)) and m.ver(x, g, z):
                for h in (1, 2):
                    if not (x in (14, 15) and z == 27) and acaso(x, h, z, 28) > 0.15:
                        m.por(x, g + h, z, 'iron_bars')
    m.solto(14, 29, 'bone_block[axis=x]')
    m.solto(25, 9, 'campfire[facing=north,lit=false,signal_fire=false,waterlogged=false]')
    for x, z in ((23, 8), (27, 9), (25, 11)):
        m.solto(x, z, 'stripped_spruce_log[axis=%s]' % ('z' if x != 25 else 'x'))
    for x, z, e in ((28, 19, 'x'), (29, 19, 'x'), (27, 21, 'z'), (28, 17, 'z')):
        m.solto(x, z, 'bone_block[axis=%s]' % e)
    m.solto(26, 18, 'skeleton_skull[powered=false,rotation=5]')
    m.gerador(18, g + 2, 20, 'ucdm:harker', corrente=False, quantos=3, limite=6, de_dia=True)
    m.por(18, g + 1, 20, 'spruce_planks')
    m.gerador(28, g + 1, 18, 'ucdm:harker', corrente=False, quantos=2, limite=5, de_dia=True)
    for z in range(3, 8):
        for x in (15, 16):
            if m.ver(x, g, z):
                m.por(x, g, z, 'dirt_path')
    for x in range(33):
        for z in range(33):
            if m.ver(x, g, z) in ('podzol[snowy=false]', 'grass_block[snowy=false]') and m.ar(x, g + 1, z) and acaso(x, 0, z, 29) < 0.14:
                m.por(x, g + 1, z, 'fern' if acaso(x, 0, z, 30) < 0.6 else 'short_grass')
    return m, 'hunter_cabin', (2, 2), 4


# ------------------------------------------------------------------------------------------------ Horta Abandonada
def horta():
    g = 14
    m = Obra(43, 26, 45, g, (21, 1))
    cx, cz = 21, 22
    m.terreno(elipse(cx, cz, 20.5, 21, 3), lambda x, z: 'grass_block[snowy=false]' if acaso(x, 0, z, 41) > 0.12 + 0.12 * onda(x, 0, z, 6) else 'coarse_dirt', g + 5)

    def terra(x, y, z):
        return escolher(acaso(x, y, z, 42), (0.45, 'dirt'), (0.27, 'rooted_dirt'), (0.18, 'coarse_dirt'), (1, 'packed_mud'))

    def cavar(oco, folga=1.8):
        """Abre o vazio onde oco(x, y, z, 0) e reveste a volta de terra, sem tampar o que ja foi aberto."""
        for x in range(m.tam[0]):
            for y in range(0, g + 1):
                for z in range(m.tam[2]):
                    if y >= 1 and oco(x, y, z, 0):
                        abertos.add((x, y, z))
                        m.por(x, y, z, AR)
                    elif (x, y, z) not in abertos and y < g and oco(x, y, z, folga):
                        m.por(x, y, z, terra(x, y, z))

    abertos = set()

    def camara(x, y, z, f):
        w = 1.1 * onda(x, y, z, 7)
        return ((x - cx) / (10.5 + w + f)) ** 2 + ((z - cz) / (10.5 + w + f)) ** 2 + (max(y - 5, 0) / (6.6 + f * 0.6)) ** 2 + (min(y - 1, 0) / (0.5 + f)) ** 2 <= 1

    def rampa(x, y, z, f):
        """A saida das Snakarrots: sobe para o sul e vira vala a ceu aberto."""
        if not 28 <= z <= 43:
            return False
        piso = 1 + max(0, z - 29)
        return abs(x - cx - 1.2 * math.sin(z * 0.5)) <= 2.3 + f and piso - f <= y <= piso + 7 + f * 0.5

    def tunel(a, b, r):
        n = 40
        pts = [tuple(a[i] + (b[i] - a[i]) * k / n for i in range(3)) for k in range(n + 1)]
        return lambda x, y, z, f: any((x - p[0]) ** 2 + ((y - p[1]) * 0.95) ** 2 + (z - p[2]) ** 2 <= (r + f) ** 2 for p in pts)

    cavar(camara)
    cavar(rampa)
    for x in range(cx - 4, cx + 5):                      # o pe da rampa, dentro da camara
        for z in range(29, 36):
            if rampa(x, 1 + z - 29, z, 0):
                for y in range(1, 1 + z - 29):
                    m.por(x, y, z, terra(x, y, z))
    # tres tocas entre os canteiros, por onde cabe o jogador
    bocas = ((6, 12), (36, 12), (35, 32))
    for bx, bz in bocas:
        dx, dz = cx - bx, cz - bz
        d = math.hypot(dx, dz)
        cavar(tunel((bx, g + 1, bz), (cx - dx / d * 8, 2.6, cz - dz / d * 8), 1.9), 1.3)
    # a superficie: quatro canteiros com valas de agua
    vazio = lambda x, z: m.ar(x, g, z)
    for qx, qz in ((8, 9), (24, 9), (8, 24), (24, 24)):
        for x in range(qx, qx + 11):
            for z in range(qz, qz + 9):
                if vazio(x, z) or not m.ver(x, g, z) or vazio(x + 1, z) or vazio(x - 1, z) or vazio(x, z + 1) or vazio(x, z - 1):
                    continue
                if (x - qx) == 5:
                    m.por(x, g, z, 'water[level=0]')
                    if not m.cheio(x, g - 1, z):
                        m.por(x, g - 1, z, 'dirt')
                elif acaso(x, 0, z, 43) < 0.8:
                    m.por(x, g, z, 'farmland[moisture=7]')
                    v = acaso(x, 1, z, 44)
                    if v < 0.6:
                        m.por(x, g + 1, z, ('carrots' if (qx + qz) % 2 else 'potatoes') + '[age=%d]' % (7 if v < 0.4 else 4))
                else:
                    m.por(x, g, z, 'coarse_dirt')
                    if acaso(x, 2, z, 45) < 0.2:
                        m.por(x, g + 1, z, 'dead_bush')
    # montes de terra em volta das tocas
    for bx, bz in bocas:
        for x in range(bx - 5, bx + 6):
            for z in range(bz - 5, bz + 6):
                d = math.hypot(x - bx, z - bz)
                if m.ver(x, g, z) and not vazio(x, z) and 2.3 < d < 4.4 and z < bz + 3:
                    m.por(x, g, z, 'dirt')
                    m.por(x, g + 1, z, terra(x, 0, z))
                    if d < 3.4 and acaso(x, 3, z, 46) < 0.6:
                        m.por(x, g + 2, z, terra(x, 1, z))
    # cenouras gigantes: as folhas em cima, a ponta pendurada na camara
    for ax, az, comp in ((15, 19, 9), (27, 18, 10), (21, 14, 8), (16, 28, 8)):
        for k in range(comp + 1):
            r = 2.45 * (1 - (k / (comp + 1)) ** 1.6) + 0.25
            for x in range(ax - 3, ax + 4):
                for z in range(az - 3, az + 4):
                    if math.hypot(x - ax, z - az) <= r and not (z > 27 and abs(x - cx) < 3):
                        m.por(x, g + 1 - k, z, 'orange_terracotta' if k % 3 == 2 else 'orange_concrete')
        for dx, dz, h in ((0, 0, 5), (1, 0, 3), (-1, 0, 4), (0, 1, 4), (0, -1, 3), (2, 1, 2), (-1, -2, 2)):
            for k in range(h):
                m.por(ax + dx + (dx if k > 2 else 0), g + 2 + k, az + dz + (dz if k > 2 else 0), folhas('oak' if k % 2 else 'azalea'))
    # cerca com falhas, porteira e espantalho
    for i in range(4, 39):
        for x, z in ((i, 5), (i, 38), (4, i), (38, i)):
            if (x, z) != (21, 5) and abs(x - 21) > (1 if z == 5 else 3) and acaso(x, 0, z, 47) < 0.74 and m.ver(x, g, z) and not vazio(x, z):
                m.solto(x, z, 'oak_fence')
    for x in (19, 23):
        m.solto(x, 5, 'oak_log[axis=y]')
        m.solto(x, 5, 'oak_log[axis=y]', g + 2)
    ex, ez = 21, 9
    m.por(ex, g, ez, 'coarse_dirt')
    for h, b in ((1, 'oak_fence'), (2, 'hay_block[axis=y]'), (3, 'hay_block[axis=y]'), (4, 'carved_pumpkin[facing=north]')):
        m.por(ex, g + h, ez, b)
    for dx in (-2, -1, 1, 2):
        m.por(ex + dx, g + 3, ez, 'oak_fence')
    for z in range(1, 8):
        for x in (20, 21, 22):
            if m.ver(x, g, z) and not vazio(x, z) and acaso(x, 0, z, 48) < 0.85 and m.ar(x, g + 1, z):
                m.por(x, g, z, 'dirt_path')
    # barracao de ferramentas
    for x in range(5, 11):
        for z in range(33, 38):
            borda = x in (5, 10) or z in (33, 37)
            m.por(x, g, z, 'oak_planks')
            for h in range(1, 4):
                canto = x in (5, 10) and z in (33, 37)
                b = ('oak_log[axis=y]' if canto else 'oak_planks') if borda else AR
                if borda and not canto and (z == 33 and x in (7, 8) or acaso(x, h, z, 49) < 0.12):
                    b = AR
                m.por(x, g + h, z, b)
            if acaso(x, 9, z, 50) > 0.15:
                m.por(x, g + 4, z, laje('spruce'))
    m.bau_em(6, g + 1, 36, 'north', 'ucdm:chests/carrot_farm')
    m.barril(9, g + 1, 36)
    m.solto(9, 35, 'composter[level=7]')
    # embaixo: raizes, terra solta, baus e geradores
    for x, z, lado in ((13, 25, 'east'), (29, 24, 'west'), (22, 13, 'south')):
        y = m.chao(x, z)
        m.bau_em(x, y, z, lado, 'ucdm:chests/carrot_farm')
    for (x, y, z), e in sorted(m.b.items()):
        if e == AR and y < g and m.ver(x, y + 1, z) in ('dirt', 'rooted_dirt', 'coarse_dirt') and acaso(x, y, z, 51) < 0.4:
            m.por(x, y, z, 'hanging_roots[waterlogged=false]')
    for x, z in ((18, 23), (25, 21)):
        m.gerador(x, 3, z, 'ucdm:snakarrot', corrente=False, quantos=2, limite=4, de_dia=True)
        m.por(x, 2, z, 'rooted_dirt')
        m.por(x, 1, z, 'rooted_dirt')
    matinho(m, 52, ('dandelion', 'poppy'))
    return m, 'carrot_farm', (2, 6), 4


# ------------------------------------------------------------------------------------------------ Casa de Doces
BISCOITO, GLACE, BENGALA = 'ucdm:gingerbread_block', 'ucdm:icing_block', 'ucdm:candy_cane_block[axis=%s]'
BALAS = ('magenta', 'lime', 'yellow', 'light_blue', 'orange')


def doces():
    g = 2
    m = Obra(33, 25, 33, g, (16, 3))
    m.terreno(elipse(16, 16, 15, 15, 4, 2.4), lambda x, z: GLACE, g + 5)
    x0, x1, z0, z1, alto = 8, 24, 10, 25, 6
    meio = (x0 + x1) // 2
    bala = lambda i: BALAS[i % len(BALAS)] + '_concrete'
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            borda = x in (x0, x1) or z in (z0, z1)
            m.por(x, g - 1, z, BISCOITO)
            m.por(x, g, z, BISCOITO if borda else 'honeycomb_block')
            for h in range(1, alto + 1):
                canto = x in (x0, x1) and z in (z0, z1)
                m.por(x, g + h, z, (BENGALA % 'y' if canto else 'brown_concrete' if h == 1 else BISCOITO) if borda else AR)
    # telhado ingreme de glace, com a cumeeira em z: a frente e o frontao
    for x in range(x0 - 1, x1 + 2):
        sobe = alto + (x - x0 + 1 if x <= meio else x1 + 1 - x)
        for z in range(z0 - 1, z1 + 2):
            m.por(x, g + sobe, z, GLACE)
            if x0 <= x <= x1:
                for h in range(alto + 1, sobe):
                    m.por(x, g + h, z, BISCOITO if z in (z0, z1) else AR if z0 < z < z1 else m.ver(x, g + h, z) or AR)
            if x in (x0 - 1, x1 + 1):                   # o glace escorre do beiral
                for h in range(int(acaso(x, 0, z, 61) * 3.4)):
                    m.por(x, g + sobe - 1 - h, z, GLACE)
        if abs(x - meio) % 2 == 1 and abs(x - meio) < 9:  # pingos no frontao
            for z in (z0 - 1, z1 + 1):
                m.por(x, g + sobe - 1, z, GLACE)
    for z in range(z0 - 1, z1 + 2):                      # cumeeira de bengala e balas de goma pelo telhado
        m.por(meio, g + alto + 9 + 1, z, BENGALA % 'z')
    n = 0
    for z in range(z0 + 1, z1 + 1, 4):
        for d in (2, 5, 8):
            for s in (-1, 1):
                x = meio + s * d
                m.por(x, g + alto + 9 - d + 1, z + (d % 2) * 2, bala(n))
                n += 1
    # chamine
    for h in range(alto + 2, alto + 13):
        for x in (11, 12):
            for z in (20, 21):
                m.por(x, g + h, z, 'brown_concrete' if h < alto + 12 else GLACE)
    # porta e janelas
    m.caixa((meio - 2, meio + 2), (g + 1, g + 5), (z0, z0), 'brown_concrete')
    m.caixa((meio - 1, meio + 1), (g + 1, g + 4), (z0, z0), AR)
    m.por(meio, g + 5, z0, 'pink_concrete')
    for x in (meio - 3, meio + 3):
        m.caixa((x, x), (g + 1, g + 6), (z0 - 1, z0 - 1), BENGALA % 'y')
    m.caixa((meio - 2, meio + 2), (g + 6, g + 6), (z0 - 1, z0 - 1), GLACE)
    for dx in range(-2, 3):                              # vitral redondo no frontao
        for dy in range(-2, 3):
            if math.hypot(dx, dy) < 2.4:
                m.por(meio + dx, g + 10 + dy, z0, 'pink_stained_glass' if math.hypot(dx, dy) < 1.6 else BENGALA % 'x' if (dx + dy) % 2 else 'red_concrete')
    for z in (14, 15, 20, 21):
        for x in (x0, x1):
            for h in (3, 4):
                m.por(x, g + h, z, 'pink_stained_glass_pane')
    for x in (x0 + 2, x1 - 2):
        for h in (3, 4):
            m.por(x, g + h, z0, 'magenta_stained_glass_pane')
    # por dentro: mesa de bolo, forno e a cama do MM
    for x in range(19, 24):                              # encostada na parede dos fundos (z1), sem toma-la
        for z in range(19, z1 - 1):
            m.por(x, g + 1, z, 'pink_wool' if z < z1 - 2 else 'white_wool')
    m.caixa((19, 23), (g + 1, g + 3), (z1 - 1, z1 - 1), 'magenta_concrete')
    for x in (10, 11, 12):
        for z in (14, 15):
            m.por(x, g + 1, z, 'brown_concrete')
    for x, z, b in ((10, 14, 'cake[bites=0]'), (12, 14, 'cake[bites=3]'), (11, 15, 'pink_candle[candles=3,lit=false,waterlogged=false]')):
        m.por(x, g + 2, z, b)
    for x in (11, 12):
        m.por(x, g + 1, 24, 'smoker[facing=north,lit=false]', {'id': (STRING, 'minecraft:smoker')})
    m.caixa((11, 12), (g + 2, g + 7), (24, 24), 'brown_concrete')
    m.por(9, g + 1, 24, 'honey_block')
    m.por(9, g + 1, 23, 'honey_block')
    m.por(9, g + 2, 24, 'slime_block')
    m.bau_em(9, g + 1, 18, 'east', 'ucdm:chests/candy_house')
    m.bau_em(23, g + 1, 12, 'west', 'ucdm:chests/candy_house')
    m.gerador(14, g + 2, 22, 'ucdm:mm', corrente=False, quantos=2, limite=3, espera=(300, 900), de_dia=True)
    m.por(14, g + 1, 22, 'magenta_concrete')
    # dorme ate que alguem o machuque
    m.entidades.append((21.5, g + 2.0, 21.0, {'id': (STRING, 'ucdm:mm'), 'Sleep': (INT, 2000000000), 'PersistenceRequired': (BYTE, 1), 'Rotation': (LIST, (FLOAT, [180.0, 0.0]))}))
    # jardim: caminho de biscoito com bengalas, pirulitos, algodao-doce e balas de goma
    for z in range(1, z0):
        for x in range(meio - 1, meio + 2):
            if m.ver(x, g, z):
                m.por(x, g, z, BISCOITO)
    for z in (3, 7):
        for s in (-1, 1):
            x = meio + 3 * s
            if m.ver(x, g, z):
                m.caixa((x, x), (g + 1, g + 4), (z, z), BENGALA % 'y')
                m.por(x - s, g + 4, z, BENGALA % 'x')
                m.por(x - s, g + 3, z, BENGALA % 'y')
    for i, (x, z, h) in enumerate(((5, 12, 5), (28, 8, 6), (28, 19, 5), (4, 20, 6))):
        a, b = (('red_concrete', 'white_concrete'), ('light_blue_concrete', 'white_concrete'), ('yellow_concrete', 'orange_concrete'), ('lime_concrete', 'white_concrete'))[i]
        m.caixa((x, x), (g + 1, g + h), (z, z), 'white_concrete')
        for dx in range(-2, 3):
            for dy in range(-2, 3):
                if math.hypot(dx, dy) < 2.5:
                    giro = (math.atan2(dy, dx) / (2 * math.pi) * 2 + math.hypot(dx, dy) * 0.35) % 1
                    m.por(x + dx if z < 15 else x, g + h + 2 + dy, z if z < 15 else z + dx, a if giro < 0.5 else b)
    for x, z, cor in ((8, 6, 'pink'), (27, 25, 'light_blue'), (6, 26, 'pink')):
        m.caixa((x, x), (g + 1, g + 4), (z, z), 'stripped_birch_log[axis=y]')
        for dx in range(-3, 4):
            for dy in range(-2, 4):
                for dz in range(-3, 4):
                    if math.sqrt(dx * dx + dy * dy * 1.3 + dz * dz) + 0.5 * onda(x + dx * 2, dy * 2, z + dz * 2, 8) < 2.6:
                        m.por(x + dx, g + 5 + dy, z + dz, cor + '_wool')
    for i, (x, z) in enumerate(((11, 7), (22, 6), (25, 12), (6, 16), (27, 15), (12, 28), (20, 28), (3, 16), (22, 29), (10, 3))):
        m.solto(x, z, bala(i))
        if i % 3 == 0:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                m.solto(x + dx, z + dz, bala(i))
            m.solto(x, z, bala(i), g + 2)
    m.bau_em(16, g + 1, 28, 'south', 'ucdm:chests/candy_house')
    return m, 'candy_house', (3, 4), 3


# ------------------------------------------------------------------------------------------------ Lanchonete de Estrada
def lanchonete():
    g = 2
    m = Obra(43, 24, 33, g, (21, 9))
    patio = elipse(21, 18, 20.5, 14.5, 5)
    rua = lambda x, z: 2 <= z <= 8

    def chao(x, z):
        if rua(x, z):
            if onda(x, 0, z * 2, 9) + acaso(x, 0, z, 71) * 0.7 > 0.95:
                return 'coarse_dirt' if acaso(x, 0, z, 72) < 0.5 else 'gravel'
            if z == 5 and x % 6 < 4:
                return 'yellow_concrete' if acaso(x, 0, z, 73) < 0.85 else 'gray_concrete'
            return 'gray_concrete' if acaso(x, 0, z, 74) < 0.62 else 'cyan_terracotta'
        if z <= 12 or 5 <= x <= 35 and z <= 27:
            return escolher(acaso(x, 0, z, 75), (0.5, 'polished_andesite'), (0.25, 'gravel'), (1, 'cobblestone'))
        return escolher(acaso(x, 0, z, 76), (0.2, 'coarse_dirt'), (1, 'grass_block[snowy=false]'))

    m.terreno(lambda x, z: rua(x, z) or patio(x, z) and z > 8, chao, g + 5)
    x0, x1, z0, z1, alto = 9, 33, 13, 26, 6
    parede = lambda x, y, z: 'smooth_quartz' if acaso(x, y, z, 77) < 0.72 else 'polished_diorite'
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            canto = x in (x0, x1) and z in (z0, z1)
            borda = x in (x0, x1) or z in (z0, z1)
            if canto:
                continue
            m.por(x, g - 1, z, 'cobblestone')
            m.por(x, g, z, 'smooth_quartz' if borda else 'black_concrete' if (x + z) % 2 else 'white_concrete')
            for h in range(1, alto + 1):
                if not borda:
                    b = AR
                elif h in (1, alto):
                    b = 'red_concrete'
                elif h in (2, 3, 4) and (z == z0 or x in (x0, x1) and z < 21) and (x - x0) % 6 and (x not in (x0, x1) or z % 5):
                    b = 'light_blue_stained_glass_pane' if acaso(x, h, z, 78) < 0.62 else AR
                else:
                    b = parede(x, h, z)
                m.por(x, g + h, z, b)
            m.por(x, g + alto + 1, z, 'smooth_quartz' if acaso(x, 9, z, 79) > 0.05 or borda else AR)
            if borda:
                m.por(x, g + alto + 2, z, 'red_concrete' if (x + z) // 2 % 2 else 'white_concrete')
    # toldo e porta dupla
    m.caixa((20, 22), (g + 1, g + 5), (z0, z0), AR)
    for x in range(17, 26):
        for z in (z0 - 1, z0 - 2):
            m.por(x, g + 6, z, ('red' if x % 2 else 'white') + '_wool' if acaso(x, 0, z, 80) > 0.12 else AR)
    # o rombo na fachada, do tamanho de um Pancake
    for x in range(8, 18):
        for y in range(g + 1, g + 9):
            for z in range(z0 - 1, z0 + 4):
                if math.hypot((x - 12.5) / 3.6, (y - g - 2) / 4.4) + 0.12 * onda(x * 2, y * 2, z, 10) < 1 and z <= z0:
                    m.por(x, y, z, AR)
    for x, z, b in ((10, 12, 'smooth_quartz'), (14, 11, 'red_concrete'), (15, 12, 'polished_diorite'), (11, 10, 'polished_diorite'), (10, 15, 'smooth_quartz'), (15, 15, laje('smooth_quartz')), (13, 10, laje('smooth_quartz'))):
        m.solto(x, z, b)
    # balcao, bancos, cozinha
    for x in range(16, 31):
        m.por(x, g + 1, 20, 'red_concrete' if x % 2 else 'white_concrete')
        m.por(x, g + 2, 20, laje('smooth_quartz') if acaso(x, 0, 20, 81) > 0.1 else AR)
        if x % 2 == 0 and x < 30:
            m.solto(x, 18, 'quartz_pillar[axis=y]')
            m.solto(x, 18, 'red_carpet', g + 2)
    for x in range(20, 32):
        b = ('smoker[facing=north,lit=false]', 'furnace[facing=north,lit=false]')[x % 2] if x < 25 else 'smooth_quartz'
        if x in (25, 26):
            b = 'water_cauldron[level=2]' if x == 25 else 'cauldron'
        m.por(x, g + 1, 25, b, {'id': (STRING, 'minecraft:' + b.split('[')[0])} if x < 25 else None)
    for x in (27, 28):
        m.por(x, g + 2, 25, 'cake[bites=%d]' % (x - 26))
    m.caixa((29, 31), (g + 1, g + 2), (24, 25), 'iron_block')      # geladeira
    m.caixa((20, 24), (g + 5, g + 6), (25, 25), 'light_gray_concrete')
    m.bau_em(32, g + 1, 22, 'west', 'ucdm:chests/roadside_diner')
    m.bau_em(27, g + 1, 24, 'north', 'ucdm:chests/roadside_diner')
    m.barril(32, g + 1, 23)
    # mesas junto a janela
    for mx in (25, 29):
        m.solto(mx, 14, 'dark_oak_fence')
        m.solto(mx, 14, 'white_carpet', g + 2)
        m.solto(mx - 1, 14, escada('crimson', 'west'))
        m.solto(mx + 1, 14, escada('crimson', 'east'))
        m.solto(mx, 15, 'dark_oak_fence')
        m.solto(mx, 15, 'white_carpet', g + 2)
        m.solto(mx - 1, 15, escada('crimson', 'west'))
        m.solto(mx + 1, 15, escada('crimson', 'east'))
    m.solto(10, 22, escada('crimson', 'south'))
    m.solto(12, 24, laje('crimson'))
    m.solto(32, 18, 'jukebox[has_record=false]')
    for x, y, z in ((10, g + 6, 25), (32, g + 6, 25), (10, g + 6, 14), (32, g + 5, 14), (24, g + 6, 24)):
        m.por(x, y, z, 'cobweb')
    m.gerador(13, g + 2, 20, 'ucdm:pancake', corrente=False, quantos=2, limite=4, espera=(300, 900), de_dia=True)
    m.por(13, g + 1, 20, 'honey_block')
    # o letreiro: a pilha de panquecas com manteiga acesa
    lx, lz = 38, 14
    m.caixa((lx, lx), (g + 1, g + 11), (lz, lz), 'light_gray_concrete')
    m.caixa((lx, lx), (g + 1, g + 1), (lz - 1, lz + 1), 'gray_concrete')
    for k, (dx, dz) in enumerate(((0, 0), (0.6, 0.3), (-0.5, 0.2), (0.2, -0.4))):
        for x in range(lx - 4, lx + 5):
            for z in range(lz - 4, lz + 5):
                d = math.hypot(x - lx - dx, z - lz - dz)
                if d <= 3.7:
                    m.por(x, g + 12 + k * 2, z, 'smooth_sandstone')          # a borda clara
                    if d <= 3.7:
                        m.por(x, g + 13 + k * 2, z, 'orange_terracotta')     # a face dourada
    for x in range(lx - 4, lx + 5):
        for z in range(lz - 4, lz + 5):
            d = math.hypot(x - lx, z - lz)
            if d + 0.9 * onda(x * 3, 0, z * 3, 11) < 2.6:
                m.por(x, g + 20, z, 'honey_block')
    for x, z, h in ((lx - 4, lz, 4), (lx + 1, lz - 4, 5), (lx + 4, lz + 1, 3), (lx - 1, lz + 4, 5)):
        for k in range(h):
            m.por(x, g + 20 - k, z, 'honey_block')
    m.caixa((lx, lx + 1), (g + 21, g + 21), (lz, lz + 1), 'ochre_froglight[axis=y]')
    # caminhonete enferrujada e a lixeira dos fundos
    for x in range(27, 33):
        for z in (10, 11, 12):
            m.por(x, g + 2, z, 'red_terracotta' if x < 32 else 'orange_terracotta')
            if x in (28, 31) and z != 11:
                m.por(x, g + 1, z, 'black_concrete')
    for z in (10, 11, 12):
        m.por(29, g + 3, z, 'gray_stained_glass')
        m.por(28, g + 3, z, 'gray_stained_glass' if z != 11 else 'red_terracotta')
        for x in (28, 29):
            m.por(x, g + 4, z, laje('cut_red_sandstone'))
        m.por(32, g + 3, z, alcapao('iron', 'east'))
    m.caixa((12, 15), (g + 1, g + 2), (28, 29), lambda x, y, z: 'green_terracotta')
    m.caixa((13, 14), (g + 2, g + 2), (28, 29), AR)
    m.por(13, g + 2, 28, 'cobweb')
    m.bau_em(17, g + 1, 28, 'south', 'ucdm:chests/roadside_diner')
    m.gerador(24, g + 1, 29, 'ucdm:pancake', corrente=False, quantos=1, limite=2, espera=(400, 1000), de_dia=True)
    matinho(m, 82)
    return m, 'roadside_diner', (3, 5), 4


# ------------------------------------------------------------------------------------------------ Acampamento dos Exploradores
def acampamento():
    g = 3
    m = Obra(43, 18, 43, g, (21, 3))
    cx = cz = 21

    def chao(x, z):
        d = math.hypot(x - cx, z - cz) / 20
        if d + 0.25 * onda(x, 0, z, 12) > 0.86:
            return 'podzol[snowy=false]' if acaso(x, 0, z, 91) < 0.5 else 'grass_block[snowy=false]'
        if acaso(x, 0, z, 92) < 0.05:
            return 'gravel'
        return 'dirt_path' if onda(x * 1.6, 0, z * 1.6, 13) > 0.12 else 'packed_mud'

    m.terreno(elipse(cx, cz, 20, 20, 6, 2.2), chao, g + 9)

    def tenda(x0, z0, comp, cor, dano):
        """Barraca de lona em A, com a boca para o norte; dano: quanto da lona sumiu."""
        for z in range(z0, z0 + comp):
            for k in range(4):
                for s in (-1, 1):
                    x = x0 + s * (3 - k)
                    if acaso(x, k, z, 93) >= dano:
                        m.por(x, g + 1 + k, z, cor + '_wool')
        for z in (z0, z0 + comp - 1):
            m.caixa((x0, x0), (g + 1, g + 3), (z, z), 'jungle_fence')
            m.por(x0, g + 4, z, cor + '_wool')

    tenda(9, 11, 8, 'white', 0.05)
    tenda(33, 12, 8, 'brown', 0.35)
    tenda(9, 27, 7, 'light_gray', 0.25)
    m.caixa((9, 9), (g + 1, g + 3), (11, 11), AR)
    m.por(9, g + 1, 11, AR)
    # a terceira foi pisoteada: a frente virou lona no chao
    for x in range(5, 14):
        for z in range(27, 30):
            for y in range(g + 1, g + 6):
                if m.cheio(x, y, z):
                    m.por(x, y, z, AR)
            if acaso(x, 0, z, 94) < 0.6:
                m.solto(x, z, 'light_gray_carpet')
    for x, z, cor in ((8, 17, 'red'), (32, 17, 'blue')):
        m.por(x, g + 1, z, cor + '_bed[facing=south,occupied=false,part=head]')
        m.por(x, g + 1, z - 1, cor + '_bed[facing=south,occupied=false,part=foot]')
    m.bau_em(10, g + 1, 17, 'north', 'ucdm:chests/explorer_camp')
    m.bau_em(34, g + 1, 18, 'north', 'ucdm:chests/explorer_camp')
    # fogueira apagada com troncos em volta
    for x in range(19, 24):
        for z in range(11, 16):
            d = math.hypot(x - 21, z - 13)
            if 1.2 < d < 2.4:
                m.solto(x, z, laje('mossy_cobblestone') if acaso(x, 0, z, 95) < 0.75 else 'cobblestone')
    m.solto(21, 13, 'campfire[facing=north,lit=false,signal_fire=false,waterlogged=false]')
    for x, z, e in ((17, 12, 'z'), (17, 13, 'z'), (20, 9, 'x'), (21, 9, 'x'), (25, 14, 'z')):
        m.solto(x, z, 'stripped_jungle_log[axis=%s]' % e)
    # mesa de mapas
    for x in (14, 15, 16):
        m.solto(x, 7, 'jungle_planks')
    m.por(14, g + 1, 7, 'cartography_table')
    m.solto(16, 7, 'potted_fern', g + 2)
    m.solto(13, 8, 'lectern[facing=north,has_book=false,powered=false]')
    # torre de vigia: uma perna quebrada, o piso torto e o bau la em cima
    tx, tz = 31, 31
    for dx, dz, h in ((-3, -3, 8), (3, -3, 8), (-3, 3, 8), (3, 3, 3)):
        m.caixa((tx + dx, tx + dx), (g + 1, g + h), (tz + dz, tz + dz), 'jungle_log[axis=y]')
    for x in range(tx - 3, tx + 4):
        for z in range(tz - 3, tz + 4):
            if x - tx + z - tz < 4 and acaso(x, 5, z, 96) > 0.06:
                m.por(x, g + 9, z, 'jungle_planks')
                if (x in (tx - 3, tx + 3) or z in (tz - 3, tz + 3)) and acaso(x, 6, z, 97) > 0.2:
                    m.por(x, g + 10, z, 'jungle_fence')
    m.por(tx - 2, g + 10, tz - 3, AR)
    m.por(tx - 2, g + 9, tz - 3, 'ladder[facing=north,waterlogged=false]')
    m.caixa((tx - 2, tx - 2), (g + 1, g + 9), (tz - 2, tz - 2), 'stripped_jungle_log[axis=y]')
    for y in range(g + 1, g + 10):
        m.por(tx - 2, y, tz - 3, 'ladder[facing=north,waterlogged=false]')
    m.bau_em(tx, g + 10, tz - 1, 'north', 'ucdm:chests/explorer_camp')
    for x, z, e in ((35, 35, 'x'), (36, 35, 'x'), (34, 37, 'z'), (29, 36, 'x'), (30, 36, 'x')):
        m.solto(x, z, 'jungle_log[axis=%s]' % e)
    for x, z in ((33, 34), (34, 33), (32, 36)):
        m.solto(x, z, laje('jungle'))
    # caixotes, a jaula amassada e o tronco derrubado
    for x, z, h in ((25, 7, 2), (26, 7, 1), (26, 8, 1), (28, 8, 1)):
        for k in range(h):
            m.barril(x, g + 1 + k, z, 'up' if (x + z) % 2 else 'north')
    for x in range(12, 18):
        for z in range(33, 38):
            for h in (1, 2, 3):
                if (x in (12, 17) or z in (33, 37)) and m.ver(x, g, z) and not (13 < x < 17 and z == 33) and acaso(x, h, z, 98) > 0.1 + h * 0.12:
                    m.por(x, g + h, z, 'iron_bars')
    m.solto(15, 35, 'bone_block[axis=x]')
    m.solto(14, 35, 'skeleton_skull[powered=false,rotation=9]')
    m.por(4, g + 1, 22, 'jungle_log[axis=y]')
    m.por(4, g + 2, 22, 'jungle_log[axis=y]')
    for k in range(7):
        m.solto(6 + k, 22, 'jungle_log[axis=x]')
    for x, z in ((12, 21), (13, 23), (13, 21), (14, 22)):
        m.solto(x, z, folhas('jungle'))
    m.caixa((21, 21), (g + 1, g + 6), (5, 5), 'jungle_fence')
    m.por(22, g + 6, 5, 'red_wool')
    m.por(23, g + 6, 5, 'red_wool')
    m.por(22, g + 5, 5, 'red_wool')
    # as pegadas de Kazuo, atravessando o acampamento ate o meio
    for i, (px, pz) in enumerate(((36, 25), (31, 23), (27, 26), (23, 24))):
        for dx in range(-1, 2):
            for dz in range(-2, 3):
                if abs(dx) == 1 and dz == 2 or not m.ver(px + dx, g, pz + dz):
                    continue
                m.por(px + dx, g - 1, pz + dz, 'mud' if (dx + dz + i) % 3 else 'packed_mud')
                m.por(px + dx, g, pz + dz, AR)
                m.por(px + dx, g + 1, pz + dz, AR)
    # os geradores, em montes de destrocos
    for x, z in ((18, 28), (26, 19)):
        m.por(x, g + 1, z, 'jungle_planks')
        m.gerador(x, g + 2, z, 'ucdm:killer_kazuo', corrente=False, quantos=1, limite=2, espera=(400, 1200), de_dia=True)
        m.solto(x + 1, z, laje('jungle'))
        m.solto(x, z + 1, 'jungle_log[axis=x]')
    for x in range(43):
        for z in range(43):
            if m.ver(x, g, z) in ('podzol[snowy=false]', 'grass_block[snowy=false]') and m.ar(x, g + 1, z) and acaso(x, 0, z, 99) < 0.3:
                m.por(x, g + 1, z, 'fern' if acaso(x, 0, z, 100) < 0.5 else 'short_grass')
    return m, 'explorer_camp', (5, 6), 5


LIQUIDOS = ('ucdm:venom', 'ucdm:neon_pool', 'ucdm:rusted_neon', 'ucdm:molten_glass', 'ucdm:pepper_sauce', 'ucdm:wine')
FROUXO = (AR, 'cobweb', 'ladder', 'short_grass', 'fern', 'large_fern', 'dead_bush', 'glow_lichen', 'tripwire_hook', 'hanging_roots', 'ucdm:frozen_web', 'ucdm:ember_web', 'ucdm:green_crystal_cluster')   # o que um liquido leva embora ou atravessa


def sem_vazar(m, nome):
    """Os liquidos do mod correm: cada um precisa de chao e de beira. So o do alto da fonte da vinicola cai, de proposito."""
    for (x, y, z), e in m.b.items():
        if e in LIQUIDOS and not (nome == 'jungle_winery' and y == m.g + 4):
            for q in ((x + 1, y, z), (x - 1, y, z), (x, y, z + 1), (x, y, z - 1), (x, y - 1, z)):
                v = m.ver(*q)
                assert v is not None and (v == e or v.split('[')[0] not in FROUXO and 'carpet' not in v), (nome, 'vaza', (x, y, z), q, v)


def conferir(m, nome, corpo, partidas=None):
    sem_vazar(m, nome)
    """Todo bau e alcancavel a pe (ou por escada) desde a entrada, e o mob cabe em pe e anda perto de cada gerador."""
    assert not {'stone', 'diorite', 'andesite', 'granite', 'deepslate', 'tuff', 'netherrack', 'crimson_nylium', 'warped_nylium'} & {e.split('[')[0] for e in m.b.values()}, (nome, 'bloco que os veios trocam')
    g = m.g
    macio = ('ladder', 'short_grass', 'fern', 'wheat', 'carrots', 'potatoes', 'dead_bush', 'cobweb', 'hanging_roots', 'dandelion', 'poppy', 'spruce_door', 'spruce_trapdoor', 'air', 'ucdm:frozen_web', 'ucdm:ember_web', 'skeleton_skull', 'candle', 'chain', 'large_fern', 'ucdm:green_crystal_cluster', 'ucdm:strawberries',
             'ucdm:peppers', 'ucdm:banana_bunch', 'cave_vines', 'cave_vines_plant', 'oxeye_daisy', 'lily_pad', 'tripwire_hook', 'glow_lichen')
    vazio = Molde(*m.tam)
    # o que o molde nao define e terreno: solido ate G, ar acima
    for x in range(m.tam[0]):
        for y in range(m.tam[1]):
            for z in range(m.tam[2]):
                e = m.ver(x, y, z)
                if e is None:
                    e = 'stone' if y <= g else AR
                nome_do_bloco = e.split('[')[0]
                if e.split('[')[0].endswith('carpet') or nome_do_bloco in macio:
                    e = AR
                if nome_do_bloco not in ('lava', 'water', 'ucdm:venom', 'ucdm:neon_pool', 'ucdm:rusted_neon', 'ucdm:molten_glass', 'ucdm:pepper_sauce', 'ucdm:wine'):      # ninguem precisa andar por ali
                    vazio.b[x, y, z] = e
    partidas = partidas or [(m.entrada[0], g + 1, m.entrada[1])]
    livre = alcance(vazio, partidas[0], 1, 2)
    escadas = [p for p, e in m.b.items() if e.startswith('ladder')]
    while True:                                          # sobe e desce pelas escadas de mao
        antes = len(livre)
        colunas = {(x, z) for x, y, z in escadas if any((x + dx, y + dy, z + dz) in livre for dx in (-1, 0, 1) for dz in (-1, 0, 1) for dy in (-1, 0, 1, 2))}
        for x, y, z in escadas:
            if (x, z) in colunas:
                for dx in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        for dy in (0, 1):
                            p = (x + dx, y + dy, z + dz)
                            if p not in livre and vazio.ar(*p) and vazio.ar(p[0], p[1] + 1, p[2]) and not vazio.ar(p[0], p[1] - 1, p[2]):
                                livre |= alcance(vazio, p, 1, 2) | {p}
        if len(livre) == antes:
            break
    assert all(p in livre for p in partidas), (nome, 'entrada isolada', [p for p in partidas if p not in livre])
    baus = [p for p, e in m.b.items() if e.startswith('chest')]
    for p in baus:
        assert any((p[0] + dx, p[1] + dy, p[2] + dz) in livre for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) for dy in (-1, 0, 1)), (nome, 'bau preso', p)
    lugares = {}
    largura, altura = corpo
    for p, e in m.b.items():
        if e == 'spawner':
            cabe = 0
            for x in range(p[0] - 4, p[0] + 5):
                for z in range(p[2] - 4, p[2] + 5):
                    for y in (p[1] - 1, p[1], p[1] + 1):
                        cabe += all(vazio.dentro((x + i, y + j, z + k)) and vazio.ar(x + i, y + j, z + k) for i in range(largura) for k in range(largura) for j in range(altura))
            assert cabe >= 25, (nome, 'gerador apertado', p, cabe)
            lugares[p] = cabe
    print(nome, m.tam, 'blocos', len(m.b), 'baus', len(baus), 'alcance', len(livre), 'lugares por gerador', lugares)


def main():
    for obra in (moinho, cabana, horta, doces, lanchonete, acampamento):
        m, nome, corpo, degrau = obra()
        conferir(m, nome, corpo)
        m.gravar(nome)
        with open(os.path.join(DADOS, nome + '.json'), 'w', encoding='utf-8', newline='\n') as f:
            json.dump({'type': 'ucdm:surface_site', 'biomes': '#ucdm:has_structure/' + nome, 'step': 'surface_structures', 'terrain_adaptation': 'none', 'spawn_overrides': {},
                       'template': 'ucdm:' + nome, 'size': list(m.tam), 'entrance': [m.entrada[0], 0, m.entrada[1]], 'ground_layer': m.g, 'max_step': degrau}, f, indent=2)
            f.write('\n')


if __name__ == '__main__':
    main()
