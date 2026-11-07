# L-CL-04 — Kit v1.2 et v1.3, R17, séances enchaînées, décisions D1 à D7

- Identifiant : L-CL-04
- Date : 2026-10-12
- Agent : Claude
- Famille : design ; 09 Séance en direct (R17) ; 04 HYROX et 05 Multisport (D1) ; 06 Outdoor (D3) ; 07, 10, 15, 01 (décisions D2, D5, D6, D7)
- Fonctionnalité ou anomalie : arbitrages UX D1 à D7, palette de blocs unique (CL-01), séance à une main sans mode (R17), partition et séance enchaînées par phases (D1), grille de revue des 16 familles.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : d254d00158521675c182d8ea2705a6f0b398d608
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon)
- Dépendances : L-CL-03 ; pour brancher D1 : adaptateurs de Mistral Lab (L-ML-03, non qualifiés) ; décisions écrites au registre (DEC-11)

## Commits du lot

| Commit | Sujet |
| --- | --- |
| `936ed4d3defa03ab4842c8cc1e94452191944396` | kit v1.2, D1, D2, D4, D5, CL-01, dossier `AUDIT-CLAUDE-2027.md`. Appelé « révision d'audit » dans mes documents : c'est la révision **soumise** à Mistral Audit, **pas une révision auditée** |
| `fb9efaa8f5e1faee7998d12226d764d57762d958` | note documentaire |
| `65e3489ea1363bcb705275cac06c45623f8e0a2f` | R17, séance à une main |
| `eeac62d8dc345666046a3507e023a8d6da9bfce4` | D1, séances enchaînées |
| `d254d00158521675c182d8ea2705a6f0b398d608` | kit v1.3 : D3, D6, D7, `GRILLE-REVUE-2027.md` |

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `docs/design/DESIGN-UX-HANDOFF-2027.md`, `ARBITRAGES-UX-2027.md`, `GRILLE-REVUE-2027.md`, `AUDIT-CLAUDE-2027.md`, `README.md` | kit, décisions, grille, dossier d'audit |
| `app-ui/…/adaptive/Training2027.kt` | `blockColor` unique (CL-01), rangée du pouce R17, phases D1 |
| `app-ui/…/adaptive/Today2027.kt` | doublon de `blockColor` retiré (CL-01) |
| `app-ui/…/adaptive/TrainingPages2027.kt`, `SessionScore2027.kt` | aperçu et partition par phases |
| `experience-2027/…/training/ChainedSession.kt` (nouveau), `SessionScore.kt` | contrat `ChainedPlan`, partition |
| `app-ui/src/test/…/Training2027JourneyTest.kt`, `experience-2027/src/test/…/SessionScoreTest.kt`, `TrainingDemo.kt` | tests |
| `tools/v2/compose-check/desk/ChainedRender.kt` | rendu de banc |
| `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md` | instructions Cursor (sections R17 et D1) |

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| JVM `tools/v2/harness.sh test` | oui | oui, par Claude | `936ed4d` 341/341 ; `eeac62d` 343/343 |
| Banc desktop `types`, `types-host` | — | oui | OK à chaque commit de code |
| Banc desktop `journeys` | oui | oui | `936ed4d` 45/45 ; `65e3489` 47/47 (dont `Training2027JourneyTest` 10/10) ; `eeac62d` 50/50 |
| Rendus `TrainingRenderKt`, `ChainedRenderKt` | — | oui | clair, sombre, 360 dp × 200 % relus |
| Robolectric, instrumentation, émulateur | oui pour les parcours (même classes) | non | non exécuté |
| Galaxy (une main, police maximale) | non | non | non exécuté |

## Fonctionnalités

- Implémentées : R17 (rangée du pouce au-dessus de l'action principale, pause hors de l'en-tête, une seule ligne à 360 dp × 200 %) ; D1 (phases, transition inconnue jamais dessinée en durée, métrique par phase, `chain = null` par défaut) ; CL-01 ; décisions D1 à D7 écrites ; grille de revue.
- Absentes ou partielles : D1 sans adaptateur branché (dépend de Mistral Lab) ; D2, D5, D7 : écrans à Mistral Lab ; D3, D6 : composants livrés en L-CL-05.

## Limites

- `TrainingPreview2027` et `TrainingLive2027` gardent leur signature ; `chain` et les nouvelles fonctions ont des valeurs par défaut.
- Anomalies ouvertes : aucune propre au lot connue de Claude ; l'affichage « Poids du corps » des courses (CL-11) est corrigé en L-CL-06.

## Trois versions

- Dernière livrée : d254d00158521675c182d8ea2705a6f0b398d608
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : audit de `936ed4d` à `d254d00` (dossier `docs/design/AUDIT-CLAUDE-2027.md`).
- Responsable : Mistral Audit.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Quand il le sera : `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md`, sections R17 et D1 ; `chain` reste `null` sans adaptateur qualifié.

## Extrait éventuel

aucun extrait
