"""O cristal verde, na família da ametista: o bloco lapidado em facetas miúdas, o aglomerado de prismas e o fragmento que ele solta. python gerar_cristais.py"""
import os
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
TONS = dict(k="0a4a24", d="0f6630", e="16803a", m="1f9e46", v="33bb58", l="55d874", L="8cf09a", w="c9ffc6", W="f6ffd8")
CACHO = """
................
.......wL.......
......wLlv......
......LWlm......
.....wLllvm.....
.....LWlvmm.....
.....Lwlvme.....
.....Llvvme..w..
.w...Llvmme.wLv.
wLl..LlvmmewWlm.
LWlv.lvvmmeLlve.
.Llve.lvmedlvme.
.LlvmelvmkLlmed.
..lvmdlvmdlvmd..
..kvmedvmkvmed..
...kddkeddkdk...
"""
FRAGMENTO = """
................
.............LW.
...........LwWm.
.........LwwLme.
........LwwLvme.
.......vlwLvmed.
......vlLWvmed..
.....vlLwvmmed..
....vlLwvmmed...
...vlLLvmmed....
..mvlLvmmed.....
..mvlvmmed......
..emvmmek.......
...demed........
....kdk.........
................
"""
def cor(c): return tuple(int(TONS[c][i:i + 2], 16) for i in (0, 2, 4)) + (255,)
def grava(nome, linhas):
    ls = [l.ljust(16, ".") for l in linhas.strip("\n").split("\n")]; assert len(ls) == 16 and all(len(l) == 16 for l in ls), (nome, len(ls), [len(l) for l in ls]); im = Image.new("RGBA", (16, 16))
    for y, l in enumerate(ls):
        for x, c in enumerate(l):
            if c != ".": im.putpixel((x, y), cor(c))
    im.save(os.path.join(AQUI, nome))
def bloco():
    """Facetas de uns quatro pixels, encaixadas e emendando com o bloco vizinho: cada uma clareia para cima e para a esquerda, e as que pegam a luz faíscam."""
    pontas = [(1, 1, 2), (5, 0, 0), (9, 2, 3), (13, 1, 1), (3, 5, 1), (7, 5, 2), (11, 6, 0), (15, 5, 2), (1, 9, 0), (5, 10, 3), (9, 9, 1), (13, 10, 2), (3, 13, 2), (7, 14, 1), (11, 13, 2), (15, 14, 0)]
    escala = "deemvvlLwW"; volta = lambda d: (d + 8) % 16 - 8; linhas = []
    for y in range(16):
        l = ""
        for x in range(16):
            perto = sorted((volta(x - a) ** 2 + volta(y - b) ** 2 + .3 * abs(volta(x - a) * volta(y - b)), i) for i, (a, b, _) in enumerate(pontas)); a, b, brilho = pontas[perto[0][1]]
            dx, dy = volta(x - a), volta(y - b); lado = -dx * .6 - dy; n = 1 + brilho + (1 if lado > .5 else -1 if lado < -1.2 else 0) - (1 if perto[1][0] - perto[0][0] < 1 and lado < 0 else 0)
            if brilho == 3 and (dx, dy) in ((0, 0), (-1, 0), (0, -1)): n = 8 if (dx, dy) != (0, 0) else 9
            elif brilho == 2 and (dx, dy) == (-1, -1): n = 7
            l += escala[max(0, min(9, n))]
        linhas.append(l)
    return "\n".join(linhas)
if __name__ == "__main__":
    grava("block/green_crystal_block.png", bloco()); grava("block/green_crystal_cluster.png", CACHO); grava("item/green_crystal_shard.png", FRAGMENTO)
