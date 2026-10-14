# L-CL-17 — Illustrations : planches de poses redessinées avec le personnage 2027 (premier lot, 35 exercices) ; kit v2.3

- Identifiant : L-CL-17
- Date : 2026-10-14
- Agent : Claude
- Famille : 12 Pédagogie (fiches et vignettes d'exercice), 11 Experience (kit)
- Fonctionnalité ou anomalie : bêta 0.46, deux langages de figure (5 guides 2027, 196 planches anciennes ; « pompe au mur » hétérogène). `SketchRig2027` convertit une planche (11 points par image) en postures du gréement 2027 (os canoniques, cinématique inverse, contacts tenus, épaisseur d'un corps couché, dos au sol déclaré), sans pédagogie ajoutée (CL-18). Premier lot : décors sol, tapis, mur ; postures debout, face au sol, dos au sol ; relecture une à une, 8 écartées → 35 exercices (fiche et vignette ; planche d'origine en repli). Méthode d'extension A / B / C. Synthèse du redressement : `docs/design/REDRESSEMENT-BETA-046.md`.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : cdcdf5969f621c554570f329d969e3bed6a01fc1
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-16 `353ceab7` (ancêtre) ; guides et anatomie existants (`exercise-visual-2027`, `anatomy-v2`), non modifiés

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `exercise-visual-2027/…/visual/SketchRig2027.kt` (nouveau) | conversion planche → postures 2027, posture, échelle, scène |
| `exercise-visual-2027/…/visual/Equipment2027.kt` | `wall` |
| `exercise-visual-2027/…/visual/ExerciseVisual2027.kt` | `primaryNamesFr`, `roleOf` interne |
| `app-ui/…/adaptive/SketchFigure2027.kt` (nouveau) | figure dans la fiche et la vignette, cache, périmètre relu (`SUPINE`, `REVIEWED_OUT`) |
| `app-ui/…/adaptive/ExerciseDetails.kt` | `SketchCard(sketch, exerciseId, nameFr)`, `ExerciseSketchPreview`, `SketchDrawing` interne |
| tests : `SketchRig2027Test`, `SketchFigure2027JourneyTest`, `ExperienceCaptures2027Test.sketches*` | preuves |
| `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS.md` | constat, règles, méthode d'extension, raccordement |
| `docs/design/REDRESSEMENT-BETA-046.md`, `docs/evidence/claude-l-cl-17/README.md`, `docs/design/*` (v2.3), `HANDOFF.md` | synthèse, captures, kit, état |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `SketchRig2027Test` (5) : os canoniques ; pieds au sol et main au mur tenus ; dos au sol poitrine en haut ; tête en bas non convertie ; scène sans texte, cadre | oui | oui, JVM | 5 / 5 |
| `SketchFigure2027JourneyTest` (3) : 35 exercices × chaque image × fiche et vignette × clair et sombre ; fiche décrite, étapes gardées ; hors lot : planche | oui | oui, Robolectric SDK 34 | 3 / 3 |
| Non-régression `exercise-visual-2027`, Robolectric `*2027*`, `*Today*`, `*Exercise*`, `*Library*`, `*Pedagogy*`, `*Sketch*`, `*Visual*`, `*LiveSession*`, `*Calibration*` ; `harness.sh test` ; banc desktop | déjà écrits | oui | verts hors parcours anciens ; 379 / 379 ; 60 / 60 |
| Parcours anciens `MainActivity` (`UiJourneyTest`, `CalibrationJourneyTest`, `PerformanceReviewJourneyTest`) | déjà écrits | oui, base `91e21f2` et ce lot | 23 / 47 en échec dans les deux cas (préexistant, variantes SDK instables) ; `PerformanceReviewJourneyTest` seul 8 / 8 |
| Captures planche ↔ figure | oui | oui, avec `CAPTURES_DIR` | relues une à une |
| Relecture professionnelle, Galaxy | non | non | non exécuté ; illustrations synthétiques, dites telles |

Niveau : JVM, Robolectric et bancs. Pas d'émulateur, pas de Galaxy.

## Fonctionnalités

- Implémentées : niveau A1 (sol, tapis, mur) pour 35 exercices.
- Absentes ou partielles : A2 à A4 (barre, banc, haltères, barre fixe, kettlebell, assis, tête en bas) ; guides complets (niveau C, Mistral Sport et Claude).

## Limites

- 8 conversions écartées à la relecture (planche gardée) ; illustrations non relues par un professionnel.
- Anomalies ouvertes : aucune propre au lot ; parcours anciens `MainActivity` (convergence Cursor).

## Trois versions

- Dernière livrée : cdcdf5969f621c554570f329d969e3bed6a01fc1
- Dernière auditée : aucune
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie ; Cursor reporte (aucun hôte à modifier) ; Claude poursuit A2.
- Responsable : Mistral Audit, Cursor, Claude.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-ILLUSTRATIONS.md` §4.
