"""
As animações do Terrashark. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5:
graus, x+ levanta o que aponta para a frente, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

As patas têm alvos, resolvidos por cinemática inversa: enquanto carregam o corpo, ficam presas no chão. `walk`, `run` e `swim` são tocadas pela distância
percorrida (`passada`, unidades por volta). As de SOMADAS e a de levar dano mexem só no corpo, na cabeça e na cauda: o jogo as soma ao que ele estiver fazendo. O bote em
terra são três seguidas, e cada uma começa onde a outra acaba: `crouch` (o aviso), `leap` (no ar) e `land` (a boca fecha). Os tempos são os do
TerrasharkEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ATRAS, FRENTE, LADO, Modelo, euler, p as ponto, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("bite_swim", "coil", "surge", "surge_bite", "frenzy", "roar"); PE = {1: "mao", 2: "pe"}; BASE = {1: "corpo", 2: "anca"}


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


TORNOZELO = {1: ponto(*FRENTE[2], LADO[1]), 2: ponto(*ATRAS[3], LADO[2])}          # onde fica a junta de cada pé, parado
class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {(n, l): [TORNOZELO[n].copy(), 0.0, 0.0, 0.0] for n in PE for l in LADOS}          # junta do pé, giro do pé, giro do tarso, preso ao corpo
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def cabeca(self, x=0, y=0, z=0):
        """Vira o pescoço e a cabeça juntos."""
        self.soma("pescoco", x * .4, y * .45, z * .35); return self.soma("cabeca", x * .6, y * .55, z * .65)
    def boca(self, a): """0 = como na imagem, entreaberta; -13 = fechada."""; return self.soma("queixo", -a)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, atraso=.12):
        """x+ levanta a ponta; com `fase`, uma onda corre da anca para o leque."""
        for i, (o, k) in enumerate((("cauda1", .8), ("cauda2", 1.0), ("cauda3", 1.1), ("leque", 1.3))): self.soma(o, -x * k / 4, y * k / 4); fase is None or self.soma(o, 0, onda_y * k / 4 * onda(fase, atraso * (i + 1)))
        return self
    def pata(self, n, l, d=(0, 0, 0), pe=0.0, tarso=0.0, preso=None):
        """`d`: quanto o pé sai do lugar (para fora, para cima, para trás); `preso`: 0 no chão, 1 no corpo."""
        a = self.alvo[n, l]; a[0] = a[0] + np.array(d, float); a[1] += pe; a[2] += tarso; a[3] = a[3] if preso is None else preso; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def tamanho(self, o): return np.ones(3)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.0)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def baixo(self, o): """A menor altura das caixas deste osso."""; A, V = self.mundo(o); return V[1] + (self.b.CANTOS[o] @ A[1]).min()
    def resolve(self):
        P = self.b.m.PIVO
        for (n, l), (pos, g, gt, w) in self.alvo.items():
            s = sinal(l); lado = np.array([s, 1, 1]); A, V = self.mundo(BASE[n]); C = P[BASE[n]]; alvo = pos * lado; polo = np.array([0, 0, 1.0 if n == 1 else -1.0]); M = rot(g, 0, 0); q = rot(gt, 0, 0) @ (P["tarso_d"] - P["pe_d"]) if n == 2 else None
            if w > 0: alvo, polo = alvo * (1 - w) + (V + A @ (alvo - C)) * w, uni(polo * (1 - w) + (A @ polo) * w); M = A @ M if w > .5 else M; q = None if q is None else uni(q * (1 - w) + (A @ q) * w) * np.linalg.norm(q)
            o = ("braco", "antebraco", "mao") if n == 1 else ("coxa", "canela", "tarso"); o1, o2, o3 = (k + l for k in o); a, b = P[o2] - P[o1], P[o3] - P[o1]; n0 = np.cross(uni((a - b * (a @ b) / (b @ b)) * (1, 1, 1)), uni(b))
            for _ in range(4):          # nada entra no chão
                R = self.membro(o1, o2, o3, alvo if q is None else alvo + q * (1, 1, 1), polo, n0)
                if n == 2: v0 = P["pe_d"] - P["tarso_d"]; S = quadro(-q, (1, 0, 0)) @ quadro(v0, (1, 0, 0)).T; self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ S); R = S
                self.setdefault(PE[n] + l, [0.0] * 6)[:3] = euler(R.T @ M); y = self.baixo(PE[n] + l)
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
        self.AW, self.DW, self.AR, self.DR = 5.6, .60, 8.4, .38; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, swim=46.0)
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), float=(self.float_, 4.0, "loop"), swim=(self.swim, 1.0, "loop"), climb=(self.climb, 1.0, "loop"),
                          bite_r=(lambda t: self.bite(t, 1), .7, "once"), bite_l=(lambda t: self.bite(t, -1), .7, "once"), crouch=(self.crouch, .5, "hold"), leap=(self.leap, .5, "hold"), land=(self.land, .55, "once"),
                          bite_swim=(self.bite_swim, .7, "once"), coil=(self.coil, .4, "hold"), surge=(self.surge, .5, "hold"), surge_bite=(self.surge_bite, .5, "once"), frenzy=(self.frenzy, 1.0, "loop"), roar=(self.roar, 1.4, "once"), flinch=(self.flinch, .5, "once"),
                          death=(self.death, 1.1, "hold"), death_swim=(self.death_swim, 2.0, "hold"))
    def pose(self, n, t):
        if n == "flinch": self.chao = False; p = self.idle(0).resolve(); [p.soma(o, *v) for o, v in self.flinch(t).items()]; return p
        p = self.LISTA[n][0](t)
        if n in SOMADAS: return p
        self.chao = n not in ("float", "swim", "climb", "death_swim", "flinch"); return p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o que ele estaria fazendo."""
        if n not in SOMADAS: return self.pose(n, t)
        nada = n in ("bite_swim", "coil", "surge", "surge_bite"); p = self.swim(t) if nada else self.run(t * 1.2) if n == "frenzy" else self.idle(0); q = self.LISTA[n][0](t); [p.soma(o, *v) for o, v in q.items()]; self.chao = not nada; return p.resolve()

    def idle(self, t):
        """Respira pesado, fareja para um lado e para o outro, e a cauda balança devagar."""
        p = Pose(self); f = t / 6; r = onda(2 * f); olha = L(t, (.7, 0), (1.4, 1), (2.4, 1), (3.0, 0)) - .8 * L(t, (3.7, 0), (4.4, 1), (5.2, 1), (5.8, 0)); fareja = morro(t, 1.4, 2.4) * onda(t * 2.5) + morro(t, 4.4, 5.2) * onda(t * 2.5)
        p.corpo(.5 * r, 0, .5 * onda(f), .28 * r, 0, .3 * onda(f)); p.soma("anca", -.6 * r); p.cabeca(1.6 * onda(2 * f, .12) + 2.2 * fareja, 15 * olha, -3 * olha); p.boca(-1.5 + 2.5 * onda(2 * f, .15)); p.cauda(1.5 * r, 0, f, 20); return p

    def passo(self, p, n, l, f, A, dur, alto, z0=0.0):
        """Um pé na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo, no ar volta por cima, com os dedos pendurados."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = suave((u - .7) / .3); p.pata(n, l, (0, .9 * s, z + z0), -20 * s, -16 * s if n == 2 else 0); return
        u = (f - dur) / (1 - dur); z = A * (1 - 2 * (u - .1 * math.sin(2 * math.pi * u))); s = math.sin(math.pi * u); p.pata(n, l, (0, alto * s ** 1.1 + .9 * (1 - u) ** 2, z + z0), -20 * (1 - u) ** 2 - 26 * s * (1 - u) + 9 * s * u, (-16 * (1 - u) ** 2 - 20 * s) if n == 2 else 0)
    def walk(self, t):
        """Passo de predador: a cabeça baixa quase parada, os ombros subindo um de cada vez e o corpo em S até a cauda."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, 1, l, f + d, self.AW, self.DW, 2.6); self.passo(p, 2, l, f + d + .62, self.AW, self.DW, 2.8, .4)
        a, b = onda(f, .05), onda(2 * f, .1); p.corpo(.7 * b, 2.8 * a, 1.8 * a, -.9 + .4 * b, 0, .35 * a); p.soma("anca", -.8 * b, -5.5 * onda(f, .12), -2.4 * a); p.cabeca(-1 - 1.2 * onda(2 * f, .2), -4.5 * onda(f, .1), -1.2 * a); p.boca(-2 + 1.5 * b); p.cauda(1.5 * b, 0, f, 30, .11); return p
    def run(self, t):
        """Galope: as de trás empurram juntas, o corpo se estica no ar e as da frente recebem; a espinha dobra e a cabeça aponta para a presa."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .11)): self.passo(p, 1, l, f + d, self.AR, self.DR, 4.6, -1.0); self.passo(p, 2, l, f + d + .52, self.AR, self.DR, 4.4, .6)
        a, b = onda(f, .02), onda(f, .27); p.corpo(5.0 * a, 1.2 * b, 1.0 * onda(f, .1), -1.2 + 1.3 * onda(2 * f, .30), 0); p.soma("anca", -9.0 * a, -2 * onda(f, .1)); p.cabeca(9 - 5.5 * a, -1.5 * b); p.boca(4 + 3 * onda(f, .3)); p.cauda(10 + 9 * onda(f, .2), 0, f, 16, .1); return p

    def recolhe(self, p, f, forca=1.0, solto=0.0):
        """As patas dobradas para trás, coladas ao corpo como nadadeiras."""
        for l in LADOS:
            r, q = onda(f, .1 + (.5 if l == "_e" else 0)), onda(f, .3 + (.5 if l == "_e" else 0)); p.pata(1, l, (.2 + .8 * solto, 10.4 - 6.8 * solto + .7 * r * forca, 14.6 - 10.6 * solto + 1.2 * q * forca), -96 + 56 * solto + 7 * r * forca, 0, 1.0); p.pata(2, l, (.2 + .5 * solto, 10.6 - 7.0 * solto + .7 * q * forca, 14.8 - 9.8 * solto + 1.2 * r * forca), -94 + 50 * solto + 7 * q * forca, -80 + 52 * solto + 6 * q * forca, 1.0)
    def swim(self, t):
        """Nado de tubarão: a cabeça corta a água quase parada, e a onda cresce do peito até o leque da cauda."""
        p = Pose(self); f = t; self.recolhe(p, f, .7); p.corpo(1.0, 5.0 * onda(f, .05), 2.5 * onda(f, .1), 0, 0, .7 * onda(f, .3)); p.soma("anca", -5, 11.0 * onda(f, .13)); p.cabeca(17, -8.5 * onda(f, .06)); p.boca(-6 + 1.5 * onda(f)); p.cauda(26, 0, f, 78, .1); p.soma("dorsal", 0, 0, 2.5 * onda(f, .2)); return p
    def float_(self, t):
        """Parado na água: as patas penduradas remam de leve e a cauda abana devagar."""
        p = Pose(self); f = t / 4; self.recolhe(p, 2 * f, 1.5, .75); p.corpo(1.5 * onda(f), 2.5 * onda(f, .1), 1.6 * onda(f, .3), .6 * onda(2 * f), 0, .4 * onda(f)); p.soma("anca", -3, 5 * onda(f, .2)); p.cabeca(11 + 2 * onda(2 * f, .1), -5 * onda(f, .15)); p.boca(-4 + 2 * onda(2 * f)); p.cauda(18, 0, 2 * f, 40, .11); return p
    def climb(self, t):
        """Sobe a margem: as mãos se alternam, agarram no alto e puxam; as de trás empurram e a cauda bate."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .5)):
            g = (f + d) % 1; u, v = suave(g / .4), suave((g - .4) / .6); s = math.sin(math.pi * min(1, g / .4)); r, q = onda(f, d), onda(f, d + .25); p.pata(1, l, (.4, 6.0 + 5.0 * s - 2.5 * v, -3.5 - 6.5 * u + 7.5 * v), -14 + 30 * s, 0, 1.0); p.pata(2, l, (.3, 2.5 + 1.8 * r, 2.5 + 4.2 * q), -30 + 10 * r, -14 + 8 * q, 1.0)
        a = onda(f, .1); p.corpo(26 + 2.5 * onda(2 * f), 3 * a, 4 * a, 1.0 + .6 * onda(2 * f, .1)); p.soma("anca", -8, -5 * a); p.cabeca(6, -3 * a); p.boca(3 + 3 * onda(2 * f)); p.cauda(8, 0, f, 46, .1); return p

    def bite(self, t, s):
        """Recua o corpo abrindo a boca (0,2 s), avança com a cabeça de lado e a boca fecha (0,35 s); depois sacode a presa."""
        p = Pose(self); a = K(t, (0, 0), (.2, 1), (.27, .7), (.36, 0), (.7, 0)); b = K(t, (.22, 0), (.35, 1), (.48, .85), (.7, 0)); puxa = morro(t, .37, .68); sac = math.sin((t - .37) * 27) * puxa
        p.corpo(3 * a - 4 * b, s * (2 * a - 3 * b) + 2 * sac, 0, -.8 * a - 1.5 * b, 2.6 * a - 4.8 * b); p.soma("anca", -2 * a + 3 * b, -2 * sac); p.cabeca(12 * a + 10 * b, s * (6 * a - 5 * b) + 11 * sac, s * (13 * b * (1 - puxa) - 5 * a) + 7 * sac)
        p.boca(K(t, (0, 0), (.2, 24), (.29, 34), (.35, -12), (.54, -12), (.7, 0))); p.cauda(8 * a - 4 * b, -s * 10 * a + s * 16 * b - 8 * sac); return p
    def crouch(self, t):
        """O aviso do bote: encolhe-se para trás sobre as patas, a boca se abre e a cauda se ergue, tremendo."""
        p = Pose(self); a = suave(t / .34); b = suave((t - .3) / .2); tr = math.sin(t * 60) * a * .8; p.corpo(-3 * a - 2 * b, .5 * tr, .4 * tr, -5.2 * a, 3.6 * a + 1.0 * b); p.soma("anca", 5 * a, -.6 * tr); p.cabeca(12 * a + 3 * b, .8 * tr); p.boca(14 * a + 10 * b); p.cauda(22 * a, 0); p.soma("leque", 0, 9 * tr); return p
    def leap(self, t):
        """No ar: as de trás empurram e ficam para trás, as da frente se abrem para agarrar, a boca escancara."""
        p = Pose(self); g = suave(t / .2); h = 1 - g; p.corpo(-5 * h + 7 * g, 0, 0, -5.2 * h + 1.5 * g, 4.6 * h - 1.5 * g); p.soma("anca", 5 * h - 9 * g); p.cabeca(15 * h + 13 * g); p.boca(24 * h + 40 * g); p.cauda(22 * h + 20 * g)
        for l in LADOS:          # quando as patas deixam o chão, vão com o corpo
            p.pata(1, l, np.array((.9, 5.2, -7.5)) * g, 22 * g, 0, g); p.pata(2, l, np.array((.2, 3.0, 9.5)) * g, -58 * g, -38 * g, g)
        return p
    def land(self, t):
        """A boca fecha em 0,1 s; as da frente recebem o peso, o corpo afunda e ele se apruma."""
        p = Pose(self); g = 1 - suave(t / .13); c = K(t, (0, 0), (.16, 1), (.3, .6), (.55, 0)); sac = math.sin((t - .1) * 30) * morro(t, .1, .42); p.corpo(7 * g - 7 * c, 1.5 * sac, 0, 1.5 * g - 4.2 * c, -1.5 * g - 2.0 * c); p.soma("anca", -9 * g + 6 * c); p.cabeca(13 * g + 11 * c, 9 * sac, 5 * sac); p.boca(K(t, (0, 40), (.1, -12), (.34, -12), (.55, 0))); p.cauda(20 * g + 16 * c, -6 * sac)
        for l in LADOS: p.pata(1, l, np.array((.9, 5.2, -7.5)) * g + np.array((.5, 0, -2.0)) * c, 22 * g, 0, g); p.pata(2, l, np.array((.2, 3.0, 9.5)) * g, -58 * g, -38 * g, g)
        return p

    def bite_swim(self, t):
        """A mesma mordida, na água: a cabeça abre e fecha de lado e sacode; o corpo inteiro acompanha."""
        p = Pose(self); a = K(t, (0, 0), (.2, 1), (.27, .7), (.36, 0), (.7, 0)); b = K(t, (.22, 0), (.35, 1), (.48, .85), (.7, 0)); puxa = morro(t, .37, .68); sac = math.sin((t - .37) * 27) * puxa
        p.corpo(2 * a - 2 * b, 3 * sac, 8 * b * (1 - puxa)); p.soma("anca", 0, -4 * sac); p.cabeca(10 * a - 3 * b, 12 * sac, 12 * b * (1 - puxa) + 6 * sac); p.boca(K(t, (0, 0), (.2, 28), (.29, 40), (.35, -7), (.54, -7), (.7, 0))); p.cauda(0, -14 * sac); return p
    def coil(self, t):
        """O aviso do bote na água: o corpo se dobra em C e a boca se abre."""
        a = suave(t / .4); return Pose(self).corpo(0, 9 * a, 6 * a).soma("anca", 0, -16 * a).cabeca(5 * a, 13 * a).boca(26 * a).cauda(0, -46 * a)
    def surge(self, t):
        """A cauda chicoteia para o outro lado e ele dispara reto, de boca escancarada."""
        h = 1 - suave(t / .16); w = morro(t, .02, .4); g = 1 - h; return Pose(self).corpo(0, 9 * h, 6 * h).soma("anca", 0, -16 * h + 13 * w).cabeca(5 * h + 7 * g, 13 * h).boca(26 * h + 44 * g).cauda(0, -46 * h + 44 * w)
    def surge_bite(self, t):
        """A boca fecha em 0,1 s e ele sacode a cabeça de um lado para o outro."""
        g = 1 - suave(t / .12); puxa = morro(t, .1, .48); sac = math.sin((t - .1) * 28) * puxa; return Pose(self).corpo(0, 3 * sac, 5 * sac).soma("anca", 0, -4 * sac).cabeca(7 * g, 13 * sac, 7 * sac).boca(K(t, (0, 44), (.1, -7), (.34, -7), (.5, 0))).cauda(0, -14 * sac)
    def frenzy(self, t):
        """O cheiro de sangue: a cabeça baixa e esticada, a boca abrindo e fechando, o corpo inquieto."""
        f = t; return Pose(self).cabeca(-4 + 2 * onda(2 * f), 5 * onda(f), 3 * onda(f, .2)).boca(9 + 6 * onda(2 * f, .1)).corpo(0, 0, 1.2 * onda(f, .1)).cauda(4, 0, 2 * f, 12)
    def roar(self, t):
        """Ergue a cabeça e urra de boca escancarada, tremendo."""
        a = K(t, (0, 0), (.22, 1), (.36, .3), (1.4, 0)); b = K(t, (.2, 0), (.36, 1), (1.0, .95), (1.4, 0)); v = math.sin(t * 44) * b; return Pose(self).cabeca(-7 * a + 19 * b + .8 * v, 7 * onda(t / 1.0, .3) * b, 1.5 * v).boca(-8 * a + 36 * b + 1.5 * v).cauda(10 * b, 12 * onda(t / .8) * b).soma("dorsal", 0, 0, 1.5 * v)
    def tranco(self, t):
        """Leva o tranco: o corpo todo é jogado, as patas perdem o chão, a boca escancara e a cauda chicoteia atrás; dura o empurrão inteiro."""
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.25, .78), (.5, 0)); b = K(t, (0, 0), (.13, 1), (.29, .72), (.5, 0)); p.corpo(5 * a, 0, 5 * a, .6 * a, 1.6 * a); p.soma("anca", -5 * a, -5 * a); p.cabeca(13 * b, -20 * b, 12 * b); p.boca(28 * a); p.cauda(12 * b, 26 * b)
        for l in LADOS: s = sinal(l); p.pata(1, l, np.array((.9, 4.0 + 1.3 * s, -3.8 + 1.4 * s)) * a, 18 * a, 0, 1); p.pata(2, l, np.array((.2, 2.0 - .9 * s, 3.2 + 1.2 * s)) * a, -28 * a, -18 * a, 1)
        return p
    def flinch(self, t):
        """Só a diferença entre o tranco e ele parado: o jogo a soma ao que ele estiver fazendo, sem salto no primeiro quadro."""
        self.chao = False; p, q = self.tranco(t).resolve(), self.tranco(0).resolve(); r = Somada(self)
        for o, v in p.items(): d = [a - b for a, b in zip(v, q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def death(self, t):
        """As patas de um lado cedem, ele tomba de lado como um tronco, quica uma vez e a boca cai aberta."""
        p = Pose(self); a = suave(t / .22); c = min(1.0, max(0.0, (t - .14) / .44)) ** 2; i = baque(t, .58); q = suave((t - .5) / .4); z = 84 * c - 3.5 * max(0, i); s = math.sin(math.radians(z)); k = math.cos(math.radians(z))
        h = 8.45 + 1.0 * abs(i); y0 = self.m.PIVO["corpo"][1]; p.corpo(2 * a * (1 - c), 0, z, (y0 * k + h * s) - y0 - 1.5 * a * (1 - c), 0, -4.0 * s); p.cabeca(6 * a * (1 - c) - 6 * q, 10 * q + 4 * i, 3 * i); p.boca(10 * a - 2 * c + 16 * q); p.cauda(6 * q, 14 * c - 26 * q)
        for l in LADOS:
            u = suave((t - .1) / .22); e = l == "_e"; p.pata(1, l, np.array((-.6 if e else .8, 2.2, 1.5)) * u, -26 * u, 0, u); p.pata(2, l, np.array((-.4 if e else .8, 2.0, 2.4)) * u, -32 * u, -14 * u, u)
        return p
    def death_swim(self, t):
        """Na água: um espasmo, e ele vira devagar de barriga para cima, com as patas moles."""
        p = Pose(self); a = morro(t, 0, .5); c = suave((t - .25) / 1.45); f = t / 2; self.recolhe(p, f, .6, .35 + .65 * c); p.corpo(3 * a, 8 * a * math.sin(t * 20), 172 * c, -2.0 * c); p.soma("anca", -4 * c, 6 * a); p.cabeca(12 - 24 * c, -8 * a + 6 * c); p.boca(18 * a + 14 * c); p.cauda(20 - 30 * c, 24 * a * math.sin(t * 18) + 16 * c); return p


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
