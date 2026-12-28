"""Lê a pele na imagem de referência, quadradinho por quadradinho, nas quatro vistas, e a grava em pele.json: python ler_imagem.py [peça...]"""
import json, os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, CHAO, U, Z0, Modelo
LONGE = 1e5; LARG, ALT = 2000, 1125
def vista(nome):
    C = pintura.Camera; o = (0, 0, 0)
    return dict(perfil=lambda: C((0, 0, 1), (1, 0, 0), o, Z0, CHAO, LONGE, U, LARG, ALT), frente=lambda: C((-1, 0, 0), (0, 0, 1), o, 500, CHAO, LONGE, U, LARG, ALT),
                cima=lambda: C((0, 0, 1), (0, -1, 0), o, 512.7, 853.5, LONGE, U, LARG, ALT), baixo=lambda: C((0, 0, 1), (0, 1, 0), o, Z0, 854, LONGE, U, LARG, ALT))[nome]()
def ganho(n, v):
    """A luz da imagem numa face de normal `n`: clara em cima, mais escura de lado, de frente e, fora da vista de baixo, embaixo."""
    x, y, z = np.square(n); return 1 / (x * .855 + z * .83 + y * (1.02 if n[1] > 0 else .925 if v == "baixo" else .66))
def letra(a, n, g):
    a = np.array(a, float)
    if min(a) > 228: return "?"
    preta = n.startswith("abdomen") or n == "cintura"
    if not preta and a[2] - a[0] < 12 and a.max() < 90: return "?"          # um chifre, um dedo ou o abdômen que passa na frente
    if a[0] - a[1] > 40: return "?"
    if preta and a[1] - a[0] > 30: return "?"
    a = np.minimum(a * (1 if preta else g), 255); ls = pintura.PRETO if preta else pintura.AZUL + pintura.NEVE
    return min(ls, key=lambda l: (((pintura.CORES[l] - a) * (1, 1.2, 1)) ** 2).sum())
def ler(m, img):
    T = [{f: np.full((*pintura.tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in pintura.FACES} for c in m.cubos]; idx = [i for i, c in enumerate(m.cubos) if c["tipo"] != "palpebra"]; cs = [m.cubos[i] for i in idx]; T = [T[i] for i in idx]; P, nota = {}, {}
    for v in ("perfil", "frente", "cima", "baixo"):
        cam = vista(v); _, dono, lado, _ = pintura.tracar(cam, cs, T)
        for i, c in enumerate(cs):
            n = c["nome"][:-2] if c["lado"] else c["nome"]
            if c["tipo"] not in ("ler", "pata", "anca") or c["lado"] == 1 or c["tipo"] in ("pata", "anca") and (n[-1] == "t" or v in ("cima", "baixo")): continue
            for f in pintura.FACES:
                w, h = pintura.tamanho(c["tex"], f); o, a, b, nn = pintura.face(c, f); cos = -(nn @ cam.fr)
                if cos < .3: continue
                L = []; k = pintura.FACES.index(f)
                for y in range(h):
                    l = ""
                    for x in range(w):
                        q = cam.projeta([o + a * (x + r) / w + b * (y + s) / h for r in (.25, .4, .5, .6, .75) for s in (.25, .4, .5, .6, .75)]).astype(int); q = [(X, Y) for X, Y in q if 0 <= X < LARG and 0 <= Y < ALT and dono[Y, X] == i and lado[Y, X] == k]
                        l += "?" if len(q) < 9 else letra(np.median([img[Y, X] for X, Y in q], 0), n, ganho(nn, v))
                    L.append(l)
                falta = sum(l.count("?") for l in L) / (w * h); val = (1 - falta) * (.4 + cos)
                if falta < .85 and val > nota.get((n, f), 0): nota[n, f] = val; P.setdefault(n, {})[f] = L
    return P, nota
def completa(L):
    """O que estava escondido continua o quadradinho visível mais perto, de preferência na mesma fileira."""
    v = [(y, x) for y, l in enumerate(L) for x, k in enumerate(l) if k != "?"]
    return ["".join(k if k != "?" else L[(p := min(v, key=lambda q: (abs(q[0] - y) * 1.6 + abs(q[1] - x), q)))[0]][p[1]] for x, k in enumerate(l)) for y, l in enumerate(L)] if v else None
def espelha(L):
    """Os dois lados iguais: vale o lado esquerdo de cada fileira, salvo onde ele está escondido."""
    out = []
    for l in L: w = len(l); m = [l[x] if l[x] != "?" else l[w - 1 - x] for x in range((w + 1) // 2)]; out.append("".join(m) + "".join(m[:w // 2][::-1]))
    return out
def monta_pele(P, m):
    R = {}; forma = {(c["nome"][:-2] if c["lado"] else c["nome"]): c for c in m.cubos}
    for n, fs in P.items():
        for f, L in fs.items():
            if (n, f) in (("mandibula", "up"), ("focinho", "down")): continue          # por dentro da boca: pintado em `regra`
            if f not in ("west", "east") and not forma[n]["lado"]: L = espelha(L)
            L = completa(L)
            if L: R.setdefault(n, {})[f] = L
    # o olho: três quadradinhos por dois, e as narinas
    L = [list(l) for l in R["cranio"]["west"]]
    for y, l in enumerate(("YyN", "ZzN")): L[2 + y][2:5] = l
    for x in (2, 3, 4): L[1][x] = "c"; L[4][x] = "c" if x < 4 else "d"
    for y in (2, 3): L[y][1] = "e"; L[y][5] = "e"
    R["cranio"]["west"] = ["".join(l) for l in L]
    N = [list(l) for l in R["focinho"]["north"]]; N[2] = list(N[2][0] + "eeee"[:4] + N[2][5]); N[1][1] = N[1][4] = "N"; R["focinho"]["north"] = ["".join(l) for l in N]
    for n, fs in R.items():
        for f, L in fs.items(): w, h = pintura.tamanho(forma[n]["tex"], f); assert len(L) == h and all(len(l) == w for l in L), (n, f, (w, h), L)
    return R
if __name__ == "__main__":
    m = Modelo(); img = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); P, nota = ler(m, img); R = monta_pele(P, m)
    with open(os.path.join(AQUI, "pele.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(R, f, indent=0, sort_keys=True)
    print(len(R), "peças lidas", {n: "".join(k[0] for k in fs) for n, fs in R.items()}); [print(n, f, *L, sep="\n  ") for n in sys.argv[1:] for f, L in R[n].items()]
