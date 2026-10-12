> **ARCHIVE — SUPERSEDED comme guide de développement actuel.** Les preuves datées et contrats utiles restent consultables ; appliquer les lois et BOUNDARIES 2027 du dépôt courant. Cette archive ne réactive aucun gel ni aucune ancienne UI.
>
> Copie intégrale de `docs/HANDOFF-SAMSUNG-HEALTH-WIP.md` au HEAD `8fd0a2d8917cb37748faee36876e7b2930fd52b4`, blob `110161e99b2c004365c7a149863dabfb0e138c2d`. Le corps original commence après le séparateur ; il est conservé sans modification. Les liens relatifs historiques se résolvent dans [le document du snapshot source](https://github.com/paulhug/programme-sport/blob/8fd0a2d8917cb37748faee36876e7b2930fd52b4/docs/HANDOFF-SAMSUNG-HEALTH-WIP.md), pas depuis ce dossier d’archive.

---

# État courant — correctif de la régression Galaxy du run 45

## Priorité actuelle — correctif de la régression Galaxy du run 45

**Le run 45 est non validé sur Galaxy / régression observée** : ouverture indisponible,
import désactivé et navigation perdue. Le run 44 reste la référence physique pour les
17 éléments. Les indications antérieures « prêt pour recette » ci-dessous sont historiques.
**Ne plus installer le run 45 et ne pas poursuivre épisodes/contextualisation/analyses.**

Branche `chatgpt/samsung-health-android-043`, base `84b4a4a1509d73ad72f97a1f251014c5c3c3a9a7`.
Correction de l’ouverture SQLite native, découplage du lecteur direct, restauration par
références chiffrées et tests avec MainActivity. Aucun Assistant, version ou clé changé.
[Diagnostic précis, preuves, limites et recette corrective](samsung-health/REGRESSION-RUN45.md).

**Correctif livré : run 47 / 37127793434 réussi**, source exacte
`0cfaa633be7e1da91e57dcbe53bc7e93b52e7166` ; un seul APK correctif,
`Programme-Sport-0.43.0-Samsung-correctif-run47.apk` (0.43.0 / 53, clé Preview historique inchangée).
Codé ; **105 tests locaux distincts réussis** ; compilé et lint réussi ; **20 tests ciblés
passés en CI** ; APK signé, identité/source/DEX et audit **22/22** revérifiés après téléchargement.
SHA-256 APK : `e114616fd1e328c5f4c0339a3963a067078d5e0c3fc58346d5bc4eec6222ee56`.
Clé/AAR temporaires nettoyés par le runner ; seul pointeur SDK neutralisé, « Secret updated » constaté.
**Physiquement sur Galaxy : correctif non validé ; run 45 régression observée.**
Prochaine action : installer le correctif en mise à jour sans effacer les données et exécuter
la recette liée ci-dessus. **Attendre le retour positif utilisateur avant tout chantier élargi.**

---

## Historique — lot du run 45, régressif sur Galaxy

Branche `chatgpt/samsung-health-android-043`, base du nouveau lot
`e88206a321d89e9acf6961557de70e7840a58361`, version **0.43.0 / 53**.
**Source du lot : `0666f4aab693a4df6b8b8fa2d36428e50f46bfec`**, arbre
`ce9b9d761dd9c034b055146868de231399cf3d29`, sauvegardé sur GitHub.
**APK signé prêt pour la recette — run 45 / 37122256935 réussi.** Source construite
`0ad454efb3b5b23708387dc9cdd95c5b74499479` (code du lot `0666f4aab693a4df6b8b8fa2d36428e50f46bfec`).
Le propriétaire a effectué le dispatch ; le blocage navigateur précédent est résolu.
APK `Programme-Sport-0.43.0-Samsung-recette-episodes.apk`, SHA-256 `5f3599043235a27c6059f340f8cea74432b15ef0b0ef3e849d4577cc6475e0f2`.
Signature APK v3 et certificat Preview historique revérifiés sur le téléchargement,
package/version inchangés, SDK réel et classes du lot présents, audit APK **22/22**.
Le runner a nettoyé clé/AAR ; le seul pointeur SDK a été neutralisé, **« Secret updated »**
constaté. Aucun secret Preview changé, aucune Release/tag ni écriture sur la branche Claude.
**Prochaine action : recette physique du nouveau lot sur Galaxy**, en mise à jour sans
désinstallation. Voir [RECETTE-SIGNEE-GALAXY.md](samsung-health/RECETTE-SIGNEE-GALAXY.md).

L’utilisateur a confirmé que les **17 éléments lisibles du run 44 correspondent à Samsung
Health sur Galaxy**. Il confirme aussi la neutralisation du pointeur SDK précédent.

Le nouveau lot est décrit intégralement dans
[EPISODES-ET-IMPORT.md](samsung-health/EPISODES-ET-IMPORT.md) : staging/index SQLCipher,
confirmation globale, auto-sync consentie au premier plan, reprise, audit, contextes
révisables et vues sommeil/activité. Assistant toujours inchangé. **115 tests ciblés distincts**, lint et compilation Preview réussis ; rendus téléphone
inspectés. La validation physique du nouveau magasin et des contextes reste à faire avec l’APK signé du run 45.

Le **run 44 / 37099507715**, source `79d3443d0c47487a424490664c143535f7f0ab5c`, demeure
la référence APK précédente. SHA-256 `e174b6ddf05fb71d85bfa028993f8c4e659b5c619ba3fa9cfb555975d79a5c38`.
Sa présentation a été validée par l’utilisateur ; cela ne valide pas automatiquement les
nouvelles familles ni la nouvelle architecture. Les reports « après 0.43 » ci-dessous
restent historiques et n’imposent plus d’attente.

# Historique — correction UI puis intégration Android après 0.43

**Priorité du 3 octobre : correction UI après retour Galaxy.** L’APK signé du run 42
superpose Samsung à Aujourd’hui et ne permet pas de poursuivre la recette. Même défaut
identifié sur l’import TCX ; les deux pages sont replacées dans le contenu exclusif du
Scaffold. Reprendre par [UI-RECETTE-GALAXY.md](samsung-health/UI-RECETTE-GALAXY.md), puis
[RECETTE-SIGNEE-GALAXY.md](samsung-health/RECETTE-SIGNEE-GALAXY.md) pour le nouvel APK.
Les faits de signature du premier APK ci-dessous sont historiques, pas une validation UI.

La consigne utilisateur a levé le report après 0.43. Branche active :
**`chatgpt/samsung-health-android-043`**. Base Claude finale :
`26a8d167c2d416a89e544161857ec3213e5279d4` ; WIP Samsung repris :
`e486b50976b70a54e5cbdc3b847139ba93a69a3b`. Merge non destructif :
`240ecdbf297687c6853b606c543477dee8287012`.

**Reprendre par [samsung-health/INTEGRATION-043.md](samsung-health/INTEGRATION-043.md)** :
raccordement réel du SDK 1.1.0, écran Android, autorisations, archive chiffrée confirmée,
tests Android, assemblage Preview et étape de signature/recette Galaxy.
Le document ci-dessous conserve le constat de la phase isolée ; ses reports Android sont caducs.
La version courante est celle de Claude : **0.43.0 / code 53**, inchangée par l’intégration.

**Nouvelle livraison signée après correction UI : [RECETTE-SIGNEE-GALAXY.md](samsung-health/RECETTE-SIGNEE-GALAXY.md).**
Run **43 / 37081166597** réussi, source `0f808f0b43de1d9d3d7948e68eb6b2d7b669cf95`,
artefact privé `11258858511` (expiration 17 octobre). SHA-256 APK :
`2b923a2558307aebaeeda0ffa18ba3f31f0f5818ae1af7b386ed8271692924e7`.
24 tests UI locaux réussis ; signature historique, code corrigé, DEX Samsung et audit APK
22/22 revérifiés après téléchargement. Pointeur SDK Actions neutralisé après succès.
**Installer le nouvel APK et revalider le parcours Galaxy** ; aucune lecture Samsung physique
réussie n’est revendiquée. Le build 42 est conservé seulement comme historique du défaut.

---

# Passation Samsung Health / données personnelles — chantier isolé

État arrêté le **2 octobre 2026**. Chantier WIP sauvegardé, non activé dans l'application.
**SDK Samsung fourni et adaptateur compilé sur JVM ; aucune lecture sur Galaxy, aucun APK produit ici.**

## Branche et isolation

- Dépôt : `paulhug/programme-sport`.
- Branche dédiée : `chatgpt/samsung-health-direct`.
- Branche de Claude au départ : `claude/youthful-faraday-jfif52`.
- **Base SHA d'origine : `a96e800df55c3ae28f437be2c013b7134ced2408`** ; HEAD GitHub de Claude
  constaté avant création du chantier. Arbre : `d1bb0c87460f07b76e173ade4e397828fe6746d4`.
- Dernier point Claude comparé pendant ce travail : `26a8d167c2d416a89e544161857ec3213e5279d4`,
  quatorze commits après la base. Aucun chemin modifié en commun avec les ajouts Samsung à ce point.
  Ce constat daté ne préjuge pas des commits ultérieurs de Claude.
- Checkout indépendant, objets Git et index séparés ; aucune écriture dans son checkout/sa branche.
- Changements exclusivement dans de **nouveaux fichiers** `healtharchive`, harness et documents
  Samsung dédiés. Aucun fichier préexistant changé, y compris ancienne matrice Samsung.
- Aucun merge, rebase de Claude, PR, tag, release, build signé, dispatch ou changement de version.
  Version de la base inchangée : **0.42.0 / code 52** ; Claude prépare son cycle 0.43.
- `Assistant*`, prompts, `PROJECT-LAWS.md`, `HANDOFF.md` principal, Gradle, manifeste et workflows
  strictement inchangés. Les workflows push examinés ne ciblent pas `chatgpt/**` ; commits munis
  de `[skip ci]` en précaution supplémentaire. Aucun lancement GitHub Actions demandé.

Les accès GitHub en écriture de ce chantier visent uniquement la création/mise à jour de la
branche Samsung et ses objets Git. Les arbres distants ont été comparés aux SHA des arbres
locaux. La sauvegarde ne dépend pas de la survie du répertoire de travail temporaire.

## Commits atomiques

1. `3c3be01f653795e6af0c11f6c40b50aa90cecaca` — domaine, 40 mappings HC, lecteur snapshot,
   ingestion, identité/révisions, recherche locale bornée et fixtures.
2. `6a7b36f438bb10a7eee84e5dd10c44dde833d894` — journal chiffré, codec borné, intégrité/reprise,
   tests et harness reproductible.
3. `e6a4aa32521f6efeb7ffc0bb848e3b40ffa8394a` — matrice, architecture, threat model,
   prérequis SDK/Galaxy et première passation (avant réception du SDK).
4. `78baaddb1dbd1cf0818b54190013ce4b3f8a4e11` — adaptateur Samsung 1.1.0 réel compilé,
   34 tests Samsung, audit des changements/suppressions et 2 tests supplémentaires du socle,
   harness privé reproductible et matrice JSON actualisée.
5. Commit documentaire immédiatement suivant — état après réception du SDK, limites et reprise.
   Son SHA se lit avec `git log -1` sur la branche ; conserver ces commits séparés pendant l'attente.

## Livrables et niveau de preuve

| Livrable | Fichier / état |
| --- | --- |
| État de l'intégration existante | [ARCHITECTURE.md](samsung-health/ARCHITECTURE.md), première section ; confirmé par lecture du code de la base |
| Matrice officielle datée | [MATRIX.md](samsung-health/MATRIX.md) et [DATA-MATRIX.json](samsung-health/DATA-MATRIX.json) ; 25 DataTypes Samsung, 41 Records fitness HC 1.1.0, un type HC alpha et 12 catégories médicales PHR |
| Schéma de stockage multi-annuel | ARCHITECTURE : brut/révisions/sources/chunks/index/dérivés/audit ; proposition, migration non faite |
| Ingestion et historiques | ARCHITECTURE + `ArchiveIngestion`, `HistoryWindows`, lecteurs snapshot HC/Samsung, Changes Samsung compilé ; Changes HC enrichi et orchestration non faits |
| Déduplication et provenance | `ArchiveIdentity`, `ArchiveRevisions` + stratégie documentée ; aucun rapprochement automatique par similarité |
| Menaces et limites | [THREAT-MODEL.md](samsung-health/THREAT-MODEL.md) ; revue de conception/code, pas audit externe ni recette Keystore |
| Recherche analytique | `LocalHealthAnalysis`, plans de familles, requête structurée, descriptifs/Pearson bornés ; aucune connexion à Assistant/SQL |
| Code isolé | trois modules existants et source kit Samsung hors Gradle, namespace `com.programmesport.healtharchive` ; aucune modification de leurs configurations |
| SDK fourni / adaptateur | [SDK-ADAPTER.md](samsung-health/SDK-ADAPTER.md) : réception, hashes, 15 familles snapshot/changes, 20 agrégations, profil et associations ; compilation réelle, réponses de tests synthétiques |
| Étapes SDK et appareil | [SDK-AND-GALAXY.md](samsung-health/SDK-AND-GALAXY.md), procédure et tableau de recette non exécutée |

Le JSON distingue `officialDocumentation`, `codeCompiled`, `deviceTested` par entrée. Un champ
incertain porte une mention spécifique ; `officialDocumentation=true` concerne l'existence de
l'API, pas toutes les hypothèses de transfert ou de disponibilité. **Toutes les lignes ont
`deviceTested=false`.** `codeCompiled=true` : 40 mappings HC et 25 entrées API Samsung
(records, agrégats, profil et permission ; pas 25 types de mesures brutes). Les correspondances Samsung↔HC sont des analyses de schémas, pas une
preuve que Samsung exporte chaque donnée vers HC.

Corrections importantes aux hypothèses historiques : VO₂ max existe dans HC ; historique 30 jours
avant premier consentement ne signifie pas rétention 30 jours ; Energy Score est documenté
directement par Samsung, stress non identifié dans le catalogue public examiné ; composition
Samsung mêle kg, pourcentages et litres. Aucune ancienne documentation n'a été écrasée.

## Ce qui fonctionne dans le périmètre testé

- Projection explicite de **40 Records HC** avec valeurs/unités, métadonnées, provenance, offsets,
  nanosecondes, séries et stades. Pas de `toString`/réflexion comme mapping de production.
- Lecteur snapshot typé compilé contre l'AAR **officiel HC 1.1.0**, checksum du dépôt vérifié.
  Permissions/feature vérifiées ; GPS exclu de ce lecteur. La projection d'une route est séparée
  et exige un choix explicite de l'appelant autorisé.
- Lecteurs Samsung compilés contre le SDK fourni **1.1.0** : 15 snapshots/changes, 20 opérations
  agrégées, cinq champs de profil, sommeil associé et routes opt-in. Source kit volontairement
  hors des source sets Gradle ; aucun HealthDataStore Android instancié ici.
- Ingestion en pages bornées, permissions avant/après lecture, interruption/reprise et CAS.
  Une erreur ou une page trop grosse n'avance pas le curseur. Une relecture n'invente pas de
  suppression à partir d'une absence.
- Journal **en attente de confirmation**, AES-GCM, clé injectée, données et curseur dans la même
  page durable ; intégrité des pages/chaîne, pas de reset ni de repli clair.
- Identités composites ; révisions anciennes/conflits/tombstones distingués. Le choix et la
  persistance d'une tête canonique ou d'un lien confirmé restent à intégrer.
- Recherche locale par familles, fenêtre/budget explicites, résumés limités, preuves/manques,
  distinction observation/corrélation/hypothèse/insuffisant, causalité non établie.

## Limites bloquant une activation en production

1. AAR Samsung reçu, compilation débloquée. Raccordement Android différé : module minSdk ≥29,
   Gson/Parcelize, permissions et service. Le manifeste AAR déclare INTERNET : examiner le
   manifeste fusionné et mesurer le trafic avant toute promesse réseau. Droits de distribution
   et finalités contractuelles non vérifiés ; aucun accord accepté par l'agent. Changes lit une
   mutation/page ; relations sommeil, orchestration durable et DeviceManager à raccorder.
2. Nouveau journal seulement utilisé par tests JVM. Injection Android Keystore/noBackup, purge,
   politique de révocation et raccordement applicatif à faire avant toute collecte personnelle.
3. Le staging relit sa chaîne à chaque écriture : pas adapté à l'archive définitive multi-annuelle.
   Queue tronquée/rollback cohérent non détectable sans ancre fiable ; limites explicites dans le
   threat model. Découpage des très gros records (>8 MiB/page ou budget de nœuds) à réaliser.
4. SQLCipher/Room indexé, migrations, canonicalisation persistée, invalidation des dérivés et
   sauvegarde/restauration/purge vérifiable ne sont pas livrés par ce WIP.
5. Changes HC enrichi, rebootstrap de génération et Worker/batterie à raccorder au mécanisme
   existant. L'interface `canRead` WIP ne constitue pas encore un écran distinguant refus,
   fonctionnalité absente, erreur et aucune donnée ; ajouter cette présentation à l'intégration.
6. PlannedExerciseSession, catégories médicales PHR et nouveautés HC 1.2 sont inventoriées,
   non lues. Aucun passage à une dépendance alpha.
7. Résumés analytiques internes : ne pas transmettre aveuglément les DTO au modèle. Remplacer
   les IDs externes par références opaques locales, vérifier scope/consentement et absence de
   textes importés. Aucun envoi local ou distant au LLM n'est ajouté par ce chantier.
8. Aucun résultat de fixture ne prouve la disponibilité Samsung/Watch/Health Monitor/HC du Galaxy.

## Tests réellement exécutés

Le 2 octobre 2026, sur JVM locale, sans Actions ni Gradle Android. Les 836 tests et leur build
ont été exécutés pendant la phase initiale avant SDK ; les 88 tests dédiés ont été compilés
et exécutés de nouveau après les ajouts Samsung :

| Commande | Résultat / portée |
| --- | --- |
| `tools/local-jvm-harness/build.sh` | compilation domain-model/content/engine-core et tests existants OK, incluant le nouveau modèle de domaine |
| `tools/local-jvm-harness/test.sh` | **836 tests OK**, modules JVM existants ; ne couvre pas app-ui |
| `tools/health-archive-harness/run.sh` | **54 tests OK** ; modules domain/connectors/data-local compilés séparément contre HC 1.1.0 |
| `SAMSUNG_SDK_ZIP=… tools/health-archive-harness/run-samsung.sh` | **54 + 34 tests OK**, compilation séparée du socle puis du kit contre le vrai SDK Samsung ; run final hors ligne |
| `python3 tools/health-archive-harness/check_scope.py` | périmètre isolé, 79 lignes de matrice, 40 mappings HC + 25 entrées Samsung compilées, aucune revendication de recette appareil |
| `python3 tools/check_repository.py` | aucun motif sensible détecté dans l'index revu ; contrôle heuristique, pas garantie absolue |
| `python3 tools/check_internal_exposure.py` | OK |
| `python3 tools/check_gradle_scripts.py` | OK ; configurations inchangées |
| `python3 tools/check_workflow_self_trigger.py` | OK ; workflows inchangés |
| `git diff --check` et contrôle des ajouts indexés | OK |

Suites dédiées : mapping HC 10, ingestion/identité/révisions 18, analyse 10, chiffrement/codec 16 ;
Samsung mapping 17 et lecteurs 17. Total **88**. Les dépendances manquantes et une fixture
d'association incorrecte ont été corrigées avant le run final ; aucun échec restant.
Fixtures explicitement SYNTHETIC/TEST ; clés AES éphémères générées sur JVM, jamais clés Galaxy.
Tests significatifs : 7 200 points cardio, stades traversant un changement d'heure, nanosecondes,
nulls, unités, métrique inconnue, bornes anormales, historique depuis 2000, interruption et reprise,
refus/révocation, source Samsung + HC simulées, replay/ancienne révision/tombstone/conflit,
mauvaise clé/altération/copier une page dans une autre archive/trou de chaîne, limite totale de
nœuds avant persistance, JSON trop profond, UTF-8 invalide et symlink hostile.

Le harness utilise des stubs Android officiels anciens uniquement pour charger les Records sur
JVM, pas pour simuler fidèlement Android 14. IPC, Keystore, Room/SQLCipher natif, filesystem,
permissions Android réelles, contraintes arrière-plan et Galaxy ne sont **pas validés**.

## Conflits potentiels après 0.43

| Zone future | Risque / action différée |
| --- | --- |
| `LocalStore`, `EncryptedDatabase`, Room | Claude a modifié LocalStore après notre base ; relire suppression, index, migrations et sauvegardes avant d'intégrer |
| `HealthGateway`, `AndroidHealthGateway`, `HealthSynchronizer`, `HealthSourcePriority`, `HealthCategory` | décider du raccordement des contrats, ne pas remplacer leur comportement ni confondre préférence et identité |
| écran Health Connect, manifeste, parcours de consentement | nouvelles familles, historique/background/GPS, révocation et purge ; textes actuels « aucune donnée vers IA » à traiter explicitement |
| Assistant, `JournalSearch`, garde-fous, outils LiteRT | Claude a créé/étendu la recherche pendant ce chantier ; réutiliser ses contrats finaux et brancher seulement un résumé borné autorisé |
| Gradle / AAR Samsung / vérification dépendances | module dédié minSdk ≥29 (connectors actuel 28), AAR privé/Gson/Parcelize, empreintes et manifeste fusionné INTERNET à revoir ; aucune dépendance Gradle changée maintenant |
| ancienne `SamsungHealthMatrix`, `docs/SAMSUNG-HEALTH.md`, passation générale | reconciler les informations après 0.43 seulement ; garder les niveaux de preuve et ne pas annoncer la recette avant exécution |

## Reprise et intégration après fin 0.43

Pour reprendre uniquement le WIP, récupérer la branche Samsung dans un checkout séparé. Vérifier
HEAD, l'absence de changements locaux et la base ci-dessus. Les binaires temporaires ne sont pas
commités : `tools/health-archive-harness/fetch.sh` les télécharge explicitement depuis Maven
officiel et vérifie les empreintes ; `run.sh` fonctionne ensuite hors ligne. Les commandes du
harness existant restent utilisables. Pour Samsung, fournir le ZIP privé déjà reçu hors Git,
`prepare_samsung.py --fetch-deps` une fois, puis `run-samsung.sh` hors ligne : instructions dans
SDK-ADAPTER.md. Aucun nouveau téléchargement Samsung demandé au propriétaire. Lire les documents
ci-dessus avant toute activation.

**Ne pas intégrer tant que le cycle Claude n'est pas terminé et que l'intégration n'est pas
demandée.** Procédure alors recommandée, sans modifier l'historique de sa branche ni écraser le WIP :

1. Fetch des deux branches ; lire leurs passations récentes et noter le SHA final 0.43.
2. Créer un autre checkout et une nouvelle branche d'intégration depuis ce SHA final.
3. Cherry-pick dans l'ordre les commits Samsung listés par
   `git log --reverse a96e800df55c3ae28f437be2c013b7134ced2408..origin/chatgpt/samsung-health-direct`.
   Conserver la branche WIP distante intacte ; pas de force-push pour « rattraper » Claude.
4. Refaire la comparaison des fichiers. Résoudre tout conflit en préservant les contrats finaux
   de 0.43 ; le contrôle `check_scope.py` est volontairement ancré sur la branche WIP/base
   d'origine, pas un gate automatique d'une branche d'intégration incluant les commits Claude.
5. Compléter les huit limites de mise en service ci-dessus, par incréments ; brancher HC d'abord
   si le service Samsung reste indisponible. Rester local-first, READ-only et import confirmé ;
   aucun upload ajouté, comportement réseau effectif du SDK à mesurer sur appareil.
6. Rejouer tests ciblés/JVM puis gate Android complet à ce moment-là seulement. Valider migrations,
   ancienne base et restauration, autorisations réelles, grosses séries, suppression et privacy.
7. Réaliser la recette Galaxy documentée ; marquer « confirmé appareil » seulement pour les cas
   effectivement mesurés. Obtenir la validation du comportement avant merge/version/release.

Ce chantier peut attendre plusieurs jours : tout le code, les tests, les sources documentaires,
les limites et la procédure sont conservés sur sa branche dédiée.
