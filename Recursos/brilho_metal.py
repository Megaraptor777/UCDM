"""Polished-metal palettes for the textures built on Minecraft's netherite ones (adamantite, platinum, titanium), so
they read as metals of their own and not as netherite painted over.

The netherite shading is kept (the shape, every pixel's place in the light), but its colours are not tinted: each
texture's brightness is stretched to its full range and then snapped to a hand-made palette of seven tones, like
pixel art: a very dark outline, deep saturated shadows, vivid middle tones, bright lights and an almost-white glint.
The hue drifts a little toward the light, the way lit metal does. The seven saturation/value steps (and the hue drift)
are measured from the purple palette the author used as the reference.
Everything here is deterministic.
"""
import colorsys

# (hue drift, saturation, value) of each tone, outline first, glint last
STEPS = [(0.000, 0.79, 0.15), (0.002, 0.79, 0.35), (0.005, 0.74, 0.55), (0.009, 0.66, 0.76),
         (0.009, 0.59, 0.84), (0.017, 0.46, 0.94), (0.089, 0.16, 1.00)]
# where each tone starts, in the stretched brightness of the texture (0 darkest, 1 brightest)
BOUNDS = [0.10, 0.28, 0.44, 0.60, 0.76, 0.93]


def palette(hue, drift=1.0, saturation=1.0, value=1.0):
    """The seven tones of a metal of this hue; ``drift`` scales how far the lights lean in hue, ``saturation`` and
    ``value`` scale every tone's (a deeper, darker metal; a greyer one). The glint keeps its brightness."""
    tones = []
    for i, (d, s, v) in enumerate(STEPS):
        last = i == len(STEPS) - 1
        r, g, b = colorsys.hsv_to_rgb((hue + d * drift) % 1.0, min(1.0, s * saturation), v if last else min(1.0, v * value))
        tones.append((round(r * 255), round(g * 255), round(b * 255)))
    return tones


def _lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def repaint(im, tones, metal=None, lift=0.0):
    """A copy of ``im`` with every metal pixel (``metal(x, y)``; default every opaque one) snapped to ``tones`` by its
    stretched brightness. ``lift`` brightens the result (for a block face, which should not be mostly shadow)."""
    out = im.copy()
    px, op = im.load(), out.load()
    w, h = im.size
    cells = [(x, y) for x in range(w) for y in range(h) if px[x, y][3] and (metal is None or metal(x, y))]
    if not cells:
        return out
    values = [_lum(px[x, y]) for x, y in cells]
    low, high = min(values), max(values)
    span = max(1e-6, high - low)
    for (x, y), value in zip(cells, values):
        t = min(1.0, (value - low) / span + lift)
        step = sum(1 for bound in BOUNDS if t >= bound)
        op[x, y] = tones[step] + (px[x, y][3],)
    return out
