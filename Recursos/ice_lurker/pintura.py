"""
A pintura do Ice Lurker. As letras foram lidas quadradinho por quadradinho na imagem de referência, nas quatro vistas (ler_imagem.py), e estão em pele.json; o que a
imagem não mostra é pintado em `regra` com as mesmas manchas, sempre no mesmo desenho (nenhum grão solto). O lado direito é o espelho do esquerdo.

a até l os azuis da pele, do mais escuro ao mais claro; m a p os azuis acinzentados da neve; 0 a 7 os pretos, até o azul dos cantos do abdômen; Y y Z z os olhos e N a
órbita; W w os dentes; u v R T a boca, da goela à língua. Acendem os olhos, sempre, e o que é frio (cristas, escamas, garganta e boca), só durante o sopro.
"""
import json, os
import numpy as np
from modelo import AQUI, rot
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
CORES = P("a=48737f b=568793 c=5f939f d=689dab e=71a7b4 f=7ab2be g=84bbc7 h=8fc4d0 i=9dcbd4 j=a3d6df k=addee7 l=bfe7ee m=82a6ae n=93b3bb o=a2c0c7 p=b0cdd3 0=131318 1=1b1a20 2=222127 3=2b2a31 4=353840 5=444b55 6=55626d 7=657c88 "
          "Y=640604 y=b81408 Z=a80a06 z=d8463a N=24363f W=e6eef0 w=bccdd1 u=16232c v=22363f R=3b5a68 T=6f8fa6 t=5b7990")
# a luz do jogo apaga o azul: os tons da pele vão um pouco mais vivos do que os lidos na imagem, para ficarem como ela lá dentro
for _k in 'abcdefghijklmnop4567': CORES[_k] = np.minimum(255, np.round(CORES[_k] * (.97, 1.10, 1.13)))
AZUL, NEVE, PRETO, OLHOS = "abcdefghijkl", "mnop", "01234567", "YyZz"
_l = os.path.join(AQUI, "pele.json"); PELE = json.load(open(_l, encoding="utf-8")) if os.path.exists(_l) else {}


# as manchas: quadradinhos em grupos de dois, cada fila deslocada; os tons se repetem numa ordem fixa
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 2, -1, 0, 1, 0, -2, 1)
def placa(x, y, s): fila = (y + s) // 2; return ORDEM[((x + fila + s * 3) // 2 * 5 + fila * 7 + s) % 17]
def gelo(x, y, tom=5, s=0): return AZUL[max(0, min(11, round(tom) + placa(x, y, s)))]
def negro(x, y, tom=2, s=0): return PRETO[max(0, min(4, round(tom) + (placa(x, y, s) + 1) // 2))]
def semente(n): return sum(map(ord, n)) % 13
def vira(L): return [l[::-1] for l in L]
def tira(L): return [l.translate(str.maketrans("YyZzN", "ddeed")) for l in L]          # sem olhos: o que não aparece na imagem
def manchas(w, h, tom, s, luz=1.2): """Pele que a imagem não mostra: mais clara em cima."""; return ["".join(gelo(x, y, tom + luz * (1 - 2 * y / max(1, h - 1)) if h > 1 else tom, s) for x in range(w)) for y in range(h)]
def pretas(w, h, tom, s): return ["".join(negro(x, y, tom, s) for x in range(w)) for y in range(h)]
def gomo(x, y, w, h, f):
    """A frente e as costas de um gomo do abdômen, como a imagem mostra os lados: o meio mais claro, um anel escuro e os cantos azulados."""
    a, b = abs(2 * (x + .5) / w - 1), abs(2 * (y + .5) / h - 1); r = np.hypot(a, b); alto = y < h / 2
    return "2" if r < .62 else "1" if r < 1.06 else "2" if r < 1.17 else ("4" if alto else "3") if r < 1.28 else "5" if alto else "4"
def regra(c, n, f, w, h):
    """O desenho de uma face, vista do lado esquerdo dele, como no perfil da imagem (`west` é o de fora; `east`, o de dentro)."""
    t = c["tipo"]; s = semente(n + f)
    if n[-2:] == "_t" and t in ("pata", "anca", "pe", "casco"): n = n[:-1] + "m"; s = semente(n + f)          # as patas de trás têm a pele das da frente
    p = PELE.get(n, {})
    if t == "dente": return ["w" * w if f in ("up", "down", "south") else "W" * w] * (h - 1) + [("w" if f != "down" else "W") * w]
    if t == "lingua": return ["".join("T" if f == "up" and x == w // 2 else "t" for x in range(w)) for y in range(h)]
    if t == "ceu": return ["".join("v" if (x + 2 * y) % 4 else "R" for x in range(w)) if f == "down" else "u" * w for y in range(h)]
    if t == "palpebra": return [("d" if y % 2 == 0 else "c") * w for y in range(h)]
    if t == "chifre": return pretas(w, h, dict(up=3, south=2.6, west=2, east=1.6, north=1.6, down=1)[f], s)
    if t == "dedo": return pretas(w, h, 3 if f == "north" else 2, s)
    if t == "garra": return ["".join("3" if y == 0 and f not in ("up", "down") else "1" if y == h - 1 else "2" for x in range(w)) for y in range(h)]
    if t == "casco": return ["".join("3" if f == "up" and (x + y) % 2 == 0 else "2" if f != "down" and y == 0 else "1" for x in range(w)) for y in range(h)]
    if t == "crista":          # a ponta coberta de neve, o pé mais escuro
        if f == "up": return ["k" * w] * h
        return ["".join("p" if y == 0 else "on"[(x + s) % 2] if y == 1 and h > 3 else "f" if (x + y + s) % 3 else "d" for x in range(w)) if y < h - 1 or h < 3 else "c" * w for y in range(h)]
    if t == "espinho": return ["".join("kji"[(x + y) % 3] if f != "down" else "g" for x in range(w)) for y in range(h)]
    if t == "escama": return [("l" if f in ("west", "south") else "k" if f == "up" else "f") * w] * h
    if n[:5] == "femur": return manchas(w, h, dict(east=7, west=3.2, up=6, down=4).get(f, 5), s, .8)          # deitado: a face de cima é a `east`
    if t == "anca" and f not in p: return manchas(w, h, 7 if f == "up" else 3.5 if f == "down" else 5, s)
    if t == "pe": return manchas(w, h, 7 if f == "up" else 3 if f == "down" else 5, s)
    if f in p: return p[f]
    if t == "pata": return manchas(w, h, dict(up=6, down=3).get(f, 5), s, 1.8)
    if n == "mandibula" and f == "up": return ["".join("R" if x in (0, w - 1) or y == 0 else "v" if y < h * .6 else "u" for x in range(w)) for y in range(h)]
    if n == "focinho" and f == "down": return ["".join("R" if x in (0, w - 1) or y == h - 1 else "vR"[y % 3 == 0] for x in range(w)) for y in range(h)]
    if n.startswith("abdomen"): return ["".join(gomo(x, y, w, h, f) for x in range(w)) for y in range(h)]
    if n == "cintura": return pretas(w, h, 2, s)
    if f == "east" and "west" in p and not c["lado"]: return vira(p["west"])
    if f == "east" and "west" in p: return vira(tira(p["west"]))
    return manchas(w, h, dict(up=6.5, down=3.5, south=5.5, north=4.5, west=5, east=4.5)[f], s)


def pintar(m):
    """As texturas de cada cubo e as que acendem: os olhos e o frio."""
    saida, luzes = [], {"olhos": [], "frio": []}
    for c in m.cubos:
        A, B, G = {}, {}, {}; n = c["nome"][:-2] if c["lado"] else c["nome"]
        for f in FACES:
            w, h = tamanho(c["tex"], f); esq = c["lado"] == 1; L = regra(c, n, TROCA.get(f, f) if esq else f, w, h); T = np.zeros((h, w, 4), np.uint8); A[f] = T; B[f] = np.zeros_like(T); G[f] = np.zeros_like(T)
            if len(L) != h or any(len(l) != w for l in L): raise ValueError((c["nome"], f, (w, h), L))
            if esq: L = vira(L)
            for y, l in enumerate(L):
                for x, k in enumerate(l):
                    T[y, x] = (*CORES[k], 255)
                    if k in OLHOS: B[f][y, x] = T[y, x]
                    v = frio(c, n, f, x, y, w, h, k)
                    if v: G[f][y, x] = (*v, 255)
        saida.append(A); luzes["olhos"].append(B); luzes["frio"].append(G)
    return saida, luzes
def frio(c, n, f, x, y, w, h, k):
    """A luz do sopro: as cristas da ponta para o pé, as escamas, uma listra que afina na garganta e no peito, e a boca por dentro."""
    t = c["tipo"]; claro, medio, fraco = (120, 226, 255), (52, 150, 206), (18, 74, 118)
    if t == "crista": return claro if y == 0 or f == "up" else medio if y < h * .6 else fraco
    if t in ("escama", "espinho"): return claro if t == "escama" else medio
    if t == "lingua": return claro
    if t == "ceu": return medio if f == "down" else fraco
    if k in "uvR" and t == "ler": return medio if k != "R" else fraco
    if f == "north" and n in ("pescoco1", "pescoco2", "pescoco3", "peito"):
        d = abs(x - (w - 1) / 2); m = (w / 2 - 1.2) * (.62 if n == "peito" else .8)
        return None if d > m or n == "peito" and y > h * .6 else claro if d < m * .4 and y % 3 != 2 else medio if d < m * .75 else fraco
    return None
