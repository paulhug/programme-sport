# Corrections baseline A — réception préparatoire finale

Base : `0ff02a7782e1760e6453a63df1155f81eb4627ac`. Worktree isolé : `/workspace/baseline-correction-overlay`.
30 patches SHA256 vérifiés avant application, sans conflit ; diff-check réussi.
70 fichiers :4 production,66 tests/support. Aucun Gradle, commit ou changement central.

Production :
- `app-ui/src/main/kotlin/com/programmesport/adaptive/AmbitionRevisionController.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt`
- `data-local/src/main/kotlin/com/programmesport/LocalStore.kt`
- `engine-core/src/main/kotlin/com/programmesport/SessionActionSafety.kt`

Les recouvrements AppModel (Safety, restorehealth, exportfeedback, planning) et BackupConvergenceSafetyTest (owner, CW068) s’appliquent sans intervention. Les autres fichiers sont disjoints.

117/117 échecs app originaux, répartis sur56classes, appartiennent à une classe corrigée reçue ; aucun cas manquant. Ceci prouve la couverture de sources, pas le succès des tests. Le reçu original conserve2702tests/117échecs/0erreur/5ignorés. Voir failure-class-coverage.json.

Classes modifiées (63) :
- `com.programmesport.adaptive.ActivityCourseBindingTest`
- `com.programmesport.adaptive.AmbitionAdoptionTest`
- `com.programmesport.adaptive.AmbitionConfigurationTest`
- `com.programmesport.adaptive.AmbitionDeclarationSourceRepositoryTest`
- `com.programmesport.adaptive.AmbitionPlacementApplicationJourneyTest`
- `com.programmesport.adaptive.AmbitionRecreationJourneyTest`
- `com.programmesport.adaptive.AquaticLearningPersistenceTest`
- `com.programmesport.adaptive.AssistantMemoryIntegrationTest`
- `com.programmesport.adaptive.AssistantPurgeRaceTest`
- `com.programmesport.adaptive.BackupConvergenceSafetyTest`
- `com.programmesport.adaptive.BatteryCanonicalJourneyTest`
- `com.programmesport.adaptive.BenchmarkIntegrationTest`
- `com.programmesport.adaptive.CalibrationIntegrationTest`
- `com.programmesport.adaptive.CoachCycleIntegrationTest`
- `com.programmesport.adaptive.CoachJourneyTest`
- `com.programmesport.adaptive.CorrectionIntegrationTest`
- `com.programmesport.adaptive.D37MainPracticeJourneyTest`
- `com.programmesport.visual.AuthoredRenderLock2027Test`
- `com.programmesport.visual.IllustrationCoverage2027Test`
- `com.programmesport.CwEngines002GoldenTest`
- `com.programmesport.adaptive.AmbitionPlannedSessionSafetyTest`
- `com.programmesport.SessionActionSafetyRefusalTest`
- `com.programmesport.adaptive.AmbitionRevisionControllerTest`
- `com.programmesport.adaptive.RestoreHealthConsentSafetyTest`
- `com.programmesport.adaptive.AppModelJournalRecoveryTest`
- `com.programmesport.adaptive.DetailedBodyJourneyTest`
- `com.programmesport.adaptive.EditorialPersistenceTest`
- `com.programmesport.adaptive.EquipmentRangeIntegrationTest`
- `com.programmesport.adaptive.ExtendedRunningJourneyTest`
- `com.programmesport.adaptive.FeatureDiscoveryJourneyTest`
- `com.programmesport.adaptive.FunctionalConvergenceRepositoryTest`
- `com.programmesport.adaptive.GoalLifecycleJourneyTest`
- `com.programmesport.adaptive.SportJournalBackupReliabilityCampaignTest`
- `com.programmesport.adaptive.LargeSportBackupRestoreTest`
- `com.programmesport.adaptive.HealthIntegrationTest`
- `com.programmesport.adaptive.HealthSyncIntegrationTest`
- `com.programmesport.adaptive.HeldPathRepositoryTest`
- `com.programmesport.adaptive.HeldPathTwelveWeekJourneyTest`
- `com.programmesport.adaptive.LiveEditIntegrationTest`
- `com.programmesport.adaptive.LocalIntegrationTest`
- `com.programmesport.adaptive.PainFollowupIntegrationTest`
- `com.programmesport.adaptive.EditorialExportRelayTest`
- `com.programmesport.adaptive.AuditResetIntegrationTest`
- `com.programmesport.adaptive.OutdoorLocalDataResetTest`
- `com.programmesport.adaptive.EncryptedBackupIntegrationTest`
- `com.programmesport.adaptive.PlatformDurableRecoveryTest`
- `com.programmesport.adaptive.RepositoryRestoreSafetyTest`
- `com.programmesport.adaptive.RestoreSafetyAuditTest`
- `com.programmesport.adaptive.RunningBenchmarkJourneyTest`
- `com.programmesport.adaptive.RunningGoalsJourneyTest`
- `com.programmesport.adaptive.RunningOpponentJourneyTest`
- `com.programmesport.adaptive.RecoveryIntegrationTest`
- `com.programmesport.adaptive.SecurityAudit027IntegrationTest`
- `com.programmesport.adaptive.SecurityIntegrationTest`
- `com.programmesport.adaptive.SportJournalJourneyTest`
- `com.programmesport.adaptive.TrustJourneyTest`
- `com.programmesport.adaptive.WeeklyBudgetsPersistenceTest`
- `com.programmesport.adaptive.WorkoutStudioPersistenceTest`
- `com.programmesport.adaptive.WorkoutStudioSportJourneysTest`
- `com.programmesport.adaptive.PourquoiCheminToolContractTest`
- `com.programmesport.adaptive.PlanningJourneyTest`
- `com.programmesport.adaptive.RunSessionSheetJourneyTest`
- `com.programmesport.adaptive.WorkoutStudioAdvancedJourneyTest`

Régressions liées supplémentaires :
- `com.programmesport.visual.D35B6AdmissionTest`
- `com.programmesport.WeeklyCapabilityTest`
- `com.programmesport.chemin.c4.D44UltraSupervisionTest`

Les30patches sont copiés et revérifiés sous patches/. Inputs et script utilisent ces copies persistantes ; chaque entrée conserve originPath et SHA256. Aucune dépendance/tmp pour la reproduction.

Reproduction sur checkout isolé propre à la base exacte :
`python3 /workspace/baseline-correction-evidence/apply.py /chemin/checkout`
Le script refuse un checkout modifié et vérifie tous les hashes avant toute application. L’ordre helperd514→49e94 est conservé ; H4 précède L2. Le manifeste sépare production/test, identifie les origines et SHA256 finaux.

Limite : namespace propriétaire par instance DB dans le helper, sans prétendre une continuité inventaire/clé entre réouvertures. Contrôles Room, chiffrage/authentification et checkpoints restent réels dans la portée hôte. Aucune preuve SQLCipher/appareil ni succès de qualification encore revendiqués.
