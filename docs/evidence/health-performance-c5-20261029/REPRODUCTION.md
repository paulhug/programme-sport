# Reproduction — Santé dense / C5

Depuis la convergence, conserver les objets Git du témoin `639134f661fec5709cd2462e1b89d66a48dd8a03`, de la base `7e16754f53dbec0553b657b971c4ae4d49272d9e` et de #238 `2bfdcee8a0522ccd9ccb3bf8516f326178372eaa`. Ne pas partir de main. Dépendances Gradle en vérification stricte ; JDK17 pour la compilation, JDK21 via SPORT_TEST_JAVA_HOME pour les tests UI. SDK Android officiel, sans SDK Samsung optionnel dans cette campagne.

Exécuter les commandes Gradle **séquentiellement** dans un checkout. Les filtres portent sur le seul Test de leur commande ; les autres classes compilées ne sont pas créditées comme exécutées.

```sh
./gradlew :domain-model:test --tests 'com.programmesport.healtharchive.*' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
./gradlew :data-local:testDebugUnitTest --tests '*ArchiveFingerprintEquivalenceTest' --tests '*ReviewedHealthPagesTest' --tests '*EncryptedArchiveTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
./gradlew :app-ui:testDebugUnitTest --tests '*HealthPageOrderConvergenceTest' --tests '*HealthProjectionReliabilityTest' --tests '*HealthDenseConvergenceBenchmarkTest' --tests '*FunctionalConvergencePrivacyTest' --tests '*HealthFineSessionPerformanceTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
./gradlew :app-ui:testDebugUnitTest --tests '*HealthHistoryPlatform2027Test' --tests '*HealthMixedArchiveStressTest' --tests '*HealthMultiYearResumeTest' --tests '*HealthDenseHistory2027Test' --tests '*HealthPortableRecoveryTest' --tests '*HealthContentionConvergenceTest' --tests '*HealthAssistantJourney152Test' --tests '*HealthRestoreCleanupTest' --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
./gradlew :app-ui:compileDebugAndroidTestKotlin --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0
python3 -m unittest discover -s tools/assistant-bench/corpus/chemin-c1/c0-alignment -p 'test_*.py'
python3 -m unittest discover -s tools/assistant-bench/corpus/chemin-c5-preuves -p 'test_*.py'
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/validate_protocoles.py --reference 613e3c25a8381641bd2d6b1ab91173dfb33c83cf
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/test_validate_protocoles.py
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/reproduire_defauts.py --check
python3 tools/assistant-bench/corpus/chemin-c5-protocoles/build_sha256sums.py --check
python3 -m unittest discover -s tools/native-durability -p 'test_*.py'
```

Le benchmark hôte écrit `app-ui/build/reports/functional-convergence/health-dense.json` ; il utilise Framework SQLite et 60 enregistrements mensuels, et ne se compare pas aux valeurs ART quotidiennes. Effacer trois caches dérivés ne vide ni le cache OS ni le JIT. La fixture native utilise 3 652 enregistrements quotidiens, deux producteurs, 1 095 600 points. Elle n’accède à aucun fournisseur de Santé.

La recette native est dans `.github/workflows/codex-convergence-candidate.yml`, sélection `[candidate-qualification] [health-performance]`, runner jetable API34/KVM. Elle exécute les 172 cas hôte, construit et vérifie les trois APK courantes, puis construit le témoin avec le pilote courant épinglé et mesure ses deux cas. Elle conserve les APK courantes sans les reconstruire et mesure leurs six parcours. Le manifeste `baseline-source.json` prouve les sept seuls overlays de test/outillage et l’absence de delta runtime. Le comparateur `compare_health.py` refuse les SHA différents des attendus, PID identiques, nombres de points erronés, reçus incomplets/rouges et environnements différents. Le témoin peut échouer sans empêcher la recette courante ; le garde final refuse néanmoins une comparaison si le témoin a échoué. Ses fixtures Python ne sont pas des preuves matérielles.

Le scénario discriminant de pages est également rejoué en contrôle local : remplacer seulement `HealthDataStore.kt` par son contenu Git à `f693b702`, exécuter `HealthPageOrderConvergenceTest`, conserver son XML rouge, restaurer exactement le fichier de `eae67fb9`, puis rejouer le même test sans changer ses assertions. Le résultat attendu est « 3 décodages attendus, 4 observés » avant, puis un succès après, avec ordre public, originaux et intégrité vérifiés. `PAGE-ORDER-REPRODUCTION.json` épingle les deux fichiers, le test et les XML. Toujours restaurer le fichier dans un trap et vérifier un diff runtime vide. Ce rejeu contrôlé mélange volontairement un seul ancien fichier avec les autres sources actuelles ; ce n’est pas une qualification globale de f693b702.

Si le répertoire personnel du lanceur est en lecture seule, configurer uniquement le `user.home` du JVM de test vers un répertoire jetable inscriptible et `robolectric.offline=true` avec `robolectric.dependency.dir` contenant les JAR Android instrumentés existants et vérifiés. Les erreurs initiales de boucle locale et de verrou Robolectric sont conservées séparément ; elles ne démontrent pas le défaut des pages. Ne pas remplacer le SDK ni modifier les tests pour ces erreurs de lanceur.

Pas de KVM local dans cet environnement ; ne pas remplacer cette qualification par un SDK inventé ou un émulateur logiciel présenté comme comparable. Les APK Debug sont des entrées de laboratoire, jamais une distribution utilisateur. Archives Sport/Santé/Outdoor séparées, aucune transaction globale. Galaxy et TalkBack réels restent à qualifier selon la recette physique antérieure ; lectures seules sur journal réel, import/correction/confirmation/restauration uniquement sur journal de test isolé.

Après réception, vérifier le manifeste du dossier sans dépendance supplémentaire, depuis la racine du dépôt :

```sh
python3 - <<'PY'
import hashlib, json
from pathlib import Path
root = Path('docs/evidence/health-performance-c5-20261029')
manifest = json.loads((root / 'MANIFEST.json').read_text())
expected = {row['path']: row for row in manifest['entries']}
actual = {str(p.relative_to(root)) for p in root.rglob('*') if p.is_file() and p != root / 'MANIFEST.json'}
assert set(expected) == actual
for relative, row in expected.items():
    path = root / relative
    assert not path.is_symlink()
    content = path.read_bytes()
    assert len(content) == row['bytes']
    assert hashlib.sha256(content).hexdigest() == row['sha256'], relative
print('Manifest verified:', len(expected), 'files')
PY
```

Le manifeste vérifie l'intégrité de la copie, pas une signature ou une qualification matérielle supplémentaire. Pour rejouer uniquement le calcul du comparatif sur les reçus permanents, sans réexécuter Android :

```sh
python3 tools/native-durability/compare_health.py --root docs/evidence/health-performance-c5-20261029/native-22eb37a5
```

Le comparateur doit reproduire le JSON conservé à l'identique. Une nouvelle exécution native sur un autre runner constitue une nouvelle paire, à épingler séparément ; ne pas remplacer silencieusement les mesures de ce reçu.
