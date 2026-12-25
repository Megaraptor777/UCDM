"""What the two apes leave and what is made of it: the Kazuo Tendon, the Jungle King's Bracelet, the Purple Yeast, the Aged Wine and the Reinforced Grappling Hook.

The flat items are drawn pixel by pixel; the hook is the Grappling Hook's own 3D model (Recursos/monster6/gerar_gancho.py) in
black steel, bound with red tendons, with a chain on its drum and a long barbed harpoon at the muzzle.
Usage: python Recursos/macacos/gerar_itens.py   (writes itens/ next to this script and the hook's models)
"""
import json, os, sys
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); FORA = os.path.join(AQUI, "itens"); os.makedirs(FORA, exist_ok=True)
sys.path.insert(0, os.path.join(AQUI, "..", "monster6"))
import gerar_gancho as gancho

def desenha(nome, linhas, cores):
    im = Image.new("RGBA", (16, 16)); p = im.load(); assert len(linhas) == 16 and all(len(l) == 16 for l in linhas), nome
    for y, l in enumerate(linhas):
        for x, c in enumerate(l):
            if c != ".": p[x, y] = cores[c] + (255,)
    im.save(os.path.join(FORA, nome + ".png"))

desenha("kazuo_tendon", [   # a cord of pale sinew with the red flesh still at both ends
    "................", "...........ooo..", "..........oRRro.", ".........oRRrro.", ".........oLRro..", "........oLWoo...", ".......oLWo.....", "......oLWLo.....",
    ".....oLWLo......", "....oLWLo.......", "....oWLo........", "..ooRLo.........", ".oRRro..........", ".oRrro..........", "..ooo...........", "................"],
    dict(o=(58, 18, 20), R=(168, 44, 42), r=(116, 26, 28), L=(206, 160, 148), W=(240, 214, 200)))
desenha("jungle_king_bracelet", [   # a ring of braided red tendon held by four gold plates, a fang in the front one
    "................", ".....oooooo.....", "...ooRrGGrRoo...", "..oRrRrGYrRrRo..", "..oRo..oo..oRo..", ".oRro......orRo.", ".oGGo......oGGo.", ".oYGo......oGgo.",
    ".oRro......orRo.", ".oRrRo....oRrRo.", "..oRrRoGGoRrRo..", "...ooRYYGGRoo...", ".....oGWWgo.....", "......oWWo......", ".......oW.......", "................"],
    dict(o=(46, 14, 18), R=(184, 50, 46), r=(120, 28, 30), G=(240, 190, 62), Y=(255, 232, 130), g=(176, 118, 32), W=(238, 232, 216)))
desenha("purple_yeast", [   # a clump of round purple cells, with their pale scars
    "................", "................", "......oooo......", ".....oLLPPo.....", ".....oLPPPooo...", "...oooPPPPoLLo..", "..oLLPoPpoLPPPo.", "..oLPPPooPPPPpo.",
    ".oooPPPPoLoPPpo.", "oLLPoPpoLLPoooo.", "oLPPPooLPPPPoLLo", "oPPPPpoPPPPpoLPo", ".oPPpo.oPPpo.opo", "..ooo...ooo...o.", "................", "................"],
    dict(o=(48, 18, 62), P=(146, 78, 176), L=(206, 152, 226), p=(100, 46, 130)))
desenha("aged_wine", [   # a dark bottle sealed with red wax, an old label on it
    "................", ".......kk.......", "......oRRo......", "......oRro......", "......oGgo......", "......oGgo......", ".....oGggo......", "....oGVVVgo.....",
    "....oLVVVVo.....", "....oEEEEeo.....", "....oEDDEeo.....", "....oEEEEeo.....", "....oLVVVvo.....", "....oVVVvvo.....", ".....ooooo......", "................"],
    dict(o=(20, 24, 22), k=(150, 108, 66), R=(176, 34, 40), r=(120, 20, 28), G=(86, 122, 88), g=(48, 76, 56), V=(98, 20, 60), v=(66, 12, 42), L=(150, 56, 100), E=(226, 210, 166), e=(186, 164, 118), D=(122, 40, 70)))

def arma():
    """The launcher's sheet of swatches: black steel, sharpened steel, chain, and leather bound with red tendon."""
    im = Image.new("RGBA", (16, 16)); p = im.load()
    for y in range(8):
        for x in range(8):
            p[x, y] = (84, 88, 100, 255) if y == 0 else (28, 30, 38, 255) if y == 7 else (214, 168, 60, 255) if x == 2 and y % 3 == 1 else (46, 49, 60, 255)
            p[8 + x, y] = (226, 230, 236, 255) if x in (3, 4) else (170, 176, 188, 255) if x in (2, 5) else (112, 118, 132, 255)
            p[x, 8 + y] = ((150, 156, 168, 255) if (x + y) % 4 < 2 else (60, 64, 76, 255)) if x % 4 != 3 else (38, 40, 50, 255)
            p[8 + x, 8 + y] = (178, 48, 44, 255) if y % 4 == 1 else (112, 26, 28, 255) if y % 4 == 2 else (74, 48, 34, 255)
    im.save(os.path.join(FORA, "reinforced_grappling_hook_gun.png"))
def modelo(carregada):
    c = gancho.box; M, H, R, L = gancho.METAL, gancho.HORN, gancho.ROPE, gancho.LEATHER
    els = [c([6.75, 8, 3], [9.25, 11.25, 13], M), c([7, 8.25, -0.5], [9, 10.75, 3], M), c([6.25, 7.75, 0.5], [9.75, 11.25, 1.75], L), c([6.4, 7.7, 5], [9.6, 11.6, 6.25], L), c([6.4, 7.7, 10], [9.6, 11.6, 11.25], L),
           c([7.5, 11.25, 7.5], [8.5, 12.5, 9.5], M), c([6, 5.25, 4.5], [10, 8, 9.25], R), c([5.6, 5.75, 6], [6, 7.5, 7.75], M), c([10, 5.75, 6], [10.4, 7.5, 7.75], M),
           c([7.25, 3, 10], [8.75, 8, 12], L, {"angle": -22.5, "axis": "x", "origin": [8, 8, 11]}), c([7.5, 6, 9.25], [8.5, 7, 10], M), c([7, 7.25, 13], [9, 10.75, 16], L)]
    if carregada:
        els += [c([7.6, 9.1, -4], [8.4, 9.9, -0.5], H), c([7.25, 8.75, -6], [8.75, 10.25, -4], H), c([7.6, 9.1, -7], [8.4, 9.9, -6], H),
                c([7.5, 10, -5], [8.5, 12.25, -4.2], H, {"angle": 22.5, "axis": "x", "origin": [8, 10, -4.6]}), c([7.5, 6.75, -5], [8.5, 9, -4.2], H, {"angle": -22.5, "axis": "x", "origin": [8, 9, -4.6]})]
    return els
arma()
base = {"textures": {"gun": "ucdm:item/reinforced_grappling_hook_gun", "particle": "ucdm:item/reinforced_grappling_hook_gun"}, "display": dict(gancho.DISPLAY, gui={"rotation": [20, -135, 0], "translation": [-1, -1, 0], "scale": [0.9, 0.9, 0.9]})}
for nome, dados in (("reinforced_grappling_hook", dict(base, elements=modelo(True), overrides=[{"predicate": {"ucdm:launched": 1}, "model": "ucdm:item/reinforced_grappling_hook_launched"}])), ("reinforced_grappling_hook_launched", dict(base, elements=modelo(False)))):
    open(os.path.join(gancho.MODELS, nome + ".json"), "w", encoding="utf-8", newline="\n").write(json.dumps(dados, indent=1) + "\n")
print("ok")
