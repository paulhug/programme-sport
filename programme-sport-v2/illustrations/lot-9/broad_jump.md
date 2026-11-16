# broad_jump

**Guide animé — Saut en longueur sans élan.** Statut : *fait* (lot L-CL-54).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/broad_jump.json`
- **Cinématique** : `Lcl54GuideMotions.BroadJump` / `rig3d.Lcl54Motions3D.BroadJump3D`
- **Planches** : `broad_jump-clair.png`, `broad_jump-sombre.png`, `broad_jump-vignette.png`

## Source

- **American Council on Exercise — *Squat Jumps*, bibliothèque d'exercices** — https://www.acefitness.org/resources/everyone/exercise-library/116/squat-jumps/ — « Begin your downward phase by first shifting your hips backwards then slowly moving downwards to create a hinge-like movement at your knees », « Try to maintain a flat back by bending forward at the hips », « explode upwards through your lower extremity, achieving triple extension ».
- **American Council on Exercise — *Jump and Reach*, bibliothèque d'exercices** — https://www.acefitness.org/resources/everyone/exercise-library/176/jump-and-reach/ — « push your hips backwards and downwards to absorb the impacting (ground) forces », « land softly and quietly and avoid locking out your knees ».
- **American Council on Exercise — *Box Jumps*, bibliothèque d'exercices** — https://www.acefitness.org/resources/everyone/exercise-library/115/box-jumps/ — « Land with your trunk inclined slightly forward, head aligned with your spine and back rigid or flat ».

## Matériel

Sol régulier. Aucun matériel, aucun lest.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Appui** | Debout, pieds écartés, genoux souples. | tronc à 1,6° de la verticale (0..20) ; coude 179,7° ; talon à 0 mm du sol (−5..25) — les deux pieds sont posés |
| **0,30 — Charge** | Hanches et genoux fléchis, le buste s'incline. | angle cuisse–hanche à 67,7° de la verticale (15..70) — la charge est franche |
| **0,50 — Vol** | Le corps quitte le sol, les bras montent devant. | coude 29,6° (bras tendus vers l'avant), genou 139,1°, le corps est en l'air |
| **0,75 — Réception** | Les deux pieds touchent le sol, genoux et hanches amortissent. | talon à 0 mm du sol (−5..30) — les deux pieds sont posés, jamais un seul |
| **1,00 — Stabilisation** | Le corps se tient debout, stable. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | dos neutre à l'appui (1,6°), charge à 67,7°, vol les bras tendus devant, réception sur les deux pieds |
| Le mouvement progresse | 5 images : appui → charge → vol → réception → stabilisation |
| Matériel | sol seul, tout est dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « pieds à largeur de bassin » → talon à 0 mm ; « jambes et hanches fléchies » → 67,7° ; « buste vertical » → 1,6° ; « réception sur deux pieds » → 0 mm |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `FEET_UNSTABLE` : la réception se fait sur une jambe, l'autre reste en arrière — déplacement maximal de **118,4** unités.
- `HIPS_SHOOT_UP` : le bassin monte à la charge au lieu de partir des jambes — déplacement maximal de **55,1** unités.
- `TORSO_COLLAPSE` : le buste part en avant au lieu de monter — déplacement maximal de **334,9** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> broad_jump`
