# L-GK-12 — Hors ligne autour de ±180°

- Identifiant : L-GK-12
- Date : 2026-10-12
- Agent : Grok
- Famille : 06 Outdoor
- Fonctionnalité ou anomalie : une emprise hors ligne unique refusait Taveuni ou couvrait un tour du monde dès qu'une arête courte franchissait ±180°.
- Dépôt source : paulhug/programme-sport-lab
- Branche source : grok/outdoor-finalisation-2027
- SHA : 05a4076878de90fd593db8544e9dbc719cba5302
- PR : https://github.com/paulhug/programme-sport-lab/pull/7
- Dépendances : code `070a9a0571ed1d0b30142581f857629d72ff4a9d`, nommé par le SHA ci-dessus. Ancêtre documentaire `715d2cc1edf459b238c733d576a7c454c16447c6` (L-GK-11, non audité). Verdict du cycle 5 seulement sur `50c70cfc9356d6cb0dbfdbf63db278a602cf1721`. Contrat : `docs/grok/OFFLINE-ANTIMERIDIAN.md`.

## Fichiers sources

| Chemin dans la branche source | Rôle |
| --- | --- |
| engine-core/src/main/kotlin/com/programmesport/OfflineMapGeometry.kt | `areas()` ; `area()` refuse une boîte unique fausse |
| engine-core/src/test/kotlin/com/programmesport/OfflineAntimeridianTest.kt | polygones, lignes, points, deux sens, adverses, temps |
| osm-topology-lab/src/main/kotlin/com/programmesport/offline/OfflineCorridor.kt | un `Part` par côté ; l'antiméridien n'est plus non couvrable |
| osm-topology-lab/src/test/kotlin/com/programmesport/offline/OfflineCorridorTest.kt | deux côtés, mise à jour stable, vélo 210 km |
| osm-topology-lab/src/test/kotlin/com/programmesport/world/WorldFixturesTest.kt | chaîne réelle de Taveuni |
| outdoor-android-probe/src/sharedTest/kotlin/com/programmesport/probe/OutdoorProbeTest.kt | assertion alignée. Classe non exécutée |
| docs/grok/CONTRACT-WORK-OUTDOOR.md | §4, une emprise de manifeste |
| docs/grok/OFFLINE-ANTIMERIDIAN.md | raccord Cursor |
| HANDOFF.md | reprise |

Aucun de ces fichiers n'est recopié ici. `MapBounds` n'est pas modifié.

## Tests

| Test | Écrit | Exécuté | Résultat |
| --- | --- | --- | --- |
| OfflineAntimeridianTest | oui | oui, par Grok, le 12 octobre 2026, JDK 21.0.12.1, 16:39 UTC | 10/10, 0 échec. 20 000 points : 52,4 ms, 1 emprise. 400 franchissements : 9,5 ms, 2 emprises |
| OfflineCoverageTest | non, non-régression | oui, même passe | 5/5, 0 échec |
| WorldFixturesTest | modifié | oui, 16:42 UTC | 10/10, 0 échec. Taveuni : 2 emprises, 1,569 km². `area()` lève encore, message contenant « 180 » |
| OfflineCorridorTest | modifié | oui, 16:47 UTC | 2/2, 0 échec. Vélo 210 km inchangé. Antiméridien : aucun non-couvrable, aucune emprise mondiale |
| OfflineCorridorUpdateTest | non | oui, 16:47 UTC | 1/1, 0 échec |
| OutdoorProbeTest | assertion changée | non | compilé (`compileDebugUnitTestKotlin`), non lancé |
| Instrumentation, émulateur, Galaxy | non | non | non exécuté |

Niveau : JVM. Pas de Robolectric. Pas d'instrumentation. Pas d'émulateur. Pas de Galaxy. Pas de tuile téléchargée.

## Fonctionnalités

- Implémentées : un parcours autour de ±180° reçoit plusieurs `MapBounds`, chacun `west < east`, chacun ≤ 500 km². La marge reste 250 m à 5 km, 111 000 m/°, cosinus plancher 0,05. Les sommets du parcours ne bougent pas. Un point de couture à ±180° n'existe que dans le calcul. L'altitude n'est interpolée que si les deux bouts en ont une. Si la marge dépasse −180° ou 180°, une lamelle est ajoutée de l'autre côté. `OfflineCorridor.plan` produit un `Part` par côté pour l'arête qui franchit. `update` ne reprend pas ces paquets s'ils couvrent déjà la marge. `clip` suit le chemin court : une boîte autour de 0° ne reçoit pas le trait de Fidji.
- Cas auparavant rejetés, désormais acceptés par `areas()` : l'extrait OSM de Taveuni (boîte source −179,999 ; −16,800 ; −179,993 ; −16,794), marge 500 m, surface mesurée 1,569 km² en deux emprises ; une arête d'environ 1 km de 179,995° à −179,995°, dans les deux sens. `area()` continue de refuser ces cas. Le message contient « 180 » et n'est plus « zone trop étendue ».
- Absentes ou partielles : un manifeste ne porte toujours qu'une emprise. `OfflineCoverage.check` sur un seul paquet reste partiel ou non couvert des deux côtés. C'est voulu. Pas de téléchargement. R13 et R26 ne sont pas ouverts.

## Limites

- `MapBounds` et `OfflineMapManifest.bounds` sont inchangés. Une seule boîte de −180° à 180° n'est pas une solution : `area()` la refuse, et chaque emprise rendue reste petite.
- Consommateurs : `OutdoorFacade.offlinePlan`, `OutdoorFacade.offlineUpdate`, et le futur stockage Cursor. Ne pas ranger les deux hémisphères dans `bounds`.
- La surface est l'approximation plate déjà utilisée pour le plafond de 500 km². Ce n'est pas une aire géodésique.
- Non-régressions JVM : Greenwich, latitude 78° N, Adak et Longyearbyen dans `WorldFixturesTest`, vélo de 210 km, édition locale du corridor. Géométries invalides et emprise de 6° toujours refusées par « étendue ».
- `uncrossableEdges` reste dans l'API. Il ne signale plus l'antiméridien. Une arête trop longue lève encore « Arête trop longue ».
- Anomalies ouvertes, hors de ce SHA : rejeu de localisation L-GK-11, MA4-02 non mesuré. Le mot du cycle 5 ne couvre pas `070a9a0` ni `05a4076`.

## Trois versions

- Dernière livrée : 05a4076878de90fd593db8544e9dbc719cba5302
- Dernière auditée : 50c70cfc9356d6cb0dbfdbf63db278a602cf1721
- Intégrée : aucune pour ce SHA

## Statut d'audit

non audité

Le mot PRÊT À INTÉGRER du cycle 5 est écrit par l'audit pour `50c70cfc` seulement, sous conditions. Il n'est pas recopié ici.

## Prochaine action

- Action : relire `070a9a0571ed1d0b30142581f857629d72ff4a9d`. Préparer un paquet par `Part.bounds`. Ne pas appeler `area()` seul près de ±180°. Ne pas tracer un segment dont la différence de longitude dépasse 180° en ligne droite.
- Responsable : Mistral Audit pour le SHA. Cursor pour le stockage, selon `docs/grok/OFFLINE-ANTIMERIDIAN.md`.

## Instruction d'intégration

Aucune tant que l'audit n'a pas nommé ce SHA. Intégrer `50c70cfc` selon le cycle 5 ne prend pas ce descendant. Ne pas présenter ces tests JVM comme une carte validée sur téléphone.

## Extrait éventuel

aucun extrait
