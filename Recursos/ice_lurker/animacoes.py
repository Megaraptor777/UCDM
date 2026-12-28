"""
As animações do Ice Lurker. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é
-x, a frente é -z.

As quatro patas têm cada uma o seu alvo, resolvido por cinemática inversa: o pé que carrega o corpo fica preso no chão. `walk`, `run` e `climb` andam pela distância
percorrida (`passada`, unidades por volta). As de SOMADAS só mexem no peito, no pescoço, na cabeça, nos braços e no abdômen: o jogo as soma ao que as patas estiverem
fazendo. A mordida tem três variantes que fecham a boca em lugares medidos: o jogo as mistura para ela fechar onde está a presa. Os tempos são os do IceLurkerEntity
(20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import G_FOC, PATA, PERNA, Modelo, euler, na_pata, no_focinho, rot, uni
LADOS = ("_e", "_d"); PATAS = [k + l for k in "mt" for l in LADOS]
FECHA, GARRA = .55, .45          # a boca se fecha; a garra rasga
SOPRO, ACABA = .8, 2.8          # o gelo começa a sair da boca, e para
MORDIDAS = dict(near=((0, 12.0, -34.0), -58), far=((0, 15.0, -49.0), -34), up=((0, 53.0, -42.0), 24))          # onde a boca se fecha e para onde o focinho aponta
SOMADAS = tuple(f"bite_{k}" for k in MORDIDAS) + ("claw_e", "claw_d", "breath", "call", "flinch")
_R = rot(G_FOC, 0, 0); BOCA = no_focinho(0, 2.6, -2.9); GOELA = no_focinho(0, 11.0, -3.0)
PESCO = ("pescoco1", "pescoco2", "pescoco3")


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
        for o, k, c in zip(PESCO, (.4, .35, .25), (1, -.35, -.65)): self.soma(o, x * k + curva * c, y * k, z * k)
        return self.soma("cabeca", cab, cab_y, cab_z)
    def boca(self, a): """Quantos graus a boca abre além da imagem (-3.5 = fechada)."""; self.soma("mandibula", -a); return self.soma("lingua", max(0, a) * .2)
    def braco(self, l, sobe=0, fora=0, cot=0, cot_fora=0, mao=0, mao_fora=0, dedos=0):
        """`sobe`, `cot` e `mao` erguem cada junta; `dedos` os abre (+) ou fecha (-)."""
        s = -sinal(l); self.soma("braco" + l, sobe, s * fora); self.soma("antebraco" + l, cot, s * cot_fora); self.soma("mao" + l, mao, s * mao_fora)
        for i in range(2): self.soma(f"dedo{i}{l}", dedos * .6, s * dedos * (.22, -.22)[i]); self.soma(f"dedo{i}p{l}", dedos * .6)
        self.soma("polegarp" + l, dedos * .4); return self.soma("polegar" + l, dedos * .3, 0, s * dedos * .4)
    def abdomen(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.09):
        """x+ levanta a ponta; com `fase`, uma onda corre da cintura para a ponta."""
        for i, (o, k) in enumerate(zip(("cintura", "abdomen1", "abdomen2", "abdomen3", "abdomen4"), (1.5, .7, .9, .9, 1.0))): self.soma(o, -x * k / 5, y * k / 5); fase is None or self.soma(o, -onda_x * k / 5 * onda(fase, atraso * (i + 1)), onda_y * k / 5 * onda(fase, atraso * (i + 1)))
        return self
    def leva(self, l, p, dobra=None, mao=0, lado=0):
        """Leva o pulso a um ponto do modelo (do lado direito dele), com o cotovelo para `dobra`; a mão fica inclinada `mao` graus no mundo."""
        P = self.b.m.PIVO; o = ("braco" + l, "antebraco" + l, "mao" + l); g = np.array((sinal(l), 1, 1)); u = P[o[1]] - P[o[0]]; v = uni(P[o[2]] - P[o[0]]); e = uni(u - v * (u @ v))
        self.membro(*o, np.array(p, float) * g, np.array(dobra or (.5, -1, .5), float) * g, np.cross(e, v)); return self.orienta(o[2], mao, -g[0] * lado)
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
    def tamanho(self, o): return np.array((1.055, 1, 1)) if o in self.fechados else np.ones(3)          # as pálpebras: no jogo, quem as fecha é o IceLurkerRenderer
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
        self.AW, self.DW, self.AR, self.DR, self.AC, self.DC = 5.2, .64, 8.4, .44, 5.8, .68; self.passada = dict(walk=2 * self.AW / self.DW, run=2 * self.AR / self.DR, climb=2 * self.AC / self.DC)
        mordidas = {f"bite_{k}": (lambda t, k=k: self.bite(t, k), 1.1, "once") for k in MORDIDAS}
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), run=(self.run, 1.0, "loop"), climb=(self.climb, 1.0, "loop"), swim=(self.swim, 1.6, "loop"), fall=(self.fall, 1.0, "loop"), land=(self.land, .6, "once"),
                          **mordidas, claw_e=(lambda t: self.claw(t, "_e"), 1.0, "once"), claw_d=(lambda t: self.claw(t, "_d"), 1.0, "once"), breath=(self.breath, 3.3, "once"), call=(self.call, 1.6, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 3.0, "hold"))
    def pose(self, n, t):
        p = self.LISTA[n][0](t); self.chao = n != "climb"; return p if n in SOMADAS else p.resolve()
    def mostra(self, n, t):
        """Para as folhas: as somadas aparecem sobre ele parado."""
        if n not in SOMADAS: return self.pose(n, t)
        p = self.idle(0); [p.soma(o, *v) for o, v in self.LISTA[n][0](t).items()]; self.chao = True; return p.resolve()
    def alcanca(self, alvo, mira):
        """Quanto dobram (peito, as três juntas do pescoço, cabeça) para a boca fechar em `alvo`, com o focinho reto a `mira` graus."""
        from scipy.optimize import least_squares
        O = ("peito", *PESCO, "cabeca")
        def erro(v):
            p = Pose(self); [p.soma(o, a) for o, a in zip(O, v)]; q = p.ponto("cabeca", BOCA) - alvo; F = p.mundo("cabeca")[0] @ _R @ np.array((0, 0, -1.0)); m = math.radians(mira); return [*(q * 3), *((F - (0, math.sin(m), -math.cos(m))) * 25), *(v * .1), *(np.diff(v[1:4]) * .12)]
        r = least_squares(erro, [-10, -20, -15, -10, -5], bounds=([-24, -62, -58, -58, -62], [14, 40, 40, 40, 58])); return [round(float(x), 2) for x in r.x]

    def idle(self, t):
        """Respira fundo e devagar, a cada 4 s (o bafo sai quando o peito desce), balança de um lado para o outro como um louva-a-deus e, uma vez por volta, esfrega as mãos, como quem afia as garras. Para onde ele olha, e quando pisca, é o jogo que decide."""
        p = Pose(self); f = t / 8; r = onda(2 * f); s = onda(f); p.corpo(.5 * r, .8 * s, 1.0 * s, .45 * r - .3, 0, .9 * s); p.peito(2.0 * onda(2 * f, .05), -.8 * s, -.6 * s); p.abdomen(1.6 * onda(2 * f, .32), 0, f, 5, 3.5)
        p.pescoco(-1.8 * onda(2 * f, .12), 2.6 * onda(f, .1), -1.4 * s, .6 * onda(2 * f, .2), -2.0 * onda(f, .16), 1.2 * onda(f, .45), 2.6 * onda(2 * f, .1)); p.boca(-1.4 + 1.6 * onda(2 * f, .33))
        w = suave((t - 4.6) / .7) * suave((7.6 - t) / .7)
        for l, d in (("_d", 0), ("_e", .5)):
            u = math.sin(2 * math.pi * (1.5 * t + d)) * w; p.braco(l, 1.8 * onda(2 * f, .1), 0, 1.6 * onda(2 * f, .2), 0, 2.4 * onda(2 * f, .3 + d * .2), 0, 4 * onda(2 * f, .1 + d) * (1 - w))
            p.braco(l, 5 * w + 6 * u, -9 * w, 9 * w + 7 * u, -27 * w, -4 * w - 8 * u, -12 * w, 7 * w + 9 * u)
        return p

    def passo(self, p, l, f, A, dur, alto, base=(0, 0)):
        """Um pé na fase f (0 = toca o chão à frente): no chão vai para trás com o corpo, no ar volta por cima. `base`: quanto ele pisa mais para fora e mais para trás."""
        f %= 1; p.pe(l, (sinal(l) * base[0], 0, base[1]))
        if f < dur: u = f / dur; k, y = 1 - 2 * u, 0.0
        else: u = (f - dur) / (1 - dur); v = -2 * (1 - dur) / dur * .6; k = -(2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); y = alto * math.sin(math.pi * u ** .85)
        p.pe(l, (0, y, -A * k))
    FASES = dict(m_d=0, t_e=.09, m_e=.5, t_d=.59)
    def walk(self, t):
        """Passo largo e pesado: as patas em pares cruzados, a de trás um pouco depois, o corpo joga para o lado que apoia e a cabeça espera por ele."""
        p = Pose(self); a, b = onda(t, .07), onda(2 * t, .14)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AW, self.DW, 4.4, (0, -.8 if l[0] == "m" else .8))
        p.corpo(.9 * b, 2.4 * a, 2.0 * a, -.7 + .6 * b, 0, .8 * a); p.peito(1.4 * onda(2 * t, .22), -2.6 * a, -1.6 * a); p.abdomen(1.5 * onda(2 * t, .34), 0, t, 11, 0)
        p.pescoco(-3 - 1.8 * onda(2 * t, .3), -1.6 * a, -.6 * a, 2.4 + 1.8 * onda(2 * t, .4), 1.8 * a, 0, 1.8 * onda(2 * t, .24)); p.boca(-1.6 + 1.0 * onda(2 * t, .42))
        for l, d in (("_d", .5), ("_e", 0)): p.braco(l, 1 + 6 * onda(t, .06 + d), 1, 1 + 5 * onda(t, .14 + d), 0, 5 * onda(t, .24 + d), 0, 4 * onda(t, .28 + d))
        return p
    def run(self, t):
        """A investida: o corpo se abaixa, o pescoço se deita para a frente com a cabeça reta e parada no ar, e as mãos vão recolhidas junto do peito, prontas para agarrar."""
        p = Pose(self); a, b = onda(t, .06), onda(2 * t, .12)
        for l, d in self.FASES.items(): self.passo(p, l, t + d, self.AR, self.DR, 6.0, (1.0, -1.0 if l[0] == "m" else 1.4))
        p.corpo(-2 + 1.8 * b, 3.4 * a, 2.6 * a, -2.2 + 1.1 * b, 0, .9 * a); p.peito(-7 + 2.2 * onda(2 * t, .2), -4 * a, -2 * a); p.abdomen(5 + 3.4 * onda(2 * t, .32), 0, t, 17, 0)
        p.pescoco(-31 - 3.4 * onda(2 * t, .26), -2.2 * a, 0, 38 + 3 * onda(2 * t, .33), 2.8 * a, 0, -4 + 2 * onda(2 * t, .2)); p.boca(3 + 2.4 * onda(2 * t, .4))
        for l, d in (("_d", .5), ("_e", 0)): p.braco(l, 12 + 8 * onda(t, .06 + d), -3, 26 + 8 * onda(t, .14 + d), -6, -12 + 7 * onda(t, .24 + d), 0, 8 + 6 * onda(t, .28 + d))
        return p
    def climb(self, t):
        """Na parede (que aqui é o chão: o jogo é que o vira): a barriga encostada nela, cada pata crava, segura e se solta por sua vez, as mãos se revezam agarrando mais acima e o pescoço se deita para a cabeça olhar para onde ele sobe."""
        p = Pose(self); a, c = onda(t, .08), onda(2 * t, .1)
        for l, d in dict(m_d=0, t_d=.27, m_e=.5, t_e=.77).items(): self.passo(p, l, t + d, self.AC, self.DC, 3.4, (3.4, -3.0 if l[0] == "m" else 3.0))
        p.corpo(0, 3.4 * a, 1.2 * a, -9.0 + .25 * c, .5 * c, .9 * a); p.peito(-4, -3.8 * a, 0); p.abdomen(-3, 0, t, 13, 0); p.pescoco(-38 + 1.6 * c, -1.6 * a, 0, 44 + 1.6 * onda(2 * t, .2), 2.4 * a, 0, -4); p.boca(-2.4 + .8 * c)
        for l, d in (("_d", .5), ("_e", 0)):          # a mão que segura vai para trás com o corpo; a outra passa por cima e agarra mais à frente
            f = (t + d) % 1; k = 1 - 2 * f / .62 if f < .62 else -1 + 2 * suave((f - .62) / .38); y = 0 if f < .62 else math.sin(math.pi * (f - .62) / .38)
            p.leva(l, (13.6 - 1.6 * y, 5.6 + 4.4 * y, -21.0 - 4.6 * k), (1, .5, .6), 24 + 14 * y, 6); p.braco(l, dedos=20 - 10 * y)
        return p
    def swim(self, t):
        """Na água: cada par de patas empurra de uma vez, o da frente e depois o de trás, o abdômen faz de leme e o pescoço vai erguido."""
        p = Pose(self); f = t / 1.6; a = onda(f, .1); p.corpo(5 + 2.6 * onda(f, .3), 0, 1.4 * a, 1.0 * onda(f, .35)); p.peito(5 + 1.8 * onda(f, .42)); p.abdomen(-1, 0, f, 22, 6, .12)
        for l in PATAS:
            u = f + (0 if l[0] == "m" else .22) + (.05 if l[-1] == "e" else 0); w = onda(u); r = math.cos(2 * math.pi * u); p.abre(l, -4.0 - 3.0 * r, 3.4 + 3.2 * r, 0, 1); p.pe(l, (0, 0, 2.4 - 6.8 * w), 1)
        p.pescoco(6 + 2.6 * onda(f, .5), -1.6 * a, 0, -9 - 2.6 * onda(f, .6), 2 * a, 0, 6); p.boca(-2 + 1.6 * onda(f))
        for l, d in (("_d", 0), ("_e", .5)): u = onda(f, d); r = math.cos(2 * math.pi * (f - d)); p.braco(l, 4 + 15 * u, 5 + 6 * r, 8 + 13 * r, 0, -6 + 12 * u, 0, 10)
        return p
    def fall(self, t):
        """No ar: as patas se abrem e se erguem, as mãos procuram onde se agarrar e a cabeça olha para baixo."""
        p = Pose(self); a, b = onda(t), onda(2 * t, .2); p.corpo(-5 + 1.6 * a, 0, 1.6 * b); p.peito(4 + a); p.abdomen(13 + 3 * b, 4 * a); p.pescoco(-14 + 2 * b, 2 * a, 0, -10 + 2 * a, 0, 0, 4); p.boca(9 + 2 * b)
        for i, l in enumerate(PATAS): p.abre(l, 2.0 + .9 * onda(t, i * .27), .4 + 1.3 * onda(t, .3 + i * .27), 0, 1)
        for l, d in (("_d", 0), ("_e", .5)): p.braco(l, 32 + 9 * onda(t, d), 12, 14 + 9 * onda(t, .2 + d), 0, 12, 0, 22)
        return p
    def land(self, t):
        """O baque: as quatro patas cedem abertas, o peito e o abdômen descem mais um pouco e tudo volta com um balanço."""
        p = Pose(self); a = K(t, (0, .5), (.07, 1), (.21, .7), (.4, -.12), (.6, 0)); b = K(t, (0, 0), (.1, 1), (.25, .5), (.42, -.2), (.6, 0)); p.corpo(-2.4 * b, 0, 0, -7.2 * a); p.peito(-6 * b); p.abdomen(-9 * b + 6 * max(0, a - b)); p.pescoco(-15 * b, 0, 0, 11 * b, 0, 0, 6 * b); p.boca(10 * max(0, b))
        for l in PATAS: p.abre(l, 4.6 * max(0, a), 0, 0)
        for l in LADOS: p.braco(l, 20 * max(0, a) - 10 * b, 9 * a, 9 * a, 0, 8 * a, 0, 18 * a)
        return p

    def bite(self, t, onde):
        """O pescoço se encolhe em S e a boca se abre, avisando; ele inteiro dispara e a boca se fecha em 0,55 s; puxa a presa para si, com um tranco, e volta."""
        p = Somada(self); v = self.bote[onde]; a = K(t, (0, 0), (.27, 1), (.38, 1.08), (.52, .05), (.6, 0), (1.1, 0)); b = K(t, (.36, 0), (.47, .66), (FECHA, 1), (.63, 1.03), (.74, .72), (.84, .66), (1.1, 0)); q = math.sin((t - FECHA) * 24) * morro(t, FECHA, .92); tre = math.sin(t * 70) * morro(t, .2, .42)
        p.peito(5 * a + v[0] * b, 1.5 * q); p.pescoco(9 * a, 4 * q, 0, -14 * a + .5 * tre, 4 * q, 7 * q, 19 * a)
        for n, k in zip((*PESCO, "cabeca"), v[1:]): p.soma(n, k * b)
        p.boca(K(t, (0, 0), (.25, 26), (.40, 36), (.49, 33), (FECHA, -3.5), (.86, -3.5), (1.1, 0))); p.abdomen(5 * a - 3 * b, 3 * q); [p.braco(k, 8 * a - (v[0] * .6) * b + 5 * b, 5 * a, 10 * a + 6 * b, 0, 6 * a, 0, 14 * a + 8 * b) for k in LADOS]; return p
    def claw(self, t, l):
        """De perto: o ombro gira para trás, a mão se abre erguida ao lado da cabeça e desce em gancho, de fora para dentro, cruzando a frente do peito; a outra fica de guarda e a cabeça se afasta para dar lugar."""
        p = Somada(self); s = -sinal(l); a = K(t, (0, 0), (.25, 1), (.33, 1.05), (.45, .05), (.52, 0), (1.0, 0)); b = K(t, (.31, 0), (.40, .72), (GARRA, 1), (.54, 1.04), (.68, .8), (1.0, 0)); c = morro(t, .32, .56); p.peito(6 * a - 7 * b, s * (15 * a - 16 * b), s * (4 * a - 4 * b))
        p.braco(l, 58 * a + 4 * b + 30 * c, 26 * a - 16 * b, 30 * a - 4 * b + 16 * c, 10 * a - 24 * b, 26 * a - 12 * b + 16 * c, -10 * b, 34 * a - 8 * b + 22 * c); p.braco("_e" if l == "_d" else "_d", 14 * a + 9 * b, 3 * a + 8 * b, 12 * a + 4 * b, 0, 4 * a, 0, 14 * a + 10 * b)
        p.pescoco(6 * a + 7 * b, s * (-13 * a + 9 * b), 0, -13 * a - 9 * b, s * (3 * a + 5 * b), s * 5 * a, 8 * a + 3 * b); p.boca(18 * a + 12 * b); p.abdomen(5 * a - 3 * b, s * (-9 * a + 10 * b)); return p
    def breath(self, t):
        """Enche o peito, com o pescoço recuando em S e a boca se abrindo devagar enquanto a garganta acende; aos 0,8 s o pescoço se estica, a boca escancara e o gelo sai por 2 s, com a cabeça a tremer com a força dele. Para onde vai é o jogo que aponta."""
        p = Somada(self); a = K(t, (0, 0), (.5, .9), (.7, 1.06), (.82, .1), (.9, 0), (3.3, 0)); b = K(t, (.7, 0), (SOPRO, .85), (.92, 1.04), (1.1, .96), (ACABA - .1, .92), (3.0, .25), (3.3, 0)); q = math.sin(t * 2 * math.pi * 7) * morro(t, .15, .78); f = suave((t - .85) / .15) * suave((ACABA - t) / .15); r = math.sin(t * 2 * math.pi * 5) * f
        p.peito(9 * a - 6 * b + .3 * q + .4 * r); p.pescoco(6 * a - 13 * b + .5 * q, 0, 0, -12 * a + 11 * b + .6 * q + .6 * r, .5 * math.sin(t * 2 * math.pi * 4) * f, 0, 22 * a - 5 * b); p.boca(K(t, (0, 0), (.3, 2), (.68, 13), (SOPRO, 27), (.92, 33), (1.1, 30), (ACABA - .05, 30), (3.0, 8), (3.3, 0)) + 1.0 * r)
        p.abdomen(6 * a - 7 * b + .8 * r, 0); [p.braco(l, 7 * a - 14 * b, 6 * a + 9 * b, 8 * a - 4 * b, 0, 6 * a + 4 * b, 0, 10 * a + 18 * b + .8 * r) for l in LADOS]; return p
    def call(self, t):
        """O chamado: baixa a cabeça, enche o peito e a ergue num ronco comprido, a boca aberta para o alto, e a deixa descer."""
        p = Somada(self); c = K(t, (0, 0), (.22, 1), (.45, 0), (1.6, 0)); a = L(t, (.2, 0), (.6, 1), (1.15, 1), (1.6, 0)); q = math.sin(t * 2 * math.pi * 6) * morro(t, .45, 1.25); p.peito(-3 * c + 5 * a); p.pescoco(-12 * c + 11 * a + .3 * q, 0, 0, 4 * c + 9 * a + .5 * q, 0, .8 * q, 6 * a); p.boca(-2 * c + 21 * a + 1.0 * q); p.abdomen(3 * c - 5 * a); [p.braco(l, 4 * c - 8 * a, 9 * a, 6 * a, 0, 6 * a, 0, 20 * a) for l in LADOS]; return p
    def flinch(self, t):
        """Leva o tranco: o peito cede, a cabeça é jogada para o lado e para trás e as mãos se fecham junto dele."""
        p = Somada(self); a = K(t, (0, 0), (.08, 1), (.22, .62), (.5, 0)); b = K(t, (0, 0), (.06, 1), (.17, .58), (.33, -.16), (.5, 0)); p.peito(6 * a, 5 * a, -3 * a); p.pescoco(14 * b, -14 * b, 0, 10 * b, -11 * b, -12 * b, 9 * b); p.boca(22 * max(0, b)); p.abdomen(6 * a, -9 * a); [p.braco(l, 10 * a, 6 * a, 22 * a, 0, -8 * a, 0, -6 * a) for l in LADOS]; return p
    def death(self, t):
        """Ele se ergue com o golpe e as patas cedem: a barriga bate no chão, e depois a cabeça; as quatro patas e as mãos se encolhem junto do corpo, com um tremor de frio cada vez mais curto, e ele para, congelado (o gelo que o cobre é o IceLurkerRenderer que desenha)."""
        p = Pose(self); a = suave(t / .22); c = min(1.0, max(0.0, (t - .2) / .44)) ** 1.9; i = baque(t, .64); n = min(1.0, max(0.0, (t - .74) / .5)) ** 2; h = baque(t, 1.24, .8); w = math.sin(t * 2 * math.pi * 9) * morro(t, 1.6, 2.5) * max(0, 1 - (t - 1.6) / .9)
        p.corpo(5 * a * (1 - c) + 1.0 * i, 0, 2.0 * morro(t, .1, .62) + .8 * i + .5 * h + .25 * w, -10.6 * c + 1.0 * a * (1 - c) + 1.0 * abs(i) * (t > .64)); p.peito(7 * a * (1 - c) - 1 * c + 1.5 * i); p.abdomen(8 * a * (1 - c) + 4 * max(0, i) - 1.0 * c, -9 * suave((t - .7) / .8)); s1 = 1 - n
        p.pescoco((13 * a - 8 * i - 6 * c) * s1, 7 * a * s1, 0, (8 * a - 5 * c) * s1, 0, 0, 9 * a * s1); [p.orienta(o, x + 4 * max(0, h) * (t > 1.24) + .5 * w, y, z, n) for o, x, y, z in (("pescoco1", -88, -12, 0), ("pescoco2", -112, -20, 0), ("pescoco3", -84, -30, 0), ("cabeca", 6.5, -38, -5))]; p.boca(K(t, (0, 0), (.2, 32), (.7, 20), (1.12, 24), (1.28, -3), (1.45, 2), (3.0, 3)))
        for l, d in (("_d", 0), ("_e", .06)): q = suave((t - .3 - d) / .34); e = suave((t - 1.3 - d) / .6); p.braco(l, 18 * a * (1 - q) + 22 * q + 6 * e, 8 * a + 6 * q - 8 * e, 12 * a * (1 - q) - 8 * q + 16 * e, -14 * e, 10 * a * (1 - q) + 18 * q - 30 * e, 0, 14 * a * (1 - q) + 4 * q - 26 * e + 4 * w)
        for k, l in enumerate(PATAS):          # escorregam para fora e depois se dobram rentes ao corpo, com o joelho para cima
            q = suave((t - (.12 if l[0] == "m" else .19)) / .46); u = suave((t - 1.22 - .08 * k) / .55); p.abre(l, 6.4 * q * (1 - u) + (-9.0 + .5 * w) * u, 2.6 * math.sin(math.pi * u) + .3 * max(0, w) * u, (-3.0 if l[0] == "m" else 3.0) * u)
        if t > 1.9: p.fechados.add("palpebra")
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
