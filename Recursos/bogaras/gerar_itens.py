"""
As Nadadeiras de Bogaras (botas em forma de pé de pato, azul-claras) e a Membrana de que são feitas.  python Recursos/bogaras/gerar_itens.py
Grava em itens/ a textura das botas (vestidas e na mão são as mesmas caixas) e a da membrana; em assets/ucdm/models/item o modelo 3D da mão; e, em
client/FlippersModel.java, a lista de caixas do modelo vestido, entre as marcas.
Medidas em pixels do jogo (16 por bloco), na perna esquerda: x+ é para fora, y+ para baixo a partir do quadril (o chão é 12), z- para a frente.
"""
import json, os
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); RAIZ = os.path.join(AQUI, "..", ".."); LADO = 64          # do atlas; cada texel tem meio pixel
CLARO, AZUL, MEIO, ESCURO, BORDA, SOLA = ((196, 238, 250), (150, 214, 238), (112, 186, 218), (72, 142, 184), (46, 104, 148), (90, 162, 200))
# nome, canto (x, y, z), tamanho, material
CAIXAS = [("punho", (-2.5, 5.5, -2.5), (5, 1.5, 5), "punho"), ("cano", (-2.4, 6.9, -2.4), (5, 3.5, 5), "cano"), ("pe", (-2.5, 9.5, -3.5), (5, 2.5, 6), "pe"), ("fivela", (-2.7, 8.4, -2.7), (5.5, 1, 5.5), "fita"),
          ("raiz", (-2.3, 10.5, -6), (5, 1.4, 3), "pele"), ("meio", (-2.6, 10.8, -9), (5.5, 1.1, 3.5), "pele"), ("ponta", (-2.9, 11, -12), (6.5, .8, 3.5), "pele"),
          ("dedo1", (-2.9, 11.05, -13), (1.5, .7, 1.5), "dedo"), ("dedo2", (-.65, 11.05, -13.5), (2, .7, 2), "dedo"), ("dedo3", (2.1, 11.05, -13), (1.5, .7, 1.5), "dedo"),
          ("nervo1", (-2.4, 10.4, -12.6), (.5, 1.2, 8), "nervo"), ("nervo2", (-.15, 10.1, -13.1), (1, 1.5, 10), "nervo"), ("nervo3", (2.6, 10.4, -12.6), (.5, 1.2, 8), "nervo")]
def dobro(v): return max(1, int(np.ceil(v * 2 - 1e-6)))
def tela(mat, f, w, h):
    T = np.zeros((h, w, 3), np.uint8)
    for y in range(h):
        for x in range(w):
            b = x in (0, w - 1)
            if mat == "punho": c = CLARO if f == "up" or y == 0 else AZUL if y < h - 1 else MEIO
            elif mat == "cano": c = MEIO if y < 1 else AZUL if not (f == "south" and w // 2 - 1 <= x <= w // 2) else ESCURO
            elif mat == "pe": c = SOLA if f == "down" else CLARO if f == "up" and not b else MEIO if y >= h - 2 else AZUL
            elif mat == "fita": c = BORDA if y in (0, h - 1) and f not in ("up", "down") else ESCURO
            elif mat == "nervo": c = ESCURO if f in ("up", "north") else BORDA
            elif f == "up": c = MEIO if b else (AZUL if mat == "pele" else CLARO)
            elif f == "down": c = SOLA if (x // 2) % 2 else MEIO
            else: c = ESCURO if y == h - 1 else MEIO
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
    for s, desl in ((1, 11.2), (-1, 4.8)):
        for nome, (x, y, z), (w, h, d), _ in CAIXAS:
            x0 = desl + (x if s > 0 else -x - w); z0 = z + 13.5; y0 = 12 - y - h; F = {}
            for k, (a, b, m, n) in faces[nome].items():
                g = k if s > 0 else dict(east="west", west="east").get(k, k); u = [a / 8, b / 8, (a + m) / 8, (b + n) / 8]
                if s < 0 or k == "down": u = [u[2], u[1], u[0], u[3]] if s < 0 else u
                F[g] = dict(uv=[round(v, 4) for v in u], texture="#0")
            el.append(dict(name=nome, **{"from": [round(v, 3) for v in (x0, y0, z0)], "to": [round(v, 3) for v in (x0 + w, y0 + h, z0 + d)]}, faces=F))
    t = lambda r, tr, e: dict(rotation=r, translation=tr, scale=[e] * 3)
    return dict(texture_size=[LADO * 2] * 2, textures={"0": "ucdm:item/bogaras_flippers", "particle": "ucdm:item/bogaras_flippers"}, gui_light="side", elements=el, display=dict(
        gui=t([32, 150, 0], [0, 1.2, 0], .82), ground=t([0, 0, 0], [0, 3, 0], .5), fixed=t([-90, 0, 0], [0, 0, -4], .9), head=t([0, 180, 0], [0, 12, 0], 1), thirdperson_righthand=t([75, 180, 0], [0, 3, 1], .5), thirdperson_lefthand=t([75, 180, 0], [0, 3, 1], .5), firstperson_righthand=t([10, 150, 0], [1, 3.5, -1], .38), firstperson_lefthand=t([10, 210, 0], [1, 3.5, -1], .38)))
MEMBRANA = """
................
...........oo...
.........ooRRo..
.......ooPPRPo..
.....ooPPLRPLo..
....oPPLLRPLLo..
...oRPLLRPLLPo..
..oRRRLRRPLLPo..
..oRPRRRPLLPRo..
.oRPLLRRRRRRRo..
.oRLLPPLLLLPPo..
.oRLPLLLLPPoo...
.oRPPLPPPoo.....
..oRPPoo........
...ooo..........
................"""
def membrana():
    c = dict(o=(40, 92, 118), R=(66, 134, 164), P=(126, 194, 212), L=(176, 230, 236)); T = np.zeros((16, 16, 4), np.uint8)
    for y, l in enumerate(MEMBRANA.strip("\n").split("\n")):
        for x, k in enumerate(l):
            if k in c: T[y, x] = (*c[k], 255)
    return T
if __name__ == "__main__":
    A, lugar, faces = atlas(); Image.fromarray(A).save(os.path.join(AQUI, "itens", "bogaras_flippers.png")); Image.fromarray(membrana()).save(os.path.join(AQUI, "itens", "bogaras_membrane.png"))
    with open(os.path.join(RAIZ, "src/main/resources/assets/ucdm/models/item/bogaras_flippers.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(item(faces), f, indent=1)
    j = os.path.join(RAIZ, "src/main/java/net/megonha/ucdm/client/FlippersModel.java"); s = open(j, encoding="utf-8").read(); a, b = s.index("// <caixas>") + 11, s.index("            // </caixas>"); n = lambda v: f"{v:g}F"
    linhas = "\n" + "".join(f"            {{{lugar[k][0]}, {lugar[k][1]}, {', '.join(n(v) for v in (*o, *t))}}},   // {k}\n" for k, o, t, _ in CAIXAS)
    with open(j, "w", encoding="utf-8", newline="\n") as f: f.write(s[:a] + linhas + s[b:])
