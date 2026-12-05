"""Monster Update VII (Ice, Wind and Fire): melhora as texturas originais (Recursos/monster7/originais) sem mover nenhuma
UV e sem ruído, gera as camadas de brilho, os ovos geradores e os itens (escamas).

Mesmo sombreamento por face do Monster Update IV, e um detalhe regular para cada criatura:
- Fire Lurker: veios de brasa (riscos mais claros em ziguezague) sobre o vermelho;
- Ice Lurker: cristais de gelo (pontos claros em cruz, em grade) sobre o azul-gelo;
- Boongalong: escamas em escama de peixe (arcos mais escuros alternados) sobre o rosa;
- Megaloraptor: listras escuras transversais nas laterais;
- Berinkong: o pelo do Killer Kazuo (fios curtos em fileiras alternadas) sobre o roxo;
- Mogger: flocos de neve em grade sobre o azul.
Os olhos do Fire Lurker, do Ice Lurker e do Berinkong brilham no escuro.
Rode com:  python Recursos/monster7/melhorar_texturas.py
"""
import os, sys
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import melhorar_texturas as m4
m4.HERE = HERE
from melhorar_texturas import enhance, glow, egg, mix, mul

def pattern(base_colour, test, apply, faces=("north", "south", "east", "west", "up")):
    def detail(p, s, e, face, rect, base):
        u, v, w, h = rect
        if base != base_colour or face not in faces: return
        for x in range(u, u + w):
            for y in range(v, v + h):
                if s[x, y][:3] == base_colour and test(x - u, y - v, w, h): p[x, y] = apply(p[x, y][:3]) + (255,)
    return detail

ember = pattern((255, 0, 0), lambda i, j, w, h: (i + (j // 2) % 3) % 5 == 0 and j % 4 != 3, lambda c: mix(c, (255, 140, 40), 0.45))
frost = pattern((106, 183, 176), lambda i, j, w, h: (i % 6 == 3 and j % 6 in (2, 3, 4)) or (j % 6 == 3 and i % 6 in (2, 4)), lambda c: mix(c, (230, 250, 252), 0.5))
scales = pattern((255, 0, 89), lambda i, j, w, h: j % 3 == 2 and (i + (j // 3) % 2) % 2 == 0, lambda c: mul(c, 0.8))
stripes = pattern((54, 193, 46), lambda i, j, w, h: i % 4 == 1 and j > 0, lambda c: mul(c, 0.72), faces=("east", "west", "up"))
fur = pattern((60, 27, 67), lambda i, j, w, h: (i + 2 * (j // 2)) % 4 == 0 and j % 2 == 0, lambda c: mul(c, 1.35))
flakes = pattern((0, 202, 255), lambda i, j, w, h: (i % 4 == 1 and j % 4 == 1), lambda c: mix(c, (235, 250, 255), 0.6))

def item(rows, palette, name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": p[x, y] = palette[c] + (255,)
    img.save(os.path.join(HERE, "itens", name + ".png"))

SCALE = [
    "................",
    "................",
    "......oooo......",
    "....ooLLLLoo....",
    "...oLLLGGGGLo...",
    "...oLGGGGGGGo...",
    "..oLGGdGGdGGGo..",
    "..oGGGGddGGGGo..",
    "..oGGdGGGGdGGo..",
    "...oGGGddGGGo...",
    "...oGGGGGGGGo...",
    "....oGGdGGGo....",
    ".....oGGGGo.....",
    "......oooo......",
    "................",
    "................",
]

if __name__ == "__main__":
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    m4.save(enhance("firelurker", ember), "fire_lurker")
    m4.save(glow(Image.open(os.path.join(HERE, "originais", "firelurker.png")).convert("RGBA"), lambda c: c == (255, 187, 0), (255, 220, 80)), "fire_lurker_glow")
    m4.save(enhance("icelurker", frost), "ice_lurker")
    m4.save(glow(Image.open(os.path.join(HERE, "originais", "icelurker.png")).convert("RGBA"), lambda c: c == (255, 255, 255), (200, 245, 255)), "ice_lurker_glow")
    m4.save(enhance("boongalong", scales), "boongalong")
    m4.save(enhance("megaloraptor", stripes), "megaloraptor")
    m4.save(enhance("berinkong", fur), "berinkong")
    m4.save(glow(Image.open(os.path.join(HERE, "originais", "berinkong.png")).convert("RGBA"), lambda c: c == (194, 49, 49), (255, 70, 60)), "berinkong_glow")
    m4.save(enhance("mogger", flakes), "mogger")
    egg("berinkong", (60, 27, 67), (157, 93, 171), lambda x, y: (x * 3 + y) % 7 == 0)
    egg("boongalong", (255, 0, 89), (226, 168, 189), lambda x, y: y % 3 == 2 and (x + y // 3) % 2 == 0)
    egg("fire_lurker", (200, 0, 0), (255, 187, 0), lambda x, y: (x + 2 * y) % 6 == 0)
    egg("ice_lurker", (106, 183, 176), (235, 250, 252), lambda x, y: (x + 2 * y) % 6 == 0)
    egg("megaloraptor", (54, 193, 46), (47, 132, 42), lambda x, y: x % 4 == 1)
    egg("mogger", (0, 202, 255), (255, 255, 255), lambda x, y: x % 4 == 1 and y % 4 == 1)
    item(SCALE, {"o": (129, 25, 61), "G": (255, 60, 120), "L": (255, 170, 200), "d": (200, 20, 80)}, "boongalong_scale")
    item(SCALE, {"o": (40, 90, 110), "G": (130, 205, 225), "L": (225, 248, 255), "d": (90, 160, 190)}, "frozen_scale")
    print("ok")
