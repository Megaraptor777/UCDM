"""
Tira os conflitos de um modelo: faces de caixas diferentes que caem no mesmo plano tremulam no jogo, porque a placa de vídeo não
sabe qual das duas está na frente. Usado por gaia/construir_modelo.py e made_in_sauron/construir_modelo.py.

Cada caixa é um dict: nome, c (centro), M (matriz, colunas = eixos), h (meias medidas), faces, par (nome da caixa espelhada, ou None).
`separar` procura as faces visíveis a menos de FOLGA uma da outra e afasta uma delas (a da caixa menor) por igual dos dois lados do
corpo: a face entra na caixa, ou sai mais, se já estava para fora; as lâminas (folhas) andam inteiras, na direção delas.
Devolve {nome: {"min": [x, y, z], "max": [...], "anda": [x, y, z]}}, no quadro de cada caixa, sem mexer na textura.
"""
import math
import numpy as np

FOLGA, ALVO, FINO = .18, .26, .12        # em unidades do modelo
FACE = dict(east=(0, 1), west=(0, -1), up=(1, 1), down=(1, -1), south=(2, 1), north=(2, -1))
TROCA = dict(east="west", west="east")


def procurar(cx, folga=FOLGA, passo=.5, angulo=5.0, angulo_fino=5.0, area=.4):
    """[(área, distância média com sinal, ângulo, i, face, j, face)]: a face de i sobre a de j."""
    C = np.array([c["c"] for c in cx]); Ms = np.array([c["M"] for c in cx]); H = np.array([c["h"] for c in cx]); fino = H.min(1) < FINO; raio = np.linalg.norm(H, axis=1); out = []
    def coberto(p, menos):       # pontos dentro de outra caixa: ninguém vê
        q = np.einsum("kji,nkj->nki", Ms, p[:, None] - C[None]); d = (np.abs(q) < H[None] - .01).all(2) & ~fino[None]; d[:, menos] = False; return d.any(1)
    for i, a in enumerate(cx):
        perto = [j for j in range(len(cx)) if j != i and np.linalg.norm(C[i] - C[j]) < raio[i] + raio[j] + .2]
        for f in a["faces"]:
            e, s = FACE[f]; u, v = [k for k in range(3) if k != e]; n = Ms[i][:, e] * s
            alvos = []
            for j in perto:
                for g in cx[j]["faces"]:
                    d = float(n @ Ms[j][:, FACE[g][0]] * FACE[g][1]); os_finos = fino[i] and fino[j]
                    if d < 0 and not os_finos: continue
                    if math.degrees(math.acos(min(1, abs(d)))) < (angulo_fino if os_finos else angulo): alvos.append((j, g, d))
            if not alvos: continue
            pu, pv = (min(passo, H[i][k] / 2) for k in (u, v)); q = np.stack(np.meshgrid(np.arange(-H[i][u] + pu / 2, H[i][u], pu), np.arange(-H[i][v] + pv / 2, H[i][v], pv)), -1).reshape(-1, 2)
            loc = np.zeros((len(q), 3)); loc[:, u], loc[:, v], loc[:, e] = q[:, 0], q[:, 1], H[i][e] * s; p = C[i] + loc @ Ms[i].T
            for j, g, d in alvos:
                e2, s2 = FACE[g]; o = [k for k in range(3) if k != e2]; l = (p - C[j]) @ Ms[j]; fora = l[:, e2] * s2 - H[j][e2]
                ok = (np.abs(fora) < folga) & (np.abs(l[:, o[0]]) < H[j][o[0]]) & (np.abs(l[:, o[1]]) < H[j][o[1]])
                if not ok.any(): continue
                a_ = float((~coberto(p[ok] + n * .03, [i, j])).sum() * pu * pv)
                if a_ > area: out.append((a_, float(fora[ok].mean()), math.degrees(math.acos(min(1, abs(d)))), i, f, j, g))
    return out


def separar(caixas, voltas=8):
    cx = [dict(c, c=np.array(c["c"], float), h=np.array(c["h"], float)) for c in caixas]; onde = {c["nome"]: i for i, c in enumerate(cx)}
    mov = {c["nome"]: dict(min=np.zeros(3), max=np.zeros(3), anda=np.zeros(3)) for c in cx}; vol = [float(np.prod(c["h"])) for c in cx]; H0 = [c["h"].copy() for c in cx]
    def mexe(i, f, quanto):      # quanto > 0: para fora
        c = cx[i]; e, s = FACE[f]; m = mov[c["nome"]]; d = np.zeros(3); d[e] = s * quanto
        if min(c["h"]) < FINO: m["anda"] += d; c["c"] = c["c"] + c["M"] @ d
        else: m["max" if s > 0 else "min"] += d; c["h"][e] += quanto / 2; c["c"] = c["c"] + c["M"] @ (d / 2)
    for volta in range(voltas):
        ruins = procurar(cx); feito = set(); print(f"conflitos, volta {volta}: {len(ruins)}")
        if not ruins: break
        for a, gap, ang, i, f, j, g in sorted(ruins, key=lambda r: (-r[0], r[3])):
            if (vol[i], i) > (vol[j], j): i, f, j, g, gap = j, g, i, f, -gap      # quem se mexe é a menor
            par = cx[i].get("par"); irmas = [(i, f)]
            if par in onde and onde[par] != i: irmas.append((onde[par], TROCA.get(f, f)))
            elif not par and f in TROCA and min(cx[i]["h"]) >= FINO: irmas.append((i, TROCA[f]))
            if any(k in feito for k in irmas) or (j, g) in feito: continue
            fora = gap > .03 and f != "down"; quanto = (ALVO - gap) if fora else -(ALVO + gap)
            if min(cx[i]["h"]) >= FINO and quanto < 0 and cx[i]["h"][FACE[f][0]] + quanto * len(irmas) / 2 < .6 * H0[i][FACE[f][0]]: quanto = ALVO - gap      # fina demais para encolher
            for k in irmas: mexe(*k, quanto); feito.add(k)
    print("sobrou:", [(round(a, 1), cx[i]["nome"], f, cx[j]["nome"], g) for a, _, _, i, f, j, g in procurar(cx)][:12]); return {n: m for n, m in mov.items() if any(np.abs(v).max() > 1e-6 for v in m.values())}
