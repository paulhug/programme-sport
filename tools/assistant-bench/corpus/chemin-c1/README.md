# Corpus C1 — Le Chemin (juge futur de C2)

Ce dossier contient le **corpus d'évaluation C1** défini par Claude
([LE-CHEMIN-PLAN-DIRECTEUR](../../../../docs/LE-CHEMIN-PLAN-DIRECTEUR.md) §7).

## Ce que C1 est

- 200 ambitions réalistes + 40 cas adverses = **240 cas** versionnés.
- Schéma, contrôle de qualité et **rejeu déterministe sans modèle**, utilisable en CI.
- Le **préalable indispensable** au développement de C2 : C2 sera jugé *plus tard* sur ce corpus.

## Ce que C1 n'est pas

- **Pas** une intelligence C2 exécutée.
- **Pas** un AmbitionSpec runtime, ni une garde de qualification produit, ni un LLM.
- **Pas** une évaluation de taux de réussite « ≥ 90 % » (critère de réception de C2).
- **Pas** de nouveaux programmes préfabriqués ni de changement de comportement de l'application.

## Fichiers

| Fichier | Rôle |
| --- | --- |
| `SCHEMA.md` / `schema.json` | Contrat des enregistrements |
| `ambitions.jsonl` | 200 ambitions |
| `adverses.jsonl` | 40 cas adverses |
| `manifest.json` | Compteurs + SHA |
| `validate_corpus.py` | QC |
| `replay.py` | Rejeu CI → `REPLAY.json` |
| `QC.md` | Rapport de couverture |

## Rejeu local (sans Gemma)

```bash
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

Rapport Gradle : `engine-core/build/reports/chemin-c1/replay.json`.

## Ontologie provisoire

Tous les identifiants d'archétypes et de capacités portent le préfixe `prov:` et
`provisional: true` jusqu'à validation Claude de l'ontologie v1 (lot C0 / relais CW-UX27-011).
