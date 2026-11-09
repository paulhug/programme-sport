# breathing

**Guide animé — Respiration calme.** Statut : *fait* (lot L-CL-52).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/breathing.json`
- **Cinématique** : `Lcl52GuideMotions` / `rig3d.Lcl52Motions3D`
- **Planches** : `breathing-clair.png`, `breathing-sombre.png`, `breathing-vignette.png`

## Source

- **American Council on Exercise — *Five Ways to Improve Posture and Mobility at the Office* (acefitness.org)** — « Tuck your chin while maintaining your head on the wall », « keep your ribs down », le souffle se fait sans blocage.
- **Global Council on Physical Activity & Sedentary Behaviour (2020) — *Guidelines on physical activity and sedentary behaviour*** — les exercices de récupération sont d'intensité faible ; le but est le retour au calme, pas une performance respiratoire.

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Repos** | Souffle naturel, épaules lourdes, ventre relâché. | poitrine à 1378,5 mm du sol (1300..1460) |
| **0,50 — Inspiration** | Le souffle entre lentement, le buste se soulève d'un doigt. | tête à 1657,2 mm du sol (1560..1760) ; menton à 1535,8 mm (1450..1630) |
| **0,75 — Souffle** | L'air ressort lentement, le buste redescend. | amplitude maximale |
| **1,00 — Repos** | Retour au souffle naturel, on relâche tout. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le souffle fait monter et descendre le buste, rien d'autre ne bouge |
| Le mouvement progresse | 4 images : la poitrine monte puis redescend |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le buste se soulève » → 1378,5 mm ; « épaules lourdes » → tête à 1657,2 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HEAD_LIFTED` : les épaules montent à chaque souffle : c'est un souffle du haut du dos — déplacement maximal de **16.6** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> breathing`
