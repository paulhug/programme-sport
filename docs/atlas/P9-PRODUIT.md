# Atlas P9 — du moteur au produit

Moteur seulement. Pas d'écran, pas d'APK, pas de journal.
Base vérifiée : #196 `46063160cc0f7c47b788d7c01921cd41164efd87`.
Les lots v1 à v5 ne sont pas repris. Le relais Codex est [ATLAS-P9-RUBAN](../contracts/ATLAS-P9-RUBAN.md).

## Avant

`AtlasRun.Publication` s'arrêtait au choix. L'Explorer de Claude attend un `AtlasReading` (`AtlasRibbon.kt`, UX `9e118f18`) que cette branche ne contient pas : `experience-2027` ne dépend pas de `engine-core`.

Un point loin du tracé relançait `AtlasSpatial.gather` couronne par couronne. Même résultat que le balayage, mais la couronne vide jusqu'à la géométrie dominait le temps.

## Après

`AtlasRibbonFeed.ofPublication` lit la publication, le profil (`AtlasSegmentEffort`), le suivi (`AtlasFollow`) et le fantôme (`AtlasGhost`). Il ne crée pas de point. `reading` reprend les champs de `AtlasReading`.

`completeItinerary` reste faux si la recherche n'est pas terminée et publiée, si un trou de plus de 10 m est noté, ou si un accès est restreint. Une exception du fournisseur laisse `points` vide.

L'index saute au rectangle des cellules réellement occupées quand ce rectangle est plus petit que la couronne à traverser. La distance reste `RouteItinerary.segmentDistance`. Un point à 180 km choisit le même segment que le balayage complet.

## Mesures hôte

Hôte `hds-icwdgdbfc3vx`. Pas un S21+, pas une qualification Galaxy.

| Scénario | Avant | Après |
|---|---|---|
| Fantôme hors chemin, deux droites synthétiques éloignées (`AtlasRibbonFeedTest`) | 164 693 ms (`2026-10-27T18:45:45Z`) | 37 ms (`2026-10-27T18:56:18Z`) |
| Ruban, 20 000 points, 2 000 échantillons, deux lectures | 395 ms puis 350 ms | 519 ms puis 470 ms. Même liste de points, 120 tronçons |
| Localiser les 20 000 sommets (`AtlasLongTraceTest`) | 1 647 ms sur le même hôte, avant le raccourci rectangle | 1 646 ms, index 1 112 Ko, 6 006 cellules |
| Suivre ces 20 000 points | 1 354 ms | 1 483 ms, verdict `SAME_DIRECTION` |
| 400 points, balayage contre index | — | 38 ms contre 12 ms |

Le chemin déjà dans le corridor n'avait pas de problème. Il n'est pas modifié : un point dans le rectangle indexé reprend les couronnes de 80 m. Le temps du ruban à 20 000 points bouge d'une exécution à l'autre et reste sous la seconde, loin du plafond de 15 s du test.

## Tests exécutés

- `AtlasRibbonFeedTest` : 8 tests, 0 échec, 1,293 s.
- `AtlasLongTraceTest` : 12 tests, 0 échec, 4,331 s, `2026-10-27T18:57:16Z`.
- `RouteController` : non exécuté. SDK Android absent.
