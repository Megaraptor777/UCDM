"""
As animações da Mater Natura Gaia. Cada uma é uma função pose(t) (t em segundos); aqui elas viram quadros-chave, já
enxutos, na convenção do Blockbench 5: ângulos em graus no espaço do modelo (x+ levanta o que aponta para a frente,
y+ vira para a esquerda dela, z+ abaixa a asa esquerda). O lado direito é sempre o espelho do esquerdo, salvo nos golpes.

Os tempos dos golpes e habilidades são os do MaterNaturaGaiaEntity (20 ticks = 1 s): mordida acerta em 0,4 s, garra em 0,45 s,
o Raio Solar sai de 1 s a 5 s, as bombas em 1,25/1,75/2,25 s, e Ultra, Voo Supersônico, Escudo e Camuflagem agem em 1 s.

No chão ela anda (`andar`, a passada medida pela distância: PASSADA) e dá os mesmos golpes e habilidades com as patas fincadas (`chao_*`): as
pernas são resolvidas por `planta`, que dobra cada uma para o pé não sair do lugar.
"""
import math
import numpy as np

BATIDA = 1.2
# base da asa em repouso: para trás, para a ponta, normal (as mesmas de construir_modelo.py)
N = np.array([-0.7804, -0.5086, -0.3636]); T = np.array([-0.305, -0.199, 0.932]); N /= np.linalg.norm(N); T -= N * (N @ T); T /= np.linalg.norm(T)
U = np.cross(N, T); U = U if U[1] > 0 else -U
M0 = np.stack([T, U, np.cross(T, U)], 1)


def giro(eixo, graus):
    x, y, z = np.array(eixo, float) / np.linalg.norm(eixo); a = math.radians(graus); c, s = math.cos(a), math.sin(a)
    K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + s * K + (1 - c) * K @ K


def aponta(ponta, tras):
    """Orientação da asa esquerda com a ponta para `ponta` e a borda de fuga para `tras`."""
    u = np.array(ponta, float); u /= np.linalg.norm(u); t = np.array(tras, float); t -= u * (t @ u); t /= np.linalg.norm(t)
    return np.stack([t, u, np.cross(t, u)], 1) @ M0.T


POUSO, VOO = np.eye(3), aponta((-1, .02, .05), (0, 0, 1))
RECUO = aponta((-.62, .12, .8), (.8, 0, .62))              # recolhida para trás, no voo supersônico
GUARDA = aponta((.36, -.02, -1), (-.15, -1, 0))            # fechada na frente do peito, como um escudo
CASULO = aponta((.27, .16, -1), (-.42, -1, .1))            # fechadas como cortinas de folhas, com a cabeça encolhida atrás delas
CASULO_CHAO = aponta((.27, .68, -1), (-.42, -1, -.3))        # o mesmo, com as patas no chão: as asas fecham mais para o alto
GUARDA_CHAO = aponta((.36, .2, -1), (-.15, -1, 0))
CEU = aponta((-.62, .85, -.1), (0, .1, 1))                 # aberta para o alto
CAIDA = aponta((-.95, -.36, .25), (.2, .1, 1))             # largada no chão


def log(R):
    c = max(-1, min(1, (np.trace(R) - 1) / 2)); a = math.acos(c)
    if a < 1e-6: return (0, 1, 0), 0
    v = np.array([R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]])
    return (v / np.linalg.norm(v) if np.linalg.norm(v) > 1e-9 else (0, 1, 0)), math.degrees(a)


def entre(A, B, w): e, a = log(B @ A.T); return giro(e, a * w) @ A
def suave(x): x = max(0, min(1, x)); return x * x * (3 - 2 * x)


def linha(t, *ks):
    """Valor em t passando pelos pares (tempo, valor), com partida e chegada macias em cada trecho."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]


def vibra(t, f=9): return math.sin(t * f * 2 * math.pi)


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; as asas ficam como matrizes até o fim."""
    def __init__(self): super().__init__(); self.asa = {"e": [POUSO, np.eye(3), np.eye(3)], "d": [POUSO, np.eye(3), np.eye(3)]}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def par(self, osso, x=0, y=0, z=0):
        self.soma(osso + "_e", x, y, z); return self.soma(osso + "_d", x, -y, -z)
    def pescoco(self, a, b, c, d, cabeca=0, y=0):
        for i, v in enumerate((a, b, c, d)): self.soma(f"pescoco_{i + 1}", v, y / 4)
        return self.soma("cabeca", cabeca)
    def asas(self, R, dobra=(0, 0), mao=(0, 0), lados="ed"):
        """dobra/mao: (sobe, recolhe) em graus do antebraço e da mão, no plano da própria asa."""
        for l in lados: self.asa[l] = [R] + [giro(T, -a) @ giro(N, -b) for a, b in (dobra, mao)]
        return self
    def leva_asas(self, R, w, dobra=(0, 0), mao=(0, 0), lados="ed"):
        alvo = [R] + [giro(T, -a) @ giro(N, -b) for a, b in (dobra, mao)]
        for l in lados: self.asa[l] = [entre(a, b, w) for a, b in zip(self.asa[l], alvo)]
        return self


# ================================================= movimentos de base =================================================
def cauda(p, f, altura=0, onda=5, lado=6, meia=True):
    """Onda que corre pela cauda; `f` = fase (voltas)."""
    for i in range(6):
        p.soma(f"cauda_{i + 1}", altura * (1 - i * .12) + onda * math.sin(2 * math.pi * f - i * .75) * (.6 + i * .14), lado * math.sin(math.pi * f - i * .7) * (.5 + i * .16) if meia else 0)


def bate(p, f, media=8, amp=38, abre=0, sobe=5, R=VOO):
    """Uma batida por volta de f: desce de 0 a 0,5 e sobe recolhendo de 0,5 a 1; as pontas atrasam em relação ao ombro."""
    a = 2 * math.pi * f; s = math.sin(a); recolhe = max(0, -s) ** 1.5
    phi = media + amp * math.cos(a) + amp * .12 * math.cos(2 * a)
    p.asas(giro((0, 0, 1), -phi) @ giro((0, 1, 0), abre + 9 * recolhe - 5 * max(0, s)) @ R,
           (s * amp * .42 - 4, 17 * recolhe), (s * amp * .38, 11 * recolhe - 4))
    p.soma("corpo", py=-sobe * math.cos(a - .7), x=1.2 * math.sin(a))
    p.soma("folhagem_costas", 2.2 * math.sin(a + .6))
    return p


def pernas_soltas(p, f, recolhe=0):
    """Pendem dobradas sob o corpo; recolhe = 1: esticadas para trás, no voo."""
    b = 2.5 * math.sin(2 * math.pi * f + .8); r = recolhe
    p.par("perna_f", -30 - 26 * r + b); p.par("canela_f", 40 - 62 * r - b); p.par("pe_f", -42 - 16 * r)
    p.par("coxa_t", -16 - 44 * r - b); p.par("joelho_t", 14 - 28 * r); p.par("canela_t", -22 + 4 * r + b); p.par("pe_t", -38 - 14 * r)
    return p


CHAO = False            # True enquanto se monta a versão de um golpe ou habilidade dada com as patas no chão


def pairar(t, incl=15, amp=38, media=8, sobe=5, per=BATIDA):
    if CHAO: return parada(t).soma("corpo", incl - 15)
    f = t / per; p = Pose(); bate(p, f, media, amp, 0, sobe); p.soma("corpo", incl, py=15)
    p.pescoco(-3, -2, -3, -2, -5 + 1.5 * math.sin(2 * math.pi * f + .5)); p.soma("mandibula", -3 - 1.5 * math.sin(math.pi * f))
    for i in range(4): p.soma(f"pescoco_{i + 1}", 1.6 * math.sin(2 * math.pi * f - .5 - i * .4), 1.6 * math.sin(math.pi * f - i * .5))
    cauda(p, f, -5, 4, 6); return pernas_soltas(p, f)


def rasante(p, f, k=1):
    """O pescoço estendido e as pernas para trás."""
    p.pescoco(-26 * k, -20 * k, -10 * k, 18 * k, 36 * k); cauda(p, f, -4, 3.5, 4); return pernas_soltas(p, f, k)


# ===================================================== animações =====================================================
def parada(t):          # de pé, como na imagem de referência
    f = t / 5; s = lambda k=1, d=0: math.sin(2 * math.pi * (f * k) + d); p = Pose()
    p.soma("corpo", .5 * s(2), py=.0)
    for i in range(4): p.soma(f"pescoco_{i + 1}", 1.0 * s(2, -.5 - i * .5), 2.0 * s(1, -i * .4))
    p.soma("cabeca", 1.3 * s(2, -2), 3.2 * s(1, -1.4), 1.2 * s(1, .5)); p.soma("mandibula", -1.6 - 1.6 * s(2, .3))
    for i in range(6): p.soma(f"cauda_{i + 1}", .9 * s(2, -i * .5), (2 + i * .7) * s(1, -.8 - i * .55))
    p.asas(giro((0, 0, 1), -2.2 * s(2, .4)), (2 * s(2, -.2), 2 + 2 * s(2, -.3)), (1.6 * s(2, -.8), 1.5 * s(1, 1)))
    p.par("orelha", 3 * max(0, s(4, 1)) ** 3, 5 * max(0, s(3)) ** 5); p.soma("folhagem_costas", 1.1 * s(3), 0, .9 * s(2, 1)); return p


def voar(t):
    f = t / 1.1; p = Pose(); bate(p, f, 6, 30, 5, 4); p.soma("corpo", 1, py=2); rasante(p, f)
    for i in range(4): p.soma(f"pescoco_{i + 1}", 1.8 * math.sin(2 * math.pi * f - .3 - i * .5))
    p.soma("mandibula", -2); return p


def disparada(t):       # voo supersônico: asas recolhidas para trás, tremendo com o vento
    f = t / .4; s = math.sin(2 * math.pi * f); p = Pose()
    p.asas(giro((0, 0, 1), -4 - 3 * s) @ RECUO, (3 * math.sin(2 * math.pi * f - 1), 12), (4 * math.sin(2 * math.pi * f - 2), 9))
    p.soma("corpo", -4 + .6 * s, 0, 1.6 * math.sin(math.pi * f), py=2 + .8 * s); rasante(p, f / 2, 1.12)
    p.soma("mandibula", -9 + s); p.par("orelha", -9 + 3 * s); p.soma("folhagem_costas", 9 + 3 * s); return p


def descida(t):         # a chegada: desce do céu com as asas abertas e as patas à frente
    f = t / 1.6; p = Pose(); bate(p, f, 20, 24, -4, 4); p.soma("corpo", 26, py=16); cauda(p, f, 3, 4, 5)
    p.pescoco(-8, -8, -10, -12, -16); p.soma("mandibula", -16 - 4 * math.sin(2 * math.pi * f)); b = 4 * math.sin(2 * math.pi * f)
    p.par("perna_f", 4 + b, 6); p.par("canela_f", 14 - b); p.par("pe_f", -8); p.par("coxa_t", 4 - b); p.par("joelho_t", 6); p.par("canela_t", 4); p.par("pe_t", -14); return p


def mordida(t):         # acerta em 0,4 s
    p = pairar(t, 15, 34); r = linha(t, (0, 0), (.24, 1), (.4, 0)); g = (.6 if CHAO else 1) * linha(t, (.24, 0), (.4, 1), (.52, .9), (.9, 0)); a = linha(t, (0, 0), (.24, .75), (.34, 1), (.41, 0), (.9, 0))
    p.pescoco(20 * r - 58 * g, 24 * r - 41 * g, 4 * r - 6 * g, -22 * r + 24 * g, -24 * r + 34 * g); p.soma("mandibula", -40 * a)
    p.soma("cabeca", 0, 0, 13 * linha(t, (.4, 0), (.5, 1), (.62, -1), (.76, .4), (.9, 0)))      # sacode a presa
    p.soma("corpo", 5 * r - 24 * g, pz=5 * r - 6 * g, py=-9 * g); p.soma("cauda_1", -5 * r + 2 * g); p.par("coxa_t", 20 * g); p.par("perna_f", 16 * g); p.leva_asas(CEU, .3 * r); return p


def garra(t):           # a pata direita, em 0,45 s
    p = pairar(t, 15, 34); r = linha(t, (0, 0), (.3, 1), (.45, 0)); g = linha(t, (.3, 0), (.45, 1), (.6, .85), (1, 0))
    p.soma("corpo", 11 * r - 8 * g, -13 * r + 17 * g, -6 * r + 7 * g, pz=3 * r - 9 * g)
    p.soma("perna_f_d", 88 * r + (66 if CHAO else 48) * g, -14 * r + 26 * g, 30 * r - 22 * g); p.soma("canela_f_d", 34 * r - 30 * g); p.soma("pe_f_d", 58 * r - 14 * g)
    p.soma("perna_f_e", -8 * r - 10 * g); p.pescoco(6 * r - 6 * g, 6 * r - 5 * g, 0, -5 * r, -8 * r + 8 * g, 14 * r - 14 * g); p.soma("mandibula", -20 * max(r, g))
    for i in range(1, 5): p.soma(f"cauda_{i}", 0, 5 * r - 8 * g)
    p.leva_asas(CEU, .32 * r); return p


def solar(t):           # junta a luz com as asas abertas ao sol; o raio sai de 1 s a 5 s
    k = linha(t, (0, 0), (.8, 1), (5, 1), (5.5, 0)); fogo = linha(t, (.95, 0), (1.02, 1), (4.95, 1), (5.15, 0)); tranco = linha(t, (.97, 0), (1.05, 1), (1.6, 0))
    p = pairar(t, 15 - 3 * k, 38 - 25 * k, 8 + 20 * k, 5 - 4 * k); carga = linha(t, (0, 0), (.85, 1), (1.02, 0)); v = vibra(t, 7) * fogo * .5
    p.pescoco(7 * carga - 6 * fogo + 5 * tranco, 9 * carga - 4 * fogo + 4 * tranco, -8 * carga - 2 * fogo, -8 * carga + 2 * fogo + v, -4 * carga - 4 * fogo + v)
    p.soma("mandibula", -14 * carga - 34 * fogo + v * 2); p.soma("corpo", 0, 0, .5 * v); p.par("orelha", -6 * fogo + v * 3)
    p.leva_asas(CEU, .45 * k, (0, -6), (0, -6)); p.soma("folhagem_costas", 5 * k + v * 2)
    for i in range(1, 7): p.soma(f"cauda_{i}", -2.5 * k)
    return p


def ultra(t):           # fecha-se num casulo de folhas, desabrocha em 1 s e fica se curando
    fecha = linha(t, (0, 0), (.75, 1), (.92, 1), (1.12, 0)); abre = linha(t, (.92, 0), (1.15, 1.12), (1.5, 1), (6.4, 1), (7, 0)); f = max(0, t - 1) / 3
    p = pairar(t, 15 + 9 * abre - 13 * fecha, 38 - 22 * max(abre, fecha), 8 + 12 * abre, 4); pulso = math.sin(2 * math.pi * f) * abre
    p.leva_asas(CASULO_CHAO if CHAO else CASULO, fecha, (-12, 14), (-16, 8)); p.leva_asas(CEU, .55 * abre, (0, -7 - 2 * pulso), (0, -7))
    p.pescoco(9 * fecha + 7 * abre, -14 * fecha + 8 * abre + 2 * pulso, -38 * fecha + 3 * abre + 2 * pulso, -40 * fecha - 6 * abre, -22 * fecha + 8 * abre + 3 * pulso)
    p.soma("mandibula", -30 * linha(t, (.92, 0), (1.1, 1), (1.7, .9), (2.3, .15), (6.6, 0))); p.par("perna_f", 20 * fecha); p.par("coxa_t", 26 * fecha)
    for i in range(1, 7): p.soma(f"cauda_{i}", 10 * fecha - 4 * abre)
    p.soma("folhagem_costas", 10 * abre + 3 * pulso); return p


def floral(t):          # três bombas cuspidas: 1,25 s, 1,75 s e 2,25 s
    p = pairar(t, 15, 32); r = g = 0
    for h in (1.25, 1.75, 2.25):
        ini = h - (.75 if h == 1.25 else .27); r += linha(t, (ini, 0), (h - .1, 1), (h, 0)); g += linha(t, (h - .1, 0), (h, 1), (h + .23, 0))
    p.pescoco(12 * r - 14 * g, 15 * r - 14 * g, 2 * r - 6 * g, -12 * r + 12 * g, -14 * r + 16 * g); p.soma("mandibula", -9 * r - 40 * g)
    p.soma("corpo", 4 * r - 5 * g, pz=3 * r - 4 * g); p.soma("cauda_1", -3 * r + 5 * g); p.leva_asas(CEU, .22 * r); return p


def arranque(t):        # encolhe, ergue as asas e se lança em 1 s (daí em diante, disparada)
    r = linha(t, (0, 0), (.7, 1), (1, 0)); g = linha(t, (.78, 0), (1, 1)); p = pairar(t, 15, 38 - 30 * max(r, g)); p.soma("corpo", 14 * r - 19 * g, pz=11 * r - 10 * g, py=-3 * r - 5 * g)
    p.leva_asas(CEU, .95 * r); p.leva_asas(giro((0, 0, 1), -4) @ RECUO, g, (0, 12), (0, 9)); p.pescoco(18 * r - 26 * g, 22 * r - 20 * g, 6 * r - 9 * g, -20 * r + 22 * g, -26 * r + 42 * g)
    p.soma("mandibula", -12 * r - 9 * g); p.par("perna_f", 14 * r - 34 * g); p.par("canela_f", 34 * g); p.par("coxa_t", 18 * r - 44 * g); p.par("joelho_t", -28 * g); p.par("orelha", -9 * g); return p


def escudo(t):          # fecha as asas na frente do corpo e abre num estouro de folhas em 1 s
    r = linha(t, (0, 0), (.6, 1), (.9, 1), (1.05, 0)); g = linha(t, (.9, 0), (1.07, 1), (1.35, .9), (2, 0)); p = pairar(t, 15, 38 - 24 * max(r, g), 8, 4)
    p.leva_asas(GUARDA_CHAO if CHAO else GUARDA, r, (0, 10), (0, -4)); p.leva_asas(CEU, .7 * g, (0, -8), (0, -8)); p.soma("corpo", 9 * r + 5 * g, pz=4 * r - 4 * g)
    p.pescoco(8 * r + 4 * g, 12 * r + 2 * g, -14 * r, -22 * r + 6 * g, -16 * r + 10 * g); p.soma("mandibula", -34 * linha(t, (.92, 0), (1.05, 1), (1.4, .8), (1.7, 0)))
    p.par("perna_f", 16 * r + 10 * g); p.soma("cauda_1", 9 * r - 6 * g); p.soma("cauda_2", 9 * r - 4 * g); p.soma("folhagem_costas", -4 * r + 12 * g); return p


def canto(t):           # ergue o pescoço para o céu e canta; a onda sai em 1,5 s
    k = linha(t, (0, 0), (.7, 1), (1.65, 1), (2, 0)); voz = linha(t, (.6, 0), (.85, .5), (1.3, .6), (1.5, 1), (1.75, .7), (1.95, 0)); b = math.sin(2 * math.pi * t * 1.25) * k
    p = pairar(t, 15 + 4 * k, 38 - 18 * k, 8 + 10 * k, 4); p.pescoco(12 * k, 9 * k, 7 * k, 14 * k + 2 * b, 26 * k + 3 * b); p.soma("mandibula", -34 * voz)
    for i in range(1, 5): p.soma(f"pescoco_{i}", 0, 4 * b)
    p.soma("cabeca", 0, 5 * b, 4 * b); p.leva_asas(CEU, .5 * k, (0, -5), (0, -5)); p.par("orelha", 6 * k)
    for i in range(1, 7): p.soma(f"cauda_{i}", -3 * k, 4 * b)
    return p


def camuflagem(t):      # enrola-se nas folhas e some em 1 s
    k = linha(t, (0, 0), (.85, 1), (1.45, 1), (2, 0)); v = vibra(t, 6) * linha(t, (.6, 0), (.9, 1), (1.1, 0)); p = pairar(t, 15 - 10 * k, 38 - 30 * k, 8, 4)
    p.leva_asas(CASULO_CHAO if CHAO else CASULO, k, (-12 + v, 14), (-16, 8)); p.pescoco(9 * k, -14 * k, -38 * k, -40 * k, -22 * k, 10 * k); p.par("perna_f", 22 * k); p.par("coxa_t", 28 * k)
    for i in range(1, 7): p.soma(f"cauda_{i}", 9 * k, -13 * k)
    p.soma("folhagem_costas", v * 3); return p


def morte(t):           # tenta bater asas, urra, desaba de barriga e murcha
    luta = linha(t, (0, 1), (.7, .8), (1.15, 0)); q = linha(t, (.55, 0), (1.35, 1)); quique = linha(t, (1.3, 0), (1.42, 1), (1.6, 0)); m = linha(t, (1.5, 0), (3, 1)); v = vibra(t, 5) * luta
    a = pairar(t * 1.35, 15, 38); p = Pose()
    for o, x in a.items(): p.soma(o, *[c * (1 - q) for c in x])
    p.asa = a.asa; urro = linha(t, (0, 0), (.3, 1), (.75, .9), (1.2, 0))
    p.pescoco(11 * urro - 44 * q, 13 * urro - 32 * q - 3 * m, 6 * urro - 2 * q, 6 * urro + 26 * q, 14 * urro + 46 * q, 10 * v + 16 * q); p.soma("cabeca", 0, 6 * v, 9 * v + 14 * q); p.soma("mandibula", -34 * urro - 9 * q)
    p.soma("corpo", 3 * v, 2 * v, 6 * v + 5 * q, py=-14.5 * q + 2.2 * quique - 1 * m); p.leva_asas(CAIDA, q, (-6 - 3 * m, 9), (-4 - 3 * m, 6 + 4 * m))
    p.par("perna_f", 66 * q, 12 * q); p.par("canela_f", 6 * q); p.par("pe_f", -66 * q); p.par("coxa_t", -56 * q, 8 * q); p.par("joelho_t", -14 * q); p.par("canela_t", -18 * q); p.par("pe_t", -4 * q)
    for i, x in enumerate((4, 3, -4, -8, -9, -8)): p.soma(f"cauda_{i + 1}", x * q, 5 * q)
    p.soma("folhagem_costas", -13 * m, 0, 6 * m); p.par("orelha", 0, 0, 12 * m); return p


# ================================================ no chão ================================================
# as juntas das pernas paradas (y, z), do lado esquerdo, e o x de cada par; o pé fica 5 acima do chão
FRENTE, TRAS = [(45, -21), (25, -15), (5, -20.5)], [(46, 25), (23.5, 21), (15.5, 29), (5, 27.5)]
PERNAS = {"f_e": (-17, FRENTE, 1), "f_d": (17, FRENTE, -1), "t_e": (-16, TRAS, 1), "t_d": (16, TRAS, -1)}
NOMES = {"f": ("perna_f", "canela_f", "pe_f"), "t": ("coxa_t", "joelho_t", "canela_t", "pe_t")}
EIXO = np.array([0, 44.0, 6])        # o pivô do corpo


def matriz(x, y, z): return giro((0, 0, 1), z) @ giro((0, 1, 0), y) @ giro((1, 0, 0), x)
def angulos(R): return [math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0]))]


def perna_ate(qual, corpo, alvo, passo, giro_pe):
    """
    Dobra uma perna para o tornozelo cair em `alvo` (x, y, z no mundo), com o corpo em `corpo` (rx, ry, rz, px, py, pz) e o pé virado
    `giro_pe` graus. `passo`: quanto a canela de trás acompanha a passada. Devolve os ângulos de cada osso e quanto faltou de perna.
    """
    x, juntas, s = PERNAS[qual]; B = matriz(*corpo[:3]); quadril = np.array([x, *juntas[0]]); H = EIXO + B @ (quadril - EIXO) + corpo[3:]
    v = B.T @ (np.array(alvo, float) - H); rz = math.degrees(math.atan2(v[0], -v[1])); T = np.array([-math.hypot(v[0], v[1]), v[2]])      # (y, z) no plano da perna
    seg = [np.array(b, float) - a for a, b in zip(juntas, juntas[1:])]; ang = lambda q: math.degrees(math.atan2(q[1], q[0])); vira = lambda q, a: np.array([math.cos(math.radians(a)) * q[0] - math.sin(math.radians(a)) * q[1], math.sin(math.radians(a)) * q[0] + math.cos(math.radians(a)) * q[1]])
    a, b = seg[:2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); melhor = None
    for extra in ([0] if len(seg) == 2 else sorted(range(-60, 61, 3), key=abs)):       # a canela cede o que for preciso
        fc = passo + extra; D = T - vira(seg[2], fc) if len(seg) == 3 else T; d = np.linalg.norm(D); falta = max(0, d - .995 * (la + lb), abs(la - lb) * 1.02 - d)
        if melhor is None or falta < melhor[0] - 1e-6: melhor = (falta, fc, D, d)
        if falta == 0: break
    falta, fc, D, d = melhor; d = min(max(d, abs(la - lb) * 1.02), .995 * (la + lb))
    A = math.degrees(math.acos((la * la + d * d - lb * lb) / (2 * la * d))); C = math.degrees(math.acos((lb * lb + d * d - la * la) / (2 * lb * d))); lado = 1 if len(seg) == 3 else -1
    perto = lambda g: (g + 180) % 360 - 180
    fa, fb = perto(ang(D) + lado * A - ang(a)), perto(ang(D) - lado * C - ang(b)); gira = [fa, perto(fb - fa)] + ([perto(fc - fb)] if len(seg) == 3 else []); total = fa if len(gira) == 0 else sum(gira)
    pe = angulos((B @ giro((0, 0, 1), rz) @ giro((1, 0, 0), total)).T @ giro((1, 0, 0), giro_pe))
    return [[gira[0], 0, rz]] + [[g, 0, 0] for g in gira[1:]] + [pe], falta


def planta(p, livre=None, pes=None):
    """
    Finca as patas: o corpo faz o que quiser e as pernas se dobram para os pés ficarem no lugar (ou em `pes`: pata -> (dx, y, dz, giro)).
    `livre`: pata -> 0..1, quanto ela sai do chão para fazer o que a animação manda. Se a perna não alcança, o corpo é que baixa.
    """
    livre, pes = livre or {}, pes or {}; corpo = p.setdefault("corpo", [0.0] * 6); solta = pernas_soltas(Pose(), 0); ganho = {o: p.pop(o) for o in list(p) if o[:-2] in NOMES["f"] + NOMES["t"]}
    for _ in range(12):
        feito, falta = {}, 0
        for q, (x, juntas, s) in PERNAS.items():
            dx, y, dz, g = pes.get(q, (0, 0, 0, 0)); feito[q], f = perna_ate(q, corpo, (x + dx, juntas[-1][0] + y, juntas[-1][1] + dz), dz * .55, g)
            if livre.get(q, 0) < .5: falta = max(falta, f)
        if falta < .05: break
        corpo[4] -= falta + .1
    for q, angs in feito.items():
        w = livre.get(q, 0)
        for o, a in zip(NOMES[q[0]], angs):
            o += q[1:]; alvo = [u + v for u, v in zip(solta.get(o, [0] * 6), ganho.get(o, [0] * 6))]; p.soma(o, *[a[i] * (1 - w) + alvo[i] * w for i in range(3)])
    return ergue_cauda(p)


CAUDA = [(40.5, 37), (32, 51), (27, 66), (24.5, 83), (25, 100), (29.5, 119), (34.5, 133)]      # (y, z) das juntas (as de construir_modelo.py) e da ponta
GROSSURA = (10, 8, 6, 5, 8, 13, 16)          # com as plumas


def ergue_cauda(p):
    """No chão a cauda não pode atravessar o piso: a base dela sobe o que for preciso, e as juntas seguintes a deitam de novo."""
    corpo = p.get("corpo", [0.0] * 6)
    for _ in range(60):
        M, o = matriz(*corpo[:3]), EIXO + corpo[3:] + matriz(*corpo[:3]) @ (np.array([0, *CAUDA[0]]) - EIXO); baixo = 99
        for i in range(6):
            M = M @ matriz(*p.get(f"cauda_{i + 1}", [0] * 3)[:3]); o = o + M @ np.array([0, CAUDA[i + 1][0] - CAUDA[i][0], CAUDA[i + 1][1] - CAUDA[i][1]]); baixo = min(baixo, o[1] - GROSSURA[i + 1])
        if baixo >= 4: break
        p.soma("cauda_1", -1); p.soma("cauda_3", -.5)
    return p


def no_chao(f, livre=None):
    """A mesma animação, dada com as patas no chão e as asas recolhidas."""
    def g(t):
        global CHAO; CHAO = True
        try: return planta(f(t), livre(t) if livre else None)
        finally: CHAO = False
    return g


def pata_erguida(t): return {"f_d": linha(t, (.03, 0), (.2, 1), (.62, 1), (.88, 0))}


APOIO, PASSO = .63, 34.0       # parte da passada em que cada pata fica no chão, e quanto o corpo avança nesse tempo
PASSADA = {"andar": PASSO / APOIO}
FASE = {"t_e": 0, "f_e": .25, "t_d": .5, "f_d": .75}


def pisada(f):
    """Onde está o pé na fase f da passada: (adiante, altura, giro). Ele rola na ponta dos dedos antes de sair do chão."""
    f %= 1; rola = lambda p: (5 * math.cos(math.radians(p)) - 13 * math.sin(math.radians(p)) - 5, 5 * math.sin(math.radians(p)) + 13 * math.cos(math.radians(p)) - 13)      # tornozelo em volta da ponta dos dedos
    if f < APOIO:
        z = PASSO * (f / APOIO - .5); g = -24 * suave((f / APOIO - .72) / .28); y, dz = rola(g); return z + dz, y, g
    w = (f - APOIO) / (1 - APOIO); z = PASSO * (.5 - suave(w) * 1.0); g = linha(w, (0, -24), (.3, -44), (.78, 9), (1, 0)); y, dz = rola(min(g, 0)); return z + dz * (1 - w), y + 9.5 * math.sin(math.pi * w) ** 1.15, g


def andar(t):           # passo pesado de quadrúpede: trás esquerda, frente esquerda, trás direita, frente direita
    f = t / 1.2; a = 2 * math.pi * f; p = Pose(); s = lambda k=1, d=0.0: math.sin(k * a + d)
    p.soma("corpo", 1.0 * s(2, .9), 2.4 * s(1, .5), 2.2 * s(1, 1.2), px=1.5 * s(1, 1.2), py=-5.2 + 1.1 * s(2, -.4))
    for i in range(4): p.soma(f"pescoco_{i + 1}", (-3.5, -2, 2, 4)[i] + 1.5 * s(2, -.7 - i * .5), -.8 * s(1, .5) + 1.1 * s(1, -.5 - i * .45))
    p.soma("cabeca", 1 - 1.6 * s(2, -2.2), -.8 * s(1, -1.6), -1.8 * s(1, .9)); p.soma("mandibula", -2.5 - 1.5 * s(1))
    for i in range(6): p.soma(f"cauda_{i + 1}", 1 + 1.3 * s(2, -.6 - i * .6), (2.6 + i * .8) * s(1, 2.6 - i * .6))
    p.asas(giro((0, 0, 1), -2 - 2.2 * s(2, -.5)), (2.2 * s(2, -1.2), 4 + 1.5 * s(2, -1)), (2 * s(2, -1.8), 3 + 1.5 * s(1, 1))); p.par("orelha", 2 * s(2, -1)); p.soma("folhagem_costas", 1.6 * s(2, -1), 0, 1.4 * s(1, .4))
    pes = {}
    for q, d in FASE.items(): z, y, g = pisada(f - d); pes[q] = (0, y, z, g)
    return planta(p, pes=pes)


def pouso(t):           # as patas tocam o chão em 0,1 s: o corpo afunda, as asas se abrem para frear e se recolhem
    q = linha(t, (0, 0), (.22, 1), (.7, 0)); e = linha(t, (0, 1), (.8, 0)); p = parada(t); p.soma("corpo", 9 * e - 9 * q, py=-9 * q); p.leva_asas(CEU, .75 * e, (0, -5), (0, -5))
    p.pescoco(9 * q - 5 * e, 7 * q - 5 * e, 3 * q, -5 * q, -9 * q); p.soma("mandibula", -16 * linha(t, (.1, 0), (.3, 1), (.75, 0)))
    for i in range(1, 7): p.soma(f"cauda_{i}", -2 * e - 2 * q)
    p.soma("folhagem_costas", 7 * q); return planta(p)


def decolagem(t):       # agacha com as asas no alto e salta batendo-as: as patas saem do chão em 0,35 s
    r = linha(t, (0, 0), (.28, 1), (.42, 0)); g = linha(t, (.3, 0), (.5, 1)); chao = parada(t); chao.soma("corpo", 4 * r, py=-10 * r); planta(chao); ar = bate(Pose(), max(0, t - .3) / BATIDA, 8, 38); ar.soma("corpo", 15, py=15); pernas_soltas(ar, t / BATIDA)
    p = Pose()
    for o in set(chao) | set(ar):
        if o != "asa": u, v = chao.get(o, [0] * 6), ar.get(o, [0] * 6); p.soma(o, *[a + (b - a) * g for a, b in zip(u, v)])
    for l in "ed": p.asa[l] = [entre(entre(A, B, r), C, g) for A, B, C in zip(chao.asa[l], [CEU, np.eye(3), np.eye(3)], ar.asa[l])]
    p.pescoco(6 * r, 6 * r, 0, -6 * r, -6 * r); p.soma("mandibula", -14 * r); return ergue_cauda(p) if g < 1 else p


NO_CHAO = [("chao_ataque_mordida", .9, mordida, None), ("chao_ataque_garra", 1, garra, pata_erguida), ("chao_raio_solar", 5.5, solar, None), ("chao_ultra", 7, ultra, None), ("chao_bomba_floral", 2.75, floral, None),
           ("chao_escudo_natural", 2, escudo, None), ("chao_cancao", 2, canto, None), ("chao_camuflagem", 2, camuflagem, None)]
LISTA = [("andar", 1.2, "loop", andar), ("pouso", .8, "once", pouso), ("decolagem", .7, "hold", decolagem), *[(n, d, "once", no_chao(f, livre)) for n, d, f, livre in NO_CHAO],
         ("parada", 5, "loop", parada), ("pairar", 2 * BATIDA, "loop", pairar), ("voar", 2.2, "loop", voar), ("disparada", .8, "loop", disparada), ("descida", 3.2, "loop", descida),
         ("ataque_mordida", .9, "once", mordida), ("ataque_garra", 1, "once", garra), ("raio_solar", 5.5, "once", solar), ("ultra", 7, "once", ultra), ("bomba_floral", 2.75, "once", floral),
         ("supersonico", 1, "hold", arranque), ("escudo_natural", 2, "once", escudo), ("cancao", 2, "once", canto), ("camuflagem", 2, "once", camuflagem), ("morte", 3, "hold", morte)]


def graus(R, perto):
    """Euler ZYX, escolhendo a volta mais próxima do quadro anterior."""
    y = math.asin(max(-1, min(1, -R[2, 0]))); a = [math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), y, math.atan2(R[1, 0], R[0, 0]))]; b = [a[0] + 180, 180 - a[1], a[2] + 180]
    voltas = lambda c: [v + 360 * round((p - v) / 360) for v, p in zip(c, perto)]
    return min((voltas(a), voltas(b)), key=lambda c: sum((v - p) ** 2 for v, p in zip(c, perto)))


OSSOS_ASA = ("asa", "antebraco", "mao")


def quadros(pose, ultimo):
    """A pose em ângulos simples, com as asas convertidas."""
    out = {o: list(v) for o, v in pose.items()}
    for l, s in (("e", 1), ("d", -1)):
        for nome, R in zip(OSSOS_ASA, pose.asa[l]):
            a = graus(R, ultimo.get(nome + l, [0, 0, 0])); ultimo[nome + l] = a; out[f"{nome}_{l}"] = [a[0], a[1] * s, a[2] * s, 0, 0, 0]
    return out


def enxuga(ks, tol):
    """Tira os quadros que a reta entre os vizinhos já reproduz."""
    if len(ks) < 3: return ks
    a, b = ks[0], ks[-1]; pior, onde = 0, 0
    for i in range(1, len(ks) - 1):
        w = (ks[i][0] - a[0]) / (b[0] - a[0]); e = max(abs(ks[i][c] - a[c] - (b[c] - a[c]) * w) for c in (1, 2, 3))
        if e > pior: pior, onde = e, i
    return [a, b] if pior <= tol else enxuga(ks[:onde + 1], tol)[:-1] + enxuga(ks[onde:], tol)


def montar():
    out = {}
    for nome, dur, modo, f in LISTA:
        n = round(dur * 20); ossos = {}; ultimo = {}
        for i in range(n + 1):
            for o, v in quadros(f(i / 20), ultimo).items():
                ossos.setdefault(o, {"rotation": [], "position": []}); ossos[o]["rotation"].append([i / 20, *v[:3]]); ossos[o]["position"].append([i / 20, *v[3:]])
        limpo = {}
        for o, cs in ossos.items():
            for c, ks in cs.items():
                if all(abs(x) < .02 for k in ks for x in k[1:]): continue
                limpo.setdefault(o, {})[c] = [[round(x, 3) for x in k] for k in enxuga(ks, .25 if c == "rotation" else .08)]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


ANIMACOES = montar()
if __name__ == "__main__":
    print({k: (sum(len(c) for o in a["ossos"].values() for c in o.values()), round(max((max(abs(v) for v in q[1:]) for o in a["ossos"].values() for c in o.values() for q in c)))) for k, a in ANIMACOES.items()})
