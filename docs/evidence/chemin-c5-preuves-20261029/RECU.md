# Reçu — C5 dossier de preuves (2026-10-29, Europe/Paris)

- Branche : `grokbot/chemin-c5-preuves-20261029`, empilée sur `grokbot/chemin-c5-recherches-20261028` (#227 @ `858c50b7`).
- Provenance figée : #226 `4b9a9944`, #230 `f15076f2`, #235 `02a564a8` (voir `tools/assistant-bench/corpus/chemin-c5-preuves/snapshot/PROVENANCE.json`).
- #209 a avancé de `9592afcb` à `113079b5`, puis à `70d70d49` (vérifié le 2026-10-29, +1 commit « feat(integration): receive candidate C1 and audit M6 solver evidence ») ; aucune dépendance de ce dossier envers #209.

## Contenu

| Dossier | Contenu |
| --- | --- |
| `pubmed/` | Réponses NCBI E-utilities (esummary JSON, efetch texte) telles que reçues. |
| `excerpts/` | Extraits courts, mot pour mot, des textes intégraux PMC, du PDF DHM et des pages AIDA/DAN. |
| `events/` | Extraits des règlements et pages officiels des 4 défis. |
| `inventory.json` | sha256 et taille de chaque fichier brut consulté (y compris les PDF volumineux non versionnés, ex. AIG IRONMAN California 31 Mo) et de chaque fichier versionné ici. |

Les textes intégraux et PDF ne sont pas versionnés (droits et taille) ; leurs empreintes permettent de vérifier une re-consultation.

## Échecs de consultation

- `https://hyrox.com/rulebook/` : HTTP 429 le 2026-10-29 ; rulebook lu sur l'hôte hyroxfinland (HTTP 200).
- Ancien site grand public Marathon de Paris 2026 : HTTP 500 ; chiffres 2026 pris du règlement PDF A.S.O.
- Guidelines de cours AIDA et « littérature VK » de #227 : non consultées → UNVERIFIED.

## Validation

`python3 tools/assistant-bench/corpus/chemin-c5-preuves/test_c5_preuves.py` et `validate_c5_preuves.py` : voir `validator-run.txt`.
