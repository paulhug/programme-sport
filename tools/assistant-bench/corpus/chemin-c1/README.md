# Corpus C1 — Le Chemin (juge futur de C2)

Ce dossier contient le **corpus d'évaluation C1** défini par Claude
([LE-CHEMIN-PLAN-DIRECTEUR](../../../../docs/LE-CHEMIN-PLAN-DIRECTEUR.md) §7),
qualifié sémantiquement (attentes discriminantes, provenance honnête, adverses contextuels).

## Ce que C1 est

- 200 ambitions réalistes + 40 cas adverses = **240 cas** versionnés.
- Schéma, QC, **rejeu structurel** et **évaluation sémantique** déterministes, utilisables en CI.
- Le **préalable indispensable** au développement de C2 : C2 sera jugé *plus tard* sur ce corpus.
- Table d'alignement `prov:` → C0 : [ontology-alignment.md](ontology-alignment.md).

## Ce que C1 n'est pas

- **Pas** une intelligence C2 exécutée.
- **Pas** un AmbitionSpec runtime, ni une garde de qualification produit, ni un LLM.
- **Pas** une évaluation de taux de réussite « ≥ 90 % » (critère de réception de C2).
- **Pas** de nouveaux programmes préfabriqués ni de changement de comportement de l'application.
- Les fixtures `semantic-control` sont des **sorties synthétiques** pour prouver que le juge discrimine — pas une preuve que l'IA fonctionne.

## Rejeu local (sans Gemma)

```bash
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028
python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test \
  --report docs/evidence/chemin-c1-20261028/SEMANTIC-SELFTEST.json
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

## Ontologie provisoire

Tous les identifiants d'archétypes et de capacités portent le préfixe `prov:` et
`provisional: true` jusqu'à validation Claude de l'ontologie v1 (lot C0 / relais CW-UX27-011).
