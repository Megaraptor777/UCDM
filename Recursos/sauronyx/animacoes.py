"""
As animações do Sauronyx e do Rusted (as mesmas). Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do
Blockbench 5: graus, x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado
esquerdo é -x, a frente é -z.

Os pés têm alvos, resolvidos por cinemática inversa: ficam presos no chão enquanto carregam o corpo, e nada entra no chão. `walk` e `run` são tocados pela distância
andada (`passada`, unidades por volta). As SOMADAS são só a diferença para ele parado e se somam ao resto: ele morde e arranha sem parar de andar. Os tempos são os do
SauronyxEntity (20 ticks = 1 s).
"""
import copy, math
import numpy as np
from modelo import MEDIO, Modelo, euler, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("flinch", "bite_near", "bite_far", "bite_up", "claws")
MORDE, ARRANHA, CUSPE, RABADA = .45, (.35, .7), .9, (.5, .75)          # quando a boca fecha, quando cada garra passa, quando o veneno sai e quando a cauda passa
DORSO = tuple(n for n, *_ in MEDIO if n[:5] != "cauda"); LATERAIS = 8          # da nuca para a garupa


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
        for o, x, k in (("pescoco1", a, .34), ("pescoco2", b, .33), ("cabeca", c, .33)): self.soma(o, x, y * k, z * k)
        return self
    def boca(self, a): """0 é fechada; 21 é a da imagem."""; return self.soma("mandibula", -a)
    def lingua(self, a): return self.soma("lingua", a)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1, enrola=0):
        """x+ levanta; y+ leva a ponta para a direita; `enrola` levanta só a ponta; com `fase`, uma onda corre da garupa para a ponta."""
        for i, (k, e) in enumerate(zip((.9, 1.0, 1.05, 1.05, 1.0), (-.3, .1, .4, .5, .4))):
            self.soma(f"rabo{i + 1}", -(x * k / 5 + enrola * e), y * k / 5); fase is None or self.soma(f"rabo{i + 1}", -onda_x * k / 5 * onda(2 * fase, atraso * i), onda_y * k / 5 * onda(fase, atraso * i))
        return self
    def espinhos(self, deita=0, fase=None, onda_=0, corre=None):
        """`deita`: graus para trás (negativo os eriça); com `fase`, uma onda passa por eles; com `corre` (0 a 1), eles se movem um depois do outro, da nuca para a garupa."""
        for i, n in enumerate(DORSO):
            k = 1.0 if corre is None else suave((corre * 1.6 - i / (len(DORSO) - 1)) / .6); self.soma("espinho_" + n, deita * k * (.6 if n[:4] == "nuca" else 1) + (0 if fase is None else onda_ * onda(fase, .06 * i)))
        for i in range(LATERAIS):
            k = 1.0 if corre is None else suave((corre * 1.6 - .4 - .6 * i / 7) / .6)
            for l in LADOS: self.soma(f"lateral{i + 1}{l}", deita * k * .7 + (0 if fase is None else onda_ * .8 * onda(fase, .3 + .06 * i)), 0, sinal(l) * deita * k * .25)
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
        return self.pousa("pescoco1", alvo, (0, 70), ("mandibula", "cabeca")) if self.baixo("mandibula", "cabeca") < alvo else self
    def maos(self, alvo=.1, lado=0.0, via=(42, 112), quanto=None):
        """A mão que entraria no chão sobe: o braço vai à frente e o cotovelo fecha só o que falta; deitado (`lado`), ele se recolhe contra o corpo. Devolve o quanto de cada um; `quanto`: já sabido."""
        r = {}
        for l in LADOS:
            os_ = ["antebraco" + l, "mao" + l, *(f"dedinho{i}{l}" for i in (1, 2, 3))] + (["braco" + l] if lado else []); r[l] = 0.0
            if self.baixo(*os_) >= alvo and quanto is None: continue
            A, B = self.setdefault("braco" + l, [0.0] * 6)[:], self.setdefault("antebraco" + l, [0.0] * 6)[:]; a, b = 0.0, 1.0; f = 1 - lado
            def poe(m): self["braco" + l] = [A[0] + via[0] * m * f, A[1], A[2] - 100 * sinal(l) * m * lado, *A[3:]]; self["antebraco" + l] = [B[0] + via[1] * m * f + 20 * m * lado, *B[1:]]; r[l] = m
            if quanto: poe(quanto[l]); continue
            for _ in range(14): m = (a + b) / 2; poe(m); a, b = (a, m) if self.baixo(*os_) >= alvo else (m, b)
        return r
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
            os_ = [o + l for o in ("coxa", "canela", "tarso", "pe")]; pe = os_[-1]; A, V = self.mundo("corpo"); w = self.preso[l]; M = np.eye(3) if w < .02 else parte(A, w); alvo = P[pe] + (dx, dy, dz); alvo = alvo * (1 - w) + (V + A @ (alvo - P["corpo"])) * w; Y = rot(0, -vi, 0); junta = M @ Y @ np.array((1.0, 0, 0))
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
        self.AW, self.DW, self.AR, self.DR = 12.5, .64, 19.0, .42; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.6, "loop"), run=(self.run, 1.0, "loop"), fall=(self.fall, .8, "loop"), land=(self.land, .7, "once"),
                          bite_near=(lambda t: self.bite(t, "perto"), .95, "once"), bite_far=(lambda t: self.bite(t, "longe"), .95, "once"), bite_up=(lambda t: self.bite(t, "alto"), .95, "once"), claws=(self.claws, 1.15, "once"),
                          brace=(self.brace, .9, "hold"), ram=(self.ram, 1.0, "loop"), butt=(self.butt, .7, "once"), spit=(self.spit, 1.6, "once"), tail_r=(lambda t: self.tail(t, 1), 1.25, "once"), tail_l=(lambda t: self.tail(t, -1), 1.25, "once"),
                          roar=(self.roar, 2.4, "once"), flinch=(self.flinch, .55, "once"), death=(self.death, 2.7, "hold"))
    def pose(self, n, t):
        self.chao = True; p = self.LISTA[n][0](t).resolve()
        if n in ("land", "brace", "ram", "butt", "spit", "roar", "tail_r", "tail_l"): p.maos()
        if n not in SOMADAS: return p
        q = Pose(self).resolve(); r = Somada(self)
        for o in {*p, *q}: d = [a - b for a, b in zip(p.get(o, [0.0] * 6), q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado."""
        if n not in SOMADAS: return self.pose(n, t)
        base = self.pose("idle", 0); s = Somada(self); d = self.pose(n, t); [s.soma(o, *v) for k in (base, d) for o, v in k.items()]; return s

    # ---------------------------------------------------------------- parado, andando e correndo
    def idle(self, t):
        """Respira fundo, olha para um lado, fareja o chão à frente com dois trancos, olha para o outro; os dedos se abrem e se fecham e a cauda ondula devagar."""
        p = Pose(self); f = t / 8; o = onda(3 * f); olha = L(t, (.9, 0), (1.5, 1), (2.6, 1), (3.2, 0)) - L(t, (5.9, 0), (6.5, 1), (7.3, 1), (7.95, 0)); fa = L(t, (3.2, 0), (3.9, 1), (5.1, 1), (5.8, 0)); ch = math.sin((t - 3.9) * 15) * morro(t, 3.9, 5.1)
        p.corpo(.5 * o - 3 * fa, 0, .7 * onda(f), -.4 + .3 * o - 1.0 * fa, 0, .5 * onda(f)); p.peito(1.0 * onda(3 * f, .06) - 4 * fa, 3 * olha); p.pescoco(1.3 * onda(3 * f, .1) - 19 * fa, -1.2 * onda(3 * f, .15) - 13 * fa + 1.6 * ch, .5 * onda(3 * f, .2) + 15 * fa - 2.6 * ch, 36 * olha, 9 * olha); p.boca(1.4 + 1.4 * onda(3 * f, .12) + 2.5 * abs(ch)); p.cauda(1.4 * onda(3 * f, .2) + 5 * fa, -9 * olha, 2 * f, 22, 0)
        for l, d in (("_d", 0), ("_e", .13)): h = morro(t - 2.4 * d, 1.6, 2.7); p.braco(l, 1.8 * onda(3 * f, .1 + d) + 4 * h, 0, 3 * onda(3 * f, .2 + d) + 9 * h, 2 * onda(3 * f, .3 + d), 7 * onda(3 * f, .35 + d) - 24 * h)
        return p.espinhos(0, 3 * f, 1.6)
    def passo(self, p, l, f, A, dur, alto, giro, dz=0.0, dx=0.0):
        """Um pé na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo e sai pelos dedos; no ar volta dobrado por cima e se estica para pisar."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = max(0, u - .62) / .38; p.pe(l, dx, 0, z + dz, giro * .6 * s * s, -.85 * z + 3 * (1 - u) - 7 * s); p.garras(l, -giro * .6 * s * s * .85); return
        u = (f - dur) / (1 - dur); v = 2 * (1 - dur) / dur * .6; k = (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) - (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); s = math.sin(math.pi * u); p.pe(l, dx, alto * math.sin(math.pi * u ** .85) ** 1.1, A * k + dz, giro * (.6 * (1 - u) ** 2 + .9 * s) * (1 - u ** 5), -.85 * A * k - 7 * (1 - u) + 3 * u + 24 * s); p.garras(l, -giro * .51 * (1 - u) ** 2 - 14 * s)
    def walk(self, t):
        """Anda pesado: o corpo sobe sobre a perna que o carrega e desce a cada pisada, a cauda varre ao contrário e a cabeça fica firme no ar."""
        t = t / 1.6; p = Pose(self); a, b = onda(t, .05), onda(2 * t, .10)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AW, self.DW, 6.6, -44, -.5, -1.2)
        k = sum(baque(((t + d) % 1) * 1.6, 0, 1) for d in (0, .5)); p.corpo(-1 + .8 * b, 3.4 * onda(t, .28), 2.6 * a, -1.7 + .9 * onda(2 * t, .16) - .45 * k, 0, 1.5 * a); p.peito(.8 * onda(2 * t, .2), -4.4 * onda(t, .28), -1.6 * a); p.pescoco(-2 + 2.6 * onda(2 * t, .3), -1 - 3.2 * onda(2 * t, .33) - .8 * k, 3 + 1.4 * onda(2 * t, .4), 1.4 * onda(t, .78), -1.0 * a); p.boca(1.5 + 1.2 * b); p.cauda(2 + 2 * onda(2 * t, .35), 0, t - .1, 30, 5)
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, 6 * s, 0, 6 + 4 * onda(t, d + .22), 4 * onda(t, d + .3), 6)
        return p.espinhos(0, 2 * t, 2.0)
    def run(self, t):
        """Corre com o corpo na horizontal, da ponta do focinho à da cauda, os braços recolhidos; cada pisada sacode o corpo inteiro."""
        p = Pose(self); a = onda(t, .02); q = onda(2 * t, .24)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AR, self.DR, 12.0, -70, -.5, -1.8)
        k = sum(baque((t + d) % 1, 0, 1) for d in (0, .5)); p.corpo(-7 + 1.8 * onda(2 * t, .12), 4.4 * onda(t, .24), 2.8 * a, -2.6 + 1.9 * q - .5 * k, 0, 1.3 * a); p.peito(1.6 * onda(2 * t, .2), -6 * onda(t, .24), -2.0 * a); p.pescoco(-7 - 2.6 * onda(2 * t, .28), -6 + 2.8 * onda(2 * t, .32) - .8 * k, 17 + 1.5 * onda(2 * t, .36), 3 * onda(t, .74)); p.boca(8 + 3 * onda(2 * t, .3)); p.cauda(6 + 5 * onda(2 * t, .36), 0, t - .08, 24, 8)
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, -14 + 8 * s, 2, 34 + 7 * onda(t, d + .2), -8 + 6 * onda(t, d + .3), 18)
        return p.espinhos(9, 2 * t, 3.0)
    def fall(self, t):
        """Caindo: as pernas presas ao corpo procurando o chão, os braços abertos e a cauda no alto."""
        f = t / .8; p = Pose(self); self.chao = False; p.corpo(4 + 1.4 * onda(f), 0, 1.6 * onda(f, .2)); p.pescoco(-6, -5 + 1.5 * onda(f, .2), 7); p.boca(12); p.cauda(24 + 3 * onda(f, .3), 0, f, 14, 6)
        for l, d in (("_d", 0), ("_e", .3)): p.braco(l, 12 + 5 * onda(f, d), 18 + 4 * onda(f, .1 + d), -8, -8, -20); s = onda(f, d); p.pe(l, .5, 6.5 + 1.4 * s, -3 + 3 * s, -20, 8, 1); p.garras(l, -10)
        return p.espinhos(-8, f, 4)
    def land(self, t):
        """Pousa com todo o peso: as pernas dobram, a cabeça mergulha e a cauda bate."""
        k = K(t, (0, .25), (.12, 1), (.28, .75), (.52, -.1), (.7, 0)); p = Pose(self); p.corpo(-7 * k, 0, 0, -8.0 * k, 1.0 * k); p.peito(-4 * k); p.pescoco(-12 * k, -8 * k, 14 * k); p.boca(14 * max(0, k)); p.cauda(18 * k, enrola=-5 * k); p.bracos(8 * k, 9 * k, 16 * k, 0, -16 * k); p.pes(1.0 * k, 0, 0, 0, 6 * k); return p.espinhos(16 * k)

    # ---------------------------------------------------------------- os golpes de cabeça e de braço
    def bite(self, t, onde):
        """Recua o pescoço em S abrindo a boca, dispara e fecha a mandíbula no fim do bote (0,45 s); sacode o que pegou. `onde`: ao pé dele, longe à frente ou no alto."""
        a = K(t, (0, 0), (.24, 1), (.32, .92), (.45, 0), (.95, 0)); b = K(t, (.28, 0), (.40, .85), (.46, 1), (.58, .94), (.95, 0)); m = K(t, (0, 0), (.22, .75), (.37, 1), (.45, -.02), (.62, 0), (.95, 0)); c = math.sin((t - .47) * 25) * morro(t, .47, .8); p = Pose(self)
        A = dict(perto=(7, 20, 12, -16), longe=(8, 24, 18, -26), alto=(-6, -8, 6, 10))[onde]; B = dict(perto=(-22, -45, -29, 7), longe=(-23, -34, 6, 17), alto=(14, 20, 24, 6))[onde]
        p.peito(A[0] * a + B[0] * b, 3 * c); p.pescoco(A[1] * a + B[1] * b, A[2] * a + B[2] * b, A[3] * a + B[3] * b, 15 * c, 12 * c); p.boca(34 * max(0, m)); p.lingua(3 * m); p.cauda((-6 * a + 16 * b) * (1 if onde != "alto" else -.8), -9 * c); p.bracos(-7 * a + (14 if onde == "alto" else 26 if onde == "perto" else 20) * b, 3 * a + 7 * b, 10 * a - 4 * b, 0, 10 * a - 22 * b); return p.espinhos(-9 * a - 6 * b)
    def claws(self, t):
        """Duas garras em quem está colado no peito: arma um braço aberto, passa de fora para dentro e para baixo (0,35 s), e o outro vem atrás (0,7 s)."""
        p = Pose(self); m = K(t, (0, 0), (.2, 1), (.75, 1), (1.15, 0)); p.peito(-9 * m); p.pescoco(9 * m, 6 * m, -20 * m); p.boca(13 * m)
        for l, o, s, d in (("_d", "_e", 1, 0.0), ("_e", "_d", -1, .35)):
            u = t - d; a = K(u, (0 if not d else -.18, 0), (.19, 1), (.26, .86), (.38, 0), (.8, 0)); b = K(u, (.22, 0), (.35, .9), (.42, 1), (.5, .8), (.8, 0))
            p.peito(0, s * (-15 * a + 15 * b), s * (4 * a - 5 * b)); p.pescoco(0, 0, 0, s * (13 * a - 12 * b), s * (-5 * a + 6 * b)); p.cauda(0, s * (-12 * a + 13 * b)); p.braco(l, 38 * a + 40 * b, 50 * a - 12 * b, 22 * a - 20 * b, -26 * a + 16 * b, -34 * a + 22 * b, -8 * a + 34 * b)
        return p.espinhos(-7 * m)

    # ---------------------------------------------------------------- a cabeçada
    def armado(self, p, k, tr=0.0):
        """Cabeça baixa e apontada, o corpo inclinado sobre as pernas dobradas, a cauda erguida."""
        p.corpo(-9 * k + .3 * tr, 0, 0, -4.6 * k + .1 * tr, .8 * k); p.peito(-7 * k); p.pescoco(-20 * k, -14 * k, 2 * k + .5 * tr); p.boca(1.0 * k); p.cauda(24 * k + .6 * tr, 0, enrola=4 * k); p.bracos(-16 * k, 5 * k, 30 * k, -8 * k, 16 * k); return p
    def brace(self, t):
        """O aviso: abaixa a cabeça devagar e cava o chão duas vezes com o pé, bufando, com os espinhos se eriçando da nuca para a garupa (0,9 s)."""
        p = Pose(self); k = K(t, (0, 0), (.3, 1.03), (.42, 1), (.9, 1.06)); tr = math.sin(t * 60) * suave((t - .3) / .3); self.armado(p, k, tr)
        for a in (.24, .56): c = morro(t, a, a + .3); p.pe("_d", 0, 5.0 * c, -3 * c + 7.0 * suave((t - a - .1) / .18) * (1 - suave((t - a - .27) / .1)), -26 * c, 0); p.garras("_d", 12 * c)
        p.boca(5 * (morro(t, .26, .5) + morro(t, .58, .84))); return p.espinhos(-22, corre=min(1, t / .8))
    def ram(self, t):
        """Investe: a corrida, com a testa na frente."""
        p = Pose(self); a = onda(t, .02); q = onda(2 * t, .24); self.armado(p, 1.0); p.corpo(1.5 + 1.8 * onda(2 * t, .12), 3.0 * onda(t, .24), 2.6 * a, 1.4 + 1.8 * q, 0, 1.2 * a); p.peito(1.2 * onda(2 * t, .2), -4 * onda(t, .24), -2 * a); p.pescoco(-2 * onda(2 * t, .28), 2 * onda(2 * t, .32), 1.2 * onda(2 * t, .36)); p.cauda(4 * onda(2 * t, .36), 0, t - .08, 18, 6)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AR, self.DR, 11.0, -70, -.5, -1.8)
        return p.espinhos(16, 2 * t, 3.0)
    def butt(self, t):
        """O choque: a testa bate e varre para cima; ele se apruma sacudindo a cabeça."""
        a = K(t, (0, 1), (.08, .85), (.22, 0), (.7, 0)); b = K(t, (0, 0), (.1, .75), (.17, 1), (.32, .55), (.7, 0)); c = math.sin((t - .26) * 24) * morro(t, .26, .64); p = Pose(self); self.armado(p, a); p.corpo(5 * b, 0, 0, -.8 * b, -2.0 * b); p.peito(6 * b, 2 * c); p.pescoco(17 * b, 13 * b, 7 * b, 14 * c, 14 * c); p.boca(10 * b); p.cauda(-12 * b, -8 * c); p.bracos(14 * b, 12 * b, 8 * b, 0, -20 * b); return p.espinhos(-22 * a - 12 * b)

    # ---------------------------------------------------------------- a cusparada, a rabada e o rugido
    def spit(self, t):
        """O papo se enche com a cabeça recolhida e a boca fechada; ela vai à frente de uma vez, a boca se abre e o veneno sai aos 0,9 s."""
        a = K(t, (0, 0), (.45, .85), (.74, 1), (.86, .35), (.94, 0), (1.6, 0)); b = K(t, (.74, 0), (.9, 1), (.98, 1.05), (1.16, .8), (1.6, 0)); m = K(t, (.76, 0), (.88, 1), (1.05, .95), (1.3, .3), (1.6, 0)); g = math.sin(t * 26) * morro(t, .15, .8); p = Pose(self)
        p.corpo(3 * a - 5 * b, 0, 0, -1.6 * a - 2.4 * b, 1.6 * a - 1.4 * b); p.peito(5 * a - 6 * b); p.pescoco(22 * a - 18 * b + .8 * g, 9 * a - 8 * b, -30 * a + 20 * b + 1.2 * g); p.boca(30 * max(0, m)); p.lingua(-4 * m); p.cauda(-5 * a + 13 * b, enrola=4 * b); p.bracos(-10 * a + 16 * b, 5 * a + 9 * b, 14 * a, 0, 12 * a - 26 * b); return p.espinhos(-20 * suave(t / .7) * (1 - suave((t - 1.1) / .45)) + .8 * g)
    def tail(self, t, s):
        """Olha para trás por cima do ombro, torce o corpo e a cauda desce e varre rente ao chão, de um lado ao outro (0,5 a 0,75 s). `s`: 1 varre da esquerda para a direita dele."""
        a = K(t, (0, 0), (.34, 1), (.46, .9), (.6, 0), (1.25, 0)); b = K(t, (.44, 0), (.6, .55), (.76, 1), (.9, .85), (1.25, 0)); d = K(t, (.1, 0), (.42, 1), (.78, 1), (1.2, 0)); p = Pose(self)
        p.corpo(5 * d, s * (15 * a - 15 * b), s * (-3 * a + 4 * b), -2.2 * d, 0); p.peito(-2 * d, s * (10 * a - 6 * b)); p.pescoco(3 * d, 2 * d, -5 * d, s * (52 * a - 24 * b), s * 8 * (a - b)); p.boca(12 * d)
        for i, (x, y, k) in enumerate(((.26, .22, .0), (.26, .22, .03), (.2, .21, .06), (.0, .18, .09), (-.12, .17, .12))): u = t - k; A = K(u, (0, 0), (.34, 1), (.46, .92), (.6, .1), (.66, 0), (1.13, 0)); B = K(u, (.44, 0), (.6, .62), (.76, 1), (.9, .8), (1.13, 0)); p.soma(f"rabo{i + 1}", 40 * x * d, s * 84 * y * (-A + B))
        p.bracos(6 * d, 8 * d, 14 * d, 0, -14 * d); return p.espinhos(-12 * d)
    def roar(self, t):
        """O rugido de caça: finca os pés, enche o peito e solta tudo com a cabeça à frente e a boca escancarada; os espinhos se erguem um a um, da nuca para a garupa."""
        p = Pose(self); a = L(t, (.05, 0), (.5, 1), (.72, 0)); b = K(t, (.5, 0), (.78, 1.05), (1.0, 1), (1.8, 1), (2.4, 0)); v = math.sin(t * 46) * L(t, (.6, 0), (.78, 1), (1.7, 1), (2.0, 0)); y = K(t, (.6, 0), (1.0, 1), (1.5, -1), (2.0, 0)); q = L(t, (0, 0), (.3, 1), (2.0, 1), (2.35, 0))
        p.corpo(4 * a - 4 * b + .25 * v, 0, 0, -1.6 * a - 3.0 * b, 1.6 * a - .8 * b); p.peito(5 * a - 4 * b); p.pescoco(14 * a - 4 * b, 8 * a - 2 * b, -28 * a + 14 * b + .8 * v, 16 * y, 4 * y); p.boca(3 * a + 33 * b + 1.2 * v); p.lingua(4 * b + v); p.cauda(-4 * a + 11 * b + v, 10 * y, enrola=6 * b); p.bracos(-8 * a + 14 * b, 5 * a + 17 * b, 12 * a + 5 * b, -6 * b, 14 * a - 30 * b)
        for l, d in (("_d", 0), ("_e", .2)): p.pe(l, 1.8 * L(t, (d, 0), (.3 + d, 1), (2.0, 1), (2.3, 0)), 3.6 * (morro(t, d, .3 + d) + morro(t, 2.0, 2.3)), sinal(l) * -1.8 * q, -14 * morro(t, d, .3 + d))
        c = min(1, max(0, (t - .5) / .8)); return p.espinhos(-20 * (1 - suave((t - 1.8) / .5)) + 1.5 * v, corre=c)

    # ---------------------------------------------------------------- dor e morte
    def flinch(self, t):
        a = K(t, (0, 0), (.09, 1), (.22, .45), (.36, -.15), (.55, 0)); p = Pose(self); p.peito(5 * a, 6 * a, 3 * a); p.pescoco(9 * a, 7 * a, -15 * a, 18 * a, 11 * a); p.boca(20 * max(0, a)); p.cauda(-9 * a, 20 * a); p.bracos(10 * a, 9 * a, 14 * a, 0, -18 * a); return p.espinhos(16 * a)
    def death(self, t):
        """Cambaleia, solta um último rugido fraco, os joelhos cedem, o peito bate no chão e o corpo tomba de lado; a cabeça e a cauda caem por último e os espinhos murcham."""
        p = Pose(self); a = K(t, (0, 0), (.2, 1), (.55, .5), (.9, 0), (2.7, 0)); w = math.sin(t * 7) * L(t, (.1, 0), (.35, 1), (.75, 1), (1.0, 0)); c = min(1.0, max(0.0, (t - .55) / .6)) ** 1.7; i = baque(t, 1.15); g = suave((t - 1.2) / .62) ** 1.25; j = baque(t, 1.8, .7); f = L(t, (1.75, 0), (2.35, 1))
        p.corpo(5 * a - 10 * c * (1 - g) + 1.6 * i * (1 - g), 3 * w, 3 * w * (1 - g) + 84 * g + 2.4 * j * g, -19 * c * (1 - g) - 16 * g + .7 * abs(i) + .5 * abs(j), -2 * c, 1.2 * w - 4 * g); p.peito(4 * a - 3 * c * (1 - g), 4 * w); p.pescoco(14 * a - 8 * c * (1 - g) - 7 * f, 10 * a - 6 * c * (1 - g) - 5 * f, 8 * a + 14 * c * (1 - g) + 3 * i, 8 * w + 16 * f, 7 * w + 8 * f); p.boca(26 * a + 9 * c + 5 * max(0, i)); p.cauda(-8 * a + 14 * c * (1 - f) + 4 * i, 14 * w - 18 * f)
        p.bracos(14 * a + 34 * c * (1 - g) - 8 * g, 12 * a + 8 * c * (1 - g), 18 * a + 34 * c + 62 * c * (1 - g), 0, -18 * a + 16 * f); p.pe("_d", 1.0 * g, 0, 4 * c * (1 - g) + 4 * g, -16 * c, 22 * c * (1 - g) + 5 * g, g); p.pe("_e", -5 * g, 5 * g, -3 * c * (1 - g) - 5 * g, -14 * g, 10 * c + 14 * g, g); p.espinhos(-12 * a + 46 * c)
        if t > .6:
            for _ in range(2): p.resolve().assenta(g ** 3, "quadril", "torax", "pescoco1", *(("coxa_e", "canela_e", "tarso_e", "pe_e", "dedo1_e", "dedo3_e") if g > .1 else ("canela_e", "canela_d")))
            p.limita(.1)
            if 1.15 < t < 1.8:   # as pernas passam direto de agachadas para deitadas, e o corpo sobe o que elas precisarem
                if not hasattr(self, "pernas"): self.pernas = self.death(1.15), self.death(1.8)
                w = suave((t - 1.15) / .65)
                for o in [o + l for l in LADOS for o in ("coxa", "canela", "tarso", "pe", "dedo1", "dedo2", "dedo3", "esporao")]:
                    A, B = (rot(*q.get(o, [0.0] * 6)[:3]) for q in self.pernas); p.setdefault(o, [0.0] * 6)[:3] = euler(parte(B @ A.T, w) @ A)
                p.assenta(0, *(o + l for l in LADOS for o in ("coxa", "canela", "tarso", "pe", "dedo1", "dedo3")))
            if t >= 2.7: self.braços = p.maos(.1, 1.0)
            elif g > 0:          # caindo de lado, os braços vão se recolhendo até onde vão ficar
                if not hasattr(self, "braços"): self.death(2.7)
                p.maos(.1, 1.0, quanto={l: v * suave(g * 1.1) for l, v in self.braços.items()})
        return p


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
