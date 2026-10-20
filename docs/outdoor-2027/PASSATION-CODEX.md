# Passation Codex : N5, N6, N9

Codex reste responsable de l'intégration finale et de PHANTOM-02. Cette branche ne doit pas être fusionnée automatiquement. Base de réception : `codex/beta-convergence-20261019`, HEAD relu `3011d900`, fusionné dans `1029cdd6` (documents seulement). PR brouillon #145. Kotlin de production : `b74a07ed` (intégration `9db65752`, réception précédente `7a5daa7c`). Campagne des fixtures complémentaires : `eba2b4a6`. Ce document est postérieur à ce SHA. PHANTOM-02 n'est pas stabilisé. Matrice : `docs/outdoor-2027/MATRICE-INTERNATIONALE.md`.

## Ordre de réception

1. Module `experience-2027`, paquet `com.programmesport.experience.outdoor` : `Expedition2027`, `Terrain2027`, `AdventureBook2027`, `OutdoorUniverseStore`, `AltitudeCorridor2027`, `OfflineAltitudeStore`, test JVM `OutdoorUniverse2027Test`. Aucun écran. Aucune activité publiée.
2. `SportApplication.outdoorUniverse` et `offlineAltitude` dans `AppModel.kt`. Dossiers `outdoor-universe` et `offline-altitude`. Ne pas réutiliser le dossier des enregistrements : `OutingStore.ids()` casserait au décodage d'un document d'expédition. Ne pas poser la grille dans le dossier `.omap` : les noms de fichiers y sont stricts.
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
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/AltitudeCorridor2027.kt`
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/OfflineAltitudeStore.kt`
- `engine-core/src/main/kotlin/com/programmesport/RouteMath.kt` (`parseSourcedElevations`, les trous restent nuls)
- `connectors/src/main/kotlin/com/programmesport/RouteService.kt` (`sourcedElevations`, mêmes URL et ressource que le profil)
- `app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineRouteController.kt` (`prepareAltitude` optionnel avant `saveRoute`, pour que les lambdas finales restent l'enregistrement du parcours)
- `app-ui/src/main/kotlin/com/programmesport/adaptive/OfflineMapPanel.kt` (relief ombré toujours absent ; note de grille séparée)
- `app-ui/src/main/kotlin/com/programmesport/adaptive/AppModel.kt` (deux `lazy`, et le branchement d'altitude dans `offlineMaps`)
- `app-ui/src/main/kotlin/com/programmesport/adaptive/RoutePlanner.kt` (bouton `outdoor-universe-open`, overlay `if (universeOpen)`, lecture de grille et de marques, `onShowTrace` vers `openMeasured`, `onShowPlace` vers le point inspecté, lieux du viewport déjà ouvert)
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/AtomicOutdoorDocuments.kt` (secours `xu-s-` puis publication)
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/ImageBounds2027.kt`
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/UsefulPlace2027.kt`
- `experience-2027/src/main/kotlin/com/programmesport/experience/outdoor/GeoSpan2027.kt`
- `app-ui/src/test/kotlin/com/programmesport/adaptive/OutdoorUniverseJourneyTest.kt`

Aucune dépendance Gradle. Métadonnées de vérification inchangées. Aucun manifeste de permission.

## Raccords à réutiliser, pas à recopier

- Parcours : `RunningRoute.id`. L'expédition stocke l'identifiant. `Terrain2027` et le carnet de route relisent la géométrie vivante.
- Journal : activités déjà dans l'instantané du planificateur. `AdventureBook2027.isOutdoor` reconnaît `outdoor-`, `outdoor:` et `OutdoorJournal.SOURCE`.
- Trace : `traceChoices` et `traceLines` lisent `OutingStore` sans appeler `recordingRuntime.refresh()` et sans copier l'altitude GPS dans le relief.
- Hors ligne : `OfflineRouteController.select`, feuille et ancre déjà présentes. `OfflineHint.CURRENT` seulement si `manifest.route.id` est celui de la journée et si `coverage2027()` le dit. Le nombre de portions est `manifest.coverageAreas.size` pour cet identifiant seulement.
- Altitude de zone : `AltitudeCorridor2027.prepare` après publication du paquet. L'échec est une phrase fixe, sans URL. Ne pas réutiliser `parseElevation` pour la grille : un trou y efface tout le profil.
- Courbes : `contoursFrom` ne garde que `OfflineMapLayer.CONTOURS` avec `altitudeM` et un chemin d'au moins deux points, dans le viewport déjà ouvert.
- Durée : la provenance reste la note du parcours (`Durée indicative`, repère d'allure ou de vitesse) plus `durationEstimateSeconds`. Rien n'est inventé pour une journée.
- Sauvegarde d'une trace GPS : rester sur `OutdoorTraceBackup`. L'archive d'univers (`programme-sport/outdoor-universe`, version 1) n'embarque pas ces traces.
- N2, plus tard : un adversaire fantôme peut prendre les mêmes `routeId`. Il ne doit pas lire les notes d'expédition, les photos ni la liste d'équipement. L'archive d'univers ne copie pas ces notes sur le parcours. Le parcours reste référencé par son identifiant canonique.
- N5 lit le journal, il n'écrit pas une séance. N9 retrouve l'activité par son identifiant canonique.

## Conflit PHANTOM-02

À la fusion de `e0702d9d`, Codex n'avait pas modifié `RoutePlanner.kt` ni `AppModel.kt`. Le risque reste ouvert : continuité de séance et carte hors ligne passent par ce fichier. La grille s'accroche au contrôleur déjà construit dans `AppModel.offlineMaps`, paramètre `prepareAltitude` avant la lambda d'enregistrement.

Conserver le bouton et l'overlay tels quels, ou les reposer au même endroit après les edits Codex :

- état `universeOpen` à côté de `savedOffset` ;
- bouton en tête de `PlannerBody` ;
- hôte dans la `Box` de la carte, après `OutdoorSearchOverlay2027`.

Ne pas déplacer la préparation hors ligne dans un second contrôleur. Ne pas charger l'univers dans le dossier `outdoor-recordings`.

`NativeFunctionalConvergenceTest` et les goldens métier n'ont pas été relus pour ce bouton. S'ils figent le texte du planificateur, le libellé « Expéditions et carnet » peut les faire échouer. La suite Robolectric complète n'a pas été relancée sur `769514eb`.

Les boutons de déplacement du relief sont dans `OutdoorUniverse2027.kt` (`ou-pan-left`, `ou-pan-right`, `ou-pan-up`, `ou-pan-down`). La maille dépend d'une clé stable (journée, parcours, grille, courbes), pas de l'instance de liste recréée à chaque composition. `Terrain2027.buildCount` et `projectionCount` comptent les appels pour les tests. Ils ne changent pas le relief.

La fixture `experience-2027/src/test/resources/altitude/ign-rge-alti-corridor-leg0.json` est une réponse réelle du 2026-10-20T14:55:09Z, Licence Ouverte 2.0, ressource `ign_rge_alti_wld`. Le test JVM la rejoue sans réseau.

## Instabilité de la suite Robolectric

Trois invocations complètes de `:app-ui:testDebugUnitTest`, trois échecs uniques différents. Aucun de ces tests n'a été modifié, affaibli ou neutralisé par cette branche. Les durées de méthode ne sont citées que lorsqu'un XML les porte encore.

### 1. Base Codex sans Outdoor

- SHA : `d02e6d0b`, worktree `/tmp/codex-base-d02e6d0b`, sans commit de `grokbot/outdoor-n5-n6-n9-2027`.
- Commande : `:app-ui:testDebugUnitTest`, vérification stricte, un processus.
- Durée : 14 min 44 s. Code de sortie 1.
- Volume : 1 391 tests, 1 échec, 0 erreur, 0 ignoré.
- Échec : `ExerciseIllustration2027JourneyTest.newlyAdmittedDeadliftGuideIsAccessible`, 0,241 s. `AssertionError` : un nœud était présent alors qu'aucun n'était attendu. TestTag `m3d-canvas`. Description d'accessibilité du soulevé de terre en 3D. Appel `admittedGuideIsAccessible` ligne 210, depuis la ligne 217.
- `ExtendedRunningJourneyTest.FortyTwoKmAcceptsClockNotationAndRestoresOneExactActivity` : SDK 34 en 0,31 s, variante non paramétrée en 0,954 s, sans balise d'échec.

### 2. Pointe Outdoor `6ed4a315`

- Commande : `:app-ui:assembleDebug`, `:experience-2027:test`, `:app-ui:testDebugUnitTest`, une invocation.
- Durée de l'invocation : 14 min 46 s. Code de sortie 1.
- Volume Robolectric : 1 394 tests, 1 échec, 0 erreur, 0 ignoré.
- Échec : `ExtendedRunningJourneyTest.FortyTwoKmAcceptsClockNotationAndRestoresOneExactActivity` sur SDK 34. `IllegalArgumentException` : « Le journal a changé. Vérifiez à nouveau le test. » `Repository.startBenchmark`, `LocalStore.kt` ligne 1923, via `ExtendedRunningJourneyTest.seed` ligne 85.
- La durée propre de cette méthode dans cette suite n'a pas été conservée dans un XML. Une relance isolée de la classe, plus tard, a le code 0 en 42 s. Cela ne prouve pas le comportement sous la charge de la suite.
- Le journal de cette suite démarre `newlyAdmittedDeadliftGuideIsAccessible` et `EntityLifecycleJourneyTest` sans en faire l'échec unique.

### 3. Pointe Outdoor `15b91bdb`

- Même commande groupée. Durée 15 min 18 s. Code de sortie 1.
- Volume Robolectric : 1 394 tests, 1 échec, 0 erreur, 0 ignoré.
- Échec : `EntityLifecycleJourneyTest.the running goals screen offers the same lifecycle actions`, 15,235 s, classe 17,511 s, XML 2026-10-20T14:36:10.986Z. Message : l'écran des tests, avec « Mes objectifs de course », toujours faux après 15000 ms. Le dump reste sur Entraînement (PROCHAINE SÉANCE, Prise de repères). Copie `docs/outdoor-2027/preuves/15b91bdb-EntityLifecycleJourneyTest.xml`. Le XML du framework contient un tiret long dans le séparateur de fenêtre.
- FortyTwoKm SDK 34 : 0,272 s, sans échec. Soulevé de terre : 0,238 s, sans échec. Ces deux durées viennent des XML de cette suite, lus avant qu'une campagne filtrée ne les recouvre.

### Ce qui est prouvé

- L'échec unique change d'une suite complète à l'autre, y compris sur un SHA Codex qui ne contient pas Outdoor.
- FortyTwoKm n'est pas un échec reproductible de cette branche : il passe sur `d02e6d0b` et sur `15b91bdb`, et il échoue sur `6ed4a315`.
- Le diff Outdoor ne modifie pas `Repository.startBenchmark`, ni le test FortyTwoKm, ni le test du soulevé de terre, ni `EntityLifecycleJourneyTest`.
- Aucune écriture Outdoor dans le journal sport n'a été trouvée sur ces chemins. `outdoor-universe` et `offline-altitude` sont des `lazy`. FortyTwoKm et l'écran des objectifs n'ouvrent pas le planificateur.

### Ce qui n'est pas prouvé

- Que l'échec soit déterministe.
- Qu'Outdoor ne puisse pas déplacer le temps de la suite sous charge, même sans écrire dans le journal.
- Qu'une quatrième suite complète donnerait un quatrième échec, ou aucun.
- La cause dans `TodayEditorial`, dans Robolectric, ou dans l'ordre des classes. L'hypothèse du commit éditorial entre `current()` et `startBenchmark` reste une lecture du code, pas une capture de cette course.

La suite complète n'a pas été relancée sur `769514eb`.

### 4. Pointe Outdoor `7a5daa7c`

- Même commande groupée. Durée 12 min 14 s. Code de sortie 1.
- Volume Robolectric : 1 396 tests, 1 échec, 0 erreur, 0 ignoré.
- Échec : `ExerciseIllustration2027JourneyTest.newlyAdmittedPullupGuideIsAccessible`, 0,123 s. Même assertion que le cas du soulevé de terre sur `d02e6d0b` : un nœud `m3d-canvas` présent. Le soulevé de terre, FortyTwoKm et l'écran des objectifs sont verts dans cette suite. Détail et copies XML dans `ETAT.md`.
- Le test n'est pas modifié. La suite n'est pas relancée.

La qualification de `7a5daa7c` est dans `ETAT.md`.

## Depuis `7a5daa7c`

- Empreinte de grille : `AltitudeCorridor2027.stamp` hache tous les tronçons puis tous les points (`v2`). Une grille d'un autre tracé n'est pas affichée. Les grilles déjà stockées avec l'ancienne empreinte deviennent périmées. C'est voulu.
- Publication : `AtomicOutdoorDocuments.publish` écrit d'abord `xu-s-...`, puis retire l'identifiant visible, puis pose le nouveau. `recover` republie le secours si le visible a disparu, et retire le secours si le visible est encore là. L'annulation passe par le même échange, sans garder l'ancienne version comme second undo.
- Copie chiffrée : si le clair dépasse `InputLimits.BACKUP_BYTES` (50 Mio), `exportEncrypted` échoue avant `EncryptedBackup.encrypt`. Rien n'est écrit. Le message est montré tel quel.
- Photos : `ImageBounds2027.readable` avant le décodage complet. 80 références au plus. La copie reste bornée à 1 200 000 octets.
- Journées : `Expedition2027.MAX_DAYS` = 84. `MAX_STOPS` = 80. `MAX_GEAR` = 200. Les 20 dossiers de cartes et les 256 Mio ne bougent pas : c'est le budget de stockage, pas un plafond de parcours.
- Raccord carte : `onShowTrace` appelle `openMeasured`. `onShowPlace` pose `inspectedRoutePoint` sans créer de parcours. `places` reprend au plus 24 objets du viewport hors ligne déjà chargé.
- Décision du 20/10/2026 19:21 : Copernicus GLO-30 et les tuiles terrain AWS sont branchés dans `prepareAltitude` via `WorldRelief`. Overpass est branché sur le bouton de la journée, pas au chargement de l'écran. Ne pas ajouter de clé, de compte, de permission, ni de cache de tuiles OSM. Ne pas copier les notes privées dans le parcours fantôme.
- Fichiers nouveaux : `FranceCoverage.kt`, `IgnRelief.kt`, `CellAltitude.kt`, `CopernicusDem.kt`, `Terrarium.kt`, `OsmPlaces.kt`, `ReliefMachine.kt`, `WorldRelief.kt`, fixtures `engine-core/src/test/resources/open-data/` (licences dans `LICENCES.txt`).
- À pied hors France, `RouteVariantSearch` n'envoie qu'une URL BRouter `hiking-beta`. Le profil nommé `hiking` a répondu vide. L'altitude du GeoJSON n'entre pas dans la grille. Le garde-fou de demi-tour existant reste : la réponse Torla est refusée, aucune droite n'est ajoutée.
- `FranceCoverage` est un anneau grossier, pas une frontière. L'IGN reste la première lecture à l'intérieur. Une cellule étrangère ne reprend pas la phrase IGN.
- Overpass : boîte au plus 0,25 degré carré, refus si l'antiméridien est traversé, User-Agent `ProgrammeSport/0.5.0`, `cacheResponse = false`, délai 2 s, cache `Expedition.osmLookups` (8 boîtes). Un 502 reste un échec.

### Qualification de `b74a07ed`

Une commande, 13 min 57 s, sortie 1, le 20 octobre 2026. Détail, copies XML et réserves dans `ETAT.md`.

- `:engine-core:test` : 1 643 tests, 0 échec. `OpenDataReplayTest` : 12 tests.
- `:connectors:testDebugUnitTest` : 160 tests, 2 échecs déjà présents comme contrat (première URL sans `importance` 6, tronçon partiel non publié). `OpenDataPolicyTest` : 3 tests, 0 échec.
- `:experience-2027:test` : 366 tests, 0 échec. `OpenDataOutdoorTest` : 2 tests. `OutdoorUniverse2027Test` : 15 tests.
- `:app-ui:testDebugUnitTest` : 1 398 tests, 2 échecs hors Outdoor (`m3d-canvas` du squat arrière, `waitForIdle` d'une lecture retardée). `OutdoorUniverseJourneyTest` : 5 tests, 0 échec.
- APK debug : 191 641 816 octets, 2026-10-20 18:41:32 UTC.

La suite n'est pas relancée. Les quatre tests en échec ne sont pas modifiés.

### Responsabilité face à `3011d900`

Les quatre tests ont été rejoués seuls, le 2026-10-20, sur `3011d900` et sur le produit de `b74a07ed`. Preuves `docs/outdoor-2027/preuves/3011d900-cible-*` et `b74a07ed-cible-*`. Détail dans `ETAT.md`.

- Les deux échecs connectors échouent déjà sur `3011d900`, avec le même message. Ils sont préexistants. Le code de publication n'est pas changé. En France, la paire ordinaire puis `importance` 6 reste celle de Codex. `hiking-beta` n'est ajouté que si un point est hors de l'anneau.
- `waitForIdle` et le `m3d-canvas` du squat arrière passent seuls des deux côtés. L'échec vu dans la suite complète n'est pas reproduit. C'est la famille instable déjà observée sans ces ajouts réseau. Les assertions ne sont pas modifiées.

Mesures ajoutées, toujours sans clé : Fuji, Grand Canyon, Taveuni et le degré `W180`, boîtes Overpass Andorre, Fuji, Grand Canyon, Aoraki (HTTP 200). Zermatt lieux : 502 puis délai, aucun lieu inventé. Le 502 Aoraki du premier appel reste dans les fixtures.

### Qualification de `eba2b4a6`

Une commande, 13 min 34 s, sortie 1, le 20 octobre 2026. Le Kotlin de production n'a pas changé depuis `b74a07ed`.

- `:engine-core:test` : 1 646 tests, 0 échec. `OpenDataReplayTest` : 15 tests.
- `:connectors:testDebugUnitTest` : 160 tests, les deux mêmes échecs que sur `3011d900`.
- `:experience-2027:test` : UP-TO-DATE, 366 tests, 0 échec, XML du 2026-10-20T18:40:32Z.
- `:app-ui:testDebugUnitTest` : 1 398 tests, 0 échec. Le squat arrière et `waitForIdle` sont verts dans cette suite.
- APK debug : 191 641 816 octets, 2026-10-20 19:18:06 UTC.

La suite n'est pas relancée.
