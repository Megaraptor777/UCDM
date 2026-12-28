"""
As animações do Boongalong. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

As patas têm cada uma o seu alvo, resolvido por cinemática inversa: a que carrega o corpo fica presa no chão. `walk` e `run` andam pela distância percorrida
(`passada`, unidades por volta) e ondulam o corpo inteiro num S, como um lagarto. As de SOMADAS só mexem no peito, no pescoço, na cabeça, na vela e na cauda: o jogo as
soma ao que as patas estiverem fazendo. `leap` é o bote de dentro da lava: até PULA ele se junta, de PULA a CAI está no ar (o jogo estica essa parte pelo tempo do voo)
e depois amortece. Os tempos são os do BoongalongEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import EIXO, MEMBRO, Modelo, cab, euler, rot, uni
LADOS = ("_e", "_d"); PATAS = [k + l for k in "ft" for l in LADOS]
FECHA = .45          # a boca se fecha
FOGO, FIM_FOGO, CUSPE = .8, 2.3, 2.7          # o jato sai, para, e ele termina
PULA, CAI = .4, 1.3
MORDIDAS = dict(near=((0, 7.5, -30.0), -50), far=((0, 19.0, -35.0), -14), up=((0, 33.0, -28.0), 38))          # onde a boca se fecha e para onde o focinho aponta
SOMADAS = tuple(f"bite_{k}" for k in MORDIDAS) + ("spit", "ram", "toss", "call", "flinch")
BOCA = cab(4, 41); GOELA = cab(52, 41)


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
    def __init__(self, b): super().__init__(); self.b = b; self.fechados = set(); self.alvo = {l: [np.array(MEMBRO[l[0]]["pe"], float), 0.0] for l in PATAS}; self.giro = {}; self.polo = {}          # a junta do pé (do lado direito) e quanto ela está presa ao corpo
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def quadril(self, x=0, y=0, z=0): return self.soma("quadril", x, y, z)
    def pescoco(self, x=0, y=0, z=0, cab=0, cab_y=0, cab_z=0): """x+ ergue; y+ vira para a esquerda dele."""; self.soma("pescoco1", x * .5, y * .5, z * .5); self.soma("pescoco2", x * .5, y * .5, z * .5); return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Quantos graus a boca abre."""; a = max(a, -.5); self.soma("mandibula", -a); return self.soma("lingua", a * .12)
    def vela(self, dobra=0, lado=0, fase=None, onda_z=0, onda_x=0):
        """`dobra`: 0 é a da imagem, 1 a deita para trás como uma nadadeira, negativo a arma de vez; `lado` a tomba para a esquerda; com `fase`, uma onda corre da frente para trás."""
        for i, g in enumerate((-14, -5, 5, 14, 18, 24)):
            o = f"vela{i + 1}"; self.soma(o, (62 - g) * dobra, 0, lado); fase is None or self.soma(o, onda_x * onda(fase, .1 * i), 0, onda_z * onda(fase, .1 * i))
        return self
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.11):
        """x+ levanta a ponta; com `fase`, uma onda corre da garupa para a ponta."""
        for i, k in enumerate((.7, 1.0, 1.1, 1.2)):
            o = f"rabo{i + 1}"; self.soma(o, -x * k / 4, -y * k / 4); fase is None or self.soma(o, -onda_x * k / 4 * onda(fase, atraso * (i + 1)), -onda_y * k / 4 * onda(fase, atraso * (i + 1)))
        return self
    def pe(self, l, d=(0, 0, 0), preso=None, giro=0): """`d`: quanto o pé sai do lugar (para fora, para cima, para trás); `preso`: 0 no chão, 1 no corpo; `giro`: a ponta para cima."""; a = self.alvo[l]; a[0] = a[0] + np.array(d, float); a[1] = a[1] if preso is None else preso; self.giro[l] = self.giro.get(l, 0) + giro; return self
    def mundo(self, o):
        v = self.get(o, (0,) * 6); R = rot(*v[:3]); pai = self.b.m.PAI[o]; P = self.b.m.PIVO
        if pai is None: return R, P[o] + v[3:]
        A, V = self.mundo(pai); return A @ R, V + A @ (P[o] - P[pai] + v[3:])
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def tamanho(self, o): return np.array((1.09, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o BoongalongRenderer
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + .4)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        """Cada pé no seu alvo, sem nunca entrar no chão."""
        P = self.b.m.PIVO; A, V = self.mundo("corpo"); C = P["corpo"]
        for l, (pos, w) in self.alvo.items():
            s = np.array((sinal(l), 1, 1)); o1, o2, o3 = ("braco_" + l, "canela_" + l, "pe_" + l); alvo = pos * s; alvo = alvo * (1 - w) + (V + A @ (alvo - C)) * w
            a, b = P[o2] - P[o1], P[o3] - P[o1]; e0 = uni(a - uni(b) * (a @ uni(b))); n0 = np.cross(e0, uni(b)); polo = A @ uni(e0 + np.array(self.polo.get(l, (0, 0, 0)), float) * s); M = rot(*euler(np.eye(3) if w < .5 else A)) @ rot(self.giro.get(l, 0), 0, 0)
            for _ in range(5):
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
        self.AW, self.DW, self.AR, self.DR = 5.6, .62, 7.6, .4; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR)
        mordidas = {f"bite_{k}": (lambda t, k=k: self.bite(t, k), .9, "once") for k in MORDIDAS}
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), swim=(self.swim, 1.6, "loop"), lurk=(self.lurk, 2.4, "loop"), fall=(self.fall, .8, "loop"), land=(self.land, .5, "once"), leap=(self.leap, 1.8, "once"), brace=(self.brace, .8, "once"),
                          ram=(self.ram, .5, "loop"), toss=(self.toss, .8, "once"), **mordidas, spit=(self.spit, CUSPE, "once"), call=(self.call, 1.3, "once"), flinch=(self.flinch, .45, "once"), death=(self.death, 2.4, "hold"))
    def pose(self, n, t):
        p = self.LISTA[n][0](t); self.chao = not (n in ("swim", "lurk", "fall") or n == "leap" and t < 1.26); return p if n in SOMADAS else p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado (as da investida, sobre ele correndo)."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.run(t * 1.6 % 1) if n == "ram" else self.idle(t % 6); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; self.chao = True; return p.resolve()
    def alcanca(self, alvo, mira):
        """Quanto dobram (peito, pescoço, cabeça) para a boca fechar em `alvo`, com o focinho a `mira` graus."""
        from scipy.optimize import least_squares
        O = ("peito", "pescoco1", "pescoco2", "cabeca"); d0 = uni(cab(0, 20) - cab(50, 20))
        def erro(v):
            p = Pose(self); [p.soma(o, a) for o, a in zip(O, v)]; q = p.ponto("cabeca", BOCA) - alvo; F = p.mundo("cabeca")[0] @ d0; m = math.radians(mira); return [*(q * 3), *((F - (0, math.sin(m), -math.cos(m))) * 20), *(v * .12)]
        r = least_squares(erro, [0, 0, 0, 0], bounds=([-9, -42, -42, -45], [8, 38, 38, 45])); return [round(float(x), 2) for x in r.x]

    def idle(self, t):
        """Pesado e quieto: o flanco enche devagar, a vela balança um pouco como se tomasse vento quente, a cauda varre o chão e às vezes ele fareja. Para onde olha, e quando pisca, é o jogo que decide."""
        p = Pose(self); f = t / 6; r = onda(2 * f); q = morro(t, 3.3, 4.7); p.corpo(.5 * onda(2 * f, .1), 0, .5 * onda(f), .32 * r - .35, 0, .45 * onda(f)); p.peito(1.0 * onda(2 * f, .06)); p.quadril(0, 1.2 * onda(f, .1)); p.vela(.07 + .03 * onda(2 * f, .2), 1.5 * onda(f, .15), 2 * f, 1.6, .8)
        p.cauda(1.5 * onda(2 * f, .3), 0, f, 17, 3, .13); p.pescoco(-3 + 1.8 * onda(2 * f, .15) - 7 * q, 4 * onda(f, .3), 0, 2 - 1.6 * onda(2 * f, .22) + 4 * q + 1.6 * math.sin(t * 24) * q, 2 * onda(f, .4), 2.5 * onda(f, .1)); p.boca(.6 + .6 * onda(2 * f, .35) + 2.5 * q); return p

    def passo(self, p, l, f, A, dur, alto, base=(0, 0), dobra=16):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar volta por cima, com a ponta caída. `base`: quanto ele pisa mais para fora e mais para trás."""
        f %= 1; p.pe(l, (base[0], 0, base[1]))
        if f < dur: u = f / dur; k, y, g = 1 - 2 * u, 0.0, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .85); g = -dobra * math.sin(2 * math.pi * u ** .8) * (1 if u < .55 else .6)
        p.pe(l, (.9 * y / alto if y else 0, y, -A * k), None, g)
    def walk(self, t):
        """O andar de lagarto: patas em pares cruzados e o corpo num S que corre do pescoço à ponta da cauda; a vela vai atrás do balanço e a cabeça quase não sai do rumo."""
        p = Pose(self); a, b, c = onda(t, .0), onda(2 * t, .1), math.cos(2 * math.pi * t)
        for l, d in dict(f_d=0, t_e=.06, f_e=.5, t_d=.56).items(): self.passo(p, l, t + d, self.AW, self.DW, 3.4, (.3, .4 if l[0] == "f" else -.5))
        p.corpo(.6 * b, 4 * c, 1.6 * a, -.9 + .4 * b, 0, .8 * a); p.peito(.8 * onda(2 * t, .2), 7.5 * c, -.8 * a); p.quadril(0, -11 * c, .6 * a); p.cauda(1.5, 0, t, 62, 3, .13); self.serpe(p, c, 1.0); p.vela(.06, 2.6 * onda(t, .12), t, 3.0, .8)
        p.pescoco(-3.5 - 1.6 * onda(2 * t, .25), 0, 0, 3 + 1.6 * onda(2 * t, .32)); p.boca(.5 + .5 * onda(2 * t, .4)); return p
    def serpe(self, p, c, k): """O pescoço e a cabeça desfazem o S, para ele olhar sempre em frente."""; p.pescoco(0, -7.5 * c * k, 0, 0, -2.5 * c * k)
    def run(self, t):
        """A arrancada: a mesma onda, mais larga e mais baixa, com um empurrão a cada par de patas; a vela se deita com o vento."""
        p = Pose(self); a, b, c = onda(t, .0), onda(2 * t, .12), math.cos(2 * math.pi * t)
        for l, d in dict(f_d=0, t_e=.05, f_e=.5, t_d=.55).items(): self.passo(p, l, t + d, self.AR, self.DR, 5.2, (.7, .2 if l[0] == "f" else -.8), 26)
        p.corpo(1.6 * b, 5 * c, 2.6 * a, -1.3 + 1.0 * b, 0, 1.0 * a); p.peito(1.6 * onda(2 * t, .24), 8 * c, -1.2 * a); p.quadril(0, -12 * c, .8 * a); p.cauda(9 + 2 * b, 0, t, 60, 8, .13); self.serpe(p, c, 1.3); p.vela(.2 + .025 * onda(2 * t, .2), 3 * onda(t, .14), t, 3.2, 1.6)
        p.pescoco(-5 - 3 * onda(2 * t, .28), 0, 0, 6 + 3 * onda(2 * t, .36)); p.boca(5 + 2.5 * onda(2 * t, .45)); return p
    def swim(self, t):
        """Na lava: a cauda empurra num S largo e as patas remam em pares cruzados, abertas ao empurrar e recolhidas ao voltar; o focinho e a vela vão de fora."""
        p = Pose(self); f = t / 1.6; a, c = onda(f), math.cos(2 * math.pi * f); p.corpo(5 + 1.2 * onda(2 * f, .2), 4 * c, 2.4 * a, .7 * onda(2 * f, .1)); p.peito(3, 6 * c); p.quadril(-3, -10 * c); p.cauda(3, 0, f, 78, 0, .15); self.serpe(p, c, 1.1); p.pescoco(3 + 1.5 * onda(2 * f, .3), 0, 0, -4 - 1.5 * onda(2 * f, .36)); p.vela(.02, 2 * onda(f, .1), f, 3.5, .8); p.boca(1 + onda(2 * f))
        for l, d in dict(f_d=0, t_e=.1, f_e=.5, t_d=.6).items(): self.rema(p, l, f + d, 1.0)
        return p
    def rema(self, p, l, f, k):
        w = onda(f); r = math.cos(2 * math.pi * f); fr = l[0] == "f"; p.pe(l, (2.6 + 2.0 * r * k, 4.6 - 1.6 * r * k, (1.5 if fr else 3.0) + 5.2 * w * k), 1, -34 + 22 * w * k); p.polo[l] = (.8, .5, 0)
    def lurk(self, t):
        """A tocaia: debaixo da lava, de patas coladas ao corpo como um crocodilo; só a cauda empurra e só a vela, de pé, fica de fora."""
        p = Pose(self); f = t / 2.4; c = math.cos(2 * math.pi * f); p.corpo(1.5 * onda(f, .2), 3 * c, 1.5 * onda(f), .4 * onda(f, .1)); p.peito(0, 5 * c); p.quadril(0, -8 * c); p.cauda(2, 0, f, 66, 0, .15); self.serpe(p, c, .9); p.pescoco(4, 0, 0, 5); p.vela(-.02, 0, 2 * f, 2.2, .8); p.boca(0)
        for l in PATAS: p.pe(l, (.6, 7.8 + .5 * onda(f, .3), 10.0 if l[0] == "f" else 9.0), 1, -64); p.polo[l] = (.8, 0, 0)
        return p
    def fall(self, t):
        """No ar: as patas abertas procurando o chão, a cauda erguida e a vela sacudida pelo vento."""
        p = Pose(self); f = t / .8; a = onda(f); p.corpo(-4 + 1.5 * a, 0, 2 * onda(f, .2)); p.cauda(26 + 6 * a, 6 * onda(f, .3)); p.pescoco(2, 0, 0, -4 + 2 * a); p.vela(.12, 0, 2 * f, 3.5, 2); p.boca(9 + 3 * onda(2 * f, .1))
        for i, l in enumerate(PATAS): p.pe(l, (1.6 + .6 * onda(f, i * .23), 1.0 + 1.3 * onda(f, .3 + i * .23), -1.0 if l[0] == "f" else 1.2), 1, -12)
        return p
    def amassa(self, p, a, b):
        """O baque: `a` o corpo, `b` o que chega depois (a cabeça, a cauda e a vela)."""
        p.corpo(-2 * b, 0, 0, -5.4 * a); p.peito(-3 * b); p.quadril(2 * b); p.pescoco(-13 * b, 0, 0, 9 * b); p.boca(7 * max(0, b)); p.cauda(-5 * b + 14 * max(0, a) ); p.vela(-.05 * a + .13 * max(0, b))
        for l in PATAS: p.pe(l, (1.6 * a, 0, (-1.2 if l[0] == "f" else 1.0) * a)); p.polo[l] = (.7 * max(0, a), 0, 0)
    def land(self, t):
        p = Pose(self); self.amassa(p, K(t, (0, .5), (.06, 1), (.17, .65), (.3, -.18), (.4, .05), (.5, 0)), K(t, (0, 0), (.09, 1), (.2, .45), (.33, -.25), (.5, 0))); return p
    def leap(self, t):
        """O bote de dentro da lava: ele se junta afundado, com a cauda armada de lado; ela chicoteia e o joga para fora, esticado; no ar a boca escancara e as patas da frente se abrem, e a boca se fecha na chegada."""
        p = Pose(self); c = K(t, (0, 0), (.2, .9), (.33, 1.05), (.42, .3), (.48, 0)); e = K(t, (.36, 0), (.48, 1), (.68, .85), (.95, .1), (1.05, 0)); r = K(t, (.7, 0), (1.0, 1), (1.24, 1.05), (1.35, .25), (1.5, 0)); a = K(t, (1.25, 0), (1.36, 1), (1.5, .65), (1.66, -.15), (1.8, 0)); b = K(t, (1.28, 0), (1.4, 1), (1.54, .5), (1.7, -.18), (1.8, 0))
        w = 1 - suave((t - 1.24) / .07); self.amassa(p, a, b); x = K(t, (0, 0), (.3, 1), (.46, -.9), (.62, .5), (.8, -.2), (1.0, 0)); p.corpo(-7 * c + 24 * e - 13 * r, 0, 0, -1.5 * c); p.peito(-3 * c + 3 * e); p.quadril(3 * c, -8 * x); p.cauda(10 * c - 22 * e + 16 * r, 62 * x)
        p.pescoco(12 * c - 12 * e + 12 * r, 0, 0, 5 * c - 5 * e + 10 * r); p.boca(4 * c + 40 * K(t, (.62, 0), (.95, 1), (1.18, 1.08), (1.28, -.01), (1.4, 0))); p.vela(.1 * c + .24 * e + .02 * r, 0, t * 2, 3 * w, 1)
        for l in PATAS:
            fr = l[0] == "f"; p.pe(l, (-.6 * c * w - .4 * e + 2.6 * r, (5.0 * c + 2.5 * e + (3.4 if fr else 1.6) * r) * w, (4 * c + 10 * e - (5.5 if fr else 2.0) * r)), w, (-40 * c - 46 * e + (18 if fr else -4) * r) * w); q = p.polo.get(l, (0, 0, 0)); p.polo[l] = (q[0] + .6 * w, .3 * w, 0)
        return p
    def brace(self, t):
        """Vai investir: planta as patas, baixa a cabeça até as presas ficarem rentes ao chão, raspa a pata da frente duas vezes e recua o corpo como uma mola."""
        p = Pose(self); a = K(t, (0, 0), (.22, .9), (.6, 1.05), (.8, 1)); r = K(t, (.5, 0), (.72, 1), (.8, .55)); x = sum(morro(t, i, i + .24) for i in (.14, .38)); y = sum(math.sin(2 * math.pi * (t - i) / .24) for i in (.14, .38) if i < t < i + .24)
        p.corpo(-4.5 * a, 0, 1.2 * y, -1.7 * a, 1.8 * r); p.peito(-3 * a); p.quadril(4 * a); self.baixa(p, a); p.pescoco(0, 0, 1.5 * y, 0, 0, 2.5 * y); p.boca(2 * a); p.vela(.3 * a, 0, 3 * t, 1.5 * a, 1.5 * a); p.cauda(24 * a, 10 * math.sin(t * 9) * a)
        p.pe("f_d", (0, 1.5 * x, 3.0 * y - 1.0 * x), None, -14 * x); [p.pe(l, (.5 * a, 0, (-.6 if l[0] == "f" else .9) * a)) for l in PATAS]; return p
    def baixa(self, p, a): """As presas em riste: o pescoço desce e a cabeça se nivela."""; p.pescoco(-33 * a, 0, 0, 24 * a)
    def ram(self, t):
        """Somada à arrancada: a cabeça baixa e firme, com as presas à frente e a vela deitada."""
        p = Somada(self); f = t / .5; self.baixa(p, 1.0); p.pescoco(1.2 * onda(f), 0, 0, -1 * onda(f, .1)); p.peito(-3); p.boca(-3); p.vela(.16, 0, f, 1.5, 1); p.cauda(8); return p
    def toss(self, t):
        """A pegada: a cabeça baixa engancha e é jogada para cima e para trás, com a boca se abrindo; os 0,15 s são os da batida."""
        p = Somada(self); a = K(t, (0, 1), (.05, 1.06), (.15, .1), (.2, 0), (.8, 0)); b = K(t, (.03, 0), (.12, .8), (.2, 1.08), (.34, .9), (.55, .15), (.66, -.06), (.8, 0)); self.baixa(p, a); p.peito(-3 * a + 7 * b); p.pescoco(36 * b, 0, 0, 27 * b, 0, 6 * b); p.boca(K(t, (0, 2), (.12, 4), (.24, 27), (.42, 20), (.6, 3), (.8, 0))); p.vela(.16 * a - .05 * b, 0, t * 2, 3 * b, 1); p.cauda(8 * a - 16 * b); return p

    def bite(self, t, onde):
        """Ele recua a cabeça com a boca se escancarando, avisando; o pescoço dispara e os dentes se fecham em 0,45 s; um puxão de lado e solta."""
        p = Somada(self); v = self.bote[onde]; a = K(t, (0, 0), (.2, 1), (.31, 1.06), (.42, .05), (.5, 0), (.9, 0)); b = K(t, (.3, 0), (.39, .7), (FECHA, 1), (.51, 1.03), (.64, .8), (.9, 0)); q = math.sin((t - FECHA) * 36) * morro(t, FECHA, .7)
        p.peito(4 * a + v[0] * b); p.pescoco(17 * a, 3 * q, 0, 9 * a, 7 * q, 6 * q); [p.soma(n, k * b) for n, k in zip(("pescoco1", "pescoco2", "cabeca"), v[1:])]
        p.boca(K(t, (0, 0), (.18, 26), (.31, 39), (.39, 35), (FECHA, 0), (.7, 0), (.9, 0))); p.vela(-.04 * a + .05 * b, 0, t * 2.2, 2.5 * (a + b), 1); p.cauda(-5 * a + 7 * b, 9 * q); return p
    def spit(self, t):
        """O jato: a vela se arma e se acende da base às pontas enquanto ele enche o peito de boca fechada; aos 0,8 s a cabeça desce, a boca escancara e o fogo sai até 2,3 s, com o corpo inteiro a tremer. Para onde ele vai é o jogo que aponta."""
        p = Somada(self); a = K(t, (0, 0), (.5, 1), (.68, 1.07), (.8, .1), (.88, 0), (CUSPE, 0)); b = L(t, (.68, 0), (.84, 1), (FIM_FOGO, 1), (CUSPE, 0)); j = L(t, (FOGO - .04, 0), (FOGO + .06, 1), (FIM_FOGO - .05, 1), (FIM_FOGO + .08, 0)); q = j * math.sin(t * 2 * math.pi * 10); z = morro(t, .1, .85)
        p.peito(6 * a - 1.5 * b + .3 * q); p.pescoco(20 * a - 5 * b + .5 * q, 0, 0, -4 * a + 9 * b + .6 * q); p.boca(K(t, (0, 0), (.66, 0), (.8, 30), (.95, 36), (2.25, 35), (2.42, 6), (CUSPE, 0)) + .8 * q); p.vela(-.1 * a - .06 * b, 0, t * 3.2, 1.2 * z + 2.4 * j, .8 * z + 1.6 * j); p.cauda(6 * a - 5 * b, 0, t * 1.4, 10 * (a + b), 0); return p
    def call(self, t):
        """Viu a presa: a vela, quase deitada, se abre de uma vez e treme inteira, com a cabeça erguida e um ronco de boca aberta."""
        p = Somada(self); d = K(t, (0, 0), (.16, .22), (.24, .2), (.38, -.12), (.5, -.08), (1.0, -.08), (1.3, 0)); a = K(t, (0, 0), (.18, -.35), (.4, 1), (.9, .9), (1.3, 0)); q = math.sin(t * 2 * math.pi * 11) * morro(t, .32, 1.1); p.vela(d, 1.2 * q, 0, 0, 0); p.peito(4 * a + .4 * q); p.pescoco(17 * a + .8 * q, 0, 0, 7 * a + .9 * q, 0, 1.0 * q); p.boca(K(t, (.2, 0), (.4, 29), (.85, 24), (1.15, 0)) + 1.2 * abs(q)); p.cauda(9 * a, 8 * math.sin(t * 9) * morro(t, .1, 1.3)); return p
    def flinch(self, t):
        """Leva o tranco: se encolhe, com a cabeça virada para baixo e de lado e a vela se deitando de susto."""
        p = Somada(self); a = K(t, (0, 0), (.08, 1), (.2, .7), (.45, 0)); b = K(t, (0, 0), (.06, 1), (.16, .6), (.3, -.15), (.45, 0)); p.peito(-3 * a, -5 * a, 2 * a); p.pescoco(-12 * a, 14 * b, 0, -6 * b, 12 * b, 12 * b); p.boca(22 * max(0, b)); p.vela(.3 * a, 5 * b); p.cauda(10 * a, -18 * b); return p
    def death(self, t):
        """Os joelhos da frente cedem, depois os de trás; a barriga bate, a cabeça cai de queixo, as patas escorregam para os lados e a vela tomba devagar, apagando-se."""
        p = Pose(self); f = suave((t - .1) / .5); g = suave((t - .32) / .5); s = suave((t - .15) / .8); i = baque(t, .8, 1.0) * (t > .8); h = K(t, (0, 0), (.16, 1), (.45, .5), (.7, 0)); n = K(t, (.3, 0), (.9, 1.08), (1.08, .93), (1.25, 1)); v = K(t, (.5, 0), (1.3, .5), (2.1, 1.04), (2.4, 1)); w = math.sin(t * 2 * math.pi * 6) * morro(t, 1.45, 1.8)
        p.corpo(5 * h - 5.5 * (f - g), 0, 3 * h + 2.0 * g, -10.0 * (.5 * f + .5 * g) + .5 * abs(i)); p.peito(-2 * f); p.pescoco(13 * h - 12 * n, 8 * h + 6 * n, 0, 8 * h + 17.5 * n, 9 * n, 4.0 * n + 2 * i); p.boca(K(t, (0, 0), (.14, 30), (.5, 22), (.85, 5), (.95, 9), (1.4, 3), (2.4, 2))); p.quadril(1.5 * g)
        p.cauda(31 * g + 14 * h + 2.5 * i, 34 * g + 20 * h, None); p.soma("rabo1", -6 * g); p.soma("rabo4", -2 * w, -9 * w); p.vela(.12 * h + .86 * v, -16 * v, t, 3 * (1 - v), 0)
        for l in PATAS: fr = l[0] == "f"; e = f if fr else g; p.pe(l, (6.8 * s * e, 0, (-3.0 if fr else 2.0) * s * e), None, 0); p.polo[l] = (1.2 * e, 1.5 * e, 0)
        if t > 1.2: p.fechados.add("palpebra")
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
