# Fiche défi — HYROX : divisions et classements

- id : `event:hyrox`
- anciens ids (#227) : `event:hyrox_divisions_rankings_2627`
- archétypes #230 : `hybrid_race` (ids historiques `prov:hybrid_race`)
- dateVerification : **2026-10-29** (Europe/Paris)
- qualificationStatus : NON_QUALIFIE (fiche documentaire)
- Registre machine : [`../preuves/events.json`](../preuves/events.json)

## Sources consultées

| Source | URL | HTTP | Consultée | Rôle |
| --- | --- | ---: | --- | --- |
| `src:hyrox_rulebook_2627` | https://hyroxfinland.com/wp-content/uploads/2026/09/2627_HYROX_RulebookSingles_EN_15092026-v2.pdf | 200 | 2026-10-29T10:36:56+01:00 | Rulebook HYROX Singles 26/27 (EN, 15/09/2026, hébergé par HYROX Finland) |
| `src:pubmed_rappelt2026` | https://pubmed.ncbi.nlm.nih.gov/42524284/ | 200 | 2026-10-29T10:36:47+01:00 | Rappelt et al. 2026 (ref:rappelt2026), résumé |
| `src:hyrox_rulebook_index` | https://hyrox.com/rulebook/ | 429 | 2026-10-29T10:39:06+01:00 | Index officiel — HTTP 429 le 2026-10-29 (200 le 2026-10-28) |

## Chiffres (chaque ligne renvoie à `events.json`)

| Réf. | Grandeur | Valeur | Unité | Type | Statut | Validité |
| --- | --- | --- | --- | --- | --- | --- |
| `hx-format` | Format | 8 × (1 km de course + 1 station), ordre fixe ; 8 km au total | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-divisions` | Divisions Singles | WOMEN, WOMEN PRO, MEN, MEN PRO | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-skierg` | SkiErg | WOMEN : 1000 m ; MEN / WOMEN PRO : 1000 m ; MEN PRO : 1000 m | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-sledpush` | Sled Push 4 × 12,5 m | WOMEN : 102 kg ; MEN / WOMEN PRO : 152 kg ; MEN PRO : 202 kg | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-sledpull` | Sled Pull 4 × 12,5 m | WOMEN : 78 kg ; MEN / WOMEN PRO : 103 kg ; MEN PRO : 153 kg | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-bbj` | Burpee Broad Jumps | WOMEN : 80 m ; MEN / WOMEN PRO : 80 m ; MEN PRO : 80 m | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-row` | Rowing | WOMEN : 1000 m ; MEN / WOMEN PRO : 1000 m ; MEN PRO : 1000 m | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-farmers` | Farmers Carry 200 m | WOMEN : 2 × 16 kg ; MEN / WOMEN PRO : 2 × 24 kg ; MEN PRO : 2 × 32 kg | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-lunges` | Sandbag Lunges 100 m | WOMEN : 10 kg ; MEN / WOMEN PRO : 20 kg ; MEN PRO : 30 kg | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-wallballs` | Wall Balls 100 rép. | WOMEN : 4 kg ; MEN / WOMEN PRO : 6 kg ; MEN PRO : 9 kg | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-age-groups` | Groupes d'âge | U24 (16–24), puis tranches de 5 ans de 25–29 à 85–89 | — | RÈGLEMENT_GÉNÉRAL | CORRIGE | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-age-rule` | Détermination du groupe d'âge | âge le jour de la course ; 60+ qualifiés pour les Worlds via Open uniquement | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-ranking` | Classement | temps le plus rapide par division puis par groupe d'âge ; seul le meilleur temps compte si deux participations | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Saison 26/27 (rulebook Singles du 15/09/2026) |
| `hx-stat-run-share` | Part de la course dans le temps total (PRO/ELITE) | ≈ 50 % | — | STATISTIQUE_CLASSEMENT | VERIFIED | Saisons 2018/19–2024/25 (Rappelt et al. 2026) |
| `hx-stat-elite-median` | Médiane ELITE, saison 1 → saison 7 | hommes : 01:06:24 → 00:57:17 ; femmes : 01:11:09 → 01:03:22 | — | STATISTIQUE_CLASSEMENT | VERIFIED | Saisons 2018/19–2024/25 (Rappelt et al. 2026) |
| `hx-top100-threshold` | Temps seuil Top 100 (saison 26/27) | UNKNOWN | — | STATISTIQUE_CLASSEMENT | UNKNOWN | Saison 26/27 |
| `hx-doubles-relay` | Charges Doubles / Relay | UNKNOWN | — | RÈGLEMENT_GÉNÉRAL | UNKNOWN | Saison 26/27 (rulebook Singles du 15/09/2026) |

## Inconnus (UNKNOWN)

- `hx-top100-threshold` — Temps seuil Top 100 (saison 26/27) : Aucun classement 26/27 consulté ; ne pas déduire d'un chrono passé.
- `hx-doubles-relay` — Charges Doubles / Relay : Rulebooks Doubles / Relay non consultés.

## Corrections (avant → après)

- `hx-age-groups` — avant : « Tranches officielles type Under 24 (16–24), puis 25–29 … (détail PDF) » → après : U24 (16–24), puis tranches de 5 ans de 25–29 à 85–89  (source `src:hyrox_rulebook_2627`)

## Exigences de préparation (qualitatives)

- Course fractionnée + stations de force-endurance ; un rang Top 100 n'est pas une capacité et n'a pas de chrono sourcé pour 26/27.

## Sceau (D-06)

Fiche défi documentaire uniquement. Aucun sceau technique n'est attribué par cette fiche ; un chiffre UNKNOWN reste bloquant pour toute exigence qui en dépend.
