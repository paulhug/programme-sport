# incline_pushup

**Guide animé — Pompes inclinées sur banc.** Statut : *fait* (lot L-CL-58).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/incline_pushup.json`
- **Cinématique** : `Lcl58GuideMotions.InclinePushup` / `rig3d.Lcl58Motions3D.InclinePushup3D`
- **Planches** : `incline_pushup-clair.png`, `incline_pushup-sombre.png`, `incline_pushup-vignette.png`

## Source

- **American Council on Exercise — *Incline Push-Up*** — https://www.acefitness.org/resources/everyone/exercise-library/131/incline-push-up/ — « Position your hands on a stable bench or box that is at waist height, with your arms shoulder-width apart », « walk your feet back so that your body forms a straight line from your head to your heels », « bend your elbows, keeping them close to your body, and lower your chest toward the bench ».
- **NHS — *How to do incline push-ups*** — https://www.nhs.uk/live-well/exercise/easy-exercise-guides/push-ups-and-shrugs/ — « keep your body in a straight line, with your arms straight and your hands slightly wider than your shoulders ».

## Matériel

Un banc bas stable, calé contre un support, et un tapis.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Haut** | Mains sur le banc, bras tendus, corps aligné tête–talons. | coude à **179,7°** — le bras est tendu ; épaule à 1039 mm du sol ; bassin à 680 mm ; cheville à 119 mm — les pieds sont au sol |
| **0,45 — Descente** | Les coudes partent en arrière, la poitrine approche le bord. | coude à 117,1° ; épaule à 949 mm ; coude **329,1 mm en arrière de l'épaule** (-400..-100) |
| **0,70 — Bas** | La poitrine est au bord du banc. | épaule à 922 mm ; poitrine à **800,1 mm** du sol (500..950) ; bassin à 609 mm — il ne s'affaisse pas |
| **1,00 — Poussée** | Le sol est repoussé, la ligne revient. | coude à 179,7° ; épaule à 1039 mm |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | mains à plat sur le banc, corps incliné en ligne droite de la tête aux talons, les coudes vers l'arrière, le bassin stable |
| Le mouvement progresse | 4 images : l'épaule descend de 1039 mm à 922 mm du sol, le coude de 179,7° à 107,0°, la cheville ne bouge pas |
| Matériel | banc et tapis dans le cadre, aucun objet inventé ; le banc reste dans le cadre (`extraBounds`) |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les coudes vers l'arrière » → coude 329,1 mm derrière l'épaule ; « la poitrine approche le bord » → 800,1 mm ; « le bassin ne descend pas » → 621,2 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `SAGGING_HIPS` : le bassin s'affaisse pendant la descente — déplacement maximal de **44,0** unités.
- `KIPPING` : les coudes s'écartent sur le côté, le buste part avec eux — déplacement maximal de **316,0** unités.
- `FEET_UNSTABLE` : les pieds reculent à chaque répétition — déplacement maximal de **70,0** unités.
- `HEAD_DROPPED` : la tête part vers le sol avant la poitrine — déplacement maximal de **19,4** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (178 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> incline_pushup`
