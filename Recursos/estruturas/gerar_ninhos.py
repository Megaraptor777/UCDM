"""Leva 3 das construcoes dos mobs do UCDM: ninhos e campos abertos (SurfaceSiteStructure).

- megaloraptor_nest (Ninho de Megaloraptor)              - stegas_grove     (Bosque de Samambaias Gigantes, Stegas)
- sauronyx_nest e rusted_nest (de Sauronyx)                - shogalla_craters (Campo de Crateras, Shogalla)
- arvoris_nest      (Ninho de Arvoris)
- anker_valley      (Vale das Couracas, Anker)           - terrashark_pool  (Piscina dos Ossos, Terrashark)

Os ninhos e a piscina tem geradores; os outros quatro (o do Arvoris entre eles) tem os donos ja la, em numero fixo, e eles nao voltam depois de
mortos. As regras sao as de gerar_construcoes.py: sem sorteio, frente em z = 0, e este script escreve o json de cada uma.

Rode da raiz do projeto: python Recursos/estruturas/gerar_ninhos.py
"""
import math
import sys
from collections import deque

from gerar_estruturas import AR, BYTE, FLOAT, INT, INTS, LIST, STRING, escolher, onda
from gerar_construcoes import Obra, conferir, elipse
from gerar_subterraneos import acaso, bola, cada, deitado, escrever

CRISTAL, DRUSA, NEON = 'ucdm:green_crystal_block', 'ucdm:green_crystal_cluster', 'ucdm:neon_pool'
COURACA, DERRETIDO, AGUA = 'ucdm:fossil_armor', 'ucdm:molten_glass', 'water[level=0]'
CESPEDE = 'grass_block[snowy=false]'


def ovo(bicho):
    return 'ucdm:%s_egg[hatch=0]' % bicho


def mancha(x, z, sal):
    """Um valor de 0 a 1, igual em todas as faixas, que muda devagar: junta as cores do chao em manchas em vez de salpicos."""
    v = (onda(x * 1.7, 0, z * 1.7, sal) + onda(x * 3.1, 9, z * 3.1, sal + 7) * 0.45) * 1.25 + (acaso(x, 5, z, sal) - 0.5) * 0.22
    return min(0.999, max(0.0, 1 / (1 + math.exp(-2.6 * v))))


def relevo(m, dentro, altura, solo, ceu, grossura=4):
    """O chao na altura de cada coluna: solo(x, y, z, fundo) nas camadas de cima (fundo 0 e a da superficie) e ar ate `ceu`."""
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            if dentro(x, z):
                h = altura(x, z)
                for y in range(max(0, h - grossura + 1), min(ceu + 1, m.tam[1])):
                    m.por(x, y, z, solo(x, y, z, h - y) if y <= h else AR)


def topo(m, x, z):
    """A primeira altura livre acima do que houver na coluna."""
    return max((y for y in range(m.tam[1]) if m.cheio(x, y, z)), default=m.g) + 1


def prisma(m, x, y, z, rumo, inclina, comprimento, raio, bloco, ponta=0.35):
    """Uma coluna facetada que sai do chao inclinada para `rumo` (graus) e afina no ultimo terco."""
    a = math.radians(rumo)
    n = math.sqrt(1 + inclina * inclina)
    eixo = (math.cos(a) * inclina / n, 1 / n, math.sin(a) * inclina / n)
    alcance = math.ceil(comprimento + raio) + 1
    for i in range(-alcance, alcance + 1):
        for j in range(-2, alcance + 1):
            for k in range(-alcance, alcance + 1):
                t = i * eixo[0] + j * eixo[1] + k * eixo[2]
                if not -2 <= t <= comprimento:
                    continue
                q = [c - t * e for c, e in zip((i, j, k), eixo)]
                r = raio * min(1, (comprimento - t) / (comprimento * ponta) + 0.12)
                # secao em losango, como a faceta da textura
                if abs(q[0]) * 0.62 + abs(q[2]) * 0.62 + abs(q[1]) * 0.45 <= max(r, 0.45):
                    m.por(x + i, y + j, z + k, bloco(t / comprimento) if callable(bloco) else bloco)


def drusas(m, sal, quanto, perto=1):
    """Aglomerados nas faces livres de cristal e no chao em volta."""
    novas = {}
    for (x, y, z), e in list(m.b.items()):
        if e != CRISTAL:
            continue
        for (dx, dy, dz), face in (((0, 1, 0), 'up'), ((1, 0, 0), 'east'), ((-1, 0, 0), 'west'), ((0, 0, 1), 'south'), ((0, 0, -1), 'north')):
            p = (x + dx, y + dy, z + dz)
            if m.ar(*p) and acaso(*p, sal) < quanto:
                novas[p] = face
            if dy == 0:
                for w in (0, 1, 2):
                    q = (p[0] + dx * perto, p[1] - w, p[2] + dz * perto)
                    if m.ar(*q) and m.cheio(q[0], q[1] - 1, q[2]) and m.ver(q[0], q[1] - 1, q[2]) != CRISTAL and acaso(*q, sal + 1) < quanto * 0.6:
                        novas.setdefault(q, 'up')
    for p, face in novas.items():
        m.por(*p, '%s[facing=%s,waterlogged=false]' % (DRUSA, face))


def costelas(m, x0, z0, dx, dz, quantas, raio, base, passo=2, abre=100):
    """Costelas em arco que saem da espinha e se fecham por cima, encolhendo para a cauda. (dx, dz) e o rumo da espinha."""
    for i in range(-1, quantas * passo + 1):
        m.por(x0 + dx * i, base, z0 + dz * i, deitado('x' if dx else 'z'))
    for n in range(quantas):
        r = raio * (1 - 0.45 * (n / max(1, quantas - 1)) ** 1.5)
        for lado in (-1, 1):
            for graus in range(0, abre, 6):
                a = math.radians(graus)
                v, h = round(r * math.sin(a)) * lado, round(r * (1 - math.cos(a)) * 1.05)
                p = (x0 + dx * n * passo + (0 if dx else v), base + h, z0 + dz * n * passo + (v if dx else 0))
                if m.dentro(p):
                    m.por(*p, deitado('y' if 35 < graus else 'z' if dx else 'x'))


def bicho(m, nome, x, y, z, rumo, filhote=False, dormindo=False, mais=None):
    nbt = {'id': (STRING, 'ucdm:' + nome), 'PersistenceRequired': (BYTE, 1), 'Rotation': (LIST, (FLOAT, [float(rumo), 0.0]))}
    if filhote:
        nbt['Age'] = (INT, -24000)
    if dormindo:
        nbt['Sleeping'] = (BYTE, 1)
    nbt.update(mais or {})
    m.entidades.append((x + 0.5, float(y), z + 0.5, nbt))


def caberia(m, nome, x, y, z, largura, altura):
    """O dono precisa nascer com o corpo todo no ar e o chao firme embaixo."""
    r = largura / 2
    for i in range(math.floor(x + 0.5 - r), math.floor(x + 0.5 + r) + 1):
        for k in range(math.floor(z + 0.5 - r), math.floor(z + 0.5 + r) + 1):
            for j in range(math.ceil(altura)):
                assert y + j >= m.tam[1] or m.ver(i, y + j, k) in (None, AR, 'short_grass', 'fern', 'moss_carpet'), (nome, 'dono preso', i, y + j, k, m.ver(i, y + j, k))
    assert m.cheio(x, y - 1, z), (nome, 'dono sem chao', x, y, z)


def mato(m, sal, quanto, onde=lambda x, z: True, plantas=((0.6, 'short_grass'), (0.3, 'fern'), (1, 'large_fern'))):
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            y = topo(m, x, z)
            if y < m.tam[1] - 1 and m.ver(x, y - 1, z) in (CESPEDE, 'podzol[snowy=false]', 'moss_block', 'coarse_dirt') and m.ar(x, y, z) and onde(x, z) and acaso(x, 0, z, sal) < quanto * (1 + onda(x, 0, z, sal)):
                e = escolher(acaso(x, 1, z, sal), *plantas)
                if e == 'large_fern':
                    if m.ar(x, y + 1, z):
                        m.por(x, y, z, 'large_fern[half=lower]')
                        m.por(x, y + 1, z, 'large_fern[half=upper]')
                else:
                    m.por(x, y, z, e)


# -------------------------------------------------------------------------------------------- Ninho de Megaloraptor
def ninho_de_raptor():
    g = 5
    m = Obra(53, 24, 53, g, (26, 3))
    cx, cz = 26, 28

    def longe(x, z):
        return math.hypot(x - cx, z - cz) + 0.9 * onda(x * 1.6, 0, z * 1.6, 201)

    def entrada(x, z):
        return z < cz and abs(x - cx - 0.8 * math.sin(z * 0.5)) <= 2.6

    def altura(x, z):
        d = longe(x, z)
        if d < 8.5:
            return g - 1
        if entrada(x, z):
            return g - 1 if d < 10 else g
        if d < 12.5:
            return min(g + 3, g - 1 + math.ceil((d - 8.5) * 1.25))
        return max(g, round(g + 3 - (d - 12.5) * 0.75))

    def solo(x, y, z, fundo):
        d, v = longe(x, z), acaso(x, y, z, 202)
        if d < 8.5 and fundo == 0:
            # palha trancada: feixes deitados em xadrez
            return escolher(v, (0.72, 'hay_block[axis=%s]' % ('x' if (x // 2 + z // 2) % 2 else 'z')), (0.16, 'packed_mud'), (1, 'coarse_dirt'))
        if d < 16:
            return escolher(v, (0.4, 'coarse_dirt'), (0.34, 'packed_mud'), (0.14, 'rooted_dirt'), (1, 'moss_block'))
        if fundo:
            return 'dirt'
        return escolher(mancha(x, z, 203), (0.2, 'coarse_dirt'), (0.08, 'moss_block'), (1, CESPEDE))

    relevo(m, elipse(26, 26, 25, 25, 204, 2.2), altura, solo, g + 9)
    # galhos grossos trancados na borda do ninho, em tres voltas
    for volta, (r, cada_um) in enumerate(((10.4, 15), (12.2, 13), (13.6, 17))):
        for i in range(cada_um):
            a = 2 * math.pi * (i + 0.5 * volta) / cada_um
            px, pz = cx + math.cos(a) * r, cz + math.sin(a) * r
            if entrada(round(px), round(pz)):
                continue
            torto = a + math.pi / 2 + (0.35 if i % 2 else -0.3)
            ux, uz = math.cos(torto), math.sin(torto)
            for k in range(-2, 3):
                x, z = round(px + ux * k), round(pz + uz * k)
                if not entrada(x, z) and math.hypot(x - cx, z - cz) > 8.8:
                    m.por(x, min(topo(m, x, z), g + 4), z, '%s[axis=%s]' % (('dark_oak_log', 'stripped_dark_oak_log', 'spruce_log')[(i + volta) % 3], 'x' if abs(ux) > abs(uz) else 'z'))
    # os cristais: rompem a borda para fora, os maiores atras
    for graus, r, comp, raio, inclina in ((90, 14.0, 13, 2.0, 0.42), (62, 13.6, 9, 1.5, 0.6), (118, 13.8, 10, 1.5, 0.55), (25, 13.4, 10, 1.6, 0.5), (155, 13.6, 11, 1.7, 0.5), (0, 14.6, 5, 1.0, 0.8),
                                          (188, 14.0, 7, 1.2, 0.65), (218, 13.2, 9, 1.4, 0.5), (322, 13.4, 8, 1.3, 0.5), (246, 13.0, 5, 1.0, 0.5), (294, 13.2, 5, 1.0, 0.5), (76, 18.5, 5, 1.0, 0.7), (104, 19.0, 4, 0.9, 0.7)):
        a = math.radians(graus)
        x, z = round(cx + math.cos(a) * r), round(cz + math.sin(a) * r)
        prisma(m, x, altura(x, z), z, graus, inclina, comp, raio, CRISTAL)
    for x, z, comp, rumo in ((8, 14, 4, 200), (45, 16, 5, 330), (7, 34, 4, 170), (46, 40, 4, 40), (20, 7, 3, 250)):
        prisma(m, x, g, z, rumo, 0.45, comp, 0.9, CRISTAL)
    drusas(m, 205, 0.05)
    # os ovos: tres no meio, em cama de musgo, e um em cada ninho dos lados
    for x0, z0, ovos in ((cx, cz + 1, ((-1, 0), (1, -1), (0, 2))), (cx - 6, cz - 1, ((0, 0),)), (cx + 6, cz, ((0, 0),))):
        r = 2.9 if len(ovos) > 1 else 1.6
        for x in range(x0 - 3, x0 + 4):
            for z in range(z0 - 3, z0 + 4):
                if math.hypot(x - x0, z - z0) <= r:
                    m.por(x, g - 1, z, 'moss_block')
                    if m.ar(x, g, z) and math.hypot(x - x0, z - z0) > r - 1:
                        m.por(x, g, z, 'moss_carpet')
        for dx, dz in ovos:
            m.por(x0 + dx, g, z0 + dz, ovo('megaloraptor'))
    # geradores em pedestais de cristal, encostados na borda
    for x, z in ((cx - 5, cz + 6), (cx + 6, cz + 5)):
        m.por(x, g - 1, z, CRISTAL)
        m.gerador(x, g, z, 'ucdm:megaloraptor', corrente=False, quantos=2, limite=4, de_dia=True)
    m.bau_em(cx + 1, g, cz + 7, 'north', 'ucdm:chests/megaloraptor_nest')
    m.bau_em(cx - 7, g, cz - 4, 'east', 'ucdm:chests/megaloraptor_nest')
    # a caca: uma carcaca limpa do lado de fora, com o terceiro bau dentro
    costelas(m, 39, 9, 0, 1, 4, 2.6, g + 1, abre=120)
    m.por(39, g + 1, 7, deitado('z'))
    m.por(39, g + 2, 7, 'skeleton_skull[powered=false,rotation=0]')
    m.bau_em(38, g + 1, 13, 'west', 'ucdm:chests/megaloraptor_nest')
    for x, z, eixo in ((22, 9, 'x'), (32, 6, 'z'), (12, 22, 'z'), (15, 43, 'x')):
        m.solto(x, z, deitado(eixo))
    mato(m, 206, 0.16, lambda x, z: math.hypot(x - cx, z - cz) > 15 and not entrada(x, z))
    return m, 'megaloraptor_nest', (1, 3), 4


# ------------------------------------------------------------------------------------------------ Ninho de Sauronyx
def ninho_de_sauronyx(dono='sauronyx'):
    g = 5
    m = Obra(61, 24, 61, g, (30, 3))
    cx, cz = 30, 33
    # x, z e raio de cada poca; a primeira de cada lado se liga ao ninho por um filete
    pocas = ((12, 24, 5.2), (49, 28, 5.6), (17, 47, 4.6), (45, 49, 4.2), (15, 10, 3.2), (46, 11, 3.6))

    def poca(x, z):
        return min(math.hypot(x - px, z - pz) + 0.8 * onda(x * 2.1, 0, z * 2.1, 220 + i) - r for i, (px, pz, r) in enumerate(pocas))

    def longe(x, z):
        return math.hypot(x - cx, z - cz) + 0.8 * onda(x * 1.4, 0, z * 1.4, 211)

    def altura(x, z):
        d = longe(x, z)
        if d < 8.6:
            return g + 1
        return max(g, round(g + 2.4 - max(0, d - 11.5) * 0.45)) if poca(x, z) > 1.5 else g

    def solo(x, y, z, fundo):
        v, d = acaso(x, y, z, 212), longe(x, z)
        if fundo == 0 and y == g and poca(x, z) <= 0:
            return NEON
        if poca(x, z) <= 1.6:
            return escolher(v, (0.45, 'mossy_cobblestone'), (0.3, 'moss_block'), (1, 'packed_mud'))
        if d < 8.6 and fundo == 0:
            return escolher(v, (0.5, 'packed_mud'), (0.3, 'moss_block'), (1, 'hay_block[axis=%s]' % ('x' if (x // 2 + z // 2) % 2 else 'z')))
        if d < 15:
            return escolher(v, (0.55, 'packed_mud'), (0.25, 'moss_block'), (1, 'coarse_dirt'))
        if fundo:
            return 'dirt'
        return escolher(mancha(x, z, 213), (0.08, 'coarse_dirt'), (0.2, 'podzol[snowy=false]'), (0.16, 'moss_block'), (1, CESPEDE))

    relevo(m, elipse(30, 30, 29, 29, 214, 2.4), altura, solo, g + 11)
    # a borda do ninho: troncos inteiros deitados em volta, dois de altura, abertos para a frente
    for andar, (r, quantos) in enumerate(((10.2, 13), (10.8, 12))):
        for i in range(quantos):
            a = 2 * math.pi * (i + 0.5 * andar) / quantos
            if math.sin(a) < -0.86:
                continue
            ux, uz = -math.sin(a + 0.12), math.cos(a + 0.12)
            tronco = ('jungle_log', 'mangrove_log', 'stripped_jungle_log')[(i + andar) % 3]
            for k in range(-3, 4):
                for largo in (0, 1):
                    x, z = round(cx + math.cos(a) * (r + largo * 0.9) + ux * k), round(cz + math.sin(a) * (r + largo * 0.9) + uz * k)
                    if longe(x, z) > 8.2 and (andar or largo or True) and not (z < cz and abs(x - cx) < 4):
                        m.por(x, g + 2 + andar, z, '%s[axis=%s]' % (tronco, 'x' if abs(ux) > abs(uz) else 'z'))
    # cipos e musgo por cima dos troncos
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            y = topo(m, x, z)
            if 8 < math.hypot(x - cx, z - cz) < 15 and (m.ver(x, y - 1, z) or '').find('_log') > 0 and acaso(x, 0, z, 215) < 0.4:
                m.por(x, y, z, 'moss_carpet')
    # os ovos, em camas de folhas
    for x0, z0 in ((cx - 3, cz + 3), (cx + 3, cz + 4), (cx, cz - 1)):
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                if abs(dx) + abs(dz) <= 2 and (dx, dz) != (0, 0):
                    m.por(x0 + dx, g + 2, z0 + dz, 'moss_carpet')
        m.por(x0, g + 1, z0, 'moss_block')
        m.por(x0, g + 2, z0, ovo(dono))
    # filetes de neon que descem do ninho ate as duas pocas maiores
    for px, pz, r in pocas[:2]:
        n = int(math.hypot(px - cx, pz - cz) * 2)
        for k in range(n + 1):
            t = k / n
            x, z = round(cx + (px - cx) * t), round(cz + (pz - cz) * t + 1.5 * math.sin(t * 9))
            if math.hypot(x - cx, z - cz) > 13.5 and poca(x, z) > -1:
                y = topo(m, x, z) - 1
                if m.ver(x, y, z) != NEON and m.ver(x, y, z).find('_log') < 0:
                    m.por(x, y, z, NEON)
                    m.por(x, y - 1, z, 'mossy_cobblestone')
                    for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):     # a poca nao fica pendurada no degrau
                        if m.ar(x + dx, y, z + dz) and acaso(x + dx, y, z + dz, 216) < 0.8:
                            m.por(x + dx, y, z + dz, 'mossy_cobblestone')
    # tocos roidos na beira das pocas
    for x, z, h in ((7, 30, 5), (18, 20, 4), (54, 23, 6), (43, 33, 3), (12, 52, 5), (50, 45, 4), (21, 11, 3), (51, 15, 4)):
        for dx in (0, 1):
            for dz in (0, 1):
                y0 = topo(m, x + dx, z + dz)
                for k in range(h - (dx + dz) - (x + dx * 3 + dz) % 2):
                    m.por(x + dx, y0 + k, z + dz, 'mangrove_log[axis=y]' if x % 2 else 'jungle_log[axis=y]')
    # um tronco oco caido, com um bau dentro
    for x in range(20, 33):
        for dy in range(-2, 3):
            for dz in range(-2, 3):
                d = math.hypot(dy, dz)
                if d < 2.5 and not (x < 23 and dy > 0 and acaso(x, dy, dz, 217) < 0.5):
                    m.por(x, g + 2 + dy, 55 + dz, AR if d < 1.5 and dy > -1 else 'jungle_log[axis=x]')
    for x in range(20, 33):
        if m.ar(x, g + 5, 55) and acaso(x, 0, 55, 218) < 0.6:
            m.por(x, g + 5, 55, 'moss_carpet')
    m.bau_em(29, g + 2, 55, 'west', 'ucdm:chests/%s_nest' % dono)
    # ossada grande de uma presa
    costelas(m, 53, 36, 0, 1, 5, 3.4, g + 1, abre=130)
    bola(m, 53, g + 2, 33, 1.5, 1.4, 1.8, 'bone_block[axis=z]')
    m.bau_em(53, g + 2, 40, 'north', 'ucdm:chests/%s_nest' % dono)
    m.bau_em(cx + 6, g + 2, cz - 2, 'west', 'ucdm:chests/%s_nest' % dono)
    m.bau_em(cx - 6, g + 2, cz + 1, 'east', 'ucdm:chests/%s_nest' % dono)
    for x, z in ((25, 16), (36, 17)):
        y = topo(m, x, z)
        m.por(x, y - 1, z, 'mossy_cobblestone')
        m.gerador(x, y, z, 'ucdm:' + dono, corrente=False, quantos=1, limite=2, espera=(400, 1200), de_dia=True)
    # marcas das garras no chao, tres riscos paralelos
    for x0, z0 in ((29, 8), (33, 11), (28, 14)):
        for risco in (-1, 0, 1):
            for k in range(-1 - (risco == 0), 2):
                m.por(x0 + risco * 2 // 2, g, z0 + k, 'coarse_dirt' if k else 'packed_mud')
    mato(m, 219, 0.3, lambda x, z: math.hypot(x - cx, z - cz) > 14 and poca(x, z) > 1 and not (z < 20 and 22 < x < 39), ((0.35, 'short_grass'), (0.4, 'fern'), (1, 'large_fern')))
    # onde a poca encosta no fim do molde, uma margem: fora dali o chao pode ser mais baixo
    for (x, y, z), e in list(m.b.items()):
        if e == NEON:
            for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                if m.ver(x + dx, y, z + dz) is None:
                    m.por(x + dx, y, z + dz, 'mossy_cobblestone')
    return m, dono + '_nest', (5, 9), 4


# ------------------------------------------------------------------------------------------------ Ninho de Rusted
NO_DESERTO = {'jungle_log': 'acacia_log', 'mangrove_log': 'stripped_acacia_log', 'stripped_jungle_log': 'stripped_oak_log', 'mossy_cobblestone': 'smooth_sandstone',
              'moss_block': 'sandstone', 'dirt': 'sandstone', 'coarse_dirt': 'packed_mud', 'podzol': 'sand', 'grass_block': 'sand', 'moss_carpet': None, 'fern': 'dead_bush', 'short_grass': 'dead_bush', 'large_fern': None}


def ninho_de_rusted():
    """O mesmo ninho no deserto: madeira seca, areia e arenito, neon laranja e, no lugar do mato, arbustos mortos."""
    m, nome, corpo, degrau = ninho_de_sauronyx('rusted')
    for (x, y, z), e in sorted(m.b.items(), key=lambda b: b[0][1]):          # de baixo para cima: o arbusto olha a areia que ja trocou
        bloco, _, resto = e.partition('[')
        if e == NEON:
            novo = 'ucdm:rusted_neon'
        elif bloco not in NO_DESERTO:
            continue
        else:
            novo = NO_DESERTO[bloco] or AR
            if novo.endswith('_log'):
                novo += '[' + resto
            if novo == 'dead_bush' and not (m.ver(x, y - 1, z) == 'sand' and acaso(x, y, z, 230) < 0.22):
                novo = AR
            if bloco == 'moss_block' and m.ver(x, y + 1, z) == ovo('rusted'):
                novo = 'hay_block[axis=y]'
        m.b[x, y, z] = novo
    return m, nome, corpo, degrau


# ----------------------------------------------------------------------------------------------- Vale das Couracas
def vale():
    g, F = 11, 5                                         # F: a camada do chao do vale
    m = Obra(63, 26, 63, g, (31, 2))
    c = 31

    def altura(x, z):
        """Uma bacia comprida; a leste e a oeste as encostas sobem em patamares de rocha."""
        d = math.hypot((x - c) / 24, (z - c) / 34) + 0.05 * onda(x * 1.3, 0, z * 1.3, 231)
        lombo = 3.2 * max(0, 1 - abs(abs(x - c) - 25) / 5) * max(0, 1 - ((z - c) / 25) ** 2) * (0.8 + 0.5 * onda(x, 0, z, 232))
        return round(min(g, F + (g - F) * max(0, (d - 0.45) / 0.5)) + lombo)

    def solo(x, y, z, fundo):
        v = acaso(x, y, z, 233)
        inclinado = max(abs(altura(x + dx, z + dz) - altura(x, z)) for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if inclinado > 1 or fundo and abs(x - c) > 17:
            # as camadas da rocha, com faixas de fossil
            return ('dripstone_block', 'packed_mud', 'terracotta', 'packed_mud', 'smooth_sandstone', 'dripstone_block', COURACA)[y % 7]
        if fundo:
            return 'dirt'
        return escolher(mancha(x, z, 234), (0.08, 'packed_mud'), (0.18, 'coarse_dirt'), (1, CESPEDE))

    relevo(m, elipse(c, c, 30, 30, 235, 2.2), altura, solo, g + 9, 5)

    def casco(cx, cz, comp, larg, alt, rumo, enterra=1, quebra=0.0, cabeca=True, cauda=0):
        """A couraca de um Anker antigo, oca e aberta nas pontas: placas em fileiras com um osso em cada quilha e espinhos nos flancos."""
        a = math.radians(rumo)
        ux, uz = math.cos(a), math.sin(a)
        base = altura(cx, cz) + 1 - enterra
        R = math.ceil(comp + 6)
        for x in range(cx - R, cx + R + 1):
            for z in range(cz - R, cz + R + 1):
                u, v = (x - cx) * ux + (z - cz) * uz, -(x - cx) * uz + (z - cz) * ux
                for h in range(0, alt + 3):
                    y = base + h
                    d = math.sqrt((u / comp) ** 2 + (v / larg) ** 2 + (h / alt) ** 2)
                    dentro = math.sqrt((u / (comp + 1)) ** 2 + (v / max(1, larg - 1.25)) ** 2 + (h / max(1, alt - 1.25)) ** 2)
                    if abs(u) > comp * 0.8:
                        continue
                    if d <= 1 and dentro > 1:
                        if quebra and onda(x * 2.3, y * 2.3, z * 2.3, cx) > 1 - quebra and h > 1:
                            continue
                        m.por(x, y, z, COURACA if h or enterra == 0 else 'packed_mud')
                    elif dentro <= 1 and h >= enterra:
                        m.por(x, y, z, AR)
                    elif dentro <= 1:
                        m.por(x, y, z, 'coarse_dirt')
        # as quilhas: fileiras de ossos por cima, e espinhos de lado
        for k in range(-int(comp * 0.7) // 3, int(comp * 0.7) // 3 + 1):
            for graus in ((-62, -30, 0, 30, 62) if larg > 5 else (-50, 0, 50)):
                b = math.radians(graus)
                fora = math.sqrt(max(0.1, 1 - (3 * k / comp) ** 2))
                for e in range(2 if graus == 0 or larg < 5 else 3):
                    v, h = (larg * fora + e * 0.8) * math.sin(b), (alt * fora + e * 0.8) * math.cos(b)
                    p = (round(cx + 3 * k * ux - v * uz), round(base + h), round(cz + 3 * k * uz + v * ux))
                    if m.dentro(p) and m.ver(*p) in (AR, None) and (m.cheio(p[0], p[1] - 1, p[2]) or e):
                        m.por(*p, 'bone_block[axis=y]')
        if cabeca:
            hx, hz = cx + ux * (comp * 0.8 + 3), cz + uz * (comp * 0.8 + 3)
            r = 1.2 + larg * 0.16
            y = base + r * 0.7
            bola(m, hx, y, hz, r * (1.25 if abs(ux) > 0.5 else 1), r * 0.85, r * (1.25 if abs(uz) > 0.5 else 1), 'bone_block[axis=y]')
            for lado in (-1, 1):                         # orbitas e chifres
                p = (round(hx + ux * r * 0.6 - uz * lado * r * 0.85), round(y + 0.4), round(hz + uz * r * 0.6 + ux * lado * r * 0.85))
                m.por(*p, 'coal_block')
                m.por(round(hx - ux * r - uz * lado * r), round(y + 1), round(hz - uz * r + ux * lado * r), 'bone_block[axis=y]')
        for k in range(cauda):
            x, z = round(cx - ux * (comp * 0.8 + k) + uz * 0.03 * k * k), round(cz - uz * (comp * 0.8 + k) - ux * 0.03 * k * k)
            y = altura(x, z) + 1
            m.por(x, y, z, deitado('x' if abs(ux) > abs(uz) else 'z'))
            if k == cauda - 1:                           # a clava
                bola(m, x - ux * 1.5, y + 0.3, z - uz * 1.5, 1.9, 1.4, 1.9, COURACA)

    casco(43, 39, 11, 7.4, 8, 62, enterra=1, quebra=0.42, cauda=9)
    casco(18, 43, 7, 4.6, 5, 110, enterra=1, quebra=0.35, cauda=5)
    casco(17, 21, 6, 4.4, 5, 20, enterra=1, quebra=0.3, cauda=4)
    casco(44, 16, 6.5, 4.6, 5, 150, enterra=2, quebra=0.5)
    casco(31, 52, 5, 3.6, 4, 185, enterra=1, cabeca=False)
    m.bau_em(43, altura(43, 39) + 1, 39, 'north', 'ucdm:chests/anker_valley')
    m.bau_em(18, altura(18, 43) + 1, 43, 'north', 'ucdm:chests/anker_valley')
    m.bau_em(17, altura(17, 21) + 1, 21, 'east', 'ucdm:chests/anker_valley')
    m.bau_em(31, altura(31, 52) + 1, 52, 'north', 'ucdm:chests/anker_valley')
    # placas soltas e a palha que a manada come
    for x, z in ((27, 18), (36, 24), (24, 33), (30, 41), (38, 28), (26, 26), (34, 13), (25, 9), (37, 7)):
        y = topo(m, x, z)
        if m.ar(x, y, z):
            m.por(x, y, z, (COURACA, deitado('x'), deitado('z'))[(x + z) % 3])
    mato(m, 236, 0.2, plantas=((0.85, 'short_grass'), (1, 'fern')))
    donos = ((31, 30, 200, False), (26, 37, 320, False), (26, 30, 90, True))
    limpar(m, donos, 3)
    for x, z, rumo, filhote in donos:
        y = topo(m, x, z)
        caberia(m, 'anker_valley', x, y, z, 1.99 if filhote else 3.98, 4.6)
        bicho(m, 'anker', x, y, z, rumo, filhote)
    return m, 'anker_valley', (1, 2), 5


# ------------------------------------------------------------------------------------------------ Ninho de Arvoris
def ninho_de_arvoris():
    """Uma clareira: uma arvore enorme tombou, e ao pe das raizes arrancadas o bando trancou um ninho de galhos e folhas."""
    g = 4
    m = Obra(43, 18, 43, g, (20, 2))
    cx, cz = 20, 19
    FOLHA, FLOR, CARVALHO = ('%s[distance=7,persistent=true,waterlogged=false]' % n for n in ('azalea_leaves', 'flowering_azalea_leaves', 'oak_leaves'))

    def longe(x, z):
        return math.hypot(x - cx, z - cz) + 0.8 * onda(x * 1.5, 0, z * 1.5, 311)

    def trilha(x, z):
        """O caminho batido, da borda ate o ninho."""
        return z < cz - 3 and abs(x - cx - 1.6 * math.sin(z * 0.32)) <= 1.3

    def altura(x, z):
        d = longe(x, z)
        if d < 3.2:
            return g - 1
        return g + round(max(0, 1.4 * onda(x * 0.9, 0, z * 0.9, 312)) * max(0, min(1, (d - 13) / 3)) * max(0, min(1, (21 - math.hypot(x - 21, z - 21)) / 5)))

    def solo(x, y, z, fundo):
        d = longe(x, z)
        if d < 3.6 and fundo == 0:
            return 'packed_mud'
        if fundo:
            return 'dirt'
        if trilha(x, z):
            return 'packed_mud' if acaso(x, y, z, 313) < 0.7 else 'coarse_dirt'
        return escolher(mancha(x, z, 314), (0.34, 'moss_block'), (0.3, 'podzol[snowy=false]'), (1, CESPEDE))

    relevo(m, elipse(21, 21, 20, 20, 315, 1.8), altura, solo, g + 9)

    # o tronco caido, oco, deitado atras do ninho; as raizes arrancadas ficam a leste
    tz, ty, r = 28, g + 3, 2.75
    for x in range(6, 32):
        for dy in range(-3, 4):
            for dz in range(-3, 4):
                d = math.hypot(dy, dz)
                if d > r or x < 8 and acaso(x, dy, dz, 316) < 0.5:
                    continue
                if d < 1.5:
                    m.por(x, ty + dy, tz + dz, AR)
                else:
                    m.por(x, ty + dy, tz + dz, 'dark_oak_log[axis=x]')
        for dz in (-1, 0, 1):                            # o fundo do oco, de musgo e madeira podre
            if m.ver(x, ty - 1, tz + dz) == AR or dz == 0:
                m.por(x, ty - 1, tz + dz, 'moss_block' if mancha(x, tz + dz, 317) < 0.5 else 'rooted_dirt')
    # uma parte da casca cedeu: por ali se entra no tronco, de frente para o ninho
    for x in range(15, 19):
        for y in range(g + 1, ty + 2):
            for z in range(tz - 3, tz - 1):
                m.por(x, y, z, AR)
        m.por(x, g + 1, tz - 2, 'moss_block')
        m.por(x, g + 1, tz - 3, 'dark_oak_slab[type=bottom,waterlogged=false]')
    # musgo por cima do tronco
    for x in range(6, 32):
        for dz in range(-2, 3):
            y = topo(m, x, tz + dz)
            if (m.ver(x, y - 1, tz + dz) or '').startswith('dark_oak_log') and mancha(x, tz + dz, 318) < 0.45:
                m.por(x, y - 1, tz + dz, 'moss_block')
                if acaso(x, 2, dz, 318) < 0.6:
                    m.por(x, y, tz + dz, 'moss_carpet')
    # os tocos dos galhos quebrados, com folhas ainda na ponta
    for x, sobe, lado in ((9, 3, 1), (12, 4, -1), (24, 2, 1)):
        for k in range(sobe):
            m.por(x, ty + 3 + k, tz + lado * (k // 2), 'dark_oak_wood[axis=y]')
        if sobe > 2:
            for dx in range(-2, 3):
                for dy in range(-1, 2):
                    for dz in range(-2, 3):
                        p = (x + dx, ty + 2 + sobe + dy, tz + lado * ((sobe - 1) // 2) + dz)
                        if math.hypot(dx, dy * 1.5, dz) <= 2.3 and m.ar(*p):
                            m.por(*p, 'dark_oak_leaves[distance=7,persistent=true,waterlogged=false]')
    # o torrao das raizes, de pe, com raizes que saem para os lados
    for dy in range(-3, 6):
        for dz in range(-5, 6):
            d = math.hypot(dy - 0.5, dz) + 0.5 * onda(dy * 3, 0, dz * 3, 319)
            for x in range(31, 34):
                if d <= 4.7 - 0.7 * (x - 31):
                    m.por(x, ty + dy, tz + dz, 'dark_oak_wood[axis=x]' if d < 1.6 else escolher(acaso(x, dy, dz, 320), (0.42, 'rooted_dirt'), (0.3, 'coarse_dirt'), (1, 'mangrove_roots[waterlogged=false]')))
    for graus in range(0, 360, 40):
        a = math.radians(graus + 12)
        antes = None
        for k in range(12, 27):                          # de face em face, para nenhum pedaco ficar solto no ar
            p = (32, round(ty + 0.5 + math.sin(a) * k / 4), round(tz + math.cos(a) * k / 4))
            for q in ((p[0], antes[1], p[2]), p) if antes else (p,):
                if m.dentro(q) and q[1] > g:
                    m.por(*q, 'dark_oak_wood[axis=%s]' % ('y' if abs(math.sin(a)) > 0.7 else 'z'))
            antes = p
    for z in range(tz - 4, tz + 5):                      # raizes finas penduradas
        for x in (30, 34):
            for y in range(g + 2, ty + 6):
                if m.ar(x, y, z) and m.ver(x, y + 1, z) in ('rooted_dirt', 'mangrove_roots[waterlogged=false]', 'dark_oak_wood[axis=z]') and acaso(x, y, z, 321) < 0.5:
                    m.por(x, y, z, 'hanging_roots[waterlogged=false]')

    # o ninho: uma tigela funda, tres voltas de galhos trancados e folhas espetadas; a frente fica aberta
    def frente(x, z):
        return z < cz - 1 and abs(x - cx) <= 1

    for volta, (raio, quantos, y) in enumerate(((3.9, 14, g), (4.7, 16, g + 1), (4.2, 12, g + 1))):
        for i in range(quantos):
            a = 2 * math.pi * (i + 0.5 * volta) / quantos
            x, z = round(cx + math.cos(a) * raio), round(cz + math.sin(a) * raio)
            if frente(x, z) or volta == 2 and i % 3 == 0:
                continue
            m.por(x, y + (1 if volta == 2 else 0), z, '%s[axis=%s]' % (('oak_log', 'stripped_dark_oak_log', 'dark_oak_log')[(i + volta) % 3], 'x' if abs(math.sin(a)) > 0.7 else 'z'))
    for i in range(22):
        a = 2 * math.pi * i / 22
        x, z = round(cx + math.cos(a) * 5.4), round(cz + math.sin(a) * 5.4)
        if frente(x, z) or trilha(x, z):
            continue
        for y in range(g + 1, g + 2 + (i % 3 == 0)):
            if m.ar(x, y, z):
                m.por(x, y, z, (FOLHA, CARVALHO, FOLHA, FLOR)[i % 4])
    for x in range(cx - 3, cx + 4):
        for z in range(cz - 3, cz + 4):
            if m.ver(x, g - 1, z) == 'packed_mud' and m.ar(x, g, z):
                m.por(x, g - 1, z, 'moss_block' if math.hypot(x - cx, z - cz) < 1.9 else 'packed_mud')
                if math.hypot(x - cx, z - cz) >= 1.9 and acaso(x, 0, z, 322) < 0.6:
                    m.por(x, g, z, 'moss_carpet')
    for dx, dz in ((-1, 1), (1, 1), (0, 0)):
        m.por(cx + dx, g, cz + dz, ovo('arvoris'))

    # os baus: um no fundo do tronco oco, outro no toco velho do lado
    m.bau_em(27, ty, tz, 'west', 'ucdm:chests/arvoris_nest')
    sx, sz = 7, 15
    for x in range(sx - 2, sx + 3):
        for z in range(sz - 2, sz + 3):
            d = math.hypot(x - sx, z - sz)
            if d <= 2.4:
                for y in range(g + 1, g + 3 + (acaso(x, 0, z, 323) < 0.5)):
                    m.por(x, y, z, AR if d < 1.2 or x > sx and z == sz else 'dark_oak_log[axis=y]')
                m.por(x, g, z, 'moss_block' if d < 1.2 else 'dirt')
    m.bau_em(sx, g + 1, sz, 'east', 'ucdm:chests/arvoris_nest')

    # as moitas em volta da clareira, com lugar entre elas para quem espreita
    def moita(x0, z0, raio, folha):
        y0 = altura(x0, z0) + 1
        for dx in range(-3, 4):
            for dy in range(0, 4):
                for dz in range(-3, 4):
                    if math.hypot(dx, dy * 1.25, dz) <= raio + 0.35 * onda(dx * 4 + x0, dy * 3, dz * 4 + z0, 324):
                        p = (x0 + dx, y0 + dy, z0 + dz)
                        if m.dentro(p) and m.ar(*p) and not trilha(p[0], p[2]):
                            m.por(*p, FLOR if folha == FOLHA and acaso(*p, 325) < 0.22 else folha)

    for x, z, raio, folha in ((9, 8, 2.1, FOLHA), (13, 5, 1.6, CARVALHO), (29, 6, 2.0, CARVALHO), (34, 9, 2.4, FOLHA), (37, 16, 1.8, CARVALHO), (33, 19, 1.5, FOLHA), (4, 21, 1.8, CARVALHO), (10, 22, 1.4, FOLHA),
                              (13, 36, 2.2, FOLHA), (21, 35, 1.7, CARVALHO), (27, 37, 2.0, FOLHA), (36, 34, 2.1, CARVALHO), (6, 32, 1.7, FOLHA)):
        moita(x, z, raio, folha)
    # duas pedras com musgo
    for x0, z0, raio in ((31, 13, 1.7), (15, 33, 1.4)):
        for dx in range(-2, 3):
            for dy in range(-1, 2):
                for dz in range(-2, 3):
                    if math.hypot(dx, dy * 1.3, dz) <= raio:
                        m.por(x0 + dx, altura(x0, z0) + 1 + dy, z0 + dz, 'mossy_cobblestone' if acaso(dx, dy, dz, 326) < 0.7 else 'moss_block')
    # os restos da caca
    costelas(m, 27, 12, 1, 0, 3, 2.3, g + 1, abre=70)
    m.por(25, g + 1, 12, 'skeleton_skull[powered=false,rotation=4]')
    for x, z, eixo in ((14, 15, 'x'), (24, 9, 'z')):
        m.solto(x, z, deitado(eixo))
    # cogumelos junto do tronco
    for x, z in ((12, 25), (13, 24), (21, 25), (23, 32), (10, 32), (28, 24)):
        m.solto(x, z, 'brown_mushroom' if x % 2 else 'red_mushroom', altura(x, z) + 1)

    donos = ((12, 11, 330, False), (28, 9, 40, False), (30, 22, 90, False), (22, 17, 160, True))
    # A clareira continua aberta: as arvores do bioma nao nascem em cima de tapete de musgo, flor ou barro
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            y = topo(m, x, z)
            if longe(x, z) < 14.5 and m.ver(x, y - 1, z) in (CESPEDE, 'podzol[snowy=false]', 'moss_block', 'coarse_dirt', 'dirt') and m.ar(x, y, z) and y <= g + 3:
                v = acaso(x, 3, z, 327)
                if m.ver(x, y - 1, z) == CESPEDE:
                    m.por(x, y, z, escolher(v, (0.3, 'moss_carpet'), (0.2, 'dandelion'), (0.16, 'oxeye_daisy'), (0.2, 'azalea') if longe(x, z) > 9 else (0.2, 'moss_carpet'), (1, 'lily_of_the_valley')))
                else:
                    m.por(x, y, z, 'moss_carpet')
    mato(m, 328, 0.6, lambda x, z: longe(x, z) >= 14.5, ((0.4, 'short_grass'), (0.36, 'fern'), (1, 'large_fern')))
    # quem guarda: tres adultos virados moita e um filhote no ninho, todos do mesmo bando
    bando = (INTS, [0x41525630, 0x4E494E48, -0x5EED0001, 0x0093])
    for x0, z0, *_ in donos:
        y = altura(x0, z0) + 1
        for x in range(x0 - 1, x0 + 2):
            for z in range(z0 - 1, z0 + 2):
                for k in range(3):
                    if (x0, z0) != (22, 17) and m.ver(x, y + k, z) not in (None, AR):
                        m.por(x, y + k, z, 'moss_carpet' if k == 0 and m.ver(x, y - 1, z) != 'packed_mud' else AR)
    for x, z, rumo, filhote in donos:
        y = g if filhote else altura(x, z) + 1
        caberia(m, 'arvoris_nest', x, y, z, 0.4 if filhote else 0.8, 0.8 if filhote else 1.5)
        bicho(m, 'arvoris', x, y, z, rumo, filhote, mais={'Pack': bando} if filhote else {'Pack': bando, 'Hiding': (INT, 2400)})
    return m, 'arvoris_nest', (1, 2), 3


def limpar(m, donos, raio):
    """Onde os donos ficam nao ha mato nem entulho."""
    for x0, z0, *_ in donos:
        chao = m.g
        for x in range(x0 - raio, x0 + raio + 1):
            for z in range(z0 - raio, z0 + raio + 1):
                for y in range(m.tam[1]):
                    if (m.ver(x, y, z) or '').split('[')[0] in ('short_grass', 'fern', 'large_fern'):
                        m.por(x, y, z, AR)


# ---------------------------------------------------------------------------------- Bosque de Samambaias Gigantes
def bosque():
    g = 4
    m = Obra(63, 24, 63, g, (31, 2))
    c = 31

    def altura(x, z):
        d = math.hypot(x - c, z - c)
        return g + round(max(0, 1.5 * onda(x * 0.8, 0, z * 0.8, 251)) * max(0, min(1, (d - 11) / 5)) * max(0, min(1, (29 - d) / 5)))

    def solo(x, y, z, fundo):
        if fundo:
            return 'dirt'
        v, d = acaso(x, y, z, 252), math.hypot(x - c, z - c)
        return escolher(mancha(x, z, 253), (0.06, 'coarse_dirt'), (0.24, 'podzol[snowy=false]'), (0.3, 'moss_block'), (1, CESPEDE))

    relevo(m, elipse(c, c, 30, 30, 254, 2.2), altura, solo, g + 6)
    folha, broto = 'azalea_leaves[distance=7,persistent=true,waterlogged=false]', 'moss_block'

    def samambaia(x0, z0, alt, raio, quantas, gira=0.0):
        """Um tronco curto e, do topo, frondes que sobem, abrem e caem, com os foliolos em pente dos dois lados."""
        y0 = altura(x0, z0) + 1
        for k in range(alt):
            r = 1.75 - 0.75 * k / alt
            for dx in range(-2, 3):
                for dz in range(-2, 3):
                    if math.hypot(dx, dz) <= r:
                        m.por(x0 + dx, y0 + k, z0 + dz, 'mangrove_roots[waterlogged=false]' if (dx or dz) and (k + dx + dz) % 3 == 0 else 'jungle_wood[axis=y]')
        y1 = y0 + alt
        for i in range(quantas):
            a = 2 * math.pi * i / quantas + gira
            ux, uz = math.cos(a), math.sin(a)
            comp = raio * (1 if i % 2 else 0.84)
            passos = int(comp * 2)
            for k in range(passos + 1):
                t = k / passos
                r = comp * t
                y = y1 + alt * 0.75 * math.sin(math.pi * min(1, t * 1.1) * 0.62) - (alt + 3) * max(0, t - 0.5) ** 1.5 * 2.4
                largura = 2.3 * math.sin(math.pi * (0.1 + 0.88 * t)) if t > 0.2 else 0
                p = (round(x0 + ux * r), round(y), round(z0 + uz * r))
                if round(r) % 2 == 0:
                    for lado in (-1, 1):
                        for w in range(1, round(largura) + 1):
                            q = (round(x0 + ux * (r + w * 0.45) - uz * lado * w), round(y - 0.22 * w), round(z0 + uz * (r + w * 0.45) + ux * lado * w))
                            if m.dentro(q) and (m.ar(*q) or m.ver(*q) is None):
                                m.por(*q, folha)
                if m.dentro(p) and (m.ver(*p) in (None, AR, folha)):
                    m.por(*p, broto if t < 0.72 else folha)

    def espiral(x0, z0, alt, r, rumo):
        """O broto ainda enrolado."""
        y0 = altura(x0, z0) + 1
        a = math.radians(rumo)
        for k in range(alt):
            m.por(x0, y0 + k, z0, broto)
        for k in range(0, 60):
            b = k / 60 * 3.3 * math.pi
            rr = r * (1 - 0.8 * k / 60)
            h, w = math.sin(b) * rr, r - math.cos(b) * rr
            m.por(round(x0 + math.cos(a) * w), round(y0 + alt - 1 + h), round(z0 + math.sin(a) * w), broto)

    plantas = ((31, 51, 7, 12, 7, 0.1), (13, 45, 5, 10, 6, 0.2), (49, 43, 6, 11, 7, 0.0), (10, 27, 4, 9, 6, 0.4), (53, 25, 5, 9, 6, 0.15), (15, 12, 6, 10, 6, 0.3), (47, 11, 5, 10, 6, 0.05))
    for p in plantas:
        samambaia(*p)
    for x, z, alt, r, rumo in ((23, 20, 4, 2.2, 200), (41, 22, 5, 2.6, 330), (20, 34, 3, 1.8, 90), (43, 34, 4, 2.0, 250), (24, 47, 5, 2.4, 20), (38, 47, 3, 1.8, 180), (33, 9, 3, 1.8, 0)):
        espiral(x, z, alt, r, rumo)
    # o tronco oco, com um bau; os outros dois ao pe das samambaias maiores
    for z in range(12, 23):
        for dx in range(-2, 3):
            for dy in range(-1, 4):
                d = math.hypot(dx, dy - 1)
                if d < 2.5:
                    m.por(28 + dx - 3, g + 1 + dy, z, AR if d < 1.5 and dy > 0 else 'jungle_log[axis=z]')
    m.bau_em(25, g + 2, 20, 'north', 'ucdm:chests/stegas_grove')
    for x, z, lado in ((31, 48, 'north'), (13, 42, 'north'), (46, 43, 'west')):
        y = altura(x, z) + 1
        assert m.ar(x, y, z) and m.ar(x, y + 1, z), ('stegas_grove', 'bau sem lugar', x, z, m.ver(x, y, z))
        m.bau_em(x, y, z, lado, 'ucdm:chests/stegas_grove')
    # pegadas de tres dedos que levam a clareira
    for k, (x, z) in enumerate(((29, 5), (33, 9), (29, 13), (34, 17), (30, 21))):
        y = altura(x, z)
        for dx, dz in ((0, 0), (1, 0), (-1, 0), (0, -1), (0, 1), (-1, 2), (1, 2), (0, 2)):
            if m.cheio(x + dx, y, z + dz) and m.ar(x + dx, y + 1, z + dz):
                m.por(x + dx, y, z + dz, 'packed_mud')
    # as folhas que a manada derrubou
    for x, z in ((27, 36), (37, 27), (35, 40)):
        m.solto(x, z, 'hay_block[axis=x]' if x % 2 else 'azalea_leaves[distance=7,persistent=true,waterlogged=false]')
    mato(m, 255, 0.55, lambda x, z: math.hypot(x - c, z - c) > 9 and not (z < 24 and 27 < x < 37), ((0.3, 'short_grass'), (0.34, 'fern'), (1, 'large_fern')))
    donos = ((31, 30, 180, False), (24, 28, 60, False), (36, 34, 270, True))
    limpar(m, donos, 3)
    for x, z, rumo, filhote in donos:
        y = topo(m, x, z)
        caberia(m, 'stegas_grove', x, y, z, 1.89 if filhote else 3.78, 4.4)
        bicho(m, 'stegas', x, y, z, rumo, filhote)
    return m, 'stegas_grove', (1, 2), 4


# --------------------------------------------------------------------------------------------- Campo de Crateras
def crateras():
    g = 13
    m = Obra(63, 30, 63, g, (31, 2))
    grande = (31, 34, 15.5, 8)
    buracos = (grande, (13, 16, 6, 4), (48, 14, 6.5, 4), (49, 51, 4.6, 4), (13, 51, 4.6, 4))

    def perto(x, z):
        """A cratera que manda na coluna e a distancia dela em raios."""
        return min(((math.hypot(x - cx, z - cz) + 0.5 * onda(x * 2, 0, z * 2, 270 + i)) / r, i) for i, (cx, cz, r, _) in enumerate(buracos))

    def altura(x, z):
        h = 0.7 * onda(x * 0.7, 0, z * 0.7, 271)
        t, i = perto(x, z)
        _, _, r, fundo = buracos[i]
        if t < 1:
            return round(g + 1.5 - (fundo + 1.5) * min(1, (1 - t * t) * 1.18))
        borda = (2.6 if i == 0 else 1.6) * max(0, 1 - (t - 1) * r / 4.5)
        return round(g + max(h, 0) * min(1, (t - 1) * r / 6) + borda)

    def solo(x, y, z, fundo):
        t, i = perto(x, z)
        v = acaso(x, y, z, 272)
        # raios do que voou na batida, riscando a areia em volta
        cx, cz, r, _ = buracos[i]
        a = math.atan2(z - cz, x - cx)
        raio = math.sin(a * (11 if i == 0 else 7) + i) > 0.72 and t < 1.75
        if i == 0 and t < 0.36:
            return DERRETIDO if fundo < 2 else 'obsidian' if fundo == 2 else 'sandstone'
        if t < 0.62:
            if fundo == 0:
                veio = abs(math.sin(a * 5 + t * 9)) < 0.3
                return ('yellow' if veio else 'orange' if t < 0.5 or v < 0.4 else 'red') + '_stained_glass'
            return ('magma_block' if v < 0.45 or i else DERRETIDO) if fundo == 1 else 'sandstone'
        if t < 0.86:
            return escolher(v, (0.4, 'brown_stained_glass'), (0.3, 'black_stained_glass'), (0.15, 'obsidian'), (1, 'black_terracotta')) if fundo == 0 else 'black_terracotta' if fundo == 1 else 'sandstone'
        if t < 1.12:
            return escolher(v, (0.4, 'terracotta'), (0.35, 'brown_terracotta'), (1, 'smooth_sandstone')) if fundo < 2 else 'sandstone'
        if fundo == 0 and raio:
            return escolher(v, (0.4, 'brown_terracotta'), (0.35, 'terracotta'), (1, 'smooth_sandstone'))
        return 'sand' if fundo == 0 else 'sandstone'

    relevo(m, elipse(31, 31, 30, 30, 273, 2.2), altura, solo, 29, 5)
    # respingos que esfriaram no ar, curvados para fora da batida
    cores = ('yellow_stained_glass', 'orange_stained_glass', 'red_stained_glass', 'brown_stained_glass')
    for n, graus in enumerate((12, 38, 66, 97, 128, 155, 186, 212, 238, 302, 334)):
        a = math.radians(graus)
        x, z = round(grande[0] + math.cos(a) * 15.6), round(grande[1] + math.sin(a) * 15.6)
        comp = (9, 5, 7, 11, 6, 9, 5, 8, 6, 6, 8)[n]
        prisma(m, x, altura(x, z), z, graus, 0.55, comp, 1.5 if comp > 7 else 1.1, lambda t: cores[min(3, int(t * 4))], ponta=0.8)
    for i, (cx, cz, r, _) in enumerate(buracos[1:]):
        for n in range(4):
            graus = 90 * n + 40 * i + 20
            a = math.radians(graus)
            x, z = round(cx + math.cos(a) * r), round(cz + math.sin(a) * r)
            prisma(m, x, altura(x, z), z, graus, 0.5, 3 + (n + i) % 3, 0.9, lambda t: cores[min(3, int(t * 4))], ponta=0.8)
    # o que caiu do ceu no fundo de cada cratera menor, com um bau encostado
    for i, (cx, cz, r, _) in enumerate(buracos[1:]):
        y = altura(cx, cz)
        bola(m, cx, y + 1, cz, 1.8, 1.7, 1.8, lambda x, yy, z, d: 'magma_block' if (x + yy + z) % 3 == 0 else 'obsidian')
        lado, dx, dz = (('south', 0, 3), ('west', -3, 0), ('north', 0, -3), ('east', 3, 0))[i]
        m.bau_em(cx + dx, topo(m, cx + dx, cz + dz), cz + dz, lado, 'ucdm:chests/shogalla_craters')
    donos = ((31, 34, 180),)
    y = topo(m, 31, 34)
    caberia(m, 'shogalla_craters', 31, y, 34, 5.7, 12.7)
    bicho(m, 'shogalla', 31, y, 34, 180, dormindo=True)
    for x, z in ((26, 6), (37, 9), (21, 9), (57, 32), (5, 31)):
        y = topo(m, x, z)
        if m.ver(x, y - 1, z) == 'sand' and m.ar(x, y, z):
            m.por(x, y, z, 'dead_bush')
    return m, 'shogalla_craters', (1, 2), 5


# ----------------------------------------------------------------------------------------------- Piscina dos Ossos
def piscina():
    g, F = 13, 3                                         # F: a camada do fundo
    m = Obra(61, 30, 57, g, (30, 2))
    cx, cz = 30, 32

    def longe(x, z):
        return math.hypot((x - cx) / 21, (z - cz) / 17.5) + 0.045 * onda(x * 1.8, 0, z * 1.8, 291)

    def altura(x, z):
        d = longe(x, z)
        if d < 1:
            return round(max(F, g - 1 - (g - 1 - F) * min(1, (1 - d) * 2.3)))
        return g

    def solo(x, y, z, fundo):
        d, v = longe(x, z), acaso(x, y, z, 292)
        if d < 1:
            if fundo:
                return 'clay' if fundo == 1 and v < 0.3 else 'mossy_cobblestone' if v < 0.4 else 'cobblestone'
            return escolher(mancha(x, z, 296), (0.12, 'mossy_cobblestone'), (0.6, 'sand'), (0.14, 'clay'), (1, 'smooth_sandstone'))
        if fundo:
            return 'sandstone' if d < 1.24 else 'dirt'
        if d < 1.2:
            return escolher(mancha(x, z, 293), (0.66, 'sand'), (0.2, 'smooth_sandstone'), (1, 'mossy_cobblestone'))
        return escolher(mancha(x, z, 294) + max(0, d - 1.3) * 0.8, (0.34, 'sand'), (0.08, 'coarse_dirt'), (1, CESPEDE))

    dentro = elipse(30, 28, 29.5, 27.5, 295, 2.0)
    relevo(m, lambda x, z: dentro(x, z) or longe(x, z) < 1.12, altura, solo, g + 11, 5)
    # a beira tem o solo grosso ate o fundo, para a agua nao vazar em caverna nenhuma
    for x, y, z in cada(m):
        d = longe(x, z)
        if d < 1.12 and not m.cheio(x, y, z) and y <= (g if d >= 1 else altura(x, z)):
            m.por(x, y, z, 'mossy_cobblestone' if acaso(x, y, z, 296) < 0.4 else 'cobblestone')
        elif y <= g and d < 1 and m.ar(x, y, z):
            m.por(x, y, z, AGUA)

    def molhado(estado, x, y, z):
        m.por(x, y, z, estado)

    # o esqueleto de um tubarao gigante, deitado de costas no fundo: as costelas do meio furam a agua
    def eixo(x):
        return cz + round(2.2 * math.sin((x - 12) * 0.13))

    for x in range(15, 50):
        subida = max(0, (x - 42) * 0.9)
        y = max(F + 1, topo_do_fundo(m, x, eixo(x)), round(F + 1 + subida))
        molhado(deitado('x'), x, y, eixo(x))
        if x % 2:
            molhado(deitado('y'), x, y + 1, eixo(x))
    for n, x in enumerate(range(20, 43, 3)):
        r = (6.0, 7.4, 8.4, 8.8, 8.4, 7.2, 5.6, 4.0)[n]
        for lado in (-1, 1):
            for graus in range(4, 128, 4):
                a = math.radians(graus)
                p = (x, F + 1 + round(r * (1 - math.cos(a)) * (0.95 if n % 7 else 0.8)), eixo(x) + lado * round(r * math.sin(a) * 0.92))
                if m.dentro(p) and (not m.cheio(*p) or m.ver(*p) == AGUA):
                    molhado(deitado('y' if 40 < graus < 125 else 'z'), *p)
    # o cranio, com as orbitas e a boca aberta para oeste
    hz = eixo(14)
    bola(m, 13.5, F + 3.2, hz, 4.4, 2.9, 3.6, lambda x, y, z, d: None if m.ver(x, y, z) is None else AGUA if d < 0.4 or x < 12 and abs(z - hz) <= 1 and y in (F + 2, F + 3) else 'bone_block[axis=y]')
    for lado in (-1, 1):
        for x in (14, 15):
            m.por(x, F + 4, hz + 3 * lado, AGUA)
    # a mandibula na margem norte: o arco por onde se chega
    for graus in range(-8, 189, 3):
        a = math.radians(graus)
        for grosso in (0, 0.9):
            x, y = round(30 + math.cos(a) * (6.4 + grosso)), round(g + 1 + math.sin(a) * (7.4 + grosso))
            for z in (7, 8):
                m.por(x, y, z, 'bone_block[axis=y]')
    for graus in range(12, 169, 3):                      # a gengiva, e os dentes dela para dentro
        a = math.radians(graus)
        x, y = round(30 + math.cos(a) * 5.4), round(g + 1 + math.sin(a) * 6.4)
        if y > g + 2 and m.ver(x, y, 7) in (None, AR):
            m.por(x, y, 7, 'smooth_quartz')
    for x, y in ((30, g + 6), (28, g + 6), (32, g + 6), (26, g + 5), (34, g + 5)):
        m.por(x, y, 7, 'smooth_quartz')
    m.caixa((29, 31), (g + 1, g + 4), (6, 9), AR)
    # pedras na margem
    for x, z, r in ((8, 21, 2.2), (53, 24, 2.6), (51, 42, 2.0), (10, 44, 2.4), (22, 12, 1.6), (41, 11, 1.8), (55, 34, 1.5)):
        bola(m, x, g + 0.6, z, r, r * 0.8, r, lambda a, b, c, d: 'mossy_cobblestone' if acaso(a, b, c, 297) < 0.5 else 'cobblestone')
    # plantas do fundo
    for x in range(m.tam[0]):
        for z in range(m.tam[2]):
            y = topo_do_fundo(m, x, z)
            if longe(x, z) >= 1 or m.ver(x, y, z) != AGUA or m.ver(x, y - 1, z) not in ('sand', 'clay', 'mossy_cobblestone', 'smooth_sandstone'):
                continue
            v = acaso(x, 0, z, 298) - 0.12 * onda(x, 0, z, 299)
            livre = 0
            while m.ver(x, y + livre, z) == AGUA:
                livre += 1
            if v < 0.2:
                m.por(x, y, z, 'seagrass')
            elif v < 0.25 and livre > 4:
                alto = min(livre - 1, 3 + int(acaso(x, 1, z, 298) * 6))
                for k in range(alto):
                    m.por(x, y + k, z, 'kelp_plant' if k < alto - 1 else 'kelp[age=25]')
            elif v < 0.275:
                m.por(x, y, z, 'sea_pickle[pickles=1,waterlogged=true]')
    baus = []
    for x, z, lado in ((13, hz, 'west'), (32, eixo(32) + 2, 'north'), (44, eixo(44) - 4, 'west')):
        y = next(y for y in range(F, g) if (m.ver(x, y, z) or '').split('[')[0] in ('water', 'seagrass', 'kelp', 'kelp_plant', 'sea_pickle') and m.cheio(x, y - 1, z) and m.ver(x, y - 1, z) != AGUA)
        for k in range(1, g):                            # nada de alga presa em cima do bau
            if (m.ver(x, y + k, z) or '').split('[')[0] in ('kelp', 'kelp_plant'):
                m.por(x, y + k, z, AGUA)
        m.bau_em(x, y, z, lado, 'ucdm:chests/terrashark_pool')
        m.b[x, y, z] = m.b[x, y, z].replace('waterlogged=false', 'waterlogged=true')
        baus.append((x, y, z))
    m.bau_em(37, g + 1, 9, 'south', 'ucdm:chests/terrashark_pool')
    for x, z in ((23, 25), (38, 40), (37, 24)):
        y = topo_do_fundo(m, x, z)
        for k in range(y, g):
            if (m.ver(x, k, z) or '').split('[')[0] in ('kelp', 'kelp_plant', 'seagrass'):
                m.por(x, k, z, AGUA)
        m.gerador(x, y + 1, z, 'ucdm:terrashark', corrente=False, quantos=1, limite=3, espera=(300, 900), de_dia=True)
        m.por(x, y, z, 'mossy_cobblestone')
    mato(m, 300, 0.2, lambda x, z: longe(x, z) > 1.2 and abs(x - 30) > 4)
    return m, 'terrashark_pool', (3, 3), 3


def topo_do_fundo(m, x, z):
    """A primeira altura com agua da coluna."""
    y = 0
    while y < m.g and (not m.cheio(x, y, z) or m.ver(x, y, z).split('[')[0] not in ('water', 'seagrass', 'kelp', 'kelp_plant', 'sea_pickle')):
        y += 1
    return y


def conferir_piscina(m, nome):
    """Os baus do fundo se alcancam nadando, o tubarao cabe perto de cada gerador e a agua nao encosta em nada que o molde nao define."""
    agua = {p for p, e in m.b.items() if e.split('[')[0] in ('water', 'seagrass', 'kelp', 'kelp_plant', 'sea_pickle')}
    vizinhos = ((1, 0, 0), (-1, 0, 0), (0, 0, 1), (0, 0, -1), (0, -1, 0))
    for p in agua:
        for d in vizinhos:
            q = tuple(a + b for a, b in zip(p, d))
            assert m.ver(*q) not in (None, AR), (nome, 'a agua vaza', p, q)
    visto = {next(p for p in agua if p[1] == m.g)}
    fila = deque(visto)
    while fila:
        p = fila.popleft()
        for d in vizinhos + ((0, 1, 0),):
            q = tuple(a + b for a, b in zip(p, d))
            if q in agua and q not in visto:
                visto.add(q)
                fila.append(q)
    for p, e in m.b.items():
        if e.startswith('chest') and p[1] <= m.g:
            assert any(tuple(a + b for a, b in zip(p, d)) in visto for d in vizinhos + ((0, 1, 0),)), (nome, 'bau preso', p)
        if e == 'spawner':
            cabe = sum(all((x + i, y + j, z + k) in agua for i in range(3) for j in range(3) for k in range(3))
                       for x in range(p[0] - 5, p[0] + 4) for z in range(p[2] - 5, p[2] + 4) for y in (p[1] - 1, p[1], p[1] + 1))
            assert cabe >= 25, (nome, 'gerador apertado', p, cabe)
    print(nome, m.tam, 'blocos', len(m.b), 'agua', len(agua), 'baus', sum(e.startswith('chest') for e in m.b.values()))


OBRAS = (ninho_de_raptor, ninho_de_sauronyx, ninho_de_rusted, ninho_de_arvoris, vale, bosque, crateras, piscina)


def main():
    pedidas = sys.argv[1:]                               # so estas, pelo nome da funcao; nenhuma: todas
    for obra in OBRAS:
        if pedidas and obra.__name__ not in pedidas:
            continue
        m, nome, corpo, degrau = obra()
        if obra is piscina:
            conferir_piscina(m, nome)
        else:
            conferir(m, nome, corpo)
        m.gravar(nome)
        escrever(nome, {'type': 'ucdm:surface_site', 'biomes': '#ucdm:has_structure/' + nome, 'step': 'surface_structures', 'terrain_adaptation': 'none', 'spawn_overrides': {},
                        'template': 'ucdm:' + nome, 'size': list(m.tam), 'entrance': [m.entrada[0], 0, m.entrada[1]], 'ground_layer': m.g, 'max_step': degrau})


if __name__ == '__main__':
    main()
