"""O que afunda no chão ou fica solto dele em cada animação, e se as pontas dão algum salto entre dois quadros: python confere.py"""
import sys
import numpy as np
from animacoes import NOMES, SOMADAS, Bicho
from folha import posar
from modelo import Modelo
Q = np.array([(x, y, z) for x in (-1, 1) for y in (-1, 1) for z in (-1, 1)], float)
if __name__ == "__main__":
    m = Modelo(); b = Bicho(m)
    for a, (f, dur, modo) in b.LISTA.items():
        if sys.argv[1:] and a not in sys.argv[1:]: continue
        lim = {}; antes = None; salto = (0, ""); solto = (0, "")
        for t in np.arange(0, dur + 1e-6, .025):
            y = {}; p = b.mostra(a, t)
            for c in posar(m, p): k = c["osso"]; y[k] = min(y.get(k, 9e9), (c["c"] + (Q * c["tam"] / 2) @ c["M"].T)[:, 1].min())
            for k, v in y.items(): lo, hi = lim.get(k, ((9e9, 0), 0)); lim[k] = (min(lo, (round(float(v), 2), round(float(t), 2))), max(hi, v))
            for l, (q, w, _) in p.alvo.items() if a not in SOMADAS and a not in ("swim", "fall", "sweep_e", "sweep_d") else (): d = p.mundo(NOMES[l[0]][2] + l[1:])[1] - q * (1 if l.endswith("d") else -1, 1, 1); solto = max(solto, (round(float(np.linalg.norm(d)), 1), l, round(float(t), 2)))
            R = {o: p.mundo(o)[0] for o in m.PIVO}
            if antes:
                for o in R: g = np.degrees(np.arccos(np.clip((np.trace(antes[o].T @ R[o]) - 1) / 2, -1, 1))); salto = max(salto, (round(float(g)), o, round(float(t), 2)))
            antes = R
        print(f"  {a:12}", "afunda:", {k: v[0] for k, v in lim.items() if v[0][0] < -.35}, "maior giro em 1/40 s:", salto, "pé longe do alvo:", solto)
