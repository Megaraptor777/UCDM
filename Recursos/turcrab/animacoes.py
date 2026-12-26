"""
As animações do Turcrab. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

As quatro pernas têm cada uma o seu alvo, resolvido por cinemática inversa: o pé que carrega o corpo fica preso no chão. `walk`, `side_d` e `side_e` (o andar de
lado, para a direita e para a esquerda dele) andam pela distância percorrida (`passada`, unidades por volta). As de SOMADAS só mexem no corpo e
nas garras: o jogo as soma ao que as pernas estiverem fazendo. Os tempos são os do TurcrabEntity (20 ticks = 1 s): a pinça fecha em 0,5 s, a água sai aos 0,3 s.
"""
import math
import numpy as np
from modelo import GARRA, GIRO_MAO, PERNA, PLANO, Modelo, euler, na_perna, rot, uni
LADOS = ("_e", "_d"); PERNAS = [k + l for k in "ft" for l in LADOS]; SOMADAS = ("pinch_d", "pinch_e", "grab", "hold", "jet_d", "jet_e")
FECHA, JATO, FIM_JATO = .5, .3, 1.6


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
def baque(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 8) * math.cos((t - t0) * 26) if t >= t0 else 0.0
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def sinal(l): return -1 if l.endswith("_e") else 1


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {l: [na_perna(l[0], *PLANO["tornozelo"]), 0.0] for l in PERNAS}          # a junta do pé (do lado direito) e quanto ela está presa ao corpo
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def cabeca(self, x=0, y=0, z=0, sai=0): """`sai`: quanto o pescoço estica para a frente (negativo recolhe)."""; self.soma("pescoco", x * .5, y * .5, z * .3, 0, 0, -sai); return self.soma("cabeca", x * .5, y * .5, z * .7)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.11):
        """x+ levanta a ponta; com `fase`, uma onda corre da raiz para a ponta."""
        for i, k in enumerate((.8, 1.0, 1.1, 1.1)): self.soma(f"cauda{i + 1}", -x * k / 4, y * k / 4); fase is None or self.soma(f"cauda{i + 1}", -onda_x * k / 4 * onda(fase, atraso * (i + 1)), onda_y * k / 4 * onda(fase, atraso * (i + 1)))
        return self
    def leque(self, a): """Abre (+) ou junta (-) os dois lóbulos."""; [self.soma("lobulo" + l, 0, sinal(l) * a, 0) for l in LADOS]; return self
    def garra(self, l, sobe=0, dentro=0, cot=0, cot_y=0, mao=0, mao_y=0, tomba=0, frente=0):
        """`sobe`, `cot` e `mao` erguem cada junta; `dentro`, `cot_y` e `mao_y` as viram para o meio do corpo; `frente` empurra o ombro."""
        s = sinal(l); self.soma("braco" + l, sobe, s * dentro, 0, 0, 0, -frente); self.soma("antebraco" + l, cot, s * cot_y); return self.soma("mao" + l, mao, s * mao_y, s * tomba)
    def pinca(self, l, a):
        """Quantos graus a pinça abre além da pose da imagem (-21 = fechada), no eixo da própria mão."""
        Y = rot(0, sinal(l) * GIRO_MAO, 0); self.soma("dedo_c" + l, *euler(Y @ rot(a * .6, 0, 0) @ Y.T)); return self.soma("dedo_b" + l, *euler(Y @ rot(-a * .4, 0, 0) @ Y.T))
    def pisca(self, a): [self.soma("palpebra" + l, px=sinal(l) * .3 * a) for l in LADOS]; return self
    def pe(self, l, d=(0, 0, 0), preso=None): """`d`: quanto o pé sai do lugar (para a direita dele, para cima, para trás); `preso`: 0 no chão, 1 no corpo."""; a = self.alvo[l]; a[0] = a[0] + np.array(d, float) * (sinal(l), 1, 1); a[1] = a[1] if preso is None else preso; return self
    def abre(self, l, s=0, y=0, w=0, preso=None):
        """O mesmo, no plano da perna: `s` para fora, `w` para trás."""
        g = math.radians(PERNA[l[0]][1]); a = self.alvo[l]; a[0] = a[0] + np.array((s * math.cos(g) - w * math.sin(g), y, s * math.sin(g) + w * math.cos(g))); a[1] = a[1] if preso is None else preso; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def tamanho(self, o): return np.ones(3)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.0)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        P = self.b.m.PIVO
        for l, (pos, w) in self.alvo.items():
            A, V = self.mundo("corpo"); C = P["corpo"]; o1, o2, o3 = ("coxa_" + l, "canela_" + l, "pe_" + l); alvo = pos * (sinal(l), 1, 1); alvo = alvo * (1 - w) + (V + A @ (alvo - C)) * w; M = np.eye(3) if w < .5 else A
            a, b = P[o2] - P[o1], P[o3] - P[o1]; polo = np.array((0, 1.0, 0)); n0 = np.cross(uni(polo - uni(b) * (polo @ uni(b))), uni(b))
            for _ in range(5):          # nada entra no chão
                R = self.membro(o1, o2, o3, alvo, A @ polo, n0); self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ M); B, v = self.mundo(o3); y = v[1] + (self.b.CANTOS[o3] @ B[1]).min()
                if y > -.02 or not self.b.chao: break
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
        self.AW, self.DW, self.AS, self.DS = 4.6, .60, 4.2, .60; self.passada = dict(walk=2 * self.AW / self.DW, side_d=2 * self.AS / self.DS, side_e=2 * self.AS / self.DS)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), side_d=(lambda t: self.side(t, 1), 1.0, "loop"), side_e=(lambda t: self.side(t, -1), 1.0, "loop"), swim=(self.swim, 1.0, "loop"), pinch_d=(lambda t: self.pinch(t, "_d"), .95, "once"), pinch_e=(lambda t: self.pinch(t, "_e"), .95, "once"), grab=(self.grab, 1.4, "once"),
                          hold=(self.hold, 2.0, "loop"), jet_d=(lambda t: self.jet(t, "_d"), 2.0, "once"), jet_e=(lambda t: self.jet(t, "_e"), 2.0, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 1.4, "hold"))
    def pose(self, n, t):
        if n == "flinch": self.chao = False; p = self.idle(0).resolve(); [p.soma(o, *v) for o, v in self.flinch(t).items()]; return p
        p = self.LISTA[n][0](t)
        if n in SOMADAS: return p
        self.chao = True; return p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o que ele estaria fazendo."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.side(t * 1.5, 1) if n in ("pinch_d", "pinch_e") else self.idle(t); q = self.LISTA[n][0](t); [p.soma(o, *v) for o, v in q.items()]; self.chao = True; return p.resolve()

    def idle(self, t):
        """Respira, espia de lado, estala uma pinça e depois a outra, a cauda vai e vem, e ele pisca."""
        p = Pose(self); f = t / 8; r = onda(2 * f); olha = L(t, (1.0, 0), (1.5, 1), (2.7, 1), (3.3, 0)) - L(t, (4.6, 0), (5.1, 1), (6.4, 1), (7.0, 0))
        p.corpo(.5 * r, 0, .5 * onda(f), .35 * r, 0, .3 * onda(f)); p.cabeca(1.2 * onda(2 * f, .1), 20 * olha, 5 * olha, .5 * r); p.cauda(1.5 * onda(2 * f, .2), 0, 2 * f, 20, 0, .1); p.leque(3 * onda(2 * f, .5)); p.pisca(max(morro(t, 1.2, 1.42), morro(t, 4.75, 4.95), morro(t, 5.05, 5.25)) > .35)
        for l, d, (a, b) in (("_d", 0, (2.0, 2.45)), ("_e", .15, (5.4, 5.85))):
            c = L(t, (a - .5, 0), (a - .1, 1), (b + .1, 1), (b + .7, 0)); est = 8 * c - 27 * max(morro(t, a, a + .2), morro(t, b - .2, b)); p.garra(l, 1.5 * onda(2 * f, .1 + d) + 7 * c, 2 * onda(f, d) + 3 * c, 1.5 * onda(2 * f, .2 + d), 0, 2 * onda(2 * f, .25 + d) + 5 * c, 5 * c); p.pinca(l, 3 * onda(2 * f, .3 + d) + est)
        return p

    def passo(self, p, l, f, eixo, A, dur, alto, base=(0, 0)):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar volta por cima. `eixo`: para onde o corpo anda; `base`: quanto o pé pisa mais para fora."""
        f %= 1; e = np.array(eixo, float) * (sinal(l), 1, 1); p.abre(l, *base)
        if f < dur: u = f / dur; k, y = 1 - 2 * u, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .85)
        p.alvo[l][0] = p.alvo[l][0] + e * A * k + (0, y, 0)
    FASES = dict(f_d=0, t_e=.04, f_e=.5, t_d=.54)
    def walk(self, t):
        """O andar comum: as pernas em pares cruzados, o casco balança e as garras acompanham."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .12)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, (0, 0, -1), self.AW, self.DW, 3.4, (-.9, 0))
        p.corpo(.8 * b, 2.6 * a, 2.0 * a, -.7 + .45 * b, 0, .5 * a); p.cabeca(-1 - 1.4 * onda(2 * t, .2), -2.6 * a, -1.6 * a, .5 * b); p.cauda(1, 0, t, 24); p.leque(3 * b)
        for l, d in (("_d", 0), ("_e", .5)): p.garra(l, 4 + 4 * onda(t, .2 + d), 3 * onda(t, .1 + d), 2 * onda(t, .3 + d), 0, 3 * onda(t, .35 + d)); p.pinca(l, -4 + 3 * onda(2 * t, .2))
        return p
    def side(self, t, s):
        """De lado, para a direita dele (`s` = 1) ou para a esquerda (-1): agachado, as pernas de um lado puxam e as do outro empurram, com as garras em guarda."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .12)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, (s, 0, 0), self.AS, self.DS, 3.6, (-2.0, 0))
        p.corpo(1.5 + .6 * b, 1.6 * a, s * (-2.0 + 1.6 * b), -2.0 + .5 * b, 0, .6 * b); p.cabeca(1, -1.6 * a, s * (1.5 - b), .4 * b); p.cauda(6, 0, t, 14); p.leque(5)
        for l, d in (("_d", 0), ("_e", .5)): p.garra(l, 13 + 2.5 * onda(t, .2 + d), 3, 3, 0, 6 + 2 * onda(2 * t, .2 + d), 4); p.pinca(l, 7 + 5 * onda(t, .1 + d))
        return p
    def swim(self, t):
        """Nada como tartaruga: as pernas remam em pares cruzados, a cauda empurra para cima e para baixo e as garras vão à frente, juntas."""
        p = Pose(self); a, b = onda(t), onda(2 * t); p.corpo(2.5 * onda(t, .2), 0, 2.5 * a, .8 * onda(t, .1)); p.cabeca(5 - 2.5 * onda(t, .3), 0, -2 * a, .6); p.cauda(6, 0, t, 0, 46, .13); p.leque(9 + 6 * onda(t, .4))
        for l, d in self.FASES.items():          # a braçada: volta erguida e recolhida, empurra aberta
            f = (t + d) % 1; w = onda(f); r = math.cos(2 * math.pi * f); k = 3.6 if l[0] == "f" else 2.8; p.abre(l, -1.6 - 1.6 * r, 5.4 + 2.6 * r, 0, 1); p.pe(l, (0, 0, 2.2 - k * 1.45 * w), 1)
        for l, d in (("_d", 0), ("_e", .5)): p.garra(l, 14 + 3 * onda(t, .15 + d), 9, 4 * onda(t, .25 + d), 5, 4 * onda(t, .3 + d), 3); p.pinca(l, -11 + 3 * onda(t, d))
        return p

    def pinch(self, t, l):
        """Recua a garra e escancara a pinça, avisando; dispara o braço e ela se fecha em 0,5 s; segura um instante e volta."""
        p = Somada(self); s = sinal(l); o = "_e" if l == "_d" else "_d"; a = K(t, (0, 0), (.28, 1), (.40, .95), (.5, 0), (.95, 0)); b = K(t, (.38, 0), (.5, 1), (.66, .92), (.95, 0)); tre = math.sin(t * 60) * morro(t, .24, .42)
        p.corpo(2.0 * a - 2.5 * b, s * (-7 * a + 9 * b), s * 2 * a, -.6 * a, 1.6 * a - 3.0 * b); p.cabeca(-1.5 * a + 2 * b, s * (6 * a - 7 * b), 0, -1.0 * a + .8 * b); p.cauda(6 * a - 3 * b, s * (6 * a - 8 * b))
        p.garra(l, 15 * a + 13 * b, -15 * a + 17 * b, -6 * a + 5 * b, -5 * a - 6 * b, 11 * a - 5 * b + tre, 8 * a - 8 * b, 5 * b, -1.6 * a + 2.8 * b); p.pinca(l, K(t, (0, 0), (.26, 24), (.42, 28), (.5, -25), (.7, -25), (.95, 0))); p.garra(o, 5 * a, -3 * a - 3 * b); return p
    def grab(self, t):
        """O roubo, sempre com a direita: começa como o beliscão, agarra o que está na mão da presa e puxa para trás num tranco; o jogo já vai somando `hold`, com a garra que carrega."""
        q = self.pinch(min(t, FECHA + .1), "_d"); k = 1 - suave((t - .6) / .22); p = Somada(self); [p.soma(o, *[x * k for x in v]) for o, v in q.items() if not o.startswith("dedo")]; a = K(t, (.6, 0), (.76, 1), (.95, .85), (1.4, 0))
        p.corpo(5 * a, -9 * a, -3 * a, .5 * a, 2.6 * a); p.cabeca(4 * a, 8 * a, 5 * a); p.cauda(8 * a, 9 * a); p.garra("_d", 20 * a, -14 * a, 10 * a, 0, 12 * a, 6 * a, 0, -1.5 * a)
        p.pinca("_d", K(t, (0, 0), (.26, 24), (.42, 28), (.5, -15), (.8, -15), (1.4, 0))); return p
    def hold(self, t):
        """A garra direita carrega o que roubou: erguida, fechada, longe de quem quiser de volta."""
        p = Somada(self); r = onda(t / 2); p.garra("_d", 13 + 1.2 * r, 2, 3, 0, 5 + 1.5 * r, 3); p.pinca("_d", -15); return p
    def jet(self, t, l):
        """Finca o corpo, ergue uma garra e escancara a pinça; a água sai de dentro dela de 0,3 a 1,6 s e o braço treme com a força."""
        p = Somada(self); s = sinal(l); o = "_e" if l == "_d" else "_d"; a = L(t, (0, 0), (.26, 1), (FIM_JATO, 1), (2.0, 0)); j = L(t, (JATO - .02, 0), (JATO + .06, 1), (FIM_JATO - .05, 1), (FIM_JATO + .1, 0)); q = j * math.sin(t * 2 * math.pi * 9); w = j * math.sin(t * 2 * math.pi * 1.5)
        p.corpo(1.5 * a + .25 * q, -s * 3 * a, s * 1.5 * a, -1.6 * a, 1.8 * j + .12 * q); p.cabeca(2 * a, s * 4 * a, 0, -1.2 * a); p.cauda(-3 * a, 0, t * 1.5, 8 * a); p.leque(8 * a); p.garra(l, 26 * a + .7 * q, 2 * a, 2 * a + 1.0 * w, 0, -10 * a + .6 * q, -13 * a, 0, -1.2 * j); p.pinca(l, 20 * a - 5 * morro(t, .16, .34) + 1.2 * q); p.garra(o, 4 * a, -5 * a); return p

    def tranco(self, t):
        """Leva o tranco: o corpo é jogado para trás, a cabeça se encolhe para dentro do casco, as garras sobem e as pernas escorregam."""
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.25, .75), (.5, 0)); b = K(t, (0, 0), (.13, 1), (.29, .7), (.5, 0)); p.corpo(8 * a, 0, 6 * a, .6 * a, 1.4 * a); p.cabeca(-9 * b, 9 * b, -10 * b, -3.6 * b); p.pisca(.02 < t < .3); p.cauda(14 * b, 22 * b); p.leque(10 * b)
        for l in LADOS: p.garra(l, 20 * a, -9 * a, 10 * b, 0, 12 * b); p.pinca(l, 20 * b)
        for l in PERNAS: p.abre(l, -1.0 * a, (1.6 + .9 * sinal(l) * (1 if l[0] == "f" else -1)) * a, 1.2 * a, 1)
        return p
    def flinch(self, t):
        """Só a diferença entre o tranco e ele parado: o jogo a soma ao que ele estiver fazendo, sem salto no primeiro quadro."""
        self.chao = False; p, q = self.tranco(t).resolve(), self.tranco(0).resolve(); r = Somada(self)
        for o, v in p.items(): d = [a - b for a, b in zip(v, q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def death(self, t):
        """As pernas fraquejam e se abrem, ele desaba de barriga, quica uma vez no casco, e as garras, a cabeça e a cauda caem por último."""
        p = Pose(self); a = suave(t / .16); c = min(1.0, max(0.0, (t - .12) / .3)) ** 1.8; i = baque(t, .42); g = suave((t - .3) / .32); j = baque(t, .62, .7); q = suave((t - .62) / .5)
        p.corpo(3.5 * a * (1 - c) + 1.3 * i, 0, 1.6 * morro(t, .05, .5) + 1.0 * i, -10.36 * c + .8 * a * (1 - c) + 1.1 * abs(i) * (t > .42)); p.cabeca(7 * a * (1 - g) - 9.5 * g + 2.2 * j, 7 * q, 4 * q, .8 * a); p.pisca(t > .72); p.cauda(8 * a * (1 - g) + 37 * g - 5 * j, 9 * q); p.leque(8 * q)
        for l, d in (("_d", 0), ("_e", .05)): h = suave((t - .26 - d) / .3); k = baque(t, .56 + d, .8); p.garra(l, 18 * a * (1 - h) + 29.0 * h + 3 * max(0, k), -6 * a, -6 * h + 5 * morro(t, .3, .6), 0, -9.0 * h, -3 * h); p.pinca(l, 14 * a * (1 - q) - 6 * q)
        for l in PERNAS: u = suave((t - (.06 if l[0] == "f" else .1)) / .36); p.abre(l, 2.6 * u, 0, 0)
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
            for o, v in (f(t) if nome == "flinch" else b.pose(nome, t)).items(): q = bones.setdefault(o, dict(rotation=[], position=[])); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
        limpo = {}
        for o, cs in bones.items():
            for c, ks in cs.items():
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.25, position=.03)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__": a, p = montar(Modelo()); print({k: round(v, 2) for k, v in p.items()}, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
