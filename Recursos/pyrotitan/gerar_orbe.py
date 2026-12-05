"""Pyrotitan's Chaotic Orb: Minecraft's ender pearl (asset of Mojang) repainted in reds, from a white-hot glint to a
deep crimson rim, by the light of each pixel of the original. Always the same result, no noise.

Usage: python Recursos/pyrotitan/gerar_orbe.py <minecraft resources jar>   (writes itens/chaotic_orb.png)
"""
import io, os, sys, zipfile
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
jar = zipfile.ZipFile(sys.argv[1])
pearl = Image.open(io.BytesIO(jar.read("assets/minecraft/textures/item/ender_pearl.png"))).convert("RGBA")
RAMP = [(0.0, (46, 4, 8)), (0.35, (130, 14, 18)), (0.6, (214, 40, 30)), (0.82, (255, 120, 70)), (1.0, (255, 236, 210))]
def ramp(t):
    for (a, ca), (b, cb) in zip(RAMP, RAMP[1:]):
        if t <= b:
            k = (t - a) / (b - a) if b > a else 0
            return tuple(int(ca[i] + (cb[i] - ca[i]) * k) for i in range(3))
    return RAMP[-1][1]
p = pearl.load()
values = [max(p[x, y][:3]) / 255 for x in range(16) for y in range(16) if p[x, y][3] > 0]
lo, hi = min(values), max(values)
for x in range(16):
    for y in range(16):
        r, g, b, a = p[x, y]
        if a == 0: continue
        p[x, y] = ramp((max(r, g, b) / 255 - lo) / max(1e-6, hi - lo)) + (a,)
os.makedirs(os.path.join(HERE, "itens"), exist_ok=True)
pearl.save(os.path.join(HERE, "itens", "chaotic_orb.png"))
print("ok")
