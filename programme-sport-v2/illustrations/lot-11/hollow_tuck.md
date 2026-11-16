# hollow_tuck

**Guide animé — Gainage creux groupé.** Statut : *fait* (lot L-CL-56).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/hollow_tuck.json`
- **Cinématique** : `Lcl56GuideMotions.HollowTuck` / `rig3d.Lcl56Motions3D.HollowTuck3D`
- **Planches** : `hollow_hold-clair.png`, `hollow_tuck-sombre.png`, `hollow_tuck-vignette.png`

## Source

- **American Council on Exercise — *Supine Hollowing with Lower Extremity Movements*** — https://www.acefitness.org/resources/everyone/exercise-library/121/supine-hollowing-with-lower-extremity-movements/ — « without moving your torso (hips, shoulders or increasing your low-back arch) », « Depress and retract your scapulae (pull your shoulder down and back) without increasing the arch in your low back or lifting your hips off the mat ».
- **American Council on Exercise — *10-minute Core Workout*** — https://www.acefitness.org/resources/everyone/blog/5602/10-minute-core-workout/ — « Push the lower back into the ground to create a hollow body with no space between the back and the floor ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Posé** | Sur le dos, les genoux ramenés vers le ventre, tout est au sol. | épaule à **84 mm** du sol ; bas du dos au sol ; cheville à 728 mm du sol — les jambes sont repliées en l'air |
| **0,45 — Décollage** | Les épaules décollent à peine, les bras restent dirigés vers les pieds. | épaule à **225,2 mm** du sol (40..260) ; bas du dos à 109,6 mm (0..100) ; tronc à 194,3° — il s'enroule de 14° |
| **0,75 — Maintien** | La forme tient, la respiration continue. | épaule à 272 mm ; genou à **537,4 mm** du sol (200..620) — les genoux restent groupés ; tronc à 202,0° |
| **1,00 — Retour** | On repose les épaules et les pieds. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | allongé sur le dos, genoux ramenés au ventre, bras dirigés vers les pieds, seules les épaules décollent |
| Le mouvement progresse | 4 images : l'épaule passe de 84 mm à 272 mm du sol, le bassin ne bouge pas (88 mm) |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les épaules décollent à peine » → 225,2 mm ; « le bas du dos reste au sol » → 109,6 mm ; « les genoux restent groupés » → 537,4 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le bas du dos se creuse et le bassin se pose plus haut — déplacement maximal de **42,0** unités.
- `HEAD_FORWARD_CHIN` : la tête est projetée vers l'avant et les bras tirent dessus — déplacement maximal de **90,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (168 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> hollow_tuck`
