"""
Royal Saurophaganax: ossos e caixas do modelo. As medidas saíram das vistas da imagem de referência (referencia_vistas.png), em que uma
unidade do modelo tem 6 pixels: cada caixa é dada pela quina da frente e de cima na vista de lado, pela inclinação e pelo tamanho em
pixels; as larguras vêm das vistas de frente e de cima e foram conferidas na imagem em perspectiva (referencia.png).

1 unidade = 1 texel. Frente = -z; o lado esquerdo dele (o que aparece na imagem) é -x. Tudo é simétrico.

O que difere da imagem, a pedido: a canela é mais comprida e entra no calcanhar (na imagem ela acaba antes e sobra um vão atrás do
jarrete); o esporão, que ficava solto, é mais comprido e nasce de dentro do metatarso; e o úmero e a coxa descem até cobrir a ponta do
antebraço e a do joelho.
"""
import math, os, sys
import numpy as np

ossos, cubos = [], []
PX, X0, CHAO = 6.0, 530.0, 526.0        # pixels por unidade; coluna do meio dos pés e linha do chão na vista de lado


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz))
    X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]])
    Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]])
    Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def espelho(c, r): return np.array(c, float) * (-1, 1, 1), (r[0], -r[1], -r[2])
def P(x, y, lado=0.0): return np.array([lado, (CHAO - y) / PX, (x - X0) / PX])        # um pixel da vista de lado, no modelo


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def caixa(pai, nome, c, tam, tex=None, r=(0, 0, 0), par=False, tipo="pele"):
    """Caixa de centro `c` e tamanho `tam`, girada em torno do próprio centro. `par`: cria o lado direito com a mesma textura espelhada."""
    tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=np.array(c, float), tam=np.array(tam, float), tex=tex, rot=tuple(r), mascara=None, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; cd, rd = espelho(c, r); base["nome"] = nome + "_e"
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=np.array(cd, float), rot=tuple(rd), lado=-1))
def lado(pai, nome, ft, a, L, H, W, x=0.0, y=0.0, z=0.0, par=False, **k):
    """Caixa da vista de lado: `ft` = quina da frente e de cima, `a` = inclinação (+ ergue a frente), `L` x `H` em pixels; `W` e `x` em unidades."""
    s, c = math.sin(math.radians(a)), math.cos(math.radians(a)); m = (ft[0] + c * L / 2 - s * H / 2, ft[1] + s * L / 2 + c * H / 2)
    caixa(pai, nome, P(*m, -x), (W, H / PX, L / PX), r=(a, y, z), par=par, **k)
def tras(bt, a, L): s, c = math.sin(math.radians(a)), math.cos(math.radians(a)); return bt[0] - c * L, bt[1] - s * L        # a quina da frente, a partir da de trás
def de(nome): return next(c for c in cubos if c["nome"] == nome)
def ponto(nome, x=0.0, y=0.0, z=0.0):
    """Um ponto da caixa, em meias medidas (y = 1 é o topo)."""
    c = de(nome); return c["c"] + rot(*c["rot"]) @ (c["tam"] / 2 * (x, y, z))
def peca(pai, nome, base, c, tam, tex=None, par=False, **k):
    """Caixa posta no quadro de outra (`c` em unidades, a partir do centro dela)."""
    b = de(base); caixa(pai, nome, b["c"] + rot(*b["rot"]) @ np.array(c, float), tam, tex, b["rot"], par, **k)
def pendura(pai, nome, onde, giro, tam, recuo=0.0, **k):
    """Caixa pendurada no ponto `onde`, com o comprimento em -y local; `recuo` entra na peça de onde ela sai."""
    caixa(pai, nome, np.array(onde) + rot(*giro) @ np.array([0, recuo - tam[1] / 2, 0]), tam, r=giro, **k)


# ======================================================== cabeça =======================================================
CAB = -13.0
lado("cabeca", "focinho", (236.5, 291.5), CAB, 73.2, 31.5, 6.0, tex=(6, 5, 12))
lado("cabeca", "dorso", (243.5, 282.6), CAB, 66, 12, 5.74, tex=(6, 2, 11))          # a fileira vermelha por cima do focinho
lado("cabeca", "cranio", (295.5, 266), -13.5, 47.4, 44, 9.4, tex=(9, 7, 8))
lado("cabeca", "nuca", (299, 262.4), -16.4, 45, 34, 7.2)
lado("cabeca", "crista_nariz1", (241, 272.6), CAB, 17.5, 9, 1.3, tex=(1, 1, 3), tipo="ouro"); lado("cabeca", "crista_nariz2", (237.3, 279.6), CAB, 28, 15, 3.5, tex=(3, 2, 5), tipo="ouro")
for i, (ft, L, H) in enumerate((((286.5, 248.2), 20, 8), ((281.3, 255), 32, 8), ((276, 262), 37, 8), ((272.8, 268.7), 38, 9))): lado("cabeca", f"crista{i + 1}", ft, -5, L, H, 1.04 + .05 * i, x=1.95, tex=(1, 1, round(L / 6)), par=True, tipo="ouro")
lado("mandibula", "queixo", (250.5, 337), -23, 66, 18.4, 5.4, tex=(5, 3, 11)); lado("mandibula", "queixada", (301.5, 312), -22.5, 52, 23, 9.0)
# a boca por dentro: o céu, a garganta e a língua
FT, QT = de("focinho")["tam"], de("queixo")["tam"]
peca("cabeca", "ceu", "focinho", (0, -FT[1] / 2, .2), (FT[0] - .7, .6, FT[2] - 1.0), (5, 1, 11), tipo="escuro")
peca("cabeca", "garganta", "cranio", (0, -de("cranio")["tam"][1] * .3, 0), (5.2, 2.6, 6.6), (5, 3, 7), tipo="escuro")
peca("mandibula", "lingua", "queixo", (0, QT[1] / 2, .5), (QT[0] - .9, .6, QT[2] - 1.3), (4, 1, 10), tipo="escuro")
def dente(pai, nome, base, x, z, alto, larg, fundo, par):
    """Dente de `alto` unidades para fora da gengiva de `base` (para baixo no focinho, para cima no queixo), com a raiz dentro dela."""
    s = -1 if base == "focinho" else 1; peca(pai, nome, base, (x, s * (de(base)["tam"][1] / 2 + alto / 2 - .2), z), (larg, alto + .4, fundo), (1, 2, 1), tipo="dente", par=par)
CIMA = [-FT[2] / 2 + .62 + 1.75 * k for k in range(6)]; BAIXO = [-QT[2] / 2 + .9 + 1.75 * k for k in range(5)]
for k, z in enumerate(CIMA): dente("cabeca", f"dente_cima{k}", "focinho", -FT[0] / 2 + .86, z, (1.05, 1.2, 1.1, 1.0, .9, .8)[k], .72, .95, True)
for k, z in enumerate(BAIXO): dente("mandibula", f"dente_baixo{k}", "queixo", -QT[0] / 2 + .8, z, (1.1, 1.15, 1.1, .95, .8)[k], .68, .9, True)
dente("cabeca", "dente_frente", "focinho", -.6, -FT[2] / 2 + .66, 1.05, .8, .6, True); dente("mandibula", "dente_fundo", "queixo", -.55, -QT[2] / 2 + .66, .85, .7, .6, True)

# ================================================== pescoço e tronco ====================================================
lado("pescoco_3", "pesc1", tras((378, 253), 4.6, 41.6), 4.6, 41.6, 45.8, 7.6, tex=(7, 7, 7)); lado("pescoco_2", "pesc2", (382.5, 260), 41, 65.5, 65, 7.2); lado("pescoco_1", "pesc3", (406, 281), 30, 60, 68, 8.2)
lado("torax", "peito", (418, 292.3), 7.6, 101, 96, 12.3); lado("bacia", "quadril", (502.5, 302), 6.4, 92, 84, 14.8); lado("bacia", "pubis", (497, 377), 2.5, 82, 31, 9.3)

# ======================================================== cauda =========================================================
for i, (bt, a, n, H, h, W) in enumerate((((668.5, 325), 5, 17, 65.6, 11, 10.2), ((760, 339), 4.2, 19, 51.5, 8, 7.8), ((841, 370), 15.3, 17, 37.2, 6, 5.3), ((904, 414), 28.6, 15, 25.5, 4, 3.6))):
    L = n * 5.95; lado(f"cauda{i + 1}", f"cauda{i + 1}", tras(bt, a, L), a, L, H, W, tex=(round(W), h, n))

# ======================================================= pernas =========================================================
ABRE = 8.0        # as pernas abrem um pouco para fora
lado("anca_e", "coxa", (518.5, 316), 10.3, 56, 98, 6.5, x=8.0, y=ABRE, z=-3.0, par=True)
lado("perna_e", "joelho", (506.5, 421), -34, 44.4, 41, 5.7, x=8.1, y=ABRE, par=True)
# a canela da imagem acaba em 455-473: aqui ela segue mais 12 pixels, até dentro do calcanhar, e o calcanhar sobe até ela
lado("perna_e", "canela", (523.1, 437.0), -36, 31.4, 54, 4.7, x=8.15, y=ABRE, par=True)
lado("canela_e", "metatarso", (554.0, 453.6), 15, 27, 62, 5.0, x=8.4, y=ABRE, par=True)
lado("pe_e", "tornozelo", (532.5, 505), 0, 35, 17, 6.5, x=8.6, y=ABRE, par=True)
# os dedos saem do tornozelo e cada um termina na própria garra, reta e centrada na ponta
T0 = ponto("tornozelo_e", y=0)[1]
for j, (x, zb, giro, comp) in dict(meio=(9.0, 2.2, ABRE + 1.0, 7.0), fora=(10.0, 2.2, ABRE + 28.0, 5.9), dentro=(7.4, 1.8, ABRE - 27.0, 6.2)).items():
    R = rot(0, giro, 0); b = np.array([-x, 0, zb]); alt = 2.3 if j == "meio" else 2.2
    c = b + R @ np.array([0, 0, -comp / 2]); caixa("artelhos_e", "dedo_" + j, (c[0], alt / 2, c[2]), (2.1, alt, comp), (2, 2, 6 if j != "meio" else 7), (0, giro, 0), True)
    g = b + R @ np.array([0, 0, -comp - .72]); caixa("artelhos_e", "garra_" + j, (g[0], 1.0, g[2]), (1.72, 1.92, 2.0), (2, 2, 2), (0, giro, 0), True, tipo="garra")
# o esporão: nasce de dentro do metatarso, por trás e por dentro
ESP_ = ponto("metatarso_e", x=.72, y=-.02, z=.55); pendura("canela_e", "esporao", ESP_, (24, 0, 16), (1.4, 4.4, 1.5), .9, par=True); pendura("canela_e", "garra_esporao", ESP_ + rot(24, 0, 16) @ np.array([0, -3.25, 0]), (24, 0, 16), (1.12, 1.6, 1.2), .25, par=True, tipo="garra")

# ======================================================= braços =========================================================
lado("braco_e", "umero", (417.5, 363), -14.4, 25, 41, 3.7, x=7.15, z=-5, par=True); lado("antebraco_e", "radio", (434.9, 391.2), 52, 21.3, 31, 3.2, x=7.42, z=-3, par=True)
PULSO = ponto("radio_e", y=-.86); pendura("mao_e", "palma", PULSO, (50, 0, 12), (2.9, 2.3, 3.3), .6, par=True)
RP = rot(50, 0, 12); NOS = PULSO + RP @ np.array([0, -1.0, 0])
for j, dz, a, c, comp in (("1", -1.0, 54, 28, 5.7), ("2", .05, 34, 24, 6.4), ("3", 1.05, 11, 20, 5.8)):
    g = (a, 0, c); b = NOS + RP @ np.array([0, 0, dz]); pendura("dedos_e", "mao_dedo" + j, b, g, (1.6, comp, 1.3), .6, par=True)
    pendura("dedos_e", "mao_garra" + j, b + rot(*g) @ np.array([0, -comp + .6, 0]), g, (1.32, 1.85, 1.04), .25, par=True, tipo="garra")

# ======================================================== ossos ========================================================
QUADRIL = P(545, 345)
osso("corpo", None, QUADRIL); osso("bacia", "corpo", QUADRIL); osso("torax", "corpo", P(510, 345))
osso("pescoco_1", "torax", P(432, 325)); osso("pescoco_2", "pescoco_1", P(404, 312)); osso("pescoco_3", "pescoco_2", P(372, 290)); osso("cabeca", "pescoco_3", P(348, 281)); osso("mandibula", "cabeca", P(338, 300))
for i, p in enumerate(((588, 350), (664, 358), (757, 367), (836, 389))): osso(f"cauda{i + 1}", f"cauda{i}" if i else "bacia", P(*p))
for l in ("_e", "_d"):
    s = (1, 1, 1) if l == "_e" else (-1, 1, 1); q = lambda x, y, dx: P(x, y, -dx) * s
    osso("braco" + l, "torax", ponto("umero_e", y=.55) * s); osso("antebraco" + l, "braco" + l, (ponto("umero_e", y=-.78) * .5 + ponto("radio_e", y=.72) * .5) * s); osso("mao" + l, "antebraco" + l, PULSO * s); osso("dedos" + l, "mao" + l, NOS * s)
    osso("coxa" + l, "bacia", q(545, 345, 7.8)); osso("anca" + l, "coxa" + l, q(545, 345, 7.8)); osso("perna" + l, "coxa" + l, q(521, 408, 8.1)); osso("canela" + l, "perna" + l, q(566, 464, 8.3)); osso("pe" + l, "canela" + l, q(553, 508, 8.5)); osso("artelhos" + l, "pe" + l, (np.array([-9.0, 1.1, -.6]) * s))


# ================================================ juntas sem degrau ====================================================
def estica(nome, cima=0.0, baixo=0.0):
    """Alonga a caixa (e a do outro lado) em pixels da referência, para cima e para baixo, sem mexer nas articulações."""
    for l in ("_e", "_d"):
        c = de(nome + l); c["c"] = c["c"] + rot(*c["rot"]) @ np.array([0, (cima - baixo) / 2 / PX, 0]); c["tam"] = c["tam"] + (0, (cima + baixo) / PX, 0); c["tex"] = (c["tex"][0], max(1, round(c["tam"][1])), c["tex"][2])
# na imagem o úmero acaba antes da ponta do antebraço, e a coxa antes do joelho: a ponta de cada um ficava à mostra, como um degrau
estica("umero", baixo=10); estica("coxa", baixo=11); estica("joelho", cima=3)


# ================================================= sem faces no mesmo plano ===============================================
def para_separar():
    par = lambda c: None if c["lado"] == 0 else c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")
    return [dict(nome=c["nome"], c=c["c"], M=rot(*c["rot"]), h=np.maximum(c["tam"], .02) / 2, faces=tuple("north south east west up down".split()), par=par(c)) for c in cubos]


sys.path.insert(1, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from sem_conflito import separar
def _separado():
    """O resultado da separação, guardado num arquivo temporário enquanto as caixas não mudam (a conta leva uns 20 s)."""
    import hashlib, pickle, tempfile
    cx = para_separar(); arq = os.path.join(tempfile.gettempdir(), "ucdm_saurophaganax_%s.pkl" % hashlib.sha1(pickle.dumps([(c["nome"], c["c"].tolist(), c["M"].tolist(), c["h"].tolist()) for c in cx])).hexdigest()[:16])
    if os.path.exists(arq): return pickle.load(open(arq, "rb"))
    m = separar(cx); pickle.dump(m, open(arq, "wb")); return m
_mov = _separado()
for c in cubos:
    if c["nome"] in _mov:
        m = _mov[c["nome"]]; c["c"] = c["c"] + rot(*c["rot"]) @ ((m["min"] + m["max"]) / 2 + m["anda"]); c["tam"] = c["tam"] + m["max"] - m["min"]
