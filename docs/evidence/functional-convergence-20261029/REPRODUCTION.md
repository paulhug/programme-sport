# Reproduction — convergence fonctionnelle

Base historique : `95cfb4d37dc90b779d91297971fcefbfca2d8d2e`. Les empreintes du code effectivement exercé sont dans VALIDATION-HOST.json. Les huit résultats data-local et la sélection Robolectric ont été rejoués après le dernier garde CANCELLED. Les 52 tests moteur restent associés aux entrées moteur inchangées ; quatre contrats JVM C1/M6 ont ensuite été rejoués sur le candidat final.

JDK 17 pour Gradle 9.6.0 ; SPORT_TEST_JAVA_HOME pointe vers JDK 21 pour Robolectric ; SDK officiel Android configuré. Vérification des dépendances stricte. Adapter les chemins de l’environnement, pas les contrats.

```sh
gradle :app-ui:testDebugUnitTest --tests '*FunctionalConvergenceRepositoryTest' --tests '*FunctionalConvergencePrivacyTest' --tests '*HealthContentionConvergenceTest' --tests '*WeeklyActionsP4Test' --tests '*WeekReviewJourneyTest' --tests '*HealthRestoreCleanupTest' --tests '*BackupRestoreReliabilityCampaignTest' --tests '*SportJournalBackupReliabilityCampaignTest' --tests '*RepositoryRestoreSafetyTest' --tests '*OutdoorRestorePublicationTest' --tests '*HealthAssistantJourney152Test' --tests '*AssistantConversationLayoutTest' --tests '*AssistantLifecyclePlatformTest' --tests '*AssistantThreadPlatformTest' :app-ui:compileDebugAndroidTestKotlin --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
gradle :app-ui:testDebugUnitTest --tests '*HealthDenseConvergenceBenchmarkTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0
python3 tools/le_chemin_c0/review_c1.py --check
python3 tools/le_chemin_c0/audit_m6.py --check
python3 tools/assistant-bench/corpus/chemin-c5-preuves/review_reception.py --check
```

Les filtres --tests s’appliquent à la tâche de test immédiatement concernée : exécuter séparément les sélections data-local et moteur. Aucun résultat compilé ou simulé ne remplace une instrumentation.

Les deux rouges de production sont conservés séparément : RESET_STEP sur séance terminée produit COMPLETED à tort sur la base ; le garde CANCELLED manque dans le premier correctif `8a22955b`. Les tests verts finaux conservent ces deux assertions. Le retour Santé est démontré par le test existant non modifié HealthAssistantJourney152Test.

La qualification native utilise le workflow codex-convergence-candidate, campagne functional-convergence, les cinq méthodes explicites de suite_plan dans tools/native-durability/accelerated.py et un package Debug jetable protégé. Ne pas lancer ce banc sur un journal personnel. Les APK sont internes, jamais une livraison utilisateur.

Sélections hôte complémentaires effectivement exécutées (chaque tâche de test séparée) :

```sh
gradle :app-ui:testDebugUnitTest --tests '*AssistantContextV2JourneyTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
gradle :data-local:testDebugUnitTest --tests '*ReviewedHealthPagesTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
gradle :engine-core:test --tests '*SessionTest' --tests '*SessionTimeTest' --tests '*LiveSessionEditingTest' --tests '*SportReceptionLoopTest' --tests '*SelfModelETest' --tests '*SelfModelERestrictionsTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
gradle :engine-core:test --tests '*CheminC1CorpusReplayTest' --tests '*M6ExistingSolversEvidenceTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
```

Source native finale : `421316409bb287369fdb38256b2980ebf08e2496`, run `40872780220`. Le code produit/instrumentation reste identique à `6c69ef7c` ; le décompte du reçu hôte CI passe de 33 à 37. Les empreintes exactes du candidat sont dans QUALIFIED-SOURCE-FILES.json ; CHANGED-FILES.json garde l’inventaire du candidat précédent épinglé à son propre SHA.

Reprise native après les deux échecs de fixture du run 40872780220 :

```sh
python3 tools/native-durability/accelerated.py --campaign functional-health-followup --output build/reports/codex-beta-native
```

Elle exige SDK officiel, APK internes vérifiées et KVM. Le lanceur crée son émulateur jetable. Il conserve base/Keystore entre invocations : le test dense, qui exige une archive vide et nettoie son propre jeu, doit précéder l’observation Santé du scénario de retour. Ne pas ajouter pm clear ni retirer NONEMPTY_HEALTH_FIXTURE_REFUSED. Cette reprise exécute deux cas ; elle ne relance pas les trois passages réussis et ne les réattribue pas au nouveau SHA.
