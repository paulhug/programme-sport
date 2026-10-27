# Commandes de qualification

Répertoire de travail : `/workspace/copilot-functional-convergence`. Source `0327e314abf7872b5abd26128cb6a6798ca8692d`.

Gradle 9.6.0, JAVA_HOME Java 21, compilateurs JVM 17/21 déclarés ; SDK Android du laboratoire hôte. `/tmp/gradle167` appelle Gradle avec `--dependency-verification strict --console plain` et les toolchains locales. Aucun changement du fichier de vérification des dépendances. L'init script adapte uniquement le HOME de test, le proxy/CA hôte et le dépôt Maven de Robolectric ; il ne change aucune assertion, tâche, dépendance ou empreinte.

Invocation exacte :

```sh
#!/bin/bash
set -eu
export INTELLIGENCE_TOUR=1
export INTELLIGENCE_OUT=/workspace/copilot-functional-convergence/docs/evidence/functional-convergence-20261027/captures
/tmp/gradle167 \
 :engine-core:test --tests '*CapabilityCatalogTest' --tests '*TrajectorySimulatorV2Test' --tests '*AtlasTerrainTest' \
 :experience-2027:test --tests '*CopilotReadingsTest' --tests '*CopilotSurfacesTest' --tests '*SimulationFutureAdapterTest' \
 :exercise-visual-2027:test --tests '*Lcl43GuidesTest' --tests '*Lcl42GuidesTest' --tests '*Lcl37AdmissionTest' --tests '*FaultStudyTest' --tests '*CandidateGuides3DTest' --tests '*Rig3DTest' --tests '*ExerciseGuideTest' \
 :app-ui:testDebugUnitTest --tests '*AtlasActivityJourneyTest' --tests '*TimelineHealthBandTest' --tests '*GoalChangesP4Test' --tests '*ActionJourneyP4Test' --tests '*ActionCardP4JourneyTest' --tests '*IntelligenceJourneyTest' --tests '*SimulationP6JourneyTest' --tests '*HealthAssistantJourney152Test' --tests '*ConvergenceBindingsTest' \
 :app-ui:compileDebugSources -I /tmp/167-test-runtime.init.gradle --offline
```

Le log final est `strict-final.log`. Les résultats conservés par Gradle comme `UP-TO-DATE` sont identifiés dans le log : leurs entrées moteur/experience/visuel n'ont pas changé depuis l'exécution qualifiée précédente. Les tests Android sont réexécutés, et la compilation suit le SHA BuildConfig du commit indiqué. Les horodatages XML d'origine sont conservés dans `qualification-final.json`. Aucun `clean`, `assemble`, APK ou tâche de signature.
