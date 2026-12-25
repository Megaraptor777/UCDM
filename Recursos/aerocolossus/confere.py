"""Confere nas animações de chão o que afunda no chão, e nos golpes por onde passa cada ponta: python confere.py"""
import numpy as np
import animacoes as A
from modelo import cubos, rot
C = [(c["osso"], c["c"] - A.PIVO[c["osso"]], rot(*c["rot"]), c["tam"] / 2) for c in cubos]
Q = np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)], float)
def cantos(p, so=None):
    M = {}; out = {}
    for o, c, R, h in C:
        if so and o not in so: continue
        if o not in M: M[o] = p.mundo(o)
        A_, V = M[o]; out.setdefault(o, []).append(V + (c + Q * h @ R.T) @ A_.T)
    return {o: np.concatenate(v) for o, v in out.items()}
if __name__ == "__main__":
    for nome, (f, dur, modo) in A.LISTA.items():
        if nome.startswith(("fly", "glide", "fast", "steel", "drill", "snatch", "bite_kite")): continue
        pior = {}
        for i in range(13):
            t = dur * i / 12
            for o, v in cantos(f(t).resolve()).items():
                y = v[:, 1].min()
                if y < -1.2 and y < pior.get(o, (0,))[0]: pior[o] = (round(float(y), 1), round(t, 2))
        if pior: print(nome, dict(sorted(pior.items(), key=lambda k: k[1])[:6]))
