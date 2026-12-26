"""
As animações do Chupacabra. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5:
graus, x+ levanta o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

As quatro patas têm alvos, resolvidos por cinemática inversa: enquanto carregam o corpo, ficam presas no chão. `walk`, `stalk` e `run` são tocados pela
distância andada (`passada`, unidades por volta). Os tempos dos golpes são os do ChupacabraEntity (20 ticks = 1 s).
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


FRENTE, TRAS = ("braco", "ante", "mao", "dedos"), ("coxa", "canela", "tarso", "pe")


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {(m, l): np.zeros(5) for m in ("mao", "pe") for l in LADOS}; self.preso = {k: 0.0 for k in self.alvo}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def costas(self, x=0, y=0, z=0): """Dobra o dorso: x+ arqueia para cima na frente."""; self.soma("ventre", x * .5, y * .5, z * .5); return self.soma("torax", x * .5, y * .5, z * .5)
    def cabeca(self, x=0, y=0, z=0): self.soma("pescoco", x * .35, y * .3, z * .2); self.soma("nuca", x * .25, y * .3, z * .3); return self.soma("cabeca", x * .4, y * .4, z * .5)
    def estica(self, x): """O pescoço desce ou sobe com a cabeça sempre no mesmo rumo."""; self.soma("pescoco", x * .6); self.soma("nuca", x * .4); return self.soma("cabeca", -x)
    def boca(self, a): return self.soma("queixo", -a)
    def orelhas(self, a, b=None): """a+ deita para trás."""; self.soma("orelha_d", a); return self.soma("orelha_e", a if b is None else b)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0):
        """x+ levanta a ponta; com `fase`, uma onda corre da garupa para a ponta."""
        for i, k in enumerate((.8, .9, 1.1, 1.2)): o = f"cauda{i + 1}"; self.soma(o, -x * k / 4, y * k / 4); fase is None or self.soma(o, -onda_x * k / 4 * onda(2 * fase, .1 * i), onda_y * k / 4 * onda(fase, .12 * i))
        return self
    def pata(self, m, l, dx=0, dy=0, dz=0, giro=0, canela=0, preso=0.0):
        """Desvio da pata a partir do lugar parado; `giro`: da pata (x- aponta os dedos para o chão); `canela`: do trecho logo acima dela (x- leva o alto para a frente); `preso`: quanto acompanha o corpo."""
        self.alvo[m, l] += (dx * sinal(l), dy, dz, giro, canela); self.preso[m, l] = max(self.preso[m, l], preso); return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def tamanho(self, o): return np.ones(3)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta para o lado `e`; n0: o eixo da dobradiça parada. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A, q = self.mundo(o1); A = self.mundo(self.b.m.PAI[o1])[0]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.5)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def baixo(self, o):
        """A menor altura das caixas deste osso."""
        A, V = self.mundo(o); return V[1] + (self.b.CANTOS[o] @ A[1]).min()
    def resolve(self):
        P = self.b.m.PIVO
        for (m, l), (dx, dy, dz, g, h) in self.alvo.items():
            os_, junta, base = (FRENTE, 1.0, "torax") if m == "mao" else (TRAS, -1.0, "corpo"); o1, o2, o3, o4 = (o + l for o in os_); A, V = self.mundo(base); w = self.preso[m, l]; M = parte(A, w); alvo = P[o4] + (dx, dy, dz); alvo = alvo * (1 - w) + (V + A @ (alvo - P[base])) * w
            for _ in range(4):          # nada entra no chão
                R3 = M @ rot(h, 0, 0); R = self.membro(o1, o2, o3, alvo + R3 @ (P[o3] - P[o4]), M @ np.array([.06 * sinal(l), 0, junta]), np.array([-junta if m == "pe" else 1.0, 0, 0]) * (1 if m == "mao" else -1)); self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ R3); self.setdefault(o4, [0.0] * 6)[:3] = euler(R3.T @ M @ rot(g, 0, 0)); y = min(self.baixo(o4), self.baixo(o3))
                if y > -.02: break
                alvo = alvo - (0, y, 0)
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.CANTOS = {}
        for c in m.cubos: self.CANTOS.setdefault(c["osso"], []).append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}
        self.AW, self.DW, self.AS, self.DS, self.AR, self.DR = 7.0, .62, 6.2, .68, 10.5, .36; self.passada = dict(walk=2 * self.AW / self.DW, stalk=2 * self.AS / self.DS, run=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), stalk=(self.stalk, 1.0, "loop"), run=(self.run, 1.0, "loop"), bite_r=(lambda t: self.bite(t, 1), .7, "once"), bite_l=(lambda t: self.bite(t, -1), .7, "once"), crouch=(self.crouch, .5, "hold"), leap=(self.leap, .5, "hold"),
                          air_bite=(self.air_bite, .5, "hold"), land=(self.land, .5, "once"), skid=(self.skid, 1.1, "once"), drink=(self.drink, 2.0, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 1.0, "hold"))
    def pose(self, n, t):
        if n == "flinch": self.chao = False; p = self.idle(0).resolve(); [p.soma(o, *v) for o, v in self.flinch(t).items()]; return p
        return self.LISTA[n][0](t).resolve()

    def idle(self, t):
        """Respira baixo, fareja o ar, olha para um lado e para o outro e a cauda não para."""
        p = Pose(self); f = t / 6; r = onda(2 * f); olha = L(t, (.5, 0), (1.0, 1), (1.9, 1), (2.4, 0)) - .85 * L(t, (3.5, 0), (4.0, 1), (4.8, 1), (5.3, 0)); fareja = L(t, (2.5, 0), (2.8, 1), (3.3, 1), (3.6, 0)); ff = math.sin(2 * math.pi * 4 * t) * fareja
        p.corpo(.5 * r, 0, .7 * onda(f), -.4 + .25 * r, 0, .3 * onda(f)); p.costas(-1.2 * onda(2 * f, .1)); p.cabeca(1.4 * onda(2 * f, .2) + 9 * fareja + 1.6 * ff, 24 * olha, -4 * olha); p.boca(-9 + 3 * onda(2 * f, .1) + 4 * fareja)
        p.orelhas(-10 * morro(t, 1.0, 1.25) - 6 * fareja, -10 * morro(t, 4.1, 4.35) - 6 * fareja); p.cauda(3 * r, 0, f, 26, 0); return p

    def passo(self, p, m, l, f, A, dur, alto, giro, k=2.4, dz=0.0):
        """Uma pata na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo, no ar volta por cima."""
        f %= 1
        if f < dur: z = A * (2 * f / dur - 1); s = max(0, f / dur - .72) / .28; p.pata(m, l, 0, 0, z + dz, giro * .5 * s, -k * z - 6 * s); return
        u = (f - dur) / (1 - dur); z = A * (1 - 2 * (u - .1 * math.sin(2 * math.pi * u))); s = math.sin(math.pi * u); p.pata(m, l, 0, alto * s ** 1.2, z + dz, giro * (.5 * (1 - u) + s) * (1 - u ** 4), -k * z - 6 * (1 - u) - (18 if m == "pe" else 10) * s)
    def walk(self, t):
        """Trote de lobo magro: patas em diagonal, o dorso ondula, a cabeça vai baixa e firme."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, "pe", l, f + d, self.AW, self.DW, 2.4, -34); self.passo(p, "mao", l, f + d - .44, self.AW, self.DW, 2.8, -48)
        a, b = onda(f, .05), onda(2 * f, .1); p.corpo(.8 * b, 2.8 * a, 1.8 * a, -1.0 + .4 * b, 0, .3 * a); p.costas(-1.0 * b, -5.2 * a, -2.6 * a); p.cabeca(1.4 * onda(2 * f, .3), 2.4 * a, .8 * a); p.boca(-6 + 2 * b); p.orelhas(3 * b); p.cauda(2 * b, 0, f, 30, 4); return p
    def stalk(self, t):
        """Espreita: barriga quase no chão, omoplatas para o alto, focinho esticado e parado, uma pata de cada vez."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, "pe", l, f + d, self.AS, self.DS, 1.7, -24, 2.2, -1.2); self.passo(p, "mao", l, f + d - .27, self.AS, self.DS, 2.0, -40, 2.0, -1.0)
        a, b = onda(f, .05), onda(2 * f, .1); p.corpo(-4 + .5 * b, 3.4 * a, 2.0 * a, -5.4 + .3 * b, 0, .4 * a); p.costas(-3 - .5 * b, -6.4 * a, -3 * a); p.estica(-9); p.cabeca(15 - .5 * b, 3.0 * a, 1.0 * a); p.boca(-15); p.orelhas(20); p.cauda(10, 0, f, 16, 0); return p
    def run(self, t):
        """Galope: o corpo se encolhe e se estica; as patas de trás passam por fora das da frente e empurram juntas."""
        p = Pose(self); f = t; A = self.AR
        for l, d in (("_d", 0), ("_e", .1)): self.passo(p, "mao", l, f - d, A, self.DR, 4.4, -64, 2.2, -1.5); self.passo(p, "pe", l, f - .5 + d * .8, A, self.DR, 3.6, -48, 2.6, -1.0)
        w, v = onda(f, .30), onda(f, .55); p.corpo(-9 * w, 1.6 * onda(f, .1), 0, -2.6 + 1.0 * onda(2 * f, .02), 0); p.costas(17 * w - 3); p.cabeca(-7 * w + 5, 0, 0); p.boca(3 + 5 * v); p.orelhas(24 + 5 * onda(f, .2)); p.cauda(14 + 14 * v, 0, f, 6, 10); return p

    def bite(self, t, s):
        """Recolhe a cabeça abrindo a boca, estica o pescoço num bote curto e fecha a mandíbula (0,35 s); depois arranca, sacudindo a cabeça."""
        p = Pose(self); a = K(t, (0, 0), (.2, 1), (.26, .9), (.35, 0), (.7, 0)); b = K(t, (.22, 0), (.35, 1), (.46, .95), (.7, 0)); boca = K(t, (0, -5), (.2, 26), (.31, 34), (.35, -21), (.5, -21), (.7, -5)); puxa = morro(t, .36, .7); i = baque(t, .35, .8)
        p.corpo(3 * a - 3 * b, 0, 0, -1.3 * a - .7 * b, 2.6 * a - 4.6 * b); p.costas(5 * a - 4 * b, -s * 3 * a + s * 4 * b); p.estica(22 * a - 9 * b); p.cabeca(9 * a - 3 * b + 9 * puxa + 2 * i, s * (12 * a - 7 * b) + s * 11 * puxa * math.sin((t - .36) * 26), s * (15 * b * (1 - puxa) - 5 * a)); p.boca(boca); p.orelhas(26 * max(a, b)); p.cauda(10 * a + 14 * b, 0, t, 0, 0)
        for l in LADOS: q = 1 if sinal(l) == s else -1; p.pata("mao", l, .5 * b, 0, -.5 * b * (1 + q), 0, 5 * a - 7 * b); p.pata("pe", l, 0, 0, .3 * q * b, -5 * b, 4 * a - 9 * b)
        return p
    def crouch(self, t):
        """Arma o bote (0,5 s): encolhe para trás com o peito no chão e a garupa alta; nos últimos instantes a garupa treme."""
        p = Pose(self); a = K(t, (0, 0), (.24, .95), (.5, 1.0)); tr = math.sin(t * 60) * L(t, (.2, 0), (.35, 1))
        p.corpo(-11 * a, 2.2 * tr * a, 0, -5.2 * a, 4.6 * a, .25 * tr); p.costas(-3 * a, -2.2 * tr * a); p.estica(4 * a); p.cabeca(17 * a); p.boca(-5 + 11 * a); p.orelhas(28 * a); p.cauda(26 * a, 4 * tr)
        for l in LADOS: p.pata("mao", l, .7 * a, 0, -1.6 * a, 0, 17 * a); p.pata("pe", l, .5 * a, 0, -.4 * a, 0, -13 * a)
        return p
    def leap(self, t):
        """No ar: esticado como uma flecha, garras para a frente e boca escancarada."""
        p = Pose(self); a = suave(t / .22); q = suave((t - .25) / .25); p.corpo(5 * a - 3 * q, 0, 0, 1.5 * a - .5 * q, 0); p.costas(4 * a - 7 * q); p.estica(-7 * a); p.cabeca(12 * a); p.boca(29 * a); p.orelhas(32 * a); p.cauda(-14 * a + 18 * q)
        for l in LADOS: s = sinal(l); p.pata("mao", l, -.8 * a, (10.5 - 1.5 * q) * a, (-8.5 + .7 * s) * a, 18 * a, (-46 + 8 * q) * a, a); p.pata("pe", l, 0, (4.6 - q) * a, (12.5 + .8 * s - 5 * q) * a, -70 * a + 26 * q, -52 * a + 26 * q, a)
        return p
    def air_bite(self, t):
        """Acertou: agarra com as duas mãos, crava os dentes (0,1 s) e sacode, pendurado na vítima."""
        p = Pose(self); a = 1.0; b = L(t, (0, 0), (.1, 1), (.5, 1)); sac = math.sin((t - .1) * 30) * morro(t, .1, .5); p.corpo(5 - 9 * b, 0, 3 * sac, 1.2); p.costas(-3 - 5 * b, 5 * sac); p.estica(-7 - 5 * b); p.cabeca(12 - 14 * b, 16 * sac, 11 * sac); p.boca(29 - 45 * b); p.orelhas(32); p.cauda(4 + 12 * b, -14 * sac)
        for l in LADOS: s = sinal(l); p.pata("mao", l, -.8 - 1.2 * b, 9 + 1.5 * b, -7.8 + .7 * s + 1.4 * b, 18 - 40 * b, -38 - 18 * b, a); p.pata("pe", l, 0, 3.6 + b, 7.5 + .8 * s - 7 * b, -44 + 20 * b, -26 + 14 * b, a)
        return p
    def land(self, t):
        """Cai com as mãos primeiro, afunda e já se levanta."""
        p = Pose(self); b = K(t, (0, .7), (.08, 1.05), (.22, .75), (.5, 0)); i = baque(t, .05); p.corpo(-9 * b + 1.5 * i, 0, 0, -4.2 * b - .4 * i, -.8 * b); p.costas(-3 * b); p.cabeca(17 * b + 2 * i); p.boca(-6 + 5 * b); p.orelhas(20 * b); p.cauda(20 * b)
        for l in LADOS: p.pata("mao", l, .8 * b, 0, -2.2 * b, 0, 14 * b); p.pata("pe", l, .4 * b, 0, -1.5 * b, 0, -8 * b)
        return p
    def skid(self, t):
        """Errou o bote: freia com as quatro patas à frente do corpo, desliza de lado, tropeça e sacode a cabeça até se aprumar (1 s)."""
        p = Pose(self); b = K(t, (0, .7), (.1, 1.05), (.45, .95), (.75, .35), (1.1, 0)); g = K(t, (0, 0), (.2, 1), (.5, 1), (.85, 0), (1.1, 0)); sac = math.sin((t - .5) * 27) * morro(t, .5, 1.0); i = baque(t, .08)
        p.corpo(5 * b + i, 13 * g, 7 * g, -5.4 * b, 3.4 * b); p.costas(-8 * b, 8 * g, -3 * g); p.estica(5 * b); p.cabeca(-9 * b - 5 * morro(t, .45, 1.05), -20 * g + 19 * sac, 13 * sac); p.boca(-5 + 19 * b + 5 * abs(sac)); p.orelhas(26 * b + 8 * sac, 26 * b - 8 * sac); p.cauda(20 * b, -34 * g)
        for l in LADOS: s = sinal(l); p.pata("mao", l, 1.3 * b, 0, (-5.6 + 1.3 * s) * b, 5 * b, 27 * b); p.pata("pe", l, 1.4 * b, 0, (-3.0 + 1.0 * s) * b, 4 * b, 9 * b)
        return p
    def drink(self, t):
        """Bebe da presa caída (2 s): dobra os braços, enfia o focinho e suga em goles que sobem pelo pescoço; no fim ergue a cabeça e lambe os beiços."""
        p = Pose(self); a = K(t, (0, 0), (.3, 1), (1.55, 1), (1.9, 0), (2.0, 0)); g = math.sin((t - .3) * 2 * math.pi * 2.6) * L(t, (.25, 0), (.4, 1), (1.45, 1), (1.6, 0)); lamb = morro(t, 1.55, 2.0)
        p.corpo(-12 * a, 0, 0, -3.6 * a + .15 * g, -.6 * a); p.costas(-6 * a); p.soma("pescoco", -15 * a - 2.4 * g); p.soma("nuca", -4 * a + 3.0 * g); p.soma("cabeca", 17 * a - 1.5 * g + 12 * lamb, 5 * onda(t / 1.3) * a, 4 * onda(t / 1.3, .2) * a); p.boca(-6 + 7 * a + 7 * g + 9 * lamb * math.sin(t * 24) ** 2); p.orelhas(18 * a - 6 * morro(t, .8, 1.0), 18 * a); p.cauda(16 * a, 0, t / 2, 30, 5)
        for l in LADOS: s = sinal(l); p.pata("mao", l, 1.6 * a, 0, (-1.6 + .9 * s) * a, 0, 16 * a); p.pata("pe", l, .5 * a, 0, .5 * s * a, 0, -5 * a)
        return p
    def tranco(self, t):
        """Leva o tranco: o corpo todo é jogado, as patas perdem o chão, a boca escancara e a cauda chicoteia atrás; dura o empurrão inteiro."""
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.25, .78), (.5, 0)); b = K(t, (0, 0), (.13, 1), (.29, .72), (.5, 0)); p.corpo(7 * a, 0, 6 * a, .8 * a, 1.8 * a); p.costas(-9 * a, 12 * a, 4 * a); p.cabeca(18 * b, -24 * b, 14 * b); p.boca(28 * a); p.orelhas(38 * a, 28 * a); p.cauda(18 * b, 32 * b)
        for l in LADOS: s = sinal(l); p.pata("mao", l, 1.2 * a, (5.2 + 1.6 * s) * a, (-4.0 + 1.6 * s) * a, 20 * a, -30 * a, 1); p.pata("pe", l, .4 * a, (2.6 - 1.0 * s) * a, (3.2 + 1.6 * s) * a, -26 * a, -18 * a, 1)
        return p
    def flinch(self, t):
        """Só a diferença entre o tranco e ele parado: o jogo a soma ao que ele estiver fazendo, sem salto no primeiro quadro."""
        self.chao = False; p, q = self.tranco(t).resolve(), self.tranco(0).resolve(); r = Somada(self)
        for o, v in p.items(): d = [a - b for a, b in zip(v, q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def death(self, t):
        """As patas cedem, ele tomba de lado e se encolhe, com a boca aberta e a cauda mole."""
        p = Pose(self); a = suave(t / .28); c = min(1.0, max(0.0, (t - .14) / .44)) ** 2; e = suave((t - .5) / .4); i = baque(t, .58); p.corpo(-3 * a * (1 - c), 0, 98 * c + 2.5 * i); p.costas(5 * a - 14 * c, 5 * c, 2 * c); p.cabeca(12 * a - 20 * c, 13 * c - 3 * i, 4 * c); p.boca(20 * a - 4 * c); p.orelhas(26 * a - 8 * c); p.cauda(10 * a - 6 * c, -34 * c)
        p.corpo(py=-3 * a * (1 - c), px=9 * c)
        for l in LADOS: s = sinal(l); p.pata("mao", l, .5 * a * (1 - c), (5.0 + 1.0 * s) * c, (1.5 + 2.2 * s - 3.5 * e) * c, -55 * c, -36 * c, a); p.pata("pe", l, .5 * a * (1 - c), (4.0 - 1.0 * s) * c, (2.0 - 2.0 * s - 3.0 * e) * c, -50 * c, -16 * c, a)
        p.resolve(); membro = ("braco", "ante", "mao", "dedos", "coxa", "canela", "tarso", "pe_"); chao = min(p.baixo(o) + 4.2 * o.startswith(membro) for o in self.CANTOS if not o.startswith(("orelha", "cauda3", "cauda4"))); p.corpo(py=-(chao - .05) * c + .4 * max(0.0, i) * c); return p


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


if __name__ == "__main__": a, p = montar(Modelo()); print({k: round(v, 2) for k, v in p.items()}, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
