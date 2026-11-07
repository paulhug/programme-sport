# walk

**Guide animé — walk.** Statut : *fait* (lot 3).

- **Modèle copié** : Marche facile — modèle : `Farmer` (même cycle d'appuis, sans charge aux mains).
- **Guide JSON** : `exercise-visual-2027/src/main/resources/guides/walk.json`
- **Planches** : `walk-clair.png`, `walk-sombre.png`, `walk-vignette.png`

## Source

- **Welsh Athletics & Sport Wales — *Movement Coaching Cards*, 2020** — https://www.welshathletics.org/image/Documents/Athlete%20Development%20Programme/Athlete%20Resources/Movement%20%20Coaching%20Cards%20Resource.pdf — posture de marche, regard devant, bassin qui progresse.
- **Hindle BR, Keogh JWL, Lorimer AV — *Sensors* 2020;20(16):4586** — https://pmc.ncbi.nlm.nih.gov/articles/PMC7472244/ — longueur de foulée 0,515 ± 0,157 m, temps de foulée 1,912 ± 0,479 s (données de marcheDynamic).
- **ACSM — *Guidelines for Exercise Prescription*** — la marche est l'échauffement de référence : allure modérée, pasRegular, respiration libre.

## Angles clés par étape (mesurés sur le dessin, unités du rig)

| Étape | Ce qu'on voit | Angles et appuis |
|---|---|---|
| **0,00 — Appui gauche** | Un pied devant, l'autre derrière, le bassin commence son cycle. | tronc 0,4° de la verticale ; genou 139° (jambe d'appui quasi droite) ; talon à 0 mm du sol ; cheville à 119 mm |
| **0,50 — Appui droit** | Le pied proche avance, le bassin progresse. | le bassin avance de 88 mm ; les genoux alternent (139° / 129°) |
| **1,00 — Fin de cycle** | Même appui qu'au départ, le corps a avancé d'un pas. | le bassin a avancé de 176 mm ; le talon reste à 0 mm du sol |

## Grille de contrôle

| Critère | Constat |
|---|---|
| Anatomie juste à chaque étape | talon au sol à chaque appui (0 mm) ; le buste reste vertical (0,4°) ; le genou de la jambe qui porte se déverrouille |
| Le mouvement progresse | 3 images : le bassin avance de 176 mm sur le cycle, les appuis s'inversent |
| Matériel | aucun : le sol et la trajectoire sont dessinés |
| Cadrage | même échelle et même hauteur de sol que les autres planches du lot |
| Consignes = dessin | « tronc vertical » → 0,4° de la verticale ; « pas posés à plat » → talon à 0 mm ; « jambe qui se déverrouille » → alignement de 138 mm |
| Clair / sombre, 640 px / 200 px | planche claire et sombre vérifiées ; la vignette 200 px reste lisible |

**Ligne de grille : 6/6.**

## Erreurs dessinées

Buste qui part en avant (`TORSO_COLLAPSE`) : posture dessinée en rouge, le tronc bascule de 20°.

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
