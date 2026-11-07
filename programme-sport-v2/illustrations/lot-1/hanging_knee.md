# hanging_knee

**Guide animé — hanging_knee.** Statut : *fait* (lot 1).

- **Défaut du lot L-CL-44 repris** : « Au départ, les pieds touchent le sol alors qu'on est suspendu à la barre. »
- **Mouvement** : `Lcl44GuideMotions.kt` → `HangingKnee` (2D) et `rig3d/Lcl44Motions3D.kt` → `HangingKnee3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/hanging_knee.json`
- **Planches** : `hanging_knee-clair.png`, `hanging_knee-sombre.png`, `hanging_knee-vignette.png`

## Source

- **NSCA — *Developing the Core* (Willardson), Human Kinetics, 1ʳᵉ éd. 2013 / 2ᵉ éd. 2025** — https://www.nsca.com/store/product-detail/BOOK/14179/9781718220386 — suspendre le corps **complètement tendu, les pieds ne touchent pas le sol** ; monter lentement les genoux vers la poitrine ; contrôle du mouvement, jamais de balancement.
- **Escamilla RF, Babb E, DeWitt R, et al. — *Physical Therapy* 2006;86(5):656–671** — https://academic.oup.com/ptj/article-abstract/86/5/656/2857416 — flexion de hanche maximale 125–135°, flexion de genou 125–135°, **bassin rétroversé** en haut.
- **NCSF — *Common Errors in Abdominal Training*** — https://www.ncsf.org/blog/4-commonerrorsinabdominaltraining — une flexion de hanche limitée à 90° fait domine les fléchisseurs de hanche ; il faut les genoux **à la poitrine** et une bascule postérieure du bassin.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Suspension** | Corps immobile sous la barre, bras tendus, pieds hors sol. | tronc 0,4° de la verticale ; coude 180° (bras tendus, pas une traction) ; genou 168° ; cheville à 797 (pied à 225 mm du sol) |
| **0,25 — Genoux montent** | Les genoux montent devant, le bassin accompagne, sans élan. | coude 180° ; genou 156° ; cheville à 780 |
| **0,50 — Genoux devant** | Les genoux sont à la hauteur du bassin. | genou 129° ; cheville à 667 ; le genou passe 226 mm **au-dessus** du bassin (flexion de hanche ≈ 120°) |
| **0,75 — (montée haute)** | Le bassin bascule en arrière, la poitrine se plie. | genou 102° ; cheville à 498 |
| **1,00 — Haut** | Genoux vers la poitrine, bassin basculé en arrière. | genou 90° ; cheville à 421 (pieds au-dessus du niveau des hanches) |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | bras tendus (coude 180° à toutes les phases) ; tronc vertical ; les pieds ne touchent jamais le sol |
| Le mouvement progresse | 4 images : la montée du genou est visible d'une étape à l'autre (168° → 90°) |
| Matériel | barre fixe murale : entièrement dans le cadre, le sol est dessiné plus bas |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « pieds hors sol » → cheville à 225 mm du sol au départ ; « genoux devant » → genou 226 mm au-dessus du bassin ; « pas une traction » → coude 180° |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Amplitude coupée (`HALF_REP_PULL`) et balancement (`KIPPING`) : postures dessinées en rouge, le buste part et les genoux ne montent pas.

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
