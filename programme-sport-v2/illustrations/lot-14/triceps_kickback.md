# triceps_kickback

**Guide animé — Extension triceps buste incliné.** Statut : *fait* (lot L-CL-59).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/triceps_kickback.json`
- **Cinématique** : `Lcl59GuideMotions.TricepsKickback` / `rig3d.Lcl59Motions3D.TricepsKickback3D`
- **Planches** : `triceps_kickback-clair.png`, `triceps_kickback-sombre.png`, `triceps_kickback-vignette.png`

## Source

- **American Council on Exercise — *Triceps Kickback*** — https://www.acefitness.org/resources/everyone/exercise-library/58/triceps-kickback/ — « lean forward and place one hand on a stable surface, supporting your upper body », « keeping your upper arm parallel to your torso, extend your elbow to straighten your arm behind you », « squeeze your triceps to lift the weight, then lower it under control ».
- **ACE — *How to Do a Triceps Kickback*** — https://www.acefitness.org/resources/everyone/blog/5474/triceps-kickbacks/ — « keep your elbows pinned to your sides and only move your forearms ».

## Matériel

Un haltère léger, un banc stable.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Main en appui sur le banc, bras chargé le long du tronc, coude fléchi. | coude à **212,9 mm** du sol (120..700) ; épaule à **548,0 mm** (400..800) ; buste à **45,4°** de la verticale (20..80) |
| **0,50 — Extension** | Seul l'avant-bras s'allonge derrière, le bras ne bouge pas. | coude à 213 mm ; épaule à 548 mm — elle ne monte pas ; buste toujours à 45,4° |
| **1,00 — Retour** | L'avant-bras revient lentement. | coude à 213 mm ; épaule à 548 mm |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | buste incliné, une main en appui sur le banc, le bras chargé le long du tronc, seul l'avant-bras s'allonge derrière |
| Le mouvement progresse | 4 images : le coude passe de 103,3° à 117,4° puis revient, l'épaule ne bouge pas (548 mm) |
| Matériel | haltère, banc et sol dans le cadre, aucun objet inventé ; le banc reste dans le cadre (`extraBounds`) |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « seul l'avant-bras bouge » → coude à 212,9 mm ; « l'épaule ne monte pas » → 548,0 mm ; « le buste ne tourne pas » → 45,4° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HIPS_SHOOT_UP` : l'épaule se soulève avec la charge — déplacement maximal de **356,4** unités.
- `TORSO_COLLAPSE` : le buste pivote pendant l'extension — déplacement maximal de **172,2** unités.
- `LOCKOUT_HYPEREXTENSION` : le coude se verrouille en fin de retour — déplacement maximal de **50,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> triceps_kickback`
