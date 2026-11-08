# Manifeste des sources

`manifest-01.jsonl` .. `manifest-04.jsonl` : une source par ligne (URL, empreinte SHA-256, langue, statut de droits, dates de l'auteur).

Pour reconstituer `manifest.json` :

```sh
python3 tools/merge_manifest.py sources
```
