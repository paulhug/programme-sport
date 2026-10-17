# HANDOFF Claude → Cursor — illustrations admises par revue (L-CL-22, retour Galaxy 0.47.0)

Branche `claude/youthful-faraday-jfif52`. Rien n'est poussé chez Cursor. Statut : **livré, non audité, non intégré**.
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

TalkBack, figure rédigée : « <nom>, vue de profil. … rédigée en angles articulaires, relue visuellement, pas validée
par un professionnel. » Vignette neutre : « Pas d'illustration validée pour cet exercice ».

## 3. Intégration (Cursor)

1. Reporter les fichiers du §2, sans autre changement. Aucun moteur, aucune persistance, aucune donnée Santé
   touchés ; `SessionReducer` et `ActivityFacts` inchangés.
2. Le registre et les postures sont des **données de l'Experience**. Ne pas les modifier pour faire passer un test :
   une correction passe par la revue (§3 et §4 de la validation) et par Claude.
3. Tests à exécuter :
   - module : `AuthoredPose2027Test`, `IllustrationRegister2027Test` ;
   - Robolectric : `ExerciseIllustration2027JourneyTest` (5), puis la non-régression des parcours qui montrent une
     fiche ou une vignette (bibliothèque, éditeur de séance, Aujourd'hui).
   - `SketchFigure2027JourneyTest` est supprimé : la conversion n'est plus montrée.
4. **Contrôle visuel avant d'annoncer l'intégration terminée** (exigé par le propriétaire) :
   - sur Galaxy, capture de chaque étape de chaque figure `AUTHORED` (fiche, thème clair et sombre) et de sa vignette
     dans la bibliothèque ;
   - comparaison à la [planche de contrôle publiée](../design/INVENTAIRE-ILLUSTRATIONS-047.md#planche-de-contrôle) :
     toute différence est un défaut d'intégration ;
   - un exercice `NONE` montre ses étapes écrites et la phrase de retrait, sans image ni animation ;
   - TalkBack lit « relue visuellement, pas validée par un professionnel ».
5. Mesure Work : coût de préparation d'une figure (première ouverture d'une fiche, défilement d'une liste de
   vignettes) sur Galaxy.

## 4. Ce qui n'est pas fait

- Relecture biomécanique professionnelle : non faite. Rien ne doit être présenté comme validé médicalement.
- Matériel (barre, haltères, machines, anneaux) : la figure rédigée ne le dessine pas encore ; ces exercices gardent
  leur planche si la revue l'admet, sinon rien.
- Vues de face ou de dessus (rotation du tronc, fente latérale, gainage latéral) : non dessinées.
- Galaxy, TalkBack réel : non exécutés.
