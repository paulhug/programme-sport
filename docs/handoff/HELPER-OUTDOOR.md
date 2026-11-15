# Handoff helper — tests Outdoor (helper/outdoor-tests)

Branche : `helper/outdoor-tests`, base `claude/sharp-knuth-ox64hf@36b07d50c00e6859c956bd03424de26d207e28e8`.
Objectif : aligner les classes de test listées sur l'interface Outdoor refaite, sans affaiblir.

## État

| Classe | État | Notes |
| --- | --- | --- |
| OutdoorRecordingServiceTest | 6/8 verts, 2 échecs = bug produit B1 (voir ci-dessous) | alignée |
| OutdoorFreeRecordedPageJourneyTest | 4/4 verts | alignée (départ libre par le bouton secondaire de la carte) |
| OutdoorJournalReviewOwnershipJourneyTest | 2/2 verts | alignée (libellé « titre · date » en sous-chaîne) |
| OutdoorMapFirstHostTest | 1/1 vert | vert d'origine sur cette base |
| OutdoorOutingHost2027Test | 1/1 vert | alignée (réouverture du panneau après la fin de sortie) |
| OutdoorRecordingOpenJourneyTest | 3/3 verts | verts d'origine sur cette base |
| OutdoorStopRecapJourneyTest | 3/3 verts | alignée (commandes de la page de sortie) |
| OutdoorUserJourneyTest | échec au bloc pause = bug produit B1 | navigation alignée (stabilisation ATLAS avant réouverture du panneau ; page sortie restaurée après recreate ; listeners continus) |
| NativeMapCachedStyleJourneyTest | 2/4 verts, 2 échecs = bug produit B2 (voir ci-dessous) | alignée (pompage des vrais dispatchers) |
| NativeMapCreditSourcesJourneyTest | 2/2 verts | alignée (`fontScale` réel par la configuration de l'application) |
| NativeMapGestureStyleCameraJourneyTest | 0/3 : les trois échouent sur le bug produit B3 (voir ci-dessous) | alignée (livraison du looper après dispatch, pattern des bancs verts) |
| NativeMapInterruptedGestureJourneyTest | 3/3 verts | alignée (pompage du looper après dispatch) |
| NativeMapResumeSourceJourneyTest | 2/2 verts | alignée (pompage des vrais dispatchers) |
| MapCreditsWidthJourneyTest | échec = bug produit B4 (voir ci-dessous) | assertions maintenues |
| RoutePlaceChainJourneyTest | 7/7 verts | alignée (annulation en deux temps de la pose sur carte) |
| RoutePlannerMapContinuityJourneyTest | 2/2 verts | alignée (flux completion + clic périmé toléré, voir note) |
| AtlasActivityJourneyTest | 1/1 vert | alignée (entrée par le panneau avancé réel ; nom attendu dans le bandeau ATLAS du ruban) |

## Bilan

- **12 classes entièrement vertes** : OutdoorFreeRecordedPageJourneyTest (4), OutdoorJournalReviewOwnershipJourneyTest (2), OutdoorMapFirstHostTest (1), OutdoorOutingHost2027Test (1), OutdoorRecordingOpenJourneyTest (3), OutdoorStopRecapJourneyTest (3), NativeMapCreditSourcesJourneyTest (2), NativeMapInterruptedGestureJourneyTest (3), NativeMapResumeSourceJourneyTest (2), RoutePlaceChainJourneyTest (7), RoutePlannerMapContinuityJourneyTest (2), AtlasActivityJourneyTest (1).
- **5 classes conservent des échecs dus à des bugs produit documentés** (aucune assertion affaiblie) : OutdoorRecordingServiceTest (6/8, B1), OutdoorUserJourneyTest (échec au bloc pause, B1), NativeMapCachedStyleJourneyTest (2/4, B2), NativeMapGestureStyleCameraJourneyTest (0/3, B3), MapCreditsWidthJourneyTest (B4).
- Défauts de banc corrigés (jamais exécutés avant) : pompage des vrais dispatchers (`Dispatchers.Default` → `Main.immediate`) que `waitUntil` seul ne vide pas ; livraison du `CameraChangeDispatcher` réel via le looper principal après chaque dispatch ; `fontScale` réel par la configuration de l'application pour les fenêtres `AlertDialog` ; flux de recherche réel (complétion IGN pour la loupe carte, libellés et boutons réels, entrée par le panneau avancé).

## Bugs produit constatés (non corrigés, conformément à la consigne)

### B1 — Un abonnement GPS continu réapparaît après une pause qui a suivi des demandes ponctuelles
- Classes/tests touchés : `OutdoorRecordingServiceTest.realAndroidProviderFeedsServicePauseRemovesItAndStopDuringPauseKeepsOnlyMeasuredDistance` (les deux SDK 34 et 36) et `OutdoorUserJourneyTest.preparedRouteRecordingSurvivesBackgroundRecreationAndRevocationThenPublishesOneMeasuredOuting` (bloc pause, SDK 34).
- Ce qui se passe : après un flux où la « recherche de position actuelle » (`getCurrentLocation`, dite par le `watch` après >15 s sans fix) a été active, la commande PAUSE met bien la phase à `PAUSED`, mais un abonnement **continu** du service (`OutdoorRecordingService.listener`) est de nouveau enregistré auprès du `LocationManager` juste après (`getLocationUpdateListeners(GPS)` contient un listener identique au champ `listener`, champ non nul).
- Ce qui devrait se passer : après `PAUSE`, aucun abonnement GPS continu ne doit rester (le cas sans demande ponctuelle active se comporte correctement : listeners vides, champ nul). Piste : un `restartAcquisition` (watch ou requête ponctuelle arrivant pendant la pause) re-souscrit via le canal `commands` sans vérifier la phase ; `OutdoorRecordingService.subscribe` ne vérifie pas la phase au moment de s'exécuter.
- Reproduction minimale : voir l'historique de la branche (test `diagnosticPauseRemovesListener` retiré après diagnostic) — start, `idleFor` suffisant pour armer une `getCurrentLocation`, PAUSE, puis lecture du champ `listener`.

### B2 — Un remplacement de style reçu en cache pendant que l'hôte reste RESUMED n'est jamais republié
- Classe/test : `NativeMapCachedStyleJourneyTest.instantEquivalentStyleRepopulatesChosenPointAndLabelsWithoutMovingTheActualSdkCamera` et `canceledOldPreparationCannotWriteIntoEquivalentReplacementStyle`.
- Ce qui se passe : la composition re-comporte bien le nouveau style (`admitted` vrai, `NativeMapStyleSession.admits` vrai, instance différente), mais l'effet (`NativeMapStyleEffect`) n'est **jamais réexécuté** pour lui : ni les décorations ni les sources ne sont republiées. Même une relance forcée du premier plan (pause → resume, `generation++`) ne republie rien pour ce style. Diagnostic : la recomposition affiche le nouveau style, aucun passage d'effet ne le voit.
- Ce qui devrait se passer : un style équivalent reçu en cache entre deux frames doit réinstaller son contenu (c'est le contrat écrit dans le KDoc de `NativeMapStyleEffect` : « Reinstall style-local content even if a cached style completed between two Compose frames »).
- Note : ces tests ont été écrits dans le commit b133fade7 avec la mention « nouveaux tests Android écrits, non exécutés » — ce défaut n'a donc probablement jamais été observé. Piste : dans `Host.replace`, `loaded` repasse à `true` avant tout rendu du `false` ; les clés `LaunchedEffect(foreground, NativeMapIdentityKey(style), admitted, …)` devraient relancer l'effet quand l'instance change, mais aucune réexécution n'est observée sous Robolectric ; à distinguer d'un artefact du banc avant correction produit.

### B3 — Une commande caméra vers la recherche précédente est réémise après un geste manuel et écrase le viewport de la personne
- Classe/test : `NativeMapGestureStyleCameraJourneyTest` (les trois tests).
- Ce qui se passe : une recherche programme une `ease` vers Paris (angle 50°). La personne fait un geste manuel (explored, angle 22°) : l'animation SDK est annulée, le geste est reconnu (`gesturing`, `freeCamera`), l'idle manuel publie bien le nouveau centre et le nouvel angle (`target=explored`, `acceptedManual=1`, `perspective.tilt=22`). Ensuite, une nouvelle commande vers **Paris avec l'angle d'avant le geste (50°)** est émise par le renderer et finit par l'emporter : la caméra saute à Paris/50° au lieu de rester sur le viewport manuel. Trace (listeners réels) : `started(geste) → idle(22°, exploré) → started(réémis) → idle(pending=Paris/50°) → … → idle(Paris/50° appliqué)`.
- Ce qui devrait se passer : un geste reconnu doit consommer/retirer la destination programmée en cours ; ni un style reçu en cache, ni la recomposition post-idle ne doivent réarmer la recherche ni l'angle d'avant le geste (c'est le contrat écrit dans `OutdoorCameraTarget` : « A gesture frees the camera before renderer idle feedback is accepted »).
- Piste : la re-émission vient du request non consommé du `recenter` d'origine combiné au `commands.retire()` du listener de geste (la recomposition suivante ré-émet l'ease vers `target`, qui porte encore la destination précédente, avec `perspective.tilt` d'avant le geste au moment de l'émission). Même racine pour l'ease d'un lieu récent demandé PENDANT le geste : elle part avec l'angle d'avant le geste (50°) au lieu de l'angle manuel (22°).
- Note : comme B2, ces tests ont été écrits « non exécutés » (commit b133fade7) ; le défaut n'avait donc probablement jamais été observé.

### B4 — Le libellé de crédits est clippé quand la largeur manque (120 dp, fontScale 1)
- Classe/test : `MapCreditsWidthJourneyTest.fullFontScaleAndNarrowWidthsKeepAllGlyphsAndTheRealCreditAction`.
- Ce qui se passe : à 120 dp, `OutdoorAttribution2027` mesure « © IGN · © OSM » (mesure `softWrap=false, maxLines=1`) et conclut que la ligne tient : branche Row, le libellé reçoit ~60 px. Le rendu réel du `Text` dans ces 60 px dépasse : `lines=1, didOverflowWidth=true, hasVisualOverflow=true` (contraintes mesurées : `maxWidth=60`) — la mention légale est coupée.
- Ce qui devrait se passer : soit la mesure d'intrinsèque détecte le débordement et choisit le repli vertical (Column), soit le libellé passe en multi-lignes sans clipping ; aucun glyphe coupé, à toute largeur et tout fontScale (c'est le contrat du KDoc du composant : « repli vertical quand la largeur manque »).

### Note — Un clic périmé sur la fiche de lieu fermée lève dans la couche Compose (sans effet métier)
- Classe/test : `RoutePlannerMapContinuityJourneyTest.searchedAddressClosedCard…` (banc : action OnClick capturée puis invoquée après fermeture de la fiche).
- Ce qui se passe : invoquer l'action de clic d'un `outdoor-search-place-route` détaché lève `IllegalStateException: Cannot read CompositionLocal because the Modifier node is not currently attached` **avant** d'atteindre le handler métier (`useSearchedPlace`, pourtant gardé par `mapState.admits`). Le banc garde ses assertions métier (aucune étape créée, sélection intacte) et tolère ce lancement.
- Ce qui devrait se passer : rien de fatale — sur un appareil réel, Compose ne livre pas un tap à un nœud disposé, et le handler est de toute façon gardé ; le lancement ne vient que de la couche d'indication du bouton détaché. Non corrigé (comportement interne Compose, aucun effet métier observé).

## Points d'environnement (Windows) — sans changement produit

- `EncryptedOutingPersistence.append` (data-local) force le répertoire via `FileChannel.open(dir, READ)` : légal sous Linux/Android, `AccessDeniedException` sous le JDK Windows. Toute classe utilisant `RecordingTestApplication` (déclarée dans `OutdoorRecordingServiceTest.kt`) ne peut pas écrire le vrai dépôt chiffré sous Windows. Cette application de test utilise désormais un dépôt **en mémoire** local aux tests (même contrat `OutingStore`/`OutingPersistence`, mêmes refus d'écriture synthétiques) ; la CI Linux conserve le dépôt chiffré réel. Vérifié : `OutdoorRecordingAccessJourneyTest` (hors liste, vert) reste vert avec ce dépôt mémoire.
- Robolectric garde dans `getLocationUpdateListeners(GPS)` les demandes ponctuelles `getCurrentLocation` même annulées : les assertions d'abonnement visent désormais l'abonnement continu du service (filtre par réflexion sur le champ `listener`), exactement comme `OutdoorServiceConvergenceTest` (commit 6b86dd7f2 « distinguish continuous GPS owners from one-shot location requests »).
