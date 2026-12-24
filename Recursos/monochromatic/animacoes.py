"""
As animações do Monochromatic. Cada uma é uma função pose(t) (t em segundos) que aqui vira quadros-chave já enxutos, na convenção do
Blockbench 5: ângulos em graus no espaço do modelo.

Parado o modelo é reto. Aqui o corpo é guiado como o de uma serpente: cada gomo tem uma direção no espaço (`sobe`: graus que a ponta da
frente aponta para cima; `vira`: graus para a esquerda dele; `rola`), e as juntas saem da diferença entre um gomo e o vizinho. As ondas
correm da cabeça para a cauda. NAJA é a pose da imagem de referência: pescoço erguido em S, corpo enrolado no chão e cauda no ar.

`fly` é tocada pela distância percorrida (PASSADA, em unidades do modelo por volta), não pelo relógio: a onda anda para trás no corpo à
mesma velocidade em que ele anda para a frente. Os tempos dos golpes e habilidades são os do MonochromaticEntity (20 ticks = 1 s).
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
def bracos_calmos(p, t, dur, w=1.0):
    """Os antebraços na horizontal, à frente do peito erguido, como na imagem; as mãos respiram."""
    for k, d in (("_e", 0), ("_d", .5)):
        a = 2 * math.pi * (t / dur * 2 + d); p.braco(k, w * (-50 + 4 * math.sin(a)), w * (9 + 2 * math.cos(a)), w * (-2 + 5 * math.sin(a + 1)), w * (-20 + 6 * math.sin(a + 2))); p.dedos(k, w * (12 + 6 * math.sin(a + 2.6)), w * 3 * math.sin(a))
    return p
def bracos_colados(p, w=1.0, bate=0.0):
    """Em voo: dobrados para trás, rente à barriga."""
    for k in ("_e", "_d"): p.braco(k, w * (-52 + bate), w * -5, w * -22, w * -24).dedos(k, w * 14, w * -9)
    return p
def lingua_viva(p, t, quando):
    for a in quando:
        g = morro(t, a, a + .5)
        if g > 0: p.lingua(g * 14 * math.sin((t - a) * 50), g * 9 * math.sin((t - a) * 37), g * 1.6); p.boca(g * 5)
    return p
def respira(c, t, dur, w=1.0):
    """NAJA viva: o pescoço balança, uma onda lenta corre pelo corpo e a cauda chicoteia devagar."""
    f = t / dur; pesc = np.clip(-S, 0, 5) / 5; atras = np.clip((S - 1) / 23, 0, 1)
    return c.com(w * (pesc * 5 * seno(f - S / 11) + np.where(S == -5, 3 * seno(f + .3), 0) + atras ** 1.6 * 13 * seno(f * 2 - S / 12)), w * (pesc * 7 * seno(f + .1 - S / 16) + np.clip(S / 6, 0, 1) * (3 + 13 * atras) * seno(f - S / 13)))
def base(t, dur): return Pose(respira(NAJA, t, dur))


# ======================================================== animações =======================================================
def idle(t, dur): return lingua_viva(bracos_calmos(base(t, dur), t, dur), t, (1.2, 3.6))


def fly(t, dur):
    """Reto, com a onda da serpente: a cabeça quase parada, o corpo cada vez mais largo."""
    f = t / dur; c = RETA.com(onda(f + .2, 5, 11) + np.where(S == -5, -4, 0), onda(f, 42)); c.vira[0] *= .2; c.rola += onda(f + .25, 8)
    return lingua_viva(bracos_colados(Pose(c), 1, 6 * math.sin(4 * math.pi * f)), t, (1.0,))


def luz(t, dur):
    """Velocidade da luz em três investidas: em cada uma ele recua em S (0,6 s, enquanto o caminho aparece), fura o ar esticado como um saca-rolhas (0,4 s) e freia."""
    k = min(2, int(t / INVESTIDA)); u = t - k * INVESTIDA; arma = linha(u, (0, 0), (.42, 1)) * (1 - solta(u, .56, .64)); vai = solta(u, .56, .66) * (1 - linha(u, (1.0, 0), (1.3, 1)))
    f = t * 1.6; a = np.clip((S + 5) / 9, .1, 1) * 17; mola = NAJA.com(np.clip(-S, 0, 5) * 4, np.clip(S / 5, 0, 1) * 18 * (1 if k % 2 else -1) * seno(S / 7)); helice = RETA.com(a * seno(f - S / 9), a * seno(f + .25 - S / 9), 0); helice.sobe[0] = helice.vira[0] = 0
    p = Pose(respira(NAJA, t, dur, 1).ate(mola, arma).ate(helice, vai)); bracos_colados(p, max(vai, .6 * arma)); bracos_calmos(p, t, dur, 1 - max(vai, .6 * arma)); return p.boca(18 * arma).soma("raiz", 0, 0, 0, 0, 0, 14 * arma - 6 * vai)


def bote(t, dur):
    """Morde: recolhe o pescoço em S de boca aberta, dispara a cabeça para a frente e fecha a boca no alvo (0,45 s)."""
    g, b, v = linha(t, (0, 0), (.28, 1)), solta(t, .30, .45), linha(t, (.55, 0), (dur, 1)); w = b * (1 - v); r = g * (1 - b)
    recuo = NAJA.copia(); recuo.sobe[:6] = (4, 46, 92, 132, 130, 88); golpe = NAJA.copia(); golpe.sobe[:7] = (-78, -58, -18, 22, 60, 84, 48); golpe.sobe[7:9] = (12, 0)
    c = respira(NAJA, t, dur, 1).ate(recuo, r).ate(golpe, w).com(0, np.clip((S - 6) / 18, 0, 1) * 22 * (w - r) * seno(.5 - S / 15)); p = Pose(c); p.boca(46 * linha(t, (.08, 0), (.32, 1)) * (1 - solta(t, .40, .47))).lingua(0, 0, -3.4 * morro(t, .1, .8))
    bracos_calmos(p, t, dur)
    for k in ("_e", "_d"): p.braco(k, -30 * r + 26 * w, 10 * r + 8 * w, 10 * w).dedos(k, -12 * w, 8 * w)
    return p.soma("raiz", 0, 0, 0, 0, -3 * w, 12 * r + 4 * w)


def coroada(t, dur):
    """Cabeçada: ergue a cabeça para um lado e desce a coroa em arco (0,5 s)."""
    g, b, v = linha(t, (0, 0), (.34, 1)), solta(t, .36, .52), linha(t, (.62, 0), (dur, 1)); r, w = g * (1 - b), b * (1 - v)
    alto = NAJA.copia(); alto.sobe[:7] = (42, 78, 98, 108, 104, 92, 56); alto.vira[:6] += (26, 24, 18, 12, 6, 0); alto.rola[:4] = (-18, -12, -6, 0)
    baixo = NAJA.copia(); baixo.sobe[:7] = (-74, -52, -18, 22, 56, 74, 48); baixo.vira[:6] += (-14, -14, -10, -6, -2, 0); baixo.rola[:3] = (10, 6, 0)
    c = respira(NAJA, t, dur, 1).ate(alto, r).ate(baixo, w).com(np.clip((S - 14) / 10, 0, 1) * 24 * (r - w)); p = Pose(c); bracos_calmos(p, t, dur)
    for k in ("_e", "_d"): p.braco(k, 34 * r - 14 * w, 14 * r, 16 * r)
    return p.boca(12 * r).soma("raiz", 0, 0, 0, 0, 4 * r, 7 * r + 6 * w)


def rabada(t, dur):
    """Chicotada: a cauda recolhe para a direita e varre a frente dele de um lado ao outro (0,65 s)."""
    g, b, v = linha(t, (0, 0), (.42, 1)), solta(t, .44, .82), linha(t, (.9, 0), (dur, 1)); q = np.clip((S - 2) / 10, 0, 1); atraso = lambda a, d: np.array([solta(t, a + d * max(0, s - 4) / 20, a + d * max(0, s - 4) / 20 + .34) for s in S])
    leva = NAJA.copia(); leva.sobe[6:] = np.interp(S[6:], (1, 4, 10, 24), (44, 4, -6, -16)); leva.vira[6:] = np.interp(S[6:], (1, 4, 9, 14, 24), (-6, 16, 62, 96, 116))
    varre = NAJA.copia(); varre.sobe[6:] = np.interp(S[6:], (1, 4, 10, 17, 24), (44, 4, -2, -5, -3)); varre.vira[6:] = np.interp(S[6:], (1, 4, 8, 13, 18, 24), (-14, -62, -122, -196, -258, -300))
    w = atraso(.44, .16); c = respira(NAJA, t, dur, 1).ate(leva, g * np.clip((S + 2) / 4, 0, 1)).ate(varre, w * np.clip((S + 2) / 4, 0, 1) * (t > .4)); c = c.ate(NAJA, v); c.vira[:6] += np.array((18, 14, 10, 6, 3, 0)) * (g * (1 - b) - b * (1 - v)); p = Pose(c); bracos_calmos(p, t, dur)
    for k, s in (("_e", 1), ("_d", -1)): p.braco(k, 10 * morro(t, .3, 1.1), 16 * morro(t, .2, 1.1))
    return p.boca(10 * morro(t, .4, 1.1)).soma("raiz", 0, 0, 0, 0, 3 * morro(t, .3, 1.0), 0)


def raio(t, dur):
    """Raio cromático: junta as mãos no peito, empurra as duas para a frente (1 s) e segura o raio até 5 s, com o corpo tremendo do coice."""
    j, e, v = linha(t, (0, 0), (.7, 1)), solta(t, .78, 1.0), linha(t, (5.02, 0), (dur, 1)); w = e * (1 - v); c = NAJA.copia(); c.sobe[:8] = (-6, 20, 60, 102, 118, 96, 56, 18); apoio = NAJA.copia(); apoio.sobe[:8] = (-8, 14, 44, 82, 98, 80, 46, 12)
    c = respira(NAJA, t, dur, 1).ate(c, j * (1 - e)).ate(apoio, w); treme_ = w * .8 * treme(t, 5); c = c.com(np.clip((S - 10) / 14, 0, 1) * w * 14 * seno(t * 1.4 - S / 9) + treme_ * (S < 1), np.clip(S / 12, 0, 1) * w * 9 * seno(t * 1.1 - S / 10)); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(j * (1 - v), w))
    for k, d in (("_e", 0), ("_d", 2)):
        q = j * (1 - e); p.braco(k, -98 * q - 16 * w + treme_, 4 * q + 5 * w, 20 * q - 58 * w, -12 * q + 6 * w, 14 * q).dedos(k, 26 * q - 22 * w + treme(t, 6, d) * 2 * w, 14 * w)
    return p.boca(20 * w + 3 * treme_).soma("raiz", 0, 0, 0, 0, 0, 5 * w + treme_ * .5)


def sol(t, dur):
    """Explosão solar: enrola-se inteiro numa bola que encolhe e treme, e se abre de uma vez aos 2 s."""
    e, ab, v = linha(t, (0, 0), (1.2, 1)), solta(t, 1.92, 2.08), linha(t, (2.14, 0), (dur, 1)); r = e * (1 - ab); w = ab * (1 - v)
    bola = Serpente(np.interp(S, (-5, -1, 0, 24), (-14, -4, 0, -6)), np.interp(S, (-5, 0, 24), (-205, 0, 640))); aberto = NAJA.copia(); aberto.sobe[:8] = (34, 60, 82, 98, 102, 92, 40, 0); aberto.sobe[8:] = np.interp(S[8:], (3, 24), (-6, -34)); aberto.vira[6:] = 26 * seno(S[6:] / 9)
    f = np.array([suave(e * 1.35 - .35 * abs(s) / 24) for s in S]); b2 = np.array([solta(t, 1.92 + .06 * abs(s) / 24, 2.1 + .1 * abs(s) / 24) for s in S]); vi = np.array([suave((t - 2.14) / (dur - 2.14))] * len(S))
    c = respira(NAJA, t, dur, 1).ate(bola, f).ate(aberto, b2).ate(respira(NAJA, t, dur, 1), vi); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(r, w))
    for k in ("_e", "_d"): p.braco(k, -40 * r + 14 * w, -4 * r + 62 * w, 50 * r + 6 * w, -20 * r).dedos(k, 26 * r - 24 * w, 16 * w)
    q = 1.4 * r * linha(t, (1.1, 0), (1.9, 1)); p.boca(34 * w); p.escala["raiz"] = 1 - .1 * linha(t, (.9, 0), (1.88, 1)) * (1 - ab) + .06 * morro(t, 1.94, 2.24); return p.soma("raiz", 0, -70 * linha(t, (0, 0), (1.92, 1)) * (1 - ab), 0, q * treme(t, 7), 13 * r + 5 * w, q * treme(t, 6, 2))


def salto(t, dur):
    """Teleporte: vira um redemoinho que some no buraco branco aos 0,5 s, e sai dele se desenrolando."""
    q = linha(t, (0, 0), (.46, 1)) if t < .5 else 1 - solta(t, .54, .96); g = 420 * (q if t < .5 else -q); funil = Serpente(np.interp(S, (-5, 24), (-20, -14)), np.interp(S, (-5, 0, 24), (-70, 0, 560)))
    p = Pose(respira(NAJA, t, dur, 1).ate(funil, q)); bracos_calmos(p, t, dur, 1 - q); bracos_colados(p, q); p.escala["raiz"] = max(.03, 1 - .97 * q ** 2.4); return p.soma("raiz", 0, g, 0, 0, 12 * q, 0)


def escudo(t, dur):
    """Escudo térmico: o corpo dá uma volta e meia em torno de si, como uma muralha, e ele se ergue de braços cruzados quando o escudo acende (1 s)."""
    e, a, v = linha(t, (0, 0), (.85, 1)), solta(t, .9, 1.06), linha(t, (1.3, 0), (dur, 1)); f = np.array([suave(e * 1.3 - .3 * max(0, s) / 24) for s in S]); w = a * (1 - v)
    anel = NAJA.copia(); anel.sobe[6:] = np.interp(S[6:], (1, 2, 3, 24), (52, 14, 0, -7)); anel.vira[6:] = np.interp(S[6:], (1, 3, 5, 24), (0, 30, 82, 545)); c = respira(NAJA, t, dur, 1).ate(anel, f * (1 - v)); c.sobe[:6] += np.array((14, 14, 8, -4, -10, 0)) * (w - .8 * morro(t, .5, 1.0)); p = Pose(c); bracos_calmos(p, t, dur, 1 - e * (1 - v))
    for k in ("_e", "_d"): q = e * (1 - v); p.braco(k, -78 * q + 30 * w, -3 * q + 34 * w, 46 * q - 26 * w, -10 * q, 26 * q * (1 - a)).dedos(k, 10 * q - 24 * w, 12 * w)
    return p.boca(18 * w).soma("raiz", 0, 0, 0, 0, 4 * w)


def meteoro(t, dur):
    """Meteoro estelar: ergue-se inteiro para o céu numa espiral, de braços abertos, e aos 4 s derruba tudo para a frente."""
    s_, b, v = linha(t, (0, 0), (1.4, 1)), solta(t, 3.82, 4.02), linha(t, (4.12, 0), (dur, 1)); r, w = s_ * (1 - b), b * (1 - v)
    torre = NAJA.copia(); torre.sobe[:] = np.interp(S, (-5, -4, -1, 3, 6, 8, 11, 24), (62, 72, 86, 82, 52, 20, 0, -6)); torre.vira[6:] = np.interp(S[6:], (1, 8, 11, 24), (0, 24, 60, 330)); joga = NAJA.copia(); joga.sobe[:8] = (-40, -20, 14, 56, 84, 80, 48, 14)
    c = respira(NAJA, t, dur, 1).ate(torre, r).ate(joga, w).com(r * 4 * seno(t * .8 - S / 10), r * np.clip((5 - S) / 8, 0, 1) * 12 * seno(t * .5 - S / 12)); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(r, w))
    for k, d in (("_e", 0), ("_d", 1.4)): p.braco(k, 62 * r - 10 * w + r * 4 * math.sin(t * 3 + d), 30 * r + 8 * w, 26 * r + 6 * w, 16 * r - 22 * w).dedos(k, (-18 + 8 * math.sin(t * 4 + d)) * r + 16 * w, 14 * r)
    return p.boca(24 * r * linha(t, (.9, 0), (1.5, 1)) + 30 * w).soma("raiz", 0, 0, 0, 0, 6 * r, 6 * r - 9 * w)


def olhar(t, dur):
    """Clarão: baixa a cabeça, encolhe o pescoço e, ao 1 s, ergue-se de repente encarando o alvo, com a coroa e os olhos acesos."""
    g, b, v = linha(t, (0, 0), (.8, 1)), solta(t, .88, 1.02), linha(t, (1.36, 0), (dur, 1)); r, w = g * (1 - b), b * (1 - v)
    baixo = NAJA.copia(); baixo.sobe[:7] = (-50, -8, 38, 84, 118, 92, 52); alto = NAJA.copia(); alto.sobe[:7] = (-8, 56, 88, 104, 108, 94, 58); c = respira(NAJA, t, dur, 1).ate(baixo, r).ate(alto, w).com(0, np.clip((S - 6) / 18, 0, 1) * 18 * w * seno(t * 2 - S / 9)); c.sobe[0] += w * .9 * treme(t, 6); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(r, w))
    for k in ("_e", "_d"): p.braco(k, -88 * r - 20 * w, 2 * r + 42 * w, 60 * r - 8 * w, -24 * r).dedos(k, 24 * r - 22 * w, 14 * w)
    return p.boca(28 * w).soma("raiz", 0, 0, 0, 0, -2 * r + 5 * w)


def prisma(t, dur):
    """Prisma vivo: abre os braços e gira o corpo chamando os três espelhos (1,5 s), junta a luz no peito e a empurra (2 s) até os 6 s."""
    c_, j, e, v = linha(t, (0, 0), (.7, 1)), linha(t, (1.3, 0), (1.72, 1)), solta(t, 1.8, 2.0), linha(t, (6.02, 0), (dur, 1)); g = c_ * (1 - j); w = e * (1 - v)
    chama = NAJA.copia(); chama.sobe[:8] = (22, 52, 78, 98, 104, 90, 50, 12); chama.vira[6:] = np.interp(S[6:], (1, 4, 12, 24), (0, 40, 190, 420)); junta = NAJA.copia(); junta.sobe[:8] = (-14, 22, 66, 108, 122, 94, 54, 18); apoio = NAJA.copia(); apoio.sobe[:8] = (-8, 12, 42, 80, 98, 82, 46, 12)
    treme_ = w * .6 * treme(t, 5); c = respira(NAJA, t, dur, 1).ate(chama, g).ate(junta, j * (1 - e)).ate(apoio, w).com(np.clip((S - 8) / 16, 0, 1) * w * 16 * seno(t * 1.2 - S / 9) + treme_ * (S < 1), np.clip(S / 12, 0, 1) * w * 12 * seno(t * .9 - S / 10)); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(g, j * (1 - v), w))
    for k, d in (("_e", 0), ("_d", 1.7)):
        q = j * (1 - e); p.braco(k, 8 * g - 98 * q - 18 * w + treme_, 58 * g + 4 * q - 2 * w + 5 * g * math.sin(t * 6 + d), 26 * g + 20 * q - 60 * w, 14 * g - 12 * q + 8 * w, 14 * q + 9 * w).dedos(k, (-20 + 10 * math.sin(t * 7 + d)) * g + 28 * q - 20 * w, 16 * g + 12 * w)
    return p.boca(16 * g + 18 * w + 3 * treme_).soma("raiz", 0, 0, 0, 0, 5 * g, 5 * w + treme_ * .4)


def graca(t, dur):
    """Graça do Líder: curva a cabeça em reverência (0,7 s), ergue-se inteiro com as mãos ao céu quando os ecos nascem (1,5 s) e segura o gesto."""
    r, b, v = linha(t, (0, 0), (.7, 1)), linha(t, (.8, 0), (1.5, 1)), linha(t, (2.3, 0), (dur, 1)); g, w = r * (1 - b), b * (1 - v)
    curva = NAJA.copia(); curva.sobe[:7] = (-58, -20, 28, 78, 112, 92, 52); ergue = NAJA.copia(); ergue.sobe[:9] = (30, 64, 84, 92, 94, 90, 72, 34, 6); ergue.vira[6:] = np.interp(S[6:], (1, 6, 14, 24), (0, 34, 150, 300))
    c = respira(NAJA, t, dur, 1).ate(curva, g).ate(ergue, w).com(w * np.clip((S - 8) / 16, 0, 1) * 10 * seno(t * .9 - S / 10), w * np.clip((3 - S) / 8, 0, 1) * 8 * seno(t * .7 - S / 12)); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(g, w))
    for k, d in (("_e", 0), ("_d", 1.2)): p.braco(k, -70 * g + 70 * w + 3 * w * math.sin(t * 4 + d), 6 * g + 40 * w, 52 * g + 20 * w, -18 * g + 24 * w, 20 * g).dedos(k, 20 * g - 22 * w, 18 * w)
    return p.boca(14 * w).soma("raiz", 0, 0, 0, 0, 6 * w - 2 * g)


def mundo(t, dur):
    """Mundo monocromático: encolhe-se sugando as cores para o peito (1,1 s) e as solta de braços abertos, com um grito que corre pelo corpo (1,25 s)."""
    g, b, v = linha(t, (0, 0), (1.0, 1)), solta(t, 1.12, 1.27), linha(t, (1.75, 0), (dur, 1)); r, w = g * (1 - b), b * (1 - v)
    suga = NAJA.copia(); suga.sobe[:8] = (-40, 10, 66, 118, 138, 98, 54, 16); suga.vira[6:] = np.interp(S[6:], (1, 5, 14, 24), (-10, 60, 210, 380)); grita = NAJA.copia(); grita.sobe[:8] = (40, 58, 76, 92, 98, 92, 46, 8); grita.sobe[8:] = np.interp(S[8:], (3, 24), (0, -44))
    solto = np.array([solta(t, 1.12 + .004 * max(0, s), 1.34 + .014 * max(0, s)) for s in S]); c = respira(NAJA, t, dur, 1).ate(suga, g * (1 - solto)).ate(grita, solto * (1 - v)).com(w * 3 * treme(t, 7) * (S < 1), w * np.clip(S / 10, 0, 1) * 16 * seno(t * 2.4 - S / 7)); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(r, w))
    for k in ("_e", "_d"): p.braco(k, -92 * r + 6 * w, -6 * r + 66 * w, 62 * r + 4 * w, -26 * r, 24 * r).dedos(k, (24 + 4 * treme(t, 6)) * r - 26 * w, 20 * w)
    return p.boca(42 * w).soma("raiz", 0, 0, 0, .8 * r * treme(t, 6), 7 * w - 2 * r, .8 * r * treme(t, 5, 2))


def meiodia(t, dur):
    """Coroa do Meio-Dia: ergue-se em espiral empurrando o sol para o alto com as duas mãos e, aos 3 s, a coroa acende e ele se abre inteiro."""
    s_, b, v = linha(t, (0, 0), (2.7, 1)), solta(t, 2.95, 3.12), linha(t, (3.4, 0), (dur, 1)); r, w = s_ * (1 - b), b * (1 - v)
    torre = NAJA.copia(); torre.sobe[:] = np.interp(S, (-5, -4, -1, 3, 7, 9, 12, 24), (50, 70, 86, 88, 58, 20, 0, -6)); torre.vira[6:] = np.interp(S[6:], (1, 9, 12, 24), (0, 40, 84, 380)); abre = NAJA.copia(); abre.sobe[:] = np.interp(S, (-5, -4, -1, 3, 7, 9, 12, 24), (20, 66, 92, 90, 58, 20, 0, -20)); abre.vira[6:] = torre.vira[6:]
    q = r * linha(t, (1.4, 0), (2.9, 1)); c = respira(NAJA, t, dur, 1).ate(torre, r).ate(abre, w).com(r * 4 * seno(t * .8 - S / 10) + q * 1.6 * treme(t, 6) * (S < 4), r * np.clip((6 - S) / 9, 0, 1) * 9 * seno(t * .6 - S / 12)); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(r, w))
    for k, d in (("_e", 0), ("_d", 1.4)): p.braco(k, 96 * r + 20 * w + q * 3 * treme(t, 7, d), 8 * r + 68 * w, 20 * r + 8 * w, 34 * r).dedos(k, -24 * r - 24 * w, 14 * r + 22 * w)
    return p.boca(10 * r + 34 * w).soma("raiz", 0, 0, 0, 0, 7 * max(r, w))


def tonto(t, dur):
    """Atordoado: a cabeça é jogada para trás, cai e balança em círculos rente ao chão, de braços moles, até ele se sacudir e voltar (4,3 s)."""
    j, q, v = morro(t, 0, .7), linha(t, (.3, 0), (1.0, 1)), linha(t, (4.2, 0), (dur, 1)); w = q * (1 - v); tras = NAJA.copia(); tras.sobe[:7] = (70, 92, 108, 118, 112, 94, 54); mole = NAJA.copia(); mole.sobe[:7] = (-34, -52, -36, 4, 50, 78, 46); f = t * .55
    c = respira(NAJA, t, dur, 1).ate(tras, j).ate(mole, w).com(w * np.clip(-S, 0, 5) / 5 * 13 * seno(f - S / 20), w * (np.clip(-S, 0, 5) / 5 * 26 * seno(f + .25 - S / 20) + np.clip((S - 4) / 20, 0, 1) * 9 * seno(t * .35 - S / 12))); c.rola[:6] += w * np.array((16, 12, 8, 5, 2, 0)) * math.sin(2 * math.pi * (f + .1)); c.vira[:3] += np.array((14, 9, 4)) * morro(t, 4.15, 4.9) * math.sin((t - 4.15) * 26); p = Pose(c); bracos_calmos(p, t, dur, 1 - max(j, w))
    for k, d in (("_e", 0), ("_d", 1.1)): p.braco(k, 24 * j - 14 * w + w * 7 * math.sin(t * 2.6 + d), 40 * j + 6 * w, 18 * j - 34 * w, 20 * j - 40 * w).dedos(k, -18 * j + 20 * w, 8 * j)
    return p.boca(26 * j + 13 * w).lingua(-8 * w, 16 * w * math.sin(t * 3), 1.2 * w).soma("raiz", 0, 0, 0, 0, 3 * j)


def despertar(t, dur):
    """Sai da estátua: do tamanho dela e na mesma pose, estremece (0,8 s), cresce girando em espiral até o tamanho de verdade (2,7 s), grita e se assenta."""
    g, h, v = linha(t, (.7, 0), (2.7, 1)), linha(t, (.6, 0), (1.1, 1)) * (1 - linha(t, (2.1, 0), (2.9, 1))), linha(t, (3.5, 0), (dur, 1)); w = linha(t, (2.6, 0), (3.0, 1)) * (1 - v); viva = linha(t, (.6, 0), (1.4, 1)); b = morro(t, 0, .9)
    grita = NAJA.copia(); grita.sobe[:8] = (44, 66, 84, 98, 100, 92, 50, 14); sobe_ = NAJA.copia(); sobe_.sobe[:9] = (58, 74, 84, 90, 92, 88, 70, 40, 12); f = t * 1.3
    c = NAJA.ate(respira(NAJA, t, dur, 1), viva).ate(sobe_, .8 * h).com(h * np.clip((S + 5) / 12, .1, 1) * 9 * seno(f - S / 9), h * np.clip((S + 5) / 10, .2, 1) * 20 * seno(f + .25 - S / 9)).ate(grita, w); c.sobe[0] += w * 1.4 * treme(t, 7); p = Pose(c); bracos_calmos(p, t * viva, dur, 1 - max(.9 * h, w)); bracos_colados(p, .9 * h)
    for k in ("_e", "_d"): p.braco(k, 10 * w, 56 * w, 12 * w).dedos(k, -24 * w, 18 * w)
    p.escala["raiz"] = MINIATURA + (1 - MINIATURA) * g ** 1.6; return p.boca(38 * w).soma("raiz", 0, 720 * (1 - linha(t, (.7, 0), (2.8, 1))) if t > .7 else 0, 0, .1 * b * treme(t, 9), 1.67 * (1 - g) + 6 * h + 5 * w, .1 * b * treme(t, 8, 2))


def morte(t, dur):
    """Apaga: arqueia-se num espasmo, o pescoço cede, o corpo inteiro amolece da cabeça à cauda e assenta no chão."""
    e = linha(t, (0, 0), (.5, 1)) * (1 - linha(t, (1.6, 0), (2.4, 1))); arco = NAJA.copia(); arco.sobe[:8] = (58, 82, 104, 118, 116, 96, 56, 18); arco.sobe[8:] += np.interp(S[8:], (3, 24), (0, -40))
    chao = Serpente(np.zeros(len(S)), np.interp(S, (-5, -2, 0, 3, 8, 13, 18, 24), (34, 22, 0, -24, 34, 46, -40, 30))); f = np.array([suave((t - 1.8 - .045 * (s + 5)) / 1.5) for s in S]); treme_ = 1 - linha(t, (1.8, 0), (3.6, 1))
    c = respira(NAJA, t, dur, 1).ate(arco, e).ate(chao, f).com(treme_ * e * 5 * seno(t * 3.1 - S / 5), treme_ * e * 8 * seno(t * 2.3 - S / 6)); q = float(f[3]); c.rola += np.interp(S, (-5, 0, 24), (-26, -10, 0)) * f; p = Pose(c); bracos_calmos(p, t, 4, 1 - max(e, q))
    for k, l in (("_e", 1), ("_d", .7)): p.braco(k, 20 * e - 24 * q, 26 * e + 40 * q * l, 20 * e + 10 * q, 20 * e - 4 * q).dedos(k, -20 * e + 14 * q, 10 * e)
    return p.boca(36 * e + 14 * q).lingua(-10 * q, 14 * q)


# (nome, duração, modo, função); os que não encostam no chão sozinhos dizem a que altura fica o ponto mais baixo
LISTA = (("idle", 6.0, "loop", idle), ("fly", 2.0, "loop", fly), ("luz", 4.5, "once", luz), ("bote", 1.0, "once", bote), ("coroada", 1.1, "once", coroada), ("rabada", 1.4, "once", rabada), ("raio", 5.5, "once", raio), ("sol", 2.5, "once", sol),
         ("salto", 1.0, "once", salto), ("escudo", 1.75, "once", escudo), ("meteoro", 4.5, "once", meteoro), ("olhar", 1.75, "once", olhar), ("despertar", 4.5, "once", despertar), ("prisma", 6.5, "once", prisma), ("graca", 3.0, "once", graca), ("mundo", 2.5, "once", mundo),
         ("meiodia", 4.0, "once", meiodia), ("tonto", 5.0, "once", tonto), ("morte", 5.0, "hold", morte))
F = {n: (f, d) for n, d, _, f in LISTA}
PASSADA = dict(fly=14 * 10 * .86)      # uma volta da onda: 14 gomos, um pouco menos por serem curvos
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
