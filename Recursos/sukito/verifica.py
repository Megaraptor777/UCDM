"""Chão e encaixes em todas as animações: o ponto mais baixo do corpo e da tampa (o chão é y = 0) e o cubo de gelo contra a parede do copo."""
import numpy as np
from animacoes import Bicho
from modelo import Modelo
m = Modelo(); b = Bicho(m); tudo = [o["nome"] for o in m.ossos]; TAMPA = ("tampa", "canudo", "canudo2")
for n, (_, dur, _) in b.LISTA.items():
    ts = np.linspace(0, dur, 27); corpo = [b.chao(b.mostra(n, t), *[o for o in tudo if o not in TAMPA and o not in ("gelo", "palpebra_e", "palpebra_d")]) for t in ts]; tampa = [b.chao(b.mostra(n, t), *TAMPA) for t in ts]
    print(n, "corpo", round(min(corpo), 2), "em", round(ts[int(np.argmin(corpo))], 2), "fim", round(corpo[-1], 2), "| tampa", round(min(tampa), 2), "fim", round(tampa[-1], 2))
for t in np.arange(.15, .56, .05):
    p = b.mostra("throw", t); A, W = p.mundo("copo"); q = A.T @ (p.mundo("gelo")[1] - W) + m.PIVO["copo"]; print("gelo", round(t, 2), q.round(1), "dentro" if abs(q[0]) + 4.5 < 11 else "passando" if q[1] - 4.5 > 51 else "FORA" if q[0] + 4.5 < -11 else "CRUZA")
