# C5 — Bibliothèque de méthodes v1 + fiches défi (recherches)

Lot **C5** du [plan directeur](../LE-CHEMIN-PLAN-DIRECTEUR.md) §7.

## Ce que c'est

- Fiches **Markdown versionnées** : méthodes sourcées + fiches défi.
- Chaque fiche porte `source`, `dateVerification`, `evidenceLevel`, prérequis, contre-indications, limites, test.
- Journal de consultation HTTP : [`CONSULTATION-LOG.md`](CONSULTATION-LOG.md).

## Ce que ce n'est PAS

- Pas de moteur C2 / AmbitionSpec runtime / LLM produit.
- Pas de programmes préfabriqués.
- Pas de conversion des identifiants `prov:` (C0 #226 non approuvée).
- Pas de modification de code Android / solveurs.

## Inventaire

### Méthodes (`methods/`)

| Fichier | Capacité provisoire |
| --- | --- |
| `hip-rom.md` | `prov:hip_rom_*` |
| `eccentric-tolerance.md` | `prov:eccentric_tolerance` |
| `elevation-gain.md` | `prov:elevation_gain` |
| `ultra-endurance.md` | `prov:ultra_endurance` |
| `cardiac-recovery.md` | `prov:cardiac_recovery` |
| `static-dry-apnea.md` | `prov:static_dry_apnea` |
| `high-expenditure-conditioning.md` | conditionnement dense / hybride |
| `body-composition-training.md` | `prov:body_composition` |

### Fiches défi (`events/`)

| Fichier | Statut |
| --- | --- |
| `diagonale-des-fous.md` | known_sourced (page officielle 2026) |
| `marathon-de-paris.md` | known_sourced (règlement A.S.O. PDF) ; site vitrine HTTP 500 |
| `ironman.md` | known_sourced (distances marque) |
| `hyrox-divisions-rankings.md` | known_sourced (rulebook Singles 26/27) |

## Alignement ontologie / sceaux (D-06)

Les fiches sont **documentaires** : elles ne prouvent pas qu'une méthode est qualifiée, testée ou activable.
**Aucun sceau technique** (`CONSTRUIT`/`ADAPTE`) n'est écrit à la main dans les fiches (D-06).
Les ids de capacités peuvent citer la forme C0 (D-07) à titre documentaire ; pas d'activation runtime.
Table d'alignement corpus : branche C1 `ontology-alignment.md`.

Qualification CW-UX27-012 : correction PubMed 20309785 ; compléments ultra / high-expenditure ; retrait `expectedSealHint`.
