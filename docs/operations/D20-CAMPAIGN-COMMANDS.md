# D20 : manifeste des commandes des nouvelles campagnes

## E07 — ordre actif après la paire source02a installée

Le départ reçu est `02a9f791cd0153d42258afa4032842a6c8d0e43a` : [reçu6640275158](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6640275158), [demande6640301166](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6640301166). La nouvelle source et son arbre attendent leur qualification puis le GO root ; aucun pin de destination n'est déduit de cette recette.

Effectuer uniquement l'admission complète de la nouvelle paire depuis cette paire installée exacte, puis [la séquence E07 de CW065](../carte/CW065-BANC-DYNAMIQUE.md#e07--prochaine-session-limitée-à-préparation-writer-puis-reader-offline) : writer de préparation indispensable → mort du seul paquet D20 → mode avion extérieur → reader hors ligne indépendant. Garder le même nouveau SHA/run, tous les terminaux et les diagnostics après fenêtre. Aucun effacement ou nouvelle clé. `--require-d50` exige toujours les quatre sélecteurs embarqués ; cette admission ne demande pas quatre rejeux.

Les scénarios froid915ms/en ligne868ms/chaud89ms source02a restent acquis. Aucun Five, Large, suivi, C18, KeyInfo ou collecte32styles supplémentaire. Les ordres historiques ci-dessous ne constituent pas la sélection E07 ; seuls leurs prérequis d'identité et d'installation restent applicables.

## Reprise ciblée après source12 — historique, ordre supplanté par E07

Le [reçu physique 6607546825](https://github.com/paulhug/programme-sport/pull/285#issuecomment-6607546825)
acquiert **AppModel 1/1 et Five 8/8** sur `7450307f2a78dc783652025de4e8be057cbc01ad`.
Ils ne sont pas rejoués pour les corrections du garde de chemin et du zoom de fixture.
Les sections Five8/Large ci-dessous restent des recettes de référence, pas la sélection de cette reprise.

1. Exécuter la mise à jour contrôlée de la paire **source12 réellement installée** vers la nouvelle paire publiée,
   en conservant données, UIDs, permissions, clés et signature. Les SHA de destination restent ceux du reçu réel,
   jamais ceux d'un commit documentaire ou déduits d'un téléchargement non vérifié.
2. Hors ligne, exécuter uniquement le couple writer/reader de
   [continuité Five](D20-FIVE-PROCESS-CONTINUITY.md), avec un **run neuf**. Le helper existant vérifie
   `READY`, authentification, UID, PID et naissance avant l'unique force-stop ; pas de reader lancé à la main.
   Le writer source12 s'est arrêté avant vault/READY : son ancien run n'est jamais repris comme reader.
3. Après son reçu terminal et sa restauration exacte, activer le seul contexte réseau OSM admis et exécuter
   le groupe §4 : ouverture/suivi/pans/dézooms, baseline en nouveau processus, puis reader après vraie mort.
   Conserver source et MapRun communs, export binaire borné et seuils stricts 1 s/300 ms.
4. Exporter les reçus et restaurer les radios/réglages temporaires du banc. **Aucun `pm clear`** dans cette reprise,
   aucune nouvelle admission AppModel, aucun Five8, Library29 ou Large2 de principe.

Les anciens témoins synthétiques d'une autre source ne justifient pas d'effacer le paquet.
Le writer continue d'exiger journal et catalogue de récupération vides, les cinq stockages Outdoor vides,
namespace Atelier absent/vide, alias et journal chiffré déjà présents. Il ne les vide pas pour être admis.
Les caches cartographiques SDK sont distincts de ces cinq stockages et sont conservés.
Si une garde refuse l'état réel, conserver l'erreur et demander à Work le traitement de **ce propriétaire précis** ;
aucune suppression de fichier inconnu, génération de clé, réparation de namespace ou réutilisation de l'ancien accord de clear.
Le correctif de garde ne transforme pas le FAILED source12 en PASS ; seule une nouvelle lecture native qualifie la continuité.

**Commandes préparées, non exécutées par Work.** Le banc Codex Test Local existant les reçoit après publication du SHA et des deux empreintes réelles. Aucun nouveau runner/service, clé, compte ou accès réseau payant. Ne pas utiliser les entrées CLI historiques `ui_platform.py` ou `run.py` pour remplacer ces cibles : elles sélectionnent d'autres packages. Seule la fonction `run.py::force_stop` déjà bornée pour la grande sauvegarde est réutilisée ci-dessous.

## 1. Fermer les artefacts et la paire installée

La [mise à jour contrôlée](D20-CONTROLLED-UPGRADE.md) reste le préalable complet, sans raccourci. Les anciens APK et leur certificat sont fixés dans `d20_upgrade.py` :

| Pin | Valeur |
|---|---|
| Ancienne source | `7450307f2a78dc783652025de4e8be057cbc01ad` |
| Ancien APK app SHA-256 | `ac475427cd39dfa1a2a63b3b1c8e6176b2731e0666747affe6f0231f6b29f0b8` |
| Ancien APK test SHA-256 | `387543ea1e3786f0b74c2fc44b42624a3cf21ed1c0474077a5506dd47bf88270` |
| Certificat unique SHA-256 des quatre APK | `dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd` |

Les trois valeurs `<...>` suivantes sont obligatoirement remplacées par le reçu publié de la **nouvelle** paire. Elles ne sont pas calculées depuis un téléchargement non vérifié pour devenir ses propres pins. Aucun SHA final ni résultat appareil n'est inventé dans ce manifeste.

```powershell
$Source = '<SHA40-revu-publie-sur-285>'
$AppHash = '<SHA256-publie-APK-app-D20>'
$TestHash = '<SHA256-publie-APK-test-D20>'
$Certificate = 'dd4472cb5af561c49d692145786e70a44af718ee8cbabae1740c7af00c7851bd'
$App = 'com.programmesport.adaptive.d20'
$Test = 'com.programmesport.adaptive.d20.test'
$Runner = "$Test/androidx.test.runner.AndroidJUnitRunner"
$Listener = 'com.programmesport.adaptive.NativePlatformEvidence'
$Adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$Serial = '<serie-S21-verifiee-par-le-banc>'
$Device = @('-P', '5037', '-s', $Serial) # reprendre le port effectif du banc existant
$Python = 'C:\Users\emman\AppData\Local\Python\bin\python.exe'
$Sdk = "$env:LOCALAPPDATA\Android\Sdk"
$Java = 'C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\bin\java.exe'
$OldAppApk = '<chemin-explicite-APK-app-source02a-pinne>'
$OldTestApk = '<chemin-explicite-APK-test-source02a-pinne>'
$NewAppApk = '<chemin-explicite-nouvel-APK-app-D20>'
$NewTestApk = '<chemin-explicite-nouvel-APK-test-D20>'
$Evidence = '<repertoire-prive-de-recus-du-banc-existant>'
if ($Source -cnotmatch '^[0-9a-f]{40}$' -or $Source -eq ('0' * 40) -or
    $Source -eq '02a9f791cd0153d42258afa4032842a6c8d0e43a' -or
    $AppHash -cnotmatch '^[0-9a-f]{64}$' -or $TestHash -cnotmatch '^[0-9a-f]{64}$') { throw 'PINS_PUBLIES_REQUIS' }
if ((Get-FileHash -LiteralPath $NewAppApk -Algorithm SHA256).Hash.ToLowerInvariant() -cne $AppHash -or
    (Get-FileHash -LiteralPath $NewTestApk -Algorithm SHA256).Hash.ToLowerInvariant() -cne $TestHash) { throw 'OCTETS_NOUVELLE_PAIRE_DIFFERENTS' }
& $Python tools/native-durability/d20_upgrade.py --old-app $OldAppApk --old-test $OldTestApk --new-app $NewAppApk --new-test $NewTestApk --source $Source --sdk $Sdk --java $Java --build-tools 37.0.0
```

Le JSON doit déclarer `OFFLINE_ARTIFACT_PREFLIGHT_ONLY`, source et empreintes nouvelles exactes, certificat fixé et implémentation Room18 identique à l'ancien APK. Il ne prouve ni l'installation ni la paire courante. Il inspecte les véritables constantes DEX et le manifeste : nouvelle app et nouveau test doivent être `d20`, isolés, recette privée, de même source, packages/runner exacts, sans partage d'UID ni extension de permissions. Le seul provider additionnel accepté est précisément :

```text
package : com.programmesport.adaptive.d20.test
classe : com.programmesport.adaptive.NativeDocumentProvider
authority : com.programmesport.adaptive.d20.test.native-test-documents
exported : true
meta-data : com.programmesport.d20.documents=isolated-documents-v1
```

Son appelant, ses sources/signatures et son URI synthétique restent contrôlés dans le provider compilé. Les trois providers app demeurent non exportés et leurs propriétaires inchangés. Les classes de tests Five/Map/Large ne nécessitent aucune nouvelle composante de manifeste ni permission.

Le banc vérifie ensuite **toute** la procédure installée de la recette : vrai `SM-G996B`, user0, inventaire utilisateurs, absence de splits, anciennes empreintes installées, signature, UIDs, marqueur ancien exact et propriétaires des authorities ; remplacement conservant les données du seul couple D20, puis nouvelles empreintes réellement installées, constantes/métadonnées concordantes, UIDs conservés et permissions accordées non augmentées. Aucun test entre les deux remplacements. Toute divergence ou mise à jour partielle bloque. Pas de suppression, `clear`, downgrade, nouvelle signature ou réparation automatique.

Après ces preuves seulement, la procédure existante remplace atomiquement le marqueur D20 par les **55 octets** UTF-8 exacts `d20-fixture-v1:<Source>`, sans BOM ni retour ligne. Ces lectures finales bornées peuvent être consignées avec le reçu installé :

```powershell
& $Adb @Device get-state
& $Adb @Device shell getprop ro.product.model
& $Adb @Device shell am get-current-user
& $Adb @Device shell pm path $App
& $Adb @Device shell pm path $Test
& $Adb @Device shell pm list instrumentation $App
& $Adb @Device shell dumpsys package $App
& $Adb @Device shell dumpsys package $Test
& $Adb @Device shell run-as $App od -An -v -tx1 no_backup/native-d20-isolated-fixture-v1
```

Les deux chemins APK uniques retournés par `pm path` sont hachés avec `sha256sum` par le transport existant et comparés aux deux pins publiés. Le marqueur est comparé en octets ; comparer seulement une chaîne PowerShell après `cat` pourrait perdre un retour ligne interdit. Les dump/identités complètent le reçu du banc, sans lecture de base, préférence ou clé. Attacher `Source`, `AppHash`, `TestHash`, certificat et preuve installée à **chaque** campagne.

Après toutes ces conditions, base commune des seules invocations ci-dessous :

```powershell
$D20 = @('-e','nativePlatformFixture','true',
         '-e','nativeD20IsolatedFixture','true',
         '-e','nativeSourceSha',$Source)
```

Le listener D20 revérifie la garde installée complète avant ses écritures de progression/résultats/échantillons. Cette branche corrige le refus historique du listener sur D20 ; elle n'admet aucun reset ni scénario de données. Chaque classe conserve sa propre admission.

## 2. Campagne hors ligne : cinq ambitions

Mode avion actif, Wi-Fi et données mobiles arrêtés, aucune connectivité Internet. Le test observe cet état sans changer les radios ; `ENGINE` est forcé et l'Assistant en ligne désactivé pour la durée du cas. Ne pas transmettre de flag OSM. Choisir un identifiant inédit de 8 à 64 caractères alphanumériques, tiret ou underscore. Les huit invocations sont explicites, jamais la classe entière :

```powershell
$FiveRun = '<identifiant-neuf-campagne-five>'
$FiveSuite = 'com.programmesport.adaptive.NativeFiveAmbitionsDeviceTest'
$FiveMethods = @(
 'canonicalFixtureHasExactMeasuredFortySecondHangAndHistoricalTenKilometres',
 'marathonFreePhraseP4UndoReadoptionAndActualCandidate',
 'splitFreePhraseKeepsBothAxesAndUnmeasuredLimitsHonestThroughP4',
 'diagonaleFreePhraseNeverInventsUltraNightOrTechnicalDescentProgram',
 'apneaFreePhraseRemainsAccompaniedAndNeverManufacturesAnAquaticSession',
 'kiteFreePhraseKeepsTechniqueAccompaniedAndSourcesExact',
 'assistantEntryAfterOneCanonicalReceiptReportsTheRealTapAndOfflineReply',
 'fiveAdoptedAmbitionsExposeCommonRevisionSafetyAndTheActualOfflineAssistantGap')
$Method = $FiveMethods[0] # puis indices 1 à 7, une invocation distincte après validation de la précédente
& $Adb @Device shell am instrument -w -r -e listener $Listener -e class "$FiveSuite#$Method" @D20 -e nativeD20FiveAmbitionsFixture true -e nativeFiveAmbitionsRun $FiveRun $Runner
& $Adb @Device shell run-as $App cat files/native-platform-results.json
& $Adb @Device shell run-as $App cat "files/native-five-ambitions-$FiveRun-$Method.json"
```

Le banc archive et vérifie les deux reçus de chaque invocation avant de passer au nom suivant ; il s'arrête au premier échec/refus/timeout et conserve ses pièces. Pour chaque méthode : résultat complet de la bonne identité, `run_count=1`, zéro échec/ignoré/skip, statut `passed`, PID et réception nouveaux ; reçu Five de la bonne source/campagne/méthode, `body_passed=true`, `original_journal_restored=true`. L'ancien reçu d'une autre source/campagne ne compte pas. Voir [le contrat natif Five](../le-chemin/D42-CW066-BANC-NATIF.md) pour les phrases, P4/undo, cadres Assistant et limites encore à démontrer.

### Continuité des ambitions après vraie mort du processus

La [recette Five en deux phases](D20-FIVE-PROCESS-CONTINUITY.md) réutilise le
helper existant `force_stop`, avec writer et reader distincts, run neuf et
opt-in dédié. Elle vérifie le journal avant Main puis la réouverture explicite
de chaque ambition/chemin tenu et restaure la fixture initiale. Elle ne démarre
aucune séance sportive et ne qualifie pas la reprise d'une séance active ni
les sceaux D42. Ne pas ajouter ces deux méthodes à la sélection historique des
huit tests Five : leur admission et leur reçu sont indépendants.

## 3. Campagne hors ligne : archive native supérieure à 50 MiB

Conserver le contexte réseau hors ligne ; aucune permission ajoutée. Deux identifiants **distincts et inédits**, avec la même expression de 8 à 64 caractères. Ne pas ajouter `nativeD20DataFixture` ou un flag Five : la politique Large exige sa propre méthode et son opt-in.

```powershell
$LargeRoundTripRun = '<identifiant-neuf-large-roundtrip>'
$LargeProcessRun = '<autre-identifiant-neuf-large-process>'
$LargeSuite = 'com.programmesport.adaptive.NativeLargeSportBackupTest'
& $Adb @Device shell am instrument -w -r -e listener $Listener -e class "$LargeSuite#authenticated416EventsOver50MiBRestoreThroughNativeCipher" @D20 -e nativeD20LargeBackupFixture true -e nativeLargeBackupRun $LargeRoundTripRun $Runner
& $Adb @Device shell run-as $App cat files/native-platform-results.json
& $Adb @Device shell run-as $App cat "files/native-large-backup-$LargeRoundTripRun-receipt.json"
```

Pour la vraie mort du processus, le banc utilise **sa liaison `adb`/`call` existante**, déjà qualifiée au paragraphe 1, et l'appel exact suivant à la fonction existante. Ce fragment ne crée ni fichier exécutable, ni transport, ni runner :

```python
selection = "com.programmesport.adaptive.NativeLargeSportBackupTest#authenticated416EventsSurviveActualHostProcessDeath"
extra = ("-e", "nativePlatformFixture", "true",
         "-e", "nativeD20IsolatedFixture", "true",
         "-e", "nativeSourceSha", verified_source,
         "-e", "nativeD20LargeBackupFixture", "true",
         "-e", "nativeLargeBackupRun", fresh_process_run)
native_run.force_stop(
    adb, call, output, timeout,
    package="com.programmesport.adaptive.d20",
    runner="com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner",
    checkpoint_class=selection,
    ready=f"no_backup/SYNTHETIC-large-backup-{fresh_process_run}/ready.json",
    result_file="files/native-platform-results.json",
    extra=extra,
    process_receipt=f"files/native-large-backup-{fresh_process_run}-receipt.json",
)
```

`verified_source` est exactement `$Source` et `fresh_process_run` exactement `$LargeProcessRun`. Les **cinq** flags (15 éléments) restent exacts, sans doublon ni flag réseau. Le helper refuse un dossier préexistant, vérifie le writer vivant au checkpoint, tue le seul package D20, prouve son PID absent et lance la lecture. Il exige le résultat du bon reader et sa preuve native avec PID **et naissance du processus** postérieurs au checkpoint. Le writer interrompu ne compte pas comme PASS. Le reçu doit confirmer 416 révisions, quatre heads, archive réellement supérieure à 50 MiB, authentification/staging/retry, connexions SQLCipher réelles et nettoyage synthétique du seul run. Voir [la recette Large](D20-LARGE-BACKUP-PROCESS.md).

## 4. Campagne en ligne : CW065 MapDynamic

Ordre après source12 : continuité Five ciblée hors ligne, puis ce groupe carte (ouverture, baseline et reader après mort réelle). AppModel1/Five8 source12 et Library29+reader/Large2 source11 restent acquis sur leurs sources ; aucune nouvelle admission ni clear ne suit cette carte. Le banc établit explicitement le réseau OSM de production pour cette seule campagne ; les préférences IA restent désactivées, aucune clé ou permission GPS/Santé n'est ajoutée. Identifiant inédit : `[a-z0-9][a-z0-9-]{7,39}`.

```powershell
$MapRun = '<identifiant-neuf-cw065>'
$MapSuite = 'com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest'
$Map = @('-e','nativeMapRealOsmNetwork','true',
         '-e','nativeMapDynamicScenario','cw065-v1',
         '-e','nativeMapPixelCapture','true',
         '-e','nativeMapDynamicRun',$MapRun)
& $Adb @Device shell am instrument -w -r -e listener $Listener -e class "$MapSuite#sixtySecondFollowingThenFiveScreensAndThreeZoomLevelsWithPixels" @D20 @Map $Runner
& $Adb @Device shell run-as $App cat files/native-platform-results.json
```

Après résultat terminal archivé, débuter la comparaison dans un nouveau processus, en conservant les caches :

```powershell
& $Adb @Device shell am force-stop $App
& $Adb @Device shell getprop sys.boot_completed
& $Adb @Device shell pidof $App # attendre/vérifier absence réelle, appareil toujours disponible
& $Adb @Device shell am instrument -w -r -e listener $Listener -e class "$MapSuite#coldProcessReopenBaselineWithPixels" @D20 @Map $Runner
& $Adb @Device shell run-as $App cat files/native-platform-results.json
# Après terminal et archivage du baseline :
& $Adb @Device shell am force-stop $App
& $Adb @Device shell getprop sys.boot_completed
& $Adb @Device shell pidof $App # absence réelle avant la réouverture
& $Adb @Device shell am instrument -w -r -e listener $Listener -e class "$MapSuite#reopenAfterActualProcessDeathWithPixels" @D20 @Map $Runner
& $Adb @Device shell run-as $App cat files/native-platform-results.json
```

Le même SHA et le même identifiant relient baseline et reader. Le contrôle natif exige PID distinct et nouvelle naissance après la fin de baseline ; une recréation d'Activity ne suffit pas. « Cold process » signifie ici mémoire de processus neuve, sans suppression du cache disque.

Le critère CW069 exige ≥60% de pixels non neutres dans chacun des quatre quarts et une variance RGB calibrée, avec caméra/couche effectivement conformes à l'ouverture publique au zoom15 produit par le cadrage d'une origine seule. Les seuils restent strictement <1000ms pour l'ouverture et <300ms pour le reader ; dix secondes entières sont recueillies avant verdict. Exporter les preuves carte. Aucun clear, marqueur ou cache recréé pour faire admettre une réouverture ; l'unique effacement autorisé source12 est déjà effectué et n'est pas réutilisable.

Seulement si le banc possède **réellement** une connexion cellulaire validée, sans Wi-Fi/VPN, et un profil externe borné vérifié, ajouter cette quatrième invocation :

```powershell
$ExternalLimitKbps = '<limite-externe-reelle-entiere-entre-64-et-100000>'
& $Adb @Device shell am instrument -w -r -e listener $Listener -e class "$MapSuite#externallyLimitedCellularFollowingWithPixels" @D20 @Map -e nativeMapLimitedNetwork true -e nativeMapDeclaredLimitKbps $ExternalLimitKbps $Runner
& $Adb @Device shell run-as $App cat files/native-platform-results.json
```

Le test ne façonne aucun réseau. La valeur est déclarée, non mesurée par le test ; joindre le contexte et la preuve du profil externe ou rapporter ce cas non exécuté. Exporter seulement le répertoire synthétique `no_backup/cw065-v1/<Source>/<MapRun>/` par le transport binaire existant du banc. Ne pas rediriger des PNG/tar binaires par une redirection texte PowerShell historique.

Chaque invocation Map exige un résultat terminal neuf du bon cas et la collecte bornée ; un PASS structurel ne valide pas les seuils visuels. Les PNG horodatés, premiers pixels, trous de carte et limites de précision restent à examiner selon [CW065](../carte/CW065-BANC-DYNAMIQUE.md). Les deux anciens C10 statiques ne sont pas réexécutés.

## Relais bref à publier avec les pins réels

> Nouvelle paire D20 #285 à qualifier depuis source12 par mise à jour contrôlée préservant les données. SHA app/test/marqueur et empreintes réellement installées concordants, certificat `dd4472…c7851bd`, provider Documents au seul runner D20.test. Continuité Five writer/reader hors ligne, run neuf et checkpoint authentifié avant force-stop ; puis MapDynamic avec opt-in OSM distinct, ouverture et réouverture après mort réelle, export des preuves. Aucun clear ni rejeu AppModel1/Five8 source12, Library29+reader/Large2 source11 ou C10 statique pour cette correction. Cas cellulaire uniquement si le profil externe existe réellement. Aucun paquet personnel, permission ou clé ajoutée. Joindre terminaux/reçus avec source et deux hashes ; zéro test, ancien reçu, skip, timeout ou échec ne vaut pas PASS. Le banc transmet les refus d'état à Work sans réparer les données.
