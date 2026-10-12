# L-ML-09 — verdict Mistral Audit

- Lot : L-ML-09 (traçabilité des activités : 7 états, PARTIAL/ABANDONED, corrections), lab `mistral/sport-hardening-2027`
- SHA contrôlé : `321195fcea3d24340c053bd007963ee7bc28f8b9` (descendant de `68316e9`)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER** (couvert et dépassé par `525746d`, voir L-ML-10)

## Tests exécutés par l'audit (discriminants, à `525746d`)

| Suite | Tests | Échecs |
| --- | --- | --- |
| `ActivityTraceabilityTest` (7 scénarios du lot, dont décodage **JSON legacy** réel ligne 173-174) | 7 | 0 |
| `SportHistoryTest` (18 — consommateur journal/stats, non-régression) | 18 | 0 |
| `DataGuardTest` (10 — sauvegardes/restauration, non-régression) | 10 | 0 |
| `MultisourceActivitiesTest` 7/0, `RecoveryAdvisorTest` 17/0, `ExerciseProgressTest` 12/0 (consommateurs migrés) | 36 | 0 |

## Risques vérifiés au code (les 7 exigés par la mission)

1. **Séance abandonnée jamais comptée comme réussie** : `SessionReducer.activity()` — `s.stage == Stage.ABORTED && actual.isNotEmpty() -> PARTIAL`, `ABORTED -> ABANDONED` (le défaut historique « ABANDONED journalisée en COMPLETED » est corrigé à la racine, ligne 326-329).
2. **Séries réellement faites conservées en séance partielle** : `ActivityFacts.setsAreFacts` = COMPLETED ∪ PARTIAL — les séries validées avant abandon alimentent les volumes.
3. **Compatibilité des anciennes activités** : `ActivityState` étendu (7 états), `Activity.corrected` avec **rétrocompatibilité JSON legacy prouvée par test** (décodage d'un payload sans état).
4. **Séance jamais comptée réussie en PARTIAL** : `isCompleted` = COMPLETED seul ; `realizedActivities` exclut ABANDONED des volumes.
5. **`corrected`** : fait de traçabilité, ne change ni l'état ni les volumes (documenté in situ).
6. **Records/statistiques/récupération/prescriptions suivantes** : couverts par les tests L-ML-10 (ci-dessous) + non-régressions ci-dessus.
7. **14 consommateurs migrés** sans régression (toutes les suites consommatrices exécutées vertes).

## Conditions

JVM uniquement. À adopter via `525746d`.

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 10.*
