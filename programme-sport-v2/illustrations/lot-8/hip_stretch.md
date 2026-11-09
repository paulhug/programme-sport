# hip_stretch

**Guide animé — Étirement doux des fléchisseurs de hanche.** Statut : *fait* (lot L-CL-53).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/hip_stretch.json`
- **Cinématique** : `Lcl53GuideMotions` / `rig3d.Lcl53Motions3D`
- **Planches** : `hip_stretch-clair.png`, `hip_stretch-sombre.png`, `hip_stretch-vignette.png`

## Source

- **Garber B et al. — *American College of Sports Medicine — Guidelines for Exercise Prescription*, 10e éd., 2011** — étirement statique des fléchisseurs de hanche : appui sur un genou, l'autre pied en fente avant, maintien de 10 à 30 s, 2 fois ou plus par semaine.
- **Konrad A et al. — *International Journal of Environmental Research and Public Health*, 2021** — 30 à 90 s de maintien par côté ; l'étirement de la hanche en fente à genoux est la technique de référence pour l'extension de hanche.

## Matériel

Un coussin pour le genou. Sol stable. Poids du corps — aucun lest inventé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Neutre** | Un genou au sol, l'autre pied devant, buste droit. | talon à 0,0 mm du sol (-5..25) |
| **0,60 — Rentrée** | Le bassin rentre doucement vers la cuisse d'avant. | genou à 450,5 mm derrière le bassin (0..520) ; tronc à 5,1° de la verticale (0..30) |
| **0,75 — Maintien** | Tension douce tenue, on respire. | amplitude maximale |
| **1,00 — Retour** | Le bassin repart, la tension se relâche. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le genou arrière reste au sol, la cuisse d'avant porte l'appui |
| Le mouvement progresse | 4 images : le bassin rentre puis repart |
| Matériel | coussin, sol et appui dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « bassin rentré » → 450,5 mm ; « buste droit » → 5,1° ; « talon au sol » → 0,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste s'affaisse sur la cuisse d'avant — déplacement maximal de **227.8** unités.
- `FEET_UNSTABLE` : le genou glisse vers l'avant : la posture perd son appui — déplacement maximal de **46.0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> hip_stretch`
