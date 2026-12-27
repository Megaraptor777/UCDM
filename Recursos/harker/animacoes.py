"""
As animações do Harker. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

As quatro patas têm alvos, resolvidos por cinemática inversa: enquanto carregam o corpo, ficam presas no chão. `walk`, `trot` e `run` são tocados pela distância
andada (`passada`, unidades por volta). As de SOMADAS são só a diferença para ele parado: o jogo as soma ao que as patas estiverem fazendo, para ele morder
correndo. As mordidas têm três variantes, que fecham a boca em lugares medidos. Os tempos são os do HarkerEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ABERTA, BOCA, Modelo, euler, rot, uni
LADOS = ("_e", "_d")
FECHA, CORTA = .35, .35          # a boca se fecha; a lâmina passa
MORDIDAS = dict(mid=((0, 14.2, -25.5), -8), low=((0, 5.2, -20.5), -48), up=((0, 26.0, -21.5), 30))          # onde a boca se fecha e para onde o focinho aponta
SOMADAS = ("bite_mid", "bite_low", "bite_up", "slash_r", "slash_l", "flinch", "eat", "sniff", "threat", "wag", "sad")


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
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {(m, l): np.zeros(5) for m in "ft" for l in LADOS}; self.preso = {k: 0.0 for k in self.alvo}; self.fecha = False; self.joelho = (0, 0, -1.0)
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def arqueia(self, a, y=0, z=0): """O dorso: a+ o encolhe, com o peito e a garupa para baixo; a- o estica; `y` o curva para a esquerda."""; self.soma("peito", -a * .5, y * .5, z * .5); return self.soma("quadril", a * .5, -y * .5, -z * .5)
    def cabeca(self, x=0, y=0, z=0): self.soma("pescoco", x * .45, y * .45, z * .35); return self.soma("cabeca", x * .55, y * .55, z * .65)
    def baixa(self, a): """O pescoço desce (a+) com a cabeça no mesmo rumo."""; self.soma("pescoco", -a); return self.soma("cabeca", a)
    def estica(self, a): """Avança a cabeça."""; self.soma("pescoco", pz=-a * .55); return self.soma("cabeca", pz=-a * .45)
    def boca(self, a): """0 é a da imagem, aberta 15 graus; -15 a fecha."""; self.soma("mandibula", -a); return self.soma("lingua", max(0, a) * .25)
    def orelhas(self, a, b=None, fora=0):
        """a+ deita para trás; `fora` abre para os lados."""
        for l, v in (("_d", a), ("_e", a if b is None else b)): self.soma("orelha" + l, v, 0, -sinal(l) * fora)
        return self
    def juba(self, a): """a+ eriça."""; [self.soma(f"juba{i + 1}", a * k) for i, k in enumerate((.9, .9, .8))]; return self
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.12):
        """x+ levanta a ponta; com `fase`, uma onda corre da garupa para a ponta."""
        for i, k in enumerate((.9, 1.0, 1.1)): self.soma(f"rabo{i + 1}", -x * k / 3, y * k / 3); fase is None or self.soma(f"rabo{i + 1}", -onda_x * k / 3 * onda(2 * fase, atraso * i), onda_y * k / 3 * onda(fase, atraso * i))
        return self
    def pata(self, m, l, dx=0, dy=0, dz=0, giro=0, tarso=0, preso=0.0):
        """Desvio da pata a partir do lugar parado; `giro`: dela (x- aponta os dedos para o chão); `tarso`: do trecho logo acima, nas de trás (x+ o deita para trás); `preso`: quanto acompanha o corpo."""
        self.alvo[m, l] += (dx * sinal(l), dy, dz, giro, tarso); self.preso[m, l] = max(self.preso[m, l], preso); return self
    def patas(self, m, dx=0, dy=0, dz=0, giro=0, tarso=0, preso=0.0): [self.pata(m, l, dx, dy, dz, giro, tarso, preso) for l in LADOS]; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def tamanho(self, o): return np.array((1, 1, 1.45)) if self.fecha and o.startswith("palpebra") else np.ones(3)          # no jogo, quem fecha as pálpebras é o HarkerRenderer
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A, q = self.mundo(self.b.m.PAI[o1])[0], self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.0)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def baixo(self, o): """A menor altura das caixas deste osso."""; A, V = self.mundo(o); return V[1] + (self.b.CANTOS[o] @ A[1]).min()
    def resolve(self):
        P = self.b.m.PIVO
        for (m, l), (dx, dy, dz, g, h) in self.alvo.items():
            f = m == "f"; os_, base = ([o + l for o in (("braco", "antebraco", "pata_f") if f else ("coxa", "canela", "tarso", "pata_t"))], "peito" if f else "quadril"); pe = os_[-1]; A, V = self.mundo(base); w = self.preso[m, l]; M = np.eye(3) if w < .02 else rot(*(np.array(euler(A)) * w)); alvo = P[pe] + (dx, dy, dz); alvo = alvo * (1 - w) + (V + A @ (alvo - P[base])) * w; junta = M @ (np.array((0, 0, 1.0) if f else self.joelho) + (.05 * sinal(l), 0, 0)); n0 = np.array((1.0 if f else -1.0, 0, 0))
            for _ in range(4):          # nada entra no chão
                if f: R = self.membro(*os_, alvo, junta, n0)
                else: R3 = M @ rot(h, 0, 0); R2 = self.membro(*os_[:3], alvo + R3 @ (P[os_[2]] - P[pe]), junta, n0); self.setdefault(os_[2], [0.0] * 6)[:3] = euler(R2.T @ R3); R = R3
                self.setdefault(pe, [0.0] * 6)[:3] = euler(R.T @ M @ rot(g, 0, 0)); y = min(self.baixo(o) for o in os_[-2:])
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
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}; self.bote = {k: self.alcanca(*v) for k, v in MORDIDAS.items()}; self.sentado = self.senta()
        self.AW, self.DW, self.AT, self.DT, self.AR, self.DR = 4.6, .64, 6.4, .48, 9.6, .33; self.passada = dict(walk=2 * self.AW / self.DW, trot=2 * self.AT / self.DT, run=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), trot=(self.trot, 1.0, "loop"), run=(self.run, 1.0, "loop"), swim=(self.swim, 1.0, "loop"), sit=(self.sit, 6.0, "loop"), crouch=(self.crouch, .4, "hold"), leap=(self.leap, .6, "hold"), land=(self.land, .5, "once"),
                          howl=(self.howl, 3.4, "once"), submit=(self.submit, 4.0, "once"), death=(self.death, 1.6, "hold"),
                          **{f"bite_{k}": (lambda t, k=k: self.bite(t, k), .7, "once") for k in MORDIDAS}, slash_r=(lambda t: self.slash(t, 1), .75, "once"), slash_l=(lambda t: self.slash(t, -1), .75, "once"), flinch=(self.flinch, .45, "once"), eat=(self.eat, 1.4, "once"), sniff=(self.sniff, 2.6, "once"), threat=(self.threat, 2.0, "loop"), wag=(self.wag, .5, "loop"), sad=(self.sad, 1.0, "loop"))
    def pose(self, n, t):
        """As somadas saem como a diferença para ele parado, já com as patas acertadas."""
        self.chao = True; p = self.LISTA[n][0](t).resolve()
        if n not in SOMADAS: return p
        q = self.parado().resolve(); r = Somada(self); r.fecha = p.fecha
        for o in {*p, *q}: d = [a - b for a, b in zip(p.get(o, [0.0] * 6), q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado; `sword` é o corte com a espada, `runbite` a mordida na corrida."""
        if n == "runbite": p = self.run(t * 2.6 % 1).resolve(); s = Somada(self); [s.soma(o, *v) for k in (p, self.pose("bite_mid", t)) for o, v in k.items()]; return s
        if n not in SOMADAS: return self.pose(n, t)
        s = Somada(self); q = self.parado().resolve(); d = self.pose(n, t); [s.soma(o, *v) for k in (q, d) for o, v in k.items()]; s.fecha = d.fecha; return s
    def parado(self): return Pose(self)
    def alcanca(self, alvo, mira):
        """Quanto o peito, o pescoço e a cabeça giram, e quanto avançam, para a boca fechar em `alvo` com o focinho a `mira` graus."""
        from scipy.optimize import least_squares
        def erro(v):
            p = Pose(self); p.soma("peito", v[0], pz=-v[3]); p.soma("pescoco", v[1], pz=-v[4]); p.soma("cabeca", v[2], pz=-v[5]); q = p.ponto("cabeca", BOCA) - alvo; return [q[1] * 2, q[2] * 2, (v[0] + v[1] + v[2] - mira) * .12, *(v[:3] * .02), *(v[3:] * .3)]
        r = least_squares(erro, [-4, -8, -4, 1, .5, .5], bounds=([-20, -48, -50, 0, 0, 0], [22, 40, 45, 3.2, 1.5, 1.2])); return [round(float(x), 2) for x in r.x]
    def senta(self):
        """Sentado: quanto o corpo desce para a garupa encostar no chão."""
        p = Pose(self); self.postura(p, 0.0); return -min(p.baixo(o) for o in ("quadril",)) + .35
    def postura(self, p, py):
        """O tronco de um lobo sentado."""
        p.corpo(31, 0, 0, py, -.6); p.soma("quadril", 13); p.soma("peito", 8); p.soma("pescoco", -14); return p.soma("cabeca", -26)

    def idle(self, t):
        """Respira, passa o peso de um lado para o outro, mexe uma orelha de cada vez, olha em volta e a cauda balança devagar."""
        p = Pose(self); f = t / 8; r = onda(3 * f); olha = L(t, (1.0, 0), (1.6, 1), (2.8, 1), (3.4, 0)) - .8 * L(t, (4.8, 0), (5.4, 1), (6.6, 1), (7.3, 0))
        p.corpo(.4 * r, 0, .8 * onda(f), -.25 + .22 * r, 0, .35 * onda(f)); p.arqueia(.9 * onda(3 * f, .08)); p.baixa(2.5 * onda(3 * f, .18) + 1.5 * onda(f)); p.cabeca(1.0 * onda(2 * f, .2) + 3 * morro(t, 1.2, 3.2), 15 * olha, -3 * olha); p.boca(-2.5 + 2.5 * onda(3 * f, .15)); p.juba(1.2 * r)
        p.orelhas(-13 * morro(t, 1.3, 1.6) + 9 * morro(t, 5.2, 5.45), -13 * morro(t, 4.9, 5.2) + 9 * morro(t, 2.4, 2.65)); p.cauda(2.5 * onda(3 * f, .3), 0, f, 20, 0); return p

    def passo(self, p, m, l, f, A, dur, alto, giro, dz=0.0, preso=0.0):
        """Uma pata na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo; no fim sai pelos dedos; no ar volta por cima, dobrada."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = max(0, u - .7) / .3; p.pata(m, l, 0, 0, z + dz, giro * .55 * s * s, -1.6 * z + 5 * (1 - u) - 9 * s, preso * 0); return
        u = (f - dur) / (1 - dur); v = 2 * (1 - dur) / dur * .7; k = (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) - (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); s = math.sin(math.pi * u); p.pata(m, l, 0, alto * s ** 1.1, A * k + dz, giro * (.55 * (1 - u) ** 2 + 1.0 * s) * (1 - u ** 5), -1.6 * A * k - 9 * (1 - u) + 5 * u + (26 if m == "t" else 0) * s)
    def walk(self, t):
        """Passo: uma pata de cada vez, a de trás e depois a da frente do mesmo lado; as omoplatas e a garupa se revezam, a cabeça marca o ritmo."""
        p = Pose(self); a, b = onda(t, .08), onda(2 * t, .1)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, "t", l, t + d, self.AW, self.DW, 2.6, -34); self.passo(p, "f", l, t + d - .24, self.AW, self.DW, 2.8, -46)
        p.corpo(.7 * b, 1.8 * a, 1.6 * a, -.7 + .35 * b, 0, .35 * a); p.arqueia(.8 * onda(2 * t, .3), -5 * a, 3.5 * a); p.baixa(5 + 2.5 * onda(2 * t, .25)); p.cabeca(1.5 * onda(2 * t, .3), 2.2 * a, .6 * a); p.boca(-3 + 2 * b); p.orelhas(3 + 3 * onda(2 * t, .35)); p.juba(1.5 * onda(2 * t, .3)); p.cauda(2 + 2 * b, 0, t, 24, 5); return p
    def trot(self, t):
        """Trote: as patas em diagonal, com um instante no ar; o corpo quica e a cauda vai alta."""
        p = Pose(self); a, b = onda(t, .02), onda(2 * t, .16)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, "t", l, t + d, self.AT, self.DT, 3.8, -44); self.passo(p, "f", l, t + d + .5, self.AT, self.DT, 4.4, -62)
        p.corpo(.9 * b, 1.5 * a, 1.2 * a, -.6 + .8 * b); p.arqueia(1.6 * onda(2 * t, .3), -4 * a, 2.5 * a); p.baixa(4 + 2.4 * onda(2 * t, .3)); p.cabeca(1.6 * onda(2 * t, .36), 1.6 * a); p.boca(1 + 3 * b); p.orelhas(9 + 5 * onda(2 * t, .4)); p.juba(3 * onda(2 * t, .32)); p.cauda(13 + 4 * onda(2 * t, .4), 0, t, 18, 6); return p
    def run(self, t):
        """Galope: o corpo se encolhe com as patas de trás passando por fora das da frente, e se estica no ar; a cabeça vai firme na presa."""
        p = Pose(self); A = self.AR
        for l, d in (("_d", 0), ("_e", .11)): self.passo(p, "f", l, t - d, A, self.DR, 5.0, -78, -1.2); self.passo(p, "t", l, t - .52 + d * .8, A, self.DR, 4.4, -56, -1.0)
        w, v = onda(t, .27), onda(t, .5); p.corpo(-8 * w, 1.2 * onda(t, .1), 0, -1.8 + 1.3 * onda(2 * t, .05), .6 * v); p.arqueia(4 - 21 * onda(t, .33 + .25)); p.baixa(10 + 4 * w); p.cabeca(8 * w + 3 - 6 * v * .5); p.boca(3 + 4 * v); p.orelhas(34 + 7 * onda(t, .3)); p.juba(-3 + 8 * onda(t, .42)); p.cauda(22 + 13 * onda(t, .6), 0, t, 7, 8); return p
    def swim(self, t):
        """Nado de cachorro: o corpo inclinado, o focinho fora da água e as quatro patas remando em roda."""
        p = Pose(self); p.corpo(9 + 1.5 * onda(2 * t), 0, 2 * onda(t), .5 * onda(2 * t, .1)); p.arqueia(-3); p.soma("pescoco", 7 + 2 * onda(2 * t, .2)); p.soma("cabeca", -12 - 2 * onda(2 * t, .2)); p.boca(-9 + 3 * onda(2 * t)); p.orelhas(16); p.cauda(16, 0, t, 22, 0)
        for l, d in (("_d", 0), ("_e", .5)):
            u = t + d; c, s = math.cos(2 * math.pi * u), math.sin(2 * math.pi * u); p.pata("f", l, 0, 4.6 + 3.4 * s, -1.5 - 5.0 * c, -30 - 34 * s, 0, 1); c, s = math.cos(2 * math.pi * (u + .5)), math.sin(2 * math.pi * (u + .5)); p.pata("t", l, 0, 3.4 + 2.6 * s, 1.0 - 4.6 * c, -34 - 24 * s, 14 + 18 * s, 1)
        return p
    def sit(self, t):
        """Sentado como um cão: a garupa no chão, os tarsos deitados, as patas da frente retas; respira, vira a cabeça e a ponta da cauda bate no chão."""
        p = Pose(self); f = t / 6; r = onda(2 * f); self.postura(p, self.sentado); p.soma("peito", .9 * r); p.cabeca(1.2 * onda(2 * f, .2), 10 * L(t, (1.2, 0), (1.8, 1), (3.0, 1), (3.6, 0)) - 7 * L(t, (4.2, 0), (4.7, 1), (5.2, 1), (5.8, 0)), 4 * morro(t, 1.4, 3.4)); p.boca(-5 + 3 * onda(4 * f)); p.orelhas(-12 * morro(t, 1.5, 1.8), -12 * morro(t, 4.3, 4.6)); p.juba(1.4 * r)
        self.dobra(p); y = morro(t, 2.2, 2.6) + morro(t, 2.6, 3.0) * .7; p.soma("rabo1", -63, 10 + 3 * onda(f)); p.soma("rabo2", 1 - 4 * y, 14 + 5 * onda(f, .1)); p.soma("rabo3", 12 - 9 * y, 14 + 8 * onda(f, .2)); return p
    def dobra(self, p): """As patas de trás, com os tarsos no chão, e as da frente, retas."""; p.patas("f", -.4, 0, .4); p.joelho = (0, 1.0, -.8); return p.patas("t", 1.5, 0, -14.5, 0, 84)

    def bite(self, t, onde):
        """Recolhe a cabeça abrindo a boca, com o peso para trás; o pescoço e o peito disparam e a mandíbula se fecha (0,35 s); arranca, sacudindo, e volta."""
        p = Pose(self); v = self.bote[onde]; a = K(t, (0, 0), (.17, 1), (.23, 1.0), (.33, .05), (.38, 0), (.7, 0)); b = K(t, (.21, 0), (.29, .7), (FECHA, 1), (.41, 1.02), (.5, .8), (.7, 0)); q = math.sin((t - FECHA) * 38) * morro(t, FECHA + .02, .62)
        p.corpo(2.5 * a - 1.5 * b, 0, 0, -.9 * a - .5 * b, 1.7 * a - 2.0 * b); p.soma("peito", 4 * a + v[0] * b, 0, 0, pz=-v[3] * b); p.soma("pescoco", 8 * a + v[1] * b, 5 * q, 0, pz=.6 * a - v[4] * b); p.soma("cabeca", -5 * a + v[2] * b, 7 * q, 8 * q, pz=.3 * a - v[5] * b)
        p.boca(K(t, (0, -3), (.16, 24), (.28, 30), (.32, 24), (FECHA, -ABERTA), (.52, -ABERTA), (.7, -3)) + 3); p.orelhas(26 * max(a, min(1, b))); p.juba(9 * a + 5 * b); p.cauda(8 * a + 12 * b)
        for l in LADOS: p.pata("f", l, .3 * b, 0, -.9 * b * (l == "_d"), 0, 0); p.pata("t", l, 0, 0, 0, -4 * b, 3 * a - 8 * b)
        return p
    def slash(self, t, s):
        """Com a espada na boca (a lâmina sai pelo lado direito): torce o pescoço para trás e varre de um lado ao outro, num arco baixo e largo; a volta é outro corte."""
        p = Pose(self); a = K(t, (0, 0), (.2, 1), (.26, 1.0), (.34, .1), (.42, 0), (.75, 0)); b = K(t, (.22, 0), (.3, .55), (CORTA, .85), (.44, 1.06), (.54, .95), (.75, 0)); y = s * (-1.0 * a + 1.0 * b)          # s = 1: da direita para a esquerda
        p.corpo(1.5 * a - 2 * b, 5 * y, -2 * y, -1.0 * a - .9 * b, 1.6 * a - 2.2 * b); p.arqueia(3 * a - 3 * b, 12 * y, -3 * y); p.soma("pescoco", 3 * a - 6 * b, 25 * y, -7 * y, pz=-1.2 * b); p.soma("cabeca", 4 * a - 1 * b, 29 * y, -13 * y, pz=-.9 * b); p.orelhas(24 * max(a, min(1, b))); p.juba(6 * a + 4 * b); p.cauda(10 * b, -22 * y)
        for l in LADOS: q = sinal(l) * s; p.pata("f", l, .9 * max(a, b), 0, .9 * q * (b - a)); p.pata("t", l, .4 * b, 0, 0, -4 * b, -6 * b)
        return p
    def crouch(self, t):
        """Arma o salto (0,4 s): o peito vai ao chão, a garupa fica alta e treme, os olhos na presa."""
        p = Pose(self); a = K(t, (0, 0), (.24, 1.0), (.4, 1.0)); tr = math.sin(t * 62) * L(t, (.16, 0), (.3, 1)); p.corpo(-9 * a, 1.6 * tr, 0, -5.0 * a, 4.4 * a, .2 * tr); p.arqueia(2 * a); p.baixa(4 * a); p.cabeca(10 * a); p.boca(-3 + 5 * a); p.orelhas(30 * a); p.juba(14 * a); p.cauda(24 * a, 5 * tr)
        p.patas("f", .7 * a, 0, -1.4 * a); return p.patas("t", .5 * a, 0, -.6 * a, 0, 9 * a)
    def leap(self, t):
        """No ar: esticado, as patas da frente para a presa, com as garras à mostra, a boca escancarada; depois se recolhe para cair."""
        p = Pose(self); self.chao = False; a = suave(t / .2); q = suave((t - .3) / .28); p.corpo(8 * a - 10 * q, 0, 0, .6 * a); p.arqueia(-13 * a + 15 * q); p.baixa(4 * a); p.cabeca(4 * a + 5 * q); p.estica(1.6 * a); p.boca(24 * a - 3); p.orelhas(34 * a); p.juba(10 * a); p.cauda(-6 * a + 28 * q)
        for l in LADOS: s = sinal(l); p.pata("f", l, -.6 * a, (9.0 + .5 * s - 3.5 * q) * a, (-9.5 + .6 * s + 2 * q) * a, 14 * a - 22 * q, 0, a); p.pata("t", l, 0, (3.6 + 1.0 * q) * a, (11.5 + .7 * s - 12 * q) * a, -74 * a + 52 * q, -50 * a + 62 * q, a)
        return p
    def land(self, t):
        """Cai com as patas da frente, o corpo afunda e as de trás chegam logo depois."""
        p = Pose(self); b = K(t, (0, .75), (.08, 1.05), (.2, .75), (.5, 0)); i = baque(t, .06); p.corpo(-9 * b + 1.4 * i, 0, 0, -3.9 * b - .4 * i, -.6 * b); p.arqueia(9 * b); p.baixa(5 * b); p.cabeca(12 * b + 2 * i); p.boca(-3 + 5 * b); p.orelhas(20 * b); p.juba(8 * i); p.cauda(24 * b); p.patas("f", .8 * b, 0, -2.0 * b); return p.patas("t", .4 * b, 3.4 * K(t, (0, 1), (.12, .2), (.18, 0)), -2.4 * b, -26 * K(t, (0, 1), (.16, 0)), 8 * b)
    def howl(self, t):
        """Vencedor: finca as patas, enche o peito, ergue o focinho para o céu e uiva, com a boca em funil e a garganta tremendo; desce a cabeça e olha em volta."""
        p = Pose(self); c = L(t, (0, 0), (.35, 1), (.6, 0)); a = L(t, (.35, 0), (.9, 1), (2.5, 1), (3.1, 0)); v = math.sin(t * 34) * L(t, (.85, 0), (1.0, 1), (2.3, 1), (2.5, 0)); d = L(t, (.9, 0), (1.5, 1), (2.4, .3), (3.0, 0)); f = L(t, (2.7, 0), (3.0, 1), (3.1, 1), (3.4, 0))
        p.corpo(-3 * c + 6 * a, 0, 0, -1.2 * c - .5 * a, .8 * c + .9 * a); p.soma("peito", -3 * c + 7 * a + .25 * v); p.soma("pescoco", -10 * c + 27 * a + 2 * d); p.soma("cabeca", -4 * c + 20 * a + 5 * d + .7 * v, 9 * f); p.boca(-3 - 10 * c + (12 + 2 * d) * a + 1.2 * v); p.orelhas(38 * a); p.juba(8 * a); p.cauda(-10 * c + 6 * a, 0, t / 3.4, 10, 0); p.patas("f", .5 * a, 0, 0); return p.patas("t", .3 * a, 0, 0, 0, 4 * a)
    def submit(self, t):
        """Vencido: encolhe a barriga até o chão, a cauda entre as pernas, as orelhas coladas, vira o focinho e pisca, sem encarar; só no fim se levanta."""
        p = Pose(self); a = L(t, (0, 0), (.45, 1), (3.2, 1), (4.0, 0)); tr = math.sin(t * 40) * .25 * a; o = L(t, (1.2, 0), (1.7, 1), (2.2, 1), (2.7, 0)); p.corpo(-2 * a, 0, 5 * a + tr, -7.6 * a, 1.2 * a, tr); p.arqueia(10 * a, 7 * a); p.baixa(13 * a); p.cabeca(-6 * a + 7 * o, 22 * a - 34 * o, 13 * a - 6 * o); p.boca(-3 - 9 * a); p.orelhas(48 * a, fora=14 * a); p.juba(-10 * a)
        e = min(1.0, a * 1.9); p.soma("rabo1", 7 * a * a); p.soma("rabo2", 34 * e + 40 * a, 3 * a); p.soma("rabo3", 72 * e - 12 * a, 4 * a); p.patas("f", .9 * a, 0, -2.6 * a); p.fecha = .5 < t < .75 or 1.9 < t < 2.05 or 2.9 < t < 3.1; return p.patas("t", 1.0 * a, 0, -2.2 * a, 0, 30 * a)
    def threat(self, t):
        """Ameaça, somada ao resto: a cabeça baixa, a juba eriçada, os dentes à mostra e o rosnado tremendo no focinho."""
        p = Pose(self); v = math.sin(2 * math.pi * 9 * t) * (.55 + .45 * onda(t / 2)); r = onda(t / 2); p.corpo(-2.5 + .3 * r, 0, 0, -1.3 + .15 * r, .4); p.arqueia(4); p.baixa(9 + .8 * r); p.cabeca(5 + .35 * v, 0, .5 * v); p.boca(2 + 1.0 * v); p.orelhas(33); p.juba(17 + .8 * v); p.cauda(17 + 2 * r, 0, t / 2, 10, 0); p.patas("f", .7, 0, -.5); return p.patas("t", .6, 0, .4)
    def wag(self, t): """Abana a cauda, e a garupa vai junto."""; p = Pose(self); a = onda(2 * t); p.cauda(15); p.soma("rabo1", 0, 15 * a); p.soma("rabo2", 0, 15 * onda(2 * t, .1)); p.soma("rabo3", 0, 17 * onda(2 * t, .2)); p.soma("quadril", 0, -2.2 * a, 1.2 * a); p.orelhas(10, fora=5); return p.boca(1)
    def sad(self, t): """Ferido: a cauda e as orelhas caídas, a cabeça baixa."""; p = Pose(self); p.baixa(9); p.cabeca(-5); p.orelhas(30, fora=16); p.soma("rabo1", 21); p.soma("rabo2", 9); return p.juba(-7)

    def eat(self, t):
        """Come da mão: estica o focinho, abocanha (0,25 s), mastiga de lado e engole."""
        p = Pose(self); a = L(t, (0, 0), (.24, 1), (.36, 1), (.6, .25), (1.2, .2), (1.4, 0)); m = L(t, (.4, 0), (.48, 1), (1.05, 1), (1.15, 0)); g = morro(t, 1.1, 1.4); w = math.sin((t - .4) * 2 * math.pi * 4); p.estica(1.6 * a); p.baixa(6 * a); p.cabeca(3 * a + 8 * g, 3 * m * w, 5 * m * math.sin((t - .4) * 2 * math.pi * 2)); p.boca(K(t, (0, -3), (.14, 14), (.25, -13), (.4, -13), (1.2, -13), (1.4, -3)) + m * (5 + 6 * w) + 3); p.orelhas(8 * a + 10 * g); return p.corpo(-1.0 * a, 0, 0, -.3 * a)
    def sniff(self, t):
        """Fareja: o focinho desce ao chão, vai de um lado ao outro aos golinhos de ar, e sobe para provar o vento."""
        p = Pose(self); a = L(t, (0, 0), (.45, 1), (1.6, 1), (1.95, 0)); c = L(t, (1.8, 0), (2.1, 1), (2.35, 1), (2.6, 0)); s = math.sin(2 * math.pi * 6 * t) * (a + c) * .5; p.corpo(-5 * a, 0, 0, -1.6 * a); p.soma("peito", -9 * a); p.soma("pescoco", -30 * a + 9 * c + .6 * s, 11 * a * math.sin((t - .45) * 5)); p.soma("cabeca", -4 * a + 9 * c + 1.4 * s, 9 * a * math.sin((t - .55) * 5), 4 * a * math.sin((t - .5) * 5)); p.boca(-3 - 10 * max(a, c) + 3); p.orelhas(-8 * c + 6 * a); return p.patas("f", .5 * a, 0, -1.0 * a)
    def flinch(self, t):
        """Leva o tranco: a cabeça é jogada para o lado, o dorso cede, as orelhas se deitam e ele rosna de dor."""
        p = Pose(self); a = K(t, (0, 0), (.07, 1), (.2, .7), (.45, 0)); b = K(t, (0, 0), (.1, 1), (.24, .55), (.36, -.1), (.45, 0)); p.corpo(2 * a, 0, 4 * a, -1.1 * a, 1.0 * a); p.arqueia(9 * a, 9 * a); p.soma("pescoco", 9 * b, -14 * b, 6 * b); p.soma("cabeca", 7 * b, -13 * b, 11 * b); p.boca(17 * a); p.orelhas(36 * a, 26 * a); p.juba(12 * a); p.fecha = .03 < t < .24; return p.cauda(-12 * a, 18 * b)
    def death(self, t):
        """As patas da frente cedem primeiro, ele tomba de lado, as pernas dão um último arranco e a cabeça assenta."""
        p = Pose(self); a = suave(t / .3); c = min(1.0, max(0.0, (t - .26) / .46)) ** 2; e = suave((t - .7) / .5); i = baque(t, .72); ch = morro(t, .85, 1.25); p.corpo(-9 * a * (1 - c), 0, 90 * c + 2.0 * i, -4.6 * a * (1 - c), 0, 8.5 * c); p.arqueia(8 * a - 6 * c, 7 * c); p.soma("pescoco", 10 * a * (1 - c) - 6 * c, 10 * c - 3 * i); p.soma("cabeca", 8 * a * (1 - c) - 5 * c, 9 * c - 5 * i, -4 * c); p.boca(16 * a * (1 - c) + 1 * c); p.orelhas(30 * a - 10 * c); p.juba(-6 * c); p.soma("rabo1", 12 * c, -8 * c); p.soma("rabo2", 8 * c, -14 * c); p.soma("rabo3", 0, -12 * c)
        for l in LADOS: s = sinal(l); p.pata("f", l, .6 * a * (1 - c), (3.0 + 1.2 * s - 1.5 * e + 1.5 * ch) * c, (-2.0 + 2.0 * s - 3 * ch) * c - 1.5 * a * (1 - c), -52 * c, 0, c); p.pata("t", l, .4 * a * (1 - c), (2.6 - 1.0 * s - 1.2 * e + 1.2 * ch) * c, (2.0 - 2.0 * s + 3.5 * ch) * c, -48 * c, 8 * c, c)
        for l, k in (("_e", -3.6), ("_d", -1.0)): p.pata("f", l, k * c); p.pata("t", l, k * c)
        self.chao = c < .02; p.resolve(); solo = min(p.baixo(o) for o in self.CANTOS if not o.startswith(("orelha", "rabo", "juba", "bochecha"))); p.soma("corpo", py=-(solo - .05) * suave(c * 6) + .5 * max(0.0, i) * c); p.fecha = t > 1.25; q = Somada(self); q.update(p); q.fecha = p.fecha; return q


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


if __name__ == "__main__": b = Bicho(Modelo()); print({k: round(v, 2) for k, v in b.passada.items()}, "bote:", b.bote, "sentado:", round(b.sentado, 2))
