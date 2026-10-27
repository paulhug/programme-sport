# Atlas P9 — du moteur au produit

Moteur seulement. Pas d'écran, pas d'APK, pas de journal.
Base vérifiée : #196 `46063160cc0f7c47b788d7c01921cd41164efd87`.
Les lots v1 à v5 ne sont pas repris. Le relais Codex est [ATLAS-P9-RUBAN](../contracts/ATLAS-P9-RUBAN.md).

## Avant

`AtlasRun.Publication` s'arrêtait au choix. L'Explorer de Claude attend un `AtlasReading` (`AtlasRibbon.kt`, UX `9e118f18`) que cette branche ne contient pas : `experience-2027` ne dépend pas de `engine-core`.

Un point loin du tracé relançait `AtlasSpatial.gather` couronne par couronne. Même résultat que le balayage, mais la couronne vide jusqu'à la géométrie dominait le temps.

## Après #210

`AtlasRibbonFeed.ofPublication` lit la publication, le profil (`AtlasSegmentEffort`), le suivi (`AtlasFollow`) et le fantôme (`AtlasGhost`). Il ne crée pas de point. `reading` reprend les champs de `AtlasReading`.

L'index saute au rectangle des cellules réellement occupées quand ce rectangle est plus petit que la couronne à traverser. La distance reste `RouteItinerary.segmentDistance`.

Hôte `hds-icwdgdbfc3vx`, pas un Galaxy.

| Scénario | Avant | Après #210 |
|---|---|---|
| Fantôme hors chemin | 164 693 ms | 37 ms |
| Ruban, 20 000 points, deux lectures | 395 ms puis 350 ms | 519 ms puis 470 ms |
| Localiser 20 000 sommets | 1 647 ms | 1 646 ms |
| Suivre 20 000 points | 1 354 ms | 1 483 ms, `SAME_DIRECTION` |

## Reprise après #210

HEAD de départ : `8cf6f7070ba972da09eeb1cc257e69c4a34c775e`. La revue Work refusait deux choses : une phrase libre comptée comme altitude, et le repli sur le premier itinéraire quand `selectedId` manque.

`AtlasProvenance.establishes` ne reconnaît plus que `IgnRelief.SOURCE_FR`, `CopernicusDem.source` et `Terrarium.source`. La note exacte de `RouteService.withElevation` devient la phrase IGN. « Relief synthétique de test. Pas une source IGN. » ne donne plus de pente.

`AtlasRibbonFeed.selection` vaut `CHOSEN`, `PREVIEW` ou `NONE`. Un aperçu ou un choix absent n'a pas `completeItinerary`. L'index de #210 n'est pas retouché.

Hôte `hds-lwgxu64er4h1`, `2026-10-27T19:39:10Z`. Pas un Galaxy.

| Scénario | Mesure |
|---|---|
| Fantôme hors chemin | 36 ms |
| Ruban 20 000 points | 369 ms puis 358 ms |
| Localiser / suivre 20 000 points | 1 355 ms / 1 685 ms, `SAME_DIRECTION` |

Le léger écart des 20 000 points entre hôtes reste sous la seconde pour le ruban et sous 2 s pour le suivi. Ce n'est pas un problème à optimiser.

Tests de cette reprise : provenance 3, ruban 10, effort 10, choix 20, bout en bout 18, longue trace 12, terrain 17. Tous à 0 échec. `RouteController` non compilé.
