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
| SelfKnowledgeBindingTest | 1/2 | — | B2 (bug produit). |
| FirstProgramMeasurementNeedsBindingTest | 5/7 | — | B3, B4 (bugs produit). |
| DigitalBodyGeometryReadinessTest | 2/3 | — | E1 (limite d'environnement probable, pas de correction possible côté test sans affaiblir). |
| BodyImageGenerationJourneyTest | 0/1 | — | E1 (limite d'environnement Robolectric : vue « accélérée matériel », le chemin logiciel testé est inatteignable). |
| LocalSpeechOutputTest | 3/5 | — | B7 (bug produit, focus audio). |
| NarrationPayloadPrivacyTest | 3/4 (instable) | — | B5. |
| NarrationSettingsRevocationTest | 1/1 vert | `0ae415014` | Remplacer le contenu de MainActivity ferme son `JournalGestureAuthority`, ce qui rend la politique inactive (61e49f3ce). Le test réinstalle la même liaison que MainActivity (autorité liée au premier plan + `ObserveNarrationPresentation`). Le modèle local, actif par défaut (c26de146e), est désactivé pour isoler le chemin du consentement Santé en ligne. |
| SixAxisGuidedSessionMainJourneyTest | 0/1 | — | B6. |
| AssistantPreparationLifecycleTest | 3/3 vert | `1a04fc79e` | `forget()` marque désormais `releaseRequested=true` (« libération demandée ; prochain usage à recharger », 61e49f3ce) : égalité exacte sur `unloaded().copy(releaseRequested=true)`. |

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

**B3 — FirstProgramMeasurementNeedsBindingTest.generalCardioOffersOnlyItsActualC4EasyCalibrationWithNoNumericFitnessLevel** (l. 98)
- Observé : la carte « Cardio » existe, mais `measurementSessions` est vide. Pourtant le projet contient 3 séances de calibration cardio (pas `run`).
- Cause : `FirstProgramReferenceBinding.enrich` (l. ~99) ne retient une préparation cardio que si une étape hors échauffement a `exercise == "easy_run"`. Or `easy_run` est l'identifiant du MODÈLE de séance (`plan.id`) ; l'exercice réel des étapes est `run`. La condition n'est donc jamais vraie.
- Attendu : la séance facile C4 est proposée comme préparation du repère cardio.
- Nature : action sans effet, aucune préparation proposée.
- Suspect : `61e49f3ce` (2026-11-13, `git log -S 'it.exercise == "easy_run"'`).

**B4 — FirstProgramMeasurementNeedsBindingTest.aMissingWeightUsesItsExplicitMeasurementNeedRatherThanAWorkoutDerivedValue** (l. 106)
- Observé : pour l'ambition « Perdre du poids pour atteindre 72 kg », `reading.needs` est entièrement vide : aucun besoin `BODY_WEIGHT`, et l'explication « Le poids vient d'une mesure réellement saisie… » est absente.
- Attendu : un besoin poids sans valeur de départ, sans protocole, qui explique qu'il faut une mesure saisie.
- Cause probable : la fiche canonique (`CanonicalProgramContext` / `ProgramSheet`) ne produit plus d'axe BODY_WEIGHT pour cette phrase, ou le contexte n'est pas actif. Je ne l'ai pas isolée.
- Suspects : `61e49f3ce` / `b133fade7` (2026-11-13, binding et contexte canonique).

**B5 — NarrationPayloadPrivacyTest**
- Test 1, `withdrawingHealthRemovesAPublicSceneBodyNarrativeAndStillAllowsPublicBarbellFacts` (l. 41) :
  - Observé : après le retrait Santé, le fait public « Développé couché : objectif 140 kg » n'est jamais renarré (`calls` reste à 1 après 10 s). Le diagnostic montre pourtant que la politique l'autorise (`request.health=false`, `allows=true`).
  - Attendu : un nouvel appel et le récit affiché.
  - Lecture : un fait public autorisé n'est plus narré (`rememberScopedNarration`, ScopedNarrationHost.kt).
- Test 2, `aLateOldRequestCannotFillTheNewSlotAfterWithdrawalAndReopening` (l. 57) :
  - Observé : il passe quand on lui laisse plus de 5 s (deuxième appel lent) et échoue avec l'attente d'origine de 5 s.
- Suspect : `61e49f3ce` (ScopedNarrationHost, clés `slot`/lifecycle). Je n'ai pas modifié ce test : allonger les attentes masquerait le test 1.

**B6 — SixAxisGuidedSessionMainJourneyTest.sixAxesThroughRealSetsPauseRotationPartialFinishCorrectionContextualNextReviewAndWithdrawal** (l. 103)
- Observé : l'adoption, les 6 axes et l'aperçu C4 (bench) sont corrects. Ensuite, le rappel « training-start » capturé est appelé deux fois (double appui voulu par le test). `vm.busy` reste à `true` pendant plus de 45 s, `live=null`, aucune séance n'est créée et aucun message ne s'affiche.
- Attendu : un seul départ admis, l'écran `training-live` affiché.
- Nature : action sans effet, opération bloquée.
- Suspects : `baeba6f05` (2026-11-14, `run(silentWhenBusy=true)` sur les gestes de séance : le second appui est ignoré, mais le premier ne termine pas) et `61e49f3ce` (garde de gestes). Je n'ai pas vérifié si un appui unique aboutit, pour ne pas modifier le scénario.

**B7 — LocalSpeechOutputTest** (`LocalSpeechOutput.kt`, propriété du focus audio par tour)
- Test 1, `aReadyObserverCanSubmitANewerTurnWithoutTheInitializersOldPendingTurnDroppingItsFocus` (l. 106) :
  - Observé : pendant `onInit`, l'observateur READY soumet un tour plus récent, qui est prononcé et demande son focus. Le callback d'init livre ensuite quand même l'ancien tour en attente (`val next = pending … if (ready && next != null) deliver(next)`). Cet ancien tour redemande le focus, puis le relâche, ce qui remet `focus` à null. Le dernier focus demandé appartient donc au tour périmé. Une perte de focus n'arrête pas la voix du tour courant (`tts.isStopped` reste faux), et le focus du nouveau tour n'est plus suivi : il ne sera jamais rendu.
  - Attendu : l'init n'agit que sur son propre tour en attente s'il est encore courant. Le nouveau tour garde son focus et son écouteur, et une perte de focus coupe la voix.
- Test 2, `duplicateInitializationDoesNotRetireTheAlreadySpeakingTurnOrItsFocus` (l. 124) :
  - Observé : après un second `onInit`, la perte de focus `AUDIOFOCUS_LOSS_TRANSIENT` sur la demande en cours n'arrête plus la synthèse (`tts.isStopped` faux).
  - Attendu : le tour en cours garde son focus, et la perte de focus l'interrompt.
  - Mécanisme exact non isolé : le tour est soit retiré, soit terminé avant la perte de focus, et l'écouteur ignore alors `turns.current != turn`.
- Nature : garde de sécurité contournée (la voix continue malgré la perte de focus) et focus audio jamais rendu.
- Suspect : `61e49f3ce` (2026-11-13, « Init owns only its old pending turn », réécriture de la logique tours/focus).

## Limites d'environnement (pas des bugs produit démontrés)

**E1 — BodyImageGenerationJourneyTest.anOldDrawFunctionCannotReportIntoAnEqualButDistinctSourceOrANewComposition** (l. 39) et, cause probable, **DigitalBodyGeometryReadinessTest.actualSilhouetteAndKnownReadingsAreDrawnBeforeAtlasWorkAndAnEarlyTapKeepsItsExactRegion** (l. 79)
- Observé : sous Robolectric (sdk 34), `LocalView.current.isHardwareAccelerated == true` (mesuré par une trace temporaire, retirée depuis). `rememberBodyImageCommit` (BodyImageFrame.kt, `45d67e206`) prend alors le chemin matériel `registerFrameCommitCallback`, et Robolectric ne délivre jamais ce callback. Le chemin logiciel `view.post(callback)` que le test vise (« software commit ») n'est jamais emprunté : aucune image n'est rapportée (`frames` vide, `onFirstImage` jamais appelé).
- Essai : `@GraphicsMode(LEGACY)` sur la classe ne change rien (toujours rouge), essai annulé.
- Pour DigitalBody, le test reste en `@GraphicsMode(NATIVE)` et attend `firstImage != null`, qui dépend du même callback. L'écran affiche bien le résumé et « Préparation des zones tactiles… ». Je n'ai pas fait de mesure dédiée.
- Pourquoi rien n'est corrigé : il faudrait injecter une fausse vue non accélérée (une vue non attachée n'exécute pas `post`) ou forcer le chemin dans le code produit. Ni l'un ni l'autre n'est permis par les règles. À traiter par le propriétaire : soit un point d'injection de test pour `hardware`, soit des tests instrumentés sur appareil.

## Bilan final
- Vertes : ProgressGoalLifecycle, CalibrationIntegration, Recovery, AssistantCompositeTargetP4, FirstReferenceProtocol, NarrationSettingsRevocation, AssistantPreparationLifecycle.
- Réparées partiellement : CalibrationJourney, encore rouge sur B1.
- Restent rouges :
  - bugs produit : SelfKnowledgeBinding (B2), FirstProgramMeasurementNeedsBinding (B3, B4), NarrationPayloadPrivacy (B5), SixAxisGuidedSessionMainJourney (B6), LocalSpeechOutput (B7) ;
  - environnement : BodyImageGenerationJourney et DigitalBodyGeometryReadiness (E1).
- Aucun test affaibli, aucun fichier hors `src/test` et ce document modifié.
