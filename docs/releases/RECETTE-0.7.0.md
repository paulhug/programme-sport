# Recette de la version 0.7.0

**184 tests réussis**, sans échec ni test ignoré : 119 tests moteur, 19 tests des services/cartes et 46 tests Android locaux. Android Lint ne signale aucune anomalie. La construction complète a réussi en 222,2 secondes. Signature identique à celle des versions précédentes de l’essai 2.

## Construction et versions

Tâches exécutées : `:engine-core:test`, `:connectors:testDebugUnitTest`, `:app-ui:testDebugUnitTest`, `:app-ui:assemblePreview`, `:app-ui:lintPreview`. Application `com.programmesport.adaptive.preview`, version 0.7.0, code 10. Moteur 0.7.0, base 8, pack 1.3.0. Certificat comparé à l’identité de l’essai 2 sauvegardée dans `docs/preview-signing.json`.

## Contrôles déterminants

| Risque | Vérification |
| --- | --- |
| Même réduction uniforme après toute pause | `sevenThirteenFourteenAndTwentySevenDaysUseThreeMeasuredExposures` : trois phases, dose restaurée, ordre d’entrée sans effet |
| Une consultation, un refus ou l’échauffement avance la reprise | `viewingDecliningOrWarmingUpDoesNotAdvanceRecovery` |
| Dose partielle ou marge inconnue interprétée comme réussite | `partialUnknownMarginPainLightAndDegradedTechniqueCannotAdvanceAStage` |
| Une correction laisse un palier acquis fictivement | `correctedEarlierStageReplaysWithoutInventingLaterSuccesses`, `closedRecoveryRemainsReplayableAfterCorrectionAndRestore` |
| Un autre sport efface l’absence sur un exercice | `swimmingAndAnotherExerciseDoNotEraseTheSpecificInterruption` |
| Un record ancien devient la capacité actuelle | `afterTwentyEightDaysOldRecordsCannotPrescribeACurrentLoadedSession`, `missingTargetsDoNotTurnOldFactsIntoCurrentReferences` |
| RPE inventé pour le travail chronométré | `timedRecoveryUsesKnownDurationAndDeclaredEffortWithoutDefaultRpe` |
| Hausse sans palier ou baisse sur une seule séance | `twoSuccessesApplyOneRealIncrementToANewPrescriptionOnly`, `threeComparableDeclinesOutOfFourLowerOnlyOneConfirmedStep` et tests antérieurs du conseil |
| Le démarrage modifie la prescription sans nouvel aperçu | `changedInventoryCannotSilentlyAlterOrStartAnOutdatedPreview` |
| Préparer une suite modifie le passé ou compte une activité | `nextSessionShowsTheLoadChangeAndStartsExactlyThePreviewedPrescription`, `recoveryPreviewDoesNotAdvanceAStageAndKeepsTheRecordedSessionIntact` |
| Migration perdant les corrections 0.6 | `publishedVersionSevenKeepsCorrectionsOnUpgrade` : payload conservé, ancien champ d’adaptation absent, action EDIT_RESULT conservée |

Les suites antérieures sur la sauvegarde, la reprise de séance, les courbes, les croquis, la cartographie et le GPX restent incluses.

## Inspection visuelle et corrections issues des tests

Captures françaises du rendu natif sous Robolectric Android 16 : `22-prochaine-charge.png` pour la charge ancienne/nouvelle ; `23-reprise-progressive.png` pour l’étape et la dose de reprise. Elles utilisent exclusivement des fixtures.

Un test de frontière devait distinguer 28 jours jusqu’à la nouvelle exposition de 27 jours jusqu’à une exposition située la veille. Le calcul a été conservé ; le scénario a été corrigé pour représenter réellement 28 jours. Le test d’aperçu obsolète devait rechercher le dialogue sans supposer une seule racine Compose. Cette revue a aussi conduit à rendre l’erreur persistante dans l’aperçu, au lieu de dépendre du message situé derrière le dialogue.

## À vérifier sur le Galaxy S25+

1. Exporter le JSON, installer sans désinstaller l’essai 2, vérifier le journal et le matériel.
2. Ouvrir une séance guidée du journal et « Préparer la suite de cette séance ». Lire les changements éventuels puis fermer : aucune nouvelle activité ne doit apparaître.
3. Démarrer une proposition et vérifier que ses cibles correspondent à l’aperçu, avec la charge totale barre comprise ou la charge par main.
4. Pour une reprise proposée, vérifier le numéro d’étape et renseigner le réalisé, la technique et la marge. Une série non renseignée doit rester inconnue.
5. Corriger une série terminée, puis vérifier/exporter le journal. Les cartes et le matériel restent accessibles dans leurs emplacements précédents.

Aucune validation physique de cette version ni conformité complète V1 n’est revendiquée.
