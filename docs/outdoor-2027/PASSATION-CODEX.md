# Passation Codex : N5, N6, N9

Codex reste responsable de l'intégration finale et de PHANTOM-02. Cette branche ne doit pas être fusionnée automatiquement. Base de réception : `codex/beta-convergence-20261019`. PR brouillon #145. La branche a fusionné `d02e6d0b` (documents seulement) dans `638b46c6`, après le gate de `6ed4a315`.

## Ordre de réception

1. Module `experience-2027`, paquet `com.programmesport.experience.outdoor` : `Expedition2027`, `Terrain2027`, `AdventureBook2027`, `OutdoorUniverseStore`, test JVM `OutdoorUniverse2027Test`. Aucun écran. Aucune activité publiée.
2. `SportApplication.outdoorUniverse` dans `AppModel.kt`. Dossier `outdoor-universe`. Ne pas réutiliser le dossier des enregistrements : `OutingStore.ids()` casserait au décodage d'un document d'expédition.
3. `OutdoorUniverse2027.kt` et `OutdoorPhotoIntake.kt`. L'hôte est interne au module `app-ui`.
4. En dernier, le raccord `RoutePlanner.kt`. C'est le point de conflit probable avec PHANTOM-02.

## Fichiers touchés

- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/Expedition2027.kt`
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/Terrain2027.kt`
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/AdventureBook2027.kt`
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OutdoorUniverseStore.kt`
- `experience-2027/src/test/kotlin/com/programmesport/experience/outdoor/OutdoorUniverse2027Test.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorUniverse2027.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/OutdoorPhotoIntake.kt`
- `app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt` (un `lazy`)
- `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt` (bouton `outdoor-universe-open`, overlay `if (universeOpen)`)
- `app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorUniverseJourneyTest.kt`

Aucune dépendance Gradle. Métadonnées de vérification inchangées. Aucun manifeste de permission.

## Raccords à réutiliser, pas à recopier

- Parcours : `RunningRoute.id`. L'expédition stocke l'identifiant. `Terrain2027` et le carnet de route relisent la géométrie vivante.
- Journal : activités déjà dans l'instantané du planificateur. `AdventureBook2027.isOutdoor` reconnaît `outdoor-`, `outdoor:` et `OutdoorJournal.SOURCE`.
- Trace : `traceChoices` et `traceLines` lisent `OutingStore` sans appeler `recordingRuntime.refresh()` et sans copier l'altitude GPS dans le relief.
- Hors ligne : `OfflineRouteController.select`, feuille et ancre déjà présentes. `OfflineHint.CURRENT` seulement si `manifest.route.id` est celui de la journée et si `coverage2027()` le dit.
- Courbes : `contoursFrom` ne garde que `OfflineMapLayer.CONTOURS` avec `altitudeM` et un chemin d'au moins deux points, dans le viewport déjà ouvert.
- Durée : la provenance reste la note du parcours (`Durée indicative`, repère d'allure ou de vitesse) plus `durationEstimateSeconds`. Rien n'est inventé pour une journée.
- Sauvegarde d'une trace GPS : rester sur `OutdoorTraceBackup`. L'archive d'univers (`programme-sport/outdoor-universe`, version 1) n'embarque pas ces traces.
- N2, plus tard : un adversaire fantôme peut prendre les mêmes `routeId`. Il ne doit pas lire les notes d'expédition comme une géométrie.
- N5 lit le journal, il n'écrit pas une séance. N9 retrouve l'activité par son identifiant canonique.

## Conflit PHANTOM-02

Au fast-forward puis à la fusion jusqu'à `d02e6d0b`, Codex n'avait pas modifié `RoutePlanner.kt` ni `AppModel.kt`. Le risque reste ouvert : continuité de séance et carte hors ligne passent par ce fichier.

Conserver le bouton et l'overlay tels quels, ou les reposer au même endroit après les edits Codex :

- état `universeOpen` à côté de `savedOffset` ;
- bouton en tête de `PlannerBody` ;
- hôte dans la `Box` de la carte, après `OutdoorSearchOverlay2027`.

Ne pas déplacer la préparation hors ligne dans un second contrôleur. Ne pas charger l'univers dans le dossier `outdoor-recordings`.

`NativeFunctionalConvergenceTest` et les goldens métier n'ont pas été relus pour ce bouton. S'ils figent le texte du planificateur, le libellé « Expéditions et carnet » peut les faire échouer. Le gate Robolectric de cette branche le dira.
