#!/usr/bin/env python3
"""Source de vérité de la figure anatomique V2 (chantier A, contrat docs/contracts/ANATOMY-V2.md).

Une silhouette humaine stylisée mais anatomiquement proportionnée (canon de huit têtes, bras en
légère abduction pour que chaque membre reste sélectionnable), segmentée en muscles et zones,
vue de face et de dos. **Création originale** : aucun tracé n'est repris d'un produit tiers.

Méthode : chaque membre est un repère paramétrique (axe lissé + rayons médial/latéral variables).
Un muscle se décrit par quelques points (t le long de l'axe, u à travers la largeur : -1 médial,
+1 latéral) ; ses bords suivent donc exactement le contour du membre, et deux muscles voisins
partagent la même frontière échantillonnée. Le tronc a son propre repère (y, v : 0 au centre,
1 au bord). Les formes paires sont écrites pour la moitié GAUCHE de l'écran puis reflétées ; le
côté de la personne dépend de la vue (face : gauche écran = droite de la personne).

Sorties :
- anatomy-v2/src/main/resources/anatomy/figure-v2.json (consommé par le moteur Kotlin) ;
- --preview DIR : SVG d'aperçu par vue (rendus PNG avec tools/v2/render_svg.js).

    python3 tools/v2/anatomy/figure_source.py            # régénère le JSON
    python3 tools/v2/anatomy/figure_source.py --check    # échoue si le JSON committé diffère
"""
from __future__ import annotations

import argparse
import json
import math
import pathlib
import sys

from shapely.geometry import Polygon
from shapely.ops import unary_union

ROOT = pathlib.Path(__file__).resolve().parents[3]
OUTPUT = ROOT / "anatomy-v2/src/main/resources/anatomy/figure-v2.json"
VERSION = "2.0.0"
W, H, CX = 400.0, 1000.0, 200.0


# ── Interpolation ──────────────────────────────────────────────────────────────────────────────
def catmull_1d(knots, t):
    """Interpolation lisse (Catmull-Rom) d'une suite de (t, valeur) triée."""
    ts = [k[0] for k in knots]
    if t <= ts[0]:
        (t0, v0), (t1, v1) = knots[0], knots[1]
        return v0 + (v1 - v0) * (t - t0) / (t1 - t0)
    if t >= ts[-1]:
        (t0, v0), (t1, v1) = knots[-2], knots[-1]
        return v1 + (v1 - v0) * (t - t1) / (t1 - t0)
    i = max(j for j in range(len(ts) - 1) if ts[j] <= t)
    p0 = knots[max(i - 1, 0)][1]
    p1, p2 = knots[i][1], knots[i + 1][1]
    p3 = knots[min(i + 2, len(knots) - 1)][1]
    s = (t - ts[i]) / (ts[i + 1] - ts[i])
    return 0.5 * ((2 * p1) + (-p0 + p2) * s + (2 * p0 - 5 * p1 + 4 * p2 - p3) * s * s + (-p0 + 3 * p1 - 3 * p2 + p3) * s ** 3)


class Limb:
    """Repère d'un membre de la moitié gauche de l'écran. u>0 : côté latéral (bord gauche écran)."""

    def __init__(self, axis, radii):
        self.ax = [(t, x) for t, x, _ in axis]
        self.ay = [(t, y) for t, _, y in axis]
        self.rm = [(t, m) for t, m, _ in radii]
        self.rl = [(t, l) for t, _, l in radii]

    def centre(self, t):
        return catmull_1d(self.ax, t), catmull_1d(self.ay, t)

    def point(self, t, u):
        x, y = self.centre(t)
        x2, y2 = self.centre(t + 1e-3)
        dx, dy = x2 - x, y2 - y
        n = math.hypot(dx, dy) or 1.0
        nx, ny = -dy / n, dx / n  # axe descendant : normale vers la gauche de l'écran (latéral)
        r = catmull_1d(self.rl, t) if u >= 0 else catmull_1d(self.rm, t)
        return x + nx * u * r, y + ny * u * r


class Trunk:
    """Repère du tronc : v=0 axe médian, v=1 bord gauche de l'écran, v<0 moitié droite."""

    def __init__(self, widths):
        self.w = widths

    def point(self, y, v):
        return CX - v * catmull_1d(self.w, y), y


# ── Squelette commun aux deux vues (canon de 8 têtes ≈ 117 unités ; bras en abduction ≈ 10°) ────
ARM = Limb(
    axis=[(-0.25, 141, 176), (0.0, 128, 216), (0.5, 113, 304), (1.0, 99, 391), (1.5, 89, 446), (2.0, 80, 500), (2.5, 74, 550), (3.0, 69, 600)],
    radii=[(-0.25, 18, 20), (0.0, 24, 29), (0.12, 25, 31), (0.3, 24, 25), (0.55, 23, 21), (0.8, 19, 19), (1.0, 16, 17), (1.18, 21, 23), (1.4, 18, 20), (1.65, 14, 16), (1.9, 11, 12), (2.05, 12, 14), (2.3, 15, 17), (2.6, 14, 14), (2.85, 11, 11), (3.0, 6, 6)],
)
LEG = Limb(
    axis=[(-0.45, 152, 432), (0.0, 157, 515), (0.5, 161, 614), (1.0, 166, 712), (1.4, 168, 790), (2.0, 171, 905), (2.35, 168, 945), (2.6, 163, 968)],
    radii=[(-0.45, 2, 13), (-0.2, 22, 26), (0.0, 40, 32), (0.25, 35, 37), (0.55, 29, 33), (0.85, 27, 25), (1.0, 22, 21), (1.12, 21, 20), (1.38, 26, 25), (1.62, 21, 19), (1.85, 14, 14), (2.0, 13, 14), (2.2, 15, 17), (2.45, 14, 17), (2.62, 9, 12)],
)
TRUNK = Trunk([(168, 29), (182, 40), (198, 60), (226, 63), (262, 58), (300, 54), (340, 49), (380, 46), (420, 51), (450, 59), (480, 67), (505, 71), (530, 69)])


def A(t, u):
    return ("A", t, u)


def L(t, u):
    return ("L", t, u)


def T(y, v):
    return ("T", y, v)


def X(x, y):
    return ("X", x, y)


def resolve(p):
    kind = p[0]
    if kind == "A":
        return ARM.point(p[1], p[2])
    if kind == "L":
        return LEG.point(p[1], p[2])
    if kind == "T":
        return TRUNK.point(p[1], p[2])
    return p[1], p[2]


def densify(points, closed=True):
    """Échantillonne chaque arête dans son espace paramétrique quand ses deux extrémités y sont."""
    out = []
    n = len(points)
    for i in range(n if closed else n - 1):
        a, b = points[i], points[(i + 1) % n]
        out.append(resolve(a))
        if a[0] == b[0] and a[0] in "ALT":
            xa, ya = resolve(a)
            xb, yb = resolve(b)
            steps = max(2, int(math.hypot(xb - xa, yb - ya) / 6))
            for k in range(1, steps):
                f = k / steps
                out.append(resolve((a[0], a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f)))
    if not closed:
        out.append(resolve(points[-1]))
    return out


def smooth_path(pts, closed=True, corners=()):
    """Catmull-Rom → Bézier cubiques. Un sommet listé dans `corners` reste anguleux."""
    n = len(pts)
    if n < 3:
        if closed or n < 2:
            raise ValueError("forme trop simple")
        return f"M{pts[0][0]:.1f} {pts[0][1]:.1f} L{pts[1][0]:.1f} {pts[1][1]:.1f}"

    def P(i):
        return pts[i % n] if closed else pts[max(0, min(n - 1, i))]

    d = [f"M{pts[0][0]:.1f} {pts[0][1]:.1f}"]
    last = n if closed else n - 1
    for i in range(last):
        p0, p1, p2, p3 = P(i - 1), P(i), P(i + 1), P(i + 2)
        k1 = 0.0 if i in corners else 1 / 6
        k2 = 0.0 if (i + 1) % n in corners else 1 / 6
        c1 = (p1[0] + (p2[0] - p0[0]) * k1, p1[1] + (p2[1] - p0[1]) * k1)
        c2 = (p2[0] - (p3[0] - p1[0]) * k2, p2[1] - (p3[1] - p1[1]) * k2)
        d.append(f"C{c1[0]:.1f} {c1[1]:.1f} {c2[0]:.1f} {c2[1]:.1f} {p2[0]:.1f} {p2[1]:.1f}")
    if closed:
        d.append("Z")
    return " ".join(d)


def mirror(pts):
    return [(2 * CX - x, y) for x, y in pts]


# ── Formes ─────────────────────────────────────────────────────────────────────────────────────
# (structure, portée, couche, points). Portée : "pair" (moitié gauche reflétée) ou "mid".
# Couche : 0 zones/os, 1 muscles larges, 2 muscles superposés, 3 tendons et détails tactiles.
def head_outline():
    right = [X(220, 31), X(232, 44), X(236, 66), X(235, 92), X(230, 114), X(221, 131), X(210, 141)]
    return [X(200, 27)] + right + [X(200, 145)] + [X(400 - p[1], p[2]) for p in reversed(right)]


HAND = [A(2.04, -1.0), A(2.04, 1.0), A(2.10, 1.18), A(2.24, 1.52), A(2.42, 1.62), A(2.50, 1.45), A(2.40, 1.20), A(2.46, 1.0),
        A(2.70, 0.92), A(2.92, 0.62), A(3.02, 0.15), A(2.99, -0.30), A(2.86, -0.72), A(2.62, -1.02), A(2.36, -1.08), A(2.16, -1.04)]


def anterior_shapes():
    s = []
    add = lambda structure, scope, layer, pts: s.append((structure, scope, layer, pts))
    add("region:head", "mid", 0, head_outline())
    add("region:neck_front", "mid", 0, [X(186, 146), X(214, 146), X(210, 176), X(204, 188), X(196, 188), X(190, 176)])
    add("muscle:sternocleidomastoid", "pair", 1, [X(173, 134), X(181, 140), X(188, 160), X(196, 184), X(191, 190), X(183, 183), X(176, 158)])
    add("muscle:trapezius_upper", "pair", 1, [X(176, 156), X(180, 170), X(168, 185), X(147, 193), X(129, 199), X(136, 190), X(154, 178), X(168, 165)])
    # Épaule : le deltoïde enveloppe la tête humérale, apex sur la face latérale du bras.
    add("muscle:deltoid_anterior", "pair", 2, [A(-0.18, -0.30), A(-0.21, 0.08), A(-0.13, 0.32), A(0.05, 0.38), A(0.22, 0.42), A(0.36, 0.50), A(0.44, 0.56), A(0.36, 0.22), A(0.26, -0.10), A(0.14, -0.38), A(0.0, -0.46)])
    add("muscle:deltoid_lateral", "pair", 2, [A(-0.13, 0.32), A(-0.08, 0.75), A(0.02, 1.0), A(0.15, 1.02), A(0.30, 0.95), A(0.42, 0.80), A(0.44, 0.56), A(0.36, 0.50), A(0.22, 0.42), A(0.05, 0.38)])
    # Poitrine, flanc, abdomen
    add("muscle:pectoralis_major_clavicular", "pair", 2, [X(197, 194), X(172, 192), X(150, 195), A(-0.18, -0.30), A(0.0, -0.46), A(0.14, -0.50), A(0.18, -0.58), T(224, 0.74), T(231, 0.44), T(233, 0.03)])
    add("muscle:pectoralis_major_sternal", "pair", 2, [T(233, 0.03), T(231, 0.44), T(224, 0.74), A(0.18, -0.58), A(0.26, -0.86), T(264, 1.02), T(278, 0.92), T(291, 0.74), T(298, 0.50), T(298, 0.24), T(292, 0.03)])
    zig = [T(291, 0.74), T(300, 0.88), T(307, 0.78), T(317, 0.90), T(324, 0.80), T(334, 0.94), T(342, 1.0)]
    add("muscle:serratus_anterior", "pair", 1, [T(266, 1.0), T(278, 0.92)] + zig)
    add("muscle:rectus_abdominis", "mid", 1, [T(292, 0.0), T(296, 0.36), T(322, 0.44), T(360, 0.46), T(400, 0.44), T(440, 0.40), T(480, 0.32), T(508, 0.20), T(522, 0.0),
                                              T(508, -0.20), T(480, -0.32), T(440, -0.40), T(400, -0.44), T(360, -0.46), T(322, -0.44), T(296, -0.36)])
    add("muscle:external_oblique", "pair", 1, [T(298, 0.48), T(298, 0.60)] + zig + [T(382, 1.0), T(420, 1.0), T(444, 0.96), T(460, 0.80), T(474, 0.62), T(482, 0.40), T(440, 0.42), T(400, 0.46), T(360, 0.48), T(322, 0.46)])
    # Bras (vue de face, paume en avant)
    add("muscle:biceps_brachii", "pair", 1, [A(0.22, -0.58), A(0.26, -0.20), A(0.33, 0.12), A(0.44, 0.40), A(0.58, 0.48), A(0.72, 0.44), A(0.84, 0.25), A(0.92, 0.02), A(0.95, -0.18), A(0.90, -0.42), A(0.78, -0.62), A(0.55, -0.72), A(0.36, -0.70)])
    add("muscle:brachialis", "pair", 1, [A(0.44, 0.56), A(0.62, 0.66), A(0.84, 0.68), A(0.96, 0.45), A(0.94, 0.14), A(0.84, 0.25), A(0.72, 0.44), A(0.58, 0.48), A(0.46, 0.46)])
    add("muscle:triceps_brachii", "pair", 1, [A(0.30, 0.95), A(0.42, 0.80), A(0.44, 0.56), A(0.62, 0.66), A(0.84, 0.68), A(0.96, 0.45), A(0.98, 1.0), A(0.62, 1.0), A(0.40, 1.0)])
    add("muscle:triceps_brachii", "pair", 1, [A(0.24, -1.0), A(0.22, -0.58), A(0.36, -0.70), A(0.55, -0.72), A(0.78, -0.62), A(0.90, -0.42), A(0.95, -0.62), A(0.97, -1.0), A(0.60, -1.0)])
    add("region:elbow", "pair", 0, [A(0.97, -1.0), A(0.95, -0.62), A(0.90, -0.42), A(0.95, -0.18), A(0.92, 0.02), A(0.94, 0.14), A(0.96, 0.45), A(0.98, 1.0), A(1.10, 1.0), A(1.14, 0.50), A(1.12, 0.0), A(1.14, -0.50), A(1.10, -1.0)])
    add("muscle:brachioradialis", "pair", 1, [A(1.10, 1.0), A(1.14, 0.50), A(1.30, 0.30), A(1.55, 0.30), A(1.80, 0.40), A(1.92, 0.55), A(1.92, 1.0), A(1.60, 1.0), A(1.30, 1.0)])
    add("muscle:forearm_flexors", "pair", 1, [A(1.14, 0.50), A(1.12, 0.0), A(1.14, -0.50), A(1.10, -1.0), A(1.40, -1.0), A(1.70, -1.0), A(1.92, -1.0), A(1.92, 0.55), A(1.80, 0.40), A(1.55, 0.30), A(1.30, 0.30)])
    add("region:wrist", "pair", 0, [A(1.92, -1.0), A(1.90, 0.0), A(1.92, 1.0), A(2.04, 1.0), A(2.06, 0.0), A(2.04, -1.0)])
    add("region:hand", "pair", 0, HAND)
    # Hanche, aine, cuisse
    add("muscle:tensor_fasciae_latae", "pair", 1, [T(446, 0.96), L(-0.25, 1.0), L(0.0, 1.0), L(0.18, 0.97), L(0.26, 0.90), L(0.16, 0.74), L(0.04, 0.66), L(-0.02, 0.62), L(-0.12, 0.66), T(466, 0.80)])
    add("muscle:iliopsoas", "pair", 1, [L(-0.12, 0.66), L(-0.02, 0.62), L(-0.06, 0.45), L(0.10, 0.30), L(0.08, 0.05), L(-0.02, -0.20), T(505, 0.28), T(490, 0.45), T(474, 0.62), T(466, 0.80)])
    add("muscle:sartorius", "pair", 2, [L(-0.02, 0.62), L(0.20, 0.50), L(0.40, 0.18), L(0.58, -0.15), L(0.76, -0.50), L(0.92, -0.80), L(1.04, -0.98), L(0.96, -1.0), L(0.86, -0.92), L(0.70, -0.66), L(0.50, -0.32), L(0.30, 0.02), L(0.10, 0.30), L(-0.06, 0.45)])
    add("tissue:it_band", "pair", 3, [L(0.20, 1.0), L(0.95, 1.0), L(0.99, 0.94), L(0.92, 0.86), L(0.60, 0.86), L(0.30, 0.88), L(0.26, 0.90)])
    add("muscle:vastus_lateralis", "pair", 1, [L(0.26, 0.90), L(0.30, 0.88), L(0.60, 0.86), L(0.92, 0.86), L(0.97, 0.75), L(0.95, 0.55), L(0.88, 0.30), L(0.70, 0.42), L(0.45, 0.55), L(0.22, 0.64), L(0.16, 0.74)])
    add("muscle:rectus_femoris", "pair", 1, [L(0.16, 0.74), L(0.22, 0.64), L(0.45, 0.55), L(0.70, 0.42), L(0.88, 0.30), L(0.93, 0.18), L(0.92, 0.04), L(0.84, -0.04), L(0.70, -0.02), L(0.58, -0.15), L(0.40, 0.18), L(0.20, 0.50), L(-0.02, 0.62), L(0.04, 0.66)])
    add("muscle:vastus_medialis", "pair", 1, [L(0.58, -0.15), L(0.70, -0.02), L(0.84, -0.04), L(0.92, 0.04), L(0.96, -0.20), L(0.98, -0.55), L(1.02, -0.85), L(0.92, -0.80), L(0.76, -0.50)])
    add("muscle:adductors", "pair", 1, [L(-0.02, -0.20), L(0.08, 0.05), L(0.10, 0.30), L(0.30, 0.02), L(0.50, -0.32), L(0.70, -0.66), L(0.86, -0.92), L(0.96, -1.0), L(0.60, -1.0), L(0.25, -1.0), L(0.02, -0.98)])
    # Genou, jambe, pied
    add("region:knee_front", "pair", 0, [L(0.95, 1.0), L(0.99, 0.94), L(0.92, 0.86), L(0.97, 0.75), L(0.95, 0.55), L(0.88, 0.30), L(0.93, 0.18), L(0.92, 0.04), L(0.96, -0.20), L(0.98, -0.55), L(1.02, -0.85), L(1.04, -0.98), L(1.16, -0.95), L(1.20, -0.40), L(1.18, 0.0), L(1.20, 0.40), L(1.18, 0.95), L(1.10, 1.0)])
    add("tissue:patellar_tendon", "pair", 3, [L(1.09, 0.30), L(1.09, -0.12), L(1.19, -0.10), L(1.19, 0.26)])
    add("muscle:tibialis_anterior", "pair", 1, [L(1.20, 0.40), L(1.18, 0.0), L(1.45, -0.02), L(1.70, 0.02), L(1.92, 0.10), L(2.0, 0.20), L(1.95, 0.45), L(1.70, 0.55), L(1.45, 0.58)])
    add("muscle:fibularis", "pair", 1, [L(1.18, 0.95), L(1.20, 0.40), L(1.45, 0.58), L(1.70, 0.55), L(1.95, 0.45), L(2.0, 1.0), L(1.60, 1.0), L(1.30, 1.0)])
    add("tissue:tibia_border", "pair", 3, [L(1.18, 0.0), L(1.20, -0.40), L(1.45, -0.42), L(1.70, -0.35), L(1.92, -0.15), L(1.92, 0.10), L(1.70, 0.02), L(1.45, -0.02)])
    add("muscle:gastrocnemius_medial", "pair", 1, [L(1.20, -0.40), L(1.16, -0.95), L(1.30, -1.0), L(1.45, -1.0), L(1.60, -0.85), L(1.55, -0.60), L(1.45, -0.42)])
    add("muscle:soleus", "pair", 1, [L(1.45, -0.42), L(1.55, -0.60), L(1.60, -0.85), L(1.75, -1.0), L(1.90, -0.80), L(1.92, -0.15), L(1.70, -0.35)])
    add("region:ankle", "pair", 0, [L(1.92, -0.15), L(1.90, -0.80), L(1.95, -1.0), L(2.10, -1.0), L(2.12, 0.0), L(2.10, 1.0), L(2.0, 1.0), L(1.95, 0.45), L(2.0, 0.20), L(1.92, 0.10)])
    add("region:foot", "pair", 0, [L(2.10, -1.0), L(2.12, 0.0), L(2.10, 1.0), L(2.30, 1.10), L(2.50, 1.05), L(2.62, 0.70), L(2.66, 0.10), L(2.62, -0.50), L(2.48, -0.95), L(2.30, -1.10)])
    return s


def anterior_details():
    d = []
    add = lambda scope, pts: d.append((scope, pts))
    add("pair", [X(197, 194), X(172, 191), X(150, 194), X(131, 199)])  # clavicule
    add("mid", [X(200, 236), X(200, 292)])  # sternum
    add("mid", [X(200, 300), X(200, 512)])  # ligne blanche
    for y in (334, 368, 402):
        add("pair", [T(y + 2, 0.42), T(y - 3, 0.22), T(y, 0.02)])  # intersections tendineuses
    add("mid", [X(196, 410), X(200, 406), X(204, 410), X(200, 415), X(196, 410)])  # nombril
    add("pair", [L(0.96, 0.32), L(0.94, 0.04), L(1.0, -0.22), L(1.08, -0.18), L(1.10, 0.10), L(1.06, 0.34), L(0.96, 0.32)])  # rotule
    for u in (0.55, 0.15, -0.30):
        add("pair", [A(2.62, u), A(2.92, u * 0.9)])  # doigts
    add("pair", [A(2.12, 0.95), A(2.36, 1.06)])  # pli du pouce
    for u in (0.55, 0.15, -0.25, -0.60):
        add("pair", [L(2.50, u), L(2.64, u)])  # orteils
    add("pair", [A(1.20, -0.20), A(1.55, -0.30), A(1.88, -0.25)])  # fléchisseurs superficiels
    return d


def posterior_shapes():
    s = []
    add = lambda structure, scope, layer, pts: s.append((structure, scope, layer, pts))
    add("region:head", "mid", 0, head_outline())
    add("muscle:neck_extensors", "pair", 1, [X(199, 148), X(199, 184), X(188, 182), X(181, 164), X(180, 149)])
    add("muscle:trapezius_upper", "pair", 1, [X(180, 149), X(181, 164), X(188, 182), X(199, 184), X(199, 204), X(176, 204), X(152, 203), X(128, 201), X(134, 191), X(156, 180), X(170, 165)])
    add("muscle:trapezius_middle", "pair", 1, [X(199, 204), X(199, 262), X(184, 256), X(168, 236), X(152, 214), X(152, 203), X(176, 204)])
    add("muscle:trapezius_lower", "pair", 1, [X(199, 262), X(199, 330), X(192, 316), X(180, 284), X(170, 252), X(184, 256)])
    add("muscle:deltoid_posterior", "pair", 2, [A(-0.18, -0.30), A(-0.21, 0.08), A(-0.13, 0.32), A(0.05, 0.38), A(0.22, 0.42), A(0.36, 0.50), A(0.44, 0.56), A(0.36, 0.22), A(0.26, -0.10), A(0.14, -0.38), A(0.0, -0.46)])
    add("muscle:deltoid_lateral", "pair", 2, [A(-0.13, 0.32), A(-0.08, 0.75), A(0.02, 1.0), A(0.15, 1.02), A(0.30, 0.95), A(0.42, 0.80), A(0.44, 0.56), A(0.36, 0.50), A(0.22, 0.42), A(0.05, 0.38)])
    add("muscle:infraspinatus", "pair", 1, [X(152, 214), X(168, 236), X(170, 252), X(162, 268), X(148, 272), A(0.20, -0.70), A(0.10, -0.46), A(0.0, -0.46), A(-0.18, -0.30), X(150, 203)])
    add("muscle:teres_major", "pair", 1, [X(148, 272), X(162, 268), X(160, 284), X(150, 290), A(0.30, -0.95), A(0.20, -0.70)])
    add("muscle:latissimus_dorsi", "pair", 1, [X(150, 290), X(160, 284), X(162, 268), X(170, 252), X(180, 284), X(192, 316), X(199, 330), X(199, 380), T(410, 0.50), T(430, 0.72), T(420, 0.98), T(380, 1.0), T(330, 1.0), T(290, 1.0), T(266, 1.04), A(0.30, -0.95)])
    add("muscle:erector_spinae", "pair", 1, [X(199, 380), X(199, 490), T(488, 0.30), T(470, 0.40), T(440, 0.44), T(410, 0.50)])
    add("muscle:external_oblique", "pair", 1, [T(410, 0.50), T(440, 0.44), T(460, 0.62), T(456, 0.98), T(420, 0.98), T(430, 0.72)])
    add("muscle:triceps_brachii", "pair", 1, [A(0.26, -1.0), A(0.20, -0.70), A(0.14, -0.38), A(0.26, -0.10), A(0.36, 0.22), A(0.44, 0.56), A(0.42, 0.80), A(0.30, 0.95), A(0.50, 1.0), A(0.95, 1.0), A(0.97, 0.50), A(0.95, 0.0), A(0.97, -0.50), A(0.97, -1.0), A(0.60, -1.0)])
    add("region:elbow_back", "pair", 0, [A(0.97, -1.0), A(0.97, -0.50), A(0.95, 0.0), A(0.97, 0.50), A(0.95, 1.0), A(1.12, 1.0), A(1.14, 0.0), A(1.12, -1.0)])
    add("muscle:forearm_extensors", "pair", 1, [A(1.12, -1.0), A(1.14, 0.0), A(1.12, 1.0), A(1.60, 1.0), A(1.92, 1.0), A(1.92, -1.0), A(1.60, -1.0)])
    add("region:wrist", "pair", 0, [A(1.92, -1.0), A(1.90, 0.0), A(1.92, 1.0), A(2.04, 1.0), A(2.06, 0.0), A(2.04, -1.0)])
    add("region:hand", "pair", 0, HAND)
    add("muscle:gluteus_medius", "pair", 1, [T(460, 0.62), T(456, 0.98), L(-0.22, 1.0), L(-0.08, 0.92), T(490, 0.70), T(480, 0.52), T(470, 0.40), T(440, 0.44)])
    add("muscle:gluteus_maximus", "pair", 2, [X(199, 490), X(199, 540), L(0.05, -0.85), L(0.22, -0.55), L(0.27, -0.10), L(0.24, 0.35), L(0.14, 0.75), L(0.0, 0.98), L(-0.10, 0.92), T(492, 0.72), T(480, 0.52), T(470, 0.40), T(488, 0.30)])
    add("muscle:vastus_lateralis", "pair", 1, [L(0.0, 0.98), L(0.10, 1.0), L(0.55, 1.0), L(0.88, 1.0), L(0.92, 0.92), L(0.60, 0.84), L(0.30, 0.84), L(0.14, 0.75)])
    add("muscle:biceps_femoris", "pair", 1, [L(0.14, 0.75), L(0.30, 0.84), L(0.60, 0.84), L(0.92, 0.92), L(1.02, 0.72), L(0.98, 0.42), L(0.84, 0.25), L(0.62, 0.22), L(0.40, 0.28), L(0.24, 0.35)])
    add("muscle:medial_hamstrings", "pair", 1, [L(0.24, 0.35), L(0.40, 0.28), L(0.62, 0.22), L(0.84, 0.25), L(0.94, 0.05), L(1.0, -0.40), L(0.95, -0.68), L(0.75, -0.70), L(0.50, -0.62), L(0.35, -0.50), L(0.22, -0.55), L(0.27, -0.10)])
    add("muscle:adductors", "pair", 1, [L(0.05, -0.85), L(0.22, -0.55), L(0.35, -0.50), L(0.50, -0.62), L(0.75, -0.70), L(0.95, -0.68), L(0.96, -1.0), L(0.60, -1.0), L(0.25, -1.0), L(0.04, -1.0)])
    add("region:knee_back", "pair", 0, [L(0.96, -1.0), L(0.95, -0.68), L(1.0, -0.40), L(0.94, 0.05), L(0.98, 0.42), L(1.02, 0.72), L(0.92, 0.92), L(0.88, 1.0), L(1.12, 1.0), L(1.14, 0.0), L(1.12, -1.0)])
    add("muscle:gastrocnemius_lateral", "pair", 1, [L(1.12, 0.04), L(1.12, 1.0), L(1.30, 1.04), L(1.48, 0.85), L(1.58, 0.45), L(1.60, 0.12), L(1.40, 0.06)])
    add("muscle:gastrocnemius_medial", "pair", 1, [L(1.12, -1.0), L(1.12, 0.04), L(1.40, 0.06), L(1.60, 0.12), L(1.66, -0.25), L(1.58, -0.80), L(1.38, -1.04)])
    add("muscle:fibularis", "pair", 1, [L(1.30, 1.04), L(1.62, 1.0), L(1.62, 0.95), L(1.48, 0.85)])
    add("muscle:soleus", "pair", 1, [L(1.58, -0.80), L(1.66, -0.25), L(1.60, 0.12), L(1.58, 0.45), L(1.48, 0.85), L(1.62, 0.95), L(1.78, 0.70), L(1.86, 0.35), L(1.88, -0.35), L(1.78, -0.80), L(1.64, -1.0)])
    add("tissue:achilles_tendon", "pair", 3, [L(1.86, 0.35), L(1.88, -0.35), L(1.98, -0.30), L(2.08, -0.28), L(2.08, 0.28), L(1.98, 0.30)])
    add("region:ankle", "pair", 0, [L(1.78, -0.80), L(1.88, -0.35), L(1.98, -0.30), L(2.08, -0.28), L(2.08, -1.0), L(1.90, -1.0), L(1.64, -1.0)])
    add("region:ankle", "pair", 0, [L(1.62, 0.95), L(1.62, 1.0), L(2.08, 1.0), L(2.08, 0.28), L(1.98, 0.30), L(1.86, 0.35), L(1.78, 0.70)])
    add("region:heel", "pair", 0, [L(2.08, -1.0), L(2.08, 1.0), L(2.25, 1.05), L(2.40, 0.70), L(2.44, 0.0), L(2.40, -0.70), L(2.25, -1.05)])
    return s


def posterior_details():
    d = []
    add = lambda scope, pts: d.append((scope, pts))
    add("mid", [X(200, 186), X(200, 488)])  # sillon des épineuses
    add("mid", [X(200, 494), X(200, 534)])  # pli interfessier
    add("pair", [X(186, 214), X(182, 240), X(176, 268), X(166, 286)])  # bord médial de l'omoplate
    add("pair", [X(184, 222), X(164, 214), X(140, 206)])  # épine de l'omoplate
    add("pair", [L(1.04, -0.80), L(1.02, -0.30), L(1.04, 0.20), L(1.02, 0.70)])  # pli du creux poplité
    add("pair", [A(0.66, -0.30), A(0.76, 0.0), A(0.66, 0.35)])  # tendon du triceps
    add("pair", [A(0.30, -0.55), A(0.50, -0.30), A(0.66, -0.30)])  # chef long / chef latéral du triceps
    add("pair", [A(1.18, 0.55), A(1.50, 0.45), A(1.86, 0.40)])  # extenseurs du poignet / des doigts
    add("pair", [X(166, 286), X(150, 300), X(140, 330)])  # bord du grand dorsal
    for u in (0.55, 0.15, -0.30):
        add("pair", [A(2.62, u), A(2.92, u * 0.9)])
    return d


def build_view(shapes, details, screen_left_side, screen_right_side):
    out, polys = [], []
    for structure, scope, layer, pts in shapes:
        dense = densify(pts)
        halves = [(dense, screen_left_side), (mirror(dense), screen_right_side)] if scope == "pair" else [(dense, "M")]
        for points, side in halves:
            poly = Polygon(points).buffer(0)
            polys.append(poly)
            out.append({"structure": structure, "side": side, "layer": layer, "d": smooth_path(points), "area": round(poly.area, 1)})
    # Silhouette : union légèrement dilatée puis érodée, pour fermer les jointures entre formes.
    # Les trous éventuels (entre deux membres qui se touchent) sont gardés : règle de remplissage evenodd.
    body = unary_union([p.buffer(1.6, join_style=1) for p in polys]).buffer(-1.0, join_style=1)
    body = max(body.geoms, key=lambda g: g.area) if body.geom_type == "MultiPolygon" else body
    rings = [list(r.simplify(0.6).coords)[:-1] for r in [body.exterior, *body.interiors] if r.length > 20]
    out.sort(key=lambda s: (s["layer"], -s["area"]))
    for s in out:
        s.pop("area")
    lines = []
    for scope, pts in details:
        dense = densify(pts, closed=False)
        halves = [dense, mirror(dense)] if scope == "pair" else [dense]
        lines += [smooth_path(h, closed=False) for h in halves]
    return {"silhouette": " ".join(smooth_path(r) for r in rings), "silhouetteFillRule": "evenodd", "shapes": out, "details": lines}


def figure():
    return {
        "schema": 1,
        "version": VERSION,
        "provenance": "Création originale Programme Sport — tools/v2/anatomy/figure_source.py",
        "viewBox": [0, 0, W, H],
        "views": {
            "anterior": build_view(anterior_shapes(), anterior_details(), "R", "L"),
            "posterior": build_view(posterior_shapes(), posterior_details(), "L", "R"),
        },
    }


PALETTES = {
    "dark": dict(bg0="#141a2e", bg1="#090c16", body0="#3b4565", body1="#262d45", muscle0="#56628a", muscle1="#3c4668",
                 region="#323a57", line="#8e9bc4", primary="#ff8a5c", secondary="#ffc46b", stabilizer="#8fb4ff", selected="#7ee0c3"),
    "light": dict(bg0="#f6f3ff", bg1="#e9eefc", body0="#e6e9f5", body1="#d3d8ea", muscle0="#f4f5fb", muscle1="#dfe3f1",
                  region="#e3e7f3", line="#9aa3c2", primary="#ff6b3d", secondary="#ffb547", stabilizer="#6d8fe0", selected="#2bb594"),
}


def preview_svg(data, highlights=None, theme="dark", width=600):
    """Aperçu : rendu PROPOSÉ (jetons à remplacer par ceux de Work), jamais une capture produit."""
    highlights = highlights or {}
    pal = PALETTES[theme]
    parts = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W:.0f} {H:.0f}" width="{width}" height="{int(width * H / W)}">',
             "<defs>",
             f'<radialGradient id="bg" cx="50%" cy="35%" r="75%"><stop offset="0" stop-color="{pal["bg0"]}"/><stop offset="1" stop-color="{pal["bg1"]}"/></radialGradient>',
             f'<linearGradient id="body" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="{pal["body0"]}"/><stop offset="1" stop-color="{pal["body1"]}"/></linearGradient>',
             f'<linearGradient id="muscle" x1="0" y1="0" x2="0.4" y2="1"><stop offset="0" stop-color="{pal["muscle0"]}"/><stop offset="1" stop-color="{pal["muscle1"]}"/></linearGradient>',
             '<filter id="glow" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="6"/></filter>',
             "</defs>",
             '<rect width="100%" height="100%" fill="url(#bg)"/>',
             f'<path d="{data["silhouette"]}" fill-rule="evenodd" fill="{pal["body0"]}" opacity="0.35" filter="url(#glow)"/>',
             f'<path d="{data["silhouette"]}" fill-rule="evenodd" fill="url(#body)"/>']
    for s in data["shapes"]:
        role = highlights.get(s["structure"])
        kind = s["structure"].split(":")[0]
        fill = pal[role] if role else ("url(#muscle)" if kind in ("muscle", "tissue") else pal["region"])
        parts.append(f'<path d="{s["d"]}" fill="{fill}" stroke="{pal["bg1"]}" stroke-opacity="0.55" stroke-width="1.1" stroke-linejoin="round"><title>{s["structure"]}@{s["side"]}</title></path>')
    for d in data.get("details", []):
        parts.append(f'<path d="{d}" fill="none" stroke="{pal["line"]}" stroke-opacity="0.45" stroke-width="0.9" stroke-linecap="round"/>')
    parts.append("</svg>")
    return "\n".join(parts)


def preview(fig, directory: pathlib.Path):
    directory.mkdir(parents=True, exist_ok=True)
    for view, data in fig["views"].items():
        for theme in ("dark", "light"):
            (directory / f"figure-{view}-{theme}.svg").write_text(preview_svg(data, theme=theme))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--check", action="store_true", help="échoue si le JSON committé n'est pas celui que produit ce script")
    parser.add_argument("--preview", type=pathlib.Path)
    args = parser.parse_args()
    fig = figure()
    text = json.dumps(fig, ensure_ascii=False, indent=1) + "\n"
    if args.check:
        current = OUTPUT.read_text() if OUTPUT.exists() else ""
        if current != text:
            print("figure-v2.json n'est pas à jour : relancer tools/v2/anatomy/figure_source.py")
            return 1
        print("figure-v2.json à jour")
        return 0
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(text)
    if args.preview:
        preview(fig, args.preview)
    print(f"{OUTPUT.relative_to(ROOT)} : {sum(len(v['shapes']) for v in fig['views'].values())} formes, {len(text)} octets")
    return 0


if __name__ == "__main__":
    sys.exit(main())
