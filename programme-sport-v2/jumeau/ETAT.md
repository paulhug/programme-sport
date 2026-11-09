# État du jumeau physiologique — avancement

## Revue de Claude, mission 3 (9 novembre 2026) : admise, avec cinq corrections

Le fond est admis : lignes de base personnelles, qualité de donnée écrite, fusion explicable,
calibration bornée et rejouée sans regarder le futur, une seule proposition, jamais de mot médical.
Corrections faites par Claude, tests verrouillés mis à jour (149/149 verts) :
1. « point(s) » → « 1,3 point » (pluriel à partir de 2).
2. « séance(s) suivante(s) non terminée(s) » → vrai accord.
3. Garder avec trois jours hors zone : le texte ne dit plus « dans ta zone habituelle ».
4. « Je ne sais pas » : raisons jointes sans points ni majuscules parasites.
5. METHODES §7 alignée sur le code : vote de charge plein à +100 % (QUESTIONS 33), pas +50 %.

## Mission 2 (terminée, fusionnée par la PR #363)

| Étape | Statut | Tests | Commit |
|---|---|---|---|
| 1. Correction des pluriels | faite | 69/69 verts | `9a02e807` |
| 2. Partie A — adaptateur lecture-seule du journal réel | faite | 84/84 verts | `9ef067bc` |
| 3. Partie B — atelier des futurs (simulation) | faite | 97/97 verts | `5ea16fac` |
| 4. `FUTURS.md` et ligne de fin | faite | verrous verts | `39166b1c` |

## Mission 3 (PROMPT-GLM-3.md) — signaux du corps, calibration, propositions

| Étape | Statut | Tests | Commit |
|---|---|---|---|
| A. Signaux du corps (lignes de base, qualité, fusion) | faite | 118/118 verts (`run-tests.sh`) | `a16006aa` |
| B. Calibration et `CALIBRATION.md` | faite | 128/128 verts (`run-tests.sh`) | `c929e02d` |
| C. Propositions et `PROPOSITIONS.md` | faite | 139/139 verts (`run-tests.sh`) | `2f54b3e3` |
| D. Robustesse | faite | 149/149 verts (`run-tests.sh`) | ci-dessous |

Seuils de robustesse mesurés sur le banc JVM (PROMPT-GLM-3 §5.D.1), test
`RobustnessTest` : évaluation complète d'une journée sur un journal de trois ans
(~6 600 mesures, ~624 séances) : **6 à 8 ms**, borne du test 1 500 ms ; calibration
complète (rejeu d'environ un an de matins) : **≈ 7 s**, borne 120 s. Aucun plantage
sur journal vide, séance unique, six mois de silence, retour de données, valeurs
aberrantes ; mêmes entrées, mêmes sorties (testé jusqu'à trois exécutions
consécutives et sur les trois ans).

**Fin de la mission 3 : les quatre parties sont faites, tous les tests sont verts
(149/149), les quatre documents (`EXEMPLES.md` complété, `CALIBRATION.md`,
`PROPOSITIONS.md`, `FUTURS.md`) sont verrouillés mot pour mot.
PR de relecture : #364 (`v2/jumeau-3-glm` → `v2/programme-sport-v2`), ouverte et
non fusionnée.**

Décisions prudentes : `QUESTIONS.md`. Méthodes et sources : `METHODES.md`.
Journées types : `EXEMPLES.md`. Comparaisons de futurs : `FUTURS.md`.

Exécution des tests : `tools/v2/harness.sh build` compile `main:physiology-v2` puis
échoue sur la compilation des tests de `experience-2027` (défaut préexistant de la
branche, connu) ; `physiology-v2/run-tests.sh` exécute les tests de ce module avec les
commandes exactes du banc.

**Fin de la mission 2 : les quatre étapes sont faites, tous les tests sont verts
(97/97), `FUTURS.md` et `EXEMPLES.md` sont verrouillés mot pour mot.
PR de relecture : #363 (`v2/jumeau-2-glm` → `v2/programme-sport-v2`), ouverte et
non fusionnée.**

## Mission 1 (terminée, fusionnée dans `v2/programme-sport-v2` par la PR #362)

| Étape | Statut | Tests | Commit |
|---|---|---|---|
| 1. Lecture du journal et des types (`domain-model`, `engine-core`) | faite | — | (aucun, lecture) |
| 2. `METHODES.md` (méthodes sourcées avant de coder) | faite | — | `09070f38` |
| 3. Charge par séance (sRPE, Foster 2001) | faite | 12/12 verts (`run-tests.sh`) | `fbf5e069` |
| 4. Forme, fatigue, équilibre (EWMA 7/42, Murray 2017) | faite | 23/23 verts (`run-tests.sh`) | `72d6673e` |
| 5. Récupération du jour (Plews 2013, Hirshkowitz 2015) | faite | 41/41 verts (`run-tests.sh`) | `1f5641d6` |
| 6. Recommandation et incertitude, façade `PhysiologyTwin` | faite | 55/55 verts (`run-tests.sh`) | `3eb79efc` |
| 7. Scénario 12 semaines et `EXEMPLES.md` | faite | 66/66 verts (`run-tests.sh`) | `45b37285` |

**Mission 1 finie : les sept étapes faites, tests verts ; PR #362 fusionnée.**
