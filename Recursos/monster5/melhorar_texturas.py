"""Monster Update V (Vegetoscos): melhora as texturas originais (Recursos/monster5/originais) sem mover nenhuma UV e
sem ruído, gera as camadas de brilho, os ovos geradores e os itens (pimenta e morango).

Usa o mesmo sombreamento por face do Monster Update IV (Recursos/monster4/melhorar_texturas.py): topo mais claro, base
mais escura, um leve degradê vertical e bordas mais escuras; o que foge da cor base (olhos, bocas, detalhes) fica como
foi desenhado. Cada criatura ganha detalhes próprios, sempre em padrões regulares, nunca aleatórios:
- Morangoceratops: as sementes do morango, pontinhos amarelos em quincôncio com uma sombra embaixo de cada um;
- Snakarrot: os sulcos da cenoura, riscos curtos mais escuros em fileiras alternadas, e nervuras nas folhas;
- Pipimentox: o brilho da casca da pimenta, uma faixa clara de cada lado, e a costura da calça.
A pimenta e o morango são desenhados pixel a pixel. Rode com:  python Recursos/monster5/melhorar_texturas.py
"""
import os, sys
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import melhorar_texturas as m4
m4.HERE = HERE   # read the models and originals from (and write the eggs into) this folder
from melhorar_texturas import enhance, glow, egg, mix, mul

RED, SEED, SEED_SHADE = (218, 44, 44), (240, 214, 88), (150, 22, 30)

def seeds(p, s, e, face, rect, base):
    """Strawberry seeds over the red skin: a quincunx, every 4 pixels, each with a darker dimple under it."""
    u, v, w, h = rect
    if base != RED or face == "down": return
    for x in range(u, u + w):
        for y in range(v, v + h):
            if s[x, y][:3] != RED or x in (u, u + w - 1) or y in (v, v + h - 1): continue
            i, j = x - u, y - v
            if (i % 4 == 1 and j % 4 == 1) or (i % 4 == 3 and j % 4 == 3):
                p[x, y] = mix(SEED, mul(p[x, y][:3], 1.0), 0.15) + (255,)
                if y + 1 < v + h - 1 and s[x, y + 1][:3] == RED: p[x, y + 1] = mix(p[x, y + 1][:3], SEED_SHADE, 0.45) + (255,)

ORANGE, ORANGE_D, LEAF = (255, 77, 0), (211, 64, 0), (0, 183, 13)
def carrot(p, s, e, face, rect, base):
    """The carrot's ridges: short darker dashes in alternating rows across its sides; veins on the leaves."""
    u, v, w, h = rect
    if base in (ORANGE, ORANGE_D) and face not in ("up", "down"):
        for x in range(u, u + w):
            for y in range(v, v + h):
                if s[x, y][:3] != base: continue
                i, j = x - u, y - v
                if j % 3 == 1 and (i + (j // 3) * 2) % 5 in (0, 1): p[x, y] = mul(p[x, y][:3], 0.84) + (255,)
    if base == LEAF:
        mid = u + w // 2
        for y in range(v, v + h):
            if s[mid, y][:3] == LEAF: p[mid, y] = mix(p[mid, y][:3], (150, 240, 120), 0.4) + (255,)

PEPPER, SHIRT, PANTS = (198, 0, 0), (255, 255, 255), (32, 30, 93)
def pepper(p, s, e, face, rect, base):
    """The pepper's glossy skin: a light streak down each side; a seam down the trousers."""
    u, v, w, h = rect
    if base == PEPPER and face in ("north", "south", "east", "west") and w >= 3:
        for y in range(v + 1, v + h - 1):
            for x in (u + 1,):
                if s[x, y][:3] == PEPPER: p[x, y] = mix(p[x, y][:3], (255, 150, 140), 0.45) + (255,)
            if w >= 6 and s[u + 2, y][:3] == PEPPER: p[u + 2, y] = mix(p[u + 2, y][:3], (255, 120, 110), 0.2) + (255,)
    if base == PANTS and face in ("east", "west") and w >= 3:
        mid = u + w // 2
        for y in range(v, v + h):
            if s[mid, y][:3] == PANTS: p[mid, y] = mul(p[mid, y][:3], 0.7) + (255,)

def draw(rows, palette, name):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c != ".": p[x, y] = palette[c] + (255,)
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    img.save(os.path.join(HERE, "itens", name + ".png"))

STRAWBERRY = [
    "................",
    "......g..g......",
    "....gGgggGg.....",
    "...gGGgGgGGg....",
    "...oRRgggRRo....",
    "..oRRrRRRrRRo...",
    "..oRyRRyRRyRo...",
    "..oRRRrRRRrRo...",
    "..orRyRRyRRro...",
    "...oRRRrRRRo....",
    "...orRyRRyro....",
    "....oRRRrRo.....",
    ".....orRyro.....",
    "......oRRo......",
    ".......oo.......",
    "................",
]
PEPPER_ROWS = [
    "................",
    "..........gg....",
    ".........gG.....",
    "........gGGg....",
    ".......oRRRRo...",
    "......oRwRRRro..",
    ".....oRwRRRro...",
    "....oRwRRRro....",
    "...oRwRRRro.....",
    "...oRRRRro......",
    "..oRRRRro.......",
    "..oRRRro........",
    "..orRro.........",
    "...oro..........",
    "................",
    "................",
]

if __name__ == "__main__":
    m4.save(enhance("morangoceratops", seeds), "morangoceratops")
    m4.save(enhance("snakarrot", carrot), "snakarrot")
    m4.save(glow(Image.open(os.path.join(HERE, "originais", "snakarrot.png")).convert("RGBA"), lambda c: c == (255, 174, 0), (255, 220, 60)), "snakarrot_glow")
    m4.save(enhance("pipimentox", pepper), "pipimentox")
    m4.save(glow(Image.open(os.path.join(HERE, "originais", "pipimentox.png")).convert("RGBA"), lambda c: c == (0, 0, 0), (255, 140, 30)), "pipimentox_glow")
    egg("snakarrot", (240, 100, 10), (0, 170, 20), lambda x, y: y <= 4 or (y % 3 == 1 and (x + y) % 4 == 0))
    egg("pipimentox", (200, 12, 12), (40, 38, 110), lambda x, y: y >= 10 or (y <= 3 and 6 <= x <= 9))
    egg("morangoceratops", (220, 45, 45), (240, 214, 88), lambda x, y: (x % 4 == 1 and y % 4 == 1) or (x % 4 == 3 and y % 4 == 3))
    draw(STRAWBERRY, {"g": (40, 140, 40), "G": (70, 190, 60), "R": (222, 40, 50), "r": (170, 22, 36), "o": (110, 12, 24), "y": (245, 220, 100)}, "strawberry")
    draw(PEPPER_ROWS, {"g": (40, 110, 30), "G": (80, 170, 60), "R": (210, 20, 16), "r": (150, 8, 8), "o": (95, 4, 4), "w": (255, 140, 120)}, "pepper")
    print("ok")
