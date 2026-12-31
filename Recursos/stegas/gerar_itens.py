"""
O fragmento de placa (um losango vermelho partido, como as placas do modelo), a carne crua e a assada (uma posta com o osso para fora e o couro na borda), a pele do espinho que voa
e o bloco Estacas de Stegas. python Recursos/stegas/gerar_itens.py
"""
import os
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
RUBRO = dict(k="25060a", a="430f0d", b="5c1613", c="751c19", d="8c2420", e="a52d29", f="c03a35", g="d44d46", h="ec7c70")
ITENS = dict(
    stegas_plate_fragment=(RUBRO, """
.........kk.....
........kghk....
.......kgfehk...
......kgfedehk..
.....kgfeddcehk.
....kgfedcdddek.
...kgfeddcddcdk.
..kgfedcdddcck..
.kgfeddcddcbk...
.kfedddcdccbk...
..kedcddcbk.....
..kdddcckbbk....
...kcdck.kk.....
...kbck.........
....kbk.........
.....k.........."""),
    stegas_meat=(dict(k="2a1210", v="3f5228", V="5c7438", G="f0dcc0", M="b8403c", m="962e30", L="d86a60", O="f2ead2", o="cdb994", h="8f7c5c"), """
................
.......kkkkkk...
.....kkVVVVVVk..
....kVVGGGGGVVk.
...kVGGLLMMMGvk.
...kVGLLMMMMMGvk
..kVGLMMMmMMMGvk
..kVGLMMMMMGMGvk
..kvGMMmMMGGMGvk
..kvGMMMMGGMmGk.
..kvGMMMMMMmmGk.
...kGGMmMMmGGk..
.kkOOGGGGGGkk...
kOOOokkkkkk.....
kOoOhk..........
.khhk..........."""),
    cooked_stegas_meat=(dict(k="1e120a", v="4a3a1c", V="6e562a", G="d2a262", M="8e5230", m="6c3a20", L="ad6c3e", O="e8d8b0", o="c0a478", h="86704a"), None),
)
def cor(h): return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4)) + (255,)
def item(nome):
    cores, d = ITENS[nome]; im = Image.new("RGBA", (16, 16)); linhas = (d or ITENS["stegas_meat"][1]).strip("\n").split("\n")
    if len(linhas) != 16 or any(len(l) != 16 for l in linhas): raise ValueError((nome, [len(l) for l in linhas]))
    [im.putpixel((x, y), cor(cores[c])) for y, l in enumerate(linhas) for x, c in enumerate(l) if c != "."]
    if nome.startswith("cooked"): [im.putpixel((x, y), cor("4a2412")) for x, y in ((9, 4), (8, 5), (7, 6), (6, 7), (5, 8), (12, 6), (11, 7), (10, 8), (9, 9), (8, 10), (7, 11))]          # as marcas da grelha
    return im
def espinho():
    """Ao comprido, da raiz (à esquerda) à ponta: oito colunas da parte grossa e seis da fina, em quatro faces de duas linhas."""
    im = Image.new("RGBA", (16, 16)); grossa, fina = "bccddeef", "ddeffg"
    for f in range(4):
        for y in range(2):
            for x in range(14): t = (grossa + fina)[x]; i = "abcdefgh".index(t) + (1, 0, -1, 0)[f] * (y == 0); im.putpixel((x, f * 2 + y), cor(RUBRO["abcdefgh"[max(0, min(7, i))]]))
    return im
def estaca():
    """Uma estaca de cima a baixo, para as quatro faces dela: colunas 0 a 3 a parte grossa, 4 e 5 a fina; e, a partir da coluna 8, a corda que as prende."""
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(6): t = (1 - y / 15) * 5 + (x in (0, 4)) - (x in (3,)) + ((x * 2 + y // 2) % 5 == 0) * .8; im.putpixel((x, y), cor(RUBRO["bcdefgh"[max(0, min(6, round(t)))]]))
        for x in range(8, 16): im.putpixel((x, y), cor(("8a7a4c", "a8965e", "6e6038")[(x + y) % 3]))
    return im
def tabua():
    """A base: três tábuas de carvalho escuro."""
    im = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16): p = y // 5 if y < 15 else 2; beira = y % 5 == 4 or y == 15; t = 0 if beira else 1 + ((x // 4 + p * 2 + y % 5 // 2) % 3); im.putpixel((x, y), cor(("2c1d10", "4a3420", "573f27", "634a2f")[t]))
    return im
if __name__ == "__main__":
    for p in ("itens", "blocos"): os.makedirs(os.path.join(AQUI, p), exist_ok=True)
    for n in ITENS: item(n).save(os.path.join(AQUI, "itens", n + ".png"))
    espinho().save(os.path.join(AQUI, "stegas_spike.png")); estaca().save(os.path.join(AQUI, "blocos", "stegas_stakes.png")); tabua().save(os.path.join(AQUI, "blocos", "stegas_stakes_base.png"))
