# C5 — Registre candidat des archétypes (cartes d'exigences)

**Statut : `CANDIDATE_FOR_CLAUDE_REVIEW`.**

Branche isolée : `grokbot/chemin-c5-archetypes-20261028` (distincte de la PR #227 méthodes/fiches défi).

## Contenu

| Fichier | Rôle |
| --- | --- |
| [`registry.json`](registry.json) | 19 cartes versionnées |
| [`SCHEMA.md`](SCHEMA.md) | Contrat documentaire |
| [`MIGRATION-PROV.md`](MIGRATION-PROV.md) | Table `prov:` → id |
| [`EXAMPLES.md`](EXAMPLES.md) | Exemples discriminants |
| [`validate_archetypes.py`](../../../tools/assistant-bench/corpus/chemin-c5-archetypes/validate_archetypes.py) | Validateur |

## Principes

1. Cartes d'exigences, pas programmes, pas capacités C0.
2. `HABIT` n'est pas un archétype.
3. Chrono / classement / participation = outcomes.
4. Composition ouverte (marathon⊕HYROX, force⊕endurance⊕mobilité).
5. Nombres uniquement avec provenance ; densités HYROX / cutoffs Ironman locaux non sourcés = UNKNOWN.
6. Aucun sceau technique manuscrit (D-06).

## Lien avec #227

Les fiches `docs/chemin/c5/methods/*` et `events/*` de la PR documentaire #227 restent
la bibliothèque méthodes/événements. Ce registre les **référence** ; il ne les duplique pas
sur cette branche tant qu'elles ne sont pas fusionnées.
