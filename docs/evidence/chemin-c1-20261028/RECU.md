# Récu C1 — phase A (cibles / eval)

Date (Europe/Paris) : 2026-10-28

## Commandes

```bash
python3 tools/assistant-bench/corpus/chemin-c1/validate_corpus.py
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028
python3 tools/assistant-bench/corpus/chemin-c1/evaluate_semantic.py --self-test --report docs/evidence/chemin-c1-20261028/SEMANTIC-SELFTEST.json
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

## Empreintes

- ambitions: `9e34628d0486435257f933a2cf1c187890cda5c9bd8a3778a1db3bce08ccd743`
- adverses: `39de5f94ce0c976ae347e48dcbfba9b5b6e16ae42dd41603aef6d3a03920e423`
- evaluatesC2: false
- sealsProvisional: true
- empty-string targets: 0
