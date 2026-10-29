# C5 — Dossier de preuves candidates, non qualifiées (2026-10-29)

Dossier **documentaire** issu des fiches C5 (#227) et des cartes d'archétypes (#230). Il ne qualifie rien, n'active aucune prescription et n'ajoute aucun moteur (C2/C3/C4), programme ou sceau.

## Contenu

| Fichier | Rôle |
| --- | --- |
| [`references.json`](references.json) | Références : citation complète, statut VERIFIED/PARTIAL/UNVERIFIED/ERREUR, date et heure de consultation (Europe/Paris), « démontre » / « ne permet pas de conclure », correction avant/après. |
| [`methods.json`](methods.json) | Méthodes : affirmations classées MESURE / MÉTHODE / TRANSFERT_SUPPOSÉ / HYPOTHÈSE, doses d'étude `NON_PRESCRIPTIF`, prérequis et règles de sécurité sourcés (ou `NON_SOURCE` + lacune), protocoles de mesure et limites, données nécessaires avant prescription, lacunes. |
| [`events.json`](events.json) | Défis : sources HTTP datées et chiffres, chacun avec source, date, validité, type (RÈGLEMENT_GÉNÉRAL / ÉDITION_PARTICULIÈRE / STATISTIQUE_CLASSEMENT) et statut (VERIFIED / CORRIGE / UNKNOWN). |
| [`MATRIX.json`](MATRIX.json) · [`.csv`](MATRIX.csv) · [`.md`](MATRIX.md) | Matrice méthode → capacité C0 (#226) → archétypes (#230) → exigences C1 (#235). Chaque rapprochement est classé `CORRESPONDANCE_EXACTE` / `CANDIDAT_A_EXAMINER` / `INCOMPATIBLE` avec ses raisons ; aucune demande de même capacité n'est écartée en silence. Liens `CANDIDAT_RECHERCHE` uniquement. |
| [`protocol-bindings.json`](protocol-bindings.json) | Rattachement explicite protocole ↔ capacité ↔ facettes ↔ conditions, et déclarations « aucun protocole valide » par ligne. |
| [`link-reviews.json`](link-reviews.json) | Examens manuels documentés (rétrogradation seulement, jamais de promotion). |
| [`SUMMARY.json`](SUMMARY.json) | Comptes générés depuis les registres (`build_summary.py`). |
| [`AVANT-APRES.md`](AVANT-APRES.md) | Bilan avant/après de la consolidation sémantique (2026-10-29). |
| [`EVIDENCE-TABLE.md`](EVIDENCE-TABLE.md) | Comptes par domaine et par défi, liste courte des lacunes bloquantes, table des références. |
| [`CORRECTIONS.md`](CORRECTIONS.md) | Corrections avant → après (références, chiffres, règles retirées) et propositions pour #230. |
| [`NON-QUALIFIES.md`](NON-QUALIFIES.md) | Tout ce qui reste non qualifié. |
| [`DECISIONS-CLAUDE.md`](DECISIONS-CLAUDE.md) | Décisions numérotées C5-D-01…06. |

Preuves brutes (extraits, réponses NCBI, empreintes sha256) : [`docs/evidence/chemin-c5-preuves-20261029/`](../../../evidence/chemin-c5-preuves-20261029/RECU.md).

## Comptes (générés depuis les registres)

<!-- GENERE:build_summary:registres -->
- Références : 26 — VERIFIED 5, PARTIAL 14, UNVERIFIED 2, ERREUR 5 (ERREUR après correction : PARTIAL 2, VERIFIED 3)
- Méthodes : 8 ; capacités candidates : 14 ; affirmations : MESURE 14, MÉTHODE 5, TRANSFERT_SUPPOSÉ 7, HYPOTHÈSE 8
- Défis : 4 ; chiffres : 61 — VERIFIED 44, CORRIGE 9, UNKNOWN 8
- Matrice : 14 lignes ; AUCUN_PROTOCOLE_VALIDE 12, PROTOCOLE_RATTACHE 2
- Exigences C1 (#235) : 32 exactes / 88 candidates / 51 incompatibles
- Archétypes (#230) : 4 exactes / 18 candidates / 7 incompatibles
- Périmètres C0 (#226) : 0 exactes / 16 candidates / 1 incompatibles
- Propositions P (#235) : 0 exactes / 4 candidates / 5 incompatibles
- Protocoles C5 : 2 exactes / 9 candidates / 4 incompatibles
<!-- /GENERE:build_summary:registres -->

## Provenance figée

| Source | PR | SHA |
| --- | --- | --- |
| Fiches C5 | #227 | `858c50b799e23fa30b7050e6c123ef83965a5b28` |
| Archétypes | #230 | `f15076f22c700d32da5782c390b7e544d49e4bab` |
| Ontologie C0 | #226 | `4b9a99442e4a4a98406ca097a882d9b85ac0419f` |
| Alignement C1 | #235 | `02a564a877c1bf650bccaf195a3b42562f21d14b` |

Instantanés : `tools/assistant-bench/corpus/chemin-c5-preuves/snapshot/` (`build_snapshots.py --check`).

## Outils

```bash
cd tools/assistant-bench/corpus/chemin-c5-preuves
python3 build_snapshots.py --check   # instantanés C0/#230/C1 conformes aux SHA
python3 build_snapshots.py --verify-pins  # objets épinglés inchangés (SHA-256)
python3 build_matrix.py --check      # matrice à jour
python3 build_summary.py --check     # comptes générés à jour
python3 validate_c5_preuves.py       # validateur (0 erreur attendu)
python3 test_c5_preuves.py           # tests unitaires (fixtures positives + négatives, contre-tests sémantiques)
```

## Règles (D-06 / D-07)

- Aucun sceau technique n'est écrit ; il se calcule depuis C0. Seul un plafond humain de sécurité (`ACCOMPAGNE`) peut être suggéré.
- Les identifiants `prov:` de #227 sont conservés comme ids historiques ; la correspondance vers les capacités C0 est documentaire et non activée (forme C0 approuvée avec modifications ; M4 toujours PROPOSED).
- Les doses citées décrivent les études ; elles sont `NON_PRESCRIPTIF`.

## Classification sémantique (consolidation 2026-10-29)

- Une facette absente (`{}`) signifie **inconnue**, jamais « toutes modalités ».
- `CORRESPONDANCE_EXACTE` : même capacité, chaque facette C0 renseignée des deux côtés avec la même valeur, relation méthode↔capacité `DOCUMENTE`, aucune réserve de nature, condition ou discipline. C'est une correspondance documentaire : elle n'approuve aucun périmètre et ne qualifie aucune méthode.
- `CANDIDAT_A_EXAMINER` : aucune contradiction, mais au moins une inconnue (facette absente, nature C1 en attente, relation supposée, périmètre non approuvé).
- `INCOMPATIBLE` : contradiction de facette, de capacité ou de discipline, ou examen manuel documenté.
- Les listes historiques `c1RequirementIds`, `archetypeIds`, `c0ScopeIds`, `c5ProtocolIds` ne contiennent que des correspondances exactes.
