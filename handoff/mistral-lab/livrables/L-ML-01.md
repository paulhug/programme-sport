# L-ML-01 — Moteurs familles 1 à 5 (Coach, Course, Force, HYROX, Multisport)

- Identifiant : L-ML-01
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : 01–05
- Fonctionnalité ou anomalie : moteurs de prescription sportive adaptative, multi-objectifs, multisport ; base de toutes les familles suivantes.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-2027`
- SHA : `881530f13a49f7563c0cc949b82688b51b01a980`
- PR : https://github.com/paulhug/programme-sport-lab/pull/4
- Dépendances : aucune (fondation).

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/*.kt` | 131 moteurs (Coach, RunningPrograms, Progression, HyroxPrograms, MultisportContract, SessionReducer, Journal, etc.) |
| `engine-core/src/test/kotlin/com/programmesport/*.kt` | 128 suites (1 245 tests au checkpoint 39) |
| `docs/evidence/mistral-sport/LIVRAISON-FINALE-FAMILLES-1-5.md` | livraison finale, états par famille |
| `docs/evidence/mistral-sport/MATRICE-FAMILLES-1-5.md` | matrice fonctionnelle |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `:engine-core:test` au cp39 (exécution historique Work) | oui | oui | 1 245/1 245 (rapportée par Work, non rejouée par Mistral Lab) |
| `:engine-core:test` au SHA `2e6cba8` (12 octobre 2026, exécution Mistral Lab, JDK 17 + Gradle 9.6.0) | oui | oui | 1 415/1 415 — inclut les moteurs de ce lot, non régressés |

Niveau : JVM uniquement. Robolectric, instrumentation, émulateur, Galaxy : non exécutés.

## Limites

- Ce lot seul ne s'intègre pas : les familles 7–15 (L-ML-02, L-ML-03) s'appuient dessus.
- SPORT-S-01 et SPORT-S-02 (digest) ont été corrigés sur `mistral/sport-hardening-2027` à `2e6cba8` (voir L-ML-04) — ce SHA `881530f` porte encore les défauts.

## Anomalies ouvertes sur ce SHA

- SPORT-S-01 (séparateur `§` du digest) — corrigé à lab `2e6cba8`, non réauditée ici.
- SPORT-S-02 (`exerciseTarget` absent du digest, 60 kg/65 kg) — corrigé à lab `2e6cba8`, non réauditée ici.

## Instruction d'intégration

Ne pas intégrer ce SHA seul. Le durcissement L-ML-03/L-ML-04 contient les correctifs SPORT-S-01/02 et 11 familles. Cursor branche sur `mistral/sport-hardening-2027` si l'audit qualifie L-ML-04.

## Extrait éventuel

aucun extrait
