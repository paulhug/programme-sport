# Reproduire cette réception indépendante

Base `1134cb7c384ecc0cc231907c0c4220a808fb49fe`, production et tests hôtes `2d4b7b0002e24286c2bc59c4329a21006a1b4d4d`, fixture native finale `d68aad668ee292e98e2350f0c1e0bfcb429b614f` (correctif natif seulement), puis complément unitaire de capture `50fa8099ce5a6351b07ba6ef07cddc2daac6934f`. Le commit de clôture contient uniquement des documents/preuves ; vérifier `CODE-FINGERPRINT.json` avant de réutiliser les résultats. Les documents MiniMax sont archivés verbatim sous `source-minimax-05d982a6/` ; leur ancienne recette mémoire n'est pas notre recette.

## Hôte

Banc utilisé : Linux, limite cgroup 16 Gio, quatre CPU ; Gradle 9.6.0/JDK17, app-ui tests JDK21, SDK Android officiel préinstallé. Le SDK, Gradle et les caches sont externes au dépôt. Les chemins ci-dessous décrivent ce banc, pas une exigence de placement sur une autre machine.

```bash
export JAVA_TOOL_OPTIONS=-Duser.home=/workspace/sport-android-user
export ANDROID_USER_HOME=/workspace/sport-android-user
export ANDROID_HOME=/workspace/sport-sdk/android-sdk
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export JAVA_HOME=/workspace/sport-toolchain/java17
export SPORT_TEST_JAVA_HOME=/workspace/sport-toolchain/java21
export GRADLE_USER_HOME=/workspace/sport-build/gradle-home
```

La passe consolidée a utilisé `host/memory-profile.gradle` : JVM de test 800m, métaspace 1000m, SerialGC, un fork parallèle, renouvelé toutes les deux classes ; pas de limite ajoutée au cache de code. Cela reprend le profil JVM final déclaré par MiniMax, **sans reproduire sa limite système de 3 Go**. Ne pas comparer directement les durées des deux machines.

Commande équivalente de sélection, avec arguments structurés pour conserver les filtres propres à chaque tâche :

```python
import json, subprocess
from pathlib import Path
receipt = Path('docs/evidence/minimax-final-reception-20261030')
args = ['/workspace/sport-toolchain/gradle-9.6.0/bin/gradle',
        '-I', str(receipt / 'host/memory-profile.gradle'),
        ':app-ui:testDebugUnitTest']
for name in json.loads((receipt / 'host/app-ui-classes.json').read_text()):
    args += ['--tests', name]
args += [':connectors:testDebugUnitTest']
for name in ['RouteOrderedServiceTest', 'RouteAlternativeIntegrationTest']:
    args += ['--tests', '*' + name]
args += [':engine-core:test']
for name in ['TrajectorySimulatorV2Test', 'RouteAlternativeSearchTest']:
    args += ['--tests', '*' + name]
args += [':app-ui:lintDebug', '--max-workers=1', '--dependency-verification=strict',
         '--no-daemon', '--console=plain',
         '-Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21']
subprocess.run(args, check=True)
```

Les XML de cette passe sont sous `host/consolidated/`, les 116 identités de cas dédupliquées sous `host/cases.json`, le résultat Lint sous `host/lint-results-debug.xml`. `host/consolidated-execution.txt` conserve le profil réellement appliqué et la fin `BUILD SUCCESSFUL` (10 min 17 s). Les tâches de compilation à jour ont été réutilisées ; les tâches de test sélectionnées ont été exécutées. Le worktree de référence a compilé et exécuté la classe de fiche exercice sur `1134cb7c` (`host/reference-execution.txt`).

Contrôles complémentaires :

```bash
python3 -m unittest discover -s tools/native-durability -p 'test_*.py'
python3 tools/check_compose_imports.py
python3 tools/check_ci_supply_chain.py
python3 tools/check_workflow_refs.py
python3 tools/check_workflow_self_trigger.py
```

Les contre-épreuves rouges sont conservées sous `development/`. `BASELINE-RECIPE.json` distingue le SHA de production de celui de la fixture indépendante superposée dans un worktree détaché. Les ratés de configuration de nos premiers pilotes ne sont ni des défauts MiniMax ni des succès de qualification. Aucun nouveau Ignore ni relâchement d'assertion.

## Android natif

Workflow dédié `.github/workflows/minimax-final-reception.yml`, PR #245 empilée sur #243. Il vérifie le SHA checkout, les protections CI et le banc, compile les fixtures internes existantes, puis utilise le moteur qualifié :

```bash
python3 tools/native-durability/accelerated.py --campaign minimax-final-reception --output build/reports/minimax-final-native/campaign
```

API34 Google APIs x86_64, KVM obligatoire, GPU logiciel ; trois méthodes AndroidTest réelles, données synthétiques. Le nouveau cas effectue les vrais passages fiche → lecture contextuelle de la question → Copilote → même lecture contextuelle et vérifie le journal, le contexte, le clavier réel et la géométrie. Deux méthodes déjà reçues contrôlent les autres retours, la recréation et la décision. Les marqueurs unitaires simulés du banc Python sont exclus des résultats natifs : seules les lignes de l'exécution effective de cette campagne sont des preuves.

Le workflow conserve uniquement les rapports, trois jours ; aucune APK n'est publiée en artifact ou comme livraison utilisateur. Les empreintes d'entrées APK internes servent à rattacher l'instrumentation à la source, pas à revendiquer une Release. Les marqueurs assainis extraits du job et le verdict exact sont archivés dans ce reçu. Référence du premier lancement : [41120946455](https://github.com/paulhug/programme-sport/actions/runs/41120946455). Consulter `VALIDATION.json` pour son résultat et tout éventuel lancement ultérieur motivé.

Ne pas relancer pour un changement documentaire : le workflow et son garde de portée sélectionnent le delta du push. Aucune campagne Outdoor ou GLM n'est répétée ici ; leurs sources et garanties conservées sont contrôlées dans `REUSE-AND-PRESERVATION.json`.

## Résultat du second lancement et reprise

Le premier lancement a compilé les fixtures et exécuté trois cas : deux anciens réussis, nouveau cas échoué sur notre attente du titre fusionné avant l'entrée Copilote. Résultats assainis pérennes dans `native/first-run.json`.

Le correctif `d68aad66` a recompilé AndroidTest et repassé Lint (`host/native-fixture-compile-execution.txt`). [41124816042](https://github.com/paulhug/programme-sport/actions/runs/41124816042), deux tentatives : scope sans runner/étapes, native ignoré (`native/runner-block.json`). Aucun nouveau résultat natif. Après rétablissement de GitHub Actions, rejouer les jobs échoués de ce run sans changer le SHA ni les assertions. Vérifier que les trois suites ont effectivement des cas passés ; un job seulement compilé ou ignoré ne qualifie pas le retour.

Le complément `50fa8099` restaure seulement l’appel optionnel `capture("clair-fil-avenirs")` retiré dans le delta MiniMax ; il ne change pas la production ou AndroidTest. La vérification ciblée avec `INTELLIGENCE_TOUR=1`, `INTELLIGENCE_OUT=<dossier>` et le filtre `*IntelligenceJourneyTest.anEmptyJournalKeepsTheBriefQuietAndTheOrbCalmWithoutAnyModel` exerce réellement l’export. Il s’agit d’un rejeu d’un cas déjà inclus dans les 116, pas d’un 117e cas distinct.
