"""Folhas de conferência. python folha.py ref <saida.png>  |  modelo <saida.png> guinada:altura ...  |  <animação> <saida.png> t0 t1 n guinada:altura ..."""
import os, sys
import numpy as np
from PIL import Image
import pintura
from modelo import AQUI, Modelo, rot
FACES = pintura.FACES
def luz(n): return (1 + n[1]) * .25 + .5 - .15 * n[0] ** 2 + .05 * n[2] ** 2
def desenha(T, cs, g, e, L, A, esc, alvo, fundo=(206, 210, 214)):
    """Vista paralela; guinada 0 = de frente, positiva mostra o lado direito dele, 180 = de trás."""
    g, e = np.radians([-g, e]); fr = np.array([np.sin(g) * np.cos(e), -np.sin(e), np.cos(g) * np.cos(e)]); di = np.cross(fr, [0, 1, 0]); di /= np.linalg.norm(di); ci = np.cross(di, fr); prof = np.full((A, L), 1e9); img = np.zeros((A, L, 3)); img[:] = fundo; Y, X = np.mgrid[0:A, 0:L]; a = (X + .5 - L / 2) / esc; b = -(Y + .5 - A / 2) / esc; base = np.asarray(alvo, float)
    for i, c in enumerate(cs):
        for f in FACES:
            o, u, v, n = pintura.face(c, f)
            if n @ fr >= -1e-6: continue
            q = np.array([((p - base) @ di, (p - base) @ ci) for p in (o, o + u, o + v, o + u + v)]); x0, x1 = np.clip((int((q[:, 0].min()) * esc + L / 2) - 1, int(q[:, 0].max() * esc + L / 2) + 2), 0, L); y0, y1 = np.clip((int(A / 2 - q[:, 1].max() * esc) - 1, int(A / 2 - q[:, 1].min() * esc) + 2), 0, A)
            if x1 <= x0 or y1 <= y0: continue
            P0 = base + a[y0:y1, x0:x1, None] * di + b[y0:y1, x0:x1, None] * ci; t = ((o - P0) @ n) / (fr @ n); P = P0 + t[..., None] * fr - o; s, r = P @ u / (u @ u), P @ v / (v @ v); ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1) & (t < prof[y0:y1, x0:x1])
            if not ok.any(): continue
            K = T[i][f]; h, w = K.shape[:2]; cor = K[np.clip((r[ok] * h).astype(int), 0, h - 1), np.clip((s[ok] * w).astype(int), 0, w - 1), :3].astype(float) * luz(n); prof[y0:y1, x0:x1][ok] = t[ok]; img[y0:y1, x0:x1][ok] = cor
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8))
def quadro(T, cs, g, e, L, A, esc, alvo, k=2): return desenha(T, cs, g, e, L * k, A * k, esc * k, alvo).resize((L, A), Image.BOX)
def posar(m, p):
    mundo = {o: p.mundo(o) for o in m.PIVO}; return [dict(c, c=V + R @ (c["c"] - m.PIVO[c["osso"]]), M=R @ rot(*c["rot"])) for c in m.cubos for R, V in (mundo[c["osso"]],)]
def junta(qs, col, saida):
    L, A = qs[0].size; o = Image.new("RGB", (L * col, A * -(-len(qs) // col))); [o.paste(q, (i % col * L, i // col * A)) for i, q in enumerate(qs)]; o.save(saida)
if __name__ == "__main__":
    import pickle, tempfile
    m = Modelo(); guarda = os.path.join(tempfile.gettempdir(), "ucdm_mogger.pkl")
    if os.path.exists(guarda) and all(os.path.getmtime(guarda) > os.path.getmtime(os.path.join(AQUI, a)) for a in ("modelo.py", "pintura.py")): T = pickle.load(open(guarda, "rb"))
    else: T = pintura.pintar(m); pickle.dump(T, open(guarda, "wb"))
    o, saida = sys.argv[1:3]; z = float(os.environ.get("ZOOM", 1)); alvo = tuple(map(float, os.environ.get("ALVO", "0,18.5,1").split(",")))
    if o == "ref":
        ref = Image.open(os.path.join(AQUI, "referencia.jpg")).convert("RGB"); qs = []
        for x0, x1, g, cx in ((10, 410, 0, 210), (430, 600, -90, 495.5), (602, 1002, 180, 802)):
            q = ref.crop((x0, 195, x1, 570)); L = x1 - x0; e = 38.7 / 4; al = (0, (566 - 382.5) / e, 0); d = (x0 + x1) / 2 - cx; al = (-d / e if g == 0 else d / e if g == 180 else 0, al[1], d / e if g == -90 else 0); qs.append((q, desenha(T, m.cubos, g, 0, L * 2, 750, e * 2, al, (255, 255, 255)).resize((L, 375), Image.BOX)))
        s = Image.new("RGB", (970, 750), "white"); x = 0
        for a, b in qs: s.paste(a, (x, 0)); s.paste(b, (x, 375)); x += a.width
        s.resize((1940, 1500), 0).save(saida)
    elif o == "modelo": junta([quadro(T, m.cubos, *map(float, a.split(":")), 560, 560, 12.5 * z, alvo) for a in sys.argv[3:]], min(3, len(sys.argv[3:])), saida)
    else:
        from animacoes import Bicho
        b = Bicho(m); t0, t1, n = float(sys.argv[3]), float(sys.argv[4]), int(sys.argv[5]); vs = [tuple(map(float, a.split(":"))) for a in sys.argv[6:]]; junta([quadro(T, posar(m, b.mostra(o, t)), g, e, int(270 * z), int(300 * z), 5.4 * z, (0, 19, 0), 1) for g, e in vs for t in np.linspace(t0, t1, n)], n, saida)
