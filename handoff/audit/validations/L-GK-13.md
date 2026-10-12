# L-GK-13 — verdict Mistral Audit

- Lot : L-GK-13 (recherche → placement → étape de parcours), lab `grok/outdoor-finalisation-2027`
- SHA contrôlé : `2e4f60edff0f950d26ded804cb05a2b41eb4dd26` (code `e1ab2accc566605290271c686446b7a14a5996b5`)
- Date des contrôles : 12 octobre 2026
- Verdict : **PRÊT À INTÉGRER**

## Tests exécutés par l'audit (banc ciblé place/chaîne, indépendant)

- **82/82 verts** : PlaceChainTest, PlaceSearchTest, WorldPlaceSearchTest, PlaceSearchAdversarialTest, GeoNamesIndexTest, OsmGeocodingTest, OsmAddressPackTest, MessagesContractTest, CrossEngineChainTest, MapLibreDataTest, OutdoorFacadeContractTest — exécution indépendante confirmant l'annonce de Grok (7/7, 7/7, 6/6, 9/9, 8/8, 7/7, 4/4, 3/3, 2/2, 2/2, 7/7).

## Comportements clés vérifiés au code

- **Un plan d'eau (lac/étang/cours d'eau) = précision `AREA`, `confirmable=false`** : `PlaceSearch.kt` (hydrographie → AREA), `PlacementFlow.kt` (la confirmation porte sa précision), `PlaceRoutePoint.kt` (`c.precision !in {ADDRESS, FEATURE}` refuse l'étape sans placement). Le cas auparavant accepté (confirmer le point fournisseur d'un lac sans aiguille) est **désormais refusé**.
- **Aucune étape depuis le centre de carte ou un simple résultat choisi** : seule `PlaceRoutePoint` crée une `RouteWaypoint` ; `RouteWaypoint` n'a pas de champ ajouté (provenance à côté de l'étape).
- **Saisie vide** : aucun appel fournisseur (`WorldPlaceSearch.kt`) ; **homonymes de communes** : signalés, aucune ligne retenue ; source/puits/cascade restent ponctuels.
- `OutdoorFacade.placeAsWaypoint` : contrat v9 (compilation de version vérifiée).

## Conditions d'intégration

JVM uniquement (Robolectric/instrumentés non exécutés — `compileDebugUnitTestKotlin` réussi par Grok, `OutdoorProbeTest` non relancé, à Cursor). La référence lab Outdoor pour adoption devient **`2e4f60e`** (descendant de `05a4076` qualifié L-GK-12 ; L-GK-11/12 inchangés).

*Rapport : dépôt éditorial `mistral-audit/registre-2027`, cycle 9.*
