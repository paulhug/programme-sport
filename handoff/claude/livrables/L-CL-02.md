# L-CL-02 — Famille 12, pédagogie sportive

- Identifiant : L-CL-02
- Date : 2026-10-12
- Agent : Claude
- Famille : 12 Pédagogie
- Fonctionnalité ou anomalie : fiche d'exercice complète (dose de la séance, résistance, matériel, muscles par rôle), « Comprendre cette séance », lexique sur place (118 termes), parcours d'apprentissage en quatre étapes.
- Dépôt source : paulhug/programme-sport
- Branche source : claude/youthful-faraday-jfif52
- SHA : c469764d56351de51ea1ba204763b94e90bf3df6
- PR : https://github.com/paulhug/programme-sport/pull/8 (brouillon ; son HEAD a avancé, ne pas la prendre entière)
- Dépendances : L-CL-01 (base Experience), pack `content` régénéré pour le lexique

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| `experience-2027/src/main/kotlin/com/programmesport/experience/pedagogy/ExerciseFacts.kt`, `GlossaryLinks.kt`, `SessionGuide.kt`, `LearningPath.kt` | moteur pur de la fiche |
| `experience-2027/src/test/kotlin/com/programmesport/experience/pedagogy/Family12Test.kt` | tests JVM |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/Pedagogy2027.kt` | écrans |
| `app-ui/src/test/kotlin/com/programmesport/adaptive/Pedagogy2027JourneyTest.kt` | parcours |
| `app-ui/src/main/kotlin/com/programmesport/adaptive/ExerciseDetails.kt`, `TrainingPages2027.kt`, `Training2027Host.kt`, `MainActivity.kt` (5 lignes) | raccords |
| `tools/glossary.py`, `content/src/main/resources/base-fr.json`, `base-fr.sha256` | lexique |
| `docs/contracts/PEDAGOGY-2027.md` §8 à §12, `docs/cursor/HANDOFF-CLAUDE-FAMILLE-12.md` | contrat et instructions |

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| `tools/v2/harness.sh test` (JVM) | oui | oui, par Claude, à `c469764` | 341/341, dont `experience-2027` 158/158 |
| `compose-check.sh types`, `types-host` | — | oui | OK (Compose desktop 1.7.3, pas Android) |
| `compose-check.sh journeys` | oui | oui | 45/45, dont `Pedagogy2027JourneyTest` 7/7 (360 dp, police 200 %) |
| Rendus `PedagogyRenderKt` | — | oui | clair, sombre, 360 dp × 200 % relus |
| Robolectric Android | oui (même classe) | non par Claude | non exécuté par Claude ; non exécuté par Cursor selon L-CU-03 |
| Galaxy, TalkBack réel | non | non | non exécuté |

## Fonctionnalités

- Implémentées : celles de la ligne « Fonctionnalité ».
- Absentes ou partielles : carte anatomique dans la fiche (R22) absente à ce SHA, livrée plus tard en L-CL-05 ; contenus non relus par un professionnel ; seuils du parcours fixés sans mesure d'usage.

## Limites

- Frontière avec `TeachingEngine` de Mistral Lab à arbitrer (MA-06, `PEDAGOGY-2027.md` §12).
- Anomalies ouvertes : aucune propre au lot ; l'affichage « Poids du corps » sur une course (CL-11) concernait aussi la fiche, corrigé en L-CL-06.

## Trois versions

- Dernière livrée : c469764d56351de51ea1ba204763b94e90bf3df6
- Dernière auditée : c4415e14988ea1190e805f6c75fc9d66d35d84dc (EN ATTENTE DE PREUVES : conforme en méthode, lu statiquement, non exécuté)
- Intégrée : c469764d56351de51ea1ba204763b94e90bf3df6, assemblé par Cursor en `cd806d6f` (L-CU-03)

## Statut d'audit

EN ATTENTE DE PREUVES (sur `c4415e1`). Le SHA intégré `c469764` est un descendant : il n'hérite pas du verdict.

## Prochaine action

- Action : rejeu des tests par Mistral Audit sur `c469764` ; Robolectric `Pedagogy2027JourneyTest` par Cursor.
- Responsable : Mistral Audit, puis Cursor.

## Instruction d'intégration

déjà intégré (L-CU-03). Rien d'autre à brancher pour ce SHA.

## Extrait éventuel

aucun extrait
