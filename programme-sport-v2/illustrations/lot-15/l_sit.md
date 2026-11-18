# l_sit

**Guide animé — Équerre sur parallettes.** Statut : *fait* (lot L-CL-60, candidat).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/l_sit.json`
- **Cinématique** : `Lcl60GuideMotions.LSit` / `rig3d.Lcl60Motions3D.LSit3D`
- **Planches** : `l_sit-clair.png`, `l_sit-sombre.png`, `l_sit-vignette.png`

## Source

- **mil-sport — *Raising the legs in support (L-sit)*** — https://mil-sport.ch/en/topics/hauptteil/konditionelle-substanz?lesson=sCgqEEIgQHwP562qFectMjLClFHG9Erm&page=6 — « Support yourself with your hands on the bar and your arms straight, raise your legs until your upper and lower body form a right angle (L-position) and hold the position », « Ideally, the toes should be pointed ».
- **ZON — *L-Sit: How To, Form Cues & Muscles Worked*** — https://justzon.com/exercises/l-sit — « Lift your legs straight out in front of you to form an "L" shape with your torso, keeping your legs together and knees locked », « Keep your shoulders depressed (pulled down, not shrugged up) and your torso upright throughout the hold ».
- **Fidélité au catalogue** — `content/src/main/resources/base-fr.json` (`l_sit.technique`) — l'appellation « équerre » (L-sit) : jambes tendues devant, bassin sur les mains.

## Matériel

Deux parallettes. Aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Installation** | Assis entre les parallettes, mains de part et d'autre du bassin. | épaule à **605 mm** du sol ; bassin à **103 mm** ; buste à **-90°** (vertical) ; bras à 179,7° (tendus) |
| **0,45 — Montée** | Le bassin se décolle, les jambes reviennent vers le buste. | bassin à **103 mm** ; cheville à **101 mm** ; genou à **159,6°** ; épaule toujours à 605 mm |
| **0,75 — Équerre** | Les jambes s'allongent devant, à l'horizontale. | genou à **174,8°** (jambes tendues) ; cheville à **103 mm** ; épaule à **605 mm** |
| **1,00 — Descente** | Retour assis sous contrôle, les épaules restent abaissées. | genou à **110,0°** ; cheville à **103 mm** ; épaule à **605 mm** |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | la position est **assise** (le tronc vertical comme debout), les mains au sol de part et d'autre du bassin (0,0 mm d'écart) ; les jambes s'allongent devant (87,8 mm d'écart) |
| Le mouvement progresse | 4 images : le genou passe de 110,0° à 174,8° (jambes tendues) puis revient ; l'épaule ne bouge pas (605 mm), les épaules restent abaissées |
| Matériel | les parallettes sont dessinées, rien d'autre dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le bassin reste entre les mains » → 0,0 mm ; « les jambes s'allongent devant » → 87,8 mm ; « les épaules restent abaissées » → 605,1 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HIPS_SHOOT_UP` : le bassin part en avant au lieu de rester posé — déplacement maximal de **110,0** unités.
- `LOCKOUT_HYPEREXTENSION` : le dos se creuse en fin de tenue — déplacement maximal de **90,0** unités.
- `HEAD_LIFTED` : la tête part vers l'avant, le cou se tend — déplacement maximal de **72,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> l_sit`