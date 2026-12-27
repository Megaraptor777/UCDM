"""
A pintura do Megaloraptor (verde) e do Ultravenator (vermelho): o mesmo desenho, letra por letra, em duas paletas. Os lados foram lidos quadradinho por quadradinho na
imagem de referência: LADO é visto do lado direito dele (a primeira coluna fica atrás, a última na frente, a primeira linha em cima); FRENTE, de frente. O alto continua as
listras do lado de um lado ao outro. O que a imagem não mostra segue o mesmo jeito. O lado esquerdo é o espelho do direito.

a b c d e a pele, da mais escura à mais clara; L l a energia; G g a energia que no Ultravenator é dourada; R as riscas que só o Ultravenator tem no rosto; p q r s o ventre
e m as manchas dele; x y z a crista; E F o olho; N a narina; T dente; o u a gengiva e a goela; k K a garra. O que é energia vai apagado na pele e aceso na outra textura
(`pintar(m, cor, True)`), que o jogo clareia ou apaga conforme a vida dele.
"""
import numpy as np
from modelo import ESPINHOS, rot
FACES = ("north", "south", "west", "east", "up", "down")
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)), west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
def tamanho(tex, f): w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def luz(n): """A sombra da imagem, por face (a das folhas de conferência)."""; return .80 + .20 * max(0, n[1]) + .16 * min(0, n[1]) - .08 * max(0, n[2])



class Camera:
    """Perspectiva: `di`, `ci` e `fr` são a direita, o alto da tela e para onde ela olha; `alvo` cai em (cx, cy), a D unidades do olho; `esc` pixels por unidade ali."""
    def __init__(self, di, fr, alvo, cx, cy, D, esc, L, A): self.di, self.fr = np.array(di, float), np.array(fr, float); self.ci = np.cross(self.di, self.fr); self.alvo = np.array(alvo, float); self.cx, self.cy, self.D, self.esc, self.L, self.A = cx, cy, D, esc, L, A; self.olho = self.alvo - self.fr * D
    def raios(self): X, Y = np.meshgrid(np.arange(self.L) + .5, np.arange(self.A) + .5); return self.fr * self.D + ((X - self.cx) / self.esc)[..., None] * self.di + ((self.cy - Y) / self.esc)[..., None] * self.ci
    def projeta(self, P): v = np.atleast_2d(P) - self.olho; s = self.D / (v @ self.fr) * self.esc; return np.stack([self.cx + s * (v @ self.di), self.cy - s * (v @ self.ci)], 1)
def girada(guinada, altura, L, A, esc, alvo, D=260):
    """guinada 0 = de frente; positiva mostra o lado direito dele."""
    g, e = np.radians([-guinada, altura]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); return Camera(di / np.linalg.norm(di), fr, alvo, L / 2, A / 2, D, esc, L, A)


def face(c, f):
    o, u, v, n = (np.array(k, float) for k in BASE[f]); R = c["M"] if "M" in c else rot(*c["rot"]); m = c["tam"] / 2; return c["c"] + R @ (o * m), R @ (u * m * 2), R @ (v * m * 2), R @ n
def tracar(cam, cubos, T=None):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece."""
    L, A = cam.L, cam.A; prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2)); D = cam.raios()
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            o, a, b, n = face(c, f)
            if n @ (o - cam.olho) >= -1e-6: continue
            q = cam.projeta([o, o + a, o + b, o + a + b]); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(q.max(0)).astype(int) + 1, (L, A))
            if x1 <= x0 or y1 <= y0: continue
            d = D[y0:y1, x0:x1]; t = (n @ (o - cam.olho)) / np.minimum(d @ n, -1e-9); P = cam.olho + d * t[..., None] - o; s, r = P @ a / (a @ a), P @ b / (b @ b); ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1) & (t < prof[y0:y1, x0:x1])
            if T is not None and c["tipo"] == "espinho": h, w = T[i][f].shape[:2]; ok[ok] = T[i][f][(r[ok] * h).astype(int), (s[ok] * w).astype(int), 3] > 0
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([s, r], -1)[ok]
    return prof, dono, lado, uv
def desenha(T, traco, cubos, sombra=True):
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            t = T[i][f]; h, w = t.shape[:2]; q = uv[s]; cor = t[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra and cubos[i]["tipo"] != "espinho": cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img


P = lambda t: {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in (x.split("=") for x in t.split())}
COMUM = "T=e9e9e4 t=c9cac6 o=7c2f33 u=5a1d26 v=94393c k=1b1a1e K=2b2a30 N=0f120e "
CORES = dict(verde=P(COMUM + "a=1d4420 b=255a1f c=2e7022 d=3c862d e=4b9a37 L=35ff35 l=1fd02a G=35ff35 g=2ee838 R=2e7022 p=59684c q=74845f r=8c9c76 s=a5b788 m=62754d x=15281c y=1d3724 z=2c5130 E=a8ff14 F=16ff34"),
             vermelha=P(COMUM + "a=5f1115 b=7a1518 c=981a1b d=b22323 e=c92f2c L=ff4238 l=ee2222 G=f0a814 g=ff7a2a R=ff2420 p=7c5a45 q=a07759 r=b88a68 s=d3a07c m=93503f x=a86a02 y=c98508 z=f2a514 E=ffd60a F=ff3c08"))
CORES["dourada"] = {**CORES["vermelha"], **P("L=ffe04a l=f2b01c G=fff08a g=ffc23a R=ffb020 E=fff6b0 F=ffd030")}          # a sobrecarga
ENERGIA = "LlGgEF"          # o que acende (e o R, só no vermelho)
LADO = {k: v.split() for k, v in dict(
    torax="babGaGbaaGab babGaGbaaGab bGbgabGbbgbb cGbcabGbccbb clLcbbbLccbc ccLbbccclcbc cclbcccccLcc cbcLbcccbLcc bccLlbccbLcb bcbclbccclcc ccbblccccccc bcbbcccbbccc qpqqpqqmqqqp qqqqqqqqqqqq",
    quadril="aaGbbaaGbaaGaa abGlbaaGbbaGba bcbGbabGlbbGla ccclGbbbGbbbGb cccclcbblcbbGb ccbcccccccbbLb cccccccbcccbLb cbccccccccbbcL cccccbcccccbbL ccccccccbccbbL bccbccccccccbl ccccccbccccbbl mqqmqqqmqqqqbl qqqqqqqqqqqqqq",
    rabo1="aaGbaGbabG abGbbGbbbG bbGbbGlbbg cbLccLlccc ccLLccLccc cccLccLccb cccLcclcmc qmqlqqqmqq qqqqqqqqqq", rabo2="abaGabGabGaa GbbGbbGabGbb lcbLccLbbgcb cccLccLccLcc qmqlqqlqqqmq qqqqqqqqqqqq",
    rabo3="abGaGbaGbGa bblLcbbLbbG qmqqqmqqmqq qqqqqqqqqqq", rabo4="caLbaLbbLa ccLbqqlqqq",
    pescoco1="bbbbbbbqqq babbbabqqq GGgLLLbqqq lbbbblLLqq bbabbblLLm babbbbbqqq bbbabbbmqq bbbbbbbqqq babbbabqqq bbbbbbbqqq", nuca="aabbLbaa babbLbab bbabLabb cbbbLbbb cccbbbbb cccccccc",
    pescoco2="aabbbbbqq bcccbbqqq GGgLLbmqq bcbccbqqq babbbbmqq bbcabbqqr bbbbbLmqr LLLbLLLlr bllLbbqmr bbabbbqqr babbbbqqr",
    cranio="cccccRccc cccaaRacc cbaaaaabc caaEFcaac ccaaaaabc bccRbccbc ccbccccbb", focinho="ccRccccccc cccbbbbbNc cbRbbbbbcc ccRbbbbbcc cccRbbcbcc bbbbRbbbcb",
    queixo="mqmqmqmqmqm qqqqqqqqqqq", mandibula="qqqqqmmq qmqqqqqq qqqqqqqq", lobo="qqqqmm qmqqqq qqqqqq qqmqqq",
    coxa="cccccccc cccccbcc cccccblL cbcccLLb cccbLcbc ccclbccc cbccccLL ccccbLbb bcccLccc cccLbccL cbcccbLL ccccLLbc ccblbccL cbccccbb ccccbbcc",
    perna="ccccc cbccc ccccb ccbbc cccbc bcccc ccccc cccbb cbccc ccccc", tarso="cccc ccbc cbbc cccc bccc cccb ccbc cbcc cccc", pe="ccccc cbccc cccbc",
    braco="cLcc cLcd cLcc clcc lbcb lccc cccb cccc", antebraco="cccc cbcc cccb ccbc bccc cccc ccbb").items()}
FRENTE = {k: v.split() for k, v in dict(
    torax="cbbbbbbbbbbc cbbbbbbbbbbc cbbbbbbbbbbc cbbbbbbbbbbc cbbbbbbbbbbc cbbbbbbbbbbc ccbbbbbbbbcc cccqqqqqqccc ccqrrrrrrqcc cqrrrrrrrrqc qqrrrrrrrrqq qmrrrrrrrrmq rrmrrrrrrmrr rrrmmrrmmrrr",
    focinho="cccccc ccbbcc cbbbbc cbccbc cccccc bcbcbb", queixo="mqmqm rrrrr", pescoco1="mqrrrrqm mqrrrrqm qqrrrrqq pqqrrqqp mqqqqqqm pqqqqqqp ppqqqqpp mpqqqqpm pppqqppp mppppppm", pescoco2="mqrrrqm qrrrrrq mqrrrqm qrrrrrq qrrsrrq mqrsrqm qrrsrrq mqrsrqm qrrsrrq qrrsrrq mqrrrqm",
    coxa="ddddd cdddd LLLcd dclLd ddddd dcddd LLLdd ccdLd ddddd LLddd dcLLd ddddd cdcdd dcddd ddddd", perna="dddd dcdd dddd ddcd cddd dddd dccd dddd ddcd dddd", tarso="ecdc ecdc dcec dcec ecdc ecdc dcdc ecec dcdc",
    braco="cdc cdc cdc bdc cdc cdc cdb cdc", antebraco="ded ddd edd dcd ddd ded ddd", palma="edde dbbd ebbe dbbd").items()}


def vira(L): return [l[::-1] for l in L]
def liso(L): return [l.translate(str.maketrans("LlGgR", "ccccc")) for l in L]          # sem listras: o lado de dentro dos membros
def dado(n, x, y): v = (sum(map(ord, n)) * 31 + x * 73 + y * 151 + x * y * 17) % 97; return "b" if v < 9 else ""
def listrado(n, w, d):
    """O alto de uma peça do meio: cada listra do lado (a energia na linha de cima) atravessa as costas, com o meio um passo mais atrás."""
    topo = LADO[n][0][::-1]; L = []
    for y in range(d):
        k = topo[y] if y < len(topo) else "b"; ant = topo[y - 1] if y else "b"; l = ""
        for x in range(w): b = min(x, w - 1 - x); meio = b >= (w * .3); l += (k if not meio else "L") if k in "LG" else ("l" if meio else "b") if ant in "LG" else ("a" if (y + (b > 1)) % 2 else "b")
        L.append(l)
    return L
def ventre(w, h): return ["".join("m" if min(x, w - 1 - x) == 0 and y % 3 == 1 else "q" if min(x, w - 1 - x) < max(1, w // 5) else "r" for x in range(w)) for y in range(h)]
def regra(c, n, f, w, h):
    """O desenho de uma face, vista do lado direito dele (`east` é o de fora; `west`, o de dentro). None: não existe."""
    t = c["tipo"]
    if t == "espinho":
        if f not in ("east", "west"): return None
        M = [l.translate(str.maketrans("abc", "llL")) for l in ESPINHOS[n[6:]][4]]; return vira(M) if f == "east" else M          # a primeira coluna do desenho é a da frente
    if t == "dente": return ["T" * w if f in ("north", "east", "west", "up") else "t" * w] * h
    if t == "gengiva": return ["".join("v" if f in ("east", "west", "north") else "ou"[(x + y) % 2] if 0 < x < w - 1 else "v" for x in range(w)) for y in range(h)]
    if t == "goela": return ["u" * w] * h
    if t == "lingua": return ["".join("v" if x == w // 2 else "o" for x in range(w))] * h
    if t == "garra": return [("K" if f in ("up", "north") or (f in ("east", "west") and y == 0) else "k") * w for y in range(h)]
    if t == "crista":
        if f == "up": return ["z" * w] * h
        return ["".join("z" if y == 0 and f == "north" else "y" if (y < h * .5 + (x + sum(map(ord, n))) % 2) else "x" for x in range(w)) for y in range(h)]
    if f in ("east", "west"):
        L = LADO.get(n) or [["d", "c"][y == h - 1 and h > 1] * w for y in range(h)]
        if f == "west": return vira(liso(L)) if c["lado"] else vira(L)
        return L
    if f == "north": return FRENTE.get(n) or [(l[-1] if l[-1] not in "LlGgR" else "c") * w for l in LADO[n]] if n in LADO or n in FRENTE else ["".join("e" if 0 < x < w - 1 or w < 3 else "d" for x in range(w)) for y in range(h)]
    if f == "south": return [(l[0] if l[0] not in "LlGgR" else "b") * w for l in LADO[n]] if n in LADO else ["c" * w] * h
    if f == "up":
        if n in ("torax", "quadril", "rabo1", "rabo2", "rabo3", "rabo4", "nuca"): return listrado(n, w, h)
        if n == "pescoco1": return [("ssrrrrss" if y < 3 else "e" + "d" * (w - 2) + "e") if w == 8 else "d" * w for y in range(h)]
        if n in ("queixo", "mandibula", "lobo"): return ["s" * w if n == "queixo" else "q" * w if n == "lobo" else "q" + "o" * (w - 2) + "q"] * h
        return ["".join("c" if dado(n, x, y) else "e" if n[:4] == "dedo" and 0 <= x < w and y < h - 1 else "d" for x in range(w)) for y in range(h)]
    # por baixo: o ventre claro, e as solas, como na imagem
    if n in ("torax", "quadril", "rabo1", "rabo2", "rabo3", "queixo", "mandibula", "lobo", "pescoco1", "pescoco2"): return ventre(w, h)
    if n in ("pe", "dedo1", "dedo2", "dedo3"): return ["q" * w if 0 < y < h - 1 else "p" * w for y in range(h)]
    return ["b" * w] * h


def pintar(m, cor="verde", extras=False):
    """As texturas de cada cubo; com `extras`, também o que acende."""
    V = CORES[cor]; saida, acesas = [], []; ac = ENERGIA + ("R" if cor != "verde" else "")
    for c in m.cubos:
        A, B = {}, {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esq = c["lado"] == -1; L = regra(c, n, TROCA.get(f, f) if esq else f, w, h); T, Q = np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8); A[f], B[f] = T, Q
            if L is None: continue
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), L))
            if esq: L = vira(L)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    if k == ".": continue
                    if k in ac: Q[y, x] = (*V[k], 255); T[y, x] = (*(V[k] * .62 + V["c"] * .1).round(), 255)          # apagada: a mesma cor, sem força
                    else: T[y, x] = (*V[k], 255)
        saida.append(A); acesas.append(B)
    return (saida, acesas) if extras else saida
def aceso(T, B):
    """As duas texturas juntas, como no jogo com a vida cheia (para as folhas)."""
    return [{f: np.where(b[f][..., 3:] > 0, b[f], t[f]) for f in t} for t, b in zip(T, B)]
