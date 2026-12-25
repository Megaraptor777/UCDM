"""Scathrax: ovo gerador, emblema da barra de chefe e o rabisco do Bestiário Torto, acertados com o modelo novo.

- ../scathrax_spawn_egg.png: o ovo negro embrulhado nas asas, com o coração aceso na fresta e a galhada no alto;
- ../bossbar_scathrax.png: pontas com garras de asa no lugar das manchas e, no medalhão, o crânio de bico com a galhada;
- ../boss_guide.png, célula 2 (coluna 2, linha 0): bico, galhada, asas fechadas como capa e coração, saindo da poça.
Só padrões regulares, nunca ruído. Rode com:  python Recursos/scathrax/gerar_extras.py
"""
import os
from PIL import Image, ImageDraw

HERE = os.path.dirname(os.path.abspath(__file__)); UP = os.path.join(HERE, "..")
NEGRO, PELE, CLARO, SANGUE, VIVO, BRASA = (14, 10, 14, 255), (30, 22, 28, 255), (54, 42, 50, 255), (104, 8, 18, 255), (176, 18, 32, 255), (255, 96, 84, 255)

# --- Ovo ---
velho = Image.open(os.path.join(HERE, "antigo", "scathrax_spawn_egg.png")).convert("RGBA"); q = velho.load(); ovo = velho.copy(); p = ovo.load()
def fora(x, y): return not (0 <= x < 16 and 0 <= y < 16) or q[x, y][3] == 0
for y in range(16):
    linha = [x for x in range(16) if not fora(x, y)]
    for x in linha:
        borda = fora(x - 1, y) or fora(x + 1, y) or fora(x, y - 1) or fora(x, y + 1); lado = abs(x - 7.5)
        fresta = 5 <= y <= 13 and lado < 0.6 + (1.5 if y < 10 else 0.4)                              # onde as asas se encontram
        dobra = int(lado + y * 0.25) % 3 == 0                                                       # as dobras da membrana
        p[x, y] = NEGRO if borda else SANGUE if fresta else CLARO if dobra and x < 7 else PELE
for x, y, c in ((7, 7, VIVO), (8, 7, VIVO), (7, 8, BRASA), (8, 8, VIVO), (7, 9, VIVO), (8, 9, SANGUE)): p[x, y] = c   # o coração
for x, y in ((6, 3), (6, 2), (5, 2), (9, 3), (9, 2), (10, 2), (4, 3), (11, 3)):                                      # a galhada
    if not fora(x, y): p[x, y] = VIVO
ovo.save(os.path.join(UP, "scathrax_spawn_egg.png"))

# --- Barra ---
barra = Image.open(os.path.join(HERE, "antigo", "bossbar_scathrax.png")).convert("RGBA"); b = barra.load()
def vermelho(c): return c[3] and c[0] > 60 and c[0] > 2 * c[2]
for y in range(24):                                                                                 # sem manchas espalhadas nas pontas e na moldura
    for x in range(barra.width):
        if vermelho(b[x, y]) and (x < 14 or x >= 196 or 6 <= y <= 7 or 17 <= y <= 18) and not 98 <= x <= 111: b[x, y] = NEGRO if y in (7, 17) else PELE
for lado in (0, 1):                                                                                 # três garras de asa em cada ponta
    for k, y0 in enumerate((4, 9, 14)):
        for i in range(8):
            x = 3 + i; y = y0 + (i * i) // 14; x = x if lado == 0 else 209 - x
            if b[x, y][3]: b[x, y] = VIVO if i > 5 else SANGUE
            if b[x, y + 1][3]: b[x, y + 1] = CLARO if i < 6 else NEGRO
CRANIO = ["R.R.......R.R", ".RR.R...R.RR.", "..RRR...RRR..", "....RKKKR....", "...KKKKKKK...", "...KVBKBVK...", "...KKKKKKK...", "....KCKCK....", ".....KCK.....", ".....KCK.....", "......K......", "......V......"]
for y in range(17):                                                                                 # sai o emblema antigo e a moldura passa por trás do crânio
    for x in range(96, 114): b[x, y] = b[90, y]
for j, linha in enumerate(CRANIO):
    for i, c in enumerate(linha):
        if c != ".": b[99 + i, 2 + j] = {"R": VIVO, "K": NEGRO, "C": CLARO, "V": VIVO, "B": BRASA}[c]
barra.save(os.path.join(UP, "bossbar_scathrax.png"))

# --- Rabisco ---
atlas = Image.open(os.path.join(UP, "boss_guide.png")).convert("RGBA"); d = ImageDraw.Draw(atlas); ox, oy = 192, 0
d.rectangle([ox, oy, ox + 95, oy + 63], fill=(0, 0, 0, 0))
K, A, S, M, O = (20, 16, 18, 255), (40, 30, 38, 255), (150, 14, 28, 255), (92, 8, 18, 255), (255, 70, 60, 255)
def L(pts, c=K, w=1): d.line([(ox + x, oy + y) for x, y in pts], fill=c, width=w)
def poly(pts, f, o=K): d.polygon([(ox + x, oy + y) for x, y in pts], fill=f, outline=o)
d.ellipse([ox + 14, oy + 55, ox + 62, oy + 63], fill=(24, 4, 8, 255), outline=S)                                     # a poça
poly([(37, 20), (24, 24), (17, 40), (15, 58), (22, 54), (27, 59), (33, 55), (37, 60), (42, 55), (48, 59), (53, 54), (60, 58), (58, 40), (51, 24)], A)   # as asas, fechadas como capa
for a, c in ((24, 22), (30, 29), (45, 46), (51, 53)): L([(37 + (a - 37) // 3, 24), (c, 53)], M)
poly([(34, 26), (41, 26), (43, 40), (37, 50), (32, 40)], M); d.ellipse([ox + 35, oy + 30, ox + 39, oy + 35], fill=O, outline=S)   # peito aberto e coração
L([(24, 25), (18, 21), (17, 58)]); L([(51, 25), (57, 21), (58, 58)])
poly([(32, 11), (43, 11), (43, 18), (39, 21), (31, 23), (22, 27), (30, 18)], (62, 48, 56, 255)); L([(24, 26), (34, 21)])   # crânio e bico
d.rectangle([ox + 34, oy + 14, ox + 35, oy + 15], fill=O)
for s in (-1, 1): L([(37 + 3 * s, 11), (37 + 9 * s, 6), (37 + 14 * s, 0)], S, 1); L([(37 + 9 * s, 6), (37 + 8 * s, 0)], S); L([(37 + 11 * s, 4), (37 + 18 * s, 4)], S)   # galhada
d.ellipse([ox + 74, oy + 40, ox + 80, oy + 46], outline=K); L([(77, 46), (77, 55)]); L([(77, 55), (73, 62)]); L([(77, 55), (81, 62)]); L([(77, 49), (71, 46)]); L([(77, 49), (83, 52)])   # o bonequinho, com uma vela
d.rectangle([ox + 69, oy + 42, ox + 71, oy + 48], fill=K); L([(70, 41), (70, 38)], (255, 170, 60, 255))
atlas.save(os.path.join(UP, "boss_guide.png"))
