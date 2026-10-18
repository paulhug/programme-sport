# Reçu de qualification : guidage Outdoor Android (Grok), 18/10/2026

Heures en Europe/Paris (CEST). Commandes : `./gradlew … --dependency-verification=strict --no-daemon`, JDK 17, Robolectric sous JDK 21.

## JVM et Robolectric (code de ce commit, parent 16adbffd)
- `:outdoor-follow:test` : 52/52, dont `SingleDeclarationTest`.
- `:app-ui:testDebugUnitTest` ciblé (18:51) : `OutdoorGuidanceChainTest` 4/4, `OutdoorGuidancePanelTest` 1/1, `OutdoorRoadbookStoreTest` 3/3.
- Ciblé (18:30) : `OutdoorRoute2027JourneyTest` 13/13, `V2InteractionsTest` 2/2.
- `OutdoorGuidanceGpxTest` 2/2 (19:07) : un tracé importé par le vrai `GpxImport` est suivi (ON_ROUTE, manœuvre annoncée une fois, `resume.json` sans coordonnées) ; un GPX à 2 `trkseg` garde 2 segments et le guidage annonce `LEG_GAP` (« Tronçon non relié »), sans raccord inventé.
- `OutdoorRoadbookRouteDeletionTest` 1/1 (19:15) : un parcours relu en JSON garde sa clé de géométrie et son roadbook ; `AppModel.delete("route", id)` efface le roadbook chiffré de ce parcours.
- `:app-ui:compileDebugAndroidTestKotlin` : OK, avertissements seulement.
- Non-régression large (9c2d25af, 18:00–18:13) :
  - `:engine-core:test` : 1313 tests, 2 échecs ;
  - `:app-ui:testDebugUnitTest` : 1187 tests, 13 échecs.
- Rejeu de ces échecs sur la **base 53a675ec** (code de ec3874e8 hors docs), dans `/workspace/q99-22b3` :
  - mêmes 2 échecs engine-core : `EnduranceProgressTest.knownDistanceRemainsAValidDistanceRecordWhenDurationIsUnknown`, `EngineTest.contentIntegrityAndCompleteness` ;
  - mêmes 12 échecs app-ui : `CapacitiesJourneyTest` (1), `HealthMappingTest` (1), `OfflineMapJourneyTest` (1), `PedagogyInventoryPlatformTest` (2), `PedagogyResources2027Test` (1), `PerformanceReviewJourneyTest` (2), `SessionChangeTest` (1), `UiJourneyTest` (3) ;
  - ils sont **hérités de la base** et ne sont pas causés par cette branche ;
  - le 13e, `V2InteractionsTest.systemAnimationSettingIsObservedWhileTheScreenIsOpen` (délai de 5 s sous charge), passe sur la base et passe 2/2 sur la branche au rejeu : instabilité de minutage.

## Émulateur grok-ps34 (AOSP API 34 x86_64, émulation logicielle TCG `-accel off`, SELinux Enforcing, KeyMint logiciel, sans audio) : ce n'est pas un Galaxy
- Run 1 (18:39, `run1-avant-correctif/`) :
  - `journal` 6/6 ;
  - `guidance` 1/2. `frenchVoiceIsEitherReadyOrDeclaredUnavailable` échoue avec « état final STARTING ». Bogue réel : sans moteur TTS, Android appelle `onInit(ERROR)` dans le constructeur, avant l'affectation de `tts`.
- Correctifs :
  - `onReady` traite l'échec sans dépendre de `tts` ;
  - le manifeste déclare `<queries>` `android.intent.action.TTS_SERVICE` (visibilité des paquets, pas une permission ; sans elle, aucun moteur n'est visible en API 30+).
- Run 2 (après correctif, `run2-apres-correctif/`) : `guidance` 2/2.
  - `declaredStagesAreSealedByTheDeviceKeystoreAndSurviveANewRuntime` : câblage de production `SportApplication.outdoorGuidance`, chiffrement par l'AndroidKeyStore réel, relecture par une nouvelle instance, effacement.
  - `frenchVoiceIsEitherReadyOrDeclaredUnavailable` : `grok_voice=UNAVAILABLE` (l'image AOSP n'a aucun moteur : `cmd package query-services -a android.intent.action.TTS_SERVICE` répond « No services found »). La voix lue réellement n'est **pas** prouvée ; l'écran affiche l'indisponibilité.
