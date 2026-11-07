#!/usr/bin/env python3
"""Compose la planche d'un exercice (étapes + erreurs) en UN seul SVG, puis la rend en PNG.
Usage : python3 planche.py <dossier-svg> <dossier-sortie> <id…>
Le SVG est la source textuelle de la planche : elle est versionnable (le connecteur GitHub
n'écrit que du texte UTF-8, les PNG ne peuvent pas y aller octet pour octet)."""
import os, sys, re, subprocess, glob, math

SRC = "/workspace/programme-sport"
ENV = dict(os.environ, NODE_PATH="/usr/local/lib/node_modules",
           PLAYWRIGHT_BROWSERS_PATH="/workspace/.home/.cache/ms-playwright")
COLS = 4
CELL = 420
GAP = 12
LABEL = 26


def inner(svg_path):
    s = open(svg_path, encoding="utf-8").read()
    s = re.sub(r'<\?xml[^>]*\?>', '', s)
    s = re.sub(r'<title>.*?</title>', '', s, flags=re.S)
    vb = re.search(r'viewBox="([^"]+)"', s)
    x, y, w, h = [float(v) for v in vb.group(1).split()]
    body = s[s.index(">", s.index("<svg")) + 1:]
    body = body[:body.rindex("</svg>")]
    return body, x, y, w, h


def compose(files, out, title):
    parts = []
    W = COLS * CELL + (COLS + 1) * GAP
    rows = math.ceil(len(files) / COLS)
    H = rows * (CELL + LABEL) + (rows + 1) * GAP + 44
    for i, (label, path) in enumerate(files):
        body, vx, vy, vw, vh = inner(path)
        scale = CELL / vw
        ch = vh * scale
        col, row = i % COLS, i // COLS
        px = GAP + col * (CELL + GAP)
        py = 44 + GAP + row * (CELL + LABEL + GAP)
        parts.append(f'<text x="{px}" y="{py - 8}" font-family="Inter, Helvetica, Arial, sans-serif" '
                     f'font-size="14" fill="#3A322C">{label}</text>')
        parts.append(f'<svg x="{px}" y="{py}" width="{CELL}" height="{ch:.1f}" '
                     f'viewBox="{vx} {vy} {vw} {vh}" preserveAspectRatio="xMidYMid meet">{body}</svg>')
    doc = (f'<svg xmlns="http://www.w3.org/2000/svg" width="{W}" height="{H}" viewBox="0 0 {W} {H}">'
           f'<rect width="{W}" height="{H}" fill="#FBF9F6"/>'
           f'<text x="{GAP}" y="30" font-family="Inter, Helvetica, Arial, sans-serif" font-size="20" '
           f'font-weight="700" fill="#2A221D">{title}</text>' + "".join(parts) + "</svg>")
    with open(out, "w", encoding="utf-8") as f:
        f.write(doc)
    return W, H


def to_png(svg, png, width):
    head = open(svg, encoding="utf-8").read(2000)
    w = int(float(re.search(r'width="([\d.]+)"', head).group(1)))
    h = int(float(re.search(r'height="([\d.]+)"', head).group(1)))
    scale = width / w
    r = subprocess.run(["node", os.path.join(SRC, "tools/v2/render_svg.js"), svg, png,
                        str(int(w * scale)), str(int(h * scale))],
                       capture_output=True, text=True, env=ENV)
    if r.returncode != 0:
        print("ECHEC", svg, r.stderr[:200])


def main():
    svgs, dest = sys.argv[1], sys.argv[2]
    os.makedirs(dest, exist_ok=True)
    for i in sys.argv[3:]:
        d = os.path.join(svgs, i)
        for theme, suffix in (("light", "clair"), ("dark", "sombre")):
            steps = sorted(glob.glob(os.path.join(d, f"step-*-{theme}.svg")),
                           key=lambda p: int(re.search(r"step-(\d+)", p).group(1)))
            faults = sorted(glob.glob(os.path.join(d, f"fault-*-{theme}.svg")))
            files = [(os.path.basename(p)[:-4].replace(f"-{theme}", ""), p) for p in steps + faults]
            svg_out = os.path.join(dest, f"{i}-{suffix}.svg")
            W, H = compose(files, svg_out, f"{i} — {suffix}")
            to_png(svg_out, os.path.join(dest, f"{i}-{suffix}.png"), 1600)
            print(f"  {i}-{suffix}.svg  ({W}x{H}, {len(files)} images) + PNG")
        v = os.path.join(d, "vignette-light.svg")
        if os.path.exists(v):
            to_png(v, os.path.join(dest, f"{i}-vignette.png"), 200)
            print(f"  {i}-vignette.png")


if __name__ == "__main__":
    main()
