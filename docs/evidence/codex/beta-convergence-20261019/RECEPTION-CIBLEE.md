# Qualification indépendante du nouvel arbre commun — commandes proposées

À exécuter par Oki sur le **SHA exact publié dans la PR #112**, après sa file actuelle. Aucune commande ci-dessous n'est présentée comme exécutée par Codex. Une seule campagne Gradle à la fois ; pas de gate complet de 1 238 tests pour ce premier checkpoint. Vérifier `git rev-parse HEAD` avant et après chaque lot et conserver commandes, codes de sortie et XML. L'échec d'un groupe n'autorise pas à ignorer ses cas.

## 1. Compilation stricte sans génération d'APK

Dans l'environnement disposant du SDK et des dépendances officiels :

```sh
gradle --dependency-verification=strict --no-daemon --console=plain \
 :domain-model:compileKotlin :domain-model:compileTestKotlin \
 :engine-core:compileKotlin :engine-core:compileTestKotlin \
 :experience-2027:compileKotlin :experience-2027:compileTestKotlin \
 :data-local:compileDebugKotlin :data-local:compileDebugUnitTestKotlin :data-local:compileDebugAndroidTestKotlin \
 :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin :app-ui:compileDebugAndroidTestKotlin
```

Conserver aussi la compilation du canal Samsung selon la recette existante et l'AAR officiel disponible ; aucune nouvelle version, clé, dépendance ou vérification assouplie. Les sources androidTest compilées ne sont pas des tests instrumentés exécutés.

## 2. Réception JVM ciblée

```sh
gradle --dependency-verification=strict --no-daemon :engine-core:test \
 --tests '*FirstTrainingTest' --tests '*ActivityFormCorrectionTest' \
 --tests '*ActivityCivilTimeTest' --tests '*OutdoorTimezoneTest' \
 --tests '*OutdoorJournalContractTest' --tests '*OutdoorRecordingJournalTest'
gradle --dependency-verification=strict --no-daemon :experience-2027:test \
 --tests '*HealthSyncTest' --tests '*BackfillLedgerTest' \
 --tests '*OutdoorCivilPresentationTest' --tests '*SportNamesTest' --tests '*ProgressRhythmTest' \
 --tests '*OnDemandWordsTest' --tests '*SessionStopTest'
```

## 3. Parcours Android et persistance ciblés

Le runner Robolectric d'Oki utilise JDK21 ; le build garde sa configuration habituelle. Deux groupes successifs, puis les contre-épreuves existantes pertinentes :

```sh
SPORT_TEST_JAVA_HOME=<jdk21> gradle --dependency-verification=strict --no-daemon :app-ui:testDebugUnitTest \
 --tests '*PlanningCivilCorrectionJourneyTest' --tests '*PlanningUndoReceiptJourneyTest' \
 --tests '*PlanningSheetReachability*' --tests '*PlanningDstBoundaryTest' \
 --tests '*FirstPullupProgramJourneyTest' --tests '*FirstPullupFeedbackTest' \
 --tests '*FirstPullupAssessmentUiTest' --tests '*FirstPullupJournalTest' \
 --tests '*SportConvergenceJourneyTest'
SPORT_TEST_JAVA_HOME=<jdk21> gradle --dependency-verification=strict --no-daemon :app-ui:testDebugUnitTest \
 --tests '*HealthBackfillHostTest' --tests '*HealthBackfillV2PersistenceTest' \
 --tests '*HealthRecentReadStoreTest' --tests '*OutdoorRecordingRuntimeTest' \
 --tests '*OutdoorTraceBackupTest' --tests '*OutdoorRestorePublicationTest' \
 --tests '*OutdoorCivilDateJourneyTest' --tests '*ActivityTimestampJourneyTest' \
 --tests '*ActivityFormIntegrityJourneyTest' --tests '*SportNamesConvergenceTest' \
 --tests '*ProgressRhythm2027JourneyTest' --tests '*Training2027JourneyTest' \
 --tests '*SessionChangeTest' --tests '*SessionChangeGuardTest' --tests '*OnDemandJournalStartTest'
```

En complément des assertions nouvelles : `HealthPlatformStoreTest` (révisions/déduplication/restauration), `OutdoorJournalJourneyTest` (liaisons et suppression), `SessionChangeTest`, `SessionChangeSheetTest`, `SessionChangeCompactSheetTest`, `OnDemandJournalStartTest`, `SportLab46LoadUiTest` et `UnknownLoadIntegrationTest` pour les charges réelles, unités, conventions, échauffement/repos/retour au calme. Les classes sont dans les modules indiqués par leurs chemins du registre. Les filtres ne dispensent pas des adjacents révélés par un échec.

Les scénarios qui modifient le fuseau global restaurent sa valeur ; ne pas les lancer concurremment dans la même JVM. Le chiffrement PBKDF2 reste hors d'un budget d'attente de base de données ; ne réduire ni son coût ni ses garanties. Si un test révèle une course, attendre la révision/confirmation réelle plutôt qu'un délai arbitraire.

## 4. Instrumentation et physique

Instrumentation et Galaxy ne sont pas validés. Réutiliser les bancs natifs existants lors de la qualification autorisée ; ne pas produire une APK utilisateur ou signer une candidate pour ce checkpoint. Les limitations SDK/fournisseurs et l'environnement Galaxy doivent rester séparées des succès JVM/Robolectric. Le propriétaire autorisera la génération bêta après réception complète.

## 5. Surveillance des réceptions

Relever les HEAD #110/#111, les ports Android Planning/Grokmistral/Grok et Claude avant chaque prochain commit de code. Aucun port concurrent n'est inventé en attendant. Toute nouvelle livraison avec contrat et preuve suffisante peut être reçue indépendamment des autres selon le registre `CONVERGENCE-BETA-RECEPTIONS-20261019.md`.
