# split_squat

**Guide animé — Fente statique.** Statut : *fait* (lot L-CL-60, candidat).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/split_squat.json`
- **Cinématique** : `Lcl60GuideMotions.SplitSquat` / `rig3d.Lcl60Motions3D.SplitSquat3D`
- **Planches** : `split_squat-clair.png`, `split_squat-sombre.png`, `split_squat-vignette.png`

## Source

- **American Council on Exercise — *Bulgarian Split Squat*** — https://www.acefitness.org/resources/everyone/exercise-library/366/bulgarian-split-squat/ — « Start with the feet hip-width apart, with the right foot forward and the left foot placed back behind the body », « Keep the back straight while lowering the left knee towards the floor », « press the right foot into the ground … to return to standing ».
- **Fidélité au catalogue** — `content/src/main/resources/base-fr.json` (`split_squat.technique`) — « Gardez le buste naturellement redressé et les mains libres pour l'équilibre. Fléchissez les deux genoux sans déplacer les pieds. »

## Matériel

Sol dégagé. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Installation** | Un pied devant, l'autre derrière sur la pointe, buste redressé. | épaule à **1425 mm** du sol ; bassin à **923 mm** ; genou à **487 mm** ; cheville à **147 mm** ; buste à **-90°** (vertical) ; bras à 134,9° |
| **0,45 — Descente** | Les deux genoux plient, le buste reste droit. | épaule à **1141 mm** ; bassin à **641 mm** ; genou à **445 mm** ; cheville à **119 mm** ; buste à **-85,7°** (écart de 4,4° à la verticale) |
| **0,75 — Bas** | Position basse, le genou d'avant dans l'axe du pied. | épaule à **1054 mm** ; bassin à **554 mm** ; genou à **439 mm** ; cheville à **119 mm** ; buste à **-84,4°** |
| **1,00 — Remontée** | Le sol est repoussé, on revient debout. | épaule à **1425 mm** ; bassin à **923 mm** ; cheville à **147 mm** ; buste à **-90°** |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le genou d'avant descend dans l'axe du pied (69,0 mm), le buste reste redressé (4,4° d'écart à la verticale), le pied arrière reste sur la pointe |
| Le mouvement progresse | 4 images : le genou passe de 487 mm à 439 mm du sol, le bassin de 923 mm à 554 mm, l'épaule de 1425 mm à 1054 mm |
| Matériel | aucun objet inventé : le sol nu et la ligne de sol suffisent |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le genou avant descend dans l'axe » → 69,0 mm ; « une profondeur contrôlée » → 438,7 mm ; « le buste reste redressé » → 4,4° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste s'effondre sur la cuisse — déplacement maximal de **510,3** unités.
- `ROUNDED_BACK` : le dos s'arrondit et le buste part en avant — déplacement maximal de **131,3** unités.
- `FEET_UNSTABLE` : le pied avant glisse, l'équilibre part — déplacement maximal de **60,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> split_squat`