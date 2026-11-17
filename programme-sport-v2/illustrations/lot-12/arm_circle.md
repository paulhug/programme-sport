# arm_circle

**Guide animé — Cercles d'épaules et de bras.** Statut : *fait* (lot L-CL-57).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/arm_circle.json`
- **Cinématique** : `Lcl57GuideMotions.ArmCircle` / `rig3d.Lcl57Motions3D.ArmCircle3D`
- **Planches** : `arm_circle-clair.png`, `arm_circle-sombre.png`, `arm_circle-vignette.png`

## Source

- **American Council on Exercise — *Arm Circles*** — https://www.acefitness.org/resources/everyone/exercise-library/144/arm-circles/ — « Stand with your feet shoulder-width apart », « raise your arms out in front of you at shoulder height », « draw small circles with your arms, keeping your shoulders relaxed and down », « reverse the direction of the circles ».
- **American Council on Exercise — *10-minute Core Workout*** — https://www.acefitness.org/resources/everyone/blog/5602/10-minute-core-workout/ — « Maintain a squeeze in the glutes, inner thighs and the abs throughout the exercise ».

## Matériel

Sol dégagé. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Debout, bras levés devant, buste droit. | épaule à **1424,0 mm** du sol (1250..1600) ; tronc à **0,4°** de la verticale (0..12) ; main à ~1400 mm du sol (1100..1700) |
| **0,50 — Cercles** | Les bras décrivent de petits cercles réguliers, les épaules restent basses. | coude à 24,1° — le bras se replie dans le cercle ; tronc à -88,5° : le buste reste droit |
| **1,00 — Retour** | Les bras se reposent. | épaule à 1425 mm ; tronc à -90,0° |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | debout, pieds stables, buste vertical, bras levés qui décrivent de petits cercles devant l'épaule |
| Le mouvement progresse | 4 images : le coude passe de 95,2° à 24,1°, le buste reste à 0,4° de la verticale |
| Matériel | sol et tapis dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les épaules restent basses » → épaule à 1424,0 mm ; « le buste ne bouge pas » → 0,4° ; « des cercles réguliers » → la main reste à hauteur d'épaules |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste part sur le côté pendant les cercles — déplacement maximal de **374,6** unités.
- `FEET_UNSTABLE` : l'appui saute, l'équilibre est perdu — déplacement maximal de **80,6** unités.
- `HEAD_LIFTED` : la tête s'incline, le cou compense — déplacement maximal de **16,6** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> arm_circle`
