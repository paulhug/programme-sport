# Contrat d'intégration Atlas P9 — longues traces

Les exemples « MNT … » et « altitude barométrique de l'enregistrement » ne suffisent plus comme preuve d'altitude. Depuis la reprise de #210, seule une phrase `IgnRelief`, `CopernicusDem.source` ou `Terrarium.source` établit le relief. Voir [ATLAS-P9-RUBAN](ATLAS-P9-RUBAN.md).

Destinataire : Codex, pour remplacer dans la convergence #181 le raccord « P9 #176 → Explorer ».
Cette branche part de #179 (`7e2f8c8f`), pas de #176. #176 reste la règle de marche. Elle ne s'applique pas à la course ni au vélo.

Aucun écran n'est modifié ici. Aucun journal n'est écrit. Aucune seconde carte n'est construite.

## Appel

```kotlin
val profile = AtlasSegmentEffort.ofPoints(points, cells, elevationSource)
val activity = AtlasActivity.read(profile, lens)
val follow = AtlasFollow.compare(routePoints, recording, marks, profile.segments, routeKey)
val ghost = AtlasGhost.frame(live, liveMarks, reference, referenceMarks, now)
val chain = AtlasContract.integration(
    routeKey = routeKey,
    geometryLabel = geometryLabel, // nom de route ou de fichier : jamais une preuve d'altitude
    profile = profile,
    activity = activity,
    follow = follow,
    ghost = ghost,
    activityKind = kind,
)
```

`elevationSource` doit être une phrase `IgnRelief.SOURCE_FR`, `CopernicusDem.source` ou `Terrarium.source`. Une phrase libre, « MNT » ou « altitude barométrique de l'enregistrement » n'établit pas l'altitude.
`geometryLabel` peut être `sortie.gpx` ou « trace importée ». `AtlasProvenance.establishes` doit refuser ce libellé. Le passer comme `provenance` de `ofPoints` ignore les altitudes au lieu de les certifier.

`chain.geometryIsElevationProof` est faux.
`chain.writesJournal` est faux.
`chain.terrainKnown` n'est vrai que si le dénivelé est complet et la source d'altitude établie.
`chain.estimatedDurationSeconds` est une estimation, avec `estimatedKind`.
`chain.measuredMovingSeconds` est le temps actif mesuré du suivi, ou null. Il ne remplace pas l'estimation, et l'estimation ne remplace pas une mesure.

## Ce que l'Experience peut lire sans recalculer

| Objet | Usage |
|---|---|
| `AtlasFollow.Report.verdict` | Sens global, comme en #179 |
| `AtlasFollow.Report.passage` | `FOLLOWED`, `PARTIAL`, `REVERSED`, `UNKNOWN`, `INCOMPATIBLE` |
| `AtlasFollow.Report.doubts` | Cause, motif, information encore disponible |
| `AtlasFollow.SegmentUse.passage` | Même vocabulaire par tronçon `route#index#mètre` |
| `AtlasGhost.Frame` | Écart seulement si `kind == TIME_DELTA` et `estimated == false` |
| `AtlasGhost.Scope` | Global, tronçon courant, dernière section comparable, pauses, interruption |
| `AtlasGhost.Scope.futureInvented` | Toujours faux |
| `AtlasActivity.History` | Nombre, dates, similarité, `stableCapacity`, limites |
| `AtlasProvenance.Chain` | Terrain connu / durée estimée / temps mesuré |

Un `TIME_DELTA` de course a été relu par `RunningOpponentEngine`. S'il ne confirme pas, le cadre n'a pas de delta.
Une boucle raccourcie, un sens inverse ou plus de 20 m d'écart d'altitude ne produisent pas d'avance.

## Ce qu'il ne faut pas faire

- Ne pas traiter le nom du GPX, ni `GeoSource.RECEIVED_GEOMETRY`, comme une provenance d'altitude.
- Ne pas afficher `History` comme une VO2max, une puissance ou une heure d'arrivée.
- Ne pas prolonger le fantôme au-delà du dernier point apparié. `interruptionFr` explique l'arrêt.
- Ne pas écrire le journal depuis ce contrat. Le flux canonique reste le seul.
- Ne pas relancer un second routeur ni une seconde carte.

## Plafond et coût

Le moteur accepte 20 000 points. Sur la droite synthétique de `AtlasLongTraceTest` (pas de 8 m, départ 45 °N, 6 °E) :

- 20 000 points : suivi 1 347 ms, index 1 112 Ko.
- Le test historique de 800 points reste sous sa limite de 8 s. Le suivi seul de ces 800 points mesure 56 ms.

`AtlasFollow.LocateMode.EXHAUSTIVE` reste disponible pour comparer une petite trace. Il n'est pas le chemin des longues sorties.
