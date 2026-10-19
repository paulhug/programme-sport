# Compatibilité Outdoor — préparation, pas réception fonctionnelle

HEAD relu via GitHub : grok/outdoor-reception-pr23-25-26 = c2679c898fe0caa3563844973057ae82cf2649ac. Contrat consulté : docs/contracts/OUTDOOR-RECEPTION-20261019.md à ce SHA. Aucun nouveau SHA à ce relevé.

Le delta de onze fichiers ajoute GeoCause, GeoFidelity, LongGpx, PlaceReception et OutdoorReception ; modifie RouteDuration ; apporte cinq classes de tests. Pas de raccord AppModel/RoutePlanner dans ce commit. Les résultats JVM annoncés concernent sa branche, pas #112.

Comparaison au vrai #112 :
- RoutePlanner.kt construit toujours OutdoorPreparation.scene et possède deux actions d’export (onExport et PrepAction.EXPORT_GPX) vers le même AppModel.prepareRouteExport ; il faudra couvrir les deux, sans nouvel écran principal.
- AppModel.kt: prepareRouteExport exige RouteMath.valid, puis un seul pendingRouteExport ; exportPreparedRoute consomme ce pending, exportRoute ouvre un fichier GPX unique. Cela ne peut pas recevoir aveuglément un lot LongGpx multipartie. Grok garde la responsabilité du cycle complet export/import, annulation, lot incomplet et conservation des segments.
- L’import appelle GpxImport avec MAX_BYTES. Ne pas lever ses limites pour faire passer un fichier surdimensionné ; recevoir le protocole multipartie complet.
- La lecture GeoFidelity exige la RouteRequest réellement associée à la géométrie. Ne pas reconstituer une requête à partir de champs de formulaire modifiés depuis le calcul.
- Conserver les métadonnées de départ/fuseau et empreintes de #109, le contrôleur de route, GPS et journal uniques. Ne pas importer AppModel/RoutePlanner de sa base #106 entière.
- Le tracé ne prouve pas les tuiles : offlineMapReady inconnu reste inconnu. Une durée vélo indicative ne devient pas une arrivée garantie.

Réception suivante : nouveau SHA Grok, diff des seuls fichiers nécessaires, preuves du parcours écran et du lot GPX complet, compilation ciblée puis tests indépendants sur notre SHA. Un import planifié ne doit créer aucune Activity ni fait sportif. Ce checkpoint ne prétend pas intégrer #23/#25/#26 dans le parcours utilisateur.
