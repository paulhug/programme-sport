# Frontières rejouées et limites

Les classes citées sont présentes dans `host/cases.json` et les XML conservés. « Hôte » ne qualifie ni le GNSS ni les politiques Samsung. Les quatre invocations natives sont détaillées séparément dans le reçu ; elles n'étendent pas implicitement toute cette table au matériel Android.

| Scénario demandé | Preuve hôte exécutée | Limite |
|---|---|---|
| Ouverture sans position | `OutdoorLocationControllerTest.noRegistrationOrPointBeforeExplicitConsentEvenWithPermission`, `OutdoorMapFirstHostTest` | fournisseurs simulés |
| Activation volontaire | `activationWithoutPermissionIsDeniedAndDoesNotReadProviders`, `precisePermissionUsesGpsAndPlatformFallbackThenPublishesActualAccuracy` | aucun fix satellite |
| Premier fix | `coldAcquisitionBecomesTemporarilyUnavailableButCanRecoverOnRealFix` | horloge et observations de test |
| Amélioration de qualité | `OutdoorProgressTest`, `OutdoorAcquisitionReliabilityTest` | règle existante, pas exactitude physique |
| Approximatif | `approximatePermissionAllowsAndroidProvidersAndKeepsReportedUncertainty`, `approximatePermissionCanUseGpsWithoutAnyNetworkProvider` | permission simulée |
| Précis | `precisePermissionUsesGpsAndPlatformFallbackThenPublishesActualAccuracy`, retrait précis→coarse | rayon non garanti physiquement |
| Recentrage manuel | `OutdoorCameraTargetTest` | interruptions/idles synthétiques ; cas natif existant séparé |
| Suivi automatique | `OutdoorMapLocationTest`, tests caméra | état rendu hôte ; renderer interrogé en natif séparément |
| Geste manuel | `dragFreesTheCameraAndNewFixesDoNotSilentlyReenableFollowing` | geste/état Compose hôte |
| Suivi désactivé | deux nouveaux `OutdoorFollowRestorationTest` | boolean SavedState, pas restauration de fix |
| Sélection d'itinéraire | `OutdoorRoute2027JourneyTest`, `OutdoorMap2027JourneyTest` | moteur de route non modifié ; échec connectors central conservé |
| Démarrage enregistrement | `OutdoorRecordingRuntimeTest`, `OutdoorRecordingServiceTest` | journal et service en hôte, pas sortie physique |
| Pause/reprise enregistrement | runtime/service et tests de continuité existants | pas test batterie/Doze OEM |
| Arrière-plan/reprise | `OutdoorLocationControllerTest.backgroundPauseClearsPointAndLatePreviousSessionCallbacksCannotRestoreIt`, `MapNativeLifetimeTest` | pause/reprise réelle aussi visée par campagne native |
| Recréation | `aNewOwnerDoesNotRestoreConsentAndOldCallbacksCannotReachItsNewSession`, `explicitFreeCameraSurvivesSavedStateRestorationWithoutSavingTheFix` | remplacement propriétaire et SavedState Robolectric ; pas recréation native nouvelle revendiquée |
| Callback périmé après retrait | contrôleur génération, `MapNativeLifetimeTest`, nouveau raster non annulable | tardif injecté déterministe |

Zoom source/densité/couche et URL : `MapLibreStyleTest`, `MapFundLoadTest`, tests de ressources et de fonds présents dans le reçu ; aucun zoom/256px changé. PNG tronqué déjà refusé avant correction. Cache : nouvelle horloge déterministe, âge Date/Age, max-age/no-store/no-cache, LRU 96, refus et conditionnels. Transport : garde des URL, pas de préchargement ; aucune requête réelle IGN/OSM nécessaire pour ces tests.

Les traces, routes, relief, paquets régionaux et hors ligne gardent leurs géométries et moteurs. Les tests de style et de continuité rejoués contrôlent sources inline, trous, sections et limites ; le chantier ne prétend pas avoir mesuré simultanément toutes les combinaisons sur Galaxy. L'annulation du calcul de GeoJSON rejette sa publication périmée ; elle ne préempte pas l'encodeur synchrone au milieu de sa boucle.

Les mesures absentes restent absentes : frames manquées, temps GPU, coût isolé d'un changement de style, doublons réseau à grande échelle, pic RAM, autonomie et exactitude au terrain. Le compteur de requêtes et les frames terminées du scénario natif ne remplacent aucune de ces mesures.
