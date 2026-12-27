"""
A pintura do Megahorn. O que a imagem de referência mostra de frente, de perfil e do alto é lido dela quadradinho por quadradinho (extrair.py, telas_ref.json) e aqui
vira letras da paleta; os buracos (o que outra peça tapa) são preenchidos pela vizinhança, e as peças do meio ficam iguais dos dois lados. O rosto é desenhado à mão, e
o que a imagem não mostra (costas, solas, pontas das peças, asas, bocal) é pintado no mesmo jeito. Os olhos acendem no escuro (`pintar(m, True)`).
"""
import json, os
import numpy as np
from modelo import AQUI, D, FX, FY, PX, PY, U, YC, ZC, rot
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
def da_imagem(v):
    """As quatro vistas da imagem: de frente, de perfil (o lado esquerdo dele), do alto e por baixo."""
    A = (0, YC, ZC); return dict(frente=lambda: Camera((-1, 0, 0), (0, 0, 1), A, FX, FY, D, U, 2000, 1125), perfil=lambda: Camera((0, 0, 1), (1, 0, 0), A, PX, PY, D, U, 2000, 1125),
                                 alto=lambda: Camera((-1, 0, 0), (0, -1, 0), A, 1201, ALTO, D, U, 2000, 1125), baixo=lambda: Camera((1, 0, 0), (0, 1, 0), A, 1738, BAIXO, D, U, 2000, 1125))[v]()
ALTO, BAIXO = 560.0, 560.0
def girada(guinada, altura, L, A, esc, alvo, D=330):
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
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([s, r], -1)[ok]
    return prof, dono, lado, uv
def desenha(T, traco, cubos, sombra=True):
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            t = T[i][f]; h, w = t.shape[:2]; q = uv[s]; cor = t[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra: cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img





# quitina roxa (a a mais escura ... h a mais clara), osso e juntas (1 ... 8), olhos (P Q R), membrana das asas (v w x, nervura n), bocal aceso (o O)
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in (x.split("=") for x in "a=2c1a38 b=372147 c=402753 d=482e5c e=523666 f=5d4172 g=6c4e82 h=7f6095 1=302d30 2=4a464a 3=605c5e 4=787375 5=8b8484 6=999594 7=a8a6a4 8=bab8b6 P=d8505e Q=f08c96 R=f8bcc6 v=8d77a8 w=a792c0 x=c0aed4 n=5d4172 o=5a2f7a O=9a5cc8".split())}
ROXO, CINZA = "abcdefgh", "12345678"; MISTO = ("cintura", "placa", "bacia", "anel", "costela", "polegar", "dedo", "palma", "gola", "vao")
FRENTE = dict(          # metade de cada linha; a outra é o espelho dela
    cranio="eeeddd eddddd dccccc cPcccc QQRccc bPQRRb cbbbaa ddddcb dcddcc ddeccc eddccc", queixo="deedcc eeddcc ffeddc", chifre2="678 678 678 788 888 888 888 788 788 678 678 567 566 556 556", espora="67 78 78 67 56 45",
    chifre1="788 667 667 667 677 677 667 667 567 566 566 556 556 555 455 455 344 456 566 455 455 445 444", placa="54332 23444 ab234 bbc34 cdd23 ccb11 bcb23 bb233 bbb34 23b23 a2b11 aa234 aa233",
    cintura="ba112233 a2233444 b1122233 a2111111 b2223344 a1122334 b1111222 a2223344 b2122334 a1111111 b2223344 a1122334 b1111222 a2223344")
def quantiza(cor, livre, letras):
    V = np.array([CORES[k] for k in letras]); c = np.array(cor, float)[:, :, None]; d = ((c - V) ** 2).sum(-1) + 2 * ((c[..., 2] - c[..., 1]) - (V[:, 2] - V[:, 1])) ** 2; q = d.argmin(-1); L = np.array(livre) > 0
    A = np.array(cor, float); s = A[..., 2] - A[..., 1]; ruim = A.min(-1) > 205          # o branco do fundo, ou a cor da peça vizinha
    if letras == ROXO: ruim |= (s < 13) | (A.min(-1) > 125)
    if letras == CINZA: ruim |= (s > 14) | (A.max(-1) < 92); q = np.maximum(q, 2)
    return np.where(L & ~ruim, q, -1)
def preenche(q):
    """Os buracos copiam o quadradinho lido mais perto, de preferência na mesma linha."""
    H, W = q.shape; Y, X = np.nonzero(q >= 0); r = q.copy()
    if not len(Y): return None
    for y, x in zip(*np.nonzero(q < 0)): k = np.argmin(np.abs(X - x) + 1.6 * np.abs(Y - y)); r[y, x] = q[Y[k], X[k]]
    return r
def limpa(q):
    """Um quadradinho muito diferente de todos os vizinhos é sujeira da leitura: vira o do meio deles."""
    r = q.copy(); H, W = q.shape
    for y in range(H):
        for x in range(W):
            v = sorted(q[b, a] for a, b in ((x - 1, y), (x + 1, y), (x, y - 1), (x, y + 1)) if 0 <= a < W and 0 <= b < H)
            if len(v) > 2 and (q[y, x] > v[-2] + 1 or q[y, x] < v[1] - 1): r[y, x] = v[len(v) // 2]
    return r
REF = json.load(open(os.path.join(AQUI, "telas_ref.json"), encoding="utf-8")) if os.path.exists(os.path.join(AQUI, "telas_ref.json")) else {}
OSSO = ("osso", "chifre", "lamina", "garra")
def lida(n, t, vista):
    r = REF.get(n + "/" + vista)
    if not r or t == "vao" or np.mean(r["livre"]) < .3: return None
    letras = CINZA if t in OSSO else ROXO + CINZA if t in MISTO else ROXO; q = preenche(quantiza(r["cor"], r["livre"], letras))
    return None if q is None else ["".join(letras[k] for k in l) for l in limpa(limpa(q))]


def vira(L): return [l[::-1] for l in L]
def dado(n, x, y): """Uma variação pequena e sempre igual, em manchas de dois por dois."""; v = (sum(map(ord, n)) * 31 + (x // 2) * 73 + (y // 2) * 151 + (x // 2) * (y // 2) * 17) % 101; return (v < 20) - (v > 80)
def chapa(n, w, h, tom=3):
    """Uma chapa de quitina vista de frente: a borda escura, um degrau, e o miolo mais claro para o alto, em manchas."""
    L = []
    for y in range(h):
        l = ""
        for x in range(w):
            b = min(x, w - 1 - x, y, h - 1 - y); k = tom - 2 if b == 0 else tom - 1 if b == 1 else tom + (y < h * .55) + (dado(n, x, y) if min(w, h) > 5 else 0); l += ROXO[int(np.clip(k, 0, 7))]
        L.append(l)
    return L
def osso(n, w, h, tom=4):
    """Osso: um tom por coluna, mais claro no meio e para a ponta de baixo."""
    return ["".join(CINZA[int(np.clip(tom + (0 < x < w - 1) + (y > h * .6) + (dado(n, x, y) if w * h > 14 else 0), 0, 7))] for x in range(w)) for y in range(h)]
def aneis(n, w, h, escuro=False):
    """Os gomos do ventre: faixa clara, faixa escura."""
    L = []
    for y in range(h): L.append("".join(("b" if y % 3 == 2 else "a") if min(x, w - 1 - x) == 0 else "1" if y % 3 == 2 else CINZA[(2 if y % 3 == 0 else 1) + (min(x, w - 1 - x) > w * .28) - escuro] for x in range(w)))
    return L
def asa(w, h, ponta):
    """A membrana: três nervuras que se abrem da raiz e o fim da borda mais claro."""
    L = []
    for y in range(h):
        l = ""
        for x in range(w):
            u, v = (x + .5) / w, (y + .5) / h; u = u if not ponta else u; nerv = any(abs(u - (.5 + (a - .5) * (.35 + .65 * v if not ponta else 1 - .25 * v))) < .55 / w for a in (.06, .38, .70, .95)) or (y % 9 == 7 + int(x > w / 2) - 1 and v > .15)
            fora = (abs(u - .5) > .5 - max(0, v - .72) ** 2 * 3.4) if ponta else abs(u - .5) > .30 + .8 * v; l += "." if fora else "n" if nerv else "v" if u < .3 else "x" if (x // 3 + y // 5) % 4 == 0 else "w"
        L.append(l)
    return L
def regra(t, n, f, w, h):
    """O desenho de uma face, vista do lado direito dele (`east` é o de fora; `west`, o de dentro). None: não existe."""
    vista = dict(north="frente", east="lado", up="cima").get(f); L = None
    if t == "asa": return asa(w, h, n == "asa2") if f == "up" else asa(w, h, n == "asa2") if f == "down" else None
    if f == "north" and n in FRENTE: return [l + l[::-1][w % 2:] for l in FRENTE[n].split()][:h]
    if vista: L = lida(n, t, vista)
    if f == "west": L = lida(n, t, "lado"); L = vira(L) if L else None
    if L and n in ("gola", "gola2", "capuz") and f in ("north", "up"): L = [l[:(w + 1) // 2] + l[:w // 2][::-1] for l in L]
    if L: return L
    if t == "bocal": return [("2" * w if y in (0, h - 1) else "2" + "".join("O" if min(x, w - 3 - x, y - 1, h - 2 - y) > 1 else "o" for x in range(w - 2)) + "2") for y in range(h)] if f == "down" else ["2" * w] * h
    if t == "junta": return ["".join("2" if (y % 3 == 2) else "3" if 0 < x < w - 1 else "2" for x in range(w)) for y in range(h)]
    if t == "vao": return ["1" * w] * h
    if t in ("cintura", "bacia"): return ["1" * w] * h if f in ("up", "down") else aneis(n, w, h, True)
    if t == "placa": return ["1" * w] * h if f == "up" else ["b" * w] * h if f == "down" else chapa(n, w, h, 2)
    if t == "anel": return aneis(n, w, h) if f in ("north", "down") else chapa(n, w, h, 3) if f == "south" else ["".join("b" if x == 0 else "2" if (x > w * .35 and y % 3 != 2) and f in ("east",) and x < w * .6 else ROXO[2 + (y < h / 2) + (dado(n, x, y) > 0)] for x in range(w)) for y in range(h)] if f != "up" else ["c" * w] * h
    if t == "dedo": return ["".join("2" if x == 0 else "3" if (x + y) % 3 else "4" for x in range(w)) if f != "down" else "2" * w if h == 2 and y == 1 else "3" * w for y in range(h)]
    if t == "polegar": return ["".join("b" if y < 2 else "3" if (x + y) % 3 else "4" for x in range(w)) for y in range(h)]
    if t in OSSO:
        if f in ("up", "down"): return ["".join("7" if f == "up" else "3" for x in range(w))] * h
        E = lida(n, t, "lado" if f == "south" else "frente")
        if E: return ["".join(CINZA[max(0, CINZA.index(l[min(len(l) - 1, x * len(l) // w)]) - (f == "south"))] for x in range(w)) for l in E]
        return osso(n, w, h)
    if t == "elitro_b": return ["a" * w] * h if f in ("up", "north") else chapa(n, w, h, 2)
    if t == "elitro" and f == "down": return chapa(n, w, h, 1)
    if t in ("coxa", "coxa_t", "braco", "perna", "canela"):
        E = lida(n, t, "lado") or lida(n, t, "frente")
        if E and f in ("south", "north", "east", "west"): return ["".join(ROXO[max(0, ROXO.index(l[min(len(l) - 1, x * len(l) // w)]) - (f == "south"))] for x in range(w)) for l in E]
    if f == "down": return chapa(n, w, h, 1)
    return chapa(n, w, h, 3 if f != "up" else 4)


def pintar(m, extras=False):
    """As texturas de cada cubo; com `extras`, também o que acende no escuro."""
    saida, luz_ = [], []
    for c in m.cubos:
        F, B = {}, {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esq = c["lado"] == -1; g = TROCA.get(f, f) if esq else f; L = regra(c["tipo"], n, g, w, h); T, G = np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8); F[f], B[f] = T, G
            if L is None: continue
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), L))
            if esq: L = vira(L)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    if k == ".": continue
                    T[y, x] = (*CORES[k].round(), 255)
                    if k in "PQR": G[y, x] = T[y, x]
        saida.append(F); luz_.append(B)
    return (saida, luz_) if extras else saida
