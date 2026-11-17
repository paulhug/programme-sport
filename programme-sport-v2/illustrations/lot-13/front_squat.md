# front_squat

**Guide animé — Squat avant à la barre.** Statut : *fait* (lot L-CL-58).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/front_squat.json`
- **Cinématique** : `Lcl58GuideMotions.FrontSquat` / `rig3d.Lcl58Motions3D.FrontSquat3D`
- **Planches** : `front_squat-clair.png`, `front_squat-sombre.png`, `front_squat-vignette.png`

## Source

- **American Council on Exercise — *Front Squat*** — https://www.acefitness.org/resources/everyone/exercise-library/40/front-squat/ — « Position the barbell across the front of your shoulders, with your elbows pointing forward », « keeping your torso upright, squat down as far as you can comfortably », « drive through your heels to return to the starting position ».
- **ACE — *How to Do a Front Squat*** — https://www.acefitness.org/resources/everyone/blog/5481/how-to-do-a-front-squat/ — « keep your chest up and your core braced throughout the movement ».

## Matériel

Une barre de 20 kg, un rack et des sécurités réglées.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Debout** | Barre sur l'avant des épaules, pieds à plat. | tronc à **7,0°** de la verticale (0..40) ; genou à 178,2° ; cheville à 119 mm du sol — le talon est posé |
| **0,45 — Descente** | Hanches et genoux descendent ensemble. | cuisse–genou à **59,8°** de la verticale (30..120) ; tronc à 6,5° ; bassin à 647 mm du sol |
| **0,75 — Bas** | La cuisse est presque parallèle au sol. | genou à **388,6 mm** du sol (200..700) ; bassin à 504 mm ; tronc à 10,0° |
| **1,00 — Remontée** | Poussée dans les talons, le buste reste droit. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | barre sur l'avant des épaules, coudes vers l'avant, buste droit, talons au sol, hanches et genoux qui descendent ensemble |
| Le mouvement progresse | 4 images : le bassin passe de 923 mm à 504 mm du sol, le genou de 178,2° à 64,7° |
| Matériel | barre, rack et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les genoux suivent les pieds » → 59,8° ; « une profondeur contrôlée » → genou à 388,6 mm ; « le tronc ne se déforme pas » → 7,0° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le buste s'arrondit vers l'avant pendant la descente — déplacement maximal de **154,9** unités.
- `TORSO_COLLAPSE` : les genoux rentrent vers l'intérieur et le buste part avec eux — déplacement maximal de **534,9** unités.
- `HEELS_UP` : les talons se décollent du sol en montant — déplacement maximal de **30,0** unités.
- `BAR_AWAY_FROM_LEGS` : la barre glisse vers l'arrière des épaules — déplacement maximal de **67,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (178 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> front_squat`
