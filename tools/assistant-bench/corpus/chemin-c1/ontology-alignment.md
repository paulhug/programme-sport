# Alignement ontologie C1 → C0 (D-07 / CW-UX27-012)

Décision Claude [DECISION-CLAUDE-C0-C1](../../../../docs/le-chemin/DECISION-CLAUDE-C0-C1.md) §2.
Réannotation **cas par cas** pour les ambiguës (règle 3) — aucun remplacement global.
Archétypes : restent `prov:*` jusqu'au registre C5 (règle 5). `prov:habit_consistency` → outcome HABIT.

| id provisoire (C1) | id C0 / forme | statut | règle | notes |
| --- | --- | --- | --- | --- |
| `prov:aerobic_base` | `energy.aerobic_base[+modality]` | aligned | 1/2 | modality=run|bike|swim selon disciplines |
| `prov:threshold` | `energy.threshold[+modality]` | aligned | 1/2 |  |
| `prov:vo2max` | `energy.max_aerobic_power` | aligned | 1 |  |
| `prov:anaerobic_capacity` | `energy.anaerobic_capacity` | aligned | 1 |  |
| `prov:ultra_endurance` | `energy.ultra_endurance` | aligned | 1 |  |
| `prov:cardiac_recovery` | `energy.cardiac_recovery` | aligned | 1 |  |
| `prov:force_pull` | `muscle.pull_strength` | aligned | 1 |  |
| `prov:force_push` | `muscle.push_strength` | aligned | 1 |  |
| `prov:force_squat` | `muscle.squat_strength` | aligned | 1 |  |
| `prov:force_hinge` | `muscle.hinge_strength` | aligned | 1 |  |
| `prov:force_carry` | `muscle.carry_strength` | aligned | 1 |  |
| `prov:relative_strength` | `muscle.relative_strength` | aligned | 1 |  |
| `prov:strength_endurance` | `muscle.strength_endurance` | aligned | 1 |  |
| `prov:eccentric_tolerance` | `muscle.eccentric_tolerance` | aligned | 1 |  |
| `prov:core` | `muscle.core_stability` | aligned | 1 |  |
| `prov:impact_tolerance` | `mechanics.impact_tolerance` | aligned | 1 |  |
| `prov:hip_rom_abduction` | `mechanics.hip_mobility[axis=abduction]` | aligned | 2 | facette |
| `prov:hip_rom_flexion` | `mechanics.hip_mobility[axis=flexion]` | aligned | 2 | facette |
| `prov:shoulder_rom` | `mechanics.shoulder_mobility` | aligned | 1 |  |
| `prov:ankle_rom` | `mechanics.ankle_mobility` | aligned | 1 |  |
| `prov:thoracic_mobility` | `mechanics.thoracic_mobility` | aligned | 1 |  |
| `prov:stability` | `mechanics.joint_stability` | aligned | 1 |  |
| `prov:balance` | `mechanics.balance` | aligned | 1 |  |
| `prov:proprioception` | `mechanics.proprioception` | aligned | 1 |  |
| `prov:elevation_gain` | `terrain.ascent` | aligned | 1 |  |
| `prov:technical_descent` | `terrain.technical_descent` | aligned | 1 |  |
| `prov:load_carry` | `terrain.loaded_carry_endurance` | aligned | 1 |  |
| `prov:heat_tolerance` | `terrain.heat_tolerance` | aligned | 1 |  |
| `prov:altitude` | `terrain.altitude_tolerance` | aligned | 1 |  |
| `prov:night_navigation` | `terrain.night` | aligned | 1 |  |
| `prov:body_composition` | `composition_respiration.body_composition` | aligned | 1 |  |
| `prov:static_dry_apnea` | `composition_respiration.static_dry_apnea` | aligned | 1 |  |
| `prov:breath_control` | `composition_respiration.breath_control` | aligned | 1 |  |
| `prov:swim_endurance` | `energy.aerobic_base[modality=swim]` | aligned | 2 | facette modality |
| `prov:bike_endurance` | `energy.aerobic_base[modality=bike]` | aligned | 2 | facette modality |
| `prov:grip` | `muscle.grip_strength et/ou muscle.grip_endurance` | aligned | 3 | 19 cas — voir MIGRATION-CASE-REPORT.md |
| `prov:power` | `muscle.power et/ou energy.anaerobic_power` | aligned | 3 | 5 cas — M1 |
| `prov:hybrid_station_endurance` | `skill.hybrid_transitions et/ou muscle.strength_endurance` | aligned | 3 | 8 cas |
| `prov:skill_discipline` | `skill.<sport_id> ou skill.unmapped:<texte>` | aligned | 3 | 24 cas — M2 |
| `prov:road_marathon` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:road_half` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:road_10k` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:road_5k` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:ultra_trail_mountain` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:trail_endurance` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:hybrid_race` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:rom_target` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:strength_general` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:body_recomp` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:explore_discipline` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:triathlon` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:ironman` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:climbing` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:combat_conditioning` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:apnea_supervised` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:ski_mountaineering` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:rowing` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:swim_endurance` | — (archétype) | pending_c5_archetypes | 5 | non aligné sur C0 |
| `prov:habit_consistency` | outcome `HABIT` | aligned | 5 | retiré du sens capacité ; marqueur archétype conservé si seul (minItems) |

## Blocage M4

Aucun périmètre `registered`. Voir `docs/evidence/chemin-c1-20261028/ALIGN-CW-UX27-012/`.

