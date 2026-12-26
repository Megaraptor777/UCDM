"""
As animações do Bogaras. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5:
graus, x+ levanta o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

As seis patas têm alvos, resolvidos por cinemática inversa: enquanto carregam o corpo, ficam presas no chão. `walk`, `run` e `swim` são tocadas pela
distância percorrida (`passada`, unidades por volta). `bite_r`, `bite_l`, `shock`, `roar` e `flinch` mexem só no pescoço, na cabeça, na cauda e nos leques: o jogo
as soma ao que as patas estiverem fazendo, em terra ou nadando. Os tempos são os do BogarasEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import PATAS, Modelo, ao_longo, euler, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("bite_r", "bite_l", "shock", "roar"); BASE = {1: "torax", 2: "corpo", 3: "anca"}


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


BAIXA = 4.5          # quanto o corpo desce em terra, para os joelhos dobrarem
# em pé: de lado e z do tornozelo; para onde aponta o pé (de lado, para baixo, para trás)
APOIO = {1: ((15.6, -10.2), (.90, -.47, -.34)), 2: ((14.3, 5.8), (.93, -.47, .02)), 3: ((12.4, 18.2), (.84, -.47, .36))}


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {(n, l): (np.array([*b.PE[n]]), np.array(APOIO[n][1], float), 0.0) for n in PATAS for l in LADOS}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def pescoco(self, x=0, y=0, z=0):
        """Dobra o pescoço inteiro, da gola à nuca; a cabeça vai junto."""
        for o, k in (("pescoco1", .24), ("pescoco2", .24), ("pescoco3", .26), ("nuca", .26)): self.soma(o, x * k, y * k, z * k)
        return self
    def cabeca(self, x=0, y=0, z=0): self.soma("nuca", x * .3, y * .35, z * .4); return self.soma("cabeca", x * .7, y * .65, z * .6)
    def boca(self, a): """0 = como na imagem, aberta; -30 = fechada."""; return self.soma("queixo", -a)
    def guelras(self, a): """a+ abre os leques do canto da boca."""; self.soma("guelra_d", 0, a); return self.soma("guelra_e", 0, -a)
    def abas(self, a): """a+ abre a nadadeira dos braços para fora."""; self.soma("aba_d", 0, a); return self.soma("aba_e", 0, -a)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1):
        """x+ levanta a ponta; com `fase`, uma onda corre da anca para o leque."""
        for i, (o, k) in enumerate((("cauda1", .6), ("cauda2", .7), ("cauda3", 1.0), ("cauda4", 1.2), ("leque", 1.5))): self.soma(o, -x * k / 5, y * k / 5); fase is None or self.soma(o, -onda_x * k / 5 * onda(fase, atraso * i + .25), onda_y * k / 5 * onda(fase, atraso * (i + 1)))
        return self
    def pata(self, n, l, pos=None, eixo=None, preso=None, soma=(0, 0, 0)):
        """`pos`: o tornozelo (de lado, altura, z) e `eixo`: para onde aponta o pé, os dois medidos do lado direito; `preso`: 0 no chão, 1 no corpo."""
        a, e, w = self.alvo[n, l]; self.alvo[n, l] = ((a if pos is None else np.array(pos, float)) + soma, e if eixo is None else uni(eixo), w if preso is None else preso); return self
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
        for (n, l), (pos, eixo, w) in self.alvo.items():
            s = sinal(l); lado = np.array([s, 1, 1]); o1, o2, o3 = (f"{o}{n}{l}" for o in ("coxa", "canela", "pe")); A, V = self.mundo(BASE[n]); C = self.b.P0[BASE[n]]; alvo, e = pos * lado, eixo * lado; polo = np.array([.62 * s, .78, 0]); u0 = uni(P[o3] - P[o1]); n0 = np.cross(uni(polo - u0 * (polo @ u0)), u0)
            if w > 0: alvo, e, polo = alvo * (1 - w) + (V + A @ (alvo - C)) * w, uni(e * (1 - w) + (A @ e) * w), uni(polo * (1 - w) + (A @ polo) * w)
            for _ in range(4):          # nada entra no chão
                R = self.membro(o1, o2, o3, alvo, polo, n0); M = ao_longo(e, (0, 0, 1) if abs(e[2]) < .8 else (0, 1, .3)) @ ao_longo(self.b.m.pontos[n][3] * lado - self.b.m.pontos[n][2] * lado).T; self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ M); y = self.baixo(o3)
                if y > -.02 or not self.b.chao: break
                alvo = alvo - (0, y, 0)
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.P0 = P; self.CANTOS = {}; self.chao = True
        for c in m.cubos: self.CANTOS.setdefault(c["osso"], []).append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}; self.PE = {}
        for n in PATAS:          # a altura do tornozelo que deixa as garras encostadas no chão
            M = ao_longo(uni(APOIO[n][1])) @ ao_longo(m.pontos[n][3] - m.pontos[n][2]).T; (x, z), _ = APOIO[n]; self.PE[n] = (x, -(self.CANTOS[f"pe{n}_d"] @ M[1]).min(), z)
        self.AW, self.DW, self.AR, self.DR = 6.2, .54, 7.2, .32; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, swim=70.0)
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), float=(self.float_, 4.0, "loop"), swim=(self.swim, 1.0, "loop"), climb=(self.climb, 1.0, "loop"),
                          bite_r=(lambda t: self.bite(t, 1), .8, "once"), bite_l=(lambda t: self.bite(t, -1), .8, "once"), shock=(self.shock, 1.1, "once"), roar=(self.roar, 1.7, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 1.0, "hold"))
    def pose(self, n, t):
        if n == "flinch": self.chao = False; p = self.idle(0).resolve(); [p.soma(o, *v) for o, v in self.flinch(t).items()]; return p
        p = self.LISTA[n][0](t)
        if n in SOMADAS: return p
        self.chao = n not in ("float", "swim", "climb", "flinch"); return p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o corpo parado."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.idle(0); q = self.LISTA[n][0](t); [p.soma(o, *v) for o, v in q.items()]; self.chao = True; return p.resolve()

    def idle(self, t):
        """Respira fundo, com o pescoço alto; olha para um lado e para o outro e a cauda balança devagar."""
        p = Pose(self); f = t / 6; r = onda(2 * f); olha = L(t, (.6, 0), (1.3, 1), (2.3, 1), (2.9, 0)) - .8 * L(t, (3.7, 0), (4.4, 1), (5.2, 1), (5.8, 0))
        p.corpo(.5 * r, 0, .5 * onda(f), -BAIXA + .3 * r, 0, .3 * onda(f)); p.pescoco(-4 + 1.8 * onda(2 * f, .08), 16 * olha, -3 * olha); p.cabeca(-9 + 1.5 * onda(2 * f, .2), 14 * olha, -4 * olha); p.boca(-20 + 3 * onda(2 * f, .1)); p.guelras(3 * onda(2 * f, .15)); p.abas(-14 + 2 * r); p.cauda(-3 + 2 * r, 0, f, 22, 3); return p

    def passo(self, p, n, l, f, A, dur, alto):
        """Uma pata na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo, no ar volta por cima com o pé pendurado."""
        f %= 1; e0 = np.array(APOIO[n][1], float); caido = np.array([.62, -.78, .25])
        if f < dur: z = A * (2 * f / dur - 1); s = suave((f / dur - .75) / .25); p.pata(n, l, eixo=e0 * (1 - .35 * s) + caido * .35 * s, soma=(-.5 * abs(z / A), 1.1 * s, z)); return
        u = (f - dur) / (1 - dur); z = A * (1 - 2 * (u - .1 * math.sin(2 * math.pi * u))); s = math.sin(math.pi * u); q = max(.35 * (1 - u), s ** .8 * (1 - u ** 3)); p.pata(n, l, eixo=e0 * (1 - q) + caido * q, soma=(1.4 * s - .5 * abs(z / A), alto * s ** 1.1 + 1.1 * (1 - u) ** 2, z))
    def seis(self, p, f, A, dur, alto, onda_=.07):
        """Marcha de tripé: a da frente, a do meio do outro lado e a de trás pisam quase juntas, num fio de atraso de trás para a frente."""
        for l, d in (("_d", 0), ("_e", .5)):
            for n in PATAS: self.passo(p, n, l, f + d + (.5 if n == 2 else 0) - (3 - n) * onda_, A, dur, alto)
    def walk(self, t):
        p = Pose(self); f = t; self.seis(p, f, self.AW, self.DW, 3.4); a, b = onda(f, .05), onda(2 * f, .1)
        p.corpo(.6 * b, 2.6 * a, 1.6 * a, -BAIXA - .3 + .35 * b, 0, .35 * a); p.soma("torax", 0, -4.0 * a, -1.6 * a); p.soma("anca", 0, 4.0 * onda(f, .2)); p.pescoco(-7 + 1.6 * onda(2 * f, .2), 3.0 * a); p.cabeca(-6 - 1.2 * onda(2 * f, .2), 1.5 * a); p.boca(-19 + 2 * b); p.abas(-14 + 4 * b); p.guelras(2 * b); p.cauda(-3 + 2 * b, 0, f, 34, 0, .12); return p
    def run(self, t):
        """Corre baixo, com o pescoço esticado para a presa, a boca entreaberta e o corpo serpenteando."""
        p = Pose(self); f = t; self.seis(p, f, self.AR, self.DR, 4.6, .06); a, b = onda(f, .05), onda(2 * f, .1)
        p.corpo(-1.5 + 1.0 * b, 4.0 * a, 2.6 * a, -BAIXA - 2.0 + .7 * b, 0, .5 * a); p.soma("torax", 0, -7.0 * a, -2.4 * a); p.soma("anca", 0, 7.0 * onda(f, .2)); p.pescoco(-30 + 3 * onda(2 * f, .2), 5.0 * a); p.cabeca(13 - 2.5 * onda(2 * f, .2), 2.5 * a); p.boca(-8 + 4 * b); p.abas(2 + 8 * b); p.guelras(6 + 4 * b); p.cauda(3 + 3 * b, 0, f, 52, 0, .12); return p

    def nado(self, p, f, forca, l, n, s):
        """Uma pata recolhida, remando de leve: a onda passa das da frente para as de trás."""
        H = self.m.pontos[n][0]; r = onda(f, .16 * n + (.5 if l == "_e" else 0)); q = onda(f, .16 * n + .2 + (.5 if l == "_e" else 0)); p.pata(n, l, H + ((8.2, -10.5, 11.5), (8.6, -10.0, 10.5), (6.4, -8.0, 12.5))[n - 1] * np.array([1, 1, 1.0]) + np.array([.8 * q, 1.6 * r, 2.6 * q]) * forca, (.42 + .1 * r, -.42 + .22 * r * forca, .85), 1.0)
    def swim(self, t):
        """Nada de corpo inteiro: a onda nasce no peito, cresce até o leque da cauda, e a cabeça corta a água quase parada."""
        p = Pose(self); f = t; [self.nado(p, f, .7, l, n, sinal(l)) for l in LADOS for n in PATAS]; p.corpo(-9 + .8 * onda(2 * f), 7.0 * onda(f, .05), 3.0 * onda(f, .1), -1.5, 0, 1.1 * onda(f, .3)); p.soma("torax", 0, -9.0 * onda(f, -.02), -2 * onda(f)); p.soma("anca", 2, 13.0 * onda(f, .17)); p.pescoco(-42, -6.0 * onda(f, .03)); p.cabeca(23, 5.0 * onda(f, .05)); p.boca(-23); p.abas(-20 + 6 * onda(2 * f)); p.guelras(-3 + 3 * onda(2 * f)); p.cauda(0, 0, f, 74, 0, .085); return p
    def float_(self, t):
        """Parado na água: sustenta-se remando devagar, com o pescoço erguido e a cauda abanando."""
        p = Pose(self); f = t / 4
        for l in LADOS:
            for n in PATAS: H = self.m.pontos[n][0]; d = .17 * n + (.5 if l == "_e" else 0); r, q = onda(2 * f, d), onda(2 * f, d + .25); p.pata(n, l, H + ((10.2, -14.0, 3.5), (10.2, -13.5, 5.0), (8.0, -11.5, 8.5))[n - 1] + np.array([1.2 * q, 1.4 * r, 3.0 * q]), (.6, -.6 + .3 * r, .42 - .3 * q), 1.0)
        p.corpo(-3 + 1.2 * onda(f), 2 * onda(f, .1), 1.6 * onda(f, .3), -1 + .7 * onda(2 * f), 0, .4 * onda(f)); p.soma("torax", 0, -2.5 * onda(f, .05)); p.soma("anca", 0, 4 * onda(f, .2)); p.pescoco(-20 + 2 * onda(2 * f, .1), 5 * onda(f, .3)); p.cabeca(6, 4 * onda(f, .35)); p.boca(-22 + 2 * onda(2 * f)); p.abas(-4 + 10 * onda(2 * f, .1)); p.guelras(4 * onda(2 * f, .2)); p.cauda(0, 0, 2 * f, 44, 0, .1); return p
    def climb(self, t):
        """Sobe a margem: as mãos se alternam, agarram no alto e puxam; as outras patas empurram e a cauda bate."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .5)):
            g = (f + d) % 1; H = self.m.pontos[1][0]; u = suave(g / .4); v = suave((g - .4) / .6); z = -12.5 * u + 12.0 * v; y = -9 + 7.5 * math.sin(math.pi * min(1, g / .4)) - 5.0 * v; p.pata(1, l, H + (6.5, y, 1.5 + z), (.62, -.55 + .5 * math.sin(math.pi * min(1, g / .4)), -.55), 1.0)
            for n in (2, 3): H = self.m.pontos[n][0]; r, q = onda(f, d + .2 * n), onda(f, d + .2 * n + .25); p.pata(n, l, H + ((8.0, -13.5, 5.0) if n == 2 else (6.0, -12.5, 9.0)) + np.array([0, 1.8 * r, 4.0 * q]), (.65, -.65, .35), 1.0)
        a = onda(f, .1); p.corpo(24 + 2.5 * onda(2 * f), 4 * a, 5 * a, 1.5 + .6 * onda(2 * f, .1)); p.soma("torax", 3, -5 * a, -3 * a); p.soma("anca", 6, 5 * a); p.pescoco(-26, 4 * a); p.cabeca(-2, 3 * a); p.boca(-14 + 3 * onda(2 * f)); p.abas(8); p.guelras(5); p.cauda(-6, 0, f, 60, 0, .1); return p

    def bite(self, t, s):
        """O pescoço se encolhe em S abrindo a boca (0,25 s), dispara para a frente e fecha a mandíbula (0,4 s); depois arranca, sacudindo a cabeça."""
        p = Pose(self); a = K(t, (0, 0), (.24, 1), (.3, .85), (.4, 0), (.8, 0)); b = K(t, (.26, 0), (.4, 1), (.52, .93), (.8, 0)); puxa = morro(t, .42, .78); sac = math.sin((t - .42) * 24) * puxa; i = baque(t, .4, 1.0); boca = K(t, (0, 0), (.24, 24), (.35, 29), (.4, -10), (.56, -10), (.8, 0))
        for o, u, v in (("pescoco1", 13, -27), ("pescoco2", 11, -25), ("pescoco3", -3, -17), ("nuca", -14, -2)): p.soma(o, u * a + v * b + (3 * i if o == "nuca" else 0), s * (4 * a - 2.5 * b) + 2.5 * sac)
        p.soma("cabeca", 3 * a + 44 * b + 8 * puxa, s * (5 * a - 3 * b) + 8 * sac, s * (10 * b * (1 - puxa) - 4 * a) + 5 * sac); p.boca(boca); p.guelras(4 * b); p.cauda(6 * b, s * 10 * a - s * 14 * b); return p
    def shock(self, t):
        """Junta a carga (0,4 s): o corpo se retesa e os leques se armam. Na descarga eles se abrem de uma vez e o corpo inteiro convulsiona."""
        p = Pose(self); a = L(t, (0, 0), (.34, 1), (.4, 1), (.5, 0)); b = K(t, (.36, 0), (.44, 1), (.7, .85), (1.1, 0)); tr = math.sin(t * 95) * (.35 * a + 1.0 * b); tr2 = math.sin(t * 95 + 2) * (.35 * a + 1.0 * b)
        p.pescoco(9 * a - 6 * b + 1.6 * tr, 3.0 * tr2, 2.5 * tr); p.cabeca(-8 * a + 16 * b + 2 * tr2, 2.5 * tr, 5 * tr2); p.boca(-4 * a + 20 * b); p.guelras(12 * a + 56 * b + 6 * tr); p.abas(12 * a + 52 * b + 7 * tr2); p.soma("torax", 0, 1.2 * tr, 0); p.soma("anca", 0, 1.6 * tr2); p.soma("barba", -10 * a + 22 * b + 5 * tr); p.cauda(10 * a + 14 * b + 5 * tr, 16 * tr2); return p
    def roar(self, t):
        """Ergue o pescoço e ruge para a presa nova, com a cabeça balançando; os leques ficam quietos."""
        p = Pose(self); a = K(t, (0, 0), (.28, 1), (.42, .5), (1.7, 0)); b = K(t, (.25, 0), (.45, 1), (1.2, .95), (1.7, 0)); v = math.sin(t * 34) * b; p.pescoco(15 * a - 11 * b + .8 * v, 7 * onda(t / 1.1, .3) * b); p.cabeca(9 * a + 10 * b + 1.2 * v, 6 * onda(t / 1.1, .35) * b, 2 * v); p.boca(-6 * a + 25 * b + 1.5 * v); p.soma("barba", 8 * v); p.cauda(8 * b, 10 * onda(t / 1.1) * b); return p
    def tranco(self, t):
        """Leva o tranco: o corpo todo é jogado, as patas perdem o chão, a boca escancara e a cauda chicoteia atrás; dura o empurrão inteiro."""
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.25, .78), (.5, 0)); b = K(t, (0, 0), (.13, 1), (.29, .72), (.5, 0)); p.corpo(4 * a, 0, 5 * a, .5 * a, 1.4 * a); p.soma("torax", 3 * a, 4 * a); p.soma("anca", -4 * a, -5 * a); p.pescoco(13 * b, -20 * b, 7 * b); p.cabeca(9 * b, -14 * b, 11 * b); p.boca(18 * a); p.guelras(26 * a); p.abas(16 * a); p.cauda(12 * b, 28 * b)
        for l in LADOS:
            s = sinal(l)
            for n, h, z in ((1, 4.0 + 1.2 * s, -3.0 + s), (2, 2.6 - 1.2 * s, 1.6 * s), (3, 2.0 + .9 * s, 2.8 - s)): p.pata(n, l, preso=1, soma=(0, h * a, z * a))
        return p
    def flinch(self, t):
        """Só a diferença entre o tranco e ele parado: o jogo a soma ao que ele estiver fazendo, sem salto no primeiro quadro."""
        self.chao = False; p, q = self.tranco(t).resolve(), self.tranco(0).resolve(); r = Somada(self)
        for o, v in p.items(): d = [a - b for a, b in zip(v, q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def death(self, t):
        """As patas cedem uma a uma, ele desaba sobre a barriga, o pescoço cai para o lado e a cauda murcha."""
        p = Pose(self); a = suave(t / .3); c = min(1.0, max(0.0, (t - .1) / .4)) ** 1.8; q = min(1.0, max(0.0, (t - .22) / .43)) ** 1.8; i = baque(t, .5); j = baque(t, .65)
        p.corpo(4 * a * (1 - c) - 11 * c * 0 - 9 * c, 0, 9 * c + 1.5 * i, -BAIXA - 14.6 * c + .5 * max(0, i)); p.soma("torax", 3 * c); p.soma("anca", 5 * c)
        for o, x, y in (("pescoco1", -19, 17), ("pescoco2", -20, 17), ("pescoco3", -19, 17), ("nuca", -4, 12)): p.soma(o, 9 * a * (1 - q) + x * q, y * q)
        p.soma("cabeca", 24 * q + 3 * j, 9 * q, 24 * q); p.boca(8 * a * (1 - q) - 9 * q); p.guelras(10 * a - 14 * q); p.abas(-24 * c); p.cauda(-3 * c + 4 * a * (1 - c), -40 * c)
        for l in LADOS:
            for n in PATAS: d = np.array(self.PE[n]); s = sinal(l); p.pata(n, l, d + np.array([(7.0, 6.6, 6.2)[n - 1], 0, (-1.5, 1.0, 3.0)[n - 1] + .8 * s]) * c, np.array(APOIO[n][1]) + np.array([0, .33, .1 * s]) * c)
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
