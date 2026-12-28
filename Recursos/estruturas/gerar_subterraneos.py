"""Leva 2 das construcoes dos mobs do UCDM: as subterraneas e as do Nether.

Meio enterradas, com a boca na superficie (SurfaceSiteStructure):
- ice_lurker_glacier (Geleira dos Lurkers, Ice Lurker)     - terrachio_mud_cave (Caverna de Lama, Terrachio)
- giga_lurker_pit    (Poco de Veneno, Giga Lurker)         - arkarnis_crypt     (Cripta de Ossos, Arkarnis)
Fechadas na rocha do Nether, com tuneis ate as cavernas abertos pelo codigo (CaveSiteStructure):
- fire_lurker_nest   (Ninho em Brasa, Fire Lurker)         - boongalong_bridge  (Ponte de Basalto, Boongalong)

As regras sao as de gerar_construcoes.py: sem sorteio, frente em z = 0, e este script escreve o json de cada estrutura. Nada
de blocos que os veios trocam, nem netherrack exposto (o jogo abriria fontes de lava nele), nem nilio (cresceriam fungos gigantes).

Rode da raiz do projeto: python Recursos/estruturas/gerar_subterraneos.py
"""
import json
import math
import os

from gerar_estruturas import AR, BYTE, FLOAT, LIST, STRING, acaso as sorte, escolher, monte, onda
from gerar_construcoes import DADOS, Obra, conferir, elipse, escada, laje

GELADA, BRASA, VENENO = 'ucdm:frozen_web', 'ucdm:ember_web', 'ucdm:venom'
MOLE = (None, AR, 'cobweb', GELADA, BRASA)


def acaso(x, y, z, sal=0):
    """O de gerar_estruturas repete valores parecidos em blocos vizinhos e faria listras nas paredes: aqui ele e embaralhado."""
    v = int(sorte(x, y, z, sal) * 0xFFFFFFFF)
    for k in (0x9E3779B1, 0x85EBCA6B):
        v = (v ^ v >> 15) * k & 0xFFFFFFFF
    return (v ^ v >> 13) / 0xFFFFFFFF


def cada(m):
    return ((x, y, z) for x in range(m.tam[0]) for y in range(m.tam[1]) for z in range(m.tam[2]))


def fio(m, a, b, teia, barriga=0.0):
    """Um fio de teia de a ate b, que pende no meio; so ocupa o ar."""
    n = int(max(abs(a[i] - b[i]) for i in range(3)) * 1.5) + 1
    for k in range(n + 1):
        t = k / n
        p = [round(a[i] + (b[i] - a[i]) * t) for i in range(3)]
        p[1] = round(a[1] + (b[1] - a[1]) * t - barriga * 4 * t * (1 - t))
        if m.ar(*p):
            m.por(*p, teia)


def bola(m, cx, cy, cz, rx, ry, rz, bloco, so_no_ar=False):
    for x in range(math.floor(cx - rx), math.ceil(cx + rx) + 1):
        for y in range(math.floor(cy - ry), math.ceil(cy + ry) + 1):
            for z in range(math.floor(cz - rz), math.ceil(cz + rz) + 1):
                d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rz) ** 2
                if d <= 1 and (not so_no_ar or m.ar(x, y, z)):
                    b = bloco(x, y, z, d) if callable(bloco) else bloco
                    if b:
                        m.por(x, y, z, b)


def espinho(m, x0, z0, raio, comprimento, bloco, do_teto=False, inclina=(0, 0)):
    """Um cone que sobe do chao (ou desce do teto), ocupando so o ar."""
    ys = [y for y in range(1, m.tam[1] - 1) if m.ar(x0, y, z0)]
    if not ys:
        return
    base = max(ys) if do_teto else min(ys)
    for k in range(-1, comprimento):
        r = raio * (1 - max(k, 0) / comprimento)
        cx, cz = x0 + inclina[0] * k, z0 + inclina[1] * k
        for x in range(math.floor(cx - r), math.ceil(cx + r) + 1):
            for z in range(math.floor(cz - r), math.ceil(cz + r) + 1):
                y = base - k if do_teto else base + k
                if math.hypot(x - cx, z - cz) <= max(r, 0.5) and m.ar(x, y, z):
                    m.por(x, y, z, bloco(x, y, z) if callable(bloco) else bloco)


def bau_na_parede(m, cx, cz, graus, saque, limite):
    """Vem de fora para dentro naquela direcao e deixa um bau, virado para dentro, no primeiro lugar do chao (ate `limite`)."""
    a = math.radians(graus)
    for k in range(80, 4, -1):
        x, z = round(cx + math.cos(a) * k / 2), round(cz + math.sin(a) * k / 2)
        y = m.chao(x, z)
        if y is not None and y <= limite and m.ar(x, y + 1, z):
            break
    lado = ('west' if math.cos(a) > 0 else 'east') if abs(math.cos(a)) > abs(math.sin(a)) else ('north' if math.sin(a) > 0 else 'south')
    m.bau_em(x, y, z, lado, 'ucdm:chests/' + saque)


def cantos_com_teia(m, teia, quanto, sal, minimo=2, onde=lambda x, y, z: True):
    """Teias onde duas ou mais paredes se encontram, em manchas; `onde` limita o lugar."""
    novas = []
    for x, y, z in cada(m):
        if m.ar(x, y, z) and onde(x, y, z):
            v = sum(m.ver(x + dx, y + dy, z + dz) not in MOLE for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, 0, 1), (0, 0, -1)))
            if v >= minimo and acaso(x, y, z, sal) < quanto + 0.5 * max(0, onda(x, y, z, sal) - 0.35):
                novas.append((x, y, z))
    for p in novas:
        m.por(*p, teia)


def ovo(bicho):
    """O ovo de verdade de um monstro (MonsterEgg), ainda sem rachadura."""
    return 'ucdm:%s_egg[hatch=0]' % bicho


def deitado(eixo):
    return 'bone_block[axis=%s]' % eixo


# ----------------------------------------------------------------------------------------------- Geleira dos Lurkers
def geleira():
    g = 15
    m = Obra(53, 38, 55, g, (26, 3))
    cx, cz = 26, 32

    def gelo(x, y, z):
        return 'blue_ice' if abs(onda(x, y * 1.7, z, 21)) < 0.085 else 'packed_ice'

    def camara(x, y, z, folga=0.0):
        w = 1.3 * onda(x, y, z, 22)
        return ((x - cx) / (16 + w + folga)) ** 2 + ((z - cz) / (15.5 + w + folga)) ** 2 + (max(y - 5, 0) / (16.5 + folga)) ** 2 <= 1

    def eixo(z):
        return cx + 1.8 * math.sin((z - 5) * 0.3)

    def piso(z):
        return g + 1 if z <= 6 else max(2, g + 1 - (z - 5) // 2)

    def fenda(x, y, z, folga=0.0):
        """A rachadura por onde se entra: aberta para o ceu e mais larga em cima."""
        return 4 <= z <= 20 and piso(z) - folga <= y and abs(x - eixo(z)) <= 2.3 + 0.07 * max(0, y - piso(z)) + folga

    def topo(x, z):
        d = math.hypot((x - cx) / 23, (z - cz) / 20)
        return g + 14.5 * math.sqrt(max(0, 1 - d * d)) + 2.2 * onda(x * 1.4, 0, z * 1.4, 23) if d < 1 else -1

    neve = elipse(26, 27, 25.5, 26.5, 24, 2.0)
    m.terreno(neve, lambda x, z: 'snow_block' if onda(x, 0, z, 25) > -0.35 else 'packed_ice', g + 7)
    for x, y, z in cada(m):
        rampa = 5 <= z <= 36 and abs(x - eixo(min(z, 24))) <= 2.4 and y < piso(z)
        if (camara(x, y, z) and y >= 2 and not rampa) or fenda(x, y, z):
            if y >= 1:
                m.por(x, y, z, AR)
        elif camara(x, y, z, 2.0) or (y <= g and fenda(x, y, z, 2.0)) or g < y <= topo(x, z):
            m.por(x, y, z, gelo(x, y, z))
    # neve por cima do que fica exposto, em manchas, e no chao de dentro
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            for y in range(1, m.tam[1] - 1):
                if m.ver(x, y, z) in ('packed_ice', 'blue_ice') and m.ar(x, y + 1, z) and onda(x, y * 0.4, z, 26) > (-0.1 if y > g else 0.12):
                    m.por(x, y, z, 'snow_block')
    # os picos em volta da fenda e pelo dorso
    for x, z, r, h, dx, dz in ((15, 13, 3.0, 11, -0.18, -0.1), (37, 13, 3.4, 13, 0.2, -0.12), (11, 25, 2.6, 9, -0.25, 0), (42, 26, 2.8, 10, 0.25, 0.05), (20, 45, 3.0, 10, -0.1, 0.2), (34, 46, 2.6, 8, 0.12, 0.2), (8, 12, 1.8, 6, -0.1, 0), (45, 14, 1.9, 7, 0.1, 0), (4, 30, 1.6, 5, -0.1, 0)):
        altura = max((y for y in range(m.tam[1]) if m.ver(x, y, z) not in (None, AR)), default=g)
        for k in range(-3, h):
            raio = r * (1 - max(k, 0) / h)
            bola(m, x + dx * k, altura + k, z + dz * k, max(raio, 0.6), 0.6, max(raio, 0.6), lambda a, b, c, d, k=k: 'blue_ice' if k > h - 4 else gelo(a, b, c))
    # la dentro: estalactites, estalagmites e colunas
    for x, z, r, h in ((17, 26, 1.8, 8), (35, 27, 2.0, 9), (20, 40, 1.8, 7), (34, 39, 1.6, 8), (26, 42, 1.5, 6), (38, 34, 1.4, 6), (14, 33, 1.5, 6), (30, 33, 1.2, 5)):
        espinho(m, x, z, r, h, gelo, do_teto=True)
    for x, z, r, h in ((16, 38, 2.0, 5), (37, 38, 2.2, 6), (34, 24, 1.6, 4), (18, 23, 1.6, 4), (28, 44, 1.5, 4)):
        espinho(m, x, z, r, h, gelo)
    # presas congeladas: um esqueleto dentro de cada bloco de gelo claro
    for x, z in ((14, 29), (39, 31), (22, 44)):
        y = m.chao(x, z)
        if y:
            for dx in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    for k in range(4):
                        if k < 3 or (dx, dz) == (0, 0):
                            m.por(x + dx, y + k, z + dz, 'light_blue_stained_glass')
            m.por(x, y, z, deitado('y'))
            m.por(x, y + 1, z, deitado('y'))
            m.por(x, y + 2, z, 'skeleton_skull[powered=false,rotation=8]')
    # ovos em ninhos de teia
    for x, z in ((19, 34), (33, 35), (27, 39)):
        y = m.chao(x, z)
        m.por(x, y, z, 'snow_block')
        m.por(x, y + 1, z, ovo('ice_lurker'))
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                y = m.chao(x + dx, z + dz)
                if y and y < 6 and 2 < math.hypot(dx, dz) < 3.6 and acaso(x + dx, y, z + dz, 27) < 0.7:
                    m.por(x + dx, y, z + dz, GELADA)
    for i, graus in enumerate((20, 75, 118, 165)):
        bau_na_parede(m, cx, cz + 2, graus, 'ice_lurker_glacier', 3)
    m.gerador(18, 4, 30, 'ucdm:ice_lurker', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    m.gerador(34, 4, 31, 'ucdm:ice_lurker', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    m.gerador(25, 4, 41, 'ucdm:ice_lurker', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    for x, z in ((18, 30), (34, 31), (25, 41)):
        for y in (2, 3):
            m.por(x, y, z, 'blue_ice')
    for a, b in (((12, 13, 28), (40, 12, 34)), ((15, 11, 40), (38, 14, 25)), ((20, 15, 22), (32, 9, 45)), ((12, 8, 34), (24, 17, 36)), ((40, 8, 36), (29, 17, 33))):
        fio(m, a, b, GELADA, 1.5)
    cantos_com_teia(m, GELADA, 0.1, 28, onde=lambda x, y, z: y <= g or camara(x, y, z, 1.0))  # so por dentro, nunca nas faces de fora
    return m, 'ice_lurker_glacier', (3, 4), 4


# --------------------------------------------------------------------------------------------------- Poco de Veneno
def poco():
    g, F = 23, 3                                         # F: a camada do chao do fundo
    m = Obra(63, 40, 63, g, (31, 3))
    c = 31

    def raio(x, y, z):
        return 20.5 + 5 * max(0, y - F) / (g - F) + 1.3 * onda(x, y * 0.7, z, 41)

    def parede(x, y, z):
        v, f = acaso(x, y, z, 42), g - y + 2.5 * onda(x, 0, z, 43)
        if f < 5:
            return escolher(v, (0.55, 'coarse_dirt'), (0.25, 'rooted_dirt'), (1, 'moss_block'))
        if f < 12:
            return escolher(v, (0.5, 'mossy_cobblestone'), (0.25, 'cobblestone'), (1, 'moss_block'))
        return escolher(v, (0.6, 'cobbled_deepslate'), (0.15, 'moss_block'), (1, 'mossy_cobblestone'))

    def rampa(x, z):
        """Altura do caminho em espiral: uma volta inteira, da borda (norte) ate o fundo."""
        volta = ((math.atan2(z - c, x - c) + math.pi / 2) / (2 * math.pi) + 1.0) % 1
        return max(F, round(g - volta * 1.08 * (g - F)))

    m.terreno(elipse(c, c, 30, 30, 44, 2.4), lambda x, z: escolher(acaso(x, 0, z, 45), (0.2 + 0.2 * onda(x, 0, z, 46), 'coarse_dirt'), (0.1, 'moss_block'), (1, 'grass_block[snowy=false]')), g + 6)
    for x, y, z in cada(m):
        d, r = math.hypot(x - c, z - c), raio(x, y, z)
        if y > g:
            continue
        if d <= r:
            na_rampa = d > raio(x, F, z) - 4.2 and y <= rampa(x, z)
            m.por(x, y, z, 'moss_block' if na_rampa and y == rampa(x, z) and acaso(x, y, z, 47) < 0.35 else parede(x, y, z) if na_rampa or y <= F else AR)
        elif d <= r + 2.2:
            m.por(x, y, z, parede(x, y, z))
    # uma borda baixa de terra, aberta onde o caminho comeca
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            d = math.hypot(x - c, z - c)
            if raio(x, g, z) < d < raio(x, g, z) + 2.4 and not (z < c and abs(x - c) < 5):
                for k in range(1, 2 + (onda(x * 2, 0, z * 2, 48) > 0.05)):
                    m.por(x, g + k, z, parede(x, g, z))
    # o lago de veneno, com uma ilha no meio
    lago = lambda x, z: 4.6 < math.hypot(x - c, z - c) + 0.6 * onda(x * 2, 0, z * 2, 49) < 9.6
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if m.ar(x, F + 1, z) and lago(x, z):
                m.por(x, F, z, VENENO)
                m.por(x, F - 1, z, 'moss_block' if acaso(x, 0, z, 50) < 0.4 else 'cobbled_deepslate')
    for k in range(4, 11):                               # pedras para atravessar
        m.por(c + k, F, c + (k // 2) % 2, 'mossy_cobblestone')
        m.por(c + k, F, c + (k // 2 + k % 2) % 2, 'mossy_cobblestone')

    # os ovos, cada um num ninho de pedra, musgo e teias; num deles o que ha e um bau
    for graus in (20, 75, 128, 180, 232, 322):
        a = math.radians(graus)
        x0, z0 = round(c + math.cos(a) * 12.8), round(c + math.sin(a) * 12.8)
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                d, x, z = math.hypot(dx, dz), x0 + dx, z0 + dz
                if d < 3.4 and m.ver(x, F, z) != VENENO and m.ar(x, F + 1, z):
                    if d < 1.6:
                        m.por(x, F + 1, z, 'moss_block' if (dx + dz) % 2 else 'mossy_cobblestone')
                    elif d < 2.4:
                        m.por(x, F + 1, z, 'mossy_cobblestone_slab[type=bottom,waterlogged=false]')
                    elif acaso(x, F, z, 52) < 0.6:
                        m.por(x, F + 1, z, 'cobweb')
        if graus == 232:
            m.bau_em(x0, F + 2, z0, 'east', 'ucdm:chests/giga_lurker_pit')
        elif graus != 75:
            m.por(x0, F + 2, z0, ovo('giga_lurker'))
        else:                                            # um que ja chocou: so a cama vazia
            m.por(x0, F + 2, z0, 'cobweb')
    # fios de teia de parede a parede, com casulos pendurados
    for a, b, y1, y2 in ((15, 160, 17, 14), (70, 250, 12, 18), (110, 300, 19, 13), (200, 340, 15, 20), (40, 215, 21, 20)):
        p, q = ((round(c + math.cos(math.radians(k)) * 22), y, round(c + math.sin(math.radians(k)) * 22)) for k, y in ((a, y1), (b, y2)))
        fio(m, p, q, 'cobweb', 2)
    for x, y, z in ((24, 13, 26), (39, 12, 37)):
        bola(m, x, y, z, 1.7, 2.6, 1.7, lambda a, b, e, d: deitado('y') if d < 0.2 else 'white_wool')
        for k in range(3, 8):
            if m.ar(x, y + k, z):
                m.por(x, y + k, z, 'cobweb')
    # os baus: no ninho vazio, na ilha e em dois recantos escavados ao longo do caminho
    m.bau_em(c - 3, F + 1, c + 2, 'east', 'ucdm:chests/giga_lurker_pit')
    for graus, lado in ((0, 'west'), (180, 'east')):
        a = math.radians(graus)
        for k in range(18, 31):
            x = round(c + math.cos(a) * k)
            y = rampa(x, c) + 1
            if m.ver(x, y, c) not in MOLE and m.ver(x, y + 1, c) not in MOLE:
                s = 1 if x > c else -1
                m.caixa((x, x + s), (y, y + 1), (c, c), AR)
                m.caixa((x, x + s * 2), (y - 1, y - 1), (c - 1, c + 1), 'mossy_cobblestone')
                m.caixa((x, x + s * 2), (y + 2, y + 2), (c - 1, c + 1), 'mossy_cobblestone')
                m.caixa((x + s * 2, x + s * 2), (y, y + 1), (c - 1, c + 1), 'mossy_cobblestone')
                m.bau_em(x + s, y, c, lado, 'ucdm:chests/giga_lurker_pit')
                break
    cantos_com_teia(m, 'cobweb', 0.03, 53)
    # o dono: um so, no meio do lago, e nao volta depois de morto
    m.entidades.append((c + 0.5, F + 1.0, c + 0.5, {'id': (STRING, 'ucdm:giga_lurker'), 'PersistenceRequired': (BYTE, 1), 'Rotation': (LIST, (FLOAT, [180.0, 0.0]))}))
    return m, 'giga_lurker_pit', (1, 2), 5


# -------------------------------------------------------------------------------------------------- Caverna de Lama
def lamacal():
    g, F = 18, 4
    m = Obra(57, 32, 61, g, (28, 2))
    cx, cz = 28, 38

    def lama(x, y, z):
        v = onda(x, y * 1.3, z, 61)
        return 'packed_mud' if v > 0.3 else 'muddy_mangrove_roots[axis=y]' if acaso(x, y, z, 62) < 0.12 else 'mud'

    def camara(x, y, z, folga=0.0):
        w = 1.6 * onda(x, y, z, 63)
        return ((x - cx) / (20 + w + folga)) ** 2 + ((z - cz) / (17 + w + folga)) ** 2 + (max(y - 6, 0) / (9 + 0.5 * w + folga)) ** 2 <= 1

    def eixo(z):
        return cx + 2 * math.sin((z - 8) * 0.22)

    def piso(z):
        return g + 1 if z <= 8 else max(F + 1, g + 1 - (z - 7) // 2)

    def tunel(x, y, z, folga=0.0):
        if not 6 <= z <= 30:
            return False
        dx, dy = abs(x - eixo(z)), y - piso(z)
        return dy >= -folga and (dx / (3.4 + folga)) ** 2 + (max(dy - 2, 0) / (3.2 + folga)) ** 2 <= 1

    def morro(x, z):
        d = math.hypot((x - cx) / 13, (z - 16) / 11.5)
        return g + 9.5 * math.sqrt(1 - d * d) + 1.2 * onda(x * 2, 0, z * 2, 64) if d < 1 else -1

    m.terreno(elipse(28, 26, 27, 25.5, 65, 2.4), lambda x, z: escolher(acaso(x, 0, z, 66), (0.35 + 0.25 * onda(x, 0, z, 67), 'mud'), (0.12, 'moss_block'), (1, 'grass_block[snowy=false]')), g + 6)
    for x, y, z in cada(m):
        rampa = 8 <= z <= 36 and abs(x - eixo(min(z, 30))) <= 3.0 and y < piso(z)
        if (camara(x, y, z) and y > F and not rampa) or tunel(x, y, z):
            m.por(x, y, z, AR)
        elif camara(x, y, z, 2.2) or (tunel(x, y, z, 2.0) and y <= g) or g < y <= morro(x, z):
            m.por(x, y, z, lama(x, y, z))
    # o corte na frente do morro, para a boca ficar livre
    for x, y, z in cada(m):
        if 3 <= z <= 8 and y > g and abs(x - cx) <= 3.2 and y <= g + 5:
            m.por(x, y, z, AR)
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            alto = max((y for y in range(g + 1, m.tam[1]) if m.ver(x, y, z) not in (None, AR)), default=None)
            if alto and onda(x, 0, z, 68) > -0.2:
                m.por(x, alto, z, 'moss_block')
                if acaso(x, alto, z, 69) < 0.25 and alto + 1 < m.tam[1]:
                    m.por(x, alto + 1, z, 'fern' if acaso(x, 1, z, 69) < 0.3 else 'moss_carpet')
    # os pocos: um anel de lama seca e agua turva dentro
    for x0, z0, r in ((15, 34, 3.4), (40, 33, 3.8), (20, 47, 3.0), (36, 47, 3.4), (28, 43, 2.6), (45, 41, 2.0), (12, 42, 2.0)):
        for x in range(x0 - 6, x0 + 7):
            for z in range(z0 - 6, z0 + 7):
                d = math.hypot(x - x0, z - z0) + 0.4 * onda(x * 3, 0, z * 3, 70)
                if not m.ar(x, F + 1, z):
                    continue
                if d <= r:
                    m.por(x, F, z, 'water[level=0]')
                    m.por(x, F - 1, z, 'water[level=0]')
                    m.por(x, F - 2, z, 'mud')
                    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        if m.ver(x + dx, F - 1, z + dz) in (None, AR):
                            m.por(x + dx, F - 1, z + dz, 'mud')
                        if m.ver(x + dx, F, z + dz) in (None, AR):
                            m.por(x + dx, F, z + dz, 'mud')
                elif d <= r + 1.2 and acaso(x, 0, z, 71) < 0.8:
                    m.por(x, F + 1, z, laje('mud_brick') if acaso(x, 1, z, 71) < 0.3 else 'packed_mud')
    # raizes de mangue do teto ao chao, e outras que so pendem
    for x0, z0 in ((21, 31), (35, 38), (24, 50), (12, 38), (43, 45), (33, 28)):
        alto = next(y for y in range(F + 2, m.tam[1]) if not m.ar(x0, y, z0))
        for y in range(F + 1, alto):
            m.por(x0, y, z0, 'mangrove_log[axis=y]')
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if m.ar(x0 + dx, y, z0 + dz) and (y <= F + 2 or y >= alto - 4) and acaso(x0 + dx, y, z0 + dz, 72) < 0.75:
                    m.por(x0 + dx, y, z0 + dz, 'mangrove_roots[waterlogged=false]')
    for x, y, z in cada(m):
        if m.ar(x, y, z) and m.ver(x, y + 1, z) in ('mud', 'packed_mud', 'muddy_mangrove_roots[axis=y]') and acaso(x, y, z, 73) < 0.05:
            m.por(x, y, z, 'hanging_roots[waterlogged=false]')
    for graus in (15, 62, 122, 170):
        bau_na_parede(m, cx, cz, graus, 'terrachio_mud_cave', F + 2)
    for x, z in ((22, 38), (35, 43), (28, 48)):
        m.por(x, F + 1, z, 'mud_bricks')
        m.gerador(x, F + 2, z, 'ucdm:terrachio', corrente=False, quantos=2, limite=4, de_dia=True)
    return m, 'terrachio_mud_cave', (3, 3), 4


# --------------------------------------------------------------------------------------------------- Cripta de Ossos
def cripta():
    g, F = 22, 3
    m = Obra(49, 38, 67, g, (24, 3))
    cx = 24
    m.terreno(elipse(24, 16, 20, 15, 81, 2.2), lambda x, z: 'coarse_dirt' if onda(x * 1.6, 0, z * 1.6, 82) > 0.35 else 'podzol[snowy=false]' if onda(x * 1.3, 0, z * 1.3, 83) > 0.3 else 'grass_block[snowy=false]', g + 6)

    def pedra(x, y, z):
        return escolher(acaso(x, y, z, 84), (0.62, 'deepslate_bricks'), (0.24, 'cracked_deepslate_bricks'), (1, 'cobbled_deepslate'))

    def ossario(x, y, z):
        """Fiadas de ossos entre fiadas de pedra; as caveiras olham de dentro dos nichos."""
        k = (y - F - 1) % 4
        return pedra(x, y, z) if k in (0, 3) else deitado('x' if (x + z) % 2 else 'z')

    hx0, hx1, hz0, hz1, alto = 7, 41, 29, 63, 12         # o salao, por dentro
    teto = lambda x: F + alto - round(5 * (abs(x - cx) / 17) ** 2.4)
    for x in range(hx0 - 2, hx1 + 3):
        for z in range(hz0 - 2, hz1 + 3):
            for y in range(F - 1, F + alto + 3):
                dentro = hx0 <= x <= hx1 and hz0 <= z <= hz1 and F < y <= teto(x)
                if dentro:
                    m.por(x, y, z, AR)
                elif y <= F:
                    tapete = abs(x - cx) <= 2 and hz0 <= z
                    m.por(x, y, z, 'soul_soil' if tapete and acaso(x, y, z, 85) < 0.75 else escolher(acaso(x, y, z, 86), (0.75, 'deepslate_tiles'), (1, 'cracked_deepslate_tiles')))
                elif y <= teto(min(max(x, hx0), hx1)) + 2:
                    parede = x in (hx0 - 1, hx1 + 1) or z in (hz0 - 1, hz1 + 1)
                    m.por(x, y, z, ossario(x, y, z) if parede and y < teto(min(max(x, hx0), hx1)) else pedra(x, y, z))
    # a escadaria, do mausoleu ate o salao
    for i in range(g - F + 1):
        y, z = g - i, 10 + i
        for x in range(cx - 4, cx + 5):
            for h in range(-2, 7):
                yy = y + h
                if abs(x - cx) > 2:
                    if (x, yy, z) not in m.b and yy <= g:
                        m.por(x, yy, z, pedra(x, yy, z))
                elif h == 0:
                    m.por(x, yy, z, escada('deepslate_brick', 'north') if y > F else 'deepslate_tiles')
                elif h < 0:
                    if not m.ar(x, yy, z):
                        m.por(x, yy, z, pedra(x, yy, z))
                elif h <= 5:
                    m.por(x, yy, z, AR)
                elif yy <= g and not m.ar(x, yy, z):
                    m.por(x, yy, z, pedra(x, yy, z))
    # o mausoleu em ruinas em volta da escada
    x0, x1, z0, z1 = 17, 31, 8, 23
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            borda = x in (x0, x1) or z in (z0, z1)
            escadaria = abs(x - cx) <= 2 and z >= 10
            if not (escadaria and m.ar(x, g, z)) and not (escadaria and z <= 11):
                m.por(x, g, z, 'deepslate_tiles' if acaso(x, g, z, 87) < 0.8 else 'coarse_dirt')
            if borda and not (z == z0 and abs(x - cx) <= 2):
                ruina = 6 - int(3.4 * max(0, onda(x * 1.8, 0, z * 1.8, 88) + 0.35))
                for h in range(1, ruina + 1):
                    m.por(x, g + h, z, deitado('y') if (x in (x0, x1) and z in (z0, z1)) or (x - x0) % 7 == 0 and z in (z0, z1) else pedra(x, g + h, z))
            elif borda:
                m.por(x, g + 6, z, pedra(x, g + 6, z))
    for x in (cx - 3, cx + 3):                           # duas presas de osso ladeando a porta
        for h in range(1, 8):
            m.por(x, g + h, z0 - 1, deitado('y'))
        m.por(x + (1 if x < cx else -1), g + 8, z0 - 1, deitado('x'))
    for x in range(x0 + 1, x1):                          # o que sobrou do telhado
        for z in range(z0 + 1, z1):
            if onda(x * 1.5, 0, z * 1.5, 89) > 0.18:
                m.por(x, g + 7, z, laje('deepslate_tile'))
                m.por(x, g + 6, z, pedra(x, g + 6, z)) if (x + z) % 5 == 0 else None
    # tumulos do lado de fora
    for x, z in ((9, 10), (9, 15), (12, 20), (37, 11), (39, 16), (36, 21), (12, 5), (35, 5)):
        if m.ver(x, g, z):
            m.por(x, g + 1, z, 'cobbled_deepslate_wall[up=true,north=none,south=none,east=none,west=none,waterlogged=false]')
            m.por(x, g + 2, z, 'skeleton_skull[powered=false,rotation=8]') if acaso(x, 0, z, 90) < 0.5 else m.por(x, g + 2, z, laje('cobbled_deepslate'))
            for k in (1, 2):
                m.por(x, g, z - k, 'podzol[snowy=false]')
                m.solto(x, z - k, laje('polished_deepslate'))
    # colunas das naves laterais
    for x in (cx - 10, cx + 10):
        for z in range(hz0 + 3, hz1, 7):
            for y in range(F + 1, teto(x) + 1):
                larga = y == F + 1 or y >= teto(x) - 1
                for dx in (-1, 0, 1):
                    for dz in (-1, 0, 1):
                        if (dx, dz) == (0, 0) or larga and abs(dx) + abs(dz) == 1:
                            if m.ar(x + dx, y, z + dz):
                                m.por(x + dx, y, z + dz, deitado('y') if (dx, dz) == (0, 0) else 'polished_deepslate')
    # caixoes nos nichos das paredes
    for lado, x in (('east', hx0 - 1), ('west', hx1 + 1)):
        s = 1 if lado == 'west' else -1
        for z in range(hz0 + 3, hz1 - 1, 7):
            m.caixa((x + s, x + s), (F + 1, F + 4), (z - 2, z + 2), 'polished_deepslate')
            for k in (-1, 0, 1):
                m.por(x, F + 1, z + k, 'dark_oak_planks')
                m.por(x, F + 2, z + k, laje('dark_oak') if k else AR)
                m.por(x, F + 3, z + k, AR)
            m.por(x, F + 2, z, 'skeleton_skull[powered=false,rotation=%d]' % (12 if lado == 'east' else 4))
    # a ossada gigante: a espinha corre junto ao teto e as costelas descem ate o chao, com o caminho por dentro
    for z in range(35, 56):
        m.por(cx, F + alto - 1, z, deitado('z'))
        if z % 3 == 0:
            m.por(cx, F + alto, z, deitado('y'))
            r = 7.4 - 0.10 * abs(z - 44)
            for k in range(0, 60):
                a = math.radians(k * 1.5)
                y = F + 1 + (alto - 2.2) * math.cos(a)
                for s in (-1, 1):
                    x = round(cx + s * r * math.sin(a) ** 0.75)
                    if F < round(y) <= teto(x) and k * 1.5 < 86:
                        m.por(x, round(y), z, deitado('y' if a > 0.8 else 'x'))
    # o cranio, virado para quem chega; o bau fica na boca
    zc = 59
    for x in range(cx - 4, cx + 5):
        for y in range(F + 1, F + 9):
            for z in range(zc - 3, zc + 4):
                h = y - F
                larg = 4 if h >= 4 else 3
                if abs(x - cx) > larg or (h == 8 and (abs(x - cx) > 3 or abs(z - zc) > 2)) or (abs(x - cx) == larg and abs(z - zc) == 3):
                    continue
                boca = h <= 2 and abs(x - cx) <= 2 and z <= zc + 1
                olho = h in (5, 6) and abs(x - cx) in (2, 3) and z <= zc - 1
                nariz = h == 4 and x == cx and z <= zc - 2
                fundo = olho and z == zc - 1
                m.por(x, y, z, 'black_concrete' if fundo else AR if boca or olho or nariz else deitado('z'))
    for x in (cx - 2, cx, cx + 2):                       # dentes
        m.por(x, F + 2, zc - 3, laje('smooth_quartz', 'top'))
    m.bau_em(cx, F + 1, zc + 1, 'north', 'ucdm:chests/arkarnis_crypt')
    m.bau_em(hx0, F + 1, hz1, 'east', 'ucdm:chests/arkarnis_crypt')
    m.bau_em(hx1, F + 1, 37, 'west', 'ucdm:chests/arkarnis_crypt')
    m.bau_em(18, g + 1, 22, 'east', 'ucdm:chests/arkarnis_crypt')
    m.gerador(11, F + 1, 46, 'ucdm:arkarnis', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    m.gerador(37, F + 1, 53, 'ucdm:arkarnis', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    m.gerador(cx, F + 1, 51, 'ucdm:arkarnis', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
    for x, y, z in ((12, F + 1, 31), (36, F + 1, 60), (31, F + 1, 33), (15, F + 1, 58), (20, F + 1, 31)):
        if m.ar(x, y, z):
            m.por(x, y, z, deitado('x'))
    for x in range(28, 34):                              # o ninho, na sombra ao lado do cranio
        for z in range(55, 63):
            if (x - 31) ** 2 + (z - 58.5) ** 2 <= 7 and m.ver(x, F, z) is not None and m.ar(x, F + 1, z):
                m.por(x, F, z, 'soul_soil')
    cantos_com_teia(m, 'cobweb', 0.12, 91, 3)
    for x, z in ((30, 58), (32, 57), (31, 60), (32, 59)):
        m.por(x, F + 1, z, ovo('arkarnis'))
    return m, 'arkarnis_crypt', (2, 4), 5


# --------------------------------------------------------------------------------------------------- Ninho em Brasa
def ninho_em_brasa():
    F = 3
    m = Obra(49, 28, 49, 28, (24, 0))
    c = 24

    def rocha(x, y, z):
        v = onda(x, y * 1.5, z, 101)
        return 'magma_block' if abs(v) < 0.05 else 'smooth_basalt' if v > 0.32 else 'blackstone'

    def camara(x, y, z, folga=0.0):
        w = 1.5 * onda(x, y, z, 102)
        return ((x - c) / (20 + w + folga)) ** 2 + ((z - c) / (20 + w + folga)) ** 2 + (max(y - 6, 0) / (17 + folga)) ** 2 <= 1

    for x, y, z in cada(m):
        if camara(x, y, z) and y > F:
            m.por(x, y, z, AR)
        elif camara(x, y, z, 2.1):
            m.por(x, y, z, 'nether_wart_block' if y == F and camara(x, y, z) and onda(x, 0, z, 103) > 0.4 else rocha(x, y, z))
    monte(m, 12, 33, 4.0, 3, rocha)
    monte(m, 36, 14, 4.2, 4, rocha)
    monte(m, 35, 36, 3.2, 2, rocha)
    for x0, z0, r in ((14, 19, 3.6), (32, 28, 3.2), (22, 37, 2.8)):       # lava em pocas rasas, com borda de magma
        for x in range(x0 - 6, x0 + 7):
            for z in range(z0 - 6, z0 + 7):
                d = math.hypot(x - x0, z - z0) + 0.5 * onda(x * 3, 0, z * 3, 104)
                if m.ar(x, F + 1, z) and d <= r + 1.3:
                    m.por(x, F, z, 'lava[level=0]' if d <= r else 'magma_block')
    for x, z, r, h in ((17, 12, 1.8, 7), (31, 13, 1.6, 6), (12, 27, 1.6, 6), (36, 24, 1.8, 7), (18, 36, 1.5, 6), (29, 37, 1.7, 7)):
        espinho(m, x, z, r, h, rocha, do_teto=True)
    # a teia redonda que atravessa a camara, com um casulo no meio
    alto = 14
    for i in range(12):
        a = math.radians(i * 30 + 8)
        fio(m, (c, alto, c), (round(c + math.cos(a) * 19), alto + 2, round(c + math.sin(a) * 19)), BRASA, 0.6)
    for r in (4, 8, 12):
        for i in range(12):
            a, b = math.radians(i * 30 + 8), math.radians(i * 30 + 38)
            y = alto + round(2 * r / 19)
            fio(m, (round(c + math.cos(a) * r), y, round(c + math.sin(a) * r)), (round(c + math.cos(b) * r), y, round(c + math.sin(b) * r)), BRASA, 0.8)
    bola(m, c, alto - 2, c, 2.4, 3.2, 2.4, lambda x, y, z, d: 'shroomlight' if d < 0.3 else 'orange_stained_glass' if onda(x * 3, y * 2, z * 3, 105) > 0.25 else 'nether_wart_block')
    for k in range(1, 9):
        if m.ar(c, alto + k, c):
            m.por(c, alto + k, c, BRASA)
    # ovos em brasa, em ninhos de teia
    for x0, z0 in ((24, 14), (15, 27), (30, 34), (37, 21)):
        y = m.chao(x0, z0)
        for dx, dz in ((2, 0), (0, 2), (-2, 1)):         # brasas em volta, que clareiam o ninho
            if m.chao(x0 + dx, z0 + dz) == y:
                m.por(x0 + dx, y - 1, z0 + dz, 'shroomlight')
        m.por(x0, y, z0, 'nether_wart_block')
        m.por(x0, y + 1, z0, ovo('fire_lurker'))
        for dx in range(-3, 4):
            for dz in range(-3, 4):
                y = m.chao(x0 + dx, z0 + dz)
                if y and y <= F + 3 and 2.2 < math.hypot(dx, dz) < 3.6 and acaso(x0 + dx, y, z0 + dz, 106) < 0.55 and not m.ver(x0 + dx, y - 1, z0 + dz).startswith('lava'):
                    m.por(x0 + dx, y, z0 + dz, BRASA)
    for graus in (22, 112, 202, 292):
        bau_na_parede(m, c, c, graus, 'fire_lurker_nest', F + 2)
    for x, z in ((23, 20), (18, 30), (31, 21)):
        m.por(x, F + 1, z, 'polished_blackstone')
        m.gerador(x, F + 2, z, 'ucdm:fire_lurker', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True, luz=15)
    portas = []
    for graus in (0, 60, 135, 180, 245, 325):
        a = math.radians(graus)
        x, z = round(c + math.cos(a) * 17.5), round(c + math.sin(a) * 17.5)
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                if m.ver(x + dx, F, z + dz) and math.hypot(x + dx - c, z + dz - c) < 19:
                    m.por(x + dx, F, z + dz, 'blackstone')
                    for h in range(1, 5):
                        if not (m.ver(x + dx, F + h, z + dz) or '').startswith('chest'):
                            m.por(x + dx, F + h, z + dz, AR)
        portas.append(((x, F + 1, z), graus))
    cantos_com_teia(m, BRASA, 0.05, 107)
    for (x, y, z), _ in portas:
        m.caixa((x, x), (y, y + 1), (z, z), AR)
    return m, 'fire_lurker_nest', (3, 4), (c, F + 1, c), portas, 2, 'ember', (34, 82)


# ------------------------------------------------------------------------------------------------- Ponte de Basalto
def ponte():
    F, D = 3, 16                                         # o chao do bercario e o tabuleiro da ponte
    m = Obra(75, 34, 41, 34, (37, 0))
    cx, cz = 37, 20

    def salao(x, y, z, folga=0.0):
        w = 1.2 * onda(x, y, z, 121)
        return (abs(x - cx) / (35 + folga)) ** 4 + (abs(z - cz) / (17 + w + folga)) ** 2.6 + (max(y - 9, 0) / (21 + folga)) ** 2 <= 1

    def rocha(x, y, z):
        """Colunas de basalto juntas, como as de um penhasco."""
        return 'polished_basalt[axis=y]' if acaso(x // 2, 0, z // 2, 122) < 0.35 else 'basalt[axis=y]'

    for x, y, z in cada(m):
        if salao(x, y, z) and y > F:
            m.por(x, y, z, AR)
        elif salao(x, y, z, 1.9):
            m.por(x, y, z, ('blackstone' if onda(x, 0, z, 123) > 0 else 'nether_wart_block' if onda(x, 0, z, 124) > 0.4 else 'smooth_basalt') if y == F and salao(x, y, z) else rocha(x, y, z))
    # degraus de basalto ao longo das paredes, mais altos quanto mais perto delas
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if m.ar(x, F + 1, z):
                perto = (abs(x - cx) / 35) ** 4 + (abs(z - cz) / 17) ** 2.6
                h = int(max(0, perto - 0.62) * 20 * acaso(x // 2, 1, z // 2, 125))
                for y in range(F + 1, F + 1 + min(h, 7)):
                    m.por(x, y, z, rocha(x, y, z))
    # o rio de lava que passa por baixo do trecho quebrado
    for z in range(m.tam[2]):
        meio = 50 + 2.5 * math.sin(z * 0.28)
        for x in range(m.tam[0]):
            d = abs(x - meio)
            if d <= 4.2 and salao(x, F + 1, z):
                for y in range(F + 1, F + 9):
                    if m.ver(x, y, z) not in (None, AR):
                        m.por(x, y, z, AR)
                m.por(x, F, z, 'lava[level=0]' if d <= 2.8 else 'magma_block')
    for z in (12, 13, 27, 28):                           # duas passagens de pedra sobre o rio
        for x in range(44, 57):
            if (m.ver(x, F, z) or '').startswith('lava'):
                m.por(x, F, z, 'polished_blackstone')
    # a ponte: tabuleiro, arcos entre os pilares e pilares ate o chao
    pilares = (14, 33, 60)
    for x in range(m.tam[0]):
        for z in range(cz - 3, cz + 4):
            if not (salao(x, D, z) or salao(x, D + 1, z)):
                continue
            quebrada = 45 <= x <= 53 and z > cz - 1 - (x % 3 == 0)
            if quebrada:
                continue
            dist = min(abs(x - p) for p in pilares)
            fundo = 1 + (3 if dist <= 3 else 2 if dist <= 5 else 1 if dist <= 8 else 0)
            for k in range(fundo):
                if abs(z - cz) <= 2 or k == 0:
                    m.por(x, D - k, z, 'polished_basalt[axis=x]' if k == 0 and abs(z - cz) == 3 else 'smooth_basalt' if k == 0 else 'basalt[axis=x]')
            if dist <= 1 and abs(z - cz) <= 2:
                for y in range(F + 1, D - fundo + 1):
                    m.por(x, y, z, 'polished_basalt[axis=y]' if dist == 1 and abs(z - cz) == 2 else 'basalt[axis=y]')
            for y in range(D + 1, D + 6):
                m.por(x, y, z, AR)
            if abs(z - cz) == 3 and x % 4 == 1 and acaso(x, 0, z, 126) < 0.85:
                m.por(x, D + 1, z, 'polished_basalt[axis=y]')
                m.por(x, D + 2, z, 'polished_basalt[axis=y]')
            elif abs(z - cz) == 3 and acaso(x, 0, z, 127) < 0.6:
                m.por(x, D + 1, z, 'polished_blackstone_wall[up=true,north=none,south=none,east=low,west=low,waterlogged=false]')
    for x, z, h in ((47, 23, 1), (49, 24, 2), (44, 23, 1), (55, 22, 2), (54, 24, 1)):      # o que caiu dela
        for y in range(F + 1, F + 1 + h):
            if m.ar(x, y, z):
                m.por(x, y, z, 'smooth_basalt')
    # a descida: um patamar na ponta oeste e uma rampa encostada na parede norte
    for x in range(12, 16):
        for z in range(8, cz - 2):
            for y in range(D + 1, D + 5):
                m.por(x, y, z, AR)
            m.por(x, D, z, 'smooth_basalt')
            m.por(x, D - 1, z, 'basalt[axis=x]')
    for x in range(16, 42):
        y = max(F, D - (x - 14) // 2)
        for z in (8, 9, 10):
            for k in range(F + 1, y + 1):
                m.por(x, k, z, 'smooth_basalt' if k == y else rocha(x, k, z))
            for k in range(y + 1, y + 5):
                m.por(x, k, z, AR)
    # os ninhos do bercario
    ninhos = ((24, 25, 3), (32, 28, 2), (41, 25, 3), (24, 15, 2), (40, 15, 2), (61, 25, 3), (62, 14, 2))
    for x0, z0, n in ninhos:
        for x in range(x0 - 4, x0 + 5):
            for z in range(z0 - 4, z0 + 5):
                d = math.hypot(x - x0, z - z0) + 0.3 * onda(x * 3, 0, z * 3, 128)
                if m.ar(x, F + 1, z) and m.ver(x, F, z) and not m.ver(x, F, z).startswith('lava'):
                    if d < 3.6:
                        m.por(x, F, z, 'nether_wart_block' if d < 2.6 else 'magma_block')
                    if 2.7 <= d < 3.6 and acaso(x, 0, z, 129) < 0.75:
                        m.por(x, F + 1, z, laje('crimson') if acaso(x, 1, z, 129) < 0.4 else 'crimson_hyphae[axis=x]')
        for i in range(n):
            a = math.radians(360 / n * i + x0 * 7)
            x, z = round(x0 + math.cos(a) * 1.4), round(z0 + math.sin(a) * 1.4)
            if m.ar(x, F + 1, z):                        # brasas no fundo, que aquecem o ovo
                m.por(x, F, z, 'shroomlight')
    for x, z, r, h in ((22, 13, 1.6, 7), (30, 26, 1.8, 9), (44, 28, 1.6, 7), (56, 15, 1.8, 8), (64, 24, 1.4, 6), (36, 12, 1.3, 6), (50, 30, 1.4, 6)):
        espinho(m, x, z, r, h, rocha, do_teto=True)
    m.bau_em(65, D + 1, cz + 2, 'west', 'ucdm:chests/boongalong_bridge')
    for x, z, lado in ((33, 23, 'south'), (60, 17, 'north'), (22, 28, 'north')):
        y = m.chao(x, z)
        m.bau_em(x, y, z, lado, 'ucdm:chests/boongalong_bridge')
    for x, z in ((29, 20), (43, 20), (57, 20)):
        m.por(x, F + 1, z, 'polished_blackstone')
        m.gerador(x, F + 2, z, 'ucdm:boongalong', corrente=False, quantos=2, limite=5, de_dia=True, luz=15)
    portas = [((5, D + 1, cz), 180), ((69, D + 1, cz), 0), ((19, F + 1, 0), 270), ((31, F + 1, 0), 90), ((62, F + 1, 0), 90), ((41, F + 1, 0), 270)]
    prontas = []
    for (x, y, z), graus in portas:
        if y == F + 1:                                   # rente a parede daquele lado
            passo = -1 if graus == 270 else 1
            z = cz
            while salao(x, F + 1, z + 3 * passo):
                z += passo
            for dx in range(-2, 3):
                for zz in range(cz + 6 * passo, z + 2 * passo, passo):
                    if graus == 270 and zz in (8, 9, 10, 11):
                        continue
                    for h in range(1, 5):
                        if m.ver(x + dx, F + h, zz) not in (None, AR) and not m.ver(x + dx, F + h, zz).startswith('chest'):
                            m.por(x + dx, F + h, zz, AR)
        prontas.append(((x, y, z), graus))
    # a rampa fecha a parede norte ate x = 41: ali nao cabe porta
    prontas = [p for p in prontas if not (p[1] == 270)] + [((62, F + 1, 7), 270)]
    for dx in range(-2, 3):
        for z in range(6, 11):
            for h in range(1, 5):
                if m.ver(62 + dx, F + h, z):
                    m.por(62 + dx, F + h, z, AR)
            if m.ver(62 + dx, F, z):
                m.por(62 + dx, F, z, 'blackstone')
    for x0, z0, _ in ninhos:                             # por ultimo: as saidas abrem caminho por cima dos ninhos
        assert m.ar(x0, F + 1, z0) and m.cheio(x0, F, z0), ('boongalong_bridge', 'ninho tapado', x0, z0)
        m.por(x0, F + 1, z0, ovo('boongalong'))
    return m, 'boongalong_bridge', (2, 2), (cx, F + 1, cz), prontas, 2, 'basalt', (34, 76)


def main():
    for obra in (geleira, poco, lamacal, cripta):
        m, nome, corpo, degrau = obra()
        conferir(m, nome, corpo)
        m.gravar(nome)
        dados = {'type': 'ucdm:surface_site', 'biomes': '#ucdm:has_structure/' + nome, 'step': 'surface_structures', 'terrain_adaptation': 'none', 'spawn_overrides': {},
                 'template': 'ucdm:' + nome, 'size': list(m.tam), 'entrance': [m.entrada[0], 0, m.entrada[1]], 'ground_layer': m.g, 'max_step': degrau}
        if nome == 'terrachio_mud_cave':
            dados['max_water'] = 3
        escrever(nome, dados)
    for obra in (ninho_em_brasa, ponte):
        m, nome, corpo, centro, portas, minimo, estilo, alturas = obra()
        conferir(m, nome, corpo, [p for p, _ in portas])
        m.gravar(nome)
        escrever(nome, {'type': 'ucdm:cave_site', 'biomes': '#ucdm:has_structure/' + nome, 'step': 'underground_structures', 'terrain_adaptation': 'none', 'spawn_overrides': {},
                        'template': 'ucdm:' + nome, 'size': list(m.tam), 'center': list(centro), 'gates': [{'at': list(p), 'angle': a} for p, a in portas],
                        'min_tunnels': minimo, 'tunnels': estilo, 'min_height': alturas[0], 'max_height': alturas[1]})


def escrever(nome, dados):
    with open(os.path.join(DADOS, nome + '.json'), 'w', encoding='utf-8', newline='\n') as f:
        json.dump(dados, f, indent=2)
        f.write('\n')


if __name__ == '__main__':
    main()
