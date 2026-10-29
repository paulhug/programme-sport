# Méthode — Endurance très longue durée

| Champ | Valeur |
| --- | --- |
| id | `method:ultra_endurance_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `energy.ultra_endurance`, `terrain.night` |
| ids historiques #227 | `prov:ultra_endurance` |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | C |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter la tolérance aux efforts très longs (plusieurs heures à plusieurs jours), avec nutrition, nuit et santé, sans inventer de barrière ni de distance d'épreuve. Les capacités voisines (montée, descente technique) relèvent des fiches dénivelé et excentrique.

## Références (statut au 2026-10-29)

1. **Hoffman MD** (2016). *Injuries and Health Considerations in Ultramarathon Runners*. Phys Med Rehabil Clin N Am 27(1):203-16. doi:10.1016/j.pmr.2015.08.004 · PMID [26616184](https://pubmed.ncbi.nlm.nih.gov/26616184/) — **ERREUR → PARTIAL après correction** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Coureurs d'ultramarathon — Revue narrative.
   - Démontre : Synthèse des blessures et problèmes de santé rencontrés en ultra.
   - Ne permet pas de conclure : Un plan ou une dose d'entraînement ; Des incidences propres à une course donnée.
   - **Correction** : avant « Hoffman MD et al. » → après « Hoffman MD (auteur unique). Phys Med Rehabil Clin N Am 2016;27(1):203-16 » (source : PubMed esummary PMID 26616184).
2. **Hoffman MD, Khodaee M, Nudell NG et al.** (2020). *Recommendations on the Appropriate Level of Medical Support at Ultramarathons*. Sports Med 50(5):871-884. doi:10.1007/s40279-020-01272-1 · PMID [32077066](https://pubmed.ncbi.nlm.nih.gov/32077066/) — **PARTIAL** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Organisateurs / équipes médicales d'ultramarathons — Recommandations d'experts (organisation médicale d'événement).
   - Démontre : Niveaux de support médical recommandés selon les caractéristiques d'une épreuve.
   - Ne permet pas de conclure : Une méthode d'entraînement ; Une aptitude individuelle à participer.
3. **Costa RJS, Knechtle B, Tarnopolsky M et al.** (2019). *Nutrition for Ultramarathon Running: Trail, Track, and Road*. Int J Sport Nutr Exerc Metab 29(2):130-140. doi:10.1123/ijsnem.2018-0255 · PMID [30943823](https://pubmed.ncbi.nlm.nih.gov/30943823/) — **PARTIAL** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Ultramarathoniens — Revue (consensus nutritionnel).
   - Démontre : Repères décrits : glucides jusqu'à ~12 g/kg/j en préparation et ~90 g/h en course selon tolérance ; boire à la soif ; risque d'hyponatrémie.
   - Ne permet pas de conclure : Une prescription nutritionnelle individuelle ; Une tolérance digestive de la personne.
4. **Hoffman MD, Krishnan E** (2014). *Health and exercise-related medical issues among 1,212 ultramarathon runners: baseline findings from the Ultrarunners Longitudinal TRAcking (ULTRA) Study*. PLoS One 9(1):e83867. doi:10.1371/journal.pone.0083867 · PMID [24416176](https://pubmed.ncbi.nlm.nih.gov/24416176/) · [PMC3885517](https://pmc.ncbi.nlm.nih.gov/articles/PMC3885517/) — **PARTIAL** (consulté le 2026-10-29 10:36 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : 1 212 ultramarathoniens actifs — Cohorte (données initiales), questionnaire auto-déclaré rétrospectif.
   - Démontre : 64,6 % déclarent une blessure liée à l'exercice dans l'année précédente ; fractures de fatigue 5,5 % ; association du risque avec un plus jeune âge et moins d'expérience.
   - Ne permet pas de conclure : Une causalité ; Un seuil d'expérience minimal ; Une règle universelle de progression.

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| ult-c01 | MESURE | Dans une cohorte de 1 212 ultramarathoniens, 64,6 % déclarent une blessure dans l'année ; risque associé à un plus jeune âge et à moins d'expérience (association auto-déclarée). | `ref:hoffman2014` | — |
| ult-c02 | MÉTHODE | Repères nutritionnels de revue : glucides élevés selon tolérance, boire à la soif, vigilance hyponatrémie. | `ref:costa2019` | NON_PRESCRIPTIF : jusqu'à ~12 g/kg/j de glucides en préparation et ~90 g/h en course selon tolérance (revue) |
| ult-c03 | MÉTHODE | Niveaux de soutien médical d'une épreuve d'ultra (côté organisation, pas entraînement). | `ref:hoffman2020` | — |
| ult-c04 | HYPOTHÈSE | Un horizon de 12–24 mois serait nécessaire pour un ultra montagne. | `ref:hoffman2014` | — |
| ult-c05 | TRANSFERT_SUPPOSÉ | Un plan de préparation 180 km se déduirait des revues blessures/nutrition. | `ref:hoffman2016` | — |

## Prérequis

- Expérience de course longue : l'inexpérience est associée à plus de blessures (association, pas seuil). — `ref:hoffman2014`
- Dépistage médical si facteurs de risque. — **NON_SOURCÉ** → `GAP-ULT-03`

## Règles de sécurité et contre-indications

- Boire à la soif ; risque d'hyponatrémie en cas de surhydratation. — `ref:costa2019`
- Fractures de fatigue et blessures fréquentes : surveiller, ne pas prescrire de volume. — `ref:hoffman2014`, `ref:hoffman2016`

## Protocoles de mesure existants et limites

- `proto:long_run_duration_log` (MESURE) — Journal des sorties longues (durée, D+, nuit) — `ref:hoffman2014`
  - Limite : Aucun protocole de mesure de capacité ultra validé consulté
  - Limite : Exposition déclarée ≠ capacité

## Limites

- Revues et épidémiologie ; aucune étude d'intervention d'entraînement
- Données auto-déclarées

## Données nécessaires avant toute prescription automatique

- Étude d'intervention d'entraînement ultra (non trouvée)
- Historique d'exposition de la personne (durée, D+, nuit)
- Périmètre C0 côté demande pour energy.ultra_endurance (CL-01 : périmètres existants côté offre)

## Lacunes

- `GAP-ULT-01` — Aucune étude d'intervention d'entraînement ultra vérifiée : la méthode repose sur des revues et des associations.
- `GAP-ULT-02` — Aucun protocole de mesure de capacité ultra ni périmètre C0 côté demande (CL-01).
- `GAP-ULT-03` (non bloquante) — Dépistage médical et horizon de préparation non sourcés.

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
