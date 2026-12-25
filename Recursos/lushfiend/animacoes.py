"""
As animações do Lushfiend. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do Blockbench 5:
ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente, leva para a frente o que pende e para trás o que está de pé (e
abaixa a cauda); y+ vira para a esquerda dele; z+ tomba para a esquerda dele. O lado esquerdo dele é -x.

É um golem de pedra em pé: pesado, com o tronco inclinado e os braços pendendo. Pernas e braços não são animados ângulo por ângulo: cada pé e
cada mão tem um alvo e as juntas são resolvidas até ele (cinemática inversa), então pé no chão não escorrega e a mão chega aonde deve. `walk` e
`run` são tocados pela distância percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e das habilidades são os do LushfiendEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ossos, rot, euler, FLOR, MAO, QC, CAUDA

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}; LADOS = ("_e", "_d")
AP, DUR_P, AG, DUR_G = 8.0, .62, 13.0, .42       # meia passada (unidades) e fração da volta com o pé no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G)
DORSO = [f"placa{k}" for k in range(1, 8)]; LATERAIS = [f"lado{k}" for k in range(1, 4)]


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def linha(t, *ks):
    """Valor em t passando pelos pares (tempo, valor), com partida e chegada macias em cada trecho."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def K(t, *ks):
    """Como `linha`, mas sem parar em cada ponto (Catmull-Rom)."""
    if t <= ks[0][0]: return float(ks[0][1])
    if t >= ks[-1][0]: return float(ks[-1][1])
    i = max(k for k in range(len(ks)) if ks[k][0] <= t); a, b = ks[i], ks[i + 1]; d = b[0] - a[0]; u = (t - a[0]) / d
    m = lambda k: 0 if k in (0, len(ks) - 1) else (ks[k + 1][1] - ks[k - 1][1]) / (ks[k + 1][0] - ks[k - 1][0])
    return float(a[1] * (2 * u ** 3 - 3 * u * u + 1) + m(i) * d * (u ** 3 - 2 * u * u + u) + b[1] * (3 * u * u - 2 * u ** 3) + m(i + 1) * d * (u ** 3 - u * u))
def onda(f, atraso=0.0): return math.sin(2 * math.pi * f - atraso)
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def treme(t, f=4.7, d=0.0): return math.sin(2 * math.pi * f * t + d) * .7 + math.sin(2 * math.pi * f * 1.63 * t + 1.3 + d) * .3
def impacto(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 7) * math.cos((t - t0) * 24) if t >= t0 else 0.0
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def eixo(v, g):
    """Giro de `g` graus em volta de `v`."""
    x, y, z = uni(v); a = math.radians(g); M = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + math.sin(a) * M + (1 - math.cos(a)) * M @ M
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def menor(a, b):
    """O menor giro que leva a direção `a` até `b`."""
    a, b = uni(a), uni(b); v = np.cross(a, b); s = np.linalg.norm(v); return np.eye(3) if s < 1e-6 else eixo(v, math.degrees(math.atan2(s, a @ b)))
def dobra(p, alvo, a, b, cot):
    """Duas peças em corrente (`a`, `b`, como estão paradas) de `p` até `alvo`, com a junta do meio para o lado `cot`: os dois giros."""
    la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - p; D = min(max(np.linalg.norm(d), abs(la - lb) + 4.0), (la + lb) * .994); u = uni(d); e = uni(cot - u * (cot @ u))
    x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-6, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n, n2 = np.cross(a, b), np.cross(a2, b2)
    return quadro(a2, n2) @ quadro(a, n).T, quadro(b2, n2) @ quadro(b, n).T
CALCANHAR, PONTA_PE = np.array([0, -4.8, 4.4]), np.array([0, -4.8, -12.6])       # do tornozelo às pontas da sola
ESP = np.diag([-1.0, 1, 1])
def lado(l, R): return R if l == "_e" else ESP @ R @ ESP
DEDO, DENTRO = MAO.R @ (0, -1, 0), MAO.R @ (1, 0, 0)       # para onde apontam os dedos e a palma da mão esquerda, parada


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `pes` e `maos`: desvio de cada pé e de cada pulso; `fixa`: o pulso num ponto do mundo, com o seu peso."""
    def __init__(self): super().__init__(); self.pes = {k: [0.0] * 4 for k in LADOS}; self.maos = {k: [0.0] * 4 for k in LADOS}; self.fixa = {k: [np.zeros(3), 0.0] for k in LADOS}; self.escala = {}; self.volta = 0.0; self.fundo = False
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def gira(self, osso, R): return self.soma(osso, *euler(R))
    def tronco(self, x=0, y=0, z=0):
        """Curva a coluna: `x` negativo debruça para a frente."""
        self.soma("tronco", x * .45, y * .4, z * .5); return self.soma("torax", x * .55, y * .6, z * .5)
    def pescoco(self, x=0, cabeca=0, y=0, z=0):
        for o, w in (("pescoco_1", .55), ("pescoco_2", .45)): self.soma(o, x * w, y * w * .7, z * w * .4)
        return self.soma("cabeca", cabeca, y * .35, z * .6)
    def boca(self, a): return self.soma("mandibula", -a)
    def cauda(self, f=0, x=0, lado=0.0, y=0, sobe=0.0):
        """`x` negativo ergue; `lado`: amplitude de uma onda que corre da raiz à ponta; `y` a curva inteira para um lado."""
        for i in range(7): self.soma(f"cauda{i + 1}", x * (1.4, 1.3, 1.1, .9, .8, .8, .7)[i] / 7 + sobe * onda(f * 2, .6 * i), y / 7 * (.7 + .1 * i) + lado * onda(f, .6 * i) * (.4 + .13 * i))
        return self
    def pe(self, l, dx=0, dy=0, dz=0, giro=0):
        for i, a in enumerate((dx, dy, dz, giro)): self.pes[l][i] += a
        return self
    def mao(self, l, fora=0, y=0, z=0, cot=0):
        """Desvio do pulso junto do peito: `fora` o afasta do corpo, `cot` gira o cotovelo em volta do braço (+ para fora)."""
        for i, a in enumerate((fora * (-1 if l == "_e" else 1), y, z, cot)): self.maos[l][i] += a
        return self
    def bracos(self, *a, **k):
        for l in LADOS: self.mao(l, *a, **k)
        return self
    def prende(self, l, fora, y, z, w):
        """Leva o pulso a um ponto do mundo (`fora`: distância do meio do corpo) com o peso `w`."""
        self.fixa[l] = [np.array([fora * (-1 if l == "_e" else 1), y, z], float), w]; return self
    def punho(self, l, x=0, y=0, z=0):
        """x+ ergue a mão; y+ vira a palma para trás; z+ dobra a mão para dentro."""
        return self.gira("mao" + l, lado(l, eixo(DENTRO, -x) @ eixo(DEDO, y) @ eixo(np.cross(DEDO, DENTRO), z)))
    def fecha(self, l, a, polegar=None):
        """Curva os dedos para a palma (graus por junta); negativo abre a mão."""
        A = eixo(np.cross(DEDO, DENTRO), a)
        for k in (1, 2, 3): self.gira(f"dedo{k}a" + l, lado(l, A @ eixo(DENTRO, (2 - k) * min(0, a) * .3))); self.gira(f"dedo{k}b" + l, lado(l, eixo(np.cross(DEDO, DENTRO), a * .9)))
        b = a if polegar is None else polegar; C = eixo(DEDO, -b * .5); self.gira("polegara" + l, lado(l, C)); self.gira("polegarb" + l, lado(l, eixo(np.cross(DEDO, DENTRO), -b * .35))); return self
    def dedos(self, a, polegar=None):
        for l in LADOS: self.fecha(l, a, polegar)
        return self
    def flor(self, tras=0, ondula=0.0, f=0.0):
        """Dobra as pétalas para trás (negativo: para a frente, em concha); `ondula`: um arrepio que corre em volta dela."""
        for k in range(8): self.gira(f"petala{k + 1}", eixo(FLOR.R @ rot(0, 0, -45 * k) @ (1, 0, 0), tras + ondula * onda(f, k * math.pi / 4)))
        return self
    def ericar(self, a, f=None):
        """Abre em leque as placas das costas; com `f`, em onda, da cauda à nuca."""
        for i, o in enumerate(DORSO): g = a if f is None else a * onda(f, -.7 * i); self.soma(o, -g * (.4 + .12 * i) + g * .2)
        for i, o in enumerate(LATERAIS):
            g = a if f is None else a * onda(f, -1.6 * i - 1)
            for l, s in (("_e", 1), ("_d", -1)): self.soma(o + l, -g * .3, 0, s * g * .9)
        return self
    def peito(self, a):
        """Abre as duas placas do peito (0 a 1) e empurra a gema para fora."""
        self.soma("peito_e", 0, 44 * a, 0, -1.2 * a, 0, -.4 * a); self.soma("peito_d", 0, -44 * a, 0, 1.2 * a, 0, -.4 * a); self.soma("gema", 0, 0, 0, 0, 0, -2.2 * a); s = 1 + .35 * a; self.escala["gema"] = (s, s, s); return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V_ = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3); return A @ rot(*v[:3]), V_ + A @ (PIVO[osso] - base + v[3:])
    def tamanho(self, osso): return np.array(self.escala.get(osso, (1, 1, 1)), float) * (self.tamanho(PAI[osso]) if PAI[osso] else 1)
    def deita_cauda(self):
        """Agachado, a cauda não afunda no chão: cada gomo que passaria dele se ergue só o bastante, e o seguinte desfaz metade."""
        sobra = 0.0
        for i in range(7):
            o = f"cauda{i + 1}"; self.soma(o, sobra); A, V_ = self.mundo(o); fim = QC[i].p(0, -CAUDA[i][3], CAUDA[i][0] / 2 + 1.2) - PIVO[o]; e = uni(A @ (1, 0, 0)); r = A @ fim; alt = lambda g: V_[1] + (eixo(e, -g) @ r)[1] - .3
            if alt(0) >= 0: sobra = 0.0; continue
            a, b = 0.0, 70.0
            for _ in range(14): m = (a + b) / 2; a, b = (m, b) if alt(m) < 0 else (a, m)
            self.soma(o, -b); sobra = b * .5
    def resolve(self):
        if not self.fundo: self.deita_cauda()
        G = rot(0, self.volta, 0)
        for l in LADOS:
            # a perna, do quadril ao tornozelo; erguido o calcanhar, os dedos ficam onde estavam; erguida a ponta, o calcanhar não entra no chão
            cx, jo, pe = "coxa" + l, "joelho" + l, "pe" + l; dx, dy, dz, giro = self.pes[l]; F = G @ rot(giro, 0, 0); B, V_ = self.mundo("bacia"); q = V_ + B @ (PIVO[cx] - PIVO["bacia"]); d = PIVO["artelhos" + l] - PIVO[pe]
            fica = d - rot(giro, 0, 0) @ d if giro < 0 else (0, max(0, (CALCANHAR - rot(giro, 0, 0) @ CALCANHAR)[1]), 0); alvo = G @ (PIVO[pe] + (dx, 0, dz) + fica) + (0, dy, 0); a, b = PIVO[jo] - PIVO[cx], PIVO[pe] - PIVO[jo]; r = a + b
            cot = menor(G @ r, alvo - q) @ G @ (a - r * (a @ r) / (r @ r)); R1, R2 = dobra(q, alvo, a, b, cot); self.gira(cx, B.T @ R1); self.gira(jo, R1.T @ R2); self.gira(pe, R2.T @ F)
            if giro < 0 and dy < 5: self.soma("artelhos" + l, -giro * (1 - dy / 5))
            # o braço, do ombro ao pulso
            br, an, ma = "braco" + l, "ante" + l, "mao" + l; T, V_ = self.mundo("torax"); q = V_ + T @ (PIVO[br] - PIVO["torax"]); dx, dy, dz, gc = self.maos[l]; alvo = V_ + T @ (PIVO[ma] + (dx, dy, dz) - PIVO["torax"]); P, w = self.fixa[l]; alvo = alvo + (P - alvo) * w
            a, b = PIVO[an] - PIVO[br], PIVO[ma] - PIVO[an]; r = a + b; e = a - r * (a @ r) / (r @ r); cot = menor(T @ r, alvo - q) @ T @ eixo(r, gc * (1 if l == "_e" else -1)) @ e; R1, R2 = dobra(q, alvo, a, b, cot); self.gira(br, T.T @ R1); self.gira(an, R1.T @ R2)
        return self


def base(t, f=None, r=1.0):
    """Respiração funda e lenta: o corpo de onde as outras poses partem."""
    f = t / 6 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f * 2, a)
    p.soma("corpo", 0, 0, .8 * r * onda(f), .5 * r * onda(f, .2), .5 * o(.5) - .3 * r, 0); p.tronco(1.3 * o(), r * 1.2 * onda(f, .6)); p.pescoco(2.6 * o(.9), -2.2 * o(1.3), 3 * r * onda(f, 1.1)); p.boca(1.4 + 1.4 * o(1.4)); p.ericar(1.8 * r, f * 2); p.flor(1.5 * o(1), 2.2 * r, f * 2)
    for l, d in zip(LADOS, (0, .8)): p.mao(l, .7 * o(.4 + d), .8 * o(.7 + d), .6 * o(1.2 + d)); p.fecha(l, 4 * o(1.6 + d) + 3 * r); p.punho(l, 3 * o(1.4 + d))
    return p.cauda(f, 0, 4.5 * r, 0, .5 * r)


# =================================================== parado e andando ===================================================
def idle(t):
    """Respira fundo; a certa altura ergue a mão esquerda, olha a palma, fecha o punho e volta, desconfiado, para o que fez barulho."""
    p = base(t); m = linha(t, (1.0, 0), (1.7, 1), (3.0, 1), (3.7, 0)); v = linha(t, (3.5, 0), (3.95, 1), (4.9, 1), (5.6, 0)); c = morro(t, 2.0, 3.0)
    p.mao("_e", -4 * m, 13 * m, -4 * m); p.punho("_e", 22 * m, -18 * m); p.fecha("_e", -16 * m + 50 * c); p.pescoco(-3 * m + 6 * v, -5 * m + 3 * v, 16 * m - 24 * v, 5 * m - 8 * v); p.tronco(0, 5 * m - 6 * v); p.boca(4 * morro(t, 3.9, 4.9)); p.ericar(5 * v); return p.cauda(0, 0, 0, 14 * v)


def ciclo(p, l, f, meia, chao, ergue, centro, bico):
    """Um pé na volta `f`: no chão vai para trás na velocidade do corpo, soltando o calcanhar; no ar volta para a frente em arco."""
    f %= 1
    if f < chao: u = f / chao; p.pe(l, 0, 0, centro - meia + 2 * meia * u, -bico * .5 * max(0, (u - .66) / .34) ** 1.4 + 9 * max(0, 1 - u * 6)); return
    u = (f - chao) / (1 - chao); v = 2 * meia / chao * (1 - chao); a, b = centro + meia, centro - meia; z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(l, 0, ergue * math.sin(math.pi * u ** .85), z, K(u, (0, -bico * .5), (.3, -bico), (.7, -bico * .2), (.88, 12), (1, 9)))
def walk(t):
    """Passos de pedra: o corpo inteiro tomba sobre a perna de apoio, o ombro contrário avança e a cabeça assenta depois de cada passo."""
    f = t / 1.7; p = base(t, f, .25)
    for l, k in (("_e", 0), ("_d", .5)): ciclo(p, l, f - k, AP, DUR_P, 6.0, -.5, 34)
    p.soma("corpo", 0, 0, 3.0 * onda(f, -1.2), 1.7 * onda(f, -1.2), -1.8 + 1.2 * onda(2 * f, .5), 0); p.soma("bacia", 0, 7 * onda(f, 1.75), 2 * onda(f, -1.2)); p.tronco(-3 + 1.8 * onda(2 * f, 1.4), -11 * onda(f, 1.75), -3.4 * onda(f, -1.2)); p.pescoco(1 + 3 * onda(2 * f, 2.3), 2 - 2.4 * onda(2 * f, 2.8), 7 * onda(f, 1.75))
    for l, s in (("_e", 1), ("_d", -1)): p.mao(l, 1, 1.4 * abs(onda(f / 2, .6)), 6.5 * s * onda(f, 1.55)); p.punho(l, 10 * s * onda(f, 2.4)); p.fecha(l, 6)
    return p.cauda(f, -2, 7, 0, 1.1)
def run(t):
    """Corre debruçado, com os braços abertos prontos para agarrar e a cauda erguida no contrapeso."""
    f = t / 1.0; p = Pose()
    for l, k in (("_e", 0), ("_d", .5)): ciclo(p, l, f - k, AG, DUR_G, 9.0, -1.5, 52)
    p.soma("corpo", -7, 0, 3.4 * onda(f, -1.2), 1.2 * onda(f, -1.2), -4.2 + 2.0 * onda(2 * f, 2.1), 0); p.soma("bacia", 0, 10 * onda(f, 1.75), 2.6 * onda(f, -1.2)); p.tronco(-13 + 2.6 * onda(2 * f, 1.7), -17 * onda(f, 1.75), -4 * onda(f, -1.2)); p.pescoco(15 - 3 * onda(2 * f, 2.0), 7 + 2.4 * onda(2 * f, 2.4), 9 * onda(f, 1.75)); p.boca(9 + 3 * onda(2 * f, 1.4))
    for l, s in (("_e", 1), ("_d", -1)): p.mao(l, 4, 6 + 3 * s * onda(f, 2.2), -2 + 12 * s * onda(f, 1.55)); p.punho(l, 14 + 12 * s * onda(f, 2.4)); p.fecha(l, -8 + 14 * onda(f, 1 + s))
    p.flor(16, 5, 2 * f); p.ericar(4, 2 * f); return p.cauda(f, -20, 6, 0, 1.8)
def fall(t):
    """No ar: braços abertos para o alto, pernas recolhidas, pétalas erguidas pelo vento."""
    p = Pose(); p.fundo = True; r = linha(t, (0, 0), (.4, 1)); p.tronco(-8 * r); p.soma("corpo", 4 * r); p.pescoco(6 * r, -8 * r); p.boca(12 * r); p.bracos(12 * r, 22 * r, -3 * r); p.dedos(-16 * r); p.flor(-14 * r, 4, t * 2); p.ericar(8 * r)
    for l, s in (("_e", 1), ("_d", 0)): p.pe(l, 0, 7 * r, (-5 + 7 * s) * r, (-18 + 26 * s) * r); p.punho(l, 22 * r)
    return p.cauda(t, -18 * r, 3)
def land(t):
    """Aterrissa: os pés tocam o chão em 0,1 s, as pernas engolem o tombo e uma das mãos se apoia no chão."""
    p = Pose(); q = K(t, (0, .1), (.10, .5), (.28, 1.1), (.55, .85), (.95, .15), (1.2, 0)); ar = linha(t, (0, 1), (.10, 0)); i = impacto(t, .10)
    p.soma("corpo", 0, 0, 0, 0, -13 * q + 4 * ar - .8 * i, 1.5 * q); p.tronco(-38 * q); p.pescoco(18 * q - 4 * i, 14 * q); p.boca(12 * q); p.bracos(10 * ar + 3 * q, 20 * ar, -2 * q); p.prende("_d", 19, 13.4, -21, linha(t, (.06, 0), (.24, 1), (.6, 1), (.95, 0))); p.punho("_d", 34 * q); p.fecha("_d", -18 * q); p.flor(-14 * ar + 20 * q); p.ericar(12 * q)
    for l, s in (("_e", -1), ("_d", 1)): m = linha(t, (0, 1), (.8, 1), (1.15, 0)); p.pe(l, 2 * s * m, 5 * ar + 2 * morro(t, .8, 1.15), -2 * s * m)
    return p.cauda(0, -12 * q - 10 * i)


# ======================================================== golpes ========================================================
def attack_bite(t):
    """Recolhe o pescoço, dá um passo e crava os dentes em 0,5 s; sacode a cabeça com a presa e solta."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.28, v[0]), (.49, v[1]), (.62, v[2]), (.84, v[3]), (1.1, 0)); s = linha(t, (.54, 0), (.62, 1), (.82, 1), (.96, 0)) * onda((t - .54) / .17)
    p.soma("corpo", 0, 0, 2 * s, 0, k(-1, -7, -7.5, -3), k(4, -8, -8, -4)); p.tronco(k(12, -37, -37, -13), 4 * s); p.pescoco(k(20, -6, -5, -2), k(-14, 26, 23, 8), 17 * s, 14 * s); p.boca(linha(t, (0, 0), (.28, 24), (.42, 38), (.50, -4), (.86, -3), (1.06, 0))); p.flor(k(22, -6, 0, 0))
    for l, d in (("_e", 1), ("_d", -1)): p.mao(l, k(4, 9, 8, 2), k(3, 4, 3, 0), k(6, 7, 6, 2)); p.punho(l, k(-10, 14, 10, 0) + 5 * d * s); p.fecha(l, k(20, -16, 26, 8))
    p.pe("_e", 0, 4.4 * morro(t, .28, .48) + 3 * morro(t, .86, 1.09), -9 * linha(t, (.28, 0), (.48, 1), (.86, 1), (1.09, 0)), -16 * morro(t, .28, .48)); p.pe("_d", 0, 0, 0, -20 * linha(t, (.36, 0), (.52, 1), (.8, 1), (1.04, 0))); return p.cauda(0, k(-10, -16, -14, -4), 0, -12 * s)
def attack_claw(t):
    """Um passo torcendo o tronco: a garra direita desce de fora para dentro em 0,5 s e a esquerda sobe cruzando logo atrás (0,75 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.30, v[0]), (.50, v[1]), (.75, v[2]), (.94, v[3]), (1.2, 0))
    p.soma("corpo", 0, k(-9, 9, -8, -3), 0, 0, k(-1.5, -6, -5, -2), k(3, -7, -8, -3)); p.tronco(k(8, -27, -20, -6), k(-34, 30, -30, -9), k(-5, 6, -7, -1)); p.pescoco(k(2, 9, 7, 2), k(-3, 8, 6, 2), k(24, -20, 20, 6)); p.boca(k(14, 26, 24, 6)); p.flor(k(10, -4, 6, 0)); p.ericar(k(6, 9, 9, 2))
    p.mao("_d", k(14, -17, -5, 0), k(31, -3, -3, 0), k(6, -14, 3, 0), k(30, 0, 0, 0)); p.punho("_d", k(38, -14, 0, 0), k(0, -30, 0, 0)); p.fecha("_d", k(-20, 4, 34, 8)); p.mao("_e", k(2, 13, -18, -4), k(-3, 0, 22, 5), k(8, 9, -11, -3), k(0, 20, 0, 0)); p.punho("_e", k(-10, -20, 32, 6), k(0, 0, -24, 0)); p.fecha("_e", k(16, -20, 2, 10))
    p.pe("_d", 0, 4.4 * morro(t, .28, .49) + 3 * morro(t, .95, 1.18), -9 * linha(t, (.28, 0), (.49, 1), (.95, 1), (1.18, 0)), -14 * morro(t, .28, .49)); p.pe("_e", 0, 0, 0, -20 * linha(t, (.36, 0), (.56, 1), (.86, 1), (1.1, 0))); return p.cauda(0, k(-6, -8, -7, -2), 0, k(26, -26, 24, 6))
def attack_stomp(t):
    """Ergue o joelho direito até o peito com o corpo recuado sobre o outro pé e o crava no chão em 0,7 s."""
    p = Pose(); u = K(t, (.05, 0), (.42, 1), (.56, 1.06), (.70, 0)) if .05 < t < .70 else 0; f = linha(t, (.12, 0), (.50, 1), (.98, 1), (1.32, 0)); q = K(t, (.62, 0), (.72, 1), (.88, .9), (1.12, .3), (1.4, 0)) if t > .62 else 0; i = impacto(t, .70, 1.1); v = morro(t, .98, 1.32)
    p.soma("corpo", 5 * u, 0, 8 * u, -4.4 * u, .8 * u - 8 * q - i, 2 * u - 3 * q); p.tronco(13 * u - 25 * q, 0, -6 * u); p.pescoco(-2 * u + 8 * q - 6 * i, -10 * u + 10 * q + 4 * i, 0, -5 * u); p.boca(10 * u + 28 * linha(t, (.60, 0), (.72, 1), (.95, 1), (1.25, 0))); p.pe("_d", -1.5 * f, 17 * u + 2.6 * v, -9 * f, 22 * u); p.flor(-10 * u + 14 * q); p.ericar(10 * q + 4 * i)
    p.mao("_e", 14 * u + 6 * q, 16 * u - 2 * q, -4 * u); p.mao("_d", 10 * u + 7 * q, 8 * u, 7 * u); p.dedos(-20 * u + 34 * q); [p.punho(l, 18 * u - 8 * q) for l in LADOS]; return p.cauda(0, -14 * u - 4 * q - 10 * i, 0, -12 * u)
def attack_tail(t):
    """De costas para a presa: recolhe a cauda para um lado e gira o corpo inteiro, varrendo tudo atrás dele; o meio da volta é em 0,75 s."""
    p = Pose(); q = linha(t, (.05, 0), (.36, 1), (.98, 1), (1.35, 0)); y = -K(t, (0, 0), (.44, 32), (.58, 27), (.75, -8), (.90, -36), (1.02, -39), (1.4, 0)); r = -K(t, (0, 0), (.44, 46), (.60, 66), (.75, 28), (.90, -46), (1.04, -66), (1.22, -20), (1.4, 0))
    p.volta = .5 * y; p.soma("corpo", 0, y, .12 * y, 0, -6 * q, 0); p.soma("bacia", 0, .25 * y); p.tronco(-20 * q, -.8 * y); p.pescoco(6 * q, 7 * q, -.6 * y); p.boca(20 * morro(t, .4, 1.15)); p.cauda(0, -8 * q, 0, 1.25 * r); p.flor(10 * q); p.ericar(12 * morro(t, .5, 1.1))
    for l, s in (("_e", -1), ("_d", 1)): p.mao(l, 9 * q + .12 * s * y, 7 * q, -2 * q - .16 * s * y); p.punho(l, 14 * q); p.fecha(l, -14 * q); p.pe(l, 1.8 * s * q, 4 * morro(t, .06 + .08 * (s > 0), .32 + .08 * (s > 0)) + 3.4 * morro(t, .58 + .1 * (s < 0), .80 + .1 * (s < 0)) + 2.6 * morro(t, 1.06 + .08 * (s > 0), 1.3 + .08 * (s > 0)), 0)
    return p


# ====================================================== habilidades =====================================================
def finca(p, t, a, b, c, d, abre=2.4, frente=0.0):
    """Abre a base das pernas de `a` a `b` e volta de `c` a `d`, um passo de cada vez."""
    m = linha(t, (a, 0), (b, 1), (c, 1), (d, 0)); h = morro(t, a, b) + morro(t, c, d); g = .06; p.pe("_e", -abre * m, 2.6 * h, -frente * m); m = linha(t, (a + g, 0), (b + g, 1), (c + g, 1), (d + g, 0)); p.pe("_d", abre * m, 2.6 * (morro(t, a + g, b + g) + morro(t, c + g, d + g)), frente * m); return m
def skill_hands(t):
    """Mãos Exuberantes: enterra os dedos no ar, como quem segura algo pesado, e em 0,75 s arranca as duas mãos do chão para cima."""
    p = Pose(); a = K(t, (0, 0), (.42, 1), (.60, 1.04), (.76, 0)) if t < .76 else 0; v = K(t, (.60, 0), (.76, 1), (1.05, 1.03), (1.45, .92), (2.0, 0)) if t > .6 else 0; tr = treme(t, 6) * (morro(t, .3, .72) + .7 * morro(t, .76, 1.6)); i = impacto(t, .76, .8)
    p.soma("corpo", 0, 0, .3 * tr, 0, -11 * a - 1.5 * v - i, 1.5 * a); p.tronco(-40 * a + 9 * v + .5 * tr); p.pescoco(14 * a + 4 * v, 12 * a + 5 * v); p.boca(4 * a + 27 * v + tr); p.flor(-12 * a + 10 * v, 3 * v, t); p.ericar(-5 * a + 14 * v); finca(p, t, .08, .34, 1.5, 1.85, 3)
    for l, s in (("_e", 0), ("_d", 1)): p.mao(l, 3 * a + 10 * v, -2 * a + 29 * v, -5 * a - 13 * v, 24 * v); p.punho(l, 20 * a + 42 * v, 0, 0); p.fecha(l, -20 * a + 30 * v + 2 * tr)
    return p.cauda(t, -10 * a - 8 * v, 2 * v)
def skill_clap(t):
    """A Palma: abre os braços de par em par enquanto as duas mãos gigantes se erguem e em 1,7 s bate as suas, e as do chão batem junto."""
    p = Pose(); a = K(t, (0, 0), (.6, .92), (1.1, 1), (1.45, 1.08), (1.68, 0)) if t < 1.68 else 0; c = K(t, (1.45, 0), (1.70, 1), (1.95, 1), (2.6, 0)) if t > 1.45 else 0; i = impacto(t, 1.70); tr = treme(t, 6) * linha(t, (.7, 0), (1.0, 1), (1.4, 1), (1.6, 0))
    p.soma("corpo", 0, 0, .3 * tr, 0, -2 * a - 7 * c - .6 * i, 3 * a - 3 * c); p.tronco(13 * a - 20 * c + .5 * tr); p.pescoco(2 * a + 7 * c - 4 * i, -8 * a + 7 * c); p.boca(8 * a + 28 * c); p.flor(12 * a - 8 * c, 3 * a, t); p.ericar(12 * a + 6 * c + 4 * i); finca(p, t, .1, .4, 2.05, 2.4, 3.2, 1.5)
    for l in LADOS: p.mao(l, 16 * a - 18.2 * c, 21 * a + 9 * c, 2 * a - 15 * c, 30 * a); p.punho(l, 30 * a + 40 * c, 26 * a, -8 * a); p.fecha(l, -18 * a - 8 * c)
    return p.cauda(t, -12 * a - 6 * c - 6 * i, 2 * a)
def skill_vines(t):
    """Cipó Selvagem: os braços se cruzam e chicoteiam para fora em 0,5 s, e de novo ao contrário em 0,95 s, chamando os cipós."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.30, v[0]), (.50, v[1]), (.74, v[2]), (.95, v[3]), (1.2, v[4]), (1.7, 0)); p.soma("corpo", 0, k(0, 5, 0, -5, -2), 0, 0, k(-4, -3, -5, -4, -1), k(2, -3, 1, -4, -1)); p.tronco(k(-22, 7, -20, 8, 3), k(16, -20, -16, 20, 5)); p.pescoco(k(6, 5, 6, 5, 1), k(6, 2, 6, 2, 0), k(-8, 10, 8, -10, -3)); p.boca(k(0, 26, 6, 28, 7)); p.flor(k(-8, 14, -6, 14, 4)); p.ericar(k(-3, 14, 0, 14, 4)); finca(p, t, .06, .30, 1.25, 1.55, 2.6)
    for l, s in (("_e", 1), ("_d", -1)): p.mao(l, k(-15, 17, -13, 17, 4), k(12 + 5 * s, 15 - 9 * s, 12 - 5 * s, 15 + 9 * s, 3), k(-9, 2, -9, 2, 0), k(0, 26, 0, 26, 0)); p.punho(l, k(-12, 34, -12, 34, 6), 0, k(24, -22, 24, -22, 0)); p.fecha(l, k(34, -20, 34, -20, 0))
    return p.cauda(0, k(-3, -12, -3, -12, -3), 0, k(-16, 20, 16, -20, -4))
def skill_call(t):
    """Chamado da Natureza: recolhe-se com as mãos no peito e em 1 s se abre inteiro, urrando para o alto com a flor escancarada."""
    p = Pose(); a = K(t, (0, 0), (.5, 1), (.78, 1.05), (.98, 0)) if t < .98 else 0; v = K(t, (.8, 0), (1.0, 1), (1.6, 1), (2.2, 0)) if t > .8 else 0; tr = treme(t, 6.5) * linha(t, (.95, 0), (1.1, 1), (1.6, 1), (1.8, 0))
    p.soma("corpo", 0, 0, .3 * tr, 0, -7 * a - .5 * v, 1 * a + 2 * v); p.tronco(-26 * a + 19 * v + .4 * tr); p.pescoco(-6 * a + 24 * v + .6 * tr, 2 * a + 19 * v, 0, 1.5 * tr); p.boca(-1 * a + 40 * v + tr); p.flor(26 * a - 10 * v, 5 * v, t * 2.5); p.ericar(-6 * a + 16 * v + tr); finca(p, t, .1, .4, 1.7, 2.05, 2.4)
    for l, d in (("_e", 0), ("_d", 1)): p.mao(l, -11 * a + 15 * v, 12 * a + 25 * v, -3 * a + 3 * v, 26 * v); p.punho(l, 12 * a + 40 * v, 20 * v); p.fecha(l, 34 * a - 20 * v + 4 * treme(t, 3, d) * v)
    return p.cauda(t / 1.2, 4 * a - 18 * v, 3 * v)
def skill_rock(t):
    """Lançamento de Rocha: crava as duas mãos no chão (0,4 s), arranca o pedaço do terreno até acima da cabeça (1,1 s) e o arremessa em 1,7 s."""
    p = Pose(); c = K(t, (0, 0), (.36, .95), (.58, 1.05), (.78, .85), (1.05, .1), (1.2, 0)) if t < 1.2 else 0; h = linha(t, (.72, 0), (1.10, 1), (1.45, 1), (1.72, 0)); a = K(t, (1.12, 0), (1.45, 1), (1.56, 1.05), (1.70, 0)) if 1.12 < t < 1.7 else 0; v = K(t, (1.55, 0), (1.72, 1), (1.95, .85), (2.6, 0)) if t > 1.55 else 0; tr = treme(t, 6.5) * linha(t, (.42, 0), (.55, 1), (1.0, 1), (1.25, .5), (1.4, 0))
    p.soma("corpo", 0, 0, .3 * tr, 0, -17 * c - 1.5 * h - 2 * a - 6 * v, 1 * c + 2 * h + 3 * a - 5 * v); p.tronco(-52 * c + 7 * h + 10 * a - 34 * v + .5 * tr); p.pescoco(18 * c + 2 * h - 3 * a + 13 * v, 10 * c + 3 * h + 13 * v); p.boca(10 * c + 14 * h + 32 * v); p.flor(18 * c + 6 * h, 2 * h, t); p.ericar(6 * c + 10 * h + 4 * v)
    for l in LADOS: p.mao(l, 2 * h + 5 * v, 41 * h + 5 * v, 5 * h + 7 * a - 21 * v, 10 * h); p.prende(l, 11.5, 8.5, -22, linha(t, (.10, 0), (.36, 1), (.60, 1), (.95, 0))); p.punho(l, 24 * c + 66 * h + 24 * a - 16 * v); p.fecha(l, -8 * c - 12 * h + 14 * v)
    finca(p, t, .06, .30, 2.15, 2.45, 4.0); return p.cauda(0, -24 * c - 6 * h + 5 * a - 14 * v)
def carga(t):
    """Segura a rocha no alto enquanto mira (mesma pose do meio de skill_rock)."""
    return skill_rock(1.3)
def swing(t):
    """Pendurado no cipó pela mão direita: o corpo balança como um pêndulo, as pernas para trás e depois para a frente, prontas para o pisão."""
    p = Pose(); p.fundo = True; u = t / 1.5; w = K(u, (0, -.6), (.3, -1), (.7, .8), (1, 1)); e = linha(t, (0, 0), (.15, 1)); p.soma("corpo", 16 * w * e, 0, -4 * e); p.tronco(-6 * w * e, -12 * e); p.pescoco(-8 * w, -6 * w, 8 * e); p.boca(14); p.mao("_d", -13 * e, 44 * e, 0, 20 * e); p.punho("_d", 84 * e); p.fecha("_d", 46 * e); p.mao("_e", 14 * e, 9 * e, 6 * w * e); p.punho("_e", 18 * e); p.fecha("_e", -16 * e); p.flor(-12 * w, 4, t * 2); p.ericar(8 * w)
    for l, s in (("_e", 0), ("_d", 1)): p.pe(l, 0, (8 + 5 * max(0, w) + 3 * s) * e, (-9 * w + 4 * s) * e, (-22 + 34 * max(0, w)) * e)
    return p.cauda(t, 14 * w * e, 3)
def swing_slam(t):
    """Solta o cipó e cai com os dois pés e o punho direito: a onda de choque sai em 0,1 s."""
    p = Pose(); ar = linha(t, (0, 1), (.1, 0)); q = K(t, (0, .2), (.10, .9), (.24, 1.08), (.65, .95), (1.0, .3), (1.3, 0)); i = impacto(t, .10, 1.2)
    p.soma("corpo", 0, 0, 0, 0, -16 * q + 6 * ar - i, 0); p.tronco(-48 * q, 7 * q); p.pescoco(20 * q - 5 * i, 14 * q + 4 * i); p.boca(30 * q); p.mao("_d", -4 * ar, 30 * ar, -4 * ar); p.prende("_d", 13, 12, -22, linha(t, (0, .2), (.10, 1), (.72, 1), (1.05, 0))); p.fecha("_d", 48 * q); p.punho("_d", 8 * q); p.mao("_e", 18 * q, 15 * q, 9 * q); p.punho("_e", 30 * q); p.fecha("_e", -20 * q); p.flor(-14 * ar + 24 * q); p.ericar(18 * q + 5 * i)
    for l, s in (("_e", -1), ("_d", 1)): m = linha(t, (0, 1), (.85, 1), (1.2, 0)); p.pe(l, 4.4 * s * m, 6 * ar + 2.4 * morro(t, .85 + .06 * (s > 0), 1.2 + .06 * (s > 0)), 2.5 * s * m)
    return p.cauda(0, -26 * q - 12 * i)


def burrow_dive(t):
    """Toca Perigosa: agacha, salta de cabeça com as duas garras juntas e some no chão, a cauda por último (1 s)."""
    p = Pose(); p.fundo = True; a = K(t, (0, 0), (.26, 1), (.42, .1), (.5, 0)) if t < .5 else 0; j = K(t, (.28, 0), (.50, 1), (.68, .8), (.8, .3), (1, 0)) if t > .28 else 0; m = linha(t, (.34, 0), (.86, 1)); d = suave((t - .50) / .5)
    p.soma("corpo", -84 * m, 0, 0, 0, -13 * a + 15 * j - 52 * d, 3 * a - 9 * j + 6 * d); p.tronco(-20 * a + 6 * j); p.pescoco(10 * a - 12 * m, 6 * a - 8 * m); p.boca(6 * j)
    for l, s in (("_e", 0), ("_d", 1)): p.mao(l, 4 * a - 10 * m, 34 * m - 2 * a, 6 * a - 10 * m); p.punho(l, 44 * m); p.fecha(l, 10 * m); p.pe(l, 0, (13 + 4 * s) * j + 26 * morro(t, .36, .98) - 27 * d, 33 * m, -56 * m)
    p.flor(40 * m); p.ericar(-3 * m); return p.cauda(0, -10 * a + 20 * m + 76 * suave((t - .66) / .34))
def burrow_swim(t):
    """Nada deitado sob a terra: só as placas das costas passam do chão, ondulando de um lado para o outro como a barbatana de um tubarão."""
    f = t / .8; p = Pose(); p.fundo = True; p.soma("corpo", -84, 4 * onda(f), 6 * onda(f, .4), 0, -45.5 + .8 * onda(2 * f), 6); p.tronco(4, 6 * onda(f, .5), 5 * onda(f, .5)); p.pescoco(-12, -8, 10 * onda(f, 1)); p.flor(46)
    for l, s in (("_e", 0), ("_d", .5)): p.mao(l, 4 + 8 * onda(f + s), 18 + 16 * onda(f + s, 1.2), -6); p.punho(l, 30); p.pe(l, 0, -27 + 5 * onda(f + s), 33, -56)
    p.ericar(5, f); return p.cauda(f, 96, 13)
def burrow_uppercut(t):
    """Irrompe do chão com o punho direito à frente (0,4 s), sai inteiro do buraco e aterrissa com o corpo no peso do golpe."""
    p = Pose(); p.fundo = True; d = 1 - suave((t - .05) / .37); s = K(t, (.10, 0), (.40, 1), (.58, 1.05), (.80, .5), (1.05, 0)) if t > .1 else 0; ar = K(t, (.26, 0), (.48, 1), (.66, .55), (.80, 0)) if .26 < t < .8 else 0; q = K(t, (.72, 0), (.84, 1), (1.05, .7), (1.5, 0)) if t > .72 else 0; i = impacto(t, .80)
    p.soma("corpo", 10 * s, -30 * d + 16 * s, 0, 0, -92 * d + 13 * ar - 11 * q - i, 4 * d); p.tronco(-14 * d + 13 * s - 26 * q, -30 * d + 26 * s); p.pescoco(14 * s + 8 * q, 14 * s + 8 * q, 10 * d); p.boca(34 * s + 6 * q); p.mao("_d", -8 * d - 8 * s, -4 * d + 47 * s, -7 * d - 9 * s, 16 * s); p.punho("_d", 70 * s); p.fecha("_d", 48 * max(d, s)); p.mao("_e", 13 * s + 7 * q, -4 * s, 13 * s); p.punho("_e", -8 * s + 10 * q); p.fecha("_e", 24 * s - 12 * q); p.flor(34 * d - 8 * s + 14 * q); p.ericar(12 * s + 8 * q)
    for l, x in (("_e", -1), ("_d", 1)): p.pe(l, 2.6 * x * linha(t, (.4, 0), (.8, 1), (1.1, 1), (1.45, 0)), -92 * d + 11 * ar + 2.4 * morro(t, 1.12, 1.45), 4 * d + 2 * x * ar, -30 * ar)
    return p.cauda(0, 14 * d - 14 * s - 12 * q)


def skill_silence(t):
    """Silêncio!: a boca se fecha, as costas se encolhem e a garra direita vem devagar até os lábios; os olhos correm a caverna."""
    p = Pose(); m = linha(t, (.08, 0), (.55, 1), (1.35, 1), (1.75, 0)); s = m * onda((t - .7) / .9) * linha(t, (.7, 0), (.85, 1)); p.soma("corpo", 0, 0, 0, 0, -5.5 * m, 2 * m); p.tronco(-12 * m, 5 * s); p.pescoco(3 * m, -4 * m, 20 * s, 5 * m); p.boca(-3.4 * m); p.flor(30 * m, 1.5 * m, t); p.ericar(-7 * m)
    p.prende("_d", 6.5, 57, -40, m * .98); p.punho("_d", 62 * m, 30 * m); [p.gira(f"dedo{k}{n}_d", lado("_d", eixo(np.cross(DEDO, DENTRO), (46 if k > 1 else -6) * m))) for k in (1, 2, 3) for n in "ab"]; p.mao("_e", 7 * m, 6 * m, -3 * m); p.punho("_e", 34 * m); p.fecha("_e", -18 * m); return p.cauda(t / 1.8, 3 * m, 3 * m)
def skill_spores(t):
    """Esporos da Juba: a flor se fecha em concha enquanto ele inspira (0,8 s) e se abre de estalo em 1 s, soprando as duas nuvens até 1,8 s."""
    p = Pose(); a = K(t, (0, 0), (.6, 1), (.86, 1.06), (1.0, 0)) if t < 1 else 0; v = linha(t, (.86, 0), (1.02, 1), (1.8, 1), (2.4, 0)); tr = treme(t, 6) * linha(t, (1.0, 0), (1.1, 1), (1.7, 1), (1.9, 0)); y = v * onda((t - 1.0) / 1.6) * 24
    p.soma("corpo", 0, 0, 0, 0, -2 * a - 6 * v, 3 * a - 3 * v); p.tronco(15 * a - 21 * v + .4 * tr, .4 * y); p.pescoco(19 * a - 5 * v + .5 * tr, -9 * a + 9 * v, y, tr); p.boca(-2 * a + 33 * v + tr); p.flor(-52 * a + 12 * v, 6 * v, t * 4); p.ericar(13 * a + 5 * v + tr); finca(p, t, .1, .4, 1.9, 2.25, 3)
    for l in LADOS: p.mao(l, 2 * a + 11 * v, 4 * a + 6 * v, 9 * a + 9 * v); p.punho(l, -12 * a + 10 * v); p.fecha(l, 28 * a - 14 * v)
    return p.cauda(t, -10 * a - 8 * v, 2.5 * v)


def skill_emerald(t):
    """Coração de Esmeralda: o peito se abre, as placas se eriçam uma a uma da cauda à nuca (2 s) e o raio sai da boca até 5 s, varrendo o chão."""
    p = Pose(); c = linha(t, (.1, 0), (.7, 1), (1.75, 1), (2.0, 0)); g = suave(t / 1.8); v = linha(t, (1.82, 0), (2.02, 1), (4.95, 1), (5.5, 0)); tr = treme(t, 6.5) * (.8 * g * c + v * linha(t, (4.9, 1), (5.1, 0))); a = K(t, (1.5, 0), (1.82, 1), (2.0, 0)) if 1.5 < t < 2 else 0; o = linha(t, (.25, 0), (.8, 1), (5.0, 1), (5.7, 0))
    p.soma("corpo", 0, 0, .3 * tr, 0, -5 * c - 2 * a - 8 * v + .15 * tr, 2 * c + 4 * a + 1.5 * v); p.tronco(6 * c + 13 * a - 21 * v + .5 * tr); p.pescoco(6 * c + 8 * a - 6 * v + .4 * tr, -11 * c - 6 * a + 16 * v + .4 * tr, 0, .8 * tr); p.boca(3 * c - 2 * a + 38 * v + tr); p.peito(o); p.flor(-8 * c + 14 * v, 5 * v, t * 3); finca(p, t, .1, .42, 5.2, 5.6, 4.2, 1.5)
    for i, n in enumerate(DORSO): w = suave((t - .25 - .2 * (6 - i)) / .25) * linha(t, (5.0, 1), (5.6, 0)); p.soma(n, -(15 * (.4 + .12 * i) - 3) * w + .8 * tr * w)
    for i, n in enumerate(LATERAIS):
        w = suave((t - .5 - .35 * (2 - i)) / .3) * linha(t, (5.0, 1), (5.6, 0))
        for l, s in (("_e", 1), ("_d", -1)): p.soma(n + l, -5 * w, 0, s * 15 * w)
    for l in LADOS: p.mao(l, 9 * c + 12 * v, 6 * c + 2 * a + 5 * v, 9 * c + 9 * v, 14 * c); p.punho(l, -8 * c + 8 * v); p.fecha(l, 36 * c + 26 * v + tr)
    return p.cauda(t / 1.5, -12 * c - 16 * v + .6 * tr, 2.5 * v)
def stunned(t):
    """A gema foi atingida: um tranco, cai de joelhos com a mão no peito, arfando, e se ergue de novo (3,5 s)."""
    p = Pose(); s = K(t, (0, 0), (.14, 1), (.34, .6), (.55, 0)) if t < .55 else 0; q = linha(t, (.25, 0), (.62, 1), (2.85, 1), (3.4, 0)); i = impacto(t, .60); o = q * onda(t / .9); tr = treme(t, 5) * linha(t, (.1, 0), (.2, 1), (.7, 1), (1.4, .3), (2.6, .3), (2.9, 0))
    p.soma("corpo", 6 * s, 6 * s, 3 * q, 0, -15 * q - i + .5 * o, 4 * s + 2 * q); p.tronco(18 * s - 34 * q + 2.6 * o + .4 * tr, -10 * s + 4 * q); p.pescoco(18 * s - 20 * q + 3 * o, 14 * s - 12 * q + 2 * o, 12 * s, 9 * q + tr); p.boca(34 * s + 14 * q + 5 * o); p.flor(-20 * s + 36 * q, 2 * q, t); p.ericar(-10 * q); p.peito(linha(t, (0, 1), (.7, .5), (2.7, .4), (3.3, 0)))
    p.mao("_e", 10 * s, 9 * s, 0); p.prende("_e", 3.5, 39, -23, linha(t, (.2, 0), (.6, .95), (2.8, .95), (3.3, 0))); p.punho("_e", 30 * q); p.fecha("_e", 16 * q); p.mao("_d", 14 * s, 14 * s, 0); p.prende("_d", 20, 10.5, -20, linha(t, (.3, 0), (.62, 1), (2.8, 1), (3.25, 0))); p.punho("_d", 36 * q); p.fecha("_d", -14 * q)
    for l, x in (("_e", -1), ("_d", 1)): p.pe(l, 3 * x * q, 2.4 * morro(t, .22, .55) + 2.4 * morro(t, 2.95, 3.35), (6 if x < 0 else -6) * q)
    return p.cauda(t, -10 * s - 22 * q, 2 * q)


def skill_plates(t):
    """Chuva de Placas: apoia as duas mãos no chão, arqueia as costas com as placas apontadas para a frente e em 1 s as dispara com um coice."""
    p = Pose(); a = K(t, (0, 0), (.55, 1), (.82, 1.08), (.98, .9)) if t < .98 else linha(t, (.98, .9), (1.5, .8), (2.2, 0)); v = K(t, (.96, 0), (1.02, 1), (1.2, .5), (1.6, 0)) if t > .96 else 0; tr = treme(t, 7) * linha(t, (.4, 0), (.8, 1), (.98, 1), (1.05, 0)); i = impacto(t, 1.0, 1.3)
    p.soma("corpo", 0, 0, .4 * tr, 0, -19 * a - 2.5 * v - .8 * i, 6 * a + 4 * v); p.tronco(-62 * a - 6 * v + .6 * tr); p.pescoco(10 * a - 8 * v, 26 * a - 6 * v); p.boca(3 * a + 30 * v); p.flor(30 * a - 24 * v, 2 * a, t); p.ericar(16 * a + 6 * v + tr + 3 * i); w = linha(t, (.12, 0), (.45, 1), (1.6, 1), (2.05, 0))
    for l in LADOS: p.mao(l, 3 * a, 0, -4 * a); p.prende(l, 15, 15.5, -27, w); p.punho(l, 58 * a); p.fecha(l, -18 * a)
    finca(p, t, .08, .4, 1.7, 2.1, 4.4); return p.cauda(0, -34 * a - 16 * v)
def skill_carpet(t):
    """Tapete Vivo: ergue os dois punhos juntos acima da cabeça e os desaba no chão em 0,9 s; a onda parte dali."""
    p = Pose(); a = K(t, (0, 0), (.42, .9), (.66, 1.04), (.86, 0)) if t < .86 else 0; q = K(t, (.70, 0), (.90, 1), (1.05, 1.04), (1.35, .9), (2.0, 0)) if t > .7 else 0; i = impacto(t, .90, 1.3)
    p.soma("corpo", 0, 0, 0, 0, 1.5 * a - 17 * q - i, 3 * a - 2 * q); p.tronco(16 * a - 52 * q); p.pescoco(4 * a + 19 * q - 5 * i, -8 * a + 11 * q + 4 * i); p.boca(16 * a + 24 * q); p.flor(-10 * a + 22 * q); p.ericar(5 * a + 13 * q + 5 * i)
    for l in LADOS: p.mao(l, -14 * a, 43 * a, 5 * a, 8 * a); p.punho(l, 62 * a + 6 * q); p.fecha(l, 48 * max(a, q)); p.prende(l, 7.5, 10.4, -25, linha(t, (.72, 0), (.90, 1), (1.32, 1), (1.72, 0)))
    for l, g in (("_e", -14), ("_d", -14)): p.pe(l, 0, 0, 0, g * a)
    finca(p, t, .62, .86, 1.5, 1.85, 3.4); return p.cauda(0, 5 * a - 26 * q - 10 * i)
def skill_roots(t):
    """Raízes Sugadoras: finca o joelho e o punho direito no chão (0,6 s) e bebe a vida que sobe pelas raízes, a cada pulso mais ereto."""
    p = Pose(); q = linha(t, (.05, 0), (.60, 1), (5.4, 1), (5.95, 0)); i = impacto(t, .60, 1.1); o = q * onda((t - .6) / .75) * linha(t, (.6, 0), (.9, 1)); g = linha(t, (.8, 0), (5.2, 1), (5.9, 0)); tr = treme(t, 5) * q * .4
    p.soma("corpo", 0, 0, 0, 0, -17 * q + 1.4 * o + 1.5 * g - i, 0); p.tronco(-46 * q + 2.4 * o + 6 * g + .4 * tr, 9 * q); p.pescoco(9 * q + 3.4 * o + 6 * g, 9 * q + 2 * o + 5 * g, -10 * q, 6 * q); p.boca(7 * q + 5 * o + 5 * g); p.flor(14 * q - 16 * g, 5 * q, t * 1.33); p.ericar(5 * q + 4 * o + 6 * g); p.prende("_d", 12, 12, -23, linha(t, (.10, 0), (.58, 1), (5.4, 1), (5.85, 0))); p.fecha("_d", 48 * q); p.mao("_e", 9 * q, 12 * q + 2 * o, -8 * q); p.punho("_e", 44 * q, 40 * q); p.fecha("_e", -6 * q + 16 * o)
    p.pe("_d", 3 * q, 2.6 * (morro(t, .1, .45) + morro(t, 5.45, 5.85)), 8 * q, -38 * q); p.pe("_e", -3 * q, 2.2 * (morro(t, .16, .5) + morro(t, 5.5, 5.9)), -6 * q); return p.cauda(t / 2, -20 * q + 2 * o, 2.5 * q)
def skill_garden(t):
    """Jardim Carnívoro: colhe um punhado de sementes da própria flor e em 0,8 s as semeia num gesto largo, de fora a fora."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.38, v[0]), (.60, v[1]), (.80, v[2]), (1.05, v[3]), (1.8, 0)); p.soma("corpo", 0, k(-4, -9, 3, 10), 0, 0, k(-1, -3, -5, -4), k(1, 3, -4, -3)); p.tronco(k(2, 7, -20, -14), k(-12, -30, 12, 28), k(0, -4, 3, 4)); p.pescoco(k(6, 3, 6, 4), k(-6, 0, 6, 3), k(-16, 14, -6, -16), k(-9, 0, 4, 2)); p.boca(k(4, 8, 22, 12)); p.flor(k(-14, -4, 10, 6), 4 * morro(t, .2, .7), t * 4); p.ericar(k(2, 6, 9, 5))
    p.mao("_d", k(-10, 13, 2, -17), k(26, 19, 9, 13), k(-2, 9, -20, -8), k(0, 24, 10, 0)); p.punho("_d", k(38, 20, 24, 10), k(30, 0, 0, 0)); p.fecha("_d", k(26, 38, -20, -16)); p.mao("_e", k(4, 8, 11, 7), k(3, 5, 7, 5), k(-3, -4, 4, 5)); p.punho("_e", k(10, 14, 18, 10)); p.fecha("_e", k(-6, -10, -14, -10))
    p.pe("_d", 0, 4 * morro(t, .56, .78) + 2.6 * morro(t, 1.35, 1.7), -8 * linha(t, (.56, 0), (.78, 1), (1.35, 1), (1.7, 0))); return p.cauda(0, k(-4, -8, -10, -6), 0, k(8, 22, -10, -20))


def skill_bloom(t):
    """A segunda fase: dobra-se sobre si mesmo, a flor fechada em botão, e em 1,3 s desabrocha inteiro com as placas eriçadas."""
    p = Pose(); a = K(t, (0, 0), (.6, 1), (1.05, 1.06), (1.28, 0)) if t < 1.28 else 0; v = K(t, (1.1, 0), (1.32, 1), (2.0, 1), (2.6, 0)) if t > 1.1 else 0; tr = treme(t, 6.5) * (linha(t, (.4, 0), (1.0, 1), (1.2, 0)) + linha(t, (1.3, 0), (1.4, 1), (2.0, 1), (2.3, 0)))
    p.soma("corpo", 0, 0, .4 * tr, 0, -15 * a + 1.5 * v, 2 * a + 1 * v); p.tronco(-48 * a + 22 * v + .5 * tr); p.pescoco(-18 * a + 22 * v + .5 * tr, -14 * a + 21 * v, 0, 1.4 * tr); p.boca(-2 * a + 42 * v + tr); p.flor(-60 * a - 6 * v, 6 * v, t * 3); p.ericar(-8 * a + 24 * v + tr); s = 1 + .22 * morro(t, 1.2, 1.9); p.escala["flor"] = (s, s, s); p.peito(.8 * v); finca(p, t, .1, .45, 2.05, 2.4, 3.6)
    for l in LADOS: p.mao(l, -14 * a + 18 * v, 4 * a + 20 * v, -9 * a + 5 * v, 30 * v); p.punho(l, 34 * v, 30 * v); p.fecha(l, 44 * a - 22 * v)
    return p.cauda(t, 10 * a - 24 * v, 2.5 * v)
def emerge(t):
    """Nasce do chão: a flor e a cabeça irrompem (0,5 s), uma mão e depois a outra se cravam na borda, ele se iça e, de pé, urra."""
    p = Pose(); p.fundo = True; y = K(t, (0, -100), (.35, -92), (.62, -68), (1.15, -58), (1.45, -57), (2.05, -9), (2.3, 0), (3, 0)); s = linha(t, (.3, 0), (.6, 1), (1.45, 1), (2.15, 0)); r = K(t, (2.15, 0), (2.42, 1), (2.75, .9), (3.0, 0)) if t > 2.15 else 0; tr = treme(t, 6) * (morro(t, 1.35, 2.05) + linha(t, (2.35, 0), (2.45, 1), (2.7, 1), (2.9, 0))); i = impacto(t, .92, .7) + impacto(t, 1.22, .7); g = morro(t, 1.4, 2.3)
    p.soma("corpo", 0, 0, .5 * tr, 0, y - .6 * i, 5 * s); p.tronco(9 * s - 24 * g + 17 * r + .4 * tr); p.pescoco(36 * s + 21 * r + .5 * tr, 10 * s + 19 * r, 14 * s * onda(t / 1.6), tr); p.boca(12 * s + 40 * r); p.flor(-46 * linha(t, (.3, 1), (.75, 0)) + 8 * s - 6 * r, 5 * s, t * 2); p.ericar(-8 * s + 20 * r)
    for l, a, x in (("_d", .92, 1), ("_e", 1.22, -1)): p.mao(l, 4 * r + 9 * r, 30 * linha(t, (.55, 0), (a - .16, 1), (a, 0)) + 14 * r, -4 * r); p.prende(l, 25, 7.5, -13, linha(t, (a - .22, 0), (a, 1), (1.95, 1), (2.3, 0))); p.punho(l, 40 * linha(t, (.6, 0), (a, 1), (1.9, 1), (2.25, 0)) + 22 * r); p.fecha(l, -20 * linha(t, (.6, 0), (a, 1)) * linha(t, (2.2, 1), (2.9, 0)))
    for l, a in (("_e", 1.72), ("_d", 1.92)): m = 1 - suave((t - a) / .3); p.pe(l, 0, min(0, y) * m + 5 * morro(t, a, a + .3), 6 * m, -20 * m * (t > .9))
    return p.cauda(t, 26 * s - 20 * r, 2 * r)
def death(t):
    """Urra para o alto, os joelhos cedem, a flor murcha pétala por pétala e ele tomba de bruços, voltando a ser pedra. 3 s, como o BossDeath."""
    p = Pose(); s = K(t, (0, 0), (.28, 1), (.52, .8), (.80, 0)) if t < .8 else 0; q = linha(t, (.55, 0), (1.0, 1)); u = morro(t, 1.05, 1.85); c = linha(t, (1.6, 0), (2.35, 1)); i = impacto(t, 1.0, .9) + impacto(t, 2.35); tr = treme(t, 4) * linha(t, (.1, 0), (.3, 1), (.7, 1), (1.6, .4), (1.9, 0))
    p.soma("corpo", 4 * s - 66 * c, 0, 3 * q + 4 * c, 0, -17 * q - 6.5 * c - .7 * i, 2 * q - 6 * c); p.tronco(18 * s - 26 * q * (1 - c) + 10 * u - 18 * c + .4 * tr); p.pescoco(22 * s - 16 * q * (1 - c) + 24 * u + 34 * c, 18 * s - 8 * q + 14 * u + 54 * c, 8 * u + 18 * c, 5 * tr + 12 * c); p.boca(40 * s + 9 * q + 10 * u - 5 * c); p.ericar(12 * s - 14 * q)
    for k in range(8): m = linha(t, (.7 + .16 * ((k * 3) % 8), 0), (1.3 + .16 * ((k * 3) % 8), 1)); p.gira(f"petala{k + 1}", eixo(FLOR.R @ rot(0, 0, -45 * k) @ (1, 0, 0), -12 * s + 58 * m))
    for l, x in (("_e", -1), ("_d", 1)): p.mao(l, 13 * s + 4 * q, 16 * s + 2 * u, 2 * s); p.prende(l, 20 + 3 * c, 11.5 - .5 * c, -20 - 16 * c, linha(t, (.7, 0), (1.05, 1))); p.punho(l, 24 * s + 36 * q + 44 * c); p.fecha(l, -20 * s - 8 * q); p.pe(l, 3 * x * q, 2.2 * morro(t, .55, .95) + 2 * c, (3 + 5 * x) * q + 24 * c, -30 * q - 34 * c)
    return p.cauda(0, -14 * s - 22 * q * (1 - c) - 10 * i + 92 * c, 0, 20 * c)
def parada(**k):
    def f(t):
        p = Pose()
        for n, a in k.items(): getattr(p, n)(a)
        return p
    return f


LISTA = dict(idle=(idle, 6, "loop"), walk=(walk, 1.7, "loop"), run=(run, 1.0, "loop"), fall=(fall, .6, "hold"), land=(land, 1.2, "once"), attack_bite=(attack_bite, 1.1, "once"), attack_claw=(attack_claw, 1.2, "once"), attack_stomp=(attack_stomp, 1.4, "once"), attack_tail=(attack_tail, 1.4, "once"),
             skill_hands=(skill_hands, 2.0, "once"), skill_clap=(skill_clap, 2.6, "once"), skill_vines=(skill_vines, 1.7, "once"), skill_call=(skill_call, 2.2, "once"), skill_rock=(skill_rock, 2.6, "once"), swing=(swing, 1.5, "hold"), swing_slam=(swing_slam, 1.3, "once"),
             burrow_dive=(burrow_dive, 1.0, "hold"), burrow_swim=(burrow_swim, .8, "loop"), burrow_uppercut=(burrow_uppercut, 1.5, "once"), skill_silence=(skill_silence, 1.8, "once"), skill_spores=(skill_spores, 2.5, "once"), skill_emerald=(skill_emerald, 6.0, "once"), stunned=(stunned, 3.5, "once"),
             skill_plates=(skill_plates, 2.3, "once"), skill_carpet=(skill_carpet, 2.0, "once"), skill_roots=(skill_roots, 6.0, "once"), skill_garden=(skill_garden, 1.8, "once"), skill_bloom=(skill_bloom, 2.6, "once"), emerge=(emerge, 3.0, "once"), death=(death, 3.0, "hold"),
             flower_closed=(parada(flor=62), .05, "hold"), flower_open=(parada(flor=-9), .05, "hold"), scorched=(parada(flor=74, ericar=-8), .05, "hold"))


def enxuga(ks, tol):
    """Tira os quadros que a reta entre os vizinhos já reproduz."""
    if len(ks) < 3: return ks
    a, b = ks[0], ks[-1]; pior, onde = 0, 0
    for i in range(1, len(ks) - 1):
        w = (ks[i][0] - a[0]) / (b[0] - a[0]); e = max(abs(ks[i][c] - a[c] - (b[c] - a[c]) * w) for c in (1, 2, 3))
        if e > pior: pior, onde = e, i
    return [a, b] if pior <= tol else enxuga(ks[:onde + 1], tol)[:-1] + enxuga(ks[onde:], tol)
def perto(v, u):
    """O mesmo giro `v` (rx, ry, rz) escrito com os números mais próximos de `u`, para a passagem entre dois quadros ser curta."""
    ops = [[c + 360 * round((r - c) / 360) for c, r in zip(o, u)] for o in (v, (v[0] + 180, 180 - v[1], v[2] + 180))]; return min(ops, key=lambda o: sum((a - b) ** 2 for a, b in zip(o, u)))
def pose(nome, t): return LISTA[nome][0](t).resolve()
def montar():
    out = {}
    for nome, (f, dur, modo) in LISTA.items():
        n = max(1, round(dur * 20)); bones = {}; P = [f(i / 20).resolve() for i in range(n + 1)]
        for i, p in enumerate(P):
            for o, v in p.items(): q = bones.setdefault(o, {"rotation": [], "position": [], "scale": []}); r = q["rotation"]; r.append([i / 20, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([i / 20, *v[3:]])
        for o in {o for p in P for o in p.escala}: bones.setdefault(o, {"rotation": [], "position": [], "scale": []})["scale"] = [[i / 20, *p.escala.get(o, (1, 1, 1))] for i, p in enumerate(P)]
        limpo = {}
        for o, cs in bones.items():
            for c, ks in cs.items():
                z = 1 if c == "scale" else 0
                if not ks or all(abs(x - z) < (.02, .004)[z] for k in ks for x in k[1:]): continue
                limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.05, scale=.004)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


if __name__ == "__main__": print({k: (len(a["ossos"]), sum(len(c) for o in a["ossos"].values() for c in o.values())) for k, a in montar().items()})
