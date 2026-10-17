# Qualification finale ciblée

Commande exécutée via le lanceur local sport46-launch.py (JDK Temurin 17, Gradle 9.6.0) :

```sh
:engine-core:test --tests '*SportLab46IntegrationTest' --tests '*FirstTrainingTest' --tests '*SessionOnDemandTest' --tests '*SessionOnDemandConversationTest' --tests '*SessionOnDemandBridgeTest' --tests '*SessionOnDemandQualificationTest' --tests '*SessionOnDemandVolumeTest' --tests '*AssistantOnDemandIntegrationTest' --tests '*AssistantTurnPlannerTest' --tests '*AssistantTurnRunnerTest' :experience-2027:test --tests '*UnknownLoadIntegrationTest' --tests '*TrainingEngineTest' :app-ui:testDebugUnitTest --tests '*AssistantSessionPrefillTest' --tests '*FirstPullupAssessmentUiTest' --tests '*SportLab46LoadUiTest' --tests '*SportLab46PersistenceTest' --tests '*UsabilityControlJourneyTest' --tests '*UsabilityControlSheetTest' --tests '*SessionChangeGuardTest' --tests '*Training2027JourneyTest' :app-ui:lintDebug
```

Options : `--no-daemon --max-workers=1 --no-watch-fs --console=plain --dependency-verification=strict`. JAVA_HOME JDK17, ANDROID_HOME SDK public officiel ; cache Gradle isolé. Init-script local : transmission des propriétés proxy et truststore du runtime aux forks Test, `robolectric.dependency.repo.url=https://repo.maven.apache.org/maven2`, timeout Test 8 minutes. Commande globale bornée à 15 minutes. Aucun ignoreFailures, aucune assertion neutralisée, aucun changement CI publié.

Compilation Kotlin des sources et des tests effectuée par les dépendances de ces tâches. Aucun assemble, aucune instrumentation, aucun gate neuf modules.
