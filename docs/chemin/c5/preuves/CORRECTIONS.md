# Corrections avant → après (C5, 2026-10-29)

## Références (fiches #227 @ 858c50b7)

| Référence | Avant | Après | Source de la correction | Statut après |
| --- | --- | --- | --- | --- |
| `ref:coratella2024` | Bontemps et al. | Coratella G, Varesco G, Rozand V, Cuinet B, Sansoni V, Lombardi G, Vernillo G, Mourot L. Eur J Appl Physiol 2024;124(6):1875-1883 | PubMed esummary PMID 38195943 + texte intégral PMC11129977 (Bontemps 2020 est seulement cité dans l'article) | VERIFIED |
| `ref:hoffman2016` | Hoffman MD et al. | Hoffman MD (auteur unique). Phys Med Rehabil Clin N Am 2016;27(1):203-16 | PubMed esummary PMID 26616184 | PARTIAL |
| `ref:pernett2023` | Andersson et al. | Pernett F, Bergenhed P, Holmström P, Mulder E, Schagatay E. Eur J Appl Physiol 2023;123(8):1809-1824 | PubMed esummary PMID 37060440 + texte intégral PMC10363065 | VERIFIED |
| `ref:valdivia2021` | DHM 2020 (Immediate Release) | Diving Hyperb Med 2021 Jun 30;51(2):210-215, doi:10.28920/dhm51.2.210-215, PMID 34157738 | PubMed esummary PMID 34157738 ; le PDF consulté porte lui-même la citation « Diving and Hyperbaric Medicine. 2021 » | VERIFIED |
| `ref:jakicic2024` | journals.lww.com/acsm-tj (ACSM's Health & Fitness Journal / Translational Journal) | Med Sci Sports Exerc 2024;56(10):2076-2091, doi:10.1249/MSS.0000000000003520, PMID 39277776 | PubMed esummary PMID 39277776 | PARTIAL |

## Chiffres de défi

| Chiffre | Avant | Après | Source |
| --- | --- | --- | --- |
| `diag26-dplus-pdf` | « 10 191 m » attribué à « d'autres sites, non primaires » et non repris | 10191 m | `src:grr_pdf_barrieres` |
| `diag26-checkpoint-closures` | « Barrières horaires intermédiaires : non toutes extraites » | liste des points de contrôle (voir fiche)  | `src:grr_pdf_barrieres` |
| `mdp26-time-limit` | « ne pas inventer cut-offs » (aucune limite affirmée) ; carte #230 road_marathon : cut-offs event_unknown | 6 h | `src:aso_reglement_2026` |
| `mdp26-medical` | « Certificat médical / PPS : à re-lire » | licence FFA (ou fédération listée) valide, ou numéro PPS de moins de 3 mois ; certificat de moins d'un an si le PPS invite à consulter  | `src:aso_reglement_2026` |
| `mdp27-date` | Fiche limitée à l'édition 2026 (A.S.O.), sans mention du changement | 50e édition, 2027-04-04 (ASICS Marathon de Paris)  | `src:amp_faq_2027` |
| `mdp27-organiser` | A.S.O. présenté comme organisateur sans période de validité | Cadence Running United  | `src:amp_faq_2027` |
| `im-full-total` | « ~226 km » | 226.3 km | `src:im_distances` |
| `im703-total` | « ~113 km » | 113.1 km | `src:im_distances` |
| `hx-age-groups` | « Tranches officielles type Under 24 (16–24), puis 25–29 … (détail PDF) » | U24 (16–24), puis tranches de 5 ans de 25–29 à 85–89  | `src:hyrox_rulebook_2627` |

## Règles non sourcées retirées ou requalifiées

| Fiche | Avant (#227) | Après |
| --- | --- | --- |
| eccentric-tolerance | « Espacer les bouts downhill agressifs (≥ ~7 j si DOMS marqué …) » | Retiré comme règle ; espacement déclaré NON_SOURCÉ (`GAP-ECC-01`). Seul fait sourcé : retour des marqueurs à J4 après une séance (Coratella 2024) et effet protecteur d'une séance à 3 semaines (Khassetarash 2022), doses NON_PRESCRIPTIF. |
| elevation-gain | « tapis à pente connue (ex. 10–12 %) » | Pente non sourcée retirée ; protocole de terrain chronométré classé HYPOTHÈSE (seule référence UNVERIFIED). |
| ultra-endurance | « Horizon long (souvent ≥ 12–24 mois pour ultra montagne) » | Retiré : aucune source consultée ne fixe d'horizon ; `GAP-ULT-01`. |
| hip-rom | « ROM aiguë : ≥2×5–30 s » présentée comme recommandation | Décrit comme dose de l'étude/consensus, NON_PRESCRIPTIF. |
| toutes | ids `prov:` en en-tête, `capacityIds` C0 mêlés | `c0Candidates` explicites + `provIds` historiques ; le README n'affirme plus « pas de conversion prov: » mais « correspondance documentaire, non activée ». |

## Propositions de correction pour #230 (non appliquées, #230 non modifiée)

| Carte #230 @ f15076f2 | Constat | Proposition |
| --- | --- | --- |
| `rowing` | `energy.aerobic_base` facette `modality: row` absente des valeurs C0 (#226) | Renvoyer à **CL-06** (ajout de `row` à C0 ou retrait de la facette) ; avertissement `W_ARCHETYPE_FACET` du validateur. |
| `road_marathon` | Barrière non datée | 6 h = édition 2026 (règlement A.S.O.) ; édition 2027 UNKNOWN (`mdp27-time-limit`). |
| `ultra_trail_mountain` | « ~180 km, 10200 m » | Page officielle : 180 km / 10 200 m D+ ; PDF barrières : 180,8 km / 10 191 m D+ / 10 154 m D− (`diag26-*-pdf`). Citer les deux avec leur source. |
| `rom_target` | `mechanics.hip_mobility` sans facette `axis` | Observation : relève de **P-13** (axis flexion | abduction) ; aucune décision prise ici. |
