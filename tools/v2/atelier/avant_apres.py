"""Avant / après d'un guide : une rangée par état, mêmes images, recadrées ensemble.
  python3 tools/v2/atelier/avant_apres.py <dossier avant> <dossier après> <id> <motif, ex. "step-*.png"> <sortie.png>"""
import sys, glob, os
from PIL import Image, ImageChops, ImageDraw, ImageFont
b, a, ex, pat, out = sys.argv[1:6]
names = sorted(os.path.basename(p) for p in glob.glob(f'{a}/{ex}/{pat}'))
def load(d): return [Image.open(f'{d}/{ex}/{n}').convert('RGB') for n in names]
def box(im):
    bg = Image.new('RGB', im.size, im.getpixel((2, 2)))
    return ImageChops.difference(im, bg).convert('L').point(lambda v: 255 if v > 18 else 0).getbbox()
rows = []
f = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 22)
for label, ims in (('avant', load(b)), ('après', load(a))):
    tiles = []
    for n, im in zip(names, ims):
        x0, y0, x1, y1 = box(im); m = 24
        c = im.crop((max(0, x0 - m), max(0, y0 - m), min(im.width, x1 + m), min(im.height, y1 + m)))
        c = c.resize((int(c.width * 420 / c.height), 420), Image.LANCZOS)
        t = Image.new('RGB', (c.width, 452), 'white'); t.paste(c, (0, 32))
        ImageDraw.Draw(t).text((8, 4), f'{label} · {n[:-4]}', fill='black', font=f)
        tiles.append(t)
    w = sum(t.width for t in tiles) + 12 * (len(tiles) - 1)
    r = Image.new('RGB', (w, 452), 'white'); x = 0
    for t in tiles: r.paste(t, (x, 0)); x += t.width + 12
    rows.append(r)
W = max(r.width for r in rows); out_im = Image.new('RGB', (W, sum(r.height for r in rows) + 16), 'white'); y = 0
for r in rows: out_im.paste(r, (0, y)); y += r.height + 16
out_im.save(out)
