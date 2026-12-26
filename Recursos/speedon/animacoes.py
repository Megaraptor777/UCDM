"""
As animações do Speedon. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

Ele corre só com as pernas: cada pé tem um alvo, resolvido por cinemática inversa, e enquanto carrega o corpo fica preso no chão. `walk` e `run` são tocadas
pela distância percorrida (`passada`, unidades por volta). As de SOMADAS mexem só no corpo, no pescoço, na cauda e nas plumas: o jogo as soma ao que as pernas
estiverem fazendo, e por isso ele morde sem parar de correr. A pose parada é a da imagem, com as plumas eriçadas; `calm` é o quanto elas baixam. Os tempos são
os do SpeedonEntity (20 ticks = 1 s): a boca fecha em 0,5 s.
"""
import math
import numpy as np
from modelo import LADO, PERNA, Modelo, euler, p as ponto, rot, uni
LADOS = ("_e", "_d"); SOMADAS = ("bite", "calm")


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


PE0 = ponto(*PERNA[3], LADO["perna"])
class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.alvo = {l: [PE0.copy(), 0.0, 0.0, 0.0] for l in LADOS}; self.polo = (0, .25, -1.0)          # para onde o joelho aponta; e: junta do pé, giro do pé, giro do metatarso, preso ao corpo
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("bacia", x, y, z, px, py, pz)
    def pescoco(self, x=0, cabeca=0, y=0, z=0):
        """Curva o pescoço (`x`, repartido) e a cabeça; `y` e `z` vão até o focinho."""
        self.soma("pescoco1", x * .5, y * .35, z * .3); self.soma("pescoco2", x * .5, y * .35, z * .3); return self.soma("cabeca", cabeca, y * .3, z * .4)
    def boca(self, a): """0 = como na imagem, entreaberta; -7 = fechada."""; return self.soma("queixo", -a)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, atraso=.11):
        """x+ levanta a ponta; com `fase`, uma onda corre da raiz para a ponta."""
        for i, k in enumerate((.8, 1.0, 1.1, 1.1)): self.soma(f"cauda{i + 1}", -x * k / 4, y * k / 4); fase is None or self.soma(f"cauda{i + 1}", 0, onda_y * k / 4 * onda(fase, atraso * (i + 1)))
        return self
    def braco(self, l, x=0, cot=0, mao=0, abre=0): s = sinal(l); self.soma("braco" + l, x, 0, s * abre); self.soma("antebraco" + l, cot); return self.soma("mao" + l, mao)
    def bracos(self, *a, **k): [self.braco(l, *a, **k) for l in LADOS]; return self
    def pe(self, l, d=(0, 0, 0), giro=0.0, tarso=0.0, preso=None):
        """`d`: quanto o pé sai do lugar (para fora, para cima, para trás); `giro` negativo ergue o calcanhar; `preso`: 0 no chão, 1 no corpo."""
        a = self.alvo[l]; a[0] = a[0] + np.array(d, float); a[1] += giro; a[2] += tarso; a[3] = a[3] if preso is None else preso; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def tamanho(self, o): return np.ones(3)
    def escondidos(self): return {o for o in self.b.m.PIVO if o.startswith("arco_") and "_b" in o[-4:]}
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 2.0)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def baixo(self, l): return min(V[1] + (self.b.CANTOS[o] @ A[1]).min() for o in ("pe" + l, "dedos" + l) for A, V in (self.mundo(o),))
    def resolve(self):
        P = self.b.m.PIVO
        for l, (pos, g, gt, w) in self.alvo.items():
            lado = np.array([sinal(l), 1, 1]); A, V = self.mundo("bacia"); C = P["bacia"]; o1, o2, o3 = "coxa" + l, "perna" + l, "tarso" + l; q0 = P[o3] - P["pe" + l]
            alvo = pos * lado; M = rot(g, 0, 0); q = rot(gt, 0, 0) @ q0; polo = np.array(self.polo, float)
            if w > 0: alvo, polo = alvo * (1 - w) + (V + A @ (alvo - C)) * w, uni(polo * (1 - w) + (A @ polo) * w); M = A @ M if w > .5 else M; q = uni(q * (1 - w) + (A @ q) * w) * np.linalg.norm(q)
            a, b = P[o2] - P[o1], P[o3] - P[o1]; n0 = np.cross(uni(a - b * (a @ b) / (b @ b)), uni(b)); h0 = P["pe" + l][1]; ergue = max(0.0, min(1.0, 1 - (pos[1] - h0) / 5)) * (1 - w); self.setdefault("dedos" + l, [0.0] * 6)[0] = min(62, max(0, -g)) * ergue
            for _ in range(5):          # nada entra no chão; e se a perna não alcança, o metatarso se endireita
                R = self.membro(o1, o2, o3, alvo + q, polo, n0); S = quadro(-q, (1, 0, 0)) @ quadro(-q0, (1, 0, 0)).T; self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ S); self.setdefault("pe" + l, [0.0] * 6)[:3] = euler(S.T @ M); y = self.baixo(l)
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
        self.AW, self.DW, self.AR, self.DR = 7.5, .60, 16.5, .28; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), bite=(self.bite, .9, "once"), calm=(self.calm, 1.0, "loop"), flinch=(self.flinch, .5, "once"), death=(self.death, 1.5, "hold"))
    def pose(self, n, t):
        if n == "flinch": self.chao = False; p = self.idle(0).resolve(); [p.soma(o, *v) for o, v in self.flinch(t).items()]; return p
        p = self.LISTA[n][0](t)
        if n in SOMADAS: return p
        self.chao = True; return p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre o que ele estaria fazendo."""
        if n not in SOMADAS and n != "calm_idle": return self.pose(n, t)
        p = self.run(t * 3) if n == "bite" else self.idle(t); q = self.LISTA["calm" if n == "calm_idle" else n][0](t); [p.soma(o, *v) for o, v in q.items()]; self.chao = True; return p.resolve()

    def idle(self, t):
        """Inquieto: respira depressa, vira a cabeça aos trancos, como ave, e a cauda balança."""
        p = Pose(self); f = t / 6; r = onda(3 * f); olha = L(t, (.8, 0), (.95, 1), (2.1, 1), (2.25, .35), (2.9, .35), (3.05, 0)) - L(t, (3.8, 0), (3.95, 1), (5.0, 1), (5.2, 0)); inclina = L(t, (1.3, 0), (1.42, 1), (1.95, 1), (2.1, 0)) - L(t, (4.2, 0), (4.32, 1), (4.85, 1), (5.0, 0))
        p.corpo(.8 * r, 0, .5 * onda(f), .25 * r, 0, .25 * onda(f)); p.soma("torax", .6 * r); p.pescoco(1.8 * onda(3 * f, .12), -1.4 * onda(3 * f, .16), 26 * olha, 9 * inclina); p.boca(-5 + 2 * onda(3 * f, .15)); p.cauda(1.5 * r, 0, 2 * f, 22)
        for l, d in (("_d", 0), ("_e", .13)): p.braco(l, 2.5 * onda(3 * f, d), 3 * onda(3 * f, .1 + d), 5 * onda(3 * f, .2 + d) + 16 * morro(t - d, 2.2, 2.9))
        return p

    def passo(self, p, l, f, A, dur, alto, bico, z0=0.0):
        """Um pé na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo, no ar volta dobrado por cima e se estica para pisar."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = suave((u - .55) / .45); p.pe(l, (0, 1.5 * s, z + z0), 7 * max(0, 1 - 4 * u) - bico * .7 * s, -12 + 26 * (1 - u) - bico * .32 * s); return
        u = (f - dur) / (1 - dur); v = 2 * A / dur * (1 - dur) * .55; z = A * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) - A * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
        p.pe(l, (0, alto * math.sin(math.pi * u ** .8) + 1.5 * (1 - u) ** 3, z + z0), float(K(u, (0, -bico * .7), (.3, -bico), (.7, -bico * .3), (.9, 12), (1, 7))), float(K(u, (0, -12 - bico * .32), (.3, -bico * .8), (.65, -bico * .25), (.9, 16), (1, 14))))
    def walk(self, t):
        """Anda leve, com a cabeça indo à frente a cada passo, como ave."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, f + d, self.AW, self.DW, 4.2, 44, -.6)
        a, b = onda(f, .05), onda(2 * f, .1); p.corpo(-1 + 1.0 * b, 3.5 * a, 1.8 * a, -1.0 + .6 * b, 0, .7 * a); p.soma("torax", -.8 * b, -6 * a, -2.0 * a); p.pescoco(-3 + 5 * onda(2 * f, .3), 2 - 4 * onda(2 * f, .34), 2.5 * a); p.boca(-5 + b); p.cauda(1 + 1.5 * b, 0, f, 22)
        for l, s in (("_d", 1), ("_e", -1)): p.braco(l, 5 * s * a, 8 + 4 * onda(2 * f, .2), 6 * onda(2 * f, .3))
        return p
    def run(self, t):
        """A corrida de raptor: o corpo baixo e esticado, os braços colados ao peito, os joelhos sobem alto e a cauda, reta, faz o contrapeso."""
        p = Pose(self); f = t
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, l, f + d, self.AR, self.DR, 11.0, 78, -1.5)
        a, o = onda(f, .03), onda(2 * f, .30); p.corpo(-7 + 1.6 * onda(2 * f, .14), 6 * a, 2.6 * a, -3.6 + 1.5 * o); p.soma("torax", 1.4 * onda(2 * f, .25), -9 * a, -2.6 * a); p.pescoco(-26 - 2.6 * onda(2 * f, .3), 29 + 2.0 * onda(2 * f, .34), 3 * a); p.boca(-1 + 3 * onda(2 * f, .2))
        p.cauda(-8 + 5 * onda(2 * f, .4), 0, f, 16, .09); p.bracos(-22 + 2.5 * onda(2 * f, .25), 40 + 4 * onda(2 * f, .32), 18, 0); return p

    def bite(self, t):
        """Sem parar de correr: arma o pescoço para trás abrindo a boca, dispara a cabeça e a boca fecha em 0,5 s; sacode uma vez e se apruma."""
        p = Somada(self); a = K(t, (0, 0), (.32, 1), (.42, .85), (.5, 0), (.9, 0)); b = K(t, (.4, 0), (.5, 1), (.62, .8), (.9, 0)); sac = math.sin((t - .5) * 30) * morro(t, .5, .84)
        p.corpo(3 * a - 3 * b, 1.5 * sac); p.pescoco(30 * a - 22 * b, -12 * a + 17 * b, 9 * sac, 8 * b * (1 - morro(t, .5, .84)) + 9 * sac); p.boca(float(K(t, (0, 0), (.3, 24), (.42, 40), (.5, -7), (.72, -7), (.9, 0)))); p.cauda(10 * a - 5 * b, -7 * sac); p.bracos(8 * a + 10 * b, -8 * a - 10 * b, 14 * b, 5 * b); return p
    def calm(self, t):
        """O que muda nas plumas quando ele está calmo: as cristas se recolhem nas costas e as dos lados se deitam para trás."""
        p = Somada(self); r = onda(t); h = .9 * r
        p.soma("crista", 7 + h, 0, 0, 0, -2.6); p.soma("crista_torax", 5 + h, 0, 0, 0, -6.0); p.soma("crista_bacia", 4 + h, 0, 0, 0, -3.4); [p.soma("arco_dorso_" + k, 0, 0, 0, 0, -5.0) for k in "ab"]; p.soma("crista_cauda1", 4 + h, 0, 0, 0, -2.6); p.soma("crista_cauda2", 4 + h, 0, 0, 0, -2.2); p.soma("pena", 22 + h)
        for l in LADOS: s = sinal(l); p.soma("orelha" + l, 24 + h, -s * 12, 0); p.soma("bochecha" + l, 0, -s * 15, 0); p.soma("leque" + l, 0, 0, -s * 42 - s * h); p.soma("penas" + l, 0, -s * 22, 0); p.soma("calca" + l, 16 + h); p.soma("pluma_braco" + l, 0)
        return p

    def tranco(self, t):
        """Leva o tranco: o corpo é jogado para trás, os pés perdem o chão, o pescoço chicoteia e a cauda estala do outro lado; dura o empurrão inteiro."""
        p = Pose(self); a = K(t, (0, 0), (.09, 1), (.25, .78), (.5, 0)); b = K(t, (0, 0), (.13, 1), (.29, .72), (.5, 0)); p.corpo(9 * a, 0, 7 * a, 1.0 * a, 1.4 * a); p.soma("torax", 5 * a, -6 * a); p.pescoco(14 * b, 11 * b, -24 * b, 14 * b); p.boca(30 * a); p.cauda(14 * b, 30 * b); p.bracos(26 * a, -20 * a, 18 * b, 12 * a)
        for l in LADOS: s = sinal(l); p.pe(l, np.array((.4, 3.0 + 1.6 * s, -3.5 + 3.0 * s)) * a, -26 * a, -10 * a, 1)
        return p
    def flinch(self, t):
        """Só a diferença entre o tranco e ele parado: o jogo a soma ao que ele estiver fazendo, sem salto no primeiro quadro."""
        self.chao = False; p, q = self.tranco(t).resolve(), self.tranco(0).resolve(); r = Somada(self)
        for o, v in p.items(): d = [a - b for a, b in zip(v, q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def death(self, t):
        """Tropeça no próprio passo, cai de peito e derrapa; o corpo tomba de lado, a cauda bate no chão e as plumas murcham."""
        p = Pose(self); a = suave(t / .16); c = min(1.0, max(0.0, (t - .08) / .34)) ** 1.7; i = baque(t, .42); z = min(1.0, max(0.0, (t - .55) / .5)); z = 78 * z * z * (3 - 2 * z); j = baque(t, 1.05, .6); q = suave((t - .9) / .5)
        S, C = math.sin(math.radians(z)), math.cos(math.radians(z)); y0 = self.m.PIVO["bacia"][1]; alto = 8.6 * C + 10.0 * S + 1.0 * abs(i) + .8 * abs(j)          # a altura do quadril deitado: primeiro de barriga, depois de lado
        p.corpo(-13 * a * (1 - c) + (-4 * morro(t, .1, .55) + 1.5 * i) * (1 - S), 0, z, (alto - y0) * c - 1.5 * a * (1 - c), 0, -5.0 * S)
        p.pescoco(-20 * a * (1 - .5 * S) - 6 * i, 30 * a * (1 - q) + 6 * i, 6 * q, -4 * q); p.boca(26 * a * (1 - .4 * q) + 5 * max(0, i)); p.cauda(20 * a * (1 - c) + 6 * i - 5 * c * (1 - S), 12 * S + 10 * j)
        p.braco("_e", (-72 + 8 * S) * a, (-62 + 4 * S) * a, 52 * a, (14 - 12 * S) * a); p.braco("_d", (-72 * (1 - S) - 14 * S) * a, (-62 * (1 - S) + 6 * S) * a, 52 * a * (1 - S), (11 * (1 - S) - 5 * S) * a)          # o de baixo fica preso sob o corpo
        p.polo = (0, .25 - 1.3 * a * (1 - S), -1.0 + .5 * a * (1 - S))
        for l in LADOS:          # de barriga, as pernas se arrastam atrás; de lado, ficam moles à frente da barriga
            u = suave((t - (0 if l == "_d" else .06)) / .3); e = l == "_e"; w = suave((t - .55) / .5); p.pe(l, np.array((1.4, 24.0, 15.0 if e else 18.5)) * u * (1 - w) + np.array((-1.2 if e else -.6, 8.5 if e else 6.0, 7.0 if e else -3.0)) * w, -118 * u * (1 - w) - 24 * w, -74 * u * (1 - w) - 8 * w, u)
        m = suave((t - .5) / .8)
        for o, v in self.calm(0).items(): p.soma(o, *[x * m for x in v])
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
