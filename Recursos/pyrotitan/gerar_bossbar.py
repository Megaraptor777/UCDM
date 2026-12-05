"""Pyrotitan's boss bar atlas (256x64, the layout read by client/BossBarStyles):
- the frame (210x30, the bar's slot at 14,13 left open): black rock with veins of magma, a horned bull's head in the
  middle and a curled horn at each end;
- the fill (256x8 at v=32, tiles and scrolls): flowing magma, from dark red at the edges to white-yellow in the middle,
  with regular cooler crusts drifting along it;
- the empty slot (182x8 at v=42): cold charcoal with a faint ember line.
Only regular patterns, no noise. Run:  python Recursos/pyrotitan/gerar_bossbar.py  (writes Recursos/bossbar_pyrotitan.png)
"""
import os
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROCK, ROCK_LIGHT, ROCK_DARK, EDGE = (44, 38, 40), (70, 62, 64), (24, 20, 22), (12, 10, 11)
MAGMA = [(110, 14, 8), (190, 40, 12), (245, 110, 25), (255, 190, 60), (255, 240, 170)]
HORN, HORN_TIP = (58, 52, 54), (16, 14, 15)

img = Image.new("RGBA", (256, 64), (0, 0, 0, 0)); p = img.load()
def put(x, y, c):
    if 0 <= x < 256 and 0 <= y < 64: p[x, y] = c + (255,)

# --- the frame: a rock rail above and below the slot (14..195, 13..20) ---
for x in range(10, 200):
    for y in list(range(10, 13)) + list(range(21, 24)):
        c = ROCK
        if y in (10, 23): c = EDGE
        elif y == 11 or y == 21: c = ROCK_LIGHT
        if x % 9 == 0 and y in (11, 12, 21, 22): c = ROCK_DARK        # joints between the stones
        put(x, y, c)
    if x % 18 == 9: put(x, 12, MAGMA[2]); put(x, 22, MAGMA[1])         # magma glowing in the joints
for y in range(13, 21):                                                # the slot's ends
    for x in (11, 12, 13, 196, 197, 198):
        put(x, y, EDGE if x in (11, 198) else ROCK)

# --- the end caps: a rock knob with a horn curling down and outwards ---
def cap(cx, side):
    for y in range(6, 28):
        for x in range(cx - 6, cx + 7):
            dx, dy = x - cx, y - 16.5
            if (dx / 6.5) ** 2 + (dy / 10.5) ** 2 <= 1:
                put(x, y, EDGE if (dx / 6.5) ** 2 + (dy / 10.5) ** 2 > 0.78 else (ROCK_LIGHT if dx * side < -2 else ROCK))
    put(cx, 16, MAGMA[3]); put(cx, 17, MAGMA[2])                       # an ember at its heart
    # the horn: a curl of black, thick at the root and thin at the tip
    path = [(0, -9), (1, -10), (2, -11), (3, -11), (4, -10), (5, -9), (5, -8), (5, -7), (4, -6)]
    for i, (hx, hy) in enumerate(path):
        c = HORN if i < 5 else HORN_TIP
        put(cx + side * hx, 16 + hy, c)
        if i < 5: put(cx + side * hx, 16 + hy + 1, HORN_TIP)
cap(7, -1); cap(202, 1)

# --- the medallion: a red bull's head with black horns and glowing eyes ---
cx = 105
for y in range(2, 31):
    for x in range(cx - 13, cx + 14):
        dx, dy = x - cx, y - 16
        if (dx / 11) ** 2 + (dy / 13) ** 2 <= 1:
            r = (dx / 11) ** 2 + (dy / 13) ** 2
            c = EDGE if r > 0.82 else ROCK if r > 0.62 else (150, 30, 24)
            put(x, y, c)
for y in range(8, 26):                                                  # the face, narrowing to the snout
    half = 6 if y < 18 else 6 - (y - 18) // 2
    for x in range(cx - half, cx + half + 1):
        put(x, y, (200, 46, 36) if abs(x - cx) < half else (128, 24, 22))
for x in range(cx - 4, cx + 5): put(x, 23, (128, 24, 22)); put(x, 24, (110, 20, 18))
for x in (cx - 2, cx + 2): put(x, 23, (36, 10, 10))                    # nostrils
for x in (cx - 4, cx - 3, cx + 3, cx + 4): put(x, 13, MAGMA[4]); put(x, 14, MAGMA[3])   # the eyes
for x in range(cx - 5, cx + 6): put(x, 11, (110, 20, 18))              # the scowl
for side in (-1, 1):                                                    # the horns, out then curled down
    horn = [(7, 7), (8, 6), (9, 5), (10, 4), (11, 4), (12, 4), (13, 4), (14, 5), (15, 6), (16, 7), (16, 8), (16, 9), (15, 10), (14, 11)]
    for i, (hx, hy) in enumerate(horn):
        put(cx + side * hx, hy, HORN if i < 9 else HORN_TIP)
        if i < 9: put(cx + side * hx, hy + 1, HORN); put(cx + side * hx, hy + 2, HORN_TIP)

# --- the fill (v 32..39): flowing magma that tiles every 256 px ---
for x in range(256):
    for y in range(8):
        c = MAGMA[[0, 1, 2, 3, 4, 3, 2, 1][y]]
        k = x % 32
        if k in (0, 1) and y not in (0, 7): c = MAGMA[1]                 # a cooler crust drifting along
        elif k == 16 and 2 <= y <= 5: c = MAGMA[2]
        put(x, 32 + y, c)

# --- the empty slot (v 42..49) ---
for x in range(182):
    for y in range(8):
        c = (26, 22, 24) if y not in (0, 7) else (14, 12, 13)
        if y == 4 and x % 6 < 3: c = (70, 24, 14)                       # the last embers of a dying fire
        put(x, 42 + y, c)

img.save(os.path.join(HERE, "..", "bossbar_pyrotitan.png"))
img.resize((768, 192), Image.NEAREST).save(os.path.join(HERE, "_preview_bossbar.png"))
print("ok")
