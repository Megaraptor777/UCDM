"""
As animações do Stegas. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e abaixa o que aponta para trás, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a
frente é -z.

É pesado e baixo na frente: o corpo balança a cada passo e a cauda chega sempre atrasada. As patas têm cada uma o seu alvo, resolvido por cinemática inversa, e o pé
que carrega o corpo fica preso no chão. `walk` e `run` correm pela distância percorrida (`passada`, unidades por volta). As de SOMADAS não mexem nas patas: o jogo as
soma ao que elas estiverem fazendo. Os tempos são os do StegasEntity (20 ticks = 1 s): o chicote solta os espetos em SOLTA, a cauda varre de VARRE a PARA.
"""
import math
import numpy as np
from modelo import PATA, Modelo, euler, px, rot, uni
LADOS = ("_e", "_d"); PATAS = ["f_e", "f_d", "t_e", "t_d"]; CAUDA = [f"cauda{i}" for i in range(5)]
NOMES = dict(f=("braco", "antebraco", "mao"), t=("coxa", "canela", "pe"))
SOLTA, VARRE, PARA = 1.1, .5, 1.25
SOMADAS = ("call", "flinch", "graze")
PLACAS = [f"placa{i}" for i in range(1, 8)]


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def K(t, *ks):
    """Curva macia pelos pares (tempo, valor) (Catmull-Rom)."""
    if t <= ks[0][0]: return float(ks[0][1])
    if t >= ks[-1][0]: return float(ks[-1][1])
    v = [float(k[1]) for k in ks]; i = max(k for k in range(len(ks)) if ks[k][0] <= t); d = ks[i + 1][0] - ks[i][0]; u = (t - ks[i][0]) / d
    m = lambda k: 0.0 if k in (0, len(ks) - 1) else (v[k + 1] - v[k - 1]) / (ks[k + 1][0] - ks[k - 1][0])
    return v[i] * (2 * u ** 3 - 3 * u * u + 1) + m(i) * d * (u ** 3 - 2 * u * u + u) + v[i + 1] * (3 * u * u - 2 * u ** 3) + m(i + 1) * d * (u ** 3 - u * u)
def L(t, *ks):
    """Trechos com partida e chegada macias."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def onda(f, d=0.0): return math.sin(2 * math.pi * (f - d))
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def baque(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 6) * math.cos((t - t0) * 19) if t >= t0 else 0.0
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def sinal(l): return -1 if l.endswith("_e") else 1
def em_volta(eixo, g):
    x, y, z = uni(eixo); a = math.radians(g); c, s = math.cos(a), math.sin(a); k = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + s * k + (1 - c) * (k @ k)


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.fechados = set(); self.alvo = {l: [np.array(PATA[l[0]][2]), 0.0, 0.0] for l in PATAS}          # a junta do pé (do lado direito), quanto ela está presa ao corpo e quanto o calcanhar se ergue
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def pescoco(self, x=0, y=0, z=0, cab=0, cab_y=0, cab_z=0): """x+ ergue; y+ vira para a esquerda dele."""; self.soma("pescoco1", x * .55, y * .5, z * .5); self.soma("pescoco2", x * .45, y * .5, z * .5); return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Quanto a boca abre, em graus."""; self.soma("mandibula", -a); return self.soma("lingua", max(0, a) * .25)
    def cauda(self, x=0, y=0, pesos=(1, 1, 1, 1, 1), fase=None, onda_y=0, onda_x=0, atraso=.08):
        """x+ ergue a cauda, y+ leva a ponta para a direita dele; com `fase`, uma onda corre da raiz para a ponta."""
        for i, (o, k) in enumerate(zip(CAUDA, pesos)): self.soma(o, -x * k / 5, y * k / 5); fase is None or self.soma(o, -onda_x * (.6 + .2 * i) / 5 * onda(fase, atraso * (i + 1)), onda_y * (.6 + .2 * i) / 5 * onda(fase, atraso * (i + 1)))
        return self
    def placas(self, a):
        """Abre as placas para os lados."""
        for i, o in enumerate(PLACAS): [self.soma(o + l, 0, 0, -sinal(l) * a * (.7 + .3 * math.sin(math.pi * i / 6))) for l in LADOS]
        return self
    def pe(self, l, d=(0, 0, 0), preso=None, dobra=0): """`d`: quanto o pé sai do lugar (para fora, para cima, para trás); `preso`: 0 no chão, 1 no corpo; `dobra`: o calcanhar para cima."""; a = self.alvo[l]; a[0] = a[0] + np.array(d, float); a[1] = a[1] if preso is None else preso; a[2] += dobra; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def orienta(self, o, x, y=0, z=0, peso=1.0):
        """Vira um osso para um giro do mundo (inclina, depois vira e tomba), seja qual for o do pai."""
        A = self.mundo(self.b.m.PAI[o])[0]; R = rot(0, y, 0) @ rot(x, 0, z); v = self.setdefault(o, [0.0] * 6); antes = np.array(v[:3]); novo = np.array(perto(euler(A.T @ R), (0, 0, 0))); v[:3] = [float(k) for k in antes + (novo - antes) * peso]; return self
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def tamanho(self, o): return np.array((1.09, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o StegasRenderer
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + .4)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        """Cada pé no seu alvo: o cotovelo dobra para trás e o joelho para a frente."""
        P = self.b.m.PIVO; A, V = self.mundo("corpo"); C = P["corpo"]
        for l, (pos, w, dobra) in self.alvo.items():
            s = np.array((sinal(l), 1, 1)); o1, o2, o3 = (n + l[1:] for n in NOMES[l[0]]); alvo = pos * s; alvo = alvo * (1 - w) + (V + A @ (alvo - C)) * w; M = np.eye(3) if w < .5 else A
            u, v = P[o2] - P[o1], uni(P[o3] - P[o1]); e0 = uni(u - v * (u @ v)); polo = np.array((sinal(l) * .12, 0, 1.0 if l[0] == "f" else -1.0)); n0 = np.cross(e0, v)
            for _ in range(6):          # nada entra no chão
                self.membro(o1, o2, o3, alvo, A @ polo, n0); self.setdefault(o3, [0.0] * 6)[:3] = euler(self.mundo(o2)[0].T @ M @ rot(-dobra, 0, 0)); B, v3 = self.mundo(o3); y = v3[1] + (self.b.CANTOS[o3] @ B[1]).min()
                if y > -.05 or not self.b.chao: break
                alvo = alvo - (0, y, 0)
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.CANTOS = {}; self.chao = True
        for c in m.cubos: self.CANTOS.setdefault(c["osso"], []).append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}
        self.AW, self.DW, self.AR, self.DR = 5.4, .70, 6.6, .50; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), swim=(self.swim, 2.0, "loop"), fall=(self.fall, 1.2, "loop"), warn=(self.warn, 2.0, "loop"), graze=(self.graze, 2.0, "once"),
                          sweep_e=(lambda t: self.sweep(t, 1), 1.6, "once"), sweep_d=(lambda t: self.sweep(t, -1), 1.6, "once"), throw=(self.throw, 2.0, "once"), call=(self.call, 2.0, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 3.4, "hold"))
    def pose(self, n, t): return self.LISTA[n][0](t) if n in SOMADAS else self.LISTA[n][0](t).resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.idle(t); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; return p.resolve()

    def idle(self, t):
        """Respira fundo; a cauda balança devagar de um lado para o outro e a cabeça vai atrás do que ouve."""
        p = Pose(self); f = t / 8; r = onda(2 * f); p.corpo(.5 * r, 0, .5 * onda(f), .22 * r - .1, 0, .25 * onda(f)); p.pescoco(2.2 * onda(2 * f, .1), 3 * onda(f, .1), 0, -1.6 * onda(2 * f, .2), 4 * onda(f, .2), 1.5 * onda(f, .35))
        p.cauda(2 * onda(2 * f, .1), 0, (1,) * 5, f, 34, 6); p.placas(1.6 * onda(2 * f, .08)); return p

    def passo(self, p, l, f, A, dur, alto, dobra=22):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar sobe depressa e cai a prumo."""
        f %= 1; q = 0.0
        if f < dur: u = f / dur; k, y = 1 - 2 * u, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .85) ** .9; q = dobra * math.sin(math.pi * u ** .8)
        p.pe(l, (0, y, -A * k), None, q)
    def walk(self, t):
        """Uma pata de cada vez, a de trás e depois a da frente do mesmo lado; o quadril alto balança e a cauda serpenteia atrás."""
        p = Pose(self)
        for l, d in dict(t_e=0, f_e=.75, t_d=.5, f_d=.25).items(): self.passo(p, l, t + d, self.AW, self.DW, 2.6)
        a, b = onda(t, .1), onda(2 * t, .1); p.corpo(.9 * b, 1.6 * a, 1.9 * a, -.5 + .35 * b, 0, .5 * a); p.pescoco(-2 + 2.2 * onda(2 * t, .24), -2.4 * a, -1.2 * a, 1 - 2.4 * onda(2 * t, .32), -1.4 * a, 0); p.cauda(3 + 3 * onda(2 * t, .3), 0, (1,) * 5, t, 46, 0, .07); p.placas(1.4 * onda(2 * t, .2)); return p
    def run(self, t):
        """O trote pesado, duas patas de cada vez, em diagonal: o corpo salta, a cabeça baixa e a cauda esticada."""
        p = Pose(self)
        for l, d in dict(f_d=0, t_e=.04, f_e=.5, t_d=.54).items(): self.passo(p, l, t + d, self.AR, self.DR, 4.0, 38)
        a, b = onda(t, .08), onda(2 * t, .12); p.corpo(-1.5 + 1.5 * b, 2.0 * a, 1.8 * a, -1.0 + 1.0 * b, 0, .4 * a); p.pescoco(-8 + 3.4 * onda(2 * t, .26), -2.4 * a, 0, 8 - 3 * onda(2 * t, .34), 0, 0); p.boca(5 + 3 * onda(2 * t, .3)); p.cauda(10 + 9 * onda(2 * t, .3), 0, (1,) * 5, t, 40, 0, .06); p.placas(2.6 * onda(2 * t, .2)); return p
    def swim(self, t):
        p = Pose(self); f = t / 2; a = onda(f); p.corpo(5 + 1.5 * onda(f, .2), 2 * a, 1.6 * a, .8 * onda(2 * f, .1)); p.pescoco(12 + 2 * onda(2 * f, .2), -3 * a, 0, -10, 0, 0); p.cauda(-10, 0, (1,) * 5, f, 80, 0, .1)
        for l, d in dict(f_d=0, t_e=.1, f_e=.5, t_d=.6).items(): u = f + d; p.pe(l, (.4, 2.2 + 2.0 * math.cos(2 * math.pi * u), -4.4 * onda(u)), 1, 24 + 20 * math.cos(2 * math.pi * u))
        return p
    def fall(self, t):
        p = Pose(self); f = t / 1.2; a = onda(f); p.corpo(-3 + a, 0, a); p.pescoco(10 + 2 * a, 0, 0, -4); p.boca(16); p.cauda(30 + 6 * a, 8 * a); p.placas(5)
        for i, l in enumerate(PATAS): p.pe(l, (1.2, 1.2 + .8 * onda(f, i * .25), (-1.6 if l[0] == "f" else 1.4) + 1.2 * onda(f, .3 + i * .25)), 1, 14)
        return p
    def warn(self, t):
        """O aviso: de lado para quem chegou perto, a frente meio baixa e a cauda erguida, que chicoteia de um lado para o outro; as placas se abrem e tremem."""
        p = Pose(self); f = t / 2; a, b = onda(f), onda(2 * f); tre = math.sin(2 * math.pi * 16 * f) * max(0, onda(f, .1)) ** 2; p.corpo(-5 + .8 * b, 0, 1.2 * a, -1.0 + .3 * b); p.pescoco(-4 + 2 * b, 0, 0, 8 + 2 * onda(2 * f, .2), 0, 2 * a); p.boca(7 + 6 * max(0, onda(f, .12)))
        p.cauda(46 + 5 * onda(2 * f, .1), 0, (1.5, 1.3, 1, .7, .5), f, 95, 0, .06); p.placas(8 + 2.4 * tre + 2 * b); u = f % 1          # a pata da frente raspa o chão
        if .5 < u < .95: v = (u - .5) / .45; p.pe("f_d", (0, 1.7 * math.sin(math.pi * v) ** 2, -2.4 * math.sin(2 * math.pi * v) * math.sin(math.pi * v)), None, 16 * math.sin(math.pi * v))
        return p
    def graze(self, t):
        """O pescoço desce até a grama, a boca arranca e mastiga duas vezes, e volta."""
        p = Somada(self); a = L(t, (0, 0), (.45, 1), (1.5, 1), (2.0, 0)); q = morro(t, .5, 1.5); p.pescoco(-58 * a - 3 * q * math.sin(t * 13), 0, 0, 14 * a + 5 * q * math.sin(t * 13), 5 * q * math.sin(t * 6.5)); p.boca(13 * q * max(0, math.sin(t * 13))); return p

    def sweep(self, t, s):
        """
        A rabada: ele se torce para um lado com a cauda recolhida, e então o corpo inteiro roda uma volta; a cauda, baixa e atrasada, vem por último e estala ao passar
        pela frente. `s` = 1: roda para a esquerda dele. As patas dão passinhos por baixo do corpo.
        """
        p = Pose(self); g = K(t, (0, 0), (.24, -18), (.42, -26), (.56, 6), (.76, 128), (.94, 250), (1.12, 326), (1.3, 356), (1.6, 360)); v = (K(t + .04, (0, 0), (.24, -18), (.42, -26), (.56, 6), (.76, 128), (.94, 250), (1.12, 326), (1.3, 356), (1.6, 360)) - g) / 28
        b = L(t, (0, 0), (.4, 1), (1.15, 1), (1.6, 0)); c = np.array((0, 0, 2.0)); R = rot(0, s * g, 0); d = c + R @ (self.m.PIVO["corpo"] * (1, 0, 1) - c) - self.m.PIVO["corpo"] * (1, 0, 1); m = morro(t, .45, 1.2)          # em volta do meio do corpo
        p.corpo(-2 * b, s * g, 0, -1.6 * b, float(d[2]), float(d[0])); a = K(t, (0, 0), (.24, 10), (.44, 18), (.62, -13), (.78, -15), (.98, 7), (1.14, 12), (1.34, 4), (1.6, 0))
        for i, o in enumerate(CAUDA): p.soma(o, (18, 5, 13, 22, 26)[i] * b, s * a * (.8, 1, 1.1, 1.1, 1)[i])
        p.pescoco(-3 * b, s * K(t, (0, 0), (.4, 22), (.62, 26), (.9, 16), (1.2, 4), (1.6, 0)), 0, 5 * b, s * K(t, (0, 0), (.4, 14), (.7, 14), (1.2, 2), (1.6, 0)), 0); p.boca(15 * m); p.placas(7 * m + 2 * b)
        for l, f in dict(f_d=0, t_e=.05, f_e=.5, t_d=.55).items():          # presas ao corpo que roda: uma diagonal se ergue enquanto a outra pisa
            u = ((t - .4) / .34 + f) % 1; k = morro(t, .4, 1.36) ** .3 if .4 < t < 1.36 else 0; p.pe(l, (.9 * b, (1.5 * max(0, math.sin(2 * math.pi * u)) + 0) * k + .02, 0), 1 if .02 < t < 1.58 else 0, 14 * max(0, math.sin(2 * math.pi * u)) * k)
        return p
    def throw(self, t):
        """
        Os espetos: ele abaixa a frente até quase ajoelhar, com a garupa no alto e a cauda erguida por cima das costas, tremendo; então a cauda estala para a frente, os
        espetos saem dela, e ele volta com um balanço.
        """
        p = Pose(self); a = K(t, (0, 0), (.2, .22), (.55, .94), (.72, 1), (.98, 1.05), (1.14, .82), (1.4, .34), (1.72, -.05), (2.0, 0)); c = K(t, (0, 0), (.25, .12), (.62, .92), (.78, 1), (.98, .90), (SOLTA, 1.42), (1.17, 1.5), (1.36, .86), (1.68, .06), (2.0, 0)); q = math.sin(t * 2 * math.pi * 11) * morro(t, .55, 1.0); k = baque(t, SOLTA, 1.0) * L(t, (1.6, 1), (2.0, 0))
        p.corpo(-17 * a + 1.2 * k + .25 * q, 0, 0, .6 * a - .5 * abs(k)); p.pescoco(9 * a, 0, 0, 10 * a - 5 * max(0, k)); p.boca(K(t, (0, 0), (.6, 5), (1.0, 8), (SOLTA, 22), (1.3, 16), (1.7, 0))); p.placas(9 * a + 1.5 * q)
        for i, o in enumerate(CAUDA): atras = K(t - .035 * i, (0, 0), (.25, .12), (.62, .92), (.78, 1), (.96, .90), (1.05, 1.42), (1.12, 1.5), (1.33, .86), (1.64, .06), (1.86, 0)); p.soma(o, -(27, 23, 19, 12, 4)[i] * (c * (1 - i / 4) + atras * i / 4), 1.6 * q * (i + 1) / 3)
        for l in LADOS: p.pe("f" + l, (.7 * max(0, a), 0, -2.2 * max(0, a)))
        return p

    def call(self, t):
        """O mugido: ergue o pescoço, a boca se abre e a cabeça treme um pouco."""
        p = Somada(self); a = L(t, (0, 0), (.5, 1), (1.4, 1), (2.0, 0)); q = math.sin(t * 2 * math.pi * 7) * morro(t, .4, 1.6); p.pescoco(12 * a + .3 * q, 0, 0, 4 * a + .5 * q); p.boca(15 * a + 1.2 * q); p.placas(3 * a); p.cauda(6 * a); return p
    def flinch(self, t):
        p = Somada(self); a = K(t, (0, 0), (.08, 1), (.24, .5), (.5, 0)); b = K(t, (0, 0), (.1, 1), (.24, .4), (.36, -.15), (.5, 0)); p.pescoco(7 * a, 9 * b, 0, 4 * a, 6 * b, 6 * b); p.boca(12 * max(0, b)); p.cauda(9 * a, 14 * b); p.placas(5 * a); return p
    def death(self, t):
        """A frente cede primeiro, com a cabeça erguida; depois a garupa vem abaixo, ele tomba um pouco para o lado, e o pescoço e a cauda se deitam por último."""
        p = Pose(self); T1, T2 = .95, 1.7; a = L(t, (0, 0), (.3, 1), (.8, .6), (1.5, 0)); f = min(1.0, max(0.0, (t - .35) / (T1 - .35))) ** 1.8; g = min(1.0, max(0.0, (t - 1.15) / (T2 - 1.15))) ** 1.9; i1, i2 = baque(t, T1, .8), baque(t, T2); n = suave((t - 1.75) / .7); c = suave((t - 1.6) / .8)
        p.corpo(3 * a - 19 * f * (1 - g) - 3.5 * g + .9 * i1 + .6 * i2, 0, 3 * onda(t / .9) * a - 7 * g + 1.2 * i2, -.6 * f * (1 - g) - 5.9 * g - .3 * abs(i2)); p.pescoco((20 * a + 14 * f) * (1 - n) - 27 * n, 10 * n, 0, (6 * f) * (1 - n) + 21 * n, 14 * n, -8 * n); p.boca(K(t, (0, 0), (.3, 20), (1.2, 16), (2.2, 5), (3.4, 6)))
        p.placas(4 * a + 2 * i2)
        for i, o in enumerate(CAUDA): p.soma(o, -(6 * a) * (1 - c) + ((19, 11, 8, 14, 24)[i]) * c - 3 * i2 * (t > T2), (5, 7, 9, 10, 10)[i] * c + 5 * onda(t / 1.1, .1 * i) * a)
        for l in PATAS: u = f if l[0] == "f" else g; p.pe(l, (2.6 * u, 0, (-3.6 if l[0] == "f" else -2.0) * u))
        if t > 2.5: p.fechados.add("palpebra")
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
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.03)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__": b = Bicho(Modelo()); print({n: v[1] for n, v in b.LISTA.items()}, b.passada)
