# Corrections du registre d'archétypes — 2026-10-29 (Europe/Paris)

Origine : écarts relevés par le dossier de preuves C5 (#236), appliqués ici sur la tête `f15076f2` de #230. Données, textes et tests documentaires uniquement : aucune capacité ni facette nouvelle, aucun sceau, aucune décision `CL-xx`/`P-xx` prise.

| Carte | Avant | Après | Source |
| --- | --- | --- | --- |
| `rowing` | `energy.aerobic_base` `modality: row` sans mention | Facette **inchangée** ; `unknowns` signale que `row` est absente des valeurs C0 (#226) et que la décision est réservée à Claude (**CL-06** : ajouter `row` ou retirer la facette). | C0 #226 @ `4b9a9944`, #235 CL-06 |
| `road_marathon` | Barrière non mentionnée | 6 h = **édition 2026** seulement (règlement A.S.O.) ; temps maximal **2027 UNKNOWN** (`mustNotInvent`). | Règlement A.S.O. 2026 (PDF) ; FAQ ASICS Marathon de Paris 2027, consultés le 2026-10-29 |
| `ultra_trail_mountain` | « ~180 km, 10200 m D+ » | Deux entrées sourcées : page officielle (180 km, 10 200 m D+, arrondis) et PDF barrières (180,8 km, 10 191 m D+, 10 154 m D−). Aucune retenue comme valeur unique. | Page Diagonale des Fous ; PDF « barrières horaires » 2026, consultés le 2026-10-29 |
| `rom_target` | « préciser axis=flexion\|abduction\|… » | Flexion et abduction déclarées exigences distinctes ; pas de facette ajoutée ; P-13 non approuvée. | #235 P-13 |

Tests : `python3 tools/assistant-bench/corpus/chemin-c5-archetypes/test_corrections_20261029.py` et `validate_archetypes.py`.
