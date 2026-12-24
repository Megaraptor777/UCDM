"""
Zasworder: a pintura. Os texels que aparecem na imagem de referência saem dela (cada um é projetado pela câmera calibrada e vira a
mediana dos pixels que cobre), sem a sombra que o Blockbench põe em cada face, porque o jogo sombreia de novo. Os tons são reunidos em
paletas curtas (couro, escamas azuis e roxas, casco, metal e ferrugem) e o que a imagem não mostra continua o desenho do lado que ela mostra.

`enferrujar` pinta a segunda pele, a da fase final: o mesmo desenho, em metal enferrujado.
"""
import numpy as np
from PIL import Image

FACES = ("north", "south", "west", "east", "up", "down")
# canto 0 da textura, direção u, direção v e normal de cada face, em meias medidas da caixa
BASE = dict(north=((1, 1, -1), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), south=((-1, 1, 1), (1, 0, 0), (0, -1, 0), (0, 0, 1)),
            west=((-1, 1, -1), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), east=((1, 1, 1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
            up=((-1, 1, -1), (1, 0, 0), (0, 0, 1), (0, 1, 0)), down=((-1, -1, 1), (1, 0, 0), (0, 0, -1), (0, -1, 0)))
TROCA = dict(west="east", east="west")
COR = dict(azul=np.array([[44, 62, 72], [58, 80, 92], [72, 100, 110], [92, 124, 132]], float), roxo=np.array([[66, 42, 74], [88, 56, 96], [110, 70, 118], [136, 90, 142]], float),
           casco=np.array([[42, 36, 31], [56, 48, 41], [70, 60, 51], [86, 74, 62]], float), garra=np.array([[24, 24, 27], [36, 36, 40], [50, 50, 54]], float),
           dente=np.array([[150, 126, 96], [196, 180, 156], [222, 212, 198], [238, 232, 222]], float), boca=np.array([[62, 18, 28], [84, 26, 36], [104, 36, 44]], float), rebite=np.array([[112, 108, 106], [150, 146, 143], [178, 174, 170]], float))
FERRUGEM = np.array([[74, 40, 26], [98, 51, 30], [126, 62, 32], [152, 78, 38], [176, 98, 52]], float); ACO = np.array([[70, 66, 65], [94, 88, 86], [122, 114, 110], [150, 140, 135]], float)
OLHOS = dict(azul=np.array([[20, 104, 158], [36, 176, 208], [110, 220, 232]], float), rosa=np.array([[150, 24, 142], [204, 78, 200], [236, 142, 234]], float))

LISOS = ("braco", "umero", "coxa", "pescoco_alto", "pescoco_baixo", "peito", "quadril", "cauda1", "cauda2", "cauda3", "ponta")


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
    _, dono, lado, uv = camera.tracar(cubos); ref = np.array(Image.open(imagem).convert("RGBA")).astype(float); saida = []
    for i, c in enumerate(cubos):
        faces = {}
        for k, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f); T = np.full((h, w, 3), np.nan) if w and h else None; faces[f] = T
            if T is None: continue
            s = (dono == i) & (lado == k) & (ref[..., 3] > 250)
            if not s.any(): continue
            q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); cor = ref[s][:, :3]; idx = cel[:, 1] * w + cel[:, 0]; sombra = luz(rot(*c["rot"]) @ np.array(BASE[f][3], float))
            for t in np.unique(idx):
                m = idx == t
                for folga in (.28, .38, .46):
                    n = m & (d < folga)
                    if n.sum() >= 4: T[t // w, t % w] = np.median(cor[n], 0) / sombra; break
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
def couro(T): return (T[..., 0] > 1.12 * T[..., 1]) & (T[..., 1] > 1.12 * T[..., 2]) & (T[..., 0] > 95)
def perto_de(T, ops): return ops[(((T[..., None, :] - ops) * (1.0, 1.5, 1.2)) ** 2).sum(-1).argmin(-1)]


def perto(T):
    """Preenche o que falta com o texel conhecido mais próximo, de preferência na mesma altura."""
    f = np.isnan(T[..., 0])
    if f.all() or not f.any(): return T
    ys, xs = np.nonzero(~f); C = T.copy()
    for y, x in zip(*np.nonzero(f)): k = (np.abs(ys - y) * 2.01 + np.abs(xs - x)).argmin(); C[y, x] = T[ys[k], xs[k]]
    return C
def dobrar(a, tex):
    """As faces escondidas continuam o desenho do lado: ele dobra a quina e é simétrico, em vez de inventar outro."""
    w, h, d = tex; a = dict(a); O = a["west"]
    if np.isnan(O[..., 0]).mean() > .6: N = perto(a["north"]); O = np.where(np.isnan(O), N[:, np.minimum(np.arange(d), w - 1)], O)
    if np.isnan(O[..., 0]).all(): U = perto(a["up"]); O = np.stack([U[np.arange(d), 0]] * h)
    O = perto(O); bx = np.minimum(np.arange(w), np.arange(w)[::-1]); lim = max(1, h // 3)
    a["west"] = O; a["east"] = np.where(np.isnan(a["east"]), O[:, ::-1], a["east"])
    y = np.minimum(bx, lim - 1); gera = dict(north=O[:, np.minimum(bx % 2, d - 1)], south=O[:, d - 1 - np.minimum(bx, d - 1)], up=np.stack([O[y, z] for z in range(d)]), down=np.stack([O[h - 1 - np.minimum(bx % 2, h - 1), d - 1 - z] for z in range(d)]))
    for f, G in gera.items(): a[f] = np.where(np.isnan(a[f]), G, a[f])
    return a


def liso(T):
    """Uma face de metal sem desenho: quase uma cor só, ou toda aço, ou toda ferrugem."""
    c = T.reshape(-1, 3); f = (c[:, 0] > c[:, 2] * 1.75).mean(); return len(np.unique(c.round(), axis=0)) < 4 or not .15 <= f <= .95
def vaivem(i, n): i = np.asarray(i) % max(1, 2 * n); return np.minimum(i, 2 * n - 1 - i)       # 0 1 2 .. 2 1 0 0 1: repete sem emenda
def ferrugem_em_volta(pronto, bruto, folha, passo):
    """
    Peça de metal: a imagem mostra bem uma ou duas faces. As outras (e as que ficaram lisas) continuam o desenho da mais visível, no
    mesmo sentido do comprimento, para a ferrugem dar a volta na peça. Se nenhuma serve, vale a `folha` da família.
    """
    vis = {f: 0 if np.isnan(bruto[f][..., 0]).all() else 1 - np.isnan(bruto[f][..., 0]).mean() for f in FACES}; boas = [f for f in FACES if vis[f] >= .45 and min(pronto[f].shape[:2]) > 2 and not liso(pronto[f])]
    boas.sort(key=lambda f: -vis[f] * pronto[f].shape[0] * pronto[f].shape[1]); OPOSTA = dict(north="south", south="north", west="east", east="west", up="down", down="up")
    sentido = lambda f, em_pe: (-1 if f == "down" else 1) if em_pe else (-1 if f in ("north", "east") else 1)       # para onde o comprimento cresce em cada face
    def modelo(f):
        """O desenho deitado no comprimento, o sentido dele e, para cada coluna, de qual tirar a cor: as tampadas na imagem espelham as vizinhas."""
        R, B = (pronto[f], bruto[f]) if f else (folha, None); em_pe = R.shape[0] > R.shape[1]; n = max(R.shape[:2]); col = np.arange(n)
        if em_pe: R = R.transpose(1, 0, 2)
        if B is not None:
            V = ~np.isnan(B[..., 0]); V = V.T if em_pe else V; R = R.copy(); O = R.copy()
            for y, x in zip(*np.nonzero(~V)):       # o que outra peça tampa na imagem copia um trecho visto da mesma fileira, inteiro e sem esticar
                q = next((x + d for d in (6, -6, 9, -9, 12, -12, 4, -4, 3, -3) if 0 <= x + d < n and V[y, x + d]), None)
                if q is not None: R[y, x] = O[y, q]
            vista = (~np.isnan(B[..., 0])).mean(1 if em_pe else 0) >= .3
            rica = np.array([max(len(np.unique(R[:, p:p + 4].reshape(-1, 3).round(), axis=0)) for p in range(max(0, c - 3), min(c, n - 4) + 1)) >= 4 for c in range(n)]) if n > 4 else vista
            bom = np.nonzero(vista & rica)[0]       # o maior trecho seguido de colunas vistas e com desenho
            if len(bom) > 1:
                T = max(np.split(bom, np.nonzero(np.diff(bom) > 1)[0] + 1), key=len)
                if len(T) >= 4: col = T[0] + vaivem(col - T[0], len(T))
        return R, sentido(f or "up", em_pe), col
    if not boas:       # o trecho da folha que tem a ferrugem e o aço mais divididos, a partir de um ponto diferente em cada peça
        R = folha; n = max(max(T.shape[:2]) for T in pronto.values()); m = max(sorted(T.shape[:2])[0] for T in pronto.values()); C = R[..., 0] > R[..., 2] * 1.75
        passo = min(range(passo, passo + 2 * R.shape[1]), key=lambda p: round(np.abs([C[a:a + m][:, vaivem(np.arange(n) + p, R.shape[1])].mean() - .5 for a in (0, 2)]).max(), 1))
    novo = {}
    for k, f in enumerate(FACES):
        fonte = next((g for g in boas if g != OPOSTA[f]), boas[0]) if boas else None; R, base, col = modelo(fonte)
        h, w = pronto[f].shape[:2]; y, x = np.mgrid[0:h, 0:w]; along, cross = (y, x) if h > w else (x, y)
        if f in boas and fonte is not None:       # a face boa só troca as colunas que a imagem tampa
            R, _, col = modelo(f); T = R[:, col]; novo[f] = T.transpose(1, 0, 2) if h > w else T; continue
        if sentido(f, h > w) != base: along = max(h, w) - 1 - along
        novo[f] = R[vaivem(cross + (0 if boas else (0, 1, 0, 0, 2, 2)[k]), R.shape[0]), col[vaivem(along + (0 if boas else passo), R.shape[1])]]
    return novo


def pintar(cubos, amostras):
    """Textura RGBA de cada face de cada cubo."""
    v = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] == "pele" and c["lado"] >= 0 for T in a.values()]); v = v[~np.isnan(v[:, 0])]; PELE = paleta(v[couro(v) & (lum(v) < 200) & (v[:, 2] < 165)], 11); saida = []
    m = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] == "metal" and c["lado"] >= 0 for T in a.values()]); m = m[~np.isnan(m[:, 0]) & (lum(m) < 190)]; METAL = paleta(m, 12); FOLHA = {}
    for i, c in enumerate(cubos):
        if c["lado"] == -1: e = saida[-1]; saida.append({f: e[TROCA.get(f, f)][:, ::-1] for f in FACES}); continue
        nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; tipo = c["tipo"]; a = {f: T.copy() for f, T in amostras[i].items()}; pronto = {}; W, H, D = c["tex"]
        if tipo == "pele":
            for f, T in a.items(): T[~couro(T) & ~np.isnan(T[..., 0])] = np.nan
            if nome in LISOS:       # sem as placas da imagem, a sombra que elas faziam na pele também sai
                meio = np.nanmedian(np.concatenate([lum(T).ravel() for T in a.values()]))
                for f, T in a.items(): T[lum(T) < meio - 9] = np.nan
        if tipo in ("pele", "metal"): a = dobrar(a, c["tex"])
        for f in FACES:
            w, h = tamanho(c["tex"], f); y, x = np.mgrid[0:h, 0:w]; T = a[f]
            if tipo == "pele":
                img = perto_de(np.where(np.isnan(T), PELE[5], T), PELE)
            elif tipo == "metal":
                img = perto_de(np.where(np.isnan(T), METAL[5], T), METAL)
            else: img = desenho(tipo, nome, f, x, y, w, h)
            pronto[f] = img
        if tipo == "metal":
            familia = "gancho" if nome.startswith(("gancho", "algema")) else "lamina"
            pronto = ferrugem_em_volta(pronto, amostras[i], FOLHA.get(familia), 5 * i)
            if nome in ("lamina", "algema"): FOLHA[familia] = pronto["up"]       # a primeira peça de cada família, a maior e mais bem vista
            if nome == "gancho5": FOLHA[familia] = pronto["west"]       # a ponta continua a curva
        detalhe(nome, pronto, PELE, amostras[i])
        saida.append({f: np.concatenate([np.clip(T, 0, 255), np.full(T.shape[:2] + (1,), 255.0)], -1).round().astype(np.uint8) for f, T in pronto.items()})
    return saida, dict(pele=PELE)


def desenho(tipo, nome, f, x, y, w, h):
    """As peças de um material só têm desenho próprio e regular, no lugar da mancha que a imagem dá em peças tão pequenas."""
    p = COR.get(tipo); borda = (x == 0) | (x == w - 1)
    if tipo in ("azul", "roxo"):
        if nome == "crista":       # placas com moldura clara, como telhas subindo a cabeça
            q = (y if f in ("up", "down") else x) % 8; L = (x if f in ("up", "down") else y); lim = (w if f in ("up", "down") else h) - 1
            return p[np.where(q == 7, 0, np.where((q == 0) | (L == 0) | (L == lim), 3, np.where((q == 6) | (q == 1), 2, 1)))] if f in ("up", "down", "west", "east") else p[np.where((y == 0), 3, 1 + (x // 2) % 2)]
        t = y if f not in ("up", "down") else 0 * y + (0 if f == "up" else h - 1); return p[np.clip(3 - t * 3 // max(1, h) - (x == w - 1), 0, 3)]       # espinhos e chifres: claros na ponta, escuros na raiz
    if tipo == "casco": return p[np.clip(1 + (x // 2 + y) % 2 + (f == "up") * 1 - (y == h - 1), 0, 3)]
    if tipo == "garra": return p[np.clip(2 - (y if f != "up" else y * 0), 0, 2)]
    if tipo == "dente": return p[np.clip((y if f not in ("up", "down") else (0 * y if f == "up" else 0 * y + h * 9)) * 4 // max(1, h) + (x == 0) * 1, 0, 3)]
    if tipo == "boca": return p[(np.minimum(x, w - 1 - x) + y) % 3]
    if tipo == "rebite": return p[np.where(f == "up", np.where((x == 0) | (y == 0), 2, 1), 0)]
    raise ValueError(tipo)


def detalhe(nome, a, PELE, bruto):
    """O que precisa ficar exato: olhos, narinas, a linha da boca e as patas escuras."""
    B = COR["boca"]
    if nome == "cranio":
        W = a["west"]; h, w = W.shape[:2]; S = PELE[3]
        for cor, y, x in (("azul", 1, 4), ("azul", 3, 1), ("rosa", 4, 4), ("rosa", 6, 1)):
            W[y - 1, x:x + 2] = S; O = OLHOS[cor]; W[y, x], W[y, x + 1], W[y + 1, x], W[y + 1, x + 1] = O[1], O[0], O[0], O[2]
        a["east"][:] = W[:, ::-1]
    if nome == "focinho":
        N = a["north"]; h, w = N.shape[:2]; m = PELE[2] * .55
        for x, s in ((1, 1), (w - 2, -1)): N[1:3, x] = m; N[2:4, x + s] = m
        N[h - 1] = B[1]
        W = a["west"]; h, w = W.shape[:2]
        # a boca corre rente à gengiva, sobe num dente e termina no meio da bochecha
        for x in range(w):
            y = h - 1 if x < 4 else h - 2 if x < 6 else h - 1 if x < 9 else h - 2 - (x - 9) // 3
            W[max(2, y), x] = B[1]
        a["east"][:] = W[:, ::-1]
    if nome == "canela":
        for f in ("north", "south", "west", "east"):
            T = a[f]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; e = y >= h - 3 - (x % 2 == 0) * 1; T[e] = COR["casco"][(1 + (x // 2 + y) % 2)][e]
        a["down"][:] = COR["casco"][1]


def enferrujar(textura, cubo):
    """A mesma peça tomada pela ferrugem: o claro e o escuro do desenho ficam, em placas de dois tons; os olhos continuam acesos."""
    out = {}; W = {f: lum(T[..., :3].astype(float)) for f, T in textura.items()}; m = np.mean([w.mean() for w in W.values()]); nome = cubo["nome"].rsplit("_", 1)[0] if cubo["lado"] else cubo["nome"]; s = sum(map(ord, nome))
    for f, T in textura.items():
        h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; x = w - 1 - x if cubo["lado"] == -1 else x; g = (W[f] - m) / 30 + 2 + ((x // 3 + y // 2 + s) % 2) * .9 - .45
        img = FERRUGEM[np.clip(np.round(g), 0, 4).astype(int)]
        if nome == "cranio": c = T[..., :3].astype(int); olho = (c[..., 2] > c[..., 0] * 1.25) | (c[..., 2] > c[..., 1] * 1.5); img = np.where(olho[..., None], T[..., :3], img)
        out[f] = np.concatenate([img, T[..., 3:]], -1).round().astype(np.uint8)
    return out
