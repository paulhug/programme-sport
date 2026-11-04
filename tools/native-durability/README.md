# Banc Android natif de durabilité

Ce banc appelle les factories et repositories de production : `LocalDatabase.open`,
`EncryptedDatabase.factory`, `DatabaseKeyStore`, `HealthDataFiles`, `Repository`,
`ActiveSessionRuntime`, `EncryptedBackup`, `HealthPortableStore`, `OfflineMapFiles`.
Les fixtures portent seulement des données synthétiques. Aucun backend de stockage factice.

## Construire et exécuter

JDK/SDK et AAR Samsung officiels selon les instructions Android du dépôt. Sur un appareil ou
émulateur **explicitement choisi** et déverrouillé, API ≥34 pour l'app, API ≥28 pour la bibliothèque :

```sh
./gradlew :data-local:assembleDebugAndroidTest :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest
python tools/native-durability/run.py --serial emulator-5554 --output /tmp/native-library --force-stop
python tools/native-durability/ui_platform.py --serial emulator-5554 --disposable-install --output /tmp/native-platform --force-stop
python -m unittest discover -s tools/native-durability -p 'test_*.py'
```

`--adb`, `--server-port`, `--timeout`, `--apk` permettent d'utiliser un SDK/serveur local.
`run.py --classes com.programmesport.NativeDatabaseDurabilityTest#simultaneousFirstOpensReuseOneKeystoreEnvelope`
cible une contre-épreuve. Les scripts refusent des résultats vides, échoués, ignorés ou uniquement
compilés. Ils enregistrent l'environnement et l'empreinte de l'APK interne réellement installé.
Chaque cas terminé est enregistré atomiquement dans un fichier de progression distinct.
Un fichier `complete=false` ou sans résultat final ne qualifie jamais une campagne verte.
Les noms de classes/méthodes terminés doivent correspondre à la sélection demandée ; des résultats
verts d'une autre campagne ou des identités dupliquées sont refusés. Après timeout, la sortie adb
partielle et `timeout.json` sont conservés, sans qualification verte. Le wrapper arrête seulement
son paquet de fixture déjà vérifié, puis vérifie connexion et absence du PID UI ; un échec d'arrêt
reste explicite et ne masque pas le timeout original.
La commande `ui_platform.py --classes ...NativePlatformDurabilityTest#nomDuCas` cible aussi un cas.
Aucun APK utilisateur, Release, changement de version ni CI complète.

La suite bibliothèque vit exclusivement dans `com.programmesport.datalocal.test`. Le wrapper
de contexte change uniquement la racine filesystem et conserve les noms, AAD et aliases réels ;
elle supprime ses fixtures et aliases entre scénarios. Ne lancer ce banc dans aucun UID utilisateur.
Les schémas Room publiés sont des assets du test via l'API de variantes Gradle, sans copie manuelle.

La suite plateforme utilise la vraie `SportApplication`, `MainActivity`, son `AppModel` et le vrai
service de séance. Elle refuse une installation debug existante sans marqueur de fixture, et
refuse toute base existante non marquée. Elle n'efface pas une installation utilisateur pour
obtenir un résultat. Utiliser une installation debug dédiée ; conserver les APK de test hors Git.
Le script accorde `POST_NOTIFICATIONS` uniquement à cette fixture avant le lancement d'une séance :
une boîte de permission interactive bloquerait `ActivityScenario`. Ce wrapper n'accorde aucune
permission Santé/GPS ; le scénario GPS injecté ci-dessous accorde ses permissions à l'émulateur
jetable uniquement.
Les scales d'animation système sont consignées. Sur un émulateur TCG très lent, la recette peut
les mettre à zéro (mouvement réduit) avant le test ; cela ne valide pas les animations/GPU normaux.

## JNI volontairement absent

```sh
python tools/native-durability/missing_jni.py --serial emulator-5554 \
  --apk data-local/build/outputs/apk/androidTest/debug/data-local-debug-androidTest.apk \
  --build-tools "$ANDROID_SDK_ROOT/build-tools/36.0.0" \
  --debug-keystore /chemin/vers/debug.keystore --output /tmp/native-no-jni
```

Uniquement le signataire Android debug par défaut (identifiants publics `android`), jamais une clé
Release. Le script prépare une base native, retire les quatre `libsqlcipher.so` d'une copie temporaire,
aligne/signe cette copie, l'installe dans le même UID et attend `UnsatisfiedLinkError` du factory réel.
Les octets de base/enveloppe doivent rester identiques. Il réinstalle l'APK normal dans `finally`.

## Extension de recette G46 — lot 4

La sélection `NativePlatformDurabilityTest#nativeCipherHealthSummaryPagesDenseYearsAndDrillsToOriginal`
exerce 20 161 observations synthétiques, deux familles et des dates en 2014 et 2026. Elle ferme
et rouvre les mêmes fichiers SQLCipher/Keystore, retrouve l'original et invalide une synthèse
pendant une correction. Le fichier privé `files/native-health-summary-metrics.json` contient
uniquement les coûts et comptes synthétiques ; PSS est un relevé final, pas un pic mémoire.

`#nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle` utilise un fournisseur
GPS **injecté** Android : permissions précise/approximative accordées à la fixture debug,
mock-location autorisé pour ce seul UID, fournisseur retiré et état global de localisation rétabli
dans `finally`. Ce scénario exige un émulateur jetable (`ranchu`/`goldfish`) choisi explicitement. Révoquer les
permissions de cette fixture après export des résultats, car cette opération peut tuer son PID.
Le wrapper ne consent ni n'importe aucune donnée Santé. L'initialisation MapLibre se fait sur main ;
attendre une première frame native avant `queryRenderedFeatures`, puis une nouvelle frame après
reprise. Un callback `getMapAsync` seul ne constitue pas cette preuve de rendu.

`#nativeRasterRequestsDoNotBlockCameraAndResumeAfterConsentCancellation` retient des réponses PNG
synthétiques à travers `GuardedTileRequest`, déplace la caméra, suspend les ressources puis reprend
les requêtes et vérifie une capture native. Aucun serveur IGN, débit réel ou taux de cache n'est testé.

`#isolatedInferenceServiceReportsMissingWeightsAndRebindsAfterRealProcessDeath` exige l'absence
de poids dans la fixture : il vérifie la raison exacte, tue le PID `:inference` distinct du PID UI,
puis ouvre une nouvelle liaison. `#embeddedLiteRtJniIsCallableWithoutAWeightOrAnInferenceClaim`
appelle le JNI LiteRT-LM embarqué ; il n'initialise pas un modèle. Ces cas ne prouvent aucune
inférence, allocation des poids ou conversation Gemma. [Résultats du lot](../../docs/GALAXY-0460-LOT4.md).

## Mort de processus et preuves

`NativeProcessDeathTest` tue réellement un service dans un second PID avec `Process.killProcess`,
attend Binder death et ouvre un nouveau lecteur : commit WAL conservé, transaction ouverte absente.
Le processus du runner reste vivant. Ce test ne prouve pas la mort de toute l'application.

`--force-stop` exécute deux instrumentations séparées. Le writer publie uniquement PID/nombre
de lignes après commit puis reste vivant, références natives ouvertes. L'hôte vérifie ce PID,
appelle `adb shell am force-stop`, vérifie sa disparition, puis lance un reader de PID différent.
L'écriture interrompue n'est pas présentée comme un test JUnit passé. Les assertions du reader
doivent passer pour produire `force-stop.json`. La version plateforme garde aussi Activity,
ViewModel et foreground service vivants au moment de l'arrêt forcé.

`ActivityScenario.recreate()` est seulement une recréation d'Activity. Le changement d'origine
monotone dans une fixture est seulement une contre-épreuve d'horloge, pas un reboot.
Le lecteur, réussi ou échoué, est conservé dans `force-stop-reader-results.json` avant classification.

## Diagnostics et confidentialité

Les listeners exportent noms de cas, statut, catégorie de classe d'erreur, durées, API/ABI,
PID et modèle du banc ; jamais message d'exception, clé, transcript, Santé ou coordonnées.
`SessionRuntimeDiagnostics` existant fournit compteurs et catégories de reprise/service/commande.
Ces fichiers sont reconstructibles et effaçables. Ne publier que les métadonnées ; les sorties
JUnit locales peuvent inclure des assertions de fixtures. Aucun log utilisateur n'est collecté.

Les timings incluent TCG/JNI/KDF/Keystore/Room et les vérifications indiquées dans le test.
Ils ne mesurent ni Galaxy, ni batterie/GPU, ni un cold boot. Un cold open signifie ici une
première création dans la fixture ; warm reopen signifie une nouvelle connexion, même boot/clé.

La recette consigne `bluetooth_setting` : le banc TCG de ce lot a désactivé Bluetooth après une
boucle de crash/ANR système. Cela ne valide pas Bluetooth ni les politiques Samsung ; le produit
ne modifie aucun réglage système.

## Reprendre des preuves existantes sans relancer Android

```sh
python tools/native-durability/summarize.py --evidence docs/evidence/native-durability-2027
```

L'index est régénéré exclusivement depuis les JSON présents, selon l'ordre explicite des campagnes.
Un cas vert n'efface pas un autre cas rouge ; un export manquant reste manquant. Le passage JNI
absent et sa préparation positive ne sont pas comptés deux fois. Les anciens APK/logs/AVD sous
`/tmp` ne sont pas une sauvegarde. Copier rapidement les seules métadonnées terminées dans le
dossier de preuves du dépôt, puis les inclure au checkpoint. Ne publier ni APK, ni log brut sensible.

## Runner Work accéléré

`accelerated.py --preflight-only --output ...` exige KVM et prouve uniquement le boot d'un AVD
API34 jetable. Le workflow Work vérifie ce boot avant le build strict pour éviter une compilation
coûteuse quand l'environnement est inutilisable. `--preflight-only` n'exécute aucun cas natif et
ne qualifie jamais ART. Mode graphique `software` officiel (les variantes indirectes sont obsolètes
à partir de 36.4.9) : https://developer.android.com/studio/run/emulator-acceleration.
Le journal de lancement est temporaire et non exporté ; seuls code retour, version numérique et
catégories whitelisted sont conservés. Sans signal connu, la cause reste inconnue. Pas de retry
TCG, pas de logs gRPC/URLs/path privés dans le rapport. Puis les suites normales et reprises après
force-stop vérifient des résultats réellement complets ; leur absence reste NOT_COMPLETED.

Après le précontrôle, le workflow revérifie `/dev/kvm` juste avant le second boot et réapplique
si nécessaire son ACL limitée à l'utilisateur runner (pas MODE=0666 global). L'accès a disparu
pendant les onze minutes de build du run E ; cause de cette révocation non déterminée.
L'entrée `ui_platform.py` remplace `platform.py`, qui masquait le module standard Python dans
le hook d'exception Ubuntu. Les commandes vivantes sont mises à jour ; reçus historiques intacts.

## Campagne P : `pending-K`

`python3 tools/native-durability/accelerated.py --campaign pending-K --output build/reports/work-native`

Six frontières K incomplètes, invocations et budgets individuels, poursuite après un échec et bilan persisté après chaque cas. Bibliothèque/data-local reader/million/Binder/offline acquis exclus. Le lecteur UI force-stop suit le cas Activity, distinct du lecteur data-local. Listener AtomicFile avant attentes ; collecteur strict de progression en finally, rapport partiel jamais qualifiant. [Plan et budgets](../../docs/evidence/resume-2027-20261011/P-NATIVE-PLAN.md). Aucun APK publié/Galaxy/poids réel.

### Réception bêta Outdoor (checkpoint 48)

`accelerated.py --campaign beta` conserve les six classes de durabilité et les neuf méthodes plateforme, puis appelle le **banc existant** `tools/grok-instrumented/run.py` dans le même AVD KVM jetable, via `outdoor_receipt.py`. Aucun appareil physique ni APK utilisateur. Le banc Outdoor réinstalle seulement les fixtures debug de cet AVD ; les preuves plateforme sont collectées avant cette réinstallation.

Le reçu supplémentaire exige les sept sélections terminales de méthodes (journal, refus, service, guidage, guidage/service, deux lecteurs après mort) et les deux événements d'arrêt du writer. Inventaire actuel : 15 exécutions / 14 méthodes distinctes ; un writer tué n'est jamais revendiqué comme test terminal réussi. Il vérifie aussi source Git, empreintes des APK fournis puis réellement installés, absence de doublon, aucun ignoré/hypothèse/échec, complétude et arrêt des processus/services attendus. Le contrôle ne remplace aucune assertion des tests. Les 49 tests Python du banc vérifient son orchestration et ses contre-exemples ; ils ne sont pas des tests Android.

### Réception native des parcours Activity (checkpoint58)

La sélection beta courante conserve les33méthodes bibliothèque, les lecteurs après force-stop, les dix méthodes plateforme (neuf initiales et contre-épreuve de quantification57), puis exécute les deux méthodes existantes de `NativeFunctionalConvergenceTest` dans une instrumentation séparée avant Outdoor. Aucun parcours réécrit. Le test ne transforme pas une recréation d’Activity en mort de processus. La présence dans la sélection n’est pas une preuve d’exécution : lire les cas terminaux du SHA concerné.

Le watcher Kotlin existant peut conserver une erreur de corps avant fermeture de l’Activity. Le lanceur retire le précédent fichier avant instrumentation, puis ne publie que les deux identités de tests autorisées, une phase de tag technique validée et une catégorie simple. Aucun message libre ou donnée d’archive. Une erreur de nettoyage ne doit pas effacer la preuve déjà disponible du corps.

### Supplément D20 : KeyInfo v2 et sélecteurs C14/C18/CW076

Après l'admission complète des artefacts/de la mise à jour, exécuter le supplément existant
`verify-d20-keystore-v2-artifact.py` sur **les vrais fichiers de la même paire admise** :

```sh
python3 tools/native-durability/verify-d20-keystore-v2-artifact.py \
  --manifest MANIFESTE_PAIRE.json --source SHA40 --repository DEPOT \
  --sdk SDK_ANDROID --java JAVA_EXECUTABLE --output DOSSIER_PREUVE_NEUF
```

Les paramètres de signature historique, package, profil privé/Samsung et source exacte sont
revérifiés sans clé ni ADB. Le supplément doit désormais être positif pour **KeyInfo v2 et les
trois nouveaux sélecteurs** avant de présenter la paire comme les embarquant :

- `NativeDigitalBodyC14DeviceTest#syntheticBodySceneLayerAndRegionMonotonicReceipt`
- `NativeChaptersPerformanceDeviceTest#collectFiveYearBookAndThreeHundredSignatureGalleryWithoutClaimingQualification`
- `NativeCw076StyleCaptureDeviceTest#collectThirtyTwoPublicSiteZoomAndThemeFramesForClaudeReview`

L'analyse exige une définition unique de chaque classe dans tous les DEX, une méthode publique
d'instance `()V` annotée JUnit Test, sa garde D20 (directe pour C14 ; dans la vraie méthode
JUnit Before pour C18/CW076), les opt-ins/run exacts et le champ de reçu du bon corps. Des
références de noms, une méthode renommée ou une annotation homonyme ne suffisent pas.
Le contrôle KeyInfo v2 existant, ses détails de sécurité et ses contre-épreuves sont conservés.
Les sept désassemblages sont conservés dans le dossier neuf, les APK relus ne sont pas modifiés.

C'est une vérification statique d'embarquement, pas une preuve de chemin de contrôle exécuté,
de test physique, d'observation KeyInfo matérielle ni de performance/visa esthétique. Les
champs `keyinfo_v2_packaged` et `native_collectors_packaged` du reçu ne deviennent vrais
qu'après les deux contrôles ; `physical_observation_acquired`, `performance_qualified` et
`claude_style_visa` restent false. Ce supplément ne remplace pas l'admission D20 complète,
l'identité installée/UID, le marqueur et les contrôles du banc. En l'absence de vrais APK,
aucun reçu positif de paire n'est revendiqué. Les tests Python du supplément sont uniquement
des formes smali/identités synthétiques et ne qualifient pas un APK.
