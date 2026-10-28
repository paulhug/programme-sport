# C0 — rattachement exhaustif proposé

**AWAITING_CLAUDE.** Tous les liens ci-dessous sont documentaires. Les liens hérités sont des proxys ; les liens curatés restent non relus. Aucun score ou poids fin n’est déduit. Les paramètres exacts sont conservés dans `bindings.proposal.json`.

## Qualités

| Qualité existante | Compatibilité proposée (aucune conversion) |
|---|---|
| `aerobic` · Endurance aérobie | `energy.aerobic_base` |
| `core` · Gainage | `muscle.core_stability` |
| `grip` · Préhension | `muscle.grip_strength`, `muscle.grip_endurance` |
| `hybrid` · Effort hybride | `energy.anaerobic_capacity`, `muscle.strength_endurance`, `skill.hybrid_transitions` |
| `legs` · Jambes | `muscle.squat_strength`, `muscle.hinge_strength`, `muscle.strength_endurance` |
| `mobility` · Mobilité | `mechanics.hip_mobility`, `mechanics.shoulder_mobility`, `mechanics.ankle_mobility`, `mechanics.thoracic_mobility` |
| `pull` · Tirage | `muscle.pull_strength`, `muscle.relative_strength`, `muscle.strength_endurance` |
| `push` · Poussée | `muscle.push_strength`, `muscle.relative_strength`, `muscle.strength_endurance` |
| `ruck` · Marche chargée | `terrain.loaded_carry_endurance`, `muscle.carry_strength` |
| `run` · Course spécifique | `energy.aerobic_base`, `energy.threshold`, `energy.max_aerobic_power`, `skill.running` |

## Exercices — 203/203

| Exercice du pack | Liens proposés |
|---|---|
| `airbike` · Vélo à air avec bras mobiles | `energy.aerobic_base` (LEGACY_PROXY); `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ankle` · Mobilité de cheville | `mechanics.ankle_mobility` (CURATED_TRANSFER) |
| `arch_hold` · Maintien dorsal en arc | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `arm_circle` · Cercles d’épaules et de bras | `mechanics.shoulder_mobility` (CURATED_TRANSFER) |
| `arnold_press` · Développé Arnold assis | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `back_extension` · Extension de hanche sur banc à 45° | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `back_squat` · Squat arrière à la barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bar_curl` · Curl biceps à la barre | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bar_muscleup` · Muscle-up strict à la barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bar_rdl` · Soulevé de terre roumain à la barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bar_row` · Tirage barre buste incliné | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `battle_rope` · Vagues alternées aux cordes | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bear_crawl` · Marche de l’ours | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bench` · Développé couché à la barre | `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `biceps_curl` · Flexion des coudes avec haltères | `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bike_easy` · Vélo stationnaire facile | `energy.aerobic_base` (LEGACY_PROXY); `skill.cycling` (CURATED_TRANSFER) |
| `bird_dog` · Extension bras-jambe à quatre pattes | `muscle.core_stability` (LEGACY_PROXY) |
| `box_jump` · Saut sur box | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `mechanics.impact_tolerance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `box_squat` · Squat à la barre vers un banc | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `breathing` · Respiration calme | `composition_respiration.breath_control` (CURATED_TRANSFER) |
| `bridge` · Pont fessier | `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `broad_jump` · Saut en longueur sans élan | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `mechanics.impact_tolerance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `bulgarian_split` · Fente bulgare avec haltères | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.eccentric_tolerance` (CURATED_TRANSFER); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `burpee` · Burpee avec passage au sol et saut | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.impact_tolerance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `burpee_bar` · Burpee face à la barre et saut | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.impact_tolerance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `burpee_box` · Burpee et franchissement de box | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.impact_tolerance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `burpee_step` · Burpee marché sans saut ni pompe | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.impact_tolerance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `butterfly_pullup` · Tractions en cycle butterfly | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `cable_crunch` · Enroulement du buste à la poulie | `muscle.core_stability` (LEGACY_PROXY) |
| `cable_curl` · Curl biceps à la poulie | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `cable_fly` · Écartés debout à la poulie | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `cable_kickback` · Extension de hanche à la poulie | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `cable_lateral` · Élévation latérale à la poulie | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `calf` · Élévation du mollet | `muscle.strength_endurance` (LEGACY_PROXY) |
| `calf_seated` · Mollets assis à la machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `cat_cow` · Mobilité douce du dos à quatre pattes | `mechanics.thoracic_mobility` (CURATED_TRANSFER) |
| `chest_bar` · Tractions poitrine à la barre strictes | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `chest_press` · Développé à la machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `chest_row` · Tirage haltères poitrine sur banc | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `chinup` · Tractions supination | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `clean_jerk` · Épaulé-jeté | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `close_bench` · Développé couché prise rapprochée | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `combat_shadow` · Boxe sans contact · gestes déjà appris | `skill.combat` (CURATED_TRANSFER) |
| `cossack` · Squat cosaque | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `mechanics.hip_mobility` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `crunch` · Petit enroulement abdominal | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_bench` · Développé couché avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_clean` · Épaulé avec deux haltères | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_fly` · Écartés avec haltères au banc | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_front_squat` · Squat avant avec deux haltères | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_hang_clean` · Épaulé haltères depuis la suspension | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_lunge` · Fentes arrière avec haltères | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_press` · Développé épaules avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_push_jerk` · Jeté en puissance avec haltères | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_push_press` · Développé haltères avec impulsion | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_rdl` · Soulevé de terre roumain avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_row` · Tirage d’un haltère avec appui | `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_snatch` · Arraché à un haltère | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_step_up` · Montée sur box avec haltères | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.eccentric_tolerance` (CURATED_TRANSFER); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `db_thruster` · Thruster avec deux haltères | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `dead_bug` · Insecte mort alterné | `muscle.core_stability` (LEGACY_PROXY) |
| `dead_hang` · Suspension à la barre | `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `deadlift` · Soulevé de terre à la barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `diamond_pushup` · Pompes prise rapprochée | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `dips` · Dips aux barres parallèles | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `double_calf` · Élévations des mollets sur deux pieds | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `double_under` · Corde à sauter, double tour | `energy.aerobic_base` (LEGACY_PROXY); `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.impact_tolerance` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ez_curl` · Curl à la barre EZ | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `face_pull` · Tirage à la corde vers le visage | `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `farmer` · Marche du fermier | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.carry_strength` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.grip_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY); `terrain.loaded_carry_endurance` (CURATED_TRANSFER) |
| `floor_press` · Développé avec haltères au sol | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `front_plank` · Gainage sur avant-bras | `muscle.core_stability` (LEGACY_PROXY) |
| `front_rack_lunge` · Fentes en position front rack | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `front_raise` · Élévations frontales avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `front_squat` · Squat avant à la barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ghd_hip_extension` · Extension de hanche sur GHD | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ghd_situp` · Redressement du buste sur GHD | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `goblet_squat` · Squat gobelet | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `good_morning` · Inclinaison du buste barre sur le dos | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hack_squat` · Squat à la machine hack | `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hammer_curl` · Curl marteau | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `handstand` · Équilibre sur les mains face au mur | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `mechanics.joint_stability` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `handstand_walk` · Marche sur les mains | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `mechanics.joint_stability` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hang_power_clean` · Épaulé en puissance depuis la suspension | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hang_snatch` · Arraché en puissance depuis la suspension | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hanging_knee` · Relevé de genoux suspendu | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hip90` · Rotations de hanche assises | `mechanics.hip_mobility` (CURATED_TRANSFER) |
| `hip_abduction` · Abduction de hanche à la machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hip_adduction` · Adduction de hanche à la machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hip_hinge` · Charnière de hanche sans charge | `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hip_stretch` · Étirement doux des fléchisseurs de hanche | `mechanics.hip_mobility` (CURATED_TRANSFER) |
| `hip_thrust` · Extension de hanche sur banc à la barre | `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hollow_hold` · Maintien en cuillère jambes allongées | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hollow_rock` · Balancement en cuillère | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `hollow_tuck` · Gainage creux groupé | `muscle.core_stability` (LEGACY_PROXY) |
| `hspu` · Pompes en équilibre au mur strictes | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `incline_bar_bench` · Développé incliné à la barre | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `incline_curl` · Curl incliné avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `incline_db_bench` · Développé incliné avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `incline_pushup` · Pompes inclinées sur banc | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `inverted_row` · Tirage inversé sous barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kb_american` · Balancement de kettlebell au-dessus de la tête | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kb_clean` · Épaulé avec kettlebell à un bras | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kb_deadlift` · Soulevé de terre avec kettlebell | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kb_snatch` · Arraché de kettlebell à un bras | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kb_swing` · Balancement de kettlebell à hauteur de poitrine | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kip_swing` · Balancement gymnique à la barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kipping_pullup` · Tractions avec balancement gymnique | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `kipping_toes_bar` · Pieds à la barre avec balancement | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `knee_march` · Marche avec montée de genou | `energy.aerobic_base` (LEGACY_PROXY) |
| `knee_pushup` · Pompes sur les genoux | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `knees_elbows` · Genoux aux coudes stricts | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `l_sit` · Équerre sur parallettes | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `landmine_press` · Développé à la landmine à un bras | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `lat_pulldown` · Tirage vertical devant la poitrine | `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `lateral_lunge` · Fente latérale | `mechanics.balance` (CURATED_TRANSFER); `mechanics.hip_mobility` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `lateral_raise` · Élévations latérales avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `leg_curl` · Flexion des jambes assise | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `leg_extension` · Extension des jambes assise | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `leg_press` · Presse à cuisses | `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `leg_swing` · Balancements de jambe contrôlés | `mechanics.hip_mobility` (CURATED_TRANSFER) |
| `low_row` · Tirage horizontal à la poulie | `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `lying_leg_curl` · Flexion des jambes allongée | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `medball_clean` · Épaulé de médecine-ball | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `mountain_climber` · Montées de genoux en planche | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `neutral_pullup` · Tractions prise neutre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `overhead_lunge` · Fentes haltère au-dessus de la tête | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `overhead_squat` · Squat barre au-dessus de la tête | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `overhead_triceps` · Extension triceps au-dessus de la tête | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `pallof` · Poussée antirotation | `muscle.core_stability` (LEGACY_PROXY) |
| `pec_deck` · Écartés à la machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `pike_pushup` · Pompes en V | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `pistol` · Squat sur une jambe | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `mechanics.joint_stability` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `power_clean` · Épaulé en puissance depuis le sol | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `power_snatch` · Arraché en puissance | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `preacher_curl` · Curl au pupitre | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `pullover` · Pull-over avec haltère | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `pullup` · Tractions pronation | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `push_jerk` · Jeté en puissance | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `push_press` · Développé avec impulsion des jambes | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `pushup` · Pompes au sol | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `reverse_crunch` · Enroulement du bassin au sol | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `reverse_curl` · Curl prise pronation | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `reverse_fly` · Oiseau buste incliné avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `reverse_lunge` · Fente arrière | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.eccentric_tolerance` (CURATED_TRANSFER); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `reverse_pec_deck` · Oiseau à la machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ring_dip` · Dips aux anneaux | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ring_muscleup` · Muscle-up strict aux anneaux | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ring_pushup` · Pompes aux anneaux | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.relative_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `ring_row` · Tirage aux anneaux | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `rope_climb` · Montée de corde avec verrouillage des pieds | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY); `skill.climbing` (CURATED_TRANSFER) |
| `rower` · Rameur ergomètre | `energy.aerobic_base` (LEGACY_PROXY); `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `run` · Course facile | `energy.aerobic_base` (LEGACY_PROXY); `mechanics.impact_tolerance` (CURATED_TRANSFER); `skill.running` (CURATED_TRANSFER) |
| `scap_pull` · Traction scapulaire | `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `scap_pushup` · Pompes scapulaires | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `shoulder_machine` · Développé épaules à la machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `shoulder_tap` · Touches d’épaules en appui | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `shrug` · Haussement d’épaules avec haltères | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `side_plank` · Gainage latéral | `muscle.core_stability` (LEGACY_PROXY) |
| `single_bridge` · Pont fessier sur une jambe | `mechanics.balance` (CURATED_TRANSFER); `mechanics.joint_stability` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `single_rdl` · Soulevé de terre roumain sur une jambe | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `mechanics.joint_stability` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.eccentric_tolerance` (CURATED_TRANSFER); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `single_under` · Corde à sauter, un tour | `energy.aerobic_base` (LEGACY_PROXY); `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `mechanics.impact_tolerance` (CURATED_TRANSFER); `mechanics.joint_stability` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `sit_stand` · Assis-debout sur banc | `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `situp` · Redressement du buste au sol | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `skierg` · Ergomètre de ski | `energy.aerobic_base` (LEGACY_PROXY); `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `skullcrusher` · Extension triceps allongée | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `slam_ball` · Lancer de ballon au sol | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `sled_pull` · Tirage de traîneau à la corde | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `sled_push` · Poussée de traîneau | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `smith_squat` · Squat guidé à la Smith machine | `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `snatch_balance` · Chute d’arraché | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `split_jerk` · Jeté en fente | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `split_squat` · Fente statique | `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.eccentric_tolerance` (CURATED_TRANSFER); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `squat` · Squat au poids du corps | `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `squat_clean` · Épaulé en flexion | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `squat_snatch` · Arraché en flexion | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `step_up` · Montée sur marche basse | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.eccentric_tolerance` (CURATED_TRANSFER); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `straight_pulldown` · Tirage bras allongés à la poulie | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `strict_press` · Développé militaire à la barre | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `suitcase` · Marche valise à une main | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.carry_strength` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.grip_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY); `terrain.loaded_carry_endurance` (CURATED_TRANSFER) |
| `sumo_deadlift` · Soulevé de terre sumo | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `sumo_high_pull` · Soulevé sumo et tirage haut | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `sumo_squat` · Squat sumo avec kettlebell | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `swim_freestyle` · Crawl en piscine | `composition_respiration.breath_control` (CURATED_TRANSFER); `energy.aerobic_base` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY); `skill.swimming` (CURATED_TRANSFER) |
| `tbar_row` · Tirage à la T-bar | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `thoracic` · Rotation thoracique couchée | `mechanics.thoracic_mobility` (CURATED_TRANSFER) |
| `thruster` · Squat avant et développé enchaînés | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `toes_bar` · Pieds à la barre stricts | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `trap_deadlift` · Soulevé de terre avec trap bar | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.hinge_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `triceps_kickback` · Extension triceps buste incliné | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `triceps_pushdown` · Extension des triceps à la poulie | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `turkish_getup` · Relevé turc avec haltère | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `vup` · Fermeture en V | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `walk` · Marche facile | `energy.aerobic_base` (LEGACY_PROXY) |
| `walking_lunge` · Fentes marchées | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `wall_ball` · Squat et lancer de ballon au mur | `energy.anaerobic_capacity` (LEGACY_PROXY); `energy.anaerobic_power` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.power` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |
| `wall_pushup` · Pompes au mur | `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `wall_slide` · Glissement des bras au mur | `mechanics.shoulder_mobility` (CURATED_TRANSFER) |
| `wall_walk` · Marche au mur sur les mains | `energy.anaerobic_capacity` (LEGACY_PROXY); `mechanics.balance` (CURATED_TRANSFER); `mechanics.joint_stability` (CURATED_TRANSFER); `muscle.core_stability` (LEGACY_PROXY); `muscle.push_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `woodchop` · Rotation diagonale à la poulie | `muscle.core_stability` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY) |
| `wrist_curl` · Flexion du poignet avec haltère | `muscle.grip_endurance` (LEGACY_PROXY) |
| `wrist_extension` · Extension du poignet avec haltère | `muscle.grip_endurance` (LEGACY_PROXY) |
| `wrist_rocks` · Préparation des poignets en appui | `mechanics.joint_stability` (CURATED_TRANSFER) |
| `zercher_squat` · Squat Zercher depuis le rack | `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.core_stability` (LEGACY_PROXY); `muscle.squat_strength` (CURATED_TRANSFER); `muscle.strength_endurance` (LEGACY_PROXY) |

## Tests — 15/15

| Protocole | Unité source | Liens et nature |
|---|---|---|
| `cooper_720` | mètres | `energy.aerobic_base` (PROXY_ONLY); `energy.max_aerobic_power` (PROXY_ONLY) |
| `dips_max` | répétitions | `muscle.relative_strength` (PROXY_ONLY); `muscle.strength_endurance` (QUALIFIED_PROTOCOL) |
| `hang_max` | secondes | `muscle.grip_endurance` (QUALIFIED_PROTOCOL); `muscle.grip_strength` (PROXY_ONLY) |
| `leger_20m` | navettes | `energy.aerobic_base` (PROXY_ONLY); `energy.max_aerobic_power` (PROXY_ONLY) |
| `plank_120` | secondes | `muscle.core_stability` (QUALIFIED_PROTOCOL) |
| `pullup_max` | répétitions | `muscle.relative_strength` (PROXY_ONLY); `muscle.strength_endurance` (QUALIFIED_PROTOCOL) |
| `pushup_120` | répétitions | `muscle.strength_endurance` (QUALIFIED_PROTOCOL) |
| `pushup_max` | répétitions | `muscle.strength_endurance` (QUALIFIED_PROTOCOL) |
| `pushup_submax` | répétitions | `muscle.strength_endurance` (PROXY_ONLY) |
| `run_10k` | secondes | `energy.aerobic_base` (QUALIFIED_PROTOCOL); `energy.threshold` (PROXY_ONLY) |
| `run_15k` | secondes | `energy.aerobic_base` (QUALIFIED_PROTOCOL); `energy.threshold` (PROXY_ONLY) |
| `run_21k` | secondes | `energy.aerobic_base` (QUALIFIED_PROTOCOL); `energy.threshold` (PROXY_ONLY) |
| `run_30k` | secondes | `energy.aerobic_base` (QUALIFIED_PROTOCOL); `energy.threshold` (PROXY_ONLY) |
| `run_42k` | secondes | `energy.aerobic_base` (QUALIFIED_PROTOCOL); `energy.threshold` (PROXY_ONLY) |
| `run_5k` | secondes | `energy.aerobic_base` (QUALIFIED_PROTOCOL); `energy.threshold` (PROXY_ONLY) |

## Sports — 9/9

| Sport du pack | Liens proposés |
|---|---|
| `bike` | `energy.aerobic_base` (LEGACY_PROXY); `muscle.hinge_strength` (LEGACY_PROXY); `muscle.squat_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY); `skill.cycling` (CURATED_CONTEXT) |
| `climb` | `muscle.core_stability` (LEGACY_PROXY); `muscle.grip_endurance` (LEGACY_PROXY); `muscle.grip_strength` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY); `skill.climbing` (CURATED_CONTEXT) |
| `combat` | `skill.combat` (CURATED_CONTEXT) |
| `hyrox` | `energy.aerobic_base` (LEGACY_PROXY); `energy.anaerobic_capacity` (LEGACY_PROXY); `muscle.hinge_strength` (LEGACY_PROXY); `muscle.squat_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY); `skill.hybrid_transitions` (CURATED_CONTEXT) |
| `mobility` | `mechanics.ankle_mobility` (LEGACY_PROXY); `mechanics.hip_mobility` (LEGACY_PROXY); `mechanics.shoulder_mobility` (LEGACY_PROXY); `mechanics.thoracic_mobility` (LEGACY_PROXY) |
| `ruck` | `energy.aerobic_base` (LEGACY_PROXY); `muscle.carry_strength` (LEGACY_PROXY); `muscle.hinge_strength` (LEGACY_PROXY); `muscle.squat_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY); `terrain.loaded_carry_endurance` (CURATED_CONTEXT) |
| `run` | `energy.aerobic_base` (LEGACY_PROXY); `energy.max_aerobic_power` (LEGACY_PROXY); `energy.threshold` (LEGACY_PROXY); `skill.running` (CURATED_CONTEXT) |
| `swim` | `energy.aerobic_base` (LEGACY_PROXY); `muscle.pull_strength` (LEGACY_PROXY); `muscle.relative_strength` (LEGACY_PROXY); `muscle.strength_endurance` (LEGACY_PROXY); `skill.swimming` (CURATED_CONTEXT) |
| `walk` | `energy.aerobic_base` (LEGACY_PROXY); `terrain.ascent` (CURATED_CONTEXT); `terrain.technical_descent` (CURATED_CONTEXT) |

## Propriétaires existants — 23

| Identifiant documentaire | Rôle actuel | Point d’entrée | Compte comme méthode |
|---|---|---|---|
| `legacy.aquatic_learning` | PEDAGOGICAL_READER | `AquaticLearning.suggested` | non |
| `legacy.assessment_battery` | ASSESSMENT | `AssessmentBatteryEngine.build` | non |
| `legacy.benchmark_planning` | ASSESSMENT | `BenchmarkPlanning.create` | non |
| `legacy.brick_programs` | SPECIALIZED_GENERATOR | `BrickPrograms.build` | oui, selon périmètre et nature du support |
| `legacy.coach` | COMPOSER | `Coach.build` | non |
| `legacy.combat_training` | SAFETY_GATE | `CombatTraining.check` | non |
| `legacy.engine` | GENERATOR | `Engine.recommend` | oui, selon périmètre et nature du support |
| `legacy.feasibility` | FEASIBILITY_READER | `RaceFeasibility.facts` | non |
| `legacy.first_assessment` | ASSESSMENT | `FirstAssessment.build` | non |
| `legacy.grip_programs` | SPECIALIZED_GENERATOR | `GripPrograms.build` | oui, selon périmètre et nature du support |
| `legacy.hyrox_chain` | NORMALIZER | `HyroxChain.of` | non |
| `legacy.hyrox_programs` | SPECIALIZED_GENERATOR | `HyroxPrograms.build` | oui, selon périmètre et nature du support |
| `legacy.long_distance_calibration` | CALIBRATOR | `LongDistanceCalibration.calibrate` | non |
| `legacy.multisport_contract` | NORMALIZER | `MultisportContract.disciplinesContributing` | non |
| `legacy.prescription_planning` | PREPARER | `PrescriptionPlanning.prepare` | oui, selon périmètre et nature du support |
| `legacy.roadmap` | PHASER | `AdaptiveRoadmapEngine.buildForGoal` | non |
| `legacy.run_on_demand` | SPECIALIZED_GENERATOR | `RunSessionsOnDemand.build` | oui, selon périmètre et nature du support |
| `legacy.running_programs` | SPECIALIZED_GENERATOR | `RunningPrograms.build` | oui, selon périmètre et nature du support |
| `legacy.session_on_demand` | GENERATOR | `SessionOnDemand.propose` | oui, selon périmètre et nature du support |
| `legacy.simulator` | SIMULATOR | `TrajectorySimulator.simulate` | non |
| `legacy.sport_planner` | SCHEDULER | `SportPlanner.plan` | non |
| `legacy.swim_school` | PEDAGOGICAL_GENERATOR | `SwimSchool.prepare` | oui, selon périmètre et nature du support |
| `legacy.workout_studio` | PREPARER | `WorkoutStudio.prepare` | oui, selon périmètre et nature du support |
