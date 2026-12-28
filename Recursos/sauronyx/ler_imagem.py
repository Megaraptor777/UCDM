"""Lê a pele na imagem de referência, quadradinho por quadradinho, nas duas variantes, e a grava em pele.json: python ler_imagem.py"""
import json, os
import numpy as np
from PIL import Image
import pintura
from modelo import ABERTA, AQUI, CAI, CEL, CHAO, EIXO, MEIO, U, Z0, Modelo, rot
DY = 561; LONGE = 1e5
def vista(nome, A=1125):
    C = pintura.Camera
    if nome == "perfil": return C((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, LONGE, U, 2000, A)
    if nome == "frente": return C((-1, 0, 0), (0, 0, 1), (0, 0, 0), MEIO, CHAO, LONGE, U, 2000, A)
    if nome == "cima": return C((0, 0, 1), (0, -1, 0), (0, 0, 0), 1256, 298.5, LONGE, U * .684, 2000, A)
    return C((0, 0, 1), (0, 1, 0), (0, 0, 0), 1722.5, 298.5, LONGE, U * .684, 2000, A)
def aberto(m, g=ABERTA):
    """O modelo com a boca aberta, como na imagem."""
    R = rot(-g, 0, 0); return [dict(c, c=EIXO + R @ (c["c"] - EIXO), M=R @ rot(*c["rot"])) if c["osso"] in ("mandibula", "lingua") else c for c in m.cubos]
RAMPA = dict(zip("X0123456789", (14, 38, 46, 52, 59, 66, 74, 84, 96, 106, 117)))          # o tom de cada letra, na média das duas variantes
def letra(a, b):
    r, g, z = a
    if r > 170 and r - z > 110: return "L" if g > 138 else "l" if g > 104 else "m" if g > 74 else "n"
    if r > 150 and r - z > 90 and g < 80: return "n"
    k = (a @ (.3, .59, .11) + b @ (.3, .59, .11)) / 2; return min(RAMPA, key=lambda l: abs(RAMPA[l] - k))
def ler(m, img):
    cs = [c for c in aberto(m) if c["tipo"] != "palpebra"]; P = {}
    for v, faces in (("perfil", ("west",)), ("frente", ("north",)), ("cima", ("up",)), ("baixo", ("down",))):
        cam = vista(v); _, dono, lado, _ = pintura.tracar(cam, cs)
        for i, c in enumerate(cs):
            if c["tipo"] not in ("pele", "calo", "dedo", "dedinho"): continue
            if c["lado"] == 1: continue
            n = c["nome"][:-2] if c["lado"] else c["nome"]
            for f in faces:
                w, h = pintura.tamanho(c["tex"], f); o, a, b, nn = pintura.face(c, f)
                if -(nn @ cam.fr) < .5: continue
                L = []
                for y in range(h):
                    l = ""
                    for x in range(w):
                        q = cam.projeta([o + a * (x + u) / w + b * (y + k) / h for u in (.3, .5, .7) for k in (.3, .5, .7)]).astype(int); q = [(X, Y) for X, Y in q if 0 <= X < 2000 and 0 <= Y < 520 and dono[Y, X] == i and lado[Y, X] == pintura.FACES.index(f)]
                        l += "?" if len(q) < 4 else letra(np.median([img[Y, X] for X, Y in q], 0), np.median([img[Y + DY, X] for X, Y in q], 0))
                    L.append(l)
                if sum(l.count("?") for l in L) < .8 * w * h: P.setdefault(n, {})[f] = L
    return P
def folhas(m, img):
    P = {}
    for n, (pe, g, col, cima) in m.FOLHAS.items():
        u, d = np.array((np.cos(g), np.sin(g))), np.array((-np.sin(g), np.cos(g))); L = []
        for y in range(cima + 2):
            l = ""
            for x in range(col):
                q = pe + u * ((x + .5 - col / 2) * CEL) + d * ((y + .5 - cima) * CEL); s = np.median([img[int(q[1] + a), int(q[0] + b)] for a in (-1, 0, 1) for b in (-1, 0, 1)], 0); l += "." if s[2] > 125 else letra(s, s) if s[0] > 170 and s[0] - s[2] > 90 else "#"
            L.append(l)
        P[n] = L
    return P
def completa(L):
    """O que estava escondido continua o quadradinho visível mais perto, de preferência na mesma fileira."""
    v = [(y, x) for y, l in enumerate(L) for x, k in enumerate(l) if k != "?"]
    return ["".join(k if k != "?" else L[(p := min(v, key=lambda q: (abs(q[0] - y) * 2.2 + abs(q[1] - x), q)))[0]][p[1]] for x, k in enumerate(l)) for y, l in enumerate(L)]
NEON = "LlmnXEN"; SO_NEON = dict(pescoco1=(4, 7), pescoco2=(3, 6))          # as fileiras em que há manchas de neon na pele do lado
ACIMA = {"torax", "quadril", "rabo1", "rabo2", "rabo3", "rabo4", "rabo5", "cachaco", "nuca", "cranio", "focinho", "ponte"}
def limpa(n, f, L):
    """Tira o que não é da pele: o neon dos espinhos por cima dela e o claro do fundo nas beiradas."""
    M = [list(l) for l in L]; h, w = len(M), len(M[0]); a, b = SO_NEON.get(n, (0, 0)) if f == "west" else (0, 0)
    for y in range(h):
        for x in range(w):
            k = M[y][x]
            if k in NEON and not a <= y < b: M[y][x] = "?"
            elif k in "789" and f in ("west", "up") and n in ACIMA and y < h * (.6 if f == "west" else 2) and not (n == "torax" and x < 2): M[y][x] = "?"
            elif k in "89" and f in ("west", "north") and x in (0, w - 1) and n not in ("torax", "queixo", "queixada", "pescoco1", "pescoco2"): M[y][x] = "?"
            elif k == "9" and n[:4] in ("calo", "bras"): M[y][x] = "?"
    return completa(["".join(l) for l in M]) if any(k != "?" for l in M for k in l) else None
A_MAO = dict(          # o que se lê melhor com os olhos: o rosto, as faixas da canela e o que a imagem esconde
    cranio=dict(west=["44554444", "32111244", "21XXX134", "2XEXX154", "31XXX254", "33112543", "33554433", "34554433", "34443333"], north=["34444444443"] * 2 + ["23333333332"] * 5 + ["44444444444"] * 2),
    focinho=dict(west=["444411231123", "4N4422243211", "434114444313", "444124443243", "344423333443", "344344444343", "333332222233"], north=["44555544", "45N44N54", "45N44N54", "45455454", "44433444", "43222234", "43344334"]),
    queixo=dict(north=["666666", "655556", "766667", "777777"], down=["788887"] * 2 + ["789987", "788887", "789987", "789987", "788887", "789987", "788887", "688886", "678876"]),
    tarso=dict(north=["666666", "667766", "644446", "667766", "644446", "667766", "644446", "667766", "644446", "667766", "666666"]), canela=dict(north=["2111112"] * 15),
    coxa=dict(north=["55666765" if y % 7 == 2 else "56677765" if y % 5 == 3 else "56667765" for y in range(20)]),
    palpebra=dict(west=["222", "232", "333"]), pe=dict(north=["45555554", "55666655", "45555554", "44444444"]))
def monta_pele(P, F):
    R = {n: {f: k for f, L in fs.items() if (k := limpa(n, f, L))} for n, fs in P.items()}
    for n, fs in A_MAO.items(): R.setdefault(n, {}).update(fs)
    T = [list(l) for l in R["torax"]["west"]]          # os quatro quadradinhos acesos do flanco
    for y, x, k in ((3, 1, "m"), (3, 2, "n"), (4, 5, "l"), (4, 6, "l"), (5, 5, "n"), (5, 6, "m"), (4, 9, "l"), (4, 10, "l"), (5, 9, "n"), (5, 10, "m"), (3, 14, "m"), (4, 14, "n")): T[y][x] = k
    R["torax"]["west"] = ["".join(l) for l in T]; m = Modelo(); forma = {(c["nome"][:-2] if c["lado"] else c["nome"]): c["tex"] for c in m.cubos}
    # o que a coxa esconde continua o flanco, espelhado para emendar com ele
    w, h, d = forma["quadril"]; base = [pintura.liso([l])[0][:3:-1] for l in R["torax"]["west"]]; R.setdefault("quadril", {})["west"] = [(base[y] + base[y][::-1])[:d] for y in range(h)]
    for n, t in forma.items():
        if n in R or n not in ("dedo2", "dedo3", "dedinho2", "dedinho3", "esporao", "calo1", "calo3", "brasa1", "brasa2"): continue
        R[n] = {}
    for n in ("dedo2", "dedo3", "dedinho1", "dedinho2", "dedinho3", "esporao", "dedo1", "nuca", "cachaco"):
        w, h, d = forma[n]; R.setdefault(n, {}); r = R[n]
        if n[:4] == "dedi" or n == "esporao": R[n] = dict(west=[("44", "54", "44", "33", "43")[y % 5] for y in range(h)], north=[("55", "65", "55", "54", "54")[y % 5] for y in range(h)], down=["7" * w] * d)
        elif n[:4] == "dedo": R[n] = dict(west=[("4" if y == 0 else "3" if y == 1 else "4") * d for y in range(h)], north=["5" * w] * h, up=["65" if y % 3 else "54" for y in range(d)], down=["77" if y % 2 else "87" for y in range(d)])
    for n, k in dict(calo0="21", calo1="21", calo2="21", brasa0="21", brasa1="21", brasa2="21").items():
        w, h, d = forma[n]; R[n] = dict(west=["".join(k[(x + y) % 3 == 0] for x in range(d)) for y in range(h)], north=[k[0] * w for y in range(h)], up=[("3" if y % 2 else k[0]) * w for y in range(d)])
    for n, L in F.items(): R[n] = dict(west=folha(n, L))
    R["folha_nuca5"]["west"][:4] = ["...l", "..m.", "..l.", ".lm."]
    for n, t in forma.items():
        if n[:9] in ("folha_lad", "folha_cot"): R[n] = dict(west=degraus(t[2], t[1]))
        if n[:5] == "folha": R[n] = dict(west=[l.translate(str.maketrans("Llmn", "qqrs")) for l in R[n]["west"]])
    for n, fs in R.items():          # cada face com o seu tamanho certo
        for f, L in fs.items(): w, h = pintura.tamanho(forma[n], f); assert len(L) == h and all(len(l) == w for l in L), (n, f, (w, h), L)
    return R
def folha(n, L):
    """Uma folha de espinho limpa: do pé para a ponta, em cada fileira só o trecho que continua o de baixo; o que o corpo esconde é o pé, inteiro."""
    h, w = len(L), len(L[0]); O = [None] * h; a, b = 0, w
    for y in range(h - 1, -1, -1):
        l = L[y].replace("9", "."); sujo = l.count("#") > 0 or y >= h - 2
        if sujo: O[y] = "".join(k if k in "Llmn" else "nm"[(x + y) % 3 == 0] for x, k in enumerate(l)); r = [(0, w)]
        else:
            r = []; x = 0
            while x < w:
                if l[x] == ".": x += 1; continue
                i = x
                while x < w and l[x] != ".": x += 1
                r.append((i, x))
            r = [k for k in r if min(k[1], b + 1) > max(k[0], a - 1)]
            if not r: O[y] = "." * w; continue
        i, j = max(r, key=lambda k: min(k[1], b) - max(k[0], a)); a, b = i, j; O[y] = "".join((O[y] or l)[x] if i <= x < j else "." for x in range(w))
    for y in range(h - 2, 0, -1):          # sem falhas entre a ponta e o resto
        if set(O[y]) == {"."} and any(set(O[k]) != {"."} for k in range(y)): O[y] = O[y + 1] if y + 1 < h else O[y]
    return O
def degraus(w, h):
    """Os espinhos que no perfil aparecem de quina (os dos lados e os do cotovelo): os mesmos degraus dos das costas."""
    O = []
    for y in range(h):
        k = min(w, 1 + int((w - .4) * (y / max(1, h - 3)) ** 1.15)); i = min(w - k, (w - k + 1) // 2); O.append("." * i + "".join(("L" if y == 0 else "n" if y >= h - 3 else "l" if x == 0 else "n" if x == k - 1 and k > 2 else "m") for x in range(k)) + "." * (w - k - i))
    return O
if __name__ == "__main__":
    m = Modelo(); img = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB")).astype(float); R = monta_pele(ler(m, img), folhas(m, img))
    with open(os.path.join(AQUI, "pele.json"), "w", encoding="utf-8", newline="\n") as f: json.dump(R, f, indent=0, sort_keys=True)
    print(len(R), "peças lidas"); [print(n, *R[n]["west"], sep="\n  ") for n in __import__("sys").argv[1:]]
