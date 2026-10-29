# Méthode — Mobilité de hanche

| Champ | Valeur |
| --- | --- |
| id | `method:hip_rom_v1` |
| capacityIds C0 candidats (D-07, documentaire) | `mechanics.hip_mobility`[axis=flexion], `mechanics.hip_mobility`[axis=abduction] |
| ids historiques #227 | `prov:hip_rom_*` |
| version | 2 (dossier de preuves) |
| dateVerification | **2026-10-29** (Europe/Paris) |
| evidenceLevel | B |
| qualificationStatus | **NON_QUALIFIE** — fiche documentaire ; ne prouve pas qu'une méthode soit qualifiée, testée ou activable (D-06) |
| prescriptiveStatus | **NON_PRESCRIPTIF** — toute dose citée décrit l'étude, elle n'est jamais appliquée |
| linkStatus | `CANDIDAT_RECHERCHE` (matrice `../preuves/MATRIX.md`) |

Registre machine : [`../preuves/methods.json`](../preuves/methods.json) · références : [`../preuves/references.json`](../preuves/references.json).

## Intention

Documenter l'amplitude de hanche **par axis** (flexion pour un grand écart longitudinal, abduction pour un grand écart facial). Les deux variantes ne sont pas fusionnées.

## Références (statut au 2026-10-29)

1. **Warneke K, Thomas E, Blazevich AJ et al.** (2025). *Practical recommendations on stretching exercise: A Delphi consensus statement of international research experts*. J Sport Health Sci 14:101067. doi:10.1016/j.jshs.2025.101067 · PMID [40513717](https://pubmed.ncbi.nlm.nih.gov/40513717/) · [PMC12305623](https://pmc.ncbi.nlm.nih.gov/articles/PMC12305623/) — **VERIFIED** (consulté le 2026-10-29 10:35–10:36 Europe/Paris ; NCBI esummary+efetch, Europe PMC fullTextXML).
   - Population / méthode : Avis d'experts ; recommandations pour adultes en bonne santé et sportifs (non clinique) — Consensus Delphi (20 experts internationaux) — pas un essai.
   - Démontre : Consensus (95 %) : pour la flexibilité chronique, étirement statique ou PNF, 2–3 séries quotidiennes de 30–120 s par muscle/tissu ; L'étirement n'est pas une stratégie globale de prévention des blessures.
   - Ne permet pas de conclure : Une efficacité mesurée chez la personne ; Une dose optimale par axe de hanche (abduction vs flexion) ; Un effet préventif sur les blessures.
2. **Sainz de Baranda P, Ayala F** (2010). *Chronic flexibility improvement after 12 week of stretching program utilizing the ACSM recommendations: hamstring flexibility*. Int J Sports Med 31(6):389-96. doi:10.1055/s-0030-1249082 · PMID [20309785](https://pubmed.ncbi.nlm.nih.gov/20309785/) — **PARTIAL** (consulté le 2026-10-29 10:35 Europe/Paris ; NCBI esummary+efetch (résumé seul)).
   - Population / méthode : 173 étudiants universitaires jeunes, actifs récréatifs (122 hommes, 51 femmes) — Essai contrôlé randomisé, 12 semaines.
   - Démontre : 3 j/sem., 180 s/jour d'étirement des ischio-jambiers : +15,14° de flexion passive de hanche (SLR) vs contrôle ; Pas de différence entre techniques ni entre durées testées.
   - Ne permet pas de conclure : Un effet sur l'abduction / grand écart facial ; Un transfert vers le grand écart longitudinal complet ; Un effet chez des personnes âgées ou sédentaires.

## Affirmations classées

| Id | Classe | Affirmation | Références | Dose décrite (NON_PRESCRIPTIF) |
| --- | --- | --- | --- | --- |
| hip-c01 | MÉTHODE | L'étirement statique ou PNF répété augmente l'amplitude chronique (consensus d'experts). | `ref:warneke2025` | NON_PRESCRIPTIF : 2–3 séries quotidiennes de 30–120 s par muscle/tissu (consensus Delphi) |
| hip-c02 | MESURE | Chez 173 jeunes étudiants actifs, 12 semaines d'étirement des ischio-jambiers augmentent la flexion passive de hanche (SLR) de ≈15° vs contrôle, sans différence entre techniques. | `ref:sainzdebaranda2010` | NON_PRESCRIPTIF : 3 j/sem., 180 s/jour pendant 12 semaines (protocole de l'essai) |
| hip-c03 | TRANSFERT_SUPPOSÉ | Un gain de SLR (ischio-jambiers) contribuerait au grand écart longitudinal. | `ref:sainzdebaranda2010` | — |
| hip-c04 | HYPOTHÈSE | Les mêmes modalités amélioreraient l'abduction (grand écart facial). | `ref:warneke2025` | — |

## Prérequis

- Clarifier l'axis visé (flexion ou abduction) et le côté avant toute lecture. — **NON_SOURCÉ** → `GAP-HIP-02`
- Échauffement léger avant étirements prolongés. — **NON_SOURCÉ** → `GAP-HIP-03`

## Règles de sécurité et contre-indications

- L'étirement n'est pas une stratégie globale de prévention des blessures : ne pas le présenter comme protecteur. — `ref:warneke2025`
- Douleur articulaire aiguë ou inflammation : orientation, pas de séance. — **NON_SOURCÉ** → `GAP-HIP-03`
- Ne pas forcer dans la douleur. — **NON_SOURCÉ** → `GAP-HIP-03`

## Protocoles de mesure existants et limites

- `proto:slr_passive_bilateral` (MESURE) — Straight-leg raise passif bilatéral (flexion de hanche) — `ref:sainzdebaranda2010`
  - Limite : Mesure la flexion de hanche genou tendu (ischio-jambiers) seulement
  - Limite : Instrument et fiabilité inter-opérateur non vérifiés dans ce dossier
  - Limite : Aucun protocole équivalent vérifié pour l'abduction

## Limites

- Population de l'essai : jeunes adultes actifs ; aucune donnée vérifiée pour âgés, sédentaires ou pratiquants avancés
- Consensus Delphi = avis d'experts, pas mesure d'efficacité

## Données nécessaires avant toute prescription automatique

- Angle mesuré par axis et par côté avec protocole standardisé
- Source vérifiée pour l'abduction
- Décision P-13 (amplitude mesurée par axis) et périmètre C0 qualifié
- Tolérance/douleur déclarée de la personne

## Lacunes

- `GAP-HIP-01` — Aucune source vérifiée sur l'abduction / grand écart facial.
- `GAP-HIP-02` — Aucun protocole de mesure qualifié en C0 : les périmètres hip_mobility sont côté offre (legacy_quality, bounded_current_session) ; P-13 non approuvé.
- `GAP-HIP-03` (non bloquante) — Prérequis et règles de sécurité (échauffement, douleur) non sourcés.

## Sceau (D-06)

Aucun sceau technique n'est écrit par cette fiche. Le sceau d'une ambition se calcule depuis les registres C0 (M4/M5/M6) ; cette fiche n'ajoute aucun périmètre, protocole qualifié ni code moteur.
