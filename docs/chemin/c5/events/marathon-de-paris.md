# Fiche défi — Marathon de Paris (édition 2026 A.S.O. ; ASICS Marathon de Paris 2027)

- id : `event:marathon_de_paris`
- anciens ids (#227) : `event:marathon_de_paris_2026`
- archétypes #230 : `road_marathon` (ids historiques `prov:road_marathon`)
- dateVerification : **2026-10-29** (Europe/Paris)
- qualificationStatus : NON_QUALIFIE (fiche documentaire)
- Registre machine : [`../preuves/events.json`](../preuves/events.json)

## Sources consultées

| Source | URL | HTTP | Consultée | Rôle |
| --- | --- | ---: | --- | --- |
| `src:amp_faq_2027` | https://www.asicsmarathondeparis.com/fr/faq | 200 | 2026-10-29T10:37:55+01:00 | FAQ officielle ASICS Marathon de Paris 2027 |
| `src:amp_tirage_2027` | https://www.asicsmarathondeparis.com/fr/reglement-tirage-au-sort | 200 | 2026-10-29T10:37:57+01:00 | Règlement du tirage au sort 2027 (version du 10/09/2026) |
| `src:aso_reglement_2026` | https://storage-aso.lequipe.fr/ASO/publicEvents_mar/reglement-semp-26-uk-250422.pdf | 200 | 2026-10-29T10:36:56+01:00 | Règlement A.S.O. édition 2026 (version du 22/04/2025) |
| `src:semp_site_2026` | https://www.schneiderelectricparismarathon.com/fr/marathon-engage/infos-faciles-a-comprendre | 500 | 2026-10-29T10:36:57+01:00 | Ancien site grand public 2026 — échec HTTP 500 |

## Chiffres (chaque ligne renvoie à `events.json`)

| Réf. | Grandeur | Valeur | Unité | Type | Statut | Validité |
| --- | --- | --- | --- | --- | --- | --- |
| `mdp-distance` | Distance | 42,195 | km | RÈGLEMENT_GÉNÉRAL | VERIFIED | Règle World Athletics des courses sur route, citée par le règlement 2026 |
| `mdp26-date` | Date et édition 2026 | 49e édition, 2026-04-12 | — | ÉDITION_PARTICULIÈRE | VERIFIED | Édition 2026 (12/04/2026), déjà courue |
| `mdp26-organiser` | Organisateur 2026 | Amaury Sport Organisation (A.S.O.) | — | ÉDITION_PARTICULIÈRE | VERIFIED | Édition 2026 (12/04/2026), déjà courue |
| `mdp26-time-limit` | Temps maximal 2026 | 6 | h | ÉDITION_PARTICULIÈRE | CORRIGE | Édition 2026 (12/04/2026), déjà courue |
| `mdp26-age` | Âge minimal 2026 | né en 2006 au plus tard | — | ÉDITION_PARTICULIÈRE | VERIFIED | Édition 2026 (12/04/2026), déjà courue |
| `mdp26-medical` | Justificatif 2026 | licence FFA (ou fédération listée) valide, ou numéro PPS de moins de 3 mois ; certificat de moins d'un an si le PPS invite à consulter | — | ÉDITION_PARTICULIÈRE | CORRIGE | Édition 2026 (12/04/2026), déjà courue |
| `mdp26-bibs` | Retrait des dossards 2026 | 9, 10 et 11 avril 2026 | — | ÉDITION_PARTICULIÈRE | VERIFIED | Édition 2026 (12/04/2026), déjà courue |
| `mdp27-date` | Date et édition 2027 | 50e édition, 2027-04-04 (ASICS Marathon de Paris) | — | ÉDITION_PARTICULIÈRE | CORRIGE | Édition 2027 (04/04/2027), informations au 2026-10-29 |
| `mdp27-organiser` | Organisateur 2027 | Cadence Running United | — | ÉDITION_PARTICULIÈRE | CORRIGE | Édition 2027 (04/04/2027), informations au 2026-10-29 |
| `mdp27-age` | Âge minimal 2027 | né au plus tard le 31/12/2007 | — | ÉDITION_PARTICULIÈRE | VERIFIED | Édition 2027 (04/04/2027), informations au 2026-10-29 |
| `mdp27-price` | Tarif Grand Public 2027 | 169 | EUR | ÉDITION_PARTICULIÈRE | VERIFIED | Édition 2027 (04/04/2027), informations au 2026-10-29 |
| `mdp27-lottery` | Période d'inscription au tirage 2027 | 2026-09-08 14h00 → 2026-09-30 23h59 (heure de Paris) | — | ÉDITION_PARTICULIÈRE | VERIFIED | Édition 2027 (04/04/2027), informations au 2026-10-29 |
| `mdp27-course` | Parcours 2027 | UNKNOWN | — | ÉDITION_PARTICULIÈRE | UNKNOWN | Édition 2027 (04/04/2027), informations au 2026-10-29 |
| `mdp27-time-limit` | Temps maximal 2027 | UNKNOWN | h | ÉDITION_PARTICULIÈRE | UNKNOWN | Édition 2027 (04/04/2027), informations au 2026-10-29 |
| `mdp27-medical` | Justificatif médical 2027 | UNKNOWN | — | ÉDITION_PARTICULIÈRE | UNKNOWN | Édition 2027 (04/04/2027), informations au 2026-10-29 |

## Inconnus (UNKNOWN)

- `mdp27-course` — Parcours 2027 : Le parcours de l'édition 2027 sera dévoilé ultérieurement
- `mdp27-time-limit` — Temps maximal 2027 : Le 6 h de 2026 ne doit pas être reporté sur 2027 (nouvel organisateur, règlement course 2027 non publié).
- `mdp27-medical` — Justificatif médical 2027 : Vous devrez respecter les conditions prévues par la réglementation applicable à l'édition 2027.

## Corrections (avant → après)

- `mdp26-time-limit` — avant : « ne pas inventer cut-offs » (aucune limite affirmée) ; carte #230 road_marathon : cut-offs event_unknown → après : 6 h (source `src:aso_reglement_2026`)
- `mdp26-medical` — avant : « Certificat médical / PPS : à re-lire » → après : licence FFA (ou fédération listée) valide, ou numéro PPS de moins de 3 mois ; certificat de moins d'un an si le PPS invite à consulter  (source `src:aso_reglement_2026`)
- `mdp27-date` — avant : Fiche limitée à l'édition 2026 (A.S.O.), sans mention du changement → après : 50e édition, 2027-04-04 (ASICS Marathon de Paris)  (source `src:amp_faq_2027`)
- `mdp27-organiser` — avant : A.S.O. présenté comme organisateur sans période de validité → après : Cadence Running United  (source `src:amp_faq_2027`)

## Exigences de préparation (qualitatives)

- Endurance aérobie de course sur route ; le temps maximal 2026 ne vaut pas pour 2027.

## Sceau (D-06)

Fiche défi documentaire uniquement. Aucun sceau technique n'est attribué par cette fiche ; un chiffre UNKNOWN reste bloquant pour toute exigence qui en dépend.
