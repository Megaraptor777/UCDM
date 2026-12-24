"""
Pyrotitan: a pintura. Cada texel que aparece na imagem de referência sai dela: as quatro câmeras calibradas o projetam em cada vista e ele
vira a mediana dos pixels que cobre na que o mostra melhor, sem a sombra que o Blockbench põe em cada face, porque o jogo sombreia de novo.
Os dois lados são o mesmo desenho (média dos dois, como num espelho), os tons são reunidos em paletas curtas (couro, chifre, pano, metal) e
o que a imagem não mostra continua o desenho da face vizinha. Olhos, narinas, rachaduras do peito e garras são desenhados por nome.
"""
import os
import numpy as np
from PIL import Image

AQUI = os.path.dirname(os.path.abspath(__file__))
FACES = ("north", "south", "west", "east", "up", "down")
# canto 0 da textura, direção u, direção v e normal de cada face, em meias medidas da caixa
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)),
            west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
AMARELO = (255, 214, 72); NARINA = (14, 4, 6)
TONS = dict(pele=14, cinto=5, fivela=5)
# o que é quase preto na imagem perde o desenho na compressão dela: aqui os tons são fixos, do escuro ao claro
FIXAS = {k: np.array(v, float) for k, v in dict(chifre=((36, 28, 30), (48, 38, 41), (62, 50, 54), (80, 66, 72)), dedo=((30, 23, 27), (40, 31, 36), (52, 41, 46), (68, 54, 60)), casco=((28, 20, 23), (44, 32, 36), (66, 49, 54), (92, 70, 76)),
         focinho=((58, 34, 36), (76, 46, 46), (94, 60, 59), (112, 76, 73)), pano=((42, 29, 21), (56, 39, 29), (72, 51, 38), (88, 64, 49))).items()}
FAMILIA = dict(pele="pele", sobrancelha="pele", pe="pele", espinho="pele", chifre="chifre", chifre_ponta="chifre", pano="pano", cinto="cinto", fivela="fivela", dedo="dedo", casco="casco", focinho="focinho")


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def vermelho(T): return (T[..., 0] > 1.75 * T[..., 1]) & (T[..., 0] > 55)
def vivo(T): return (T[..., 0] > 2.3 * T[..., 1]) | (T[..., 0] - T[..., 1] > 62)


def amostrar(cubos, imagem=os.path.join(AQUI, "referencia.png")):
    """Cor de cada texel que aparece em alguma vista (nan nos outros), sem sombra e simétrica."""
    import camera
    ref = np.array(Image.open(imagem).convert("RGB")).astype(float); fundo = ref.max(-1) < 34
    saida = [{f: np.full(tamanho(c["tex"], f)[::-1] + (3,), np.nan) for f in FACES} for c in cubos]; peso = [{f: np.zeros(tamanho(c["tex"], f)[::-1]) for f in FACES} for c in cubos]
    for v in camera.VISTAS:
        camera.vista(v); _, dono, lado, uv = camera.tracar()
        for i in np.unique(dono[(dono >= 0) & (dono < len(cubos))]):
            for k, f in enumerate(FACES):
                s = (dono == i) & (lado == k) & ~fundo
                if s.sum() < 6: continue
                w, h = tamanho(cubos[i]["tex"], f); q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); cor = ref[s]; idx = cel[:, 1] * w + cel[:, 0]; sombra = luz(camera.face_mundo(cubos[i], f)[3])
                for t in np.unique(idx):
                    m = idx == t; n = int(m.sum()); n = n * .4 if v == "tres" else n; y, x = t // w, t % w
                    if n < 5 or n <= peso[i][f][y, x]: continue
                    b = m & (d < .34); b = b if b.sum() >= 3 else m; saida[i][f][y, x] = np.median(cor[b], 0) / sombra; peso[i][f][y, x] = n
    for i, c in enumerate(cubos):
        def junta(A, B, a, b):       # média pesada de dois texels espelhados
            p = np.where(np.isnan(A[..., 0]), 0, a), np.where(np.isnan(B[..., 0]), 0, b); t = p[0] + p[1]
            with np.errstate(invalid="ignore", divide="ignore"): return np.where((t > 0)[..., None], (np.nan_to_num(A) * p[0][..., None] + np.nan_to_num(B) * p[1][..., None]) / t[..., None], np.nan)
        if c["lado"] == 1:
            for f in FACES: g = TROCA.get(f, f); saida[i][f] = junta(saida[i][f], saida[i + 1][g][:, ::-1], peso[i][f], peso[i + 1][g][:, ::-1])
        elif c["lado"] == 0:
            a, p = dict(saida[i]), dict(peso[i])
            for f in FACES: g = TROCA.get(f, f); saida[i][f] = junta(a[f], a[g][:, ::-1], p[f], p[g][:, ::-1])
    return saida


def paleta(v, n):
    """`n` cores que resumem `v`, partindo sempre dos mesmos quantis de claridade."""
    peso = np.array([1.0, 1.4, 1.2]); cent = v[np.argsort(lum(v))][(np.linspace(.03, .97, n) * (len(v) - 1)).astype(int)]
    for _ in range(60): g = (((v[:, None] - cent) * peso) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent[np.argsort(lum(cent))], 0, 255)
def paletas(cubos, amostras):
    out = dict(FIXAS)
    for fam, n in TONS.items():
        v = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if FAMILIA.get(c["tipo"]) == fam and c["lado"] >= 0 for T in a.values()]); v = v[~np.isnan(v[:, 0])]; v = v[vermelho(v)] if fam == "pele" else v[~vivo(v)]; out[fam] = paleta(v, n)
    return out


def perto(T):
    """Preenche o que falta com o texel conhecido mais próximo, de preferência na mesma altura."""
    f = np.isnan(T[..., 0])
    if f.all() or not f.any(): return T
    ys, xs = np.nonzero(~f); C = T.copy()
    for y, x in zip(*np.nonzero(f)): k = (np.abs(ys - y) * 2.01 + np.abs(xs - x)).argmin(); C[y, x] = T[ys[k], xs[k]]
    return C
def dobrar(a, tex):
    """As faces escondidas continuam o desenho da vizinha mais conhecida, dobrando a quina."""
    w, h, d = tex; a = {f: T.copy() for f, T in a.items()}; sabe = {f: (~np.isnan(T[..., 0])).mean() for f, T in a.items()}
    lado = max(("north", "south", "west", "east"), key=lambda f: sabe[f])
    if sabe[lado] == 0:
        topo = max(("up", "down"), key=lambda f: sabe[f])
        if sabe[topo] == 0: return a
        T = perto(a[topo]); a[lado] = np.repeat(T[-1:], h, 0) if lado in ("north", "south") else np.repeat(T[:, :1].transpose(1, 0, 2), h, 0)
    O = perto(a[lado]); a[lado] = O; larg = O.shape[1]
    for f in ("north", "south", "west", "east"):
        n = a[f].shape[1]
        if sabe[f] < .25: esc = np.minimum(np.arange(n), np.arange(n)[::-1]); G = O[:, np.minimum(esc, larg - 1)]; a[f] = np.where(np.isnan(a[f]), G, a[f])
        a[f] = perto(a[f])
    for f, linha in (("up", 0), ("down", h - 1)):
        if sabe[f] < .25:
            G = np.stack([a["north"][linha, ::-1] if z < d / 2 else a["south"][linha] for z in range(d)]); G = G if f == "up" else G[::-1]; a[f] = np.where(np.isnan(a[f]), G, a[f])
        a[f] = perto(a[f])
    return a


def membrana(m):
    """A pele da asa: quase preta perto do punho e avermelhada na barra, com o vermelho subindo em faixas regulares; a barra é recortada em arcos."""
    w, h = m.tex; y, x = np.mgrid[0:h, 0:w]; f = y / (h - 1); cor = np.array([(34, 27, 25), (46, 27, 27), (62, 26, 30), (82, 27, 35), (100, 31, 39)], float); sobe = np.array([0, .10, .19, .10, 0, .06, .13])[x % 7]
    n = np.clip(np.floor((f - .44 + sobe) / .13), 0, 4).astype(int); u = (x + .5) / w; arco = 1.5 + 5.5 * np.sin(np.pi * u) ** .8 - 2.4 * (np.abs(x - w // 2) < 1.5) - 1.0 * (x % 4 == 0); fica = y < h - np.round(np.maximum(arco, 0))
    return np.concatenate([cor[n], np.where(fica, 255.0, 0)[..., None]], -1).astype(np.uint8)


def pintar(cubos, amostras=None, pal=None):
    """Textura RGBA de cada face de cada cubo."""
    amostras = amostras or amostrar(cubos); pal = pal or paletas(cubos, amostras); saida = []
    boca = np.array([[70, 12, 16], [92, 18, 22], [116, 26, 32]], float); garra = np.array([[70, 60, 66], [48, 40, 46], [30, 25, 30], [18, 15, 19]], float); pelo = np.array([[24, 24, 27], [36, 36, 40], [50, 50, 55]], float)
    for i, c in enumerate(cubos):
        if c["lado"] == -1: e = saida[-1]; saida.append({f: e[TROCA.get(f, f)][:, ::-1] for f in FACES}); continue
        nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; tipo = c["tipo"]; fam = FAMILIA.get(tipo); a = {f: T.copy() for f, T in amostras[i].items()}; marca = {}
        if fam:
            for f, T in a.items():
                sabe = ~np.isnan(T[..., 0]); marca[f] = ~vermelho(T) & sabe; T[marca[f] if fam == "pele" else vivo(T) & sabe] = np.nan
            if tipo == "focinho":
                for f in ("up", "west", "east", "south", "down"): a[f] = np.where(vermelho(amostras[i][f])[..., None], amostras[i][f], np.nan)
            a = dobrar(a, c["tex"])
        pronto = {}
        for f in FACES:
            w, h = tamanho(c["tex"], f); y, x = np.mgrid[0:h, 0:w]; desce = f in ("north", "south", "west", "east")
            if tipo == "garra": img = garra[np.clip(np.floor(y / h * 4) if desce else np.full_like(y, 0 if f == "up" else 3), 0, 3).astype(int)]
            elif tipo == "pelo": img = pelo[(x + y * 2) % 3]
            elif tipo == "boca": img = boca[(np.minimum(x, w - 1 - x) + y) % 3]
            elif tipo in ("chifre", "chifre_ponta"):       # anéis em volta do chifre, mais claro em cima
                k = (y % 3 == 0) * 1 + (np.minimum(x, w - 1 - x) == 0) * -1 + 1 + (f == "north") * 1 if desce else np.full_like(y, 2); img = pal["chifre"][np.clip(k + (tipo == "chifre_ponta"), 0, 3)]
            elif tipo == "casco": img = pal["casco"][np.clip(3 - y - (x == w - 1) * (f == "north"), 0, 3) if desce else np.full_like(y, 2 if f == "up" else 0)]
            elif tipo == "dedo": img = pal["dedo"][np.where(y % 4 == 1, 3, np.where(y % 4 == 3, 0, 1 + (x % 2 == 0))) if desce else np.full_like(y, 1)]
            elif tipo == "pano":       # fios da trama, mais escuros na barra
                i_ = int(nome[-1]); k = 1 + (x + i_) % 2 + (y % 5 == i_ % 5) * 1 - (y >= h - 2) * 1 - (y % 5 == (i_ + 2) % 5) * 1; img = pal["pano"][np.clip(k, 0, 3) if desce else np.zeros_like(y)]
            else:
                ops = pal["pele"] if tipo == "focinho" and f != "north" else pal[fam]; T = a[f]; T = np.where(np.isnan(T), ops[len(ops) // 2], T); img = ops[(((T[..., None, :] - ops) * (1.0, 1.4, 1.2)) ** 2).sum(-1).argmin(-1)]
            pronto[f] = np.concatenate([np.clip(img, 0, 255), np.full((h, w, 1), 255.0)], -1).round().astype(np.uint8)
        detalhes(nome, c, pronto, marca); saida.append(pronto)
    return saida


def detalhes(nome, c, t, marca):
    """O que tem lugar certo: olhos, narinas e as rachaduras negras do peito."""
    if nome == "rosto":
        T = t["north"]; w = T.shape[1]
        for x in (1, 2, w - 2, w - 3): T[LINHA_OLHO, x, :3] = AMARELO
        for x in (0, w - 1): T[LINHA_OLHO, x, :3] = NARINA
    if nome == "focinho":
        T = t["north"]; w = T.shape[1]
        for x in (0, 1, w - 1, w - 2): T[1, x, :3] = NARINA
        for x in (1, w - 2): T[2, x, :3] = NARINA
    if nome == "pe":
        for f in ("north", "south", "west", "east"): T = t[f]; T[-1, :, :3] = (46, 26, 28)
    if nome == "peito":
        T = t["north"]; w = T.shape[1]
        for y, xs in RACHA.items():
            for x in xs:
                for k in (x, w - 1 - x): T[y, k, :3] = (44, 32, 32) if (x + y) % 2 else (62, 47, 45)
LINHA_OLHO = 1
# as rachaduras negras do peito, transcritas da vista de frente: linha -> colunas (o outro lado é o espelho); acesas, são os veios de magma
RACHA = {0: (1, 2), 1: (2, 3), 2: (3, 4), 3: (4, 5, 6, 7), 4: (8,), 5: (8,), 6: (9,), 7: (8,), 8: (1, 2, 7), 9: (2, 3, 7)}
