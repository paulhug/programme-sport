# Méthode — Récupération cardiaque

| Champ | Valeur |
| --- | --- |
| id | `method:cardiac_recovery_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `energy.cardiac_recovery` |
| ids historiques #227 | `prov:cardiac_recovery` |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | B |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter la récupération de fréquence cardiaque (HRR) comme **indicateur de suivi**, jamais comme diagnostic.

## Références (statut au 2026-10-29)

1. **Bellenger CR, Fuller JT, Thomson RL et al.** (2016). *Monitoring Athletic Training Status Through Autonomic Heart Rate Regulation: A Systematic Review and Meta-Analysis*. Sports Med 46(10):1461-86. doi:10.1007/s40279-016-0484-2 · PMID [26888648](https://pubmed.ncbi.nlm.nih.gov/26888648/) — **PARTIAL** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Athlètes entraînés en endurance — Revue systématique et méta-analyse (27 études, 24 méta-analysées).
   - Démontre : La récupération de FC (HRR) augmente avec une adaptation positive (SMD ≈ 0,63) mais aussi en surmenage fonctionnel (SMD ≈ 0,46).
   - Ne permet pas de conclure : Qu'une HRR plus rapide signifie une meilleure forme sans contexte ; Un seuil individuel.
2. **Daanen HA, Lamberts RP, Kallen VL et al.** (2012). *A systematic review on heart-rate recovery to monitor changes in training status in athletes*. Int J Sports Physiol Perform 7(3):251-60. doi:10.1123/ijspp.7.3.251 · PMID [22357753](https://pubmed.ncbi.nlm.nih.gov/22357753/) — **PARTIAL** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Athlètes — Revue systématique (5 études transversales, 8 longitudinales).
   - Démontre : HRR influencée par l'âge, la température, l'intensité et la durée de l'effort précédent ; standardisation nécessaire.
   - Ne permet pas de conclure : Un protocole unique validé ; Une interprétation individuelle sans référence personnelle.

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| car-c01 | MESURE | La HRR augmente avec une adaptation positive mais aussi en surmenage fonctionnel (méta-analyse, athlètes d'endurance). | `ref:bellenger2016` | — |
| car-c02 | MESURE | La HRR dépend de l'âge, de la température et de l'intensité/durée de l'effort précédent ; standardisation requise. | `ref:daanen2012` | — |
| car-c03 | HYPOTHÈSE | Améliorer la HRR comme objectif d'entraînement en soi. | `ref:bellenger2016` | — |
| car-c04 | TRANSFERT_SUPPOSÉ | Une montre grand public mesurerait la HRR avec une précision suffisante. | `ref:daanen2012` | — |

## Prérequis

- Protocole standardisé (même intensité, durée, mode, délai de mesure). — `ref:daanen2012`

## Règles de sécurité et contre-indications

- Ne pas interpréter une HRR seule : ambiguïté adaptation / surmenage. — `ref:bellenger2016`
- Ne remplace pas un avis cardiologique. — **NON_SOURCÉ** → `GAP-CAR-03`

## Protocoles de mesure existants et limites

- `proto:hrr_submax_standardized` (MESURE) — Effort sous-maximal standardisé puis HRR à 60 s — `ref:daanen2012`, `ref:bellenger2016`
  - Limite : Facteurs de confusion : âge, température, effort préalable
  - Limite : Paramètres exacts (intensité, posture, capteur) non fixés
  - Limite : Aucun seuil universel

## Limites

- Populations d'athlètes d'endurance
- Indicateur de suivi, pas diagnostic

## Données nécessaires avant toute prescription automatique

- Protocole HRR fixé et sourcé (intensité, durée, posture, délai)
- Référence individuelle répétée
- Fiabilité du capteur
- Périmètre C0 pour energy.cardiac_recovery (aucun aujourd'hui)

## Lacunes

- `GAP-CAR-01` — Aucun protocole HRR précis choisi et sourcé ; interprétation ambiguë (adaptation vs surmenage).
- `GAP-CAR-02` — Aucun périmètre C0 ni fiabilité capteur vérifiée.
- `GAP-CAR-03` (non bloquante) — Règle « avis cardiologique » non sourcée (règle produit).

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
