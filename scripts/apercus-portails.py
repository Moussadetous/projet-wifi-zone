# Convertit les captures PNG des modèles de portail en vignettes WebP légères.
import sys, os
from PIL import Image
src, dst = sys.argv[1], sys.argv[2]
os.makedirs(dst, exist_ok=True)
total = 0
for f in sorted(os.listdir(src)):
    if not f.endswith('.png'):
        continue
    im = Image.open(os.path.join(src, f)).convert('RGB')
    out = os.path.join(dst, f[:-4] + '.webp')
    im.save(out, 'WEBP', quality=72, method=6)
    total += os.path.getsize(out)
print(f'{len(os.listdir(dst))} vignettes, {total // 1024} Ko')
