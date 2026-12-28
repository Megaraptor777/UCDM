"""Lê a pele na imagem de referência, quadradinho por quadradinho, nas quatro vistas, e a grava em pele.json: python ler_imagem.py [peça...]"""
import json, os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import ABERTA, AQUI, CHAO, EIXO, MEIO, U, Z0, Modelo, rot
LONGE = 1e5; LARG, ALT = 1344, 756; FORA = np.array((213.0, 213, 213))
def vista(nome):
    C = pintura.Camera
    return C((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, LONGE, U, LARG, ALT) if nome == "perfil" else C((-1, 0, 0), (0, 0, 1), (0, 0, 0), MEIO, CHAO, LONGE, U, LARG, ALT)
def aberto(m, g=ABERTA):
    """O modelo com a boca aberta, como na imagem."""
    R = rot(-g, 0, 0); return [dict(c, c=EIXO + R @ (c["c"] - EIXO), M=R @ rot(*c["rot"])) if c["osso"] in ("mandibula", "lingua", "folha_barba") else c for c in m.cubos]
# as vistas de cima e de baixo: de onde até onde vai cada peça na imagem, da frente para trás
CIMA = dict(focinho=(672, 744), ponte=(707, 747), miolo=(733, 768), cranio=(764, 792), nuca=(792, 812), pescoco=(800, 862), torax=(857, 951), quadril=(947, 1030), rabo1=(1010, 1088), rabo2=(1083, 1161), rabo3=(1161, 1222), rabo4=(1200, 1274))
BAIXO = dict(bochecha=(733, 792), torax=(857, 951), quadril=(947, 1030), rabo1=(1010, 1088), rabo2=(1083, 1161), rabo3=(1161, 1222), rabo4=(1200, 1274))
GANHO = dict(perfil=1.2, frente=1.0, cima=1.0, baixo=1.0)          # de perfil a imagem está na sombra: a mesma pele é 0,83 da de frente
def letra(a, tipo, onde):
    a = np.minimum(np.array(a) * GANHO[onde], 255)
    if min(a) > 150 or a[0] > 200: return "?"
    ls = pintura.CASCA + ("34" if tipo == "chifre" else "2345" if tipo in ("dedo", "dedinho") else "") if tipo in ("chifre", "dedo", "dedinho", "garra") else pintura.VERDE + pintura.VENTRE + pintura.FOLHA + pintura.CASCA
    if tipo == "ventre": ls = pintura.VENTRE
    p = np.array((.9, 1.3, 1.0)); return min(ls, key=lambda l: (((pintura.CORES[l] - a) * p) ** 2).sum())
def ler(m, img):
    T = pintura.pintar(m)[0] if pintura.PELE else [{f: np.full((*pintura.tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) if c["tipo"] not in ("folha", "leque") else np.zeros((*pintura.tamanho(c["tex"], f)[::-1], 4), np.uint8) for f in pintura.FACES} for c in m.cubos]
    idx = [i for i, c in enumerate(m.cubos) if c["tipo"] != "palpebra"]; todos = aberto(m); cs = [todos[i] for i in idx]; T = [T[i] for i in idx]; P = {}
    for v, fs in (("perfil", ("west",)), ("frente", ("north", "down"))):
        cam = vista(v); _, dono, lado, _ = pintura.tracar(cam, cs, T)
        for i, c in enumerate(cs):
            if c["tipo"] not in ("pele", "dedo", "dedinho", "chifre") or c["lado"] == 1: continue
            for f in fs:
                if f == "down" and c["nome"] not in ("nuca", "pescoco"): continue
                w, h = pintura.tamanho(c["tex"], f); o, a, b, nn = pintura.face(c, f)
                if -(nn @ cam.fr) < .5: continue
                L = []
                for y in range(h):
                    l = ""
                    for x in range(w):
                        q = cam.projeta([o + a * (x + u) / w + b * (y + k) / h for u in (.3, .4, .5, .6, .7) for k in (.3, .4, .5, .6, .7)]).astype(int); q = [(X, Y) for X, Y in q if 0 <= X < LARG and 0 <= Y < ALT and dono[Y, X] == i and lado[Y, X] == pintura.FACES.index(f)]
                        l += "?" if len(q) < 9 else letra(np.median([img[Y, X] for X, Y in q], 0), "ventre" if f == "down" else c["tipo"], v)
                    L.append(l)
                if sum(l.count("?") for l in L) < .85 * w * h: P.setdefault(c["nome"][:-2] if c["lado"] else c["nome"], {})[f] = L
    forma = {(c["nome"][:-2] if c["lado"] else c["nome"]): c for c in m.cubos}
    for face, onde, meio, v in (("up", CIMA, 222.2, "cima"), ("down", BAIXO, 551.4, "baixo")):
        for n, (x0, x1) in onde.items():
            c = forma[n]; w, h = pintura.tamanho(c["tex"], face); larga = c["tam"][0] * U * .855; L = []
            for y in range(h):          # em `up` a primeira fileira é a da frente; em `down`, a de trás
                X = x0 + (x1 - x0) * ((y + .5) / h if face == "up" else 1 - (y + .5) / h); l = ""
                for x in range(w):
                    Y = meio + larga * ((x + .5) / w - .5); s = min(larga / w, (x1 - x0) / h) * .2; q = np.median([img[int(Y + a), int(X + b)] for a in (-s, 0, s) for b in (-s, 0, s)], 0); l += letra(q, "ventre" if face == "down" else "pele", v)
                L.append(l)
            P.setdefault(n, {})[face] = L
    return P
def completa(L):
    """O que estava escondido continua o quadradinho visível mais perto, de preferência na mesma fileira."""
    v = [(y, x) for y, l in enumerate(L) for x, k in enumerate(l) if k != "?"]
    return ["".join(k if k != "?" else L[(p := min(v, key=lambda q: (abs(q[0] - y) * 2.2 + abs(q[1] - x), q)))[0]][p[1]] for x, k in enumerate(l)) for y, l in enumerate(L)] if v else None
def espelha(L, cheio=lambda k: k != "?"):
    """Os dois lados iguais: vale o lado esquerdo de cada fileira, salvo onde ele está escondido."""
    out = []
    for l in L: w = len(l); m = [l[x] if cheio(l[x]) else l[w - 1 - x] for x in range((w + 1) // 2)]; out.append("".join(m) + "".join(m[:w // 2][::-1]))
    return out
A_MAO = dict(          # o que se lê melhor com os olhos, na vista de três quartos, e o que a imagem esconde
    coxa=dict(north=["efHE", "deHF", "edEF", "efEF", "dfHE", "ee6d", "df6d", "egCe", "dfd5", "eDge", "dffe", "dfed", "eeed"], up=["deEE", "eEFE", "dEDE", "EEDD", "DEED", "DDCD", "CDDC", "CCDC"], south=["CDCC", "DCCB", "CCBC", "CBCC", "bCBC", "bbCb", "bcbC", "cbbb", "bcbb", "bbcb", "cbba", "babb", "bbab"]),
    bochecha=dict(north=["cccccccc", "cccccccc", "onnnnnno", "nooooon"[:7] + "n"]),
    queixo=dict(down=["ooooo", "opppo", "npppn", "opopo", "npppn"] + ["nopon", "nooon", "opopo"] * 3),
    cranio=dict(south=["bCccccCb", "bbcccccb", "abccccba", "bbcbbcbb", "abcccbba", "bbbccbbb", "nnmmmmnn"]),
    braco=dict(up=["efe", "dfE", "eEE", "dEd"], south=["2G4", "3GG", "242", "G35", "454", "354", "G4G", "bGb", "bcb"]),
    antebraco=dict(north=["ded"] * 0 or ["eff", "fgf", "egf", "fef", "ffe", "fgg", "egf", "ffe", "dfe", "edd"]),
    palma=dict(south=["bcb", "cbc", "bbc", "cbb", "bBb"], west=["b", "c", "c", "c", "c"], down=["BBB"]))
def limpa(R):
    """O que a leitura trouxe de uma folha ou de um braço que passava na frente."""
    t = R["torax"]["west"]
    for y in range(8, 12): t[y] = t[y].translate(str.maketrans("G23456", "cccddd" if y < 10 else "nnnooo"))
    R["coxa"]["west"] = [l.translate(str.maketrans("lmn", "ccd")) for l in R["coxa"]["west"]]
    for n in ("focinho", "miolo", "cranio"): R[n]["up"] = [l.translate(str.maketrans("lmn", "ccd")) for l in R[n]["up"]]
def monta_pele(P, m):
    R = {}; forma = {(c["nome"][:-2] if c["lado"] else c["nome"]): c for c in m.cubos}
    for n, fs in P.items():
        for f, L in fs.items():
            if f != "west" and not forma[n]["lado"]: L = espelha(L)
            L = completa(L)
            if L: R.setdefault(n, {})[f] = L
    for n, fs in A_MAO.items(): R.setdefault(n, {}).update(fs)
    limpa(R); L = [list(l) for l in R["focinho"]["west"]]; L[1][0] = "K"; L[1][1] = "N"; R["focinho"]["west"] = ["".join(l) for l in L]
    # as peças que nenhuma vista mostra inteiras
    for n, c in forma.items():
        w, h, d = c["tex"]; r = R.setdefault(n, {})
        if c["tipo"] in ("dedo", "dedinho"): r.setdefault("west", ["".join("CGBC"[(y + x // 2) % 4] for x in range(d)) for y in range(h)]); r.setdefault("north", ["DCCB"[y % 4] * w for y in range(h)]); r["down"] = ["B" * w if y % 3 else "C" * w for y in range(d)]; r["up"] = [("HGC4"[y % 4]) * w for y in range(d)] if c["tipo"] == "dedo" else ["C" * w] * d
        elif c["tipo"] == "pele" and "west" not in r: r["west"] = ["".join("bcd"[(x // 2 + y) % 3] for x in range(d)) for y in range(h)]
        if not r: del R[n]
    for n, fs in R.items():
        for f, L in fs.items(): w, h = pintura.tamanho(forma[n]["tex"], f); assert len(L) == h and all(len(l) == w for l in L), (n, f, (w, h), L)
    return R
if __name__ == "__main__":
    m = Modelo(); img = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); R = monta_pele(ler(m, img), m)
    with open(os.path.join(AQUI, "pele.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(R, f, indent=0, sort_keys=True)
    print(len(R), "peças lidas"); [print(n, f, *L, sep="\n  ") for n in sys.argv[1:] for f, L in R[n].items()]
