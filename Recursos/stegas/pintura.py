"""
A pintura do Stegas: couro verde em manchas largas de poucos tons, sempre no mesmo desenho (nenhum grão solto), a barriga oliva com uma fila escura em cima dela, o
focinho escuro na ponta, e as placas e os espetos vermelhos, claros na quina e escuros na raiz. `vivas` é a outra textura: só as placas e os espetos, acesos, para
quando ele avisa que vai atacar. O lado direito é o espelho do esquerdo.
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
    return dict(perfil=lambda: Camera((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO, 4000, U, 1344, 756), frente=lambda: Camera((-1, 0, 0), (0, 0, 1), (0, 0, 0), 335.5, CHAO, 4000, U, 1344, 756),
                cima=lambda: Camera((0, 0, 1), (0, -1, 0), (0, 0, 0), Z0 - 672, 564.5, 4000, U, 1344, 756), baixo=lambda: Camera((0, 0, 1), (0, 1, 0), (0, 0, 0), Z0, 564.5, 4000, U, 1344, 756))[v]()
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


CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(A="3f5f24", B="4a6f2b", C="567f32", D="618d38", E="6e9d40", F="7fb04c", m="566a2f", v="5f6d38", w="707e43", x="7e8b4c", y="8b9857", z="98a563",
        n="263719", N="33481f", p="3c5524", r0="430f0d", r1="5c1613", r2="751c19", r3="8c2420", r4="a52d29", r5="c03a35", r6="d44d46", u="242124", u1="363136", u2="4a444a", O="0c0b0c", o="e4e6e2", X="4a1f1e", g="7d3f3c", t="b0605c", T="c4736d").items()}
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k: T[y, x, :3] = CORES[k]
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x


# as manchas: duas por duas, cada fila deslocada; os tons se repetem numa ordem fixa
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 2, -1, 0, 1, 0, -2, 1)
def tons(nome, base):
    n = len(base) * 2 - 1
    for i in range(n): a, b = CORES[base[i // 2]], CORES[base[min(len(base) - 1, i // 2 + 1)]]; CORES[f"{nome}{i}"] = (a + b) / 2 if i % 2 else a
    return n - 1
VERDE, OLIVA, RUBRO = tons("c", "ABCDEF"), tons("b", "vwxyz"), tons("k", ["r0", "r1", "r2", "r3", "r4", "r5", "r6"])
def mancha(x, y, semente): fila = (y + semente) // 2; return ORDEM[((x + fila + semente * 3) // 2 * 5 + fila * 7 + semente) % 17]
def couro(x, y, tom=2.5, semente=0): """`tom`: 0 o mais escuro, 5 o mais claro."""; return "c%d" % max(0, min(VERDE, round(2 * tom) + mancha(x, y, semente)))
def oliva(x, y, tom=2.0, semente=0): v = mancha(x, y, semente); return "b%d" % max(0, min(OLIVA, round(2 * tom) + (v > 0) - (v < 0)))
def semente(n): return sum(map(ord, n)) % 13


# quantas filas de baixo são da barriga, em cada peça
BARRIGA = dict(tronco=5, peito=3, pescoco1=2, pescoco2=2, cauda0=2, cauda1=2, cauda2=2, cauda3=1)
def corpo(n, F):
    s = semente(n); b = BARRIGA.get(n, 0)
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 3.3 if 0 < x < w - 1 else 3.8, s)
        if f == "down": return oliva(x, y, 2.4 if 0 < x < w - 1 else 1.6, s)
        z = frente(f, x, w) if f in ("west", "east") else x; de = h - 1 - y
        if de < b: return oliva(z, y, 1.9 if de >= b / 2 else 1.5, s)
        if b and de == b: return "m"
        return couro(z, y, 3.2 if y == 0 else 2.7 if de > h * .45 else 2.2, s)
    pinta(F, cor)
def ventre(n, F): pinta(F, lambda f, x, y, w, h: oliva(x, y, 2.4 if 0 < x < w - 1 else 1.6, 4) if f == "down" else oliva(x, y, 1.3, 4))


def cranio(n, F):
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 3.3 if 0 < x < w - 1 else 3.8, 2)
        if f == "down": return oliva(x, y, 2.4 if 0 < x < w - 1 else 1.7, 2)
        if f == "north": return "E" if y == 0 else couro(x, y, 2.4, 4)
        if f == "south": return couro(x, y, 1.6, 2)
        z = frente(f, x, w); de = h - 1 - y          # a barriga sobe um degrau atrás do olho
        if de < (3 if z >= 4 else 2): return oliva(z, y, 2.1 if de else 1.6, 2)
        if z in (1, 2, 3, 4) and y in (1, 3) or y == 2 and z in (1, 4): return "B"          # em volta do olho
        return couro(z, y, 3.1 if y == 0 else 2.6, 5)
    pinta(F, cor)
def olho(n, F): pinta(F, lambda f, x, y, w, h: "O" if f in ("north", "up", "down") or f in ("west", "east") and frente(f, x, w) == 0 else "o")
def palpebra(n, F): pinta(F, lambda f, x, y, w, h: "C")
def focinho(n, F):
    def cor(f, x, y, w, h):
        if f == "down": return "n" if x in (0, w - 1) or y == h - 1 else "g" if x in (1, w - 2) else "X"
        if f == "south": return "B"
        if f == "up": return couro(x, y, 3.2 if 0 < x < w - 1 else 3.7, 7)
        if f == "north": return "D" if y == 0 else ("N" if x in (0, w - 1) else "C") if y == 1 else "n" if y == 3 or x in (0, w - 1) else "N"
        z = frente(f, x, w)
        if (z, y) == (1, 1): return "n"          # a narina
        if y == 3: return "n" if z < 3 else "N" if z == 3 else "x"
        return "p" if y == 2 and z < 2 else "E" if y == 0 else couro(z, y, 2.6, 7)
    pinta(F, cor)
def mandibula(n, F):
    def cor(f, x, y, w, h):
        if f == "up": return "g" if x in (0, w - 1) or y == 0 else "X"
        if f == "down": return "n" if y == 0 else "N" if y == 1 else oliva(x, y, 2.3, 1)
        if f == "north": return "n"
        if f == "south": return "w"
        z = frente(f, x, w); return "n" if z == 0 else "N" if z == 1 and y == 0 else "x" if y else "w"
    pinta(F, cor)
def lingua(n, F): pinta(F, lambda f, x, y, w, h: "T" if f == "up" and y > 0 else "t")


def placa(n, F):
    """Escura na raiz e clara no alto, com uma nervura funda no meio, mais alta nas placas grandes; as quinas pegam luz."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("up", "north", "south", "down"): return ("r5" if (x + y + s) % 3 else "r4") if f in ("up", "north") else "r2" if f == "south" else "r1"
        z = frente(f, x, w); t = (z + (h - 1 - y)) / (w + h - 2) if w + h > 2 else 1; a = PONTA[n]; t = ((h - 1 - y) / max(1, h - 1) + (z if a else w - 1 - z) / max(1, w - 1)) / 2          # 0 na raiz (o canto de baixo), 1 na ponta
        v = 2.1 + 3.1 * t + .7 * (mancha(z, y, s) > 0) - .8 * (mancha(z, y, s) < 0) + (1.0 if y == 0 or z == (0 if not a else w - 1) else 0)
        d = z - (h - 1 - y) * (w - 1) / max(1, h - 1) if a else z - y * (w - 1) / max(1, h - 1)          # ao longo da diagonal que sobe da raiz
        if abs(d) < .6 and .12 < t < .62 and w > 4: v -= 1.4
        return "k%d" % max(1, min(RUBRO, round(v)))
    pinta(F, cor)
def espeto(n, F): pinta(F, lambda f, x, y, w, h: "r5" if f == "up" else "r1" if f == "down" else "k%d" % max(2, min(9, round(3 + 5 * (1 - y / max(1, h - 1)) + (x == 0)))))
def ponta(n, F): pinta(F, lambda f, x, y, w, h: "r6" if f == "up" or y == 0 else "r5" if y < 3 else "r4")


def pata(n, F):
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, 3.6, s)
        if f == "down": return "w"
        if f == "north": return "E" if x in (0, w - 1) and y < h - 1 else couro(x, y, 3.2 if y < h * .5 else 2.7, s)
        return couro(frente(f, x, w) if f != "south" else x, y, 3.2 if y == 0 else 2.8 if y < h * .6 else 2.4, s)
    pinta(F, cor)
def pe(n, F):
    """Entre as garras aparece a pele oliva dos dedos; a sola é lisa."""
    def cor(f, x, y, w, h):
        if f == "down": return ("w" if x % 2 else "x") if y == 0 else "x" if 0 < x < w - 1 and y < h - 1 else "w"
        if f == "up": return couro(x, y, 3.2, 3)
        if f == "north": return "D" if y == 0 else "x" if x % 2 else "m"
        if f == "south": return couro(x, y, 2.4, 3)
        z = frente(f, x, w); return ("x" if y == 1 else "w") if z == 0 and y else couro(z, y, 2.8 if y == 0 else 2.3, 3)
    pinta(F, cor)
def garra(n, F): pinta(F, lambda f, x, y, w, h: "u2" if f == "up" else "u" if f in ("down", "south") or y else "u1")
REGRA = dict(corpo=corpo, ventre=ventre, cranio=cranio, olho=olho, palpebra=palpebra, focinho=focinho, mandibula=mandibula, lingua=lingua, placa=placa, espeto=espeto, ponta=ponta, pata=pata, pe=pe, garra=garra)
PONTA = {f"placa{i}": g < 0 for i, g in {1: 45, 2: -29, 3: 33, 4: 33, 5: -28, 6: -28, 7: 46, 8: 33}.items()}          # se a ponta de cima é o canto de trás (as que se inclinam para a frente) ou o da frente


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
def vivas(m, T):
    """Só as placas e os espetos, acesos: vermelho vivo, quase laranja na ponta; o resto é transparente."""
    out = []
    for c, F in zip(m.cubos, T):
        g = {}
        for f, t in F.items():
            q = np.zeros_like(t)
            if c["tipo"] in ("placa", "espeto", "ponta"): v = np.clip((t[..., 0].astype(float) - 67) / 145, 0, 1)[..., None]; q[..., :3] = (np.array((120, 6, 4.)) * (1 - v) + np.array((255, 84, 40.)) * v).round(); q[..., 3] = 255
            g[f] = q
        out.append(g)
    return out
