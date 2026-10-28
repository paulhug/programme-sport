# Corpus C1 — Le Chemin (juge futur de C2)

Décisions Claude **D-06** / **D-07** (relais **CW-UX27-012**).

## Ce que C1 est

- 200 ambitions + 40 adverses = **240 cas** versionnés.
- Capacités alignées sur les ids C0 (facettes / `skill.unmapped`) ; archétypes encore `prov:*`.
- Sceau **calculé** : `sealCeiling` (plafond humain) + `requiredScopes` (périmètres demandés).
- Schéma, QC, rejeu et évaluation sémantique déterministes.

## Ce que C1 n'est pas

- **Pas** une intelligence C2, ni AmbitionSpec runtime, ni activation C0.
- **Pas** de sceau technique manuscrit (`CONSTRUIT`/`ADAPTE` interdits comme `sealCeiling`).
- **Pas** de registre M4 inventé : les scopes sont `unregistered:*` tant que Codex n'a pas publié M4.
- Les fixtures sont des sorties synthétiques pour prouver que le juge discrimine.

## Rejeu local

```bash
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028/RECEPTION-FINALE-D06-D07
python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test \
  --report docs/evidence/chemin-c1-20261028/RECEPTION-FINALE-D06-D07/SEMANTIC-SELFTEST.json
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

## Ontologie

Voir [ontology-alignment.md](ontology-alignment.md). Rapport cas par cas :
`docs/evidence/chemin-c1-20261028/RECEPTION-FINALE-D06-D07/MIGRATION-CASE-REPORT.md`.

## Contrat calculateur (D-06 / M5 / M6)

`seal_calc.py` lit `solvers[].supports[]` (`capacity_id`, `support_kind`, `scope_id`). CONSTRUIT exige méthode + test nommé du périmètre. Sans M4 → HORS_CHAMP. Fixtures SYNTHETIC sous `fixtures/seal-calc-synthetic/` (non-produit).
