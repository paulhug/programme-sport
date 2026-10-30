# Reproduction

Banc local : Debian 12, 2 vCPU, **3 Go de RAM, pas de swap** (`swapon` refusé par le sandbox).
Toolchain restauré par le script du dépôt, empreintes vérifiées :

```sh
python3 tools/restore_android_toolchain.py \
  --archives <cache-des-archives> --destination <banc>
```

Restauré et vérifié : Gradle 9.6.0, Corretto 17.0.20.1 (build), Corretto 21.0.12.1 (tests),
`platforms/android-37.0`, `build-tools/36.0.0`, `platform-tools` r37.0.1.

> Le script exige `tarfile.extractall(filter=…)` : **Python ≥ 3.11.4**. Le Python 3.11.2 du banc
> échoue ; un CPython 3.13.18 autonome a été utilisé hors dépôt.

## Variables

```sh
export JAVA_HOME=<banc>/java17
export SPORT_TEST_JAVA_HOME=<banc>/java21
export ANDROID_HOME=<banc>/android-sdk
export SPORT_GRADLE_BIN=<banc>/gradle-9.6.0/bin
export GRADLE_USER_HOME=<cache-gradle>
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties   # non commité
```

`app-ui/build.gradle.kts` appelle `git rev-parse HEAD` : un dépôt Git local est nécessaire.
Les empreintes Gradle sont vérifiées strictement (`--dependency-verification=strict`).

## Réglage mémoire du banc (3 Go, sans swap)

Deux configurations, selon la phase. Un seul JVM à la fois : le daemon Gradle et le JVM de test se
disputent la mémoire, et le kernel tue le premier si les deux grossissent.

**Compilation** (le compilateur Kotlin est la mémoire dominante) :

```sh
gradle --no-daemon --max-workers=1 \
  -Dorg.gradle.jvmargs="-Xmx1500m -XX:MaxMetaspaceSize=700m -XX:+UseSerialGC" \
  -Dkotlin.compiler.execution.strategy=in-process \
  <tâches> --dependency-verification=strict
```

**Tests `app-ui`** (Robolectric domine : beaucoup de classes chargées, métaspace) :

```sh
gradle --no-daemon --max-workers=1 \
  -I <init-memory> -I <init-memory-appui> \
  -Dorg.gradle.jvmargs="-Xmx380m -XX:MaxMetaspaceSize=224m -XX:+UseSerialGC" \
  -Dkotlin.compiler.execution.strategy=in-process \
  :app-ui:testDebugUnitTest --dependency-verification=strict
```

```groovy
// init-memory-appui.gradle
allprojects {
    tasks.withType(Test).configureEach {
        maxHeapSize = "1400m"
        maxParallelForks = 1
        forkEvery = 5
        jvmArgs += ["-XX:MaxMetaspaceSize=512m", "-XX:+UseSerialGC"]
    }
}
```

`forkEvery` n'est pas cosmétique : à 0, un seul JVM accumule toutes les classes Robolectric et meurt
en `OutOfMemoryError: Metaspace` ; à 6, chaque redémarrage ré-instrumente le jar Android et la suite
devient inutilement lente.

## Commandes de qualification

```sh
# Modules JVM
gradle :domain-model:test :engine-core:test :content:test \
       :connectors:testDebugUnitTest :data-local:testDebugUnitTest :experience-2027:test \
       --dependency-verification=strict

# Écran Android (Robolectric)
gradle :app-ui:testDebugUnitTest --dependency-verification=strict

# Cas ciblés du correctif
gradle :connectors:testDebugUnitTest \
  --tests com.programmesport.RouteOrderedServiceTest \
  --tests com.programmesport.RouteAlternativeIntegrationTest \
  --dependency-verification=strict
```

## Audit du dépôt

```sh
python3 -m unittest discover -s tools -p 'test_*.py'    # 26 tests d'outillage
python3 tools/check_repository.py                        # 0 anomalie sur 8 612 fichiers
```

`check_repository.py` exige un index Git (`git ls-files --stage`) : sans clone natif, un `git init`
local suivi de `git add -A -f` fournit l'index. Le mode `--history` (audit de l'historique complet)
reste impossible sans transport Git authentifié : **c'est une limite de ce banc, pas une preuve verte**.

## Ce qui n'a pas pu être exécuté ici

* Tests instrumentés (`androidTest`) : **pas de `/dev/kvm`**, aucun émulateur possible.
* Appareil physique, Galaxy, TalkBack réel, SDK Samsung : non qualified.
* Aucune APK, aucune signature, aucun `git push` natif (le transport Git n'a pas d'authentification
  dans cet environnement ; la publication passe par les outils de l'App GitHub).
