# sumo_squat

**Guide animé — Squat sumo avec kettlebell.** Statut : *fait* (lot L-CL-59).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/sumo_squat.json`
- **Cinématique** : `Lcl59GuideMotions.SumoSquat` / `rig3d.Lcl59Motions3D.SumoSquat3D`
- **Planches** : `sumo_squat-clair.png`, `sumo_squat-sombre.png`, `sumo_squat-vignette.png`

## Source

- **American Council on Exercise — *Sumo Squat*** — https://www.acefitness.org/resources/everyone/exercise-library/58/sumo-squat/ — « position your feet wider than shoulder-width with your toes turned out slightly », « hold a kettlebell with both hands in front of your body », « squat down until your thighs are parallel to the floor, keeping your chest up ».
- **ACE — *How to Do a Sumo Squat*** — https://www.acefitness.org/resources/everyone/blog/5476/sumo-squat/ — « keep your feet flat and your knees tracking over your toes ».

## Matériel

Un kettlebell de poids maîtrisé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Debout** | Pieds écartés, kettlebell devant, buste droit. | tronc à **7,0°** de la verticale (0..40) ; cuisse–genou à **59,8°** (20..130) — le genou sort avec le pied ; cheville à 119 mm du sol |
| **0,45 — Descente** | Hanches et genoux descendent ensemble. | bassin à 647 mm du sol ; cheville toujours à 119 mm — le talon est posé |
| **0,75 — Bas** | La cuisse est presque parallèle au sol. | genou à **388,6 mm** du sol (180..700) ; bassin à 504 mm ; tronc à 10,0° |
| **1,00 — Remontée** | Poussée dans les talons, le buste reste droit. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | pieds écartés, kettlebell tenu devant le buste, buste droit, talons posés, hanches et genoux qui descendent ensemble |
| Le mouvement progresse | 4 images : le bassin passe de 923 mm à 504 mm du sol, le genou de 178,2° à 64,7° |
| Matériel | kettlebell dessiné dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les genoux s'écartent avec les pieds » → 59,8° ; « une profondeur contrôlée » → genou à 388,6 mm ; « le tronc ne se déforme pas » → 7,0° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le buste s'arrondit vers l'avant pendant la descente — déplacement maximal de **154,9** unités.
- `TORSO_COLLAPSE` : les genoux rentrent vers l'intérieur et le buste part avec eux — déplacement maximal de **527,2** unités.
- `HEELS_UP` : les talons se décollent du sol en montant — déplacement maximal de **30,0** unités.
- `BAR_AWAY_FROM_LEGS` : le kettlebell est tiré vers les épaules — déplacement maximal de **170,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> sumo_squat`
