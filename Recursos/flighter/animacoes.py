"""
As animações do Flighter. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

`hover` (a pose da imagem) e `fly` são uma batida de asas por volta: a velocidade quem dá é o jogo. No chão ele anda de quatro, apoiado nos punhos: `walk` e `run`
andam pela distância percorrida (`passada`, unidades por volta); cada pé e cada punho tem o seu alvo, resolvido por cinemática inversa. O cotovelo e o punho só giram
em torno das suas dobras, então a pele das asas nunca se solta. As de SOMADAS só mexem no peito, no pescoço, na cabeça e nas orelhas: o jogo as soma ao que o corpo
estiver fazendo. Os tempos são os do FlighterEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import T, Modelo, euler, na_cabeca, rot, uni
LADOS = ("_e", "_d"); FECHA = .45          # as presas se cravam
ABRE_ASAS, BATE_ASAS = .4, .6          # o golpe de asas
MORDIDAS = dict(low=((0, 7.5, -25.0), -52), high=((0, 21.5, -27.5), -12))          # onde as presas se cravam e para onde o focinho aponta, com ele em pé no chão
SOMADAS = ("bite_low", "bite_high", "snap", "call", "flinch"); NO_AR = ("hover", "fly", "glide", "aim", "dive", "sleep", "dying")
BOCA = na_cabeca(0, 12.0, 9.5)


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


def meio(a, b, k):
    """Entre dois giros, pelo caminho mais curto."""
    R = rot(*a); D = R.T @ rot(*b); g = math.acos(max(-1.0, min(1.0, (np.trace(D) - 1) / 2)))
    if g > 1e-4: e = np.array((D[2, 1] - D[1, 2], D[0, 2] - D[2, 0], D[1, 0] - D[0, 1])) / (2 * math.sin(g)); W = np.array(((0, -e[2], e[1]), (e[2], 0, -e[0]), (-e[1], e[0], 0))); R = R @ (np.eye(3) + math.sin(g * k) * W + (1 - math.cos(g * k)) * W @ W)
    return [float(v) for v in perto(euler(R), (0, 0, 0))]


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.fechados = set(); self.alvo = {}; self.punho = {}; self.abertas = {}; self.soltas = {}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def ventre(self, x=0, y=0, z=0): return self.soma("ventre", x, y, z)
    def pescoco(self, x=0, y=0, z=0, cab=0, cab_y=0, cab_z=0, curva=0):
        """x+ ergue; y+ vira para a esquerda dele; `curva` dobra o pescoço em S: a base vai para trás e o meio para a frente."""
        self.soma("pescoco1", x * .5 + curva, y * .5, z * .5); self.soma("pescoco2", x * .5 - curva, y * .5, z * .5); return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Quantos graus a boca abre além da imagem (-18 = fechada)."""; return self.soma("mandibula", -a)
    def orelhas(self, tras=0, fora=0): [self.soma("orelha" + l, tras, 0, -sinal(l) * fora) for l in LADOS]; return self
    def cauda(self, x=0, y=0, fase=None, onda_x=0, onda_y=0):
        """x+ levanta a ponta."""
        for i, k in enumerate((.8, 1.0, 1.2)): f = lambda d: 0 if fase is None else onda(fase, .1 * (i + 1) + d); self.soma(f"cauda{i + 1}", -(x + onda_x * f(0)) * k / 3, (y + onda_y * f(0)) * k / 3)
        return self
    def asa(self, l, bate=0, sobe=0, cot=0, pun=0, torce=0):
        """`bate`: a asa toda, para a barriga (+) ou para as costas (-); `cot` e `pun` dobram o cotovelo e o punho no mesmo sentido; `sobe` ergue o braço para a cabeça; `torce` vira a borda da frente."""
        s = sinal(l); self.soma("asa1" + l, torce, s * bate, s * sobe); self.soma("asa2" + l, 0, s * cot); return self.soma("asa3" + l, 0, s * pun)
    def asas(self, *a, **k): [self.asa(l, *a, **k) for l in LADOS]; return self
    def perna(self, l, coxa=0, canela=0, pe=0, dedos=0, fora=0):
        """Sem alvo: x+ leva o que pende para a frente."""
        self.soma("coxa" + l, coxa, 0, sinal(l) * fora); self.soma("canela" + l, canela); self.soma("pe" + l, pe); [self.soma(f"dedo{i}{l}", dedos) for i in (0, 1)]; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); g = self.b.m.GIRO[o]; return A @ rot(v[0] + g[0], v[1] + g[1], v[2] + g[2]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def orienta(self, o, x, y=0, z=0, peso=1.0):
        """Vira um osso para um giro do mundo (inclina, depois vira e tomba), seja qual for o do pai."""
        A = self.mundo(self.b.m.PAI[o])[0]; R = rot(0, y, 0) @ rot(x, 0, z); v = self.setdefault(o, [0.0] * 6); antes = np.array(v[:3]); novo = np.array(perto(euler(A.T @ R), (0, 0, 0))); v[:3] = [float(k) for k in antes + (novo - antes) * peso]; return self
    def ponto(self, o, p): """`p`: um ponto do modelo como está na imagem."""; R, V = self.mundo(o); return V + R @ (self.b.dentro(p) - self.b.m.PIVO[o])
    def tamanho(self, o): return np.array((1.09, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o FlighterRenderer
    def pe(self, l, d, dedos=30, chao=1.0): """O pé no chão: `d` é onde fica o tornozelo (para fora, para cima, para trás)."""; self.alvo[l] = (np.array(d, float), dedos, chao); return self
    def mao(self, l, d, fecha=-158, polo=(.55, 1.0, .2)): """O punho no chão: `d` é onde ele fica; `polo`, para onde aponta o cotovelo; a mão se dobra `fecha` graus por fora do antebraço."""; self.punho[l] = (np.array(d, float), fecha, np.array(polo, float)); return self
    def abre(self, l, peso, bate=0, sobe=0, cot=0, pun=0, torce=0): """Da asa apoiada no chão (peso 0) para a asa no ar (peso 1), com os ângulos de `asa`."""; self.abertas[l] = (peso, bate, sobe, cot, pun, torce); return self
    def solta(self, l, peso, coxa=0, canela=0, pe=0, dedos=0, fora=0): """A perna, do pé no chão (peso 0) para os ângulos de `perna` (peso 1)."""; self.soltas[l] = (peso, dict(coxa=(coxa, 0, sinal(l) * fora), canela=(canela, 0, 0), pe=(pe, 0, 0), dedo0=(dedos, 0, 0), dedo1=(dedos, 0, 0))); return self
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + .4)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def braco(self, l, alvo, fecha, polo):
        """O punho em `alvo`: o cotovelo só gira na sua dobra (o y dele) e o ombro faz o resto."""
        P = self.b.m.PIVO; s = sinal(l); o1, o2, o3 = ("asa1" + l, "asa2" + l, "asa3" + l); a, b = P[o2] - P[o1], P[o3] - P[o2]; A = self.mundo("peito")[0]; q = self.mundo(o1)[1]; d = alvo - q; D = np.linalg.norm(d); lo, hi = 0.0, 170.0
        for _ in range(26): g = (lo + hi) / 2; lo, hi = (g, hi) if np.linalg.norm(a + rot(0, s * g, 0) @ b) > D else (lo, g)
        v = a + rot(0, s * lo, 0) @ b; M = lambda u, e: np.stack([uni(u), uni(e - uni(u) * (e @ uni(u))), np.cross(uni(u), uni(e - uni(u) * (e @ uni(u))))], 1); R = M(d, polo * (s, 1, 1)) @ M(v, a).T
        self.setdefault(o1, [0.0] * 6)[:3] = [float(k) for k in perto(euler(A.T @ R), (0, -s * 40, 0))]; self.setdefault(o2, [0.0] * 6)[:3] = [0.0, s * lo, 0.0]; self.setdefault(o3, [0.0] * 6)[:3] = [0.0, s * fecha, 0.0]
    def resolve(self):
        P = self.b.m.PIVO
        for l, (d, dedos, chao) in self.alvo.items():
            s = sinal(l); alvo = d * (s, 1, 1); o1, o2, o3 = "coxa" + l, "canela" + l, "pe" + l; a, b = P[o2] - P[o1], P[o3] - P[o2]; n0 = np.cross(uni(a), uni(b)); n0 = uni(n0) * np.sign(n0[0])          # o joelho dobra para a frente
            for _ in range(4):
                R = self.membro(o1, o2, o3, alvo, np.array((0, .3, -1.0)), np.cross(np.array((0, .3, -1.0)), (0, -1.0, 0)) * 0 + (n0 if n0[0] < 0 else -n0)); self.orienta(o3, 0, -s * 8); [self.setdefault(f"dedo{i}{l}", [0.0] * 6).__setitem__(slice(0, 3), [dedos, 0.0, 0.0]) for i in (0, 1)]
                y = min((V[1] + (self.b.CANTOS[o] @ B[1]).min()) for o in (f"dedo0{l}", f"dedo1{l}") for B, V in (self.mundo(o),))
                if chao < .5 or abs(y) < .03: break
                alvo = alvo - (0, y, 0)
        for l, (d, fecha, polo) in self.punho.items(): self.braco(l, d * (sinal(l), 1, 1), fecha, polo)
        for l, (k, bate, sobe, cot, pun, torce) in self.abertas.items():
            s = sinal(l); k = min(1.0, max(0.0, k)); a, b, c = ("asa1" + l, "asa2" + l, "asa3" + l); self[a][:3] = meio(self[a][:3], (torce, s * bate, s * sobe), k); self[b][1] += (s * cot - self[b][1]) * k; self[c][1] += (s * pun - self[c][1]) * k
        for l, (k, v) in self.soltas.items():
            for o, a in v.items(): self[o + l][:3] = meio(self[o + l][:3], a, min(1.0, max(0.0, k)))
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        self.m = m; P = m.PIVO; self.CANTOS = {}; self.V = P["corpo"]; self.DESVIRA = rot(T, 0, 0)
        for c in m.cubos: self.CANTOS.setdefault(c["osso"], []).append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}; self.bote = {k: self.alcanca(*v) for k, v in MORDIDAS.items()}
        self.AW, self.DW, self.AR, self.DR = 4.4, .64, 7.6, .46; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR)
        self.LISTA = dict(hover=(self.hover, 1.0, "loop"), fly=(self.fly, 1.0, "loop"), glide=(self.glide, 4.0, "loop"), aim=(self.aim, .7, "hold"), dive=(self.dive, 1.0, "loop"), sleep=(self.sleep, 5.0, "loop"), stand=(self.stand, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"),
                          land=(self.land, .7, "once"), takeoff=(self.takeoff, .8, "once"), slam=(self.slam, 1.3, "once"), dying=(self.dying, 1.0, "loop"), dead=(self.dead, 1.6, "hold"),
                          bite_low=(lambda t: self.bite(t, "low"), 1.2, "once"), bite_high=(lambda t: self.bite(t, "high"), 1.2, "once"), snap=(self.snap, .6, "once"), call=(self.call, 1.3, "once"), flinch=(self.flinch, .5, "once"), worn=(self.worn, 1.0, "hold"))
    def dentro(self, p): return self.V + self.DESVIRA @ (np.array(p, float) - self.V)
    def pose(self, n, t): p = self.LISTA[n][0](t); return p if n in SOMADAS else p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado no chão (`snap`, mergulhando)."""
        if n not in SOMADAS: return self.pose(n, t)
        p = (self.dive if n == "snap" else self.stand)(t); p.resolve(); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; return p
    def alcanca(self, alvo, mira):
        """Quanto dobram (peito, pescoço, cabeça), sobre ele parado no chão, para as presas chegarem a `alvo` com o focinho a `mira` graus."""
        from scipy.optimize import least_squares
        Os = ("pescoco1", "pescoco2", "cabeca"); base = self.stand(0).resolve(); F0 = rot(-3.5, 0, 0) @ np.array((0, 0, -1.0))
        def erro(v):
            p = Pose(self); p.update({k: list(x) for k, x in base.items()}); [p.soma(o, a) for o, a in zip(Os, v)]; q = p.ponto("cabeca", BOCA) - alvo; F = p.mundo("cabeca")[0] @ self.DESVIRA @ F0; m = math.radians(mira); return [*(q[1:] * 3), *((F[1:] - (math.sin(m), -math.cos(m))) * 18), *(v * .08)]
        r = least_squares(erro, [-20, -20, 5], bounds=([-85, -85, -90], [45, 45, 70])); return [round(float(x), 2) for x in r.x]

    # --- no ar ---
    def bater(self, p, f, forca, abre=0, dobra=26, sobe=9, torce=8):
        """Uma batida: a asa toda desce esticada e volta com o cotovelo e o punho dobrados, cada junta um pouco depois da outra."""
        b = onda(f); volta = max(0.0, onda(f, .27)) ** 1.3; p.asas(abre + forca * b, sobe * onda(f, .18) - 3, -dobra * volta + 9 * onda(f, .12), -dobra * .9 * max(0.0, onda(f, .36)) ** 1.3 + 13 * onda(f, .22), torce * onda(f, .3)); return b
    def hover(self, t):
        """Parado no ar, na pose da imagem: o corpo sobe a cada batida, as pernas pendem e a cabeça quase não sai do lugar."""
        p = Pose(self); self.bater(p, t, 44, 4); c = onda(t, .42); p.corpo(1.6 * onda(t, .3), 0, 0, 1.5 * c, -.4 * onda(t, .2)); p.peito(1.5 * onda(t, .15)); p.ventre(-3 * onda(t, .3)); p.pescoco(-1.5 * onda(t, .3), 0, 0, -1.6 * onda(t, .38), 0, 0, 1.2 * c); p.boca(-10 + 2 * onda(t, .5)); p.cauda(-4, 0, t, 14); p.orelhas(2.5 * onda(t, .3), 1.5 * onda(t, .4))
        for l, d in (("_e", 0), ("_d", .07)): p.perna(l, -4 + 5 * onda(t, .5 + d), 5 + 6 * onda(t, .58 + d), 4 * onda(t, .66 + d), -10)
        return p
    def fly(self, t):
        """Em frente: o corpo deitado, o pescoço esticado, as pernas recolhidas para trás; as asas batem de cima a baixo."""
        p = Pose(self); self.bater(p, t, 47, -3, 34, 10, 10); c = onda(t, .42); p.corpo(-50 + 2 * onda(t, .3), 0, 0, 1.7 * c); p.peito(2 * onda(t, .12)); p.ventre(-2 - 3 * onda(t, .3)); p.pescoco(-9 - 2 * onda(t, .3), 0, 0, 58 - 1.5 * onda(t, .36), 0, 0, 6); p.boca(-15 + 1.5 * onda(t, .5)); p.cauda(-22, 0, t, 12); p.orelhas(-17 + 2 * onda(t, .3))
        for l, d in (("_e", 0), ("_d", .07)): p.perna(l, -52 + 3 * onda(t, .5 + d), -14 + 4 * onda(t, .58 + d), -26, -42)
        return p
    def glide(self, t):
        """Plana: as asas esticadas em V raso, tremendo de leve nas pontas."""
        p = Pose(self); f = t / 4; a = onda(f); q = onda(9 * f) * .8; p.corpo(-50 + 1.5 * a, 0, 1.5 * onda(f, .2), .8 * onda(f, .1)); p.ventre(-2); p.pescoco(-8 + a, 3 * onda(f, .3), 0, 57 - a, 3 * onda(f, .35), 0, 6); p.boca(-16); p.cauda(-22 + 3 * a, 5 * onda(f, .4)); p.orelhas(-17 + q)
        for l, d in (("_e", 0), ("_d", .3)): p.asa(l, -9 + 2.5 * onda(2 * f, d), 4, 3 + 1.2 * q, 7 + 2 * onda(5 * f, d) + q, 4); p.perna(l, -52 + 2 * a, -14, -26, -42)
        return p
    def aim(self, t):
        """Vai mergulhar: para no ar, ergue o peito, joga as asas para trás e para cima, escancara a boca; a cabeça mira."""
        p = Pose(self); a = K(t, (0, 0), (.28, .9), (.5, 1), (.7, 1.05)); q = math.sin(t * 60) * morro(t, .3, .75) * .7; p.corpo(9 * a, 0, 0, 2.5 * a + 1.2 * morro(t, 0, .4)); p.peito(6 * a); p.ventre(-8 * a); p.pescoco(16 * a, 0, 0, -36 * a + q, 0, 0, 14 * a); p.boca(-10 + 34 * a + q); p.orelhas(-12 * a); p.cauda(10 * a)
        p.asas(4 - 58 * a, 6 * a, -8 * a, -22 * a + 1.5 * q, 6 * a); [p.perna(l, 16 * a, 14 * a, 6 * a, 34 * a, 3 * a) for l in LADOS]; return p
    def dive(self, t):
        """O rasante: reto como uma flecha (o jogo o inclina), as asas fechadas para trás em M, as garras dos pés e a boca abertas."""
        p = Pose(self); q = onda(5 * t); p.corpo(-58 + .4 * q); p.peito(-2); p.pescoco(-12, 0, 0, 68 + .5 * q, 0, 0, 4); p.boca(24 + q); p.orelhas(-26 + 1.5 * q); p.cauda(-28 + 2 * q); p.asas(-24 + .8 * q, -52, 6, -10 + 2.4 * q, 0); [p.perna(l, -36, -8, -14, 26) for l in LADOS]; return p
    def sleep(self, t):
        """Pendurado pelos pés, de cabeça para baixo e embrulhado nas asas, uma por cima da outra; respira devagar e às vezes uma orelha se mexe."""
        p = Pose(self); f = t / 5; r = onda(f); p.corpo(207.5, 0, .9 * onda(f, .3), 9.6 - .25 * r, -5.2); p.peito(1.4 * r); p.ventre(-1.0 * r); p.pescoco(-8 + 1.2 * r, 0, 0, -8 + 1.5 * onda(f, .1), 0, 0, -4); p.boca(-18); p.orelhas(4 + 9 * morro(f, .55, .61) - 7 * morro(f, .62, .68)); p.cauda(-52); p.fechados.add("palpebra")
        for l, d in (("_e", 0), ("_d", 1)): p.asa(l, 88 + 1.2 * r + 3 * d, 4, 92 - 6 * d, 58 - 8 * d, 0); p.perna(l, -24, 4, 21, -30)
        return p

    # --- no chão ---
    PE = (5.2, 0, 13.6); MAO = (11.4, 2.9, -4.4)
    def chao(self, p, x=0, y=0, z=0, py=0, cab=0, curva=0): """De quatro: o peito erguido sobre os punhos, a barriga perto do chão, a cabeça em pé."""; p.corpo(-40 + x, y, z, -8.6 + py, 0); return p.pescoco(17 - x * .5, 0, 0, 25 - x * .5 + cab, 0, 0, curva).cauda(-13)
    def stand(self, t):
        p = Pose(self); f = t / 6; r = onda(2 * f); self.chao(p, .8 * r, 0, .7 * onda(f), .3 * r, 0, 2 + 1.5 * r); p.peito(1.0 * r); p.pescoco(1.5 * onda(2 * f, .2), 5 * onda(f, .1), 0, -1.5 * onda(2 * f, .3), 7 * onda(f, .2), 3 * onda(f, .4)); p.boca(-15 + 2 * onda(2 * f, .3)); p.orelhas(3 * onda(2 * f, .2)); p.cauda(0, 8 * onda(f, .3), f, 2, 0)
        for l, d in (("_e", 0), ("_d", .5)): p.pe(l, self.PE); p.mao(l, self.MAO, -157 + 2.0 * onda(2 * f, d))
        return p
    def passo(self, f, A, dur, alto):
        f %= 1
        if f < dur: return 1 - 2 * f / dur, 0.0
        u = (f - dur) / (1 - dur); return -math.cos(math.pi * u), alto * math.sin(math.pi * u ** .85)
    def walk(self, t):
        """De quatro como um morcego: pé, punho do mesmo lado, e o outro lado; os ombros sobem e descem com cada punho."""
        p = Pose(self); a, b = onda(t, .1), onda(2 * t, .1); self.chao(p, -2 + 1.2 * b, 3.5 * a, 4.0 * a, .5 * b, 0, 3 + 2 * onda(2 * t, .2)); p.peito(0, -3 * a, -1.5 * a); p.pescoco(-2.0 * onda(2 * t, .25), -2 * a, 0, 1.5 * onda(2 * t, .3), 2 * a, -2.5 * a); p.boca(-14 + 1.5 * b); p.orelhas(3 * onda(2 * t, .3)); p.cauda(0, 0, t, 3, 12)
        for l, d in (("_d", 0), ("_e", .5)):
            k, y = self.passo(t + d, self.AW, self.DW, 2.6); p.pe(l, np.array(self.PE) + (0, y, -self.AW * k), 30 - 9 * y); k, y = self.passo(t + d - .24, self.AW, self.DW, 3.0); p.mao(l, np.array(self.MAO) + (.7 * y, y, -self.AW * k), -157 + 4 * y)
        return p
    def run(self, t):
        """O galope do morcego: os punhos puxam quase juntos, o corpo salta por cima deles e os pés caem adiante."""
        p = Pose(self); a, b = onda(t, .05), onda(t, .3); self.chao(p, -5 + 9 * a, 0, 2 * onda(t, .2), 1.0 + 1.7 * b, 0, 6 + 5 * onda(t, .2)); p.peito(3 * onda(t, .15)); p.ventre(-6 * onda(t, .25)); p.pescoco(-8 - 5 * onda(t, .18), 0, 0, 6 - 3 * a, 0, 0); p.boca(4 + 3 * b); p.orelhas(-14 + 4 * b); p.cauda(-3, 0, t, 16, 0)
        for l, d in (("_d", 0), ("_e", .09)):
            k, y = self.passo(t + d + .5, self.AR, self.DR, 4.6); p.pe(l, np.array(self.PE) + (0, y, -1.0 - self.AR * k), 30 - 7 * y); k, y = self.passo(t + d, self.AR, self.DR, 5.0); p.mao(l, np.array(self.MAO) + (.9 * y, y, 1.2 - self.AR * k), -157 + 5 * y)
        return p
    def land(self, t):
        """Toca o chão com os pés e cai sobre os punhos, as asas se fecham com um estalo e o corpo cede."""
        p = Pose(self); a = K(t, (0, 1), (.12, .85), (.3, 0), (.7, 0)); b = K(t, (.1, 0), (.28, 1), (.42, .5), (.56, -.12), (.7, 0)); self.chao(p, 34 * a - 5 * b, 0, 0, 7.5 * a - 2.6 * b, 0, 5 * b); p.pescoco(-12 * b, 0, 0, 8 * b); p.boca(-15 + 14 * a); p.orelhas(-10 * a + 8 * b); p.cauda(14 * a - 8 * b)
        for l in LADOS: p.pe(l, np.array(self.PE) + (0, 3.5 * max(0, a - .5), -5.0 * a)); p.mao(l, np.array(self.MAO) + (1.2 * b, 0, -.6 * b), -157 + 6 * b); p.abre(l, suave(a * 1.05), 34 - 60 * suave((a - .8) / .2), 0, 14, 16)
        return p
    def takeoff(self, t):
        """Encolhe-se sobre os punhos, empurra o chão com eles e salta já abrindo as asas."""
        p = Pose(self); a = K(t, (0, 0), (.22, 1), (.36, .1), (.42, 0), (.8, 0)); b = K(t, (.24, 0), (.44, .75), (.62, 1), (.8, 1)); self.chao(p, -7 * a + 37 * b, 0, 0, -3.4 * a + 8.6 * b, 0, 9 * a); p.pescoco(-9 * a, 0, 0, 8 * a - 6 * b); p.boca(-15 + 16 * b); p.orelhas(-12 * a)
        for l in LADOS: p.pe(l, np.array(self.PE) + (0, 6.5 * b, -5.0 * b), 30 - 30 * b, 0 if b > .12 else 1); p.mao(l, np.array(self.MAO) + (1.4 * a, 0, -1.0 * a), -157 - 6 * a); p.abre(l, suave(b * 1.3), -44 + 88 * suave((t - .5) / .3), 6, -14 + 30 * suave((t - .54) / .26), -20 + 40 * suave((t - .56) / .24))
        return p
    def slam(self, t):
        """Ergue-se nos pés, abre as duas asas para trás e as fecha na frente com um estalo, inclinando-se sobre a presa; depois volta a cair sobre os punhos."""
        p = Pose(self); a = K(t, (0, 0), (.24, .85), (ABRE_ASAS, 1.05), (.5, .9), (BATE_ASAS, 0), (1.3, 0)); b = K(t, (ABRE_ASAS + .04, 0), (.54, .7), (BATE_ASAS, 1), (.7, 1.08), (.86, .8), (1.02, .2), (1.12, 0), (1.3, 0)); s = suave(t / .24) * (1 - suave((t - .92) / .3)); c = morro(t, 1.0, 1.3)
        self.chao(p, 34 * s + 7 * a + 2 * b, 0, 0, 6.6 * s + .6 * b - 1.4 * c, 0, 4 * a); p.peito(7 * a - 8 * b); p.pescoco(6 * a - 24 * b, 0, 0, -20 * s - 6 * a + 14 * b); p.boca(-15 + 30 * a + 26 * b); p.orelhas(-14 * s); p.cauda(-10 * s + 8 * a - 6 * b)
        for l in LADOS:
            p.pe(l, np.array(self.PE) + (.3 * s, 0, -4.4 * s)); p.mao(l, self.MAO); p.abre(l, s, -8 - 54 * a + 72 * b, 8 * a + 74 * b, -8 * a + 22 * b, -20 * a + 34 * b, 6 * a)
        return p

    # --- por cima do que o corpo faz ---
    def bite(self, t, onde):
        """A cabeça recua de boca escancarada; o pescoço dispara e as presas se cravam em 0,45 s; ele suga em três puxões, com as orelhas para trás, e solta."""
        p = Somada(self); v = self.bote[onde]; a = K(t, (0, 0), (.22, 1), (.32, 1.05), (.42, .05), (.5, 0), (1.2, 0)); b = K(t, (.3, 0), (.39, .7), (FECHA, 1), (.52, 1.03), (.9, .97), (1.04, .4), (1.2, 0)); g = math.sin((t - .5) * 2 * math.pi * 6) * morro(t, .5, .92)
        p.peito(5 * a - 3 * b); p.pescoco(12 * a, 0, 0, -20 * a + 3.5 * g, 0, 1.5 * g, 12 * a); [p.soma(n, k * b) for n, k in zip(("pescoco1", "pescoco2", "cabeca"), v)]; p.soma("pescoco1", 2.0 * g)
        p.boca(K(t, (0, 0), (.2, 34), (.34, 46), (.41, 42), (FECHA, 8), (.9, 6), (.98, 24), (1.2, 0)) + 2.5 * g); p.orelhas(-22 * a - 26 * b); return p
    def snap(self, t):
        """No rasante, ao passar: as presas se cravam e a cabeça é puxada para trás com a presa."""
        p = Somada(self); a = K(t, (0, 0), (.08, 1), (.22, .6), (.6, 0)); g = math.sin(t * 40) * morro(t, .06, .36); p.pescoco(-13 * a, 0, 0, -20 * a + 5 * g, 0, 6 * g); p.boca(-30 * a); return p
    def call(self, t):
        """O rosnado: ergue a cabeça, abre a boca com um tremor e gira as orelhas para a frente."""
        p = Somada(self); a = L(t, (0, 0), (.3, 1), (.9, 1), (1.3, 0)); q = math.sin(t * 2 * math.pi * 9) * morro(t, .22, 1.0); p.peito(3 * a); p.pescoco(9 * a + .4 * q, 0, 0, 3 * a + .8 * q, 0, q, 5 * a); p.boca(26 * a + 1.5 * q); return p.orelhas(9 * a + 1.5 * q, 6 * a)
    def flinch(self, t):
        """Leva o tranco: o peito cede, a cabeça é jogada para o lado e as orelhas se abaixam."""
        p = Somada(self); a = K(t, (0, 0), (.08, 1), (.22, .65), (.5, 0)); b = K(t, (0, 0), (.06, 1), (.17, .6), (.32, -.14), (.5, 0)); p.peito(6 * a, -5 * a, 4 * a); p.ventre(-8 * a, 5 * a); p.pescoco(11 * b, 14 * b, 0, 9 * b, 10 * b, 14 * b, 6 * b); p.boca(26 * max(0, b)); p.cauda(8 * a, 12 * a); return p.orelhas(-24 * a, -4 * a)

    # --- a morte ---
    def worn(self, t):
        """As Asas de Flighter nas costas de alguém: no começo, fechadas; no fim, abertas para planar. Só as asas são desenhadas."""
        p = Pose(self); k = lambda a, b: K(t, (0, a), (1, b)); return p.asas(k(14, -8), k(-14, 4), k(-174, 4), k(162, 6))
    def dying(self, t):
        """Despenca: a cabeça para baixo, as asas moles jogadas para cima pelo vento, tudo a tremer (quem o faz rodar é o jogo)."""
        p = Pose(self); q, r = onda(3 * t), onda(4 * t, .3); p.corpo(-98 + 4 * onda(t), 0, 6 * onda(t, .2)); p.pescoco(22 + 4 * r, 8 * onda(t, .1), 0, 24 + 5 * q, 10 * onda(t, .3), 8 * r); p.boca(18 + 4 * q); p.orelhas(-30 + 6 * r); p.cauda(26, 10 * onda(t, .4), 2 * t, 8)
        for l, d in (("_e", 0), ("_d", .35)): p.asa(l, -52 + 9 * onda(2 * t, d), 20 + 6 * onda(3 * t, d), -14 + 12 * onda(3 * t, d + .1), -30 + 18 * onda(3 * t, d + .2)); p.perna(l, 34 + 8 * onda(2 * t, d), 20, 10, -10)
        return p
    def dead(self, t):
        """Bate no chão de peito, quica uma vez, as asas se espalham no chão e a cabeça tomba por último; um último tremor corre pelas asas."""
        p = Pose(self); c = min(1.0, t / .16) ** 1.6; i = baque(t, .16, 1.0); h = suave((t - .2) / .5); k = baque(t, .7, .7); w = math.sin(t * 2 * math.pi * 7) * morro(t, 1.0, 1.4); s = suave((t - .12) / .4)
        p.corpo(-40 - 23.5 * c - 2 * abs(i), 0, 3 * i * (1 - s) + 2 * s, -8.6 - 5.3 * c + 1.6 * abs(i)); p.ventre(4 * c - 3 * max(0, i)); p.cauda(-13 - 6 * c + 10 * max(0, i) + 4 * c, 16 * s)
        p.pescoco(17 * (1 - c) + 58 * c * (1 - h), 0, 0, 25 * (1 - c) + 32 * c * (1 - h)); [p.orienta(o, x + 4 * max(0, k), y, z, h) for o, x, y, z in (("pescoco1", -89, 14, 0), ("pescoco2", -70, 26, 0), ("cabeca", -29, 34, 6))]; p.boca(K(t, (0, -12), (.16, 26), (.6, 14), (.72, -6), (1.6, -4))); p.orelhas(-20 * s, -8 * s)
        for l, d in (("_e", 0), ("_d", .05)):
            g = suave((t - .08 - d) / .36); p.pe(l, self.PE); p.solta(l, g, -56, -16, -30, -34, 14); q = np.array(self.MAO) * (1 - g) + np.array((21.5, 2.2 + .8 * abs(w) + 5 * morro(t, .08, .5), -6.5)) * g; p.mao(l, q, -157 * (1 - g) + (-34 + 5 * w) * g, np.array((.55, 1.0, .2)) * (1 - g) + np.array((.25, .75, .7)) * g)
        if t > 1.35: p.fechados.add("palpebra")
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
