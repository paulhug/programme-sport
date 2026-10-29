# Méthode — Dénivelé

| Champ | Valeur |
| --- | --- |
| id | `method:elevation_gain_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `terrain.ascent` |
| ids historiques #227 | `prov:elevation_gain` |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | C |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter la capacité à accumuler du dénivelé positif (montées répétées, kilomètre vertical, trail).

## Références (statut au 2026-10-29)

1. **Barnes KR, Hopkins WG, McGuigan MR et al.** (2013). *Effects of different uphill interval-training programs on running economy and performance*. Int J Sports Physiol Perform 8(6):639-47. doi:10.1123/ijspp.8.6.639 · PMID [23538293](https://pubmed.ncbi.nlm.nih.gov/23538293/) — **PARTIAL** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : 20 coureurs d'endurance bien entraînés — Essai randomisé, 6 semaines, 5 programmes d'intervalles en montée.
   - Démontre : Effets différenciés selon le programme sur l'économie de course et un contre-la-montre de 5 km (meilleurs effets ≈ +2 % perf, +2,4 % économie à haute intensité selon le résumé).
   - Ne permet pas de conclure : Une progression de capacité de dénivelé (m/h) ou en trail réel ; Un effet chez des coureurs débutants.
2. **Giovanelli N, Ortiz AL, Henninger K et al.** (2016). *Energetics of vertical kilometer foot races; is steeper cheaper?*. J Appl Physiol (1985) 120(3):370-5. doi:10.1152/japplphysiol.00546.2015 · PMID [26607247](https://pubmed.ncbi.nlm.nih.gov/26607247/) — **PARTIAL** (consulté le 2026-10-29 10:36 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : 15 coureurs ; pentes 9,4–39,2°, vitesse verticale 0,35 m/s — Étude de laboratoire (coût énergétique sur tapis incliné).
   - Démontre : Au-delà de ~15,8°, marcher coûte moins que courir à même vitesse verticale ; coût minimal entre ~20,4° et 35°.
   - Ne permet pas de conclure : Une méthode d'entraînement du D+ ; Une capacité individuelle ; Le coût en terrain naturel.
3. **Référence non identifiée** — « Contexte VK / pente : littérature trail (ex. demands vertical kilometer — à croiser) » — **UNVERIFIED** (non consultée).
   - Mention vague conservée comme UNVERIFIED ; remplacée en appui par ref:giovanelli2016 (mesure, pas méthode).

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| ele-c01 | MESURE | Chez 20 coureurs bien entraînés, 6 semaines d'intervalles en montée améliorent économie et 5 km selon le programme. | `ref:barnes2013` | NON_PRESCRIPTIF : 6 semaines, 5 programmes d'intervalles en montée comparés |
| ele-c02 | TRANSFERT_SUPPOSÉ | Ces intervalles amélioreraient la capacité à accumuler du D+ en trail. | `ref:barnes2013` | — |
| ele-c03 | MESURE | Au-delà de ~15,8°, marcher coûte moins que courir à même vitesse verticale ; coût minimal ~20,4–35°. | `ref:giovanelli2016` | — |
| ele-c04 | HYPOTHÈSE | Une progression hebdomadaire de D+ sans doublement brutal limite le risque. | `ref:vk_literature_unspecified` | — |

## Prérequis

- Base aérobie préalable. — **NON_SOURCÉ** → `GAP-ELE-03`

## Règles de sécurité et contre-indications

- Pathologies Achille / mollet / lombaires en charge : clarification. — **NON_SOURCÉ** → `GAP-ELE-03`
- Ne pas inventer le D+ d'une épreuve : chiffres uniquement depuis les fiches défi sourcées. — `ref:giovanelli2016`

## Protocoles de mesure existants et limites

- `proto:vertical_speed_lab` (MESURE) — Vitesse verticale et coût énergétique sur tapis incliné — `ref:giovanelli2016`
  - Limite : Laboratoire, 0,35 m/s imposé ; pas un test de capacité individuelle
  - Limite : Terrain naturel non mesuré
- `proto:uphill_timed_field` (HYPOTHÈSE) — Montée chronométrée sur pente connue (piste de test) — `ref:vk_literature_unspecified`
  - Limite : Aucune validation consultée
  - Limite : Pente « 10–12 % » de l'ancienne fiche non sourcée (retirée)

## Limites

- Barnes mesure 5 km et économie, pas le D+
- Giovanelli mesure l'énergétique, pas une méthode

## Données nécessaires avant toute prescription automatique

- Étude d'intervention mesurant une capacité de D+ (m/h ou temps sur montée)
- Décisions CL-05 et P-02 (facette modalité / distance+dénivelé)
- Périmètre C0 pour terrain.ascent (aucun aujourd'hui)

## Lacunes

- `GAP-ELE-01` — Aucune étude vérifiée ne mesure un gain de capacité en dénivelé après une méthode.
- `GAP-ELE-02` — terrain.ascent sans périmètre C0 ; CL-05 / P-02 en attente.
- `GAP-ELE-03` (non bloquante) — Prérequis et contre-indications non sourcés.

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
