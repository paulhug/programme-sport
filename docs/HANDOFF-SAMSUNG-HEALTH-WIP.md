# Passation Samsung Health / données personnelles — chantier isolé

État arrêté le **2 octobre 2026**. Chantier WIP sauvegardé, non activé dans l'application.
**Aucune lecture sur Galaxy, aucun lecteur Samsung compilé, aucun APK produit ici.**

## Branche et isolation

- Dépôt : `paulhug/programme-sport`.
- Branche dédiée : `chatgpt/samsung-health-direct`.
- Branche de Claude au départ : `claude/youthful-faraday-jfif52`.
- **Base SHA d'origine : `a96e800df55c3ae28f437be2c013b7134ced2408`** ; HEAD GitHub de Claude
  constaté avant création du chantier. Arbre : `d1bb0c87460f07b76e173ade4e397828fe6746d4`.
- Dernier point Claude comparé pendant ce travail : `f7fa0f75f8951ffb96f430356eaeb418b9c1827d`,
  huit commits après la base. Aucun chemin modifié en commun avec les ajouts Samsung à ce point.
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
3. Commit documentaire immédiatement suivant — matrice actualisée, architecture, threat model,
   prérequis SDK/Galaxy et ce fichier. Son SHA se lit avec `git log -1` sur la branche ; ne pas
   remplacer les deux commits de code par un squash pendant l'attente.

## Livrables et niveau de preuve

| Livrable | Fichier / état |
| --- | --- |
| État de l'intégration existante | [ARCHITECTURE.md](samsung-health/ARCHITECTURE.md), première section ; confirmé par lecture du code de la base |
| Matrice officielle datée | [MATRIX.md](samsung-health/MATRIX.md) et [DATA-MATRIX.json](samsung-health/DATA-MATRIX.json) ; 25 DataTypes Samsung, 41 Records fitness HC 1.1.0, un type HC alpha et 12 catégories médicales PHR |
| Schéma de stockage multi-annuel | ARCHITECTURE : brut/révisions/sources/chunks/index/dérivés/audit ; proposition, migration non faite |
| Ingestion et historiques | ARCHITECTURE + `ArchiveIngestion`, `HistoryWindows`, lecteur snapshot HC ; Changes enrichi et orchestration non faits |
| Déduplication et provenance | `ArchiveIdentity`, `ArchiveRevisions` + stratégie documentée ; aucun rapprochement automatique par similarité |
| Menaces et limites | [THREAT-MODEL.md](samsung-health/THREAT-MODEL.md) ; revue de conception/code, pas audit externe ni recette Keystore |
| Recherche analytique | `LocalHealthAnalysis`, plans de familles, requête structurée, descriptifs/Pearson bornés ; aucune connexion à Assistant/SQL |
| Code isolé | trois modules existants, namespace `com.programmesport.healtharchive` ; aucune modification de leurs configurations |
| Étapes SDK et appareil | [SDK-AND-GALAXY.md](samsung-health/SDK-AND-GALAXY.md), procédure et tableau de recette non exécutée |

Le JSON distingue `officialDocumentation`, `codeCompiled`, `deviceTested` par entrée. Un champ
incertain porte une mention spécifique ; `officialDocumentation=true` concerne l'existence de
l'API, pas toutes les hypothèses de transfert ou de disponibilité. **Toutes les lignes ont
`deviceTested=false`.** Les correspondances Samsung↔HC sont des analyses de schémas, pas une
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

1. AAR Samsung propriétaire absent. Le lien officiel mène à une authentification et au contrat.
   Aucune acceptation, aucun faux SDK ni binaire tiers. Les droits exacts d'usage/distribution et
   la compatibilité des finalités doivent être vérifiés avant intégration ; voir procédure dédiée.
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

Le 2 octobre 2026, sur JVM locale, sans Actions ni Gradle Android :

| Commande | Résultat / portée |
| --- | --- |
| `tools/local-jvm-harness/build.sh` | compilation domain-model/content/engine-core et tests existants OK, incluant le nouveau modèle de domaine |
| `tools/local-jvm-harness/test.sh` | **836 tests OK**, modules JVM existants ; ne couvre pas app-ui |
| `tools/health-archive-harness/run.sh` | **52 tests OK** ; modules domain/connectors/data-local compilés séparément contre HC 1.1.0 |
| `python3 tools/health-archive-harness/check_scope.py` | périmètre isolé, 79 lignes de matrice, 40 mappings, aucune revendication de recette appareil |
| `python3 tools/check_repository.py` | aucun motif sensible détecté dans l'index revu ; contrôle heuristique, pas garantie absolue |
| `python3 tools/check_internal_exposure.py` | OK |
| `python3 tools/check_gradle_scripts.py` | OK ; configurations inchangées |
| `python3 tools/check_workflow_self_trigger.py` | OK ; workflows inchangés |
| `git diff --check` et contrôle des ajouts indexés | OK |

Suites dédiées : mapping 10, ingestion/identité/révisions 16, analyse 10, chiffrement/codec 16.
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
| Gradle / AAR Samsung / vérification dépendances | éventuel module/fichier dédié et empreinte officielle ; aucune dépendance changée maintenant |
| ancienne `SamsungHealthMatrix`, `docs/SAMSUNG-HEALTH.md`, passation générale | reconciler les informations après 0.43 seulement ; garder les niveaux de preuve et ne pas annoncer la recette avant exécution |

## Reprise et intégration après fin 0.43

Pour reprendre uniquement le WIP, récupérer la branche Samsung dans un checkout séparé. Vérifier
HEAD, l'absence de changements locaux et la base ci-dessus. Les binaires temporaires ne sont pas
commités : `tools/health-archive-harness/fetch.sh` les télécharge explicitement depuis Maven
officiel et vérifie les empreintes ; `run.sh` fonctionne ensuite hors ligne. Les commandes du
harness existant restent utilisables. Lire les documents ci-dessus avant toute activation.

**Ne pas intégrer tant que le cycle Claude n'est pas terminé et que l'intégration n'est pas
demandée.** Procédure alors recommandée, sans modifier l'historique de sa branche ni écraser le WIP :

1. Fetch des deux branches ; lire leurs passations récentes et noter le SHA final 0.43.
2. Créer un autre checkout et une nouvelle branche d'intégration depuis ce SHA final.
3. Cherry-pick dans l'ordre les trois commits Samsung listés par
   `git log --reverse a96e800df55c3ae28f437be2c013b7134ced2408..origin/chatgpt/samsung-health-direct`.
   Conserver la branche WIP distante intacte ; pas de force-push pour « rattraper » Claude.
4. Refaire la comparaison des fichiers. Résoudre tout conflit en préservant les contrats finaux
   de 0.43 ; le contrôle `check_scope.py` est volontairement ancré sur la branche WIP/base
   d'origine, pas un gate automatique d'une branche d'intégration incluant les commits Claude.
5. Compléter les huit limites de mise en service ci-dessus, par incréments ; brancher HC d'abord
   si Samsung reste indisponible. Rester local-first, READ-only, import confirmé et réseau absent.
6. Rejouer tests ciblés/JVM puis gate Android complet à ce moment-là seulement. Valider migrations,
   ancienne base et restauration, autorisations réelles, grosses séries, suppression et privacy.
7. Réaliser la recette Galaxy documentée ; marquer « confirmé appareil » seulement pour les cas
   effectivement mesurés. Obtenir la validation du comportement avant merge/version/release.

Ce chantier peut attendre plusieurs jours : tout le code, les tests, les sources documentaires,
les limites et la procédure sont conservés sur sa branche dédiée.
