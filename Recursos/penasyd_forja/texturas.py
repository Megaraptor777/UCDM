"""Ouro Derretido (0.34.0): the animated textures of the molten gold pool, Minecraft's lava (a Mojang asset, read
from the resources jar the NeoForge build downloads) repainted along a gold ramp by brightness, so the animation and
its .mcmeta stay the lava's. Writes molten_gold_still.png and molten_gold_flow.png (+ .mcmeta) next to this script.
Rode com:  python Recursos/penasyd_forja/texturas.py"""
import glob, io, os, zipfile
from PIL import Image
HERE = os.path.dirname(os.path.abspath(__file__))
jar = sorted(glob.glob(os.path.join(HERE, "..", "..", "build", "moddev", "artifacts", "*client-extra-aka-minecraft-resources.jar")))[-1]
z = zipfile.ZipFile(jar)
# dark amber -> gold -> pale shine, by the lava pixel's brightness
RAMP = [(0, (170, 112, 18)), (0.3, (226, 168, 30)), (0.55, (250, 206, 56)), (0.8, (255, 236, 120)), (1, (255, 252, 214))]
def ramp(t):
    for (a, ca), (b, cb) in zip(RAMP, RAMP[1:]):
        if t <= b:
            k = (t - a) / (b - a) if b > a else 0
            return tuple(int(round(ca[i] + (cb[i] - ca[i]) * k)) for i in range(3))
    return RAMP[-1][1]
for name in ("still", "flow"):
    src = Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/block/lava_{name}.png"))).convert("RGB")
    lum = [0.3 * r + 0.59 * g + 0.11 * b for r, g, b in src.getdata()]
    lo, hi = min(lum), max(lum)
    out = Image.new("RGB", src.size); out.putdata([ramp((l - lo) / (hi - lo)) for l in lum])
    out.save(os.path.join(HERE, f"molten_gold_{name}.png"))
    open(os.path.join(HERE, f"molten_gold_{name}.png.mcmeta"), "wb").write(z.read(f"assets/minecraft/textures/block/lava_{name}.png.mcmeta"))
    print(name, src.size)
