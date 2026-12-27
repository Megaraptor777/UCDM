"""
As animações do Bananossauro. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x,
a frente é -z.

Os pés têm alvos, resolvidos por cinemática inversa: ficam presos no chão enquanto carregam o corpo, e nada entra no chão. `walk`, `run` e `swim` são tocados pela
distância andada (`passada`, unidades por volta). As SOMADAS são só a diferença para ele parado e se somam ao resto: `flinch`, `yawn`, a mordida nadando e os três
jeitos da vela (aberta, fechada e murcha), que o jogo dosa. Os tempos são os do BananosaurusEntity (20 ticks = 1 s).
"""
import copy, math
import numpy as np
from modelo import BOCA, VELA, Modelo, euler, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("flinch", "yawn", "snap", "sail_open", "sail_shut", "sail_wilt")
# quando a boca fecha na mordida, a cauda começa e para de passar, e ele abocanha o que lhe deram, em segundos
FECHA, VARRE, BOCADO = .5, (.45, 1.15), .7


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
def sinal(l): return -1 if l.endswith("_e") else 1
def eixo(v, g):
    """Giro de `g` graus em volta de `v`."""
    x, y, z = uni(v); a = math.radians(g); M = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + math.sin(a) * M + (1 - math.cos(a)) * M @ M
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def parte(R, w):
    """A fração `w` do giro `R`."""
    if w <= 0: return np.eye(3)
    if w >= 1: return R
    c = max(-1.0, min(1.0, (np.trace(R) - 1) / 2)); g = math.degrees(math.acos(c))
    if g < .01: return np.eye(3)
    if g > 179.5: v = np.linalg.eigh(R + R.T)[1][:, -1]
    else: v = np.array([R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]])
    return eixo(v, g * w)


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {l: np.zeros(6) for l in LADOS}; self.preso = {l: 0.0 for l in LADOS}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): """x- abaixa a frente e levanta a cauda, girando no quadril."""; return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def pescoco(self, a=0, b=0, c=0, y=0, z=0):
        """`a`, `b`, `c`: quanto sobem a base do pescoço, a nuca e a cabeça; `y` e `z` se dividem entre as três."""
        for o, x, k in (("pescoco", a, .34), ("nuca", b, .34), ("cabeca", c, .32)): self.soma(o, x, y * k, z * k)
        return self
    def boca(self, a): """0 é a da imagem, fechada."""; self.soma("mandibula", -max(0, a)); return self.soma("lingua", max(0, a) * .35)
    def chifre(self, x=0, z=0): self.soma("chifre", x * .4, 0, z * .4); return self.soma("chifreb", x * .6, 0, z * .6)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.12, enrola=0):
        """x+ levanta; y+ leva a ponta para a direita; `enrola` levanta só a ponta; com `fase`, uma onda corre da garupa para a ponta."""
        for i, (k, e) in enumerate(zip((.8, 1.0, 1.1, 1.1), (-.3, .3, .6, .6))):
            self.soma(f"rabo{i + 1}", -(x * k / 4 + enrola * e), y * k / 4); fase is None or self.soma(f"rabo{i + 1}", -onda_x * k / 4 * onda(2 * fase, atraso * i), onda_y * k / 4 * onda(fase, atraso * i))
        return self
    def vela(self, abre=0, fecha=0, murcha=0, fase=None, onda_=0, tomba=0):
        """O leque: `abre` o espalha e estica, `fecha` o deita para trás com as bananas lado a lado, `murcha` as derruba para os lados; com `fase`, uma brisa passa por ele."""
        for i in range(1, 9):
            c = (4.8 - i) / 3.8; s = 1 if i % 2 else -1; x = 9 * abre * c + fecha * (6, 9, 22, 30, 35, 40, 44, 34)[i - 1] + murcha * (2, 4, 12, 16, 19, 22, 24, 18)[i - 1]; z = s * (5.5 * fecha + (26 + 5 * (i % 3)) * murcha) + tomba * (.6 + .4 * abs(c))
            if fase is not None: x += onda_ * onda(fase, .09 * (8 - i)); z += onda_ * .7 * onda(fase, .3 + .09 * (8 - i))
            self.soma(f"vela{i}", x, 0, z)
            if VELA[i - 1][1]: self.soma(f"vela{i}b", -10 * abre + 8 * fecha + 14 * murcha + (0 if fase is None else onda_ * 1.2 * onda(fase, .15 + .09 * (8 - i))), 0, s * (30 * murcha - 2 * fecha) + tomba * .5)
        return self
    # os braços: `x` leva para a frente (+) o braço inteiro, `cot` fecha o cotovelo, `abre` afasta do corpo
    def braco(self, l, x=0, abre=0, cot=0, mao=0, dedos=0, torce=0):
        s = sinal(l); self.soma("braco" + l, x, torce * s, abre * s); self.soma("antebraco" + l, cot); self.soma("mao" + l, mao)
        for i in range(3): self.soma(f"unha{i + 1}{l}", -dedos * (.8 + .1 * i), 0, dedos * .1 * s * (1 - i))
        return self
    def bracos(self, *a, **k): [self.braco(l, *a, **k) for l in LADOS]; return self
    # os pés
    def pe(self, l, dx=0, dy=0, dz=0, giro=0, tarso=0, preso=0.0, vira=0):
        """Desvio do pé a partir do lugar parado (dx+ = para fora); `giro`: x- aponta os dedos para o chão; `tarso`: x+ deita o trecho acima para trás; `vira`: os dedos para fora; `preso`: quanto acompanha o corpo."""
        self.alvo[l] += (dx * sinal(l), dy, dz, giro, tarso, vira * sinal(l)); self.preso[l] = max(self.preso[l], preso); return self
    def pes(self, *a, **k): [self.pe(l, *a, **k) for l in LADOS]; return self
    def garras(self, l, a): [self.soma(f"dedo{i}{l}", a) for i in (1, 2, 3)]; return self

    def tamanho(self, o): return np.ones(3)
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def baixo(self, *os_): return min((lambda A, V: V[1] + (self.b.CANTOS[o] @ A[1]).min())(*self.mundo(o)) for o in os_)
    def pousa(self, o, alvo, faixa=(-40, 40), mede=None, w=1.0):
        """Gira `o` em x até o ponto mais baixo de `mede` ficar na altura `alvo` (`w`: quanto do caminho)."""
        mede = mede or (o,); s = -1 if o.startswith("rabo") else 1; v = self.setdefault(o, [0.0] * 6)[:]; a, b = faixa
        for _ in range(16):
            m = (a + b) / 2; self[o] = [v[0] + m, *v[1:]]
            if (self.baixo(*mede) - alvo) * s > 0: b = m
            else: a = m
        self[o] = [v[0] + (a + b) / 2 * w, *v[1:]]; return self
    def limita(self, alvo=.3):
        """O queixo não entra no chão: o pescoço sobe o que faltar."""
        return self.pousa("pescoco", alvo, (0, 70), ("mandibula", "cabeca")) if self.baixo("mandibula", "cabeca") < alvo else self
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A, q = self.mundo(self.b.m.PAI[o1])[0], self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.0)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        P = self.b.m.PIVO; n0 = np.array((-1.0, 0, 0))
        for l, (dx, dy, dz, g, h, vi) in self.alvo.items():
            os_ = [o + l for o in ("coxa", "perna", "canela", "pe")]; pe = os_[-1]; A, V = self.mundo("corpo"); w = self.preso[l]; M = np.eye(3) if w < .02 else parte(A, w); alvo = P[pe] + (dx, dy, dz); alvo = alvo * (1 - w) + (V + A @ (alvo - P["corpo"])) * w; Y = rot(0, -vi, 0); junta = M @ Y @ np.array((0, 0, -1.0))
            for _ in range(4):          # nada entra no chão
                R3 = M @ Y @ rot(h, 0, 0); R2 = self.membro(*os_[:3], alvo + R3 @ (P[os_[2]] - P[pe]), junta, n0); self.setdefault(os_[2], [0.0] * 6)[:3] = euler(R2.T @ R3); self.setdefault(pe, [0.0] * 6)[:3] = euler(R3.T @ M @ Y @ rot(g, 0, 0)); y = self.baixo(pe, *(f"dedo{i}{l}" for i in (1, 2, 3)))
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
        self.AW, self.DW, self.AR, self.DR = 7.6, .6, 11.5, .4; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, swim=34.0)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.2, "loop"), run=(self.run, .9, "loop"), float=(self.float_, 4.0, "loop"), swim=(self.swim, 1.4, "loop"),
                          bite_r=(lambda t: self.bite(t, 1), 1.0, "once"), bite_l=(lambda t: self.bite(t, -1), 1.0, "once"), snap=(self.snap, 1.0, "once"), sweep=(self.sweep, 1.6, "once"), roar=(self.roar, 2.2, "once"), eat=(self.eat, 1.9, "once"),
                          lie=(self.lie, 2.4, "once"), rest=(self.rest, 8.0, "loop"), rise=(self.rise, 1.4, "once"), yawn=(self.yawn, 3.0, "once"), doze=(self.doze, 2.0, "once"), sleep=(self.sleep, 5.0, "loop"), wake=(self.wake, 1.2, "once"),
                          death=(self.death, 2.6, "hold"), flinch=(self.flinch, .5, "once"), sail_open=(self.sail_open, .5, "loop"), sail_shut=(self.sail_shut, .5, "loop"), sail_wilt=(self.sail_wilt, .5, "loop"))
    def pose(self, n, t):
        self.chao = True; p = self.LISTA[n][0](t).resolve()
        if n not in SOMADAS: return p
        q = Pose(self).resolve(); r = Somada(self)
        for o in {*p, *q}: d = [a - b for a, b in zip(p.get(o, [0.0] * 6), q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def mostra(self, n, t):
        if n not in SOMADAS: return self.pose(n, t)
        base = self.pose("rest", t) if n == "yawn" else self.pose("swim", t / 1.4 % 1 * 1.4) if n == "snap" else Pose(self).resolve(); s = Somada(self); d = self.pose(n, t); [s.soma(o, *v) for k in (base, d) for o, v in k.items()]; return s

    # ---------------------------------------------------------------- parado e andando
    def vivo(self, t, r=1.0, dur=8):
        """A respiração de um bicho pesado: o peito enche, o pescoço sobe com ele, a vela balança na brisa e a cauda ondula devagar."""
        p = Pose(self); f = t / dur; o = onda(3 * f)
        p.corpo(.5 * r * o, 0, .6 * r * onda(f), (-.45 + .4 * o) * r, 0, .5 * r * onda(f)); p.peito(1.2 * r * onda(3 * f, .06)); p.pescoco(1.2 * r * onda(3 * f, .1), -1.4 * r * onda(3 * f, .16), .6 * r * onda(3 * f, .2)); p.cauda(1.5 * r * onda(3 * f, .2), 0, f, 26 * r, 0); p.vela(fase=2 * f, onda_=2.2 * r)
        for l, d in (("_d", 0), ("_e", .08)): p.braco(l, 2 * r * onda(3 * f, .1 + d), 1 * r, 3 * r * onda(3 * f, .2 + d), 3 * r * onda(3 * f, .3 + d), 5 * r * onda(3 * f, .35 + d))
        return p
    def idle(self, t):
        """Olha para um lado e para o outro, cheira o ar, e as mãos se abrem e fecham uma depois da outra."""
        p = self.vivo(t); a = L(t, (.6, 0), (1.5, 1), (2.7, 1), (3.6, 0)); b = L(t, (4.0, 0), (4.9, 1), (6.0, 1), (7.0, 0)); c = L(t, (1.4, 0), (1.9, 1), (2.6, 1), (3.1, 0)); p.pescoco(6 * a - 5 * b, 5 * a - 4 * b, -4 * a - 4 * b, 46 * a - 40 * b, 6 * a - 5 * b); p.peito(0, 5 * a - 4 * b); p.boca(2.5 * c * abs(onda(t * 1.6))); p.cauda(0, 12 * a - 10 * b)
        for l, h in (("_d", morro(t, 4.6, 5.8)), ("_e", morro(t, 1.2, 2.4))): p.braco(l, 14 * h, 6 * h, 22 * h, -10 * h, 26 * h)
        return p
    def passo(self, p, l, f, A, dur, alto, giro, dz=0.0, dx=0.0):
        """Um pé na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo e sai pelos dedos; no ar volta por cima, com os dedos caídos."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = max(0, u - .68) / .32; p.pe(l, dx, 0, z + dz, giro * .62 * s * s, -1.0 * z + 3 * (1 - u) - 9 * s); p.garras(l, -giro * .62 * s * s * .85); return
        u = (f - dur) / (1 - dur); v = 2 * (1 - dur) / dur * .7; k = (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) - (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); s = math.sin(math.pi * u); p.pe(l, dx, alto * s ** 1.1, A * k + dz, giro * (.62 * (1 - u) ** 2 + 1.0 * s) * (1 - u ** 5), -1.0 * A * k - 9 * (1 - u) + 3 * u + 26 * s); p.garras(l, -giro * .53 * (1 - u) ** 2 - 14 * s)
    def walk(self, t):
        """Passo de bicho grande: o peso cai em cada pé, a garupa rebola, o pescoço vai e vem para a cabeça ficar parada e a cauda varre ao contrário."""
        t = t / 1.2; p = Pose(self); a, b = onda(t, .05), onda(2 * t, .12)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AW, self.DW, 4.8, -46, -.6, -1.2)
        p.corpo(-1 + .8 * b, 3.5 * onda(t, .28), 3.2 * a, -1.6 + .85 * onda(2 * t, .15), 0, 1.5 * a); p.peito(.8 * onda(2 * t, .2), -3 * onda(t, .28), -2 * a); p.pescoco(3.6 * onda(2 * t, .3), -4.6 * onda(2 * t, .33), 1.8 * onda(2 * t, .4), 3.4 * onda(t, .78), -1.6 * a); p.chifre(2 * onda(2 * t, .5)); p.cauda(2 + 2 * onda(2 * t, .35), 0, t - .1, 34, 6); p.vela(fase=2 * t, onda_=1.8, tomba=-2.2 * onda(t, .2))
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, 8 * s, 1, 8 + 5 * onda(t, d + .22), 5 * onda(t, d + .3), 6)
        return p
    def run(self, t):
        """Corrida: o corpo baixa, estica-se da cauda ao focinho e quica entre um pé e outro; os braços se recolhem."""
        t = t / .9; p = Pose(self); a, b = onda(t, .02), onda(2 * t, .02)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AR, self.DR, 7.4, -62, .5, -1.8)
        p.corpo(-5 + 1.6 * onda(2 * t, .2), 3.6 * onda(t, .24), 3 * a, -2.8 + 1.5 * b, -1, 1.2 * a); p.peito(1.5 * onda(2 * t, .16), -4 * onda(t, .24), -2 * a); p.pescoco(-13 + 4 * onda(2 * t, .25), -7 - 5 * onda(2 * t, .28), 17 + 2.4 * onda(2 * t, .34), 4 * onda(t, .74)); p.boca(5 + 2.5 * onda(2 * t, .4)); p.chifre(6 + 4 * onda(2 * t, .4)); p.cauda(9 + 3 * onda(2 * t, .3), 0, t - .08, 30, 10); p.vela(fecha=.18, fase=2 * t, onda_=3.2, tomba=-2.5 * onda(t, .2))
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, -14 + 11 * s, 2, 46 + 9 * onda(t, d + .2), -16 + 6 * onda(t, d + .3), 24)
        return p

    # ---------------------------------------------------------------- na água
    def nada(self, f, r, rema):
        """Corpo baixo: o pescoço se deita à frente com o focinho à flor da água, os pés remam recolhidos e a cauda ondula de lado."""
        self.chao = False; p = Pose(self); p.corpo(0, 2.4 * r * onda(f, .3), 2.5 * onda(f, .1), -.6 + .5 * onda(2 * f)); p.peito(1, -3.5 * r * onda(f, .3)); p.pescoco(-17 + 1.4 * onda(2 * f, .1), -21 - 1.6 * onda(2 * f, .16), 43 + .8 * onda(2 * f, .2), -5 * r * onda(f, .42)); p.cauda(2, 0, f, 58 * r, 0, .17); p.vela(fase=f, onda_=1.8, tomba=-2.5 * r * onda(f, .1))
        for l, d in (("_d", 0), ("_e", .5)):
            g = f + d; s, c = onda(g), onda(g, .25); p.pe(l, -1.4, 9.0 + 2.4 * max(0, c) * rema, 11 + 5.5 * s * rema, -48 - 22 * c * rema, 26 + 14 * c * rema, 1); p.garras(l, -12 - 14 * c * rema); q = onda(g, .4); p.braco(l, -32 + 13 * q * rema, 7 + 4 * max(0, q), 26 + 10 * onda(g, .5) * rema, -10 + 9 * q, 12)
        return p
    def float_(self, t): p = self.nada(t / 4, .45, .6); a = onda(t / 4, .1); return p.pescoco(3, 2, 0, 12 * a)
    def swim(self, t): return self.nada(t / 1.4, 1, 1)

    # ---------------------------------------------------------------- os golpes
    def bite(self, t, s):
        """O pescoço recua armado num S, com a boca se abrindo; o corpo inteiro cai para a frente e a boca fecha embaixo aos 0,5 s; então ele sacode o que pegou e se ergue."""
        p = Pose(self); a = K(t, (0, 0), (.3, 1), (.38, .8), (.5, 0), (1, 0)); b = K(t, (.3, 0), (.42, .72), (.5, 1), (.6, 1.02), (.74, .72), (1, 0)); m = K(t, (0, 0), (.2, .5), (.36, 1), (.44, .95), (.5, 0), (1, 0)); c = L(t, (.52, 0), (.58, 1), (.66, -1), (.74, .5), (.86, 0)); i = baque(t, .5, .8)
        p.corpo(7 * a - 17 * b + 1.2 * i, -4 * s * a, 2 * s * a, -1.4 * a - 3.0 * b, 3.2 * a - 4.4 * b); p.peito(3 * a - 7 * b, 5 * s * a); p.pescoco(25 * a - 30 * b, 20 * a - 23 * b, -30 * a + 23 * b + 3 * i, 26 * s * a - 6 * s * b + 11 * c, 14 * s * a - 6 * s * b + 9 * c); p.boca(38 * m); p.chifre(-8 * a + 12 * b, 5 * c); p.cauda(-7 * a + 20 * b, -14 * s * a + 10 * s * b, enrola=6 * b); p.vela(abre=.8 * min(1, a + b), tomba=5 * c)
        for l in LADOS: q = 1 if sinal(l) == s else .7; p.braco(l, -18 * a + 20 * b * q, 5 * a + 9 * b, 12 * a + 14 * b, 8 * b, -22 * a + 24 * b)
        r = "_d" if s > 0 else "_e"; e = "_e" if s > 0 else "_d"; k = L(t, (.28, 0), (.44, 1), (.72, 1), (.98, 0)); p.pe(r, .5 * k, 4.0 * (morro(t, .28, .44) + .6 * morro(t, .74, .98)), -5.5 * k, -20 * morro(t, .28, .44), 5.5 * k); p.pe(e, 0, 0, 1.0 * k, -16 * b, -9 * b); p.garras(e, 13 * b); return p.limita(1.6)
    def snap(self, t):
        """A mordida nadando: só o pescoço e a boca."""
        p = Pose(self); a = K(t, (0, 0), (.3, 1), (.5, 0), (1, 0)); b = K(t, (.3, 0), (.5, 1), (.64, .9), (1, 0)); m = K(t, (0, 0), (.2, .5), (.36, 1), (.44, .95), (.5, 0), (1, 0)); c = L(t, (.52, 0), (.58, 1), (.66, -1), (.76, .5), (.9, 0)); p.pescoco(17 * a - 7 * b, 14 * a - 3 * b, -20 * a + 5 * b, 13 * c, 11 * c); p.boca(38 * m); return p
    def sweep(self, t):
        """Torce o corpo para um lado, com a cauda armada do outro; então gira inteiro sobre os pés, a cauda esticada rente ao chão passando por todos os lados, e freia no lugar."""
        a = K(t, (0, 0), (.36, 1), (.5, .7), (.7, 0), (1.6, 0)); g = L(t, (.38, 0), (1.22, 1)); v = morro(t, .42, 1.22); f = K(t, (1.1, 0), (1.26, 1), (1.42, -.3), (1.6, 0)); p = Pose(self)
        p.corpo(-3 * a - 2 * v, 34 * a - 360 * g - 9 * f, -3 * a + 7 * v, -3.4 * a - 3.8 * v); p.peito(-3 * v, 13 * a - 12 * v + 6 * f); p.pescoco(-6 * a - 15 * v, -4 * a - 10 * v, 9 * a + 23 * v, 30 * a - 58 * v + 20 * f, 6 * v); p.boca(9 * a + 20 * v); p.vela(abre=.6 * a + .8 * v, tomba=-9 * v + 8 * f); w = L(t, (.3, 0), (.52, 1), (1.12, 1), (1.4, 0)); p.cauda(-10 * a - 62 * w, -50 * a - 36 * v + 26 * f, enrola=-4 * w); p.bracos(-10 * v - 5 * a, 6 * a + 14 * v, 15 * v, 0, 14 * v)
        for l, d in (("_d", 0), ("_e", .5)):          # pisa em volta: cada pé sobe na sua vez enquanto o corpo gira
            h = max(0, onda(2.5 * g, d)) if 0 < g < 1 else 0; p.pe(l, 1.4 * v + .8 * a, 3.4 * h, 0, -26 * h, 9 * h, 1)
        p.alvo["_d"][1] += 3.4 * a + 3.8 * v; p.alvo["_e"][1] += 3.4 * a + 3.8 * v; return p          # o corpo baixa, os pés não
    def roar(self, t):
        """Finca os pés, um de cada vez, encolhe o pescoço enchendo o peito e solta o rugido com a cabeça alta, a boca escancarada e a vela toda aberta."""
        p = Pose(self); a = L(t, (.1, 0), (.5, 1), (.7, 0)); b = K(t, (.5, 0), (.78, 1.06), (1.0, 1), (1.6, 1), (2.2, 0)); v = math.sin(t * 46) * L(t, (.6, 0), (.75, 1), (1.5, 1), (1.8, 0)); q = L(t, (0, 0), (.3, 1), (1.75, 1), (2.15, 0)); y = K(t, (.6, 0), (.95, 1), (1.35, -1), (1.75, 0))
        p.corpo(-6 * a + 9 * b + .3 * v, 0, 0, -2.8 * a - 1.0 * b, 1.4 * a - 1.0 * b); p.peito(-3 * a + 6 * b); p.pescoco(18 * a + 7 * b, 10 * a + 9 * b, -33 * a + 14 * b + .9 * v, 20 * y, 0); p.boca(6 * a + 36 * b + 1.4 * v); p.chifre(-6 * b); p.cauda(6 * a - 10 * b, 14 * y, enrola=8 * b); p.vela(fecha=.3 * a, abre=1.25 * b, fase=t * 5, onda_=1.5 * b); p.bracos(-14 * a + 22 * b, 4 * a + 20 * b, 12 * a - 16 * b, -10 * b, -26 * b + 12 * a)
        p.pe("_d", 1.8 * q, 3.4 * (morro(t, .08, .32) + morro(t, 1.85, 2.15)), -2.4 * q, -14 * morro(t, .08, .32)); p.pe("_e", 1.8 * L(t, (.24, 0), (.5, 1), (1.75, 1), (2.0, 0)), 3.4 * (morro(t, .26, .5) + morro(t, 1.65, 1.95)), 1.6 * L(t, (.24, 0), (.5, 1), (1.7, 1), (1.95, 0)), -14 * morro(t, .26, .5)); return p
    def flinch(self, t):
        p = Pose(self); a = K(t, (0, 0), (.08, 1), (.2, .45), (.32, -.18), (.5, 0)); p.corpo(3.2 * a, 0, 3 * a, -.9 * a); p.peito(0, 5 * a); p.pescoco(9 * a, 8 * a, -13 * a, 15 * a, 9 * a); p.boca(15 * max(0, a)); p.cauda(-10 * a, 20 * a); p.vela(tomba=9 * a, abre=.5 * a); return p.bracos(9 * a, 7 * a, 16 * a, 0, 14 * a)
    def eat(self, t):
        """Abaixa o focinho até o chão, abocanha a banana aos 0,7 s, joga a cabeça para trás e engole, satisfeito."""
        p = Pose(self); b = K(t, (0, 0), (.5, .95), (.7, 1), (.8, .95), (1.15, 0), (1.9, 0)); u = K(t, (.8, 0), (1.15, 1), (1.45, .9), (1.9, 0)); m = K(t, (.25, 0), (.55, 1), (.62, .95), (.7, .1), (.95, .3), (1.05, 0), (1.9, 0)) + .32 * morro(t, 1.12, 1.26) + .25 * morro(t, 1.3, 1.44); p.corpo(-20 * b + 4 * u, 0, 0, -4.4 * b - .6 * u, -1.5 * b); p.peito(-8 * b + 3 * u); p.pescoco(-34 * b + 13 * u, -26 * b + 11 * u, 16 * b + 7 * u + 3 * onda(t * 5) * morro(t, 1.1, 1.5), 6 * onda(t * 2.4) * morro(t, 1.0, 1.9)); p.boca(26 * m); p.cauda(20 * b - 3 * u, 0, t * 1.1, 22 * suave(t / .3) * suave((1.9 - t) / .3)); p.bracos(-6 * b + 5 * u, 7 * b, 34 * b + 16 * u, 0, 14 * u); p.pes(0, 0, 0, 0, 5 * b); return p.limita(.4)

    # ---------------------------------------------------------------- o descanso na praia
    def deitado(self, t, k=1.0, dorme=0.0, dur=8, r=1.0):
        """De bruços, com as pernas dobradas ao lado do corpo e as mãos à frente; `k`: quanto já deitou; `dorme`: o pescoço no chão, a cauda em volta, os olhos fechados."""
        p = Pose(self); f = t / dur; o = onda(2 * f) * r; w = 1 - dorme
        p.corpo(k * (2.0 + .5 * o), 0, 0, -19.6 * k + .30 * o * k, 0); p.peito(-2.0 * k + .9 * o * k); [p.pe(l, 1.4 * k, 0, -10.6 * k, 0, 63 * k, 0, 8 * k) for l in LADOS]; p.bracos(-22 * k, 6 * k, 66 * k, 20 * k, -10 * k)
        p.pescoco(k * (w * (12 + 1.3 * onda(2 * f, .1) * r) - 33 * dorme + .8 * o * dorme), k * (w * (7 - 1.4 * onda(2 * f, .14) * r) - 41 * dorme), k * (w * (-12 + .6 * onda(2 * f, .2) * r) + 73 * dorme), k * dorme * 16, 0)
        p.cauda(-5 * k, k * (10 * w * onda(f, .1) + 74 * dorme), enrola=0); p.vela(fecha=0 * k, fase=2 * f, onda_=1.3 * r); return p
    def pousado(self, p, k=1.0):
        """A cauda encosta no chão, gomo por gomo, e o queixo não passa dele (`k`: quanto já deitou)."""
        if k > .02: [p.pousa(f"rabo{i}", y, w=k) for i, y in ((1, 1.0), (2, .4), (3, .3), (4, .3))]
        return p.limita()
    def rest(self, t):
        """Deitado olhando o mar: respira fundo, vira a cabeça devagar e a ponta da cauda bate de leve na areia."""
        p = self.deitado(t); a = L(t, (.8, 0), (2.0, 1), (3.2, 1), (4.2, 0)); b = L(t, (4.8, 0), (5.8, 1), (6.6, 1), (7.6, 0)); p.pescoco(-3 * b, 0, 2 * a - 3 * b, 28 * a - 22 * b, 5 * a - 4 * b); self.pousado(p); u = abs(onda(t / 8 * 4)) * L(t, (2, 0), (2.6, 1), (5.4, 1), (6, 0)); p.soma("rabo3", -9 * u); return p.soma("rabo4", -12 * u)
    def lie(self, t):
        """Procura o lugar com os pés, dobra as pernas, baixa a garupa primeiro e o peito depois, e se ajeita."""
        k = L(t, (.35, 0), (1.8, 1)); p = self.deitado(0, k); x = K(t, (.35, 0), (.9, 1), (1.5, -.4), (1.9, 0), (2.4, 0)); j = K(t, (1.75, 0), (1.95, 1), (2.15, -.5), (2.4, 0)); p.corpo(7 * x, 0, 2.2 * j, .4 * abs(j)); p.pescoco(-9 * x, -4 * x, 7 * x, 0, 4 * j); p.vela(fase=0, onda_=0, tomba=-5 * j)
        for l, a in (("_d", 0), ("_e", .16)): p.pe(l, 0, 2.6 * morro(t, .02 + a, .28 + a), 0, -12 * morro(t, .02 + a, .28 + a))
        return self.pousado(p, k)
    def rise(self, t):
        """Joga o pescoço para a frente, empurra com as mãos e levanta de uma vez, sacudindo a areia."""
        k = 1 - L(t, (.12, 0), (.95, 1)); p = self.deitado(0, k); x = K(t, (0, 0), (.3, 1), (.8, -.5), (1.1, 0), (1.4, 0)); j = L(t, (.85, 0), (.97, 1), (1.09, -1), (1.2, .7), (1.4, 0)); p.corpo(-6 * x, 0, 3 * j); p.pescoco(-12 * x, -8 * x, 13 * x, 0, 9 * j); p.vela(tomba=10 * j); p.cauda(0, 16 * j); return self.pousado(p, k)
    def yawn(self, t):
        """O bocejo: o pescoço se estica para cima, a boca abre inteira, treme no fim e fecha estalando."""
        p = Pose(self); a = K(t, (0, 0), (.8, .8), (1.4, 1), (2.0, .95), (2.6, 0), (3, 0)); m = K(t, (.35, 0), (1.1, .85), (1.5, 1), (2.0, .95), (2.35, 0), (3, 0)); v = math.sin(t * 40) * morro(t, 1.3, 2.1); c = morro(t, 2.4, 2.9); p.pescoco(9 * a, 8 * a, 13 * a + .7 * v, 0, 7 * a); p.boca(40 * m + 6 * c * abs(onda(t * 4)) + v); p.vela(abre=.35 * a); p.bracos(4 * a, 0, 0, 0, -20 * a); return p
    def sleep(self, t):
        """Dormindo: a cabeça no chão, a cauda em volta do corpo, o peito sobe devagar e a boca treme no ronco."""
        p = self.pousado(self.deitado(t, 1, 1, 5, 1.3)); return p.boca(3.2 * morro(t % 2.5, .5, 1.4) * (1 + .3 * math.sin(t * 60)))
    def doze(self, t):
        """A cabeça pesa, sobe de susto uma vez, e desce até o chão."""
        d = K(t, (0, 0), (.6, .45), (.85, .3), (1.7, 1), (2, 1)); return self.pousado(self.deitado(0, 1, min(1, max(0, d))))
    def wake(self, t): return self.pousado(self.deitado(0, 1, 1 - L(t, (0, 0), (1.05, 1))))

    def death(self, t):
        """Cambaleia, ergue um último rugido, as pernas cedem e ele tomba de lado; a vela desaba depois do corpo e a cauda por último."""
        p = Pose(self); a = K(t, (0, 0), (.3, 1), (.65, .3), (.9, 0), (2.6, 0)); c = L(t, (.6, 0), (1.35, 1)); g = suave((t - .75) / .62) ** 1.4; i = baque(t, 1.36, 1.0); y = K(t, (0, 0), (.25, 1), (.55, -.7), (.8, 0), (2.6, 0)); s = L(t, (1.0, 0), (1.75, 1)); f = L(t, (1.4, 0), (2.3, 1))
        p.corpo(8 * a - 5 * c * (1 - g), 6 * y, -78 * g - 4 * i * g + 5 * y, -9 * c * (1 - g) - 15.6 * g + .5 * abs(i), 0, 3 * y + 7 * g); p.peito(5 * a - 4 * f, 4 * y); p.pescoco(18 * a - 16 * c - 6 * f, 14 * a - 10 * c, 6 * a + 6 * c - 6 * f, 14 * y, -14 * f); p.boca(30 * a + 9 * f); p.cauda(10 * a - 6 * f, 22 * y - 16 * f, enrola=4 * a); p.vela(abre=.6 * a, murcha=.62 * s, tomba=-8 * i); p.bracos(26 * a - 10 * f, 10 * a, 20 * c, 0, 16 * a + 14 * f); p.braco("_d", 34 * g, -16 * g, 40 * g, 20 * g); p.pes(0, 0, 0, 0, 0, g); p.pe("_d", 0, 9 * g, 4 * g, -34 * g, 30 * g); p.pe("_e", -.5 * g, 7 * g, 8 * g, -40 * g, 26 * g); return p

    # ---------------------------------------------------------------- a vela
    def sail_open(self, t): return Pose(self).vela(abre=1, fase=t * 2, onda_=1.2)
    def sail_shut(self, t): return Pose(self).vela(fecha=1)
    def sail_wilt(self, t): return Pose(self).vela(murcha=1)


def enxuga(ks, tol):
    if len(ks) < 3: return ks
    a, b = ks[0], ks[-1]; pior, onde = 0, 0
    for i in range(1, len(ks) - 1): w = (ks[i][0] - a[0]) / (b[0] - a[0]); e = max(abs(ks[i][c] - a[c] - (b[c] - a[c]) * w) for c in (1, 2, 3)); pior, onde = (e, i) if e > pior else (pior, onde)
    return [a, b] if pior <= tol else enxuga(ks[:onde + 1], tol)[:-1] + enxuga(ks[onde:], tol)
def perto(v, u): return min(([c + 360 * round((r - c) / 360) for c, r in zip(o, u)] for o in (v, (v[0] + 180, 180 - v[1], v[2] + 180))), key=lambda o: sum((a - b) ** 2 for a, b in zip(o, u)))
def falhas(P, tol=2.5):
    """Entre quais quadros a passagem reta dos ângulos (é assim que o jogo os liga) se afasta do giro mais curto: o meio de cada um deles."""
    ts = sorted(P); out = []
    for a, b in zip(ts, ts[1:]):
        for o in P[a].keys() & P[b].keys():
            u = P[a][o][:3]; v = perto(P[b][o][:3], u)
            if max(abs(x - y) for x, y in zip(u, v)) < 4: continue
            A, B = rot(*u), rot(*v); M = rot(*((x + y) / 2 for x, y in zip(u, v))); C = parte(B @ A.T, .5) @ A
            if math.degrees(math.acos(max(-1.0, min(1.0, (np.trace(C.T @ M) - 1) / 2)))) > tol: out.append((a + b) / 2); break
    return out
def quadros(nome):
    b = Bicho(Modelo()); f, dur, modo = b.LISTA[nome]; q_ = 40 if modo == "loop" and dur <= 1.2 else 20; n = round(dur * q_); bones = {}; P = {i / q_: b.pose(nome, i / q_) for i in range(n + 1)}
    for _ in range(3): P.update({t: b.pose(nome, t) for t in falhas(P)})
    for t, p in sorted(P.items()):
        for o, v in p.items(): q = bones.setdefault(o, dict(rotation=[], position=[])); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
    limpo = {}
    for o, cs in bones.items():
        for c, ks in cs.items():
            if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.25, position=.05)[c])]
    return nome, dict(duracao=dur, modo=modo, ossos=limpo)
def montar(m):
    from concurrent.futures import ProcessPoolExecutor
    b = Bicho(m)
    with ProcessPoolExecutor(4) as e: return dict(e.map(quadros, b.LISTA)), b.passada


if __name__ == "__main__": b = Bicho(Modelo()); print({k: round(v, 2) for k, v in b.passada.items()}); [b.pose(n, d * k / 6) for n, (f, d, _) in b.LISTA.items() for k in range(7)]
