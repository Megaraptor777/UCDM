"""
A pintura do Arvoris. As letras foram lidas quadradinho por quadradinho na imagem de referência, nas quatro vistas (ler_imagem.py), e estão em pele.json; o que a
imagem não mostra continua o que está ao lado.

a a g os verdes da pele, do mais escuro ao mais claro; l a q o ventre; 1 a 6 as folhas; A a F a casca (faixas do dorso, dedos e galhada) e G H a casca com musgo; N a
narina e K a órbita; Y e y os olhos; W e w os dentes; u v R T a boca, da goela à língua. Só os olhos brilham no escuro, e o jogo os apaga quando ele se esconde.
"""
import json, os
import numpy as np
from modelo import AQUI, FOLHAS, LEQUE, rot
FACES = ("north", "south", "west", "east", "up", "down")
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)), west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
def tamanho(tex, f): w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def luz(n): """A sombra da imagem, por face (a das folhas de conferência)."""; return .82 + .22 * max(0, n[1]) + .14 * min(0, n[1]) + .16 * max(0, -n[2]) - .04 * max(0, n[2])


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
def tracar(cam, cubos, T):
    """Para cada pixel: qual cubo, qual face e que ponto (u, v de 0 a 1) aparece. O que uma folha tem de transparente deixa ver o que está atrás."""
    L, A = cam.L, cam.A; prof = np.full((A, L), 1e9); dono = np.full((A, L), -1, int); lado = np.zeros((A, L), int); uv = np.zeros((A, L, 2)); D = cam.raios()
    for i, c in enumerate(cubos):
        for k, f in enumerate(FACES):
            alfa = T[i][f][..., 3]; inteira = alfa.all()
            if not alfa.any(): continue
            o, a, b, n = face(c, f)
            if n @ (o - cam.olho) >= -1e-6: continue
            q = cam.projeta([o, o + a, o + b, o + a + b]); x0, y0 = np.maximum(np.floor(q.min(0)).astype(int), 0); x1, y1 = np.minimum(np.ceil(q.max(0)).astype(int) + 1, (L, A))
            if x1 <= x0 or y1 <= y0: continue
            d = D[y0:y1, x0:x1]; t = (n @ (o - cam.olho)) / np.minimum(d @ n, -1e-9); P = cam.olho + d * t[..., None] - o; s, r = P @ a / (a @ a), P @ b / (b @ b); ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1) & (t < prof[y0:y1, x0:x1])
            if not inteira: h, w = alfa.shape; ok &= alfa[np.clip((r * h).astype(int), 0, h - 1), np.clip((s * w).astype(int), 0, w - 1)] > 0
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([s, r], -1)[ok]
    return prof, dono, lado, uv
def desenha(T, traco, cubos, sombra=True):
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            t = T[i][f]; h, w = t.shape[:2]; q = uv[s]; cor = t[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra and cubos[i]["tipo"] != "olho": cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img


P = lambda t: {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in (x.split("=") for x in t.split())}
CORES = P("a=22371a b=2a4520 c=305022 d=365a26 e=3e6629 f=487430 g=528038 l=3f4b2d m=4c5a34 n=5a6a3e o=687a48 p=778a52 q=869a5e 1=2f3416 2=3c441b 3=485220 4=566226 5=64722c 6=748236 A=3a2a1e B=4a3524 C=5a422c D=6a4f34 E=7a5e3e F=8c6e4a G=454020 H=5c5228 N=101a0c K=1d3018 Y=fdf03a y=d8bc1e W=f4f4f0 w=cfd1cc u=4a1c20 v=6e2c32 R=8c3f48 T=b0555c")
VERDE, VENTRE, FOLHA, CASCA, OLHOS = "abcdefg", "lmnopq", "123456", "ABCDEFGH", "Yy"
_l = os.path.join(AQUI, "pele.json"); PELE = json.load(open(_l, encoding="utf-8")) if os.path.exists(_l) else {}


def vira(L): return [l[::-1] for l in L]
def tira(L): return [l.translate(str.maketrans("NKYy", "bbcc")) for l in L]          # sem olhos nem narinas: o que não aparece na imagem
def casca(w, h, d=0, tons="BCDC", ponta=None):
    """A casca que a imagem não mostra, em quadradinhos grandes; `ponta`: os tons da ponta (em cima)."""
    return ["".join((ponta if ponta and y < h * .45 else tons)[(x * 2 + y * 3 + d) % 4] for x in range(w)) for y in range(h)]
def regra(c, n, f, w, h):
    """O desenho de uma face, vista do lado esquerdo dele, como no perfil da imagem (`west` é o de fora; `east`, o de dentro)."""
    t = c["tipo"]; p = PELE.get(n, {})
    if t == "folha":
        if f not in ("west", "east"): return ["." * w] * h
        L = [l.replace("x", "2") for l in FOLHAS[n[2:]][7].split()]; return L if f == "west" else vira(L)
    if t == "leque":
        if f not in ("up", "down"): return ["." * w] * h
        L = ["".join(LEQUE[x][y] for x in range(12)).replace("x", "c").translate(str.maketrans("2345", "bdef")) for y in range(16)]; return L if f == "up" else L[::-1]
    if t == "dente": return ["w" * w if f in ("up", "down", "south") else "W" * w] * h
    if t == "gengiva": return ["".join("v" if (x * 2 + y) % 5 else "R" for x in range(w)) for y in range(h)]
    if t == "goela": return ["".join("u" if (x + y) % 3 == 0 else "v" for x in range(w)) for y in range(h)]
    if t == "lingua": return ["".join("T" if f == "up" and (x + y) % 3 else "R" for x in range(w)) for y in range(h)]
    if t == "palpebra": return ["b" * w] * h
    if t == "olho": return {"west": ["YY"], "north": ["Y"]}.get(f, ["K" * w] * h)
    if t == "garra": return p[f] if f in p else [("B" if f == "down" else "D" if f in ("up", "north") else "C") * w] * h if h == 1 or f in ("up", "down") else [("BC" if y % 2 else "CD")[0 if f in ("east", "south") else 1] * w for y in range(h)]
    if t == "chifre" and f not in p: return casca(w, h, len(f), "ABCB", "CDDC" if f in ("up", "north") else "BCDC") if f != "east" or "west" not in p else vira(p["west"])
    if f == "east": return vira(p["west"]) if not c["lado"] else vira(tira(p["west"]))
    if f in p: return p[f]
    L = p["west"]
    if f == "north": return [tira([l])[0][0] * w for l in L]
    if f == "south": return [tira([l])[0][-1] * w for l in L]
    if f == "up": return [tira([L[0]])[0][min(y, len(L[0]) - 1)] * w for y in range(h)]
    return [tira([L[-1]])[0][::-1][min(y, len(L[0]) - 1)] * w for y in range(h)]


def pintar(m):
    """As texturas de cada cubo e a que acende: os olhos."""
    saida, luzes = [], {"olhos": []}
    for c in m.cubos:
        A, B = {}, {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esq = c["lado"] == 1; L = regra(c, n, TROCA.get(f, f) if esq else f, w, h); T = np.zeros((h, w, 4), np.uint8); A[f] = T; B[f] = np.zeros_like(T)
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), L))
            if esq: L = vira(L)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    if k == ".": continue
                    T[y, x] = (*CORES[k], 255)
                    if k in OLHOS: B[f][y, x] = T[y, x]
        saida.append(A); luzes["olhos"].append(B)
    return saida, luzes
