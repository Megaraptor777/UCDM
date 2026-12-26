"""Onde passam, em blocos (de lado, altura, à frente), a boca e as juntas do pescoço numa animação: python mede.py <animação> [filhote]"""
import sys
import numpy as np
from animacoes import Bicho
from modelo import Modelo
if __name__ == "__main__":
    m = Modelo(*sys.argv[2:3]); b = Bicho(m); e = m.escala; foc = next(c["c"] for c in m.cubos if c["nome"] == "focinho"); f = lambda v: " ".join(f"{x * k * e:6.1f}" for x, k in zip(v, (1, 1, -1)))
    if sys.argv[1] == "alcance": ps = [(k / 10 - 1, p) for k, p in enumerate(b.alcance())]
    else: ps = [(t, b.mostra(sys.argv[1], t)) for t in np.arange(0, b.LISTA[sys.argv[1]][1] + 1e-6, .05)]
    for t, p in ps:
        R, V = p.mundo("cabeca"); baixo = min(p.baixo(o) for o in ("cabeca", "queixo", "pescoco4", "pescoco3")); print(f"{t:5.2f}  boca {f(V + R @ (foc - m.PIVO['cabeca']))} | cabeca {f(V)} | p4 {f(p.mundo('pescoco4')[1])} | p3 {f(p.mundo('pescoco3')[1])} | p2 {f(p.mundo('pescoco2')[1])} | mais baixo {baixo * e:5.2f} cauda {p.baixo('cauda5') * e:5.2f}")
