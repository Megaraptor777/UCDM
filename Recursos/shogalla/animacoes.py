"""
As animações do Shogalla. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

Os pés têm alvos, resolvidos por cinemática inversa: o que carrega o corpo fica preso no chão, rola do calcanhar para os dedos e só então sai. `walk` e `charge`
andam pela distância percorrida (`passada`, unidades por volta). As três mordidas (`bite_near`, `bite_far` e `bite_up`) têm os mesmos tempos e fecham a boca em
lugares medidos: o jogo as mistura para ela fechar onde está a presa. Os tempos são os do ShogallaEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import PERNA, Modelo, euler, rot, uni
LADOS = ("_e", "_d"); PESCOCO = ("pescoco1", "pescoco2", "pescoco3", "cabeca"); SOMADAS = ("flinch",)
FECHA = .9                                  # a boca se fecha
FOGO, FIM_FOGO, CHAMA = 1.0, 3.0, 3.6       # as chamas saem, param, e ele se endireita
RECUA, TRANCO, VOLTA = .7, .5, .6           # a rajada: finca os pés, um tranco por bola, volta
MORDIDAS = dict(near=((0, 7.0, -27.0), -62), far=((0, 7.5, -51.0), -40), up=((0, 52.0, -46.0), 4))          # onde a boca se fecha e para onde o focinho aponta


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
JUNTA = {k: np.array(v) for k, v in PERNA.items()}


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {l: [JUNTA["dedos"].copy(), 0.0, 0.0] for l in LADOS}; self.polo = np.array((.12, .15, -1.0))          # a raiz dos dedos (do lado direito), quanto o calcanhar sobe e para onde o pé se vira
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def tronco(self, x=0, y=0, z=0): return self.soma("tronco", x, y, z)
    def pescoco(self, x=0, y=0, z=0, cab=0, cab_y=0, cab_z=0):
        """O pescoço inteiro, repartido pelos três ossos, e a cabeça por cima dele."""
        for o, k in zip(PESCOCO, (.38, .34, .28)): self.soma(o, x * k, y * k, z * k)
        return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Quantos graus a boca abre além da imagem (-6,5 = fechada)."""; self.soma("mandibula", -a); return self.soma("lingua", max(0, a) * .18)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1):
        """x+ levanta a ponta; com `fase`, uma onda corre da raiz para a ponta."""
        for i, k in enumerate((.6, .9, 1.1, 1.2, 1.2)): self.soma(f"cauda{i + 1}", -x * k / 5, y * k / 5); fase is None or self.soma(f"cauda{i + 1}", -onda_x * k / 5 * onda(fase, atraso * (i + 1)), onda_y * k / 5 * onda(fase, atraso * (i + 1)))
        return self
    def pisca(self, a): [self.soma("palpebra" + l, px=sinal(l) * .22 * a, pz=-.22 * a) for l in LADOS]; return self
    def pe(self, l, x=0, y=0, z=0, sobe=None, vira=None):
        """Quanto o pé sai do lugar (para fora, para cima, para trás), quanto o calcanhar sobe e quanto ele aponta para fora."""
        a = self.alvo[l]; a[0] = a[0] + (x, y, z); a[1] = a[1] if sobe is None else sobe; a[2] = a[2] if vira is None else vira; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def orienta(self, o, x, y=0, z=0, peso=1.0):
        """Vira um osso para um giro do mundo (inclina, depois vira e tomba), seja qual for o do pai."""
        A = self.mundo(self.b.m.PAI[o])[0]; R = rot(0, y, 0) @ rot(x, 0, z); v = self.setdefault(o, [0.0] * 6); antes = np.array(v[:3]); novo = np.array(perto(euler(A.T @ R), (0, 0, 0))); v[:3] = [float(k) for k in antes + (novo - antes) * peso]; return self
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def tamanho(self, o): return np.ones(3)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 4.0)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def arrasta(self):
        """Onde a cauda entraria no chão, cada anel se ergue o que falta: ela se arrasta."""
        for i in range(1, 6):
            o = f"cauda{i}"
            for _ in range(3):
                R, V = self.mundo(o); C = V + self.b.CANTOS[o] @ R.T; k = int(C[:, 1].argmin()); falta = .05 - C[k, 1]
                if falta <= 0: break
                self.soma(o, -math.degrees(falta / max(4.0, np.linalg.norm((C[k] - V)[[0, 2]]))))
    def resolve(self):
        self.arrasta(); P = self.b.m.PIVO; A = self.mundo("corpo")[0]; F = uni((A[0, 2], 0, A[2, 2]))          # os joelhos vão para a frente do corpo
        for l, (dedos, sobe, vira) in self.alvo.items():
            s = sinal(l); o1, o2, o3, o4 = (k + l for k in ("coxa", "canela", "pe", "dedos")); M = rot(0, -s * vira, 0) @ rot(-sobe, 0, 0); alvo = dedos * (s, 1, 1) + M @ ((JUNTA["tornozelo"] - JUNTA["dedos"]) * (s, 1, 1)); a, b = P[o2] - P[o1], P[o3] - P[o1]; w = self.polo * (s, 1, 1); G = np.stack([np.cross((0, 1, 0), F), np.array((0, 1.0, 0)), F], 1); q = np.array((0, 0, -1.0)); n0 = np.cross(uni(q - uni(b) * (q @ uni(b))), uni(b))
            R = self.membro(o1, o2, o3, alvo, G @ rot(0, -s * vira, 0) @ w, n0); self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ M); self.soma(o4, max(0.0, sobe) if sobe > 0 else sobe * .5)
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        self.CANTOS = {o: np.concatenate([c["c"] - m.PIVO[o] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T for c in m.cubos if c["osso"] == o]) for o in (f"cauda{i}" for i in range(1, 6))}
        self.m = m; self.AW, self.DW, self.AC, self.DC = 8.4, .62, 10.5, .50; self.passada = dict(walk=2 * self.AW / self.DW, charge=2 * self.AC / self.DC); self.bote = {k: self.alcanca(*v) for k, v in MORDIDAS.items()}
        self.LISTA = dict(idle=(self.idle, 9.0, "loop"), walk=(self.walk, 1.5, "loop"), charge=(self.charge, .8, "loop"), **{"bite_" + k: (lambda t, k=k: self.bite(t, k), 1.8, "once") for k in MORDIDAS}, flame=(self.flame, CHAMA, "once"), **{f"spit{n}": (lambda t, n=n: self.spit(t, n), RECUA + n * TRANCO + VOLTA, "once") for n in (1, 2, 3)},
                          roar=(self.roar, 2.6, "once"), ram=(self.ram, 1.0, "once"), flinch=(self.flinch, .55, "once"), sleep=(self.sleep, 6.0, "loop"), wake=(self.wake, 2.4, "once"), lie=(self.lie, 3.0, "once"), death=(self.death, 3.0, "hold"))
    def pose(self, n, t):
        if n == "flinch": p = self.idle(0).resolve(); [p.soma(o, *v) for o, v in self.flinch(t).items()]; return p
        return self.LISTA[n][0](t).resolve()
    mostra = pose
    def alcanca(self, alvo, mira):
        """Os giros (corpo, tronco, pescoço, cabeça) e o quanto o quadril desce e avança para a boca fechar em `alvo`, com o focinho a `mira` graus."""
        from scipy.optimize import least_squares
        O = ("corpo", "tronco", *PESCOCO)
        def erro(v):
            p = Pose(self)
            for o, a in zip(O, v): p.soma(o, a)
            p.corpo(py=v[6], pz=v[7]); q = p.ponto("cabeca", (0, 64.0, -26.5)) - alvo; R = p.mundo("cabeca")[0]; m = math.degrees(math.atan2(-R[1, 2], R[2, 2])); return [q[1] * 3, q[2] * 3, (m - mira) * .5, *(np.array(v[:6]) - (-20, -12, -8, -8, -8, 0)) * (.22, .2, .13, .13, .13, .06), (v[6] + 3) * .5, (v[7] + 3) * .5]
        r = least_squares(erro, [-30, -20, -10, -10, -10, -5, -4, -4], bounds=([-62, -34, -40, -40, -40, -55, -9, -9], [14, 20, 25, 25, 25, 56, 1, 3])).x; return [round(float(x), 3) for x in r]

    def idle(self, t):
        """Respira fundo, olha para um lado e para o outro, mastiga o ar, balança a cauda e pisca; o peso passa de um pé para o outro."""
        p = Pose(self); f = t / 9; r = onda(3 * f); g = onda(3 * f, .12); olha = L(t, (1.2, 0), (2.2, 1), (3.7, 1), (4.7, 0)) - L(t, (5.4, 0), (6.4, 1), (7.7, 1), (8.7, 0)); w = onda(f, .05)
        p.corpo(.5 * r, 0, -.8 * w, .35 * r - .3, 0, 1.0 * w); p.tronco(1.4 * g, 3 * olha, .5 * w); p.pescoco(-1.6 * g, 20 * olha, 3 * olha, 1.2 * onda(3 * f, .3), 9 * olha); p.boca(-5.0 + 2.2 * r + 9 * morro(t, 4.6, 5.5)); p.cauda(1.5 * onda(3 * f, .25), 0, 2 * f, 22, 2, .1); p.pisca(max(morro(t, 1.0, 1.25), morro(t, 5.2, 5.45), morro(t, 5.6, 5.85)) > .35); return p

    def passo(self, p, l, f, A, dur, alto, calc=34, base=0.0):
        """O pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo e rola para os dedos; no ar volta por cima, com a ponta caída, e se abre para pisar."""
        f %= 1; w = -2 * (1 - dur) / dur * .55
        if f < dur: u = f / dur; z = A * (2 * u - 1); y = 0.0; s = calc * suave((u - .62) / .38) ** 1.3 - 9 * (1 - suave(u / .12))
        else: u = (f - dur) / (1 - dur); z = -A * (-(2 * u ** 3 - 3 * u * u + 1) + w * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + w * (u ** 3 - u * u)); y = alto * math.sin(math.pi * u ** .8) ** 1.1; s = K(u, (0, calc), (.35, calc * 1.05), (.8, -10), (1, -9))
        p.pe(l, -base, y + 10.45 * math.sin(math.radians(max(0, -s))), z, s)          # de ponta erguida, é o calcanhar que encosta
    def walk(self, t):
        """O andar de gigante: o corpo passa por cima do pé que o carrega, afunda a cada pisada, o quadril gira, e a cabeça e a cauda fazem o contrapeso, atrasadas."""
        f = t / 1.5; p = Pose(self); a, c = onda(f), math.cos(2 * math.pi * (f - .31)); b = math.cos(4 * math.pi * (f - .09)); self.passo(p, "_d", f, self.AW, self.DW, 6.2, base=2.6); self.passo(p, "_e", f + .5, self.AW, self.DW, 6.2, base=2.6)
        p.corpo(-3 + 1.0 * b, 5 * math.cos(2 * math.pi * f), -3.2 * c, -2.3 - 1.0 * b, 0, 2.4 * c); p.tronco(-2 + 1.6 * math.cos(4 * math.pi * (f - .17)), -7 * math.cos(2 * math.pi * (f - .04)), 2.6 * c); p.pescoco(-3 - 2.4 * math.cos(4 * math.pi * (f - .24)), 2 * math.cos(2 * math.pi * (f - .1)), 1.5 * c, 4.5 + 2.4 * math.cos(4 * math.pi * (f - .3)), 0, -.8 * c); p.boca(-4.5 + 1.6 * math.cos(4 * math.pi * (f - .3))); p.cauda(3, 0, f + .25, 40, 0, .09); p.cauda(1.5 * math.cos(4 * math.pi * (f - .3))); return p
    def charge(self, t):
        """A investida: o corpo deitado para a frente, a testa baixa como um aríete, a cauda esticada, e passadas longas."""
        f = t / .8; p = Pose(self); c = math.cos(2 * math.pi * (f - .25)); b = math.cos(4 * math.pi * (f - .05)); self.passo(p, "_d", f, self.AC, self.DC, 7.5, 46, 3.4); self.passo(p, "_e", f + .5, self.AC, self.DC, 7.5, 46, 3.4)
        p.corpo(-24 + 2.2 * b, 6 * math.cos(2 * math.pi * f), -3 * c, -4.6 - 1.2 * b, -1, 1.8 * c); p.tronco(-15 + 1.5 * math.cos(4 * math.pi * (f - .12)), -8 * math.cos(2 * math.pi * (f - .04)), 2.4 * c); p.pescoco(-12 - 2 * math.cos(4 * math.pi * (f - .18)), 3 * math.cos(2 * math.pi * f), 0, 10 + 2 * math.cos(4 * math.pi * (f - .24))); p.boca(-6.5); p.cauda(-14 + 3 * math.cos(4 * math.pi * (f - .25)), 0, f + .25, 26, 0, .08); return p
    def ram(self, t):
        """Contra uma parede, andando: a testa bate, ele se sacode e recolhe a cabeça."""
        p = Pose(self); a = K(t, (0, 0), (.14, 1), (.26, .82), (.5, .3), (.62, .45), (1.0, 0)); q = math.sin(t * 40) * morro(t, .13, .6); p.corpo(-15 * a, 0, 1.2 * q, -2.6 * a, -3 * a); p.tronco(-14 * a, 0, 0); p.pescoco(-16 * a, 4 * q, 0, 4 * a, 3 * q); p.boca(-6.5 * a - 5 * (1 - a)); p.cauda(-9 * a, 0, t, 10 * a); self.finca(p, a); return p
    def finca(self, p, a): """Os pés mais abertos, para aguentar."""; [p.pe(l, 1.4 * a, 0, sinal(l) * 1.6 * a, None, 5 * a) for l in LADOS]; return p

    def bite(self, t, onde):
        """Ergue e recolhe a cabeça com a boca escancarada, avisando; desaba com o corpo inteiro e fecha a boca em 0,9 s; sacode a presa e se ergue."""
        p = Pose(self); a = K(t, (0, 0), (.42, 1), (.66, 1.04), (.86, .1), (.95, 0), (1.8, 0)); b = K(t, (.64, 0), (.8, .62), (FECHA, 1), (1.02, 1.03), (1.22, .92), (1.8, 0)); q = math.sin((t - FECHA) * 24) * morro(t, FECHA + .04, 1.42); tre = math.sin(t * 55) * morro(t, .3, .7); v = self.bote[onde]
        p.corpo(9 * a + v[0] * b, 0, 1.2 * q, -2.2 * a + v[6] * b, 2.0 * a + v[7] * b); p.tronco(9 * a + v[1] * b, 2 * q)
        for o, k, g, y in zip(PESCOCO, v[2:6], (7, 5, 4, -13), (2, 3, 3, 5)): p.soma(o, g * a + k * b + (.35 * tre if o == "cabeca" else 0), y * q, .8 * q)
        p.boca(K(t, (0, -5), (.4, 30), (.68, 41), (.82, 38), (FECHA, -6.5), (1.3, -6.5), (1.8, -5))); p.cauda(17 * a + 5 * b, 0, t, 7 * a); p.cauda(0, -9 * q); self.finca(p, max(a, b)); return p

    def flame(self, t):
        """Enche o peito e recua com a boca fechada enquanto os espinhos acendem; escancara a boca e sopra, com o corpo inteiro a tremer, até 3,0 s."""
        p = Pose(self); a = K(t, (0, 0), (.75, 1), (.9, 1), (1.04, 0), (CHAMA, 0)); b = L(t, (.86, 0), (1.08, 1), (FIM_FOGO, 1), (CHAMA, 0)); j = L(t, (FOGO - .05, 0), (FOGO + .08, 1), (FIM_FOGO - .06, 1), (FIM_FOGO + .1, 0)); q = j * math.sin(t * 2 * math.pi * 10); w = j * math.sin(t * 2 * math.pi * 1.1)
        p.corpo(8 * a - 9 * b + .2 * q, 0, .7 * w, -2.5 * a - 3.2 * b + .1 * q, 2.4 * a - 1.4 * b); p.tronco(11 * a - 13 * b + .35 * q, 0, .8 * w); p.pescoco(17 * a - 20 * b + .5 * q, 0, 0, -21 * a + 4 * b + .5 * q); p.boca(K(t, (0, -5), (.3, -6.5), (.84, -6.5), (1.0, 34), (1.2, 37), (2.95, 36), (3.12, 8), (CHAMA, -5)) + .9 * q); p.cauda(17 * a + 8 * b, 0, t * .6, 12 * b, 0); self.finca(p, max(a, b)); return p
    def spit(self, t, n):
        """Finca os pés e enche a garganta; cada bola sai num tranco da cabeça para a frente, e o corpo inteiro volta com ela."""
        fim = RECUA + n * TRANCO; p = Pose(self); s = RECUA + TRANCO * np.arange(n); g = L(t, (0, 0), (.4, 1), (fim - .1, 1), (fim + VOLTA, 0)); a = K(t, (0, 0), (.45, 1), (RECUA - .1, 1.05), *[(x, y) for u in s for x, y in ((u + .02, -.55), (u + .13, -.75), (u + TRANCO * .62, .55 if u < s[-1] else -.1), (u + TRANCO - .1, .8 if u < s[-1] else 0))], (fim + VOLTA, 0)); f = max(0.0, -a); a = max(0.0, a); c = sum(baque(t, u, .8) for u in s)
        p.corpo(6 * a - 9 * f + 1.2 * c, 0, 0, -2.2 * g, 1.6 * a - 2.6 * f + .9 * c); p.tronco(8 * a - 12 * f + 1.5 * c); p.pescoco(15 * a - 20 * f, 0, 0, -10 * a - 6 * f + 4 * c); p.boca(K(t, (0, -5), (.35, -6.5), *[(x, y) for u in s for x, y in ((u - .09, 4), (u, 37), (u + .16, 26), (u + TRANCO * .64, -2))], (fim + VOLTA, -5))); p.cauda(9 * a + 9 * f, 0, t, 6 * g); self.finca(p, g); return p
    def roar(self, t):
        """Abaixa-se tomando fôlego, joga a cabeça para trás e ruge com o corpo todo tremendo; a cauda chicoteia; volta encarando a presa."""
        p = Pose(self); a = K(t, (0, 0), (.38, 1), (.55, .8), (.72, 0), (2.6, 0)); b = K(t, (.42, 0), (.74, 1.06), (.95, 1), (1.85, 1), (2.6, 0)); j = L(t, (.55, 0), (.72, 1), (1.8, 1), (2.05, 0)); q = j * math.sin(t * 2 * math.pi * 11); w = j * math.sin(t * 2 * math.pi * 1.6)
        p.corpo(-11 * a + 9 * b + .25 * q, 0, 1.0 * w, -4.5 * a - 1.2 * b + .12 * q, -1.5 * a + 1.5 * b); p.tronco(-9 * a + 10 * b + .4 * q, 3 * w); p.pescoco(-14 * a + 26 * b + .6 * q, 7 * w, 0, 8 * a + 9 * b + .7 * q, 3 * w); p.boca(K(t, (0, -5), (.35, 6), (.72, 42), (1.8, 40), (2.1, 6), (2.6, -5)) + 1.1 * q); p.cauda(6 * a + 24 * b, 0, t * 1.1, 46 * j, 6 * j, .12); self.finca(p, max(a, b)); return p

    def deita(self, p, k, cab, tr=0.0, vira=1.0, respira=0.0):
        """Deitado de barriga (`k` = o corpo, `cab` = o pescoço e a cabeça), as pernas dobradas ao lado e o pescoço enroscado para a esquerda dele, com o queixo no chão."""
        p.corpo(-3 * k, 0, 0, -12.4 * k, 0); p.soma("tronco", py=-2.1 * k); p.orienta("tronco", (-95 + respira) * k + tr, 9 * vira * k); [p.orienta(o, x * cab, y * vira * cab) for o, x, y in (("pescoco1", -87, 26), ("pescoco2", -76, 56), ("pescoco3", -52, 84), ("cabeca", -4, 106))]
        p.polo = p.polo * (1 - k) + np.array((.75, 1.0, -.5)) * k; [p.pe(l, 4.4 * k, 0, -3.6 * k, 0, 14 * k) for l in LADOS]; return p
    def sleep(self, t):
        """Dorme enroscado: só o peito sobe e desce, e a ponta da cauda se mexe."""
        r = onda(t / 6); p = self.deita(Pose(self), 1, 1, 0, 1, 1.2 * r); p.corpo(.25 * r, 0, 0, .28 * (1 + r)); p.boca(-6.5); p.pisca(1); self.enrosca(p, 1); p.soma("cauda4", 0, 2.5 * onda(t / 6, .2)); p.soma("cauda5", 0, 4 * onda(t / 6, .3)); return p
    def enrosca(self, p, k):
        """A cauda no chão, enrolada para o mesmo lado da cabeça."""
        for o, x, y in (("cauda1", 4.0, 14), ("cauda2", 1.0, 36), ("cauda3", -7.0, 58), ("cauda4", -1.0, 80), ("cauda5", 4.0, 100)): p.orienta(o, x * k, y * k, 0, k)
        return p
    def lie(self, t):
        """Agacha, deita o peito, e por último enrosca o pescoço e a cauda e fecha os olhos."""
        k = suave(t / 1.6); c = suave((t - .7) / 2.0); p = self.deita(Pose(self), k, c); p.boca(-5 - 1.5 * c + 12 * morro(t, .2, 1.4)); p.corpo(-4 * morro(t, 0, 1.6)); self.enrosca(p, suave((t - .4) / 2.4)); p.pisca(t > 2.4 or .9 < t < 1.1); return p
    def wake(self, t):
        """Abre os olhos, ergue a cabeça de uma vez, firma os pés e se levanta."""
        c = 1 - suave((t - .15) / .95); k = 1 - suave((t - .75) / 1.35); p = self.deita(Pose(self), k, c); p.corpo(-9 * morro(t, .7, 2.0)); p.pescoco(8 * morro(t, .5, 1.6), 0, 0, 5 * morro(t, .5, 1.5)); p.boca(-6.5 + 1.5 * suave(t / 2) + 16 * morro(t, .35, 1.3)); self.enrosca(p, 1 - suave((t - .2) / 1.7)); p.pisca(t < .12); return p

    def tranco(self, t):
        """Leva o tranco: a cabeça é jogada para trás e para o lado, o tronco vai atrás e o corpo cede nos joelhos."""
        p = Pose(self); a = K(t, (0, 0), (.1, 1), (.26, .6), (.55, 0)); b = K(t, (0, 0), (.07, 1), (.2, .55), (.36, -.12), (.55, 0)); p.corpo(3 * a, 0, 2.2 * a, -1.4 * a, 1.3 * a); p.tronco(5 * a, -5 * a, 2 * a); p.pescoco(11 * b, -12 * b, 5 * b, 5 * b, -8 * b); p.boca(16 * a); p.pisca(.02 < t < .3); p.cauda(7 * a, 12 * a); return p
    def flinch(self, t):
        """Só a diferença entre o tranco e ele parado: o jogo a soma ao que ele estiver fazendo, sem salto no primeiro quadro."""
        p, q = self.tranco(t).resolve(), self.tranco(0).resolve(); r = Somada(self)
        for o, v in p.items(): d = [a - b for a, b in zip(v, q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def death(self, t):
        """Um último urro para o alto, os joelhos cedem, e ele desaba para a frente: o peito bate, depois o queixo, e por fim a cauda."""
        p = Pose(self); a = K(t, (0, 0), (.3, 1), (.62, .9), (1.15, 0)); k = min(1.0, max(0.0, (t - .45) / .85)) ** 2.1; c = min(1.0, max(0.0, (t - .62) / .92)) ** 2.3; i, j = baque(t, 1.3), baque(t, 1.54, .8); tomba = suave((t - 1.5) / .7)
        p.corpo(-3 * k + 3 * a, 0, 3 * morro(t, .4, 1.4) + 1.0 * tomba, -12.4 * k - 2.2 * a * (1 - k) + .9 * abs(i) * (t > 1.3), -5 * k); p.soma("tronco", py=-2.1 * k); p.orienta("tronco", 9 * a - 94 * k + 2.2 * abs(i) * (t > 1.3), -5 * k, 0)
        for o, x, y, g in (("pescoco1", -86, -10, 17), ("pescoco2", -73, -17, 25), ("pescoco3", -49, -24, 32), ("cabeca", -2, -32, 36)): p.orienta(o, x * c + g * a + (5 * abs(j) if t > 1.54 else 0), y * c)
        p.boca(K(t, (0, -5), (.28, 36), (.6, 32), (1.3, 12), (1.56, -5), (1.75, 0), (3, -2))); p.pisca(t > 1.9); p.polo = p.polo * (1 - k) + np.array((.8, 1.0, -.4)) * k; [p.pe(l, 4.4 * k, 0, (-1.6 if l == "_d" else -4.2) * k, 0, 16 * k) for l in LADOS]
        e = suave((t - 1.0) / .75); p.cauda(8 * a, 0)
        for o, x, y in (("cauda1", 5.0, 3), ("cauda2", 1.0, 8), ("cauda3", -7.0, 15), ("cauda4", -5.0, 22), ("cauda5", -4.0, 28)): p.orienta(o, x + 6 * max(0, baque(t, 1.75, .8)), y, 0, e)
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
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.04)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__": a, p = montar(Modelo()); print({k: round(v, 2) for k, v in p.items()}, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
