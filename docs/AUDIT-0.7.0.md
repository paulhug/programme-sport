# Audit demandé de Programme Sport 0.7.0

## Périmètre

L’utilisateur a précisé que la version à vérifier était **0.7**, qu’il fallait réaliser les manques éventuels et qu’il ne souhaitait pas recevoir à nouveau cette version. Cet audit confronte les engagements de `releases/BILAN-0.7.0.md`, `releases/RECETTE-0.7.0.md` et `PLANIFICATION-0.7.0.md` au code, aux fichiers sauvegardés et aux tests exécutés. Les sections 26.3, 42.6 et les invariants de conservation du cahier des charges 1.9.1 restent applicables.

## Conclusion

Le travail annoncé est présent et conservé. Un défaut du contrôle de démarrage a été reproduit puis corrigé dans le code courant, en conservant les ajouts 0.8. La correction porte sur la fraîcheur des données utilisées et leur protection jusqu’à l’enregistrement. Elle ne réécrit aucune prescription passée.

## Vérification point par point

| Engagement 0.7 | Code et contrôle exécuté | Résultat |
| --- | --- | --- |
| Préparer une suite depuis le journal sans enregistrer d’entraînement | `prepareNext`, `repeat`, `nextSessionShowsTheLoadChangeAndStartsExactlyThePreviewedPrescription` | Présent ; lecture du journal rendue actuelle par le correctif |
| Au plus trois suites récentes parmi les candidats d’Aujourd’hui | `Engine.recommend`, `repeatCandidatesUseCurrentActivityFactsAndPreserveClosedAndLiveSessions` | Présent ; activité supprimée et séance en cours ne deviennent pas de nouveaux faits |
| Deux réussites comparables avant hausse d’un palier confirmé | `Progression.advise`, `twoSuccessesApplyOneRealIncrementToANewPrescriptionOnly` et `ExerciseProgressTest` | Présent ; aucune masse intermédiaire inventée, maintien si données requises absentes |
| Trois séances sous la cible sur quatre avant baisse d’un palier | `threeComparableDeclinesOutOfFourLowerOnlyOneConfirmedStep` | Présent ; séries, répétitions et repos conservés |
| Reprise par exercice aux frontières 7/13/14/27 jours | `sevenThirteenFourteenAndTwentySevenDaysUseThreeMeasuredExposures` | Présent ; 70/80/90 puis retour à la référence, avec arrondi explicite |
| Au moins 28 jours : nouvelle référence requise | `afterTwentyEightDaysOldRecordsCannotPrescribeACurrentLoadedSession`, `missingTargetsDoNotTurnOldFactsIntoCurrentReferences` | Présent ; vieux records non présentés comme référence actuelle |
| Refus, lecture, échauffement et séries insuffisantes ne valident pas une phase | `viewingDecliningOrWarmingUpDoesNotAdvanceRecovery`, `partialUnknownMarginPainLightAndDegradedTechniqueCannotAdvanceAStage` | Présent ; aucune progression sur simple consultation |
| Autre sport, activité future et nouvelle interruption | `swimmingAndAnotherExerciseDoNotEraseTheSpecificInterruption`, `shortBreakDoesNotCreateASpecialModeAndFutureEventsCannotEndABreak`, `aNewInterruptionStartsFromTheLastConfirmedReducedDose` | Présent ; références spécifiques et ordre temporel contrôlés |
| RIR/RPE inconnus restent inconnus ; doses mixtes non modifiées arbitrairement | `timedRecoveryUsesKnownDurationAndDeclaredEffortWithoutDefaultRpe`, `mixedDosesDoNotSilentlyReduceTwoVariablesAtOnce` | Présent |
| Corrections historiques rejouées et faits bruts conservés | `correctedEarlierStageReplaysWithoutInventingLaterSuccesses`, `closedRecoveryRemainsReplayableAfterCorrectionAndRestore` | Présent ; correction et restauration réexécutées |
| Aperçu revalidé avant démarrage | `changedInventoryCannotSilentlyAlterOrStartAnOutdatedPreview` + nouveau test de décalage UI/Room | **Défaut supplémentaire trouvé et corrigé**, détails ci-dessous |
| Migration 7→8 et sauvegardes | `publishedVersionSevenKeepsCorrectionsOnUpgrade`, suites `UpgradeTest` et `LocalIntegrationTest` | Présent ; corrections et prescriptions conservées |
| Fonctions antérieures conservées | Suites cartes, GPX, annulation, navigation, minuteurs, 200 exercices et lexique | Tests inclus dans la vérification globale ; aucun nouvel appel réseau de 200 km revendiqué |

## Défaut reproduit et réparation

Le code de lancement utilisait `state.value`, un instantané destiné à l’écran. Dans le scénario reproduit, le journal confirme le retrait du palier de 62,5 kg pendant que l’écran conserve encore sa liste antérieure. Le lancement immédiat acceptait la séance à 62,5 kg. Le test échoue sur une **séance réellement créée dans la base de test**, pas uniquement sur un message absent.

Les fichiers `AppModel.kt` et `LocalStore.kt` étaient identiques dans les sources publiées 0.7 et 0.8 ; leurs empreintes comparées sont conservées dans `evidence/audit-0.7.0/affected-source-identity.json`. La reproduction a été exécutée avant correction sur la branche courante, puis le même scénario a été conservé pour contrôler le correctif.

Réparation : lire les événements actuellement enregistrés pour préparer et lancer ; recalculer la proposition à partir de cette lecture ; comparer les révisions examinées dans la transaction d’écriture. Une modification intermédiaire du matériel, une restriction ajoutée ou une référence supprimée refuse le lancement sans ajouter de décision ni de séance. Une nouvelle validation sur un état actuel permet un lancement normal.

Tests ajoutés : `committedInventoryChangeIsCheckedBeforeTheUiReceivesIt` et `aChangeBetweenValidationAndCommitCannotWriteASessionOrDecision`. Un ancien test de préférences a aussi été synchronisé avec l’arrivée de la valeur enregistrée dans le flux UI ; la fermeture du dialogue seule ne prouvait pas cette arrivée.

## Intégrité et construction

Les quatre fichiers archivés 0.7 correspondent aux empreintes de livraison ; l’archive ZIP passe son contrôle CRC. L’APK conservé annonce bien `com.programmesport.adaptive.preview`, version 0.7.0/code 10, et sa signature APK v2 est vérifiée. Certificat SHA-256 : `df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`.

Les traces de sauvegarde indiquent un premier transfert échoué, puis une seconde tentative réussie pour les quatre fichiers. Aucun fichier de travail annoncé pour la 0.7 n’a été trouvé manquant. Les originaux restent inchangés ; aucune nouvelle livraison 0.7 n’est envoyée.

**184 tests de la 0.7 archivée réussis** (119 moteur, 19 services/cartes, 46 Android), sans échec ni test ignoré. Reconstruction complète réussie ; son empreinte de sources est strictement identique à celle de la livraison 0.7. Android Lint : aucune anomalie.

**200 tests du code corrigé réussis** (129 moteur, 19 services/cartes, 52 Android), sans échec ni test ignoré. Construction complète réussie, Android Lint : aucune anomalie. Les deux nouveaux contrôles de démarrage sont inclus.

Reconstruction exacte 0.7 : cinq tâches réussies en 917.74 secondes (cache de dépendances initialement vide). Empreinte des sources : `08b56f067768e523c45680d4a2003e299aaf85f19937b91abe1bdd766447b725`.

Correctif courant : cinq tâches réussies en 176.21 secondes. Empreinte des sources : `ed172a18fd3ada6be92dd4626221ec273b76b501e4189469569ddf75858a89af`.

Tâches communes : `:engine-core:test`, `:connectors:testDebugUnitTest`, `:app-ui:testDebugUnitTest`, `:app-ui:assemblePreview`, `:app-ui:lintPreview`.

Les rapports exécutés et le défaut reproduit avant correction sont conservés sous `docs/evidence/audit-0.7.0`. Les captures et scénarios utilisent des données synthétiques.

## Limites conservées

Cet audit confirme le périmètre de l’incrément 0.7, pas la totalité de la V1. Les cycles course/ruck, progressions par variantes, modèle anatomique complet, connecteurs réels et autres exigences ouvertes restent suivis dans `COUVERTURE.md`. Aucune validation physique Galaxy S25+ n’est annoncée. La capture fournie, de 84 × 1536 pixels, ne permet pas de lire son éventuel message d’erreur ; il n’est donc pas établi que le défaut reproduit ici soit celui qu’elle illustre.
