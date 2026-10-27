# Contrat Atlas P9 — ruban pour l'Explorer

Destinataire : Codex, PR #209 `codex/integration-experience-190-20261027` @ `e3d49ea0971db9e9f8de5dc5e8057b5a06cca6fb`, base `integration/experience-2027`.
Delta depuis #210 `8cf6f7070ba972da09eeb1cc257e69c4a34c775e`. Ne pas rejouer #196 ni les lots précédents.

Aucun écran Claude n'est modifié. `TerrainRibbon2027` n'est pas réécrit. Pas de seconde carte, pas de clé, pas de fournisseur, pas d'APK. Cette branche ne touche pas les fichiers Android de #209.

## Raccord dans #209

Lire `RouteController.atlasPublication` (déjà rempli par `inquire`). Ne pas ouvrir un second routeur.

```kotlin
val publication = controller.atlasPublication.value ?: return
val feed = AtlasRibbonFeed.ofPublication(
    publication,
    publication.elevationPhrase,
    live, liveMarks, previous, previousMarks, now,
)
```

Recopier `feed.reading` vers `com.programmesport.experience.outdoor.AtlasReading` (UX Claude `9e118f18`, `AtlasRibbon.kt`). Les noms de champs sont les mêmes. Ne pas copier `AtlasRibbonFeed` dans `experience-2027`.

Avant d'afficher le ruban comme l'itinéraire retenu :

| Condition | Affichage |
|---|---|
| `feed.selection == CHOSEN` et `feed.completeItinerary` | itinéraire choisi |
| `feed.selection == PREVIEW` | aperçu seulement. `notesFr` le dit. `chosenId` est null |
| `feed.selection == NONE` | rien n'est tracé. `points` est vide |
| `feed.provenanceEstablished == false` | `gradePercent` est null. Ne pas le remplacer |
| `feed.ghost?.kind != TIME_DELTA` ou `deltaSeconds == null` | pas d'écart de temps |
| `feed.interrupted` ou `feed.refusalFr` non vide | montrer ces phrases, ne pas les compléter |

`followedSegmentIds` : tronçons avec `followedM > 1`. `unmatchedSegmentIds` : ni sens prévu ni sens inverse prouvé. Sans trace GPS, toute la route est non prouvée. Ce n'est pas un échec du fournisseur. `observedSeconds` est le seul temps actif mesuré. `estimatedSeconds` reste une estimation.

## Provenance

`AtlasProvenance.establishes` n'accepte plus une phrase libre. Trois phrases, déjà écrites par le moteur :

- `IgnRelief.SOURCE_FR` (ressource `ign_rge_alti_wld`)
- `CopernicusDem.source(...)`
- `Terrarium.source(...)`

Refusées : nom de fichier, « relief synthétique », « Pas une source IGN », « altitude barométrique de l'enregistrement », « relief IGN », une fixture, un trou, une contradiction. La pente reste inconnue.

`AtlasRun.reliefPhrase` ne transforme plus un sous-texte « relief IGN » en source. Seule la note exacte `IgnRelief.PROFILE_NOTE_FR` (écrite par `RouteService.withElevation` après une réponse IGN) devient `IgnRelief.SOURCE_FR`. La note vélo « pas du relief IGN » ne le devient pas.

Le moteur ne retélécharge pas la tuile. Il reconnaît la phrase du fournisseur. Les exemples « MNT … » et « altitude barométrique » de [ATLAS-P9-INTEGRATION](ATLAS-P9-INTEGRATION.md) ne suffisent plus.

## Sélection

`ofPublication` n'affiche le premier itinéraire comme choix que si `selectedId` est cet id, `finished` et phase `PUBLISHED`. Sinon :

- pas de `selectedId` et des routes reçues : `selection = PREVIEW`, géométrie du premier reçu, les autres ids dans `alternativeIds`
- `selectedId` absent de la liste : `selection = NONE`, `points` vide, aucun autre itinéraire n'est promu

`completeItinerary` exige `selection == CHOSEN`, un profil, aucun écart de jambe, `restrictedM == 0`. Un aperçu n'est jamais complet.

## Classe

`com.programmesport.AtlasRibbonFeed`

```kotlin
val feed = AtlasRibbonFeed.ofPublication(
    publication,
    elevationSource, // ignorée si elle n'est pas une phrase de fournisseur ; la note IGN exacte de la route suffit
    live, liveMarks, previous, previousMarks, now,
)
```

| `Feed.reading` | `AtlasReading` |
|---|---|
| `routeNameFr`, `routeM` | nom reçu, distance mesurée |
| `verdict` | `SAME_DIRECTION`, `REVERSED`, `NOT_THE_SAME`, `INSUFFICIENT` |
| `followedM`, `reversedM`, `activeSeconds` | mètres et temps prouvés |
| `segments` | `id`, `fromM`, `toM`, `followedM`, `reversedM`, `activeSeconds`, `gradePercent`, `causesFr` |
| `notesFr` | y compris aperçu, annulation, refus |
| `ghost` | `kind`, `atM`, `deltaSeconds`, `messageFr`, `referenceFr` |

| Champ | Rôle |
|---|---|
| `selection` | `CHOSEN`, `PREVIEW`, `NONE` |
| `chosenId` | id retenu, null si aperçu ou aucun choix |
| `alternativeIds` | autres ids reçus |
| `points` | même liste que la géométrie reçue |
| `measuredDistanceM` / `statedDistanceM` | mesure du profil / distance annoncée |
| `observedSeconds` | temps actif mesuré, ou null |
| `estimatedSeconds` | estimation, avec `estimateFormulaFr` |
| `provenanceEstablished` | pente affichable seulement si vrai |
| `followedSegmentIds`, `unmatchedSegmentIds` | parcourus / non prouvés |
| `refusalFr`, `interrupted` | refus et interruption déjà produits |
| `restrictedM` | accès restreint |
| `completeItinerary` | faux par défaut |
| `writesJournal`, `geometryInvented` | toujours faux |

## Mesures

Hôte `hds-lwgxu64er4h1`, `2026-10-27T19:39:10Z`. Pas un Galaxy. L'index spatial de #210 n'est pas modifié : aucun nouveau problème sur le corridor.

| Scénario | Mesure |
|---|---|
| Fantôme hors chemin | 36 ms (le gain #210, 164 693 ms → ~37 ms, est conservé) |
| Ruban 20 000 points, deux lectures | 369 ms puis 358 ms, 120 tronçons, même géométrie |
| Localiser 20 000 sommets | 1 355 ms, index 1 112 Ko |
| Suivre 20 000 points | 1 685 ms, `SAME_DIRECTION` |

## Tests

- `AtlasProvenanceTest` : 3, 0 échec
- `AtlasRibbonFeedTest` : 10, 0 échec, 0,918 s
- `AtlasSegmentEffortTest` : 10, 0 échec
- `AtlasChoiceTest` : 20, 0 échec
- `AtlasRunTest` : 18, 0 échec
- `AtlasLongTraceTest` : 12, 0 échec, 4,303 s
- `AtlasTerrainTest` : 17, 0 échec
- `RouteController` : non compilé, SDK Android absent

## Limites

- Reconnaître `IgnRelief.SOURCE_FR` ne rejoue pas l'appel IGN.
- `completeItinerary` ne veut pas dire que la pente est connue.
- Les temps ci-dessus ne qualifient pas un S21+.
- #209 n'est pas modifié par cette branche.
