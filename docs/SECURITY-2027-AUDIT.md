# Audit autonome Work — sécurité, robustesse et futur gate

9 octobre 2026. Base réelle **5f28f6147c252c70b83f1590d43b7a414c443200**, branche
`chatgpt/samsung-health-android-043`. État local initial propre ; traces locales conservées et
checkout de travail isolé. Fetch natif tenté, authentification Git absente ; refs vérifiées par
la connexion GitHub. Claude initial **dfbf732f46cc0d98ab3ec1f0466a871e281a6df8**, plus récent que
`ec8e2f0`. Seule la liste des chemins modifiés est utilisée pour éviter les chevauchements.
Work a avancé à **add13efe2dbf56e85888f0a04885f4ba272ef10f** avant publication :
son checkpoint sécurité entier est préservé, puis les ajouts de ce lot sont réconciliés dessus.
Ses corrections diagnostics/manifests, transactions de purge et tests de rollback restent acquis ;
la vérification finale est rejouée sur ce Work réconcilié. [Audit acquis add13](PLATFORM-2027-SECURITY-AUDIT.md).
Claude dernier observé **214c0764a801448f0ff9f68f300e4d9b4c8f8517** : nouveaux chemins Santé
Experience uniquement, aucun chevauchement du code corrigé.
**Aucun nouveau commit Claude intégré, compilé ou modifié.** Aucun APK, Release, changement de
version/signature, gate complet ou workflow lancé. Android compilé uniquement contre Work.

## Défauts établis et corrections Work

| ID | Gravité / statut | Preuve sur Work antérieur / résultat attendu |
| --- | --- | --- |
| SEC-01 | HAUTE — CORRIGÉ PAR WORK | `Repository.restore` acceptait un snapshot ancien réintroduisant une observation supprimée ou retirant sa tombe. La transaction refuse désormais la réintroduction et exige l’événement de suppression local exact ; refus avant toute écriture, réouverture et restore identique/idempotent éprouvés. |
| SEC-02 | HAUTE — CORRIGÉ PAR WORK | Un événement importé pouvait conserver un ID local mais changer son payload. Refus atomique de la collision d’identité immuable, y compris si le JSON entrant est valide. |
| SEC-03 | HAUTE — CORRIGÉ PAR WORK | `deleteConversation` arrêtait sa boucle à 2 000 tours. Purge SQL par pages de 100 identités dans une transaction, de tous les tours, versions, heads, métadonnées et index FTS, sans lecture du transcript ni limite du total ; parcours add13 conservé. Contre-test 2 001 tours + ancienne révision + autre fil conservé + réouverture. |
| SEC-04 | HAUTE — CORRIGÉ PAR WORK | Le parser TCX utilisait des suffixes de chemin sans vérifier l’espace de noms. Des extensions pouvaient injecter des totaux ou une activité. Chemins complets TCX et namespace racine validés, extensions étrangères ignorées ; métriques originales conservées. Date de réception bornée avant l’addition de la tolérance future. |
| SEC-05 | MOYENNE — CORRIGÉ PAR WORK | GPX tronquait silencieusement les noms à 160 caractères et son tampon à 2 048. Un nom trop long provoque maintenant un refus explicite du lot ; accents/apostrophe et nom admissible conservés exactement. Géométrie et segments inchangés. |
| SEC-06 | MOYENNE — CORRIGÉ PAR WORK | `InputLimits.read` débordait à `Int.MAX_VALUE` avant même de lire un octet. Arithmétique de taille en Long, mêmes bornes et arrêt au premier octet supplémentaire. |
| SEC-07 | MOYENNE — CORRIGÉ PAR WORK | L’audit dépôt ne reconnaissait une archive que par son premier header PK ; un ZIP corrompu sans ce header pouvait passer. Types ZIP déclarés, layouts ambigus, chemins hostiles, doublons, CRC/corruption, profondeur, nombre d’entrées et expansion cumulative sont désormais contrôlés. Les règles de secrets continuent de scanner les données accessibles sous les bornes déclarées ; archive hors budget = refus, jamais succès partiel. |
| SEC-08 | FAIBLE — CORRIGÉ PAR WORK / FAUX POSITIF | Deux mots de passe synthétiques du checkpoint précédent n’avaient pas leur fixture d’audit. Ajout de deux triplets chemin/règle/hash exacts relus ; aucune exemption de fichier ou de règle et aucune valeur réelle. |
| SEC-09 | HAUTE — CORRIGÉ PAR WORK | TCX comptait les occurrences de métriques, pas les étapes renseignées : deux distances/durées dans une étape pouvaient compenser une étape manquante et faire apparaître un total partiel comme complet. Doublon par étape refusé avant publication de résultat ; une absence continue de produire une valeur inconnue. |
| SEC-10 | MOYENNE — CORRIGÉ PAR WORK | Le libellé Sport TCX était réduit silencieusement à 100 caractères dans la provenance lisible. Le parser refuse explicitement un libellé trop long et conserve exactement les autres, accents/apostrophe compris. |
| SEC-11 | MOYENNE — CORRIGÉ PAR WORK (acquis add13) | `ScreenFailures.trace` recopiait le message arbitraire de l’exception vers un diagnostic développeur. Add13 retire ce message, garde type/trames projet bornées et teste les données sensibles synthétiques absentes. Correction et contre-test conservés, aucun log natif prétendu entièrement redacté. |

SEC-01 protège les entités portant une tombe. Il **ne transforme pas** la restauration complète
du journal en merge additif : son parcours de remplacement confirmé est le contrat actuel
(`WORK-EDITORIAL-PERSISTENCE-2027.md` § backup). La restauration Santé portable est, elle,
additive : heads locaux, décisions personnelles et tombstones locaux gagnent. Aucun format,
schéma, kind, consentement, secret ou clé changés dans ce lot.

## Garanties revérifiées dans le code actuel

| Frontière | Vérification et limite pratique |
| --- | --- |
| Manifeste réellement fusionné | `processPreviewMainManifest`, variante Work **sans SDK Samsung local** : 47 permissions, dont lectures Santé, Internet, biométrie, localisation foreground, ACCESS_NETWORK_STATE/WAKE_LOCK/RECEIVE_BOOT_COMPLETED transitifs WorkManager et permission interne signature. Pas de WRITE Santé, GPS background, Wi-Fi, foreground location service ou exact alarm. Liste/hash dans `security-manifest.json`, 21 contrôles de politique manifest + ressources verts dans `security-merged-policy.json`. |
| Composants / intents | MainActivity launcher exportée ; alias Health Privacy sous START_VIEW_PERMISSION_USAGE, SystemJobService sous BIND_JOB_SERVICE, ProfileInstallReceiver sous DUMP. Provider AndroidX Startup et service inference non exportés. Pas de FileProvider, URI fichier/deep-link entrant ni PendingIntent propre au code applicatif. Les PendingIntent internes AndroidX ne sont pas prétendus audités ligne par ligne. |
| Backup système / TLS | `allowBackup=false`, `fullBackupContent=false`, règles cloud + device-transfer excluant root/database/sharedpref/file. NetworkSecurityConfig : cleartext refusé, seules racines système, pas de debug trust override, trust-all, HostnameVerifier permissif ou certificat privé embarqué trouvé. Application locale ne contient pas de WebView/JavaScript. Pas de preuve d’APK final dans ce lot. |
| Stockage / clés | Room production utilise SQLCipher 4.19.0 ; clé aléatoire 32 octets enveloppée AES-GCM par Keystore, AAD/version, AtomicFile et fsync, noBackupFilesDir. Ouverture/migration échouent sans destruction ni fallback clair. HealthDataFiles indépendant suit la même garantie ; perte d’enveloppe sur archive existante ne crée pas de nouvelle archive. Relecture des sources hashées dans `security-source-review.json`. |
| Migrations / ressources | Migrations Room déclarées jusqu’à 18 ; pas de fallback destructif. Migration chiffrement vérifie contenu/digest et nettoyage legacy par reçu exact. Cursors, streams, locks et fichiers fermés par use/finally sur les chemins revus. JNI SQLCipher/Keystore, WAL et interruption électrique restent non exécutés localement. |
| Export/import | Sauvegarde journal : PBKDF2-HMAC-SHA256 fixé à 600 000, AES-GCM, header AAD, version/taille contrôlées avant KDF, tableaux secrets nettoyés. Backup Santé streaming par blocs authentifiés, inventaire/footer entier vérifié, transaction annulée si incomplet/corrompu, staging **chiffré** app-private, noms fournisseur jamais utilisés comme chemins. Mauvaise clé/troncature/tampering ≠ succès. |
| Données Santé | Brut et provenance immuables, révisions et tombstones distincts, dates source séparées de l’import ; corrections personnelles dans leur propre historique. Les fonctions fenêtre renvoient un état limited explicite. Pas de migration vers zéro, réduction d’historique ou données de démonstration introduites. Pas de recette d’archive personnelle ni d’IPC fournisseur nouvelle. |
| Consentement | HealthAutoPreferences invalide revient désactivé ; génération/CAS et checkpoint chiffré séparés des consentements. OutdoorLocationController : opt-in + foreground + permission, invalidation de génération, callbacks retirés au stop/revocation/close. Cloud production non activé selon le check ciblé. Aucune permission ni règle élargie. |
| Capture / verrou | HealthWindowPrivacy gère les propriétaires imbriqués ; release idempotent ne retire pas un autre propriétaire. AppLock ne restaure pas un état déverrouillé et refuse les preuves obsolètes. Tests de propriétaires/recréation locale ; captures écran/récents, biométrie et transitions natives Galaxy restent ouverts. |
| Preferences / SavedState | Préférences device-lock, consentement, marqueurs/IDs de fil, viewport borné et backend modèle identifiés. Pas de transcript engagé ou de token Santé en clair dans ces stores revus. Le brouillon Assistant est un String rememberSaveable : point séparé à arbitrer avec Claude ci-dessous. Le viewport ne contient pas le texte des tours. |
| Editorial | Métadonnées personnelles dans le journal chiffré, corpus séparé. Première sélection engagée conservée. Interim migration refuse JSON invalide/conflit/changement de source, nettoie après commit ; écritures legacy après marqueur provoquent un refus explicite. Aucun writer Experience nouveau branché sur Work. |
| Outdoor / caches | Paquets offline AES-GCM/AAD, chemins hashés et noms bornés, refus de symlink, taille/page/paquet globales et manifest publié après validation. Cache HTTP et tuiles **en clair dans cacheDir privé**, délibérément éphémère et exclu du backup système ; il peut révéler une zone consultée, ce n’est pas une trace GPS chiffrée. Reset vérifie le retrait des caches. Aucun changement de cette politique ici. |
| Réseau / modèles | Cartographie HTTPS hosts data.geopf.fr/brouter.de/tile.openstreetmap.org, userinfo/ports/redirects refusés par les transports revus. Téléchargement modèle séparé, URL/destination contrôlées et checksum/confirmation d’installation. Pas de réseau arbitraire accordé au modèle ; caches natifs et logs fournisseur restent une frontière externe. |
| Logs / diagnostics / exports clairs | Pas de Log.*, println ou printStackTrace de production trouvé dans les modules revus. Objets Santé/toString redactés. Diagnostics système, logcat de l’app et tests natifs peuvent contenir des détails externes : pas de preuve qu’aucun log JNI sensible n’existe. CSV/GPX, partage de réponse et clipboard diagnostics sont des sorties explicites ; CSV neutralise les formules. |

## Historique du ZIP et gate

Chemin exact : `docs/design-v2/samsung-health-reference-originals.zip`.
Introduction distante : **b77170725bca1198281431e742ede1fe4397c86a**, 7 octobre 2026,
« docs: figer la direction V2 et ses references visuelles ». La liste distante des commits de ce
chemin sur Work contient une seule version. Blob relu à l’introduction :
**2e9bd540312c2b9fcf2af884f186275debcec298**, SHA-256
**1d7f9a940a1b1ad23cb3bad937e55d92dd88b022d33a90b515d0401df1bb87d0**, **7 506 octets**.

Deux headers locaux : dossier à offset 0, JPEG à offset 78. JPEG annoncé : 96 406 octets
compressés / 103 174 décompressés ; seulement 7 318 octets compressés disponibles, produisant
un préfixe de 7 693 octets. Aucun répertoire central ni EOCD. `ZipFile` échoue avec BadZipFile.
Cause technique : conteneur tronqué ; la cause de la troncature lors de son ajout n’est pas
établie. Aucune prétendue réparation, aucun média fabriqué.

La copie inutilisable est **retirée du HEAD de ce checkpoint**, ses octets restent dans Git
historique sans réécriture. Exception codée exclusivement pour **chemin + blob + SHA-256**,
en mode historique, lorsque ce blob n’est **ni au HEAD ni dans l’index**. Elle retire uniquement
`unreadable-archive`. Les octets bruts et le préfixe JPEG récupérable sont scannés ; les octets
manquants demeurent impossibles à auditer. Aucun secret trouvé dans ces octets accessibles ne
serait exempté. Une archive valide est ouverte, ses membres sont réellement scannés.

Contre-épreuves : exact historique accepté après retrait ; retrait seulement staged refusé ;
même chemin/hash changé refusé ; autre archive corrompue refusée ; blob exact au HEAD refusé ;
archive valide avec token interne détectée ; corrupt ZIP avec token brut détecté ; ZIP vide
inspecté ; duplication/path traversal/enveloppe ambiguë/budget imbriqué refusés.

**L’historique local restauré reste incomplet** : le parent réel `8fd0a2d…` est absent des objets
du checkout. `check_repository.py --history` renvoie désormais une preuve **incomplète et
échoue**, en continuant le scan des données présentes ; il ne cache pas le manque d’objets.
Ce lot ne proclame pas un scan intégral de tout l’historique vert. Le gate futur sur checkout
Git complet doit exécuter le scan réel. L’exception ZIP est éprouvée dans un historique Git
temporaire complet contenant ses octets exacts. Aucun clone shallow ne vaut audit complet.

## Supply chain actuelle

Google Maven/Maven Central/Gradle Plugin Portal seulement ; repositories projet interdits.
SDK Samsung propriétaire facultatif : taille 501 608 octets et SHA-256
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654` exigés par le build ;
AAR absent localement, son manifeste/binaire ne sont pas audités dans ce lot.
Gradle 9.6.0 et SHA-256 de distribution épinglés, dépendances versionnées, lockAllConfigurations,
lockfiles et metadata de vérification conservés. Compilation locale en **verification strict**,
sans régénération de locks ni de checksums. Les signatures d’artefacts Maven ne sont pas activées :
les hashes reposent sur l’intégrité de la metadata versionnée. Un bootstrap compromis avant
l’épinglage n’est pas réfuté par un checksum ultérieur. Aucune campagne de mise à jour lancée.

143 coordonnées previewRuntimeClasspath interrogées via OSV : réponse complète, aucun avis connu
au moment indiqué dans `security-osv-runtime.json`. Couverture OSV ≠ reachability, absence de
faille inconnue, scan du SDK Samsung ou des binaires natifs. Vérification indépendante des
100 AAR/JAR runtime disponibles en cache contre la metadata : zéro écart. Les coordonnées
restantes comprennent BOMs/variants multiplateformes ; la liste est explicite, aucun binaire
absent présentée comme vérifiée. L’inventaire build/Lint a d’abord échoué offline ; sa résolution en ligne, toujours stricte,
a ensuite abouti sans modification de version/locks. 134 coordonnées uniques du graphe
build/Lint réel ont été interrogées via OSV : réponse complète, aucun avis connu à la date
de `security-osv-tooling.json`. Inventaire hashé conservé dans `security-tooling-coordinates.tsv` ;
les vieux avis ne sont pas transposés aux composants actuels.

Natif : MapLibre 13.6.1 et SQLCipher 4.19.0 contiennent arm64-v8a/armeabi-v7a/x86/x86_64 ;
LiteRT-LM 0.16.0 contient arm64-v8a/x86_64. Liste/hash des AAR dans `security-native-libraries.json`.
Chargement SQLCipher explicite, GPU OpenCL fabricant facultatif. Inventaire des ABI ≠ preuve de
chargement JNI/GPU, de compatibilité appareil ou de résistance d’un parser natif hostile.

**FAIBLE — OBSERVATION supply-chain** : Actions et gradle/actions sont référencées par tags de
version mutables (`@v4`), pas SHA immutable. Permissions de workflows bornées et absence de
self-trigger revérifiées. Épinglage/actualisation à considérer dans un lot build dédié, sans
changer clé ni signature ici. Ce lot ne démontre pas deux APK bit-à-bit identiques ; BuildConfig
contient SHA/run et version exacte, checksum/locks ne suffisent pas à prouver cette propriété.

## Points laissés ouverts et relais non normatifs

| ID | Gravité / statut | Fichier / SHA / preuve / garantie attendue |
| --- | --- | --- |
| SEC-O1 | OBSERVATION — À CLAUDE | `app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt`, commit `5f28f6147c252c70b83f1590d43b7a414c443200`, blob `250e951152a4e7ab09779fb3bfccfdf0b74948ac`, lignes 106–108 : `text` et `contextJson` sont rememberSaveable ; brouillon libre sérialisable en Bundle, contexte = références/sélection, pas transcript entier. Garantie attendue : confidentialité du brouillon au travers de sauvegarde/recréation et effacement cohérent. Politique à arbitrer sans imposer de mécanisme ni d’UX. Exposition hors sandbox Android non démontrée. |
| SEC-O2 | HAUTE — propriété/arbitrage ouverts | Le restore journal reste un remplacement confirmé ; un fil **purgé sans trace**, ou un reset global, n’a plus de tombstone. Un ancien export explicitement restauré peut donc réintroduire ce contenu. Les contrats « purge sans trace », « remplacement confirmé » et « aucune résurrection après restore » nécessitent un arbitrage explicite de garantie ; aucune rétention de données/IDs supprimés inventée ici. Comportement documenté également par l’audit acquis add13. SEC-01 ne ferme pas ce cas. |
| SEC-O3 | OBSERVATION — À VALIDER GALAXY | Logs JNI, `InferenceProcessForensics.logTail`, descriptions système et caches de compilation natifs : vérifier avec entrée sensible synthétique, mort de processus, refus d’export et purge. Aucune fuite prouvée par la seule présence de ces APIs. |
| SEC-O4 | OBSERVATION — À VALIDER SQLCIPHER/KEYSTORE NATIF | Authentication/clé absente, reopen/wrong key, WAL/power-loss, migrations et suppression réelle sur fichiers SQLCipher ; tests device existants non exécutés. Framework SQLite + Java AEAD n’éprouvent pas le Keystore matériel ni l’effacement forensique flash. |
| SEC-O5 | OBSERVATION — À VALIDER GALAXY | Captures/récents et propriétaires de fenêtres, verrou/biométrie, vraie mort OS, consentement OEM révoqué, MapLibre JNI/GPU/mémoire, GPS/batterie et sauvegarde système constructeur. Aucun P46 fermé par ce lot. |

Les relais Claude sont uniquement consignés ici et dans HANDOFF ; aucun message externe envoyé.
**Toute préparation Work destinée à Claude reste candidate et non normative jusqu’à son adoption
explicite.** Claude peut l’adapter ou la rejeter sans coût engagé comme argument d’architecture.

## Rejouer les seules preuves utiles

`python -m unittest discover -s tools -p 'test_check_repository.py'` ; tests `test_security_gates`
et `test_tooling_advisories`, `test_merged_manifest`, puis checks cloud/workflow/Gradle ciblés. Gradle strict, sans APK :
`engine-core:test` (InputSecurity, GpxImport, EncryptedBackup, PortableHealthBackup),
`connectors:testDebugUnitTest` (TcxActivityImport, NetworkSecurity) si ses dépendances de test
verrouillées sont disponibles ; dans ce lot, les deux sources de tests exactes sont ajoutées
par `-I tools/platform-2027/parser_security_probe.gradle` au runtime de tests app-ui déjà résolu, sans modification des
versions, locks ou sources de production.
`app-ui:testDebugUnitTest` (RestoreSafetyAudit, PrivacyOwnerRecovery, PlatformDurableRecovery,
HealthPortableRecovery, AppLockController, ConversationManagement, OutdoorLocationController,
MapNativeLifetime). TCX/NetworkSecurity peuvent être rejoués dans app-ui avec le probe opt-in
ci-dessus ; les sources de tests sont copiées à l’identique dans build, sans writer de production.

Résultats et limites finaux : `tools/platform-2027/evidence/security-tests.json`. Les nouvelles contre-épreuves
sont aussi rejouées sur les quatre sources originales Work, puis sur les corrections. Échecs de
verrouillage de caches Gradle isolés des défauts applicatifs ; un cache de travail séparé ne
change aucune vérification de dépendances. Les rapports ne contiennent aucun secret ni donnée
personnelle réelle. Le gate historique complet demeure un prérequis d’une future candidate.

**Résultat final réconcilié : 122 exécutions Android/JVM ciblées et 34 tests Python verts.**
Douze nouvelles contre-épreuves échouent sur Work antérieur. Aucun échec de cache/configuration
Gradle n’est compté comme défaut applicatif. L’historique Git complet, le chiffrement natif et
les validations Galaxy restent distincts et ouverts.
