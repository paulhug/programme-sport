# Avant / après — consolidation sémantique C5 (2026-10-29, Europe/Paris)

Base : #236 @ `d6ab288a` (avant). Après : commits de consolidation sur la même branche. Les 8 méthodes, 4 défis, 26 références et 14 lignes ne sont pas refaits ; seuls le rapprochement, le rattachement des protocoles et les comptes changent. Rien n'est activé, approuvé ni scellé.

## 1. Rapprochement permissif corrigé

Avant, une facette absente (`{}`) côté C1 ou archétype était traitée comme compatible avec toute valeur, et chaque protocole d'une méthode était recopié sur toutes ses lignes. Après, `semantics.py` classe chaque lien en trois classes, avec des codes de raison :

| Classe | Condition |
| --- | --- |
| `CORRESPONDANCE_EXACTE` | Toutes les facettes C0 de la capacité égales des deux côtés, relation méthode `DOCUMENTE`, aucune nature C1 en attente (`CONDITIONS_INCOMPATIBLES`, `AMBIGUITE`, `ARBITRAGE_CLAUDE`), aucune facette en attente, discipline dans le contexte de la méthode. |
| `CANDIDAT_A_EXAMINER` | Facette inconnue d'un côté, relation `SUPPOSE`/`NON_DOCUMENTE`, discipline générique, périmètre C0 `PROPOSED`, proposition P-xx non approuvée. |
| `INCOMPATIBLE` | Facette contradictoire (run ≠ swim, flexion ≠ abduction), `facetsProposal` contradictoire, discipline spécifique hors contexte, P-xx sur une autre capacité, protocole non rattaché. |

Les listes historiques (`c1RequirementIds`, `archetypeIds`, `c0ScopeIds`, `c5ProtocolIds`) ne contiennent plus que des correspondances exactes. Aucun lien n'est supprimé en silence : les demandes mal renseignées restent visibles en candidat ou incompatible avec leur raison.

## 2. Comptes de liens

| Lien | Avant (tout implicitement « correspondant ») | Après : exacts / candidats / incompatibles |
| --- | --- | --- |
| Exigences C1 (#235) | 145 | 32 / 88 / 51 (171 : inventaire complet des exigences de même capacité, dont les axes et modalités auparavant masqués) |
| Archétypes (#230) | 28 | 4 / 18 / 7 (29) |
| Périmètres C0 (#226) | 17 | 0 / 16 / 1 (17) — tous `PROPOSED`, jamais exacts |
| Propositions P (#235) | 9 rattachements (recopiés sur toutes les lignes d'une méthode) | 0 / 4 / 5 (9) — classées ligne par ligne |
| Protocoles C5 | 15 rattachements (recopie générale) | 2 / 9 / 4 (15) — rattachement explicite `protocol-bindings.json` |

Exemples corrigés : `c5m-02` (abduction) affichait le SLR (flexion) → aucun protocole valide ; `c5m-11` (`modality=hyrox`) comptait 5 exigences C1 → 0 exacte, 11 incompatibles (course, combat, Tabata) ; `c5m-05` (ascent) comptait 25 exigences → 0 exacte (relation `SUPPOSE`).

## 3. Statut des 14 lignes

<!-- GENERE:build_summary:lignes -->
| Ligne | Méthode | Capacité (facettes) | Relation | C1 ex./cand./incomp. | Statut protocole |
| --- | --- | --- | --- | --- | --- |
| c5m-01 | `method:hip_rom_v1` | `mechanics.hip_mobility` (axis=flexion) | DOCUMENTE | 16 / 0 / 4 | PROTOCOLE_RATTACHE (`proto:slr_passive_bilateral`) |
| c5m-02 | `method:hip_rom_v1` | `mechanics.hip_mobility` (axis=abduction) | SUPPOSE | 0 / 4 / 16 | AUCUN_PROTOCOLE_VALIDE |
| c5m-03 | `method:eccentric_tolerance_v1` | `muscle.eccentric_tolerance` (aucune facette C0) | DOCUMENTE | 8 / 0 / 2 | AUCUN_PROTOCOLE_VALIDE |
| c5m-04 | `method:eccentric_tolerance_v1` | `terrain.technical_descent` (aucune facette C0) | SUPPOSE | 0 / 6 / 0 | AUCUN_PROTOCOLE_VALIDE |
| c5m-05 | `method:elevation_gain_v1` | `terrain.ascent` (aucune facette C0) | SUPPOSE | 0 / 21 / 4 | AUCUN_PROTOCOLE_VALIDE |
| c5m-06 | `method:ultra_endurance_v1` | `energy.ultra_endurance` (facette inconnue) | SUPPOSE | 0 / 7 / 2 | AUCUN_PROTOCOLE_VALIDE |
| c5m-07 | `method:ultra_endurance_v1` | `terrain.night` (aucune facette C0) | NON_DOCUMENTE | 0 / 4 / 0 | AUCUN_PROTOCOLE_VALIDE |
| c5m-08 | `method:cardiac_recovery_v1` | `energy.cardiac_recovery` (facette inconnue) | SUPPOSE | 0 / 17 / 0 | AUCUN_PROTOCOLE_VALIDE |
| c5m-09 | `method:static_dry_apnea_v1` | `composition_respiration.static_dry_apnea` (aucune facette C0) | DOCUMENTE | 2 / 0 / 0 | PROTOCOLE_RATTACHE (`proto:dry_static_supervised_time`) |
| c5m-10 | `method:static_dry_apnea_v1` | `composition_respiration.breath_control` (aucune facette C0) | SUPPOSE | 0 / 4 / 3 | AUCUN_PROTOCOLE_VALIDE |
| c5m-11 | `method:high_expenditure_v1` | `energy.anaerobic_capacity` (modality=hyrox) | SUPPOSE | 0 / 0 / 11 | AUCUN_PROTOCOLE_VALIDE |
| c5m-12 | `method:high_expenditure_v1` | `skill.hybrid_transitions` (aucune facette C0) | SUPPOSE | 0 / 8 / 0 | AUCUN_PROTOCOLE_VALIDE |
| c5m-13 | `method:high_expenditure_v1` | `muscle.strength_endurance` (aucune facette C0) | SUPPOSE | 0 / 17 / 9 | AUCUN_PROTOCOLE_VALIDE |
| c5m-14 | `method:body_composition_training_v1` | `composition_respiration.body_composition` (aucune facette C0) | DOCUMENTE | 6 / 0 / 0 | AUCUN_PROTOCOLE_VALIDE |
<!-- /GENERE:build_summary:lignes -->

## 4. Chiffres de défi

| | Avant (description #236) | Après (généré depuis `events.json`) |
| --- | --- | --- |
| Total | 61 | 61 |
| VERIFIED | non détaillé | 44 |
| CORRIGE | non détaillé | 9 |
| UNKNOWN | **6 (erroné)** | **8** |

Les 8 valeurs UNKNOWN restent sans valeur (`value: null`) ; aucune estimation. Les comptes des textes sont désormais générés (`build_summary.py`, blocs `GENERE`) et `validate_c5_preuves.py --check-text` refuse un texte qui contredit les registres.

<!-- GENERE:build_summary:unknown -->
8 chiffres UNKNOWN (valeur absente, jamais estimée) :

- `diag26-checkpoint-eliminatory` (event:diagonale_des_fous_2026) — Caractère éliminatoire de chaque point
- `diag27-all` (event:diagonale_des_fous_2026) — Édition 2027 (date, parcours, barrières)
- `mdp27-course` (event:marathon_de_paris) — Parcours 2027
- `mdp27-time-limit` (event:marathon_de_paris) — Temps maximal 2027
- `mdp27-medical` (event:marathon_de_paris) — Justificatif médical 2027
- `im-generic-cutoffs` (event:ironman) — Barrières génériques IRONMAN / 70.3 applicables à toute épreuve
- `hx-top100-threshold` (event:hyrox) — Temps seuil Top 100 (saison 26/27)
- `hx-doubles-relay` (event:hyrox) — Charges Doubles / Relay
<!-- /GENERE:build_summary:unknown -->

## 5. Autres corrections

- Ancienne table `EVIDENCE-TABLE.md` : les colonnes MESURE/HYPOTHÈSE mélangeaient affirmations et protocoles (ex. hanche « MESURE 2 » pour 1 affirmation). La table générée sépare « Protocoles (classe) ».
- Instantanés : `facetsProposal`, `retainedFacets`, natures et textes C1 conservés ; empreinte de chaque fichier d'instantané (`snapshotFilesSha256`) et contrôle `--verify-pins` contre les objets git épinglés.
- #230 : corrections de données dans la PR séparée #237 (voir `CORRECTIONS.md`).
- Nouvelles décisions demandées à Claude : C5-D-07 à C5-D-11 (`DECISIONS-CLAUDE.md`).
