"""
As animações do Aerocolossus. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do
Blockbench 5: ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente e leva para a frente o que pende; y+ vira para a
esquerda dele; z+ tomba para a esquerda dele.

As asas não são animadas ângulo por ângulo: cada pose de asa (REPOUSO, a da imagem; PLANA; DOBRADA; FLECHA; BROCA; ESCUDO) diz para onde aponta
cada um dos nove ossos e para onde olha a pele; a batida gira a asa inteira em volta do ombro, com a ponta atrasada em relação à raiz. No
chão os pés têm alvos (cinemática inversa) e não escorregam; no ar as pernas pendem do quadril. `walk` e `run` são tocados pela distância
percorrida (PASSADA), não pelo relógio.

Os tempos dos golpes e das habilidades são os do AerocolossusEntity (20 ticks = 1 s). As que ele faz no chão e no ar têm as duas formas:
`skill_x` e `fly_x`.
"""
import math
import numpy as np
from modelo import ASA, cubos, ossos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
LADOS = ("_e", "_d")
AP, DUR_P, AG, DUR_G = 8.0, .62, 12.0, .42       # meia passada (unidades) e fração da volta com o pé no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G)
ESP = np.diag([-1.0, 1, 1])
SOLA = {l: np.array([c["c"] - PIVO["pe" + l] + rot(*c["rot"]) @ (c["tam"] / 2 * (x, y, z)) for c in cubos if c["osso"] in ("pe" + l, "artelhos" + l) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) for l in LADOS}
CAUDA = tuple(f"cauda{i}" for i in range(1, 8))


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def linha(t, *ks):
    """Valor em t passando pelos pares (tempo, valor), com partida e chegada macias em cada trecho."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def curva(t, *ks):
    """Como `linha`, mas sem parar em cada ponto (Catmull-Rom); aceita também pontos no espaço."""
    ks = [(a, np.array(v, float)) for a, v in ks]
    if t <= ks[0][0]: return ks[0][1]
    if t >= ks[-1][0]: return ks[-1][1]
    i = max(k for k in range(len(ks)) if ks[k][0] <= t); a, b = ks[i], ks[i + 1]; d = b[0] - a[0]; u = (t - a[0]) / d
    m = lambda k: 0 if k in (0, len(ks) - 1) else (ks[k + 1][1] - ks[k - 1][1]) / (ks[k + 1][0] - ks[k - 1][0])
    return a[1] * (2 * u ** 3 - 3 * u * u + 1) + m(i) * d * (u ** 3 - 2 * u * u + u) + b[1] * (3 * u * u - 2 * u ** 3) + m(i + 1) * d * (u ** 3 - u * u)
def K(t, *ks): return float(curva(t, *ks))
def onda(f, atraso=0.0): return math.sin(2 * math.pi * f - atraso)
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def treme(t, f=4.7, d=0.0): return math.sin(2 * math.pi * f * t + d) * .7 + math.sin(2 * math.pi * f * 1.63 * t + 1.3 + d) * .3
def impacto(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 7) * math.cos((t - t0) * 24) if t >= t0 else 0.0

def uni(v): v = np.array(v, float); return v / np.linalg.norm(v)
def eixo(v, g):
    """Giro de `g` graus em volta de `v`."""
    x, y, z = uni(v); a = math.radians(g); K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + math.sin(a) * K + (1 - math.cos(a)) * K @ K
def quadro(a, n): a = uni(a); n = np.array(n, float); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def menor(a, b):
    a, b = uni(a), uni(b); v = np.cross(a, b); s = np.linalg.norm(v)
    return np.eye(3) if s < 1e-6 else eixo(v, math.degrees(math.atan2(s, a @ b)))
def entre(A, B, w):
    """Do giro `A` ao giro `B`, w de 0 a 1."""
    D = A.T @ B; c = max(-1, min(1, (np.trace(D) - 1) / 2)); g = math.degrees(math.acos(c))
    if w <= 0 or g < .01: return A
    v = np.array([D[2, 1] - D[1, 2], D[0, 2] - D[2, 0], D[1, 0] - D[0, 1]])
    return B if np.linalg.norm(v) < 1e-6 and w >= .5 else A if np.linalg.norm(v) < 1e-6 else A @ eixo(v, g * w)
def dobra(p, alvo, a, b, cot):
    """Duas peças em corrente (`a`, `b`, como estão paradas) de `p` até `alvo`, com a junta do meio para o lado `cot`: os dois giros."""
    la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - p; D = min(max(np.linalg.norm(d), abs(la - lb) + 1.0), (la + lb) * .992); u = uni(d); e = uni(cot - u * (cot @ u))
    x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-6, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n, n2 = np.cross(a, b), np.cross(a2, b2)
    return quadro(a2, n2) @ quadro(a, n).T, quadro(b2, n2) @ quadro(b, n).T


# ============================================================= asas =============================================================
OSSOS = dict(asa=("S", "E"), asa2=("E", "W"), dedo1a=("W", "J1"), dedo1b=("J1", "T1"), dedo2a=("W", "J2"), dedo2b=("J2", "T2"), dedo3a=("W", "J3"), dedo3b=("J3", "T3"), dedo4=("E4", "T4"))
PARADA = {o: uni(ASA[b] - ASA[a]) for o, (a, b) in OSSOS.items()}; N0 = np.array([0, .76, .65])
ATRASO = dict(asa=0.0, asa2=.35, dedo1a=.75, dedo1b=1.25, dedo2a=.72, dedo2b=1.15, dedo3a=.65, dedo3b=1.0, dedo4=.35)
def _pose(n, *d): n = [n] * 9 if not isinstance(n, list) else n; return {o: quadro(v, m) @ quadro(PARADA[o], N0).T for o, v, m in zip(OSSOS, d, n)}
# para onde aponta cada osso da asa esquerda (para fora = -x, para trás = +z), com o lombo da asa virado para `n`
FORMA = dict(
    REPOUSO={o: np.eye(3) for o in OSSOS},
    PLANA=_pose((0, 1, 0), (-.93, .26, -.24), (-.84, .22, -.50), (-.96, .03, .27), (-.80, -.10, .59), (-.68, -.02, .73), (-.34, -.08, .94), (-.34, -.04, .94), (-.08, -.08, 1), (-.12, -.06, 1)),
    DOBRADA=_pose([(-.5, .85, .1), (-.8, .6, .1)] + [(-.92, .38, .1)] * 7, (-.60, .30, .74), (-.42, .56, -.71), (-.20, -.22, .95), (-.04, -.36, .93), (-.16, -.44, .88), (.0, -.50, .86), (-.12, -.62, .77), (.02, -.66, .75), (-.08, -.30, .95)),
    FLECHA=_pose((0, 1, 0), (-.74, .16, .65), (-.72, .10, -.02), (-.60, -.02, .80), (-.38, -.06, .92), (-.36, -.03, .93), (-.16, -.05, .98), (-.18, -.03, .98), (-.04, -.05, 1), (-.04, -.05, 1)),
    BROCA=_pose([(-.6, .5, -.6), (-.9, .3, -.3)] + [(-.95, .25, .1)] * 7, (-.76, .04, -.65), (-.10, .06, -.99), (.46, -.10, -.88), (.60, -.04, -.80), (.40, -.42, -.81), (.62, -.16, -.77), (.30, -.72, -.62), (.62, -.34, -.70), (.10, -.94, -.30)),
    ESCUDO=_pose([(-.3, .7, .6), (-.7, .3, .6)] + [(-.8, .1, .6)] * 7, (-.80, .10, -.59), (-.55, .45, -.70), (.30, -.25, -.92), (.62, -.60, -.50), (.12, -.72, -.68), (.30, -.92, -.20), (-.12, -.95, -.28), (.05, -1, .05), (-.15, -.85, .5)))


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]. `pes`: desvio de cada pé no chão; `solto`: os ângulos das pernas que pendem do quadril, e quanto (0 a 1)."""
    def __init__(self):
        super().__init__(); self.pes = {k: [0.0] * 5 for k in LADOS}; self.escala = {}; self.volta = 0.0; self.solto = {k: ((0.0,) * 6, 0.0) for k in LADOS}
        self.forma = {k: [("REPOUSO", 1.0)] for k in LADOS}; self.bate = {k: (0.0, 0.0) for k in LADOS}; self.torce = {k: 0.0 for k in LADOS}; self.tras = {k: 0.0 for k in LADOS}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def tronco(self, x=0, y=0, z=0, px=0, py=0, pz=0, peito=0.0):
        """Inclina o corpo a partir do quadril; `peito` dobra o tórax além disso."""
        self.soma("corpo", x, y, z, px, py, pz); return self.soma("torax", peito)
    def olha(self, x=0, y=0, z=0, cab=0.0):
        """O pescoço inteiro, repartido; `cab` mexe só na cabeça."""
        for o, w in (("pescoco_1", .18), ("pescoco_2", .24), ("pescoco_3", .27), ("cabeca", .31)): self.soma(o, x * w, y * w, z * w)
        return self.soma("cabeca", cab)
    def ese(self, a):
        """O pescoço em S: recolhe a cabeça sem mudar para onde ela olha."""
        self.soma("pescoco_1", a * .8); self.soma("pescoco_2", a * .5); self.soma("pescoco_3", -a * .5); return self.soma("cabeca", -a * .8)
    def boca(self, a): return self.soma("mandibula", -a)
    def cauda(self, f, base=0, amp=2.5, lado=5.0, y=0, ponta=0):
        """Uma onda que corre da raiz à pena; `base` positivo ergue a cauda, `y` a joga para o lado, `ponta` ergue mais o fim dela."""
        for i, o in enumerate(CAUDA): self.soma(o, -base / 7 - ponta * (0, 0, .05, .12, .2, .28, .35)[i] + amp * onda(f * 2, .55 * i) * (.4 + .14 * i), y / 7 + lado * onda(f, .55 * i) * (.4 + .16 * i))
        return self
    def pe(self, qual, dx=0, dy=0, dz=0, giro=0, abre=0):
        for i, a in enumerate((dx, dy, dz, giro, abre)): self.pes[qual][i] += a
        return self
    def pende(self, coxa, perna, canela, pe, dedos, abre=0, w=1.0, lados=LADOS):
        for k in lados: self.solto[k] = ((coxa, perna, canela, pe, dedos, abre), w)
        return self
    def asas(self, *forma, raiz=0.0, ponta=None, torce=0.0, tras=0.0, lados=LADOS):
        """`forma`: pares (nome, quanto) misturados em ordem; `raiz` e `ponta`: graus que cada parte sobe; `torce`: borda da frente para baixo."""
        for k in lados: self.forma[k] = list(forma); self.bate[k] = (raiz, raiz if ponta is None else ponta); self.torce[k] = torce; self.tras[k] = tras
        return self
    def batida(self, f, amp=36.0, meio=10.0, forma="PLANA", torce=9.0, tras=0.0, recolhe=.34):
        """Uma batida de asas na volta `f`: desce rápida e aberta, sobe recolhida; a ponta segue a raiz com atraso."""
        def sobe(d): u = (f - d / (2 * math.pi)) % 1; return math.cos(math.pi * u / .44) if u < .44 else -math.cos(math.pi * (u - .44) / .56)
        u = f % 1; subindo = math.sin(math.pi * (u - .44) / .56) if u > .44 else 0
        for k in LADOS: self.forma[k] = [(forma, 1), ("FLECHA", recolhe * subindo)]; self.bate[k] = (sobe, amp, meio); self.torce[k] = torce * (math.sin(math.pi * u / .44) if u < .44 else -.7 * subindo); self.tras[k] = tras
        return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3)
        return A @ rot(*v[:3]), V + A @ (PIVO[osso] - base + v[3:])
    def _soma(self, osso, R): self.soma(osso, *euler(R))

    def resolve_asas(self):
        T, _ = self.mundo("torax"); c = self.get("corpo", [0.0] * 6); G = rot(0, c[1], 0) @ rot(0, 0, c[2])      # a asa acompanha a virada e a inclinação do corpo, não o quanto ele se deita
        for k in LADOS:
            E = (lambda R: R) if k == "_e" else (lambda R: ESP @ R @ ESP); b = self.bate[k]; acima = {"torax": E(G.T @ T) if k == "_d" else G.T @ T}
            for o in OSSOS:
                g = b[0](ATRASO[o] * .8) * b[1] + b[2] if callable(b[0]) else b[0] + (b[1] - b[0]) * ATRASO[o] / 1.25
                R = np.eye(3)
                for i, (n, w) in enumerate(self.forma[k]): R = FORMA[n][o] if i == 0 else entre(R, FORMA[n][o], w)
                R = rot(0, self.tras[k], 0) @ rot(0, 0, -g) @ rot(-self.torce[k], 0, 0) @ R; pai = PAI[o + "_e"]; pai = pai[:-2] if pai != "torax" else pai
                self._soma(o + k, E(acima[pai].T @ R)); acima[o] = R
        return self

    def resolve_pernas(self):
        F0 = rot(0, self.volta, 0)
        for l in LADOS:
            s = 1 if l == "_d" else -1; cx, pn, cn, pe = ("coxa" + l, "perna" + l, "canela" + l, "pe" + l); dx, dy, dz, giro, abre = self.pes[l]; F = F0 @ rot(0, -s * abre, 0) @ rot(giro, 0, 0)
            B, V = self.mundo("bacia"); q = V + B @ (PIVO[cx] - PIVO["bacia"]); alvo = F0 @ (PIVO[pe] + (dx * s, 0, dz)) + (0, dy, 0); alvo[1] += max(0, -((SOLA[l] @ F.T)[:, 1].min() + alvo[1])); c = PIVO[pe] - PIVO[cn]
            a, b = PIVO[pn] - PIVO[cx], PIVO[cn] - PIVO[pn]; alcance = (np.linalg.norm(a) + np.linalg.norm(b)) * .985; g = .55 * min(0, giro) + .35 * max(0, giro)
            for _ in range(20):      # se o joelho não alcança, a canela se endireita na direção dele
                C = F0 @ rot(0, -s * abre * .5, 0) @ rot(g, 0, 0); j = alvo - C @ c
                if np.linalg.norm(j - q) <= alcance: break
                g += 2.5 if (rot(g + 1, 0, 0) @ -c - (rot(g, 0, 0) @ -c)) @ (F0.T @ (q - j)) > 0 else -2.5
            r = a + b; cot = F0 @ (a - r * (a @ r) / (r @ r)); cot = menor(F0 @ r, j - q) @ cot
            R1, R2 = dobra(q, j, a, b, cot); chao = [B.T @ R1, R1.T @ R2, R2.T @ C, C.T @ F]; ang, w = self.solto[l]; ar = [rot(ang[0], 0, s * ang[5])] + [rot(v, 0, 0) for v in ang[1:4]]
            for o, A, H in zip((cx, pn, cn, pe), chao, ar): self._soma(o, H if w >= 1 else entre(A, H, w))
            dedos = -giro * .85 * (1 - max(0, dy) / 4) if giro < 0 and dy < 4 else 0; self.soma("artelhos" + l, dedos * (1 - w) + ang[4] * w)
        return self
    def resolve(self): return self.resolve_asas().resolve_pernas()


# ======================================================== de onde se parte =======================================================
def chao(t, f=None, r=1.0):
    """De pé, como na imagem: respira, as asas meio abertas sobem e descem devagar."""
    f = t / 4 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f * 2, a)
    p.tronco(.8 * o(.4), 0, r * .6 * onda(f), r * .5 * onda(f, .2), .5 * o(.5) - .3 * r, 0, .9 * o()); p.olha(-1.5 * o(1.0), r * 4 * onda(f, 1.1), r * 1.5 * onda(f, 2)); p.boca(1.0 * r + 1.4 * o(1.4))
    p.asas(("REPOUSO", 1), raiz=2.5 * o(1.0), ponta=6 * o(1.9)); return p.cauda(f, 3, 1.5 * r, 7 * r, ponta=6)
def ar(t, f=None, amp=34.0, peso=1.0):
    """Paira: o corpo quase de pé sobe a cada batida, as pernas balançam um pouco depois e a cauda faz o contrapeso."""
    f = t / 1.3 if f is None else f; p = Pose(); p.batida(f, amp, 14); u = -math.cos(2 * math.pi * (f - .06)); g = onda(f, 1.2)
    p.tronco(-8 + 1.8 * g * peso, 0, 0, 0, 2.6 * u * peso, 0, -3 + 1.4 * g); p.olha(9 - 2.4 * g); p.boca(2 + 1.5 * g)
    for k, d in (("_e", 0), ("_d", 1)): o = onda(f, 1.7 + .5 * d); p.pende(-20 - 7 * d + 3 * o, -8 + 9 * d + 3 * o, -16 + 4 * o, -34 + 5 * o, -24, 3, lados=(k,))
    return p.cauda(f, -2, 3.0, 2.5, ponta=14)
def deitado(p, w=1.0, pernas=1.0):
    """O corpo no sentido do voo, pescoço esticado e pernas para trás."""
    p.tronco(-31 * w, 0, 0, 0, 1.5 * w, 3 * w, -2 * w); p.olha(34 * w, cab=14 * w); p.ese(-7 * w)
    if pernas: p.pende(-26, -26, -18, -30, -30, 2, pernas)
    return p.cauda(0, -26 * w, 0, 0, ponta=-26 * w)


# ======================================================= parado e andando =======================================================
def idle(t):
    """Curioso e brincalhão: tomba a cabeça como um pássaro, sacode as asas e estala a ponta da cauda."""
    p = chao(t); s = linha(t, (.5, 0), (.75, 1), (1.45, 1), (1.7, 0)); s2 = linha(t, (1.75, 0), (2.0, 1), (2.6, 1), (3.0, 0)); w = morro(t, 2.75, 3.75)
    p.olha(3 * s + 2 * s2, 13 * s - 15 * s2, 20 * s - 17 * s2); p.ese(4 * morro(t, 2.5, 3.6)); p.boca(9 * morro(t, 2.1, 2.5))
    q = w * onda(t * 3.2); p.asas(("REPOUSO", 1), ("DOBRADA", .30 * w), raiz=2.5 * onda(t / 2, 1.0) + 6 * w + 3 * q, ponta=6 * onda(t / 2, 1.9) + 4 * w + 7 * q)
    e = morro(t, 1.2, 1.55) - morro(t, 1.5, 1.95)
    for i, o in enumerate(CAUDA[3:]): p.soma(o, 0, 11 * e * (.5 + .3 * i))
    return p


def ciclo(p, k, f, meia, no_chao, ergue, centro, bico):
    """Um pé na volta `f`: no chão vai para trás na velocidade do corpo, soltando o calcanhar; no ar volta para a frente em arco."""
    f %= 1
    if f < no_chao: u = f / no_chao; p.pe(k, 0, .05 * bico * max(0, u - .62) / .38, centro - meia + 2 * meia * u, -bico * .5 * max(0, (u - .62) / .38) ** 1.4 + 9 * max(0, 1 - u * 6)); return
    u = (f - no_chao) / (1 - no_chao); h = math.sin(math.pi * u ** .8); v = 2 * meia / no_chao * (1 - no_chao); a, b = centro + meia, centro - meia
    z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(k, -1.2 * h, ergue * h + .05 * bico * (1 - u) ** 2, z, K(u, (0, -bico * .5), (.3, -bico), (.68, -bico * .25), (.88, 14), (1, 9)))
def walk(t):
    """Anda como uma ave de rapina: a cabeça avança e espera o corpo, as asas dobradas balançam de lado e a cauda faz o contrapeso."""
    f = t / 1.6; p = Pose()
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AP, DUR_P, 5.2, 0, 40)
    b = onda(2 * f, .5); p.tronco(-3 + 1.4 * onda(2 * f, 1.1), 2.0 * onda(f, 1.75), 3.2 * onda(f, -1.2), 1.4 * onda(f, -1.2), -1.4 + .9 * b, 0, 1.2 * onda(2 * f, 1.8)); p.soma("bacia", 0, 4 * onda(f, 1.75))
    p.olha(3 + 2 * onda(2 * f, 2.4), -3 * onda(f, 1.75), -2.6 * onda(f, -1.2)); p.ese(5 * onda(2 * f, .2)); p.boca(2 + 1.5 * onda(2 * f, 2))
    p.asas(("REPOUSO", 1), ("DOBRADA", .80), raiz=2 + 2.5 * onda(2 * f, 1.4), ponta=3 + 5 * onda(2 * f, 2.2)); return p.cauda(f, 8, 2, 8, ponta=8)
def run(t):
    """Corre baixo, pescoço esticado e asas entreabertas para trás, prontas para decolar."""
    f = t / .85; p = Pose(); a = onda(2 * f, .9)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AG, DUR_G, 9.0, -1.5, 62)
    p.tronco(-15 + 2.5 * a, 0, 2.6 * onda(f, -1.2), 1.0 * onda(f, -1.2), -2.6 + 1.7 * onda(2 * f, 2.6), 0, -2 + 1.5 * a); p.soma("bacia", 0, 7 * onda(f, 1.4)); p.olha(17 - 3 * a, 0, -2 * onda(f, -1.2)); p.ese(-6 + 4 * onda(2 * f, .2)); p.boca(8 + 5 * a)
    p.asas(("DOBRADA", 1), ("FLECHA", .42 + .10 * a), raiz=10 + 7 * onda(2 * f, 1.2), ponta=8 + 14 * onda(2 * f, 2.2)); return p.cauda(f, -4, 4, 6)


# ============================================================= voo ==============================================================
def fly_idle(t): return ar(t)
def fly(t):
    """Voa para a frente: deitado sobre o ar, batidas largas e a cauda ondulando atrás."""
    f = t / 1.05; p = Pose(); p.batida(f, 34, 7, torce=12); deitado(p); u = -math.cos(2 * math.pi * (f - .06)); g = onda(f, 1.2); p.tronco(2.0 * g, 0, 0, 0, 2.2 * u); p.olha(-3.0 * g); p.boca(2 + 1.5 * g)
    for o in ("coxa_e", "coxa_d"): p.soma(o, 3 * onda(f, 2))
    return p.cauda(f, 0, 3.5, 2)
def glide(t):
    """Plana: as asas largas e quase paradas, só a ponta cede ao vento, e o corpo se inclina de um lado para o outro."""
    f = t / 3.2; p = Pose(); o = onda(f); deitado(p); p.asas(("PLANA", 1), raiz=9 + 2.5 * onda(2 * f), ponta=16 + 6 * onda(2 * f, 1.3), torce=2 * onda(f, 1)); p.tronco(1.2 * onda(2 * f, .6), 0, 4 * o, 0, .8 * onda(2 * f)); p.olha(0, -5 * o, -5 * o); p.boca(2); return p.cauda(f, 0, 2, 6)
def fast(t):
    """Supersônico: as asas em flecha, vibrando, e o corpo inteiro numa linha só."""
    f = t / .5; p = Pose(); deitado(p, 1.12); p.asas(("FLECHA", 1), raiz=2 + 5 * onda(f), ponta=2 + 9 * onda(f, .9)); p.olha(-1.0 * onda(f, .5)); p.ese(-6); p.tronco(.6 * onda(f, .3), 0, 0, 0, .5 * onda(f)); p.boca(1); return p.cauda(f, 0, 1.4, 1.2)
def takeoff(t):
    """Agacha, abre as asas no alto e salta com uma batida que joga o corpo para cima (0,8 s)."""
    p = Pose(); a = linha(t, (0, 0), (.25, 1), (.38, 1), (.52, 0)); s = linha(t, (.44, 0), (.68, 1)); q = linha(t, (.50, 0), (.80, 1)); h = ar(t - .80, 0)
    p.tronco(K(t, (0, 0), (.25, -12), (.45, 8), (.80, -8)), 0, 0, 0, K(t, (0, 0), (.25, -8.0), (.50, 3), (.80, -2.6 + 0)), 0, K(t, (0, 0), (.25, -6), (.48, 8), (.80, -3))); p.olha(K(t, (0, 0), (.25, 14), (.48, 10), (.80, 9))); p.boca(K(t, (0, 0), (.40, 22), (.80, 2)))
    p.asas(("REPOUSO", 1), ("PLANA", linha(t, (0, 0), (.25, 1))), raiz=K(t, (0, 0), (.27, 62), (.52, -34), (.80, 48)), ponta=K(t, (0, 0), (.27, 48), (.40, 66), (.60, -44), (.80, 26)), torce=K(t, (0, 0), (.4, 14), (.6, 0), (.8, 0)))
    p.pende(-24, -4, -16, -34, -24, 3, s); p.pe("_e", 0, 0, 0, -12 * s); p.pe("_d", 0, 0, 0, -12 * s); return p.cauda(0, K(t, (0, 3), (.25, 26), (.5, -18), (.80, -2)), 0, 0, ponta=10)
def land(t):
    """Freia com as asas abertas à frente, põe os pés no chão e absorve o peso (0,9 s)."""
    p = Pose(); s = linha(t, (.10, 1), (.40, 0)); i = impacto(t, .42)
    p.tronco(K(t, (0, -8), (.22, 13), (.46, -9), (.90, 0)), 0, 0, 0, K(t, (0, 1.5), (.30, 3), (.50, -7.5), (.90, 0)) - .5 * i, 0, K(t, (0, -3), (.3, 8), (.50, -9), (.90, 0))); p.olha(K(t, (0, 9), (.25, -6), (.5, 12), (.90, 0)) - 3 * i); p.boca(K(t, (0, 2), (.5, 16), (.90, 1)))
    p.asas(("PLANA", 1), ("REPOUSO", linha(t, (.45, 0), (.90, 1))), raiz=K(t, (0, 30), (.22, 58), (.44, 8), (.62, 14), (.90, 0)), ponta=K(t, (0, 20), (.22, 44), (.50, -14), (.66, 10), (.90, 0)), torce=K(t, (0, 0), (.22, -34), (.5, 0), (.9, 0)))
    p.pende(K(t, (0, -20), (.25, 12), (.4, 0)), -8, -14, K(t, (0, -34), (.25, 6), (.4, 0)), -8, 6, s); return p.cauda(0, K(t, (0, -2), (.22, -16), (.50, 26), (.90, 3)) - 5 * i, 0, 0, ponta=8)


# ============================================================ golpes ============================================================
def attack_bite(t):
    """Bote de serpente: recolhe o pescoço em S e o estica; os dentes se fecham quando chegam (0,45 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.26, v[0]), (.38, v[1]), (.46, v[2]), (.60, v[3]), (.95, 0)); p.ese(k(24, -8, -20, -12)); p.olha(k(6, -10, -13, -6)); p.tronco(k(5, -9, -13, -7), 0, 0, 0, k(-1.5, -2.6, -3.2, -1.6), k(5, -4, -9, -4), k(5, -4, -6, -2))
    p.boca(K(t, (0, 0), (.26, 20), (.38, 44), (.45, 1), (.52, 3), (.95, 0))); m = morro(t, .20, .46); p.pe("_e", 0, 3.4 * m, -9 * linha(t, (.20, 0), (.46, 1), (.66, 1), (.92, 0)), -18 * m)
    p.asas(("REPOUSO", 1), raiz=k(12, -4, -12, -4), ponta=k(4, 18, -8, -10), tras=k(6, -10, -14, -6)); return p.cauda(0, 3 + k(-6, 12, 18, 8), 0, 0, ponta=6)
def attack_claw(t):
    """Patada: equilibra-se nas asas, ergue a pata direita acima do peito e rasga para baixo e para a frente (0,5 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.30, v[0]), (.42, v[1]), (.50, v[2]), (.68, v[3]), (1.05, 0)); d = np.array(curva(t, (0, (0, 0, 0)), (.16, (0, 8, 4)), (.30, (-1, 25, -10)), (.42, (-3, 21, -25)), (.50, (-4, 8, -27)), (.60, (-3, 3, -20)), (.80, (0, 3, -6)), (1.05, (0, 0, 0))))
    p.pe("_d", *d, K(t, (0, 0), (.16, -40), (.30, 30), (.42, 26), (.50, -14), (.68, 0), (1.05, 0))); p.soma("artelhos_d", K(t, (0, 0), (.3, 26), (.42, 20), (.52, -12), (.7, 0), (1.05, 0)))
    p.tronco(k(13, 8, -9, -7), k(-9, 2, 11, 5), k(9, 9, 5, 2), k(-3.6, -3.6, -2.4, -1), k(1.0, 0, -3, -2), k(3, 0, -5, -3), k(4, 2, -6, -4)); p.olha(k(-4, -6, 5, 5), k(5, -4, -10, -4), k(-6, -5, 0, 0)); p.boca(k(14, 28, 24, 8))
    p.asas(("REPOUSO", 1), ("PLANA", linha(t, (0, 0), (.25, .8), (.65, .8), (1.0, 0))), raiz=k(40, 26, -10, -4), ponta=k(26, 44, -20, -8)); return p.cauda(0, k(10, 10, 14, 8), 0, 0, k(16, 0, -20, -8))
def attack_tail(t):
    """Varrida: torce o corpo para um lado e o solta; a cauda passa rente ao chão, de trás até a frente (0,55 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.24, v[0]), (.42, v[1]), (.56, v[2]), (.74, v[3]), (1.25, 0)); g = k(24, -40, -84, -78); p.volta = K(t, (0, 0), (.24, 6), (.46, -46), (.60, -70), (.80, -66), (1.25, 0)); p.tronco(k(-5, -7, -4, -2), g, k(-4, 7, 9, 5), 0, k(-2, -4, -3.5, -2), 0); p.olha(k(4, 6, 6, 4), k(-10, 34, 62, 48)); p.boca(k(6, 20, 26, 10))
    for i, o in enumerate(CAUDA): a = i * .022; q = lambda *v: K(t - a, (0, 0), (.24, v[0]), (.42, v[1]), (.56, v[2]), (.74, v[3]), (1.25 - .15, 0)); p.soma(o, q(3, 3.4, 3.2, 2.2) * (1.6 if i < 2 else -.6), q(-9, 5, -17, -13) if i else q(-8, -6, -12, -8))
    for l, a in (("_e", .20), ("_d", .34)): p.pe(l, 1.5 * linha(t, (.1, 0), (.3, 1), (.9, 1), (1.2, 0)), 2.6 * morro(t, a, a + .24) + 2.2 * morro(t, .86 + a / 3, 1.18), 0)
    p.asas(("REPOUSO", 1), ("FLECHA", .5 * linha(t, (0, 0), (.3, 1), (.8, 1), (1.2, 0))), raiz=k(10, 26, 22, 10), ponta=k(0, 34, 10, 0)); return p
def attack_slash(t):
    """Corte da pena: abaixa o peito, a cauda sobe por cima das costas como a de um escorpião e a pena desce no alvo (0,65 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.30, v[0]), (.50, v[1]), (.65, v[2]), (.84, v[3]), (1.30, 0)); p.tronco(k(-6, -30, -37, -32), k(3, 8, 10, 8), 0, 0, k(-2, 1, -1, -1), k(2, -2, -8, -7), k(0, -6, -8, -6)); p.olha(k(4, 22, 30, 26), k(0, 13, 24, 20), k(0, 12, 16, 12)); p.boca(k(6, 12, 24, 8))
    for i, o in enumerate(CAUDA): a = i * .012; p.soma(o, -K(t - a, (0, 0), (.30, (16, 14, 10, 4, -2, -8, -10)[i]), (.50, (52, 44, 24, 4, -8, -14, -14)[i]), (.65, (62, 56, 40, 10, 2, 0, 0)[i]), (.80, (60, 54, 40, 12, 3, 0, 0)[i]), (1.18, 0)), 0, K(t - a, (0, 0), (.35, -20), (.50, -27), (.84, -27), (1.18, 0)) if i == 0 else 0)
    p.asas(("REPOUSO", 1), ("PLANA", .7 * linha(t, (0, 0), (.4, 1), (.9, 1), (1.25, 0))), raiz=k(10, -4, 4, 2), ponta=k(6, 14, -10, 0)); p.pe("_e", 1.5 * linha(t, (.1, 0), (.35, 1), (.95, 1), (1.25, 0)), 2 * morro(t, .1, .35) + 2 * morro(t, .95, 1.25)); p.pe("_d", 1.5 * linha(t, (.2, 0), (.45, 1), (.9, 1), (1.2, 0)), 2 * morro(t, .2, .45) + 2 * morro(t, .9, 1.2)); return p
def _sopro(p, t, forma, w=1.0):
    k = lambda *v: K(t, (0, 0), (.32, v[0]), (.46, v[1]), (.60, v[2]), (.80, v[3]), (1.20, 0)); p.tronco(k(16, 12, -14, -9), 0, 0, 0, k(1, .5, -3, -2), k(4, 1, -5, -3), k(8, 4, -8, -5)); p.ese(k(12, 4, -10, -6)); p.olha(k(-6, -2, 10, 6)); p.boca(k(10, 34, 40, 14))
    p.asas((forma, 1), ("PLANA", linha(t, (0, 0), (.28, 1), (.85, 1), (1.18, 0))), ("ESCUDO", linha(t, (.44, 0), (.62, .55), (.75, .5), (1.05, 0))), raiz=k(66, 40, -18, -8), ponta=k(44, 66, -34, -10), torce=k(-10, -58, -66, -30), tras=k(22, 0, -18, -8)); return k
def attack_buffet(t):
    """Lufada: ergue o corpo e as duas asas para trás e as traz para a frente de uma vez; o vento arremessa (0,6 s)."""
    p = Pose(); k = _sopro(p, t, "REPOUSO"); p.pe("_e", .8 * linha(t, (.1, 0), (.3, 1), (.9, 1), (1.15, 0)), 2 * morro(t, .1, .3) + 1.6 * morro(t, .9, 1.15), 0); return p.cauda(0, 3 + k(6, 8, 22, 12), 0, 0, ponta=6)


def _no_ar(t, dur):
    """O voo parado de onde os golpes no ar saem e para onde voltam: uma volta da batida cabe exata no golpe."""
    p = ar(t, t / dur, 26, .7); return p
def fly_claws(t):
    """Ataque de águia: joga o quadril e as duas patas para a frente e as fecha no alvo (0,45 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.24, v[0]), (.36, v[1]), (.46, v[2]), (.64, v[3]), (1.0, 0)); h = ar(0, 0); p.tronco(-8 + k(-8, 14, 30, 18), 0, 0, 0, -2.4 + k(4, 3, 0, 0), k(5, -4, -9, -5), -3); p.olha(9 + k(8, -10, -26, -14)); p.boca(3 + k(16, 32, 30, 8))
    c = lambda *v: K(t, (0, 0), (.24, v[0]), (.36, v[1]), (.46, v[2]), (.64, v[3]), (1.0, 0))
    for l, d in (("_e", 0), ("_d", .5)): p.pende(-20 - 14 * d + c(-22, 40, 66, 34), -8 + 18 * d + c(-22, 10, 34, 10), -16 + c(4, 6, 14, 4), -34 + c(0, 44, 30, 10), -24 + c(20, 56, -22, -20), 3 + 5 * linha(t, (0, 0), (.3, 1), (.46, .2), (1, 0)), lados=(l,))
    p.asas(("PLANA", 1), raiz=48 + k(6, -10, -58, -70), ponta=24 + k(24, 20, 0, -50), torce=k(-10, -30, -24, 0)); return p.cauda(0, -2 + k(14, -10, -26, -14), 0, 0, ponta=14)
def fly_bite(t):
    """No ar: mergulha a cabeça e morde (0,45 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.26, v[0]), (.38, v[1]), (.46, v[2]), (.62, v[3]), (.95, 0)); p.tronco(-8 + k(8, -10, -18, -10), 0, 0, 0, -2.4 + k(2, 0, -2, 0), k(5, -5, -10, -5), -3 + k(4, -4, -6, -3)); p.ese(k(22, -10, -20, -10)); p.olha(9 + k(4, -8, -10, -5)); p.boca(2 + K(t, (0, 0), (.26, 20), (.38, 44), (.45, 0), (.52, 3), (.95, 0)))
    for l, d in (("_e", 0), ("_d", 1)): p.pende(-20 - 7 * d + k(6, -10, -18, -8), -8 + 9 * d, -16, -34, -24, 3, lados=(l,))
    p.asas(("PLANA", 1), raiz=48 + k(8, -40, -76, -30), ponta=24 + k(26, 10, -40, -40)); return p.cauda(0, -2 + k(-8, 12, 22, 10), 0, 0, ponta=14)
def fly_tail(t):
    """No ar: dá as costas por um instante e a pena da cauda corta por baixo, para a frente (0,55 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.26, v[0]), (.44, v[1]), (.56, v[2]), (.76, v[3]), (1.15, 0)); p.tronco(-8 + k(-16, 22, 46, 28), 0, 0, 0, -2.4 + k(-2, 3, 5, 2), k(-3, 0, 2, 0), -3); p.olha(9 + k(14, -14, -34, -20)); p.boca(3 + k(10, 24, 28, 8))
    for i, o in enumerate(CAUDA): a = i * .018; p.soma(o, K(t - a, (0, .3), (.26, -9), (.44, 12), (.56, 25), (.76, 14), (1.0, .3)) - 14 * (0, 0, .05, .12, .2, .28, .35)[i] * linha(t, (0, 1), (.3, 0), (.8, 0), (1.1, 1)))
    for l, d in (("_e", 0), ("_d", 1)): p.pende(-20 - 7 * d + k(-20, 6, 20, 6), -8 + 9 * d + k(-8, -10, -20, -8), -16, -34, -24, 3, lados=(l,))
    p.asas(("PLANA", 1), raiz=48 + k(-10, 14, -60, -66), ponta=24 + k(-16, 40, 0, -50), torce=k(0, -20, -14, 0)); return p.cauda(0, 0, 0, 0)
def fly_buffet(t):
    """A mesma lufada, pairando."""
    p = Pose(); k = _sopro(p, t, "PLANA"); w = linha(t, (0, 1), (.2, 0), (1.0, 0), (1.2, 1)); p.tronco(-8, 0, 0, 0, -2.4, 0, -3); p.olha(9)
    for l in LADOS: r, q = p.bate[l]; p.bate[l] = (r + 48 * w, q + 24 * w)
    for l, d in (("_e", 0), ("_d", 1)): p.pende(-20 - 7 * d + k(14, 6, -16, -8), -8 + 9 * d + k(-10, -6, 0, 0), -16, -34, -24, 3, lados=(l,))
    return p.cauda(0, -2 + k(-14, 4, 26, 12), 0, 0, ponta=14)


# ========================================================== habilidades =========================================================
def _base(t, voa, f=None, r=.5): return ar(t, f) if voa else chao(t, 0 if f is None else f, r)
def _lado(voa): return ("PLANA", 1) if voa else ("REPOUSO", 1)
def _volta(t, dur, a=.25, b=.35): return linha(t, (0, 0), (a, 1), (dur - b, 1), (dur, 0))
def _repouso(p, voa, w):
    """As asas na pose de onde a ação saiu (o voo parado ou a da imagem), com peso `w`: para somar a ação e voltar sem salto."""
    return (48 * w, 24 * w) if voa else (0, 0)


def steel_charge(t):
    """As asas se abrem rígidas como duas lâminas e o corpo se deita, tremendo de força (1 s, e fica)."""
    p = Pose(); a = linha(t, (0, 0), (.45, 1)); deitado(p, .85 * a, 1); p.tronco(-8 * (1 - a), 0, 0, 0, 1.5 * morro(t, 0, .8)); p.asas(("PLANA", 1), raiz=K(t, (0, 40), (.35, 26), (.7, 4), (1, 3)) + .8 * a * treme(t, 6), ponta=K(t, (0, 20), (.4, 40), (.75, 3), (1, 3)) + 1.2 * a * treme(t, 6, 1)); p.ese(10 * a); p.boca(12 * a + 3 * a * treme(t, 5)); return p.cauda(t, 0, .8, .8)
def steel_dash(t):
    """O rasante: uma lâmina só, da ponta de uma asa à outra; o corpo gira de leve no eixo."""
    f = t / .6; p = Pose(); deitado(p, 1.08); p.asas(("PLANA", 1), raiz=2 + .9 * onda(f * 3), ponta=3 + 1.6 * onda(f * 3, 1), tras=4); p.ese(-8); p.tronco(0, 0, 5 * onda(f)); p.boca(20 + 4 * onda(f * 2)); return p.cauda(f, 0, 1.2, 1.5)


def _raio(t, voa):
    """Raio Ocular: recolhe a cabeça enquanto o olho se carrega (1,5 s), dispara com o corpo inteiro atrás dele e segura o coice (4 s)."""
    p = _base(t, voa, t / 1.3 * .89655 if voa else t / 5.8); c = K(t, (0, 0), (.5, .7), (1.35, 1), (1.50, 0), (5.8, 0)); d = linha(t, (1.45, 0), (1.56, 1), (5.45, 1), (5.8, 0)); v = d * treme(t, 6.1); i = impacto(t, 1.5)
    p.ese(22 * c - 9 * d); p.olha(4 * c + 26 * d + .7 * v); p.tronco(5 * c - 6 * d + .4 * v, 0, 0, 0, -1.5 * c - 1.2 * d, 4 * c + 2.6 * d + 2.5 * i, 4 * c - 4 * d); p.boca(8 * c + 26 * d + 2 * v)
    if not voa:
        r = K(t, (0, 0), (.6, 22), (1.35, 30), (1.55, -8), (2.0, 6), (5.4, 6), (5.8, 0)); p.asas(("REPOUSO", 1), ("PLANA", .6 * linha(t, (0, 0), (.6, 1), (5.4, 1), (5.8, 0))), raiz=r + .8 * v, ponta=r * .8 + 2 * v, tras=12 * c - 6 * d)
        for l in LADOS: p.pe(l, 1.4 * linha(t, (.1, 0), (.5, 1), (5.3, 1), (5.75, 0)), 1.8 * morro(t, .1, .5) + 1.8 * morro(t, 5.3, 5.75))
        p.cauda(0, 14 * d - 8 * c, 0, 0)
    return p
def _ciclones(t, voa):
    """Dança dos Ciclones: gira a ponta das asas em círculos contrários, juntando o vento, e o lança com batidas alternadas (2,6 s)."""
    p = _base(t, voa, t / 1.3) if voa else chao(t, t / 2.6, .4); m = _volta(t, 2.6, .3, .4); j = linha(t, (0, 0), (.3, 1), (1.0, 1), (1.15, 0)); f = t / .52
    for l, s in (("_e", 0), ("_d", .5)):
        g = onda(f, 2 * math.pi * s); h = onda(f, 2 * math.pi * s + 1.6); q = linha(t, (1.0, 0), (1.15, 1), (2.2, 1), (2.6, 0)); w = _repouso(p, voa, 1 - m)
        p.asas(_lado(voa), ("PLANA", m), raiz=w[0] + m * 24 + j * 22 * g + q * 30 * g, ponta=w[1] + m * 22 + j * 30 * h + q * 40 * onda(f, 2 * math.pi * s + .9), torce=j * 24 * h - q * 26 * h, tras=j * 14 * h - q * 10 * g, lados=(l,))
    b = onda(f / 1, .4); p.tronco(6 * j - 6 * m, 7 * m * b, 6 * m * b); p.olha(5 * m, -6 * m * b, -8 * m * b); p.boca(18 * m + 6 * m * onda(f)); 
    if not voa: p.pe("_e", 1, 2.2 * morro(t, .15, .4) + 1.8 * morro(t, 2.2, 2.5)); p.pe("_e", -1 + m, 0); p.pe("_d", m, 1.8 * morro(t, 2.1, 2.4))
    return p.cauda(t / 1.04, 0, 1, 8 * m)
def drill_rise(t):
    """Sobe de barriga para o céu, com batidas curtas e fortes (1,2 s)."""
    f = t / .4; p = Pose(); p.batida(f, 42, 12, torce=14, recolhe=.5); a = linha(t, (0, 0), (.4, 1)); b = linha(t, (.95, 0), (1.2, 1)); p.tronco(-8 - 14 * a - 10 * b); p.olha(9 + 18 * a - 10 * b); p.boca(12 * a); p.pende(-20 - 8 * a, -8 - 16 * a, -18, -34, -28, 2); return p.cauda(f, -14 * a, 2, 1)
def drill_spin(t):
    """As asas se fecham na frente do focinho como a ponta de uma broca (o giro é do jogo)."""
    f = t / .3; p = Pose(); deitado(p, 1.1); p.tronco(0, 0, 0, 0, 0, 0, 0); p.ese(8); p.asas(("BROCA", 1), raiz=1.2 * onda(f), ponta=2.0 * onda(f, 1)); p.pende(-28, -26, -18, -32, -34, -2); return p.cauda(f, 0, 1.5, 1.5)
def drill_burst(t):
    """Irrompe do chão: abre a broca de uma vez, de asas abertas para o alto, rugindo (1 s)."""
    p = Pose(); a = linha(t, (0, 0), (.22, 1)); q = linha(t, (.55, 0), (1.0, 1)); p.asas(("BROCA", 1), ("PLANA", a), raiz=K(t, (0, 0), (.2, 40), (.42, 58), (.68, -26), (1.0, 48)), ponta=K(t, (0, 0), (.22, 10), (.46, 62), (.72, -34), (1.0, 24)))
    p.tronco(K(t, (0, -34), (.3, 10), (.6, 12), (1.0, -8)), 0, 0, 0, K(t, (0, 1.5), (1.0, -2.4))); p.olha(K(t, (0, 24), (.35, 16), (1.0, 9))); p.boca(K(t, (0, 4), (.25, 38), (.6, 34), (1.0, 2))); p.pende(-28 + 8 * a, -26 + 18 * a, -18 + 2 * a, -32 - 2 * a, -30, 3); return p.cauda(0, K(t, (0, -26), (.35, -14), (1.0, -2)), 0, 0, ponta=-26 + 40 * a)


def _grito(t, voa):
    """Nem Mais um Passo: puxa o ar com o peito todo (1 s) e grita com o pescoço esticado, as asas para trás (1,5 s)."""
    p = _base(t, voa, t / 1.25, .4) if voa else chao(t, t / 2.5, .4); a = K(t, (0, 0), (.55, .85), (.92, 1), (1.02, 0), (2.5, 0)); g = linha(t, (.96, 0), (1.06, 1), (2.05, 1), (2.5, 0)); v = g * treme(t, 7.3); i = impacto(t, 1.0)
    p.ese(26 * a - 14 * g); p.olha(16 * a + 38 * g + 1.2 * v, 0, 1.5 * v); p.tronco(12 * a - 11 * g + .6 * v, 0, 0, 0, 1.2 * a - 2.6 * g, 5 * a - 3 * g + 2 * i, 9 * a - 5 * g); p.boca(14 * a + 48 * g + 2 * v)
    m = _volta(t, 2.5, .4, .4); w = _repouso(p, voa, 1 - m); p.asas(_lado(voa), ("PLANA", m), ("FLECHA", .45 * g), raiz=w[0] + 30 * a - 6 * g + 1.6 * v, ponta=w[1] + 40 * a - 2 * g + 4 * v, tras=16 * a + 6 * g, torce=-14 * g)
    if not voa:
        for l, q in (("_e", 0), ("_d", .1)): p.pe(l, 1.8 * m, 1.8 * morro(t, .1 + q, .4 + q) + 1.8 * morro(t, 2.0 + q, 2.3 + q))
        p.cauda(0, 16 * g - 10 * a, 0, 0)
    return p
def _almas(t, voa):
    """Tornado de Almas: ergue as duas asas bem alto, a cabeça para o céu, e chama o tornado ao descê-las (3 s)."""
    p = _base(t, voa, t / 1.5, .3) if voa else chao(t, t / 3, .3); a = linha(t, (0, 0), (.8, 1), (1.85, 1), (2.05, 0)); d = linha(t, (1.9, 0), (2.1, 1), (2.45, 1), (3.0, 0)); v = a * treme(t, 5); m = _volta(t, 3.0, .4, .45); w = _repouso(p, voa, 1 - m)
    p.tronco(17 * a - 9 * d, 0, 0, 0, 1.6 * a - 2 * d, 3 * a - 2 * d, 7 * a - 6 * d); p.olha(26 * a - 8 * d + v); p.boca(30 * a + 16 * d + 2 * v); f = t / .5
    p.asas(_lado(voa), ("PLANA", m), raiz=w[0] + 60 * a - 16 * d + 3 * a * onda(f), ponta=w[1] + 52 * a - 26 * d + 9 * a * onda(f, 1), torce=-20 * a + 10 * d, tras=8 * a)
    if not voa: p.cauda(0, 18 * a, 0, 0)
    return p


def snatch_dive(t):
    """Rapina: despenca com as asas em flecha e, no fim, joga as duas patas abertas para a frente (repete o fim enquanto desce)."""
    p = Pose(); a = linha(t, (0, 0), (.35, 1)); b = linha(t, (.30, 0), (.65, 1)); v = treme(t, 5); p.tronco(-8 - 24 * a + 26 * b, 0, 0, 0, 0, 0, -3); p.olha(9 + 20 * a - 22 * b); p.boca(10 * a + 14 * b)
    p.pende(-20 - 24 * a + 78 * b, -8 - 22 * a + 34 * b, -16 + 8 * b, -34 + 44 * b, -24 + 60 * b, 3 + 5 * b); p.asas(("PLANA", 1), ("FLECHA", .95 * a - .55 * b), raiz=48 - 38 * a + 26 * b + 1.2 * v, ponta=24 - 14 * a + 16 * b + 2.4 * v, torce=-26 * b); return p.cauda(t, -22 * a + 8 * b, .8, .8, ponta=8 - 20 * a + 16 * b)
def snatch_carry(t):
    """Sobe com a presa nas garras: batidas pesadas, pernas encolhidas e a cabeça olhando para baixo, para ela."""
    f = t / .7; p = ar(t, f, 46); g = onda(f, 1.4); p.tronco(-12); p.olha(-22 + 3 * g); p.ese(8); p.boca(8 + 3 * g)
    for l in LADOS: p.pende(-6 + 3 * g, -4 + 3 * g, -10, 4, -44, 1, lados=(l,))
    return p.cauda(f, 12, 1, 1)
def snatch_drop(t):
    """Abre as garras e se joga para cima, livre do peso (0,7 s)."""
    p = Pose(); k = lambda *v: K(t, (0, v[0]), (.16, v[1]), (.36, v[2]), (.70, v[3])); p.tronco(k(-20, -14, 6, -8), 0, 0, 0, k(-2, -1, 4, -2.4), 0, -3); p.olha(k(-13, -22, 16, 9)); p.boca(k(8, 30, 20, 2)); p.pende(k(-6, 14, -16, -20), k(-4, 10, -16, -8), k(-10, 6, -16, -16), k(4, 20, -30, -34), k(-44, 40, 0, -24), 4); p.asas(("PLANA", 1), raiz=k(60, 30, -40, 48), ponta=k(30, 60, -46, 24)); return p.cauda(0, k(10, -10, 6, -2), 0, 0, ponta=14)


def _furacao(t, voa):
    """Olho do Furacão: enrola-se nas asas, gira o corpo e as abre de uma vez, soltando a parede de vento (2,5 s)."""
    p = _base(t, voa, t / 1.25, .3) if voa else chao(t, t / 2.5, .3); a = linha(t, (0, 0), (.45, 1), (.95, 1), (1.12, 0)); d = linha(t, (1.0, 0), (1.18, 1), (1.9, 1), (2.5, 0)); m = _volta(t, 2.5, .35, .5); w = _repouso(p, voa, 1 - m); f = t / .5
    g = K(t, (0, 0), (.5, -26), (.95, -34), (1.25, 20), (1.7, 8), (2.5, 0)); p.tronco(-8 * a + 13 * d, g, 0, 0, -3.4 * a + 1.5 * d, 0, -10 * a + 8 * d); p.volta = g * .6 if not voa else 0; p.olha(-14 * a + 14 * d, -g * .5); p.boca(4 * a + 38 * d + 2 * d * treme(t))
    p.asas(_lado(voa), ("PLANA", m), ("ESCUDO", a), raiz=w[0] + 34 * d + 10 * d * onda(f), ponta=w[1] + 38 * d + 20 * d * onda(f, 1), torce=-18 * d, tras=6 * d)
    if not voa:
        for l, q in (("_e", 0), ("_d", .12)): p.pe(l, 1.5 * m, 2 * morro(t, .15 + q, .45 + q) + 2.4 * morro(t, .95 + q / 2, 1.2 + q / 2) + 1.6 * morro(t, 2.0 + q, 2.35 + q))
    return p.cauda(0, 0, 0, 0, 40 * a - 26 * d)
LAMINAS = (.70, 1.20, 1.70, 2.20)          # quando cada lâmina de vento sai: em pé, deitada, em pé, deitada
def _laminas(t, voa):
    """Lâminas de Vento: quatro golpes de asa secos; as deitadas saem de um corte cruzado das duas, as em pé de uma asa que desce de cima."""
    p = _base(t, voa, t / 1.4 if voa else t / 2.8, .3); m = _volta(t, 2.8, .4, .45); w = _repouso(p, voa, 1 - m); r = {l: 30.0 * m for l in LADOS}; q = {l: 26.0 * m for l in LADOS}; z = {l: 0.0 for l in LADOS}; tw = {l: 0.0 for l in LADOS}; y = x = 0.0
    for i, a in enumerate(LAMINAS):
        def k(*v): return K(t, (a - .42, 0), (a - .18, v[0]), (a, v[1]), (a + .12, v[2]), (a + .42, 0))
        if i % 2 == 0: l = "_d" if i == 0 else "_e"; s = 1 if l == "_d" else -1; r[l] += k(44, -56, -72); q[l] += k(20, 6, -90 if voa else -50); z[l] += k(10, -10, -14); y += s * k(-10, 13, 14); x += k(5, -7, -8)
        else:
            for l in LADOS: r[l] += k(-6, -18, -20); q[l] += k(6, -14, -26); z[l] += k(34, -34, -52); tw[l] += k(-30, -62, -40)
            x += k(9, -9, -10)
    for l in LADOS: p.asas(_lado(voa), ("PLANA", m), raiz=w[0] + r[l], ponta=w[1] + q[l], tras=z[l], torce=tw[l], lados=(l,))
    p.tronco(x, y, -.5 * y, 0, -.8 * m, .4 * x, .5 * x); p.olha(-.6 * x, -.7 * y); p.boca(10 * m + 1.6 * abs(x))
    if not voa: p.pe("_e", 1.6 * m, 2 * morro(t, .1, .4) + 1.8 * morro(t, 2.35, 2.7)); p.pe("_d", 1.6 * m, 2 * morro(t, .2, .5) + 1.8 * morro(t, 2.3, 2.6))
    return p.cauda(0, 6 * m, 0, 0, -1.2 * y)
PENAS = (.75, 1.00, 1.25, 1.50, 1.75); CHAMA = 3.4
def _penas(t, voa):
    """Chuva de Penas: a cauda sobe por cima das costas e dispara cinco leques (0,75 a 1,75 s); depois um puxão a chama de volta (3,4 s) (4 s)."""
    p = _base(t, voa, t / 1.3333, .3) if voa else chao(t, t / 4, .3); a = linha(t, (0, 0), (.6, 1), (1.9, 1), (2.4, 0)); c = K(t, (2.7, 0), (3.15, 1), (3.40, -1), (3.6, -.7), (4.0, 0)); x = sum(impacto(t, u - .04) for u in PENAS) - 0 if t < 2.6 else 0
    p.tronco(-17 * a + 5 * c, 0, 0, 0, -1.8 * a, 2 * a, -5 * a); p.olha(18 * a - 6 * c, 10 * a, 8 * a); p.boca(8 * a + 24 * max(0, -c) + 3 * x)
    for i, o in enumerate(CAUDA): p.soma(o, -a * (26, 24, 22, 14, 6, 4, 4)[i] - 3.6 * x * (.3 + .15 * i) - c * (6, 7, 8, 9, 10, 10, 10)[i], (6 * onda(t / .5, .4 * i) * a) * (i > 2))
    m = _volta(t, 4.0, .4, .5); w = _repouso(p, voa, 1 - m); p.asas(_lado(voa), ("PLANA", m * .75), raiz=w[0] + 14 * m + 10 * c + 4 * x + (10 * onda(t / 1) if voa else 0) * m, ponta=w[1] + 14 * m + 16 * c + 8 * x, tras=-10 * a)
    if not voa: p.pe("_e", 1.4 * m, 2 * morro(t, .1, .4) + 1.8 * morro(t, 3.5, 3.9)); p.pe("_d", 1.4 * m, 2 * morro(t, .2, .5) + 1.8 * morro(t, 3.45, 3.8))
    return p.cauda(0, 0, 0, 0)
def _corrente(t, voa):
    """Corrente Descendente: abre as asas no alto, segura o céu nelas e o derruba de uma vez (1,5 s) (2,25 s)."""
    p = _base(t, voa, t / 1.125, .3) if voa else chao(t, t / 2.25, .3); a = linha(t, (0, 0), (.6, 1), (1.32, 1), (1.5, 0)); d = linha(t, (1.36, 0), (1.52, 1), (1.75, 1), (2.25, 0)); v = a * treme(t, 5.5); i = impacto(t, 1.5); m = _volta(t, 2.25, .35, .45); w = _repouso(p, voa, 1 - m)
    p.tronco(14 * a - 17 * d, 0, 0, 0, 2.2 * a - 5 * d - .6 * i, 2 * a - 2 * d, 8 * a - 9 * d); p.olha(20 * a + 6 * d - 3 * i); p.boca(20 * a + 30 * d); p.asas(_lado(voa), ("PLANA", m), raiz=w[0] + 68 * a - (34 if voa else 20) * d + v, ponta=w[1] + 60 * a - (52 if voa else 22) * d + 3 * v, torce=-12 * a + 6 * d)
    if not voa:
        for l, q in (("_e", 0), ("_d", .1)): p.pe(l, 2 * m, 2 * morro(t, .1 + q, .4 + q) + 1.8 * morro(t, 1.8 + q, 2.12 + q))
    return p.cauda(0, -10 * a + 20 * d - 4 * i, 0, 0)
def _vacuo(t, voa):
    """Vácuo: finca-se, abre a boca e engole o ar por 3 s, inchando o peito e fechando as asas; então solta tudo num estrondo (3,3 s) (4 s)."""
    p = _base(t, voa, t / 1.3333, .2) if voa else chao(t, t / 4, .2); a = linha(t, (0, 0), (.6, 1), (3.12, 1), (3.28, 0)); c = linha(t, (.4, 0), (3.1, 1), (3.28, 0)); d = linha(t, (3.18, 0), (3.32, 1), (3.55, 1), (4.0, 0)); v = a * treme(t, 6.5) * (.4 + .8 * c); i = impacto(t, 3.3); m = _volta(t, 4.0, .4, .45); w = _repouso(p, voa, 1 - m)
    p.ese(8 * a + 14 * c - 12 * d); p.olha(4 * c + 24 * d + .8 * v, 0, v); p.tronco(-7 * a + 14 * c - 12 * d, 0, 0, 0, -2 * a + 1.5 * c - 2 * d - .6 * i, 2 * a + 3 * c - 3 * d, 7 * c - 6 * d); p.boca(44 * a + 6 * d + 1.5 * v)
    s = 1 + .06 * c - .03 * d; p.escala["torax"] = (s, s, s); p.asas(_lado(voa), ("PLANA", m), ("ESCUDO", .42 * c), raiz=w[0] + 26 * a - 2 * c + 20 * d + v, ponta=w[1] + 30 * a - 10 * c + 30 * d + 2.5 * v, tras=-8 * a + 14 * d, torce=-20 * a)
    if not voa:
        for l, q in (("_e", 0), ("_d", .12)): p.pe(l, 2.2 * m, 2 * morro(t, .1 + q, .4 + q) + 1.8 * morro(t, 3.5 + q, 3.85 + q))
    return p.cauda(0, 10 * a + 12 * d, 0, 0)
def _tempestade(t, voa):
    """A segunda fase: encolhe-se, ferido, e se abre inteiro para o céu, chamando a tempestade (2,5 s)."""
    p = _base(t, voa, t / 1.25, .3) if voa else chao(t, t / 2.5, .3); a = linha(t, (0, 0), (.45, 1), (.70, 1), (.92, 0)); d = linha(t, (.78, 0), (.98, 1), (2.0, 1), (2.5, 0)); v = d * treme(t, 6.2); m = _volta(t, 2.5, .3, .45); w = _repouso(p, voa, 1 - m); f = t / .42
    p.tronco(-15 * a + 18 * d, 0, 0, 0, -4 * a + 2.4 * d, 0, -9 * a + 10 * d + .5 * v); p.olha(-12 * a + 28 * d + v, 0, 1.5 * v); p.boca(4 * a + 46 * d + 2 * v); p.asas(_lado(voa), ("PLANA", m), ("ESCUDO", .7 * a), raiz=w[0] + 40 * d + 8 * d * onda(f), ponta=w[1] + 44 * d + 18 * d * onda(f, 1), torce=-24 * d, tras=8 * d)
    if not voa:
        for l, q in (("_e", 0), ("_d", .1)): p.pe(l, 1.8 * m, 2 * morro(t, .7 + q, .95 + q) + 1.8 * morro(t, 2.05 + q, 2.35 + q))
    return p.cauda(0, 14 * a + (18 if not voa else -14) * d, 0, 0)


def stunned(t):
    """Flechado no olho: joga a cabeça para trás, cambaleia e a sacode (2 s)."""
    p = chao(t, t / 2, .3); d = K(t, (0, 0), (.10, 1), (.35, .8), (.8, .2), (2.0, 0)); s = _volta(t, 2.0, .25, .5); x = onda(t / .5) * s
    p.ese(22 * d); p.olha(20 * d - 12 * s + 3 * x, 15 * onda(t / .5, .6) * s, 13 * onda(t / 1, .4) * s); p.tronco(12 * d - 5 * s, 3 * x, 4 * onda(t / 1) * s, 1.4 * onda(t / 1) * s, -2.4 * s, 4 * d); p.boca(26 * d + 10 * s + 4 * x)
    p.asas(("REPOUSO", 1), ("PLANA", .4 * s), raiz=34 * d - 12 * s + 8 * x, ponta=20 * d - 18 * s + 14 * onda(t / .5, 1) * s); p.pe("_e", 1.5 * s, 3 * morro(t, .05, .3) + 2 * morro(t, 1.0, 1.25) + 1.6 * morro(t, 1.6, 1.9), 4 * linha(t, (.05, 0), (.3, 1), (1.6, 1), (1.9, 0))); p.pe("_d", 1.5 * s, 2 * morro(t, .5, .75) + 1.6 * morro(t, 1.65, 1.95)); return p.cauda(t / 1, -10 * d, 0, 9 * s)
def fly_stunned(t):
    """O mesmo no ar: perde o ritmo das asas, tomba e se recupera (2 s)."""
    p = ar(t, t / 1.0 * 1.0, 30, 1.4); d = K(t, (0, 0), (.10, 1), (.35, .8), (.8, .2), (2.0, 0)); s = _volta(t, 2.0, .25, .5); x = onda(t / .5) * s; p.ese(20 * d); p.olha(20 * d - 14 * s + 3 * x, 15 * onda(t / .5, .6) * s, 12 * onda(t / 1, .4) * s); p.tronco(18 * d - 6 * s, 0, 15 * onda(t / 1) * s, 0, -4 * s); p.boca(24 * d + 10 * s); return p.cauda(t, -10 * d, 0, 8 * s)
def bite_kite(t):
    """A chegada: sai da nuvem de boca aberta, abocanha a pipa e a sacode (2 s)."""
    p = Pose(); f = t / 1.0; p.batida(f, 38, 10); u = linha(t, (.55, 0), (.9, 1)); s = linha(t, (.80, 0), (.95, 1), (1.5, 1), (1.75, 0)); deitado(p, 1 - u, 1 - u); p.tronco(-8 * u); p.olha(9 * u); p.ese(-10 * morro(t, .3, .9)); p.boca(K(t, (0, 14), (.55, 46), (.70, 4), (1.5, 4), (1.7, 34), (2.0, 2))); p.olha(4 * s * onda(t / .2), 24 * s * onda(t / .30), 16 * s * onda(t / .30, 1))
    for l, d in (("_e", 0), ("_d", 1)): p.pende(-26 + (6 - 7 * d) * u, -26 + (18 + 9 * d) * u, -18 + 2 * u, -30 - 4 * u, -28, 3, lados=(l,))
    return p.cauda(f, -2 * u, 2, 2)
def death(t):
    """O fim: a asa direita falha, ele tenta uma última batida, os joelhos cedem e o corpo desaba de lado, a cabeça por último (4 s)."""
    p = Pose(); a = linha(t, (0, 0), (.5, 1)); b = linha(t, (.9, 0), (1.5, 1), (1.9, 0)); c = linha(t, (1.8, 0), (2.7, 1)); e = linha(t, (2.5, 0), (3.2, 1)); i = impacto(t, 2.7); j = impacto(t, 3.2); v = (1 - c) * treme(t, 3)
    p.tronco(-5 * a + 12 * b - 13 * c + .8 * v, 6 * a * (1 - c), -4 * a + 9 * b + 7 * c, 1.5 * c, -3 * a + 2 * b - 14.6 * c - .5 * i, 2 * a, -6 * a + 9 * b - 9 * c); p.olha(K(t, (0, 0), (.3, 26), (.8, -8), (1.45, 34), (1.9, 20), (2.6, 26), (3.2, 20), (4, 19)) - 3 * j, 10 * a * (1 - c) + 16 * c, 14 * a * (1 - c) - 10 * e); p.boca(K(t, (0, 0), (.3, 30), (.8, 10), (1.45, 46), (2.0, 24), (3.0, 16), (3.4, 10), (4.0, 9)))
    p.asas(("REPOUSO", 1), ("PLANA", K(t, (0, 0), (1.4, 1), (2.6, 1), (4, 1))), raiz=K(t, (0, 0), (.5, -8), (1.45, 52), (1.95, -10), (2.7, -2), (4, -4)) - 1.0 * i, ponta=K(t, (0, 0), (.5, -14), (1.45, 40), (1.75, 60), (2.2, -20), (2.9, -8), (4, -9)) - 3 * i, lados=("_e",))
    p.asas(("REPOUSO", 1), ("DOBRADA", .35 * a * (1 - c)), ("PLANA", K(t, (0, 0), (.6, 0), (1.5, .6), (2.7, .85), (4, .85))), raiz=K(t, (0, 0), (.4, -12), (1.45, 16), (1.95, -20), (2.7, -4), (4, -6)), ponta=K(t, (0, 0), (.4, -20), (1.45, -6), (2.0, -26), (2.8, -10), (4, -12)) - 3 * i, tras=16 * a, lados=("_d",))
    for l, d in (("_e", 0), ("_d", .12)): p.pe(l, 2.0 * a + 4.0 * c, 2 * morro(t, .3 + d, .6 + d), 4 * c * (1 if d else -.6), 0, 12 * c)
    return p.cauda(0, K(t, (0, 3), (.5, -10), (1.45, 16), (2.6, 21), (3.0, 11), (4, 11)) - 2 * i, 0, 0, 14 * c, ponta=-4 * c)


LISTA = {"idle": (idle, 4.0, "loop"), "walk": (walk, 1.6, "loop"), "run": (run, .85, "loop"), "fly_idle": (fly_idle, 1.3, "loop"), "fly": (fly, 1.05, "loop"), "glide": (glide, 3.2, "loop"), "fast": (fast, .5, "loop"), "takeoff": (takeoff, .8, "once"), "land": (land, .9, "once"),
         "attack_bite": (attack_bite, .95, "once"), "attack_claw": (attack_claw, 1.05, "once"), "attack_tail": (attack_tail, 1.25, "once"), "attack_slash": (attack_slash, 1.3, "once"), "attack_buffet": (attack_buffet, 1.2, "once"),
         "fly_claws": (fly_claws, 1.0, "once"), "fly_bite": (fly_bite, .95, "once"), "fly_tail": (fly_tail, 1.15, "once"), "fly_buffet": (fly_buffet, 1.2, "once"),
         "steel_charge": (steel_charge, 1.0, "hold"), "steel_dash": (steel_dash, .6, "loop"), "drill_rise": (drill_rise, 1.2, "hold"), "drill_spin": (drill_spin, .3, "loop"), "drill_burst": (drill_burst, 1.0, "once"),
         "snatch_dive": (snatch_dive, .7, "hold"), "snatch_carry": (snatch_carry, .7, "loop"), "snatch_drop": (snatch_drop, .7, "once"), "stunned": (stunned, 2.0, "once"), "fly_stunned": (fly_stunned, 2.0, "once"), "bite_kite": (bite_kite, 2.0, "once"), "death": (death, 4.0, "hold")}
for nome, f, dur in (("beam", _raio, 5.8), ("cyclones", _ciclones, 2.6), ("scream", _grito, 2.5), ("soul", _almas, 3.0), ("hurricane", _furacao, 2.5), ("blades", _laminas, 2.8), ("feathers", _penas, 4.0), ("downburst", _corrente, 2.25), ("vacuum", _vacuo, 4.0), ("storm", _tempestade, 2.5)):
    for pre, voa in (("skill_", False), ("fly_", True)): LISTA[pre + nome] = ((lambda t, f=f, voa=voa: f(t, voa)), dur, "once")


# ========================================================== quadros-chave =========================================================
PASSO = .05
def quadros(f, duracao, modo):
    """Amostra a função e devolve osso -> canal -> [(t, x, y, z)], sem voltas de 360 graus e só com os quadros que a interpolação precisa."""
    n = max(1, round(duracao / PASSO)); tempos = [duracao * i / n for i in range(n + 1)]; P = [f(0.0 if modo == "loop" and i == n else t).resolve() for i, t in enumerate(tempos)]; out = {}
    for osso in {o for p in P for o in p}:
        v = np.array([p.get(osso, [0.0] * 6) for p in P]); v[:, :3] = np.degrees(np.unwrap(np.radians(v[:, :3]), axis=0)); v[:, :3] -= 360 * np.round(v[0, :3] / 360); d = {}
        for canal, c in (("rotation", v[:, :3]), ("position", v[:, 3:])):
            if np.abs(c).max() > (.02 if canal == "rotation" else .01): d[canal] = enxuga(tempos, c, .10 if canal == "rotation" else .02)
        if d: out[osso] = d
    for osso in {o for p in P for o in p.escala}:
        c = np.array([p.escala.get(osso, (1, 1, 1)) for p in P])
        if np.abs(c - 1).max() > .002: out.setdefault(osso, {})["scale"] = enxuga(tempos, c, .003)
    return out
def enxuga(tempos, c, tol):
    fica, i = [0], 0
    while i < len(c) - 1:
        j = i + 1
        while j + 1 < len(c) and j + 1 - i <= 5:
            k = np.arange(i, j + 2); u = ((k - i) / (j + 1 - i))[:, None]
            if np.abs(c[i] * (1 - u) + c[j + 1] * u - c[k]).max() > tol: break
            j += 1
        fica.append(j); i = j
    return [[round(tempos[i], 4), *(round(float(x), 3) for x in c[i])] for i in fica]
def montar(): return {nome: dict(duracao=d, modo=m, ossos=quadros(f, d, m)) for nome, (f, d, m) in LISTA.items()}
