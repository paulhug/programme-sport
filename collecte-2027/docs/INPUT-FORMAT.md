# Format d'entrée — collection éditoriale Expérience 2027

Ce document décrit le format des fichiers produits par la collecte éditoriale et le
format attendu par l'application (`module editorial-2027`).

## 1. Deux formats, deux usages

| Fichier | Format | Usage |
|---|---|---|
| `data/lots/lot-NNN.app.jsonl` | schéma de l'application, clés courtes | ingestion directe dans `editorial-2027/src/main/resources/editorial/` |
| `data/lots/lot-NNN.candidates.1.jsonl` et `.2.jsonl` | schéma de l'application **+** clé `_p` (provenance) | traçabilité, audit, dédoublonnage |
| `data/lots/lot-NNN.proofs.jsonl` | preuve documentaire | contrôle « texte ouvert » |

Le descripteur JSONL du module `editorial-2027` est strict (`ignoreUnknownKeys = false`) :
les lignes `*.app.jsonl` sont les seules directement ingestibles. Les fichiers
`*.candidates.*.jsonl` portent une clé `_p` supplémentaire, à retirer à l'ingestion.
Ils sont découpés en deux moitiés par lot : le connecteur GitHub refuse un envoi de
plus de ~450 Ko. Les outils relisent les deux moitiés par motif
(`data/lots/lot-*.candidates.*.jsonl`).

## 2. Schéma d'une entrée (`*.app.jsonl`)

Une entrée par ligne, JSON sans commentaire. Les clés sont celles du modèle Kotlin
`EditorialEntry` (mêmes noms courts, mêmes valeurs possibles).

| Clé | Type | Rôle |
|---|---|---|
| `id` | chaîne | identifiant stable, `^[a-z0-9]+(-[a-z0-9]+)*$` ; ne jamais réattribuer |
| `t` | chaîne | texte affiché, en français |
| `o` | chaîne ou null | texte original quand il n'est pas en français |
| `l` | chaîne | langue de l'original (`fr`, `en`, `la`…) |
| `k` | énum | `REAL_QUOTE`, `FICTION_QUOTE`, `SCRIPTURE`, `PROVERB`, `ORIGINAL`, `FICTIONAL_DIALOGUE` |
| `r` | énum | `SOURCED`, `ATTRIBUTED`, `UNCERTAIN`, `ORIGINAL` |
| `a` | chaîne ou null | auteur réel (null pour un proverbe) |
| `c` | chaîne ou null | personnage qui prononce la réplique |
| `w` | objet ou null | `{title, year, medium, by}` |
| `u` | chaîne ou null | univers de rattachement (franchise, école…) |
| `cat` | liste | catégories (voir `Category` du module) |
| `tone` | liste | tons (voir `Tone` du module) |
| `tag` | liste | mots-clés libres |
| `tr` | chaîne ou null | traducteur ; obligatoire si `l != "fr"` |
| `src` | chaîne ou null | référence précise : ouvrage et chapitre, verset, scène |
| `ctx` | chaîne ou null | contexte court (situation de la scène, du texte) |
| `insp` | chaîne ou null | inspiration d'un texte inventé |
| `use` | énum | `SHORT_EXCERPT` (œuvre protégée, ≤ 45 mots), `PUBLIC_DOMAIN`, `OWN` |
| `wk` | booléen | peut servir de titre de semaine |
| `d` | booléen | peut servir de phrase du jour (≤ 420 caractères) |
| `crude` | booléen | langage cru d'origine, filtrable |

## 3. Provenance (`_p`, dans les fichiers `*.candidates.jsonl`)

```json
"_p": {
  "lot": "lot-001",
  "collector": "minimax",
  "source_slug": "moli-re-vare",
  "source_file": "sources/texts/moli-re-vare.txt",
  "source_url": "https://www.gutenberg.org/cache/epub/…",
  "source_sha256": "…",
  "source_author": "Molière",
  "source_title": "L'Avare",
  "source_year": 1622, "source_death_year": 1673, "public_domain": true,
  "locator": "Acte II, Scène 2",
  "offset": 118583,
  "verification": "opened_text_match",
  "documentary_grade": "A",
  "personal_use_status": "PUBLIC_DOMAIN_CONFIRMED",
  "score": 5.3,
  "branch": "minimax/editorial-citations-5000-20261108"
}
```

`verification: opened_text_match` signifie : le texte de la citation a été **retrouvé
dans le fichier source** (et non dans un extrait de moteur de recherche). C'est le
niveau de preuve exigé pour qu'une citation soit dite « sourcée ».

## 4. Règles de validation (portées de `EditorialCorpus.validate()`)

`python3 tools/collect.py verify --entries data/lots/*.app.jsonl` rejoue exactement
les règles de l'application :

1. identifiant unique et conforme à `^[a-z0-9]+(-[a-z0-9]+)*$` ;
2. texte non vide ;
3. extrait d'œuvre protégée : 45 mots maximum ;
4. original obligatoire et traducteur indiqué dès que la langue n'est pas le français ;
5. un texte inventé (`ORIGINAL`, `FICTIONAL_DIALOGUE`) n'a ni auteur, ni personnage,
   ni fiabilité autre que `ORIGINAL`, ni régime autre que `OWN` ;
6. une réplique a une œuvre et un personnage ; une citation a un auteur ; un verset a une source ;
7. `SOURCED` exige une source ou une œuvre ; catégorie et ton obligatoires ;
8. phrase du jour ≤ 420 caractères ; titre de semaine ≤ 8 mots et sans cliché interdit.

## 5. Droits

- **Domaine public** : le régime `PUBLIC_DOMAIN` n'est employé que si l'auteur est
  mort depuis plus de 70 ans au 1er janvier 2026 (`source_death_year < 1956`), texte
  intégralement publié par Project Gutenberg.
- **Œuvre protégée** : régime `SHORT_EXCERPT`, extrait court (≤ 45 mots), attribué,
  jamais une scène entière.
- Une citation dont l'auteur ou la date de mort est incertaine reste en
  `REVIEW_REQUIRED` et ne compte pas parmi les nouveautés.

## 6. Identifiants de provenance

Format : `lot-<N>-<auteur>-<empreinte du texte sur 8 caractères>`. L'empreinte est
`SHA-1(texte | localisateur)` : deux citations identiques dans deux œuvres
différentes ont donc des identifiants distincts, et une citation ne peut pas être
réattribuée.
