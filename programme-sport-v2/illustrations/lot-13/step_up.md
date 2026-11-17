# step_up

**Guide animé — Montée sur marche basse.** Statut : *fait* (lot L-CL-58).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/step_up.json`
- **Cinématique** : `Lcl58GuideMotions.StepUp` / `rig3d.Lcl58Motions3D.StepUp3D`
- **Planches** : `step_up-clair.png`, `step_up-sombre.png`, `step_up-vignette.png`

## Source

- **American Council on Exercise — *Step-Up*** — https://www.acefitness.org/resources/everyone/exercise-library/253/step-up/ — « stand in front of a bench or box and place one foot on top of it », « push through the heel of the foot on the bench to bring your body up », « bring the other foot up on the bench and step down with the free leg ».
- **ACE — *How to Do a Step-Up*** — https://www.acefitness.org/resources/everyone/blog/5478/step-up-exercises/ — « drive through the heel of your working leg to stand up tall on the box, keeping your torso upright ».

## Matériel

Une marche basse (17 cm), stable et antidérapante.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Un pied sur la marche, l'autre au sol, buste droit. | buste à **2,5°** de la verticale (0..12) ; bassin à 747 mm du sol ; cheville à 172 mm |
| **0,45 — Montée** | Le poids passe sur le pied de la marche, on pousse. | genou de la jambe porteuse à **507,8 mm** du sol (60..720) ; bassin à 896 mm — il monte |
| **0,75 — En haut** | Le corps est debout sur la marche. | bassin à **977 mm** du sol (380..1050) ; cheville à 172 mm ; buste toujours à 4,0° |
| **1,00 — Descente** | La jambe libre redescend doucement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | un pied entier sur la marche, l'autre au sol, on pousse par le talon, le corps monte et se redresse |
| Le mouvement progresse | 4 images : le bassin passe de 747 mm à 977 mm du sol (+ 230 mm), le buste reste à 2,5° |
| Matériel | la marche est dessinée dans le cadre (`extraBounds`), aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « la jambe porteuse pousse » → genou à 507,8 mm ; « le buste reste droit » → 2,5° ; « le bassin monte à hauteur » → 917,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste se couche en avant pour monter plus vite — déplacement maximal de **95,8** unités.
- `KIPPING` : on bondit depuis le sol pour monter sur la marche — déplacement maximal de **50,0** unités.
- `PIKED_HIPS` : le genou s'écrase vers l'intérieur — déplacement maximal de **40,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (178 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> step_up`
