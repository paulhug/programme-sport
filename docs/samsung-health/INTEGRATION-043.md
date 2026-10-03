> **État courant :** le méga-cycle multi-sources est autorisé par la directive utilisateur du
> 3 octobre. Le gel antérieur est historique, pas une interdiction actuelle. Voir
> [architecture, limites et validation](MEGA-CYCLE-MULTI-SOURCES.md) et
> [recette du nouveau lot](RECETTE-MULTI-SOURCES-GALAXY.md). Run 44 reste la référence
> physique des 17 éléments ; aucune validation générale nouvelle n’est revendiquée.
> Le run 45 présente une régression physique ; son correctif run 47 a été livré.
> [REGRESSION-RUN45.md](REGRESSION-RUN45.md) reste une contrainte de non-régression.
> Les anciennes consignes de gel, de livraison et d’authentification ci-dessous sont historiques.
> L’analyse locale fait partie du cycle autorisé ; aucun raccordement Assistant.

# Intégration Samsung Android après la bêta 0.43

Historique des premières livraisons, conservé pour traçabilité. L’état actif est dans HANDOFF.
Les reports Android du WIP initial sont caducs.
La lecture Samsung et l’archive de 17 éléments sont confirmées par l’utilisateur sur Galaxy
avec le run 43 ; cela ne valide pas toutes les familles ni tous les scénarios Keystore.

**Nouvel APK de présentation signé**, [run 44 / 37099507715](https://github.com/paulhug/programme-sport/actions/runs/37099507715),
source `79d3443d0c47487a424490664c143535f7f0ab5c`, artefact privé `11265409367`.
SHA-256 APK : `e174b6ddf05fb71d85bfa028993f8c4e659b5c619ba3fa9cfb555975d79a5c38`.
73 tests locaux réussis ; formats téléphone inspectés. Clé Preview historique et version
0.43.0 / 53 conservées, identité/source/DEX et audit 22/22 vérifiés après téléchargement.
Consulter les archives existantes sans réimportation : [recette Galaxy détaillée](RECETTE-SIGNEE-GALAXY.md).
La nouvelle présentation attend la comparaison physique. Le nettoyage runner a réussi,
mais la neutralisation du pointeur SDK est **non confirmée** : vérification d’identité
GitHub exigée, session expirée. Aucun secret de signature changé.
Le [correctif Samsung/TCX du run 43](UI-RECETTE-GALAXY.md) reste en place.

## Origine et conservation du travail de Claude

| Référence vérifiée sur GitHub | SHA |
| --- | --- |
| HEAD final `claude/youthful-faraday-jfif52` | `26a8d167c2d416a89e544161857ec3213e5279d4` |
| Source de l’APK publié `v0.43.0-beta` | `3a3b7384c037ac2ccb8e20d8afe34d92e327bedb` |
| HEAD `chatgpt/samsung-health-direct` repris | `e486b50976b70a54e5cbdc3b847139ba93a69a3b` |
| Base historique du WIP Samsung | `a96e800df55c3ae28f437be2c013b7134ced2408` |
| Merge sur la nouvelle branche | `240ecdbf297687c6853b606c543477dee8287012` |
| Archive confirmée et reprise, 7 nouveaux tests | `c6cbbb841e826fdcce7f7c8dc870f796ef4dca2d` |
| Raccordement Android, source de l’APK de recette | `1c5bfe1985955cdf9f06e90f684ad1dd99d319da` |

Branche active : **`chatgpt/samsung-health-android-043`**. Le merge a pour premier parent
le HEAD final de Claude, pour second parent le HEAD Samsung. Ses 34 ajouts ne modifient aucun
fichier de Claude. Les changements Android suivants sont des commits distincts et ciblés.
La branche déjà présente `chatgpt/samsung-health-integration-043` à `95f46eedd0b77e8ac21fa9a69456e6236a2b0a10`
appartient à un autre chantier observé ; elle n’a été ni écrasée ni utilisée comme base.

Version **0.43.0 / code 53** conservée. Aucun Assistant, prompt, loi, manifeste source,
migration Room ou branche historique modifié. Aucun tag ni release créé. Runs de recette autorisés : 41 arrêté avant build
(transport SDK), 42 réussi puis invalidé en UI sur Galaxy, 43 réussi avec le correctif UI,
44 réussi avec la présentation fiable. Aucun run déclenché par les commits documentaires.
Le seul workflow modifié ensuite est `build-preview.yml`, sur la branche Samsung uniquement.
La prérelease 0.43 est bien publiée ; `releases/latest` seul ne la trouve pas car c’est une prérelease.

## Chemin Android livré

`Plus → Synchronisation → Samsung Health direct` ouvre le lecteur réellement compilé avec l’AAR
officiel fourni. Le SDK n’est ni téléchargé implicitement, ni ajouté à un arbre source versionné,
ni remplacé par des stubs. Le transit privé CI non référencé est décrit dans la recette signée.

1. Choix d’une famille, de dates locales `[début, fin exclue)` sur 1 à 28 jours, ou du profil.
2. Demande Samsung `Permission.of(DataTypes.…, AccessType.READ)` pour cette famille seulement.
3. `HealthDataService.getStore(context.applicationContext, scope)` puis appels suspend réels
   `getGrantedPermissions`, `readData`, `aggregateData`, `readChanges` via `SdkSamsungReadTransport`.
4. Aperçu d’une page en mémoire. Permission vérifiée avant/après lecture et avant confirmation.
5. Confirmation explicite : page complète, provenance, séries et curseur chiffrés ensemble.
6. Réouverture : requête exacte, fuseau et curseur déchiffrés ; bouton « Relire / reprendre ».
7. Effacement d’une archive après confirmation, puis contrôle de son absence.

L’écran donne accès aux **15 familles de records**, à leurs changements, aux **20 opérations
agrégées** et au profil. Les relations sommeil→SpO₂/température sont compilées mais n’ont pas encore
de parcours Android dédié. Le choix GPS est désactivé initialement, limité à l’exercice et demande
`EXERCISE_LOCATION` séparément. Aucune permission WRITE, aucun service Samsung en arrière-plan ajouté.
L’absence de permission, une erreur du service et une réponse vide ne sont pas présentées comme
le même succès. Le SDK absent donne un écran explicite ; les diagnostics distinguent présence
du binaire et lecture sur appareil, sans supposer les autorisations accordées.

Le passage en arrière-plan annule la lecture et efface l’aperçu non confirmé. Une permission
révoquée interdit lecture et confirmation ; les archives déjà confirmées restent disponibles
jusqu’au choix d’effacement. Une annulation pendant une écriture peut suivre son commit atomique :
rouvrir les archives avant de réessayer. Aucun message d’exception source n’est affiché ou loggé.

## Stockage et limites de cette recette

`SamsungArchiveFiles` injecte une clé AES-256/GCM AndroidKeyStore, alias distinct
`programme-sport-samsung-confirmed-v1`, dans `ReviewedHealthPages` / `EncryptedArchiveJournal`.
Répertoire privé : `noBackupFilesDir/samsung-confirmed-v1/<identifiant aléatoire>/`.
Les valeurs, dates de requête, provenance et tokens sont dans les pages chiffrées ; les noms de
fichiers ne contiennent pas d’ID Samsung. Une clé manquante sur des pages existantes bloque la
lecture ; aucune régénération destructrice, aucun repli clair. La présence du SDK ne crée pas la clé.

Limites volontaires et visibles : **16 requêtes**, **20 pages par requête**, **128 MiB cumulés**,
**8 MiB par page**, **250 records par page** au maximum ; les changements sont lus un par un afin
de préserver leur ordre. Une limite produit une erreur, jamais une troncature déclarée complète.
Un aperçu affiche au plus 30 lignes et un détail abrégé à 16 000 caractères ; l’archive conserve
le contenu complet admis par les limites. Une fenêtre de 28 jours calendaires peut dépasser
28×24 heures à l’heure d’hiver : la borne Instant autorise jusqu’à 29 jours, sans tronquer la fin.

Cette archive est destinée à la **validation du chemin réel**. Le journal relit sa chaîne à chaque
append : il ne constitue pas encore l’archive indexée de plusieurs années. Une troncature de queue
cohérente reste indétectable sans ancre fiable. Aucun chiffre de qualité absent du SDK n’est inventé.
Les unités encore non vérifiées restent signalées et ne sont pas normalisées par hypothèse.

Les fichiers sont exclus des backups Android **et des sauvegardes générales Programme Sport**.
L’interface l’indique. Une restauration du journal principal conserve cette archive séparée ;
une réinitialisation locale complète confirmée appelle sa purge. La purge supprime les fichiers
et constate l’absence, conserve l’alias Keystore et ne prétend pas effacer physiquement les cellules
flash. Il n’existe pas d’import/export public de ces pages ni de collecte continue silencieuse.

Samsung et HC ne créent pas deux séances via ce chemin : les pages Samsung ne créent encore
**aucune séance canonique**. Les identités source et suppressions restent dans l’audit chiffré.
La déduplication et l’analyse du socle WIP restent séparées du journal principal et de l’Assistant.

## Menaces réévaluées

| Frontière | Contrôle effectivement raccordé | Limite à vérifier |
| --- | --- | --- |
| Consentement | demande par famille, GPS distinct, confirmation par page | dialogue Samsung réel et révocation sur Galaxy |
| Au repos | AES-GCM, Keystore système, noBackup, clé non régénérée sur données existantes | sécurité matérielle dépend du Galaxy ; processus compromis peut déchiffrer |
| Reprise/intégrité | même page pour données et curseur, AAD/chaîne, CAS, fichiers bornés et symlinks refusés | fsync/rename/panne réelle Android ; rollback cohérent non détecté |
| Affichage | FLAG_SECURE pendant le lecteur, aucun dump dans les diagnostics | protection physique et durée des Strings en mémoire non absolues |
| Suppression | archive individuelle et reset global confirmés, absence vérifiée | pas d’effacement flash garanti ; pas de backup récupérable pour cette archive |
| Réseau | aucun appel HTTP/upload/LLM ajouté par ce chemin | SDK propriétaire embarqué ; trafic effectif non mesuré |
| Supply chain | AAR épinglé taille/SHA, dépendances verrouillées et vérification Gradle stricte | empreinte des octets fournis, pas signature indépendante Samsung |

Le manifeste fusionné et l’audit APK doivent rester joints au constat d’assemblage.
L’AAR demande INTERNET, déjà déclaré par l’application, et des queries Samsung ; sa présence
n’autorise pas une promesse « aucun trafic ». La phrase absolue du centre de synchronisation
a donc été retirée. Aucun consentement juridique, partenaire ou Developer Mode accepté par l’agent.

## Reproduire sans Actions

Java **21** pour Gradle et Robolectric SDK 36, toolchain Java **17** disponible, Gradle **9.6.0**,
Android SDK platform **37**, build-tools **36.0.0**. Les téléchargements officiels sont possibles
dans cet environnement ; l’ancienne hypothèse « compilation Android seulement en CI » est caduque.
`tools/restore_android_toolchain.py` restaure les versions épinglées du dépôt.

Extraire l’AAR privé `1.1.0/libs/samsung-health-data-api-1.1.0.aar` du ZIP fourni hors dépôt.
Définir `SAMSUNG_SDK_AAR` vers ce fichier (ou `-PsamsungSdkAar=…`). Son SHA-256 attendu est
`f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654` ; taille 501 608 octets.
La configuration échoue si les octets ne correspondent pas. Sans paramètre, seul l’écran
« SDK absent » compile. Les source sets Kotlin AGP 9 utilisent `.kotlin.directories`, pas `.java.srcDir`.

```sh
gradle :app-ui:testDebugUnitTest \
  --tests '*SamsungReadSessionTest' --tests '*SamsungHealthScreenTest' \
  --tests '*SamsungSdkMappingTest' --tests '*SamsungSdkReaderTest' \
  --tests '*DiagnosticsSurfaceTest' --tests '*NavigationRoutesTest.the sync hub*' \
  --dependency-verification=strict --no-daemon
gradle :engine-core:test --tests '*ConnectorRegistryTest' --dependency-verification=strict
gradle -I tools/health-archive-harness/unsigned-preview.init.gradle \
  :app-ui:assemblePreview :app-ui:lintPreview --dependency-verification=strict --no-daemon
python3 tools/health-archive-harness/check_scope.py --integration
```

L’init script retire la configuration de signature **seulement pour cet appel explicite**.
Il ne crée aucune clé et ne change ni package, ni version, ni configuration normale de signature.
Le résultat non signé ne s’installe pas ; ce n’est pas une bêta publiée. Ne pas lancer l’ancien workflow
de build existant tel quel pour Samsung : il ne reçoit pas cet AAR privé et compilerait l’écran absent.
Le SDK reste hors arbre source versionné ; le transfert CI privé autorisé et effectivement
utilisé est documenté dans RECETTE-SIGNEE-GALAXY.md.

## Historique : ancien APK local non signé

**La signature a depuis été réalisée et vérifiée en CI.** Utiliser l’APK signé du run 42,
pas le fichier ci-dessous. Cette section conserve la preuve locale initiale et l’ancienne
procédure de signature ; aucune action de signature n’est encore demandée au propriétaire.

Paquet non signé réellement assemblé : **92 557 858 octets**, SHA-256
`2ab21329f512174157b80b444905d87f954e0a1dc52bdf21d2796aa5c075f335`.
Son `META-INF/version-control-info.textproto` porte le commit Android ci-dessus.
Les classes `HealthDataStore`, `SdkSamsungReadTransport` et `SamsungReadSession` sont présentes
dans les DEX. Manifeste final : Preview, `0.43.0` / `53`, minSdk 34 / targetSdk 37,
non débogable, sauvegarde Android et trafic clair désactivés. **Non signé, donc non installable.**

La clé Preview n’a pas été fournie à ce checkout. Les secrets GitHub Actions ne sont pas
extractibles par les outils disponibles. `PROJECT-LAWS.md`, « Secrets et signature », interdit
de remplacer cette clé ; créer un autre certificat pour le même package empêcherait une mise à
jour sûre de l’application installée. Aucun keystore de remplacement n’est généré.

L’action minimale identifiée avant le run 42 était de **signer l’APK non signé avec la clé Preview historique dans son
environnement sécurisé**, ou d’en rendre l’usage possible par un mécanisme privé déjà approuvé.
Il n’est pas nécessaire d’envoyer les mots de passe dans une conversation ou dans Git.
Les variables existantes sont `SPORT_PREVIEW_KEYSTORE`, `SPORT_PREVIEW_KEY_ALIAS`,
`SPORT_PREVIEW_STORE_PASSWORD`, `SPORT_PREVIEW_KEY_PASSWORD`.

```sh
"$ANDROID_HOME/build-tools/36.0.0/apksigner" sign \
  --ks "$SPORT_PREVIEW_KEYSTORE" --ks-key-alias "$SPORT_PREVIEW_KEY_ALIAS" \
  --ks-pass env:SPORT_PREVIEW_STORE_PASSWORD --key-pass env:SPORT_PREVIEW_KEY_PASSWORD \
  --out Programme-Sport-Samsung-signe.apk Programme-Sport-Samsung-non-signe.apk
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose --print-certs Programme-Sport-Samsung-signe.apk
```

Avant installation, vérifier le certificat SHA-256 exact :
`df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f`, et le package
`com.programmesport.adaptive.preview`, version `0.43.0`, code `53`. Si un de ces contrôles échoue,
**ne pas installer, ne pas désinstaller l’application existante**. La signature change le SHA de
l’APK : relever son empreinte finale séparément de celle du paquet non signé.

Sur le Galaxy de développement, Samsung Health ≥6.30.2 : menu ⋮ → Paramètres → À propos,
toucher rapidement la ligne de version au moins dix fois, ouvrir « Developer mode (Samsung
Health Data SDK) », lire/accepter soi-même la notice puis activer **Developer Mode for Data Read**.
Il s’agit d’un test propriétaire, pas d’une procédure de distribution publique. Aucun accès WRITE
ni code d’écriture demandé. Installer en mise à jour avec la signature historique ; conserver
une sauvegarde chiffrée du journal principal avant la recette.

| Recette personnelle, non exécutée ici | Résultat à relever sans valeurs de santé dans Git |
| --- | --- |
| Refus initial | code/message de refus ; zéro page confirmée |
| Autoriser une famille puis lire 1–7 jours | compte, première/dernière date, présence de séries et provenance ; comparer dans Samsung |
| Écarter la page puis rouvrir | aucune nouvelle archive |
| Confirmer puis quitter/relancer | archive déchiffrée identique, curseur repris ; pas de séance canonique ajoutée |
| Révoquer puis relire/confirmer | arrêt de lecture, aperçu effacé ; archives confirmées conservées jusqu’à décision |
| Exercice sans puis avec GPS explicitement choisi | aucune route sans opt-in ; autorisation distincte ; résultat réel à constater |
| Sommeil, Energy Score, composition, historique ancien | absent/refus/erreur distingués ; unités et dates comparées ; disponibilité non présumée |
| Changement/suppression source | événements d’audit conservés, aucun effacement silencieux du journal |
| Effacer une archive puis rouvrir | absence vérifiée ; données Samsung inchangées |

Ne pas envoyer captures, valeurs, UID, coordonnées ou logcat complet dans Git. Pour les résultats,
consigner versions, commit, SHA APK signé, famille, compte et verdict anonymisés. Les erreurs du
SDK peuvent être décrites par leur code. La mesure du trafic SDK, le stockage multi-annuel indexé,
le chunking des séries trop grandes, les sauvegardes portables et la connexion analytique au LLM
restent des travaux distincts ; aucun n’est présenté comme déjà validé par cette première lecture.

Sources officielles relues pour le raccordement :
[HealthDataStore](https://developer.samsung.com/health/data/guide/hello-sdk/health-data-store.html),
[permissions](https://developer.samsung.com/health/data/guide/hello-sdk/permission-request.html),
[Developer Mode](https://developer.samsung.com/health/data/guide/developer-mode.html),
[Kotlin intégré AGP](https://developer.android.com/build/migrate-to-built-in-kotlin).

## Vérifications exécutées et reprise

| Gate local, 2 octobre 2026 | Résultat |
| --- | --- |
| `run-samsung.sh`, AAR fourni, réponses synthétiques | 61 tests du socle + 34 Samsung OK ; aucune lecture réelle |
| Compilation Android avec SDK réel | Debug et Preview OK |
| Compilation Debug sans AAR | OK ; source set d’indisponibilité, pas de faux SDK |
| Tests Gradle Android ciblés, Java 21 | 59 OK : session 9, UI 2, mapping 17, lecteurs 17, diagnostics 10, navigation du centre 4 |
| `ConnectorRegistryTest` | 7 OK |
| `lintPreview` | zéro erreur, 27 avertissements ; aucun dans le nouveau lecteur Samsung / SamsungArchiveFiles |
| `assemblePreview` non signé, vérification stricte | OK ; repackaging sur le commit Android sauvegardé OK |
| Audit du paquet Preview | 22 contrôles OK, manifeste/permissions/composants/ZIP/absence de fichiers de clés ; pas un audit de trafic ni pentest |
| 12 contrôles statiques existants | imports Compose, sealed when, workflow refs/self-trigger, destinations, modales, Gradle, visibilité interne, types dupliqués, journal, cloud, claviers : OK |
| Périmètre Samsung `--integration` | base Claude finale, 79 lignes de matrice, aucune revendication appareil |
| Audit de l’index Git | 1 290 fichiers, aucun motif sensible détecté ; contrôle heuristique, aucun binaire/SDK/keystore ajouté |

Les erreurs intermédiaires ont été corrigées avant ce constat : mauvais source set Kotlin AGP,
borne DST, signature d’un test JUnit, job Compose terminé assigné trop tard, texte de connecteur,
et utilisation de Java 17 pour un test Robolectric Android 36 exigeant Java 21. La dernière passe
est sans écriture de métadonnées de vérification ni de verrous. Aucun gate global de tous les
tests Android n’est revendiqué ; seuls les parcours modifiés et les risques de raccordement ont
été retestés. Les fixtures sont SYNTHETIC ; les 34 tests SDK du harness et de Gradle se recouvrent.

Pour reprendre : fetch de la branche dédiée, lecture des lois puis de cette passation, AAR privé
épinglé, reproduction des commandes ciblées ci-dessus. La clé historique / installation / notice
Developer Mode / consentements Galaxy sont les étapes externes. Ne pas revenir à un report 0.43.

Pour intégrer ultérieurement à une branche active, inspecter sa divergence depuis `26a8d167…`
et faire un merge normal de cette branche, sans réécriture ni force-push. Points de conflit à
relire : `app-ui/build.gradle.kts` et verrou/verification Gradle ; les deux routes dans
`MainActivity` ; callback et texte de `SyncHubScreen` ; une ligne de purge dans `AppModel.reset` ;
diagnostics et registre des connecteurs ; pointeur ajouté en tête du HANDOFF principal.
Depuis la préparation de la signature, revoir également la variante Samsung de `build-preview.yml`.
Les sources `healtharchive`, `src/samsung`, `src/samsungTest` et `src/withoutSamsung` sont dédiées.
Ne pas écraser les évolutions de Claude dans ces fichiers partagés ; aucun changement Assistant
ou migration du journal n’est nécessaire pour le chemin de recette livré.
