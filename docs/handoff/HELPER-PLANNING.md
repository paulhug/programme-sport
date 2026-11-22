# Relais helper — tests Robolectric du planning (14/11/2026)

Branche : `helper/planning-tests`, partie de `claude/sharp-knuth-ox64hf` @ `36b07d50c`.
Seuls des fichiers `app-ui/src/test/...` (et ce document) ont été modifiés. Aucun fichier `src/main`,
aucun autre module, ni stockage chiffré, sauvegarde, schéma, permission ou signature.

Commande utilisée, une classe à la fois (jamais deux Gradle en parallèle) :
`./gradlew -q :app-ui:testDebugUnitTest --tests '*<Classe>' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
(JDK Temurin 21 + SDK de `/workspace/android/env.sh` ; `-Xmx5g` a tenu, sans OOM.)

## Bilan par classe

| Classe | État | Commit |
|---|---|---|
| PlanningConcurrentEditJourneyTest | VERT (3/3) | `fde1b3085` |
| PlanningJournalCourseJourneyTest | VERT (2/2) | `416fcd37d` |
| PlanningJourneyTest | VERT (4/4) | `0d71a2a14` |
| PlanningUndoReceiptJourneyTest | VERT (4/4) | `ef5c8d9d3` |
| NextSportSessionJourneyTest | VERT (7/7) | `ed45c380f` |
| PlanningSourceReturnJourneyTest | 5/6 — 1 rouge (bug produit probable, B2) | `746ab6a3b` |
| PlanningPendingWriteJourneyTest | 2/3 — 1 rouge (bug produit, B1) ; test non modifié | — |
| RunningOpponentJourneyTest | 2/3 — 1 rouge (bug produit probable, B3) ; test non modifié | — |

## Adaptations faites (navigation et libellés vérifiés dans app-ui/src/main)

- **PlanningConcurrentEditJourneyTest** : après fermeture du formulaire refusé, le cours sélectionné a changé ;
  l'écran montre désormais la fiche « sélection périmée » (`planning-selection-stale`, SportPlanningScreen)
  au lieu de l'ancienne `planning-course-sheet`. Le test attend cette fiche, vérifie l'absence de l'ancienne,
  puis la ferme (attente de disparition des deux).
- **PlanningJournalCourseJourneyTest** : « Ma semaine » n'affiche plus qu'une semaine ISO ; les occurrences de
  la semaine suivante sont atteintes par le vrai bouton `planning-next-week` (et retour par `planning-current-week`),
  avec attente du libellé exact `planning-week-range`. Assertions inchangées.
- **PlanningJourneyTest** :
  - la séance d'historique du jeu d'essai se termine par `FINISH` au lieu de `ABORT` : depuis `e637fdcff`
    (« les partiels … sans devenir des validations ni des preuves de hausse »), une séance arrêtée est PARTIAL et
    ne justifie plus de hausse de charge ; l'id de l'action s'appelait déjà `finish-*`.
  - `changedInventory…` : l'aperçu ouvert relit sa source dès le changement de matériel et affiche
    `training-preview-stale` (texte exact de Training2027Host) avec « Commencer » désactivé, au lieu d'une erreur
    `plan-start-error` après l'appui. Le test vérifie le texte exact, `assertIsNotEnabled`, aucun live, et la présence de
    « Revenir aux propositions ».
- **PlanningUndoReceiptJourneyTest** : l'annulation d'un jour se confirme maintenant dans la feuille (`planning-cancel-confirm`) ;
  l'arrêt d'un cours n'a plus de seconde question « Arrêter » dans l'hôte (confirmation unique, comme le dit déjà
  `PlanningSourceReturnJourneyTest.endingACourseRequiresOneConfirmation…`). Le test vérifie la confirmation affichée,
  le journal inchangé avant confirmation, et l'absence de seconde question.
- **NextSportSessionJourneyTest** (`aNewRestDecisionAfterPreview…`) : même évolution d'aperçu périmé que ci-dessus
  (texte exact, bouton désactivé ; l'appui ne démarre rien ; assertions de non-écriture conservées).
- **PlanningSourceReturnJourneyTest** (`aChangedCourseCannotRebase…`) : `assertTextContains("a changé")` (égalité
  stricte, jamais vraie) remplacé par `assertTextEquals` du message complet réellement affiché
  (« Ce cours ou son contexte civil a changé. Tes champs restent conservés ; ferme puis rouvre sa source avant de
  confirmer. ») ; attente explicite que la feuille de déplacement recomposée expose de nouveau `planning-move-submit`
  (sans elle, échec intermittent « nœud seulement dans l'arbre non fusionné »).

## Bugs produit (non corrigés)

### B1 — Un refus tardif de l'ancienne écriture s'affiche dans le nouveau formulaire
- Classe / test : `PlanningPendingWriteJourneyTest.aLateCanonicalRefusalCannotContaminateTheNewCourseDraft`
- Constaté : pendant qu'une modification du cours est en attente, l'utilisateur ferme le formulaire et ouvre « Ajouter un
  cours ». Quand l'ancienne écriture est refusée (source modifiée ailleurs), le **nouveau** formulaire affiche
  `planning-form-error` : « L'opération n'a pas pu être terminée. Relis l'état actuel avant de réessayer. »
- Attendu : le refus reste attaché à l'ancienne écriture (message global `vm.message` seulement) ; le nouveau brouillon
  n'affiche ni erreur ni état périmé.
- Cause probable : `b133fade7` a remplacé `temporalError` par `writeState.error` (`PlanningWriteContinuity.fail`), sans la garde
  précédente `formOwner == ownerAtWrite && draft == draftAtWrite`.

### B2 — La confirmation « Annuler ce jour-là » en cours est perdue à la restauration d'état (rotation)
- Classe / test : `PlanningSourceReturnJourneyTest.cancellingOneOccurrenceHasOneExplicitConfirmationAndItsActualReceiptSurvivesRotation`
- Constaté : après `emulateSavedInstanceStateRestore()`, la feuille du cours est revenue à ses actions ; `planning-cancel-keep`
  n'existe plus. `confirmation` est un `rememberSaveable` dans `CourseSheet2027`, rendu dans une `ModalBottomSheet`.
  Un test minimal jetable (ModalBottomSheet + `rememberSaveable`, StateRestorationTester) perd aussi son état :
  l'état sauvegardable à l'intérieur de la feuille n'est pas restauré.
- Attendu : la question de confirmation reste ouverte après rotation (c'est l'intention de `b133fade7`).
- À confirmer sur appareil ; une piste : remonter l'état de confirmation au niveau de l'écran (hors feuille), comme `moveDraft`.

### B3 — Plus de moyen de préparer une nouvelle sortie depuis le panneau après une sortie terminée
- Classe / test : `RunningOpponentJourneyTest.prepareAPreviousTraceBeforeStartingAndKeepItBoundToTheNewRecording`
- Constaté : quand la dernière sortie est FINISHED, `OutdoorRecordingPanel` n'affiche `recording-start` que si `prepareNext`
  est vrai ; le bouton « Préparer une autre sortie » qui le passait à vrai a été retiré par `c13eeda07` et rien d'autre ne le
  met à vrai (seulement remis à faux). L'action est inatteignable dans le panneau.
- Attendu : depuis une sortie terminée, on peut préparer une nouvelle sortie (avec une performance précédente comme
  adversaire) dans ce panneau, ou le test doit indiquer la nouvelle entrée prévue (RoutePlanner a son propre `recording-start`,
  à confirmer comme seule entrée voulue). Libellé absent de src/main : test non modifié.

## Reste à faire
- Corriger B1, B2, B3 côté produit (ou décider explicitement le comportement voulu), puis relancer les trois classes rouges.
