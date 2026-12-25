"""Monster Update III: melhora as texturas originais dos seis mobs (Recursos/monster3/originais) sem mover nenhuma UV.

Para cada face de cada cubo (lida do .bbmodel), a cor dominante da face é tratada como o "material" daquela parte e
recebe sombreamento (luz de cima, bordas mais escuras) e o padrão do bicho: casca de doce brilhante no MM, pelo e
membrana com veias no Flighter, camuflagem de folhas no Arvoris, pelo negro com brilho arroxeado e ossos de marfim no
Arkarnis, casca de banana com nervuras e pintas no Bananossauro e contrassombreamento de tubarão no Terrashark. Os
pixels que fogem da cor dominante (olhos, dentes, desenhos) são preservados. Gera também as texturas de brilho
(olhos) usadas pelos renderizadores.

Rode com:  python Recursos/monster3/melhorar_texturas.py
O resultado é sempre o mesmo (o ruído é calculado a partir da posição do pixel).
"""
import colorsys, json, math, os
from collections import Counter
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ORIG = os.path.join(HERE, 'originais')
MODELS = os.path.join(HERE, 'modelos')
OUT = HERE


def h(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def smooth(x, y, cell, seed):
    gx, gy = x / cell, y / cell
    x0, y0 = math.floor(gx), math.floor(gy)
    fx, fy = gx - x0, gy - y0
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    a, b = h(x0, y0, seed), h(x0 + 1, y0, seed)
    c, d = h(x0, y0 + 1, seed), h(x0 + 1, y0 + 1, seed)
    return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy


def clamp(v): return max(0, min(255, int(round(v))))
def mul(c, k): return tuple(clamp(v * k) for v in c[:3])
def mix(a, b, t): return tuple(clamp(a[i] + (b[i] - a[i]) * t) for i in range(3))
def dist(a, b): return math.sqrt(sum((a[i] - b[i]) ** 2 for i in range(3)))
def lum(c): return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def faces(model_path, scale):
    """(direction, x0, y0, x1, y1) in texture pixels for every face of every cube."""
    m = json.load(open(model_path, encoding='utf-8'))
    out = []
    for e in m['elements']:
        for d, f in e['faces'].items():
            u0, v0, u1, v1 = f['uv']
            x0, x1 = sorted((u0, u1)); y0, y1 = sorted((v0, v1))
            x0, y0, x1, y1 = int(x0 * scale), int(y0 * scale), int(math.ceil(x1 * scale)), int(math.ceil(y1 * scale))
            if x1 > x0 and y1 > y0: out.append((d, x0, y0, x1, y1))
    return out


def process(name, model_file, material, glow=None, force=None):
    src = Image.open(os.path.join(ORIG, name + '.png')).convert('RGBA')
    m = json.load(open(os.path.join(MODELS, model_file), encoding='utf-8'))
    scale = src.width / m['resolution']['width']
    out = src.copy()
    glow_img = Image.new('RGBA', src.size, (0, 0, 0, 0))
    done = set()
    for d, x0, y0, x1, y1 in faces(os.path.join(MODELS, model_file), scale):
        px = [src.getpixel((x, y)) for y in range(y0, y1) for x in range(x0, x1) if src.getpixel((x, y))[3] > 0]
        if not px: continue
        base = Counter(p[:3] for p in px).most_common(1)[0][0]
        w, hgt = x1 - x0, y1 - y0
        for y in range(y0, y1):
            for x in range(x0, x1):
                if (x, y) in done: continue
                p = src.getpixel((x, y))
                if p[3] == 0: continue
                done.add((x, y))
                u, v = (x - x0 + 0.5) / w, (y - y0 + 0.5) / hgt
                edge = x in (x0, x1 - 1) or y in (y0, y1 - 1)
                if dist(p, base) < 46 or force and force(d, w, hgt, base):
                    c = material(p[:3], base, d, u, v, x, y, w, hgt)
                    shade = 1.0
                    if d not in ('up', 'down'): shade *= 1.07 - 0.16 * v
                    if edge and min(w, hgt) > 2: shade *= 0.9
                    out.putpixel((x, y), mul(c, shade) + (p[3],))
                else:
                    out.putpixel((x, y), p)
                if glow:
                    g = glow(p[:3])
                    if g: glow_img.putpixel((x, y), g + (255,))
    out.save(os.path.join(OUT, name + '.png'))
    if glow: glow_img.save(os.path.join(OUT, name + '_glow.png'))
    print(name, 'ok')


# --- materials -------------------------------------------------------------------------------------------------
def mm(c, base, d, u, v, x, y, w, hgt):
    if lum(base) > 200:                                    # white gloves and shoes: soft cloth
        return mix(c, (214, 218, 228), 0.25 * v + 0.1 * smooth(x, y, 3, 1))
    shell = mix(c, (255, 120, 120), max(0, 0.42 - math.hypot(u - 0.3, v - 0.25)) * 1.1)   # glossy highlight up and left
    if d not in ('up', 'down') and 0.12 < u < 0.3 and 0.1 < v < 0.24: shell = mix(shell, (255, 236, 236), 0.6)
    return mul(shell, 0.97 + 0.04 * h(x, y, 2))


def flighter(c, base, d, u, v, x, y, w, hgt):
    if hgt <= 2 or w <= 2:                                 # the thin edges of the wing plates
        return mul(c, 0.8)
    if wing(d, w, hgt, base):
        # Wing membrane (the wide faces of the wing plates): dark leather crossed by the long finger bones.
        mem = mix((112, 62, 66), (70, 38, 48), v * 0.6)
        if any(abs(v - k - u * 0.06) < 0.035 for k in (0.18, 0.46, 0.74)): mem = (186, 140, 120)
        return mul(mem, 0.92 + 0.12 * smooth(x, y, 3, 3))
    fur = 0.88 + 0.18 * smooth(x, y, 2, 4) - (0.1 if h(x, y, 5) > 0.86 else 0)   # soft fur with a few dark strands
    return mul(mix(c, (110, 66, 58), 0.15), fur)


LEAF_D, LEAF_M, LEAF_L, LEAF_Y = (24, 66, 30), (44, 104, 42), (88, 150, 62), (152, 180, 82)
def arvoris(c, base, d, u, v, x, y, w, hgt):
    if base[0] > base[1] * 0.9:                            # brown: bark-like hide on the limbs
        groove = 0.82 if h(x, y // 3, 6) > 0.8 else 1.0
        return mul(mix(c, (96, 70, 40), 0.25), groove * (0.92 + 0.12 * smooth(x, y, 2, 7)))
    n = smooth(x, y, 3, 8) * 0.7 + smooth(x, y, 6, 9) * 0.3   # camouflage dapple
    col = LEAF_D if n < 0.33 else LEAF_M if n < 0.62 else LEAF_L
    if h(x, y, 10) > 0.94: col = LEAF_Y                    # sunlit leaf tips
    return mix(col, c, 0.25)


def arkarnis(c, base, d, u, v, x, y, w, hgt):
    if lum(base) > 180:                                    # bones: ivory with cracks
        bone = mix(c, (226, 214, 188), 0.55)
        if h(x, y, 11) > 0.93: bone = mul(bone, 0.72)
        return mul(bone, 0.9 + 0.12 * smooth(x, y, 2, 12))
    fur = 18 + 26 * smooth(x, y // 2, 2, 13) + 14 * h(x, y, 14)
    sheen = max(0, 0.5 - v) * 22                           # a cold violet sheen on the upper fur
    return (clamp(fur + sheen * 0.7), clamp(fur * 0.9), clamp(fur * 1.15 + sheen))


def bananosaurus(c, base, d, u, v, x, y, w, hgt):
    if lum(base) < 60:                                     # dark claws and stripes stay dark, slightly warmer
        return mix(c, (60, 40, 20), 0.3)
    peel = mix(c, (238, 204, 56), 0.35)
    ridge = (x if d in ('up', 'down') else y) % 4 == 0     # long ridges like a banana's
    if ridge: peel = mul(peel, 0.86)
    spot = smooth(x, y, 2, 15) > 0.78 and h(x, y, 16) > 0.35
    if spot: peel = mix(peel, (112, 72, 28), 0.75)         # ripe sugar spots
    if v > 0.82 and d not in ('up', 'down'): peel = mix(peel, (190, 150, 50), 0.4)
    return mul(peel, 0.94 + 0.1 * smooth(x, y, 3, 17))


def terrashark(c, base, d, u, v, x, y, w, hgt):
    if lum(base) < 120 or base[0] < 40 and base[2] > base[1]:   # gills, dark fin tips: keep
        return c
    top, side_low, belly = (58, 98, 128), (150, 186, 204), (232, 240, 244)
    if d == 'up': col = top
    elif d == 'down': col = belly
    else: col = mix(top, side_low, min(1, v * 1.25)) if v < 0.78 else mix(side_low, belly, (v - 0.78) / 0.22)
    speck = h(x, y, 18)
    if speck > 0.9: col = mul(col, 0.85)
    elif speck < 0.06: col = mul(col, 1.1)
    return mul(mix(col, c, 0.15), 0.95 + 0.08 * smooth(x, y, 4, 19))


def wing(d, w, hgt, base):
    return d in ('up', 'down') and w >= 10 and hgt >= 10 and base[0] > 90 and lum(base) < 150


def red_eyes(c):
    return (255, 60, 50) if c[0] > 180 and c[1] < 70 and c[2] < 70 else None
def orange_eyes(c):
    return (255, 170, 40) if c[0] > 200 and 100 < c[1] < 190 and c[2] < 80 else None
def flighter_eyes(c):
    return (255, 70, 60) if c[0] > 150 and c[1] < 60 and c[2] < 60 else None


def flighter_legs():
    """The Flighter's legs (added in the Java model, at UV 0,108 and 10,108, a part of the texture the author left
    empty): thighs in the body's reddish brown with a darker band every other row, and dark feet with three ivory
    claws in front. Regular patterns, no noise."""
    path = os.path.join(OUT, 'flighter.png')
    img = Image.open(path).convert('RGBA')
    fur, band, top, foot, sole, claw = (104, 56, 52), (84, 44, 42), (118, 66, 60), (66, 40, 40), (52, 32, 32), (214, 204, 182)
    for x in range(0, 8):                              # thigh: 2 x 5 x 2 box
        for y in range(108, 115):
            if y < 110 and not 2 <= x < 6: continue    # only the top and bottom faces sit in the first two rows
            img.putpixel((x, y), (top if y < 110 else band if y % 2 == 1 else fur) + (255,))
    for x in range(10, 24):                            # foot: 3 x 1 x 4 box
        for y in range(108, 113):
            if y < 112 and not 14 <= x < 20: continue
            c = sole if 17 <= x < 20 and y < 112 else foot
            if y < 112 and x in (14, 16) and y >= 109: c = mix(foot, claw, 0.3)    # toe ridges on top
            img.putpixel((x, y), c + (255,))
    for x in (14, 16):                                 # the claws, on the front face
        img.putpixel((x, 112), claw + (255,))
    img.save(path)
    print('flighter (pernas) ok')


def mm_asleep():
    """0.68.0: the same candy with its eyes shut, two black lines where they were (the face starts at 8, 8)."""
    img = Image.open(os.path.join(OUT, 'mm.png')).convert('RGBA')
    for left in (3, 9):
        for x in (left, left + 1):
            img.putpixel((8 + x, 8 + 3), img.getpixel((8 + x, 8 + 5)))
            img.putpixel((8 + x, 8 + 4), (0, 0, 0, 255))
    img.save(os.path.join(OUT, 'mm_asleep.png'))


if __name__ == '__main__':
    process('mm', 'mm.bbmodel', mm)
    mm_asleep()
    process('flighter', 'Flighter.bbmodel', flighter, flighter_eyes, wing)
    flighter_legs()
    process('arvoris', 'arvoris.bbmodel', arvoris, orange_eyes)
    process('arkarnis', 'arkarnis.bbmodel', arkarnis, red_eyes)
    process('bananosaurus', 'bananosaurus.bbmodel', bananosaurus)
    process('terrashark', 'Terrashark.bbmodel', terrashark)
