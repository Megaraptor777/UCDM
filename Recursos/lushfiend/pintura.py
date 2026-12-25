"""
Lushfiend: a pintura. Cada texel que aparece numa das quatro vistas da imagem de referência sai dela: a câmera calibrada o projeta lá e ele
vira a mediana dos pixels que cobre, sem a sombra que o Blockbench põe em cada face (o jogo sombreia de novo). Os dois lados são o mesmo
desenho, os tons são reunidos em duas paletas curtas (pedra e musgo) e o que nenhuma vista mostra repete a mesma fiada da peça, então o musgo
continua escorrendo na altura certa. Olhos, manchas claras da cara, flor, gema, garras, dentes e cipós são desenhados por nome.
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
TONS = dict(pedra=7, musgo=6)


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def verde(T): return (T[..., 1] > 1.12 * T[..., 0]) & (T[..., 1] > 1.35 * T[..., 2])
def acaso(*n): return (hash(tuple(int(k) * 7919 + 13 for k in n)) >> 7) % 997 / 997


def amostrar(cubos, imagem=os.path.join(AQUI, "referencia.png")):
    """Cor de cada texel que aparece na imagem (nan nos outros), sem sombra e simétrica, da vista que o mostra maior."""
    import camera
    ref = np.array(Image.open(imagem).convert("RGB")).astype(float); cx = camera.virados(); saida = [{f: np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan) for f in FACES} for c in cubos]; peso = [{f: np.zeros(tamanho(c["tex"], f)[::-1]) for f in FACES} for c in cubos]
    fora = (ref.min(-1) > 190) | (ref[..., 0] > 1.3 * ref[..., 1]) & (ref[..., 0] > 90)      # o fundo e a flor
    for v in "FLCT":
        camera.vista(v); _, dono, lado, uv = camera.tracar(cx); borda = np.zeros_like(fora); borda[:, 1:] |= dono[:, 1:] != dono[:, :-1]; borda[:, :-1] |= dono[:, 1:] != dono[:, :-1]; borda[1:] |= dono[1:] != dono[:-1]; borda[:-1] |= dono[1:] != dono[:-1]
        s = np.nonzero((dono >= 0) & ~fora); ch = dono[s] * 6 + lado[s]; o = np.argsort(ch, kind="stable"); ch = ch[o]; uvs, cores, bs = uv[s][o], ref[s][o], borda[s][o]
        for t in np.unique(ch):
            i, f = t // 6, FACES[t % 6]; c = cx[i]; p = slice(*np.searchsorted(ch, (t, t + 1))); w, h = tamanho(c["tex"], f); q = uvs[p] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); idx = cel[:, 1] * w + cel[:, 0]; d = np.abs(q - cel - .5).max(1); sombra = luz(camera.face_mundo(c, f)[3])
            for k in np.unique(idx):
                m = (idx == k) & ~bs[p]; n = int(m.sum())
                if n < 5: continue
                b = m & (d < .36); b = b if b.sum() >= 4 else m
                if n > peso[i][f][k // w, k % w]: peso[i][f][k // w, k % w] = n; saida[i][f][k // w, k % w] = np.median(cores[p][b], 0) / sombra
    for i, c in enumerate(cubos):
        def junta(A, B, a, b): return np.where((np.where(np.isnan(A[..., 0]), 0, a) >= np.where(np.isnan(B[..., 0]), 0, b))[..., None], A, B)
        if c["lado"] == 1:
            for f in FACES: g = TROCA.get(f, f); saida[i][f] = junta(saida[i][f], saida[i + 1][g][:, ::-1], peso[i][f], peso[i + 1][g][:, ::-1])
        elif c["lado"] == 0:
            a, p = dict(saida[i]), dict(peso[i])
            for f in FACES: g = TROCA.get(f, f); saida[i][f] = junta(a[f], a[g][:, ::-1], p[f], p[g][:, ::-1])
    return saida


def paleta(v, n):
    """`n` cores que resumem `v` (médias móveis, partindo sempre dos mesmos quantis)."""
    cent = v[np.argsort(lum(v))][(np.linspace(.03, .97, n) * (len(v) - 1)).astype(int)]
    for _ in range(50): g = ((v[:, None] - cent) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent[np.argsort(lum(cent))], 0, 255)
def paletas(cubos, amostras):
    v = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] in ("pele", "placa", "dedo") and c["lado"] >= 0 for T in a.values()]); v = v[~np.isnan(v[:, 0])]; g = verde(v); p = v[~g & (lum(v) < 118) & (np.ptp(v, axis=1) < 18) & (v[:, 1] < 1.04 * v[:, 0])]
    return paleta(p, TONS["pedra"]), paleta(v[g & (lum(v) > 44)], TONS["musgo"])


def completa(a, nome, tipo):
    """O que nenhuma vista mostra: a mesma fiada da peça, tirada da própria face ou de uma face vizinha (a de cima continua a primeira fiada)."""
    a = {f: T.copy() for f, T in a.items()}; H = a["north"].shape[0]; fiada = []
    for r in range(H): k = np.concatenate([a[f][r] for f in ("west", "north", "south", "east")]); fiada.append(k[~np.isnan(k[:, 0])])
    if not any(len(k) for k in fiada): return None
    for r in range(H):
        if not len(fiada[r]): fiada[r] = fiada[min((k for k in range(H) if len(fiada[k])), key=lambda k: abs(k - r))]
    for n, f in enumerate(FACES):
        T = a[f]; h, w = T.shape[:2]; falta = np.isnan(T[..., 0]); sei = T[~falta]
        for y, x in zip(*np.nonzero(falta)):
            if f in ("up", "down"): F = sei if len(sei) >= max(6, w * h * .12) else fiada[0 if f == "up" else -1]
            else: L = T[y][~falta[y]]; F = L if len(L) >= max(3, w * .3) else fiada[y]
            T[y, x] = F[int(acaso(x // 2 + 5 * n, y, len(nome), w) * len(F)) % len(F)]        # em pares, para as manchas terem corpo
    return a


ROSA = np.array([(142, 42, 124), (168, 54, 148), (192, 70, 172), (212, 88, 196), (226, 110, 212), (240, 142, 228)], float)
def petala(w, h):
    """Uma pétala como as da imagem: ponta de um texel, contorno em degraus, veio escuro que alarga até a base e bordas claras."""
    larg = np.array([1, 3, 3, 3, 5, 5, 7, 7, 7, 9, 9, 11, 11, 11, 11, 11, 9, 9, 7, 7]); y, x = np.mgrid[0:h, 0:w]; k = np.abs(x - w // 2); n = larg[np.minimum(y, 19)] // 2; fica = k <= n; fica |= (x == w // 2 - n - 1) & np.isin(y, (6, 10, 12)) | (x == w // 2 + n + 1) & np.isin(y, (4, 8))
    t = 3 + (k > 0) + (k >= n) * (n > 1) - (k == 0) * (y > 4) - (k == 0) * (y > 7) - (k == 1) * (y > 9) - (k <= 1) * (y > 12) - (y > 11) * (k < 4) - (y > 14) * (k < 5) + ((x * 3 + y * 5) % 7 == 0) - ((x * 5 + y * 3) % 11 == 0)
    return np.concatenate([ROSA[np.clip(t, 0, 5)], np.where(fica, 255.0, 0)[..., None]], -1)
MATO = np.array([(44, 74, 22), (58, 96, 28), (76, 118, 36), (96, 142, 46)], float)
def cipo(nome, w, h, f):
    """Os cipós recortados: os que pendem descem em zigue-zague com folhas dos dois lados; as guirlandas fazem uma barriga até a espinha."""
    y, x = np.mgrid[0:h, 0:w]
    if nome.startswith("guirlanda"):
        d = (w - 1 - x if f == "north" else x) / max(w - 1, 1); c = np.round((h - 2) * (1 - (1 - d) ** 2)); fica = (np.abs(y - c) < .6) | (np.abs(y - c - 1) < .6) & (x % 3 == 1)
    else: m = w // 2 + np.where((y // 2) % 2 == 0, 0, -1 if w > 2 else 0); fica = (x == m) | (x == m + 1) & (y % 4 == 1) | (x == m - 1) & (y % 5 == 3); fica &= ~((y == h - 1) & (x != m))
    return np.concatenate([MATO[(x + y * 2 + (y // 3)) % 4], np.where(fica, 255.0, 0)[..., None]], -1)


def pintar(cubos, amostras=None):
    """Textura RGBA de cada face de cada cubo."""
    amostras = amostras or amostrar(cubos); PEDRA, MUSGO = paletas(cubos, amostras); saida = []
    def quantiza(T):
        g = verde(T); out = np.empty_like(T)
        for m, P in ((g, MUSGO), (~g, PEDRA)):
            if m.any(): out[m] = P[((T[m][:, None] - P) ** 2).sum(-1).argmin(-1)]
        return out
    for i, c in enumerate(cubos):
        if c["lado"] == -1: e = saida[-1]; saida.append({f: e[TROCA.get(f, f)][:, ::-1] for f in FACES}); continue
        nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; tipo = c["tipo"]; pronto = {}; a = {f: T.copy() for f, T in amostras[i].items()}
        if tipo in ("pele", "placa", "dedo"):
            for T in a.values():       # dentes, gema e sobras de outras peças
                v = np.nan_to_num(T, nan=60.0); ruim = (lum(v) > 126) & ~verde(v) | (lum(v) > 168) | (np.ptp(v, axis=-1) > 30) & ~verde(v) | (lum(v) < 24)
                if nome.startswith("peitoral") or nome == "torax": ruim |= verde(v) & (v[..., 1] > 2.0 * v[..., 0])
                if tipo == "dedo" or nome in ("pe", "canela", "palma", "ante2") or nome.startswith("ponta"): ruim |= verde(v)
                T[ruim] = np.nan
            for f, T in a.items():       # cada tom um pouco mais perto do que o cerca, para as manchas terem corpo
                P_ = np.pad(T, ((1, 1), (1, 1), (0, 0)), constant_values=np.nan); g = verde(np.nan_to_num(P_)); viz, n_ = np.zeros_like(T), np.zeros(T.shape[:2])
                for dy, dx in ((0, 1), (0, -1), (1, 0), (-1, 0), (0, 2), (0, -2)):
                    k = P_[1 + dy:P_.shape[0] - 1 + dy, 1 + dx:P_.shape[1] - 1 + dx] if abs(dx) < 2 else np.pad(T, ((0, 0), (2, 2), (0, 0)), constant_values=np.nan)[:, 2 + dx:2 + dx + T.shape[1]]
                    ok = ~np.isnan(k[..., 0]) & (verde(np.nan_to_num(k)) == g[1:-1, 1:-1]); viz[ok] += k[ok]; n_ += ok
                m = (n_ > 0) & ~np.isnan(T[..., 0]) & ~g[1:-1, 1:-1]; T[m] = T[m] * .62 + viz[m] / n_[m][:, None] * .38
            a = completa(a, nome, tipo) or {f: np.array([PEDRA[2 + int(acaso(k // 2, 3) * 3)] for k in range(T.shape[0] * T.shape[1])]).reshape(T.shape) for f, T in a.items()}
        for n, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f); y, x = np.mgrid[0:h, 0:w]; ponta = f in ("north", "south", "west", "east")
            if tipo == "petala": pronto[f] = (petala(w, h) if f in ("north", "south") else np.zeros((h, w, 4))).round().astype(np.uint8); continue
            if tipo == "cipo": pronto[f] = (cipo(nome, w, h, f) if f in ("north", "south") else np.zeros((h, w, 4))).round().astype(np.uint8); continue
            if tipo == "gola": img = ROSA[np.where(np.minimum(np.minimum(x, w - 1 - x), np.minimum(y, h - 1 - y)) < 1, 1, 0)]
            elif tipo == "gema":
                if nome == "gema1": img = np.array([(70, 128, 24), (112, 176, 40), (150, 208, 74), (188, 232, 128)], float)[np.clip(np.where(ponta, 2 - (y == h - 1) - (y == 0) + (np.abs(x - (w - 1) / 2) < .6) * (f == "north") - (f in ("west", "east")), 2 if f == "up" else 0), 0, 3)]
                else: img = np.array([(44, 88, 18), (66, 118, 26), (96, 156, 40)], float)[np.where(ponta, (y + (y > 5)) % 3, 1)]
            elif tipo == "garra": k = (h - 1 - y if nome.startswith("unha") else (x if f == "west" else w - 1 - x if f == "east" else 0 * x + (2 if f == "south" else 0))) if ponta else (y if f == "up" else 0 * y); img = np.array([(18, 18, 19), (26, 26, 28), (36, 36, 39)], float)[np.minimum(k, 2)]
            elif tipo == "dente": img = np.array([(236, 230, 208), (212, 204, 178)], float)[(np.minimum(y if "_b" in nome or nome == "presa_b" else h - 1 - y, 1) if ponta else 0 * y)]
            elif tipo == "boca": img = np.array([(74, 26, 32), (92, 34, 40)], float)[(np.minimum(x, w - 1 - x) + y // 2) % 2]
            elif tipo == "lingua": img = np.array([(134, 52, 62), (112, 42, 52)], float)[(np.abs(x - (w - 1) / 2) < 1).astype(int) if f in ("up", "down") else 0 * x]
            else: img = quantiza(a[f])
            pronto[f] = np.concatenate([np.clip(img, 0, 255), np.full((h, w, 1), 255.0)], -1).round().astype(np.uint8)
        detalhes(nome, pronto, PEDRA, MUSGO); saida.append(pronto)
    return saida


def detalhes(nome, t, P, M):
    """A cara: as duas órbitas escuras na frente e as manchas claras do lado, como na imagem."""
    K = dict(k=(15, 15, 17), K=(24, 24, 26), a=P[1], b=P[2], c=P[3], d=P[4], e=P[5], g=M[3], h=M[4], w=(190, 188, 178), W=(160, 158, 150))
    def desenho(T, linhas):
        for j, l in enumerate(linhas):
            for i, q in enumerate(l):
                if q in K: T[j, i, :3] = K[q]
    if nome == "cara":
        desenho(t["north"], ("dedcddec", "cddcdcdd", "bckdckcb", "bkkccKkb", "bkkddkkb", "ababbaba"))
        for f, s in (("west", 1), ("east", -1)): desenho(t[f][:, ::s], ("..gg", "..hg.w", "b.bww", "bbw", "ab"))
    if nome == "cotovelo":       # a ponta de musgo do esporão
        for n, f in enumerate(FACES[:4]): T = t[f]; y, x = np.mgrid[0:T.shape[0], 0:T.shape[1]]; m = y < 3 + (x + n) % 2; T[m, :3] = M[np.clip(4 - y + (x + n) % 2, 1, 5)][m]
        t["up"][..., :3] = M[4]
    if nome == "queixo": desenho(t["north"], ("abaabaab", "bcbccbcb", "cbccdcbc", "bbcbbcbb"))
