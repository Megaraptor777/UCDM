"""
As animações do Royal Saurophaganax. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção
do Blockbench 5: ângulos em graus no espaço do modelo. x+ levanta o que aponta para a frente (e abaixa a cauda) e leva para a frente o
que pende; y+ vira para a esquerda dele; z+ tomba para a esquerda dele.

É um terópode: o corpo é uma gangorra sobre o quadril, a cauda responde ao pescoço, e os braços, curtos, acompanham. As pernas não são
animadas ângulo por ângulo: cada pé tem um alvo e as juntas são resolvidas até ele (cinemática inversa), então pé no chão não escorrega.
`walk`, `run` e `sprint` são tocados pela distância percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio.

Os tempos dos golpes e das habilidades são os do SaurophaganaxEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ossos, rot, euler

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
PES = ("_e", "_d")
AP, DUR_P, AG, DUR_G, AS, DUR_S = 7.4, .60, 12.0, .37, 14.0, .33       # meia passada (unidades) e fração da volta com o pé no chão
PASSADA = dict(walk=2 * AP / DUR_P, run=2 * AG / DUR_G, sprint=2 * AS / DUR_S)


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def linha(t, *ks):
    """Valor em t passando pelos pares (tempo, valor), com partida e chegada macias em cada trecho."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def curva(t, *ks):
    """Como `linha`, mas sem parar em cada ponto (Catmull-Rom)."""
    if t <= ks[0][0]: return ks[0][1]
    if t >= ks[-1][0]: return ks[-1][1]
    i = max(k for k in range(len(ks)) if ks[k][0] <= t); a, b = ks[i], ks[i + 1]; d = b[0] - a[0]; u = (t - a[0]) / d
    m = lambda k: 0 if k in (0, len(ks) - 1) else (ks[k + 1][1] - ks[k - 1][1]) / (ks[k + 1][0] - ks[k - 1][0])
    return a[1] * (2 * u ** 3 - 3 * u * u + 1) + m(i) * d * (u ** 3 - 2 * u * u + u) + b[1] * (3 * u * u - 2 * u ** 3) + m(i + 1) * d * (u ** 3 - u * u)
def onda(f, atraso=0.0): return math.sin(2 * math.pi * f - atraso)
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def treme(t, f=4.7, d=0.0): return math.sin(2 * math.pi * f * t + d) * .7 + math.sin(2 * math.pi * f * 1.63 * t + 1.3 + d) * .3
def impacto(t, t0, forca=1.0): return forca * math.exp(-(t - t0) * 7) * math.cos((t - t0) * 24) if t >= t0 else 0.0

def uni(v): return v / np.linalg.norm(v)
def eixo(v, g):
    """Giro de `g` graus em volta de `v`."""
    x, y, z = uni(v); a = math.radians(g); K = np.array([[0, -z, y], [z, 0, -x], [-y, x, 0]]); return np.eye(3) + math.sin(a) * K + (1 - math.cos(a)) * K @ K
def quadro(a, n): a = uni(a); n = uni(n - a * (n @ a)); return np.stack([a, n, np.cross(a, n)], 1)
def menor(a, b):
    """O menor giro que leva a direção `a` até `b`."""
    a, b = uni(a), uni(b); v = np.cross(a, b); s = np.linalg.norm(v)
    return np.eye(3) if s < 1e-6 else eixo(v, math.degrees(math.atan2(s, a @ b)))
def parte(R, w):
    """A fração `w` do giro `R`."""
    g = math.degrees(math.acos(max(-1, min(1, (np.trace(R) - 1) / 2)))); v = np.array([R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]])
    return np.eye(3) if g < .01 or np.linalg.norm(v) < 1e-9 else eixo(v, g * w)
def dobra(p, alvo, a, b, cot):
    """Duas peças em corrente (`a`, `b`, como estão paradas) de `p` até `alvo`, com a junta do meio para o lado `cot`: os dois giros."""
    la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - p; D = min(max(np.linalg.norm(d), abs(la - lb) + 1.0), (la + lb) * .992); u = uni(d); e = uni(cot - u * (cot @ u))
    x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-6, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n, n2 = np.cross(a, b), np.cross(a2, b2)
    return quadro(a2, n2) @ quadro(a, n).T, quadro(b2, n2) @ quadro(b, n).T
CALCANHAR = np.array([0, -2.8, 2.4])      # do tornozelo à quina de trás da sola
DEDO = uni(rot(34, 0, 0) @ np.array([0, -1.0, 0]))      # para onde aponta o dedo do meio, parado


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]; `pes`: desvio de cada pé (dx, dy, dz, giro); `volta`: os dois pés giram em volta do corpo."""
    def __init__(self): super().__init__(); self.pes = {k: [0.0, 0.0, 0.0, 0.0] for k in PES}; self.escala = {}; self.volta = 0.0
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def pe(self, qual, dx=0, dy=0, dz=0, giro=0):
        for i, a in enumerate((dx, dy, dz, giro)): self.pes[qual][i] += a
        return self
    def pescoco(self, x=0, cabeca=0, y=0, z=0):
        """Curva o pescoço todo (`x` repartido entre as três peças) e a cabeça; `y`/`z` vão até o focinho."""
        for o, w in (("pescoco_1", .38), ("pescoco_2", .34), ("pescoco_3", .28)): self.soma(o, x * w, y * w * .7, z * w * .4)
        return self.soma("cabeca", cabeca, y * .3, z * .6)
    def boca(self, a):
        """Quanto a mandíbula abre além de como está na imagem; -12 fecha a boca."""
        return self.soma("mandibula", -a)
    def cauda(self, f, base=0, amp=1.4, lado=5.0, y=0):
        """Uma onda que corre da raiz à ponta; `base` negativo ergue, `y` encurva toda para a esquerda do focinho (a ponta vai para a direita dele)."""
        for i in range(4): self.soma(f"cauda{i + 1}", base * (1.3, 1.1, .9, .7)[i] / 4 + amp * onda(f * 2, .8 * i) * (.6 + .2 * i), y / 4 + lado * onda(f, .75 * i) * (.5 + .25 * i))
        return self
    def braco(self, k, x=0, abre=0, cot=0, punho=0, fecha=0, gira=0):
        """`x` leva o braço para a frente, `abre` o afasta do corpo, `cot` ergue o antebraço, `punho` ergue a mão, `fecha` curva os dedos para a palma, `gira` vira a palma para trás."""
        s = -1 if k == "_e" else 1; self.soma("braco" + k, x, 0, s * abre); self.soma("antebraco" + k, cot); self.soma("mao" + k, punho, s * gira)
        return self.soma("dedos" + k, *euler(eixo(np.cross(DEDO, (-s, 0, 0)), fecha))) if fecha else self
    def bracos(self, *a, **k):
        for l in PES: self.braco(l, *a, **k)
        return self

    def mundo(self, osso):
        if osso is None: return np.eye(3), np.zeros(3)
        A, V = self.mundo(PAI[osso]); v = self.get(osso, [0.0] * 6); base = PIVO[PAI[osso]] if PAI[osso] else np.zeros(3)
        return A @ rot(*v[:3]), V + A @ (PIVO[osso] - base + v[3:])
    def _soma(self, osso, R): self.soma(osso, *euler(R))
    def resolve_pernas(self):
        G = rot(0, self.volta, 0)
        for l in PES:
            cx, pn, cn, pe = ("coxa" + l, "perna" + l, "canela" + l, "pe" + l); dx, dy, dz, giro = self.pes[l]; F = G @ rot(giro, 0, 0)
            B, V = self.mundo("bacia"); q = V + B @ (PIVO[cx] - PIVO["bacia"]); 
            # erguido o calcanhar, os dedos ficam onde estavam; erguida a ponta, é o calcanhar que não entra no chão
            d = PIVO["artelhos" + l] - PIVO[pe]; fica = d - rot(giro, 0, 0) @ d if giro < 0 else (0, max(0, (CALCANHAR - rot(giro, 0, 0) @ CALCANHAR)[1]), 0)
            alvo = G @ (PIVO[pe] + (dx, 0, dz) + fica) + (0, dy, 0); c = PIVO[pe] - PIVO[cn]
            a, b = PIVO[pn] - PIVO[cx], PIVO[cn] - PIVO[pn]; alcance = (np.linalg.norm(a) + np.linalg.norm(b)) * .985; g = .6 * min(0, giro) + .35 * max(0, giro)
            for _ in range(20):      # se o joelho não alcança, o metatarso se endireita na direção dele
                C = G @ rot(g, 0, 0); j = alvo - C @ c
                if np.linalg.norm(j - q) <= alcance: break
                g += 2.5 if (rot(g + 1, 0, 0) @ -c - (rot(g, 0, 0) @ -c)) @ (G.T @ (q - j)) > 0 else -2.5
            r = a + b; cot = G @ (a - r * (a @ r) / (r @ r)); cot = menor(G @ r, j - q) @ cot
            R1, R2 = dobra(q, j, a, b, cot); D = B.T @ R1; self._soma(cx, D); self._soma("anca" + l, D.T @ parte(D, .85)); self._soma(pn, R1.T @ R2); self._soma(cn, R2.T @ C); self._soma(pe, C.T @ F)
            if giro < 0 and dy < 4: self.soma("artelhos" + l, -giro * (1 - dy / 4))
        return self


def K(t, *ks): return float(curva(t, *ks))
def base(t, f=None, r=1.0):
    """Respiração e um leve balanço em tudo: o corpo de onde as outras poses partem."""
    f = t / 5 if f is None else f; p = Pose(); o = lambda a=0.0: r * onda(f * 2, a)
    p.soma("corpo", .6 * o(.4), 0, r * .8 * onda(f), r * .5 * onda(f, .2), .45 * o(.5), 0); p.soma("torax", .9 * o()); p.pescoco(3.2 * o(.9), -2.6 * o(1.3), r * 4 * onda(f, 1.1), r * 1.5 * onda(f, 2)); p.boca(-3.5 + 2.2 * o(1.4))
    for k, d in zip(PES, (0, .9)): p.braco(k, 3 * o(.6 + d), 1.2 * o(.2 + d), 3.5 * o(1.1 + d), 4 * o(1.7 + d), 5 * o(2 + d))
    return p.cauda(f, 0, 1.2 * r, 5 * r)


# =================================================== parado e andando ===================================================
def idle(t):
    """Respira fundo; a certa altura vira a cabeça, fareja o ar aos trancos, volta e estala as mandíbulas com um tranco do pescoço."""
    p = base(t); s = linha(t, (.8, 0), (1.35, 1), (2.35, 1), (2.95, 0)); g = K(t, (3.35, 0), (3.62, 1), (3.76, -1), (4.0, -.3), (4.35, 0))
    p.pescoco(8 * s + 5 * g, 4 * s + 2.4 * s * onda(t * 3.2) + 3 * g, -22 * s, -7 * s); p.boca(4 * morro(t, 1.4, 2.3) + (14 * max(0, g) - 8 * max(0, -g)))
    p.cauda(0, 0, 0, 0, 12 * s)
    for k, d in (("_e", 0), ("_d", .14)): q = linha(t - d, (2.9, 0), (3.2, 1), (3.55, 1), (3.95, 0)); p.braco(k, 8 * q, 5 * q, 14 * q, 10 * q, 34 * q)
    return p


def ciclo(p, k, f, meia, chao, ergue, centro, bico):
    """Um pé na volta `f`: no chão vai para trás na velocidade do corpo, soltando o calcanhar; no ar volta para a frente em arco."""
    f %= 1
    if f < chao: u = f / chao; p.pe(k, 0, 0, centro - meia + 2 * meia * u, -bico * .55 * max(0, (u - .62) / .38) ** 1.4 + 8 * max(0, 1 - u * 6)); return
    u = (f - chao) / (1 - chao); h = math.sin(math.pi * u ** .8); v = 2 * meia / chao * (1 - chao); a, b = centro + meia, centro - meia
    z = a * (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) + b * (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u)
    p.pe(k, 0, ergue * h, z, K(u, (0, -bico * .55), (.3, -bico), (.68, -bico * .25), (.88, 13), (1, 8)))


def walk(t):
    """Pesado e seguro: o quadril gira e tomba sobre a perna de apoio, a cabeça avança a cada passo e a cauda serpenteia no contrapeso."""
    f = t / 1.5; p = base(t, f, .3)
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, AP, DUR_P, 5.0, -.5, 46)
    p.soma("corpo", -1 + 1.4 * onda(2 * f, 1.1), 0, 0, 1.2 * onda(f, -1.2), -1.4 + .9 * onda(2 * f, .5), 0); p.soma("bacia", 0, 6 * onda(f, 1.75), 3.2 * onda(f, -1.2)); p.soma("torax", 1.4 * onda(2 * f, 1.8), -7 * onda(f, 1.75), -2 * onda(f, -1.2))
    p.pescoco(-2 + 5 * onda(2 * f, 2.2), 2 - 4.5 * onda(2 * f, 2.6), 5 * onda(f, 1.75))
    for k, s in (("_e", 1), ("_d", -1)): p.braco(k, 9 * s * onda(f, 1.9), 2, 6 * s * onda(f, 2.5), 5 * onda(2 * f, 1), 10)
    return p.cauda(f, -4, 1.6, 7)


def corre(t, volta, meia, chao, ergue, bico, baixa, inclina, estica):
    """As corridas: corpo baixo e estendido, a cauda reta atrás, o focinho firme na presa enquanto o tronco sobe e desce."""
    f = t / volta; p = Pose()
    for k, fase in (("_e", 0), ("_d", .5)): ciclo(p, k, f - fase, meia, chao, ergue, -1.0, bico)
    o = onda(2 * f, 2.1)
    p.soma("corpo", -inclina + 2.2 * onda(2 * f, 1.0), 0, 0, .8 * onda(f, -1.2), -baixa + 1.5 * o, 0); p.soma("bacia", 0, 9 * onda(f, 1.75), 3.5 * onda(f, -1.2)); p.soma("torax", 1.6 * onda(2 * f, 1.7), -11 * onda(f, 1.75), -2.5 * onda(f, -1.2))
    p.pescoco(-estica - 3.4 * onda(2 * f, 2.0), estica * .8 + inclina * .75 + 2.4 * onda(2 * f, 2.3), 5 * onda(f, 1.75)); p.boca(2 + 5 * onda(2 * f, 1.4))
    for k, s in (("_e", 1), ("_d", -1)): p.braco(k, -26 + 9 * s * onda(f, 1.9), 3, 34 + 8 * s * onda(f, 2.6), 16 + 6 * onda(2 * f, .8), 30)
    return p, f, o
def run(t):
    p, f, o = corre(t, .8, AG, DUR_G, 7.0, 66, 2.0, 7, 12); p.cauda(f, 3, 0, 6)
    for i in range(4): p.soma(f"cauda{i + 1}", 2.2 * onda(2 * f, 2.4 + .7 * i))
    return p
def sprint(t):
    """O arranque do Mayfly: quase deitado sobre a própria velocidade, pescoço em flecha e braços colados ao peito."""
    p, f, o = corre(t, .6, AS, DUR_S, 8.0, 74, 3.6, 12, 22); p.cauda(f, 9, 0, 3); p.boca(6); p.bracos(-16, -2, 22, 14, 20)
    for i in range(4): p.soma(f"cauda{i + 1}", 1.6 * onda(2 * f, 2.4 + .7 * i))
    return p


def jump(t):
    """O salto: empurra o chão com as duas pernas, estica-se inteiro e recolhe as garras dos pés à frente."""
    p = Pose(); e = K(t, (0, 0), (.14, 1), (.36, .35), (.75, 0)); r = linha(t, (.18, 0), (.62, 1))
    p.soma("corpo", 13 * e - 5 * r); p.soma("torax", 4 * e); p.pescoco(-12 * e + 6 * r, -4 * e + 3 * r); p.boca(4 + 12 * e); p.bracos(26 * r - 14 * e, 16 * r, 18 * r, 14 * r, -22 * r)
    for k, s in (("_e", 0), ("_d", 1)): p.pe(k, 0, 8.0 * r, 6 * e - (2.5 + 2 * s) * r, -46 * e + 10 * r)
    return p.cauda(0, -10 * e - 14 * r, 0, 0)
def land(t):
    """Aterrissa: os pés tocam o chão em 0,1 s, as pernas engolem o tombo, a cabeça quase raspa no chão e o corpo se ergue."""
    p = Pose(); q = K(t, (0, .1), (.10, .55), (.26, 1.1), (.52, .8), (.85, .2), (1.1, 0)); ar = linha(t, (0, 1), (.10, 0)); i = impacto(t, .10)
    p.soma("corpo", -9 * q, 0, 0, 0, -8.5 * q + 4 * ar - .6 * i, 1.0 * q); p.soma("torax", -4 * q); p.pescoco(-12 * q + 6 * ar - 6 * i, 20 * q + 5 * i); p.boca(13 * q); p.cauda(0, -16 * q - 12 * i, 0, 0); p.bracos(26 * ar - 10 * q, 12 * q + 14 * ar, 30 * q, 16 * q, -24 * q)
    for k, s in (("_e", -1), ("_d", 1)): p.pe(k, 1.4 * s * linha(t, (0, 1), (.75, 1), (1.05, 0)), 6 * ar + 1.8 * morro(t, .74, 1.06), -2.0 * ar - 1.5 * s * linha(t, (0, 1), (.75, 1), (1.05, 0)), 8 * ar)
    return p


# ======================================================== golpes ========================================================
def attack_bite(t):
    """Recolhe o pescoço em S com a boca escancarando, dá o bote com um passo e fecha as mandíbulas em 0,5 s; sacode a presa e solta."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.27, v[0]), (.47, v[1]), (.60, v[2]), (.84, v[3]), (1.1, 0)); s = linha(t, (.52, 0), (.60, 1), (.82, 1), (.95, 0)) * onda((t - .52) / .16)
    p.soma("corpo", k(9, -12, -12, -6), 0, 3 * s, 0, k(-2.5, -4.5, -4.5, -2), k(5, -10, -9, -4)); p.soma("torax", k(6, -5, -5, -2), 5 * s); p.pescoco(k(30, -26, -23, -9), k(-24, 32, 27, 10), 22 * s, 18 * s); p.boca(linha(t, (0, 0), (.27, 24), (.42, 34), (.50, -11), (.86, -10), (1.06, 0)))
    for l, d in (("_e", 0), ("_d", 1)): p.braco(l, k(-18, 34, 28, 8) + 5 * s, k(6, 14, 10, 3), k(26, -14, -6, 0), k(14, 10, 6, 2), k(24, -30, 14, 8))
    p.pe("_e", 0, 3.8 * morro(t, .27, .47) + 2.6 * morro(t, .86, 1.08), -10 * linha(t, (.27, 0), (.47, 1), (.86, 1), (1.08, 0)), -20 * morro(t, .27, .47)); p.pe("_d", 0, 0, 0, -24 * linha(t, (.36, 0), (.52, 1), (.78, 1), (1.02, 0)))
    return p.cauda(0, k(-12, 3, 3, 1), 0, 0, -16 * s)


def attack_crest(t):
    """A cabeçada com a crista em brasa: abaixa o focinho até o chão, investe em 0,55 s e em 0,65 s arremessa a cabeça para o alto."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.32, v[0]), (.42, v[0]), (.57, v[1]), (.74, v[2]), (.92, v[3]), (1.3, 0))
    p.soma("corpo", k(-8, -17, 15, 14), 0, 0, 0, k(-6, -5, -1.0, -.5), k(5, -11, -10, -6)); p.soma("torax", k(-4, -6, 8, 7)); p.pescoco(k(-20, -13, 32, 27), k(-22, -20, 24, 18)); p.boca(k(-9, -10, 14, 22))
    r = onda((t - .24) / .12) * linha(t, (.22, 0), (.30, 1), (.40, 1), (.48, 0)); p.pescoco(0, 0, 5 * r, 5 * r)
    p.bracos(k(-14, -24, 34, 30), k(2, 4, 26, 22), k(20, 26, 18, 14), k(10, 12, 24, 18), k(28, 32, -28, -20))
    p.pe("_d", 0, 3.6 * morro(t, .40, .58) + 2.4 * morro(t, 1.04, 1.27), -12 * linha(t, (.40, 0), (.58, 1), (1.04, 1), (1.27, 0)), -18 * morro(t, .40, .58)); g = linha(t, (.42, 0), (.60, 1), (.84, 1), (1.12, 0)); p.pe("_e", 0, 0, 0, -26 * g)
    return p.cauda(0, k(4, 8, -22, -18), 0, 0)


def attack_claw(t):
    """Um passo à frente torcendo o tronco: a garra direita desce de fora para dentro em 0,5 s e a esquerda cruza logo atrás (0,65 s)."""
    p = Pose(); k = lambda *v: K(t, (0, 0), (.29, v[0]), (.50, v[1]), (.65, v[2]), (.84, v[3]), (1.1, 0))
    p.soma("corpo", k(8, -11, -13, -6), k(-11, 9, -7, -2), k(-4, 3, -3, 0), 0, k(-1, -6.5, -7, -3), k(3, -9, -10, -4)); p.soma("torax", k(6, -8, -9, -3), k(-17, 20, -17, -5), k(-6, 5, -5, -1)); p.pescoco(k(4, 12, 14, 5), k(-4, 8, 10, 4), k(20, -20, 17, 5)); p.boca(k(12, 22, 18, 4))
    p.braco("_d", k(58, 46, -4, 0), k(58, -8, -14, 0), k(34, 8, 32, 6), k(24, -10, 0, 0), k(-34, -14, 40, 18)); p.braco("_e", k(-16, 52, 44, 8), k(8, 50, -10, 0), k(30, 26, 4, 4), k(10, 20, -10, 0), k(26, -32, 8, 12))
    p.pe("_d", 0, 3.8 * morro(t, .28, .48) + 2.4 * morro(t, .87, 1.08), -10 * linha(t, (.28, 0), (.48, 1), (.87, 1), (1.08, 0)), -18 * morro(t, .28, .48)); g = linha(t, (.34, 0), (.54, 1), (.76, 1), (1.0, 0)); p.pe("_e", 0, 0, 0, -22 * g)
    return p.cauda(0, k(-8, 4, 4, 2), 0, 0, k(18, -20, 14, 4))


def attack_tail(t):
    """De costas para a presa: recolhe a cauda para um lado e gira o corpo inteiro, varrendo tudo atrás dele; o meio da volta é em 0,75 s."""
    p = Pose(); q = linha(t, (.05, 0), (.36, 1), (.98, 1), (1.35, 0)); y = -K(t, (0, 0), (.44, 30), (.58, 26), (.75, -8), (.90, -34), (1.02, -37), (1.4, 0)); r = -K(t, (0, 0), (.44, 50), (.60, 70), (.75, 26), (.90, -46), (1.04, -66), (1.22, -20), (1.4, 0))
    p.volta = .55 * y; p.soma("corpo", -5 * q, y, .14 * y, 0, -4.5 * q, 0); p.soma("bacia", 0, .3 * y); p.soma("torax", -2 * q, -.7 * y); p.pescoco(4 * q, 6 * q, -.6 * y); p.boca(20 * morro(t, .4, 1.15)); p.cauda(0, 8 * q, 0, 0, r)
    for l, s in (("_e", -1), ("_d", 1)): p.braco(l, 14 * q - .2 * s * y, 20 * q, 16 * q, 10 * q, -20 * q); p.pe(l, 1.6 * s * q, 3.2 * morro(t, .06 + .08 * (s > 0), .32 + .08 * (s > 0)) + 2.8 * morro(t, .58 + .1 * (s < 0), .80 + .1 * (s < 0)) + 2.2 * morro(t, 1.06 + .08 * (s > 0), 1.3 + .08 * (s > 0)), 0)
    return p


def attack_stomp(t):
    """Ergue o pé direito até o peito, com o corpo todo recuado sobre o outro, e o crava no chão em 0,7 s."""
    p = Pose(); u = K(t, (.05, 0), (.42, 1), (.56, 1.06), (.70, 0)) if .05 < t < .70 else 0; f = linha(t, (.12, 0), (.50, 1), (.98, 1), (1.32, 0)); q = K(t, (.62, 0), (.72, 1), (.86, .9), (1.12, .3), (1.4, 0)) if t > .62 else 0; i = impacto(t, .70, 1.1); v = morro(t, .98, 1.32)
    p.soma("corpo", 14 * u - 11 * q, 0, 6 * u, -2.6 * u, .8 * u - 6.0 * q - .7 * i, 3 * u - 3 * q); p.soma("torax", 6 * u - 4 * q); p.pescoco(9 * u - 9 * q - 6 * i, -13 * u + 13 * q + 4 * i, 0, -6 * u); p.boca(10 * u + 26 * linha(t, (.60, 0), (.72, 1), (.95, 1), (1.25, 0))); p.cauda(0, -15 * u + 3 * q - 12 * i, 0, 0, -10 * u)
    p.pe("_d", -1.0 * f, 13 * u + 2.2 * v, -9 * f, 26 * u); p.pe("_e", 0, 0, 0, 0); p.bracos(22 * u - 12 * q, 18 * u + 14 * q, 14 * u + 16 * q, 10 * u, -26 * u - 18 * q)
    return p


# ====================================================== habilidades =====================================================
def skill_flame(t):
    """Lança-chamas: recua enchendo o peito (0,75 s), finca os pés e sopra até 3,75 s, tremendo com a força do jato."""
    p = Pose(); a = K(t, (0, 0), (.45, 1), (.62, 1.06), (.76, 0)) if t < .76 else 0; q = linha(t, (.60, 0), (.76, 1), (3.75, 1), (4.2, 0)); tr = treme(t, 6) * linha(t, (.74, 0), (.9, 1), (3.65, 1), (3.8, 0)); o = q * onda((t - .75) / 1.5); r = morro(t, 3.72, 4.25)
    p.soma("corpo", 12 * a - 9 * q + .3 * tr, 1.5 * o, 0, 0, -2 * a - 5.5 * q + .12 * tr, 4 * a + 1.0 * q); p.soma("torax", 8 * a - 4 * q, 2 * o); p.pescoco(24 * a - 13 * q + .5 * tr + 6 * r, -24 * a + 33 * q + .5 * tr + 4 * r, 4 * o, 1.2 * tr); p.boca(-10 * a + 27 * q + 1.2 * tr); p.cauda(t / 1.5, -14 * a + 2 * q + .8 * tr, .8 * q, 4 * q)
    for k, d in (("_e", 0), ("_d", .8)): p.braco(k, -16 * a + 18 * q, 6 * a + 22 * q, 24 * a + 12 * q + 2 * treme(t, 4, d) * q, 14 * q, 24 * a - 28 * q + 5 * q * onda(t / .75, d))
    m = linha(t, (.42, 0), (.70, 1), (3.82, 1), (4.15, 0)); h = morro(t, .42, .70) + morro(t, 3.82, 4.15); p.pe("_e", -1.4 * m, 2.8 * h, -5.0 * m, -12 * h); p.pe("_d", 1.4 * m, 2.2 * (morro(t, .50, .76) + morro(t, 3.9, 4.22)), 3.5 * linha(t, (.50, 0), (.76, 1), (3.9, 1), (4.22, 0)))
    return p


def cospe(n):
    """Bolas de Fogo: `n` cusparadas, a primeira em 0,7 s e as outras a cada 0,3 s; o pescoço estala a cada uma e a última sai com o corpo todo."""
    fim = .70 + .30 * (n - 1)
    def f(t):
        p = Pose(); w = linha(t, (0, 0), (.30, 1), (fim + .15, 1), (fim + .65, 0)); a = K(t, (0, 0), (.42, 1), (.60, 1.05), (.70, 0)) if t < .70 else 0
        c = 0.0      # + estala para a frente; - recolhe
        for j in range(n):
            h = .70 + .30 * j; g = 1.45 if j == n - 1 else 1.0; c += g * (K(t, (h - .07, 0), (h, 1), (h + .07, .8), (h + (.24 if j < n - 1 else .5), 0)) if h - .07 < t < h + .5 else 0)
            if j: c -= .75 * morro(t, h - .22, h - .03)
        lado = sum(((-1) ** j) * morro(t, .55 + .30 * j, .85 + .30 * j) for j in range(n))
        p.soma("corpo", 9 * a - 5 * c - 3 * w, 0, 1.5 * lado, 0, -1.5 * a - 2.5 * w - 1.0 * c, 3.5 * a - 3.0 * c); p.soma("torax", 6 * a - 4 * c, 3 * lado); p.pescoco(24 * a - 14 * c, -20 * a + 28 * c, 5 * lado, 4 * lado); p.boca(-9 * w + 4 * a + 30 * max(0, c)); p.cauda(0, -10 * a + 5 * c, 0, 0, -8 * lado)
        p.bracos(-16 * a + 12 * c, 5 * w + 6 * c, 18 * a + 8 * w, 6 * w, 26 * a - 16 * c)
        m = linha(t, (.10, 0), (.40, 1), (fim + .25, 1), (fim + .60, 0)); h = morro(t, .10, .40) + morro(t, fim + .25, fim + .60); p.pe("_d", .8 * m, 2.8 * h, -5.5 * m, -14 * h); p.pe("_e", -.6 * m, 0, 0, 0)
        return p
    return f


PISADAS = (2.40, 3.20, 4.00)
def skill_rain(t):
    """Chuva de Magma: enche o peito (0,6 s), vomita uma coluna de lava para o céu até 2 s e chama as bolas pisoteando o chão (2,4 s, 3,2 s e 4 s)."""
    p = Pose(); a = K(t, (0, 0), (.36, 1), (.50, 1.04), (.62, 0)) if t < .62 else 0; c = linha(t, (.42, 0), (.66, 1), (1.98, 1), (2.32, 0)); tr = treme(t, 6.5) * linha(t, (.6, 0), (.75, 1), (1.85, 1), (2.05, 0)); w = linha(t, (1.95, 0), (2.3, 1), (4.35, 1), (4.95, 0)); i = 0.0
    p.soma("corpo", -8 * a + 22 * c + .3 * tr, 0, .4 * tr, 0, -4 * a - 2.5 * c - 2 * w, 1.5 * c); p.soma("torax", -4 * a + 9 * c); p.pescoco(-18 * a + 28 * c + .6 * tr + 6 * w, -14 * a + 24 * c + .6 * tr - 4 * w, 0, 1.5 * tr); p.boca(-10 * a + 30 * c + tr - 6 * w); p.cauda(t / 1.6, 4 * a - 27 * c - 4 * w, .8, 5 * w)
    p.bracos(-14 * a + 20 * c, 4 * a + 34 * c + 6 * w, 22 * a + 14 * c + 8 * w, 16 * c, 26 * a - 32 * c)
    for n, h in enumerate(PISADAS):
        k = PES[1 - n % 2]; s = 1 if k == "_d" else -1; u = math.sin(math.pi * ((t - h + .42) / .42) ** .7) if h - .42 < t < h else 0; i += impacto(t, h, .9) if t < h + .7 else 0; g = morro(t, h - .10, h + .42)
        p.pe(k, 0, 9 * u, -4 * u, 14 * u); p.soma("corpo", 5 * u, 0, 6 * s * u, -s * 2.2 * u); p.pescoco(6 * u - 9 * g, 6 * g - 4 * u, 0, -5 * s * u); p.boca(26 * g); p.cauda(0, 0, 0, 0, -9 * s * u); p.bracos(10 * u, 10 * u, 0, 0, -10 * u)
    p.soma("corpo", 0, 0, 0, 0, -.8 * i); p.pescoco(-4 * i, 3 * i); p.cauda(0, -8 * i, 0, 0)
    m = linha(t, (.30, 0), (.58, 1), (4.45, 1), (4.85, 0)); p.pe("_e", -1.5 * m, 2.4 * (morro(t, .30, .58) + morro(t, 4.45, 4.85)), 0); p.pe("_d", 1.5 * m, 2.4 * (morro(t, .38, .64) + morro(t, 4.52, 4.92)), 0)
    return p


def skill_scorching(t):
    """Fogo Escaldante: de boca aberta para o alto, o sol cresce entre as mandíbulas e o empurra para trás; em 3,7 s recua inteiro e em 4 s o arremessa."""
    p = Pose(); g = suave(t / 3.4); h = linha(t, (.10, 0), (.70, 1), (3.55, 1), (3.98, 0)); a = K(t, (3.30, 0), (3.72, 1), (3.84, 1.05), (4.0, 0)) if 3.3 < t < 4 else 0; v = K(t, (3.86, 0), (4.0, 1), (4.12, 1.08), (4.45, .7), (5.0, 0)) if t > 3.86 else 0; tr = treme(t, 6) * (.25 + .75 * g) * linha(t, (.5, 0), (.9, 1), (3.8, 1), (3.95, 0))
    p.soma("corpo", (4 + 8 * g) * h + 9 * a - 12 * v + .35 * tr, 0, .35 * tr, 0, (-2 - 4 * g) * h - 2 * a - 5 * v + .1 * tr, (1 + 4 * g) * h + 4 * a - 9 * v); p.soma("torax", (3 + 5 * g) * h + 5 * a - 6 * v); p.pescoco((8 + 10 * g) * h + 16 * a - 17 * v + .5 * tr, (6 + 4 * g) * h - 4 * a + 30 * v + .5 * tr, 0, 1.4 * tr); p.boca((22 + 10 * g) * h + 4 * a + 32 * v + 1.2 * tr)
    p.cauda(t / 2, -(6 + 11 * g) * h - 12 * a + 5 * v + 1.2 * tr, .8 * h, 4 * h)
    for k, d in (("_e", 0), ("_d", 1)): p.braco(k, (14 + 16 * g) * h - 14 * a + 38 * v, (14 + 18 * g) * h + 8 * a + 12 * v, 18 * h + 12 * a - 10 * v, 14 * h + 8 * v, (-18 - 10 * g) * h + 30 * a - 34 * v + 5 * h * onda(t / .8, d))
    m = linha(t, (.16, 0), (.46, 1), (3.84, 1), (4.0, .55), (4.55, .55), (4.92, 0)); p.pe("_d", 1.6 * m, 2.6 * morro(t, .16, .46) + 2.0 * morro(t, 4.6, 4.92), 5.5 * m, 0)
    n = linha(t, (3.80, 0), (4.0, 1), (4.5, 1), (4.86, 0)); p.pe("_e", -1.4 * linha(t, (.30, 0), (.6, 1), (4.5, 1), (4.86, 0)), 2.2 * morro(t, .30, .6) + 3.6 * morro(t, 3.80, 4.0) + 2.2 * morro(t, 4.5, 4.86), -11 * n, -16 * morro(t, 3.80, 4.0))
    return p


def mayfly_land(t):
    """Sai do vento ainda a toda, freia com os pés cravados e a cauda no contrapeso, e ergue-se rugindo (1,2 s)."""
    p = Pose(); b = K(t, (0, .8), (.12, 1), (.34, .85), (.58, .2), (.72, 0)); w = K(t, (.42, 0), (.68, 1), (.92, .9), (1.2, 0)) if t > .42 else 0; i = impacto(t, .06, .8); tr = treme(t, 7) * linha(t, (.55, 0), (.65, 1), (.9, 1), (1.05, 0))
    p.soma("corpo", 12 * b + 9 * w, 0, .3 * tr, 0, -8.5 * b - .6 * i - 1.5 * w, 7 * b); p.soma("torax", 6 * b + 6 * w); p.pescoco(-8 * b + 12 * w + .7 * tr, 6 * b + 13 * w + .7 * tr, 9 * w * onda((t - .55) / .6), 1.5 * tr); p.boca(8 * b + 32 * w + tr); p.cauda(0, -15 * b - 14 * w - 12 * i, 0, 0, 14 * b)
    p.bracos(30 * b + 18 * w, 26 * b + 30 * w, 12 * b + 14 * w, 14 * w, -28 * b - 30 * w); m = linha(t, (0, 1), (.80, 1), (1.12, 0))
    p.pe("_e", -1.6 * m, 2.2 * morro(t, .80, 1.12), -9 * m, 12 * linha(t, (0, 1), (.36, .3), (.5, 0))); p.pe("_d", 1.6 * m, 2.2 * morro(t, .84, 1.16), -4 * linha(t, (0, 1), (.84, 1), (1.16, 0)), 9 * linha(t, (0, 1), (.36, .3), (.5, 0)))
    return p


def death(t):
    """Ruge para o céu, as pernas falham, cai sentado sobre os calcanhares, tenta erguer a cabeça uma última vez e tomba de lado. 3 s, como o BossDeath."""
    p = Pose(); s = K(t, (0, 0), (.24, 1), (.46, .8), (.72, 0)) if t < .72 else 0; q = linha(t, (.50, 0), (.94, 1)); u = morro(t, 1.05, 1.90); c = linha(t, (1.62, 0), (2.30, 1)); i = impacto(t, .94, .9) + impacto(t, 2.30, .8); tr = treme(t, 3.6) * linha(t, (.95, 0), (1.15, 1), (1.65, 1), (1.95, 0))
    p.soma("corpo", 12 * s - 6 * q * (1 - c) - 1 * c, 0, 4 * s + .6 * tr - 13 * c, 0, -14.5 * q * (1 - c) - 16.6 * c - .5 * i, 2 * s + 2 * q); p.soma("torax", 6 * s - 2 * q * (1 - c) - 1 * c, 0, -3 * c)
    p.pescoco(20 * s - 12 * q * (1 - c) + 30 * u - 30 * c - 3 * i, 20 * s - 4 * q * (1 - c) + 14 * u + 16 * c + tr, 8 * s + 20 * c, 12 * c); p.boca(30 * s + 8 * q + 16 * u - 4 * c); p.cauda(0, -14 * s - 2 * q * (1 - c) - 1 * c - 8 * i, 0, 0, -30 * c)
    for k, d in (("_e", 0), ("_d", 1)):
        x = 1 if d else -1; p.braco(k, 24 * s + 26 * q + 14 * d * c, 24 * s + 18 * q + 10 * c, 16 * s + 46 * q, 16 * s + 34 * q, -26 * s + 20 * q); p.pe(k, x * (2.5 * q + 3.5 * c), 1.8 * morro(t, .52 + .08 * d, .86 + .08 * d) + 1.6 * morro(t, 1.7 + .1 * d, 2.1 + .1 * d), -4.0 * q - 3.0 * d * c)
    return p


LISTA = [("idle", 5, "loop", idle), ("walk", 1.5, "loop", walk), ("run", .8, "loop", run), ("sprint", .6, "loop", sprint), ("jump", .75, "hold", jump), ("land", 1.1, "once", land),
         ("attack_bite", 1.1, "once", attack_bite), ("attack_crest", 1.3, "once", attack_crest), ("attack_claw", 1.1, "once", attack_claw), ("attack_tail", 1.4, "once", attack_tail), ("attack_stomp", 1.4, "once", attack_stomp),
         ("skill_flame", 4.25, "once", skill_flame), ("skill_fireballs_3", 2.1, "once", cospe(3)), ("skill_fireballs_4", 2.4, "once", cospe(4)), ("skill_fireballs_5", 2.7, "once", cospe(5)), ("skill_rain", 5, "once", skill_rain),
         ("skill_scorching", 5, "once", skill_scorching), ("mayfly_land", 1.2, "once", mayfly_land), ("death", 3, "hold", death)]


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
    ops = [[c + 360 * round((r - c) / 360) for c, r in zip(o, u)] for o in (v, (v[0] + 180, 180 - v[1], v[2] + 180))]
    return min(ops, key=lambda o: sum((a - b) ** 2 for a, b in zip(o, u)))


def pose(nome, t): return next(l[3] for l in LISTA if l[0] == nome)(t).resolve_pernas()


def montar():
    out = {}
    for nome, dur, modo, f in LISTA:
        n = round(dur * 20); ossos = {}
        for i in range(n + 1):
            p = pose(nome, i / 20)
            for o, v in p.items():
                q = ossos.setdefault(o, {"rotation": [], "position": []}); r = q["rotation"]
                r.append([i / 20, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([i / 20, *v[3:]])
        limpo = {}
        for o, cs in ossos.items():
            for c, ks in cs.items():
                if not ks or all(abs(x) < .02 for k in ks for x in k[1:]): continue
                limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.2, position=.05)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


if __name__ == "__main__": print({k: (len(a["ossos"]), sum(len(c) for o in a["ossos"].values() for c in o.values())) for k, a in montar().items()})
