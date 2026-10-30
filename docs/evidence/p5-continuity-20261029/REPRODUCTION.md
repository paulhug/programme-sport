# Reproduire la campagne P5

Le SHA effectivement qualifié et l’identifiant de campagne sont dans VALIDATION.json, reçu final créé après terminaison. Les campagnes intermédiaires conservent leurs propres SHA ; une compilation seule ne suffit pas.

Sur un checkout propre et isolé du code à qualifier, avec JDK 17, JDK 21 désigné par SPORT_TEST_JAVA_HOME, SDK Android officiel et dépendances vérifiées :

```sh
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0
python3 -m unittest discover -s tools/native-durability
./gradlew :engine-core:test --tests '*SportPlannerP5CommitmentsTest' --tests '*SportPlannerHorizonPastSlotsTest' --tests '*SportPlannerCivilTimePolicyTest' :experience-2027:test --tests '*LifeTimelineTest' --tests '*HealthAxesDurationTest' :app-ui:testDebugUnitTest --tests '*TimelineHealthBandTest' --tests '*TimelineP5ContinuityTest' --tests '*HealthProjectionReliabilityTest' --tests '*HealthFineSessionPerformanceTest' --tests '*HealthDenseConvergenceBenchmarkTest' --tests '*LifeThreadJourneyTest' --tests '*HealthPortableRecoveryTest' --tests '*HealthRestoreCleanupTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
GITHUB_SHA=$(git rev-parse HEAD) python3 tools/native-durability/p5_host_receipt.py
```

La sélection doit produire 26 tests moteur, 11 modèle/axes et 31 Robolectric, zéro échec, erreur ou ignoré. Les XML d’une autre sélection doivent être isolés : le collecteur refuse un nombre différent, il ne complète pas le reçu avec d’anciennes preuves. Les métriques P5 sont émises dans system-out des XML ; HOST-PERFORMANCE.json les reproduit sans nouvelle exécution.

L’instrumentation exige Linux/KVM accessible et un émulateur officiel API34 x86_64 jetable. La chaîne exacte de préparation, vérification des APK et préflight est dans .github/workflows/codex-convergence-candidate.yml au SHA du reçu. Après construction Debug interne et vérification des empreintes par les outils existants :

```sh
python3 tools/native-durability/accelerated.py --campaign p5-continuity --output build/reports/codex-beta-native/p5
```

Le plan sélectionne uniquement NativeFunctionalConvergenceTest#timelineP5ReadsCivilHistoryAndDeclaredFutureWithoutWritingTheJournal. Il doit produire un résultat complet, un test exécuté, zéro échec/ignoré, le SHA de source et les deux empreintes APK correspondant au manifeste de fixtures. Les autres classes AndroidTest et l’APK bibliothèque sont seulement compilés dans cette campagne.

Ne jamais exécuter cette fixture sur un appareil personnel : elle prépare et nettoie son journal et son archive synthétiques. Aucun APK n’est fourni par ce dossier. RECETTE-PHYSIQUE.md couvre séparément les vérifications Galaxy/TalkBack non exécutées ici.

DURATION-REPRODUCTION.json et MOVE-REPRODUCTION.json épinglent les versions avant/après, les contre-épreuves et leurs empreintes. Pour les reproductions rouges, employer un checkout de test isolé de la version avant avec le test nommé de la version après ; ne pas réécrire la convergence publiée.
