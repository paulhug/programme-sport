# Alignement ontologie provisoire → C0 (Claude)

Lot **C1** conserve des identifiants `prov:*` jusqu'à validation Claude de l'ontologie v1
(relais CW-UX27-011 / lot C0).

Ce fichier est la **table d'alignement versionnée**. Elle est volontairement provisoire :
aucune ligne `final` n'est remplie tant que Claude n'a pas tranché.

| id provisoire (C1) | id C0 final (à venir) | statut | notes |
| --- | --- | --- | --- |
| `prov:aerobic_base` | — | pending_claude | |
| `prov:threshold` | — | pending_claude | |
| `prov:vo2max` | — | pending_claude | |
| `prov:anaerobic_capacity` | — | pending_claude | |
| `prov:ultra_endurance` | — | pending_claude | |
| `prov:cardiac_recovery` | — | pending_claude | |
| `prov:force_pull` | — | pending_claude | |
| `prov:force_push` | — | pending_claude | |
| `prov:force_squat` | — | pending_claude | |
| `prov:force_hinge` | — | pending_claude | |
| `prov:force_carry` | — | pending_claude | |
| `prov:relative_strength` | — | pending_claude | |
| `prov:power` | — | pending_claude | |
| `prov:strength_endurance` | — | pending_claude | |
| `prov:eccentric_tolerance` | — | pending_claude | |
| `prov:core` | — | pending_claude | |
| `prov:grip` | — | pending_claude | |
| `prov:impact_tolerance` | — | pending_claude | |
| `prov:hip_rom_abduction` | — | pending_claude | |
| `prov:hip_rom_flexion` | — | pending_claude | |
| `prov:shoulder_rom` | — | pending_claude | |
| `prov:ankle_rom` | — | pending_claude | |
| `prov:thoracic_mobility` | — | pending_claude | |
| `prov:stability` | — | pending_claude | |
| `prov:balance` | — | pending_claude | |
| `prov:proprioception` | — | pending_claude | |
| `prov:elevation_gain` | — | pending_claude | |
| `prov:technical_descent` | — | pending_claude | |
| `prov:load_carry` | — | pending_claude | |
| `prov:heat_tolerance` | — | pending_claude | |
| `prov:altitude` | — | pending_claude | |
| `prov:night_navigation` | — | pending_claude | |
| `prov:body_composition` | — | pending_claude | |
| `prov:static_dry_apnea` | — | pending_claude | |
| `prov:breath_control` | — | pending_claude | |
| `prov:skill_discipline` | — | pending_claude | |
| `prov:swim_endurance` | — | pending_claude | |
| `prov:bike_endurance` | — | pending_claude | |
| `prov:hybrid_station_endurance` | — | pending_claude | |
| `prov:road_marathon` | — | pending_claude | archétype |
| `prov:road_half` | — | pending_claude | archétype |
| `prov:road_10k` | — | pending_claude | archétype |
| `prov:road_5k` | — | pending_claude | archétype |
| `prov:ultra_trail_mountain` | — | pending_claude | archétype |
| `prov:trail_endurance` | — | pending_claude | archétype |
| `prov:hybrid_race` | — | pending_claude | archétype |
| `prov:rom_target` | — | pending_claude | archétype |
| `prov:strength_general` | — | pending_claude | archétype |
| `prov:body_recomp` | — | pending_claude | archétype |
| `prov:explore_discipline` | — | pending_claude | archétype |
| `prov:triathlon` | — | pending_claude | archétype |
| `prov:ironman` | — | pending_claude | archétype |
| `prov:habit_consistency` | — | pending_claude | archétype |
| `prov:climbing` | — | pending_claude | archétype |
| `prov:combat_conditioning` | — | pending_claude | archétype |
| `prov:apnea_supervised` | — | pending_claude | archétype |
| `prov:ski_mountaineering` | — | pending_claude | archétype |
| `prov:rowing` | — | pending_claude | archétype |

Après décision Claude : remplir la colonne `id C0 final`, passer le statut à `aligned`,
puis faire évoluer le corpus (script de migration, sans changer le sens des cas).
