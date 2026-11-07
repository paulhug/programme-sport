# bear_crawl

**Guide animé — bear_crawl.** Statut : *fait* (lot 1).

- **Défaut du lot L-CL-44 repris** : « Les genoux sont posés au sol […] et les trois étapes sont identiques : aucun déplacement. »
- **Mouvement** : `Lcl44GuideMotions.kt` → `BearCrawl` (2D) et `rig3d/Lcl44Motions3D.kt` → `BearCrawl3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/bear_crawl.json`
- **Planches** : `bear_crawl-clair.png`, `bear_crawl-sombre.png`, `bear_crawl-vignette.png`

## Source

- **Welsh Athletics & Sport Wales — *Movement Coaching Cards*, 2020** (fédération d'athlétisme) — https://www.welshathletics.org/image/Documents/Athlete%20Development%20Programme/Athlete%20Resources/Movement%20%20Coaching%20Cards%20Resource.pdf — genoux fléchis à 90° **directement sous les hanches**, bassin horizontal, dos plat, épaules au-dessus des mains, **diagonale main opposée + pied opposé**.
- **Hindle BR, Keogh JWL, Lorimer AV — *Sensors* 2020;20(16):4586** — https://pmc.ncbi.nlm.nih.gov/articles/PMC7472244/ — amplitude de hanche 33,3 ± 13,5°, de genou 40,0 ± 20,4°, longueur de foulée 0,515 ± 0,157 m, temps de foulée 1,912 ± 0,479 s.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Appui quatre points** | Mains sous les épaules, pointes au sol, dos plat. | tronc 82,4° de la verticale (7,6° de l'horizontale) ; coude 174° (bras quasi tendu) ; genou 78° ; genou à 250 mm du sol (genoux décollés) |
| **0,25 — Main proche en avant** | La main proche avance (pivot du poignet), le pied loin reste en appui : première diagonale. | même tronc ; coude 157° pendant l'appui ; genou 87° ; cheville à 830 (pointe au sol) |
| **0,50 — Pas croisé** | L'autre diagonale avance : la main loin et le pied proche. | tronc 82,4° ; coude 174° ; genou 78° ; le bassin a avancé de 39 unités (7,5 cm) |
| **0,75 — Transfert** | Le poids passe sur les appuis qui viennent d'avancer. | coude 180° ; genou 68° ; cheville à 816 (pied en appui) |
| **1,00 — Appui suivant** | Le corps a avancé d'un pas : nouveaux appuis au sol. | mêmes appuis qu'à 0,00 mais bassin avancé de 78 unités (15 cm) |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | genoux à 250 mm du sol (décollés) ; épaule à l'aplomb du poignet ; tibia quasi vertical ; dos plat |
| Le mouvement progresse | 5 images distinctes : la diagonale change de côté à 0,50 et le bassin avance de 15 cm sur le cycle |
| Matériel | tapis et sol : rien d'autre, tout est dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot (cadre 4:3, sol au même niveau) |
| Consignes = dessin | « dos plat » → tronc 82° de la verticale ; « genoux hors sol » → 250 mm au-dessus du sol ; « diagonale » → main/pied opposés |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible (les appuis et le dos se voient) |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Genoux qui tombent (`SAGGING_HIPS`) et bassin en pointe (`PIKED_HIPS`) : postures dessinées en rouge, franchement différentes de la posture juste (déplacement du bassin de 41 et 45 unités, très au-dessus du seuil de 12).

## Tests

```
$ ONLY=exercise-visual-2027 tools/v2/harness.sh test
OK (163 tests)
```

Les tests d'admission des guides passent tous, dont :
- `Lcl37GuideMotionsTest.candidateDrawingObeysItsOwnCues` — les consignes mesurées de ce guide
  sont dans leurs bornes ;
- `Lcl37GuideMotionsTest.candidateDeclaredFaultsAreDrawableAndDiffer` — chaque erreur dessinée
  est déplacée de plus de 12 unités par rapport à la posture juste ;
- `Lcl44GuidesTest` / `Lcl43GuidesTest` / `Lcl45GuidesTest` / `Lcl46GuidesTest` — invariants 3D
  stricts (os, contacts, symétrie, amplitude des articulations) sur toute la répétition ;
- `CandidateGuides3DTest` — la cheville et les épaules restent dans leurs plages.

*Commande de rendu des planches :*
`tools/v2/harness.sh run com.programmesport.visual.GuideCandidateThemePreviews <sortie> <id>`
(ou `MinimaxSheet`, qui ajoute les postures fautives et la vignette 200 px).
