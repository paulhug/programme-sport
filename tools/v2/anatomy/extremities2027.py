"""Mains et pieds de l'atlas 2027 (création originale Programme Sport).

Construits à partir de volumes simples plutôt que d'un contour tracé à la main : paume et éminences
thénar / hypothénar, quatre doigts effilés légèrement écartés, pouce en trois segments ; pied vu de
face (malléoles, cou-de-pied, avant-pied, cinq orteils) et vu de dos (talon, tendon d'Achille,
malléoles, avant-pied qui déborde du talon). Les volumes se fondent par une fermeture
morphologique : les doigts se séparent vers les pointes et se rejoignent à la commissure.

Moitié GAUCHE de l'écran (main droite de face, main gauche de dos : même silhouette, paume ou dos
visible ; le pouce est latéral, donc à gauche de l'écran dans les deux vues). Proportions pour
1,80 m (≈ 1,9 mm par unité) : main ≈ 19 cm, pied vu de face raccourci par la perspective.
"""
from __future__ import annotations

import math

from shapely import affinity
from shapely.geometry import Point, Polygon
from shapely.ops import unary_union

# ── Main ────────────────────────────────────────────────────────────────────────────────────────
# Repère : origine au milieu du poignet, u le long de la main (vers les doigts), v vers l'auriculaire.
WRIST = (88.5, 501.0)
_AXIS = (math.cos(math.radians(94.0)), math.sin(math.radians(94.0)))
_SIDE = (_AXIS[1], -_AXIS[0])


def _hand(u, v):
    return (WRIST[0] + _AXIS[0] * u + _SIDE[0] * v, WRIST[1] + _AXIS[1] * u + _SIDE[1] * v)


def _capsule(a, b, ra, rb):
    """Volume effilé entre deux cercles (phalange, métacarpien, orteil)."""
    return unary_union([Point(a).buffer(ra, quad_segs=12), Point(b).buffer(rb, quad_segs=12)]).convex_hull


def _ellipse(c, rx, ry, angle=0.0):
    g = affinity.scale(Point(c).buffer(1.0, quad_segs=16), rx, ry)
    return affinity.rotate(g, angle, origin=c) if angle else g


def _blend(parts, r=1.2):
    """Union puis fermeture : commissures et raccords arrondis, sans combler les écarts réels."""
    return unary_union(parts).buffer(r, quad_segs=8).buffer(-r, quad_segs=8)


# Doigts : base (u, v), angle d'écartement (degrés, vers l'auriculaire), longueur, rayons base / pointe.
FINGERS = {
    "index": ((54.0, -11.5), -4.5, 37.5, 4.2, 3.5),
    "middle": ((57.0, -3.8), -0.5, 42.0, 4.4, 3.7),
    "ring": ((55.5, 4.0), 3.5, 39.0, 4.2, 3.5),
    "little": ((51.0, 11.0), 8.5, 30.0, 3.6, 3.0),
}
# Pouce : carpo-métacarpienne, métacarpo-phalangienne, interphalangienne, pointe (u, v, rayon).
THUMB = [(17.0, -12.5, 7.4), (32.5, -20.0, 6.6), (45.0, -24.0, 5.7), (57.0, -26.0, 4.6)]


def _finger_line(name, s):
    (u0, v0), ang, ln, _, _ = FINGERS[name]
    a = math.radians(ang)
    return (u0 + math.cos(a) * ln * s, v0 + math.sin(a) * ln * s)


def _finger_radius(name, s):
    _, _, _, r0, r1 = FINGERS[name]
    return r0 + (r1 - r0) * s


def hand_geom():
    palm = Polygon([_hand(u, v) for u, v in [
        (-6, -10), (-6, 10), (0, 11.5), (8, 13.5), (16, 15.5), (26, 17), (38, 17.2), (47, 16.2), (52, 14.5), (54, 9),
        (57, 2), (58, -5), (57, -12), (54, -15.5), (46, -17), (38, -17), (30, -16), (20, -14.5), (10, -13), (0, -11.5)]])
    # Éminence thénar : naît au poignet (bord radial continu avec l'avant-bras) et porte le pouce.
    thenar = _ellipse(_hand(25, -11.5), 17, 7.5, angle=math.degrees(math.atan2(_AXIS[1], _AXIS[0])) - 16)
    hypothenar = _ellipse(_hand(30, 11.5), 19, 6, angle=math.degrees(math.atan2(_AXIS[1], _AXIS[0])))
    parts = [palm, thenar, hypothenar]
    for name in FINGERS:
        parts.append(_capsule(_hand(*_finger_line(name, 0)), _hand(*_finger_line(name, 1)),
                              _finger_radius(name, 0), _finger_radius(name, 1)))
    for (ua, va, ra), (ub, vb, rb) in zip(THUMB, THUMB[1:]):
        parts.append(_capsule(_hand(ua, va), _hand(ub, vb), ra, rb))
    return _blend(parts)


def _cross(name, s, k=0.62, du=0.0):
    """Petit trait transversal sur un doigt (pli de flexion, jointure)."""
    (u, v) = _finger_line(name, s)
    r = _finger_radius(name, s) * k
    _, ang, _, _, _ = FINGERS[name]
    a = math.radians(ang)
    n = (-math.sin(a), math.cos(a))
    return [_hand(u + du - n[0] * r, v - n[1] * r), _hand(u + du * 1.6, v), _hand(u + du + n[0] * r, v + n[1] * r)]


def _webs(geom):
    """Séparations entre doigts voisins : de la commissure jusqu'à l'endroit où le fond apparaît."""
    names = list(FINGERS)
    lines = []
    for a, b in zip(names, names[1:]):
        pts = []
        for i in range(0, 60):
            s = 0.08 + i * 0.012
            pa, pb = _finger_line(a, s), _finger_line(b, s)
            mid = ((pa[0] + pb[0]) / 2, (pa[1] + pb[1]) / 2)
            p = _hand(*mid)
            if not geom.contains(Point(p)):
                break
            pts.append(p)
        if len(pts) >= 2:
            lines.append(pts)
    return lines


def hand_details(geom, palm_side):
    out = _webs(geom)
    if palm_side:
        # Plis de la paume (thénar, proximal, distal) et plis de flexion des doigts et du pouce.
        out += [[_hand(u, v) for u, v in line] for line in (
            [(39, -16), (33, -9), (24, -5), (14, -3.5), (6, -3)],
            [(39.5, -15.5), (38, -8), (36.5, -1), (36, 4.5)],
            [(47, 15.5), (45.5, 8), (47, 0.5), (51, -6)],
        )]
        for name in FINGERS:
            out += [_cross(name, s) for s in (0.42, 0.72)]
        out.append([_hand(42.5, -29), _hand(45.5, -26), _hand(48, -22.5)])
    else:
        # Tendons extenseurs vers chaque doigt, jointures (plis au-dessus des articulations), ongles.
        for name, v0 in zip(FINGERS, (-4.5, -1.5, 1.5, 4.5)):
            base = _finger_line(name, 0)
            out.append([_hand(5, v0), _hand(28, (v0 + base[1]) / 2 - 0.5), _hand(base[0] - 2, base[1])])
            out.append(_cross(name, 0.46, 0.5, -1.2))
            (u, v) = _finger_line(name, 1)
            r = _finger_radius(name, 1) * 0.66
            out.append([_hand(u + 1.5, v - r), _hand(u - 4.5, v - r), _hand(u - 6.5, v), _hand(u - 4.5, v + r), _hand(u + 1.5, v + r)])
        out.append([_hand(50, -31), _hand(55, -30.8), _hand(58.5, -29.5)])
    return out


# ── Pied, vue de face (pied droit, moitié gauche de l'écran : gros orteil vers l'axe du corps) ───
TOES = [  # base, pointe, rayons : gros orteil (médial, à droite) → cinquième (latéral, à gauche)
    ((181.0, 955.0), (182.5, 970.0), 6.8, 5.6),
    ((171.0, 957.0), (171.0, 973.5), 3.9, 3.4),
    ((164.5, 957.0), (164.0, 972.5), 3.6, 3.1),
    ((158.5, 956.0), (157.5, 971.0), 3.4, 2.9),
    ((152.5, 954.0), (151.0, 968.5), 3.1, 2.7),
]


def foot_front_geom():
    # Le cou-de-pied part de la largeur de la cheville et s'évase jusqu'à l'avant-pied.
    instep = Polygon([(155, 896), (177, 896), (179.5, 906), (183, 918), (186.5, 932), (189, 946), (189.5, 952), (186, 958),
                      (150, 958), (145.5, 950), (146, 940), (147.5, 930), (150, 918), (153.5, 906)])
    ball = Polygon([(147, 946), (189, 946), (190, 957), (186, 962), (150, 962), (146, 956)])
    toes = [_capsule(a, b, ra, rb) for a, b, ra, rb in TOES]
    return _blend([instep, ball, *toes])


def foot_front_details():
    out = []
    for (a0, a1, _, _), (b0, b1, _, _) in zip(TOES, TOES[1:]):
        x0, x1 = (a0[0] + b0[0]) / 2, (a1[0] + b1[0]) / 2
        y0 = max(a0[1], b0[1]) + 4
        y1 = min(a1[1], b1[1]) + 1.5
        out.append([(x0, y0), ((x0 + x1) / 2, (y0 + y1) / 2), (x1, y1)])
    # Malléoles (externe plus basse), ongles (gros orteil, deuxième), tendons extenseurs, jambier antérieur.
    out += [[(156.5, 905), (154.6, 909.5), (154.8, 915), (157, 918.5)], [(176, 900), (177.9, 904.5), (177.8, 909.5), (175.8, 913)]]
    out.append([(179.5, 971.5), (179.2, 967), (182.3, 965), (185.5, 967), (185.3, 971.5)])
    out.append([(169.4, 974), (169.3, 970.8), (171, 969.6), (172.7, 970.8), (172.6, 974)])
    out += [[(170, 916), (174, 934), (179, 950)], [(166, 917), (164.5, 934), (163, 950)], [(163, 917), (157.5, 933), (153, 948)],
            [(172.5, 903), (176.5, 914), (178.5, 922)]]
    return out


# ── Pied, vue de dos (pied gauche, moitié gauche de l'écran : malléole externe à gauche, plus basse) ─
def foot_back_geom():
    # Tendon d'Achille (plus étroit que le talon), malléoles, talon arrondi, avant-pied qui déborde.
    # Vu de dos, le talon est un bulbe bas : la cheville se resserre sur le tendon puis s'élargit.
    neck = Polygon([(154, 896), (178.5, 896), (177, 914), (175.5, 927), (176.5, 940), (155.5, 940), (156.5, 927), (155, 914)])
    heel = _ellipse((166.0, 952.0), 16.0, 17.0)
    forefoot = _ellipse((165.0, 961.0), 21.0, 7.0)
    return _blend([neck, heel, forefoot], 1.6)


def foot_back_details():
    return [
        # Contour du talon devant l'avant-pied qui déborde, coussinet, insertion du tendon d'Achille.
        [(150.5, 954), (152, 960), (155.5, 965.5), (160, 968.5)],
        [(181.5, 954), (180, 960), (176.5, 965.5), (172, 968.5)],
        [(161, 917), (160.5, 928), (158.5, 940)], [(171, 917), (171.5, 928), (173.5, 940)],
        # Malléoles : externe (à gauche, plus basse), interne.
        [(157, 906), (155.2, 910.5), (155.4, 916), (157.6, 919.5)], [(175.5, 901), (177.4, 905.5), (177.2, 910.5), (175.2, 914)],
    ]
