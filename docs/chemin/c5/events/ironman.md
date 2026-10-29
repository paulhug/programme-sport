# Fiche défi — IRONMAN (distance pleine) et IRONMAN 70.3

- id : `event:ironman`
- anciens ids (#227) : `event:ironman_full_distance`, `event:ironman_70_3`
- archétypes #230 : `ironman`, `triathlon` (ids historiques `prov:ironman`, `prov:triathlon`)
- dateVerification : **2026-10-29** (Europe/Paris)
- qualificationStatus : NON_QUALIFIE (fiche documentaire)
- Registre machine : [`../preuves/events.json`](../preuves/events.json)

## Sources consultées

| Source | URL | HTTP | Consultée | Rôle |
| --- | --- | ---: | --- | --- |
| `src:im_cal_aig_2026` | https://ironman.com/sites/default/files/2026-09/2026%20IRONMAN%20California%20Athlete%20Guide%20rs.pdf | 200 | 2026-10-29T10:38:33+01:00 | Athlete Guide IRONMAN California 2026 (exemple d'édition) |
| `src:im_distances` | https://ironman.com/stories/intro-triathlon/ironman-distances-explained-how-pick-your-perfect-race | 200 | 2026-10-29T10:36:56+01:00 | Article de marque IRONMAN (distances) |
| `src:im_rules_2026` | https://ironman.com/sites/default/files/2026-02/2026%20IRONMAN%20Competition%20Rules_Final_V2.pdf | 200 | 2026-10-29T10:38:30+01:00 | IRONMAN Competition Rules 2026 (PDF « Final V2 », répertoire 2026-02 ; date d'entrée en vigueur non extraite) |

## Chiffres (chaque ligne renvoie à `events.json`)

| Réf. | Grandeur | Valeur | Unité | Type | Statut | Validité |
| --- | --- | --- | --- | --- | --- | --- |
| `im-full-swim` | IRONMAN — Natation | 3,8 | km | RÈGLEMENT_GÉNÉRAL | VERIFIED | Format de série IRONMAN (article consulté 2026-10-29) |
| `im-full-bike` | IRONMAN — Vélo | 180 | km | RÈGLEMENT_GÉNÉRAL | VERIFIED | Format de série IRONMAN (article consulté 2026-10-29) |
| `im-full-run` | IRONMAN — Course | 42,2 | km | RÈGLEMENT_GÉNÉRAL | VERIFIED | Format de série IRONMAN (article consulté 2026-10-29) |
| `im-full-total` | IRONMAN — Total | 226,3 | km | RÈGLEMENT_GÉNÉRAL | CORRIGE | Format de série IRONMAN (article consulté 2026-10-29) |
| `im703-swim` | IRONMAN 70.3 — Natation | 1,9 | km | RÈGLEMENT_GÉNÉRAL | VERIFIED | Format de série IRONMAN (article consulté 2026-10-29) |
| `im703-bike` | IRONMAN 70.3 — Vélo | 90 | km | RÈGLEMENT_GÉNÉRAL | VERIFIED | Format de série IRONMAN (article consulté 2026-10-29) |
| `im703-run` | IRONMAN 70.3 — Course | 21,1 | km | RÈGLEMENT_GÉNÉRAL | VERIFIED | Format de série IRONMAN (article consulté 2026-10-29) |
| `im703-total` | IRONMAN 70.3 — Total | 113,1 | km | RÈGLEMENT_GÉNÉRAL | CORRIGE | Format de série IRONMAN (article consulté 2026-10-29) |
| `im-rules-cutoffs-per-event` | Barrières horaires | fixées par l'Athlete Information Guide de chaque épreuve | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Competition Rules 2026 (saison 2026 ; date d'entrée en vigueur exacte non extraite) |
| `im-rules-min-age` | Âge minimal IRONMAN et 70.3 | 18 | ans | RÈGLEMENT_GÉNÉRAL | VERIFIED | Competition Rules 2026 (saison 2026 ; date d'entrée en vigueur exacte non extraite) |
| `im-rules-racing-age` | Âge de catégorie | âge au 31 décembre de l'année de l'épreuve | — | RÈGLEMENT_GÉNÉRAL | VERIFIED | Competition Rules 2026 (saison 2026 ; date d'entrée en vigueur exacte non extraite) |
| `im-cal26-total` | Limite totale (IRONMAN California 2026) | 17 | h | ÉDITION_PARTICULIÈRE | VERIFIED | IRONMAN California, 18/10/2026 (une édition) |
| `im-cal26-swim` | Limite natation (IRONMAN California 2026) | 2 h 20 | — | ÉDITION_PARTICULIÈRE | VERIFIED | IRONMAN California, 18/10/2026 (une édition) |
| `im-cal26-bike` | Limite natation + T1 + vélo (IRONMAN California 2026) | 10 h 30 | — | ÉDITION_PARTICULIÈRE | VERIFIED | IRONMAN California, 18/10/2026 (une édition) |
| `im-generic-cutoffs` | Barrières génériques IRONMAN / 70.3 applicables à toute épreuve | UNKNOWN | — | RÈGLEMENT_GÉNÉRAL | UNKNOWN | Competition Rules 2026 (saison 2026 ; date d'entrée en vigueur exacte non extraite) |

## Inconnus (UNKNOWN)

- `im-generic-cutoffs` — Barrières génériques IRONMAN / 70.3 applicables à toute épreuve : L'article de marque écrit « typically 8 hours 30 » (70.3) et « 17 hours » (full) ; ce sont des valeurs indicatives, le règlement renvoie au guide de chaque épreuve.

## Corrections (avant → après)

- `im-full-total` — avant : « ~226 km » → après : 226,3 km (source `src:im_distances`)
- `im703-total` — avant : « ~113 km » → après : 113,1 km (source `src:im_distances`)

## Exigences de préparation (qualitatives)

- Natation, vélo, course enchaînés ; barrières propres à chaque épreuve (guide athlète).

## Sceau (D-06)

Fiche défi documentaire uniquement. Aucun sceau technique n'est attribué par cette fiche ; un chiffre UNKNOWN reste bloquant pour toute exigence qui en dépend.
