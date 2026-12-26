"""
Sukito: ossos e peças. Uma unidade do modelo é um texel da imagem de referência (referencia.png); `projeta(...)` leva pontos do modelo para as quatro vistas
dela. Frente = -z, o lado direito dele é +x, a sola fica em y = 0. As peças em par são medidas no lado esquerdo e espelhadas.
Quase tudo é cubo; o meio do copo, que afunila, e o começo dos braços, cortado rente ao copo, são malhas de oito cantos.
O copo tem três partes: o vidro (transparente, com o rosto e o rótulo impressos), o suco (que o jogo desenha com o nível e o balanço dele) e a tampa.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); PIXEL = 7.15; ALTURA = 75.3; ESCALA = 2.5 / ALTURA          # pixels da imagem por unidade; blocos por unidade (2,5 blocos com o canudo)
VISTAS = dict(frente=(179.5, (-1, 0, 0)), dir=(424.0, (0, 0, -1)), tras=(671.0, (1, 0, 0)), esq=(920.5, (0, 0, 1))); CHAO = 650.0
FACES = ("north", "south", "west", "east", "up", "down")
# os quatro cantos de cada face vista de fora: de cima à esquerda, no sentido do relógio
CANTOS = dict(north=((1, 1, -1), (-1, 1, -1), (-1, -1, -1), (1, -1, -1)), south=((-1, 1, 1), (1, 1, 1), (1, -1, 1), (-1, -1, 1)), east=((1, 1, 1), (1, 1, -1), (1, -1, -1), (1, -1, 1)),
              west=((-1, 1, -1), (-1, 1, 1), (-1, -1, 1), (-1, -1, -1)), up=((-1, 1, -1), (1, 1, -1), (1, 1, 1), (-1, 1, 1)), down=((-1, -1, 1), (1, -1, 1), (1, -1, -1), (-1, -1, -1)))


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def projeta(vista, P):
    """Onde um ponto do modelo aparece na imagem."""
    x0, d = VISTAS[vista]; P = np.asarray(P, float); return np.stack([x0 + PIXEL * (P @ np.array(d, float)), CHAO - PIXEL * P[..., 1]], -1)

# meia largura (x) e meia fundura (z) do copo e do suco em cada altura; o jogo monta o suco por esta mesma tabela
COPO = ((19.2, 7.65, 7.2), (23.05, 7.65, 7.2), (23.05, 9.0, 8.35), (39.1, 9.9, 9.0), (39.1, 11.4, 10.2), (51.6, 11.4, 10.2))
SUCO = ((19.3, 5.75, 5.35), (23.15, 5.75, 5.35), (23.15, 7.15, 6.4), (39.2, 8.0, 7.1), (39.2, 9.5, 8.25), (49.3, 9.5, 8.25))
# o braço esquerdo: a linha do meio desce do ombro para fora; `s` é a distância ao longo dela
G_BRACO = 35.5; EIXO = np.array([-math.sin(math.radians(G_BRACO)), -math.cos(math.radians(G_BRACO)), 0]); TOPO = np.array([-7.98, 34.44, 0.0]); no_braco = lambda s: TOPO + EIXO * s
# o canudo: por onde ele fura a tampa, a dobra e a inclinação de cada trecho
FURO = np.array([-3.35, 56.3, 0.0]); G1, G2 = 22.4, 71.0; DOBRA = FURO + rot(0, 0, G1) @ (0, 12.6, 0); RODELA = np.array([14.0, 53.95, 0.0]); TEXEL = 17.3 / 17
OSSOS = dict(quadril=(None, (0, 14.5, 0)), copo=("quadril", (0, 19.2, 0)), vidro=("copo", (0, 19.2, 0)), suco=("copo", (0, 19.2, 0)), rodela=("copo", (11.4, 51.5, 0)), tampa=("copo", (0, 51.4, 0)), canudo=("tampa", FURO), canudo2=("canudo", DOBRA))


class Modelo:
    def __init__(self):
        self.nome = "sukito"; self.escala = ESCALA; self.ossos, self.pecas = [], []; c = self.caixa
        for o, (pai, p) in OSSOS.items(): self.osso(o, pai, p)
        self.osso("gelo", None, (0, 60, 0))          # sem peça: é onde o jogo desenha o cubo de gelo que ele pesca e arremessa
        c("quadril", "quadril", (17.78, 6.1, 14.4), (0, 14.55, 0), tex=(18, 6, 14)); c("quadril", "cinto", (15.4, 2.0, 14.72), (0, 18.3, 0), tex=(16, 2, 14))
        t = dict(baixo=(16, 4, 14), meio=(20, 16, 18), cima=(24, 12, 20)); q = dict(baixo=(12, 4, 11), meio=(16, 16, 14), cima=(19, 10, 17))
        for i, n in enumerate(("baixo", "meio", "cima")): self.prisma("suco", "suco_" + n, SUCO[2 * i], SUCO[2 * i + 1], q[n]); self.prisma("vidro", "vidro_" + n, COPO[2 * i], COPO[2 * i + 1], t[n])
        c("tampa", "aba", (26, 4, 23.8), (0, 53.4, 0), tex=(26, 4, 24)); c("tampa", "disco", (18.8, 1.3, 17.6), (0, 55.7, 0), tex=(19, 1, 18))
        R = rot(0, 0, G1); c("canudo", "canudo", (4.5, 34, 4.5), FURO + R @ (0, -4, 0), (0, 0, G1), tex=(4, 34, 4))
        R = rot(0, 0, G2); c("canudo2", "canudo2", (4.2, 15.3, 4.2), DOBRA + R @ (0, 6.9, 0), (0, 0, G2), tex=(4, 15, 4))
        u = TEXEL; r = lambda n, tam, d=(0, 0), g=0: c("rodela", n, tam, RODELA + (*d, 0), (0, 0, g), tex=(round(tam[0] / u), round(tam[1] / u), 2))
        r("rodela_a", (15 * u, 9 * u, 2.10)); r("rodela_b", (9 * u, 15 * u, 1.96)); r("rodela_c", (17.7, 4.1, 1.82), g=45); r("rodela_d", (17.7, 4.1, 1.68), g=-45)
        for n, tam, d in (("cima", (9 * u, 1.3, 1.90), (0, 1)), ("baixo", (9 * u, 1.3, 1.90), (0, -1)), ("fora", (1.3, 9 * u, 1.90), (1, 0)), ("dentro", (1.3, 9 * u, 1.90), (-1, 0))): r("casca_" + n, tam, (d[0] * 8.0, d[1] * 8.0))
        for l, s in (("_e", -1), ("_d", 1)):
            m = np.array([s, 1, 1]); w = np.array([-s, 1, 1]); g = -s * G_BRACO * -1          # as medidas acima são do lado -x
            self.osso("palpebra" + l, "vidro", (4.0 * s, 47.2, -9.7)); c("palpebra" + l, "palpebra" + l, (3.9, 3.9, .3), (4.0 * s, 45.25, -9.7), lado=s, tex=(4, 4, 1))          # guardada atrás do olho; fecha passando para a frente do vidro
            self.osso("perna" + l, "quadril", (6.0 * s, 12.0, 0)); self.osso("pe" + l, "perna" + l, (6.0 * s, 3.6, .2))
            c("perna" + l, "perna" + l, (5.6, 8.9, 5.8), (6.0 * s, 8.0, .2), lado=s, tex=(6, 9, 6)); c("pe" + l, "sapato" + l, (6.1, 4.0, 9.3), (6.05 * s, 2.0, -1.55), lado=s, tex=(6, 4, 9)); c("pe" + l, "bico" + l, (5.96, 2.2, 3.4), (6.05 * s, 4.7, -4.42), lado=s, tex=(6, 2, 3))
            om = no_braco(2.4) * w; co = no_braco(10.9) * w; g = s * G_BRACO; self.osso("braco" + l, "copo", om); self.osso("antebraco" + l, "braco" + l, co)
            R = rot(0, 0, g); V = {}          # o braço de cima, com a ponta cortada em pé, dentro do vidro
            for x, y, z in CANTOS["north"] + CANTOS["south"]:
                p = np.array([2.85 * x, 0, 3.0 * z]); a = (no_braco(11.2) * w + R @ p) if y < 0 else None
                if y > 0: q0 = no_braco(0) * w + R @ p; alvo = (8.6 if x * s > 0 else 8.3) * s; k = (alvo - q0[0]) / (EIXO[0] * -s); a = q0 + EIXO * w * max(0.0, k)
                V[x, y, z] = a
            self.malha("braco" + l, "manga" + l, V, (6, 9, 6), s)
            c("antebraco" + l, "antebraco" + l, (5.52, 9.0, 5.82), no_braco(15.2) * w, (0, 0, g), s, (6, 9, 6)); c("antebraco" + l, "punho" + l, (7.0, 2.2, 7.0), no_braco(20.45) * w, (0, 0, g), s, (7, 2, 7)); c("antebraco" + l, "mao" + l, (5.7, 3.5, 6.2), no_braco(22.9) * w, (0, 0, g), s, (6, 3, 6))
            self.osso("palma" + l, "antebraco" + l, no_braco(23.5) * w)          # sem peça: o centro da mão
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def caixa(self, osso, nome, tam, c, r=(0, 0, 0), lado=0, tex=None):
        c, tam = np.array(c, float), np.array(tam, float); R = rot(*r); self.pecas.append(dict(osso=osso, nome=nome, c=c, tam=tam, tex=tex, rot=tuple(float(k) for k in r), lado=lado, V={k: c + R @ (np.array(k) * tam / 2) for f in ("north", "south") for k in CANTOS[f]}))
    def malha(self, osso, nome, V, tex, lado=0):
        P = np.array(list(V.values())); self.pecas.append(dict(osso=osso, nome=nome, c=(P.min(0) + P.max(0)) / 2, tam=P.max(0) - P.min(0), tex=tex, rot=None, lado=lado, V=V))
    def prisma(self, osso, nome, a, b, tex):
        if a[1:] == b[1:]: return self.caixa(osso, nome, (2 * a[1], b[0] - a[0], 2 * a[2]), (0, (a[0] + b[0]) / 2, 0), tex=tex)
        self.malha(osso, nome, {(x, y, z): np.array([x * (b if y > 0 else a)[1], (b if y > 0 else a)[0], z * (b if y > 0 else a)[2]]) for f in ("north", "south") for x, y, z in CANTOS[f]}, tex)


def quina(c, f): return np.array([c["V"][k] for k in CANTOS[f]])
def normal(Q): n = np.cross(Q[3] - Q[0], Q[1] - Q[0]) + np.cross(Q[1] - Q[2], Q[3] - Q[2]); return n / np.linalg.norm(n)
def ponto(Q, u, v):
    """Ponto da face: u da esquerda para a direita, v de cima para baixo."""
    u, v = np.asarray(u, float)[..., None], np.asarray(v, float)[..., None]; return (Q[0] * (1 - u) + Q[1] * u) * (1 - v) + (Q[3] * (1 - u) + Q[2] * u) * v
if __name__ == "__main__":
    m = Modelo(); P = np.concatenate([list(c["V"].values()) for c in m.pecas]); print(len(m.pecas), "peças", len(m.ossos), "ossos; blocos: de", (P.min(0) * ESCALA).round(2), "a", (P.max(0) * ESCALA).round(2))
    for c in m.pecas:
        for f in FACES:
            Q = quina(c, f)
            if (Q.mean(0) - np.mean(list(c["V"].values()), 0)) @ normal(Q) <= 0: print("virada:", c["nome"], f)
