"""
Made In Sauron: ossos e caixas do modelo. As medidas (medidas.json) saíram da imagem de referência: a câmera dela foi calibrada
pelas pernas espelhadas, pelo peito e pelo focinho, e cada caixa foi ajustada pelas próprias quinas (erro médio de 1 pixel).

1 unidade = 1 texel. Frente = -z; o lado esquerdo dele (o que aparece na imagem) é -x. Tudo é simétrico.

O que difere da imagem, a pedido: as mãos são normais (três dedos com garra, de lado) e os dois texels de cada olho são verdes.
Ele fica de pé, como na imagem; a postura semi-quadrúpede aparece nas animações em que o corpo se abaixa até as mãos.
"""
import json, math, os, sys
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
def caixa(pai, nome, c, tam, tex=None, r=(0, 0, 0), par=False, d=None, mascara=None, tipo="pele"):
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



# as emendas: cada peça entra na vizinha (o ajuste à imagem não sabe do que ela esconde)
cresce("peito", z=8.2)
for i, y0, y1 in ((1, 1.2, 0), (2, 0, 1.0), (3, .15, 1.2)): cresce(f"pesc{i}", y=-y0) if y0 else None; cresce(f"pesc{i}", y=y1) if y1 else None
cresce("focinho", z=1.5); cresce("queixo", z=1.5); cresce("coxa", y=-.6); cresce("canela", y=-.8); cresce("chifre1", x=.9); cresce("chifre2", x=.6); cresce("chifre2", z=-.5); cresce("vela", y=-1.1)
cresce("cauda1", z=-3.0)
for i, z in ((2, 4.5), (3, 4.6), (4, 3.6), (5, 4.6), (6, 2.6)): cresce(f"cauda{i}", z=-z)
# na imagem as garras dos pés saem do lado dos dedos: aqui cada dedo pisa no chão e termina na própria garra, reta e centrada na ponta
for j in "123":
    m = M["dedo" + j]; m["r"] = [-3.0, m["r"][1], 0.0]; m["t"][1] = 2.0; cresce("dedo" + j, z=1.2); T, q = m["t"], rot(*m["r"]); m["c"][1] += .05 - min(ponto("dedo" + j, y=-1, z=z)[1] for z in (-1, 1))
    g = (T[0] - .35, 1.45, 2.1); M["garra" + j] = dict(c=[float(v) for v in np.array(m["c"]) + q @ np.array([0, (g[1] - T[1]) / 2 + .1, -T[2] / 2 - .55])], r=list(m["r"]), t=list(g))

# os braços são os da imagem; as mãos, não: três dedos normais e compridos que saem do punho, de lado (palma para dentro), que as animações viram
cresce("umero", y=-.6); cresce("radio", y=.5)
OMBRO, COTOVELO, PULSO = ponto("umero", y=.62, x=.6), ponto("umero", y=-.8) * .5 + ponto("radio", y=.8) * .5, ponto("radio", y=-.92)
def pendura(nome, de, giro, tam, recuo=0.0):
    """Caixa medida pendurada no ponto `de`, com o comprimento em -y local; `recuo` entra na peça de onde ela sai."""
    M[nome] = dict(c=[float(v) for v in np.array(de) + rot(*giro) @ np.array([0, recuo - tam[1] / 2, 0])], r=[float(v) for v in giro], t=[float(v) for v in tam])
MAO, CURVA = 8.0, 12.0       # inclinação da palma para a frente e quanto os dedos se curvam para dentro
pendura("mao", PULSO, (MAO, 0, 0), (2.9, 1.8, 4.0), .9); NOS = PULSO + rot(MAO, 0, 0) @ np.array([0, -.4, 0])
for j, dz, g in (("1", -1.3, 11), ("2", 0, 0), ("3", 1.3, -11)):
    R = rot(MAO, 0, 0) @ rot(0, 0, CURVA) @ rot(g, 0, 0); f = euler(R); de = NOS + rot(MAO, 0, 0) @ np.array([0, 0, dz])
    pendura("mao_dedo" + j, de, f, (1.9, 6.2, 1.5), .5); pendura("mao_garra" + j, de + R @ np.array([0, -5.4, 0]), f, (1.4, 1.9, 1.15), .3)

# ======================================================== ossos ========================================================
QUADRIL = np.array([0, 27.5, 12.0])
osso("corpo", None, QUADRIL); osso("bacia", "corpo", QUADRIL); osso("torax", "corpo", (0, 28.5, 7.0)); osso("vela", "torax", (0, 35.0, 5.0))
osso("pescoco_1", "torax", (0, 27.0, -6.0)); osso("pescoco_2", "pescoco_1", ponto("pesc3", y=-.72)); osso("pescoco_3", "pescoco_2", ponto("pesc2", y=-.8)); osso("pescoco_4", "pescoco_3", ponto("pesc1", y=-.25, z=.45))
osso("cabeca", "pescoco_4", (0, 47.5, -24.6)); osso("mandibula", "cabeca", (0, 46.0, -23.8))
for i in range(1, 7): osso(f"cauda{i}", f"cauda{i - 1}" if i > 1 else "bacia", ponto(f"cauda{i}", z=-.8))
for l in ("_e", "_d"):
    s = (1, 1, 1) if l == "_e" else (-1, 1, 1)
    osso("braco" + l, "torax", OMBRO * s); osso("antebraco" + l, "braco" + l, COTOVELO * s); osso("mao" + l, "antebraco" + l, PULSO * s); osso("dedos" + l, "mao" + l, NOS * s)
    osso("coxa" + l, "bacia", ponto("coxa", y=.55, lado=l)); osso("perna" + l, "coxa" + l, ponto("perna", y=.72, lado=l)); osso("canela" + l, "perna" + l, ponto("perna", y=-.78, lado=l) * .5 + ponto("canela", y=.8, lado=l) * .5)
    osso("pe" + l, "canela" + l, ponto("pe", y=.5, lado=l)); osso("artelhos" + l, "pe" + l, ponto("pe", y=-.2, z=-.8, lado=l))

# ======================================================== cabeça =======================================================
# o crânio da imagem tem 8 texels de altura: os 5 de cima são da cabeça e os 3 de baixo abrem com a mandíbula
H = M["cranio"]["t"][1]; W, D = M["cranio"]["t"][0], M["cranio"]["t"][2]
medida("cabeca", "focinho", (5, 4, 10)); peca("cabeca", "cranio", "cranio", (0, H * 3 / 16, 0), (W, H * 5 / 8, D), (7, 5, 7))
peca("cabeca", "garganta", "cranio", (0, -H * .14, -.9), (W - 2.8, H * .32, D + 1.4), (4, 3, 8), tipo="escuro")        # o fundo da boca, atrás da mandíbula
peca("cabeca", "ceu", "focinho", (0, -M["focinho"]["t"][1] / 2 - .02, .2), (M["focinho"]["t"][0] - .6, .3, M["focinho"]["t"][2] - .8), (5, 1, 9), tipo="escuro")
FT = M["focinho"]["t"]
# os dentes são cubos presos nas gengivas: os de cima descem por fora do queixo e os de baixo sobem nos vãos entre eles
QT = M["queixo"]["t"]
def dente(pai, nome, base, x, z, alto, larg, fundo, par):
    """Dente de `alto` unidades para fora da gengiva de `base` (para baixo no focinho, para cima no queixo), com a raiz dentro dela."""
    s = -1 if base == "focinho" else 1; peca(pai, nome, base, (x, s * (M[base]["t"][1] / 2 + alto / 2 - .2), z), (larg, alto + .4, fundo), (1, 2, 1), tipo="dente", par=par)
def no_queixo(z): return float((rot(*M["queixo"]["r"]).T @ (np.array(M["focinho"]["c"]) + rot(*M["focinho"]["r"]) @ np.array([0, -FT[1] / 2, z]) - M["queixo"]["c"]))[2])
LADO = [-FT[2] / 2 + .5 + 1.85 * k for k in range(5)]
for k, z in enumerate(LADO): dente("cabeca", f"dente_cima{k}", "focinho", -FT[0] / 2 + .3, z, 1.75 if k == 0 else 1.35, .7, .95, True)
for k, z in enumerate(LADO[1:]): dente("mandibula", f"dente_baixo{k}", "queixo", -QT[0] / 2 + .36, no_queixo(z - .925), .95, .6, .85, True)
dente("cabeca", "dente_meio", "focinho", 0, -FT[2] / 2 + .35, 1.2, .8, .6, False); dente("cabeca", "dente_frente", "focinho", -1.22, -FT[2] / 2 + .35, 1.2, .8, .6, True)
medida("cabeca", "crista", (1, 5, 9), par=True, tipo="ouro")
for n, t in (("chifre1", (2, 3, 6)), ("chifre2", (3, 3, 3)), ("chifre3", (2, 2, 5))): medida("cabeca", n, t, par=True, tipo="ouro")
medida("mandibula", "queixo", (4, 2, 10)); peca("mandibula", "queixada", "cranio", (0, -H * 5 / 16, 0), (W - .02, H * 3 / 8, D - .02), (7, 3, 7))
peca("mandibula", "lingua", "queixo", (0, M["queixo"]["t"][1] / 2 + .02, .4), (M["queixo"]["t"][0] - .8, .3, M["queixo"]["t"][2] - 1.2), (4, 1, 9), tipo="escuro")

# ================================================== pescoço, tronco e vela ===============================================
for i, o, t in ((4, "pescoco_1", (8, 13, 9)), (3, "pescoco_2", (7, 11, 8)), (2, "pescoco_3", (7, 10, 7)), (1, "pescoco_4", (6, 8, 8))): medida(o, f"pesc{i}", tuple(max(1, round(v)) for v in M[f"pesc{i}"]["t"]))
medida("torax", "peito", (12, 14, round(M["peito"]["t"][2]))); medida("bacia", "quadril", (11, 14, 12))
medida("vela", "vela", (0, 25, 39), mascara=M["vela_mascara"][:22] + [M["vela_mascara"][21]] * 3, tipo="ouro")

# ================================================== braços e pernas =====================================================
medida("braco_e", "umero", (3, round(M["umero"]["t"][1]), 5), par=True); medida("antebraco_e", "radio", (3, round(M["radio"]["t"][1]), 4), par=True); medida("mao_e", "mao", (3, 2, 4), par=True)
medida("coxa_e", "coxa", (5, 16, 8), par=True); medida("perna_e", "perna", (4, 10, 5), par=True); medida("canela_e", "canela", (4, 9, 4), par=True); medida("pe_e", "pe", (5, 3, 4), par=True)
for j in "123":
    medida("dedos_e", "mao_dedo" + j, (2, 6, 2), par=True); medida("dedos_e", "mao_garra" + j, (1, 2, 1), par=True, tipo="garra")
    medida("artelhos_e", "dedo" + j, (2, 2, 6), par=True); medida("artelhos_e", "garra" + j, (1, 2, 2), par=True, tipo="garra")

# ======================================================== cauda =========================================================
for i in range(1, 7): t = M[f"cauda{i}"]["t"]; medida(f"cauda{i}", f"cauda{i}", (max(2, round(t[0])), max(2, round(t[1])), round(t[2])))
# os espinhos: o contorno de cada um na imagem (x de, x até, topo), levado ao plano do meio da cauda
_o = np.array(M["camera"][:3]); _g, _i, _f, _cx, _cy = M["camera"][3:8]; _fr = np.array([math.cos(_i) * math.sin(_g), -math.sin(_i), math.cos(_i) * math.cos(_g)]); _di = np.cross(_fr, [0, 1, 0]); _di /= np.linalg.norm(_di); _ci = np.cross(_di, _fr)
def no_meio(x, y): d = _fr * _f + _di * (x - _cx) - _ci * (y - _cy); return _o - d * _o[0] / d[0]
ESPINHOS = {1: ((685, 698, 331), (718.5, 729.5, 344)), 2: ((743, 755, 351), (761, 774, 359.5), (774, 779.5, 351), (792, 803, 356)), 3: ((803, 814, 360), (814.5, 820, 349), (826, 837, 354.5), (832.5, 838, 344.5)),
            4: ((921, 926.5, 348.5),), 5: ((932, 938, 353), (938.5, 949, 347), (958, 964, 361), (965, 970.5, 356)), 6: ((983, 988, 375), (993, 998, 386.5), (999.5, 1003, 384), (1007.5, 1011.5, 393))}
for i, es in ESPINHOS.items():
    m = M[f"cauda{i}"]; R = rot(*m["r"]); q = lambda x, y: R.T @ (no_meio(x, y) - m["c"])
    for j, (x0, x1, y) in enumerate(es):
        a, b = q(x0, y), q(x1, y + 1.5); topo, z0, z1 = max(a[1], b[1]), a[2], b[2]; base = m["t"][1] / 2 - .5; z = min((z0 + z1) / 2, m["t"][2] / 2 - (z1 - z0) / 2)
        peca(f"cauda{i}", f"espinho{i}{'abcd'[j]}", f"cauda{i}", (0, (topo + base) / 2, z), (.5, topo - base, z1 - z0), (1, max(1, round(topo - base)), max(1, round(z1 - z0))))


# ================================================= sem faces no mesmo plano ===============================================
def para_separar():
    par = lambda c: None if c["lado"] == 0 else c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")
    return [dict(nome=c["nome"], c=c["c"], M=rot(*c["rot"]), h=np.maximum(c["tam"], .02) / 2, faces=("east", "west") if c["tam"][0] == 0 else tuple("north south east west up down".split()), par=par(c)) for c in cubos]


sys.path.insert(1, os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
from sem_conflito import separar
_mov = separar(para_separar())
for c in cubos:
    if c["nome"] in _mov:
        m = _mov[c["nome"]]; c["c"] = c["c"] + rot(*c["rot"]) @ ((m["min"] + m["max"]) / 2 + m["anda"]); c["tam"] = c["tam"] + m["max"] - m["min"]
