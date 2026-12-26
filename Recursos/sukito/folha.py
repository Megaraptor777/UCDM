"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, CANTOS, FACES, Modelo, euler, normal, quina, rot


def luz(n): return min(1.0, (1 + n[1]) * .2 + .6 - .12 * n[0] ** 2 + .05 * n[2] ** 2)
def desenha(T, cs, g, e, L, A, esc, alvo, fundo=(206, 210, 214)):
    """Vista paralela; guinada 0 = de frente, positiva mostra o lado direito dele, 180 = de trás. O vidro entra por último, do mais longe ao mais perto."""
    g, e = np.radians([-g, e]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); di /= np.linalg.norm(di); ci = np.cross(di, fr); prof = np.full((A, L), 1e9); img = np.zeros((A, L, 3)); img[:] = fundo; alvo = np.asarray(alvo, float); fila = []
    for i, c in enumerate(cs):
        if c.get("some"): continue
        vid = c["nome"].startswith("vidro")
        for f in FACES:
            Q = quina(c, f); n = normal(Q)
            if n @ fr >= -1e-6 and not vid: continue
            fila.append((vid, -(Q.mean(0) @ fr) if vid else 0, i, f, Q, n))
    for vid, _, i, f, Q, n in sorted(fila, key=lambda k: k[:2]):
        S = np.stack([(Q - alvo) @ di * esc + L / 2, A / 2 - (Q - alvo) @ ci * esc, Q @ fr], 1); K = T[i][f].astype(float); h, w = K.shape[:2]; UV = np.array([(0, 0), (w, 0), (w, h), (0, h)], float)
        for a, b, c in ((0, 1, 2), (0, 2, 3)):
            p, q, r = S[a], S[b], S[c]; D = (q[0] - p[0]) * (r[1] - p[1]) - (r[0] - p[0]) * (q[1] - p[1])
            if abs(D) < 1e-6: continue
            x0, x1 = np.clip((int(min(p[0], q[0], r[0])), int(max(p[0], q[0], r[0])) + 2), 0, L); y0, y1 = np.clip((int(min(p[1], q[1], r[1])), int(max(p[1], q[1], r[1])) + 2), 0, A)
            if x1 <= x0 or y1 <= y0: continue
            Y, X = np.mgrid[y0:y1, x0:x1] + .5; s = ((X - p[0]) * (r[1] - p[1]) - (r[0] - p[0]) * (Y - p[1])) / D; t = ((q[0] - p[0]) * (Y - p[1]) - (X - p[0]) * (q[1] - p[1])) / D; z = p[2] + s * (q[2] - p[2]) + t * (r[2] - p[2]); ok = (s >= 0) & (t >= 0) & (s + t <= 1) & (z < prof[y0:y1, x0:x1] + 1e-6)
            if not ok.any(): continue
            uv = UV[a] + s[ok][:, None] * (UV[b] - UV[a]) + t[ok][:, None] * (UV[c] - UV[a]); k = K[np.clip(uv[:, 1].astype(int), 0, h - 1), np.clip(uv[:, 0].astype(int), 0, w - 1)]; al = k[:, 3:] / 255; V = img[y0:y1, x0:x1]; V[ok] = V[ok] * (1 - al) + k[:, :3] * luz(n) * al; Z = prof[y0:y1, x0:x1]; m = Z[ok]; m[k[:, 3] > 25] = z[ok][k[:, 3] > 25]; Z[ok] = m
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))
def quadro(T, cs, g, e, L, A, esc, alvo, k=2): return desenha(T, cs, g, e, L * k, A * k, esc * k, alvo).resize((L, A), Image.BOX)
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; out = []
    for c in m.pecas:
        R, V = mundo[c["osso"]]; n = dict(c, V={k: V + R @ (v - m.PIVO[c["osso"]]) for k, v in c["V"].items()}); n["some"] = c["nome"].startswith("palpebra") and p.fecha < .1
        out.append(n)
    if "gelo" in p:          # o cubo que o jogo desenha
        R, V = mundo["gelo"]; out.append(dict(nome="gelo", V={k: V + R @ (np.array(k) * 4.5) for f in ("north", "south") for k in CANTOS[f]}))
    return out
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col))); [o.paste(q, (i % col * L, i // col * A)) for i, q in enumerate(qs)]; o.save(saida)
if __name__ == "__main__":
    import pickle, tempfile
    m = Modelo(); guarda = os.path.join(tempfile.gettempdir(), "ucdm_sukito.pkl")
    if os.path.exists(guarda) and all(os.path.getmtime(guarda) > os.path.getmtime(os.path.join(AQUI, a)) for a in ("modelo.py", "pintura.py")): T = pickle.load(open(guarda, "rb"))
    else: T = pintura.pintar(m); pickle.dump(T, open(guarda, "wb"))
    T = T + [{f: np.full((2, 2, 4), (150, 190, 246, 255), np.uint8) for f in FACES}]; o, saida = sys.argv[1:3]; z = float(os.environ.get("ZOOM", 1)); alvo = tuple(map(float, os.environ.get("ALVO", "0,38,0").split(",")))
    if o == "ref":
        ref = Image.open(os.path.join(AQUI, "referencia.png")).convert("RGB"); s = Image.new("RGB", (2010, 1140), "white"); x = 0; e = 7.15
        for x0, x1, g, cx in ((0, 345, 0, 179.5), (335, 512, 90, 424), (495, 850, 180, 671), (832, 1010, -90, 920.5)):
            q = ref.crop((x0, 95, x1, 665)); L = x1 - x0; d = ((x0 + x1) / 2 - cx) / e; al = {0: (-d, 0, 0), 180: (d, 0, 0), 90: (0, 0, -d), -90: (0, 0, d)}[g]; s.paste(q, (x, 0)); s.paste(desenha(T, m.pecas, g, 0, L * 2, 1140, e * 2, (al[0], (650 - 380) / e, al[2]), (255, 255, 255)).resize((L, 570), Image.BOX), (x, 570)); x += L
        s.crop((0, 0, x, 1140)).resize((int(x * 1.7), int(1140 * 1.7)), 0).save(saida)
    elif o == "modelo": junta([quadro(T, m.pecas, *map(float, a.split(":")), 560, 640, 7.6 * z, alvo) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]; junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(250 * z), int(300 * z), float(os.environ.get("ESC", 3.0)) * z, alvo, 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
