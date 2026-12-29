"""
O que o Dryoskel planta no mundo com as suas habilidades, na casca, no musgo e no verde dele:

- `casulo` e `casulo_luz`: o casulo de raiz de onde saem os monstros de Lutem Por Mim, e as frestas que acendem antes de abrir;
- `planta` (com `mand_a`, `mand_b` e `olhinho`): a planta carnívora das Armadilhas da Mata; `semente`: o que ele arremessa para plantá-las;
- `raiz`: cada uma das quatro raízes da Última Primavera, com o seu nó aceso; `broto`: as garras de raiz da Semente no Corpo;
- `inseto` (com `asa_e` e `asa_d`): um dos bichos do Enxame;
- `fundo` e `petala` (com `ponta`): a flor da Boca da Selva; o jogo desenha seis pétalas em roda e as fecha;
- `faminta` (com `queixo`): uma das raízes com boca de Raízes Famintas; `espinheiro`: um metro de parede do Labirinto de Espinhos;
- `fera` (com `f_cabeca`, `f_queixo`, quatro `f_pata` e `f_cauda`): o bicho que corre no mato da Caçada;
- itens/planted_seed.png: o ícone do efeito Semente no Corpo.

Monta o projeto dryoskel_works no Blockbench (porta 3000), grava dryoskel_works.bbmodel e exporta assets/ucdm/bbmodel/dryoskel_works.json e
dryoskel_works.png. Só padrões regulares, nunca ruído. Rode com o Blockbench aberto:  python Recursos/dryoskel/gerar_obras.py
"""
import base64, io, json, math, os, sys
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
FACES = ("north", "south", "west", "east", "up", "down")
R = lambda *c: np.array(c, float)
CASCA = R((32, 23, 12), (49, 33, 20), (68, 47, 32), (86, 58, 40), (109, 75, 52), (137, 99, 70)); MUSGO = R((23, 29, 16), (32, 41, 23), (49, 62, 35), (62, 76, 43), (92, 118, 64))
LUZ = R((84, 190, 52), (136, 220, 114), (200, 243, 188), (214, 250, 176)); BOCA = R((58, 14, 26), (96, 24, 38), (138, 42, 52)); MARFIM = R((132, 116, 86), (192, 184, 146), (236, 234, 206)); NEGRO = R(20, 18, 13)

ossos, cubos = [], []
def osso(nome, pai, x, y, z): ossos.append(dict(nome=nome, pai=pai, pivo=[x, y, z]))
def peca(no, nome, c, t, tipo, rot=(0, 0, 0), **k): cubos.append(dict(osso=no, nome=nome, c=c, t=t, tipo=tipo, rot=rot, **k))
def roda(v, *g):
    x, y, z = (math.radians(a) for a in g); v = np.array(v, float)
    for M in ([[1, 0, 0], [0, math.cos(x), -math.sin(x)], [0, math.sin(x), math.cos(x)]], [[math.cos(y), 0, math.sin(y)], [0, 1, 0], [-math.sin(y), 0, math.cos(y)]], [[math.cos(z), -math.sin(z), 0], [math.sin(z), math.cos(z), 0], [0, 0, 1]]): v = np.array(M) @ v
    return v
def cadeia(no, nome, p, giro, trechos, tipo="casca"):
    """Uma raiz feita de trechos (comprimento, grossura, inclinação para fora), no lado `giro` do centro; cada um nasce dentro do anterior."""
    p = np.array(p, float)
    for n, (l, g, inc) in enumerate(trechos):
        d = roda((0, 1, 0), inc, giro, 0); peca(no, f"{nome}_{n}", tuple(p + d * l / 2), (g, l + g * .5, g), tipo, (inc, giro, 0), n=n); p = p + d * l
    return p

# o casulo: camadas de raiz trançada, afinando para cima, com quatro raízes agarradas no chão
CAMADAS = ((0, 3, 9), (2.5, 11, 12), (10.5, 16, 10), (15.5, 19, 6.6), (18.5, 21, 3.4))
osso("casulo", None, 0, 0, 0)
for n, (y0, y1, g) in enumerate(CAMADAS): peca("casulo", f"c_camada{n}", (0, (y0 + y1) / 2, 0), (g, y1 - y0, g), "trama", (0, 0 if n % 2 == 0 else 9, 0), n=n)
for k in range(4): cadeia("casulo", f"c_raiz{k}", (0, 5, 0), 45 + 90 * k, ((9, 2.6, 118), (5, 1.8, 96)))
for k in range(3): cadeia("casulo", f"c_ponta{k}", (0, 19.5, 0), 120 * k, ((4, 1.4, 34), (3.4, 1, 8)))
osso("casulo_luz", None, 0, 0, 0)
for n, (y0, y1, g) in enumerate(CAMADAS[1:3], 1): peca("casulo_luz", f"l_camada{n}", (0, (y0 + y1) / 2, 0), (g + .14, y1 - y0 - .4, g + .14), "fresta", (0, 0 if n % 2 == 0 else 9, 0), n=n)

# a planta carnívora: roseta rente ao chão, duas mandíbulas em concha e o olhinho no talo
osso("planta", None, 0, 0, 0)
for k in range(6): d = roda((0, 0, -1), 0, 60 * k + 30, 0); peca("planta", f"p_folha{k}", tuple(d * 8 + (0, .55 + .06 * k, 0)), (5, .5, 10), "folha", (7, 60 * k + 30, 0))
peca("planta", "p_base", (0, 1, 0), (6, 2, 6), "musgo")
for nome, s in (("mand_a", 1), ("mand_b", -1)):
    osso(nome, "planta", 0, 1.8, s * .8)
    peca(nome, nome + "_casca", (0, 2.6, s * 6.2), (12, 1.6, 11), "valva"); peca(nome, nome + "_dorso", (0, 1.4, s * 5.2), (8, 1.2, 7), "musgo")
    for i in range(6): peca(nome, f"{nome}_dente{i}", (-5 + 2 * i, 4.2, s * 11.1), (.8, 2.6, .8), "dente")
    for i in range(3):
        for l in (-1, 1): peca(nome, f"{nome}_lado{i}{l}", (l * 5.4, 4, s * (3.6 + 2.6 * i)), (.8, 2.2, .8), "dente")
osso("olhinho", "planta", 0, 1.8, 0); peca("olhinho", "p_talo", (0, 2, 0), (1, 3, 1), "folha"); peca("olhinho", "p_olho", (0, 4.2, 0), (2, 2, 2), "olho")

# a raiz da Última Primavera: três pernas que se torcem num tronco curvo, com o nó aceso
osso("raiz", None, 0, 0, 0)
for k in range(3): cadeia("raiz", f"r_perna{k}", (0, 9, 0), 30 + 120 * k, ((9, 4, 146), (7, 3, 116), (5, 2, 100)))
topo = cadeia("raiz", "r_tronco", (0, 5, 0), 0, ((9, 7, 4), (9, 6, 0), (9, 5, -12), (8, 4, -34), (7, 3, -62), (5, 2, -88)))
for k, (y, g) in enumerate(((15, 60), (21, 200), (26, 320))): cadeia("raiz", f"r_galho{k}", (0, y, 0), g, ((6, 2, 52), (5, 1.4, 28)))
for k, (y, g) in enumerate(((8.4, 1), (19, 1))): peca("raiz", f"r_musgo{k}", (0, y, 0), (7.8 - k * 1.2, 3, 7.8 - k * 1.2), "musgo", (0, 0, 0))
peca("raiz", "r_no", (0, 14.4, -3.4), (4, 5, 2), "no")

# o broto: cinco garras de raiz em volta de quem foi semeado, fechando por cima
osso("broto", None, 0, 0, 0)
for k in range(5): cadeia("broto", f"b_garra{k}", tuple(roda((0, 0, 7), 0, 72 * k, 0)), 72 * k, ((8, 2.8, 10), (8, 2.4, -4), (7, 1.8, -24), (6, 1.2, -52)))
peca("broto", "b_flor", (0, 1, 0), (9, 2, 9), "musgo", (0, 20, 0))

osso("semente", None, 0, 0, 0); peca("semente", "s_corpo", (0, 0, 0), (2.4, 2.4, 3.6), "casca"); peca("semente", "s_luz", (0, 0, -2), (1.6, 1.6, 1), "olho")

osso("inseto", None, 0, 0, 0)
peca("inseto", "i_torax", (0, 0, 0), (2, 2, 2), "quitina", n=0); peca("inseto", "i_cabeca", (0, .1, -1.7), (1.6, 1.6, 1.4), "quitina", n=1); peca("inseto", "i_ventre", (0, -.3, 2.4), (1.8, 1.8, 3.2), "quitina", n=2); peca("inseto", "i_ferrao", (0, -.5, 4.4), (.4, .4, 1.2), "dente")
for l, s in (("asa_e", 1), ("asa_d", -1)): osso(l, "inseto", s * .6, 1, 0); peca(l, "i_" + l, (s * 3, 1.1, .8), (4.6, .1, 2.2), "asa")
for k in range(3):
    for s in (-1, 1): peca("inseto", f"i_pata{k}{s}", (s * 1.4, -1.3, -.6 + k * .7), (.3, 1.6, .3), "dente2", (0, 0, s * 30))

# a flor da Boca da Selva: o fundo com a goela, e uma pétala dentada que se dobra no meio (o jogo põe seis em roda)
osso("fundo", None, 0, 0, 0)
for k in range(3): peca("fundo", f"g_base{k}", (0, 1.1 + .13 * k, 0), (24 - k, 2.2, 14), "musgo", (0, 60 * k, 0))
for k in range(2): peca("fundo", f"g_goela{k}", (0, 1.9 + .12 * k, 0), (13, 2, 13), "goela", (0, 45 * k, 0))
for k in range(6): d = roda((0, 0, -1), 0, 60 * k + 30, 0); peca("fundo", f"g_folha{k}", tuple(d * 17 + (0, .7 + .05 * k, 0)), (7, .6, 14), "folha", (5, 60 * k + 30, 0))
osso("petala", None, 0, 2, -8); osso("ponta", "petala", 0, 2, -20)
peca("petala", "t_meio", (0, 2, -14), (13, 2, 13), "valva"); peca("petala", "t_dorso", (0, .9, -13.4), (8, 1.6, 10), "musgo")
peca("ponta", "t_fim", (0, 2.05, -25.4), (10, 1.7, 12), "valva"); peca("ponta", "t_bico", (0, 2.1, -32.4), (5, 1.3, 4), "valva"); peca("ponta", "t_crista", (0, 1.1, -25), (5, 1.4, 9), "musgo")
for i in range(3):
    for l in (-1, 1): peca("petala", f"t_dente{i}{l}", (l * 5.9, 4.1, -10.5 - 3.4 * i), (1, 2.8, 1), "dente")
    for l in (-1, 1): peca("ponta", f"t_presa{i}{l}", (l * (4.4 - .1 * i), 4.0, -21.6 - 3.4 * i), (1, 3 - .3 * i, 1), "dente")
peca("ponta", "t_presa", (0, 4.2, -33.5), (1.2, 3.4, 1.2), "dente")

# uma raiz faminta: sai do chão curvada para a frente (-z), com a boca aberta na ponta
osso("faminta", None, 0, 0, 0)
fim_ = cadeia("faminta", "h_tronco", (0, -4, 6), 180, ((10, 5, -6), (8, 4.4, 14), (6, 3.8, 42)))
for k, (x, z, gi) in enumerate(((3, 7, 70), (-3, 7, 290), (0, 9, 0))): cadeia("faminta", f"h_lado{k}", (x, -2, z), gi, ((6, 2, 34), (4, 1.3, 78)))
peca("faminta", "h_cabeca", tuple(fim_ + (0, .6, -2.4)), (6, 3, 8), "casca", (-8, 0, 0)); peca("faminta", "h_olho", tuple(fim_ + (0, 2.3, -3.6)), (2, 1, 2), "olho", (-8, 0, 0))
osso("queixo", "faminta", *(float(v) for v in fim_ + (0, -1.2, .6))); peca("queixo", "h_queixo", tuple(fim_ + (0, -2.6, -2.6)), (5, 1.6, 7), "casca", (22, 0, 0), n=2)
for i in range(3):
    for l in (-1, 1): peca("faminta", f"h_dente{i}{l}", tuple(fim_ + (l * 2.3, -1.4 + .28 * i, -1.2 - 2.2 * i)), (.8, 2, .8), "dente"); peca("queixo", f"h_dentinho{i}{l}", tuple(fim_ + (l * 1.8, -1.9 - .8 * i, -1.6 - 2 * i)), (.7, 1.6, .7), "dente")

# um metro do espinheiro: três caules que se cruzam, de espinhos claros, com folhas (o jogo os enfileira)
osso("espinheiro", None, 0, 0, 0)
for k, (x, z, ts) in enumerate(((-6, 2.2, ((15, 5, 16), (15, 4.4, -13), (14, 3.8, 14), (7, 2.8, -20))), (5.5, -2.4, ((14, 4.6, -20), (16, 4.2, 12), (13, 3.6, -12), (6, 2.6, 24))), (0, .2, ((17, 4.2, 5), (13, 3.8, 22), (13, 3.2, -24), (5, 2.4, 6))))):
    q = np.array((x, -2, z), float)
    for n, (l, gr, inc) in enumerate(ts):
        d = roda((0, 1, 0), 0, 0, -inc); peca("espinheiro", f"e_caule{k}{n}", tuple(q + d * l / 2), (gr, l + gr * .5, gr), "casca", (0, 0, -inc), n=n + k)
        for s in (-1, 1): e = roda((s, 0, 0), 0, 25 * (k + n) - 40, -inc); peca("espinheiro", f"e_espinho{k}{n}{s}", tuple(q + d * l * (.5 + .2 * s) + e * (gr * .5 + 1.3)), (3.6, 1, 1), "dente", (0, 25 * (k + n) - 40, -inc))
        z_ = -1 if (k + n) % 2 else 1; peca("espinheiro", f"e_ponta{k}{n}", tuple(q + d * l * .45 + (0, 0, z_ * (gr * .5 + 1.5))), (1, 1, 4), "dente", (0, 0, -inc)); q = q + d * l
for k, (x, y, z, gy, gz) in enumerate(((-3, 13, -3.2, 20, 30), (4, 27, 3.4, -30, -25), (-5, 38, 2.8, 15, 20), (3, 45, -2.6, -20, -35))): peca("espinheiro", f"e_folha{k}", (x, y, z), (7, 5, .5), "folha", (0, gy, gz))

# a fera: um felino de raiz e musgo, baixo e comprido
osso("fera", None, 0, 0, 0)
peca("fera", "f_peito", (0, 11, -5), (8, 8, 10), "casca", (4, 0, 0)); peca("fera", "f_ventre", (0, 10.6, 5), (6.6, 6.4, 13), "casca", (-3, 0, 0), n=2); peca("fera", "f_garupa", (0, 11.2, 12.4), (7.4, 7.4, 6), "casca", (-6, 0, 0), n=4)
peca("fera", "f_manto", (0, 14.9, -3.6), (6.6, 1.8, 12), "musgo", (4, 0, 0)); peca("fera", "f_manto2", (0, 14.3, 8), (5, 1.6, 11), "musgo", (-4, 0, 0))
for k in range(5): peca("fera", f"f_espinha{k}", (0, 16.2 - .2 * abs(k - 1), -7 + 4.6 * k), (.8, 3.2 - .3 * k, 1.8), "folha", (24, 0, 0))
osso("f_cabeca", "fera", 0, 13, -9)
peca("f_cabeca", "f_pescoco", (0, 13, -10.6), (5.6, 5.6, 5), "casca", (12, 0, 0), n=1); peca("f_cabeca", "f_cranio", (0, 13.6, -15), (6.6, 5, 6), "casca", (0, 0, 0), n=3); peca("f_cabeca", "f_focinho", (0, 12.6, -19.6), (4.4, 2.8, 4.4), "casca", n=1); peca("f_cabeca", "f_juba", (0, 15.2, -12.4), (7.4, 3, 5.6), "musgo", (16, 0, 0))
for s in (-1, 1):
    peca("f_cabeca", f"f_olho{s}", (s * 2.1, 14.3, -17.95), (1.6, 1, .5), "olho"); peca("f_cabeca", f"f_orelha{s}", (s * 2.8, 17, -13.4), (1.8, 3, 1), "folha", (-14, 0, s * -16)); peca("f_cabeca", f"f_presa{s}", (s * 1.6, 10.7, -21), (.9, 2.6, .9), "dente")
osso("f_queixo", "f_cabeca", 0, 11.4, -16); peca("f_queixo", "f_queixo_", (0, 10.7, -18.6), (3.8, 1.4, 5.8), "casca", n=2)
for s in (-1, 1): peca("f_queixo", f"f_dente{s}", (s * 1.3, 11.9, -20.6), (.7, 1.6, .7), "dente")
for nome, x, z, tr_ in (("f_pata_fe", -3.4, -6, 0), ("f_pata_fd", 3.4, -6, 0), ("f_pata_te", -3.2, 12, 1), ("f_pata_td", 3.2, 12, 1)):
    osso(nome, "fera", x, 10, z); peca(nome, nome + "_a", (x, 7, z + tr_ * .6), (3.6, 7.4, 4 + tr_), "casca", (-8 + 20 * tr_, 0, 0), n=1); peca(nome, nome + "_b", (x, 2.8, z + .4 + tr_ * 1.2), (2.7, 5.6, 2.8), "casca", (6 - 14 * tr_, 0, 0), n=2); peca(nome, nome + "_c", (x, .8, z - .8 + tr_ * 1.2), (3.3, 1.6, 4.4), "casca", n=3)
    for i in (-1, 0, 1): peca(nome, f"{nome}_garra{i}", (x + i * 1.05, .5, z - 3.4 + tr_ * 1.2), (.6, .8, 1.4), "dente")
osso("f_cauda", "fera", 0, 12, 15); cadeia("f_cauda", "f_rabo", (0, 12, 15), 180, ((7, 2.4, -112), (7, 1.9, -98), (6, 1.5, -70)))


def tela(c, f, w, h):
    y, x = np.mgrid[0:h, 0:w]; A = np.full((h, w, 1), 255.0); t = c["tipo"]; lado = f in ("north", "south", "west", "east"); luz = {"up": 1, "down": -1}.get(f, 0); n = c.get("n", 0)
    if t == "casca": k = 3 - (x == 0) + (x == w // 2) * (w > 2) - ((y * 2 + x + n) % 7 == 0) + luz; T = CASCA[np.clip(k, 0, 5)]
    elif t == "trama":        # raízes que se cruzam em diagonal, com o vão escuro entre elas
        a, b = (x + y) % 6, (x - y) % 6; k = np.where(a < 2, 4 - a, np.where(b < 2, 3 - b, 1)); T = CASCA[np.clip(k + luz, 0, 5)]; m = (a >= 2) & (b >= 2) & ((x + 2 * y + n) % 4 == 0); T = np.where(m[..., None], MUSGO[2], T)
    elif t == "fresta": a, b = (x + y) % 6, (x - y) % 6; m = (a >= 2) & (b >= 2) & lado; T = np.where((((x + y) % 3) == 0)[..., None], LUZ[2], LUZ[1]); A = m[..., None] * 255.0
    elif t == "musgo": k = 2 + ((x + 2 * y) % 5 == 0) - ((2 * x + y) % 5 == 2) + luz; T = MUSGO[np.clip(k, 0, 4)]
    elif t == "folha": k = 2 + (x == w // 2) - ((y + np.abs(x - w // 2)) % 3 == 0) + luz; T = MUSGO[np.clip(k, 0, 4)]
    elif t == "valva":        # por dentro a boca, com nervuras; por fora a folha
        T = BOCA[np.clip(1 + (x % 4 == 1) - (np.minimum(x, w - 1 - x) == 0), 0, 2)] if f == "up" else MUSGO[np.clip(2 + (x % 4 == 1) - (y == h - 1) * lado + (y == 0) * lado, 0, 4)]
    elif t == "goela": d = np.maximum(np.abs(x - (w - 1) / 2), np.abs(y - (h - 1) / 2)); T = np.where((d < w * .24)[..., None], NEGRO, BOCA[np.clip((d // 2).astype(int) % 2 + (d > w * .4), 0, 2)])        # anéis que descem para o escuro
    elif t == "dente": T = MARFIM[np.clip(2 - (y >= h - 1) * lado, 0, 2)] if lado else np.broadcast_to(MARFIM[2 if f == "up" else 1], (h, w, 3))
    elif t == "dente2": T = np.broadcast_to(CASCA[0], (h, w, 3))
    elif t == "olho": T = np.broadcast_to(LUZ[3 if f in ("north", "up") else 1], (h, w, 3))
    elif t == "no":
        d = np.maximum(np.abs(x - (w - 1) / 2), np.abs(y - (h - 1) / 2) * .8); T = np.where((d < 1)[..., None], LUZ[3], np.where((d < 1.6)[..., None], LUZ[0], NEGRO)) if f == "north" else CASCA[np.clip(1 + (x + y) % 2, 0, 5)]
    elif t == "quitina": k = np.where((y % 2 == 0) if n == 2 and lado else (x + y) % 3 == 0, 1, 0); T = np.where(k[..., None] == 1, MUSGO[3], NEGRO + 6); T = np.where(((n == 1) & (f == "north") & (y == 0))[..., None] if isinstance(n == 1, np.ndarray) else np.broadcast_to((n == 1 and f == "north") and True, (h, w))[..., None], LUZ[2], T)
    elif t == "asa": T = np.where((x % 2 == 0)[..., None], R(176, 200, 150), R(132, 160, 112)); A = np.full((h, w, 1), 150.0)
    return np.concatenate([np.clip(np.broadcast_to(T, (h, w, 3)), 0, 255), A], -1).round().astype(np.uint8)


def empacota(LARG=128):
    telas, faces = [], []
    for c in cubos:
        w, h, d = (max(1, round(v)) for v in c["t"]); f_ = {}
        for f in FACES: telas.append(tela(c, f, *((w, h) if f in ("north", "south") else (d, h) if f in ("east", "west") else (w, d)))); f_[f] = len(telas) - 1
        faces.append(f_)
    unicas, qual = {}, []
    for T in telas: qual.append(unicas.setdefault(T.tobytes() + bytes(T.shape[:2]), len(unicas)))
    uni = [None] * len(unicas)
    for T, q in zip(telas, qual): uni[q] = T
    lugar = [None] * len(uni); x = y = alt = 0
    for i in sorted(range(len(uni)), key=lambda i: (-uni[i].shape[0], -uni[i].shape[1])):
        h, w = uni[i].shape[:2]
        if x + w > LARG: x, y, alt = 0, y + alt, 0
        lugar[i] = (x, y); x += w; alt = max(alt, h)
    H = 64
    while H < y + alt: H *= 2
    atlas = np.zeros((H, LARG, 4), np.uint8)
    for T, (x, y) in zip(uni, lugar): atlas[y:y + T.shape[0], x:x + T.shape[1]] = T
    return Image.fromarray(atlas, "RGBA"), [{f: [lugar[qual[i]][0], lugar[qual[i]][1], lugar[qual[i]][0] + telas[i].shape[1], lugar[qual[i]][1] + telas[i].shape[0]] for f, i in f_.items()} for f_ in faces]


ICONE = ("..................", "......g...g.......", ".....gGg.gGg......", ".....gGGgGGg......", "......gGGGg.......", ".......gGg........", "........g.........", "......kkbkk.......", ".....kbBbBbk......", "....kbBbbbBbk.....", "....kbbLLLbbk.....", "....kbbLWLbbk.....", "....kbbLLLbbk.....", ".....kbbbbbk......", "....r.kkkkk.r.....", "...r..r...r..r....", "......r...r.......", "..................")
def icone():
    C = {"g": MUSGO[1], "G": MUSGO[4], "k": CASCA[0], "b": CASCA[2], "B": CASCA[4], "L": LUZ[1], "W": LUZ[3], "r": CASCA[3]}; T = np.zeros((18, 18, 4), np.uint8)
    for y, l in enumerate(ICONE):
        for x, c in enumerate(l):
            if c != ".": T[y, x] = (*C[c].astype(int), 255)
    os.makedirs(os.path.join(AQUI, "itens"), exist_ok=True); Image.fromarray(T, "RGBA").save(os.path.join(AQUI, "itens", "planted_seed.png"))


if __name__ == "__main__":
    icone(); atlas, uvs = empacota(); b = io.BytesIO(); atlas.save(b, "PNG"); print("atlas", atlas.size, len(cubos), "cubos", len(ossos), "ossos")
    import blockbench
    from construir_modelo import MONTAR
    from exportar import export
    lista = []
    for c, u in zip(cubos, uvs): t = np.maximum(c["t"], .02) / 2; lista.append(dict(osso=c["osso"], nome=c["nome"], de=[round(float(v), 4) for v in np.array(c["c"]) - t], ate=[round(float(v), 4) for v in np.array(c["c"]) + t], origem=[round(float(v), 4) for v in c["c"]], rot=[float(v) for v in c["rot"]], faces=u))
    dados = dict(tex=list(atlas.size), png=base64.b64encode(b.getvalue()).decode().replace("/", "_"), ossos=ossos, cubos=lista)
    print(blockbench.js(MONTAR.replace("dryoskel_revamp", "dryoskel_works").replace("dryoskel.png", "dryoskel_works.png").replace("__DADOS__", json.dumps(dados)))); texto = blockbench.js("Codecs.project.compile({compressed: false})")
    with open(os.path.join(AQUI, "dryoskel_works.bbmodel"), "w", encoding="utf-8", newline="\n") as arq: arq.write(texto if isinstance(texto, str) else json.dumps(texto))
    export(os.path.join(AQUI, "dryoskel_works.bbmodel"), "dryoskel_works", AQUI, None, -1)
