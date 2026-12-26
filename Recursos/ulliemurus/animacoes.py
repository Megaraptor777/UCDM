"""
As animações do Ulliemurus. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5:
graus, x+ levanta o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

As quatro patas têm alvos, resolvidos por cinemática inversa: enquanto carregam o corpo, ficam presas no chão. `walk` e `run` são tocadas pela distância
percorrida (`passada`, unidades por volta). `low` e `high` são o pescoço buscando folhas embaixo e no alto: o jogo mistura uma delas com `idle` até a boca
chegar na altura da folha (a tabela `alcance` diz quanto). `eat`, `call` e `flinch` mexem só no pescoço, na cabeça e na cauda, por cima do resto. Os tempos
são os do UlliemurusEntity (20 ticks = 1 s). O filhote usa as mesmas funções, resolvidas nas medidas dele.
"""
import math
import numpy as np
from modelo import PATAS, Modelo, euler, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("eat", "call", "flinch"); BASE = {1: "torax", 2: "corpo"}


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
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def sinal(l): return -1 if l == "_e" else 1


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {(n, l): (b.PE[n].copy(), 0.0, 0.0) for n in PATAS for l in LADOS}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): k = self.b.k; return self.soma("corpo", x, y, z, px * k, py * k, pz * k)
    def pescoco(self, x=0, y=0, z=0, pesos=(.22, .26, .26, .26)):
        """Dobra o pescoço inteiro; a cabeça vai junto."""
        for i, k in enumerate(pesos): self.soma(f"pescoco{i + 1}", x * k, y * k, z * k)
        return self
    def juntas(self, *xs, y=(0, 0, 0, 0)):
        """O pescoço junta por junta, da base para a cabeça."""
        for i, (x, v) in enumerate(zip(xs, y)): self.soma(f"pescoco{i + 1}", x, v)
        return self
    def cabeca(self, x=0, y=0, z=0): self.soma("pescoco4", x * .2, y * .25, z * .3); return self.soma("cabeca", x * .8, y * .75, z * .7)
    def boca(self, a): """0 = como na imagem, fechada."""; return self.soma("queixo", -a)
    def pisca(self, a):
        k = .24 * (1.75 if self.b.m.bebe else 1) * suave(a); self.soma("palpebra_d", px=k); return self.soma("palpebra_e", px=-k)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1):
        """x+ levanta a ponta; com `fase`, uma onda corre da anca para a ponta."""
        for i, (o, k) in enumerate((("cauda1", .6), ("cauda2", .8), ("cauda3", 1.0), ("cauda4", 1.2), ("cauda5", 1.4))): self.soma(o, -x * k / 5, y * k / 5); fase is None or self.soma(o, -onda_x * k / 5 * onda(fase, atraso * i + .25), onda_y * k / 5 * onda(fase, atraso * (i + 1)))
        return self
    def pata(self, n, l, giro=0.0, preso=None, soma=(0, 0, 0)):
        """`soma`: para onde o tornozelo sai do lugar (para fora, para cima, para trás); `giro`+ levanta os dedos; `preso`: 0 no chão, 1 no corpo."""
        a, g, w = self.alvo[n, l]; self.alvo[n, l] = (a + np.array(soma, float) * self.b.k, g + giro, w if preso is None else preso); return self
    def rola(self, n, l, g):
        """Levanta o calcanhar `g` graus sobre a ponta dos dedos, sem tirar o pé do lugar."""
        d = self.b.DEDO[n]; self.pata(n, l, -g); v = rot(-g, 0, 0) @ -d + d; a, h, w = self.alvo[n, l]; self.alvo[n, l] = (a + v, h, w); return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def tamanho(self, o): return np.ones(3)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com o joelho para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.5)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def baixo(self, o): """A menor altura das caixas deste osso."""; A, V = self.mundo(o); return V[1] + (self.b.CANTOS[o] @ A[1]).min()
    def resolve(self):
        P = self.b.m.PIVO
        for (n, l), (pos, giro, w) in self.alvo.items():
            s = sinal(l); lado = np.array([s, 1, 1]); o1, o2, o3 = (f"{o}{n}{l}" for o in ("coxa", "canela", "pe")); A, V = self.mundo(BASE[n]); C = P[BASE[n]]; alvo = pos * lado; polo = np.array([.12 * s, 0, 1.0 if n == 1 else -1.0]); u0 = uni(P[o3] - P[o1]); n0 = np.cross(uni(polo - u0 * (polo @ u0)), u0); M = rot(giro, 0, 0)
            if w > 0: alvo, polo, M = alvo * (1 - w) + (V + A @ (alvo - C)) * w, uni(polo * (1 - w) + (A @ polo) * w), A @ M if w > .5 else M
            for _ in range(4):          # nada entra no chão
                R = self.membro(o1, o2, o3, alvo, polo, n0); self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ M); y = self.baixo(o3)
                if y > -.02: break
                alvo = alvo - (0, y, 0)
        return self


BAIXA = .9          # quanto o corpo desce para os joelhos dobrarem
class Bicho:
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.CANTOS = {}
        for c in m.cubos: self.CANTOS.setdefault(c["osso"], []).append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}; self.PE = {n: P[f"pe{n}_d"].copy() for n in PATAS}; self.DEDO = {n: np.array([0, self.CANTOS[f"pe{n}_d"][:, 1].min(), self.CANTOS[f"pe{n}_d"][:, 2].min()]) for n in PATAS}
        self.k = (P["coxa1_d"][1] - P["pe1_d"][1]) / 25.76          # as patas do filhote são mais curtas: tudo que se mede em unidades encolhe junto
        self.AW, self.DW, self.AR, self.DR = 6.0, .66, 8.0, .5; self.passada = dict(walk=2 * self.AW * self.k / self.DW, run=2 * self.AR * self.k / self.DR)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), low=(self.low, 4.0, "loop"), high=(self.high, 4.0, "loop"), eat=(self.eat, 1.0, "loop"),
                          strike_r=(lambda t: self.strike(t, 1), 1.8, "once"), strike_l=(lambda t: self.strike(t, -1), 1.8, "once"), stomp=(self.stomp, 2.2, "once"), call=(self.call, 2.2, "once"), flinch=(self.flinch, .45, "once"), death=(self.death, 1.8, "hold"))
    def pose(self, n, t): p = self.LISTA[n][0](t); return p if n in SOMADAS else p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o corpo parado."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.high(0) if n == "eat" else self.idle(0); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; return p.resolve()
    def alcance(self, n=20):
        """Onde fica a boca com o pescoço de todo embaixo (0) até todo no alto (n), passando pelo de costume (n / 2)."""
        i, b, a = (self.pose(o, 0) for o in ("idle", "low", "high")); out = []
        for k in range(n + 1):
            w = 2 * k / n - 1; q = a if w > 0 else b; p = Pose(self)
            for o in {*i, *q}: u, v = np.array(i.get(o, [0] * 6)), np.array(q.get(o, [0] * 6)); p.soma(o, *(u * (1 - abs(w)) + v * abs(w)))
            out.append(p)
        return out

    def idle(self, t):
        """Respira fundo e devagar, com o pescoço alto; olha para um lado e para o outro, pisca, e a cauda balança."""
        p = Pose(self); f = t / 8; r = onda(2 * f); olha = L(t, (.8, 0), (2.0, 1), (3.0, 1), (4.0, 0)) - .85 * L(t, (4.7, 0), (5.9, 1), (6.8, 1), (7.8, 0))
        p.corpo(.35 * r, 0, .5 * onda(f), -BAIXA + .22 * r, 0, .45 * onda(f)); p.pescoco(1.4 * onda(2 * f, .08), 13 * olha, -2 * olha); p.cabeca(-1.5 + 2.2 * onda(2 * f, .2), 13 * olha, -5 * olha); p.pisca(morro(t, .5, .75) + morro(t, 3.6, 3.85) + morro(t, 3.95, 4.2) + morro(t, 6.6, 6.85)); p.cauda(-2 + 2 * r, 0, f, 20, 5); return p

    def passo(self, p, n, l, f, A, dur, alto):
        """Uma pata na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo e solta o calcanhar; no ar dobra o joelho e volta com o pé pendurado."""
        f %= 1; solta = 24
        if f < dur: z = A * (2 * f / dur - 1); p.pata(n, l, soma=(0, 0, z)); p.rola(n, l, solta * suave((f / dur - .74) / .26)); return
        u = (f - dur) / (1 - dur); z = A * (1 - 2 * (u - .1 * math.sin(2 * math.pi * u))); s = math.sin(math.pi * u); g = solta * (1 - suave(u / .75)) + 20 * s * (1 - u); v = rot(-solta, 0, 0) @ -self.DEDO[n] + self.DEDO[n]; k = (1 - suave(u / .6)) / self.k; p.pata(n, l, -g + 7 * morro(u, .6, 1.0), soma=(-.5 * s, alto * s ** .9 + v[1] * k, z + v[2] * k))
    def quatro(self, p, f, A, dur, alto, atraso):
        """Trás, frente do mesmo lado, trás do outro, frente do outro: sempre um pé de cada vez."""
        for l, d in (("_e", 0), ("_d", .5)): self.passo(p, 2, l, f + d, A, dur, alto); self.passo(p, 1, l, f + d - atraso, A, dur, alto)
    def walk(self, t):
        """O corpo passa de um lado para o outro e afunda um pouco a cada pisada; o pescoço acompanha com atraso."""
        p = Pose(self); f = t; self.quatro(p, f, self.AW, self.DW, 3.6, .25); a, b = onda(f, .1), onda(2 * f, .12)
        p.corpo(.7 * onda(2 * f, .3), 1.8 * a, 1.7 * a, -BAIXA - .3 + .4 * b, 0, .9 * a); p.soma("torax", 0, -2.0 * a, -1.0 * a); p.pescoco(-3 + 2.4 * onda(2 * f, .25), -2.6 * onda(f, .2), -1.5 * a); p.cabeca(1 - 2.6 * onda(2 * f, .34), 2.0 * onda(f, .25)); p.cauda(-2 + 3 * onda(2 * f, .35), 0, f, 24, 0, .1); p.pisca(morro(t, .1, .2)); return p
    def run(self, t):
        """O trote pesado de quem vai para a briga: o pescoço desce para a frente e empurra a cada passada."""
        p = Pose(self); f = t; self.quatro(p, f, self.AR, self.DR, 5.2, .38); a, b = onda(f, .1), onda(2 * f, .1)
        p.corpo(-1.5 + 1.6 * onda(2 * f, .3), 2.6 * a, 2.2 * a, -BAIXA - 1.3 + 1.0 * b, 0, 1.0 * a); p.soma("torax", 0, -3.0 * a, -1.2 * a); p.pescoco(-26 + 5 * onda(2 * f, .22), -4 * onda(f, .2), -2 * a, (.5, .25, .15, .1)); p.cabeca(14 - 5 * onda(2 * f, .32), 3 * onda(f, .25)); p.cauda(16 + 5 * onda(2 * f, .3), 0, f, 34, 0, .1); return p

    def low(self, t):
        """Desce o pescoço em arco e abre um pouco as patas da frente, para alcançar as folhas de baixo."""
        p = Pose(self); f = t / 4; r = onda(f); p.corpo(-4 + .3 * r, 0, .3 * onda(f, .2), -BAIXA - 1.6 + .15 * r)
        for l in LADOS: p.pata(1, l, soma=(1.2, 0, -2.0))
        p.juntas((-42 if self.m.bebe else -51) + 1.0 * r, -34, -15, 2, y=(1.5 * onda(f, .1), 1.5 * onda(f, .15), 1.5 * onda(f, .2), 2 * onda(f, .25))); p.cabeca(50 + 1.5 * r); p.cauda(10 + 2 * r, 0, f, 22, 0); return p
    def high(self, t):
        """Estica o pescoço todo para o alto e ergue o peito, para as folhas de cima."""
        p = Pose(self); f = t / 4; r = onda(f); p.corpo(3 + .3 * r, 0, .3 * onda(f, .2), -BAIXA + .3 + .15 * r); p.juntas(16 + 1.0 * r, 9, 6, 16, y=(1.2 * onda(f, .1), 1.2 * onda(f, .15), 1.2 * onda(f, .2), 1.5 * onda(f, .25))); p.cabeca(-14 + 1.5 * r); p.cauda(-6 + 2 * r, 0, f, 18, 0); return p
    def eat(self, t):
        """Abocanha, puxa e mastiga: uma mordida por segundo."""
        p = Pose(self); a = K(t, (0, 0), (.12, 1), (.24, .1), (.34, 0)); q = K(t, (.18, 0), (.34, 1), (.55, .2), (.8, 0)); m = max(0, math.sin(2 * math.pi * (t - .4) / .3)) if .4 < t < 1.0 else 0; p.boca(24 * a + 9 * m); p.cabeca(7 * a - 9 * q + 2 * m, 0, 9 * q); p.pescoco(1.5 * a - 3.5 * q, 0, 0, (.1, .2, .3, .4)); return p

    def strike(self, t, s):
        """Recua o pescoço alto para um lado, abaixa e varre a frente dele até o outro, com o peito e as patas empurrando; s = 1 sai da direita. O golpe passa de .70 a 1.05."""
        p = Pose(self); arma = L(t, (0, 0), (.55, 1)); g = K(t, (.62, 0), (.74, .22), (.88, .62), (1.02, .93), (1.16, 1.0)); volta = L(t, (1.16, 0), (1.8, 1)); v = 1 - volta; desce = L(t, (.5, 0), (.78, 1)) * (1 - L(t, (1.02, 0), (1.62, 1))); treme = math.sin(t * 40) * morro(t, .35, .68)
        lado = (-arma * (1 - g) + g * v) * s          # -1: todo do lado de onde sai; 1: do outro
        alto = arma * (1 - desce) * (1 - L(t, (1.0, 0), (1.2, 1)))
        p.corpo(1.5 * alto - 6 * desce, 5 * lado, 2.0 * lado, -BAIXA - 1.0 * arma * v - 1.6 * desce, 1.6 * alto - 2.2 * desce, 1.0 * lado); p.soma("torax", 0, 4 * lado, 1.5 * lado)
        for l in LADOS: p.pata(1, l, soma=(1.4 * arma * v, 0, -1.2 * arma * v))
        a = L(t, (.62, 0), (1.1, 1)); atras = morro(t, .66, 1.12) * s          # a ponta vem atrasada e chicoteia
        p.juntas(12 * alto - 41 * desce, 6 * alto - 41 * desce, 2 * alto - 26 * desce, -6 * alto + 16 * desce, y=(23 * lado, 20 * lado - 4 * atras, 17 * lado - 9 * atras, 12 * lado - 13 * atras)); p.pescoco(.6 * treme, 0, .8 * treme); p.cabeca(-6 * alto + 58 * desce, 8 * lado - 8 * atras, -9 * lado); p.boca(16 * L(t, (.4, 0), (.75, 1)) * (1 - L(t, (1.1, 0), (1.35, 1)))); p.cauda(8 * desce + 4 * alto, -46 * lado); return p

    def stomp(self, t):
        """Junta as patas de trás, empina sobre elas com as da frente recolhidas, segura um instante e despenca; o choque (1.2 s) dobra as patas e chicoteia o pescoço."""
        p = Pose(self); ag = L(t, (0, 0), (.3, 1), (.6, 0)); s = L(t, (.24, 0), (.86, 1)) * (1 - min(1, max(0, (t - .97) / .23)) ** 2.0); c = baque(t, 1.2, 1.0); fim = L(t, (1.2, 0), (2.2, 1)); imp = L(t, (1.12, 0), (1.24, 1), (2.1, 0)); no_ar = suave(s / .16)
        p.corpo(-3.5 * ag + 37 * s - 2.5 * imp - 1.2 * c, 0, 0, -BAIXA - 2.2 * ag - 1.0 * s - 3.6 * imp + .8 * c, 1.0 * ag + 1.0 * s)
        for i, l in enumerate(LADOS):
            r = s * (1 - .16 * i); p.pata(1, l, -52 * suave(s / .5) * (1 - suave((t - 1.02) / .16)), preso=no_ar, soma=np.array([-.6, 9.5 + 2.6 * i, 4.5 - 3.0 * i]) * suave(s / .8) + np.array([1.4 * imp, 0, 0]))
            p.pata(2, l, soma=(.8 * s, 0, 0))
        p.juntas(-6 * ag - 12 * s - 24 * imp + 2 * c, 4 * ag - 9 * s - 12 * imp + 3 * c, 5 * ag - 5 * s - 4 * imp + 4 * c, 4 * ag - 6 * s + 8 * imp + 5 * c); p.cabeca(-9 * s + 20 * imp - 5 * c); p.boca(22 * L(t, (.4, 0), (.7, 1)) * (1 - L(t, (1.2, 0), (1.5, 1))))
        p.soma("cauda1", -26 * s + 3 * ag); p.soma("cauda2", -15 * s); p.soma("cauda3", -8 * s); p.soma("cauda4", 4 * s); p.cauda(12 * imp + 5 * c); return p

    def call(self, t):
        """Ergue o focinho e chama o bando."""
        p = Pose(self); a = K(t, (0, 0), (.35, -.5), (.75, 1), (1.6, .9), (2.2, 0)); v = math.sin(t * 30) * morro(t, .6, 1.75); p.pescoco(7 * a + .35 * v); p.cabeca(20 * a + .8 * v, 5 * onda(t / 2.2) * a); p.boca(20 * max(0, a) + 1.5 * v); p.pisca(L(t, (.5, 0), (.7, 1), (1.6, 1), (1.8, 0))); p.cauda(8 * a); return p
    def flinch(self, t):
        p = Pose(self); a = K(t, (0, 0), (.1, 1), (.22, .45), (.45, 0)); p.pescoco(5 * a, -9 * a, 3 * a); p.cabeca(9 * a, -8 * a, 7 * a); p.boca(13 * a); p.pisca(1.3 * a); p.cauda(7 * a, 14 * a); return p
    def death(self, t):
        """Os joelhos da frente cedem, depois os de trás; ele desaba sobre a barriga, o pescoço tomba para o lado e bate no chão."""
        p = Pose(self); a = suave(t / .35); q1 = min(1, max(0, (t - .2) / .5)) ** 1.9; q2 = min(1, max(0, (t - .38) / .52)) ** 1.9; n = min(1, max(0, (t - .55) / .75)) ** 1.8; i = baque(t, .9); j = baque(t, 1.3); P = self.m.PIVO
        barriga = min((P[o] + self.CANTOS[o])[:, 1].min() for o in ("torax", "corpo")) / self.k; desce = barriga - 1.7
        p.corpo(3 * a * (1 - q1) - 13 * q1 * (1 - q2) + 0 * q2 + .8 * i, 0, 3.5 * q2 + .8 * i, -BAIXA - desce * (.45 * q1 + .55 * q2) + .5 * max(0, i))
        for l in LADOS: s = sinal(l); p.pata(1, l, soma=(5.0 * q2 + 1.5 * q1, 0, -2.5 * q1 - 1.0 * q2)); p.pata(2, l, soma=(5.4 * q2, 0, 1.5 * q2))
        cai = np.array((-64, -9, 6, 14) if not self.m.bebe else (-60, -6, 10, 16)) * n; p.juntas(*(10 * a * (1 - n) + cai + np.array((0, 2, 3, 4)) * j), y=np.array((16, 17, 15, 12)) * n); p.cabeca(8 * a * (1 - n) + 20 * n, 6 * n, 34 * n); p.boca(12 * a * (1 - n) + 9 * n); p.pisca(L(t, (.9, 0), (1.3, 1))); p.cauda(9 * a * (1 - q2) + 10 * q2 + 3 * i, -26 * n); return p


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
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.25, position=.03)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__":
    for k_ in ("adulto", "filhote"): a, p = montar(Modelo(k_)); print(k_, {k: round(v, 2) for k, v in p.items()}, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
