# Contrat Atlas P9 — ruban pour l'Explorer

Destinataire : Codex, branche d'intégration `integration/experience-2027`.
Delta uniquement depuis #196 `46063160cc0f7c47b788d7c01921cd41164efd87`.
Ne pas rejouer #176, #179, #184, #195 ni #196. Le contrat [ATLAS-P9-INTEGRATION](ATLAS-P9-INTEGRATION.md) reste celui des primitives. Celui-ci ajoute le ruban.

Aucun écran Claude n'est modifié. `TerrainRibbon2027` n'est pas réécrit. Pas de seconde carte, pas de clé, pas de fournisseur, pas d'APK. `experience-2027` sur cette branche ne dépend pas de `engine-core` et ne contient pas `AtlasRibbon.kt`.

## Classe à raccorder

`com.programmesport.AtlasRibbonFeed`

```kotlin
val feed = AtlasRibbonFeed.ofPublication(
    publication,          // AtlasRun.Publication déjà produite par AtlasRun.Desk ou RouteController.inquire
    elevationSource,      // phrase de relief, jamais un nom de fichier
    live,                 // RecordingSummary en cours, ou null
    liveMarks,
    previous,             // sortie antérieure réelle, ou null
    previousMarks,
    now,
)
// Variante si la géométrie est déjà choisie :
val one = AtlasRibbonFeed.of(route, elevationSource, publication, live, liveMarks, previous, previousMarks, now)
```

Entrée : une publication ou une `RunningRoute` déjà reçue, une phrase d'altitude, deux enregistrements au plus. Aucun réseau n'est ouvert ici.

Sortie : `AtlasRibbonFeed.Feed`. Le champ `reading` a les mêmes noms que `com.programmesport.experience.outdoor.AtlasReading` (`AtlasRibbon.kt`, UX Claude `9e118f18`). Codex recopie ces champs. Il ne redessine pas le ruban.

| `Feed.reading` | `AtlasReading` |
|---|---|
| `routeNameFr: String` | idem |
| `routeM: Double` | distance mesurée du profil, 0 si la géométrie est illisible |
| `verdict: FollowVerdict` | `SAME_DIRECTION`, `REVERSED`, `NOT_THE_SAME`, `INSUFFICIENT` |
| `followedM`, `reversedM: Double` | mètres prouvés |
| `activeSeconds: Int?` | temps actif du suivi, null si non prouvé |
| `segments: List<RibbonSegment>` | `id`, `fromM`, `toM`, `followedM`, `reversedM`, `activeSeconds`, `gradePercent`, `causesFr` |
| `notesFr: List<String>` | phrases déjà écrites, y compris recherche non terminée |
| `ghost: GhostMark?` | `kind`, `atM`, `deltaSeconds`, `messageFr`, `referenceFr` |

`RibbonSegment.id` vient de `AtlasContract.idOf` (`route#index#mètre`). `gradePercent` est null tant que `AtlasProvenance.establishes` refuse la phrase. `causesFr` sont des mots, pas les noms de `GeoCause`.

## Champs autour du ruban — ne pas les inventer dans l'écran

| Champ | Source | Inconnu |
|---|---|---|
| `points` | la liste reçue, même instance | vide. Aucun point ajouté |
| `searchPhase`, `searchFinished`, `chosenId` | `AtlasRun.Publication` | null / faux si pas de publication |
| `statedDistanceM` | `RunningRoute.distanceM` | null si aucun itinéraire |
| `measuredDistanceM` | `AtlasSegmentEffort` | 0 si profil refusé |
| `estimatedSeconds`, `estimateFormulaFr` | profil, formule de marche | null. Ce n'est pas le temps observé |
| `observedSeconds` | `AtlasFollow` | null sans trace, ou si le temps actif n'est pas prouvé |
| `provenanceFr`, `provenanceEstablished` | `AtlasProvenance.establishes` | pente non affichée |
| `missing` | trous, altitude, trace, accès, recherche | liste vide seulement si rien ne manque |
| `unmatchedSegmentIds` | tronçons avec `followedM` et `reversedM` ≤ 1 m | toute la route s'il n'y a pas de trace |
| `restrictedM` | `RouteNetworkRank.restricted` | 0 |
| `completeItinerary` | voir ci-dessous | **faux** |
| `writesJournal`, `geometryInvented` | constantes | toujours faux |

`completeItinerary` n'est vrai que si la publication est `finished`, en phase `PUBLISHED`, `selectedId` est cet itinéraire, le profil existe, aucun écart de jambe, et `restrictedM == 0`. Une réponse partielle, annulée, remplacée, refusée, incomplète, ou un fournisseur qui lève une exception, ne devient jamais un itinéraire complet.

## Fantôme

`AtlasGhost.frame` n'est appelé que si la sortie en cours et la sortie antérieure existent. `deltaSeconds` n'est recopié que si `kind == TIME_DELTA` et `estimated == false`. Sinon il est null. Sans trace en cours, le genre est `UNMEASURED` et l'écart est null. `referenceFr` est l'id de la sortie fournie, pas un libellé inventé.

## Test qui fixe le contrat

`com.programmesport.AtlasRibbonFeedTest` — 8 tests, 0 échec, hôte `hds-icwdgdbfc3vx`, `2026-10-27T18:56:18Z`.

Le point à 180 km de `AtlasLongTraceTest.indexedLocateMatchesTheExhaustiveReference` compare l'index au balayage complet. Même segment, même distance latérale.

## Fichiers strictement nécessaires

- `engine-core/src/main/kotlin/com/programmesport/AtlasRibbonFeed.kt`
- `engine-core/src/main/kotlin/com/programmesport/AtlasSpatial.kt` — le saut vers le rectangle indexé. Même résultat que le balayage.
- `engine-core/src/test/kotlin/com/programmesport/AtlasRibbonFeedTest.kt`
- `engine-core/src/test/kotlin/com/programmesport/AtlasLongTraceTest.kt` — un point lointain ajouté à l'égalité index / balayage
- ce contrat et `docs/atlas/P9-PRODUIT.md`

`AtlasChoice`, `AtlasRun` et `RouteController` ne sont pas réécrits. `RouteController.inquire` reste celui de #196. Il n'est pas recompilé ici : pas de SDK Android.

## Frontière Codex

Brancher `Feed.reading` dans `TerrainRibbon2027` via le type Claude déjà en place. Ne pas copier ce module dans `experience-2027` sous un second nom. Les notes de recherche sont déjà dans `notesFr`. L'état de recherche (`searchFinished`, `completeItinerary`) sert à ne pas présenter un lot partiel comme un itinéraire fini : l'écran de Claude n'a pas ce booléen, il lit les notes.
