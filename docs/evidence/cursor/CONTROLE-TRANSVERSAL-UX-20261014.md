# Contrôle transversal après admission des PR #72, #73 et #74

14 octobre 2026. Dépôt `paulhug/programme-sport`.
Branche de contrôle : `cursor/ux-crosscheck-73007779-bf5f`.
Correction Android : `f67d3a48506d0dbefe8cf637bd391b77d48d7907`.

HEAD Samsung vérifié, local et `origin/chatgpt/samsung-health-android-043` : `73007779a08bd36fc58f6dc3dc600aba6ace5150`.
Cette branche en est l’ancêtre direct. Samsung n’est pas avancé par ce contrôle.

Lots déjà admis sur ce HEAD, dans l’ordre :

- PR #72, correctifs visibles CL-19, code `b6767f6a`, publication `a5a76cb7`.
- PR #73, illustrations L-CL-17, code `1064f5ca`, publication `b18a3c69`.
- PR #74, coque Outdoor L-CL-14, code `13036f4c`, publication `4bc6892f`.
- Contrat « Changer ma séance », `73007779`. Le flux n’est pas admis.

## Mission

Vérifier que les trois admissions tiennent ensemble sur le HEAD commun, et transmettre la marge du panneau Outdoor à la caméra si les contrats cartographiques à marge nulle restent les mêmes. Pas d’APK, pas de Release, pas de gate des neuf modules. `SessionOnDemand` et `SessionSwitch2027` restent isolés. L’accueil Santé n’est pas redessiné.

## Ce qui a été contrôlé

Aujourd’hui et navigation. Le bouton « Changer ma séance » (tag `today-change-session`) ouvre la feuille des réglages déjà branchés. La feuille dit : « Réglages d'aujourd'hui. Aucune séance de remplacement n'est proposée. » Aucun Kotlin de production ne référence `SessionOnDemand` ni `SessionSwitch2027`. Les libellés de navigation restent complets (`nav-label-today`, `training`, `assistant`, `health`, `progress`).

Santé. `HealthSyncTest` et `HealthSync2027JourneyTest` gardent la lecture, l’attente et la confirmation. Le journal n’est « fait » que si `confirmedAt` est enregistré. `SyncHubScreen` ne transmet toujours pas `confirmedAt` : l’écran vivant reste « non indiqué ». Ce n’est pas une régression de ces trois lots.

Exercices. Les cinq guides existants passent avant la figure 2027. Le premier lot converti se dessine. Un exercice hors lot, dont les huit écartés, garde son dessin d’origine.

Outdoor. La carte du slot reste `rememberRetainedOutdoorMap` / `NativeRouteMap`. Le départ confirmé, le toucher, le pincement, les couches, la position et le passage plan ↔ sortie tiennent sur ce HEAD. N2 à N7 ne sont pas redistribués.

## Correction

Le checkpoint du lot C disait que la marge basse était un `Modifier.padding` de la hauteur du panneau. Ce padding rétrécissait la vue. Il est retiré de l’hôte.

La coque passe toujours `PaddingValues(bottom = sheetHeight)` au slot. Seule la partie de cette marge qui recouvre réellement le canevas de la carte devient un `MapContentInset` (`coveredMapInset`). Une marge nulle ignore la géométrie et rend un inset nul : focale au centre, taille utile égale aux pixels, même formule de cadrage, même toucher, même boîte hors ligne.

- Le planificateur transmet cette marge avec `compact = false`. La sortie et le test de durabilité transmettent `PaddingValues(0.dp)`.
- Après le premier cadrage, un changement de hauteur de panneau déplace la focale et ne relance pas le zoom. Le contrat de zoom plan ↔ sortie reste celui de `OutdoorOutingHost2027Test`.
- MapLibre 13.6.1 ne reçoit `CameraUpdateFactory.paddingTo` que si l’inset n’est pas nul, ou pour l’effacer après en avoir appliqué un. L’`easeCamera` existant ne porte pas de padding. Ce chemin compile. Robolectric ne l’exécute pas (`nativeMapSupported` faux).
- La taille des tuiles raster n’est pas modifiée. `MapLayersTest` reste vert, dont la taille 85 à densité 3.

`NativePlatformDurabilityTest` suit la nouvelle signature de `rememberRetainedOutdoorMap`. La première compilation androidTest échouait sur `dp` non importé. L’import `androidx.compose.ui.unit.dp` la fait passer. Cette instrumentation n’a pas été lancée.

## Tests exécutés

Java Gradle 21, toolchain Java 17, `ANDROID_HOME=/home/ubuntu/android-sdk`, `--no-daemon`.

Une première commande `:experience-2027:test` a visé les mauvais paquets (`com.programmesport.experience.HealthSyncTest` et voisins). Gradle a répondu « No tests found » en 6 s. Aucun test n’a tourné. Ce n’est pas un échec produit. La commande ci-dessous est celle qui a exécuté les classes.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :app-ui:testDebugUnitTest \
  --tests com.programmesport.adaptive.MapCameraInsetTest \
  --tests com.programmesport.adaptive.NavigationLabels2027Test \
  --tests com.programmesport.adaptive.HealthSync2027JourneyTest \
  --tests com.programmesport.adaptive.V2InteractionsTest \
  --tests com.programmesport.adaptive.SketchFigure2027JourneyTest \
  --tests com.programmesport.adaptive.GuideThumbnailAndroidTest \
  --tests com.programmesport.adaptive.OutdoorShell2027JourneyTest \
  --tests com.programmesport.adaptive.OutdoorDepartureRetentionTest \
  --tests com.programmesport.adaptive.OutdoorMapLocationTest \
  --tests com.programmesport.adaptive.OutdoorOutingHost2027Test \
  --tests com.programmesport.adaptive.MapLayersTest \
  --tests com.programmesport.adaptive.MapGestureTest
```

BUILD SUCCESSFUL en 1 min 42 s. 40 tests, 0 échec, 0 erreur, 0 ignoré.

| Classe | Tests |
| --- | ---: |
| MapCameraInsetTest | 5 |
| NavigationLabels2027Test | 1 |
| HealthSync2027JourneyTest | 5 |
| V2InteractionsTest | 2 |
| SketchFigure2027JourneyTest | 3 |
| GuideThumbnailAndroidTest | 1 |
| OutdoorShell2027JourneyTest | 4 |
| OutdoorDepartureRetentionTest | 4 |
| OutdoorMapLocationTest | 8 |
| OutdoorOutingHost2027Test | 1 |
| MapLayersTest | 5 |
| MapGestureTest | 1 |

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :experience-2027:test \
  --tests com.programmesport.experience.health.HealthSyncTest \
  --tests com.programmesport.experience.today.TodayInteractionTest \
  --tests com.programmesport.experience.today.TodayComposerTest
```

BUILD SUCCESSFUL en 7 s. `HealthSyncTest` 11/0, `TodayInteractionTest` 7/0, `TodayComposerTest` 12/0.

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :exercise-visual-2027:test \
  --tests com.programmesport.visual.SketchRig2027Test \
  --tests com.programmesport.visual.GuideThumbnailsTest
```

BUILD SUCCESSFUL en 7 s. `SketchRig2027Test` 5/0, `GuideThumbnailsTest` 2/0.

Compilation seule, sans exécution :

```sh
./gradlew --no-daemon --console=plain \
  -Dorg.gradle.java.installations.paths=/home/ubuntu/jdk-17 \
  :app-ui:compileDebugAndroidTestKotlin
```

BUILD SUCCESSFUL en 16 s après l’import `dp`. La passe précédente, avant cet import, échouait sur `NativePlatformDurabilityTest` lignes 422 et 423.

Total exécuté sur ce HEAD commun et sur la correction : 77 tests, 0 échec.

## Tests non exécutés

`RouteItineraryJourneyTest`, `RoutePlaceChainJourneyTest`, `NearbyVenueJourneyTest`, le reste des modules, l’instrumentation, l’émulateur, le Galaxy. Pas d’APK. Pas de Release. Pas de gate complet. Le chemin MapLibre `paddingTo` n’est pas couvert par Robolectric.

## Limites

Le premier cadrage peut encore se faire avant que le recouvrement du panneau soit connu. Ensuite, la marge ne change plus le zoom : elle déplace la focale. Le centre reste dans la zone visible. Les bords d’un long tracé peuvent rester sous le panneau. Un second cadrage automatique a été écarté : il casserait le zoom conservé entre le plan et la sortie.

Sur un appareil, `paddingTo` pourrait interagir avec l’écouteur de caméra au repos. Ce n’est pas observé ici. Ce n’est pas un défaut du moteur géographique.

Aucune incompatibilité Android reproductible des trois admissions, en dehors de cette marge et de l’import `dp` du test instrumenté, n’est sortie de ces 77 tests.

## Hors périmètre, non repris

- Sport Lab 44 et les plafonds de `SessionOnDemand` : mission de Work. Le moteur n’est pas branché.
- Photographie et diagnostic de l’accueil Santé : mission de Claude. L’accueil n’est pas refondu.
- N2 à N7, géométrie et routage : aucun défaut nouveau reproduit. Rien n’est renvoyé à Grok au-delà de la limite caméra ci-dessus.
- `SyncHubScreen` sans `confirmedAt` : déjà connu, inchangé.

## État

Les trois lots UX tiennent ensemble sur `73007779` au regard des tests ciblés JVM et Robolectric. La correction de marge est `f67d3a48`, qualifiée par les mêmes tests et par la compilation androidTest. Elle n’est pas encore sur Samsung. Ce n’est pas une validation Galaxy.

## Prochaine action

Relire cette PR. L’avance rapide sur Samsung ne se fait qu’après cette relecture. Le branchement de « Changer ma séance » attend le verdict de qualification du moteur.
