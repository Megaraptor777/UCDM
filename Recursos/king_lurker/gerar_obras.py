"""
O que o King Lurker põe no mundo com as suas habilidades, na pele, no ouro e nas cores dele:

- `ovo`: o ovo de ouro dos seus filhos, com a casca que racha antes de abrir; `jato`: o ácido do Ferrão Real; `coroa`: a coroa do Herdeiro (a
  mesma da cabeça dele, coluna por coluna);
- itens/king_lurker_crown.png: a Coroa do King Lurker (o troféu), igual à da cabeça; itens/usurper_crown.png e usurper_crown_side.png: a Coroa do
  Usurpador, a falsificação de cobre dourado com vidro no lugar dos rubis (ícone e modelo de vestir);
- king_wall.png (a muralha da Barreira Primordial) e king_acid.png (a poça do ferrão).

Monta o projeto king_works no Blockbench (porta 3000), grava king_works.bbmodel e exporta assets/ucdm/bbmodel/king_works.json e king_works.png.
Só padrões regulares, nunca ruído. Rode com o Blockbench aberto:  python Recursos/king_lurker/gerar_obras.py
"""
import base64, io, json, os, sys
import numpy as np
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, AQUI); sys.path.insert(1, os.path.join(AQUI, "..", "sageki")); ASSETS = os.path.join(AQUI, "..", "..", "src", "main", "resources", "assets", "ucdm")
from pintura import FACES, OURO, COROA, tamanho
from modelo import COLUNAS

O = {k: np.array(v, float) for k, v in OURO.items()}; CASCA = np.array([(150, 92, 26), (190, 124, 34), (224, 158, 44), (244, 192, 68), (252, 220, 110)], float); ACIDO = np.array([(58, 92, 14), (96, 146, 20), (142, 196, 34), (190, 232, 66), (228, 252, 132)], float)
ossos, cubos = [], []
def osso(nome, pai, x, y, z): ossos.append(dict(nome=nome, pai=pai, pivo=[x, y, z]))
def peca(no, nome, c, t, tipo, rot=(0, 0, 0), **k): cubos.append(dict(osso=no, nome=nome, c=c, t=t, tipo=tipo, rot=rot, **k))
def anel(no, prefixo, cy, tipo):
    for i in range(7):
        for j in range(7):
            if 0 < i < 6 and 0 < j < 6: continue
            k = COLUNAS[j if i in (0, 6) else i]; peca(no, f"{prefixo}_{i}{j}", (i - 3, cy + k / 2, j - 3), (1, k, 1), tipo, i=i, j=j)
# o ovo: camadas que afinam para cima, apoiado no chão
osso("ovo", None, 0, 0, 0)
for n, (y0, y1, g) in enumerate(((0, 1.6, 6.4), (1.2, 7.4, 8.6), (6.8, 10.4, 7.2), (10, 12, 5.0))): peca("ovo", f"o_casca{n + 1}", (0, (y0 + y1) / 2, 0), (g, y1 - y0, g), "casca", n=n)
peca("ovo", "o_faixa", (0, 4.2, 0), (9.0, 1.4, 9.0), "faixa")
# o jato de ácido: a frente cheia e duas gotas atrás (+z)
osso("jato", None, 0, 0, 0); peca("jato", "j_gota1", (0, 0, 0), (3.6, 3.6, 5.2), "acido"); peca("jato", "j_gota2", (.5, .4, 4.2), (2.4, 2.4, 3.6), "acido"); peca("jato", "j_gota3", (-.3, -.3, 7.2), (1.4, 1.4, 2.8), "acido")
osso("coroa", None, 0, 0, 0); anel("coroa", "k", 0, "ouro")
osso("rachada", None, 0, 0, 0)
for n, (y0, y1, g) in enumerate(((0, 1.6, 6.4), (1.2, 7.4, 8.6), (6.8, 10.4, 7.2), (10, 12, 5.0))): peca("rachada", f"q_casca{n + 1}", (0, (y0 + y1) / 2, 0), (g + .12, y1 - y0 + .12, g + .12), "racha", n=n)


def tela(c, f, w, h):
    y, x = np.mgrid[0:h, 0:w]; A = np.full((h, w, 1), 255.0); t = c["tipo"]; lado = f in ("north", "south", "west", "east")
    if t == "casca":
        borda = np.minimum(x, w - 1 - x); k = 3 - (borda == 0) - (c["n"] == 0) + (c["n"] >= 2) * (y == 0) - ((x + y * 2 + c["n"]) % 5 == 0) if lado else (4 if f == "up" else 1) - (np.minimum(borda, np.minimum(y, h - 1 - y)) == 0); T = CASCA[np.clip(k, 0, 4)]
    elif t == "faixa": T = np.where(((x % 3 == 1) & lado)[..., None], O["R"] if lado else O["."], O["."] if lado else O[":"]); T = np.where(((x % 3 == 1) & lado)[..., None], O["r"], O["."])
    elif t == "racha":
        q = (np.array([2, 3, 3, 2, 1, 1, 2, 3, 4, 4, 3, 2])[(y + c["n"] * 6) % 12] + 3 * FACES.index(f)) % max(1, w); m = (x == q) | (x == (q + 1) % w) & (y % 3 == 0); T = np.where((x == q)[..., None], (255, 236, 150), (255, 168, 40)).astype(float); A = np.where(m & lado, 255.0, 0)[..., None]
    elif t == "acido": T = ACIDO[np.clip(2 + (y == 0) - (y == h - 1) + ((x * 2 + y) % 5 == 0) - (f == "down") + (f == "north"), 0, 4)]
    else:
        i, j = c["i"], c["j"]; col = {"west": j, "east": 6 - j, "north": 6 - i, "south": i}.get(f); G = np.array([[O[q] for q in l] if False else [O.get(q, O["o"]) for q in l] for l in COROA])
        fora = {"west": i == 0, "east": i == 6, "north": j == 0, "south": j == 6}.get(f, True); a = COLUNAS[j if i in (0, 6) else i]
        if lado:
            T = G[7 - a:, col][:, None][:h]; T = T if fora else np.where(T[..., 1:2] < 60, O["o"], T) * .8
        else: T = (G[7 - a, j if i in (0, 6) else i][None, None] * (1.05 if f == "up" else .8)).repeat(h, 0).repeat(w, 1)
    return np.concatenate([np.clip(np.broadcast_to(T, (h, w, 3)), 0, 255), A], -1).round().astype(np.uint8)


def empacota(LARG=64):
    telas, faces = [], []
    for c in cubos:
        w, h, d = (max(1, round(v)) for v in c["t"]); f_ = {}
        for f in FACES: telas.append(tela(c, f, *((w, h) if f in ("north", "south") else (d, h) if f in ("east", "west") else (w, d)))); f_[f] = len(telas) - 1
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
    for T, (x, y) in zip(uni, lugar): atlas[y:y + T.shape[0], x:x + T.shape[1]] = T
    return Image.fromarray(atlas, "RGBA"), [{f: [lugar[qual[i]][0], lugar[qual[i]][1], lugar[qual[i]][0] + telas[i].shape[1], lugar[qual[i]][1] + telas[i].shape[0]] for f, i in f_.items()} for f_ in faces]


def icone(falsa):
    """A placa da frente da coroa da imagem, texel por texel em tamanho dobrado, com a placa de trás no fundo dos vãos e o contorno escuro."""
    T = np.zeros((16, 16, 4)); cor = lambda q: np.array((FALSO if falsa else OURO).get(q, (FALSO if falsa else OURO)["o"]), float)
    def bloco(j, r, c, k=1.0):       # a coluna j, a fiada r de baixo para cima
        for dy in (0, 1):
            for dx in (0, 1): T[13 - 2 * r + dy, 1 + 2 * j + dx] = (*np.clip(c * k * (1.05 if dy == 0 else .96), 0, 255), 255)
    for j in range(7):
        for r in range(COLUNAS[j]): bloco(j, r, cor(COROA[6 - r][j]))
    for j in (1, 5): bloco(j, 3, cor("b"), .72)
    m = T[..., 3] > 0; b = np.zeros_like(m); b[1:] |= m[:-1]; b[:-1] |= m[1:]; b[:, 1:] |= m[:, :-1]; b[:, :-1] |= m[:, 1:]; T[b & ~m] = (*((64, 36, 20) if falsa else (92, 54, 8)), 255); return T
VIDRO = {"R": (56, 120, 168), "r": (92, 172, 214)}
FALSO = {".": (150, 92, 52), ":": (170, 108, 60), "o": (188, 124, 66), "c": (206, 146, 80), "C": (226, 172, 104), "b": (136, 82, 46), "R": (56, 120, 168), "r": (92, 172, 214)}


def folhas():
    os.makedirs(os.path.join(AQUI, "itens"), exist_ok=True); salva = lambda n, T: Image.fromarray(np.clip(T, 0, 255).astype(np.uint8), "RGBA").save(os.path.join(AQUI, n + ".png"))
    salva("itens/king_lurker_crown", icone(False)); salva("itens/usurper_crown", icone(True))
    S = np.zeros((16, 16, 4))       # a placa da falsa coroa, com zinabre nas emendas
    for y in range(7):
        for x in range(7): q = COROA[y][x]; S[y, x] = (*FALSO.get(q, FALSO["o"]), 255) if q in FALSO else (*FALSO["o"], 255); S[y, x, :3] = (92, 150, 118) if (x + 2 * y) % 9 == 0 and q not in "rR" else S[y, x, :3]
    salva("itens/usurper_crown_side", S)
    N = 32; y, x = np.mgrid[0:N, 0:N]; T = np.zeros((N, N, 4)); d = np.minimum((x + y) % 16, (x - y) % 16); d2 = np.minimum(d, 16 - np.maximum((x + y) % 16, (x - y) % 16)); linha = d2 < 1; borda = d2 == 1; cruz = ((x % 16 < 2) & (y % 16 < 2)); T[..., :3] = np.where(cruz[..., None], (255, 236, 170), np.where(linha[..., None], (255, 176, 60), np.where(borda[..., None], (240, 118, 22), (214, 84, 12)))); T[..., 3] = np.where(cruz, 255, np.where(linha, 215, np.where(borda, 130, 62))); salva("king_wall", T)       # a muralha: losangos de energia, sem emenda dos quatro lados
    N = 48; y, x = np.mgrid[0:N, 0:N]; a = np.arctan2(y - 23.5, x - 23.5); r = np.hypot(x - 23.5, y - 23.5); lim = 19 + 2.2 * np.sin(3 * a + .6) + 1.6 * np.sin(5 * a + 2); T = np.zeros((N, N, 4)); k = np.where(r > lim - 2, 1, np.where(r > lim - 5, 2, 3)); T[..., :3] = ACIDO[k]; T[..., 3] = np.where(r < lim, 225, 0)
    for bx, by, br in ((16, 15, 3.2), (31, 19, 2.4), (20, 31, 2.6), (33, 32, 3.4), (24, 23, 1.8)): q = np.hypot(x - bx, y - by); T[(q < br)] = (*ACIDO[4], 240); T[(q < br - 1.1)] = (*ACIDO[2], 230)
    salva("king_acid", T)


def modelo_da_coroa():
    """O modelo de item das duas coroas: na mão e no inventário, o ícone; na cabeça, o anel de colunas."""
    lista = []
    for i in range(7):
        for j in range(7):
            if 0 < i < 6 and 0 < j < 6: continue
            k = COLUNAS[j if i in (0, 6) else i]; x, z = 1 + 2 * i, 1 + 2 * j; f = {}
            for n, col in (("west", j), ("east", 6 - j), ("north", 6 - i), ("south", i)): f[n] = dict(uv=[col, 7 - k, col + 1, 7], texture="#side")
            for n in ("up", "down"): q = j if i in (0, 6) else i; f[n] = dict(uv=[q, 7 - k, q + 1, 8 - k], texture="#side")
            lista.append({"from": [x, 0, z], "to": [x + 2, 2 * k, z + 2], "faces": f})
    os.makedirs(os.path.join(ASSETS, "models", "item"), exist_ok=True)
    json.dump({"textures": {"side": "ucdm:item/usurper_crown_side", "particle": "ucdm:item/usurper_crown_side"}, "elements": lista, "display": {"head": {"translation": [0, 11.2, 0], "scale": [1.08, .85, 1.08]}}}, open(os.path.join(ASSETS, "models", "item", "usurper_crown_worn.json"), "w", encoding="utf-8", newline="\n"), separators=(",", ":"))


if __name__ == "__main__":
    folhas(); modelo_da_coroa(); atlas, uvs = empacota(); b = io.BytesIO(); atlas.save(b, "PNG"); print("atlas", atlas.size, len(cubos), "cubos")
    import blockbench
    from construir_modelo import MONTAR
    from exportar import export
    lista = []
    for c, u in zip(cubos, uvs): t = np.maximum(c["t"], .02) / 2; lista.append(dict(osso=c["osso"], nome=c["nome"], de=[round(float(v), 4) for v in np.array(c["c"]) - t], ate=[round(float(v), 4) for v in np.array(c["c"]) + t], origem=[round(float(v), 4) for v in c["c"]], rot=[float(v) for v in c["rot"]], faces=u))
    dados = dict(tex=list(atlas.size), png=base64.b64encode(b.getvalue()).decode().replace("/", "_"), ossos=ossos, cubos=lista)
    print(blockbench.js(MONTAR.replace("king_lurker", "king_works").replace("__DADOS__", json.dumps(dados)))); texto = blockbench.js("Codecs.project.compile({compressed: false})")
    with open(os.path.join(AQUI, "king_works.bbmodel"), "w", encoding="utf-8", newline="\n") as arq: arq.write(texto if isinstance(texto, str) else json.dumps(texto))
    export(os.path.join(AQUI, "king_works.bbmodel"), "king_works", AQUI, None, -1)
