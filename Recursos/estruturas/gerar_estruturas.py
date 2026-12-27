"""Estruturas do UCDM, refeitas em escala maior a partir das dungeons da UCDM Legacy (0.1.8c), guardadas em legado/.

- legado/chupacabra_den.nbt (20x9x25)  -> chupacabra_den.nbt (Toca de Chupacabra): camara em cupula meio enterrada, com
  tunel de entrada em rampa. So o alto da cupula e a boca aparecem.
- legado/lurker_burrow.nbt  (28x10x35) -> lurker_nest.nbt (Ninho de Lurkers): so a camara; os tuneis ate as cavernas sao
  abertos pelo codigo (LurkerNestStructure), que procura as cavernas do mundo.

As dungeons antigas dao os materiais (e a mistura deles), os geradores em correntes, os montes e as teias. A forma e
calculada aqui, sem sorteio: rodar de novo da o mesmo arquivo. O que fica fora da casca nao entra no molde.

Rode da raiz do projeto: python Recursos/estruturas/gerar_estruturas.py
"""
import gzip
import io
import math
import os
import struct
import zlib
from collections import deque

AQUI = os.path.dirname(os.path.abspath(__file__))
SAIDA = os.path.join(AQUI, '..', '..', 'src', 'main', 'resources', 'data', 'ucdm', 'structure')

# --- NBT com os tipos preservados: cada valor e (tipo, valor); listas sao (9, (tipo_dos_itens, [valores])) ---
END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)
_FMT = {BYTE: '>b', SHORT: '>h', INT: '>i', LONG: '>q', FLOAT: '>f', DOUBLE: '>d'}


def gravar(caminho, raiz):
    out = io.BytesIO()

    def texto(s):
        b = s.encode('utf-8')
        out.write(struct.pack('>H', len(b)) + b)

    def valor(t, v):
        if t in _FMT:
            out.write(struct.pack(_FMT[t], v))
        elif t == BYTES:
            out.write(struct.pack('>i', len(v)) + v)
        elif t == STRING:
            texto(v)
        elif t == LIST:
            et, itens = v
            out.write(bytes([et if itens else END]) + struct.pack('>i', len(itens)))
            for i in itens:
                valor(et, i)
        elif t == COMPOUND:
            for k, (tt, vv) in v.items():
                out.write(bytes([tt]))
                texto(k)
                valor(tt, vv)
            out.write(bytes([END]))
        elif t in (INTS, LONGS):
            out.write(struct.pack('>i', len(v)) + struct.pack('>%d%s' % (len(v), 'i' if t == INTS else 'q'), *v))

    out.write(bytes([COMPOUND]))
    texto('')
    valor(COMPOUND, raiz)
    # mtime fixo: o arquivo sai igual a cada execucao (builds reproduziveis)
    with open(caminho, 'wb') as f, gzip.GzipFile(fileobj=f, mode='wb', mtime=0, filename='') as g:
        g.write(out.getvalue())


# --- grade de blocos ---
AR = 'air'


def acaso(x, y, z, sal=0):
    """Numero fixo entre 0 e 1 para cada posicao."""
    return zlib.crc32(struct.pack('>iiii', x, y, z, sal)) / 0xFFFFFFFF


def onda(x, y, z, sal=0):
    """Variacao suave entre -1 e 1 (paredes tortas, manchas de musgo)."""
    s = sal * 1.7
    return (math.sin(x * 0.31 + s) + math.sin(z * 0.27 + 2 * s + y * 0.2) + math.sin((x + z) * 0.17 + y * 0.35 - s)) / 3


class Molde:
    def __init__(self, x, y, z):
        self.tam = (x, y, z)
        self.b = {}      # posicao -> estado ("nome" ou "nome[prop=valor,...]")
        self.nbt = {}
        self.entidades = []      # (x, y, z, nbt)

    def dentro(self, p):
        return all(0 <= p[i] < self.tam[i] for i in range(3))

    def por(self, x, y, z, estado, nbt=None):
        if self.dentro((x, y, z)):
            self.b[x, y, z] = estado
            self.nbt.pop((x, y, z), None)
            if nbt:
                self.nbt[x, y, z] = nbt

    def ver(self, x, y, z):
        return self.b.get((x, y, z))

    def ar(self, x, y, z):
        return self.b.get((x, y, z)) == AR

    def chao(self, x, z):
        """Primeira altura livre (ar com bloco cheio embaixo) da coluna, de baixo para cima."""
        for y in range(1, self.tam[1]):
            if self.ar(x, y, z) and self.ver(x, y - 1, z) not in (None, AR):
                return y
        return None

    def gerador(self, x, y, z, mob, corrente=True, quantos=4, limite=6, espera=(200, 800), de_dia=False, luz=7):
        """de_dia: funciona tambem a ceu aberto e com sol; so a luz de blocos (tochas) acima de `luz` impede."""
        dados = {'entity': (COMPOUND, {'id': (STRING, mob)})}
        if de_dia:
            faixa = lambda a, b: (COMPOUND, {'min_inclusive': (INT, a), 'max_inclusive': (INT, b)})
            dados['custom_spawn_rules'] = (COMPOUND, {'block_light_limit': faixa(0, luz), 'sky_light_limit': faixa(0, 15)})
        self.por(x, y, z, 'spawner', {
            'id': (STRING, 'minecraft:mob_spawner'), 'Delay': (SHORT, 20), 'MinSpawnDelay': (SHORT, espera[0]), 'MaxSpawnDelay': (SHORT, espera[1]),
            'SpawnCount': (SHORT, quantos), 'MaxNearbyEntities': (SHORT, limite), 'RequiredPlayerRange': (SHORT, 16), 'SpawnRange': (SHORT, 4),
            'SpawnData': (COMPOUND, dados), 'SpawnPotentials': (LIST, (COMPOUND, []))})
        if corrente:
            y += 1
            while self.ar(x, y, z):
                self.por(x, y, z, 'chain[axis=y,waterlogged=false]')
                y += 1

    def bau(self, x, z, lado, saque):
        self.por(x, self.chao(x, z), z, 'chest[facing=%s,type=single,waterlogged=false]' % lado,
                 {'id': (STRING, 'minecraft:chest'), 'LootTable': (STRING, saque)})

    def gravar(self, nome):
        paleta, blocos = {}, []
        for (x, y, z) in sorted(self.b, key=lambda p: (p[1], p[2], p[0])):
            i = paleta.setdefault(self.b[x, y, z], len(paleta))
            b = {'pos': (LIST, (INT, [x, y, z])), 'state': (INT, i)}
            if (x, y, z) in self.nbt:
                b['nbt'] = (COMPOUND, self.nbt[x, y, z])
            blocos.append(b)
        estados = []
        for e in paleta:
            n, _, props = e.partition('[')
            c = {'Name': (STRING, n if ':' in n else 'minecraft:' + n)}
            if props:
                c['Properties'] = (COMPOUND, {k: (STRING, v) for k, v in (p.split('=') for p in props[:-1].split(','))})
            estados.append(c)
        gravar(os.path.join(SAIDA, nome + '.nbt'), {
            'size': (LIST, (INT, list(self.tam))), 'entities': (LIST, (COMPOUND, [
                {'pos': (LIST, (DOUBLE, [x, y, z])), 'blockPos': (LIST, (INT, [math.floor(x), math.floor(y), math.floor(z)])), 'nbt': (COMPOUND, nbt)}
                for x, y, z, nbt in self.entidades])), 'blocks': (LIST, (COMPOUND, blocos)),
            'palette': (LIST, (COMPOUND, estados)), 'DataVersion': (INT, 3955)})


def escolher(v, *opcoes):
    """v entre 0 e 1; opcoes = (peso, bloco)..., com pesos que somam 1."""
    for peso, bloco in opcoes:
        if v < peso:
            return bloco
        v -= peso
    return opcoes[-1][1]


def monte(m, cx, cz, raio, altura, bloco):
    """Um monte arredondado sobre o chao."""
    for x in range(int(cx - raio) - 1, int(cx + raio) + 2):
        for z in range(int(cz - raio) - 1, int(cz + raio) + 2):
            d = math.hypot(x - cx, z - cz) / raio
            y = m.chao(x, z)
            if d >= 1 or y is None:
                continue
            for k in range(round(altura * math.sqrt(1 - d * d))):
                if m.ar(x, y + k, z):
                    m.por(x, y + k, z, bloco(x, y + k, z))


# --- Toca de Chupacabra ---
NIVEL = 10       # altura do molde que fica no nivel do gramado (GROUND_LAYER em ChupacabraDenStructure)


def pedra_da_toca(x, y, z):
    return escolher(acaso(x, y, z), (0.46, 'cobblestone'), (0.26 + 0.12 * onda(x, y, z, 1), 'mossy_cobblestone'), (1, 'stone'))


def chao_da_toca(x, y, z):
    return escolher(acaso(x, y, z, 5), (0.42, 'dirt'), (0.28, 'coarse_dirt'), (0.15, 'gravel'), (1, 'mossy_cobblestone'))


def toca_de_chupacabra():
    m = Molde(43, 22, 58)
    X, Y, Z = m.tam
    cx, cz = 21, 38
    boca = 11    # z da boca do tunel; antes dela fica a rampa de aproximacao, a ceu aberto

    def camara(x, y, z, folga=0.0):
        w = 1.4 * onda(x, y, z)
        return ((x - cx) / (17 + w + folga)) ** 2 + ((z - cz) / (16.3 + w + folga)) ** 2 + (max(y - 1, 0) / (14 + folga)) ** 2 <= 1

    def eixo(z):
        return cx + 1.5 * math.sin((z - boca) * 0.25)

    def piso(z):
        return NIVEL if z <= boca + 1 else max(1, NIVEL - (z - boca - 1) // 2)

    def tunel(x, y, z, folga=0.0):
        if z < boca or z > cz - 6:
            return False
        dx, dy = abs(x - eixo(z)), y - piso(z)
        return -folga <= dy and dy >= 1 - 3 * folga and dx <= 3.2 + folga and (dx / (3.4 + folga)) ** 2 + (max(dy - 2, 0) / (3.6 + folga)) ** 2 <= 1

    for x in range(X):
        for y in range(Y):
            for z in range(Z):
                p = piso(z)
                if (camara(x, y, z) and y >= 1 and not (z <= boca + 21 and abs(x - eixo(z)) <= 3.6 and y <= p)) or tunel(x, y, z):
                    m.por(x, y, z, AR)
                elif camara(x, y, z, 2.2) or tunel(x, y, z, 2.0):
                    m.por(x, y, z, pedra_da_toca(x, y, z))
    # o chao de dentro e a rampa
    for x in range(X):
        for z in range(boca, Z):
            y = m.chao(x, z)
            if y:
                m.por(x, y - 1, z, chao_da_toca(x, y, z))
    # a aproximacao: degraus que descem se o terreno em frente for mais baixo e um corte que sobe se for mais alto. No
    # plano, tudo isso fica escondido no terreno
    for z in range(boca):
        d = boca - 1 - z
        for x in range(X):
            if abs(x - cx) > 3.6:
                continue
            for y in range(max(0, NIVEL - d - 4), NIVEL - d + 1):
                m.por(x, y, z, escolher(acaso(x, y, z, 7), (0.4, 'coarse_dirt'), (0.3, 'gravel'), (1, 'mossy_cobblestone')))
            for y in range(NIVEL + 1 + d, Y):
                m.por(x, y, z, AR)
    # terra e grama por cima do que fica para fora: a toca esquecida
    for x in range(X):
        for z in range(boca, Z):
            topo = max((y for y in range(Y) if m.ver(x, y, z) not in (None, AR)), default=-1)
            if topo < NIVEL - 2 or onda(x, 0, z, 3) + 0.5 * acaso(x, 0, z, 9) < -0.25:
                continue
            m.por(x, topo, z, 'grass_block[snowy=false]')
            if m.ver(x, topo - 1, z) not in (None, AR) and not m.ar(x, topo - 2, z):
                m.por(x, topo - 1, z, 'dirt')
            planta = acaso(x, topo, z, 11)
            if topo >= NIVEL + 3 and planta < 0.32:
                m.por(x, topo + 1, z, 'fern' if planta < 0.08 else 'short_grass')

    # montes de entulho, dois pilares e o recanto dos fundos (como o da dungeon antiga)
    for ex, ez, r, h in ((9, 33, 3.6, 3), (33, 36, 4.2, 4), (11, 45, 3.2, 2), (31, 46, 3.0, 2), (21, 41, 2.8, 2)):
        monte(m, ex, ez, r, h, pedra_da_toca)
    for px, pz in ((14, 38), (28, 39)):
        for y in range(1, Y):
            r = 1.5 if y < 3 or y > 10 else 1.05
            for x in range(px - 2, px + 3):
                for z in range(pz - 2, pz + 3):
                    if math.hypot(x - px, z - pz) <= r and m.ar(x, y, z):
                        m.por(x, y, z, pedra_da_toca(x, y, z))
    for x in range(14, 29):
        for y in range(1, 5):
            if abs(x - cx) > 1 and m.ar(x, y, 49) and acaso(x, y, 49, 13) > (y - 2) * 0.3:
                m.por(x, y, 49, pedra_da_toca(x, y, 49))
    for x, z in ((8, 38), (15, 32), (26, 45), (34, 41), (17, 46), (24, 34)):       # ossadas
        y = m.chao(x, z)
        m.por(x, y, z, 'bone_block[axis=x]')
        if m.chao(x + 1, z) == y:
            m.por(x + 1, y, z, 'bone_block[axis=x]')
    m.gerador(15, 5, 35, 'ucdm:chupacabra')
    m.gerador(27, 6, 35, 'ucdm:chupacabra')
    m.gerador(11, 5, 41, 'ucdm:chupacabra')
    m.gerador(31, 5, 42, 'ucdm:chupacabra')
    for x, z, lado in ((18, 51, 'north'), (24, 51, 'north'), (6, 40, 'east'), (36, 39, 'west')):
        m.bau(x, z, lado, 'ucdm:chests/chupacabra_den')
    enfeitar(m, 0.05, 0.035)
    return m


def enfeitar(m, teias, tapete):
    """Raizes sob a terra do teto, teias nos cantos altos e tapetes de musgo no chao."""
    for (x, y, z), e in sorted(m.b.items()):
        if e != AR:
            continue
        cima, baixo = m.ver(x, y + 1, z), m.ver(x, y - 1, z)
        v = acaso(x, y, z, 17)
        lados = sum(m.ver(x + dx, y, z + dz) not in (None, AR, 'cobweb') for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        if cima in ('dirt', 'coarse_dirt') and v < 0.3:
            m.por(x, y, z, 'hanging_roots[waterlogged=false]')
        elif cima not in (None, AR) and lados and v < teias * 4:
            m.por(x, y, z, 'cobweb')
        elif lados >= 2 and y > 3 and v < teias:
            m.por(x, y, z, 'cobweb')
        elif baixo in ('cobblestone', 'mossy_cobblestone', 'dirt', 'coarse_dirt', 'stone') and m.ar(x, y + 1, z) and v < tapete + 0.05 * onda(x, 0, z, 4):
            m.por(x, y, z, 'moss_carpet')


# --- Ninho de Lurkers ---
def parede_do_ninho(x, y, z):
    return escolher(acaso(x, y, z, 2), (0.29 + 0.12 * onda(x, y, z, 2), 'mossy_cobblestone'), (0.18, 'stone'), (0.18, 'cobblestone'), (0.17, 'coarse_dirt'), (1, 'dirt'))


def ninho_de_lurkers():
    m = Molde(47, 19, 59)
    X, Y, Z = m.tam
    cx, cz = 23, 29      # LurkerNestStructure usa o mesmo centro e os mesmos raios

    def camara(x, y, z, folga=0.0):
        w = 1.3 * onda(x, y, z, 6)
        return ((x - cx) / (20 + w + folga)) ** 2 + ((z - cz) / (26 + w + folga)) ** 2 + (max(y - 3, 0) / (13 + 0.8 * w + folga)) ** 2 <= 1

    for x in range(X):
        for y in range(Y):
            for z in range(Z):
                if y >= 1 and camara(x, y, z):
                    m.por(x, y, z, AR)
                elif camara(x, y, z, 1.7):
                    m.por(x, y, z, parede_do_ninho(x, y, z))
    musgo = lambda x, y, z: 'mossy_cobblestone'
    for ex, ez, r, h in ((14, 24, 5.6, 5), (32, 14, 3.6, 3), (33, 35, 4.2, 4), (15, 42, 3.4, 3), (24, 49, 3.0, 2), (20, 11, 3.0, 2), (26, 27, 2.4, 1)):
        monte(m, ex, ez, r, h, musgo)
    m.gerador(27, 7, 41, 'ucdm:grim_lurker')
    m.gerador(17, 7, 33, 'ucdm:grim_lurker')
    m.gerador(23, 7, 17, 'ucdm:jumpy_lurker')
    m.gerador(32, 6, 25, 'ucdm:jumpy_lurker')
    for x, z, lado in ((8, 19, 'east'), (37, 21, 'west'), (12, 47, 'north'), (37, 41, 'west'), (28, 9, 'south'), (20, 26, 'east')):
        m.bau(x, z, lado, 'ucdm:chests/lurker_nest')
    # teias: soltas no chao e em cachos nas paredes e no teto
    for (x, y, z), e in sorted(m.b.items()):
        if e != AR:
            continue
        vizinhos = sum(m.ver(x + dx, y + dy, z + dz) not in (None, AR, 'cobweb') for dx, dy, dz in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)))
        if vizinhos and acaso(x, y, z, 19) < (0.06 if vizinhos == 1 else 0.3) + 0.35 * max(0, onda(x, y, z, 8) - 0.25):
            m.por(x, y, z, 'cobweb')
    # as ninhadas, no chao limpo: quatro ovos entre os geradores de Grim Lurker e tres entre os de Jumpy Lurker
    for x, z, bicho in ((21, 37, 'grim'), (23, 36, 'grim'), (24, 38, 'grim'), (22, 39, 'grim'), (27, 20, 'jumpy'), (29, 21, 'jumpy'), (28, 23, 'jumpy')):
        y = m.chao(x, z)
        m.por(x, y, z, f'ucdm:{bicho}_lurker_egg[hatch=0]')
        for dy in (1, 2):
            if m.ver(x, y + dy, z) == 'cobweb':
                m.por(x, y + dy, z, AR)
    return m


# --- conferencia: tudo que importa e alcancavel a pe ---
def alcance(m, partida, largura, altura):
    """Posicoes (canto) onde cabe um corpo largura x altura, andando com degraus de 1 bloco a partir de `partida`."""
    vazio = (AR, 'moss_carpet', 'cobweb', 'hanging_roots[waterlogged=false]', 'short_grass', 'fern')

    def cabe(x, y, z):
        return all(m.ver(x + i, y + j, z + k) in vazio for i in range(largura) for k in range(largura) for j in range(altura))

    def apoio(x, y, z):
        return any(m.ver(x + i, y - 1, z + k) not in vazio + (None,) for i in range(largura) for k in range(largura))

    visto, fila = set(), deque([partida])
    while fila:
        x, y, z = fila.popleft()
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for dy in (0, 1, -1, -2):
                p = (x + dx, y + dy, z + dz)
                if p not in visto and cabe(*p) and apoio(*p):
                    visto.add(p)
                    fila.append(p)
    return visto


def conferir(m, nome, partida, largura, altura):
    livre = alcance(m, partida, 1, 2)
    corpo = alcance(m, partida, largura, altura)
    for p, e in m.b.items():
        if e.startswith('chest'):
            assert any((p[0] + dx, p[1] + dy, p[2] + dz) in livre for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)) for dy in (-1, 0, 1)), (nome, 'bau preso', p)
        if e == 'spawner':
            assert any(abs(q[0] - p[0]) <= 3 and abs(q[2] - p[2]) <= 3 for q in corpo), (nome, 'gerador sem saida', p)
    n = lambda e: sum(1 for v in m.b.values() if v.startswith(e))
    print(nome, m.tam, 'blocos', len(m.b), 'ar', n(AR), 'geradores', n('spawner'), 'baus', n('chest'), 'alcance', len(livre), len(corpo))


def main():
    os.makedirs(SAIDA, exist_ok=True)
    toca, ninho = toca_de_chupacabra(), ninho_de_lurkers()
    conferir(toca, 'chupacabra_den', (20, NIVEL + 1, 10), 1, 2)      # da boca para dentro
    conferir(ninho, 'lurker_nest', (23, ninho.chao(23, 31), 31), 3, 4)
    toca.gravar('chupacabra_den')
    ninho.gravar('lurker_nest')


if __name__ == '__main__':
    main()
