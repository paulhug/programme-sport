"""Planche d'aperçus de l'atelier (L-CL-24) : une rangée par exercice (ses étapes), légende = id.
  python3 tools/v2/atelier/planche.py <dossier d'aperçus> <sortie.png> [id…]"""
import sys, glob, os
from PIL import Image, ImageDraw, ImageFont
d, out = sys.argv[1:3]; ids = sys.argv[3:] or sorted(os.listdir(d))
f = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 20)
rows = []
for i in ids:
    steps = sorted(glob.glob(f'{d}/{i}/step-*.png'))
    if not steps: continue
    ims = [Image.open(p).convert('RGB').resize((400, 300)) for p in steps]
    r = Image.new('RGB', (400 * len(ims) + 8 * (len(ims) - 1), 330), 'white')
    for k, im in enumerate(ims): r.paste(im, (k * 408, 30))
    ImageDraw.Draw(r).text((6, 4), i, fill='black', font=f); rows.append(r)
W = max(r.width for r in rows); H = sum(r.height for r in rows)
o = Image.new('RGB', (W, H), 'white'); y = 0
for r in rows: o.paste(r, (0, y)); y += r.height
o.save(out)
