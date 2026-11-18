# kb_deadlift

**Guide animé — Soulevé de terre avec kettlebell.** Statut : *fait* (lot L-CL-60, candidat).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/kb_deadlift.json`
- **Cinématique** : `Lcl60GuideMotions.KbDeadlift` / `rig3d.Lcl60Motions3D.KbDeadlift3D`
- **Planches** : `kb_deadlift-clair.png`, `kb_deadlift-sombre.png`, `kb_deadlift-vignette.png`

## Source

- **American Council on Exercise — *Deadlift*** — https://www.acefitness.org/resources/everyone/exercise-library/6/deadlift/ — « Sit back into the hips slightly while keeping a straight back so that the chest is lifted upward », « push the hips forward to move to standing position », « Finish standing in a tall position with the shoulders pulled back and the legs straight ».
- **Fidélité au catalogue** — `content/src/main/resources/base-fr.json` (`kb_deadlift.technique`) — le kettlebell pend devant, le buste part de la hanche, la charge reste collée aux jambes.

## Matériel

Un kettlebell. Aucun banc, aucun disque.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Installation** | Debout, kettlebell devant des cuisses, buste droit. | épaule à **1425 mm** du sol ; bassin à **923 mm** ; cheville à **119 mm** ; buste à **-90°** ; bras à 179,7° (tendus) |
| **0,45 — Descente** | La hanche part en arrière, le buste s'incline, la charge descend. | épaule à **1248 mm** ; bassin à **844 mm** ; buste à **-53,2°** ; bras toujours à 179,7° |
| **0,75 — Bas** | Charnière de hanche : le dos est aligné, la charge au ras des jambes. | épaule à **1158 mm** ; bassin à **820 mm** ; buste à **-41,9°** ; cheville à **119 mm** |
| **1,00 — Remontée** | On pousse le sol, on revient debout, les épaules basses. | épaule à **1425 mm** ; bassin à **923 mm** ; buste à **-90°** |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | c'est une charnière de hanche, pas un accroupissement : le bassin ne descend que de 103 mm pendant que le buste s'incline de 48° ; les bras restent tendus (179,7°) |
| Le mouvement progresse | 4 images : le buste passe de -90° à -41,9° puis revient ; la charge reste à 637,9 mm des jambes |
| Matériel | le kettlebell est dessiné (la boule bleue), rien d'autre dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le dos reste neutre » → 41,3° ; « la charge reste collée aux jambes » → 637,9 mm ; « le bassin recule » → 833,8 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le dos s'arrondit pendant la descente — déplacement maximal de **404,2** unités.
- `HIPS_SHOOT_UP` : le bassin part en avant au lieu de reculer — déplacement maximal de **547,3** unités.
- `BAR_AWAY_FROM_LEGS` : la charge s'écarte des jambes — déplacement maximal de **114,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> kb_deadlift`