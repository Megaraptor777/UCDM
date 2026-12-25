"""
Scathrax: a pintura. Cada texel que aparece numa das quatro vistas da imagem sai dela: vira a mediana dos pixels que cobre, sem a sombra que o
Blockbench põe em cada face (o jogo sombreia de novo). Os dois lados do corpo são lidos separados, porque as manchas de sangue dele não são
simétricas. O que a imagem não mostra continua o que aparece: primeiro o mesmo texel do outro lado do corpo, depois a face oposta, depois a face
vizinha dobrando a quina. No fim tudo é reunido numa paleta só.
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
OPOSTA = dict(north="south", south="north", west="east", east="west")
FOLHA = ("membrana", "pano")
NCOR = 40


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def engorda(m, n):
    for _ in range(n): k = m.copy(); k[1:] |= m[:-1]; k[:-1] |= m[1:]; k[:, 1:] |= m[:, :-1]; k[:, :-1] |= m[:, 1:]; m = k
    return m
def fundo(c): c = np.asarray(c, float); return (lum(c) > 165) & (np.ptp(c, axis=-1) < 26)


def amostrar(cubos, imagem=os.path.join(AQUI, "referencia.png")):
    """Cor de cada texel que aparece na imagem (nan nos outros); nas folhas, -1 onde se vê o fundo por elas."""
    import camera
    ref = np.array(Image.open(imagem).convert("RGB")).astype(float); F = fundo(ref); halo = engorda(F, 3); halo1 = engorda(F, 1) & ~F; soma = [{f: np.zeros(tamanho(c["tex"], f)[::-1]) for f in FACES} for c in cubos]; saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]
    for v in camera.VISTAS:
        cam = camera.da_imagem(v); _, dono, lado, uv = camera.tracar(cam, cubos); D = dono * 6 + lado; borda = np.zeros(D.shape, bool); h, w = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]
        for k in range(2): borda[:, 1 + k:] |= h[:, :h.shape[1] - k]; borda[:, :-1 - k] |= h[:, k:]; borda[1 + k:] |= w[:w.shape[0] - k]; borda[:-1 - k] |= w[k:]
        x0, x1 = camera.VISTAS[v][3]; dono[:, :x0] = -1; dono[:, x1:] = -1; s = np.nonzero(dono >= 0); ch = D[s]; o = np.argsort(ch, kind="stable"); ch = ch[o]; uvs, cores, bs, fs, hs, h1 = uv[s][o], ref[s][o], borda[s][o], F[s][o], halo[s][o], halo1[s][o]
        for t in np.unique(ch):
            i, f = t // 6, FACES[t % 6]; c = cubos[i]; p = slice(*np.searchsorted(ch, (t, t + 1))); w_, h_ = tamanho(c["tex"], f); q = uvs[p] * (w_, h_); cel = np.minimum(np.floor(q).astype(int), (w_ - 1, h_ - 1)); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w_ + cel[:, 0]; som = luz(camera.face_mundo(c, f)[3])
            for k in np.unique(idx):
                m = (idx == k) & ~bs[p] & ~(h1[p] if c["tipo"] in FOLHA else hs[p])
                if m.sum() < 5: continue
                b = m & (d < .33); b = b if b.sum() >= 4 else m; q_ = cores[p][b]; y, x = k // w_, k % w_; bg = fs[p][b].mean()
                if m.sum() <= soma[i][f][y, x]: continue
                if bg > .5:
                    if c["tipo"] in FOLHA: saida[i][f][y, x] = -1; soma[i][f][y, x] = m.sum()
                else: saida[i][f][y, x] = np.median(q_[~fs[p][b]], 0) / som; soma[i][f][y, x] = m.sum()
    return saida


def paleta(v, n):
    """`n` cores que resumem `v` (médias móveis, partindo sempre dos mesmos pontos)."""
    k = v[np.argsort(lum(v) + 1.5 * (v[:, 0] - v[:, 1]))]; cent = k[(np.linspace(.004, .996, n) * (len(v) - 1)).astype(int)]
    for _ in range(80): g = ((v[:, None] - cent) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent, 0, 255)
def quantiza(T, P): return P[((T[..., None, :] - P) ** 2).sum(-1).argmin(-1)]


def completa(a):
    """O que a imagem não mostra numa caixa: a face oposta e, sem ela, a face vizinha dobrada pela quina."""
    a = {f: T.copy() for f, T in a.items()}; sabe = {f: ~np.isnan(T[..., 0]) for f, T in a.items()}
    if not any(m.any() for m in sabe.values()): return None
    def dentro(T):       # buracos de uma face que aparece em parte: o texel conhecido mais perto, de preferência na mesma coluna
        m = ~np.isnan(T[..., 0]); ys, xs = np.nonzero(m)
        for y, x in zip(*np.nonzero(~m)): k = (np.abs(ys - y) + 1.8 * np.abs(xs - x)).argmin(); T[y, x] = T[ys[k], xs[k]]
    for f in FACES:
        if f in OPOSTA: m = np.isnan(a[f][..., 0]); a[f][m] = a[OPOSTA[f]][:, ::-1][m]
    for f in FACES:
        if sabe[f].any() or f in OPOSTA and sabe[OPOSTA[f]].any(): dentro(a[f])
    lados = [f for f in ("north", "south", "west", "east") if not np.isnan(a[f]).any()]
    if not lados:       # só a tampa aparece
        T = a["up"] if sabe["up"].any() else a["down"]; dentro(T)
        for f in ("north", "south", "west", "east"): h, w = a[f].shape[:2]; a[f][:] = T[np.minimum(np.arange(h), T.shape[0] - 1)[:, None], np.minimum(np.arange(w), T.shape[1] - 1)[None]]
    else:
        for f in ("north", "south", "west", "east"):
            if not np.isnan(a[f]).any(): continue
            T = a[lados[0]]; w = a[f].shape[1]; a[f][:] = T[:, np.minimum(np.arange(w), T.shape[1] - 1)]
    for f, y in (("up", 0), ("down", -1)):
        T = a[f]; h, w = T.shape[:2]
        if np.isnan(T).all():
            for j in range(h): T[j] = a["north" if j < h / 2 else "south"][y, ::-1][:w] if a["north"].shape[1] == w else a["north"][y, 0]
        else: dentro(T)
    return a


RASGO = (0, 1, 3, 2, 0, 0, 2, 4, 5, 3, 1, 0, 1, 1, 3, 4, 2, 0, 2, 5, 6, 4, 1, 0, 3, 2)
def folhas(cubos, am):
    """Panos e membranas: o que o corpo tapa é preenchido pela mesma folha do outro lado e depois pela coluna; nada de furo que a imagem não tenha."""
    nome = {c["nome"]: i for i, c in enumerate(cubos)}; out = {}
    for i, c in enumerate(cubos):
        if c["tipo"] not in FOLHA or c["lado"] == -1: continue
        pedacos = [am[i]["south"], am[i]["north"][:, ::-1]] if c["tipo"] == "membrana" else [am[i]["north"][:, ::-1], am[i]["south"]]
        if c["lado"]: j = nome[c["nome"][:-2] + "_d"]; pedacos += [p[:, ::-1] for p in ([am[j]["south"], am[j]["north"][:, ::-1]] if c["tipo"] == "membrana" else [am[j]["north"][:, ::-1], am[j]["south"]])]
        T = pedacos[0].copy()
        for p in pedacos[1:]: m = np.isnan(T[..., 0]); T[m] = p[m]
        if c["tipo"] == "membrana":       # perto da espinha a imagem mostra costelas, cinto e saia: ali só vale o que for vermelho; e ela afina para a ponta
            h, w = T.shape[:2]; y0, y1, x0, x1 = (420, 552, 14, 172) if c["nome"] == "membrana1_e" else (540, 757, 10, 180); Y, X = np.mgrid[0:h, 0:w]; Y = y0 + (Y + .5) * (y1 - y0) / h; X = x1 - (X + .5) * (x1 - x0) / w
            limite = np.interp(Y, (420, 560, 610, 655, 757), (0, 0, 34, 80, 96)); T[(X < 95) & (T[..., 0] >= 0) & (T[..., 0] < 1.8 * T[..., 1] + 12)] = np.nan; T[(X < 80) & (T[..., 0] < 0)] = np.nan
        cor = T.copy(); cor[cor[..., 0] < 0] = np.nan; ys, xs = np.nonzero(~np.isnan(cor[..., 0]))
        for y, x in zip(*np.nonzero(np.isnan(cor[..., 0]))): k = (np.abs(ys - y) + 2.5 * np.abs(xs - x)).argmin(); cor[y, x] = cor[ys[k], xs[k]]
        fica = ~(T[..., 0] < 0)
        if c["tipo"] == "membrana": fica &= X >= limite
        if c["tipo"] == "membrana":       # a borda junto da espinha é a de trás quando a asa abre: rasgada como a barra
            for y in range(len(fica)): u = np.nonzero(fica[y])[0]; r = RASGO[(y + 5 * (c["nome"] == "membrana1_e")) % len(RASGO)]; fica[y, u[len(u) - r:]] = False
            solto = fica.copy(); solto[:, 0] = False; vez = [(y, 0) for y in range(len(fica)) if fica[y, 0]]       # um farrapo que não chega até o osso cairia
            while vez:
                y, x = vez.pop()
                for y2, x2 in ((y + 1, x), (y - 1, x), (y, x + 1), (y, x - 1)):
                    if 0 <= y2 < len(solto) and 0 <= x2 < solto.shape[1] and solto[y2, x2]: solto[y2, x2] = False; vez.append((y2, x2))
            fica &= ~solto
        out[i] = (cor, fica)
    return out


OLHO = ("gggggg", "gmmmgg", "gddDgg", "gBBDgg", "gggggg")       # da frente para trás, visto do lado esquerdo dele
FOCINHO = ("ggggggg", "gefeefg", "gfgfgfg", "gefeegg", "ggggggg")
TINTA = dict(m=(126, 34, 44), d=(74, 8, 16), D=(48, 4, 10), B=(255, 92, 74), e=(38, 28, 40), f=(74, 64, 68))
def detalhes(nome, faces):
    """O que é pequeno demais para a amostragem: o olho no fundo da órbita, com os dois texels acesos, os furos do focinho, a testa manchada e o espinho vermelho do joelho."""
    def carimba(f, mapa, vira):
        T = faces[f]
        for y, l in enumerate(mapa):
            for x, k in enumerate(l[::-1] if vira else l):
                if k in TINTA: T[y, x, :3] = TINTA[k]
    if nome == "face_e": carimba("west", OLHO, False)
    if nome == "face_d": carimba("east", OLHO, True)
    if nome == "focinho": carimba("west", FOCINHO, False); carimba("east", FOCINHO, True)
    if nome[:-2] == "esporao_j":
        for f, T in faces.items():
            for y in range(T.shape[0]): T[y, :, :3] = ((168, 30, 38), (122, 20, 30), (70, 12, 22))[min(y, 2)] if f not in ("up", "down") else (168, 30, 38)


def pintar(cubos, amostras=None):
    """Textura RGBA de cada face de cada cubo."""
    am = amostras or amostrar(cubos); nome = {c["nome"]: i for i, c in enumerate(cubos)}; F = folhas(cubos, am); a = []
    for i, c in enumerate(cubos):       # cada lado do corpo aproveita o que só o outro mostra
        a.append({f: T.copy() for f, T in am[i].items()})
        if c["lado"] and c["tipo"] not in FOLHA:
            j = nome[c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")]
            for f, T in a[i].items(): m = np.isnan(T[..., 0]); T[m] = am[j][TROCA.get(f, f)][:, ::-1][m]
    v = np.concatenate([T.reshape(-1, 3) for x, c in zip(a, cubos) if c["tipo"] not in FOLHA for T in x.values()] + [cor[fica] for cor, fica in F.values()]); P = paleta(v[~np.isnan(v[:, 0])], NCOR); saida = []
    for i, c in enumerate(cubos):
        vazio = {f: np.zeros((*tamanho(c["tex"], f)[::-1], 4), np.uint8) for f in FACES}
        if c["tipo"] in FOLHA:
            j = i if c["lado"] != -1 else nome[c["nome"][:-2] + "_e"]; cor, fica = F[j]; img = np.concatenate([quantiza(cor, P), fica[..., None] * 255.0], -1).round().astype(np.uint8)
            if c["lado"] == -1: img = img[:, ::-1]
            saida.append(dict(vazio, south=img, north=img[:, ::-1])); continue
        k = completa(a[i])
        if k is None:       # um dente escondido atrás do bico: a cor é a dos outros da mesma espécie
            cor = np.nanmedian(np.concatenate([T.reshape(-1, 3) for x, d in zip(a, cubos) if d["tipo"] == c["tipo"] for T in x.values()]), 0)
            if np.isnan(cor).any(): raise ValueError("nada desta peça aparece na imagem: " + c["nome"])
            k = {f: np.broadcast_to(cor, T.shape).copy() for f, T in a[i].items()}
        saida.append({f: np.concatenate([quantiza(T, P), np.full((*T.shape[:2], 1), 255.0)], -1).round().astype(np.uint8) for f, T in k.items()}); detalhes(c["nome"], saida[-1])
    return saida
