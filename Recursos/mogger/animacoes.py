"""
As animações do Mogger. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

`hover`, `fly` e `glide` são o voo parado, para a frente e planando; `sleep`, o sono no chão da toca. `snow_r`, `snow_l`, `ice` e `flinch` entram por cima do
voo. Os tempos são os do MoggerEntity (20 ticks = 1 s): a bola sai da mão no tick 8, o bloco de gelo fica pronto no 20 e voa no 25. `death` é o corpo
congelando (ele cai assim) e `shatter`, os cacos.
"""
import math
import numpy as np
from modelo import Modelo, euler, rot
LADOS = (("_e", -1), ("_d", 1)); SOMADAS = ("snow_r", "snow_l", "ice", "flinch"); CAUDA = ("cauda1", "cauda2", "cauda3", "cauda4")


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def K(t, *ks):
    """Curva macia pelos pares (tempo, valor) (Catmull-Rom); valor pode ser um vetor."""
    if t <= ks[0][0]: return np.asarray(ks[0][1], float) * 1.0
    if t >= ks[-1][0]: return np.asarray(ks[-1][1], float) * 1.0
    v = [np.asarray(k[1], float) for k in ks]; i = max(k for k in range(len(ks)) if ks[k][0] <= t); d = ks[i + 1][0] - ks[i][0]; u = (t - ks[i][0]) / d
    m = lambda k: 0 * v[0] if k in (0, len(ks) - 1) else (v[k + 1] - v[k - 1]) / (ks[k + 1][0] - ks[k - 1][0])
    return v[i] * (2 * u ** 3 - 3 * u * u + 1) + m(i) * d * (u ** 3 - 2 * u * u + u) + v[i + 1] * (3 * u * u - 2 * u ** 3) + m(i + 1) * d * (u ** 3 - u * u)
def L(t, *ks):
    """Trechos com partida e chegada macias."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def onda(f, atraso=0.0): return math.sin(2 * math.pi * (f - atraso))
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) ** 2 if a < t < b else 0.0
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def alinha(a, b):
    """O menor giro que leva a direção a até b."""
    a, b = uni(a), uni(b); v = np.cross(a, b); c = a @ b
    if c < -.9999: return rot(180, 0, 0)
    X = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]]); return np.eye(3) + X + X @ X / (1 + c)


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(o, [0.0] * 6)
        for i, k in enumerate((x, y, z, px, py, pz)): v[i] += float(k)
        return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("tronco", x, y, z, px, py, pz)
    def cabeca(self, x=0, y=0, z=0): return self.soma("cabeca", x, y, z)
    def pisca(self, a): [self.soma("palpebra" + l, pz=-.42 * suave(a)) for l, _ in LADOS]; return self
    def orelhas(self, tras=0, fora=0, dif=0):
        """tras+ deita as orelhas para trás; `dif` mexe uma contra a outra."""
        for l, s in LADOS: self.soma("orelha" + l, tras + dif * s, 0, -s * fora)
        return self
    def braco(self, s, d, peso=1.0):
        """Aponta o braço do lado s para d (para fora, para cima, para trás), no espaço do tronco."""
        r = np.array([s * .7071, -.7071, 0]); d = uni(np.array(d, float) * (s, 1, 1)); v = euler(alinha(r, uni(r * (1 - peso) + d * peso))); return self.soma("braco" + ("_d" if s > 0 else "_e"), *v)
    def asa(self, s, sobe=0, frente=0, dobra=0, recolhe=0, torce=0):
        """sobe+ levanta a asa toda; frente+ traz para a frente; dobra+ levanta a ponta contra o resto; recolhe+ fecha a mão para trás."""
        l = "_d" if s > 0 else "_e"; self.soma("asa" + l, torce, s * frente, s * sobe); self.soma("umero" + l, 0, 0, s * dobra * .22); return self.soma("mao" + l, 0, -s * recolhe, s * dobra * .78)
    def bate(self, f, A=36, B=30, centro=0, frente=0, recolhe=0):
        """Uma batida por volta de f: desce esticada, com a ponta atrasada para cima, e sobe dobrada no meio."""
        for _, s in LADOS: v = onda(f); sobe = max(0.0, -v); self.asa(s, centro + A * math.cos(2 * math.pi * f), frente + 9 * v - 9 * max(0.0, math.cos(2 * math.pi * f)), B * (.62 * onda(f, .04) - .55 * sobe ** 1.3), recolhe + 20 * sobe ** 1.4, 7 * v)
        return self
    def cauda(self, x=0, z=0, y=0, fase=None, lado=0, tras=0, atraso=.13):
        """x- leva a ponta para trás, z+ para a direita dele; com `fase`, uma onda desce do corpo para a ponta."""
        for i, (o, k) in enumerate(zip(CAUDA, (.55, .9, 1.2, 1.35))): self.soma(o, x * k / 4, y * k / 4, z * k / 4); fase is None or self.soma(o, tras * k / 4 * onda(fase, atraso * i + .2), 0, lado * k / 4 * onda(fase, atraso * (i + 1)))
        return self


class Bicho:
    def __init__(self, m):
        self.m = m; f = lambda fn, s: (lambda t: fn(t, s))
        self.LISTA = dict(hover=(self.hover, 1.6, "loop"), fly=(self.fly, 1.2, "loop"), glide=(self.glide, 2.4, "loop"), sleep=(self.sleep, 4.0, "loop"), snow_r=(f(self.snow, 1), .9, "once"), snow_l=(f(self.snow, -1), .9, "once"), ice=(self.ice, 1.9, "once"), flinch=(self.flinch, .45, "once"), death=(self.death, .5, "hold"), shatter=(self.shatter, .6, "hold"))
    def pose(self, n, t): return self.LISTA[n][0](t)
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o voo parado, que só empresta os braços quando elas não os usam."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.hover(t % 1.6); q = self.pose(n, t); dur = self.LISTA[n][1]; w = suave(min(1, t / .15, (dur - t) / .2))
        for o in ("braco_e", "braco_d"): p[o] = [v * (1 - w) for v in p.get(o, [0] * 6)]
        for o, v in q.items(): p.soma(o, *v)
        return p

    def hover(self, t):
        """Paira no lugar: quatro batidas por volta, o corpo sobe quando a asa desce, a cauda ondula solta embaixo."""
        p = Pose(self); f = t / 1.6; g = 4 * f; p.corpo(-2 + 1.6 * onda(g, .3), 0, 2.2 * onda(f), .75 * onda(g, .02) + .5 * onda(f, .2)); p.bate(g, 34, centro=-6); p.cabeca(1.5 - 1.6 * onda(g, .4), 0, -2.6 * onda(f, .1)); p.orelhas(3 * onda(g, .45), 2 * onda(g, .5), 3 * onda(f)); p.pisca(morro(t, .9, 1.08))
        for _, s in LADOS: p.braco(s, (.74 + .05 * onda(g, .3), -.68 + .08 * onda(g, .35), -.12 + .14 * onda(f, .1 if s > 0 else .6)))
        return p.cauda(-6, 0, 0, f, 34, 10)
    def fly(self, t):
        """Voa para a frente: deitado sobre o peito, batidas largas e rápidas, braços e cauda arrastados para trás."""
        p = Pose(self); f = t / 1.2; g = 4 * f; p.corpo(-34 + 2.5 * onda(g, .3), 0, 1.6 * onda(f), .95 * onda(g, .02)); p.bate(g, 38, 34, -6, -4); p.cabeca(27 - 2.5 * onda(g, .4), 0, -1.6 * onda(f, .1)); p.orelhas(16 + 4 * onda(g, .45), -3 + 2 * onda(g, .5))
        for _, s in LADOS: p.braco(s, (.52, -.70 + .05 * onda(g, .35), .48 + .06 * onda(g, .4)))
        return p.cauda(-34, 0, 0, 2 * f, 20, 14, .12)
    def glide(self, t):
        """Plana na descida: asas abertas e quase paradas, corrigindo o rumo com o corpo."""
        p = Pose(self); f = t / 2.4; p.corpo(-20 + 1.5 * onda(f), 0, 4 * onda(f), .3 * onda(2 * f)); p.cabeca(15 - 1.5 * onda(f), 0, -4 * onda(f, .08)); p.orelhas(20 + 2 * onda(3 * f), -2)
        for _, s in LADOS: p.asa(s, 17 + 4 * onda(f, .5 if s > 0 else 0) + 1.2 * onda(6 * f), 6, 9 + 3 * onda(6 * f, .2), -6); p.braco(s, (.78, -.55, .3))
        return p.cauda(-30, 0, 0, f, 26, 8, .12)
    def sleep(self, t):
        """Dorme sentado na cauda enrolada, com as asas fechadas em volta do corpo e o queixo no peito; respira devagar."""
        p = Pose(self); f = t / 4; r = onda(f); p.corpo(-9 + .8 * r, 0, 4, -6.1 + .22 * r, 0); p.cabeca(-13 + 2.2 * onda(f, .1), 6, 9); p.pisca(1); p.orelhas(22 + 2 * onda(f, .2), 6)
        for _, s in LADOS: p.asa(s, -30 + 1.6 * r, 40, -44, -62); p.braco(s, (.20, -.62 + .02 * r, -.76))
        for o, v in (("cauda1", (64, 0, 22)), ("cauda2", (30, 0, 42)), ("cauda3", (6, 0, 50)), ("cauda4", (4, 0, 44))): p.soma(o, *v)
        return p

    def snow(self, t, s):
        """Puxa o braço para trás com o corpo todo, chicoteia por cima do ombro e solta a bola em .40 s, com o braço passando esticado para a frente."""
        p = Pose(self); a = K(t, (0, 0), (.13, .5), (.28, 1), (.40, -.75), (.50, -1), (.66, -.55), (.9, 0)); arma = max(0, a); vai = max(0, -a)
        p.corpo(9 * arma - 17 * vai, (-30 * arma + 27 * vai) * s, -5 * s * a, -.5 * arma + .3 * vai, .8 * arma - 1.7 * vai); p.cabeca(-4 * arma + 10 * vai, (21 * arma - 18 * vai) * s, 4 * s * a); p.orelhas(-10 * arma + 18 * vai); p.cauda(-12 * arma + 26 * vai, 14 * s * a)
        d = K(t, (0, (.7, -.7, 0)), (.12, (.80, -.25, .45)), (.27, (.62, .50, .72)), (.34, (.45, .86, .10)), (.40, (.16, .50, -.86)), (.48, (-.18, -.22, -.95)), (.60, (-.12, -.78, -.55)), (.9, (.7, -.7, 0))); p.braco(s, d)
        d = K(t, (0, (.7, -.7, 0)), (.15, (.50, -.20, -.70)), (.28, (.30, .12, -.95)), (.42, (.75, -.45, .25)), (.56, (.70, -.50, .45)), (.9, (.7, -.7, 0))); p.braco(-s, d); return p
    def ice(self, t):
        """Abaixa, varre os braços para fora e para cima juntando o gelo sobre a cabeça (pronto em 1.0), aguenta o peso, recua e arremessa com os dois braços em 1.25."""
        p = Pose(self); ag = L(t, (0, 0), (.22, 1), (.6, 0)); ergue = L(t, (.2, 0), (.75, 1)); peso = L(t, (.5, 0), (1.0, 1)) * (1 - L(t, (1.16, 0), (1.25, 1))); a = K(t, (.98, 0), (1.12, 1), (1.25, -.8), (1.36, -1), (1.55, -.5), (1.9, 0)); arma, vai = max(0, a), max(0, -a); treme = math.sin(t * 55) * peso
        p.corpo(-9 * ag + 5 * peso + 13 * arma - 33 * vai, .7 * treme, .8 * treme, -1.6 * ag - 1.3 * peso - .5 * arma + 1.0 * vai, .9 * arma - 2.6 * vai); p.cabeca(-6 * ag + 15 * ergue * (1 - L(t, (1.12, 0), (1.25, 1))) + 13 * vai, 0, .6 * treme); p.orelhas(46 * L(t, (.2, 0), (.5, 1)) * (1 - L(t, (1.25, 0), (1.5, 1))), 6 * ergue * (1 - vai)); p.cauda(20 * ag - 10 * peso - 24 * arma + 44 * vai, 1.5 * treme)
        for _, s in LADOS: p.braco(s, K(t, (0, (.7, -.7, 0)), (.2, (.80, -.55, -.35)), (.42, (.95, .10, -.25)), (.7, (.80, .58, -.14)), (1.0, (.72, .72 + .012 * treme, -.06)), (1.12, (.70, .66, .34)), (1.25, (.42, .42, -.80)), (1.36, (.16, -.30, -.95)), (1.52, (.32, -.80, -.45)), (1.9, (.7, -.7, 0))))
        p.soma("bloco", 0, 0, 0, 0, K(t, (.2, -5), (.6, -1.5), (1.0, 0), (1.12, .4), (1.25, -4.5)) + .1 * treme, K(t, (1.0, 0), (1.12, 5.5), (1.25, -11))); return p
    def flinch(self, t):
        p = Pose(self); a = K(t, (0, 0), (.1, 1), (.24, .35), (.45, 0)); p.corpo(15 * a, -7 * a, 7 * a, .6 * a, 1.4 * a); p.cabeca(9 * a, 9 * a, -9 * a); p.orelhas(-24 * a, 10 * a, 6 * a); p.pisca(1.5 * a); p.cauda(34 * a, 14 * a)
        for _, s in LADOS: p.asa(s, 22 * a, -6 * a, 14 * a); p.braco(s, (.80, -.25, -.45), a)
        return p

    def death(self, t):
        """O corpo endurece de susto: braços e asas abertos, cabeça para trás; daí não se mexe mais."""
        p = self.hover(0); a = K(t, (0, 0), (.16, 1.12), (.28, .96), (.5, 1)); k = 1 - suave(t / .16)
        for o in list(p): p[o] = [v * k for v in p[o]]
        p.corpo(9 * a, 0, -4 * a); p.cabeca(11 * a, -8 * a, 9 * a); p.orelhas(-14 * a, 8 * a); p.cauda(30 * a, -36 * a)
        for _, s in LADOS: p.asa(s, 13 * a + 3 * s * a, -4 * a, -10 * a, 10 * a); p.braco(s, (.93, .08 + .22 * s, -.36), a)
        return p
    def shatter(self, t):
        """Cada pedaço voa para longe do centro, girando, e cai."""
        q = self.death(.5); p = Pose(self); u = t / .6; r = 1 - (1 - u) ** 2; M = {}; C = np.array([0, 15.0, 0])
        for i, o in enumerate(x["nome"] for x in self.m.ossos):
            R, V = q.mundo(o); d = V - C + np.array([math.sin(i * 2.4), .6, math.cos(i * 2.4)]) * 3.0; v = uni(d) * (9 + 3 * math.sin(i * 1.7)); M[o] = rot(*(np.array([math.sin(i * 3.1), math.cos(i * 1.9), math.sin(i * 5.3)]) * 150 * r)) @ R, V + v * r + np.array([0, 4 * u - 17 * u * u, 0])
        for o, (R, V) in M.items(): pai = self.m.PAI[o]; A, W = M.get(pai, (np.eye(3), np.zeros(3))); p[o] = [*euler(A.T @ R), *(A.T @ (V - W) - (self.m.PIVO[o] - (self.m.PIVO[pai] if pai else 0)))]
        return p


def enxuga(ks, tol):
    if len(ks) < 3: return ks
    a, b = ks[0], ks[-1]; pior, onde = 0, 0
    for i in range(1, len(ks) - 1): w = (ks[i][0] - a[0]) / (b[0] - a[0]); e = max(abs(ks[i][c] - a[c] - (b[c] - a[c]) * w) for c in (1, 2, 3)); pior, onde = (e, i) if e > pior else (pior, onde)
    return [a, b] if pior <= tol else enxuga(ks[:onde + 1], tol)[:-1] + enxuga(ks[onde:], tol)
def perto(v, u): return min(([c + 360 * round((r - c) / 360) for c, r in zip(o, u)] for o in (v, (v[0] + 180, 180 - v[1], v[2] + 180))), key=lambda o: sum((a - b) ** 2 for a, b in zip(o, u)))
def montar(m):
    b = Bicho(m); out = {}
    for nome, (f, dur, modo) in b.LISTA.items():
        n = round(dur * 40); bones = {}
        for i in range(n + 1):
            t = i / 40
            for o, v in b.pose(nome, t).items(): q = bones.setdefault(o, dict(rotation=[], position=[])); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
        limpo = {}
        for o, cs in bones.items():
            for c, ks in cs.items():
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.4, position=.03)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


if __name__ == "__main__": print({k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in montar(Modelo()).items()})
