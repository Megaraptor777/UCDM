"""
As animações do Xal'Thurion. Cada uma é uma função de t (segundos) que devolve a pose; aqui ela vira quadros-chave enxutos na convenção do Blockbench 5: graus,
x+ levanta o que aponta para a frente e leva para trás o que aponta para cima, y+ vira para a esquerda dele, z+ tomba para a esquerda dele. O lado esquerdo é -x,
a frente é -z.

As quatro patas e as quatro mãos têm alvos, resolvidos por cinemática inversa: as patas ficam presas no chão enquanto carregam o corpo; o cotovelo aponta sempre para
fora e para trás, e cotovelo e punho têm limite. O caminho das mãos é contado junto do peito: quem leva o golpe até o chão é o tronco, que se dobra inteiro. `walk`,
`trot` e `run` são tocados pela distância andada (`passada`, unidades por volta). `flinch` é só a diferença para ele parado e se soma ao resto. Os tempos são os do
XalthurionEntity (20 ticks = 1 s).
"""
import copy, math
import numpy as np
from modelo import BOCA, Modelo, euler, rot, uni
LADOS = ("_e", "_d"); BRACOS = ("_e", "_d", "b_e", "b_d"); SOMADAS = ("flinch",)
# quando cada golpe acerta e cada habilidade sai, em segundos
MARTELO, GANCHO, PISAO, COICE, RABO = .7, .55, 1.2, .65, .6
CORTES = (("_d", .7), ("b_e", 1.0), ("_e", 1.3), ("b_d", 1.6))
TAPAS = dict(d="_d", be="b_e", e="_e", bd="b_d")
SINAIS = tuple(1.9 + 2.0 * i for i in range(5))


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
def sinal(l): return -1 if l.endswith("_e") else 1
def lerp(a, b, w): return np.asarray(a, float) * (1 - w) + np.asarray(b, float) * w
def caminho(t, *ks): """Ponto em t por uma curva macia pelos pares (tempo, (x, y, z))."""; return np.array([K(t, *((k[0], k[1][c]) for k in ks)) for c in range(3)])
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
def parte(R, w):
    """A fração `w` do giro `R`."""
    if w <= 0: return np.eye(3)
    if w >= 1: return R
    c = max(-1.0, min(1.0, (np.trace(R) - 1) / 2)); g = math.degrees(math.acos(c))
    if g < .01: return np.eye(3)
    if g > 179.5: v = np.linalg.eigh(R + R.T)[1][:, -1]
    else: v = np.array([R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]])
    return eixo(v, g * w)
def macio(x, lim, ini=.7):
    """`x` até perto de `lim`, chegando nele sem degrau e sem passar."""
    a = abs(x); q = lim * ini; return math.copysign(a if a < q else q + (lim - q) * math.tanh((a - q) / (lim - q)), x)
FLEXAO, PULSO_MAX, TORCE = 116.0, 60.0, 80.0; ESP = np.diag([-1.0, 1, 1]); POLO = dict(a=uni((.72, -.30, .62)), b=uni((.66, -.45, .60)))          # até onde cotovelo e punho vão, e para onde o cotovelo aponta
def punho(R, eixo_ante):
    """O giro da mão sobre o antebraço dentro do que um punho aguenta: dobra e torção contadas separadas."""
    a = uni(eixo_ante); b = R @ a; S = menor(a, b); g = math.degrees(math.acos(max(-1.0, min(1.0, a @ b)))); T_ = S.T @ R; u = uni(np.cross(a, (0, 0, 1) if abs(a[2]) < .8 else (1, 0, 0))); v = T_ @ u; t = math.degrees(math.atan2(np.cross(u, v) @ a, u @ v))
    return parte(S, macio(g, PULSO_MAX) * L(g, (115, 1), (172, .15)) / g if g > .01 else 0) @ eixo(a, macio(t, TORCE) * L(abs(t), (125, 1), (178, 0)))


class Pose(dict):
    def __init__(self, b):
        super().__init__(); self.b = b; self.alvo = {(m, l): np.zeros(5) for m in "ft" for l in LADOS}; self.preso = {k: 0.0 for k in self.alvo}; self.maos = {k: [0.0] * 4 for k in BRACOS}; self.fixa = {k: [] for k in BRACOS}; self.rumo = {k: [] for k in BRACOS}; self.escala = {}
    def soma(self, o, x=0, y=0, z=0, px=0, py=0, pz=0): v = self.setdefault(o, [0.0] * 6); self[o] = [float(a + b) for a, b in zip(v, (x, y, z, px, py, pz))]; return self
    def gira(self, o, R): v = self.setdefault(o, [0.0] * 6); v[:3] = euler(rot(*v[:3]) @ R); return self
    def corpo(self, x=0, y=0, z=0, py=0, pz=0, px=0): return self.soma("corpo", x, y, z, px, py, pz)
    def empina(self, x, py=0, pz=0, eixo_="anca"):
        """Levanta (x+) ou abaixa (x-) a frente, com a anca no lugar (`eixo_="corpo_f"`: com o peito do cavalo no lugar, e a anca sobe)."""
        P = self.b.m.PIVO; c = P["anca"] if eixo_ == "anca" else P["coxaf_d"] * (0, 1, 1); d = c - P["corpo"]; v = d - rot(x, 0, 0) @ d; return self.corpo(x, 0, 0, v[1] + py, v[2] + pz)
    def dorso(self, x=0, y=0, z=0): """O lombo e a anca: x+ encolhe a garupa para baixo."""; self.soma("lombo", x * .5, y * .5, z * .5); return self.soma("anca", x * .5, y * .5, z * .5)
    def tronco(self, x=0, y=0, z=0): """O tronco de gente: x- o dobra para a frente."""; [self.soma(o, x * a, y * b, z * b) for o, a, b in (("bacia", .28, .25), ("cintura", .32, .33), ("peito", .40, .42))]; return self
    def cabeca(self, x=0, y=0, z=0): self.soma("pescoco", x * .45, y * .45, z * .35); return self.soma("cabeca", x * .55, y * .55, z * .65)
    def boca(self, a): """0 é a da imagem, fechada."""; self.soma("mandibula", -max(0, a)); return self.soma("lingua", max(0, a) * .3)
    def cauda(self, x=0, y=0, fase=None, onda_y=0, onda_x=0, atraso=.09, enrola=0):
        """x+ levanta; `enrola` leva a ponta para cima, como a de um escorpião; com `fase`, uma onda corre da garupa para a ponta."""
        for i, (k, e) in enumerate(zip((.7, .9, 1.0, 1.1, 1.3), (-.55, .1, .35, .5, .6))):
            self.soma(f"rabo{i + 1}", -(x * k / 5 + enrola * e), y * k / 5); fase is None or self.soma(f"rabo{i + 1}", -onda_x * k / 5 * onda(2 * fase, atraso * i), onda_y * k / 5 * onda(fase, atraso * i))
        return self
    # as patas
    def pata(self, m, l, dx=0, dy=0, dz=0, giro=0, tarso=0, preso=0.0):
        """Desvio da pata a partir do lugar parado; `giro`: dela (x- aponta os dedos para o chão); `tarso`: do trecho acima, nas de trás (x+ o deita para trás); `preso`: quanto acompanha o corpo."""
        self.alvo[m, l] += (dx * sinal(l), dy, dz, giro, tarso); self.preso[m, l] = max(self.preso[m, l], preso); return self
    def patas(self, m, dx=0, dy=0, dz=0, giro=0, tarso=0, preso=0.0): [self.pata(m, l, dx, dy, dz, giro, tarso, preso) for l in LADOS]; return self
    # as mãos: "_e" e "_d" são as de cima, "b_e" e "b_d" as de baixo
    def mao(self, k, fora=0, y=0, z=0, cot=0): self.maos[k] = [a + b for a, b in zip(self.maos[k], (fora * sinal(k), y, z, cot))]; return self
    def gesto(self, k, t, w, *ks): """O punho por uma curva de pontos junto do peito parado (x = distância do meio), com o peso `w`."""; return self.prende(k, caminho(t, *ks), w)
    def prende(self, k, p, w=1.0, peito=True):
        if w > .001: self.fixa[k].append((np.array(p, float) * (sinal(k), 1, 1), w, peito))
        return self
    def aponta(self, k, dedos, palma, w=1.0, peito=True):
        """Para onde vão os dedos e para onde olha a palma (x+ = para fora do corpo), junto do peito ou no mundo."""
        if w > .001: self.rumo[k].append((uni(np.array(dedos, float) * (sinal(k), 1, 1)), uni(np.array(palma, float) * (sinal(k), 1, 1)), w, peito))
        return self
    def fecha(self, k, a, polegar=None, leque=0):
        """Curva os dedos para a palma (graus por junta; negativo estica) e os abre em leque."""
        n, l = ("b", k[1:]) if k[0] == "b" else ("", k); R = self.b.MAO[n]; q = a if polegar is None else polegar; G = lambda M: M if l == "_d" else ESP @ M @ ESP
        for i in range(3): self.gira(f"dedo{n}{i + 1}{l}", G(R @ rot((1 - i) * leque, 0, 0) @ rot(0, 0, -a) @ R.T)); self.gira(f"ponta{n}{i + 1}{l}", G(R @ rot(0, 0, -a * 1.15) @ R.T))
        self.gira(f"polegar{n}{l}", G(R @ rot(leque * .5, 0, 0) @ rot(0, 0, -q * .4) @ R.T)); return self.gira(f"polegarp{n}{l}", G(R @ rot(0, 0, -q * .6) @ rot(-q * .35, 0, 0) @ R.T))
    def dedos(self, a, polegar=None, leque=0): [self.fecha(k, a, polegar, leque) for k in BRACOS]; return self

    def tamanho(self, o): return np.array(self.escala.get(o, (1, 1, 1)), float) * (self.tamanho(self.b.m.PAI[o]) if self.b.m.PAI[o] else 1)
    def mundo(self, o):
        if o is None: return np.eye(3), np.zeros(3)
        P, pai = self.b.m.PIVO, self.b.m.PAI[o]; A, V = self.mundo(pai); v = self.get(o, [0.0] * 6); return A @ rot(*v[:3]), V + A @ ((self.tamanho(pai) if pai else 1) * (P[o] - (P[pai] if pai else 0) + v[3:]))
    def ponto(self, o, p): R, V = self.mundo(o); return V + R @ (np.array(p, float) - self.b.m.PIVO[o])
    def baixo(self, o): A, V = self.mundo(o); return V[1] + (self.b.CANTOS[o] @ A[1]).min()
    def membro(self, o1, o2, o3, alvo, e, n0):
        """Dobra o1-o2 até o pivô de o3 cair em `alvo`, com a junta para o lado `e`. Devolve o giro do segundo no mundo."""
        P = self.b.m.PIVO; A, q = self.mundo(self.b.m.PAI[o1])[0], self.mundo(o1)[1]; a, b = P[o2] - P[o1], P[o3] - P[o2]; la, lb = np.linalg.norm(a), np.linalg.norm(b); d = alvo - q; D0 = np.linalg.norm(d); u = d / D0; lim = (la + lb) * .998; D = D0 if D0 < lim * .95 else lim * (.95 + .05 * math.tanh((D0 / lim - .95) / .05)); D = max(D, abs(la - lb) + 4.0)
        e = uni(e - u * (e @ u)); x = (la * la - lb * lb + D * D) / (2 * D); h = math.sqrt(max(1e-9, la * la - x * x)); a2 = u * x + e * h; b2 = u * D - a2; n2 = np.cross(e, u); R1 = quadro(a2, n2) @ quadro(a, n0).T; R2 = quadro(b2, n2) @ quadro(b, n0).T
        self.setdefault(o1, [0.0] * 6)[:3] = euler(A.T @ R1); self.setdefault(o2, [0.0] * 6)[:3] = euler(R1.T @ R2); return R2
    def resolve(self):
        P = self.b.m.PIVO
        for (m, l), (dx, dy, dz, g, h) in self.alvo.items():
            f = m == "f"; os_, base = ([o + l for o in (("coxaf", "canelaf", "pef") if f else ("coxat", "pernat", "canelat", "pet"))], "corpo" if f else "anca"); pe = os_[-1]; A, V = self.mundo(base); w = self.preso[m, l]; M = np.eye(3) if w < .02 else parte(A, w)
            alvo = P[pe] + (dx, dy, dz); alvo = alvo * (1 - w) + (V + A @ (alvo - P[base])) * w; junta = M @ (np.array((0, 0, 1.0) if f else (0, 0, -1.0))); n0 = np.array((1.0, 0, 0)) if f else np.array((-1.0, 0, 0))
            for _ in range(4):          # nada entra no chão
                if f: R = self.membro(*os_, alvo, junta, n0)
                else: R3 = M @ rot(h, 0, 0); R2 = self.membro(*os_[:3], alvo + R3 @ (P[os_[2]] - P[pe]), junta, n0); self.setdefault(os_[2], [0.0] * 6)[:3] = euler(R2.T @ R3); R = R3
                self.setdefault(pe, [0.0] * 6)[:3] = euler(R.T @ M @ rot(g, 0, 0)); y = min(self.baixo(pe), self.baixo("dedos" + m + l))
                if y > -.02 or not self.b.chao: break
                alvo = alvo - (0, y, 0)
        T, V = self.mundo("peito"); N = P["peito"]
        for k in BRACOS:
            br, an, ma = "braco" + k, "antebraco" + k, "mao" + k; q = V + T @ (P[br] - N); dx, dy, dz, gc = self.maos[k]; alvo = V + T @ (P[ma] + (dx, dy, dz) - N)
            for p, w, no in self.fixa[k]: alvo = lerp(alvo, V + T @ (p - N) if no else p, w)
            a, b = P[an] - P[br], P[ma] - P[an]; r = a + b; e0 = uni(a - r * (a @ r) / (r @ r)); la, lb = np.linalg.norm(a), np.linalg.norm(b); u = uni(T.T @ (alvo - q)); polo = POLO["b" if k[0] == "b" else "a"] * (sinal(k), 1, 1); perp = lambda v, c: uni(v - c * (v @ c))
            r0 = uni(r); q0 = perp(polo, r0); parado = math.degrees(math.atan2(np.cross(q0, e0) @ r0, q0 @ e0)); cot = T @ eixo(u, parado * max(0.0, u @ r0) ** 2 + macio(gc, 40) * sinal(k)) @ perp(polo, u)
            D0 = np.linalg.norm(alvo - q); Dm = math.sqrt(la * la + lb * lb + 2 * la * lb * math.cos(math.radians(FLEXAO))); D1 = Dm + math.log1p(math.exp(min(60, (D0 - Dm) / 1.8))) * 1.8; alvo = q + T @ u * D1 if D0 - Dm < 9 else alvo
            R1, R2 = dobra(q, alvo, a, b, cot); self.setdefault(br, [0.0] * 6)[:3] = euler(T.T @ R1); self.setdefault(an, [0.0] * 6)[:3] = euler(R1.T @ R2)
            for d, n, w, no in self.rumo[k]:
                if no: d, n = T @ d, T @ n
                A = self.mundo(an)[0]; M = A @ rot(*self.get(ma, [0.0] * 6)[:3]); R = self.b.MAO["b" if k[0] == "b" else ""]; d0, n0 = (v if sinal(k) > 0 else ESP @ v for v in (-R[:, 1], -R[:, 0])); M = parte(quadro(d, n) @ quadro(d0, n0).T @ M.T, w) @ M; self.setdefault(ma, [0.0] * 6)[:3] = euler(punho(A.T @ M, b))
        return self


class Somada(Pose):
    """Uma pose já pronta, para somar a outra."""
    def resolve(self): return self


class Bicho:
    def __init__(self, m):
        from modelo import COTOVELO, COTOVELO_B, PULSO, PULSO_B, eixos
        self.m = m; P = m.PIVO; self.CANTOS = {}; self.chao = True; self.MAO = {"": eixos(COTOVELO - PULSO), "b": eixos(COTOVELO_B - PULSO_B)}
        for c in m.cubos: self.CANTOS.setdefault(c["osso"], []).append(c["c"] - P[c["osso"]] + (np.array([(x, y, z) for x in (-.5, .5) for y in (-.5, .5) for z in (-.5, .5)]) * c["tam"]) @ rot(*c["rot"]).T)
        self.CANTOS = {o: np.concatenate(v) for o, v in self.CANTOS.items()}
        self.AW, self.DW, self.AT, self.DT, self.AR, self.DR = 9.5, .64, 13.0, .5, 18.0, .36; self.passada = dict(walk=2 * self.AW / self.DW, trot=2 * self.AT / self.DT, run=2 * self.AR / self.DR)
        self.LISTA = dict(idle=(self.idle, 8.0, "loop"), walk=(self.walk, 1.0, "loop"), trot=(self.trot, 1.0, "loop"), run=(self.run, 1.0, "loop"), turn=(self.turn, 1.2, "loop"), fall=(self.fall, 1.2, "loop"),
                          hammer=(self.hammer, 1.6, "once"), hook=(self.hook, 1.3, "once"), stomp=(self.stomp, 2.3, "once"), **{f"clear_{n}": (lambda t, k=k: self.clear(t, k), .5, "once") for n, k in TAPAS.items()}, kick=(self.kick, 1.5, "once"), tail=(self.tail, 1.5, "once"),
                          ray=(self.ray, 3.4, "once"), leap=(self.leap, 1.2, "once"), rewind=(self.rewind, 1.0, "once"), blast=(self.blast, 2.4, "once"), telekinesis=(self.telekinesis, 2.4, "once"), pentagon=(self.pentagon, 5.8, "once"), dissect=(self.dissect, 2.3, "once"),
                          palms=(self.palms, 5.0, "once"), weight=(self.weight, 4.6, "once"), control=(self.control, 1.8, "once"), laugh=(self.laugh, 2.6, "once"), vanish=(self.vanish, 1.0, "hold"), emerge=(self.emerge, 1.6, "once"),
                          stun=(self.stun, 3.0, "loop"), chained=(self.chained, 6.6, "once"), signs=(self.signs, 12.4, "once"), arrive=(self.arrive, 4.0, "once"), death=(self.death, 6.0, "hold"), flinch=(self.flinch, .5, "once"))
    def pose(self, n, t):
        self.chao = True; p = self.LISTA[n][0](t).resolve()
        if n not in SOMADAS: return p
        q = Pose(self).resolve(); r = Somada(self)
        for o in {*p, *q}: d = [a - b for a, b in zip(p.get(o, [0.0] * 6), q.get(o, [0.0] * 6))]; r[o] = [(x + 180) % 360 - 180 for x in d[:3]] + d[3:]
        return r
    def mostra(self, n, t):
        if n not in SOMADAS: return self.pose(n, t)
        s = Somada(self); q = Pose(self).resolve(); d = self.pose(n, t); [s.soma(o, *v) for k in (q, d) for o, v in k.items()]; return s

    # ---------------------------------------------------------------- parado e andando
    def vivo(self, t, r=1.0, dur=8):
        """A respiração de um gigante: o tronco enche, os braços sobem com ele, os de baixo um pouco depois, e a cauda ondula devagar."""
        p = Pose(self); f = t / dur; o = onda(3 * f)
        p.corpo(.25 * r * o, 0, .5 * r * onda(f), (-.6 + .45 * o) * r, 0, .5 * r * onda(f)); p.tronco(1.5 * r * onda(3 * f, .06), 0, -.6 * r * onda(f)); p.cabeca(-1.4 * r * onda(3 * f, .1)); p.cauda(1.5 * r * onda(3 * f, .2), 0, f, 16 * r, 0)
        for k, d in zip(BRACOS, (0, .02, .1, .12)): p.mao(k, .5 * r * onda(3 * f, .1 + d), .8 * r * onda(3 * f, .12 + d), .6 * r * onda(3 * f, .2 + d)); p.fecha(k, 3 * r * onda(3 * f, .25 + d) + 2)
        return p
    def idle(self, t):
        """Olha de cima, devagar; os dedos de uma mão se fecham um depois do outro; a pata da frente raspa o chão."""
        p = self.vivo(t); a = L(t, (.8, 0), (1.7, 1), (3.0, 1), (3.8, 0)); b = L(t, (4.4, 0), (5.2, 1), (6.4, 1), (7.3, 0)); p.cabeca(-7 * a - 4 * b, 27 * a - 24 * b, 5 * a - 6 * b); p.tronco(0, 7 * a - 6 * b); c = L(t, (5.2, 0), (5.5, 1), (5.9, 1), (6.3, 0)); u = K(t, (5.3, 0), (5.6, 1), (6.0, -1), (6.3, 0))
        p.pata("f", "_d", 0, 2.6 * c * (u > 0) * u, -4.5 * u * c, -20 * c); g = L(t, (1.4, 0), (2.0, 1), (2.7, 1), (3.4, 0)); p.gesto("_d", 0, .75 * g, (0, (30, 74, -27))); p.aponta("_d", (-.2, .5, -1), (0, 1, .3), .8 * g)
        for i in range(3): h = morro(t, 1.8 + .22 * i, 2.7 + .22 * i); R = self.MAO[""]; p.gira(f"dedo{i + 1}_d", R @ rot(0, 0, -26 * h) @ R.T); p.gira(f"ponta{i + 1}_d", R @ rot(0, 0, -34 * h) @ R.T)
        return p
    def passo(self, p, m, l, f, A, dur, alto, giro, dz=0.0):
        """Uma pata na fase f (0 = toca o chão na frente): no chão vai para trás com o corpo e sai pelos dedos; no ar volta por cima, dobrada."""
        f %= 1
        if f < dur: u = f / dur; z = A * (2 * u - 1); s = max(0, u - .72) / .28; p.pata(m, l, 0, 0, z + dz, giro * .5 * s * s, (-.7 * z + 3 * (1 - u) - 6 * s) if m == "t" else 0); return
        u = (f - dur) / (1 - dur); v = 2 * (1 - dur) / dur * .7; k = (2 * u ** 3 - 3 * u * u + 1) + v * (u ** 3 - 2 * u * u + u) - (3 * u * u - 2 * u ** 3) + v * (u ** 3 - u * u); s = math.sin(math.pi * u); p.pata(m, l, 0, alto * s ** 1.1, A * k + dz, giro * (.5 * (1 - u) ** 2 + 1.0 * s) * (1 - u ** 5), (-.7 * A * k - 6 * (1 - u) + 3 * u + 30 * s) if m == "t" else 0)
    def balanca(self, p, t, amp, larg=1.0, cot=0):
        """Os braços na andadura: cada um contra a pata do seu lado; os de baixo um pouco depois."""
        for k, d in (("_e", 0), ("_d", .5), ("b_e", .58), ("b_d", .08)): s = onda(t, .22 + d); q = .7 if k[0] == "b" else 1; p.mao(k, larg * (1 - .4 * s), amp * .22 * q * abs(s), -amp * q * s, cot); p.fecha(k, 7 + 5 * s)
        return p
    def walk(self, t):
        """Passo: uma pata de cada vez, a de trás e depois a da frente do mesmo lado; a garupa e os ombros se revezam e o tronco responde ao contrário, atrasado."""
        p = Pose(self); a, b = onda(t, .08), onda(2 * t, .1)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, "t", l, t + d, self.AW, self.DW, 5.0, -26, -2); self.passo(p, "f", l, t + d - .24, self.AW, self.DW, 5.4, -34, 4.0)
        p.corpo(.5 * b, 1.5 * a, 1.4 * a, -3.0 + .6 * b, 0, .8 * a); p.dorso(.8 * onda(2 * t, .3), -5 * a, 3 * a); p.tronco(-5 + 1.8 * onda(2 * t, .22), -6 * onda(t, .16), -3.2 * onda(t, .14)); p.cabeca(4 - 1.6 * onda(2 * t, .3), 5 * onda(t, .2), 2 * onda(t, .2)); p.cauda(1.5 * b, 0, t, 26, 5); return self.balanca(p, t, 6.5)
    def trot(self, t):
        """Trote: as patas em diagonal, com um instante no ar; o tronco quica por cima do corpo."""
        p = Pose(self); a, b = onda(t, .02), onda(2 * t, .16)
        for l, d in (("_d", 0), ("_e", .5)): self.passo(p, "t", l, t + d, self.AT, self.DT, 7.4, -34, -3); self.passo(p, "f", l, t + d + .5, self.AT, self.DT, 8.4, -46, 5)
        p.corpo(.8 * b, 1.2 * a, 1.0 * a, -4.0 + 1.6 * b); p.dorso(1.4 * onda(2 * t, .3), -4 * a, 2 * a); p.tronco(-11 + 3.0 * onda(2 * t, .28), -8 * onda(t, .12), -2 * onda(t, .1)); p.cabeca(9 - 2.6 * onda(2 * t, .36), 6 * onda(t, .14)); p.cauda(8 + 3 * onda(2 * t, .4), 0, t, 20, 7); return self.balanca(p, t, 11, 1.5, 6)
    def run(self, t):
        """Galope: o corpo se encolhe com as patas de trás passando por baixo e se estica no ar; o tronco vai deitado para a frente e os quatro braços remam juntos, aos pares."""
        p = Pose(self); A = self.AR
        for l, d in (("_d", 0), ("_e", .11)): self.passo(p, "f", l, t - d, A, self.DR, 10.5, -58, 5); self.passo(p, "t", l, t - .52 + d * .8, A, self.DR, 9.0, -44, -3)
        w, v = onda(t, .27), onda(t, .5); p.corpo(-6.5 * w, 1.0 * onda(t, .1), 0, -5.6 + 2.6 * onda(2 * t, .05), 1.2 * v); p.dorso(3 - 15 * onda(t, .58)); p.tronco(-24 + 8 * onda(t, .36), -5 * onda(t, .1)); p.cabeca(20 + 5 * w - 5 * onda(t, .42), 4 * onda(t, .1)); p.boca(7 + 4 * v); p.cauda(15 + 10 * onda(t, .6), 0, t, 9, 10)
        for k, d in zip(BRACOS, (0, .06, .12, .18)): s = onda(t, .3 + d); q = .7 if k[0] == "b" else 1; p.mao(k, 2.5 - 2 * s, 5 * q - 3 * s, -10 * q * s + 2, 10); p.fecha(k, 12 + 10 * s)
        return p
    def turn(self, t):
        """Vira sem sair do lugar: as patas se levantam uma a uma e pousam de lado."""
        p = self.vivo(t, .5, 1.2); f = t / 1.2
        for m, l, d in (("f", "_d", 0), ("t", "_e", .25), ("f", "_e", .5), ("t", "_d", .75)): u = (f + d) % 1; s = math.sin(math.pi * u / .3) if u < .3 else 0; p.pata(m, l, 0, 4.2 * s, 0, -22 * s, 18 * s if m == "t" else 0)
        p.corpo(0, 0, 1.2 * onda(f), -1.6 + .5 * onda(2 * f)); return p
    def fall(self, t):
        p = self.vivo(t, 1, 1.2); self.chao = False; f = t / 1.2; p.corpo(5 + 2 * onda(f)); p.tronco(-8); p.cabeca(-10)
        for l, d in zip(LADOS, (0, .5)): p.pata("f", l, 0, 5 + onda(f, d), -3 + 3 * onda(f, d), -30, 0, 1); p.pata("t", l, 0, 3 + onda(f, d + .2), 4 - 3 * onda(f, d), -26, 16, 1)
        for k in BRACOS: p.mao(k, 8, 14, -4)
        return p

    # ---------------------------------------------------------------- golpes
    def curva(self, p, b, baixo=1.0):
        """Dobra tudo para bater no chão à frente: as patas da frente cedem, o tronco se deita e a cabeça continua olhando."""
        p.empina(-9 * b * baixo, -10.5 * b * baixo, -1.5 * b); p.tronco(-78 * b); p.cabeca(44 * b); p.patas("f", 2.2 * b, 0, -3.5 * b); p.patas("t", 1.0 * b, 0, 1.5 * b, 0, 5 * b); return p
    def hammer(self, t):
        """Martelada: junta os punhos de cima atrás da cabeça, com o corpo recuado, e os desce pela frente num arco só até o chão (0,7 s). Fica um instante cravado."""
        p = self.vivo(t, .4); T = MARTELO; a = K(t, (0, 0), (.36, 1), (.5, 1.06), (T, 0), (1.6, 0)) if t < T else 0; b = K(t, (.46, 0), (.6, .55), (T, 1), (.8, 1.03), (1.05, .96), (1.6, 0)); i = baque(t, T)
        p.empina(5 * a, -1.0 * a, 2.0 * a); self.curva(p, b); p.tronco(15 * a + 2.5 * i); p.cabeca(-6 * a + 4 * i); p.boca(16 * morro(t, .3, .95)); p.cauda(14 * a - 10 * b + 6 * i); p.corpo(py=-.5 * i)
        w = L(t, (0, 0), (.3, 1), (1.1, 1), (1.55, 0))
        for k in LADOS: p.gesto(k, t, w, (0, (27, 80, -26)), (.22, (24, 104, -26)), (.42, (12, 121, -5)), (.52, (11, 121, -7)), (.61, (9, 110, -34)), (T, (7.5, 90, -40)), (.85, (7.5, 88, -39)), (1.3, (22, 70, -30))); p.fecha(k, 34 * w, 26 * w)
        for k in ("b_e", "b_d"): p.mao(k, 6 * a + 5 * b, 5 * a + 9 * b, 7 * a + 3 * b); p.fecha(k, -8 * a + 16 * b)
        return p
    def hook(self, t):
        """Gancho dos braços de baixo: abre os dois, com as garras para fora, mergulha e os fecha rente ao chão, em tesoura (0,55 s)."""
        p = self.vivo(t, .4); T = GANCHO; a = K(t, (0, 0), (.3, 1), (.4, 1), (T, .1), (.7, 0)); b = K(t, (.3, 0), (.45, .7), (T, 1), (.72, 1.0), (1.3, 0)); i = baque(t, T, .7); p.empina(2 * a); self.curva(p, b); p.tronco(6 * a - 6 * b, 6 * (b - a) * .5); p.cabeca(8 * i); p.boca(12 * morro(t, .25, .8)); p.cauda(9 * a, 10 * i)
        w = L(t, (0, 0), (.24, 1), (.85, 1), (1.25, 0))
        for k in ("b_e", "b_d"): d = 1.6 * sinal(k); p.gesto(k, t, w, (0, (22, 58, -14)), (.3, (31, 66, -10)), (.4, (32, 68, -16)), (.49, (22, 70 + d, -32)), (T, (6, 70 + d, -36)), (.68, (-4, 69 + d, -33)), (1.0, (14, 60, -22))); p.aponta(k, (-.35, -.25, -1), (-1, .1, .3), w * .85); p.fecha(k, -10 * a + 26 * b, leque=8 * a)
        for k in LADOS: p.mao(k, 8 * b, 22 * b, 8 * b); p.fecha(k, 10 * b)
        return p
    def clear(self, t, k):
        """Tapa que abre caminho sem parar de andar: o braço sai do passo, sobe aberto ao lado do ombro e rasga a parede na diagonal, com o tronco por trás dele. O jogo
        só usa o tronco e esse braço, por cima do galope; o impacto é aos 0,2 s. 0,5 s."""
        p = Pose(self); s = sinal(k); q = k[0] == "b"; a = K(t, (0, 0), (.1, 1), (.2, 0)) if t < .2 else 0; m = K(t, (.08, 0), (.22, 1), (.32, .85), (.5, 0)) if t > .08 else 0
        p.tronco(4 * a - 8 * m, s * (-12 * a + 14 * m), s * 4 * m); p.cabeca(8 * m, s * (9 * a - 11 * m)); p.boca(9 * m); w = L(t, (0, 0), (.06, 1), (.36, 1), (.5, 0))
        P = ((24, 66, -14), (31, 77, -7), (15, 73, -36), (-4, 60, -31), (4, 55, -25)) if q else ((30, 88, -18), (37, 109, -8), (18, 93, -41), (-6, 75, -36), (3, 67, -30))
        p.gesto(k, t, w, *zip((0, .1, .2, .28, .4), P)); p.aponta(k, (-.2, .25, -1), (-.7, -.7, .1), .8 * w); p.fecha(k, -8 * a + 14 * m, leque=12 * a + 6 * m); return p
    def stomp(self, t):
        """Empina com um urro, as patas da frente recolhidas e os quatro braços abertos, e cai com todo o peso nas duas (1,2 s)."""
        p = self.vivo(t, .4); T = PISAO; c = K(t, (0, 0), (.22, 1), (.42, 0), (2.3, 0)); a = K(t, (.18, 0), (.62, .95), (.92, 1.0), (1.08, .62), (T, 0), (2.3, 0)) if t < T else 0; b = K(t, (T - .08, 0), (T, .8), (1.34, 1), (1.7, .6), (2.3, 0)); i = baque(t, T, 1.4)
        p.empina(41 * a - 6 * b - 4 * c, -1.0 * a - 5.5 * b - 3.0 * c, 4.5 * a); p.dorso(-5 * a + 4 * b); p.tronco(-20 * a - 18 * b - 8 * c + 2.5 * i); p.cabeca(-12 * a + 12 * b + 3 * i); p.boca(26 * morro(t, .3, 1.3)); p.cauda(-4 * a + 12 * b + 6 * i, 0, None, enrola=13 * a); p.corpo(py=-.8 * i)
        for l in LADOS: s = sinal(l); p.pata("f", l, 0, (13 + 2.5 * s) * a, (3 + 4 * s) * a + 1.5 * b, (-58 + 8 * s) * a, 0, min(1, a * 3)); p.pata("t", l, 1.5 * a, 0, (3.0 + 1.0 * s) * a, 0, 10 * a)
        for k in BRACOS: q = k[0] == "b"; p.mao(k, (9 if q else 12) * a + 3 * b, (13 if q else 24) * a + 4 * b, (3 if q else 6) * a - 4 * b); p.fecha(k, -9 * a + 12 * b, leque=9 * a)
        return p
    def kick(self, t):
        """Coice: joga o peso nas patas da frente, a garupa sobe encolhida e as duas de trás se esticam de uma vez (0,65 s)."""
        p = self.vivo(t, .4); T = COICE; a = K(t, (0, 0), (.2, .35), (.48, 1), (.85, .8), (1.15, 0), (1.5, 0)); e = K(t, (.46, 0), (T, 1), (.78, .95), (1.0, .2), (1.15, 0), (1.5, 0)) if t > .46 else 0; f = L(t, (.12, 0), (.42, 1), (.9, 1), (1.16, 0)); i = baque(t, 1.16, .7)
        p.empina(-21 * a, -3.4 * a, -1.5 * a, "frente"); p.dorso(10 * a - 20 * e); p.tronco(15 * a - 6 * e); p.cabeca(9 * a, 46 * f, -6 * f); p.boca(14 * morro(t, .5, 1.0)); p.cauda(30 * a, 0, None, enrola=5 * a); p.corpo(py=-.5 * i); p.patas("f", 2.4 * a, 0, -4.0 * a)
        for l in LADOS: s = sinal(l); p.pata("t", l, 0, (9.5 + s) * f * (1 - e) + (12.0 + 1.0 * s) * e, (-5 * (1 - e) + (19 + 1.0 * s) * e) * f, (-48 * (1 - e) - 78 * e) * f, (26 * (1 - e) - 62 * e) * f, f)
        for k in BRACOS: q = k[0] == "b"; p.mao(k, 6 * a, (5 if q else 9) * a, -4 * a); p.fecha(k, 12 * a)
        return p
    def tail(self, t):
        """Chicotada: enrola a cauda para um lado, com a garupa junto, e a solta rente ao chão de um lado ao outro (passa por trás em 0,6 s)."""
        p = self.vivo(t, .4); T = RABO; y = K(t, (0, 0), (.34, -1), (.44, -1.02), (T, .15), (.74, 1.0), (.95, .9), (1.5, 0)); w = L(t, (0, 0), (.3, 1), (1.0, 1), (1.45, 0)); p.corpo(0, -5 * y, -2.5 * y, -1.8 * w, 0, 1.4 * y); p.dorso(5 * w, 17 * y, 3 * y); p.tronco(-4 * w, -26 * y * .6 + 14 * w, 4 * y); p.cabeca(0, 30 * w); p.boca(9 * morro(t, .4, .9))
        for i in range(5): d = K(t - .035 * i, (0, 0), (.34, -1), (.44, -1.02), (T, .1), (.76, 1.05), (.98, .85), (1.5, 0)); p.soma(f"rabo{i + 1}", (6 if i == 0 else 1.5) * w, (17, 21, 23, 22, 20)[i] * d)
        for l in LADOS: p.pata("t", l, 1.6 * w, 0, -1.4 * sinal(l) * y)
        for k in BRACOS: s = sinal(k); p.mao(k, 4 * w - 3 * y * s, 6 * w, 5 * y * s); p.fecha(k, 6 * w)
        return p
    def flinch(self, t):
        p = Pose(self); a = K(t, (0, 0), (.08, 1), (.22, .7), (.5, 0)); b = K(t, (0, 0), (.12, 1), (.28, .5), (.5, 0)); p.corpo(1.2 * a, 0, 1.4 * a, -1.2 * a); p.tronco(7 * a, -7 * a, 4 * a); p.cabeca(8 * b, -12 * b, 9 * b); p.boca(13 * a)
        for k in BRACOS: p.mao(k, 3 * b, 3 * b, 2 * b)
        return p

    # ---------------------------------------------------------------- habilidades
    def ray(self, t):
        """Raio da Morte: recolhe a cabeça e os braços, puxando a luz para os seis olhos; aos 1,0 s estica o pescoço para a presa e aguenta o tranco dos feixes até os 3,0 s."""
        p = self.vivo(t, .4); a = K(t, (0, 0), (.55, 1), (.9, 1.05), (1.05, 0), (3.4, 0)) if t < 1.05 else 0; b = K(t, (.92, 0), (1.05, 1.1), (1.25, 1), (2.9, 1), (3.4, 0)); v = math.sin(t * 57) * L(t, (.4, 0), (.95, .8), (1.0, 1), (2.9, 1), (3.05, 0)); p.corpo(1.5 * a - 2.5 * b, 0, 0, -1.5 * a - 3.0 * b, 1.5 * a - 1.0 * b); p.tronco(9 * a - 20 * b + .3 * v); p.cabeca(12 * a + 8 * b + .5 * v, .5 * v); p.boca(6 * a + 15 * b + 1.2 * v); p.cauda(9 * b, 0, t / 3.4, 12, 0); p.patas("f", 1.8 * b, 0, -2.0 * b)
        for k in BRACOS: q = k[0] == "b"; p.mao(k, -4 * a + (8 if q else 12) * b, (6 if q else 10) * a + (4 if q else 8) * b, -8 * a + (8 if q else 11) * b); p.fecha(k, 18 * a - 8 * b + v, leque=8 * b)
        return p
    def leap(self, t):
        """Salto Temporal: se encolhe com os quatro braços em volta do corpo e some (0,4 s); do outro lado, se abre de uma vez."""
        p = Pose(self); a = K(t, (0, 0), (.28, 1), (.45, 1.05), (.7, .9), (.84, -.35), (1.2, 0)); p.corpo(-3 * a, 0, 0, -6.0 * max(0, a)); p.tronco(-30 * a, 14 * a); p.cabeca(-10 * a, -10 * a); p.boca(-8 * min(0, a) * 4); p.cauda(6 * a, 34 * a, enrola=4 * a)
        for k in LADOS: p.prende(k, (-3, 84, -29), .9 * max(0, a)); p.mao(k, -16 * min(0, a), -26 * min(0, a), 0); p.fecha(k, 14 * a)
        for k in ("b_e", "b_d"): p.prende(k, (0, 72, -27), .9 * max(0, a)); p.mao(k, -12 * min(0, a), -10 * min(0, a), 0); p.fecha(k, 14 * a)
        p.patas("f", -1 * max(0, a)); return p
    def rewind(self, t): """Volta no tempo: a mesma dobra, ao contrário."""; return self.leap(1.2 * (1 - t / 1.0) * .85 + .02)
    def blast(self, t):
        """Explosão Demoníaca: se curva sobre si mesmo enquanto as tatuagens acendem (1,5 s) e se abre inteiro, urrando."""
        p = Pose(self); T = 1.5; a = K(t, (0, 0), (.5, .75), (1.3, 1), (1.42, 1.05), (T + .03, 0), (2.4, 0)) if t < T + .03 else 0; b = K(t, (T - .06, 0), (T + .05, 1.08), (1.75, 1), (2.4, 0)); v = math.sin(t * 60) * L(t, (.3, 0), (1.4, 1), (1.5, 1), (1.9, 0)); i = baque(t, T, 1.2)
        p.corpo(-2 * a + 1 * b, 0, .3 * v, -7.5 * a - .6 * i); p.tronco(-42 * a + 19 * b + .5 * v); p.cabeca(-14 * a + 20 * b); p.boca(30 * b); p.cauda(-8 * a + 20 * b, 0, None, enrola=7 * a); p.patas("f", 1.5 * b); p.patas("t", 1.0 * b)
        for k in LADOS: p.prende(k, (3, 80, -31), .92 * a); p.mao(k, 19 * b, 32 * b, 9 * b); p.fecha(k, 30 * a - 10 * b, leque=10 * b)
        for k in ("b_e", "b_d"): p.prende(k, (4, 68, -28), .92 * a); p.mao(k, 14 * b, 14 * b, 6 * b); p.fecha(k, 30 * a - 10 * b, leque=10 * b)
        return p
    def telekinesis(self, t):
        """Ergue a mão direita de cima com a palma para cima, os dedos em garra, e a presa sobe (0,5 s); aos 1,8 s fecha o punho e a arremessa para longe. A outra mão, na têmpora, guia."""
        p = self.vivo(t, .4); T = 1.8; w = L(t, (0, 0), (.42, 1), (2.0, 1), (2.4, 0)); a = L(t, (.3, 0), (1.1, 1), (1.62, 1), (1.7, 0)); b = K(t, (1.56, 0), (T, 1), (1.95, 1), (2.4, 0)); v = math.sin(t * 44) * a; p.corpo(2 * a - 3 * b, 0, 0, -1.2 * w - 1.6 * b); p.tronco(4 * a - 18 * b, 10 * w - 24 * b); p.cabeca(-4 * w + 8 * b, -8 * w + 16 * b, 5 * w); p.boca(7 * a + 12 * b); p.cauda(6 * a, -12 * b)
        p.gesto("_d", t, w, (0, (33, 62, -14)), (.35, (30, 72, -32)), (1.1, (28, 99, -36)), (1.55, (27, 104, -30)), (1.68, (27, 106, -22)), (T, (13, 90, -41)), (2.05, (10, 84, -40)), (2.4, (30, 66, -18))); p.aponta("_d", (-.1, .5, -1), (-.75, .75, .3), .9 * w * L(t, (1.35, 1), (1.8, 0))); p.fecha("_d", 14 * w + 5 * v + 24 * b, leque=8 * a); p.prende("_e", (15, 109, -20), .9 * w); p.aponta("_e", (-.6, .8, -.1), (-1, -.3, -.1), .8 * w); p.fecha("_e", 8 * w)
        for k in ("b_e", "b_d"): p.mao(k, 9 * a, 9 * a, -5 * a); p.aponta(k, (.5, 0, -1), (0, 1, 0), .8 * a); p.fecha(k, 10 * a + 3 * v)
        return p
    def pentagon(self, t):
        """O pentágono: as mãos de cima riscam a estrela no ar, as de baixo seguram o portal; ele entoa, balançando, até o demônio sair (5,0 s), e então ergue os braços."""
        p = Pose(self); T = 5.0; w = L(t, (0, 0), (.6, 1), (5.1, 1), (5.8, 0)); b = K(t, (4.7, 0), (T + .08, 1.05), (5.3, 1), (5.8, 0)); f = (t - .5) / 1.1; o = onda(f); v = math.sin(t * 40) * L(t, (3, 0), (4.8, 1), (5, 0)); p.corpo(0, 0, 1.2 * o * w, -2.2 * w + .8 * onda(2 * f) * w + 1.4 * b); p.tronco(-15 * w + 26 * b + .4 * v, 5 * o * w, 2.5 * o * w); p.cabeca(-10 * w + 26 * b, 4 * o * w); p.boca((7 + 5 * onda(2 * f, .1)) * w + 14 * b); p.cauda(5 * w, 0, t / 5.8 * 3, 20 * w, 0)
        for j, k in enumerate(LADOS):          # as cinco pontas, uma por vez
            s = sinal(k); g = 2 * math.pi * (.5 * f + .25 * s); p.prende(k, (17 + 8 * math.cos(g), 90 + 9 * math.sin(2 * g) * .7 - 4 + 8 * math.sin(g), -34 - 2 * math.cos(g)), w * (1 - b)); p.mao(k, 15 * b, 40 * b, 4 * b); p.aponta(k, (-.1, .75, -1), (-.2, -.7, -1), .75 * w * (1 - b)); p.fecha(k, 5 * w + 4 * onda(f, .2 * j) - 8 * b, leque=8 * w)
        for k in ("b_e", "b_d"): p.prende(k, (15 + 1.5 * onda(2 * f), 63 + 2 * onda(f, .3), -31), w * (1 - b)); p.mao(k, 12 * b, 18 * b, -2 * b); p.aponta(k, (.1, -.3, -1), (-.9, .4, 0), .8 * w * (1 - b)); p.fecha(k, 8 * w + 2 * v, leque=7 * w)
        return p
    def dissect(self, t):
        """Destrinchar: um braço por vez, cada um arma atrás e corta na diagonal com a mão aberta em lâmina; o tronco gira de um corte para o outro sem parar."""
        p = self.vivo(t, .3); w = L(t, (0, 0), (.4, 1), (1.75, 1), (2.3, 0)); y = K(t, (0, 0), (.5, -1), (.72, .8), (.85, 1), (1.02, -.8), (1.15, -1), (1.32, .8), (1.42, 1.0), (1.62, -.85), (1.75, -.8), (2.3, 0)); p.corpo(-2 * w, 3 * y, 0, -3.2 * w); p.tronco(-24 * w, 21 * y, 5 * y); p.cabeca(14 * w, -13 * y); p.boca(8 * w); p.cauda(4 * w, -16 * y); p.patas("f", 1.6 * w, 0, -1.5 * w)
        for k, c in CORTES:
            q = k[0] == "b"; g = L(t, (c - .55, 0), (c - .25, 1), (c + .22, 1), (c + .6, 0)); P = ((26, 72, 4), (28, 74, -2), (14, 73, -34), (-4, 60, -30), (2, 55, -24)) if q else ((37, 104, 6), (35, 108, -2), (18, 92, -40), (-6, 74, -36), (0, 66, -30)); p.gesto(k, t, g, (c - .3, P[0]), (c - .14, P[1]), (c, P[2]), (c + .11, P[3]), (c + .25, P[4])); p.aponta(k, (-.2, .25, -1), (-.7, -.7, .1), .8 * g); p.fecha(k, -7 * g + 5 * w)
        return p
    def palms(self, t):
        """Quatro Mãos: finca as patas e abre os braços em X, as palmas para fora (1,2 s); os raios saem até os 4,2 s, e ele treme com o tranco. Quem gira é o corpo inteiro."""
        p = Pose(self); w = K(t, (0, 0), (.5, .5), (1.1, 1.04), (1.3, 1), (4.2, 1), (5.0, 0)); c = morro(t, .1, 1.0); v = math.sin(t * 55) * L(t, (1.1, 0), (1.2, 1), (4.1, 1), (4.3, 0)); p.corpo(0, 0, .2 * v, -4.6 * w); p.tronco(-7 * w - 10 * c + .35 * v); p.cabeca(-9 * w - 8 * c + .4 * v); p.boca(10 * w + v); p.cauda(6 * w, 0, t / 5 * 2, 16, 4); p.patas("f", 2.6 * w, 0, -2.6 * w); p.patas("t", 2.0 * w, 0, 1.6 * w)
        for k in LADOS: p.prende(k, (8, 86, -30), .8 * c); p.prende(k, (38, 103, 5 + .2 * v), w); p.prende(k, (38, 84, -24), .9 * morro(t, 4.15, 4.95)); p.aponta(k, (.25, .9, .5), (.75, -.5, .75), .95 * w); p.fecha(k, -8 * w, leque=11 * w)
        for k in ("b_e", "b_d"): p.prende(k, (6, 70, -28), .8 * c); p.prende(k, (27, 69 + .2 * v, -30), w); p.aponta(k, (.1, .9, -.5), (.6, -.6, -.9), .95 * w); p.fecha(k, -8 * w, leque=11 * w)
        return p
    def weight(self, t):
        """Peso da Mente: ergue a mão esquerda de cima aberta sobre a presa e a baixa devagar, como quem empurra uma pedra (1,2 s); segura, tremendo, até os 4,2 s."""
        p = self.vivo(t, .3); w = L(t, (0, 0), (.55, 1), (4.1, 1), (4.6, 0)); b = L(t, (.9, 0), (1.25, 1), (4.1, 1), (4.45, 0)); v = math.sin(t * 46) * b; p.corpo(-2 * b, 0, 0, -1 * w - 3.0 * b); p.tronco(9 * w - 32 * b + .3 * v, -9 * w); p.cabeca(-3 * w + 9 * b, 8 * w, -5 * w); p.boca(5 * w + 6 * b); p.cauda(8 * b, 0, t / 4.6, 14, 0); p.patas("f", 1.6 * b, 0, -1.8 * b)
        p.gesto("_e", t, w, (0, (33, 66, -18)), (.6, (25, 116, -24)), (.9, (24, 118, -25)), (1.25, (18, 84, -42)), (4.6, (18, 82 + .3 * v, -42))); p.aponta("_e", (0, .15, -1), (0, -1, -.1), .9 * w); p.fecha("_e", -6 * w + 5 * b + 2 * v, leque=11 * w); p.prende("_d", (20, 66, -30), .8 * w); p.aponta("_d", (-.5, .2, -1), (-.2, 1, 0), .7 * w); p.fecha("_d", 26 * b + 2 * v)
        for k in ("b_e", "b_d"): p.prende(k, (17, 60, -28), .7 * b); p.aponta(k, (-.1, 0, -1), (0, -1, 0), .8 * b); p.fecha(k, 4 * b, leque=6 * b)
        return p
    def control(self, t):
        """Controle Mental: leva as pontas dos dedos ao chifre e puxa dele um fio, que lança na presa com um estalo do punho (0,8 s)."""
        p = self.vivo(t, .4); w = L(t, (0, 0), (.4, 1), (1.3, 1), (1.8, 0)); b = K(t, (.6, 0), (.8, 1), (1.1, 1), (1.8, 0)); p.tronco(5 * w - 20 * b, -10 * w + 24 * b); p.corpo(0, 0, 0, -1.8 * b); p.cabeca(-15 * w + 4 * b, 9 * w - 5 * b, -9 * w + 6 * b); p.boca(5 * b); p.cauda(4 * w, -10 * b)
        p.gesto("_d", t, w, (0, (33, 64, -14)), (.36, (25, 111, -14)), (.58, (27, 112, -13)), (.8, (12, 92, -41)), (1.2, (11, 90, -41)), (1.8, (30, 66, -18))); p.aponta("_d", (-.3, .5, -1), (-.5, -.8, -.3), .7 * w); p.fecha("_d", 22 * w - 24 * b, 30 * w - 20 * b); p.mao("_e", 6 * w, 10 * w, 4 * w); p.fecha("_e", 12 * w)
        for k in ("b_e", "b_d"): p.mao(k, 3 * b, 4 * b, -4 * b)
        return p
    def laugh(self, t):
        """Riso do Terror: joga a cabeça para trás e gargalha, com o peito aos solavancos e uma das mãos na barriga; no fim baixa os olhos para quem sobrou."""
        p = Pose(self); w = L(t, (0, 0), (.4, 1), (2.1, 1), (2.6, 0)); r = abs(math.sin((t - .3) * 2 * math.pi * 2.1)) * L(t, (.3, 0), (.45, 1), (2.0, 1), (2.2, 0)); p.corpo(1.5 * w, 0, .8 * onda(t / 1.3) * w, -1.4 * w + .9 * r); p.tronco(13 * w - 7 * r, 0, 2.5 * onda(t / 1.3) * w); p.cabeca(21 * w - 8 * r, 6 * onda(t / 1.3) * w, 5 * onda(t / 1.3, .2) * w); p.boca((14 + 20 * r) * w); p.cauda(8 * w + 5 * r, 0, t / 1.3, 22, 0)
        for k in LADOS: p.mao(k, 15 * w, (13 + 3 * r) * w, 6 * w); p.aponta(k, (.6, .1, -.6), (0, 1, -.2), .75 * w); p.fecha(k, 7 * w + 6 * r)
        p.prende("b_d", (4, 64 + 1.2 * r, -25), .9 * w); p.aponta("b_d", (-1, .1, -.1), (0, .1, 1), .8 * w); p.mao("b_e", 9 * w, 5 * w, 3 * w); p.aponta("b_e", (.7, 0, -.7), (0, 1, 0), .7 * w); p.fecha("b_e", 6 * w); return p
    def vanish(self, t):
        """Avatar Humano: curva-se numa reverência, com um braço no peito, e se desfaz em fumaça."""
        p = Pose(self); a = K(t, (0, 0), (.6, 1), (1.0, 1.1)); p.empina(-6 * a, -7 * a); p.tronco(-46 * a, 8 * a); p.cabeca(-6 * a, -6 * a, 6 * a); p.cauda(-6 * a, 26 * a); p.patas("f", 1 * a, 0, -2 * a); p.prende("_d", (2, 82, -29), .95 * min(1, a)); p.aponta("_d", (-1, 0, -.2), (0, 0, 1), .8 * min(1, a)); p.mao("_e", 17 * a, 20 * a, 12 * a); p.aponta("_e", (1, .2, .2), (0, 1, 0), .7 * min(1, a))
        p.prende("b_d", (3, 70, -26), .9 * min(1, a)); p.mao("b_e", 11 * a, 8 * a, 6 * a); return p
    def emerge(self, t):
        """Sai do disfarce: do chão, todo encolhido, estoura para cima, rasgando a casca com os quatro braços."""
        p = Pose(self); a = K(t, (0, 1.05), (.25, 1), (.5, 0), (1.6, 0)) if t < .5 else 0; b = K(t, (.3, 0), (.52, 1.1), (.85, .95), (1.6, 0)); p.empina(-8 * a + 12 * b, -13 * a, 2 * b); p.tronco(-62 * a + 14 * b); p.cabeca(-16 * a + 16 * b); p.boca(28 * b); p.cauda(14 * b, 20 * a); p.patas("f", 1.5 * b, 0, -3 * a)
        if b > .35: pass
        for k in LADOS: p.prende(k, (1, 88, -30), min(1, a)); p.mao(k, 21 * b, 29 * b, 10 * b); p.fecha(k, 28 * min(1, a) - 9 * b, leque=9 * b)
        for k in ("b_e", "b_d"): p.prende(k, (1, 72, -27), min(1, a)); p.mao(k, 15 * b, 12 * b, 7 * b); p.fecha(k, 28 * min(1, a) - 9 * b, leque=9 * b)
        return p

    # ---------------------------------------------------------------- vencido, preso e solto
    def stun(self, t):
        """Atordoado e cego: as patas da frente de joelhos frouxos, as mãos de cima cobrindo os olhos, as de baixo tateando; a cabeça roda."""
        p = Pose(self); f = t / 3; a, c = onda(f), math.cos(2 * math.pi * f); p.empina(-5, -7.5 + .8 * onda(2 * f)); p.corpo(0, 1.5 * a, 2.4 * a, 0, 0, 1.6 * a); p.tronco(-28 + 3 * onda(2 * f), 6 * c, 7 * a); p.cabeca(-12 + 5 * c, 8 * a, 9 * onda(f, .1)); p.boca(9 + 5 * onda(2 * f, .2)); p.cauda(-9, 0, f, 22, 0); p.patas("f", 1.4, 0, -2.2)
        for k in LADOS: p.prende(k, (11.5 + .6 * a, 103 + sinal(k) * 1.4, -27.5), .95); p.aponta(k, (-.9, .55, -.1), (0, 0, 1), .85); p.fecha(k, 10 + 4 * onda(2 * f, .1 * sinal(k)))
        for k, d in (("b_e", 0), ("b_d", .5)): p.prende(k, (19 + 4 * onda(f, d), 63 + 4 * onda(2 * f, d), -33 + 3 * onda(f, d + .25)), .9); p.aponta(k, (.1, -.1, -1), (0, -1, 0), .7); p.fecha(k, 4 + 9 * onda(2 * f, d), leque=7)
        return p
    def chained(self, t):
        """O selo dos anciãos: as correntes o puxam para o chão (0,5 s), ele cai de joelhos, puxa um lado e depois o outro, junta as forças (4,6 s) e as arrebenta aos 5,2 s."""
        p = Pose(self); T = 5.2; a = K(t, (0, 0), (.45, 1.08), (.7, 1), (4.7, 1), (5.0, 1.12), (T, .4), (5.35, 0), (6.6, 0)); b = K(t, (5.05, 0), (5.35, 1.08), (5.8, .95), (6.6, 0)); y = K(t, (.8, 0), (1.3, 1), (1.7, .9), (2.3, -1), (2.8, -.9), (3.4, .7), (3.9, 0), (6.6, 0)); v = math.sin(t * 38) * L(t, (.6, 0), (1.0, .6), (4, .5), (4.6, 1.6), (5.2, 1.6), (5.3, 0)); i = baque(t, .45)
        p.empina(-10.5 * a + 9 * b, -13 * a - .5 * i, 1.5 * b); p.corpo(0, 0, 2.0 * y + .25 * v, 0, 0, 1.6 * y); p.tronco(-37 * a + 17 * b + .5 * v, 13 * y, 6 * y); p.cabeca(24 * a - 6 * a * abs(y) + 14 * b + .6 * v, -10 * y, -6 * y); p.boca(9 * a + 9 * morro(t, 4.4, 5.3) + 28 * b + v); p.cauda(-12 * a + 18 * b, 0, t / 6.6 * 4, 14 * a, 0); p.patas("f", 3.0 * a, 0, -5.0 * a); p.patas("t", 2.0 * a, 0, 1.5 * a, 0, 8 * a)
        for k in BRACOS: q = k[0] == "b"; s = sinal(k); g = y * s; p.prende(k, ((30, 60, -8) if q else (41, 72, 2)) + np.array((2.0 * g, 4.5 * g, 4 * g)) + .25 * v, min(1, max(0, a)) * (1 - min(1, max(0, b)))); p.mao(k, (13 if q else 21) * b, (12 if q else 31) * b, 8 * b); p.fecha(k, 26 * a + 2 * v - 9 * b, leque=9 * b)
        return p
    def signs(self, t):
        """Os Cinco Sinais: empina, bate as patas e fica entoando no centro do pentagrama; a cada 2 s um gesto solta o poder de uma ponta: o redemoinho, o olhar, as estacas, o hálito e o punho de gelo."""
        J = lambda i: L(t, (SINAIS[i] - .9, 0), (SINAIS[i] - .5, 1), (SINAIS[i] + .95, 1), (SINAIS[i] + 1.45, 0)); N = lambda i: L(t, (SINAIS[i] - .5, 0), (SINAIS[i] - .1, 1), (SINAIS[i] + .3, 1), (SINAIS[i] + .7, 0))
        p = Pose(self); w = L(t, (0, 0), (1.0, 1), (11.5, 1), (12.4, 0)); f = t / 2; o = onda(f); p.corpo(0, 0, 1.0 * o * w, -2.6 * w + .8 * onda(2 * f) * w); p.tronco(-6 * w, 3 * o * w, 2 * o * w); p.cabeca(5 * w); p.cauda(8 * w, 0, f, 20 * w, 5 * w); p.patas("f", 1.8 * w, 0, -1.5 * w); fim = K(t, (11.2, 0), (11.6, 1), (11.9, .9), (12.4, 0)) if t > 11.2 else 0
        for k in LADOS: p.prende(k, (37, 84 + 2 * onda(f, .1 * sinal(k)), -19), .9 * w * (1 - fim)); p.aponta(k, (.3, .5, -.8), (0, 1, .4), .8 * w * (1 - (J(1) if k == "_e" else J(0) + J(4)))); p.fecha(k, 9 * w)
        for k in ("b_e", "b_d"): p.prende(k, (23, 68 + 1.5 * onda(f, .3), -26), .9 * w * (1 - fim)); p.aponta(k, (.2, .1, -1), (0, 1, 0), .8 * w * (1 - J(2) - (J(3) if k == "b_e" else 0))); p.fecha(k, 9 * w)
        g = [L(t, (c - .75, 0), (c - .3, 1), (c + .35, 1), (c + .95, 0)) for c in SINAIS]; h = [K(t, (c - .32, 0), (c, 1), (c + .3, 1), (c + .9, 0)) for c in SINAIS]; r = 2 * math.pi * 1.6 * (t - SINAIS[0])
        p.prende("_d", (22 + 6 * math.cos(r), 118 + 2 * math.sin(2 * r), -10 + 6 * math.sin(r)), g[0]); p.aponta("_d", (-.1, 1, -.2), (-.5, 0, -1), .75 * N(0)); p.tronco(4 * g[0], 8 * math.sin(r) * g[0])          # tornado: o braço roda no alto
        p.gesto("_e", t, g[1], (SINAIS[1] - .4, (18, 108, -20)), (SINAIS[1], (11, 92, -42)), (SINAIS[1] + .5, (11, 92, -42))); p.aponta("_e", (0, 0, -1), (-.4, -1, 0), N(1)); p.tronco(-14 * h[1], -10 * h[1]); p.cabeca(9 * h[1], 6 * h[1])          # laser: aponta
        for k in ("b_e", "b_d"): p.gesto(k, t, g[2], (SINAIS[2] - .4, (16, 56, -26)), (SINAIS[2], (22, 88, -30)), (SINAIS[2] + .5, (23, 90, -28))); p.aponta(k, (-.1, .7, -.7), (-.9, .4, .3), .8 * N(2)); p.fecha(k, 22 * g[2])          # estacas: arranca do chão
        p.tronco(-22 * g[2] * (1 - h[2]) + 12 * h[2]); p.cabeca(6 * g[2])
        p.gesto("b_e", t, g[3], (SINAIS[3] - .4, (2, 92, -29)), (SINAIS[3], (4, 90, -33)), (SINAIS[3] + .5, (12, 84, -36))); p.aponta("b_e", (-.2, .5, -1), (-.5, .85, .2), .8 * N(3)); p.tronco(9 * g[3] * (1 - h[3]) - 20 * h[3]); p.cabeca(-10 * h[3]); p.boca(16 * h[3])          # veneno: sopra da palma
        p.gesto("_d", t, g[4], (SINAIS[4] - .4, (26, 112, -16)), (SINAIS[4], (17, 88, -38)), (SINAIS[4] + .5, (17, 87, -38))); p.aponta("_d", (0, 0, -1), (0, -1, 0), N(4)); p.fecha("_d", 38 * h[4] - 8 * g[4] * (1 - h[4])); p.tronco(6 * g[4] - 24 * h[4]); p.cabeca(10 * h[4])          # gelo: fecha o punho
        e = K(t, (.1, 0), (.55, 1), (.75, .9), (1.0, 0), (12.4, 0)) if t < 1.0 else 0; p.empina(26 * e, 0, 3 * e); [p.pata("f", l, 0, (9 + 2 * sinal(l)) * e, 3 * e, -46 * e, 0, min(1, 3 * e)) for l in LADOS]; p.boca(20 * morro(t, .2, 1.1) + 22 * fim); p.tronco(13 * fim); p.cabeca(12 * fim); p.corpo(py=-.8 * baque(t, 1.0))
        for k in BRACOS: p.mao(k, 14 * fim, 18 * fim, 5 * fim)
        return p
    def arrive(self, t):
        """A chegada: agachado, com os braços em volta do corpo, se ergue rasgando o disfarce (0,6 s), estica cada par de braços, alonga o pescoço de um lado ao outro e ri para quem o chamou."""
        p = Pose(self); a = K(t, (0, 1.0), (.35, 1.05), (.75, 0), (4, 0)) if t < .75 else 0; b = K(t, (.4, 0), (.8, 1.05), (1.4, .9), (2.0, 0), (4, 0)); c = L(t, (1.6, 0), (2.0, 1), (2.4, -1), (2.75, 0)); w = L(t, (2.6, 0), (2.9, 1), (3.6, 1), (4.0, 0)); r = abs(math.sin((t - 2.8) * 2 * math.pi * 2.2)) * w
        p.empina(-10 * a + 17 * b, -14 * a, 3 * b); p.tronco(-66 * a + 12 * b + 8 * w - 5 * r, 0, 4 * c); p.cabeca(-14 * a + 18 * b + 10 * w - 6 * r, 0, 22 * c); p.boca(28 * b + (8 + 17 * r) * w); p.cauda(16 * b, 26 * a, t / 4 * 3, 18, 0); [p.pata("f", l, 1.0 * b, (5 + 3 * sinal(l)) * max(0, b) * (t < 1.9), -2.5 * a, -30 * max(0, b), 0, .9 * min(1, max(0, b))) for l in LADOS]
        for k in LADOS: p.prende(k, (0, 88, -30), min(1, a)); p.mao(k, 21 * b + 12 * w, 34 * b + 10 * w, 8 * b + 5 * w); p.aponta(k, (.5, .2, -.7), (0, 1, 0), .7 * w); p.fecha(k, 30 * min(1, a) - 10 * b + 7 * w, leque=9 * b)
        for k in ("b_e", "b_d"): d = K(t, (.6, 0), (1.1, 1.05), (1.7, .9), (2.3, 0), (4, 0)); p.prende(k, (0, 72, -27), min(1, a)); p.mao(k, 16 * d + 6 * w, 12 * d + 3 * w, 6 * d); p.fecha(k, 30 * min(1, a) - 10 * d + 7 * w, leque=9 * d)
        return p
    def death(self, t):
        """As correntes voltam: ele luta, as patas da frente cedem, cai, estende um braço para quem o venceu e é arrastado; a cabeça vai por último."""
        p = Pose(self); a = K(t, (0, 0), (.5, .7), (1.0, .55), (1.7, 1), (6, 1)); c = L(t, (1.9, 0), (2.7, 1)); y = K(t, (.5, 0), (.9, 1), (1.4, -1), (1.9, 0), (6, 0)); i = baque(t, 2.6, 1.2); v = math.sin(t * 36) * L(t, (.3, 0), (.6, 1), (4.5, .8), (5.5, 0)); g = L(t, (2.9, 0), (3.5, 1), (4.6, 1), (5.3, 0)); f = L(t, (4.6, 0), (5.6, 1))
        p.empina(-10 * a, -13.2 * a - .4 * c - .4 * i, 0); p.corpo(0, 0, 3.0 * y + 5 * c + .2 * v, 0, 0, 1.5 * y); p.dorso(4 * a); p.tronco(-26 * a - 34 * c + 7 * g + .4 * v, 12 * y - 5 * g, 5 * y); p.cabeca(8 * a + 28 * g - 18 * f + .5 * v, -8 * y, -6 * y + 12 * f); p.boca(18 * morro(t, .3, 1.8) + 14 * g + 9 * f + v); p.cauda(-14 * a, 0, t / 6 * 3, 12 * (1 - f), 0); p.patas("f", 3.5 * a, 0, -5.5 * a); p.patas("t", 2.4 * a, 0, 1.5 * a, 0, 9 * a)
        for k in BRACOS:
            q = k[0] == "b"; s = sinal(k); p.prende(k, ((29, 60, -10) if q else (40, 72, -2)) + np.array((2 * y * s, 4 * y * s, 0)) + .25 * v, min(1, a * 1.3)); p.fecha(k, 18 * a + 2 * v)
        p.prende("_d", (12, 97, -41), .97 * g); p.aponta("_d", (0, .1, -1), (-.5, -1, 0), .7 * g); p.fecha("_d", -24 * g + 10 * f, leque=9 * g); p.prende("_e", (16, 88, -36), .9 * c * (1 - f)); p.aponta("_e", (0, .3, -1), (0, -1, 0), .7 * c); return p


def enxuga(ks, tol):
    if len(ks) < 3: return ks
    a, b = ks[0], ks[-1]; pior, onde = 0, 0
    for i in range(1, len(ks) - 1): w = (ks[i][0] - a[0]) / (b[0] - a[0]); e = max(abs(ks[i][c] - a[c] - (b[c] - a[c]) * w) for c in (1, 2, 3)); pior, onde = (e, i) if e > pior else (pior, onde)
    return [a, b] if pior <= tol else enxuga(ks[:onde + 1], tol)[:-1] + enxuga(ks[onde:], tol)
def perto(v, u): return min(([c + 360 * round((r - c) / 360) for c, r in zip(o, u)] for o in (v, (v[0] + 180, 180 - v[1], v[2] + 180))), key=lambda o: sum((a - b) ** 2 for a, b in zip(o, u)))
def falhas(P, tol=2.5):
    """Entre quais quadros a passagem reta dos ângulos (é assim que o jogo os liga) se afasta do giro mais curto: o meio de cada um deles."""
    ts = sorted(P); out = []
    for a, b in zip(ts, ts[1:]):
        for o in P[a].keys() & P[b].keys():
            u = P[a][o][:3]; v = perto(P[b][o][:3], u)
            if max(abs(x - y) for x, y in zip(u, v)) < 4: continue
            A, B = rot(*u), rot(*v); M = rot(*((x + y) / 2 for x, y in zip(u, v))); C = parte(B @ A.T, .5) @ A
            if math.degrees(math.acos(max(-1.0, min(1.0, (np.trace(C.T @ M) - 1) / 2)))) > tol: out.append((a + b) / 2); break
    return out
def quadros(nome):
    b = Bicho(Modelo()); f, dur, modo = b.LISTA[nome]; q_ = 40 if modo == "loop" and dur <= 1.2 else 20; n = round(dur * q_); bones = {}; P = {i / q_: b.pose(nome, i / q_) for i in range(n + 1)}
    for _ in range(3): P.update({t: b.pose(nome, t) for t in falhas(P)})
    for t, p in sorted(P.items()):
        for o, v in p.items(): q = bones.setdefault(o, dict(rotation=[], position=[])); r = q["rotation"]; r.append([t, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([t, *v[3:]])
    limpo = {}
    for o, cs in bones.items():
        for c, ks in cs.items():
            if any(abs(x) >= .02 for k in ks for x in k[1:]): limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.25, position=.05)[c])]
    return nome, dict(duracao=dur, modo=modo, ossos=limpo)
def montar(m):
    from concurrent.futures import ProcessPoolExecutor
    b = Bicho(m)
    with ProcessPoolExecutor(4) as e: return dict(e.map(quadros, b.LISTA)), b.passada


if __name__ == "__main__": b = Bicho(Modelo()); print({k: round(v, 2) for k, v in b.passada.items()}); [b.pose(n, d * k / 6) for n, (f, d, _) in b.LISTA.items() for k in range(7)]
