"""Arsenal Update: texturas dos arcos de metal. Os sabres do Sauronyx e do Arkarnis e a garra do Arkarnis (em itens/) sao as texturas originais da UCDM Legacy 0.1.8c. Padroes regulares, sem ruido. Rode da raiz do projeto: python Recursos/arsenal/gerar_texturas.py"""
import os
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
ITENS = os.path.join(AQUI, 'itens')
os.makedirs(ITENS, exist_ok=True)


# contorno, escuro, medio, claro, brilho, empunhadura, empunhadura clara
METAIS = {
    'titanium':    ((38, 8, 23),     (89, 19, 54),     (140, 36, 86),    (194, 66, 124),   (255, 215, 214),  (89, 19, 54),     (240, 129, 174)),
    'tungsten':    ((20, 25, 33),    (46, 58, 76),     (75, 92, 119),    (110, 131, 165),  (235, 239, 255),  (46, 58, 76),     (128, 149, 182)),
    'californium': ((74, 52, 14),    (138, 100, 30),   (190, 148, 52),   (226, 190, 84),   (255, 248, 214),  (60, 120, 40),    (120, 230, 90)),
    'ultracarbon': ((4, 4, 6),       (20, 20, 24),     (38, 38, 42),     (70, 70, 74),     (170, 230, 255),  (20, 20, 24),     (110, 110, 118)),
    'niobium':     ((9, 32, 12),     (20, 66, 23),     (41, 120, 43),    (60, 146, 58),    (176, 228, 164),  (31, 96, 33),     (120, 255, 150)),
}
# cores do arco original: madeira (da mais escura a mais clara) e a empunhadura
MADEIRA = {(40, 30, 11): 0, (73, 54, 21): 1, (104, 78, 30): 2, (137, 103, 39): 3}
EMPUNHADURA = {(107, 107, 107): 0, (150, 150, 150): 1}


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


def main():
    for metal in METAIS:
        arco(metal, None).save(os.path.join(ITENS, f'{metal}_bow.png'))
        for i in range(3):
            arco(metal, i).save(os.path.join(ITENS, f'{metal}_bow_pulling_{i}.png'))


if __name__ == '__main__':
    main()
