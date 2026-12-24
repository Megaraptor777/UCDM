"""
Royal Saurophaganax: a pintura. Os texels saem das vistas da imagem de referência (cada um é projetado pela câmera calibrada da vista que
o olha mais de frente e vira a mediana dos pixels que cobre), sem a sombra que o Blockbench põe em cada face, porque o jogo sombreia de
novo. Os tons são reunidos em paletas curtas (ardósia, manto vermelho, ouro) e o que as imagens não mostram continua o desenho do lado
que elas mostram.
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
TONS = dict(ardosia=12, manto=9, ouro=7)
VERDE = (20, 244, 84)


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2


# as caixas de uma família só: o que aparece nelas de outra cor é de quem passa na frente
SO = dict(nuca=1, **{n: 0 for n in ("queixo", "queixada", "pubis", "joelho", "canela", "metatarso", "tornozelo", "umero", "radio", "palma", "esporao", "dedo_meio", "dedo_fora", "dedo_dentro", "mao_dedo1", "mao_dedo2", "mao_dedo3")})
OLHA = dict(lado=("west", "east"), frente=("north",), topo=("up",), tras=("south",))


def encaixar(q, cor, w, h):
    """
    O ajuste do modelo à imagem erra até meio texel, e a borda de um desenho cairia no meio dele: anda e estica um pouco a grade da face
    até cada texel ter uma cor só (a menor sobra de variação dentro deles).
    """
    if len(q) < 60 or min(w, h) < 2: return q
    p = q[::max(1, len(q) // 2500)]; k = cor[::max(1, len(q) // 2500)]; tot = ((k - k.mean(0)) ** 2).sum()
    def sobra(v):
        g = p * v[2:4] + v[:2] + (p[:, ::-1] - (h / 2, w / 2)) * v[4:]; c = np.floor(g).astype(int) + 2; i = c[:, 1] * (w + 9) + c[:, 0]
        if i.min() < 0 or c.min() < 0: return 1e18
        n = np.bincount(i); return tot + len(k) * (k.mean(0) ** 2).sum() - sum((np.bincount(i, k[:, j]) ** 2 / np.maximum(n, 1)).sum() for j in range(3)) + tot * .02 * (abs(v[0]) + abs(v[1]))
    v = np.array([0, 0, 1.0, 1.0, 0, 0]); m = sobra(v)
    for a in np.arange(-.6, .61, .1):
        for b in np.arange(-.6, .61, .1):
            t = np.array([a, b, 1, 1, 0, 0]); e = sobra(t)
            if e < m: v, m = t, e
    passo = np.array([.08, .08, .35 / w, .35 / h, .35 / h, .35 / w])
    for _ in range(26):
        antes = m
        for j in range(6):
            for s in (-1, 1):
                t = v.copy(); t[j] += s * passo[j]
                if j in (2, 3): t[j - 2] -= s * passo[j] * (w, h)[j - 2] / 2
                e = sobra(t) if abs(t[0]) < 1 and abs(t[1]) < 1 and .88 < t[2] < 1.12 and .88 < t[3] < 1.12 and np.abs(t[4:]).max() < .07 else 1e18
                if e < m: v, m = t, e
        if m == antes: passo = passo * .6
    return q * v[2:4] + v[:2] + (q[:, ::-1] - (h / 2, w / 2)) * v[4:]


def amostrar(cubos, imagem):
    """Cor de cada texel que aparece nas vistas (nan nos outros), sem sombra, já juntando o que o lado direito mostra ao esquerdo."""
    import camera
    from modelo import rot
    ref = np.array(Image.open(imagem).convert("RGB")).astype(float); saida = [{f: (np.full((*tamanho(c["tex"], f)[::-1], 3), np.nan)) for f in FACES} for c in cubos]; melhor = {}
    for v in ("lado", "frente", "topo", "tras"):
        cam = camera.vista(v); _, dono, lado, uv = camera.tracar(cam, cubos); s = np.nonzero((dono >= 0) & (ref.min(-1) < 236)); ch = dono[s] * 6 + lado[s]; o = np.argsort(ch, kind="stable"); ch = ch[o]; uvs, cores = uv[s][o], ref[s][o]
        for t in np.unique(ch):
            i, f = t // 6, FACES[t % 6]; c = cubos[i]
            if f not in OLHA[v]: continue
            p = slice(*np.searchsorted(ch, (t, t + 1))); w, h = tamanho(c["tex"], f); T = saida[i][f]; cor = cores[p]; q = encaixar(uvs[p] * (w, h), cor, w, h); ok = ((q >= 0) & (q < (w, h))).all(1); q, cor = q[ok], cor[ok]; cel = np.floor(q).astype(int); d = np.abs(q - cel - .5).max(1); idx = cel[:, 1] * w + cel[:, 0]; sombra = luz(rot(*c["rot"]) @ np.array(BASE[f][3], float))
            for k in np.unique(idx):
                m = idx == k
                for folga in (.25, .34, .42):
                    n = m & (d < folga)
                    if n.sum() >= 4: T[k // w, k % w] = np.median(cor[n], 0) / sombra; break
    for i, c in enumerate(cubos):       # o par direito vem logo depois do esquerdo
        if c["lado"] != 1: continue
        for f in FACES: a, b = saida[i][f], saida[i + 1][TROCA.get(f, f)]; a[:] = np.where(np.isnan(a), b[:, ::-1], a)
    return saida


def familia(T):
    """0 ardósia, 1 manto (vermelho), 2 ouro, 3 olho; -1 onde não há cor."""
    r, g, b = T[..., 0], T[..., 1], T[..., 2]
    with np.errstate(invalid="ignore"): return np.select([np.isnan(r), (g > 1.6 * r) & (g > 80), (r > 1.35 * b) & (g > .5 * r) & (r > 95), r > 1.55 * g], [-1, 3, 2, 1], 0)
def paleta(v, n):
    """`n` cores que resumem `v` (médias móveis em matiz e claridade, partindo sempre dos mesmos quantis)."""
    peso = np.array([1.0, 1.5, 1.2]); cent = v[np.argsort(lum(v))][np.linspace(.02, .98, n).__mul__(len(v) - 1).astype(int)]
    for _ in range(60): g = (((v[:, None] - cent) * peso) ** 2).sum(-1).argmin(1); cent = np.array([v[g == k].mean(0) if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(cent, 0, 255)
def paletas(cubos, amostras):
    v = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] in ("pele", "ouro") and c["lado"] >= 0 for T in a.values()]); q = familia(v)
    p = v[(q == 0) & (v[:, 2] >= v[:, 0]) & (lum(v) < 126)]; v = v[(q != 2) | (lum(v) > 100) & (v[:, 2] < .55 * v[:, 0])]; q = familia(v); return {0: paleta(p, TONS["ardosia"]), 1: paleta(v[q == 1], TONS["manto"]), 2: paleta(v[q == 2], TONS["ouro"]), 4: paleta(*(lambda u: (u[(familia(u) == 2) & (u[:, 2] < .5 * u[:, 0]) & (u[:, 0] > 1.16 * u[:, 1])], 8))(np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] == "ouro" for T in a.values()])))}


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
    if np.isnan(O[..., 0]).all():
        N = next((perto(a[f]) for f in ("north", "up", "south", "down") if not np.isnan(a[f][..., 0]).all()), None)
        if N is None: return a
        O = N[np.arange(h) % N.shape[0]][:, np.arange(d) % N.shape[1]]
    O = perto(O); bx = np.minimum(np.arange(w), np.arange(w)[::-1]); lim = max(1, h // 3); y = np.minimum(bx, lim - 1)
    gera = dict(west=O, east=O[:, ::-1], north=O[:, np.minimum(bx % 2, d - 1)], south=O[:, d - 1 - np.minimum(bx, d - 1)], up=np.stack([O[y * 0, z] for z in range(d)]), down=np.stack([[O[h - 1 - min((x + (z + 1) // 2) % 3, h - 1), d - 1 - z] for x in bx] for z in range(d)]))
    for f, G in gera.items(): a[f] = np.where(np.isnan(a[f]), perto(a[f]) if f in ("up", "north", "south") and np.isnan(a[f][..., 0]).mean() < .85 else G, a[f])
    return a


def pintar(cubos, amostras):
    """Textura RGBA de cada face de cada cubo."""
    pal = paletas(cubos, amostras); saida = []; nomes = {c["nome"]: i for i, c in enumerate(cubos)}; peso = np.array([1.0, 1.5, 1.2])
    boca = np.array([[118, 38, 42], [140, 50, 54], [160, 64, 66]], float); preto = np.array([[14, 14, 15], [22, 22, 24], [32, 32, 35]], float)
    for i, c in enumerate(cubos):
        if c["lado"] == -1: e = saida[-1]; saida.append({f: e[TROCA.get(f, f)][:, ::-1] for f in FACES}); continue
        nome = c["nome"].rsplit("_", 1)[0] if c["lado"] else c["nome"]; tipo = c["tipo"]; a = {f: T.copy() for f, T in amostras[i].items()}
        for f, T in a.items():
            q = familia(T)
            if tipo == "ouro": T[q != 2] = np.nan
            elif nome not in ("focinho", "queixo", "cranio", "queixada"): T[(lum(T) < (62 if nome.startswith("pesc") else 48)) & (q == 0) | (q == 3)] = np.nan        # as garras que passam na frente e o fundo
            if nome in ("focinho", "queixo"): T[(q == 0) & (T[..., 0] > T[..., 2] * 1.04) | (lum(T) > 150) & (q == 0)] = np.nan        # os dentes são cubos
            T[(lum(T) > 126) & (q == 0) | (T[..., 2] > .62 * T[..., 0]) & (q == 2)] = np.nan
            if f == "north" and (nome == "cranio" or nome.startswith("pesc")): T[(q == 1) if nome == "cranio" else (q == 2)] = np.nan
            if nome == "coxa" and f in ("up", "south"): T[(q != 1) if f == "up" else (q == 2) & (lum(T) < 125)] = np.nan
            if SO.get(nome) is not None or f == "down" and tipo == "pele": T[(q >= 0) & (q != SO.get(nome, 0))] = np.nan
        olho = familia(a["west"]) == 3 if nome == "cranio" else None
        a = dobrar(a, c["tex"]) if tipo in ("pele", "ouro") else a; pronto = {}
        if tipo == "pele" and nome != "nuca": T = a["down"]; q = familia(T); T[(q != 0) | (lum(T) < .85 * np.nanmedian(lum(T)))] = np.nan; a["down"] = perto(T) if not np.isnan(T[..., 0]).all() else np.full_like(T, 88.0) * (.85, .97, 1.13)      # o manto não passa por baixo
        for f in FACES:
            T = a[f]; h, w = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]
            if tipo == "dente": img = np.where(((y % 2 == 0) == (c["osso"] == "mandibula"))[..., None], (243, 234, 208), (206, 194, 164)).astype(float)
            elif tipo == "garra":       # mais clara onde sai do dedo, mais escura na ponta
                ponta = dict(west=x, east=w - 1 - x, up=y, down=h - 1 - y, north=0 * x, south=0 * x + 9)[f] if "dentro" in nome or "fora" in nome or "meio" in nome else dict(up=0 * y + 9, down=0 * y).get(f, h - 1 - y)
                img = preto[np.minimum(ponta, 2)]
            elif tipo == "escuro": img = boca[(np.minimum(x, w - 1 - x) + y // 2) % 3]
            else:
                q = familia(T); img = np.zeros((h, w, 3)); T = np.nan_to_num(T, nan=60.0)
                for k, ops in ({4: pal[4]} if tipo == "ouro" else {k: pal[k] for k in (0, 1, 2)}).items(): m = q > -9 if k == 4 else q == k if k else (q <= 0) | (q == 3); img[m] = ops[(((T[m][:, None] - ops) * peso) ** 2).sum(-1).argmin(-1)]
                if olho is not None and f in ("west", "east"): img[olho if f == "west" else olho[:, ::-1]] = VERDE
            pronto[f] = np.concatenate([np.clip(img, 0, 255), np.full((h, w, 1), 255.0)], -1).round().astype(np.uint8)
        saida.append(pronto)
    return saida, pal
