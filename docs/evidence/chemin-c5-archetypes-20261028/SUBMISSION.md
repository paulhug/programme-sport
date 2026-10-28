# C5 — Registre candidat des archétypes (cartes d'exigences)

Date : 2026-10-28 (Europe/Paris).
Branche : `grokbot/chemin-c5-archetypes-20261028`
Base : `codex/integration-experience-190-20261027` @ `364ecc1a`
Statut : **CANDIDATE_FOR_CLAUDE_REVIEW**

## Pourquoi une PR dédiée

La PR #227 porte déjà les 8 méthodes + 4 fiches défi. Ce lot ajoute le **registre des archétypes**
sur une branche isolée pour éviter toute confusion de version.

## Livrable

- 19 cartes d'exigences (`docs/chemin/c5/archetypes/registry.json`)
- Table de migration `prov:*` → id (HABIT → ∅)
- Schéma, exemples discriminants (8), validateur documentaire
- Aucun programme préfabriqué, aucune combinaison fermée, aucun sceau technique manuscrit
- Nombres événementiels uniquement avec provenance (#227) ; densités HYROX / cutoffs Ironman locaux = UNKNOWN

## Sources examinées

- 200 ambitions C1 / 19 `prov:*` / 40 adverses (branche #225)
- Plan directeur § archétypes = cartes d'exigences
- Fiches #227 (Diagonale, Paris, Ironman, HYROX + 8 méthodes) — référencées, non dupliquées ici

## Contrôles

`python3 tools/assistant-bench/corpus/chemin-c5-archetypes/validate_archetypes.py` → ok=true

## Hors scope

Pas C2, pas prescription activée, pas Android, pas fusion avec #227 méthodes.
