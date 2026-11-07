# L-GK-13 — Recherche, placement, étape de parcours

- Identifiant : L-GK-13
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : un plan d'eau était confirmable comme position précise, et rien n'empêchait d'utiliser le centre de la carte ou un résultat seulement choisi comme étape.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 2e4f60edff0f950d26ded804cb05a2b41eb4dd26
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : code `e1ab2accc566605290271c686446b7a14a5996b5`, nommé par le SHA ci-dessus. L-GK-12 reste `05a4076878de90fd593db8544e9dbc719cba5302`, non repris. L-GK-11 reste `715d2cc1edf459b238c733d576a7c454c16447c6`, non repris. Verdict du cycle 5 seulement sur `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`. Contrat : `docs/grok/PLACE-TO-ROUTE.md`.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/PlaceSearch.kt | lac, étang, cours d'eau : précision `AREA` |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/GeoNamesIndex.kt | hydrographie étendue `AREA` ; source, puits, cascade restent ponctuels |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/OsmGeocoding.kt | `natural=water`, baie, `waterway` : `AREA` ; une source reste ponctuelle |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/WorldPlaceSearch.kt | saisie vide sans appel fournisseur ; homonymes de communes signalés, aucune ligne retenue |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/PlacementFlow.kt | la confirmation porte sa précision |
| osm-topology-lab/src/main/kotlin/com/programmesport/place/PlaceRoutePoint.kt | seule porte vers une `RouteWaypoint` |
| osm-topology-lab/src/main/kotlin/com/programmesport/outdoor/OutdoorFacade.kt | `placeAsWaypoint`, contrat v9 |
| osm-topology-lab/src/test/kotlin/com/programmesport/place/PlaceChainTest.kt | scénarios de la chaîne |
| docs/grok/PLACE-TO-ROUTE.md | raccord Cursor |
| docs/grok/MESSAGES-CLAUDE.md | `PLACE_EMPTY_QUERY`, `PLACE_HOMONYM_COMMUNES` |
| HANDOFF.md | reprise |

Aucun de ces fichiers n'est recopié ici. `RouteWaypoint` n'a pas de champ ajouté : la provenance reste à côté de l'étape. Aucun écran.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| PlaceChainTest | oui | oui, par Grok, le 12 octobre 2026, JDK 21.0.12.1, 17:29 UTC | 7/7, 0 échec. Fixture GeoNames 3 211 lieux : moyenne 1,82 ms/requête (20 × 8) |
| PlaceSearchTest | modifié | oui, même passe | 7/7, 0 échec |
| WorldPlaceSearchTest | non, non-régression | oui | 6/6, 0 échec |
| PlaceSearchAdversarialTest | non | oui | 9/9, 0 échec |
| GeoNamesIndexTest | non | oui | 8/8, 0 échec. 3 211 lieux, 11 707 clés, 506 957 octets |
| OsmGeocodingTest | non | oui | 7/7, 0 échec |
| OsmAddressPackTest | non | oui | 4/4, 0 échec |
| MessagesContractTest | non, textes ajoutés au contrat | oui | 3/3, 0 échec |
| CrossEngineChainTest | modifié | oui | 2/2, 0 échec. Le lac n'est plus confirmé sans aiguille |
| MapLibreDataTest | non | oui | 2/2, 0 échec |
| OutdoorFacadeContractTest | version | oui | 7/7, 0 échec |
| compileDebugUnitTestKotlin | assertion de version | oui, compilation seule | réussie. `OutdoorProbeTest` et `RobustTracksProbeTest` non lancés |
| Robolectric, instrumentation, émulateur, Galaxy | non | non | non exécuté |

Niveau : JVM. Pas de Robolectric. Pas d'instrumentation. Pas d'émulateur. Pas de Galaxy.

## Fonctionnalités

- Implémentées : Paris (75056) et Ceillac (05026) restent des communes, y compris Ceillac hors ligne via le pack FR. Leur centre n'est pas une étape. Une aiguille posée à côté du centre le devient, et le centre n'est pas recopié. Genève et Tokyo : la ville étrangère d'abord, pas une commune française exacte. Äbtissinwisch (Allemagne, 72 habitants dans la fixture GeoNames, nom alternatif Äbtissinwisch) est trouvée hors ligne et n'est pas confirmable sans aiguille. Saint-Martin et Springfield : plusieurs communes exactes, sous-titres distincts, code `PLACE_HOMONYM_COMMUNES`, rien n'est sélectionné. Saisie vide ou blanche : aucun appel au transport, aucun lieu proposé. Sans index ni transport : mode `NO_SOURCE`, placement manuel. 東京 et Москва hors ligne, sans commune française exacte. 10 rue de Rivoli : adresse confirmable, le point de l'étape est celui de la fixture, altitude absente, un déplacement de carte ne le remplace pas. Lac d'Annecy et Lac Sainte-Anne : précision `AREA`, confirmation refusée, `confirmable=false`.
- Cas auparavant accepté, désormais refusé : confirmer le point fournisseur d'un lac ou d'un cours d'eau sans placement. Une source, un puits ou une cascade GeoNames, et une source OSM, restent ponctuels.
- Absentes ou partielles : aucune ligne n'est tracée entre les étapes. Le routage n'est pas ce lot. Un index de villes n'est pas un répertoire mondial d'adresses.

## Limites

- Sources des tests, non retéléchargées : IGN Géoplateforme, réponses du 11 octobre 2026, Licence Ouverte 2.0, France seulement. « Saas-Almagell » ne renvoie pas la commune suisse, seulement des lieux français qui ne sont pas un résultat exact. GeoNames CC BY 4.0, dérivation du 11 octobre 2026, 3 211 lieux (pas `cities500` complet). Ceillac est absent de la base mondiale et présent dans le pack FR. Adresses OSM : extrait Monaco déjà en dépôt, ODbL, couverture partielle des numéros.
- `RouteWaypoint` est inchangé. `Inserted.stop` porte `basis` et la précision. Ne pas lire le GeoJSON `role=result` ou `role=provisional` comme départ.
- Consommateurs : `OutdoorFacade.placeAsWaypoint`, `OutdoorFacade.openPlaceSearch`. Pas de fournisseur payant, pas de permission, pas de rendu MapLibre.
- Anomalies ouvertes, hors de ce SHA : rejeu de localisation L-GK-11, antiméridien L-GK-12 non audité, MA4-02 non mesuré. Le mot du cycle 5 ne couvre pas `e1ab2ac` ni `2e4f60e`.

## Trois versions

- Dernière livrée : 2e4f60edff0f950d26ded804cb05a2b41eb4dd26
- Dernière auditée : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

Le mot PRÊT À INTÉGRER du cycle 5 est écrit par l'audit pour `50c70cfc` seulement, sous conditions. Il n'est pas recopié ici.

## Prochaine action

- Action : relire `e1ab2accc566605290271c686446b7a14a5996b5`. N'appeler `placeAsWaypoint` qu'en phase confirmée. Ne pas promouvoir un lac, une commune ou le centre de la carte.
- Responsable : Mistral Audit pour le SHA. Cursor pour le raccord, selon `docs/grok/PLACE-TO-ROUTE.md`.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA. Intégrer `50c70cfc` selon le cycle 5 ne prend pas ce descendant. Ne pas présenter ces tests JVM comme une recherche validée sur téléphone.

## Extrait éventuel

aucun extrait
