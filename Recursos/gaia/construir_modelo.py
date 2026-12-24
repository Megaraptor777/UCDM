"""
Mater Natura Gaia: constrói o modelo, a textura e as animações e monta tudo no Blockbench pelo MCP (porta 3000).

As medidas vieram da imagem de referência: a câmera dela foi calibrada pelos quatro pés e cada parte foi localizada em 3D
(pares esquerdo/direito das asas e galhadas, bordas dos anéis do pescoço...). 1 unidade = 1 texel. Frente = -z; o lado
esquerdo do dragão é -x, e o direito é o espelho dele, com a mesma textura.

Rode com o Blockbench aberto:  python Recursos/gaia/construir_modelo.py
Depois:                        python Recursos/gaia/exportar_modelo.py
"""
import base64, io, json, math, os, sys
import numpy as np
from PIL import Image
from pintura import *

AQUI = os.path.dirname(os.path.abspath(__file__))
LARG = 512

ossos, cubos, telas = [], [], []     # telas: [imagem, x, y]
FACES = ("north", "south", "east", "west", "up", "down")


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))


def euler(M):
    """Matriz (colunas = eixos locais) -> graus na ordem ZYX do Blockbench."""
    ry = math.asin(max(-1, min(1, -M[2][0])))
    return [round(math.degrees(v), 3) for v in (math.atan2(M[2][1], M[2][2]), ry, math.atan2(M[1][0], M[0][0]))]


def guardar(img): telas.append([img, 0, 0]); return len(telas) - 1


def tamanhos(w, h, d): return dict(north=(w, h), south=(w, h), east=(d, h), west=(d, h), up=(w, d), down=(w, d))


def cubo(pai, nome, de, ate, pinta, origem=(0, 0, 0), rot=(0, 0, 0), espelho=False):
    """`pinta(face, w, h, dado)` devolve a imagem da face, ou None para não ter face. `espelho`: cria também o do lado direito."""
    dim = [round(ate[i] - de[i]) for i in range(3)]; faces = {}; r = dado(nome); prontas = {}
    for f, (w, h) in tamanhos(*dim).items():
        img = pinta(f, max(1, w), max(1, h), r) if w and h or min(dim) == 0 and w * h else None
        if img is not None: faces[f] = [guardar(img), 0]
    c = dict(osso=pai, nome=nome, de=[float(v) for v in de], ate=[float(v) for v in ate], origem=[float(v) for v in origem], rot=[float(v) for v in rot], faces=faces)
    cubos.append(c)
    if espelho:
        troca = dict(east="west", west="east")
        cubos.append(dict(osso=pai.replace("_e", "_d") if "_e" in pai else pai, nome=nome.replace("_e", "_d") if "_e" in nome else nome + "_d",
                          de=[-c["ate"][0], *c["de"][1:]], ate=[-c["de"][0], *c["ate"][1:]], origem=[-c["origem"][0], *c["origem"][1:]],
                          rot=[c["rot"][0], -c["rot"][1], -c["rot"][2]], faces={troca.get(f, f): [i, 1] for f, (i, _) in faces.items()}))
    return c


def eixos(d, lado=(1, 0, 0)):
    d = np.array(d, float); d /= np.linalg.norm(d); x = np.array(lado, float); x = x - d * (x @ d); x /= np.linalg.norm(x)
    return np.stack([x, d, np.cross(x, d)], 1)


def membro(pai, nome, p, q, larg, prof, pinta=None, lado=(1, 0, 0), sobra=(0, 0), espelho=False, desloca=(0, 0)):
    """Um cubo comprido de p até q (o eixo Y dele), com `larg` no sentido de `lado`."""
    p, q = np.array(p, float), np.array(q, float); M = eixos(q - p, lado); n = max(1, round(np.linalg.norm(q - p) + sum(sobra)))
    de = (p[0] - larg / 2 + desloca[0], p[1] - sobra[0], p[2] - prof / 2 + desloca[1])
    return cubo(pai, nome, de, (de[0] + larg, de[1] + n, de[2] + prof), pinta or tronco(), p, euler(M), espelho)


# --- como pintar cada tipo de peça ---
def tronco(claro=0, fendas=0.3, lados=None, extra=None):
    def pinta(f, w, h, r):
        if f in ("up", "down"): img = madeira(w, h, r, claro + (1 if f == "up" else -1), 0.12)
        elif f in ("east", "west"): img = (lados or madeira)(w, h, r, claro) if lados else madeira(w, h, r, claro - (0 if fendas else 0), fendas * 0.7)
        else: img = madeira(w, h, r, claro, fendas)
        return extra(f, img, r) if extra else img
    return pinta


def plano(img):
    """Uma lâmina fina (folhas): só as duas faces largas."""
    def pinta(f, w, h, r):
        if f in ("west", "east") and w > 1: return img if f == "west" else img[:, ::-1]
        return None
    return pinta


def lamina(pai, nome, pe, ponta, img, normal=(1, 0, 0), espelho=False):
    """Uma folha/fronde plana: a imagem fica de pé, do pé até a ponta, no plano de normal `normal`."""
    h, w = img.shape[:2]; pe, ponta = np.array(pe, float), np.array(ponta, float); M = eixos(ponta - pe, normal); e = 0.05
    return cubo(pai, nome, (pe[0] - e, pe[1], pe[2] - w / 2), (pe[0] + e, pe[1] + h, pe[2] + w / 2), plano(img), pe, euler(M), espelho)


# ======================================================== ossos ========================================================
osso("corpo", None, (0, 44, 6))
osso("pescoco_1", "corpo", (0, 50, -26)); osso("pescoco_2", "pescoco_1", (0, 68, -37.5)); osso("pescoco_3", "pescoco_2", (0, 85, -39.5))
osso("pescoco_4", "pescoco_3", (0, 100, -44)); osso("cabeca", "pescoco_4", (0, 110, -56)); osso("mandibula", "cabeca", (0, 107.5, -60))
CAUDA = [(40.5, 37), (32, 51), (27, 66), (24.5, 83), (25, 100), (29.5, 119)]     # (y, z) de cada junta
for i, (y, z) in enumerate(CAUDA): osso(f"cauda_{i + 1}", "corpo" if i == 0 else f"cauda_{i}", (0, y, z))
osso("folhagem_costas", "corpo", (0, 58, 0))
ASA_W = np.array([-36.9, 100.9, -3.6]); N = np.array([-0.7804, -0.5086, -0.3636]); T = np.array([-0.305, -0.199, 0.932])
N /= np.linalg.norm(N); T -= N * (N @ T); T /= np.linalg.norm(T); U = np.cross(N, T)
if U[1] < 0: U = -U
def asa(t, u, n=0.0): return ASA_W + T * t + U * u + N * n


S, C = np.array([-10.0, 57, -9]), asa(13.4, -28.5)
for l, s in (("_e", 1), ("_d", -1)):
    m = lambda p: (p[0] * s, p[1], p[2])
    osso("galhada" + l, "cabeca", m((-6, 121, -66))); osso("orelha" + l, "cabeca", m((-7, 119, -60)))
    osso("asa" + l, "corpo", m(S)); osso("antebraco" + l, "asa" + l, m(C)); osso("mao" + l, "antebraco" + l, m(ASA_W))
    for k in (1, 2, 3): osso(f"dedo_{k}" + l, "mao" + l, m(ASA_W))
    osso("perna_f" + l, "corpo", m((-17, 45, -21))); osso("canela_f" + l, "perna_f" + l, m((-17, 25, -15))); osso("pe_f" + l, "canela_f" + l, m((-17, 5, -20.5)))
    osso("coxa_t" + l, "corpo", m((-16, 46, 25))); osso("joelho_t" + l, "coxa_t" + l, m((-16, 23.5, 21))); osso("canela_t" + l, "joelho_t" + l, m((-16, 15.5, 29)))
    osso("pe_t" + l, "canela_t" + l, m((-16, 5, 27.5)))

# ======================================================== tronco =======================================================
def lado_corpo(musgo, raizes=()):
    def pinta(f, w, h, r):
        if f == "up": return musgo_cheio(w, h, r)
        if f == "down": return madeira(w, h, r, -1, 0.15)
        if f in ("north", "south"): return musgo_escorre(madeira(w, h, r, 0, 0.35), r, musgo)
        img = casca(w, h, r, -2); img[h * 3 // 4:] = casca(w, h - h * 3 // 4, r)
        for caminho in raizes: raiz(img, [(int(a * w), int(b * h)) for a, b in caminho], 1)
        img = musgo_escorre(img, r, musgo)
        return img if f == "west" else img[:, ::-1]
    return pinta


cubo("corpo", "peito", (-11, 28, -26), (11, 60, 0), lado_corpo(9, [[(0.35, 0.3), (0.55, 0.42), (0.5, 0.6), (0.75, 0.75)], [(0.7, 0.3), (0.85, 0.5), (0.95, 0.7)]]), (0, 44, -13), (-3, 0, 0))
cubo("corpo", "ventre", (-10, 30, -4), (10, 57, 24), lado_corpo(7, [[(0, 0.62), (0.3, 0.7), (0.5, 0.66), (0.98, 0.78)]]), (0, 44, 10), (-2, 0, 0))
cubo("corpo", "quadril", (-10, 29, 18), (10, 53, 42), lado_corpo(8, [[(0.1, 0.55), (0.4, 0.65), (0.98, 0.6)]]), (0, 42, 30), (-12, 0, 0))
cubo("corpo", "musgo_cernelha", (-8, 59, -24), (8, 63, -4), lambda f, w, h, r: musgo_cheio(w, h, r), (0, 60, -14), (-5, 0, 0))
cubo("corpo", "musgo_ancas", (-9, 52, 19), (9, 55, 41), lambda f, w, h, r: musgo_cheio(w, h, r) if f == "up" else musgo_escorre(madeira(w, h, r, 0), r, 3), (0, 52, 30), (-13, 0, 0))
cubo("corpo", "esterno", (-9, 25, -24), (9, 34, -6), tronco(0, 0.4), (0, 28, -18), (-14, 0, 0))
for i, (z, y0, y1) in enumerate([(-0.5, 57, 38), (4.3, 57, 36), (9.1, 56, 36), (13.9, 55, 38)]):   # costelas: duas partes, a de baixo volta para dentro
    membro("corpo", f"costela_{i}a", (-10.6, y0, z), (-11.4, (y0 + y1) / 2, z + 2.2), 2, 2, tronco(0, 0.2), espelho=True)
    membro("corpo", f"costela_{i}b", (-11.4, (y0 + y1) / 2 + .5, z + 2.2), (-10.6, y1 - 2, z - 1.2), 2, 2, tronco(0, 0.2), espelho=True)
for i, cam in enumerate([[(-9.5, 61, -20), (-11.7, 53, -21), (-11.8, 43, -26)], [(-11.6, 53, -20), (-11.8, 44, -13), (-11.6, 36, -8)]]):  # raízes do ombro
    for j, (a, b) in enumerate(zip(cam, cam[1:])): membro("corpo", f"raiz_{i}{j}", a, b, 1, 2, tronco(1, 0.2), espelho=True)

# ======================================================= pescoço =======================================================
def anel(musgo):
    """Um gomo do pescoço: frente com veios fundos, lados com uma raiz subindo e o musgo na nuca."""
    def pinta(f, w, h, r):
        if f == "up": return madeira(w, h, r, 0, 0.1)
        if f == "down": return madeira(w, h, r, -1, 0.1)
        if f == "south": return musgo_cheio(w, h, r)
        img = madeira(w, h, r, 0, 0.42)
        if f in ("east", "west"):
            img = madeira(w, h, r, -1, 0.3)
            raiz(img, [(int(w * .62), 0), (int(w * .55), h // 3), (int(w * .72), h * 2 // 3), (int(w * .8), h - 1)], 1)
            img = np.rot90(musgo_escorre(np.rot90(img, 1).copy(), r, musgo), -1).copy()   # a nuca fica à direita vista de fora (oeste)
        img[0] = MADEIRA[5]
        return img if f != "east" else img[:, ::-1]
    return pinta


def gomo(pai, nome, topo, incl, larg, prof, alt, musgo):
    """`topo` = centro (y, z) da borda de cima; `incl` = graus que o eixo pende para a frente."""
    y, z = topo
    cubo(pai, nome, (-larg / 2, y - alt, z - prof / 2), (larg / 2, y, z + prof / 2), anel(musgo), (0, y, z), (-incl, 0, 0))


gomo("corpo", "gola", (53.7, -30.7), 60, 24, 24, 20, 6)
gomo("pescoco_1", "gomo_1", (69.5, -38.4), 32.4, 18, 18, 24, 6)
gomo("pescoco_2", "gomo_2", (86, -40.3), 9.3, 15, 16, 21, 5)
gomo("pescoco_3", "gomo_3", (101.3, -45.2), 23.9, 14, 14, 19, 5)
gomo("pescoco_4", "gomo_4", (110.5, -57), 52, 12, 12, 17, 5)

# ======================================================== cabeça =======================================================
CAB, INC = np.array([0, 110.0, -56]), 12.0      # a cabeça olha 12° para baixo; as peças ficam retas no sistema dela
def cab(x, v, f):   # v = para cima, f = para a frente
    s, c = math.sin(math.radians(INC)), math.cos(math.radians(INC)); return np.array([x, CAB[1] + v * c - f * s, CAB[2] - v * s - f * c])


def peca(pai, nome, x0, x1, v0, v1, f0, f1, pinta, incl=0, em=None, espelho=False, gira=0):
    """Um bloco no sistema da cabeça; `incl` a mais em torno de `em` (v, f)."""
    if em is None and not incl and not gira:
        return cubo(pai, nome, (x0, 110 + v0, -56 - f1), (x1, 110 + v1, -56 - f0), pinta, CAB, (-INC, 0, 0), espelho)
    v, f = em or ((v0 + v1) / 2, (f0 + f1) / 2); x = (x0 + x1) / 2; o = cab(x, v, f)
    d = (o[1] - v, o[2] + f)
    return cubo(pai, nome, (x0, d[0] + v0, d[1] - f1), (x1, d[0] + v1, d[1] - f0), pinta, o, (-INC + incl, gira, 0), espelho)


def olho(f, img, r):
    if f in ("west", "east"):
        v = img if f == "west" else img[:, ::-1]
        # u = 0 na frente; os olhos: órbita escura, íris em brasa
        ol = ["kkkkkkkk.", ".mmrroyrm", "..mrroorm", "....mmmm."]; tons = dict(k=(45, 22, 15, 255), m=(84, 16, 12, 255), r=(206, 40, 14, 255), o=(246, 92, 22, 255), y=(255, 176, 74, 255))
        for j, l in enumerate(ol):
            for i, c in enumerate(l):
                if c in tons: v[1 + j, 1 + (8 - i)] = tons[c]
    return img


def focinho(f, img, r):
    h, w = img.shape[:2]; e = MADEIRA[0]
    if f == "north":
        for x in (1, 2, w - 3, w - 2): img[2:4, x] = e
        img[h - 1] = MADEIRA[1]; img[:, w // 2] = MADEIRA[1]
    if f in ("west", "east"):
        v = img if f == "west" else img[:, ::-1]
        v[2:4, 2:5] = e; v[4, 2] = e; v[h - 1] = MADEIRA[1]; v[h - 2, 3:] = MADEIRA[2]
        for x in (6, 7): v[h - 2:, x] = DENTE[1]
    return img


madeira_deitada = lambda claro=0, fendas=0.3: (lambda f, w, h, r: madeira(w, h, r, claro, fendas) if f in ("north", "south") else madeira(w, h, r, claro + (1 if f == "up" else 0), fendas, "v" if f in ("up", "down") else "h"))
def com(base, extra): return lambda f, w, h, r: extra(f, base(f, w, h, r), r)


peca("cabeca", "cranio", -8, 8, 2, 14, -2, 17, com(madeira_deitada(0, 0.2), olho))
peca("cabeca", "focinho", -7, 7, 3, 12, 16, 31, com(madeira_deitada(0, 0.25), focinho))
peca("cabeca", "testa", -5, 5, 12, 15, 1, 16, madeira_deitada(0, 0.3), -5, (14, 8))
peca("cabeca", "sobrancelha_e", -10, -5, 14, 18, 0, 13, madeira_deitada(0, 0.25), -3, (14, 13), True)
peca("cabeca", "sobrancelha_ponta_e", -9.5, -5.5, 14, 18, 11, 21, madeira_deitada(0, 0.25), -27, (18, 13), True)
peca("cabeca", "bochecha_e", -9.5, -6.5, -2, 8, -3, 14, madeira_deitada(0, 0.2), espelho=True)
peca("cabeca", "chifre_bochecha_e", -10, -6, 4, 9, -8, 6, madeira_deitada(0, 0.2), 4, (6, 8), True, 6)
peca("cabeca", "chifre_bochecha2_e", -9.8, -6.8, 0, 4, -8, 2, madeira_deitada(0, 0.2), 8, (2, 3), True, 8)
peca("mandibula", "queixo", -6, 6, -3, 2, 12, 29.4, madeira_deitada(0, 0.25))
peca("mandibula", "queixo_tras", -7, 7, -2.6, 3, 0, 14, madeira_deitada(-1, 0.2))
def presa(f, w, h, r):
    img = np.array(DENTE, np.uint8)[np.clip(np.arange(h)[:, None] // max(1, h // 3), 0, 2)[::-1]].repeat(w, 1); return img
for nome, x, v0, v1, f in (("presa_a_e", -5.6, -1, 3.4, 29.3), ("presa_b_e", -7.2, -2, 3.6, 25)): peca("cabeca", nome, x - .5, x + 1.5, v0, v1, f - 2, f, presa, espelho=True)
peca("mandibula", "dente_e", -6.6, -4.6, 1, 6, 19, 21, presa, espelho=True)
def farpa(f, w, h, r):
    img = madeira(w, h, r, 1, 0.1)
    if h > 2 and f not in ("up", "down"): img[h * 2 // 3:, :1] = DENTE[1]; img[h - 1:] = DENTE[0]
    return img
for i, (x, f, n) in enumerate(((-5.7, 29, 6), (-3, 29.2, 4), (-6, 26, 5), (-1, 29.1, 2), (-6, 23.5, 3))):  # a barba de lascas do queixo
    peca("mandibula", f"lasca_{i}_e", x - .5, x + 1.5, -n, -2, f - 2, f, farpa, -6, (-3, f), True); peca("mandibula", f"lasca_{i}b_e", x, x + 1, -2.5 - n, -n, f - 1.5, f - .5, farpa, -6, (-3, f), True)

# galhada
G = [(-6, 120, -67), (-14.6, 133.3, -56.7), (-17.8, 137, -42.3), (-22.9, 148.2, -37)]
def base_musgosa(f, img, r):
    if f in ("up", "down"): return img
    for _ in range(img.shape[0] * img.shape[1] // 14):
        x, y = int(r.integers(0, img.shape[1])), int(r.integers(img.shape[0] // 3, img.shape[0])); img[y:y + 2, x:x + int(r.integers(1, 4))] = MUSGO[int(r.integers(1, 4))]
    return img
g = "galhada_e"
membro(g, "galho_1_e", G[0], G[1], 5, 5, tronco(0, .25, extra=base_musgosa), sobra=(0, 1), espelho=True)
membro(g, "galho_garfo_e", G[1], (-14.4, 141.2, -53.7), 4, 4, tronco(0, .25), sobra=(2, 0), espelho=True)
membro(g, "galho_2_e", G[1], G[2], 4, 4, tronco(0, .25), sobra=(1, 1.5), espelho=True)
membro(g, "galho_3_e", G[2], G[3], 4, 4, tronco(0, .25), sobra=(1, 0), espelho=True)
membro(g, "galho_4_e", (-16.5, 134.5, -51), (-21, 130.2, -43.6), 2, 2, sobra=(0, .5), espelho=True)
membro(g, "galho_5_e", (-21, 130.2, -43.6), (-24, 132.8, -37), 2, 2, espelho=True)
RA = raminho([(5, 8, True), (4, 6, False)], 10, 11, [(4, 10), (4, 4)])
RB = raminho([(3, 7, True)], 8, 9, [(3, 8), (3, 5)])
RC = raminho([(6, 12, True), (5, 9, False), (5, 6, True)], 12, 16, [(5, 15), (5, 5)])
for i, (pe, pt, im, nn) in enumerate([((-14.4, 141, -53.5), (-14, 150, -52), RB, (1, 0, .3)), ((-22.9, 146, -37), (-24, 158, -33), RC, (1, 0, .4)), ((-20, 141, -41), (-19, 151, -41), RA, (1, 0, .5)),
        ((-21.5, 143, -39), (-24, 146.5, -26), RC, (1, 0, 0)), ((-16.5, 137, -47), (-16, 146, -49), RA, (1, 0, .4)), ((-24, 132.5, -37.5), (-26, 135, -28), RB, (1, .2, 0)), ((-19.5, 131, -46), (-20, 122, -43), RB, (1, 0, 0)),
        ((-22.5, 131, -40), (-23, 123, -37), RB, (1, 0, 0)), ((-22.5, 131.5, -40), (-23, 139, -41), RB, (1, 0, .3))]): lamina(g, f"raminho_{i}_e", pe, pt, im, nn, True)
# tufos na testa e atrás dos chifres
for i, (pe, pt, im, nn) in enumerate([((-2, 122, -66), (-3, 130, -64), RA, (1, 0, .4)), ((3, 122, -61), (3, 131, -59), RA, (1, 0, -.3)), ((-1, 121, -57), (-1, 131, -53), RC, (1, 0, 0)), ((-3, 123, -75), (-4, 130, -75), RB, (.7, 0, .7)), ((5, 122, -74), (6, 129, -74), RB, (-.7, 0, .7)),
        ((-7, 116, -55), (-8, 125, -46), RC, (1, 0, 0)), ((7, 116, -55), (8, 125, -46), RC, (1, 0, 0))]): lamina("cabeca", f"tufo_{i}", pe, pt, im, nn)
# orelhas
membro("orelha_e", "orelha_1_e", (-7.5, 118.5, -62), (-9.5, 121.3, -51), 3, 6, tronco(1, .2), espelho=True)
membro("orelha_e", "orelha_2_e", (-9.4, 121, -52), (-10.5, 126, -42), 3, 3.4, tronco(1, .2), espelho=True)
# gola de musgo atrás da cabeça
for s_, nn in ((-1, "gola_musgo_e"),):
    membro("pescoco_4", nn, (-6.2, 116, -53), (-6.6, 105, -43), 1, 7, lambda f, w, h, r: musgo_cheio(w, h, r), espelho=True)
cubo("pescoco_4", "nuca", (-5, 104, -52), (5, 107, -36), lambda f, w, h, r: musgo_cheio(w, h, r), (0, 110, -50), (-42, 0, 0))

# ================================================= espinhos e samambaias =================================================
def espinho(pai, nome, a, b, c, g1=4, g2=3):
    membro(pai, nome + "a", a, b, g1, g1, tronco(-1, .25), sobra=(2, .6)); membro(pai, nome + "b", b, c, g2, g2, tronco(-1, .25), sobra=(.6, 0))
def fern(nome, w, h, claro=0): return samambaia(w, h, dado(nome), claro)
def tufo(pai, nome, z, y, alt, larg, n=3, tomb=.5):
    for i in range(n):
        lamina(pai, f"{nome}_{i}", (0, y - 1, z), ((i - (n - 1) / 2) * alt * .42, y + alt, z + alt * tomb), fern(nome + str(i), larg, alt), (1, 0, 0))


espinho("pescoco_4", "esp_1", (0, 111, -47), (0, 117.4, -40.6), (0, 115.7, -33.5)); espinho("pescoco_3", "esp_2", (0, 100, -40), (0, 103.5, -34.5), (0, 101.5, -28.5))
espinho("pescoco_2", "esp_3", (0, 85, -33), (0, 88.6, -28), (0, 85.1, -21.5)); espinho("pescoco_2", "esp_4", (0, 76, -31), (0, 78.8, -25.6), (0, 76.1, -19)); espinho("pescoco_1", "esp_5", (0, 66, -28), (0, 70.6, -22.5), (0, 70.4, -16.5))
for i, (pai, z, y) in enumerate((("pescoco_4", -44, 106), ("pescoco_3", -36, 95), ("pescoco_2", -32, 81), ("pescoco_1", -26, 72))):
    for x in (-3, 3): lamina(pai, f"nuca_{i}{x}", (x * .5, y, z), (x, y + 6, z + 8), fern(f"nuca{i}{x}", 7, 11, -1), (1, 0, 0))
fc = "folhagem_costas"
espinho(fc, "esp_6", (0, 58, -15), (0, 70, -12), (0, 75.5, -7)); espinho(fc, "esp_7", (0, 58, -5), (0, 72.7, 0), (0, 79.5, 7.5)); espinho(fc, "esp_8", (0, 55, 6), (0, 67.2, 10), (0, 75, 17))
for z, alt, dx in ((-18, 13, -1.2), (-9, 15, .4), (0, 15, -.4), (9, 14, 1.2)):       # dx: cada fileira no seu plano, para não brigarem
    for i, x in enumerate((-9 + dx, 1 + dx, 10 + dx)): lamina(fc, f"fronde_{z}_{i}", (x * .35 + dx * .65, 58, z), (x, 58 + alt, z + alt * (.55 + .1 * (i % 2))), fern(f"fc{z}{i}", 11, alt + 4), (1, 0, x * .02))
CE = [((0, 50, 34), (0, 57, 39.6), (0, 58, 46), "corpo"), ((0, 45, 45), (0, 51.6, 50.1), (0, 52, 57), "cauda_1"), ((0, 38, 53), (0, 44.9, 59.2), (0, 45, 67.5), "cauda_2"),
      ((0, 32, 65), (0, 36.5, 70), (0, 40.5, 75.5), "cauda_2"), ((0, 29, 77.5), (0, 33, 80), (0, 36, 85), "cauda_3"), ((0, 27, 90), (0, 31, 92), (0, 34, 96.5), "cauda_4")]
for i, (a, b, c, pai) in enumerate(CE):
    espinho(pai, f"esp_c{i}", a, b, c, 4 if i < 3 else 3, 3 if i < 4 else 2)
    alt = (15, 13, 11, 9, 8, 7)[i]
    for k, x in enumerate((-5, 5)): lamina(pai, f"fronde_c{i}{k}", (x * .3, a[1] + 1, a[2] + 5), (x, a[1] + 1 + alt, a[2] + 5 + alt * .7), fern(f"c{i}{k}", 7, alt + 2), (1, 0, 0))

# ========================================================= cauda ========================================================
def gomo_cauda(musgo):
    def pinta(f, w, h, r):   # deitado: y local = ao longo da cauda
        if f in ("up", "down"): return madeira(w, h, r, -1, .1)
        if f == "north": return musgo_cheio(w, h, r)                    # costas (o eixo local z aponta para baixo)
        if f == "south": return madeira(w, h, r, 1, .25)                # barriga
        img = casca(w, h, r)
        img[:, :w * 2 // 5] = casca(w * 2 // 5, h, r, 1)
        raiz(img, [(int(w * .45), 0), (int(w * .3), h // 2), (int(w * .42), h - 1)], 1)
        img = np.rot90(musgo_escorre(np.rot90(img, 1).copy(), r, musgo), -1).copy()
        return img if f != "west" else img[:, ::-1]
    return pinta


for i, (larg, prof) in enumerate(((16, 20), (14, 16), (12, 12), (9, 9))):
    a, b = CAUDA[i], CAUDA[i + 1]; membro(f"cauda_{i + 1}", f"gomo_c{i}", (0, *a), (0, *b), larg, prof, gomo_cauda((8, 6, 5, 4)[i]), sobra=(3, 1.5))
membro("cauda_5", "gomo_c4", (0, *CAUDA[4]), (0, *CAUDA[5]), 5, 5, tronco(0, .3), sobra=(3, 1)); membro("cauda_6", "gomo_c5", (0, *CAUDA[5]), (0, 34.5, 133), 3, 3, tronco(0, .3))
FR = [("cauda_5", (0, 27, 104), (-1, 39, 116), 7, 0), ("cauda_5", (0, 28, 109), (2, 45, 127), 8, 0), ("cauda_5", (0, 29, 114), (-2, 50, 139), 9, 0), ("cauda_6", (0, 31, 120), (1, 52, 149), 9, 0), ("cauda_6", (0, 33, 126), (-1, 46, 154), 9, 1),
      ("cauda_5", (0, 27, 106), (10, 24, 130), 8, 1), ("cauda_5", (0, 27, 106), (-11, 24, 134), 8, 1), ("cauda_6", (0, 31, 120), (-11, 34, 146), 9, 2), ("cauda_6", (0, 31, 120), (12, 33, 147), 9, 1), ("cauda_6", (0, 33, 128), (-7, 38, 153), 8, 2), ("cauda_6", (0, 33, 128), (7, 37, 152), 8, 1),
      ("cauda_5", (0, 25, 104), (-2, 14, 122), 7, 0), ("cauda_5", (0, 26, 109), (2, 15, 133), 8, 0), ("cauda_6", (0, 29, 118), (-1, 21, 143), 8, 0)]
for i, (pai, a, b, w, cl) in enumerate(FR):
    n = round(float(np.linalg.norm(np.array(b) - a))); lat = abs(b[0]) > 6; lamina(pai, f"pluma_{i}", a, b, samambaia(w, n, dado(f"pl{i}"), cl, .6), (-.6 if b[0] > 0 else .6, 1, 0) if lat else (1, 0, 0))

# ========================================================= pernas =======================================================
def perna(musgo=0, no=False, raizes=()):
    def pinta(f, w, h, r):
        if f == "up": return madeira(w, h, r, 1, .25)
        if f == "down": return madeira(w, h, r, -1, .1)
        img = madeira(w, h, r, 0, .4) if f == "north" else madeira(w, h, r, -1, .45)
        if f in ("west", "east"):
            for cam in raizes: raiz(img, [(int(a * w), int(b * h)) for a, b in cam], 1)
            if no and f == "west":     # o nó da madeira na coxa
                cx, cy = w // 2, h // 2
                for j in range(-5, 6):
                    for i in range(-3, 4):
                        d = (i / 2.6) ** 2 + (j / 5) ** 2
                        if d < 1.15: img[cy + j, cx + i] = MADEIRA[0 if d < .45 else 1 if d < .75 else 5]
        if musgo:
            for _ in range(musgo): x, y = int(r.integers(0, w)), int(r.integers(h // 2, h - 2)); img[y:y + int(r.integers(2, 5)), x] = MUSGO[int(r.integers(1, 4))]
        return img if f != "east" else img[:, ::-1]
    return pinta


membro("perna_f_e", "ombro_e", (-17.2, 23, -14.6), (-17.2, 48, -22.5), 10, 10, perna(raizes=[[(.55, .45), (.35, .7), (.6, .95)]]), espelho=True)
membro("canela_f_e", "antebraco_f_e", (-16.9, 3, -21.4), (-16.9, 26.5, -14.6), 9, 8, perna(7, raizes=[[(.7, 0), (.6, .4), (.3, .75)]]), espelho=True)
membro("coxa_t_e", "coxa_e", (-16.3, 22, 19.4), (-16.3, 49, 25.8), 9.5 // 1 + 1, 12, perna(no=True), espelho=True)
membro("joelho_t_e", "joelho_e", (-16, 13, 31), (-16, 25.5, 19.5), 9, 10, perna(1), espelho=True)
membro("canela_t_e", "canela_e", (-16, 3, 27.4), (-16, 18.5, 29.3), 8, 7, perna(), espelho=True)


def pata(pai, x, z, pre):
    cubo(pai, f"{pre}_tornozelo_e", (x - 5.5, 0, z - 4.5), (x + 5.5, 5, z + 4.5), tronco(0, .15), (x, 0, z), (0, 0, 0), True)
    for i, (dx, giro, comp) in enumerate(((3.6, -4, 10), (-.6, 12, 10), (-4, 34, 8))):      # giro +: abre para fora (-x)
        o = (x + dx, 0, z - 2)
        cubo(pai, f"{pre}_dedo{i}_e", (o[0] - 2, 0, o[2] - comp), (o[0] + 2, 4, o[2]), tronco(0, .15), o, (0, giro, 0), True)
        garra = lambda f, w, h, r: np.array(GARRA, np.uint8)[(np.arange(h)[:, None] // 2 + np.arange(w)[None, :]) % 4]
        cubo(pai, f"{pre}_garra{i}a_e", (o[0] - 1.5, 1, o[2] - comp - 3), (o[0] + 1.5, 4, o[2] - comp), garra, o, (0, giro, 0), True)
        cubo(pai, f"{pre}_garra{i}b_e", (o[0] - 1.5, -1, o[2] - comp - 5), (o[0] + 1.5, 4, o[2] - comp - 3), garra, o, (0, giro, 0), True)


pata("pe_f_e", -17.4, -22, "pf"); pata("pe_t_e", -16, 26.5, "pt")
lamina("canela_f_e", "broto_f_e", (-19, 14, -11), (-20, 28, -3), RC, (1, 0, 0), True); lamina("joelho_t_e", "broto_t_e", (-17, 17, 33), (-18, 28, 38), RB, (1, 0, 0), True)

# ========================================================== asas ========================================================
XA = -N     # "largura" dos ossos da asa = normal do plano dela
def osso_asa(pai, nome, p, q, g, sobra=(0, 0)): membro(pai, nome, p, q, g, g, tronco(0, .22), XA, sobra, True)


osso_asa("asa_e", "umero_e", S, C, 7, (2, 2)); osso_asa("antebraco_e", "radio_e", C, asa(0, 0), 7, (2, 3))
osso_asa("mao_e", "polegar_1_e", asa(-1, 2), asa(-1.5, 9.5), 4); osso_asa("mao_e", "polegar_2_e", asa(-1.5, 9), asa(1, 14), 3.0); osso_asa("mao_e", "polegar_3_e", asa(1, 13), asa(3, 18), 1)
A1, B1, A2, B2, A3, B3 = (25.5, 28.4), (57.8, 40), (32.6, 11), (60.6, 9.8), (29.7, -6.5), (48.3, -19.4)
for k, (a, b, g) in enumerate(((A1, B1, 5), (A2, B2, 4), (A3, B3, 4)), 1):
    o = f"dedo_{k}_e"; pa = {1: (1, 1), 2: (2, 0), 3: (2, -2)}[k]
    osso_asa(o, f"falange_{k}a_e", asa(*pa), asa(*a), g, (0, 1)); osso_asa(o, f"falange_{k}b_e", asa(*a), asa(*b), g - 1, (.5, 0))
    d = np.array(b) - a; d = d / np.linalg.norm(d); osso_asa(o, f"falange_{k}c_e", asa(*b), asa(*(np.array(b) + d * 4 + (0, -1))), 1)
# a membrana de folhas: um desenho só, recortado em quatro panos, um por osso
BORDA = [(-1, 1), A1, B1, (54, 33), (52, 26), (53, 18), B2, (52, 5), (47.5, 0), (46, -6), (47, -14), B3, (42, -20.5), (33, -22), (29.5, -29), (26, -35), (22, -46), (8, -52), (-3, -51), (1, -37), (2.5, -31), (2, -23), (0, -17), (-1, -10)]
T0, T1, U0, U1 = -8, 66, -56, 44
def dentro_poligono(px, py, poly):
    ok = False; j = len(poly) - 1
    for i in range(len(poly)):
        (xi, yi), (xj, yj) = poly[i], poly[j]
        if (yi > py) != (yj > py) and px < (xj - xi) * (py - yi) / (yj - yi) + xi: ok = not ok
        j = i
    return ok
def dist_seg(p, a, b):
    p, a, b = (np.array(v, float) for v in (p, a, b)); t = np.clip((p - a) @ (b - a) / ((b - a) @ (b - a)), 0, 1); return float(np.linalg.norm(p - a - (b - a) * t))
LINHAS = [((0, 0), A1), (A1, B1), ((0, 0), A2), (A2, B2), ((0, 0), A3), (A3, B3), ((0, 0), (13.4, -28.5)), ((13.4, -28.5), (-4, -51))]
enc = [(np.mean([b[0] for b in BORDA]), np.mean([b[1] for b in BORDA]))][0]
def dentro(x, y, folga):
    t, u = T0 + x + .5, U1 - y - .5
    if folga > 0: return all(dentro_poligono(t + a, u + b, BORDA) for a, b in ((-2, 0), (2, 0), (0, 2), (0, -2)))    # a folha não passa muito da borda
    if folga < 0: t, u = enc[0] + (t - enc[0]) * 1.1, enc[1] + (u - enc[1]) * 1.1    # o fundo escuro fica um pouco para dentro da borda
    return dentro_poligono(t, u, BORDA)
def sombra(x, y): return min(1, min(dist_seg((T0 + x, U1 - y), a, b) for a, b in LINHAS) / 7)
MEMBRANA = folhagem(T1 - T0, U1 - U0, dado("membrana"), dentro, sombra)
def abaixo(t, u, a, b):     # abaixo da linha pulso -> a -> b
    if t <= a[0]: lim = a[1] * max(t, 0) / a[0]
    else: lim = a[1] + (b[1] - a[1]) * (t - a[0]) / (b[0] - a[0])
    return u < lim
def pano(t, u):
    if not abaixo(t, u, A2, B2): return 1
    if not abaixo(t, u, A3, B3): return 2
    return 3 if u > -24 - (t - 13) * .35 and t > 0 or u > -20 else 4
donos = np.array([[pano(T0 + x + .5, U1 - y - .5) for x in range(T1 - T0)] for y in range(U1 - U0)])
MA = np.stack([XA, U, T], 1)
if np.linalg.det(MA) < 0: raise SystemExit("base da asa invertida")
for k, dono in ((1, "dedo_1_e"), (2, "dedo_2_e"), (3, "antebraco_e"), (4, "asa_e")):
    mask = donos == k
    for _ in range(9):     # avança bastante por baixo do pano vizinho, para não abrir fresta quando a asa dobra
        m = np.zeros_like(mask); m[1:] |= mask[:-1]; m[:-1] |= mask[1:]; m[:, 1:] |= mask[:, :-1]; m[:, :-1] |= mask[:, 1:]; mask = mask | m
    im = MEMBRANA * mask[..., None]; ys, xs = np.nonzero(im[..., 3]); y0, y1, x0, x1 = ys.min(), ys.max() + 1, xs.min(), xs.max() + 1
    im = im[y0:y1, x0:x1]; o = ASA_W; e = .08; n = (k - 2.5) * .45
    cubo(dono, f"pano_{k}_e", (o[0] - e + n, o[1] + U1 - y1, o[2] + T0 + x0), (o[0] + e + n, o[1] + U1 - y0, o[2] + T0 + x1), plano(im), o, euler(MA), True)


# ================================================= sem faces no mesmo plano ===============================================
def matriz(rx, ry, rz):
    (a, b, c), (d, e, f) = ([fn(math.radians(v)) for v in (rx, ry, rz)] for fn in (math.cos, math.sin))
    return np.array([[b * c, d * e * c - a * f, a * e * c + d * f], [b * f, d * e * f + a * c, a * e * f - d * c], [-e, d * b, a * b]])
def para_separar():
    out = []; nomes = {c["nome"] for c in cubos}
    for c in cubos:
        n = c["nome"]; M = matriz(*c["rot"]); a, b, o = (np.array(c[k]) for k in ("de", "ate", "origem")); p = n[:-2] + {"_e": "_d", "_d": "_e"}[n[-2:]] if n[-2:] in ("_e", "_d") else n + "_d"
        out.append(dict(nome=n, c=o + M @ ((a + b) / 2 - o), M=M, h=(b - a) / 2, faces=tuple(c["faces"]), par=p if p in nomes else n[:-2] if n[:-2] in nomes else None))
    return out


sys.path.insert(1, os.path.join(AQUI, ".."))
from sem_conflito import separar
_mov = separar(para_separar())
for c in cubos:
    if c["nome"] in _mov: m = _mov[c["nome"]]; c["de"] = [float(v) for v in c["de"] + m["min"] + m["anda"]]; c["ate"] = [float(v) for v in c["ate"] + m["max"] + m["anda"]]

# ================================================== atlas, .json e Blockbench ==================================================
def empacotar():
    x = y = alt = 0
    for i in sorted(range(len(telas)), key=lambda i: (-telas[i][0].shape[0], -telas[i][0].shape[1])):
        h, w = telas[i][0].shape[:2]
        if x + w > LARG: x, y, alt = 0, y + alt, 0
        telas[i][1:] = [x, y]; x += w; alt = max(alt, h)
    total = y + alt; H = 64
    while H < total: H *= 2
    atlas = Image.new("RGBA", (LARG, H), (0, 0, 0, 0))
    for img, a, b in telas: atlas.paste(Image.fromarray(img, "RGBA"), (a, b))
    print("atlas", LARG, H, "usado até", total); return atlas


atlas = empacotar()
for c in cubos:
    for f, (i, esp) in list(c["faces"].items()):
        img, x, y = telas[i]; h, w = img.shape[:2]; c["faces"][f] = [x + w, y, x, y + h] if esp else [x, y, x + w, y + h]
from animacoes import ANIMACOES

MONTAR = r"""
(() => {
  const D = __DADOS__;
  for (const p of [...ModelProject.all]) if (p.name === 'mater_natura_gaia') { p.saved = true; p.close(true); }
  newProject(Formats.free);
  Project.name = 'mater_natura_gaia'; Project.texture_width = D.tex[0]; Project.texture_height = D.tex[1];
  const t = new Texture({name: 'mater_natura_gaia.png'}).fromDataURL('data:image/png;base64,' + D.png.split('_').join('/')).add(false);
  t.uv_width = D.tex[0]; t.uv_height = D.tex[1];
  const G = {};
  for (const b of D.ossos) { const g = new Group({name: b.nome, origin: b.pivo}); g.addTo(b.pai ? G[b.pai] : undefined).init(); G[b.nome] = g; }
  for (const c of D.cubos) {
    const faces = {};
    for (const f of ['north','south','east','west','up','down']) faces[f] = c.faces[f] ? {uv: c.faces[f], texture: t.uuid} : {uv: [0,0,0,0], texture: null};
    new Cube({name: c.nome, from: c.de, to: c.ate, origin: c.origem, rotation: c.rot, box_uv: false, autouv: 0, faces}).addTo(G[c.osso]).init();
  }
  for (const [nome, a] of Object.entries(D.anim)) {
    const an = new Animation({name: nome, length: a.duracao, loop: a.modo, snapping: 20}).add(false);
    for (const [osso, canais] of Object.entries(a.ossos)) {
      const ba = an.getBoneAnimator(G[osso]);
      for (const [canal, ks] of Object.entries(canais)) for (const k of ks)
        ba.addKeyframe({channel: canal, time: k[0], interpolation: 'linear', data_points: [{x: k[1], y: k[2], z: k[3]}]});
    }
  }
  Canvas.updateAll();
  return {cubos: Cube.all.length, ossos: Group.all.length, animacoes: Animation.all.length};
})()
"""
if __name__ == "__main__":
    b = io.BytesIO(); atlas.save(b, "PNG"); atlas.save(os.path.join(AQUI, "mater_natura_gaia.png"))
    dados = dict(tex=[LARG, atlas.height], png=base64.b64encode(b.getvalue()).decode().replace("/", "_"), ossos=ossos, cubos=cubos, anim=ANIMACOES)
    import blockbench
    print(blockbench.js(MONTAR.replace("__DADOS__", json.dumps(dados))))
    texto = blockbench.js("Codecs.project.compile({compressed: false})")
    with open(os.path.join(AQUI, "mater_natura_gaia.bbmodel"), "w", encoding="utf-8", newline="\n") as arq: arq.write(texto if isinstance(texto, str) else json.dumps(texto))
