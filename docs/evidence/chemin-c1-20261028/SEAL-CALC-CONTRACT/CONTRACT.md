# Contrat réel du calculateur C1 (D-06 / M5 / M6)

Date : 2026-10-28 (Europe/Paris). PR #225. Base HEAD `7ac932d5`.

## Ce qui change

`seal_calc.py` lit désormais la structure **réelle** Codex (`solvers[].supports[]` avec
`capacity_id`, `support_kind`, `scope_id`) au lieu d'un format inventé
(`supports[]` plat + `support_level`).

## Règles appliquées

| Règle | Effet |
| --- | --- |
| M5 rôles | Seuls GENERATOR / SPECIALIZED_GENERATOR / PEDAGOGICAL_GENERATOR comptent comme méthode |
| M6 test nommé | CONSTRUIT exige test nommé du **périmètre** ; `protocol_ids` seuls ≠ preuve ; `qualification_test_paths` solveur seuls ≠ preuve |
| Raccourcis | `qualified_for_scope=true` et `has_protocol=true` détectés et **ignorés** |
| Approbation | status absent ≠ approbation ; PROPOSED refusé ; contains/adapts_to non démontrés ignorés |
| Correspondance | capacity + facettes + scope entre demande et soutien |
| Sans M4 | HORS_CHAMP conservateur, lacune expliquée |

## Fixtures SYNTHETIC (non-produit)

21 scénarios : positifs (méthode+test, contains, adapts_to, PROXY+protocole, plafond, composite utile) et négatifs (pas de test nommé, protocol_ids seuls, raccourcis, reader/guard/preparer, PROPOSED, contains/adapts non approuvés, capacity/facet mismatch, status absent, composite déterminante manquante).

## Dépendance restante

M4 (`scopes.proposal.json`) non publié sur #226. Le calculateur est prêt à s'y brancher ; tant que M4/M6 preuves manquent, tout rejeu corpus reste HORS_CHAMP — **aucun faux Construit**.

## Contrôles

validate / replay / self-test (21/21) / Gradle CheminC1CorpusReplayTest — voir JSON voisins.
