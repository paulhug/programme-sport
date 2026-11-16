# db_bench

**Guide animé — Développé couché aux haltères.** Statut : *fait* (lot L-CL-56).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/db_bench.json`
- **Cinématique** : `Lcl56GuideMotions.DbBench` / `rig3d.Lcl56Motions3D.DbBench3D`
- **Planches** : `db_bench-clair.png`, `db_bench-sombre.png`, `db_bench-vignette.png`

## Source

- **American Council on Exercise — *Dumbbell Bench Press*** — https://www.acefitness.org/resources/everyone/exercise-library/116/dumbbell-bench-press/ — « Lie on a flat bench with your feet planted firmly on the ground and your shoulders, back and head on the bench », « lower the dumbbells until you feel a stretch in your chest », « keep your wrists in line with your forearms ».
- **American Council on Exercise — *How to Do a Bench Press*** — https://www.acefitness.org/resources/everyone/exercise-library/49/bench-press/ — « Lower the bar toward your chest, keeping your elbows at about 45 to 70 degrees from your torso », « keep your feet firmly planted on the floor ».

## Matériel

Un banc stable, deux haltères de poids maîtrisé.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Allongé sur le banc, les fesses en contact, les haltères au-dessus de la poitrine. | coude à **179,7°** — les bras sont tendus ; épaule à 550 mm du sol ; bassin à **553,4 mm** (450..650) — les fesses sont sur le banc |
| **0,35 — Descente** | Les haltères descendent, les coudes légèrement tournés vers les hanches. | coude à 85,2° ; tronc à **89,6°** de la verticale (80..100) — le dos reste plaqué |
| **0,70 — Bas** | Les haltères marquent une pause au bas des pectoraux. | haltère à **748,4 mm** du sol (300..800) — au niveau du bas de la poitrine, pas plus bas |
| **1,00 — Poussée** | Les haltères remontent vers le départ, sans rebond. | coude à 29,6° ; le bassin ne bouge pas (553,4 mm) |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | allongé sur le banc, fesses en contact, pieds à plat au sol, haltères au-dessus de la poitrine puis au bas des pectoraux |
| Le mouvement progresse | 4 images : le coude passe de 179,7° à 29,6°, le bassin ne bouge pas d'une image à l'autre |
| Matériel | banc, sol et tapis dans le cadre, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot ; le banc reste dans le cadre (`extraBounds`) |
| Consignes = dessin | « au bas des pectoraux » → haltère à 748,4 mm ; « les fesses restent sur le banc » → 553,4 mm ; « le dos reste plaqué » → tronc à 89,6° de la verticale |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `HIPS_OFF_BENCH` : les fesses quittent le banc et le bassin s'enfonce — déplacement maximal de **54,0** unités.
- `LOCKOUT_HYPEREXTENSION` : le buste se redresse, les épaules montent vers les oreilles — déplacement maximal de **48,0** unités.
- `ROUNDED_BACK` : le bas du dos cambre — déplacement maximal de **48,0** unités.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (168 tests)
```

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> db_bench`
