# C5 — Dossier de preuves préqualifiées (2026-10-29)

Dossier **documentaire** issu des fiches C5 (#227) et des cartes d'archétypes (#230). Il ne qualifie rien, n'active aucune prescription et n'ajoute aucun moteur (C2/C3/C4), programme ou sceau.

## Contenu

| Fichier | Rôle |
| --- | --- |
| [`references.json`](references.json) | 26 références : citation complète, statut VERIFIED/PARTIAL/UNVERIFIED/ERREUR, date et heure de consultation (Europe/Paris), « démontre » / « ne permet pas de conclure », correction avant/après. |
| [`methods.json`](methods.json) | 8 méthodes : affirmations classées MESURE / MÉTHODE / TRANSFERT_SUPPOSÉ / HYPOTHÈSE, doses d'étude `NON_PRESCRIPTIF`, prérequis et règles de sécurité sourcés (ou `NON_SOURCE` + lacune), protocoles de mesure et limites, données nécessaires avant prescription, lacunes. |
| [`events.json`](events.json) | 4 défis : sources HTTP datées et 61 chiffres, chacun avec source, date, validité, type (RÈGLEMENT_GÉNÉRAL / ÉDITION_PARTICULIÈRE / STATISTIQUE_CLASSEMENT) et statut (VERIFIED / CORRIGE / UNKNOWN). |
| [`MATRIX.json`](MATRIX.json) · [`.csv`](MATRIX.csv) · [`.md`](MATRIX.md) | Matrice méthode → capacité C0 (#226) → archétypes (#230) → exigences C1 (#235), liens `CANDIDAT_RECHERCHE` uniquement. |
| [`EVIDENCE-TABLE.md`](EVIDENCE-TABLE.md) | Comptes par domaine et par défi, liste courte des lacunes bloquantes, table des références. |
| [`CORRECTIONS.md`](CORRECTIONS.md) | Corrections avant → après (références, chiffres, règles retirées) et propositions pour #230. |
| [`NON-QUALIFIES.md`](NON-QUALIFIES.md) | Tout ce qui reste non qualifié. |
| [`DECISIONS-CLAUDE.md`](DECISIONS-CLAUDE.md) | Décisions numérotées C5-D-01…06. |

Preuves brutes (extraits, réponses NCBI, empreintes sha256) : [`docs/evidence/chemin-c5-preuves-20261029/`](../../../evidence/chemin-c5-preuves-20261029/RECU.md).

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
python3 build_matrix.py --check      # matrice à jour
python3 validate_c5_preuves.py       # validateur (0 erreur attendu)
python3 test_c5_preuves.py           # tests unitaires (fixtures positives + 40 négatives)
```

## Règles (D-06 / D-07)

- Aucun sceau technique n'est écrit ; il se calcule depuis C0. Seul un plafond humain de sécurité (`ACCOMPAGNE`) peut être suggéré.
- Les identifiants `prov:` de #227 sont conservés comme ids historiques ; la correspondance vers les capacités C0 est documentaire et non activée (C0 non approuvée).
- Les doses citées décrivent les études ; elles sont `NON_PRESCRIPTIF`.
