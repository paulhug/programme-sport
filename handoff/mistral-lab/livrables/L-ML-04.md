# L-ML-04 — SPORT-S-01 et SPORT-S-02 corrigés (digest des entrées)

- Identifiant : L-ML-04
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : 01–13 (transversal, décision `SportDecisions.inputsDigest`)
- Fonctionnalité ou anomalie : clôture corrective des deux anomalies bloquantes du registre — (SPORT-S-01) le séparateur `§` permettait à un id contenant `§` de fusionner avec le champ suivant ; (SPORT-S-02) `exerciseTarget` (charge visée) était absent de l'empreinte : 60 kg et 65 kg donnaient le même digest.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-hardening-2027`
- SHA : `2e6cba8acc3e7fcf65b050bd691ec587835d32d7`
- PR : https://github.com/paulhug/programme-sport-lab/pull/6 (HEAD actuel)
- Dépendances : L-ML-03 (`91d7f06`).

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/SportDecisions.kt` | digest : encodage longueur-préfixe par valeur (§ inambigu), `g-target:` inclut exercice/mesure/charge/reps/fenêtre/latéralité |
| `engine-core/src/test/kotlin/com/programmesport/DigestCollisionsTest.kt` | 4 contre-tests de non-régression |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `DigestCollisionsTest` — 60 kg ≠ 65 kg, évolution reps/perSide change le digest, id contenant `§` ne fusionne plus, déterminisme + sensibilité aux cibles | oui (4) | **oui** | 4/4 |
| Non-régression complète à `2e6cba8` | oui | **oui** | **1 514/1 514, 0 échec** (engine-core 1 415, domain-model 96, content 3) |

Niveau : JVM. Android : non exécuté.

## Limites

- La clôture formelle de SPORT-S-01/02 appartient à Mistral Audit sur CE SHA nommé (le registre l'exige).
- Les empreintes changent pour les journaux existants (encodage nouveau) : toute décision stockée avec l'ancien digest doit être recalculée — c'est le comportement de péremption voulu.

## Anomalies ouvertes sur ce SHA

- Aucune nouvelle. SPORT-S-01 et SPORT-S-02 : corrigées ici, clôture à l'audit.

## Instruction d'intégration

Ce SHA est le candidat unique pour l'assemblage des familles 1–13 + UI (il contient L-ML-01 corrigé, L-ML-02 durci, L-ML-03 exécuté, SPORT-S-01/02 corrigés). Après verdict Mistral Audit : `git checkout mistral/sport-hardening-2027` @ `2e6cba8`. Les tests se rejouent : `./gradlew :engine-core:test :domain-model:test :content:test` → 1 514/0.

## Extrait éventuel

aucun extrait
