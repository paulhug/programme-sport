#!/usr/bin/env python3
"""Planches de contrôle des illustrations d'exercice (L-CL-22).

Assemble, exercice par exercice, ce que l'app dessine à chaque phase (Départ, Geste, Retour…) à partir des captures de
`IllustrationAudit2027Capture` (AUDIT_DIR), avec le nom, la vue annoncée, le texte de chaque phase, les consignes
écrites du pack et les muscles par rôle. Une planche sert à la revue visuelle avant admission Android : elle ne
valide rien à elle seule.

    python3 tools/v2/illustration_sheets.py <audit_dir> <pack.json> <sortie> [--rows legacy,rig,guide] [--label rig=…]
          [--compare <autre_audit_dir>:<rangée>:<libellé>] [--ids a,b,c]

Lit seulement des fichiers locaux ; n'écrit que dans <sortie>.
"""
import argparse
import json
import os
import sys
import textwrap

from PIL import Image, ImageDraw, ImageFont

FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
BOLD = "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"
INK, SUB, LINE, CARD = (34, 30, 44), (96, 90, 110), (214, 210, 222), (250, 249, 252)
PHASES3 = ["1 · Départ", "2 · Geste", "3 · Retour"]
ROLES = [("PRIMARY", "principaux"), ("SECONDARY", "secondaires"), ("STABILIZER", "stabilisateurs")]


def font(size, bold=False):
    return ImageFont.truetype(BOLD if bold else FONT, size)


def wrap(draw, text, f, width):
    out = []
    for para in str(text).split("\n"):
        line = ""
        for word in para.split(" "):
            probe = (line + " " + word).strip()
            if draw.textlength(probe, font=f) <= width:
                line = probe
            else:
                if line:
                    out.append(line)
                line = word
        out.append(line)
    return out


def frames(directory, row):
    found = []
    i = 0
    while os.path.exists(os.path.join(directory, f"{row}-{i}.png")):
        found.append(os.path.join(directory, f"{row}-{i}.png"))
        i += 1
    return found


def phase_label(i, n):
    return PHASES3[i] if n == 3 else f"{i + 1} · Étape"


def sheet(ex_dir, meta, content, rows, labels, compare, out_path, tile=300):
    tid = meta["id"]
    info = content.get(tid, {})
    n = len(meta["frames"])
    width = max(1400, 40 + max(n, 3) * (tile + 16) + 220)
    probe = ImageDraw.Draw(Image.new("RGB", (10, 10)))
    head = []
    head.append((f"{info.get('fr', tid)}  ·  {tid}", font(30, True), INK))
    alias = ", ".join(a for a in (info.get("aliases") or []) if a)
    head.append((f"{meta['view']}  ·  décor {meta['backdrop']}" + (f"  ·  aussi : {alias}" if alias else ""), font(18), SUB))
    shown = "guide 2027" if meta.get("guide") else ("figure 2027 convertie" if meta.get("covered2027") else "planche d'origine")
    head.append((f"Montré dans la bêta 0.47 : {shown}" + ("  ·  unilatéral" if info.get("unilateral") else ""), font(18, True), INK))
    steps = info.get("steps") or []
    body = []
    if steps:
        body.append(("Consignes écrites", font(18, True), INK))
        for k, s in enumerate(steps, 1):
            body.append((f"{k}. {s}", font(17), INK))
    for key, word in ROLES:
        names = meta.get("muscles", {}).get(key) or []
        if names:
            body.append((f"Muscles {word} : " + ", ".join(names), font(16), SUB))
    text_lines = []
    for txt, f, col in head + body:
        for line in wrap(probe, txt, f, width - 60):
            text_lines.append((line, f, col))
    blocks = []
    for row in rows:
        paths = frames(ex_dir, row)
        if paths:
            blocks.append((labels.get(row, row), paths, meta if row != "guide" else None))
    for other_dir, row, label in compare:
        paths = frames(os.path.join(other_dir, tid), row)
        if paths:
            blocks.append((label, paths, meta))
    caption_h = 64
    row_h = 40 + tile + caption_h
    text_h = sum(f.size + 8 for _, f, _ in text_lines) + 30
    height = text_h + len(blocks) * (row_h + 12) + 30
    img = Image.new("RGB", (width, height), (243, 241, 247))
    d = ImageDraw.Draw(img)
    y = 22
    for line, f, col in text_lines:
        d.text((30, y), line, font=f, fill=col)
        y += f.size + 8
    y += 14
    for label, paths, m in blocks:
        d.rounded_rectangle((16, y, width - 16, y + row_h), radius=18, fill=CARD, outline=LINE)
        d.text((32, y + 10), label, font=font(19, True), fill=INK)
        x = 32
        for i, p in enumerate(paths):
            im = Image.open(p).convert("RGB")
            scale = tile / max(im.width, im.height)
            im = im.resize((max(1, int(im.width * scale)), max(1, int(im.height * scale))), Image.LANCZOS)
            img.paste(im, (x + (tile - im.width) // 2, y + 40 + (tile - im.height) // 2))
            cap = phase_label(i, len(paths))
            if m is not None and i < len(m["frames"]):
                cap += " — " + m["frames"][i]["text"]
            cy = y + 44 + tile
            for k, line in enumerate(wrap(d, cap, font(13), tile)[:4]):
                d.text((x, cy + k * 15), line, font=font(13), fill=SUB)
            x += tile + 16
        y += row_h + 12
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    img.save(out_path, optimize=True)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("audit")
    ap.add_argument("pack")
    ap.add_argument("out")
    ap.add_argument("--rows", default="legacy,rig,guide")
    ap.add_argument("--label", action="append", default=[])
    ap.add_argument("--compare", action="append", default=[])
    ap.add_argument("--ids", default="")
    ap.add_argument("--tile", type=int, default=300)
    a = ap.parse_args()
    pack = json.load(open(a.pack, encoding="utf-8"))
    content = {}
    for e in pack["exercises"]:
        t = e.get("technique", {})
        content[e["id"]] = dict(fr=e["fr"], aliases=e.get("aliases"), unilateral=e.get("unilateral"), steps=t.get("steps"))
    labels = {"legacy": "Planche d'origine", "rig": "Figure 2027 (conversion)", "guide": "Guide 2027"}
    for item in a.label:
        k, v = item.split("=", 1)
        labels[k] = v
    compare = [tuple(c.split(":", 2)) for c in a.compare]
    wanted = set(filter(None, a.ids.split(",")))
    n = 0
    for tid in sorted(os.listdir(a.audit)):
        meta_path = os.path.join(a.audit, tid, "meta.json")
        if not os.path.exists(meta_path) or (wanted and tid not in wanted):
            continue
        meta = json.load(open(meta_path, encoding="utf-8"))
        sheet(os.path.join(a.audit, tid), meta, content, a.rows.split(","), labels, compare, os.path.join(a.out, f"{tid}.png"), a.tile)
        n += 1
    print(f"{n} planches → {a.out}")


if __name__ == "__main__":
    sys.exit(main())
