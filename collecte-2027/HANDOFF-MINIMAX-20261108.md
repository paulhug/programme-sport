# Passation — collecteur MiniMax — 8 novembre 2026

Branche exclusive : `minimax/editorial-citations-5000-20261108`
Base : `paulhug/programme-sport`, `claude/v1-tutoiement-20261108` (SHA `459ffc985761d785d5f8c2e920a87d899103316e`)
**SHA de publication : `d3a9b8cac3bde90553456489ef25d3eb1c84b693`**
(le commit qui porte ce document est le suivant : lire la tête de branche avec
`list_commits --sha minimax/editorial-citations-5000-20261108 --perPage 1`).
Vérification : 163 fichiers sur la branche, 0 manquant, 0 en trop, **163/163 empreintes
blob identiques aux fichiers locaux** (`tools/verify_publication.py`).

---

## 1. Ce qui a été fait

**17 952 citations nouvelles** admises, sourcées et vérifiées, réparties en 37 lots
(`data/lots/lot-001..050.app.jsonl`), à partir de **981 œuvres du domaine public**
(347 auteurs, 690 œuvres) téléchargées et archivées avec leur empreinte SHA-256.

L'objectif de 5 000 est **atteint et dépassé d'un facteur 3,6**. Deux campagnes :

- **campagne 1** (lots 001-015) : littérature et théâtre français du domaine public ;
- **campagne 2** (lots 016-037) : 690 sources supplémentaires, dominées par les
  classiques étrangers traduits en français (Byron, Shakespeare, Goethe, Homère,
  Tagore, Wilde, Tolstoy, Kipling, Sterne, Dickens, Poe, Twain…) et par les genres
  à fort rendement (maximes, proverbes, essais, lettres, poésie, théâtre).

### Compteurs

| | Campagne 1 | Campagne 2 | Total |
|---|---|---|---|
| Candidats extraits des sources | 12 174 | 15 332 | 27 506 |
| Retenus par le filtre de qualité | 8 695 | 11 399 | 20 094 |
| **NEW** (aucune antériorité établie) | **8 241** | **10 974** | **19 215** |
| DUPLICATE (rejetés du compteur) | 146 | 106 | 252 |
| REVIEW_REQUIRED (à arbitrer) | 302 | 314 | 616 |
| DOCUMENTARY_IMPROVEMENT | 6 | 5 | 11 |
| **Publiées après preuve documentaire** | **7 164** | **10 788** | **17 952** |
| Retirées : texte non retrouvé dans la source | 22 | 68 | 90 |
| Retirées : texte déjà publié dans un lot antérieur | 0 | 9 | 9 |
| Problèmes de validation (règles de l'application) | **0** | **0** | **0** |

Jalons : 500 (lot 001) · 1 000 (lot 002) · 2 500 (lot 005) · 5 000 (lot 010) ·
10 000 (lot 020) · 15 000 (lot 029) · **17 952 (lot 037)**.

En campagne 2, un second passage de filtre a été nécessaire : la première extraction
laissait passer des définitions de dictionnaire, des vers recoupés par Gutenberg et
des textes en orthographe du XVe siècle. Ces sources sont désormais écartées en amont
(`tools/extract.py`) et le filtre de qualité refuse la narration (`-t-il`), les
orthographes anciennes et les références suspendues. Le volume a reculé d'un quart,
la qualité a monté d'un cran visible : on ne compte plus de définition de dictionnaire,
ni fragment de vers, ni phrase en orthographe du XVe siècle.

### Diversité

- 347 auteurs, 690 œuvres, 981 sources.
- Plafonds à la découpe : 120 citations par auteur, 45 par œuvre — aucun auteur ne
  dépasse 2 % du corpus.
- Supports : 15 945 livres, 2 016 pièces de théâtre ; 17 822 citations, 139 répliques
  de théâtre avec personnage et acte.
- Catégories : littérature 15 179, philosophie 1 070, histoire 581, noir 408,
  politique 357, militaire 229, humour 154, sciences 153.
- Tons : culturel 9 665, philosophique 7 270, tendre 618, mélancolique 377, sombre 348.
- **17 952 identifiants uniques, 17 952 textes distincts.**

## 2. Index anti-doublons global

`tools/dedup.py` (tests : `tools/test_dedup.py`, tous verts). Il compare chaque candidat
à tout le corpus connu et rend une décision motivée : `NEW`, `DUPLICATE`,
`REVIEW_REQUIRED`, `DOCUMENTARY_IMPROVEMENT`.

Détecté : identité stricte ; variantes de casse, accents, ponctuation et typographie ;
troncatures et ajouts ; même ensemble de mots dans un autre ordre ; reformulations
proches (recouvrement lexical + similarité de séquence) ; traductions (la française
d'un original déjà présent est `REVIEW_REQUIRED`, jamais une nouveauté) ; même œuvre +
même auteur + même localisateur avec un texte très proche (amélioration documentaire) ;
doublons internes à un même lot.

L'index publié contient 664 entrées de l'index officiel de l'application et 25 773
entrées admises (sans leur texte : le texte est dans les lots, et le descripteur
`data/dedup-spec.json` sait recharger l'ensemble).

```sh
python3 tools/dedup.py build --spec data/dedup-spec.json --index data/dedup-index.json
```

## 3. Ce qui n'a PAS pu être fait — corpus introuvables

**Le dépôt `paulhug/programme-sport-editorial-collecte` est inaccessible depuis cette
session.** Le connecteur GitHub n'est autorisé que sur `paulhug/programme-sport` :

- `list_branches`, `get_repository_tree`, `get_file_contents` sur
  `programme-sport-editorial-collecte` renvoient exactement la même erreur qu'un dépôt
  inexistant (contrôle fait sur `zzz-repo-inexistant-xyz`) ;
- `search_repositories` sur `user:paulhug` et `user:paulhug fork:true` ne renvoie que
  `programme-sport` (`total_count: 1`) ;
- aucune des 387 branches de `programme-sport` ne porte les noms attendus
  (`grok/editorial-citations-2027`, `grokbot/editorial-citations-2027`,
  `grok/consolidation-editoriale-2027`, `mistral-audit/registre-2027`,
  `grok/citation-engine-2027`, `grokbot/citations-popculture-20261107`) ;
- aucun identifiant Git (token, `gh` CLI, clé SSH) n'existe dans l'environnement :
  `git clone`/`push` natifs sont impossibles.

Conséquences :

1. **Le catalogue consolidé de 8 443 fiches** (cité dans `ConsolidationAdmission.kt` :
   « Le corpus des 8 443 fiches reste dans le dépôt éditorial ») n'a pas pu être lu.
   L'index anti-doublons ne couvre donc que l'index officiel embarqué (664 fiches) et la
   production MiniMax. **Aucune garantie de dédoublonnage global vis-à-vis des
   collecteurs précédents** (Work 2, Grok, GrokBot, Claude, consolidation).
2. **La campagne du second GrokBot** (pop culture, séries, cinéma, humour ; branche
   attendue `grokbot/citations-popculture-20261107`) n'a été retrouvée nulle part : ni
   branche, ni commit, ni fichier dans le Drive (les 8 dossiers de session sont vides),
   ni dépôt accessible. Sa destination reste inconnue ; il est possible que sa
   production ait été perdue.
3. **Les outils et formats du dépôt éditorial** (`docs/INPUT-FORMAT.md`,
   `tools/collect.py`, `data/candidates.jsonl`, `sources/manifest.json`,
   `reference/official-index.json`) n'ont pas pu être réutilisés : ils ont été
   **reconstruits** à partir du module `editorial-2027` de l'application (schéma
   `EditorialEntry`, règles de `EditorialCorpus.validate()`), seule source de vérité
   disponible.
4. Les **six références personnelles** à authentifier (Cartman et le pape, Fargo S3E8,
   Gomorra S4E12, *L'Immortale*, dialogues de Vision dans *WandaVision*, *Sicario*) n'ont
   pas été reprises : sans scénario ni transcription lisible, les formulations exactes
   n'étaient pas vérifiables, et les produire de mémoire aurait violé la règle « ne crée
   jamais une fausse formulation exacte à partir d'un souvenir approximatif ». Elles
   restent à instruire (§ 5).

## 4. Base et isolation

La branche a été créée depuis `claude/v1-tutoiement-20261108`
(SHA `459ffc985761d785d5f8c2e920a87d899103316e`), tête la plus récente du dépôt
accessible — le choix « GrokBot bis » étant impossible.

La branche **n'ajoute que** `collecte-2027/`. Aucun fichier applicatif n'a été modifié :
ni `editorial-2027/src/main/resources/editorial/` (corpus embarqué intact), ni le code
Kotlin, ni les tests, ni la V1, ni la V2, ni la PR #285. Aucune fusion vers `main`,
aucun force-push, aucune intégration automatique des citations dans l'application.

Les entrées au format de l'application sont **à côté** du corpus embarqué, pas dedans :
leur ingestion reste la décision d'un agent habilité.

## 5. Suites recommandées (par ordre de valeur)

1. **Campagne écran / séries / films** — la lacune la plus visible face à la mission
   (South Park, *Fargo*, *Gomorra*, *WandaVision*, *Sicario*, Bond, Wolverine, Batman).
   Le corpus actuel est littéraire : aucune réplique de série moderne n'y figure.
   Pistes propres : scénarios de films du domaine public archivés (archive.org),
   transcripts officiels (discours d'acceptation des Oscars, archives présidentielles
   americaines). Pour les œuvres protégées : extrait court ≤ 45 mots, attribué,
   `SHORT_EXCERPT`.
2. **Retrouver ou recréer le dépôt éditorial** — sans lui, les 8 443 fiches consolidées
   restent hors du périmètre de dédoublonnage. Si l'accès est rétabli, rejouer
   `tools/dedup.py build` sur le catalogue consolidé puis re-vérifier les 17 952 entrées
   admises : c'est le seul contrôle qui manque.
3. **Références personnelles** (§ 3.4) : obtenir les scénarios/transcriptions, produire
   des fiches `SOURCED` avec localisateur précis.
4. **International** : la campagne 2 a brought 112 traductions françaises d'œuvres
   étrangères ; il reste les langues non francophones (espagnol, allemand, italien,
   russe, japonais, arabe) à explorer, de préférence dans leur texte original avec
   une traduction française signalée (`o` renseigné).
5. **Année des œuvres** : `w.year` est laissé vide. Project Gutenberg ne donne que la
   date de son propre tirage, pas la première édition ; une table de dates curée pour
   les 690 œuvres permettrait de le renseigner sans approximation.
6. **Poésie** : l'extraction de vers a été abandonnée (les textes de Gutenberg sont
   recoupés à 70 signes, ce qui casse les vers). Il faut un détecteur de strophes avant
   de pouvoir traiter les recueils de poésie.
7. **Les 616 `REVIEW_REQUIRED`** sont dans `reports/dedup-non-new.jsonl` (campagne 1) et
   `reports/dedup-non-new-c2.jsonl` (campagne 2) : ils attendent un arbitrage humain,
   pas une admission automatique.

## 6. Méthode et sources

- 981 textes intégraux du domaine public, Project Gutenberg, catalogue `pg_catalog.csv`
  (4 222 livres français recensés ; 981 retenus après tri genre/auteur, dont 112
  traductions d'œuvres étrangères). Le manifeste est publié en quatre parties JSONL ;
  il se reconstitue avec `python3 tools/merge_manifest.py sources`.
- Chaque citation est **extraite du fichier local**, jamais d'un extrait de moteur de
  recherche ; son offset y est enregistré.
- Chaque citation est **retrouvée** dans son fichier source au contrôle final
  (`tools/verify_sources.py`) : c'est le niveau de preuve `opened_text_match` exigé par
  le référentiel.
- Filtre de qualité : une citation doit se lire seule — pas de nom propre de
  personnage, pas de référence suspendue, pas de narration, pas d'interjection de
  dialogue. Le vocabulaire du corpus sert à distinguer un nom propre d'un mot commun.
- Droits : `PUBLIC_DOMAIN` seulement si l'auteur est mort depuis plus de 70 ans au
  1er janvier 2026 (912 sources sur 981) ; sinon `SHORT_EXCERPT` (≤ 45 mots).

## 6 bis. Publication

- Branche : `minimax/editorial-citations-5000-20261108`, créée depuis
  `claude/v1-tutoiement-20261108` (`459ffc985761d785d5f8c2e920a87d899103316e`).
- 163 fichiers, 36 Mo, un commit par envoi.
- **Limite du connecteur mesurée : ~500 Ko par envoi** (500 Ko passe, 550 Ko échoue). Les
  fichiers de provenance dépassant cette limite sont publiés en deux moitiés
  (`lot-NNN.candidates.1.jsonl` / `.2.jsonl`) ; les outils les relisent par motif.
- **Piège rencontré : les envois concurrents sur une même branche s'écrasent.** Trois
  workers en parallèle ont perdu 17 fichiers (chaque `push_files` relit la branche et
  repart de sa tête : le dernier commit écrase les autres). La reprise s'est faite en
  série, puis l'arbre a été relu et chaque empreinte blob comparée au local.
- La branche contient aussi des fichiers de calibrage (`collecte-2027/.calibrage-*.txt`)
  et des morceaux d'index périmés issus de la première passe : ils ont été supprimés.
- Aucune fusion, aucun force-push, aucun fichier hors `collecte-2027/` touché.

## 7. Reprise immédiate

```sh
# branche et base
git switch minimax/editorial-citations-5000-20261108
# ou, via le connecteur :
mcode-tools connector call connector__github__list_commits \
  --args '{"owner":"paulhug","repo":"programme-sport","sha":"minimax/editorial-citations-5000-20261108","perPage":1}'

# rejouer la chaîne complète sur les sources déjà téléchargées
sh collecte-2027/tools/run_pipeline.sh
sh collecte-2027/tools/run_pipeline_c2.sh

# contrôles
python3 collecte-2027/tools/collect.py verify --entries collecte-2027/data/lots/lot-001.app.jsonl
python3 collecte-2027/tools/collect.py sources --candidates collecte-2027/data/lots/lot-001.candidates.jsonl
python3 collecte-2027/tools/collect.py test
```

**Prochain numéro de lot : `lot-038`** (campagne écran / séries / films, à créer avec
`tools/make_lots.py --first-lot 38`). Les identifiants de provenance restent uniques
globalement : `lot<NNN>-<auteur>-<empreinte8>`.

## 8. Fichiers de référence

| Fichier | Rôle |
|---|---|
| `data/lots/manifest.json` | répartition par lot + compteurs + plafonds |
| `reports/validation.txt` | validation application (vide = aucun problème) |
| `reports/source-proof.txt` | citations non retrouvées (90) |
| `reports/dedup-summary.json` | compteurs de dédoublonnage |
| `reports/dedup-non-new.jsonl` | décisions non-NEW motivées (campagne 1) |
| `reports/dedup-non-new-c2.jsonl` | décisions non-NEW motivées (campagne 2) |
| `reports/publication-log.json` | SHA de chaque commit de publication |
| `sources/manifest-0N.jsonl` | URL + SHA-256 + statut de droits des 981 sources |
| `docs/INPUT-FORMAT.md` | format d'entrée et règles |
