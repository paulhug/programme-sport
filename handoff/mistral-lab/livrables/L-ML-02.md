# L-ML-02 — Extension moteurs familles 7, 9, 10 et 13 (santé, séances, calendrier, statistiques)

- Identifiant : L-ML-02
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : 07, 09, 10, 13
- Fonctionnalité ou anomalie : moteurs métier RecoveryAdvisor (récupération sans diagnostic), LiveSessionResume (reprise idempotente de séance), TrainingCalendar (planification sans dette), SportHistory (statistiques prévu≠réalisé).
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-extended-2027`
- SHA : `ee64333617a3a7906de90ecb462cbb717a8fb1b1`
- PR : https://github.com/paulhug/programme-sport-lab/pull/5
- Dépendances : L-ML-01 (`881530f`).

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/{SportHistory,RecoveryAdvisor,TrainingCalendar,LiveSessionSupport}.kt` | 4 moteurs purs |
| `engine-core/src/test/kotlin/com/programmesport/{SportHistoryTest,RecoveryAdvisorTest,TrainingCalendarTest,LiveSessionSupportTest,FamiliesCrossTest}.kt` | 78 scénarios écrits |
| `docs/contracts/EXTENSION-FAMILLES-7-9-10-13.md` | contrats d'intégration |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| Suites de ce lot à ce SHA | oui (78) | non (sandbox sans JDK à l'époque) | non exécuté |
| Mêmes moteurs corrigés et rejoués à lab `2e6cba8` | oui | oui | vert — 1 415/1 415 engine-core |

Niveau : JVM. Aucun test Android.

## Limites

- Ce SHA est historique : le cycle 3 de Mistral Audit a trouvé 18 erreurs de compilation et 30 échecs, corrigés dans L-ML-03/L-ML-04. Ne pas intégrer ce SHA seul.
- Les moteurs ont été durcis après (9 anomalies corrigées à lab `ba1fc85`).

## Anomalies ouvertes sur ce SHA

- MA3 (compilation + 30 échecs) — corrigés à lab `91d7f06` (L-ML-03), non réaudités sur ce SHA-ci.

## Instruction d'intégration

Ne pas intégrer. Le contenu corrigé et exécuté est dans L-ML-04 (`mistral/sport-hardening-2027`).

## Extrait éventuel

aucun extrait
