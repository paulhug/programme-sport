# Bancs de convergence Experience 2027

`./tools/platform-2027/experience-convergence/check.sh` compile le vrai Android et exécute uniquement les suites de cette convergence. SDK/JDK/Gradle du projet, AAR Samsung officiel fourni par le propriétaire, vérification Gradle et locks inchangés. Java 21 ou ultérieur pour Robolectric API 36 (`SPORT_TEST_JAVA_HOME`), JDK 17 disponible pour les modules JVM. Les classes Robolectric de cette preuve sont exécutées dans des JVM séparées pour borner leur état Skia ; la configuration CI générale reste inchangée. Aucun APK ni gate historique.

Les tests utilisent des données synthétiques. Robolectric dessine via Skia et utilise SQLite de test ; il ne valide ni Galaxy, ni TalkBack parlé, ni SQLCipher/Keystore Android natifs, ni mort OS.

Les lignes `CONVERGENCE_ROBOLECTRIC` mesurent des attentes jusqu'à l'apparition des faits/semantics dans l'hôte intégré. Elles incluent synchronisation Compose, calcul, dessin et banc JVM ; elles ne sont ni des frames GPU mesurées ni une promesse de latence téléphone. Ne les mélanger à aucun ancien benchmark isolé. Le rapport Work indique les commandes effectivement exécutées et leurs résultats.

## Convergence n°3 — borne `21cc301`

`bash tools/platform-2027/experience-convergence/third-wave.sh` rejoue les seules suites
Pédagogie/tempo/Outdoor et les parcours transversaux concernés. Java 21 pour Gradle, JDK 17
pour les modules JVM et `SPORT_TEST_JAVA_HOME` pour le runner ; AAR Samsung officiel via
`SAMSUNG_SDK_AAR`. L'init local borne cette recette Robolectric à **API 34**, une classe par
JVM. Les configurations API 36 restent disponibles hors de ce banc ; aucune preuve API 36
n'est déduite de cette exécution.

Les preuves MapLibre JNI, ressources réellement installées, SQLCipher et Keystore utilisent
le [banc natif](../../native-durability/README.md), sur émulateur/appareil explicitement
sélectionné. Il refuse une installation debug existante sans marqueur de fixture. Les APK
debug/test sont internes à l'instrumentation ; ce script ne les construit pas et ne produit
aucun APK utilisateur, Release, version ni gate complet.

Après `PedagogyInventoryPlatformTest`, régénérer et vérifier l'inventaire :

```sh
python tools/pedagogy/build_pedagogy_inventory.py build --platform-facts app-ui/build/pedagogy/android-sketches.json
python tools/pedagogy/build_pedagogy_inventory.py check --platform-facts app-ui/build/pedagogy/android-sketches.json
```

Les tests mesurent les chemins réels de chargement/caches/scènes/JSON ; les temps JVM,
Robolectric, View/JNI et Galaxy restent séparés dans le rapport et les preuves structurées.

### Smokes natifs de cette vague

Sur une installation debug **jetable** et un device explicitement choisi, compiler les seuls
binaires internes puis utiliser les deux runners existants :

```sh
./gradlew :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest :data-local:assembleDebugAndroidTest
python tools/native-durability/run.py --serial emulator-5554 \
  --classes 'com.programmesport.NativeDatabaseDurabilityTest#productionFactoryUsesCipherKeystoreWalAndReopensExactly,com.programmesport.NativeJournalRecoveryTest#independentDatabaseHandlesCannotResurrectAPurgedConversation,com.programmesport.NativeJournalRecoveryTest#sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation' \
  --output docs/evidence/experience-convergence-2027-3/native-library
python tools/native-durability/ui_platform.py --serial emulator-5554 --disposable-install \
  --classes 'com.programmesport.adaptive.NativePlatformDurabilityTest#all201ExerciseSheetsLoadFromTheInstalledApplicationResources,com.programmesport.adaptive.NativePlatformDurabilityTest#nativeMapMovesBetweenPlannerAndOutingWithoutRecreationOrCameraLoss,com.programmesport.adaptive.NativePlatformDurabilityTest#realActivityRecreationKeepsCommittedDataAndViewModelDraftOutOfTheBundle,com.programmesport.adaptive.NativePlatformDurabilityTest#productionOfflineFactoryReopensReadyPackagesAndNeverPromotesAPartialDownload,com.programmesport.adaptive.NativePlatformDurabilityTest#realForegroundServiceRejectsOldNotificationAndStopsAfterDurableFinish,com.programmesport.adaptive.NativePlatformDurabilityTest#nativeRepositoryRebuildPreservesHealthConsentAndTheModelEnvelopeBoundary' \
  --output docs/evidence/experience-convergence-2027-3/native-platform
```

Les runners vérifient les empreintes des APK réellement installés et exigent un résultat
instrumentation complet sans cas ignoré. Le probe MapLibre refuse le fallback et mesure
identité de MapView, caméra, créations/destructions sur six transitions. Il emploie le
retained host de production et le composant sortie réel dans MainActivity ; le parcours complet
du shell et les boutons voir/stop/back sont vérifiés séparément sous Robolectric. Une Activity
recréée n'est pas un process tué. Le force-stop acquis81db618 n'est pas relancé par ces smokes.
