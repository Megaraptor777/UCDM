"""
As animações do Sukito. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

`idle` e `walk` são a base (o jogo mistura as duas pela velocidade); `throw`, `punch_r`, `punch_l` e `flinch` entram por cima. Os tempos são os do SukitoEntity
(20 ticks = 1 s): no arremesso a tampa abre, o gelo pula do copo, cai na mão esquerda no tick 10 e voa no 16; o soco acerta no 6. `death` tomba para a frente
com a tampa saltando. O suco (nível e balanço) e as pálpebras são do jogo.
"""
import math
import numpy as np
from modelo import FURO, G_BRACO, Modelo, euler, rot
LADOS = (("_e", -1), ("_d", 1)); SOMADAS = ("throw", "punch_r", "punch_l", "flinch"); BRACOS = ("braco_e", "antebraco_e", "braco_d", "antebraco_d")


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
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def alinha(a, b):
    """O menor giro que leva a direção a até b."""
    a, b = uni(a), uni(b); v = np.cross(a, b); c = a @ b
    if c < -.9999: return rot(180, 0, 0)
    X = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]]); return np.eye(3) + X + X @ X / (1 + c)
FORA, BAIXO = math.sin(math.radians(G_BRACO)), -math.cos(math.radians(G_BRACO)); REPOUSO = (FORA, BAIXO, 0)
CAIDO, CAIDO2 = (.44, -.90, .03), (.36, -.92, -.14)          # os braços soltos ao lado do copo


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.fecha = 0
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(o, [0.0] * 6)
        for i, k in enumerate((x, y, z, px, py, pz)): v[i] += float(k)
        return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def braco(self, s, d, a=None):
        """Aponta o braço do lado s para d e o antebraço para a (para fora, para cima, para trás), no espaço do copo."""
        l = "_d" if s > 0 else "_e"; r = np.array(REPOUSO) * (s, 1, 1); d = uni(np.array(d, float) * (s, 1, 1)); a = d if a is None else uni(np.array(a, float) * (s, 1, 1)); R = alinha(r, d); self["braco" + l] = [*euler(R), 0, 0, 0]; self["antebraco" + l] = [*euler(alinha(r, R.T @ a)), 0, 0, 0]; return self
    def canudo(self, x=0, z=0): self.soma("canudo", .4 * x, 0, .25 * z); return self.soma("canudo2", x, 0, z)
    def tampa(self, abre=0, sobe=0):
        """Abre como uma lixeira, presa do lado da rodela; o canudo vai junto."""
        c = np.array([11.0, 51.4, 0]); P = self.b.m.PIVO["tampa"]; R = rot(0, 0, -abre); d = c + R @ (P - c) - P; return self.soma("tampa", 0, 0, -abre, d[0], d[1] + sobe, d[2])


class Bicho:
    def chao(self, p, *ossos):
        """A altura do ponto mais baixo das peças desses ossos."""
        M = {o: p.mundo(o) for o in ossos}; return min((M[c["osso"]][1] + M[c["osso"]][0] @ (v - self.m.PIVO[c["osso"]]))[1] for c in self.m.pecas if c["osso"] in M for v in c["V"].values())
    def __init__(self, m):
        self.m = m; q = Pose(self); q.soma("tampa", 0, 0, 0); self.CAIDA = rot(0, 35, -112); q["quadril"] = [0, 0, 0, 0, 0, 0]; q["tampa"] = [*euler(self.CAIDA), 0, 0, 0]; self.Y_TAMPA = m.PIVO["tampa"][1] - self.chao(q, "tampa", "canudo", "canudo2"); f = lambda fn, s: (lambda t: fn(t, s))
        self.LISTA = dict(idle=(self.idle, 3.2, "loop"), walk=(self.walk, 1.0, "loop"), throw=(self.throw, 1.35, "once"), punch_r=(f(self.punch, 1), .6, "once"), punch_l=(f(self.punch, -1), .6, "once"), flinch=(self.flinch, .45, "once"), death=(self.death, 1.3, "hold"))
    def pose(self, n, t): return self.LISTA[n][0](t)
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o parado, que só empresta os braços quando elas não os usam."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.idle(t % 3.2); q = self.pose(n, t); dur = self.LISTA[n][1]; w = suave(min(1, t / .15, (dur - t) / .2))
        for o in BRACOS: p[o] = [v * (1 - w) for v in p.get(o, [0] * 6)]; q[o] = [v * w for v in q.get(o, [0] * 6)]
        for o, v in q.items(): p.soma(o, *v)
        return p

    def idle(self, t):
        """Parado: o copo respira e balança de leve sobre o cinto, e o canudo e a rodela vão atrás."""
        p = Pose(self); f = t / 3.2; r = onda(2 * f); p.soma("copo", .8 * onda(f, .1), 1.5 * onda(f), 1.4 * onda(f, .05), 0, .28 * r); p.canudo(1.5 * onda(2 * f, .12), 3.2 * onda(f, .16) + .8 * onda(2 * f, .2)); p.soma("rodela", 0, 0, 1.2 * onda(f, .2))
        for _, s in LADOS: k = onda(2 * f, .1 if s > 0 else .16); p.braco(s, np.array(CAIDO) + (.03 * k, 0, .02 * k), np.array(CAIDO2) + (.02 * k, 0, -.05 * k))
        return p
    def walk(self, t):
        """Um ciclo são dois passos. O copo é pesado em cima: tomba para o pé de apoio, gira contra os ombros e chacoalha o canudo."""
        p = Pose(self); f = t; c = onda(2 * f, .02)
        for _, s in LADOS:
            l = "_d" if s > 0 else "_e"; g = f + (.5 if s > 0 else 0); a = 31 * onda(g); ergue = max(0.0, math.cos(2 * math.pi * g)); p.soma("perna" + l, a, 0, 0, 0, 1.0 * ergue ** 2); p.soma("pe" + l, -.42 * a * (a > 0) - 14 * ergue ** 2 * (1 if a < 0 else .3) + .35 * max(0, -a))
            b = onda(g, .53); p.braco(s, (.42, -.82, -.52 * b), (.30, -.66 - .10 * b, -.62 - .45 * b))
        p.soma("quadril", -3, 5.5 * onda(f), 2.4 * onda(f, .25), 0, 0); p.soma("copo", -3.5 + 1.6 * c, -9.5 * onda(f, .03), -4.6 * onda(f, .2)); p.canudo(4 * onda(2 * f, .22) - 5, 6 * onda(f, .34)); p.soma("rodela", 0, 0, 2.2 * onda(2 * f, .2)); p.soma("quadril", py=-self.chao(p, "pe_e", "pe_d")); return p

    def throw(self, t):
        """Encolhe, dá um pulinho que abre a tampa e faz um cubo de gelo saltar do suco, apanha com a esquerda (.50), arma e arremessa por cima do ombro (.80)."""
        p = Pose(self); enc = K(t, (0, 0), (.12, 1), (.22, -.7), (.34, 0)); pulo = L(t, (.13, 0), (.24, 1), (.40, 0)); a = K(t, (.44, 0), (.64, 1), (.80, -.8), (.92, -1), (1.1, -.5), (1.35, 0)); arma, vai = max(0, a), max(0, -a)
        p.soma("quadril", 0, 5 * arma - 7 * vai, 0, 0, 2.6 * pulo, -1.0 * vai); p.soma("copo", -5 * enc + 9 * arma - 19 * vai, 27 * arma - 31 * vai, 5 * arma - 5 * vai, 0, -.9 * enc)
        for _, s in LADOS: l = "_d" if s > 0 else "_e"; p.soma("perna" + l, (9 * vai - 5 * arma) * s + 8 * pulo * s); p.soma("pe" + l, -14 * pulo - (9 * vai - 5 * arma) * s)
        p.tampa(K(t, (.13, 0), (.26, 46), (.42, 40), (.58, 0), (.64, 7), (.70, 0), (1.35, 0))); p.canudo(-9 * enc + 12 * vai - 8 * arma, 14 * K(t, (.13, 0), (.24, -1), (.40, .5), (.58, 1), (.70, -.6), (.85, 0))); p.soma("rodela", 0, 0, 6 * K(t, (.1, 0), (.24, -1), (.36, .5), (.58, -.8), (.7, .3), (.85, 0)))
        d = K(t, (0, CAIDO), (.16, (.75, -.55, -.2)), (.34, (.93, .28, -.22)), (.50, (.90, .36, -.12)), (.64, (.70, .42, .62)), (.72, (.62, .66, .22)), (.80, (.42, .52, -.74)), (.90, (.05, -.05, -1)), (1.02, (-.10, -.62, -.78)), (1.35, CAIDO))
        e = K(t, (0, CAIDO2), (.16, (.70, -.2, -.6)), (.34, (.46, .86, -.2)), (.50, (.40, .90, -.12)), (.64, (.12, .86, .48)), (.72, (.10, .72, .68)), (.80, (.16, .62, -.76)), (.90, (-.22, -.12, -.97)), (1.02, (-.36, -.66, -.66)), (1.35, CAIDO2)); p.braco(-1, d, e)
        d = K(t, (0, CAIDO), (.24, (.86, -.42, -.2)), (.5, (.70, -.55, -.45)), (.64, (.55, -.25, -.80)), (.80, (.80, -.50, .30)), (.95, (.72, -.62, .40)), (1.35, CAIDO)); e = K(t, (0, CAIDO2), (.24, (.80, .3, -.5)), (.5, (.45, -.2, -.85)), (.64, (.30, .10, -.95)), (.80, (.62, -.55, -.35)), (.95, (.55, -.80, -.1)), (1.35, CAIDO2)); p.braco(1, d, e)
        q = self.mostra_base(p, t); R, V = q.mundo("antebraco_e"); mao = q.mundo("palma_e")[1] + R @ (np.array([-FORA, BAIXO, 0]) * 4.6); sai = np.array([-3.0, 43, 0]); u = max(0.0, min(1.0, (t - .16) / .34)); x = suave((u - .22) / .78); arco = sai + (mao - sai) * (x, u, x) + np.array([0, 60 * u * (1 - u) ** 1.2, 0])
        g = euler(rot(200 * (1 - u), 0, 150 * (1 - u))) if u < 1 else euler(R @ rot(0, 0, G_BRACO)); p["gelo"] = [*g, *((arco if u < 1 else mao) - self.m.PIVO["gelo"])]; return p
    def mostra_base(self, p, t):
        """A pose com o parado por baixo, só para saber onde a mão vai estar no jogo."""
        q = Pose(self); [q.__setitem__(o, list(v)) for o, v in p.items()]; return q
    def punch(self, t, s):
        """Recolhe o braço, gira o copo e estica o soco para a frente; acerta em .30."""
        p = Pose(self); a = K(t, (0, 0), (.15, 1), (.30, -1), (.38, -.85), (.6, 0)); arma, vai = max(0, a), max(0, -a); l = "_d" if s > 0 else "_e"; o = "_e" if s > 0 else "_d"
        p.soma("quadril", 0, (-8 * arma + 10 * vai) * s, 0, 0, -.35 * vai, .8 * arma - 2.2 * vai); p.soma("copo", 5 * arma - 12 * vai, (-20 * arma + 26 * vai) * s, (-3 * arma + 4 * vai) * s); p.soma("perna" + l, -9 * vai + 4 * arma); p.soma("perna" + o, 13 * vai - 4 * arma); p.soma("pe" + l, 9 * vai - 4 * arma); p.soma("pe" + o, -13 * vai + 4 * arma)
        p.canudo(-8 * arma + 13 * vai, 5 * s * a); p.tampa(0, .5 * vai); p.soma("rodela", 0, 0, 3 * a)
        p.braco(s, K(t, (0, CAIDO), (.15, (.62, -.45, .64)), (.23, (.45, -.25, -.55)), (.30, (.04, .10, -1)), (.38, (.02, .06, -1)), (.6, CAIDO)), K(t, (0, CAIDO2), (.15, (.34, .30, -.90)), (.23, (.10, .15, -1)), (.30, (-.12, .10, -1)), (.38, (-.14, .02, -1)), (.6, CAIDO2)))
        p.braco(-s, K(t, (0, CAIDO), (.15, (.52, -.60, -.55)), (.30, (.66, -.62, .42)), (.6, CAIDO)), K(t, (0, CAIDO2), (.15, (.10, .30, -.95)), (.30, (.28, -.20, -.94)), (.6, CAIDO2))); return p
    def flinch(self, t):
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.24, -.25), (.45, 0)); p.soma("quadril", 0, 0, 0, 0, 0, 1.2 * a); p.soma("copo", 12 * a, -6 * a, 5 * a); p.tampa(9 * max(0, a), 1.2 * max(0, a)); p.canudo(-20 * a, 12 * a); p.soma("rodela", 0, 0, -7 * a)
        for _, s in LADOS: k = max(0, a); p.braco(s, np.array(CAIDO) * (1 - k) + np.array((.82, -.40, -.40)) * k, np.array(CAIDO2) * (1 - k) + np.array((.60, .25, -.75)) * k)
        return p
    def death(self, t):
        """Leva o susto, a tampa salta com o canudo, e ele tomba de frente, derramando o suco; os braços caem abertos."""
        p = self.idle(0); a = K(t, (0, 0), (.10, 1), (.26, .55)); cai = 0 if t < .18 else min(1.0, ((t - .18) / .52)) ** 2.1; q = K(t, (.70, 0), (.80, 1), (.92, 0), (1.0, .25), (1.1, 0)) if t > .7 else 0.0
        ang = 8 * a * (1 - cai) - 90 * cai + 5.5 * float(q); pe = np.array([0, 0, -5.5]); c = np.array(self.m.PIVO["quadril"]); R = rot(ang, 0, 0); v = pe + R @ (c - pe) - c + np.array([0, 4.75 * cai ** 2, 0]); p.soma("quadril", ang, 0, 0, *v); p.soma("copo", 5 * a * (1 - cai), 0, 0)
        for _, s in LADOS:
            l = "_d" if s > 0 else "_e"; p.soma("perna" + l, -6 * cai, 0, 3 * s * cai); p.soma("pe" + l, -24 * cai * (1 if s > 0 else .8)); k = suave((t - .1) / .4); m = suave((t - .5) / .25)
            d = np.array(CAIDO) * (1 - k) + np.array((.80, -.05, -.60)) * k; e = np.array(CAIDO2) * (1 - k) + np.array((.50, .45, -.74)) * k; p.braco(s, d * (1 - m) + np.array((.86, .40, -.32)) * m, e * (1 - m) + np.array((.42, .88, -.16)) * m)
        u = max(0.0, min(1.0, (t - .06) / .80)); A, W = p.mundo("copo"); P0 = self.m.PIVO["tampa"]; de = np.array([0, 51.4, 0]); ate = np.array([27.0, self.Y_TAMPA, 13.0]); b = 0 if t < .86 else math.sin(math.pi * min(1, (t - .86) / .22)) * 2.6
        v = de * (1 - u) + ate * u + np.array([0, 104 * u * (1 - u) + b, 0]); g = suave(u * 1.02); G = rot(0, 35 * g, -472 * g - 3 * b); p["tampa"] = [*euler(A.T @ G), *(A.T @ (v - W) - (P0 - self.m.PIVO["copo"]))]; p.fecha = suave((t - .05) / .1); return p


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
