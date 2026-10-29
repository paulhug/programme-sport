# Méthode — Composition corporelle (volet entraînement)

| Champ | Valeur |
| --- | --- |
| id | `method:body_composition_training_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `composition_respiration.body_composition` |
| ids historiques #227 | `prov:body_composition` |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | B |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter le volet **entraînement** d'une évolution de composition corporelle (aérobie + force), sans % de masse grasse inventé ni régime.

## Références (statut au 2026-10-29)

1. **Khalafi M, Kheradmand S, Habibi Maleki A et al.** (2025). *The Effects of Concurrent Training Versus Aerobic or Resistance Training Alone on Body Composition in Middle-Aged and Older Adults: A Systematic Review and Meta-Analysis*. Healthcare (Basel) 13(7):776. doi:10.3390/healthcare13070776 · PMID [40218073](https://pubmed.ncbi.nlm.nih.gov/40218073/) · [PMC11989159](https://pmc.ncbi.nlm.nih.gov/articles/PMC11989159/) — **VERIFIED** (consulté le 2026-10-29 10:35–10:36 Europe/Paris ; NCBI esummary+efetch, Europe PMC fullTextXML).
   - Population / méthode : 2 873 adultes d'âge moyen (50–<65 ans) et âgés (≥65 ans) — Revue systématique et méta-analyse (53 ECR).
   - Démontre : Chez les adultes de 50 ans et plus de cette méta-analyse (53 ECR), aucune différence statistiquement significative n'est rapportée entre entraînement concurrent et aérobie pour la masse grasse, ni entre concurrent et résistance pour la masse maigre ; cela ne démontre pas une équivalence..
   - Ne permet pas de conclure : Un effet chez les moins de 50 ans ; Un pourcentage de masse grasse atteignable ; Un effet sans considération alimentaire.
   - Note : Citation complétée (auteurs, revue, DOI, PMID) ; pas une erreur d'attribution.
2. **Jakicic JM, Apovian CM, Barr-Anderson DJ et al.** (2024). *Physical Activity and Excess Body Weight and Adiposity for Adults. American College of Sports Medicine Consensus Statement*. Med Sci Sports Exerc 56(10):2076-2091. doi:10.1249/MSS.0000000000003520 · PMID [39277776](https://pubmed.ncbi.nlm.nih.gov/39277776/) — **ERREUR → PARTIAL après correction** (consulté le 2026-10-29 10:36 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : Adultes en surpoids / obésité — Déclaration de consensus ACSM.
   - Démontre : Relation dose-réponse ; au moins ~150 min/sem d'activité modérée décrite ; HIIT non supérieur ; aucun mode unique supérieur.
   - Ne permet pas de conclure : Une prescription individuelle ; Une cible de poids.
   - **Correction** : avant « journals.lww.com/acsm-tj (ACSM's Health & Fitness Journal / Translational Journal) » → après « Med Sci Sports Exerc 2024;56(10):2076-2091, doi:10.1249/MSS.0000000000003520, PMID 39277776 » (source : PubMed esummary PMID 39277776).

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| bc-c01 | MESURE | Chez les adultes de 50 ans et plus de cette méta-analyse (53 ECR), aucune différence statistiquement significative n'est rapportée entre entraînement concurrent et aérobie pour la masse grasse, ni entre concurrent et résistance pour la masse maigre ; cela ne démontre pas une équivalence. | `ref:khalafi2025` | — |
| bc-c02 | MÉTHODE | Activité physique selon une relation dose-réponse ; aucun mode unique supérieur ; HIIT non supérieur (consensus ACSM). | `ref:jakicic2024` | NON_PRESCRIPTIF : au moins ~150 min/sem d'activité modérée (consensus ACSM) |
| bc-c03 | TRANSFERT_SUPPOSÉ | Les résultats de la méta (≥50 ans) s'appliqueraient aux adultes plus jeunes. | `ref:khalafi2025` | — |
| bc-c04 | HYPOTHÈSE | L'entraînement seul atteindrait un pourcentage de masse grasse cible. | `ref:jakicic2024` | — |

## Prérequis

- Point de départ mesuré ou déclaré par la personne, jamais inventé. — **NON_SOURCÉ** → `GAP-BC-03`

## Règles de sécurité et contre-indications

- Objectif de poids extrême ou trouble du comportement alimentaire : orientation, pas de programme. — **NON_SOURCÉ** → `GAP-BC-03`
- Aucun mode d'exercice unique n'est supérieur : ne pas promettre un résultat par modalité. — `ref:jakicic2024`

## Protocoles de mesure existants et limites

- `proto:body_comp_user_measures` (MESURE) — Mesures choisies par la personne (tour de taille, balance) — `ref:khalafi2025`
  - Limite : Fiabilité des outils grand public non vérifiée dans ce dossier
  - Limite : Méthodes de mesure des ECR non détaillées ici

## Limites

- Méta limitée aux ≥50 ans
- Consensus pour adultes en surpoids/obésité

## Données nécessaires avant toute prescription automatique

- Source sur la fiabilité des mesures grand public
- Données pour les moins de 50 ans
- Périmètre C0 pour body_composition (aucun aujourd'hui)

## Lacunes

- `GAP-BC-01` — Fiabilité des mesures grand public (balance, tour de taille) non sourcée.
- `GAP-BC-02` — Méta vérifiée limitée aux 50 ans et plus ; aucun périmètre C0.
- `GAP-BC-03` (non bloquante) — Règles TCA / point de départ non sourcées (règles produit).

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
