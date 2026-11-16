# crunch

**Guide animé — Petit enroulement abdominal.** Statut : *fait* (lot L-CL-54).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/crunch.json`
- **Cinématique** : `Lcl54GuideMotions.Crunch` / `rig3d.Lcl54Motions3D.Crunch3D`
- **Planches** : `crunch-clair.png`, `crunch-sombre.png`, `crunch-vignette.png`

## Source

- **American Council on Exercise — *Crunch*, bibliothèque d'exercices** — https://www.acefitness.org/resources/everyone/exercise-library/52/crunch/ — « Lie in a supine (on your back) position on a mat with your knees bent, feet flat on the floor », « The movement should focus on pulling your rib cage towards your pelvis », « Your feet, tailbone and lower back should remain in contact with the mat at all times », « Individuals usually perform this movement too rapidly and **recruit the hip flexors** to assist with the upward phase. This technique tilts the pelvis anteriorly, increasing the stress on the low back and should be avoided ».
- **Nike Training — *How to Do Crunches Properly*** — https://www.nike.com/a/how-to-do-crunches — « Lift your shoulder blades off the ground, rolling up one vertebra at a time using your abdominal muscles — not your neck », « Press your lower back toward the floor », « Turning the crunch into a sit-up will also engage your hip flexors more ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Posé** | Allongé sur le dos, genoux fléchis, le dos plaqué au sol. | bassin à 88,1 mm du sol (0..110) — il ne décolle pas ; tronc à 89,6° (couché) ; coude 78,2° (mains souples devant la poitrine) |
| **0,45 — Enroulement** | On souffle, les côtes se rapprochent du bassin. | tronc à 73,6° — les épaules montent, le bassin reste au sol |
| **0,75 — Haut** | Seules les épaules ont quitté le sol. | épaule à 250,0 mm du sol (60..400) ; bassin toujours à 88,1 mm (60..110) ; tronc à 64,4° |
| **1,00 — Descente** | On inspire et on repose les épaules au sol. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | allongé sur le dos, genoux fléchis, bassin et bas du dos au sol pendant tout le mouvement, mains souples devant la poitrine |
| Le mouvement progresse | 4 images : l'épaule monte de 250 mm au sommet, le bassin ne bouge pas |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les côtes se rapprochent du bassin » → tronc de 89,6° à 64,4° ; « le bassin reste au sol » → 88,1 mm ; « seules les épaules se décollent » → 250,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HEAD_FORWARD_CHIN` : on tire sur la tête, les mains partent vers l'avant — déplacement maximal de **40,0** unités.
- `HIPS_SHOOT_UP` : le bassin se soulève avec les épaules, le mouvement n'est plus dans les abdominaux — déplacement maximal de **110,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> crunch`
