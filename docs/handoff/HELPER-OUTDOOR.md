# Handoff helper — tests Outdoor (helper/outdoor-tests)

Branche : `helper/outdoor-tests`, base `claude/sharp-knuth-ox64hf@36b07d50c00e6859c956bd03424de26d207e28e8`.
Objectif : aligner les classes de test listées sur l'interface Outdoor refaite, sans affaiblir.

## État

| Classe | État | Notes |
| --- | --- | --- |
| OutdoorRecordingServiceTest | 6/8 verts, 2 échecs = bug produit (voir ci-dessous) | alignée |
| … | … | … |

## Bugs produit constatés (non corrigés, conformément à la consigne)

### B1 — Un abonnement GPS continu réapparaît après une pause qui a suivi des demandes ponctuelles
- Classe/test : `OutdoorRecordingServiceTest.realAndroidProviderFeedsServicePauseRemovesItAndStopDuringPauseKeepsOnlyMeasuredDistance` (les deux SDK 34 et 36).
- Ce qui se passe : après un flux où la « recherche de position actuelle » (`getCurrentLocation`, dite par le `watch` après >15 s sans fix) a été active, la commande PAUSE met bien la phase à `PAUSED`, mais un abonnement **continu** du service (`OutdoorRecordingService.listener`) est de nouveau enregistré auprès du `LocationManager` juste après (`getLocationUpdateListeners(GPS)` contient un listener identique au champ `listener`, champ non nul).
- Ce qui devrait se passer : après `PAUSE`, aucun abonnement GPS continu ne doit rester (le cas sans demande ponctuelle active se comporte correctement : listeners vides, champ nul). Piste : un `restartAcquisition` (watch ou requête ponctuelle arrivant pendant la pause) re-souscrit via le canal `commands` sans vérifier la phase ; `OutdoorRecordingService.subscribe` ne vérifie pas la phase au moment de s'exécuter.
- Reproduction minimale : voir l'historique de la branche (test `diagnosticPauseRemovesListener` retiré après diagnostic) — start, `idleFor` suffisant pour armer une `getCurrentLocation`, PAUSE, puis lecture du champ `listener`.

## Points d'environnement (Windows) — sans changement produit

- `EncryptedOutingPersistence.append` (data-local) force le répertoire via `FileChannel.open(dir, READ)` : légal sous Linux/Android, `AccessDeniedException` sous le JDK Windows. Toute classe utilisant `RecordingTestApplication` (déclarée dans `OutdoorRecordingServiceTest.kt`) ne peut pas écrire le vrai dépôt chiffré sous Windows. Cette application de test utilise désormais un dépôt **en mémoire** local aux tests (même contrat `OutingStore`/`OutingPersistence`, mêmes refus d'écriture synthétiques) ; la CI Linux conserve le dépôt chiffré réel. Vérifié : `OutdoorRecordingAccessJourneyTest` (hors liste, vert) reste vert avec ce dépôt mémoire.
- Robolectric garde dans `getLocationUpdateListeners(GPS)` les demandes ponctuelles `getCurrentLocation` même annulées : les assertions d'abonnement visent désormais l'abonnement continu du service (filtre par réflexion sur le champ `listener`), exactement comme `OutdoorServiceConvergenceTest` (commit 6b86dd7f2 « distinguish continuous GPS owners from one-shot location requests »).
