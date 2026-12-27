"""
As animações do Jumpy Lurker. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

As patas têm cada uma o seu alvo, resolvido por cinemática inversa: a coxa também sobe quando o corpo desce, e o pé que carrega o corpo fica preso no chão. `walk`,
`run` (a corrida aos pulos) e `climb` andam pela distância percorrida (`passada`, unidades por volta). As de SOMADAS só mexem no peito, no pescoço, na cabeça, nos braços
e no abdômen: o jogo as soma ao que as patas estiverem fazendo. `leap` tem três partes: até PULA ele se agacha, de PULA a CAI está no ar (o jogo estica essa parte pelo
tempo do voo) e depois amortece. Os tempos são os do JumpyLurkerEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import EIXO, PATA, PERNA, Modelo, euler, na_pata, px, rot, uni
LADOS = ("_e", "_d"); PATAS = [k + l for k in "mt" for l in LADOS]
FECHA, CUSPE = .4, .6          # a boca se fecha; o jato sai
PULA, CAI = .5, 1.5
MORDIDAS = dict(near=((0, 17.0, -33.0), -44), far=((0, 23.0, -46.0), -22), up=((0, 54.0, -35.0), 30))          # onde a boca se fecha e para onde o focinho aponta
SOMADAS = tuple(f"bite_{k}" for k in MORDIDAS) + ("spit", "call", "flinch")
BOCA = px(100, 929); GOELA = px(188, 930)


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
    def __init__(self, b): super().__init__(); self.b = b; self.fechados = set(); self.ergue = {}; self.alvo = {l: [na_pata(l[0], *PATA["pe"]), 0.0] for l in PATAS}          # a junta do pé (do lado direito) e quanto ela está presa ao corpo
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def pescoco(self, x=0, y=0, z=0, cab=0, cab_y=0, cab_z=0, curva=0):
        """x+ ergue; y+ vira para a esquerda dele; `curva` dobra o pescoço em S: a base vai para trás e o meio para a frente."""
        self.soma("pescoco1", x * .5 + curva, y * .5, z * .5); self.soma("pescoco2", x * .5 - curva, y * .5, z * .5); return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Quantos graus a boca abre além da imagem (-3 = fechada)."""; self.soma("mandibula", -a); return self.soma("lingua", max(0, a) * .2)
    def papo(self, a, b=None):
        """O papo se enche: o de baixo e o de cima, de 0 a 1."""
        for o, v, n in (("papo1", a, (0, -.35, -2.5)), ("papo2", a if b is None else b, (0, -.6, -2.6))): self.soma(o, 0, 0, 0, *(np.array(n) * v))
        return self
    def braco(self, l, sobe=0, fora=0, cot=0, cot_fora=0, mao=0, mao_fora=0, dedos=0):
        """`sobe`, `cot` e `mao` erguem cada junta; `dedos` os abre (+) ou fecha (-)."""
        s = -sinal(l); self.soma("braco" + l, sobe, s * fora); self.soma("antebraco" + l, cot, s * cot_fora); self.soma("mao" + l, mao, s * mao_fora)
        for i in range(2): self.soma(f"dedo{i}{l}", dedos * .6, 0, -s * dedos * (.2, -.2)[i]); self.soma(f"dedo{i}p{l}", dedos * .6)
        return self.soma("polegar" + l, 0, 0, s * dedos * .5)
    def abdomen(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1):
        """x+ levanta a ponta; com `fase`, uma onda corre da cintura para a ponta."""
        for i, (o, k) in enumerate(zip(("cintura", "abdomen1", "abdomen2", "abdomen3"), (1.4, .8, .9, .9))): self.soma(o, -x * k / 4, y * k / 4); fase is None or self.soma(o, -onda_x * k / 4 * onda(fase, atraso * (i + 1)), onda_y * k / 4 * onda(fase, atraso * (i + 1)))
        return self
    def pe(self, l, d=(0, 0, 0), preso=None): """`d`: quanto o pé sai do lugar (para a direita dele, para cima, para trás); `preso`: 0 no chão, 1 no corpo."""; a = self.alvo[l]; a[0] = a[0] + np.array(d, float) * (sinal(l), 1, 1); a[1] = a[1] if preso is None else preso; return self
    def abre(self, l, s=0, y=0, w=0, preso=None):
        """O mesmo, no plano da pata: `s` para fora, `w` para trás."""
        g = math.radians(PERNA[l[0]][1]); a = self.alvo[l]; a[0] = a[0] + np.array((s * math.cos(g) - w * math.sin(g), y, s * math.sin(g) + w * math.cos(g))); a[1] = a[1] if preso is None else preso; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def orienta(self, o, x, y=0, z=0, peso=1.0):
        """Vira um osso para um giro do mundo (inclina, depois vira e tomba), seja qual for o do pai."""
        A = self.mundo(self.b.m.PAI[o])[0]; R = rot(0, y, 0) @ rot(x, 0, z); v = self.setdefault(o, [0.0] * 6); antes = np.array(v[:3]); novo = np.array(perto(euler(A.T @ R), (0, 0, 0))); v[:3] = [float(k) for k in antes + (novo - antes) * peso]; return self
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def tamanho(self, o): return np.array((1.09, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o JumpyLurkerRenderer
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + .4)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        """Cada pé no seu alvo: a coxa se vira para ele e as outras duas juntas se dobram."""
        P = self.b.m.PIVO; A, V = self.mundo("corpo"); C = P["corpo"]
        for l, (pos, w) in self.alvo.items():
            s = np.array((sinal(l), 1, 1)); o0, o1, o2, o3 = ("coxa_" + l, "femur_" + l, "canela_" + l, "pe_" + l); alvo = pos * s; alvo = alvo * (1 - w) + (V + A @ (alvo - C)) * w; M = np.eye(3) if w < .5 else A
            q = A.T @ (alvo - self.mundo(o0)[1]); r = P[o3] - P[o0]; c0 = P[o1] - P[o0]; vira = .8 * (math.atan2(-q[2], q[0] * s[0]) - math.atan2(-r[2], r[0] * s[0])); g0 = math.atan2(-c0[2], c0[0] * s[0]); Lc = np.hypot(c0[0], c0[2])
            k = Lc * math.sin(math.radians(62)); sobe = k * math.tanh((q[1] - r[1]) * .95 / k); sobe = math.asin(max(-.8, min(.9, sobe / Lc))) + self.ergue.get(l, 0.0); fora = np.array((s[0] * math.cos(g0 + vira), 0, -math.sin(g0 + vira)))          # a coxa vira para o pé, e sobe tanto quanto o corpo desceu
            c1 = fora * math.cos(sobe) + np.array((0, math.sin(sobe), 0)); self.setdefault(o0, [0.0] * 6)[:3] = euler(quadro(c1, np.cross(np.cross(c1, (0, 1.0, 0)), c1)) @ quadro(c0, np.cross(np.cross(c0, (0, 1.0, 0)), c0)).T)
            a, b = P[o2] - P[o1], P[o3] - P[o1]; f0 = uni(np.array((c0[0], 2.4, c0[2]))); polo = A @ uni(fora + np.array((0, .25, 0))); n0 = np.cross(uni(f0 - uni(b) * (f0 @ uni(b))), uni(b))
            for _ in range(5):          # nada entra no chão
                R = self.membro(o1, o2, o3, alvo, polo, n0); self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ M); B, v = self.mundo(o3); y = v[1] + (self.b.CANTOS[o3] @ B[1]).min()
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
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}; self.bote = {k: self.alcanca(*v) for k, v in MORDIDAS.items()}
        self.AW, self.DW, self.AR, self.DR, self.AC, self.DC = 8.6, .6, 14.5, .26, 9.0, .66; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, climb=2 * self.AC / self.DC)
        mordidas = {f"bite_{k}": (lambda t, k=k: self.bite(t, k), .85, "once") for k in MORDIDAS}
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), climb=(self.climb, 1.0, "loop"), swim=(self.swim, 1.2, "loop"), fall=(self.fall, .8, "loop"), land=(self.land, .5, "once"), leap=(self.leap, 2.0, "once"), back=(self.back, .8, "once"),
                          **mordidas, spit=(self.spit, 1.1, "once"), call=(self.call, 1.0, "once"), flinch=(self.flinch, .45, "once"), death=(self.death, 2.2, "hold"))
    def pose(self, n, t):
        p = self.LISTA[n][0](t); self.chao = not (n in ("climb", "swim", "fall", "death") or n == "leap" and .52 < t < 1.46 or n == "back" and .14 < t < .48); return p if n in SOMADAS else p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.idle(t); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; self.chao = True; return p.resolve()
    def alcanca(self, alvo, mira):
        """Quanto dobram (peito, pescoço, cabeça) para a boca fechar em `alvo`, com o focinho reto a `mira` graus."""
        from scipy.optimize import least_squares
        O = ("peito", "pescoco1", "pescoco2", "cabeca")
        def erro(v):
            p = Pose(self); [p.soma(o, a) for o, a in zip(O, v)]; q = p.ponto("cabeca", BOCA) - alvo; F = p.mundo("cabeca")[0] @ np.array((0, 0, -1.0)); m = math.radians(mira); return [*(q * 3), *((F - (0, math.sin(m), -math.cos(m))) * 25), *(v * .1)]
        r = least_squares(erro, [-8, -20, -15, -5], bounds=([-26, -75, -75, -80], [14, 45, 45, 60])); return [round(float(x), 2) for x in r.x]

    def idle(self, t):
        """Nunca bem quieto: mola nas patas, a cabeça se inclina de lado como a de um passarinho, os dedos mexem e o abdômen pulsa. Para onde ele olha, e quando pisca, é o jogo que decide."""
        p = Pose(self); f = t / 6; r = onda(3 * f); q = morro(t, 2.0, 2.45) + .8 * morro(t, 2.5, 2.9)          # dois agachinhos, como quem vai pular
        p.corpo(.7 * onda(3 * f, .1) + 1.5 * q, 0, .6 * onda(f), .55 * r - .3 - 2.6 * q, 0, .4 * onda(f)); p.peito(1.8 * onda(3 * f, .06) - 2 * q); p.abdomen(2.5 * onda(3 * f, .3) + 6 * q, 0, f, 8, 3, .12)
        v = L(t, (0, 0), (.9, 0), (1.05, 1), (1.9, 1), (2.05, 0), (3.6, 0), (3.75, -1), (4.7, -1), (4.9, 0), (6, 0)); p.pescoco(2.4 * onda(3 * f, .15) - 5 * q, 3 * v, 2 * onda(f, .3), -2.2 * onda(3 * f, .25) + 6 * q, 5 * v, 11 * v, 2.5 * onda(f, .1) + 3 * q); p.boca(-1.3 + 1.2 * onda(3 * f, .3))
        for l, d in (("_d", 0), ("_e", .4)): p.braco(l, 2.5 * onda(3 * f, .1 + d) - 5 * q, 1.5 * onda(f, d), 2.5 * onda(3 * f, .2 + d), 0, 4 * onda(3 * f, .3 + d), 0, 6 * onda(4 * f, d) + 8 * max(0, onda(f, .2 + d)) ** 3)
        return p

    def passo(self, p, l, f, A, dur, alto, base=(0, 0)):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar volta por cima. `base`: quanto ele pisa mais para fora e mais para trás."""
        f %= 1; p.pe(l, (base[0], 0, base[1]))
        if f < dur: u = f / dur; k, y = 1 - 2 * u, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .85)
        p.pe(l, (0, y, -A * k))
    def walk(self, t):
        """Calmo: passinhos de aranha em pares cruzados, com o corpo molejando a cada um e a cabeça parada no ar, avançando aos trancos."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .12)
        for l, d in dict(m_d=0, t_e=.07, m_e=.5, t_d=.57).items(): self.passo(p, l, t + d, self.AW, self.DW, 4.6, (0, -.8 if l[0] == "m" else .8))
        p.corpo(1.0 * b, 2.6 * a, 1.8 * a, -.7 + .75 * b, 0, .6 * a); p.peito(1.6 * onda(2 * t, .2), -3 * a, -1.2 * a); p.abdomen(1 + 3 * onda(2 * t, .3), 0, t, 13, 0)
        p.pescoco(-2 - 3.4 * onda(2 * t, .28), -1.5 * a, 0, 1.5 + 3.4 * onda(2 * t, .36), 1.8 * a, 0, 3.0 * onda(2 * t, .2)); p.boca(-1.2 + 1.2 * onda(2 * t, .4))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 6 * onda(t, .5 + d), 1, 6 * onda(t, .58 + d), 0, 8 * onda(t, .68 + d), 0, -2 + 6 * onda(t, .7 + d))
        return p
    def run(self, t):
        """A corrida aos pulos: as quatro patas empurram quase juntas, ele se estica no ar, junta as patas à frente e se encolhe todo ao cair, já virando o pulo seguinte."""
        p = Pose(self); D = .31; u = (t - D) / (1 - D); ar = 4 * u * (1 - u) if t > D else 0.0; chao = math.sin(math.pi * t / D) if t < D else 0.0; w = 2 * math.pi * t; c = lambda d: math.cos(w - 2 * math.pi * d)
        for l in PATAS: self.passo(p, l, t - (0 if l[0] == "m" else .05), self.AR, self.DR, 9.5, (-.6, -1.5 if l[0] == "m" else 1.5))
        estica = c(.5)          # 1 logo depois de largar o chão, -1 no pouso
        p.corpo(7.5 * estica, 0, 0, -.8 - 6.8 * chao + 12.5 * ar); p.peito(-5 + 5 * c(.46)); p.abdomen(3 + 17 * c(.98)); p.pescoco(-15 - 9 * c(.55), 0, 0, 17 + 6 * c(.6) - 3 * estica, 0, 0, 5 * c(.08)); p.boca(5 + 5 * c(.62))
        for l, d in (("_d", 0), ("_e", .04)): p.braco(l, 12 + 20 * c(.72 + d), 4 + 3 * c(.6), 6 + 14 * c(.8 + d), 0, 10 + 14 * c(.9 + d), 0, 14 + 8 * c(.7 + d))
        return p
    def climb(self, t):
        """Na parede (que aqui é o chão: o jogo é que o vira): a barriga encostada nela, dois pares de patas que se alternam em puxões rápidos, e as mãos agarrando mais acima."""
        p = Pose(self); a = onda(t, .05); q = onda(2 * t, .1)
        for l, d in dict(m_d=0, t_e=.08, m_e=.5, t_d=.58).items(): self.passo(p, l, t + d, self.AC, self.DC, 3.6, (2.4, -5.0 if l[0] == "m" else 3.2))
        p.corpo(0, 4 * a, 1.6 * a, -9.0 + .5 * q, -1.0 * q, .9 * a); p.peito(-6, -4 * a, 0); p.abdomen(-5 + 2 * q, 0, t, 14, 0); p.pescoco(-2 + 2.5 * q, -2 * a, 0, 12 + 2 * onda(2 * t, .2), 3 * a, 0, 4); p.boca(-1.5)
        for l, d in (("_d", .5), ("_e", 0)):          # a mão no chão vai para trás com o corpo; no ar, volta para a frente
            f = (t + d) % 1; k = 1 - 2 * f / .62 if f < .62 else -1 + 2 * suave((f - .62) / .38); y = 0 if f < .62 else math.sin(math.pi * (f - .62) / .38); g = sinal(l); o = ("braco" + l, "antebraco" + l, "mao" + l); P = self.m.PIVO; u = P[o[1]] - P[o[0]]; v = uni(P[o[2]] - P[o[0]]); e = uni(u - v * (u @ v))
            p.membro(*o, np.array((g * (13.0 - 1.4 * y), 5.6 + 4.4 * y, -20.0 - 5.4 * k)), np.array((g * .8, .6, .5)), np.cross(e, v)); p.orienta(o[2], 24 + 12 * y, -g * 4); p.braco(l, dedos=16 - 6 * y)
        return p
    def swim(self, t):
        """Na água: impulsos de sapo, as quatro patas de uma vez, com o abdômen abanando e a cabeça de fora."""
        p = Pose(self); f = t / 1.2; g = f % 1; e = L(g, (0, 0), (.22, 1), (.5, 1), (1, 0)); p.corpo(6 - 5 * e, 0, 0, -1 + 2.6 * onda(f, .1), -1.5 * onda(f, .12)); p.peito(5 + 3 * e); p.abdomen(-3 + 6 * onda(f, .3), 0, f, 20, 4, .13)
        for l in PATAS: p.abre(l, -4.5 + 5.5 * math.sin(math.pi * e) + 1.0 * e, 6.0 - 5.0 * e, (-6 if l[0] == "m" else -2) + 17 * e, 1)
        p.pescoco(8 - 4 * e, 0, 0, -12 + 6 * e, 0, 0, 5 - 4 * e); p.boca(-1 + 2 * onda(f)); [p.braco(l, 8 - 30 * e, 5 + 9 * math.sin(math.pi * e), 14 - 16 * e, 0, -6 + 10 * e, 0, 14) for l in LADOS]; return p
    def fall(self, t):
        """No ar: as patas abertas esperando o chão, os braços erguidos, o abdômen para cima e a cabeça olhando para baixo."""
        p = Pose(self); f = t / .8; a, b = onda(f), onda(2 * f, .2); p.corpo(-5 + 2 * a, 0, 2 * b); p.peito(5 + a); p.abdomen(18 + 4 * b, 4 * a); p.pescoco(-10 + 2 * b, 0, 0, -10 + 2 * a, 0, 0, 4); p.boca(9 + 3 * b)
        for i, l in enumerate(PATAS): p.abre(l, 2.4 + 1.2 * onda(f, i * .23), -3.0 + 1.6 * onda(f, .3 + i * .23), -2, 1)
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 34 + 7 * onda(f, d), 14, 20 + 7 * onda(f, .2 + d), 0, 14, 0, 26)
        return p
    def land(self, t):
        """O baque: o corpo quase toca o chão entre os joelhos, o abdômen bate depois, e tudo sobe um pouco demais antes de parar, como uma mola."""
        p = Pose(self); a = K(t, (0, .5), (.06, 1), (.17, .7), (.3, -.25), (.4, .08), (.5, 0)); self.amassa(p, a, K(t, (0, 0), (.09, 1), (.2, .45), (.33, -.3), (.5, 0))); return p
    def amassa(self, p, a, b):
        p.corpo(-3 * b, 0, 0, -9.0 * a); p.peito(-7 * b); p.abdomen(-14 * b + 8 * max(0, a - b)); p.pescoco(-14 * b, 0, 0, 12 * b, 0, 0, 7 * b); p.boca(8 * max(0, b))
        for l in PATAS: p.abre(l, 4.0 * a, 0, (-1.5 if l[0] == "m" else 1.5) * a)
        for l in LADOS: p.braco(l, 24 * max(0, a) - 14 * b, 10 * a, 10 * a, 0, 8 * a, 0, 20 * max(0, a))

    def leap(self, t):
        """O bote. Agacha até quase encostar no chão, com o pescoço recolhido e o traseiro tremendo; dispara esticado como uma flecha, recolhe as patas no alto e desce com as garras abertas e a boca escancarada, que se fecha na chegada."""
        p = Pose(self); c = K(t, (0, 0), (.24, .9), (.42, 1.08), (.52, .3), (.56, 0)); e = K(t, (.46, 0), (.58, 1), (.78, .8), (1.02, .15), (1.15, 0)); k = K(t, (.66, 0), (.9, 1), (1.1, .5), (1.3, 0)); r = K(t, (.88, 0), (1.14, 1), (1.44, 1.05), (1.54, .25), (1.68, 0)); a = K(t, (1.44, 0), (1.55, 1), (1.7, .7), (1.86, -.18), (2.0, 0)); b = K(t, (1.48, 0), (1.6, 1), (1.74, .5), (1.9, -.2), (2.0, 0))
        w = suave((t - .5) / .06) * (1 - suave((t - 1.43) / .07)); tre = math.sin(t * 95) * morro(t, .16, .48); self.amassa(p, a, b); p.corpo(5 * c + 21 * e - 15 * r, 1.1 * tre, .5 * tre, -9.4 * c + 1.0 * e); p.peito(-7 * c - 8 * e + 7 * r); p.abdomen(9 * c - 24 * e + 20 * r, 3.5 * tre)
        p.pescoco(3 * c - 17 * e - 13 * r, 0, 0, 2 * c + 8 * e + 6 * r, 0, 0, 15 * c - 6 * e - 5 * r); p.boca(9 * c - 3 * e + 34 * K(t, (.9, 0), (1.16, 1), (1.42, 1.08), (1.5, -.12), (1.6, 0)))
        for l in PATAS: m = l[0] == "m"; p.abre(l, 2.6 * c - 6.0 * e - 3.0 * k + 1.0 * r, 7.0 * e + 5.5 * k - 1.5 * r, (0 if m else 1.0) * c + (33 if m else 30) * e - 3 * k - (12 if m else 7) * r, w)
        for l in LADOS: p.braco(l, -16 * c - 14 * e + 26 * r, 5 * c + 7 * r, 20 * c - 14 * e - 2 * r, -4 * r, 14 * c + 34 * r, 0, -6 * c + 34 * r)
        return p
    def back(self, t):
        """Mordeu, pulou fora: chuta o chão com as patas da frente, voa para trás de peito erguido com os braços na frente do corpo, e amortece já agachado."""
        p = Pose(self); c = K(t, (0, 0), (.08, 1), (.15, .2), (.19, 0)); v = K(t, (.1, 0), (.2, 1), (.36, .9), (.5, .1), (.55, 0)); a = K(t, (.46, 0), (.55, .85), (.66, .5), (.8, 0)); b = K(t, (.49, 0), (.58, .8), (.7, .3), (.8, 0)); w = suave((t - .12) / .05) * (1 - suave((t - .45) / .05)); self.amassa(p, a, b)
        p.corpo(-4 * c + 15 * v, 0, 0, -6 * c + 1.5 * v); p.peito(-4 * c + 6 * v); p.abdomen(8 * c - 22 * v); p.pescoco(4 * v, 0, 0, -14 * v, 0, 0, 5 * c + 10 * v); p.boca(12 * v)
        for l in PATAS: p.abre(l, -2.0 * v, (3.0 if l[0] == "m" else -2.0) * v, (-10 if l[0] == "m" else -5) * v, w)
        for l in LADOS: p.braco(l, 26 * v - 8 * c, 8 * v, 22 * v, 0, 16 * v, 0, 28 * v)
        return p

    def bite(self, t, onde):
        """Um bote curto e seco: a cabeça recua com a boca aberta, o pescoço dispara e os dentes se fecham em 0,4 s; um puxão de lado e solta."""
        p = Somada(self); v = self.bote[onde]; a = K(t, (0, 0), (.18, 1), (.27, 1.05), (.37, .05), (.44, 0), (.85, 0)); b = K(t, (.26, 0), (.35, .7), (FECHA, 1), (.46, 1.03), (.58, .8), (.85, 0)); q = math.sin((t - FECHA) * 40) * morro(t, FECHA, .62)
        p.peito(6 * a + v[0] * b); p.pescoco(3 * a, 4 * q, 0, -8 * a, 7 * q, 7 * q, 15 * a)
        for n, k in zip(("pescoco1", "pescoco2", "cabeca"), v[1:]): p.soma(n, k * b)
        p.boca(K(t, (0, 0), (.16, 24), (.28, 36), (.35, 32), (FECHA, -3), (.62, -3), (.85, 0))); p.abdomen(7 * a - 5 * b, 4 * q); [p.braco(k, 10 * a - (v[0] * .6) * b, 6 * a, 9 * a, 0, 8 * a, 0, 16 * a) for k in LADOS]; return p
    def spit(self, t):
        """O papo enche de baixo para cima com o pescoço recolhido e a boca fechada; aos 0,6 s a cabeça dispara, a boca abre e o jato sai. Para onde ele vai é o jogo que aponta."""
        p = Somada(self); a = K(t, (0, 0), (.32, .85), (.52, 1.06), (.6, .1), (.65, 0), (1.1, 0)); b = K(t, (.53, 0), (CUSPE, .9), (.65, 1.05), (.76, .5), (.92, -.12), (1.1, 0)); q = math.sin(t * 2 * math.pi * 8) * morro(t, .1, .55)
        p.peito(5 * a - 6 * b + .4 * q); p.pescoco(6 * a - 14 * b + .7 * q, 0, 0, -13 * a + 12 * b + q, 0, 0, 18 * a - 6 * b); p.boca(K(t, (0, 0), (.14, -3), (.5, -2.5), (CUSPE, 28), (.68, 34), (.82, 14), (1.1, 0)))
        p.papo(K(t, (.02, 0), (.28, .9), (.46, 1.05), (.56, .5), (.64, 0)) + .06 * q, K(t, (.16, 0), (.44, .95), (.55, 1.1), (.64, 0)) + .06 * q); p.abdomen(8 * a - 11 * b); [p.braco(l, 8 * a - 14 * b, 5 * a + 8 * b, 6 * a, 0, 5 * a, 0, 12 * a + 16 * b) for l in LADOS]; return p
    def call(self, t):
        """O rosnado: dois arranques curtos de cabeça para a frente, com a boca meio aberta."""
        p = Somada(self); a = morro(t, 0, .48) + .85 * morro(t, .42, .98); q = math.sin(t * 2 * math.pi * 10) * morro(t, .08, .9); p.peito(-3 * a); p.pescoco(-8 * a + .5 * q, 0, 0, 7 * a + .8 * q, 0, 1.2 * q, -4 * a); p.boca(19 * a + 1.5 * q); p.abdomen(9 * a); [p.braco(l, 12 * a, 8 * a, 10 * a, 0, 6 * a, 0, 20 * a) for l in LADOS]; return p
    def flinch(self, t):
        """Leva o tranco: a cabeça é jogada para o lado, os braços se encolhem e o abdômen dá um coice."""
        p = Somada(self); a = K(t, (0, 0), (.07, 1), (.2, .6), (.45, 0)); b = K(t, (0, 0), (.05, 1), (.15, .6), (.28, -.2), (.45, 0)); p.peito(7 * a, -6 * a, 3 * a); p.pescoco(12 * b, 16 * b, 0, 10 * b, 12 * b, 15 * b, 9 * b); p.boca(24 * max(0, b)); p.abdomen(12 * a, 10 * b); [p.braco(l, 15 * a, 8 * a, 18 * a, 0, 12 * a, 0, 20 * a) for l in LADOS]; return p
    def death(self, t):
        """O último pulo: um coice o joga para cima, ele gira no ar e cai de costas; as patas se debatem, se encolhem sobre a barriga como as de um inseto e dão um último tremor."""
        p = Pose(self); q = .62; u = min(1.0, t / q); alto = 4 * u * (1 - u) * 17; vira = suave((t - .1) / .5); i = baque(t, q, 1.0); e = suave((t - .8) / .5); w = math.sin(t * 2 * math.pi * 7) * morro(t, 1.5, 1.85); deb = math.sin(t * 2 * math.pi * 4.5) * (1 - e) * suave((t - .05) / .2); f = suave((t - .3) / .32)
        p.corpo(8 * morro(t, 0, .5) - 1.0 * f, 0, 180 * vira + 3 * i * (t > q), alto - 5.2 * f + 1.6 * abs(i) * (t > q)); p.peito(9 * morro(t, 0, .4) - 18.1 * f); p.abdomen(-10 * morro(t, .05, .6) + 7 * f + 4 * i, 6 * f)
        p.pescoco(-52.0 * f + 14 * morro(t, 0, .45), 8 * f, 0, -10.0 * f + 12 * morro(t, 0, .4) + 3 * i, 22 * f, 0, 8 * morro(t, 0, .4)); p.boca(K(t, (0, 0), (.1, 30), (.6, 24), (.7, 34), (.95, 6), (1.5, 9), (2.2, 7)))
        for k, l in enumerate(PATAS): m = l[0] == "m"; g = suave((t - .82 - .06 * k) / .5); p.abre(l, 2.0 * f * (1 - g) + 3.0 * deb * (1 if k % 2 else -1) - 8.0 * g + .6 * w, 1.5 * f + 2.4 * deb * (1 if k in (0, 3) else -1) + 3.5 * g + .8 * w, (-6 if m else 5) * f * (1 - g) + (1.5 if m else -2.0) * g, 1)
        for l, d in (("_d", 0), ("_e", .05)): g = suave((t - .85 - d) / .5); p.braco(l, 30 * f * (1 - g) + 8 * deb - 4 * g, 14 * f * (1 - g), 20 * f * (1 - g) + 18 * g, -6 * g, 14 * f - 26 * g, 0, 22 * f * (1 - g) - 26 * g + 6 * w)
        if t > 1.3: p.fechados.add("palpebra")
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
            for o, v in b.pose(nome, t).items(): q = bones.setdefault(o, dict(rotation=[], position=[])); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
        limpo = {}
        for o, cs in bones.items():
            for c, ks in cs.items():
                if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.03)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out, b.passada


if __name__ == "__main__": a, p = montar(Modelo()); print({k: round(v, 2) for k, v in p.items()}, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
