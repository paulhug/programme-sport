# L-GK-16 — Suivi sur un parcours qui se recoupe

- Identifiant : L-GK-16
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : après une longue portion hors itinéraire, `alignTrack` élargissait sa fenêtre (3 × la distance parcourue) et pouvait rattacher le retour au mauvais tour, sans `SKIPPED`.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 6c0b0a227ca40b06f7fcc95a29dbe7c665142ffc
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : code `1adc3c2aa96b3f04214f045880395d229e101b98`, nommé par le SHA ci-dessus. L-GK-14 reste `2d44e95` / `5bafb27`. L-GK-15 reste `04011c7` / `5510c2d`. Ils ne sont pas repris. Le cycle 5 reste `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| osm-topology-lab/src/main/kotlin/com/programmesport/track/TrackAlignment.kt | choix du passage, couverture, demi-tour |
| osm-topology-lab/src/test/kotlin/com/programmesport/track/TrackAlignmentTest.kt | cas rouge devenu vert, 210 km |
| osm-topology-lab/src/test/kotlin/com/programmesport/nav/LiveGuidanceTest.kt | preuve que le guidage vivant n'a pas ce défaut |
| docs/grok/TRACK-FOLLOW-CURSOR.md | raccord |
| docs/grok/CONTRACT-WORK-OUTDOOR.md | limite du §9 corrigée. Signature inchangée, version 9 |

## Avant / après

Circuit synthétique, tour 2 513 m, trois tours, détour puis retour au lieu quitté vers 200 m :

- avant `1adc3c2` : rattachement à 5 256 m, 3e tour, sans `SKIPPED` ;
- après : rattachement sur le 1er tour. La fin de la trace observée atteint encore le 3e tour.

Aller-retour, moitié 2 224 m :

- avant : 4 159 m, jambe retour ;
- après : jambe aller.

Demi-tour échantillonné tous les 10 m : aucun `BACKTRACK` avant (chaque pas < 30 m). Après : un `BACKTRACK` une fois 40 m de recul cumulés.

La trace reçue n'est pas réécrite. Aucun point, aucune distance, aucune heure n'est inventé. `times = null` ne produit pas `SIGNAL_GAP`.

## Preuves

JVM, JDK 17.0.20.1, 12 octobre 2026, 19:49 UTC. Gradle `--offline`.

| Test | Résultat |
| --- | --- |
| TrackAlignmentTest | 12/12, 0 échec. 210 km, 8 400 points, 162 ms, couverture 1,000 |
| LiveGuidanceTest | 14/14, 0 échec. 253 km, 36 275 positions, 6,3 µs/position. Code de guidage non modifié |
| DistanceExplainTest | 4/4, 0 échec |
| OutdoorFacadeContractTest | 7/7, 0 échec |
| GeoEdgeQualifTest | 1/1, 0 échec |

Pas de Robolectric, pas d'instrumentation, pas d'émulateur, pas de Galaxy.

## Ce qui n'est pas un second moteur

`LiveGuidance` borne déjà l'avance par la vitesse. Le test de circuit après un long écart y reste sur le tour quitté, sans modification. `CourseFollow` compte des répétitions sur une géométrie unique. Il n'a pas été modifié.

## Limites

Un tour réellement couru pendant une coupure sans point n'est pas reconstitué. S'il n'y a aucun point entre deux rattachements et que les heures reçues sautent d'au moins 60 s, c'est `SIGNAL_GAP`, pas un tour compté. Sans ces heures, c'est `SKIPPED`. `coveredFraction` ne dépasse pas 1. Ce n'est pas une navigation, ni une distance officielle.

## Trois versions

- Dernière livrée : 6c0b0a227ca40b06f7fcc95a29dbe7c665142ffc
- Dernière auditée qui ne couvre pas ce lot : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

## Prochaine action

- Action : qualifier `1adc3c2`. Cursor raccorde selon `docs/grok/TRACK-FOLLOW-CURSOR.md` seulement.
- Responsable : Mistral Audit.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA. Ne pas fusionner. Ne pas modifier la branche Cursor.
