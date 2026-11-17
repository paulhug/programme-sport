# double_calf

**Guide animé — Élévations des mollets sur deux pieds.** Statut : *fait* (lot L-CL-57).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/double_calf.json`
- **Cinématique** : `Lcl57GuideMotions.DoubleCalf` / `rig3d.Lcl57Motions3D.DoubleCalf3D`
- **Planches** : `double_calf-clair.png`, `double_calf-sombre.png`, `double_calf-vignette.png`

## Source

- **American Council on Exercise — *Standing Calf Raise*** — https://www.acefitness.org/resources/everyone/exercise-library/57/standing-calf-raise/ — « stand with your feet shoulder-width apart and place your hands on a wall or railing for support », « push up through your toes and raise your heels as high as possible », « lower your heels slowly, resisting the weight ».
- **American Council on Exercise — *Calf Raise*** — https://www.acefitness.org/resources/everyone/exercise-library/224/calf-raise/ — « keep your weight on the balls of your feet and lift your heels as high as you can », « slowly lower your heels back down to the floor ».

## Matériel

Un appui stable à portée de main. Aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Debout, pieds parallèles, une main sur l'appui. | talon à **102,2 mm** du sol (10..220) ; tronc à **0,4°** de la verticale (0..12) ; bassin à **922,9 mm** (850..1000) |
| **0,45 — Montée** | On pousse sur les avant-pieds, les talons montent. | le pied pivote de 0° à 30° de plantarflexion ; le buste et le bassin ne bougent pas |
| **0,75 — Haut** | Les mollets sont contractés, l'appui est stable. | le talon suivi est à 102,2 mm ; cheville à +29,2° de flexion dorsale |
| **1,00 — Descente** | Les talons redescendent lentement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | debout, pieds parallèles, une main sur l'appui, les talons se soulèvent puis reposent sans rebond |
| Le mouvement progresse | 4 images : le pied pivote de 0° à 30°, le buste et le bassin ne bougent pas d'une image à l'autre |
| Matériel | l'appui est dessiné dans le cadre (`extraBounds`), aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « les talons se soulèvent » → talon à 102,2 mm ; « le buste reste vertical » → 0,4° ; « le bassin reste posé » → 922,9 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `FEET_UNSTABLE` : les pieds roulent vers l'extérieur — déplacement maximal de **26,0** unités.
- `TORSO_COLLAPSE` : le buste se couche en avant pour passer plus de poids — déplacement maximal de **83,9** unités.
- `KIPPING` : les talons retombent d'un coup — déplacement maximal de **22,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> double_calf`
