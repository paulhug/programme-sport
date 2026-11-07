# goblet_squat

**Guide animé — goblet_squat.** Statut : *fait* (lot 2).

- **Défaut du lot L-CL-44 repris** : Admis au lot L-CL-46 (« la charge reste contre la poitrine, la descente est progressive, le buste droit ») ; le guide manquait encore à la V2.
- **Mouvement** : `Lcl37GuideMotions.kt` → `GobletSquat` (2D) et `rig3d/Lcl37Motions3D.kt` → `GobletSquat3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/goblet_squat.json`
- **Planches** : `goblet_squat-clair.png`, `goblet_squat-sombre.png`, `goblet_squat-vignette.png`

## Source

- **Collins KS, Klawitter LA, Waldera RW, Mahoney SJ, Christensen BK — *J Strength Cond Res* 2021;35(10):2661–2668** — https://journals.lww.com/nsca-jscr/fulltext/2021/10000/differences_in_muscle_activity_and_kinetics.1.aspx — charge tenue à deux mains contre la poitrine (paumes vers le haut).
- **Straub RK, Powers CM — *Int J Sports Phys Ther* 2024;19(4):490–501** — https://pmc.ncbi.nlm.nih.gov/articles/PMC10987311/ — charge antérieure = tronc plus vertical ; si le tronc dépasse le tibia de plus de 8°, la flexion de hanche domine ; descendre au-delà de l'amplitude de hanche disponible provoque une rétroversion du bassin.
- **ACE Fitness — *Exercise Library*, Goblet Squat** — https://www.acefitness.org/resources/everyone/exercise-library/362/goblet-squat/ — coudes collés aux côtes, descendre jusqu'à ce que les hanches soient sous les genoux.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Debout** | Charge contre la poitrine, coudes bas, pieds à largeur d'épaules. | tronc 7,6° de la verticale ; genou 156° (jambe presque droite) ; talon à 0 mm du sol |
| **0,50 — Descente** | Hanches entre les genoux, torse plus vertical qu'au squat arrière. | tronc 13,6° ; genou 105° ; le bassin descend de 81 unités (15 cm) |
| **1,00 — Bas** | Profondeur contrôlée, charge toujours contre le sternum. | tronc 19,6° de la verticale ; genou 76° (soit ≈ 104° de flexion) ; talon à 0 mm du sol ; la kettlebell reste à 50–120 mm sous les mains |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | talon avant au sol à toutes les phases (0 mm d'écart) ; le torse reste plus vertical qu'au squat arrière |
| Le mouvement progresse | 3 images : le genou passe de 156° à 76°, le bassin descend de 15 cm |
| Matériel | une kettlebell tenue contre la poitrine : le bouleau reste à portée des mains |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « appuis au sol » → talon à 0 mm ; « regard stable » → le genou passe 172 mm sous le bassin ; « ventre gainé » → tronc 34,6° au bas |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Talons décollés (`HEELS_UP`) et dos arrondi (`ROUNDED_BACK`) : postures dessinées en rouge.

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les tests d'admission des guides passent tous : consignes mesurées dans leurs bornes
(`Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues`), erreurs dessinées et visibles
(`candidateDeclaredFaultsAreDrawableAndDiffer`), invariants 3D stricts sur toute la répétition
(`CandidateGuides3DTest`, `Lcl43GuidesTest`, `Lcl45GuidesTest`, `Lcl46GuidesTest`).

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.MinimaxSheet <sortie> <id>`
