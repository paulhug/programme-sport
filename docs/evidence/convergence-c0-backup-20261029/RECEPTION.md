# Convergence #209 — C0 documentaire et fiabilité des restaurations

Réception du 29/10/2026 sur `codex/integration-experience-190-20261027`. Le HEAD final est le commit portant ce dossier, publié dans #209 ; les sources compilées sont identifiées indépendamment par [leurs empreintes](COMPILED-INPUTS.json) et les arbres runtime du [reçu](VALIDATION.json). Aucune APK nouvelle.

## Sources et fichiers reçus

Base réellement utilisée : **9592afcb5ed125e94dd8a72c5a078764586968d3**. Les huit HEAD ont été vérifiés dans GitHub puis récupérés par Git avant modification : [SOURCES.json](SOURCES.json).

- **#226 : 4b9a99442e4a4a98406ca097a882d9b85ac0419f**. Réception de ses **32 fichiers** dans `proposals/le-chemin/c0-v1/`, `tools/le_chemin_c0/` et `docs/le-chemin/c0/`. Toutes les données de proposition, dont le registre M4 et le contrat Kotlin, sont identiques octet pour octet à la source.
- **#234 : b84738e372ca1f64a667f64a17612f98c031dd11**. Réception des **cinq fichiers exacts**, sans refaire le portage #231 : `HealthPortableStore.kt`, `EncryptedArchiveTest.kt`, `BackupRestoreReliabilityCampaignTest.kt`, `SportJournalBackupReliabilityCampaignTest.kt`, `MATRICE-ET-BILAN.md`. [Inventaire complet, chemins et empreintes source/reçus](RECEIVED-FILES.json).
- Ajouts de réception : contexte C0 versionné, quatre tests de frontière, `HealthRestoreCleanupTest.kt` (deux pannes injectées à l'interface SQLite, aucun hook de production), ce dossier et la reprise de HANDOFF.
- Contrôle de dépôt : cinq exceptions synthétiques distinctes dans `tools/secret-test-fixtures.json`, chacune limitée au chemin de test, à la règle et à l'empreinte exacte du match. Elles couvrent huit occurrences de phrases de test reçues ; aucun secret réel, nouveau motif accepté, fichier exclu ni scanner modifié. [Revue et empreintes](SYNTHETIC-SECRET-REVIEW.json). Le premier commit avait été refusé par ce contrôle ; il n'a pas été contourné.

Aucun fichier source refusé. Cinq fichiers C0 sont adaptés pour la réception : `report.py`, `test_report.py`, README et les deux rapports COVERAGE générés. Aucun identifiant ni sens de capacité n'est modifié. Les cinq fichiers #234 sont conservés exactement, y compris les sauts de ligne Markdown. Les logs et JUnit bruts sont également conservés sans normalisation ; leurs espaces de fin de ligne ne sont pas des changements de production.

**Consultés, non reçus dans ce lot :** C1 #225 `e917de9b`, C5 #227 `858c50b7` et #230 `f15076f2`, guides #232 `b9771a1b` et audit #233 `393f5b20`. Aucun corpus réécrit, méthode C5 activée, audit L-CL-49 recommencé ou nouvelle figure promue. Les branches sources restent intactes.

## C0 sur la base réelle

Le baseline **d573d71a645661e553c64b207223de9f4dc141ce** reste la provenance historique de C0. Ses reçus `VALIDATION.json` et `TEST-OUTPUT.txt` sous `docs/le-chemin/c0/` restent historiques et ne qualifient pas le nouvel Android.

Le [contexte de réception](../../le-chemin/c0/INTEGRATION-CONTEXT.json) et le validateur courant vérifient séparément :

1. la filiation D → 9592afcb et les différences préexistantes ;
2. l'identité de toutes les données de proposition avec #226 ;
3. la neutralité runtime C0 contre **9592afcb**, et non contre D ;
4. le delta exact des cinq fichiers #234, contrôlé par source Git et SHA-256 ;
5. les deux contre-épreuves supplémentaires, épinglées par empreinte, et le refus de tout autre changement runtime suivi ou non suivi par Git.

Tous les arbres `src/main` sont identiques à la base de réception, sauf `data-local`. Son **unique fichier runtime différent est HealthPortableStore.kt**, exactement celui de #234. Les fichiers Compose, Copilote, IME, P4, moteur sportif, formats, KDF, manifestes, schémas et permissions sont inchangés. Le garde historique strict reste disponible et ses tests négatifs sont conservés ; une réception autorisée ne transforme pas ses anciennes preuves en nouvelles.

Inventaire : **42 capacités, six familles, 10 qualités, 203 exercices, 15 tests, neuf sports, 23 points d'entrée**. Couverture toujours **0 couverte / 22 partielles / 20 sans chaîne fiable**. Les **47 périmètres** et **une relation adapts_to** restent **PROPOSED**, les cinq soutiens restent PROXY. Protocoles associés et protocoles qualifiés restent séparés.

## Validations réellement exécutées

| Périmètre | Cas distincts reçus | Échecs / erreurs / ignorés effectifs |
|---|---:|---:|
| C0 Python, dont quatre nouvelles contre-épreuves de réception | 72 | 0 / 0 / 0 |
| Sécurité du scanner de dépôt, dont refus des valeurs/chemins non déclarés | 15 | 0 / 0 / 0 |
| JVM moteur : course, HYROX, placement/budgets/temps civil/DST et sauvegardes | 152 | 0 / 0 / 0 |
| data-local complet, dont archive chiffrée 17 cas | 37 | 0 / 0 / 0 |
| app-ui ciblé : sauvegardes/Santé/journal/Outdoor, P4, Copilote/IME et confidentialité | 84 | 0 / 0 / 0, par réunion décrite ci-dessous |

**La première campagne consolidée n'est pas verte : 273 cas exécutés, un échec de fixture.** Le nouveau test d'annulation utilisait un flux vide : EOF arrivait avant le callback d'annulation. La fixture corrigée lève l'annulation à la lecture du flux ; les assertions sur l'identité primaire, la liste suppressed et le rollback sont inchangées. Aucun code de production n'a été modifié pour ce vert. Les **deux tests de cette classe ont été rejoués et réussis**. Les 84 cas app-ui reçus sont les **82 autres cas inchangés de la campagne initiale + ces deux cas corrigés**, pas une seconde suite complète verte. [Campagne initiale](INITIAL-GRADLE.txt) · [reprise ciblée](CLEANUP-FINAL.txt) · JUnit bruts sous `junit-initial/` et `junit-cleanup-final/`.

Les deux contre-épreuves démontrent : annulation conservée comme exception primaire avec l'échec de DROP en suppressed ; échec de DROP après lecture réussie propagé, reçu et table annulés par rollback, connexion réutilisable pour une restauration réussie. La source #234 indiquait honnêtement ce double échec comme non démontré ; il est maintenant testé à la frontière Framework SQLite.

Les campagnes couvrent succès et refus transactionnels, mauvais mot de passe, corruption/troncature, annulation après insertion, version incompatible, corrections personnelles, collisions d'identifiants, révision locale plus récente, consentements locaux, répétition et réouverture. Sport, Santé et Outdoor sont testés comme **trois archives distinctes**, sans transaction globale revendiquée.

Autres vérifications : rapport C0 `--check` et génération identique dans deux dossiers indépendants ; contrat Kotlin détaché **2.4.20 / JVM 17 compilé** ; calculateur C1 exact `e917de9b` en lecture seule, **200 cas et 47 sondes**, zéro CONSTRUIT. Ce contrôle structurel n'est pas un réalignement sémantique C1 ni une réception C2. [Sortie C0 actuelle](C0-TEST-OUTPUT.txt) · [reçu détaillé](VALIDATION.json).

Gradle 9.6.0 / JDK 17, tests Robolectric JDK 21, vérification stricte des dépendances. Snapshot isolé comparé aux 2 353 fichiers source/build décrits dans COMPILED-INPUTS ; les modules et tests ne sont pas exécutés depuis une autre branche. Variante Debug **sans SDK Samsung propriétaire optionnel**, Framework SQLite natif de Robolectric : aucune preuve SQLCipher JNI ou communication Samsung. Les autres tests app-ui sont compilés par Gradle mais **seuls les cas JUnit listés sont exécutés**. Pas de compilation ni d'exécution androidTest nouvelle. Les anciens 4 268 contrôles ne sont pas relancés.

## Reproduire

Un clone contenant les SHA D, ab790926, 4b9a9944, 9592afcb, b84738e3 et e917de9b est requis. Installer `tools/le_chemin_c0/requirements.txt` et disposer du SDK Android et des dépendances Gradle existantes. Choisir les chemins JDK 17/21 locaux sans changer les sources ; aucun SDK factice.

```sh
python3 tools/le_chemin_c0/report.py --check
python3 -m unittest discover -s tools/le_chemin_c0 -p 'test_*.py'
python3 tools/le_chemin_c0/check_c1.py --check
python3 tools/le_chemin_c0/compile_contract.py --gradle-user-home <cache-existant> --java <jdk17>/bin/java
./gradlew :data-local:testDebugUnitTest :engine-core:test \
  --tests '*EncryptedBackupTest' --tests '*PortableHealthBackupTest' \
  --tests '*CoachTest' --tests '*SportPlanner*Test' --tests '*RunningPrograms*Test' \
  --tests '*GripPrograms*Test' --tests '*Hyrox*Test' \
  :app-ui:testDebugUnitTest \
  --tests '*BackupRestoreReliabilityCampaignTest' --tests '*SportJournalBackupReliabilityCampaignTest' \
  --tests '*HealthRestoreCleanupTest' --tests '*HealthPortableRecoveryTest' --tests '*HealthPortableRoundTripTest' \
  --tests '*RepositoryRestoreSafetyTest' --tests '*RestoreSafetyAuditTest' \
  --tests '*OutdoorTraceBackupTest' --tests '*OutdoorTraceRestoreJourneyTest' --tests '*OutdoorTraceContinuityTest' \
  --tests '*BackupConvergenceSafetyTest' --tests '*EncryptedBackupIntegrationTest' \
  --tests '*AssistantConversationLayoutTest' --tests '*AssistantLifecyclePlatformTest' --tests '*AssistantThreadPlatformTest' \
  --tests '*AssistantContextV2*' --tests '*WeekReview*' --tests '*WeeklyActionsP4Test' \
  --tests '*HealthWindowPrivacyTest' --tests '*AppLockJourneyTest' \
  --max-workers=2 --dependency-verification=strict --no-daemon --console=plain
```

La commande est celle de la campagne initiale, à rejouer désormais avec la fixture corrigée. Les filtres sans classe correspondante n'ajoutent aucun cas : notamment `CoachTest`/`GripProgramsTest` ne sont pas des suites reçues ici. Le détail réel des 152 cas moteur est dans le JUnit. La reprise exécutée ne sélectionnait que `*HealthRestoreCleanupTest`. `JAVA_HOME` désignait `/workspace/sport-toolchain/java17`, `SPORT_TEST_JAVA_HOME` `/workspace/sport-toolchain/java21`, `GRADLE_USER_HOME` `/workspace/sport-build/gradle-home` ; Gradle était exécuté dans le snapshot `/workspace/sport-build/programme-sport`, sans assemble ni signature.

## Limites, sécurité et qualification physique

- Aucun `/dev/kvm` ni appareil ADB attaché : **aucun nouveau scénario natif exécuté**. La recette clavier/P4 API 34 du run **40779659170**, code **6baeba76**, reste historique. Elle n'est pas réattribuée au correctif Santé. Les 33 cas hôte Copilote/P4 correspondants ont été rejoués dans les 84 cas ci-dessus.
- SQLCipher réel, Galaxy, mort de processus matérielle, stockage plein et restauration multi-thread restent à qualifier. Le volume Santé testé ici est **10 000** enregistrements ; le test 20 000 de l'ancienne #231 n'est pas porté. Les verrous SQLite historiques PHANTOM-02 et la décision SEC-O2 ne sont pas clos par ces tests.
- Aucun format, chiffrement, KDF, clé, permission sensible, schéma, signature ou sauvegarde système modifié. Pas de nouvelle APK, Preview ou Release ; aucune fusion main ni écriture sur les branches sources.

**Procédure Galaxy future, sur une construction contenant ce correctif lorsqu'elle sera autorisée :**

1. Lecture sans écriture métier : parcourir semaine/revue/P4 existant, ouvrir les preuves, afficher une conversation existante, ouvrir puis fermer un aperçu sans confirmer. Consulter les listes Santé et Outdoor dans leurs consentements locaux existants. Un changement de consentement n'est pas un simple parcours de lecture.
2. Brouillon non envoyé : clavier, rotation, 200 %, Retour et reprise de section. L'envoi sauvegarde une conversation ; l'export crée une archive sensible. Ces deux actions passent dans la phase de test, avec données synthétiques.
3. **Uniquement sur un journal et un magasin Santé/Outdoor de test**, conserver un état avant puis exporter les trois archives séparément. Modifier localement un fait, une correction et un consentement ; tenter mauvais mot de passe, fichier altéré/tronqué, annulation et version incompatible. Vérifier refus, absence de reçu de succès et faits locaux conservés, après réouverture.
4. Restaurer une archive valide, puis la même à nouveau ; vérifier révisions, tombstones, corrections, consentements locaux et absence de doublons. Injecter un conflit d'identifiant et un état local plus récent : le journal sportif refuse le conflit, Santé conserve sa tête récente selon son contrat. Contrôler chaque magasin séparément.
5. Sur cette même construction de test, relire la revue, effectuer aperçu → confirmation P4 → reçu → annulation, puis clavier/Retour du Copilote. Toute confirmation, import, correction, restauration et début/fin d'activité reste réservée au journal de test. Documenter TalkBack, SQLCipher et interruptions physiques séparément ; l'APK historique ne prouve pas le nouveau nettoyage.

## Questions exactes pour Claude et raccord C1

1. Quels objets des [47 périmètres](../../le-chemin/c0/SCOPES-SUBMISSION.md) approuves-tu, modifies-tu ou demandes-tu de subdiviser, au vu de leurs définitions, conditions, protocoles et limites ? Aucun statut ne changera sans ta décision explicite.
2. Acceptes-tu, refuses-tu ou limites-tu davantage l'unique `adapts_to` de `energy.aerobic_base:flat_running_performance:modality_run` vers `energy.aerobic_base:field_running_proxy:modality_run` ? La proposition n'établit aucune équivalence de protocole ni couverture effective.
3. Quelles conditions encore inconnues de terrain, charge ou population doivent être précisées avant une éventuelle approbation ? Elles restent des inconnues, jamais des jokers.
4. Après le rapprochement sémantique par GrokBot des [202 candidats C1](../../le-chemin/c0/C1-MAPPING.md), lesquels des 108 sans candidat M4 nécessitent un nouveau périmètre, une facette ou une demande d'ajout versionnée selon D-05/D-07 ? Aucun sens n'est réannoté par l'intégrateur.

Contrats C1 stables : `proposals/le-chemin/c0-v1/{ontology,bindings,solver-registry,scopes}.proposal.json` ; listes de protocoles associés et qualifiés distinctes ; correspondances candidates séparées dans `c1-scope-mapping.proposal.json`. C1 reste propriété de GrokBot. Aucune lecture de PROPOSED ne prouve CONSTRUIT.

**C0 demeure documentaire** (`runtime_enabled=false`, `dispatch_enabled=false`, adaptateurs `NOT_IMPLEMENTED`). **C2 reste fermé** : seule la condition d'intégration C0 est satisfaite par ce lot ; le réalignement sémantique C1 et l'accord explicite de Claude restent nécessaires. Aucune interface Ambition avant C6 et sa revue esthétique.
