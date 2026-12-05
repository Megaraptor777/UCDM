"""Monster Update IV: melhora as texturas originais (Recursos/monster4/originais) sem mover nenhuma UV e sem ruído, e
gera as camadas de brilho e os ovos geradores.

Face por face de cada cubo (UV em caixa), a cor base lisa ganha sombreamento por face (topo mais claro, base mais
escura), um leve degradê vertical e bordas mais escuras; o que foge da cor base (olhos, bocas, linhas) fica como foi
desenhado. Depois cada criatura recebe detalhes próprios, sempre em padrões regulares, nunca aleatórios.
Rode com:  python Recursos/monster4/melhorar_texturas.py
"""
import json, math, os
from collections import Counter
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SHADE = {"up": 1.12, "down": 0.72, "north": 1.0, "south": 0.94, "east": 0.88, "west": 0.88}

def clamp(c): return tuple(max(0, min(255, int(round(v)))) for v in c)
def mul(c, k): return clamp((c[0] * k, c[1] * k, c[2] * k))
def mix(a, b, t): return clamp(tuple(a[i] + (b[i] - a[i]) * t for i in range(3)))
def dist(a, b): return math.sqrt(sum((a[i] - b[i]) ** 2 for i in range(3)))

def faces(e):
    frm, to = e["from"], e["to"]
    w, h, d = (int(round(abs(to[i] - frm[i]))) for i in range(3))
    u, v = e.get("uv_offset", [0, 0])
    return {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "east": (u, v + d, d, h), "north": (u + d, v + d, w, h),
            "west": (u + d + w, v + d, d, h), "south": (u + 2 * d + w, v + d, w, h)}

def enhance(name, detail=None, keep=60):
    d = json.load(open(os.path.join(HERE, "modelos", name + ".bbmodel"), encoding="utf-8"))
    src = Image.open(os.path.join(HERE, "originais", name + ".png")).convert("RGBA")
    out = src.copy(); p, s = out.load(), src.load()
    W, H = src.size
    done = set()
    for e in d["elements"]:
        for face, (u, v, w, h) in faces(e).items():
            if w <= 0 or h <= 0 or (u, v, w, h) in done: continue
            done.add((u, v, w, h))
            px = [s[x, y][:3] for x in range(u, min(u + w, W)) for y in range(v, min(v + h, H)) if s[x, y][3] > 0]
            if not px: continue
            base = Counter(px).most_common(1)[0][0]
            for x in range(u, min(u + w, W)):
                for y in range(v, min(v + h, H)):
                    c = s[x, y]
                    if c[3] == 0 or dist(c[:3], base) > keep: continue
                    t = (y - v) / max(1, h - 1)
                    k = SHADE[face] * (1.06 - 0.14 * t if face not in ("up", "down") else 1)
                    if x in (u, u + w - 1) or y in (v, v + h - 1): k *= 0.86
                    p[x, y] = mul(base, k) + (255,)
            if detail: detail(p, s, e, face, (u, v, w, h), base)
    return out

def save(img, name): img.save(os.path.join(HERE, name + ".png"))

def glow(img, test, colour=None):
    g = Image.new("RGBA", img.size, (0, 0, 0, 0)); gp = g.load(); p = img.load()
    for x in range(img.size[0]):
        for y in range(img.size[1]):
            c = p[x, y]
            if c[3] and test(c[:3]): gp[x, y] = (colour or clamp((c[0] * 1.2 + 30, c[1] * 1.2 + 30, c[2] * 1.2 + 30))) + (255,)
    return g

# --- Applenite: a glossy apple. A soft highlight near the top of each side, the shine of the skin. ---
def apple(p, s, e, face, rect, base):
    u, v, w, h = rect
    if base != (255, 0, 0) or face in ("down",): return
    for x in range(u, u + w):
        for y in range(v, v + h):
            if s[x, y][:3] != (255, 0, 0): continue
            i, j = x - u, y - v
            if face == "up" or (1 <= i <= 2 and 1 <= j <= 3): p[x, y] = mix(p[x, y][:3], (255, 170, 160), 0.45 if face != "up" else 0.15) + (255,)
            elif j >= h - 2: p[x, y] = mix(p[x, y][:3], (120, 10, 10), 0.35)  + (255,)   # darker toward the bottom, where it rests

# --- Beterabix: the rings of a beetroot, faint darker bands across its sides. ---
def beet(p, s, e, face, rect, base):
    u, v, w, h = rect
    if base != (71, 12, 52) or face in ("up", "down"): return
    for x in range(u, u + w):
        for y in range(v, v + h):
            if s[x, y][:3] == base and (y - v) % 4 == 2: p[x, y] = mul(p[x, y][:3], 0.82) + (255,)

# --- Killer Kazuo: coarse red fur, short darker strands in a regular staggered pattern, a lighter chest. ---
def fur(p, s, e, face, rect, base):
    u, v, w, h = rect
    if base not in ((81, 0, 0), (61, 0, 0)): return
    for x in range(u, u + w):
        for y in range(v, v + h):
            if s[x, y][:3] != base: continue
            i, j = x - u, y - v
            if (i + 2 * (j // 2)) % 4 == 0 and j % 2 == 0: p[x, y] = mul(p[x, y][:3], 0.8) + (255,)
            elif (i + 2 * (j // 2)) % 4 == 2 and j % 2 == 1: p[x, y] = mul(p[x, y][:3], 1.12) + (255,)

# --- Giga Lurker: the Grim Lurker's dark-green hide, with plates: a darker seam every few pixels along its length. ---
def plates(p, s, e, face, rect, base):
    u, v, w, h = rect
    if base != (35, 78, 52) or w * h < 40: return
    for x in range(u, u + w):
        for y in range(v, v + h):
            if s[x, y][:3] == base and (x - u) % 6 == 5: p[x, y] = mul(p[x, y][:3], 0.8) + (255,)

# --- Speedon: a sleek golden coat, a faint lighter streak along each side, swept back like speed lines. ---
def sleek(p, s, e, face, rect, base):
    u, v, w, h = rect
    if base != (211, 186, 0) or face not in ("east", "west"): return
    for x in range(u, u + w):
        for y in range(v, v + h):
            if s[x, y][:3] == base and (y - v) == h // 3: p[x, y] = mix(p[x, y][:3], (255, 240, 140), 0.35) + (255,)

def egg(name, shell, spots, pattern):
    shape = Image.open(os.path.join(HERE, "..", "bogaras_spawn_egg.png")).convert("RGBA"); s = shape.load()
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for x in range(16):
        for y in range(16):
            if s[x, y][3] == 0: continue
            edge = any(not (0 <= x + dx < 16 and 0 <= y + dy < 16) or s[x + dx, y + dy][3] == 0 for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
            c = mul(shell, 0.6) if edge else mul(shell, 1.12 - 0.3 * (x + y) / 30)
            if not edge and pattern(x, y): c = spots
            p[x, y] = c + (255,)
    os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
    img.save(os.path.join(HERE, "itens", name + "_spawn_egg.png"))

if __name__ == "__main__":
    save(enhance("applenite", apple), "applenite")
    save(enhance("beterabix", beet), "beterabix")
    kazuo = enhance("killer_kazuo", fur); save(kazuo, "killer_kazuo")
    save(glow(Image.open(os.path.join(HERE, "originais", "killer_kazuo.png")).convert("RGBA"), lambda c: c == (255, 0, 0), (255, 60, 40)), "killer_kazuo_glow")
    giga = enhance("giga_lurker", plates); save(giga, "giga_lurker")
    save(glow(Image.open(os.path.join(HERE, "originais", "giga_lurker.png")).convert("RGBA"), lambda c: c in ((255, 232, 0), (235, 222, 96))), "giga_lurker_glow")
    speed = enhance("speedon", sleek); save(speed, "speedon")
    save(glow(Image.open(os.path.join(HERE, "originais", "speedon.png")).convert("RGBA"), lambda c: c == (255, 135, 0), (255, 190, 80)), "speedon_glow")
    egg("applenite", (230, 20, 20), (60, 120, 50), lambda x, y: y <= 4 and 6 <= x <= 9)
    egg("beterabix", (90, 18, 64), (30, 130, 55), lambda x, y: y <= 4 or (x + y) % 7 == 0)
    egg("killer_kazuo", (95, 8, 8), (150, 100, 100), lambda x, y: (x * 3 + y) % 7 == 0)
    egg("giga_lurker", (35, 78, 52), (135, 0, 0), lambda x, y: (x + 2 * y) % 6 == 0)
    egg("speedon", (211, 186, 0), (255, 135, 0), lambda x, y: (x - y) % 5 == 0)
    print("ok")
