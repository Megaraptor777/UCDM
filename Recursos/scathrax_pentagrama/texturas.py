"""Texturas do ritual de Scathrax (0.35.0): a Adaga Ritualistica e a poca / pentagramas de sangue.
Tudo desenhado aqui, pixel a pixel, sem ruido. Gera os PNGs nesta pasta; o build.gradle os copia."""
import math, os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))

# ---------------------------------------------------------------- adaga (16x16, lamina para cima a direita)
OUT, BL_W, BL_L, BL_M, BL_D = (34, 30, 38), (246, 246, 250), (206, 210, 218), (156, 160, 172), (104, 108, 120)
IRON, IRON_D, RED, RED_D, GRIP = (186, 186, 196), (122, 122, 134), (214, 28, 38), (128, 10, 20), (46, 26, 28)
dagger = Image.new("RGBA", (16, 16))
def dagger_pixel(x, y):
    a, p = x - y, x + y            # a: ao longo da lamina; p: atravessando
    if 0 < a <= 12 and p in (15, 16):
        if a == 12: return BL_W if p == 16 else None
        return (BL_W if a >= 9 else BL_L) if p == 15 else BL_M
    if 0 < a <= 10 and p == 17: return BL_D
    if 0 < a <= 10 and p == 14: return BL_L
    if a in (-1, 0) and 11 <= p <= 20:           # guarda ornamentada, gema vermelha no meio
        if p in (15, 16): return RED
        if p in (11, 20): return RED_D
        return IRON if a == 0 else IRON_D
    if -6 <= a <= -2 and p in (15, 16):          # cabo enrolado em couro vermelho
        return RED if a % 2 == 0 else GRIP
    if a in (-8, -7) and 14 <= p <= 17:          # pomo com gema
        return RED if p in (15, 16) and a == -7 else (IRON if a == -7 else IRON_D)
    return None
for y in range(16):
    for x in range(16):
        c = dagger_pixel(x, y)
        if c: dagger.putpixel((x, y), c + (255,))
solid = [[dagger.getpixel((x, y))[3] > 0 for x in range(16)] for y in range(16)]
for y in range(16):
    for x in range(16):
        if not solid[y][x] and any(0 <= x + dx < 16 and 0 <= y + dy < 16 and solid[y + dy][x + dx] for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            dagger.putpixel((x, y), OUT + (255,))
dagger.save(os.path.join(HERE, "ritual_dagger.png"))

# ---------------------------------------------------------------- poca de sangue (16x16)
EDGE, BASE, MID, SHINE = (92, 4, 12), (128, 8, 20), (160, 16, 28), (214, 60, 66)
def inside(x, y):
    """Uma mancha organica: raio que ondula com o angulo."""
    dx, dy = x + 0.5 - 8, y + 0.5 - 8
    t = math.atan2(dy, dx)
    return math.hypot(dx, dy) <= 5.4 + 1.2 * math.sin(3 * t) + 0.7 * math.cos(5 * t + 1)
puddle = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        if not inside(x, y): continue
        edge = any(not inside(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
        puddle.putpixel((x, y), (EDGE if edge else MID if math.hypot(x - 8, y - 8.5) < 2.6 else BASE) + (255,))
for x, y in ((6, 6), (7, 6), (6, 7), (11, 9)):
    puddle.putpixel((x, y), SHINE + (255,))
puddle.save(os.path.join(HERE, "blood_sigil_puddle.png"))

# ---------------------------------------------------------------- pentagramas
def pentagram(size, radius, ring, line, colors):
    """Circulo e estrela de cinco pontas (ponta para o norte), linhas com borda mais escura."""
    core, rim = colors
    c = size / 2
    pts = [(c + radius * math.cos(math.radians(-90 + 72 * k)), c + radius * math.sin(math.radians(-90 + 72 * k))) for k in range(5)]
    segs = [(pts[k], pts[(k + 2) % 5]) for k in range(5)]
    def seg_dist(px, py, a, b):
        ax, ay = a; bx, by = b; dx, dy = bx - ax, by - ay
        t = max(0, min(1, ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)))
        return math.hypot(px - ax - t * dx, py - ay - t * dy)
    im = Image.new("RGBA", (size, size))
    for y in range(size):
        for x in range(size):
            px, py = x + 0.5, y + 0.5
            d = min([abs(math.hypot(px - c, py - c) - radius)] + [seg_dist(px, py, a, b) for a, b in segs])
            if d <= line / 2: im.putpixel((x, y), core + (255,))
            elif d <= line / 2 + ring: im.putpixel((x, y), rim + (255,))
    return im
RED_LINES, BLACK_LINES = ((196, 14, 26), (112, 4, 14)), ((34, 6, 12), (10, 0, 4))
small = pentagram(16, 7.0, 0, 1.15, ((228, 44, 54), (228, 44, 54)))
base = Image.new("RGBA", (16, 16))
for y in range(16):
    for x in range(16):
        if math.hypot(x + 0.5 - 8, y + 0.5 - 8) <= 7.6: base.putpixel((x, y), EDGE + (255,))
base.alpha_composite(small)
base.save(os.path.join(HERE, "blood_sigil_pentagram.png"))
for name, colors in (("great", RED_LINES), ("great_black", BLACK_LINES)):
    big = pentagram(48, 21.5, 0.6, 1.7, colors)
    for row in range(3):
        for col in range(3):
            big.crop((col * 16, row * 16, col * 16 + 16, row * 16 + 16)).save(os.path.join(HERE, f"blood_sigil_{name}_{col + row * 3}.png"))
    big.save(os.path.join(HERE, f"_preview_{name}.png"))
print("ok")
