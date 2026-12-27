"""
Faces de cubos diferentes no mesmo plano, viradas para o mesmo lado e uma sobre a outra: no jogo elas piscam. Vale para qualquer .bbmodel parado:
python Recursos/megaloraptor/conflitos.py <arquivo.bbmodel> ...
"""
import json, sys
import numpy as np
from modelo import rot
PERTO = .055          # unidades do modelo


def cubos(arquivo):
    d = json.load(open(arquivo, encoding="utf-8")); el = {e["uuid"]: e for e in d["elements"]}; gr = {g["uuid"]: g for g in d.get("groups", [])}; out = []
    def anda(no, R, t, osso):
        if isinstance(no, str):
            e = el.get(no)
            if e and e.get("type", "cube") == "cube" and e.get("visibility", True):
                a, b, o = (np.array(e[k], float) for k in ("from", "to", "origin")); i = float(e.get("inflate", 0) or 0); M = rot(*e.get("rotation", (0, 0, 0))); c = M @ ((a + b) / 2 - o) + o; vis = [bool(f.get("texture") is not None) for f in e["faces"].values()]
                out.append((osso, e["name"], R @ c + t, R @ M, np.abs(b - a) + 2 * i))
            return
        g = {**gr.get(no["uuid"], {}), **no}; o = np.array(g.get("origin", (0, 0, 0)), float); M = rot(*(g.get("rotation") or (0, 0, 0))); R2 = R @ M; t2 = t + R @ (o - M @ o)
        for f in no.get("children", []): anda(f, R2, t2, g.get("name", osso))
    for no in d["outliner"]: anda(no, np.eye(3), np.zeros(3), "")
    return out
def dentro(p, c, folga): return (np.abs((p - c[2]) @ c[3]) < c[4] / 2 - folga).all(-1)
def conflitos(cs):
    F = [(i, k, s, c[2] + s * c[3][:, k] * c[4][k] / 2, s * c[3][:, k]) for i, c in enumerate(cs) for k in range(3) for s in (-1, 1) if min(np.delete(c[4], k)) > .02]
    O, N = np.array([f[3] for f in F]), np.array([f[4] for f in F]); achados = []; u = (np.arange(9) + .5) / 9 - .5; G = np.array([(a, b) for a in u for b in u])
    for x in range(len(F)):
        i, k, s, o, n = F[x]; c = cs[i]
        for y in np.nonzero((N[x + 1:] @ n > .9995) & (np.abs((O[x + 1:] - o) @ n) < .4))[0] + x + 1:
            j = F[y][0]
            if j == i: continue
            q = np.zeros((81, 3)); q[:, [a for a in range(3) if a != k]] = G * np.delete(c[4], k); P = o + q @ c[3].T; d = (P - O[y]) @ N[y]; e = cs[j]; L = (P - e[2]) @ e[3]; m = np.arange(3) != F[y][1]; s_ = (np.abs(L[:, m]) < e[4][m] / 2 - .01).all(1) & (np.abs(d) < PERTO)
            if not s_.any(): continue
            V = P[s_] + n * .08; livre = np.ones(len(V), bool)
            for w, z in enumerate(cs): livre &= ~dentro(V, z, 0)          # o que outro cubo cobre não pisca
            area = livre.sum() / 81 * np.prod(np.delete(c[4], k))
            if area > .12: achados.append((round(float(area), 2), f"{c[0]}/{c[1]}", f"{e[0]}/{e[1]}", "xyz"[k], round(float(np.abs(d[s_]).max()), 3)))
    return sorted(achados, reverse=True)
if __name__ == "__main__":
    for a in sys.argv[1:]:
        r = conflitos(cubos(a)); print(a.replace("\\", "/").split("/")[-1], len(r)); [print("  ", *x) for x in r[:40]]
