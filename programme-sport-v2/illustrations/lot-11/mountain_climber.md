# mountain_climber

**Guide animé — Montées de genoux en planche.** Statut : *fait* (lot L-CL-56).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/mountain_climber.json`
- **Cinématique** : `Lcl56GuideMotions.MountainClimber` / `rig3d.Lcl56Motions3D.MountainClimber3D`
- **Planches** : `mountain_climber-clair.png`, `mountain_climber-sombre.png`, `mountain_climber-vignette.png`

## Source

- **American Council on Exercise — *Mountain Climbers*** — https://www.acefitness.org/resources/everyone/exercise-library/232/mountain-climbers/ — « assume a push-up position, keeping your hands directly under your shoulders and your body in a straight line », « bring one knee toward your chest, then return it to the starting position and repeat with the other leg ».
- **American Council on Exercise — *10-minute Core Workout*** — https://www.acefitness.org/resources/everyone/blog/5602/10-minute-core-workout/ — « Perform mountain climbers by driving your right knee to your chest, then driving your left knee to your chest, maintaining a flat back and keeping your shoulders directly over your hands ».

## Matériel

Tapis. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Planche** | En appui sur les mains, le corps tendu, les deux jambes en arrière. | coude à **179,7°** — le bras est tendu ; genou à 306 mm du sol ; bassin à **517,5 mm** (380..760) |
| **0,45 — Montée** | Le genou vient vers l'avant, le bassin reste à plat. | genou à **65,6 mm** du sol (20..300) — il vient sous le buste ; épaule à **562,0 mm** au-dessus du poignet (450..700) — l'épaule reste au-dessus de la main ; bassin à 520 mm |
| **0,75 — Haut** | Le genou est près de la poitrine, l'autre jambe est tendue. | genou à 76 mm du sol ; bassin à 510 mm ; tronc à -9,5° |
| **1,00 — Retour** | Le pied repose, on change de côté. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | à quatre pattes, mains plantées sous les épaules, bras tendus, un genou vient sous le buste pendant que l'autre jambe reste tendue en arrière |
| Le mouvement progresse | 4 images : le genou descend de 306 mm à 70 mm du sol, le bassin ne descend que de 30 mm |
| Matériel | tapis et sol dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le genou vient vers l'avant » → 65,6 mm ; « les épaules au-dessus des poignets » → 562,0 mm ; « le bassin ne tourne pas » → 517,5 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HIPS_SHOOT_UP` : le bassin monte beaucoup trop, le corps se replie — déplacement maximal de **90,1** unités.
- `TORSO_COLLAPSE` : le bassin s'affaisse entre les mains et les pieds — déplacement maximal de **120,2** unités.
- `KIPPING` : la jambe part d'un coup, l'appui saute — déplacement maximal de **367,6** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (168 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> mountain_climber`
