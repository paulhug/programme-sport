# Reçu C1 — corpus d'évaluation Le Chemin

Date (Europe/Paris) : 2026-10-28.

## Identité

- Branche : `grokbot/chemin-c1-corpus-20261028`
- Base : `b9fe3a78854ddc2d359841ffa242cb9d6df2ff26` (PR #209)
- Corpus : `tools/assistant-bench/corpus/chemin-c1/`
- Preuves : `docs/evidence/chemin-c1-20261028/`

## Compteurs validés

- Ambitions : **200**
- Adverses : **40**
- Total : **240**
- Démos §8 : c1-amb-001, c1-amb-002, c1-amb-003, c1-amb-004, c1-amb-005

## Empreintes

- ambitionsSha256 : `db521980dcd53d930b7433e89c3037ea208a7615cdfd3410cde1025270a6e152`
- adversesSha256 : `a9e821922a302f302b67c5a2527f210f0b53372ac2465fe08a2f7881e20eedd0`
- corpusFingerprintSha256 : `654914bf44018bf2665f6faa42bbfe6241086fd2d0b68c48b355ae1b210f3e14`
- reportSha256 : `918df5495e1d62d76c3dd1191a1e4e3cbbe1fe7d1d7c4aef389aaf2f5ebff4a7`

## Rejeu

```bash
python3 tools/assistant-bench/corpus/chemin-c1/replay.py docs/evidence/chemin-c1-20261028
./gradlew --dependency-verification strict :engine-core:test --tests '*CheminC1CorpusReplayTest'
```

`evaluatesC2` : **false**. Aucun modèle requis.

## Provisoire / hors portée

- Ontologie `prov:*` en attente de validation Claude (C0).
- C2 non lancé (pas d'AmbitionSpec runtime, pas de garde produit, pas de LLM d'ambition).
- Aucun changement de comportement application, P4, Santé, permissions, chiffrement, main, APK.

## Rapport Gradle

Fichier : `docs/evidence/chemin-c1-20261028/gradle-replay.json`

- ok : True
- totalCount : 240
- ambitionsSha256 : `db521980dcd53d930b7433e89c3037ea208a7615cdfd3410cde1025270a6e152`
- adversesSha256 : `a9e821922a302f302b67c5a2527f210f0b53372ac2465fe08a2f7881e20eedd0`
- corpusFingerprintSha256 : `654914bf44018bf2665f6faa42bbfe6241086fd2d0b68c48b355ae1b210f3e14`

Aligné avec le rejeu Python (`reportSha256` `918df5495e1d62d76c3dd1191a1e4e3cbbe1fe7d1d7c4aef389aaf2f5ebff4a7`).

