# burpee_step

**Guide animé — Burpee marché sans saut ni pompe.** Statut : *fait* (lot L-CL-54).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/burpee_step.json`
- **Cinématique** : `Lcl54GuideMotions.BurpeeStep` / `rig3d.Lcl54Motions3D.BurpeeStep3D`
- **Planches** : `burpee_step-clair.png`, `burpee_step-sombre.png`, `burpee_step-vignette.png`

## Source

- **Runner's World — *How To Do Burpees, Plus Form Corrections and Variations*, 2024** — https://www.runnersworld.com/training/a40176918/how-to-do-burpees/ — variante « Step Back Burpee » : « step one foot back to a plank, then the other », « form a straight line from shoulders to heels », « Drive through feet to stand back up » (sans saut).
- **Cleveland Clinic — *How to Correctly Do a Burpee: Step-by-Step Instructions*, 2024** — https://health.clevelandclinic.org/how-to-do-burpee/ — « Kick your legs back into a high plank position. Your body should be in a straight line from shoulders to heels », « Be careful not to let your back sag or butt stick up in the air ».
- **Shape — *How to Correctly Do a Burpee*** — https://www.shape.com/fitness/tips/how-do-burpee-exercise-benefits — « Move into a plank position by stepping, rather than jumping, your feet behind you », « Remove the jump at the top; simply stand and reach arms overhead ».

## Matériel

Sol régulier. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Debout** | Pieds assez écartés, prêts à poser les mains au sol. | talon à 0 mm du sol (−5..25) ; tronc à 1,6° de la verticale ; coude 179,7° (bras tendus) |
| **0,25 — Mains au sol** | Accroupi, mains plantées au sol. | tronc à 53,6° ; genou 79,8° — le bassin est en arrière, pas de saut |
| **0,50 — Planche** | Les pieds sont reculés, corps gainé sur les mains. | ligne du corps à 72,0° de la verticale (60..95) ; bassin à 430,0 mm du sol (370..490) — ni monté ni tombé |
| **0,75 — Pieds ramenés** | Les pieds reviennent près des mains, mains toujours plantées. | retour à la position accroupie (tronc 53,6°, genou 79,8°) |
| **1,00 — Redressé** | Le corps se redresse sans sauter. | tronc à 1,6°, coude 179,7° — les pieds ne quittent jamais le sol |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | tronc vertical debout, mains sous les épaules, ligne de planche franche (72°), aucun envol |
| Le mouvement progresse | 5 images : debout → mains au sol → planche → pieds ramenés → redressé |
| Matériel | sol seul, tout est dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « pieds assez écartés » → talon à 0 mm ; « ligne planche » → 72,0° ; « bassin à mi-hauteur » → 430,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `SAGGING_HIPS` : le ventre tombe en planche — déplacement maximal de **52,0** unités.
- `PIKED_HIPS` : le dos se creuse en V, le bassin monte — déplacement maximal de **56,0** unités.
- `KIPPING` : tu sautes en te redressant, les pieds quittent le sol — déplacement maximal de **64,0** unités.
- `TORSO_COLLAPSE` : le buste s'effondre sur les mains — déplacement maximal de **158,3** unités.
- `HEAD_DROPPED` : la tête part vers le sol, le cou lâche — déplacement maximal de **23,4** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> burpee_step`
