"""
Mogger: ossos e caixas. Uma unidade do modelo é um pixel da imagem de referência (referencia.jpg), onde a cabeça tem 12 deles de largura (e 13, mais baixos, de altura e de fundo); `px(...)` leva pontos
das vistas de frente, de trás e de lado (que mostra o lado esquerdo dele) para cá. Frente = -z, o lado direito dele é +x, a ponta da cauda fica em y = 0.
As peças em par são medidas no lado esquerdo, o que a imagem mostra melhor, e espelhadas. As pedrinhas soltas em volta da cauda são partículas no jogo.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); PIXEL = 38.7 / 4; ESCALA = .5 / 12          # pixels da imagem por unidade; blocos por unidade (a cabeça tem meio bloco)
VISTAS = dict(frente=(210.0, -1), tras=(802.0, 1), lado=(495.5, 1)); CHAO = 566.0


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def projeta(vista, P):
    """Onde um ponto do modelo aparece na imagem."""
    P = np.asarray(P, float); x0, s = VISTAS[vista]; return np.stack([x0 + s * PIXEL * (P[..., 2] if vista == "lado" else P[..., 0]), CHAO - PIXEL * P[..., 1]], -1)

# --- a asa, desenhada aberta num plano (para fora do ombro, para cima) e depois girada para trás ---
VARRE = 22.0; RAIZ = np.array([4.0, 19.6, 3.2]); K = 1 / math.cos(math.radians(VARRE))
COTOVELO = np.array([(10.54 - 4) * K, 26.07 - 19.6]); BASE_UMERO = np.array([(7.75 - 4) * K, 19.8 - 19.6])
def quadro(origem, graus): """origem, para fora e para baixo de um painel inclinado `graus`"""; a = math.radians(graus); return origem, np.array([math.cos(a), -math.sin(a)]), np.array([-math.sin(a), -math.cos(a)])
FORA = quadro(COTOVELO, 9.3); DENTRO = quadro(COTOVELO, -23.4)
# painel, de u0 a u1 (para fora), de v0 a v1 (para baixo), grossura
ASA = dict(antebraco=("mao", FORA, -.35, 7.7, 0, 2.1, 2), pena1=("mao", FORA, .4, 9.7, 1.1, 2.3, .98), pena2=("mao", FORA, .4, 10.8, 2.3, 4.4, 1), pena3=("mao", FORA, 1.1, 6.7, 4.4, 5.6, .98), pena4=("mao", FORA, 3.2, 7.7, 5.6, 7.6, 1),
           dentro0=("umero", DENTRO, -2.9, -1.7, 2.0, 9.4, .74), dentro1=("umero", DENTRO, -4.7, -2.9, 3.3, 10.4, .8), dentro2=("umero", DENTRO, -6.1, -4.7, 4.2, 8.4, .74), dentro3=("umero", DENTRO, -7.2, -6.1, 5.0, 7.4, .8), dentro4=("umero", DENTRO, -8.3, -7.2, 5.3, 6.4, .74))
DEDO = (FORA, (1.35, 2.0), (5.7, 5.9))          # a nervura clara que atravessa o painel de fora
OSSOS = dict(tronco=(None, (0, 16.3, .4)), cabeca=("tronco", (0, 20.9, .2)), cauda1=("tronco", (0, 11.7, .45)), cauda2=("cauda1", (-.1, 7.9, .48)), cauda3=("cauda2", (-.5, 4.6, .8)), cauda4=("cauda3", (-1.5, 2.2, 1.1)))


class Modelo:
    def __init__(self):
        self.nome = "mogger"; self.escala = ESCALA; self.ossos, self.cubos = [], []
        for o, (pai, p) in OSSOS.items(): self.osso(o, pai, p)
        c = self.caixa
        c("cabeca", "cabeca", (12, 12, 12), (0, 26.75, 0), tex=(12, 13, 13)); c("tronco", "tronco", (9.3, 10, 8.07), (0, 16.3, .43), tex=(9, 10, 8))
        c("cauda1", "cauda1", (7, 4.8, 6), (0, 10.07, .47), tex=(7, 5, 6)); c("cauda2", "cauda2", (4.9, 4.0, 3.95), (-.2, 6.9, .48), tex=(5, 4, 4)); c("cauda2", "cauda2b", (3, 1.2, 3.5), (.64, 4.6, .48), tex=(3, 1, 4))
        c("cauda3", "cauda3", (3.8, 3.4, 2.9), (-.62, 3.6, .87), tex=(4, 3, 3)); c("cauda4", "cauda4", (1.95, 2.9, 1.9), (-1.45, 1.45, 1.1), tex=(2, 3, 2))
        self.osso("bloco", None, (0, 45.5, 0))          # sem caixa: é onde o jogo desenha o bloco de gelo que ele junta sobre a cabeça
        for l, s in (("_e", -1), ("_d", 1)):
            self.osso("palpebra" + l, "cabeca", (3.0 * s, 26.75, -5.6)); c("palpebra" + l, "palpebra" + l, (2, 2.8, .6), (4.0 * s - s, 26.76, -5.6), lado=s, tex=(2, 3, 1))          # guardada dentro da cabeça; fecha ao vir .4 para a frente
            m = np.array([s, 1, 1]); up = rot(37, 0, -24 * s)
            self.osso("orelha" + l, "cabeca", np.array([3.8, 32.4, -.6]) * m)
            base = np.array([3.8, 32.75, -.45]) * m; q = base + up @ (0, 1.6, 0); c("orelha" + l, "orelha" + l, (3, 5.2, 2), q, (37, 0, -24 * s), s); c("orelha" + l, "ponta" + l, (2, 4.1, 2), q + up @ (.38 * s, 3.17, 1.5), (37, 0, -24 * s), s)
            self.osso("braco" + l, "tronco", np.array([4.7, 19.2, .1]) * m); eixo = rot(0, 0, 45 * s); c("braco" + l, "braco" + l, (3, 10, 3.9), np.array([7.72, 16.3, -.45]) * m, (0, 0, 45 * s), s, tex=(3, 10, 4))
            R = rot(0, -VARRE * s, 0); no = lambda p, z=0.0: RAIZ * m + R @ np.array([p[0] * s, p[1], z])
            self.osso("asa" + l, "tronco", RAIZ * m); self.osso("umero" + l, "asa" + l, no(BASE_UMERO)); self.osso("mao" + l, "umero" + l, no(COTOVELO + (-.6, -.7)))
            c("asa" + l, "ombro" + l, (4.4, 2.35, 2.05), no((1.55, .25)), euler(R @ rot(0, 0, -2 * s)), s, tex=(4, 2, 2))
            d = BASE_UMERO - COTOVELO; g = math.degrees(math.atan2(d[0], -d[1])); comp = np.linalg.norm(d); meio = (BASE_UMERO + COTOVELO) / 2 + np.array([.5, -.45]); c("umero" + l, "umero" + l, (1.96, comp + 1.1, 1.8), no(meio), euler(R @ rot(0, 0, g * s)), s, tex=(2, 7, 2))
            for n, (o, (org, u, v), u0, u1, v0, v1, e) in ASA.items():
                a = math.degrees(math.atan2(u[1], u[0])); c(o + l, n + l, (u1 - u0, v1 - v0, e), no(org + u * (u0 + u1) / 2 + v * (v0 + v1) / 2), euler(R @ rot(0, 0, a * s)), s, tex=(round(u1 - u0), round(v1 - v0), 2 if e == 2 else 1))
            (org, u, v), a, b = DEDO; a, b = (org + u * k[0] + v * k[1] for k in (a, b)); g = math.degrees(math.atan2((b - a)[0], -(b - a)[1])); c("mao" + l, "dedo" + l, (1, np.linalg.norm(b - a), 1.2), no((a + b) / 2), euler(R @ rot(0, 0, g * s)), s, tex=(1, 5, 1))
        for l, s in (("_e", -1), ("_d", 1)): self.osso("bola" + l, "braco" + l, np.array([11.8, 12.2, -.45]) * np.array([s, 1, 1]))          # a mão, onde o jogo desenha a bola de neve
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def caixa(self, osso, nome, tam, c, r=(0, 0, 0), lado=0, tex=None): self.cubos.append(dict(osso=osso, nome=nome, c=np.array(c, float), tam=np.array(tam, float), tex=tex or tuple(max(1, round(v)) for v in tam), rot=tuple(float(k) for k in r), lado=lado))


def cantos(c): return c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T
if __name__ == "__main__":
    m = Modelo(); P = np.concatenate([cantos(c) for c in m.cubos]); print(len(m.cubos), "cubos", len(m.ossos), "ossos; blocos: de", (P.min(0) * ESCALA).round(2), "a", (P.max(0) * ESCALA).round(2))
