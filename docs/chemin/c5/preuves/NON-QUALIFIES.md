# Éléments non qualifiés (C5, 2026-10-29)

Rien dans ce dossier n'est qualifié : toutes les méthodes sont `NON_QUALIFIE`, tous les liens `CANDIDAT_RECHERCHE`, toutes les doses `NON_PRESCRIPTIF`. Aucune approbation M4 ni périmètre `QUALIFIED_SCOPED` n'est créé.

## Méthodes

| Méthode | Raison principale | Données nécessaires avant prescription |
| --- | --- | --- |
| `method:hip_rom_v1` | GAP-HIP-01; GAP-HIP-02 | Angle mesuré par axis et par côté avec protocole standardisé; Source vérifiée pour l'abduction; Décision P-13 (amplitude mesurée par axis) et périmètre C0 qualifié; Tolérance/douleur déclarée de la personne |
| `method:eccentric_tolerance_v1` | GAP-ECC-01; GAP-ECC-02 | Protocole de terrain validé (douleur, performance en descente); Données femmes / plus de 40 ans; Périmètre C0 pour muscle.eccentric_tolerance (aucun aujourd'hui) |
| `method:elevation_gain_v1` | GAP-ELE-01; GAP-ELE-02 | Étude d'intervention mesurant une capacité de D+ (m/h ou temps sur montée); Décisions CL-05 et P-02 (facette modalité / distance+dénivelé); Périmètre C0 pour terrain.ascent (aucun aujourd'hui) |
| `method:ultra_endurance_v1` | GAP-ULT-01; GAP-ULT-02 | Étude d'intervention d'entraînement ultra (non trouvée); Historique d'exposition de la personne (durée, D+, nuit); Périmètre C0 côté demande pour energy.ultra_endurance (CL-01 : périmètres existants côté offre) |
| `method:cardiac_recovery_v1` | GAP-CAR-01; GAP-CAR-02 | Protocole HRR fixé et sourcé (intensité, durée, posture, délai); Référence individuelle répétée; Fiabilité du capteur; Périmètre C0 pour energy.cardiac_recovery (aucun aujourd'hui) |
| `method:static_dry_apnea_v1` | GAP-APN-01; GAP-APN-02 | Cadre d'encadrement vérifié (formation, ratio); Liste de contre-indications médicales sourcée; Décision Claude sur le plafond humain (ACCOMPAGNE / REFUS) |
| `method:high_expenditure_v1` | GAP-HEX-01; GAP-HEX-02 | Étude d'intervention chez pratiquants hybrides sains; Historique de blessures; Décisions CL-10 / P-17 (format HYROX officiel vs personnel); Périmètres C0 côté demande (hybrid_stations est côté offre, CL-01) |
| `method:body_composition_training_v1` | GAP-BC-01; GAP-BC-02 | Source sur la fiabilité des mesures grand public; Données pour les moins de 50 ans; Périmètre C0 pour body_composition (aucun aujourd'hui) |

## Références non vérifiées

- `ref:vk_literature_unspecified` — Contexte VK / pente : littérature trail (ex. demands vertical kilometer — à croiser) : Mention vague conservée comme UNVERIFIED ; remplacée en appui par ref:giovanelli2016 (mesure, pas méthode).
- `ref:aida_course_guidelines` — Cadres AIDA (guidelines cours) : buddy, pas d'hyperventilation, recovery breathing : non consultée

## Affirmations TRANSFERT_SUPPOSÉ / HYPOTHÈSE

- `hip-c03` (method:hip_rom_v1, TRANSFERT_SUPPOSÉ) — Un gain de SLR (ischio-jambiers) contribuerait au grand écart longitudinal.
- `hip-c04` (method:hip_rom_v1, HYPOTHÈSE) — Les mêmes modalités amélioreraient l'abduction (grand écart facial).
- `ecc-c03` (method:eccentric_tolerance_v1, TRANSFERT_SUPPOSÉ) — L'effet protecteur observé sur tapis s'appliquerait aux descentes techniques de trail.
- `ecc-c04` (method:eccentric_tolerance_v1, HYPOTHÈSE) — La protection dure plusieurs semaines au-delà de 3 semaines ; un espacement ≥ 7 j serait nécessaire.
- `ele-c02` (method:elevation_gain_v1, TRANSFERT_SUPPOSÉ) — Ces intervalles amélioreraient la capacité à accumuler du D+ en trail.
- `ele-c04` (method:elevation_gain_v1, HYPOTHÈSE) — Une progression hebdomadaire de D+ sans doublement brutal limite le risque.
- `proto:uphill_timed_field` (method:elevation_gain_v1, HYPOTHÈSE) — Montée chronométrée sur pente connue (piste de test)
- `ult-c04` (method:ultra_endurance_v1, HYPOTHÈSE) — Un horizon de 12–24 mois serait nécessaire pour un ultra montagne.
- `ult-c05` (method:ultra_endurance_v1, TRANSFERT_SUPPOSÉ) — Un plan de préparation 180 km se déduirait des revues blessures/nutrition.
- `car-c03` (method:cardiac_recovery_v1, HYPOTHÈSE) — Améliorer la HRR comme objectif d'entraînement en soi.
- `car-c04` (method:cardiac_recovery_v1, TRANSFERT_SUPPOSÉ) — Une montre grand public mesurerait la HRR avec une précision suffisante.
- `apn-c04` (method:static_dry_apnea_v1, HYPOTHÈSE) — Une progression de temps d'apnée sèche encadrée serait transférable à l'apnée en eau.
- `hex-c02` (method:high_expenditure_v1, TRANSFERT_SUPPOSÉ) — Le bénéfice HIIT s'appliquerait à des pratiquants hybrides sains.
- `hex-c05` (method:high_expenditure_v1, HYPOTHÈSE) — Des circuits work:rest de type stations amélioreraient le temps HYROX.
- `bc-c03` (method:body_composition_training_v1, TRANSFERT_SUPPOSÉ) — Les résultats de la méta (≥50 ans) s'appliqueraient aux adultes plus jeunes.
- `bc-c04` (method:body_composition_training_v1, HYPOTHÈSE) — L'entraînement seul atteindrait un pourcentage de masse grasse cible.

## Règles non sourcées (NON_SOURCE)

- method:hip_rom_v1 — Clarifier l'axis visé (flexion ou abduction) et le côté avant toute lecture. → `GAP-HIP-02`
- method:hip_rom_v1 — Échauffement léger avant étirements prolongés. → `GAP-HIP-03`
- method:hip_rom_v1 — Douleur articulaire aiguë ou inflammation : orientation, pas de séance. → `GAP-HIP-03`
- method:hip_rom_v1 — Ne pas forcer dans la douleur. → `GAP-HIP-03`
- method:eccentric_tolerance_v1 — Base de course préalable. → `GAP-ECC-03`
- method:eccentric_tolerance_v1 — Douleur antérieure de genou ou tendinopathie non stabilisée : clarification avant toute descente dure. → `GAP-ECC-03`
- method:elevation_gain_v1 — Base aérobie préalable. → `GAP-ELE-03`
- method:elevation_gain_v1 — Pathologies Achille / mollet / lombaires en charge : clarification. → `GAP-ELE-03`
- method:ultra_endurance_v1 — Dépistage médical si facteurs de risque. → `GAP-ULT-03`
- method:cardiac_recovery_v1 — Ne remplace pas un avis cardiologique. → `GAP-CAR-03`
- method:static_dry_apnea_v1 — Encadrant formé (qualification exacte non vérifiée). → `GAP-APN-01`
- method:static_dry_apnea_v1 — Grossesse, épilepsie, autres pathologies : hors champ (liste non sourcée). → `GAP-APN-02`
- method:high_expenditure_v1 — Base aérobie et échauffement. → `GAP-HEX-03`
- method:high_expenditure_v1 — Douleur ou retour de blessure sans feu vert : pas de séance dense. → `GAP-HEX-03`
- method:body_composition_training_v1 — Point de départ mesuré ou déclaré par la personne, jamais inventé. → `GAP-BC-03`
- method:body_composition_training_v1 — Objectif de poids extrême ou trouble du comportement alimentaire : orientation, pas de programme. → `GAP-BC-03`

## Chiffres de défi UNKNOWN

<!-- GENERE:build_summary:unknown -->
8 chiffres UNKNOWN (valeur absente, jamais estimée) :

- `diag26-checkpoint-eliminatory` (event:diagonale_des_fous_2026) — Caractère éliminatoire de chaque point
- `diag27-all` (event:diagonale_des_fous_2026) — Édition 2027 (date, parcours, barrières)
- `mdp27-course` (event:marathon_de_paris) — Parcours 2027
- `mdp27-time-limit` (event:marathon_de_paris) — Temps maximal 2027
- `mdp27-medical` (event:marathon_de_paris) — Justificatif médical 2027
- `im-generic-cutoffs` (event:ironman) — Barrières génériques IRONMAN / 70.3 applicables à toute épreuve
- `hx-top100-threshold` (event:hyrox) — Temps seuil Top 100 (saison 26/27)
- `hx-doubles-relay` (event:hyrox) — Charges Doubles / Relay
<!-- /GENERE:build_summary:unknown -->
