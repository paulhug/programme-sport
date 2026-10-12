# L-GK-14 — Préférence de réseau, sans géométrie de remplacement

- Identifiant : L-GK-14
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : G46-MAP-01. La préférence `chemin_rural` ne changeait pas le tracé Guillestre. La part « chemin » comptait la route empierrée.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 2d44e957dd381129983f49a839fc357381f6b3ef
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : code `5bafb27f366c2f9781a5a2c29fde27311bb986c1`, nommé par le SHA ci-dessus. L-GK-13 reste `2e4f60edff0f950d26ded804cb05a2b41eb4dd26`. L-GK-12 reste `05a4076878de90fd593db8544e9dbc719cba5302`. Les commits `5510c2d` et `04011c7` sont un autre lot (fidélité de position). Ils ne font pas partie de celui-ci. Verdict du cycle 5 seulement sur `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`. Le mot L-GK-12, s'il est retenu, ne couvre que `05a4076`.

## Distinction

Ce lot classe et demande. Il ne crée pas de tracé alternatif. Guillestre aller-retour reste deux géométries identiques de 8 434,3 m. La nouvelle URL trail n'a pas de corps enregistré : `UNREACHABLE`, pas l'ancien JSON.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| engine-core/src/main/kotlin/com/programmesport/RouteMath.kt | `footConstraints` : prefer sentier et chemin, routes non bannies ; `trailShare` sans route empierrée |
| engine-core/src/main/kotlin/com/programmesport/RouteNetworkRank.kt | ordre de présentation, `substitutes` toujours faux |
| osm-topology-lab/src/main/kotlin/com/programmesport/topology/FootCorridor.kt | témoin de raccord, aucune géométrie à suivre |
| docs/grok/G46-MAP-01-RESEAU.md | avant / après |
| docs/grok/G46-MAP-01-MISTRAL.md | six contrôles |
| docs/grok/ROUTE-NETWORK-CURSOR.md | raccord, pas un problème géographique non résolu |

## Preuves

Déjà écrites dans `docs/grok/G46-MAP-01-MISTRAL.md`. Non recopiées ici.

JVM, JDK 17.0.20.1, 12 octobre 2026, 18:16–18:18 UTC, Gradle `--offline`. 40 tests, 0 échec : `RouteNetworkRankTest` 7/7, `RouteMathTest` 10/10, `RouteTerrainUnknownRecipeTest` 1/1, `TravelModeTest` 9/9, `FootCorridorTest` 3/3, `MultisportPlannerTest` 5/5, `MultisportPropertyTest` 5/5.

Sorties : Ceillac part 0,491 (avant 0,620) ; Guillestre identiques 8 434,3 m ; corridor Ceillac `NO_OTHER_LINK`.

Pas de suite JVM complète, pas de Robolectric, pas d'instrumentation, pas d'émulateur, pas de Galaxy, pas d'appel IGN, BRouter ou OSM pendant cette passe.

## Limites

Pas de sentier parallèle démontré à Guillestre ni dans le village de Ceillac. `prefer` peut être ignoré. Données manquantes, déjà décrites dans l'enquête : corps IGN de la nouvelle URL (`https://data.geopf.fr/navigation/itineraire`, Licence Ouverte 2.0) ; extrait OSM du corridor Guillestre → Mont-Dauphin (API 0.6 `/map`, ODbL). Ne pas les télécharger sans autorisation.

## Trois versions

- Dernière livrée pour ce lot : 2d44e957dd381129983f49a839fc357381f6b3ef
- Dernière auditée qui ne couvre pas ce lot : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

## Prochaine action

- Action : qualifier `5bafb27` sans le prendre pour un nouveau tracé. Cursor suit `docs/grok/ROUTE-NETWORK-CURSOR.md` seulement.
- Responsable : Mistral Audit.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA.
