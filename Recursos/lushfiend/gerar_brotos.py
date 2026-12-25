"""
O que brota do chão nas habilidades do Lushfiend, com a mesma pedra, o mesmo musgo e as mesmas pétalas do corpo dele:

- `mao`: a mão gigante (antebraço, palma, três dedos de garra e polegar, com juntas próprias);
- `planta`: a flor carnívora (caule em três gomos e duas mandíbulas); `placa`: uma placa das costas cravada no chão; `cerca`: o cipó que as liga;
- `espinho`: os espinhos de pedra do Coração de Esmeralda; `raiz`: as Raízes Sugadoras; `broto`: a flor na cabeça dos controlados;
- itens/dormant_bloom*.png: a Flor Adormecida (bloco e ícone).

Monta o projeto lush_growth no Blockbench (porta 3000), grava lush_growth.bbmodel e exporta assets/ucdm/bbmodel/lush_growth.json e lush_growth.png.
Rode com o Blockbench aberto:  python Recursos/lushfiend/gerar_brotos.py
"""
import base64, io, json, os, sys
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki"))
from pintura import FACES, ROSA, MATO, petala

PELE = np.array(Image.open(os.path.join(AQUI, "lushfiend.png")).convert("RGBA")).astype(float); U = json.load(open(os.path.join(AQUI, "atlas.json"), encoding="utf-8"))
def recorte(n, f): u = U[n][f]; return PELE[min(u[1], u[3]):max(u[1], u[3]), min(u[0], u[2]):max(u[0], u[2]), :3]
def eh_musgo(T): return (T[..., 1] > 1.12 * T[..., 0]) & (T[..., 1] > 1.35 * T[..., 2])
PEDRAS = [T for n, f in (("ante1_e", "south"), ("ante1_e", "west"), ("canela_e", "west"), ("canela_e", "south"), ("costela", "south"), ("abdome", "north"), ("bacia", "west"), ("palma_e", "west")) for T in [recorte(n, f)] if eh_musgo(T).mean() < .25]
m = np.concatenate([recorte(n, "up").reshape(-1, 3) for n in ("corcova", "ombreira_e", "cranio")]); m = m[eh_musgo(m)]; MUSGO = np.array([np.median(p, 0) for p in np.array_split(m[np.argsort(m @ (.3, .59, .11))], 6)])
p_ = np.concatenate([T.reshape(-1, 3) for T in PEDRAS]); p_ = p_[~eh_musgo(p_)]; CINZA = np.array([np.median(p, 0) for p in np.array_split(p_[np.argsort(p_.sum(1))], 7)])
def acaso(*n):
    h = 2166136261
    for k in n: h = ((h ^ (int(k) + 1013)) * 16777619) & 0xffffffff; h ^= h >> 13
    return h % 997 / 997
def pedra(w, h, s):
    """Um pedaço da própria pele do Lushfiend, sem o musgo, espelhado para cobrir a face."""
    T = PEDRAS[s % len(PEDRAS)]; H, W = T.shape[:2]; y, x = np.mgrid[0:h, 0:w]; y = (y + s * 3) % (2 * H); x = (x + s * 5) % (2 * W); T = T[np.where(y < H, y, 2 * H - 1 - y), np.where(x < W, x, 2 * W - 1 - x)].copy(); g = eh_musgo(T)
    T[g] = CINZA[np.clip((T[g] @ (.3, .59, .11) / 16).astype(int), 1, 5)]; return T
def cobre(T, fundo, s):
    """Musgo que escorre de cima: cada coluna desce até um ponto, em degraus."""
    h, w = T.shape[:2]
    for x in range(w):
        d = fundo * (.55 + .9 * acaso(x // 2, s)) - (x % 2)
        for y in range(h):
            if y < d: T[y, x] = MUSGO[int(np.clip(4.6 - 3.4 * y / max(1, d) + 1.2 * (acaso(x // 2, y // 2, s) - .5), 0, 5))]
    return T
def tela(tipo, f, w, h, s, musgo):
    y, x = np.mgrid[0:h, 0:w]; A = np.full((h, w, 1), 255.0)
    if tipo == "petala": T = petala(11, 16)[:, :, :]; return T if f in ("north", "south") else None
    if tipo in ("cipo", "folha") and f not in ("north", "south"): return None
    if tipo == "cipo":      # a cerca: três cipós trançados, com folhas e espinhos
        fica = np.zeros((h, w), bool); C = np.zeros((h, w, 3))
        for k in range(3):
            c = np.round((w - 1) / 2 + (w / 2 - 2.2) * np.sin(2 * np.pi * (y[:, 0] / h * 1.5 + k / 3))).astype(int)
            for j in range(h):
                for d in (0, 1): i = min(w - 1, max(0, c[j] + d)); fica[j, i] = True; C[j, i] = MATO[(j // 2 + k + d) % 3]
                if j % 5 == k: i = min(w - 1, max(0, c[j] + (2 if (j // 5) % 2 else -1))); fica[j, i] = True; C[j, i] = MATO[3]
                if j % 9 == k * 3 and 0 < c[j] - 2: fica[j, c[j] - 2] = fica[j, c[j] - 1] = True; C[j, c[j] - 2] = ROSA[4]; C[j, c[j] - 1] = ROSA[2]
        return np.concatenate([C, np.where(fica, 255.0, 0)[..., None]], -1)
    if tipo == "folha": k = np.abs(x - (w - 1) / 2); larg = (w / 2) * np.sin(np.pi * np.clip((y + 1.2) / (h + .6), 0, 1)) ** .8; T = MATO[np.clip(1 + (k > 0).astype(int) + (k > larg - 1.2) - (y > h * .7), 0, 3)]; return np.concatenate([T, np.where(k <= larg, 255.0, 0)[..., None]], -1)
    if tipo in ("pedra", "placa"):
        T = pedra(w, h, s)
        if tipo == "placa" and f != "up": T = np.clip(T * (1.12 - .24 * y / max(1, h - 1))[..., None], 0, 255)
        if musgo and f == "up": T = MUSGO[np.clip((2.6 + 2.6 * np.array([[acaso(a // 2, b // 2, s) for a in range(w)] for b in range(h)])).astype(int), 0, 5)]
        elif musgo and f != "down": T = cobre(T, musgo, s)
    elif tipo == "garra": T = np.array([(22, 22, 25), (30, 30, 33), (40, 40, 44), (54, 54, 58)], float)[np.clip(2 - (y * 3 // max(1, h)) + (x == 0), 0, 3)]
    elif tipo == "dente": T = np.array([(214, 206, 178), (196, 186, 156), (170, 158, 128)], float)[np.clip(y * 3 // max(1, h), 0, 2)]
    elif tipo == "caule": T = MATO[np.clip(1 + (x == 0) - (x == w - 1) + (y % 4 == 0) * (x % 2), 0, 3)]
    elif tipo == "mandibula": T = ROSA[np.clip(3 - (y >= h - 1) - (x % 4 == 0) + (f == "up") - 2 * (f == "down"), 0, 5)]; T = np.where(((x * 3 + y * 5) % 11 == 0)[..., None], ROSA[5], T)
    elif tipo == "goela": T = np.array([(120, 18, 44), (150, 28, 56), (92, 12, 36)], float)[(x // 2 + y // 2) % 3]
    elif tipo == "miolo": r = np.maximum(np.abs(x - (w - 1) / 2) / w, np.abs(y - (h - 1) / 2) / h) * 2; T = np.array([(236, 214, 96), (206, 168, 60), (150, 108, 40)], float)[np.clip((r * 2.4).astype(int), 0, 2)]
    elif tipo == "raiz": T = np.array([(48, 36, 26), (64, 48, 34), (82, 62, 42), (100, 78, 52)], float)[np.clip(1 + (x == 0) + (y % 5 == 0) - (x == w - 1), 0, 3)]; T = cobre(T, musgo, s) if musgo and f != "down" else T
    return np.concatenate([T, A], -1)

ossos, cubos = [], []
def osso(nome, pai, x, y, z): ossos.append(dict(nome=nome, pai=pai, pivo=[x, y, z]))
def peca(no, nome, c, t, tipo, rot=(0, 0, 0), musgo=0, origem=None): cubos.append(dict(osso=no, nome=nome, c=c, t=t, tipo=tipo, rot=rot, musgo=musgo, origem=origem or c))

# ------------------------------------------------------------ a mão gigante (dedos para cima, palma para a frente, -z)
osso("mao", None, 0, 0, 0)
peca("mao", "m_ante1", (0, 6, 0), (10.4, 15, 10.8), "pedra", musgo=5); peca("mao", "m_ante2", (0, 15.6, 0), (8.6, 11, 9), "pedra", musgo=2.4); peca("mao", "m_esporao", (0, 11.5, 6.6), (3, 9, 3.4), "pedra", (-24, 0, 0), 2)
osso("palma", "mao", 0, 20.4, 0); peca("palma", "m_palma", (0, 25.8, .1), (11.6, 11.2, 5.8), "pedra", musgo=2); peca("palma", "m_nos", (0, 30.6, .5), (12.3, 3.2, 6.4), "pedra", musgo=2.2)
for k, x in ((1, -4.1), (2, 0), (3, 4.1)):
    osso(f"dedo{k}a", "palma", x, 31.4, .6); peca(f"dedo{k}a", f"m_dedo{k}a", (x, 34.4, .6), (3.4, 7, 3.8), "pedra", musgo=1.4); osso(f"dedo{k}b", f"dedo{k}a", x, 37.4, .6); peca(f"dedo{k}b", f"m_dedo{k}b", (x, 40, .6), (3.0, 5.8, 3.3), "pedra"); peca(f"dedo{k}b", f"m_unha{k}", (x, 44, .4), (2.2, 3.4, 2.3), "garra")
osso("polegara", "palma", 5.6, 23, -.4); peca("polegara", "m_polegara", (7.6, 25.4, -.4), (3.4, 7, 3.7), "pedra", (0, 0, -38), 1); osso("polegarb", "polegara", 9.7, 28, -.4); peca("polegarb", "m_polegarb", (10.6, 29.8, -.4), (3, 5.2, 3.2), "pedra", (0, 0, -24)); peca("polegarb", "m_unha4", (11.9, 32.9, -.6), (2.2, 3, 2.2), "garra", (0, 0, -24))
# ------------------------------------------------------------ a flor carnívora (boca para a frente, -z)
osso("planta", None, 0, 0, 0)
for k in range(6): a = 60 * k; s, c = np.sin(np.radians(a)), np.cos(np.radians(a)); peca("planta", f"p_folha{k + 1}", (float(-s * 6.4), 2.2, float(-c * 6.4)), (6, 13, .02), "folha", (-66, a, 0))
osso("caule1", "planta", 0, 0, 0); peca("caule1", "p_caule1", (0, 4.4, 0), (3, 9.4, 3), "caule"); osso("caule2", "caule1", 0, 8.6, 0); peca("caule2", "p_caule2", (0, 12.6, 0), (2.7, 9, 2.7), "caule"); osso("caule3", "caule2", 0, 16.6, 0); peca("caule3", "p_caule3", (0, 19.8, 0), (2.4, 7.4, 2.4), "caule")
peca("caule2", "p_folha7", (3.4, 13.4, 0), (4, 8, .02), "folha", (0, 0, -58)); peca("caule2", "p_folha8", (-3.4, 11.4, 0), (4, 8, .02), "folha", (0, 0, 58))
osso("cabeca", "caule3", 0, 23, 0)
for k in range(8): a = 45 * k; s, c = np.sin(np.radians(a)), np.cos(np.radians(a)); peca("cabeca", f"p_petala{k + 1}", (float(s * 7.4), float(24.6 + c * 7.4), 2.4 + .12 * (k * 3 % 8)), (7.4, 10.6, .02), "petala", (0, 0, -a))
peca("cabeca", "p_nuca", (0, 24.6, .6), (7.4, 7.4, 4.4), "mandibula")
osso("queixo", "cabeca", 0, 23.4, -.6); osso("cima", "cabeca", 0, 25.6, -.6)
peca("queixo", "p_queixo", (0, 22.4, -5.4), (9.4, 3, 10), "mandibula"); peca("queixo", "p_lingua", (0, 24.0, -5.2), (7.6, .4, 8.4), "goela"); peca("cima", "p_cima", (0, 27.2, -5.6), (9.8, 3.6, 10.6), "mandibula"); peca("cima", "p_ceu", (0, 25.3, -5.4), (7.8, .4, 8.8), "goela")
for k in range(4):
    x = -3.6 + 2.4 * k; peca("queixo", f"p_db{k + 1}", (x, 24.6, -9.9), (.9, 2.2, .9), "dente"); peca("cima", f"p_dc{k + 1}", (x + 1.2 if k < 3 else -4.4, 24.8, -10.4), (.9, 2.2, .9), "dente")
for k in range(3):
    for x, l in ((-4.3, "e"), (4.3, "d")): peca("queixo", f"p_dl{k + 1}{l}", (x, 24.5, -7.6 + 2.6 * k), (.9, 2, .9), "dente"); peca("cima", f"p_du{k + 1}{l}", (x * 1.05, 24.8, -8.9 + 2.6 * k), (.9, 2, .9), "dente")
# ------------------------------------------------------------ uma placa das costas, cravada
osso("placa", None, 0, 0, 0)
for i, h in enumerate((9.6, 15.4, 21.4, 25.6, 13.0)): peca("placa", f"c_ripa{i + 1}", (0, h / 2 - 2, (i - 2) * 3.4), (3.2 - .16 * (i % 2) - .06 * i, h, 3.7), "placa", musgo=3.4)
peca("placa", "c_torrao", (0, .6, 0), (7, 3.4, 18.4), "pedra", musgo=2)
osso("cerca", None, 0, 0, 0); peca("cerca", "c_cipo1", (0, 13, .4), (24, 26, .02), "cipo"); peca("cerca", "c_cipo2", (0, 12.4, -.9), (24, 24, .02), "cipo", (0, 180, 0))
# ------------------------------------------------------------ os espinhos de pedra
osso("espinho", None, 0, 0, 0)
for k, (x, z, h, rx, rz) in enumerate(((0, 0, 1, -6, 4), (-5, 3.4, .66, 16, 20), (5.2, 2.4, .72, 12, -20), (1.4, -5.4, .58, -22, -8))):
    for i, (y0, y1, g) in enumerate(((-3, 10, 5.4), (8, 19, 3.7), (17.4, 26, 2.1))): peca("espinho", f"e{k + 1}_{i + 1}", (x, (y0 + y1) / 2 * h, z), (g * (h + 1) / 2, (y1 - y0) * h, g * (h + 1) / 2 - .1), "placa", (rx, 0, rz), 3 if i == 0 else 0, (x, 0, z))
# ------------------------------------------------------------ as raízes que prendem
osso("raiz", None, 0, 0, 0)
for k in range(6):
    a = 60 * k + 12; n = f"raiz{k + 1}"; s, c = np.sin(np.radians(a)), np.cos(np.radians(a)); q = (float(-s * 10), 0.0, float(-c * 10)); osso(n, "raiz", *q)
    for i, (dr, y, h, g, inc) in enumerate(((0, 4.6, 12, 3.4, -10), (-2.4, 14.4, 11, 2.7, -30), (-6.6, 21.4, 8.6, 2, -62))): peca(n, f"r{k + 1}_{i + 1}", (float(-s * (10 + dr)), y, float(-c * (10 + dr))), (g, h, g), "raiz", (-inc, a, 0), 3 if i == 0 else 0)
# ------------------------------------------------------------ a flor na cabeça de quem ele controla
osso("broto_caule", None, 0, 0, 0); peca("broto_caule", "b_caule", (0, 4, 0), (1.2, 8, 1.2), "caule"); osso("broto", None, 0, 0, 0); peca("broto", "b_miolo", (0, 4.7, 0), (3.2, 1.6, 3.2), "miolo")
for k in range(8): a = 45 * k; s, c = np.sin(np.radians(a)), np.cos(np.radians(a)); peca("broto", f"b_petala{k + 1}", (float(-s * 4.4), 5 + .08 * (k * 3 % 8), float(-c * 4.4)), (4.6, 7.4, .02), "petala", (-76, a, 0))


def empacota(LARG=128):
    telas, faces = [], []
    for n, c in enumerate(cubos):
        w, h, d = (max(1, round(v)) for v in c["t"]); f_ = {}
        for i, f in enumerate(FACES):
            T = tela(c["tipo"], f, *((w, h) if f in ("north", "south") else (d, h) if f in ("east", "west") else (w, d)), n * 7 + i, c["musgo"])
            if T is not None: telas.append(T); f_[f] = len(telas) - 1
        faces.append(f_)
    unicas, qual = {}, []
    for T in telas: qual.append(unicas.setdefault(T.tobytes() + bytes(T.shape[:2]), len(unicas)))
    uni = [None] * len(unicas)
    for T, q in zip(telas, qual): uni[q] = T
    lugar = [None] * len(uni); x = y = alt = 0
    for i in sorted(range(len(uni)), key=lambda i: (-uni[i].shape[0], -uni[i].shape[1])):
        h, w = uni[i].shape[:2]
        if x + w > LARG: x, y, alt = 0, y + alt, 0
        lugar[i] = (x, y); x += w; alt = max(alt, h)
    H = 64
    while H < y + alt: H *= 2
    atlas = np.zeros((H, LARG, 4), np.uint8)
    for T, (x, y) in zip(uni, lugar): atlas[y:y + T.shape[0], x:x + T.shape[1]] = np.clip(T, 0, 255)
    return Image.fromarray(atlas, "RGBA"), [{f: [lugar[qual[i]][0], lugar[qual[i]][1], lugar[qual[i]][0] + telas[i].shape[1], lugar[qual[i]][1] + telas[i].shape[0]] for f, i in f_.items()} for f_ in faces]


def adormecida():
    """A Flor Adormecida: a pétala e o miolo do bloco, e o ícone visto de cima."""
    P = np.zeros((16, 16, 4)); P[:, :11] = petala(11, 16); M = np.zeros((16, 16, 4)); y, x = np.mgrid[0:16, 0:16]; r = np.hypot(x - 7.5, y - 7.5); a = np.arctan2(y - 7.5, x - 7.5)
    M[..., :3] = np.where((r < 3.2)[..., None], np.array([(92, 210, 60), (150, 244, 96), (46, 140, 40)])[np.clip((r + (x + y) % 2 * .6).astype(int) % 3, 0, 2)], ROSA[np.clip((r / 1.7).astype(int), 0, 3)]); M[..., 3] = 255
    I = np.zeros((16, 16, 4)); raio = 3.3 + 4.9 * np.abs(np.cos(4 * a)) ** 1.6; dentro = r < raio; I[..., :3] = ROSA[np.clip((1 + r / 1.7 + (r > raio - 1.3)).astype(int), 0, 5)]; I[..., 3] = np.where(dentro, 255, 0); c = r < 2.2; I[c, :3] = (92, 210, 60); I[r < 1, :3] = (176, 250, 120)
    os.makedirs(os.path.join(AQUI, "itens"), exist_ok=True)
    for n, T in (("dormant_bloom_petal", P), ("dormant_bloom_heart", M), ("dormant_bloom", I)): Image.fromarray(np.clip(T, 0, 255).astype(np.uint8), "RGBA").save(os.path.join(AQUI, "itens", n + ".png"))


if __name__ == "__main__":
    import blockbench
    from construir_modelo import MONTAR
    from exportar import export
    adormecida(); atlas, uvs = empacota(); b = io.BytesIO(); atlas.save(b, "PNG"); print("atlas", atlas.size, len(cubos), "cubos"); lista = []
    for c, u in zip(cubos, uvs): t = np.maximum(c["t"], .02) / 2; lista.append(dict(osso=c["osso"], nome=c["nome"], de=[round(float(v), 4) for v in np.array(c["c"]) - t], ate=[round(float(v), 4) for v in np.array(c["c"]) + t], origem=[round(float(v), 4) for v in c["origem"]], rot=[float(v) for v in c["rot"]], faces=u))
    dados = dict(tex=list(atlas.size), png=base64.b64encode(b.getvalue()).decode().replace("/", "_"), ossos=ossos, cubos=lista)
    print(blockbench.js(MONTAR.replace("lushfiend", "lush_growth").replace("__DADOS__", json.dumps(dados)))); texto = blockbench.js("Codecs.project.compile({compressed: false})")
    with open(os.path.join(AQUI, "lush_growth.bbmodel"), "w", encoding="utf-8", newline="\n") as arq: arq.write(texto if isinstance(texto, str) else json.dumps(texto))
    export(os.path.join(AQUI, "lush_growth.bbmodel"), "lush_growth", AQUI, None, -1)
