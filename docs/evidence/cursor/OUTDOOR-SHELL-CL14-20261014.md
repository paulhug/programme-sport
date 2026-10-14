# Lot C — coque Outdoor L-CL-14 sur la carte réelle

14 octobre 2026. Dépôt `paulhug/programme-sport`. Branche `cursor/ux-outdoor-shell-bf5f`.
Base Samsung au départ : `b18a3c694b1b43ed028b1bf3b87a976013b79942` (lots A et B admis).
Source Claude : `40d4f8ae` (L-CL-14). Pas de fusion de branche.
Code : `13036f4c14b609eb9124586cb89ae3eb805cf125`.

## Mission

Accueillir la coque à carte dominante sans remplacer la carte MapLibre, les itinéraires, la position, les tuiles, les permissions, le hors ligne ni les fonctions déjà admises par les données du banc.

## Fichiers repris de Claude

- `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorShell2027.kt` — coque, poignée, boutons, modes, résumé, couches.
- `app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorShell2027JourneyTest.kt` et `OutdoorShellDemo.kt` — banc seulement. Le démonstrateur n’est pas appelé par l’écran.
- Huit icônes ajoutées à `SportIcons.kt`.
- `docs/cursor/HANDOFF-CLAUDE-OUTDOOR-SHELL.md`, `docs/evidence/claude-l-cl-14/README.md`.

## Adaptations Android

`RoutePlannerScreen` est l’hôte.

- La carte du slot est `rememberRetainedOutdoorMap` / `NativeRouteMap` : même départ, même tracé, mêmes alternatives, mêmes tuiles, même hors ligne, même position.
- Le panneau s’ouvre à moitié. Le corps reprend le planificateur existant (recherche, départ, fonds, GPX, profil, parcours enregistrés). `Page` ne défile plus à l’intérieur du panneau : un défilement dans un défilement mesurait une hauteur infinie.
- Retour : `MapFab` « Retour vers » le libellé déjà fourni (`returnLabel`), tag `return-from-routes`. Le retour système replie d’abord le panneau.
- « Ma position » sur la carte appelle la même activation que les contrôles déjà présents. Le bandeau de consentement des tuiles reste dans le panneau.
- La marge basse du slot est un `Modifier.padding` de la hauteur du panneau. Ce n’est pas encore `contentPadding` / `fitBounds` de la caméra.
- `pageScroll.animateScrollTo` ne déplace plus la feuille : l’état de défilement du panneau n’est pas exposé. La carte est déjà visible.
- Deux tests ne font plus `performScrollTo` sur `map-gestures`, parce que la carte n’est plus dans la colonne défilante. Le toucher et l’identité de la caméra restent les mêmes assertions.

## Contrats raccordés

N1, pour le retour Outdoor : le libellé dit d’où l’on vient. N2 à N7 ne sont pas redistribués dans cette passe : les réglages rares sont encore dans le panneau, pas dans une feuille de couches branchée sur l’état réel. Aucun mode de routage nouveau. Aucune géométrie synthétique dans le produit.

## Tests exécutés

Java Gradle 21, toolchain Java 17, `ANDROID_HOME=/home/ubuntu/android-sdk`.

Premier passage après le retrait du double défilement :

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.OutdoorShell2027JourneyTest \
  --tests com.programmesport.adaptive.OutdoorDepartureRetentionTest \
  --tests com.programmesport.adaptive.OutdoorMapLocationTest \
  --tests com.programmesport.adaptive.OutdoorOutingHost2027Test
```

17 tests, 2 échecs. Les deux échecs sont `performScrollTo` sur `map-gestures` (`aMapTapRetainsTheDepartureOnThePlanner`, `routeOutingAndStopKeepOneCameraAndStopLocationExplicitly`). Les 15 autres sont verts, dont le départ retenu, le consentement des tuiles et la coque.

Second passage, après avoir retiré ce défilement sur la carte plein écran :

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.OutdoorDepartureRetentionTest.aMapTapRetainsTheDepartureOnThePlanner \
  --tests com.programmesport.adaptive.OutdoorOutingHost2027Test \
  --tests com.programmesport.adaptive.OutdoorShell2027JourneyTest
```

BUILD SUCCESSFUL. `aMapTapRetainsTheDepartureOnThePlanner` 1/0. `OutdoorOutingHost2027Test` 1/0. `OutdoorShell2027JourneyTest` 4/0. Les 15 autres n’ont pas été relancés : le correctif ne touche que ces deux appels de test.

## Tests non exécutés

Le reste des parcours Outdoor (`RouteItineraryJourneyTest`, `RoutePlaceChainJourneyTest`, `NearbyVenueJourneyTest`, `MapLayersTest`, `MapGestureTest`), instrumentation, émulateur, Galaxy. Pas d’APK. Pas de gate complet. La caméra ne reçoit pas encore la marge comme `contentPadding`.

## Diagnostic pour Grok

Aucun défaut nouveau de géométrie ou de routage n’a été reproduit. Le moteur d’itinéraire n’est pas modifié. Le départ confirmé, le toucher sur la carte et l’identité de la caméra entre le plan et la sortie restent ceux déjà admis. La marge du panneau est une inset de la vue, pas un nouveau calcul de tracé.

## État

Lot C qualifié pour cette première coque visible. Admis ensuite sur Samsung par avance rapide du commit de publication. N2 à N7 et le `contentPadding` caméra restent le raccord suivant. Lot D (contrat de séance) est à part. Le moteur géographique n’est pas modifié.

## Prochaine action

Écrire le contrat d’adaptateur entre `SessionSwitch2027` et `SessionOnDemand`, sans admettre le flux et sans nouvelle API imposée à Mistral.
