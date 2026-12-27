"""
As animações do Megaloraptor e do Ultravenator (as mesmas). Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do
Blockbench 5: graus, x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado
esquerdo é -x, a frente é -z.

Os pés têm alvos, resolvidos por cinemática inversa: ficam presos no chão enquanto carregam o corpo, e nada entra no chão. `walk` e `run` são tocados pela distância
andada (`passada`, unidades por volta). As SOMADAS são só a diferença para ele parado e se somam ao resto: ele morde, arranha e chama sem parar de correr, e os espinhos
se eriçam ou se deitam por cima de qualquer coisa. Os tempos são os do MegaloraptorEntity (20 ticks = 1 s).
"""
import copy, math
import numpy as np
from modelo import ESPINHOS, Modelo, euler, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("flinch", "bite", "claw_r", "claw_l", "call", "bristle", "flat")
MORDE, ARRANHA = .35, .35          # quando a boca fecha e quando a garra passa, em segundos
DORSO = tuple(ESPINHOS)          # da testa para a ponta da cauda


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
    def peito(self, x=0, y=0, z=0): return self.soma("torax", x, y, z)
    def pescoco(self, a=0, b=0, c=0, y=0, z=0):
        """`a`, `b`, `c`: quanto sobem a base do pescoço, o alto dele e a cabeça; `y` e `z` se dividem entre os três."""
        for o, x, k in (("pescoco1", a, .3), ("pescoco2", b, .35), ("cabeca", c, .35)): self.soma(o, x, y * k, z * k)
        return self
    def boca(self, a): """0 é a da imagem, entreaberta; -9 a fecha."""; return self.soma("queixo", -a)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.12, enrola=0):
        """x+ levanta; y+ leva a ponta para a direita; `enrola` levanta só a ponta; com `fase`, uma onda corre da garupa para a ponta."""
        for i, (k, e) in enumerate(zip((.8, 1.0, 1.1, 1.1), (-.3, .3, .6, .6))):
            self.soma(f"rabo{i + 1}", -(x * k / 4 + enrola * e), y * k / 4); fase is None or self.soma(f"rabo{i + 1}", -onda_x * k / 4 * onda(2 * fase, atraso * i), onda_y * k / 4 * onda(fase, atraso * i))
        return self
    def espinhos(self, deita=0, fase=None, onda_=0, corre=None):
        """`deita`: graus para trás (negativo os eriça); com `fase`, uma onda passa por eles; com `corre` (0 a 1), eles se movem um depois do outro, da cauda para a testa."""
        for i, n in enumerate(DORSO):
            k = 1.0 if corre is None else suave((corre * 1.5 - (1 - i / (len(DORSO) - 1))) / .5 + 0.0) if corre < 1 else 1.0
            self.soma("espinho_" + n, deita * k * (1 if n[:5] != "cauda" else .8) + (0 if fase is None else onda_ * onda(fase, .06 * i)))
        return self
    # os braços: `x` leva para a frente (+) o braço inteiro, `cot` fecha o cotovelo, `abre` afasta do corpo, `dedos` + fecha a mão
    def braco(self, l, x=0, abre=0, cot=0, mao=0, dedos=0, torce=0):
        s = sinal(l); self.soma("braco" + l, x, torce * s, abre * s); self.soma("antebraco" + l, cot); self.soma("mao" + l, mao)
        for i in range(3): self.soma(f"dedinho{i + 1}{l}", -dedos * (.8 + .1 * i), 0, -dedos * .12 * s * (1, -1, -1)[i])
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
        return self.pousa("pescoco1", alvo, (0, 70), ("queixo", "cabeca")) if self.baixo("queixo", "cabeca") < alvo else self
    def maos(self, alvo=.1, lado=0.0, via=(42, 112)):
        """A mão que entraria no chão sobe: o braço vai à frente e o cotovelo fecha só o que falta; deitado (`lado`), ele se recolhe contra o corpo."""
        for l in LADOS:
            os_ = ["antebraco" + l, "mao" + l, *(f"dedinho{i}{l}" for i in (1, 2, 3))] + (["braco" + l] if lado else [])
            if self.baixo(*os_) >= alvo: continue
            A, B = self.setdefault("braco" + l, [0.0] * 6)[:], self.setdefault("antebraco" + l, [0.0] * 6)[:]; a, b = 0.0, 1.0; f = 1 - lado
            for _ in range(14): m = (a + b) / 2; self["braco" + l] = [A[0] + via[0] * m * f, A[1], A[2] - 100 * sinal(l) * m * lado, *A[3:]]; self["antebraco" + l] = [B[0] + via[1] * m * f + 20 * m * lado, *B[1:]]; a, b = (a, m) if self.baixo(*os_) >= alvo else (m, b)
        return self
    def assenta(self, w, *os_):
        """O corpo sobe até nada dele ficar dentro do chão, e (`w`) desce até encostar nele."""
        y = .05 - self.baixo(*os_); return self.corpo(0, 0, 0, y if y > 0 else y * w)
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta sempre do mesmo lado em volta do eixo `e` (atrás do quadril ela aponta para baixo, à frente dele para cima, e nunca vira do avesso). Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A, q = self.mundo(self.b.m.PAI[o1])[0], self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.0)
        e = uni(np.cross(e, u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        P = self.b.m.PIVO; n0 = np.array((-1.0, 0, 0))
        for l, (dx, dy, dz, g, h, vi) in self.alvo.items():
            os_ = [o + l for o in ("coxa", "perna", "tarso", "pe")]; pe = os_[-1]; A, V = self.mundo("corpo"); w = self.preso[l]; M = np.eye(3) if w < .02 else parte(A, w); alvo = P[pe] + (dx, dy, dz); alvo = alvo * (1 - w) + (V + A @ (alvo - P["corpo"])) * w; Y = rot(0, -vi, 0); junta = M @ Y @ np.array((1.0, 0, 0))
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
        self.AW, self.DW, self.AR, self.DR = 8.0, .6, 15.5, .30; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, .7, "loop"), fall=(self.fall, .6, "loop"), land=(self.land, .45, "once"),
                          bite=(self.bite, .75, "once"), claw_r=(lambda t: self.claw(t, 1), .75, "once"), claw_l=(lambda t: self.claw(t, -1), .75, "once"), call=(self.call, 1.3, "once"), roar=(self.roar, 2.0, "once"),
                          crouch=(self.crouch, .6, "hold"), turn=(self.turn, .4, "hold"), dash=(self.dash, .4, "loop"), burst=(self.burst, .7, "once"), skid=(self.skid, 1.0, "once"), pant=(self.pant, 1.0, "loop"),
                          death=(self.death, 1.7, "hold"), overload=(self.overload, 1.5, "hold"), flinch=(self.flinch, .5, "once"), bristle=(self.bristle, .5, "loop"), flat=(self.flat, 1.0, "loop"))
    def pose(self, n, t):
        self.chao = True; p = self.LISTA[n][0](t).resolve()
        if n in ("land", "crouch", "turn", "skid", "pant", "overload", "burst", "roar"): p.maos(-.7, 0, (95, 14)) if n == "skid" else p.maos()
        if n not in SOMADAS: return p
        q = Pose(self).resolve(); r = Somada(self)
        for o in {*p, *q}: d = [a - b for a, b in zip(p.get(o, [0.0] * 6), q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o que ele estaria fazendo."""
        if n not in SOMADAS: return self.pose(n, t)
        base = self.pose("run", (t * 1.3) % .7) if n in ("bite", "claw_r", "claw_l") else self.pose("idle", t); s = Somada(self); d = self.pose(n, t); [s.soma(o, *v) for k in (base, d) for o, v in k.items()]; return s

    # ---------------------------------------------------------------- parado e correndo
    def idle(self, t):
        """Vivo o tempo todo: respira, vira a cabeça aos trancos, como ave, a inclina para ouvir melhor, abre e fecha os dedos, e a cauda ondula."""
        p = Pose(self); f = t / 6; o = onda(3 * f); olha = L(t, (.7, 0), (.88, 1), (2.1, 1), (2.28, .3), (2.9, .3), (3.06, 0)) - L(t, (3.7, 0), (3.88, 1), (5.0, 1), (5.25, 0)); inc = L(t, (1.2, 0), (1.36, 1), (1.95, 1), (2.12, 0)) - L(t, (4.2, 0), (4.36, 1), (4.85, 1), (5.02, 0))
        p.corpo(.7 * o, 0, .8 * onda(f), -.5 + .35 * o, 0, .5 * onda(f)); p.peito(1.0 * onda(3 * f, .06), 3 * olha); p.pescoco(1.4 * onda(3 * f, .1) - 3 * abs(olha), -1.6 * onda(3 * f, .15), .6 * onda(3 * f, .2) + 2 * abs(olha), 38 * olha, 20 * inc); p.boca(-5 + 2 * onda(3 * f, .12)); p.cauda(1.5 * onda(3 * f, .2), -8 * olha, 2 * f, 26, 0)
        for l, d in (("_d", 0), ("_e", .13)): h = morro(t - 2 * d, 2.3, 3.1); p.braco(l, 2 * onda(3 * f, .1 + d) + 7 * h, 1, 4 * onda(3 * f, .2 + d) + 12 * h, 3 * onda(3 * f, .3 + d), 8 * onda(3 * f, .35 + d) - 30 * h)
        return p.espinhos(0, 3 * f, 2.2)
    def passo(self, p, l, f, A, dur, alto, giro, dz=0.0, dx=0.0):
        """Um pé na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo e sai pelos dedos; no ar volta dobrado por cima e se estica para pisar."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = max(0, u - .6) / .4; p.pe(l, dx, 0, z + dz, giro * .62 * s * s, -1.2 * z * 8 / A + 4 * (1 - u) - 9 * s); p.garras(l, -giro * .62 * s * s * .85); return
        u = (f - dur) / (1 - dur); v = 2 * (1 - dur) / dur * .6; k = (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) - (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); s = math.sin(math.pi * u); p.pe(l, dx, alto * math.sin(math.pi * u ** .85) ** 1.1, A * k + dz, giro * (.62 * (1 - u) ** 2 + 1.0 * s) * (1 - u ** 5), -9.6 * k - 9 * (1 - u) + 4 * u + 30 * s); p.garras(l, -giro * .53 * (1 - u) ** 2 - 16 * s)
    def walk(self, t):
        """Espreita: passo leve e baixo, a cabeça parada no ar enquanto o corpo passa por baixo dela, e a cauda varre ao contrário."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .12)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AW, self.DW, 5.2, -52, -.6, -1.6)
        p.corpo(-2 + .9 * b, 4 * onda(t, .28), 2.6 * a, -1.9 + .7 * onda(2 * t, .15), 0, 1.0 * a); p.peito(.8 * onda(2 * t, .2), -5 * onda(t, .28), -2 * a); p.pescoco(-5 + 4 * onda(2 * t, .3), 1 - 5 * onda(2 * t, .33), 5 + 1.6 * onda(2 * t, .4), 1.5 * onda(t, .78), -.8 * a); p.boca(-6 + b); p.cauda(3 + 2 * onda(2 * t, .35), 0, t - .1, 32, 5)
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, 7 * s, 1, 10 + 5 * onda(t, d + .22), 5 * onda(t, d + .3), 8)
        return p.espinhos(0, 2 * t, 2.5)
    def run(self, t):
        """A corrida de raptor: o corpo na horizontal, da ponta do focinho à da cauda, os braços recolhidos, os joelhos no peito; ele quase voa entre uma passada e outra."""
        t = t / .7; p = Pose(self); a = onda(t, .02); q = onda(2 * t, .26)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AR, self.DR, 11.5, -84, -.5, -2.4)
        p.corpo(-10 + 2.0 * onda(2 * t, .12), 5 * onda(t, .24), 2.6 * a, -3.4 + 1.7 * q, -1, .9 * a); p.peito(1.8 * onda(2 * t, .2), -8 * onda(t, .24), -2.4 * a); p.pescoco(-13 - 3 * onda(2 * t, .28), -9 + 3.4 * onda(2 * t, .32), 30 + 1.6 * onda(2 * t, .36), 3.5 * onda(t, .74)); p.boca(2 + 3 * onda(2 * t, .3)); p.cauda(-2 + 4 * onda(2 * t, .36), 0, t - .08, 22, 7)
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, -26 + 9 * s, 2, 54 + 8 * onda(t, d + .2), -14 + 6 * onda(t, d + .3), 26)
        return p.espinhos(12, 2 * t, 3.5)
    def ar(self, p, t, estica=0.0):
        """As pernas no ar, presas ao corpo: dobradas à frente, prontas para pisar, ou (`estica`) para trás, no voo."""
        self.chao = False
        for l, d in (("_d", 0), ("_e", 1)): e = estica; p.pe(l, -.5 * e, (4.0 + 1.6 * d) * (1 - e) + (11 + 1.0 * d) * e, (-3.0 + 4.0 * d) * (1 - e) + (17.5 + 2.6 * d) * e, -20 * (1 - e) - 96 * e, 10 * (1 - e) - 78 * e, 1); p.garras(l, -10 * (1 - e) - 22 * e)
        return p
    def fall(self, t):
        """Caindo: os pés à frente, os braços abertos e a cauda no ar dando equilíbrio."""
        f = t / .6; p = Pose(self); p.corpo(4 + 1.5 * onda(f), 0, 1.6 * onda(f, .2)); p.pescoco(-6, -5 + 1.5 * onda(f, .2), 6); p.boca(4); p.cauda(26 + 3 * onda(f, .3), 0, f, 14, 6); self.ar(p, t)
        for l, d in (("_d", 0), ("_e", .3)): p.braco(l, 12 + 5 * onda(f, d), 22 + 4 * onda(f, .1 + d), -8, -10, -22)
        return p.espinhos(-8, f, 4)
    def land(self, t):
        """Pousa nas duas pernas: elas dobram até quase o chão, a cabeça mergulha e a cauda bate, e ele se levanta na hora."""
        k = K(t, (0, .25), (.09, 1), (.2, .72), (.36, -.12), (.45, 0)); p = Pose(self); p.corpo(-9 * k, 0, 0, -8.5 * k, 1.2 * k); p.peito(-5 * k); p.pescoco(-14 * k, -8 * k, 16 * k); p.boca(9 * k); p.cauda(20 * k, enrola=-5 * k); p.bracos(10 * k, 12 * k, 22 * k, 0, -18 * k); p.pes(1.0 * k, 0, 0, 0, 7 * k); return p.espinhos(16 * k)

    # ---------------------------------------------------------------- os golpes
    def bite(self, t):
        """O pescoço recua em S abrindo a boca, dispara reto e ela se fecha no fim do bote (0,35 s); sacode uma vez o que pegou."""
        a = K(t, (0, 0), (.2, 1), (.26, .9), (.35, 0), (.75, 0)); b = K(t, (.2, 0), (.3, .8), (.35, 1), (.44, .92), (.75, 0)); m = K(t, (0, 0), (.16, .7), (.28, 1), (.35, -.25), (.52, -.25), (.75, 0)); c = math.sin((t - .36) * 30) * morro(t, .36, .68); p = Pose(self)
        p.peito(4 * a - 3 * b, 2 * c); p.pescoco(22 * a - 13 * b, 21 * a - 9 * b, -27 * a + 17 * b, 12 * c, 15 * c); p.boca(36 * m); p.cauda(-6 * a + 9 * b, -7 * c); p.bracos(-8 * a + 14 * b, 3 * a + 8 * b, 8 * a - 10 * b, 0, 10 * a - 24 * b); return p.espinhos(-9 * a - 5 * b)
    def claw(self, t, s):
        """Arma o braço para trás e para fora, com os dedos abertos, e passa a garra na diagonal, de fora para dentro e para baixo (0,35 s), torcendo o peito junto."""
        l, o = ("_d", "_e") if s > 0 else ("_e", "_d"); a = K(t, (0, 0), (.2, 1), (.27, .85), (.38, 0), (.75, 0)); b = K(t, (.22, 0), (.35, .85), (.42, 1), (.52, .85), (.75, 0)); p = Pose(self)
        p.peito(4 * a - 5 * b, s * (-17 * a + 17 * b), s * (6 * a - 7 * b)); p.pescoco(3 * a - 5 * b, 2 * a - 2 * b, -3 * a + 6 * b, s * (15 * a - 14 * b), s * (-5 * a + 7 * b)); p.boca(12 * a + 16 * b); p.cauda(0, s * (-13 * a + 15 * b))
        p.braco(l, 34 * a + 58 * b, 52 * a - 13 * b, 34 * a - 26 * b, -24 * a + 20 * b, -38 * a + 24 * b, -10 * a + 30 * b); p.braco(o, -12 * a - 8 * b, 7 * a + 5 * b, 16 * a + 14 * b, 0, 14 * a); return p.espinhos(-7 * a)
    def call(self, t):
        """O chamado: o pescoço se estica para cima, a garganta pulsa três vezes e os espinhos acompanham."""
        a = K(t, (0, 0), (.2, 1), (1.0, 1), (1.3, 0)); v = abs(math.sin(math.pi * 3 * min(1, max(0, (t - .16) / .84)))) * a; p = Pose(self); p.peito(4 * a); p.pescoco(9 * a - 3 * v, 14 * a + 3 * v, 5 * a + 6 * v); p.boca(-6 * a + 26 * v); p.cauda(-4 * a, 0, t, 12 * a); p.bracos(8 * a, 7 * a, 8 * v, 0, -18 * a); return p.espinhos(-14 * v)
    def roar(self, t):
        """O rugido do líder: finca os pés, encolhe-se enchendo o peito e solta tudo com a cabeça esticada para a frente, a boca escancarada e os espinhos em pé."""
        p = Pose(self); a = L(t, (.05, 0), (.42, 1), (.6, 0)); b = K(t, (.42, 0), (.66, 1.06), (.85, 1), (1.5, 1), (2.0, 0)); v = math.sin(t * 50) * L(t, (.5, 0), (.66, 1), (1.4, 1), (1.7, 0)); q = L(t, (0, 0), (.25, 1), (1.6, 1), (1.95, 0)); y = K(t, (.5, 0), (.85, 1), (1.2, -1), (1.6, 0))
        p.corpo(-7 * a - 4 * b + .3 * v, 0, 0, -3.6 * a - 4.2 * b, 1.6 * a - 1.2 * b); p.peito(-3 * a + 3 * b); p.pescoco(16 * a - 8 * b, 15 * a - 4 * b, -30 * a + 15 * b + .9 * v, 18 * y, 3 * y); p.boca(4 * a + 40 * b + 1.4 * v); p.cauda(8 * a + 13 * b + v, 10 * y, enrola=7 * b); p.bracos(-14 * a + 20 * b, 6 * a + 26 * b, 16 * a + 6 * b, -8 * b, 16 * a - 34 * b)
        for l, d in (("_d", 0), ("_e", .16)): p.pe(l, 2.0 * L(t, (d, 0), (.24 + d, 1), (1.7, 1), (1.95, 0)), 3.4 * (morro(t, d, .24 + d) + morro(t, 1.7, 1.95)), sinal(l) * -2.0 * q, -16 * morro(t, d, .24 + d))
        return p.espinhos(8 * a - 26 * b + 2 * v)

    # ---------------------------------------------------------------- o dash
    def armado(self, p, k, tr=0.0):
        """A mola: garupa baixa, peito quase no chão, o focinho apontado para a presa, os braços para trás e a cauda erguida. `k`: quanto já armou."""
        p.corpo(-9 * k + .3 * tr, 0, 0, -10.6 * k + .12 * tr, 3.6 * k); p.peito(-4 * k); p.pescoco(-16 * k, -15 * k, 41 * k + .4 * tr); p.boca(-7 * k + .5 * tr); p.cauda(30 * k + .8 * tr, 0, enrola=8 * k); p.bracos(-32 * k, 13 * k, 34 * k, -12 * k, -20 * k)
        p.pe("_d", .8 * k, 0, -4.6 * k, 0, 13 * k); p.pe("_e", .8 * k, 0, 4.4 * k, -13 * k, 4 * k); p.garras("_e", 11 * k); return p
    def crouch(self, t):
        """Agacha de uma vez, cava o chão com o pé de trás e treme, com os espinhos se eriçando da cauda para a testa, até o disparo aos 0,6 s."""
        p = Pose(self); k = K(t, (0, 0), (.22, 1.04), (.3, 1), (.5, 1.0), (.6, 1.1)); tr = math.sin(t * 72) * suave((t - .2) / .3); self.armado(p, k, tr); c = morro(t, .24, .46); p.pe("_e", 0, 2.4 * c, 2.6 * onda((t - .24) / .22) * (.24 < t < .46), -14 * c); return p.espinhos(-30, corre=min(1, t / .5))
    def turn(self, t):
        """Entre um dash e o outro: crava um pé, a cauda chicoteia e o corpo já se fecha na mola, apontado para a próxima presa."""
        p = Pose(self); k = K(t, (0, .35), (.16, .8), (.4, 1.08)); c = K(t, (0, 1), (.14, .8), (.3, -.25), (.4, 0)); tr = math.sin(t * 80) * suave((t - .15) / .2); self.armado(p, k, tr); p.corpo(0, 0, -15 * c); p.peito(0, -10 * c); p.pescoco(0, 0, 0, 26 * c, 8 * c); p.cauda(0, 62 * c); p.braco("_e", 26 * c, 26 * c); p.pe("_e", 3.2 * c, 2.4 * morro(t, .0, .2), 0, -12 * morro(t, 0, .2)); return p.espinhos(-26)
    def dash(self, t):
        """Voa esticado como uma lança, do focinho à cauda, com os braços colados e as pernas para trás, torcendo de leve."""
        f = t / .4; p = Pose(self); p.corpo(-5 + .8 * onda(2 * f), 0, 5 * onda(f), 1.0); p.peito(0, 0, 2 * onda(f, .2)); p.pescoco(-22, -27 + onda(2 * f, .2), 55, 0, 4 * onda(f, .3)); p.boca(13 + 2 * onda(2 * f, .3)); p.cauda(13 + 2 * onda(2 * f, .3), 0, f, 15, 0, .16); self.ar(p, t, 1); p.bracos(-58 + 2 * onda(2 * f), 9, 14, -22, 6); return p.espinhos(34, 2 * f, 5)
    def burst(self, t):
        """O choque: a energia sai do corpo e o joga para trás; ele cai sobre os pés, dobra e se apruma."""
        p = Pose(self); a = K(t, (0, .3), (.09, 1), (.26, .55), (.42, 0), (.7, 0)); v = L(t, (0, 1), (.1, .4), (.3, 0)); d = K(t, (.24, 0), (.36, 1), (.5, .45), (.7, 0)); w = L(t, (.1, 1), (.32, 0))
        p.corpo(17 * a - 13 * v - 6 * d, 0, 0, 5.4 * a * w - 7.6 * d, 3 * a); p.peito(7 * a - 3 * d); p.pescoco(20 * a - 22 * v - 8 * d, 14 * a - 26 * v - 6 * d, -12 * a + 48 * v + 11 * d); p.boca(32 * a + 6 * d); p.cauda(-14 * a + 16 * d, enrola=12 * a); p.bracos(34 * a - 40 * v, 34 * a + 6 * d, 8 * a + 16 * d, 0, -34 * a)
        for l, z in (("_d", -2.5), ("_e", 3.5)): p.pe(l, 1.2 * d + 1.0 * a, 6.4 * w * (1 if l == "_d" else 1.15), (13 * v + z) * w, -46 * w, -22 * w, w)
        self.chao = True; return p.espinhos(-34 * a + 12 * d)
    def skid(self, t):
        """Errou: cai de lado sobre os pés, crava as garras das mãos no chão e derrapa; a cabeça sacode a tontura antes de ele se levantar."""
        k = K(t, (0, .4), (.1, 1), (.5, .92), (.72, .6), (1.0, 0)); v = L(t, (0, 1), (.09, 0)); g = L(t, (.42, 0), (.5, 1), (.58, -1), (.66, .8), (.74, -.4), (.84, 0)); tr = math.sin(t * 66) * L(t, (.05, 1), (.42, 0)); p = Pose(self)
        p.corpo(-17 * k + .6 * tr, 15 * k, -6 * k, -12.4 * k + .2 * tr, 4.2 * k); p.peito(-7 * k, 3 * k); p.pescoco(14 * k - 14 * v, 8 * k - 18 * v, 1 * k + 28 * v, -20 * k + 26 * g, 16 * g); p.boca(16 * k); p.cauda(26 * k, -34 * k + 6 * tr, enrola=5 * k)
        p.braco("_d", 27 * k, 17 * k, -13 * k, 9 * k, -30 * k); p.braco("_e", 17 * k, 24 * k, -9 * k, 7 * k, -30 * k); p.pe("_d", 3.4 * k, 0, -8.4 * k, 12 * v, 22 * k); p.pe("_e", 3.8 * k, 0, 3.4 * k, -12 * k, 4 * k); p.garras("_e", 10 * k); p.espinhos(26 * k); return p
    def pant(self, t):
        """Sem fôlego depois da cadeia: a cabeça pende, a boca aberta, e o corpo inteiro sobe e desce."""
        f = t; o = onda(2 * f); p = Pose(self); p.corpo(-7 + 1.4 * o, 0, 1.0 * onda(f), -5.6 + 1.1 * o, .8); p.peito(-3 + 2.2 * onda(2 * f, .06)); p.pescoco(-17 + 2.6 * onda(2 * f, .1), -15 - 1.4 * onda(2 * f, .14), 14 + 2 * onda(2 * f, .18), 3 * onda(f, .1)); p.boca(13 + 7 * onda(2 * f, .1)); p.cauda(-9 + 2 * o, 0, f, 9); p.bracos(4 + 3 * o, 5, 3 * onda(2 * f, .1), 5, -9); p.pes(1.4, 0, 0, 0, 5); return p.espinhos(38 + 3 * o)

    # ---------------------------------------------------------------- dor e morte
    def flinch(self, t):
        a = K(t, (0, 0), (.08, 1), (.2, .45), (.32, -.18), (.5, 0)); p = Pose(self); p.corpo(5 * a, 0, 4 * a, -1.2 * a, 1.2 * a); p.peito(3 * a, 8 * a); p.pescoco(12 * a, 10 * a, -16 * a, 22 * a, 14 * a); p.boca(24 * max(0, a)); p.cauda(-12 * a, 26 * a); p.bracos(14 * a, 13 * a, 18 * a, 0, -20 * a); return p.espinhos(18 * a)
    def death(self, t):
        """Tropeça para a frente com o próprio peso, o peito bate no chão e quica, o corpo tomba de lado e a cauda cai por último, com os espinhos já murchos."""
        p = Pose(self); a = K(t, (0, 0), (.16, 1), (.4, .2), (.55, 0), (1.7, 0)); c = min(1.0, max(0.0, (t - .12) / .4)) ** 1.6; i = baque(t, .52); g = suave((t - .56) / .5) ** 1.2; j = baque(t, 1.04, .7); f = L(t, (1.0, 0), (1.5, 1))
        p.corpo(9 * a - 15 * c * (1 - g) + 2 * i * (1 - g), 5 * a, 84 * g + 3 * j * g, -18.2 * c * (1 - g) - 20.4 * g + .8 * abs(i) + .5 * abs(j), -3 * c, -4 * g); p.peito(5 * a - 3 * c * (1 - g), 6 * a); p.pescoco(16 * a - 9 * c * (1 - g) - 7 * f, 12 * a - 6 * c * (1 - g) - 5 * f, -8 * a + 22 * c * (1 - g) + 4 * i, 16 * a + 20 * f, 12 * f); p.boca(28 * a + 10 * c + 7 * max(0, i)); p.cauda(-14 * a + 18 * c * (1 - f) + 5 * i, 26 * a - 24 * f)
        p.bracos(24 * a - 38 * c * (1 - g) - 12 * g, 20 * a + 12 * c * (1 - g), 24 * a + 46 * c, 0, -20 * a + 20 * f); p.pe("_d", .5 * g, 0, 6 * c * (1 - g) + 5 * g, -20 * c, 30 * c * (1 - g) + 6 * g, g); p.pe("_e", -6.5 * g, 6 * g, 13 * c * (1 - g) - 4 * g, -46 * c * (1 - g) - 22 * g, 8 * c + 18 * g, g); p.espinhos(-10 * a + 42 * c)
        if t > .3: p.resolve().assenta(g ** 3, "corpo", "torax", "pescoco1", *(("coxa_e", "perna_e", "tarso_e", "pe_e", "dedo1_e", "dedo3_e") if g > .5 else ())); p.limita(.1); p.maos(.1, g)
        return p
    def overload(self, t):
        """A sobrecarga do Ultravenator: cai sobre os joelhos, a energia o arqueia para trás aos trancos, cada vez mais, até ele não caber mais em si (1,5 s)."""
        p = Pose(self); k = L(t, (0, 0), (.32, 1)); u = max(0.0, (t - .3) / 1.2); v = math.sin(t * 70) * (.25 + 1.1 * u); e = u * u; x = max(0.0, onda(1.5 * u * u * 1.6 + .75)) * u
        p.corpo(-5 * k + 17 * e + .7 * v, 0, 2.2 * math.sin(t * 43) * u, -11.5 * k + 2.5 * e + .2 * v, 2 * k); p.peito(-5 * k + 13 * e + 4 * x); p.pescoco(-10 * k + 26 * e, -8 * k + 24 * e + v, 12 * k + 10 * e + 1.2 * v, 7 * math.sin(t * 31) * u, 5 * math.sin(t * 37) * u); p.boca(8 * k + 34 * e + 2 * v); p.cauda(6 * k - 16 * e + 2 * v, 0, t * 2, 16 * u, enrola=16 * e); p.bracos(6 * k + 26 * e, 8 * k + 40 * e + 2 * v, 22 * k - 18 * e, -10 * e, -40 * e)
        p.pes(1.6 * k, 0, 0, 0, 9 * k); return p.espinhos(-32 * k * (.4 + .6 * u) + 3 * v)

    # ---------------------------------------------------------------- os espinhos
    def bristle(self, t): return Pose(self).espinhos(-24, 2 * t, 2.5)
    def flat(self, t): return Pose(self).espinhos(44, t, 1.2)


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
