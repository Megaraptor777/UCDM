"""
Os ícones de inventário dos ovos dos ninhos (13): antes o inventário mostrava o bloco; agora cada um tem um desenho próprio de 16x16, um ovo de
verdade, redondo, com o desenho da casca do bloco dobrado em volta dele, a luz vindo de cima à esquerda e a borda escura. O tamanho acompanha o do
bloco. python Recursos/ovos/gerar_icones_dos_ovos.py (o desenho das cascas está em gerar_ovos_de_bloco.py)
"""
import math, os
from PIL import Image
from gerar_ovos_de_bloco import OVOS, c, mistura
AQUI = os.path.dirname(os.path.abspath(__file__)); BRANCO, PRETO = (255, 255, 255), (0, 0, 0)
# a largura de cada linha do ovo, de cima para baixo: o alto mais fino, a barriga mais embaixo
FORMAS = {11: (4, 6, 6, 8, 8, 8, 8, 8, 8, 6, 4), 12: (4, 6, 6, 8, 8, 10, 10, 10, 10, 8, 8, 4), 13: (4, 6, 8, 8, 10, 10, 10, 10, 10, 10, 8, 8, 4),
          14: (4, 6, 8, 8, 10, 10, 12, 12, 12, 12, 10, 10, 8, 4), 15: (4, 6, 8, 10, 10, 12, 12, 12, 12, 12, 12, 12, 10, 8, 4), 16: (4, 6, 8, 10, 10, 12, 12, 14, 14, 14, 14, 14, 12, 12, 10, 6)}
ALTO = dict(megaloraptor=12, boongalong=12, arvoris=11, jumpy_lurker=12, ultravenator=14, flighter=14, ice_lurker=14, grim_lurker=14, fire_lurker=14, arkarnis=14, sauronyx=15, rusted=15, giga_lurker=16)
GIRO = dict(fire_lurker=8, flighter=4)          # virado, para a rachadura e a dobra da asa ficarem na frente e não nas beiras
def icone(nome):
    L, H, casca, lado, _ = OVOS[nome]; claro, medio, escuro, borda = map(c, casca.split()); linhas = FORMAS[ALTO[nome]]; n = len(linhas); im = Image.new("RGBA", (16, 16)); y0 = 16 - n if n > 14 else 15 - n
    dentro = lambda x, y: 0 <= y < n and 8 - linhas[y] // 2 <= x < 8 + linhas[y] // 2
    larga = max(linhas)
    for y in range(n):
        for x in range(16):
            if not dentro(x, y): continue
            beira = not all(dentro(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            u, w = (x - 7.5) / (larga / 2), (y - n * .55) / (n / 2); luz = -.62 * u - .72 * w           # -1 (embaixo, à direita) a 1 (em cima, à esquerda)
            base = mistura(medio, claro, min(1, max(0, luz) * 1.5)) if luz > 0 else mistura(medio, escuro, min(1, -luz * 1.4))
            # um lado do bloco no meio do ovo e o começo dos vizinhos nas beiras
            v = (x - 8 + L // 2 + GIRO.get(nome, 0)) % (4 * L); d = lado(v, min(H - 1, round(y * (H - 1) / (n - 1))), L, H); cor = c(d) if d else base
            if d: cor = mistura(cor, BRANCO, luz * .22) if luz > 0 else mistura(cor, borda, -luz * .45)
            if beira: cor = mistura(cor, borda, .8 if luz < .25 else .62)
            im.putpixel((x, y0 + y), cor + (255,))
    # o brilho da casca
    for x, y, t in ((6, 2, .55), (5, 3, .4), (6, 3, .28)):
        if dentro(x, y) and dentro(x - 1, y) and dentro(x, y - 1): im.putpixel((x, y0 + y), mistura(im.getpixel((x, y0 + y))[:3], BRANCO, t) + (255,))
    im.save(os.path.join(AQUI, "itens", nome + "_egg.png")); return im
if __name__ == "__main__":
    for n in OVOS: icone(n)
    print(len(OVOS), "icones")
