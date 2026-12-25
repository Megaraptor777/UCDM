"""
As animações do King Lurker. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do Blockbench 5:
ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente e leva para a frente o que pende (o abdome, que aponta para trás,
sobe com x-); y+ vira para a esquerda dele; z+ tomba para a esquerda dele. O lado esquerdo dele é -x.

É um rei: nada é brusco sem motivo. O pescoço é uma serpente que carrega a cabeça quase nivelada, as mãos ficam recolhidas diante do peito e o
abdome segue o corpo com atraso. As quatro pernas e os dois braços não são animados ângulo por ângulo: cada pé e cada mão tem um alvo e as
juntas são resolvidas até ele (cinemática inversa), então pé no chão não escorrega e a mão chega aonde deve. `walk`, `run` e `climb` são tocados
pela distância percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e das habilidades são os do KingLurkerEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import MAO, cubos, ossos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}; LADOS = ("_e", "_d")
AP, DUR_P, AG, DUR_G, AE = 8.5, .64, 13.0, .46, 8.0       # meia passada (unidades) e fração da volta com o pé no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G, climb=2 * AE / DUR_P)
PERNAS = tuple(n + l for n in "12" for l in LADOS); CORPO = np.array([0, 18.0, 0])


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
ESP = np.diag([-1.0, 1, 1])
def lado(l, R): return R if l[-1] == "e" else ESP @ R @ ESP
def sinal(l): return -1 if l[-1] == "e" else 1


CANTOS = {}
for _c in cubos: CANTOS.setdefault(_c["osso"], []).append(_c["c"] - PIVO[_c["osso"]] + np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * _c["tam"] @ rot(*_c["rot"]).T)
CANTOS = {o: np.concatenate(v) for o, v in CANTOS.items()}


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `pes` e `maos`: desvio de cada pé e de cada pulso; `fixa`: o pulso num ponto do mundo, com o seu peso."""
    def __init__(self):
        super().__init__(); self.pes = {k: [0.0] * 5 for k in PERNAS}; self.maos = {k: [0.0] * 4 for k in LADOS}; self.fixa = {k: [np.zeros(3), 0.0] for k in LADOS}; self.rumo = {k: None for k in LADOS}; self.escala = {}; self.volta = self.inclina = 0.0
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def gira(self, osso, R): return self.soma(osso, *euler(R))
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def peito(self, x=0, y=0, z=0): return self.soma("peito", x, y, z)
    def pescoco(self, x=0, cabeca=0, y=0, z=0, s=0.0):
        """`x` curva os três gomos; `s` recolhe em S (a base recua e o alto avança) sem virar a cabeça."""
        for o, w, q in (("pescoco_3", .36, 1), ("pescoco_2", .34, -.2), ("pescoco_1", .30, -.8)): self.soma(o, x * w + s * q, y * w * .8, z * w * .5)
        return self.soma("cabeca", cabeca, y * .3, z * .55)
    def boca(self, a): return self.soma("mandibula", -a)
    def abdome(self, x=0, y=0, f=0.0, sobe=0.0, lado=0.0, ferrao=None):
        """`x` negativo ergue; `y` a curva inteira para um lado; `sobe` e `lado`: ondas que correm da raiz à ponta."""
        for i in range(5): self.soma(f"abdome{i + 1}", x * (1.05, .8, 1.0, 1.05, 1.1)[i] / 5 + sobe * onda(f * 2, .7 * i) * (.5 + .15 * i), y / 5 * (.8 + .1 * i) + lado * onda(f, .7 * i) * (.5 + .15 * i))
        g = x * .12 if ferrao is None else ferrao; self.soma("ferrao1", g * .5); return self.soma("ferrao2", g * .5)
    def vela(self, z=0, x=0, f=0.0, treme=0.0):
        """Inclina a vela para um lado e a faz correr em onda, da base à ponta."""
        self.soma("vela1", x)
        for i in range(5): self.soma(f"vela{i + 1}", 0, 0, z / 5 + treme * onda(f, .8 * i) * (.25 + .19 * i))
        return self
    def pe(self, k, fora=0, dy=0, dz=0, flex=0, giro=0):
        """`k`: "1_e" (da frente, esquerda) a "2_d"; `fora` o afasta do corpo; `flex` recolhe a canela."""
        for i, a in enumerate((fora * sinal(k), dy, dz, flex, giro)): self.pes[k][i] += a
        return self
    def base(self, fora=0, dz=0):
        """Afasta os pés do corpo e os dois pares entre si."""
        for k in PERNAS: self.pe(k, fora, 0, -dz if k[0] == "1" else dz)
        return self
    def mao(self, l, fora=0, y=0, z=0, cot=0):
        """Desvio do pulso junto do peito: `fora` o afasta do corpo, `cot` gira o cotovelo em volta do braço (+ para fora)."""
        for i, a in enumerate((fora * sinal(l), y, z, cot)): self.maos[l][i] += a
        return self
    def bracos(self, *a, **k):
        for l in LADOS: self.mao(l, *a, **k)
        return self
    def prende(self, l, fora, y, z, w):
        """Leva o pulso a um ponto do mundo (`fora`: distância do meio do corpo) com o peso `w`."""
        self.fixa[l] = [np.array([fora * sinal(l), y, z], float), w]; return self
    def aponta(self, l, fora, y, z, w):
        """Vira a mão até os dedos apontarem para esta direção do mundo, com o peso `w`."""
        self.rumo[l] = (uni((fora * sinal(l), y, z)), w); return self
    def punho(self, l, x=0, y=0, z=0):
        """x+ leva os dedos para a frente e para cima; y+ vira a palma para dentro; z+ abre a mão para fora."""
        s = -sinal(l); return self.soma("mao" + l, x, s * y, -s * z)
    def fecha(self, l, a, polegar=None):
        """Curva os dedos para a palma (graus por junta); negativo abre a mão em leque."""
        s = -sinal(l)
        for k in (1, 2, 3): self.soma(f"dedo{k}a" + l, -a, 0, s * (k - 2) * min(0, a) * .35); self.soma(f"dedo{k}b" + l, -a * .9)
        return self.soma("polegara" + l, (a if polegar is None else polegar) * .7, 0, s * min(0, a) * .5)
    def dedos(self, a, polegar=None):
        for l in LADOS: self.fecha(l, a, polegar)
        return self
    def cresce(self, osso, s): self.escala[osso] = (s, s, s); return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V_ = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3); return A @ rot(*v[:3]), V_ + A @ (PIVO[osso] - base + v[3:])
    def tamanho(self, osso): return np.array(self.escala.get(osso, (1, 1, 1)), float) * (self.tamanho(PAI[osso]) if PAI[osso] else 1)
    def ponta_baixa(self, nomes):
        """A menor altura dos cantos das caixas destes ossos."""
        y = 1e9
        for o in nomes: A, V_ = self.mundo(o); y = min(y, V_[1] + (CANTOS[o] @ A[1]).min())
        return y
    def fora_do_chao(self):
        """Nem a cabeça nem o abdome entram no chão: a base do pescoço (ou cada gomo de trás) se ergue só o bastante."""
        for nomes, sobe in ((("cabeca", "mandibula", "coroa", "chifre_e", "chifre_d"), lambda g: (self.soma("pescoco_3", g * .6), self.soma("peito", g * .4), self.soma("cabeca", -g * .5))), (("abdome3", "abdome4", "abdome5", "ferrao1", "ferrao2"), lambda g: (self.soma("abdome1", -g * .4), self.soma("abdome2", -g * .3), self.soma("abdome3", -g * .3)))):
            if self.ponta_baixa(nomes) >= .4: continue
            a, b, agora = 0.0, 70.0, 0.0
            for _ in range(11): m = (a + b) / 2; sobe(m - agora); agora = m; a, b = (m, b) if self.ponta_baixa(nomes) < .4 else (a, m)
    def resolve(self):
        if not self.inclina: self.fora_do_chao()
        G = rot(0, self.volta, 0) @ rot(self.inclina, 0, 0)
        if self.inclina or self.volta: v = self.setdefault("corpo", [0.0] * 6); v[:3] = euler(G @ rot(*v[:3])); v[3:] = list(G @ np.array(v[3:]))
        B, V_ = self.mundo("torax")
        for k in PERNAS:
            fe, cx, ca, pe = (o + k for o in ("femur", "coxa", "canela", "pe")); dx, dy, dz, flex, giro = self.pes[k]; q = V_ + B @ (PIVO[fe] - PIVO["torax"]); alvo = CORPO + G @ (PIVO[pe] + (dx, dy, dz) - CORPO)
            a, c1, c2 = PIVO[cx] - PIVO[fe], PIVO[ca] - PIVO[cx], PIVO[pe] - PIVO[ca]; D = eixo(np.cross(c1, c2), flex); b = c1 + D @ c2; r = a + b; e = a - r * (a @ r) / (r @ r)
            cot = menor(G @ r, alvo - q) @ G @ e; R1, R2 = dobra(q, alvo, a, b, cot); self.gira(fe, B.T @ R1); self.gira(cx, R1.T @ R2); self.gira(ca, D); self.gira(pe, (R2 @ D).T @ G @ rot(giro, 0, 0))
        T, V_ = self.mundo("peito")
        for l in LADOS:
            br, an, ma = "braco" + l, "ante" + l, "mao" + l; q = V_ + T @ (PIVO[br] - PIVO["peito"]); dx, dy, dz, gc = self.maos[l]; alvo = V_ + T @ (PIVO[ma] + (dx, dy, dz) - PIVO["peito"]); P, w = self.fixa[l]; alvo[1] = max(alvo[1], -99 if self.inclina else 9.2); alvo = alvo + (P - alvo) * w
            a, b = PIVO[an] - PIVO[br], PIVO[ma] - PIVO[an]; r = a + b; e = a - r * (a @ r) / (r @ r); cot = menor(T @ r, alvo - q) @ T @ eixo(r, gc * -sinal(l)) @ e; R1, R2 = dobra(q, alvo, a, b, cot); self.gira(br, T.T @ R1); self.gira(an, R1.T @ R2)
            if not self.inclina and self.ponta_baixa((br, an)) < -.4:   # o cotovelo não entra no chão: abre para fora só o bastante
                base = {o: [x - y for x, y in zip(self[o], [*euler(R), 0, 0, 0])] for o, R in ((br, T.T @ R1), (an, R1.T @ R2))}; m0, m1 = 0.0, 100.0
                for volta in range(9):
                    m = (m0 + m1) / 2 if volta else m1; S1, S2 = dobra(q, alvo, a, b, menor(T @ r, alvo - q) @ T @ eixo(r, (gc + m) * -sinal(l)) @ e)
                    for o, R in ((br, T.T @ S1), (an, S1.T @ S2)): self[o] = list(base[o]); self.gira(o, R)
                    if volta: m0, m1 = (m, m1) if self.ponta_baixa((br, an)) < -.4 else (m0, m)
            if self.rumo[l] and self.rumo[l][1] > .001:
                d, w = self.rumo[l]; A = self.mundo(an)[0]; M = A @ rot(*self.get(ma, [0.0] * 6)[:3]); d0 = uni(M @ MAO.R @ (0, -1, 0)); v = np.cross(d0, d); g = math.degrees(math.atan2(np.linalg.norm(v), d0 @ d)); self.setdefault(ma, [0.0] * 6)[:3] = euler(A.T @ eixo(v if g > .01 else (1, 0, 0), g * w) @ M)
        return self


def vivo(t, f=None, r=1.0):
    """Respiração, vela ondulando, abdome pulsando: o corpo de onde as outras poses partem. Parado, é a pose da imagem."""
    f = t / 4 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f, a)
    p.corpo(.5 * o(.3), 0, .5 * r * onda(f / 2), .45 * o() - .2 * r); p.peito(1.2 * o()); p.pescoco(2.2 * o(.8), -1.6 * o(1.2), 0, 1.2 * r * onda(f / 2, .7), 1.2 * o(.5)); p.boca(1.2 * r + 1.2 * o(1.2)); p.abdome(1.5 * o(.9), 0, f, .45 * r, 1.6 * r); p.vela(0, 0, f, 2.2 * r)
    for l, d in zip(LADOS, (0, .9)): p.mao(l, .35 * o(.4 + d), .5 * o(.6 + d), .4 * o(1.1 + d)); p.fecha(l, 3 * o(1.5 + d) + 1.5 * r); p.punho(l, 2.5 * o(1.2 + d))
    return p


# =================================================== parado e andando ===================================================
def idle(t):
    """Régio e atento: tamborila os dedos, corre os olhos de um lado a outro sem pressa e, no fim, ergue o queixo."""
    p = vivo(t); a = linha(t, (.8, 0), (1.7, 1), (2.9, 1), (3.9, 0)); b = linha(t, (3.3, 0), (4.4, 1), (5.4, 1), (6.4, 0)); q = morro(t, 6.2, 7.9)
    p.pescoco(-3 * a - 2 * b + 7 * q, 2 * a - 4 * b + 6 * q, 34 * a - 30 * b, 6 * a - 9 * b, 2 * a + 5 * q); p.peito(2 * q, 5 * a - 5 * b); p.boca(5 * morro(t, 5.0, 5.9)); p.abdome(-7 * q, -8 * a + 8 * b)
    for l, d in (("_e", 1.9), ("_d", 4.5)):
        for k in (1, 2, 3): g = sum(morro(t, d + .16 * k + .62 * j, d + .16 * k + .62 * j + .34) for j in range(2)); p.soma(f"dedo{k}a" + l, 26 * g); p.soma(f"dedo{k}b" + l, 10 * g)
    p.mao("_d", 1.5 * q, 3 * q, 0); p.punho("_d", 14 * q); return p


FASE = {"1_e": 0.0, "2_e": .76, "1_d": .5, "2_d": .26}
def passo(f, A, d, H):
    """Onde está um pé na fase `f`: (z, altura, quanto a canela está recolhida)."""
    f %= 1
    if f < d: return -A + 2 * A * f / d, 0.0, 0.0
    u = (f - d) / (1 - d); m = 2 * A * (1 - d) / d; h = lambda u: (2 * u ** 3 - 3 * u * u + 1) * A + (u ** 3 - 2 * u * u + u) * m + (3 * u * u - 2 * u ** 3) * -A + (u ** 3 - u * u) * m       # sai e chega na velocidade do chão
    return h(u), H * math.sin(math.pi * u) ** 1.15, math.sin(math.pi * u ** .8)
def anda(p, f, A, d, H, abre, sep, flex=18):
    p.base(abre, sep)
    for k in PERNAS: z, y, r = passo(f + FASE[k], A, d, H); p.pe(k, 1.6 * r, y, z, flex * r)
    return p
def walk(t):
    """Passo de quatro pernas, uma de cada vez: o corpo desliza quase plano, a cabeça fica no lugar e o abdome serpenteia atrás."""
    f = t / 1.6; p = Pose(); o = lambda a=0.0, n=1: onda(f * n, a); anda(p, f, AP, DUR_P, 6.5, 1.0, 3.2)
    p.corpo(1.2 * o(.4, 2), 3.2 * o(.5), 2.4 * o(.2), .75 * o(.9, 2) - .8); p.peito(1.5 * o(1.2, 2), -2.6 * o(.7)); p.pescoco(-3 + 3.2 * o(1.7, 2), 1 - 2.4 * o(2.0, 2), -1.8 * o(.8), -3 * o(.5), 3 + 2.6 * o(1.1, 2)); p.boca(2 + 1.5 * o(2, 2)); p.abdome(2 * o(1.8, 2), 0, f, 1.0, 5.5); p.vela(-3 * o(.6), 0, f, 5)
    for l, a in (("_e", 0), ("_d", math.pi)): p.mao(l, .6 * o(a), 1.0 * o(.8 + a, 2), 2.2 * o(.3 + a)); p.punho(l, 8 * o(.9 + a)); p.fecha(l, 5 + 5 * o(1.4 + a))
    return p
def run(t):
    """Investida rasteira: tronco baixo, pescoço esticado para a frente, a boca aberta e as pernas em leque pegando o chão adiante."""
    f = t / .8; p = Pose(); o = lambda a=0.0, n=1: onda(f * n, a); anda(p, f, AG, DUR_G, 9.5, 2.6, 6.5, 26)
    p.corpo(-5 + 3.2 * o(.2, 2), 5 * o(.5), 4 * o(.2), 1.5 * o(.8, 2) - 2.6, -2); p.peito(-13 + 3 * o(1.0, 2), -4 * o(.7)); p.pescoco(-20 + 6 * o(1.5, 2), 27 - 4 * o(1.9, 2), -3 * o(.8), -5 * o(.5), 7 + 4 * o(1.0, 2)); p.boca(13 + 5 * o(1.8, 2)); p.abdome(-7 + 3.5 * o(1.6, 2), 0, f, 1.8, 9); p.vela(-6 * o(.6), 14, f, 9)
    for l, a in (("_e", 0), ("_d", math.pi)): p.mao(l, 1.0 + 1.2 * o(a), 2.5 + 1.6 * o(.8 + a, 2), 3.4 + 3 * o(.3 + a)); p.punho(l, -6 + 14 * o(.9 + a)); p.fecha(l, 12 + 9 * o(1.4 + a))
    return p
def climb(t):
    """Parede acima como uma aranha: o corpo inteiro vira para ela, os pés se cravam um por vez e as mãos também puxam."""
    f = t / 1.4; p = Pose(); o = lambda a=0.0, n=1: onda(f * n, a); p.inclina = 64; anda(p, f, AE, DUR_P, 6, 1.5, 4.5)
    p.corpo(2 * o(.4, 2), 4 * o(.5), 3 * o(.2), 2 + .8 * o(.9, 2), -4); p.peito(-6, -4 * o(.7)); p.pescoco(-26 + 3 * o(1.7, 2), -8, -2 * o(.8), 0, 4); p.boca(6); p.abdome(-34 + 3 * o(1.8, 2), 0, f, 1.2, 7); p.vela(-4 * o(.6), 0, f, 6)
    for l, a in (("_e", .25), ("_d", .75)): z, y, r = passo(f + a, 6, .6, 5); p.mao(l, 2, -5 + y, -3 + z); p.punho(l, 40 - 20 * r); p.fecha(l, -14 + 34 * r)
    return p
def fall(t):
    """No ar: pernas abertas para o alto, vela batendo, abdome suspenso."""
    f = t / .6; p = Pose(); o = lambda a=0.0: onda(f, a); p.corpo(5 + 1.2 * o(), 0, 1.6 * o(.6), 1); p.peito(8); p.pescoco(9 + 2 * o(.5), -8, 0, 3 * o(.9)); p.boca(16 + 3 * o()); p.abdome(-20 + 3 * o(.8), 0, f, 1.5, 3); p.vela(0, -8, f, 11)
    for i, k in enumerate(PERNAS): p.pe(k, 3.5, 6 + 1.6 * o(i * 1.3), -5 if k[0] == "1" else 5, 22)
    p.bracos(5, 7 + o(.4), -1, cot=30)
    for l in LADOS: p.punho(l, 24 + 5 * o(.7))
    return p.dedos(-20)
def land(t):
    """Bate com os quatro pés, afunda até o ventre quase raspar no chão e se levanta em dois tempos."""
    p = Pose(); a = K(t, (0, .35), (.12, 1), (.36, .86), (.75, .18), (.95, -.08), (1.2, 0)); i = impacto(t, .1); p.corpo(-4 * a + 2 * i, 0, 0, -11.5 * a + 1.6 * i); p.peito(-14 * a); p.pescoco(-16 * a + 6 * i, 22 * a - 5 * i, 0, 0, 10 * a); p.boca(12 * a); p.abdome(13 * a - 9 * i, 0, t, 0, 0); p.vela(0, 9 * a, t * 3, 6 * a); p.base(4.5 * a, 4 * a); p.bracos(4 * a, -5 * a + i, -2 * a, cot=24 * a); p.dedos(-20 * a)
    for l in LADOS: p.punho(l, 26 * a)
    return p


# ======================================================== esquivas ======================================================
def desvia(t, s):
    """Salto curto para um lado (`s` = 1: o esquerdo dele): o corpo tomba primeiro, os pés saem em sequência, a cabeça chega por último."""
    p = Pose(); a = K(t, (0, 0), (.14, 1), (.34, .7), (.6, 0)); b = K(t, (0, 0), (.2, -1), (.42, .55), (.6, 0)); y = morro(t, .02, .42)
    p.corpo(0, -9 * s * a, 15 * s * a, -4.5 * a + 5 * y); p.peito(2 * a, -9 * s * a, 9 * s * a); p.pescoco(-6 * a, 5 * a, -18 * s * b, -20 * s * b, 7 * a); p.boca(8 * a); p.abdome(0, 26 * s * b); p.vela(-22 * s * a, 0, t * 2, 8 * a); p.bracos(2 * a, 2 * a, 2 * a); p.dedos(16 * a)
    for i, k in enumerate(("1_d", "2_d", "1_e", "2_e") if s > 0 else ("1_e", "2_e", "1_d", "2_d")): d = .03 + .05 * (i // 2) + .03 * (i % 2); m = morro(t, d, d + .36); p.pe(k, (4 if (sinal(k) < 0) == (s > 0) else -4) * a, 7 * m, 0, 26 * m)
    return p
def dodge_back(t):
    """Empina e puxa a cabeça para trás em S: o golpe passa pelo ar."""
    p = Pose(); a = K(t, (0, 0), (.16, 1), (.36, .8), (.6, 0)); p.corpo(15 * a, 0, 0, 1 * a, 4 * a); p.peito(13 * a); p.pescoco(24 * a, -24 * a, 0, 0, 14 * a); p.boca(14 * a); p.abdome(17 * a); p.vela(0, 10 * a, t * 2, 5 * a); p.bracos(4 * a, 5 * a, 6 * a, cot=16 * a); p.dedos(-18 * a)
    for i, k in enumerate(PERNAS): d = .02 + .04 * (3 - i); m = morro(t, d, d + .38); p.pe(k, 1.5 * a, 8 * m, -4 * a if k[0] == "1" else 4 * a, 28 * m)
    return p
def dodge_forward(t):
    """Mergulha por baixo do golpe, rente ao chão, e sai do outro lado de cabeça erguida."""
    p = Pose(); a = K(t, (0, 0), (.18, 1), (.38, .7), (.6, 0)); p.corpo(-9 * a, 0, 0, -9 * a, -4 * a); p.peito(-26 * a); p.pescoco(-34 * a, 44 * a, 0, 0, 9 * a); p.boca(9 * a); p.abdome(-16 * a); p.vela(0, 26 * a, t * 2, 5 * a); p.bracos(1 * a, 3 * a, 8 * a); p.dedos(22 * a)
    for i, k in enumerate(PERNAS): d = .02 + .04 * i; m = morro(t, d, d + .36); p.pe(k, 3.5 * a, 5 * m, -5 * a if k[0] == "1" else 5 * a, 20 * m)
    return p
def dodge_jump(t):
    """Salta reto: estica na subida, recolhe as pernas no alto e as estende antes de tocar o chão."""
    p = Pose(); u = linha(t, (0, 0), (.14, 1), (.36, .5), (.62, 0)); c = morro(t, .18, .98); d = linha(t, (.72, 0), (1.0, 1), (1.2, 0)); p.corpo(6 * u - 3 * c - 4 * d, 0, 0, 2 * u - 6 * d); p.peito(8 * u - 9 * d); p.pescoco(12 * u - 6 * c - 10 * d, -8 * u + 4 * c + 14 * d, 0, 0, 6 * c + 6 * d); p.boca(14 * c); p.abdome(16 * u - 26 * c + 9 * d); p.vela(0, 8 * u - 8 * c, t * 2, 8 * c); p.bracos(5 * c, 6 * c, 1 * c, cot=26 * c); p.dedos(-18 * c)
    for i, k in enumerate(PERNAS): e = -4 if k[0] == "1" else 4; p.pe(k, -1.5 * u - 1.5 * c + 3 * d, -5 * u * min(1, t * 6) * (t > .1) + 12 * c, e * (u + d) - e * .4 * c, 46 * c)
    return p


# ===================================================== fraquezas ========================================================
def breathless(t):
    """Sem fôlego: o corpo cede, o abdome encosta no chão, a boca aberta arqueja e uma das mãos se apoia no joelho. 3 s."""
    p = Pose(); a = linha(t, (0, 0), (.45, 1), (2.55, 1), (3.0, 0)); h = onda(t * 1.7) * a; h2 = onda(t * 1.7, .9) * a; q = onda(t / 3) * a
    p.corpo(-3 * a + 1.4 * h, 0, 2.5 * q, -7.5 * a + .9 * h); p.peito(-13 * a + 3.6 * h); p.pescoco(-40 * a + 5 * h2, 17 * a + 6 * h2, 12 * q, 7 * q, 4 * a); p.boca(24 * a + 8 * h); p.abdome(11 * a + 2 * h2, 0, t, 0, 1.5 * a); p.vela(9 * a, 0, t, 3 * a); p.base(2.5 * a, 1.5 * a); p.soma("coroa", -5 * a, 0, 8 * a)
    p.mao("_e", 2 * a, -4 * a + .8 * h, 2 * a); p.mao("_d", 1 * a, -6 * a + .8 * h, 3 * a); p.punho("_e", -14 * a + 4 * h); p.punho("_d", -18 * a + 4 * h); return p.dedos(-9 * a + 3 * h)
def stunned(t):
    """O campo se estilhaça nele: é jogado para trás, cambaleia, os joelhos cedem e a cabeça pende, zonza, com a coroa torta. 3 s."""
    p = Pose(); b = K(t, (0, 0), (.1, 1), (.42, .3), (.7, 0)) if t < .7 else 0; q = linha(t, (.25, 0), (.8, 1), (2.45, 1), (3.0, 0)); i = impacto(t, .82, .9) * q; g = t * 1.15
    p.corpo(17 * b - 4 * q, 5 * onda(g) * q, 7 * onda(g, .5) * q, -2 * b - 12.5 * q + 1.5 * i, 5 * b); p.peito(16 * b - 12 * q); p.pescoco(34 * b - 34 * q + 5 * onda(g * 2) * q, -18 * b - 6 * q, 26 * onda(g, .8) * q, 17 * onda(g, 1.5) * q, 5 * b); p.boca(36 * b + 13 * q); p.abdome(-26 * b + 15 * q - 7 * i, 12 * onda(g, 1.4) * q); p.vela(20 * q, 10 * b, t * 3, 14 * b + 2 * q); p.soma("coroa", 12 * b - 7 * q, 0, 15 * q)
    p.base(5 * q + 3 * b, 2.5 * q); p.pe("1_e", 0, 9 * morro(t, .02, .4), -6 * b, 30 * b); p.pe("1_d", 0, 6 * morro(t, .1, .46), -5 * b, 20 * b); p.bracos(10 * b + 1 * q, 13 * b - 9 * q, -2 * b + 3 * q, cot=34 * b)
    for l in LADOS: p.punho(l, 34 * b - 26 * q)
    return p.dedos(-26 * b - 6 * q)


# ================================================== golpes de corpo =====================================================
def attack_bite(t):
    """Recolhe o pescoço em S e o solta como um chicote: as mandíbulas se fecham em 0,5 s."""
    p = Pose(); a = K(t, (0, 0), (.3, 1), (.4, .75), (.5, 0)) if t < .5 else 0; m = K(t, (.36, 0), (.5, 1), (.62, .97), (.82, .35), (1.1, 0)) if t > .36 else 0; s = impacto(t, .5, .8)
    p.corpo(5 * a - 11 * m, 0, 0, -1.5 * a - 4 * m, 5 * a - 7 * m); p.peito(12 * a - 34 * m + s); p.pescoco(17 * a - 33 * m + 2 * s, -10 * a + 38 * m - 2 * s, 0, 9 * s, 15 * a - 3 * m); p.boca(34 * linha(t, (.1, 0), (.36, 1), (.45, 1), (.5, 0)) + 5 * linha(t, (.6, 0), (.75, 1), (1.0, 0))); p.abdome(-10 * a - 9 * m); p.vela(0, 7 * a + 11 * m, t * 2, 4 * m); p.base(2 * m, 3 * m); p.bracos(1 * a + 2 * m, 1.5 * a + 5 * m, 3 * a + 6 * m); return p.dedos(8 * a + 16 * m)
def attack_claw(t):
    """Avança o peito e rasga com uma mão (0,45 s) e logo com a outra (0,8 s), cada braço vindo do alto e cruzando a frente."""
    p = Pose(); w = lambda a, b, c, d: K(t, (a, 0), (b, 1), (c, .6), (d, 0)) if a < t < d else 0
    d1, d2 = linha(t, (0, 0), (.28, 1), (.36, 1), (.47, 0)), linha(t, (.4, 0), (.63, 1), (.71, 1), (.82, 0)); c1, c2 = linha(t, (.34, 0), (.46, 1), (.62, 1), (.85, 0)), linha(t, (.69, 0), (.81, 1), (.95, 1), (1.25, 0)); g = linha(t, (0, 0), (.3, 1), (.95, 1), (1.3, 0)); v = 1 * (d1 - c1) - 1 * (d2 - c2)
    p.corpo(-7 * g, 7 * (c1 - c2) - 5 * (d1 - d2), 4 * (c2 - c1), -4 * g, -7 * g); p.peito(-13 * g + 7 * (d1 + d2), 15 * (c1 - c2) - 13 * (d1 - d2), 5 * (c1 - c2)); p.pescoco(-2 * g, 9 * g, -9 * (c1 - c2), 0, 9 * g); p.boca(17 * g); p.abdome(-6 * g, -14 * (c1 - c2)); p.vela(9 * (c2 - c1), 6 * g, t * 2, 5 * g); p.base(1.5 * g, 3 * g)
    for l, d, c in (("_d", d1, c1), ("_e", d2, c2)):
        p.mao(l, 9 * d + 1.5 * g * (1 - d) * (1 - c), 15 * d + 1 * g, -1 * d, 40 * d); T = -c * 6; p.prende(l, 4 + T, 9.5, -46, c * .97); p.punho(l, 40 * d + 6 * c, 26 * d - 10 * c); p.fecha(l, -24 * d + 8 * c)
    return p
def attack_antler(t):
    """Baixa a galhada até o chão, enfia sob a vítima e a arremessa: a cabeça sobe de uma vez aos 0,7 s."""
    p = Pose(); a = K(t, (0, 0), (.4, 1), (.56, 1.05), (.7, .35), (.8, 0)) if t < .8 else 0; m = K(t, (.58, 0), (.74, 1), (.95, .9), (1.4, 0)) if t > .58 else 0; e = linha(t, (.42, 0), (.58, 1), (.8, .4), (1.2, 0)); i = impacto(t, .74, .6)
    p.corpo(-13 * a + 13 * m, 0, 0, -8 * a + 2 * m, -4 * a - 7 * e); p.peito(-30 * a + 20 * m + i); p.pescoco(-34 * a + 21 * m, -38 * a + 21 * m - 2 * i, 0, 8 * a * onda(t * 1.4), 2 * a + 4 * m); p.boca(3 * a + 22 * m); p.abdome(-19 * a + 13 * m); p.vela(0, 14 * a - 9 * m, t * 2, 5); p.base(3 * a + 1 * m, 4 * a + 2 * m); p.bracos(2 * a + 5 * m, 4 * a + 5 * m, 9 * a, cot=20 * m); return p.dedos(20 * a - 16 * m)
def attack_trample(t):
    """Empina sobre as pernas de trás e pisoteia: pé direito (0,5 s), pé esquerdo (0,8 s) e os dois juntos (1,15 s)."""
    p = Pose(); g = linha(t, (0, 0), (.3, 1), (1.02, 1), (1.18, 0)); d = lambda a, b: K(t, (a, 0), ((a + b) / 2 - .02, 1), (b - .09, .9), (b, 0)) if a < t < b else 0; r, l, j = d(.08, .5), d(.42, .8), d(.74, 1.15); i = impacto(t, .5, .5) + impacto(t, .8, .5) + impacto(t, 1.15, 1.1); q = linha(t, (1.1, 0), (1.18, 1), (1.6, 0))
    p.corpo(11 * g + 7 * j - 6 * q + i, 0, 5 * (l - r) + 0 * i, 1.5 * g + 2.5 * j - 5 * q - .8 * i, 2 * g); p.peito(5 * g - 9 * q + i); p.pescoco(-4 * g - 5 * q + 2 * i, -13 * g + 6 * q, 5 * (r - l), 0, 9 * g); p.boca(18 * g + 9 * q); p.abdome(11 * g - 4 * q - 4 * i); p.vela(5 * (r - l), 0, t * 2, 6 * g); p.bracos(4 * g, 4 * g + 2 * j - 2 * q, 1 * g, cot=20 * g); p.dedos(-14 * g)
    p.pe("1_d", 1.5 * r + j, 17 * r + 19 * j, -7 * r - 7 * j - 3.5 * linha(t, (.4, 0), (.5, 1), (1.3, 1), (1.6, 0)), 30 * r + 30 * j); p.pe("1_e", 1.5 * l + j, 17 * l + 19 * j, -7 * l - 7 * j - 3.5 * linha(t, (.7, 0), (.8, 1), (1.3, 1), (1.6, 0)), 30 * l + 30 * j)
    for k in ("2_e", "2_d"): p.pe(k, 2 * g, 0, 2.5 * g)
    return p
def attack_sweep(t):
    """Enrola o abdome para um lado e o varre rente ao chão por trás do corpo inteiro, da esquerda para a direita (0,55 a 0,9 s)."""
    p = Pose(); y = K(t, (0, 0), (.45, 1), (.55, .96), (.9, -1), (1.05, -.92), (1.5, 0)); g = linha(t, (0, 0), (.4, 1), (1.05, 1), (1.5, 0)); v = morro(t, .5, .95)
    p.corpo(6 * g, -34 * y, 7 * y, -4.5 * g); p.peito(-3 * g, 17 * y); p.pescoco(-4 * g, 6 * g, 30 * y, -8 * y, 6 * g); p.boca(9 * g + 9 * v); p.abdome(9 * g, -78 * y, ferrao=-14 * g); p.vela(18 * y, 0, t * 2, 7 * v); p.base(4 * g, 3.5 * g); p.bracos(3 * g, 1 * g, 2 * g); p.dedos(10 * g)
    for k, a in (("2_e", .5), ("1_d", .58), ("2_d", .66), ("1_e", .74)): m = morro(t, a, a + .26); p.pe(k, 0, 5 * m, 0, 16 * m)
    return p


# ====================================================== habilidades =====================================================
def skill_field(t):
    """Campo de força: recolhe tudo contra o peito e, aos 0,7 s, abre os braços e o pescoço; a esfera nasce dele."""
    p = Pose(); a = K(t, (0, 0), (.45, 1), (.6, 1.04), (.74, 0)) if t < .74 else 0; v = K(t, (.62, 0), (.8, 1), (1.05, .9), (1.4, 0)) if t > .62 else 0; tr = treme(t, 7) * a
    p.corpo(-4 * a + 8 * v + .3 * tr, 0, .4 * tr, -8 * a + 3 * v); p.peito(-15 * a + 16 * v); p.pescoco(-30 * a + 15 * v, -14 * a + 7 * v, 0, tr, 10 * a); p.boca(26 * v); p.abdome(20 * a - 17 * v); p.vela(tr, 12 * a - 6 * v, t * 3, 4 + 6 * v); p.base(-2 * a + 4 * v, 2 * v);
    for l in LADOS: p.mao(l, -5 * a + 14 * v, 5 * a + 9 * v, 6 * a - 1 * v, 40 * v); p.punho(l, -8 * a + 42 * v, 20 * a - 30 * v); p.fecha(l, 34 * a - 26 * v)
    return p
OVOS = (.7, .95, 1.2, 1.45, 1.7, 1.95, 2.2)
def skill_eggs(t):
    """Meus filhos: baixa o traseiro, encosta o abdome no chão e põe os ovos um a um (0,7 a 2,2 s), olhando por cima do ombro."""
    p = Pose(); a = linha(t, (0, 0), (.5, 1), (2.35, 1), (2.8, 0)); c = sum(morro(t, o - .16, o + .1) for o in OVOS); x = onda(t / 1.0) * a; e = linha(t, (.5, 0), (.9, 1), (1.4, 1), (1.7, -1), (2.2, -1), (2.5, 0))
    p.corpo(11 * a + 2 * c, 0, 0, -4 * a - .8 * c, -1 * a); p.peito(6 * a); p.pescoco(4 * a, -12 * a, 62 * e, 12 * e, 6 * a + 4 * c); p.boca(5 * a + 13 * c); p.abdome(10 * a + 5 * c, 17 * x, ferrao=-26 * a - 16 * c); p.vela(0, 0, t, 3 * a); p.base(4 * a, 3 * a); p.bracos(2 * a, 2 * a + c, 3 * a); p.dedos(16 * a + 10 * c)
    b = [1.0] + [1 + .13 * sum(morro(t, o - .34 + .05 * i, o - .1 + .05 * i) for o in OVOS) for i in range(5)]       # cada ovo é um inchaço que corre da raiz à ponta
    for i in range(5): s = b[i + 1] / b[i]; p.escala[f"abdome{i + 1}"] = (s, s, 1)
    return p
def skill_gamma(t):
    """Raio Gama: puxa o ar com a cabeça recuada, a luz cresce na garganta; de 1,0 a 2,5 s cospe o feixe, com os pés fincados."""
    p = Pose(); a = K(t, (0, 0), (.7, 1), (.9, 1.05), (1.02, 0)) if t < 1.02 else 0; v = linha(t, (.92, 0), (1.04, 1), (2.5, 1), (2.9, 0)); tr = treme(t, 8) * v; i = impacto(t, 1.02, 1.0)
    p.corpo(6 * a - 4 * v + .25 * tr, 0, .3 * tr, -2 * a - 5 * v, 4 * a - 3 * v); p.peito(12 * a - 9 * v + i); p.pescoco(20 * a - 8 * v + .5 * tr, -13 * a + 9 * v - i, 0, .8 * tr, 15 * a - 2 * v); p.boca(16 * a + 46 * v + .8 * tr); p.abdome(-13 * a - 8 * v, 0, t, 0, 2 * v); p.vela(.8 * tr, -5 * a + 7 * v, t * 3, 5 * v); p.base(1 * a + 4 * v, 4 * v); p.bracos(1 * a + 7 * v, 3 * a + 3 * v, 4 * a + 2 * v, cot=22 * v)
    for l in LADOS: p.punho(l, 26 * v)
    return p.dedos(20 * a - 20 * v)
def skill_leap(t):
    """Salto Temporal: encolhe (0,4 s), atravessa o ar esticado como uma flecha (até 0,7 s) e cai agachado do outro lado."""
    p = Pose(); a = K(t, (0, 0), (.3, 1), (.38, 1), (.46, 0)) if t < .46 else 0; v = linha(t, (.38, 0), (.47, 1), (.6, 1), (.7, 0)); q = K(t, (.62, 0), (.74, 1), (.88, .8), (1.2, 0)) if t > .62 else 0
    p.corpo(-3 * a - 7 * v - 3 * q, 0, 0, -11 * a + 2 * v - 10 * q); p.peito(-6 * a - 24 * v - 12 * q); p.pescoco(-4 * a - 36 * v - 12 * q, 10 * a + 52 * v + 18 * q, 0, 0, 14 * a + 9 * q); p.boca(6 * a + 26 * v + 9 * q); p.abdome(13 * a - 7 * v + 9 * q); p.vela(0, 8 * a + 32 * v, t * 3, 4); p.bracos(1 * a + 5 * q, 1 * a + 2 * v, 5 * a + 6 * v, cot=20 * q); p.dedos(18 * a + 14 * v - 18 * q)
    for k in PERNAS: e = -1 if k[0] == "1" else 1; p.pe(k, 3 * a - 7 * v + 5 * q, 9 * v, e * (2 * a + 4 * q) + 13 * v, 14 * v)
    return p
def skill_blast(t):
    """Explosão monstruosa: por 1,5 s se encolhe e treme cada vez mais, enquanto a vela se enche de luz; então se abre inteiro."""
    p = Pose(); a = K(t, (0, 0), (.6, .8), (1.3, 1), (1.44, 1.06), (1.56, 0)) if t < 1.56 else 0; v = K(t, (1.46, 0), (1.62, 1), (1.85, .85), (2.3, 0)) if t > 1.46 else 0; tr = treme(t, 7.5) * linha(t, (.2, 0), (1.4, 1), (1.55, 0)); i = impacto(t, 1.62, .9)
    p.corpo(-3 * a + 12 * v + .5 * tr, 0, .8 * tr, -9 * a + 4 * v); p.peito(-13 * a + 18 * v); p.pescoco(-27 * a + 20 * v + tr + i, -20 * a + 9 * v, 0, 2 * tr, 14 * a); p.boca(4 * a + 40 * v); p.abdome(14 * a - 30 * v + i); p.vela(1.5 * tr, 3 * a - 9 * v, t * 3, 2 + 9 * v); p.base(-3 * a + 5 * v, -1 * a + 3 * v)
    for l in LADOS: p.mao(l, -4 * a + 15 * v, -2 * a + 13 * v, 5 * a, 44 * v); p.punho(l, -10 * a + 44 * v); p.fecha(l, 36 * a - 28 * v)
    return p
def skill_soldiers(t):
    """Chama os soldados: ergue-se inteiro, a boca para o céu, e abre os braços (1,1 s) para recebê-los."""
    p = Pose(); a = linha(t, (0, 0), (.4, 1), (.75, 0)); v = linha(t, (.5, 0), (.95, 1), (1.7, 1), (2.1, 0)); tr = treme(t, 6) * v
    p.corpo(-3 * a + 13 * v, 0, .3 * tr, -5 * a + 1.5 * v); p.peito(-7 * a + 15 * v); p.pescoco(-13 * a + 22 * v + .5 * tr, 4 * a + 11 * v, 0, 1.2 * tr, 8 * a); p.boca(33 * v + tr); p.abdome(8 * a - 4 * v + tr, 0, t * 2, .8 * v, 2 * v); p.vela(tr, -6 * v, t * 2, 5 * v); p.base(2 * v, 2 * v)
    for l in LADOS: p.mao(l, 2 * a + 13 * v, -2 * a + 15 * v, 3 * a + 1 * v, 42 * v); p.punho(l, 50 * v, -20 * v); p.fecha(l, 16 * a - 20 * v)
    return p
def skill_decree(t):
    """Decreto Real: de pé e de cabeça alta, ergue a mão e a abate apontando para os súditos (0,7 s); espera, imóvel, ser obedecido."""
    p = vivo(t, None, .5); a = linha(t, (0, 0), (.42, 1), (.56, 1), (.72, 0)); v = linha(t, (.56, 0), (.72, 1), (2.0, 1), (2.4, 0)); g = linha(t, (0, 0), (.4, 1), (2.0, 1), (2.4, 0)); i = impacto(t, .72, .8)
    p.corpo(6 * g, -5 * a + 3 * v, 0, 2 * g); p.peito(9 * g + i, -7 * a + 7 * v); p.pescoco(12 * g, -26 * g - 3 * v + i, 6 * a - 5 * v, 5 * v, 5 * g); p.boca(20 * morro(t, .5, 1.15) + 3 * g); p.abdome(-12 * g); p.vela(0, -4 * g, t, 2); p.base(1 * g, 1 * g)
    p.mao("_d", 5 * a, 21 * a, -2 * a, 30 * a); p.prende("_d", 7.5, 29 + .6 * i, -44, .96 * v); p.punho("_d", 62 * a, 10 * a); p.aponta("_d", -.05, -.12 + .06 * i, -1, v)
    for k in (1, 2, 3): c = 0 if k == 3 else 46 * (a + v); p.soma(f"dedo{k}a_d", -c); p.soma(f"dedo{k}b_d", -c)
    p.soma("dedo3b_d", 34 * (a + v)); p.mao("_e", 0, -2 * g, 6 * g); p.punho("_e", -12 * g); p.fecha("_e", 24 * g); return p
def skill_sting(t):
    """Ferrão Real: o abdome sobe em arco por cima do dorso (0,8 s) e cospe três jatos de ácido (1,0, 1,3 e 1,6 s)."""
    p = Pose(); g = K(t, (0, 0), (.25, -.12), (.8, 1), (1.85, 1), (2.6, 0)); c = sum(K(t, (o - .17, 0), (o - .05, 1), (o, -1.1), (o + .1, 0)) if o - .17 < t < o + .1 else 0 for o in (1.0, 1.3, 1.6)); q = linha(t, (.2, 0), (.8, 1), (1.85, 1), (2.5, 0))
    p.corpo(-9 * q + 1.2 * c, 0, 0, -6 * q - .8 * c, -2 * q); p.peito(-12 * q); p.pescoco(-17 * q - 2 * c, 27 * q, 0, 0, 10 * q); p.boca(11 * q); p.abdome(0, 0, t, 0, 1.5 * q); p.vela(0, 25 * q, t * 2, 2); p.base(5 * q, 5 * q); p.bracos(3 * q, -2 * q, 2 * q, cot=14 * q)
    for o, w, r in (("abdome1", -47, 1), ("abdome2", -41, -1), ("abdome3", -11, -3), ("abdome4", -27, -5), ("abdome5", -34, -8), ("ferrao1", -32, -13), ("ferrao2", -12, -8)): p.soma(o, w * g + r * c)
    return p.dedos(-12 * q)
def skill_map(t):
    """Mapa Astral: as mãos sobem de palmas para cima com os dedos tecendo os fios, e aos 1,0 s ele os estende aos filhos."""
    p = vivo(t, None, .4); a = linha(t, (0, 0), (.55, 1), (.85, 1), (1.05, 0)); v = linha(t, (.85, 0), (1.08, 1), (1.75, 1), (2.2, 0)); p.corpo(-2 * a + 7 * v, 0, 0, -2 * a + 2 * v); p.peito(-4 * a + 9 * v); p.pescoco(-16 * a + 17 * v, -13 * a + 5 * v, 0, 0, 8 * a); p.boca(3 * a + 11 * v); p.abdome(4 * a - 20 * v, 0, t, 1.0 * v, 3 * v); p.vela(0, 0, t * 1.5, 6 * v); p.base(1 * v, 1 * v)
    for l, d in (("_e", 0), ("_d", 1.6)):
        p.mao(l, -2 * a + 12 * v, 6 * a + 14 * v, 2 * a - 2 * v, 10 * a + 40 * v); p.punho(l, 72 * a + 66 * v, 10 * a - 16 * v); p.fecha(l, 6 * a - 16 * v)
        for k in (1, 2, 3): p.soma(f"dedo{k}a" + l, 17 * onda(t * 2.2, d + 1.3 * k) * (a + .5 * v)); p.soma(f"dedo{k}b" + l, 14 * onda(t * 2.2, d + 1.3 * k + .7) * (a + .5 * v))
    return p
def skill_barrier(t):
    """Barreira Primordial: crava as duas mãos no chão (0,9 s) e puxa as muralhas para cima, erguendo-se com elas."""
    p = Pose(); u = K(t, (0, 0), (.5, 1), (.72, 1.05), (.9, 0)) if t < .9 else 0; c = K(t, (.68, 0), (.9, 1), (1.1, 1.03), (1.55, 0)) if .68 < t < 1.55 else 0; v = linha(t, (1.15, 0), (1.6, 1), (1.95, 1), (2.4, 0)); i = impacto(t, .9, 1.0); tr = treme(t, 6) * linha(t, (1.0, 0), (1.2, 1), (1.6, 0))
    p.corpo(11 * u - 17 * c + 9 * v + i, 0, .5 * tr, 1.5 * u - 8 * c + 1 * v, 2 * u - 5 * c); p.peito(10 * u - 29 * c + 11 * v); p.pescoco(12 * u - 1 * c + 14 * v + tr, -10 * u + 28 * c - 4 * v, 0, 0, 6 * u + 10 * c); p.boca(14 * u + 11 * c + 20 * v); p.abdome(12 * u - 16 * c - 11 * v - 3 * i); p.vela(tr, 10 * c - 5 * v, t * 2, 3 + 3 * v); p.base(2 * u + 4 * c + 2 * v, 1 * u + 5 * c + 2 * v)
    for l in LADOS: p.mao(l, 8 * u + 10 * v, 17 * u + 15 * v, -1 * u + 0 * v, 32 * u + 36 * v); p.prende(l, 11, 6.4, -38, c * .98 if c < 1 else .98); p.punho(l, 36 * u + 58 * v); p.aponta(l, .25, -.12, -1, min(1, c)); p.fecha(l, -20 * u - 12 * c + 22 * v)
    return p
def skill_heir(t):
    """O Herdeiro: leva a mão à própria coroa, colhe dela um fio de ouro e o estende (1,1 s) ao filho escolhido, com uma reverência."""
    p = vivo(t, None, .4); a = linha(t, (0, 0), (.45, 1), (.7, 1), (1.05, 0)); v = linha(t, (.78, 0), (1.1, 1), (1.7, 1), (2.2, 0)); g = linha(t, (0, 0), (.4, 1), (1.8, 1), (2.2, 0))
    p.corpo(4 * a - 5 * v, 0, 0, 1 * a - 3 * v); p.peito(8 * a - 9 * v, 8 * a - 5 * v); p.pescoco(-22 * a - 11 * v, -34 * a - 3 * v, -12 * a, 14 * a - 6 * v, 13 * a + 3 * v); p.boca(4 * g); p.abdome(-9 * g); p.vela(0, 0, t, 2); p.base(1 * g, 2 * v); p.soma("coroa", 0, 0, -5 * a)
    p.prende("_d", 7.5, 46.5, -39, .97 * a) if a > v else p.prende("_d", 5, 24, -48, .97 * v); p.punho("_d", 96 * a, 24 * a); p.aponta("_d", -.1, .1, -1, v); p.fecha("_d", 26 * a - 4 * v, 30 * a + 10 * v); p.mao("_e", 1 * g, -2 * g, 5 * g); p.fecha("_e", 18 * g); return p
def arrive(t):
    """Vem buscar o que é seu: cai sobre os quatro pés (0,3 s), ergue-se devagar, urra e endireita a coroa. 3,2 s."""
    p = Pose(); a = K(t, (0, .3), (.3, 1), (.55, .95), (1.25, .1), (1.4, 0)) if t < 1.4 else 0; i = impacto(t, .3, 1.2); v = linha(t, (1.15, 0), (1.42, 1), (2.15, 1), (2.45, 0)); tr = treme(t, 6.5) * v; c = linha(t, (2.3, 0), (2.62, 1), (2.85, 1), (3.2, 0)); n = 1 - suave(t / .3)
    p.corpo(-5 * a + 13 * v + i, 0, .4 * tr, 14 * n - 12 * a + 1.5 * v); p.peito(-15 * a + 15 * v + 5 * c, 7 * c); p.pescoco(-22 * a + 23 * v + .6 * tr - 19 * c, 16 * a + 9 * v - 26 * c, -10 * c, 1.5 * tr + 12 * c, 10 * a + 11 * c); p.boca(9 * a + 41 * v + tr); p.abdome(15 * a - 9 * i - 14 * v); p.vela(tr, 9 * a - 8 * v, t * 3, 5 * a + 7 * v); p.base(5 * a + 3 * v, 4 * a + 2 * v); p.soma("coroa", 0, 0, 7 * linha(t, (.2, 0), (.35, 1), (2.6, 1), (2.8, 0)))
    for k in PERNAS: p.pe(k, 0, 14 * n, 0, 26 * n)
    for l in LADOS: p.mao(l, 4 * a + 14 * v, -4 * a + 12 * v, 0, 24 * a + 40 * v); p.punho(l, 24 * a + 44 * v); p.fecha(l, -18 * a - 26 * v)
    p.prende("_d", 8, 47, -39, .97 * c); p.punho("_d", 92 * c); p.fecha("_d", 16 * c); return p
def death(t):
    """Urra, os joelhos cedem um a um, a mão busca a coroa e não alcança; o pescoço desce ao chão e o abdome se enrola. 3 s."""
    p = Pose(); s = K(t, (0, 0), (.3, 1), (.6, .8), (.9, 0)) if t < .9 else 0; q = linha(t, (.65, 0), (1.25, 1)); u = morro(t, 1.0, 1.9); c = linha(t, (1.6, 0), (2.4, 1)); i = impacto(t, 1.22, .9) + impacto(t, 2.38, .9); tr = treme(t, 4) * linha(t, (.1, 0), (.3, 1), (.8, 1), (1.7, .3), (2, 0))
    p.corpo(11 * s - 2 * q, 0, 4 * q + 9 * c, -11 * q - 1.6 * c - .5 * i); p.peito(14 * s - 7 * q + 7 * u - 14 * c + .4 * tr); p.pescoco(24 * s - 18 * q * (1 - c) + 19 * u - 34 * c, 12 * s - 10 * q * (1 - c) - 7 * u + 34 * c, 15 * u + 26 * c, 2 * tr + 21 * c, 5 * u); p.boca(38 * s + 11 * q + 5 * c); p.abdome(-13 * s + 11 * q - 6 * i + 1 * c, 62 * c, ferrao=24 * c); p.vela(11 * q + 26 * c, 0, t, 3 * (1 - c)); p.soma("coroa", -4 * c, 0, 12 * q + 9 * c)
    for j, k in enumerate(("1_d", "2_e", "1_e", "2_d")): m = linha(t, (.65 + .13 * j, 0), (1.0 + .13 * j, 1)); p.pe(k, 5 * m + 3 * c, 0, (-1 if k[0] == "1" else 1) * 4 * m)
    p.bracos(8 * s, 11 * s, 0, cot=30 * s); p.prende("_d", 8.5, 40, -46, .8 * u); p.punho("_d", 80 * u); p.mao("_e", 2 * q + 3 * c, -6 * q - 1 * c, 1 * q); p.mao("_d", 2 * q + 2 * c, -6 * q, 1 * q)
    for l in LADOS: p.punho(l, -20 * q + 34 * c); p.fecha(l, -22 * s - 4 * q + 8 * c)
    return p


LISTA = dict(idle=(idle, 8, "loop"), walk=(walk, 1.6, "loop"), run=(run, .8, "loop"), climb=(climb, 1.4, "loop"), fall=(fall, .6, "loop"), land=(land, 1.2, "once"),
             dodge_left=(lambda t: desvia(t, 1), .6, "once"), dodge_right=(lambda t: desvia(t, -1), .6, "once"), dodge_back=(dodge_back, .6, "once"), dodge_forward=(dodge_forward, .6, "once"), dodge_jump=(dodge_jump, 1.2, "once"), breathless=(breathless, 3.0, "once"), stunned=(stunned, 3.0, "once"),
             attack_bite=(attack_bite, 1.1, "once"), attack_claw=(attack_claw, 1.3, "once"), attack_antler=(attack_antler, 1.4, "once"), attack_trample=(attack_trample, 1.6, "once"), attack_sweep=(attack_sweep, 1.5, "once"),
             skill_field=(skill_field, 1.4, "once"), skill_eggs=(skill_eggs, 2.8, "once"), skill_gamma=(skill_gamma, 2.9, "once"), skill_leap=(skill_leap, 1.2, "once"), skill_blast=(skill_blast, 2.3, "once"), skill_soldiers=(skill_soldiers, 2.1, "once"), skill_decree=(skill_decree, 2.4, "once"),
             skill_sting=(skill_sting, 2.6, "once"), skill_map=(skill_map, 2.2, "once"), skill_barrier=(skill_barrier, 2.4, "once"), skill_heir=(skill_heir, 2.2, "once"), arrive=(arrive, 3.2, "once"), death=(death, 3.0, "hold"))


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
