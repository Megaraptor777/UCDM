"""Cuts the 15 Nexus portraits out of the sheet. The portraits touch at the antler tips, so each opaque pixel goes to the
portrait whose body (seeded in the lower middle of its 5 x 3 grid cell) is nearest when walking through opaque pixels
only; stray pieces (the '?', the 'zzz', sparkles) go to the cell holding them. Each portrait is then centred on a
transparent square and scaled to 128 px."""
import sys, numpy as np
from collections import deque
from PIL import Image
from scipy import ndimage
src, out = sys.argv[1], sys.argv[2]
a = np.array(Image.open(src).convert("RGBA")); H, W = a.shape[:2]
mask = a[:, :, 3] > 8
owner = np.full((H, W), -1, int); q = deque()
cw, ch = W / 5, H / 3
for i in range(15):
    cx0, cy0 = (i % 5) * cw, (i // 5) * ch
    for y in range(int(cy0 + ch * 0.6), int(cy0 + ch * 0.95)):
        for x in range(int(cx0 + cw * 0.3), int(cx0 + cw * 0.7)):
            if mask[y, x]: owner[y, x] = i; q.append((y, x))
while q:   # multi-source breadth-first growth through the opaque pixels
    y, x = q.popleft()
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1), (1, 1), (1, -1), (-1, 1), (-1, -1)):
        ny, nx = y + dy, x + dx
        # A portrait never reaches below its own row (only its antlers rise into the row above).
        if 0 <= ny < H and 0 <= nx < W and mask[ny, nx] and owner[ny, nx] < 0 and ny < (owner[y, x] // 5 + 1) * ch - 4:
            owner[ny, nx] = owner[y, x]; q.append((ny, nx))
labels, count = ndimage.label(mask & (owner < 0), structure=np.ones((3, 3)))   # pieces no body reaches
for k, (cy, cx) in enumerate(ndimage.center_of_mass(mask, labels, range(1, count + 1)), start=1):
    owner[labels == k] = min(2, int(cy // ch)) * 5 + min(4, int(cx // cw))
names = ["neutral","furious","suspicious","happy","confused","surprised","sleepy","confident","sad","scared","energized","hurt","irritated","roaring","thinking"]
for i, name in enumerate(names):
    part = a.copy(); part[owner != i, 3] = 0
    img = Image.fromarray(part, "RGBA"); img = img.crop(img.getbbox())
    side = max(img.size); sq = Image.new("RGBA", (side, side), (0, 0, 0, 0))
    sq.paste(img, ((side - img.size[0]) // 2, side - img.size[1]))
    sq.resize((128, 128), Image.LANCZOS).save(f"{out}/{name}.png")
print("ok")
