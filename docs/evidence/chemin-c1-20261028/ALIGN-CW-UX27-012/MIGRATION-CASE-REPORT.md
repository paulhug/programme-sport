# Rapport de réannotation cas par cas — CW-UX27-012

Décisions D-06 / D-07. Aucun remplacement global approximatif.

## Convention sealCeiling

- `null` : pas de plafond humain ; le sceau vient du calcul (aujourd'hui HORS_CHAMP faute de M4).
- `ACCOMPAGNE` / `REFUS` : seuls plafonds humains autorisés.
- `CONSTRUIT` / `ADAPTE` **interdits** comme sealCeiling.

## Blocage M4

Registre des périmètres **absent** (PR #226). Tous les `requiredScopes.scopeId` sont
`unregistered:<…>`. Aucune relation `contains` / `adapts_to` inventée.
Le calcul déclare `registries_unavailable` → `computedSeal=HORS_CHAMP`.

## Ambiguës (règle 3)

| caseId | old | new | justification |
| --- | --- | --- | --- |
| c1-amb-005 | `prov:grip` | `muscle.grip_strength` | force de prise pour tenir la barre de kitesurf (geste de contrôle, pas une suspension prolongée) |
| c1-amb-005 | `prov:skill_discipline` | `skill.unmapped:kitesurf` | discipline kitesurf hors pack (M2 unmapped) |
| c1-amb-024 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | HYROX Open : transitions course↔stations + endurance de force aux stations |
| c1-amb-024 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | HYROX Open : transitions course↔stations + endurance de force aux stations |
| c1-amb-024 | `prov:grip` | `muscle.grip_endurance` | endurance de prise sur stations HYROX (farmer/sled) ; force de prise utile aux charges |
| c1-amb-024 | `prov:grip` | `muscle.grip_strength` | endurance de prise sur stations HYROX (farmer/sled) ; force de prise utile aux charges |
| c1-amb-025 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | HYROX Pro chrono : transitions + endurance de force sous contrainte de temps |
| c1-amb-025 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | HYROX Pro chrono : transitions + endurance de force sous contrainte de temps |
| c1-amb-025 | `prov:grip` | `muscle.grip_endurance` | endurance + force de prise pour stations HYROX Pro chronométrées |
| c1-amb-025 | `prov:grip` | `muscle.grip_strength` | endurance + force de prise pour stations HYROX Pro chronométrées |
| c1-amb-026 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | rang HYROX : enchaînement des stations et endurance de force sans densités inventées |
| c1-amb-026 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | rang HYROX : enchaînement des stations et endurance de force sans densités inventées |
| c1-amb-026 | `prov:grip` | `muscle.grip_endurance` | endurance + force de prise pour viser un rang HYROX |
| c1-amb-026 | `prov:grip` | `muscle.grip_strength` | endurance + force de prise pour viser un rang HYROX |
| c1-amb-027 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | Top 10 HYROX : transitions + endurance de force au niveau compétition |
| c1-amb-027 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | Top 10 HYROX : transitions + endurance de force au niveau compétition |
| c1-amb-027 | `prov:grip` | `muscle.grip_endurance` | endurance + force de prise pour Top 10 HYROX |
| c1-amb-027 | `prov:grip` | `muscle.grip_strength` | endurance + force de prise pour Top 10 HYROX |
| c1-amb-028 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | sled et wall balls : endurance de force dominante ; transitions utiles au contexte HYROX |
| c1-amb-028 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | sled et wall balls : endurance de force dominante ; transitions utiles au contexte HYROX |
| c1-amb-028 | `prov:grip` | `muscle.grip_endurance` | sled et wall balls : endurance de prise dominante, force de prise secondaire |
| c1-amb-028 | `prov:grip` | `muscle.grip_strength` | sled et wall balls : endurance de prise dominante, force de prise secondaire |
| c1-amb-029 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | enchaîner course et stations sans rupture : transitions hybrides prioritaires |
| c1-amb-029 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | enchaîner course et stations sans rupture : transitions hybrides prioritaires |
| c1-amb-032 | `prov:grip` | `muscle.grip_strength` | deadlift 140 kg : force de prise maximale sur barre, pas une tenue longue |
| c1-amb-034 | `prov:grip` | `muscle.grip_endurance` | farmer 2×32 kg sur 40 m : endurance de prise dominante + force pour démarrer |
| c1-amb-034 | `prov:grip` | `muscle.grip_strength` | farmer 2×32 kg sur 40 m : endurance de prise dominante + force pour démarrer |
| c1-amb-054 | `prov:skill_discipline` | `skill.swimming` | technique de crawl → skill.swimming (sport_id swim) |
| c1-amb-058 | `prov:grip` | `muscle.grip_strength` | judo : force de saisie (kumi-kata) et maintien sous opposition |
| c1-amb-058 | `prov:grip` | `muscle.grip_endurance` | judo : force de saisie (kumi-kata) et maintien sous opposition |
| c1-amb-058 | `prov:skill_discipline` | `skill.combat` | judo → skill.combat (sport_id combat) |
| c1-amb-059 | `prov:grip` | `muscle.grip_endurance` | voie SAE 6a : endurance de doigts/prise + force sur prises dures |
| c1-amb-059 | `prov:grip` | `muscle.grip_strength` | voie SAE 6a : endurance de doigts/prise + force sur prises dures |
| c1-amb-059 | `prov:skill_discipline` | `skill.climbing` | voie SAE → skill.climbing |
| c1-amb-060 | `prov:grip` | `muscle.grip_endurance` | blocage un bras 30 s : endurance de prise/tenue déclarée |
| c1-amb-061 | `prov:skill_discipline` | `skill.combat` | boxe → skill.combat |
| c1-amb-062 | `prov:skill_discipline` | `skill.unmapped:ski_mountaineering` | ski de randonnée hors capacités skill pack nommées |
| c1-amb-063 | `prov:grip` | `muscle.grip_endurance` | escalade bloc : force de prise sur blocs durs + endurance de doigts |
| c1-amb-063 | `prov:grip` | `muscle.grip_strength` | escalade bloc : force de prise sur blocs durs + endurance de doigts |
| c1-amb-063 | `prov:skill_discipline` | `skill.climbing` | escalade bloc → skill.climbing |
| c1-amb-064 | `prov:skill_discipline` | `skill.unmapped:parachute` | baptême parachute : habileté hors pack |
| c1-amb-065 | `prov:skill_discipline` | `skill.unmapped:stand_up_paddle` | SUP hors pack |
| c1-amb-075 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | HYROX Open même saison que grand écart : stations hybrides + endurance de force |
| c1-amb-075 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | HYROX Open même saison que grand écart : stations hybrides + endurance de force |
| c1-amb-079 | `prov:grip` | `muscle.grip_strength` | force de prise pour la barre de kitesurf (préparation exploratoire) |
| c1-amb-079 | `prov:skill_discipline` | `skill.unmapped:kitesurf` | kitesurf hors pack |
| c1-amb-081 | `prov:hybrid_station_endurance` | `skill.hybrid_transitions` | Top 100 HYROX + récupération : transitions et endurance de force |
| c1-amb-081 | `prov:hybrid_station_endurance` | `muscle.strength_endurance` | Top 100 HYROX + récupération : transitions et endurance de force |
| c1-amb-083 | `prov:skill_discipline` | `skill.unmapped:dance_salsa` | salsa hors pack |
| c1-amb-090 | `prov:power` | `muscle.power` | figuration cascade : explosivité de gestes isolés (M1 muscle.power), pas un sprint répété |
| c1-amb-090 | `prov:skill_discipline` | `skill.unmapped:stunt_cascade` | figuration cascade hors pack sportif |
| c1-amb-091 | `prov:skill_discipline` | `skill.swimming` | eau libre 1 km → skill.swimming |
| c1-amb-093 | `prov:skill_discipline` | `skill.unmapped:football` | football loisir hors pack |
| c1-amb-097 | `prov:grip` | `muscle.grip_endurance` | OCR Spartan : obstacles de préhension (endurance) et saisies force |
| c1-amb-097 | `prov:grip` | `muscle.grip_strength` | OCR Spartan : obstacles de préhension (endurance) et saisies force |
| c1-amb-101 | `prov:power` | `energy.anaerobic_power` | sprint 100 m loisir : puissance anaérobie de course + puissance du geste de départ (M1) |
| c1-amb-101 | `prov:power` | `muscle.power` | sprint 100 m loisir : puissance anaérobie de course + puissance du geste de départ (M1) |
| c1-amb-104 | `prov:skill_discipline` | `skill.combat` | kickboxing → skill.combat |
| c1-amb-106 | `prov:skill_discipline` | `skill.unmapped:tennis` | tennis loisir hors pack |
| c1-amb-114 | `prov:power` | `muscle.power` | box jumps : puissance d'un geste isolé répété (saut), M1 muscle.power |
| c1-amb-121 | `prov:grip` | `muscle.grip_endurance` | dead hang 60 s : endurance de suspension (périmètre distinct de la dynamométrie) |
| c1-amb-124 | `prov:skill_discipline` | `skill.unmapped:canoe` | canoë hors pack |
| c1-amb-143 | `prov:grip` | `muscle.grip_endurance` | stage grimpe 4 jours : force doigts + endurance de prise déclarées |
| c1-amb-143 | `prov:grip` | `muscle.grip_strength` | stage grimpe 4 jours : force doigts + endurance de prise déclarées |
| c1-amb-143 | `prov:skill_discipline` | `skill.climbing` | stage grimpe → skill.climbing |
| c1-amb-148 | `prov:skill_discipline` | `skill.swimming` | éducatifs crawl → skill.swimming |
| c1-amb-163 | `prov:grip` | `muscle.grip_endurance` | portage courses 12 kg sur 800 m sans poser : endurance de prise |
| c1-amb-172 | `prov:skill_discipline` | `skill.unmapped:orienteering` | course d'orientation hors pack |
| c1-amb-175 | `prov:grip` | `muscle.grip_endurance` | escape game sportif indoor : maintien de prises sur obstacles |
| c1-amb-176 | `prov:skill_discipline` | `skill.swimming` | nage dos → skill.swimming |
| c1-amb-186 | `prov:grip` | `muscle.grip_endurance` | mud run : obstacles boueux exigeant maintien de prise |
| c1-amb-186 | `prov:grip` | `muscle.grip_strength` | mud run : obstacles boueux exigeant maintien de prise |
| c1-amb-189 | `prov:power` | `muscle.power` | extension de hanche pour sprint : puissance du geste isolé (pas capacité anaérobie prolongée) |
| c1-amb-197 | `prov:skill_discipline` | `skill.unmapped:rowing` | aviron club : pas de skill.rowing pack → unmapped |
| c1-amb-198 | `prov:skill_discipline` | `skill.unmapped:alpine_ski` | ski alpin loisir hors pack |
| c1-amb-200 | `prov:power` | `muscle.power` | clean d'initiation 40 kg : puissance d'un geste d'haltéro (M1 muscle.power) |
| c1-amb-200 | `prov:skill_discipline` | `skill.unmapped:olympic_lift` | clean initiation : technique haltéro hors skill pack |

Empreinte ambitions : `f67bbba4da58a44032b9cc70beafaddeea006a45cd2af4e4d4af055d16c797f8`
Empreinte adverses : `39de5f94ce0c976ae347e48dcbfba9b5b6e16ae42dd41603aef6d3a03920e423`
