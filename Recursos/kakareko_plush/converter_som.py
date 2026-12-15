"""Turns the squeak the author sent (squeaky-dog-toy_original.mp3) into the plush's sound: mono Ogg Vorbis (Minecraft
only positions mono sounds), silence trimmed from both ends, a 5 ms fade at each end so it never clicks.
Rode com:  python Recursos/kakareko_plush/converter_som.py"""
import os
import numpy as np, soundfile as sf
HERE = os.path.dirname(os.path.abspath(__file__))
data, rate = sf.read(os.path.join(HERE, "squeaky-dog-toy_original.mp3"))
mono = data.mean(axis=1) if data.ndim > 1 else data
loud = np.nonzero(np.abs(mono) > 0.01)[0]
mono = mono[max(0, loud[0] - int(0.005 * rate)): loud[-1] + int(0.03 * rate)]
fade = int(0.005 * rate)
mono[:fade] *= np.linspace(0, 1, fade); mono[-fade:] *= np.linspace(1, 0, fade)
sf.write(os.path.join(HERE, "kakareko_plush_squeak.ogg"), mono.astype(np.float32), rate, format="OGG", subtype="VORBIS")
print(len(mono) / rate, "s")
