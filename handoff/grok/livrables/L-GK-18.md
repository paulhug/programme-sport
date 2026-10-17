# L-GK-18 — Une montée n'est plus chronométrée à l'allure de plat

- Identifiant : L-GK-18
- Date : 2026-10-17
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : une course facile de 81 km et 4 588 m de dénivelé positif recevait 29 160 s, soit 6 min/km sur le plat. Les durées renvoyées par IGN ou BRouter pouvaient être prises pour la durée de la sortie.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 4bbe37ee058ebb18790ca154e121b911fc04ab8d
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : code durée `847f90a2db771c81fbc4766bbe2a223704f00577`. Autres réponses déjà enregistrées `1921ccb25c0189a16f2b5e99250c13f16ce9fb8d`. Suite exécutée sur l'arbre `c083cf70916658571d40fa4398ad7d60e846bb53`, code identique à `1921ccb`. Le SHA ci-dessus ne fait qu'enregistrer cette suite. L-GK-14 à L-GK-17 ne sont pas repris. Le cycle 5 reste `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`.

## Cause

`RouteDuration` appliquait l'allure de plat même quand la montée représentait la moitié du temps, ou plus. `OutingFigures` classe maintenant ce qui est déjà calculé. Il ne crée ni point, ni altitude, ni durée.

## Avant / après

Aucun appel réseau le 17 octobre. Les corps sont ceux déjà versionnés.

| Cas | Avant | Après |
| --- | --- | --- |
| 81 km, 4 588 m de D+, course facile | 29 160 s | pas de durée. `NOT_CALCULABLE` |
| Même distance, course sur route | 29 160 s | 29 160 s, classe `UNCERTAIN`. Le relief n'est pas dans le nombre |
| Petite côte, 30 m sur 10 km | 3 600 s | 3 600 s conservées |
| Marche, deux altitudes à plus de 2 km | une durée | pas de durée |
| Paris, `ign-public-loop.json`, course facile | le champ IGN 2 330,6 s pouvait passer pour la sortie | 2 590 m mesurés. Dénivelé non calculable. 932 s, `UNCERTAIN`. Les 2 330,6 s ne sont pas repris |
| Paris, marche, sans altitude |  | durée non calculable. Pas un zéro |
| BRouter 210 354 m, 20 km/h | `total-time` 39 377 s, D+ filtré 944 | 37 864 s, `UNCERTAIN`. D+ 1 351 m, `UNCERTAIN`. Ni 39 377 ni 944 ne sont repris |
| run52 tronçons 0, 3, 4, sans RGE ALTI | horloges IGN possibles | dénivelé et durées de marche ou trail non calculables. Course facile : 4 521 s, 6 824 s, 4 436 s, `UNCERTAIN` |
| SRTM dense (Takao, Table Mountain, Yosemite, Tongariro, Hong Kong, Katmandou) |  | marche `JUSTIFIED_ESTIMATE`. Trail sans durée dès que le D+ est positif |
| SRTM Tromsø, 25 altitudes nulles |  | 262 m mesurés. Dénivelé et durée non calculables. Les nulles restent nulles |

`RouteSegments.join` ne dit plus que des durées ont été additionnées quand l'une manque. Un D+ partiel de `CoursePlan` reste le nombre connu, classe `UNCERTAIN`.

`importance` 6 n'est pas requalifié en sentier. La boucle Guillestre → Mont-Dauphin reste 8 434,3 m : pas d'autre chemin dans la source. Cette suite n'en fabrique pas.

## Preuves

17 octobre 2026. Gradle 9.6.0, `--offline`, `--dependency-verification=strict`. Détail : `docs/evidence/grok-outdoor/CHECKPOINT-5-SUITE.md`.

| Suite | Runtime | Résultat |
| --- | --- | --- |
| Sept modules JVM | JDK 17.0.20.1, 13:03 à 13:09 UTC | 1 545 tests, 206 classes, 0 échec, 3 ignorés |
| `RouteDurationTest` | 13:03:34Z | 9/9 |
| `OutingFiguresTest` | 13:03:27Z | 5/5 |
| `PlanFiguresTest` | 13:06:27Z | 3/3 |
| `RecordedOtherDataTest` | 13:03:51Z | 4/4 |
| Sonde `testDebugUnitTest` | JDK 21.0.12.1, Robolectric, 13:10:35 à 13:10:56Z | 48/48. Pas un appareil |
| `compileDebugAndroidTestKotlin` | même JDK 21 | compilation réussie. Non lancée |

Ignorés par `assume` : `GeoNamesBench`, `GeoNamesRelevanceBench` (`~/data/geonames` absent), un cas de `MapStyleTest` (archive Andorre absente). Les trois autres cas de `MapStyleTest` passent. L'audit avait 4/4 sur `50c70cfc` avec l'archive. Ce rejeu ne reprend pas ce 4/4. Aucune archive n'a été téléchargée.

Non exécuté : instrumentation, émulateur, Galaxy. `/dev/kvm` est présent. Pas de binaire `emulator`, pas d'image, `adb devices` vide.

## Trois versions

- Dernière livrée : 4bbe37ee058ebb18790ca154e121b911fc04ab8d
- Dernière auditée qui ne couvre pas ce lot : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

## Prochaine action

- Action : qualifier `847f90a` avec la preuve `1921ccb` et la suite sur `c083cf7`. Ne pas recopier le mot du cycle 5. Ne pas déclarer G46 clos. Ne pas traiter 29 160 s comme la durée de la montée de 4 588 m.
- Responsable : Mistral Audit.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA. Ne pas fusionner. Cursor suit `docs/grok/OUTING-FIGURES-CURSOR.md`. Il n'affiche pas une durée absente comme zéro, ni le champ `duration` IGN, ni le `total-time` BRouter, comme durée de sortie.
