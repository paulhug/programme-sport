# Matrice C5 ↔ C0 / archétypes / C1 (classification à trois classes)

> Générée par `tools/assistant-bench/corpus/chemin-c5-preuves/build_matrix.py`. Ne pas éditer à la main.
> Classification à trois classes (CORRESPONDANCE_EXACTE / CANDIDAT_A_EXAMINER / INCOMPATIBLE). Une facette absente est inconnue, jamais « toutes modalités ». Les listes historiques (c1RequirementIds, archetypeIds, c0ScopeIds, c5ProtocolIds) ne contiennent que des correspondances exactes ; scopeProposalRefs et claudeDecisionRefs sont des renvois. Une correspondance exacte est documentaire : elle n'approuve aucun périmètre, ne qualifie aucune méthode, n'ouvre aucun sceau ni aucune prescription.

Comptes par case : exacte / candidate à examiner / incompatible.

| Ligne | Méthode | Capacité C0 (facettes) | Relation méthode | Exigences C1 | Archétypes #230 | Périmètres C0 | Propositions P | Protocoles | Statut protocole | CL (renvoi) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| c5m-01 | `method:hip_rom_v1` | `mechanics.hip_mobility` (axis=flexion) | DOCUMENTE | 16 / 0 / 4 | 0 / 1 / 0 | 0 / 2 / 0 | 0 / 1 / 0 | 1 / 0 / 0 | PROTOCOLE_RATTACHE: `proto:slr_passive_bilateral` | CL-01, CL-11 |
| c5m-02 | `method:hip_rom_v1` | `mechanics.hip_mobility` (axis=abduction) | SUPPOSE | 0 / 4 / 16 | 0 / 1 / 0 | 0 / 2 / 0 | 0 / 1 / 0 | 0 / 0 / 1 | AUCUN_PROTOCOLE_VALIDE | CL-01, CL-11 |
| c5m-03 | `method:eccentric_tolerance_v1` | `muscle.eccentric_tolerance` (aucune (inconnue)) | DOCUMENTE | 8 / 0 / 2 | 2 / 0 / 1 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 1 / 0 | AUCUN_PROTOCOLE_VALIDE | — |
| c5m-04 | `method:eccentric_tolerance_v1` | `terrain.technical_descent` (aucune (inconnue)) | SUPPOSE | 0 / 6 / 0 | 0 / 2 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 1 | AUCUN_PROTOCOLE_VALIDE | — |
| c5m-05 | `method:elevation_gain_v1` | `terrain.ascent` (aucune (inconnue)) | SUPPOSE | 0 / 21 / 4 | 0 / 2 / 1 | 0 / 0 / 0 | 0 / 0 / 1 | 0 / 2 / 0 | AUCUN_PROTOCOLE_VALIDE | CL-05, CL-11 |
| c5m-06 | `method:ultra_endurance_v1` | `energy.ultra_endurance` (aucune (inconnue)) | SUPPOSE | 0 / 7 / 2 | 0 / 2 / 0 | 0 / 2 / 0 | 0 / 0 / 0 | 0 / 1 / 0 | AUCUN_PROTOCOLE_VALIDE | CL-01 |
| c5m-07 | `method:ultra_endurance_v1` | `terrain.night` (aucune (inconnue)) | NON_DOCUMENTE | 0 / 4 / 0 | 0 / 2 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 1 / 0 | AUCUN_PROTOCOLE_VALIDE | CL-01 |
| c5m-08 | `method:cardiac_recovery_v1` | `energy.cardiac_recovery` (aucune (inconnue)) | SUPPOSE | 0 / 17 / 0 | 0 / 5 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 1 / 0 | AUCUN_PROTOCOLE_VALIDE | — |
| c5m-09 | `method:static_dry_apnea_v1` | `composition_respiration.static_dry_apnea` (aucune (inconnue)) | DOCUMENTE | 2 / 0 / 0 | 1 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 1 / 0 / 0 | PROTOCOLE_RATTACHE: `proto:dry_static_supervised_time` | CL-03 |
| c5m-10 | `method:static_dry_apnea_v1` | `composition_respiration.breath_control` (aucune (inconnue)) | SUPPOSE | 0 / 4 / 3 | 0 / 1 / 1 | 0 / 0 / 1 | 0 / 0 / 0 | 0 / 0 / 1 | AUCUN_PROTOCOLE_VALIDE | CL-03 |
| c5m-11 | `method:high_expenditure_v1` | `energy.anaerobic_capacity` (modality=hyrox) | SUPPOSE | 0 / 0 / 11 | 0 / 0 / 2 | 0 / 1 / 0 | 0 / 0 / 2 | 0 / 1 / 0 | AUCUN_PROTOCOLE_VALIDE | CL-01, CL-10, CL-11 |
| c5m-12 | `method:high_expenditure_v1` | `skill.hybrid_transitions` (aucune (inconnue)) | SUPPOSE | 0 / 8 / 0 | 0 / 1 / 1 | 0 / 3 / 0 | 0 / 1 / 1 | 0 / 0 / 1 | AUCUN_PROTOCOLE_VALIDE | CL-01, CL-10, CL-11 |
| c5m-13 | `method:high_expenditure_v1` | `muscle.strength_endurance` (aucune (inconnue)) | SUPPOSE | 0 / 17 / 9 | 0 / 1 / 1 | 0 / 6 / 0 | 0 / 1 / 1 | 0 / 1 / 0 | AUCUN_PROTOCOLE_VALIDE | CL-01, CL-10, CL-11 |
| c5m-14 | `method:body_composition_training_v1` | `composition_respiration.body_composition` (aucune (inconnue)) | DOCUMENTE | 6 / 0 / 0 | 1 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 1 / 0 | AUCUN_PROTOCOLE_VALIDE | — |

**Totaux** — c1 : 32 / 88 / 51 ; archetypes : 4 / 18 / 7 ; c0Scopes : 0 / 16 / 1 ; scopeProposals : 0 / 4 / 5 ; protocols : 2 / 9 / 4

## Détail par ligne

### c5m-01 — `mechanics.hip_mobility` axis=flexion

- Exigences C1 — CORRESPONDANCE_EXACTE (16) : `c1-amb-002#1` [OK], `c1-amb-040#0` [OK], `c1-amb-043#0` [OK], `c1-amb-044#0` [OK], `c1-amb-045#0` [OK], `c1-amb-070#2` [OK], `c1-amb-072#0` [OK], `c1-amb-075#1` [OK], `c1-amb-080#2` [OK], `c1-amb-087#2` [OK], `c1-amb-104#0` [OK], `c1-amb-111#0` [OK], `c1-amb-151#1` [OK], `c1-amb-153#0` [OK], `c1-amb-171#1` [OK], `c1-amb-181#0` [OK]
- Exigences C1 — INCOMPATIBLE (4) : `c1-amb-002#0` [F_CONTRADICTION], `c1-amb-045#1` [F_CONTRADICTION], `c1-amb-075#0` [F_CONTRADICTION], `c1-amb-192#0` [F_CONTRADICTION]
- Archétypes — CANDIDAT_A_EXAMINER (1) : `rom_target` [A_NOTE_PENDING/F_UNKNOWN_TARGET]
- Périmètres C0 — CANDIDAT_A_EXAMINER (2) : `mechanics.hip_mobility:bounded_current_session` [F_UNKNOWN_TARGET/S_OFFER_ONLY/S_PROPOSED], `mechanics.hip_mobility:legacy_quality` [F_UNKNOWN_TARGET/S_OFFER_ONLY/S_PROPOSED]
- Propositions P — CANDIDAT_A_EXAMINER (1) : `P-13` [P_NOT_APPROVED]
- Protocoles — CORRESPONDANCE_EXACTE (1) : `proto:slr_passive_bilateral` [OK]

### c5m-02 — `mechanics.hip_mobility` axis=abduction

- **Aucun protocole valide** : Le SLR mesure la flexion ; aucun protocole d'abduction vérifié (GAP-HIP).
- Exigences C1 — CANDIDAT_A_EXAMINER (4) : `c1-amb-002#0` [B_SUPPOSED], `c1-amb-045#1` [B_SUPPOSED], `c1-amb-075#0` [B_SUPPOSED], `c1-amb-192#0` [B_SUPPOSED]
- Exigences C1 — INCOMPATIBLE (16) : `c1-amb-002#1` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-040#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-043#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-044#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-045#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-070#2` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-072#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-075#1` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-080#2` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-087#2` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-104#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-111#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-151#1` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-153#0` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-171#1` [B_SUPPOSED/F_CONTRADICTION], `c1-amb-181#0` [B_SUPPOSED/F_CONTRADICTION]
- Archétypes — CANDIDAT_A_EXAMINER (1) : `rom_target` [A_NOTE_PENDING/B_SUPPOSED/F_UNKNOWN_TARGET]
- Périmètres C0 — CANDIDAT_A_EXAMINER (2) : `mechanics.hip_mobility:bounded_current_session` [B_SUPPOSED/F_UNKNOWN_TARGET/S_OFFER_ONLY/S_PROPOSED], `mechanics.hip_mobility:legacy_quality` [B_SUPPOSED/F_UNKNOWN_TARGET/S_OFFER_ONLY/S_PROPOSED]
- Propositions P — CANDIDAT_A_EXAMINER (1) : `P-13` [P_NOT_APPROVED]
- Protocoles — INCOMPATIBLE (1) : `proto:slr_passive_bilateral` [F_CONTRADICTION/P_MEASURES_OTHER_FACET]

### c5m-03 — `muscle.eccentric_tolerance` (aucune facette C0)

- **Aucun protocole valide** : Seul protocole disponible : laboratoire (candidat) ; aucun protocole de terrain validé (GAP-ECC-02).
- Exigences C1 — CORRESPONDANCE_EXACTE (8) : `c1-amb-003#3` [OK], `c1-amb-016#3` [OK], `c1-amb-018#1` [OK], `c1-amb-077#1` [OK], `c1-amb-129#1` [OK], `c1-amb-132#0` [OK], `c1-amb-156#1` [OK], `c1-amb-194#1` [OK]
- Exigences C1 — INCOMPATIBLE (2) : `c1-amb-062#2` [D_TRANSFER_UNJUSTIFIED], `c1-amb-198#1` [D_TRANSFER_UNJUSTIFIED]
- Archétypes — CORRESPONDANCE_EXACTE (2) : `trail_endurance` [OK], `ultra_trail_mountain` [OK]
- Archétypes — INCOMPATIBLE (1) : `ski_mountaineering` [D_TRANSFER_UNJUSTIFIED]
- Protocoles — CANDIDAT_A_EXAMINER (1) : `proto:mvic_ck_doms_lab` [P_BINDING]

### c5m-04 — `terrain.technical_descent` (aucune facette C0)

- **Aucun protocole valide** : Aucun protocole ne mesure la descente technique ; le protocole de laboratoire n'y est pas rattaché (GAP-ECC-02).
- Exigences C1 — CANDIDAT_A_EXAMINER (6) : `c1-amb-003#2` [B_SUPPOSED], `c1-amb-016#2` [B_SUPPOSED], `c1-amb-018#0` [B_SUPPOSED], `c1-amb-119#2` [B_SUPPOSED], `c1-amb-132#1` [B_SUPPOSED], `c1-amb-194#2` [B_SUPPOSED]
- Archétypes — CANDIDAT_A_EXAMINER (2) : `trail_endurance` [B_SUPPOSED], `ultra_trail_mountain` [B_SUPPOSED]
- Protocoles — INCOMPATIBLE (1) : `proto:mvic_ck_doms_lab` [P_UNBOUND]

### c5m-05 — `terrain.ascent` (aucune facette C0)

- **Aucun protocole valide** : Deux protocoles candidats seulement (laboratoire, terrain non validé) ; modalité non fixée (CL-05).
- Exigences C1 — CANDIDAT_A_EXAMINER (21) : `c1-amb-003#1` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-016#1` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-017#1` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-019#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-021#1` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-022#2` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-023#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-077#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-092#0` [B_SUPPOSED/D_GENERIC/N_C1_FACET_PENDING], `c1-amb-098#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-116#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-119#1` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-122#1` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-129#2` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-135#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-151#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-164#1` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-167#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-183#2` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-194#0` [B_SUPPOSED/N_C1_FACET_PENDING], `c1-amb-199#0` [B_SUPPOSED/D_GENERIC/N_C1_FACET_PENDING]
- Exigences C1 — INCOMPATIBLE (4) : `c1-amb-056#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/N_C1_FACET_PENDING], `c1-amb-062#0` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/N_C1_FACET_PENDING], `c1-amb-082#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/N_C1_FACET_PENDING], `c1-amb-138#0` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/N_C1_FACET_PENDING]
- Archétypes — CANDIDAT_A_EXAMINER (2) : `trail_endurance` [B_SUPPOSED], `ultra_trail_mountain` [B_SUPPOSED]
- Archétypes — INCOMPATIBLE (1) : `ski_mountaineering` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED]
- Propositions P — INCOMPATIBLE (1) : `P-02` [P_NOT_APPROVED/P_OTHER_CAPACITY]
- Protocoles — CANDIDAT_A_EXAMINER (2) : `proto:vertical_speed_lab` [P_BINDING], `proto:uphill_timed_field` [P_BINDING]

### c5m-06 — `energy.ultra_endurance` (facette inconnue)

- **Aucun protocole valide** : Le journal d'exposition est un candidat : exposition ≠ capacité, modalité de la ligne non fixée.
- Exigences C1 — CANDIDAT_A_EXAMINER (7) : `c1-amb-003#0` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING], `c1-amb-016#0` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING], `c1-amb-017#0` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING], `c1-amb-021#0` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING], `c1-amb-022#0` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING], `c1-amb-122#0` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING], `c1-amb-183#1` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING]
- Exigences C1 — INCOMPATIBLE (2) : `c1-amb-053#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING], `c1-amb-084#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_UNKNOWN_BOTH/N_C1_FACET_PENDING]
- Archétypes — CANDIDAT_A_EXAMINER (2) : `ultra_trail_mountain` [B_SUPPOSED/F_UNKNOWN_BOTH], `ironman` [B_SUPPOSED/F_UNKNOWN_BOTH]
- Périmètres C0 — CANDIDAT_A_EXAMINER (2) : `energy.ultra_endurance:recent_discipline_exposure` [B_SUPPOSED/F_UNKNOWN_BOTH/S_OFFER_ONLY/S_PROPOSED], `energy.ultra_endurance:running_feasibility:modality_run` [B_SUPPOSED/F_UNKNOWN_METHOD/S_OFFER_ONLY/S_PROPOSED]
- Protocoles — CANDIDAT_A_EXAMINER (1) : `proto:long_run_duration_log` [F_UNKNOWN_METHOD/P_BINDING]

### c5m-07 — `terrain.night` (aucune facette C0)

- **Aucun protocole valide** : Aucun protocole de capacité nocturne ; journal d'exposition candidat seulement.
- Exigences C1 — CANDIDAT_A_EXAMINER (4) : `c1-amb-003#4` [B_UNDOCUMENTED], `c1-amb-017#2` [B_UNDOCUMENTED], `c1-amb-020#0` [B_UNDOCUMENTED], `c1-amb-021#3` [B_UNDOCUMENTED]
- Archétypes — CANDIDAT_A_EXAMINER (2) : `trail_endurance` [B_UNDOCUMENTED], `ultra_trail_mountain` [B_UNDOCUMENTED]
- Protocoles — CANDIDAT_A_EXAMINER (1) : `proto:long_run_duration_log` [F_KEY_NOT_IN_C0/F_UNKNOWN_METHOD/P_BINDING]

### c5m-08 — `energy.cardiac_recovery` (facette inconnue)

- **Aucun protocole valide** : Paramètres de l'HRR non fixés (intensité, posture, capteur, modalité).
- Exigences C1 — CANDIDAT_A_EXAMINER (17) : `c1-amb-001#4` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-004#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-009#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-012#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-053#4` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-061#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-066#0` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-067#0` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-068#0` [B_SUPPOSED/F_UNKNOWN_BOTH/N_C1_PENDING], `c1-amb-073#0` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-081#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-108#1` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-125#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-127#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-155#2` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-166#1` [B_SUPPOSED/F_UNKNOWN_BOTH], `c1-amb-185#1` [B_SUPPOSED/F_UNKNOWN_BOTH]
- Archétypes — CANDIDAT_A_EXAMINER (5) : `road_10k` [B_SUPPOSED/F_UNKNOWN_BOTH], `road_marathon` [B_SUPPOSED/F_UNKNOWN_BOTH], `ironman` [B_SUPPOSED/F_UNKNOWN_BOTH], `apnea_supervised` [B_SUPPOSED/F_UNKNOWN_BOTH], `combat_conditioning` [B_SUPPOSED/F_UNKNOWN_BOTH]
- Protocoles — CANDIDAT_A_EXAMINER (1) : `proto:hrr_submax_standardized` [F_UNKNOWN_BOTH/P_BINDING]

### c5m-09 — `composition_respiration.static_dry_apnea` (aucune facette C0)

- Exigences C1 — CORRESPONDANCE_EXACTE (2) : `c1-amb-004#0` [OK], `c1-amb-078#0` [OK]
- Archétypes — CORRESPONDANCE_EXACTE (1) : `apnea_supervised` [OK]
- Protocoles — CORRESPONDANCE_EXACTE (1) : `proto:dry_static_supervised_time` [OK]

### c5m-10 — `composition_respiration.breath_control` (aucune facette C0)

- **Aucun protocole valide** : Le temps d'apnée sèche ne mesure pas le contrôle respiratoire en eau (apn-c04 HYPOTHÈSE ; CL-03).
- Exigences C1 — CANDIDAT_A_EXAMINER (4) : `c1-amb-004#1` [B_SUPPOSED/N_C1_PENDING], `c1-amb-070#0` [B_SUPPOSED/D_GENERIC/N_C1_PENDING], `c1-amb-078#1` [B_SUPPOSED/N_C1_PENDING], `c1-amb-108#0` [B_SUPPOSED/D_GENERIC/N_C1_PENDING]
- Exigences C1 — INCOMPATIBLE (3) : `c1-amb-051#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/N_C1_PENDING], `c1-amb-091#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/N_C1_PENDING], `c1-amb-166#0` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/N_C1_PENDING]
- Archétypes — CANDIDAT_A_EXAMINER (1) : `apnea_supervised` [B_SUPPOSED]
- Archétypes — INCOMPATIBLE (1) : `swim_endurance` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED]
- Périmètres C0 — INCOMPATIBLE (1) : `composition_respiration.breath_control:autonomous_supervised_pool` [B_SUPPOSED/R_MANUAL_REVIEW/S_PROPOSED]
- Protocoles — INCOMPATIBLE (1) : `proto:dry_static_supervised_time` [P_UNBOUND]

### c5m-11 — `energy.anaerobic_capacity` modality=hyrox

- **Aucun protocole valide** : Percentiles de stations = statistique de population, pas une mesure individuelle (candidat seulement).
- Exigences C1 — INCOMPATIBLE (11) : `c1-amb-008#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION], `c1-amb-058#4` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_PROPOSAL_CONTRADICTION/N_C1_FACET_PENDING], `c1-amb-061#0` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_PROPOSAL_CONTRADICTION/N_C1_FACET_PENDING], `c1-amb-093#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_UNKNOWN_TARGET/N_C1_PENDING], `c1-amb-101#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION], `c1-amb-106#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_UNKNOWN_TARGET/N_C1_PENDING], `c1-amb-120#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION], `c1-amb-127#0` [B_SUPPOSED/F_UNKNOWN_TARGET/N_C1_PENDING/R_MANUAL_REVIEW], `c1-amb-128#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION], `c1-amb-158#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION], `c1-amb-187#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION]
- Archétypes — INCOMPATIBLE (2) : `road_5k` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_CONTRADICTION], `combat_conditioning` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED/F_UNKNOWN_TARGET]
- Périmètres C0 — CANDIDAT_A_EXAMINER (1) : `energy.anaerobic_capacity:hybrid_stations` [B_SUPPOSED/F_UNKNOWN_TARGET/S_PROPOSED]
- Propositions P — INCOMPATIBLE (2) : `P-15` [P_NOT_APPROVED/P_OTHER_CAPACITY], `P-17` [P_NOT_APPROVED/P_OTHER_CAPACITY]
- Protocoles — CANDIDAT_A_EXAMINER (1) : `proto:hyrox_station_benchmarks` [P_BINDING]

### c5m-12 — `skill.hybrid_transitions` (aucune facette C0)

- **Aucun protocole valide** : Aucun protocole ne mesure les transitions ; les chronos de station n'en rendent pas compte.
- Exigences C1 — CANDIDAT_A_EXAMINER (8) : `c1-amb-024#3` [B_SUPPOSED/N_C1_PENDING], `c1-amb-025#3` [B_SUPPOSED/N_C1_PENDING], `c1-amb-026#3` [B_SUPPOSED/N_C1_PENDING], `c1-amb-027#3` [B_SUPPOSED/N_C1_PENDING], `c1-amb-028#2` [B_SUPPOSED/N_C1_PENDING], `c1-amb-029#2` [B_SUPPOSED], `c1-amb-075#4` [B_SUPPOSED/N_C1_PENDING], `c1-amb-081#0` [B_SUPPOSED/N_C1_PENDING]
- Archétypes — CANDIDAT_A_EXAMINER (1) : `hybrid_race` [B_SUPPOSED]
- Archétypes — INCOMPATIBLE (1) : `triathlon` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED]
- Périmètres C0 — CANDIDAT_A_EXAMINER (3) : `skill.hybrid_transitions:personal_hyrox_chain` [B_SUPPOSED/S_PROPOSED], `skill.hybrid_transitions:personal_multisport_brick` [B_SUPPOSED/S_PROPOSED], `skill.hybrid_transitions:typed_multisport_phases` [B_SUPPOSED/S_PROPOSED]
- Propositions P — CANDIDAT_A_EXAMINER (1) : `P-17` [F_KEY_NOT_IN_C0/F_UNKNOWN_METHOD/P_NOT_APPROVED]
- Propositions P — INCOMPATIBLE (1) : `P-15` [P_NOT_APPROVED/P_OTHER_CAPACITY]
- Protocoles — INCOMPATIBLE (1) : `proto:hyrox_station_benchmarks` [P_UNBOUND]

### c5m-13 — `muscle.strength_endurance` (aucune facette C0)

- **Aucun protocole valide** : Percentiles de stations : candidat seulement ; aucune mesure individuelle de force-endurance.
- Exigences C1 — CANDIDAT_A_EXAMINER (17) : `c1-amb-024#1` [B_SUPPOSED/N_C1_FACET_PENDING/N_C1_PENDING], `c1-amb-025#1` [B_SUPPOSED/N_C1_FACET_PENDING/N_C1_PENDING], `c1-amb-026#1` [B_SUPPOSED/N_C1_FACET_PENDING/N_C1_PENDING], `c1-amb-027#1` [B_SUPPOSED/N_C1_FACET_PENDING/N_C1_PENDING], `c1-amb-028#0` [B_SUPPOSED/N_C1_FACET_PENDING/N_C1_PENDING], `c1-amb-029#1` [B_SUPPOSED], `c1-amb-075#2` [B_SUPPOSED/N_C1_FACET_PENDING/N_C1_PENDING], `c1-amb-081#1` [B_SUPPOSED/N_C1_FACET_PENDING/N_C1_PENDING], `c1-amb-092#2` [B_SUPPOSED/D_GENERIC], `c1-amb-097#0` [B_SUPPOSED], `c1-amb-127#1` [B_SUPPOSED/N_C1_PENDING], `c1-amb-134#1` [B_SUPPOSED/D_GENERIC/N_C1_PENDING], `c1-amb-137#0` [B_SUPPOSED/N_C1_PENDING], `c1-amb-147#1` [B_SUPPOSED], `c1-amb-168#2` [B_SUPPOSED/D_GENERIC], `c1-amb-175#0` [B_SUPPOSED], `c1-amb-186#0` [B_SUPPOSED]
- Exigences C1 — INCOMPATIBLE (9) : `c1-amb-023#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-057#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-058#0` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-061#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-116#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-124#1` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-135#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-138#2` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED], `c1-amb-143#3` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED]
- Archétypes — CANDIDAT_A_EXAMINER (1) : `hybrid_race` [B_SUPPOSED]
- Archétypes — INCOMPATIBLE (1) : `combat_conditioning` [B_SUPPOSED/D_TRANSFER_UNJUSTIFIED]
- Périmètres C0 — CANDIDAT_A_EXAMINER (6) : `muscle.strength_endurance:bounded_current_session` [B_SUPPOSED/S_OFFER_ONLY/S_PROPOSED], `muscle.strength_endurance:hybrid_stations` [B_SUPPOSED/S_PROPOSED], `muscle.strength_endurance:legacy_quality` [B_SUPPOSED/S_OFFER_ONLY/S_PROPOSED], `muscle.strength_endurance:observed_exercise_prescription` [B_SUPPOSED/S_OFFER_ONLY/S_PROPOSED], `muscle.strength_endurance:upper_body_repetition_endurance` [B_SUPPOSED/S_PROPOSED], `muscle.strength_endurance:user_authored_session` [B_SUPPOSED/S_OFFER_ONLY/S_PROPOSED]
- Propositions P — CANDIDAT_A_EXAMINER (1) : `P-15` [P_NOT_APPROVED]
- Propositions P — INCOMPATIBLE (1) : `P-17` [P_NOT_APPROVED/P_OTHER_CAPACITY]
- Protocoles — CANDIDAT_A_EXAMINER (1) : `proto:hyrox_station_benchmarks` [F_KEY_NOT_IN_C0/F_UNKNOWN_METHOD/P_BINDING]

### c5m-14 — `composition_respiration.body_composition` (aucune facette C0)

- **Aucun protocole valide** : Mesures grand public non vérifiées (candidat seulement).
- Exigences C1 — CORRESPONDANCE_EXACTE (6) : `c1-amb-046#0` [OK], `c1-amb-047#0` [OK], `c1-amb-048#0` [OK], `c1-amb-049#0` [OK], `c1-amb-050#0` [OK], `c1-amb-076#0` [OK]
- Archétypes — CORRESPONDANCE_EXACTE (1) : `body_recomp` [OK]
- Protocoles — CANDIDAT_A_EXAMINER (1) : `proto:body_comp_user_measures` [P_BINDING]

