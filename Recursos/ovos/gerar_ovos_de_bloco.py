"""
Os ovos que ficam nos ninhos e covis (blocos): um cubo só, um pouco mais alto do que largo, como o ovo de tartaruga, e tanto maior quanto maior o
bicho. Gera as texturas (64x64, com os quatro lados, o topo e o fundo) em block/ e os modelos do jogo. python Recursos/ovos/gerar_ovos_de_bloco.py
Os tamanhos são os mesmos de MonsterEgg.java.
"""
import json, math, os
from PIL import Image
AQUI = os.path.dirname(os.path.abspath(__file__)); MODELOS = os.path.join(AQUI, "../../src/main/resources/assets/ucdm/models/block")
c = lambda h: tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))
def mistura(a, b, t): return tuple(round(x + (y - x) * t) for x, y in zip(a, b))
# --- o desenho de cada casca: v dá volta no ovo (0 a 4L), y de cima (0) para baixo; devolve a cor, ou None para a casca lisa
def listras(cor, brilho):
    """As listras de energia dos raptores: riscos tortos que descem do alto."""
    def f(v, y, L, H):
        for i, (x0, ate) in enumerate(((.12, .62), (.36, .85), (.62, .5), (.86, .74))):
            x = round((x0 + (v // L) * .0) * L) + (0, 1, 1, 0, -1, -1, 0, 1)[(y // 2 + i * 3 + int(v // L) * 2) % 8]
            if y < ate * H and v % L == x % L: return brilho if y % 4 == 1 else cor
    return f
def topo_de(cor, brilho):
    def f(x, z, L): r = max(abs(x - (L - 1) / 2), abs(z - (L - 1) / 2)); return brilho if r < 1 else cor if min(abs(x - (L - 1) / 2), abs(z - (L - 1) / 2)) < 1 and r > 1.5 else None
    return f
def espinhos(L_, l, m, n, q, s, escuro, barriga):
    """O couro do Sauronyx: os espinhos de neon descem do alto em leque, afinando; no meio de cada lado, as manchas do flanco; embaixo, a barriga clara."""
    ate = (4, 0, 6, 0, 8, 0, 9, 9, 0, 8, 0, 6, 0, 4)
    manchas = {(2, 11): m, (3, 11): l, (3, 12): m, (5, 12): l, (6, 12): L_, (6, 13): l, (5, 13): m, (9, 11): m, (10, 11): L_, (10, 12): l, (11, 12): m}
    def f(v, y, L, H):
        x = int(v % L); fim = ate[x]
        if y < fim: return L_ if y == 0 else q if y < fim * .45 else m if y < fim - 2 else s if y < fim - 1 else n
        if fim and y == fim: return escuro
        if (x, y) in manchas: return manchas[x, y]
        if any((x + a, y + b) in manchas for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))): return escuro
        if y >= H - 4 + (0, 1, 1, 0, 0, 1, 0)[x % 7]: return barriga
        if (x * 5 + y * 3) % 11 == 0: return escuro
    return f
def espinhos_topo(L_, l, m, q, escuro):
    def f(x, z, L):
        a, b = abs(x - (L - 1) / 2), abs(z - (L - 1) / 2); d = max(a, b)
        return L_ if d < 1 else l if d < 2 else q if min(a, b) < 1 or abs(a - b) < .5 else escuro if d < 3 else None
    return f
def faixas(v, y, L, H):
    f = y % 9
    if f in (5, 6, 7): return ("c01c1c", "961212", "6e0a0a")[f - 5]
    if f in (1, 2) and v % 8 in (2, 3): return "fff27a" if f == 1 and v % 8 == 2 else "f0cc12"
def faixas_topo(x, z, L): d = int(max(abs(x - (L - 1) / 2), abs(z - (L - 1) / 2))); return "961212" if d in (3, 4) else "f0cc12" if d < 1 else None
def geada(v, y, L, H):
    # agulhas de gelo que sobem da base e pingentes que descem do alto
    p = v % 6; sobe = (3, 5, 8, 6, 3, 2)[p]; desce = (2, 1, 1, 2, 4, 3)[p]
    if H - 1 - y < sobe: return "f4feff" if p == 2 else "d2f4fb"
    if y < desce: return "f4feff"
def geada_topo(x, z, L): d = abs(x - (L - 1) / 2) + abs(z - (L - 1) / 2); return "f4feff" if d < 2 or min(x, z, L - 1 - x, L - 1 - z) == 0 else "d2f4fb" if abs(abs(x - (L - 1) / 2) - abs(z - (L - 1) / 2)) < .5 else None
def ossos(v, y, L, H):
    """O couro negro do Arkarnis: em cada lado uma fileira de espinhos de osso desce pelo meio, entre as costelas, e uma rachadura vermelha apagada."""
    x = int(v % L); m = abs(x - 5); face = int(v // L)
    if m == 0 and y < H - 3: return ("f0e4c0", "dccfa6", "b3a582", None)[y % 4]
    if m == 1 and y < H - 3 and y % 4 == 1: return "a39674"
    if y in (4, 5, 7, 8, 10, 11) and 2 <= m <= 4: return "3e3c4e" if y in (4, 7, 10) else "100f16"
    if face % 2 == 0 and (x, y) in ((9, 1), (8, 2), (9, 3), (1, 12), (2, 13)): return "8e1a1c"
def ossos_topo(x, z, L):
    a, b = abs(x - 5), abs(z - 5)
    return "f0e4c0" if a + b == 0 else "dccfa6" if min(a, b) == 0 and max(a, b) in (2, 4) else "a39674" if min(a, b) == 0 and max(a, b) == 3 else "3e3c4e" if a == b == 2 else None
def folhagem(v, y, L, H):
    """O Arvoris: folhas sobrepostas, cada fileira cobrindo o talo da de baixo, e um cipo marrom que da a volta."""
    x = int(v % L); face = int(v // L)
    if y == (6, 6, 5, 5, 6, 7, 7, 6)[x]: return "7a5e3e"
    if y == (7, 7, 6, 6, 7, 8, 8, 7)[x]: return "5a422c"
    fila = y // 3; p = (x + 2 * (fila % 2) + 2 * (face % 2)) % 4; q = y % 3
    return (("487430", "528038", "487430", "2a4520"), ("365a26", "778a52", "3e6629", "2a4520"), ("2a4520", "365a26", "2a4520", "22371a"))[q][p]
def folhagem_topo(x, z, L):
    a, b = abs(x - 3.5), abs(z - 3.5)
    return "8c6e4a" if max(a, b) < 1 else "778a52" if abs(a - b) < .5 and a < 3 else "528038" if min(a, b) < 1 else "22371a" if max(a, b) > 3 and (x + z) % 3 == 0 else None
def magma(v, y, L, H):
    # a rocha preta rachada: por dentro ainda é lava
    for x0, passo in ((2, (0, 0, 1, 2, 2, 1, 0, 0)), (8, (0, 0, 1, 2, 2, 1, 0, 0))):
        x = x0 + passo[(y + 3 * int(v // L)) % 8]
        if v % L == x and y > (1 if x0 == 2 else 4): return "ffd84a" if y % 7 == 3 else "ff8a1e" if y % 7 in (2, 4) else "d8380e"
def magma_topo(x, z, L): return "ffd84a" if abs(x - z) < 1 and 3 < x < L - 4 else "d8380e" if abs(x - z) < 1 or x + z == L - 1 else None
def teia(v, y, L, H):
    # escamas de couro; de cada quina desce uma pata negra dobrada, com a garra na ponta, e entre elas brilha o veneno
    x = v % L; m = min(x, L - 1 - x)
    if (m, y) in ((0, 3), (0, 4), (1, 2), (2, 2), (3, 3), (3, 4), (3, 5), (2, 6), (2, 7), (0, 9), (0, 10), (1, 8), (2, 8), (3, 9), (3, 10), (3, 11)): return "1a1920"
    if (m, y) in ((2, 8), (2, 12), (1, 3)): return "3b3944"
    if x in (L // 2 - 1, L // 2) and y in (6, 7): return "e0ff8a" if (x == L // 2 - 1) == (y == 6) else "8fdc3c"
    if (m, y) in ((L // 2 - 1, 5), (L // 2 - 1, 8), (L // 2 - 2, 6), (L // 2 - 2, 7)): return "4c8c2a"
    if (x + 2 * (y // 2 % 2)) % 4 == 0 and y % 2: return "2c5c38"
def teia_topo(x, z, L):
    d = int(max(abs(x - (L - 1) / 2), abs(z - (L - 1) / 2)))
    return "8fdc3c" if d < 1 else "4c8c2a" if d == 1 and abs(x - z) != 0 and x + z != L - 1 else "1a1920" if d > 1 and (x == z or x + z == L - 1) else None
def vela(v, y, L, H):          # em cada lado, a vela dele aberta em leque, laranja entre as nervuras escuras; embaixo, a barriga rosa
    x = v % L; m = min(x, L - 1 - x); ponta = (3, 1, 2, 0)[m]
    if y == H - 4: return "8a1136"
    if y > H - 4: return "f3a9bc" if (v * 3 + y * 5) % 7 == 0 else "e07f9b"
    if y < ponta: return None
    if m == 1: return "7d0f30"
    return "c81c4e" if y == ponta else "d2464e" if y < ponta + 3 else "f0805c" if y < H - 5 or m == 3 else "f7a578"
def vela_topo(x, z, L): d = int(max(abs(x - (L - 1) / 2), abs(z - (L - 1) / 2))); return "7d0f30" if x in (3, 4) and d < 3 else "f0805c" if x in (2, 5) and d < 3 else None
def couro(v, y, L, H):          # embrulhado em asas de couro: os dedos da asa descem em diagonal e a pele acaba em bicos
    d = (v + y // 3) % 10; bico = H - 4 + (0, 1, 2, 1, 0)[v % 5]
    if y == bico: return "2b1416"
    return None if y > bico else "a8646a" if d == 0 else "3a1c1f" if d == 1 else None
def couro_topo(x, z, L): d = max(abs(x - (L - 1) / 2), abs(z - (L - 1) / 2)); return "1c0e0f" if d < 1 else "a8646a" if x == z or x + z == L - 1 else None
def mola(v, y, L, H):          # enrolado de cima a baixo por uma mola preta, com um fio de luz azul por cima dela
    f = (y + v * 5 / (4 * L)) % 5
    if f < 1.6: return "17131c"
    if f >= 4.2 and v % 7 == 3: return "3fb0ff"
def mola_topo(x, z, L):
    a, b = x - (L - 1) / 2, z - (L - 1) / 2; d = max(abs(a), abs(b)); return "3fb0ff" if d < 1 else "17131c" if 2 < d < 3 and not (a > 2 and b > 0) else None
#       largura, altura, casca clara/média/escura/borda, desenho dos lados, desenho do topo
OVOS = dict(
    megaloraptor=(8, 11, "4b9a37 3c862d 2e7022 1c4a16", listras("35ff35", "b4ffa0"), topo_de("35ff35", "b4ffa0")),
    ultravenator=(10, 14, "c92f2c b22323 981a1b 5a0f11", listras("ffb41e", "ffee8a"), topo_de("ffb41e", "ffee8a")),
    boongalong=(8, 11, "ee3164 d22356 a01640 5c0a26", vela, vela_topo),
    ice_lurker=(12, 16, "9fe4ea 7ed0da 5fb8c6 3c8a9c", geada, geada_topo),
    grim_lurker=(12, 16, "4f8a5a 3a6e47 295234 13301c", teia, teia_topo),
    jumpy_lurker=(9, 12, "8a4fa0 6c3a7d 4c2659 28122f", mola, mola_topo),
    flighter=(10, 14, "7a464b 64383c 4b282b 241113", couro, couro_topo),
    fire_lurker=(12, 16, "4a3a38 382a29 291d1d 160e0e", magma, magma_topo),
    sauronyx=(14, 19, "638050 4a603c 39492f 212c20", espinhos("a8fc3c", "88f216", "68de08", "5cb80e", "76da10", "66ba0e", "2a3726", "7f9c60"), espinhos_topo("a8fc3c", "88f216", "68de08", "76da10", "2a3726")),
    rusted=(14, 19, "835b4a 66463a 52372e 33231d", espinhos("ffab14", "fc7f0c", "fa5a04", "e2430c", "fd6313", "e54e0a", "3f2b25", "a57059"), espinhos_topo("ffab14", "fc7f0c", "fa5a04", "fd6313", "3f2b25")),
    arkarnis=(11, 15, "2c2b3a 21202c 181720 0b0a10", ossos, ossos_topo),
    arvoris=(8, 10, "5a7a3a 3e6629 2a4520 16260f", folhagem, folhagem_topo),
    giga_lurker=(16, 22, "35684a 27553a 1c422c 0f281a", faixas, faixas_topo))
# por onde a casca racha: primeiro um risco num canto, depois a volta toda
def rachado(fase, v, y, L, H):
    if not fase: return False
    onda = (0, 1, 2, 1, 0, 0, 1, 2, 3, 2, 1, 1)[int(v) % 12]; alto = round(H * .28)
    if fase == 1: return v < L * 1.25 and y == alto + onda or v == round(L * .6) and y < alto + onda
    return y == alto + onda or (v % L == round(L * .6) and y < alto + onda) or (v % L == round(L * .3) + (y % 4 > 1) and alto + onda < y < alto + H * .4)
def pinta(nome, fase):
    L, H, casca, lado, topo = OVOS[nome]; claro, medio, escuro, borda = map(c, casca.split()); im = Image.new("RGBA", (64, 64)); luz = {}
    def poe(x, y, cor): im.putpixel((x, y), cor + (255,))
    for face in range(4):
        for x in range(L):
            for y in range(H):
                v = face * L + x; t = y / (H - 1); base = mistura(claro, medio, min(1, t * 2.2)) if t < .45 else mistura(medio, escuro, (t - .45) / .55)
                d = lado(v, y, L, H); cor = c(d) if d else base
                if d and t > .6: cor = mistura(cor, borda, (t - .6) * .5)
                if x in (0, L - 1): cor = mistura(cor, borda, .3)          # as quinas, arredondadas na luz
                if y == H - 1: cor = mistura(cor, borda, .55)
                if y == 0 and not d: cor = mistura(cor, (255, 255, 255), .16)
                if rachado(fase, v, y, L, H): cor = mistura(borda, (0, 0, 0), .65)
                elif rachado(fase, v, y - 1, L, H): cor = mistura(cor, (255, 255, 255), .22)
                poe(face % 2 * 16 + x, face // 2 * 32 + y, cor)
    for x in range(L):
        for z in range(L):
            d = topo(x, z, L); q = max(abs(x - (L - 1) / 2), abs(z - (L - 1) / 2)) / (L / 2); cor = c(d) if d else mistura(mistura(claro, (255, 255, 255), .14), medio, q ** 2)
            if x in (0, L - 1) and z in (0, L - 1): cor = mistura(cor, borda, .35)
            if fase and (abs(x - round(L * .6)) < 1 and z > L * (.55 if fase == 1 else .2) or fase == 2 and z == round(L * .4) + (x % 3 == 1) and x < L * .7): cor = mistura(borda, (0, 0, 0), .65)
            poe(32 + x, z, cor); poe(32 + x, 32 + z, mistura(escuro, borda, .5))
    im.save(os.path.join(AQUI, "block", nome + "_egg" + (f"_{fase}" if fase else "") + ".png"))
def modelo(nome):
    L, H = OVOS[nome][:2]; a, b = 8 - L / 2, 8 + L / 2; uv = lambda x, y, l, h: [x / 4, y / 4, (x + l) / 4, (y + h) / 4]; escala = round(min(.95, 15 / (H * .866 + L * .707)), 3)          # cabe no quadradinho do inventário
    json.dump({"parent": "minecraft:block/block", "textures": {"particle": "#egg", "egg": f"ucdm:block/{nome}_egg"},
               "elements": [{"from": [a, 0, a], "to": [b, H, b], "faces": {
                   "north": {"uv": uv(0, 0, L, H), "texture": "#egg"}, "east": {"uv": uv(16, 0, L, H), "texture": "#egg"}, "south": {"uv": uv(0, 32, L, H), "texture": "#egg"}, "west": {"uv": uv(16, 32, L, H), "texture": "#egg"},
                   "up": {"uv": uv(32, 0, L, L), "texture": "#egg"}, "down": {"uv": uv(32, 32, L, L), "texture": "#egg", "cullface": "down"}}}],
               "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, round((8 - H / 2) * escala * .866, 2), 0], "scale": [escala] * 3}}}, open(os.path.join(MODELOS, nome + "_egg.json"), "w"), indent=2)
    for f in (1, 2): json.dump({"parent": f"ucdm:block/{nome}_egg", "textures": {"egg": f"ucdm:block/{nome}_egg_{f}"}}, open(os.path.join(MODELOS, f"{nome}_egg_{f}.json"), "w"), indent=2)
if __name__ == "__main__":
    os.makedirs(os.path.join(AQUI, "block"), exist_ok=True)
    for n in OVOS: modelo(n); [pinta(n, f) for f in range(3)]
    print(len(OVOS), "ovos")
