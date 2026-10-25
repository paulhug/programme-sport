# Preuves — moteur de figures du 25 octobre 2026 (Code)

Rendus générés par `FrontEquipment2027Test` (moteur `6ade9e18`), puis convertis en PNG (Chromium, 640 × 480).

Sélection versionnée, dans `docs/contracts/previews/` :
- `moteur-figures-<id>-{light,dark}.png` : l'étape 1 de chaque scénario ;
- `moteur-figures-turkish_getup-top-light.png` : l'étape 0 du lever turc, vue de dessus ;
- `moteur-figures-contre-*.png` : les contre-exemples.

Les PNG de `docs/evidence/` sont ignorés par le `.gitignore` du dépôt. Le jeu complet se régénère avec
`./gradlew :exercise-visual-2027:test --tests '*FrontEquipment2027Test*'` (SVG dans
`exercise-visual-2027/build/front-equipment/`).

Pour chaque scénario, le jeu complet contient :
- les étapes `<id>-light-<i>.png` et `<id>-dark-<i>.png` ;
- les vignettes `<id>-light-thumb.png` et `<id>-dark-thumb.png` ;
- les contre-exemples refusés `contre-<code>-…`, dessinés malgré leur refus pour la relecture.

Ce sont des démonstrations du moteur, pas des postures admises. Grokbot écrit, relit et admet les figures
(`SYNTHESIS_UNREVIEWED`, aucune relecture professionnelle).

| Contrôle | Résultat |
| --- | --- |
| `:exercise-visual-2027:test` | 99 tests, 0 échec |
| `AuthoredPixelLock2027Test` | 1 486 images historiques identiques octet pour octet |
| `AuthoredRenderLock2027Test` | verrous L-CL-22 à L-CL-34 inchangés |
| `AuthoredCompatProbe2027Test` sur les 9 postures L-CL-36 (`grokbot/croquis-20261025` @ `6057f723`) | 72 images identiques au moteur `125d807c` |
| `AuthoredCompatProbe2027Test` sur les scènes d'essai du lot B | 22 images identiques |

Le premier contrôle de compatibilité a été lancé avec `AUTHORED_COMPAT_DIR=<copie des 9 JSON>`. Sa référence a été
calculée avec le moteur d'avant l'extension, avant toute modification.
