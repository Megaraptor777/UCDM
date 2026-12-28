"""
A textura do Ouro de Tolo da Penasyd (client/PenasydSpellRenderers.java): três moedas lisas, cada uma de um ouro um pouco diferente.
A areia das habilidades é a do próprio Minecraft e a lança é a gold_spear.png.

Rode com:  python Recursos/penasyd/gerar_textura_das_habilidades.py      (o build a leva para o jogo)
"""
import os
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
im = Image.new("RGBA", (32, 32), (0, 0, 0, 0)); px = im.load()
def tom(c, k): return tuple(max(0, min(255, round(v * k))) for v in c[:3]) + (255,)
def caixa(u, v, w, h, d, topo, lado):
    """Uma caixa do Minecraft: topo e fundo da mesma cor, lados mais escuros."""
    for x, y, l, a, c in ((u + d, v, w, d, topo), (u + d + w, v, w, d, tom(topo, .8)), (u, v + d, 2 * (w + d), h, lado)):
        for i in range(l):
            for j in range(a): px[x + i, y + j] = c


for i, ouro in enumerate(((246, 190, 52), (232, 170, 38), (255, 208, 84))):
    caixa(0, i * 6, 4, 1, 4, tom(ouro, .92), tom(ouro, .66)); caixa(16, i * 6, 3, 1, 3, tom(ouro, 1.12), tom(ouro, .78))
    for x in range(4, 8): px[x, i * 6] = tom(ouro, 1.12)          # a borda que pega a luz
    px[16 + 3 + 1, i * 6 + 1] = tom(ouro, .7)                      # a marca no meio
im.save(os.path.join(AQUI, "penasyd_spells.png"))
