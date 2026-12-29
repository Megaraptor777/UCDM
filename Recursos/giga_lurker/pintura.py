"""
A pintura do Giga Lurker: couro verde em placas de poucos tons, sempre no mesmo desenho (nenhum grão solto), a barriga em placas claras do queixo à cintura, uma listra
escura de cada lado do pescoço, os chifres e os espinhos vermelhos, escuros na raiz, e o abdômen e os pés pretos. `brilho` é a outra textura, a do que acende: só os
olhos. O lado direito é o espelho do esquerdo.
"""
import numpy as np
from modelo import CHAO, U, Z0, rot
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
    """As quatro vistas da imagem, todas na mesma escala."""
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 4000, U, 1344, 756), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 22, 0), 1007.5, CHAO - 22 * U, 4000, U, 1344, 756),
                cima=lambda: Camera((0, 0, 1), (0, -1, 0), (0, 0, 0), Z0, 188.5, 4000, U, 1344, 756), baixo=lambda: Camera((0, 0, 1), (0, 1, 0), (0, 0, 0), Z0 + 673, 189, 4000, U, 1344, 756))[v]()
def girada(guinada, altura, L, A, esc, alvo, D=300):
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


# couro: F a mais escura, depois A até E; oliva do queixo: 1 a 4; barriga: v w y z; preto: p q r s; vermelho: k0 a k5; unha: u U; dente: d D_ (raiz: e); boca: X fundo, g gengiva, t T língua; olho: O o
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(F="16271a", A="1c3222", B="264329", C="2e5034", D="395f3d", E="466f48", v="2c4229", w="475d39", y="5f7148", z="74835a", Z="87976a",
        _1="42573a", _2="50664a", _3="5e7450", _4="6f845d", p="111113", q="1b1b1e", r="26262a", s="333237", u="1d1c20", U="39363e", d="a99b7c", D_="cdbf9e", e="8d7d62", X="3c1c1a", g="6a3a35", t="8c4c49", T="a5605b", O="e6d92a", o="fbff63", n="0f1c13", S="1a2a16", P="4e6a40", Q="66804f",
        k0="25080d", k1="3f0b12", k2="5c1118", k3="7b1a20", k4="96242a", k5="b03636").items()}
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k: T[y, x, :3] = CORES[k]
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x


# as placas: duas por duas, cada fila deslocada; os tons se repetem numa ordem fixa
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 2, -1, 0, 1, 0, -2, 1)
for i in range(9): a, b = CORES["ABCDE"[i // 2]], CORES["ABCDE"[min(4, i // 2 + 1)]]; CORES["c%d" % i] = (a + b) / 2 if i % 2 else a
for i in range(7): a, b = CORES["pqrs"[i // 2]], CORES["pqrs"[min(3, i // 2 + 1)]]; CORES["b%d" % i] = (a + b) / 2 if i % 2 else a
def placa(x, y, semente): fila = (y + semente) // 2; return ORDEM[((x + fila + semente * 3) // 2 * 5 + fila * 7 + semente) % 17]
def couro(x, y, tom=2.0, semente=0): """`tom`: 0 o mais escuro, 4 o mais claro."""; return "c%d" % max(0, min(8, round(2 * tom) + placa(x, y, semente)))
def negro(x, y, tom=1.0, semente=0): return "b%d" % max(0, min(6, round(2 * tom) + placa(x, y, semente)))
def semente(n): return sum(map(ord, n)) % 13


def escudos(x, y, w, h, passo=4):
    """As placas da garganta: no meio um gomo claro, com o vão escuro debaixo; dos lados elas escalonam."""
    m = min(x, w - 1 - x); k = (y + (m == 1 or m == 2)) % passo
    return "B" if m == 0 else "v" if k == passo - 1 else ("w" if m <= 2 else "y") if k else ("w" if m == 1 else "y" if m == 2 else "z")
def barriga(x, y, w, h, passo=4):
    """De baixo: placas largas e claras, uma por gomo, com o vão verde entre elas."""
    m = min(x, w - 1 - x); k = y % passo; return "B" if m == 0 else "v" if k == passo - 1 else "w" if m == 1 else "y" if m == 2 or k == 0 or (x + y // passo) % 5 == 0 else "Z"
def tronco(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "down": return barriga(x, y, w, h)
        if f == "up": return "D" if y == 0 else "A" if y == h - 1 and n != "tronco3" else couro(x, y, 2.9 if 1 < x < w - 2 else 2.3, s)
        if f in ("north", "south"): return couro(x, y, 1.6, s)
        z = frente(f, x, w)
        return "D" if y == 0 and z % 3 else "B" if y == h - 1 else couro(z, y, 2.4 if y < 2 else 1.7 if y < h * .45 else .9 if y < h * .8 else 1.5, s)
    pinta(F, cor)
def couraca(n, F, listra):
    """O pescoço e o peito: as placas claras na frente, uma listra escura de lado e um fio claro na quina de cima."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return "D" if x in (0, w - 1) or y in (0, h - 1) else "B"
        if f == "down": return "A"
        if f == "north": return "D" if y == 0 else escudos(x, y - 1, w, h)
        if f == "south": return "D" if y == 0 else couro(x, y, 2.2, s)
        z = frente(f, x, w)
        if y == 0: return "D"
        return "F" if z == listra else "A" if z == listra + 1 and (y + s) % 5 < 2 else couro(z, y, 1.8 if z < listra else 1.5 if z < w - 2 else 2.2, s)
    pinta(F, cor)
def pescoco(n, F): couraca(n, F, 4)
def peito(n, F): couraca(n, F, 5)
def papo(n, F): pinta(F, lambda f, x, y, w, h: "C" if f in ("south", "up", "down") else "z" if f == "north" and 0 < x < w - 1 and y % 3 else "Q" if f == "north" and y % 3 else "P")
def cintura(n, F): pinta(F, lambda f, x, y, w, h: negro(x, y, 1.6 if f == "up" else .5 if f == "down" else 1.2 if y < h // 2 else .6, 3))
def abdomen(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "north": return negro(x, y, 1.6 if y < 3 else 1.1 if y < 9 else .6, s)
        if f == "south": return negro(x, y, 1.3 if y < h // 2 else .7, s)
        z = y if f == "up" else h - 1 - y if f == "down" else frente(f, x, w); fundo = h if f in ("up", "down") else w
        if z == fundo - 1 and n != "abdomen6": return "p"
        return negro(x, y, 2.0 if 0 < x < w - 1 else 1.5, s) if f == "up" else negro(x, y, 1.2, s) if f == "down" else negro(z, y, 1.9 if y < h * .25 else 1.4 if y < h * .55 else .8 if y < h * .8 else .3, s)
    pinta(F, cor)


def cranio(n, F):
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 2.9 if 0 < x < w - 1 else 2.4, 2)
        if f == "north": return "D" if y == 0 else couro(x, y, 2.3, 4)
        if f == "down": return "X" if y < 4 else "A"
        if f == "south": return couro(x, y, 1.6, 2)
        z = frente(f, x, w)
        if y == 2 and z in (3, 4): return "S"          # debaixo do olho
        if y == 2 and z in (2, 5) or y in (1, 3) and z in (2, 3, 4, 5): return "F" if (y, z) not in ((1, 2), (3, 5)) else "A"
        if z == 0: return "D" if y < 5 else "C"
        return couro(z, y, 2.4 if y == 0 else 1.7 if y == h - 1 else 2.0, 5)
    pinta(F, cor)
def olho(n, F): pinta(F, lambda f, x, y, w, h: "o" if f in ("west", "east") and frente(f, x, w) == 1 or f in ("up", "down") else "O")
def focinho(n, F):
    pinta(F, lambda f, x, y, w, h: "g" if f == "down" else "D" if f == "north" else ("E" if 1 < x < w - 2 and y else "D") if f == "up" else "A" if f == "south" else "D" if y == 0 else couro(frente(f, x, w), y, 2.0 if y < 3 else 1.5, 7))
def nariz(n, F):
    def cor(f, x, y, w, h):
        if f == "down": return "g"
        if f == "north": return "n" if y == 1 and x in (1, 4) else "D" if y == 0 else "B" if y == h - 1 else "C"
        if f == "up": return "D" if 1 < x < w - 2 and y else "C"
        if f == "south": return "A"
        z = frente(f, x, w); return "n" if y == 1 and z == 1 else "D" if y == 0 else "B" if y == h - 1 else "C"
    pinta(F, cor)
def ceu(n, F): pinta(F, lambda f, x, y, w, h: "g" if f != "down" or x in (0, w - 1) or y % 3 == 0 else "t")
def bochecha(n, F):
    def cor(f, x, y, w, h):
        if f == "down": return "w" if y == 0 else "y" if 1 < x < w - 2 else "w"
        if f in ("up", "north"): return "X" if 0 < x < w - 1 else "_2"
        if f == "south": return "A"
        z = frente(f, x, w); return ("_3" if z == 1 else "_2") if y == 0 else "_1" if z == w - 1 or y == h - 1 else ("_2", "_3")[(z + y) % 2]
    pinta(F, cor)
def mandibula(n, F): pinta(F, lambda f, x, y, w, h: ("X" if 1 < x < w - 2 else "g") if f == "up" else ("y" if 0 < x < w - 1 else "w") if f == "down" else "_1" if f == "south" else "_2" if f == "north" else "_3" if y == 0 and frente(f, x, w) % 3 else "_2" if frente(f, x, w) % 3 else "_1")
def queixo(n, F): pinta(F, lambda f, x, y, w, h: ("g" if x in (0, w - 1) or y == 0 else "X") if f == "up" else ("z" if 0 < x < w - 1 and y % 4 != 3 else "w") if f == "down" else ("_3" if y else "_2") if f == "north" else ("_3" if (frente(f, x, w) // 2) % 2 == 0 else "_2") if y == 0 else ("_2" if (frente(f, x, w) // 2) % 2 == 0 else "_1"))
def lingua(n, F): pinta(F, lambda f, x, y, w, h: "t" if f != "up" or x == 1 and y > 1 else "T")
def dente(n, F):          # claro na ponta, escuro na raiz
    cima = n.startswith("dente_c"); pinta(F, lambda f, x, y, w, h: ("D_" if (f == "down") == cima else "e") if f in ("up", "down") else "D_" if (y == h - 1) == cima and (h == 1 or y in (0, h - 1)) else "d")
def palpebra(n, F): pinta(F, lambda *a: "B")
def chifre(n, F):
    """Escuro na raiz e nas quinas, com o fio claro no meio de cada face, como na imagem."""
    i = int(n[-1])
    def cor(f, x, y, w, h):
        if f in ("up", "down"): return "k2" if f == "up" else "k0"
        t = 1 - y / max(1, h - 1); v = (.6 + 2.9 * t if i == 0 else 3.4 if i == 1 else 3.0) + (.8 if 0 < x < w - 1 else -.4) - (.5 if (x + y * 2 + i) % 5 == 0 else 0); return "k%d" % max(0, min(5, round(v)))
    pinta(F, cor)
def espinho(n, F, claro=0): pinta(F, lambda f, x, y, w, h: "k4" if f == "up" else "k0" if f == "down" else "k%d" % max(0, min(4, round(4 - .75 * y + claro - (.4 if f == "south" else 0)))))
def espinho_ponta(n, F): pinta(F, lambda f, x, y, w, h: "k4" if f == "up" or y == 0 else "k3")
def farpa(n, F):
    """Deitada: a ponta é a que está mais longe do corpo."""
    pinta(F, lambda f, x, y, w, h: "k4" if f == "west" else "k0" if f == "east" else "k%d" % max(1, min(4, round(4 - .75 * (x if f in ("up", "down", "south") else w - 1 - x)))))


def ombro(n, F): s = semente(n); pinta(F, lambda f, x, y, w, h: "D" if f == "up" and x in (0, w - 1) else couro(x, y, 2.8 if f == "up" else .8 if f == "down" else 2.5 if y < h * .5 else 1.7, s))
def braco(n, F): s = semente(n); pinta(F, lambda f, x, y, w, h: couro(x, y, 2.8 if f == "up" else 1.2, s) if f in ("up", "down") else couro(x, y, 2.6 if y < h * .4 else 2.1 if y < h - 2 else 1.4, s))
def palma(n, F):
    """`north`: o dorso da mão, com os três tendões; `south`: a palma, clara e lisa."""
    pinta(F, lambda f, x, y, w, h: "D" if f == "up" else "B" if f == "down" else ("E" if y == 0 else "D" if y < 3 else "A" if x in (1, 3) else "D" if y < h - 1 else "C") if f == "north" else ("y" if 0 < x < w - 1 and 0 < y < h - 1 else "w") if f == "south" else "C" if y < h - 2 else "B")
def dedo(n, F): pinta(F, lambda f, x, y, w, h: "w" if f == "south" else "A" if f in ("up", "down") else "D" if y == 0 and f == "north" else "C" if y == 0 else "B")
def unha(n, F): pinta(F, lambda f, x, y, w, h: "U" if y == 0 and f not in ("up", "down") else "u")
def anca(n, F): s = semente(n); pinta(F, lambda f, x, y, w, h: ("D" if y in (0, h - 1) else couro(x, y, 2.8, s)) if f == "up" else couro(x, y, .9 if f == "down" else 2.1 if y < h - 1 else 1.4, s))
def pata(n, F):
    """Cada trecho: escuro nas juntas, claro no meio."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("up", "down"): return couro(x, y, 2.6 if f == "up" else 1, s)
        return couro(x, y, 1.3 if y >= h - 1 else 2.6 if y == 0 else 2.0 if f in ("west", "east") else 2.3, s)
    pinta(F, cor)
def pe(n, F): pinta(F, lambda f, x, y, w, h: ("s" if (x + y) % 3 else "r") if f == "up" else ("p" if x in (0, w - 1) or y in (0, h - 1) else "q") if f == "down" else "s" if y == 0 else "r")
def artelho(n, F): pinta(F, lambda f, x, y, w, h: "s" if f in ("north", "up") else "q" if f in ("down", "south") else "r")
REGRA = dict(tronco=tronco, cintura=cintura, peito=peito, abdomen=abdomen, pescoco=pescoco, papo=papo, cranio=cranio, olho=olho, bochecha=bochecha, focinho=focinho, nariz=nariz, ceu=ceu, mandibula=mandibula, queixo=queixo, lingua=lingua, dente=dente, palpebra=palpebra, chifre=chifre, espinho=espinho, espinho_ponta=espinho_ponta, farpa=farpa,
             ombro=ombro, braco=braco, palma=palma, dedo=dedo, unha=unha, anca=anca, pata=pata, pe=pe, artelho=artelho)


def espelha(m, saida):
    nome = {c["nome"]: i for i, c in enumerate(m.cubos)}
    for i, c in enumerate(m.cubos):
        if c["lado"] == 1: saida[i] = {f: saida[nome[c["nome"][:-2] + "_e"]][TROCA.get(f, f)][:, ::-1].copy() for f in FACES}
    return saida
def pintar(m):
    saida = []
    for c in m.cubos:
        if c["lado"] == 1: saida.append(None); continue
        F = {f: np.full((*tamanho(c["tex"], f)[::-1], 4), 255, np.uint8) for f in FACES}; REGRA[c["tipo"]](c["nome"][:-2] if c["lado"] else c["nome"], F); saida.append(F)
    return espelha(m, saida)


def brilho(m, T):
    """O que acende, preto no resto: só os olhos."""
    luz_ = dict(O=(190, 176, 24), o=(240, 236, 80)); acha = {tuple(CORES[k].astype(int)): v for k, v in luz_.items()}; out = []
    for c, F in zip(m.cubos, T):
        g = {}
        for f, t in F.items():
            q = np.zeros_like(t)
            if c["tipo"] == "olho":
                for y in range(t.shape[0]):
                    for x in range(t.shape[1]): q[y, x] = (*acha[tuple(int(a) for a in t[y, x, :3])], 255)
            g[f] = q
        out.append(g)
    return out
