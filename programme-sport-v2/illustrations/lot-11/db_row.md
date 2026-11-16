# db_row

**Guide animé — Tirage d'un haltère avec appui.** Statut : *fait* (lot L-CL-56).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/db_row.json`
- **Cinématique** : `Lcl56GuideMotions.DbRow` / `rig3d.Lcl56Motions3D.DbRow3D`
- **Planches** : `db_row-clair.png`, `db_row-sombre.png`, `db_row-vignette.png`

## Source

- **American Council on Exercise — *One-Arm Dumbbell Row*** — https://www.acefitness.org/resources/everyone/exercise-library/190/one-arm-dumbbell-row/ — « Supporting one hand on a bench or chair, assume a staggered stance, and bend at the hips until your torso is nearly parallel to the floor », « pull your elbow toward your hip, squeezing your shoulder blades together », « lower the dumbbell slowly, keeping your back flat ».
- **American Council on Exercise — *Bent-Over Dumbbell Row*** — https://www.acefitness.org/resources/everyone/exercise-library/120/bent-over-dumbbell-row/ — « keep your back flat and your torso stationary throughout the movement », « lift your elbow toward your hip, keeping the dumbbell close to your body ».

## Matériel

Un haltère, un banc stable pour l'appui.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Main en appui sur le banc en avant, bras chargé allongé vers le sol. | bras de travail à **179,7°** — il est tendu ; tronc à **57,6°** de la verticale (25..80) — le buste est incliné ; haltère près du sol |
| **0,45 — Tirage** | Le coude part vers la hanche, l'haltère monte aux côtes. | coude à **566,2 mm** du sol (300..760) ; haltère à **531,7 mm** (300..700) — il arrive aux côtes ; le buste n'a pas tourné |
| **0,75 — Haut** | L'haltère est aux côtes, le buste n'a pas tourné. | bras de travail à 53,3° ; bassin à 785 mm du sol — il ne monte pas |
| **1,00 — Descente** | Le bras s'allonge lentement vers le sol. | retour aux valeurs du départ |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | buste incliné depuis les hanches, une main en appui sur le banc, l'autre bras tire l'haltère vers les côtes |
| Le mouvement progresse | 4 images : le bras de travail passe de 179,7° à 53,3°, le bassin ne bouge pas (785 mm) |
| Matériel | haltère, banc et tapis dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot ; le banc reste dans le cadre (`extraBounds`) |
| Consignes = dessin | « le coude va vers la hanche » → coude à 566,2 mm ; « l'haltère remonte aux côtes » → 531,7 mm ; « le buste ne tourne pas » → tronc à 57,6° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `TORSO_COLLAPSE` : le buste pivote vers le côté tiré — déplacement maximal de **212,6** unités.
- `HIPS_SHOOT_UP` : le bassin se soulève, la poussée vient des jambes — déplacement maximal de **196,8** unités.
- `HALF_REP_PULL` : demi-tirage, l'haltère s'arrête sous la poitrine — déplacement maximal de **156,7** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (168 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> db_row`
