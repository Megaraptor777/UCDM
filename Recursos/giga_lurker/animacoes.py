"""
As animações do Giga Lurker. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

É pesado: tudo começa devagar, o corpo afunda a cada passo e o que vem depois (pescoço, cabeça, abdômen) chega atrasado. As patas têm cada uma o seu alvo, resolvido
por cinemática inversa, e o pé que carrega o corpo fica preso no chão; elas andam em dois trios. `walk` e `run` correm pela distância percorrida (`passada`, unidades
por volta). As de SOMADAS só mexem no peito, no pescoço, na cabeça, nos braços e no abdômen: o jogo as soma ao que as patas estiverem fazendo. A mordida tem três
variantes que fecham a boca em lugares medidos: o jogo as mistura para ela fechar onde está a presa. Os tempos são os do GigaLurkerEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import EIXO, G_CAB, PARES, PATA, PERNA, Modelo, euler, na_cabeca, na_pata, rot, uni
LADOS = ("_e", "_d"); PATAS = [k + l for k in PARES for l in LADOS]; PESCOCO = [f"pescoco{i}" for i in range(1, 5)]; ABDOMEN = ["cintura"] + [f"abdomen{i}" for i in range(1, 7)]
FECHA, GARRA, CUSPE = .9, .6, 1.2          # a boca se fecha; a garra rasga; a bola sai da boca
SOBE, LANCA, PEGA = .75, 1.05, 1.6          # ao engolir: ergue a presa, joga para o alto, abocanha
MORDIDAS = dict(near=((0, 5.0, -33.0), -80), far=((0, 5.5, -50.0), -40), up=((0, 47.0, -44.0), 22))          # onde a boca se fecha e para onde o focinho aponta
SOMADAS = tuple(f"bite_{k}" for k in MORDIDAS) + ("swallow", "claw_e", "claw_d", "spit", "roar", "call", "flinch")
_R = rot(G_CAB, 0, 0); BOCA = na_cabeca(0, 11.6, 6.3); GOELA = na_cabeca(0, 5.0, 6.4)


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
def baque(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 6) * math.cos((t - t0) * 19) if t >= t0 else 0.0
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def sinal(l): return -1 if l.endswith("_e") else 1
def em_volta(eixo, g):
    x, y, z = uni(eixo); a = math.radians(g); c, s = math.cos(a), math.sin(a); k = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + s * k + (1 - c) * (k @ k)


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.fechados = set(); self.enrola = 0.0; self.alvo = {l: [na_pata(l[0], *PATA["pe"]), 0.0, 0.0] for l in PATAS}; self.maos = {}          # a junta do pé (do lado direito), quanto ela está presa ao corpo e quanto o último trecho se dobra
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def pescoco(self, x=0, y=0, z=0, cab=0, cab_y=0, cab_z=0, curva=0, onda_y=0, fase=None):
        """x+ ergue; y+ vira para a esquerda dele; `curva` o dobra em S: a base vai para trás e o alto para a frente; `onda_y`: uma onda lateral que sobe da base para a cabeça."""
        for i, (o, c) in enumerate(zip(PESCOCO, (.6, .4, -.4, -.6))): self.soma(o, x / 4 + curva * c, y / 4 + (onda_y * onda(fase, .09 * i) if fase is not None else 0), z / 4)
        return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Para onde a boca abre, em graus: 0 fechada, 20 como na imagem."""; self.soma("mandibula", 20 - a); return self.soma("lingua", max(0, a - 6) * .22)
    def abre_boca(self, a): """O mesmo, para somar: quanto a mais ela abre."""; self.soma("mandibula", -a); return self.soma("lingua", max(0, a) * .22)
    def papo(self, *a):
        """O papo se enche: o de baixo, o do meio e o de cima, de 0 a 1."""
        for i, v in enumerate(a): o = f"papo{i + 1}"; d = uni(self.b.m.PIVO[f"pescoco{i + 2}"] - self.b.m.PIVO[f"pescoco{i + 1}"]); fr = uni(np.array((0, 0, -1.0)) + d * d[2]); self.soma(o, 0, 0, 0, *(fr * 2.5 * v))
        return self
    def braco(self, l, sobe=0, fora=0, cot=0, mao=0, mao_fora=0):
        """`sobe`, `cot` e `mao` erguem cada junta."""
        s = -sinal(l); self.soma("braco" + l, sobe, s * fora); self.soma("antebraco" + l, cot); return self.soma("mao" + l, mao, s * mao_fora)
    def dedos(self, l, a):
        """Abre (+) ou fecha (-) os dedos."""
        s = sinal(l)
        for i in range(3): self.soma(f"dedo{i}{l}", a * .6, 0, s * a * (.2, 0, -.2)[i]); self.soma(f"dedo{i}p{l}", a * .6)
        return self.soma("polegar" + l, 0, 0, -s * a * .5)
    def leva(self, l, alvo, giro, polo=(.55, -1.0, .35), peso=1.0):
        """Põe o pulso em `alvo` (como se fosse o direito), com o cotovelo sempre para fora e para baixo, e a mão virada por `giro` (inclina, vira, tomba) no mundo."""
        g = np.array((sinal(l), 1, 1)); P = self.b.m.PIVO; o = ("braco" + l, "antebraco" + l, "mao" + l); antes = {k: self.get(k, [0.0] * 6)[:3] for k in o}
        u, v = P[o[1]] - P[o[0]], uni(P[o[2]] - P[o[0]]); e = uni(u - v * (u @ v)); alvo = np.array(alvo, float) * g * peso + P[o[2]] * (1 - peso)
        self.membro(*o, alvo, np.array(polo, float) * g, np.cross(e, v)); x, y, z = giro; self.orienta(o[2], x * peso, y * peso * -g[0], z * peso * -g[0]); return self
    def abdomen(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.07):
        """x+ levanta a ponta; com `fase`, uma onda corre da cintura para a ponta."""
        for i, (o, k) in enumerate(zip(ABDOMEN, (1.6, .5, .8, .9, 1.0, 1.1, 1.1))): self.soma(o, -x * k / 7, y * k / 7); fase is None or self.soma(o, -onda_x * k / 7 * onda(fase, atraso * (i + 1)), onda_y * k / 7 * onda(fase, atraso * (i + 1)))
        return self
    def pe(self, l, d=(0, 0, 0), preso=None, dobra=0) : """`d`: quanto o pé sai do lugar (para a direita dele, para cima, para trás); `preso`: 0 no chão, 1 no corpo; `dobra`: o tarso, para dentro."""; a = self.alvo[l]; a[0] = a[0] + np.array(d, float) * (sinal(l), 1, 1); a[1] = a[1] if preso is None else preso; a[2] += dobra; return self
    def abre(self, l, s=0, y=0, w=0, preso=None, dobra=0):
        """O mesmo, no plano da pata: `s` para fora, `w` para trás."""
        g = math.radians(PERNA[l[0]][1]); a = self.alvo[l]; a[0] = a[0] + np.array((s * math.cos(g) - w * math.sin(g), y, s * math.sin(g) + w * math.cos(g))); a[1] = a[1] if preso is None else preso; a[2] += dobra; return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def orienta(self, o, x, y=0, z=0, peso=1.0):
        """Vira um osso para um giro do mundo (inclina, depois vira e tomba), seja qual for o do pai."""
        A = self.mundo(self.b.m.PAI[o])[0]; R = rot(0, y, 0) @ rot(x, 0, z); v = self.setdefault(o, [0.0] * 6); antes = np.array(v[:3]); novo = np.array(perto(euler(A.T @ R), (0, 0, 0))); v[:3] = [float(k) for k in antes + (novo - antes) * peso]; return self
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def tamanho(self, o): return np.array((1.09, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o GigaLurkerRenderer
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + .4)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        """Cada pé no seu alvo: a coxa se vira para ele e as outras duas juntas se dobram."""
        P = self.b.m.PIVO; A, V = self.mundo("corpo"); C = P["corpo"]
        for l, (pos, w, dobra) in self.alvo.items():
            s = np.array((sinal(l), 1, 1)); o0, o1, o2, o3 = ("coxa_" + l, "femur_" + l, "canela_" + l, "pe_" + l); alvo = pos * s; alvo = alvo * (1 - w) + (V + A @ (alvo - C)) * w; M = np.eye(3) if w < .5 else A
            q = A.T @ (alvo - self.mundo(o0)[1]); r = P[o3] - P[o0]; vira = math.degrees(math.atan2(-q[2], q[0] * s[0]) - math.atan2(-r[2], r[0] * s[0])); self.setdefault(o0, [0.0] * 6)[1] = sinal(l) * .85 * vira
            a, b = P[o2] - P[o1], P[o3] - P[o1]; polo = np.array((0, 1.0, 0)); n0 = np.cross(uni(polo - uni(b) * (polo @ uni(b))), uni(b))
            if dobra: self.setdefault("tarso_" + l, [0.0] * 6)[:3] = euler(em_volta(np.cross((r[0], 0, r[2]), (0, 1, 0)), -dobra))
            for _ in range(6):          # nada entra no chão
                R = self.membro(o1, o2, o3, alvo, A @ polo, n0); self.setdefault(o3, [0.0] * 6)[:3] = euler(self.mundo("tarso_" + l)[0].T @ M @ em_volta(np.cross((r[0], 0, r[2]), (0, 1, 0)), -self.enrola)); B, v = self.mundo(o3); y = v[1] + (self.b.CANTOS[o3] @ B[1]).min()
                if y > -.07 or not self.b.chao: break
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
        self.AW, self.DW, self.AR, self.DR = 7.0, .66, 9.4, .52; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR)
        mordidas = {f"bite_{k}": (lambda t, k=k: self.bite(t, k), 1.7, "once") for k in MORDIDAS}
        self.LISTA = dict(idle=(self.idle, 10.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), swim=(self.swim, 2.4, "loop"), fall=(self.fall, 1.4, "loop"), land=(self.land, .9, "once"),
                          **mordidas, swallow=(self.swallow, 3.0, "once"), claw_e=(lambda t: self.claw(t, "_e"), 1.3, "once"), claw_d=(lambda t: self.claw(t, "_d"), 1.3, "once"), spit=(self.spit, 2.0, "once"), roar=(self.roar, 2.8, "once"), call=(self.call, 2.4, "once"), flinch=(self.flinch, .6, "once"), death=(self.death, 4.2, "hold"))
    def pose(self, n, t): return self.LISTA[n][0](t) if n in SOMADAS else self.LISTA[n][0](t).resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.idle(t); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; return p.resolve()
    def alcanca(self, alvo, mira):
        """Quanto dobram (peito, o pescoço, cabeça) para a boca fechar em `alvo`, com o focinho reto a `mira` graus e o pescoço numa curva só."""
        from scipy.optimize import least_squares
        O = ["peito"] + PESCOCO + ["cabeca"]
        def erro(v):
            p = Pose(self); [p.soma(o, a) for o, a in zip(O, v)]; q = p.ponto("cabeca", BOCA) - alvo; F = p.mundo("cabeca")[0] @ _R @ np.array((0, 0, -1.0)); m = math.radians(mira); return [*(q * 3), *((F - (0, math.sin(m), -math.cos(m))) * 14), *(v * .05), *(np.diff(v[1:5]) * .16)]
        r = least_squares(erro, [-14, -20, -15, -10, -5, -5], bounds=([-26, -46, -46, -46, -46, -60], [14, 30, 30, 30, 30, 55])); return [round(float(x), 2) for x in r.x]

    def idle(self, t):
        """Respira fundo, o pescoço ondula como o de uma cobra, os dedos se abrem um pouco e o abdômen pulsa. Para onde ele olha, e quando pisca, é o jogo que decide."""
        p = Pose(self); f = t / 10; r = onda(2 * f); p.corpo(.3 * r, 0, .4 * onda(f), .45 * r - .25, 0, .5 * onda(f)); p.peito(1.5 * onda(2 * f, .06)); p.abdomen(3.0 * onda(2 * f, .3), 0, f, 9, 4)
        p.pescoco(3.0 * onda(2 * f, .15), 0, 1.5 * onda(f, .3), -2.6 * onda(2 * f, .25), -2.0 * onda(f, .3), 1.5 * onda(f, .5), 2.4 * onda(f, .1), 1.6, f); p.boca(9 + 3 * onda(2 * f, .3)); p.papo(.12 + .12 * onda(2 * f, .1), .1 + .1 * onda(2 * f, .16), 0)
        for l, d in (("_d", 0), ("_e", .37)): p.braco(l, 2.4 * onda(2 * f, .1 + d), 1.5 * onda(f, d), 2.6 * onda(2 * f, .2 + d), 3 * onda(2 * f, .3 + d)); p.dedos(l, 4 * onda(2 * f, d) + 10 * max(0, onda(f, .2 + d)) ** 4)
        return p

    def passo(self, p, l, f, A, dur, alto, base=(0, 0), dobra=16):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar sobe depressa e cai a prumo. `base`: quanto ele pisa mais para fora e mais para trás."""
        f %= 1; p.pe(l, (sinal(l) * base[0], 0, base[1])); q = 0.0
        if f < dur: u = f / dur; k, y = 1 - 2 * u, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .9) ** .9; q = dobra * math.sin(math.pi * u)
        p.pe(l, (0, y, -A * k), None, q)
    FASES = dict(f_d=0, m_e=.05, t_d=.1, f_e=.5, m_d=.55, t_e=.6)
    def walk(self, t):
        """O passo do gigante: três patas de cada vez; o corpo cai sobre cada trio, balança para o lado que pisa, e o pescoço e o abdômen chegam atrasados."""
        p = Pose(self); a, b = onda(t, .08), onda(2 * t, .16); q = max(0, onda(2 * t, .0)) ** 2
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AW, self.DW, 5.6, (0, dict(f=.6, m=0, t=-.6)[l[0]]))
        p.corpo(.9 * b, 1.8 * a, 2.0 * a, -.9 + .9 * b, .3 * onda(2 * t, .3), .9 * a); p.peito(1.4 * onda(2 * t, .26), -2.4 * a, -1.4 * a); p.abdomen(1 + 3 * onda(2 * t, .34), 0, t, 15, 0)
        p.pescoco(-5 - 4 * onda(2 * t, .32), 0, 0, 4 + 4.4 * onda(2 * t, .4), 1.2 * a, 0, 2.4 * onda(2 * t, .24), 1.2, t + .5); p.boca(8 + 2.4 * onda(2 * t, .44))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 7 * onda(t, .5 + d), 2, 6 * onda(t, .58 + d), 7 * onda(t, .68 + d)); p.dedos(l, -3 + 6 * onda(t, .7 + d))
        return p
    def run(self, t):
        """A caçada: passadas compridas, o peito baixo, o pescoço esticado para a presa e as mãos abertas à frente."""
        p = Pose(self); a, b = onda(t, .06), onda(2 * t, .14)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AR, self.DR, 8.0, (.8, dict(f=.8, m=0, t=-.2)[l[0]]), 26)
        p.corpo(-2.4 + 1.9 * b, 2.8 * a, 2.8 * a, -2.2 + 1.5 * b, 0, 1.3 * a); p.peito(-6 + 2.4 * onda(2 * t, .24), -3.4 * a, -2 * a); p.abdomen(8 + 5 * onda(2 * t, .32), 0, t, 24, 0)
        p.pescoco(-34 - 6 * onda(2 * t, .3), 0, 0, 33 + 6 * onda(2 * t, .38), 2.0 * a, 0, -4 + 3 * onda(2 * t, .24), 1.6, t + .5); p.boca(20 + 5 * onda(2 * t, .44))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 20 + 9 * onda(t, .5 + d), 6, 2 + 8 * onda(t, .58 + d), 18 + 8 * onda(t, .68 + d)); p.dedos(l, 18 + 5 * onda(t, .7 + d))
        return p
    def swim(self, t):
        """Na água: os dois trios remam por baixo, o abdômen empurra como um leme e o pescoço vai erguido."""
        p = Pose(self); f = t / 2.4; a = onda(f); p.corpo(4 + 2 * onda(f, .2), 2 * a, 2.0 * a, 1.2 * onda(2 * f, .1)); p.peito(6 + 1.5 * onda(2 * f, .3)); p.abdomen(-4, 0, f, 34, 6, .09)
        for l, d in self.FASES.items():          # a braçada: volta recolhida, empurra aberta
            u = f + d; w = onda(u); r = math.cos(2 * math.pi * u); p.abre(l, -4.0 - 3.0 * r, 4.2 + 3.4 * r, 0, 1, 14 + 14 * r); p.pe(l, (0, 0, 1.0 - 7.4 * w), 1)
        p.pescoco(6 + 4 * onda(2 * f, .2), 0, 0, -8 - 4 * onda(2 * f, .3), 2 * a, 0, 3, 1.6, f); p.boca(10 + 3 * onda(f))
        for l, d in (("_d", 0), ("_e", .5)): u = onda(f, d); r = math.cos(2 * math.pi * (f - d)); p.braco(l, 4 + 18 * u, 6 + 5 * r, 8 + 12 * r, -8 + 12 * u); p.dedos(l, 14)
        return p
    def fall(self, t):
        """No ar: as patas se abrem para receber o chão, os braços se erguem e o pescoço se estica para olhar para baixo."""
        p = Pose(self); f = t / 1.4; a, b = onda(f), onda(2 * f, .2); p.corpo(-4 + 1.5 * a, 0, 1.5 * b); p.peito(5 + a); p.abdomen(26 + 5 * b, 4 * a); p.pescoco(-16 + 3 * b, 0, 0, -8 + 2 * a, 0, 0, 4); p.boca(28 + 3 * b)
        for i, l in enumerate(PATAS): p.abre(l, 3.0 + 1.0 * onda(f, i * .16), -2.0 + 1.4 * onda(f, .3 + i * .16), 0, 1, 10 + 6 * onda(f, i * .16))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 34 + 5 * onda(f, d), 12, 16 + 5 * onda(f, .2 + d), 14); p.dedos(l, 26)
        return p
    def land(self, t):
        """O baque: as patas cedem abertas, a barriga quase toca o chão e tudo volta com um balanço."""
        p = Pose(self); a = K(t, (0, .5), (.09, 1), (.28, .74), (.6, -.08), (.9, 0)); b = K(t, (0, 0), (.14, 1), (.34, .5), (.62, -.16), (.9, 0)); p.corpo(-2 * b, 0, 0, -7.6 * a); p.peito(-7 * b); p.abdomen(-22 * b + 9 * max(0, a - b)); p.pescoco(-22 * b, 0, 0, 16 * b, 0, 0, 5 * b); p.boca(9 + 14 * max(0, b))
        for l in PATAS: p.abre(l, 6.0 * max(0, a), 0, 0)
        for l in LADOS: p.braco(l, 22 * max(0, a) - 12 * b, 10 * a, 10 * a, 8 * a); p.dedos(l, 20 * a)
        return p

    def bite(self, t, onde):
        """Ergue a cabeça bem alto com a boca se abrindo, para um instante mirando, e despenca: a boca se fecha em 0,9 s. Fica um momento em baixo, sacode e volta."""
        p = Somada(self); v = self.bote[onde]; alto = onde == "up"; a = K(t, (0, 0), (.18, .3), (.44, 1), (.66, 1.06), (.78, .72), (.87, .1), (.95, 0), (1.7, 0)) * (.45 if alto else 1); b = K(t, (.68, 0), (.80, .42), (FECHA, 1), (.97, 1.03), (1.14, .96), (1.36, .55), (1.7, 0)); q = math.sin((t - FECHA) * 21) * morro(t, FECHA + .02, 1.3); tre = math.sin(t * 60) * morro(t, .44, .72)
        p.peito(8 * a + v[0] * b, 0, 0); p.pescoco(22 * a, 0, 0, -26 * a + .7 * tre, 0, 0, 12 * a)
        for n, k in zip(PESCOCO + ["cabeca"], v[1:]): p.soma(n, k * b)
        p.soma("pescoco3", 0, 2.5 * q); p.soma("pescoco4", 0, 3 * q); p.soma("cabeca", 0, 4 * q, 5 * q)
        p.abre_boca(K(t, (0, 0), (.44, 16), (.7, 27), (.82, 30), (FECHA, -9), (1.3, -9), (1.7, 0))); p.abdomen(10 * a - 5 * b); [(p.braco(k, 10 * a - v[0] * .7 * b, 6 * a + 5 * b, 8 * a, 8 * a), p.dedos(k, 14 * a + 6 * b)) for k in LADOS]; return p
    def swallow(self, t):
        """Com a presa na boca: ergue a cabeça para o céu, joga-a para o alto, abocanha de baixo, e o caroço desce pela garganta, do alto para o peito."""
        p = Somada(self); a = L(t, (0, 0), (SOBE, 1), (2.15, 1), (3.0, 0)); j = K(t, (SOBE, 0), (.92, -1), (LANCA, .7), (1.2, 1), (1.45, .5), (PEGA, 1.15), (1.76, .3), (2.0, 0)); q = math.sin(t * 24) * morro(t, .3, SOBE + .1)
        p.peito(7 * a + 2 * j); p.pescoco(30 * a + 9 * j, 0, 0, 22 * a + 9 * j, 4 * q, 5 * q, 10 * a); p.abre_boca(K(t, (0, -9), (LANCA - .08, -9), (LANCA + .06, 28), (PEGA - .1, 32), (PEGA, -11), (2.4, -11), (3.0, 0)))
        g = lambda c: math.exp(-((t - c) / .17) ** 2); p.papo(1.15 * g(2.42), 1.15 * g(2.14), 1.1 * g(1.88)); p.abdomen(-6 * a + 5 * j); [(p.braco(l, 12 * a + 6 * j, 6 * a, 10 * a, 8 * a), p.dedos(l, 12 * a)) for l in LADOS]; return p
    def claw(self, t, l):
        """De perto: ergue uma mão bem alto com as garras abertas, o peito vem abaixo e ela rasga para baixo e para dentro, rente ao chão; a cabeça se afasta para dar lugar."""
        p = Somada(self); s = -sinal(l); a = K(t, (0, 0), (.16, .4), (.38, 1), (.47, 1.0), (.58, .1), (.66, 0), (1.3, 0)); b = K(t, (.43, 0), (.52, .5), (GARRA, 1), (.70, 1.05), (.88, .85), (1.3, 0)); p.peito(9 * a - 15 * b, s * (6 * a - 7 * b), s * (3 * a - 3 * b)); o = "_e" if l == "_d" else "_d"
        w = L(t, (0, 0), (.34, 1), (.84, 1), (1.3, 0)); u = K(t, (0, 0), (.4, 0), (.47, .06), (.53, .45), (GARRA, .86), (.70, 1.0), (.95, 1.05), (1.3, 1.05))          # o caminho do pulso, do alto até debaixo do peito
        c = [np.array(v, float) for v in ((13.6, 31.0, -25.5), (11.0, 24.0, -33.0), (4.4, 8.4, -28.0), (1.6, 8.0, -20.5))]; u3 = min(max(u, 0), 1.1); k = [(1 - u3) ** 3, 3 * u3 * (1 - u3) ** 2, 3 * u3 * u3 * (1 - u3), u3 ** 3]; alvo = sum(x * y for x, y in zip(k, c))
        p.leva(l, alvo, (52 * (1 - u3) - 4 * u3, 8 * (1 - u3), -4 * u3), peso=w); p.dedos(l, 26 * a + 14 * morro(t, .45, .7) - 8 * b * (t > .66) * min(1, (t - .66) / .12) if t > .66 else 26 * a + 14 * morro(t, .45, .7)); p.braco(o, 10 * a + 4 * b, 4 * a + 5 * b, 8 * a, 8 * a); p.dedos(o, 14 * a + 8 * b)
        p.pescoco(6 * a + 8 * b, s * (-14 * a + 10 * b), 0, -10 * a - 6 * b, s * (2 * a + 5 * b), s * 4 * a, 4 * a); p.abre_boca(8 * a + 10 * b); p.abdomen(8 * a - 6 * b, s * (-8 * a + 10 * b)); return p
    def spit(self, t):
        """O papo incha de baixo para cima com a boca fechada e o pescoço recuando em S; ao 1,2 s o pescoço dispara, a boca escancara e a bola sai. Para onde ela vai é o jogo que aponta."""
        p = Somada(self); a = K(t, (0, 0), (.3, .5), (.8, 1), (1.06, 1.08), (CUSPE, .2), (1.3, 0), (2.0, 0)); b = K(t, (1.08, 0), (CUSPE, .85), (1.3, 1.08), (1.5, .6), (1.75, -.08), (2.0, 0)); q = math.sin(t * 2 * math.pi * 5) * morro(t, .3, 1.15)
        p.peito(8 * a - 9 * b + .3 * q); p.pescoco(12 * a - 18 * b + .8 * q, 0, 0, -20 * a + 16 * b + .9 * q, 0, 0, 24 * a - 8 * b); p.abre_boca(K(t, (0, 0), (.3, -9), (1.04, -8), (CUSPE, 24), (1.3, 32), (1.55, 14), (2.0, 0)))
        p.papo(K(t, (.05, 0), (.45, 1.0), (.8, 1.15), (1.05, .7), (CUSPE, 0)) + .05 * q, K(t, (.25, 0), (.7, 1.0), (.98, 1.25), (1.12, .8), (1.24, 0)) + .05 * q, K(t, (.5, 0), (.92, 1.0), (1.1, 1.3), (1.26, 0)) + .05 * q)
        p.abdomen(9 * a - 13 * b); [(p.braco(l, 10 * a - 14 * b, 5 * a + 8 * b, 8 * a, 6 * a), p.dedos(l, 12 * a + 18 * b)) for l in LADOS]; return p
    def roar(self, t):
        """O rugido: encolhe o pescoço, e o estica para a frente e para o alto escancarando a boca; a cabeça treme e varre o mundo de um lado para o outro, com os braços abertos."""
        p = Somada(self); a = K(t, (0, 0), (.3, .9), (.42, 1), (.62, .1), (.72, 0), (2.8, 0)); b = L(t, (.42, 0), (.72, 1), (2.05, 1), (2.8, 0)); q = math.sin(t * 2 * math.pi * 9) * morro(t, .62, 2.3); g = math.sin((t - .72) * 2 * math.pi / 1.5) * L(t, (.72, 0), (1.0, 1), (1.9, 1), (2.3, 0))
        p.peito(-7 * a + 8 * b, 3 * g); p.pescoco(-22 * a + 14 * b + .5 * q, 20 * g, 0, 16 * a - 2 * b + .9 * q, 7 * g, 1.6 * q, 14 * a - 8 * b); p.abre_boca(-9 * a + 30 * b + 1.8 * q); p.papo(.5 * b + .16 * q, .6 * b + .16 * q, .5 * b)
        p.abdomen(-8 * a + 14 * b + .6 * q, -5 * g); [(p.braco(l, -8 * a + 24 * b, 4 * a + 14 * b, 10 * b, 14 * b), p.dedos(l, -10 * a + 32 * b + 1.5 * q)) for l in LADOS]; return p
    def call(self, t):
        """O ronco: a cabeça desce um pouco, a garganta vibra e a boca se entreabre."""
        p = Somada(self); a = L(t, (0, 0), (.6, 1), (1.7, 1), (2.4, 0)); q = math.sin(t * 2 * math.pi * 7) * morro(t, .4, 2.0); p.peito(2 * a); p.pescoco(-8 * a + .4 * q, 0, 0, 10 * a + .5 * q, 0, .8 * q, 5 * a); p.abre_boca(9 * a + .8 * q); p.papo(.55 * a + .2 * q, .6 * a + .2 * q, .4 * a + .15 * q); p.abdomen(6 * a); [(p.braco(l, 5 * a, 4 * a, 4 * a, 3 * a), p.dedos(l, 9 * a)) for l in LADOS]; return p
    def flinch(self, t):
        """Mal sente: o pescoço cede e a cabeça vai para o lado."""
        p = Somada(self); a = K(t, (0, 0), (.1, 1), (.28, .6), (.6, 0)); b = K(t, (0, 0), (.08, 1), (.22, .6), (.4, -.12), (.6, 0)); p.peito(4 * a, -3 * a, 2 * a); p.pescoco(8 * b, 14 * b, 0, 8 * b, 7 * b, 9 * b, 5 * b); p.abre_boca(14 * max(0, b)); p.abdomen(7 * a, 7 * a); [(p.braco(l, 10 * a, 6 * a, 10 * a, 8 * a), p.dedos(l, 14 * a)) for l in LADOS]; return p
    def death(self, t):
        """Cambaleia para um lado e para o outro com a cabeça erguida, as patas cedem e desaba de barriga; o pescoço cai por último, comprido no chão, e então as seis patas se encolhem junto do corpo, como as de uma aranha."""
        p = Pose(self); T1, T2 = 1.7, 2.35; a = L(t, (0, 0), (.35, 1), (1.25, .9), (T1, 0)); c = min(1.0, max(0.0, (t - 1.15) / (T1 - 1.15))) ** 1.9; i = baque(t, T1); n = min(1.0, max(0.0, (t - T1 - .05) / (T2 - T1 - .05))) ** 2.1; h = baque(t, T2, .8); e = suave((t - 2.5) / .9); w = math.sin(t * 2 * math.pi * 5) * morro(t, 3.3, 3.9) * .7; g = math.sin(t * 2 * math.pi / 1.1) * L(t, (0, 0), (.3, 1), (1.0, 1), (1.5, .2), (T1, 0))
        p.corpo(3 * a * (1 - c) + 1.0 * i, 3 * g, 6 * g + .9 * i + .6 * h, -12.7 * c + 1.2 * a * (1 - c) - 1.0 * abs(g) + 1.2 * abs(i) * (t > T1), 0, 2.4 * g); p.peito(8 * a * (1 - c) - 5 * c + 2 * i, -3 * g); p.abdomen(14 * a * (1 - c) + 10 * max(0, i) - 6 * c, 10 * g + 9 * suave((t - 1.9) / .9)); s1 = 1 - n
        p.pescoco((26 * a - 10 * i - 8 * c) * s1, 18 * g * s1, 0, (16 * a - 8 * c) * s1, 8 * g * s1, 8 * g * s1, 6 * a * s1); [p.orienta(o, x + 4 * max(0, h) * (t > T2), y, z, n) for o, x, y, z in (("pescoco1", -60, 10, 0), ("pescoco2", -84, 18, 0), ("pescoco3", -78, 26, 0), ("pescoco4", -52, 34, 0), ("cabeca", 10, 42, 7))]; p.boca(K(t, (0, 9), (.35, 40), (1.2, 34), (2.1, 22), (T2 + .04, 4), (2.6, 9), (4.2, 12)))
        for l, d in (("_d", 0), ("_e", .08)): q = suave((t - 1.3 - d) / .45); p.braco(l, 24 * a * (1 - q) + 40 * q - 8 * e, 10 * a + 14 * q - 8 * e, 10 * a * (1 - q) - 14 * q + 14 * e, 10 * a * (1 - q) + 22 * q - 34 * e); p.dedos(l, 20 * a * (1 - q) + 8 * q - 34 * e + 6 * w)
        for k, l in enumerate(PATAS):          # escorregam para fora e depois se dobram rentes ao corpo, com o joelho para o alto e o pé em gancho, para dentro
            q = suave((t - 1.12 - .05 * (k // 2)) / .55); u = suave((t - 2.45 - .09 * k) / .75); z = sinal(l) * g; p.abre(l, 7.0 * q * (1 - u) + (-1.0 + .5 * w) * u, max(0, z) * 2.2 * (1 - q) + 5.0 * math.sin(math.pi * u) + (6.5 + .5 * max(0, w)) * u, dict(f=9.0, m=3.0, t=-9.0)[l[0]] * u, None, 118 * u)
        p.enrola = 125 * suave((t - 2.6) / .9)
        if t > 2.9: p.fechados.add("palpebra")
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


if __name__ == "__main__": b = Bicho(Modelo()); print(b.bote); a, p = montar(Modelo()); print({k: round(v, 2) for k, v in p.items()}, {k: sum(len(c) for o in x["ossos"].values() for c in o.values()) for k, x in a.items()})
