# Réception Outdoor — laboratoire PR #23, #25, #26

Branche produit : `grok/outdoor-reception-pr23-25-26`.
Base : convergence Codex `codex/convergence-android-sport54-experience-20261018` @ `82461af4a587ba1b3bebe72b944c81dd36d7b124` (PR #106).
Cette réception ne modifie pas cette branche, ni le travail de fuseaux de la PR #109, ni la PR #112.

Laboratoire `paulhug/programme-sport-lab`, lots déjà terminés, non déplacés :

- PR #23 préparation de sortie, `e379c81b06930a497d12fdc0135ce8e94c62d17e`
- PR #25 GPX longs, `40a80c39f6ce48f9a46b7b3372a29f3039979408`
- PR #26 causes géographiques, `719ee3f1d755170b657ade10641110e1294f4627`

Le produit a déjà Outdoor G49–G55, la carte hors ligne par sections, le GPS et le journal commun. Ils ne sont pas reconstruits. Il n'y a pas de second routeur, GPS, journal, calculateur d'effort, moteur de guidage ni écran principal.

## Ce qui est raccordé

| Besoin | Où | Ce qui ne change pas |
|---|---|---|
| Causes `GeoCause` / `GeoSource` | `engine-core` `GeoCause.kt` | |
| Durée existante, avec causes | `RouteDuration.decide` | `RouteDuration.apply` : mêmes secondes, mêmes phrases |
| Lecture d'un parcours | `GeoFidelity.route` et `GeoFidelity.tilesRead` | `OutingFigures.assess`, distance déjà portée par `RunningRoute` |
| GPX long sans perte | `LongGpx.exchange` / `readFiles` / `restore` | `GpxImport` (20 000 points, 4 Mo, 1 000 km) et `RouteMath.gpx` pour un petit parcours valide |
| Lieu non inventé | `PlaceGate` (`engine-core`), appelé par `RouteController.search` et `PlaceReception.admit` | `PlaceSearch.group` et ses parseurs. Pas de dépendance `connectors` → `outdoor-follow` |
| Préparation sans fausse garantie | `OutdoorReception.present`, déjà appelé depuis `RoutePlanner` | `OutdoorPreparation.scene` |

### Fichiers GPX longs

L'identité n'est pas dans les objets `Part` en mémoire. Chaque fichier porte, dans `<keywords>` et dans `<desc>` :

`programme-sport-partie=k/n;lot=16hex;suite=P,H,C,...`

- `P` : nouveau tronçon, un `<trkseg>`.
- `C` : suite du tronçon précédent, le premier point recouvre la fin déjà écrite et il est retiré à la relecture. S'il ne coïncide pas, le lot entier est refusé.
- `H` : segment sans géométrie. Il n'y a pas de `<trkseg>` vide. Aucune droite n'est ajoutée.

`read` et `readFiles` n'utilisent que les octets. Un lot incomplet, doublé, étranger ou incohérent rend `null` : `restore` lève une `IllegalArgumentException` et n'assemble rien. Découpage à 20 000 points, recouvrement d'un point, pas de Douglas-Peucker. Un parcours valide de moins de 20 000 points, sans trou, reste sur `RouteMath.gpx` / `prepareRouteExport`.

`LongGpx.plannedRoute` / `restore` produisent un parcours `imported`, `durationEstimateSeconds = null`, avec la phrase déjà connue : les horodatages ne deviennent pas une activité réalisée. Les trous restent des segments vides.

### Préparation et lieux

`RoutePlanner` enveloppe déjà `OutdoorPreparation.scene` avec `OutdoorReception.present`. La lecture passe `GeoFidelity.route(route, plannedRequest si le mode de déplacement correspond, tilesRead)`.

`tilesRead` est vrai seulement si `verifiedPages == pages du manifest > 0`, paquet non périmé, lecture d'intégrité non échouée. `OfflineRouteController.select` obtient ce compte par `OfflineMapStore.verify`, qui relit les pages chiffrées. Ce n'est pas une preuve des tuiles de fond de carte : le commentaire de `verify` le dit déjà. Juste après un téléchargement, `publish` relit chaque page avant de poser le manifeste ; le compte affiché reprend cette taille. Un tracé seul ne met pas `tilesRead` à vrai.

`offlineMapReady == false` ne change un item de préparation que s'il était `READY`. Une ligne « pas de paquet » n'est pas réécrite. Une durée vélo sans relief reste indicative : `OutdoorReception` retire l'action de départ (« partez avant ») et ne présente pas une heure d'arrivée. Les nombres de distance, d'altitude et de durée ne sont pas modifiés.

`RouteController.search` : exception ou absence de réponse → `PlaceGate` `NO_SOURCE`, liste vide. Réponse vide → `NO_HIT`. `RouteService` est l'IGN en ligne ; `offlineIndexPresent` reste faux. Aucune ville n'est inventée.

## Branchement déjà posé (Codex)

Pas de second écran. Fichier `app-ui/.../RoutePlanner.kt` :

- Export : `startExport`. Si `LongGpx.needsParts`, `AppModel.beginLongExport` puis `CreateDocument`, un fichier à la fois, nom `programme-sport-parcours-partie-i-sur-n.gpx`. Sinon le flux historique `prepareRouteExport` + `programme-sport-parcours.gpx`.
- Annulation du sélecteur, ou refus de l'action protégée : `cancelLongExport`. Le texte dit que ce n'est pas un export complet. `exportPreparedRoute(null)` ne doit pas effacer la session avant ce texte.
- Import historique : `OpenDocument` → `importGpx`. Si le fichier est une partie à nous (`isClosedPart`), il passe par `LongGpx.restore`. Une seule partie d'un lot à plusieurs fichiers est refusée, elle n'est pas affichée comme le parcours entier.
- Import long : bouton « Importer les parties d’un GPX long », `OpenMultipleDocuments` → `importLongParts` → `LongGpx.restore`.
- Préparation : `OutdoorReception.present` comme ci-dessus. `RouteController.plannedRequest()` relit la dernière `RouteRequest` réellement publiée.

`AppModel.writeLongPart` écrit `session.bytes[index]` puis `acknowledgeSaved()`. L'échec d'écriture annule la session et dit que l'export n'est pas complet.

## Limites à ne pas franchir en intégrant

- `RouteMath.valid` refuse plus de 20 000 points et tout segment vide. `Journal` (relecture) et `OfflineMapStore.publish` exigent `RouteMath.valid`. Un parcours de 26 220 points, ou avec un trou, peut être affiché via `loadImported`, pas enregistré au journal ni publié comme paquet hors ligne. Ne pas assouplir `valid` pour « faire passer » le GPX long.
- La carte (`mapRouteJson`, `RouteGeoJson`, `NativeMap.drawRoute`) trace chaque segment à part et ignore les segments de taille < 2. Ne pas aplatir les points pour dessiner.
- Pas de nouvelle permission, clé, dépendance Gradle, routeur, GPS, ni écran.
- Les mots visibles déjà posés sont ceux de la réception. Une retouche de copie reste à Claude.

## Qualification

JVM seulement, exécuté sur cette branche. Pas de téléphone, pas d'émulateur, pas de test d'interface Android, pas de stockage réel : aucun SDK Android sur la machine (`ANDROID_HOME` vide, pas de `android.jar`). `:app-ui` et `:connectors` (bibliothèque Android) n'ont pas été compilés. `RoutePlanner`, `AppModel` et `RouteController` sont donc relus, pas exécutés.

- `:engine-core:test` — `LongGpxTest`, `GeoFidelityTest`, `RouteDurationTest`
- `:outdoor-follow:test` — `PlaceReceptionTest` (passe par `PlaceGate`)
- `:experience-2027:test` — `OutdoorReceptionTest`, `OutdoorPreparationTest`

Scénarios JVM : boucle synthétique d'environ 210 km et 26 220 points (deux fichiers, relecture intégrale après « fermeture », une partie seule refusée, lot étranger refusé, mémoire de `Part` ignorée), un seul fichier brut de 26 220 points refusé par `GpxImport`, 64 segments, 64 segments dont certains vides et retrouvés dans l'ordre, segment vide entre deux polylignes, export annulé non décrit comme complet, petit GPX valide qui reste un seul fichier historique et qui n'est pas reconnu comme partie longue, relief lâche, pages non relues, durée vélo qui n'est pas une heure d'arrivée.

Essai physique Galaxy : préparer un itinéraire, exporter chaque partie, fermer l'application, réimporter tous les fichiers, vérifier que le parcours affiché a la même géométrie et que les trous ne sont pas des droites. Une partie en moins doit afficher l'erreur et aucun parcours. Ce passage n'a pas été fait ici.
