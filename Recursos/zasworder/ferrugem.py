"""Desenha o bloco de metal enferrujado (Recursos/rusted_metal_block.png) e a ferrugem do golem de onde Zasworder sai (golem_rust_1..6.png).

Tudo pintado do zero, em padrões regulares: nenhum pixel da textura do golem da Mojang é copiado, só as medidas das caixas do modelo dele."""
import os
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
FERRUGEM = [(74, 40, 26), (98, 51, 30), (126, 62, 32), (152, 78, 38), (176, 98, 52)]
ACO = [(70, 66, 65), (94, 88, 86), (122, 114, 110), (150, 140, 135)]

# --- o bloco: duas chapas de aço rebitadas; em cada uma a ferrugem desce em degraus de dente de serra, sempre iguais ---
def bloco():
    img = np.zeros((16, 16, 3), np.uint8)
    for y in range(16):
        for x in range(16):
            cy = y % 8; degrau = [2, 3, 4, 5][(x // 2 + (y // 8) * 2) % 4]   # a chapa de baixo é deslocada meio passo
            if cy == 0: cor = FERRUGEM[4]
            elif cy == 7: cor = FERRUGEM[0]
            elif x == 0: cor = FERRUGEM[3]
            elif x == 15: cor = FERRUGEM[1]
            elif cy < degrau: cor = FERRUGEM[3 - x % 2]
            elif cy == degrau: cor = FERRUGEM[1]
            else: cor = ACO[1] if cy < 6 else ACO[0]
            img[y, x] = cor
    for y in (2, 10):   # um rebite em cada ponta das chapas, com luz em cima e sombra embaixo
        for x in (2, 12): img[y:y + 2, x:x + 2] = [[ACO[3], ACO[2]], [ACO[2], ACO[0]]]
    Image.fromarray(img).save(os.path.join(AQUI, "..", "rusted_metal_block.png"))

# --- o golem: caixas do modelo (u, v, largura, altura, fundo, topo em pixels acima do chão) ---
CAIXAS = [(0, 0, 8, 10, 8, 43), (24, 0, 2, 4, 2, 36), (0, 40, 18, 12, 11, 33), (0, 70, 9, 5, 6, 21), (60, 21, 4, 30, 6, 33.5), (60, 58, 4, 30, 6, 33.5), (37, 0, 6, 16, 5, 16), (60, 0, 6, 16, 5, 16)]
ALTO = 43
def golem():
    """Cinco golpes, cinco alturas: a ferrugem desce da cabeça aos pés em degraus; no sexto estágio, rachaduras acesas."""
    for estagio in range(1, 7):
        img = np.zeros((128, 128, 4), np.uint8); base = ALTO * (1 - min(estagio, 5) / 5)
        for i, (u, v, l, a, f, topo) in enumerate(CAIXAS):
            faces = [(u + f, v, l, f, None), (u + f + l, v, l, f, "baixo"), (u, v + f, f, a, 0), (u + f, v + f, l, a, 0), (u + f + l, v + f, f, a, 0), (u + 2 * f + l, v + f, l, a, 0)]
            for n, (x0, y0, w, h, lado) in enumerate(faces):
                for y in range(h):
                    for x in range(w):
                        alto = topo if lado is None else topo - a if lado == "baixo" else topo - y - .5
                        borda = base + (0 if estagio >= 5 else (abs((x % 6) - 2.5) // 1) * 1.5)
                        if alto < borda: continue
                        tom = 2 + ((x // 3 + y // 2 + i) % 2)
                        if lado == 0 and (y == 0 or x == 0): tom = 4
                        if lado == 0 and (y == h - 1 or x == w - 1): tom = 1
                        if alto - borda < 1.5 and base > 0: tom = 0
                        img[y0 + y, x0 + x] = (*FERRUGEM[tom], 255)
                if estagio == 6 and lado == 0 and w >= 4:   # as rachaduras: um raio em zigue-zague no meio de cada face
                    for y in range(h):
                        x = w // 2 + [0, 1, 1, 0, -1, -1][y % 6]
                        img[y0 + y, x0 + x] = (255, 170, 70, 255); img[y0 + y, x0 + x - 1] = (*FERRUGEM[0], 255)
        # os olhos do golem continuam à vista: na face da frente da cabeça
        if estagio < 6: img[8 + 4:8 + 6, 8 + 1:8 + 7] = 0
        Image.fromarray(img).save(os.path.join(AQUI, f"golem_rust_{estagio}.png"))

if __name__ == "__main__": bloco(); golem(); print("ok")
