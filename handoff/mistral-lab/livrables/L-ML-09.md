# L-ML-09 — Traçabilité des activités (7 états + corrections)

- Identifiant : L-ML-09
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : 8/9 — journal et statistiques
- Fonctionnalité ou anomalie : défaut corrigé — une séance abandonnée était journalisée `COMPLETED` et comptée comme réalisée partout ; sémantique unique des 7 états d'activité (prévu, proposé, commencé, réalisé, partiellement réalisé, abandonné, annulé) + traçabilité des corrections.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : mistral/sport-hardening-2027
- SHA : 321195fcea3d24340c053bd007963ee7bc28f8b9
- PR : https://github.com/paulhug/programme-sport-lab/pull/6 (fiche en commentaire)
- Dépendances : L-ML-08 (`68316e9`), L-ML-06 (`1a3c230`) pour l'intent de la sécurisation abandon

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| domain-model/src/main/kotlin/com/programmesport/Model.kt | ActivityState étendu (7 valeurs), Activity.corrected |
| domain-model/src/main/kotlin/com/programmesport/ActivityFacts.kt | sémantique unique : isCompleted, setsAreFacts, isObserved, isIntent |
| engine-core/src/main/kotlin/com/programmesport/SessionReducer.kt | producteur : ABORTED+séries→PARTIAL, ABORTED→ABANDONED, sinon COMPLETED ; corrected |
| engine-core/src/main/kotlin/com/programmesport/SportLoop.kt | banc aligné sur le même contrat |
| 14 consommateurs (ExerciseProgress, EnduranceProgress, MultisportProgress, ProgressionStates, LongDistanceCalibration, PainTriage, AthleteProfile, CapabilityStates, AssistantNotices, AssistantSelectedContext, AssistantOrchestrator, PersonalAnalysis, JournalLookup, SportHistory, JournalScenes) | filtres migrés vers ActivityFacts |
| engine-core/src/test/kotlin/com/programmesport/ActivityTraceabilityTest.kt | 7 tests discriminants |
| docs/evidence/mistral-sport/TRACABILITE-ACTIVITES-L-ML-09.md | rapport : défaut, correction, preuves, contrats |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | SHA de rattachement | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- | --- |
| --- | --- | --- | --- |
| `./gradlew :domain-model:test :engine-core:test :content:test :map-v2:test :route-safety-v2:test :route-export-v2:test --rerun-tasks` | `321195f` | oui | oui | 1 586 tests, 0 échec, 0 erreur (7 nouveaux) |
| ActivityTraceabilityTest (7 tests : COMPLETED, PARTIAL séries comptées/séance non réussie, ABANDONED rien, corrected, volumes vs compteurs, libellés journal, sérialisation legacy) | `321195f` | oui | oui | 7/7 |

Niveau de preuve — trois niveaux distingués sans ambiguïté :
- **Preuve JVM (exécutée)** : les tests ci-dessus, sur les 6 modules JVM du dépôt lab.
- **Compatibilité Android (démontrée côté modèle, pas exécutée sur Android)** : sérialisation JSON rétro-compatible prouvée en JVM (décodage du JSON legacy sans les nouveaux champs) ; aucune migration de stockage requise (`corrected` a un défaut, les nouveaux états ne viennent que du producteur).
- **Validation Android réelle (NON effectuée)** : Robolectric, instrumentation, émulateur, Galaxy — non exécutés (SDK Android absent de l'environnement auteur) ; à la charge de Cursor après qualification.

## Fonctionnalités

- Implémentées : 7 états d'activité ; PARTIAL = abandon avec séries réelles (les séries alimentent les volumes, la séance ne compte jamais comme réussie) ; ABANDONED = rien compté, aucune dette ; `Activity.corrected` (rétro-compatible JSON legacy, prouvé par test de décodage sans le champ) ; libellés journal des 7 états + badge « corrigée » ; consommateurs volumes/compteurs/journal distingués via ActivityFacts.
- Absentes ou partielles : aucun écran modifié (périmètre moteurs) ; réception Android à préparer par Cursor (contrat : les consommateurs externes filtrant COMPLETED doivent distinguer volumes `setsAreFacts`, compteurs `isCompleted`, journal `isObserved`) ; sauvegarde/restauration et imports Android = contre-tests à la charge de Cursor sur matériel.

## Limites

- Les nouveaux états ne proviennent que de la traçabilité réelle (abandon/correction) ; aucune activité existante ne change d'état.
- SportLoop reste un banc de simulation, jamais un moteur de production.
- Anomalies ouvertes : aucune connue sur ce lot.

## Trois versions

- Dernière livrée : 321195fcea3d24340c053bd007963ee7bc28f8b9
- Dernière auditée : aucune (L-ML-04 `2e6cba8` est le dernier lot qualifié)
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : contre-vérification indépendante du SHA 321195f (commandes dans TRACABILITE-ACTIVITES-L-ML-09.md) ; préparation de la réception Android (contrat de compatibilité en préparation côté Mistral Lab).
- Responsable : Mistral Audit
