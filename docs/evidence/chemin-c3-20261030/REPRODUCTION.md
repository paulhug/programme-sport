# Reproduire C3 — hôte et données synthétiques

Depuis `/workspace/programme-sport`. Outils présents sur cet hôte : Gradle 9.6.0, JDK Corretto 17, SDK existant. Les chemins peuvent être adaptés dans un autre clone ; aucune clé ni configuration de signature n'est requise. Le shell doit avoir accès au réseau autorisé pour les dépendances Maven. Pas d'APK ou d'instrumentation dans ce chantier.

```sh
export ANDROID_USER_HOME=/workspace/sport-android-user
export ANDROID_HOME=/workspace/sport-sdk
export ANDROID_SDK_ROOT=/workspace/sport-sdk
export JAVA_HOME=/workspace/sport-toolchain/java17
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
export CODEX_EXECUTED_SHA=$(git rev-parse HEAD)
/workspace/sport-toolchain/gradle-9.6.0/bin/gradle \
  :domain-model:test :content:test :engine-core:test --console=plain \
  -Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21
```

Commande ciblée pendant le développement : mêmes variables et commande Gradle, avec `:engine-core:test --tests '*CandidateCapacity*Test' --tests '*SelfModel*Test' --tests '*OutdoorCapacityBoundaryTest'`. Les deux tests rouges reproduisant les défauts du premier candidat : `--tests '*CandidateCapacityReaderTest.recordBudgetIncludesNestedSeriesAndSourceRecords' --tests '*CandidateCapacityReaderTest.injectedZoneAlsoAppliesToReusedP8Restrictions'` sur le code de production `53e87850` et les deux méthodes ajoutées depuis le commit suivant.

Exports régénérés par `CandidateCapacityBenchTest` :

- `engine-core/build/reports/chemin-c3/demos.json` : cinq rapports détaillés, preuves et inconnus.
- `engine-core/build/reports/chemin-c3/performance.json` : 0/1/100/1 000/10 000/20 000 activités, trois lectures sans cache par taille, médiane, delta de tas retenu après GC, pics observés par pool JVM. Les pics par pool ne sont pas simultanés et ne doivent pas être sommés comme pic RSS. Registre et génération hors chronométrage, une lecture vide d'échauffement, plafond de détail de 64 preuves par capacité.
- XML JUnit : `{domain-model,content,engine-core}/build/test-results/test/TEST-*.xml`.

Les valeurs mesurées restent celles de Linux/JVM. Ni latence Galaxy, pic RAM Android, coût de chargement du registre, IO Santé ni interface ne sont qualifiés. Une retenue faible après GC n'implique pas une faible allocation transitoire. Un dépassement des bornes interdit les conclusions ; il ne signifie pas que le moteur peut lire sans limite.

## Contrats documentaires préexistants

Les objets Git historiques doivent être présents. Les premiers essais sans eux produisent des erreurs d'environnement, conservées séparément. Récupération effectivement exécutée, sans changer de branche :

```sh
git fetch origin ab790926e31b3d79d4a2328d39203714313b7e07 d573d71a645661e553c64b207223de9f4dc141ce
git fetch origin 64fc1b4bdee965bd9f3afdf8c0ff5397bc3f15e3 2bfdcee8a0522ccd9ccb3bf8516f326178372eaa
git fetch origin e917de9b16e2d56d6c8bacb8cc1b5991f5c06984
python3 -m unittest discover -s tools/le_chemin_c0 -p 'test_*.py'
python3 -m unittest discover -s tools/assistant-bench/corpus/chemin-c1/c0-alignment -p 'test_*.py'
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
```

**C0 : quatre cas échouent sur la branche C3**, car leur verrou de réception n'autorise que les deltas historiques P5/P6 et refuse ces nouveaux fichiers. Ce n'est pas présenté comme vert. Aucun test, assertion, registre, empreinte de propriétaire ou allowlist n'est modifié pour contourner ce verrou. La conservation exacte des données C0/C1/C5 et de tous les fichiers de production hors des sept fichiers C3 est vérifiée dans PRODUCTION-INVENTORY.json.

Témoin effectué dans un worktree détaché, sans toucher à la branche centrale :

```sh
git worktree add --detach /workspace/scratch/c3-receiving-base 21e629feeecd71e37036f60b94690ab37b106e4e
python3 /workspace/scratch/c3-receiving-base/tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s /workspace/scratch/c3-receiving-base/tools/le_chemin_c0 -p 'test_*.py'
```

Ce témoin produit 82/82 verts et le rapport à jour. Le reçu de C3 ne remplace pas celui de C0 et n'approuve aucun périmètre. Une future réception sur la centrale devra consigner son delta exact suivant sa procédure de reçu, sans promouvoir les statuts.
