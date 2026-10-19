# Réception Outdoor — laboratoire PR #23, #25, #26

Branche produit : `grok/outdoor-reception-pr23-25-26`.
Base : convergence Codex `codex/convergence-android-sport54-experience-20261018` @ `82461af4a587ba1b3bebe72b944c81dd36d7b124` (PR #106).
Cette réception ne modifie pas cette branche, ni le travail de fuseaux de la PR #109.

Laboratoire `paulhug/programme-sport-lab`, lots déjà terminés, non déplacés :

- PR #23 préparation de sortie, `e379c81b06930a497d12fdc0135ce8e94c62d17e`
- PR #25 GPX longs, `40a80c39f6ce48f9a46b7b3372a29f3039979408`
- PR #26 causes géographiques, `719ee3f1d755170b657ade10641110e1294f4627`

Le produit a déjà Outdoor G49–G55, la carte hors ligne par sections, le GPS et le journal commun. Ils ne sont pas reconstruits. Il n'y a pas de second routeur, GPS, journal, calculateur d'effort ou écran principal.

## Ce qui est raccordé

| Besoin | Où | Ce qui ne change pas |
|---|---|---|
| Causes `GeoCause` / `GeoSource` | `engine-core` `GeoCause.kt` | |
| Durée existante, avec causes | `RouteDuration.decide` | `RouteDuration.apply` : mêmes secondes, mêmes phrases |
| Lecture d'un parcours | `GeoFidelity.route` | `OutingFigures.assess`, distance déjà portée par `RunningRoute` |
| GPX long sans perte | `LongGpx.exchange` / `LongGpx.read` | `GpxImport` (20 000 points, 4 Mo, 1 000 km) |
| Lieu non inventé | `outdoor-follow` `PlaceReception.admit` | `PlaceSearch.group` et ses parseurs |
| Préparation sans fausse garantie | `experience-2027` `OutdoorReception.present` | `OutdoorPreparation.scene` |

`LongGpx` reprend le contrat d'`OutdoorFacade.exportLong` : découpage à 20 000 points avec un point de recouvrement, segments vides laissés en trou, lot et index de partie, refus d'assembler un lot incomplet ou mélangé. Aucun Douglas-Peucker. Un GPX relu par `GpxImport` reste `imported`, sans durée, avec la phrase déjà émise : les horodatages ne deviennent pas une activité réalisée.

Une vitesse vélo produit un nombre de secondes et les causes `RELIEF_EXCLUDED` et `ARRIVAL_NOT_RELIABLE`. `deadlineAllowed` est alors faux. Une marche dont le relief reçu est serré (écart d'altitudes ≤ 250 m et corde ≤ 500 m) peut rester une heure limite de départ.

`offlineMapReady` vaut `null` tant que l'appelant ne dit pas si les tuiles demandées ont été lues. `false` avec un tracé non vide ajoute `OFFLINE_MAP_ABSENT`. Le tracé ne prouve pas la carte. `OfflinePreparation` (PR #95) n'est pas modifié.

## Branchement Codex

Ne pas ajouter d'écran. Au moment où l'écran existant construit la préparation, envelopper la scène. Fichier `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt`, appel actuel vers les lignes 522–526 :

```kotlin
val reading = com.programmesport.GeoFidelity.route(
    route = state.selected,
    request = /* la RouteRequest qui a produit ce parcours, pas une vitesse inventée */,
    tilesRead = /* true seulement si les tuiles demandées ont été lues ; null si on ne le sait pas */,
)
val preparation = com.programmesport.experience.outdoor.OutdoorPreparation.scene(
    com.programmesport.experience.outdoor.PrepInputs(
        com.programmesport.experience.outdoor.OutdoorInputs(state.selected, state.segments, offline = coverage),
        profileCalc.value, relief, confidence, java.time.Instant.now(),
    ),
)?.let { com.programmesport.experience.outdoor.OutdoorReception.present(it, reading) }
```

`state.selected` peut être nul : ne pas appeler `GeoFidelity.route` dans ce cas, laisser `preparation` nulle comme aujourd'hui.

Export, lignes 533 et 554, `vm.prepareRouteExport(r)` puis un seul fichier `programme-sport-parcours.gpx`. `AppModel.prepareRouteExport` exige `RouteMath.valid`, qui refuse plus de 20 000 points. Pour un parcours plus long :

```kotlin
val exchange = com.programmesport.LongGpx.exchange(
    com.programmesport.RouteMath.segments(route),
    route.name,
)
// Partager chaque exchange.parts[i].bytes. Ne pas n'en garder qu'une.
// Ne pas rappeler RouteMath.gpx sur le parcours entier : il exige RouteMath.valid.
```

`exchange.rejoined == null` ou `exchange.straightLinesAdded` : ne pas remplacer le parcours affiché. `PlaceReception.admit` avant d'afficher une liste : sans index et sans réponse, la liste est vide et le code est `NO_SOURCE`. Ne pas réutiliser la phrase « recherche limitée à la France » dans ce cas.

## Qualification

Tests JVM exécutés sur cette branche, pas un téléphone ni un émulateur :

- `:engine-core:test` — `LongGpxTest`, `GeoFidelityTest`, `RouteDurationTest`
- `:outdoor-follow:test` — `PlaceReceptionTest`
- `:experience-2027:test` — `OutdoorReceptionTest`, `OutdoorPreparationTest`

Scénarios : boucle synthétique d'environ 210 km et 26 220 points (deux parties, relecture intégrale, pas ~20 km), un seul fichier de 26 220 points refusé par `GpxImport`, 64 segments séparés, segment vide entre deux polylignes, absence de tracé, relief lâche, tuiles non lues, durée vélo qui n'est pas une heure d'arrivée.
