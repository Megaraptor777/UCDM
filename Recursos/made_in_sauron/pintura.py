"""
Made In Sauron: a pintura. Os texels que aparecem na imagem de referência saem dela (cada um é projetado pela câmera calibrada e
vira a mediana dos pixels que cobre), sem a sombra que o Blockbench põe em cada face, porque o jogo sombreia de novo. Os tons são
reunidos em paletas curtas (couro, ouro e garra) e o que a imagem não mostra continua o desenho do lado que ela mostra.
"""
import math
import numpy as np
from PIL import Image

FACES = ("north", "south", "west", "east", "up", "down")
# canto 0 da textura, direção u, direção v e normal de cada face, em meias medidas da caixa
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)),
            west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
TONS = dict(pele=16, ouro=9, garra=3)
VERDE = (52, 165, 57)
IGUAL = dict(mao="pe", mao_dedo1="canela", mao_dedo2="canela", mao_dedo3="canela", mao_garra1="garra1", mao_garra2="garra2", mao_garra3="garra3")     # as mãos são pintadas como os pés


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2


def amostrar(cubos, imagem):
    """Cor de cada texel que aparece na imagem (nan nos outros), sem sombra, já juntando o que o lado direito mostra ao esquerdo."""
    import camera
    from modelo import rot
    # as mãos da imagem não são as do modelo: ficam de fora
    na_imagem = []
    for c in cubos:
        n = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]
        if n in IGUAL: c = dict(c, c=np.array(c["c"]) + (0, -500, 0))
        na_imagem.append(c)
    _, dono, lado, uv = camera.tracar(na_imagem); ref = np.array(Image.open(imagem).convert("RGBA")).astype(float); saida = []
    px = camera._x, camera._y
    for i, c in enumerate(na_imagem):
        faces = {}; mao = (px[0] > 398) & (px[0] < 480) & (px[1] > 582) | (px[0] > 300) & (px[0] < 385) & (px[1] > 552)
        for k, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f); T = np.full((h, w, 3), np.nan) if w and h else None; faces[f] = T
            if T is None: continue
            s = (dono == i) & (lado == k) & (ref[..., 3] > 250) & ~mao
            if c["nome"].split("_")[0] in ("dedo1", "dedo2", "dedo3", "garra1", "garra2", "garra3", "pe", "canela", "perna") and c["lado"] == -1: s &= ~((px[0] < 530) & (px[1] > 500))      # atrás da mão da imagem
            if not s.any(): continue
            q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); cor = ref[s][:, :3]; idx = cel[:, 1] * w + cel[:, 0]
            sombra = luz(rot(*c["rot"]) @ np.array(BASE[f][3], float)) if c["tam"].min() > 0 else .6
            for t in np.unique(idx):
                m = idx == t
                for folga in (.28, .38, .46):
                    n = m & (d < folga)
                    if n.sum() >= 5: T[t // w, t % w] = np.median(cor[n], 0) / sombra; break
        saida.append(faces)
    for i, c in enumerate(cubos):       # o par direito vem logo depois do esquerdo
        if c["lado"] != 1: continue
        for f in FACES:
            a, b = saida[i][f], saida[i + 1][TROCA.get(f, f)]
            if a is not None: a[:] = np.where(np.isnan(a), b[:, ::-1], a)
    return saida


def paleta(v, n):
    """`n` cores que resumem `v` (médias móveis em matiz e claridade, partindo sempre dos mesmos quantis)."""
    peso = np.array([1.0, 1.5, 1.2]); cent = v[np.argsort(lum(v))][np.linspace(.02, .98, n).__mul__(len(v) - 1).astype(int)]
    for _ in range(60): g = (((v[:, None] - cent) * peso) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent, 0, 255)
def paletas(cubos, amostras):
    def junta(tipo): v = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] == tipo and c["lado"] >= 0 for T in a.values() if T is not None]); return v[~np.isnan(v[:, 0])]
    p = junta("pele"); p = p[(p[:, 0] > 1.7 * p[:, 1]) & (p[:, 0] > 70)]; o = junta("ouro"); o = o[(o[:, 0] - o[:, 2] > 60) & (o[:, 1] > .4 * o[:, 0])]; g = junta("garra"); g = g[(g.max(1) - g.min(1) < 40) & (lum(g) < 110)]
    return dict(pele=paleta(p, TONS["pele"]), ouro=paleta(o, TONS["ouro"]), garra=paleta(g, TONS["garra"]))


def perto(T):
    """Preenche o que falta com o texel conhecido mais próximo, de preferência na mesma altura."""
    f = np.isnan(T[..., 0])
    if f.all() or not f.any(): return T
    ys, xs = np.nonzero(~f); C = T.copy()
    for y, x in zip(*np.nonzero(f)): k = (np.abs(ys - y) * 2.01 + np.abs(xs - x)).argmin(); C[y, x] = T[ys[k], xs[k]]
    return C
def dobrar(a, tex):
    """As faces escondidas continuam o desenho do lado: ele dobra a quina e é simétrico, em vez de inventar outro."""
    w, h, d = tex; a = dict(a)
    if a["west"] is None: return {f: None if T is None else perto(T) for f, T in a.items()}
    O = a["west"]
    if np.isnan(O[..., 0]).mean() > .6 and a["north"] is not None: N = perto(a["north"]); O = np.where(np.isnan(O), N[:, np.minimum(np.arange(d), w - 1)], O)
    O = perto(O); bx = np.minimum(np.arange(w), np.arange(w)[::-1]); lim = max(1, h // 3)
    a["west"] = O; a["east"] = np.where(np.isnan(a["east"]), O[:, ::-1], a["east"])
    if w:
        y = np.minimum(bx, lim - 1); gera = dict(north=O[:, np.minimum(bx % 2, d - 1)], south=O[:, d - 1 - np.minimum(bx, d - 1)], up=np.stack([O[y, z] for z in range(d)]), down=np.stack([O[h - 1 - np.minimum(bx % 2, h - 1), d - 1 - z] for z in range(d)]))
        for f, G in gera.items(): a[f] = np.where(np.isnan(a[f]), G, a[f])
    return a


def pintar(cubos, amostras):
    """Textura RGBA de cada face de cada cubo."""
    pal = paletas(cubos, amostras); saida = []; nomes = {c["nome"]: i for i, c in enumerate(cubos)}
    boca = np.array([[70, 14, 16], [88, 20, 22], [104, 30, 32]], float)
    for i, c in enumerate(cubos):
        if c["lado"] == -1:
            e = saida[-1]; saida.append({f: (None if e[TROCA.get(f, f)] is None else e[TROCA.get(f, f)][:, ::-1]) for f in FACES}); continue
        nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; tipo = c["tipo"]; a = {f: (None if T is None else T.copy()) for f, T in amostras[i].items()}
        if nome in IGUAL:
            j = nomes[IGUAL[nome] + "_e"]; b = dobrar(amostras[j], cubos[j]["tex"])
            for f in FACES: h, w = a[f].shape[:2]; o = b[f]; a[f] = o[(np.arange(h) * o.shape[0] // h)][:, np.arange(w) * o.shape[1] // w]
        if tipo == "pele":       # dentes e sombras da boca pintados por cima do couro na imagem
            for f, T in a.items():
                if T is not None and nome not in ("focinho", "cranio", "queixo"): T[~((T[..., 0] > 1.7 * T[..., 1]) & (T[..., 0] > 70))] = np.nan
            for f, T in a.items():
                if T is not None and nome in ("focinho", "cranio", "queixo"): T[(T[..., 0] <= 1.7 * T[..., 1]) & (T[..., 0] >= T[..., 1]) & ((T.max(-1) >= 85) | (nome == "queixo"))] = np.nan      # os dentes são cubos
            if nome.startswith("pesc"):       # a sombra da mandíbula na garganta
                for f in ("north", "down", "west"): T = a[f]; v = lum(T); T[(v < (.72 if f != "west" else 0) * np.nanmedian(v)) | (T[..., 0] > 235) & (T[..., 1] < 66)] = np.nan
            if nome == "quadril":       # quase todo atrás da coxa: continua o desenho do peito
                O = perto(amostras[nomes["peito"]]["west"]); h, w = a["west"].shape[:2]; a["west"] = O[:, ::-1][:h, :w].copy(); a["north"][:] = np.nan; a["up"][:] = np.nan
        olhos = None
        if nome == "cranio":       # os dois texels do olho, verdes; nada em volta herda a cor deles
            T = a["west"]; olhos = (T[..., 1] > 1.4 * T[..., 0]) & (T[..., 1] > 90) | (T.max(-1) < 85); T[olhos] = np.nan; a["east"][:] = np.nan
        a = dobrar(a, c["tex"]) if tipo in ("pele", "ouro", "garra") else a; pronto = {}
        for f in FACES:
            T = a[f]
            if T is None: pronto[f] = None; continue
            h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; vaz = np.isnan(T[..., 0])
            if tipo == "dente": img = np.where(((y % 2 == 0) == (nome.startswith("dente_baixo")))[..., None], (255, 250, 234), (222, 214, 192)).astype(float)
            elif tipo == "garra":       # mais clara onde sai do dedo, mais escura na ponta
                ponta = dict(west=x, east=w - 1 - x, up=y, down=h - 1 - y, north=0 * x, south=0 * x + 9)[f] if nome in ("garra1", "garra2", "garra3") else dict(up=0 * y + 9, down=0 * y).get(f, h - 1 - y)
                img = pal["garra"][np.minimum(ponta, 2)]
            elif tipo == "escuro": img = boca[(np.minimum(x, w - 1 - x) + y) % 3]
            else:
                ops = pal[tipo]; T = np.where(vaz[..., None], ops[len(ops) // 2], T); img = ops[(((T[..., None, :] - ops) * (1.0, 1.5, 1.2)) ** 2).sum(-1).argmin(-1)]
                if nome in ("focinho", "cranio"):      # as narinas e os olhos ficam com a cor da imagem
                    img = np.where(((T.max(-1) < 85) & (nome == "focinho"))[..., None], (38, 6, 10), img)
                    if olhos is not None and f in ("west", "east"): img = np.where((olhos if f == "west" else olhos[:, ::-1])[..., None], np.array(VERDE) / .85, img)
            alfa = np.full((h, w, 1), 255.0)
            if c["mascara"]:
                m = np.array([[ch == "#" for ch in l.ljust(w)] for l in c["mascara"]]); alfa = (m[:, ::-1] if f in ("east", "south") else m)[..., None] * 255.0
            pronto[f] = np.concatenate([np.clip(img, 0, 255), alfa], -1).round().astype(np.uint8)
        saida.append(pronto)
    return saida, pal
