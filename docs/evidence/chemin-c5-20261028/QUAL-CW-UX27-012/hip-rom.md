# Méthode — Amplitude de hanche (ROM)

| Champ | Valeur |
| --- | --- |
| id | `method:hip_rom_v1` |
| capacityIds (C0 / D-07) | `mechanics.hip_mobility[axis=abduction]`, `mechanics.hip_mobility[axis=flexion]` |
| version | 1 |
| dateVerification | **2026-10-28** (Europe/Paris) |
| evidenceLevel | **B** (consensus d'experts + essai contrôlé ; pas de garantie anti-blessure) |
| provisionalOntology | false pour ces capacités (ids C0) ; méthode documentaire seulement |
| qualificationStatus | **documentaire** — ne prouve pas méthode qualifiée / testée / activable |

## Intention

Améliorer l'amplitude de hanche **spécifique** (flexion pour candidat grand écart longitudinal ; abduction pour candidat facial). Ne pas fusionner les deux variantes sans clarification.

## Sources consultées

1. Warneke et al., *Practical recommendations on stretching exercise: A Delphi consensus…*, J Sport Health Sci., PMC [PMC12305623](https://pmc.ncbi.nlm.nih.gov/articles/PMC12305623/) — HTTP 200, consulté 2026-10-28 (Europe/Paris).  
   - ROM chronique : static ou PNF privilégiés ; ~2–3 séries/jour de 30–120 s par tissu.  
   - ROM aiguë : ≥2×5–30 s ; d'autres modalités (foam roll, cardio, excentrique) peuvent aussi augmenter la ROM.
2. **Sainz de Baranda P, Ayala F.**, *Chronic flexibility improvement after 12 week of stretching program utilizing the ACSM recommendations: hamstring flexibility*, **Int J Sports Med.** 2010 Jun;31(6):389-96. doi:10.1055/s-0030-1249082. PubMed [20309785](https://pubmed.ncbi.nlm.nih.gov/20309785/).  
   - Consultation : NCBI E-utilities `esummary` + `efetch` HTTP **200**, **2026-10-28 17:59–18:00 Europe/Paris**.  
   - **Correction CW-UX27-012** : l'attribution antérieure « Decoster et al., J Strength Cond Res. » était **erronée** ; PMID 20309785 = Sainz de Baranda & Ayala, *Int J Sports Med.*  
   - 12 semaines, 3 j/sem., dose quotidienne 180 s : ↑ PROM flexion de hanche vs contrôle (straight-leg raise).

## Prérequis

- Échauffement léger avant étirements prolongés.
- Absence de douleur articulaire aiguë / inflammation (sinon orientation médicale).
- Clarifier la variante d'amplitude (facial vs longitudinal).

## Contre-indications / limites

- Ne pas forcer dans la douleur ; tension ≠ douleur.
- Preuve faible que la souplesse « protège » des blessures.
- Adducteurs : progresser prudemment.
- **Pas une prescription médicale.**
- **D-06** : cette fiche **ne fixe aucun sceau technique**. Couverture et sceau se calculent depuis les registres C0 (M4/M5/M6) ; un plafond humain éventuel (`sealCeiling`) relève de la sécurité / encadrement, pas de cette fiche.

## Test associé (suggestion — piste seulement)

- Straight-leg raise / flexion hanche passive bilatérale (comme dans Sainz de Baranda & Ayala 2010) **ou** écart facial au sol mesuré — journaliser côté et variante.
- Ne pas inventer un angle « objectif » hors mesure réelle.
- La présence d'une piste de test **ne qualifie pas** la méthode (M6 / D-06).

## Transfert pack (sans code moteur)

Données documentaires seulement. Aucune activation runtime. Aucun sceau manuscrit.
