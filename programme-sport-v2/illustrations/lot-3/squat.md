# squat

**Guide animé — squat.** Statut : *fait* (lot 3).

- **Modèle copié** : Squat au poids du corps — modèle : `GobletSquat` (même cinématique, sans charge tenue devant).
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/squat.json`
- **Planches** : `squat-clair.png`, `squat-sombre.png`, `squat-vignette.png`

## Source

- **Mackey ER, Riemann BL — *Int J Exerc Sci* 2021;14(1):533–543** — https://pmc.ncbi.nlm.nih.gov/articles/PMC8136570/ — genou avant ≈ 90° au point bas (96° mesuré).
- **Straub RK, Powers CM — *Int J Sports Phys Ther* 2024;19(4):490–501** — https://pmc.ncbi.nlm.nih.gov/articles/PMC10987311/ — charge antérieure = tronc plus vertical ; tronc dépassant le tibia de plus de 8°, la flexion de hanche domine ; descendre au-delà de l'amplitude de hanche disponible provoque une rétroversion du bassin.
- **ACE Fitness — *Exercise Library*, Goblet Squat** — https://www.acefitness.org/resources/everyone/exercise-library/362/goblet-squat/ — descendre jusqu'à ce que les hanches soient sous les genoux, pieds à plat, appui réparti sur tout le pied.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Debout** | Pieds à largeur confortable, appui sur tout le pied, ventre gainé. | tronc 3,6° de la verticale ; genou 153° (jambe presque droite) ; talon à 0 mm du sol ; cheville à 119 mm |
| **0,35 — Descente** | Les hanches reculent, les genoux plient dans l'axe des pieds. | tronc 7,9° ; genou 135° ; le bassin descend de 38 mm |
| **0,70 — Descente basse** | Le genou passe sous la hanche, le torse s'incline. | tronc 17,6° ; genou 111° ; tibia à 40° de la verticale |
| **1,00 — Bas** | Le torse reste contrôlé, les talons au sol, le genou à angle droit. | tronc 31,6° ; genou 85° (soit ≈ 95° de flexion, valeur publiée 96°) ; talon à 0 mm ; cheville à 119 mm |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | talon avant au sol à toutes les phases (0 mm) ; genou ≈ 95° de flexion au bas ; le tibia reste sous 45° de la verticale (la cheville ne sort pas de sa plage) |
| Le mouvement progresse | 7 images : le genou passe de 153° à 85°, le bassin descend de 122 mm |
| Matériel | aucun : c'est un mouvement au poids du corps, le sol est dessiné |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « appuis au sol » → talon à 0 mm ; « buste légèrement penché » → 17,6° à mi-course ; « profondeur contrôlée » → genou à 387 mm du sol |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Talons décollés (`HEELS_UP`) et buste qui plonge (`TORSO_COLLAPSE`) : postures dessinées en rouge, très différentes de la posture juste.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les tests d'admission passent : `Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues` (les trois
consignes mesurées de ce guide sont dans leurs bornes), `candidateDeclaredFaultsAreDrawableAndDiffer`
(l'erreur dessinée est déplacée de plus de 12 unités), `CandidateGuides3DTest` (os, symétrie,
amplitude des articulations sur toute la répétition) et `Lcl46GuidesTest` (cohérence des candidats).

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> <id>`
