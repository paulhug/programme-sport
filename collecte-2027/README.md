# Collection éditoriale Expérience 2027 — branche `minimax/editorial-citations-5000-20261108`

Ce dossier contient la collecte éditoriale du collecteur **MiniMax** : 24 428 citations
culturelles sourcées, un index anti-doublons global, les outils qui les ont produites et
la preuve documentaire de chaque entrée.

Il est **entièrement additif** : rien ici ne touche le code de l'application, la V1
Android, la V2, la PR #285 ni les tests. Les entrées au format de l'application vivent
dans `data/lots/lot-NNN.app.jsonl` ; leur ingestion dans le corpus embarqué reste une
décision séparée, prise par un agent habilité.

## Contenu

| Chemin | Contenu |
|---|---|
| `data/lots/lot-NNN.app.jsonl` | entrées au schéma de l'application (ingestion directe) |
| `data/lots/lot-NNN.candidates.1.jsonl` et `.2.jsonl` | les mêmes entrées + provenance complète (`_p`) |
| `data/lots/manifest.json` | répartition par lot, plafonds appliqués, compteurs |
| `data/official-index.json` | index officiel déjà intégré à l'application (664 fiches) |
| `data/dedup-index.json` + `data/dedup-index/` | index global de dédoublonnage |
| `data/dedup-spec.json` | descripteur de reconstruction de l'index global |
| `sources/manifest-0N.jsonl` | les 981 sources : URL, SHA-256, langue, statut de droits |
| `docs/INPUT-FORMAT.md` | format d'entrée, règles de validation, régime des droits |
| `tools/` | la chaîne de production, rejouable de bout en bout |
| `reports/` | rapports de contrôle (validation, dédoublonnage, publication) |
| `HANDOFF-MINIMAX-20261108.md` | passation : compteurs, limites, commandes de reprise |

## Reprendre le travail

```sh
# 1. rejouer tout (sources → lots → contrôles)
sh tools/run_pipeline.sh      # campagne 1
sh tools/run_pipeline_c2.sh   # campagne 2

# 2. valider un lot contre les règles de l'application
python3 tools/collect.py verify --entries data/lots/lot-001.app.jsonl

# 3. re-vérifier les citations contre leurs fichiers sources
python3 tools/collect.py sources --candidates data/lots/lot-001.candidates.jsonl

# 4. rejouer le dédoublonnage global sur un nouveau jeu de candidats
python3 tools/collect.py dedup --spec data/dedup-spec.json --index data/dedup-index.json
python3 tools/collect.py dedup-check --index data/dedup-index.json \
    --candidates data/candidates.filtered.jsonl --out data/dedup-report.jsonl --admit-new

# 5. découpage en lots publiables (prochain lot : --first-lot 51)
python3 tools/collect.py lots --candidates data/candidates.filtered.jsonl \
    --report data/dedup-report.jsonl --per-author 120 --per-work 45 --first-lot 51

# 6. tests de l'outil de dédoublonnage
python3 tools/collect.py test

# 7. reconstituer le manifeste des sources
python3 tools/merge_manifest.py sources
```

Les scripts `tools/fetch_sources.py` (téléchargement) et `tools/extract.py`,
`tools/extract_plays.py` (extraction) reconstruisent les candidats depuis les sources
publiques ; `tools/augment_manifest.py` complète le manifeste (dates d'auteur, statut
de domaine public) ; `tools/publish.py` publie par paquets (limite du connecteur : ~500 Ko
par envoi).

## Principes tenus

- **Aucune citation inventée.** Tout texte vient d'un fichier public téléchargé, et
  l'offset dans ce fichier est enregistré.
- **Aucune source de moteur de recherche.** La preuve est le fichier local, avec son
  empreinte SHA-256.
- **Aucun doublon toléré.** L'index global est rejouable et les décisions sont motivées
  (identique, troncature, reformulation, traduction, amélioration documentaire).
- **Diversité encadrée.** Plafonds par auteur et par œuvre, contrôlés à la découpe :
  aucun auteur ne dépasse 2 % du corpus.
- **Droits vérifiés.** `PUBLIC_DOMAIN` seulement si l'auteur est mort depuis plus de
  70 ans ; sinon extrait court attribué.
