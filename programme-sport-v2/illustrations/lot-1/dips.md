# dips

**Guide animé — dips.** Statut : *fait* (lot 1).

- **Défaut du lot L-CL-44 repris** : « La position basse est déformée (buste replié, jambes projetées). »
- **Mouvement** : `Lcl37GuideMotions.kt` → `Dips` (2D) et `rig3d/Lcl37Motions3D.kt` → `Dips3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/dips.json`
- **Planches** : `dips-clair.png`, `dips-sombre.png`, `dips-vignette.png`

## Source

- **McKenzie AK, Crowley-McHattan ZJ, Meir R, Whitting J, Volschenk W — *Int J Environ Res Public Health* 2022;19(20):13211** — https://pmc.ncbi.nlm.nih.gov/articles/PMC9603242/ — inclinaison antérieure du thorax depuis la verticale : barre 37,25° (banc 12,61°) ; extension d'épaule au point bas 78,20°.
- **McKenzie AK, et al. — *Int J Environ Res Public Health* 2022;19(21):14390** — https://pmc.ncbi.nlm.nih.gov/articles/PMC9659300/ — flexion de coude : pic 114,63° ; départ 18,20° ; extension d'épaule maximale 115,88°.
- **McKenzie AK, et al. — *Strength Cond J* 2021;43(1):93–100** — https://journals.lww.com/nsca-scj/Abstract/2021/02000/Glenohumeral_Extension_and_the_Dip__Considerations.9.aspx — la position basse est une position d'extension gléno-humérale « potentiellement vulnérable » : la profondeur se limite à la sensation d'étirement, pas à un angle.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Verrouillage** | Bras tendus, épaules basses, corps gainé entre les barres. | tronc 2,4° de la verticale ; coude 137° ; genou 100° ; cheville à 694 |
| **0,30 — Descente** | Coudes vers l'arrière, le torse s'incline vers l'avant. | tronc 3,3° ; coude 98° ; genou 93° ; cheville à 724 |
| **0,65 — Descente basse** | Le corps descend entre les barres, les coudes fléchissent. | tronc 16,1° ; coude 45° ; genou 76° ; cheville à 764 (les pieds quittent le sol) |
| **1,00 — Bas** | Épaules au niveau des coudes ou juste au-dessus, bassin sous les genoux. | tronc 34,6° de la verticale (≈ 37° publiés) ; coude 32° ; genou 48° ; cheville à 779, l'avant-pied à ~10 cm du sol |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | pieds hors sol à toutes les phases (cheville ≥ 694) ; torse à 34,6° au bas, conforme aux 37° publiés ; épaules au niveau des coudes |
| Le mouvement progresse | 4 images : la descente est continue, le torse s'incline et les genoux se replient |
| Matériel | deux barres parallèles + sol : tout est dans le cadre, la barre ne sort plus du cadre en haut |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « regard stable » → les épaules restent 149 mm devant les barres au bas ; « ventre gainé » → tronc 2,4° au départ ; « trajectoire régulière » → poignets à 34 mm de la barre |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Élan des jambes (`KIPPING`) : les jambes sont lancées vers l'avant, posture dessinée en rouge.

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
