"""O que afunda no chão ou fica solto dele em cada animação, e se as pontas dão algum salto entre dois quadros: python confere.py [animação...]"""
import sys
from concurrent.futures import ProcessPoolExecutor
import numpy as np
from animacoes import Bicho
from modelo import Modelo, rot
def confere(a):
    m = Modelo(); b = Bicho(m); dur = b.LISTA[a][1]; lim = {}; antes = None; salto = (0, "")
    for t in np.arange(0, dur + 1e-6, .025 if dur < 3 else .05):
        p = b.mostra(a, t); R, V = {}, {}
        for o in m.ossos:          # os pais vêm antes
            n, pai, v = o["nome"], o["pai"], p.get(o["nome"], [0.0] * 6); A, q = (R[pai], V[pai]) if pai else (np.eye(3), np.zeros(3)); V[n] = q + A @ (m.PIVO[n] - (m.PIVO[pai] if pai else 0) + v[3:]); R[n] = A @ rot(*v[:3])
            if n in b.CANTOS: y = V[n][1] + (b.CANTOS[n] @ R[n][1]).min(); lim[n] = min(lim.get(n, (9e9, 0)), (round(float(y), 2), round(float(t), 2)))
        if antes:
            for o in R: g = np.degrees(np.arccos(np.clip((np.trace(antes[o].T @ R[o]) - 1) / 2, -1, 1))); salto = max(salto, (round(float(g)), o, round(float(t), 2)))
        antes = R
    return f"  {a:12} afunda: { {k: v for k, v in lim.items() if v[0] < -.35} } maior giro entre quadros: {salto}"
if __name__ == "__main__":
    with ProcessPoolExecutor(4) as e: [print(x) for x in e.map(confere, sys.argv[1:] or [*Bicho(Modelo()).LISTA])]
