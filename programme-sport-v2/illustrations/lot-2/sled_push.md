# sled_push

**Guide animé — sled_push.** Statut : *fait* (lot 2).

- **Défaut du lot L-CL-44 repris** : « Les trois étapes sont identiques : aucune foulée. »
- **Mouvement** : `Lcl45GuideMotions.kt` → `SledPush` (2D) et `rig3d/Lcl45Motions3D.kt` → `SledPush3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/sled_push.json`
- **Planches** : `sled_push-clair.png`, `sled_push-sombre.png`, `sled_push-vignette.png`

## Source

- **Cahill MJ, Cronin JB, Oliver JL, Clark KP, Cross MR, Lloyd RS — *Strength & Conditioning Journal* 2019;41(4):94–104 (NSCA)** — https://journals.lww.com/nsca-scj/Abstract/2019/08000/Sled_Pushing_and_Pulling_to_Enhance_Speed.9.aspx — par rapport au tirage, la poussée a **plus d'inclinaison avant et plus de flexion de genou** à charge égale ; charge réduite dès que la technique se dégrade.
- **Cahill MJ, et al. — *J Strength Cond Res* 2021;35(11):3084–3089** — https://journals.lww.com/nsca-jscr/Fulltext/2021/11000/Sled_Push_Load_Velocity_Profiling_and_Implications.16.aspx — relation charge–vitesse de la poussée de traîneau.
- **NCSF — *Drag Training Essentials*** — https://www.ncsf.org/blog/172-drag-training-essentials-for-optimal-improvements-in-speed — « position de poussée à mi-hauteur ; les traîneaux bas provoquent une flexion excessive du tronc » ; courses de genou complètes.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Appui gauche** | Mains aux montants, tronc incliné, pied gauche (loin) devant ; le traîneau est déjà engagé. | tronc 47,6° de la verticale ; mains à 996 mm des montants ; le bassin est à 51 mm du pied porteur |
| **0,50 — Appui droit** | Pied droit (proche) pousse ; le traîneau avance avec le corps. | même inclinaison ; le corps a avancé d'un pas (la longueur du pas passe de 38 à 58 unités) |
| **0,75 — Transfert** | Le poids passe sur le pied qui vient de pousser. | les appuis se inversent ; le traîneau avance avec le corps |
| **1,00 — Appui gauche** | Cycle : même appui qu'au départ, le corps et le traîneau ont avancé. | le nez du châssis a avancé de plus de 100 unités sur le cycle |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | mains aux montants et bras quasi tendus (65° d'écart coude–poignet), tronc incliné de 47,6°, appuis sur l'avant-pied |
| Le mouvement progresse | 4 images : le corps avance de 116 unités (22 cm) sur le cycle et les appuis s'inversent |
| Matériel | le châssis, les montants et les disques sont dans le cadre, au sol |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « mains aux montants » → 996 mm d'écart ; « tronc incliné d'un bloc » → 47,6° ; « pieds qui poussent le sol » → 51 mm |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Dos arrondi (`ROUNDED_BACK`) et tronc qui s'effondre (`TORSO_COLLAPSE`) : postures dessinées en rouge.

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
