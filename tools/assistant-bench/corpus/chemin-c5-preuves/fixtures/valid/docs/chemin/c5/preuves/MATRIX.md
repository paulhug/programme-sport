# Matrice C5 ↔ C0 / archétypes / C1 (classification à trois classes)

> Générée par `tools/assistant-bench/corpus/chemin-c5-preuves/build_matrix.py`. Ne pas éditer à la main.
> Classification à trois classes (CORRESPONDANCE_EXACTE / CANDIDAT_A_EXAMINER / INCOMPATIBLE). Une facette absente est inconnue, jamais « toutes modalités ». Les listes historiques (c1RequirementIds, archetypeIds, c0ScopeIds, c5ProtocolIds) ne contiennent que des correspondances exactes ; scopeProposalRefs et claudeDecisionRefs sont des renvois. Une correspondance exacte est documentaire : elle n'approuve aucun périmètre, ne qualifie aucune méthode, n'ouvre aucun sceau ni aucune prescription.

Comptes par case : exacte / candidate à examiner / incompatible.

| Ligne | Méthode | Capacité C0 (facettes) | Relation méthode | Exigences C1 | Archétypes #230 | Périmètres C0 | Propositions P | Protocoles | Statut protocole | CL (renvoi) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| c5m-01 | `method:fixture_hip_v1` | `mechanics.hip_mobility` (axis=flexion) | DOCUMENTE | 1 / 1 / 1 | 0 / 1 / 0 | 0 / 1 / 0 | 0 / 1 / 0 | 1 / 0 / 1 | PROTOCOLE_RATTACHE: `proto:fixture_slr` | — |
| c5m-02 | `method:fixture_hip_v1` | `mechanics.hip_mobility` (axis=abduction) | SUPPOSE | 0 / 2 / 1 | 0 / 1 / 0 | 0 / 1 / 0 | 0 / 1 / 0 | 0 / 0 / 2 | AUCUN_PROTOCOLE_VALIDE | — |
| c5m-03 | `method:fixture_hip_v1` | `energy.anaerobic_capacity` (modality=run) | DOCUMENTE | 1 / 1 / 2 | 1 / 0 / 0 | 0 / 1 / 0 | 0 / 0 / 0 | 1 / 0 / 1 | PROTOCOLE_RATTACHE: `proto:fixture_run_test` | — |

**Totaux** — c1 : 2 / 4 / 4 ; archetypes : 1 / 2 / 0 ; c0Scopes : 0 / 3 / 0 ; scopeProposals : 0 / 2 / 0 ; protocols : 2 / 0 / 4

## Détail par ligne

### c5m-01 — `mechanics.hip_mobility` axis=flexion

- Exigences C1 — CORRESPONDANCE_EXACTE (1) : `c1-amb-900#0` [OK]
- Exigences C1 — CANDIDAT_A_EXAMINER (1) : `c1-amb-901#0` [F_UNKNOWN_TARGET]
- Exigences C1 — INCOMPATIBLE (1) : `c1-amb-902#0` [F_CONTRADICTION]
- Archétypes — CANDIDAT_A_EXAMINER (1) : `rom_target` [A_NOTE_PENDING/F_UNKNOWN_TARGET]
- Périmètres C0 — CANDIDAT_A_EXAMINER (1) : `mechanics.hip_mobility:legacy_quality` [F_UNKNOWN_TARGET/S_OFFER_ONLY/S_PROPOSED]
- Propositions P — CANDIDAT_A_EXAMINER (1) : `P-13` [P_NOT_APPROVED]
- Protocoles — CORRESPONDANCE_EXACTE (1) : `proto:fixture_slr` [OK]
- Protocoles — INCOMPATIBLE (1) : `proto:fixture_run_test` [P_UNBOUND]

### c5m-02 — `mechanics.hip_mobility` axis=abduction

- **Aucun protocole valide** : Aucun protocole d'abduction.
- Exigences C1 — CANDIDAT_A_EXAMINER (2) : `c1-amb-901#0` [B_SUPPOSED/F_UNKNOWN_TARGET], `c1-amb-902#0` [B_SUPPOSED]
- Exigences C1 — INCOMPATIBLE (1) : `c1-amb-900#0` [B_SUPPOSED/F_CONTRADICTION]
- Archétypes — CANDIDAT_A_EXAMINER (1) : `rom_target` [A_NOTE_PENDING/B_SUPPOSED/F_UNKNOWN_TARGET]
- Périmètres C0 — CANDIDAT_A_EXAMINER (1) : `mechanics.hip_mobility:legacy_quality` [B_SUPPOSED/F_UNKNOWN_TARGET/S_OFFER_ONLY/S_PROPOSED]
- Propositions P — CANDIDAT_A_EXAMINER (1) : `P-13` [P_NOT_APPROVED]
- Protocoles — INCOMPATIBLE (2) : `proto:fixture_slr` [F_CONTRADICTION/P_MEASURES_OTHER_FACET], `proto:fixture_run_test` [P_UNBOUND]

### c5m-03 — `energy.anaerobic_capacity` modality=run

- Exigences C1 — CORRESPONDANCE_EXACTE (1) : `c1-amb-910#0` [OK]
- Exigences C1 — CANDIDAT_A_EXAMINER (1) : `c1-amb-913#0` [F_UNKNOWN_TARGET]
- Exigences C1 — INCOMPATIBLE (2) : `c1-amb-911#0` [D_TRANSFER_UNJUSTIFIED/F_PROPOSAL_CONTRADICTION], `c1-amb-912#0` [D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION]
- Archétypes — CORRESPONDANCE_EXACTE (1) : `road_5k` [OK]
- Périmètres C0 — CANDIDAT_A_EXAMINER (1) : `energy.anaerobic_capacity:fixture_sprint` [S_PROPOSED]
- Protocoles — CORRESPONDANCE_EXACTE (1) : `proto:fixture_run_test` [OK]
- Protocoles — INCOMPATIBLE (1) : `proto:fixture_slr` [P_UNBOUND]

