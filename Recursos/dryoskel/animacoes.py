"""
As animações do Dryoskel. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do Blockbench 5:
ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente, leva para a frente o que pende e inclina para trás o que está em pé;
y+ vira para a esquerda dele; z+ tomba para a esquerda dele. O lado esquerdo dele é -x.

É uma árvore que anda: pesado e lento para armar, com o tronco inteiro atrás de cada golpe, e a folhagem sempre chega depois. Cada pé e cada punho
tem um alvo e as juntas são resolvidas até ele (cinemática inversa). `walk` e `run` são tocados pela distância percorrida (PASSADA, em unidades do
modelo por volta), não pelo relógio. A foice fica recolhida (escala zero) em tudo que não seja o golpe dela.

Os tempos dos golpes e das habilidades são os do DryoskelEntity (20 ticks = 1 s).
"""
import copy, math
import numpy as np
from modelo import PAL, cubos, ossos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}; LADOS = ("_e", "_d"); FOICES = ("foice", "foice_raiz")
AP, DUR_P, AG, DUR_G = 11.0, .63, 17.0, .43       # meia passada (unidades) e fração da volta com o pé no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G)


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
def macio(x, lim, ini=.7):
    """`x` até perto de `lim`, chegando nele sem degrau e sem passar."""
    a = abs(x); q = lim * ini; return math.copysign(a if a < q else q + (lim - q) * math.tanh((a - q) / (lim - q)), x)
POLO = uni((.62, -.42, .66)); FLEXAO, PULSO, TORCE = 112.0, 58.0, 80.0      # para onde o cotovelo sempre aponta (fora, baixo, trás) e até onde cotovelo e punho vão
def punho(R, eixo_ante):
    """O giro da mão sobre o antebraço dentro do que um punho aguenta: dobra e torção contadas separadas."""
    a = uni(eixo_ante); b = R @ a; S = menor(a, b); g = math.degrees(math.acos(max(-1.0, min(1.0, a @ b)))); T_ = S.T @ R; u = uni(np.cross(a, (0, 0, 1) if abs(a[2]) < .8 else (1, 0, 0))); v = T_ @ u; t = math.degrees(math.atan2(np.cross(u, v) @ a, u @ v))
    # quase de costas para o antebraço não há lado certo para dobrar: a dobra some em vez de saltar de um lado para o outro
    return parte(S, macio(g, PULSO) * linha(g, (115, 1), (172, .15)) / g if g > .01 else 0) @ eixo(a, macio(t, TORCE) * linha(abs(t), (125, 1), (178, 0)))
ESP = np.diag([-1.0, 1, 1])
def lado(l, R): return R if l[-1] == "e" else ESP @ R @ ESP
def sinal(l): return -1 if l[-1] == "e" else 1
def lerp(a, b, w): return np.asarray(a, float) * (1 - w) + np.asarray(b, float) * w
def caminho(t, *ks):
    """Ponto (ou direção) em t por uma curva macia pelos pares (tempo, (x, y, z))."""
    return np.array([K(t, *((k[0], k[1][c]) for k in ks)) for c in range(3)])
def parte(R, w):
    """A fração `w` do giro `R`."""
    if w <= 0: return np.eye(3)
    if w >= 1: return R
    c = max(-1.0, min(1.0, (np.trace(R) - 1) / 2)); g = math.degrees(math.acos(c))
    if g < .01: return np.eye(3)
    if g > 179.5: v = np.linalg.eigh(R + R.T)[1][:, -1]
    else: v = np.array([R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]])
    return eixo(v, g * w)


PALMA_D, PALMA_N = PAL.R @ (0, -1, 0), PAL.R @ (1, 0, 0)       # na mão esquerda parada: para onde vão os dedos e para onde olha a palma
CANTOS = {}
for _c in cubos: CANTOS.setdefault(_c["osso"], []).append(_c["c"] - PIVO[_c["osso"]] + np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * _c["tam"] @ rot(*_c["rot"]).T)
CANTOS = {o: np.concatenate(v) for o, v in CANTOS.items()}


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `pes` e `maos`: desvio de cada pé e de cada punho; `fixa`: o punho num ponto do mundo, com o seu peso."""
    def __init__(self):
        super().__init__(); self.pes = {k: [0.0] * 6 for k in LADOS}; self.maos = {k: [0.0] * 4 for k in LADOS}; self.fixa = {k: [] for k in LADOS}; self.rumo = {k: [] for k in LADOS}; self.escala = {o: (.001,) * 3 for o in FOICES}; self.solto = 0.0
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def gira(self, osso, R): return self.soma(osso, *euler(R))
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def tronco(self, x=0, y=0, z=0): self.soma("abdome", x * .42, y * .45, z * .5); return self.soma("peito", x * .58, y * .55, z * .5)
    def cabeca(self, x=0, y=0, z=0, pesc=None): p = x * .5 if pesc is None else pesc; self.soma("pescoco", p, y * .45, z * .35); return self.soma("cabeca", x - p, y * .55, z * .65)
    def boca(self, a): return self.soma("mandibula", -a)
    def bacia(self, x=0, y=0, z=0): return self.soma("bacia", x, y, z)
    def costelas(self, a):
        for l in LADOS: self.soma("costelas" + l, 0, -sinal(l) * a)
        return self
    def coracao(self, s): self.escala["coracao"] = (1 + s, 1 + s, 1 + s * 1.4); return self
    def range(self, a):
        """A madeira range: galhos das costas, ombreiras e folhagem se abrem (a > 0) ou se recolhem."""
        for l in LADOS: s = sinal(l); self.soma("galho" + l, a * .25, 0, -s * a * .5); self.soma("ombreira" + l, 0, 0, s * a * .35); self.soma("copa" + l, 0, 0, s * a * .9); self.soma("capa" + l, -a * .5, 0, s * a * .5)
        return self
    def folhas(self, f, amp=2.0, tras=0.0, z=0.0):
        """A folhagem inteira balança com atraso; `tras` a leva para trás do corpo, `z` para o lado."""
        o = lambda a=0.0: amp * onda(f, a)
        for l, d in zip(LADOS, (0, .8)): s = sinal(l); self.soma("copa" + l, -tras * .35 + .5 * o(d + .6), s * .6 * o(d + 1), s * o(d + .3) - s * tras * .3); self.soma("capa" + l, -tras * .6 + .8 * o(d + .9), 0, s * .8 * o(d + .5)); self.soma("veu" + l, 0, 0, s * .45 * abs(o(d + .4)) + s * tras * .1)
        self.soma("cortina", -tras * .7 + .8 * o(.5), 0, z * .5); self.soma("cortina2", -tras * .6 + 1.3 * o(1.5), 0, z * .6); self.soma("cipo", tras * .4 + 1.6 * o(.7), 0, z + 1.8 * o(1.2)); self.soma("cipo2", tras * .4 + 2.2 * o(1.8), 0, z + 2.2 * o(2.3)); return self
    def pe(self, l, fora=0, dy=0, dz=0, flex=0, giro=0, dedos=0):
        """`fora` o afasta do corpo; `flex` recolhe a canela; `giro` levanta a ponta do pé; `dedos` só os artelhos."""
        for i, a in enumerate((fora * sinal(l), dy, dz, flex, giro, dedos)): self.pes[l][i] += a
        return self
    def base(self, fora=0, dz=0):
        """Afasta os pés: para os lados e um à frente do outro (`dz` > 0: o esquerdo à frente)."""
        self.pe("_e", fora, 0, -dz); return self.pe("_d", fora, 0, dz)
    def mao(self, l, fora=0, y=0, z=0, cot=0):
        """Desvio do punho junto do corpo: `fora` o afasta do meio, `cot` abre o cotovelo em volta do braço."""
        for i, a in enumerate((fora * sinal(l), y, z, cot)): self.maos[l][i] += a
        return self
    def bracos(self, *a, **k):
        for l in LADOS: self.mao(l, *a, **k)
        return self
    def prende(self, l, p, w=1.0, peito=False):
        """Leva o punho a um ponto (x = distância do meio do corpo) do mundo, ou do peito parado, com o peso `w`; o último manda mais."""
        if w > .001: self.fixa[l].append((np.array(p, float) * (sinal(l), 1, 1), w, peito))
        return self
    def gesto(self, l, t, w, *ks):
        """O punho por uma curva de pontos junto do peito: o tronco leva o braço e a mão vai por cima disso."""
        return self.prende(l, caminho(t, *ks), w, True)
    def pulso(self, l, dobra=0, torce=0, lado=0):
        """A mão a partir do antebraço, sem alvo no mundo: `dobra` para a palma (negativo levanta), `torce` vira a palma, `lado` a inclina."""
        a = uni(PIVO["mao_e"] - PIVO["ante_e"]); n = uni(PALMA_N - a * (a @ PALMA_N)); R = eixo(np.cross(a, n), dobra) @ eixo(n, lado) @ eixo(a, torce); return self.gira("mao" + l, globals()["lado"](l, R))
    def aponta(self, l, dedos, palma, w=1.0):
        """Vira a mão no mundo: para onde vão os dedos e para onde olha a palma (x+ = para fora do corpo), com o peso `w`."""
        if w > .001: self.rumo[l].append((uni(np.array(dedos, float) * (sinal(l), 1, 1)), uni(np.array(palma, float) * (sinal(l), 1, 1)), w))
        return self
    def fecha(self, l, a, polegar=None, leque=0):
        """Curva os dedos para a palma (graus por junta; negativo estica) e os abre em leque."""
        s = -sinal(l); q = a if polegar is None else polegar
        for k in (1, 2, 3): self.soma(f"dedo{k}a" + l, (2 - k) * leque, 0, s * a); self.soma(f"dedo{k}b" + l, 0, 0, s * a * .9); self.soma(f"dedo{k}c" + l, 0, 0, s * a * .7)
        self.soma("polegara" + l, leque * .7, 0, s * q * .5); self.soma("polegarb" + l, 0, 0, s * q * .6); return self.soma("polegarc" + l, 0, 0, s * q * .5)
    def dedos(self, a, polegar=None, leque=0):
        for l in LADOS: self.fecha(l, a, polegar, leque)
        return self

    def cresce(self, osso, *s): self.escala[osso] = tuple(s) if len(s) == 3 else (s[0],) * 3; return self
    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V_ = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3); return A @ rot(*v[:3]), V_ + A @ (self.tamanho(PAI[osso]) * (PIVO[osso] - base + v[3:]))
    def tamanho(self, osso): return np.ones(3) if osso is None else np.array(self.escala.get(osso, (1, 1, 1)), float) * (self.tamanho(PAI[osso]) if PAI[osso] else 1)
    def ponta_baixa(self, nomes=None):
        """A menor altura dos cantos das caixas destes ossos."""
        y = 1e9
        for o in nomes or [o for o in CANTOS if o not in FOICES and not o.startswith("fio_")]: A, V_ = self.mundo(o); y = min(y, V_[1] + (CANTOS[o] @ A[1]).min())
        return y
    def resolve(self):
        B, V_ = self.mundo("bacia"); C, VC = self.mundo("corpo")
        for l in LADOS:
            fe, cx, ca, pe = (o + l for o in ("coxa", "canela", "meta", "pe")); dx, dy, dz, flex, giro, ded = self.pes[l]; q = V_ + B @ (PIVO[fe] - PIVO["bacia"]); alvo = PIVO[pe] + (dx, dy, dz); preso = VC + C @ (alvo - PIVO["corpo"]); alvo = lerp(alvo, preso, self.solto); G = parte(C, self.solto)
            a, c1, c2 = PIVO[cx] - PIVO[fe], PIVO[ca] - PIVO[cx], PIVO[pe] - PIVO[ca]; D = eixo(np.cross(c1, c2), flex); b = c1 + D @ c2; r = a + b; e = a - r * (a @ r) / (r @ r)
            cot = menor(G @ r, alvo - q) @ G @ e; R1, R2 = dobra(q, alvo, a, b, cot); self.gira(fe, B.T @ R1); self.gira(cx, R1.T @ R2); self.gira(ca, D); self.gira(pe, (R2 @ D).T @ G @ rot(giro, 0, 0)); self.soma("dedos" + l, ded)
        T, V_ = self.mundo("peito")
        for l in LADOS:
            br, an, ma = "braco" + l, "ante" + l, "mao" + l; q = V_ + T @ (PIVO[br] - PIVO["peito"]); dx, dy, dz, gc = self.maos[l]; alvo = V_ + T @ (PIVO[ma] + (dx, dy, dz) - PIVO["peito"])
            for P, w, no in self.fixa[l]: alvo = lerp(alvo, V_ + T @ (P - PIVO["peito"]) if no else P, w)
            a, b = PIVO[an] - PIVO[br], PIVO[ma] - PIVO[an]; r = a + b; e0 = uni(a - r * (a @ r) / (r @ r)); la, lb = np.linalg.norm(a), np.linalg.norm(b); u = uni(T.T @ (alvo - q)); polo = POLO * (sinal(l), 1, 1); perp = lambda v, k: uni(v - k * (v @ k))
            r0 = uni(r); q0 = perp(polo, r0); parado = math.degrees(math.atan2(np.cross(q0, e0) @ r0, q0 @ e0)); cot = T @ eixo(u, parado * max(0.0, u @ r0) ** 2 + macio(gc, 40) * -sinal(l)) @ perp(polo, u)
            D0 = np.linalg.norm(alvo - q); Dm = math.sqrt(la * la + lb * lb + 2 * la * lb * math.cos(math.radians(FLEXAO))); D1 = Dm + math.log1p(math.exp((D0 - Dm) / 2.5)) * 2.5; alvo = q + T @ u * D1 if D0 - Dm < 12 else alvo
            R1, R2 = dobra(q, alvo, a, b, cot); self.gira(br, T.T @ R1); self.gira(an, R1.T @ R2); self.gira("ombreira" + l, parte(T.T @ R1, .2))
            for d, n, w in self.rumo[l]:
                A = self.mundo(an)[0]; M = A @ rot(*self.get(ma, [0.0] * 6)[:3]); d0, n0 = (v if l == "_e" else ESP @ v for v in (PALMA_D, PALMA_N)); M = parte(quadro(d, n) @ quadro(d0, n0).T @ M.T, w) @ M; self.setdefault(ma, [0.0] * 6)[:3] = euler(punho(A.T @ M, b))
        return self
    def apoia(self, w=1.0):
        """Sobe ou desce o corpo até o ponto mais baixo tocar o chão."""
        self.corpo(py=-copy.deepcopy(self).resolve().ponta_baixa() * w); return self


def pico(t, a, m, b, c=None):
    """0 em `a`, 1 em `m`, ainda alto até `b` e 0 em `c`, sem parar."""
    c = b if c is None else c
    if t <= a or t >= c: return 0.0
    return K(t, (a, 0), (m, 1), (c, 0)) if c == b else K(t, (a, 0), (m, 1), (b, .9), (c, 0))
def vivo(t, f=None, r=1.0):
    """Respiração lenta de árvore: o tronco enche, os galhos rangem, a folhagem balança atrasada. Parado, é a pose da imagem."""
    f = t / 5 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f, a)
    p.corpo(.3 * o(.3), 0, .7 * r * onda(f / 2), .5 * o() - .5 * r); p.tronco(1.5 * o(.2), 0, .8 * r * onda(f / 2, .5)); p.cabeca(-1.6 * o(.7), 0, -1.2 * r * onda(f / 2, .8)); p.boca(1.6 * o(1.2) + .5 * r); p.costelas(2 * o(.1)); p.coracao(r * .08 * max(0, onda(f * 5)) ** 2); p.folhas(f, 2.2 * r); p.range(1.4 * o(.4))
    for l, d in zip(LADOS, (0, .9)): p.mao(l, .5 * o(.4 + d), .6 * o(.6 + d), .8 * o(1.1 + d)); p.fecha(l, 3 * o(1.5 + d) + r)
    return p


# =================================================== parado e andando ===================================================
def idle(t):
    """Vigia sem pressa: a cabeça vira devagar e range até o ombro, prova o ar de boca aberta, uma das mãos se abre dedo a dedo e o corpo troca de perna."""
    p = vivo(t); a = K(t, (.6, 0), (1.9, 1), (2.9, .95), (4.0, 0)) if t > .6 else 0; b = K(t, (4.2, 0), (5.4, 1), (6.5, .9), (7.6, 0)) if t > 4.2 else 0; q = pico(t, 7.4, 8.4, 9.6)
    p.cabeca(-4 * a + 3 * b + 9 * q, 30 * a - 27 * b, 9 * a - 8 * b); p.tronco(3 * q, 6 * a - 5 * b, 2 * a - 2 * b); p.corpo(0, 0, -2 * a + 2 * b, -1.2 * (a + b), 0, 1.4 * a - 1.4 * b); p.boca(9 * pico(t, 1.6, 2.2, 3.1) + 16 * q); p.range(7 * q + 2 * treme(t, 2.2) * q); p.costelas(5 * q)
    for l, d in (("_e", 2.4), ("_d", 5.9)):
        g = pico(t, d, d + .7, d + 1.4, d + 2.2); p.mao(l, -3 * g, 9 * g, -9 * g, 6 * g); p.aponta(l, (-.2, -.5, -1), (-.4, .9, -.3), .55 * g)
        for k in (1, 2, 3): h = pico(t, d + .2 * k, d + .2 * k + .5, d + .2 * k + 1.2); s = sinal(l); p.soma(f"dedo{k}a" + l, 0, 0, -s * 20 * h); p.soma(f"dedo{k}b" + l, 0, 0, -s * 26 * h); p.soma(f"dedo{k}c" + l, 0, 0, -s * 22 * h)
    return p


FASE = {"_e": 0.0, "_d": .5}
def passo(f, A, d, H):
    """Onde está um pé na fase `f`: (z, altura, recolhimento da canela, inclinação do pé)."""
    f %= 1
    if f < d: u = f / d; return -A + 2 * A * u, 0.0, 0.0, 0.0
    u = (f - d) / (1 - d); m = 2 * A * (1 - d) / d; h = (2 * u ** 3 - 3 * u * u + 1) * A + (u ** 3 - 2 * u * u + u) * m + (3 * u * u - 2 * u ** 3) * -A + (u ** 3 - u * u) * m
    return h, H * math.sin(math.pi * u) ** 1.1, math.sin(math.pi * u ** .75), -math.sin(math.pi * min(1, u * 1.5)) * 1.0 + .45 * math.sin(math.pi * max(0, u * 1.6 - .6))
def anda(p, f, A, d, H, flex, giro):
    for l in LADOS: z, y, r, g = passo(f + FASE[l], A, d, H); p.pe(l, 0, y, z, flex * r, giro * g, -giro * .4 * min(0, g))
    return p
def walk(t):
    """Passada pesada: o peso cai em cada perna, os ombros rolam por cima dela e os braços compridos pendulam atrasados."""
    f = t / 1.7; p = Pose(); o = lambda a=0.0, n=1: onda(f * n, a); anda(p, f, AP, DUR_P, 7.5, 14, 22)
    p.corpo(-2 + .8 * o(1.0, 2), 5 * o(1.6), 3.2 * o(.2), 1.3 * o(.5, 2) - 2.6, 0, 1.5 * o(.2)); p.bacia(0, 2 * o(1.6), -1.5 * o(.2)); p.tronco(-6 + 1.8 * o(1.3, 2), -10 * o(1.6), -4.5 * o(.4)); p.cabeca(6 - 2.4 * o(1.8, 2), 5.5 * o(1.7), 1.6 * o(.7)); p.boca(2 + 1.5 * o(1.6, 2)); p.folhas(f * 2, 3.5, 5, 2.5 * o(.9)); p.range(1.5 + 1.8 * o(1.2, 2)); p.coracao(.05 * max(0, o(0, 2)))
    for l, a in (("_e", 0), ("_d", math.pi)): s = onda(f, 1.35 + a); p.mao(l, .8 - .8 * s, 1.8 - 1.2 * onda(f * 2, 1.2), -2.5 - 10.5 * s, 4); p.fecha(l, 5 + 7 * onda(f, .4 + a), leque=3)
    return p
def run(t):
    """Corrida: inclinado como um tronco que cai, braços puxando o ar, folhagem toda para trás."""
    f = t / .8; p = Pose(); o = lambda a=0.0, n=1: onda(f * n, a); anda(p, f, AG, DUR_G, 14, 28, 38)
    p.corpo(-13 + 2.5 * o(.5, 2), 8 * o(1.6), 4 * o(.2), 2.4 * o(.2, 2) - 6, -3, 1.4 * o(.2)); p.tronco(-15 + 3 * o(1.1, 2), -15 * o(1.6), -5 * o(.3)); p.cabeca(23 - 4 * o(1.6, 2), 8 * o(1.6), 2 * o(.5)); p.boca(9 + 5 * o(1.6, 2)); p.folhas(f * 2, 6, 24, 3 * o(.8)); p.range(-3 + 4 * o(1.0, 2)); p.costelas(3 * o(.4, 2))
    for l, a in (("_e", 0), ("_d", math.pi)): s = onda(f, 1.3 + a); p.mao(l, 3 - 2.5 * s, 17 - 5 * s, -4 - 21 * s, 14); p.fecha(l, 8 + 12 * onda(f, .4 + a), leque=9)
    return p
def fall(t):
    f = t / 1.0; p = Pose(); o = lambda a=0.0: onda(f, a); p.solto = 1; p.corpo(5 + 1.5 * o(), 0, 2 * o(.6)); p.tronco(-7 + 1.5 * o(.4)); p.cabeca(-12 + 2 * o(.9)); p.boca(10 + 2 * o(.4)); p.folhas(f * 2, 7, -26); p.range(13 + 2 * o(.7)); p.dedos(-5 + 4 * o(.4), leque=12)
    for l, d in zip(LADOS, (0, .8)): p.mao(l, 11 + o(.5 + d), 20 + 3 * o(.9 + d), -8 + 2 * o(d), 24)
    p.pe("_e", 1, 7 + o(), -6, 26, -22); p.pe("_d", 1, 3 + o(1), 4, 16, -30); return p
def land(t):
    """Cai com os joelhos dobrados e um punho no chão; o corpo assenta e a folhagem chega depois. 1,0 s."""
    p = Pose(); a = K(t, (0, .45), (.1, 1), (.34, .9), (.7, .2), (1.0, 0)); i = impacto(t, .08); h = K(t, (0, .4), (.1, 1), (.42, 1), (.75, 0)); p.corpo(-9 * a + 2 * i, 0, 0, -17 * a + 1.8 * i, 3 * a); p.tronco(-30 * a + 2 * i); p.cabeca(30 * a - 6 * i); p.boca(9 * a); p.folhas(t * 1.5, 4 * a, -14 * a + 24 * i); p.range(12 * a - 10 * i); p.base(5 * a, 5 * a)
    p.prende("_d", (15, 16, -24), h); p.aponta("_d", (-.2, -1, -.35), (-1, 0, .2), h); p.fecha("_d", 22 * h, leque=6 * h); p.mao("_e", 11 * a, 13 * a, 3 * a, 26 * a); p.fecha("_e", -4 * a, leque=12 * a); return p


# ======================================================== esquivas ======================================================
def hop_back(t):
    """Os olhos do peito veem antes: dobra os joelhos e salta para trás, de mãos à frente. 0,7 s."""
    p = Pose(); c = pico(t, 0, .08, .18); v = K(t, (.06, 0), (.2, 1), (.44, .75), (.6, 0)) if .06 < t < .6 else 0; q = pico(t, .48, .58, .7); p.solto = v
    p.corpo(9 * v - 5 * q, 0, 0, -9 * c + 5 * v - 7 * q); p.tronco(-12 * c - 9 * v - 11 * q); p.cabeca(8 * c + 2 * v + 13 * q); p.boca(8 * v); p.folhas(t * 3, 4 * v, -24 * v + 14 * q); p.range(8 * v); p.bracos(3 * v + 4 * q, 14 * v + 5 * q, -20 * v, 18 * v); p.dedos(-4 * v, leque=12 * v)
    p.pe("_e", 1, 7 * v, -10 * v - 3 * q, 24 * v, 10 * v); p.pe("_d", 1, 3 * v, -3 * v + 4 * q, 16 * v, 4 * v); return p
def side_step(t, s):
    """Desvia para um lado (`s` = 1: o esquerdo dele) deixando o tronco para trás, como um galho que cede. 0,6 s."""
    p = Pose(); a = K(t, (0, 0), (.15, 1), (.34, .7), (.6, 0)); y = morro(t, .03, .42); fora, dentro = ("_d", "_e") if s > 0 else ("_e", "_d")
    p.corpo(-4 * a, -9 * s * a, 9 * s * a, -6 * a + 5 * y); p.tronco(-7 * a, -12 * s * a, 17 * s * a); p.cabeca(8 * a, 20 * s * a, -18 * s * a); p.folhas(t * 3, 4 * a, 6 * a, -12 * s * a); p.range(6 * a); p.mao(fora, 14 * a, 13 * a, 2 * a, 24 * a); p.mao(dentro, -2 * a, 11 * a, -11 * a); p.dedos(3 * a, leque=10 * a)
    for l, d in ((dentro, .02), (fora, .1)): m = morro(t, d, d + .36); p.pe(l, (5 if l == dentro else -4) * a, 7 * m, 0, 22 * m, -14 * m)
    return p


# ================================================== golpes de corpo =====================================================
PARADO = (25, 31.1, -5.2)      # onde o punho descansa
def claw(t, l):
    """Garra: arma com a mão aberta ao lado da cabeça e a desce numa diagonal à frente do peito; quadril, tronco e braço saem nesta ordem. O impacto é aos 0,55 s. 1,1 s."""
    s = -sinal(l); o = LADOS[l == "_e"]; p = Pose(); sobe = lambda d: K(t, (0, 0), (.3 + d, 1), (.5 + d, 0)) if t < .5 + d else 0; desce = lambda d: K(t, (.36 + d, 0), (.54 + d, 1), (.72 + d, .9), (1.1, 0)) if t > .36 + d else 0
    a, b, c, m, n, q = sobe(0), sobe(.03), sobe(.05), desce(0), desce(.03), desce(.05)
    p.corpo(3 * a - 6 * m, s * (-8 * a + 9 * m), 0, -3 * a - 6 * m, 3 * a - 6 * m); p.tronco(5 * b - 15 * n, s * (-15 * b + 16 * n), s * (-3 * b + 4 * n)); p.cabeca(-6 * c + 17 * q, s * (20 * c - 21 * q), s * 3 * c); p.boca(6 * a + 13 * q)
    p.gesto(l, t, linha(t, (.02, 0), (.16, 1), (.86, 1), (1.1, 0)), (0, PARADO), (.18, (33, 52, -24)), (.36, (39, 95, -10)), (.46, (37, 91, -24)), (.55, (19, 60, -40)), (.63, (2, 42, -35)), (.76, (-2, 34, -28)), (.92, (14, 31, -19)), (1.1, PARADO))
    e = linha(t, (.1, 0), (.36, 1), (.46, .9), (.6, 0)); f = linha(t, (.46, 0), (.6, 1), (.8, .7), (1.05, 0)); p.pulso(l, -26 * e + 14 * f, 22 * e - 10 * f); p.fecha(l, -4 * e + 20 * f, 6 * f, 12 * e + 6 * f)
    p.mao(o, 4 * a + 5 * n, 4 * a + 7 * n, -5 * a + 7 * n, 8 * n); p.fecha(o, 7 * n, leque=5); p.folhas(t * 2, 3 * n, 7 * n, s * (8 * b - 11 * q)); p.range(8 * b - 3 * n); g = morro(t, .28, .55); p.pe(l, 2 * m, 6 * g, -10 * m, 14 * g, 6 * g); p.pe(o, 1 * m, 0, 4 * m); return p
def attack_slam(t):
    """As duas mãos: sobem pela frente até acima dos galhos, o corpo se estica e desaba com as palmas no chão aos 0,8 s. 1,6 s."""
    p = Pose(); a = K(t, (0, 0), (.48, 1), (.6, 1), (.78, 0)) if t < .78 else 0; m = K(t, (.62, 0), (.8, 1), (1.1, .94), (1.6, 0)) if t > .62 else 0; i = impacto(t, .8, 1.0); w = linha(t, (.02, 0), (.16, 1), (1.34, 1), (1.6, 0)); c = linha(t, (.66, 0), (.8, 1), (1.12, 1), (1.36, 0))
    for l in LADOS:
        p.gesto(l, t, w, (0, PARADO), (.18, (31, 50, -28)), (.36, (27, 90, -27)), (.54, (17, 114, -9)), (.66, (16, 108, -25)), (.8, (17, 62, -42)), (1.12, (18, 58, -38)), (1.38, (25, 38, -18)), (1.6, PARADO)); p.prende(l, (16, 11.5, -43), c); p.pulso(l, -24 * linha(t, (.2, 0), (.5, 1), (.66, .8), (.76, 0)), 10 * a); p.aponta(l, (.12, -.12, -1), (0, -1, .1), c); p.fecha(l, 4 * a - 3 * c, leque=13 * linha(t, (.1, 0), (.4, 1), (1.2, 1), (1.5, 0)))
    p.corpo(5 * a - 12 * m, 0, 0, 2.5 * a - 14 * m + 1.5 * i, 4 * a - 7 * m); p.tronco(12 * a - 32 * m + 3 * i); p.cabeca(-2 * a + 31 * m - 5 * i); p.boca(14 * a + 18 * m); p.costelas(8 * a); p.folhas(t * 2, 4 * m, -12 * a + 22 * i); p.range(14 * a - 6 * m); p.base(2 * a + 5 * m, 5 * m); p.pe("_e", 0, 5 * morro(t, .55, .8), 0, 12 * morro(t, .55, .8)); return p
def attack_back(t):
    """Varrida para trás: recolhe o braço direito diante do peito, olha por cima do ombro, recua o pé e abre o braço num arco largo até as costas; o impacto é aos 0,6 s. 1,3 s."""
    p = Pose(); a = K(t, (0, 0), (.34, 1), (.54, 0)) if t < .54 else 0; m = K(t, (.32, 0), (.58, 1), (.8, .95), (1.3, 0)) if t > .32 else 0; n = K(t, (.38, 0), (.64, 1), (.82, .95), (1.3, 0)) if t > .38 else 0; w = linha(t, (.02, 0), (.16, 1), (1.05, 1), (1.3, 0))
    p.gesto("_d", t, w, (0, PARADO), (.16, (19, 42, -26)), (.34, (4, 57, -31)), (.47, (30, 56, -37)), (.6, (54, 58, -10)), (.7, (52, 54, 10)), (.84, (47, 50, 15)), (1.08, (33, 37, 3)), (1.3, PARADO)); p.pulso("_d", 16 * a - 20 * n, 0); p.fecha("_d", 10 * a - 2 * n, leque=5 * a + 13 * n)
    p.corpo(-3 * a - 3 * m, 7 * a - 24 * m, 0, -4 * a - 7 * m); p.tronco(-5 * a - 7 * n, 14 * a - 30 * n, 4 * n); p.cabeca(5 * a + 7 * n, -14 * a - 34 * m, 4 * n); p.boca(5 * a + 14 * n); p.mao("_e", 5 * n, 5 * n + 2 * a, -7 * n, 8 * n); p.fecha("_e", 7, leque=6 * n); p.folhas(t * 2, 4 * n, 0, -9 * a + 15 * n); p.range(6 * a + 7 * n); g = morro(t, .3, .56); p.pe("_d", 4 * m, 5 * g, 11 * m, 14 * g); p.pe("_e", 3 * m, 0, -3 * m); return p


def clear(t, l):
    """Tapa que abre caminho sem parar de andar: o braço sai do passo, sobe aberto ao lado do ombro e varre a parede à frente do peito. O jogo só usa o tronco e
    esse braço, por cima da passada; o impacto é aos 0,2 s. 0,5 s."""
    s = -sinal(l); p = Pose(); a = K(t, (0, 0), (.1, 1), (.2, 0)) if t < .2 else 0; m = K(t, (.08, 0), (.22, 1), (.32, .85), (.5, 0)) if t > .08 else 0
    p.tronco(3 * a - 9 * m, s * (-11 * a + 13 * m), s * 3 * m); p.cabeca(9 * m, s * (9 * a - 11 * m)); p.boca(10 * m); p.folhas(t * 2, 3 * m, 5 * m, -8 * s * m); p.range(5 * a)
    p.gesto(l, t, 1, (0, PARADO), (.06, (36, 48, -16)), (.12, (37, 68, -25)), (.2, (20, 60, -42)), (.27, (3, 49, -38)), (.36, (4, 39, -27)), (.5, PARADO)); p.pulso(l, -18 * a + 10 * m, 14 * a - 8 * m); p.fecha(l, -4 * a + 12 * m, leque=11 * a + 7 * m); return p


# ====================================================== habilidades =====================================================
def skill_vines(t):
    """Cipó Selvagem: ergue a mão direita e a crava no chão (0,7 s); os cipós correm por baixo da terra enquanto ela pulsa, e ele a arranca (1,9 s). 2,4 s."""
    p = Pose(); a = K(t, (0, 0), (.42, 1), (.7, 0)) if t < .7 else 0; m = K(t, (.5, 0), (.72, 1), (1.8, 1), (2.1, .25), (2.4, 0)) if t > .5 else 0; i = impacto(t, .7, .9); tr = treme(t, 6) * linha(t, (.75, 0), (.9, 1), (1.7, 1), (1.85, 0)); w = linha(t, (.02, 0), (.16, 1), (2.1, 1), (2.4, 0)); c = linha(t, (.56, 0), (.7, 1), (1.84, 1), (2.06, 0))
    p.gesto("_d", t, w, (0, PARADO), (.17, (32, 52, -26)), (.38, (34, 97, -12)), (.54, (27, 92, -31)), (.7, (18, 50, -38)), (1.84, (18, 48, -34)), (2.1, (24, 36, -18)), (2.4, PARADO)); p.prende("_d", (17, 16.5 + .5 * tr, -33), c); e = linha(t, (.12, 0), (.4, 1), (.52, .9), (.64, 0)); p.pulso("_d", -24 * e, 16 * e); p.aponta("_d", (.05, -1, -.3), (-.9, 0, -.4), c); p.fecha("_d", 6 * c, leque=14 * max(e, c))
    p.corpo(3 * a - 11 * m, -6 * a + 7 * m, 0, -16 * m + i + .2 * tr, 3 * a - 3 * m); p.tronco(6 * a - 27 * m + .5 * tr, -12 * a + 14 * m, -3 * a + 4 * m); p.cabeca(-3 * a + 29 * m, 14 * a - 17 * m, .7 * tr); p.boca(7 * a + 12 * m); p.coracao(.14 * m * max(0, onda(t * 2.4))); p.mao("_e", 6 * m + 2 * a, 17 * m, -6 * m, 6 * m); p.fecha("_e", 8 * m, leque=6); p.folhas(t * 1.6, 3 + 2 * m, -6 * m + 14 * i); p.range(9 * a + 6 * m + 1.5 * tr); p.base(4 * m, -5 * m); return p
def pendura(p, w=1.0):
    """Pendurado pela mão direita, com a corda entre os dedos."""
    p.prende("_d", (10, 119, -5), w, True); p.aponta("_d", (-.1, 1, -.15), (-1, 0, -.2), w); p.fecha("_d", 30 * w, leque=0); return p
def swing_throw(t):
    """Lança o cipó da palma direita para o alto, com o braço subindo pela frente (0,35 s), e se encolhe para ser puxado. 0,6 s."""
    p = Pose(); a = pico(t, 0, .16, .34); m = linha(t, (.12, 0), (.36, 1)); q = linha(t, (.36, 0), (.6, 1)); w = linha(t, (.01, 0), (.1, 1)); f = linha(t, (.24, 0), (.36, 1)); p.gesto("_d", t, w * (1 - f), (0, PARADO), (.1, (28, 38, -26)), (.2, (26, 74, -40)), (.28, (17, 106, -25)), (.36, (10, 119, -5))); p.pulso("_d", -18 * a * (1 - f)); pendura(p, f); p.corpo(-3 * a + 5 * m, -6 * a + 5 * m, 0, -6 * a - 3 * m + 5 * q); p.tronco(-9 * a + 12 * m, -10 * a + 8 * m, 6 * m); p.cabeca(16 * a + 14 * m); p.boca(8 * m); p.folhas(t * 3, 4, 10 * m); p.range(8 * m); p.mao("_e", 6 * m, 6 * m, -8 * m); p.dedos(4 * a, leque=8); p.base(2 * a, 4 * a); p.solto = q; p.pe("_e", 0, 3 * q, -5 * q, 20 * q, -16 * q); p.pe("_d", 0, 1 * q, 3 * q, 10 * q, -22 * q); return p
def swing(t):
    """No balanço (o corpo inteiro é inclinado pela entidade): o peso puxa o braço, as pernas atrasam."""
    f = t / 1.6; o = lambda a=0.0: onda(f, a); p = pendura(Pose()); p.solto = 1; p.corpo(4 + 2 * o(), 5 * o(.5), 2 * o(.3), 2); p.tronco(9 + 2 * o(.4), 6 * o(.7), 7); p.cabeca(4 + 2 * o(.9), -8 * o(.6)); p.boca(9 + 3 * o(1)); p.folhas(f * 2, 6, 22); p.range(4 + 3 * o(1.1)); p.mao("_e", 10 + 2 * o(.6), 14 + 3 * o(1), -10 + 3 * o(.2), 18); p.fecha("_e", 2, leque=13); p.pe("_e", 0, 4 + 2 * o(1.2), -7 + 3 * o(1), 24, -18); p.pe("_d", 0, 1 + 2 * o(.7), 4 + 3 * o(.5), 14, -26); return p
def swing_kick(t):
    """Solta a corda e desce com os dois pés à frente. 0,5 s, e segura."""
    m = linha(t, (0, 0), (.3, 1)); p = swing(0) if m < 1 else Pose(); q = Pose(); p = pendura(Pose(), 1 - m); p.solto = 1; tr = treme(t, 6) * m; p.corpo(4 + 34 * m, 0, 0, 2); p.tronco(9 - 26 * m, 0, 7 * (1 - m)); p.cabeca(4 - 20 * m, 0, .6 * tr); p.boca(9 + 15 * m); p.folhas(t * 4, 7, 22 - 44 * m); p.range(4 + 10 * m)
    for l, z in zip(LADOS, (0, 2)): p.pe(l, 1 * m, 16 * m + z * m + 2 * (1 - m), -27 * m, 8 * (1 - m), 38 * m - 18 * (1 - m)); p.mao(l, 13 * m, 27 * m, 9 * m, 24 * m); p.fecha(l, 2, leque=13)
    return p
def skill_absorb(t):
    """Absorção Massiva: finca os pés (0,6 s), abre os braços baixos com as palmas para a terra e bebe a mata em goles que sobem das pernas ao coração; no fim se ergue maior (4,2 s). 5,0 s."""
    p = Pose(); q = linha(t, (0, 0), (.6, 1), (3.9, 1), (4.15, 0)); e = K(t, (3.9, 0), (4.25, 1), (4.5, .9), (5.0, 0)) if t > 3.9 else 0; g = lambda a: q * max(0, onda(t / .8, a)) ** 1.5; tr = treme(t, 5) * q; i = impacto(t, .55, .7); w = linha(t, (.05, 0), (.6, 1), (4.6, 1), (5.0, 0))
    for l, d in zip(LADOS, (0, .4)): p.prende(l, caminho(t, (.05, (25, 34, -5)), (.6, (36, 34, -16)), (3.9, (37, 37, -14)), (4.25, (36, 60, -16)), (4.9, (27, 38, -6))) + (0, 3 * g(1.5 + d), 0), w); p.aponta(l, caminho(t, (.1, (0, -1, 0)), (.6, (.6, -.35, -.7)), (3.9, (.6, -.3, -.7)), (4.25, (.7, .5, -.5)), (4.9, (0, -1, -.2))), caminho(t, (.1, (-1, 0, 0)), (.6, (0, -1, 0)), (3.9, (0, -1, 0)), (4.25, (-.4, .6, -.6)), (4.9, (-1, 0, 0))), w); p.fecha(l, 10 * g(2) - 6 * e, leque=15 * w)
    p.corpo(-3 * q + 5 * e, 0, .3 * tr, -13 * q + 3 * g(.4) + 1.5 * e + i); p.tronco(-15 * q + 7 * g(1.2) + 15 * e); p.cabeca(4 * q + 11 * g(2.0) + 9 * e, 0, .8 * tr); p.boca(9 * q + 9 * g(2.2) + 20 * e); p.costelas(3 * q + 8 * g(1.6) + 12 * e); p.coracao(.05 * q + .22 * g(1.8) + .3 * e); p.folhas(t * 1.3, 3, -5 * q); p.range(3 * q + 7 * g(1.9) + 19 * e + .8 * tr); p.base(7 * q + 3 * e, 0); return p
def skill_summon(t):
    """Lutem Por Mim: bate um pé (0,5 s), ergue as duas mãos em garra como se puxasse raízes da terra e urra (1,2 s). 2,2 s."""
    p = Pose(); a = pico(t, 0, .32, .56); q = K(t, (.42, 0), (.62, 1), (.8, 1), (1.15, 0)) if t < 1.15 else 0; m = K(t, (.85, 0), (1.2, 1), (1.7, .95), (2.2, 0)) if t > .85 else 0; tr = treme(t, 7) * m; w = linha(t, (.3, 0), (.6, 1), (1.75, 1), (2.15, 0)); i = impacto(t, .5, .8)
    for l, d in zip(LADOS, (0, .5)): p.prende(l, caminho(t, (.3, (25, 34, -5)), (.65, (27, 24, -24)), (.85, (27, 24, -24)), (1.2, (30, 79, -24)), (1.7, (31, 81, -22)), (2.15, (25, 36, -6))) + (0, .4 * tr, 0), w); p.aponta(l, caminho(t, (.3, (0, -1, 0)), (.65, (0, -.7, -.7)), (.9, (0, -.3, -1)), (1.2, (.2, 1, -.35)), (1.7, (.3, 1, -.3)), (2.15, (.3, 1, -.3))), caminho(t, (.3, (-1, 0, 0)), (.65, (-.2, .7, -.7)), (1.2, (-.5, .3, .8)), (1.7, (-.5, .3, .8))), w * linha(t, (1.66, 1), (2.05, 0))); p.fecha(l, 18 * w + 5 * m, leque=14 * w)
    p.corpo(3 * a - 7 * q + 5 * m, 0, 4 * a, -12 * q + 1 * m + i, 1.5 * m, 2 * a); p.tronco(-27 * q + 15 * m + .4 * tr); p.cabeca(20 * q + 17 * m, 0, tr); p.boca(5 * q + 32 * m); p.costelas(10 * m); p.coracao(.2 * m); p.folhas(t * 2, 3 + 2 * m, -8 * m + 14 * i); p.range(17 * m + tr); p.pe("_d", 3 * (q + m), 12 * a, -6 * a, 20 * a, 8 * a); p.pe("_e", 3 * (q + m)); return p
def skill_jet(t):
    """Jato de Veneno: junta o veneno entre as mãos no peito e, dos 0,75 aos 3,25 s, empurra as palmas. 3,6 s."""
    p = Pose(); a = K(t, (0, 0), (.48, 1), (.64, 1), (.77, 0)) if t < .77 else 0; m = linha(t, (.62, 0), (.77, 1), (3.22, 1), (3.55, 0)); i = impacto(t, .76, 1.0); tr = treme(t, 8) * m; q = linha(t, (0, 0), (.35, 1), (3.2, 1), (3.58, 0))
    p.corpo(5 * a - 7 * m + .2 * tr, 0, .25 * tr, -4 * a - 8 * m, 4 * a - 2 * m); p.tronco(4 * a - 9 * m + 2.5 * i + .3 * tr); p.cabeca(-6 * a + 14 * m, 0, .7 * tr); p.boca(4 * a + 16 * m + .8 * tr); p.costelas(9 * a + 4 * m); p.coracao(.15 * a + .16 * m * max(0, onda(t * 2.6))); p.folhas(t * 2.5, 3 + 3 * m, 15 * m); p.range(9 * a + tr); p.base(2 * a + 5 * m, 8 * m)
    for l, d in zip(LADOS, (0, .7)): rec = .9 * onda(t * 5, d) * m + 4 * i; p.prende(l, caminho(t, (0, (25, 34, -5)), (.48, (9, 60, -25)), (.64, (9, 61, -22)), (.77, (14, 60, -46)), (3.2, (14, 60, -46)), (3.55, (22, 38, -12))) + (0, .3 * tr, rec), q); p.aponta(l, caminho(t, (0, (0, -1, -.2)), (.48, (-.1, .5, -.9)), (.77, (.35, 1, -.15)), (3.2, (.35, 1, -.15)), (3.55, (0, -1, -.4))), caminho(t, (0, (-1, 0, 0)), (.48, (-1, 0, 0)), (.77, (0, .1, -1)), (3.2, (0, .1, -1)), (3.55, (-1, 0, 0))), q); p.fecha(l, 14 * a - 6 * m, leque=8 * a + 14 * m)
    return p
CEIFADAS = (1.3, 2.3, 3.3); CEIFA = .35      # quando cada varrida da Colheita começa e quanto dura
def skill_scythe(t):
    """Colheita: a madeira irrompe do antebraço direito (0,1 a 0,65 s) e ele ceifa três vezes rente ao chão, sempre da direita para a esquerda dele (1,3, 2,3 e 3,3 s, 0,35 s cada); entre uma e outra leva a foice de volta por cima. Depois ela murcha. 4,5 s."""
    p = Pose(); s = K(t, (.1, 0), (.42, .85), (.65, 1.06), (.78, 1)) if t < .8 else linha(t, (3.95, 1), (4.3, 0)); h = max(.001, s); p.cresce("foice", h); p.cresce("foice_raiz", h)
    q = 0.0
    for c in CEIFADAS:
        if t >= c: u = min(1, (t - c) / CEIFA); q = u * u * (3 - 2 * u) if t < c + CEIFA + .1 or c == CEIFADAS[-1] else 1 - suave((t - c - CEIFA - .1) / .4)
    volta = max(morro(t, c + CEIFA + .1, c + CEIFA + .5) for c in CEIFADAS[:2]); w = linha(t, (.05, 0), (.4, 1), (3.95, 1), (4.45, 0)); arma = linha(t, (.55, 0), (1.05, 1)); fim = linha(t, (3.75, 1), (4.5, 0)); a = arma * (1 - q) * fim; m = arma * q * fim; g = pico(t, 0, .4, .7, .98); tr = treme(t, 7) * g; v = t - 1.3 if t < 1.3 else 0; recuo = .05 * morro(t % 1, .1, .3) * (1.05 < t < 3.3)
    x = q * .37 - recuo; arco = ((-.05, (47, 14, 20)), (0, (48, 13, 18)), (.09, (50, 12, -8)), (.18, (34, 13, -39)), (.27, (5, 14, -49)), (.37, (-17, 16, -43)), (.6, (-18, 17, -40)))
    onde = caminho(t, (.05, (24, 38, -6)), (.42, (20, 58, -30)), (.6, (21, 58, -29)), (1.0, (47, 14, 20))) if t < 1.0 else caminho(x, *arco); onde = lerp(PARADO, onde, linha(t, (3.7, 1), (4.35, 0))) if t > 3.7 else onde
    p.prende("_d", onde + np.array((4, 34, -6)) * volta, w)
    mira = ((-.05, (.75, -.08, .65)), (0, (.75, -.06, .65)), (.09, (1, -.04, -.1)), (.18, (.55, -.04, -.85)), (.27, (-.25, -.04, -1)), (.37, (-1, -.04, -.3)), (.6, (-1, -.05, -.2)))
    p.aponta("_d", caminho(t, (.05, (0, -1, 0)), (.42, (-.2, .4, -1)), (.6, (-.2, .4, -1)), (1.0, (.75, -.08, .65))) if t < 1.0 else caminho(x, *mira), caminho(t, (.05, (-1, 0, 0)), (.42, (-1, 0, .2)), (.6, (-1, 0, .2)), (1.0, (0, -1, 0))) + (0, 0, .001), w * linha(t, (3.8, 1), (4.2, 0))); p.fecha("_d", 30 * w)
    p.corpo(-4 * a - 6 * m, -18 * a + 20 * m, 0, -2 * g - 16 * a - 17 * m + 5 * volta, 2 * a - 3 * m); p.tronco(5 * g - 17 * a - 20 * m + 9 * volta + .5 * tr, 6 * g - 24 * a + 25 * m, -3 * a + 4 * m); p.cabeca(-5 * g + 18 * a + 24 * m - 5 * volta, -9 * g + 34 * a - 34 * m, .6 * tr); p.boca(12 * g + 6 * a + 20 * m); p.mao("_e", 5 * a + 6 * m, 14 * a + 13 * m, -8 * a + 6 * m, 6 * (a + m)); p.fecha("_e", 8, leque=10 * (a + m)); p.folhas(t * 2, 3 + 3 * m, 8 * a, 14 * a - 18 * m); p.range(10 * g + 5 * m + 6 * volta + tr); u = min(1, a + m); p.base(7 * u, 5 * a - 7 * m)
    for c in CEIFADAS: k = morro(t, c + .02, c + CEIFA); p.pe("_d", 0, 5 * k, 0, 12 * k)
    return p
def rest(t):
    """Descanso: larga o peso, apoia as mãos nos joelhos e arfa três vezes de coração à mostra; no fim se endireita. 3,0 s."""
    p = Pose(); q = linha(t, (0, 0), (.45, 1), (2.6, 1), (3.0, 0)); f = (t - .45) / .72; ar = q * onda(f); ex = q * onda(f, .7); w = linha(t, (.1, 0), (.45, 1), (2.55, 1), (2.9, 0)); i = impacto(t, .42, .6)
    p.corpo(-5 * q, 0, 1.2 * q * onda(t / 3), -11 * q + 1.3 * ar + i, 4 * q); p.tronco(-24 * q + 5 * ar + i, 0, 1.5 * q * onda(t / 3, .5)); p.cabeca(1 * q + 6 * ex, 5 * q * onda(t / 3, 1), -7 * q); p.boca(17 * q + 7 * ex); p.costelas(13 * q + 6 * ar); p.coracao(.16 * q + .14 * q * max(0, onda(t * 1.9))); p.folhas(t * 1.2, 3, -9 * q); p.range(-7 * q + 5 * ar); p.base(6 * q, 3 * q)
    for l, d in zip(LADOS, (0, .3)): p.prende(l, (20, 33 + .7 * q * onda(f, d), -20), w); p.aponta(l, (-.1, -.9, -.6), (-.8, -.3, .4), w); p.fecha(l, 15 * w, leque=6 * w); p.mao(l, 0, 0, 0, 20 * q)
    return p
def skill_maw(t):
    """Boca da Selva: junta os punhos, abre as duas mãos como mandíbulas à frente do peito (uma por cima, outra por baixo) enquanto a planta cresce sob a presa, e as fecha com ela aos 2,0 s. 2,6 s."""
    p = Pose(); a = K(t, (0, 0), (.5, 1), (1.0, .55), (1.9, 1.05), (2.0, 0)) if t < 2.0 else 0; m = K(t, (1.88, 0), (2.0, 1), (2.25, .9), (2.6, 0)) if t > 1.88 else 0; i = impacto(t, 2.0, 1.0); tr = treme(t, 6) * linha(t, (.4, 0), (1.8, 1), (1.98, 1), (2.05, 0)); w = linha(t, (.05, 0), (.4, 1), (2.25, 1), (2.6, 0)); ab = linha(t, (.15, 0), (.6, .55), (1.85, 1)) * (t < 1.88) + (0 if t < 1.88 else linha(t, (1.88, 1), (2.0, 0)))
    for l, s in (("_d", 1), ("_e", -1)):
        p.prende(l, (3 + 3 * ab, 58 + s * (6 + 21 * ab) + .5 * tr, -37 - 4 * m), w, True); p.aponta(l, (-.35, s * .35 * ab, -1), (0, -s, -.15), w); p.fecha(l, 20 + 14 * m - 6 * ab, leque=12 * ab)
    p.corpo(4 * a - 9 * m, 0, 0, -4 * a - 8 * m + 1.5 * i, 4 * a - 5 * m); p.tronco(5 * a - 17 * m + 2 * i + .3 * tr); p.cabeca(-5 * a + 21 * m, 0, .6 * tr); p.boca(24 * ab * w - 3 * m); p.costelas(8 * a); p.coracao(.12 * a); p.folhas(t * 2, 3 + 2 * m, -7 * a + 13 * i); p.range(9 * a + tr - 8 * i); p.base(5 * w, 4 * w); return p
PISADAS = (.7, 1.5, 2.3)      # quando cada fileira de raízes sai
def skill_roots(t):
    """Raízes Famintas: bate um pé, o outro e o primeiro de novo (0,7, 1,5 e 2,3 s), e a cada pisada empurra o chão para a frente com a mão do mesmo lado: uma fileira de raízes sai dali. 3,1 s."""
    p = Pose(); q = linha(t, (0, 0), (.4, 1), (2.6, 1), (3.1, 0)); p.corpo(-3 * q, 0, 0, -7 * q); p.tronco(-9 * q); p.cabeca(11 * q); p.boca(7 * q); p.base(5 * q, 0)
    for n, c in enumerate(PISADAS):
        l = LADOS[(n + 1) % 2]; s = -sinal(l); a = pico(t, c - .58, c - .16, c); m = K(t, (c - .1, 0), (c + .04, 1), (c + .25, .85), (c + .62, 0)) if t > c - .1 else 0; i = impacto(t, c, .9); w = linha(t, (c - .55, 0), (c - .3, 1), (c + .22, 1), (c + .6, 0))
        p.pe(l, 1 * a, 14 * a, -7 * a - 6 * m, 24 * a, 9 * a); p.corpo(4 * a - 5 * m, s * (-6 * a + 7 * m), s * 4 * a, 2 * a - 4 * m + i, 2 * a - 3 * m); p.tronco(4 * a - 11 * m + i, s * (-9 * a + 12 * m), 0); p.cabeca(-3 * a + 12 * m, s * (9 * a - 12 * m)); p.boca(12 * m); p.folhas(t * 2, 2 * m, 12 * i); p.range(5 * a + 4 * i)
        p.gesto(l, t, w, (c - .55, PARADO), (c - .3, (31, 47, -20)), (c - .12, (27, 53, -26)), (c + .02, (14, 47, -45)), (c + .22, (12, 48, -46)), (c + .58, PARADO)); p.pulso(l, -34 * m, 0); p.fecha(l, 6 * a - 2 * m, leque=13 * max(a, m))
    return p
def skill_noose(t):
    """Laço: gira o cipó por cima da cabeça com a mão direita (até 0,6 s), lança-o no chão (0,7 s), espera abaixado e, quando o laço se fecha (2,2 s), puxa tudo para o alto. 3,0 s."""
    p = Pose(); r = linha(t, (.05, 0), (.25, 1), (.5, 1), (.62, 0)); g = 2 * math.pi * 2.6 * t; m = K(t, (.52, 0), (.72, 1), (1.1, .8), (2.02, .85), (2.2, 0)) if .52 < t < 2.2 else 0; u = K(t, (2.05, 0), (2.28, 1), (2.6, .9), (3.0, 0)) if t > 2.05 else 0; i = impacto(t, 2.24, .8); w = linha(t, (.02, 0), (.2, 1), (2.6, 1), (3.0, 0)); tr = treme(t, 6) * linha(t, (1.4, 0), (2.0, 1), (2.15, 0))
    onde = caminho(t, (0, PARADO), (.2, (20, 104, -10)), (.5, (20, 108, -12)), (.72, (8, 44, -47)), (1.0, (10, 34, -43)), (2.02, (11, 32, -40)), (2.28, (22, 100, -12)), (2.6, (23, 98, -10)), (3.0, PARADO)); p.prende("_d", onde + np.array((6 * math.cos(g), 0, 6 * math.sin(g))) * r, w, True); p.pulso("_d", -14 * r + 12 * m, 0); p.fecha("_d", 26 * linha(t, (0, 0), (.15, 1), (.62, 1), (.72, 0), (.95, .9), (2.6, 1), (3.0, 0)), leque=6 * m)
    p.corpo(3 * r - 8 * m + 4 * u, -9 * r + 8 * m - 6 * u, 0, -3 * r - 9 * m + 2 * u + i, 3 * r - 4 * m + 3 * u); p.tronco(7 * r - 19 * m + 11 * u + .4 * tr, -10 * r + 12 * m - 9 * u, -3 * r); p.cabeca(-6 * r + 22 * m - 3 * u, 11 * r - 9 * m + 9 * u); p.boca(8 * r + 6 * m + 21 * u); p.mao("_e", 6 * r + 5 * m + 6 * u, 10 * r + 9 * m + 7 * u, -9 * r + 3 * m, 9); p.fecha("_e", 8, leque=8); p.folhas(t * 2.4, 3 + 2 * u, 6 * r - 13 * u, 6 * onda(2.6 * t) * r); p.range(6 * r + 9 * u + tr); k = morro(t, .45, .72); p.pe("_e", 3 * m, 6 * k, -8 * m, 14 * k); p.pe("_d", 3 * m, 0, 4 * m); return p
BOTES = (3.5, 5.75, 8.0)      # quando a fera se arma para cada bote
def skill_hunt(t):
    """A Caçada: agacha-se, ergue as palmas e o mato sobe com elas (até 1,5 s); então espreita por cima dele, virando a cabeça de um lado para o outro, e solta a fera com um gesto a cada bote (3,5, 5,75 e 8,0 s). 9,5 s."""
    p = Pose(); q = linha(t, (0, 0), (.6, 1), (8.9, 1), (9.5, 0)); e = K(t, (.5, 0), (1.5, 1), (2.0, .8), (2.6, 0)) if t > .5 else 0; o = lambda f, a=0.0: q * onda(t / f, a); n = linha(t, (1.8, 0), (2.6, 1), (8.8, 1), (9.4, 0)); w = linha(t, (.1, 0), (.6, 1), (8.9, 1), (9.4, 0)); tr = treme(t, 5) * e
    p.corpo(-6 * q + 4 * e, 5 * o(3.8) * n, 1.5 * o(3.8, 1) * n, -13 * q + 7 * e + .8 * o(1.9), 2 * q, 2 * o(3.8) * n); p.tronco(-15 * q + 12 * e + 2 * o(1.9, .4), 9 * o(3.8, .3) * n, .4 * tr); p.cabeca(16 * q + 6 * e - 2 * o(1.9, .8), 24 * o(3.8, .7) * n, 5 * o(3.8, 1.2) * n); p.boca(6 * q + 14 * e + 3 * o(1.9, 1)); p.costelas(4 * q + 7 * e); p.coracao(.08 * q + .1 * e); p.folhas(t, 3, -7 * q + 9 * e); p.range(5 * q + 12 * e + tr); p.base(8 * q, 5 * q)
    for l, d in zip(LADOS, (0, 1.1)):
        p.prende(l, caminho(t, (.1, (25, 34, -5)), (.6, (31, 17, -20)), (1.5, (33, 66, -24)), (2.0, (34, 62, -24)), (2.8, (34, 32, -22))) + np.array((2 * onda(t / 2.4, d), 2 * onda(t / 1.9, d), 5 * onda(t / 2.4, 1.5 + d))) * n, w); p.aponta(l, caminho(t, (.1, (0, -1, -.2)), (.6, (.2, -.5, -1)), (1.5, (.4, .3, -1)), (2.8, (.35, -.2, -1))), caminho(t, (.1, (-1, 0, 0)), (.6, (0, 1, -.2)), (1.6, (0, 1, -.2)), (2.8, (0, -1, 0))), w * .9); p.fecha(l, 4 * w + 3 * onda(t / 2.4, d) * n, leque=13 * w)
    for k, c in enumerate(BOTES):
        l = LADOS[(k + 1) % 2]; s = -sinal(l); a = pico(t, c - .15, c + .45, c + .68); m = K(t, (c + .55, 0), (c + .74, 1), (c + 1.0, .8), (c + 1.4, 0)) if t > c + .55 else 0; v = linha(t, (c - .1, 0), (c + .25, 1), (c + 1.0, 1), (c + 1.4, 0))
        p.prende(l, caminho(t, (c - .1, (34, 32, -22)), (c + .45, (30, 56, -6)), (c + .74, (12, 40, -52)), (c + 1.0, (13, 37, -50)), (c + 1.4, (34, 32, -22))), v); p.aponta(l, (0, -.1, -1), (-.4, -1, 0), v); p.fecha(l, 14 * a - 8 * m, leque=8 * m); p.tronco(5 * a - 12 * m, s * (-10 * a + 14 * m)); p.cabeca(-2 * a + 10 * m, s * (8 * a - 10 * m)); p.boca(5 * a + 20 * m); p.corpo(0, 0, 0, -2 * a - 3 * m, 2 * a - 4 * m)
    return p
def skill_maze(t):
    """Labirinto de Espinhos: cruza os braços diante do peito, encolhido e tremendo, e os abre de uma vez de garras para fora (1,1 s): as paredes sobem. 2,2 s."""
    p = Pose(); a = K(t, (0, 0), (.45, 1), (.95, 1.05), (1.1, 0)) if t < 1.1 else 0; m = K(t, (.96, 0), (1.14, 1), (1.55, .92), (2.2, 0)) if t > .96 else 0; i = impacto(t, 1.12, 1.0); tr = treme(t, 8) * linha(t, (.4, 0), (.95, 1), (1.05, .2), (1.6, 0)); w = linha(t, (.03, 0), (.3, 1), (1.6, 1), (2.2, 0))
    for l, z in zip(LADOS, (0, 4)):
        p.gesto(l, t, w, (0, PARADO), (.2, (20, 47, -30)), (.45, (-9, 61, -33 - z)), (.95, (-11, 63, -31 - z)), (1.04, (18, 62, -44)), (1.14, (47, 62, -20)), (1.55, (46, 58, -16)), (2.2, PARADO)); p.pulso(l, -20 * m + 12 * a, 0); p.fecha(l, 17 * a - 6 * m, leque=14 * m)
    p.corpo(-3 * a + 6 * m, 0, 0, -10 * a - 5 * m + i, 3 * a); p.tronco(-15 * a + 11 * m + .5 * tr); p.cabeca(1 * a + 13 * m, 0, .7 * tr); p.boca(3 * a + 32 * m); p.costelas(12 * m); p.coracao(.1 * a + .25 * m); p.folhas(t * 2, 3 + 3 * m, 7 * a - 13 * m + 10 * i); p.range(-9 * a + 21 * m + tr); p.base(4 * a + 6 * m, 3 * m); return p
def skill_spores(t):
    """Sopro de Esporos: enche o peito de cabeça para trás (até 0,9 s) e sopra de dentro do capuz varrendo da direita para a esquerda dele (0,95 a 2,0 s). 2,5 s."""
    p = Pose(); a = K(t, (0, 0), (.75, 1), (.88, 1.03), (.98, 0)) if t < .98 else 0; m = K(t, (.84, 0), (1.0, 1), (1.95, .92), (2.5, 0)) if t > .84 else 0; v = linha(t, (.95, -1), (1.95, 1)) * m; tr = treme(t, 8) * m
    p.corpo(5 * a - 9 * m, 0, 0, 1.5 * a - 9 * m, 4 * a - 6 * m); p.tronco(13 * a - 17 * m, 8 * v); p.cabeca(21 * a + 7 * m + .5 * tr, 27 * v, .6 * tr, pesc=16 * a - 7 * m); p.boca(4 * a + 34 * m + tr); p.costelas(13 * a - 3 * m); p.coracao(.2 * a); p.folhas(t * 2, 3 + 2 * m, -8 * a + 12 * m, -6 * v); p.range(14 * a - 4 * m); p.bracos(6 * a + 5 * m, 4 * a + 7 * m, 7 * a + 9 * m, 10 * m); p.dedos(6 * a - 3 * m, leque=8 * m); p.base(2 * a + 5 * m, 6 * m); return p
def skill_traps(t):
    """Armadilhas da Mata: arranca sementes do próprio peito (0,45 s) e as semeia num gesto largo, com a mão esquerda (0,95 s). 1,7 s."""
    p = Pose(); a = K(t, (0, 0), (.42, 1), (.6, .9), (.9, 0)) if t < .9 else 0; m = K(t, (.66, 0), (.96, 1), (1.2, .85), (1.7, 0)) if t > .66 else 0; w = linha(t, (.02, 0), (.18, 1), (1.4, 1), (1.7, 0))
    p.gesto("_e", t, w, (0, PARADO), (.18, (22, 44, -27)), (.42, (6, 58, -29)), (.54, (6, 57, -30)), (.72, (4, 53, -37)), (.86, (20, 50, -42)), (.98, (39, 50, -33)), (1.14, (47, 47, -14)), (1.42, (33, 36, -8)), (1.7, PARADO)); p.pulso("_e", linha(t, (.2, 0), (.42, 30), (.74, 26), (.95, -22), (1.2, -12), (1.6, 0)), linha(t, (.8, 0), (1.0, -45), (1.2, -40), (1.6, 0))); p.fecha("_e", linha(t, (.2, 0), (.42, 26), (.8, 24), (.95, -8), (1.5, 0)), leque=12 * m)
    p.corpo(1 * a - 6 * m, 7 * a - 8 * m, 0, -2 * a - 6 * m); p.tronco(-5 * a - 11 * m, 11 * a - 14 * m, -3 * m); p.cabeca(-6 * a + 15 * m, -10 * a + 16 * m); p.boca(7 * m); p.costelas(7 * a); p.mao("_d", 3 * m, 5 * m, 4 * m, 5 * m); p.folhas(t * 2, 3, 0, -9 * a + 12 * m); p.range(6 * a); p.base(3 * m, 4 * m); return p
def skill_swarm(t):
    """Enxame: curva-se até o oco das costas olhar para o céu (0,6 s), sacode-se e os insetos saem (0,7 a 1,5 s). 2,0 s."""
    p = Pose(); m = K(t, (0, 0), (.55, 1), (1.45, 1), (2.0, 0)); r = linha(t, (.55, 0), (.75, 1), (1.4, 1), (1.6, 0)); tr = treme(t, 6.5) * r
    p.corpo(-9 * m, 2 * tr, 0, -10 * m); p.tronco(-33 * m + 1.5 * tr, 0, 3.5 * tr); p.cabeca(19 * m - tr, 0, -5 * tr); p.boca(9 * m + 9 * r); p.costelas(13 * r); p.folhas(t * 3, 4 + 7 * r, -18 * m); p.range(24 * r + 5 * tr)
    for l in LADOS: p.mao(l, 9 * m, 11 * m, -3 * m, 28 * m); p.fecha(l, 18 * m, leque=8 * m)
    p.base(5 * m, 3 * m); return p
def tree_pull(t):
    """Tronco Arrancado: abraça a árvore à frente (0,5 s), força duas vezes e a arranca para cima do ombro (1,25 s). 1,6 s."""
    p = Pose(); q = linha(t, (0, 0), (.48, 1), (.98, 1), (1.22, 0)); m = linha(t, (1.0, 0), (1.3, 1)); f = (pico(t, .5, .65, .82) + 1.5 * pico(t, .8, 1.0, 1.2)); tr = treme(t, 9) * q * (t > .5); i = impacto(t, 1.24, .8)
    segura(p, m); w = q
    for l in LADOS: p.prende(l, (10, 30 + 4 * f, -42 + 2 * f), w); p.aponta(l, (-.5, -.1, -1), (-1, 0, .3), w); p.fecha(l, 14 * w, leque=4)
    p.corpo(-11 * q + 7 * f, 0, .4 * tr, -14 * q + 3 * f + i, -3 * q + 4 * f); p.tronco(-26 * q + 13 * f + .4 * tr); p.cabeca(25 * q - 4 * f, 0, tr); p.boca(6 * q + 13 * f); p.folhas(t * 2, 4, 14 * i); p.range(9 * f); p.base(5 * q, 4 * q); return p
def segura(p, w):
    """O tronco nas duas mãos, por cima do ombro direito, pronto."""
    if w <= 0: return p
    p.prende("_d", (20, 80, -14), w); p.aponta("_d", (-.2, .3, -1), (-1, 0, .1), w); p.prende("_e", (-12, 62, -30), w); p.aponta("_e", (-.9, .3, -.5), (.3, .2, 1), w); p.dedos(24 * w); p.corpo(2 * w, -9 * w, 0, -5 * w, 2 * w); p.tronco(2 * w, -17 * w); p.cabeca(0, 24 * w); p.boca(5 * w); p.base(4 * w, 5 * w); p.range(4 * w); return p
def tree_club(t):
    """O tronco como porrete: por cima da cabeça e no chão à frente aos 0,6 s. 1,4 s; começa e acaba com ele no ombro."""
    g = linha(t, (.05, 0), (.3, 1), (1.0, 1), (1.4, 0)); p = segura(Pose(), 1 - g); a = K(t, (.05, 0), (.38, 1), (.6, 0)) if .05 < t < .6 else 0; m = K(t, (.44, 0), (.62, 1), (.95, .92), (1.4, 0)) if t > .44 else 0; i = impacto(t, .6, 1.0)
    p.prende("_d", caminho(t, (.1, (20, 80, -14)), (.38, (7, 116, 6)), (.5, (7, 96, -32)), (.6, (6, 34, -46)), (1.0, (6, 34, -45)), (1.35, (20, 78, -14))), g); p.prende("_e", caminho(t, (.08, (-12, 62, -30)), (.23, (0, 88, -34)), (.4, (6, 112, -9)), (.5, (5, 92, -34)), (.6, (3, 33, -38)), (1.0, (3, 33, -37)), (1.35, (-11, 62, -30))), g)
    for l in LADOS: p.aponta(l, caminho(t, (.1, (-.3, .3, -1)), (.38, (-.2, 1, 0)), (.5, (-.1, .3, -1)), (.6, (-.2, -.5, -1)), (1.0, (-.2, -.5, -1)), (1.35, (-.3, .3, -1))), (-1, 0, .1), g); p.fecha(l, 24 * g)
    p.corpo(8 * a - 13 * m, -4 * a, 0, 1 * a - 12 * m + 1.5 * i, 4 * a - 7 * m); p.tronco(15 * a - 32 * m + 3 * i, -4 * a); p.cabeca(33 * m - 4 * i, 4 * a); p.boca(9 * a + 19 * m); p.folhas(t * 2, 4 * m, -9 * a + 20 * i); p.range(11 * a - 4 * m); p.base(5 * g, 6 * m); return p
def tree_throw(t):
    """Arremessa o tronco como uma lança, com um passo: sai da mão aos 0,55 s. 1,2 s; começa com ele no ombro."""
    g = linha(t, (0, 1), (.2, 0)); p = segura(Pose(), g); a = K(t, (0, 0), (.32, 1), (.42, 1), (.55, 0)) if t < .55 else 0; m = K(t, (.4, 0), (.56, 1), (.72, .95), (1.2, 0)) if t > .4 else 0; w = linha(t, (0, 0), (.2, 1), (.75, 1), (1.18, 0))
    p.prende("_d", caminho(t, (0, (20, 80, -14)), (.36, (27, 90, 22)), (.48, (20, 98, -14)), (.55, (12, 84, -46)), (.7, (0, 52, -44)), (1.15, (22, 38, -8))), w); p.aponta("_d", caminho(t, (0, (-.2, .3, -1)), (.36, (0, .5, -1)), (.55, (0, .1, -1)), (.7, (-.4, -.7, -.7)), (1.15, (0, -1, 0))), (-1, 0, .1), w); p.fecha("_d", linha(t, (0, 24), (.5, 24), (.58, -6), (1.1, 0)), leque=12 * m)
    p.mao("_e", 9 * a - 2 * m, 24 * a + 5 * m, -24 * a + 13 * m, 10 * a); p.corpo(5 * a - 12 * m, -20 * a + 22 * m, 0, -3 * a - 8 * m, 6 * a - 9 * m); p.tronco(9 * a - 21 * m, -24 * a + 30 * m, -6 * a + 5 * m); p.cabeca(-3 * a + 24 * m, 36 * a - 38 * m); p.boca(7 * a + 20 * m); p.folhas(t * 2, 4 * m, 10 * m, 10 * a - 13 * m); p.range(9 * a); h = morro(t, .3, .54); p.pe("_e", 2 * m, 8 * h, -9 * m, 16 * h, 8 * h); p.pe("_d", 2 * m, 0, 5 * m); return p
def arvore(p, w, f=0.0):
    """A silhueta de uma árvore: pés juntos, corpo ereto, braços e dedos viram galhos, a cabeça some entre eles."""
    o = lambda a=0.0: onda(f, a); p.corpo(7 * w, 0, .8 * w * o(), 3.5 * w, 2 * w); p.tronco(19 * w, 5 * w, 1.6 * w * o(.5)); p.cabeca(-31 * w, -9 * w, 8 * w + 1.2 * w * o(.9), pesc=-24 * w); p.boca(-6 * w); p.range(19 * w + 1.5 * w * o(.8)); p.folhas(f * 2, 2.5 * w, -14 * w); p.base(-6 * w)
    for l, d, x, y, z in (("_e", .4, 31, 104, 6), ("_d", 1.0, 26, 112, -8)): p.prende(l, (x + .8 * o(d), y + .5 * o(d + .4), z), w); p.aponta(l, (.55, 1, .1 if l == "_e" else -.3), (-.6, .4, -.7), w); p.fecha(l, -7 * w + w * o(d + 1), 4, 20 * w)
    return p
def tree_in(t):
    """Virar Árvore: estica-se rangendo e para. 1,2 s, e segura."""
    w = K(t, (0, 0), (.5, .55), (.62, .55), (1.05, 1.02), (1.2, 1)); p = arvore(Pose(), w); p.corpo(0, 0, .8 * treme(t, 7) * morro(t, 0, 1.1)); return p
def tree(t): return arvore(Pose(), 1, t / 6)
def ambush(t):
    """A árvore ataca: os galhos caem como mãos sobre quem passou, aos 0,45 s. 1,2 s."""
    w = linha(t, (.08, 1), (.34, 0)); p = arvore(Pose(), w); m = K(t, (.2, 0), (.46, 1), (.7, .92), (1.2, 0)) if t > .2 else 0; i = impacto(t, .45, 1.0); h = linha(t, (.08, 0), (.26, 1), (1.0, 1), (1.2, 0)); c = linha(t, (.3, 0), (.45, 1), (.75, 1), (.98, 0))
    for l in LADOS: p.gesto(l, t, h, (.08, (29, 106, -8)), (.26, (22, 106, -22)), (.36, (20, 92, -37)), (.45, (17, 62, -42)), (.75, (17, 60, -40)), (1.0, (25, 38, -18)), (1.2, PARADO)); p.prende(l, (15, 14, -42), c); p.aponta(l, (.1, -.12, -1), (-.1, -1, .1), c); p.fecha(l, linha(t, (.1, -7), (.34, -4), (.5, 0), (1.1, 0)), leque=14 * h)
    p.corpo(-12 * m, 0, 0, -13 * m + 1.5 * i, -7 * m); p.tronco(-31 * m + 2 * i); p.cabeca(34 * m); p.boca(27 * m); p.folhas(t * 2, 5 * m, 20 * i); p.range(6 * m); p.base(5 * m, 5 * m); return p
def shake_fire(t):
    """Madeira Seca: em chamas, sacode-se inteiro como um cão molhado, da cabeça aos pés, e as apaga (1,2 s). 1,6 s."""
    p = Pose(); q = linha(t, (0, 0), (.3, 1), (1.15, 1), (1.6, 0)); s = lambda a: math.sin(2 * math.pi * 3.6 * t - a) * linha(t, (.2, 0), (.4, 1), (1.05, 1), (1.3, 0)); p.corpo(-4 * q, 5 * s(1.3), 3 * s(1.6), -10 * q); p.tronco(-13 * q, 17 * s(.7), 6 * s(1)); p.cabeca(8 * q, 26 * s(0), 13 * s(.4)); p.boca(20 * q); p.folhas(t * 3.6, 13 * q, 0, 9 * s(1)); p.range(12 * q + 9 * s(1.4)); p.base(6 * q, 2 * q)
    for l, d in zip(LADOS, (0, .4)): p.mao(l, 13 * q, 14 * q + 5 * s(1.6 + d), -6 * q - 11 * sinal(l) * s(1.2), 22 * q); p.fecha(l, -3 * q, leque=14 * q)
    return p
def enraiza(p, w, t=0.0):
    """Meio agachado, braços abertos em cruz caída, dedos na terra ao lado do corpo, cabeça para trás."""
    g = max(0, onda(t / 1.0)) ** 1.5 * w; o = lambda a=0.0: onda(t / 4, a); p.corpo(4 * w, 0, .8 * w * o(), -20 * w + 1.2 * g); p.tronco(9 * w + 3 * g); p.cabeca(16 * w + 4 * g, 0, 2.5 * w * o(.6)); p.boca(12 * w + 7 * g); p.costelas(9 * w + 6 * g); p.coracao(.12 * w + .22 * g); p.folhas(t / 2, 3 * w, -7 * w); p.range(15 * w + 4 * g); p.base(9 * w, 0)
    for l, d in zip(LADOS, (0, .3)): p.prende(l, (37, 19 + .7 * g, 2), w); p.aponta(l, (.35, -1, .05), (-1, -.2, -.1), w); p.fecha(l, -4 * w, leque=15 * w)
    return p
def root_in(t): p = enraiza(Pose(), K(t, (0, 0), (.4, .35), (.55, .3), (1.0, 1.04), (1.3, 1))); i = impacto(t, .95, .9); p.corpo(0, 0, 0, i); p.cabeca(12 * pico(t, .8, 1.05, 1.3)); return p
def rooted(t): return enraiza(Pose(), 1, t)
def root_out(t):
    """Fim da Última Primavera: arranca-se da terra, inteiro. 1,1 s."""
    p = enraiza(Pose(), linha(t, (0, 1), (.8, 0))); m = pico(t, .35, .65, 1.1); p.bracos(8 * m, 12 * m, -6 * m); p.cabeca(9 * m); p.boca(20 * m); p.range(9 * m); return p
def stagger(t):
    """As raízes se foram: perde o apoio, cai sobre um joelho e as duas mãos, o coração exposto e piscando; ergue-se a custo. 4,0 s."""
    p = Pose(); s = pico(t, 0, .22, .6); q = K(t, (.25, 0), (.7, 1), (2.9, 1), (3.5, .4), (4.0, 0)) if t > .25 else 0; i = impacto(t, .68, 1.0); r = onda(t / .9) * q; h = linha(t, (.4, 0), (.7, 1), (2.9, 1), (3.5, 0))
    p.corpo(7 * s - 13 * q, 5 * s, 7 * s + 4 * q, -20 * q + 1.5 * i + .5 * r, 5 * s - 1 * q); p.tronco(13 * s - 19 * q + 2.5 * r); p.cabeca(16 * s - 9 * q - 2 * r, 8 * s, -11 * q); p.boca(24 * s + 12 * q + 4 * r); p.costelas(17 * q + 4 * r); p.coracao(.25 * q * max(0, onda(t * 2)) + .1 * q); p.folhas(t, 3, -9 * q + 18 * i); p.range(12 * s - 11 * q)
    p.mao("_e", 13 * s, 20 * s, -8 * s, 24 * s); p.mao("_d", 14 * s, 13 * s, 6 * s, 24 * s); sobe = 13 * linha(t, (2.85, 0), (3.3, 1)); p.prende("_e", (24, 26 + sobe, -29), h); p.prende("_d", (20, 26 + sobe, -33), h)
    for l in LADOS: p.aponta(l, (.1, -.75, -.8), (-.5, -.6, .3), h); p.fecha(l, 10 * h, leque=12 * h)
    p.pe("_d", 3 * q, 1.5 * q, 13 * q, 0, -30 * q, 26 * q); p.pe("_e", 5 * q, 0, -6 * q); return p
def flinch(t):
    """Acertaram um dos olhos: encolhe o ombro e leva a mão ao peito. 0,6 s."""
    p = Pose(); m = K(t, (0, 0), (.13, 1), (.3, .8), (.6, 0)); tr = treme(t, 8) * m; p.corpo(5 * m, 6 * m, 0, -3 * m, 3 * m); p.tronco(-9 * m + .5 * tr, 13 * m, 6 * m); p.cabeca(13 * m, -18 * m, 9 * m); p.boca(19 * m); p.folhas(t * 3, 5 * m); p.range(-7 * m); p.prende("_d", (6, 60, -30), .85 * m, True); p.pulso("_d", 26 * m); p.fecha("_d", 16 * m); p.mao("_e", 5 * m, 6 * m, 3 * m, 6 * m); return p


# ================================================== chegada e morte =====================================================
def arrive(t):
    """Da muda morta no chão: a mão direita rompe a terra (0,5 s) e bate espalmada (1,1 s), a esquerda depois (1,7 e 2,2 s); ele se puxa para fora, cabeça e galhos primeiro (2,6 a 4,6 s), firma um pé e o outro e urra (5,6 s). 7,0 s."""
    p = Pose(); y = K(t, (0, -122), (.5, -114), (1.2, -108), (2.4, -106), (3.2, -72), (3.55, -66), (4.4, -20), (4.9, -9), (5.3, 0)); r = K(t, (5.1, 0), (5.6, 1), (6.3, .95), (7.0, 0)) if t > 5.1 else 0; u = linha(t, (2.4, 0), (3.0, 1), (4.5, 1), (5.2, 0)); tr = treme(t, 7) * r; p.solto = linha(t, (3.9, 1), (4.7, 0)); i = impacto(t, 4.85, .7)
    p.corpo(-8 * u, 5 * u * onda(t / 1.6), 4 * u * onda(t / 1.6, .5), y + i, 9 * linha(t, (0, 1), (4.7, 0))); p.tronco(-13 * u + 15 * r + .4 * tr); p.cabeca(12 * u + 19 * r, 12 * u * onda(t / 1.6, 1), tr); p.boca(12 * u + 33 * r); p.costelas(12 * r); p.coracao(.25 * r); p.folhas(t, 3 + 3 * u, 8 * u - 8 * r); p.range(-12 * u + 21 * r + tr); p.base(5 * linha(t, (4.0, 0), (4.8, 1), (6.3, 1), (7, 0)), 3 * r)
    for l, a in (("_d", .3), ("_e", 1.5)):
        w = linha(t, (4.5, 1), (5.2, 0)); sobe = K(t, (a, -40), (a + .25, 5), (a + .5, 8), (a + .72, 6)) if t < a + .72 else 6; b = linha(t, (a + .42, 0), (a + .72, 1)); c = linha(t, (4.2, 0), (4.9, 1)); p.prende(l, (22 + 3 * c, sobe + 14 * c, -12 - 11 * b + 8 * c), w); p.aponta(l, caminho(t, (a, (0, 1, 0)), (a + .45, (.1, 1, .05)), (a + .72, (.15, -.15, -1)), (4.4, (.15, -.15, -1)), (5.0, (0, -1, -.3))), caminho(t, (a, (-.6, 0, -1)), (a + .45, (-.3, 0, -1)), (a + .72, (0, -1, -.15)), (4.4, (0, -1, -.15)), (5.0, (-1, 0, 0))), w); p.fecha(l, linha(t, (a, 20), (a + .3, 14), (a + .5, -6), (a + .8, 6), (4.5, 12), (5, 0)), leque=15 * w)
        p.prende(l, (35, 68, -12), r); p.aponta(l, (.5, .6, -.5), (-.5, .4, -.7), r); p.fecha(l, 10 * r, leque=14 * r)
    for l, a in (("_e", 3.9), ("_d", 4.35)): g = morro(t, a, a + .5); p.pe(l, 0, 9 * g, -5 * g, 18 * g)
    return p
def death(t):
    """O coração racha: cambaleia com a mão no peito, a madeira endurece de braços abertos e ele tomba inteiro, como uma árvore cortada (2,9 s). 4,0 s."""
    p = Pose(); s = pico(t, 0, .25, .8); q = K(t, (.4, 0), (.8, 1), (1.4, 1), (1.9, 0)) if .4 < t < 1.9 else 0; d = linha(t, (1.4, 0), (2.0, 1)); g = 86 * max(0, min(1, (t - 2.0) / .9)) ** 2.4; i = impacto(t, 2.9, 1.0); tr = treme(t, 6) * linha(t, (.1, 0), (.3, 1), (1.6, 1), (2.0, 0)); p.solto = linha(t, (1.7, 0), (2.0, 1))
    p.corpo(8 * s - 4 * q - g + 3 * abs(i), 0, 4 * s - 4 * q, -5 * s - 9 * q, 3 * s); p.tronco(16 * s - 17 * q + 6 * d + .6 * tr, 8 * q, 0); p.cabeca(21 * s - 8 * q + 9 * d + tr, -9 * q, 9 * d); p.boca(26 * s + 12 * q + 14 * d); p.costelas(12 * s + 8 * d); p.coracao(.4 * s + .2 * q * max(0, onda(t * 2.4)) - .3 * linha(t, (1.9, 0), (2.6, 1))); p.folhas(t, 3 * (1 - d) + 3 * abs(i), -12 * d); p.range(15 * s + 9 * d - 8 * i); p.base(3 * q + 2 * d, 4 * q)
    p.prende("_d", (1, 62, -25), max(s * .5, q), True); p.aponta("_d", (-1, .3, .1), (0, 0, 1), q); p.mao("_e", 13 * s + 9 * q, 18 * s + 12 * q, -8 * s, 24 * s); p.dedos(6 * q, leque=13 * d)
    for l, y in zip(LADOS, (76, 66)): p.prende(l, (43, y, -2), d, True); p.fecha(l, -3 * d)
    if t > 1.7: p.apoia(p.solto)
    return p


LISTA = dict(idle=(idle, 10, "loop"), walk=(walk, 1.7, "loop"), run=(run, .8, "loop"), fall=(fall, 1.0, "loop"), land=(land, 1.0, "once"), hop_back=(hop_back, .7, "once"), step_left=(lambda t: side_step(t, 1), .6, "once"), step_right=(lambda t: side_step(t, -1), .6, "once"), flinch=(flinch, .6, "once"),
             attack_claw=(lambda t: claw(t, "_d"), 1.1, "once"), attack_claw_m=(lambda t: claw(t, "_e"), 1.1, "once"), attack_slam=(attack_slam, 1.6, "once"), attack_back=(attack_back, 1.3, "once"), clear=(lambda t: clear(t, "_d"), .5, "once"), clear_m=(lambda t: clear(t, "_e"), .5, "once"),
             skill_vines=(skill_vines, 2.4, "once"), swing_throw=(swing_throw, .6, "hold"), swing=(swing, 1.6, "loop"), swing_kick=(swing_kick, .5, "hold"), skill_absorb=(skill_absorb, 5.0, "once"), skill_summon=(skill_summon, 2.2, "once"), skill_jet=(skill_jet, 3.6, "once"), skill_scythe=(skill_scythe, 4.5, "once"), skill_spores=(skill_spores, 2.5, "once"), skill_traps=(skill_traps, 1.7, "once"), skill_swarm=(skill_swarm, 2.0, "once"),
             tree_pull=(tree_pull, 1.6, "hold"), tree_club=(tree_club, 1.4, "hold"), tree_throw=(tree_throw, 1.2, "once"), tree_in=(tree_in, 1.2, "hold"), tree=(tree, 6.0, "loop"), ambush=(ambush, 1.2, "once"), shake_fire=(shake_fire, 1.6, "once"), root_in=(root_in, 1.3, "hold"), rooted=(rooted, 4.0, "loop"), root_out=(root_out, 1.1, "once"), stagger=(stagger, 4.0, "once"), rest=(rest, 3.0, "once"), skill_maw=(skill_maw, 2.6, "once"), skill_roots=(skill_roots, 3.1, "once"), skill_noose=(skill_noose, 3.0, "once"), skill_hunt=(skill_hunt, 9.5, "once"), skill_maze=(skill_maze, 2.2, "once"), arrive=(arrive, 7.0, "once"), death=(death, 4.0, "hold"))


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
def falhas(P, tol=2.0):
    """Entre quais quadros a passagem reta dos ângulos (é assim que o jogo os liga) se afasta do giro mais curto: o meio de cada um deles."""
    ts = sorted(P); out = []
    for a, b in zip(ts, ts[1:]):
        for o in P[a].keys() & P[b].keys():
            u = P[a][o][:3]; v = perto(P[b][o][:3], u)
            if max(abs(x - y) for x, y in zip(u, v)) < 3: continue
            A, B = rot(*u), rot(*v); M = rot(*((x + y) / 2 for x, y in zip(u, v))); C = parte(B @ A.T, .5) @ A
            if math.degrees(math.acos(max(-1.0, min(1.0, (np.trace(C.T @ M) - 1) / 2)))) > tol: out.append((a + b) / 2); break
    return out
def pose(nome, t): return LISTA[nome][0](t).resolve()
def montar():
    out = {}
    for nome, (f, dur, modo) in LISTA.items():
        n = max(1, round(dur * 20)); bones = {}; P = {i / 20: f(i / 20).resolve() for i in range(n + 1)}
        for _ in range(4): P.update({t: f(t).resolve() for t in falhas(P)})
        P = sorted(P.items())
        for t, p in P:
            for o, v in p.items(): q = bones.setdefault(o, {"rotation": [], "position": [], "scale": []}); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
        for o in {o for _, p in P for o in p.escala if o not in FOICES or nome == "skill_scythe"}: bones.setdefault(o, {"rotation": [], "position": [], "scale": []})["scale"] = [[t, *p.escala.get(o, (1, 1, 1))] for t, p in P]
        limpo = {}
        for o, cs in bones.items():
            for c, ks in cs.items():
                z = 1 if c == "scale" else 0
                if not ks or all(abs(x - z) < (.02, .004)[z] for k in ks for x in k[1:]): continue
                limpo.setdefault(o, {})[c] = [[round(float(x), 4 if c != "rotation" else 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.05, scale=.004)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


if __name__ == "__main__": print({k: (len(a["ossos"]), sum(len(c) for o in a["ossos"].values() for c in o.values())) for k, a in montar().items()})
