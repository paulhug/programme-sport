# sit_stand

**Guide animé — Assis-debout sur banc.** Statut : *fait* (lot L-CL-53).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/sit_stand.json`
- **Cinématique** : `Lcl53GuideMotions` / `rig3d.Lcl53Motions3D`
- **Planches** : `sit_stand-clair.png`, `sit_stand-sombre.png`, `sit_stand-vignette.png`

## Source

- **American Council on Exercise — *The Hamstrings Blueprint: Exercises for Better Function* (acefitness.org)** — « sit-to-stands (this involves standing from a chair, with an emphasis on a slow descent) », « use armrests or a higher seat to assist », amplitude et vitesse selon le niveau.
- **American College of Sports Medicine — *Guidelines for Exercise Prescription*, 10e éd., 2011** — la montée se fait par les jambes, le tronc reste droit, la descente est contrôlée.

## Matériel

Un banc stable, à hauteur de mollet. Espace dégagé devant. Poids du corps — aucun lest inventé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Assis** | Assis au bord du banc, pieds à plat, buste légèrement incliné. | talon à 0,0 mm du sol (-5..25) |
| **0,50 — Levée** | Le buste part des hanches, les hanches avancent, on pousse. | bassin à 780,2 mm du sol (700..900) |
| **0,75 — Debout** | Debout, genoux presque tendus, buste vertical. | tronc à 0,4° de la verticale (0..20) |
| **1,00 — Rassise** | On recule les hanches pour se rasseoir doucement. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | la poussée vient des jambes, le buste ne Replace pas l'assise |
| Le mouvement progresse | 4 images : assis → debout → assis |
| Matériel | le banc est dessiné sous la personne, dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « hanches avancent » → 780,2 mm ; « buste vertical » → 0,4° ; « pieds à plat » → 0,0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `KIPPING` : on se balance en arrière pour se lever : l'élan enlève le travail des jambes — déplacement maximal de **109.8** unités.
- `ROUNDED_BACK` : en haut, le buste est encore incliné : on n'a pas fini de se lever — déplacement maximal de **153.5** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> sit_stand`
