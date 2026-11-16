# hollow_hold

**Guide animé — Maintien en creux sur le dos.** Statut : *fait* (lot L-CL-55).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/hollow_hold.json`
- **Cinématique** : `Lcl55GuideMotions.HollowHold` / `rig3d.Lcl55Motions3D.HollowHold3D`
- **Planches** : `hollow_hold-clair.png`, `hollow_hold-sombre.png`, `hollow_hold-vignette.png`

## Source

- **American Council on Exercise — *Supine Hollowing with Lower Extremity Movements*** — https://www.acefitness.org/resources/everyone/exercise-library/121/supine-hollowing-with-lower-extremity-movements/ — « Lie supine (on your back) on an exercise mat or firm surface, bending your knees until your feet are positioned flat on the floor 12 - 18" from your buttocks », « Depress and retract your scapulae (pull your shoulder down and back) without increasing the arch in your low back or lifting your hips off the mat / floor », « Lift one leg 3 - 6" off the mat and hold this position briefly **without moving your torso** (hips, shoulders or increasing your low-back arch) ».
- **American Council on Exercise — *10-minute Core Workout*** — https://www.acefitness.org/resources/everyone/blog/5602/10-minute-core-workout/ — « Push the lower back into the ground to create a hollow body with no space between the back and the floor ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Sur le dos, genoux repliés, pieds au sol, bras le long du corps. | bas du dos à **19,1 mm** du sol (0..90) — il ne creuse pas ; épaule à **84,3 mm** (40..260) ; cheville à **119 mm** du sol |
| **0,45 — Éloignement** | Les bras et les jambes s'écartent du sol, le tronc ne bouge pas. | cheville à **164,4 mm** du sol (60..300) — les pieds décollent ; coude à 134,3° ; genou de 103,0° à 132,8° — la jambe s'allonge |
| **0,75 — Maintien** | La forme de creux tient, le bas du dos reste au sol. | tronc à 180,0° (le buste ne se redresse pas) ; coude à 126,6° ; genou à 163,3° — la jambe est allongée ; cheville à 180 mm du sol |
| **1,00 — Retour** | On repose les membres. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | allongé sur le dos, genoux repliés au départ puis jambes allongées, bras le long du corps, bas du dos posé pendant tout le mouvement |
| Le mouvement progresse | 4 images : les pieds décollent de 61 mm, le genou passe de 103,0° à 163,3°, le tronc ne bouge pas d'un degré |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le bas du dos reste au sol » → 19,1 mm ; « les bras s'éloignent du sol » → poignet à 80,3 mm ; « les jambes s'éloignent du sol » → cheville à 164,4 mm ; « les épaules décollent à peine » → 84,3 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le bas du dos se décolle et la crevasse lombaire prend le relais — déplacement maximal de **50,2** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> hollow_hold`
