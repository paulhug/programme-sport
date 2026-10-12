# L-CL-06 — CL-11, « Poids du corps » retiré là où il n'apprend rien

- Identifiant : L-CL-06
- Date : 2026-10-12
- Agent : Claude
- Famille : 02 Course, 09 Séance en direct, 12 Pédagogie (affichage de la prescription)
- Fonctionnalité ou anomalie : écart auto-déclaré CL-11 — une course, une marche, un cardio, une mobilité ou une récupération au poids du corps affichait « Poids du corps » comme charge.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 1118c20dc7d6c05651e46c9d5a056ba6d3fc0ea0
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon)
- Dépendances : L-CL-05 (ancêtre)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/…/training/TrainingPrescription.kt` | `Prescription.loadShown`, `loadLineFr` ; `Prescriptions.loadShown`, `loadLineFr` |
| `experience-2027/…/training/TrainingSession.kt`, `TrainingReport.kt`, `SessionScore.kt`, `SetDraft.kt` ; `…/pedagogy/ExerciseFacts.kt` | lecteurs (deux champs deviennent nullables : `ScoreStep.loadFr`, `SessionDose.loadFr`) |
| `app-ui/…/adaptive/Training2027.kt`, `TrainingPages2027.kt`, `Pedagogy2027.kt` | écrans |
| `experience-2027/src/test/…/TrainingEngineTest.kt`, `…/pedagogy/Family12Test.kt`, `app-ui/src/test/…/Training2027JourneyTest.kt` | tests |

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| JVM `tools/v2/harness.sh test` | oui | oui, par Claude | 349/349 |
| Banc desktop `types`, `types-host` | — | oui | OK |
| Banc desktop `journeys` | oui | oui | 58/58 |
| Rendu `ChainedRenderKt` | — | oui | clair relu |
| Robolectric, Galaxy | oui pour les parcours | non | non exécuté |

## Fonctionnalités

- Implémentées : la charge n'est plus écrite pour les types `run`, `walk`, `cardio`, `mobility`, `recovery` au poids du corps ; un lest et toute charge restent dits ; un exercice inconnu garde sa ligne ; `loadFr` garde la valeur exacte.
- Absentes ou partielles : aucune.

## Limites

- Aucune branche d'un autre agent ne lit les deux champs devenus nullables (vérifié sur lab `1dcf7cd`, `c25aff0`, `cd806d6`).
- Anomalies ouvertes : aucune.

## Trois versions

- Dernière livrée : 1118c20dc7d6c05651e46c9d5a056ba6d3fc0ea0
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : audit.
- Responsable : Mistral Audit.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md`, section CL-11.

## Extrait éventuel

aucun extrait
