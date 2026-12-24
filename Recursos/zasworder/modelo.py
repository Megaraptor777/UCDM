"""
Zasworder: ossos e caixas do modelo. As medidas saíram da imagem de referência: a câmera dela (medidas.json) foi calibrada pelas
quinas do crânio, do peito, dos braços e das pernas espelhadas, e cada peça foi posta onde a imagem a mostra.

1 unidade = 1/16 de bloco antes da escala. Frente = -z; o lado esquerdo dele (o que aparece na imagem) é -x. O corpo é simétrico; só os
dentes da frente e os espinhos das costas alternam, como na imagem. A pedido, a pele fica lisa: sem as placas dos braços e das pernas nem as escamas coloridas das costas, só com os espinhos. Toda peça entra na vizinha: nenhuma fica solta.
"""
import json, math, os
import numpy as np

M = json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "medidas.json"), encoding="utf-8"))
ossos, cubos = [], []


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))


class Quadro:
    """Um lugar com direção: as peças são postas nele com `peca`, e outros quadros saem dele com `em`."""
    def __init__(self, c, r=(0, 0, 0)): self.c = np.array(c, float); self.R = r if isinstance(r, np.ndarray) else rot(*r)
    def p(self, x=0, y=0, z=0): return self.c + self.R @ np.array([x, y, z], float)
    def em(self, c=(0, 0, 0), r=(0, 0, 0)): return Quadro(self.p(*c), self.R @ rot(*r))


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def peca(pai, nome, q, tam, c=(0, 0, 0), r=(0, 0, 0), tex=None, par=False, tipo="pele", dens=1.0):
    """
    Caixa de tamanho `tam` com o centro em `c` do quadro `q`. `dens`: texels por unidade; `par`: cria também o lado direito, no espelho
    exato e com a mesma textura espelhada.
    """
    k = q.em(c, r); e = euler(k.R); tex = tex or tuple(max(1, round(v * dens)) for v in tam)
    base = dict(osso=pai, nome=nome, c=k.c, tam=np.array(tam, float), tex=tex, rot=e, mascara=None, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=k.c * (-1, 1, 1), rot=(e[0], -e[1], -e[2]), lado=-1))


# ======================================================== quadros =======================================================
CRANIO, FOCINHO = Quadro((0, 48.4, -8.0), (-5, 0, 0)), Quadro((0, 46.9, -16.4), (-4.3, 0, 0))
PESC1, PESC2 = Quadro((0, 43.1, -4.7), (-22.6, 0, 0)), Quadro((0, 37.4, -.8), (-45, 0, 0))
PEITO, QUADRIL = Quadro((0, 32.0, 5.0), (-57, 0, 0)), Quadro((0, 25.3, 20.6), (-68, 0, 0))
CAUDA = [Quadro((0, 20.7, 31.2), (23, 0, 0)), Quadro((0, 17.0, 41.8), (13, 0, 0)), Quadro((0, 15.7, 52.4), (1, 0, 0)), Quadro((0, 15.6, 59.4), (0, 0, 0))]
BRACO, ANTE = Quadro((-14.2, 36.6, 3.9), (-37, 2, -12)), Quadro((-26.6, 35.6, 3.5), (-57, -16, 19))
PUNHO = Quadro((-33.2, 33.4, 1.2), (-65, -8, 33))
UMERO, RADIO = Quadro((-9.35, 26.7, 4.2), (5, -2, -27)), Quadro((-12.5, 20.6, -1.2), (-23, 6, -22))
ALGEMA = Quadro((-13.7, 18.7, -6.2), (-21, 2, -19))
COXA, PERNA = Quadro((-8.5, 20.9, 17.5), (23, 8, -11)), Quadro((-10.7, 13.4, 17.9), (-45, -4, -8))
CANELA, PE = Quadro((-11.0, 5.6, 21.8), (18, 5, -4)), Quadro((-11.6, 1.3, 18.8), (0, 6, 0))

# ========================================================= ossos ========================================================
osso("corpo", None, (0, 26, 17)); osso("bacia", "corpo", (0, 26, 17)); osso("torax", "corpo", (0, 28.5, 12.5))
osso("pescoco_1", "torax", PESC2.p(0, -3.6, 0)); osso("pescoco_2", "pescoco_1", PESC1.p(0, -3.6, .4)); osso("cabeca", "pescoco_2", (0, 47.0, -7.0)); osso("mandibula", "cabeca", FOCINHO.p(0, -1.3, 4.6))
for i, c in enumerate(CAUDA): osso(f"cauda{i + 1}", f"cauda{i}" if i else "bacia", c.p(0, 0, (-4.2, -5.2, -4.8, -1.9)[i]))
for l in ("_e", "_d"):
    s = (1, 1, 1) if l == "_e" else (-1, 1, 1)
    for n, pai, p in (("braco", "torax", BRACO.p(6.6)), ("antebraco", "braco", (BRACO.p(-6.4) + ANTE.p(5.6)) / 2), ("lamina", "antebraco", PUNHO.p(1.6)), ("umero", "torax", UMERO.p(0, 4.4, 0)), ("radio", "umero", (UMERO.p(0, -4.6, 0) + RADIO.p(0, 0, 4.4)) / 2),
                      ("gancho", "radio", ALGEMA.p(0, 0, 1.6)), ("coxa", "bacia", COXA.p(0, 5.0, 0)), ("perna", "coxa", (COXA.p(0, -6.3, 0) + PERNA.p(0, 3.2, 0)) / 2), ("canela", "perna", (PERNA.p(0, -3.6, 0) + CANELA.p(0, 3.4, 0)) / 2),
                      ("pe", "canela", (CANELA.p(0, -3.6, 0) * (1, 0, 1) + (0, 2.2, 0))), ("artelhos", "pe", PE.p(0, -.1, -1.6))): osso(n + l, pai if pai in ("torax", "bacia") else pai + l, np.array(p) * s)

# ========================================================= cabeça =======================================================
peca("cabeca", "cranio", CRANIO, (8, 6.3, 7.4), (0, .15, 0), dens=1.5); peca("cabeca", "focinho", FOCINHO, (5.2, 4.8, 13), (0, 0, .5), dens=1.5)
peca("cabeca", "crista", FOCINHO, (3.8, 3.6, 11.6), (0, 3.0, .9), (-19.5, 0, 0), tex=(6, 6, 18), tipo="azul")
# os dentes descem da gengiva do focinho por fora da mandíbula, que fica guardada dentro dele e só aparece quando a boca abre
def dente(nome, x, z, alto, larg=1.15, par=False): peca("cabeca", nome, FOCINHO, (larg, alto + .6, larg), (x, -2.4 - alto / 2 + .3, -6 + z), tex=(2, max(3, round(alto * 1.6)), 2), tipo="dente", par=par)
dente("dente_a", -2.12, .45, 3.6, par=False); dente("dente_b", -2.08, 2.55, 4.6, 1.25, True); dente("dente_c", -2.08, 4.7, 3.6, 1.25, True)
dente("dente_d", -.6, .45, 4.6, 1.25); dente("dente_e", .75, .45, 2.9); dente("dente_f", 2.12, .45, 2.2)
peca("mandibula", "queixo", FOCINHO, (2.4, 1.3, 10.4), (0, -1.6, -.2), tex=(4, 2, 16)); peca("mandibula", "lingua", FOCINHO, (1.8, .3, 9.6), (0, -.9, -.2), tex=(3, 1, 14), tipo="boca")
peca("cabeca", "ceu", FOCINHO, (2.6, .24, 9.6), (0, -2.38, .4), tex=(4, 1, 14), tipo="boca")
def chifre(nome, de, ate, lado, tipo):
    """Prisma de `lado` unidades entre dois pontos, com a raiz `de` dentro da cabeça."""
    de, ate = np.array(de, float), np.array(ate, float); y = (ate - de) / np.linalg.norm(ate - de); z = np.array([0, 0, 1.0]); z = z - y * (z @ y); z /= np.linalg.norm(z)
    peca("cabeca", nome, Quadro((de + ate) / 2, np.stack([np.cross(y, z), y, z], 1)), (lado, np.linalg.norm(ate - de), lado), par=True, tipo=tipo)
chifre("chifre_roxo", (-3.5, 49.3, -6.0), (-7.3, 56.0, -2.4), 2.3, "roxo"); chifre("chifre_azul", (-1.8, 49.4, -6.0), (-5.2, 57.6, -5.4), 2.2, "azul")

# ==================================================== pescoço e tronco ==================================================
peca("pescoco_2", "pescoco_alto", PESC1, (6.4, 9.6, 6.2), (0, .3, 0)); peca("pescoco_1", "pescoco_baixo", PESC2, (7.0, 7.6, 7.0), (0, -.9, .2))
peca("torax", "peito", PEITO, (12.4, 17.2, 11), (0, -2.7, 0)); peca("bacia", "quadril", QUADRIL, (9.8, 14.0, 10), (0, .6, 0))
for i, t in enumerate(((7.2, 8.4, 12.4), (5.8, 6.2, 13.0), (4.2, 4.0, 11.4))): peca(f"cauda{i + 1}", f"cauda{i + 1}", CAUDA[i], t)
peca("cauda4", "ponta", CAUDA[3], (3.2, 2.9, 4.6))
def na_pele(o, d):
    """Desliza `o` contra a direção `d` até ele ficar dentro do couro: a raiz de cada espinho nunca fica solta."""
    dentro = lambda p: any((np.abs(rot(*c["rot"]).T @ (p - c["c"])) < c["tam"] / 2).all() for c in cubos if c["tipo"] == "pele")
    o = o + d * 4
    for _ in range(400):
        if dentro(o): return o
        o = o - d * .05
    raise ValueError("espinho longe do corpo")
# os espinhos das costas: uma fileira só, no meio do corpo, com o mesmo espaço entre um e outro, azul e roxo alternados; crescem do
# pescoço aos ombros e diminuem até a cauda. A linha por onde passam: (osso, y, z, comprimento, inclinação para trás)
DORSO = (("pescoco_2", 47.4, -2.2, 4.6, 40), ("pescoco_2", 43.0, -.4, 5.8, 39), ("pescoco_1", 38.8, 2.4, 6.8, 38), ("torax", 37.2, 6.8, 7.6, 46), ("torax", 33.6, 12.8, 7.2, 56), ("bacia", 29.6, 19.2, 6.5, 60),
         ("bacia", 26.6, 25.0, 6.0, 64), ("cauda1", 22.8, 32.4, 5.4, 60), ("cauda2", 19.0, 43.0, 4.6, 52), ("cauda3", 17.0, 52.6, 3.9, 44))
linha = np.array([d[1:] for d in DORSO], float); passo = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(linha[:, :2], axis=0).T))]); ESPINHOS = 15
for i, u in enumerate(np.linspace(0, passo[-1], ESPINHOS)):
    y, z, comp, inc = (float(np.interp(u, passo, linha[:, k])) for k in range(4)); lado = 1.2 + comp * .1; q = Quadro((0, y, z), (inc, 0, 0)); q.c = na_pele(q.c, q.R[:, 1])
    osso_ = next(c["osso"] for c in cubos if c["tipo"] == "pele" and (np.abs(rot(*c["rot"]).T @ (q.c - c["c"])) < c["tam"] / 2 + .01).all())
    peca(osso_, f"espinho{i + 1}", q, (lado, comp, lado), (0, comp / 2 - 1.0, 0), tex=(2, round(comp), 2), tipo=("azul", "roxo")[i % 2])

# ================================================ braços das lâminas ===================================================
peca("braco_e", "braco", BRACO, (17.0, 3.4, 4.2), (1.3, 0, 0), par=True)
peca("antebraco_e", "antebraco", ANTE, (13.6, 3.3, 3.8), par=True)
METAL = dict(par=True, tipo="metal", dens=2)
peca("lamina_e", "punho", PUNHO, (4.2, 4.0, 4.4), **METAL); peca("lamina_e", "aba", PUNHO, (1.6, 1.0, 2.2), (2.6, 1.7, 1.25), **METAL)
peca("lamina_e", "lamina", PUNHO, (15.6, 1.12, 3.6), (-8.8, .9, -1.0), **METAL); peca("lamina_e", "placa", PUNHO, (4.8, .6, 2.5), (-4.2, 1.55, -.1), **METAL)
for i, (x, z, y) in enumerate(((1.0, 1.1, 2.1), (-.7, -1.2, 2.1), (-3.2, .1, 1.9), (-5.3, -.1, 1.9))): peca("lamina_e", f"rebite{i + 1}", PUNHO, (.8, .5, .8), (x, y, z), (0, 0, 0), tex=(2, 1, 2), par=True, tipo="rebite")
peca("lamina_e", "farpa", PUNHO, (1.8, .96, 3.6), (-2.2, .9, -2.8), (0, 14, 0), **METAL)
for i, (x, l) in enumerate(((-5.2, 2.0), (-8.3, 2.0), (-11.4, 2.1), (-14.5, 2.2))): peca("lamina_e", f"serra{i + 1}", PUNHO, (l, .96, l), (x, .9, -2.8), (0, 45, 0), **METAL)
PONTA = PUNHO.em((-15.6, .9, .8), (0, -45, 0))       # (cada peça é mais fina que a anterior: duas faces no mesmo plano piscariam) daqui a lâmina quebra para dentro e afina em degraus até a ponta
for i, (a, b, larg) in enumerate(((-.1, 2.2, 3.2), (1.8, 4.2, 2.5), (3.8, 6.2, 1.7), (5.8, 8.2, .9))): peca("lamina_e", f"ponta{i + 1}", PONTA, (b - a, (.8, .64, .5, .36)[i], larg), (-(a + b) / 2, 0, -larg / 2 - .08 * i), **METAL)

# ================================================ braços dos ganchos ===================================================
peca("umero_e", "umero", UMERO, (3.2, 11.4, 4.8), par=True)
peca("radio_e", "radio", RADIO, (3.4, 3.6, 11.0), par=True); peca("gancho_e", "algema", ALGEMA, (4.2, 4.4, 4.4), **METAL)
CURVA = ((0, -1.4), (.4, -5.0), (3.0, -7.8), (3.4, -11.8), (1.2, -14.8), (-2.2, -15.2), (-4.6, -12.6), (-4.8, -9.4)); GROSSO = (2.5, 2.6, 2.6, 2.5, 2.3, 1.8, 1.1)
for i, (a, b) in enumerate(zip(CURVA, CURVA[1:])):
    dy, dz = b[0] - a[0], b[1] - a[1]; n = math.hypot(dy, dz); g = GROSSO[i]
    peca("gancho_e", f"gancho{i + 1}", ALGEMA, ((2.76, 2.6, 2.44, 2.28, 2.12, 1.72, 1.06)[i], g, n + (g * .55 if i < 6 else .9)), (0, (a[0] + b[0]) / 2, (a[1] + b[1]) / 2), (math.degrees(math.atan2(dy, -dz)), 0, 0), **METAL)

# ======================================================== pernas ========================================================
peca("coxa_e", "coxa", COXA, (5.3, 14.6, 7.0), par=True)
peca("perna_e", "perna", PERNA, (4.4, 9.8, 4.4), par=True); peca("canela_e", "canela", CANELA, (4.2, 9.4, 4.2), par=True)
peca("pe_e", "pe", PE, (5.4, 2.4, 5.0), par=True, tipo="casco"); peca("pe_e", "esporao", PE, (1.1, 1.5, 1.7), (0, .1, 3.0), par=True, tipo="garra")
for j, x, g in ((1, 1.75, -16), (2, 0, 3), (3, -1.75, 20)):
    D = PE.em((x, -.3, -1.4), (0, g, 0)); base = -1.0 if j != 2 else -.86; peca("artelhos_e", f"dedo{j}", D, (1.9, 1.9, 4.6), (0, .95 + base, -1.9), par=True, tipo="casco")
    peca("artelhos_e", f"garra{j}", D, (1.25, 1.5, 1.7), (0, .87 + base, -4.7), par=True, tipo="garra")
