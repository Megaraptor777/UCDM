"""
As animações do Arvoris. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus, x+ levanta
o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x, a frente é -z.

Os pés têm alvos, resolvidos por cinemática inversa: ficam presos no chão enquanto carregam o corpo, e nada entra no chão. `walk`, `run` e `flee` são tocados pela
distância andada (`passada`, unidades por volta). As SOMADAS são só a diferença para ele parado e se somam ao resto: ele morde sem parar de andar. Os tempos são os do
ArvorisEntity (20 ticks = 1 s). As folhas têm vida própria: balançam atrasadas, se eriçam quando ele se esconde ou ataca e murcham quando ele tem medo.
"""
import copy, math
import numpy as np
from modelo import Modelo, euler, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("flinch", "bite_near", "bite_far", "bite_up", "eat", "shake")
MORDE, CHUTA = .3, .45          # quando a boca fecha e quando a garra-foice desce
DORSO = ("folha_dorso1", "folha_dorso2", "folha_dorso3", "folha_dorso4", "folha_rabo"); PARES = (1, 3, 4); DEDOS = (1, 2, 3)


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
    def boca(self, a): """0 é fechada; 7,5 é a da imagem."""; return self.soma("mandibula", -a).soma("bochecha", -.45 * max(0, a - 5))
    def lingua(self, a): return self.soma("lingua", a)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1, enrola=0):
        """x+ levanta; y+ leva a ponta para a direita; `enrola` levanta só a ponta; com `fase`, uma onda corre da garupa para a ponta."""
        for i, (k, e) in enumerate(zip((1.0, 1.25, 1.35, 1.4), (-.3, .2, .6, .8))):
            self.soma(f"rabo{i + 1}", -(x * k / 5 + enrola * e), y * k / 5); fase is None or self.soma(f"rabo{i + 1}", -onda_x * k / 5 * onda(2 * fase, atraso * i), onda_y * k / 5 * onda(fase, atraso * i))
        return self
    def folhas(self, eriça=0, murcha=0, fase=None, onda_=0, corre=None):
        """`eriça` (0 a 1) abre a juba e levanta as folhas do dorso; `murcha` as deita; com `fase`, o vento passa por elas da cabeça para a cauda; com `corre` (0 a 1), elas se eriçam uma depois da outra."""
        o = (lambda d: 0.0) if fase is None else (lambda d: onda_ * onda(fase, d)); e = lambda i: eriça * (1.0 if corre is None else suave((corre * 1.6 - i / 6) / .6))
        self.soma("folha_crista", -5 * e(0) + 4 * murcha + .5 * o(0), 0, 1.3 * o(.05)); self.soma("folha_barba", 3 * e(0), 0, 1.3 * o(.1)); self.soma("folha_nuca1", -6 * e(1) + 10 * murcha, 0, 1.2 * o(.14)); self.soma("folha_nuca2", -6 * e(2) + 10 * murcha, 0, 1.2 * o(.2))
        for l in LADOS:
            s = sinal(l); self.soma("folha_juba" + l, -7 * e(0) + 16 * murcha, s * (30 * e(0) - 12 * murcha + 1.6 * o(.08 + .04 * s)), 0); self.soma("folha_braco" + l, 1.2 * o(.25), s * 12 * e(2), 0); self.soma("folha_antebraco" + l, 1.4 * o(.3), 0, -s * 8 * e(2))
        for i, n in enumerate(DORSO):
            if i not in PARES: self.soma(n, -8 * e(i + 1) + 16 * murcha, 0, 1.3 * o(.24 + .08 * i)); continue
            for l in LADOS: s = sinal(l); self.soma(n + l, -6 * e(i + 1) + 10 * murcha, 0, -s * (14 * e(i + 1) + 34 * murcha) + 1.3 * o(.24 + .08 * i))
        return self.soma("folha_leque", 1.6 * o(.65) + 10 * murcha, 1.2 * o(.7), 0)
    def dobra(self, k):
        """As folhas do antebraço, dobradas para o lado quando o braço fica rente ao chão."""
        [self.soma("folha_antebraco" + l, 0, 0, sinal(l) * 70 * k) for l in LADOS]; return self
    # os braços: `x` leva para a frente (+) o braço inteiro, `cot` fecha o cotovelo, `abre` afasta do corpo, `dedos` + fecha a mão
    def braco(self, l, x=0, abre=0, cot=0, mao=0, dedos=0, torce=0):
        s = sinal(l); self.soma("braco" + l, x, torce * s, abre * s); self.soma("antebraco" + l, cot); self.soma("mao" + l, mao)
        for i in DEDOS: self.soma(f"dedinho{i}{l}", -dedos, 0, dedos * s * (.08, 0, -.08)[i - 1])
        return self
    def bracos(self, *a, **k): [self.braco(l, *a, **k) for l in LADOS]; return self
    # os pés
    def pe(self, l, dx=0, dy=0, dz=0, giro=0, tarso=0, preso=0.0, vira=0):
        """Desvio do pé a partir do lugar parado (dx+ = para fora); `giro`: x- aponta os dedos para o chão; `tarso`: x+ deita o trecho acima para trás; `vira`: os dedos para fora; `preso`: quanto acompanha o corpo."""
        self.alvo[l] += (dx * sinal(l), dy, dz, giro, tarso, vira * sinal(l)); self.preso[l] = max(self.preso[l], preso); return self
    def pes(self, *a, **k): [self.pe(l, *a, **k) for l in LADOS]; return self
    def garras(self, l, a): [self.soma(f"dedo{i}{l}", a) for i in (1, 2)]; return self

    cheio = 0.0          # quanto as folhas incham quando ele vira moita (o jogo faz o mesmo; não vai para o arquivo)
    def tamanho(self, o): return np.ones(3) * (1 + .7 * self.cheio * o.startswith("folha_") * (o[6:11] not in ("leque", "anteb")))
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
            os_ = ["antebraco" + l, "mao" + l, *(f"dedinho{i}{l}" for i in DEDOS)] + (["braco" + l] if lado else []); r[l] = 0.0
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
                R3 = M @ Y @ rot(h, 0, 0); R2 = self.membro(*os_[:3], alvo + R3 @ (P[os_[2]] - P[pe]), junta, n0); self.setdefault(os_[2], [0.0] * 6)[:3] = euler(R2.T @ R3); self.setdefault(pe, [0.0] * 6)[:3] = euler(R3.T @ M @ Y @ rot(g, 0, 0)); y = self.baixo(pe, *(f"dedo{i}{l}" for i in (1, 2)))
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
        self.AW, self.DW, self.AR, self.DR = 8.4, .6, 13.5, .36; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, flee=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, .6, "loop"), flee=(self.flee, .6, "loop"), bush=(self.bush, .9, "hold"), hidden=(self.hidden, 4.0, "loop"), sit=(self.sit, 5.0, "loop"),
                          coil=(self.coil, .4, "hold"), leap=(self.leap, .5, "loop"), land=(self.land, .7, "once"), kick=(self.kick, 1.0, "once"), crouch=(self.crouch, .6, "hold"), dash=(self.dash, .4, "loop"), brake=(self.brake, .6, "once"),
                          bite_near=(lambda t: self.bite(t, "perto"), .75, "once"), bite_far=(lambda t: self.bite(t, "longe"), .75, "once"), bite_up=(lambda t: self.bite(t, "alto"), .75, "once"), eat=(self.eat, 1.2, "once"), shake=(self.shake, 1.2, "once"),
                          flinch=(self.flinch, .45, "once"), death=(self.death, 2.4, "hold"))
    def pose(self, n, t):
        self.chao = True; p = self.LISTA[n][0](t).resolve()
        if n in ("land", "crouch", "dash", "brake", "coil", "bush", "hidden", "sit", "run", "flee"): p.maos(via=(30, 62))
        if self.chao and (n != "death" or t < .5) and p.baixo("rabo3", "rabo4") < .1: p.pousa("rabo2", .1, (-60, 5), ("rabo3", "rabo4"))          # a cauda encosta no chão e se dobra; não entra nele
        if n not in SOMADAS: return p
        q = Pose(self).resolve(); r = Somada(self)
        for o in {*p, *q}: d = [a - b for a, b in zip(p.get(o, [0.0] * 6), q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def mostra(self, n, t):
        """Para as folhas de conferência: as somadas aparecem sobre ele parado."""
        if n not in SOMADAS: return self.pose(n, t)
        base = self.pose("idle", 0); s = Somada(self); d = self.pose(n, t); [s.soma(o, *v) for k in (base, d) for o, v in k.items()]; return s

    # ---------------------------------------------------------------- parado, andando, correndo e fugindo
    def idle(self, t):
        """Parado como um pássaro: respira, vira a cabeça em gestos secos para um lado e para o outro, inclina-a, estica o pescoço e fareja; bate a garra-foice no chão e o vento passa pelas folhas."""
        p = Pose(self); f = t / 8; r = onda(3 * f); y = L(t, (.8, 0), (1.05, 1), (2.2, 1), (2.45, .35), (3.2, .35), (3.45, 0), (5.9, 0), (6.15, -1), (7.3, -1), (7.6, 0)); tomba = L(t, (1.5, 0), (1.7, 1), (2.2, 1), (2.45, 0)) - L(t, (6.5, 0), (6.7, 1), (7.3, 1), (7.55, 0)); fa = L(t, (3.7, 0), (4.2, 1), (5.2, 1), (5.7, 0)); ch = math.sin((t - 4.2) * 20) * morro(t, 4.2, 5.2)
        p.corpo(.5 * r - 3 * fa, 0, .6 * onda(f), -.3 + .22 * r, 0, .4 * onda(f)); p.peito(1.0 * onda(3 * f, .05), 5 * y); p.pescoco(1.3 * onda(3 * f, .1) - 14 * fa, -1.3 * onda(3 * f, .14) - 4 * fa + 1.2 * ch, 16 * fa - 2.4 * ch + .5 * onda(3 * f, .2), 46 * y, 16 * tomba); p.boca(.35 + .35 * onda(3 * f, .12) + 1.5 * abs(ch)); p.cauda(2 + 1.4 * onda(3 * f, .2), -12 * y, 2 * f, 24, 0, enrola=5 + 4 * onda(2 * f, .3))
        for l, d in (("_d", 0), ("_e", .12)):
            h = morro(t - 2 * d, 2.3, 3.5); p.braco(l, 1.6 * onda(3 * f, .1 + d) + 6 * h, 1.0 * r, 2.5 * onda(3 * f, .2 + d) + 14 * h, 3 * onda(3 * f, .3 + d) - 8 * h, 5 * onda(3 * f, .35 + d))
            for i in DEDOS: p.soma(f"dedinho{i}{l}", 20 * morro(t - 2 * d - .1 * i, 2.4, 3.3))
        p.soma("foice_d", 26 * (morro(t, 5.3, 5.55) + morro(t, 5.65, 5.9))); p.soma("foice_e", 26 * (morro(t, .2, .45) + morro(t, .55, .8))); return p.folhas(.06 * abs(y), 0, 2 * f, 2.6)
    def passo(self, p, l, f, A, dur, alto, giro, dz=0.0, dx=0.0):
        """Um pé na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo e sai pelos dedos; no ar volta dobrado por cima e se estica para pisar."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = max(0, u - .62) / .38; p.pe(l, dx, 0, z + dz, giro * .6 * s * s, -.95 * z + 3 * (1 - u) - 7 * s); p.garras(l, -giro * .6 * s * s * .85); return
        u = (f - dur) / (1 - dur); v = 2 * (1 - dur) / dur * .6; k = (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) - (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); s = math.sin(math.pi * u); p.pe(l, dx, alto * math.sin(math.pi * u ** .85) ** 1.1, A * k + dz, giro * (.6 * (1 - u) ** 2 + .9 * s) * (1 - u ** 5), -.95 * A * k - 7 * (1 - u) + 3 * u + 24 * s); p.garras(l, -giro * .51 * (1 - u) ** 2 - 14 * s)
    def walk(self, t):
        """Anda leve, nas pontas dos pés: a cabeça avança a cada passo e espera o corpo, como a de uma ave, e a cauda ondula no compasso contrário."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .1)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AW, self.DW, 5.4, -46, -1.2, -.6)
        p.corpo(-3 + .9 * b, 3.6 * onda(t, .28), 1.8 * a, -.9 + .7 * onda(2 * t, .16), 0, .8 * a); p.peito(.8 * onda(2 * t, .2), -5 * onda(t, .28), -1.2 * a); v = onda(2 * t, .3); p.pescoco(-3 - 6 * v, 1 + 7 * v, 4 - 1.6 * v, 1.6 * onda(t, .78), -.6 * a); p.boca(.4); p.cauda(4 + 2 * onda(2 * t, .35), 0, t - .1, 34, 5, enrola=4)
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, 9 * s, 1, 6 + 7 * onda(t, d + .22), 6 * onda(t, d + .3), 5 + 5 * onda(t, d + .35)); p.soma("foice" + l, 8 * onda(t, d + .3))
        return p.folhas(0, 0, 2 * t, 3.0)
    def galope(self, t, medo=0.0):
        """O que correr e fugir têm em comum: o tronco na horizontal, passadas longas com um instante no ar e a cauda reta de contrapeso."""
        t = t / .6; p = Pose(self); a = onda(t, .02); q = onda(2 * t, .24)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AR, self.DR, 9.6, -74, -2.2, -.6)
        p.corpo(-15 + 2.2 * onda(2 * t, .12), 4.4 * onda(t, .24), 2.4 * a, -1.6 - .8 * medo + 1.6 * q, 0, .7 * a); p.peito(1.6 * onda(2 * t, .2), -6 * onda(t, .24), -1.6 * a); return t, a, p
    def run(self, t):
        """Corre com o pescoço esticado para a frente, a cabeça firme no alvo, os braços recolhidos e as folhas deitadas pelo vento."""
        t, a, p = self.galope(t); v = onda(2 * t, .3); p.pescoco(-22 - 3.5 * v, 6 + 4 * v, 27 - 1.2 * v, 2.4 * onda(t, .74)); p.boca(4 + 1.5 * onda(2 * t, .3)); p.cauda(1 + 5 * onda(2 * t, .36), 0, t - .08, 26, 7, enrola=4)
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, 4 + 10 * s, -4, 26 + 8 * onda(t, d + .2), -14 + 7 * onda(t, d + .3), 8)
        return p.folhas(0, .28, 2 * t, 4.5)
    def flee(self, t):
        """Foge com medo: encolhido, a cauda baixa, as folhas murchas e a cabeça que se vira para ver se o Arkarnis vem atrás."""
        t, a, p = self.galope(t, 1); v = onda(2 * t, .3); p.corpo(2, 0, 0, -1.6); p.pescoco(-34 - 3 * v, 22 + 4 * v, 14 - v, 26 + 5 * onda(t, .74), 9); p.boca(7 + 2 * onda(2 * t, .3)); p.cauda(-24 + 4 * onda(2 * t, .36), 0, t - .08, 30, 5, enrola=-6)
        for l, d in (("_d", .5), ("_e", 0)): s = onda(t, d + .1); p.braco(l, -4 + 8 * s, -8, 34 + 6 * onda(t, d + .2), -18, 16)
        return p.folhas(0, 1.0, 2 * t, 5.0)

    # ---------------------------------------------------------------- escondido e sentado
    def moita(self, p, k):
        """Vira moita: senta sobre as pernas dobradas, recolhe o pescoço contra o dorso, enrola a cauda em volta e abre todas as folhas."""
        p.cheio = max(0, k); p.corpo(-6 * k, 0, 0, -14.9 * k, 1.5 * k); p.peito(-6 * k); p.pescoco(-58 * k, 36 * k, 28 * k); p.soma("rabo1", 10 * k, 16 * k); p.soma("rabo2", 6 * k, 38 * k); p.soma("rabo3", -10 * k, 44 * k); p.soma("rabo4", -10 * k, 44 * k); p.bracos(-16 * k, -4 * k, 40 * k, -20 * k, 16 * k); p.pes(1.4 * k, 0, -2.0 * k, 0, 26 * k); return p.dobra(k)
    def bush(self, t):
        """Agacha num sopro, se ajeita com um rebolado e as folhas se abrem da cabeça para a cauda, com um estalo (0,9 s)."""
        k = K(t, (0, 0), (.32, .92), (.46, 1.05), (.62, 1), (.9, 1)); s = math.sin((t - .36) * 24) * morro(t, .36, .8); p = self.moita(Pose(self), k); p.corpo(0, 2.5 * s, 2.5 * s); p.pescoco(0, 0, 0, -5 * s); p.boca(0); p.folhas(1.35, corre=min(1, t / .75)); q = math.sin(t * 55) * morro(t, .2, .8); [p.soma("folha_juba" + l, 0, sinal(l) * 6 * q) for l in LADOS]; return p
    def hidden(self, t):
        """Parado como uma moita: só um fio de respiração e uma brisa nas folhas."""
        f = t / 4; p = self.moita(Pose(self), 1); o = onda(2 * f); p.corpo(.15 * o, 0, 0, .08 * o); p.pescoco(.2 * o, 0, -.2 * o); return p.folhas(1.35, 0, 2 * f, 1.8)
    def sit(self, t):
        """Sentado como uma ave no ninho: a barriga no chão, as pernas dobradas, as mãos juntas e a cauda em volta; olha em volta sem pressa."""
        f = t / 5; o = onda(2 * f); y = L(t, (.6, 0), (.9, 1), (2.0, 1), (2.3, -.7), (3.4, -.7), (3.7, 0)); p = Pose(self); p.corpo(-1 + .4 * o, 0, 0, -15.6 + .15 * o, 1.0); p.peito(.8 * onda(2 * f, .05)); p.pescoco(6 + 1.2 * onda(2 * f, .1), -8 - 1.0 * onda(2 * f, .14), 2, 34 * y, 8 * y); p.boca(.3 + .3 * o); p.cauda(-10, 88 + 5 * onda(f, .2)); p.bracos(-6, -4, 34, -26, 10); p.pes(1.6, 0, -2.4, 0, 27); return p.dobra(1).folhas(0, .12, f, 2.4)

    # ---------------------------------------------------------------- o salto de emboscada e a garra-foice
    def coil(self, t):
        """O bote armado: o corpo baixa atrás, os braços vão para trás e as folhas se deitam (0,4 s)."""
        k = K(t, (0, 0), (.24, 1.06), (.4, 1)); tr = math.sin(t * 70) * suave((t - .2) / .2); p = Pose(self); p.corpo(5 * k + .25 * tr, 0, 0, -12.5 * k, 3.6 * k); p.peito(-8 * k); p.pescoco(-32 * k, 16 * k, 20 * k + .5 * tr); p.boca(3 * k); p.cauda(-4 * k, 0, enrola=14 * k); p.bracos(-36 * k, 10 * k, 30 * k, -20 * k, 14 * k); p.pes(1.0 * k, 0, 0, 0, 6 * k); return p.folhas(0, .5 * k)
    def ataque(self, p, k):
        """No ar: o corpo se inclina para trás com os dois pés e as quatro garras na frente, e a boca aberta."""
        p.corpo(17 * k); p.peito(4 * k); p.pescoco(-14 * k, 4 * k, 0); p.boca(26 * k); p.cauda(8 * k, enrola=16 * k); p.bracos(52 * k, 26 * k, -18 * k, 46 * k, -26 * k); return p
    def leap(self, t):
        """O salto: os pés com as garras-foice abertas para a frente, os braços abertos e a cauda de leme."""
        f = t / .5; p = self.ataque(Pose(self), 1); self.chao = False; p.corpo(1.4 * onda(f), 0, 1.4 * onda(f, .2)); p.cauda(3 * onda(f, .3), 0, f, 14, 6)
        for l, d in (("_d", 0), ("_e", .4)): s = onda(f, d); p.braco(l, 5 * s, 4 * onda(f, d + .1)); p.pe(l, 1.0, 10.5 + 1.2 * s, -14 + 1.4 * onda(f, d + .2), 26, 10, .6); p.garras(l, 6); p.soma("foice" + l, -34)
        return p.folhas(.4, .2, f, 6)
    def land(self, t):
        """Cai com os pés e as mãos em cima da presa: as garras descem, a cabeça mergulha, e ele se ergue."""
        p = Pose(self); a = K(t, (0, 1), (.09, .35), (.18, 0), (.7, 0)); k = K(t, (0, .1), (.1, 1), (.3, .82), (.52, -.06), (.7, 0)); self.ataque(p, a); p.corpo(-14 * k, 0, 0, -9.5 * k, 1.2 * k); p.peito(-12 * k); p.pescoco(-26 * k, 4 * k, 20 * k); p.boca(14 * max(0, k)); p.cauda(12 * k, enrola=-4 * k); p.bracos(8 * k, -8 * k, -6 * k, -12 * k, 30 * k); p.pes(1.2 * k, 0, -2.5 * a - 1.2 * k, 14 * a, 8 * k); [p.soma("foice" + l, -34 * a + 24 * k) for l in LADOS]; return p.dobra(.6 * max(0, k)).folhas(.4 * a + .5 * k, 0)
    def kick(self, t):
        """O chute da garra-foice: apoia-se na perna esquerda e no contrapeso da cauda, recolhe o joelho direito até o peito, e a foice desce rasgando na frente dele (0,45 s)."""
        p = Pose(self); s = K(t, (0, 0), (.2, 1), (.6, 1), (.9, 0), (1.0, 0)); a = K(t, (.04, 0), (.28, 1), (.36, .95), (.5, 0), (1.0, 0)); b = K(t, (.33, 0), (.45, 1), (.56, .85), (.78, 0), (1.0, 0))
        p.corpo(12 * a + 9 * b, 5 * a - 7 * b, 5 * s, .3 * s - 1.2 * b, 1.2 * a - .4 * b, -3.6 * s); p.peito(3 * a, -4 * a + 5 * b, -4 * s); p.pescoco(4 * a - 9 * b, 3 * a - 4 * b, -8 * a + 4 * b, 0, -2 * s); p.boca(13 * s); p.cauda(-16 * a - 10 * b, -8 * s, enrola=8 * s); p.braco("_d", -16 * a - 24 * b, 22 * s, 16 * a, 0, -12 * s); p.braco("_e", 18 * a + 10 * b, 24 * s, 10 * a - 6 * b, 0, -16 * s)
        p.pe("_e", -.8 * s, 0, 0, 0, 2 * s); p.pe("_d", -1.2 * b, 16.5 * a + 15.0 * b, -5.5 * a - 23.0 * b, 14 * a + 14 * b, 22 * a - 52 * b); p.garras("_d", 16 * b); p.soma("foice_d", 30 * a - 52 * b); return p.folhas(.35 * s)

    # ---------------------------------------------------------------- a investida
    def crouch(self, t):
        """O aviso: abaixa a galhada, raspa o chão com o pé e as folhas se eriçam da cabeça para a cauda (0,6 s)."""
        k = K(t, (0, 0), (.22, 1.04), (.34, 1), (.6, 1.03)); p = Pose(self); p.corpo(-17 * k, 0, 0, -6.8 * k, 2.6 * k); p.peito(-5 * k); p.pescoco(-30 * k, -4 * k, 12 * k); p.cauda(4 * k, 0, enrola=10 * k); p.bracos(-24 * k, 6 * k, 34 * k, -18 * k, 14 * k); u = max(0, min(1, (t - .16) / .3)); p.pe("_d", 0, 2.4 * math.sin(math.pi * min(1, u * 2)) if u < .5 else 0, -5 * suave(u * 2) + 8.5 * suave(u * 2 - 1), -10 * math.sin(math.pi * u)); return p.folhas(.8, corre=min(1, t / .5))
    def dash(self, t):
        """Investe de cabeça baixa, a galhada para a frente e o corpo reto até a ponta da cauda, em passadas enormes."""
        t = t / .4; p = Pose(self); a = onda(t, .02); q = onda(2 * t, .24)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, t + d, self.AR * 1.08, .34, 8.4, -76, -2.0, .2)
        p.corpo(-22 + 1.6 * onda(2 * t, .12), 3.0 * onda(t, .24), 2.0 * a, -3.4 + 1.2 * q, 0, .6 * a); p.peito(1.0 * onda(2 * t, .2), -4 * onda(t, .24), -1.4 * a); p.pescoco(-28, -4 + 1.4 * onda(2 * t, .3), 13); p.boca(2); p.cauda(0 + 3 * onda(2 * t, .36), 0, t - .08, 12, 4, enrola=3)
        for l, d in (("_d", .5), ("_e", 0)): p.braco(l, -22 + 4 * onda(t, d), 0, 38, -20, 14)
        return p.folhas(0, .45, 2 * t, 6.0)
    def brake(self, t):
        """Freia: derrapa com os pés à frente, o corpo para trás e a galhada jogada para o alto."""
        a = K(t, (0, 1), (.1, .3), (.2, 0), (.6, 0)); b = K(t, (0, 0), (.15, 1), (.32, .65), (.6, 0)); p = Pose(self); p.corpo(-20 * a + 11 * b, 0, 0, -2.8 * a - 5.0 * b, 3.2 * b); p.peito(4 * b); p.pescoco(-26 * a + 5 * b, 2 * b, 11 * a + 9 * b); p.boca(8 * b); p.cauda(-6 * b, 0, enrola=-5 * b); p.bracos(-18 * a + 24 * b, 16 * b, 28 * a, 0, -12 * b); p.pe("_d", .6 * b, 0, -4.8 * b, 4 * b, 8 * b); p.pe("_e", .6 * b, 0, -2.4 * b, 0, 4 * b); return p.folhas(.5 * b, .4 * a)

    # ---------------------------------------------------------------- as que se somam
    def bite(self, t, onde):
        """Encolhe o pescoço em S com a boca aberta, dispara e fecha no fim do bote (0,3 s); um puxão de lado e volta. `onde`: ao pé dele, longe à frente ou no alto."""
        a = K(t, (0, 0), (.14, 1), (.2, .92), (.3, 0), (.75, 0)); b = K(t, (.16, 0), (.26, .88), (.31, 1), (.42, .93), (.75, 0)); m = K(t, (0, 0), (.12, .7), (.23, 1), (.3, -.01), (.45, 0), (.75, 0)); c = math.sin((t - .32) * 30) * morro(t, .32, .6); p = Pose(self)
        A = dict(perto=(5, 14, 8, -16), longe=(6, 20, 10, -24), alto=(-6, -12, 4, 10))[onde]; B = dict(perto=(-38, -50, -4, 40), longe=(-24, -48, 2, 34), alto=(8, 8, 14, 16))[onde]
        p.peito(A[0] * a + B[0] * b, 3 * c); p.pescoco(A[1] * a + B[1] * b, A[2] * a + B[2] * b, A[3] * a + B[3] * b, 16 * c, 14 * c); p.boca(36 * max(0, m)); p.lingua(5 * m); p.cauda((-5 * a + 12 * b) * (1 if onde != "alto" else -.8), -10 * c); p.bracos(-10 * a + 14 * b, 4 * a + 6 * b, 12 * a - 4 * b, 0, 10 * a - 18 * b); p.folhas(.45 * a + .2 * b); return p.resolve().limita(.5)
    def eat(self, t):
        """Come da mão: estica o pescoço devagar, belisca três vezes e engole de cabeça erguida."""
        a = L(t, (0, 0), (.25, 1), (.75, 1), (.95, 0)); g = morro(t, .85, 1.2); c = math.sin((t - .25) * 38) * morro(t, .22, .8); p = Pose(self); p.peito(-6 * a); p.pescoco(-26 * a + 6 * g, -4 * a + 5 * g, 12 * a + 14 * g + 2.5 * c, 0, 6 * a); p.boca(7 * a + 7 * abs(c)); p.cauda(4 * a, 10 * c); p.bracos(6 * a, 0, 8 * a); return p.folhas(.15 * a)
    def shake(self, t):
        """Sacode as folhas, da cabeça à cauda, como um cachorro molhado."""
        p = Pose(self); w = lambda d, k=1.0: k * math.sin((t - d) * 34) * morro(t, d, .85 + d); p.peito(-3 * morro(t, 0, 1.0), 0, w(.12, 6)); p.pescoco(-8 * morro(t, 0, 1.0), 0, 3 * morro(t, 0, 1.0), w(.03, 14), w(0, 40)); [p.soma(f"rabo{i}", 0, w(.14 + .06 * i, 7), 0) for i in (1, 2, 3, 4)]; p.bracos(0, 5 * morro(t, .1, .9), 0)
        for l in LADOS: p.soma("folha_juba" + l, 0, sinal(l) * 16 * morro(t, 0, .9) + w(.05, 16)); [p.soma(DORSO[i] + l, 0, 0, w(.12 + .05 * i, 13)) for i in PARES]
        [p.soma(n, 0, 0, w(d, 11)) for n, d in (("folha_crista", .02), ("folha_barba", .04), ("folha_nuca1", .08), ("folha_nuca2", .1), (DORSO[0], .14), (DORSO[2], .22))]; return p.soma("folha_leque", w(.34, 9))
    def flinch(self, t):
        a = K(t, (0, 0), (.07, 1), (.18, .45), (.3, -.14), (.45, 0)); p = Pose(self); p.peito(6 * a, -7 * a, -4 * a); p.pescoco(10 * a, -12 * a, -6 * a, -24 * a, -14 * a); p.boca(20 * max(0, a)); p.cauda(-8 * a, -24 * a); p.bracos(12 * a, 12 * a, 16 * a, 0, -14 * a); return p.folhas(.7 * a)
    def death(self, t):
        """Joga a cabeça para trás, dá um passo em falso, as pernas cedem e ele tomba de lado; o pescoço comprido chega ao chão por último e as folhas murcham de vez (elas caem no jogo)."""
        p = Pose(self); a = K(t, (0, 0), (.16, 1), (.42, .7), (.75, 0), (2.4, 0)); c = min(1.0, max(0.0, (t - .4) / .55)) ** 1.7; i = baque(t, .95); g = suave((t - .92) / .6) ** 1.25; j = baque(t, 1.5, .7); f = L(t, (1.35, 0), (2.0, 1)); w = math.sin(t * 9) * L(t, (.1, 0), (.3, 1), (.6, 1), (.85, 0))
        p.corpo(12 * a - 16 * c + 1.4 * i * (1 - g), 3 * w, 4 * w * (1 - g) + 86 * g + 2.0 * j * g, -14.5 * c * (1 - g) - 15 * g + .5 * abs(i) + .4 * abs(j), -1 * c, 1.0 * w - 3 * g); p.peito(5 * a - 5 * c * (1 - g), 4 * w); p.pescoco(20 * a - 26 * c * (1 - g) - 16 * g, 12 * a + 10 * c * (1 - g) + 4 * f, 6 * a + 18 * c * (1 - g) + 4 * g + 3 * i, 8 * w, 8 * w + 10 * f); p.boca(26 * a + 6 * c + 5 * max(0, i)); p.cauda(-10 * a - 8 * c * (1 - g) + 4 * i, 14 * w - 20 * f, enrola=6 * c * (1 - f))
        p.bracos(22 * a + 18 * c * (1 - g) + 6 * g, 16 * a, 14 * a + 14 * c, 0, -16 * a + 14 * f); p.braco("_d", -8 * g, -44 * g); p.pe("_d", -4.0 * g, 2.0 * morro(t, .1, .4), -3.4 * suave((t - .1) / .3) * (1 - c) + 3 * g, -14 * c, 18 * c * (1 - g) + 5 * g, g); p.pe("_e", -4 * g, 4 * g, -2 * c * (1 - g) - 5 * g, -12 * g, 8 * c + 12 * g, g); p.folhas(.8 * a, 1.25 * c); p.dobra(c)
        if t > .5:
            pernas = ("coxa", "canela", "tarso", "pe", "dedo1", "dedo2")
            for _ in range(2): p.resolve().assenta(g ** 3, "quadril", "torax", "pescoco1", *(("coxa_e", "canela_e", "tarso_e", "pe_e", "dedo1_e") if g > .1 else ("canela_e", "canela_d")))
            p.limita(.1); p.soma("folha_leque", -10 * g, 0, -86 * g)
            if .92 < t < 1.52:          # as pernas passam direto de agachadas para deitadas, e o corpo sobe o que elas precisarem
                if not hasattr(self, "pernas"): self.pernas = self.death(.92), self.death(1.52)
                w = suave((t - .92) / .6)
                for o in [o + l for l in LADOS for o in (*pernas, "foice")]: A, B = (rot(*q.get(o, [0.0] * 6)[:3]) for q in self.pernas); p.setdefault(o, [0.0] * 6)[:3] = euler(parte(B @ A.T, w) @ A)
                p.assenta(0, *(o + l for l in LADOS for o in pernas))
            if t >= 2.4: self.recolhe = p.maos(.1, 1.0)
            elif g <= 0: p.maos(via=(30, 62))
            else:          # caindo de lado, os braços vão se recolhendo até onde vão ficar
                if not hasattr(self, "recolhe"): self.death(2.4)
                p.maos(.1, 1.0, quanto={l: v * suave(g * 1.1) for l, v in self.recolhe.items()}); p.maos(via=(30, 62)) if g < .5 else None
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
