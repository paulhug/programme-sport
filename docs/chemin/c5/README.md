# C5 — Bibliothèque de méthodes v1 + fiches défi (recherches)

Lot **C5** du [plan directeur](../../LE-CHEMIN-PLAN-DIRECTEUR.md) §7.

**Réception #209 : CANDIDATE / NON QUALIFIÉE.** Voir le [reçu indépendant](../../evidence/c5-reception-20261029/RECEPTION.md). #237 reste en attente de Claude ; aucun instantané réépinglé.

## Ce que c'est

- Fiches **Markdown versionnées** : méthodes sourcées + fiches défi.
- Chaque fiche porte `source`, `dateVerification`, `evidenceLevel`, prérequis, contre-indications, limites, test.
- Journal de consultation HTTP : [`CONSULTATION-LOG.md`](CONSULTATION-LOG.md).

## Ce que ce n'est PAS

- Pas de moteur C2 / AmbitionSpec runtime / LLM produit.
- Pas de programmes préfabriqués.
- Pas d'activation des identifiants C0 : les `prov:` restent des ids historiques, leur correspondance C0 est documentaire (forme C0 approuvée avec M1–M6 ; périmètres et relation toujours PROPOSED).
- Pas de modification de code Android / solveurs.

## Inventaire

### Méthodes (`methods/`)

| Fichier | Capacité provisoire (id historique) |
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

## Dossier de preuves (2026-10-29)

Les fiches ont été réécrites à partir du dossier [`preuves/`](preuves/README.md) : références corrigées et datées, affirmations classées, doses `NON_PRESCRIPTIF`, chiffres de défi identifiés et sourcés. Validateur : `tools/assistant-bench/corpus/chemin-c5-preuves/`.

## Alignement ontologie / sceaux (D-06)

Les fiches sont **documentaires** : elles ne prouvent pas qu'une méthode est qualifiée, testée ou activable.
**Aucun sceau technique** (`CONSTRUIT`/`ADAPTE`) n'est écrit à la main dans les fiches (D-06).
Les ids de capacités peuvent citer la forme C0 (D-07) à titre documentaire ; pas d'activation runtime.
Table d'alignement corpus : branche C1 `ontology-alignment.md`.

Qualification CW-UX27-012 : correction PubMed 20309785 ; compléments ultra / high-expenditure ; retrait `expectedSealHint`.
