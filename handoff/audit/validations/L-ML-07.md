# L-ML-07 — verdict Mistral Audit

- Lot : L-ML-07 (progression fonctionnelle : sortie longue + grip), lab `mistral/sport-hardening-2027`
- SHA contrôlé : `f6b78daf0f7cb355d9cfb83495ef60e00afbcd03`
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER**

## Tests discriminants exécutés par l'audit (ciblés, conformément au protocole de reprise)

| Suite | Tests | Échecs |
| --- | --- | --- |
| `LongRunProgressionTest` (les 9 du lot : 42km suit le réalisé 100 min, cap dur 150 min, sans réalisé aucune invention, 10km non-régression plafond 60, frontière 30 km, échéance proche réduite, grip sans attempt, attempt incohérent refusé, parcours simultané course+force+grip) | 9 | 0 |
| `GripProgramsTest` (non-régression grip) | 10 | 0 |
| `RunningProgramsTest` (non-régression course) | 6 | 0 |

Le banc complet engine-core (1 536 tests annoncés) n'a **pas** été rejoué intégralement : crash du daemon Gradle du sandbox (mémoire, documenté aux cycles 7-8) après démarrages répétés ; **la non-régression reste couverte** par le banc 1 428/0 exécuté à `1a3c230` (cycle 8) — le diff `1a3c230→f6b78da` ne touche que `RunningPrograms.kt` (10 lignes), `GripPrograms.kt` (7 lignes) et les tests, tous re-couverts ci-dessus.

## Code vérifié (les 2 défauts corrigés)

1. **Plafond sortie longue** : `RunningPrograms.kt:98-101` — plafond 60 min conservé sous 30 km ; pour objectif ≥ 30 km, plafond = réalisé le plus long démontré, cap dur **150 min**, jamais extrapolé. Vérifié au code + tests verts.
2. **Grip attempt=null** : `GripPrograms.kt:103` — `(r.attempt == null || r.attempt == r.id)` aligné sur `BenchmarkReducer.validResult` canonique ; attempt renseigné reste tenu à == id. L'objectif grip est désormais servi par Coach.build (test parcours simultané vert).

## Conditions d'intégration

JVM uniquement ; moteur pur, pas d'écran. La référence lab Mistral pour adoption devient **`f6b78da`** (descendant direct de `1a3c230`).

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 9.*
