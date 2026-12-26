"""
Turcrab: ossos e caixas. As medidas são da imagem de referência (referencia.png), em quadradinhos dela (12,5 pixels no perfil, 12,7 na frente): x para o lado,
y para cima, z para a cauda, com z = 0 no meio do casco. As larguras são as da vista de frente, que são as da imagem de três quartos.
Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: as placas do casco têm uma base por baixo, para não abrir fresta de ângulo nenhum; as peças se sobrepõem nas juntas; e cada lóbulo da
cauda é uma peça inteira, em degraus, no lugar das folhas soltas que ela mostra de perfil.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 12.5; Z0, CHAO = 1480.0, 470.0; ESCALA = 1.3 / 30.7          # blocos por unidade: 1,3 até o alto do casco


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


# as juntas do lado direito: garra (ombro, cotovelo, pulso, raiz dos dedos) e pernas (quadril, joelho, tornozelo, sola); as de trás são as da frente viradas 45 graus
GARRA = dict(ombro=(10.6, 14.4, -9.0), cotovelo=(16.4, 9.7, -16.3), pulso=(16.4, 7.7, -22.0), cima=(15.6, 9.1, -27.6), baixo=(15.5, 5.4, -28.4)); GIRO_MAO = 13.0
PLANO = dict(quadril=(12.0, 14.4), joelho=(22.0, 10.4), tornozelo=(24.9, 2.6), sola=(24.9, 1.2)); PERNA = dict(f=((0.0, -3.0), 0.0), t=((.1, -1.4), 45.0))
def na_perna(k, s, y, w=0.0):
    """Um ponto da perna `k` (f, da frente; t, de trás): `s` para fora, `y` para cima, `w` ao longo da largura dela."""
    (x0, z0), g = PERNA[k]; a = math.radians(g); return np.array([x0 + s * math.cos(a) - w * math.sin(a), y, z0 + s * math.sin(a) + w * math.cos(a)])


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "turcrab"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); casco(self); cabeca(self); cauda(self); garras(self); pernas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="azul", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s, mapa=None))
    def entre(self, osso, nome, a, b, larg, alt, sobra=(0, 0), tomba=0.0, **k):
        """Uma caixa cujo meio vai de `a` (a ponta) a `b` (a raiz), sobrando para cada lado; `tomba`: o giro em volta dela mesma."""
        a, b = np.array(a, float), np.array(b, float); d = uni(b - a); a, b = a - d * sobra[0], b + d * sobra[1]; x = uni(np.cross((0, 1, 0), d)); R = np.stack([x, np.cross(d, x), d], 1) @ rot(0, 0, tomba)
        self.caixa(osso, nome, (a + b) / 2, (larg, alt, np.linalg.norm(b - a)), *euler(R), **k)
    def bloco(self, osso, nome, x, y, z, **k):
        """Uma caixa reta, de um canto ao outro."""
        q = np.array([x, y, z], float); self.caixa(osso, nome, q.mean(1), q[:, 1] - q[:, 0], **k)


def corpo(m):
    m.osso("corpo", None, (0, 13.5, 0))
    m.bloco("corpo", "corpo", (-8.7, 8.7), (11.6, 21.4), (-13.8, 12.6)); m.bloco("corpo", "flancos", (-12.2, 12.2), (11.9, 18.6), (-8.4, 8.6)); m.bloco("corpo", "barriga", (-8.62, 8.62), (10.4, 11.62), (-13.9, 11.7), tipo="creme")


def casco(m):
    b = lambda *a, **k: m.bloco("corpo", *a, tipo="casco", **k); c = lambda *a, **k: m.caixa("corpo", *a, tipo="casco", **k)
    b("miolo", (-11.2, 11.2), (17.2, 26.0), (-11.3, 11.0)); b("fundo", (-14.4, 14.4), (16.6, 19.1), (-6.2, 6.0)); b("fundo_c", (-13.2, 13.2), (17.4, 20.2), (-10.6, 10.4)); b("fundo_f", (-11.4, 11.4), (18.2, 21.2), (-14.2, 14.0))
    b("topo", (-5, 5), (27.4, 30.7), (-5, 4.75))
    # cada placa é uma parede e um telhado que desce para fora
    for n, s, z in (("frente", 1, 0), ("tras", -1, -.25)):
        c("parede_" + n, (0, 23.7, s * -9.45 + z), (9.8, 7.4, 8.5), rx=s * 1.0); c("telha_" + n, (0, 27.62, s * -9.25 + z), (10, 2.7, 8.9), rx=s * -12.0)
        c("quina_" + n, (7.9, 23.2, s * -11.1 + z), (5.8, 5.2, 3.2), rx=s * 2.0, rz=-4, dois=True); c("quina_l_" + n, (10.9, 22.6, s * -8.0 + z), (3.1, 5.9, 6.3), rx=s * 1.5, rz=7, dois=True); c("telha_q_" + n, (8.15, 26.35, s * -8.2 + z), (7.0, 1.75, 6.9), rx=s * -6.0, rz=-15.5, dois=True)
    c("parede_lado", (9.35, 23.3, -.12), (8.4, 7.6, 9.5), rz=6.5, dois=True); c("telha_lado", (8.95, 27.5, -.12), (8.6, 2.7, 9.7), rz=-12.5, dois=True)
    # a aba, em oito trechos: baixa dos lados e alta na frente e atrás
    c("aba_lado", (15.35, 18.0, 0), (3.3, 2.85, 11.3), rz=-15, dois=True)
    for n, s in (("frente", 1), ("tras", -1)):
        m.entre("corpo", "aba_canto_" + n, (11.75, 20.15, s * -14.7), (15.2, 18.05, s * -5.3), 3.0, 2.9, (.9, .75), s * -14, dois=True, tipo="casco"); c("aba_" + n, (5.75, 21.6, s * -14.75), (12.3, 2.95, 2.95), rx=s * 13, rz=-14.5, dois=True)


def cabeca(m):
    m.osso("pescoco", "corpo", (0, 17.5, -12.5)); m.osso("cabeca", "pescoco", (0, 18.0, -17.2)); m.par("palpebra", "cabeca", (5.05, 20.0, -22.9))
    m.bloco("pescoco", "pescoco", (-4.75, 4.75), (13.2, 23.0), (-18.6, -12.0), tipo="pescoco"); m.bloco("cabeca", "cabeca", (-5.05, 5.05), (13, 25), (-26.8, -16.9), tipo="cabeca", tex=(10, 12, 10))
    m.caixa("palpebra", "palpebra", (4.72, 20.0, -22.85), (.5, 2.1, 2.1), dois=True, tipo="palpebra")          # guardada dentro da cabeça; sai para piscar


def cauda(m):
    m.osso("cauda1", "corpo", (0, 16.0, 12.0)); m.osso("cauda2", "cauda1", (0, 14.8, 18.2)); m.osso("cauda3", "cauda2", (0, 13.4, 22.8)); m.osso("cauda4", "cauda3", (0, 11.6, 27.2))
    m.entre("cauda1", "cauda1", (0, 16.0, 11.0), (0, 14.75, 18.6), 9.8, 7.3, tipo="cauda"); m.entre("cauda2", "cauda2", (0, 14.75, 17.6), (0, 13.45, 23.0), 8.7, 6.4, tipo="cauda"); m.entre("cauda3", "cauda3", (0, 13.6, 21.9), (0, 11.55, 27.6), 6.4, 5.1, tipo="cauda"); m.entre("cauda4", "cauda4", (0, 12.0, 26.4), (0, 9.7, 31.9), 2.6, 2.4, tipo="cauda", tex=(2, 2, 6))
    # os lóbulos do leque: quatro tiras lado a lado, cada uma do seu comprimento
    m.par("lobulo", "cauda4", (1.0, 11.4, 27.8)); d = uni((0, -2.3, 5.5)); n = np.array([0, d[2], -d[1]]); o = np.array([0, 11.55, 27.0]); a = math.radians(9)
    for i, (z0, z1) in enumerate(((.4, 8.3), (-.5, 9.4), (-.5, 7.2), (1.5, 6.1))):
        s = .52 + 1.08 * i; m.caixa("lobulo", f"lobulo{i}", o + d * (z0 + z1) / 2 + np.array([s + .54, 0, 0]) + n * -math.sin(a) * s * .9, (1.08, 1.25 - .07 * i, z1 - z0), *euler(np.stack([uni((math.cos(a), 0, 0) - n * math.sin(a)), n * math.cos(a) + np.array([math.sin(a), 0, 0]), d], 1)), dois=True, tipo="leque")


def garras(m):
    g = {k: np.array(v) for k, v in GARRA.items()}; m.par("braco", "corpo", g["ombro"]); m.par("antebraco", "braco", g["cotovelo"]); m.par("mao", "antebraco", g["pulso"]); m.par("dedo_c", "mao", g["cima"]); m.par("dedo_b", "mao", g["baixo"]); m.par("presa", "mao", (14.8, 7.0, -32.0))
    m.caixa("corpo", "ombro", (9.6, 14.5, -8.4), (5.4, 5.0, 5.2), ry=-45, dois=True); m.entre("braco", "braco", g["cotovelo"], g["ombro"], 5.5, 5.4, (1.3, 1.1), dois=True, tipo="garra")
    m.entre("antebraco", "antebraco", g["pulso"] + (0, 0, -.6), g["cotovelo"] + (0, -.55, 0), 5.7, 5.75, (0, 1.6), dois=True, tipo="garra")
    R = rot(0, GIRO_MAO, 0); q = g["pulso"]; w = lambda x, y, z: q + R @ np.array([x, y, z], float)          # a mão e os dedos miram um pouco para dentro
    m.caixa("mao", "mao", w(0, -.25, -4.1), (7.8, 7.4, 8.7), *euler(R @ rot(2.5, 0, 0)), dois=True, tipo="garra")
    m.caixa("dedo_c", "dedo_c", w(0, 3.15, -9.2), (5.3, 5.5, 13.2), *euler(R @ rot(15, 0, 0)), dois=True, tipo="dedo_c"); m.caixa("dedo_b", "dedo_b", w(0, -2.55, -11.2), (5.1, 2.95, 9.6), *euler(R @ rot(-8, 0, 0)), dois=True, tipo="dedo_b")


def pernas(m):
    for k, ((_, _), g) in PERNA.items():
        J = {n: na_perna(k, *v) for n, v in PLANO.items()}; q = lambda s, y, w=0.0: na_perna(k, s, y, w)
        m.par("coxa_" + k, "corpo", J["quadril"]); m.par("canela_" + k, "coxa_" + k, J["joelho"]); m.par("pe_" + k, "canela_" + k, J["tornozelo"])
        m.entre("corpo", "quadril_" + k, q(14.0, 13.75), q(10.2, 14.9), 4.9, 5.2, dois=True); m.entre("coxa_" + k, "coxa_" + k, q(21.6, 9.95), q(13.0, 14.1), 4.4, 4.85, dois=True, tipo="perna")
        m.entre("canela_" + k, "canela_" + k, q(25.0, 2.1), q(22.0, 9.4), 4.65, 4.5, (0, .8), dois=True, tipo="perna"); m.entre("canela_" + k, "joelho_" + k, q(23.95, 9.15), q(21.1, 11.45), 5.4, 3.9, dois=True, tipo="joelho", tex=(5, 4, 4))
        c = q(24.7, 1.21); m.caixa("pe_" + k, "pe_" + k, c, (4.3, 2.42, 4.38), ry=-g, dois=True)
        for i, w in enumerate((-1.62, 1.62)): m.caixa("pe_" + k, f"dedo{i}_{k}", q(27.4, 1.2, w), (1.9, 2.1, 1.6), ry=-g, dois=True, tipo="unha")


if __name__ == "__main__":
    m = Modelo(); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); P = np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos]); print("blocos: de", (P.min(0) * m.escala).round(2), "a", (P.max(0) * m.escala).round(2), "escala", m.escala)
