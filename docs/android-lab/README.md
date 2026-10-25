# Laboratoire Android partagé — Windows / Galaxy S21+

Solution **locale et manuelle**, préparée sur `codex/android-shared-lab-20261025`, base `ad66e482037a17223ef6211185eb006355047f1a`. Aucun runner, workflow, clé, secret ou permission activé. La chaîne Preview n’est pas modifiée. L’outil ne signe ni ne construit d’APK. Les tests du contrôleur et la compilation instrumentée ne constituent pas une exécution sur Galaxy.

Le téléphone visé est un Samsung **SM-G996… / Galaxy S21+, API 35 / Android 15 / One UI 7**. Windows reste à recevoir sur l’ordinateur du propriétaire : Python est portable et les appels aux `.bat` sont pris en charge, mais cette session de développement est Linux, sans téléphone connecté.

## Organisation commune

1. Chaque agent propose une demande pour un **SHA immuable**, avec son alias et des identifiants de scénarios connus. Aucun script, commande ADB, argument libre ou chemin de fichier dans la demande.
2. Le coordinateur vérifie le diff, la pertinence et les preuves déjà applicables. Un nouveau scénario se propose en PR dans le catalogue **et dans les sources instrumentées**, avec description des données, effets, permissions, critères de succès et timeout. Il n’est pas exécuté automatiquement.
3. Le propriétaire relit la demande, le code testé et les reçus de construction. Il choisit les APK locaux, vérifie leur certificat, puis approuve les empreintes exactes de la demande **et** du bundle.
4. Il lance lui-même une session USB, sur une installation debug fraîche et jetable. Le verrou local réserve le téléphone à une seule session. Aucun agent ne dispose du poste ou de l’ADB.
5. Il examine le reçu et les captures avant de partager leur copie filtrée dans le dépôt privé. Les agents peuvent exploiter la même preuve si le SHA, les binaires, la variante, le scénario et les conditions correspondent.

Un échec ne déclenche ni retry, ni campagne complète, ni nettoyage de données. Une session interrompue n’est jamais verte. Un verrou laissé après arrêt brutal est examiné et retiré **manuellement**, après vérification qu’aucun processus de test ne tourne encore.

## Ce qui existe maintenant

- `tools/shared-android-lab/lab.py` : `request`, `plan`, `seal`, `run`, `attach`.
- `tools/shared-android-lab/host.py` : plan ciblé et exécution hôte bornée, sans APK.
- `tools/shared-android-lab/host-tests.gradle` : profil opt-in, sans modification de la configuration normale/CI.
- `SharedLabDeviceTest` dans `app-ui/src/androidTest` : identité runtime ; fiche rowing ; fiche RDL. Fiche réelle, étape suivante, ouverture 3D, lecture du coude, fermeture et retour. Catalogue synthétique seulement, sans AppModel utilisateur, Santé, GPS, compte ou import.
- Captures des seuls canevas Compose appartenant au test. Aucun `screencap` de l’écran global, panneau de notifications, bugreport, logcat global, contenu de base, contact ou archive personnelle.

Le banc existant `tools/native-durability` reste disponible pour ses autres recettes, mais **n’est pas lancé par ce contrôleur** : certains de ses parcours accordent des permissions ou modifient des paramètres d’émulateur. Ils doivent être reçus séparément avant ajout au catalogue S21+. Les tests Robolectric ne sont pas des tests instrumentés : on ne transmet pas une classe `src/test` à AndroidJUnitRunner.

## Préparation Windows — actions du propriétaire

Installer Python **3.11 ou plus récent**, Git, JDK 21 (toolchain 17 disponible si requise), Android SDK 37 / Build Tools et Platform Tools officiels. Android Studio peut fournir ces outils. Installer le pilote USB Samsung officiel si Windows ne détecte pas le téléphone. Aucun accès administrateur n’est nécessaire au contrôleur ; l’installation des outils/pilotes relève du propriétaire.

Activer volontairement les options développeur et le débogage USB sur le téléphone, brancher un câble de données et accepter personnellement l’empreinte RSA du poste. La **première association ADB peut créer une clé hôte** : elle exige la décision du propriétaire et reste hors de l’outil. Le contrôleur refuse de démarrer ADB si les fichiers de clé hôte n’existent pas déjà. Ne pas publier ces fichiers.

Garder le téléphone déverrouillé, batterie ≥30 %, température <42 °C ; éviter les appels et manipulations concurrentes. Le contrôleur vérifie connexion, modèle, OS, One UI, batterie/température avant et après ; il ne déverrouille pas le téléphone et ne prouve pas son état de verrouillage. Pas d’ADB Wi-Fi, de `adb tcpip`, de port 5555 ouvert, de tunnel/VPN, de serveur ADB distant ou de montage du stockage du téléphone.

Exemples PowerShell (adapter les chemins ; tout reste dans LocalAppData, hors OneDrive/Git) :

```powershell
$Repo = (Get-Location).Path  # checkout propre de la branche technique, à un SHA relu
$Lab = Join-Path $env:LOCALAPPDATA 'ProgrammeSportLab'
New-Item -ItemType Directory -Force $Lab | Out-Null
$Sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$Adb = Join-Path $Sdk 'platform-tools\adb.exe'
$Analyzer = Join-Path $Sdk 'cmdline-tools\latest\bin\apkanalyzer.bat'
$Signer = Join-Path $Sdk 'build-tools\37.0.0\apksigner.bat' # adapter à la version installée
$Sha = (git rev-parse HEAD).Trim()
py -3 --version
& $Adb devices -l  # après association autorisée ; choisir le numéro USB explicitement
$Serial = 'NUMERO_USB_CHOISI_PAR_LE_PROPRIETAIRE'
```

Ne pas copier une sortie contenant le numéro USB dans un ticket : le reçu n’en conserve que le SHA-256. Si `usb:` n’apparaît pas dans `devices -l` sous Windows, le contrôleur vérifie `get-devpath`. Un transport non reconnu reste refusé, à diagnostiquer localement plutôt qu’à contourner.

## APK de laboratoire : provenance et installation

Les paquets acceptés sont uniquement :

- application : `com.programmesport.adaptive.debug`, debuggable ;
- tests : `com.programmesport.adaptive.debug.test`, ciblant ce paquet via `androidx.test.runner.AndroidJUnitRunner`.

Preview (`.preview`) et production ne sont jamais installées, arrêtées ou remplacées par cet outil. Les deux APK doivent porter **le même certificat debug existant**, explicitement approuvé par le propriétaire. Ce certificat est distinct de la clé Preview historique. Aucun APK n’est fourni par cette préparation.

Pour fabriquer ultérieurement des APK d’essai local, le propriétaire doit d’abord autoriser cette construction et disposer d’une clé debug **déjà existante**. AGP sait en générer une implicitement : ne pas lancer les tâches assemble si elle manque. Ne pas détourner la clé Preview. Exemple seulement après cette décision :

```powershell
if (-not (Test-Path "$env:USERPROFILE\.android\debug.keystore")) {
    throw 'Clé debug absente : arrêter, ne pas laisser AGP en créer une implicitement.'
}
# Contrôler aussi que ANDROID_USER_HOME / ANDROID_SDK_HOME ne redirigent pas le magasin.
if ($env:ANDROID_USER_HOME -or $env:ANDROID_SDK_HOME) { throw 'Résoudre le profil Android local avant construction.' }
.\gradlew.bat --dependency-verification strict :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest
if ($LASTEXITCODE -ne 0) { throw 'Construction échouée' }
$App = Join-Path $Repo 'app-ui\build\outputs\apk\debug\app-ui-debug.apk'
$Tests = Join-Path $Repo 'app-ui\build\outputs\apk\androidTest\debug\app-ui-debug-androidTest.apk'
& $Signer verify --print-certs $App
# Comparer à l’empreinte debug approuvée, pas seulement recopier une empreinte inconnue.
$DebugCert = 'EMPREINTE_SHA256_DEBUG_APPROUVEE_64_CARACTERES'
```

Un APK CI existant peut être utilisé seulement avec son reçu source/binaire vérifié et ce paquet/certificat. Ne pas télécharger un APK d’une PR non fiable. `seal` exige un checkout propre au SHA déclaré, puis mesure APK, manifeste, version, certificat et cible d’instrumentation. Cette déclaration devient un contrôle runtime via `BuildConfig.SOURCE_REVISION`, émis par chaque test. Cela ne constitue **pas** une attestation cryptographique du compilateur : la confiance dans le constructeur et le code relu reste indispensable.

```powershell
$Bundle = Join-Path $Lab 'bundle.json' # nom nouveau pour chaque construction
py -3 tools/shared-android-lab/lab.py seal --repo $Repo --source $Sha `
  --app $App --tests $Tests --certificate $DebugCert `
  --apkanalyzer $Analyzer --apksigner $Signer --out $Bundle
if ($LASTEXITCODE -ne 0) { throw 'Bundle refusé' }
```

Sans argument supplémentaire, la variante annoncée est **sans SDK Samsung** ; le flag runtime doit confirmer cela. Pour une variante Samsung, ajouter `--samsung-sdk CHEMIN_AAR_OFFICIEL` au scellement, après construction avec ce même AAR : taille 501608 octets et SHA-256 officiel vérifiés, flag runtime exigé vrai. Aucun AAR fictif, aucun téléchargement implicite. Ces tests de guides ne qualifient pas l’import Samsung, même si l’APK inclut son SDK.

## Soumission puis exécution locale

```powershell
$Request = Join-Path $Lab 'request.json' # nom nouveau ; l’outil refuse un écrasement
py -3 tools/shared-android-lab/lab.py request --source $Sha --agent Codex `
  --scenario row-guide --scenario rdl-guide --out $Request
py -3 tools/shared-android-lab/lab.py plan --request $Request # aucune commande ADB
Get-Content $Bundle
Get-Content $Request
# Après relecture effective du code, des APK et de ces fichiers par le propriétaire :
$RequestHash = (Get-FileHash $Request -Algorithm SHA256).Hash.ToLowerInvariant()
$BundleHash = (Get-FileHash $Bundle -Algorithm SHA256).Hash.ToLowerInvariant()
$Run = Join-Path $Lab ('run-' + (Get-Date -Format 'yyyyMMdd-HHmmss'))
py -3 tools/shared-android-lab/lab.py run --request $Request --approve-request $RequestHash `
  --bundle $Bundle --approve-bundle $BundleHash --certificate $DebugCert `
  --app $App --tests $Tests --serial $Serial --adb $Adb `
  --apkanalyzer $Analyzer --apksigner $Signer --state $Lab --out $Run
```

Le contrôleur refuse **toute installation debug ou test préexistante**, même signée pareil : il ne peut pas savoir si elle contient désormais des données personnelles. Il n’efface, ne réinstalle et ne rétrograde rien (`install -t`, jamais `-r`, `-d`, `-g`). Après contrôle d’absence, il installe les deux APK, exécute l’identité puis les scénarios approuvés, un par un, avec **180 s maximum par méthode**. Il s’arrête au premier échec ; pas de retry. Les opérations ADB ont également un délai maximal. Le verrou empêche deux sessions utilisant le même dossier d’état.

Après timeout ou fin normale, il arrête seulement les deux paquets du laboratoire et vérifie l’absence du PID cible. Échec d’arrêt ou appareil déconnecté = reçu non vert. Il laisse les APK et les données synthétiques en place pour inspection. Avant une autre session, le propriétaire examine puis désinstalle **manuellement** ces seuls paquets de laboratoire depuis les réglages Android, s’il confirme qu’ils sont toujours jetables. Aucun outil ne doit effacer une installation pour « faire passer » un test.

## Reçus et partage

Chaque session produit atomiquement `receipt.json` : SHA source, hash du contrôleur, demande/bundle, empreintes et certificats des deux APK, versions/packages, variante Samsung, UUID, date UTC, appareil pseudonymisé, modèle/API/One UI/correctif/batterie/température avant/après, cas sélectionnés, codes instrumentés, durées, timeout, source runtime, erreurs techniques et état d’arrêt.

Un seul `INSTRUMENTATION_CODE: -1` ne suffit pas : départ et fin exacts de chaque méthode, source et variante attendues, aucun doublon/skip/erreur, code processus et collecte finale doivent être conformes. Absence de résultats, sortie tronquée ou session encore `running` ne qualifie rien. Les événements filtrés sont également enregistrés par scénario. Les messages d’assertion et flux libres sont exclus ; catégories d’exception et positions de code conservées.

Les PNG automatiques viennent exclusivement des canevas des deux scénarios synthétiques ; leur SHA-256 est enregistré. Une image manuelle peut être attachée après relecture du propriétaire :

```powershell
py -3 tools/shared-android-lab/lab.py attach --receipt "$Run\receipt.json" `
  --png 'C:\chemin\capture-de-test-relue.png' --reviewed-synthetic
```

Cette dernière image est étiquetée **déclaration du propriétaire**, sans attestation automatique de scène/source. Vérifier aussi les métadonnées du PNG. Aucune capture ne prouve à elle seule un scénario réussi. Aucun fichier n’est téléversé automatiquement. Partager seulement les JSON filtrés et captures relues, jamais APK privés, AAR, clés, répertoires de build ou logs bruts. Conservation locale proposée : 30 jours pour reçus/captures relus, 7 jours pour sorties hôte brutes ; suppression manuelle par le propriétaire, aucune tâche planifiée créée.

## Qualification progressive et réduction des échecs tardifs

```powershell
py -3 tools/shared-android-lab/host.py plan --area graphics --shards 2
# Après accord du propriétaire pour exécuter ce code sur son poste :
py -3 tools/shared-android-lab/host.py run --area graphics --repo $Repo `
  --source $Sha --approve-source $Sha --out "$Lab\host-graphics-unique"
```

Domaines : `graphics`, `map`, `health`, `assistant`, `deletion`. Le passage réel reste **séquentiel** :

1. Réutiliser les preuves dont source, périmètre et environnement correspondent ; compiler le code touché avant ce passage (éviter de consommer le budget d’un test dans une première résolution de dépendances).
2. Trois classes Compose fragiles tôt : `SessionSwitchHostFindingsTest`, `Wave2PerformanceTest`, `WorkoutStudioJourneyTest`. Aucun allongement d’attente interne ou modification d’assertion.
3. Classes ciblées du domaine, JVM pur et/ou Robolectric, explicitement listées dans `host.py`. Une classe par invocation/JVM, un fork à la fois, `--no-daemon`, vérification stricte, pas de cache de résultat test, rapport XML neuf par invocation. **4 min par tâche Test, 5 min maximum par invocation**, puis arrêt du groupe de processus créé ; aucune destruction générale des processus Java/ADB.
4. Cas bloqué, skip, rapport absent/incomplet, erreur de build ou code non nul : arrêter, conserver classe active/événements/temps, traiter la première cause. Les données reçues sont filtrées ; XML bruts restent locaux. Aucun retry automatique masquant la première tentative.
5. Laboratoire physique court sur le même SHA/binaire, lorsque pertinent. Ensuite seulement demander une qualification complète unique du candidat stabilisé, selon les gardes historiques ; ce banc ne remplace ni lint/sécurité ni le gate de signature.

Le plan `--shards 2` est une **proposition**, pas un lancement parallèle. `--timings fichier.json` accepte une table `nom.classe: secondes` issue des reçus précédents ; à défaut, coût indicatif de 60 s, sans promesse de durée réelle. Répartition de classes entières, sans doublon ; gate Compose fragile toujours préalable et séquentiel. Sur Windows/S21+, commencer avec un seul processus test. N’autoriser deux shards hôte qu’après mesure RAM/CPU, dans des checkouts et sorties distincts, sans classes partageant fichiers/ports/statique ni deux accès au téléphone. Le verrou hôte interdit deux passages sur le même checkout. Les émulateurs, Robolectric et le téléphone ne sont pas des environnements interchangeables.

Gain attendu, **non mesuré sur le poste propriétaire** : détecter en quelques minutes un blocage de reconstruction Compose auparavant découvert tard ; borner un hang au lieu d’attendre 40 min ; conserver sa première cause ; éviter de rejouer les mêmes 97 preuves v3 pour des sources inchangées ; qualifier une interaction native courte avant une unique campagne finale. Aucune réduction chiffrée de temps n’est revendiquée avant réception locale.

[Analyse de sécurité et automatisation future](SECURITY.md) · [Réception de cette préparation](VALIDATION.md).
