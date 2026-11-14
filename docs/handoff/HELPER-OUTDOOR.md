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
| … | … | … |

## Bugs produit constatés (non corrigés, conformément à la consigne)

### B2 — Un remplacement de style reçu en cache pendant que l'hôte reste RESUMED n'est jamais republié
- Classe/test : `NativeMapCachedStyleJourneyTest.instantEquivalentStyleRepopulatesChosenPointAndLabelsWithoutMovingTheActualSdkCamera` et `canceledOldPreparationCannotWriteIntoEquivalentReplacementStyle`.
- Ce qui se passe : la composition re-comporte bien le nouveau style (`admitted` vrai, `NativeMapStyleSession.admits` vrai, instance différente), mais l'effet (`NativeMapStyleEffect`) n'est **jamais réexécuté** pour lui : ni les décorations ni les sources ne sont republiées. Même une relance forcée du premier plan (pause → resume, `generation++`) ne republie rien pour ce style. Diagnostic : la recomposition affiche le nouveau style, aucun passage d'effet ne le voit.
- Ce qui devrait se passer : un style équivalent reçu en cache entre deux frames doit réinstaller son contenu (c'est le contrat écrit dans le KDoc de `NativeMapStyleEffect` : « Reinstall style-local content even if a cached style completed between two Compose frames »).
- Note : ces tests ont été écrits dans le commit b133fade7 avec la mention « nouveaux tests Android écrits, non exécutés » — ce défaut n'a donc probablement jamais été observé. Piste : dans `Host.replace`, `loaded` repasse à `true` avant tout rendu du `false` ; les clés `LaunchedEffect(foreground, NativeMapIdentityKey(style), admitted, …)` devraient relancer l'effet quand l'instance change, mais aucune réexécution n'est observée sous Robolectric ; à distinguer d'un artefact du banc avant correction produit.

### B1 — Un abonnement GPS continu réapparaît après une pause qui a suivi des demandes ponctuelles
- Classes/tests touchés : `OutdoorRecordingServiceTest.realAndroidProviderFeedsServicePauseRemovesItAndStopDuringPauseKeepsOnlyMeasuredDistance` (les deux SDK 34 et 36) et `OutdoorUserJourneyTest.preparedRouteRecordingSurvivesBackgroundRecreationAndRevocationThenPublishesOneMeasuredOuting` (bloc pause, SDK 34).
- Ce qui se passe : après un flux où la « recherche de position actuelle » (`getCurrentLocation`, dite par le `watch` après >15 s sans fix) a été active, la commande PAUSE met bien la phase à `PAUSED`, mais un abonnement **continu** du service (`OutdoorRecordingService.listener`) est de nouveau enregistré auprès du `LocationManager` juste après (`getLocationUpdateListeners(GPS)` contient un listener identique au champ `listener`, champ non nul).
- Ce qui devrait se passer : après `PAUSE`, aucun abonnement GPS continu ne doit rester (le cas sans demande ponctuelle active se comporte correctement : listeners vides, champ nul). Piste : un `restartAcquisition` (watch ou requête ponctuelle arrivant pendant la pause) re-souscrit via le canal `commands` sans vérifier la phase ; `OutdoorRecordingService.subscribe` ne vérifie pas la phase au moment de s'exécuter.
- Reproduction minimale : voir l'historique de la branche (test `diagnosticPauseRemovesListener` retiré après diagnostic) — start, `idleFor` suffisant pour armer une `getCurrentLocation`, PAUSE, puis lecture du champ `listener`.

## Points d'environnement (Windows) — sans changement produit

- `EncryptedOutingPersistence.append` (data-local) force le répertoire via `FileChannel.open(dir, READ)` : légal sous Linux/Android, `AccessDeniedException` sous le JDK Windows. Toute classe utilisant `RecordingTestApplication` (déclarée dans `OutdoorRecordingServiceTest.kt`) ne peut pas écrire le vrai dépôt chiffré sous Windows. Cette application de test utilise désormais un dépôt **en mémoire** local aux tests (même contrat `OutingStore`/`OutingPersistence`, mêmes refus d'écriture synthétiques) ; la CI Linux conserve le dépôt chiffré réel. Vérifié : `OutdoorRecordingAccessJourneyTest` (hors liste, vert) reste vert avec ce dépôt mémoire.
- Robolectric garde dans `getLocationUpdateListeners(GPS)` les demandes ponctuelles `getCurrentLocation` même annulées : les assertions d'abonnement visent désormais l'abonnement continu du service (filtre par réflexion sur le champ `listener`), exactement comme `OutdoorServiceConvergenceTest` (commit 6b86dd7f2 « distinguish continuous GPS owners from one-shot location requests »).
