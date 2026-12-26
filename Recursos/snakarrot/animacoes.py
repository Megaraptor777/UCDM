"""
As animações da Snakarrot. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5:
graus, x+ levanta o que aponta para a frente (e joga para trás o que aponta para cima), y+ vira para a esquerda dela, z+ tomba para a esquerda dela.
A frente é -z.

O corpo deitado quem serpenteia é o jogo (SerpentBody): daqui só saem o enrolar da morte e a ponta da cauda. A parte erguida é toda daqui.
Os seis botes (`strike_<perto|meio|longe>_<baixo|alto>`) têm o mesmo aviso de meio segundo, e cada um leva a boca a um ponto (ALVOS), achado por
cinemática inversa; o jogo mistura os quatro em volta de onde a presa está. `juba` não é uma animação no tempo: 0 é murcha, 1 é aberta, 1,2 passa do ponto.
Os tempos são os do SnakarrotEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ESCALA, GOMOS, JUBA, LARGURA, Modelo, euler, nervura, p as ponto, rot, uni
FECHADA = 17.0; ONDA = 5.3; AMPLITUDE = .95          # o quanto a boca fecha; a serpente: blocos por volta e de cada lado
LONGE = dict(perto=1.45, meio=2.75, longe=4.0); ALTO = dict(baixo=.75, alto=3.1); ALVOS = {f"strike_{a}_{b}": (d, h) for a, d in LONGE.items() for b, h in ALTO.items()}
IMAGEM = (24, -30, -67, -8, 50, 98, 62, 0, -36, -36, -14)          # para onde vai cada gomo na vista de cima da imagem
SOMADAS = ("hiss", "flinch", "calma", "juba", "treme")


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
def girar(R, w): """A mesma volta, só uma parte dela."""; a = math.acos(max(-1, min(1, (np.trace(R) - 1) / 2))); e = np.array([R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]]) / (2 * math.sin(a)); k = np.array([[0, -e[2], e[1]], [e[2], 0, -e[0]], [-e[1], e[0], 0]]); b = a * w; return np.eye(3) + math.sin(b) * k + (1 - math.cos(b)) * k @ k


ERGUIDA = ("coluna", "pescoco1", "pescoco2", "cabeca")
class Pose(dict):
    def __init__(self, b): super().__init__(); self.b = b
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def junta(self, q): [self.soma(o, *v) for o, v in q.items()]; return self
    def erguida(self, *a):
        """O quanto cada junta dobra para trás, do cotovelo à nuca."""
        for o, x in zip(ERGUIDA, a): self.soma(o, x)
        return self
    def cabeca(self, x=0, y=0, z=0):
        """Vira o pescoço e a cabeça juntos."""
        self.soma("coluna", 0, y * .15); self.soma("pescoco1", 0, y * .2, z * .15); self.soma("pescoco2", x * .3, y * .25, z * .25); return self.soma("cabeca", x * .7, y * .4, z * .6)
    def boca(self, a):
        """0 = aberta como na imagem; -FECHADA = fechada: o queixo para logo abaixo do lábio, inteiro à vista, com as presas por cima dele (por isso também desce um pouco)."""
        return self.soma("queixo", -a, py=-.5 * suave((-a - 4) / (FECHADA - 4)))
    def tufo(self, x=0, z=0):
        for o, l, v in (("tufo_f", (1, 0), 1), ("tufo_t", (1, 0), 1), ("tufo_d", (0, 1), 1), ("tufo_e", (0, 1), 1)): self.soma(o, x, 0, z); self.soma(o + "p", x * 1.5, 0, z * 1.5)
        return self
    def murcha(self, a):
        """As folhas do tufo caem para fora."""
        for o, x, z in (("tufo_f", -1, 0), ("tufo_t", 1, 0), ("tufo_d", 0, -1), ("tufo_e", 0, 1)): self.soma(o, x * a, 0, z * a); self.soma(o + "p", x * a * 1.1, 0, z * a * 1.1)
        return self
    def leque(self, w):
        """A juba: 0 murcha, colada ao pescoço; 1 aberta, como na imagem."""
        for (o, R, q) in self.b.MURCHA: a = 1 - w; self.soma(o, *(euler(girar(R, a)) if abs(a) > 1e-6 else (0, 0, 0)), *(q * max(0, a) ** 1.5))
        return self
    def serpente(self, voltas=0.0, amplitude=AMPLITUDE):
        """O corpo deitado como o jogo o põe: cada gomo na onda que a cabeça deixou no chão. Só para as folhas."""
        z0 = self.b.m.PIVO["corpo1"][2] * ESCALA; s = np.arange(0, 14, .02); x = amplitude * np.array([suave((v - .4) / 1.8) for v in s]) * np.sin(2 * math.pi * (voltas - s / ONDA)); i = int(z0 / .02); antes = 0.0
        for k, g in enumerate(GOMOS):
            j = i
            while j < len(s) - 1 and math.hypot(s[j] - s[i], x[j] - x[i]) < g[0] * ESCALA: j += 1
            a = math.degrees(math.atan2(x[j] - x[i], s[j] - s[i])); self.soma(f"corpo{k + 1}", 0, a - antes); antes = a; i = j
        return self
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ (P[o] - (P[pai] if pai else 0) + v[3:])
    def tamanho(self, o): return np.zeros(3) if o == "veneno" and not self.b.veneno else np.ones(3)
    def resolve(self): return self


BOCA = ponto(320, 309)
RECUO = np.array((13.0, 17.0, 4.0, -31.0))
class Bicho:
    def __init__(self, m):
        self.m = m; self.veneno = False; P = m.PIVO; self.passada = dict(slither=ONDA / ESCALA, chase=ONDA / ESCALA); self.MURCHA = []; dirs = [nervura(i) for i in range(len(JUBA))]; cubo = {c["nome"]: c for c in m.cubos}
        for i in range(len(JUBA)):          # murcha: as folhas caem para trás e para baixo, rente ao pescoço, com a face da frente para fora
            M = rot(*cubo[f"folha{i}_d"]["rot"]); u = i / (len(JUBA) - 1); d = uni((.27 - .04 * u, -.80 - .18 * u, .58 - .56 * u)); n = np.array((-1.0, 0, 0)); n = uni(n - d * (n @ d)); w = np.cross(d, n); t = math.radians(7); w, n = w * math.cos(t) + n * math.sin(t), n * math.cos(t) - w * math.sin(t); R = np.stack([w, d, n], 1) @ M.T
            for l, s in (("_d", 1), ("_e", -1)): S = np.diag((s, 1, 1)); self.MURCHA.append((f"juba{i}{l}", S @ R @ S, np.array((s * (4.4 + .25 * i), -.5, .6 - 1.1 * u))))
        self.FOLHA = {n: c["rot"] for n, c in cubo.items() if c["tipo"] == "juba"}; self.BOTE = {n: self.alcanca(d / ESCALA, h / ESCALA) for n, (d, h) in ALVOS.items()}
        self.LISTA = dict(idle=(self.idle, 6.0, "loop"), slither=(self.slither, 1.0, "loop"), chase=(self.chase, 1.0, "loop"), calma=(self.calma, .5, "loop"), juba=(self.juba, 1.2, "hold"), treme=(self.treme, .5, "loop"), hiss=(self.hiss, 1.3, "once"), flinch=(self.flinch, .5, "once"), death=(self.death, 1.7, "hold"))
        for n in ALVOS: self.LISTA[n] = (lambda t, n=n: self.strike(t, n), 1.3, "once")
    def pose(self, n, t): return self.LISTA[n][0](t)
    def mostra(self, n, t):
        """Para as folhas: com o corpo em S, a juba e a boca como o jogo as deixaria."""
        if n == "imagem":
            p = Pose(self); antes = 0
            for k, a in enumerate(IMAGEM): p.soma(f"corpo{k + 1}", 0, a - antes); antes = a
            return p.soma("corpo10", -6).soma("corpo11", -8)
        if n in ("calmo", "andando"): return self.pose("idle" if n == "calmo" else "slither", t).junta(self.calma(0)).leque(0).serpente(t if n == "andando" else .1)
        q = self.pose(n, t); p = Pose(self).junta(q); p.serpente(t if n in ("slither", "chase") else .1, AMPLITUDE * (1 - suave(t / .9)) if n == "death" else AMPLITUDE)
        if n in ("idle", "slither", "flinch", "treme", "calma", "hiss"): p.junta(self.idle(0)) if n in ("flinch", "treme", "calma", "hiss") else 0
        if n in ("idle", "slither"): p.junta(self.calma(0)).leque(0)
        if n == "hiss": p.junta({o: [v * (1 - suave(t / .25)) for v in x] for o, x in self.calma(0).items()}).leque(min(1.0, t / .3))
        return p

    def alcanca(self, longe, alto):
        """Quanto cada junta dobra para a boca chegar àquele ponto, a partir de um arco que já aponta para ele."""
        P = self.m.PIVO; js = [P[o][1:] for o in ERGUIDA]; vs = [js[1] - js[0], js[2] - js[1], js[3] - js[2], BOCA[1:] - js[3]]; alvo = np.array((alto, -longe)); mira = math.degrees(math.atan2(alto - 26, longe + 6)); perto_ = 1 - min(1, max(0, (longe - 14) / 26)); q0 = np.array((-52 + 50 * perto_ + (alto - 7) * .9, -46 + 4 * perto_ + (alto - 7) * .55, -14 - 34 * perto_, 0.0)); q0[3] = max(-48, min(8, mira * .75)) - q0[:3].sum(); q = q0.copy()
        def boca(q):
            v = js[0].copy(); a = 0.0
            for g, l in zip(q, vs): a += math.radians(g); c, s = math.cos(a), math.sin(a); v = v + (l[0] * c - l[1] * s, l[0] * s + l[1] * c)
            return v
        W = np.diag((1, 1, 1, .5))
        for _ in range(300):
            e = alvo - boca(q); J = np.stack([(boca(q + np.eye(4)[i] * .1) - boca(q)) / .1 for i in range(4)], 1); JW = W @ J.T @ np.linalg.inv(J @ W @ J.T + np.eye(2) * 1e-4); q = q + np.clip(JW @ e, -4, 4) + (np.eye(4) - JW @ J) @ (q0 - q) * .1
        self.ERRO = np.linalg.norm(alvo - boca(q)); return q

    def idle(self, t):
        """Respira, balança de leve como naja e olha para um lado e para o outro."""
        p = Pose(self); f = t / 6; r = onda(2 * f); olha = L(t, (.7, 0), (1.5, 1), (2.5, 1), (3.2, 0)) - .85 * L(t, (3.7, 0), (4.5, 1), (5.2, 1), (5.9, 0)); p.erguida(1.6 * r, -1.4 * onda(2 * f, .08), 1.5 * onda(2 * f, .16), -1.6 * onda(2 * f, .1)); p.soma("coluna", 0, 0, 1.8 * onda(f)); p.soma("pescoco1", 0, 0, -2.4 * onda(f, .06)); p.soma("cabeca", 0, 0, 1.2 * onda(f, .1)); p.cabeca(1.2 * onda(2 * f, .2), 24 * olha, -4 * olha); p.tufo(2.5 * onda(2 * f, .3), 2 * onda(f, .2)); p.soma("corpo10", -4 + 2 * onda(2 * f), 7 * onda(2 * f, .1)); p.soma("corpo11", -7 + 3 * onda(2 * f, .1), 11 * onda(2 * f, .25)); return p
    def slither(self, t):
        """Desliza: a parte erguida balança contra o corpo e a cabeça segue quase parada no ar."""
        p = Pose(self); f = t; a = onda(f, .05); p.erguida(-4 + 1.2 * onda(2 * f), -3 - 1.2 * onda(2 * f, .1), 1, 5); p.soma("coluna", 0, 4 * a, 6 * a); p.soma("pescoco1", 0, 2 * onda(f, .1), -5 * onda(f, .1)); p.soma("pescoco2", 0, -4 * onda(f, .15), -4 * onda(f, .15)); p.soma("cabeca", 0, -3 * onda(f, .12), 2.6 * onda(f, .12)); p.tufo(3 + 2 * onda(2 * f, .2), -3 * a); p.soma("corpo10", -4); p.soma("corpo11", -5, 8 * onda(f, .3)); return p
    def chase(self, t):
        """Caçando: o pescoço se inclina para a frente, a cabeça aponta para a presa e o balanço é curto."""
        p = Pose(self); f = t; a = onda(f, .05); p.erguida(-17 + 1.5 * onda(2 * f), -13 - 1.5 * onda(2 * f, .1), 6 + 1.2 * onda(2 * f, .2), 23); p.soma("coluna", 0, 3 * a, 5 * a); p.soma("pescoco1", 0, 2 * onda(f, .1), -4 * onda(f, .1)); p.soma("pescoco2", 0, -3 * onda(f, .15), -4 * onda(f, .15)); p.soma("cabeca", 0, -2 * onda(f, .12), 3 * onda(f, .12)); p.boca(-10 + 4 * onda(2 * f)); p.tufo(9 + 3 * onda(2 * f, .2), -3 * a); p.soma("corpo10", -3); p.soma("corpo11", -4, 8 * onda(f, .3)); return p
    def calma(self, t): """Sem presa: a boca fechada."""; return Pose(self).boca(-FECHADA)
    def juba(self, t): return Pose(self).leque(t)
    def treme(self, t):
        """A juba aberta vibra, cada folha a seu tempo."""
        p = Pose(self); f = 2 * t / .5
        for i in range(len(JUBA)):
            for l, s in (("_d", 1), ("_e", -1)): p.soma(f"juba{i}{l}", 2.2 * onda(f, .13 * i), s * 4.2 * onda(f, .13 * i + .1))
        return p
    def hiss(self, t):
        """Vê a presa: ergue-se, joga a cabeça para a frente e chia de boca escancarada, tremendo."""
        a = K(t, (0, 0), (.2, 1), (.34, .35), (1.3, 0)); b = K(t, (.16, 0), (.34, 1), (.95, .9), (1.3, 0)); v = math.sin(t * 46) * b; p = Pose(self); p.erguida(9 * a - 6 * b, 9 * a - 8 * b, -4 * a - 7 * b + .4 * v, -13 * a + 19 * b + .6 * v); p.boca(-6 * a + 11 * b + 1.2 * v); p.tufo(-6 * a + 5 * b + 1.5 * v); p.soma("corpo11", -14 * b, 13 * b * math.sin(t * 38)); return p
    def strike(self, t, n):
        """Meio segundo de aviso, encolhida para trás de boca aberta; o bote leva 0,15 s, a boca se fecha aos 0,65 e ela sacode a presa antes de voltar."""
        p = Pose(self); a = K(t, (0, 0), (.3, .93), (.48, 1), (.5, 1)); g = 0.0 if t < .5 else min(1.0, ((t - .5) / .15)) ** 1.7; v = suave((t - .84) / .46); q = RECUO * a * (1 - g) + self.BOTE[n] * g; q = q * (1 - v); puxa = morro(t, .66, 1.0); sac = math.sin((t - .66) * 30) * puxa; tr = math.sin(t * 62) * suave(t / .3) * (1 - g)
        p.erguida(*q); p.soma("cabeca", 3 * puxa + .5 * tr, 9 * sac, 7 * sac); p.soma("pescoco2", 0, 4 * sac); p.boca(K(t, (0, -10), (.3, 9), (.5, 13), (.6, 19), (.65, -FECHADA), (.86, -FECHADA), (1.3, -10))); p.tufo(-8 * a * (1 - g) + 20 * morro(t, .5, .95), 6 * sac); p.soma("corpo10", -4, 0); p.soma("corpo11", -8 * a, 10 * tr); return p
    def tranco(self, t):
        a = K(t, (0, 0), (.09, 1), (.25, .78), (.5, 0)); b = K(t, (0, 0), (.13, 1), (.29, .72), (.5, 0)); p = Pose(self); p.erguida(15 * a, 13 * b, 9 * b, -13 * b); p.soma("coluna", 0, 0, 5 * a); p.soma("cabeca", 0, -17 * b, 13 * b); p.boca(16 * a); p.tufo(-16 * b, 6 * b)
        for k in (2, 5, 8, 10): p.soma(f"corpo{k}", 0, (-1) ** (k // 2) * 7 * b)
        return p
    def flinch(self, t): """O tranco: a parte erguida é jogada para trás em chicote; o jogo o soma ao que ela estiver fazendo."""; return self.tranco(t)
    def death(self, t):
        """Retesa-se, perde a força, desaba para a frente e para o lado, e o corpo se enrola em volta dela mesma."""
        p = Pose(self); a = K(t, (0, 0), (.16, 1), (.42, 0)); c = min(1.0, max(0.0, (t - .26) / .5)) ** 1.8; i = baque(t, .76); d = suave((t - .5) / .55); e = suave((t - .35) / 1.3); u = max(0, i)
        p.erguida(9 * a - 44 * c + 5 * u, 8 * a - 25 * c + 3 * u, 6 * a - 2 * c, -12 * a + 99 * c - 5 * u); p.soma("coluna", 0, 30 * c); p.soma("pescoco1", 0, 0, 10 * d); p.soma("pescoco2", 0, 0, 22 * d); p.soma("cabeca", 0, 8 * d, 46 * d); p.soma("cotovelo", -44 * c, 0, 0); p.boca(8 * a - 14 * d); p.tufo(-6 * a); p.murcha(26 * d)
        for k in range(len(GOMOS)): p.soma(f"corpo{k + 1}", 0, -(16 + 2.6 * k) * e + 5 * a * (-1) ** k)
        g = suave((t - .46) / .5); A, _ = p.mundo("cabeca")          # a juba se abre no chão, cada folha deitada para o seu lado
        for i, fi in enumerate((78, 54, 31, 8, -14)):
            for l, s in (("_d", 1), ("_e", -1)):
                f = math.radians(fi); d = uni((s * math.cos(f), -.16 - .02 * i, math.sin(f))); n = np.array((0, -1.0, 0)); n = uni(n - d * (n @ d)); w = np.cross(d, n); R = A.T @ np.stack([w, d, n], 1) @ rot(*self.FOLHA[f"folha{i}{l}"]).T
                if g > 0: p.soma(f"juba{i}{l}", *euler(girar(R, g)))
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
