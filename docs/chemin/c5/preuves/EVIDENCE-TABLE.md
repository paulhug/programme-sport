# Table de preuves C5 (2026-10-29, Europe/Paris)

Les blocs de comptes sont générés par `build_summary.py` depuis `methods.json` / `references.json` / `events.json` / `MATRIX.json`. Statuts : VERIFIED (texte intégral ou page primaire lus), PARTIAL (résumé ou métadonnées seulement), UNVERIFIED (non consulté), ERREUR (citation #227 fausse, corrigée — statut après correction entre parenthèses).

## Par domaine

<!-- GENERE:build_summary:domaines -->
| Méthode | VERIFIED | PARTIAL | UNVERIFIED | ERREUR (→ après) | Affirmations MESURE | MÉTHODE | TRANSFERT_SUPPOSÉ | HYPOTHÈSE | Protocoles (classe) | Lacune principale |
| --- | ---: | ---: | ---: | --- | ---: | ---: | ---: | ---: | --- | --- |
| `method:hip_rom_v1` | 1 | 1 | 0 | 0 (0) | 1 | 1 | 1 | 1 | MESURE 1 | `GAP-HIP-01` Aucune source vérifiée sur l'abduction / grand écart facial. |
| `method:eccentric_tolerance_v1` | 1 | 0 | 0 | 1 (ref:coratella2024→VERIFIED) | 2 | 0 | 1 | 1 | MESURE 1 | `GAP-ECC-01` Aucune donnée vérifiée hors hommes jeunes sur tapis ; aucun espacement entre séances sourcé. |
| `method:elevation_gain_v1` | 0 | 2 | 1 | 0 (0) | 2 | 0 | 1 | 1 | HYPOTHÈSE 1, MESURE 1 | `GAP-ELE-01` Aucune étude vérifiée ne mesure un gain de capacité en dénivelé après une méthode. |
| `method:ultra_endurance_v1` | 0 | 3 | 0 | 1 (ref:hoffman2016→PARTIAL) | 1 | 2 | 1 | 1 | MESURE 1 | `GAP-ULT-01` Aucune étude d'intervention d'entraînement ultra vérifiée : la méthode repose sur des revues et des associations. |
| `method:cardiac_recovery_v1` | 0 | 2 | 0 | 0 (0) | 2 | 0 | 1 | 1 | MESURE 1 | `GAP-CAR-01` Aucun protocole HRR précis choisi et sourcé ; interprétation ambiguë (adaptation vs surmenage). |
| `method:static_dry_apnea_v1` | 2 | 1 | 1 | 2 (ref:pernett2023→VERIFIED, ref:valdivia2021→VERIFIED) | 2 | 1 | 0 | 1 | MESURE 1 | `GAP-APN-01` Cadre d'encadrement (qui supervise, quelle formation) non vérifié : guidelines AIDA de cours non consultées. |
| `method:high_expenditure_v1` | 0 | 5 | 0 | 0 (0) | 3 | 0 | 1 | 1 | MESURE 1 | `GAP-HEX-01` Aucune étude d'intervention vérifiée chez des pratiquants hybrides sains. |
| `method:body_composition_training_v1` | 1 | 0 | 0 | 1 (ref:jakicic2024→PARTIAL) | 1 | 1 | 1 | 1 | MESURE 1 | `GAP-BC-01` Fiabilité des mesures grand public (balance, tour de taille) non sourcée. |
<!-- /GENERE:build_summary:domaines -->

<!-- GENERE:build_summary:registres -->
- Références : 26 — VERIFIED 5, PARTIAL 14, UNVERIFIED 2, ERREUR 5 (ERREUR après correction : PARTIAL 2, VERIFIED 3)
- Méthodes : 8 ; capacités candidates : 14 ; affirmations : MESURE 14, MÉTHODE 5, TRANSFERT_SUPPOSÉ 7, HYPOTHÈSE 8
- Défis : 4 ; chiffres : 61 — VERIFIED 44, CORRIGE 9, UNKNOWN 8
- Matrice : 14 lignes ; AUCUN_PROTOCOLE_VALIDE 12, PROTOCOLE_RATTACHE 2
- Exigences C1 (#235) : 32 exactes / 88 candidates / 51 incompatibles
- Archétypes (#230) : 4 exactes / 18 candidates / 7 incompatibles
- Périmètres C0 (#226) : 0 exactes / 16 candidates / 1 incompatibles
- Propositions P (#235) : 0 exactes / 4 candidates / 5 incompatibles
- Protocoles C5 : 2 exactes / 9 candidates / 4 incompatibles
<!-- /GENERE:build_summary:registres -->

## Par défi

<!-- GENERE:build_summary:evenements -->
| Défi | Chiffres | VERIFIED | CORRIGE | UNKNOWN |
| --- | ---: | ---: | ---: | ---: |
| `event:diagonale_des_fous_2026` | 14 | 10 | 2 | 2 |
| `event:marathon_de_paris` | 15 | 8 | 4 | 3 |
| `event:ironman` | 15 | 12 | 2 | 1 |
| `event:hyrox` | 17 | 14 | 1 | 2 |
| **Total** | 61 | 44 | 9 | 8 |
<!-- /GENERE:build_summary:evenements -->

## Lacunes bloquantes (liste courte)

- `GAP-HIP-01` (method:hip_rom_v1) — Aucune source vérifiée sur l'abduction / grand écart facial.
- `GAP-HIP-02` (method:hip_rom_v1) — Aucun protocole de mesure qualifié en C0 : les périmètres hip_mobility sont côté offre (legacy_quality, bounded_current_session) ; P-13 non approuvé.
- `GAP-ECC-01` (method:eccentric_tolerance_v1) — Aucune donnée vérifiée hors hommes jeunes sur tapis ; aucun espacement entre séances sourcé.
- `GAP-ECC-02` (method:eccentric_tolerance_v1) — Aucun protocole de mesure de terrain ni périmètre C0 pour muscle.eccentric_tolerance / terrain.technical_descent.
- `GAP-ELE-01` (method:elevation_gain_v1) — Aucune étude vérifiée ne mesure un gain de capacité en dénivelé après une méthode.
- `GAP-ELE-02` (method:elevation_gain_v1) — terrain.ascent sans périmètre C0 ; CL-05 / P-02 en attente.
- `GAP-ULT-01` (method:ultra_endurance_v1) — Aucune étude d'intervention d'entraînement ultra vérifiée : la méthode repose sur des revues et des associations.
- `GAP-ULT-02` (method:ultra_endurance_v1) — Aucun protocole de mesure de capacité ultra ni périmètre C0 côté demande (CL-01).
- `GAP-CAR-01` (method:cardiac_recovery_v1) — Aucun protocole HRR précis choisi et sourcé ; interprétation ambiguë (adaptation vs surmenage).
- `GAP-CAR-02` (method:cardiac_recovery_v1) — Aucun périmètre C0 ni fiabilité capteur vérifiée.
- `GAP-APN-01` (method:static_dry_apnea_v1) — Cadre d'encadrement (qui supervise, quelle formation) non vérifié : guidelines AIDA de cours non consultées.
- `GAP-APN-02` (method:static_dry_apnea_v1) — Contre-indications médicales non sourcées au-delà du risque cardiaque.
- `GAP-HEX-01` (method:high_expenditure_v1) — Aucune étude d'intervention vérifiée chez des pratiquants hybrides sains.
- `GAP-HEX-02` (method:high_expenditure_v1) — Aucun protocole C0 qualifié pour anaerobic_capacity / hybrid_transitions ; CL-10 / P-17 en attente.
- `GAP-BC-01` (method:body_composition_training_v1) — Fiabilité des mesures grand public (balance, tour de taille) non sourcée.
- `GAP-BC-02` (method:body_composition_training_v1) — Méta vérifiée limitée aux 50 ans et plus ; aucun périmètre C0.

## Références

| Id | Statut | Citation | PMID / URL | Consultée |
| --- | --- | --- | --- | --- |
| `ref:warneke2025` | VERIFIED | Warneke K et al. 2025 — J Sport Health Sci | 40513717 | 2026-10-29 10:35–10:36 |
| `ref:sainzdebaranda2010` | PARTIAL | Sainz de Baranda P et al. 2010 — Int J Sports Med | 20309785 | 2026-10-29 10:35 |
| `ref:coratella2024` | ERREUR → VERIFIED | Coratella G et al. 2024 — Eur J Appl Physiol | 38195943 | 2026-10-29 10:35–10:36 |
| `ref:khassetarash2022` | VERIFIED | Khassetarash A et al. 2022 — J Sport Health Sci | 34098176 | 2026-10-29 10:35–10:36 |
| `ref:barnes2013` | PARTIAL | Barnes KR et al. 2013 — Int J Sports Physiol Perform | 23538293 | 2026-10-29 10:35 |
| `ref:giovanelli2016` | PARTIAL | Giovanelli N et al. 2016 — J Appl Physiol (1985) | 26607247 | 2026-10-29 10:36 |
| `ref:vk_literature_unspecified` | UNVERIFIED | Contexte VK / pente : littérature trail (ex. demands vertical kilometer — à croiser) —  | — | —  |
| `ref:hoffman2016` | ERREUR → PARTIAL | Hoffman MD et al. 2016 — Phys Med Rehabil Clin N Am | 26616184 | 2026-10-29 10:35 |
| `ref:hoffman2020` | PARTIAL | Hoffman MD et al. 2020 — Sports Med | 32077066 | 2026-10-29 10:35 |
| `ref:costa2019` | PARTIAL | Costa RJS et al. 2019 — Int J Sport Nutr Exerc Metab | 30943823 | 2026-10-29 10:35 |
| `ref:hoffman2014` | PARTIAL | Hoffman MD et al. 2014 — PLoS One | 24416176 | 2026-10-29 10:36 |
| `ref:bellenger2016` | PARTIAL | Bellenger CR et al. 2016 — Sports Med | 26888648 | 2026-10-29 10:35 |
| `ref:daanen2012` | PARTIAL | Daanen HA et al. 2012 — Int J Sports Physiol Perform | 22357753 | 2026-10-29 10:35 |
| `ref:pernett2023` | ERREUR → VERIFIED | Pernett F et al. 2023 — Eur J Appl Physiol | 37060440 | 2026-10-29 10:35–10:36 |
| `ref:valdivia2021` | ERREUR → VERIFIED | Valdivia-Valdivia JM et al. 2021 — Diving Hyperb Med | 34157738 | 2026-10-29 10:38–10:39 |
| `ref:lindholm2009` | PARTIAL | Lindholm P et al. 2009 — J Appl Physiol (1985) | 18974367 | 2026-10-29 10:36 |
| `ref:aida_about` | VERIFIED | AIDA International et al. None — AIDA | About | https://www.aidainternational.org/About/4 | 2026-10-29 10:39 |
| `ref:aida_course_guidelines` | UNVERIFIED | Cadres AIDA (guidelines cours) : buddy, pas d'hyperventilation, recovery breathing —  | — | —  |
| `ref:dan_freediving_safety` | VERIFIED | Divers Alert Network (Alert Diver) et al. None — Freediving Safety Awareness | https://dan.org/alert-diver/article/freediving-safety-awareness/ | 2026-10-29 10:39 |
| `ref:weston2014` | PARTIAL | Weston KS et al. 2014 — Br J Sports Med | 24144531 | 2026-10-29 10:35 |
| `ref:rappelt2026` | PARTIAL | Rappelt L et al. 2026 — Front Physiol | 42524284 | 2026-10-29 10:36 |
| `ref:fernandeznavarrete2026` | PARTIAL | Fernández-Navarrete I et al. 2026 — J Sports Med Phys Fitness | 42189569 | 2026-10-29 10:36 |
| `ref:gutierrezhellin2026` | PARTIAL | Gutiérrez-Hellín J et al. 2026 — Int J Sports Physiol Perform | 42697540 | 2026-10-29 10:36 |
| `ref:chittenden2026` | PARTIAL | Chittenden E et al. 2026 — Front Sports Act Living | 42780891 | 2026-10-29 10:39 |
| `ref:khalafi2025` | VERIFIED | Khalafi M et al. 2025 — Healthcare (Basel) | 40218073 | 2026-10-29 10:35–10:36 |
| `ref:jakicic2024` | ERREUR → PARTIAL | Jakicic JM et al. 2024 — Med Sci Sports Exerc | 39277776 | 2026-10-29 10:36 |
