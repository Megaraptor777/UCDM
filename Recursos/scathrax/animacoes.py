"""
As animações do Scathrax. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do Blockbench 5:
ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente, leva para a frente o que pende e inclina para trás o que está em pé;
y+ vira para a esquerda dele; z+ tomba para a esquerda dele. O lado esquerdo dele é -x.

É um vampiro: econômico, curvado, sempre com as asas fechadas como capa, até o instante do golpe, quando tudo abre de uma vez. As pernas e os
braços não são animados ângulo por ângulo: cada pé e cada punho tem um alvo e as juntas são resolvidas até ele (cinemática inversa). As asas são
guiadas pela direção em que cada osso aponta (ASAS) e a membrana estica conforme elas abrem. `walk` e `run` são tocados pela distância percorrida
(PASSADA, em unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e das habilidades são os do ScathraxEntity (20 ticks = 1 s).
"""
import copy, math
import numpy as np
from modelo import PAL, cubos, ossos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}; LADOS = ("_e", "_d")
AP, DUR_P, AG, DUR_G = 9.0, .62, 16.0, .42       # meia passada (unidades) e fração da volta com o pé no chão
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


# as asas, vistas no quadro do peito e pelo lado esquerdo: para onde apontam os três ossos, para onde pende a membrana e quanto ela estica
ASAS = dict(aberta=((-.86, .42, .30), (-.84, .46, .28), (-.93, -.30, .20), (0, -1, 0), (1.5, 1.6)), meia=((-.9, .1, .4), (-.72, -.35, .60), (-.40, -.85, .35), (.55, -.8, .1), (1.05, 1.1)),
            alta=((-.62, .72, .30), (-.52, .84, .16), (-.90, .40, .12), (-.35, -.9, .1), (1.45, 1.55)), baixa=((-.92, .05, -.1), (-.85, -.28, -.45), (-.62, -.62, -.48), (.45, -.88, .1), (1.4, 1.5)),
            tras=((-.62, .1, .78), (-.36, -.30, .88), (-.16, -.72, .68), (.6, -.6, -.4), (1.0, 1.0)), manto=((-.86, -.12, -.45), (-.20, -.10, -.97), (.86, -.22, -.44), (0, -1, 0), (2.2, 2.35)), casulo=((-.90, .30, -.32), (-.30, .16, -.94), (.93, .10, -.34), (0, -1, 0), (2.9, 3.1)))
REP = {o: PIVO[f + "_e"] - PIVO[o + "_e"] for o, f in (("asa", "asa1"), ("asa1", "asa2"), ("asa2", "unhas"))}; PENDE = np.array([1.0, 0, 0])
PALMA_D, PALMA_N = PAL.R @ (0, -1, 0), PAL.R @ (1, 0, 0)       # na mão esquerda parada: para onde vão os dedos e para onde olha a palma
CANTOS = {}
for _c in cubos: CANTOS.setdefault(_c["osso"], []).append(_c["c"] - PIVO[_c["osso"]] + np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * _c["tam"] @ rot(*_c["rot"]).T)
CANTOS = {o: np.concatenate(v) for o, v in CANTOS.items()}


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `pes` e `maos`: desvio de cada pé e de cada punho; `fixa`: o punho num ponto do mundo, com o seu peso."""
    def __init__(self):
        super().__init__(); self.pes = {k: [0.0] * 6 for k in LADOS}; self.maos = {k: [0.0] * 4 for k in LADOS}; self.fixa = {k: [] for k in LADOS}; self.rumo = {k: [] for k in LADOS}; self.escala = {}; self.solto = 0.0; self.asas_ = {k: [] for k in LADOS}; self.bate_ = {k: [0.0] * 3 for k in LADOS}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def gira(self, osso, R): return self.soma(osso, *euler(R))
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def tronco(self, x=0, y=0, z=0): self.soma("abdome", x * .42, y * .45, z * .5); return self.soma("peito", x * .58, y * .55, z * .5)
    def cabeca(self, x=0, y=0, z=0, pesc=None): p = x * .45 if pesc is None else pesc; self.soma("pescoco", p, y * .4, z * .4); return self.soma("cabeca", x - p, y * .6, z * .6)
    def boca(self, a): return self.soma("mandibula", -a)
    def bacia(self, x=0, y=0, z=0): return self.soma("bacia", x, y, z)
    def costelas(self, a):
        """Abre a caixa torácica: o coração fica exposto."""
        for l in LADOS: self.soma("costelas" + l, 0, -sinal(l) * a)
        return self
    def coracao(self, s): self.escala["coracao"] = (1 + s, 1 + s, 1 + s * 1.6); return self
    def eriça(self, a):
        """Espinhos dos ombros e gola de penas se levantam."""
        for l in LADOS: s = -sinal(l); self.soma("espinho" + l, -a * .35, 0, s * a * .5); self.soma("ombreira" + l, 0, 0, -s * a * .35); self.soma("gola" + l, 0, s * a * .8, -s * a * .5)
        return self
    def pe(self, l, fora=0, dy=0, dz=0, flex=0, giro=0, dedos=0):
        """`fora` o afasta do corpo; `flex` recolhe a canela; `giro` levanta a ponta do pé; `dedos` só os dedos."""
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
    def aponta(self, l, dedos, palma, w=1.0):
        """Vira a mão no mundo: para onde vão os dedos e para onde olha a palma (x+ = para fora do corpo), com o peso `w`."""
        if w > .001: self.rumo[l].append((uni(np.array(dedos, float) * (sinal(l), 1, 1)), uni(np.array(palma, float) * (sinal(l), 1, 1)), w))
        return self
    def fecha(self, l, a, polegar=None, leque=0):
        """Curva os dedos para a palma (graus por junta; negativo estica) e os abre em leque."""
        s = -sinal(l)
        for k in (1, 2, 3): self.soma(f"dedo{k}a" + l, (2 - k) * leque, 0, s * a); self.soma(f"dedo{k}b" + l, 0, 0, s * a * 1.1)
        self.soma("polegara" + l, leque * .8, 0, s * (a if polegar is None else polegar) * .5); return self.soma("polegarb" + l, 0, 0, s * (a if polegar is None else polegar) * .8)
    def dedos(self, a, polegar=None, leque=0):
        for l in LADOS: self.fecha(l, a, polegar, leque)
        return self
    def asa(self, l, qual, w):
        """Leva a asa `l` para uma das posturas de ASAS com o peso `w`; as seguintes partem de onde a anterior deixou."""
        if w > .001: self.asas_[l].append((ASAS[qual], min(1.0, w)))
        return self
    def asas(self, qual, w):
        for l in LADOS: self.asa(l, qual, w)
        return self
    def bate(self, sobe=0, tras=0, ponta=0, l=None):
        """Por cima da postura: a asa inteira sobe, varre para trás, e a ponta dobra."""
        for k in (l,) if l else LADOS:
            for i, a in enumerate((sobe, tras, ponta)): self.bate_[k][i] += a
        return self
    def saia(self, x=0, z=0, f=None, amp=0.0):
        """Os panos: `x` leva o da frente e o de trás para trás do corpo (+) ou para a frente (-), `z` para o lado; `f`, `amp`: onda que desce por eles."""
        o = (lambda a: amp * onda(f, a)) if f is not None else (lambda a: 0)
        self.soma("saia_f", -x + o(0), 0, z); self.soma("saia_f2", -x * .3 + o(1.1) * 1.4, 0, z * .5); self.soma("saia_t", -x + o(.5), 0, z); self.soma("saia_t2", -x * .5 + o(1.6) * 1.5, 0, z * .6)
        for l, d in zip(LADOS, (.2, .9)):
            s = -sinal(l)
            for n, e in (("saia_l", 0), ("saia_m", .6)): self.soma(n + l, -x * .8 + o(d + e) * .6, 0, z + s * o(d + e) * .5); self.soma(n + "2" + l, -x * .4 + o(d + e + 1.1), 0, z * .5 + s * o(d + e + 1.1) * .8)
        return self
    def cresce(self, osso, *s): self.escala[osso] = tuple(s) if len(s) == 3 else (s[0],) * 3; return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V_ = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3); return A @ rot(*v[:3]), V_ + A @ (self.tamanho(PAI[osso]) * (PIVO[osso] - base + v[3:]))
    def tamanho(self, osso): return np.ones(3) if osso is None else np.array(self.escala.get(osso, (1, 1, 1)), float) * (self.tamanho(PAI[osso]) if PAI[osso] else 1)
    def ponta_baixa(self, nomes):
        """A menor altura dos cantos das caixas destes ossos."""
        y = 1e9
        for o in nomes: A, V_ = self.mundo(o); y = min(y, V_[1] + (CANTOS[o] @ A[1]).min())
        return y
    def _asa(self, l):
        L = lambda R: lado(l, R); q = [np.eye(3)] * 3; est = [1.0, 1.0]
        for (d0, d1, d2, pende, e), w in self.asas_[l]:
            alvo = [menor(REP["asa"], d0)] + [quadro(d, pende) @ quadro(REP[o], PENDE).T for o, d in (("asa1", d1), ("asa2", d2))]; q = [parte(b @ a.T, w) @ a for a, b in zip(q, alvo)]; est = [a + (b - a) * w for a, b in zip(est, e)]
        s, tr, po = self.bate_[l]; B = rot(0, tr, 0) @ rot(0, 0, -s); q = [B @ x for x in q]; q[2] = rot(0, 0, -po) @ q[2]
        for o, a, R in zip(("asa", "asa1", "asa2"), (np.eye(3), q[0], q[1]), q): self.gira(o + l, L(a.T @ R))
        for o, e in zip(("mem1", "mem2"), est):
            if abs(e - 1) > .004: self.escala[o + l] = (e, 1.0, 1.0)
    def resolve(self):
        for l in LADOS: self._asa(l)
        B, V_ = self.mundo("bacia"); C, VC = self.mundo("corpo"); frente = 0.0
        for l in LADOS:
            fe, cx, ca, pe = (o + l for o in ("coxa", "canela", "meta", "pe")); dx, dy, dz, flex, giro, ded = self.pes[l]; q = V_ + B @ (PIVO[fe] - PIVO["bacia"]); alvo = PIVO[pe] + (dx, dy, dz); preso = VC + C @ (alvo - PIVO["corpo"]); alvo = lerp(alvo, preso, self.solto); G = parte(C, self.solto)
            a, c1, c2 = PIVO[cx] - PIVO[fe], PIVO[ca] - PIVO[cx], PIVO[pe] - PIVO[ca]; D = eixo(np.cross(c1, c2), flex); b = c1 + D @ c2; r = a + b; e = a - r * (a @ r) / (r @ r)
            cot = menor(G @ r, alvo - q) @ G @ e; R1, R2 = dobra(q, alvo, a, b, cot); self.gira(fe, B.T @ R1); self.gira(cx, R1.T @ R2); self.gira(ca, D); self.gira(pe, (R2 @ D).T @ G @ rot(giro, 0, 0)); self.soma("dedos" + l, ded)
            k, k0 = B.T @ R1 @ a, a; frente = max(frente, math.degrees(math.atan2(-k[2], -k[1]) - math.atan2(-k0[2], -k0[1])))
        if frente > 0:       # o pano da frente sobe com o joelho
            for o in ("saia_l_e", "saia_l_d"): self.soma(o, frente * .3)
            self.soma("saia_f", frente * .45)
        for o, x, z in (("saia_f", 1, 0), ("saia_t", -1, 0), *((n + l, 0, sinal(l)) for n in ("saia_l", "saia_m") for l in LADOS)):       # a barra não entra no chão: o pano se abre um pouco e, no que faltar, se franze
            o2 = o[:6] + "2" + o[6:]; m0, m1, agora = 0.0, 7.0, 0.0
            if self.solto > .5 or self.ponta_baixa((o, o2)) >= .3: continue
            for _ in range(9): m = (m0 + m1) / 2; self.soma(o, x * (m - agora), 0, z * (m - agora)); agora = m; m0, m1 = (m, m1) if self.ponta_baixa((o, o2)) < .3 else (m0, m)
            y0, y1 = self.mundo(o)[1][1], self.ponta_baixa((o, o2))
            if y1 < .25: self.escala[o] = (1.0, max(.4, (y0 - .3) / (y0 - y1)), 1.0)
        T, V_ = self.mundo("peito")
        for l in LADOS:
            br, an, ma = "braco" + l, "ante" + l, "mao" + l; q = V_ + T @ (PIVO[br] - PIVO["peito"]); dx, dy, dz, gc = self.maos[l]; alvo = V_ + T @ (PIVO[ma] + (dx, dy, dz) - PIVO["peito"])
            for P, w, no in self.fixa[l]: alvo = lerp(alvo, V_ + T @ (P - PIVO["peito"]) if no else P, w)
            a, b = PIVO[an] - PIVO[br], PIVO[ma] - PIVO[an]; r = a + b; e = np.array([sinal(l) * .8, -.1, .6]); e = e - r * (e @ r) / (r @ r); e = uni(e); cot = menor(T @ r, alvo - q) @ T @ eixo(r, gc * -sinal(l)) @ e; R1, R2 = dobra(q, alvo, a, b, cot); self.gira(br, T.T @ R1); self.gira(an, R1.T @ R2)
            for d, n, w in self.rumo[l]:
                A = self.mundo(an)[0]; M = A @ rot(*self.get(ma, [0.0] * 6)[:3]); d0, n0 = (v if l == "_e" else ESP @ v for v in (PALMA_D, PALMA_N)); M = parte(quadro(d, n) @ quadro(d0, n0).T @ M.T, w) @ M; self.setdefault(ma, [0.0] * 6)[:3] = euler(A.T @ M)
        return self


def vivo(t, f=None, r=1.0):
    """Respiração, panos e asas mexendo de leve: o corpo de onde as outras poses partem. Parado, é a pose da imagem."""
    f = t / 4 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f, a)
    p.corpo(.3 * o(.3), 0, .5 * r * onda(f / 2), .45 * o() - .5 * r); p.tronco(1.6 * o(.2)); p.cabeca(-1.8 * o(.6)); p.boca(1.5 * o(1.2)); p.costelas(1.8 * o(.1) + 1.2 * r); p.coracao(r * .07 * max(0, onda(f * 4)) ** 2); p.saia(0, .8 * r * onda(f / 2, .8), f, 1.6 * r); p.bate(1.6 * o(.9), 1.5 * o(1.3), 1.6 * o(1.7)); p.eriça(1.2 * o(.4))
    for l, d in zip(LADOS, (0, .9)): p.mao(l, .4 * o(.4 + d), .5 * o(.6 + d), .5 * o(1.1 + d)); p.fecha(l, 3 * o(1.5 + d) + 1.5 * r)
    return p


# =================================================== parado e andando ===================================================
def idle(t):
    """Vigia como uma ave: a cabeça muda de lado aos trancos, os dedos se abrem um a um, a capa se ajeita nos ombros."""
    p = vivo(t); a = linha(t, (.9, 0), (1.12, 1), (2.5, 1), (2.75, 0)); b = linha(t, (3.6, 0), (3.85, 1), (4.5, 1), (4.7, 1.25), (5.4, 1.25), (5.7, 0)); q = morro(t, 6.2, 7.8)
    p.cabeca(-3 * a + 2 * b, 26 * a - 24 * b, 13 * a - 9 * b); p.tronco(2.5 * q, 4 * a - 4 * b); p.boca(-9 * morro(t, 1.1, 1.5) - 9 * morro(t, 1.55, 1.95) + 7 * q); p.bate(9 * q, -5 * q, 5 * q); p.eriça(9 * q)
    for l, d in (("_e", 2.7), ("_d", 5.3)):
        g = morro(t, d, d + 1.3); p.mao(l, 1.5 * g, 2.5 * g, -4 * g, 10 * g)
        for k in (1, 2, 3): h = morro(t, d + .12 * k, d + .12 * k + .7); p.soma(f"dedo{k}a" + l, 0, 0, sinal(l) * 16 * h); p.soma(f"dedo{k}b" + l, 0, 0, -sinal(l) * 26 * h)
    return p


FASE = {"_e": 0.0, "_d": .5}
def passo(f, A, d, H):
    """Onde está um pé na fase `f`: (z, altura, recolhimento da canela, inclinação do pé)."""
    f %= 1
    if f < d: u = f / d; return -A + 2 * A * u, 0.0, 0.0, 0.0
    u = (f - d) / (1 - d); m = 2 * A * (1 - d) / d; h = (2 * u ** 3 - 3 * u * u + 1) * A + (u ** 3 - 2 * u * u + u) * m + (3 * u * u - 2 * u ** 3) * -A + (u ** 3 - u * u) * m
    return h, H * math.sin(math.pi * u) ** 1.1, math.sin(math.pi * u ** .75), -math.sin(math.pi * min(1, u * 1.5)) * 1.0 + .45 * math.sin(math.pi * max(0, u * 1.6 - .6))
def anda(p, f, A, d, H, flex, giro):
    for l in LADOS: z, y, r, g = passo(f + FASE[l], A, d, H); p.pe(l, -1.0, y, z, flex * r, giro * g, -giro * .35 * min(0, g))
    return p
def walk(t):
    """Passo longo e silencioso, o corpo quase não sobe; os braços pendem meio passo atrás e a capa arrasta."""
    f = t / 1.5; p = Pose(); o = lambda a=0.0, n=1: onda(f * n, a); anda(p, f, AP, DUR_P, 6.5, 12, 24)
    p.corpo(-3, 4 * o(1.6), 2.0 * o(.2), .7 * o(.6, 2) - 2.2, 0, .8 * o(.2)); p.bacia(0, 2 * o(1.6)); p.tronco(-9 + 1.2 * o(1.1, 2), -8 * o(1.6), -2.5 * o(.2)); p.cabeca(9 - 1.6 * o(1.5, 2), 4.5 * o(1.6), .8 * o(.2)); p.boca(1.5 * o(1.4, 2)); p.costelas(1.5 + 1.5 * o(.3, 2)); p.saia(7, 0, f * 2, 4.5); p.asas("tras", .16 + .05 * o(.4, 2)); p.bate(2 * o(.5, 2), 3 * o(.9, 2), 3 * o(1.5, 2)); p.eriça(2 * o(.8, 2))
    for l, a in (("_e", 0), ("_d", math.pi)): s = onda(f, 1.25 + a); p.mao(l, 1.0, 2.0 + 1.2 * onda(f * 2, 1.4), -4 - 8 * s, 6); p.fecha(l, 6 + 6 * onda(f, .5 + a))
    return p
def run(t):
    """Corrida de predador: o tronco quase deitado, as garras baixas ao lado do corpo, prontas, e a capa solta para trás."""
    f = t / .65; p = Pose(); o = lambda a=0.0, n=1: onda(f * n, a); anda(p, f, AG, DUR_G, 13, 26, 40)
    p.corpo(-13 + 2 * o(.4, 2), 7 * o(1.6), 3 * o(.2), 1.9 * o(.2, 2) - 5.5, -2, 1.0 * o(.2)); p.tronco(-27 + 2.5 * o(1.0, 2), -12 * o(1.6), -3 * o(.2)); p.cabeca(35 - 3 * o(1.4, 2), 6 * o(1.6), 1.5 * o(.2)); p.boca(6 + 4 * o(1.6, 2)); p.costelas(4 + 2 * o(.4, 2)); p.saia(24, 0, f * 2, 9); p.asas("tras", .62 + .08 * o(.4, 2)); p.bate(7 * o(.5, 2), 4 * o(.9, 2), 8 * o(1.5, 2)); p.eriça(6 + 3 * o(.8, 2))
    for l, a in (("_e", 0), ("_d", math.pi)): s = onda(f, 1.25 + a); p.mao(l, 5 + 1.5 * s, 9 + 2 * onda(f * 2, 1.2), 2 - 9 * s, 24); p.fecha(l, 12 + 8 * onda(f, .5 + a), leque=9)
    return p
def fall(t):
    """No ar: as asas seguram a queda, abertas e trêmulas, e as pernas procuram o chão."""
    f = t / .8; p = Pose(); o = lambda a=0.0: onda(f, a); p.solto = 1; p.corpo(4 + 1.5 * o(), 0, 1.5 * o(.6)); p.tronco(-6 + 1.5 * o(.4)); p.cabeca(-9 + 2 * o(.9)); p.boca(9 + 2 * o(.4)); p.asas("aberta", 1); p.bate(9 + 5 * o(.3), 4 * o(1), 7 * o(1.1)); p.saia(-13, 0, f * 2, 7); p.costelas(5); p.eriça(8); p.bracos(9 + o(.5), 11 + 1.5 * o(.9), -5, 25); p.dedos(-6 + 4 * o(.4), leque=10); p.pe("_e", .5, 5 + o(), -4, 24, -24); p.pe("_d", .5, 2.5 + o(1), 4, 16, -30); return p
def land(t):
    """Cai agachado, uma das garras fincada no chão, a capa desce por último, e se ergue."""
    p = Pose(); a = K(t, (0, .4), (.1, 1), (.32, .9), (.7, .2), (1.0, 0)); i = impacto(t, .08); w = linha(t, (0, 1), (.14, .85), (.75, 0)); h = K(t, (0, .3), (.1, 1), (.4, 1), (.7, 0)); p.corpo(-13 * a + 2 * i, 0, 0, -17 * a + 1.5 * i, 3 * a); p.tronco(-30 * a + 2 * i); p.cabeca(33 * a - 5 * i); p.boca(8 * a); p.asas("aberta", w * .9); p.bate(18 * w * (1 - a) - 6 * a * w); p.saia(-12 * a, 0, t * 1.5, 5 * a); p.base(4 * a, 4.5 * a); p.eriça(8 * a)
    p.prende("_d", (13, 23, -19), h); p.aponta("_d", (.1, -1, -.25), (-1, 0, .2), h); p.fecha("_d", 6 * h, leque=14 * h); p.mao("_e", 10 * a, 9 * a, 6 * a, 30 * a); p.fecha("_e", -4 * a, leque=12 * a); return p


# ======================================================== esquivas ======================================================
def hop_back(t):
    """Salta para trás com uma batida de asas para a frente: some do alcance e já cai de frente para quem o seguia. 0,7 s."""
    p = Pose(); c = K(t, (0, 0), (.08, 1), (.18, 0)) if t < .18 else 0; v = K(t, (.06, 0), (.2, 1), (.44, .75), (.6, 0)) if .06 < t < .6 else 0; q = K(t, (.48, 0), (.58, 1), (.7, .0)) if t > .48 else 0; s = linha(t, (.04, 0), (.13, 1), (.2, 1), (.34, 0)); d = linha(t, (.13, 0), (.28, 1), (.46, .8), (.7, 0)); p.solto = v
    p.corpo(12 * v - 7 * q, 0, 0, -9 * c + 4 * v - 8 * q); p.tronco(-14 * c - 15 * v - 13 * q); p.cabeca(9 * c + 5 * v + 17 * q); p.boca(12 * v); p.asas("alta", s); p.asas("baixa", d); p.bate(0, 0, -10 * d); p.saia(-20 * v, 0, t * 3, 5); p.costelas(3 * v); p.eriça(12 * v); p.bracos(8 * v + 4 * q, 12 * v + 6 * q, -10 * v, 26 * v); p.dedos(-4 * v, leque=12 * v)
    p.pe("_e", 1, 6 * v, -8 * v - 3 * q, 24 * v, 10 * v); p.pe("_d", 1, 3 * v, -3 * v + 4 * q, 16 * v, 4 * v); return p
def side_step(t, s):
    """Desliza para um lado (`s` = 1: o esquerdo dele) com a asa de fora aberta como leme. 0,6 s."""
    p = Pose(); a = K(t, (0, 0), (.15, 1), (.34, .7), (.6, 0)); y = morro(t, .03, .42); fora, dentro = ("_d", "_e") if s > 0 else ("_e", "_d")
    p.corpo(-4 * a, -12 * s * a, 16 * s * a, -6 * a + 5 * y); p.tronco(-10 * a, -10 * s * a, 9 * s * a); p.cabeca(10 * a, 20 * s * a, -14 * s * a); p.asa(fora, "aberta", a); p.asa(dentro, "tras", .5 * a); p.saia(6 * a, -14 * s * a, t * 3, 4); p.eriça(8 * a); p.mao(fora, 11 * a, 12 * a, 2 * a, 26 * a); p.mao(dentro, 1 * a, 9 * a, -9 * a); p.dedos(3 * a, leque=10 * a)
    for l, d in ((dentro, .02), (fora, .1)): m = morro(t, d, d + .36); p.pe(l, (5 if l == dentro else -4) * a, 7 * m, 0, 22 * m, -14 * m)
    return p


# ================================================== golpes de corpo =====================================================
def garra(p, l, t, t0, forca=1.0):
    """Um golpe de garra: arma por cima do ombro, desce rasgando na diagonal e passa do meio; o impacto é em `t0`."""
    w = linha(t, (t0 - .32, 0), (t0 - .16, 1), (t0 + .16, 1), (t0 + .42, 0)) * forca
    c = caminho(t, (t0 - .32, (17, 70, -4)), (t0 - .11, (19, 93, 7)), (t0, (9, 54, -36)), (t0 + .08, (-6, 37, -29)), (t0 + .3, (-8, 37, -15))); d = caminho(t, (t0 - .3, (.4, -.6, -.6)), (t0 - .11, (.25, 1, .15)), (t0 - .02, (0, -.15, -1)), (t0 + .08, (-.65, -.45, -.6)), (t0 + .3, (-.4, -.9, -.2)))
    n = caminho(t, (t0 - .3, (-1, 0, -.3)), (t0 - .11, (-.3, 0, -1)), (t0, (-.55, -.8, -.2)), (t0 + .08, (-.4, -.5, .8)), (t0 + .3, (-.6, 0, .8))); p.prende(l, c, w); p.aponta(l, d, n, w); p.fecha(l, 9 * w, 0, 13 * w); return w
def attack_claw(t):
    """Garra direita: o tronco torce, o braço vem de cima e atravessa a frente aos 0,4 s. 0,85 s."""
    p = Pose(); a = K(t, (0, 0), (.27, 1), (.42, 0)) if t < .42 else 0; m = K(t, (.28, 0), (.44, 1), (.56, .85), (.85, 0)) if t > .28 else 0; garra(p, "_d", t, .4)
    p.corpo(-3 * a - 13 * m, -9 * a + 12 * m, 0, -2 * a - 9 * m, 3 * a - 7 * m); p.tronco(6 * a - 27 * m, -20 * a + 27 * m, -5 * a + 7 * m); p.cabeca(-2 * a + 33 * m, 24 * a - 30 * m, 5 * a); p.boca(12 * m); p.mao("_e", 4 * m + 2 * a, 7 * m, 7 * m - 8 * a, 14 * m); p.fecha("_e", 8, leque=6); p.asa("_d", "meia", .45 * a + .35 * m); p.bate(0, 6 * m); p.saia(7 * m, 0, t * 2, 3 * m); p.pe("_d", 1.5 * m, 5 * morro(t, .2, .42), -8 * m, 14 * morro(t, .2, .42)); p.pe("_e", 1 * m, 0, 3 * m); p.eriça(7 * m); return p
def clear(t, l):
    """Rasgo que abre caminho sem parar de andar: a garra sobe por fora do ombro e atravessa a parede à frente do peito. O jogo só usa o tronco e esse braço, por
    cima da passada; o impacto é aos 0,2 s. 0,5 s."""
    s = sinal(l); p = Pose(); a = K(t, (0, 0), (.1, 1), (.2, 0)) if t < .2 else 0; m = K(t, (.08, 0), (.22, 1), (.32, .85), (.5, 0)) if t > .08 else 0; w = linha(t, (0, 0), (.07, 1), (.34, 1), (.5, 0))
    p.tronco(3 * a - 9 * m, s * (-10 * a + 13 * m), s * (-2 * a + 3 * m)); p.cabeca(9 * m, s * (9 * a - 12 * m)); p.boca(10 * m); p.eriça(5 * m)
    p.prende(l, caminho(t, (0, (17, 60, -8)), (.11, (21, 86, -4)), (.2, (11, 56, -34)), (.27, (-3, 41, -30)), (.5, (4, 42, -16))), w); p.aponta(l, caminho(t, (0, (.4, -.6, -.6)), (.11, (.3, .9, -.3)), (.2, (0, -.2, -1)), (.28, (-.6, -.5, -.6)), (.5, (-.2, -1, -.2))), caminho(t, (0, (-1, 0, -.3)), (.11, (-.4, -.2, -1)), (.2, (-.6, -.8, -.1)), (.28, (-.4, -.5, .8)), (.5, (-.8, 0, .5))), w); p.fecha(l, 9 * w, 0, 13 * w); return p
def attack_claws(t):
    """As duas garras: ergue os braços e as asas, mergulha e rasga em X aos 0,55 s. 1,1 s."""
    p = Pose(); a = K(t, (0, 0), (.36, 1), (.46, .9), (.57, 0)) if t < .57 else 0; m = K(t, (.42, 0), (.58, 1), (.74, .9), (1.1, 0)) if t > .42 else 0; i = impacto(t, .57, .7)
    for l in LADOS: garra(p, l, t, .55)
    p.corpo(6 * a - 13 * m, 0, 0, 1.5 * a - 9 * m + i, 4 * a - 9 * m); p.tronco(13 * a - 32 * m + 2 * i); p.cabeca(-3 * a + 35 * m); p.boca(6 * a + 16 * m); p.asas("alta", .9 * a); p.asas("baixa", .7 * m); p.saia(-6 * a + 10 * m, 0, t * 2, 4 * m); p.costelas(5 * a); p.base(1 * a + 3 * m, 5 * m); p.pe("_e", 0, 5 * morro(t, .34, .56), 0, 14 * morro(t, .34, .56)); p.eriça(12 * a + 6 * m); return p
def attack_peck(t):
    """Bicada: recolhe o pescoço, abre o bico e crava aos 0,45 s, como uma garça. 0,9 s."""
    p = Pose(); a = K(t, (0, 0), (.3, 1), (.37, 1.02), (.46, 0)) if t < .46 else 0; m = K(t, (.35, 0), (.45, 1), (.55, .94), (.9, 0)) if t > .35 else 0; i = impacto(t, .45, .8)
    p.corpo(6 * a - 14 * m, 0, 0, -1 * a - 8 * m, 4 * a - 9 * m); p.tronco(9 * a - 40 * m + i); p.cabeca(30 * a + 7 * m + 3 * i, 0, 7 * a, pesc=26 * a - 24 * m); p.boca(16 * a - 24 * linha(t, (.4, 0), (.46, 1), (.62, 1), (.85, 0))); p.bracos(4 * a + 6 * m, 3 * a + 9 * m, 3 * a + 11 * m, 14 * m); p.dedos(8 * m, leque=8 * m); p.asas("tras", .5 * m); p.saia(9 * m, 0, t * 2, 3 * m); p.base(1 * m, 5 * m); p.pe("_e", 0, 4 * morro(t, .25, .45), 0, 12 * morro(t, .25, .45)); p.eriça(14 * a); return p
def attack_wings(t):
    """Quem está às costas: abre as asas de uma vez e as bate para trás aos 0,45 s. 1,0 s."""
    p = Pose(); a = K(t, (0, 0), (.3, 1), (.38, 1), (.46, .2), (.55, 0)) if t < .55 else 0; m = K(t, (.32, 0), (.46, 1), (.6, .9), (1.0, 0)) if t > .32 else 0; i = impacto(t, .46, .8)
    p.corpo(5 * a - 12 * m, 0, 0, -3 * a - 5 * m, -2 * m); p.tronco(5 * a - 20 * m + i); p.cabeca(4 * a + 26 * m, 34 * a - 8 * m, 6 * a); p.boca(12 * m); p.asas("baixa", a); p.asas("tras", 0); p.asas("aberta", m); p.bate(-3 * m + 3 * i, 44 * m, 9 * m); p.bracos(3 * a + 3 * m, 5 * m, -9 * a - 3 * m, 10 * m); p.dedos(8 * a, leque=8 * m); p.saia(14 * m, 0, t * 3, 6 * m); p.base(3 * m + 1 * a, 2 * m); p.eriça(15 * m); return p


# ====================================================== habilidades =====================================================
def skill_spikes(t):
    """Espetos: crava as garras no chão (0,75 s: as poças abrem) e arranca o sangue para cima (1,25 s: os espetos saem). 2,0 s."""
    p = Pose(); a = linha(t, (0, 0), (.6, 1), (1.1, 1), (1.24, 0)); m = K(t, (1.08, 0), (1.25, 1), (1.5, .85), (2.0, 0)) if t > 1.08 else 0; i = impacto(t, .72, .8); tr = treme(t, 7) * linha(t, (.72, 0), (.85, 1), (1.1, 1), (1.2, 0))
    p.corpo(-12 * a + 7 * m, 0, 0, -20 * a + 1.5 * m + .8 * i, 4 * a); p.tronco(-37 * a + 15 * m + i + .4 * tr); p.cabeca(42 * a - 6 * m, 0, tr); p.boca(6 * a + 18 * m); p.costelas(5 * a + 9 * m); p.asas("tras", .55 * a); p.asas("aberta", .8 * m); p.bate(12 * m); p.saia(-9 * a + 4 * m, 0, t * 1.5, 4); p.base(5 * a + 2 * m, 2 * a); p.eriça(8 * a + 13 * m)
    for l in LADOS:
        w = linha(t, (.15, 0), (.6, 1), (1.6, 1), (2.0, 0)); p.prende(l, caminho(t, (.2, (17, 50, -14)), (.52, (17, 38, -20)), (.72, (13, 21.5, -21)), (1.1, (13, 22 + .4 * tr, -21)), (1.25, (18, 90, -20)), (1.6, (19, 86, -14))), w); p.aponta(l, caminho(t, (.3, (0, -1, -.3)), (1.1, (0, -1, -.15)), (1.25, (.2, .9, -.6)), (1.6, (.3, 1, -.3))), (-.6, 0, .9), w); p.fecha(l, 10 * w + 6 * a, leque=14 * w)
    return p
def skill_jet(t):
    """Jato: junta o sangue entre as mãos junto do coração e, dos 0,75 aos 3,25 s, empurra as palmas para a frente. 3,5 s."""
    p = Pose(); a = K(t, (0, 0), (.5, 1), (.66, 1), (.78, 0)) if t < .78 else 0; m = linha(t, (.64, 0), (.78, 1), (3.22, 1), (3.5, 0)); i = impacto(t, .77, 1.0); tr = treme(t, 8) * m; q = linha(t, (0, 0), (.3, 1), (3.2, 1), (3.5, 0))
    p.corpo(4 * a - 8 * m + .2 * tr, 0, .25 * tr, -4 * a - 7 * m, 3 * a - 1 * m); p.tronco(-13 * a - 5 * m + 2 * i + .3 * tr); p.cabeca(5 * a + 11 * m, 0, .8 * tr); p.boca(4 * a + 17 * m + .8 * tr); p.costelas(12 * a + 40 * m + tr); p.coracao(.12 * m * max(0, onda(t * 2.6)) + .1 * a); p.asas("meia", .4 * a + .8 * m); p.bate(1.4 * tr, 8 * m, 0); p.saia(10 * m, 0, t * 2.5, 5 * m); p.base(2 * a + 4 * m, 6 * m); p.eriça(6 * a + 10 * m + tr)
    for l, d in zip(LADOS, (0, .7)): rec = 1.1 * onda(t * 5, d) * m + 3 * i; p.prende(l, caminho(t, (0, (14, 58, -14)), (.5, (8, 66, -16)), (.66, (8, 67, -14)), (.78, (9.5, 70, -31)), (3.2, (9.5, 70, -31)), (3.5, (14, 56, -16))) + (0, .3 * tr, rec), q); p.aponta(l, caminho(t, (0, (0, -1, -.4)), (.5, (-.2, .5, -.9)), (.78, (.28, 1, -.12)), (3.2, (.28, 1, -.12)), (3.5, (0, -.6, -1))), caminho(t, (0, (-1, 0, 0)), (.5, (-1, 0, 0)), (.78, (0, .05, -1)), (3.2, (0, .05, -1)), (3.5, (-1, 0, 0))), q); p.fecha(l, 14 * a - 6 * m, leque=8 * a + 15 * m)
    return p
def envolto(p, w, t=0.0):
    """Embrulhado nas asas: braços cruzados no peito, cabeça baixa, joelhos dobrados."""
    p.asas("casulo", w); p.corpo(-3 * w, 0, 0, -11 * w, 1 * w); p.tronco(-20 * w); p.cabeca(-12 * w); p.boca(-16 * w); p.base(-1.5 * w, 1 * w); p.saia(-3 * w, 0, t, 1.5 * w)
    for l, z in zip(LADOS, (-11, -9)): p.prende(l, (-2, 58, z + 3), w, True); p.aponta(l, (-.8, .6, -.1), (0, 0, 1), w); p.fecha(l, 12 * w)
    return p
def portal_in(t):
    """Embrulha-se nas asas e afunda na poça (quem desce é a entidade). 0,7 s."""
    p = envolto(Pose(), linha(t, (0, 0), (.34, 1)), t); p.corpo(0, -40 * suave(t / .7)); return p
def portal_out(t):
    """Sobe embrulhado (até 0,7 s) e abre as asas de uma vez, garras prontas. 1,2 s."""
    w = linha(t, (.42, 1), (.62, 0)); m = K(t, (.44, 0), (.66, 1), (.82, .9), (1.2, 0)) if t > .44 else 0; p = envolto(Pose(), w, t); p.corpo(5 * m, 40 * (1 - suave(t / .55)), 0, 1.5 * m); p.tronco(10 * m); p.cabeca(9 * m); p.boca(22 * m); p.costelas(12 * m); p.asas("aberta", m); p.bate(9 * m); p.bracos(11 * m, 14 * m, -8 * m, 25 * m); p.dedos(-4 * m, leque=14 * m); p.eriça(15 * m); p.saia(-6 * m, 0, t * 2, 4 * m); return p
def portal_dive(t):
    """Da poça no alto: cai reto de cabeça, garras à frente, e as crava no chão (0,7 s); dá a cambalhota por cima das mãos e cai de pé, agachado (1,1 s). 1,5 s."""
    g = K(t, (0, 180), (.7, 180), (.78, 172), (1.04, 14), (1.13, -6), (1.5, 0)); v = linha(t, (.8, 1), (1.02, 0)); s = linha(t, (.94, 1), (1.1, 0)); q = K(t, (.98, 0), (1.12, 1), (1.24, .85), (1.5, 0)) if t > .98 else 0; c = morro(t, .68, .9); p = Pose(); p.solto = s
    p.corpo(g - 6 * q, 0, 0, -16 * q + impacto(t, 1.12), 3 * q); p.tronco(-4 * v - 28 * q - 9 * c); p.cabeca(24 * v + 32 * q); p.boca(9 * v + 12 * q); p.asas("tras", .85 * v); p.asas("manto", linha(t, (.44, 1), (.64, 0))); p.asas("aberta", linha(t, (.84, 0), (1.02, .95), (1.16, .7), (1.45, 0))); p.bate(14 * morro(t, .86, 1.2)); p.saia(12 * s - 9 * q, 0, t * 3, 5); p.base(5 * q, 4 * q); p.eriça(10 * v)
    for l in LADOS: p.prende(l, (9, 104 - 7 * c, -10), v, True); p.fecha(l, 5 * v + 10 * c, leque=12); p.prende(l, (18, 40, -20), q); p.aponta(l, (.2, -.8, -.6), (-1, 0, 0), q); p.pe(l, 1.5 * s, 2 * s, 5 * s, (10 + 26 * morro(t, .72, 1.1)) * s, -34 * s)
    if s > .001:       # o ponto mais baixo dele toca o chão, com um salto quando se solta das mãos
        y = copy.deepcopy(p).resolve().ponta_baixa(CANTOS); p.corpo(py=(5 * morro(t, .84, 1.1) - y) * s)
    return p
def skill_slash(t):
    """Cortes: garra direita (0,8 s), garra esquerda (1,3 s) e as duas em cruz (1,9 s), cada uma soltando a sua lâmina. 2,4 s."""
    p = Pose(); d, e, x = (K(t, (t0 - .3, 0), (t0 - .1, -1), (t0 + .05, 1), (t0 + .16, .8), (t0 + f, 0)) if t0 - .3 < t < t0 + f else 0 for t0, f in ((.8, .4), (1.3, .42), (1.9, .5))); g = linha(t, (0, 0), (.4, 1), (2.05, 1), (2.4, 0))
    garra(p, "_d", t, .8); garra(p, "_e", t, 1.3)
    for l in LADOS: garra(p, l, t, 1.9)
    y = d - e; b = max(0, x); a = max(0, -x); p.corpo(-6 * g + 6 * a - 8 * b, 10 * y, 0, -7 * g - 5 * b, -3 * g - 3 * b); p.tronco(-15 * g + 16 * a - 17 * b, 22 * y, 6 * y); p.cabeca(19 * g - 9 * a + 14 * b, -24 * y); p.boca(9 * g + 9 * b); p.costelas(6 * g); p.asas("meia", .55 * g * (1 - a)); p.asas("alta", .8 * a); p.asas("baixa", .75 * b); p.saia(6 * g, -5 * y, t * 2, 4 * g); p.base(3 * g, 4 * d - 4 * e + 5 * b); p.eriça(8 * g + 6 * a)
    return p
def ergue(p, t, w, tr=0.0):
    """Os dois braços erguidos ao lado da galhada, palmas para dentro: o sangue se junta entre os chifres."""
    for l in LADOS: p.prende(l, (19, 96 + tr, -4), w); p.aponta(l, (-.15, 1, -.1), (-1, 0, -.2), w); p.fecha(l, 7 * w, leque=10 * w)
    p.corpo(3 * w, 0, 0, -2.5 * w); p.tronco(9 * w); p.cabeca(4 * w); p.boca(8 * w); p.costelas(42 * w); p.coracao(.1 * w * max(0, onda(t * 2.2))); p.asas("aberta", .75 * w); p.bate(5 * w + 3 * w * onda(t * .8)); p.saia(3 * w, 0, t * 1.4, 3 * w); p.base(2.5 * w, 2 * w); p.eriça(10 * w); return p
LANCES = (1.5, 1.75, 2.0, 2.25, 2.5)
def skill_spears(t):
    """Lanças: nascem entre os chifres (0,25 s) e, a partir de 1,5 s, uma a cada 0,25 s, a mão de cada lado as arremessa. 3,0 s."""
    p = Pose(); w = linha(t, (0, 0), (.45, 1), (2.6, 1), (3.0, 0)); ergue(p, t, w, .5 * onda(t * 1.6))
    for k, t0 in enumerate(LANCES):
        l = "_d" if k % 2 == 0 else "_e"; m = K(t, (t0 - .2, 0), (t0, 1), (t0 + .1, .9), (t0 + .3, 0)) if t0 - .2 < t < t0 + .3 else 0
        if m > 0: s = sinal(l); p.prende(l, (11, 78, -31), m); p.aponta(l, (0, .1, -1), (-.3, -1, 0), m); p.fecha(l, -8 * m); p.tronco(-13 * m, 11 * s * m); p.cabeca(5 * m, -9 * s * m); p.corpo(-3 * m, 3 * s * m, 0, -1.5 * m, -2 * m)
    return p
def skill_great(t):
    """A lança gigante: ergue as lanças, junta as mãos no alto e elas se fundem (até 2,1 s); aos 2,8 s arremessa com o corpo inteiro. 3,5 s."""
    p = Pose(); w = linha(t, (0, 0), (.45, 1), (2.62, 1), (2.8, 0)); j = linha(t, (1.45, 0), (2.0, 1), (2.66, 1), (2.8, 0)); a = K(t, (2.2, 0), (2.62, 1), (2.8, 0)) if 2.2 < t < 2.8 else 0; m = K(t, (2.66, 0), (2.82, 1), (3.02, .9), (3.5, 0)) if t > 2.66 else 0; tr = treme(t, 7) * j
    ergue(p, t, w, .5 * onda(t * 1.6))
    for l in LADOS: p.prende(l, (6, 107 + .4 * tr, 0 + 7 * a), j); p.aponta(l, (.35, 1, .1), (-1, .5, 0), j); p.prende(l, (9, 66, -31), m); p.aponta(l, (0, -.15, -1), (-.3, -1, 0), m); p.fecha(l, -8 * m, leque=10 * m)
    p.corpo(5 * a - 12 * m + .2 * tr, 0, 0, -3 * j - 7 * m, 4 * a - 7 * m); p.tronco(11 * a - 26 * m + .3 * tr); p.cabeca(5 * j - 8 * a + 27 * m); p.boca(8 * j + 12 * m); p.asas("alta", .8 * a); p.asas("baixa", .7 * m); p.costelas(8 * m); p.base(2 * j + 3 * m, 5 * m); p.pe("_e", 0, 5 * morro(t, 2.6, 2.82), 0, 14 * morro(t, 2.6, 2.82)); p.eriça(6 * j + 8 * m); return p
def skill_recall(t):
    """Chama de volta as lanças fincadas: estende as mãos e, aos 0,45 s, puxa com força para o peito. 1,1 s."""
    p = Pose(); a = linha(t, (0, 0), (.3, 1), (.38, 1), (.5, 0)); m = K(t, (.36, 0), (.52, 1), (.7, .85), (1.1, 0)) if t > .36 else 0; q = linha(t, (0, 0), (.25, 1), (.75, 1), (1.1, 0))
    p.corpo(-7 * a + 6 * m, 0, 0, -4 * a - 4 * m, -4 * a + 4 * m); p.tronco(-13 * a + 14 * m); p.cabeca(15 * a - 4 * m); p.boca(4 * a + 16 * m); p.costelas(10 * a + 16 * m); p.asas("meia", .5 * a); p.asas("aberta", .7 * m); p.saia(6 * a - 5 * m, 0, t * 2, 3 * q); p.base(2 * q, 4 * a - 3 * m); p.eriça(6 * a + 10 * m)
    for l in LADOS: p.prende(l, caminho(t, (0, (14, 58, -12)), (.3, (15, 75, -31)), (.38, (15, 75, -31)), (.52, (15, 62, 5)), (.75, (15, 60, 4)), (1.1, (15, 54, -4))), q); p.aponta(l, caminho(t, (0, (0, -.6, -1)), (.3, (.15, .15, -1)), (.38, (.15, .15, -1)), (.52, (.1, .5, -1)), (1.1, (0, -1, -.4))), (-.3, 1, .1), q); p.fecha(l, 2 * a + 30 * m, leque=14 * a)
    return p
def skill_tentacles(t):
    """Tentáculos: estende as mãos com as palmas para cima (0,6 s: eles saem) e fecha os punhos, puxando (1,0 s). 2,0 s."""
    p = Pose(); a = K(t, (0, 0), (.3, 1), (.42, 1), (.56, 0)) if t < .56 else 0; m = linha(t, (.44, 0), (.6, 1), (1.6, 1), (2.0, 0)); g = linha(t, (.85, 0), (1.05, 1), (1.6, 1), (1.95, 0)); q = linha(t, (0, 0), (.25, 1), (1.6, 1), (2.0, 0)); tr = treme(t, 6) * g
    p.corpo(3 * a - 6 * m, 0, .3 * tr, -4 * a - 6 * m, 2 * a - 3 * m + 3 * g); p.tronco(-10 * a - 12 * m + 8 * g); p.cabeca(2 * a + 16 * m - 3 * g, 0, 9 * g); p.boca(4 * a + 6 * m + 7 * g); p.costelas(10 * a + 40 * m); p.coracao(.12 * m * max(0, onda(t * 2.4))); p.asas("meia", .7 * m); p.bate(0, 6 * g); p.saia(5 * m, 0, t * 1.6, 4 * m); p.base(1 * a + 3 * m, 3 * m); p.eriça(9 * m)
    for l in LADOS: p.prende(l, caminho(t, (0, (14, 56, -10)), (.35, (4, 62, -13)), (.6, (15, 50, -30)), (.85, (15, 51, -30)), (1.05, (12, 62, -23)), (1.6, (12, 62, -23)), (2.0, (14, 54, -8))) + (0, .4 * tr, 0), q); p.aponta(l, caminho(t, (0, (0, -1, -.3)), (.35, (-.6, .2, -.8)), (.6, (.1, -.15, -1)), (1.05, (-.1, .45, -1)), (1.6, (-.1, .45, -1)), (2.0, (0, -1, -.3))), (-.2, 1, 0), q); p.fecha(l, -6 * m * (1 - g) + 36 * g, leque=12 * m * (1 - g))
    return p
def skill_glide(t):
    """Rasante: agacha e ergue as asas (0,6 s), plana deitado no ar com as garras rasgando (até 1,8 s) e pousa correndo. 2,5 s."""
    c = K(t, (0, 0), (.45, 1), (.54, 1), (.66, 0)) if t < .66 else 0; v = linha(t, (.54, 0), (.76, 1), (1.62, 1), (1.86, 0)); q = K(t, (1.7, 0), (1.88, 1), (2.08, .7), (2.5, 0)) if t > 1.7 else 0; f = onda(t * 1.6, .8); p = Pose(); p.solto = v
    p.corpo(-8 * c - 66 * v - 6 * q, 0, 4 * v * onda(t * 1.1), -17 * c - 19 * v - 13 * q, 3 * c); p.tronco(-22 * c - 6 * v - 22 * q); p.cabeca(24 * c + 64 * v + 26 * q); p.boca(6 * c + 16 * v + 6 * q); p.costelas(6 * v); p.asas("alta", c); p.asas("aberta", max(v, .8 * q)); p.bate(20 * morro(t, .58, .9) - 6 * v + 9 * f * v + 26 * q, 0, 6 * f * v); p.saia(-6 * c + 14 * v - 8 * q, 0, t * 3, 7 * v); p.base(4 * c + 3 * q - 2 * v, 3 * c + 5 * q); p.eriça(8 * c + 6 * v)
    for l, d in zip(LADOS, (0, .9)): r = onda(t * 1.7, d); p.mao(l, 6 * c, 9 * c, 9 * c, 20 * c); p.prende(l, (13 + 3 * r, 11 + 4 * r, -44 - 5 * r), v); p.aponta(l, (-.1 - .3 * r, -.45, -1), (-.7, -.7, .2), v); p.fecha(l, 7 * v, leque=15 * v); p.pe(l, -1 * v, 1 * v, 2 * v, 6 * v, -52 * v)
    return p
def skill_rain(t):
    """Chuva Negra: recolhe-se e abre tudo para o céu, asas, braços e bico (1,0 s: começa a chover). 2,2 s."""
    p = Pose(); a = K(t, (0, 0), (.45, 1), (.62, 1), (.84, 0)) if t < .84 else 0; m = linha(t, (.66, 0), (.98, 1), (1.7, 1), (2.2, 0)); tr = treme(t, 7) * m; i = impacto(t, .98, .7)
    p.corpo(-4 * a + 8 * m + .2 * tr, 0, .3 * tr, -12 * a + 2 * m); p.tronco(-24 * a + 20 * m + i); p.cabeca(-12 * a + 24 * m + tr); p.boca(-9 * a + 26 * m); p.costelas(5 * a + 48 * m); p.coracao(.18 * m * max(0, onda(t * 2.4))); p.asas("manto", .35 * a); p.asas("alta", m); p.bate(-14 * m + 2 * tr); p.saia(-5 * a + 6 * m, 0, t * 2, 4 * m); p.base(3 * m, 1 * m); p.eriça(5 * a + 18 * m)
    for l in LADOS: p.prende(l, (3, 60, -11), a, True); p.fecha(l, 14 * a - 6 * m, leque=15 * m); p.prende(l, (23, 98, -7), m); p.aponta(l, (.35, 1, -.2), (0, .3, -1), m)
    return p
def skill_raise(t):
    """Exangues: a palma para cima sobe devagar (0,7 s: as poças se levantam). 1,2 s."""
    p = Pose(); q = linha(t, (0, 0), (.25, 1), (.9, 1), (1.2, 0)); m = linha(t, (.2, 0), (.72, 1), (.95, 1), (1.2, 0)); p.corpo(-3 * q + 4 * m, -5 * q, 0, -5 * q + 4 * m); p.tronco(-10 * q + 12 * m, -9 * q); p.cabeca(4 * q + 3 * m, 12 * q, 8 * m); p.boca(9 * m); p.asa("_d", "meia", .7 * q); p.eriça(9 * m); p.saia(0, 0, t, 2 * q); p.base(1.5 * q, -3 * q)
    p.prende("_d", caminho(t, (0, (14, 52, -8)), (.25, (14, 40, -25)), (.72, (15, 80, -27)), (1.2, (15, 60, -10))), q); p.aponta("_d", caminho(t, (0, (0, -1, -.3)), (.25, (.1, -.4, -1)), (.72, (.1, .25, -1)), (1.2, (0, -1, -.3))), (-.2, 1, 0), q); p.fecha("_d", 6 * q + 12 * m, leque=12 * q); p.mao("_e", 4 * q, 3 * q, 5 * q, 12 * q); return p
def skill_drain(t):
    """Dreno: agarra com as duas mãos (0,5 s), ergue a presa, crava o bico (1,0 s) e bebe até 4,2 s; então a joga longe. 4,7 s."""
    p = Pose(); a = K(t, (0, 0), (.3, 1), (.38, 1), (.5, 0)) if t < .5 else 0; m = linha(t, (.36, 0), (.5, 1), (.62, 1), (.95, 0)); h = linha(t, (.62, 0), (.95, 1), (4.1, 1), (4.3, 0)); b = linha(t, (.92, 0), (1.04, 1), (4.05, 1), (4.18, 0)); j = K(t, (4.08, 0), (4.3, 1), (4.42, .8), (4.7, 0)) if t > 4.08 else 0; g = .5 + .5 * onda((t - 1.04) * 2.5, math.pi / 2) if b else 0; q = linha(t, (0, 0), (.25, 1), (4.35, 1), (4.7, 0))
    p.corpo(3 * a - 13 * m - 3 * h - 6 * j, 9 * j, 0, -2 * a - 9 * m - 5 * h, 3 * a - 9 * m + 1 * h); p.tronco(8 * a - 26 * m - 11 * h - 3 * b * g - 9 * j, 20 * j); p.cabeca(6 * a + 30 * m + 26 * h * (1 - b) - 5 * b - 7 * b * g + 20 * j, 0, 6 * b); p.boca(14 * a + 9 * m + 22 * h * (1 - b) + 2 * b - 5 * b * g + 14 * j); p.costelas(20 * h + 5 * g * b); p.coracao(.22 * b * g); p.asas("alta", .7 * a); p.asas("baixa", .75 * m); p.asas("manto", .45 * h); p.asas("aberta", .7 * j); p.saia(8 * m, 0, t * 1.5, 3); p.base(2 * m + 3 * h, 5 * m + 2 * h); p.eriça(9 * a + 5 * h + 5 * g * b)
    for l in LADOS: p.prende(l, caminho(t, (0, (14, 56, -10)), (.32, (22, 66, -12)), (.5, (12, 44, -34)), (.62, (8, 44, -33)), (.95, (7.5, 63, -31)), (4.1, (7.5, 63, -31)), (4.3, (16, 60, -36)), (4.7, (15, 54, -8))) + (0, .8 * g * b, .8 * g * b), q); p.aponta(l, caminho(t, (0, (0, -1, -.3)), (.32, (.6, .1, -.8)), (.5, (0, 0, -1)), (.95, (-.25, .1, -1)), (4.1, (-.25, .1, -1)), (4.3, (.3, .1, -1)), (4.7, (0, -1, -.3))), (-1, 0, -.1), q); p.fecha(l, -6 * a + 15 * m + 16 * h - 8 * j, leque=12 * a + 6 * h)
    return p
def skill_cocoon(t):
    """Casulo: ajoelha, fecha as asas em volta de tudo (0,5 s) e absorve; a cada batida do coração o casulo incha. 4,0 s."""
    w = linha(t, (0, 0), (.45, 1)); b = max(0, onda(t * 1.4)) ** 2 * w; p = envolto(Pose(), w, t); p.corpo(-2 * w, 0, 0, -9 * w + .6 * b); p.tronco(-9 * w + 3 * b); p.cabeca(-8 * w + 2 * b); p.bate(2.5 * b, 0, 2 * b); p.coracao(.35 * b); p.eriça(6 * b); p.base(1.5 * w, 3 * w); return p
def skill_burst(t):
    """O casulo se abre: as asas estouram para fora (0,2 s) e tudo o que ele absorveu volta em espetos. 1,2 s."""
    w = linha(t, (0, 1), (.08, 1.0), (.18, 0)); m = K(t, (.08, 0), (.2, 1), (.5, .9), (1.2, 0)) if t > .08 else 0; i = impacto(t, .2, 1.1); p = envolto(Pose(), w, t); p.corpo(-2 * w + 6 * m, 0, 0, -9 * w - 1 * m + i); p.tronco(-9 * w + 19 * m + 2 * i); p.cabeca(-8 * w + 13 * m); p.boca(28 * m); p.costelas(34 * m); p.coracao(.2 * m); p.asas("aberta", m); p.bate(9 * m + 3 * i, 10 * m); p.bracos(15 * m, 21 * m, -5 * m, 28 * m); p.dedos(-6 * m, leque=16 * m); p.base(1.5 * w + 4 * m, 3 * w); p.saia(-9 * m, 0, t * 3, 6 * m); p.eriça(20 * m); return p
def skill_frenzy(t):
    """Frenesi de Sede: encolhe tremendo, as garras cravadas no próprio peito, e aos 0,8 s se abre num guincho. 1,8 s."""
    p = Pose(); a = K(t, (0, 0), (.35, 1), (.66, 1), (.8, 0)) if t < .8 else 0; m = K(t, (.66, 0), (.82, 1), (1.35, .9), (1.8, 0)) if t > .66 else 0; tr = treme(t, 9) * (a + .8 * m); i = impacto(t, .82, .8)
    p.corpo(-5 * a + 3 * m + .4 * tr, 0, .6 * tr, -13 * a - 4 * m); p.tronco(-32 * a + 14 * m + i + .6 * tr); p.cabeca(-9 * a + 21 * m + tr, 1.5 * tr, 2 * tr); p.boca(-12 * a + 30 * m + .7 * tr); p.costelas(18 * a + 45 * m + tr); p.coracao(.15 * a + .3 * m); p.asas("tras", .5 * a); p.asas("aberta", m); p.bate(7 * m + 2 * tr, 8 * m); p.saia(-5 * a, 0, t * 3, 5); p.base(2 * a + 4 * m, 2 * m); p.eriça(9 * a + 22 * m)
    for l in LADOS: p.prende(l, (4, 65, -13), a, True); p.aponta(l, (-.8, .2, .6), (0, 0, 1), a); p.fecha(l, 16 * a - 4 * m, leque=14 * m); p.prende(l, (24, 62, -12), m); p.aponta(l, (.5, -.3, -.9), (-.2, .9, -.2), m)
    return p
def stagger(t):
    """O coração foi atingido: é jogado para trás, cai sobre um joelho com as costelas escancaradas e a mão no peito. 2,5 s."""
    p = Pose(); b = K(t, (0, 0), (.1, 1), (.4, .3), (.66, 0)) if t < .66 else 0; q = linha(t, (.25, 0), (.7, 1), (2.0, 1), (2.5, 0)); i = impacto(t, .72, .9) * q; h = onda(t * 1.6) * q
    p.corpo(15 * b - 5 * q, 5 * b, 5 * q, -2 * b - 19 * q + 1.2 * i, 6 * b + 2 * q); p.tronco(19 * b - 21 * q + 2 * h, 10 * q, 4 * q); p.cabeca(26 * b - 6 * q + 3 * h, -11 * q, -10 * q); p.boca(26 * b + 14 * q + 3 * h); p.costelas(50 * b + 52 * q + 3 * h); p.coracao(.25 * b + .12 * q * max(0, onda(t * 3))); p.asas("aberta", .6 * b); p.asas("meia", .75 * q); p.bate(-14 * q + 2 * h); p.saia(-8 * b - 7 * q, 0, t, 3); p.pe("_e", 3 * q, 5 * morro(t, 0, .35), -8 * q - 5 * b, 14 * morro(t, 0, .35)); p.pe("_d", 2 * q, 0, 11 * q, 0, -22 * q, 16 * q); p.eriça(-9 * q + 12 * b)
    p.mao("_e", 13 * b, 17 * b, -9 * b, 25 * b); p.prende("_e", (4, 61, -17), q, True); p.aponta("_e", (-.9, .2, .1), (0, 0, 1), q); p.prende("_d", (21, 24, -12), q); p.aponta("_d", (.2, -1, -.3), (-1, 0, 0), q); p.mao("_d", 13 * b, 17 * b, -9 * b, 25 * b); p.fecha("_d", 5 * q, leque=13 * q + 10 * b); p.fecha("_e", 13 * q, leque=10 * b); return p
def arrive(t):
    """Emerge da poça do Pentagrama embrulhado nas asas (0 a 3 s, quem sobe é a entidade), abre-as devagar e guincha (3,6 s). 4,6 s."""
    w = linha(t, (2.7, 1), (3.35, 0)); m = linha(t, (2.85, 0), (3.6, 1), (4.05, 1), (4.6, 0)); r = linha(t, (3.4, 0), (3.62, 1), (4.05, 1), (4.4, 0)); tr = treme(t, 7) * r; p = envolto(Pose(), w, t); p.corpo(-2 * w + 5 * m, 24 * w * onda(t / 6), .3 * tr, -5 * w + 2 * m); p.tronco(-6 * w + 9 * m + 6 * r + .4 * tr); p.cabeca(-6 * w + 6 * m + 14 * r + tr); p.boca(26 * r - 4 * m); p.costelas(16 * m + 24 * r); p.coracao(.12 * max(0, onda(t * 1.5)) + .15 * r); p.asas("aberta", m); p.bate(16 * m + 2 * tr - 6 * r); p.saia(-4 * m, 0, t, 2.5); p.base(2 * m); p.eriça(8 * m + 13 * r)
    for l in LADOS: p.prende(l, (22, 60 + 12 * r, -12), m); p.aponta(l, (.6, -.5 + .9 * r, -.6), (-.1, .7, -.6), m); p.fecha(l, 8 * m - 10 * r, leque=14 * m)
    return p
def death(t):
    """O coração rebenta: as costelas se escancaram, as asas perdem a força, cai de joelhos, tenta segurar o sangue e tomba para a frente. 3 s."""
    p = Pose(); s = K(t, (0, 0), (.24, 1), (.55, .8), (.95, 0)) if t < .95 else 0; q = linha(t, (.6, 0), (1.15, 1)); c = linha(t, (1.75, 0), (2.4, 1)); u = q * (1 - c); i = impacto(t, 1.12, .9) + impacto(t, 2.38, .8); tr = treme(t, 5) * linha(t, (.1, 0), (.3, 1), (1.7, .5), (2.1, 0))
    p.corpo(9 * s - 4 * q - 22 * c, 0, 3 * q + 7 * c, -21 * q - 3 * c + i, 5 * s + 6 * q); p.tronco(20 * s - 16 * q - 26 * c + .6 * tr, 0, 5 * c); p.cabeca(24 * s + 10 * u - 16 * c + tr, 9 * c, -12 * c); p.boca(28 * s + 14 * u - 3 * c); p.costelas(58 * linha(t, (0, 0), (.2, 1), (3, .85))); p.coracao(.5 * s - .35 * c); p.asas("aberta", s); p.asas("meia", q); p.bate(-16 * q - 14 * c, 8 * q, -8 * c); p.saia(-6 * s - 9 * q, 0, t, 2); p.eriça(18 * s - 14 * q)
    for l, z in zip(LADOS, (4, 8)): p.pe(l, 2 * q, 2 * q, z * q, 0, -26 * q, 20 * q); p.mao(l, 12 * s, 17 * s, -7 * s, 26 * s); p.prende(l, (4, 62, -15), u, True); p.aponta(l, (-.9, .3, .1), (0, 0, 1), u); p.fecha(l, 12 * q, leque=14 * s)
    p.prende("_e", (18, 21.5, -30), c); p.prende("_d", (17, 21.5, -27), c)
    for l in LADOS: p.aponta(l, (.1, -1, -.4), (-1, 0, 0), c)
    return p


# =============================================== habilidades da 0.100.0 ================================================
def estica(f, *trechos):
    """A mesma animação com trechos (a, b, d) mais demorados: o que ia de `a` a `b` passa a levar `d` s a mais. Serve para as esperas, em que a pose já é a mesma."""
    def g(t):
        for a, b, d in trechos:
            if t <= a: break
            t = a + (t - a) * (b - a) / (b - a + d) if t < b + d else t - d
        return f(t)
    return g
def rest(t):
    """Descanso: apoia uma garra no joelho, a outra solta, e arqueja de peito aberto: o coração fica à mostra. 3 s."""
    p = Pose(); q = linha(t, (0, 0), (.4, 1), (2.55, 1), (3.0, 0)); h = onda(t * 1.3) * q; b = max(0, onda(t * 2.6)) * q
    p.corpo(-5 * q, 7 * q, 0, -15 * q + .8 * h, 2 * q); p.tronco(-11 * q + 3 * h, 5 * q); p.cabeca(-3 * q + 4 * h, -8 * q, -7 * q); p.boca(17 * q + 4 * h); p.costelas(50 * q + 4 * h); p.coracao(.12 * q + .16 * b); p.asas("meia", .5 * q); p.bate(-10 * q + 2.5 * h, 0, 3 * h); p.saia(-5 * q, 0, t, 2.5); p.base(4 * q, 5 * q); p.eriça(-6 * q + 2 * h)
    p.prende("_e", (13, 34, -19), q); p.aponta("_e", (-.35, -.75, -.6), (-.5, .2, .8), q); p.fecha("_e", 13 * q, leque=8 * q); p.mao("_d", 5 * q, -3 * q, -5 * q + 1.5 * h, 12 * q); p.fecha("_d", 5 * q + 3 * h, leque=8 * q); return p
BOTES = (1.6, 2.7, 3.8)
def skill_duel(t):
    """Duelo: puxa um florete de sangue de junto do coração (até 1,0 s), põe-se em guarda de lado e dá três botes (1,6, 2,7 e 3,8 s). A lâmina sai dos dedos da mão direita. 4,6 s."""
    p = Pose(); s = linha(t, (0, 0), (.3, 1), (.55, 1), (1.0, 0)); g = linha(t, (.45, 0), (1.0, 1), (4.2, 1), (4.6, 0)); a = m = c = 0
    for T in BOTES:
        a += K(t, (T - .6, 0), (T - .2, 1), (T - .09, 1), (T, 0)) if T - .6 < t < T else 0; m += K(t, (T - .1, 0), (T, 1), (T + .16, .95), (T + .5, 0)) if T - .1 < t < T + .5 else 0; c += morro(t, T - .1, T + .02)
    w = max(s, g); o = onda(t * .9) * g * (1 - m)
    p.corpo(-3 * g + 4 * a - 9 * m, 20 * g + 7 * a - 9 * m, 0, -5 * g - 2 * a - 7 * m + .5 * o, -2 * g + 4 * a - 9 * m); p.tronco(-7 * s - 6 * g + 5 * a - 17 * m, 13 * g + 13 * a - 8 * m); p.cabeca(2 * s + 9 * g - 7 * a + 24 * m, -32 * g - 19 * a + 17 * m, 4 * g); p.boca(5 * g + 11 * m); p.costelas(14 * s + 4 * g); p.asas("tras", .35 * g); p.asa("_e", "meia", .5 * g); p.bate(3 * m, 8 * m); p.saia(5 * g + 8 * m, 0, t * 1.6, 3 * g); p.eriça(5 * g + 6 * m)
    p.pe("_d", 1.5 * g, 6 * c, -7 * g - 10 * m, 16 * c); p.pe("_e", 3 * g, 0, 7 * g + 1 * m, 0, 0)
    q = caminho(t, (0, (14, 56, -10)), (.3, (3, 68, -17)), (.55, (3, 68, -17)), (1.0, (12, 62, -33))) if t < 1 else np.array((12, 62 + o, -33.0)); q = lerp(lerp(q, (16, 66, -10), min(1, a)), (5, 50, -52), min(1, m)); p.prende("_d", q, w)
    d = caminho(t, (0, (0, -1, -.3)), (.3, (-1, -.1, -.35)), (.55, (-1, -.1, -.35)), (1.0, (-.12, -.2, -1))) if t < 1 else np.array((-.12, -.2 + .02 * o, -1.0)); d = lerp(lerp(d, (-.22, -.3, -1), min(1, a)), (-.08, -.52, -.86), min(1, m)); p.aponta("_d", d, (-1, 0, .05) if t >= 1 else lerp((0, 0, 1), (-1, 0, .05), linha(t, (.55, 0), (1, 1))), w); p.fecha("_d", 26 * w, leque=2 * w)
    p.prende("_e", (24, 84 + 2 * o, 15), g); p.aponta("_e", (.3, .85, .35), (-.5, .2, -.8), g); p.fecha("_e", 4 * g, leque=12 * g); return p
def skill_map(t):
    """Mapa Astral: ajoelha e crava uma garra no chão (0,7 s: as veias correm); com a outra traça as estrelas e, aos 2,2 s, fecha o punho: elas estouram. 2,8 s."""
    p = Pose(); q = linha(t, (0, 0), (.6, 1), (2.15, 1), (2.7, 0)); i = impacto(t, .7, .8); m = K(t, (2.05, 0), (2.2, 1), (2.45, .85), (2.8, 0)) if t > 2.05 else 0; v = linha(t, (.7, 0), (1.0, 1), (2.0, 1), (2.15, 0)); o = 2 * math.pi * (t - .7) / 1.4
    p.corpo(-9 * q + 4 * m, -4 * q, 0, -19 * q + i + 4 * m, 3 * q); p.tronco(-23 * q + 14 * m + i, -9 * q + 7 * m); p.cabeca(27 * q - 7 * m, 9 * q + 5 * v * math.sin(o), 4 * q); p.boca(5 * q + 14 * m); p.costelas(8 * q + 12 * m); p.asas("tras", .5 * q); p.asa("_e", "aberta", .55 * q); p.bate(8 * m); p.saia(-9 * q, 0, t, 3); p.base(4 * q, 4 * q); p.eriça(7 * q + 10 * m)
    p.prende("_d", (13, 21.5, -21), q); p.aponta("_d", (.1, -1, -.2), (-1, 0, .2), q); p.fecha("_d", 6 * q, leque=15 * q); w = linha(t, (0, 0), (.6, 1), (2.45, 1), (2.8, 0))
    p.prende("_e", lerp((19 + 5 * v * math.cos(o), 60 + 6 * v * math.sin(o), -28), (15, 76, -27), min(1, m)), w); p.aponta("_e", lerp((-.05, -.3, -1), (.1, .7, -.8), min(1, m)), lerp((-.2, -1, .2), (-.2, .9, .6), min(1, m)), w); p.fecha("_e", -4 * w * (1 - m) + 38 * m, leque=14 * w * (1 - m)); return p
def skill_panic(t):
    """Pânico: abre a capa devagar, inclina a cabeça como quem ouve um coração, e aos 0,8 s aponta a garra para a presa e sibila. 1,6 s."""
    p = Pose(); a = linha(t, (0, 0), (.45, 1), (.62, 1), (.82, 0)); m = K(t, (.62, 0), (.8, 1), (1.2, .95), (1.6, 0)) if t > .62 else 0; tr = treme(t, 7) * m
    p.corpo(2 * a - 6 * m, -6 * a + 5 * m, 0, -3 * a - 4 * m, 1 * a - 3 * m); p.tronco(3 * a - 11 * m, -10 * a + 12 * m); p.cabeca(4 * a + 12 * m, 16 * a - 16 * m + .5 * tr, 24 * a + 9 * m); p.boca(3 * a + 24 * m + tr); p.costelas(8 * a + 14 * m); p.asas("aberta", .35 * a + .8 * m); p.bate(3 * a + 7 * m + 1.5 * tr); p.saia(5 * m, 0, t * 2, 4 * m); p.base(1 * a + 3 * m, -5 * m); p.eriça(6 * a + 18 * m)
    q = linha(t, (0, 0), (.3, 1), (1.25, 1), (1.6, 0)); p.prende("_d", caminho(t, (0, (14, 56, -10)), (.45, (15, 74, -14)), (.62, (15, 74, -14)), (.8, (9, 62, -42)), (1.25, (9, 62, -41)), (1.6, (14, 55, -10))), q); p.aponta("_d", caminho(t, (0, (0, -1, -.3)), (.45, (-.4, 1, -.1)), (.62, (-.4, 1, -.1)), (.8, (-.05, -.35, -1)), (1.25, (-.05, -.35, -1)), (1.6, (0, -1, -.3))), (-.5, -.8, .3), q); p.fecha("_d", 12 * q, leque=4 * q)
    for k, x in (("dedo1a_d", -12), ("dedo1b_d", -13)): p.soma(k, 0, 0, x * q)
    p.mao("_e", 11 * m + 4 * a, 11 * m + 3 * a, -5 * m, 26 * m); p.fecha("_e", -3 * m, leque=14 * m); return p
def skill_wound(t):
    """Ferida Aberta: corta a própria palma (0,45 s) e, aos 0,9 s, atira o sangue na presa com o braço inteiro. 1,5 s."""
    p = Pose(); s = linha(t, (0, 0), (.28, 1), (.36, 1), (.56, 0)); a = K(t, (.42, 0), (.72, 1), (.8, 1), (.9, 0)) if .42 < t < .9 else 0; m = K(t, (.78, 0), (.91, 1), (1.05, .9), (1.5, 0)) if t > .78 else 0
    p.corpo(-3 * s + 3 * a - 9 * m, -9 * a + 12 * m, 0, -3 * s - 2 * a - 6 * m, 3 * a - 6 * m); p.tronco(-8 * s + 5 * a - 17 * m, 4 * s - 21 * a + 22 * m, -4 * a + 4 * m); p.cabeca(-7 * s + 22 * m, 2 * s + 24 * a - 25 * m, 5 * s); p.boca(9 * s + 14 * m); p.costelas(7 * s + 6 * m); p.asa("_d", "meia", .5 * a + .3 * m); p.saia(6 * m, 0, t * 2, 3); p.base(2 * m, -6 * m); p.eriça(8 * m)
    p.prende("_e", (4, 64, -25), linha(t, (0, 0), (.25, 1), (.5, 1), (.8, 0))); p.aponta("_e", (-.7, .1, -.7), (.3, 1, .3), s); p.fecha("_e", -4 * s + 9 * m, leque=10 * s)
    q = linha(t, (0, 0), (.25, 1), (1.1, 1), (1.5, 0)); p.prende("_d", caminho(t, (0, (14, 56, -10)), (.3, (-6, 74, -24)), (.45, (7, 64, -29)), (.72, (24, 78, 3)), (.8, (24, 78, 3)), (.91, (9, 62, -39)), (1.1, (-3, 55, -33)), (1.5, (12, 54, -10))), q); p.aponta("_d", caminho(t, (0, (0, -1, -.3)), (.3, (-.3, -.7, -.5)), (.45, (0, -.8, -.6)), (.72, (.5, .8, .3)), (.8, (.5, .8, .3)), (.91, (0, -.1, -1)), (1.1, (-.7, -.3, -.7)), (1.5, (0, -1, -.3))), (-.5, -.3, .5), q); p.fecha("_d", 10 * q, leque=10 * q); return p
def skill_toast(t):
    """O Brinde: abre as asas num golpe de vento (0,5 s), faz uma mesura e estende a taça, que se enche até 6,7 s; então a leva ao bico e bebe. A taça fica na palma direita. 8,0 s."""
    p = Pose(); v = K(t, (.2, 0), (.5, 1), (.75, .8), (1.15, 0)) if .2 < t < 1.15 else 0; r = morro(t, .6, 2.0); q = linha(t, (.3, 0), (1.0, 1), (6.45, 1), (6.85, 0)); b = linha(t, (6.4, 0), (6.9, 1), (7.55, 1), (8.0, 0)); o = onda(t * .45) * q; gl = max(0, onda(t * 2.2)) * b
    p.corpo(-3 * q - 9 * r + 4 * b, -9 * q, 0, -3 * q - 5 * r + .6 * o, 2 * r); p.tronco(-5 * q - 15 * r + 7 * v + 9 * b + o, -9 * q); p.cabeca(7 * q + 10 * r + 16 * b + 2 * gl, 14 * q + 2 * o, 8 * q - 3 * o); p.boca(5 * v + 4 * q + 15 * b - 6 * gl); p.costelas(26 * q + 3 * o + 10 * b); p.coracao(.1 * q * max(0, onda(t * 1.5)) + .2 * gl); p.asas("aberta", .9 * v); p.bate(-6 * v, 18 * v); p.asa("_e", "tras", .3 * q); p.saia(4 * q + 6 * v, 0, t, 3); p.base(2 * q + 2 * v, -5 * q); p.eriça(8 * v + 4 * q)
    w = linha(t, (.3, 0), (1.0, 1), (7.55, 1), (8.0, 0)); p.prende("_d", lerp((13, 56 + 1.4 * o - 5 * r, -36), (4, 83 + .8 * gl, -23), b), w); p.aponta("_d", lerp((-.25, -.1, -1), (-.7, .25, -.7), b), (-.35, 1, .1), w); p.fecha("_d", 15 * w, leque=9 * w)
    e = linha(t, (.5, 0), (1.1, 1), (7.4, 1), (8.0, 0)); p.prende("_e", (3, 57, -15), e, True); p.aponta("_e", (-1, .05, -.1), (0, 0, 1), e); p.fecha("_e", 8 * e); return p
def skill_bats(t):
    """Revoada: embrulha-se, treme, e aos 0,7 s já não há ninguém ali: só morcegos (o jogo deixa de desenhá-lo). 1,0 s."""
    w = linha(t, (0, 0), (.38, 1)); tr = treme(t, 9) * linha(t, (.3, 0), (.6, 1)); p = envolto(Pose(), w, t); p.corpo(-2 * w + .5 * tr, 0, 1.2 * tr, -5 * w); p.tronco(-7 * w + tr); p.cabeca(-6 * w, 0, tr); p.bate(3 * tr, 0, 3 * tr); p.eriça(10 * w + 3 * tr); return p
def skill_transfusion(t):
    """Transfusão: abre os braços e o peito e, dos 0,7 aos 6,7 s, puxa a vida da presa pelo fio, uma vez a cada meio segundo. 7,0 s."""
    p = Pose(); a = K(t, (0, 0), (.4, 1), (.52, 1), (.72, 0)) if t < .72 else 0; m = linha(t, (.52, 0), (.75, 1), (6.65, 1), (7.0, 0)); u = (.5 + .5 * onda((t - .7) * 2, math.pi / 2)) * m; o = onda(t * .5) * m
    p.corpo(-4 * a + 5 * m + 1.2 * u, 3 * o, 0, -5 * a - 3 * m - u); p.tronco(-15 * a + 11 * m + 3 * u, 2 * o); p.cabeca(3 * a + 5 * m + 2 * u, -3 * o, 5 * o); p.boca(5 * a + 12 * m + 5 * u); p.costelas(12 * a + 50 * m + 4 * u); p.coracao(.12 * m + .26 * u); p.asas("meia", .4 * a); p.asas("aberta", .55 * m); p.bate(-5 * m + 3 * u, 6 * m); p.saia(4 * m, 0, t, 3 * m); p.base(1 * a + 3 * m, 4 * m); p.eriça(5 * a + 9 * m + 3 * u)
    for l, d in zip(LADOS, (0, .8)): p.prende(l, (3, 64, -14), a, True); p.aponta(l, (-.7, .5, -.4), (0, 0, 1), a); p.prende(l, (25 - 2 * u, 58 + 3 * u + onda(t * .5, d), -20 + 6 * u), m); p.aponta(l, (.35, .25, -1), (-.3, 1, -.1), m); p.fecha(l, 12 * a + 22 * u - 2 * m, leque=12 * m * (1 - .6 * u))
    return p
def skill_tide(t):
    """Maré Negra: abaixa-se com as palmas para o chão e, até 1,0 s, ergue os braços como quem levanta um mar; segura-o assim até 13,0 s. 13,6 s."""
    p = Pose(); a = linha(t, (0, 0), (.45, 1), (.6, 1), (.95, 0)); m = linha(t, (.55, 0), (1.05, 1), (13.0, 1), (13.6, 0)); o = onda(t * .35) * m; u = onda(t * .7, .6) * m
    p.corpo(-8 * a + 5 * m + .8 * o, 4 * o, 1.2 * u, -15 * a - 1 * m + .5 * u); p.tronco(-24 * a + 13 * m + 1.5 * u, 3 * o, 1.5 * o); p.cabeca(20 * a + 8 * m + 3 * u, -4 * o, 6 * o); p.boca(5 * a + 18 * m + 4 * u); p.costelas(8 * a + 50 * m + 3 * u); p.coracao(.12 * m + .18 * m * max(0, onda(t * 1.5))); p.asas("tras", .4 * a); p.asas("alta", .75 * m); p.bate(-9 * m + 5 * u, 0, 3 * o); p.saia(-6 * a + 5 * m, 0, t * .8, 4 * m); p.base(3 * a + 3 * m, 2 * m); p.eriça(6 * a + 14 * m + 2 * u)
    for l, d in zip(LADOS, (0, .9)): p.prende(l, (19, 31, -21), a); p.aponta(l, (.2, -.35, -1), (0, -1, .1), a); p.prende(l, (27, 86 + 3 * onda(t * .35, d) , -13 + 2 * onda(t * .7, d)), m); p.aponta(l, (.35, .75, -.5), (-.3, .4, -.9), m); p.fecha(l, -4 * a - 3 * m + 3 * onda(t * .7, d) * m, leque=14 * max(a, m))
    return p


LISTA = dict(idle=(idle, 8, "loop"), walk=(walk, 1.5, "loop"), run=(run, .65, "loop"), fall=(fall, .8, "loop"), land=(land, 1.0, "once"), hop_back=(hop_back, .7, "once"), step_left=(lambda t: side_step(t, 1), .6, "once"), step_right=(lambda t: side_step(t, -1), .6, "once"),
             attack_claw=(attack_claw, .85, "once"), attack_claws=(attack_claws, 1.1, "once"), attack_peck=(attack_peck, .9, "once"), attack_wings=(attack_wings, 1.0, "once"), clear=(lambda t: clear(t, "_d"), .5, "once"), clear_m=(lambda t: clear(t, "_e"), .5, "once"),
             skill_spikes=(estica(skill_spikes, (.85, 1.05, .5)), 2.5, "once"), skill_jet=(skill_jet, 3.5, "once"), portal_in=(portal_in, .7, "hold"), portal_out=(portal_out, 1.2, "once"), portal_dive=(portal_dive, 1.5, "once"), skill_slash=(skill_slash, 2.4, "once"), skill_spears=(skill_spears, 3.0, "once"), skill_great=(skill_great, 3.5, "once"), skill_recall=(estica(skill_recall, (.3, .37, .75)), 1.85, "once"),
             skill_tentacles=(estica(skill_tentacles, (.6, .85, .65)), 2.65, "once"), skill_glide=(estica(skill_glide, (.45, .53, .3)), 2.8, "once"), skill_rain=(skill_rain, 2.2, "once"), skill_raise=(skill_raise, 1.2, "once"), skill_drain=(estica(skill_drain, (.3, .37, .4)), 5.1, "once"), skill_cocoon=(skill_cocoon, 4.0, "hold"), skill_burst=(skill_burst, 1.2, "once"), skill_frenzy=(skill_frenzy, 1.8, "once"), stagger=(stagger, 2.5, "once"), arrive=(arrive, 4.6, "once"), death=(death, 3.0, "hold"),
             rest=(rest, 3.0, "once"), skill_duel=(skill_duel, 4.6, "once"), skill_map=(skill_map, 2.8, "once"), skill_panic=(skill_panic, 1.6, "once"), skill_wound=(skill_wound, 1.5, "once"), skill_toast=(skill_toast, 8.0, "once"),
             skill_bats=(skill_bats, 1.0, "hold"), skill_transfusion=(skill_transfusion, 7.0, "once"), skill_tide=(skill_tide, 13.6, "once"))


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
