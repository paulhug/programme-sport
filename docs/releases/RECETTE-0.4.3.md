# Recette de la version 0.4.3

## Construction exécutée

Les tâches `:engine-core:test`, `:connectors:testDebugUnitTest`, `:app-ui:testDebugUnitTest`, `:app-ui:assemblePreview` et `:app-ui:lintPreview` ont réussi en 195,88 secondes. Aucun échec, erreur ou test ignoré : **138 tests**, répartis en 90 tests moteur, 16 tests du transport et du contrôleur et 32 tests Android locaux. Android Lint ne signale aucune anomalie.

La variante livrée est `preview`, identifiant `com.programmesport.adaptive.preview`, version 0.4.3, code 7. Le certificat attendu est celui de 0.4.2, vérifié par `tools/package_delivery.py` avant livraison. Ce certificat est différent de celui des anciens APK `debug` ; il ne permet pas de les mettre à jour directement.

Les résultats JUnit, le rapport Lint, le journal de construction et l’empreinte des sources sont conservés dans `docs/evidence`. Les rapports historiques 0.4.1 et 0.4.2 sont archivés dans `docs/releases`.

## Risques réparés et contrôles

| Risque | Test exécuté |
| --- | --- |
| Une tentative interrompue cache une orientation valide ultérieure | `realLongRouteRemainsReachableAfterRejectedAndInterruptedOrientations` |
| Le message d’erreur fragmenté n’est pas reconnu | `fragmentedErrorBodyStillIdentifiesTheWatchdog` |
| La recherche tourne indéfiniment si toutes les orientations échouent | `fiveInterruptedOrientationsFinishWithoutInventingARouteOrRetryingForever` |
| Annuler laisse la relance bloquée derrière l’ancienne connexion | `cancelReleasesTheGateWithoutWaitingForTheOldSocketAndNeverCachesItsResponse` |
| Une requête lente n’a pas de limite globale | `totalRequestDeadlineReportsATimeoutAndLeavesNoPartialCache` |
| Le serveur limite les appels mais le client continue | `rateLimitStillStopsTheWholeSearchInsteadOfTryingFiveTimes` |
| Un affinement échoué supprime la première géométrie ou continue malgré une surcharge | `aRateLimitDuringDistanceRefinementKeepsTheFirstRouteAndStopsFurtherCalls` |
| Une panne d’altitude efface un tracé ou provoque de nouveaux appels | `anElevationOutageKeepsTheMeasuredGeometryAndStopsFurtherCalls` |
| Le résultat partiel reste visible sans moyen de relance | `aPartialProviderOutageExposesRetryAndKeepsTheMeasuredRoute`, `anIncompleteSearchOffersRetryWithoutDiscardingTheAvailableLoop` |

Les contrôles existants sur les séances, minuteurs, corrections, migrations, export/restauration, GPX, allures, navigation et gestes tactiles passent aussi. Le transport est testé avec des connexions contrôlées, y compris une lecture qui ne s’arrête pas immédiatement à `disconnect()` ; aucun appel en ligne n’est intégré aux tests ordinaires.

La capture `16-recherche-incomplete.png` représente le contrôle de recherche relié au vrai contrôleur, avec une réponse enregistrée puis une panne simulée. Elle a été inspectée : message complet, bouton de relance et parcours conservé lisibles. Elle ne représente pas le formulaire Carte complet. Les autres captures sont conservées ; les croquis et le pack sont inchangés.

## Réseau réel

Le nouvel appel de 200 km, cinquième orientation depuis la place de la République à Paris, a reçu HTTP 400 avec `thread-priority-watchdog`, après 15,45 secondes. Résultat conservé dans `evidence/recheck-0.4.3-public-200km/result.json`.

Le test de régression utilise le tracé réel de 210 354 m reçu précédemment. Il vérifie le parcours du calcul jusqu’à cette réponse après trois rejets et une interruption. Il ne démontre ni un nouveau succès réseau ni une disponibilité permanente du service. Les restrictions d’accès restent vérifiées.

## Recette à réaliser sur le téléphone

1. Transférer le JSON depuis l’ancien brouillon si nécessaire, ou mettre à jour l’essai 2 existant sans désinstaller ; contrôler les dernières séances et les préférences.
2. Calculer une boucle, arrêter pendant l’attente, puis relancer. Vérifier que l’application reste réactive et que l’ancienne réponse ne remplace pas la nouvelle.
3. En cas de recherche partielle, consulter et enregistrer le parcours déjà trouvé ; vérifier que la relance est visible.
4. Contrôler le zoom tactile, les fiches et le retour à la séance. Vérifier sur place les accès et la distance réelle d’un itinéraire avant de s’y fier.

Aucun essai sur téléphone physique n’est revendiqué. La V1 complète et une distribution de production ne sont pas déclarées validées.
