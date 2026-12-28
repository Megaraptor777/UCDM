"""
As animações do Kakareko. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do
Blockbench 5: ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente e leva para a frente o que pende (braços,
pernas); y+ vira para a esquerda dele; z+ tomba para a esquerda dele e traz o braço esquerdo para dentro.

As pernas não são animadas à mão: cada casco tem um alvo no chão e a coxa e a canela são resolvidas até ele (cinemática inversa),
então o tronco pode abaixar, empinar e girar sem os cascos escorregarem. `andar`, `galope` e `espreitar` são tocados pela distância
percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e habilidades são os do KakarekoEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ossos, rot

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
PERNAS = {"fe": ("perna_f_e", "canela_f_e", "casco_f_e"), "fd": ("perna_f_d", "canela_f_d", "casco_f_d"),
          "te": ("perna_t_e", "canela_t_e", "casco_t_e"), "td": ("perna_t_d", "canela_t_d", "casco_t_d")}
AP, DUR_P, AG, DUR_G = 6.0, .62, 8.6, .30       # meia passada (unidades) e fração da volta com o casco no chão
PASSADA = dict(andar=2 * AP / DUR_P, espreitar=2 * AP / .66, galope=2 * AG / DUR_G)


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def linha(t, *ks):
    """Valor em t passando pelos pares (tempo, valor), com partida e chegada macias em cada trecho."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def curva(t, *ks):
    """Como `linha`, mas sem parar em cada ponto (Catmull-Rom): para gestos longos que passam por várias posições."""
    if t <= ks[0][0]: return ks[0][1]
    if t >= ks[-1][0]: return ks[-1][1]
    i = max(k for k in range(len(ks)) if ks[k][0] <= t); a, b = ks[i], ks[i + 1]; d = b[0] - a[0]; u = (t - a[0]) / d
    m = lambda k: 0 if k in (0, len(ks) - 1) else (ks[k + 1][1] - ks[k - 1][1]) / (ks[k + 1][0] - ks[k - 1][0])
    return a[1] * (2 * u ** 3 - 3 * u * u + 1) + m(i) * d * (u ** 3 - 2 * u * u + u) + b[1] * (3 * u * u - 2 * u ** 3) + m(i + 1) * d * (u ** 3 - u * u)
def onda(f, atraso=0.0): return math.sin(2 * math.pi * f - atraso)
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def treme(t, f=4.7, d=0.0): return math.sin(2 * math.pi * f * t + d) * .7 + math.sin(2 * math.pi * f * 1.63 * t + 1.3 + d) * .3


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `pes`: alvo de cada casco em relação ao repouso; `escala`: osso -> tamanho."""
    def __init__(self): super().__init__(); self.pes = {k: [0.0, 0.0, 0.0, 0.0] for k in PERNAS}; self.escala = {}; self.livre = {}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def par(self, osso, x=0, y=0, z=0): self.soma(osso + "_e", x, y, z); return self.soma(osso + "_d", x, -y, -z)
    def pe(self, qual, dx=0, dy=0, dz=0, giro=0):
        for i, a in enumerate((dx, dy, dz, giro)): self.pes[qual][i] += a
        return self
    def coluna(self, cintura=0, torax=0, p1=0, p2=0, cabeca=0, y=0, z=0):
        """Inclina o tronco de baixo para cima; `y`/`z` são repartidos entre os cinco."""
        for o, x, w in (("cintura", cintura, .3), ("torax", torax, .3), ("pescoco_1", p1, .1), ("pescoco_2", p2, .1), ("cabeca", cabeca, .2)): self.soma(o, x, y * w, z * w)
        return self
    def cauda(self, f, base=0, amp=5, lado=7, ponta=1.0):
        for i in range(3): self.soma(f"cauda_{i + 1}", base * (1, .1, .1)[i] + amp * onda(f * 2, .8 * i) * (.6 + .3 * i * ponta), 0, lado * onda(f, .9 * i) * (.6 + .4 * i))
        return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        M, V = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3)
        return M @ rot(*v[:3]), V + M @ (PIVO[osso] - base + v[3:])

    def resolve(self):
        """Dobra cada perna para o casco chegar no alvo."""
        for k, (coxa, canela, casco) in PERNAS.items():
            M, V = self.mundo(PAI[coxa]); quadril = V + M @ (PIVO[coxa] - PIVO[PAI[coxa]]); dx, dy, dz, giro = self.pes[k]
            t = M.T @ (PIVO[casco] + (dx, dy, dz) - quadril); a, b = PIVO[canela] - PIVO[coxa], PIVO[casco] - PIVO[canela]
            l1, l2 = math.hypot(a[1], a[2]), math.hypot(b[1], b[2]); y = -math.hypot(t[0], t[1]); fz = math.atan2(t[0], -t[1]); D = min(math.hypot(y, t[2]), l1 + l2 - .02); D = max(D, abs(l1 - l2) + .5)
            alvo = math.atan2(t[2], y) % (2 * math.pi); u = alvo + math.acos(max(-1, min(1, (l1 * l1 + D * D - l2 * l2) / (2 * l1 * D))))
            fim = np.array([D * math.cos(alvo), D * math.sin(alvo)]) - l1 * np.array([math.cos(u), math.sin(u)]); v = math.atan2(fim[1], fim[0])
            volta = lambda g: (math.degrees(g) + 180) % 360 - 180
            x1 = volta(u - math.atan2(a[2], a[1])); x2 = volta(v - math.atan2(b[2], b[1]) - math.radians(x1)); z1 = math.degrees(fz)
            if k in self.livre:
                w, (lx1, lx2, lz, lg) = self.livre[k]; x1, x2, z1 = x1 + (lx1 - x1) * w, x2 + (lx2 - x2) * w, z1 + (lz - z1) * w
            self.soma(coxa, x1, 0, z1); self.soma(canela, x2)
            R = self.mundo(canela)[0].T @ rot(giro, 0, 0); g = [math.degrees(math.atan2(R[2, 1], R[2, 2])), math.degrees(math.asin(max(-1, min(1, -R[2, 0])))), math.degrees(math.atan2(R[1, 0], R[0, 0]))]
            if k in self.livre: g = [g[0] + (lg - g[0]) * w, g[1] * (1 - w), g[2] * (1 - w)]
            self.soma(casco, *g)
        return self


# =================================================== parado e andando ===================================================
def parada(t):
    f = t / 4; r = onda(t / 2); p = Pose()
    p.soma("corpo", .5 * onda(f, .4), 0, 1.1 * onda(f), .55 * onda(f, .2), .3 * onda(t / 2, .5), 0)
    p.coluna(1.1 * onda(t / 2, .4), 1.9 * r, 1.4 * onda(t / 2, 1), 1.2 * onda(t / 2, 1.5), -2.4 * onda(t / 2, 1.1) + 1.5 * onda(f, 1), 9 * onda(f, 1.1), 4 * onda(f, 2))
    p.soma("mandibula", -3.5 - 3 * onda(t / 2, 1.4))
    for l, d in (("_e", 0.0), ("_d", 1.1)):
        s = 1 if l == "_e" else -1
        p.soma("ombro" + l, 1.2 * onda(t / 2, .3)); p.soma("braco" + l, 3 * onda(t / 2, .8 + d), 0, -s * (1.5 + 1.5 * onda(t / 2, .5)))
        p.soma("antebraco" + l, 4 * onda(t / 2, 1.3 + d)); p.soma("mao" + l, 9 * onda(f, 1.8 + d) + 4 * onda(t / 2, 2 + d)); p.soma("garras" + l, 5 * onda(t / 2, 2.6 + d))
    p.cauda(f, 2, 3, 9); p.soma("juba_1", 2 * onda(t / 2, 1.6)); p.soma("juba_2", 2 * onda(t / 2, 1.2)); p.soma("juba_3", 2 * onda(t / 2, .8))
    # de tempos em tempos raspa o casco da frente no chão
    s = morro(t, 2.35, 3.25); p.pe("fd", 0, 2.6 * s, -3.4 * linha(t, (2.35, 0), (2.7, 1), (3.0, -.25), (3.25, 0)), -26 * s)
    p.escala["olho"] = 1 + .03 * onda(t, 0); p.escala["carne"] = 1 + .02 * r
    return p


def ciclo(p, k, f, meia, chao, ergue, centro, bico, fecha=1.0):
    """Um casco na volta `f`: no chão ele vai para trás na velocidade do corpo; no ar volta para a frente em arco."""
    f %= 1
    if f < chao: p.pe(k, 0, 0, centro - meia + 2 * meia * f / chao, bico * .16 * (1 - f / chao) ** 2 * -1 + bico * .35 * max(0, f / chao - .7) / .3); return
    u = (f - chao) / (1 - chao); h = math.sin(math.pi * u ** .82)
    # sai e chega com a velocidade do chão, para o casco não dar tranco
    v = 2 * meia / chao * (1 - chao); a, b = centro + meia, centro - meia
    z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(k, 0, ergue * h ** fecha, z, bico * (.35 * (1 - u) + 1.0 * math.sin(math.pi * min(1, u * 1.25)) * (u < .8) - .16 * -1 * u * -1))


def passo(t, dur=1.6, baixo=0.0, chao=DUR_P, ergue=3.2):
    f = t / dur; p = Pose()
    for k, fase in (("te", 0), ("fe", .25), ("td", .5), ("fd", .75)): ciclo(p, k, f - fase, AP, chao, ergue if k[0] == "f" else ergue * .85, 1.6 if k[0] == "f" else .6, -38)
    p.soma("corpo", 1.1 * onda(2 * f, .4), 0, 0, .5 * onda(f, 1.2), -.75 - baixo + .45 * onda(2 * f, 1.3), 0)
    p.soma("peitoral", 1.2 * onda(2 * f, 1), 2.2 * onda(f, 2.6), 2.2 * onda(f, 2.2)); p.soma("garupa", 1.2 * onda(2 * f, 2.4), 2.6 * onda(f, .6), 3 * onda(f, .2))
    p.cauda(f, 3, 4, 10)
    return p


def andar(t):
    f = t / 1.6; p = passo(t)
    p.coluna(-3 + 1.2 * onda(2 * f, 1.4), -2 + 1.6 * onda(2 * f, 1.9), -2 + 2.4 * onda(2 * f, 2.3), 1.5 * onda(2 * f, 2.8), 5 - 4 * onda(2 * f, 2.4), -6 * onda(f, 2.4), -3 * onda(f, 2.2))
    p.soma("mandibula", -5 - 2 * onda(2 * f, 3))
    for l, s in (("_e", 1), ("_d", -1)):
        p.soma("braco" + l, -3 + 8 * s * onda(f, 2.9), 0, -2.5 * s); p.soma("antebraco" + l, 4 + 5 * s * onda(f, 3.5)); p.soma("mao" + l, 6 + 8 * s * onda(f, 4.1)); p.soma("garras" + l, 4 * s * onda(f, 4.6))
    return p


def espreitar(t):
    """A aproximação lenta do primeiro pesadelo: corpo baixo, pescoço esticado e garras abertas."""
    f = t / 1.6; p = passo(t, baixo=2.6, chao=.66, ergue=4.4)
    p.coluna(-13 + 1.5 * onda(2 * f, 1.4), -11 + 1.5 * onda(2 * f, 1.9), -9 + 2 * onda(2 * f, 2.3), -4, 34 - 3 * onda(2 * f, 2.4), -13 * onda(f, 2.4), -8 * onda(f, 1.5))
    p.soma("mandibula", -11 - 4 * onda(2 * f, 3)); p.soma("cauda_1", -8)
    for l, s in (("_e", 1), ("_d", -1)):
        p.soma("ombro" + l, 5); p.soma("braco" + l, 27 + 9 * s * onda(f, 2.9), 0, -19 * s); p.soma("antebraco" + l, 4 + 8 * s * onda(f, 3.6)); p.soma("mao" + l, 34 + 13 * s * onda(f, 4.4)); p.soma("garras" + l, 12 * onda(f, 4.9))
    p.escala["olho"] = 1.08 + .05 * onda(2 * f)
    return p


def galope(t):
    """Galope transverso: garupa direita, garupa esquerda, frente direita, frente esquerda, e o corpo inteiro no ar."""
    f = t / 1.2; p = Pose()
    for k, fase, h in (("td", .0, 8), ("te", .11, 8), ("fd", .39, 9.5), ("fe", .51, 9.5)): ciclo(p, k, f - fase, AG, DUR_G, h, 1.4 if k[0] == "f" else -.4, -88, .9)
    c = lambda a: math.cos(2 * math.pi * (f - a))
    p.soma("corpo", 5.5 * c(.12), 0, 1.6 * c(.3), 0, -2.3 + 1.5 * c(.92), -.6 * c(.3))
    p.soma("garupa", 7 * c(.98), 2 * c(.1), 0); p.soma("peitoral", -4.5 * c(.42) + 1, 0, 0)
    p.coluna(-13 - 3.5 * c(.2), -9 - 3.5 * c(.27), -9 - 4 * c(.33), -3 - 3 * c(.4), 30 + 7.5 * c(.27), 3 * c(.35), 2 * c(.4))
    p.soma("mandibula", -14 - 5 * c(.5)); p.cauda(f, -46, 9, 6); p.soma("juba_1", -7 - 4 * c(.5)); p.soma("juba_2", -6 - 4 * c(.44)); p.soma("juba_3", -5 - 3 * c(.38))
    for l, s, a in (("_e", 1, .55), ("_d", -1, .43)):
        p.soma("ombro" + l, -5 * c(a)); p.soma("braco" + l, -20 + 17 * c(a), 0, -9 * s); p.soma("antebraco" + l, 6 + 14 * c(a + .1)); p.soma("mao" + l, 16 + 17 * c(a + .2)); p.soma("garras" + l, 10 * c(a + .26))
    return p


# ======================================================== golpes ========================================================
def garra(t):
    """Garra esquerda de fora para dentro; acerta em 0,35 s. Só da cintura para cima: as pernas seguem correndo."""
    p = Pose(); K = lambda *v: curva(t, (0, 0), (.20, v[0]), (.35, v[1]), (.45, v[2]), (.62, v[3]), (.85, 0))
    p.soma("cintura", K(3, -8, -9, -3), K(12, -13, -17, -6)); p.soma("torax", K(4, -10, -10, -3), K(20, -20, -26, -9), K(5, -6, -7, -2))
    p.soma("pescoco_1", K(4, -8, -6, 0), K(-12, 12, 15, 5)); p.soma("cabeca", K(4, 11, 8, 1), K(-17, 17, 23, 8), K(-6, 6, 6, 1)); p.soma("mandibula", K(-9, -24, -20, -7))
    p.soma("ombro_e", K(-12, 16, 18, 5), 0, K(-10, 4, 6, 0)); p.soma("braco_e", K(-46, 40, 46, 14), 0, K(-52, 4, 36, 8))
    p.soma("antebraco_e", K(44, -26, -16, 2)); p.soma("mao_e", K(46, 34, -26, -6)); p.soma("garras_e", K(20, 10, -24, -6))
    p.soma("braco_d", K(16, -30, -34, -10), 0, K(6, 20, 22, 6)); p.soma("antebraco_d", K(6, 16, 18, 6)); p.soma("mao_d", K(4, 18, 20, 6))
    return p


def mordida(t):
    """Recolhe o pescoço e dá o bote; a mandíbula fecha em 0,35 s."""
    p = Pose(); K = lambda *v: curva(t, (0, 0), (.20, v[0]), (.33, v[1]), (.42, v[2]), (.58, v[3]), (.80, 0))
    p.soma("cintura", K(8, -17, -16, -5)); p.soma("torax", K(10, -15, -14, -5)); p.soma("pescoco_1", K(20, -26, -26, -9)); p.soma("pescoco_2", K(18, -20, -20, -7))
    p.soma("cabeca", K(-34, 52, 46, 15), 0, K(0, 0, 13, -7)); p.soma("mandibula", linha(t, (0, 0), (.16, -38), (.27, -42), (.35, 3), (.5, 2), (.8, 0)))
    for l, s in (("_e", 1), ("_d", -1)): p.soma("braco" + l, K(14, -34, -36, -12), 0, s * K(-10, -22, -20, -6)); p.soma("antebraco" + l, K(14, 12, 12, 4)); p.soma("mao" + l, K(20, 26, 22, 8)); p.soma("garras" + l, K(10, 12, 8, 2))
    p.soma("juba_1", K(-8, 14, 12, 3)); p.soma("juba_2", K(-6, 10, 9, 2))
    return p


def esmagar(t):
    """Empina nas patas de trás com as garras no alto e desaba tudo junto; bate no chão em 0,8 s."""
    p = Pose(); sobe = linha(t, (0, 0), (.16, -.12), (.52, 1), (.62, 1.03), (.80, 0)); bate = linha(t, (.66, 0), (.80, 1), (1.02, .8), (1.5, 0)); s = max(0, sobe)
    p.soma("corpo", 40 * sobe - 5 * bate, 0, 0, 0, 7.5 * s - 2.8 * bate + 2.5 * min(0, sobe) * 8, 3.5 * s - 1.5 * bate)
    p.soma("garupa", -9 * s + 3 * bate); p.soma("peitoral", 5 * s - 4 * bate)
    p.coluna(9 * s - 14 * bate, 12 * s - 15 * bate, 6 * s - 10 * bate, 4 * s - 8 * bate, -26 * s + 30 * bate, 0, 0); p.soma("mandibula", -26 * s - 28 * bate)
    for l, q in (("_e", 1), ("_d", -1)):
        p.soma("ombro" + l, 26 * s + 4 * bate); p.soma("braco" + l, 112 * s + 34 * bate, 0, q * (-20 * s - 9 * bate)); p.soma("antebraco" + l, 14 * s - 34 * bate); p.soma("mao" + l, 46 * s + 8 * bate); p.soma("garras" + l, 22 * s - 10 * bate)
    for k, d in (("fe", 0), ("fd", .05)):
        w = linha(t, (.12 + d, 0), (.38 + d, 1), (.60, 1), (.76, 0)); b = 9 * math.sin(2 * math.pi * 2.1 * t + d * 40); p.livre[k] = (w, (58 + b, -78 - b, 0, -52)); p.pe(k, 0, 0, linha(t, (.5, 0), (.8, -4.2), (1.1, -4.2), (1.5, 0)))
        if t > 1.1: p.pe(k, 0, 1.6 * morro(t, 1.12 + d * 2, 1.42 + d))
    for k, q in (("te", -1), ("td", 1)): p.pe(k, q * 1.2 * linha(t, (.1, 0), (.45, 1), (1.1, 1), (1.5, 0)), 0, 0)
    p.cauda(t / 1.5, -22 * s + 12 * bate, 4, 5); x = max(0, 1 - (t - .8) / .35) if t >= .8 else 0; p.soma("corpo", py=.7 * x * treme(t, 7)); p.soma("cabeca", 0, 0, 3 * x * treme(t, 6))
    p.escala["olho"] = 1 + .22 * s + .1 * bate
    return p


# ====================================================== habilidades =====================================================
def olhar_laser(t):
    """Olhar do Pesadelo: 1 s carregando, feixe de 1 s a 5 s, e meio segundo para se recompor."""
    p = Pose(); carga = linha(t, (0, 0), (.75, 1), (.95, 1.08), (1.08, 0)); fogo = linha(t, (.93, 0), (1.07, 1), (4.95, 1), (5.45, 0)); tranco = 0 if t < 1 else math.exp(-(t - 1) * 5) * math.cos((t - 1) * 16); tr = treme(t, 4.6)
    p.soma("corpo", 3 * carga - 3.5 * fogo, 0, .5 * fogo * onda(t / 1.3), 0, -1.6 * carga - 2.1 * fogo + .16 * fogo * tr, 2.2 * carga + 1.4 * fogo * (.6 + .4 * onda(t / 2)) + 1.8 * tranco)
    p.coluna(7 * carga - 7 * fogo + 4 * tranco, 9 * carga - 6 * fogo + 5 * tranco, 14 * carga - 7 * fogo + 4 * tranco, 9 * carga - 4 * fogo, -31 * carga + 16 * fogo + .7 * fogo * tr, 0, 0)
    p.soma("mandibula", -5 * carga - 27 * fogo - 1.8 * fogo * tr)
    for l, s, d in (("_e", 1, 0), ("_d", -1, 2.1)):
        q = treme(t, 4.1, d); p.soma("ombro" + l, 6 * carga - 7 * fogo, 0, s * (-4 * carga - 7 * fogo)); p.soma("braco" + l, 13 * carga - 24 * fogo + 2.2 * fogo * q, 0, s * (6 * carga - 47 * fogo))
        p.soma("antebraco" + l, 24 * carga - 9 * fogo + 2.6 * fogo * q); p.soma("mao" + l, -8 * carga + 44 * fogo + 4 * fogo * q); p.soma("garras" + l, -8 * carga + 18 * fogo)
    a = linha(t, (.2, 0), (.6, 1), (5.05, 1), (5.45, 0)); h = morro(t, .2, .6) + morro(t, 5.05, 5.45)
    for k, s in (("fe", -1), ("fd", 1)): p.pe(k, s * 1.9 * a, 1.8 * h, -3 * a, -14 * h)
    for k, s in (("te", -1), ("td", 1)): p.pe(k, s * 1.1 * a, 0, 0)
    p.cauda(t / 2.75, -20 * fogo + 8 * carga, 4 + 3 * fogo, 9); p.soma("juba_1", -10 * fogo + 2 * fogo * tr); p.soma("juba_2", -9 * fogo + 2 * fogo * treme(t, 5, 1)); p.soma("juba_3", -7 * fogo)
    p.escala["olho"] = 1 + .30 * carga * (.75 + .25 * onda(t * 3)) + fogo * (.24 + .06 * tr) + .25 * max(0, tranco); p.escala["carne"] = 1 + .05 * carga + .05 * fogo * onda(t * 2.5)
    return p


def tempestade(t):
    """Tempestade do Terror: arranca um tornado do chão com cada garra e o arremessa, em 1 s (direita) e 2 s (esquerda)."""
    p = Pose(); v = lambda *ks: curva(t, *ks)
    gira = v((0, 0), (.62, -1), (1.0, .85), (1.2, 1), (1.62, 1), (2.0, -.85), (2.2, -1), (2.75, 0))
    p.soma("corpo", 3 * abs(gira) - 2, 0, 1.5 * gira, 0, -1.2 - .8 * morro(t, .3, 1) - .8 * morro(t, 1.3, 2) + 1.2 * linha(t, (2.2, 0), (2.75, 1)) + 1.2 * linha(t, (0, 1), (.25, 0)))
    if t == 0 or t >= 2.75: p["corpo"] = [0.0] * 6
    abaixa = v((0, 0), (.6, 1), (.98, -.55), (1.25, -.1), (1.6, 1), (1.98, -.55), (2.3, -.2), (2.75, 0))
    p.coluna(-13 * abaixa, -15 * abaixa, -8 * abaixa, -4 * abaixa, 24 * abaixa, 0, 0)
    for o, y, z in (("cintura", 17, 0), ("torax", 24, -3), ("pescoco_1", -13, 0), ("cabeca", -22, 4)): p.soma(o, 0, y * gira, z * gira)
    p.soma("mandibula", v((0, 0), (.6, -6), (1.0, -27), (1.4, -8), (1.7, -7), (2.0, -27), (2.4, -8), (2.75, 0)))
    for l, s, d in (("_d", -1, 0.0), ("_e", 1, 1.0)):
        k = lambda *w: curva(t, (0 + .35 * d, 0), (.38 + d, w[0]), (.70 + d, w[1]), (1.0 + d, w[2]), (1.16 + d, w[3]), (1.42 + d * .95, w[4]), (1.75 + d, 0))
        p.soma("ombro" + l, k(-10, -14, 20, 24, 8)); p.soma("braco" + l, k(-34, -40, 88, 112, 40), 0, s * k(-30, -34, -20, 4, -4)); p.soma("antebraco" + l, k(-10, -34, -22, 6, 8))
        p.soma("mao" + l, k(26, 40, 58, -12, 0)); p.soma("garras" + l, k(14, 24, 26, -16, -2))
    for k, a in (("fd", .72), ("fe", 1.72)): p.pe(k, 0, 3.4 * morro(t, a - .3, a + .26), -3.6 * linha(t, (a - .3, 0), (a + .26, 1), (a + .55, 1), (a + .95, 0)), -30 * morro(t, a - .3, a + .1)); p.pe(k, 0, 1.4 * morro(t, a + .55, a + .95))
    p.cauda(t / 2.75, -10 * abs(gira), 5, 14); p.escala["olho"] = 1 + .12 * morro(t, .8, 1.3) + .12 * morro(t, 1.8, 2.3)
    return p


def clones(t):
    """Clonagem Maligna: encolhe-se tremendo dentro dos próprios braços e, em 1 s, se abre e se reparte."""
    p = Pose(); fecha = linha(t, (0, 0), (.6, 1), (.9, 1.08), (1.02, 0)); abre = linha(t, (.92, 0), (1.05, 1), (1.18, 1), (1.75, 0)); tr = treme(t, 5.2) * fecha * linha(t, (.2, 0), (.9, 1))
    p.soma("corpo", -2 * fecha + 4 * abre, 0, .5 * tr, .25 * tr, -2.6 * fecha + 1.0 * abre, .8 * fecha)
    p.coluna(-12 * fecha + 8 * abre, -17 * fecha + 13 * abre, -15 * fecha + 12 * abre, -10 * fecha + 9 * abre, -16 * fecha + 17 * abre, 3 * tr, 2.5 * tr); p.soma("mandibula", 1 * fecha - 38 * abre)
    for l, s in (("_e", 1), ("_d", -1)):
        p.soma("ombro" + l, 5 * fecha - 8 * abre, 0, s * (5 * fecha - 9 * abre)); p.soma("braco" + l, 20 * fecha - 14 * abre + 1.5 * tr, 0, s * (33 * fecha - 72 * abre)); p.soma("antebraco" + l, 42 * fecha - 24 * abre, s * -20 * fecha, 0)
        p.soma("mao" + l, -10 * fecha + 48 * abre); p.soma("garras" + l, -16 * fecha + 22 * abre)
    h = morro(t, .95, 1.2)
    for k, s in (("fe", -1), ("fd", 1)): p.pe(k, s * 1.6 * abre, 0, -1.5 * abre); p.pe(k, 0, 1.5 * morro(t, 1.35, 1.7))
    p.cauda(t / 1.75, 14 * fecha - 26 * abre, 4, 6); p.soma("juba_1", -14 * abre); p.soma("juba_2", -13 * abre); p.soma("juba_3", -11 * abre)
    p.escala["olho"] = 1 - .38 * fecha + .45 * abre; p.escala["carne"] = 1 + .05 * tr + .08 * abre
    return p


def desdobrar(t): return clones(t + 1.0)      # os clones surgem já no meio do gesto, iguais ao original


def sumir(t):
    """Passo do Pesadelo: encolhe-se tremendo, com as garras fechadas sobre o peito, e some em 0,45 s."""
    p = Pose(); enc = linha(t, (0, 0), (.34, 1), (.45, 1.12)); tr = treme(t, 9) * linha(t, (.05, 0), (.4, 1)); estala = linha(t, (.30, 0), (.42, 1))
    p.soma("corpo", -3 * enc, 1.2 * tr, .8 * tr, 0, -3.2 * enc, .8 * enc)
    p.coluna(-14 * enc, -15 * enc, -9 * enc, -8 * enc, 16 * enc - 10 * estala, 4 * tr, 5 * tr); p.soma("mandibula", -9 * estala - 3 * abs(tr))
    for l, s in (("_e", 1), ("_d", -1)):
        p.soma("ombro" + l, 8 * enc, 0, s * 9 * enc); p.soma("braco" + l, 34 * enc + 2 * tr, 0, s * 25 * enc); p.soma("antebraco" + l, 58 * enc, 0, s * 12 * enc); p.soma("mao" + l, 22 * enc + 3 * tr); p.soma("garras" + l, 26 * enc)
    p.cauda(t / .6, -10 * enc, 3 + 3 * enc, 4); p.escala["olho"] = 1 + .3 * estala
    return p


def surgir(t):
    """Surge agachado ao lado do alvo, ergue-se de um salto e berra na cara dele, tremendo inteiro, como um Enderman provocado."""
    p = Pose(); enc = linha(t, (0, 1.1), (.08, 1.1), (.34, 0)); abre = linha(t, (.14, 0), (.40, 1), (.78, 1), (1.15, 0)); tr = treme(t, 9) * abre
    p.soma("corpo", -3 * enc + 5 * abre, .8 * tr, 0, 0, -3.4 * enc + .4 * abre, .8 * enc - 1.6 * abre)
    p.coluna(-14 * enc + 6 * abre, -15 * enc + 9 * abre, -9 * enc - 5 * abre, -8 * enc - 6 * abre, 16 * enc - 4 * abre, 2 * tr, 4 * tr); p.soma("mandibula", -6 * enc - 38 * abre + 2 * tr)
    for l, s in (("_e", 1), ("_d", -1)):
        p.soma("ombro" + l, 8 * enc - 6 * abre, 0, s * (9 * enc - 8 * abre)); p.soma("braco" + l, 34 * enc + 34 * abre, 0, s * (25 * enc - 46 * abre)); p.soma("antebraco" + l, 58 * enc + 18 * abre, 0, s * 12 * enc)
        p.soma("mao" + l, 22 * enc + 34 * abre + 3 * tr); p.soma("garras" + l, 26 * enc - 14 * abre)
    p.soma("juba_1", -9 * abre); p.soma("juba_2", -8 * abre); p.cauda(t / 1.2, 9 * abre - 10 * enc, 5, 6); p.escala["olho"] = 1 + .3 * abre
    return p


def pesadelo(t):
    """Pesadelo Enigmático: a cabeça vai tombando aos estalos, as garras envolvem o alvo de longe e o puxam em 2 s."""
    t = t if t < .9 else max(.9, t - .6); p = Pose(); ergue = linha(t, (0, 0), (.45, 1), (1.18, 1.05), (1.42, 0)); puxa = linha(t, (1.2, 0), (1.42, 1), (1.6, 1), (2.0, 0)); tr = treme(t, 5.5) * ergue * linha(t, (.3, 0), (1.2, 1))
    estalo = linha(t, (.10, 0), (.18, .32), (.46, .36), (.53, .68), (.84, .72), (.91, 1), (1.45, 1), (1.9, 0))
    p.soma("corpo", -1.5 * ergue + 5 * puxa, 0, 0, 0, -1.2 * ergue - 1.2 * puxa, -1 * ergue + 2.4 * puxa)
    p.coluna(-5 * ergue + 8 * puxa, -7 * ergue + 11 * puxa, -5 * ergue + 5 * puxa, 0, 8 * ergue + 6 * puxa + tr, 0, 0); p.soma("pescoco_2", 0, 0, 22 * estalo); p.soma("cabeca", 0, -9 * estalo, 58 * estalo); p.soma("mandibula", -9 * ergue - 27 * puxa)
    for l, s, d in (("_e", 1, 0), ("_d", -1, 1.7)):
        q = onda(t * 1.8, d) * ergue
        p.soma("ombro" + l, 13 * ergue - 6 * puxa); p.soma("braco" + l, 58 * ergue - 34 * puxa + 3 * q, 0, s * (-17 * ergue - 12 * puxa)); p.soma("antebraco" + l, -16 * ergue + 40 * puxa + 4 * q); p.soma("mao" + l, 66 * ergue - 16 * puxa + 9 * q); p.soma("garras" + l, 22 * ergue - 26 * puxa + 12 * q)
    p.cauda(t / 2, -14 * puxa, 4, 12); p.escala["olho"] = 1 + .34 * ergue + .06 * tr
    return p


def riso(t):
    """A risada: os ombros sacodem, a mandíbula bate e a cabeça vai para trás. Soma-se ao que ele estiver fazendo."""
    p = Pose(); e = linha(t, (0, 0), (.25, 1), (1.7, .85), (2.4, 0)); s = math.sin(2 * math.pi * 4 * t) * e; q = math.sin(2 * math.pi * 4 * t - .9) * e
    p.coluna(2.5 * e + 1.1 * s, 5 * e + 2.2 * s, 5 * e + 1.5 * q, 4 * e + 1.5 * q, 9 * e - 2.5 * q, 0, 11 * e * onda(t / 2.4)); p.soma("mandibula", -17 * e - 9 * s)
    for l, d in (("_e", -1), ("_d", 1)): p.soma("ombro" + l, 2 * s, 0, d * (3 * e + 2 * s)); p.soma("braco" + l, 4 * e + 2 * q, 0, d * 6 * e); p.soma("antebraco" + l, 9 * e + 3 * q); p.soma("mao" + l, 14 * e + 5 * q)
    p.escala["olho"] = 1 + .1 * e + .05 * s
    return p


def morte(t):
    """Cambaleia, cai de joelhos, a garupa cede e o tronco tomba por último; o olho se apaga. 3 s, como o BossDeath."""
    p = Pose(); susto = linha(t, (0, 0), (.22, 1), (.62, 0)); joelho = linha(t, (.42, 0), (1.05, 1)); garupa = linha(t, (.95, 0), (1.62, 1)); tomba = linha(t, (1.45, 0), (2.25, 1)); quica = math.exp(-(t - 2.25) * 7) * abs(math.sin((t - 2.25) * 11)) if t > 2.25 else 0
    cai = 17.6 * (.55 * joelho + .45 * garupa)
    p.soma("corpo", 5 * susto - 17 * joelho + 17 * garupa, 0, 3 * susto - 6 * joelho + 9 * garupa, 0, -cai + 3 * morro(t, .7, 1.75), 2 * susto - 2 * joelho)
    p.soma("garupa", 3 * joelho - 2 * garupa, 0, 3 * garupa); p.soma("peitoral", -2 * tomba, 0, -2 * garupa)
    b = tomba - .06 * quica; tr = treme(t, 3.4) * linha(t, (.3, 0), (.6, 1), (1.4, 1), (1.7, 0))
    p.soma("cintura", 9 * susto - 9 * joelho - 45 * b, 0, 7 * joelho - 9 * tomba); p.soma("torax", 12 * susto - 9 * joelho + 4 * garupa - 24 * b + tr, 6 * tomba, 2 * tr)
    p.soma("pescoco_1", 15 * susto - 12 * joelho + 6 * b); p.soma("pescoco_2", 14 * susto - 13 * joelho + 10 * b); p.soma("cabeca", 22 * susto - 13 * joelho + 45 * b + 2 * tr, 0, 6 * joelho + 17 * tomba); p.soma("mandibula", -33 * susto - 9 * joelho - 6 * tomba)
    for l, s, d in (("_e", 1, 0), ("_d", -1, .07)):
        j = linha(t - d, (.42, 0), (1.05, 1)); k = linha(t - d, (1.45, 0), (2.25, 1))
        p.soma("braco" + l, -26 * susto - 9 * j + 92 * k, 0, s * (-44 * susto - 12 * j - 40 * k)); p.soma("antebraco" + l, -12 * susto - 24 * j + 12 * k); p.soma("mao" + l, 26 * susto - 14 * j + 62 * k); p.soma("garras" + l, 12 * susto)
    for k, s, a in (("fe", -1, .42), ("fd", 1, .5)): j = linha(t, (a, 0), (a + .62, 1)); p.pe(k, s * 3.4 * j, 0, 7.5 * j - 14 * linha(t, (a + .6, 0), (a + 1.2, 1)), -62 * j * (1 - linha(t, (a + .6, 0), (a + 1.2, 1))))
    for k, s, a in (("te", -1, .95), ("td", 1, 1.05)): g = linha(t, (a, 0), (a + .66, 1)); p.pe(k, s * 4 * g, 0, -9.5 * g, 0)
    p.pe("fd", 0, 2.6 * morro(t, .1, .42), 3 * morro(t, .1, .6))
    p.soma("cauda_1", 6 * susto - 62 * garupa); p.soma("cauda_2", -7 * garupa, 0, 7 * tomba); p.soma("cauda_3", -4 * garupa, 0, 9 * tomba)
    p.escala["olho"] = linha(t, (0, 1), (.2, 1.3), (1.0, 1.05), (2.3, .8), (2.9, .4)); p.escala["carne"] = linha(t, (0, 1), (2, 1), (2.9, .9))
    return p


# =========================================== as habilidades da 0.98.0 ===========================================
def raspar(t):
    """Perseguição: abaixa os chifres e raspa o casco duas vezes; em 1 s dispara."""
    p = Pose(); b = linha(t, (0, 0), (.32, 1)); arma = linha(t, (.72, 0), (.95, 1)); tr = treme(t, 6) * b
    p.soma("corpo", -4 * b - 2 * arma, 0, 0, 0, -1.8 * b - 1.6 * arma, 1.2 * b + 2.4 * arma)
    p.coluna(-15 * b - 5 * arma, -14 * b - 4 * arma, -12 * b, -6 * b, 6 * b - 4 * arma, 0, 5 * b * onda(t / .8)); p.soma("mandibula", -8 * b - 8 * arma)
    for l, s in (("_e", 1), ("_d", -1)): p.soma("ombro" + l, -6 * b); p.soma("braco" + l, -34 * b - 8 * arma + tr, 0, -20 * s * b); p.soma("antebraco" + l, 26 * b); p.soma("mao" + l, 28 * b + 2 * tr); p.soma("garras" + l, 16 * b)
    for a in (.10, .46): m = morro(t, a, a + .34); p.pe("fd", 0, 4.2 * m, 5.2 * linha(t, (a, 0), (a + .14, -.9), (a + .30, 1), (a + .36, 0)), -34 * m)
    p.cauda(t / 1.0, -16 * b, 4, 14); p.escala["olho"] = 1 + .16 * b + .14 * arma
    return p


def investida(t):
    """O tronco na investida, somado ao galope: chifres baixos e garras jogadas para trás."""
    p = Pose(); q = onda(t * 3)
    p.coluna(-14 + 1.5 * q, -12 + 1.5 * onda(t * 3, .5), -9, -5, -5 - 2 * q); p.soma("mandibula", -8 - 4 * q)
    for l, s in (("_e", 1), ("_d", -1)): p.soma("ombro" + l, -6); p.soma("braco" + l, -26 + 5 * onda(t * 3, .4 * s), 0, -24 * s); p.soma("antebraco" + l, 18); p.soma("mao" + l, 22 + 6 * q); p.soma("garras" + l, 16)
    p.soma("cauda_1", -10); p.escala["olho"] = 1.25
    return p


def frear(t):
    """Crava os cascos da frente e escorrega até parar."""
    p = Pose(); f = curva(t, (0, .5), (.12, 1), (.28, .7), (.5, 0)); d = 1 - suave(t / .5)
    p.soma("corpo", 11 * f, 0, 0, 0, -2.6 * f, 1.6 * f); p.soma("garupa", 7 * f)
    p.coluna(9 * f - 12 * d, 10 * f - 10 * d, 6 * f - 8 * d, 3 * f, 4 * f, 0, 0); p.soma("mandibula", -14 * f)
    for l, s in (("_e", 1), ("_d", -1)): p.soma("braco" + l, 26 * f - 24 * d, 0, -30 * s * f - 18 * s * d); p.soma("antebraco" + l, 14 * f); p.soma("mao" + l, 26 * f); p.soma("garras" + l, 12 * f)
    for k, a in (("fe", -6.2), ("fd", -4.8)): p.pe(k, 0, 0, a * f, 12 * f)
    for k, a in (("te", -4.4), ("td", -6)): p.pe(k, 0, 0, a * f)
    p.soma("cauda_1", -26 * f)
    return p


def tonto(t):
    """Bateu na parede: a cabeça gira sozinha, as pernas trançam e uma garra segura o crânio, por 3 s."""
    p = Pose(); golpe = math.exp(-t * 5) * linha(t, (0, 0), (.06, 1)); a = linha(t, (.1, 0), (.4, 1), (2.45, .85), (3, 0)); f = t / 1.25; x, y = onda(f), onda(f, math.pi / 2)
    p.soma("corpo", 9 * golpe + 1.5 * a * y, 2.5 * a * x, 4.5 * a * x, 1.4 * a * x, -1.8 * a, 2.5 * golpe)
    p.coluna(12 * golpe - 6 * a + 5 * a * y, 14 * golpe - 7 * a + 6 * a * onda(f, 2), 8 * golpe - 5 * a, -4 * a, 2 * golpe - 12 * a + 9 * a * onda(f, 2.4), 12 * a * onda(f, .8), 24 * a * onda(f, .6)); p.soma("mandibula", -24 * golpe - 13 * a - 3 * a * y)
    p.soma("braco_d", 112 * a + 3 * a * y, 0, 10 * a); p.soma("antebraco_d", 40 * a); p.soma("mao_d", -10 * a + 5 * a * x); p.soma("garras_d", -10 * a)
    p.soma("braco_e", 5 * a + 10 * a * onda(f, 1.4), 0, -(16 + 8 * x) * a); p.soma("antebraco_e", -10 * a); p.soma("mao_e", 16 * a * y - 8 * a)
    for k, d, s in (("fe", 0, -1), ("td", .31, 1), ("fd", .62, 1), ("te", .93, -1)):
        u = (t - .15 - d) % 1.25; w = a if .15 + d < t < 2.6 else 0; p.pe(k, s * 1.5 * a + 1.6 * a * onda(f, 1 + d), 2.4 * w * morro(u, 0, .42), 0, -16 * w * morro(u, 0, .42))
    p.cauda(f, 4 * a, 3, 12); p.escala["olho"] = 1 - .22 * a + .1 * a * y
    return p


def descanso(t):
    """Exausto: o tronco cai para a frente, os braços pendem e o corpo inteiro arfa, por 3 s."""
    p = Pose(); e = linha(t, (0, 0), (.45, 1), (2.55, 1), (3, 0)); f = t / .75; r = onda(f) * e
    p.soma("corpo", -2 * e + .6 * r, 0, 0, 0, -1.7 * e + .45 * r, .6 * e)
    p.coluna(-20 * e + 2.2 * r, -19 * e + 4 * onda(f, .3) * e, -10 * e + 2.2 * onda(f, .7) * e, -7 * e, 12 * e - 4.5 * onda(f, .8) * e, 0, 5 * e * onda(t / 3)); p.soma("mandibula", -17 * e - 6 * onda(f, .9) * e)
    for l, s in (("_e", 1), ("_d", -1)): p.soma("ombro" + l, 3 * e + 4 * onda(f, .2) * e); p.soma("braco" + l, 42 * e - 3 * r, 0, 3 * s * e); p.soma("antebraco" + l, -22 * e + 2 * r); p.soma("mao" + l, -6 * e + 4 * onda(f, 1.1) * e); p.soma("garras" + l, -5 * e)
    p.cauda(t / 3, 6 * e, 2, 5); p.escala["olho"] = 1 - .2 * e + .04 * r; p.escala["carne"] = 1 + .05 * r
    return p


def quebrado(t):
    """O feitiço se parte na cara dele: joga-se para trás, tapa o olho e recua um passo, em 2 s."""
    p = Pose(); g = curva(t, (0, 0), (.12, 1), (.34, .75), (.7, 0)); e = linha(t, (.25, 0), (.6, 1), (1.45, 1), (2, 0)); tr = treme(t, 6) * e
    p.soma("corpo", 10 * g - 1.5 * e, 0, 0, 0, .8 * g - 1.4 * e, 3.4 * g + 1.6 * e)
    p.coluna(11 * g - 9 * e, 13 * g - 11 * e, 7 * g - 9 * e, 4 * g - 6 * e, -8 * g - 20 * e + tr, 10 * e, 9 * e + 1.5 * tr); p.soma("mandibula", -36 * g - 10 * e)
    p.soma("braco_d", -28 * g + 122 * e, 0, 40 * g - 14 * e); p.soma("antebraco_d", 34 * e + tr); p.soma("mao_d", 28 * g - 26 * e); p.soma("garras_d", 18 * g - 22 * e)
    p.soma("braco_e", -28 * g + 12 * e, 0, -40 * g - 14 * e); p.soma("antebraco_e", 14 * e); p.soma("mao_e", 28 * g + 10 * e); p.soma("garras_e", 18 * g)
    for k, a in (("te", .05), ("td", .2), ("fe", .16), ("fd", .3)): p.pe(k, 0, 2.6 * morro(t, a, a + .3) + 1.8 * morro(t, 1.5 + a, 1.75 + a), 4 * linha(t, (a, 0), (a + .3, 1), (1.5 + a, 1), (1.75 + a, 0)))
    p.cauda(t / 2, 10 * g, 3, 8); p.escala["olho"] = 1 + .3 * g - .45 * e
    return p


def hipnose(t):
    """Olhar Hipnótico: o olho cresce enquanto a cabeça balança como um pêndulo e as garras regem; em 1,5 s ele prende quem olha."""
    p = Pose(); e = linha(t, (0, 0), (.5, 1), (1.7, 1), (2.3, 0)); bate = morro(t, 1.44, 1.85); f = t / 1.5; x = onda(f)
    p.soma("corpo", -2 * e + 2 * bate, 0, .8 * e * x, .5 * e * x, -.8 * e, -1.2 * e - 1.2 * bate)
    p.coluna(-6 * e - 4 * bate, -7 * e - 4 * bate, -9 * e, -4 * e, 14 * e + 4 * bate, 5 * e * x, 7 * e * x); p.soma("cabeca", 0, 0, 13 * e * onda(f, .5)); p.soma("mandibula", -3 * e - 20 * bate)
    for l, s, d in (("_e", 1, 0), ("_d", -1, math.pi)):
        q = onda(f, d); p.soma("ombro" + l, 6 * e); p.soma("braco" + l, 46 * e + 9 * q * e + 12 * bate, 0, s * (-30 * e + 5 * q * e)); p.soma("antebraco" + l, 24 * e + 12 * e * onda(f, d + .6))
        p.soma("mao" + l, 34 * e + 16 * e * onda(f * 2, d + 1.1)); p.soma("garras" + l, 14 * e + 12 * e * onda(f * 2, d + 1.7) - 20 * bate)
    p.cauda(f, 2 * e, 3, 12); p.escala["olho"] = 1 + .55 * linha(t, (.1, 0), (1.45, 1), (1.62, .2), (2.3, 0)) + .18 * bate; p.escala["carne"] = 1 + .05 * e * onda(t * 2)
    return p


def queda(t):
    """Queda sem Fim: a garra esquerda sobe aberta e, em 1 s, desce fechando-se, como quem arranca o chão."""
    p = Pose(); v = lambda *ks: curva(t, *ks); sobe = v((0, 0), (.55, 1), (.82, 1.05), (1.0, 0), (1.75, 0)); puxa = v((.82, 0), (1.0, 1), (1.22, .95), (1.75, 0)); tr = treme(t, 6) * sobe
    p.soma("corpo", 3 * sobe - 4 * puxa, 0, 0, 0, .3 * sobe - 2.2 * puxa, .8 * sobe - .8 * puxa)
    p.coluna(5 * sobe - 14 * puxa, 7 * sobe - 16 * puxa, 0 * sobe - 8 * puxa, -5 * sobe, -20 * sobe + 18 * puxa, -12 * sobe + 20 * puxa, 5 * sobe); p.soma("mandibula", -7 * sobe - 24 * puxa)
    p.soma("ombro_e", 18 * sobe + 4 * puxa); p.soma("braco_e", 118 * sobe + 30 * puxa, 0, -24 * sobe + 10 * puxa); p.soma("antebraco_e", 12 * sobe - 20 * puxa + tr); p.soma("mao_e", 44 * sobe - 26 * puxa + 2 * tr); p.soma("garras_e", 22 * sobe - 30 * puxa)
    p.soma("braco_d", -14 * sobe - 26 * puxa, 0, 22 * sobe + 26 * puxa); p.soma("antebraco_d", 20 * sobe + 6 * puxa); p.soma("mao_d", 16 * sobe + 26 * puxa); p.soma("garras_d", 14 * puxa)
    p.pe("fe", 0, 2.2 * morro(t, .72, 1.0), -3 * linha(t, (.72, 0), (1.0, 1), (1.35, 1), (1.65, 0)), 0); p.pe("fe", 0, 1.4 * morro(t, 1.35, 1.65))
    p.cauda(t / 1.75, -8 * puxa, 4, 8); p.escala["olho"] = 1 + .22 * sobe + .1 * puxa
    return p


def olhos(t):
    """Olhos na Escuridão: rege os seis olhos, uma garra de cada vez a cada segundo; 8 s, ou até o último olho se fechar."""
    p = Pose(); e = linha(t, (0, 0), (.6, 1), (7.4, 1), (8, 0)); f = t / 2; x = onda(f)
    p.soma("corpo", 1.5 * e, 0, 1.2 * e * x, .5 * e * x, -.5 * e + .3 * e * onda(t), 0)
    p.coluna(4 * e + 1.5 * e * onda(t, .5), 5 * e + 2 * e * onda(t, .9), -4 * e, -5 * e, -9 * e - 3 * e * onda(t, 1.4), 10 * e * onda(f, .5), 9 * e * onda(f, 1)); p.soma("mandibula", -10 * e - 5 * e * onda(t, 1))
    for l, s, d in (("_e", 1, 0.0), ("_d", -1, 1.0)):
        u = (t - .75 - d) % 2; w = e * (linha(u, (0, 0), (.14, 1), (.75, 0)) if .75 + d < t < 7.4 else 0)     # o gesto que solta cada tiro
        p.soma("ombro" + l, 8 * e + 4 * w); p.soma("braco" + l, 26 * e + 58 * w + 4 * e * onda(f, d), 0, s * (-66 * e + 50 * w)); p.soma("antebraco" + l, 8 * e - 26 * w); p.soma("mao" + l, 34 * e + 14 * w + 6 * e * onda(t, d)); p.soma("garras" + l, 16 * e - 26 * w)
    p.cauda(f, -6 * e, 4, 11); p.escala["olho"] = 1 + .18 * e + .05 * e * onda(t * 2)
    return p


def adaga(t):
    """Adaga Curvada: arranca a adaga de entre as costelas, arma o braço e a lança em 0,75 s; fica de mão aberta, esperando a volta."""
    p = Pose(); K = lambda *v: curva(t, (0, 0), (.24, v[0]), (.52, v[1]), (.75, v[2]), (.92, v[3]), (1.2, v[4]))
    p.soma("corpo", K(-1, 3, -4, -4, -1), 0, 0, 0, K(-.6, -.8, -1.8, -1.6, -.6), K(0, 1.4, -1.2, -1, 0))
    p.soma("cintura", K(-5, 4, -10, -10, -4), K(4, -18, 15, 18, 6)); p.soma("torax", K(-8, 6, -11, -11, -5), K(8, -28, 24, 30, 9)); p.soma("pescoco_1", K(-6, 0, -6, -5, -3), K(-4, 18, -14, -18, -5)); p.soma("cabeca", K(-10, 2, 12, 12, 6), K(-6, 24, -20, -24, -8)); p.soma("mandibula", K(-4, -10, -24, -14, -7))
    p.soma("ombro_d", K(2, -12, 16, 16, 6)); p.soma("braco_d", K(36, -38, 74, 78, 58), 0, K(-30, 58, 8, -14, 10)); p.soma("antebraco_d", K(58, 62, -20, -16, 4)); p.soma("mao_d", K(6, 34, 6, -12, 30)); p.soma("garras_d", K(-14, -14, 10, 18, 16))
    p.soma("braco_e", K(-8, 34, -28, -32, -10), 0, K(-10, -26, -26, -22, -10)); p.soma("antebraco_e", K(8, 6, 18, 18, 8)); p.soma("mao_e", K(6, 22, 20, 14, 8)); p.soma("garras_e", K(4, 10, 8, 4, 2))
    p.pe("fe", 0, 2.6 * morro(t, .46, .78), -3.4 * linha(t, (.46, 0), (.78, 1)), 0); p.cauda(t / 1.2, K(0, -6, -14, -10, 0), 4, 8); p.escala["olho"] = 1 + .06 * K(0, 1, 2, 2, 1)
    return p


def apanhar(t):
    """A adaga volta à garra e a empurra para trás; ele a crava de novo entre as costelas."""
    p = adaga(1.2); k = 1 - suave((t - .12) / .4); tranco = morro(t, 0, .3); guarda = morro(t, .22, .58); q = Pose()
    for o, v in p.items(): q[o] = [a * k for a in v]
    q.pes = {o: [a * k for a in v] for o, v in p.pes.items()}; q.escala = {o: 1 + (v - 1) * k for o, v in p.escala.items()}
    q.soma("torax", 7 * tranco - 5 * guarda, -14 * tranco + 6 * guarda); q.soma("cintura", 4 * tranco, -8 * tranco); q.soma("braco_d", -22 * tranco + 26 * guarda, 0, 12 * tranco - 22 * guarda); q.soma("antebraco_d", 18 * tranco + 48 * guarda); q.soma("mao_d", -14 * tranco); q.soma("garras_d", -26 * tranco - 12 * guarda); q.soma("cabeca", -7 * guarda, -5 * guarda)
    q.soma("corpo", 1.5 * tranco); return q


def piche(t):
    """Pés Presos: ergue as duas garras, crava-as no chão em 0,8 s e arrasta, derretendo a terra."""
    p = Pose(); v = lambda *ks: curva(t, *ks); sobe = v((0, 0), (.42, 1), (.58, 1), (.8, 0), (1.5, 0)); bate = v((.58, 0), (.8, 1), (1.12, .96), (1.5, 0)); tr = treme(t, 8) * linha(t, (.8, 0), (.86, 1), (1.12, 0))
    p.soma("corpo", 7 * sobe - 9 * bate, 0, 0, 0, 1.2 * sobe - 4.2 * bate + .15 * tr, 1.6 * sobe - 1.4 * bate)
    p.coluna(8 * sobe - 38 * bate, 9 * sobe - 30 * bate, 2 * sobe - 12 * bate, -4 * sobe - 6 * bate, -30 * sobe + 40 * bate + tr, 0, 0); p.soma("mandibula", -14 * sobe - 26 * bate)
    for l, s in (("_e", 1), ("_d", -1)): p.soma("ombro" + l, 16 * sobe + 6 * bate); p.soma("braco" + l, 96 * sobe + 62 * bate + 2 * tr, 0, s * (-26 * sobe - 12 * bate)); p.soma("antebraco" + l, 20 * sobe - 40 * bate); p.soma("mao" + l, 40 * sobe + 4 * bate); p.soma("garras" + l, 20 * sobe - 8 * bate + 3 * tr)
    for k, d in (("fe", -1), ("fd", 1)): p.pe(k, d * 1.8 * linha(t, (.3, 0), (.7, 1), (1.15, 1), (1.45, 0)), 1.6 * morro(t, .3, .7) + 1.2 * morro(t, 1.15, 1.45), 0)
    p.cauda(t / 1.5, -14 * sobe + 6 * bate, 4, 6); p.escala["olho"] = 1 + .2 * sobe + .1 * bate
    return p


def bote(t):
    """Luzes Apagadas: encolhe-se quase no chão por 0,9 s, salta com as duas garras à frente até 1,3 s e se refaz."""
    p = Pose(); b = linha(t, (0, 0), (.4, 1), (.88, 1.08), (1.0, 0)); s = curva(t, (.88, 0), (1.04, 1), (1.24, .9), (1.4, .1), (1.75, 0)); pouso = morro(t, 1.28, 1.7); tr = treme(t, 7) * b * linha(t, (.4, 0), (.85, 1))
    p.soma("corpo", -3 * b + 7 * morro(t, .88, 1.12) - 7 * morro(t, 1.1, 1.4), 0, 0, 0, -5.2 * b + 3.2 * s - 3 * pouso, 3 * b - 1.5 * s)
    p.coluna(-18 * b - 15 * s - 8 * pouso, -16 * b - 13 * s - 8 * pouso, -12 * b - 10 * s, -6 * b - 5 * s, 34 * b + 26 * s + 8 * pouso + tr, 0, 5 * b * onda(t / .9)); p.soma("mandibula", -9 * b - 34 * s)
    for l, q in (("_e", 1), ("_d", -1)): p.soma("ombro" + l, 5 * b + 12 * s); p.soma("braco" + l, 8 * b + 86 * s + 20 * pouso, 0, q * (-30 * b - 16 * s)); p.soma("antebraco" + l, 40 * b - 12 * s); p.soma("mao" + l, 32 * b + 34 * s - 20 * pouso + 2 * tr); p.soma("garras" + l, 16 * b + 16 * s - 18 * pouso)
    for k, d in (("fe", 0), ("fd", .05)): p.pe(k, 0, 8 * morro(t, .9 + d, 1.36 + d), -8 * curva(t, (.9 + d, 0), (1.12 + d, 1), (1.34 + d, .35), (1.7, 0)), -30 * morro(t, .9 + d, 1.3 + d))
    for k, d in (("te", 0), ("td", .05)): p.pe(k, 0, 5 * morro(t, 1.0 + d, 1.42 + d), 9 * curva(t, (.92 + d, 0), (1.14 + d, 1), (1.42 + d, -.35), (1.7, 0)), -40 * morro(t, 1.0 + d, 1.4 + d))
    p.cauda(t / 1.75, -6 * b - 34 * s, 3, 6); p.escala["olho"] = 1 + .12 * b + .3 * s
    return p


def morte_falsa(t):
    """A mesma queda da morte, mas o olho não se apaga: fica acompanhando a presa. 4 s."""
    p = morte(min(t, 2.96)); q = linha(t, (2.3, 0), (2.7, 1)); p.escala["olho"] = 1.12 + .1 * q * onda(t * 1.5); p.escala["carne"] = 1 + .02 * onda(t / 1.3)
    p.soma("garras_e", 9 * q * morro(t % 1.4, .3, .7)); p.soma("mandibula", -3 * q * onda(t / 1.3)); return p


def emboscada(t):
    """Levanta-se atrás da presa com as duas garras no alto e as desce juntas em 0,7 s."""
    p = Pose(); enc = linha(t, (0, 1.05), (.32, 0)); v = lambda *ks: curva(t, *ks); sobe = v((.04, 0), (.38, 1), (.52, 1.06), (.70, 0), (1.4, 0)); bate = v((.52, 0), (.70, 1), (.9, .85), (1.4, 0)); tr = treme(t, 8) * sobe
    p.soma("corpo", -3 * enc + 9 * sobe - 7 * bate, 0, 0, 0, -4.6 * enc + 1.6 * sobe - 3 * bate, .8 * enc + 1.8 * sobe - 2 * bate)
    p.coluna(-14 * enc + 7 * sobe - 20 * bate, -15 * enc + 9 * sobe - 19 * bate, -9 * enc + 2 * sobe - 10 * bate, -8 * enc - 6 * sobe, 16 * enc - 34 * sobe + 26 * bate, 0, 0); p.soma("mandibula", -30 * sobe - 26 * bate)
    for l, s in (("_e", 1), ("_d", -1)): p.soma("ombro" + l, 8 * enc + 24 * sobe + 5 * bate); p.soma("braco" + l, 34 * enc + 112 * sobe + 44 * bate + tr, 0, s * (20 * enc - 22 * sobe - 6 * bate)); p.soma("antebraco" + l, 50 * enc + 12 * sobe - 26 * bate); p.soma("mao" + l, 22 * enc + 46 * sobe - 6 * bate); p.soma("garras" + l, 20 * enc + 22 * sobe - 16 * bate)
    for k, d in (("fe", 0), ("fd", .06)): p.pe(k, 0, 3 * morro(t, .44 + d, .72 + d) + 1.4 * morro(t, 1.0 + d, 1.3 + d), -4.4 * linha(t, (.44 + d, 0), (.70 + d, 1), (1.0 + d, 1), (1.3 + d, 0)))
    p.cauda(t / 1.4, -14 * sobe + 6 * bate, 4, 6); p.escala["olho"] = 1 + .3 * sobe + .12 * bate
    return p


LISTA = [("parada", 4, "loop", parada), ("andar", 1.6, "loop", andar), ("espreitar", 1.6, "loop", espreitar), ("galope", 1.2, "loop", galope),
         ("garra", .85, "once", garra), ("mordida", .8, "once", mordida), ("esmagar", 1.5, "once", esmagar), ("olhar_laser", 5.5, "once", olhar_laser),
         ("tempestade", 2.75, "once", tempestade), ("clones", 1.75, "once", clones), ("desdobrar", .75, "once", desdobrar), ("sumir", .6, "once", sumir),
         ("surgir", 1.2, "once", surgir), ("pesadelo", 2.6, "once", pesadelo), ("riso", 2.4, "once", riso), ("morte", 3, "hold", morte),
         ("raspar", 1, "once", raspar), ("investida", 1, "loop", investida), ("frear", .5, "once", frear), ("tonto", 3, "once", tonto), ("descanso", 3, "once", descanso),
         ("quebrado", 2, "once", quebrado), ("hipnose", 2.3, "once", hipnose), ("queda", 1.75, "once", queda), ("olhos", 8, "once", olhos), ("adaga", 1.2, "once", adaga),
         ("apanhar", .6, "once", apanhar), ("piche", 1.5, "once", piche), ("bote", 1.75, "once", bote), ("morte_falsa", 4, "once", morte_falsa), ("emboscada", 1.4, "once", emboscada)]
SEM_PERNAS = {"garra", "mordida", "riso", "investida"}      # somam-se à corrida: não mexem nas pernas


def enxuga(ks, tol):
    """Tira os quadros que a reta entre os vizinhos já reproduz."""
    if len(ks) < 3: return ks
    a, b = ks[0], ks[-1]; pior, onde = 0, 0
    for i in range(1, len(ks) - 1):
        w = (ks[i][0] - a[0]) / (b[0] - a[0]); e = max(abs(ks[i][c] - a[c] - (b[c] - a[c]) * w) for c in (1, 2, 3))
        if e > pior: pior, onde = e, i
    return [a, b] if pior <= tol else enxuga(ks[:onde + 1], tol)[:-1] + enxuga(ks[onde:], tol)


def pose(nome, t):
    f = next(l[3] for l in LISTA if l[0] == nome); p = f(t)
    return p if nome in SEM_PERNAS else p.resolve()


def montar():
    out = {}
    for nome, dur, modo, f in LISTA:
        n = round(dur * 20); ossos = {}
        for i in range(n + 1):
            p = pose(nome, i / 20)
            for o, v in p.items():
                q = ossos.setdefault(o, {"rotation": [], "position": [], "scale": []})
                q["rotation"].append([i / 20, *v[:3]]); q["position"].append([i / 20, *v[3:]])
            for o, e in p.escala.items(): ossos.setdefault(o, {"rotation": [], "position": [], "scale": []})["scale"].append([i / 20, e, e, e])
        limpo = {}
        for o, cs in ossos.items():
            for c, ks in cs.items():
                rep = 1 if c == "scale" else 0
                if not ks or all(abs(x - rep) < .004 + .016 * (c != "scale") for k in ks for x in k[1:]): continue
                limpo.setdefault(o, {})[c] = [[round(x, 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.05, scale=.01)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


ANIMACOES = montar()
if __name__ == "__main__":
    print({k: (len(a["ossos"]), sum(len(c) for o in a["ossos"].values() for c in o.values())) for k, a in ANIMACOES.items()})
