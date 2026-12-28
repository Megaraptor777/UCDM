"""
A pintura do Arkarnis. As letras foram lidas quadradinho por quadradinho na imagem de referência, nas quatro vistas (ler_imagem.py), e estão em pele.json; o que a
imagem não mostra continua o que está ao lado.

a a l a pele, da mais escura à mais clara; P Q R S T U os ossos (chifres, espinhos e garras), do mais claro ao mais escuro; X a órbita, E, B e D os olhos, N a narina;
u v o O a boca, da goela ao miolo da língua; r a linha das rachaduras e s o vermelho entre as costelas. Nas rachaduras a cor daqui é a de quando elas estão apagadas; a de
acesas está em ACESA, e o jogo só as acende na investida. Os olhos e a boca brilham sempre (e a boca só aparece quando ele a abre).
"""
import json, os
import numpy as np
from modelo import AQUI, rot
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
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([s, r], -1)[ok]
    return prof, dono, lado, uv
def desenha(T, traco, cubos, sombra=True):
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            t = T[i][f]; h, w = t.shape[:2]; q = uv[s]; cor = t[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra and cubos[i]["tipo"] not in ("espinho", "racha", "olho"): cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img


P = lambda t: {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in (x.split("=") for x in t.split())}
CORES = P("a=0d0c10 b=131217 c=18171c d=1b1a21 e=1f1d26 f=22222a g=26262e h=2a2932 i=2f2e39 j=353541 k=3c3d49 l=464753 P=e2d8b6 Q=cdc2a0 R=b8ac8c S=a2977a T=8a7f68 U=71675a X=0b0709 E=e01410 B=f0444a D=5c0a0d N=060508 u=3d1114 v=6a1a1e o=a3211f O=f0322c r=4a1418 s=2e1519 p=17161d")
TOM = (1, 1, .92)          # na imagem, a pele é um cinza só levemente azulado, no corpo inteiro (medido: azul 3 a 4 acima do vermelho)
ACESA = P("r=ff3a26 s=b3201c")
PELE_ = "abcdefghijkl"; OLHOS, BOCA, RACHA = "EBD", "uvoO", "rs"
_l = os.path.join(AQUI, "pele.json"); PELE = json.load(open(_l, encoding="utf-8")) if os.path.exists(_l) else {}


def vira(L): return [l[::-1] for l in L]
def apaga(L): return [l.translate(str.maketrans("hijkl", "fgggg")) for l in liso(L)]
def liso(L): return [l.translate(str.maketrans("XEBDNrs", "deddebb")) for l in L]          # sem olhos nem rachaduras: o que não aparece na imagem
def osso(w, h, d=0, claro="PQRS", escuro="STU"):
    """Os ossos que a imagem não mostra: claros na ponta (em cima) e escuros na raiz, em quadradinhos grandes."""
    return ["".join((claro if y < h * .6 else escuro)[min((x * 2 + y * 3 + d) % 5, (len(claro) if y < h * .6 else len(escuro)) - 1)] for x in range(w)) for y in range(h)]
def regra(c, n, f, w, h):
    """O desenho de uma face, vista do lado esquerdo dele, como no perfil da imagem (`west` é o de fora; `east`, o de dentro)."""
    t = c["tipo"]; p = PELE.get(n, {})
    if t == "racha": return ["r" * w] * h
    if t == "dente": return (["Q" * w] * (h - 1) + ["P" * w]) if n[6] == "c" else ["P" * w] + ["Q" * w] * (h - 1)
    if t == "gengiva": return ["".join("v" if (x * 2 + y) % 5 else "u" for x in range(w)) for y in range(h)]
    if t == "gola": return ["c" * w] * h
    if t == "goela": return ["".join("u" if (x + y) % 3 == 0 else "v" for x in range(w)) for y in range(h)]
    if t == "lingua": return ["".join("O" if f == "up" and w == 3 and x == 1 and h * .45 <= y < h * .85 else "o" if f == "up" else "v" for x in range(w)) for y in range(h)]
    if t == "palpebra": return ["".join("fe"[(x + y) % 2] for x in range(w)) for y in range(h)]
    if t == "olho": return {"west": ["XEDX", "BEDD"], "north": ["E"] * h, "south": ["X"] * h, "up": ["X"] * h, "down": ["D"] * h}.get(f, ["X" * w] * h)
    if t in ("chifre", "garra", "espinho"):
        if f == "west" and "west" in p: return p["west"]
        if f == "east": return vira(p["west"]) if "west" in p and t == "espinho" else osso(w, h, 1)
        if f in p: return p[f]
        if t == "garra" and f in ("up", "north"): return osso(w, h, 2, "PQPQ", "QR")
        if f == "down" and t != "garra": return ["T" * w] * h
        if f == "up" and t != "garra": return ["PQ"[(x + y) % 2] * 1 for y in range(h) for x in [0]] if w == 1 else ["".join("PQ"[(x + y) % 2] for x in range(w)) for y in range(h)]
        r = osso(w, h, len(f)); return ["f" * w] * 2 + r[2:] if n == "chifre1" and f in ("north", "south", "east") else r
    if f == "east": return vira(p["west"]) if not c["lado"] else vira(apaga(p["west"]))
    if f in p: return p[f]
    L = p["west"]
    if f == "north": return [liso([l])[0][0] * w for l in L]
    if f == "south": return [apaga([l])[0][-1] * w for l in L]
    if f == "up": return [liso([L[0]])[0][min(y, len(L[0]) - 1)] * w for y in range(h)]
    return [apaga([L[-1]])[0][::-1][min(y, len(L[0]) - 1)] * w for y in range(h)]


def pintar(m):
    """As texturas de cada cubo e as três que acendem: os olhos, a boca e as rachaduras."""
    saida, luzes = [], {"olhos": [], "boca": [], "racha": []}
    for c in m.cubos:
        A = {}; B = {k: {} for k in luzes}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esq = c["lado"] == 1; L = regra(c, n, TROCA.get(f, f) if esq else f, w, h); T = np.zeros((h, w, 4), np.uint8); A[f] = T
            for k in B: B[k][f] = np.zeros_like(T)
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), L))
            if esq: L = vira(L)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    T[y, x] = (*CORES[k], 255)
                    for nome, ls in (("olhos", OLHOS), ("boca", BOCA), ("racha", RACHA)):
                        if k in ls: B[nome][f][y, x] = (*(ACESA if nome == "racha" else CORES)[k], 255)
            if c["tipo"] in ("pele", "costela", "gola", "dedo", "dedinho", "palpebra"): q = T[..., :3].astype(float); T[..., :3] = np.where((q[..., :1] - q[..., 2:] > 12), q, q * TOM).round()
        saida.append(A); [luzes[k].append(B[k]) for k in luzes]
    return saida, luzes
def aceso(T, *Bs):
    """As texturas juntas, como no jogo quando elas acendem (para as folhas)."""
    for B in Bs: T = [{f: np.where(b[f][..., 3:] > 0, b[f], t[f]) for f in t} for t, b in zip(T, B)]
    return T
