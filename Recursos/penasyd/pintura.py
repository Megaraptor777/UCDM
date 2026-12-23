"""
Penasyd: a pintura. Os texels que aparecem na imagem de referência saem dela (cada um é projetado pela câmera calibrada e vira a
mediana dos pixels que cobre), sem a sombra que o Blockbench põe em cada face, porque o jogo sombreia de novo. Os tons são reunidos
em duas paletas curtas, osso e carvão; os texels escondidos vêm do lado espelhado ou da face visível mais parecida.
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
VIZINHAS = dict(north=("south", "west", "east"), south=("north", "west", "east"), west=("east", "north", "south"), east=("west", "north", "south"),
                up=("down", "north", "west"), down=("up", "north", "west"))
TONS = dict(osso=9, negro=7)


def tamanho(tex, f):
    w, h, d = tex; return {"north": (w, h), "south": (w, h), "west": (d, h), "east": (d, h), "up": (w, d), "down": (w, d)}[f]
def lum(c): return np.asarray(c, float)[..., :3] @ (.299, .587, .114)
def luz(n):
    """A sombra do Blockbench para uma face de normal `n`."""
    return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2


def amostrar(cubos, traco, imagem):
    """Cor de cada texel que aparece na imagem (nan nos outros), sem sombra, já juntando o que o lado direito mostra ao esquerdo."""
    from modelo import rot
    _, dono, lado, uv = traco; ref = np.array(Image.open(imagem).convert("RGBA")).astype(float); saida = []
    for i, c in enumerate(cubos):
        faces = {}
        for k, f in enumerate(FACES):
            w, h = tamanho(c["tex"], f); T = np.full((h, w, 3), np.nan) if w and h else None; faces[f] = T
            if T is None: continue
            s = (dono == i) & (lado == k) & (ref[..., 3] > 250)
            if not s.any(): continue
            q = uv[s] * (w, h); cel = np.minimum(np.floor(q).astype(int), (w - 1, h - 1)); d = np.abs(q - cel - .5).max(1); cor = ref[s][:, :3]; idx = cel[:, 1] * w + cel[:, 0]
            if c["tipo"] == "osso" and c["nome"].split("_")[0] not in ("focinho", "cranio", "queixo"):      # beirada de um braço que passa na frente
                q = (cor.max(1) - cor.min(1) > 24) | (lum(cor) > 105); d = np.where(q, d, 9)
            sombra = luz(rot(*c["rot"]) @ np.array(BASE[f][3], float)) if c["tam"].min() > 0 else .8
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
    """`n` tons, do escuro ao claro, cada um com a cor média dos texels daquela claridade."""
    l = lum(v); cent = np.quantile(l, np.linspace(.03, .97, n))
    for _ in range(40): g = np.abs(l[:, None] - cent).argmin(1); cent = np.array([l[g == k].mean() if (g == k).any() else cent[k] for k in range(n)])
    return np.clip(np.array([np.median(v[g == k], 0) if (g == k).any() else [cent[k]] * 3 for k in range(n)]), 0, 255)
def paletas(cubos, amostras):
    def junta(tipo): v = np.concatenate([T.reshape(-1, 3) for a, c in zip(amostras, cubos) if c["tipo"] == tipo and c["lado"] >= 0 for T in a.values() if T is not None]); return v[~np.isnan(v[:, 0])]
    o = junta("osso"); o = o[(o[:, 0] - o[:, 2] > 25) & (lum(o) > 85)]; q = np.quantile(lum(o), (.01, .985)); o = o[(lum(o) > q[0]) & (lum(o) < q[1])]; g = junta("negro"); g = g[(g.max(1) - g.min(1) < 26) & (lum(g) < 130)]
    return dict(osso=paleta(o, TONS["osso"]), negro=paleta(g, TONS["negro"]))


def estica(T, w, h): a, b = T.shape[:2]; return T[np.minimum((np.arange(h) + .5) * a // h, a - 1).astype(int)][:, np.minimum((np.arange(w) + .5) * b // w, b - 1).astype(int)]
def completar(T, outras):
    """Preenche os texels escondidos: primeiro com a face vizinha mais conhecida, depois com o texel visível mais próximo."""
    h, w = T.shape[:2]; falta = np.isnan(T[..., 0])
    if not falta.any(): return T
    for o in outras:
        if o is None: continue
        T = np.where(np.isnan(T), estica(o, w, h), T)
    falta = np.isnan(T[..., 0])
    if falta.all() or not falta.any(): return T
    ys, xs = np.nonzero(~falta); C = T.copy()
    for y, x in zip(*np.nonzero(falta)): k = (np.abs(ys - y) * 1.01 + np.abs(xs - x)).argmin(); C[y, x] = T[ys[k], xs[k]]
    return C


def pintar(cubos, amostras):
    """Textura RGBA de cada face de cada cubo."""
    pal = paletas(cubos, amostras); saida = []; reserva = {}
    for i, c in enumerate(cubos):
        if c["lado"] == -1:
            e = saida[-1]; saida.append({f: (None if e[TROCA.get(f, f)] is None else e[TROCA.get(f, f)][:, ::-1]) for f in FACES}); continue
        a = {f: (None if T is None else T.copy()) for f, T in amostras[i].items()}; tipo = c["tipo"]
        if c["lado"] == 0:
            for f, g in (("west", "east"), ("east", "west")):
                if a[f] is not None: a[f] = np.where(np.isnan(a[f]), amostras[i][g][:, ::-1], a[f])
        for f in FACES:       # uma nesga visível não vale a emenda: a face toda vem da vizinha
            if a[f] is not None and .0 < 1 - np.isnan(a[f][..., 0]).mean() < .25 and tipo in ("osso", "negro") and a[f].shape[0] * a[f].shape[1] > 6: a[f][:] = np.nan
        pronto = {}
        for f in FACES:
            if a[f] is None: pronto[f] = None; continue
            h, w = a[f].shape[:2]; T = completar(a[f], sorted((a[g] for g in VIZINHAS[f] if a[g] is not None), key=lambda o: np.isnan(o).mean()) if tipo != "dente" else [])
            vaz = np.isnan(T[..., 0]); y, x = np.mgrid[0:h, 0:w]
            if vaz.any():       # nada desta caixa aparece: placas em degraus com os tons do meio
                p = pal["negro" if tipo == "negro" else "osso"]; m = len(p) // 2; T = np.where(vaz[..., None], (p * (.62 if tipo == "escuro" else 1))[np.clip(m + 1 - ((y + (x + 1) // 2) % 4) + (y % 2), 0, len(p) - 1)] if tipo != "dente" else np.array([205, 200, 184.]), T)
            if tipo == "dente": img = np.array([[150, 146, 134], [186, 181, 167], [212, 207, 191]], float)[np.abs(lum(T)[..., None] - (146, 181, 206)).argmin(-1)]
            elif tipo == "escuro": img = np.clip(T, 0, 255)
            else:
                ops = pal["negro"] if tipo == "negro" else np.concatenate([pal["osso"], pal["negro"]]) if tipo == "punho" else pal["osso"]
                if tipo in ("negro", "punho"): escuro = T.max(-1) - T.min(-1) < 30
                d = np.abs(lum(T)[..., None] - lum(ops))
                if tipo == "punho": n = len(pal["osso"]); d = np.where(np.arange(len(ops)) >= n, np.where(escuro[..., None], d, 999), np.where(escuro[..., None], 999, d))
                img = ops[d.argmin(-1)]
                if c["nome"] in ("focinho", "cranio", "queixo"):      # olho, narinas e dentes pintados na própria caixa ficam com a cor da imagem
                    s = T.max(-1) - T.min(-1); l = lum(T); fora = (l < 75) | (s < 48) & (l > 120) | (T[..., 0] - T[..., 2] > 125) & (T[..., 2] < 60)
                    img = np.where((fora & ~np.isnan(a[f][..., 0]))[..., None], np.clip(T, 0, 255), img)
            alfa = np.full((h, w, 1), 255.0)
            if c["mascara"]:
                m = np.array([[ch == "#" for ch in l.ljust(w)] for l in c["mascara"]]); alfa = (m[:, ::-1] if f in ("east", "south") else m)[..., None] * 255.0
            pronto[f] = np.concatenate([img, alfa], -1).round().astype(np.uint8)
        saida.append(pronto)
    return saida, pal
