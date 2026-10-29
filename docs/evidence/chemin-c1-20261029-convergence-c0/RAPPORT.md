# LE CHEMIN — Convergence sémantique C1 ↔ C0 M1–M6 (2026-10-29)

Base : PR #225 `e917de9b` (C1). C0 lu en lecture seule : PR #226 `4b9a99442e4a4a98406ca097a882d9b85ac0419f` (instantané `tools/assistant-bench/corpus/chemin-c1/c0-alignment/snapshot-c0-4b9a9944/`, sha256 + blob git vérifiés). Décisions Claude lues sur #209 `9592afcb` (`docs/le-chemin/DECISION-CLAUDE-C0-C1.md`).

**Aucun périmètre approuvé, C0 non intégré, corpus non migré, C2 non démarré.** « ALIGNE » = candidat sémantiquement correct en attente de Claude.

## Résultats

| | Valeur |
|---|---|
| Ambitions / adverses | 200 / 40 (empreintes manifest inchangées) |
| Exigences alignées cas par cas | 583 (554 déterminantes, 29 non déterminantes) |
| ALIGNE | 27 (21 ambitions) |
| A_REVOIR | 35 |
| NON_ENREGISTRE | 521 — périmètre absent 349, facette manquante 60, conditions incompatibles 52, ambiguïté 35, arbitrage Claude 25 |
| 108 groupes Codex UNREGISTERED | 103 confirmés non enregistrés ; 5 candidats manqués par Codex (Cooper/navette, course route, HYROX) ; nature dominante : périmètre absent 64, arbitrage Claude 23, facette manquante 13, ambiguïté 4, conditions incompatibles 2, aucune (tout aligné/à revoir) 2 |
| 94 groupes Codex REVIEW_REQUIRED | 79 : tous candidats rejetés ; 15 : partiellement retenus ; 210 des 226 paires (groupe × candidat) rejetées |
| 47 périmètres M4 | 27 offre seulement, 9 mesure de demande, 10 contexte de demande, 1 incohérent |
| Rejeu D-06 sur registres réels | 200 HORS_CHAMP (corpus tel quel, ALIGNE substitués, ALIGNE+A_REVOIR substitués) |

## Cas discriminants

- **Suspension vs préhension** : grip_endurance:bodyweight_dead_hang ALIGNE pour 121 seulement ; aucune exigence grip_strength alignée (périmètre auto-contradictoire, CL-02).
- **Plat vs trail** : flat_running_performance réservé aux courses route à distance standard ; trail/montée → NON_ENREGISTRE, aucun transfert.
- **Course vs natation/vélo** : aucun périmètre énergie natation/vélo ; égalité exacte des facettes dans le calculateur.
- **Puissance gestuelle vs anaérobie** : 6 exigences, toutes NON_ENREGISTRE, distinctes (P-19 / P-20).
- **Techniques vs qualités** : jamais de candidat skill.* pour une qualité ni l'inverse (validateur).
- **Charge portée vs endurance de portage** : 19 exigences, toutes NON_ENREGISTRE, séparées (P-11 / P-12).

## Calculateur (D-06)

Défauts corrigés dans `seal_calc.py` : CONSTRUIT obtenu par une chaîne/nom de fichier, un objet partiel ou une clé hors contrat ; pas de croisement avec l'audit M6 ; pas de protocole qualifié exigé ; facettes laxistes (demande sans facette acceptée) ; audit non chargé ; adapts_to inter-modalité approuvé évalué avec les facettes de la demande (faux négatif). Preuve : `OLD-VS-NEW-CALC.json` (7 divergences de l'ancien calculateur sur 35 cas synthétiques, 0 pour le nouveau).

## Commandes et résultats

| Commande | Résultat |
|---|---|
| `python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py` | ok (VALIDATE-CORPUS.json) |
| `python3 tools/assistant-bench/corpus/chemin-c1/replay.py <dossier>` | 200 HORS_CHAMP (REPLAY.json) |
| `python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test --report …` | ok True (SEMANTIC-SELFTEST.json) |
| `python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/validate_alignment.py` | ok, 583/583, 5 blobs git vérifiés |
| `python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/replay_c0_snapshot.py <dossier>` | ok, 3 × 200 HORS_CHAMP |
| `python3 tools/assistant-bench/corpus/chemin-c1/c0-alignment/test_c0_alignment.py` | 12 tests OK |
| `./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest' --offline` | BUILD SUCCESSFUL, 1 test, 0 échec |

Détail complet : `tools/assistant-bench/corpus/chemin-c1/c0-alignment/ALIGNMENT.md`.
