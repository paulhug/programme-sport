# Reçu — qualification du code 3a9860ad, 20 octobre 2026

Décision : **reçu avec réserves**.

SHA exécuté : `57316d6220ae565f99b860b64b6275d28b142c26` (2026-10-20 04:56:45 +0200). C'est le HEAD de `codex/beta-convergence-20261019` au départ, avant chaque campagne, et à la clôture. Code à qualifier nommé par le checkpoint 61 : `3a9860ad36bb3cd3c13cee079b6c5b665a0cb58f`.

Diff `3a9860ad..57316d62` : sept fichiers, tous documentaires (`HANDOFF.md`, deux contrats de couverture, quatre preuves JSON/Markdown du jalon 61). Aucun Kotlin, Java, Gradle, manifeste, workflow ni script de build. Les résultats ci-dessous sont ceux de `57316d62`. Ils ne reprennent ni `da826ee6` / #143, ni les donneurs, ni les gates hôte cités par Codex sur d'autres SHA.

`adb devices -l` à `2026-10-20T08:33:38+02:00` : liste vide. Aucune instrumentation exécutée. Aucun Galaxy.

Les runs 39360990280 et 39360990342 sont ceux que le checkpoint dit refusés avant runner. Cette qualification ne confirme pas la cause.

## Compilation — trois APK

Commande du checkpoint 61, exécutée sur `57316d62` :

`./gradlew :data-local:assembleDebugAndroidTest :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest --max-workers=2 --dependency-verification=strict --no-daemon --no-build-cache --console=plain`

Fenêtre `2026-10-20T08:13:22+02:00` → `2026-10-20T06:16:23+00:00`. Code 0. `BUILD SUCCESSFUL in 3m`, 166 tâches exécutées. JDK 17. `SAMSUNG_SDK_AAR` non défini. Aucune clé Preview/Release fournie. APK non publiés.

| APK | Octets | SHA-256 |
| --- | --- | --- |
| `app-ui/build/outputs/apk/debug/app-ui-debug.apk` | 174875152 | `cb9ac56e3bdd0256533a722322d4ce3091cfe2bfb40b8ca5d2cb0738d0e9a599` |
| `app-ui/build/outputs/apk/androidTest/debug/app-ui-debug-androidTest.apk` | 2988741 | `1a5e62827f65cfebc60e82046d1a268c03b76432ba2e33286dc9a622c0c27ab5` |
| `data-local/build/outputs/apk/androidTest/debug/data-local-debug-androidTest.apk` | 22017639 | `b52242165a29fced604ca7fc04a28a73066c27ca6d58bc5b348026d09d003740` |

`BuildConfig.SAMSUNG_HEALTH_SDK` du debug généré vaut `false`. Sans `-PsamsungSdkAar` et sans AAR sur la machine, `app-ui/build.gradle.kts` compile `src/withoutSamsung/kotlin`. L'AAR officiel 1.1.0 n'a pas été substitué. Le script de variante n'a pas été modifié. Les sources `src/samsung/kotlin` et `samsungTest` ne sont pas dans ces APK.

## JVM

`./gradlew :domain-model:test :content:test :engine-core:test :experience-2027:test :data-local:testDebugUnitTest --continue --dependency-verification=strict --no-daemon --console=plain`

Fenêtre `2026-10-20T08:17:32+02:00` → `2026-10-20T06:18:32+00:00`. Code 0. `BUILD SUCCESSFUL in 58s`. XML : 258 classes, 2112 tests, 0 échec, 0 erreur, 0 ignoré.

## Robolectric

`./gradlew :app-ui:testDebugUnitTest --continue --dependency-verification=strict --no-daemon --console=plain`

`SPORT_TEST_JAVA_HOME=/tmp/ps-tools/java21`. Fenêtre `2026-10-20T08:21:00+02:00` → `2026-10-20T06:32:26+00:00`. Code 0. `BUILD SUCCESSFUL in 11m 25s`. XML : 293 classes, 1375 tests, 0 échec, 0 erreur, 0 ignoré.

### #142

Le commit `ccb76248` n'est pas un ancêtre de cet arbre. Le finder est présent : `onNodeWithTag("battery-form-name-error", useUnmergedTree = true).performScrollTo().assertIsDisplayed()`, puis l'assertion de journal vide. Introduit dans `63a90b91` (2026-10-19 18:12:13 +0200).

`BatteryRealHostJourneyTest` sur ce Robolectric : 6 tests, 0 échec, XML `2026-10-20T06:22:32.234Z`. `claudeComposerCreatesOnlyTheExplicitBatteryAndNoScore` est vert (0,404 s).

## Décision

La compilation des trois APK demandés, la JVM hôte et le Robolectric `:app-ui:testDebugUnitTest` sont verts sur `57316d62`, dont le code est celui de `3a9860ad`. Réserves : sources Samsung non compilées faute d'AAR officiel ; tests instrumentés et Galaxy non exécutés (`adb` vide) ; cause du refus de runner non établie ici.
