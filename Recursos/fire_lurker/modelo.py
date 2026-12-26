"""
Fire Lurker: ossos e caixas. As medidas são da imagem de referência (referencia.png: de frente, de perfil, de cima e de baixo, na mesma escala), em unidades de 6,2
pixels dela, que são também os quadradinhos da textura e os pixels do modelo (16 por bloco): x para o lado, y para cima, z para a cauda, com z = 0 no par de patas da
frente. Frente = -z; o lado direito dele é +x; um giro em x positivo levanta o focinho.

O que difere da imagem: as peças entram umas nas outras nas juntas (lá os trechos das patas quase se soltam); os dentes têm todos o mesmo passo e a raiz na gengiva
(lá há vãos brancos e dentes soltos); e as garras são bainhas mais grossas do que lá, saindo da ponta de cada dedo.
"""
import math, os
import numpy as np
AQUI = os.path.dirname(os.path.abspath(__file__)); U = 6.2; Z0, CHAO = 960.0, 400.0; ESCALA = 1 / 16


def rot(rx, ry, rz):
    a, b, c = (math.radians(v) for v in (rx, ry, rz)); X = np.array([[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]); Y = np.array([[math.cos(b), 0, math.sin(b)], [0, 1, 0], [-math.sin(b), 0, math.cos(b)]]); Z = np.array([[math.cos(c), -math.sin(c), 0], [math.sin(c), math.cos(c), 0], [0, 0, 1]])
    return Z @ Y @ X
def euler(R):
    if abs(R[2, 0]) > .99999: return math.degrees(math.atan2(-R[1, 2], R[1, 1])), -90.0 * np.sign(R[2, 0]), 0.0
    return tuple(math.degrees(v) for v in (math.atan2(R[2, 1], R[2, 2]), math.asin(max(-1, min(1, -R[2, 0]))), math.atan2(R[1, 0], R[0, 0])))
def uni(v): v = np.asarray(v, float); return v / np.linalg.norm(v)


# as patas, no plano de cada uma: `s` para fora a partir do quadril, `y` para cima. m = as da frente (retas para o lado), t = as de trás (viradas para a cauda)
PATA = dict(quadril=(0.0, 18.0), coxa=(5.4, 14.9), joelho=(14.8, 20.4), canela=(19.0, 11.9), tarso=(18.3, 6.2), pe=(21.2, 1.3)); PERNA = dict(m=((4.5, -.4), 0.0), t=((4.0, 5.6), 37.6))
BRACO = dict(ombro=(9.4, 26.0, -12.9), cotovelo=(14.0, 18.0, -14.9), pulso=(15.5, 17.2, -24.0))
PESCOCO = dict(base=(4.6, 30.0, -15.4), meio=(6.4, 38.6, -22.0), cabeca=(7.9, 47.5, -29.0)); GIRO, DESCE = -9.5, -16.0          # a cabeça: quanto se abre para fora e quanto o focinho desce
def na_pata(k, s, y, w=0.0):
    (x0, z0), g = PERNA[k]; a = math.radians(g); return np.array([x0 + s * math.cos(a) - w * math.sin(a), y, z0 + s * math.sin(a) + w * math.cos(a)])


class Modelo:
    """ossos, cubos e escala (blocos por unidade)."""
    nome = "fire_lurker"
    def __init__(self):
        self.escala = ESCALA; self.ossos, self.cubos = [], []; corpo(self); abdomen(self); cabecas(self); bracos(self); patas(self)
        self.PIVO = {o["nome"]: np.array(o["pivo"], float) for o in self.ossos}; self.PAI = {o["nome"]: o["pai"] for o in self.ossos}
    def osso(self, nome, pai, piv): self.ossos.append(dict(nome=nome, pai=pai, pivo=[round(float(v), 3) for v in piv]))
    def par(self, nome, pai, piv):
        tem = {o["nome"] for o in self.ossos}
        for l, s in (("_d", 1), ("_e", -1)): self.osso(nome + l, pai + l if pai + l in tem else pai, np.array(piv) * (s, 1, 1))
    def caixa(self, osso, nome, c, tam, rx=0, ry=0, rz=0, dois=False, tipo="pele", tex=None):
        """`c`: centro; `tam`: largura, altura e fundura; `dois`: os dois lados; `tipo`: a tinta (ver pintura.py)."""
        tem = {o["nome"] for o in self.ossos}; c = np.array(c, float); tex = tex or tuple(max(1, round(v)) for v in tam)
        for l, s in ((("_d", 1), ("_e", -1)) if dois else (("", 0),)): self.cubos.append(dict(osso=osso + l if osso + l in tem else osso, nome=nome + l, c=c * ((s or 1), 1, 1), tam=np.array(tam, float), tex=tex, rot=(rx, ry * (s or 1), rz * (s or 1)), tipo=tipo, lado=s))
    def bloco(self, osso, nome, x, y, z, **k):
        """Uma caixa reta, de um canto ao outro."""
        q = np.array([x, y, z], float); self.caixa(osso, nome, q.mean(1), q[:, 1] - q[:, 0], **k)
    def tubo(self, osso, nome, a, b, larg, fund, sobra=(0, 0), tras=(0, 0, 1), **k):
        """Uma caixa em pé que vai de `a` (em cima) a `b` (embaixo), passando um pouco de cada ponta; `tras`: para onde ficam as costas dela, e `fund` é a medida nesse rumo."""
        a, b = np.array(a, float), np.array(b, float); d = uni(a - b); a, b = a + d * sobra[0], b - d * sobra[1]; t = np.array(tras, float); t = uni(t - d * (t @ d)); self.caixa(osso, nome, (a + b) / 2, (larg, np.linalg.norm(a - b), fund), *euler(np.stack([np.cross(d, t), d, t], 1)), **k)


def corpo(m):
    m.osso("corpo", None, (0, 20.0, 0)); m.osso("peito", "corpo", (0, 22.0, -7.4))
    m.bloco("corpo", "torax", (-6, 6), (16.6, 26.8), (-8.9, 4.4), tipo="tronco"); m.bloco("corpo", "lombo", (-4.6, 4.6), (16.85, 25.5), (3.4, 14.6), tipo="tronco")
    m.caixa("peito", "cintura", (0, 21.5, -10.6), (11.5, 9.4, 11.0), rx=36, tipo="cintura"); m.caixa("peito", "peito", (0, 27.6, -12.1), (18.4, 10.8, 12.0), rx=39, tipo="peito")


def abdomen(m):
    # quatro gomos, cada um entrando no anterior: (junta (z, y), centro, largura, altura, fundura, quanto a ponta desce)
    pai = "corpo"
    for i, (j, c, tam, g) in enumerate((((13.2, 21.6), (20.9, 22.45), (19.0, 16.2, 15.0), 0), ((27.4, 22.3), (30.2, 22.1), (14.9, 13.4, 9.0), 6), ((33.6, 21.4), (35.3, 20.6), (10.2, 8.1, 6.4), 22), ((37.6, 19.4), (38.8, 18.9), (4.9, 3.3, 4.4), 24))):
        n = f"abdomen{i + 1}"; m.osso(n, pai, (0, j[1], j[0])); pai = n; m.caixa(n, n, (0, c[1], c[0]), tam, rx=g, tipo="abdomen")


def cabecas(m):
    P = PESCOCO; b, j, c = (np.array(P[k]) for k in ("base", "meio", "cabeca")); m.par("pescoco1", "peito", b); m.par("pescoco2", "pescoco1", j); m.par("cabeca", "pescoco2", c)
    fora = uni((.17, 0, 1))          # as costas do pescoço viram junto com a cabeça
    m.tubo("pescoco1", "pescoco1", j, b, 7.4, 7.9, (.3, 3.4), fora, dois=True, tipo="pescoco"); m.tubo("pescoco2", "pescoco2", c, j, 6.6, 7.1, (2.0, 2.2), fora, dois=True, tipo="pescoco")
    R = rot(0, GIRO, 0) @ rot(DESCE, 0, 0); no = lambda *p: c + R @ np.array(p, float)
    def cx(osso, nome, x, y, z, g=(0, 0, 0), **k):
        """No eixo da cabeça, com a nuca na origem e o focinho para -z."""
        q = np.array([x, y, z], float); m.caixa(osso, nome, no(*q.mean(1)), q[:, 1] - q[:, 0], *euler(R @ rot(*g)), dois=True, **k)
    m.par("mandibula", "cabeca", no(0, .1, -1.2)); m.par("lingua", "mandibula", no(0, -.9, -7.0)); m.par("palpebra", "cabeca", no(0, 3.4, -5.4))
    cx("cabeca", "cranio", (-4.05, 4.05), (-.35, 6.85), (-8.1, 1.5), tipo="cranio", tex=(8, 7, 10)); cx("cabeca", "focinho", (-3.3, 3.3), (.2, 4.95), (-16.5, -7.6), tipo="focinho", tex=(7, 5, 9))
    for l, s in (("f", 1), ("t", -1)): cx("palpebra", "palpebra_" + l, (s * 3.6 - .3, s * 3.6 + .3), (2.72, 3.8), (-6.25, -4.05), tipo="palpebra", tex=(1, 1, 2))          # f = a de fora, t = a de dentro
    # a mandíbula, aberta 6 graus, no eixo dela
    J = rot(-6.0, 0, 0); q0 = np.array((0, .1, -1.2))
    def jx(osso, nome, x, y, z, **k): q = np.array([x, y, z], float); p = q0 + J @ (q.mean(1) - q0); m.caixa(osso, nome, no(*p), q[:, 1] - q[:, 0], *euler(R @ J), dois=True, **k)
    jx("mandibula", "mandibula", (-3.72, 3.72), (-3.0, .1), (-8.5, 1.05), tipo="mandibula"); jx("mandibula", "queixo", (-3.0, 3.0), (-2.6, -.35), (-16.1, -8.0), tipo="queixo", tex=(6, 2, 8)); jx("lingua", "lingua", (-1.7, 1.7), (-.6, .35), (-14.6, -6.6), tipo="lingua", tex=(3, 1, 8))
    d = dict(tipo="dente", tex=(1, 1, 1)); t = .52
    for i, z in enumerate((-15.85, -13.6, -11.35, -9.1)):
        for n, s in (("f", 1), ("t", -1)): cx("cabeca", f"dente_c{n}{i}", sorted((s * 2.70 - t, s * 2.70 + t)), (-.72, .7), (z - t, z + t), **d); jx("mandibula", f"dente_b{n}{i}", sorted((s * 2.4 - t, s * 2.4 + t)), (-.8, .42), (z + 1.12 - t, z + 1.12 + t), **d) if i < 3 else None
    for n, s in (("f", 1), ("t", -1)): jx("mandibula", f"dente_bm{n}", sorted((s * 1.15 - t, s * 1.15 + t)), (-.8, .55), (-15.42 - t, -15.42 + t), **d)
    # os chifres: três trechos cada um, sempre mais finos e mais em pé
    for n, s in (("f", 1), ("t", -1)):
        p = [np.array(v, float) for v in ((s * 3.3, 3.3, -.9), (s * 4.25, 5.6, 5.0), (s * 4.7, 8.3, 8.3), (s * 5.0, 12.6, 9.9))]
        for k, e in enumerate((3.3, 2.5, 1.7)):
            a, z = no(*p[k + 1]), no(*p[k]); m.tubo("cabeca", f"chifre_{n}{k}", a, z, e, e, ((.35, .9, 0)[k], (.2, .9, .9)[k]), R @ np.array((0, -.3, 1.0)), dois=True, tipo="chifre")


def bracos(m):
    B = BRACO; o, c, p = (np.array(B[k]) for k in ("ombro", "cotovelo", "pulso")); m.par("braco", "peito", o); m.par("antebraco", "braco", c); m.par("mao", "antebraco", p)
    m.tubo("braco", "braco", o, c, 3.3, 3.4, (1.6, 1.5), dois=True, tipo="braco"); m.tubo("antebraco", "antebraco", c, p, 3.0, 3.1, (1.3, .8), (0, 1, 0), dois=True, tipo="braco")
    d = uni((.02, -.72, -.70)); cima = uni((0, .70, -.72)); palma = p + d * 1.9; m.tubo("mao", "palma", p - d * .3, p + d * 3.9, 3.8, 3.2, tras=-cima, dois=True, tipo="palma")
    # dois dedos na ponta da palma, em dois trechos que se curvam para baixo, e o polegar no lado de dentro
    for i, (x, g, v1, v2, v3) in enumerate(((1.12, 10, (0, -.40, -.92), (0, -.95, -.30), (0, -1, .02)), (-1.12, -10, (0, -.80, -.60), (0, -.99, .14), (0, -.86, .50)))):
        G = rot(0, 0, g); a = p + d * 3.7 + cima * .55 + np.array((x, 0, 0)); d1, d2, d3 = (G @ uni(v) for v in (v1, v2, v3)); b = a + d1 * 3.1; f = b + d2 * 3.0; n = f"dedo{i}"; m.par(n, "mao", a); m.par(n + "p", n, b)
        m.tubo(n, n, a, b, 1.7, 1.7, (.7, .75), (0, 1, -.6), dois=True, tipo="dedo"); m.tubo(n + "p", n + "p", b, f, 1.6, 1.6, (.55, 0), dois=True, tipo="dedo"); m.tubo(n + "p", f"unha{i}", f, f + d3 * 2.2, .85, .85, (.6, 0), dois=True, tipo="unha")
    a = p + d * 1.5 + cima * .9 + np.array((-1.5, 0, 0)); d1 = uni((-.55, .10, -.83)); b = a + d1 * 1.4; f = b + d1 * 3.0; m.par("polegar", "mao", a)
    m.tubo("polegar", "polegar_r", a, b, 1.7, 1.7, (.5, .3), (0, 1, 0), dois=True, tipo="braco"); m.tubo("polegar", "polegar", b, f, 1.9, 1.9, (0, 0), (0, 1, 0), dois=True, tipo="dedo"); m.tubo("polegar", "unha_p", f, f + uni((-.3, -.5, -.81)) * 2.1, .8, .8, (.7, 0), (0, 1, 0), dois=True, tipo="unha")


def patas(m):
    for k, ((_, _), g) in PERNA.items():
        P = {n: na_pata(k, *v) for n, v in PATA.items()}; w = na_pata(k, 0, 0, 1) - na_pata(k, 0, 0); f = na_pata(k, 1, 0) - na_pata(k, 0, 0); q = dict(dois=True, tras=w, tipo="pata")
        m.par("coxa_" + k, "corpo", P["quadril"]); m.par("femur_" + k, "coxa_" + k, P["coxa"]); m.par("canela_" + k, "femur_" + k, P["joelho"]); m.par("pe_" + k, "canela_" + k, P["pe"])
        m.tubo("coxa_" + k, "coxa_" + k, P["quadril"], P["coxa"], 3.4, 3.5, (.4, 1.3), **q); m.tubo("femur_" + k, "femur_" + k, P["joelho"], P["coxa"], 3.2, 3.2, (1.2, 1.1), **q)
        m.tubo("canela_" + k, "canela_" + k, P["joelho"], P["canela"], 3.45, 3.45, (1.55, .8), **q); m.tubo("canela_" + k, "tarso_" + k, P["canela"], P["tarso"], 2.85, 2.95, (.9, .8), **q); m.tubo("canela_" + k, "tornozelo_" + k, P["tarso"], P["pe"], 2.7, 2.75, (.9, .75), **q)
        # o pé, chato no chão, com duas garras para fora
        c = na_pata(k, 23.1, .83); m.caixa("pe_" + k, "pe_" + k, c, (4.6, 1.62, 3.0), ry=-g, dois=True, tipo="pe")
        for i, x in enumerate((-.85, .85)): m.tubo("pe_" + k, f"garra{i}_{k}", na_pata(k, 27.5, .32, x * 1.15), na_pata(k, 25.0, .95, x), .75, .7, (0, .5), w, dois=True, tipo="unha")


def cantos(m): return np.concatenate([c["c"] + (np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)]) * c["tam"] / 2) @ rot(*c["rot"]).T for c in m.cubos])
if __name__ == "__main__":
    m = Modelo(); P = cantos(m); print(len(m.cubos), "cubos", len(m.ossos), "ossos"); d = P.max(0) - P.min(0); print("unidades", P.min(0).round(2), P.max(0).round(2), "blocos", (d * m.escala).round(2))
