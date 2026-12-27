"""
As animações do Tattletoad: cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

As pernas têm sempre alvo (cinemática inversa: o pé que carrega o corpo fica preso no chão). Os braços balançam soltos, por giros, no andar e no parado; nos golpes a
mão segue um caminho dado nos eixos do peito, com o cotovelo sempre para trás e para fora, e `cabo` diz para onde aponta o que ela segura, sem o pulso passar do que
um pulso dobra. `walk` e `run` são tocados pela distância andada (`passada`, unidades por volta). Os tempos dos golpes são os do TattletoadEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import Modelo, euler, rot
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
    def __init__(self, b):
        super().__init__(); self.b = b; Z = lambda n: {l: np.zeros(n) for l in LADOS}; self.pes, self.alvo, self.polo, self.cabos = Z(5), {l: [] for l in LADOS}, {l: np.array([.45 * sinal(l), -.35, 1.0]) for l in LADOS}, {l: [] for l in LADOS}
        self.solto = 0.0; self.fora = {l: .14 for l in LADOS}; self.giro = Z(3)
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def torax(self, x=0, y=0, z=0): self.soma("barriga", x * .45, y * .45, z * .45); return self.soma("peito", x * .55, y * .55, z * .55)
    def cabeca(self, x=0, y=0, z=0): self.soma("pescoco", x * .4, y * .4, z * .35); return self.soma("cabeca", x * .6, y * .6, z * .65)
    def boca(self, a): return self.soma("mandibula", -a)
    def pe(self, l, dx=0, dy=0, dz=0, giro=0, vira=0): self.pes[l] += (dx * sinal(l), dy, dz, giro, vira); return self
    def dedos(self, l, x): return self.soma("dedos" + l, x)
    def balanca(self, l, frente=0, abre=0, cotovelo=0, torce=0): """O braço solto: quanto vai à frente, quanto se afasta do corpo e quanto o cotovelo dobra."""; self.soma("braco" + l, frente, -sinal(l) * torce, sinal(l) * abre); return self.soma("antebraco" + l, cotovelo)
    def pulso(self, l, x=0, y=0, z=0): self.giro[l] += (x, y * sinal(l), z * sinal(l)); return self
    def punho(self, l, w, polegar=None, soco=0):
        """Fecha os dedos em volta de um cabo; num soco, até a palma."""
        s = -sinal(l) * w
        for i in range(3): self.soma(f"dedo{i}{l}", (9, 0, -9)[i] * w, 0, (38 + 32 * soco) * s); self.soma(f"ponta{i}{l}", 0, 0, (74 + 24 * soco) * s)
        q = w if polegar is None else polegar; self.soma(f"dedo3{l}", -14 * q, 0, -sinal(l) * 10 * q); return self.soma(f"ponta3{l}", -46 * q, 0, -sinal(l) * 20 * q)
    def leque(self, l, a, dobra=0):
        """Abre os dedos em leque e os dobra para trás ou para a palma."""
        for i, k in enumerate((-1, 0, 1)): self.soma(f"dedo{i}{l}", k * a, 0, -sinal(l) * dobra); self.soma(f"ponta{i}{l}", 0, 0, -sinal(l) * dobra)
        return self.soma(f"dedo3{l}", a)
    def ponto(self, l, p, w=1.0, onde="peito", polo=None):
        """Leva o pulso a um ponto do modelo (x = para fora): preso ao peito, ao corpo ou ao mundo."""
        if w > .001:
            self.alvo[l].append((onde, np.array(p, float) * (sinal(l), 1, 1), w))
            if polo is not None: self.polo[l] = uni(self.polo[l] * (1 - w) + uni(np.array(polo, float) * (sinal(l), 1, 1)) * w)
        return self
    def cabo(self, l, d, w=1.0, onde="peito"):
        """Para onde aponta o que a mão segura (o lado do polegar), nos eixos do peito ou do mundo, x = para fora."""
        if w > .001: self.cabos[l].append((onde, np.array(d, float) * (sinal(l), 1, 1), w))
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
        P = self.b.m.PIVO; C, VC = self.mundo("corpo"); G = parte(C, self.solto)
        for l in LADOS:
            dx, dy, dz, g, v = self.pes[l]; s = sinal(l); alvo = P["pe" + l] + (dx, dy, dz); alvo = alvo * (1 - self.solto) + (VC + C @ (alvo - P["corpo"])) * self.solto
            for _ in range(3):          # nada entra no chão
                R = self.membro("coxa" + l, "canela" + l, "pe" + l, alvo, G @ np.array([self.fora[l] * s, 0, -1.0]), np.array([-1.0, 0, 0])); self.setdefault("pe" + l, [0.0] * 6)[:3] = euler(R.T @ G @ rot(0, -v * s, 0) @ rot(g, 0, 0)); y = min(self.baixo("pe" + l), self.baixo("dedos" + l) + (0 if g > -4 else .2), self.baixo("canela" + l) + .3)
                if y > -.02 or not self.b.chao: break
                alvo = alvo - (0, y, 0)
        T, VT = self.mundo("peito")
        for l in LADOS:
            A, V = self.mundo("mao" + l); solta = V; alvo = V
            for onde, p, w in self.alvo[l]: alvo = alvo * (1 - w) + (VT + T @ (p - P["peito"]) if onde == "peito" else VC + C @ (p - P["corpo"]) if onde == "corpo" else p) * w
            if self.alvo[l]: self.membro("braco" + l, "antebraco" + l, "mao" + l, alvo, T @ self.polo[l], np.array([1.0, 0, 0]))
            R = self.mundo("antebraco" + l)[0]; M = R @ rot(*self.giro[l]); f = R @ uni(P["mao" + l] - P["antebraco" + l])
            for onde, d, w in self.cabos[l]:
                d = uni(T @ d if onde == "peito" else d); c = float(np.clip(d @ f, -1, 1)); n = d - f * c; k = np.linalg.norm(n); c = float(np.clip(c, math.cos(math.radians(125)), math.cos(math.radians(42))))
                if k > 1e-3: d = f * c + n / k * math.sqrt(1 - c * c); Q = quadro(d, f) @ quadro(np.array((0, 0, -1.0)), P["mao" + l] - P["antebraco" + l]).T; M = M @ parte(M.T @ Q, w)
            self.setdefault("mao" + l, [0.0] * 6)[:3] = euler(R.T @ M)
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.chao = True; self.CANTOS = {o: [] for o in P}
        for c in m.cubos: self.CANTOS[c["osso"]].append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) if v else np.zeros((1, 3)) for o, v in self.CANTOS.items()}
        self.AP, self.DP, self.AG, self.DG = 5.2, .62, 7.6, .40; self.passada = dict(walk=2 * self.AP / self.DP, run=2 * self.AG / self.DG)          # meia passada e fração da volta no chão, andando e correndo
        g = lambda f, l: (lambda t: f(t, l))
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), swim=(self.swim, 1.3, "loop"), tread=(self.tread, 1.6, "loop"), ready=(self.ready, 2.0, "loop"), squat=(self.squat, 4.0, "loop"), fish=(self.fish, 4.0, "loop"),
                          offer=(self.offer, 4.0, "loop"), gossip=(self.gossip, 3.0, "loop"), slash=(self.slash, .8, "once"), backslash=(self.backslash, .8, "once"), chop=(self.chop, 1.15, "once"), punch_r=(g(self.punch, "_d"), .6, "once"), punch_l=(g(self.punch, "_e"), .6, "once"),
                          leap=(self.leap, .9, "hold"), land=(self.land, .75, "once"), hop_back=(self.hop_back, .6, "once"), aim=(self.aim, 1.0, "hold"), shoot=(self.shoot, .5, "once"), draw=(self.draw, .75, "once"), stow=(self.stow, .85, "once"), cast=(self.cast, 1.0, "once"), reel=(self.reel, .9, "once"),
                          eat=(self.eat, 1.2, "once"), wave=(self.wave, 1.4, "once"), point=(self.point, 1.5, "once"), refuse=(self.refuse, 1.6, "once"), croak=(self.croak, 1.2, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 1.0, "hold"))
    def mostra(self, nome, t):
        """A pose como se vê no jogo: as que se somam vão por cima do parado."""
        p = self.LISTA[nome][0](t).resolve()
        if nome in ("flinch", "croak"):
            q = self.idle(0).resolve()
            for o, v in p.items(): q.soma(o, *v)
            return q
        return p

    # ---------------------------------------------------------------- parado, andando, correndo
    def idle(self, t):
        p = Pose(self); r = onda(t / 3); s = onda(t / 6); p.corpo(0, 0, .8 * s, -.35 + .12 * r, 0, .45 * s); p.torax(-1.2 + 1.3 * r, 1.0 * s, -.9 * s); p.cabeca(.8 * onda(t / 3, .12), -3 * onda(t / 6, .2), .6 * s)
        for l in LADOS: k = sinal(l); p.balanca(l, 2.0 * onda(t / 3, .18 + .05 * k), 1.5 + 1.3 * r, 3 + 2.4 * onda(t / 3, .25)); p.leque(l, 3 * onda(t / 3, .3), 4 + 5 * onda(t / 6, .1 * k)); p.dedos(l, 13 * morro(t, 3.6, 3.9) + 13 * morro(t, 3.95, 4.25) if k > 0 else 0)
        return p
    def passo(self, p, l, f, A, D, alto, cai, sobe):
        """Um pé: no chão ele recua com o corpo e rola nos dedos; no ar a nadadeira pende e só se estica para bater no chão."""
        f %= 1.0
        if f < D: u = f / D; k = suave((u - .62) / .38); p.pe(l, 0, 2.1 * k, -A + 2 * A * u, -30 * k + sobe * (1 - suave(u / .16)), 4); p.dedos(l, 30 * k + -.55 * sobe * morro(u, 0, .2))
        else: u = (f - D) / (1 - D); w = suave(u); y = math.sin(math.pi * u ** .85); p.pe(l, .5 * y, alto * y + 2.1 * (1 - suave(u / .45)), A - 2 * A * w, -30 * (1 - suave(u / .3)) - cai * morro(u, .02, .82) + sobe * suave((u - .6) / .4), 4); p.dedos(l, 30 * (1 - suave(u / .22)) - 24 * morro(u, .15, .85))
        return p
    def walk(self, t):
        p = Pose(self); q = {l: t + (.5 if l == "_e" else 0) for l in LADOS}; m = self.DP / 2; s = onda(t, m - .25)          # +1 com o peso no pé direito
        for l in LADOS: self.passo(p, l, q[l], self.AP, self.DP, 4.4, 16, 20); p.fora[l] = .3
        b = onda(2 * t, 2 * m - .25); p.corpo(-3, -7 * onda(t, .02), -4.2 * s, -.75 + .45 * b, 0, 1.15 * s); p.torax(-3 + 1.4 * b, 11 * onda(t, .03), 5.6 * s); p.cabeca(4 - 1.8 * onda(2 * t, 2 * m - .1), -4 * onda(t, .05), -1.2 * s)
        for l in LADOS: k = sinal(l); a = -k * onda(t, -.22); p.balanca(l, 24 * a + 3, 5 - 2 * k * s, 13 + 12 * -k * onda(t, -.12)); p.pulso(l, -14 * k * onda(t, -.36) * -1, 0, 0); p.leque(l, 4, 7 + 7 * onda(2 * t, .2))
        return p
    def run(self, t):
        """Corrida de sapo: tronco à frente, passadas em salto, os braços compridos ficando para trás e as nadadeiras batendo."""
        p = Pose(self); q = {l: t + (.5 if l == "_e" else 0) for l in LADOS}; m = self.DG / 2; s = onda(t, m - .25); b = onda(2 * t, 2 * m - .25)
        for l in LADOS: self.passo(p, l, q[l], self.AG, self.DG, 6.6, 26, 14); p.fora[l] = .3
        p.corpo(-12, -9 * onda(t, -.05), -3.2 * s, -1.0 + -.9 * b, 0, .7 * s); p.torax(-9 - 2.2 * b, 15 * onda(t, -.04), 4 * s); p.cabeca(17 + 2.5 * b, -6 * onda(t, -.02), -1 * s); p.boca(4 + 3 * b)
        for l in LADOS: k = sinal(l); a = -k * onda(t, -.2); p.balanca(l, 38 * a - 8, 11, 46 + 20 * -k * onda(t, -.12)); p.pulso(l, 16 * k * onda(t, -.4)); p.punho(l, .35)
        return p

    # ---------------------------------------------------------------- na água
    def swim(self, t):
        """Nado de peito: recolhe as pernas abertas, estica as duas num coice e desliza; os braços puxam a água e voltam pela frente do peito."""
        p = Pose(self); f = t / 1.3; p.solto = 1.0; e = K(f, (0, 0), (.3, 1), (.36, 1), (.52, 0), (1, 0)); vai = morro(f, .34, .8); p.corpo(-80 + 5 * e - 3 * vai, 0, 0, 1.6 * vai - .8 * e, -2.4 * vai + 1.2 * e); p.torax(5 * e - 3 * vai); p.cabeca(58 + 8 * e - 6 * vai)
        for l in LADOS: p.fora[l] = .14 + 1.5 * e; p.pe(l, 5.2 * e + 1.6 * morro(f, .36, .55), 8.6 * e - .55 * (1 - e), .8 - 1.6 * e, -78 + 66 * e, 8 + 38 * e); p.dedos(l, 12 * morro(f, .34, .56) - 10 * morro(f, .05, .3))
        for l in LADOS:
            v = K(f, (0, (4.6, 50.2, -2.6)), (.1, (8.6, 48.8, -4.2)), (.24, (18.5, 38, -6.5)), (.36, (12.2, 26.5, -9.0)), (.48, (4.0, 33, -9.0)), (.62, (3.8, 46, -5.4)), (.76, (4.6, 50.2, -2.6)), (1, (4.6, 50.2, -2.6))); p.ponto(l, v, polo=K(f, (0, (1, 0, .5)), (.3, (1, .7, .2)), (.5, (1, -.6, .2)), (.7, (1, 0, .5)), (1, (1, 0, .5)))); p.leque(l, 9 * morro(f, .05, .42), -3); p.cabo(l, K(f, (0, (-1, 0, -.2)), (.24, (-.3, .3, -1)), (.4, (-1, 0, -.3)), (.7, (-1, 0, -.2))), .8)
        return p
    def tread(self, t):
        """Parado na água: em pé, as mãos remando para os lados e as pernas em pequenos coices."""
        p = Pose(self); f = t / 1.6; p.solto = 1.0; b = onda(f, .1); p.corpo(-9, 0, 2 * onda(f), .9 * b, 0); p.torax(-3 + 2 * b, 0, -2 * onda(f)); p.cabeca(11 - 2 * b)
        for l in LADOS:
            k = sinal(l); e = .5 + .5 * onda(f, .25 + .25 * k); p.fora[l] = .3 + .8 * e; p.pe(l, 1.6 * e, 1.0 + 4.6 * e, 1.5 - 3 * e, -48 + 40 * e, 16 * e); p.dedos(l, 14 * onda(f, .1 + .25 * k)); a = 2 * math.pi * f; p.ponto(l, (15.0 + 2.6 * math.cos(a), 22.5 + 1.3 * math.sin(2 * a), -6.5 + 3.4 * math.sin(a)), polo=(.6, -.3, 1)); p.cabo(l, (-.2, .25 * math.cos(a), -1), .8); p.leque(l, 7)
        return p

    # ---------------------------------------------------------------- briga
    def guarda(self, p, w=1.0, arma=1.0):
        """Joelhos dobrados, a mão da arma à frente e a outra aberta, pronta."""
        p.corpo(-4 * w, 0, 0, -1.9 * w, 0); p.torax(-7 * w, 9 * w); p.cabeca(9 * w, -7 * w)
        for l in LADOS: p.fora[l] += .34 * w; p.pe(l, 1.2 * w, 0, (-1.7 if l == "_e" else 1.5) * w, 0, 7 * w)
        p.ponto("_d", self.GD, w, polo=(.8, -.5, 1)); p.cabo("_d", (-.12, .82, -.6), w); p.ponto("_e", self.GE, w, polo=(.9, -.5, 1)); p.cabo("_e", (-.35, .75, -.5), w * .8); p.punho("_d", w * arma); return p.punho("_e", .35 * w)
    GD, GE = (10.6, 25.0, -10.6), (10.2, 24.0, -9.8)
    def ready(self, t): p = Pose(self); self.guarda(p); r = onda(t / 2); p.corpo(0, 0, 0, .3 * r, 0, .5 * onda(t / 2, .3)); p.torax(1.2 * r); p.cabeca(-1.0 * r); p.ponto("_d", np.array(self.GD) + (0, .7 * onda(t / 2, .12), 0)); return p.ponto("_e", np.array(self.GE) + (0, .6 * onda(t / 2, .3), 0))
    def sai(self, t, dur, a=.12): """O peso do golpe: entra da guarda e volta a ela."""; return suave(t / a) * suave((dur - t) / .22)
    def slash(self, t):
        """Corte de fora para dentro, na altura da barriga: o tronco arma para a direita e a lâmina varre a frente atrás do pulso. Passa pela frente em 0,30 s."""
        p = Pose(self); self.guarda(p); g = K(t, (0, 0), (.2, -1), (.3, .15), (.42, 1), (.54, 1.05), (.8, 0)); c = K(t, (0, 0), (.2, -.5), (.32, 1), (.5, .8), (.8, 0)); p.corpo(-3 * c, 8 * g, 0, -.6 * c, -1.8 * c); p.torax(-3 * c, 20 * g, -3 * g); p.cabeca(2 * c, -21 * g, 2 * g); p.boca(14 * morro(t, .18, .5)); p.pe("_e", 0, 1.4 * morro(t, .1, .28), -2.2 * suave((t - .1) / .18) * suave((.8 - t) / .2))
        p.ponto("_d", K(t, (0, self.GD), (.1, (14.5, 28, -5.5)), (.2, (17.6, 30.5, -.4)), (.26, (16.0, 29.5, -9.0)), (.31, (9.0, 28.0, -15.6)), (.37, (.5, 26.6, -15.0)), (.44, (-4.0, 25.4, -11.0)), (.54, (-4.4, 24.8, -9.6)), (.68, (4.5, 24.6, -11.0)), (.8, self.GD)), polo=K(t, (0, (.8, -.5, 1)), (.2, (.5, -.7, 1)), (.33, (1, .1, .6)), (.45, (1, .35, .1)), (.56, (1, .2, .3)), (.8, (.8, -.5, 1))))
        p.cabo("_d", K(t, (0, (-.12, .82, -.6)), (.1, (.35, .75, .2)), (.2, (.72, .42, .62)), (.26, (1.0, .15, .1)), (.31, (.8, .04, -.75)), (.37, (-.15, 0, -1)), (.44, (-.95, .02, -.35)), (.54, (-.98, .1, .1)), (.66, (-.6, .6, -.5)), (.8, (-.12, .82, -.6))))
        p.ponto("_e", K(t, (0, self.GE), (.2, (8.6, 25.5, -11.0)), (.34, (13.0, 24.0, -3.0)), (.5, (13.4, 23.6, -1.0)), (.8, self.GE))); return p
    def backslash(self, t):
        """A volta: de dentro para fora, com as costas da mão à frente. Passa pela frente em 0,30 s."""
        p = Pose(self); self.guarda(p); g = K(t, (0, 0), (.2, 1), (.3, .1), (.42, -1), (.54, -1), (.8, 0)); c = K(t, (0, 0), (.2, -.4), (.32, 1), (.5, .7), (.8, 0)); p.corpo(-3 * c, 7 * g, 0, -.5 * c, -1.6 * c); p.torax(-3 * c, 19 * g, 3 * g); p.cabeca(2 * c, -19 * g, -2 * g); p.boca(14 * morro(t, .18, .5)); p.pe("_d", 0, 1.4 * morro(t, .1, .28), -2.6 * suave((t - .1) / .18) * suave((.8 - t) / .2))
        p.ponto("_d", K(t, (0, self.GD), (.1, (3.5, 27, -11.5)), (.2, (-3.8, 30.2, -9.4)), (.26, (-1.6, 29.6, -14.0)), (.31, (6.5, 28.4, -16.2)), (.37, (15.4, 27.4, -11.6)), (.44, (19.4, 26.6, -3.6)), (.54, (19.0, 26.0, -1.6)), (.68, (14.6, 25.0, -8.0)), (.8, self.GD)), polo=K(t, (0, (.8, -.5, 1)), (.2, (1, .25, .1)), (.31, (1, -.2, .5)), (.42, (.4, -.7, 1)), (.8, (.8, -.5, 1))))
        p.cabo("_d", K(t, (0, (-.12, .82, -.6)), (.1, (-.6, .6, -.4)), (.2, (-.92, .35, .25)), (.26, (-1.0, .15, -.3)), (.31, (-.45, .05, -.95)), (.37, (.55, .02, -.85)), (.44, (1.0, .05, .05)), (.54, (.95, .1, .35)), (.68, (.5, .6, -.3)), (.8, (-.12, .82, -.6))))
        p.ponto("_e", K(t, (0, self.GE), (.2, (13.0, 25.0, -5.0)), (.34, (9.0, 24.0, -12.0)), (.5, (9.0, 23.6, -12.0)), (.8, self.GE))); return p
    def chop(self, t):
        """Machadada: ergue por cima da cabeça, se estica e desce com o corpo todo. Bate em 0,50 s."""
        p = Pose(self); self.guarda(p); a = K(t, (0, 0), (.3, 1), (.4, 1), (.5, 0)); c = K(t, (.38, 0), (.5, 1), (.72, .95), (1.15, 0)); i = baque(t, .5) * suave((1.15 - t) / .3)
        p.corpo(7 * a - 13 * c, 0, 0, 1.5 * a - 2.3 * c - .4 * i, .8 * a - 2.0 * c); p.torax(12 * a - 14 * c + 2 * i, -9 * a - 6 * c); p.cabeca(-9 * a + 19 * c + 2 * i, 7 * a + 4 * c); p.boca(17 * morro(t, .3, .75)); p.pe("_e", 0, 2.2 * morro(t, .24, .48), -2.8 * suave((t - .24) / .22) * suave((1.15 - t) / .3))
        p.ponto("_d", K(t, (0, self.GD), (.14, (13.6, 32.0, -9.0)), (.3, (11.4, 48.5, 1.6)), (.39, (11.0, 49.0, 2.6)), (.44, (9.6, 45.0, -9.5)), (.5, (7.0, 29.6, -16.4)), (.56, (6.6, 26.4, -15.6)), (.74, (6.8, 26.2, -15.0)), (1.15, self.GD)), polo=K(t, (0, (.8, -.5, 1)), (.3, (1, .2, -.35)), (.42, (1, .1, -.1)), (.5, (1, -.5, .5)), (1.15, (.8, -.5, 1))))
        p.cabo("_d", K(t, (0, (-.12, .82, -.6)), (.14, (.1, .95, -.1)), (.3, (0, .15, 1)), (.39, (0, -.1, 1)), (.44, (-.05, .95, .2)), (.5, (-.1, .1, -1)), (.56, (-.1, -.22, -1)), (.74, (-.1, -.1, -1)), (1.15, (-.12, .82, -.6))), 1, "mundo")
        p.ponto("_e", K(t, (0, self.GE), (.3, (11.6, 30.0, -11.4)), (.5, (12.6, 22.6, -1.5)), (.74, (12.6, 22.8, -1.8)), (1.15, self.GE))); return p
    def punch(self, t, l):
        """Soco direto, com o peso do quadril. O braço se estica em 0,25 s."""
        p = Pose(self); self.guarda(p, 1, 0); s = sinal(l); o = "_e" if l == "_d" else "_d"; c = K(t, (0, 0), (.14, -.6), (.25, 1), (.33, .95), (.6, 0)); G = self.GD if l == "_d" else self.GE; p.punho("_d", 1, None, 1); p.punho("_e", .65, None, 1); m = suave((t - .1) / .14) * suave((.5 - t) / .16)
        p.corpo(-3 * c, 9 * s * c, 0, -.5 * c, -1.4 * c); p.torax(-3 * c, 19 * s * c); p.cabeca(3 * c, -19 * s * c); p.boca(10 * morro(t, .14, .42)); p.pe(o, 0, 1.2 * morro(t, .06, .24), -2.0 * suave((t - .06) / .16) * suave((.6 - t) / .2))
        p.ponto(l, K(t, (0, G), (.14, (12.6, 27.0, -1.0)), (.25, (3.6, 32.6, -17.6)), (.32, (3.4, 32.4, -17.4)), (.46, (9.0, 28.0, -12.6)), (.6, G)), polo=K(t, (0, (.8, -.5, 1)), (.14, (.7, -1, .5)), (.25, (.6, -1, 0)), (.36, (.6, -1, .1)), (.6, (.8, -.5, 1)))); p.ponto(l, (1.6, 32.2, -26), m, "mundo"); p.cabo(l, K(t, (0, (-.12, .82, -.6)), (.14, (-.2, .9, -.4)), (.25, (-.9, .45, -.1)), (.6, (-.12, .82, -.6)))); H = self.GE if o == "_e" else self.GD
        p.ponto(o, K(t, (0, H), (.14, (8.4, 27.5, -11.4)), (.27, (10.4, 26.6, -4.0)), (.6, H))); return p
    def agacha(self, p, w, desce=6.6):
        """A agachada de sapo: quadril no calcanhar, joelhos bem abertos."""
        p.corpo(0, 0, 0, -desce * w, .9 * w)
        for l in LADOS: p.fora[l] += 1.05 * w; p.pe(l, 2.2 * w, 0, -.6 * w, 0, 20 * w)
        return p
    def leap(self, t):
        """O salto: encolhe até o chão (0,30 s), estica as pernas de uma vez e, no ar, junta as mãos por cima da cabeça para cair batendo."""
        p = Pose(self); c = K(t, (0, 0), (.2, 1), (.25, 1), (.33, 0)); v = suave((t - .25) / .12); r = suave((t - .5) / .3); p.solto = v; self.agacha(p, c, 7.4)
        p.corpo(-20 * c + v * (-40 + 28 * r), 0, 0, 0, 0); p.torax(-14 * c + v * (6 + 6 * r)); p.cabeca(27 * c + v * (30 - 18 * r)); p.boca(20 * r)
        for l in LADOS:
            p.fora[l] += v * (.1 + .7 * r); p.pe(l, v * 1.8 * r, v * (-.5 + 7.6 * r), v * (1.6 - 3.0 * r), v * (-72 + 50 * r), 14 * v * r); p.dedos(l, 8 * v * (1 - r)); p.punho(l, 1 if l == "_d" else .3 + .7 * r)
            p.ponto(l, K(t, (0, (10.4, 24, -9.5)), (.2, (9.6, 22.8, -10.0)), (.26, (10.6, 22.4, -7.6)), (.36, (15.2, 25.0, 9.6)), (.5, (15.4, 27.0, 9.0)), (.66, (17.2, 38.6, -4.0)), (.82, (8.6, 48.4, -3.2)), (.9, (8.2, 48.8, -2.6))), polo=K(t, (0, (.8, -.5, 1)), (.3, (.6, .1, .8)), (.5, (.7, .2, .5)), (.66, (.8, -.2, .6)), (.82, (1, .2, -.2)))); p.cabo(l, K(t, (0, (-.12, .82, -.6)), (.26, (-.2, .3, -1)), (.4, (0, -.6, -.7)), (.6, (.2, .8, -.4)), (.82, (0, .3, 1))))
        return p
    def land(self, t):
        """Cai batendo: as mãos descem juntas no instante em que os pés tocam (0,10 s), o corpo afunda e se ergue."""
        p = Pose(self); d = K(t, (0, .25), (.1, 1), (.3, .9), (.75, 0)); i = baque(t, .1) * suave((.75 - t) / .3); g = suave((t - .32) / .43); self.agacha(p, d * (1 - g), 6.6); self.guarda(p, g); p.corpo(-16 * d, 0, 0, -.4 * i); p.torax(-18 * d + 2 * i); p.cabeca(26 * d + 2 * i); p.boca(20 * (1 - suave((t - .2) / .3)))
        for l in LADOS: G = self.GD if l == "_d" else self.GE; p.punho(l, (1 - g) * (1 if l == "_d" else .8)); p.ponto(l, K(t, (0, (8.2, 48.8, -2.6)), (.05, (8.0, 43, -12.0)), (.1, (7.0, 27.0, -16.6)), (.16, (6.8, 23.6, -15.4)), (.34, (7.0, 23.4, -14.8)), (.75, G)), polo=K(t, (0, (1, .2, -.2)), (.1, (1, -.3, .5)), (.75, (.8, -.5, 1)))); p.cabo(l, K(t, (0, (0, .3, 1)), (.05, (0, 1, 0)), (.1, (0, .16, -1)), (.34, (0, .16, -1)), (.75, (-.12, .82, -.6))), 1, "mundo")
        return p
    def hop_back(self, t):
        """O pulinho para trás: encolhe, empurra com os dois pés e cai com o tronco à frente."""
        p = Pose(self); self.guarda(p, 1, 1); c = K(t, (0, 0), (.09, 1), (.18, 0), (.4, 0), (.47, 1), (.6, 0)); a = morro(t, .12, .45); p.corpo(-9 * a, 0, 0, -2.6 * c + .6 * a, 0); p.torax(-6 * a - 5 * c); p.cabeca(9 * a + 4 * c)
        for l in LADOS: k = sinal(l); p.fora[l] += .4 * c + .3 * a; p.pe(l, .6 * a, (4.0 + .6 * k) * a, (-3.4 + .8 * k) * a, 16 * a); p.dedos(l, -20 * a); p.ponto(l, (15.6, 28.5, -6.5), .8 * a)
        return p

    # ---------------------------------------------------------------- arco
    def mira(self, p, t, puxa, w=1.0):
        """O arco na mão direita, em pé; a esquerda encosta na corda e a traz até o rosto. O tronco vira de lado e a cabeça continua no alvo."""
        k = 14 + 26 * puxa; p.corpo(0, 8 * w, 0, -1.2 * w); p.torax(-2 * w, k * w); p.cabeca(2 * w, -(k + 6) * w, 2 * puxa * w)
        for l in LADOS: p.fora[l] += .24 * w; p.pe(l, 1.2 * w, 0, (2.2 if l == "_e" else -2.2) * w, 0, 10 * w)
        p.ponto("_d", (4.6, 33.4, -17.6), w, "mundo", polo=(1, -.5, .6)); p.cabo("_d", (0, 1, -.04), w, "mundo"); p.punho("_d", w); p.ponto("_e", np.array((-1.6, 33.6, -13.6)) * (1 - puxa) + np.array((5.0, 34.6, -5.4)) * puxa, w, "mundo", polo=np.array((.5, -.9, 0)) * (1 - puxa) + np.array((.8, .28, -.6)) * puxa); p.cabo("_e", (-.2, 1, -.1), w, "mundo"); return p.punho("_e", .8 * w)
    def aim(self, t): p = Pose(self); w = suave(t / .28); self.guarda(p, 1 - w); self.mira(p, t, suave((t - .32) / .6), w); f = .25 * onda(t * 4) * suave((t - .9) / .1); return p.torax(0, 0, f)
    def shoot(self, t):
        """Solta a corda: a mão esquerda salta para trás e o arco pula na outra."""
        p = Pose(self); s = 1 - suave((t - .2) / .3); w = s; self.guarda(p, 1 - w); self.mira(p, 1, 1, w); i = baque(t, 0) * s; p.torax(3 * i, 0, 0); p.cabeca(-2 * i); return p.ponto("_e", (9.0, 34.0, -1.6), morro(t, -.06, .34) * .9, "mundo")

    # ---------------------------------------------------------------- a arma nas costas
    COSTAS = (8.6, 39.2, 5.4)
    def saca(self, p, u, w):
        """A mão direita atrás do ombro (u = 1) ou na guarda (u = 0)."""
        p.torax(3 * u, -13 * u, 4 * u); p.cabeca(0, 9 * u, -5 * u); p.ponto("_d", K(u, (0, self.GD), (.35, (15.0, 32.5, -8.0)), (.7, (15.6, 42.0, -2.0)), (1, self.COSTAS)), w, polo=K(u, (0, (.8, -.5, 1)), (.35, (1, -.3, .2)), (.7, (1, .1, -.4)), (1, (1, .3, -.6)))); return p.cabo("_d", K(u, (0, (-.12, .82, -.6)), (.5, (.2, .9, .2)), (1, (.5, -.3, .8))), w)
    def draw(self, t): """Saca: a mão chega ao cabo em 0,35 s."""; p = Pose(self); g = suave((t - .4) / .33); self.guarda(p, g, 0); u = K(t, (0, .0), (.17, .55), (.35, 1), (.4, 1), (.56, .5), (.72, 0)); p.punho("_d", suave((t - .27) / .1)); w = suave(t / .14); return self.saca(p, u, w)
    def stow(self, t): """Guarda: solta a arma nas costas em 0,40 s."""; p = Pose(self); g = 1 - suave((t - .1) / .4); self.guarda(p, g, 0); u = K(t, (0, 0), (.18, .5), (.36, 1), (.42, 1), (.62, .5), (.8, 0)); p.punho("_d", 1 - suave((t - .4) / .1)); return self.saca(p, u, 1 - suave((t - .58) / .25))

    # ---------------------------------------------------------------- a vida na vila
    def squat(self, t):
        """De cócoras, como todo sapo: as mãos no chão entre os pés."""
        p = Pose(self); r = onda(t / 4); self.agacha(p, 1, 9.6); p.corpo(-17, 0, 0, .25 * r, .8); p.torax(-15 + 1.5 * r); p.cabeca(29 - 1.2 * r, 4 * onda(t / 4, .2))
        for l in LADOS: p.ponto(l, (4.4, 8.6, -10.4), 1, "mundo", polo=(1, 0, .7)); p.cabo(l, (-1, .1, -.45), .9, "mundo"); p.leque(l, 10, -5)
        return p
    def vara(self, p):
        self.agacha(p, 1, 9.0); p.corpo(-8, 0, 0, 0, .6); p.torax(-8); p.cabeca(9); p.ponto("_e", (8.4, 13.8, -6.4), 1, "mundo", polo=(1, .1, .8)); p.cabo("_e", (-.9, .1, -.5), .8, "mundo"); p.leque("_e", 5, 14); return p.punho("_d", 1)
    VD, VC = (8.0, 24.0, -13.0), (-.18, .62, -.8)
    def fish(self, t): p = Pose(self); self.vara(p); r = onda(t / 4); p.torax(1.4 * r); p.cabeca(-3 * morro(t, 2.4, 3.2), 5 * onda(t / 4, .15)); p.ponto("_d", np.array(self.VD) + (0, .5 * onda(t / 4, .1), 0)); return p.cabo("_d", np.array(self.VC) + (0, .05 * onda(t / 4, .2), 0))
    def cast(self, t):
        """Lança a linha: leva a vara atrás do ombro e a estala para a frente (0,50 s)."""
        p = Pose(self); self.vara(p); a = K(t, (0, 0), (.32, 1), (.38, 1), (.5, -.35), (.7, -.1), (1, 0)); p.corpo(4 * a, 0, 0, .8 * abs(a)); p.torax(9 * a, -10 * max(a, 0)); p.cabeca(-6 * a, 7 * max(a, 0)); p.ponto("_d", K(t, (0, self.VD), (.32, (12.6, 37.5, -4.0)), (.38, (12.6, 38.0, -3.2)), (.5, (8.4, 29.0, -16.0)), (.7, (8.0, 25.0, -14.0)), (1, self.VD)), polo=K(t, (0, (.8, -.5, 1)), (.35, (1, -.4, .4)), (1, (.8, -.5, 1)))); return p.cabo("_d", K(t, (0, self.VC), (.32, (.1, .6, .8)), (.38, (.1, .5, .9)), (.5, (-.1, .15, -1)), (.7, (-.18, .5, -.9)), (1, self.VC)))
    def reel(self, t):
        """Fisga: puxa a vara para o alto com o corpo todo."""
        p = Pose(self); self.vara(p); a = K(t, (0, 0), (.1, -.25), (.3, 1), (.5, .85), (.9, 0)); p.corpo(9 * a, 0, 0, 3.2 * max(a, 0)); p.torax(11 * a); p.cabeca(-9 * a); p.boca(16 * morro(t, .18, .7)); p.ponto("_d", K(t, (0, self.VD), (.1, (8.0, 22.6, -14.0)), (.3, (9.4, 35.0, -11.0)), (.5, (9.4, 34.4, -11.0)), (.9, self.VD))); return p.cabo("_d", K(t, (0, self.VC), (.1, (-.18, .35, -1)), (.3, (-.05, 1, -.12)), (.5, (-.05, 1, -.2)), (.9, self.VC)))
    def offer(self, t):
        """Mostra o produto na palma, apresentando com a outra mão."""
        p = Pose(self); r = onda(t / 2); g = morro(t, .6, 1.9) + morro(t, 2.5, 3.6) * .7; p.corpo(-3, 0, 1.2 * onda(t / 4), -.7, 0, .5 * onda(t / 4)); p.torax(-3 + 1.2 * r, -5 + 3 * onda(t / 4, .1)); p.cabeca(3 + 2 * r, 4, 5 * onda(t / 4, .3)); p.boca(9 * max(0, onda(t * 3)) * (morro(t, .6, 1.8) + morro(t, 2.5, 3.5)))
        for l in LADOS: p.fora[l] = .3
        p.ponto("_d", (6.6, 24.6 + .5 * r, -13.0), polo=(.8, -.6, .8)); p.cabo("_d", (1, .12, .1)); p.leque("_d", 5, 7); p.ponto("_e", K(t, (0, (12.0, 22, -6)), (.8, (10.0, 26.0, -11.0)), (1.3, (14.6, 25.4, -9.0)), (1.9, (12.0, 22, -6)), (2.6, (11.0, 26.6, -10.6)), (3.2, (13.8, 24.6, -9.0)), (4, (12.0, 22, -6))), polo=(.8, -.5, 1)); p.cabo("_e", (.5 * g, .5, -.7), .9); return p.leque("_e", 5, 8 - 8 * g)
    def gossip(self, t):
        """Conta um segredo: inclinado, a mão ao lado da boca."""
        p = Pose(self); r = onda(t / 1.5); p.corpo(-6, 0, -4, -1.0, 0, .9); p.torax(-9 + 1.5 * r, 8, -5); p.cabeca(8 + 2 * onda(t / 1.5, .2), 10 + 5 * onda(t / 3), -6); p.boca(12 * max(0, onda(t * 3.33)) * (.5 + .5 * onda(t / 3, .1)) + 2)
        for l in LADOS: p.fora[l] = .3
        p.ponto("_e", (10.8, 34.2 + .4 * r, -12.6), polo=(.9, -.8, .3)); p.cabo("_e", (-.35, .3, -.9)); p.leque("_e", 3, 5); p.ponto("_d", (9.6, 23.5 + 1.2 * onda(t / 1.5, .3), -9.6 - 1.0 * r)); p.cabo("_d", (.3, .7, -.6), .9); return p.leque("_d", 5, 8)
    def wave(self, t):
        """Acena para o freguês."""
        p = Pose(self); w = suave(t / .3) * suave((1.4 - t) / .35); a = onda(t / .36) * w; p.corpo(0, 0, 2 * w, -.4); p.torax(2 * w, -4 * w, 5 * w); p.cabeca(-3 * w, 0, -5 * w); p.boca(13 * morro(t, .3, 1.1))
        for l in LADOS: p.balanca(l, 0, 1.5, 3)
        p.ponto("_d", (17.2 + 2.0 * a, 40.6, -5.0), w, polo=(.8, -1, .3)); p.cabo("_d", (-1, .15 - .3 * a, -.1), w); return p.leque("_d", 9 * w, -5 * w)
    def point(self, t):
        """Dedura: o braço esticado, o dedo no culpado, a outra mão na cintura, e a boca não para."""
        p = Pose(self); w = suave(t / .22) * suave((1.5 - t) / .3); j = onda(t / .3) * w * suave((t - .25) / .1); p.corpo(-3 * w, 4 * w, 0, -.5, -.8 * w); p.torax(-5 * w + 1.5 * j, 14 * w); p.cabeca(5 * w + 3 * j, -16 * w); p.boca(w * (8 + 14 * max(0, onda(t / .3, .2))))
        for l in LADOS: p.balanca(l, 0, 1.5, 3); p.fora[l] = .3
        p.ponto("_d", (4.4, 33.4 + .8 * j, -17.8 - .7 * j), w, polo=(1, -.6, .5)); p.cabo("_d", (-.7, .7, -.1), w); q = -w
        for i in (0, 1): p.soma(f"dedo{i}_d", 0, 0, 40 * q); p.soma(f"ponta{i}_d", 0, 0, 78 * q)
        p.soma("dedo2_d", 14 * w); p.soma("dedo3_d", -14 * w, 0, -10 * w); p.soma("ponta3_d", -40 * w); p.ponto("_e", (9.4, 20.4, -2.2), w, polo=(1, -.1, .8)); return p.cabo("_e", (-.6, -.3, -.8), w * .8)
    def refuse(self, t):
        """Não vende: vira o rosto de um lado para o outro e abana a mão."""
        p = Pose(self); w = suave(t / .25) * suave((1.6 - t) / .3); n = onda(t / .5) * w; p.corpo(0, 0, 0, -.4, .5 * w); p.torax(4 * w, 5 * n); p.cabeca(4 * w, 24 * n); p.boca(4 * w)
        for l in LADOS: p.balanca(l, 0, 1.5, 3); p.ponto(l, (7.4 + 5.4 * (.5 + .5 * onda(t / .5, .15)), 28.0, -13.4), w, polo=(1, -.5, .6)); p.cabo(l, (-.35, 1, -.1), w); p.leque(l, 6 * w, -6 * w)
        return p
    def eat(self, t):
        """A língua estala no peixe (0,30 s), volta com ele e o papo o engole."""
        p = Pose(self); m = K(t, (0, 0), (.16, 1), (.46, 1), (.55, 0)); e = K(t, (.18, 0), (.28, 1), (.36, 1), (.48, 0)); g = morro(t, .56, .86) + .7 * morro(t, .84, 1.08); p.corpo(-3 * m, 0, 0, -.5, -.9 * m + .6 * e); p.torax(-6 * m + 5 * g); p.cabeca(4 * m + 9 * g); p.boca(30 * m); p.soma("lingua1", 29 * m, 0, 0, 0, .5 * m, -1.2 * m)
        for i in range(5): p.soma(f"lingua{i + 1}", (-.8 if i else 0) * e, 0, 0, 0, 0, -(4.2 if i else 2.4) * e)
        for l in LADOS: p.balanca(l, -10 * m + 8 * g, 4 + 9 * m, 14 * m + 10 * g); p.leque(l, 6 * m); p.fora[l] = .3
        return p
    def croak(self, t):
        """Só a diferença: a cabeça sobe e o peito enche enquanto o papo incha (quem o incha é o jogo)."""
        p = Somada(self); a = L(t, (0, 0), (.25, 1), (.85, 1), (1.2, 0)); v = onda(t * 9) * morro(t, .2, 1.0); p.torax(3 * a + .5 * v); p.cabeca(5 * a + 1.2 * v); return p.boca(3 * morro(t, .2, .95) + .8 * v)
    def flinch(self, t):
        """Se encolhe: os olhos e a cabeça descem para o peito e os ombros sobem."""
        a = K(t, (0, 0), (.08, 1), (.2, .8), (.5, 0)); b = K(t, (0, 0), (.12, 1), (.26, .6), (.5, 0)); p = Somada(self); p.corpo(5 * a, 0, 3 * a, 0, 0); p.torax(-9 * a, 9 * b, 3 * a); p.soma("pescoco", 0, 0, 0, 0, -1.7 * a, 0); p.cabeca(3 * a, -12 * b, 8 * b); p.boca(17 * a)
        for l in LADOS: k = sinal(l); p.soma("braco" + l, 13 * a + 6 * k * b, 0, k * 13 * a, 0, .7 * a, 0); p.soma("antebraco" + l, 26 * a)
        return p
    def death(self, t):
        """Tomba de costas, duro, com as pernas para o alto; elas caem abertas e a língua escapa da boca."""
        p = Pose(self); a = suave(t / .16); c = min(1.0, max(0.0, (t - .1) / .4)) ** 1.8; i = baque(t, .5); f = suave((t - .55) / .3); p.solto = suave((t - .12) / .2); p.corpo(8 * a + 80 * c + 2.0 * i, 0, 3 * a * (1 - c)); p.torax(6 * a * (1 - c) + 2 * i, 0, 3 * c); p.cabeca(9 * a * (1 - c) - 10 * c + 5 * i, 16 * f, 3 * c); p.boca(22 * a + 4 * i)
        for l in LADOS:
            k = sinal(l); p.fora[l] = .2 + .9 * f; p.pe(l, (1.5 + 3.4 * f) * c, (5.0 + .8 * k) * c - 1.6 * f, -5.5 * c + 3.4 * f, (-24 - 14 * f) * c, 22 * c); p.dedos(l, 10 * i - 12 * f); p.balanca(l, 34 * a * (1 - c) + 5 * c, (30 * a + 40 * c + 6 * k * f), 24 * a * (1 - .6 * c)); p.leque(l, 8 * c, 10 * f)
        p.soma("lingua1", 16 * f, 26 * f, 0, 0, .4 * a, -3.4 * f)
        for j in range(2, 6): p.soma(f"lingua{j}", -13 * f, 15 * f, 0, 0, 0, -1.7 * f)
        chao = min(p.baixo(o) for o in ("quadril", "barriga", "peito", "cabeca", "mao_d", "mao_e", "antebraco_d", "antebraco_e", "ponta0_d", "ponta0_e", "ponta1_d", "ponta1_e")); P = 1.8 * a * (1 - c); return p.corpo(py=-P - (chao - .05) * c + .8 * max(0.0, i) * c)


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
            for o, v in (f(t).resolve(), setattr(b, "chao", True))[0].items(): q = bones.setdefault(o, dict(rotation=[], position=[])); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
        limpo = {}
        for o, cs in bones.items():
            for c, ks in cs.items():
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.25, position=.03)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__":
    a, p = montar(Modelo()); print(p, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
