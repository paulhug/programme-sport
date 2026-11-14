# HELPER-MISC — tests Robolectric divers (document tenu à jour au fil de l'eau)

- Branche : `helper/misc-tests` (aucune PR)
- Base : `8d8e2eb28` (origin/claude/sharp-knuth-ox64hf, « fix(santé): la navigation survit au changement de fuseau », 2026-11-14 21:18 Europe/Paris)
- Commande (une classe à la fois) : `./gradlew -q :app-ui:testDebugUnitTest --tests '*Classe' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
- Environnement : JDK Temurin 21 + Android SDK (`/workspace/android/env.sh`). Première compilation après rebase ≈ 10 min, puis 1,5 à 3 min par classe. Aucun OOM.
- Données : uniquement SYNTHETIC. Aucun fichier `src/main`, stockage chiffré, schéma, sauvegarde, permission ou signature touché.

## Bilan par classe

| Classe | Résultat | Commit | Remarque |
|---|---|---|---|
| ProgressGoalLifecycleJourneyTest | 3/3 vert | `5cdfa7eda` | Le formulaire exige désormais le sens de progression d'un objectif chiffré (Forms.kt, b1c15d811) : le test le choisit explicitement et vérifie `lowerIsBetter == true`. |
| CalibrationJourneyTest | 2/3 | `65080fe99` | Fixture ABORT → FINISH (règle V1.1 e637fdcff : une séance arrêtée ne valide jamais de repère). Reste rouge : B1. |
| CalibrationIntegrationTest | 1/1 vert | `5de8d2da3` | Même règle (ABORT → FINISH). |
| RecoveryIntegrationTest | 1/1 vert | `a813092ca` | Même règle : une reprise arrêtée ne fait pas avancer la phase. |
| AssistantCompositeTargetP4Test | 5/5 vert | `6fa2c249e` | L'ancienne valeur choisie par le modèle est refusée en amont (`resolve` → null, ca29cfcc5) : `!!.intent` → `?.intent`, toujours aucune intention. |
| FirstReferenceProtocolJourneyTest | 3/3 vert | `2860eb540` | L'éditeur ciblé enveloppe la question native et son testTag extérieur l'emporte. L'unicité est vérifiée par l'étiquette de l'éditeur, le titre « Préciser … » unique et l'option hang_max descendante. |
| SelfKnowledgeBindingTest | 1/2 | — | B2 (bug produit) |
| FirstProgramMeasurementNeedsBindingTest | 5/7 | — | en cours |
| DigitalBodyGeometryReadinessTest | 2/3 | — | à traiter |
| BodyImageGenerationJourneyTest | 0/1 | — | à traiter |
| LocalSpeechOutputTest | 3/5 | — | à traiter |
| NarrationPayloadPrivacyTest | 2/4 | — | à traiter |
| NarrationSettingsRevocationTest | 0/1 | — | à traiter |
| SixAxisGuidedSessionMainJourneyTest | 0/1 | — | à traiter |
| AssistantPreparationLifecycleTest | 2/3 | — | à traiter |

## Décision produit à confirmer
La règle V1.1 (e637fdcff, `ExerciseProgress`/`WorkReference` : `ActivityFacts.isCompleted`) fait qu'une séance ABORT reste partielle, même quand toutes les séries principales sont faites. Elle ne valide donc ni repère ni progression de reprise.
Trois tests construisaient leur scénario avec ABORT et ont été passés à FINISH. Si cette règle n'est pas voulue, c'est un bug à reprendre côté produit.

## Bugs produit

**B1 — CalibrationJourneyTest.loadedReferenceRequiresExplicitAvailableChargesAndRetainsTotalBarConvention** (l. 148)
- Observé : on choisit « Développé couché à la barre » et les charges 60/20 kg, puis on ouvre « Modifier les charges disponibles » (la fiche matériel s'ouvre bien) et on la ferme. Le formulaire « Prendre des repères » revient vierge : exercice « Pompes au mur », recherche vide, charges perdues.
- Attendu : retour au formulaire avec le geste et les charges choisis (`screenStates.SaveableStateProvider("calibration")` + `equipmentFromCalibration` sont prévus pour cela).
- Nature : donnée de saisie perdue.
- Suspects : `61e49f3ce` (2026-11-13, route matériel → `EquipmentFormWithReceipt`, garde `journalGestureAccepted`) et `b1c15d811` (2026-11-13, `FormDialog` réorganisé : le contenu passe dans une autre structure de groupes/`BoxWithConstraints`, ce qui peut changer les clés `rememberSaveable`).

**B2 — SelfKnowledgeBindingTest.p8dRunningConclusionReachesTheSurfaceWithRevisionsAndWithoutWriting** (l. 31)
- Observé : 4 sorties de course saisies à la main (Origin.MANUAL, SYNTHETIC) via `repo.saveActivity` ne produisent aucun constat. `SelfModel` ne sort que FREQUENCY avec 0 activité, et la limite `HEALTH_NOT_READ` est levée.
- Cause : `saveActivity` (LocalStore.kt ~l. 2189) crée un `RawActivityObservation("manual:<id>")`, donc l'activité porte `rawObservationIds=[manual:<id>]`. `AssistantModelPrivacy.containsHealth` traite tout `rawObservationIds` non vide (hors USER_FILE) comme de la Santé. Avec `assistantHealthAccess=false`, `HealthGate` retire alors toutes les activités manuelles.
- Attendu : une saisie manuelle n'est pas une donnée Santé ; la conclusion course atteint la surface.
- Nature : donnée sportive retirée à tort de la connaissance de soi.
- Suspects : propagation de `rawObservationIds` aux activités manuelles dans `61e49f3ce` / `b133fade7` (2026-11-13, `git log -S rawObservationIds`). La règle `containsHealth` date de `23123626d`.
