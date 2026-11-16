# calf_seated

**Guide animé — Mollets assis à la machine.** Statut : *fait* (lot L-CL-56).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/calf_seated.json`
- **Cinématique** : `Lcl56GuideMotions.CalfSeated` / `rig3d.Lcl56Motions3D.CalfSeated3D`
- **Planches** : `calf_seated-clair.png`, `calf_seated-sombre.png`, `calf_seated-vignette.png`

## Source

- **American Council on Exercise — *Seated Calf Raise*** — https://www.acefitness.org/resources/everyone/exercise-library/339/seated-calf-raise/ — « Sit in the machine and place the balls of your feet on the lower platform, with your heels extending off the platform and the fronts of your knees resting against the pad », « press the balls of your feet down and raise your heels as high as possible », « lower your heels slowly, resisting the weight ».
- **American Council on Exercise — *Standing Calf Raise*** — https://www.acefitness.org/resources/everyone/exercise-library/57/standing-calf-raise/ — « rise up as high as possible on your toes, pause, then lower your heels slowly ».

## Matériel

Une machine à mollets (siège et repose-pieds), ou un siège et un repose-pieds stable.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Assis sur le siège, les avant-pieds sur le support, les talons au repos. | talon à **101,3 mm** du sol (20..200) ; tronc à **0,4°** de la verticale (0..12) — le buste est droit ; cuisse à **81,5°** (70..95) — les genoux sont fléchis |
| **0,45 — Montée** | Les talons se soulèvent, la plante du pied reste en appui. | le pied pivote sur les orteils : la flexion dorsale de cheville passe de -0,8° à +12,7° |
| **0,75 — Haut** | Les mollets sont contractés, l'amplitude est tenue. | talon à 101,3 mm (le point suivi pivote avec le pied) ; cheville à 29,2° de flexion dorsale |
| **1,00 — Descente** | Les talons redescendent lentement, sans rebond. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | assis sur le siège, cuisses horizontales, jambes verticales, avant-pieds sur le support, talons libres |
| Le mouvement progresse | 4 images : le pied pivote de 0° à 30° de plantarflexion, le buste et le bassin ne bougent pas |
| Matériel | siège et repose-pieds dessinés dans le cadre (`extraBounds`), aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les talons se soulèvent » → talon à 101,3 mm ; « le buste reste droit » → 0,4° ; « les genoux restent fléchis » → 81,5° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : le talon retombe d'un coup, le pied se décolle puis retombe — déplacement maximal de **22,0** unités.
- `TORSO_COLLAPSE` : le buste se couche en arrière pour passer plus de poids — déplacement maximal de **83,9** unités.
- `HEELS_UP` : les talons quittent le support, la plante du pied se soulève — déplacement maximal de **34,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (168 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> calf_seated`
