# L-CL-09 — Preuves Android de L-CL-05 : compilation Gradle, Robolectric, deux correctifs de compilation

- Identifiant : L-CL-09
- Date : 2026-10-13
- Agent : Claude
- Famille : transverse (preuves de L-CL-04 à L-CL-08) ; 12 Pédagogie (R22) ; Assistant (correctif de compilation)
- Fonctionnalité ou anomalie : première compilation Gradle Android de la branche ; deux défauts de compilation du code Claude corrigés ; carte des muscles R22 testée sous Robolectric.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : 102f8289126812fe6c88ad487c34abf6d19b24d9 (code : `9ac41cd5`, preuves et documents : `102f8289`)
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD avance, ne pas la prendre entière)
- Dépendances : L-CL-08 `cf031a07` (ancêtre), verdict Mistral Audit cycle 5 (`handoff/audit/validations/L-CL-04-08.md`)

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `app-ui/…/adaptive/MainActivity.kt` | `LiveSessionBar(…, open = { … })` : la lambda finale se liait à `modifier` (erreur de compilation) |
| `app-ui/…/adaptive/AssistantSession.kt` | `commit` nullable, `null` = écriture directe : la lambda `suspend` par défaut plantait le backend IR de Kotlin 2.4.20 |
| `app-ui/src/test/…/ExerciseAnatomyFigure2027Test.kt` (nouveau) | vraie carte R22 (atlas, rejeu natif) : clair ; sombre à police 200 % ; exercice sans anatomie |
| `app-ui/src/test/…/States2027JourneyTest.kt`, `OutdoorRoute2027JourneyTest.kt`, `HealthHistory2027JourneyTest.kt` | horloge Robolectric : `waitForIdle` après une écriture d'état, délai de double-tap dépassé ; aucune assertion affaiblie |
| `docs/evidence/claude-l-cl-09/` | rapports JUnit, résultats par classe, procédure et préconditions |
| `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md` (fin de la section R22), `docs/design/REVUE-ESTHETIQUE-2027.md` (préparation du passage 3), `HANDOFF.md` | instructions et état |

Aucun de ces fichiers n'est recopié ici.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `:app-ui:compileDebugKotlin` (AGP 9.4, Kotlin 2.4.20, compileSdk 37) | — | oui, par Claude | échec à `d80e8c4f` (2 défauts ci-dessus) ; **réussi** à `9ac41cd5` |
| `ExerciseAnatomyFigure2027Test` | oui | oui, Robolectric SDK 34 | 3 / 3 |
| `Pedagogy2027JourneyTest`, `States2027JourneyTest`, `OutdoorRoute2027JourneyTest`, `Training2027JourneyTest`, `HealthHistory2027JourneyTest`, `AssistantSessionTest`, `AppLockJourneyTest` | déjà écrits | oui, Robolectric | 8, 4, 10, 13, 2, 8, 3 : tous verts |
| `:experience-2027:test` | — | oui | 166 / 166 |
| `:app-ui:testDebugUnitTest` complet | — | oui | 657 / 716 ; 59 échecs hors classes Experience 2027, détaillés dans `docs/evidence/claude-l-cl-09/README.md` |
| Banc JVM `tools/v2/harness.sh test`, banc desktop `compose-check.sh journeys` | — | oui | 349 / 349, 59 / 59 |
| Émulateur, instrumentation, Galaxy, TalkBack réel | non | non | non exécuté |

Niveau : compilation Gradle Android et Robolectric. Pas d'ART, pas de Galaxy.

## Fonctionnalités

- Implémentées : la branche compile pour Android ; preuves Robolectric de la carte R22 (L-CL-05) et des composants L-CL-04 à L-CL-06.
- Absentes ou partielles : les 55 parcours anciens qui pilotent `MainActivity` attendent encore les textes des écrans 0.46 (écart déjà enregistré dans `KNOWN_ISSUES.md`) ; leur convergence revient à Cursor.

## Limites

- 4 comparaisons de journal (`SecurityIntegrationTest`, `EncryptedBackupIntegrationTest` ×2, `DiagnosticsJourneyTest`) voient deux `editorial_shown` écrits par l'affichage d'Aujourd'hui, pas par l'action testée. Lecture de Claude, non vérifiée par l'audit. Claude n'a pas modifié ces assertions de sécurité.
- Maven Central renvoyait 429 dans ce conteneur : miroir Google et images Robolectric posées à la main, hors dépôt (procédure dans les preuves).
- Les deux correctifs de compilation ne concernent pas la base Cursor : `AssistantSession` y est déjà remplacé, `open` y est passé en position.
- Anomalies ouvertes : aucune propre au lot.

## Trois versions

- Dernière livrée : 102f8289126812fe6c88ad487c34abf6d19b24d9
- Dernière auditée : aucune (les ancêtres L-CL-04 à L-CL-08 sont EN ATTENTE DE PREUVES au cycle 5)
- Intégrée : aucune

## Statut d'audit

non audité

## Prochaine action

- Action : Mistral Audit qualifie L-CL-04 à L-CL-09 sur ce SHA et tranche les 4 comparaisons de journal ; Cursor reporte les lots qualifiés et fait converger les parcours `MainActivity`.
- Responsable : Mistral Audit, puis Cursor.

## Instruction d'intégration

aucune tant que le lot n'est pas qualifié. Ensuite : `docs/cursor/HANDOFF-CLAUDE-POST-AUDIT.md`, section R22 (mise à jour du 13 octobre) ; ne reporter que `ExerciseAnatomyFigure2027Test` et les trois ajustements de tests si la base Cursor les exécute sous Robolectric.
