# Schéma — registre des archétypes C5 (cartes d'exigences)

Statut : **CANDIDATE_FOR_CLAUDE_REVIEW**. Documentaire. Pas d'activation runtime.

## Définition (plan directeur + D-07)

Un **archétype** est une *carte d'exigences* : capacités required/useful, exigences générales,
exigences événementielles sourcées ou explicitement inconnues, limites de sécurité.

Ce n'est **pas** :

- une capacité C0 ;
- un programme préfabriqué ;
- un outcome (`TIME`, `FINISH`, `RANK`, `HABIT`…) ;
- une preuve de couverture (le sceau se calcule depuis C0 M4/M5/M6).

## Fichier

`registry.json` — `schema_version: chemin-c5-archetypes/0.1`

### Carte

| Champ | Rôle |
| --- | --- |
| `id` | Identifiant stable **sans** préfixe `prov:` |
| `labelFr` / `descriptionFr` | Libellés |
| `disciplines[]` | Disciplines / modalités |
| `capacities[]` | `{ capacityId, role: required\|useful, facets?, noteFr? }` |
| `requirementsGeneral[]` | Exigences générales (format, règles qualitatives) |
| `requirementsEvent[]` | Exigences liées à un événement : `event_sourced` \| `event_unsourced` \| `event_unknown` |
| `unknowns[]` | Données explicitement non affirmées |
| `safetyLimitsFr[]` | Limites de sécurité / encadrement (plafond humain, pas sceau technique) |
| `relatedMethodSheets[]` / `relatedEventSheets[]` | Références documentaires #227 |
| `compositionHintsFr[]` | Indices de composition **ouverte** (pas de liste fermée) |
| `status` | `CANDIDATE_FOR_CLAUDE_REVIEW` |
| `notAProgram` / `notACapacity` | Invariants |

### Migration

`migrationProvToId` : `prov:*` → `id` candidat. `prov:habit_consistency` → `null` (outcome HABIT).

## Composition

Ambitions composites = **union de cartes indépendantes**. Aucun mega-archétype
`special_forces_endurance_mobility` ni `marathon_hyrox` n'est publié.

## Nombres

Tout seuil, cutoff, charge, densité doit avoir `provenance` (source + date).
Sinon : `event_unknown` / `unknowns[]` / `mustNotInvent=true`.
