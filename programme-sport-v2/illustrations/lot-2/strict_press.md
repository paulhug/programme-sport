# strict_press

**Guide animé — strict_press.** Statut : *fait* (lot 2).

- **Défaut du lot L-CL-44 repris** : « La barre sort du cadre en haut et masque le visage en bas. »
- **Mouvement** : `Lcl37GuideMotions.kt` → `StrictPress` (2D) et `rig3d/Lcl37Motions3D.kt` → `StrictPress3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/strict_press.json`
- **Planches** : `strict_press-clair.png`, `strict_press-sombre.png`, `strict_press-vignette.png`

## Source

- **Kroell J, Mike J — *Strength & Conditioning Journal* 2017;39(6):70–75 (NSCA)** — https://journals.lww.com/nsca-scj/fulltext/2017/12000/exploring_the_standing_barbell_overhead_press.7.aspx — barre au départ sur les clavicules, coudes sous la barre et **légèrement en avant**, prise à largeur moyenne, appuis largeur d'épaules, **genoux tendus, aucun élan**, mandibule rétractée pour le passage de la barre, coudes en extension complète au verrouillage.
- **Paoli A, Marcolin G, Petrone N — *J Strength Cond Res* 2010;24(6):1578–1583** — https://pubmed.ncbi.nlm.nih.gov/20508462/ — l'amplitude la plus large (coude à 180°) augmente l'activation de tous les muscles mesurés.
- **Coratella G, et al. — *Front Physiol* 2022;13:825880** — https://pmc.ncbi.nlm.nih.gov/articles/PMC9354811/ — prise choisie pour que l'humérus à 90° corresponde à un coude à 90°.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Départ** | Barre aux épaules, coudes devant, gainage, jambes tendues. | tronc 0,4° de la verticale ; coude 148° (bras pliés devant) ; cheville à 868 (pieds à plat) ; barre 149 mm devant la ligne d'épaules |
| **0,50 — Poussée** | La barre monte devant le visage ; la tête passe sous la trajectoire. | le tronc reste vertical ; le poignet suit la barre |
| **0,75 — Au-dessus du front** | La barre passe au-dessus de la tête, les bras presque tendus. | bras presque tendus, poignets neutres |
| **1,00 — Verrouillage** | Bras tendus au-dessus de la tête, bassin neutre, sans cambrure. | coude 180° ; barre au-dessus de la tête ; le disque de loin est **entièrement dans le cadre** |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | genoux tendus, tronc vertical (0,4°), bassin neutre ; le passage de la barre se fait devant le visage |
| Le mouvement progresse | 4 images : la barre passe des épaules au-dessus de la tête |
| Matériel | la barre est lue par sa **jante** de disque et sa manchon : de profil, le disque plein effaçait le visage (rejet L-CL-44) ; la jante et le disque lointain tiennent dans le cadre |
| Cadrage | même échelle et même hauteur de sol que les autres planches ; le cadre a été élargi au-dessus de la tête (crochet `extraBounds`, sans effet sur les guides admis) |
| Consignes = dessin | « ventre gainé » → tronc 0,4° ; « appuis au sol » → talon à 0 mm du sol ; « trajectoire régulière » → barre 11 mm devant l'axe de l'épaule |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Élan des jambes (`KIPPING`) et cambrure au verrouillage (`LOCKOUT_HYPEREXTENSION`) : postures dessinées en rouge, très différentes de la posture juste.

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
