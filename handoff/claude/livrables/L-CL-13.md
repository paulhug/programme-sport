# L-CL-13 — Fidélité du journal et des réalisations : sept états présentés sans fusion ; kit v1.9

- Identifiant : L-CL-13
- Date : 2026-10-13
- Agent : Claude
- Famille : 03 Musculation / séance (Entraînement), 11 Experience (Aujourd'hui, kit), 13 Analyse (Progrès)
- Fonctionnalité ou anomalie : présentation des sept états d'activité de L-ML-09 (`525746d`) dans l'Experience Layer ; une séance partielle ne passe plus pour réalisée et garde ses séries dites ; un abandon reste visible et n'est jamais compté ; compteurs « réalisées · partielles » (CL-16). Revue du journal R23 du laboratoire (constats M1 à M6).
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : b688db1502e2d6af5def7ebe5c1f6b3510b8a7b2
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-12 `d13e5734` (ancêtre, PR #35) ; lab `525746d` (L-ML-08/09/10, PRÊT À INTÉGRER) pour le modèle à sept états

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/…/journal/ActivityOutcomes.kt` (nouveau) | `ActivityOutcome` : 7 états lus par le nom, sémantique d'`ActivityFacts`, mots du journal, compteur sans fusion |
| `experience-2027/…/training/TrainingHome.kt`, `TrainingReport.kt` | compteur de la semaine, dernières séances, bilan d'une séance arrêtée |
| `experience-2027/…/today/TodayModel.kt`, `TodayComposer.kt` ; `…/progress/ProgressUniverse.kt`, `ProgressRhythm.kt` ; `…/pedagogy/LearningPath.kt` | partielle dite, séries réelles comptées, intention jamais réalisée |
| `app-ui/…/adaptive/TrainingHome2027.kt` | pastille d'état, nom jamais coupé, pastille à hauteur du nom |
| `app-ui/…/adaptive/Today2027.kt`, `Screens.kt`, `ProductActivityVisuals.kt` | filtres et libellés par `ActivityOutcome` |
| tests : `ActivityOutcomesTest`, `TrainingEngineTest`, `TodayComposerTest`, `ProgressUniverseTest`, `JournalFidelity2027JourneyTest`, `Training2027JourneyTest`, `ExperienceCaptures2027Test` | preuves |
| `docs/cursor/HANDOFF-CLAUDE-JOURNAL-FIDELITE.md` | inspection, défauts, contrat Cursor, constats Mistral |
| `docs/evidence/claude-l-cl-13/README.md`, `docs/design/*` (v1.9, CL-16), `HANDOFF.md` | captures (PNG non versionnés), kit, état |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `ActivityOutcomesTest` (5) | oui | oui, JVM | 5 / 5 |
| `TrainingEngineTest` (accueil : partielle dite et non comptée, abandon visible et non compté ; bilan) | modifié | oui, JVM | vert |
| `TodayComposerTest` (+1), `ProgressUniverseTest` (+1) | oui | oui, JVM | verts ; `:experience-2027:test` 185 / 185 ; banc `harness.sh test` 368 / 368 |
| `JournalFidelity2027JourneyTest` (360 dp × 200 %, clair et sombre, TalkBack fusionné, rien de coupé) | oui | oui, Robolectric SDK 34 | 1 / 1 |
| `Training2027JourneyTest` (bilan partiel) ; non-régression `*2027*`, `*Today*`, `DesignSystemJourneyTest` | modifié / déjà écrits | oui, Robolectric | 98 / 98 |
| Banc desktop `compose-check.sh journeys` | — | oui | 60 / 60 |
| Captures `ExperienceCaptures2027Test.recent*` | oui | oui, avec `CAPTURES_DIR` | relues |
| Vraie `Activity` PARTIAL / ABANDONED dans l'application, TalkBack parlé, Galaxy | non | non | non exécuté : le modèle à 7 états n'est ni sur la base Claude ni sur la base Cursor |

Niveau : JVM et Robolectric. Pas d'émulateur, pas de Galaxy.

## Fonctionnalités

- Implémentées : celles de la ligne « Fonctionnalité » dans l'Experience Layer de Claude.
- Absentes ou partielles : consommateurs hôte et anciens (contrat §3) ; `corrected` passé par l'hôte à `DayActivity` ; écran Journal R23 du laboratoire (constats M3 à M6, propriétaire Mistral Lab) ; compteurs de `SportHistory` / `JournalScenes` (M1, M2, Mistral Lab).

## Limites

- Les chemins PARTIAL / ABANDONED d'Aujourd'hui et de Progrès sont prouvés par la scène (JVM), pas encore avec une vraie `Activity` à sept états.
- Anomalies ouvertes : aucune propre au lot ; M1 à M6 transmises à Mistral Lab.

## Trois versions

- Dernière livrée : b688db1502e2d6af5def7ebe5c1f6b3510b8a7b2
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Mistral Lab traite M1 à M6 ; Cursor intègre `525746d` puis reporte ce lot et applique le contrat §3.
- Responsable : Mistral Audit, Mistral Lab, Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-JOURNAL-FIDELITE.md` §3.
