# knee_march

**Guide animé — Marche avec montée de genou.** Statut : *fait* (lot L-CL-57).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/knee_march.json`
- **Cinématique** : `Lcl57GuideMotions.KneeMarch` / `rig3d.Lcl57Motions3D.KneeMarch3D`
- **Planches** : `knee_march-clair.png`, `knee_march-sombre.png`, `knee_march-vignette.png`

## Source

- **American Council on Exercise — *Standing Knee Raise*** — https://www.acefitness.org/resources/everyone/exercise-library/222/standing-knee-raise/ — « stand with your feet shoulder-width apart and your arms at your sides », « keeping your back straight, raise one knee up toward your chest », « lower your foot back to the ground and repeat with the other leg ».
- **American Council on Exercise — *10-minute Core Workout*** — https://www.acefitness.org/resources/everyone/blog/5602/10-minute-core-workout/ — « maintaining a flat back and keeping your shoulders directly over your hands ».

## Matériel

Sol dégagé. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Debout, poids réparti sur les deux pieds, buste droit. | genou à 472 mm du sol ; bassin à **922,9 mm** (850..1000) ; tronc à **0,4°** de la verticale (0..12) |
| **0,50 — Montée** | Un genou monte devant, le buste reste droit. | genou à **677,5 mm** du sol (300..760) — il monte à hauteur de taille ; cheville à 323 mm ; le bassin ne bouge pas |
| **0,75 — Retour** | Le pied redescend. | genou à 564 mm ; cheville à 224 mm |
| **1,00 — Départ** | Le pied repose, on change de côté. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | debout, un genou monte devant jusqu'à la hauteur de la taille, le buste reste vertical, l'autre pied reste au sol |
| Le mouvement progresse | 4 images : le genou passe de 472 mm à 677,5 mm du sol, le bassin ne bouge pas |
| Matériel | sol et tapis dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le genou monte à hauteur de taille » → 677,5 mm ; « le buste ne bouge pas » → 0,4° ; « le bassin ne tourne pas » → 922,9 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste se couche en avant quand le genou monte — déplacement maximal de **83,9** unités.
- `HIPS_SHOOT_UP` : le bassin pivote vers le côté du genou qui monte — déplacement maximal de **384,4** unités.
- `KIPPING` : la jambe part d'un coup, le pied quitte le sol trop vite — déplacement maximal de **138,9** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> knee_march`
