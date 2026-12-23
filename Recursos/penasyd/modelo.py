"""
Penasyd: ossos e caixas do modelo. As medidas (medidas.json) saíram da imagem de referência: a câmera dela foi calibrada pelas
pernas espelhadas e cada caixa foi ajustada pelas próprias quinas; braços, mãos e cauda foram resolvidos como correntes.

1 unidade = 1 texel. Frente = -z; o lado esquerdo do demônio (o que aparece na imagem) é -x. Os dois lados têm as mesmas caixas e
a mesma textura, mas cada um guarda a própria pose, que na imagem é um pouco diferente.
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
def espelho(c, r): return np.array(c, float) * (-1, 1, 1), (r[0], -r[1], -r[2])


def osso(nome, pai, pivo): ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in pivo]))
def caixa(pai, nome, c, tam, tex=None, r=(0, 0, 0), par=False, d=None, mascara=None, tipo="osso"):
    """
    Caixa de centro `c` e tamanho `tam`, girada em torno do próprio centro. `tex` = texels por lado (o tamanho real pode ser quebrado).
    `par`: cria o lado direito com a mesma textura espelhada, no espelho exato ou em `d` = (centro, giro).
    """
    tex = tex or tuple(max(1, round(v)) for v in tam)
    base = dict(osso=pai, nome=nome, c=np.array(c, float), tam=np.array(tam, float), tex=tex, rot=tuple(r), mascara=mascara, tipo=tipo, lado=0); cubos.append(base)
    if par:
        base["lado"] = 1; cd, rd = d or espelho(c, r)
        cubos.append(dict(base, osso=pai[:-2] + "_d" if pai.endswith("_e") else pai, nome=nome + "_d", c=np.array(cd, float), rot=tuple(rd), lado=-1)); base["nome"] = nome + "_e"
def medida(pai, nome, tex=None, par=False, **k):
    m = M[nome]; d = (m["d"]["c"], m["d"]["r"]) if "d" in m else None; caixa(pai, nome, m["c"], m["t"], tex, m["r"], par, d, **k)
def peca(pai, nome, base, c, tam, tex, par=False, **k):
    """Caixa posta no quadro de uma caixa medida (`c` em unidades, a partir do centro dela)."""
    m = M[base]; R = rot(*m["r"]); d = None
    if "d" in m: d = (np.array(m["d"]["c"]) + rot(*m["d"]["r"]) @ (np.array(c, float) * (-1, 1, 1)), m["d"]["r"])
    caixa(pai, nome, np.array(m["c"]) + R @ np.array(c, float), tam, tex, m["r"], par, d, **k)
def ponto(nome, x=0.0, y=0.0, z=0.0, lado="_e"):
    """Um ponto da caixa medida, em meias medidas (y = 1 é o topo)."""
    m = M[nome]; c, r = m["c"], m["r"]
    if lado == "_d":
        c, r = (m["d"]["c"], m["d"]["r"]) if "d" in m else espelho(c, r); x = -x
    return np.array(c) + rot(*r) @ (np.array(m["t"]) / 2 * (x, y, z))


def cresce(nome, **lados):
    """
    Estica uma peça medida só para um lado, no quadro dela, até entrar na vizinha: x/y/z = para menos ou para mais (`x=-.5` = meia
    unidade para fora). O ajuste à imagem não sabe das folgas que ela esconde; é aqui que elas são fechadas.
    """
    m = M[nome]; v = np.array([lados.get(k, 0.0) for k in "xyz"]); m["t"] = [float(a + abs(b)) for a, b in zip(m["t"], v)]
    for q, e in ((m, 1), (m.get("d"), -1)):
        if q: q["c"] = [float(k) for k in np.array(q["c"]) + rot(*q["r"]) @ (v / 2 * (e, 1, 1))]
def aproxima(nome, s):
    """Leva uma peça para mais perto (s < 1) ou mais longe da câmera da imagem: vista dela, nada muda."""
    m = M[nome]; o = np.array(M["camera"][:3]); m["c"] = [float(k) for k in o + (np.array(m["c"]) - o) * s]; m["t"] = [k * s for k in m["t"]]


# as folgas: chifrinho, mandíbula, espinhos do pescoço, esterno, quadril, dedos das mãos e dos pés
aproxima("orelha2", 1.0235); cresce("orelha2", z=-.7)
cresce("ramo2", x=.7); cresce("ramo", x=1.1)
for i, q in (("1", -.6), ("2", -.6), ("3", -1.9)): cresce("esp" + i, y=q)
cresce("vert3", y=-.4); cresce("esterno", z=.5)
M["sacro"]["t"][0] = 13.9
for i in "123": cresce("pe_dedo" + i, z=1.7 if i == "2" else .6); cresce("pe_garra" + i, z=.4); cresce("pe_ponta" + i, y=.35)
for k in "12":
    cresce("mao" + k, y=.4)
    for d in "abc": cresce(f"dedo_{d}1_{k}", y=.6)

# ======================================================== ossos ========================================================
osso("corpo", None, (0, 41, 5)); osso("bacia", "corpo", (0, 41, 5)); osso("cintura", "corpo", (0, 44, 4.7)); osso("torax", "cintura", (0, 50.5, .8))
osso("pescoco_1", "torax", (0, 64.5, -7.4)); osso("pescoco_2", "pescoco_1", (0, 67.8, -10.2)); osso("pescoco_3", "pescoco_2", (0, 70.5, -12.8))
osso("cabeca", "pescoco_3", (0, 74, -16.2)); osso("mandibula", "cabeca", (0, 72, -20.5)); osso("olhos", "cabeca", (0, 77.6, -24.6))
osso("cauda0", "bacia", (0, 37.6, 6.6))
for i in range(1, 11): n = f"cauda{i}" if i < 10 else "clava"; osso(n, f"cauda{i - 1}", ponto(n, z=-1))
for l in ("_e", "_d"):
    osso("ombro" + l, "torax", ponto("ombro", 1, 0, 0, l))
    for k, pai in (("1", "ombro" + l), ("2", "torax")):
        osso("braco" + k + l, pai, ponto("umero" + k, y=1, lado=l)); osso("antebraco" + k + l, "braco" + k + l, ponto("radio" + k, y=1, lado=l))
        osso("mao" + k + l, "antebraco" + k + l, ponto("mao" + k, y=1, lado=l)); osso("polegar" + k + l, "mao" + k + l, ponto("polegar1_" + k, y=1, lado=l))
        osso("dedos" + k + l, "mao" + k + l, ponto("dedo_b1_" + k, y=1, lado=l)); osso("pontas" + k + l, "dedos" + k + l, ponto("dedo_b2_" + k, y=1, lado=l))
    osso("coxa" + l, "bacia", ponto("coxa", y=1, lado=l)); osso("perna" + l, "coxa" + l, ponto("perna", y=1, lado=l) * .5 + ponto("coxa", y=-1, lado=l) * .5)
    osso("canela" + l, "perna" + l, ponto("canela", y=.85, lado=l) * .5 + ponto("perna", y=-.9, lado=l) * .5); osso("pe" + l, "canela" + l, ponto("canela", y=-.92, lado=l))
    osso("artelhos" + l, "pe" + l, ponto("pe", y=-.2, z=-1, lado=l))

# ======================================================== cabeça =======================================================
GC, GR = np.array([0, 72.02, -31.25]), -17.89       # quadro da cabeça: tudo nela está alinhado com o focinho
def cab(pai, nome, c, tam, tex=None, r=(0, 0, 0), **k): caixa(pai, nome, GC + rot(GR, 0, 0) @ np.array(c, float), tam, tex, euler(rot(GR, 0, 0) @ rot(*r)), **k)
medida("cabeca", "focinho", (6, 4, 7)); medida("cabeca", "testa", (9, 2, 3)); medida("cabeca", "topo", (9, 2, 5)); peca("cabeca", "cranio", "cranio", (0, -.5, 0), (7, 5.0, 8), (7, 6, 8)); medida("cabeca", "nuca", (6, 7, 5)); medida("cabeca", "base", (5, 2, 4))
medida("cabeca", "zigoma", (1, 2, 9), par=True)
cab("cabeca", "zigoma_raiz", (-4.05, 1.45, 4.6), (1.9, 1.1, 1.5), par=True)       # prende a maçã do rosto ao crânio
caixa("cabeca", "nuca_baixo", (0, 74.6, -18.1), (4.1, 5.2, 4.0), (4, 5, 4), (-50.7, 0, 0))       # do crânio até a primeira vértebra
cab("cabeca", "goela", (0, -1.3, 7.4), (5, 2.8, 5), (5, 3, 5), tipo="escuro")
cab("cabeca", "dentes_frente", (0, -1.05, -3.6), (6.17, 2.1, 0), (6, 2, 0), mascara=["# # # ", "#     "], tipo="dente")
cab("cabeca", "dentes_lado", (-3.08, -1.05, .08), (0, 2.1, 7.37), (0, 2, 7), mascara=["# # # #", "#      "], tipo="dente", par=True)
for n, t in (("orelha1", (2, 2, 5)), ("orelha2", (1, 1, 4)), ("chifre1", (3, 3, 6)), ("chifre2", (2, 2, 5)), ("chifre3", (2, 2, 5))): medida("cabeca", n, t, par=True, tipo="negro")
peca("mandibula", "queixo", "queixo", (0, 0, .9), (5.27, 3.1, 8.8), (5, 3, 8))
for n in ("ramo", "ramo2"): medida("mandibula", n, (1, 3 if n == "ramo" else 4, 6), par=True)
caixa("mandibula", "articulacao", (0, 72.4, -20.9), (9.4, 2.0, 2.2), (9, 2, 2), (-27, 0, 0))       # a dobradiça: atravessa a goela, no pivô
QC, QR = np.array([0, -5.05, .85]), -7.23
def mand(nome, c, tam, tex, **k): cab("mandibula", nome, QC + rot(QR, 0, 0) @ np.array(c, float), tam, tex, (QR, 0, 0), **k)
mand("dentes_baixo_frente", (0, 2.6, -3.5), (5.27, 2.1, 0), (5, 2, 0), mascara=["     ", " # # "], tipo="dente")
mand("dentes_baixo_lado", (-2.63, 2.6, 0), (0, 2.1, 7), (0, 2, 7), mascara=["#      ", "#  # # "], tipo="dente", par=True)

# ================================================== pescoço e coluna ===================================================
for i, o in ((1, "pescoco_3"), (2, "pescoco_2"), (3, "pescoco_1")): medida(o, f"vert{i}", (4, 5, 4)); peca(o, f"esp{i}", f"esp{i}", (0, -.9, 0), (.95, 3.7, 1.9), (1, 4, 2))
A, Z = np.array([64.4, -7.6]), np.array([47.3, 3.4]); INC = -math.degrees(math.atan2(Z[1] - A[1], A[0] - Z[0]))
for i in range(4):
    m = A + (Z - A) * (i + .5) / 4; n = np.linalg.norm(Z - A) / 4; o = "torax" if i < 3 else "cintura"; caixa(o, f"dorsal{i + 1}", (0, *m), (3.9, n + .4, 3.9), (4, 5, 4), (INC, 0, 0))
    b = m + np.array([math.sin(math.radians(-INC)), math.cos(math.radians(INC))]) * 2.6; caixa(o, f"esp{i + 4}", (0, *b), (.9, 1.8, 1.8), (1, 2, 2), (INC, 0, 0))
medida("cintura", "lombar1", (4, 4, 4)); medida("cintura", "lombar2", (4, 3, 4)); medida("bacia", "raiz", (2, 8, 4)); peca("bacia", "raiz_topo", "raiz", (0, 2.6, 0), (3.9, 3, 3.5), (4, 3, 4))

# ======================================================= tórax =========================================================
medida("torax", "esterno", (3, 12, 1))
for i, (c, r, t) in enumerate(zip(*(M["costelas"][k] for k in "CRT"))):
    # meia costela: a frente até o esterno, a lateral e a volta até a coluna
    c, (w, h, p) = np.array(c), t; R = rot(*r); fr = w if i < 5 else w * .44; h = 1.8 if i else 1.3
    caixa("torax", f"costela{i + 1}", c + R @ (-(w - fr) / 2, 0, -(p - 1) / 2), (fr, h, 1), (round(fr), 2, 1), r, par=True)
    caixa("torax", f"costela{i + 1}l", c + R @ (-(w - 1) / 2, 0, .0), (1.0, h - .02, p - 2), (1, 2, round(p - 2)), r, par=True)
    caixa("torax", f"costela{i + 1}t", c + R @ (-.4, 0, (p - 1) / 2), (w - .8, h - .04, 1), (round(w - 1.5), 2, 1), r, par=True)
medida("ombro_e", "clavicula", (2, 2, 10), par=True); medida("ombro_e", "escapula", (5, 2, 4), par=True); medida("ombro_e", "ombro", (4, 4, 4), par=True); medida("ombro_e", "lam_omb", (2, 6, 5), par=True)

# ======================================================= braços ========================================================
for k in "12":
    medida(f"braco{k}_e", "umero" + k, (3, 16, 3), par=True, tipo="punho"); medida(f"antebraco{k}_e", "radio" + k, (3, 16 if k == "1" else 14, 3), par=True, tipo="negro")
    medida(f"mao{k}_e", "mao" + k, (2, 5, 5), par=True, tipo="negro")
    for d in ("polegar", "dedo_a", "dedo_b", "dedo_c"):
        for j in (1, 2, 3):
            n = f"{d}{j}_{k}"; m = M[n]; g = 1.34 if j < 3 else 1.2; peca((f"polegar{k}_e" if d == "polegar" else f"dedos{k}_e" if j == 1 else f"pontas{k}_e"), n, n, (0, 0, 0), (g, m["t"][1], g), (1, 3 if j < 3 else 2, 1), par=True, tipo="negro")

# ================================================== bacia, pernas e cauda ===============================================
medida("bacia", "sacro", (11, 4, 2)); medida("bacia", "asa", (2, 7, 8), par=True); medida("bacia", "pubis_l", (2, 5, 6), par=True); 
for n, x, y, w, h in (("dentro", 1.86, 0, 1.86, 4.82), ("cima", .43, 1.45, 1.0, 1.93), ("baixo", .43, -1.93, 1.0, .96), ("fora", -1.73, 0, 3.32, 4.82)):      # a placa do púbis tem um furo
    peca("bacia", "pubis_" + n, "pubis_f", (x, y, 0), (w, h, .95), (round(w), round(h), 1), par=True)
caixa("coxa_e", "femur", ponto("coxa", y=1) + (.35, 0, 0), (2.8, 2.6, 2.6), (3, 3, 3), M["coxa"]["r"], par=True, d=(ponto("coxa", y=1, lado="_d") - (.35, 0, 0), M["coxa"]["d"]["r"]) if "d" in M["coxa"] else None)       # a cabeça do fêmur, no encaixe do quadril
peca("coxa_e", "coxa", "coxa", (0, 1.1, 0), (4.18, 15.7, 3.62), (4, 16, 4), par=True); medida("perna_e", "perna", (4, 14, 4), par=True); medida("canela_e", "canela", (4, 12, 3), par=True)
medida("pe_e", "pe", (6, 3, 5), par=True, tipo="negro")
for j in "123": medida("artelhos_e", "pe_dedo" + j, (2, 2, 4), par=True, tipo="negro"); medida("artelhos_e", "pe_garra" + j, (1, 1, 3), par=True, tipo="negro"); medida("artelhos_e", "pe_ponta" + j, (1, 1, 1), par=True, tipo="negro")
A, Z = np.array([37.6, 6.6]), np.array([26.0, 19.7]); INC = math.degrees(math.atan2(A[0] - Z[0], Z[1] - A[1]))
def espinha(o, n, base, i): f = min(1, max(0, (i - 1) / 6)); peca(o, n, base, (0, 2.75 - 1.0 * f, .9 - .8 * f), (.95, 2.4, 2), (1, 2, 2), tipo="osso" if o not in ("cauda8", "cauda9") else "negro")
for i in range(3):      # escondidos pela coxa na imagem; só os espinhos aparecem
    m = A + (Z - A) * (i + .5) / 3; n = f"cauda0{'abc'[i]}"; M[n] = dict(c=(0, *m), r=(INC, 0, 0), t=(3.7, 3.85, 5.95)); medida("cauda0", n, (4, 4, 5)); espinha("cauda0", "espinha_" + n, n, 0)
for i in range(1, 10): medida(f"cauda{i}", f"cauda{i}", (4, 4, 5), tipo="osso" if i < 8 else "negro"); espinha(f"cauda{i}", f"espinha_c{i}", f"cauda{i}", i)
medida("clava", "clava", (4, 5, 8), tipo="negro")
# a clava: lâminas de espinhos em pé e deitadas; (z de, z até, de, até), medidos da frente dela e da face para fora
for i, (a, b, c, d) in enumerate(((2.2, 3.9, 0, 2.9), (3.9, 5.0, 0, 1.9), (6.0, 7.2, 0, 2.7), (7.2, 8.6, 1.9, 4.0))): peca("clava", f"farpa_cima{i}", "clava", (0, 2.63 + (c + d) / 2, (a + b) / 2 - 4.18), (0, d - c, b - a), (0, max(1, round(d - c)), 1), tipo="negro")
for i, (a, b, c, d) in enumerate(((-1.0, .2, -.6, 1.0), (2.1, 3.8, 0, 2.6), (3.8, 4.8, 0, 3.4), (6.1, 7.2, 0, 2.1), (7.2, 8.4, 0, 3.1))): peca("clava", f"farpa_baixo{i}", "clava", (0, -2.63 - (c + d) / 2, (a + b) / 2 - 4.18), (0, d - c, b - a), (0, max(1, round(d - c)), 1), tipo="negro")
for i, (a, b, c, d) in enumerate(((-.6, 1.0, 0, 3.2), (4.2, 5.4, 0, 3.6), (5.0, 6.2, 3.4, 5.4), (6.4, 7.8, 0, 2.5), (8.2, 12.6, -1.4, .2))): 
    for lado, q in (("e", -1), ("d", 1)): peca("clava", f"farpa_{lado}{i}", "clava", (q * (2 + (c + d) / 2), -.3, (a + b) / 2 - 4.18), (d - c, 0, b - a), (max(1, round(d - c)), 0, max(1, round(b - a))), tipo="negro")
