#!/usr/bin/env python3
"""Atlas anatomique 2027 — générateur (création originale Programme Sport).

Construit, pour les vues face et dos, des formes musculaires lisses à partir de points de contrôle
(courbes de Catmull-Rom centripètes), la silhouette comme UNION des formes (le contour naît des
ventres musculaires, pas d'un mannequin), les fibres de chaque muscle, les sillons entre muscles,
et écrit :

- anatomy-v2/src/main/resources/anatomy/atlas-2027.json (schéma 2, lu par le moteur Kotlin) ;
- --preview DIR : planches SVG (clair / sombre, modes corps / muscles / articulations).

    python3 tools/v2/anatomy/atlas2027.py                 # régénère le JSON
    python3 tools/v2/anatomy/atlas2027.py --check         # échoue si le JSON committé diffère
    python3 tools/v2/anatomy/atlas2027.py --preview DIR   # aperçus SVG
"""
from __future__ import annotations

import argparse
import json
import math
import pathlib
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

from geom2027 import (  # noqa: E402
    CX, fibers_fan, fibers_ruled, geom_to_path, line_to_path, lines_in, mirror_geom, polys, sample_curve, shape,
    smooth_open, union,
)
from shapely.geometry import LineString, Point  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[3]
OUTPUT = ROOT / "anatomy-v2/src/main/resources/anatomy/atlas-2027.json"
VERSION = "2027.1.0"
W, H = 400.0, 1000.0
GROOVE = 0.55  # demi-largeur du sillon entre deux muscles voisins (unités du repère)

# Structures médianes de la taxonomie (vérifié par les tests Kotlin) : une seule forme, sur l'axe.
MIDLINE = {
    "region:head", "region:neck_front", "region:neck_back", "muscle:rectus_abdominis", "region:between_scapulae",
    "joint:cervical_spine", "joint:thoracic_spine", "joint:lumbar_spine", "muscle:transversus_abdominis",
    "muscle:diaphragm", "region:abdomen", "region:upper_back", "region:lower_back",
}


def pennate(center, n, half_width, back=0.55):
    """Fibres en chevrons de part et d'autre d'un tendon central (droit fémoral, deltoïde)."""
    lines = []
    for k in range(n):
        s = 0.06 + 0.88 * k / max(n - 1, 1)
        p = sample_curve(center, s)
        q = sample_curve(center, min(s + 0.01, 1))
        dx, dy = q[0] - p[0], q[1] - p[1]
        ln = math.hypot(dx, dy) or 1
        tx, ty = dx / ln, dy / ln
        for side in (-1, 1):
            nx, ny = -ty * side, tx * side
            end = (p[0] + nx * half_width - tx * half_width * back, p[1] + ny * half_width - ty * half_width * back)
            lines.append([p, end])
    return lines + [smooth_open(center, 6)]


def fiber_lines(spec):
    if spec is None:
        return []
    kind = spec[0]
    if kind == "ruled":
        return fibers_ruled(spec[1], spec[2], spec[3], spec[4])
    if kind == "fan":
        return fibers_fan(spec[1], spec[2], spec[3], bend=spec[4])
    if kind == "pennate":
        return pennate(spec[1], spec[2], spec[3])
    raise ValueError(kind)


def _mirror_lines(lines):
    return [[(2 * CX - x, y) for x, y in ln] for ln in lines]


def joint_shapes(joints, screen_left_side, z0):
    """Marqueurs d'articulation : ellipses aux centres articulaires, reflétées pour les structures paires."""
    from shapely import affinity

    other = "L" if screen_left_side == "R" else "R"
    out = []
    for sid, x, y, rx, ry in joints:
        g = affinity.scale(Point(x, y).buffer(1.0, quad_segs=16), rx, ry)
        base = dict(structure=sid, layer=5, nature="joint", z=z0, select=None, fibers=[])
        if abs(x - CX) < 0.5:
            out.append({**base, "side": "M", "geom": g, "parts": [g]})
        else:
            out.append({**base, "side": screen_left_side, "geom": g, "parts": [g]})
            m = mirror_geom(g)
            out.append({**base, "side": other, "geom": m, "parts": [m]})
    return out


def deep_shapes(deep, screen_left_side, z0):
    other = "L" if screen_left_side == "R" else "R"
    out = []
    for sid, pts in deep:
        g = shape(pts)
        base = dict(structure=sid, layer=4, nature="deep", z=z0, select=None, fibers=[])
        if sid in MIDLINE:
            m = union(g, mirror_geom(g))
            out.append({**base, "side": "M", "geom": m, "parts": [m]})
        else:
            out.append({**base, "side": screen_left_side, "geom": g, "parts": [g]})
            mg = mirror_geom(g)
            out.append({**base, "side": other, "geom": mg, "parts": [mg]})
    return out


def build_view(segments, details, screen_left_side):
    """Formes d'une vue : segments partitionnés (moitié gauche), reflet, latéralité de la personne."""
    other = "L" if screen_left_side == "R" else "R"
    shapes, outlines = [], []
    from shapely.geometry import box as _box

    half = _box(-1000, -1000, CX, 2000)
    for order, seg in enumerate(segments):
        outline = seg["geom"] if "geom" in seg else shape(seg["outline"])
        if not seg.get("full"):
            # Moitié gauche stricte : le lissage ne doit pas déborder sur l'autre côté avant le reflet.
            outline = outline.intersection(half)
        taken = None
        left = []
        for sid, layer, nature, zone, fib, opts in seg["zones"]:
            if zone == "rest":
                g = outline if taken is None else outline.difference(taken)
            else:
                zg = shape(zone)
                if seg.get("full") and opts.get("mirror_in_full"):
                    zg = union(zg, mirror_geom(zg))
                g = zg.intersection(outline)
                if taken is not None and not opts.get("overlay"):
                    g = g.difference(taken)
            parts = [g]
            for extra in opts.get("parts", []):
                pg = shape(extra).intersection(outline)
                if taken is not None:
                    pg = pg.difference(taken)
                parts.append(pg)
            geom = union(*parts)
            if not opts.get("overlay") and nature != "zone":
                taken = geom if taken is None else union(taken, geom)
            left.append((sid, layer, nature, geom, parts, fiber_lines(fib), opts))
        if seg.get("full"):
            outlines.append(outline)
        else:
            outlines += [outline, mirror_geom(outline)]
        for sid, layer, nature, geom, parts, lines, opts in left:
            base = dict(structure=sid, layer=layer, nature=nature, z=order * 10 + layer, select=opts.get("select"))
            if seg.get("full"):
                if opts.get("mirror_in_full"):
                    parts = parts + [mirror_geom(p) for p in parts]
                    geom, lines = union(*parts), lines + _mirror_lines(lines)
                shapes.append({**base, "side": "M", "geom": geom, "parts": parts, "fibers": lines})
            elif (sid in MIDLINE or seg.get("mid")) and not opts.get("paired"):
                mparts = parts + [mirror_geom(p) for p in parts]
                shapes.append({**base, "side": "M", "geom": union(*mparts), "parts": mparts,
                               "fibers": lines + _mirror_lines(lines)})
            else:
                shapes.append({**base, "side": screen_left_side, "geom": geom, "parts": parts, "fibers": lines})
                shapes.append({**base, "side": other, "geom": mirror_geom(geom), "parts": [mirror_geom(p) for p in parts],
                               "fibers": _mirror_lines(lines)})
    return union(*outlines), shapes, details + _mirror_lines(details)


def finish(shapes):
    """Sillons, fibres découpées, chemins ; ordre de dessin `z` (segment puis couche)."""
    out, decor = [], []
    for s in sorted(shapes, key=lambda s: s["z"]):
        if s["geom"].is_empty or s["geom"].area < 1:
            continue
        if s["structure"].startswith("decor:"):
            decor.append({"z": s["z"], "nature": s["nature"], "art": geom_to_path(s["geom"])})
            continue
        visible = [p.buffer(-GROOVE) for p in s["parts"]] if s["nature"] in ("muscle", "deep") else [s["geom"]]
        if s["nature"] == "zone":
            visible = [s["geom"].buffer(-1.5)]
        if s["nature"] == "joint":
            visible = [s["geom"]]
        vis = union(*visible)
        fibers = lines_in(vis.buffer(-0.9), s["fibers"]) if s["nature"] in ("muscle", "tendon") else []
        minx, miny, maxx, maxy = s["geom"].bounds
        out.append({
            "structure": s["structure"], "side": s["side"], "layer": s["layer"], "z": s["z"], "nature": s["nature"],
            "d": geom_to_path(s["geom"], 0.45),
            "art": geom_to_path(vis, 0.22),
            "fibers": "".join(line_to_path(f, 0.3) for f in fibers),
            "box": [round(minx, 1), round(miny, 1), round(maxx, 1), round(maxy, 1)],
            **({"select": s["select"]} if s["select"] else {}),
        })
    return out, decor


def build():
    from atlas2027_back import BACK_DEEP, BACK_DETAILS, BACK_JOINTS, BACK_SEGMENTS
    from atlas2027_front import FRONT_DEEP, FRONT_DETAILS, FRONT_JOINTS, FRONT_SEGMENTS

    views = {}
    for name, segments, details, joints, deep, left in (
            ("anterior", FRONT_SEGMENTS, FRONT_DETAILS, FRONT_JOINTS, FRONT_DEEP, "R"),
            ("posterior", BACK_SEGMENTS, BACK_DETAILS, BACK_JOINTS, BACK_DEEP, "L")):
        body, shapes, detail_lines = build_view(segments, details, left)
        shapes += deep_shapes(deep, left, 900) + joint_shapes(joints, left, 1000)
        out, decor = finish(shapes)
        views[name] = {"silhouette": geom_to_path(body, 0.25), "shapes": out, "decor": decor,
                       "details": [line_to_path(smooth_open(d, 6)) for d in detail_lines]}
    return {"schema": 2, "version": VERSION, "provenance": "Création originale Programme Sport — tools/v2/anatomy/atlas2027.py",
            "viewBox": [0, 0, W, H], "views": views}


# ── Aperçus SVG ──────────────────────────────────────────────────────────────────────────────────
THEMES = {
    "light": dict(bg="#F4F1ED", bg2="#E9E4DE", groove="#8E8178", deep="#A3958A", edge="#7D6E63", edge_op=0.32, muscle=("#EDE6DF", "#D9CEC4", "#B9AA9D"),
                  skin=("#E8E1DA", "#D6CCC2", "#BFB2A6"), tendon=("#ECE6DF", "#DCD3C9", "#C3B6A9"),
                  bone=("#F0EAE3", "#DFD6CB", "#C6B9AC"), fiber="#6F6259", fiber_op=0.16, shadow="#3B2F28",
                  hi=("#FF8A6B", "#F2533A", "#C2311F"), hi2=("#FFC27A", "#F49A3A", "#C9711C"), hi3=("#FFE3A3", "#F2C66B", "#C99A3D"),
                  text="#2A221D"),
    "dark": dict(bg="#0E1116", bg2="#161B23", groove="#07090C", deep="#1A1F29", edge="#0A0D12", edge_op=0.55, muscle=("#56607A", "#3E4659", "#2A3040"),
                 skin=("#4A5268", "#383F51", "#272C39"), tendon=("#68718A", "#525A70", "#3D4457"),
                 bone=("#6C7590", "#545D74", "#3E4558"), fiber="#0B0E14", fiber_op=0.28, shadow="#000000",
                 hi=("#FF9478", "#FF5A3F", "#B5321F"), hi2=("#FFC98A", "#FF9E45", "#B8671C"), hi3=("#FFE7AE", "#F7CF78", "#A88438"),
                 text="#E8ECF2"),
}


def svg_view(view, theme, highlight=None, mode="muscles", x0=0, y0=0, scale=1.0, label=None):
    """Une figure. highlight : {structure: niveau 1|2|3}."""
    t = THEMES[theme]
    highlight = highlight or {}
    defs, body = [], []
    gid = f"{theme}{id(view)}{x0}"

    def grad(name, stops, cx):
        defs.append(f'<radialGradient id="{name}" cx="{cx}" cy="0.32" r="0.85" fx="{cx}" fy="0.22">'
                    f'<stop offset="0" stop-color="{stops[0]}"/><stop offset="0.55" stop-color="{stops[1]}"/>'
                    f'<stop offset="1" stop-color="{stops[2]}"/></radialGradient>')

    for nature in ("muscle", "skin", "tendon", "bone"):
        for cx in ("0.38", "0.62", "0.5"):
            grad(f"{gid}{nature}{cx[2:]}", t[nature], cx)
    for lvl, key in ((1, "hi"), (2, "hi2"), (3, "hi3")):
        for cx in ("0.38", "0.62", "0.5"):
            grad(f"{gid}h{lvl}{cx[2:]}", t[key], cx)
    defs.append(f'<filter id="{gid}glow" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="3.2"/></filter>')
    defs.append(f'<filter id="{gid}soft" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="6"/></filter>')
    defs.append(f'<linearGradient id="{gid}rim" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#fff" stop-opacity="0.10"/>'
                f'<stop offset="0.5" stop-color="#fff" stop-opacity="0"/><stop offset="1" stop-color="#000" stop-opacity="0.10"/></linearGradient>')
    defs.append(f'<clipPath id="{gid}body"><path d="{view["silhouette"]}"/></clipPath>')

    g = [f'<g transform="translate({x0} {y0}) scale({scale})">']
    # Ombre portée au sol et halo doux.
    g.append(f'<ellipse cx="200" cy="976" rx="78" ry="9" fill="{t["shadow"]}" opacity="0.18" filter="url(#{gid}soft)"/>')
    g.append(f'<path d="{view["silhouette"]}" fill="{t["deep"]}"/>')
    shapes = view["shapes"]
    dim = bool(highlight) and mode == "muscles"
    zones = []
    for s in shapes:
        if s["nature"] == "deep":
            continue
        if s["nature"] == "zone":
            lvl = highlight.get(s["structure"])
            if lvl:
                zones.append((s, lvl))
            continue
        cx = "38" if s["box"][2] <= 201 else ("62" if s["box"][0] >= 199 else "5")
        lvl = highlight.get(s["structure"]) or highlight.get(s.get("select", ""))
        if mode == "joints" and s["nature"] != "bone":
            fill = f"url(#{gid}skin{cx})"
        elif lvl:
            fill = f"url(#{gid}h{lvl}{cx})"
        else:
            fill = f"url(#{gid}{s['nature']}{cx})"
        if lvl and mode == "muscles":
            g.append(f'<path d="{s["art"]}" fill="{t["hi" if lvl == 1 else "hi2"][1]}" opacity="0.55" filter="url(#{gid}glow)"/>')
        op = ' opacity="0.72"' if dim and not lvl and s["nature"] == "muscle" else ""
        g.append(f'<path d="{s["art"]}" fill="{fill}"{op}/>')
        if s["nature"] in ("muscle", "skin") and mode != "joints":
            # Ombre intérieure le long des bords : le volume d'un ventre musculaire.
            cid = f"{gid}c{len(g)}"
            defs.append(f'<clipPath id="{cid}"><path d="{s["art"]}"/></clipPath>')
            g.append(f'<path d="{s["art"]}" fill="none" stroke="{t["edge"]}" stroke-opacity="{t["edge_op"]}" stroke-width="3.2" clip-path="url(#{cid})"/>')
        if s["fibers"] and mode == "muscles":
            fop = t["fiber_op"] * (1.25 if lvl else 1.0)
            col = "#7A1A0E" if lvl and theme == "light" else t["fiber"]
            g.append(f'<path d="{s["fibers"]}" fill="none" stroke="{col}" stroke-opacity="{fop:.2f}" stroke-width="0.55" stroke-linecap="round"/>')
    for dc in view.get("decor", []):
        if mode != "joints":
            g.append(f'<path d="{dc["art"]}" fill="url(#{gid}{dc["nature"]}5)" opacity="0.9"/>')
    for s, lvl in zones:
        col = t["hi" if lvl == 1 else ("hi2" if lvl == 2 else "hi3")][1]
        g.append(f'<path d="{s["art"]}" fill="{col}" fill-opacity="0.30" stroke="{col}" stroke-width="1.6" stroke-dasharray="0" filter="url(#{gid}glow)"/>')
        g.append(f'<path d="{s["art"]}" fill="{col}" fill-opacity="0.22" stroke="{col}" stroke-width="1.4"/>')
    for d in view.get("details", []):
        g.append(f'<path d="{d}" fill="none" stroke="{t["edge"]}" stroke-opacity="0.45" stroke-width="0.8" stroke-linecap="round"/>')
    g.append(f'<rect x="0" y="0" width="400" height="1000" fill="url(#{gid}rim)" clip-path="url(#{gid}body)"/>')
    g.append("</g>")
    if label:
        g.append(f'<text x="{x0 + 200 * scale}" y="{y0 + 1000 * scale + 8}" fill="{t["text"]}" font-family="Inter, Helvetica, Arial, sans-serif" '
                 f'font-size="15" font-weight="600" text-anchor="middle" letter-spacing="0.4">{label}</text>')
    return "".join(defs), "".join(g)


def page(views_spec, theme, width, height):
    t = THEMES[theme]
    defs, body = [], []
    for spec in views_spec:
        d, g = svg_view(**spec, theme=theme)
        defs.append(d)
        body.append(g)
    bg = (f'<defs><radialGradient id="pagebg" cx="0.5" cy="0.4" r="0.8"><stop offset="0" stop-color="{t["bg2"]}"/>'
          f'<stop offset="1" stop-color="{t["bg"]}"/></radialGradient>{"".join(defs)}</defs>'
          f'<rect width="{width}" height="{height}" fill="url(#pagebg)"/>')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {height}" width="{width}" height="{height}">'
            f'{bg}{"".join(body)}</svg>')


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--check", action="store_true")
    ap.add_argument("--preview")
    args = ap.parse_args()
    atlas = build()
    text = json.dumps(atlas, ensure_ascii=False, indent=1) + "\n"
    if args.check:
        if OUTPUT.read_text(encoding="utf-8") != text:
            print("atlas-2027.json n'est pas à jour", file=sys.stderr)
            sys.exit(1)
        return
    if args.preview:
        out = pathlib.Path(args.preview)
        out.mkdir(parents=True, exist_ok=True)
        a, p = atlas["views"]["anterior"], atlas["views"]["posterior"]
        for theme in ("light", "dark"):
            spec = [dict(view=a, x0=10, y0=10, scale=0.9, label="Face"),
                    dict(view=p, x0=390, y0=10, scale=0.9, label="Dos")]
            (out / f"body-{theme}.svg").write_text(page(spec, theme, 760, 940), encoding="utf-8")
            spec = [dict(view=a, x0=10, y0=10, scale=0.9, label="Développé couché",
                         highlight={"muscle:pectoralis_major_sternal": 1, "muscle:pectoralis_major_clavicular": 1,
                                    "muscle:deltoid_anterior": 2, "muscle:triceps_brachii": 2, "muscle:serratus_anterior": 3}),
                    dict(view=p, x0=390, y0=10, scale=0.9, label="Traction",
                         highlight={"muscle:latissimus_dorsi": 1, "muscle:teres_major": 1, "muscle:trapezius_lower": 2,
                                    "muscle:trapezius_middle": 2, "muscle:infraspinatus": 2, "muscle:deltoid_posterior": 2,
                                    "muscle:erector_spinae": 3, "muscle:forearm_extensors": 3})]
            (out / f"hl-{theme}.svg").write_text(page(spec, theme, 760, 940), encoding="utf-8")
        return
    OUTPUT.write_text(text, encoding="utf-8")
    print(f"{OUTPUT.relative_to(ROOT)} : {len(text) // 1024} Ko")


if __name__ == "__main__":
    main()
