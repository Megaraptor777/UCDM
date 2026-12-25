"""
Killer Kazuo e Berinkong: ossos e caixas. As medidas vêm de ajuste.py (*_medidas.json), em pixels da imagem de referência; aqui viram unidades do
modelo (U pixels cada), com o chão em y = 0. Frente = -z; o lado direito dele é +x; um giro em x positivo leva o topo para trás.

O que difere das imagens: a boca abre (o queixo é uma peça), as mãos têm o punho dobrado inteiro e os buracos e pixels soltos delas foram fechados.
"""
import json, math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 15.0; NOMES = ("killer_kazuo", "berinkong")
ALTURA = dict(killer_kazuo=4.54, berinkong=6.0)         # blocos, do chão ao topo da cabeça, apoiado nos punhos


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))


class Modelo:
    """ossos, cubos, cam (as câmeras das três vistas, em unidades) e escala (blocos por unidade)."""
    def __init__(self, nome):
        with open(os.path.join(AQUI, nome + "_medidas.json"), encoding="utf-8") as f: m = json.load(f)
        self.nome = nome; self.cx = {k: list(v) for k, v in m["caixas"].items()}; self.cam = m["cam"]; self.desvio = m["desvio"]; self.ossos, self.cubos = [], []
        self.chao = min((self.q(n) + self.R(n) @ (0, y * self.cx[n][4] / 2, z * self.cx[n][5] / 2))[1] for n in ("mao", "pe") for y in (-1, 1) for z in (-1, 1)); globals()[nome](self)
        topo = max((c["c"] + rot(*c["rot"]) @ (np.array([x, y, z]) * c["tam"] / 2))[1] for c in self.cubos for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)); self.escala = ALTURA[nome] / topo
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def q(self, n): return np.array(self.cx[n][:3], float)
    def R(self, n): return rot(self.cx[n][6], 0, 0)              # nos eixos das medidas (Z para a frente)
    def p(self, x, y, z): """Ponto das medidas -> modelo."""; return np.array([x, y - self.chao, -z], float) / U
    def em(self, n, x=0, y=0, z=0): """Ponto da caixa `n` (de -1 a 1 em cada eixo; z = 1 é a frente) no modelo."""; return self.p(*(self.q(n) + self.R(n) @ (np.array([x, y, z]) * np.array(self.cx[n][3:6]) / 2)))
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, tex, m=None, dois=False, folga=0.0, giro=0, tomba=0, le=None, tipo="pele", dif=(0, 0, 0, 0, 0, 0)):
        """`m`: medidas (padrão: as de mesmo nome); `dif` soma a elas; `folga` encolhe (pixels) para nenhuma face cair no mesmo plano de outra; `dois`: os dois lados."""
        x, y, z, w, h, d, a = np.array(m or self.cx[nome], float) + (*dif, 0); tam = (np.array([w, h, d]) - folga) / U; r = (-a, giro, 0)
        tem = {o["nome"] for o in self.ossos}
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=self.p(x, y, z) * ((s or 1), 1, 1), tam=tam, tex=tex, rot=(r[0], r[1] * (s or 1), tomba * (s or 1)), tipo=tipo, lado=s, desvio=self.desvio.get(le or nome, {})))


def killer_kazuo(m):
    c = m.cx
    m.osso("corpo", None, m.p(0, 25, -178)); m.osso("torax", "corpo", m.p(0, 25, -75)); m.osso("pescoco", "torax", m.p(0, 120, 55)); m.osso("cabeca", "pescoco", m.p(0, 128, 92))
    m.par("orelha", "cabeca", m.p(c["cabeca"][3] / 2 - 4, c["orelha"][1], c["orelha"][2] - 8))
    m.par("braco", "torax", m.p(128, 118, c["ombro"][2] + 2)); m.par("ante", "braco", m.p(150, -84, 66)); m.par("mao", "ante", m.p(153, -168, 72)); m.par("polegar", "mao", m.p(95, -186, 44))
    m.par("coxa", "corpo", m.p(89, 32, -176)); m.par("canela", "coxa", m.p(88, -86, -172)); m.par("pe", "canela", m.p(88, -205, -178))
    m.caixa("corpo", "quadril", (12, 10, 12)); m.caixa("corpo", "barriga", (11, 4, 8), [0, -44, -147, 168, 61, 128, 0]); m.caixa("torax", "barriga2", (11, 4, 5), dif=(0, 0, 0, -3, 0, 0))
    m.caixa("torax", "torax", (15, 15, 12)); m.caixa("torax", "peito", (12, 6, 4), [0, -5, 101.5, 196, 99, 66, 7])
    m.caixa("pescoco", "pescoco", (10, 8, 6), [0, 118, 88, 150, 122, 84, -20.4])
    m.caixa("cabeca", "cabeca", (9, 11, 10)); m.caixa("cabeca", "sobr", (8, 2, 1)); x, y, z, w, h, d, _ = c["focinho"]; t, b = y + h / 2, y - h / 2; r = h / 5.2
    m.caixa("cabeca", "focinho", (5, 3, 1), [x, t - 1.6 * r, z, w, 3.2 * r, d, 0]); m.caixa("cabeca", "boca", (5, 2, 1), [x, b + r, z - 1.2, w - 3, 2 * r, d - 1.5, 0], tipo="boca")
    m.osso("queixo", "cabeca", m.p(0, b + r, z - 60)); m.caixa("queixo", "queixo", (5, 1, 1), [x, b + r / 2 - .5, z, w, r + 1, d, 0], le="focinho")
    m.caixa("orelha", "orelha", (3, 6, 2), dois=True, giro=12)
    m.caixa("braco", "ombro", (6, 8, 5), dois=True); m.caixa("braco", "braco", (6, 8, 6), dois=True, dif=(0, 3, 0, 0, 6, 0)); m.caixa("ante", "ante", (7, 6, 8), dois=True)
    m.caixa("mao", "pulso", (7, 2, 5), [154, -190, 85, 107, 46, 84, 0], dois=True, le="mao"); m.caixa("mao", "mao", (6, 2, 6), [154, -224.4, 81.6, 110.6, 34, 92.1, 0], dois=True); m.caixa("polegar", "polegar", (1, 3, 1), dois=True)
    m.caixa("coxa", "coxa", (6, 11, 7), dois=True); m.caixa("canela", "canela", (5, 8, 6), dois=True, dif=(0, 2, 0, 0, 0, 0)); m.caixa("pe", "pe", (5, 2, 8), dois=True)


def berinkong(m):
    c = m.cx
    m.osso("corpo", None, m.p(0, -25, -165)); m.osso("torax", "corpo", m.em("abdome", 0, .75, 0)); m.osso("pescoco", "torax", m.em("torax", 0, .8, .1)); m.osso("cabeca", "pescoco", m.p(0, 235, 62))
    m.par("orelha", "cabeca", m.p(c["cranio"][3] / 2 - 2, c["orelha"][1], c["orelha"][2] - 6))
    m.par("braco", "torax", m.p(158, 172, 16)); m.par("ante", "braco", m.p(160, -52, 42)); m.par("mao", "ante", m.p(156, -214, 98)); m.par("polegar", "mao", m.p(100, -222, 88))
    m.par("coxa", "corpo", m.em("coxa", 0, .62, 0)); m.par("canela", "coxa", m.em("canela", 0, .72, .1)); m.par("pe", "canela", m.p(94, -285, -172))
    m.caixa("corpo", "abdome", (12, 11, 11), [0, *(m.q("abdome") + m.R("abdome") @ (0, 20, 0))[1:], *c["abdome"][3:]], dif=(0, 0, 0, 0, 40, 0)); m.caixa("corpo", "garupa", (14, 11, 6), [0, *(m.q("garupa") + m.R("garupa") @ (0, -30, 8))[1:], 197, 152, 96, 35.6]); m.caixa("torax", "torax", (16, 12, 12)); m.caixa("torax", "nuca", (9, 6, 8), [0, *(m.q("torax") + m.R("torax") @ (0, 118, -28))[1:], 138, 100, 118, 35.7])
    m.caixa("cabeca", "cranio", (18, 11, 14)); m.caixa("cabeca", "crista", (8, 6, 6)); m.caixa("cabeca", "sobr", (8, 2, 1), dif=(0, 2.3, 0, 0, 0, 0)); m.caixa("cabeca", "rosto", (10, 5, 8))
    zc = c["cranio"][2] + c["cranio"][5] / 2; m.caixa("cabeca", "nariz", (3, 1, 1), [0, 238, zc + 8, 52, 20, 20, 0], le="cranio")
    x, y, z, w, h, d, _ = c["focinho"]; t, b = y + h / 2, y - h / 2; r = h / 5
    m.caixa("cabeca", "focinho", (6, 2, 1), [x, t - r, z, w, 2 * r, d, 0]); m.caixa("cabeca", "boca", (6, 2, 1), [x, b + 2 * r, z - 1.4, w - 2, 2 * r, d - 2, 0], tipo="boca"); m.caixa("cabeca", "boca2", (4, 1, 1), [x, b + r / 2 + .5, z - 1.4, w * 4 / 6 - 2, r + 1, d - 2, 0], tipo="boca")
    m.osso("queixo", "cabeca", m.p(0, b + r, z - 55)); m.caixa("queixo", "queixo", (4, 1, 1), [x, b + r / 2, z, w * 4 / 6, r, d, 0], le="focinho"); m.osso("lingua", "queixo", m.p(0, b + r, z - 4)); m.caixa("lingua", "lingua", (2, 1, 1), [x, b + 1.5 * r, z - .6, w * 2 / 6, r, d - 1.5, 0], tipo="lingua")
    m.caixa("queixo", "canto", (1, 1, 1), [w * 2.5 / 6, b + 1.5 * r, z, w / 6, r, d, 0], dois=True, le="focinho"); m.caixa("orelha", "orelha", (2, 4, 2), dois=True)
    m.caixa("braco", "ombro", (6, 9, 6), dois=True); m.caixa("braco", "braco", (6, 7, 6), dois=True, dif=(0, 0, 0, 0, 14, 0)); m.caixa("ante", "ante", (7, 11, 7), dois=True)
    f = m.chao; m.caixa("mao", "pulso", (6, 4, 5), [155, f + 88, 105, 94, 76, 76, 0], dois=True, le="mao"); m.caixa("mao", "mao", (6, 3, 6), [155, f + 26.5, 101, 97.6, 53, 90, 0], dois=True); m.caixa("polegar", "polegar", (1, 5, 2), [92, f + 74, 88, 18, 74, 25, 0], dois=True, tomba=-14)
    m.caixa("coxa", "coxa", (6, 10, 7), dois=True); m.caixa("canela", "canela", (5, 10, 5), [c["canela"][0], *(m.q("canela") + m.R("canela") @ (0, -13, 0))[1:], c["canela"][3], 170, c["canela"][5], c["canela"][6]], dois=True); m.caixa("pe", "pe", (5, 3, 9), dois=True, dif=(0, 5, -13, 8, 10, 24)); m.caixa("pe", "halux", (1, 2, 2), dois=True, dif=(7, 0, 0, 0, 0, 0))


if __name__ == "__main__":
    for n in NOMES: m = Modelo(n); print(n, len(m.cubos), "cubos", len(m.ossos), "ossos, escala", round(m.escala, 4), "blocos por unidade =", round(m.escala * 16, 3))
