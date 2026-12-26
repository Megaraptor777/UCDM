"""
Ulliemurus: ossos e caixas. As medidas são da vista de lado da imagem de referência (referencia.png), em pixels dela: ele olha para a esquerda, então x
cresce para a cauda e y para baixo; as larguras vêm das vistas de frente e de trás. Aqui viram unidades do modelo (U pixels cada, um texel da pele).
Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

`Modelo("filhote")` é o mesmo bicho com proporções de bebê (cabeça grande, pescoço, cauda e patas curtos): as mesmas caixas, esticadas osso por osso, então
usa a mesma pele. No jogo ele ainda é desenhado com metade do tamanho.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 7.0; Z0, CHAO = 690.0, 880.5; ESCALA = 3.33 / 16          # blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R): return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def p(x, y, lado=0.0): """Pixel da vista de lado -> modelo."""; return np.array([lado, (CHAO - y) / U, (x - Z0) / U])


# osso: (pai, x, y do pivô)
OSSOS = dict(corpo=(None, 775, 700), torax=("corpo", 690, 655), pescoco1=("torax", 592, 600), pescoco2=("pescoco1", 519, 505), pescoco3=("pescoco2", 473, 431), pescoco4=("pescoco3", 427, 360), cabeca=("pescoco4", 360, 312), queixo=("cabeca", 336, 328),
             cauda1=("corpo", 812, 692), cauda2=("cauda1", 880, 721), cauda3=("cauda2", 951, 736), cauda4=("cauda3", 1035, 742), cauda5=("cauda4", 1103, 752))
# caixas do meio: osso, centro (pixels), largura, altura, fundura, giro
MEIO = dict(torax=("torax", 621.6, 635, 18, 19.3, 17.8, 10.5), barriga=("corpo", 737.5, 683.1, 16.4, 19.6, 21.6, 21), pescoco1=("pescoco1", 563.1, 565, 9.2, 9.9, 19, 53.3), pescoco2=("pescoco2", 505.6, 482.5, 7.8, 8.25, 15, 58),
            pescoco3=("pescoco3", 459.1, 408.2, 6.6, 7.1, 16, 57.5), pescoco4=("pescoco4", 401.4, 340.4, 5.5, 6.5, 16.6, 37.6), cranio=("cabeca", 345.4, 310.6, 7, 6.9, 5.9, -7.5), focinho=("cabeca", 312, 313.3, 5.5, 3.4, 5.4, -7.5),
            ceu=("cabeca", 313, 326.8, 4.8, .9, 4.5, -7.5), queixo=("queixo", 315, 333.6, 5.3, 1.65, 5.2, -7.5), lingua=("queixo", 316.5, 327.6, 2.9, .5, 3.6, -7.5), crista=("cabeca", 336.2, 283.2, 2.3, 5.2, 4.9, -7.5), crista1=("cabeca", 355.4, 283, 2.1, 2.3, 1.7, -7.5), crista2=("cabeca", 361.6, 285.4, 1.9, 1.5, 1.7, -7.5),
            cauda1=("cauda1", 840.5, 706.2, 13, 12.6, 13.6, 21), cauda2=("cauda2", 911, 726.8, 10.4, 10.4, 13.1, 14), cauda3=("cauda3", 988.2, 737.7, 8.2, 7.4, 14.7, 4.5), cauda4=("cauda4", 1065.5, 746.9, 6.2, 5.2, 12, 9.6), cauda5=("cauda5", 1133.7, 762.9, 4, 3.1, 11.2, 21))
EMENDA = dict(pescoco1=1.5, pescoco2=2.2, pescoco3=2.2, pescoco4=.5, cauda1=2, cauda2=1.8, cauda3=1.6, cauda4=1.4, cauda5=1.2)          # unidades a mais, escondidas, para as juntas não abrirem ao dobrar
TEX = dict(cranio=(8, 8, 7), focinho=(6, 4, 6), queixo=(6, 2, 6), crista=(2, 6, 5), pescoco4=(6, 7, 17))
LADO = 9.1          # quanto as patas ficam para o lado
PIVOS = {1: ((598.3, 655.7), (612, 749), (596.5, 836)), 2: ((775, 692.3), (764.7, 775), (777.5, 847))}          # ombro/quadril, joelho, tornozelo
PATAS = {1: dict(base="torax", coxa=(605.4, 692.7, 7.2, 17.6, 7.7, -8.2), canela=(603.7, 792.3, 6.7, 14.3, 7.0, 9.7), pe=(595.7, 857.4, 7.4, 6.6, 7.3)),
         2: dict(base="corpo", coxa=(771, 723.7, 7.2, 16, 8.7, 7.2), canela=(772.7, 810.3, 6.7, 12.3, 7.0, -7.7), pe=(779.3, 863.35, 7.4, 4.9, 7.2))}
# o filhote: quanto cada osso estica (largura, altura, fundura, nos eixos da caixa principal dele)
BEBE = dict(corpo=(1, .97, .9), torax=(1, .97, .9), pescoco1=(1.02, 1, .6), pescoco2=(1.12, 1.08, .56), pescoco3=(1.26, 1.18, .5), pescoco4=(1.46, 1.24, .62), cabeca=(1.75, 1.75, 1.55), queixo=(1.75, 1.75, 1.55), cauda1=(1, .96, .8), cauda2=(1, .96, .72), cauda3=(1, .96, .66), cauda4=(1.05, 1, .66), cauda5=(1.15, 1.1, .66),
            coxa1=(.98, .84, .98), canela1=(1, .74, 1), pe1=(1.02, .86, 1.02), coxa2=(.98, .86, .94), canela2=(1, .76, 1), pe2=(1.02, .95, 1.02))
CAIXA_DE = dict(corpo="barriga", torax="torax", cabeca="cranio", queixo="queixo")


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    def __init__(self, tipo="adulto"):
        self.bebe = tipo == "filhote"; self.nome = "ulliemurus_baby" if self.bebe else "ulliemurus"; self.escala = ESCALA; self.ossos, self.cubos = [], []
        for o, (pai, x, y) in OSSOS.items(): self.osso(o, pai, p(x, y))
        for n, (o, x, y, w, h, d, rx) in MEIO.items():
            e = EMENDA.get(n, 0); k = e * U / 2 * (1 if n[0] == "p" else -1); x, y, d = x + k * math.cos(math.radians(rx)), y + k * math.sin(math.radians(rx)), d + e          # a parte que entra na caixa de trás (no pescoço) ou da frente (na cauda)
            self.caixa(o, n, (w, h, d), p(x, y), rx, tipo=dict(ceu="boca", lingua="boca", crista="crista", crista1="crista", crista2="crista").get(n, "pele"), tex=TEX.get(n))
        for l, s in (("_d", 1), ("_e", -1)):          # as pálpebras dormem dentro do crânio e saem para fechar os olhos
            self.osso("palpebra" + l, "cabeca", p(342.6, 302.3, 3.12 * s)); self.caixa("palpebra" + l, "palpebra" + l, (.5, 1.05, 1.85), p(342.6, 302.3, 3.12 * s), -7.5, lado=s, tipo="palpebra")
        for n, P in PATAS.items():
            for l, s in (("_d", 1), ("_e", -1)):
                for o, pai, (x, y) in zip(("coxa", "canela", "pe"), (P["base"], f"coxa{n}{l}", f"canela{n}{l}"), PIVOS[n]): self.osso(f"{o}{n}{l}", pai, p(x, y, LADO * s))
            for l, s in (("_d", 1), ("_e", -1)):
                for o in ("coxa", "canela", "pe"): x, y, w, h, d, *rx = P[o]; self.caixa(f"{o}{n}{l}", f"{o}{n}{l}", (w, h, d), p(x, y, LADO * s), rx[0] if rx else 0, lado=s)
                x, y, w, h, d = P["pe"]; f = p(x, y)[2] - d / 2          # três unhas em cada pé, como bainhas na frente dele
                for i, (c, larg) in enumerate(((0, 2.5), (w / 2 - .5, 1.6), (-w / 2 + .5, 1.6))): self.caixa(f"pe{n}{l}", f"unha{n}{i}{l}", (larg, 1.9, 1.7), (s * (LADO + c), 1.07, f + .55), 0, lado=s, tipo="unha", tex=(2, 2, 2))
        if self.bebe: self.encolhe()
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def caixa(self, osso, nome, tam, c, rx=0, lado=0, tipo="pele", tex=None): self.cubos.append(dict(osso=osso, nome=nome, c=np.array(c, float), tam=np.array(tam, float), tex=tex or tuple(max(1, round(v)) for v in tam), rot=(rx, 0, 0), tipo=tipo, lado=lado))

    def encolhe(self):
        """Estica cada osso nos eixos da caixa dele, do corpo para as pontas; a canela de trás ganha o que falta para os quatro pés pisarem juntos."""
        nu = lambda o: o[:-2] if o[-2:] in ("_d", "_e") else o; giro = {c["nome"]: c["rot"] for c in self.cubos}; velho = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; pai = {o["nome"]: o["pai"] for o in self.ossos}; antes = [(c["c"].copy(), c["tam"].copy()) for c in self.cubos]
        def aplica(k2):
            M = {}
            for o in velho: b = nu(o); s = np.array(BEBE.get("cabeca" if b == "palpebra" else b), float); s = s * (1, k2, 1) if b == "canela2" else s; R = rot(*giro.get(o, giro.get(CAIXA_DE.get(b, ""), (0, 0, 0)))); M[o] = (R @ np.diag(s) @ R.T, s)
            novo = {}
            for o in velho: q = pai[o]; novo[o] = velho[o] if q is None else novo[q] + M[q][0] @ (velho[o] - velho[q])
            for c, (c0, t0) in zip(self.cubos, antes):
                A, s = M[c["osso"]]; s = s * ((1, .62, .8) if c["tipo"] == "crista" else (1, 1, 1)); d = c0 - velho[c["osso"]]
                if c["tipo"] == "crista": d = d - rot(-7.5, 0, 0) @ np.array([0, 1.55 if c["nome"] == "crista" else .75, 0])
                c["c"], c["tam"] = novo[c["osso"]] + A @ d, t0 * s
            return novo, [min(c["c"][1] - c["tam"][1] / 2 for c in self.cubos if c["nome"] == f"pe{n}_d") for n in (1, 2)]
        a, b = .5, 1.8
        for _ in range(40): k = (a + b) / 2; novo, (f, t) = aplica(k); a, b = (k, b) if t > f else (a, k)
        for o in self.ossos: o["pivo"] = [round(float(v), 3) for v in novo[o["nome"]] - (0, f, 0)]
        for c in self.cubos: c["c"] = c["c"] - (0, f, 0)


def cantos(c): return c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T
if __name__ == "__main__":
    for t in ("adulto", "filhote"): m = Modelo(t); P = np.concatenate([cantos(c) for c in m.cubos]); print(m.nome, len(m.cubos), "cubos", len(m.ossos), "ossos", "unidades", (P.max(0) - P.min(0)).round(1), "blocos: de", (P.min(0) * m.escala).round(2), "a", (P.max(0) * m.escala).round(2))
