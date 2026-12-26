"""
Snakarrot: ossos e caixas. As medidas são da vista de lado da imagem de referência (referencia.png), em pixels dela: ele olha para a esquerda, então x cresce
para a cauda e y para baixo; as larguras vêm das vistas de frente e de cima. Aqui viram unidades do modelo (U pixels cada, um texel da pele).
Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O corpo deitado sai reto daqui, para trás: quem o faz serpentear é o jogo, gomo por gomo, pelo caminho que a cabeça fez (SerpentBody). Cada gomo tem um
miolo na junta, que tapa a fresta quando ele dobra.
O que difere da imagem: os fios finos do topo são as folhas do tufo vistas de perfil, e aqui têm espessura; os dentes são fileiras certas que saem da gengiva;
as raizinhas são inteiras, em vez de quadradinhos soltos.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 5.65; Z0, CHAO = 362.0, 518.0; ESCALA = .1          # blocos por unidade


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)
def p(x, y, lado=0.0): """Pixel da vista de lado -> modelo."""; return np.array([lado, (CHAO - y) / U, (x - Z0) / U])


# as juntas da parte erguida, em pixels: onde o corpo sai do chão, o cotovelo, a coluna, o pescoço e a nuca
CHAO0, COLUNA, PESCOCO, NUCA, CABECA, QUEIXO = (400, 496), (362, 457), (363, 397), (386, 352), (400, 290), (389, 299)
# os gomos deitados: comprimento, largura e altura, do primeiro à ponta da cauda
GOMOS = ((7.5, 7.7, 7.8), (7.6, 7.2, 7.4), (7.8, 6.8, 7.0), (7.6, 6.3, 6.5), (7.2, 5.8, 6.0), (7.0, 5.3, 5.5), (7.0, 4.8, 5.0), (7.0, 4.2, 4.4), (6.8, 3.5, 3.7), (6.6, 2.4, 2.6), (7.6, 1.4, 1.6))
# as nervuras da juba, do alto para baixo: onde cada uma acaba na vista de frente (para o lado e altura) e na de lado, e até onde vai a folha dela
JUBA0 = (5, 284, 393); JUBA = ((61, 198, 444, 131), (104, 238, 443, 137), (116, 291, 427, 141), (97, 346, 398, 133), (50, 383, 368, 131)); LARGURA = (13, 15, 15, 15, 13)


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "snakarrot"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; erguido(self); cabeca(self); juba(self); tufo(self); deitado(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, tex, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele"):
        """`c`: centro, já no modelo; `tam`: largura, altura e fundura; `dois`: os dois lados."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def deitada(self, osso, nome, a, b, larg, alt, tex=None, **k):
        """Uma caixa cujo meio vai do ponto `a` (na frente) ao `b` (atrás)."""
        a, b = np.array(a, float), np.array(b, float); d = b - a; self.caixa(osso, nome, tex, p(*(a + b) / 2), (larg, alt, np.hypot(*d) / U), rx=math.degrees(math.atan2(d[1], d[0])), **k)
    def em_pe(self, osso, nome, a, b, larg, fundo, tex=None, **k):
        """Uma caixa cuja altura vai de `a` (em cima) a `b` (embaixo)."""
        a, b = np.array(a, float), np.array(b, float); d = (b - a) / np.hypot(*(b - a)); self.caixa(osso, nome, tex, p(*(a + b) / 2), (larg, np.hypot(*(b - a)) / U, fundo), rx=math.degrees(math.atan2(-d[0], d[1])), **k)
    def raiz(self, osso, nome, c, tam=1.0, ry=0.0, desce=28.0, de_lado=1):
        """Uma raizinha: dois fios que saem do lado do gomo (`c`, na pele) e caem."""
        c = np.array(c, float); s = de_lado; l1, l2 = 3.0 * tam, 3.0 * tam; a, b = math.radians(desce * .45), math.radians(desce * 1.5); e = np.array([s * math.cos(a), -math.sin(a), 0.0]); m = c + e * l1; f = np.array([s * math.cos(b), -math.sin(b), 0.0])
        self.caixa(osso, nome + "a", (4, 1, 1), c + e * (l1 / 2 - .5), (l1 + 1.0, .62 * tam, .62 * tam), rz=-s * math.degrees(a), tipo="raiz"); self.caixa(osso, nome + "b", (3, 1, 1), m + f * (l2 / 2 - .12), (l2 + .2, .46 * tam, .46 * tam), rz=-s * math.degrees(b), tipo="raiz")


def erguido(m):
    m.osso("giro", None, p(Z0, CHAO)); m.osso("cotovelo", "giro", p(*CHAO0)); m.osso("coluna", "cotovelo", p(*COLUNA)); m.osso("pescoco1", "coluna", p(*PESCOCO)); m.osso("pescoco2", "pescoco1", p(*NUCA))
    m.em_pe("cotovelo", "cotovelo", (363, 460), (401, 500), 8.78, 7.95, (9, 10, 8), tipo="gomo"); m.em_pe("cotovelo", "miolo_cotovelo", (383, 480), (405, 499), 6.6, 6.0, (7, 5, 6), tipo="miolo")
    m.em_pe("coluna", "coluna", (362.5, 401), (362.5, 457), 8.5, 8.0, (8, 10, 8), tipo="gomo"); m.em_pe("coluna", "miolo_coluna", (362, 440), (367, 471), 6.7, 6.4, (7, 6, 6), tipo="miolo")
    m.em_pe("pescoco1", "pescoco1", (391.5, 349), (366, 397.5), 8.3, 7.7, (8, 10, 8), tipo="gomo"); m.em_pe("pescoco1", "miolo_pescoco1", (371, 384), (362, 411), 6.6, 6.2, (7, 5, 6), tipo="miolo")
    m.em_pe("pescoco2", "pescoco2", (402, 298), (385, 353), 7.2, 6.8, (7, 10, 7), tipo="gomo"); m.em_pe("pescoco2", "miolo_pescoco2", (391, 340), (382, 364), 6.1, 5.8, (6, 4, 6), tipo="miolo")
    m.raiz("cotovelo", "raiz_cot_d", p(377, 481, 4.2), 1.0); m.raiz("cotovelo", "raiz_cot_e", p(377, 481, -4.2), 1.0, de_lado=-1); m.raiz("coluna", "raiz_col_d", p(364, 426, 4.1), .95); m.raiz("coluna", "raiz_col_e", p(360, 431, -4.1), .95, de_lado=-1)


def cabeca(m):
    m.osso("cabeca", "pescoco2", p(*CABECA)); m.osso("queixo", "cabeca", p(*QUEIXO))
    m.deitada("cabeca", "cranio", (353, 276.8), (411, 273), 12.0, 7.5, (12, 8, 10)); m.deitada("cabeca", "testa", (330.5, 283), (357, 262.5), 7.08, 4.0, (7, 4, 6)); m.deitada("cabeca", "testa2", (344, 273.6), (359, 262.4), 9.5, 4.0, (10, 4, 3)); m.deitada("cabeca", "malar", (338, 288), (357, 285), 8.5, 3.7, (9, 4, 3))
    m.caixa("cabeca", "face", (6, 8, 1), p(343.4, 275.6, 4.72), (6.1, 7.95, .5), ry=-70.5, dois=True, tipo="face")          # o olho, na quina entre o focinho e o crânio
    m.deitada("cabeca", "focinho", (297.5, 295.3), (336, 278.3), 7.3, 3.0, (7, 3, 7)); m.deitada("cabeca", "beico", (300.5, 297.4), (375, 286.6), 7.6, 2.75, (8, 3, 13))
    m.deitada("cabeca", "gengiva_cima", (303.5, 304.4), (372, 294.5), 6.55, .9, (6, 1, 12), tipo="gengiva"); m.caixa("cabeca", "goela", (9, 4, 4), p(385, 300), (9.0, 4.6, 5.2), rx=20, tipo="gengiva")
    a, b = np.array([319.0, 336.5]), np.array([393.0, 296.5]); d = (b - a) / np.hypot(*(b - a)); n = np.array([-d[1], d[0]]); jj = lambda s, t: a + d * s + n * t          # ao longo do queixo e para baixo, em pixels
    m.deitada("queixo", "queixo", jj(0, 0), jj(47, 0), 7.7, 2.35, (8, 2, 8)); m.deitada("queixo", "queixo_meio", jj(37, 1), jj(60, 1), 9.5, 2.5, (10, 3, 4)); m.deitada("queixo", "queixo_fundo", jj(52, 1), jj(84, 1), 11.3, 2.7, (11, 3, 6)); m.deitada("queixo", "gengiva_baixo", jj(3, -7.4), jj(68, -7.4), 6.2, .8, (6, 1, 11), tipo="gengiva")
    c = math.degrees(math.atan2(10.8, 74.5)); q = math.degrees(math.atan2(40, 74)); s0, s1 = np.array([303.5, 304.4]), np.array([372, 294.5]); e = (s1 - s0) / np.hypot(*(s1 - s0)); f = np.array([-e[1], e[0]]); cc = lambda s, t: s0 + e * s + f * t
    def dente(osso, nome, q_, x, alt, ang, larg=.9): m.caixa(osso, nome, (1, max(1, round(alt)), 1), p(*q_, x), (larg, alt, larg), rx=-ang, dois=True, tipo="dente")
    dente("cabeca", "presa", cc(4.2, 6.4), 2.55, 2.6, c, 1.1)
    for i in range(4): dente("cabeca", f"dente{i}", cc(17 + 12.5 * i, 3.6), 2.62, 1.5, c)
    dente("cabeca", "dente_f", cc(3.6, 3.6), .86, 1.45, c)
    dente("queixo", "presa_b", jj(12.0, -11.8), 2.5, 1.7, q, 1.05)
    for i in range(3): dente("queixo", f"dente_b{i}", jj(24.5 + 12.5 * i, -11), 2.52, 1.4, q)
    dente("queixo", "dente_bf", jj(6.4, -11), .84, 1.35, q)
    m.osso("veneno", "cabeca", p(*cc(4.2, 12)))          # o veneno que pinga das presas: só aparece no bote venenoso
    m.caixa("veneno", "gota", (1, 2, 1), p(*cc(4.8, 15), 2.55), (1.5, 1.7, 1.5), rx=-c, dois=True, tipo="veneno")


def nervura(i): """Para onde aponta a nervura `i` do lado direito."""; x, y, z, _ = JUBA[i]; return uni((x, JUBA0[1] - y, z - JUBA0[2]))
def juba(m):
    o = p(JUBA0[2], JUBA0[1], JUBA0[0] / U); dirs = [nervura(i) for i in range(len(JUBA))]
    for i, d in enumerate(dirs):
        a, b = dirs[max(0, i - 1)], dirs[min(len(dirs) - 1, i + 1)]; w = uni((a - b) - d * ((a - b) @ d)); n = np.cross(w, d)          # largura para a nervura de cima; a face da frente olha para -z
        if n[2] < 0: w = -w; n = -n
        t = math.radians(5.5); w, n = w * math.cos(t) + n * math.sin(t), n * math.cos(t) - w * math.sin(t); M = np.stack([w, d, n], 1); L = JUBA[i][3] / U; m.par(f"juba{i}", "cabeca", o); m.caixa(f"juba{i}", f"folha{i}", (LARGURA[i], round(L), 1), o + d * L / 2, (LARGURA[i], L, .14), *euler(M), dois=True, tipo="juba")


def folha(m, osso, nome, partes):
    """Uma folha do tufo: caixas em fila, cada uma de um ponto ao outro, com a sua largura e a sua espessura."""
    for i, (a, b, larg, esp, para) in enumerate(partes):
        a, b = np.array(a, float), np.array(b, float); d = uni(b - a); w = uni(np.array(para, float) - d * (np.array(para, float) @ d)); n = np.cross(w, d); M = np.stack([w, d, n], 1); L = np.linalg.norm(b - a); m.caixa(osso, f"{nome}{i}", (max(1, round(larg)), max(1, round(L)), 1), (a + b) / 2, (larg, L, esp), *euler(M), tipo="tufo")
def tufo(m):
    y0 = (CHAO - 254) / U; z0 = (376 - Z0) / U
    for nome, dir_, q0, q1, q2, larg in (("tufo_f", (0, 0, -1), 1.6, (4.4, 7.6), (7.6, 10.6), 4.9), ("tufo_t", (0, 0, 1), 1.6, (2.6, 7.4), (4.9, 10.9), 4.7), ("tufo_d", (1, 0, 0), 1.7, (3.4, 6.6), (6.2, 8.3), 4.8), ("tufo_e", (-1, 0, 0), 1.7, (3.4, 6.6), (6.2, 8.3), 4.8)):
        D, Y = np.array(dir_, float), np.array((0, 1, 0), float); O = np.array((0, y0, z0)); para = np.cross(D, Y); P0, P1, P2 = O + D * (q0 - .4) - Y * .9, O + D * q1[0] + Y * q1[1], O + D * q2[0] + Y * q2[1]; m.osso(nome, "cabeca", O + D * q0); m.osso(nome + "p", nome, P1)
        e, g = uni(P1 - P0), uni(P2 - P1); L = np.linalg.norm(P1 - P0); G = np.linalg.norm(P2 - P1)
        folha(m, nome, nome + "_b", ((P0, P0 + e * L * .5, larg - 1.7, .8, para), (P0 + e * L * .36, P1 + e * .25, larg, .66, para))); folha(m, nome + "p", nome + "_p", ((P1 - g * .3, P1 + g * G * .55, larg - 1.0, .6, para), (P1 + g * G * .45, P2, larg - 2.9, .44, para)))


def deitado(m):
    z = (CHAO0[0] - Z0) / U; pai = "giro"
    for k, (c, l, h) in enumerate(GOMOS):
        o = f"corpo{k + 1}"; y = h / 2; m.osso(o, pai, (0, y if k else (CHAO - CHAO0[1]) / U, z)); pai = o; n = k + 1; y0 = m.ossos[-1]["pivo"][1]; ponta = k == len(GOMOS) - 1
        m.caixa(o, f"gomo{n}", (max(1, round(l)), max(1, round(h)), round(c)), (0, y0, z + c / 2 + .1), (l, h, c - (.5 if not ponta else 0)), tipo="gomo")
        if k: a = GOMOS[k - 1]; r = .8; f = min(4.8, a[1] * .8); m.caixa(o, f"miolo{n}", (max(1, round(min(l, a[1]) * r)), max(1, round(min(h, a[2]) * r)), max(2, round(f))), (0, y0, z), (min(l, a[1]) * r + (.6 if ponta else 0), min(h, a[2]) * r + (.6 if ponta else 0), f), tipo="miolo")
        if k < 9:          # dois brotos nas costas, um diferente do outro
            t = 1 - .055 * k; topo = y0 + h / 2
            for j, (dz, partes) in enumerate(((2.0, ((0, .8, 3.5, 2.4, .9), (.35, 2.4, 2.4, 1.5, .76), (-.2, 3.5, 1.1, 1.4, .62))), (5.4, ((0, .8, 3.3, 2.4, .86), (-.3, 2.5, 1.15, 1.7, .72), (1.75, 1.52, 1.1, 1.3, .7))))):
                for q, (ez, ey, cz, cy, cx) in enumerate(partes): m.caixa(o, f"broto{n}{'ab'[j]}{q}", (1, max(1, round(cy)), max(1, round(cz))), (0, topo + ey * t, z + dz * c / 7.5 + ez * t), (cx - .035 * k, cy * t, cz * t), tipo="broto")
        if 0 < k < 9 or k == 0:
            s = 1 if k % 2 else -1; m.raiz(o, f"raiz{n}", (s * l / 2, y0 + .2, z + c * .55), .95 - .05 * k, de_lado=s, desce=16)
        z += c


if __name__ == "__main__":
    m = Modelo(); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); P = np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos]); print("blocos: de", (P.min(0) * m.escala).round(2), "a", (P.max(0) * m.escala).round(2))
