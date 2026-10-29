# Méthode — Conditionnement à forte dépense

| Champ | Valeur |
| --- | --- |
| id | `method:high_expenditure_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `energy.anaerobic_capacity`[modality=hyrox], `skill.hybrid_transitions`, `muscle.strength_endurance` |
| ids historiques #227 | — |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | C |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter les séances à forte demande métabolique (intervalles, stations hybrides) sans recopier ni inventer de charges de compétition.

## Références (statut au 2026-10-29)

1. **Weston KS, Wisløff U, Coombes JS** (2014). *High-intensity interval training in patients with lifestyle-induced cardiometabolic disease: a systematic review and meta-analysis*. Br J Sports Med 48(16):1227-34. doi:10.1136/bjsports-2013-092576 · PMID [24144531](https://pubmed.ncbi.nlm.nih.gov/24144531/) — **PARTIAL** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : 273 patients atteints de maladie cardiométabolique liée au mode de vie — Revue systématique et méta-analyse (10 études).
   - Démontre : HIIT > entraînement continu modéré sur le VO2pic (≈ +3,03 mL/kg/min) dans cette population clinique.
   - Ne permet pas de conclure : Un effet chez des sportifs hybrides sains ; Une dose HYROX ; Une sécurité hors encadrement clinique.
2. **Rappelt L, Wiedenmann T, Held S et al.** (2026). *Longitudinal performance development in PRO and ELITE HYROX competitions across the first seven competitive seasons*. Front Physiol 17:1847569. doi:10.3389/fphys.2026.1847569 · PMID [42524284](https://pubmed.ncbi.nlm.nih.gov/42524284/) · [PMC13409289](https://pmc.ncbi.nlm.nih.gov/articles/PMC13409289/) — **PARTIAL** (consulté le 2026-10-29 10:36 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Résultats PRO et ELITE, saisons 2018/19–2024/25 — Analyse rétrospective de résultats officiels.
   - Démontre : La course représente environ la moitié du temps de course ; Médiane ELITE : 01:06:24 → 00:57:17 (hommes), 01:11:09 → 01:03:22 (femmes) ; top 100 ≈ −13 min (hommes) et −17 min (femmes) entre saisons 1 et 7.
   - Ne permet pas de conclure : Un seuil Top 100 pour une saison future ; Une méthode d'entraînement.
3. **Fernández-Navarrete I, Ruiz-Alias SA, García-Pinillos F** (2026). *Where am I struggling? Detailed benchmarks for every workout and category in Hyrox© competition*. J Sports Med Phys Fitness 66(10):1087-1094. doi:10.23736/S0022-4707.26.17926-2 · PMID [42189569](https://pubmed.ncbi.nlm.nih.gov/42189569/) — **PARTIAL** (consulté le 2026-10-29 10:36 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : 186 411 résultats jusqu'à la saison 2023/24 — Analyse descriptive de résultats.
   - Démontre : Repères percentiles par station et par catégorie.
   - Ne permet pas de conclure : Des repères pour la saison 26/27 ; Une cible individuelle.
4. **Gutiérrez-Hellín J, Alonso-Domínguez S, Gil-Cabrera J et al.** (2026). *Relative Running Intensity and Pacing During an Official HYROX PRO MEN Competition: The HYScience Study*. Int J Sports Physiol Perform:1-8 (online ahead of print). doi:10.1123/ijspp.2026-0098 · PMID [42697540](https://pubmed.ncbi.nlm.nih.gov/42697540/) — **PARTIAL** (consulté le 2026-10-29 10:36 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : 24 athlètes HYROX PRO MEN — Étude observationnelle en compétition.
   - Démontre : Temps de course moyen ≈ 69:58 ; course à ≈ 84 % de la vitesse au second seuil ventilatoire.
   - Ne permet pas de conclure : Une allure cible pour d'autres divisions ; Une méthode d'entraînement.
5. **Chittenden E, Bell A, Forbes G et al.** (2026). *Prevalence, burden and risk markers of health problems in HYROX athletes: a 12-week prospective cohort study*. Front Sports Act Living 8:1937574. doi:10.3389/fspor.2026.1937574 · PMID [42780891](https://pubmed.ncbi.nlm.nih.gov/42780891/) · [PMC13597903](https://pmc.ncbi.nlm.nih.gov/articles/PMC13597903/) — **PARTIAL** (consulté le 2026-10-29 10:39 Europe/Paris ; NCBI efetch (résumé seul)).
   - Population / méthode : 89 athlètes HYROX (56 femmes), taux de réponse hebdomadaire 62 % — Cohorte prospective 12 semaines (OSTRC-H2 hebdomadaire).
   - Démontre : Prévalence hebdomadaire d'un problème de santé 30 % (IC95 24–37 %) ; blessures 14,4/1 000 h ; 73 % de surmenage ; genou le plus touché ; blessure antérieure = marqueur candidat (RR 2,60).
   - Ne permet pas de conclure : Une causalité ; Un facteur de risque confirmé (exploratoire, petit échantillon).

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| hex-c01 | MESURE | HIIT > entraînement continu modéré sur le VO2pic chez 273 patients cardiométaboliques. | `ref:weston2014` | — |
| hex-c02 | TRANSFERT_SUPPOSÉ | Le bénéfice HIIT s'appliquerait à des pratiquants hybrides sains. | `ref:weston2014` | — |
| hex-c03 | MESURE | En HYROX, la course représente environ la moitié du temps (PRO/ELITE) ; PRO MEN courent à ≈84 % de VT2. | `ref:rappelt2026`, `ref:gutierrezhellin2026` | — |
| hex-c04 | MESURE | Problèmes de santé fréquents chez les athlètes HYROX, surtout de surmenage ; blessure antérieure = marqueur candidat. | `ref:chittenden2026` | — |
| hex-c05 | HYPOTHÈSE | Des circuits work:rest de type stations amélioreraient le temps HYROX. | `ref:fernandeznavarrete2026` | — |

## Prérequis

- Blessure antérieure : marqueur candidat de gravité cumulée ; recueillir l'historique. — `ref:chittenden2026`
- Base aérobie et échauffement. — **NON_SOURCÉ** → `GAP-HEX-03`

## Règles de sécurité et contre-indications

- Charge de course dominante et blessures de surmenage (genou, jambe) : surveiller la charge de course. — `ref:chittenden2026`, `ref:rappelt2026`
- Douleur ou retour de blessure sans feu vert : pas de séance dense. — **NON_SOURCÉ** → `GAP-HEX-03`

## Protocoles de mesure existants et limites

- `proto:hyrox_station_benchmarks` (MESURE) — Comparaison d'un chrono par station aux percentiles publiés — `ref:fernandeznavarrete2026`
  - Limite : Résultats jusqu'à 2023/24 ; charges/règles peuvent différer en 26/27
  - Limite : Statistique de population, pas cible individuelle

## Limites

- Méta HIIT en population clinique
- Études HYROX descriptives, pas d'intervention

## Données nécessaires avant toute prescription automatique

- Étude d'intervention chez pratiquants hybrides sains
- Historique de blessures
- Décisions CL-10 / P-17 (format HYROX officiel vs personnel)
- Périmètres C0 côté demande (hybrid_stations est côté offre, CL-01)

## Lacunes

- `GAP-HEX-01` — Aucune étude d'intervention vérifiée chez des pratiquants hybrides sains.
- `GAP-HEX-02` — Aucun protocole C0 qualifié pour anaerobic_capacity / hybrid_transitions ; CL-10 / P-17 en attente.
- `GAP-HEX-03` (non bloquante) — Prérequis base aérobie / douleur non sourcés.

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
