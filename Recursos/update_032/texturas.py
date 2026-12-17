"""Update 0.32.0: texturas.

- Califórnio: as texturas do titânio (itens, ferramentas, armaduras, bloco e camadas da armadura) com a paleta rosa
  trocada por dourado claro, cor a cor; o resto (cabos cinza-escuros) fica igual.
- Ultracarbono: o contorno branco dos itens e das camadas da armadura vira um contorno escuro, como nas outras
  texturas; o bloco perde a borda branca e fica tão escuro quanto os itens.
- Totens dos Demônios do Pentágono (Kakareko, Penasyd, Scathrax e Dryoskel), no molde do totem de Vankyu, com as cores
  de cada um e coroas e braços um pouco diferentes.
- Escama de Bogaras (no lugar da barbatana elétrica), no formato das outras escamas: azul como a pele dele, com
  detalhes amarelos.
- Pepitas de adamantita, platina, cobalto, titânio, tungstênio, califórnio e ultracarbono: a pepita de ouro do
  Minecraft com a paleta de cada lingote.
- Couro de Arkarnis e couro de Lurker: o couro do Minecraft pintado (preto com brilho roxo e vermelho apagado; verde
  da pelugem do Grim Lurker).
- Fragmento de chifre do Stonestake, redesenhado (em monster6/gerar_itens.py).
- Madeira de bananeira: o conjunto do carvalho do Minecraft (tábuas, tronco descascado, porta, alçapão, placas)
  repintado nas cores da bananeira, em update_032/wood.
As texturas originais ficam em update_032/originais; as referências vanilla (pepita de ouro, couro) são lidas do jar
de recursos do Minecraft que o NeoForge baixa em build/moddev/artifacts.
Rode com:  python Recursos/update_032/texturas.py
"""
import colorsys, glob, io, os, zipfile
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
R = os.path.dirname(HERE)
ORIG = os.path.join(HERE, "originais")
JAR = sorted(glob.glob(os.path.join(R, "..", "build", "moddev", "artifacts", "*client-extra-aka-minecraft-resources.jar")))[-1]
def vanilla(path): return Image.open(io.BytesIO(zipfile.ZipFile(JAR).read("assets/minecraft/textures/" + path))).convert("RGBA")
def hls(c): return colorsys.rgb_to_hls(*[v / 255 for v in c[:3]])
def lum(c): return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]
def ramp(stops, t):
    """A colour along a ramp of colours, 0 = the first, 1 = the last."""
    t = max(0, min(1, t)) * (len(stops) - 1); i = min(int(t), len(stops) - 2); f = t - i
    return tuple(int(round(stops[i][k] + (stops[i + 1][k] - stops[i][k]) * f)) for k in range(3))

# --- Califórnio ---
PINK = [(38, 8, 23), (89, 19, 54), (140, 36, 86), (194, 66, 124), (214, 88, 145), (240, 129, 174), (255, 215, 214)]
GOLD = [(74, 52, 14), (138, 100, 30), (190, 148, 52), (226, 190, 84), (240, 210, 110), (250, 228, 150), (255, 248, 214)]
PINK_L = [lum(c) for c in PINK]
def pink(c):
    h, l, s = hls(c)
    return s > 0.3 and (h * 360 >= 290 or h * 360 <= 12) and l > 0.04
def to_gold(c):
    if c[:3] in PINK: return GOLD[PINK.index(c[:3])] + (c[3],)
    # any other pink shade: placed on the gold ramp by its brightness against the pink ramp
    y = lum(c)
    for i in range(len(PINK_L) - 1):
        if y <= PINK_L[i + 1]:
            f = (y - PINK_L[i]) / max(1e-6, PINK_L[i + 1] - PINK_L[i])
            return ramp(GOLD, (i + max(0, min(1, f))) / (len(GOLD) - 1)) + (c[3],)
    return GOLD[-1] + (c[3],)
def californium():
    pairs = [("update2/item/titanium_%s.png" % n, "update5/item/californium_%s.png" % n) for n in
             ("ingot", "sword", "pickaxe", "axe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots")]
    pairs += [("update2/block/titanium_block.png", "update5/block/californium_block.png"),
              ("update2/armor/titanium_layer_1.png", "update5/armor/californium_layer_1.png"),
              ("update2/armor/titanium_layer_2.png", "update5/armor/californium_layer_2.png")]
    for src, dst in pairs:
        im = Image.open(os.path.join(R, src)).convert("RGBA"); p = im.load()
        for x in range(im.width):
            for y in range(im.height):
                if p[x, y][3] and pink(p[x, y]): p[x, y] = to_gold(p[x, y])
        im.save(os.path.join(R, dst))

# --- Ultracarbono ---
OUTLINE = (6, 6, 9, 255)   # the dark outline of the other metals' textures, a shade under ultracarbon's darkest grey
# Titanium's handle greys, darkest to lightest, and the whites ultracarbon's handles take in their place.
HANDLE_WHITE = {(13, 13, 16): (150, 152, 160), (20, 20, 23): (196, 198, 204), (29, 29, 34): (226, 228, 232), (43, 43, 49): (250, 250, 252)}
def whitish(c): return c[3] and min(c[:3]) >= 200
def ultracarbon():
    for name in ("ingot", "sword", "pickaxe", "axe", "shovel", "hoe", "helmet", "chestplate", "leggings", "boots"):
        im = Image.open(os.path.join(ORIG, "ultracarbon_%s.png" % name)).convert("RGBA"); p = im.load()
        for x in range(im.width):
            for y in range(im.height):
                if whitish(p[x, y]): p[x, y] = OUTLINE
        if name in ("sword", "pickaxe", "axe", "shovel", "hoe"):
            # 0.37.0: the handles are white. They are the grey pixels of titanium's drawing (the metal is pink there).
            ti = Image.open(os.path.join(R, "update2/item/titanium_%s.png" % name)).convert("RGBA").load()
            for x in range(im.width):
                for y in range(im.height):
                    if ti[x, y][:3] in HANDLE_WHITE: p[x, y] = HANDLE_WHITE[ti[x, y][:3]] + (255,)
        im.save(os.path.join(R, "boss_update/item/ultracarbon_%s.png" % name))
    for layer in (1, 2):
        im = Image.open(os.path.join(ORIG, "ultracarbon_layer_%d.png" % layer)).convert("RGBA"); p = im.load()
        for x in range(im.width):
            for y in range(im.height):
                if whitish(p[x, y]): p[x, y] = OUTLINE
        im.save(os.path.join(R, "boss_update/armor/ultracarbon_layer_%d.png" % layer))
    # The block: its white rim becomes the darkest grey, and the whole of it is darkened to the items' greys.
    ingot = Image.open(os.path.join(R, "boss_update/item/ultracarbon_ingot.png")).convert("RGBA")
    greys = sorted({c[:3] for c in ingot.get_flattened_data() if c[3]}, key=lum)
    im = Image.open(os.path.join(ORIG, "ultracarbon_block.png")).convert("RGBA"); p = im.load()
    inner = [lum(p[x, y]) for x in range(1, 15) for y in range(1, 15)]
    lo, hi = min(inner), max(inner)
    for x in range(16):
        for y in range(16):
            if x in (0, 15) or y in (0, 15): p[x, y] = greys[0] + (255,)
            else: p[x, y] = ramp(greys[:-1] if len(greys) > 2 else greys, (lum(p[x, y]) - lo) / max(1, hi - lo)) + (255,)
    im.save(os.path.join(R, "boss_update/block/ultracarbon_block.png"))

# --- Totens dos Demônios do Pentágono ---
# The body of Vankyu's totem (rows 4 to 15), coloured by role: a-d crown (dark to light), e outline, f-g dark plating,
# h glowing eyes, i-k body (mid, light, dark). Each demon gets its own crown (rows 0 to 3) and a touch on the arms.
BODY = [
    "...efgccccgfe...",
    "...eghijjihge...",
    "...egiieeiige...",
    ".eeeegkiikgeeee.",
    "ejieeekjjkeeeije",
    "eike.eiddie.ekie",
    ".ee..eijjie..ee.",
    ".....ekiike.....",
    ".....efjjfe.....",
    "....egkiikge....",
    "....eggeegge....",
    ".....ee..ee.....",
]
TOTEMS = {
    # Kakareko: two curling horns and one red nightmare eye in the middle of the face; claws on the hands.
    "kakareko": (["..a..........a..", "..ba........ab..", "...bba....abb...", "....bbcccccbb..."],
                 {5: "...egijhhjige...", 9: "eike.eiddie.ekie", 10: "e.e..eijjie..e.e"},
                 dict(a=(44, 12, 54), b=(84, 34, 104), c=(126, 62, 150), d=(196, 40, 46), e=(12, 6, 16), f=(54, 44, 64), g=(30, 22, 38),
                      h=(255, 48, 48), i=(88, 40, 108), j=(146, 84, 168), k=(60, 22, 80))),
    # Penasyd: a broad headdress of gold falling to the shoulders, turquoise eyes, a golden sun on the chest.
    "penasyd": (["......aaaa......", "....abccccba....", "...abcddddcba...", "..abbccccccbba.."],
                {4: "..befgccccgfeb..", 5: "..beghijjihgeb..", 6: "...egiieeiige..."},
                dict(a=(112, 72, 12), b=(190, 140, 40), c=(238, 198, 88), d=(255, 240, 170), e=(62, 40, 10), f=(126, 88, 26), g=(92, 62, 16),
                     h=(48, 222, 204), i=(212, 162, 52), j=(246, 216, 122), k=(162, 116, 30))),
    # Scathrax: a crown of black spikes dripping blood; blood dripping off its arms too.
    "scathrax": (["...a..a..a..a...", "...b.ab..ba.b...", "...bcbbccbbcb...", "....bcccdcccb..."],
                 {10: ".ee..eijjie..ee.", 11: ".d...ekiike...d."},
                 dict(a=(64, 0, 4), b=(118, 10, 16), c=(172, 22, 32), d=(226, 56, 60), e=(8, 4, 6), f=(42, 32, 36), g=(22, 14, 18),
                      h=(255, 30, 30), i=(88, 10, 16), j=(150, 22, 32), k=(48, 6, 10))),
    # Dryoskel: antlers of dead branches, toxic green eyes and a green knot in its chest; twigs on its arms.
    "dryoskel": (["..a.a......a.a..", "..aba......aba..", "...bab....bab...", "....bbcdccbb...."],
                 {7: "aeeeegkiikgeeeea", 8: "ejieeekjjkeeeije"},
                 dict(a=(52, 36, 20), b=(92, 64, 38), c=(124, 88, 52), d=(120, 210, 64), e=(24, 16, 10), f=(62, 52, 42), g=(40, 30, 22),
                      h=(130, 255, 70), i=(102, 72, 42), j=(142, 102, 62), k=(72, 50, 30))),
}
def totems():
    for name, (crown, tweaks, palette) in TOTEMS.items():
        rows = crown + BODY
        for y, row in tweaks.items(): rows[y] = row
        img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
        for y, row in enumerate(rows):
            assert len(row) == 16, (name, y, row)
            for x, c in enumerate(row):
                if c != ".": p[x, y] = palette[c] + (255,)
        img.save(os.path.join(HERE, "item", name + "_totem.png"))

# --- Escama de Bogaras ---
SCALE = [
    "................",
    "................",
    "......aaaa......",
    "....aabbbbaa....",
    "...abbbccccba...",
    "...abccccccca...",
    "..abccdccdccca..",
    "..accccddcccca..",
    "..accdccccdcca..",
    "...acccddccca...",
    "...acccccccca...",
    "....accdccca....",
    ".....acccca.....",
    "......aaaa......",
    "................",
    "................",
]
def bogaras_scale():
    palette = dict(a=(28, 58, 86), b=(150, 210, 240), c=(82, 149, 183), d=(244, 212, 60))
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0)); p = img.load()
    for y, row in enumerate(SCALE):
        for x, c in enumerate(row):
            if c != ".": p[x, y] = palette[c] + (255,)
    img.save(os.path.join(HERE, "item", "bogaras_scale.png"))

# --- Pepitas ---
INGOTS = {"adamantite": "update1/item/adamantite_ingot.png", "platinum": "update2/item/platinum_ingot.png", "cobalt": "update3/item/cobalt_ingot.png",
          "titanium": "update2/item/titanium_ingot.png", "tungsten": "update3/item/tungsten_ingot.png", "californium": "update5/item/californium_ingot.png",
          "ultracarbon": "boss_update/item/ultracarbon_ingot.png"}
def nuggets():
    gold = vanilla("item/gold_nugget.png")
    tones = sorted({c[:3] for c in gold.get_flattened_data() if c[3]}, key=lum)
    for name, path in INGOTS.items():
        ingot = Image.open(os.path.join(R, path)).convert("RGBA")
        colours = sorted({c[:3] for c in ingot.get_flattened_data() if c[3]}, key=lum)
        out = gold.copy(); p = out.load()
        for x in range(16):
            for y in range(16):
                if p[x, y][3]:
                    t = tones.index(p[x, y][:3]) / (len(tones) - 1)
                    p[x, y] = colours[round(t * (len(colours) - 1))] + (255,)
        out.save(os.path.join(HERE, "item", name + "_nugget.png"))

# --- Couros ---
def hide(stops, name):
    leather = vanilla("item/leather.png"); p = leather.load()
    tones = sorted({c[:3] for c in leather.get_flattened_data() if c[3]}, key=lum)
    for x in range(16):
        for y in range(16):
            if p[x, y][3]: p[x, y] = ramp(stops, tones.index(p[x, y][:3]) / (len(tones) - 1)) + (255,)
    return leather
def hides():
    # Arkarnis: black, the folds catching a dull red and the highlights a purple sheen.
    hide([(5, 4, 8), (10, 8, 14), (16, 12, 20), (23, 17, 28), (32, 22, 38), (40, 26, 46), (70, 26, 34), (96, 48, 128)], "arkarnis").save(
        os.path.join(R, "monster3/itens/arkarnis_hide.png"))
    # Lurker: the green of the Grim Lurker's fur.
    hide([(18, 38, 26), (30, 62, 43), (39, 78, 56), (46, 93, 66), (53, 107, 75), (68, 130, 92), (92, 156, 116)], "lurker").save(
        os.path.join(HERE, "item", "lurker_hide.png"))

# --- Madeira de bananeira ---
# The oak set of the Minecraft, every pixel moved onto the banana ramps by its brightness (dark to light): planks of a
# pale khaki-green, a yellow-green stripped stem with a fibrous top.
PLANKS = [(62, 64, 28), (98, 102, 46), (132, 136, 68), (164, 166, 92), (194, 194, 120), (220, 216, 150)]
STRIPPED = [(84, 104, 40), (118, 142, 58), (150, 174, 80), (180, 202, 104), (208, 224, 134)]
def recolour(img, stops):
    p = img.load(); ys = [lum(p[x, y]) for x in range(img.width) for y in range(img.height) if p[x, y][3]]
    lo, hi = min(ys), max(ys)
    for x in range(img.width):
        for y in range(img.height):
            if p[x, y][3]: p[x, y] = ramp(stops, (lum(p[x, y]) - lo) / max(1, hi - lo)) + (p[x, y][3],)
    return img
def banana_wood():
    jobs = [("block/oak_planks.png", PLANKS, "block/banana_planks.png"),
            ("block/stripped_oak_log.png", STRIPPED, "block/stripped_banana_stem.png"),
            ("block/stripped_oak_log_top.png", None, "block/stripped_banana_stem_top.png"),
            ("block/oak_door_top.png", PLANKS, "block/banana_door_top.png"),
            ("block/oak_door_bottom.png", PLANKS, "block/banana_door_bottom.png"),
            ("block/oak_trapdoor.png", PLANKS, "block/banana_trapdoor.png"),
            ("item/oak_door.png", PLANKS, "item/banana_door.png"),
            ("item/oak_sign.png", PLANKS, "item/banana_sign.png"),
            ("item/oak_hanging_sign.png", PLANKS, "item/banana_hanging_sign.png"),
            ("entity/signs/oak.png", PLANKS, "entity/signs/banana.png"),
            ("entity/signs/hanging/oak.png", STRIPPED, "entity/signs/hanging/banana.png"),
            ("gui/hanging_signs/oak.png", STRIPPED, "gui/hanging_signs/banana.png")]
    for src, stops, dst in jobs:
        img = vanilla(src)
        if stops is None:   # the stripped top: the stripped side's ramp in the rings, the planks' in the core
            p = img.load(); ys = [lum(p[x, y]) for x in range(16) for y in range(16)]; lo, hi = min(ys), max(ys)
            for x in range(16):
                for y in range(16):
                    t = (lum(p[x, y]) - lo) / max(1, hi - lo)
                    p[x, y] = ramp(STRIPPED if x in (0, 15) or y in (0, 15) else PLANKS[1:], t) + (255,)
        else: recolour(img, stops)
        out = os.path.join(HERE, "wood", dst); os.makedirs(os.path.dirname(out), exist_ok=True); img.save(out)

if __name__ == "__main__":
    californium()
    ultracarbon()
    totems()
    bogaras_scale()
    nuggets()
    hides()
    banana_wood()
    print("ok")
