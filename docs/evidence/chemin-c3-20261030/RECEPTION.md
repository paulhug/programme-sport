# Réception C3 « Situer » — candidat opérationnel, désactivé

Le lecteur C3 fonctionne sur le journal existant et les fixtures synthétiques, avec provenance, inconnus, comparaison prudente, bornes et sélection déterministe de zéro à trois questions. **Aucune activation dans le parcours utilisateur, aucune interface, aucun programme généré.** Le contrat reste candidat et non normatif jusqu'à adoption de Claude.

Branche initiale locale : `work`, `6ee2667334388ebfe9e76425cd7f994ee133f715`, propre. HEAD central réellement récupéré : `codex/integration-experience-190-20261027` à **`21e629feeecd71e37036f60b94690ab37b106e4e`**, #209 toujours brouillon. Branche de mission : **`codex/chemin-c3-capacity-state-20261030`**. Code final qualifié : **`f877cb830292fcc21f33b062e0a4f5a4a0b89e1c`**. Le commit portant ce reçu ajoute seulement documentation et preuves ; son HEAD documentaire est le HEAD final à relever dans Git/PR. Aucun merge. Les HEAD centraux et Claude ont été revérifiés avant réception, inchangés depuis le contrôle initial consigné dans ARCHITECTURE.md.

## Production et contrats

Cinq fichiers créés dans `engine-core/src/main/kotlin/com/programmesport/` :

- `CandidateCapacityContracts.kt` : sélections, contexte, états, preuves, questions/réponses et propositions de mesure typés.
- `CandidateCapacityRegistry.kt` : lecture explicite des propositions C0, sans chargement actif ou dispatch.
- `CandidateCapacitySources.kt` : projection des faits admis P8, avec conditions de tests, séries et provenance.
- `CandidateCapacityReader.kt` : lecture, comparaison, bornes, fraîcheur explicite, invalidation par reconstruction et garde des protocoles existants.
- `CandidateCapacityQuestions.kt` : règles de valeur, classement stable et conséquences limitées à l'évaluation.

Deux fichiers existants modifiés : `SelfModel.kt` ajoute seulement `readCandidateCapacities` ; `SelfCompute.kt` expose en internal la fonction de restrictions déjà existante, sans changer sa logique. **1 373 fichiers de production existants restent identiques**, ainsi que **157 fichiers documentaires C0/C1/C5** contrôlés. [Inventaire, empreintes et statuts exacts](PRODUCTION-INVENTORY.json).

Contrats publics et politique complète : [ARCHITECTURE.md](ARCHITECTURE.md). Réutilisés : SelfJournal/Input, SourceRef, SelfCompute.prepare sans Coach, HealthGate, SelfDedup/Deduplication, revisionIndex et SelfCompute.constraints ; BenchmarkReducer.validResult pour les résultats, et BenchmarkPlanning pour les prérequis si un futur périmètre est approuvé. SelfLife, SelfContracts et SelfRevision sont conservés. Les exemples discriminants n'ajoutent aucune branche propre à une ambition. Les transferts C0 et les PROXY ne deviennent jamais des mesures de capacité.

Le temps 3 de l'Atelier pourra consommer directement `CandidateCapacityReport.states`, les preuves détaillées, restrictions, questions utiles/différées et statuts des mesures. Le Corps numérique et les cartes vivantes pourront lire ce même modèle. Le futur hôte devra exécuter sur worker, retirer les rapports sur toute révision/confidentialité/fermeture et vérifier la révision avant publication ; aucun hôte ou cache Android n'est raccordé dans cette mission.

## Qualification réellement observée

Commande complète et configuration exacte : [REPRODUCTION.md](REPRODUCTION.md). Source finale, compteurs par classe et empreintes des XML : [VALIDATION.json](VALIDATION.json). Sortie Gradle : [HOST-TEST-OUTPUT.txt](HOST-TEST-OUTPUT.txt).

| Campagne | Résultat |
|---|---:|
| engine-core complet, réexécuté sur `f877cb83` | **1 993 tests, 0 échec, 0 erreur, 0 ignoré** |
| dont C3 | **42 tests** : 40 discriminants et 2 exports/bancs |
| domain-model complet | 114 verts sur `53e87850`, module identique ; tâche réutilisée UP-TO-DATE au final |
| content complet | 3 verts sur `53e87850`, module identique ; tâche réutilisée UP-TO-DATE au final |
| Total JVM distinct correspondant au code livré | **2 110 verts** ; les répétitions de développement ne s'ajoutent pas |
| C1 alignement | **20/20**, 0 ignoré |
| Validation corpus C1 | **200 ambitions + 40 adverses**, aucune erreur structurelle, aucune évaluation C2 |
| C0 sur source C3 | **82 tentés : 78 verts, 1 échec et 3 erreurs**, verrou historique de réception |
| C0 sur base centrale `21e629fe` | **82/82**, rapport versionné à jour |
| Android/instrumentation/Galaxy | Non exécutés ; aucune qualification déduite |

Les quatre cas C0 refusent explicitement les nouveaux fichiers C3, hors allowlist de leur reçu historique. Le témoin détaché et les sorties complètes sont joints ; aucune assertion, empreinte C0, statut ou allowlist n'est affaibli. Une future réception du delta sur la centrale exige un reçu explicite suivant la procédure existante. Les erreurs de premier démarrage (répertoire Android en lecture seule, cache incomplet, commits Git historiques absents) ont été résolues par configuration des chemins, téléchargement normal des dépendances et récupération des références ; aucun code de garantie n'a changé.

Couverture C3 : vide, premier test/séance, répétitions, contradictions de même date, import redondant, identifiant ambigu, correction, suppression/tombstone/exclusion, Santé absent/accordé/révoqué, DST printemps/automne, autre fuseau injecté, ancien/récent avec règle de fixture, matériel/charge distincts, Cooper/5 km/VO₂/seuil, suspension/préhension, HRV/HRR, modalités et terrains, facettes/capacités inconnues, M4 PROPOSED, PROXY sans qualification, protocole absent, zéro à trois questions et dépassement classé, « Je ne sais pas », absence de mutation/activation. Trente permutations déterministes complètent les cas explicites.

## Défauts reproduits et corrigés dans le candidat

Deux défauts du premier candidat `53e87850`, **pas des défauts historiques déclarés résolus** :

1. Une activité contenant plusieurs séries pouvait contourner `maxRecords` puisque seules les lignes de premier niveau étaient comptées. `recordBudgetIncludesNestedSeriesAndSourceRecords` échoue avant correction ; le budget compte désormais séries et sources imbriquées et refuse les faits au dépassement.
2. Un fuseau injecté différent du réglage du journal ne s'appliquait pas aux restrictions P8. `injectedZoneAlsoAppliesToReusedP8Restrictions` échoue avant correction ; la préparation P8 reçoit maintenant le fuseau injecté, sans mutation du réglage canonique.

[Contre-épreuve rouge : 2/2 échouent](development/red-bounds-zone.txt), [XML rouge](development/RED-CandidateCapacityReaderTest.xml), puis suite complète verte sur `f877cb83`. Les erreurs de compilation initiales de smart-cast intermodule ont été corrigées pendant le développement, sans diminuer de test existant.

## Coût mesuré sur hôte

Linux amd64, OpenJDK Corretto **17.0.20.1+10-LTS**, quatre processeurs disponibles, heap test max **512 MiB**, G1. Une préparation/collecte P8 par lecture, aucun cache C3, trois lectures complètes par taille, génération/chargement de registre hors temps ; fenêtre cinq ans, activités espacées de deux heures, détail limité à 64 preuves par capacité. Le déterminisme des trois résultats est asserté. [Données exactes et pics par pool JVM](performance.json).

| Activités | Médiane de 3 lectures | Delta de tas retenu après GC |
|---:|---:|---:|
| 0 | 0,35 ms | 39 608 octets |
| 1 | 0,36 ms | 5 960 octets |
| 100 | 3,24 ms | 78 104 octets |
| 1 000 | 18,33 ms | 111 632 octets |
| 10 000 | **122,86 ms** | **114 024 octets** |
| 20 000 | **182,69 ms** | **119 448 octets** |

Le delta après GC est bruité et ne représente pas les allocations transitoires. À 20 000 activités, les pics observés des pools sont Eden 99 614 720, Old 116 935 544 et Survivor 13 631 488 octets ; **ces pics ne sont pas simultanés, leur somme n'est pas un pic de mémoire du processus**. Aucun chiffre Galaxy, pic RSS, IO Santé ou performance de rafale d'imports simultanés n'est inventé. Les valeurs de la table sont arrondies ; le JSON conserve chaque échantillon.

## Cinq démonstrations

Demandes structurées C1 conservées, y compris leurs `unregistered:*`, aucune implémentation C2. Tous les résultats détaillés et leurs sources : [demos.json](demos.json). Les mesures du journal synthétique sont une sortie de course et des résultats 5 km/suspension ; ils ne prouvent pas les aptitudes manquantes.

| Demande | Lecture C3 obtenue |
|---|---|
| Marathon de Paris en 3 h 15 l'an prochain | 5 capacités, 5 indicateurs reliés (sortie/5 km), inconnus de capacité conservés ; périmètres C1 non enregistrés, seuil/VO₂ non mesurés, 5 questions différées |
| Réussir le grand écart facial | 4 tuples, abduction/flexion distinguées ; aucune amplitude mesurée ni protocole pertinent qualifié, 4 questions différées |
| Terminer la Diagonale des Fous dans deux ans | 7 capacités, 2 indicateurs de course conservés ; aucune preuve de dénivelé, descente, nuit ou endurance ultra comparable, 7 questions différées |
| Tenir une minute en apnée | 3 capacités inconnues ; aucun protocole opérationnel proposé et aucune séance d'apnée, 3 questions différées |
| Me mettre au kitesurf cet été | 5 capacités, 3 indicateurs conservés dont suspension, sans force maximale de préhension déduite ; `skill.unmapped:kitesurf` inconnu, 5 questions différées |

**Zéro question posée dans ces cinq lectures** : l'utilité d'une réponse pour un chemin n'est pas démontrée avec ces exigences non enregistrées. Aucune proposition de mesure opérationnelle ne contourne ces périmètres. Les autres fixtures démontrent séparément une, deux, trois questions de comparaison utiles, le classement au-delà de trois et zéro question face à une mesure actuelle et comparable sous politique de test explicite. L'absence de proposition est un résultat recevable, pas une mesure manquante inventée.

## Décisions encore fermées

Les 47 M4 restent PROPOSED, relation candidate non approuvée, cinq M6 PROXY et audit de qualification vide ; C0/C1/C5 documentaires, C2 CLOSED, C4 différé, runtime/dispatch=false et adaptateurs non autorisés NOT_IMPLEMENTED. PHANTOM-02 reste ouvert, SEC-O2 inchangée. Aucun changement de SQLCipher/Keystore/KDF/archive/signature/sauvegarde/permission/consentement, aucune Release, APK publique ou fusion main/intégration.

Questions à Claude, sans décision substituée : quels tuples M4 et protocoles approuver ; quelles règles sourcées de validité temporelle retenir ; comment enregistrer les exigences C1 et leurs facettes manquantes ; quelles conséquences de réponse seront démontrables dans C4 ; quelle adoption du contrat de lecture par ses surfaces. Détail et conditions d'intégration dans ARCHITECTURE.md. La qualification technique n'impose ni adoption produit, ni seuil de fraîcheur, ni ouverture des moteurs.
