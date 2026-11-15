# HELPER-FULL-SWEEP — relance complète de la suite unitaire avant APK

Branche : `helper/full-sweep`, **rebasée** (21:27 CET) sur `origin/claude/sharp-knuth-ox64hf` @ `6e7ebda5d`
(contient `53b602b54` : narration-planning, P9 `e2355b136`, creation-drafts, glm-health P2/P4, P1/P2/P5 de Claude).
Toutes les exécutions Gradle sont préfixées `TZ=UTC`. Un test qui n'échoue qu'hors UTC est classé « défaut fuseau, non bloquant APK ».
Règles : code produit seulement, aucun test modifié ; une exécution Gradle à la fois (< 40 min) ; INTERDITS inchangés.

## Lots (nouvelle base)
Chaque classe app-ui est affectée au premier préfixe qu'elle contient (Health, Outdoor, Planning, Training, Ambition, Assistant, Goal, Program), le reste (565 classes) en 4 sous-lots.

| Lot | Statut | Tests | Échecs |
|---|---|---|---|
| domain/engine/data-local | à refaire | | |
| Health (91 classes) | fait (1392 s, recompilation complète) | 371 (3 @Ignore existants) | 0 |
| Outdoor | en cours | | |
| Planning + Training | à faire | | |
| Ambition | à faire | | |
| Assistant | à faire | | |
| Goal | à faire | | |
| Program | à faire | | |
| Reste 00–03 | à faire | | |

## Défauts fuseau (non bloquants APK)
- HealthPlatformStoreTest (6 tests, ancienne base) : `HealthDashboardProjectionStore.ensure()` enregistre la projection pour `ZoneId.systemDefault()`, le test lit en `ZoneId.of("UTC")`. Hors UTC : projection absente (« Required value was null », 455 lectures brutes). 25/25 sous `TZ=UTC`.

## Note — ancienne base `384978f84` (obsolète)
core 3356/0 ; Health 371/12 (P1, P2, P4, P5 + 6 fuseau) ; Outdoor 518/1 (OutdoorTraceRestore, env.) ; Planning+Training 109/4 (3 instables, 1 stable, corrigés par narration-planning absent) ; Ambition 178/2 ; Assistant 459/4 ; Goal 148/0.
Pistes relevées alors, à revérifier sur la nouvelle base :
- AssistantPlannedOccurrenceP4Test / AssistantDurableIntentJourneyTest « Cette proposition a déjà été confirmée ou retirée » : `interpretAssistant` date la demande avec `System.currentTimeMillis()` au lieu de l'horloge du Repository ; le 15/11 au soir, « déplace au 15 novembre à 18 h » est déjà passé → aucune revue proposée (bombe de date).
- AmbitionAssistantPhraseGuardTest : `AmbitionAtelierController.publish()` publie `creationInputReady` avant la scène restaurée (course entre fils).

## Échecs (nouvelle base)
| Module | Classe | Test | Message | Relance seule | Statut |
|---|---|---|---|---|---|

## Tableau final
_(en cours)_
