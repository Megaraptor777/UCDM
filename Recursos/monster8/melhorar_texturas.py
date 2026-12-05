"""Monster Update VIII (Mesozoic): melhora as texturas originais (Recursos/monster8/originais, tiradas dos .bbmodel do
autor) sem mover nenhuma UV e sem ruído, e gera as camadas de brilho, os ovos geradores e os itens.

Ao contrário das outras atualizações, as texturas do Shogalla e do Ulliemurus já vêm com degradês pintados pelo autor,
então o sombreamento aqui é multiplicativo: cada face de cada cubo (UV em caixa) fica um pouco mais clara no topo e
mais escura na base, com um leve degradê vertical e as bordas mais escuras, sem apagar as cores que já estavam lá.
Olhos, dentes, cristas neon e linhas pretas ficam como foram desenhados. Depois, um detalhe regular por criatura:
- Sauronyx (verde e o enferrujado): escamas miúdas em fileiras alternadas;
- Shogalla: faixas de escamas horizontais nas laterais;
- Stegas: escamas em xadrez no verde e veios mais claros nas placas vermelhas;
- Ulliemurus: só o sombreamento (as listras já são do autor).
A crista e os olhos do Sauronyx brilham no escuro (verdes no comum, laranja e vermelhos no enferrujado), e os olhos do
Shogalla também.

Itens e extras (desenhados aqui, pixel a pixel): escamas de Sauronyx, Shogalla e Ulliemurus, o dente de Sauronyx, o
fragmento de placa de Stegas. Com o .jar de recursos do Minecraft (assets da Mojang), também gera o espinho do Stegas
(a flecha do jogo recolorida em vermelho) e o ícone do veneno termojurássico (o ícone do veneno recolorido em laranja).
Rode com:  python Recursos/monster8/melhorar_texturas.py <minecraft resources jar>
"""
import io, json, os, sys, zipfile
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, "..", "monster4"))
import melhorar_texturas as m4
m4.HERE = HERE
from melhorar_texturas import faces, mix, mul, egg, glow

SHADE = {"up": 1.1, "down": 0.74, "north": 1.0, "south": 0.95, "east": 0.9, "west": 0.9}

def special(c):
    """Pixels drawn on purpose: black lines, white teeth and eyes, pure neon or red colours."""
    return c == (0, 0, 0) or c == (255, 255, 255) or max(c) == 255

def enhance(model, texture, detail=None):
    d = json.load(open(os.path.join(HERE, "modelos", model + ".bbmodel"), encoding="utf-8"))
    src = Image.open(os.path.join(HERE, "originais", texture + ".png")).convert("RGBA")
    out = src.copy(); p, s = out.load(), src.load()
    W, H = src.size
    k = W // d["resolution"]["width"]   # the Sauronyx's texture has two pixels per UV unit
    done = set()
    for e in d["elements"]:
        if "uv_offset" not in e: e = dict(e, uv_offset=[0, 0])
        for face, (u, v, w, h) in faces(e).items():
            u, v, w, h = u * k, v * k, w * k, h * k
            if w <= 0 or h <= 0 or (u, v, w, h) in done: continue
            done.add((u, v, w, h))
            for x in range(u, min(u + w, W)):
                for y in range(v, min(v + h, H)):
                    c = s[x, y]
                    if c[3] == 0 or special(c[:3]): continue
                    t = (y - v) / max(1, h - 1)
                    f = SHADE[face] * (1.06 - 0.12 * t if face not in ("up", "down") else 1)
                    if x < u + k or x >= u + w - k or y < v + k or y >= v + h - k: f *= 0.88
                    p[x, y] = mul(c[:3], f) + (255,)
            if detail: detail(p, s, face, (u, v, w, h), k)
    return out

def pattern(bases, test, apply, faces_=("north", "south", "east", "west", "up")):
    def detail(p, s, face, rect, k):
        u, v, w, h = rect
        if face not in faces_: return
        for x in range(u, u + w):
            for y in range(v, v + h):
                if s[x, y][:3] in bases and test((x - u) // k if k > 1 else x - u, (y - v) // k if k > 1 else y - v, x - u, y - v):
                    p[x, y] = apply(p[x, y][:3]) + (255,)
    return detail

# Sauronyx: little scales, one per texel corner in staggered rows (half a texel, so finer than the drawing itself).
def raptor_scales(base):
    return pattern((base,), lambda i, j, px, py: px % 2 == 0 and py % 2 == 0 and (i + (j % 2) * 2) % 4 == 0, lambda c: mul(c, 0.84))
# Shogalla: bands of scales across its sides, every fourth row a darker seam.
shogalla_bands = pattern(((91, 30, 30), (111, 36, 36)), lambda i, j, px, py: j % 4 == 3, lambda c: mul(c, 0.86), faces_=("north", "south", "east", "west"))
# Stegas: scales in a checker on the green, and lighter veins along the red plates.
def stegas_detail(p, s, face, rect, k):
    u, v, w, h = rect
    for x in range(u, u + w):
        for y in range(v, v + h):
            c, i, j = s[x, y][:3], x - u, y - v
            if c == (31, 186, 46) and face != "down" and i % 3 == 1 and j % 3 == 1 and ((i // 3) + (j // 3)) % 2 == 0: p[x, y] = mul(p[x, y][:3], 0.82) + (255,)
            elif c == (187, 51, 51) and i % 3 == 1: p[x, y] = mix(p[x, y][:3], (235, 120, 110), 0.35) + (255,)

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
TOOTH = [
    "................",
    "........oo......",
    ".......oLWo.....",
    ".......oLWWo....",
    "......oLWWWo....",
    "......oLWWWo....",
    ".....oLWWWWo....",
    ".....oLWWWGo....",
    "....oLWWWWGo....",
    "....oLWWWGo.....",
    "...oLWWWWGo.....",
    "...oLWWWGo......",
    "...oWWWGGo......",
    "....oGGGo.......",
    ".....ooo........",
    "................",
]
PLATE = [
    "................",
    ".......oo.......",
    "......oLLo......",
    "......oLRo......",
    ".....oLRRRo.....",
    ".....oLRDRo.....",
    "....oLRRDRRo....",
    "....oLRRDRRo....",
    "...oLRRRDRRRo...",
    "...oLRRRDRRRo...",
    "..oLRRRRDRRRRo..",
    "..oRRRRRDRRRRo..",
    "..oooooooooooo..",
    "................",
    "................",
    "................",
]

def recolour(img, ramp):
    """Every pixel of a vanilla texture repainted along a colour ramp, by its own brightness (no noise)."""
    out = img.convert("RGBA"); p = out.load()
    for x in range(out.size[0]):
        for y in range(out.size[1]):
            r, g, b, a = p[x, y]
            if a == 0: continue
            t = max(r, g, b) / 255
            for (t0, c0), (t1, c1) in zip(ramp, ramp[1:]):
                if t <= t1:
                    p[x, y] = mix(c0, c1, (t - t0) / max(1e-6, t1 - t0)) + (a,); break
    return out

if __name__ == "__main__":
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    def orig(n): return Image.open(os.path.join(HERE, "originais", n + ".png")).convert("RGBA")
    m4.save(enhance("sauronyx", "sauronyx", raptor_scales((74, 142, 74))), "sauronyx")
    m4.save(glow(orig("sauronyx"), lambda c: c == (0, 255, 0), (120, 255, 120)), "sauronyx_glow")
    m4.save(enhance("sauronyx", "rustedonyx", raptor_scales((88, 56, 40))), "sauronyx_rusted")
    m4.save(glow(orig("rustedonyx"), lambda c: c in ((255, 85, 0), (255, 0, 0))), "sauronyx_rusted_glow")
    m4.save(enhance("shogalla", "shogalla", shogalla_bands), "shogalla")
    m4.save(glow(orig("shogalla"), lambda c: c[0] >= 200 and c[1] < 80 and c[2] < 80, (255, 70, 40)), "shogalla_glow")
    m4.save(enhance("stegas", "stegas", stegas_detail), "stegas")
    m4.save(enhance("ulliemurus", "ulliemurus"), "ulliemurus")
    egg("sauronyx", (74, 142, 74), (0, 230, 0), lambda x, y: (x + 2 * y) % 5 == 0)
    egg("shogalla", (111, 36, 36), (30, 14, 14), lambda x, y: y % 4 == 3)
    egg("stegas", (31, 186, 46), (187, 51, 51), lambda x, y: x % 4 == 1 and y % 3 == 0)
    egg("ulliemurus", (126, 69, 0), (84, 46, 0), lambda x, y: (x + y) % 4 == 0)
    item(SCALE, {"o": (34, 70, 34), "G": (74, 142, 74), "L": (130, 210, 130), "d": (50, 105, 50)}, "sauronyx_scale")
    item(SCALE, {"o": (40, 10, 10), "G": (111, 36, 36), "L": (170, 80, 70), "d": (80, 24, 24)}, "shogalla_scale")
    item(SCALE, {"o": (60, 32, 0), "G": (126, 69, 0), "L": (190, 130, 60), "d": (96, 52, 0)}, "ulliemurus_scale")
    item(TOOTH, {"o": (60, 52, 40), "W": (240, 236, 220), "L": (255, 255, 250), "G": (150, 200, 90)}, "sauronyx_tooth")
    item(PLATE, {"o": (90, 20, 20), "R": (187, 51, 51), "L": (235, 120, 110), "D": (140, 34, 34)}, "stegas_plate_fragment")
    if len(sys.argv) > 1:
        jar = zipfile.ZipFile(sys.argv[1])
        def vanilla(path): return Image.open(io.BytesIO(jar.read("assets/minecraft/textures/" + path + ".png")))
        spike = recolour(vanilla("entity/projectiles/arrow"), [(0, (40, 6, 6)), (0.45, (140, 24, 24)), (0.75, (200, 56, 50)), (1, (250, 150, 140))])
        spike.save(os.path.join(HERE, "stegas_spike.png"))
        icon = recolour(vanilla("mob_effect/poison"), [(0, (50, 14, 0)), (0.4, (170, 60, 10)), (0.75, (240, 120, 30)), (1, (255, 220, 120))])
        os.makedirs(os.path.join(HERE, "efeito"), exist_ok=True)
        icon.save(os.path.join(HERE, "efeito", "thermojurassic_venom.png"))
    print("ok")
