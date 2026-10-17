# HANDOFF Claude → intégrateur — illustrations admises par revue (L-CL-22, retour Galaxy 0.47.0 ; L-CL-23, guides corrigés)

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé sur les branches d'intégration. Statut : **livré, non audité,
non intégré**. Intégrateur depuis l'instruction du propriétaire du 17 octobre 2026 : **Work** (intégration Android finale,
qualification consolidée, Preview). Cursor reste développeur Android ; les §1 à §4 ci-dessous datent de L-CL-22, le §5
décrit L-CL-23.
Remplace le §2 de [HANDOFF-CLAUDE-ILLUSTRATIONS](HANDOFF-CLAUDE-ILLUSTRATIONS.md) : la conversion automatique des
planches (L-CL-17, `SketchRig2027`) **n'est plus montrée**. Les cinq guides, l'anatomie, les consignes écrites et les
textes pédagogiques ne changent pas.

## 1. Constat sur la bêta 0.47.0 (photos Galaxy S25+)

Les figures 2027 converties des anciennes planches passaient leurs tests de rendu et de coordonnées, et pourtant :
- des genoux pliaient à l'envers (fentes, gainages, quadrupédies) ;
- la course était une marche aux jambes tendues ;
- trois mouvements qui ne se lisent que de face (cercles de bras, fente cosaque, fente latérale) étaient dessinés de
  profil ;
- les proportions fausses des planches étaient agrandies.

Causes, dans le code de la conversion :
1. la cinématique inverse choisissait le côté du genou ou du coude le plus proche du point de l'ancienne planche ;
2. l'échelle reprenait les proportions des planches ;
3. `covers()` ignorait la vue annoncée ;
4. la planche « course » est elle-même une marche.

L'inventaire exercice par exercice est dans
[INVENTAIRE-ILLUSTRATIONS-047](../design/INVENTAIRE-ILLUSTRATIONS-047.md) ; le diagnostic dans
[DIAGNOSTIC-BETA-047-REEL](../design/DIAGNOSTIC-BETA-047-REEL.md).

## 2. Ce qui est livré (code Claude)

**Règle** : une illustration n'est montrée que si une revue visuelle l'a admise, étape par étape (Départ, Geste,
Retour). Ce qui n'est pas admis n'est pas montré, ni en figure 2027, ni par l'ancienne planche si elle est fausse
elle aussi. Processus : [ILLUSTRATIONS-2027-VALIDATION](../design/ILLUSTRATIONS-2027-VALIDATION.md).

| Fichier | Contenu |
| --- | --- |
| `exercise-visual-2027/…/AuthoredPose2027.kt` (nouveau) | postures écrites en angles articulaires : cinématique directe depuis le tronc, appuis posés sur le contour dessiné, limites humaines refusées (jamais corrigées en silence), appuis qui flottent et parties sous le sol rapportés |
| `exercise-visual-2027/…/FigureScene2027.kt` (nouveau) | scène commune (sol, tapis, mur, fantôme du départ, description TalkBack) ; `SketchRig2027` y délègue |
| `exercise-visual-2027/…/IllustrationReview2027.kt` (nouveau) | lecture du registre ; `show(id)`, `entry(id)`, `authored(id)` (posture construite, `null` si bloquée) |
| `exercise-visual-2027/src/main/resources/illustration-review-2027.json` (nouveau) | **registre** : pour les 201 exercices, ce qui est montré (`GUIDE`, `AUTHORED`, `LEGACY`, `NONE`), pourquoi, ce que montrait la 0.47 et ses défauts |
| `exercise-visual-2027/src/main/resources/poses2027/<id>.json` (nouveaux) | une posture par exercice admis en `AUTHORED`, rien d'autre |
| `app-ui/…/ExerciseIllustration2027.kt` (nouveau) | `ExerciseIllustration2027.kind(id)` applique le registre en tenant compte de ce qui existe (guide, posture, planche) ; `AuthoredFigure2027` dessine une étape ou une vignette hors du fil principal, en cache |
| `app-ui/…/ExerciseDetails.kt` | la fiche (`SketchCard`) et **toutes** les vignettes (`ExerciseSketchPreview`) suivent `kind()` ; exercice retiré : étapes écrites, phrase « Démonstration retirée… », aucune animation ; vignette neutre `NeutralExerciseThumb` |
| `app-ui/…/SketchFigure2027.kt` | le composable de la conversion est retiré ; `SketchFigureCache` reste pour la relecture (`IllustrationAudit2027Capture`) |

**Ce que montre le registre** (201 exercices, revue du 17 octobre 2026) :

| Montré | Nombre | Dont, en 0.47 |
| --- | --- | --- |
| `AUTHORED` (posture rédigée admise par deux relecteurs) | 36 | 29 figures converties et 7 planches remplacées |
| `GUIDE` | 2 | `bench`, `pushup` |
| `LEGACY` (planche d'origine admise par le contradicteur) | 41 | dont 3 conversions remplacées par leur planche (`cossack`, `lateral_lunge`, `scap_pushup`) et le guide `deadlift` |
| `NONE` (consignes écrites seules) | 122 | dont les guides `pullup` et `back_squat`, jugés trompeurs |

Postures admises (`poses2027/`) : `ankle`, `arch_hold`, `bear_crawl`, `bird_dog`, `breathing`, `bridge`, `broad_jump`,
`burpee`, `burpee_step`, `crunch`, `dead_bug`, `diamond_pushup`, `front_plank`, `hip_hinge`, `hip_stretch`,
`hollow_hold`, `hollow_rock`, `hollow_tuck`, `knee_march`, `knee_pushup`, `mountain_climber`, `pike_pushup`, `pistol`,
`reverse_crunch`, `reverse_lunge`, `run`, `shoulder_tap`, `single_bridge`, `situp`, `split_squat`, `squat`, `vup`,
`walk`, `walking_lunge`, `wall_pushup`, `wrist_rocks`.

TalkBack, figure rédigée : « <nom>, vue de profil. … rédigée en angles articulaires, relue visuellement, pas validée
par un professionnel. » Vignette neutre : « Pas d'illustration validée pour cet exercice ».

## 3. Intégration (Cursor)

### 3.1 Fichiers à reprendre (SHA de livraison : voir la fiche L-CL-22)

| Fichier | Nature |
| --- | --- |
| `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/AuthoredPose2027.kt` | nouveau |
| `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/FigureScene2027.kt` | nouveau (le cadre contient le contour dessiné) |
| `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/IllustrationReview2027.kt` | nouveau |
| `exercise-visual-2027/src/main/kotlin/com/programmesport/visual/SketchRig2027.kt` | modifié (sa scène délègue à `FigureScene2027`) |
| `exercise-visual-2027/src/main/resources/illustration-review-2027.json` | nouveau, **données Claude** |
| `exercise-visual-2027/src/main/resources/poses2027/*.json` (36) | nouveaux, **données Claude** |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseIllustration2027.kt` | nouveau |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseDetails.kt` | modifié (`SketchCard`, `ExerciseSketchPreview`, `NeutralExerciseThumb`, garde du guide) |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/SketchFigure2027.kt` | composable retiré ; `SketchFigureCache` gardé |
| Tests : `AuthoredPose2027Test`, `IllustrationRegister2027Test`, `AuthoredPreviews` (module) ; `ExerciseIllustration2027JourneyTest`, `IllustrationAudit2027Capture`, `ExperienceCaptures2027Test` (section L-CL-22) (app) | nouveaux ou modifiés |
| `app-ui/src/test/…/SketchFigure2027JourneyTest.kt` | **supprimé** (la conversion n'est plus montrée) |

Aucun moteur, aucune persistance, aucune donnée Santé ; `SessionReducer` et `ActivityFacts` inchangés. La branche
`cursor/usability-data-control-bf5f` (`8225d4e`) ne touche aucun de ces fichiers ; `Screens.kt` n'y change que deux
lignes sans rapport.

### 3.2 Ce que l'intégrateur ne modifie pas

- Le registre et les postures sont des **données de l'Experience**. Ne jamais les modifier pour faire passer un test,
  ni « corriger » une posture qui rend différemment : signaler l'écart à Claude.
- Ne jamais réintroduire une planche de 0.47 que le registre retire, ni la conversion `SketchRig2027`.
- Ne pas modifier `kind()` pour montrer « quelque chose » : un exercice `NONE` ne montre aucune image.

### 3.3 Tests à exécuter

- Module : `AuthoredPose2027Test`, `IllustrationRegister2027Test` (registre complet, posture admise = posture
  embarquée).
- Robolectric : `ExerciseIllustration2027JourneyTest` (5), puis la non-régression des parcours qui montrent une
  fiche ou une vignette (bibliothèque, éditeur de séance, Aujourd'hui, pédagogie).
- Captures de contrôle : `AUDIT_DIR=… --tests '*IllustrationAudit2027Capture*'` écrit `authored-<i>.png` pour chaque
  étape ; elles doivent être identiques à la planche de contrôle publiée.

### 3.4 Contrôle visuel avant d'annoncer l'intégration terminée (exigé par le propriétaire)

- Sur Galaxy, capturer chaque étape de chaque figure `AUTHORED` (fiche, thème clair et sombre) et sa vignette dans la
  bibliothèque ; les comparer à la [planche de contrôle publiée](https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E). Toute différence est un défaut d'intégration.
- Un exercice `NONE` montre ses étapes écrites et la phrase de retrait, sans image ni animation.
- TalkBack lit « relue visuellement, pas validée par un professionnel ».
- Mesure Work : coût de préparation d'une figure (première ouverture d'une fiche, défilement d'une liste de
  vignettes).

## 4. Ce qui n'est pas fait

- Relecture biomécanique professionnelle : non faite. Rien ne doit être présenté comme validé médicalement.
- Guides `pullup`, `back_squat` et `deadlift` : corrigés et admis dans L-CL-23 (§5).
- `leg_swing` et `scap_pushup` : la posture rédigée n'est pas possible de profil (appui latéral ; mouvement des
  omoplates). `leg_swing` n'a pas d'image ; `scap_pushup` garde sa planche, admise.
- Matériel (barre, haltères, machines, anneaux, poulies) : la figure rédigée ne le dessine pas ; 122 exercices
  restent sans image tant qu'aucune illustration fidèle n'existe.
- Vues de face ou de dessus (rotation du tronc, fente latérale, gainage latéral) : non dessinées par la figure rédigée.
- Galaxy, TalkBack réel : non exécutés.

## 5. L-CL-23 — guides corrigés : tractions, squat arrière, soulevé de terre

Les trois guides jugés trompeurs par la revue 0.47 sont corrigés et **admis** : trois tours de relecture, puis une
relecture finale par deux relecteurs neufs et un contradicteur sur chaque verdict favorable (preuves :
[checkpoint L-CL-23](../evidence/claude-l-cl-23/README.md)). Le registre passe de 2 à **5 `GUIDE`** ; `deadlift` quitte
`LEGACY`, `pullup` et `back_squat` quittent `NONE`.

### 5.1 Ce qui change pour l'utilisateur

| Guide | Avant (0.47 / L-CL-22) | Désormais |
| --- | --- | --- |
| Soulevé de terre | ordre inversé, départ en squat, genoux devant la barre ; planche d'origine montrée | départ au sol en charnière (hanches ≈ 15 cm au-dessus des genoux), genou derrière la barre au passage des genoux, barre contre les cuisses jusqu'au verrouillage, frise et 3D dans l'ordre du geste ; erreurs montrées au moment où elles arrivent |
| Tractions | tête renversée, coudes devant la poitrine, barre en anneau à câbles ; retiré | tête neutre, menton au-dessus de la barre par le tirage, coudes sur les côtés (3D), barre fixe murale face à soi, visage jamais dans la barre ; erreur « menton tendu » redessinée |
| Squat arrière | barre sur la nuque, disque masquant la tête ; retiré | barre sur le haut des trapèzes (≈ 6 cm sous C7) posée sur le dos, disque proche plus clair, rack avec crochet et sécurités, hanches en arrière d'abord |

### 5.2 Fichiers (tous sur `claude/youthful-faraday-jfif52`, SHA de livraison : voir la fiche L-CL-23)

| Fichier | Nature |
| --- | --- |
| `exercise-visual-2027/…/ExerciseMotions.kt` | postures `PullUp`, `BackSquat`, `Deadlift` et leurs erreurs (contacts barre–dos, barre–cuisses, tête–barre, sécurités) |
| `exercise-visual-2027/…/Equipment2027.kt` | barre fixe murale face au mur, `squatRack` |
| `exercise-visual-2027/…/rig3d/Motions3D.kt`, `rig3d/Figure3D.kt` | coude des tractions en 3D, prise ≈ 77 cm, potences murales (transparentes côté œil) |
| `exercise-visual-2027/…/guide/ExerciseGuide2027.kt`, `explorer/RepTimeline.kt`, `explorer/ExerciseExplorer.kt` | champ optionnel `moment` d'une erreur (fraction de l'étape où elle se voit, 6/10 par défaut) |
| `exercise-visual-2027/src/main/resources/guides/deadlift.json`, `pullup.json` | `moment` de quatre erreurs ; phrase de l'erreur « menton tendu » |
| `exercise-visual-2027/…/ExerciseVisual2027.kt` | description TalkBack et planche d'étapes dans l'ordre du geste |
| `exercise-visual-2027/src/main/resources/illustration-review-2027.json` | **données Claude** : registre (5 `GUIDE`) |
| `app-ui/…/ExerciseDetails.kt`, `ExerciseIllustration2027.kt` | la 3D et « guide complet » seulement pour un guide admis (`shows3D`), même règle que le raccord Work `f1d8e327` |
| `app-ui/…/Movement3D2027.kt` | puces des étapes 3D dans l'ordre du geste, ouverture sur la position la plus exigeante |
| Tests : `ExerciseGuideTest`, `FaultStudyTest`, `ExplorerPrototype` (module) ; `ExerciseIllustration2027JourneyTest`, `IllustrationAudit2027Capture` (app) | modifiés |
| `exercise-visual-2027/src/test/…/GuidePreviews.kt` | outil de relecture (étapes, erreurs, 3D, mesures de contact et de dégagement) |
| `tools/v2/illustration_register.py` | option `--guides` (guides corrigés admis par deux relecteurs) |

Aucun moteur, aucune persistance, aucune donnée Santé ; `SessionReducer` et `ActivityFacts` inchangés.

### 5.3 Raccord Work : ce qui demande votre attention

- **Test Work à adapter** : `aWithdrawnGuideCannotReappearThroughTheFullDetailOrThePrototypeEntry` (`f1d8e327`) prend
  `pullup` comme guide retiré. Après L-CL-23, aucun des cinq guides n'est retiré : ce test doit choisir un guide
  `NONE` s'il en existe (`ExerciseIllustration2027.kind`) et, sinon, vérifier que chaque guide admis montre
  l'explorateur et la 3D. `ExplorerConvergencePlatformTest` lit déjà `kind()` et n'a rien à changer.
- **État sauvegardé de l'explorateur** : sa clé (`ClaudeExplorerSavedState.key`) inclut le guide sérialisé ; le
  champ `moment` change la clé de `deadlift` et `pullup`. L'état sauvegardé de ces deux guides est ignoré une fois
  (retour à l'état par défaut), sans erreur.
- **Fichiers déjà touchés par Work** (relu sur `work/substantial-convergence-20261017`, `f5786606`) :
  - `ExerciseDetails.kt` : Work a déjà le même verrou depuis `f1d8e327`. Garder sa ligne telle qu'il l'a raccordée,
    y compris les arguments de `ExercisePedagogy2027`. `shows3D` n'en est qu'un nom.
  - `Movement3D2027.kt` : Work a corrigé le mouvement réduit (`turn`). Le hunk Claude (ordre des phases, sens de
    « Phase suivante / précédente », phase d'ouverture) porte sur d'autres lignes : les deux se cumulent.
  - `Movement3D2027JourneyTest.kt` : Work est passé à `junit4.v2.createComposeRule`. Ce lot ne touche pas ce test.
- Ne pas modifier le registre ni les postures pour faire passer un test : signaler l'écart (§3.2).

### 5.4 Tests à exécuter

- Module : `harness.sh test` du module `exercise-visual-2027` (63, dont `ExerciseVisualsTest`, `Rig3DTest`,
  `FaultStudyTest`, `ExerciseGuideTest`, `IllustrationRegister2027Test`).
- Robolectric : `ExerciseIllustration2027JourneyTest`, `Movement3D2027JourneyTest`, `ExerciseExplorer2027Test`,
  `ExerciseSheet2027JourneyTest` ; côté Work, `ExplorerConvergencePlatformTest` et le test de `f1d8e327` (§5.3).
- Captures : `AUDIT_DIR=… AUDIT_IDS=pullup,back_squat,deadlift --tests '*IllustrationAudit2027Capture*'` ;
  `guide-<i>.png` suivent l'ordre du geste et doivent être identiques à la planche de contrôle.

### 5.5 Contrôle visuel Galaxy avant d'annoncer l'intégration (exigé)

- Pour chacun des trois guides, dans la fiche : chaque étape de la frise, chaque erreur choisie dans la liste, la 3D
  ouverte (face et trois quarts), thème clair et sombre. Comparer à la [planche de contrôle](https://claude.ai/artifact/57rK7DxSaPrzX8tceQ8R7E).
- Soulevé de terre : la frise commence au sol.
- Tractions : la potence part vers le mur devant la personne ; le visage ne touche jamais la barre.
- Squat : la barre est sur le haut du dos, sous la base du cou ; rack devant la personne.
- TalkBack : la description de la figure énumère les étapes dans l'ordre du geste.

### 5.6 Limites connues (relevées par la revue, n'enseignent rien de faux)

- **Membres « tendus »** : le gréement laisse un jeu de 0,5 unité (≈ 1 mm) dans l'allonge des bras et des jambes, soit
  environ 6° de flexion au coude et au genou. Les relecteurs l'ont vu plusieurs fois (genoux un peu souples debout,
  bras « cassés » dans l'erreur « barre qui s'éloigne »). C'est un défaut commun à tous les guides : il sera corrigé à
  la source au lot suivant, puis les cinq guides seront relus.
- Prise en pronation illisible (main en moufle) ; prise du squat large en 3D ; pas de rack dans la 3D du squat ;
  tibias à 1–2 cm de la barre au départ du soulevé de terre.
- Relecture biomécanique professionnelle : toujours à demander.
