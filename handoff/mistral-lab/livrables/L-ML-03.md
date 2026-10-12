# L-ML-03 — Durcissement des 12 familles, cycle 3 corrigé (compilation + 30 échecs)

- Identifiant : L-ML-03
- Date : 2026-10-12
- Agent : Mistral Lab
- Famille : 01–13 (transversal)
- Fonctionnalité ou anomalie : correction intégrale du cycle 3 — 18 erreurs de compilation et 29 échecs réels corrigés par exécution ; 8 scénarios inter-familles A–H ; 5 défauts moteur trouvés par l'exécution.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : `mistral/sport-hardening-2027`
- SHA : `91d7f06` (ce SHA complète `1dcf7cd` déjà cité au registre)
- PR : https://github.com/paulhug/programme-sport-lab/pull/6
- Dépendances : L-ML-01, L-ML-02.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `engine-core/src/main/kotlin/com/programmesport/*.kt` (modifications) | corrections : ChoiceFr.unit, smart-casts, cautions, fenêtre capteur s/ms, provenance capteur, exerciseProgress par exposition, reprise robuste, zones FC arrondies |
| `engine-core/src/test/kotlin/com/programmesport/*.kt` (modifications) | 96 noms backtick interdits corrigés, idiome assertNotNull JUnit4, séquences réalistes du réducteur |
| `docs/evidence/mistral-sport/CYCLE3-EXECUTION-REELLE.md` | compte rendu d'exécution (première exécution réelle) |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `./gradlew :engine-core:test :domain-model:test :content:test` à `91d7f06` (JDK Temurin 17.0.9+9, Gradle 9.6.0) | oui | **oui** | **1 510/1 510, 0 échec** (engine-core 1 411, domain-model 96, content 3) |

Niveau : JVM. `sport-android-probe` non exécuté (SDK Android absent). Robolectric/instrumentés/Galaxy : non exécutés.

## Limites

- L'audit cycle 3 a bloqué `325a322` ; ce SHA est postérieur — il doit être réaudité avant toute intégration.
- Le chrono R4 (`RunningTest2027`) et le mode une main (R17, décision Claude) restent à assembler côté Cursor.

## Anomalies ouvertes sur ce SHA

- MA3 (compilation/échecs du SHA `325a322`) : corrigées ICI par exécution réelle ; la clôture appartient à Mistral Audit sur ce SHA.
- « Étape inactive » (registre Cursor) : reproduction identifiée — séquences de test irréalistes sans READY ; corrigées ; le réducteur lui-même est respecté.

## Instruction d'intégration

`git checkout mistral/sport-hardening-2027` (lab) — sources de référence des 11 familles + UI. Reproduction : `./gradlew :engine-core:test :domain-model:test :content:test` → 1 510/0. Cursor n'invente rien : les scènes pures (`*Scenes.kt`) calculent, les écrans (`docs/ui-deliverables/*.kt`) affichent. Les renommages registre sont appliqués (ActivityJournal2027, Backup2027, GoalForms2027, HealthSources2027).

## Extrait éventuel

aucun extrait
