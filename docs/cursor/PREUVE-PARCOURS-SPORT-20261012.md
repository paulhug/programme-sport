# Preuve — parcours sportif sur la base Cursor

12 octobre 2026. Branche `cursor/android-convergence-2027`, HEAD `da882e2718b983155c752f7e8eb266856b04f4bf`, identique à `origin`. Aucun fichier Kotlin n'est modifié par cette note. Aucune APK. Aucune Release. Aucune clé Preview.

## Parcours déjà dans l'application

Les sept pas existent. Ils utilisent les moteurs déjà assemblés (`Coach.build`, `Engine.recommend`, `SessionReducer`, `PrescriptionPlanning`). Rien de ce parcours n'appelle `SportLoop`.

| Pas | Où c'est | Ce qui a été revu |
| --- | --- | --- |
| Plusieurs objectifs | `CoachScreen`, entrée « Objectifs et trajectoire » | `CoachJourneyTest` 8/8, `GoalLifecycleJourneyTest` 2/2, `CoachCycleJourneyTest` 12/12, JDK 21 |
| Séance justifiée | accueil Entraînement, « Pourquoi cette séance ? » (`hero.reasonsFr`) ; aperçu : `whyFr` de `DecisionExplainer` quand la cause est connue | `Training2027JourneyTest` 8/8, JDK 17, SDK 34 |
| Prescription complète | `PlanPreviews.of`, carte d'étape | même suite : la prévisualisation affiche la dose et ne démarre qu'au toucher |
| Réaliser et corriger | `TrainingLive2027`, `SessionReducer` : pouce, repos sans avance, annulation, matériel occupé, pause, arrêt anticipé | même suite, 8 méthodes |
| Enregistrer l'activité | `AppModel.save` / le récapitulatif `EDIT_RESULT` | couvert par les parcours de séance et d'historique qui passent |
| Revoir la progression | `Progress2027` | `Progress2027JourneyTest` 5/5, `ProgressGoalLifecycleJourneyTest` 3/3, JDK 17 |
| Prochaine proposition | historique « Préparer la suite de cette séance », puis `PrescriptionPlanning` | `PlanningJourneyTest` : 2 méthodes passent (inventaire changé, inventaire engagé). Les deux autres cherchent d'anciens libellés |

L'aperçu affiche `whyFr` (« Progression prévue… », « Reprise après N jours… ») quand `LegacyDecisions` connaît la cause, et « Adapté : » seulement si la cause est inconnue (`TrainingPages2027.kt`). `Training2027JourneyTest` vérifie déjà l'absence de « Adapté : » quand il n'y a pas d'ajustement. Les deux échecs de `PlanningJourneyTest` cherchent « Adapté : » et « Reprise · étape 1/3, cible 70 % », qui sont les mots du moteur, remplacés à l'écran par la phrase de l'Experience. La fonction est là. Les tests ne sont pas réécrits pour devenir verts.

`TrajectoryExplainer` existe et n'est pas branché : l'accueil a déjà ses raisons. Le brancher ferait une seconde phrase.

## Ce qui n'est pas raccordé, et pourquoi

| Livraison | SHA | Décision |
| --- | --- | --- |
| L-ML-06-rev1 | `1a3c230` | fiche reçue. `SportLoop` reste un banc. Non appelé |
| L-ML-07 | `f6b78da` | fiche reçue, non auditée. Les plafonds de course et le grip ne sont pas copiés. Les tests auteur ne qualifient pas |
| L-CL-09 | `102f8289` | compilation de la branche Claude. Non intégrée. Les deux correctifs ne manquent pas sur cette base |
| L-CL-10 / CL-13 | `9bcd1c7e` / `89524b4d` | Claude valide esthétiquement R10–R12 sur `49fba882`. Le corps de `ListRow` de CL-13 n'est pas qualifié et n'est pas copié |
| L-GK-13 | `2e4f60e` | non audité. N'hérite pas de `50c70cfc` |
| L-GK-11 | `715d2cc` | déjà qualifié sous conditions. Pas de consommateur produit. La sonde reste hors produit |
| L-ML-05 | `de188529` | déjà qualifié. Aucun `.kt` de plus que `2e6cba8` |
| Cycle 7 | éditorial `2b5051f` | republie L-ML-05 et L-GK-11. Ne nomme aucun SHA de ce tableau |

## Tests exécutés ici

JDK 17 (`/usr/lib/jvm/java-17-openjdk-amd64`), vérification de dépendances stricte. Les classes épinglées SDK 34 : 17 méthodes, 0 échec (`Training2027JourneyTest` 8, `Progress2027JourneyTest` 5, `ProgressGoalLifecycleJourneyTest` 3, `AssistantSavedObjectsJourneyTest` 1). Dix-neuf autres classes s'arrêtent sur `Android SDK 36 requires Java 21`. Ce n'est pas un défaut du produit. Journal : `/tmp/sport-path-tests.log`.

JDK 21, avec la toolchain 17 pour `engine-core` (`-Porg.gradle.java.installations.paths`). 147 tests terminés, 13 échecs, 134 réussites. `BUILD FAILED` à cause de ces 13 lignes, pas d'une compilation. Journal : `/tmp/sport-path-j21.log`.

Les 13 lignes sont 6 méthodes :

| Méthode | Lectures | Classement |
| --- | --- | --- |
| `PlanningJourneyTest.nextSessionShowsTheLoadChangeAndStartsExactlyThePreviewedPrescription` | « Suite · Force test » est trouvé. « Adapté : » ne l'est pas | libellé dépassé. L'écran dit `whyFr` |
| `PlanningJourneyTest.recoveryPreviewDoesNotAdvanceAStageAndKeepsTheRecordedSessionIntact` | « Reprise · étape 1/3, cible 70 % » absent | même cause. La phrase Experience est « Reprise après N jours… étape 1 sur 3 » |
| `FeatureDiscoveryJourneyTest.CourseSearchInBuilderNeverPresentsASquatAsTheResult` | le nœud trouvé est « LE GESTE DU JOUR · FICHE ESSENTIELLE, Squat au poids du corps » | assertion globale dépassée. Le filtre du compositeur exclut déjà `run` / `walk` / `recovery` et passe par `ContentSearch`. Le geste du jour reste composé sous le dialogue |
| `UiJourneyTest.emptyJournalDoesNotInventPerformanceAndNavigationWorks` | la progression 2027 est atteinte. « Votre profil » (`FitText`) n'est pas trouvé | l'écran existe. `NavigationRoutesTest` ouvre le profil et trouve « Vos repères et votre espace personnel. » |
| `UiJourneyTest.preferencesSaveDecimalMinutesAndReopenTheSamePace` | « Préférences et disponibilités » n'est pas trouvé | le bouton est toujours dans `ProfileScreen`. Le test ne fait pas l'`awaitText` du parcours de navigation |
| `DiagnosticsJourneyTest.reportIsOpenedFromProfileCopiedOnlyByChoiceAndNeverIncludesTheJournal` | « Informations de diagnostic » n'est pas trouvé. La comparaison de journal n'est pas atteinte | même famille. Les assertions de sécurité ne sont pas adaptées |

Classes vertes sur JDK 21, parmi celles que Claude signalait en échec sur sa branche : `AuditResetIntegrationTest` 2, `BenchmarkJourneyTest` 4, `CalibrationJourneyTest` 3, `CoachCycleJourneyTest` 12, `CoachJourneyTest` 8, `EquipmentRangeJourneyTest` 3, `GoalLifecycleJourneyTest` 2, `LiveEditJourneyTest` 15, `NavigationRoutesTest` 19, `PerformanceReviewJourneyTest` 8, `ProductChartGapsTest` 2, `RunningBenchmarkJourneyTest` 4, `RunningProgramsJourneyTest` 2, `AssistantSavedObjectsJourneyTest` 1, `SecurityIntegrationTest` 5, `EncryptedBackupIntegrationTest` 6.

Les 59 échecs de L-CL-09 ne sont pas ce résultat. Aucun test n'est supprimé.

## Stratégie instrumentée

Les 10 tests (`OutdoorPlanning2027InstrumentedTest` 9, `OutdoorPositionDiagnosticInstrumentedTest` 1) sont compilés et non lancés. KVM est utilisable sur cet hôte. L'invité s'arrête après le streamer Bluetooth : `adb` sans appareil, `sys.boot_completed` non lu. Dernière tentative déjà close. Elle n'est pas recommencée.

Prochaine campagne, dans cet ordre :

1. Un hôte, ou un appareil physique, où `adb devices` montre `device` et `getprop sys.boot_completed` vaut `1`.
2. Lancer les 10 tests déjà compilés, sans les réécrire.
3. Sur Galaxy, les sessions A à J de `docs/RECETTE-GALAXY-EXPERIENCE-2027.md`. Le candidat préparé reste 0.46.0, code 56. Il n'est pas publié.

Pas d'APK pour remplacer cette campagne. Pas de nouvelle clé Preview.

## Préparation d'une grosse bêta Galaxy

Pas prête. R10–R12 sont validés esthétiquement par Claude sur le banc desktop (L-CL-10), pas sur un téléphone. Les sessions A à J ne sont pas exécutées. Les 10 instrumentés ne sont pas lancés. P46-02 à P46-10, SEC-O2, HEALTH-01, AI-01 et G46-MAP-01, 02 et 05 restent ouverts. P46-01 est un acquis partiel. Le parcours sportif décrit ci-dessus tient en Robolectric, pas sur Galaxy.
