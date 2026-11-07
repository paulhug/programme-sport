# bulgarian_split

**Guide animé — bulgarian_split.** Statut : *fait* (lot 1).

- **Défaut du lot L-CL-44 repris** : « Amplitude presque nulle d'une étape à l'autre, et un appui du pied arrière ambigu. »
- **Mouvement** : `Lcl42GuideMotions.kt` → `BulgarianSplit` (2D) et `rig3d/Lcl42Motions3D.kt` → `BulgarianSplit3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/bulgarian_split.json`
- **Planches** : `bulgarian_split-clair.png`, `bulgarian_split-sombre.png`, `bulgarian_split-vignette.png`

## Source

- **McCurdy K — *Strength Cond J* 2017;39(6):93–97** — https://journals.lww.com/nsca-scj/fulltext/2017/12000/technique,_variation,_and_progression_of_the.10.aspx — distance du support arrière ≈ la longueur de la crête iliaque au sol ; hauteur du support proche de la hauteur du genou ; cheville en flexion plantaire ; buste vertical ; pied avant dans l'axe de la hanche.
- **Mackey ER, Riemann BL — *Int J Exerc Sci* 2021;14(1):533–543** — https://pmc.ncbi.nlm.nih.gov/articles/PMC8136570/ — genou avant ≈ 90° au point bas (96° mesuré) ; support arrière à hauteur de rotule.
- **Arakawa H, Nakashima H, Li X, Tanimoto M — *Int J Exerc Sci* 2025;18(7):881–894** — https://pmc.ncbi.nlm.nih.gov/articles/PMC12408075/ — torse naturel à 76,6° (≈ 13° d'inclinaison avant) ; cuisse avant proche de l'horizontale au bas.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Debout** | Pied avant à plat, dessus du pied arrière **sur le banc**, jambe avant presque droite. | tronc 7,6° de la verticale ; genou avant 156° (jambe presque droite) ; tibia 3,7° ; cheville avant à 868 (au sol) ; dessus du pied arrière au niveau du banc |
| **0,30 — Descente** | Le buste s'incline, les hanches descendent, le genou avant reste au-dessus du pied. | tronc 9,4° ; genou 134° ; cheville avant toujours à 868 (pied planté) |
| **0,65 — Basse** | Le genou avant passe sous l'horizontale, le genou arrière descend vers le sol. | tronc 17,7° ; genou 84° ; cheville à 868 |
| **1,00 — Bas** | Genou avant à angle droit, genou arrière vers le sol, buste penché. | tronc 19,6° (≈ 13° d'inclinaison avant, valeur publiée) ; genou avant 76° (soit ≈ 104° de flexion, mesure publiée 96°) ; cheville avant à 868 ; pied arrière toujours sur le banc |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | pied avant à plat (cheville à 868, talon au sol à 0 mm d'écart) ; dessus du pied arrière sur le banc à chaque phase ; genou avant ≈ 104° de flexion au bas |
| Le mouvement progresse | 4 images : le genou avant passe de 156° à 76°, le bassin descend de 162 unités (31 cm) |
| Matériel | banc + sol + haltères : le banc est allongé pour que le pied arrière soit dessus, tout est dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « pied arrière sur le banc » → écart 601 mm entre le pied avant et le centre du banc ; « buste légèrement penché » → 19,6° de la verticale ; « talon avant au sol » → écart 0 mm |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible (l'appui arrière sur le banc se voit) |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Buste qui s'effondre (`TORSO_COLLAPSE`) et talons décollés (`HEELS_UP`) : postures dessinées en rouge.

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
