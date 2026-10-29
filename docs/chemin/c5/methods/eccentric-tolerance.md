# Méthode — Tolérance excentrique

| Champ | Valeur |
| --- | --- |
| id | `method:eccentric_tolerance_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `muscle.eccentric_tolerance`, `terrain.technical_descent` |
| ids historiques #227 | `prov:eccentric_tolerance`, `prov:technical_descent` |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | B |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter la tolérance aux contraintes excentriques des descentes prolongées (quadriceps), utile au trail et à l'ultra montagne.

## Références (statut au 2026-10-29)

1. **Coratella G, Varesco G, Rozand V et al.** (2024). *Downhill running increases markers of muscle damage and impairs the maximal voluntary force production as well as the late phase of the rate of voluntary force development*. Eur J Appl Physiol 124(6):1875-1883. doi:10.1007/s00421-023-05412-z · PMID [38195943](https://pubmed.ncbi.nlm.nih.gov/38195943/) · [PMC11129977](https://pmc.ncbi.nlm.nih.gov/articles/PMC11129977/) — **ERREUR → VERIFIED après correction** (consulté le 2026-10-29 10:35–10:36 Europe/Paris ; NCBI esummary+efetch, Europe PMC fullTextXML).
   - Population / méthode : 10 hommes coureurs récréatifs en bonne santé (22 ± 3 ans) ; exclusions : tabac, médicaments, maladie cardiovasculaire/métabolique/neurologique/musculosquelettique, entraînement excentrique régulier — Étude expérimentale, mesures répétées (pré, post, J1–J4).
   - Démontre : 30 min de course en descente à −20 % (10 km/h, tapis) : baisse de force maximale volontaire, hausse CK et douleur ; retour aux valeurs initiales à J4.
   - Ne permet pas de conclure : Un délai de récupération chez les femmes, les âgés ou en descente technique réelle ; Un intervalle minimal entre deux séances ; Une dose d'entraînement excentrique.
   - **Correction** : avant « Bontemps et al. » → après « Coratella G, Varesco G, Rozand V, Cuinet B, Sansoni V, Lombardi G, Vernillo G, Mourot L. Eur J Appl Physiol 2024;124(6):1875-1883 » (source : PubMed esummary PMID 38195943 + texte intégral PMC11129977 (Bontemps 2020 est seulement cité dans l'article)).
2. **Khassetarash A, Vernillo G, Krüger RL et al.** (2022). *Neuromuscular, biomechanical, and energetic adjustments following repeated bouts of downhill running*. J Sport Health Sci 11(3):319-329. doi:10.1016/j.jshs.2021.06.001 · PMID [34098176](https://pubmed.ncbi.nlm.nih.gov/34098176/) · [PMC9189713](https://pmc.ncbi.nlm.nih.gov/articles/PMC9189713/) — **VERIFIED** (consulté le 2026-10-29 10:35–10:36 Europe/Paris ; NCBI esummary+efetch, Europe PMC fullTextXML).
   - Population / méthode : 10 hommes récréatifs en bonne santé — Étude expérimentale, deux séances identiques à 3 semaines d'intervalle.
   - Démontre : Deux séances de 30 min à −20 % et 2,8 m/s séparées de 3 semaines : effet de séance répétée confirmé (moindre altération après la 2e).
   - Ne permet pas de conclure : La durée de la protection au-delà de 3 semaines ; Un effet sur sentier technique ; Une généralisation aux femmes ou à d'autres âges.

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| ecc-c01 | MESURE | 30 min de descente à −20 % sur tapis provoquent une baisse de force, une hausse de CK et de douleur, revenues à la normale à J4 (10 hommes récréatifs). | `ref:coratella2024` | NON_PRESCRIPTIF : 30 min à −20 %, 10 km/h, une séance (protocole expérimental) |
| ecc-c02 | MESURE | Une seconde séance identique 3 semaines plus tard altère moins la fonction (effet de séance répétée). | `ref:khassetarash2022` | NON_PRESCRIPTIF : 2 × 30 min à −20 %, 2,8 m/s, à 3 semaines d'intervalle |
| ecc-c03 | TRANSFERT_SUPPOSÉ | L'effet protecteur observé sur tapis s'appliquerait aux descentes techniques de trail. | `ref:khassetarash2022` | — |
| ecc-c04 | HYPOTHÈSE | La protection dure plusieurs semaines au-delà de 3 semaines ; un espacement ≥ 7 j serait nécessaire. | `ref:khassetarash2022` | — |

## Prérequis

- Profils inclus dans les études : adultes sains sans maladie cardiovasculaire, métabolique, neurologique ou musculosquelettique (critère d'inclusion, pas règle de sécurité validée). — `ref:coratella2024`
- Base de course préalable. — **NON_SOURCÉ** → `GAP-ECC-03`

## Règles de sécurité et contre-indications

- Douleur antérieure de genou ou tendinopathie non stabilisée : clarification avant toute descente dure. — **NON_SOURCÉ** → `GAP-ECC-03`
- Ne pas inventer de seuil CK : la CK n'est pas mesurable par l'app. — `ref:coratella2024`

## Protocoles de mesure existants et limites

- `proto:mvic_ck_doms_lab` (MESURE) — Force isométrique maximale du quadriceps + CK + douleur (laboratoire) — `ref:coratella2024`, `ref:khassetarash2022`
  - Limite : Matériel de laboratoire ; non reproductible dans l'app
  - Limite : Hommes jeunes seulement
  - Limite : Aucun équivalent de terrain validé consulté

## Limites

- n = 10 par étude, hommes uniquement
- Tapis à pente constante ≠ sentier technique

## Données nécessaires avant toute prescription automatique

- Protocole de terrain validé (douleur, performance en descente)
- Données femmes / plus de 40 ans
- Périmètre C0 pour muscle.eccentric_tolerance (aucun aujourd'hui)

## Lacunes

- `GAP-ECC-01` — Aucune donnée vérifiée hors hommes jeunes sur tapis ; aucun espacement entre séances sourcé.
- `GAP-ECC-02` — Aucun protocole de mesure de terrain ni périmètre C0 pour muscle.eccentric_tolerance / terrain.technical_descent.
- `GAP-ECC-03` (non bloquante) — Prérequis (base de course) et règle genou/tendon non sourcés.

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
