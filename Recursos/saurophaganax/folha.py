"""Folha de quadros das animações, para conferir sem abrir nada, e o ponto mais baixo de cada uma:  python folha.py <pasta> [animação ...]"""
import hashlib, itertools, os, pickle, sys, tempfile
import numpy as np
from PIL import Image, ImageDraw
import camera
from modelo import cubos
from animacoes import LISTA, pose
from construir_modelo import texturas_prontas

SAI = sys.argv[1]
def guardadas():
    """As texturas já pintadas, enquanto o modelo e a pintura não mudam."""
    h = hashlib.sha1(b"".join(open(f, "rb").read() for f in ("modelo.py", "pintura.py"))).hexdigest()[:16]; arq = os.path.join(tempfile.gettempdir(), f"ucdm_saurophaganax_tex_{h}.pkl")
    if not os.path.exists(arq): d = texturas_prontas(); pickle.dump(d, open(arq, "wb"))
    return pickle.load(open(arq, "rb"))
T = guardadas(); CANTOS = np.array(list(itertools.product((-1, 1), repeat=3)))
def luz(cs):
    def f(i, k): n = camera.face_mundo(cs[i], k)[3]; return .55 + .28 * max(0, n[1]) + .17 * abs(n[2]) + .1 * abs(n[0])
    return f
def confere(nome, dur):
    pior = {}
    for t in np.arange(0, dur + .01, .05):
        for c in camera.posar(pose(nome, t)):
            y = float((c["c"][1] + (CANTOS * c["tam"] / 2) @ c["M"][1]).min())
            if y < pior.get(c["nome"], (9, 0))[0]: pior[c["nome"]] = (round(y, 1), round(float(t), 2))
    print(f"{nome:18}", {k: v for k, v in sorted(pior.items(), key=lambda x: x[1])[:4] if v[0] < -.4} or "chão livre", flush=True)
if __name__ == "__main__":
    W, H = 380, 270
    for nome, dur, modo, _ in LISTA:
        if len(sys.argv) > 2 and nome not in sys.argv[2:]: continue
        confere(nome, dur); n = 8; f = Image.new("RGB", (W * 4, H * 4), (150, 170, 190))
        for v, g in enumerate((90, 35)):
            for k in range(n):
                t = dur * k / (n if modo == "loop" else n - 1); cs = camera.posar(pose(nome, t)); cam = camera.olhando(g, 8, 300, 760, (0, 24, 2), W, H)
                im = Image.fromarray(camera.desenha(cam, T, camera.tracar(cam, cs), luz(cs))); x, y = W * (k % 4), H * (k // 4 + 2 * v); f.paste(im, (x, y), im)
                d = ImageDraw.Draw(f); d.text((x + 6, y + 4), f"{nome} {t:.2f}", fill=(0, 0, 0)); q = cam.projeta(np.array([[0, 0, -60], [0, 0, 60]])); d.line([tuple(q[0]), tuple(q[1])], fill=(90, 110, 90))
        f.save(os.path.join(SAI, f"an_{nome}.png"))
