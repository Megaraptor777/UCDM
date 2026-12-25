"""O que afunda no chão ou fica solto dele em cada animação, e se as pontas dão algum salto entre dois quadros: python confere.py"""
import numpy as np
from animacoes import Bicho
from folha import posar
from modelo import Modelo, NOMES
Q = np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)], float)
for nome in NOMES:
    m = Modelo(nome); b = Bicho(m); print("==", nome)
    for a, (f, dur, modo) in b.LISTA.items():
        lim = {}; antes = None; salto = (0, "")
        for t in np.arange(0, dur + 1e-6, .025):
            y = {}; p = b.pose(a, t)
            for c in posar(m, p): k = c["osso"].split("_")[0]; y[k] = min(y.get(k, 9e9), (c["c"] + (Q * c["tam"] / 2) @ c["M"].T)[:, 1].min())
            for k, v in y.items(): lo, hi = lim.get(k, ((9e9, 0), 0)); lim[k] = (min(lo, (round(float(v), 2), round(float(t), 2))), max(hi, v))
            R = {o: p.mundo(o)[0] for o in m.PIVO}
            if antes:
                for o in R: g = np.degrees(np.arccos(np.clip((np.trace(antes[o].T @ R[o]) - 1) / 2, -1, 1))); salto = max(salto, (round(float(g)), o, round(float(t), 2)))
            antes = R
        print(f"  {a:12}", "afunda:", {k: v[0] for k, v in lim.items() if v[0][0] < -.35}, "maior giro em 1/40 s:", salto)
