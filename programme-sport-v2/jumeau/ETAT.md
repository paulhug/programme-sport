# État du jumeau physiologique — avancement

| Étape | Statut | Tests | Commit |
|---|---|---|---|
| 1. Lecture du journal et des types (`domain-model`, `engine-core`) | faite | — | (aucun, lecture) |
| 2. `METHODES.md` (méthodes sourcées avant de coder) | faite | — | `09070f38` |
| 3. Charge par séance | faite | 12/12 verts (`run-tests.sh`) | `fbf5e069` |
| 4. Forme, fatigue, équilibre | faite | 23/23 verts (`run-tests.sh`) | `72d6673e` |
| 5. Récupération du jour | faite | 41/41 verts (`run-tests.sh`) | `1f5641d6` |
| 6. Recommandation et incertitude | faite | 55/55 verts (`run-tests.sh`) | ci-dessous |

Exécution des tests : `tools/v2/harness.sh build` compile `main:physiology-v2` puis échoue
sur la compilation des tests de `experience-2027` — défaut préexistant de la branche
(`PedagogyTest.kt` référence `com.programmesport.visual`, absente des dépendances de banc
de ce module), reproduit sans mes changements. `physiology-v2/run-tests.sh` reprend alors
exactement les commandes du banc (`tests()` et `run_tests()`, mêmes jars et options) pour
ce module seul, avec le `main` compilé par le banc officiel.

Décisions prudentes : `QUESTIONS.md`. Méthodes et sources : `METHODES.md`.
