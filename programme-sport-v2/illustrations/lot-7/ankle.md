# ankle

**Guide animé — Mobilité de cheville.** Statut : *fait* (lot L-CL-52).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/ankle.json`
- **Cinématique** : `Lcl52GuideMotions` / `rig3d.Lcl52Motions3D`
- **Planches** : `ankle-clair.png`, `ankle-sombre.png`, `ankle-vignette.png`

## Source

- **American Council on Exercise — *Ankle Mobility*, bibliothèque d'exercices (acefitness.org)** — fente courte face au mur, « Placez les doigts au mur pour l'équilibre », le genou avance vers le mur sans que le talon se lève.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*, 10e éd., 2011** — la mobilité de cheville se travaille en charge, appui stable et amplitude progressive.

## Matériel

Un mur dégagé. Sol stable. Poids du corps — aucun lest inventé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Fente courte face au mur, pied d'avant à plat, talon au sol. | talon à 0,0 mm du sol (-5..25) ; tronc à 3,1° de la verticale (0..20) |
| **0,60 — Avance** | Le genou d'avant avance vers le mur, la cheville s'ouvre. | genou à 19,5 mm devant la cheville (0..190) |
| **0,75 — Limite** | Le genou est au-dessus des orteils, le talon reste au sol. | amplitude maximale |
| **1,00 — Retour** | Le genou revient en arrière, la cheville se referme. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | l'avance se fait à la cheville, le talon ne décolle jamais |
| Le mouvement progresse | 4 images : le genou avance puis revient |
| Matériel | le mur est dessiné devant le personnage, dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « talon au sol » → 0,0 mm ; « genou vers le mur » → 19,5 mm ; « buste droit » → 3,1° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HEELS_UP` : le talon se décolle : la charge part sur l'avant-pied — déplacement maximal de **36.8** unités.
- `TORSO_COLLAPSE` : le buste tombe vers le mur : la cheville ne travaille plus — déplacement maximal de **146.2** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> ankle`
