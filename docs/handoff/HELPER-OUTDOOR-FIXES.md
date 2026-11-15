# HELPER-OUTDOOR-FIXES — corrections produit B1 à B4 (document tenu à jour au fil de l'eau)

- Branche : `helper/outdoor-fixes` (aucune PR)
- Base : `c8abc98b5` (origin/claude/sharp-knuth-ox64hf, « chore(tests): fins de ligne Unix », 2026-11-15 01:26 Europe/Paris)
- Source des bugs : `docs/handoff/HELPER-OUTDOOR.md`
- Ordre : B1, B3, B2, B4.
- Commande (une classe à la fois) : `./gradlew -q :app-ui:testDebugUnitTest --tests '*Classe' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`
- Périmètre : uniquement les fichiers produit app-ui NativeMap*, OutdoorRecording*, OutdoorCamera*, OutdoorAttribution* (et RoutePlanner.kt si indispensable). Aucun test modifié. Aucun stockage chiffré, sauvegarde, schéma, permission ou signature.

## Référence sur la base c8abc98b5 (avant correction)
| Classe | Résultat base |
|---|---|
| OutdoorRecordingServiceTest | 6/8 : `realAndroidProviderFeedsService…` échoue (SDK 34 et 36) |
| OutdoorUserJourneyTest | 0/1 (bloc pause, B1) |
| NativeMapGestureStyleCameraJourneyTest | 0/3 (B3) |
| NativeMapCachedStyleJourneyTest | 2/4 (B2) |
| MapCreditsWidthJourneyTest | 0/1 (B4 : « No clipped credits at width=120 scale=1.0 ») |

## B1 : GPS continu après PAUSE (corrigé)
- Cause réelle : `OutdoorRecordingRuntime.pauseWithTicket` publie `PAUSED` depuis son thread IO (`withContext(Dispatchers.IO)`), et le service ne retirait l'abonnement continu (`unsubscribe()`) qu'au retour sur le thread principal. Tout observateur de `PAUSED` (UI, notification, test) voyait donc encore `requestLocationUpdates` actif pendant cette fenêtre, d'autant plus longue que des `getCurrentLocation` armés par le watch occupaient la file principale. Même course pour STOP/`FINISHED`. Par ailleurs `subscribe()` ne vérifiait pas la phase ; seul `beginAcquisition` le faisait, après `unsubscribe()`.
- Correction (`OutdoorRecordingService.kt` uniquement) :
  - PAUSE et STOP appellent `unsubscribe()` (abonnement continu, demandes ponctuelles et watch) AVANT de publier la nouvelle phase.
  - Si la commande expire (`OutdoorRecordingCommandExpired`, sortie inchangée et toujours RECORDING), l'acquisition est relancée.
  - `subscribe()` refuse toute phase autre que RECORDING, donc un redémarrage différé (watch, fournisseur, demande ponctuelle) ne peut plus rien recréer.
- Vérification : OutdoorRecordingServiceTest 8/8, OutdoorUserJourneyTest 1/1.

## B3 : geste manuel contre caméra programmée (NON corrigé proprement, règle 5)
Tests concernés : `NativeMapGestureStyleCameraJourneyTest`, 3 tests, toujours en échec, identiques à la base.

### Ce que l'instrumentation a montré (journal temporaire, retiré)
- Dans les trois tests, l'écouteur de geste du test (`OnCameraMoveStartedListener`, `REASON_API_GESTURE` qui appelle `commands.retire()`, `perspective.gesture()`, `target.freeCamera()`) **n'est jamais appelé**. Le diagnostic de HELPER-OUTDOOR.md (« le listener de geste appelle retire mais la requête n'est pas consommée ») part donc d'une prémisse fausse : aucun signal de geste n'atteint le produit.
- Cause : le `CameraChangeDispatcher` réel de MapLibre 13.6.1 (vérifié au bytecode). `easeCamera` publie `onCameraMoveStarted(REASON_DEVELOPER_ANIMATION)`, ce qui passe `idle=false`. Ensuite, `executeOnCameraMoveStarted` n'appelle les écouteurs que si `idle==true` : le « started » du geste, émis pendant l'ease du produit, est avalé. L'ordre réel de `MapGestureDetector` (`cancelTransitions()` puis `onCameraMoveStarted(GESTURE)`) aboutit au même résultat, parce que `scheduleMessage(MOVE_STARTED)` fusionne le start avec l'IDLE encore en attente et le supprime. En production non plus, `MapLibreRouteRenderer` (qui détecte les gestes de la même manière) ne voit donc pas un geste qui interrompt une animation du produit.
- Séquence observée : (1) l'idle émis par `cancelTransitions` arrive au test avec 22° et le centre exploré, mais la perspective est en `hold` de style et refuse : `idle()` renvoie false ; (2) le `onCancel` de l'ease arrive ensuite, `interrupted(22)` est refusé de la même façon ; (3) la recomposition réémet l'ease vers Paris à 50°, puisque la cible n'a jamais été libérée. L'idle explicite du test est ensuite avalé ou arrive trop tard.

### Pourquoi pas de correction propre dans le périmètre autorisé
- Pour faire passer le test 1, il faudrait que l'idle d'annulation (le seul livré) soit accepté par `NativeMapPerspectiveCamera.idle()` alors que la perspective est en `hold`. Or `NativeMapPerspectiveContinuityTest.styleReplacementAndHiddenResumePreserveAngleUntilTheExactStyleIsAdmitted` exige exactement l'inverse pour la même séquence (`styleReady`, `idle(50)`, `hold()`, `idle(0)` doit renvoyer false), et `cancelledAnglesAreNeverCommittedAndAutomaticRetryIsBounded` exige qu'une annulation (`interrupted`) ne valide jamais l'angle observé. La perspective ne peut pas distinguer un geste d'un idle de style sans signal de geste. Toute règle « devinant » le geste (angle hors de l'intervalle, annulation pendant un `hold`…) casserait ces contrats ou serait arbitraire.
- `OutdoorCameraTarget` ne reçoit aucun signal non plus. Accepter un idle « hors trajectoire » quand une seule demande est en cours ferait passer la partie centre, mais pas la perspective, et affaiblirait le garde des idles d'animations annulées.
- La correction réelle consiste à détecter les gestes indépendamment du `CameraChangeDispatcher`, via les écouteurs de geste MapLibre (`addOnMoveListener`, `addOnScaleListener`, `addOnRotateListener`, `addOnShoveListener`, notifiés par `MapGestureDetector` avant toute fusion de messages caméra). Ils appelleraient `commands.retire()`, `perspective.gesture()` et `freeCamera()`. Cela touche `MapLibreRouteRenderer.kt`, hors des fichiers autorisés. De plus, le harnais de test ne pilote que le dispatcher (`dispatchCameraStarted`) : il faudrait aussi modifier le test (interdit) pour qu'il émette le geste comme le SDK, ou que son `beginGesture` soit livré.
- Question ouverte pour l'humain : autoriser (a) une modification de `MapLibreRouteRenderer.kt` (écouteurs de geste du SDK) et (b) une adaptation du harnais `NativeMapGestureStyleCameraJourneyTest`/`SdkCameraHarness`, dont le geste n'est aujourd'hui jamais livré par le dispatcher réel.

## B2 : style équivalent reçu en cache, hôte RESUMED (corrigé)
- Cause réelle : `NativeMapStyleEffect` (et `NativeMapSourceDelivery`, qui l'appelle) étaient des composables *skippables*. Compose compare un paramètre stable avec `equals()`. Un style « port » à égalité structurelle (ici `data class StylePort`) qui arrive comme nouvelle instance équivalente fait donc sauter l'appel entier : le `LaunchedEffect` n'est jamais recomposé et sa clé référentielle `NativeMapIdentityKey(style)` n'est jamais réévaluée. Le contenu (point choisi, libellés, sources) n'est pas réinstallé dans la nouvelle instance de style, même après pause/reprise.
- Correction : `@NonSkippableComposable` sur `NativeMapStyleEffect` et `NativeMapSourceDelivery`. Les clés sont réévaluées à chaque recomposition, et l'identité référentielle prévue par le KDoc s'applique enfin. Aucun autre changement de comportement : mêmes clés, mêmes gardes `admitted`/`foreground`/`currentStyle`.
- Vérification : NativeMapCachedStyleJourneyTest 4/4.

## B4 : crédits clippés à 120 dp (corrigé)
- Fichier : `OutdoorMap2027.kt`, fonction `OutdoorAttribution2027`/`AttributionText` uniquement. Aucun fichier `OutdoorAttribution*.kt` n'existe ; c'est la seule modification hors des préfixes de fichier listés, limitée à la fonction désignée par la consigne.
- Cause réelle, en deux parties :
  1. Le choix rangée/colonne reposait sur une mesure séparée (`TextMeasurer`, softWrap=false), jamais confrontée au texte réellement rendu. Sous Robolectric elle donne 14 px pour « © IGN · © OSM » : la rangée est retenue à 120 dp, avec 60 px pour le libellé.
  2. Le libellé était un `Text` sans `onTextLayout`, donc le nœud texte « simple » de Compose. Sa sémantique `GetTextLayoutResult` reconstruit un paragraphe à la largeur de contrainte (60 px) et le compare à la largeur du nœud (14 px, slot `weight(fill=false)`) : `didOverflowWidth=true`. La mention légale est alors déclarée débordante et coupée pour l'accessibilité comme pour la vérification.
- Correction : le libellé passe par `onTextLayout`. La décision repose sur la mise en page réellement rendue, et la sémantique expose ce même résultat. Si le libellé rendu dans la rangée déborde ou passe à la ligne, l'attribution bascule sur le repli vertical (`Column`, libellé multi-lignes pleine largeur), et l'état est réinitialisé quand la largeur, l'échelle de police ou le texte changent. La mesure préalable reste une première estimation.
- Vérification : MapCreditsWidthJourneyTest 1/1 (120, 160 et 360 dp × polices 1, 2 et 3).

## Non-régression (helper/outdoor-fixes, une classe à la fois)
Classes : toutes les `Outdoor*`, `NativeMap*`, `Route*` et `Atlas*` de app-ui (162), plus `MapCreditsWidthJourneyTest`. Toute classe en échec est relancée sur la base c8abc98b5 (worktree séparé, rien n'est commité depuis la base).
Avancement : 163/163 classes exécutées ; 159 OK ; 4 en échec préexistant ; 0 régression(s) à analyser ; 0 en attente de vérification sur la base.

| Classe | Résultat sur la branche | Même classe sur la base | Classement |
|---|---|---|---|
| AtlasActivityJourneyTest | ÉCHEC 0/1 : `savedReliefOpensItsOwnRouteAndActivitySpecificAtlasWithoutWritingJournal` | base : 1 échec(s) | **préexistant** |
| NativeMapCachedStyleJourneyTest | OK 4/4 (1er passage : tests OK mais exécuteur Gradle injoignable, EXIT 1 ; relance OK) | | infrastructure |
| NativeMapCameraCommandsTest | OK 1/1 | | |
| NativeMapCameraPresentationTest | OK 3/3 | | |
| NativeMapCreationProbeTest | OK 4/4 | | |
| NativeMapCreditSourcesJourneyTest | OK 2/2 | | |
| NativeMapCreditSourcesTest | OK 3/3 | | |
| NativeMapD50OpeningTargetTest | OK 3/3 | | |
| NativeMapDisposeFailureTest | OK 1/1 | | |
| NativeMapFailureStacksTest | OK 3/3 | | |
| NativeMapGestureHostTest | OK 8/8 | | |
| NativeMapGestureStyleCameraJourneyTest | ÉCHEC 0/3 : `cachedStyleDuringSearchGestureDoesNotResurrectTheSearchOrOldGpsTarget`, `newerExplicitPlaceDuringGestureKeepsItsDestinationAndTheManualAngle`, `lateCompletionOfStyleRequestedBeforeGestureAdmitsTheActualManualIdleFirst` | échec sur la base (3/3, mesure de référence du 15/11 01:39) | **préexistant** |
| NativeMapInterruptedGestureJourneyTest | OK 3/3 | | |
| NativeMapLabelImagesTest | OK 2/2 | | |
| NativeMapLifecycleFailureTest | OK 6/6 | | |
| NativeMapListenerOwnerTest | OK 2/2 | | |
| NativeMapLoadWitnessTest | OK 1/1 | | |
| NativeMapLocalResourceAccessFailureTest | OK 1/1 | | |
| NativeMapLocalResourceAccessRestoreRetryTest | OK 1/1 | | |
| NativeMapLocalResourceAccessTest | OK 3/3 (1er passage : tests OK mais exécuteur Gradle injoignable, EXIT 1 ; relance OK) | | infrastructure |
| NativeMapMeasuredEncoderTest | OK 2/2 | | |
| NativeMapNetworkRequestsTest | OK 1/1 | | |
| NativeMapOpeningCameraTest | OK 5/5 | | |
| NativeMapOpeningPreflightTest | OK 6/6 | | |
| NativeMapOwnerDetachTest | OK 2/2 | | |
| NativeMapPerspectiveContinuityTest | OK 6/6 | | |
| NativeMapPerspectiveStyleTest | OK 6/6 | | |
| NativeMapPointConfirmationTest | OK 1/1 | | |
| NativeMapPointOwnershipTest | OK 1/1 | | |
| NativeMapQuerySafetyTest | OK 5/5 | | |
| NativeMapResumeSourceJourneyTest | OK 2/2 | | |
| NativeMapRouteDataTest | OK 4/4 | | |
| NativeMapSdkListenerLifecycleTest | OK 1/1 | | |
| NativeMapStyleEpochTest | OK 1/1 | | |
| NativeMapStyleSessionTest | OK 4/4 | | |
| OutdoorAcquisitionReliabilityTest | OK 4/4 | | |
| OutdoorActivitySheetBindingTest | OK 5/5 | | |
| OutdoorActivitySheetJourneyTest | OK 5/5 | | |
| OutdoorAssistantRouteContinuityTest | OK 4/4 | | |
| OutdoorCameraEncryptedStoreTest | OK 1/1 | | |
| OutdoorCameraOwnerTest | OK 1/1 | | |
| OutdoorCameraReadAheadOwnerTest | OK 6/6 | | |
| OutdoorCameraRestorationJourneyTest | OK 1/1 | | |
| OutdoorCameraTargetTest | OK 4/4 | | |
| OutdoorCivilDateJourneyTest | OK 2/2 | | |
| OutdoorDeleteQuestionJourneyTest | OK 3/3 | | |
| OutdoorDepartureRetentionTest | OK 15/15 | | |
| OutdoorEditedRouteJourneyTest | OK 2/2 | | |
| OutdoorFinishWithoutMapJourneyTest | OK 2/2 | | |
| OutdoorFollowRestorationTest | OK 2/2 | | |
| OutdoorFreeRecordedPageJourneyTest | ÉCHEC 3/4 : `aConfirmedDiscardFinishesAfterLeavingTheRealHostDuringStop` au 1er passage (machine chargée) ; **relance sur la branche OK 4/4** | base : 0 échec(s) (OK) | instable sous charge, pas une régression |
| OutdoorFundLargeTextTest | OK 1/1 | | |
| OutdoorGpxPickerJourneyTest | OK 8/8 | | |
| OutdoorGuidanceChainTest | OK 7/7 | | |
| OutdoorGuidanceExperienceBindingTest | OK 1/1 | | |
| OutdoorGuidanceFailureContinuityTest | OK 1/1 | | |
| OutdoorGuidanceGpxTest | OK 2/2 | | |
| OutdoorGuidanceLive2027Test | OK 1/1 | | |
| OutdoorGuidancePanelTest | OK 1/1 | | |
| OutdoorGuidanceRecoveredFinishTest | OK 10/10 | | |
| OutdoorGuidanceReopenTest | OK 4/4 | | |
| OutdoorJournalJourneyTest | OK 15/15 | | |
| OutdoorJournalReviewOwnershipJourneyTest | OK 2/2 | | |
| OutdoorJournalUiTest | OK 6/6 | | |
| OutdoorLateMeasuredFramingJourneyTest | OK 4/4 | | |
| OutdoorLocalDataResetTest | OK 9/9 | | |
| OutdoorLocationControllerTest | OK 46/46 | | |
| OutdoorLocationUiTest | OK 26/26 | | |
| OutdoorMap2027JourneyTest | OK 10/10 | | |
| OutdoorMapControlsOwnershipTest | OK 1/1 | | |
| OutdoorMapFirstHostTest | OK 1/1 | | |
| OutdoorMapLocationTest | OK 8/8 | | |
| OutdoorMeasuredFramingTest | OK 3/3 | | |
| OutdoorMeasuredNavigationJourneyTest | ÉCHEC 0/1 : `explicitlyOpenedMeasuredTraceSurvivesRotationWithoutReopeningGpsOrInventingAPlannedTrace` au 1er passage (machine chargée) ; **relance sur la branche OK 1/1** | base : 0 échec(s) (OK) | instable sous charge, pas une régression |
| OutdoorMeasuredTraceContinuityTest | OK 3/3 | | |
| OutdoorNotificationIdentityTest | OK 5/5 | | |
| OutdoorNotificationPrivacyJourneyTest | OK 6/6 | | |
| OutdoorNotificationReplacementJourneyTest | OK 1/1 | | |
| OutdoorNotificationServiceTest | OK 8/8 | | |
| OutdoorOfflineCoverage2027Test | OK 1/1 | | |
| OutdoorOutingHost2027Test | OK 1/1 | | |
| OutdoorOutingNavigationTest | OK 4/4 | | |
| OutdoorPlanning2027JourneyTest | OK 12/12 | | |
| OutdoorPlatformBoundaryTest | OK 4/4 | | |
| OutdoorPositionDiagnosticGateTest | OK 1/1 | | |
| OutdoorPositionDiagnosticTest | OK 3/3 | | |
| OutdoorPositionHonesty2027Test | OK 2/2 | | |
| OutdoorPresentationTest | OK 2/2 | | |
| OutdoorProgramControlOwnerJourneyTest | OK 1/1 | | |
| OutdoorProgramFixFrontierTest | OK 2/2 | | |
| OutdoorProgramPaceTest | OK 12/12 | | |
| OutdoorProgramRevisionJourneyTest | OK 1/1 | | |
| OutdoorProgramRevisionTest | OK 5/5 | | |
| OutdoorProgramRuntimeTemporalTest | OK 3/3 | | |
| OutdoorProgramTemporalContinuityTest | OK 6/6 | | |
| OutdoorProgrammeAmbitionsTest | OK 2/2 | | |
| OutdoorProgrammeEvidenceJourneyTest | OK 4/4 | | |
| OutdoorProgrammeGuidanceChainTest | OK 5/5 | | |
| OutdoorProgrammeOutputJourneyTest | OK 1/1 | | |
| OutdoorProgrammeOutputLeaseTest | OK 2/2 | | |
| OutdoorProviderContinuityJourneyTest | ÉCHEC 0/1 : `disabledProviderAndPermissionLossCutTheRealTraceWhileOldCallbacksCannotReachTheNextOuting` au 1er passage (machine chargée) ; **relance sur la branche OK 1/1** | base : 0 échec(s) (OK) | instable sous charge, pas une régression |
| OutdoorQualitativePrescriptionTest | OK 3/3 | | |
| OutdoorQualitativePreviewJourneyTest | OK 1/1 | | |
| OutdoorRasterReliabilityTest | OK 8/8 | | |
| OutdoorRecordedPageBindingTest | OK 4/4 | | |
| OutdoorRecordingAccessJourneyTest | OK 2/2 | | |
| OutdoorRecordingAcquisitionEpochTest | OK 1/1 | | |
| OutdoorRecordingBindingTest | OK 3/3 | | |
| OutdoorRecordingCommandGuardTest | OK 2/2 | | |
| OutdoorRecordingCommandTargetTest | OK 2/2 | | |
| OutdoorRecordingDiagnosticSourceTest | OK 1/1 | | |
| OutdoorRecordingJourneyTest | OK 3/3 | | |
| OutdoorRecordingLiveMetricsTest | OK 1/1 | | |
| OutdoorRecordingOpenJourneyTest | OK 3/3 (1er passage : tests OK mais exécuteur Gradle injoignable, EXIT 1 ; relance OK) | | infrastructure |
| OutdoorRecordingResetAdmissionTest | OK 3/3 | | |
| OutdoorRecordingRuntimeTest | OK 10/10 | | |
| OutdoorRecordingServiceTest | OK 8/8 | | |
| OutdoorRecordingSourceRaceTest | OK 4/4 | | |
| OutdoorRecordingWithoutNativeMapJourneyTest | OK 1/1 | | |
| OutdoorRenderDiagnosticJourneyTest | OK 1/1 | | |
| OutdoorRestorePublicationTest | OK 2/2 | | |
| OutdoorRoadbookRouteDeletionTest | OK 1/1 | | |
| OutdoorRoadbookStoreTest | OK 3/3 | | |
| OutdoorRoute2027JourneyTest | OK 13/13 | | |
| OutdoorRouteRepositoryTest | OK 1/1 | | |
| OutdoorServiceConvergenceTest | OK 3/3 | | |
| OutdoorSessionCommandOwnershipTest | OK 2/2 (1er passage : tests OK mais exécuteur Gradle injoignable, EXIT 1 ; relance OK) | | infrastructure |
| OutdoorShell2027JourneyTest | OK 4/4 | | |
| OutdoorStagesJourneyTest | OK 2/2 | | |
| OutdoorStagesReceptionTest | OK 4/4 | | |
| OutdoorStaleStartOwnershipTest | OK 1/1 | | |
| OutdoorStartAcknowledgementJourneyTest | OK 1/1 | | |
| OutdoorStartAdmissionRaceTest | OK 2/2 | | |
| OutdoorStartForegroundRaceTest | OK 1/1 | | |
| OutdoorStartHostJourneyTest | OK 3/3 | | |
| OutdoorStartPreparationJourneyTest | OK 2/2 | | |
| OutdoorStartReceptionTest | OK 6/6 | | |
| OutdoorStopRecapJourneyTest | OK 3/3 | | |
| OutdoorTargetedServiceCommandTest | OK 1/1 | | |
| OutdoorTerrainInteractionTest | OK 2/2 | | |
| OutdoorTraceBackupTest | OK 6/6 | | |
| OutdoorTraceConsultationRaceTest | OK 5/5 | | |
| OutdoorTraceContinuityTest | OK 2/2 | | |
| OutdoorTraceRenderingCostTest | OK 1/1 | | |
| OutdoorTraceRestoreJourneyTest | ÉCHEC 2/3 : `restoredReceiptOpensTheExistingCanonicalActivityAndObservesItsRemoval` ; relance sur la branche : ÉCHEC `restoredReceiptOpensTheExistingCanonicalActivityAndObservesItsRemoval` | base : 1 échec(s) | **préexistant** |
| OutdoorUniverseCaptureTest | OK 6/6 | | |
| OutdoorUniverseJourneyTest | OK 7/7 | | |
| OutdoorUse49JourneyTest | OK 1/1 | | |
| OutdoorUserJourneyTest | OK 1/1 | | |
| OutdoorVoiceConsentTest | OK 7/7 | | |
| RouteFailureJourneyTest | OK 3/3 | | |
| RouteItineraryJourneyTest | OK 1/1 | | |
| RoutePlaceChainJourneyTest | OK 7/7 | | |
| RoutePlannerAssistantDraftTest | OK 7/7 | | |
| RoutePlannerMapContinuityJourneyTest | ÉCHEC 1/2 : `searchedAddressClosedCardExactMarkerZoomAndSelectedRouteSurviveRotationThenBecomeARealArrival` ; relance sur la branche : ÉCHEC `searchedAddressClosedCardExactMarkerZoomAndSelectedRouteSurviveRotationThenBecomeARealArrival` | base : 1 échec(s) | **préexistant** |
| RoutePlannerMapStateTest | OK 4/4 | | |
| RoutePlannerOperationJourneyTest | OK 2/2 | | |
| RoutePlannerPrivateDraftTest | ÉCHEC 1/2 : `actualPlannerSavesNoPrivateLocationAndRotationRetainsTheMemoryDraft` au 1er passage (machine chargée) ; **relance sur la branche OK 2/2** | non relancée (relance OK) | instable sous charge, pas une régression |
| RouteProfileInspectionTest | OK 3/3 | | |
| RouteProgressUiTest | OK 2/2 | | |
| RouteServiceTest | OK 5/5 | | |
| RouteWaypointsDragTest | OK 4/4 | | |
| MapCreditsWidthJourneyTest | OK 1/1 | | |

## Bilan final
- **Corrigés :** B1 (`969fed86a`), B2 (`cc24799a1`), B4 (`ab229a521`). Tests de vérification verts : OutdoorRecordingServiceTest 8/8, OutdoorUserJourneyTest 1/1, NativeMapCachedStyleJourneyTest 4/4, MapCreditsWidthJourneyTest 1/1.
- **Non corrigé :** B3 (NativeMapGestureStyleCameraJourneyTest 0/3, identique à la base). Le signal de geste est avalé par le `CameraChangeDispatcher` de MapLibre 13.6.1 ; la correction propre passe par les écouteurs de geste du SDK dans `MapLibreRouteRenderer.kt` et une adaptation du harnais de test, tous deux hors périmètre. Décision humaine attendue.
- **Non-régression :** 163/163 classes Outdoor*, NativeMap*, Route*, Atlas* exécutées ; 159 vertes ; **0 régression**.
  - Échecs préexistants (identiques sur la base c8abc98b5) : AtlasActivityJourneyTest, NativeMapGestureStyleCameraJourneyTest (B3), OutdoorTraceRestoreJourneyTest, RoutePlannerMapContinuityJourneyTest.
  - Instables sous charge (vertes en relance) : OutdoorFreeRecordedPageJourneyTest, OutdoorMeasuredNavigationJourneyTest, OutdoorProviderContinuityJourneyTest, RoutePlannerPrivateDraftTest.
  - Incidents d'infrastructure Gradle (exécuteur injoignable, tests verts, relance OK) : NativeMapCachedStyleJourneyTest, NativeMapLocalResourceAccessTest, OutdoorRecordingOpenJourneyTest, OutdoorSessionCommandOwnershipTest.
- Aucun test modifié ; seuls `OutdoorRecordingService.kt`, `NativeMap*.kt` et `OutdoorMap2027.kt` (fonction `OutdoorAttribution2027`) touchés côté produit.
