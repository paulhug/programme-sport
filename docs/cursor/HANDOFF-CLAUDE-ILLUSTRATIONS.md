# HANDOFF Claude → Cursor — langage d'illustration 2027 généralisé (premier lot) et méthode d'extension

> **SUPERSEDED (L-CL-22, 17 octobre 2026)** : la conversion décrite au §2 n'est plus montrée. Ce qui est montré est décidé par le registre de revue : [HANDOFF-CLAUDE-ILLUSTRATIONS-V2](HANDOFF-CLAUDE-ILLUSTRATIONS-V2.md).

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non intégré**.
Les guides (`bench`, `deadlift`, `pullup`, `pushup`, `back_squat`), l'anatomie et les textes pédagogiques ne sont pas
modifiés.

## 1. Constat (bêta 0.46, retour propriétaire)

Le nouveau langage visuel n'existe que sur les cinq guides : personnage 2027 calculé par un gréement (os canoniques,
cinématique inverse, mains et pieds, muscles colorés depuis l'anatomie), dessiné en opérations neutres. Les 196 autres
exercices montrent l'ancienne **planche de poses** (11 points par image, athlète violet, flèches cuivre) : deux
langages côte à côte, la « pompe au mur » juste à côté de la « pompe ».

Systèmes existants : `exercise-visual-2027` (guides : `ExerciseMotion`, `Motion3D`, `guides/<id>.json`,
`GuideThumbnails`) ; `CatalogueSketches.kt` / `ExerciseDetails.kt` / `MoreSketches.kt` (planches des 201 exercices) ;
`ExerciseAnatomyFigure2027` (carte des muscles, tout le catalogue) ; `exercise-media-v2` (manifeste sans médias, non
relié à l'application).

## 2. Ce qui est livré — niveau A, premier lot (CL-18)

**La planche redessinée avec le personnage 2027** (`SketchRig2027`, `exercise-visual-2027`) : mêmes os, même corps,
mêmes mains et pieds, même sol et tapis, mêmes teintes de muscles que les guides — **sans rien ajouter** (aucune
amplitude, aucun repère, aucun conseil : la planche dit ce qu'elle disait). Contrat EXERCISE-VISUALS-2027 §5 :
« convertir les poses des planches en angles et les redessiner avec ce gréement ».

| Règle | Comment |
| --- | --- |
| Les os ne s'allongent jamais | angles repris de la planche ; longueurs canoniques (`Bones`) ; pieds et mains = cibles de cinématique inverse à deux os |
| Un pied au sol reste au sol | échelle calculée pour que chaque pied au sol soit à portée (97 % de la jambe) ; corps debout : bassin le plus haut ≈ jambe tendue ; à genoux, couché : échelle de la jambe |
| Une main au mur reste au mur | le mur est placé là où les mains l'atteignent dans **toutes** les images, puis chaque main y est visée |
| Un corps couché a une épaisseur | bassin et épaules au-dessus du sol |
| Dos au sol = poitrine vers le haut | **déclaré** par exercice (`SketchFigureCache.SUPINE`, une planche ne dit pas où regarde le visage) ; tête à gauche comme le développé couché |
| Rien n'est inventé hors du plan | tête en bas, assis au sol, vue de face, rotation du tronc : **non convertis** (planche gardée) |
| Relecture | chaque conversion comparée à sa planche ; 8 écartées (`REVIEWED_OUT`) parce qu'elles ne disaient plus le geste |

Périmètre : décors **sol, tapis, mur**, deux images distinctes au moins, aucun appareil propre à une image, posture
debout / face au sol / dos au sol → **35 exercices** (dont `wall_pushup`, `squat`, fentes, gainages, crunchs,
quadrupédies, marche, course ; `pushup` y figure mais garde son guide, prioritaire). Fiche : la figure remplace le dessin de la planche (étapes, légendes, animation et
agrandissement inchangés) ; vignette : figure carrée, rôle principal seul ; un échec rend la main à la planche.

## 3. Méthode d'extension (lots suivants)

| Niveau | Contenu | Qui | Lots |
| --- | --- | --- | --- |
| **A** — planche redessinée | personnage 2027, aucune pédagogie ajoutée | Claude | **A1** (fait) sol, tapis, mur ; **A2** barre et haltères (main fermée sur la barre, barre au poignet), banc, box, step, barre fixe ; **A3** assis au sol, tête en bas (gréement : appuis bassin et mains) ; **A4** kettlebell, anneaux, poulies, rameur, traîneau (matériel `Equipment2027` à dessiner) |
| **B** — vignette et fiche cohérentes | la vignette est la figure de la fiche (déjà vrai en A) | Claude | avec chaque lot A |
| **C** — guide complet | `ExerciseMotion` + `Motion3D` + `guides/<id>.json` (34 sujets, ancres, `RigCheck`) + `GuideThumbnails.CHOICES` + anatomie | Mistral Sport (contenu sportif, relecture professionnelle) et Claude (visuel) | priorités à fixer par l'usage réel (séances les plus proposées) ; candidats : fente, soulevé de terre roumain, développé militaire, rowing, hip thrust |

Pour chaque lot A : ajouter le décor dans `SketchRig2027.settingOf` (et son dessin dans `Equipment2027`), rendre la
planche d'origine à côté de la figure (`ExperienceCaptures2027Test.sketches*`), écarter ce qui ne dit plus le geste,
étendre `SketchRig2027Test` aux nouvelles règles de contact.

## 4. Raccordement (Cursor)

Reporter `SketchRig2027.kt`, `Equipment2027.wall`, `ExerciseVisual2027.primaryNamesFr` / `roleOf` (interne),
`SketchFigure2027.kt`, les modifications de `ExerciseDetails.kt` (`SketchCard(sketch, exerciseId, nameFr)`,
`ExerciseSketchPreview`, `SketchDrawing` interne) et les tests. Aucun hôte à modifier : la fiche et toutes les
vignettes (`ExerciseSketchPreview` : bibliothèque, séance, aujourd'hui, objectifs) en profitent.

## 5. Preuves

| Test | Niveau | Résultat |
| --- | --- | --- |
| `SketchRig2027Test` (5) : os canoniques ; pieds au sol et main au mur tenus ; dos au sol poitrine en haut, au-dessus du sol ; tête en bas non convertie ; scène sans texte ni repère, 4:3 ou carrée, corps dans le cadre | JVM | 5 / 5 |
| `SketchFigure2027JourneyTest` (3) : 35 exercices, chaque image, fiche et vignette, clair et sombre ; fiche : figure 2027 décrite, étapes gardées ; hors lot : planche d'origine | Robolectric SDK 34 | 3 / 3 |
| Non-régression `exercise-visual-2027` (dont `GuideThumbnailsTest`), Robolectric `*2027*`, `*Today*`, `*Exercise*`, `*Library*`, `*Pedagogy*`, `*Sketch*`, `*Visual*`, `*LiveSession*`, `*Calibration*` ; banc `harness.sh test` ; banc desktop | JVM, Robolectric, bancs | verts hors parcours anciens ci-dessous ; 379 / 379 ; 60 / 60 |
| Parcours anciens `MainActivity` (`UiJourneyTest`, `CalibrationJourneyTest`, `PerformanceReviewJourneyTest`, 47 cas) | Robolectric | **23 / 47 en échec sur la base `91e21f2` comme sur ce lot**, les variantes SDK en échec changeant d'un passage à l'autre ; `PerformanceReviewJourneyTest` seul : 8 / 8. Préexistant (convergence Cursor), non causé par L-CL-14 à L-CL-17 |
| Captures planche ↔ figure (`sketch2027-0` à `-4`, [évidence](../evidence/claude-l-cl-17/README.md)) | Robolectric | relues une à une |
| Relecture professionnelle des figures, Galaxy | — | **non exécuté** ; illustrations synthétiques, dites telles |
