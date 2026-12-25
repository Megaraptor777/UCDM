"""
Dryoskel: a pintura. Cada texel que aparece numa das três vistas retas da imagem sai dela: vira a mediana dos pixels que cobre, sem a sombra que o
Blockbench põe em cada face (o jogo sombreia de novo). Os dois lados do corpo são lidos separados, porque o musgo dele não é simétrico. O que a
imagem não mostra continua o que aparece: primeiro o mesmo texel do outro lado do corpo, depois a face oposta, depois a face vizinha dobrando a
quina. As folhagens são folhas furadas: só fica o que na imagem é folha. O rosto no fundo do capuz, os ocos, os dentes, o leque e o cipó, miúdos
demais para a amostragem, são carimbados. No fim tudo é reunido numa paleta só.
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
FOLHA = ("folha",)
NCOR = 44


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


def verde(c): c = np.asarray(c, float); return (c[..., 1] > 1.03 * c[..., 0]) & (c[..., 1] > c[..., 2])


FORA = ("lamina", "cabo")        # a foice não está na imagem
VERDES = ("copa", "capa", "cortina", "cortina2", "tufo", "veu")
def amostrar(cubos, imagem=os.path.join(AQUI, "referencia.png")):
    """Cor de cada texel que aparece na imagem (nan nos outros). Uma folha na frente do corpo só o tapa onde a imagem é verde."""
    import camera
    ref = np.array(Image.open(imagem).convert("RGB")).astype(float); F = fundo(ref); halo = engorda(F, 3); G = verde(ref); saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]; soma = [{f: np.zeros(tamanho(c["tex"], f)[::-1]) for f in FACES} for c in cubos]
    corpo = [i for i, c in enumerate(cubos) if c["tipo"] not in FOLHA + FORA]; so = [cubos[i] for i in corpo]
    for v in camera.VISTAS:
        cam = camera.da_imagem(v); prof, dono, lado, uv = camera.tracar(cam, so); pf, df, _, _ = camera.tracar(cam, [c for c in cubos if c["tipo"] in FOLHA]); dono[(pf < prof) & G] = -1
        D = dono * 6 + lado; borda = np.zeros(D.shape, bool); h, w = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]
        for k in range(1): borda[:, 1 + k:] |= h[:, :h.shape[1] - k]; borda[:, :-1 - k] |= h[:, k:]; borda[1 + k:] |= w[:w.shape[0] - k]; borda[:-1 - k] |= w[k:]
        x0, x1 = camera.VISTAS[v][3]; dono[:, :x0] = -1; dono[:, x1:] = -1; s = np.nonzero(dono >= 0); ch = D[s]; o = np.argsort(ch, kind="stable"); ch = ch[o]; uvs, cores, bs, hs = uv[s][o], ref[s][o], borda[s][o], halo[s][o]
        for t in np.unique(ch):
            i, f = corpo[t // 6], FACES[t % 6]; c = cubos[i]; p = slice(*np.searchsorted(ch, (t, t + 1))); w_, h_ = tamanho(c["tex"], f); q = uvs[p] * (w_, h_); cel = np.minimum(np.floor(q).astype(int), (w_ - 1, h_ - 1)); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w_ + cel[:, 0]; som = luz(camera.face_mundo(c, f)[3])
            for k in np.unique(idx):
                m = (idx == k) & ~bs[p] & ~hs[p]
                if m.sum() < 4: continue
                b = m & (d < .36); b = b if b.sum() >= 3 else m; y, x = k // w_, k % w_
                if m.sum() <= soma[i][f][y, x]: continue
                saida[i][f][y, x] = np.median(cores[p][b], 0) / som; soma[i][f][y, x] = m.sum()
    return saida


def folhas(cubos, imagem=os.path.join(AQUI, "referencia.png")):
    """Folhagens: a cor e onde há folha, lidas no centro de cada texel na vista que mais as mostra; o que o corpo tapa copia o texel mais perto."""
    import camera
    ref = np.array(Image.open(imagem).convert("RGB")).astype(float); F = fundo(ref); tr = {v: (camera.da_imagem(v),) + camera.tracar(camera.da_imagem(v), [c for c in cubos if c["tipo"] not in FORA]) for v in camera.VISTAS}; out = {}
    for i, c in enumerate(cubos):
        if c["tipo"] not in FOLHA or c["lado"] == -1: continue
        base = c["nome"][:-2] if c["lado"] else c["nome"]
        if base in CARIMBO: out[i] = CARIMBO[base](c["tex"][0], c["tex"][1]); continue
        o, U, V, n = camera.face_mundo(c, "south"); w, h = tamanho(c["tex"], "south"); T = np.full((h, w, 3), np.nan); E = np.zeros((h, w), int); vs = sorted(tr, key=lambda v: -abs(n @ tr[v][0].fr))      # E: 0 não se sabe, 1 folha, -1 vazio
        for v in vs:
            cam, _, dono, _, _ = tr[v]
            if abs(n @ cam.fr) < .3: continue
            for y in range(h):
                for x in range(w):
                    if E[y, x]: continue
                    q = cam.projeta(o + U * (x + .5) / w + V * (y + .5) / h)[0]; a, b = int(q[0]), int(q[1])
                    if not (camera.VISTAS[v][3][0] <= a < camera.VISTAS[v][3][1] and 1 <= b < ref.shape[0] - 1) or dono[b, a] != i: continue
                    if F[b, a]: E[y, x] = -1; continue
                    p = ref[b - 1:b + 2, a - 1:a + 2].reshape(-1, 3); p = p[~F[b - 1:b + 2, a - 1:a + 2].reshape(-1)]; cor = np.median(p, 0)
                    if base in VERDES and not verde(cor): E[y, x] = -1; continue
                    E[y, x] = 1; T[y, x] = np.minimum(cor / luz(n), 255)
        print("folha", c["nome"], "sabidos", int((E != 0).sum()), "folha", int((E == 1).sum()), "de", w * h)
        if not (E == 1).any(): raise ValueError("a folha não aparece na imagem: " + c["nome"])
        ys, xs = np.nonzero(E); cy, cx = np.nonzero(E == 1)
        for y, x in zip(*np.nonzero(E == 0)): k = (np.abs(ys - y) + np.abs(xs - x)).argmin(); E[y, x] = E[ys[k], xs[k]]
        for y, x in zip(*np.nonzero(np.isnan(T[..., 0]))): k = (np.abs(cy - y) + 1.5 * np.abs(cx - x)).argmin(); T[y, x] = T[cy[k], cx[k]]
        out[i] = (T, prende(liga(E == 1, T, 5 if w > 8 else 0)))
    return out
def liga(m, T, alcance):
    """Junta ao resto os pedaços soltos a até `alcance` texels, com um fio da mesma cor: na imagem, pontas finas viram pontilhado."""
    m = m.copy()
    for _ in range(40):
        fica = prende(m); solto = np.argwhere(m & ~fica); preso = np.argwhere(fica)
        if not len(solto): break
        D = np.abs(solto[:, None] - preso[None]).max(-1); k = np.unravel_index(D.argmin(), D.shape); d = int(D[k])
        if d > alcance: break
        a, b = solto[k[0]], preso[k[1]]
        for t in range(1, d): y, x = np.round(a + (b - a) * t / d).astype(int); m[y, x] = True; T[y, x] = T[a[0], a[1]]
    return m
def prende(m):
    """Tira os pixels soltos da raiz: o que não se liga ao resto por um lado ou por uma quina."""
    vez = [(0, x) for x in range(m.shape[1]) if m[0, x]] or [tuple(np.argwhere(m)[0])]; fica = np.zeros_like(m)
    for a in vez: fica[a] = True
    while vez:
        y, x = vez.pop()
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                a = (y + dy, x + dx)
                if 0 <= a[0] < m.shape[0] and 0 <= a[1] < m.shape[1] and m[a] and not fica[a]: fica[a] = True; vez.append(a)
    return fica


CASCA, CASCA2, RAIZ, MUSGO, MUSGO2, CIPO, CIPO2 = (112, 80, 60), (92, 64, 48), (72, 50, 38), (64, 84, 48), (46, 62, 38), (134, 164, 92), (104, 134, 72)
def leque(w, h):
    """O feixe de varas atrás do pescoço: uma coluna, uma vara; as pontas em alturas diferentes."""
    alt = (13, 6, 17, 1, 11, 0, 14, 4, 9); cor = (CASCA2, MUSGO2, CASCA2, RAIZ, CASCA2, MUSGO2, RAIZ, CASCA2, RAIZ); T = np.zeros((h, w, 3)); m = np.zeros((h, w), bool)
    for x in range(w): m[:h - alt[x], x] = True; T[:, x] = cor[x]; T[(np.arange(h) + 2 * x) % 7 < 2, x] = cor[(x + 3) % w]
    return T, m
def cipo(w, h):
    """Um cipó fino que ondula, com uma folhinha de cada lado a cada volta."""
    T = np.zeros((h, w, 3)); m = np.zeros((h, w), bool); T[:] = CIPO; T[1::3] = CIPO2; on = (2, 2, 3, 3, 2, 2, 1, 1)
    for y in range(h):
        x = on[y % 8]; m[y, x] = True
        if y % 8 == 3: m[y, 4] = True
        if y % 8 == 7: m[y, 0] = True
    return T, m
CARIMBO = dict(leque=leque, cipo1=cipo, cipo2=cipo)

ROSTO = ("............", "............", "....KK......", "...KKKK.....", "...KKKKK....", "...KKKKKK...", "..AaKKKKaA..", "..KaAKKAaK..", "..KKKKKKKK..")      # o fundo do capuz; o olho desce para o meio
OCO = ("KKKKKK", "KKKKKK", "AaKKaA", "KKKKKK", "KKKKKK")
TINTA = dict(K=(20, 18, 13), k=(30, 27, 20), A=(206, 250, 166), a=(148, 214, 104)); ACESO = (TINTA["A"], TINTA["a"])
GEMA = dict(G=(84, 190, 52), M=(136, 220, 114), L=(200, 243, 188)); CORACAO = dict(coracao=("GMLG", "MMLL", "LLLL", "LGLL", "LMGL", "MMMM", "GLLM"), coracao2=("GMMMMG", "MLLLLM", "MLLLLG", "GMMMMM", "GGMMGG"))
FIO = (RAIZ, CASCA2, (92, 118, 64), (150, 200, 104), (214, 250, 176))
MARFIM = ((132, 116, 86), (192, 184, 146), (222, 218, 182), (236, 234, 206))
def carimba(c, faces):
    """O que é pequeno demais para a amostragem."""
    nome, tipo = c["nome"], c["tipo"]
    def mapa(T, m):
        for y, l in enumerate(m):
            for x, k in enumerate(l):
                if k in TINTA: T[y, x, :3] = TINTA[k]
    if nome == "capuz": mapa(faces["north"], ROSTO)
    if tipo == "olho":
        for T in faces.values(): T[..., :3] = TINTA["K"]
        mapa(faces["north"], OCO)
    if tipo == "gema":
        for f, T in faces.items():
            T[..., :3] = GEMA["M"]; T[::2, 0, :3] = GEMA["G"]
            if f in ("up", "down"): T[..., :3] = GEMA["G"]
        for y, l in enumerate(CORACAO[nome]):
            for x, k in enumerate(l): faces["north"][y, x, :3] = GEMA[k]
    if tipo == "lamina":      # do dorso de casca ao fio claro
        import camera
        from modelo import rot
        z = -rot(*c["rot"])[:, 2]; y = rot(*c["rot"])[:, 1]
        for f, T in faces.items():
            _, U, V_, _ = camera.face_mundo(c, f); h, w = T.shape[:2]; lu, lv = U @ z / max(1e-6, U @ U) ** .5, V_ @ z / max(1e-6, V_ @ V_) ** .5
            for yy in range(h):
                for xx in range(w):
                    k = 1.0 if f == "north" else 0.0 if f == "south" else .5 + lu * ((xx + .5) / w - .5) + lv * ((yy + .5) / h - .5); T[yy, xx, :3] = FIO[min(4, int(k * 5))] if (yy * 5 + xx * 3) % 7 or k > .7 else FIO[max(0, min(4, int(k * 5)) - 1)]
    if tipo == "escuro":
        for f, T in faces.items(): T[..., :3] = TINTA["K"]; T[::3, :, :3] = TINTA["k"]
    if tipo == "dente":
        for f, T in faces.items():
            h = T.shape[0]
            for y in range(h):
                t = (y + .5) / h if "dente_c" in nome else 1 - (y + .5) / h; T[y, :, :3] = MARFIM[min(3, int(t * 4))] if f not in ("up", "down") else MARFIM[1]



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
    for f in ("north", "south", "west", "east"):      # face quase toda escondida: continua as listras da face que mais aparece
        T = a[f]; m = np.isnan(T[..., 0]); g = max(("north", "south", "west", "east"), key=lambda g: (g != f) * (~np.isnan(a[g][..., 0])).mean())
        if m.mean() > .3 and (~np.isnan(a[g][..., 0])).mean() > .4:
            Z = a[g].copy(); dentro(Z); w = Z.shape[1]
            for y, x in zip(*np.nonzero(m)): T[y, x] = Z[(y + 3) % len(Z), (2 * x + 1) % w]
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


def pintar(cubos, amostras=None):
    """Textura RGBA de cada face de cada cubo."""
    am = amostras or amostrar(cubos); nome = {c["nome"]: i for i, c in enumerate(cubos)}; F = folhas(cubos); a = []
    for i, c in enumerate(cubos):       # cada lado do corpo aproveita o que só o outro mostra
        a.append({f: T.copy() for f, T in am[i].items()})
        if c["lado"] and c["tipo"] not in FOLHA:
            j = nome[c["nome"][:-2] + ("_d" if c["lado"] == 1 else "_e")]
            for f, T in a[i].items(): m = np.isnan(T[..., 0]); T[m] = am[j][TROCA.get(f, f)][:, ::-1][m]
    v = np.concatenate([T.reshape(-1, 3) for x, c in zip(a, cubos) if c["tipo"] not in FOLHA for T in x.values()] + [cor[fica] for cor, fica in F.values()]); v = v[~np.isnan(v[:, 0])]; P = paleta(v, NCOR); saida = []
    casca = v[(v[:, 0] > 1.15 * v[:, 1]) & (lum(v) > 45)]; base = np.percentile(lum(casca), (25, 50, 75)); tons = [casca[np.abs(lum(casca) - b) < 6].mean(0) for b in base]
    for i, c in enumerate(cubos):
        vazio = {f: np.zeros((*tamanho(c["tex"], f)[::-1], 4), np.uint8) for f in FACES}
        if c["tipo"] in FOLHA:
            j = i if c["lado"] != -1 else nome[c["nome"][:-2] + "_e"]; cor, fica = F[j]; img = np.concatenate([quantiza(cor, P[verde(P)] if c["nome"].rsplit("_", 1)[0] in VERDES or c["nome"] in VERDES else P), fica[..., None] * 255.0], -1).round().astype(np.uint8)
            if c["lado"] == -1: img = img[:, ::-1]
            saida.append(dict(vazio, south=img, north=img[:, ::-1])); continue
        k = completa(a[i])
        if k is None:       # nenhuma vista mostra a peça: listras de casca
            if c["tipo"] not in ("escuro", "olho", "dente", "lamina", "cabo"): print("sem amostra:", c["nome"])
            k = {f: np.array([[tons[(x * 2 + (y // 3) + i) % 3] for x in range(T.shape[1])] for y in range(T.shape[0])]) for f, T in a[i].items()}
        saida.append({f: np.concatenate([quantiza(T, P), np.full((*T.shape[:2], 1), 255.0)], -1).round().astype(np.uint8) for f, T in k.items()}); carimba(c, saida[-1])
    return saida
