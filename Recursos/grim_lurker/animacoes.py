"""
As animações do Grim Lurker. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

As patas têm cada uma o seu alvo, resolvido por cinemática inversa: o pé que carrega o corpo fica preso no chão. `walk`, `run`, `stalk` e `climb` andam pela distância
percorrida (`passada`, unidades por volta). As de SOMADAS só mexem no peito, no pescoço, na cabeça, nos braços e no abdômen: o jogo as soma ao que as patas estiverem
fazendo. A mordida tem três variantes que fecham a boca em lugares medidos: o jogo as mistura para ela fechar onde está a presa. Os tempos são os do GrimLurkerEntity
(20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import EIXO, G_CAB, PATA, PERNA, Modelo, euler, na_cabeca, na_pata, rot, uni
LADOS = ("_e", "_d"); PATAS = [k + l for k in "mt" for l in LADOS]
FECHA, GARRA = .55, .45          # a boca se fecha; a garra rasga
CUSPE = .8          # o jato sai da boca
MORDIDAS = dict(near=((0, 9.0, -31.0), -52), far=((0, 13.0, -44.5), -28), up=((0, 47.0, -38.0), 26))          # onde a boca se fecha e para onde o focinho aponta
SOMADAS = tuple(f"bite_{k}" for k in MORDIDAS) + ("claw_e", "claw_d", "spit", "call", "flinch")
_R = rot(G_CAB, 0, 0); BOCA = na_cabeca(0, 15.2, 6.4); GOELA = na_cabeca(0, 7.0, 6.6)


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
    def __init__(self, b): super().__init__(); self.b = b; self.fechados = set(); self.alvo = {l: [na_pata(l[0], *PATA["pe"]), 0.0] for l in PATAS}          # a junta do pé (do lado direito) e quanto ela está presa ao corpo
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def pescoco(self, x=0, y=0, z=0, cab=0, cab_y=0, cab_z=0, curva=0):
        """x+ ergue; y+ vira para a esquerda dele; `curva` dobra o pescoço em S: a base vai para trás e o meio para a frente."""
        self.soma("pescoco1", x * .5 + curva, y * .5, z * .5); self.soma("pescoco2", x * .5 - curva, y * .5, z * .5); return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Quantos graus a boca abre além da imagem (-4 = fechada)."""; self.soma("mandibula", -a); return self.soma("lingua", max(0, a) * .2)
    def papo(self, a, b=None):
        """O papo se enche: o de baixo e o de cima, de 0 a 1."""
        for o, v, n in (("papo1", a, (0, .25, -2.0)), ("papo2", a if b is None else b, (0, -.9, -2.0))): self.soma(o, 0, 0, 0, *(np.array(n) * v))
        return self
    def braco(self, l, sobe=0, fora=0, cot=0, cot_fora=0, mao=0, mao_fora=0, dedos=0):
        """`sobe`, `cot` e `mao` erguem cada junta; `dedos` os abre (+) ou fecha (-)."""
        s = -sinal(l); self.soma("braco" + l, sobe, s * fora); self.soma("antebraco" + l, cot, s * cot_fora); self.soma("mao" + l, mao, s * mao_fora)
        for i in range(3): self.soma(f"dedo{i}{l}", dedos * .6, 0, -s * dedos * (.16, 0, -.16)[i]); self.soma(f"dedo{i}p{l}", dedos * .6)
        return self.soma("polegar" + l, 0, 0, s * dedos * .5)
    def abdomen(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1):
        """x+ levanta a ponta; com `fase`, uma onda corre da cintura para a ponta."""
        for i, (o, k) in enumerate(zip(("cintura", "abdomen1", "abdomen2", "abdomen3"), (1.5, .5, 1.0, 1.0))): self.soma(o, -x * k / 4, y * k / 4); fase is None or self.soma(o, -onda_x * k / 4 * onda(fase, atraso * (i + 1)), onda_y * k / 4 * onda(fase, atraso * (i + 1)))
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
    def tamanho(self, o): return np.array((1.09, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o GrimLurkerRenderer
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
            q = A.T @ (alvo - self.mundo(o0)[1]); r = P[o3] - P[o0]; vira = math.degrees(math.atan2(-q[2], q[0] * s[0]) - math.atan2(-r[2], r[0] * s[0])); self.setdefault(o0, [0.0] * 6)[1] = sinal(l) * .8 * vira
            a, b = P[o2] - P[o1], P[o3] - P[o1]; polo = np.array((0, 1.0, 0)); n0 = np.cross(uni(polo - uni(b) * (polo @ uni(b))), uni(b))
            for _ in range(5):          # nada entra no chão
                R = self.membro(o1, o2, o3, alvo, A @ polo, n0); self.setdefault(o3, [0.0] * 6)[:3] = euler(R.T @ M); B, v = self.mundo(o3); y = v[1] + (self.b.CANTOS[o3] @ B[1]).min()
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
        self.AW, self.DW, self.AR, self.DR, self.AS, self.DS, self.AC, self.DC = 4.6, .62, 7.8, .46, 3.8, .74, 5.6, .66; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, stalk=2 * self.AS / self.DS, climb=2 * self.AC / self.DC)
        mordidas = {f"bite_{k}": (lambda t, k=k: self.bite(t, k), 1.1, "once") for k in MORDIDAS}
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), stalk=(self.stalk, 1.0, "loop"), climb=(self.climb, 1.0, "loop"), swim=(self.swim, 1.6, "loop"), fall=(self.fall, 1.0, "loop"), land=(self.land, .6, "once"),
                          **mordidas, claw_e=(lambda t: self.claw(t, "_e"), 1.0, "once"), claw_d=(lambda t: self.claw(t, "_d"), 1.0, "once"), spit=(self.spit, 1.4, "once"), call=(self.call, 1.6, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 2.4, "hold"))
    def pose(self, n, t):
        p = self.LISTA[n][0](t); self.chao = n != "climb"; return p if n in SOMADAS else p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.idle(t); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; self.chao = True; return p.resolve()
    def alcanca(self, alvo, mira):
        """Quanto dobram (peito, pescoço, cabeça) para a boca fechar em `alvo`, com o focinho reto a `mira` graus."""
        from scipy.optimize import least_squares
        O = ("peito", "pescoco1", "pescoco2", "cabeca")
        def erro(v):
            p = Pose(self); [p.soma(o, a) for o, a in zip(O, v)]; q = p.ponto("cabeca", BOCA) - alvo; F = p.mundo("cabeca")[0] @ _R @ np.array((0, 0, -1.0)); m = math.radians(mira); return [*(q * 3), *((F - (0, math.sin(m), -math.cos(m))) * 25), *(v * .1)]
        r = least_squares(erro, [-10, -20, -15, -5], bounds=([-34, -75, -75, -80], [16, 45, 45, 60])); return [round(float(x), 2) for x in r.x]

    def idle(self, t):
        """Respira fundo, o pescoço balança como o de uma cobra, os dedos tamborilam e o abdômen pulsa. Para onde ele olha, e quando pisca, é o jogo que decide."""
        p = Pose(self); f = t / 8; r = onda(2 * f); p.corpo(.4 * r, 0, .5 * onda(f), .4 * r - .2, 0, .35 * onda(f)); p.peito(1.6 * onda(2 * f, .06)); p.abdomen(2.0 * onda(2 * f, .3), 0, f, 7, 3, .12)
        p.pescoco(2.2 * onda(2 * f, .15), 3.5 * onda(f), 1.5 * onda(f, .3), -2.0 * onda(2 * f, .25), -2.5 * onda(f, .08), 1.5 * onda(f, .5), 2.0 * onda(f, .1)); p.boca(-1.8 + 1.6 * onda(2 * f, .3))
        for l, d in (("_d", 0), ("_e", .4)): p.braco(l, 2.0 * onda(2 * f, .1 + d), 1.5 * onda(f, d), 2 * onda(2 * f, .2 + d), 0, 3 * onda(2 * f, .3 + d), 0, 5 * onda(3 * f, d) + 7 * max(0, onda(f, .2 + d)) ** 3)
        return p

    def passo(self, p, l, f, A, dur, alto, base=(0, 0)):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar volta por cima. `base`: quanto ele pisa mais para fora e mais para trás."""
        f %= 1; p.pe(l, (sinal(l) * base[0], 0, base[1]))
        if f < dur: u = f / dur; k, y = 1 - 2 * u, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .85)
        p.pe(l, (0, y, -A * k))
    FASES = dict(m_d=0, t_e=.06, m_e=.5, t_d=.56)
    def walk(self, t):
        """O andar de aranha: as patas em pares cruzados, o corpo ondula, e o pescoço compensa atrasado."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .12)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AW, self.DW, 3.2, (0, -.6 if l[0] == "m" else .4))
        p.corpo(.7 * b, 2.0 * a, 1.4 * a, -.5 + .45 * b, 0, .45 * a); p.peito(1.2 * onda(2 * t, .2), -2.4 * a, -1.0 * a); p.abdomen(1 + 1.5 * onda(2 * t, .3), 0, t, 12, 0)
        p.pescoco(-2 - 2.2 * onda(2 * t, .28), -1.5 * a, 0, 1.5 + 2.2 * onda(2 * t, .36), 1.8 * a, 0, 1.5 * onda(2 * t, .2)); p.boca(-1.5 + 1.2 * onda(2 * t, .4))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 5 * onda(t, .5 + d), 1, 5 * onda(t, .58 + d), 0, 6 * onda(t, .68 + d), 0, -3 + 5 * onda(t, .7 + d))
        return p
    def run(self, t):
        """A caçada: passadas compridas e baixas, o peito e o pescoço esticados para a presa, as garras abertas à frente."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .1)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AR, self.DR, 4.6, (.6, -.8 if l[0] == "m" else .8))
        p.corpo(-3 + 1.4 * b, 3.2 * a, 2.2 * a, -1.8 + .8 * b, 0, .7 * a); p.peito(-6 + 2.0 * onda(2 * t, .18), -3.8 * a, -1.6 * a); p.abdomen(4 + 3 * onda(2 * t, .3), 0, t, 19, 0)
        p.pescoco(-20 - 3 * onda(2 * t, .26), -2 * a, 0, 23 + 3 * onda(2 * t, .34), 2.6 * a, 0, -3 + 2 * onda(2 * t, .2)); p.boca(5 + 3 * onda(2 * t, .4))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 20 + 7 * onda(t, .5 + d), 5, 4 + 7 * onda(t, .58 + d), 0, 12 + 7 * onda(t, .68 + d), 0, 16 + 4 * onda(t, .7 + d))
        return p
    def stalk(self, t):
        """Espreita: o corpo rente ao chão, os joelhos acima das costas, o pescoço baixo e esticado com a cabeça parada no ar, e uma pata de cada vez, devagar."""
        p = Pose(self); a = onda(t, .05); c = onda(2 * t, .1)
        for l, d in dict(m_d=0, t_e=.25, m_e=.5, t_d=.75).items(): self.passo(p, l, t + d, self.AS, self.DS, 3.2, (5.2, -1.4 if l[0] == "m" else 1.4))
        p.corpo(1.5, 1.8 * a, 1.2 * a, -6.4 + .3 * c, 0, .5 * a); p.peito(-9 - .5 * c, -2.0 * a, 0); p.abdomen(3, 0, t, 9, 0); p.pescoco(-46 + .8 * c, -1.0 * a, 0, 51 - .6 * c, 1.2 * a, 0, -7); p.boca(-3.5)
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 34 + 6 * onda(t, .5 + d), 6, -4 + 6 * onda(t, .58 + d), 0, 16 + 6 * onda(t, .68 + d), 0, 4 + 5 * onda(t, .7 + d))
        return p
    def climb(self, t):
        """Na parede (que aqui é o chão: o jogo é que o vira): colado a ela, as patas bem abertas cravam uma de cada vez, as mãos se revezam agarrando mais acima e o pescoço se dobra para olhar para cima."""
        p = Pose(self); a = onda(t, .05)
        for l, d in dict(m_d=0, t_e=.25, m_e=.5, t_d=.75).items(): self.passo(p, l, t + d, self.AC, self.DC, 2.8, (5.6, -3.4 if l[0] == "m" else 2.2))
        p.corpo(0, 3.2 * a, 1.4 * a, -6.4 + .3 * onda(4 * t), 0, .8 * a); p.peito(-7, -3.4 * a, 0); p.abdomen(-4, 0, t, 12, 0); p.pescoco(-4 + 2 * onda(2 * t), -1.5 * a, 0, 12 + 2 * onda(2 * t, .1), 2 * a, 0, 4); p.boca(-2)
        for l, d in (("_d", .5), ("_e", 0)):          # a mão no chão vai para trás com o corpo; no ar, volta para a frente
            f = (t + d) % 1; k = 1 - 2 * f / .62 if f < .62 else -1 + 2 * suave((f - .62) / .38); y = 0 if f < .62 else math.sin(math.pi * (f - .62) / .38); g = sinal(l); o = ("braco" + l, "antebraco" + l, "mao" + l); P = self.m.PIVO; u = P[o[1]] - P[o[0]]; v = uni(P[o[2]] - P[o[0]]); e = uni(u - v * (u @ v))
            p.membro(*o, np.array((g * (14.0 - 1.4 * y), 6.6 + 4.6 * y, -19.5 - 5.0 * k)), np.array((g * .8, .6, .5)), np.cross(e, v)); p.orienta(o[2], 26 + 12 * y, -g * 4); p.braco(l, dedos=16 - 6 * y)
        return p
    def swim(self, t):
        """Na água: as patas remam em pares cruzados por baixo, o abdômen empurra como um leme e o pescoço vai erguido."""
        p = Pose(self); f = t / 1.6; a = onda(f); p.corpo(5 + 2 * onda(f, .2), 2 * a, 2.0 * a, .8 * onda(2 * f, .1)); p.peito(7 + 1.5 * onda(2 * f, .3)); p.abdomen(-2, 0, f, 26, 4, .13)
        for l, d in self.FASES.items():          # a braçada: volta recolhida, empurra aberta
            u = (f + d) % 1; w = onda(u); r = math.cos(2 * math.pi * u); p.abre(l, -3.5 - 2.4 * r, 3.0 + 3.0 * r, 0, 1); p.pe(l, (0, 0, 2.2 - 6.4 * w), 1)
        p.pescoco(5 + 3 * onda(2 * f, .2), -1.5 * a, 0, -10 - 3 * onda(2 * f, .3), 2 * a, 0, 5); p.boca(-2 + 2 * onda(f))
        for l, d in (("_d", 0), ("_e", .5)): u = onda(f, d); r = math.cos(2 * math.pi * (f - d)); p.braco(l, 2 + 17 * u, 6 + 5 * r, 10 + 12 * r, 0, -8 + 12 * u, 0, 12)
        return p
    def fall(self, t):
        """No ar: as patas se abrem para receber o chão, os braços se erguem e o pescoço se estica para olhar para baixo."""
        p = Pose(self); a, b = onda(t), onda(2 * t, .2); p.corpo(-4 + 1.5 * a, 0, 1.5 * b); p.peito(5 + a); p.abdomen(16 + 3 * b, 3 * a); p.pescoco(-12 + 2 * b, 0, 0, -8 + 2 * a, 0, 0, 3); p.boca(8 + 2 * b)
        for i, l in enumerate(PATAS): p.abre(l, 2.6 + .8 * onda(t, i * .23), -1.0 + 1.0 * onda(t, .3 + i * .23), 0, 1)
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 30 + 5 * onda(t, d), 14, 18 + 5 * onda(t, .2 + d), 0, 14, 0, 24)
        return p
    def land(self, t):
        """O baque: as patas cedem abertas, o peito e o abdômen descem mais um pouco e tudo volta com um balanço."""
        p = Pose(self); a = K(t, (0, .55), (.07, 1), (.2, .72), (.4, -.1), (.6, 0)); b = K(t, (0, 0), (.1, 1), (.24, .5), (.42, -.18), (.6, 0)); p.corpo(-2 * b, 0, 0, -6.4 * a); p.peito(-7 * b); p.abdomen(-14 * b + 6 * max(0, a - b)); p.pescoco(-16 * b, 0, 0, 12 * b, 0, 0, 5 * b); p.boca(9 * max(0, b))
        for l in PATAS: p.abre(l, 6.4 * max(0, a), 0, 0)
        for l in LADOS: p.braco(l, 22 * max(0, a) - 12 * b, 10 * a, 10 * a, 0, 8 * a, 0, 18 * a)
        return p

    def bite(self, t, onde):
        """A cabeça recua com a boca escancarada, avisando; o pescoço inteiro dispara e a boca se fecha em 0,55 s; sacode a presa e volta."""
        p = Somada(self); v = self.bote[onde]; a = K(t, (0, 0), (.26, 1), (.38, 1.06), (.52, .05), (.6, 0), (1.1, 0)); b = K(t, (.37, 0), (.48, .7), (FECHA, 1), (.62, 1.03), (.76, .85), (1.1, 0)); q = math.sin((t - FECHA) * 32) * morro(t, FECHA, .82); tre = math.sin(t * 75) * morro(t, .2, .42)
        p.peito(6 * a + v[0] * b); p.pescoco(4 * a, 3 * q, 0, -10 * a + .6 * tre, 5 * q, 5 * q, 16 * a)
        for n, k in zip(("pescoco1", "pescoco2", "cabeca"), v[1:]): p.soma(n, k * b)
        p.boca(K(t, (0, 0), (.24, 28), (.40, 38), (.49, 35), (FECHA, -4), (.8, -4), (1.1, 0))); p.abdomen(6 * a - 3 * b); [p.braco(k, 9 * a - (v[0] * .6) * b, 6 * a, 8 * a, 0, 8 * a, 0, 14 * a) for k in LADOS]; return p
    def claw(self, t, l):
        """De perto: gira o peito, ergue um braço bem alto com as garras abertas e rasga para baixo e para dentro; o outro fica de guarda e a cabeça se afasta para dar lugar."""
        p = Somada(self); s = -sinal(l); a = K(t, (0, 0), (.24, 1), (.33, 1.05), (.45, .05), (.52, 0), (1.0, 0)); b = K(t, (.31, 0), (.40, .7), (GARRA, 1), (.54, 1.03), (.68, .8), (1.0, 0)); c = morro(t, .33, .58); p.peito(8 * a - 6 * b, s * (13 * a - 15 * b), s * (3 * a - 3 * b))
        p.braco(l, 66 * a + 6 * b + 34 * c, 20 * a - 14 * b, 24 * a - 8 * b + 20 * c, 8 * a - 26 * b, 30 * a - 16 * b + 14 * c, -8 * b, 34 * a - 10 * b + 20 * c); p.braco("_e" if l == "_d" else "_d", 12 * a + 8 * b, 4 * a + 10 * b, 8 * a, 0, 8 * a, 0, 14 * a + 10 * b)
        p.pescoco(3 * a + 5 * b, s * (-12 * a + 8 * b), 0, -11 * a - 6 * b, s * (2 * a + 5 * b), s * 5 * a, 6 * a); p.boca(22 * a + 14 * b); p.abdomen(6 * a - 3 * b, s * (-8 * a + 10 * b)); return p
    def spit(self, t):
        """O papo se enche de baixo para cima, com o pescoço recuando em S e a boca fechada; aos 0,8 s o pescoço dispara, a boca escancara e o jato sai. Para onde ele vai é o jogo que aponta."""
        p = Somada(self); a = K(t, (0, 0), (.45, .85), (.7, 1.06), (.8, .1), (.86, 0), (1.4, 0)); b = K(t, (.72, 0), (CUSPE, .9), (.86, 1.05), (1.0, .55), (1.18, -.1), (1.4, 0)); q = math.sin(t * 2 * math.pi * 7) * morro(t, .15, .75)
        p.peito(6 * a - 7 * b + .3 * q); p.pescoco(8 * a - 16 * b + .6 * q, 0, 0, -16 * a + 13 * b + .8 * q, 0, 0, 20 * a - 6 * b); p.boca(K(t, (0, 0), (.2, -4), (.68, -3), (CUSPE, 30), (.9, 36), (1.05, 18), (1.4, 0)))
        p.papo(K(t, (.05, 0), (.4, .9), (.62, 1.05), (.74, .55), (.84, 0)) + .05 * q, K(t, (.25, 0), (.6, .95), (.74, 1.1), (.85, 0)) + .05 * q); p.abdomen(5 * a - 8 * b); [p.braco(l, 8 * a - 12 * b, 5 * a + 8 * b, 6 * a, 0, 5 * a, 0, 12 * a + 16 * b) for l in LADOS]; return p
    def call(self, t):
        """O rosnado: ergue o pescoço, abre a boca aos poucos com a cabeça a tremer, e a baixa de novo."""
        p = Somada(self); a = L(t, (0, 0), (.45, 1), (1.15, 1), (1.6, 0)); q = math.sin(t * 2 * math.pi * 8) * morro(t, .35, 1.25); p.peito(4 * a); p.pescoco(10 * a + .4 * q, 0, 0, -4 * a + .8 * q, 0, 1.0 * q, 6 * a); p.boca(24 * a + 1.4 * q); p.abdomen(6 * a, 0); [p.braco(l, 10 * a, 9 * a, 8 * a, 0, 6 * a, 0, 20 * a) for l in LADOS]; return p
    def flinch(self, t):
        """Leva o tranco: o peito cede, a cabeça é jogada para o lado e os braços se encolhem."""
        p = Somada(self); a = K(t, (0, 0), (.08, 1), (.22, .65), (.5, 0)); b = K(t, (0, 0), (.06, 1), (.17, .6), (.32, -.14), (.5, 0)); p.peito(7 * a, -5 * a, 3 * a); p.pescoco(12 * b, 15 * b, 0, 12 * b, 10 * b, 13 * b, 8 * b); p.boca(24 * max(0, b)); p.abdomen(7 * a, 9 * a); [p.braco(l, 14 * a, 8 * a, 16 * a, 0, 12 * a, 0, 18 * a) for l in LADOS]; return p
    def death(self, t):
        """Ele se ergue com o golpe, as patas cedem e desaba de barriga; a cabeça cai por último, e então as oito patas se encolhem junto do corpo, como as de uma aranha, com um último tremor."""
        p = Pose(self); a = suave(t / .2); c = min(1.0, max(0.0, (t - .2) / .42)) ** 1.9; i = baque(t, .62); n = min(1.0, max(0.0, (t - .72) / .48)) ** 2; h = baque(t, 1.2, .8); e = suave((t - 1.15) / .7); w = math.sin(t * 2 * math.pi * 6) * morro(t, 1.75, 2.15) * .7
        p.corpo(4 * a * (1 - c) + 1.0 * i, 0, 2.2 * morro(t, .1, .6) + .8 * i + .6 * h, -12.0 * c + .9 * a * (1 - c) + 1.0 * abs(i) * (t > .62)); p.peito(7 * a * (1 - c) - 5 * c + 2 * i); p.abdomen(8 * a * (1 - c) + 5 * max(0, i) - .5 * c, 7 * suave((t - .7) / .8)); s1 = 1 - n
        p.pescoco((14 * a - 8 * i - 6 * c) * s1, -6 * a * s1, 0, (8 * a - 5 * c) * s1, 0, 0, 8 * a * s1); [p.orienta(o, x + 4 * max(0, h) * (t > 1.2), y, z, n) for o, x, y, z in (("pescoco1", -66, 16, 0), ("pescoco2", -54, 26, 0), ("cabeca", 5, 34, 6))]; p.boca(K(t, (0, 0), (.2, 34), (.7, 20), (1.1, 26), (1.24, -4), (1.4, 2), (2.4, 4)))
        for l, d in (("_d", 0), ("_e", .06)): q = suave((t - .3 - d) / .32); p.braco(l, 20 * a * (1 - q) + 34 * q - 6 * e, 8 * a + 12 * q - 8 * e, 10 * a * (1 - q) - 10 * q + 14 * e, -10 * e, 10 * a * (1 - q) + 20 * q - 34 * e, 0, 14 * a * (1 - q) + 6 * q - 30 * e + 6 * w)
        for k, l in enumerate(PATAS):          # escorregam para fora e depois se dobram rentes ao corpo, com o joelho para cima
            q = suave((t - (.12 if l[0] == "m" else .18)) / .45); u = suave((t - 1.12 - .07 * k) / .5); p.abre(l, 8.6 * q * (1 - u) + (2.6 + .6 * w) * u, (2.4 * math.sin(math.pi * u)) + .4 * max(0, w) * u, (-12.6 if l[0] == "m" else 11.4) * u)
        if t > 1.55: p.fechados.add("palpebra")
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
