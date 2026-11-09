# wall_slide

**Guide animé — Glissement des bras au mur.** Statut : *fait* (lot L-CL-52).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/wall_slide.json`
- **Cinématique** : `Lcl52GuideMotions` / `rig3d.Lcl52Motions3D`
- **Planches** : `wall_slide-clair.png`, `wall_slide-sombre.png`, `wall_slide-vignette.png`

## Source

- **American Council on Exercise — *Five Ways to Improve Posture and Mobility at the Office* (acefitness.org)** — « pressing your back and head flat against a wall », « place the arms against the wall at a 90-degree angle », « actively slide the arms directly up the wall without shrugging ».
- **American Council on Exercise — *ACEGuide for Exercise & Wellness*** — amplitude confortable, sans creuser les lombaires ; on arrête avant de cambrer.

## Matériel

Un mur dégagé sur au moins deux mètres de haut. Des pieds à une longueur de bras du mur.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Bas** | Dos au mur, avant-bras au mur, coudes pliés à 90°. | coudes à 1215,5 mm du sol (1000..1900) ; tronc à 0,4° de la verticale (0..15) |
| **0,60 — Montée** | Les mains remontent le long du mur, coudes fixes. | mains à 1454,5 mm du sol (700..1700) |
| **0,75 — Haut** | Les bras sont presque tendus, épaules basses. | amplitude maximale |
| **1,00 — Descente** | Les mains redescendent aussi lentement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le dos reste contre le mur, la tête ne se penche pas en avant |
| Le mouvement progresse | 4 images : les mains montent le long du mur puis redescendent |
| Matériel | le mur est dessiné derrière le dos, entièrement dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « dos neutre » → 0,4° ; « mains qui montent » → 1454,5 mm ; « coudes fixes » → 1215,5 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste s'arche pour atteindre le haut — déplacement maximal de **109.0** unités.
- `HEAD_LIFTED` : les épaules haussent : le trapèze prend le relais — déplacement maximal de **16.6** unités.
- `HEAD_FORWARD_CHIN` : la tête part vers l'avant : la nuque tire sur la colonne — déplacement maximal de **16.6** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> wall_slide`
