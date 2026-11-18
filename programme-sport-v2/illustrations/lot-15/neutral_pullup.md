# neutral_pullup

**Guide animé — Tractions prise neutre.** Statut : *fait* (lot L-CL-60, candidat).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/neutral_pullup.json`
- **Cinématique** : `Lcl60GuideMotions.NeutralPullup` / `rig3d.Lcl60Motions3D.NeutralPullup3D`
- **Planches** : `neutral_pullup-clair.png`, `neutral_pullup-sombre.png`, `neutral_pullup-vignette.png`

## Source

- **NHS — *Strength and flex exercise plan: how-to videos*** — https://www.nhs.uk/live-well/exercise/strength-and-flex-exercise-plan-how-to-videos/ — la démonstrationNHS de la traction, bras tendus en bas, menton au-dessus des mains en haut.
- **aHumanWeb — *How to Increase Your Pull-Ups*** — https://www.ahumanweb.com/training/how-to-increase-pull-ups — « chin-ups add more biceps, and overhand pull-ups a little more upper back », « No kipping, butterfly pull-ups or muscle-ups », « keep your ribs down and your legs still ».
- **Fidélité au catalogue** — `content/src/main/resources/base-fr.json` (`neutral_pullup.technique`) — prise paumes face à face, corps vertical, pas d'élan.

## Matériel

Une barre de traction. Aucun autre matériel.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Installation** | Suspension, bras tendus, corps immobile. | épaule à **946 mm** du sol ; buste à **-90°** ; bras à 179,7° (tendus) |
| **0,45 — Montée** | Les coudes descendent, le corps monte vers la barre. | épaule à **1115 mm** ; bassin à **614 mm** ; bras à **104,8°** ; buste à -92,6° |
| **0,75 — Haut** | Le menton passe au-dessus des poignées. | épaule à **1282 mm** ; bassin à **783 mm** ; bras à **68,1°** ; buste à -95,1° |
| **1,00 — Descente** | Retour à la suspension, bras tendus. | épaule à **1344 mm** ; bassin à **846 mm** ; bras à **55,4°** ; buste à -96,0° (corps à 3,4° de la verticale) |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | les coudes descendent (179,7° → 55,4°), le corps reste quasi vertical (3,4°), les épaules restent basses (le haut du sternum est 375,2 mm sous la main) |
| Le mouvement progresse | 4 images : l'épaule monte de 946 mm à 1344 mm, le bassin de 444 mm à 846 mm, le bras se replie de 124,3° |
| Matériel | la barre est dessinée, rien d'autre dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les coudes descendent » → 262,2 mm ; « le corps reste vertical » → 3,4° ; « les épaules restent basses » → -375,2 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : le corps se balance, les jambes-partent en avant — déplacement maximal de **301,0** unités.
- `HIPS_SHOOT_UP` : le bassin remonte à la place des épaules — déplacement maximal de **26,2** unités.
- `LOCKOUT_HYPEREXTENSION` : on se laisse tomber en fin de répétition — déplacement maximal de **70,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> neutral_pullup`