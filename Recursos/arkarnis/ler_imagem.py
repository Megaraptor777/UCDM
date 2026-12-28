"""Lê a pele na imagem de referência, quadradinho por quadradinho, nas quatro vistas, e a grava em pele.json: python ler_imagem.py [peça...]"""
import json, os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import ABERTA, AQUI, CHAO, EIXO, MEIO, U, Z0, Modelo, rot
LONGE = 1e5
def vista(nome, A=1125):
    C = pintura.Camera
    return C((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, LONGE, U, 2000, A) if nome == "perfil" else C((-1, 0, 0), (0, 0, 1), (0, 0, 0), MEIO, CHAO, LONGE, U, 2000, A)
def aberto(m, g=ABERTA):
    """O modelo com a boca aberta, como na imagem."""
    R = rot(-g, 0, 0); return [dict(c, c=EIXO + R @ (c["c"] - EIXO), M=R @ rot(*c["rot"])) if c["osso"] in ("mandibula", "lingua") else c for c in m.cubos]
# as vistas de cima e de baixo mostram o corpo esticado: de que altura a que altura da imagem vai cada peça, da frente para trás
CIMA = dict(focinho=(69, 169), ponte=(146, 197), testa=(157, 200), coroa=(168, 212), cranio=(192, 236), face=(150, 190), nuca=(204, 309), pescoco=(258, 358), torax=(358, 521), barriga=(480, 572), quadril=(571, 681), rabo1=(636, 771), rabo2=(725, 850), rabo3=(818, 928), rabo4=(928, 1038))
BAIXO = dict(queixo=(103, 188), queixada=(156, 238), nuca=(199, 304), pescoco=(258, 358), peito=(358, 474), torax=(358, 521), barriga=(470, 556), quadril=(546, 655), rabo1=(632, 768), rabo2=(722, 847), rabo3=(818, 929), rabo4=(929, 1039))
def letra(a, tipo):
    r, g, b = a; ls = "PQRSTU" if tipo in ("chifre", "garra", "espinho") else pintura.PELE_
    if tipo not in ("chifre", "garra", "espinho"):
        if r > 95 and r - b > 35: return "?" if g > 60 else "r"          # osso por cima, ou vermelho vivo
        if r - max(g, b) > 9 and r > 28: return "s"
        if max(a) > 110: return "?"
    elif r < 70: return "?"
    k = a @ (.3, .59, .11); return min(ls, key=lambda l: abs(pintura.CORES[l] @ (.3, .59, .11) - k))
def ler(m, img):
    cs = [c for c in aberto(m) if c["tipo"] != "palpebra"]; P = {}
    for v, f in (("perfil", "west"), ("frente", "north")):
        cam = vista(v); _, dono, lado, _ = pintura.tracar(cam, cs)
        for i, c in enumerate(cs):
            if c["tipo"] in ("dente", "gengiva", "goela", "lingua", "olho", "racha", "gola") or c["lado"] == 1: continue
            w, h = pintura.tamanho(c["tex"], f); o, a, b, nn = pintura.face(c, f)
            if -(nn @ cam.fr) < .5: continue
            L = []
            for y in range(h):
                l = ""
                for x in range(w):
                    q = cam.projeta([o + a * (x + u) / w + b * (y + k) / h for u in (.3, .4, .5, .6, .7) for k in (.3, .4, .5, .6, .7)]).astype(int); q = [(X, Y) for X, Y in q if 0 <= X < 2000 and 0 <= Y < 1125 and dono[Y, X] == i and lado[Y, X] == pintura.FACES.index(f)]
                    l += "?" if len(q) < 9 else letra(np.median([img[Y, X] for X, Y in q], 0), c["tipo"])
                L.append(l)
            if sum(l.count("?") for l in L) < .85 * w * h: P.setdefault(c["nome"][:-2] if c["lado"] else c["nome"], {})[f] = L
    forma = {(c["nome"][:-2] if c["lado"] else c["nome"]): c for c in m.cubos}
    for face, onde, meio in (("up", CIMA, 1286.0), ("down", BAIXO, 1747.2)):
        for n, (y0, y1) in onde.items():
            c = forma[n]; w, h = pintura.tamanho(c["tex"], face); larga = c["tam"][0] * U; x0 = meio - larga / 2 - (c["c"][0] * U if c["lado"] else 0) * (1 if face == "up" else 1); x0 = meio - abs(c["c"][0]) * U - larga / 2; L = []
            for y in range(h):          # em `up` a primeira fileira é a da frente; em `down`, a de trás
                Y = y0 + (y1 - y0) * ((y + .5) / h if face == "up" else 1 - (y + .5) / h); l = ""
                for x in range(w):
                    X = x0 + larga * (x + .5) / w; s = min(larga / w, (y1 - y0) / h) * .22; q = np.median([img[int(Y + a), int(X + b)] for a in (-s, 0, s) for b in (-s, 0, s)], 0); l += letra(q, "pele")
                L.append(l)
            P.setdefault(n, {})[face] = L
    return P
def completa(L):
    """O que estava escondido continua o quadradinho visível mais perto, de preferência na mesma fileira."""
    v = [(y, x) for y, l in enumerate(L) for x, k in enumerate(l) if k != "?"]
    return ["".join(k if k != "?" else L[(p := min(v, key=lambda q: (abs(q[0] - y) * 2.2 + abs(q[1] - x), q)))[0]][p[1]] for x, k in enumerate(l)) for y, l in enumerate(L)] if v else None
def espelha(L):
    """Os dois lados iguais: vale o lado esquerdo de cada fileira, salvo onde ele está escondido."""
    out = []
    for l in L: w = len(l); m = [l[x] if l[x] != "?" else l[w - 1 - x] for x in range((w + 1) // 2)]; out.append("".join(m) + "".join(m[:w // 2][::-1]))
    return out
A_MAO = dict(          # o que se lê melhor com os olhos: o rosto e o que a imagem esconde
    focinho=dict(north=["ihggih", "dNffNd", "dfefed", "cddddc"]),
    peito=dict(down=["cccdeffffedccc", "bbbceghhgecbbb", "bbbdfghhgfdbbb", "bbbceggggecbbb", "bbbdfghhgfdbbb", "bbbceghhgecbbb", "bbbdfggggfdbbb", "bbcdfghhgfdcbb", "ffeefggggfeeff", "ihhhggggggghhi"[:14]]),
    palpebra=dict(west=["fef", "efe"]))
for _i in range(1, 4): A_MAO[f"esterno{_i}"] = dict(down=["hghf", "kllj"], west=["ih", "hg", "ih", "kj"], up=["gggg", "gggg"], north=["jkkj", "ijji", "hiih", "hiih"])
for _i in range(1, 5): A_MAO[f"costela{_i}"] = dict(up=["jkjiheeeehijkj", "ihihgeddeghihi"], north=["jjiihfeefhiijj"] * 2 + ["hhggfeeeefgghh"] * 7)
def monta_pele(P, m):
    R = {}; forma = {(c["nome"][:-2] if c["lado"] else c["nome"]): c for c in m.cubos}
    for n, fs in P.items():
        for f, L in fs.items():
            if f != "west" and not forma[n]["lado"]: L = espelha(L)
            L = [l if n == "torax" and (f == "west" or f == "up" and y in (1, 5)) else l.replace("s", "?") for y, l in enumerate(L)]          # o vermelho entre as costelas só no dorso
            L = completa([l.replace("r", "?") for l in L])
            if L: R.setdefault(n, {})[f] = L
    for n, fs in A_MAO.items(): R.setdefault(n, {}).update(fs)
    for i in range(1, 5): n = f"costela{i}"; h = forma[n]["tex"][1]; R[n]["north"] = R[n]["north"][:h]; R[n]["west"] = [("jh", "kh", "jg", "ig", "ih", "hf", "gf", "gf", "gf")[y] for y in range(h)]; R[n].pop("down", 0)
    L = [list(l) for l in R["focinho"]["west"]]; L[1][1] = L[1][2] = "N"; R["focinho"]["west"] = ["".join(l) for l in L]
    # as peças que nenhuma vista mostra inteiras
    for n, c in forma.items():
        w, h, d = c["tex"]; r = R.setdefault(n, {})
        if c["tipo"] in ("dedo", "dedinho"): r.setdefault("west", ["".join("dfe"[(y + x // 2) % 3] for x in range(d)) for y in range(h)]); r["down"] = ["c" * w] * d; r.setdefault("north", ["".join("gif"[y % 3] for x in range(w)) for y in range(h)]); r["up"] = [("g" if y % 3 else "i") * w for y in range(d)]
        elif c["tipo"] in ("pele", "costela") and "west" not in r: r["west"] = ["".join("def"[(x // 2 + y) % 3] for x in range(d)) for y in range(h)]
        if not r: del R[n]
    R["pe"]["down"] = ["cdedc" if y % 2 else "cdddc" for y in range(forma["pe"]["tex"][2])]; R["palma"]["south"] = ["cdedc" if y % 2 else "ddedd" for y in range(forma["palma"]["tex"][1])]
    for n, fs in R.items():
        for f, L in fs.items(): w, h = pintura.tamanho(forma[n]["tex"], f); assert len(L) == h and all(len(l) == w for l in L), (n, f, (w, h), L)
    return R
if __name__ == "__main__":
    m = Modelo(); img = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); R = monta_pele(ler(m, img), m)
    with open(os.path.join(AQUI, "pele.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(R, f, indent=0, sort_keys=True)
    print(len(R), "peças lidas"); [print(n, f, *L, sep="\n  ") for n in sys.argv[1:] for f, L in R[n].items()]
