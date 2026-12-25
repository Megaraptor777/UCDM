"""
As animações do Monochromatic. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do
Blockbench 5: ângulos em graus no espaço do modelo.

Parado o modelo é reto. Aqui o corpo é guiado como o de uma serpente: cada gomo tem uma direção no espaço (`sobe`: graus que a ponta da
frente aponta para cima; `vira`: graus para a esquerda dele; `rola`), e as juntas saem da diferença entre um gomo e o vizinho. As ondas
correm da cabeça para a cauda. NAJA é a pose da imagem de referência: pescoço erguido em S, corpo enrolado no chão e cauda no ar.

`fly` e `rasteja` são tocadas pela distância percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio: a onda anda para trás
no corpo à mesma velocidade em que ele anda para a frente. No jogo o corpo de trás do peito fica sobre o caminho que ele fez, em qualquer
animação, e estas são somadas a esse caminho; por isso a cauda nunca dá a volta nele: ela se junta em sanfona ou se enrola pela ponta. Só
a `rabada` a tira do caminho. Os gestos são quadros (`chave`) ligados por uma curva contínua, e cada gomo os recebe um pouco depois do vizinho. Os tempos dos golpes e habilidades são os do MonochromaticEntity (20 ticks = 1 s).
"""
import math
import numpy as np
from modelo import ossos, cubos, rot, euler, COMPRIDO, CORPO

PIVO = {o["nome"]: np.array(o["pivo"], float) for o in ossos}; PAI = {o["nome"]: o["pai"] for o in ossos}
FRENTE = ["pescoco4", "pescoco3", "pescoco2", "pescoco1"]; TRAS = [f"corpo{i}" for i in range(1, CORPO + 1)]; N = 1 + len(FRENTE) + len(TRAS)
# lugar de cada gomo na corrente: a cabeça é -5, o pescoço vai de -4 a -1, o peito é 0 e a cauda termina em 24
GOMOS = ["cabeca", *FRENTE[::-1], "peito", *TRAS]; IND = {n: i for i, n in enumerate(GOMOS)}; S = np.arange(len(GOMOS)) - 5.0


def suave(x): x = max(0.0, min(1.0, x)); return x * x * (3 - 2 * x)
def linha(t, *ks):
    """Valor em t passando pelos pares (tempo, valor), com partida e chegada macias em cada trecho."""
    if t <= ks[0][0]: return ks[0][1]
    for (a, u), (b, v) in zip(ks, ks[1:]):
        if t <= b: return u + (v - u) * suave((t - a) / (b - a))
    return ks[-1][1]
def solta(t, a, b): u = max(0.0, min(1.0, (t - a) / (b - a))); return 1 - (1 - u) ** 3       # sai depressa e chega devagar
def morro(t, a, b): return math.sin(math.pi * (t - a) / (b - a)) if a < t < b else 0.0
def seno(f): return np.sin(2 * math.pi * np.asarray(f, float))
def treme(t, f=5.3, d=0.0): return math.sin(2 * math.pi * f * t + d) * .7 + math.sin(2 * math.pi * f * 1.63 * t + 1.3 + d) * .3


class Serpente:
    """As direções de todos os gomos; somas e misturas entre poses são feitas aqui, e só no fim viram juntas."""
    def __init__(self, sobe=None, vira=None, rola=None):
        z = np.zeros(len(GOMOS)); self.sobe = z.copy() if sobe is None else np.array(sobe, float); self.vira = z.copy() if vira is None else np.array(vira, float); self.rola = z.copy() if rola is None else np.array(rola, float)
    def copia(self): return Serpente(self.sobe, self.vira, self.rola)
    def com(self, sobe=0, vira=0, rola=0): return Serpente(self.sobe + sobe, self.vira + vira, self.rola + rola)
    def ate(self, outra, w):
        """Mistura com `outra`; `w` pode ser um número ou um valor por gomo."""
        return Serpente(self.sobe + (outra.sobe - self.sobe) * w, self.vira + (outra.vira - self.vira) * w, self.rola + (outra.rola - self.rola) * w)


# cabeça, pescoço (1 a 4), peito e os 24 gomos de trás, medidos na imagem
NAJA = Serpente([-18, 28, 72, 112, 122, 90, 52, 18, 2, -2, 0, 2, 2, 2, 0, 0, 2, 4, 5, 1, -8, -20, -33, -47, -57, -61, -58, -50, -38, -26],
                [0, 0, 0, 0, 0, 0, -8, -16, -18, 0, 26, 54, 78, 86, 54, 14, -18, -44, -66, -70, -52, -26, 4, 28, 42, 38, 20, 0, -18, -28])
RETA = Serpente()
INVESTIDA = 1.3        # segundos de cada uma das três investidas de `luz`
MINIATURA = .0394         # a estátua de um bloco, em relação ao tamanho dele (medida em estatua.py)
def onda(fase, amp, comp=14.0, raiz=.15):
    """Uma onda que corre da cabeça à cauda: amplitude crescente, uma volta a cada `comp` gomos."""
    return amp * np.clip(raiz + (1 - raiz) * (S + 5) / 18, 0, 1.15) * seno(fase - S / comp)


class Pose(dict):
    """osso -> [rx, ry, rz, px, py, pz]"""
    def __init__(self, corpo): super().__init__(); self.corpo = corpo; self.escala = {}; self.bracos = {}
    def soma(self, osso, x=0, y=0, z=0, px=0, py=0, pz=0):
        v = self.setdefault(osso, [0.0] * 6)
        for i, a in enumerate((x, y, z, px, py, pz)): v[i] += a
        return self
    def boca(self, a): self.soma("mandibula", -a); return self
    def lingua(self, x=0, y=0, fora=0): self.soma("lingua", x, y, 0, 0, 0, -fora).soma("lingua_ponta", x * .8, y * 1.2); return self
    def braco(self, k, frente=0, abre=0, cotovelo=0, punho=0, torce=0):
        """`frente`: ergue o braço para a frente (graus no espaço, já descontada a direção do peito); `abre`: para longe do corpo; `cotovelo` e `punho` dobram para cima."""
        self.bracos[k] = [a + b for a, b in zip(self.bracos.get(k, [0] * 5), (frente, abre, cotovelo, punho, torce))]; return self
    def dedos(self, k, dobra=0, leque=0):
        s = 1 if k == "_e" else -1
        for j, l in ((1, 1), (2, 0), (3, -1)): self.soma(f"dedo{j}{k}", -dobra, s * l * leque)
        return self
    def resolve(self):
        """Das direções dos gomos às juntas."""
        c = self.corpo; R = {n: rot(0, c.vira[i], 0) @ rot(c.sobe[i], 0, 0) @ rot(0, 0, c.rola[i]) for n, i in IND.items()}
        for n in GOMOS: pai = PAI[n]; self.soma(n, *euler((R[pai].T if pai in R else np.eye(3)) @ R[n]))
        for k, (frente, abre, cot, punho, torce) in self.bracos.items():
            s = 1 if k == "_e" else -1; self.soma("braco" + k, frente, s * torce, -s * abre).soma("antebraco" + k, cot).soma("mao" + k, punho)
        self.bracos = {}; return self
    def mundos(self):
        out = {}
        for o in PIVO:
            v = self.get(o, [0.0] * 6); e = self.escala.get(o, 1.0); pai = PAI[o]; R = rot(*v[:3]) * e
            if pai: A, V = out[pai]; out[o] = (A @ R, V + A @ (PIVO[o] - PIVO[pai] + v[3:]))
            else: out[o] = (R, PIVO[o] + v[3:])
        return out


CANTOS = {}
for c in cubos:
    M = rot(*c["rot"]); CANTOS.setdefault(c["osso"], []).extend(c["c"] + M @ (np.array([a, b, d]) * c["tam"] / 2) - PIVO[c["osso"]] for a in (-1, 1) for b in (-1, 1) for d in (-1, 1))
CANTOS = {o: np.array(v) for o, v in CANTOS.items()}
def fundo(p): m = p.mundos(); return min(float((v @ m[o][0][1]).min() + m[o][1][1]) for o, v in CANTOS.items())


# ===================================================== gestos comuns =====================================================
CALMO = (-50, 9, -2, -20, 0)           # os antebraços na horizontal, à frente do peito erguido, como na imagem
COLADO = (-52, -5, -22, -24, 0)        # em voo: dobrados para trás, rente à barriga
PONTA = np.clip((S - 1) / 23, 0, 1)    # 0 no peito, 1 na ponta da cauda
PESC = np.clip(-S, 0, 5) / 5           # 0 no peito, 1 na cabeça


def pulso(t, t0, amp, vel=42.0, larg=2.6):
    """Um tranco que corre do peito à ponta da cauda: cada gomo sai do lugar e volta, e o que vem atrás não é arrastado para o lado."""
    x = (S - 1 - vel * (t - t0)) / larg; return amp * -x * np.exp(.5 - x * x / 2) * np.clip((S - 1) / 3, 0, 1) * (t > t0 - .1)
def sanfona(w, amp=76, comp=8.0, fase=.12, de=2):
    """A cauda se junta em zigue-zague, sem sair de trás dele: `w` de 0 (NAJA) a 1. Devolve o `vira` dos gomos de trás."""
    z = amp * np.clip((S - de) / 3, 0, 1) * (1 - .25 * PONTA) * seno(fase + S / comp); return (NAJA.vira + (z - NAJA.vira) * w)[8:]
def enrola(w, lado=1, ate=3, passo=11.0, miolo=12.0):
    """A cauda se enrola pela ponta, como uma samambaia, até o gomo `ate`: o que ainda não enrolou fica parado. Devolve sobe e vira de trás."""
    L = np.array([10 * (24 - s) for s in S]); r = np.sqrt(miolo ** 2 + passo * np.clip(L, 0, None) / math.pi); dobra = np.degrees(2 * np.arcsin(np.clip(5 / r, 0, .9)))
    frente_ = 24 - w * (24 - ate + 4); v = NAJA.vira.copy(); so = NAJA.sobe.copy(); q = np.array([suave((s - frente_) / 4) if s > ate else 0 for s in S])
    dv = np.diff(NAJA.vira, prepend=0) * (1 - q) * (1 - .8 * w) + lado * -dobra * q; dv[:9] = np.diff(NAJA.vira, prepend=0)[:9] * (1 - w); v = np.cumsum(dv)
    so[8:] = so[8:] * (1 - np.maximum(q, .7 * w))[8:]; return so[8:], v[8:]


NF = 8          # os gomos da frente que cada quadro diz: a cabeça, o pescoço (do 1, junto dela, ao 4), o peito e dois de trás
def chave(t, sobe=None, vira=(), rola=(), braco=CALMO, direito=None, dedos=(12, 0), boca=0, y=0, z=0, cauda=None, sobe_c=None, lingua=0):
    """Um quadro de um gesto. `sobe`: direções da frente (as que faltam são as de NAJA); `vira` e `rola`: somados a elas; braços em ângulos inteiros;
    `cauda` e `sobe_c`: vira e sobe dos gomos 3 a 24 (sem elas, os de NAJA)."""
    c = NAJA.copia()
    if sobe is not None: c.sobe[:len(sobe)] = sobe
    c.vira[:len(vira)] += vira; c.rola[:len(rola)] += rola
    if cauda is not None: c.vira[NF:] = cauda
    if sobe_c is not None: c.sobe[NF:] = sobe_c
    return t, np.concatenate([c.sobe, c.vira, c.rola, braco, direito or braco, dedos, (boca, y, z, lingua)]).astype(float)
def curva(ks, T):
    """Valor de cada componente no seu próprio tempo `T[i]`: passa por todos os quadros sem parar neles e sem passar do ponto (Hermite monótona)."""
    ts = np.array([k[0] for k in ks]); V = np.array([k[1] for k in ks]); d = np.diff(V, axis=0) / np.diff(ts)[:, None]; m = np.zeros_like(V)
    if len(ks) > 2:
        a, b = d[:-1], d[1:]; igual = a * b > 0; h0, h1 = np.diff(ts)[:-1, None], np.diff(ts)[1:, None]
        with np.errstate(divide="ignore", invalid="ignore"): m[1:-1] = np.where(igual, 3 * (h0 + h1) / ((2 * h1 + h0) / a + (h1 + 2 * h0) / b), 0)
    T = np.clip(T, ts[0], ts[-1]); i = np.clip(np.searchsorted(ts, T, "right") - 1, 0, len(ts) - 2); j = np.arange(V.shape[1]); h = ts[i + 1] - ts[i]; u = (T - ts[i]) / h
    return V[i, j] * (1 + 2 * u) * (1 - u) ** 2 + m[i, j] * h * u * (1 - u) ** 2 + V[i + 1, j] * u * u * (3 - 2 * u) + m[i + 1, j] * h * u * u * (u - 1)
PADRAO = chave(0)[1]


def vivo(t):
    """O que nunca para: o pescoço balança, uma onda lenta corre pelo corpo e a ponta da cauda chicoteia devagar. Sobe e vira, para somar."""
    f = t / 6; return (PESC * 5 * seno(f - S / 11) + np.where(S == -5, 3 * seno(f + .3), 0) + PONTA ** 1.6 * 12 * seno(f * 2 - S / 12),
                       PESC * 7 * seno(f + .1 - S / 16) + np.clip(S / 6, 0, 1) * (2 + 12 * PONTA) * seno(f - S / 13))
def ato(t, ks, mais=None, atraso=.017, atraso_c=.011, vida=1.0, treme_=0.0):
    """Um gesto: o peito começa cada movimento, a cabeça e as mãos o seguem e a cauda recebe por último, gomo a gomo. `mais(t)`: sobe, vira e rola a somar."""
    l = np.where(S < 0, -S * atraso, np.clip(S, 0, None) * atraso_c); T = t - np.concatenate([l, l, l, np.full(10, atraso * 1.5), np.full(2, atraso * 3), (atraso * 4, 0, 0, atraso * 5)])
    v = curva(ks, T); n = len(S); a, b = vivo(t); x, y, r = mais(t) if mais else (0, 0, 0)
    p = Pose(Serpente(v[:n] + vida * a + x + treme_ * (S < 1), v[n:2 * n] + vida * b + y, v[2 * n:3 * n] + r)); q = v[3 * n:]
    for j, (k, d) in enumerate((("_e", 0), ("_d", 1.7))):
        o = 2 * math.pi * t / 3 + d; p.braco(k, *(q[5 * j:5 * j + 5] + np.array((3 * math.sin(o), 1.6 * math.cos(o), 4 * math.sin(o + 1), 5 * math.sin(o + 2), 0)) * vida + np.array((treme_, 0, 0, 0, 0)))).dedos(k, q[10] + 5 * math.sin(o + 2.6) * vida, q[11] + 2.5 * math.sin(o) * vida)
    return p.boca(q[12]).lingua(0, 0, q[15]).soma("raiz", 0, 0, 0, 0, q[13], q[14])
def lingua_viva(p, t, quando):
    for a in quando:
        g = morro(t, a, a + .5)
        if g > 0: p.lingua(g * 14 * math.sin((t - a) * 50), g * 9 * math.sin((t - a) * 37), g * 1.6); p.boca(g * 5)
    return p


# ======================================================== animações =======================================================
def idle(t, dur):
    """Parado: respira, olha para um lado e para o outro sem pressa, prova o ar com a língua e abre e fecha as garras."""
    olha = linha(t, (.4, 0), (1.5, 1), (2.6, 1), (3.9, -1), (5.0, -1), (6.0, 0)); sobe_ = linha(t, (1.6, 0), (2.4, 1), (3.4, 0))
    return lingua_viva(ato(t, [chave(0), chave(dur)], lambda t: (PESC * 5 * sobe_, olha * np.interp(S, (-5, -1, 0), (13, 3, 0)), olha * np.interp(S, (-5, -2, 0), (5, 1, 0)))), t, (1.9, 4.4))


def rasteja(t, dur):
    """Rastejando: o peito erguido e inclinado para a frente, a cabeça firme no alvo, e o corpo no chão em ondas que não escorregam."""
    f = t / dur; w = np.clip((S - 1) / 4, 0, 1) * (1 + .12 * PONTA); c = Serpente(np.interp(S, (-5, -4, -3, -2, -1, 0, 1, 2, 3, 24), (-8, 16, 48, 78, 84, 62, 34, 12, 0, 0)))
    c = c.com(PESC * 2.5 * seno(2 * f + .1 - S / 14) + PONTA ** 3 * -20, 46 * w * seno(f - S / 10) + np.interp(S, (-5, -4, -2, 0, 1), (0, -4, -8, 7, 12)) * math.sin(2 * math.pi * (f - .06)), np.interp(S, (-5, -3, 0, 2), (0, 2, 5, 0)) * math.sin(2 * math.pi * (f + .1))); p = Pose(c)
    for k, d in (("_e", 0), ("_d", .5)):
        a = 2 * math.pi * (f + d); p.braco(k, -42 + 20 * math.sin(a), 10 + 5 * math.cos(a), -6 + 16 * math.sin(a + 1.1), -16 + 14 * math.sin(a + 2.1)).dedos(k, 10 - 14 * math.sin(a + 1.2), 5)
    return lingua_viva(p, t, (.8,))


def fly(t, dur):
    """Em voo: estendido, com a onda da serpente correndo da cabeça à cauda, cada vez mais larga, e um leve sobe e desce; a cabeça quase não balança."""
    f = t / dur; c = Serpente(np.interp(S, (-5, -4, -3, -2, -1, 0, 1, 3), (-6, 4, 12, 14, 8, 2, 0, 0))).com(onda(f + .2, 9, 12) * (S > -5), onda(f, 34, 12, .1), onda(f + .25, 7, 12, 0)); c.vira[0] *= .15; c.vira[1] *= .5; p = Pose(c); b = math.sin(4 * math.pi * f)
    for k in ("_e", "_d"): p.braco(k, COLADO[0] + 7 * b, COLADO[1] + 2 * b, COLADO[2] - 4 * b, COLADO[3]).dedos(k, 14 - 3 * b, -9)
    return lingua_viva(p, t, (1.0,))


def paira(t, dur):
    """Parado no ar: o peito erguido como no chão, mas o corpo solto, ondulando como fita dentro d'água."""
    f = t / dur; c = Serpente(np.interp(S, (-5, -4, -3, -2, -1, 0, 1, 2, 3, 5, 14, 24), (-16, 26, 68, 104, 112, 82, 48, 26, 14, 6, 0, -14)), NAJA.vira * .45)
    c = c.com(PESC * 5 * seno(f - S / 11) + np.clip((S - 1) / 8, 0, 1) * 15 * seno(f * 2 - S / 12), PESC * 6 * seno(f + .1 - S / 16) + np.clip((S - 1) / 9, 0, 1) * 21 * seno(f - S / 13), np.clip(S / 9, 0, 1) * 8 * seno(f + .2 - S / 13)); p = Pose(c)
    for k, d in (("_e", 0), ("_d", 1.5)): a = 2 * math.pi * f + d; p.braco(k, -44 + 7 * math.sin(a), 15 + 5 * math.cos(a), -2 + 8 * math.sin(a + 1), -18 + 8 * math.sin(a + 2)).dedos(k, 8 + 8 * math.sin(a + 2.6), 6)
    p.soma("raiz", 0, 0, 0, 0, 2 + 2 * math.sin(4 * math.pi * f)); return lingua_viva(p, t, (1.2,))


def luz(t, dur):
    """Velocidade da luz em três investidas: em cada uma ele se recolhe como mola (0,6 s, enquanto o caminho aparece), fura o ar esticado como um saca-rolhas (0,4 s) e freia."""
    k = min(2, int(t / INVESTIDA)); u = t - k * INVESTIDA; fim = k == 2
    reta = dict(sobe=(0, 0, 2, 2, 0, 0, 0, 0), braco=COLADO, dedos=(26, -8), z=-6, cauda=np.zeros(22), sobe_c=np.zeros(22)); mola = dict(sobe=(8, 44, 92, 134, 134, 86, 46, 14), braco=(-74, 14, 34, -26, 0), dedos=(24, 0), boca=16, z=15, y=-2, cauda=sanfona(1, 70))
    volta = dict(sobe=(-10, 20, 56, 90, 98, 76, 44, 16)) if not fim else {}
    ks = [chave(0, **({} if k == 0 else dict(sobe=(-10, 20, 56, 90, 98, 76, 44, 16)))), chave(.44, **mola), chave(.56, **mola), chave(.66, **reta), chave(.98, **reta), chave(INVESTIDA if not fim else 1.7, **volta)]
    vai = solta(u, .57, .68) * (1 - linha(u, (.96, 0), (1.24, 1))); f = t * 1.6; a = np.clip((S + 4) / 9, 0, 1) * 15 * vai
    return ato(u, ks, lambda _: (a * seno(f - S / 9), a * seno(f + .25 - S / 9), np.clip(S + 5, 0, 8) * 5 * vai * math.sin(2 * math.pi * f / 2)), atraso=.008, atraso_c=.002, vida=1 - vai)


def bote(t, dur):
    """Morde: recolhe o pescoço em S abrindo a boca, dispara a cabeça e fecha a boca no alvo (0,45 s); a cabeça ainda puxa para trás antes de se soltar."""
    ks = [chave(0), chave(.24, (6, 50, 98, 138, 134, 86, 50, 18), (4, 3, 2), braco=(-84, 24, 14, -30, 0), dedos=(-6, 10), boca=40, z=13, y=-1, lingua=1.5), chave(.30, (4, 50, 98, 138, 134, 86, 50, 18), braco=(-84, 24, 14, -30, 0), dedos=(-14, 12), boca=48, z=14, y=-1, lingua=2.5),
          chave(.385, (-54, -50, -20, 22, 62, 86, 48, 16), braco=(-16, 18, 12, 0, 0), dedos=(-16, 14), boca=44, z=-6, y=-3, lingua=2.5), chave(.44, (-66, -58, -22, 20, 60, 84, 48, 16), braco=(-14, 16, 10, -4, 0), dedos=(18, 6), boca=0, z=-7, y=-3), chave(.62, (-50, -36, 4, 52, 88, 88, 50, 18), (10, 6, 2), (12, 6), braco=(-34, 14, 6, -14, 0), dedos=(24, 0), boca=2, z=-1), chave(1.0)]
    return ato(t, ks, atraso=.008)


def coroada(t, dur):
    """Cabeçada: ergue-se torcido para um lado, com a coroa no alto, e a desce em arco (0,5 s); o tranco faz a cabeça quicar e corre pelo corpo."""
    ks = [chave(0), chave(.30, (40, 76, 98, 110, 106, 92, 56, 18), (24, 22, 17, 11, 5, 0), (-18, -12, -6, 0), braco=(-22, 24, 16, -18, 0), dedos=(2, 8), boca=8, y=4, z=8), chave(.37, (44, 80, 100, 110, 106, 92, 56, 18), (27, 24, 18, 12, 6, 0), (-20, -13, -7, 0), braco=(-18, 26, 18, -18, 0), dedos=(-4, 10), boca=12, y=4, z=8),
          chave(.475, (-72, -54, -20, 22, 58, 76, 48, 16), (-12, -13, -10, -6, -2, 0), (10, 6), braco=(-70, 16, -6, -26, 0), dedos=(20, 0), z=-5, y=-1), chave(.60, (-46, -34, -6, 34, 68, 80, 50, 18), (-14, -14, -10, -6, -2, 0), (8, 5), braco=(-60, 16, -2, -10, 0), z=-2), chave(.70, (-54, -40, -8, 34, 70, 82, 50, 18), (-10, -10, -8, -5, -2, 0), (4, 2), braco=(-56, 12, 0, -20, 0), z=-1), chave(1.12)]
    return ato(t, ks, atraso=.008)


def rabada(t, dur):
    """Chicotada: olha por cima do ombro enquanto a cauda se dobra de um lado (0,6 s), varre a frente dele com a ponta por último (1,1 s) e volta sem pressa."""
    v = lambda *a: np.interp(S[NF:], (3, 6, 10, 14, 19, 24), a); so = lambda a, b, c: np.interp(S[NF:], (3, 10, 24), (a, b, c)); chao = so(8, 0, -3)
    ks = [chave(0), chave(.30, (-16, 30, 74, 112, 120, 92, 54, 24), (16, 12, 8, 4, 2, 0, 2, 8), cauda=v(24, 66, 104, 84, 30, 6), sobe_c=chao, braco=(-60, 14, 4, -20, 0), z=2), chave(.58, (-14, 34, 76, 110, 116, 94, 58, 30), (32, 24, 16, 9, 3, 0, 6, 20), (-6, -4, -2), cauda=v(44, 92, 122, 110, 70, 20), sobe_c=chao, braco=(-66, 20, 8, -24, 0), z=4, y=2, boca=6),
          chave(.96, (-14, 26, 64, 98, 104, 88, 56, 30), (-14, -12, -9, -5, -2, 0, -10, -36), (6, 4, 2), cauda=v(-56, -96, -120, -132, -128, -112), sobe_c=so(10, -1, -4), braco=(-30, 34, 12, -10, 0), dedos=(-6, 12), boca=20, y=3), chave(1.18, (-16, 26, 66, 100, 108, 90, 56, 26), (-22, -17, -12, -7, -3, 0, -12, -40), cauda=v(-62, -110, -156, -196, -232, -262), sobe_c=so(8, -1, -4), braco=(-38, 26, 8, -14, 0), boca=12, y=2),
          chave(1.52, (-18, 28, 70, 108, 116, 90, 53, 20), (-10, -8, -6, -3, -1, 0, -8, -26), cauda=v(-30, -52, -62, -80, -104, -130), sobe_c=so(4, 0, -14)), chave(1.92)]
    return ato(t, ks, atraso=.014, atraso_c=.003)


def raio(t, dur):
    """Raio cromático: junta as mãos no peito, recua, empurra as duas para a frente (1 s) e segura o raio até 5 s: o coice corre pelo corpo em ondas."""
    junta = dict(sobe=(-8, 20, 64, 108, 122, 98, 56, 18), braco=(-98, 4, 20, -12, 14), dedos=(30, 0), z=6); solta_ = dict(sobe=(-8, 12, 42, 80, 96, 80, 46, 14), braco=(-14, 5, -58, 6, 0), dedos=(-12, 14), boca=20, z=-3)
    segura = dict(sobe=(-6, 18, 50, 86, 100, 84, 50, 16), braco=(-20, 6, -54, 4, 0), dedos=(-10, 14), boca=18, z=6); w = solta(t, .84, 1.0) * (1 - linha(t, (5.0, 0), (5.2, 1)))
    return ato(t, [chave(0), chave(.55, **junta), chave(.80, **{**junta, "z": 10, "sobe": (-4, 26, 72, 114, 126, 100, 58, 18)}), chave(.98, **solta_), chave(1.3, **segura), chave(3.2, **{**segura, "z": 8}), chave(5.0, **segura), chave(5.12, **{**segura, "boca": 6, "z": 10}), chave(5.45)],
               lambda t: (np.clip((S - 6) / 14, 0, 1) * w * 11 * seno(t * 1.4 - S / 9), np.clip((S - 1) / 10, 0, 1) * w * 13 * seno(t * 1.1 - S / 9), 0), atraso=.01, atraso_c=.004, treme_=.7 * w * treme(t, 5))


def sol(t, dur):
    """Explosão solar: a cauda se enrola pela ponta até o peito, ele se debruça sobre a rosca, encolhe e treme (1,9 s), e se abre de uma vez (2 s)."""
    ks = [chave(0)]; bola = dict(braco=(-58, -4, 50, -22, 0))
    for a, q in ((.4, .3), (.8, .68), (1.2, 1.0)):
        so, vi = enrola(q); f = suave(q); ks.append(chave(a, tuple(NAJA.sobe[:8] + f * (np.array((-62, -22, 26, 74, 104, 78, 34, 6)) - NAJA.sobe[:8])), tuple(f * np.array((-96, -78, -58, -38, -18, 0, 8, 10))), cauda=vi, sobe_c=so, braco=tuple(np.array(CALMO) + f * (np.array(bola["braco"]) - CALMO)), dedos=(12 + 18 * f, 0), y=-2 * f))
    ks.append((1.88, ks[-1][1] + 0)); aberto = chave(2.06, (42, 66, 86, 100, 104, 94, 46, 10), braco=(14, 62, 8, 10, 0), dedos=(-24, 18), boca=36, y=7, cauda=np.interp(S[NF:], (3, 24), (0, 0)), sobe_c=np.interp(S[NF:], (3, 8, 24), (-2, -10, -34))); 
    for a, q, f in ((1.95, .7, .4), (2.0, .35, .75)):      # desenrola pela base: o rolo corre para longe dele, e a ponta sai por último
        so, vi = enrola(q); k = ks[-1][1] * (1 - f) + aberto[1] * f if a < 1.96 else ks[-2][1] * (1 - f) + aberto[1] * f; k = k.copy(); k[NF:30] = so; k[30 + NF:60] = vi; ks.append((a, k))
    ks += [aberto, (2.16, aberto[1]), chave(2.6)]
    r = linha(t, (.5, 0), (1.2, 1)) * (1 - solta(t, 1.92, 2.04)); q = 1.3 * r * linha(t, (1.1, 0), (1.9, 1)); p = ato(t, ks, atraso=.004, atraso_c=.002, vida=1 - r)
    p.escala["raiz"] = 1 - .1 * linha(t, (.9, 0), (1.88, 1)) * (1 - solta(t, 1.92, 2.0)) + .05 * morro(t, 1.95, 2.3); return p.soma("raiz", 0, 0, 0, q * treme(t, 7), 0, q * treme(t, 6, 2))


def salto(t, dur):
    """Teleporte: a cauda se enrola pela ponta enquanto ele encolhe rodando e some no buraco branco aos 0,5 s; do outro lado, sai rodando e se desenrola."""
    q = linha(t, (0, 0), (.46, 1)) if t < .5 else 1 - solta(t, .54, 1.02); so, vi = enrola(min(1, q * 1.25)); f = suave(q); k = chave(0, tuple(NAJA.sobe[:8] + f * (np.array((-30, 0, 40, 80, 100, 80, 40, 8)) - NAJA.sobe[:8])), tuple(f * np.array((-60, -46, -32, -20, -8, 0, 6, 8))), cauda=vi, sobe_c=so, braco=tuple(np.array(CALMO) + f * (np.array(COLADO) - CALMO)))
    p = ato(0, [k, (1, k[1])], atraso=0, atraso_c=0, vida=0); p.escala["raiz"] = max(.03, 1 - .97 * q ** 1.7); g = 400 * q ** 3; return p.soma("raiz", 0, g if t < .5 else -g, 0, 0, 12 * q, 0)


def escudo(t, dur):
    """Escudo térmico: recolhe a cauda em sanfona e se encolhe de braços cruzados; quando o escudo acende (1 s), ergue-se de um salto e o tranco corre até a ponta."""
    fecha = dict(sobe=(-34, 8, 56, 104, 126, 96, 54, 18), braco=(-80, -3, 46, -12, 26), dedos=(24, 0), cauda=sanfona(1), z=5, y=-1); abre = dict(sobe=(6, 50, 82, 102, 106, 94, 58, 20), braco=(-40, 40, 20, -8, 0), dedos=(-14, 14), boca=18, cauda=sanfona(.8), y=6)
    return ato(t, [chave(0), chave(.5, **{**fecha, "cauda": sanfona(.7)}), chave(.86, **fecha), chave(1.02, **abre), chave(1.24, **{**abre, "boca": 8, "y": 4}), chave(1.75)], lambda t: (0, pulso(t, .98, 16), 0), atraso=.01, atraso_c=.003)


def meteoro(t, dur):
    """Meteoro estelar: ergue meio corpo para o céu, de braços abertos, balançando como quem chama, e aos 4 s derruba tudo para a frente."""
    alto = lambda a: np.interp(S[NF:], (3, 6, 8, 11, 24), (80, 54, 22, 0, a)); torre = dict(sobe=(60, 72, 80, 86, 88, 88, 86, 84), sobe_c=alto(-26), braco=(60, 32, 26, 16, 0), dedos=(-14, 14), y=6, z=6); joga = dict(sobe=(-44, -24, 12, 54, 84, 82, 50, 16), braco=(-12, 10, 6, -22, 0), dedos=(16, 14), boca=30, z=-9)
    r = linha(t, (.6, 0), (1.5, 1)) * (1 - linha(t, (3.5, 0), (3.85, 1)))
    return ato(t, [chave(0), chave(.35, (-26, 20, 70, 114, 128, 96, 54, 18), braco=(-76, 6, 20, -24, 0), dedos=(24, 0), z=6, y=-2), chave(1.35, **torre), chave(2.4, **{**torre, "boca": 22}), chave(3.45, **{**torre, "boca": 26}), chave(3.72, **{**torre, "sobe": (76, 88, 96, 98, 96, 92, 88, 84), "braco": (78, 26, 30, 28, 0), "z": 12}), chave(4.0, **joga), chave(4.16, **joga), chave(4.72)],
               lambda t: (r * 4 * seno(t * .8 - S / 10), r * (np.clip((5 - S) / 8, 0, 1) * 10 * seno(t * .5 - S / 14) + PONTA * 12 * seno(t * .6 - S / 11)), 0), atraso=.012, atraso_c=.006)


def olhar(t, dur):
    """Clarão: baixa a cabeça e cobre os olhos e, ao 1 s, ergue-se de repente encarando o alvo, com a coroa e os olhos acesos."""
    baixo = dict(sobe=(-52, -8, 38, 86, 118, 94, 53, 18), braco=(-88, 2, 60, -24, 0), dedos=(28, 0), y=-2, z=4); alto = dict(sobe=(-6, 56, 88, 104, 108, 94, 56, 18), braco=(-20, 44, -8, 0, 0), dedos=(-16, 16), boca=28, y=5); w = solta(t, .9, 1.02) * (1 - linha(t, (1.4, 0), (1.7, 1)))
    return ato(t, [chave(0), chave(.66, **baixo), chave(.86, **{**baixo, "sobe": (-58, -14, 34, 84, 118, 94, 53, 18)}), chave(1.0, **alto), chave(1.36, **{**alto, "boca": 18}), chave(1.7)], atraso=.006, treme_=w * .7 * treme(t, 6))


def prisma(t, dur):
    """Prisma vivo: rege os três espelhos com os braços abertos, um gesto para cada um (1,5 s), junta a luz no peito e a empurra (2 s) até os 6 s."""
    chama = lambda v, r: dict(sobe=(16, 48, 78, 100, 106, 90, 52, 16), vira=(v, v * .8, v * .55, v * .3, v * .1, 0), rola=(r, r * .6, r * .3), boca=10, y=4)
    junta = dict(sobe=(-12, 22, 68, 110, 122, 96, 54, 18), braco=(-98, 4, 20, -12, 14), dedos=(30, 0), z=7); solta_ = dict(sobe=(-8, 12, 40, 78, 96, 80, 46, 14), braco=(-18, -2, -60, 8, 9), dedos=(-10, 12), boca=20, z=-3); segura = {**solta_, "sobe": (-6, 18, 48, 84, 98, 84, 50, 16), "z": 5}
    w = solta(t, 1.84, 2.0) * (1 - linha(t, (6.0, 0), (6.2, 1))); g = linha(t, (.3, 0), (.7, 1)) * (1 - linha(t, (1.4, 0), (1.7, 1))); ce, cd = (16, 60, 28, 16, 0), (-34, 34, 10, -4, 0)
    return ato(t, [chave(0), chave(.56, **chama(-20, 8), braco=cd, direito=ce, dedos=(-10, 14)), chave(.92, **chama(20, -8), braco=ce, direito=cd, dedos=(-10, 14)), chave(1.28, **chama(0, 0), braco=(26, 58, 30, 20, 0), dedos=(-14, 16)), chave(1.66, **junta), chave(1.8, **{**junta, "z": 10}), chave(1.98, **solta_), chave(2.3, **segura), chave(4.2, **{**segura, "z": 8}), chave(6.0, **segura), chave(6.45)],
               lambda t: (np.clip((S - 6) / 14, 0, 1) * w * 12 * seno(t * 1.2 - S / 9), np.clip((S - 1) / 10, 0, 1) * (w * 13 * seno(t * .9 - S / 9) + g * 20 * seno(t * 1.3 - S / 8)), 0), atraso=.012, atraso_c=.005, treme_=.6 * w * treme(t, 5))


def graca(t, dur):
    """Graça do Líder: curva-se em reverência com a mão ao peito (0,7 s), ergue-se inteiro com as mãos ao céu quando os ecos nascem (1,5 s), e a cauda se ergue atrás dele como um leque."""
    arco = lambda f: NAJA.sobe[NF:] + f * (np.interp(S[NF:], (3, 8, 14, 24), (6, -6, -44, -96)) - NAJA.sobe[NF:]); curva_ = dict(sobe=(-60, -24, 24, 76, 110, 92, 52, 18), braco=(-74, 5, 52, -18, 20), dedos=(24, 0), y=-2, z=2); ergue = dict(sobe=(28, 62, 84, 93, 95, 91, 70, 36), sobe_c=arco(1), braco=(68, 40, 20, 24, 0), dedos=(-16, 18), y=6)
    return ato(t, [chave(0), chave(.62, **curva_), chave(.84, **{**curva_, "sobe": (-64, -30, 20, 74, 110, 92, 52, 18), "sobe_c": arco(-.2)}), chave(1.5, **{**ergue, "boca": 14}), chave(2.3, **{**ergue, "sobe": (34, 66, 86, 94, 95, 91, 70, 36)}), chave(3.0)], lambda t: (0, linha(t, (1, 0), (1.6, 1)) * (1 - linha(t, (2.3, 0), (3, 1))) * PONTA * 16 * seno(t * .7 - S / 12), 0), atraso=.016, atraso_c=.008)


def mundo(t, dur):
    """Mundo monocromático: encolhe-se sugando as cores para o peito, a cauda em sanfona (1,1 s), e as solta de braços abertos, num grito que corre pelo corpo (1,25 s)."""
    suga = dict(sobe=(-44, 8, 66, 120, 138, 100, 55, 18), braco=(-92, -6, 62, -26, 24), dedos=(30, 0), cauda=sanfona(1, 78), z=6, y=-3); grita = dict(sobe=(42, 60, 78, 93, 98, 92, 50, 12), braco=(6, 66, 4, 0, 0), dedos=(-20, 20), boca=44, y=8, cauda=NAJA.vira[NF:] * .35, sobe_c=np.interp(S[NF:], (3, 8, 24), (-2, -14, -46)))
    r, w = linha(t, (.3, 0), (1.0, 1)) * (1 - solta(t, 1.12, 1.2)), solta(t, 1.14, 1.28) * (1 - linha(t, (1.7, 0), (2.2, 1))); p = ato(t, [chave(0), chave(.55, **{**suga, "cauda": sanfona(.7, 78)}), chave(1.08, **suga), chave(1.24, **grita), chave(1.72, **{**grita, "boca": 36}), chave(2.4)], lambda t: (w * PONTA * 8 * seno(t * 2.4 - S / 7), pulso(t, 1.16, 16) + w * PONTA * 12 * seno(t * 2.1 - S / 7), 0), atraso=.006, atraso_c=.004, treme_=2.2 * w * treme(t, 7))
    return p.soma("raiz", 0, 0, 0, .7 * r * treme(t, 6), 0, .7 * r * treme(t, 5, 2))


def meiodia(t, dur):
    """Coroa do Meio-Dia: ergue-se devagar empurrando o sol para o alto com as duas mãos, a cauda subindo atrás como um arco e, aos 3 s, a coroa acende e ele se abre inteiro."""
    arco = lambda b: np.interp(S[NF:], (3, 7, 9, 12, 16, 24), (84, 50, 18, 0, -30, b)); torre = dict(sobe=(48, 66, 78, 86, 90, 90, 89, 88), sobe_c=arco(-110), braco=(94, 9, 20, 34, 0), dedos=(-16, 12), boca=10, y=7); abre = dict(sobe=(16, 60, 88, 96, 94, 92, 90, 88), sobe_c=arco(-84), braco=(20, 66, 8, 0, 0), dedos=(-20, 20), boca=36, y=8); q = linha(t, (1.4, 0), (2.9, 1)) * (1 - solta(t, 2.94, 3.04)); r = linha(t, (.6, 0), (2, 1)) * (1 - linha(t, (3.3, 0), (3.9, 1)))
    return ato(t, [chave(0), chave(.5, (-34, 14, 66, 112, 126, 96, 54, 18), braco=(-78, 8, 30, -6, 0), dedos=(-6, 8), y=-3, z=4), chave(1.6, **{**torre, "sobe": (30, 60, 80, 92, 94, 88, 76, 56), "sobe_c": NAJA.sobe[NF:] * .4 + .6 * arco(-70), "braco": (40, 12, 24, 30, 0)}), chave(2.7, **torre), chave(2.92, **{**torre, "sobe": (56, 72, 82, 88, 90, 90, 89, 88), "braco": (104, 6, 12, 38, 0)}), chave(3.08, **abre), chave(3.4, **abre), chave(4.0)],
               lambda t: (r * 3 * seno(t * .8 - S / 10), r * (np.clip((6 - S) / 9, 0, 1) * 8 * seno(t * .6 - S / 14) + PONTA * 11 * seno(t * .5 - S / 12)), 0), atraso=.012, atraso_c=.006, treme_=1.2 * q * treme(t, 6))


def tonto(t, dur):
    """Atordoado: a cabeça é jogada para trás, cai e balança em círculos rente ao chão, de braços moles, até ele se sacudir e voltar (4,3 s)."""
    mole = dict(sobe=(-34, -52, -36, 4, 50, 78, 47, 16), braco=(-16, 8, -34, -40, 0), dedos=(22, 0), boca=13, lingua=1.2); w = linha(t, (.6, 0), (1.2, 1)) * (1 - linha(t, (4.1, 0), (4.5, 1))); f = t * .55; sac = morro(t, 4.1, 4.9) * math.sin((t - 4.1) * 26); roda = w * np.interp(S, (-5, 0, 1), (1, .2, 0))
    ks = [chave(0), chave(.16, (74, 94, 110, 118, 112, 94, 54, 18), braco=(20, 42, 18, 18, 0), dedos=(-10, 10), boca=28, z=6, y=3), chave(.42, (60, 86, 108, 118, 112, 94, 54, 18), braco=(8, 34, 8, 4, 0), boca=20, z=6, y=2), chave(1.05, **mole), chave(1.35, **{**mole, "sobe": (-26, -44, -28, 12, 56, 80, 48, 16)}), chave(4.05, **mole), chave(4.45, (-10, 40, 80, 112, 118, 92, 52, 18)), chave(5.0)]
    return ato(t, ks, lambda t: (roda * 13 * seno(f - S / 20), roda * 24 * seno(f + .25 - S / 20) + np.interp(S, (-5, -2, -1), (14, 5, 0)) * sac, roda * 15 * math.sin(2 * math.pi * (f + .1))), atraso=.014, atraso_c=.004).lingua(-8 * w, 15 * w * math.sin(t * 3))


def despertar(t, dur):
    """Sai da estátua: do tamanho dela e na mesma pose, estremece (0,8 s), sobe girando e cresce até o tamanho de verdade (2,7 s), grita e se assenta."""
    g, viva = linha(t, (.7, 0), (2.7, 1)), linha(t, (.6, 0), (1.4, 1)); h = linha(t, (.6, 0), (1.1, 1)) * (1 - linha(t, (1.9, 0), (2.7, 1))); b = morro(t, 0, .9); f = t * 1.1; so, vi = enrola(.55)
    sobe_ = dict(sobe=(58, 74, 84, 90, 92, 88, 68, 38), braco=COLADO, y=6); grita = dict(sobe=(44, 66, 84, 98, 100, 92, 52, 18), braco=(8, 58, 12, 0, 0), dedos=(-18, 18), boca=40, y=5)
    p = ato(t, [chave(0), chave(.7), chave(1.2, **sobe_, cauda=vi, sobe_c=so), chave(2.0, **sobe_, cauda=vi, sobe_c=so), chave(2.55, (-20, 24, 70, 112, 122, 94, 54, 18), braco=(-80, 2, 40, -20, 0), dedos=(24, 0), z=5), chave(2.95, **grita), chave(3.4, **{**grita, "boca": 30}), chave(4.2)], lambda t: (0, h * PONTA * 12 * seno(f - S / 9), 0), atraso=.012, atraso_c=.005, vida=viva, treme_=1.2 * treme(t, 7) * linha(t, (2.8, 0), (3.0, 1)) * (1 - linha(t, (3.4, 0), (3.8, 1))))
    p.escala["raiz"] = MINIATURA + (1 - MINIATURA) * g ** 1.9; return p.soma("raiz", 0, 720 * (1 - solta(t, .7, 2.5)) if t > .7 else 0, 0, .1 * b * treme(t, 9), 1.67 * (1 - g), .1 * b * treme(t, 8, 2))


def morte(t, dur):
    """Apaga: arqueia-se num espasmo, o pescoço cede, o corpo inteiro amolece da cabeça à cauda e assenta no chão."""
    e = linha(t, (0, 0), (.5, 1)) * (1 - linha(t, (1.6, 0), (2.4, 1))); arco = NAJA.copia(); arco.sobe[:8] = (58, 82, 104, 118, 116, 96, 56, 18); arco.sobe[8:] += np.interp(S[8:], (3, 24), (0, -40))
    chao = Serpente(np.zeros(len(S)), np.interp(S, (-5, -2, 0, 3, 8, 13, 18, 24), (34, 22, 0, -24, 34, 46, -40, 30))); f = np.array([suave((t - 1.8 - .045 * (s + 5)) / 1.5) for s in S]); treme_ = 1 - linha(t, (1.8, 0), (3.6, 1)); a, b = vivo(t)
    c = NAJA.com(a * treme_, b * treme_).ate(arco, e).ate(chao, f).com(treme_ * e * 5 * seno(t * 3.1 - S / 5), treme_ * e * 8 * seno(t * 2.3 - S / 6)); q = float(f[3]); c.rola += np.interp(S, (-5, 0, 24), (-26, -10, 0)) * f; p = Pose(c); w = 1 - max(e, q)
    for k, l in (("_e", 1), ("_d", .7)): p.braco(k, *(w * v for v in CALMO)).braco(k, 20 * e - 24 * q, 26 * e + 40 * q * l, 20 * e + 10 * q, 20 * e - 4 * q).dedos(k, 12 * w - 20 * e + 14 * q, 10 * e)
    return p.boca(36 * e + 14 * q).lingua(-10 * q, 14 * q)


# (nome, duração, modo, função); os que não encostam no chão sozinhos dizem a que altura fica o ponto mais baixo
LISTA = (("idle", 6.0, "loop", idle), ("rasteja", 2.0, "loop", rasteja), ("fly", 2.0, "loop", fly), ("paira", 4.0, "loop", paira), ("luz", 4.5, "once", luz), ("bote", 1.1, "once", bote), ("coroada", 1.2, "once", coroada), ("rabada", 2.0, "once", rabada), ("raio", 5.5, "once", raio),
         ("sol", 2.7, "once", sol), ("salto", 1.1, "once", salto), ("escudo", 1.9, "once", escudo), ("meteoro", 4.8, "once", meteoro), ("olhar", 1.8, "once", olhar), ("despertar", 4.5, "once", despertar), ("prisma", 6.6, "once", prisma), ("graca", 3.3, "once", graca), ("mundo", 2.6, "once", mundo),
         ("meiodia", 4.2, "once", meiodia), ("tonto", 5.1, "once", tonto), ("morte", 5.0, "hold", morte))
F = {n: (f, d) for n, d, _, f in LISTA}
PASSADA = dict(fly=12 * 10 * .91, rasteja=10 * 10 * .81)      # uma volta da onda em comprimento de chão: os gomos dela, menos o que se perde nas curvas
FOLGA = 1.0                            # quanto o ponto mais baixo fica do chão


def pose(nome, t):
    f, dur = F[nome]; p = f(t, dur).resolve()
    if nome == "fly": return p
    b = fundo(p); alto = p["raiz"][4] if "raiz" in p else 0
    # o corpo se apoia no chão: sobe ou desce inteiro para o ponto mais baixo ficar sempre na mesma altura, mais o que o gesto pede
    p.soma("raiz", py=FOLGA + max(0, alto) - b); return p


def perto(v, ant): return [a - 360 * round((a - b) / 360) for a, b in zip(v, ant)]
def enxuga(ks, tol):
    """Tira os quadros que a reta entre os vizinhos já explica (Douglas-Peucker)."""
    A = np.array(ks, float); fica = {0, len(A) - 1}; pilha = [(0, len(A) - 1)]
    while pilha:
        a, b = pilha.pop()
        if b - a < 2: continue
        u = ((A[a + 1:b, 0] - A[a, 0]) / (A[b, 0] - A[a, 0]))[:, None]; d = np.abs(A[a + 1:b, 1:] - (A[a, 1:] + (A[b, 1:] - A[a, 1:]) * u)).max(1); k = int(d.argmax())
        if d[k] > tol: m = a + 1 + k; fica.add(m); pilha += [(a, m), (m, b)]
    return [ks[i] for i in sorted(fica)]
def montar():
    out = {}
    for nome, dur, modo, f in LISTA:
        n = round(dur * 20); canais = {}
        for i in range(n + 1):
            p = pose(nome, i / 20)
            for o, v in p.items():
                q = canais.setdefault(o, {"rotation": [], "position": [], "scale": []}); r = q["rotation"]; r.append([i / 20, *perto(v[:3], r[-1][1:] if r else (0, 0, 0))]); q["position"].append([i / 20, *v[3:]])
            if p.escala: canais["raiz"]["scale"].append([i / 20] + [p.escala.get("raiz", 1)] * 3)
        limpo = {}
        for o, cs in canais.items():
            for c, ks in cs.items():
                rep = 1 if c == "scale" else 0
                if not ks or all(abs(x - rep) < .02 for k in ks for x in k[1:]): continue
                limpo.setdefault(o, {})[c] = [[round(float(x), 3) for x in k] for k in enxuga(ks, dict(rotation=.35, position=.08, scale=.01)[c])]
        out[nome] = dict(duracao=dur, modo=modo, ossos=limpo)
    return out


def maior_dobra():
    """A junta que mais dobra em cada animação: acima de uns 45 graus o corpo se abriria."""
    for nome, dur, _, _ in LISTA:
        pior = (0, "", 0)
        for t in np.arange(0, dur + .01, .1):
            p = pose(nome, t)
            for n in GOMOS:
                if n == "peito": continue
                g = math.degrees(math.acos(max(-1, min(1, (np.trace(rot(*p[n][:3])) - 1) / 2)))); pior = max(pior, (round(g, 1), n, round(float(t), 2)))
        print(f"{nome:9}", pior)
if __name__ == "__main__": maior_dobra()
