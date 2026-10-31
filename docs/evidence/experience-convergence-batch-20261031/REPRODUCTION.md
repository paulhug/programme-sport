# Reproduire la réception ciblée

Source compilée/testée `202c059d972d81082bc48b58e48aaac7368b14bb`, depuis #246 `e549c3b604a9f64fa66170f1d204bbd4ac350eaa`. Utiliser un worktree indépendant ; ne pas modifier une branche source. Le HEAD documentaire ajoute seulement les preuves et l'autorisation du workflow natif. `SOURCE-FINGERPRINT.json` distingue ce suivi de workflow du code testé.

Environnement employé : Linux 16 Gio/quatre CPU, Gradle 9.6.0, JDK17 pour Gradle et JVM des moteurs, JDK21 pour les tests app-ui, SDK Android37/build-tools36. Variables `ANDROID_HOME`/`ANDROID_SDK_ROOT` vers le SDK, `JAVA_HOME` vers JDK17, `SPORT_TEST_JAVA_HOME` vers JDK21. Caches et outils externes au dépôt. Deux workers ; aucune réduction de mémoire ni modification de profil du dépôt.

La sélection exacte se trouve sous `host/selection.json`. Elle évite les jokers de classes et les campagnes générales. Équivalent structuré de la commande réellement exécutée :

```python
import json, subprocess
from pathlib import Path
receipt = Path('docs/evidence/experience-convergence-batch-20261031')
args = ['/workspace/sport-toolchain/gradle-9.6.0/bin/gradle']
for task, classes in json.loads((receipt / 'host/selection.json').read_text()).items():
    args.append(task)
    for name in classes:
        args += ['--tests', name]
args += [':app-ui:compileDebugAndroidTestKotlin', ':app-ui:lintDebug',
         '--max-workers=2', '--dependency-verification=strict',
         '--no-daemon', '--console=plain',
         '-Dorg.gradle.java.installations.paths=/workspace/sport-toolchain/java17,/workspace/sport-toolchain/java21']
subprocess.run(args, check=True)
```

Adapter les chemins d'outils à la machine, sans désactiver la vérification des dépendances. Sur le banc utilisé, `JAVA_TOOL_OPTIONS=-Duser.home=/workspace/sport-android-user`, `ANDROID_USER_HOME=/workspace/sport-android-user` et `GRADLE_USER_HOME=/workspace/sport-build/gradle-home` isolent les caches. Résultats : 128 cas/17 classes, sans échec/ignoré. Les XML sont groupés par module et `host/cases.json` déduplique les identités. `host/execution.txt` conserve SHA, tâches et terminaison ; les avertissements de compilation ne sont pas copiés mécaniquement. Lint brut nouveau conservé, pas l'ancien rapport #245.

Contrôles complémentaires réellement exécutés :

```bash
python3 -m unittest discover -s tools/native-durability -p 'test_*.py'
python3 tools/check_compose_imports.py
python3 tools/check_ci_supply_chain.py
python3 tools/check_workflow_refs.py
python3 tools/check_workflow_self_trigger.py
```

Pour la contre-épreuve du bilan, dans un autre worktree de la candidate, appliquer `git apply -p0 docs/evidence/experience-convergence-batch-20261031/development/RED-reproduction.patch`, puis le seul filtre `com.programmesport.experience.training.TrainingEngineTest.aPerformedSetThenDeferredExerciseRemainsPartialAfterStopping`. Le patch rétablit la branche pending de #248, sans changer le test. Le cas doit produire PARTIAL attendu/DEFERRED obtenu ; les empreintes exactes sont dans `development/RED-metadata.json`. Ne pas modifier le test ni faire passer ce rouge pour le résultat final.

Les SHA256/SHA512 Windows ont été calculés après téléchargement HTTPS de l'artefact Google officiel ; URL, taille et entrées de JAR dans `WINDOWS-AAPT2.json`. Aucun exécutable Windows lancé.

## Reprise native et autorisation

**Aucun APK assemblé par cette réception locale.** L'assemblage a été refusé par le contrôle automatique, même après vérification des garanties privées. Obtenir d'abord une autorisation explicite du propriétaire pour les APK debug/androidTest strictement internes et éphémères, sans distribution ni changement de signature. Ne pas appliquer le label `native-fixtures-approved` sans cet accord. Les scripts de sécurité et assertions sont conservés.

Après cet accord seulement, l'assemblage interne pourra compléter le contrôle DEX/packaging ; après rétablissement des runners seulement, exécuter le workflow `.github/workflows/experience-batch-reception.yml` sur le SHA approuvé. Son plan `experience-batch` sélectionne exactement les deux méthodes, via le lanceur `ui_platform.py --disposable-install --classes`. KVM et API34 sont obligatoires ; aucun repli TCG.

Le premier run [41147264127](https://github.com/paulhug/programme-sport/actions/runs/41147264127) n'a eu aucun runner ni étape et ne constitue aucune qualification native. Son état exact est dans `NATIVE.json`. Ne pas rejouer dix campagnes identiques. Exiger deux suites avec résultats effectifs, pas seulement compilation, installation, prévol ou job ignoré. Les artifacts du workflow contiennent uniquement les rapports, jamais les APK.
