"""
King Lurker: a pintura. Cada texel que aparece na imagem de referência sai dela: a câmera calibrada o projeta lá e ele vira a mediana dos pixels
que cobre, sem a sombra que o Blockbench põe em cada face (o jogo sombreia de novo). Os dois lados são o mesmo desenho e os tons são reunidos em
paletas curtas. O que a imagem não mostra (costas, barriga, lado de dentro dos membros) continua o lado visível dobrando a quina, então as faixas
escuras dão a volta no corpo. Olhos, narinas, dentes, garras e o lado de dentro da boca são desenhados por nome.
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
CORPO = ("escama", "perna", "dedo", "ferrao")


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def acaso(*n): return (hash(tuple(int(k) * 7919 + 13 for k in n)) >> 7) % 997 / 997


def amostrar(cubos, imagem=os.path.join(AQUI, "referencia.png")):
    """Cor de cada texel que aparece na imagem (nan nos outros), sem sombra; na vela, -1 onde ela é recortada."""
    import camera
    from modelo import BAIXA
    cubos = [dict(c, c=c["c"] + (0, BAIXA, 0)) if c["osso"].startswith(("braco", "ante", "mao", "dedo", "polegar")) else c for c in cubos]       # a pintura dos braços vem de onde eles estão na imagem
    ref = np.array(Image.open(imagem)).astype(float); camera.imagem(); _, dono, lado, uv = camera.tracar(cubos); saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]
    borda = np.zeros(dono.shape, bool); D = dono * 6 + lado; h, v = D[:, 1:] != D[:, :-1], D[1:] != D[:-1]
    for k in range(3): borda[:, 1 + k:] |= h[:, :h.shape[1] - k]; borda[:, :-1 - k] |= h[:, k:]; borda[1 + k:] |= v[:v.shape[0] - k]; borda[:-1 - k] |= v[k:]
    s = np.nonzero(dono >= 0); ch = D[s]; o = np.argsort(ch, kind="stable"); ch = ch[o]; uvs, cores, bs = uv[s][o], ref[s][o], borda[s][o]
    for t in np.unique(ch):
        i, f = t // 6, FACES[t % 6]; c = cubos[i]; p = slice(*np.searchsorted(ch, (t, t + 1))); w, h = tamanho(c["tex"], f); q = uvs[p] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); idx = cel[:, 1] * w + cel[:, 0]; d = np.abs(q - cel - .5).max(1); sombra = luz(camera.face_mundo(c, f)[3])
        for k in np.unique(idx):
            m = (idx == k) & ~bs[p]
            if m.sum() < 12: continue
            b = m & (d < .3); b = b if b.sum() >= 6 else m; q_ = cores[p][b]
            if (q_[:, 3] > 128).mean() < .5: saida[i][f][k // w, k % w] = -1 if c["tipo"] == "vela" else np.nan
            else: saida[i][f][k // w, k % w] = np.median(q_[q_[:, 3] > 128][:, :3], 0) / sombra
    return saida


def paleta(v, n):
    """`n` cores que resumem `v` (médias móveis, partindo sempre dos mesmos quantis)."""
    cent = v[np.argsort(lum(v))][(np.linspace(.02, .98, n) * (len(v) - 1)).astype(int)]
    for _ in range(60): g = ((v[:, None] - cent) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent[np.argsort(lum(cent))], 0, 255)
def quantiza(T, P): return P[((T[..., None, :] - P) ** 2).sum(-1).argmin(-1)]
def verde(T): return T[..., 1] - T[..., 0] > 5


OURO = {".": (208, 140, 42), ":": (234, 166, 44), "o": (241, 184, 46), "c": (250, 204, 70), "C": (255, 232, 118), "b": (202, 130, 42), "R": (190, 36, 52), "r": (232, 40, 62)}
COROA = ("...C...", "..CoC..", "C.o:o.C", "o.:b:.o", "cCCcCCc", "oRoroRo", ".:.:.:.")       # a placa de um lado, da fiada mais alta para a de baixo; o anel repete os quatro lados


def completa(a, lado):
    """O que a imagem não mostra: o lado visível (oeste) dobrado pela quina, texel por texel a partir dela."""
    a = {f: T.copy() for f, T in a.items()}; W = a["west"]; H, D = W.shape[:2]; sei = ~np.isnan(W[..., 0])
    if not sei.any():
        f = max(a, key=lambda k: (~np.isnan(a[k][..., 0])).sum()); v = a[f][~np.isnan(a[f][..., 0])]
        if not len(v): return None
        W[:] = v[np.array([[int(acaso(y // 2, x // 2, 3) * len(v)) for x in range(D)] for y in range(H)])]; sei[:] = True
    ys, xs = np.nonzero(sei)
    for y, x in zip(*np.nonzero(~sei)): k = (np.abs(ys - y) + 2.2 * np.abs(xs - x) + .3 * ((ys * 5 + xs * 3 + y) % 4)).argmin(); W[y, x] = W[ys[k], xs[k]]
    for f in ("east", "north", "south", "up", "down"):
        T = a[f]; h, w = T.shape[:2]
        for y, x in zip(*np.nonzero(np.isnan(T[..., 0]))):
            if f in ("up", "down", "south", "north") and lado == 0:
                m = w - 1 - x
                if not np.isnan(T[y, m, 0]): T[y, x] = T[y, m]; continue
            if f == "east": T[y, x] = W[y, D - 1 - x]; continue
            e = (w - 1 - x if f == "north" else x); e = min(e, w - 1 - e) if lado == 0 or w > 4 else e
            if f == "north": T[y, x] = W[y, min(e, D - 1)]
            elif f == "south": T[y, x] = W[y, D - 1 - min(e, D - 1)]
            elif f == "up": T[y, x] = W[min(e, H - 1), y]
            else: T[y, x] = W[H - 1 - min(e, H - 1), D - 1 - y]
    return a


def vela(cubos, amostras):
    """A folha inteira, com o que ficou atrás do pescoço e do peito copiado da outra metade. Devolve cor e recorte, uma por faixa."""
    from modelo import VELA_L, VELA_LIN, VELA_COL
    F = [amostras[next(i for i, c in enumerate(cubos) if c["nome"] == f"vela{k + 1}")]["west"] for k in range(len(VELA_L))]; T = np.concatenate(F[::-1]); H, W = T.shape[:2]
    m = T[:, ::-1]; falta = np.isnan(T[..., 0]); T[falta] = m[falta]
    for x in range(W):
        for y in range(H):
            if np.isnan(T[y, x, 0]): T[y, x] = T[y - 1, x] if y and not np.isnan(T[y - 1, x, 0]) else T[y, x]
    T = np.where(np.isnan(T), -1, T); fica = T[..., 0] >= 0
    for y in range(1, H): fica[y] |= fica[y - 1]       # nada de furos no meio
    for y in range(1, H): k = fica[y] & (T[y, :, 0] < 0); T[y, k] = T[y - 1, k]
    return T, fica


def pintar(cubos, amostras=None):
    """Textura RGBA de cada face de cada cubo."""
    amostras = amostras or amostrar(cubos); junto = lambda tipos: (lambda v: v[(~np.isnan(v[:, 0])) & (v[:, 0] >= 0)])(np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] in tipos for T in a.values()]))
    v = junto(CORPO); v = v[(lum(v) < 135) & (np.ptp(v, axis=1) < 34) & (lum(v) > 22)]; VERDE, CINZA = paleta(v[verde(v)], 10), paleta(v[~verde(v)], 9); PELE = CINZA; pele = lambda T: np.where(verde(T)[..., None], quantiza(T, VERDE), quantiza(T, CINZA)); b = junto(("chifre",)); b = b[(b[:, 0] > b[:, 1]) & (lum(b) < 120)]; CHIFRE = paleta(b, 6)
    TV, fica = vela(cubos, amostras); VELA = paleta(TV[fica], 9); from modelo import VELA_L, VELA_LIN, COLUNAS
    G = np.array([[OURO[k] for k in l] for l in COROA], float)
    saida = []
    for i, c in enumerate(cubos):
        if c["lado"] == -1: e = saida[-1]; saida.append({f: e[TROCA.get(f, f)][:, ::-1] for f in FACES}); continue
        nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; tipo = c["tipo"]; pronto = {}; a = {f: T.copy() for f, T in amostras[i].items()}
        if tipo == "vela":
            k = int(nome[4:]) - 1; fim = (VELA_L + (VELA_LIN,))[k + 1]; T = quantiza(np.maximum(TV, 0), VELA)[VELA_LIN - fim:VELA_LIN - VELA_L[k]]; m = fica[VELA_LIN - fim:VELA_LIN - VELA_L[k]]; img = np.concatenate([T, np.where(m, 255.0, 0)[..., None]], -1).round().astype(np.uint8)
            saida.append({f: img if f == "west" else img[:, ::-1] if f == "east" else np.zeros((*tamanho(c["tex"], f)[::-1], 4), np.uint8) for f in FACES}); continue
        if tipo in CORPO + ("chifre",):
            for T in a.values():       # sobras de outras peças: dentes, garras, coroa, olhos, galhada sobre a cabeça
                w = np.nan_to_num(T, nan=60.0); ruim = (lum(w) > 140) | (np.ptp(w, axis=-1) > 34)
                if tipo in ("perna", "ferrao", "dedo"): ruim |= (lum(w) > (62 if nome.startswith(("torno", "pe")) else 92)) | verde(w)
                if nome == "torax" and T.shape[1] == 29: ruim[:, :3] = True
                if tipo != "chifre": ruim |= (w[..., 0] > w[..., 1] + 5) & (w[..., 0] > w[..., 2] + 5)
                else: ruim |= w[..., 0] <= w[..., 1]
                T[ruim] = np.nan
            a = completa(a, c["lado"]) or {f: np.array([PELE[3 + int(acaso(k // 2, 3) * 3)] for k in range(T.shape[0] * T.shape[1])]).reshape(T.shape) for f, T in a.items()}
        for f in FACES:
            w, h = tamanho(c["tex"], f); y, x = np.mgrid[0:h, 0:w]; ponta = f in ("north", "south", "west", "east")
            if tipo == "coroa":
                p, j = int(nome[6]), int(nome[7]); col = {"west": j, "east": j, "north": p, "south": p}.get(f, p if p else j); T = G[7 - COLUNAS[j if p == 0 else p]:, col][:, None]; img = T if ponta else T[:1] * 1.06 if f == "up" else T[-1:]
                if f in ("east",) and p == 0 or f == "south" and j == 0 or f == "north" and j == 6: img = np.where(img[..., 1:2] < 60, np.array(OURO['o'], float), img) * .82       # do lado de dentro não há rubis
            elif tipo == "garra": img = np.array([(120, 116, 106), (150, 146, 134), (182, 178, 166)], float)[np.minimum(y, 2) if ponta else (0 * y if f == "up" else 0 * y + 2)]
            elif tipo == "unha": img = np.array([PELE[2], PELE[1]], float)[0 * y + (f == "down")]
            elif tipo == "dente": img = np.array([(226, 224, 216), (198, 194, 182)], float)[(np.minimum(y if "_b" in nome else h - 1 - y, 1) if ponta else 0 * y)]
            elif tipo == "boca": img = np.array([(96, 34, 36), (118, 44, 44)], float)[(np.minimum(x, w - 1 - x) + y // 2) % 2]
            elif tipo == "lingua": img = np.array([(150, 60, 62), (128, 48, 50)], float)[(np.abs(x - (w - 1) / 2) < 1).astype(int) if f in ("up", "down") else 0 * x]
            else: img = quantiza(a[f], CHIFRE) if tipo == "chifre" else pele(a[f])
            pronto[f] = np.concatenate([np.clip(np.broadcast_to(img, (h, w, 3)), 0, 255), np.full((h, w, 1), 255.0)], -1).round().astype(np.uint8)
        detalhes(nome, pronto, PELE); saida.append(pronto)
    return saida


OLHO = ((255, 104, 96), (222, 44, 38))
def detalhes(nome, t, P):
    """O que a imagem mostra pequeno demais para sair certo da amostra: olhos, narinas e o canto da boca."""
    if nome == "cranio":
        for f, s in (("west", 1), ("east", -1)): T = t[f][:, ::s]; T[2, 2, :3], T[2, 3, :3] = OLHO
        t["south"][:] = t["south"]
    if nome == "queixo": t["up"][..., :3] = (96, 34, 36)
    if nome == "focinho": t["down"][..., :3] = (96, 34, 36)
