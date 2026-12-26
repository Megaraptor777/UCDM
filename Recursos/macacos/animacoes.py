"""
As animações do Killer Kazuo e do Berinkong: as mesmas ações, com o corpo, o peso e os tempos de cada um. Cada uma é uma função de t (segundos) que
devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus, x+ levanta o que aponta para a frente, y+ vira para a
esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

Os quatro membros têm alvos, resolvidos por cinemática inversa: andando, os punhos e os pés ficam presos no chão enquanto carregam o corpo. `walk` e
`run` são tocados pela distância andada (`passada`, unidades por volta). Os tempos dos golpes são os do ApeEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import Modelo, U, euler, rot
LADOS = ("_e", "_d")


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
def onda(f, d=0.0): return math.sin(2 * math.pi * (f - d))
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def baque(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 8) * math.cos((t - t0) * 26) if t >= t0 else 0.0
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def eixo(v, g): x, y, z = uni(v); a = math.radians(g); M = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + math.sin(a) * M + (1 - math.cos(a)) * M @ M
def parte(R, w):
    g = math.degrees(math.acos(max(-1.0, min(1.0, (np.trace(R) - 1) / 2))))
    if w <= 0 or g < .01: return np.eye(3)
    return R if w >= 1 else eixo((R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]), g * w)
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def sinal(l): return -1 if l == "_e" else 1


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.pes = {l: np.zeros(4) for l in LADOS}; self.maos = {l: np.zeros(4) for l in LADOS}; self.alvo = {l: [] for l in LADOS}; self.polo = {l: np.array([.25 * sinal(l), 0, 1.0]) for l in LADOS}; self.segue = {l: 0.0 for l in LADOS}; self.solto = 0.0; self.joelho = {l: 0.0 for l in LADOS}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def torax(self, x=0, y=0, z=0): return self.soma("torax", x, y, z)
    def cabeca(self, x=0, y=0, z=0): self.soma("pescoco", x * .45, y * .4, z * .4); return self.soma("cabeca", x * .55, y * .6, z * .6)
    def boca(self, a): return self.soma("queixo", -a, py=-a * .012)
    def orelhas(self, a, b=None): self.soma("orelha_d", 0, a, 0); return self.soma("orelha_e", 0, -(a if b is None else b), 0)
    def pe(self, l, dx=0, dy=0, dz=0, giro=0): self.pes[l] += (dx * sinal(l), dy, dz, giro); return self
    def mao(self, l, dx=0, dy=0, dz=0, giro=0): """Desvio do punho a partir do lugar parado no chão."""; self.maos[l] += (dx * sinal(l), dy, dz, giro); return self
    def braco(self, l, v, w=1.0, polo=None, segue=None):
        """Leva o punho a `v` a partir do ombro, em comprimentos do braço, nos eixos do mundo (x = para fora do corpo), com o peso `w`; `polo` é para onde vai o cotovelo."""
        if w > .001:
            self.alvo[l].append(("ombro", np.array(v, float) * (sinal(l), 1, 1), w)); self.segue[l] += (1 - self.segue[l]) * w if segue is None else (segue - self.segue[l]) * w
            if polo is not None: self.polo[l] = uni(self.polo[l] * (1 - w) + uni(np.array(polo, float) * (sinal(l), 1, 1)) * w)
        return self
    def ponto(self, l, p, w=1.0, onde="mundo", polo=None, segue=0.0):
        """Leva o punho a um ponto do modelo (x = para fora): do mundo, ou preso ao peito."""
        if w > .001:
            self.alvo[l].append((onde, np.array(p, float) * (sinal(l), 1, 1), w)); self.segue[l] += (segue - self.segue[l]) * w
            if polo is not None: self.polo[l] = uni(self.polo[l] * (1 - w) + uni(np.array(polo, float) * (sinal(l), 1, 1)) * w)
        return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def tamanho(self, o): return np.ones(3)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta para o lado `e`; n0: o eixo da dobradiça parada. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A, q = self.mundo(o1); A = self.mundo(self.b.m.PAI[o1])[0]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .97 else lim * (.97 + .03 * math.tanh((D0 / lim - .97) / .03)); D = max(D, abs(la - lb) + 1.2)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def baixo(self, o):
        """A menor altura das caixas deste osso."""
        A, V = self.mundo(o); return V[1] + (self.b.CANTOS[o] @ A[1]).min()
    def resolve(self):
        P = self.b.m.PIVO
        C, VC = self.mundo("corpo")
        for l in LADOS:
            dx, dy, dz, g = self.pes[l]; alvo = P["pe" + l] + (dx, dy, dz); preso = VC + C @ (alvo - P["corpo"]); alvo = alvo * (1 - self.solto) + preso * self.solto
            for _ in range(3):          # nada entra no chão
                R = self.membro("coxa" + l, "canela" + l, "pe" + l, alvo, parte(C, self.solto) @ np.array([.12 * sinal(l), 0, -1.0]), np.array([-1.0, 0, 0])); self.setdefault("pe" + l, [0.0] * 6)[:3] = euler(R.T @ parte(C, self.solto) @ rot(g, 0, 0)); y = self.baixo("pe" + l)
                if y > -.02: break
                alvo = alvo - (0, y, 0)
        T, VT = self.mundo("torax"); LB = self.b.braco
        for l in LADOS:
            dx, dy, dz, g = self.maos[l]; alvo = P["mao" + l] + (dx, dy, dz); q = VT + T @ (P["braco" + l] - P["torax"])
            for onde, p, w in self.alvo[l]: alvo = alvo * (1 - w) + (q + p * LB if onde == "ombro" else VT + T @ (p - P["torax"]) if onde == "peito" else p) * w
            for _ in range(4):
                R = self.membro("braco" + l, "ante" + l, "mao" + l, alvo, self.polo[l], np.array([1.0, 0, 0])); M = parte(R, self.segue[l]) @ rot(g, 0, 0); self.setdefault("mao" + l, [0.0] * 6)[:3] = euler(R.T @ M); y = min(self.baixo(o + l) for o in ("mao", "ante"))
                if y > -.02: break
                alvo = alvo - (0, y, 0)
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.braco = np.linalg.norm(P["ante_d"] - P["braco_d"]) + np.linalg.norm(P["mao_d"] - P["ante_d"]); self.kz = m.nome == "killer_kazuo"; self.CANTOS = {}
        for c in m.cubos: self.CANTOS.setdefault(c["osso"], []).append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}
        # meia passada e fração da volta no chão, andando e correndo; quanto ele se empina; onde o punho bate no próprio peito
        self.AP, self.DP, self.AG, self.DG = (5.2, .64, 6.6, .42) if self.kz else (6.6, .64, 9.0, .42); self.passada = dict(walk=2 * self.AP / self.DP, run=2 * self.AG / self.DG)
        self.EMP = 58 if self.kz else 36; self.PEITO = m.p(88, -106, 76) if self.kz else m.p(80, 48, 138)
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), attack_r=(lambda t: self.soco(t, "_d"), .95, "once"), attack_l=(lambda t: self.soco(t, "_e"), .95, "once"), attack_slam=(self.slam, 1.35, "once"),
                          roar=(self.roar, 2.6, "once"), leap=(self.leap, .8, "hold"), land=(self.land, .9, "once"), bound_r=(lambda t: self.lado(t, 1), .6, "once"), bound_l=(lambda t: self.lado(t, -1), .6, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 1.0, "hold"))
    def pose(self, n, t):
        if n == "flinch": self.chao = False; p = self.idle(0).resolve(); [p.soma(o, *v) for o, v in self.flinch(t).items()]; return p
        return self.LISTA[n][0](t).resolve()

    def idle(self, t):
        """Apoiado nos punhos: respira, passa o peso de um lado para o outro, olha em volta e bufa."""
        p = Pose(self); f = t / 6; r = onda(2 * f); o = onda(2 * f, .12); s = onda(f)
        olha = L(t, (.9, 0), (1.4, 1), (2.3, 1), (2.8, 0)) - .8 * L(t, (3.7, 0), (4.2, 1), (4.9, 1), (5.5, 0)); bufa = morro(t, 2.9, 3.5)
        p.corpo(.7 * r, 0, 1.1 * s, -.25 + .16 * r, 0, .35 * s); p.torax(-1.1 * o, 1.2 * s, 0); p.cabeca(1.6 * onda(2 * f, .2) - 5 * bufa, 17 * olha, -2 * s - 3 * olha); p.boca(1.2 + 1.2 * r + 9 * bufa)
        p.orelhas(9 * morro(t, 1.0, 1.3) + 3 * r, 9 * morro(t, 4.4, 4.7) + 3 * r); return p

    def passo(self, p, membro, l, f, A, dur, alto, giro):
        """Um membro na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo, no ar volta por cima."""
        f %= 1; mexe = p.pe if membro == "pe" else p.mao
        if f < dur: mexe(l, 0, 0, A * (2 * f / dur - 1), giro * .55 * max(0, f / dur - .75) * 4 if membro == "pe" else 0); return
        u = (f - dur) / (1 - dur); z = A * (1 - 2 * (u - .16 * math.sin(2 * math.pi * u) / 1.0 * .6)); mexe(l, 0, alto * math.sin(math.pi * u) ** 1.2, z, giro * (.55 * (1 - u) + math.sin(math.pi * u)) if membro == "pe" else giro * math.sin(math.pi * u))
    def walk(self, t):
        """Quatro tempos: pé e punho do mesmo lado em seguida, a cabeça firme e os ombros rolando sobre os punhos."""
        p = Pose(self); f = t; k = 1 if self.kz else 1.25
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, "pe", l, f + d, self.AP, self.DP, 2.0 * k, -26); self.passo(p, "mao", l, f + d - .25, self.AP, self.DP, 2.3 * k, -32)
        a = onda(f, .06); b = onda(2 * f, .1); p.corpo(.9 * b, 2.6 * a, 2.0 * a, -1.0 * k + .35 * k * b, 0, .5 * a * k); p.torax(-.8 * b, -4.6 * a, -2.4 * onda(f, .28)); p.cabeca(1.6 * onda(2 * f, .3) + 1, 2.0 * a, .8 * onda(f, .28)); p.boca(1.5 + 1.0 * b); p.orelhas(4 * b); return p
    def run(self, t):
        """Galope de gorila: os dois punhos caem à frente, as pernas passam por baixo e empurram juntas."""
        p = Pose(self); f = t; k = 1 if self.kz else 1.3; A = self.AG
        for l, d in (("_d", 0), ("_e", .09)): self.passo(p, "mao", l, f - d, A, self.DG, 3.6 * k, -50); self.passo(p, "pe", l, f - .52 + d * .8, A * .95, self.DG, 3.0 * k, -42)
        w = onda(f, -.16); v = onda(2 * f, .02); p.corpo(8.5 * w, 1.5 * onda(f, .1), 0, -1.5 * k + .9 * k * v, 0); p.torax(-9 * onda(f, -.02), 0, 0); p.cabeca(-1.5 * w + 7 * onda(f, .06) - 1, 0, 0); p.boca(8 + 5 * onda(f)); p.orelhas(-14 + 8 * onda(f, .2)); return p

    def empina(self, p, w, mais=0):
        """Ergue-se nas pernas (w de 0 a 1), com a cabeça olhando para a frente."""
        E = self.EMP; p.corpo(E * w, 0, 0, (.8 if self.kz else .4) * w, -3.2 * w if self.kz else -2.0 * w); p.torax((9 if self.kz else 6) * w); p.cabeca(-(E + 9) * (.86 if self.kz else .74) * w); p.pe("_d", .8 * w, 0, 1.2 * w); p.pe("_e", .8 * w, 0, -1.6 * w); return p
    def soco(self, t, l):
        """Um punho: ele se ergue de lado puxando o braço para trás e desce o punho de cima para baixo à frente (0,45 s), com o outro no chão."""
        p = Pose(self); o = "_e" if l == "_d" else "_d"; s = sinal(l); arma = K(t, (0, 0), (.27, 1), (.36, 1.02), (.45, -.1), (.58, -.14), (.95, 0)); bate = K(t, (.3, 0), (.45, 1), (.56, 1.05), (.7, .75), (.95, 0)); i = baque(t, .45); W = L(t, (0, 0), (.16, 1), (.62, 1), (.93, 0))
        p.corpo(self.EMP * .32 * arma - 5 * bate, 0, 0, -.9 * bate + .3 * arma, -1.6 * bate); p.torax(5 * arma - 7 * bate, -s * (20 * arma - 21 * bate), s * (7 * arma - 6 * bate)); p.cabeca(-self.EMP * .2 * arma + 9 * bate + 2 * i, s * (15 * arma - 15 * bate), 0); p.boca(5 + 11 * arma + 15 * bate)
        p.braco(l, K(t, (0, (.12, -.98, 0)), (.14, (.5, -.62, .1)), (.27, (.6, .3, .12)), (.36, (.34, .74, 0)), (.405, (.12, .45, -.72)), (.45, (-.04, -.66, -.66)), (.56, (-.06, -.7, -.6)), (.72, (.02, -.72, -.42)), (.95, (.1, -.97, 0))), W, polo=K(t, (0, (.25, 0, 1)), (.3, (.35, -.15, 1)), (.41, (.9, -.2, .45)), (.62, (.9, 0, .5)), (.95, (.25, 0, 1))))
        p.mao(o, .6 * arma, 0, -1.2 * bate); p.pe(o, .3 * arma, 0, -.8 * bate); p.pe(l, .3 * arma, 0, 1.0 * bate, -8 * bate); p.orelhas(-12 * bate); return p
    def slam(self, t):
        """Os dois punhos: empina, junta os braços no alto e despenca com o corpo inteiro (0,65 s)."""
        p = Pose(self); w = K(t, (0, 0), (.36, .92), (.52, 1), (.65, .1), (.75, 0), (1.35, 0)); b = K(t, (.5, 0), (.65, 1), (.8, 1.03), (1.0, .7), (1.35, 0)); i = baque(t, .65); W = L(t, (0, 0), (.2, 1), (.95, 1), (1.3, 0)); self.empina(p, w)
        p.corpo(-7 * b + 1.5 * i, 0, 0, -2.0 * b - .5 * i, -2.4 * b); p.torax(5 * w - 9 * b); p.cabeca(9 * w + 13 * b + 3 * i); p.boca(16 * w + 20 * b); p.orelhas(-16 * b)
        for l in LADOS:
            p.braco(l, K(t, (0, (.12, -.98, 0)), (.18, (.45, -.62, -.4)), (.34, (.45, .35, -.42)), (.5, (.02, .86, .12)), (.585, (-.1, .5, -.8)), (.65, (-.2, -.5, -.8)), (.82, (-.2, -.56, -.76)), (1.05, (-.05, -.75, -.5)), (1.35, (.1, -.97, 0))), W, polo=(.9, 0, .55)); p.pe(l, .5 * b, 0, 1.2 * b, -10 * b)
        return p
    def roar(self, t):
        """Empina, bate no peito seis vezes, um punho de cada vez, rugindo para o alto, e volta com os dois punhos no chão (2,2 s)."""
        p = Pose(self); w = K(t, (0, 0), (.1, -.12), (.45, 1), (.6, 1.03), (1.9, 1), (2.2, .02), (2.32, -.06), (2.6, 0)); g = L(t, (.35, 0), (.6, 1), (1.75, 1), (2.05, 0)); i = baque(t, 2.2); W = L(t, (.1, 0), (.42, 1), (1.88, 1), (2.16, 0)); self.empina(p, w)
        tr = math.sin(t * 42) * g; p.corpo(0, 0, 0, -.9 * i, 0); p.torax(3 * g + .4 * tr, 0, 0); p.cabeca((20 if self.kz else 16) * g + .9 * tr + 4 * i, 5 * onda(t / 1.1) * g); p.boca(26 * g + 1.5 * tr + 5 * max(0, w)); p.orelhas(-14 * g)
        for l, d in zip(LADOS, (0, .5)):
            c = (t - .55) / .4 + d; toque = (.5 + .5 * math.cos(2 * math.pi * c)) ** 1.6 * L(t, (.45, 0), (.62, 1), (1.62, 1), (1.84, 0)); s = sinal(l)
            p.braco(l, K(t, (.1, (.12, -.95, -.1)), (.45, (.6, -.34, -.5)), (1.8, (.6, -.32, -.5)), (2.0, (.3, -.15, -.85)), (2.2, (.12, -.9, -.2))), W, polo=(1, -.25, .25)); p.ponto(l, self.PEITO * (1, 1, 1), toque * W, "peito", polo=(1, -.25, .1), segue=1); p.torax(0, s * 3.2 * toque, 0)
        return p
    def leap(self, t):
        """No ar: braços abertos à frente e pernas recolhidas; os punhos já descem para a pancada."""
        p = Pose(self); a = suave(t / .28); e = self.EMP; p.solto = a; q = suave((t - .35) / .45); p.corpo(e * (.42 - .34 * q) * a); p.torax(6 * a - 8 * q); p.cabeca(-e * .3 * a + 12 * q); p.boca(20 * a); p.orelhas(-18 * a)
        for l in LADOS: p.braco(l, np.array((.42, .55, -.55)) * (1 - q) + np.array((.18, -.05, -.95)) * q, a, polo=(1, 0, .5)); s = sinal(l); p.pe(l, .4 * a, 4.2 * a, (-2.5 + 1.2 * s) * a, -30 * a)
        return p
    def land(self, t):
        """Cai batendo os dois punhos, afunda no baque e se ergue."""
        p = Pose(self); b = K(t, (0, .75), (.08, 1.1), (.28, .95), (.55, .3), (.9, 0)); i = baque(t, .03); p.corpo(-7 * b + 2 * i, 0, 0, (-3.0 if self.kz else -4.2) * b - .4 * i, -1.2 * b); p.torax(-6 * b); p.cabeca(14 * b + 3 * i); p.boca(14 * b); p.orelhas(-16 * b)
        for l in LADOS: p.mao(l, 1.3 * b, 0, -2.6 * b); p.pe(l, .9 * b, 0, .8 * b)
        return p
    def lado(self, t, s):
        """Pulo para um lado (s = 1: a direita dele): encolhe, empurra com os membros de fora e cai nos quatro."""
        p = Pose(self); ar = morro(t, .06, .44); j = K(t, (0, 0), (.06, 1), (.2, 0), (.4, 0), (.47, 1), (.6, 0)); p.corpo(3 * ar, 0, -s * (11 * ar - 3 * j), -2.0 * j + .5 * ar, 0); p.torax(-2 * ar, -s * 5 * ar, -s * 3 * ar); p.cabeca(2 * j, s * 6 * ar, s * 9 * ar); p.boca(6 * ar + 4)
        for l in LADOS: fora = 1 if sinal(l) == s else -1; p.pe(l, 1.4 * fora * ar, (2.6 if fora > 0 else 1.6) * ar, .8 * ar, -20 * ar); p.mao(l, 1.8 * fora * ar, (3.0 if fora > 0 else 1.9) * ar, -.6 * ar, -24 * ar)
        return p
    def tranco(self, t):
        """Leva o tranco: o corpo todo é jogado, as patas perdem o chão, a boca escancara e a cauda chicoteia atrás; dura o empurrão inteiro."""
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.25, .78), (.5, 0)); b = K(t, (0, 0), (.13, 1), (.29, .72), (.5, 0)); p.solto = 1.0; p.corpo(8 * a, 0, 5 * a, .5 * a, 1.8 * a); p.torax(6 * a, 12 * b, 3 * a); p.cabeca(14 * b, -20 * b, 9 * b); p.boca(24 * a); p.orelhas(-18 * a)
        for l in LADOS: s = sinal(l); p.braco(l, (.72, -.42 + .16 * s, -.42 + .12 * s), a); p.pe(l, .5 * a, (2.0 + .8 * s) * a, (-1.6 + 2.0 * s) * a, 16 * a)
        return p
    def flinch(self, t):
        """Só a diferença entre o tranco e ele parado: o jogo a soma ao que ele estiver fazendo, sem salto no primeiro quadro."""
        self.chao = False; p, q = self.tranco(t).resolve(), self.tranco(0).resolve(); r = Somada(self)
        for o, v in p.items(): d = [a - b for a, b in zip(v, q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def death(self, t):
        """Os braços cedem, os joelhos dobram e ele desaba de peito no chão, com um último baque."""
        p = Pose(self); P = self.m.PIVO; a = suave(t / .3); c = min(1.0, max(0.0, (t - .14) / .46)) ** 2; s = suave((t - .2) / .42); i = baque(t, .6); perna = P["coxa_d"][1] - P["pe_d"][1]
        p.corpo(-(12 if self.kz else 62) * c + 1.2 * i, 0, 3 * a * (1 - c) + 2 * c); p.torax(-6 * a * (1 - c) + 4 * c, 3 * a); p.cabeca(-12 * a * (1 - c) + (6 if self.kz else 34) * c + 4 * i, 8 * c, 7 * c); p.boca(14 * a + 5 * c); p.orelhas(-14 * a)
        chao = min(p.baixo(o) for o in ("corpo", "torax", "cabeca", "queixo")); p.corpo(py=-1.6 * a * (1 - c) - (chao - .05) * c + .5 * max(0.0, i) * c)
        for l in LADOS: q = sinal(l); p.pe(l, (1.6 + .5 * q) * c, 0, (.62 + .1 * q) * perna * s, -46 * s); p.braco(l, (.5 - .1 * q, -.3, -.8 - .08 * q), s, polo=(1, .5, .2), segue=.35)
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
            for o, v in f(t).resolve().items(): q = bones.setdefault(o, dict(rotation=[], position=[])); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
        limpo = {}
        for o, cs in bones.items():
            for c, ks in cs.items():
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.25, position=.03)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__":
    for n in ("killer_kazuo", "berinkong"): a, p = montar(Modelo(n)); print(n, p, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
