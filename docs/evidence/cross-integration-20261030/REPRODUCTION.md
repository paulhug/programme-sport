# Rejouer la candidate combinée

Source figée : `1d8d3c152cc48a761240db81b50279e9d75745b6`. Gradle 9.6.0 vérifié, dépendances en mode strict, SDK Android officiel ; Gradle/JVM purs sous JDK17, tests app-ui sous JDK21 (Robolectric API34/36). Linux amd64, quatre processeurs disponibles. Complément de fixtures unitaires `8459bcb9f8fdcfd6acdc8672f88c22d12dc8c190` : six cas et Lint rejoués ; code main/AndroidTest/banc identique au SHA natif figé. Les XML font foi pour les identités et résultats ; les cas répétés ne sont comptés qu'une fois.

```sh
./gradlew :domain-model:test :engine-core:test :content:test :connectors:testDebugUnitTest :data-local:testDebugUnitTest :experience-2027:test --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
python3 docs/evidence/cross-integration-20261030/replay-ui.py
./gradlew :app-ui:lintDebug --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
python3 -m unittest discover -s tools -p 'test_check_compose_imports.py'
python3 tools/check_compose_imports.py
python3 -m unittest discover -s tools/native-durability -p 'test_*.py'
python3 tools/check_ci_supply_chain.py
python3 tools/check_workflow_refs.py
python3 tools/check_workflow_self_trigger.py
```

`replay-ui.py` utilise les 75 classes exactes et accepte `CROSS_GRADLE` pour un exécutable installé. Les tâches domain-model/content initialement à jour ont été forcées par leur option de tâche `--rerun` lors du passage app-ui, sans recompiler inutilement toutes les dépendances. Les six modules sont complets ; app-ui est ciblé, aucune autre classe app-ui n'est déclarée exécutée. Le passage élargi a utilisé le worktree dont les octets de code correspondent au SHA figé ; le passage app-ui/domain/content a commencé après son commit. Les empreintes couvrent aussi tous les tests.

Le workflow `cross-integration-reception.yml` utilise les mêmes actions épinglées, SDK, vérification des fixtures, prévol KVM, collecteur et scripts que la réception Outdoor. La campagne `cross-integration` reprend intégralement ses quatre invocations puis ajoute uniquement `NativeFunctionalConvergenceTest#widgetHostAndChapterImageUseRealAndroidAndReturnWithoutSharingPrivateData` (budget historique 300 s). Aucun test natif reçu n'est modifié. Sur un AVD possédé par le banc :

```sh
python3 tools/native-durability/accelerated.py --preflight-only --output build/reports/cross-integration-native/preflight
python3 tools/native-durability/accelerated.py --campaign cross-integration --output build/reports/cross-integration-native/campaign
```

Les fixtures internes Debug sont compilées et contrôlées par SHA-256 ; elles ne sont pas des APK utilisateur. L'AVD est API34 google_apis x86_64/KVM, GPU logiciel, sans repli CPU TCG. Le filtrage des pushes réutilise le garde Outdoor avec les entrées engine-core/experience/domain supplémentaires ; un historique absent exige toujours le natif. Les reçus documentaires seuls ne relancent pas les fixtures. Les preuves hôte simulées ne sont jamais prises pour des instrumentations.

Les mesures GLM sont celles du test reçu : même JVM, mondes synthétiques sur cinq ans, oracle puis version optimisée entrelacés, un échauffement de chaque calcul, cinq répétitions à 36/2 000 activités et trois à 10 000. Toutes les sorties restent structurellement égales. Aucune conclusion sur les FPS, le GPU, la RAM ou le temps Android ne découle de ces mesures ; la compilation app-ui pouvait partager le CPU du banc.
