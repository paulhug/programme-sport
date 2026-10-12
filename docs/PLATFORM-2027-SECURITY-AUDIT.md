# Audit Work sécurité, robustesse et futur gate — 9 octobre 2026

Base Work **5f28f6147c252c70b83f1590d43b7a414c443200**, branche
`chatgpt/samsung-health-android-043`. Workspace initial propre ; aucun travail local jeté.
`git fetch origin` tenté d'abord : authentification Git native absente. Refs et commits vérifiés
par connexion GitHub authentifiée. Claude observé au début **dfbf732f46cc0d98ab3ec1f0466a871e281a6df8**,
plus récent que `ec8e2f0`. Deltas depuis `e867ff2` lus : correctifs lacunes data-viz, merge Work,
alignement, tempo et rapport final Experience. Les différences Santé/MapLibre de ce merge sont
les correctifs Work précédents, pas un nouveau chantier concurrent. Son rapport annonce un cycle
livré sur sa branche, **sans compilation Compose de ce HEAD ni validation Galaxy**. Work ne fusionne
aucune surface Experience et ne reprend ni UX, ni rendu, ni pédagogie.

Dernière vérification distante avant checkpoint : **dfbf732f46cc0d98ab3ec1f0466a871e281a6df8**, le 2026-10-09T01:55:22.564636+00:00. Aucun delta depuis le premier alignement du lot. Work distant reste à `5f28f614` avant publication.

Ce rapport sépare constats reproduits, revue statique et limites. Les recherches couvrent les
307 sources Kotlin de production des six modules ; ce nombre n'est pas une preuve formelle de
chaque ligne. [Inventaire](evidence/platform-2027-security/audit-inventory.json),
[manifest](evidence/platform-2027-security/merged-manifest.json),
[artefacts JNI](evidence/platform-2027-security/native-artifacts.json).

## Constats Work et correctifs

| ID | Gravité / destination | Constat et preuve | Garantie après ce checkpoint |
|---|---|---|---|
| S01 | HAUTE — CORRIGÉ PAR WORK | `Repository.restore` remplaçait les événements sans comparer un ID existant à son contenu immuable. Une sauvegarde valide pouvait réinterpréter cet ID. Contre-test : payload synthétique différent avec le même ID, journal syntaxiquement valide. | Refus de tout conflit d'ID avant la première écriture ; journal identique après réouverture. |
| S02 | HAUTE — CORRIGÉ PAR WORK | Un snapshot antérieur pouvait remplacer une tête tombstone locale par l'ancien événement vivant, ou faire perdre le reçu de suppression. | Refus atomique si un tombstone local n'est pas conservé à l'identique ou si sa tête entrante redevient vivante. Export du journal = remplacement explicite ; ce contrôle n'en fait pas une fusion additive. |
| S03 | HAUTE — CORRIGÉ PAR WORK | `Repository.deleteConversation` s'arrêtait à 2 000 tours et lisait seulement les têtes vivantes. Le contre-test de 2 003 tours, dont un supprimé, laisse quatre versions avec l'ancien code compilé. | Recherche de toutes les identités via leurs métadonnées, y compris anciennes versions ; pages de 100, aucune limite silencieuse du total, une transaction pour tout le fil. Déclencheur SQLite interrompant la seconde page : rollback intégral, pas de demi-effacement. Pas de tombe contenant le texte conservée. |
| S04 | MOYENNE — CORRIGÉ PAR WORK | GPX : nom tronqué à 160 caractères, champ scalaire tronqué à 2 048 avant parsing. Un suffixe invalide d'altitude pouvait être ignoré. | Refus explicite d'un nom trop long ou d'un champ d'altitude surdimensionné ; Unicode intact lorsqu'il tient. Grandes extensions ignorées, jamais transformées en mesures. Géométrie et contenu valides inchangés. |
| S05 | MOYENNE — CORRIGÉ PAR WORK | `InputLimits.read(..., Int.MAX_VALUE)` débordait sur `maximum + 1` avant de lire un octet. | Arithmétique de borne en Long. Lecteurs stagnants, premier octet en excès et UTF-8 invalide restent refusés. Aucun appel de production à cette borne maximale identifié ; défaut de primitive, pas OOM utilisateur établi. |
| S06 | MOYENNE — CORRIGÉ PAR WORK | `ScreenFailures.trace` recopiait 200 caractères arbitraires du message d'exception dans `lastScreenFailure`. Le message peut contenir une valeur Santé, un prompt ou un chemin privé. Aucun envoi automatique de cette trace trouvé. | Type, trames du projet bornées et type de cause uniquement ; contre-test synthétique vérifie l'absence des données. Ne promet pas la redaction de tous les logs des bibliothèques natives. |
| S07 | MOYENNE — CORRIGÉ PAR WORK | Scanner : ZIP sans signature initiale ignoré ; préfixe/suffixe, noms ambigus et doublons acceptés ; budgets seulement par archive. | Extension/signature/conteneur ZIP détectés, layout standard contrôlé, noms dangereux/doublons refusés, budgets cumulatifs 100 Mo/10 000 entrées/profondeur 3. Aucun fichier extrait. ZIP64/multivolume/auto-extractible non pris en charge : refus explicite, pas inspection partielle annoncée complète. |
| S08 | FAIBLE — CORRIGÉ PAR WORK | Histoire Git locale incomplète faisait interrompre le script par une erreur Git brute. Un clone shallow pouvait aussi donner une fausse couverture historique complète. | `complete:false` et finding `history-incomplete`, exit non nul ; index présent toujours scanné. Aucun objet absent ni clone shallow transformé en succès. |
| S09 | FAIBLE — FAUX POSITIF / SUPERSEDED | Deux phrases `SYNTHETIC` de tests recovery matchaient la règle credential-literal. | Allowlist limitée au chemin + règle + SHA-256 du match exact. Aucun secret réel ni règle générique désactivée. |

S01/S02 : le reset global explicitement confirmé reste un reset, pas un registre indélébile de
suppressions. Les sauvegardes externes restent des copies indépendantes que l'app ne peut effacer.
La purge complète d'un fil retire aussi ses identifiants : un ancien export volontaire peut le
réintroduire lorsqu'aucun reçu local n'existe plus. **OBSERVATION — arbitrage confidentialité/intégrité
ouvert** : maintien de la règle « aucune trace de fil purgé » contre refus de toute réintroduction
depuis un ancien export. Aucun registre de suppression caché, nouveau schéma ou changement de
politique introduit ici. L'anti-résurrection démontrée S02 concerne les tombstones encore présents,
pas une purge/reset ayant supprimé ces reçus.

## ZIP historique et état du gate

Chemin exact : `docs/design-v2/samsung-health-reference-originals.zip`.
Introduction **b77170725bca1198281431e742ede1fe4397c86a**, parent
**cf86761dc1a95d2f1e862c2d78c2cd9d2480d968** ; GitHub liste une seule version de ce chemin
sur l'ascendance Work interrogée. Blob Git **2e9bd540312c2b9fcf2af884f186275debcec298** ;
SHA-256 **1d7f9a940a1b1ad23cb3bad937e55d92dd88b022d33a90b515d0401df1bb87d0**.
7 506 octets, deux signatures de headers locaux, zéro répertoire central et zéro EOCD ; Python
renvoie `BadZipFile`. L'origine était déjà tronquée ; il ne s'agit pas d'une corruption nouvelle.

Ce blob était également au HEAD Work. Il est retiré du **nouvel arbre courant uniquement**, sans
réécriture d'historique ni remplacement fabriqué. Les autres références restent intactes ; le
contenu original reste récupérable par `git cat-file blob 2e9bd540312c2b9fcf2af884f186275debcec298`.

L'exception ne filtre que `unreadable-archive`, pour **chemin + SHA Git + SHA-256 exacts**, en
mode histoire et lorsque cette paire est absente du HEAD **et** de l'index. Les règles de secrets
sur les octets bruts tournent toujours. L'exception apparaît dans le rapport ; elle ne prétend
pas reconstruire ni scanner exhaustivement les membres irrécupérables. Pas d'affirmation
« archive sans secret » possible pour ce contenu perdu.

Contre-tests avec le **vrai blob**, dans une histoire Git de test complète : exception exacte
historique acceptée ; même chemin/autre hash refusé ; autre chemin/archive corrompue refusé ;
blob corrompu au HEAD refusé même après suppression staged ; archive valide compressée réellement
inspectée jusqu'au membre contenant un token synthétique. Bornes, doublons, noms dangereux et
scan brut d'un faux ZIP contenant un token également éprouvés.

**Pas de gate historique global déclaré vert.** Le dépôt restauré localement manque notamment
le parent `8fd0a2d8917cb37748faee36876e7b2930fd52b4` du commit `9f168bcb…`.
[État local](evidence/platform-2027-security/local-history-status.json) : couverture incomplète,
exit 1. Le futur checkout complet doit exécuter `python3 tools/check_repository.py --history`.
L'exception ne masque pas ce manque. Aucun run CI supplémentaire lancé pour produire ce verdict.

## Garanties revérifiées sur le code actuel

| Frontière | Constat actuel | Limite de preuve |
|---|---|---|
| Manifest fusionné Preview | 21 checks partagés avec l'audit APK passent. 47 permissions exactes ; pas WRITE Santé, background GPS, Wi-Fi, foreground service, stockage externe, SMS ou accessibilité. | Manifest sans AAR Samsung privé ; le futur binaire avec SDK doit être réaudité. Pas d'APK produit. |
| Transitifs | ACCESS_NETWORK_STATE : MapLibre + WorkManager ; WAKE_LOCK/BOOT : WorkManager ; permission receiver interne : AndroidX Core, signature. | Pas de suppression aveugle de dépendances utiles. |
| Exports Android | Launcher public ; alias confidentialité protégé START_VIEW_PERMISSION_USAGE ; JobService BIND_JOB_SERVICE ; ProfileInstallReceiver DUMP. Provider startup et service inférence non exportés ; pas de deep-link/file entry, FileProvider ni PendingIntent applicatif trouvé. | Processus `:inference` = séparation de crash/mémoire, **même UID**, pas sandbox de sécurité isolée. |
| Backup système | allowBackup/fullBackupContent false ; exclusions root/database/sharedpref/file dans cloud et device-transfer. Données privées/enveloppes en noBackupFilesDir. | Comportement OEM/migration appareil à tester ; restore volontaire distinct. |
| SQLCipher / Keystore | Journal et archive Santé utilisent SQLCipher ; clés aléatoires 256 bits enveloppées AES-GCM dans AndroidKeyStore. Logger SQLCipher Noop ; enveloppe bornée ; clé absente/corrompue sur DB existante préservée/refusée. Migration legacy vérifie intégrité, schéma et digest avant promotion. Aucun fallback plaintext/destructif trouvé. | JNI, verrou interprocessus, fsync/power-loss, clé matérielle et récupération après invalidation **À VALIDER SQLCIPHER/KEYSTORE NATIF**. |
| Imports/export AEAD | PSBACKUP PBKDF2-SHA256 600 000, AES-GCM, header AAD, facteur KDF imposé, version/taille authentifiées ; portable Santé manifeste authentifie ordre/longueurs/hashes de toutes les parties. Buffers nettoyés ; spool ciphertext privé supprimé sur sortie. | Chaînes JVM impossibles à promettre effacées partout. KDF/latence et fichiers fournisseurs à tester Galaxy. |
| Santé / exactitude | Lecteur actuel, projections et restore portable relus : raw révisions/corrections séparés, source time distincte de réception, BigDecimal/unités/provenance, absence distincte de zéro. Merge portable garde heads locaux/tombstones, valide toutes les parties dans la transaction ; pas de projection partielle présentée complète. | Benchmark précédent non refait ; aucune mesure SQLCipher ou nouvelle validation d'archive réelle revendiquée. |
| Préférences / UI | Viewport : hash du fil, IDs/offsets/dates, aucune valeur Santé/message. Consentement/scheduling, verrou, ID de fil et état moteur distincts. Editorial interim : IDs/dates, migration transactionnelle, old writer détecté, source retirée après commit. Histoires/favoris journalisés, corpus séparé. | SavedState temporaire ≠ durable ; voir relais Claude ci-dessous. Vérifier type/corruption des autres prefs dans les futurs parcours. |
| FLAG_SECURE / verrou | Weak Window owners, leases idempotentes, verrou indépendant des scopes Santé ; ancienne Window ne libère pas la nouvelle. Challenge monotone/ID/expiration, proof background jamais déverrouille avant visibilité. Pas d'état déverrouillé persisté. | Bits Robolectric et contrôleur seulement ; captures/Recents/IME/OEM, écran credential et Galaxy **À VALIDER GALAXY**. |
| Outdoor / fichiers | Routes durables en SQLCipher ; paquets offline AES-GCM + AAD route/page, manifeste publié après validation de toutes les pages, pas de symlink suivi dans ce store. GPS foreground opt-in, pas de trace live persistée. GPX/CSV export explicitement clair ; CSV protège les formules. | Caches publics et JSON `map-responses` privés restent en clair selon la politique existante : cette dernière peut contenir géométrie/adresses. **OBSERVATION**, pas chiffrement au repos revendiqué. Nettoyés au reset. Aucun nouvel arbitrage silencieux. |
| Réseau | TLS certificats système seulement ; pas user CA/debug override ni cleartext ; hosts carte allowlist, pas redirects, délai/cancellation/tailles bornés ; MapLibre transport contrôlé, styles privés inline, journaux natifs désactivés. Aucun WebView/JS ou téléchargement de code applicatif trouvé. | Services externes reçoivent les requêtes choisies ; modèles publics non tous épinglés par digest, listing suit des redirects HTTPS. **OBSERVATION supply-chain** ; aucun transfert Santé automatique identifié. |
| Logs / diagnostics | Aucun appel Log/println/printStackTrace applicatif dans les Kotlin de production trouvés. Diagnostic installation ne lit pas journal/GPS/token. S06 supprime messages bruts de la trace écran. | Forensics lit les logs propres de l'app et rapports natifs : leur contenu réel ne peut être certifié sans Galaxy. Logs CI/JUnit doivent rester synthétiques ; pas de données privées dans fixtures/artefacts. |

## Supply chain et signature

Gradle 9.6.0 : distribution HTTPS et SHA-256 épinglé. Dépendances directes à versions fixes,
six lockfiles ; `lockAllConfigurations`, Maven Google/Central (Plugin Portal pour plugins),
`FAIL_ON_PROJECT_REPOS`. Pas de version dynamique/SNAPSHOT/repository HTTP trouvé dans les scripts.
Vérification stricte réellement appliquée aux commandes locales ; métadonnées et checksums
contrôlés. `verify-signatures=false` : checksums approuvés, pas preuve indépendante de signature
éditeur. Les anciennes versions retenues dans verification-metadata ne sont pas assimilées au
graphe runtime résolu.

[OSV runtime](evidence/platform-2027-security/runtime-advisories.json) : **143 coordonnées
verrouillées, réponse complète, aucun advisory retourné**, requête publique noms/versions seulement.
[OSV outillage](evidence/platform-2027-security/tooling-advisories.json) : **134 coordonnées
résolues plugins/Lint, réponse complète, aucun advisory retourné** ;
[inventaire exact](evidence/platform-2027-security/tooling-coordinates.tsv). Les deux preuves sont
revérifiées contre le lock/inventaire, les hashes de requête, le nombre de réponses et leur date.
Cela ne couvre pas tous les composants C/C++ embarqués ni les vulnérabilités inédites/reachability.
JNI AAR épinglés inspectés : MapLibre 13.6.1, SQLCipher 4.19.0, LiteRT-LM 0.16.0. ELF arm64 et
x86_64 alignés 16 KiB dans ces artefacts ; MapLibre 32 bits à 4 KiB. **OBSERVATION**, pas preuve du
layout final APK ni d'exécution JNI/GPU/Keystore. Aucun ABI ni version de dépendance changé.

Secrets actuels : aucun secret réel détecté par le scanner index et la revue des chemins;
heuristique, pas attestation d'absence universelle. `.gitignore` exclut clés/propriétés/env/DB/backup/
archives/binaries/generated. Signature Preview vient d'env CI ; keyfile runner temp umask 077,
secret non interpolé dans args apksigner, effacement `if:always`, checkout sans credentials
persistés, token contents read, caches SDK privé désactivés. Aucune clé/empreinte/version changée.
**OBSERVATION supply-chain** : Actions référencées par tags majeurs `@v4`, pas SHA immuable ; risque
à évaluer avant futur gate, aucune campagne de mises à jour déclenchée.

## Relais de sécurité à Claude — NON NORMATIFS

Snapshot **dfbf732f46cc0d98ab3ec1f0466a871e281a6df8**, fichier
`app-ui/src/main/kotlin/com/programmesport/adaptive/AssistantScreen.kt`, blob
**9c4b477a052b7ae4198cdd83d9465452e963ed80**. Aucun de ces éléments n'est corrigé dans sa surface.

| ID | Gravité / destination | Symptôme / preuve | Garantie à arbitrer, sans imposer la solution |
|---|---|---|---|
| C01 | MOYENNE — À CLAUDE | `contextJson` rememberSaveable puis decodeFromString sans frontière d'erreur. Le modèle rejette corruption/kind inconnu ; cette exception peut remonter lors d'une reprise. Code exact lu ; aucune reproduction du crash complet UI sur ce HEAD. | État temporaire corrompu/incompatible doit être abandonné explicitement sans crash ni privilège supplémentaire. Claude choisit l'emplacement et le mécanisme. |
| C02 | MOYENNE — À CLAUDE | Copier réponse/diagnostic via LocalClipboardManager, sans marqueur sensible. Constat identique au risque déjà écrit dans MODELE-DE-MENACE. | Pour contenu reconnu privé, demander au système de masquer l'aperçu clipboard ; conserver action volontaire. EXTRA_IS_SENSITIVE est un indice de rendu, **pas une protection d'accès**. Pas de preuve de fuite OEM/Galaxy apportée. |
| C03 | OBSERVATION — À CLAUDE | Texte de saisie et contexte Santé (sourceKey/période/unité/metric, pas les mesures) sérialisés en SavedState temporaire. Pas de contenu historique dans SharedPreferences. | Réduire/borner les payloads et qualifier la confidentialité de l'état temporaire. Bundle ordinaire reste sous gestion Android ; **aucune écriture plaintext durable sur disque ou fuite OS démontrée**. Ne pas confondre SavedState, DB et prefs. |
| C04 | OBSERVATION — À CLAUDE | Suppression d'un fil et forget du runtime ensuite dans le composable ; orchestration d'un streaming actif à vérifier. Le dépôt ne peut distinguer un nouveau commit volontaire d'un callback ancien après purge sans contrat d'opération. | Une réponse tardive ne doit pas recréer un fil effacé. Aucun défaut runtime reproduit ici ; Claude et Work doivent définir la frontière d'annulation/commit, pas un nouveau flow Work imposé. |

Références plateforme primaires consultées :
[clipboard sensible](https://developer.android.com/develop/ui/compose/touch-input/copy-and-paste),
[ClipDescription](https://developer.android.com/reference/android/content/ClipDescription),
[SavedState](https://developer.android.com/topic/libraries/architecture/saving-states).
Toute préparation destinée à Claude reste **PRÉPARATION PLATEFORME — NON NORMATIVE** jusqu'à
adoption explicite ; aucune finition/test/performance ne crée d'obligation d'intégration.

## Résultat local ciblé

[Preuve des tests](evidence/platform-2027-security/targeted-tests.json) : **77 exécutions Kotlin
ciblées vertes** (24 engine parsing/trace/bornes, puis 53 crypto/repository/consentement/réseau/
verrou/confidentialité), **27 contre-tests Python verts**, **21 checks merged manifest verts**.
Les suites et empreintes source sont enregistrées ; aucun test global ni binaire produit.
[Scan de l’index préparé](evidence/platform-2027-security/index-scan.json) : complet, aucun finding,
aucune exception historique ; toutes les modifications du checkpoint sont incluses dans ce scan.

Les nouveaux tests repository couvrent refus d'ID immuable modifié, schema inconnu, doublons,
timestamp invalide, ancien snapshot après suppression, reçu absent, restore idempotent, effacement
de 2 003 tours et rollback après interruption de la seconde page. Fermeture/réouverture vérifie
les résultats. Le contre-exemple d'effacement rouge est conservé séparément ; la compilation
finale a généré la nouvelle requête DAO et les huit exécutions API 34/36 passent.
Les tests crypto/réseau existants ciblés complètent les chemins négatifs : mauvais mot de passe,
corruption/troncature, version/taille hostiles, parties manquantes et révocation de consentement.

Le runtime Gradle restauré gardait un verrou de cache entre commandes. La preuve finale utilise
des copies de caches dédiées au lot et un nouveau cache projet, compilation incrémentale et build
cache désactivés ; aucun verrou actif d'un autre travail supprimé. Build strict réussi en 5 min 11 s.
Cela n'est ni une mesure de performance applicative ni une preuve native.

## Reproduire sans gate complet

```bash
python3 -m unittest discover -s tools -p test_check_repository.py
python3 -m unittest discover -s tools -p test_security_gates.py
python3 -m unittest discover -s tools -p test_merged_manifest.py
python3 tools/check_repository.py --output /tmp/repository-index.json
./gradlew --dependency-verification=strict :app-ui:processPreviewMainManifest
python3 tools/audit_merged_manifest.py \
  app-ui/build/intermediates/merged_manifest/preview/processPreviewMainManifest/AndroidManifest.xml \
  --output /tmp/merged-manifest-audit.json
./gradlew --dependency-verification=strict :app-ui:testDebugUnitTest \
  --tests '*RepositoryRestoreSafetyTest' --tests '*EditorialPersistenceTest' \
  --tests '*EncryptedBackupIntegrationTest' --tests '*PrivacyOwnerRecoveryTest' \
  --tests '*AppLockControllerTest'
./gradlew --dependency-verification=strict :engine-core:test \
  --tests '*InputSecurityTest' --tests '*GpxImportTest' --tests '*ScreenFailuresTest' \
  --tests '*EncryptedBackupTest' --tests '*PortableHealthBackupTest'
./gradlew --dependency-verification=strict :connectors:testDebugUnitTest \
  --tests '*NetworkSecurityTest' --tests '*HealthAutoReaderTest' --tests '*TcxActivityImportTest'
python3 tools/platform-2027/work_probe_plan.py security --json
```

Le contrôle merged manifest réutilise la politique APK ; aucun assouplissement de celle-ci.
Il ne valide pas la liaison des ressources XML compilées, la signature ou le binaire final.
Les tests ciblés n'attestent jamais mort OS, capture Galaxy ou SQLCipher/Keystore natif.
