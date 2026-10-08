"""Outils géométriques de l'atlas anatomique 2027 (création originale Programme Sport).

Courbes de Catmull-Rom centripètes fermées → polygones shapely → chemins SVG cubiques compacts.
Aucune dépendance au réseau ; shapely et numpy seulement.
"""
from __future__ import annotations

import math

from shapely.geometry import LineString, MultiLineString, MultiPolygon, Polygon
from shapely.ops import unary_union

CX = 200.0


def _cr_segment(p0, p1, p2, p3, n, alpha=0.5):
    """Échantillons d'un segment Catmull-Rom centripète entre p1 et p2 (p2 exclu)."""
    def tj(ti, a, b):
        d = math.hypot(b[0] - a[0], b[1] - a[1])
        return ti + max(d, 1e-6) ** alpha

    t0 = 0.0
    t1 = tj(t0, p0, p1)
    t2 = tj(t1, p1, p2)
    t3 = tj(t2, p2, p3)
    out = []
    for k in range(n):
        t = t1 + (t2 - t1) * k / n

        def lerp(a, b, ta, tb):
            w = (t - ta) / (tb - ta)
            return (a[0] + (b[0] - a[0]) * w, a[1] + (b[1] - a[1]) * w)

        a1 = lerp(p0, p1, t0, t1)
        a2 = lerp(p1, p2, t1, t2)
        a3 = lerp(p2, p3, t2, t3)
        b1 = lerp(a1, a2, t0, t2)
        b2 = lerp(a2, a3, t1, t3)
        out.append(lerp(b1, b2, t1, t2))
    return out


def smooth_closed(points, n=10):
    pts = list(points)
    m = len(pts)
    out = []
    for i in range(m):
        out += _cr_segment(pts[i - 1], pts[i], pts[(i + 1) % m], pts[(i + 2) % m], n)
    return out


def smooth_open(points, n=10):
    pts = [points[0]] + list(points) + [points[-1]]
    pts[0] = (2 * points[0][0] - points[1][0], 2 * points[0][1] - points[1][1])
    pts[-1] = (2 * points[-1][0] - points[-2][0], 2 * points[-1][1] - points[-2][1])
    out = []
    for i in range(1, len(pts) - 2):
        out += _cr_segment(pts[i - 1], pts[i], pts[i + 1], pts[i + 2], n)
    out.append(points[-1])
    return out


def shape(points, n=10):
    """Forme lisse fermée passant par les points de contrôle."""
    return Polygon(smooth_closed(points, n)).buffer(0)


def mirror_pts(points):
    return [(2 * CX - x, y) for x, y in points]


def mirror_geom(g):
    from shapely import affinity

    return affinity.scale(g, xfact=-1, yfact=1, origin=(CX, 0))


def polys(g):
    if g.is_empty:
        return []
    if isinstance(g, Polygon):
        return [g]
    if isinstance(g, MultiPolygon):
        return list(g.geoms)
    return [p for p in getattr(g, "geoms", []) if isinstance(p, Polygon)]


def _fmt(v):
    s = f"{v:.1f}"
    if s.endswith(".0"):
        s = s[:-2]
    if s.startswith("0."):
        s = s[1:]
    elif s.startswith("-0."):
        s = "-" + s[2:]
    return "0" if s in ("-0", "") else s


def _join(nums):
    """Nombres SVG compacts : pas d'espace avant un signe moins."""
    out = ""
    for n in nums:
        t = _fmt(n)
        if out and not t.startswith("-") and not (t.startswith(".") and "." in out.split(" ")[-1].split("-")[-1]):
            out += " "
        out += t
    return out


def _cubics(pts, closed):
    ext = pts if closed else [pts[0]] + pts + [pts[-1]]
    m = len(pts)
    segs = []
    rng = range(m) if closed else range(1, len(ext) - 2)
    for i in rng:
        if closed:
            p0, p1, p2, p3 = pts[i - 1], pts[i], pts[(i + 1) % m], pts[(i + 2) % m]
        else:
            p0, p1, p2, p3 = ext[i - 1], ext[i], ext[i + 1], ext[i + 2]
        c1 = (p1[0] + (p2[0] - p0[0]) / 6, p1[1] + (p2[1] - p0[1]) / 6)
        c2 = (p2[0] - (p3[0] - p1[0]) / 6, p2[1] - (p3[1] - p1[1]) / 6)
        segs.append((p1, c1, c2, p2))
    return segs


def _rel_path(pts, closed):
    """Chemin relatif compact (m … c … z) : mêmes courbes, environ 40 % plus court qu'en absolu."""
    pts = [(round(x, 1), round(y, 1)) for x, y in pts]
    d = "M" + _join(pts[0]) + "c"
    cur = pts[0]
    body = []
    for p1, c1, c2, p2 in _cubics(pts, closed):
        p2r = (round(p2[0], 1), round(p2[1], 1))
        body += [c1[0] - cur[0], c1[1] - cur[1], c2[0] - cur[0], c2[1] - cur[1], p2r[0] - cur[0], p2r[1] - cur[1]]
        cur = p2r
    return d + _join(body) + ("z" if closed else "")


def ring_to_path(coords, tol=0.18):
    """Anneau → cubiques lisses (Catmull-Rom → Bézier) après simplification."""
    ring = LineString(coords).simplify(tol, preserve_topology=False)
    pts = list(ring.coords)
    if len(pts) > 1 and pts[0] == pts[-1]:
        pts = pts[:-1]
    if len(pts) < 3:
        return ""
    return _rel_path(pts, True)


def geom_to_path(g, tol=0.18):
    out = []
    for p in polys(g):
        if p.area < 1.0:
            continue
        out.append(ring_to_path(p.exterior.coords, tol))
        for hole in p.interiors:
            if Polygon(hole).area >= 1.0:
                out.append(ring_to_path(hole.coords, tol))
    return "".join(out)


def line_to_path(coords, tol=0.15):
    ls = LineString(coords).simplify(tol)
    pts = list(ls.coords)
    if len(pts) < 2:
        return ""
    if len(pts) == 2:
        a, b = (round(pts[0][0], 1), round(pts[0][1], 1)), (round(pts[1][0], 1), round(pts[1][1], 1))
        return "M" + _join(a) + "l" + _join((b[0] - a[0], b[1] - a[1]))
    return _rel_path(pts, False)


def lines_in(g, lines, min_len=2.0):
    """Lignes (listes de points) découpées dans la forme g ; renvoie des listes de points."""
    out = []
    for pts in lines:
        cut = LineString(pts).intersection(g)
        parts = [cut] if isinstance(cut, LineString) else list(getattr(cut, "geoms", []))
        for c in parts:
            if isinstance(c, LineString) and c.length >= min_len:
                out.append(list(c.coords))
    return out


def sample_curve(curve, s):
    """Point à la fraction s (0..1) d'une polyligne lissée."""
    ls = LineString(smooth_open(curve, 8)) if len(curve) > 2 else LineString(curve)
    return ls.interpolate(s, normalized=True).coords[0]


def fibers_ruled(curve_a, curve_b, n, bend=0.0, s0=0.04, s1=0.96):
    """Fibres reliant des points correspondants de deux courbes (origine → terminaison)."""
    lines = []
    for k in range(n):
        s = s0 + (s1 - s0) * k / max(n - 1, 1)
        a = sample_curve(curve_a, s)
        b = sample_curve(curve_b, s)
        mx, my = (a[0] + b[0]) / 2, (a[1] + b[1]) / 2
        dx, dy = b[0] - a[0], b[1] - a[1]
        ln = math.hypot(dx, dy) or 1
        c = (mx - dy / ln * bend, my + dx / ln * bend)
        lines.append(smooth_open([a, c, b], 6))
    return lines


def fibers_fan(curve_a, point, n, s0=0.04, s1=0.96, bend=0.0):
    return fibers_ruled(curve_a, [point, (point[0] + 0.01, point[1] + 0.01)], n, bend, s0, s1)


def union(*gs):
    return unary_union([g for g in gs if g is not None and not g.is_empty])
