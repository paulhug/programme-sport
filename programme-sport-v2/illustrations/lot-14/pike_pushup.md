# pike_pushup

**Guide animé — Pompes en V.** Statut : *fait* (lot L-CL-59).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/pike_pushup.json`
- **Cinématique** : `Lcl59GuideMotions.PikePushup` / `rig3d.Lcl59Motions3D.PikePushup3D`
- **Planches** : `pike_pushup-clair.png`, `pike_pushup-sombre.png`, `pike_pushup-vignette.png`

## Source

- **American Council on Exercise — *Pike Push-Up*** — https://www.acefitness.org/resources/everyone/exercise-library/121/pike-push-up/ — « Position your hands on the floor slightly wider than your shoulders, then lift your hips up so your body forms a straight line from your ankles to your head », « bend your elbows to lower your head toward the floor in front of your hands », « push the floor away to return to the starting position ».
- **NHS — *How to do pike push-ups*** — https://www.nhs.uk/live-well/exercise/easy-exercise-guides/push-ups-and-shrugs/ — « keep your hips high and your heels light, and only bend your elbows a little ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Haut** | Hanches levées, corps en V, tête entre les bras. | tête à **226,2 mm** du sol (60..620) ; bras à **2,3°** de la verticale (0..60) ; bassin à **804,3 mm** (420..900) — il est plus haut que l'épaule |
| **0,45 — Descente** | Les coudes plient, la tête descend. | tête à 226 mm ; épaule à 385 mm ; bassin à 804 mm — il ne descend pas |
| **0,70 — Bas** | La tête est près du sol, les hanches restent levées. | épaule à 382 mm ; tronc à 57,8° ; cheville à 149 mm du sol |
| **1,00 — Poussée** | Le sol est repoussé, le V revient. | épaule à 396 mm ; tête à 226 mm |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | à quatre pattes, les hanches plus haut que les épaules, la tête entre les bras, les bras qui plient vers l'arrière |
| Le mouvement progresse | 4 images : l'épaule descend de 396 mm à 382 mm, la tête de 226 mm, les hanches ne bougent pas (804 mm) |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « la tête descend entre les bras » → 226,2 mm ; « les coudes plient en arrière » → 2,3° ; « les hanches restent levées » → 804,3 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `SAGGING_HIPS` : les hanches s'affaissent et le corps s'allonge en planche — déplacement maximal de **120,0** unités.
- `ROUNDED_BACK` : le dos s'arrondit, la tête part devant les mains — déplacement maximal de **399,4** unités.
- `KIPPING` : les coudes s'écartent sur le côté — déplacement maximal de **80,0** unités.
- `HEAD_DROPPED` : la tête se projette devant les mains — déplacement maximal de **18,7** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> pike_pushup`
