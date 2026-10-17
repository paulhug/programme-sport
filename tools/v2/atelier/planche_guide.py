"""Planches de revue d'un guide (L-CL-23) : rangée des étapes (même échelle, recadrées ensemble), erreurs, 3D.
  python3 tools/v2/atelier/planche_guide.py <dossier GuidePreviews> <id> <sortie.png> [légendes séparées par |]"""
import sys, glob, os
from PIL import Image, ImageChops, ImageDraw, ImageFont
d, ex, out = sys.argv[1:4]
labels = sys.argv[4].split('|') if len(sys.argv) > 4 else None
def load(pattern):
    return [Image.open(p).convert('RGB') for p in sorted(glob.glob(f'{d}/{ex}/{pattern}'))]
def bbox(ims):
    boxes = []
    for im in ims:
        bg = Image.new('RGB', im.size, im.getpixel((2, 2)))
        diff = ImageChops.difference(im, bg).convert('L').point(lambda v: 255 if v > 18 else 0)
        b = diff.getbbox()
        if b: boxes.append(b)
    return (min(b[0] for b in boxes), min(b[1] for b in boxes), max(b[2] for b in boxes), max(b[3] for b in boxes))
def row(ims, common=True, h=520, caps=None):
    if not ims: return None
    tiles = []
    b0 = bbox(ims) if common else None
    for k, im in enumerate(ims):
        b = b0 or bbox([im])
        m = 30
        c = im.crop((max(0, b[0] - m), max(0, b[1] - m), min(im.width, b[2] + m), min(im.height, b[3] + m)))
        s = h / c.height
        c = c.resize((int(c.width * s), h), Image.LANCZOS)
        if caps:
            try: f = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 24)
            except Exception: f = None
            w = max(c.width, int(ImageDraw.Draw(c).textlength(caps[k], font=f)) + 24)
            t = Image.new('RGB', (w, h + 44), (255, 255, 255)); t.paste(c, ((w - c.width) // 2, 44))
            ImageDraw.Draw(t).text((12, 8), caps[k], fill=(40, 30, 25), font=f)
            c = t
        tiles.append(c)
    W = sum(t.width for t in tiles) + 12 * (len(tiles) - 1)
    r = Image.new('RGB', (W, max(t.height for t in tiles)), (255, 255, 255)); x = 0
    for t in tiles: r.paste(t, (x, 0)); x += t.width + 12
    return r
steps = row(load('step-*.png'), caps=labels)
rows = [steps]
faults = load('fault-*.png')
if faults: rows.append(row(faults, common=False, h=420, caps=[os.path.basename(p)[6:-4] for p in sorted(glob.glob(f'{d}/{ex}/fault-*.png'))]))
f3 = load('3d-front-*.png'); t3 = load('3d-three_quarter-*.png')
if f3: rows.append(row(f3 + t3, common=False, h=380, caps=[f'3D face {i+1}' for i in range(len(f3))] + [f'3D 3/4 {i+1}' for i in range(len(t3))]))
W = max(r.width for r in rows); H = sum(r.height for r in rows) + 20 * (len(rows) - 1)
img = Image.new('RGB', (W, H), (255, 255, 255)); y = 0
for r in rows: img.paste(r, (0, y)); y += r.height + 20
img.save(out); print(out, img.size)
