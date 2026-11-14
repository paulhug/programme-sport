# HELPER-LIVE — tests Robolectric « séance en direct » (document tenu à jour au fil de l'eau)

- Branche : `helper/live-tests` (aucune PR)
- Base : `882b1bd1a` (origin/claude/sharp-knuth-ox64hf, 2026-11-14 23:12 Europe/Paris)
- Commande (une classe à la fois) : `./gradlew -q :app-ui:testDebugUnitTest --tests '*Classe' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
- Environnement : JDK Temurin 21 + Android SDK (`/workspace/android/env.sh`).
- Données : uniquement SYNTHETIC. Aucun fichier `src/main`, stockage chiffré, schéma, sauvegarde, permission ou signature touché.

## Bilan par classe
Premier passage le 2026-11-14 entre 23:16 et 23:43 (Europe/Paris), puis réparations une classe à la fois jusqu'au 2026-11-15 (Europe/Paris).

| Classe | Résultat | Commit | Remarque |
|---|---|---|---|
| TrainingForegroundGestureJourneyTest | 5/5 vert | `94400e1cc` | Juste après une série, la ligne « dernière série » propose « Annuler » (`training-undo-last`) et non le lien source. Le test ouvre l'étape depuis le rail (`training-rail-<étape>`) pour corriger. |
| TrainingRecapInterruptionJourneyTest | 0/4 | — | B1 (bug produit). |
| RecapCorrectionRevisionTest | 1/2 | — | B7 (non résolu). |
| SessionRecoveryJourneyTest | 2/3 | — | B2 (bug produit). |
| SessionContributionOriginMainJourneyTest | 1/1 vert | `64d06abfc` | `ask-header` fusionne ses descendants (heading) : on attend l'en-tête, puis on vérifie le titre exact dans l'arbre non fusionné. |
| SetLoadEntryContinuityMainJourneyTest | 3/3 vert | `5a8d029c1` | Le bilan est une fenêtre `Dialog` (Training2027Host) : `onBackPressedDispatcher` de l'activité ne l'atteint pas. Le test quitte par « Fermer » du bilan (même rappel `close`) pendant que l'écriture admise attend le verrou, puis vérifie qu'elle aboutit après la sortie. |
| Wave2AccessibilityTest | 2/2 vert | `28ac5dddf` | Le libellé actuel est « Temps restant inconnu : … » (SessionTimerPresentation.work). |
| LiveEditAdmissionJourneyTest | 2/3 | — | Q1 (question de règle) : rouge non corrigé, pas un bug produit. |
| LiveEditDismissedOwnershipJourneyTest | 1/1 vert | `d5938d1d6` | La revue est longue : « Appliquer à la suite de la séance » est atteinte par défilement, puis exigée affichée avant l'appui. Sans cela, l'appui tombait hors écran et n'avait aucun effet. |
| JournalUndoSourceMainJourneyTest | 1/2 | — | B4 (bug produit). |
| JournalGestureCrossHostRoomJourneyTest | 2/2 vert | — | vert sans modification |
| FinishedCorrectionJourneyTest | 2/3 | — | B6 (bug produit). |
| AmbitionDeclarationCreationApplicationJourneyTest | 2/3 (instable) | — | B5 (non résolu). `aPackUpgrade…` a aussi échoué 2 fois sur 4 (« Le journal a changé : relisez l'ambition / recalculez le chemin »), l. 210 : instable. |
| CompositeCreationParentApplicationJourneyTest | 2/2 vert | `30e3c16fd` | Avec ui-test (BOM 2026.09), une activité seulement STARTED n'expose plus ses racines Compose (« No compose hierarchies »). Pendant la pause, le test lit donc l'arbre sémantique non fusionné réel de toutes les fenêtres (même texte, même tag). Le clic sur la section 2 de « Ma semaine » ne l'ouvrait pas (section restée « Faits · ouvert ») : on fait défiler jusqu'à elle, on exige qu'elle soit affichée, on l'active, puis on exige « Proposition · ouvert ». |
| CoachRunningTestApplicationJourneyTest | 2/2 vert | `013ea3bd1` | Une fois la phrase lue, le retour système ramène d'abord à l'étape de la phrase (BackHandler d'AmbitionCreation2027). Le test ferme avec l'action explicite `ambition-close` (« Garder le brouillon et fermer »). |
| GoalDraftFormsJourneyTest | 8/10 | — | B3 (bug produit) : les 2 variantes du même test. |

## Bugs produit

**B1 — TrainingRecapInterruptionJourneyTest** (les 4 tests)
- Observé : `TrainingRecapActions.heads(id, entries)` (experience-2027, TrainingRecapActions.kt l. 19) cherche les lignes du journal dont `entity == "<kind>:<id>"`. Or le dépôt (`LocalStore.append/put`) écrit `entity = <id>` seul ; seule la clé de tête vaut `"$kind:$entity"`. `heads` renvoie donc toujours null sur des données réelles :
  - `correctedSource…` : `requireNotNull(heads(...))` échoue (l. 90) ;
  - dans l'interface (`Training2027Host.kt` l. ~403), la suppression confirmée tombe dans `else` (« Le bilan a changé… ») et n'écrit jamais ;
  - `pauseReturn…` (l. 83), `anAcceptedDelete…` (l. 154) et `busyRefusal…` (l. 126, attend `training-recap-delete-error`) restent en attente.
- Attendu : « Supprimer cet entraînement » confirmé supprime la séance, son activité et ses observations brutes liées, et l'annulation rétablit l'ensemble.
- Nature : action sans effet (suppression impossible depuis le bilan).
- Pourquoi les tests unitaires de experience-2027 passent : leur fixture `entry()` fabrique `entity = "$kind:$entityId"`, un format que le dépôt n'écrit pas.
- Suspect : `61e49f3ce` (2026-11-13, `git log -S 'it.entity == "${it.kind}:$id"'`).

**B2 — SessionRecoveryJourneyTest.anUnknownRunningRestNeverRestartsOrAdvancesUntilThePersonChoosesTheCanonicalNextAction** (l. 107)
- Observé : après redémarrage, la carte de reprise affiche bien « Repos restant inconnu », mais le panneau de repos situé dessous affiche toujours « +30 s » (`training-extend`). `LiveActions.extend = can(EXTEND)`, et le réducteur n'exige que `timer != null`, sans vérifier que le temps restant est connu.
- Attendu : tant que le repos est inconnu, aucune commande ne relance ni ne prolonge le repos ; seule la reprise manuelle (`training-recovery-ready`) est proposée.
- Nature : garde contournée. Un appui prolongerait un minuteur dont l'origine est perdue. Je n'ai pas vérifié si `scopedSend` filtre la commande en aval.
- Suspects : `61e49f3ce` (2026-11-13, ajout de `SessionRecoveryCard` au-dessus du panneau live, `git log -S 'SessionRecoveryCard('`). Le panneau live a ensuite été modifié par `73ab75688`, `0358aca7d` et `96d06af05`.

**B3 — GoalDraftFormsJourneyTest.`free distance can return change distance restore and save the retained target once`** (l. 105, variantes sdk par défaut et [34])
- Observé : distance libre 7,5 km → « Continuer » → nom « Course personnelle », temps 40:00, échéance 26/11/2026 → « Revenir à la distance » → 8 km → « Continuer ». Avant la restauration d'état, le nom vaut bien « Course personnelle » (mesuré). Après `emulateSavedInstanceStateRestore()`, le champ « Nom de l'objectif » vaut « Course libre · 8 km ».
- Attendu : le nom saisi survit à la recréation, comme le temps et l'échéance, et c'est lui qui est enregistré.
- Nature : donnée de saisie perdue à la recréation. Probablement `name`/`previousProtocolName` (`RunningGoalEditor`, RunningGoalsScreen.kt l. 175-185) restaurés par l'hôte de continuité `GoalEditorContinuityHost` / `SaveableStateProvider("custom-running-target")`, mais je ne l'ai pas isolé.
- Suspects : `61e49f3ce` (2026-11-13, `GoalEditorContinuityHost`, `git log -S 'fun GoalEditorContinuityHost'`), `0358aca7d` (dernière modification de RunningGoalsScreen.kt).

**B4 — JournalUndoSourceMainJourneyTest.oldP4UndoCannotTouchPreservedHeadsAfterPurgeButNewP4UndoWorks** (l. 41/53)
- Observé : `prepareCapabilityAction(PauseGoal(id))` avec l'identifiant exact n'ouvre aucune revue. Message : « Précise l'objectif à mettre en pause. Rien n'est modifié. » (mesuré). La fixture contient deux objectifs actifs de même nom (« SYNTHETIC Montagne » et sa copie `-fresh`). Pour un appel INTERFACE, `CapabilityCatalog.PauseGoal` rejoue une phrase « Mets en pause l'objectif <nom> » dans `AssistantOrchestrator.bind`, qui ne peut pas départager deux homonymes.
- Attendu : depuis l'interface, la mise en pause d'un objectif désigné par son identifiant prépare la revue P4, même s'il existe un homonyme (MainActivity `onPreparePause` emprunte ce chemin).
- Nature : action sans effet pour une personne qui a deux objectifs de même nom.
- Suspect : `58c7e778b` (2026-11-14 00:34 Europe/Paris, « garde l'objectif cité juste avant », dernière modification d'AssistantOrchestrator). La liaison par phrase vient de `90fd88496` / `639afbba5`. Je n'ai pas renommé la fixture : ce serait masquer le cas.

**B5 — AmbitionDeclarationCreationApplicationJourneyTest.theFirstDeclarationIsCreatedEditedDeletedUndoneThenExplicitlyChosenAndAdoptedWithoutAProfileGoal** (l. 82) — non résolu
- Observé : brouillon de déclaration « SYNTHETIC · mon vélo puis course » préparé (P4 PREPARED), puis `recreate()`. La revue P4 est bien retirée, mais la création revient à l'étape phrase (atelier compact) et le bouton `ambition-declaration-prepare` n'existe plus.
- Essais côté test, tous annulés : rouvrir l'atelier détaillé (`openAmbitionCreationDetails`), toucher l'étape `ambition-step-known` et la bascule `ambition-declarations-toggle`. L'atelier reste sur « Voici ce que j'ai compris », sans éditeur de déclaration.
- Attendu : après recréation, le même brouillon de déclaration, sans sa revue P4.
- Lecture : `detailedCreation` (AmbitionAtelier2027 l. 102-109) est remis à false par le `LaunchedEffect` quand l'étape vaut UNDERSTOOD. L'éditeur de déclarations sort alors de la composition, et ses `rememberSaveable` (label, séquence…) sont perdus. C'est une perte de brouillon probable, que je n'ai pas prouvée.
- Suspects : `61e49f3ce`, `b1c15d811` (2026-11-13, logique `detailedCreation`).

**B6 — FinishedCorrectionJourneyTest.leavingAndReopeningTheSameRecapKeepsUnsubmittedValuesButExplicitCancelStartsAgainFromTheSource** (l. 176)
- Observé : correction d'un bilan arrêté avec charge 44,75, RPE 7,25 et repos 90 non soumis, puis « Fermer », puis on rouvre le même bilan depuis l'accueil Entraînement. L'éditeur n'est plus ouvert. Une fois rouvert explicitement (essai côté test, annulé), il affiche les valeurs de la source (charge 40) et non le brouillon.
- Attendu : le brouillon non soumis est retrouvé dans le même bilan, et seul « Annuler » repart de la source.
- Nature : donnée de saisie perdue.
- Suspects : `c2c3ba647` (2026-11-13 19:25 Europe/Paris, « training source continuity », dernière modification de TrainingPages2027.kt), `b133fade7`, `ffbb327c6`. L'hôte `VolatileUiStateHost` vient de `b1c15d811`, mais le bilan n'y est pas branché (TrainingPages2027 n'apparaît pas parmi ses utilisateurs).

## Questions de règle pour l'utilisateur

**Q1 — LiveEditAdmissionJourneyTest.partialReplacementReopensOnItsRemainingTargetAndCancelThenConfirmPreserveTheHistoricMeasure** (l. 90)
- Le test capture « Remplacer » sur l'étape courante, applique une adaptation fatigue (remplacement partiel), puis rejoue l'ancien rappel. Il attend que l'éditeur s'ouvre avec `live-edit-target-unavailable`.
- Constaté : l'ancien rappel est refusé en amont. `StepDetail.detailCurrent()` exige `latestScene == scene` (Training2027.kt l. ~556), donc aucun éditeur ne s'ouvre et rien n'est écrit. C'est la règle V1.1 des rappels périmés, déjà vérifiée par TrainingForegroundGestureJourneyTest.
- L'étape retirée n'est plus `replaceable` : son bouton « Remplacer » frais n'existe pas. La branche « cible indisponible » de LiveSessionEditor n'est donc plus atteignable par ce chemin.
- Adapter le test reviendrait à remplacer l'assertion « éditeur ouvert sur la cible restante » par « rappel refusé », ce qui change son objet. Je ne l'ai pas fait.
- À trancher : accepter ce refus plus strict et réécrire le scénario, ou considérer que l'ancien bouton doit encore rouvrir l'éditeur (alors c'est un bug produit, suspect `61e49f3ce` / `c2c3ba647`).

**B7 — RecapCorrectionRevisionTest.aPublishedConcurrentCorrectionPreservesTheDraftThroughRecreationAndReloadRequiresAChoice** (l. 118) — non résolu
- Observé : `TrainingRecapHost` est composé seul, avec `StateRestorationTester`. On ouvre la correction de la série (8 → brouillon 9), puis une correction concurrente (12) est publiée par le dépôt. L'éditeur reste ouvert avec 9 (mesuré : `training-correction` présent, valeur 9), mais aucun avertissement `training-correction-conflict` ni bouton « Remplacer mon brouillon par la série conservée » n'apparaît.
- Attendu : le conflit est signalé, l'enregistrement est désactivé, et seul un rechargement explicite repart de 12.
- Nuance : le même scénario passe par MainActivity (FinishedCorrectionJourneyTest.aPartialRecapKeepsItsDraftOnConcurrentCorrectionAndReloadIsAnExplicitChoice, vert). Le défaut se limite peut-être à l'hôte isolé, sans les fournisseurs de MainActivity (`LocalTrainingSource`, mémoire volatile). Je ne l'ai pas isolé, et je n'ai pas mesuré si « Enregistrer » restait actif.
- Nature possible : écriture non voulue, si un brouillon périmé peut écraser une correction plus récente sans choix explicite.
- Suspects : `b133fade7` / `61e49f3ce` (2026-11-13, `git log -S training-correction-conflict`) et `c2c3ba647` (2026-11-13 19:25 Europe/Paris, dernière modification de TrainingPages2027.kt).

## Bilan final
- Vertes après alignement (7) : TrainingForegroundGesture, SessionContributionOrigin, Wave2Accessibility, CoachRunningTestApplication, CompositeCreationParentApplication, LiveEditDismissedOwnership, SetLoadEntryContinuity.
- Verte sans modification (1) : JournalGestureCrossHostRoom.
- Restent rouges, bugs produit : TrainingRecapInterruption (B1), SessionRecovery (B2), GoalDraftForms (B3), JournalUndoSource (B4), FinishedCorrection (B6).
- Restent rouges, non résolus : AmbitionDeclarationCreationApplication (B5, et `aPackUpgrade…` instable), RecapCorrectionRevision (B7).
- Reste rouge, question de règle : LiveEditAdmission (Q1).
- Aucun test affaibli. Tous les essais de diagnostic ont été retirés. Seuls des fichiers `src/test` de la liste et ce document ont été modifiés.
