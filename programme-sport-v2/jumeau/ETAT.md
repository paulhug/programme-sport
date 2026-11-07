# État du jumeau physiologique — avancement

| Étape | Statut | Tests | Commit |
|---|---|---|---|
| 1. Lecture du journal et des types (`domain-model`, `engine-core`) | faite | — | (aucun, lecture) |
| 2. `METHODES.md` (méthodes sourcées avant de coder) | faite | — | `09070f38` |
| 3. Charge par séance (sRPE, Foster 2001) | faite | 12/12 verts (`run-tests.sh`) | `fbf5e069` |
| 4. Forme, fatigue, équilibre (EWMA 7/42, Murray 2017) | faite | 23/23 verts (`run-tests.sh`) | `72d6673e` |
| 5. Récupération du jour (Plews 2013, Hirshkowitz 2015) | faite | 41/41 verts (`run-tests.sh`) | `1f5641d6` |
| 6. Recommandation et incertitude, façade `PhysiologyTwin` | faite | 55/55 verts (`run-tests.sh`) | `3eb79efc` |
| 7. Scénario 12 semaines et `EXEMPLES.md` | faite | 66/66 verts (`run-tests.sh`) | ci-dessous |

Décisions prudentes : `QUESTIONS.md`. Méthodes et sources : `METHODES.md`.
Journées types mot pour mot : `EXEMPLES.md`.

Exécution des tests : `tools/v2/harness.sh build` compile `main:physiology-v2` puis échoue
sur la compilation des tests de `experience-2027` — défaut préexistant de la branche
(`PedagogyTest.kt` référence `com.programmesport.visual`, absente des dépendances de banc
de ce module), reproduit sans mes changements. `physiology-v2/run-tests.sh` reprend alors
exactement les commandes du banc (`tests()` et `run_tests()`, mêmes jars et options) pour
ce module seul, avec le `main` compilé par le banc officiel.

**Fin : les sept étapes sont faites, tous les tests sont verts (66/66).
PR de relecture : #362 (`v2/jumeau-glm` → `v2/programme-sport-v2`), ouverte et non fusionnée.**
