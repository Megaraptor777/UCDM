"""
A pintura do Boongalong: couro carmim em placas de poucos tons, sempre no mesmo desenho (nenhum grão solto), a barriga rosada com uma faixa escura entre os dois, presas
de marfim, olhos magenta e a vela em brasa. A vela e as chamas da cauda são os mapas em VELAS, desenhados sobre o perfil da imagem: um ponto é transparente (os três
furos são furos mesmo) e as letras vão da nervura escura, a, até a brasa clara, h. `brilho` são as texturas do que acende. O lado direito é o espelho do esquerdo.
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
    """As quatro vistas da imagem; a de cima e a de baixo são um pouco menores."""
    q = lambda di, fr, alvo, cx, cy, e=U: (lambda: Camera(di, fr, alvo, cx, cy, 4000, e, 1152, 864))
    return dict(perfil=q((0, 0, 1), (1, 0, 0), (0, 0, 0), Z0, CHAO), frente=q((-1, 0, 0), (0, 0, 1), (0, 0, 0), 866, CHAO), cima=q((0, 0, 1), (0, -1, 0), (0, 0, 0), 275, 217, U * .88), baixo=q((0, 0, 1), (0, 1, 0), (0, 0, 0), 836, 217, U * .88))[v]()
def girada(guinada, altura, L, A, esc, alvo, D=130):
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
            if sombra: cor[:, :3] *= luz(face(cubos[i], f)[3])
            img[s] = np.clip(cor, 0, 255)
    return img


# couro: do mais escuro, A, ao mais claro, F; K quase preto; barriga v w y z; marfim m M n N; boca X fundo, g gengiva, t T língua; dente e unha u U; olho O
CORES = {k: np.array([int(v[i:i + 2], 16) for i in (0, 2, 4)], float) for k, v in dict(K="4a0820", A="8c1136", B="b31743", C="cc1e50", D="df2559", E="ee3164", F="fb4a78", v="cf5f7b", w="e07090", y="eb849d", z="f299af", m="b8a487", M="d2bf9f", n="e6d6b8", N="f6ead0",
        X="7d0f30", g="b51c49", t="c92a58", T="de416c", u="d08ba0", U="f0b3c4", O="ec16a0", o="ff5ce0", Q="ffffff", q="2a0216", a="8a1438", b="b01846", c="d42256", d="ea2c62", e="f43c62", f="f84c5e", G="fb5a5e", h="ff7d6a", k="680c28").items()}
def pinta(F, cor, faces=FACES):
    for f in faces:
        T = F[f]; h, w = T.shape[:2]
        for y in range(h):
            for x in range(w):
                k = cor(f, x, y, w, h)
                if k == ".": T[y, x] = 0
                elif k: T[y, x, :3] = CORES[k]
def frente(f, x, w): """De lado, a coluna contada a partir da frente dele."""; return x if f == "west" else w - 1 - x


# as placas: duas por duas, cada fila deslocada; os tons se repetem numa ordem fixa
ORDEM = (0, 1, 0, -1, 0, 1, 1, 0, -1, 0, 2, -1, 0, 1, 0, -2, 1)
for i in range(11): a_, b_ = CORES["ABCDEF"[i // 2]], CORES["ABCDEF"[min(5, i // 2 + 1)]]; CORES["c%d" % i] = (a_ + b_) / 2 if i % 2 else a_
for i in range(7): a_, b_ = CORES["vwyz"[i // 2]], CORES["vwyz"[min(3, i // 2 + 1)]]; CORES["r%d" % i] = (a_ + b_) / 2 if i % 2 else a_
def placa(x, y, semente): fila = (y + semente) // 2; return ORDEM[((x + fila + semente * 3) // 2 * 5 + fila * 7 + semente) % 17]
def couro(x, y, tom=3.0, semente=0): """`tom`: 0 o mais escuro, 5 o mais claro. Placas grandes e, por cima, uma trama fixa de meio tom."""; return "c%d" % max(0, min(10, round(2 * tom) + placa(x, y, semente) + (1, 0, 0, -1, 0, 1, 0, 0, -1)[(x * 2 + y * 5 + semente) % 9]))
def rosa(x, y, tom=2.0, semente=0): return "r%d" % max(0, min(6, round(2 * tom) + placa(x, y, semente)))
def semente(n): return sum(map(ord, n)) % 13
def mapa(linhas): return [l.split() for l in linhas.strip().split("\n")]


def pele(n, F, faixa=1, ventre=3, claro=3.2, beira=True):
    """O tronco, o pescoço e a cauda: mais claro no meio do flanco, uma faixa escura e a barriga rosada (`faixa` e `ventre` fileiras), com as quinas da frente vivas."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f == "up": return couro(x, y, claro + (.9 if beira and x in (0, w - 1) else 0) - (.6 if beira and abs(x - (w - 1) / 2) < 1 else 0), s)
        if f == "down": return rosa(x, y, 2.0, s)
        q = x if f in ("north", "south") else frente(f, x, w); v = h - 1 - y; quina = f == "north" and x in (0, w - 1) or f in ("west", "east") and q == 0
        if v < ventre: return rosa(q, y, 1.9 if v else 1.4, s)
        if v < ventre + faixa: return ("A", "A", "c1", "A", "B", "A", "c1")[(q + s) % 7]
        if v == ventre + faixa and (q * 3 + s) % 5 == 0: return "c1"
        if f == "south": return couro(q, y, 2.0, s)
        u = y / max(1, h - ventre - faixa - 1); return couro(q, y, (3.1 if u < .2 else 3.7 if u < .6 else 3.0 if u < .85 else 2.4) + (.8 if quina else 0) - (.5 if q == w - 1 and f != "north" else 0), s)
    pinta(F, cor)
def tronco(n, F): pele(n, F, 2 if n == "torax" else 1, 4 if n == "torax" else 3)
def garupa(n, F): pele(n, F, 1, 2)
def pescoco(n, F): pele(n, F, 1, 3, 3.0, False)
def rabo(n, F):
    pele(n, F, 1, 2 if n in ("rabo1", "rabo2") else 1, 3.4, False)
    if n == "rabo4": pinta(F, lambda f, x, y, w, h: None if (z := (y if f == "up" else h - 1 - y if f == "down" else frente(f, x, w) if f in ("west", "east") else 9)) < 6 else ("D" if y == 0 else "B") if f in ("west", "east") else "C" if f == "up" else "B")
def nuca(n, F): pinta(F, lambda f, x, y, w, h: "D" if f == "up" else "v" if y > h - 3 else "B")


# o lado da cabeça, com o olho em meio quadradinho: 12 de fundura por 10 de altura, a frente à esquerda
CRANIO = mapa("""
D D C C C C D D C C D D
D D C C C C D D C C D D
C C D D k k C C C C C C
C C D D k k C C A A C C
q q Q Q O O A A D D C C
q q o o O O A A D D C C
A A A A A A C C C C D D
A A A A A A C C C C D D
C C D D D C C C B B C C
C C D D D C C C B B C C""")
FOCINHO = mapa("""
D D C C C D
A K D C C C
C C D C C B
D C C C B C
B B C B B B""")
def cranio(n, F):
    def cor(f, x, y, w, h):
        if f in ("west", "east"): return CRANIO[y][frente(f, x, w)]
        x, y = x // 2, y // 2
        return couro(x, y, 3.5, 2) if f == "up" else "D" if f == "north" and y < 1 else "C" if f == "north" else "B" if f == "south" else "X"
    pinta(F, cor)
def focinho(n, F):
    """Cada narina é uma só, dobrada na quina: a mancha da frente e a do lado."""
    def cor(f, x, y, w, h):
        if f == "down": return "g" if x in (0, w - 1) or y == h - 1 else "X" if y % 2 else "g"
        if f == "north": return ("A" if x in (0, w - 1) else "C") if y == 1 else "K" if y == 2 and x in (1, w - 2) else ("D C D D C D".split()[x], "", "C", "C" if x in (1, w - 2) else "D", "B")[y]
        if f == "up": return couro(x, y, 3.5, 7)
        if f == "south": return "B"
        return FOCINHO[y][frente(f, x, w)]
    pinta(F, cor)
def bochecha(n, F): pinta(F, lambda f, x, y, w, h: "X" if f in ("north", "down") else "B")
def queixada(n, F): pinta(F, lambda f, x, y, w, h: ("z" if x in (0, w - 1) else "X") if f == "up" else rosa(x, y, 1.6, 4) if f == "down" else rosa(frente(f, x, w), y, 1.7, 8) if f in ("west", "east") else "w")
def queixo(n, F): pinta(F, lambda f, x, y, w, h: ("g" if x in (0, w - 1) or y == 0 else "X") if f == "up" else rosa(x, y, 1.6, 1) if f == "down" else ("w" if (x + (f == "west")) % 2 else "v" if f != "north" else "C") if y == 0 else "v" if f == "south" else rosa(x if f == "north" else frente(f, x, w), y, 1.5, 3))
def lingua(n, F): pinta(F, lambda f, x, y, w, h: "t" if f == "up" and x == 1 else "g")
def dente(n, F): pinta(F, lambda f, x, y, w, h: "U" if f in ("north", "west", "east") else "u")
def palpebra(n, F): pinta(F, lambda f, x, y, w, h: "C" if y == 0 else "B")
def presa(n, F):
    """Marfim liso: a ponta clara e a base mais escura, em faixas."""
    def cor(f, x, y, w, h):
        if n == "presa1": return "n" if f in ("up", "east") else "M"
        if f == "up": return "N"
        if f == "down": return "m"
        k = 0 if y < 2 else 1 if y < h - 3 else 2; return "NnM"[k] if f in ("south", "east") else ("n", "n" if (y + x) % 3 else "M", "M")[k]
    pinta(F, cor)
def perna(n, F):
    """Uma quina viva na frente, placas de lado e a dobra escura."""
    s = semente(n)
    def cor(f, x, y, w, h):
        if f in ("up", "down"): return couro(x, y, 3.4 if f == "up" else 1.4, s)
        if f == "north": return couro(x, y, (4.6 if x in (1, 2) else 3.6) - (.7 if y > h - 3 else 0), s)
        if f == "south": return couro(x, y, 2.0, s)
        q = frente(f, x, w); return couro(q, y, (4.2 if q == 0 else 3.6 if y < h * .35 else 3.0 if y < h * .75 else 2.4) - (.5 if q == w - 1 else 0), s)
    pinta(F, cor)
def pe(n, F): pinta(F, lambda f, x, y, w, h: couro(x, y, 3.0, 3) if f == "up" else ("D" if 0 < x < w - 1 and 0 < y < h - 1 else "C") if f == "down" else "C" if y == 0 else "B" if (x + y) % 3 else "C")
def dedo(n, F): pinta(F, lambda f, x, y, w, h: ("D" if y else "E") if f == "up" else "C" if f == "down" or y == 0 else "B")
def unha(n, F): pinta(F, lambda f, x, y, w, h: "U" if f == "up" or y == 0 and f != "down" else "u")


VELAS = {l.split()[0]: l.split()[1:] for l in """
vela1 ....e.... ....hd.d. ....feGd. ....cede. ....ceff. ..c.beG.. ..eeceG.. .dfebdf.. cGfebcf.. cGhGbcf.. dbhGbah.. eeGhaah..
vela2 .....e... .....G... .....G... ....Gh... ....dc... ...edd.d. ..bdcdde. ..cdbeGe. .cedbeG.. .dedbf... .debcG.h. .debcG.h. .Gfccfh.. ..Gcbff.. ..edbdf.. ..fdbeG.. ..fdbdh.. ..Gdbch.. ..hGbdh.. ..hGbbG..
vela3 ......e.. ......f.. .....G... ....GfG.. ....ddc.. ....dcd.. ...ddbdc. ...ddbed. ..deccde. .cdeccef. .eeebceG. .feebceG. .Gfebcf.. .h.fbdG.. ..hfbdG.. ..hfbdG.. ..Gdbdfh. ..fcbdef. ..edbcff. ..Gcbdfe. ..GbbdGG. ..hbbehh. ..hcaGhG. ..hcafhh.
vela4 ......f.. .....Ge.. ....efe.. ....Gd... c.cdGd... .ccfdc... .eefbdc.. .GGfddec. .GhGeded. .hGGdcfe. ...ebdhf. ...dbd... ..hdbc... ..GebdG.. .Gfcbef.. .fecbef.. .feebee.. .fGebef.. ..hfadf.. ..hGbcG.. ..hGach..
vela5 ......e.. .c...fe.. .ec.Ge... .eddfd... .fefcd... .hfebd... ...ebdd.. ...ebef.. ..GebGe.. ..febee.. ..fedeG.. ..eGbde.. ..GebeG.. ..Gebdf.. ..GfadG.. ..hGach..
vela6 ...b...f... ...d...G... ...fd.G.... ...eeGe.... ...Ghed.... ...efbdc.d. ...GeceeGec ...Gfcehfc. ...GdbfGcc. ...heahGcdd
chama1 ....f ...fe ..dh. .Ghd.
chama2 ..G .hd
chama3 .f.. Gec.
chama4 ......d. .....d.. ...f.f.. ..GdGf.. .fchhd..
chama5 .....e.... ....Ge..d. ..cdGf.f.. .dfhhG.Gfd cfhGdcGhfd ehhGccfhGd
""".strip().split("\n")}
def folha(n, F):
    """Só os dois lados existem; as beiradas não, para a folha ficar fina. O que está abaixo do pé fica dentro do corpo."""
    M = VELAS[n]; h, w = F["west"].shape[:2]; assert len(M) <= h and all(len(l) == w for l in M), (n, w, [len(l) for l in M])
    pinta(F, lambda f, x, y, w, h: "." if f not in ("west", "east") else "a" if y >= len(M) else M[y][frente(f, x, w)])
REGRA = {k: globals()[k] for k in "tronco garupa pescoco nuca rabo cranio focinho bochecha queixada queixo lingua dente palpebra presa perna pe dedo unha folha".split()}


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


ANDARES = 4          # em quantas partes a vela se acende, da base às pontas
def brilho(m, T, qual):
    """O que acende, preto no resto: "olho", sempre; "boca", a garganta antes do jato; e 0 a 3, os andares da vela, do pé às pontas (a força é o jogo que dá: ver BoongalongRenderer)."""
    olho = dict(O=(236, 22, 160), o=(255, 92, 224), Q=(255, 255, 255)); boca = dict(T=(255, 170, 60), t=(255, 130, 34), g=(170, 60, 16), X=(214, 84, 20)); vela = dict(a=(60, 6, 4), b=(84, 10, 4), c=(120, 24, 8), d=(150, 40, 10), e=(190, 62, 14), f=(224, 90, 20), G=(248, 124, 30), h=(255, 176, 64)); out = []
    for c, F in zip(m.cubos, T):
        g = {}; fo = c["tipo"] == "folha"; regra = olho if qual == "olho" and c["tipo"] == "cranio" else boca if qual == "boca" and c["tipo"] in ("lingua", "queixo", "queixada", "focinho", "bochecha") else vela if isinstance(qual, int) and fo else {}
        for f, t in F.items():
            acha = {tuple(CORES[k].astype(int)): v for k, v in regra.items()} if qual != "boca" or c["tipo"] == "lingua" or f == ("down" if c["tipo"] in ("focinho", "bochecha") else "up") else {}; q = np.zeros_like(t); h = t.shape[0]; pe = m.FOLHAS[c["nome"]][3] if fo else 1; alto = 24.0 if c["nome"].startswith("vela") else 9.0
            for y in range(h):
                if fo and min(ANDARES - 1, int(max(0, pe - 1 - y) / alto * ANDARES)) != qual: continue
                for x in range(t.shape[1]):
                    v = acha.get(tuple(int(a) for a in t[y, x, :3])) if t[y, x, 3] else None
                    if v: q[y, x] = (*v, 255)
            g[f] = q
        out.append(g)
    return out
