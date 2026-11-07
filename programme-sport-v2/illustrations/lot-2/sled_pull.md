# sled_pull

**Guide animé — sled_pull.** Statut : *fait* (lot 2).

- **Défaut du lot L-CL-44 repris** : « Corde illisible (deux lignes) et aucune progression entre les étapes. »
- **Mouvement** : `Lcl45GuideMotions.kt` → `SledPull` (2D) et `rig3d/Lcl45Motions3D.kt` → `SledPull3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/sled_pull.json`
- **Planches** : `sled_pull-clair.png`, `sled_pull-sombre.png`, `sled_pull-vignette.png`

## Source

- **Cahill MJ, et al. — *Strength & Conditioning Journal* 2019;41(4):94–104 (NSCA)** — https://journals.lww.com/nsca-scj/Abstract/2019/08000/Sled_Pushing_and_Pulling_to_Enhance_Speed.9.aspx — position de sport, buste légèrement incliné, **bras tendus**, pas courts et rapides, tirer l'omoplate vers l'arrière et le bas.
- **Howard R, Bos A, Alvar B, Mike J — *TSAC Report* n° 45 (NSCA), février 2017** — https://www.nsca.com/globalassets/education/tsac-report/tsac-report-45.pdf — « ne laisse jamais la sangle se détendre », « regards devant, pas vers le sol ».
- **Bentley I, Atkins SJ, Edmundson CJ, Metcalfe J, Sinclair JK — *J Strength Cond Res* 2016;30(3):768–776** — https://pubmed.ncbi.nlm.nih.gov/26332776/ — l'attache à la taille donne +22,5 % d'impulsion horizontale nette contre +17,5 % aux épaules.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Main avant** | Main proche avancée sur la corde, main loin ramenée près du flanc ; genoux souples. | tronc 0,4° de la verticale ; les mains à 410 mm l'une de l'autre en hauteur ; le mou de la corde tombe derrière |
| **0,30 — Échange** | La main loin avance, la main proche ramène ; le mou tombe derrière, hors des pieds. | les mains s'inversent ; la corde est une seule ligne lisible |
| **0,65 — Pas suivant** | Les jambes alternent, le traîneau continue de se rapprocher. | les chevilles alternent de 34 unités d'avant en arrière ; le traîneau a reculé de 95 unités |
| **1,00 — Main avant** | Retour du cycle hand-over-hand ; le traîneau s'est rapproché d'un bon pas. | la corde reste une ligne unique ; les pieds ont changé d'appui |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | tronc vertical et gainé, genoux souples, traction main-over-main, pieds hors de la corde |
| Le mouvement progresse | 4 images : les mains s'inversent, les jambes alternent, le traîneau se rapproche de 95 unités (18 cm) |
| Matériel | corde, châssis et plateaux : tout est dans le cadre ; la corde est **une seule ligne** (deux lignes illisibles = rejet L-CL-44) |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « debout, genoux souples » → 410 mm ; « tronc vertical gainé » → 0,4° ; « dos neutre » → 0,4° |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Se pencher en arrière (`TORSO_COLLAPSE`) et dos arrondi (`ROUNDED_BACK`) : postures dessinées en rouge.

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
