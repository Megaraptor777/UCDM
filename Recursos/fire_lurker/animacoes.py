"""
As animações do Fire Lurker. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

As patas têm cada uma o seu alvo, resolvido por cinemática inversa: o pé que carrega o corpo fica preso no chão. `walk`, `run` e `climb` andam pela distância
percorrida (`passada`, unidades por volta). As de SOMADAS só mexem no peito, nos pescoços, nas cabeças, nos braços e no abdômen: o jogo as soma ao que as patas
estiverem fazendo, e as de uma cabeça (as que terminam em _e ou _d) não prendem a outra. As mordidas têm três variantes que fecham a boca em lugares medidos: o jogo
as mistura para ela fechar onde está a presa. Os tempos são os do FireLurkerEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import GIRO, PATA, PERNA, PESCOCO, DESCE, Modelo, euler, na_pata, rot, uni
LADOS = ("_e", "_d"); PATAS = [k + l for k in "mt" for l in LADOS]
FECHA, GARRA = .55, .45          # a boca se fecha; as garras rasgam
FOGO, FIM_FOGO, SOPRO = .8, 2.8, 3.3
MORDIDAS = dict(near=((0, 10.0, -33.0), -54), far=((0, 14.0, -49.0), -30), up=((0, 50.0, -42.0), 28))          # onde a boca se fecha e para onde o focinho aponta
SOMADAS = tuple(f"bite_{k}{l}" for k in MORDIDAS for l in LADOS) + ("claw", "breath_e", "breath_d", "snap", "flinch")
_R = rot(0, GIRO, 0) @ rot(DESCE, 0, 0); BOCA = np.array(PESCOCO["cabeca"]) + _R @ np.array((0, -.6, -15.2)); GOELA = np.array(PESCOCO["cabeca"]) + _R @ np.array((0, -.4, -6.0))          # as da cabeça direita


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
def outra(l): return "_d" if l == "_e" else "_e"


class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b; self.fechados = set(); self.alvo = {l: [na_pata(l[0], *PATA["pe"]), 0.0] for l in PATAS}          # a junta do pé (do lado direito) e quanto ela está presa ao corpo
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def pescoco(self, l, x=0, fora=0, z=0, cab=0, cab_fora=0, cab_z=0, curva=0):
        """x+ ergue; `fora` afasta da outra cabeça; `curva` dobra o pescoço em S: a base vai para trás e o meio para a frente."""
        s = -sinal(l); self.soma("pescoco1" + l, x * .5 + curva, s * fora * .5, s * z * .5); self.soma("pescoco2" + l, x * .5 - curva, s * fora * .5, s * z * .5); return self.soma("cabeca" + l, cab, s * cab_fora, s * cab_z)
    def boca(self, l, a):
        """Quantos graus a boca abre além da imagem (-6 = fechada), no eixo da própria cabeça."""
        Y = rot(0, sinal(l) * GIRO, 0); self.soma("mandibula" + l, *euler(Y @ rot(-a, 0, 0) @ Y.T)); return self.soma("lingua" + l, max(0, a) * .2)
    def braco(self, l, sobe=0, fora=0, cot=0, cot_fora=0, mao=0, mao_fora=0, dedos=0):
        """`sobe`, `cot` e `mao` erguem cada junta; `dedos` os abre (+) ou fecha (-)."""
        s = -sinal(l); self.soma("braco" + l, sobe, s * fora); self.soma("antebraco" + l, cot, s * cot_fora); self.soma("mao" + l, mao, s * mao_fora); [self.soma(f"dedo{i}{l}", dedos * .6, s * dedos * (.12, -.12)[i]) and self.soma(f"dedo{i}p{l}", dedos * .6) for i in (0, 1)]; return self.soma("polegar" + l, dedos * .5)
    def abdomen(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.1):
        """x+ levanta a ponta; com `fase`, uma onda corre da raiz para a ponta."""
        for i, k in enumerate((.9, .9, 1.1, 1.1)): self.soma(f"abdomen{i + 1}", -x * k / 4, y * k / 4); fase is None or self.soma(f"abdomen{i + 1}", -onda_x * k / 4 * onda(fase, atraso * (i + 1)), onda_y * k / 4 * onda(fase, atraso * (i + 1)))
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
    def tamanho(self, o): return np.array((1.09, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o FireLurkerRenderer
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta do meio para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A = self.mundo(self.b.m.PAI[o1])[0]; q = self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 1.0)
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
        self.AW, self.DW, self.AR, self.DR, self.AC, self.DC = 5.2, .62, 9.0, .46, 6.4, .66; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, climb=2 * self.AC / self.DC)
        mordidas = {f"bite_{k}{l}": (lambda t, k=k, l=l: self.bite(t, k, l), 1.1, "once") for k in MORDIDAS for l in LADOS}
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), climb=(self.climb, 1.0, "loop"), swim=(self.swim, 1.6, "loop"), **mordidas, claw=(self.claw, 1.0, "once"), breath_e=(lambda t: self.breath(t, "_e"), SOPRO, "once"), breath_d=(lambda t: self.breath(t, "_d"), SOPRO, "once"),
                          snap=(self.snap, 2.4, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 3.2, "hold"))
    def pose(self, n, t):
        p = self.LISTA[n][0](t); self.chao = n != "climb"; return p if n in SOMADAS else p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado; `breath` é com as duas cabeças."""
        if n != "breath" and n not in SOMADAS: return self.pose(n, t)
        p = self.idle(t); [p.soma(o, *v) for k in (("breath_e", "breath_d") if n == "breath" else (n,)) for o, v in self.LISTA[k][0](t).items()]; self.chao = True; return p.resolve()
    def alcanca(self, alvo, mira):
        """Os giros (peito, pescoço, cabeça; x e y de cada um) da cabeça direita para a boca fechar em `alvo`, com o focinho reto a `mira` graus."""
        from scipy.optimize import least_squares
        O = ("peito", "pescoco1_d", "pescoco2_d", "cabeca_d"); base = euler(_R)
        def erro(v):
            p = Pose(self); [p.soma(o, *a) for o, a in zip(O, np.reshape(v, (4, 2)))]; q = p.ponto("cabeca_d", BOCA) - alvo; F = p.mundo("cabeca_d")[0] @ _R @ np.array((0, 0, -1.0)); m = math.radians(mira); return [*(q * 3), *((F - (0, math.sin(m), -math.cos(m))) * 25), *(v * np.tile((.12, .22), 4))]
        r = least_squares(erro, [-10, 0, -20, 5, -15, 5, -5, 0], bounds=([-34, -14] + [-75, -45] * 2 + [-80, -45], [16, 14] + [45, 45] * 2 + [60, 45])); return [round(float(x), 2) for x in r.x]

    def idle(self, t):
        """Respira, cada pescoço no seu ritmo, os dedos se mexem e o abdômen pulsa. Para onde cada cabeça olha, e quando pisca, é o jogo que decide."""
        p = Pose(self); f = t / 8; r = onda(2 * f); p.corpo(.4 * r, 0, .5 * onda(f), .4 * r - .2, 0, .35 * onda(f)); p.peito(1.6 * onda(2 * f, .06)); p.abdomen(2.5 * onda(2 * f, .3), 0, f, 7, 3, .12)
        for l, d, n in (("_e", 0, 1), ("_d", .37, 1)): p.pescoco(l, 2.2 * onda(2 * f, .15 + d), 2.5 * onda(f, d), 1.5 * onda(f, .3 + d), -2.0 * onda(2 * f, .25 + d), 2 * onda(f, .2 + d), 2 * onda(f, .5 + d), 2.0 * onda(f, d * 2)); p.boca(l, -3.0 + 2.2 * onda(2 * f, .2 + d)); p.braco(l, 2.0 * onda(2 * f, .1 + d), 1.5 * onda(f, d), 3.0 * onda(2 * f, .2 + d), 0, 4 * onda(2 * f, .3 + d), 0, 6 * onda(3 * f, d) - 2)
        return p

    def passo(self, p, l, f, A, dur, alto, base=(0, 0)):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar volta por cima. `base`: quanto ele pisa mais para fora e mais para trás."""
        f %= 1; p.pe(l, (base[0], 0, base[1]))
        if f < dur: u = f / dur; k, y = 1 - 2 * u, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .85)
        p.pe(l, (0, y, -A * k))
    FASES = dict(m_d=0, t_e=.06, m_e=.5, t_d=.56)
    def walk(self, t):
        """O andar: as patas em pares cruzados, o corpo ondula, e os pescoços compensam atrasados, um depois do outro."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .12)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AW, self.DW, 3.6, (0, -1.0 if l[0] == "m" else 0))
        p.corpo(.8 * b, 2.2 * a, 1.6 * a, -.6 + .5 * b, 0, .5 * a); p.peito(1.2 * onda(2 * t, .2), -2.6 * a, -1.2 * a); p.abdomen(1 + 1.5 * onda(2 * t, .3), 0, t, 15, 0)
        for l, d in (("_e", 0), ("_d", .12)): p.pescoco(l, -2 - 2.2 * onda(2 * t, .28 + d), 1.5 * onda(t, .2 + d), 1.5 * onda(t, .1), 1.5 + 2.2 * onda(2 * t, .36 + d), 0, 0, 1.5 * onda(2 * t, .2 + d)); p.boca(l, -3 + 1.5 * onda(2 * t, .4 + d))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 5 * onda(t, .5 + d), 2, 5 * onda(t, .58 + d), 0, 6 * onda(t, .68 + d), 0, -3 + 5 * onda(t, .7 + d))
        return p
    def run(self, t):
        """A caçada: passadas compridas e baixas, o peito e os pescoços esticados para a presa, as garras abertas à frente."""
        p = Pose(self); a, b = onda(t, .05), onda(2 * t, .1)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AR, self.DR, 5.0, (-1.0, -1.0 if l[0] == "m" else -.5))
        p.corpo(-3 + 1.4 * b, 3.4 * a, 2.4 * a, -2.2 + .8 * b, 0, .8 * a); p.peito(-7 + 2.0 * onda(2 * t, .18), -4.0 * a, -1.8 * a); p.abdomen(5 + 3 * onda(2 * t, .3), 0, t, 24, 0)
        for l, d in (("_e", 0), ("_d", .14)): p.pescoco(l, -17 - 3 * onda(2 * t, .26 + d), 2 + 2 * onda(t, .2 + d), 2 * onda(t, .1), 21 + 3 * onda(2 * t, .34 + d), 0, 0, -3 + 2 * onda(2 * t, .2 + d)); p.boca(l, 3 + 3 * onda(2 * t, .4 + d))
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 20 + 7 * onda(t, .5 + d), 4, 4 + 7 * onda(t, .58 + d), 0, 14 + 7 * onda(t, .68 + d), 0, 16 + 4 * onda(t, .7 + d))
        return p
    def climb(self, t):
        """Na parede (que aqui é o chão: o jogo é que o vira): colado a ela, as patas bem abertas cravam uma de cada vez, as mãos se revezam agarrando mais acima e os pescoços se dobram para olhar para cima."""
        p = Pose(self); a = onda(t, .05)
        for l, d in dict(m_d=0, t_e=.25, m_e=.5, t_d=.75).items(): self.passo(p, l, t + d, self.AC, self.DC, 3.4, (3.2, -4.5 if l[0] == "m" else 1.0))
        p.corpo(0, 3.4 * a, 1.5 * a, -6.2 + .4 * onda(4 * t), 0, .9 * a); p.peito(-9, -3.6 * a, 0); p.abdomen(-7, 0, t, 14, 0)
        for l, d in (("_e", 0), ("_d", .2)): p.pescoco(l, 2 + 2 * onda(2 * t, d), 3, 0, 12 + 2 * onda(2 * t, .1 + d), 0, 0, 5); p.boca(l, -3)
        for l, d in (("_d", .5), ("_e", 0)):          # a mão no chão vai para trás com o corpo; no ar, volta para a frente
            f = (t + d) % 1; k = 1 - 2 * f / .62 if f < .62 else -1 + 2 * suave((f - .62) / .38); y = 0 if f < .62 else math.sin(math.pi * (f - .62) / .38); g = sinal(l); o = ("braco" + l, "antebraco" + l, "mao" + l); P = self.m.PIVO; u = P[o[1]] - P[o[0]]; v = uni(P[o[2]] - P[o[0]]); e = uni(u - v * (u @ v))
            p.membro(*o, np.array((g * (15.5 - 1.5 * y), 7.4 + 5.5 * y, -21.0 - 6.0 * k)), np.array((g * .8, .6, .5)), np.cross(e, v)); p.orienta(o[2], 24 + 12 * y, -g * 4); p.braco(l, dedos=20 - 6 * y)
        return p
    def swim(self, t):
        """Nada na lava: as patas remam em pares cruzados por baixo, o abdômen empurra como um leme e os pescoços vão erguidos, com as cabeças secas."""
        p = Pose(self); f = t / 1.6; a = onda(f); p.corpo(5 + 2 * onda(f, .2), 2 * a, 2.0 * a, .8 * onda(2 * f, .1)); p.peito(9 + 1.5 * onda(2 * f, .3)); p.abdomen(-4, 0, f, 34, 5, .13)
        for l, d in self.FASES.items():          # a braçada: volta recolhida, empurra aberta
            u = (f + d) % 1; w = onda(u); r = math.cos(2 * math.pi * u); p.abre(l, -4.5 - 3.0 * r, 3.0 + 3.4 * r, 0, 1); p.pe(l, (0, 0, 2.5 - 7.5 * w), 1)
        for l, d in (("_e", 0), ("_d", .3)): p.pescoco(l, 5 + 3 * onda(2 * f, .2 + d), 3 + 2 * onda(f, d), 0, -12 - 3 * onda(2 * f, .3 + d), 0, 0, 5); p.boca(l, -4 + 2 * onda(f, d))
        for l, d in (("_d", 0), ("_e", .5)): u = onda(f, d); r = math.cos(2 * math.pi * (f - d)); p.braco(l, 2 + 17 * u, 6 + 5 * r, 10 + 12 * r, 0, -8 + 12 * u, 0, 12)
        return p

    def bite(self, t, onde, l):
        """A cabeça recua com a boca escancarada, avisando; o pescoço inteiro dispara e a boca se fecha em 0,55 s; sacode a presa e volta. A outra se afasta."""
        p = Somada(self); s = sinal(l); o = outra(l); v = self.bote[onde]; a = K(t, (0, 0), (.26, 1), (.38, 1.06), (.52, .05), (.6, 0), (1.1, 0)); b = K(t, (.37, 0), (.48, .7), (FECHA, 1), (.62, 1.03), (.76, .85), (1.1, 0)); q = math.sin((t - FECHA) * 32) * morro(t, FECHA + .03, .92); tre = math.sin(t * 60) * morro(t, .18, .42)
        p.peito(6 * a + v[0] * b, s * (4 * a + v[1] * b), 0); p.pescoco(l, 4 * a, 5 * a, 0, -9 * a + .6 * tre, -3 * a + 6 * q, 5 * q, 15 * a)
        for n, k in zip(("pescoco1", "pescoco2", "cabeca"), (2, 4, 6)): p.soma(n + l, v[k] * b, s * v[k + 1] * b)
        p.boca(l, K(t, (0, 0), (.24, 30), (.40, 40), (.49, 37), (FECHA, -3.5), (.8, -3.5), (1.1, 0))); p.pescoco(o, 7 * a - (v[0] * .55) * b, 6 * a + 9 * b, 0, -4 * a + 3 * b, -4 * b, 0, 4 * a); p.boca(o, 6 * a)
        p.abdomen(7 * a - 3 * b, s * -5 * b); [p.braco(k, 9 * a - (v[0] * .6) * b, 4 * a, 8 * a, 0, 8 * a, 0, 14 * a) for k in LADOS]; return p
    def claw(self, t):
        """De perto: ergue o peito e os dois braços, com as garras abertas, e rasga para baixo e para dentro; as cabeças se afastam para dar lugar."""
        p = Somada(self); a = K(t, (0, 0), (.24, 1), (.33, 1.05), (.45, .05), (.52, 0), (1.0, 0)); b = K(t, (.31, 0), (.40, .7), (GARRA, 1), (.54, 1.03), (.68, .8), (1.0, 0)); p.peito(11 * a - 7 * b)
        for l in LADOS: p.braco(l, 52 * a + 2 * b, 24 * a - 17 * b, 26 * a - 18 * b, 10 * a - 34 * b, 34 * a - 22 * b, -8 * b, 34 * a - 16 * b); p.pescoco(l, 2 * a + 5 * b, 7 * a + 4 * b, 0, -13 * a - 8 * b, 0, 0, 5 * a); p.boca(l, 26 * a + 14 * b)
        p.abdomen(8 * a - 4 * b); return p
    def breath(self, t, l):
        """A garganta se enche (o pescoço recua em S, de boca fechada, e ela acende por fora); aos 0,8 s a boca escancara e o fogo sai até 2,8 s, com a cabeça a tremer. Para onde ele vai é o jogo que aponta."""
        p = Somada(self); a = K(t, (0, 0), (.5, 1), (.7, 1.06), (.84, 0), (SOPRO, 0)); b = L(t, (.7, 0), (.86, 1), (FIM_FOGO, 1), (SOPRO, 0)); j = L(t, (FOGO - .04, 0), (FOGO + .06, 1), (FIM_FOGO - .05, 1), (FIM_FOGO + .08, 0)); q = j * math.sin(t * 2 * math.pi * 10)
        p.peito(5 * a - 3 * b + .2 * q); p.pescoco(l, 7 * a - 9 * b + .4 * q, 3 * a, 0, -13 * a + 4 * b + .6 * q, 0, 0, 17 * a - 2 * b); p.boca(l, K(t, (0, 0), (.2, -3), (.66, -3), (.8, 28), (.95, 32), (2.75, 31), (2.92, 6), (SOPRO, 0)) + .9 * q); p.abdomen(5 * a - 2 * b + .4 * q); [p.braco(k, 3 * a, 2 * a, 4 * a, 0, 5 * b, 0, 6 * b) for k in LADOS]; return p
    def snap(self, t):
        """As duas se estranham: a esquerda se vira e tenta morder a outra, que se encolhe, devolve a bocada, e cada uma vira o rosto."""
        p = Somada(self); x = L(t, (0, 0), (.35, 1), (1.7, 1), (2.4, 0)); a = K(t, (.25, 0), (.5, 1), (.62, 0), (1, 0)); b = K(t, (.5, 0), (.66, 1), (.85, .2), (1.1, 0)); c = K(t, (.85, 0), (1.1, 1), (1.22, 0), (1.6, 0)); d = K(t, (1.1, 0), (1.26, 1), (1.45, .2), (1.75, 0)); w = L(t, (1.35, 0), (1.75, 1), (1.95, 1), (2.4, 0))
        p.pescoco("_e", 6 * a + 5 * d, 9 * x * (1 - w) + 5 * a - 12 * b + 9 * d, 0, 4 * a - 5 * b, -48 * x * (1 - w) + 16 * w + 6 * d, 4 * a, 6 * a); p.boca("_e", K(t, (.2, 0), (.45, 28), (.6, 32), (.68, -3), (1.0, -3), (1.15, 14), (1.5, 0)))
        p.pescoco("_d", 4 * c + 7 * b, 7 * x * (1 - w) + 13 * b + 5 * c - 12 * d, 0, 4 * c - 5 * d, -44 * x * (1 - w) + 20 * w + 8 * b, 4 * c, 6 * c + 3 * b); p.boca("_d", K(t, (.4, 0), (.6, 12), (.85, 6), (1.05, 28), (1.2, 32), (1.28, -3), (1.6, -3), (1.9, 0))); p.peito(0, 1.5 * b - 1.5 * d); return p

    def flinch(self, t):
        """Leva o tranco: o peito cede, cada cabeça é jogada para um lado e os braços se encolhem."""
        p = Somada(self); a = K(t, (0, 0), (.08, 1), (.22, .65), (.5, 0)); b = K(t, (0, 0), (.06, 1), (.17, .6), (.32, -.14), (.5, 0)); c = K(t, (.03, 0), (.11, 1), (.24, .55), (.38, -.12), (.5, 0)); p.peito(7 * a, -4 * a, 2 * a); p.pescoco("_e", 12 * b, 13 * b, 6 * b, 9 * b, 14 * b, 10 * b, 5 * b); p.pescoco("_d", 15 * c, 6 * c, -4 * c, 6 * c, -12 * c, -8 * c, 7 * c)
        p.boca("_e", 20 * b if b > 0 else 0); p.boca("_d", 26 * c if c > 0 else 0); p.abdomen(9 * a, 10 * a); [p.braco(l, 14 * a, 8 * a, 16 * a, 0, 12 * a, 0, 18 * a) for l in LADOS]; return p
    def death(self, t):
        """As patas cedem e ele desaba de barriga; a cabeça esquerda se apaga primeiro e tomba para o lado; a direita ainda se ergue, olha para ela, e cai também."""
        p = Pose(self); a = suave(t / .2); c = min(1.0, max(0.0, (t - .2) / .42)) ** 1.9; i = baque(t, .62); k = min(1.0, max(0.0, (t - .85) / .5)) ** 2; j = baque(t, 1.35, .8); u = suave((t - .95) / .4) * (1 - suave((t - 1.95) / .3)); n = min(1.0, max(0.0, (t - 1.95) / .55)) ** 2; h = baque(t, 2.5, .8)
        p.corpo(4 * a * (1 - c) + 1.2 * i, 0, 2.2 * morro(t, .1, .6) + .8 * i + 1.0 * j - 1.0 * h, -13.1 * c + .9 * a * (1 - c) + 1.2 * abs(i) * (t > .62)); p.peito(6 * a * (1 - c) - 6 * c + 2 * i); p.abdomen(8 * a * (1 - c) - 3 * c + 6 * max(0, i), 10 * suave((t - .8) / .8)); s0 = 1 - k
        p.pescoco("_e", 10 * a * s0 - 6 * i * s0, 8 * a * s0, 0, 8 * a * s0 - 8 * c * s0, 0, 0, 6 * a * s0); [p.orienta(o, x + 5 * max(0, j) * (t > 1.35), y, z, k) for o, x, y, z in (("pescoco1_e", -84, 34, 0), ("pescoco2_e", -74, 58, 0), ("cabeca_e", 11, 78, 0))]; p.boca("_e", K(t, (0, 0), (.2, 30), (.7, 18), (1.1, 12), (1.3, -5), (1.5, 1), (3.2, 2)))
        s1 = 1 - n; p.pescoco("_d", (10 * a - 8 * i - 6 * c + 12 * u) * s1, 6 * a * s1, 0, (8 * a - 5 * c - 14 * u) * s1, -40 * u * s1, 0, 6 * a * s1 + 5 * u * s1); [p.orienta(o, x + 5 * max(0, h) * (t > 2.5), y, z, n) for o, x, y, z in (("pescoco1_d", -86, -18, 0), ("pescoco2_d", -73, -26, 0), ("cabeca_d", 13, -30, 0))]; p.boca("_d", K(t, (0, 0), (.22, 34), (.8, 14), (1.5, 8), (1.9, 30), (2.2, 20), (2.44, -5), (2.65, 1), (3.2, 2)))
        for l, d in (("_d", 0), ("_e", .06)): q = suave((t - .3 - d) / .32); p.braco(l, 20 * a * (1 - q) + 40 * q, 8 * a + 16 * q, 10 * a * (1 - q) - 14 * q, 4 * q, 10 * a * (1 - q) + 28 * q, 0, 14 * a * (1 - q) + 6 * q)
        for l in PATAS: q = suave((t - (.12 if l[0] == "m" else .18)) / .45); p.abre(l, 4.6 * q, 0, 0)
        p.fechados |= {f"palpebra{l}" for l, x in (("_e", 1.3), ("_d", 2.45)) if t > x}; return p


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
