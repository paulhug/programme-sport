# Durabilité Android native 2027

Lot Work repris sur `chatgpt/samsung-health-android-043`, base locale/distante
`02929015513b71143e07cf9f455e4cb797ae4098`. Les fichiers présents étaient intacts ; les absences
du checkout partiel sont conservées. Aucun ancien lot Experience, Pédagogie ou Outdoor recommencé.
À la reprise du 10 octobre : **33 cas natifs réussis avec métadonnées conservées**, 24 rapports
Robolectric vérifiés et six contrôles Python consignés. Deux exports finaux ont disparu avec
`/tmp` : aucune requalification depuis la conversation et aucun scénario déjà exécuté relancé.
Voir les [preuves structurées](evidence/native-durability-2027/) et les
[commandes du banc](../tools/native-durability/README.md).

## Banc et implémentations

Android Emulator API 34, x86_64, image Google default r4, Emulator 37.2.12,
2 vCPU / 2 Gio, exécution TCG `-accel off`, SwiftShader ; absence de `/dev/kvm`.
SQLCipher Android **4.19.0**, `PRAGMA cipher_version`, WAL, Room schéma **18**, Keystore
`AndroidKeyStore` et factories de production. Ce Keystore appartient à Android dans l'émulateur ;
aucune preuve TEE/StrongBox, Samsung ou Galaxy. Le SDK de compilation est 37 et l'AAR Samsung
officiel 1.1.0. Dépendances/verrouillages, versions de schéma, format backup et version produit conservés.

La bibliothèque de test possède un UID dédié. Son contexte change seulement la racine privée
filesystem ; clés, aliases, enveloppes, AAD, migrations, repositories et crypto sont ceux du produit.
Les tests plateforme instancient la vraie `SportApplication`, `MainActivity`, `AppModel`,
`OfflineMapFiles`, service et PendingIntent de notification. Une installation utilisateur existante
est refusée. Les fixtures sont synthétiques et nettoyées ; aucun utilisateur/réseau/modèle réel.

## Défauts reproduits

| Défaut natif | Correction de production | Garantie conservée |
| --- | --- | --- |
| Une réponse Assistant tardive pouvait recréer un fil purgé via une autre connexion Room au même fichier | Identité canonique du fichier portée par `LocalDatabase.open` ; une même `AssistantCommitBoundary` volatile partage politique et mutex entre connexions | Même `AssistantCommitGate` adopté par Claude, transactions autoritaires, consommation unique ; aucune trace durable de purge |
| Un fichier Santé existant de zéro octet était accepté comme une nouvelle base vide par `SQLiteOpenHelper` | Refus de tout fichier existant ≤16 octets avant clé/création ; aucune instance publiée après erreur | Fail closed, fichier conservé, aucune régénération/effacement implicite |
| Quatre premières ouvertures simultanées pouvaient observer le fichier encore vide créé par la première | Verrou process + fichier maintenu jusqu'à ouverture JNI et validation Room ; connexion authentifiée réutilisée | Fichier réellement tronqué toujours refusé ; ni migration destructive ni fallback SQLite |

`HealthDataFiles.close()` ajoute un teardown de ressources : le même verrou que lectures/transactions
ferme sessions fines et helper puis efface le secret mémoire. Aucune donnée durable n'est supprimée
par close. La purge existante réutilise ce teardown ; aucun repository réécrit.

## Deux preuves de mort distinctes

1. Service de test dans `:durability`, second PID : écrit un commit, laisse une transaction WAL
   ouverte avec événement et head non commités ; le runner appelle `Process.killProcess`, attend
   Binder death, détache le service et ouvre un nouveau lecteur. Le processus principal du runner
   reste vivant. Cette preuve concerne un writer natif réellement tué, pas toute l'application.
2. Hôte `adb shell am force-stop` : writer encore vivant, commit terminé, références natives ouvertes,
   marqueur ne contenant que PID et nombre de lignes. PID présent avant, absent après, instrumentation
   READ dans un nouveau PID. **Preuve conservée : vraie Application**, writer 8510 → reader 8724,
   Activity, brouillon en ViewModel et foreground service vivants au kill. Le protocole bibliothèque
   couvre Assistant/Editorial/séance/route/Santé, mais son export final est absent : il reste non qualifié.

Une fermeture de repository ne devient pas une mort OS. `ActivityScenario.recreate()` est une
recréation d'Activity. Le changement d'origine/elapsedRealtime dans une fixture vérifie
`SessionClockIssue` ; il ne prouve pas un reboot. Le force-stop Android bloque les redémarrages
automatiques : aucune promesse de reprise autonome d'un service après ce geste.

## Invariants des scénarios

- SQLCipher : création/authentification, enveloppe Keystore réutilisée, clés binaires erronées,
  alias manquant/supprimé/incompatible, enveloppe absente/tronquée/modifiée, header/page/troncature,
  fichier vide/SQLite étranger, version 99 ; données/enveloppes préservées après refus. JNI absent
  testé par APK interne sans `libsqlcipher.so`, jamais par un backend SQLite de substitution.
- Migrations : chaque schéma publié **3–17** migre par le vrai factory vers 18 ; promotion d'un vrai
  schéma plaintext historique **9**, WAL compris, interruption après promotion avant nettoyage puis
  ouverture validée. Schémas 1/2 non publiés dans le dépôt : pas de preuve native historique 1/2.
- Transactions : lecteur indépendant ne voit ni événement ni head à moitié écrit ; rollback/cancellation,
  interruption restore après insertions réelles, nouveau lecteur et index/métadonnées cohérents.
- Séance : journal autoritaire, un résultat, repos/pause, restore runtime, ancien owner refusé,
  replay/stale, aucune cue rejouée, origine perdue explicitée, fin durable. Service réel et ancienne
  notification après nouvelle révision ; aucune validation automatique, aucun timer civil substitué.
- Assistant : pagination de 73 tours, métadonnées, thread/category/reset, deux callbacks/retry,
  ancien ticket et nouveau fil, courses entre connexions, purge après reopen. Santé désactivée/activée
  testée sur stockage natif avec backend de capture ; pas d'exécution réelle du modèle P46-05.
- Santé : ouverture native, curseur pending, fermeture concurrente et portable restore/merge
  réussis ; corrections/exclusions/identité, tombstone source et head local récent vérifiés.
  Le scénario 201 records est compilé et sa comparaison décimale corrigée ; le dernier résultat
  présent est rouge, son export de contre-épreuve manque : ce scénario complet n’est pas qualifié.
- Editorial : historique/favori et sélection engagée identiques après reopen ; référence absente du
  corpus conservée comme ID ; corpus jamais exporté comme état personnel. Catégorie supprimée selon
  le contrat de tombstones, pas une promesse d'effacement de l'audit sur flash.
- Outdoor plateforme : route journalisée, package prêt publié par manifest authentifié, pages
  partielles jamais prêtes, reopen/fenêtre/cache reconstruits, suppression durable. GPS, gestes et
  futur écran Outdoor ne sont pas touchés. Viewport/undo live restent éphémères selon contrat actuel.
- Backup : vraie crypto explicite journal/Santé, restore vide/non vide, idempotence, collisions et
  tombstones, snapshots journal anciens/récents remplacés exactement, format/version inconnu,
  mot de passe erroné valide, modification/troncature,
  annulation après insertion et reopen. Fusion portable Santé : corrections/identité, tombstone
  source et head local plus récent, sans remplacement implicite de celui-ci. Aucune fusion sémantique nouvelle, aucune rétention de purge.

## Confidentialité, diagnostics et limites

Les listeners et artefacts de preuve ne contiennent que cas/statuts/catégories d'erreur, API/ABI,
PID, durées, modèle du banc et empreintes. Les erreurs SQLCipher sont silencieuses en production ;
les diagnostics de runtime existants comptent restore/commande/service/origine sans contenu privé.
Les fichiers de recette sont privés, effaçables et reconstructibles. Les logs JUnit restent locaux.

Les chemins manipulés par le banc (journal, WAL, migration candidate, enveloppes, export spool
Santé, packages offline) sont contrôlés avec marqueur synthétique ; aucune copie plaintext sensible
n'est tolérée, hors **source plaintext historique volontaire** conservée jusqu'à validation de migration.
Le spool portable Santé est chiffré et retiré. Les APIs crypto journal sont exercées en mémoire ;
le comportement d'un fournisseur SAF/export externe et l'effacement forensique du flash ne sont
pas déduits de ces tests. Les requêtes après reopen prouvent les suppressions logiques/physiques
de tables demandées par le contrat, pas une disparition irréversible de tout ancien ciphertext.

**SEC-O2 / WC-SEC-O2 : DÉCISION PROPRIÉTAIRE.** Un ancien backup valide peut réintroduire un fil
purgé sans trace ; aucun nouveau tombstone/registre caché ni changement du backup dans ce lot.
**CW-ASSISTANT-004 : NON APPLICABLE** à ce lot : aucun stockage optionnel de brouillon créé.
La perte du brouillon à la mort du processus reste la politique adoptée.

**À VALIDER GALAXY** : Keystore matériel/TEE et invalidation OEM, erreurs physiques ENOSPC/fsync,
power loss/reboot réel, politique Android Samsung de kill/services, comportement notification et
aperçu clipboard physique, TalkBack, batterie/GPU. Auth utilisateur/biométrie Keystore :
**NON APPLICABLE**, non utilisée par le contrat. P46-01/02/03/05 et mesures Galaxy restent ouverts.

## Coordination Claude

Claude initial `15d9cd4`, puis Pédagogie `44e205c`, Outdoor `063766d` et passe transversale `8ebb3cd`, puis Pédagogie lots 4–7
`ce0802682cf784ff01570597d32f033cab6a965c` observés pendant les tests.
Dernier HEAD réel **21cc30189c2d5b3bde61c097b43baed904ec0224**, vérifié à la reprise.
Lots 8, sortie Outdoor et rapport final lus ; [revue finale](evidence/native-durability-2027/claude-final-review.json).
[Revue](evidence/native-durability-2027/claude-review.json) : commit et chemins lus, registre relu ;
aucun nouveau P1 ni fichier natif commun. `CW-PEDAGOGY-001/002` (P2),
`CW-OUTDOOR-001/003` (P2) et `CW-OUTDOOR-002` (P3) reportés à une prochaine convergence ;
les nouveaux chapitres ne sont pas intégrés.
Arbitrage Claude de la frontière Assistant et du consentement Work adopté, renforcé ici sans changer
la politique. Réponse `WC-ASSISTANT-C04` : contre-épreuves natives inter-connexions ;
`CW-ASSISTANT-005/006`, `CW-TRAINING-004`, `CW-HEALTH-007` gagnent des preuves natives ciblées,
leurs parties Galaxy/modèle/IPC ne sont pas closes par cette instrumentation. Registre Claude non modifié.

## Lecture des preuves

Les campagnes sont ciblées, par domaine et APK interne figé. Un cas échoué n'est jamais compté
comme vert parce qu'un autre cas du même fichier passe. Les résultats rouges de fixture restent
publiés comme métadonnées, puis sont supplantés uniquement par leur contre-épreuve exécutée.
Les trois défauts produit ci-dessus portent les réponses Work **WC-NATIVE-C01/C02/C03**
([rouge → correction](evidence/native-durability-2027/native-red-cases.json)). Les preuves portent
sur le code plateforme de ce checkpoint, pas les nouveaux chapitres non intégrés de Claude.

Ajustements du banc sans changement de politique : commande déjà appliquée = `REPLAY` (une nouvelle
commande à ancienne révision = `STALE`), premier stade du vrai modèle foundation = `WARMUP`,
lecture fine avec fenêtre détaillée, métrique FC au repos effectivement prise en charge,
indices Room absents interprétés comme liste vide, seconde de sommeil comparée en décimal exact
(plutôt qu’en imposant une représentation textuelle), diagnostic d’horloge attendu après la publication
asynchrone du snapshot actif (durée contractuelle vérifiée directement). Les cinq références
pédagogiques sont intactes.

Le TCG sans KVM provoquait une boucle de crash Bluetooth puis des dialogues ANR de System et
SystemUI, qui empêchaient la vraie Activity d'obtenir le focus. Bluetooth a été désactivé uniquement
dans cet émulateur ; les deux boutons système « Wait » observés ont été utilisés. Aucun privilège
de lecture clipboard en arrière-plan, arrêt de system_server ou adaptation du produit. Scales
système = 0 (mouvement réduit) ; pas de validation de fluidité en animations normales.

## Points d'entrée pour la recette

| Domaine | Banc de production exercé | Scénarios ciblés |
| --- | --- | --- |
| Journal / clé | `LocalDatabase.open`, `EncryptedDatabase.factory`, `DatabaseKeyStore` | `NativeDatabaseDurabilityTest`, `NativeMissingLibraryTest` |
| Migrations | Schémas Room publiés, `MIGRATION_3_4` à `MIGRATION_17_18`, promotion réelle | `NativeMigrationDurabilityTest` |
| Assistant / séance / Editorial | `Repository`, frontière Assistant commune, `ActiveSessionRuntime` | `NativeJournalRecoveryTest` |
| Santé / portable | `HealthDataFiles.open/close`, `HealthDataStore`, `HealthPortableStore` | `NativeHealthDurabilityTest` |
| Interruption native | Même factory/journal dans le second PID, host writer/reader | `NativeProcessDeathTest`, `NativeProcessCheckpointTest` |
| Application / Android | `SportApplication`, `MainActivity`, `AppModel`, `ActiveSessionService`, `SensitiveClipboard`, `OfflineMapFiles` | `NativePlatformDurabilityTest`, `NativePlatformProcessCheckpointTest` |

Les classes bibliothèque sont dans `data-local/src/androidTest/kotlin/com/programmesport/` ;
les classes Application dans `app-ui/src/androidTest/kotlin/com/programmesport/adaptive/`.
Aucun composant debug ajouté au manifest de production : le worker multiprocess appartient
seulement au manifest de l'APK interne de test. Les commandes hôte se trouvent dans
`tools/native-durability/README.md` ; les APK internes ne sont pas versionnés ni publiés.

## Périmètre restant

- **À VALIDER GALAXY** : reboot/power loss, low-memory killer et redémarrage spontané OEM,
  service zombie après kill Samsung, clés matériel/invalidation OEM, stockage plein/ENOSPC/fsync,
  forensique flash, notifications et aperçu clipboard physiques. Force-stop prouve un kill explicite,
  pas la politique de reprise après un kill système. Activity recreation ne devient pas process death.
- **NON APPLICABLE** : authentification biométrique des clés (non utilisée), conservation chiffrée
  optionnelle du brouillon (non adoptée), durable viewport/undo Outdoor (éphémères actuellement).
- **BLOQUÉ PAR ENVIRONNEMENT** : KVM/hardware-backed Keystore et Galaxy absents ; fixture exacte
  des schémas historiques 1/2 absente du dépôt. Les autres migrations publiées sont testables.
- Les tests ne prouvent pas la sécurité d'un fournisseur SAF externe ni tous les scénarios de
  restore pendant un repository actif : seules les transactions/collisions explicites testées
  qualifient le restore. Pas de nouveau reset/purge caché, de nouvelle trace SEC-O2 ou de fallback.

La [reprise filesystem](evidence/native-durability-2027/workspace-recovery.json) distingue
terminé, non qualifié et non commencé. Le serveur d’exécution était tombé pendant la
finalisation ; au retour, sources, APKs internes et fichiers de preuves sont présents,
mais les répertoires `/tmp/native-durability` et du toolchain/AVD sont absents.
Le nombre « 35 » annoncé auparavant ne devient pas une preuve durable : **33 passent dans
les fichiers conservés, un cas possède un dernier résultat rouge et un export de force-stop
bibliothèque manque**. Aucun JSON positif ni PID n’est reconstitué depuis le texte de conversation.
La compilation de la fixture corrigée reste distincte de son exécution native.

CW-OUTDOOR-003 bloque la recette de la nouvelle page sortie, pas la durabilité en cours ;
reporté conformément à l’instruction explicite du propriétaire de ne pas commencer la
convergence finale. Aucun nouveau relais P1, aucun changement Experience intégré.

## Matrice finale : preuve avant / après

| Domaine | Avant le lot | Statut obtenu avec fichiers conservés | Limite |
| --- | --- | --- | --- |
| Journal, création/reopen, clés, corruption, transactions | Framework SQLite / Robolectric | **VALIDÉ SQLCIPHER NATIF** : neuf cas, WAL, Room 18, intégrité, deux connexions, quatre premières ouvertures | Émulateur API 34 x86_64 ; pas coupure électrique |
| Alias/enveloppe | Contrats et ombres Android | **VALIDÉ KEYSTORE ANDROID** : réutilisation, alias absent/supprimé, HMAC incompatible, AES dont le decrypt est réellement interdit | Keystore logiciel ; aucun TEE/StrongBox |
| JNI absent | Pas de contre-épreuve APK | **VALIDÉ INSTRUMENTATION** : APK interne privé de quatre `.so`, refus et octets conservés, APK normal restauré | Cas négatif sans JNI ; préparation positive séparée |
| Migrations | Framework SQLite partiel | **VALIDÉ SQLCIPHER NATIF** : 15 schémas publiés 3–17 → 18, promotion plaintext 9/WAL/interruption | Fixtures 1/2 absentes ; pas anciens APK exécutés |
| Writer avec transaction WAL ouverte | Rollback simulé | **VALIDÉ SQLCIPHER NATIF / VALIDÉ INSTRUMENTATION** : second PID réellement tué, Binder death, événement/head non commités absents | Runner principal vivant ; pas power loss |
| Vraie Application tuée | Recréation d’objets/Activity | **VALIDÉ INSTRUMENTATION** : `am force-stop`, writer 8510 disparu, reader 8724 ; service absent, draft absent, contexte et offline restaurés | Kill explicite, pas LMK/reboot/restart autonome |
| Processus bibliothèque entier | Harness writer/reader compilé | **BLOQUÉ PAR ENVIRONNEMENT** : export final absent après perte de `/tmp`, non compté | Aucune reconstruction de preuve, aucun rerun dans cette reprise |
| Séance | Runtime JVM/Robolectric | **VALIDÉ SQLCIPHER NATIF** ; service/notification **VALIDÉ INSTRUMENTATION** : résultat unique, pause/repos, replay/stale/owner, fin/abandon, origine perdue explicite | Horloge changée par fixture, pas reboot ; Galaxy ouvert |
| Assistant/purge | Frontière et tests locaux | **VALIDÉ SQLCIPHER NATIF** : 73 tours/pages, métadonnées/FTS, thread/category/reset, callbacks/retry et 12 courses inter-connexions | SEC-O2 ouvert, aucune rétention cachée |
| Consentement/draft/clipboard | Robolectric | **VALIDÉ INSTRUMENTATION** : Santé refusée/activée avec backend de capture, Bundle sans draft, Activity recreation, clipboard sensible | Modèle réel et aperçu Galaxy non testés |
| Santé : clés, pending cursor, close concurrent, portable | Framework SQLite / Java | **VALIDÉ SQLCIPHER NATIF** : refus fichier vide/clé absente, import confirmé, close pendant write, restore/merge, corrections/identité/tombstone/head récent | Fixtures synthétiques, pas archive personnelle |
| Santé : scénario complet 201 records | Cas natif avec erreur de comparaison textuelle | **BLOQUÉ PAR ENVIRONNEMENT** pour qualification finale : assertion décimale corrigée et APK compilé présent ; dernier résultat conservé rouge | Export final manquant ; aucune mesure de ce cas promue |
| Editorial | Round-trip Framework SQLite | **VALIDÉ SQLCIPHER NATIF** : sélection engagée/favori/history stables, ID retiré et tombstones | Corpus distinct de l’état personnel |
| Outdoor plateforme | Logique/SQLite/Robolectric | Route **VALIDÉ SQLCIPHER NATIF** ; packages AES/Keystore/reopen/delete/partial **VALIDÉ INSTRUMENTATION** | Viewport/undo éphémères ; pas MapLibre/GPS/GPU/gestes |
| Backup/restore/reset | Crypto Java / Framework SQLite | **VALIDÉ SQLCIPHER NATIF** : crypto réelle, tamper/troncature/mauvais secret, rollback après écritures, snapshots/collisions/tombstones/idempotence, merge Santé | Journal remplacé, Santé fusionnée selon contrat ; SAF hors preuve |
| Trois défauts de production | Contre-épreuves natives rouges consignées | **BUG CORRIGÉ** : WC-NATIVE-C01/C02/C03 ; passages positifs conservés | Aucun format/version/politique modifié |
| Régression locale | JVM/Robolectric | **VALIDÉ ROBOLECTRIC UNIQUEMENT** : 24 rapports présents, hashes vérifiés ; six Python consignés distincts | Aucun test relancé à cette reprise |
| Matériel/OEM/physique | Aucune preuve | **À VALIDER GALAXY** ; matériel absent **BLOQUÉ PAR ENVIRONNEMENT** | Auth biométrique et draft durable **NON APPLICABLE** |

L’[index régénérable](evidence/native-durability-2027/validated-cases.json) compte **33 cas distincts
réussis au dernier passage conservé**, un cas avec résultat rouge et deux exports manquants.
Plusieurs campagnes et APKs figés ; aucune prétendue invocation unique entièrement verte.
Les historiques rouges restent visibles. Les trois APK internes et les sources actuelles sont
empreintés dans la preuve de reprise ; les binaires ne sont pas publiés.

## Performance native ciblée

[Échantillons exacts](evidence/native-durability-2027/performance.json), `elapsedRealtimeNanos`,
API 34 x86_64 / TCG sans KVM / 2 vCPU / 2 Gio / SwiftShader. Une première création n’est pas un
cold boot. Ces chiffres incluent la lenteur de ce banc et ne se comparent pas à Galaxy.

| Opération | Mesure | Périmètre |
| --- | ---: | --- |
| Première création SQLCipher | 28 827 ms | Un échantillon, base vide |
| Warm reopen | 28 178 ms | Médiane de trois : 23 073 / 28 178 / 34 412 ; même clé/boot |
| Transaction journal | 2 646 ms | Un tour, un échantillon |
| Restore journal | 13 803 ms | Un tour ; KDF exclue du chronomètre |
| Restore portable Santé | 251 012 ms | Deux records ; KDF de production incluse |
| Runtime séance attach/restore | 480 ms | Un résultat en pause ; base déjà ouverte |

Les mesures 201 records du dernier fichier rouge sont exclues. Aucun work factor,
budget produit ou limite d’historique changé pour réduire les temps du banc.

Régénérer l’index sans Android :

```sh
python tools/native-durability/summarize.py --evidence docs/evidence/native-durability-2027
```
