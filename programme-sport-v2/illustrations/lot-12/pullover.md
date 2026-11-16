# pullover

**Guide animé — Pull-over avec haltère.** Statut : *fait* (lot L-CL-57).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/pullover.json`
- **Cinématique** : `Lcl57GuideMotions.Pullover` / `rig3d.Lcl57Motions3D.Pullover3D`
- **Planches** : `pullover-clair.png`, `pullover-sombre.png`, `pullover-vignette.png`

## Source

- **American Council on Exercise — *Dumbbell Pullover*** — https://www.acefitness.org/resources/everyone/exercise-library/136/dumbbell-pullover/ — « Lie flat on your back on a bench and hold a dumbbell with both hands above your chest », « keeping your arms straight, lower the dumbbell behind your head », « pull the dumbbell back over your chest ».
- **American Council on Exercise — *Pull Over*** — https://www.acefitness.org/resources/everyone/exercise-library/226/pull-over/ — « Lie flat on your back on a bench with your feet planted on the floor and hold a dumbbell with both hands above your chest », « keeping your lower back pressed into the bench, lower the weight behind your head until you feel a stretch in your chest ».

## Matériel

Un banc stable, un haltère léger.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Allongé sur le banc, l'haltère à deux mains au-dessus du thorax. | coude à **179,7°** — les bras sont tendus ; épaule à 550 mm ; bassin à 553,4 mm — il reste sur le banc ; bas du dos à **553,4 mm** (450..650) |
| **0,40 — Derrière la tête** | Les bras s'allongent derrière la tête. | coude à 107,1° ; main à **991,9 mm** du sol (400..1200) — elle passe derrière la tête ; le bassin ne bouge pas |
| **0,70 — Amplitude** | L'amplitude est atteinte, le dos reste posé. | coude à 122,9° ; tronc à 180,0° ; bassin à 553,4 mm |
| **1,00 — Retour** | L'haltère revient au-dessus du thorax. | coude à 151,8° ; main plus haute |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | allongé sur le banc, haltère à deux mains, les bras passent derrière la tête, le bas du dos reste posé |
| Le mouvement progresse | 4 images : la main descend de 991,9 mm du sol à plus haut, le bassin ne bouge pas |
| Matériel | haltère, banc et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot ; le banc et l'amplitude arrière restent dans le cadre (`extraBounds`) |
| Consignes = dessin | « les bras vont derrière la tête » → main à 991,9 mm ; « le bas du dos ne se creuse pas » → 553,4 mm ; « le buste reste au banc » → 553,4 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `ROUNDED_BACK` : le bas du dos se creuse quand les bras vont derrière la tête — déplacement maximal de **45,4** unités.
- `LOCKOUT_HYPEREXTENSION` : les coudes se bloquent et le buste se redresse — déplacement maximal de **48,0** unités.
- `HEAD_LIFTED` : la tête se décolle du banc — déplacement maximal de **17,1** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (173 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> pullover`
