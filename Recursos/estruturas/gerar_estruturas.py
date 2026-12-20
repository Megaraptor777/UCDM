"""Estruturas do UCDM a partir das dungeons antigas da UCDM Legacy (0.1.8c, MCreator), guardadas em legado/.

- legado/chupacabra_den.nbt -> data/ucdm/structure/chupacabra_den.nbt (Toca de Chupacabra)
- legado/lurker_burrow.nbt  -> data/ucdm/structure/lurker_nest.nbt    (Ninho de Lurkers)

O que muda em relacao ao original: os ids `ucdm_legacy:` viram `ucdm:`, os geradores e baus passam a usar os mobs e as
tabelas de saque atuais, o bloco de estrutura do canto sai, e o ar de fora da construcao (acima do teto de cada coluna)
deixa de fazer parte do molde, para a estrutura nao abrir buracos no terreno em volta. O ninho troca um dos dois
geradores de Grim Lurker por um de Jumpy Lurker.

Rode da raiz do projeto: python Recursos/estruturas/gerar_estruturas.py
"""
import gzip
import io
import os
import struct

AQUI = os.path.dirname(os.path.abspath(__file__))
SAIDA = os.path.join(AQUI, '..', '..', 'src', 'main', 'resources', 'data', 'ucdm', 'structure')

# --- NBT com os tipos preservados: cada valor e (tipo, valor); listas sao (9, (tipo_dos_itens, [valores])) ---
END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)
_FMT = {BYTE: '>b', SHORT: '>h', INT: '>i', LONG: '>q', FLOAT: '>f', DOUBLE: '>d'}


def ler(caminho):
    dados = gzip.open(caminho).read()
    pos = [0]

    def pega(n):
        v = dados[pos[0]:pos[0] + n]
        pos[0] += n
        return v

    def texto():
        return pega(struct.unpack('>H', pega(2))[0]).decode('utf-8')

    def valor(t):
        if t in _FMT:
            return struct.unpack(_FMT[t], pega(struct.calcsize(_FMT[t])))[0]
        if t == BYTES:
            return pega(struct.unpack('>i', pega(4))[0])
        if t == STRING:
            return texto()
        if t == LIST:
            et = pega(1)[0]
            n = struct.unpack('>i', pega(4))[0]
            return (et, [valor(et) for _ in range(n)])
        if t == COMPOUND:
            o = {}
            while True:
                tt = pega(1)[0]
                if tt == END:
                    return o
                k = texto()
                o[k] = (tt, valor(tt))
        if t in (INTS, LONGS):
            n = struct.unpack('>i', pega(4))[0]
            return list(struct.unpack('>%d%s' % (n, 'i' if t == INTS else 'q'), pega((4 if t == INTS else 8) * n)))
        raise ValueError(t)

    t = pega(1)[0]
    texto()
    return valor(t)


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


# --- ajudantes do molde ---
def paleta(t):
    return t['palette'][1][1]


def nome(estado):
    return estado['Name'][1]


def indice(t, nome_bloco, props=None):
    """O indice do estado na paleta (acrescenta se nao houver)."""
    pal = paleta(t)
    for i, e in enumerate(pal):
        if nome(e) == nome_bloco and (props is None or {k: v[1] for k, v in e.get('Properties', (COMPOUND, {}))[1].items()} == props):
            return i
    novo = {'Name': (STRING, nome_bloco)}
    if props:
        novo['Properties'] = (COMPOUND, {k: (STRING, v) for k, v in props.items()})
    pal.append(novo)
    return len(pal) - 1


def blocos(t):
    return t['blocks'][1][1]


def pos(b):
    return tuple(b['pos'][1][1])


def tirar_bloco_de_estrutura(t, trocar_por=None):
    pal = paleta(t)
    novos = []
    for b in blocos(t):
        if nome(pal[b['state'][1]]) == 'minecraft:structure_block':
            if trocar_por is None:
                continue
            b = {'pos': b['pos'], 'state': (INT, indice(t, *trocar_por))}
        novos.append(b)
    t['blocks'] = (LIST, (COMPOUND, novos))


def tirar_ar_de_fora(t):
    """Tira do molde o ar acima do bloco mais alto de cada coluna (e colunas so de ar): o ar de dentro fica."""
    pal = paleta(t)
    topo = {}
    for b in blocos(t):
        if nome(pal[b['state'][1]]) != 'minecraft:air':
            x, y, z = pos(b)
            topo[(x, z)] = max(topo.get((x, z), -1), y)
    t['blocks'] = (LIST, (COMPOUND, [b for b in blocos(t)
                                     if nome(pal[b['state'][1]]) != 'minecraft:air' or pos(b)[1] < topo.get((pos(b)[0], pos(b)[2]), -1)]))


def ajustar_entidades_de_bloco(t, geradores, saque):
    """Geradores: {posicao: mob}; baus: tabela de saque nova e sem semente fixa (cada bau sorteia o seu)."""
    for b in blocos(t):
        if 'nbt' not in b:
            continue
        nbt = b['nbt'][1]
        if nbt['id'][1] == 'minecraft:mob_spawner':
            mob = geradores[pos(b)]
            nbt['SpawnData'] = (COMPOUND, {'entity': (COMPOUND, {'id': (STRING, mob)})})
            nbt['SpawnPotentials'] = (LIST, (COMPOUND, []))
            nbt['Delay'] = (SHORT, 20)
        elif nbt['id'][1] == 'minecraft:chest':
            nbt['LootTable'] = (STRING, saque)
            nbt.pop('LootTableSeed', None)


def ordenar(t):
    t['blocks'] = (LIST, (COMPOUND, sorted(blocos(t), key=lambda b: (pos(b)[1], pos(b)[2], pos(b)[0]))))


def toca_de_chupacabra():
    t = ler(os.path.join(AQUI, 'legado', 'chupacabra_den.nbt'))
    tirar_bloco_de_estrutura(t, ('minecraft:grass_block', {'snowy': 'false'}))
    tirar_ar_de_fora(t)
    ajustar_entidades_de_bloco(t, {(8, 4, 16): 'ucdm:chupacabra', (11, 5, 16): 'ucdm:chupacabra'}, 'ucdm:chests/chupacabra_den')
    ordenar(t)
    return t


def ninho_de_lurkers():
    t = ler(os.path.join(AQUI, 'legado', 'lurker_burrow.nbt'))
    tirar_bloco_de_estrutura(t)
    tirar_ar_de_fora(t)
    ajustar_entidades_de_bloco(t, {(16, 4, 24): 'ucdm:grim_lurker', (13, 5, 9): 'ucdm:jumpy_lurker'}, 'ucdm:chests/lurker_nest')
    ordenar(t)
    return t


def main():
    os.makedirs(SAIDA, exist_ok=True)
    gravar(os.path.join(SAIDA, 'chupacabra_den.nbt'), toca_de_chupacabra())
    gravar(os.path.join(SAIDA, 'lurker_nest.nbt'), ninho_de_lurkers())


if __name__ == '__main__':
    main()
