# L-GK-17 — Préférence IGN supportée, sentiers réellement calculés

- Identifiant : L-GK-17
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : les marches et trails vers Guillestre et Ceillac restent trop sur la route. L-GK-14 classait des variantes sans produire un autre tracé, et son `prefer nature=sentier` est refusé par le service.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 73820a5cdb052669fedb4fa4831c632126c580b1
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : code `15d8b15ecab08b74e5a512d438eb3be7996a05d4`, nommé par le SHA ci-dessus. L-GK-14 reste `5bafb27`. L-GK-16 reste `1adc3c2`. Le cycle 5 reste `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`.

## Cause

GetCapabilities `bdtopo-pgr`, lu le 12/10/2026 : la clé `nature` n'accepte que `banned`. `prefer nature=sentier` répond HTTP 400. Aucun itinéraire. `importance=6` accepte `prefer`. La BD TOPO réserve 6 aux tronçons non carrossables. Ce n'est pas une garantie de sentier ni un avis de sécurité.

## Avant / après

Licence Ouverte 2.0. Même moteur, profil piéton, plus court.

| Corridor | Plus court | `prefer importance=6` |
| --- | --- | --- |
| Guillestre → Mont-Dauphin → Guillestre | 8 434,3 m, voirie 2 932,2 m | identique. `banned` de la route à 1 chaussée : « No path found ». Sentier non connecté en alternative |
| Ceillac, aller public | 7 406,4 m, voirie 2 817,8 m, sentier+chemin 3 634,2 m | 7 607,5 m, voirie 1 146,6 m, sentier+chemin 5 589,3 m |
| Guillestre → Ceillac | 12 558,1 m, voirie 11 656,3 m, sentier+chemin 467,0 m | 12 976,8 m, voirie 2 844,3 m, sentier+chemin 8 863,5 m |

Interdire la route à 1 chaussée sur Ceillac donne 24 714 m. Ce détour n'est pas demandé. `substitutes` reste faux. Le vélo BRouter n'est pas modifié. L'extrait OSM du village de Ceillac ne prouve toujours pas un sentier parallèle : boîte trop petite.

## Preuves

JVM, JDK 17.0.20.1, 12 octobre 2026. Gradle `--offline`.

| Test | Résultat |
| --- | --- |
| IgnFootPreferenceTest | 3/3, 21:05 UTC |
| RouteNetworkRankTest | 7/7, 21:05 UTC |
| FootCorridorTest | 3/3, 21:06 UTC |
| RouteMathTest | 10/10, 21:05 UTC |

Fichiers : `osm-topology-lab/src/test/resources/routing/ign-guillestre-ceillac-*.json`, `ign-ceillac-oneway-importance6-2026-10-12.json`. Enquête : `docs/grok/G46-MAP-01-SUITE.md`.

Pas de Galaxy. Pas de second moteur.

## Trois versions

- Dernière livrée : 73820a5cdb052669fedb4fa4831c632126c580b1
- Dernière auditée qui ne couvre pas ce lot : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

## Prochaine action

- Action : qualifier `15d8b15`. Ne pas déclarer G46 clos : la boucle Guillestre n'a pas d'autre chemin dans cette source.
- Responsable : Mistral Audit.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA. Ne pas fusionner. Cursor suit `docs/grok/ROUTE-NETWORK-CURSOR.md` et `docs/grok/G46-MAP-01-SUITE.md`.
