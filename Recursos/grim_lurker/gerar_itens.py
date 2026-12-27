"""
As Botas de Lurker, de Couro de Lurker: cano de escamas verdes amarrado com teia, três garras negras na ponta e um esporão no calcanhar.  python Recursos/grim_lurker/gerar_itens.py
Grava em itens/lurker_boots.png a textura (vestidas e na mão são as mesmas caixas); em assets/ucdm/models/item o modelo 3D da mão; e, em client/LurkerBootsModel.java,
a lista de caixas do modelo vestido, entre as marcas.
Medidas em pixels do jogo (16 por bloco), na perna esquerda: x+ é para fora, y+ para baixo a partir do quadril (o chão é 12), z- para a frente.
"""
import json, os
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); RAIZ = os.path.join(AQUI, "..", ".."); LADO = 64          # do atlas; cada texel tem meio pixel
CLARO, VERDE, MEIO, ESCURO, FUNDO = ((96, 158, 104), (66, 122, 80), (50, 100, 64), (34, 72, 46), (20, 44, 28)); PRETO, CINZA, LUZ = ((22, 21, 27), (46, 44, 54), (82, 80, 94)); FIO, FIO2, OLIVA = ((226, 230, 224), (170, 178, 172), (116, 130, 74))
# nome, canto (x, y, z), tamanho, material
CAIXAS = [("gola", (-2.7, 5, -2.7), (5.4, 1.5, 5.4), "gola"), ("cano", (-2.45, 6.4, -2.45), (4.9, 4, 4.9), "cano"), ("amarra1", (-2.6, 7.4, -2.6), (5.2, .5, 5.2), "fio"), ("amarra2", (-2.6, 8.9, -2.6), (5.2, .5, 5.2), "fio"),
          ("pe", (-2.55, 9.6, -3.9), (5.1, 2.4, 6.4), "pe"), ("peito", (-1.8, 9.05, -3.3), (3.6, .8, 1.6), "oliva"), ("espinho1", (2.3, 6.9, -.5), (1.1, 1, 1), "garra"), ("espinho2", (3.1, 6, -.25), (.6, 1.3, .5), "garra"), ("esporao", (-.5, 9.9, 2.3), (1, 1, 1.5), "garra"), ("esporao2", (-.3, 9.2, 3.4), (.6, 1.2, .6), "garra"),
          ("dedo1", (-2.6, 10.3, -5), (1.5, 1.6, 1.6), "dedo"), ("garra1", (-2.35, 10.8, -6.3), (1, 1.15, 1.7), "garra"), ("dedo2", (-.75, 10.1, -5.4), (1.5, 1.8, 1.9), "dedo"), ("garra2", (-.55, 10.75, -6.8), (1.1, 1.2, 1.8), "garra"), ("dedo3", (1.1, 10.3, -5), (1.5, 1.6, 1.6), "dedo"), ("garra3", (1.35, 10.8, -6.3), (1, 1.15, 1.7), "garra")]
def dobro(v): return max(1, int(np.ceil(v * 2 - 1e-6)))
def tela(mat, f, w, h):
    T = np.zeros((h, w, 3), np.uint8)
    for y in range(h):
        for x in range(w):
            if mat == "gola": c = CLARO if y == 0 and f not in ("up", "down") else VERDE if f == "up" or y < h - 1 else ESCURO
            elif mat == "cano": c = ESCURO if (x + 2 * (y // 2 % 2)) % 4 == 3 and y % 2 else FUNDO if f == "south" and x in (w // 2 - 1, w // 2) else VERDE if y < h // 2 else MEIO          # escamas desencontradas e a costura atrás
            elif mat == "fio": c = FIO2 if (x + (f in ("north", "south"))) % 5 == 4 or f == "down" else FIO
            elif mat == "pe": c = PRETO if f == "down" or y == h - 1 and f != "up" else VERDE if f == "up" and x not in (0, w - 1) else ESCURO if (x + 2 * (y % 2)) % 4 == 3 else MEIO
            elif mat == "oliva": c = OLIVA if f == "up" else ESCURO
            elif mat == "dedo": c = CLARO if f == "up" else ESCURO if f == "down" else VERDE if y == 0 else MEIO
            else: c = LUZ if f == "up" and x == w // 2 else CINZA if f == "up" or y == 0 else PRETO
            T[y, x] = c
    return T
def atlas():
    """Cada caixa com o desenrolar padrão do jogo (box UV), em texels de meio pixel."""
    A = np.zeros((LADO * 2, LADO * 2, 4), np.uint8); x = y = alt = 0; lugar = {}; faces = {}
    for nome, _, (w, h, d), mat in sorted(CAIXAS, key=lambda c: -(c[2][1] + c[2][2])):
        W, H, D = dobro(w), dobro(h), dobro(d); L = 2 * (W + D) + 2 & ~1
        if x + L > LADO * 2: x, y, alt = 0, y + alt, 0
        lugar[nome] = (x // 2, y // 2); f = dict(up=(x + D, y, W, D), down=(x + D + W, y, W, D), west=(x, y + D, D, H), north=(x + D, y + D, W, H), east=(x + D + W, y + D, D, H), south=(x + 2 * D + W, y + D, W, H)); faces[nome] = f
        for k, (a, b, m, n) in f.items(): A[b:b + n, a:a + m, :3] = tela(mat, k, m, n); A[b:b + n, a:a + m, 3] = 255
        x += L; alt = max(alt, D + H + 1 & ~1)
        assert y + alt <= LADO * 2, "o atlas encheu"
    return A, lugar, faces
def item(faces):
    """O par, lado a lado, apontando para o norte."""
    el = []
    for s, desl in ((1, 11.4), (-1, 4.6)):
        for nome, (x, y, z), (w, h, d), _ in CAIXAS:
            x0 = desl + (x if s > 0 else -x - w); z0 = z + 9.5; y0 = 12 - y - h; F = {}
            for k, (a, b, m, n) in faces[nome].items():
                g = k if s > 0 else dict(east="west", west="east").get(k, k); u = [a / 8, b / 8, (a + m) / 8, (b + n) / 8]
                if s < 0: u = [u[2], u[1], u[0], u[3]]
                F[g] = dict(uv=[round(v, 4) for v in u], texture="#0")
            el.append(dict(name=nome, **{"from": [round(v, 3) for v in (x0, y0, z0)], "to": [round(v, 3) for v in (x0 + w, y0 + h, z0 + d)]}, faces=F))
    t = lambda r, tr, e: dict(rotation=r, translation=tr, scale=[e] * 3)
    return dict(texture_size=[LADO * 2] * 2, textures={"0": "ucdm:item/lurker_boots", "particle": "ucdm:item/lurker_boots"}, gui_light="side", elements=el, display=dict(
        gui=t([28, 148, 0], [0, 4.4, 0], 1.02), ground=t([0, 0, 0], [0, 3, 0], .6), fixed=t([-90, 0, 0], [0, 0, -5], 1.05), head=t([0, 180, 0], [0, 12, 0], 1), thirdperson_righthand=t([75, 180, 0], [0, 3, 1], .45), thirdperson_lefthand=t([75, 180, 0], [0, 3, 1], .45), firstperson_righthand=t([10, 150, 0], [1, 4.5, -1], .5), firstperson_lefthand=t([10, 210, 0], [1, 4.5, -1], .5)))
if __name__ == "__main__":
    os.makedirs(os.path.join(AQUI, "itens"), exist_ok=True); A, lugar, faces = atlas(); Image.fromarray(A).save(os.path.join(AQUI, "itens", "lurker_boots.png"))
    with open(os.path.join(RAIZ, "src/main/resources/assets/ucdm/models/item/lurker_boots.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(item(faces), f, indent=1)
    j = os.path.join(RAIZ, "src/main/java/net/megonha/ucdm/client/LurkerBootsModel.java"); s = open(j, encoding="utf-8").read(); a, b = s.index("// <caixas>") + 11, s.index("            // </caixas>"); n = lambda v: f"{v:g}F"
    linhas = "\n" + "".join(f"            {{{lugar[k][0]}, {lugar[k][1]}, {', '.join(n(v) for v in (*o, *t))}}},   // {k}\n" for k, o, t, _ in CAIXAS)
    with open(j, "w", encoding="utf-8", newline="\n") as f: f.write(s[:a] + linhas + s[b:])
