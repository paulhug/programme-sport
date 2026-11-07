# dead_hang

**Guide animé — dead_hang.** Statut : *fait* (lot 1).

- **Défaut du lot L-CL-44 repris** : « Les genoux sont pliés et les pieds posés sur un plot : ce n'est pas une suspension. »
- **Mouvement** : `Lcl42GuideMotions.kt` → `DeadHang` (2D) et `rig3d/Lcl42Motions3D.kt` → `DeadHang3D`
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/dead_hang.json`
- **Planches** : `dead_hang-clair.png`, `dead_hang-sombre.png`, `dead_hang-vignette.png`

## Source

- **Ganderton C (Swinburne) & Warby S (La Trobe) — *The Conversation*, 21 avril 2023** — https://www.swinburne.edu.au/news/2023/04/what-are-dead-hangs-what-are-the-shoulder-pain-risks-and-how-do-i-do-them-safely/ — commencer par des prises de 10 s ; ne pas se laisser trop fatiguer (la stabilité de l'épaule baisse avec la fatigue) ; garder un tonus actif des épaules ; monter sur la barre plutôt que sauter.
- **Prinold JAI, Bull AMJ — *J Sci Med Sport* 2016;19(8):629–635** — https://pmc.ncbi.nlm.nih.gov/articles/PMC4916995/ — course scapulaire 22° en prise pronation à largeur d'épaules (17° en supination, 10° en prise large) ; prise large = 90° d'abduction + 45° de rotation externe.
- **Exel J, et al. — *Front Sports Act Living* 2023;5:1251089** — https://pubmed.ncbi.nlm.nih.gov/37927449/ — l'extension complète du coude (0°) minimise le moment de flexion d'épaule par rapport à un coude fléchi à 90° ou 135°.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Suspension** | Bras tendus, prise fermée, corps immobile sous la barre. | tronc 0,4° de la verticale ; coude 180° (extension complète) ; genou 168° ; cheville à 797 (pied à 225 mm du sol) |
| **0,50 — Maintien** | Épaules actives (loin des oreilles), pieds hors sol. | identique : l'exercice est un maintien, pas un mouvement |
| **1,00 — Maintien** | Même ligne : isométrie, pas de balancement. | identique |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | corps parfaitement vertical, jambes tendues, coude en extension complète (0° de flexion), pieds à 225 mm du sol |
| Le mouvement progresse | maintien : les images sont identiques, c'est normal (c'est le seul exercice du lot qui est un maintien) |
| Matériel | barre fixe murale et sol : la marche d'accès a été retirée, elle se lisait comme un appui des pieds |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « suspension active » → coude 180° et tronc vertical ; « pieds hors sol » → cheville à 225 mm du sol ; « corps gainé » → tronc 0,4° |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible (la barre et le sol se voient) |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Épaules passives remontées sous la barre (`HEAD_DROPPED`) et balancement du corps (`KIPPING`) : postures dessinées en rouge.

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
