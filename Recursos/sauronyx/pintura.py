"""
A pintura do Sauronyx (verde) e do Rusted (laranja): o mesmo desenho, letra por letra, em duas paletas. As letras foram lidas quadradinho por quadradinho na imagem de
referência, nas quatro vistas e nas duas cores (ler_imagem.py), e estão em pele.json; o que a imagem não mostra continua o que está ao lado.

0 a 9 a pele, da mais escura à mais clara do ventre; L l m n o neon das manchas, do miolo claro à borda; q r s o dos espinhos; X a órbita, E o olho, N a narina; T t os dentes; o u v a boca; k K a garra.
O neon vai apagado na pele e aceso na outra textura (`pintar(m, cor, True)`), que o jogo clareia quando ele ruge ou cospe e apaga quando ele morre.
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
            if T is not None and c["tipo"] == "folha": h, w = T[i][f].shape[:2]; ok[ok] = T[i][f][(r[ok] * h).astype(int), (s[ok] * w).astype(int), 3] > 0
            prof[y0:y1, x0:x1][ok] = t[ok]; dono[y0:y1, x0:x1][ok] = i; lado[y0:y1, x0:x1][ok] = k; uv[y0:y1, x0:x1][ok] = np.stack([s, r], -1)[ok]
    return prof, dono, lado, uv
def desenha(T, traco, cubos, sombra=True):
    _, dono, lado, uv = traco; img = np.zeros((*dono.shape, 4), np.uint8)
    for i in np.unique(dono[dono >= 0]):
        for k, f in enumerate(FACES):
            s = (dono == i) & (lado == k)
            if not s.any(): continue
            t = T[i][f]; h, w = t.shape[:2]; q = uv[s]; cor = t[np.clip((q[:, 1] * h).astype(int), 0, h - 1), np.clip((q[:, 0] * w).astype(int), 0, w - 1)].astype(float)
            if sombra and cubos[i]["tipo"] not in ("folha", "papo"): cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img


P = lambda t: {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in (x.split("=") for x in t.split())}
COMUM = "k=101013 K=1c1c20 T=c2b9b1 t=9d948b o=9a4946 u=6b2527 v=7f3132 X=150c09 N=100a08 "
CORES = dict(laranja=P(COMUM + "0=33231d 1=3f2b25 2=492f28 3=52372e 4=5a3e33 5=66463a 6=754e40 7=835b4a 8=926453 9=a57059 L=ffab14 l=fc7f0c m=fa5a04 n=e2430c q=fd6313 r=e54e0a s=c43c08 E=ff0f08"),
             verde=P(COMUM + "0=212c20 1=2a3726 2=31412a 3=39492f 4=405333 5=4a603c 6=587346 7=638050 8=6e8d57 9=7f9c60 L=a8fc3c l=88f216 m=68de08 n=5cb80e q=76da10 r=66ba0e s=559a0e E=ffdc1c"))
ENERGIA = "LlmnqrsE"
_l = os.path.join(AQUI, "pele.json"); PELE = json.load(open(_l, encoding="utf-8")) if os.path.exists(_l) else {}


def vira(L): return [l[::-1] for l in L]
def liso(L): return [l.translate(str.maketrans("LlmnXEN", "4443333")) for l in L]          # sem neon: o lado de dentro dos membros
def regra(c, n, f, w, h):
    """O desenho de uma face, vista do lado esquerdo dele, como no perfil da imagem (`west` é o de fora; `east`, o de dentro). None: não existe."""
    t = c["tipo"]; p = PELE.get(n, {})
    if t == "folha": return None if f not in ("east", "west") else p["west"] if f == "west" else vira(p["west"])
    if t == "dente": return [("T" if y < h * .6 or c["nome"][6] == "b" else "t") * w for y in range(h)]
    if t == "gengiva": return ["v" * w] * h
    if t == "goela": return ["u" * w] * h
    if t == "lingua": return ["o" * w] * h
    if t == "garra": return [("K" if f == "up" else "k") * w for y in range(h)]
    if t == "papo": return ["".join("mlmmlLlmmlmnllmLlmmnl"[(x // 2 * 4 + y * 9 + (x // 2 * y) % 5 + len(f)) % 21] for x in range(w)) for y in range(h)]
    if f == "east": return vira(p["west"]) if not c["lado"] else vira(liso(p["west"]))
    if f in p: return p[f]
    L = p["west"]
    if f == "north": return [liso([l])[0][0] * w for l in L]
    if f == "south": return [liso([l])[0][-1] * w for l in L]
    if f == "up": return [liso([L[0]])[0][min(y, len(L[0]) - 1)] * w for y in range(h)]
    return [liso([L[-1]])[0][::-1][min(y, len(L[0]) - 1)] * w for y in range(h)]


def pintar(m, cor="laranja", extras=False):
    """As texturas de cada cubo; com `extras`, também o que acende."""
    V = CORES[cor]; saida, acesas = [], []; ac = ENERGIA
    for c in m.cubos:
        A, B = {}, {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esq = c["lado"] == 1; L = regra(c, n, TROCA.get(f, f) if esq else f, w, h); T, Q = np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8); A[f], B[f] = T, Q
            if L is None: continue
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), L))
            if esq: L = vira(L)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    if k == ".": continue
                    if k in ac: Q[y, x] = (*V[k], 255); T[y, x] = (*(V[k] * .82 + V["2"] * .08).round(), 255)          # apagada: a mesma cor, sem força
                    else: T[y, x] = (*V[k], 255)
        saida.append(A); acesas.append(B)
    return (saida, acesas) if extras else saida
def aceso(T, B):
    """As duas texturas juntas, como no jogo quando ele ruge (para as folhas)."""
    return [{f: np.where(b[f][..., 3:] > 0, b[f], t[f]) for f in t} for t, b in zip(T, B)]
