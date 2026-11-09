# kb_swing

**Guide animé — Balancement de kettlebell.** Statut : *fait* (lot L-CL-53).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/kb_swing.json`
- **Cinématique** : `Lcl53GuideMotions` / `rig3d.Lcl53Motions3D`
- **Planches** : `kb_swing-clair.png`, `kb_swing-sombre.png`, `kb_swing-vignette.png`

## Source

- **American Council on Exercise — *ACE Do It Better: The Two-Handed Kettlebell Swing*, janvier 2025** — « Keep the shins vertical to the floor and the spine straight as you pull the kettlebell back between the legs », « The explosive extension of the hips should propel the kettlebell up to chest or shoulder height ».
- **American Council on Exercise — *The Hamstrings Blueprint* (expertise ACE)** — le balancement de kettlebell fait partie des trois exercices les plus efficaces pour les ischio-jambiers, à côté de la charnière de hanche et du soulevé roumain.

## Matériel

Une kettlebell, poids selon la prescription. Espace dégagé devant. Zone de sécurité.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Bas** | Charge basse entre les cuisses, buste incliné depuis les hanches. | talon à 0,0 mm du sol (-5..25) |
| **0,50 — Balancement** | Les hanches se redressent, la charge monte devant. | amplitude maximale |
| **0,75 — Haut** | Charge à hauteur de poitrine, bras tendus. | tronc à 0,4° de la verticale (0..15) ; bras quasi aligné à 51,5 mm (0..70) |
| **1,00 — Retour** | On incline le buste, la charge redescend entre les cuisses. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | la montée vient des hanches, pas des bras ni du dos |
| Le mouvement progresse | 4 images : le buste s'incline puis se redresse |
| Matériel | la kettlebell est dessinée à deux mains, dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « buste redressé » → 0,4° ; « bras tendus » → 51,5 mm ; « pieds à plat » → 0,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le dos s'arrondit : la charge part dans le bas du dos — déplacement maximal de **331.7** unités.
- `BAR_TOO_HIGH` : la charge dépasse la hauteur de poitrine — déplacement maximal de **59.6** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> kb_swing`
