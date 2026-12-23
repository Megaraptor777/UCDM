"""Pincéis da textura da Mater Natura Gaia: madeira, musgo, folhas, samambaias e raminhos. Tudo sai de sementes fixas, então
rodar de novo dá sempre a mesma imagem."""
import zlib
import numpy as np


def cor(h): return (int(h[1:3], 16), int(h[3:5], 16), int(h[5:7], 16), 255)


MADEIRA = [cor(c) for c in ("#573422", "#724930", "#86583b", "#946646", "#a07050", "#ac7c58", "#bb8b64")]
MUSGO = [cor(c) for c in ("#3a4b1f", "#4a6026", "#5c782d", "#6e8f35", "#87a942")]
FOLHA = [cor(c) for c in ("#26391b", "#344c22", "#425e29", "#4f6d2f", "#607f38", "#728f42")]     # a membrana das asas, oliva
RAMO = [cor(c) for c in ("#28431f", "#345526", "#42692e", "#517d37", "#619142", "#76a650")]      # raminhos e samambaias, mais vivos
LIQUEN = [cor("#5b5426"), cor("#675f2c"), cor("#54522a")]      # musgo ralo sobre a madeira
GARRA = [cor(c) for c in ("#17100e", "#211815", "#2c211d", "#382b26")]
DENTE = [cor(c) for c in ("#8a6c4c", "#a5875f", "#bda077")]
NADA = (0, 0, 0, 0)


def dado(nome): return np.random.default_rng(zlib.crc32(nome.encode()))


def tela(w, h): return np.zeros((h, w, 4), np.uint8)


def madeira(w, h, r, claro=0, fendas=0.3, veio="v"):
    """Veios corridos ao longo da peça (v) ou deitados (h): cada coluna tem o seu tom, quebrado em trechos, com fendas escuras."""
    if veio == "h": return np.rot90(madeira(h, w, r, claro, fendas), 1).copy()
    tom = np.zeros((h, w), int); base = 3.0
    for x in range(w):
        base = np.clip(base + r.choice([-1, 0, 1]), 2.3, 4.2); y = -int(r.integers(0, 6))
        while y < h:
            n = int(r.integers(4, 12)); tom[max(0, y):max(0, y + n), x] = round(base + r.choice([-1, 0, 0, 0.6, 1])); y += n
    for x in range(w):
        if r.random() < fendas:
            n = int(r.integers(max(2, h // 6), max(3, h * 2 // 5) + 1)); y = int(r.integers(0, max(1, h - n + 1)))
            tom[y:y + n, x] = r.choice([0, 1, 1, 1])
            if x + 1 < w and r.random() < 0.6: tom[y + 1:y + n - 1, x + 1] = np.maximum(tom[y + 1:y + n - 1, x + 1], 4)
    tom = np.clip(tom + claro, 0, 6)
    return np.array(MADEIRA, np.uint8)[tom]


def casca(w, h, r, claro=0):
    """Os lados: manchas largas e baixas, pouco contraste."""
    tom = np.full((h, w), 3)
    for _ in range(max(2, w * h // 7)):
        a, b = int(r.integers(1, 3)), int(r.integers(2, 6)); x, y = int(r.integers(-1, w)), int(r.integers(-2, h))
        tom[max(0, y):max(0, y + b), max(0, x):max(0, x + a)] = r.choice([1, 2, 2, 3, 3, 4])
    for _ in range(w * h // 60):
        x, y, n = int(r.integers(0, w)), int(r.integers(0, h)), int(r.integers(3, 8)); tom[y:y + n, x] = 1
    return np.array(MADEIRA, np.uint8)[np.clip(tom + claro, 0, 6)]


def raiz(img, pontos, larg=1):
    """Uma raiz em relevo: linha clara em degraus com a sombra logo abaixo e à direita."""
    h, w = img.shape[:2]
    for (x0, y0), (x1, y1) in zip(pontos, pontos[1:]):
        n = int(max(abs(x1 - x0), abs(y1 - y0), 1))
        for i in range(n + 1):
            x, y = round(x0 + (x1 - x0) * i / n), round(y0 + (y1 - y0) * i / n)
            for dx, t in [(larg, 1), (larg + 1, 2)] + [(k, 5 if (i // 3) % 2 else 6) for k in range(larg)]:
                if 0 <= x + dx < w and 0 <= y < h: img[y, x + dx] = MADEIRA[t]
    return img


def musgo_cheio(w, h, r):
    tom = np.full((h, w), 2)
    for _ in range(w * h // 3):
        x, y = int(r.integers(0, w)), int(r.integers(0, h)); tom[y:y + int(r.integers(1, 4)), x:x + int(r.integers(1, 3))] = r.choice([1, 2, 3, 3, 4])
    return np.array(MUSGO, np.uint8)[tom]


def musgo_escorre(img, r, alto, borda="topo"):
    """Musgo que cobre a borda e escorre pela madeira em pingos de comprimentos diferentes, com pontos soltos abaixo."""
    v = {"topo": img, "dir": np.rot90(img, 1), "esq": np.rot90(img, -1)}[borda]
    h, w = v.shape[:2]; n = alto
    for x in range(w):
        n = int(np.clip(n + r.choice([-2, -1, 0, 1, 2]), alto * 0.5, alto * 1.6))
        for y in range(min(h, n)): v[y, x] = MUSGO[int(np.clip(3 - y * 2.4 / max(1, n) + r.choice([-0.6, 0, 0.6]), 0, 4))]
        for _ in range(2):
            y = n + int(r.integers(1, max(2, alto)))
            if r.random() < 0.45: v[y:min(h, y + int(r.integers(1, 4))), x] = LIQUEN[int(r.integers(0, 3))] if r.random() < .7 else MUSGO[int(r.integers(0, 3))]
    return img


FORMAS = [["..##...", ".####..", "######.", ".######", "..#####", "....##."], [".##....", "#####..", ".#####.", "..#####", "...###."],
          ["...##..", ".#####.", "#######", ".#####.", "..##..."]]


def folhagem(w, h, r, dentro, sombra):
    """Folhas sobrepostas como telhas. `dentro(x,y,folga)`: onde nasce folha; `sombra(x,y)`: 0 perto dos ossos da asa, 1 longe."""
    img = tela(w, h)
    for y in range(h):
        for x in range(w):
            if dentro(x, y, -2): img[y, x] = FOLHA[0 if (x * 2 + y) % 5 else 1]
    centros = [(x + (y // 3 % 2) * 3 + int(r.integers(-1, 2)), y + int(r.integers(-1, 2))) for y in range(h, -4, -3) for x in range(w, -4, -5)]
    r.shuffle(centros)
    for cx, cy in centros:
        if not dentro(cx, cy, 1): continue
        s = sombra(cx, cy); base = 1.5 + 2.1 * s + r.choice([-0.8, 0, 0, 0.7]); f = FORMAS[int(r.integers(0, 3))]
        for j, linha in enumerate(f):
            for i, c in enumerate(linha):
                x, y = cx - 3 + i, cy - 3 + j
                if c != "#" or not (0 <= x < w and 0 <= y < h): continue
                abaixo = j + 1 >= len(f) or f[j + 1][i] != "#"
                img[y, x] = FOLHA[int(np.clip(round(base + (0.9 if j < 2 else 0) - (1 if abaixo else 0)), 0, 5))]
    return img


def samambaia(w, h, r, claro=0, talo=0.6):
    """Uma fronde em forma de pena: talo marrom, riscos inclinados para a ponta (o topo da imagem) e só a borda serrilhada."""
    img = tela(w, h); c = w // 2
    for y in range(h):
        for x in range(w):
            d = abs(x - c); b = h - 1 - y - round(d * 1.3); t = (h - 1 - y) / h
            if b < 0: continue
            meia = (w / 2) * min(1, 0.35 + t * 2.2) * min(1, (1 - t) * 1.7) + 0.3
            if d > meia * (.5 if b % 4 == 3 else .8 if b % 4 == 2 else 1): continue      # folíolos separados na borda
            tom = [3, 3, 2, 1][b % 4] - (1 if d <= 1 else 0) + (1 if d > meia * .55 else 0)
            img[y, x] = RAMO[int(np.clip(tom + claro + (1 if t > .55 else 0), 0, 5))]
    for y in range(int(h * (1 - talo)), h): img[y, c] = MADEIRA[1 if y % 5 else 2]
    return img


def raminho(folhas, w, h, talo):
    """Um galhinho com poucas folhas grandes, cada uma em degraus e de duas cores. folhas: (x, y do pé, vira para a direita?)."""
    img = tela(w, h)
    for (x0, y0), (x1, y1) in zip(talo, talo[1:]):
        n = max(abs(x1 - x0), abs(y1 - y0), 1)
        for i in range(n + 1): img[round(y0 + (y1 - y0) * i / n), round(x0 + (x1 - x0) * i / n)] = MADEIRA[0]
    for x, y, dirr in folhas:
        for j, linha in enumerate(("##.", "###", "###", ".##", ".##")):     # de baixo para cima
            for i, c in enumerate(linha):
                a = x + (i if dirr else -i); b = y - j
                if c == "#" and 0 <= a < w and 0 <= b < h: img[b, a] = RAMO[(5 if j in (2, 3) else 4) if i == (0 if j < 3 else 1) else 2 if j % 3 else 1]
    return img
