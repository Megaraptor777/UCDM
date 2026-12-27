"""
As animações do Megahorn: cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus, x+ levanta
o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado direito é +x, a frente é -z.

As pernas têm sempre alvo (cinemática inversa: o pé que carrega o corpo fica preso no chão). Nos golpes a mão segue um caminho dado nos eixos do peito (x = para fora), com o
cotovelo sempre para fora, para baixo e para trás. `walk` e `run` são tocados pela distância andada (`passada`, unidades por volta). Os élitros têm animações só deles
(shell_shut, shell_open, wings): o jogo as soma às outras. Os tempos dos golpes são os do MegahornEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import AZ, EL, ROLA, Modelo, euler, rot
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
def treme(t, f=5.0, d=0.0): return math.sin(2 * math.pi * f * t + d) * .7 + math.sin(2 * math.pi * f * 1.63 * t + 1.3 + d) * .3
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def eixo(v, g): x, y, z = uni(v); a = math.radians(g); M = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + math.sin(a) * M + (1 - math.cos(a)) * M @ M
def parte(R, w):
    g = math.degrees(math.acos(max(-1.0, min(1.0, (np.trace(R) - 1) / 2))))
    if w <= 0 or g < .01: return np.eye(3)
    return R if w >= 1 else eixo((R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]), g * w)
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def sinal(l): return 1 if l == "_d" else -1
ESP = np.diag((-1.0, 1, 1)); CASCA = rot(0, AZ, 0) @ rot(-EL, 0, 0) @ rot(0, 0, -ROLA)          # como o élitro direito está no modelo
POLO = (.75, -.75, .75)


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; Z = lambda n: {l: np.zeros(n) for l in LADOS}; self.pes, self.alvo, self.polo = Z(6), {l: [] for l in LADOS}, {l: uni(np.array(POLO) * (sinal(l), 1, 1)) for l in LADOS}; self.preso, self.fora = {l: 0.0 for l in LADOS}, {l: .16 for l in LADOS}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def torax(self, x=0, y=0, z=0): self.soma("barriga", x * .45, y * .45, z * .45); return self.soma("peito", x * .55, y * .55, z * .55)
    def cabeca(self, x=0, y=0, z=0): self.soma("pescoco", x * .35, y * .4, z * .35); return self.soma("cabeca", x * .65, y * .6, z * .65)
    def rabo(self, x=0, y=0): [self.soma(o, x * k, y * k) for o, k in (("abdome", .4), ("abdome2", .35), ("abdome3", .25))]; return self
    def chifres(self, a): """Os chifrinhos das bochechas se abrem (a > 0)."""; [self.soma("quel_c" + l, 0, 0, sinal(l) * a).soma("quel_b" + l, 0, 0, -sinal(l) * a) for l in LADOS]; return self
    def balanca(self, l, frente=0, abre=0, cotovelo=0, torce=0): """O braço solto: quanto vai à frente, quanto se afasta do corpo e quanto o cotovelo dobra."""; self.soma("braco" + l, frente, -sinal(l) * torce, sinal(l) * abre); return self.soma("antebraco" + l, cotovelo)
    def pulso(self, l, x=0, y=0, z=0): return self.soma("mao" + l, x, y * sinal(l), z * sinal(l))
    def ponto(self, l, p, w=1.0, onde="peito", polo=None):
        """Leva o pulso a um ponto do modelo (x = para fora): preso ao peito, ao corpo ou ao mundo; `polo`: para onde o cotovelo aponta."""
        if w > .001:
            self.alvo[l].append((onde, np.array(p, float) * (sinal(l), 1, 1), w))
            if polo is not None: self.polo[l] = uni(self.polo[l] * (1 - w) + uni(np.array(polo, float) * (sinal(l), 1, 1)) * w)
        return self
    def reto(self, l, w, x=8.0, y=79.0, z=-62.0):
        """O braço esticado para a frente dele, para onde quer que o peito esteja virado."""
        return self.ponto(l, (x, y, z), w, onde="mundo", polo=(.85, -.9, .2))
    def pe(self, l, dx=0, dy=0, dz=0, giro=0, tarso=0, preso=0.0, vira=0):
        """Desvio do pé a partir do lugar parado (dx+ = para fora); `giro`: x- aponta os dedos para o chão; `tarso`: x+ deita o trecho acima dele para trás; `vira`: os dedos para fora; `preso`: quanto acompanha o corpo."""
        self.pes[l] += (dx * sinal(l), dy, dz, giro, tarso, vira * sinal(l)); self.preso[l] = max(self.preso[l], preso); return self
    def garras(self, l, a): return self.soma("garra1" + l, a).soma("garra2" + l, a).soma("garra_t" + l, -a)
    def tamanho(self, o): return np.ones(3)
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def baixo(self, *os_): return min((lambda A, V: V[1] + (self.b.CANTOS[o] @ A[1]).min())(*self.mundo(o)) for o in os_)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta para o lado `e`; n0: o eixo da dobradiça parada. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; q = self.mundo(o1)[1]; A = self.mundo(self.b.m.PAI[o1])[0]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .996; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 4)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        P = self.b.m.PIVO; C, VC = self.mundo("corpo")
        for l in LADOS:
            dx, dy, dz, g, h, vi = self.pes[l]; os_ = [o + l for o in ("coxa", "perna", "canela", "pe")]; pe = os_[-1]; w = self.preso[l]; M = np.eye(3) if w < .02 else parte(C, w); alvo = P[pe] + (dx, dy, dz); alvo = alvo * (1 - w) + (VC + C @ (alvo - P["corpo"])) * w; Y = rot(0, -vi, 0); junta = M @ Y @ np.array((self.fora[l] * sinal(l), 0, -1.0))
            for _ in range(4):          # nada entra no chão
                R3 = M @ Y @ rot(h, 0, 0); R2 = self.membro(*os_[:3], alvo + R3 @ (P[os_[2]] - P[pe]), junta, np.array((-1.0, 0, 0))); self.setdefault(os_[2], [0.0] * 6)[:3] = euler(R2.T @ R3); self.setdefault(pe, [0.0] * 6)[:3] = euler(R3.T @ M @ Y @ rot(g, 0, 0)); y = self.baixo(pe, "garra1" + l, "garra2" + l, "garra_t" + l) - self.b.CHAO
                if y > -.02 or not self.b.chao: break
                alvo = alvo - (0, y, 0)
        T, VT = self.mundo("peito")
        for l in LADOS:
            if not self.alvo[l]: continue
            alvo = self.mundo("mao" + l)[1]
            for onde, p, w in self.alvo[l]: alvo = alvo * (1 - w) + (VT + T @ (p - P["peito"]) if onde == "peito" else VC + C @ (p - P["corpo"]) if onde == "corpo" else p) * w
            v1, v2 = (self.get(o + l, [0.0] * 6)[3:] for o in ("braco", "antebraco")); self.membro("braco" + l, "antebraco" + l, "mao" + l, alvo, T @ self.polo[l], np.array([1.0, 0, 0]))
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    # onde ficam os pulsos na guarda (eixos do peito, x = para fora) e meia passada, fração da volta no chão, andando e correndo
    GU = {"_d": np.array((17.0, 80.0, -27.0)), "_e": np.array((18.0, 77.0, -23.0))}
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.chao = True; self.CANTOS = {o: [] for o in P}
        for c in m.cubos: self.CANTOS[c["osso"]].append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) if v else np.zeros((1, 3)) for o, v in self.CANTOS.items()}; self.CHAO = min(P[o][1] + v[:, 1].min() for o, v in self.CANTOS.items())
        self.AP, self.DP, self.AG, self.DG = 13.0, .60, 21.0, .37; self.passada = dict(walk=2 * self.AP / self.DP, run=2 * self.AG / self.DG); g = lambda f, *a: (lambda t: f(t, *a))
        self.LISTA = dict(idle=(self.idle, 4.0, "loop"), ready=(self.ready, 2.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), hover=(self.hover, 1.6, "loop"), fly=(self.fly, 1.2, "loop"), takeoff=(self.takeoff, .6, "once"), land=(self.land, .7, "once"),
                          shell_shut=(self.shell_shut, .1, "hold"), shell_open=(self.shell_open, .8, "loop"), wings=(self.wings, .2, "loop"),
                          punch_r=(g(self.punch, "_d"), .75, "once"), punch_l=(g(self.punch, "_e"), .75, "once"), hammer=(self.hammer, 1.2, "once"), slash=(self.slash, .95, "once"), clear_r=(g(self.clear, "_d"), .5, "once"), clear_l=(g(self.clear, "_e"), .5, "once"),
                          missile_r=(g(self.missile, ("_d",)), .9, "once"), missile_l=(g(self.missile, ("_e",)), .9, "once"), missile_both=(g(self.missile, LADOS), .9, "once"), poison=(self.poison, 1.4, "once"), barrage=(self.barrage, 3.0, "once"),
                          dodge_r=(g(self.dodge, 1), .5, "once"), dodge_l=(g(self.dodge, -1), .5, "once"), dodge_up=(self.dodge_up, .5, "once"), parry=(self.parry, 1.0, "hold"), parry_open=(self.parry_open, .5, "once"), riposte=(self.riposte, .65, "once"), stagger=(self.stagger, 2.0, "once"),
                          sentry=(self.sentry, 5.0, "loop"), salute=(self.salute, 1.6, "once"), fuse=(self.fuse, 1.4, "once"), split=(self.split, 1.0, "hold"), flinch=(self.flinch, .5, "once"), death=(self.death, 2.2, "hold"))
    VOA = ("hover", "fly", "shell_open", "wings", "dodge_r", "dodge_l", "dodge_up")
    def mostra(self, nome, t):
        """A pose como se vê no jogo: as que se somam vão por cima das outras."""
        a = 1.0 if nome in self.VOA else suave((t - .12) / .2) if nome == "takeoff" else 1 - suave((t - .15) / .3) if nome == "land" else suave((t - 1.2) / .15) * .28 if nome == "death" else 0
        if nome in ("shell_shut", "shell_open", "wings"): p = self.idle(0).resolve() if nome == "shell_shut" else self.hover(0).resolve()
        elif nome == "flinch":
            p = self.idle(0).resolve()
            for o, v in self.flinch(t).items(): p.soma(o, *v)
        else: p = self.LISTA[nome][0](t).resolve()
        for q, w in ((self.shell_shut(0), 1 - a), (self.shell_open(t), a), (self.wings(t), a if a > .5 else 0)):
            for o, v in q.items(): p.soma(o, *(x * w for x in v))
        return p

    # ---------------------------------------------------------------- os élitros e as asas
    def casca(self, p, l, comp, topo, pos=(0, 0, 0)):
        """Põe o élitro com o comprimento para `comp` e o lado de cima para `topo` (eixos do peito, x = para fora); devolve o giro dele."""
        s = sinal(l); z = uni(comp); y = uni(np.array(topo, float) - z * (np.array(topo, float) @ z)); T = np.stack([np.cross(y, z), y, z], 1); Q = T @ CASCA.T; Q = Q if s > 0 else ESP @ Q @ ESP; p.soma("elitro" + l, *euler(Q), pos[0] * s, *pos[1:]); return T
    def shell_shut(self, t):
        """Fechados sobre as costas, encostados um no outro, como os de um besouro pousado."""
        p = Somada(self)
        for l in LADOS: self.casca(p, l, (.02, -.955, .30), (.20, .30, .95), (.9, -1.5, 12.6))
        return p
    def shell_open(self, t):
        """Em voo: para fora e para cima, tremendo com o bater das asas."""
        p = Somada(self); v = onda(t / .2) * .02
        for l in LADOS: self.casca(p, l, (.80, .42 + v, .46), (-.42, .88, -.1), (1.0, .6, 4.0))
        return p
    def wings(self, t):
        """As membranas se desdobram por baixo dos élitros e batem depressa (uma volta em 0,2 s)."""
        p = Somada(self); f = t / .2; b = onda(f); d = onda(f, .16)
        for l in LADOS:
            s = sinal(l); q = Somada(self); T = self.casca(q, l, (.80, .42 + onda(f) * .02, .46), (-.42, .88, -.1)); z = uni((.94, .10 + .62 * b, .30 + .10 * d)); y = np.array((-.1 - .55 * b, 1.0, -.45 * onda(f, .25))); y = uni(y - z * (y @ z)); W = np.stack([np.cross(y, z), y, z], 1)
            Q = CASCA @ T.T @ W @ CASCA.T; Q = Q if s > 0 else ESP @ Q @ ESP; p.soma("asa" + l, *euler(Q), 1.5 * s, -3.6, 1.0)          # nos eixos do élitro
            z2 = uni((0, .30 * (b - d) - .06, 1)); H = np.stack([np.array((-1.0, 0, 0)), np.cross(-z2, (-1.0, 0, 0)), -z2], 1); Q = CASCA @ H @ CASCA.T; Q = Q if s > 0 else ESP @ Q @ ESP; p.soma("asa2" + l, *euler(Q))
        return p

    # ---------------------------------------------------------------- parado, andando, correndo
    def idle(self, t):
        p = Pose(self); r = onda(t / 2); s = onda(t / 4); p.corpo(-1.5, 0, .7 * s, -1.0 + .35 * r, 0, .8 * s); p.torax(-1.5 + 1.6 * r, 1.2 * s, -.8 * s); p.cabeca(2 - 1.4 * onda(t / 2, .12), 3 * onda(t / 4, .2), .6 * s); p.rabo(2 * r); p.chifres(2 * onda(t / 2, .3))
        for l in LADOS: k = sinal(l); p.balanca(l, 2 + 2.2 * onda(t / 2, .16 + .04 * k), 2.5 + 1.4 * r, 5 + 2.6 * onda(t / 2, .24)); p.pulso(l, 3 * onda(t / 2, .34)); p.garras(l, 9 * morro(t, 2.2, 2.6) if k > 0 else 9 * morro(t, .7, 1.1))
        return p
    def guarda(self, p, w=1.0):
        """Joelhos dobrados, o tronco inclinado e os dois punhos à frente."""
        p.corpo(-5 * w, 0, 0, -4.6 * w, 1.0 * w); p.torax(-7 * w, 5 * w); p.cabeca(11 * w, -4 * w)
        for l in LADOS: p.pe(l, 2.6 * w, 0, (-4.6 if l == "_e" else 4.4) * w, vira=5 * w); p.fora[l] += .12 * w; p.ponto(l, self.GU[l], w)
        return p
    def ready(self, t):
        p = Pose(self); self.guarda(p); r = onda(t); q = onda(t, .2); p.corpo(0, 0, .8 * onda(t / 2), .7 * r, 0, .9 * onda(t / 2)); p.torax(1.2 * q, 1.5 * onda(t / 2)); p.cabeca(-1.3 * q, -1.5 * onda(t / 2)); p.rabo(2 * r)
        for l in LADOS: p.ponto(l, self.GU[l] + (.6 * onda(t / 2, .1), 1.3 * onda(t, .12 + .05 * sinal(l)), .8 * q))
        return p
    def passo(self, p, l, f, A, D, alto, joga):
        """Um pé: no chão ele recua com o corpo e rola nas garras; no ar dobra o jarrete, passa à frente e pousa quase plano."""
        f %= 1.0
        if f < D: u = f / D; k = suave((u - .6) / .4); p.pe(l, 0, 2.8 * k, -A + 2 * A * u, -26 * k + 9 * (1 - suave(u / .18)), 8 * (u - .5) + 10 * k, vira=3); p.garras(l, 22 * k)
        else: u = (f - D) / (1 - D); w = suave(u); y = math.sin(math.pi * u ** .85); p.pe(l, 1.0 * y, alto * y + 2.8 * (1 - suave(u / .4)), A - 2 * A * w, -26 * (1 - suave(u / .35)) - joga * .5 * morro(u, .02, .8) + 9 * suave((u - .6) / .4), 14 * (1 - w) - 4 * w + joga * morro(u, 0, .75), vira=3); p.garras(l, 22 * (1 - suave(u / .25)) - 16 * morro(u, .2, .9))
        return p
    def walk(self, t):
        """Andar de soldado: pesado, com os ombros contra o quadril."""
        p = Pose(self); m = self.DP / 2; s = onda(t, m - .25); b = onda(2 * t, 2 * m - .25)          # s = +1 com o peso no pé direito
        for l in LADOS: self.passo(p, l, t + (.5 if l == "_e" else 0), self.AP, self.DP, 7.5, 22)
        p.corpo(-4, -6 * onda(t, .02), 2.4 * s * -1, -2.8 + 1.1 * b, 0, 1.7 * s); p.torax(-4 + 1.2 * b, 11 * onda(t, .04), 3.4 * s); p.cabeca(6 - 1.4 * onda(2 * t, 2 * m - .1), -5 * onda(t, .06), -1.0 * s); p.rabo(3 * onda(2 * t, .3), 5 * onda(t, .1))
        for l in LADOS: k = sinal(l); a = -k * onda(t, -.24); p.balanca(l, 17 * a + 4, 5, 16 + 9 * -k * onda(t, -.12)); p.pulso(l, 5 * a)
        return p
    def run(self, t):
        """Corrida: o tronco à frente, os braços bombeando dobrados e um instante no ar a cada passo."""
        p = Pose(self); m = self.DG / 2; s = onda(t, m - .25); b = onda(2 * t, 2 * m - .25)
        for l in LADOS: self.passo(p, l, t + (.5 if l == "_e" else 0), self.AG, self.DG, 13.0, 34)
        p.corpo(-15, -8 * onda(t, -.04), -1.6 * s, -3.0 - 1.9 * b, -1, 1.0 * s); p.torax(-9 - 2 * b, 15 * onda(t, -.03), 3 * s); p.cabeca(21 + 2 * b, -7 * onda(t, -.02), -1 * s); p.rabo(-8 + 5 * onda(2 * t, .2), 6 * onda(t, .1)); p.chifres(-4)
        for l in LADOS: k = sinal(l); a = -k * onda(t, -.2); p.balanca(l, 34 * a - 2, 9, 62 + 20 * a); p.pulso(l, 6 * a)
        return p

    # ---------------------------------------------------------------- no ar
    def suspenso(self, p, w=1.0, f=0.0):
        """As pernas penduradas, dobradas para trás, uma um pouco mais que a outra."""
        for l in LADOS: k = sinal(l); p.pe(l, 1.4 * w, (9.5 + 2.0 * k + .9 * onda(f, .1 * k)) * w, (6.5 + 3.0 * k) * w, (-44 - 6 * k) * w, (24 + 4 * k) * w, preso=w); p.garras(l, 14 * w)
        return p
    def hover(self, t):
        p = Pose(self); f = t / 1.6; b = onda(f); p.corpo(-12 + 1.5 * onda(f, .2), 0, 1.6 * onda(f, .1), 1.2 * b); p.torax(-3 + 1.5 * b, 0, -1.2 * onda(f, .1)); p.cabeca(13 - 1.5 * b); p.rabo(-8 + 3 * onda(f, .3)); p.chifres(4); self.suspenso(p, 1, f)
        for l in LADOS: p.ponto(l, (24.0 + 1.2 * onda(f, .3), 66.0 + 1.6 * onda(f, .15), -19.0), polo=(.9, -.3, .9))
        return p
    def fly(self, t):
        """Voando depressa: o corpo deitado para a frente, os braços junto do corpo e as pernas esticadas para trás."""
        p = Pose(self); f = t / 1.2; b = onda(f); p.corpo(-52 + 1.5 * b, 0, 2 * onda(f, .2), 1.0 * b, 0); p.torax(-4 + b, 0, -1.5 * onda(f, .2)); p.cabeca(46 - 1.5 * b); p.rabo(14 + 3 * onda(f, .3)); p.chifres(-6)
        for l in LADOS: k = sinal(l); p.pe(l, .6, 3.5 + 1.2 * k + .8 * onda(f, .1 * k), 7 + 1.5 * k, -58, 26, preso=1); p.garras(l, 18); p.ponto(l, (27.0, 58.0 + 1.2 * onda(f, .2), 5.0), polo=(.9, .2, .9))
        return p
    def agacha(self, p, w, d=15.0):
        p.corpo(-15 * w, 0, 0, -d * w, 3.4 * w); p.torax(-13 * w); p.cabeca(24 * w)
        for l in LADOS: p.fora[l] += .35 * w; p.pe(l, 3.4 * w, 0, 1.0 * w, vira=10 * w)
        return p
    def takeoff(self, t):
        """Agacha, com os braços para trás (0,28 s), abre os élitros e salta (0,30 s)."""
        p = Pose(self); c = K(t, (0, 0), (.2, 1), (.27, 1), (.36, 0)); v = suave((t - .27) / .12); self.agacha(p, c); r = suave((t - .38) / .22); p.corpo(-12 * v * r + 4 * v * (1 - r), 0, 0); p.cabeca(13 * v * r); p.rabo(-8 * v)
        for l in LADOS:
            k = sinal(l); p.pe(l, 1.4 * r * v, v * (-1.5 + (11.0 + 2.0 * k) * r), v * (3.0 + (3.5 + 3.0 * k) * r), v * (-60 + (16 - 6 * k) * r), v * (10 + (14 + 4 * k) * r), preso=v); p.garras(l, 20 * v)
            p.ponto(l, K(t, (0, (29.0, 48.0, -4.0)), (.2, (31.0, 60.0, 16.0)), (.27, (31.5, 61.0, 17.0)), (.38, (26.0, 58.0, -16.0)), (.6, (24.0, 66.0, -19.0))), polo=(.9, .1, .9))
        return p
    def land(self, t):
        """Crava os pés (0,10 s), afunda com o baque e se ergue enquanto os élitros se fecham."""
        p = Pose(self); a = 1 - suave(t / .1); d = K(t, (0, 0), (.1, .55), (.2, 1), (.32, .85), (.7, 0)); i = baque(t, .1) * suave((.7 - t) / .3); self.agacha(p, d, 16.0); p.corpo(-6 * a + 1.5 * i, 0, 0, -1.2 * i); p.torax(3 * i); p.cabeca(6 * a - 3 * i)
        for l in LADOS: k = sinal(l); p.pe(l, 1.4 * a, (6.0 + k) * a, (3 + 2 * k) * a, -26 * a, 14 * a, preso=a); p.garras(l, 14 * a - 6 * i); p.ponto(l, K(t, (0, (24.0, 66.0, -19.0)), (.1, (31.0, 70.0, -14.0)), (.22, (33.0, 60.0, -17.0)), (.4, (31.0, 56.0, -14.0)), (.7, (29.0, 48.0, -4.0))), polo=(1, .1, .7))
        return p

    # ---------------------------------------------------------------- golpes
    def firma(self, p, l, c, w=1.0):
        """O pé do lado contrário entra um pouco à frente com o golpe."""
        o = "_e" if l == "_d" else "_d"; p.pe(o, .6 * w, 0, -3.2 * w); p.pe(l, 0, 0, 1.6 * w, -12 * max(0, float(c)) * w, 6 * max(0, float(c)) * w); return p
    def punch(self, t, l):
        """Soco direto, do quadril. O braço se estica em 0,30 s."""
        p = Pose(self); self.guarda(p, suave(t / .1) * suave((.75 - t) / .2)); s = sinal(l); o = "_e" if l == "_d" else "_d"; e = suave(t / .1) * suave((.75 - t) / .2); c = K(t, (0, 0), (.17, -.7), (.22, -.6), (.3, 1), (.4, .95), (.75, 0)); self.firma(p, l, c, e)
        p.corpo(-4 * c, 11 * s * c, 0, -1.4 * c, -3.4 * c); p.torax(-4 * c, 22 * s * c, 3 * s * c); p.cabeca(5 * c, -25 * s * c, -2 * s * c); G, H = self.GU[l], self.GU[o]; R = np.array((29.0, 48.0, -4.0))
        p.ponto(l, K(t, (0, R), (.08, G), (.17, (28.0, 74.0, -8.0)), (.22, (27.5, 75.0, -9.0)), (.3, (26.0, 90.0, -36.0)), (.4, (26.0, 88.0, -36.0)), (.54, (18.0, 81.0, -28.0)), (.75, R)), polo=K(t, (0, POLO), (.17, (.8, -.5, 1)), (.3, (.8, -.9, .2)), (.75, POLO))); p.reto(l, L(t, (.21, 0), (.3, 1), (.39, 1), (.54, 0)))
        p.ponto(o, K(t, (0, R), (.1, H), (.2, (15.0, 86.0, -30.0)), (.32, (22.0, 78.0, -14.0)), (.48, H), (.75, R))); p.chifres(5 * morro(t, .2, .6)); return p
    def hammer(self, t):
        """Martelada: ergue os dois punhos, um de cada lado do chifre, e os desce juntos com o corpo todo. Bate em 0,60 s."""
        p = Pose(self); e = suave(t / .12) * suave((1.2 - t) / .28); self.guarda(p, e); a = K(t, (0, 0), (.34, 1), (.45, 1.04), (.6, 0)); c = K(t, (.43, 0), (.6, 1), (.8, .92), (1.2, 0)); i = baque(t, .6) * suave((1.2 - t) / .3); R = np.array((29.0, 48.0, -4.0))
        p.corpo(7 * a - 16 * c, 0, 0, 5.0 * a - 7.0 * c - 1.0 * i, 2.0 * a - 4.0 * c); p.torax(11 * a - 21 * c + 2 * i, -5 * a * 0 - 5 * e); p.cabeca(-9 * a + 25 * c + 3 * i, 4 * e); p.rabo(-10 * a + 8 * c); p.chifres(7 * a)
        for l in LADOS:
            k = sinal(l); p.pe(l, 1.0 * e, 0, 0, -10 * a, 4 * a)
            p.ponto(l, K(t, (0, R), (.1, (18.0, 80.0, -26.0)), (.22, (21.0, 108.0, -24.0)), (.34, (12.5, 126.0, -7.0)), (.45, (12.0, 127.0, -3.0)), (.51, (12.5, 122.0, -22.0)), (.56, (10.0, 100.0, -39.0)), (.6, (8.0, 76.0, -40.0)), (.66, (7.8, 71.0, -37.5)), (.82, (8.0, 72.0, -37.0)), (1.2, R)), polo=K(t, (0, POLO), (.22, (1, -.3, .2)), (.4, (1, .2, -.2)), (.52, (1, 0, -.1)), (.6, (1, -.2, .4)), (1.2, POLO)))
        return p
    def slash(self, t):
        """Corte com a lâmina do antebraço direito: arma por fora, na altura do ombro, e varre a frente de fora para dentro. Passa pela frente em 0,40 s."""
        p = Pose(self); e = suave(t / .12) * suave((.95 - t) / .25); self.guarda(p, e); g = K(t, (0, 0), (.24, -1), (.31, -.95), (.4, .1), (.5, 1), (.62, 1.05), (.95, 0)); c = K(t, (0, 0), (.24, -.4), (.42, 1), (.6, .8), (.95, 0)); self.firma(p, "_d", c, e); R = np.array((29.0, 48.0, -4.0))
        p.corpo(-3 * c, 13 * g, 0, -2.0 * c, -2.6 * c); p.torax(-5 * c, 27 * g, -4 * g); p.cabeca(4 * c, -32 * g, 3 * g)
        p.ponto("_d", K(t, (0, R), (.1, (27.0, 78.0, -20.0)), (.24, (41.0, 98.0, 14.0)), (.31, (42.0, 98.0, 13.0)), (.37, (41.0, 93.0, -19.0)), (.41, (25.0, 87.0, -41.0)), (.46, (4.0, 81.0, -41.0)), (.53, (-9.0, 75.0, -30.0)), (.62, (-10.0, 73.0, -27.0)), (.78, (10.0, 74.0, -28.0)), (.95, R)),
                polo=K(t, (0, POLO), (.24, (.3, -1, .5)), (.4, (.8, -.6, .6)), (.5, (1, -.1, .1)), (.64, (1, -.1, 0)), (.95, POLO)))
        p.ponto("_e", K(t, (0, R), (.12, (17.0, 80.0, -27.0)), (.28, (15.0, 84.0, -30.0)), (.46, (27.0, 72.0, -3.0)), (.62, (28.0, 70.0, 1.0)), (.95, R))); return p
    def clear(self, t, l):
        """Soco curto no que está no caminho, sem parar de andar: só os braços e um pouco dos ombros (acerta em 0,20 s)."""
        p = Pose(self); s = sinal(l); o = "_e" if l == "_d" else "_d"; c = K(t, (0, 0), (.1, -.7), (.2, 1), (.28, .9), (.5, 0)); p.torax(-3 * c, 17 * s * c); p.cabeca(2 * c, -12 * s * c)
        p.ponto(l, K(t, (0, self.GU[l]), (.1, (27.5, 76.0, -12.0)), (.2, (18.0, 90.0, -38.0)), (.27, (18.0, 88.0, -38.0)), (.5, self.GU[l]))); p.reto(l, L(t, (.1, 0), (.2, 1), (.27, 1), (.42, 0))); return p.ponto(o, K(t, (0, self.GU[o]), (.1, (17.0, 82.0, -30.0)), (.22, (23.0, 78.0, -14.0)), (.5, self.GU[o])))
    def missile(self, t, quais):
        """Aponta o punho, trava o cotovelo e dispara (0,45 s): o antebraço salta para trás com o coice e fica soltando fumaça."""
        p = Pose(self); e = suave(t / .14) * suave((.9 - t) / .25); self.guarda(p, e); n = len(quais); s = 0 if n == 2 else sinal(quais[0]); w = suave(t / .3) * suave((.9 - t) / .28); i = K(t, (.44, 0), (.49, 1), (.6, .45), (.9, 0)); tr = .4 * treme(t, 9) * suave((t - .2) / .1) * (t < .45)
        p.corpo(-3 * w + 6 * i, 9 * s * w - 4 * s * i, 0, -1.6 * w, 3.0 * i); p.torax(-1 * w + 7 * i + tr, 17 * s * w - 9 * s * i); p.cabeca(3 * w - 4 * i, -26 * s * w + 10 * s * i, 0); p.chifres(6 * w)
        for l in quais: R = np.array((29.0, 48.0, -4.0)); p.ponto(l, K(t, (0, R), (.13, (23.0, 76.0, -20.0)), (.3, (21.0, 88.0, -38.0)), (.44, (21.0, 90.0, -38.0)), (.49, (24.0, 98.0, -27.0)), (.62, (22.0, 88.0, -33.0)), (.9, R)), polo=(.9, -.9, .2)); p.reto(l, L(t, (.14, 0), (.3, 1), (.44, 1), (.49, .15), (.6, 0)), x=10.0 if n == 1 else 17.0, y=84.0)
        if n == 1: o = "_e" if quais[0] == "_d" else "_d"; p.ponto(o, (20.0, 74.0, -14.0), w)
        return p
    def poison(self, t):
        """Enche o peito com a cabeça para trás (0,50 s) e sopra pelo espinho do chifre, varrendo a frente, até 1,10 s."""
        p = Pose(self); a = K(t, (0, 0), (.36, 1), (.46, 1), (.56, 0)); b = K(t, (.46, 0), (.58, 1), (1.05, .9), (1.4, 0)); e = suave(t / .2) * suave((1.4 - t) / .3); v = treme(t, 7) * b; self.guarda(p, e * .75); p.corpo(8 * a - 8 * b, 0, 0, 3.0 * a - 3.4 * b, 3.0 * a - 3.0 * b); p.torax(13 * a - 14 * b + .6 * v, 9 * onda((t - .5) / 1.1) * b)
        p.cabeca(14 * a - 15 * b + .5 * v, 8 * onda((t - .5) / 1.1) * b); p.rabo(-14 * a + 12 * b); p.chifres(12 * a - 5 * b); p.soma("peito", 0, 0, 0, 0, 1.0 * a, -.8 * a)
        for l in LADOS: p.ponto(l, K(t, (0, (29.0, 48.0, -4.0)), (.36, (36.0, 76.0, 6.0)), (.46, (36.0, 77.0, 7.0)), (.6, (31.0, 62.0, 13.0)), (1.05, (31.0, 61.0, 12.0)), (1.4, (29.0, 48.0, -4.0))), polo=(1, -.1, .8))
        return p
    INICIO = .5
    def barrage(self, t):
        """Rajada: firma os pés com os punhos recuados e fumegando (0,50 s), dezenove socos alternados (um a cada 0,10 s, de 0,60 a 2,40 s, o primeiro com o esquerdo) e o vigésimo, com o corpo todo, em 2,50 s."""
        p = Pose(self); e = suave(t / .2) * suave((3.0 - t) / .35); w = suave((t - .42) / .12) * suave((2.56 - t) / .14); u = (t - self.INICIO) / .1; f = K(t, (2.36, 0), (2.42, -.75), (2.5, 1), (2.62, .95), (3.0, 0)); pr = suave(t / .3) * (1 - suave((t - .44) / .12)); tr = .8 * treme(t, 9) * pr
        self.guarda(p, e); gira = math.cos(math.pi * u) * w * suave(u) if t > .42 else 0          # +1 com o direito esticado
        p.corpo(-6 * e + 3 * pr - 3 * f, -5 * gira + 10 * f, 0, -3.4 * e - 1.2 * abs(gira) * w - 1.0 * f, 2.0 * pr - 2.0 * e - 2.4 * f); p.torax(-5 * e + 6 * pr + tr - 4 * f, -13 * gira + 20 * f); p.cabeca(9 * e - 5 * pr + 4 * f, 16 * gira - 26 * f); p.rabo(-6 * e); p.chifres(9 * pr + 2 * w * onda(u / 2))
        for l in LADOS:
            k = sinal(l); p.pe(l, 3.0 * e, 0, (-3.0 if k < 0 else 3.4) * e, vira=5 * e); fase = u + (0 if k > 0 else 1); ext = .5 + .5 * math.cos(math.pi * fase); ext = 0.0 if k > 0 and u < 1 else ext ** 1.15; n = int(math.floor((fase + 1) / 2)); vx, vy = ((n * 37 + (k > 0) * 11) % 7 - 3) * 1.5, ((n * 53 + (k > 0) * 29) % 7 - 3) * 2.4          # cada soco num lugar
            recuo, longe = np.array((27.0, 75.0, -12.0)), np.array((17.0 + vx, 90.0 + vy, -38.0)); alvo = recuo * (1 - ext) + longe * ext + (2.0 * math.sin(math.pi * ext), -3 * math.sin(math.pi * ext), 0)
            p.ponto(l, K(t, (0, (29.0, 48.0, -4.0)), (.24, (28.0, 74.0, -8.0)), (.46, (28.0, 74.0, -7.0 + .3 * tr))), min(1.0, float(suave((3.0 - t) / .4)) if t < 2.42 else 1.0)); p.ponto(l, alvo, w, polo=uni(uni(POLO) * (1 - ext) + uni((.85, -.8, .05)) * ext)); p.reto(l, w * ext ** 1.5, 9.0 + vx, 80.0 + vy)
            if t > 2.36: [p.ponto(l, K(t, (2.36, (27.0, 75.0, -12.0)), (2.42, (28.0, 74.0, -7.0)), (2.5, (24.0, 92.0, -37.0)), (2.62, (24.0, 90.0, -37.0)), (2.78, (15.0, 78.0, -28.0)), (3.0, (29.0, 48.0, -4.0))) if k > 0 else K(t, (2.36, (26.0, 76.0, -14.0)), (2.5, (28.0, 74.0, -8.0)), (2.75, (20.0, 74.0, -20.0)), (3.0, (29.0, 48.0, -4.0))), suave((t - 2.36) / .06 if k > 0 else (t - 2.42) / .12), polo=(.85, -.8, .3)), k > 0 and p.reto(l, L(t, (2.42, 0), (2.5, 1), (2.62, 1), (2.78, 0)), x=6.0, y=78.0)]
        return p

    # ---------------------------------------------------------------- esquivas
    def dodge(self, t, s):
        """O impulso das asas para o lado `s` (+1: a direita dele): tomba para lá, as pernas ficam e depois alcançam."""
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.26, .8), (.5, 0)); b = K(t, (0, 0), (.2, 1), (.34, .5), (.42, -.5), (.5, 0)); p.corpo(-6 * a, -6 * s * a, -19 * s * a + 4 * s * b, -3.0 * a, 0, 2.0 * s * a); p.torax(-6 * a, -5 * s * a, 9 * s * a); p.cabeca(9 * a, 8 * s * a, 9 * s * a)
        for l in LADOS: k = sinal(l); j = k * s; p.pe(l, -5.0 * j * a, (4.0 - 1.5 * j) * a, 1.5 * a, -20 * a, 8 * a); p.garras(l, 14 * a); p.ponto(l, K(t, (0, (29.0, 48.0, -4.0)), (.12, (25.0 if j > 0 else 36.0, 74.0 if j > 0 else 70.0, -20.0 if j > 0 else -6.0)), (.3, (24.0 if j > 0 else 35.0, 74.0, -20.0 if j > 0 else -8.0)), (.5, (29.0, 48.0, -4.0))))
        return p
    def dodge_up(self, t):
        """Para cima: as pernas se encolhem, os braços abaixam e o corpo se estica."""
        p = Pose(self); a = K(t, (0, 0), (.1, 1), (.32, .85), (.5, 0)); p.corpo(5 * a, 0, 0, 2.0 * a); p.torax(6 * a); p.cabeca(-14 * a); p.rabo(-12 * a)
        for l in LADOS: k = sinal(l); p.pe(l, 1.6 * a, (14.0 + 2 * k) * a, (3.0 + 2 * k) * a, -36 * a, 18 * a); p.garras(l, 16 * a); p.ponto(l, (33.0, 58.0, 8.0), a * .9, polo=(1, 0, .8))
        return p

    # ---------------------------------------------------------------- a defesa
    X = {"_d": np.array((4.0, 91.0, -34.0)), "_e": np.array((5.0, 87.0, -27.0))}
    def cruza(self, p, w):
        """As lâminas em X diante do rosto, os joelhos bem dobrados."""
        p.corpo(-3 * w, 0, 0, -7.0 * w, 1.6 * w); p.torax(-6 * w); p.cabeca(9 * w)
        for l in LADOS: p.pe(l, 3.4 * w, 0, (-5.0 if l == "_e" else 5.0) * w, vira=7 * w); p.fora[l] += .2 * w; p.ponto(l, self.X[l], w, polo=np.array(POLO) * (1 - w) + np.array((.9, -1.1, -.1)) * w)
        return p
    def parry(self, t):
        """Cruza as lâminas com um tinido (0,15 s) e espera o golpe."""
        p = Pose(self); w = K(t, (0, 0), (.1, 1.08), (.15, 1), (1, 1)); self.cruza(p, float(min(1, w))); i = baque(t, .12) * .8; p.torax(1.6 * i + .4 * onda(t / .5)); p.chifres(6 * float(min(1, w)))
        for l in LADOS: p.ponto(l, self.X[l] + (.3 * onda(t / .5), .8 * i + .4 * onda(t / .5, .1), -1.0 * i), w if w < 1 else 1.0)
        return p
    def parry_open(self, t):
        """Ninguém bateu: a guarda pesa, os braços caem abertos e ele toma fôlego."""
        p = Pose(self); w = 1 - suave(t / .16); self.cruza(p, w); a = K(t, (0, 0), (.2, 1), (.34, .9), (.5, 0)); p.corpo(4 * a, 0, 0, -3.0 * a); p.torax(8 * a); p.cabeca(-8 * a)
        for l in LADOS: p.ponto(l, K(t, (0, self.X[l]), (.18, (36.0, 74.0, -14.0)), (.32, (36.0, 66.0, -6.0)), (.5, (29.0, 48.0, -4.0))), polo=(1, -.2, .8))
        return p
    def riposte(self, t):
        """Da guarda, a lâmina direita se solta das outras e corta de dentro para fora. Passa pela frente em 0,30 s."""
        p = Pose(self); w = 1 - suave((t - .1) / .14); self.cruza(p, w); e = suave((.65 - t) / .22); self.guarda(p, (1 - w) * e); g = K(t, (0, 0), (.14, 1), (.2, .9), (.3, -.35), (.4, -1), (.65, 0)); c = K(t, (.1, 0), (.3, 1), (.42, .8), (.65, 0)); p.corpo(-3 * c, 10 * g, 0, -1.0 * c, -3.4 * c); p.torax(-4 * c, 24 * g, 4 * g); p.cabeca(4 * c, -28 * g, -3 * g); self.firma(p, "_d", 0, (1 - w) * e)
        p.ponto("_d", K(t, (0, self.X["_d"]), (.13, (-8.0, 90.0, -28.0)), (.2, (-6.0, 88.0, -33.0)), (.27, (10.0, 85.0, -43.0)), (.32, (28.0, 82.0, -40.0)), (.38, (43.0, 80.0, -18.0)), (.47, (45.0, 77.0, -4.0)), (.65, (29.0, 48.0, -4.0))), polo=K(t, (0, (.9, -1.1, -.1)), (.14, (1, -.5, -.2)), (.27, (1, -.6, .2)), (.38, (.2, -1, .6)), (.65, POLO)))
        p.ponto("_e", K(t, (0, self.X["_e"]), (.2, (12.0, 84.0, -29.0)), (.38, (22.0, 76.0, -14.0)), (.65, (29.0, 48.0, -4.0)))); return p
    def stagger(self, t):
        """O machado quebra a guarda: os braços voam para os lados, ele recua dois passos, cai num joelho, sacode a cabeça e se ergue."""
        p = Pose(self); a = K(t, (0, 0), (.1, 1), (.3, .55), (.5, 0)); d = K(t, (.25, 0), (.6, 1), (1.45, 1), (1.95, 0)); r = onda(t / .7) * suave((t - .6) / .15) * suave((1.5 - t) / .2); i = baque(t, .58) * suave((1.6 - t) / .3)
        p.corpo(13 * a - 14 * d, 4 * a, 3 * a, -2.0 * a - 19.0 * d - .8 * i, 5.0 * a - 1.0 * d); p.torax(18 * a - 21 * d + 1.8 * r + 2 * i, 5 * a); p.cabeca(-16 * a - 4 * d + 3 * i, 17 * r, 6 * r); p.rabo(6 * d); p.chifres(8 * a - 6 * d)
        p.pe("_e", 1 * a + 2.4 * d, 3.4 * morro(t, .05, .24), 5.0 * a - 11.0 * d, vira=6 * d); p.pe("_d", 1.0 * d, 3.4 * morro(t, .16, .4), 5.0 * a + 15.0 * d, -46 * d, 24 * d); p.garras("_d", 38 * d)
        for l in LADOS: k = sinal(l); p.ponto(l, K(t, (0, self.X[l]), (.1, (43.0, 96.0, -8.0)), (.24, (44.0, 90.0, 4.0)), (.6, (29.0, 62.0 if k > 0 else 66.0, -20.0)), (1.4, (29.0, 62.0 if k > 0 else 66.0, -20.0)), (2.0, (29.0, 48.0, -4.0))), polo=K(t, (0, (.9, -1.1, -.1)), (.12, (.3, -1, .4)), (.6, (1, -.1, .7)), (2, POLO)))
        return p

    # ---------------------------------------------------------------- a guarda do rei
    def sentry(self, t):
        """De sentinela: ereto, os pés afastados, as lâminas para baixo ao lado do corpo, e só a cabeça vigia."""
        p = Pose(self); r = onda(t / 2.5); v = L(t, (0, 0), (.5, 0), (1.1, 1), (2.1, 1), (2.9, -1), (4.0, -1), (4.7, 0), (5, 0)); p.corpo(2.5, 0, 0, -.4 + .2 * r); p.torax(5 + 1.2 * r, 3 * v); p.cabeca(-6 - .8 * r, 21 * v); p.rabo(-3); p.chifres(3 * abs(v))
        for l in LADOS: p.pe(l, 4.4, 0, 0, vira=9); p.balanca(l, 7 + .8 * r, 8 + .8 * r, -6); p.pulso(l, 0, 0, -3)
        return p
    def salute(self, t):
        """O punho direito no peito, com uma batida (0,40 s), e o queixo baixa."""
        p = self.sentry(0); w = suave(t / .3) * suave((1.6 - t) / .4); i = baque(t, .4) * (t < 1.4); p.torax(-3 * w + 2.4 * i, 9 * w); p.cabeca(-9 * w * suave((t - .35) / .2) + 1.5 * i, -7 * w); p.ponto("_d", K(t, (0, (30.0, 48.0, -5.0)), (.24, (15.0, 84.0, -34.0)), (.33, (11.0, 87.0, -33.0)), (.4, (5.0, 86.0, -22.5)), (1.2, (5.0, 86.0, -22.5)), (1.6, (30.0, 48.0, -5.0))), w ** .5 if w > 0 else 0, polo=(1, -.25, .1)); return p

    # ---------------------------------------------------------------- a fusão
    PARTES = (("coxa_d", (17, -8, 6), 0), ("coxa_e", (-19, -6, -5), .06), ("abdome", (0, -4, 24), .14), ("barriga", (0, 26, 6), .22), ("braco_d", (30, 4, -10), .38), ("braco_e", (-30, 8, 8), .46), ("elitro_d", (22, 14, 22), .56), ("elitro_e", (-22, 18, 20), .62), ("pescoco", (0, 30, -16), .72))
    def fuse(self, t):
        """O corpo se monta: cada pedaço chega girando de um lado, com um estalo, das pernas ao chifre; no fim ele se estica e ruge."""
        p = Pose(self); d = suave((t - .9) / .12) * suave((1.4 - t) / .25); g = 1 - suave((t - .75) / .2); p.corpo(-10 * g + 7 * d, 0, 0, -9 * g + 1.5 * d); p.torax(-16 * g + 13 * d); p.cabeca(10 * g - 17 * d); p.chifres(14 * d); i = sum(baque(t, a + .3) for _, _, a in self.PARTES) * .8; p.corpo(0, 0, 0, i * .4)
        for l in LADOS: p.balanca(l, -14 * g, 9 * g + 16 * d, 24 * g + 26 * d); p.pe(l, 3.0, vira=6)
        p.resolve()
        for o, v, a in self.PARTES: w = 1 - suave((t - a) / .3); k = 1 if v[0] >= 0 else -1; p.soma(o, 55 * w * w, 40 * k * w * w, 30 * k * w * w, *(x * w * 1.15 for x in v))
        p.resolve = lambda: p; return p
    def split(self, t):
        """O corpo treme cada vez mais e os pedaços se afastam até ele se partir."""
        p = Pose(self); a = suave(t / .9); v = a * treme(t, 8); c = max(0.0, (t - .5) / .5) ** 2; p.corpo(-6 * a + 1.4 * v, 1.5 * a * treme(t, 7, 1), 2.0 * a * treme(t, 6.4, 2), -4.0 * a, 0, .5 * v); p.torax(-9 * a + 2.4 * v, 3 * a * treme(t, 6, .6)); p.cabeca(-8 * a + 20 * c + 3 * v, 6 * a * treme(t, 5.5, 2)); p.chifres(10 * a + 4 * v)
        for l in LADOS: k = sinal(l); p.balanca(l, 12 * a + 3 * v, 13 * a + 2 * a * treme(t, 7, k), 34 * a); p.pe(l, 2.4 * a)
        p.resolve()
        for o, u, _ in self.PARTES: p.soma(o, 0, 0, 0, *(x * c * .26 for x in u))
        p.resolve = lambda: p; return p

    # ---------------------------------------------------------------- dor e morte
    def flinch(self, t):
        """Só a diferença: o peito recua, os ombros sobem e a cabeça vira com o golpe."""
        a = K(t, (0, 0), (.07, 1), (.2, .75), (.5, 0)); b = K(t, (0, 0), (.12, 1), (.26, .55), (.5, 0)); p = Somada(self); p.corpo(3 * a, 0, 2 * a); p.torax(8 * a, 8 * b, 3 * a); p.cabeca(-6 * a, -14 * b, -7 * b); p.rabo(9 * a); p.chifres(-9 * a)
        for l in LADOS: k = sinal(l); p.soma("braco" + l, 10 * a + 5 * k * b, 0, k * 10 * a, 0, .9 * a, 0); p.soma("antebraco" + l, 17 * a)
        return p
    def death(self, t):
        """Recua cambaleando, tomba de costas como um besouro (1,20 s), as pernas se encolhem para o alto, estremecem e param."""
        p = Pose(self); a = suave(t / .16) * (1 - suave((t - .5) / .4)); q = min(1.0, max(0.0, (t - .55) / .65)) ** 2.1; c = suave((t - 1.25) / .45); i = baque(t, 1.2); j = treme(t, 6) * morro(t, 1.35, 2.0); b = morro(t, .1, .75)
        p.corpo(9 * a + 84 * q + 2.0 * i, 0, 4 * b, 0, 6.0 * suave(t / .7) * (1 - q)); p.torax(13 * a + 5 * q + 2 * i, 0, 4 * b - 3 * q); p.cabeca(-12 * a - 20 * q + 7 * i, 13 * b + 16 * c, 4 * c); p.rabo(-12 * q - 10 * c); p.chifres(8 * a - 7 * c)
        for l in LADOS:
            k = sinal(l); p.pe(l, 1.4 * a + 3.0 * c, 2.6 * morro(t, .1 + .14 * (k > 0), .34 + .14 * (k > 0)) * (1 - q) + (6.0 + 9.0 * c + 1.4 * k) * q + .5 * j, 7.0 * suave(t / .6) * (1 - q) - (6.0 - 1.0 * c) * q, -(12 + 34 * c) * q, (8 + 16 * c) * q, preso=suave((t - .6) / .25)); p.garras(l, 24 * c + 4 * j); p.fora[l] = .2 + .5 * c
            p.balanca(l, 38 * a - 10 * q + 6 * c, 20 * a + 40 * q - 8 * c, 24 * a + 10 * q + 52 * c + 4 * j); p.pulso(l, 12 * c)
        chao = min(p.baixo(o) for o in ("corpo", "barriga", "peito", "cabeca", "chifre", "chifre2", "abdome", "abdome3", "mao_d", "mao_e", "lamina_d", "lamina_e", "antebraco_d", "antebraco_e")) - self.CHAO - 3.4 * q; P = 2.2 * a * (1 - q); return p.corpo(py=-P - (chao - .05) * q + 1.2 * max(0.0, i) * q)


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
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.25, position=.04)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__":
    a, p = montar(Modelo()); print(p, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
