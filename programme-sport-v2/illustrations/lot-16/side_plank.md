# side_plank

**Guide animé — Gainage latéral.** Statut : *fait* (lot L-CL-61, lot 16).

- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/side_plank.json`
- **Cinématique** : `Lcl48GuideMotions.SidePlank` (2D) et `rig3d/Lcl61Motions3D.SidePlank3D` (3D)
- **Planches** : `side_plank-clair.png`, `side_plank-sombre.png`, `side_plank-vignette.png`

## Source

- **Catalogue du dépôt** (`content/src/main/resources/base-fr.json`, `side_plank`) — « Allongez-vous
  sur un côté. Posez le coude sous l'épaule, avant-bras au sol, genoux fléchis pour cette
  variante. Poussez sur l'avant-bras et sur les genoux pour décoller le bassin. Alignez épaules,
  bassin et genoux ; gardez le thorax orienté de côté, sans rouler vers l'avant. » — La variante
  **jambes tendues** est dessinée ici (le catalogue garde la variante genoux fléchis comme
  « plus facile »).
- **American Council on Exercise — *Side Plank*** — https://www.acefitness.org/resources/everyone/exercise-library/216/side-plank/ —
  appui de l'avant-bras, corps aligné de la tête aux pieds, maintien.

## Matériel

Un tapis de sol. Aucun lest, aucun banc : l'appui est l'avant-bras.

## Ce que le lot a corrigé

L'exercice était écrit au lot 4 (`Lcl48GuideMotions`) mais **jamais enregistré comme candidat** :
le lot 3 l'avait mis « à revoir » — « le gainage latéral ne tient pas les invariants 3D (contact de
l'avant-bras instable, cheville hors plage) : il faut un modèle dédié, coude au sol et jambes
tendue ». Trois défauts tenaient la figure :

| Défaut | Mesure | Correction |
|---|---|---|
| **Angle en radians** : `Vec.dir(TOP_DEG)` avec `TOP_DEG = 12f` prenait 12 radians (688°) | le bassin partait à 213 u au-dessus du sol, la jambe demandait 490 u pour 420 disponibles | `Vec.dir(deg(TOP_DEG))` : le bassin revient à 68 mm du sol et la jambe tient |
| **Jambe hors de portée** | la cheville à 1092 demandait 437 u (la jambe en fait 420) | cheville à 1074 : la jambe est tendue (flexion de genou 0,2°) |
| **Pied à plat sur un tibia horizontal** | flexion dorsale de cheville à -90° (plage : -60..45) | pied replié à 60°, orteils au sol : -25,5° |
| **Main posée trop près du coude** | le coude descendait 80 u **sous le sol** | la main est déduite du coude d'appui : le coude est à 36 mm du sol, l'avant-bras à plat |

Le **modèle 3D dédié** (`rig3d/Lcl61Motions3D.kt`) remplace l'ancien `SidePlank3D` du lot 4,
qui mettait les deux avant-bras au sol et les pieds **écartés** (une fente, pas un gainage de
côté) : l'avant-bras droit porte, la main libre est sur la hanche, les pieds sont superposés et
les contacts (coude, main, orteils) sont déclarés **au millimètre**.

## Angles clés par étape (mesurés sur le dessin, unités du rig ; 1 unité ≈ 1,915 mm)

| Étape | Ce qu'on voit | Mesures du guide (borne) |
|---|---|---|
| **0,00 — Départ** | Corps au repos sur le côté, avant-bras au sol, jambes tendues. | buste à **77,6°** de la verticale (60..90) ; bassin à **68,1 mm** du sol ; coude à **36,1 mm** ; main à **38,1 mm** |
| **0,50 — Bassin levé** | Le bassin se décolle, le corps se met en ligne. | bassin à **158,1 mm** du sol ; le buste n'a pas tourné |
| **1,00 — Maintien** | Épaules, bassin et genoux alignés, thorax de côté. | bassin à **248,1 mm** du sol (180..320) ; coude à **34,6 mm** (10..70) ; main à **38,1 mm** (15..80) ; pieds **794 mm** derrière le bassin (-900..-700) |
| **Descente** | Le bassin repose doucement. | retour aux valeurs du départ |

Moteur 3D au maintien : angle tronc–cuisse à **-15,5°**, genou à **0,2°** (tendu), flexion dorsale
de cheville à **-25,5°**. Aucun des invariants stricts du gréement n'est franchi.

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | le corps est de profil, l'avant-bras porte sous l'épaule, la main libre est sur la hanche |
| Le mouvement progresse | 3 images : le bassin passe de 68 mm à 248 mm du sol, les pieds ne bougent pas |
| Matériel | tapis seul, aucun objet inventé |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « le bassin décolle du sol » → 248,1 mm ; « l'avant-bras reste au sol » → coude à 34,6 mm ; « le buste reste incliné » → 77,6° |
| Clair / sombre, 640 px / 200 px | planches produites ; vignette lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

- `SAGGING_HIPS` : le bassin tombe vers le sol pendant le maintien — déplacement maximal de **46**
  unités.

## Tests

Le candidat est enregistré (`ExerciseMotions.CANDIDATES`, `Motions3D.CANDIDATES`), son guide JSON
existe (5 consignes mesurables) et il tient les invariants stricts du moteur 3D.

```
$ ./gradlew :exercise-visual-2027:test
BUILD SUCCESSFUL in 23m 10s
14 actionable tasks: 14 executed
```

**178 tests, 45 classes de test, 1 ignoré, 0 échec** (arbre neuf de la branche poussée).

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> side_plank`
