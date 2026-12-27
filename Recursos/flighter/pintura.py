"""
A pintura do Flighter: couro vinho em dez tons, em placas de dois por dois sempre no mesmo desenho (nenhum grão solto). A pele das asas, a frente do tronco e a cara
são lidas da imagem de referência, quadradinho por quadradinho, e postas nos mesmos dez tons; o que ela não mostra (lados, costas, solas, avesso das asas) segue regras.
`brilho` é a outra textura, a do que acende: os olhos. O lado direito é o espelho do esquerdo.
"""
import numpy as np
import os
from PIL import Image
from modelo import A, AQUI, CHAO, U, XC, Z0, coluna, rot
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
    """As duas vistas da imagem que se medem, na mesma escala."""
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 4000, U, 1344, 756), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 22, 0), XC, CHAO - 22 * U, 4000, U, 1344, 756))[v]()
def girada(guinada, altura, L, A, esc, alvo, D=130):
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
            if T is not None: q = T[i][f]; h, w = q.shape[:2]; ok &= q[np.clip((r * h).astype(int), 0, h - 1), np.clip((s * w).astype(int), 0, w - 1), 3] > 0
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



# os dez tons de couro, do mais escuro ao mais claro (na imagem eles aparecem com a sombra da frente, que aqui se desfaz)
TONS = [np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for v in "1c0e0f 251314 2f1819 371c1d 3e1f21 482527 522c2d 5a3031 6b393c 77454b".split()]; SOMBRA = .8
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(O="b0100c", o="e8281c", n="140a0a", X="4a0c0c", g="7a1716", t="a3221f", T="c23a33", d="cfd2d3", D="eceeee", e="a9adb0", u="1d1112", U="2c1b1c", V="3b2627", k="6c3140", K="8c4552", q="4a2230").items()}
for i, c in enumerate(TONS): CORES[i] = np.minimum(c / SOMBRA, 255)
REF = np.array(Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"))[:376, :670].astype(float)          # a vista de frente
def tom(c): """O tom mais perto de uma cor da imagem; None para o branco do fundo."""; return None if c[0] > 150 or c[0] - c[1] < 8 else int(np.argmin([((c - t) ** 2).sum() for t in TONS]))
def le(P):
    """O tom que a vista de frente tem em volta de um ponto do modelo."""
    x, y = da_imagem("frente").projeta(P)[0]; q = REF[max(0, int(y) - 1):int(y) + 2, max(0, int(x) - 1):int(x) + 2].reshape(-1, 3); return tom(np.median(q, 0)) if len(q) else None
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k is None: T[y, x] = 0
                else: T[y, x, :3] = CORES[k]
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 1, -1, 0, 1, 0, -1, 1)
def semente(n): return sum(map(ord, n)) % 13
def couro(x, y, base=5, s=0): fila = (y + s) // 2; return max(1, min(8, int(round(base)) + ORDEM[((x + fila + s * 3) // 2 * 5 + fila * 7 + s) % 17]))
def simetrica(c, F, claro=0, falta=4):
    """A face da frente lida da imagem, com os dois lados iguais; devolve os tons por linha."""
    o, a, b, _ = face(c, "north"); h, w = F["north"].shape[:2]; G = [[le(o + a * (x + .5) / w + b * (y + .5) / h) for x in range(w)] for y in range(h)]; out = []
    for y in range(h):
        l = []
        for x in range(w): v = [k for k in (G[y][x], G[y][w - 1 - x]) if k is not None]; l.append(min(9, int(np.floor(np.mean(v) + .5)) + claro) if v else falta)
        out.append(l)
    return out


def peito(c, F):
    G = simetrica(c, F); G[0] = [k if 0 < i < len(G[0]) - 1 else 7 for i, k in enumerate([8] * len(G[0]))]; s = 3
    def cor(f, x, y, w, h):
        if f == "north": return G[y][x]
        if f == "south": return max(1, G[y][x] - 1) if abs(x - w // 2) > 0 else 6
        if f == "up": return 8 if y == h - 1 else 6 if x in (0, w - 1) or y == 0 else 7
        if f == "down": return 2
        z = frente(f, x, w); return 7 if y == 0 else couro(z, y, (6 if z < 3 else 5) - (y > h * .55) - (y > h * .8), s)
    pinta(F, cor)
def ventre(c, F):
    G = simetrica(c, F)
    def cor(f, x, y, w, h):
        if f == "north": return G[y][x]
        if f == "south": return max(1, G[y][x] - 1) if abs(x - w / 2 + .5) > .6 else 5
        if f == "down": return 3 if 0 < x < w - 1 and 0 < y < h - 1 else 2
        z = frente(f, x, w); return couro(z, y, 5 - (y < 3) - (y > h - 3) - (z > 4), 7) if f != "up" else 3
    pinta(F, cor)
def pescoco(c, F):
    um = c["nome"] == "pescoco1"; s = 1 if um else 4
    def cor(f, x, y, w, h):
        m = min(x, w - 1 - x)
        if f == "up": return 7 if y == h - 1 else 6
        if f == "down": return 3
        if f == "north": return 4 if m == 0 else (7 if y % 4 < 2 else 6) if m > 1 else (6 if y % 4 < 2 else 5)          # a garganta, em gomos claros
        if f == "south": return (4 if (x + y) % 2 else 3) if m else 3
        z = frente(f, x, w); return 7 if y == 0 and um else 5 if z == 0 else 5 + ((y // 2) % 2 == 0) if z == 1 else (5 if (z + y) % 2 == 0 and (z + y // 2 + s) % 3 else 3 if (z + y) % 2 else 4)          # escamas em xadrez nas costas
    pinta(F, cor)
def crista(c, F): b = c["nome"].endswith("b"); pinta(F, lambda f, x, y, w, h: (9 if y == 0 else 8 if y < h - 1 else 7) if not b else (8 if y == 0 else 7))
def espinho(c, F): pinta(F, lambda f, x, y, w, h: 5 if y == 0 else 4 if y == 1 else 3)


def cranio(c, F):
    G = simetrica(c, F, falta=5)
    def cor(f, x, y, w, h):
        m = min(x, w - 1 - x)
        if f == "north": return 2 if y >= 3 and m in (0, 1) and y in (3, 4) else (3 if y in (1, 2) and m == 2 else 6 if y == 0 else 5 + (m > 0) if y < 3 else 4)
        if f == "up": return 7 if m > 0 and y % 5 != 4 else 6
        if f == "south": return 3 if m and y > 2 else 4
        if f == "down": return 2 if y < 1 or y == 3 and m else 4 if m else 3
        z = frente(f, x, w)
        if y == 4 and z in (3, 4): return "oO"[z - 3]          # o olho, dois quadradinhos, na sombra dele
        if (y, z) in ((3, 3), (3, 4), (3, 5), (4, 2), (5, 3), (4, 5)): return 1
        if (y, z) in ((2, 3), (2, 4), (3, 2), (5, 2), (5, 4), (6, 3), (5, 5)): return 2
        return 6 if z == 0 and y < 8 else couro(z, y, 5 if y < 2 else 4, 2) if y < h - 1 else 3
    pinta(F, cor)
def focinho(c, F):
    def cor(f, x, y, w, h):
        m = min(x, w - 1 - x)
        if f == "north": return "n" if m == 1 and y in (1, 2) else 2 if m == 0 and y == 1 else 8 if y == 0 and m else 7 if m > 0 and y < 3 else 6 if y == 3 else 5
        if f == "up": return 7 if m > 0 else 5 if y % 3 else 6
        if f == "down": return "X"
        if f == "south": return 3
        z = frente(f, x, w); return 2 if y == 1 and z == 0 else 7 if y == 0 and z == 0 else 6 if z == 0 else 5 if y == 0 else 4 if (z + y // 2) % 3 else 3 if y == h - 1 else 5
    pinta(F, cor)
def ceu(c, F): pinta(F, lambda f, x, y, w, h: "g" if f != "down" or x in (0, w - 1) else "X" if 1 <= y <= 3 and x == w // 2 else "t" if y == 0 or y == h - 1 else "g")
def queixo(c, F): pinta(F, lambda f, x, y, w, h: (6 if x in (0, w - 1) or y == h - 1 else "X" if y < 2 else "t" if x == w // 2 else "g") if f == "up" else 4 + (x % 3 == 1) if f == "down" else (6 if y == 0 else 4) if f == "north" else 3 if f == "south" else (6 if y == 0 else 4) - ((frente(f, x, w) // 2) % 2))
def lingua(c, F): pinta(F, lambda f, x, y, w, h: "T" if f == "up" and y > 1 else "t")
def presa(c, F): pinta(F, lambda f, x, y, w, h: "e" if f in ("up", "down") else ("D" if y < 3 else "d") if f == "north" else "d" if y < 2 else "e")
def palpebra(c, F): pinta(F, lambda *a: 3)
def orelha(c, F):
    """`north`: dentro da concha, rosada, com a borda escura; `south`: o avesso, de couro."""
    k = int(c["nome"][6]); pinta(F, lambda f, x, y, w, h: 6 if f == "up" else 3 if f == "down" else (4 if y < 2 or k == 3 else "k" if k == 0 and y < 4 else "K" if (y > 2 and k == 2) or (k == 1 and y > 3) else "k" if y < h - 1 else "q") if f == "north" else (6 if y == 0 else 5 if y < h * .5 else 4) if f == "south" else 5 if y < 2 else 4)
def orla(c, F): pinta(F, lambda f, x, y, w, h: 5 if f == "up" else 3 if f in ("down", "south") else 4 if y < 3 else 3)


def cauda(c, F):
    s = semente(c["nome"]); pinta(F, lambda f, x, y, w, h: (5 if f != "down" and x not in (0, w - 1) else 4) if w == 1 or h == 1 else (5 if min(x, w - 1 - x) else 4) - (y % 3 == 2) if f == "up" else 5 - (y % 3 == 0) - (min(x, w - 1 - x) == 0) if f == "down" else 4 if f in ("north", "south") else couro(frente(f, x, w), y, 5 - (y > h // 2), s))
def osso_asa(c, F):
    """Claro em cima, escuro embaixo, com um risco de luz na quina; as juntas são mais escuras."""
    def cor(f, x, y, w, h):
        if f == "up": return 8 if h < 2 or y == h - 1 else 7
        if f == "down": return 2
        if f in ("west", "east"): return 5
        return (7 if y == 0 else 5 if y < h - 1 or h < 3 else 3) - (x in (0, w - 1) and w > 3) - (h == 1)
    pinta(F, cor)
def membrana(c, F, m):
    p, e, a0, a1, L, topo, fundo, ini, fim = m.PLACAS[c["nome"][:-2]]; o, a, b, _ = face(c, "north"); h, w = F["north"].shape[:2]; G = {}; dobra = c["nome"].startswith("pele1")
    for x in range(w):
        # de `north`, a coluna 0 fica à direita dele: do lado esquerdo dele, ela é a de dentro da asa
        q = o + a * (x + .5) / w; s = (x + .5) / w * (fim - ini) + ini; osso = a0 + (a1 - a0) * min(1, s / L); fim_ = None; vis = {}
        for y in range(h):
            P = q + b * (y + .5) / h; al = coluna(P)[1]; k = le(P)
            if al < osso: G[x, y] = None if al < osso - .6 else 3; continue
            vis[y] = k; G[x, y] = k if k is None else min(k, 7) if al > osso + 1.9 else 3
        dentro = abs(coluna(q)[0]) < 6.6
        if dentro:          # atrás do corpo a imagem não mostra: a pele segue até a coxa
            for y in vis: al = coluna(q + b * (y + .5) / h)[1]; G[x, y] = None if al > 19.3 else 5 if al > osso + 1.9 else 3
        else:
            acabou = False
            for y in sorted(vis): acabou |= vis[y] is None and coluna(q + b * (y + .5) / h)[1] > osso + 4; G[x, y] = None if acabou else 5 if G[x, y] is None else G[x, y]
    pinta(F, lambda f, x, y, w_, h_: (G[x, y] if f == "north" else None if G[w - 1 - x, y] is None else max(1, G[w - 1 - x, y] - 1) if f == "south" else None) if f in ("north", "south") else None)
def coxa(c, F): pinta(F, lambda f, x, y, w, h: 5 if f == "up" else 3 if f == "down" else (6 if x == w // 2 else 5) - (y > h - 2) if f == "north" else couro(frente(f, x, w) if f in ("west", "east") else x, y, 5 - (y > h - 3) - (f == "south"), 5))
def canela(c, F): pinta(F, lambda f, x, y, w, h: 3 if f in ("up", "down") else (7 if y == 0 else 5 if y == 1 else 4) if f == "north" else 4 - (y > 2) if f == "south" else 4 - (y % 3 == 2))
def dedo(c, F): pinta(F, lambda f, x, y, w, h: 6 if y == 0 else 5 if f != "south" else 4)
def garra(c, F): pinta(F, lambda f, x, y, w, h: "u" if f in ("up", "down") else "V" if y == 0 and h > 1 else "U" if y == 1 and h > 2 else "u")
REGRA = dict(peito=peito, ventre=ventre, pescoco=pescoco, crista=crista, espinho=espinho, cranio=cranio, focinho=focinho, ceu=ceu, queixo=queixo, lingua=lingua, presa=presa, palpebra=palpebra, orelha=orelha, orla=orla, cauda=cauda, osso_asa=osso_asa, coxa=coxa, canela=canela, dedo=dedo, garra=garra)


def espelha(m, saida):
    nome = {c["nome"]: i for i, c in enumerate(m.cubos)}
    for i, c in enumerate(m.cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida
def pintar(m):
    saida = []
    for c in m.PRONTO:
        if c["lado"] == 1: saida.append(None); continue
        F = {f: np.full((*tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in FACES}
        membrana(c, F, m) if c["tipo"] == "membrana" else REGRA[c["tipo"]](c, F); saida.append(F)
    return espelha(m, saida)


def brilho(m, T):
    """O que acende, preto no resto: os olhos."""
    olho = {tuple(CORES[k].astype(int)): v for k, v in dict(O=(150, 14, 10), o=(255, 58, 44)).items()}; out = []
    for c, F in zip(m.cubos, T):
        g = {}
        for f, t in F.items():
            q = np.zeros_like(t)
            for y in range(t.shape[0]):
                for x in range(t.shape[1]):
                    v = olho.get(tuple(int(a) for a in t[y, x, :3])) if c["tipo"] == "cranio" else None
                    if v: q[y, x] = (*v, 255)
            g[f] = q
        out.append(g)
    return out
