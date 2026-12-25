"""Desenha o bloco de metal enferrujado (Recursos/rusted_metal_block.png, _2 e _3) e a ferrugem do golem de onde Zasworder sai (golem_rust_1..6.png).

Tudo pintado do zero, em padrões regulares: nenhum pixel da textura do golem da Mojang é copiado, só as medidas das caixas do modelo dele."""
import os
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__))
FERRUGEM = [(74, 40, 26), (98, 51, 30), (126, 62, 32), (152, 78, 38), (176, 98, 52)]
ACO = [(70, 66, 65), (94, 88, 86), (122, 114, 110), (150, 140, 135)]

# --- o bloco: uma chapa de ferro rebitada, tomada pela ferrugem; três desgastes diferentes, para as paredes não se repetirem ---
TINTA={"0":(58,31,23),"1":(86,45,29),"2":(109,57,33),"3":(128,69,38),"4":(147,82,44),"5":(171,101,56),"s":(82,78,78),"S":(101,97,96),"W":(122,118,115),"L":(150,146,142)}       # da emenda escura à luz da borda; s S W L: o aço que ainda aparece
# a ferrugem de dentro da moldura (14 x 14), pintada à mão em manchas largas que descem na diagonal
MAPAS=[["33344444433333","33444444333332","34444433333222","34444333332222","33443333322223","33333333222233","33333322222334","22333222223344","22222222233444","12222222334444","11222223344443","21122233444433","22222333444333","33333333443333"],
         ["33333334444443","33333344444433","33333444443333","23333444433333","22333333333332","22223333333322","21122222333222","21112222222223","22211222222233","33222222222333","44332222233344","44433222333444","44443333334444","34444433333333"],
         ["44443333333333","44433333322223","44333333222233","33333322222334","33332222223344","33222222233444","32222112334444","22221112344443","22211123444433","22221223444333","22222334443333","23333344433333","33333444333333","33334443333333"]]
# riscos e bordas gastas: o aço aparece em traços finos
ACO=[[(5,3,"S"),(6,3,"S"),(4,4,"S"),(9,8,"S"),(10,7,"S"),(8,9,"s"),(11,6,"s")],[(4,9,"S"),(5,8,"S"),(6,7,"S"),(7,6,"s"),(9,11,"s"),(10,10,"S")],[(8,4,"S"),(9,3,"S"),(7,5,"s"),(4,11,"S"),(5,10,"S"),(6,9,"s")]]
GASTO=[[(0,4),(0,5),(0,6),(0,7),(6,0),(7,0),(8,0)],[(0,9),(0,10),(0,11),(3,0),(4,0)],[(0,6),(0,7),(10,0),(11,0),(12,0)]]
def bloco():
    for i, mapa in enumerate(MAPAS):
        img = np.array([[TINTA[c] for c in "1" + (mapa[y - 1] if 0 < y < 15 else "1" * 14) + "1"] for y in range(16)], np.uint8)
        img[15, :] = img[:, 15] = TINTA["0"]; img[0, :15] = TINTA["5"]; img[:9, 0] = TINTA["5"]; img[9:15, 0] = TINTA["4"]; img[0, 15] = img[15, 0] = TINTA["1"]; img[14, 1:15] = img[1:15, 14] = TINTA["1"]
        for x, y, t in ACO[i]: img[y, x] = TINTA[t]
        for y, x in GASTO[i]: img[y, x] = TINTA["L"]
        for y in (2, 12):   # um rebite em cada canto, com luz em cima; dos de cima escorre a ferrugem
            for x in (2, 12):
                img[y:y + 2, x:x + 2] = [[TINTA["L"], TINTA["W"]], [TINTA["W"], TINTA["s"]]]
                if y == 2: img[4, x:x + 2] = TINTA["1"]; img[5, x + 1] = TINTA["2"]
        Image.fromarray(img).save(os.path.join(AQUI, "..", "rusted_metal_block" + ("" if i == 0 else f"_{i + 1}") + ".png"))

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
