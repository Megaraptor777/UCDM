"""Arsenal Update: texturas dos arcos de metal, dos sabres do Sauronyx e do Arkarnis e da presa do Arkarnis. Padroes regulares, sem ruido. Rode da raiz do projeto: python Recursos/arsenal/gerar_texturas.py"""
import math
import os
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
ITENS = os.path.join(AQUI, 'itens')
os.makedirs(ITENS, exist_ok=True)
T = (0, 0, 0, 0)


def novo(w=16, h=16):
    return Image.new('RGBA', (w, h), T)


def contorno(im, cor, so_fora=True):
    """Pinta de `cor` todo pixel transparente vizinho (4 lados) de um pixel opaco."""
    px = im.load(); w, h = im.size
    cheio = {(x, y) for x in range(w) for y in range(h) if px[x, y][3] > 0}
    for x in range(w):
        for y in range(h):
            if (x, y) in cheio:
                continue
            if any((x + dx, y + dy) in cheio for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                px[x, y] = cor


def original(nome):
    import glob
    import io
    import zipfile
    raiz = os.path.dirname(os.path.dirname(AQUI))
    jars = sorted(glob.glob(os.path.join(raiz, 'build', 'moddev', 'artifacts', '*client-extra-aka-minecraft-resources.jar')))
    if not jars:
        raise SystemExit('Compile o projeto uma vez (gradlew build) para baixar os recursos do Minecraft.')
    with zipfile.ZipFile(jars[-1]) as z:
        return Image.open(io.BytesIO(z.read(f'assets/minecraft/textures/item/{nome}.png'))).convert('RGBA')


def arco(metal, quadro):
    """quadro: None para o arco parado, 0 a 2 para os quadros de puxar."""
    contorno_c, escuro, medio, claro, brilho, punho, punho_c = [c + (255,) for c in METAIS[metal]]
    tons = (contorno_c, escuro, medio, claro)
    im = original('bow' if quadro is None else f'bow_pulling_{quadro}'); px = im.load()
    for x in range(16):
        for y in range(16):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            # nos quadros de puxar, a madeira na diagonal x - y = 0 ou 1 e a haste da flecha: fica como esta
            if (r, g, b) in MADEIRA and not (quadro is not None and x - y in (0, 1)):
                tom = MADEIRA[(r, g, b)]
                px[x, y] = brilho if tom == 3 and (x + y) % 4 == 0 else tons[tom]
            elif (r, g, b) in EMPUNHADURA:
                px[x, y] = punho_c if EMPUNHADURA[(r, g, b)] else punho
    return im


# --------------------------------------------------------------------------------------------------------------------
# Armas: lamina ao longo da diagonal (cabo embaixo a esquerda, ponta em cima a direita).
# --------------------------------------------------------------------------------------------------------------------
def lamina(im, base, ponta, largura, cor_de, curva=0.0, afina=0.35):
    """Preenche uma lamina da `base` ate a `ponta`. cor_de(t, lado, d) da a cor de cada pixel (t: 0 na base, 1 na ponta;
    lado: -1 costas, +1 fio; d: distancia ao eixo)."""
    px = im.load()
    bx, by = base; tx, ty = ponta
    ux, uy = tx - bx, ty - by; comp = math.hypot(ux, uy); ux, uy = ux / comp, uy / comp
    nx, ny = uy, -ux                                         # normal: aponta para cima/esquerda (costas)
    for x in range(16):
        for y in range(16):
            cx, cy = x + 0.5 - bx, y + 0.5 - by
            t = (cx * ux + cy * uy) / comp
            if t < 0 or t > 1.02:
                continue
            d = cx * nx + cy * ny - curva * math.sin(math.pi * t)
            w = largura * (1 - (1 - afina) * max(0, (t - 0.55) / 0.45)) if t <= 1 else 0.3
            if t > 0.92:
                w *= max(0.1, (1.02 - t) / 0.1)
            if abs(d) <= w:
                px[x, y] = cor_de(t, 1 if d < 0 else -1, abs(d))


def guarda_cabo(im, guarda, cabo, pomo, cg, cge, cc, cce, cp):
    px = im.load()
    for p in guarda:
        px[p] = cg
    for i, p in enumerate(cabo):
        px[p] = cc if i % 2 == 0 else cce
    px[pomo] = cp
    for p in guarda[:1] + guarda[-1:]:
        px[p] = cge


GUARDA = [(3, 9), (4, 10), (5, 11), (6, 12)]
CABO = [(3, 12), (2, 13)]
POMO = (1, 14)


def sabre_sauronyx():
    im = novo()
    MARFIM, MARFIM_E, LARANJA, LARANJA_C = (240, 236, 220, 255), (196, 186, 160, 255), (224, 100, 30, 255), (255, 160, 70, 255)

    def cor(t, lado, d):
        if lado > 0 and d > 0.7:
            return LARANJA_C if int(t * 12) % 2 == 0 else LARANJA      # fio com veneno, em pontos regulares
        return MARFIM if d < 0.6 else MARFIM_E
    lamina(im, (4.5, 11.5), (14.6, 1.4), 1.5, cor, curva=1.1)
    guarda_cabo(im, GUARDA, CABO, POMO, (74, 142, 74, 255), (34, 70, 34, 255), (50, 105, 50, 255), (34, 70, 34, 255), (130, 210, 130, 255))
    contorno(im, (40, 30, 20, 255))
    return im


def sabre_arkarnis():
    im = novo()
    PRESA, PRESA_E, PRETO = (232, 226, 214, 255), (170, 160, 146, 255), (30, 24, 34, 255)

    def cor(t, lado, d):
        if lado < 0 and d > 0.6:
            return PRETO                                               # costas negras como o Arkarnis
        return PRESA if (d < 0.7 or int(t * 10) % 3 != 0) else PRESA_E
    lamina(im, (4.5, 11.5), (14.6, 1.4), 1.45, cor, curva=1.3, afina=0.2)
    guarda_cabo(im, GUARDA, CABO, POMO, (96, 48, 128, 255), (34, 23, 40, 255), (58, 26, 39, 255), (34, 23, 40, 255), (232, 226, 214, 255))
    contorno(im, (8, 6, 12, 255))
    return im


def presa_arkarnis():
    im = novo(); px = im.load()
    pontos = [(4, 12), (5, 11), (5, 10), (6, 9), (6, 8), (7, 7), (8, 6), (9, 5), (10, 4), (11, 3), (12, 3)]
    for i, (x, y) in enumerate(pontos):
        larg = 2 if i < 6 else 1
        for k in range(larg):
            px[x + k, y] = (232, 226, 214, 255) if k == 0 else (190, 180, 166, 255)
    for p in ((3, 13), (4, 13), (5, 12), (3, 12)):
        px[p] = (58, 26, 39, 255)                                       # raiz escura
    contorno(im, (30, 22, 28, 255))
    px[11, 3] = (255, 255, 250, 255)
    return im


def main():
    for metal in METAIS:
        arco(metal, None).save(os.path.join(ITENS, f'{metal}_bow.png'))
        for i in range(3):
            arco(metal, i).save(os.path.join(ITENS, f'{metal}_bow_pulling_{i}.png'))
    sabre_sauronyx().save(os.path.join(ITENS, 'sauronyx_saber.png'))
    sabre_arkarnis().save(os.path.join(ITENS, 'arkarnis_saber.png'))
    presa_arkarnis().save(os.path.join(ITENS, 'arkarnis_fang.png'))


if __name__ == '__main__':
    main()
