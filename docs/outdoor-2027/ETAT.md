# Outdoor 2027 : N5, N6, N9

Branche `grokbot/outdoor-n5-n6-n9-2027`. Kotlin de production du relief et d'Overpass : `b74a07ed`. Il contient l'intégration `9db65752`, elle-même issue de `7a5daa7c`, qui contient la fusion `1029cdd6` de `3011d900` (documents PHANTOM-02 seulement). Fixtures complémentaires et campagne qui les rejoue : `eba2b4a6`. Ce document de chiffres est postérieur à `eba2b4a6`. Base Codex relue le 20 octobre 2026 : `3011d900`. PR brouillon #145, base `codex/beta-convergence-20261019`. Pas de fusion. PHANTOM-02 n'est pas clos. La matrice des régions est `docs/outdoor-2027/MATRICE-INTERNATIONALE.md`.

## Existant, laissé en place

Parcours longs, étapes, roadbook, GPX (y compris multiparties et LongGpx), cartes hors ligne par sections, enregistrement GPS, journal Outdoor et export de trace chiffré existent déjà. Ils ne sont pas réécrits.

Le relief déjà honnête comprend le profil le long du parcours (`RouteService.withElevation`, ressource `ign_rge_alti_wld`) et les courbes BD TOPO déjà dans un paquet `.omap`. L'altitude des échantillons GPS n'est pas un relief. Depuis `15b91bdb`, la préparation hors ligne peut en plus demander une grille de corridor au même service.

`OutdoorRoadbookStore` et les traces vivent dans des dossiers chiffrés séparés. Le journal publie une activité canonique `outdoor-$id` avec l'observation `outdoor:$id`. Aucune deuxième base de sorties n'est créée.

## Ajouté

Un univers partagé, dossier `noBackupFilesDir/outdoor-universe`, même alias Keystore que le journal Outdoor (`programme-sport-outdoor-journal-v1`), aucun alias nouveau.

| Fonction | État |
| --- | --- |
| N5 créer, renommer le modèle, réordonner, états, parcours, trace, activité, notes, arrêts déclarés, proposition, carnet de route | Fait dans le moteur et l'écran |
| N5 jusqu'à 84 journées, par semaine | Fait. 21 n'était qu'un plafond de trois semaines. Une journée est un document court. Repos et transport ne reçoivent pas de parcours |
| N5 équipement | Liste par expédition, ajout libre, suggestions selon le type. Le texte dit qu'elles ne suffisent pas |
| N5 lieu | Position seulement si les deux coordonnées sont choisies, ou reprises d'un objet du paquet hors ligne déjà ouvert. Le nom ne géocode pas. Eau : potabilité inconnue si rien ne la dit. Un cours d'eau n'est pas une eau potable |
| N5 survit à la fermeture | Fait : réouverture du dossier chiffré |
| N5 annulation d'une modification | Fait : un niveau, écran et moteur |
| N5 sauvegarde portable et restauration additive | Fait. Moteur `EncryptedBackup`, et écran : mot de passe de 12 à 256 caractères, fichier choisi avec `CreateDocument` ou `OpenDocument`. Pas de permission de stockage. L'archive n'embarque pas les traces GPS. Un contenu différent déjà présent n'est pas écrasé. Le mot de passe est effacé, il n'est pas journalisé |
| N5 activité créée parce qu'une journée est planifiée | Non. Le texte de l'écran et la proposition le disent |
| N6 tracé en relief si des altitudes sourcées existent | Fait, Canvas Compose, sans dépendance nouvelle. L'opacité des faces suit les altitudes réelles. Ce n'est pas un relief ombré |
| N6 empreinte de grille | SHA-256 de tous les tronçons et de tous les points. Un point intermédiaire modifié retire l'ancienne grille |
| N6 maille de zone | Courbes déjà ouvertes, ou grille de corridor sourcée. Un profil seul reste un tracé. Les trous restent vides. Plafond 4 000 sommets et 2 000 faces. Projection mémorisée, pas recalculée à chaque frame |
| N6 zone sans altitude | 2D conservée, bouton 3D fermé, explication affichée |
| N6 mêmes parcours et même repère entre 2D et 3D | Fait |
| N9 chronologie vécue et expédition seulement planifiée | Fait, projection du journal |
| N9 note, correction du modèle, suppression | Fait. La suppression n'efface ni la trace ni l'activité |
| N9 photo | Sélecteur Android `PickVisualMedia` ImageOnly, copie JPEG privée, côté le plus long 1600 px, source refusée au-delà de 20 Mo, copie refusée au-delà de 1 200 000 octets. 80 photos au plus par aventure. Bornes lues avant décodage : côté 16 000 px et 48 millions de pixels. Miniature 160, plein écran 800, douze par page. Pas de `READ_MEDIA_IMAGES`. Pas de journal de l'URI ni de l'EXIF. Retirer une photo retire d'abord la référence, puis le fichier. Ni l'activité ni la trace ne sont effacées |
| N9 trace sur la carte | Le carnet dessine la trace enregistrée. Le bouton ouvre la carte existante via `openMeasured`. Le parcours prévu n'est pas mis à sa place |
| N9 trace source absente | Géométrie nulle. Le parcours prévu ne la remplace pas |

Entrée utilisateur : bouton « Expéditions et carnet » dans le corps du planificateur. Ouvrir une journée sélectionne son parcours dans `OfflineRouteController`. Le nombre de portions vient de `coverageAreas` du manifeste ouvert pour cet identifiant. « Préparer la carte hors ligne » ferme l'univers, sélectionne le parcours et ouvre la feuille déjà existante. Le téléchargement publié appelle ensuite la grille d'altitude. Un échec d'altitude ne retire pas le paquet de carte. « Voir sur la carte » réutilise `showSavedRoute`.

La grille vit dans `noBackupFilesDir/offline-altitude`, même alias Keystore, hors du dossier `.omap` et hors de l'archive portable de l'univers. Tampon du tracé conservé. Un tampon différent n'est pas affiché. Une réponse entièrement vide n'est pas enregistrée. Les emplacements le long du tracé reçu sont des points d'interrogation, pas des altitudes interpolées.

Une journée suit les marques déjà écrites de sa trace : enregistrement ou pause vers « commencée », interruption vers « interrompue », arrêt ou activité du journal déjà présente vers « réalisée ». « Non effectuée » reste. Une trace absente ne change rien et ne retire pas le lien. Aucune activité n'est créée. Le carnet de route lit seulement le dossier local. GPX multiparties : les sondes ne traversent pas une coupure. Un parcours de 20 000 points reste sous 720 sondes. Annulation : un niveau, déjà en place.

## Limites honnêtes

- Aucune grille RGE ALTI raster n'est embarquée. Le corridor est demandé seulement pendant le téléchargement hors ligne déjà déclenché par la personne, sur `data.geopf.fr` et `ign_rge_alti_wld`, déjà autorisés pour le profil. Pas de clé, pas de service payant, pas de permission nouvelle.
- Une courbe sans `altitudeM`, un paquet non ouvert, ou une grille d'un autre tracé ne fabriquent pas de relief. Les mailles sans altitude sourcée restent absentes.
- La 3D est un maillage Canvas. Elle n'a pas été exécutée sur un GPU, un émulateur ou un Galaxy. Robolectric ne prouve ni le tactile réel, ni la fluidité, ni la batterie.
- Le sélecteur de photos n'est pas ouvert dans Robolectric. Seule la recopie JPEG est exécutée : un JPEG suivi de `GPSLatitude=48.858` ne conserve pas cette chaîne.
- La restauration portable a un écran (fichier choisi). Elle n'est pas branchée sur l'archive santé et n'importe pas la grille d'altitude.
- `coverage2027()` n'est lu comme courant, périmé ou en échec que si le manifeste ouvert porte le même identifiant de parcours. Sinon un résumé existant reste « paquet présent, adéquation non revérifiée ». Le nombre de portions n'est affiché que pour ce manifeste.
- Pas de GPS second, pas de remplacement silencieux d'une trace, pas de permission nouvelle. Une permission large ou un envoi de données privées resterait une décision du propriétaire : elle n'est pas demandée ici.
- Variante Samsung non modifiée, aucun AAR de substitution.

## Licences et données

Reprise de `docs/OUTDOOR-2027-WORK-SOURCES.md`, sans extension :

- Altitude : API IGN `ign_rge_alti_wld`, ressource RGE ALTI, Géoplateforme, Licence Ouverte. Le profil existant et, depuis `15b91bdb`, les sondes du corridor (pas plus de 720, pas au travers d'une coupure de GPX). Ce n'est pas une mesure exacte ni une interpolation hors des réponses.
- Courbes du paquet hors ligne : BD TOPO, métadonnées IGN / Licence Ouverte 2.0. Seulement les objets déjà extraits dans le rectangle du parcours.
- Fonds WMTS : attribution IGN dans le shell existant. Cette livraison n'ajoute pas de couche.
- Aucune source payante, aucune clé nouvelle.

## Gate intégré du SHA `6ed4a315`

Une seule invocation Gradle, code de sortie 1, durée 14 min 46 s, le 20 octobre 2026. Commande : `./gradlew --dependency-verification=strict --no-daemon --console=plain :app-ui:assembleDebug :experience-2027:test :app-ui:testDebugUnitTest`. JDK 17 pour Gradle, `SPORT_TEST_JAVA_HOME` JDK 21. Base parente `261ae6d8`. Ce SHA ne contient pas encore la copie chiffrée à l'écran ni la date civile.

- `:app-ui:assembleDebug` a écrit `app-ui/build/outputs/apk/debug/app-ui-debug.apk`, 175 432 208 octets, horodatage fichier 2026-10-20 13:32:27 UTC. Signature debug de la machine, pas une signature Preview ni Release, pas un APK utilisateur.
- `:experience-2027:test` : 57 classes, 358 tests, 0 échec, 0 erreur, 0 ignoré. Horodatages XML de 2026-10-20T13:31:52.471Z à 2026-10-20T13:31:58.482Z.
- `:app-ui:testDebugUnitTest` : 299 fichiers XML, 1 394 tests, 1 échec, 0 erreur, 0 ignoré. Échec : `ExtendedRunningJourneyTest.FortyTwoKmAcceptsClockNotationAndRestoresOneExactActivity` sur SDK 34. Exception : `Le journal a changé. Vérifiez à nouveau le test.` dans `Repository.startBenchmark`. Ce test ne touche pas l'univers Outdoor. Relance isolée de la classe, code de sortie 0, `BUILD SUCCESSFUL` en 42 s, variantes 34 et 36. La suite complète n'a pas été relancée.

## Parcours Robolectric après l'écran de copie

`:app-ui:testDebugUnitTest --tests com.programmesport.adaptive.OutdoorUniverseJourneyTest` sur les sources de la copie chiffrée et de la date civile, avant leur commit. 3 tests, 0 échec, 0 erreur, 0 ignoré, 6,937 s. XML 2026-10-20T13:50:28.011Z. Copie dans `docs/outdoor-2027/preuves/`.

Non exécuté : test instrumenté, GPS réel, GPU, Galaxy, sélecteur de photos ouvert, sélecteur de document ouvert. Robolectric ne les remplace pas.

## Rejeu FortyTwoKm sur la base sans commits Outdoor

Suite `:app-ui:testDebugUnitTest` sur `d02e6d0b`, worktree `/tmp/codex-base-d02e6d0b`, une invocation, code de sortie 1, 14 min 44 s. 1 391 tests, 1 échec, 0 erreur, 0 ignoré. L'échec est `ExerciseIllustration2027JourneyTest.newlyAdmittedDeadliftGuideIsAccessible` (un nœud `m3d-canvas` présent alors que le test n'en attend aucun). `FortyTwoKmAcceptsClockNotationAndRestoresOneExactActivity` SDK 34 (0,31 s) et la variante non paramétrée (0,954 s) sont verts. XML de ce worktree, horodatage de la classe `ExtendedRunningJourneyTest` sans balise d'échec.

Sur `6ed4a315`, la même suite avait l'échec inverse : seulement FortyTwoKm, et le soulevé de terre avait démarré sans être l'échec unique. Sur `15b91bdb`, FortyTwoKm est de nouveau vert (SDK 34, 0,272 s) et le soulevé de terre aussi (0,238 s). L'échec unique est ailleurs. Aucun de ces tests n'est neutralisé. Le diff Outdoor ne touche ni `Today2027`, ni `Repository.startBenchmark`, ni ce test. Aucune écriture Outdoor dans le journal sport n'a été trouvée sur ce chemin : les dossiers `outdoor-universe` et `offline-altitude` sont paresseux, et ce test n'ouvre pas le planificateur.

## Gate de `15b91bdb`

Une invocation, code de sortie 1, 15 min 18 s, le 20 octobre 2026. Commande : `./gradlew --dependency-verification=strict --no-daemon --console=plain :app-ui:assembleDebug :experience-2027:test :app-ui:testDebugUnitTest`. JDK 17 pour Gradle, `SPORT_TEST_JAVA_HOME` JDK 21. Parent de fusion `e0702d9d`.

- `:app-ui:assembleDebug` a écrit `app-ui/build/outputs/apk/debug/app-ui-debug.apk`, 191 467 776 octets, horodatage fichier 2026-10-20 14:32:47 UTC. Signature debug de la machine. Pas une signature Preview ni Release, pas un APK utilisateur.
- `:experience-2027:test` : 57 classes, 361 tests, 0 échec, 0 erreur, 0 ignoré. Horodatages XML de 2026-10-20T14:31:19Z à 2026-10-20T14:31:26Z. `OutdoorUniverse2027Test` : 12 tests, 0 échec, 1,504 s, XML 2026-10-20T14:31:23.019Z, copie `docs/outdoor-2027/preuves/15b91bdb-OutdoorUniverse2027Test.xml`.
- `:app-ui:testDebugUnitTest` : 299 fichiers XML, 1 394 tests, 1 échec, 0 erreur, 0 ignoré. Échec : `EntityLifecycleJourneyTest.the running goals screen offers the same lifecycle actions`, 15,235 s, attente de 15 s restée sur l'écran Entraînement sans atteindre « Mes objectifs de course ». Ce test ne passe pas par l'univers Outdoor. XML copié dans `docs/outdoor-2027/preuves/15b91bdb-EntityLifecycleJourneyTest.xml`.

Avant cette invocation, hors de la commande unique : `:engine-core:test` filtré sur `sourcedElevationsKeepHolesAndRejectAShortArray`, code 0, XML 2026-10-20T14:21:52.136Z ; `:connectors:testDebugUnitTest` filtré sur `sourcedElevationsUseTheOpenIgnResourceAndKeepHoles`, code 0, XML 2026-10-20T14:26:12.597Z, aucun appel réseau ; `:app-ui:compileDebugUnitTestKotlin`, code 0.

`OutdoorUniverseJourneyTest` dans la suite : 3 tests, 0 échec, XML 2026-10-20T14:42:38.745Z. `OfflineCoveragePresentationTest` : 0 échec, la phrase de grille non préparée puis la note d'altitudes reçues.

Non exécuté sur `15b91bdb` : test instrumenté, GPS réel, GPU, Galaxy, appel réel à `data.geopf.fr` pour remplir une grille, sélecteur de photos ouvert, sélecteur de document ouvert.

## Appel réel puis rejeu hors ligne

Un seul GET, le 2026-10-20T14:55:09Z, HTTP 200, sans clé. Hôte `data.geopf.fr`, chemin `/altimetrie/1.0/calcul/alti/rest/elevation.json`, ressource `ign_rge_alti_wld`. Douze emplacements : trois stations à 0, 80 et 160 m sur le début de `connectors/src/test/resources/run52-public-trek/leg-0.json` (bdtopo-pgr, 2026-10-01), décalages -120, -40, 40 et 120 m. Corps reçu : altitudes de 1004,91 m à 1030,6 m, aucun trou. Licence Ouverte 2.0 écrite dans la fixture `experience-2027/src/test/resources/altitude/ign-rge-alti-corridor-leg0.json`. Le test JVM relit ce fichier. Il n'ouvre pas le réseau. Une valeur de cette réponse, remise à nulle dans le test, reste absente de la maille.

## Interactions N6

Boutons : tourner, incliner, zoomer, déplacer, recentrer. Le geste sur le canvas reste. Les libellés d'accessibilité reprennent l'orientation, l'inclinaison, le zoom, le déplacement et le texte du canvas. La maille et la projection sont mémorisées : un changement de caméra ou de sélection ne reconstruit pas la maille.

## Requalification de `769514eb`

Pas de suite `:app-ui:testDebugUnitTest` complète : le changement d'écran est local (libellés, boutons de déplacement, clés de mémorisation). JDK 17, `SPORT_TEST_JAVA_HOME` JDK 21, `--dependency-verification=strict`.

- `:app-ui:assembleDebug` sur `769514eb` : code 0, 16 s, `packageDebug` exécuté. APK debug 191 496 760 octets, 2026-10-20 15:09:03 UTC. Signature debug de la machine. Pas un APK utilisateur.
- `:experience-2027:test` : code 0 sur `f38ee720` (1 min 55 s avec l'assemblage), 57 classes, 362 tests, 0 échec. XML `OutdoorUniverse2027Test` 13 tests, 0 échec, 1,52 s, 2026-10-20T15:01:09.301Z. La même tâche est `UP-TO-DATE` sur `769514eb` (les sources de ce module n'y changent pas). Copie `docs/outdoor-2027/preuves/769514eb-OutdoorUniverse2027Test.xml`.
- Robolectric ciblé sur `769514eb`, code 0, 1 min 56 s. `OutdoorTerrainInteractionTest` : 2 tests, 0 échec, 7,123 s, XML 2026-10-20T15:06:37.589Z (parcours long 6,133 s, boutons 0,474 s). `OutdoorUniverseJourneyTest` : 3 tests, 0 échec, 1,299 s, XML 2026-10-20T15:06:44.722Z.

Non exécuté : suite Robolectric complète sur cette pointe, test instrumenté, GPS réel, GPU, Galaxy, second appel réseau, sélecteur de photos ouvert, sélecteur de document ouvert.

## Synchronisation

`e0702d9d` dit localiser le verrou natif sans modifier le produit. Il ne touche ni `RoutePlanner.kt` ni `AppModel.kt`. PHANTOM-02 n'est pas clos : la recherche et la recréation natives restent ouvertes dans `docs/phantom/PHANTOM-02.md`. La fusion `85f66194` prend ce commit tel quel. Aucun conflit à résoudre.

`3011d900` reçoit 3588 tests hôtes et borne la réserve native. Le diff ne touche ni `RoutePlanner.kt` ni `AppModel.kt`. Fusion `1029cdd6`, sans conflit. PHANTOM-02 n'est toujours pas clos.

## Limites tenues sur `7a5daa7c`

| Limite | Valeur | Pourquoi |
| --- | --- | --- |
| Journées | 84 | Douze semaines. 21 n'était qu'un plafond de trois semaines. Test : 28 acceptées, 85 refusées |
| Arrêts par journée | 80 | Document court. Au-delà, refus |
| Équipement | 200 objets | Liste, pas un inventaire infini |
| Photos par aventure | 80 | Le vrai verrou est la copie de 50 Mio |
| Photo stockée | 1 200 000 octets, source 20 Mo, côté 1 600 px | Déjà en place |
| Image avant décodage | côté 16 000 px, 48 millions de pixels | Une image déclarée énorme n'est pas ouverte |
| Copie chiffrée | 50 Mio de clair | Refus avant chiffrement. Le test pose un document au-delà et vérifie « Rien n'a été écrit ». Durée du test qui inclut ce refus : 0,35 s |
| Paquets de carte | 20 dossiers, 64 Mio par paquet, 256 Mio au total | Inchangé. C'est le budget de stockage, pas un plafond de parcours |
| Grille | 720 sondes, 4 000 sommets, 2 000 faces | Inchangé. Maillage sourcé : 0,355 s dans le test JVM |
| Notes | 4 000 caractères | Inchangé |

Écriture : le document visible n'est retiré qu'après un secours `xu-s-`. Le test retire l'identifiant, laisse le secours, et la réouverture republie le nom et la position. Une restauration différente n'écrase pas l'existant.

## Qualification unique de `7a5daa7c`

Une invocation, code de sortie 1, 12 min 14 s, le 20 octobre 2026. Commande : `./gradlew --dependency-verification=strict --no-daemon --console=plain :app-ui:assembleDebug :experience-2027:test :app-ui:testDebugUnitTest`. JDK 17 pour Gradle, `SPORT_TEST_JAVA_HOME` JDK 21. Journal `/tmp/outdoor-final-qual.log`. Cette suite n'a pas été relancée.

- `:app-ui:packageDebug` a écrit `app-ui/build/outputs/apk/debug/app-ui-debug.apk`, 191 605 604 octets, 2026-10-20 16:51:44 UTC. Signature debug de la machine. Pas une signature Preview ni Release, pas un APK utilisateur.
- `:experience-2027:test` : 57 classes, 364 tests, 0 échec, 0 erreur, 0 ignoré. `OutdoorUniverse2027Test` : 15 tests, 0 échec, 1,547 s, XML 2026-10-20T16:51:40.858Z. Copie `docs/outdoor-2027/preuves/7a5daa7c-OutdoorUniverse2027Test.xml`.
- `:app-ui:testDebugUnitTest` : 300 fichiers XML, 1 396 tests, 1 échec, 0 erreur, 0 ignoré. Échec unique : `ExerciseIllustration2027JourneyTest.newlyAdmittedPullupGuideIsAccessible`, 0,123 s. Même assertion que le soulevé de terre déjà observé sans Outdoor : un nœud `m3d-canvas` était présent alors que le test n'en attendait aucun. Appel `admittedGuideIsAccessible` ligne 210, depuis la ligne 215. Le test n'est pas modifié. XML `docs/outdoor-2027/preuves/7a5daa7c-ExerciseIllustration2027JourneyTest.xml`.
- Dans cette même suite, sans échec : FortyTwoKm SDK 34 en 0,283 s, variante non paramétrée en 0,817 s ; `EntityLifecycleJourneyTest` « the running goals screen offers the same lifecycle actions » en 0,547 s ; soulevé de terre en 0,175 s.
- Outdoor dans cette suite : `OutdoorTerrainInteractionTest` 2 tests, 0 échec, 0,854 s, XML 2026-10-20T17:00:03.957Z. `OutdoorUniverseJourneyTest` 3 tests, 0 échec, 1,023 s, XML 2026-10-20T17:00:12.474Z.

Non exécuté : test instrumenté, GPS réel, GPU, Galaxy, second appel réseau, sélecteur de photos ouvert, sélecteur de document ouvert. Robolectric ne les remplace pas. La suite n'est pas relancée pour faire disparaître l'échec unique.

## Relief mondial et lieux Overpass

Décision du propriétaire, 20/10/2026 19:21 (Paris). Branche `grokbot/outdoor-n5-n6-n9-2027` seulement. Pas de fusion.

La préparation hors ligne déjà déclenchée appelle `WorldRelief` : IGN pour les points de l'anneau `FranceCoverage` (assez large pour le Queyras public déjà testé, Saint-Véran inclus, Courmayeur exclu), puis Copernicus GLO-30 (en-tête de 64 Kio et une tuile interne, hôte `copernicus-dem-30m.s3.eu-central-1.amazonaws.com`), puis une tuile Terrarium (`elevation-tiles-prod.s3.amazonaws.com`) si Copernicus manque ou si la valeur est hors -500 m à 9 000 m. Chaque cellule garde sa phrase. Un échec réseau de l'IGN remonte et n'écrit pas une grille de trous. Plafonds : 6 tuiles d'un degré, 8 tuiles internes, 12 tuiles terrain, 720 sondes.

La recherche de lieux part du bouton de la journée. Boîte du parcours, 0,25 degré carré au plus, refus sur l'antiméridien. User-Agent `ProgrammeSport/0.5.0`. Délai 2 s. Pas de cache HTTP du corps (l'URL contient la zone). Huit recherches au plus dans l'expédition chiffrée. La même boîte n'est pas redemandée. Potabilité seulement avec `drinking_water=yes` ou `no`. Un abri cartographié n'est pas ouvert. Un 502 n'est pas une absence.

À pied hors France, une seule sonde BRouter `hiking-beta`. Le vélo ne change pas de profil. L'altitude du GeoJSON n'est pas reprise. Le garde-fou de demi-tour n'est pas assoupli : Torla est refusé.

Appels mesurés le 2026-10-20, rejoués hors ligne depuis `engine-core/src/test/resources/open-data/` (licences dans `LICENCES.txt`) :

| Appel | Réponse | Lecture rejouée |
| --- | --- | --- |
| Copernicus Courmayeur N45 E006 | 206, en-tête 65 536 octets, tuile 1 321 224 octets | 1 202,52 m |
| Copernicus Zermatt N46 E007 | 206, tuile 1 270 426 octets | 1 603,91 m |
| Copernicus Torla N42 W001 | 206, tuile 1 344 416 octets | 978,18 m |
| Copernicus Andorre N42 E001 | 206, tuile 2 500 170 octets | 1 009,74 m |
| Copernicus Aoraki S44 E170 | 206, tuile 2 514 407 octets | 747,88 m |
| Terrarium Courmayeur z12/2127/1460 | 200, 138 779 octets, raster EU-DEM | 1 202,01 m, phrase distincte |
| Terrarium Aoraki z12/3983/2602 | 200, 124 321 octets, raster LINZ | 747,89 m |
| Overpass Courmayeur | 200 en 30,8 s, 14 éléments, OSM 2026-10-20T17:43:18Z | eau : potabilité inconnue |
| Overpass Torla | 200 en 34,5 s, 19 éléments | source inconnue, abri non ouvert |
| Overpass Aoraki | 502 en 0,3 s | échec, zéro lieu inventé |
| BRouter hiking-beta Courmayeur | 200, 1 740 m | affiché, altitude du profil ignorée |
| BRouter hiking-beta Aoraki court | 200, 1 581 m, arrivée à 15 m | affiché |
| BRouter hiking-beta Aoraki long | 200, arrivée à 618 m | refusé, pas de liaison |
| BRouter hiking-beta Torla | 200, 2 833 m | refusé, demi-tour d'environ 65 m |

## Qualification unique de `b74a07ed`

Une invocation, code de sortie 1, Gradle « BUILD FAILED in 13m 57s », journal de 2026-10-20T18:39:41Z à 2026-10-20T18:53:39Z. Commande : `./gradlew --continue --dependency-verification=strict --no-daemon --console=plain :app-ui:assembleDebug :engine-core:test :connectors:testDebugUnitTest :experience-2027:test :app-ui:testDebugUnitTest`. JDK 17 pour Gradle, `SPORT_TEST_JAVA_HOME` JDK 21. Journal `/tmp/outdoor-open-data-final.log`. `--continue` a laissé Robolectric s'exécuter après l'échec connectors. Cette suite n'a pas été relancée. Une invocation plus tôt le même jour, arrêtée au bout d'environ 1 min 35 s parce que l'anneau France était trop étroit, n'est pas cette qualification.

- `:app-ui:assembleDebug` a écrit `app-ui/build/outputs/apk/debug/app-ui-debug.apk`, 191 641 816 octets, 2026-10-20 18:41:32 UTC. Signature debug de la machine. Pas une signature Preview ni Release, pas un APK utilisateur.
- `:engine-core:test` : 190 fichiers XML, 1 643 tests, 0 échec, 0 erreur, 0 ignoré. `OpenDataReplayTest` : 12 tests, 0 échec, 0,179 s, XML 2026-10-20T18:40:08.276Z. Copie `docs/outdoor-2027/preuves/b74a07ed-OpenDataReplayTest.xml`.
- `:connectors:testDebugUnitTest` : 25 fichiers XML, 160 tests, 2 échecs, 0 erreur, 0 ignoré. `OpenDataPolicyTest` : 3 tests, 0 échec, 0,025 s, XML 2026-10-20T18:40:27.581Z. Copie `docs/outdoor-2027/preuves/b74a07ed-OpenDataPolicyTest.xml`.
- `:experience-2027:test` : 58 fichiers XML, 366 tests, 0 échec, 0 erreur, 0 ignoré. `OpenDataOutdoorTest` : 2 tests, 0 échec, 0,050 s, XML 2026-10-20T18:40:32.058Z. `OutdoorUniverse2027Test` : 15 tests, 0 échec, 1,777 s, XML 2026-10-20T18:40:32.252Z. Copie `docs/outdoor-2027/preuves/b74a07ed-OpenDataOutdoorTest.xml`.
- `:app-ui:testDebugUnitTest` : 300 fichiers XML, 1 398 tests, 2 échecs, 0 erreur, 0 ignoré. Outdoor de cette suite, sans échec : `OutdoorUniverseJourneyTest` 5 tests, 1,494 s, XML 2026-10-20T18:50:19.841Z (copie `docs/outdoor-2027/preuves/b74a07ed-OutdoorUniverseJourneyTest.xml`) ; `OutdoorTerrainInteractionTest` 2 tests, 0,888 s, XML 2026-10-20T18:50:11.409Z. FortyTwoKm SDK 34 en 0,297 s, variante non paramétrée en 0,705 s. `EntityLifecycleJourneyTest` « the running goals screen offers the same lifecycle actions » en 0,430 s. Soulevé de terre en 0,256 s. Traction en 0,172 s.

Échecs de cette invocation, tests non modifiés depuis `09549223`, non neutralisés :

- `RouteControllerTest.aWalkTrailItinerarySendsTheSupportedImportanceConstraint`, ligne 458. La première URL s'arrête à `cleabs`. Le test attend déjà `importance` = 6 sur cet appel. La paire existante envoie d'abord la sonde ordinaire, sans contrainte. XML `docs/outdoor-2027/preuves/b74a07ed-RouteControllerTest.xml`.
- `RouteOrderedServiceTest.failedLegIsNamedAndRetryReusesGoodGeometryWithoutAnotherNetworkCall`, ligne 52 : attendu 1 parcours publié, obtenu 0. Le tronçon partiel n'est pas publiable. XML `docs/outdoor-2027/preuves/b74a07ed-RouteOrderedServiceTest.xml`.
- `ExerciseIllustration2027JourneyTest.newlyAdmittedBackSquatGuideIsAccessible`, 0,156 s, `admittedGuideIsAccessible` ligne 210, appelé ligne 216. Un nœud `m3d-canvas` restait présent alors que le test en attendait zéro. Même assertion que la traction observée sur `7a5daa7c`. La traction et le soulevé de terre sont verts dans cette classe. XML `docs/outdoor-2027/preuves/b74a07ed-ExerciseIllustration2027JourneyTest.xml`.
- `PerformanceReviewJourneyTest.waitForIdleReturnsWhileADelayedCalculationIsStillReading`, 0,041 s, ligne 315 : `entered.count` attendu 0, obtenu 1. `waitForIdle` est revenu alors que le calcul retardé avait déjà démarré. Ce n'est pas une assertion Outdoor. XML `docs/outdoor-2027/preuves/b74a07ed-PerformanceReviewJourneyTest.xml`.

Non exécuté : test instrumenté, GPS réel, GPU, Galaxy, second appel réseau pendant la campagne, sélecteur de photos ouvert, sélecteur de document ouvert. Robolectric ne les remplace pas. La suite n'est pas relancée pour faire disparaître ces quatre échecs.

Réserves encore ouvertes, avec une action possible et non faite ici :

- Asie et Amérique : non qualifiées. Un appel public mesuré, puis figé, pourrait les couvrir.
- Lieux d'Andorre : non appelés. Une boîte Overpass distincte le pourrait.
- Aoraki Overpass : HTTP 502 figé. Un nouvel appel quand l'instance publique répond pourrait remplacer la fixture d'échec, sans la faire passer pour une absence.
- Torla à pied : réponse reçue, refusée par le seuil de demi-tour de 60 m (environ 65 m). Afficher une note au lieu du refus demanderait un accord du propriétaire. Le seuil n'est pas baissé.
- Carte hors ligne : toujours le paquet français. Aucune tuile OSM n'est mise en cache.
- SRTM : pas un jeu téléchargé à part. Le repli est Terrarium.
- Anneau France : grossier, élargi sur le Queyras public (Saint-Véran inclus, Courmayeur exclu). Une bande près de 7 degrés est peut-être lue comme française. Une frontière juridique serait une autre source.
- Relief sur la couture 180 degrés : non appelé. La recherche de lieux de cette boîte est refusée avant l'envoi.
- GeoNames : toujours hors des modules livrés.
- Les deux échecs connectors : une lecture du second appel pour l'importance, ou une publication limitée au parcours joint, pourrait les faire passer. Ce n'est pas fait, pour ne pas changer le contrat de publication dans cette mission.

## Responsabilité, puis mesures encore couvertes par la décision de 19:21

Comparaison ciblée du 2026-10-20, filtres `--tests` seulement. Base Codex `3011d900` dans un arbre détaché. Côté Outdoor : arbre `fccaf9ed`, dont la seule différence avec le produit `b74a07ed` est le document de qualification. Les tests Kotlin de ces quatre méthodes sont identiques entre `3011d900` et `b74a07ed`. Aucune assertion n'a été modifiée. Le contrat de publication de Codex n'a pas été modifié.

| Test | `3011d900` | Produit `b74a07ed` (arbre `fccaf9ed`) | Verdict |
| --- | --- | --- | --- |
| `RouteControllerTest.aWalkTrailItinerarySendsTheSupportedImportanceConstraint` | Échec, 0,181 s, XML 2026-10-20T19:00:37.170Z. Première URL arrêtée à `cleabs`, sans `importance` 6 | Même échec, 0,132 s, XML 2026-10-20T18:59:42.719Z. Même message | Préexistant. La paire ordinaire puis `importance` 6 est déjà celle de Codex. Les points du test sont en France. Le chemin `hiking-beta` n'est pas emprunté |
| `RouteOrderedServiceTest.failedLegIsNamedAndRetryReusesGoodGeometryWithoutAnotherNetworkCall` | Échec, 0,097 s, XML 2026-10-20T19:00:37.363Z. Attendu 1, obtenu 0 | Même échec, 0,090 s, XML 2026-10-20T18:59:42.856Z | Préexistant. `RouteController` et `RouteFreshness` n'ont pas de différence avec `3011d900`. Les trois points du test restent dans l'anneau France |
| `PerformanceReviewJourneyTest.waitForIdleReturnsWhileADelayedCalculationIsStillReading` | Réussi, 3,647 s, XML 2026-10-20T19:05:26.211Z | Réussi, 4,514 s, XML 2026-10-20T19:05:17.170Z | Pas une régression reproductible. L'échec de la suite complète de `b74a07ed` (0,041 s, compteur 1) ne se reproduit pas seul. Famille de temps déjà observée sans ces ajouts réseau |
| `ExerciseIllustration2027JourneyTest.newlyAdmittedBackSquatGuideIsAccessible` | Réussi, 5,994 s, XML 2026-10-20T19:05:19.474Z | Réussi, 7,661 s, XML 2026-10-20T19:05:08.725Z | Pas une régression reproductible. L'échec `m3d-canvas` de la suite complète reste celui de la famille déjà vue sur la traction, sans Outdoor. Le test isolé passe des deux côtés |

Copies : `docs/outdoor-2027/preuves/3011d900-cible-*` et `docs/outdoor-2027/preuves/b74a07ed-cible-*`. Journaux `/tmp/blame-b74.log`, `/tmp/blame-3011.log`, `/tmp/blame-ui-b74.log`, `/tmp/blame-ui-3011.log`.

Mesures publiques du même jour, User-Agent `ProgrammeSport/0.5.0`, zones publiques. Overpass : une requête, puis 20 s, sans rafale. Zermatt a eu un second essai plusieurs minutes après le 502, pas un second essai immédiat. Il a dépassé le délai. Aucun troisième essai.

| Appel | Réponse | Lecture |
| --- | --- | --- |
| Copernicus Fuji 35,3606 / 138,7274 | 206, tuile `N35 E138`, interne 10, 2 640 078 octets | 3 767,58 m |
| Copernicus Grand Canyon 36,062 / -112,108 | 206, tuile `N36 W113`, interne 15, 698 560 octets | 2 106,52 m |
| Copernicus Taveuni -16,852361 / 179,999028 | 206, tuile `S17 E179`, interne 11, 374 755 octets | 559,87 m. Un autre pixel du même fichier vaut 0,0 m, sans balise nodata : valeur gardée |
| Copernicus -16,850 / -179,950 | 206, tuile `S17 W180`, interne 8, 798 227 octets | 814,78 m. Phrase distincte de la tuile E179 |
| Overpass Andorre 42,49 / 1,51 / 42,52 / 1,54 | 200 en 31,0 s, 40 éléments, OSM 2026-10-20T19:01:21Z | « Font del Bosc Negre », `drinking_water=yes` |
| Overpass Zermatt 46,01 / 7,73 / 46,03 / 7,76 | 502 en 0,4 s, puis délai à 40 s | échec, zéro lieu |
| Overpass Fuji | 200 en 32,6 s, 17 éléments, OSM 2026-10-20T19:02:22Z | refuge cartographié, non ouvert |
| Overpass Grand Canyon | 200 en 34,2 s, 13 éléments, OSM 2026-10-20T19:03:22Z | eau sans tag : potabilité inconnue |
| Overpass Aoraki, même boîte que le 502 | 200 en 39,9 s, 5 éléments, OSM 2026-10-20T19:04:22Z | sommets et un col. Le 502 précédent reste une fixture d'échec |

La recherche de lieux qui joindrait les deux points de la couture est refusée avant l'envoi. Le seuil de demi-tour de 60 m n'a pas bougé. Pas de cache de tuiles OSM. Pas de GeoNames.

## Qualification unique de `eba2b4a6`

Une invocation, code de sortie 1, Gradle « BUILD FAILED in 13m 34s », journal de 2026-10-20T19:16:33Z à 2026-10-20T19:30:08Z. Commande : `./gradlew --continue --dependency-verification=strict --no-daemon --console=plain :app-ui:assembleDebug :engine-core:test :connectors:testDebugUnitTest :experience-2027:test :app-ui:testDebugUnitTest`. Journal `/tmp/qual-eba2.log`. Cette suite n'a pas été relancée. Le code produit Kotlin est celui de `b74a07ed`. Ce SHA ajoute les fixtures et le rejeu. Le document de chiffres est postérieur.

- `:app-ui:assembleDebug` a écrit `app-ui/build/outputs/apk/debug/app-ui-debug.apk`, 191 641 816 octets, 2026-10-20 19:18:06 UTC. Même taille que sur `b74a07ed` : aucune source d'application n'a changé. Signature debug de la machine.
- `:engine-core:test` : 190 fichiers XML, 1 646 tests, 0 échec, 0 erreur, 0 ignoré. `OpenDataReplayTest` : 15 tests, 0 échec, 0,327 s, XML 2026-10-20T19:16:57.767Z. Copie `docs/outdoor-2027/preuves/eba2b4a6-OpenDataReplayTest.xml`.
- `:connectors:testDebugUnitTest` : 25 fichiers XML, 160 tests, 2 échecs, 0 erreur, 0 ignoré. Ce sont les deux échecs déjà obtenus sur `3011d900`. `OpenDataPolicyTest` n'est pas en cause.
- `:experience-2027:test` : UP-TO-DATE. Aucune entrée de ce module n'a changé depuis la campagne de `b74a07ed`. Le dernier XML reste celui de 2026-10-20T18:40:32Z : 58 fichiers, 366 tests, 0 échec. Il n'a pas été relancé pour le faire changer de date.
- `:app-ui:testDebugUnitTest` : 300 fichiers XML, 1 398 tests, 0 échec, 0 erreur, 0 ignoré. `OutdoorUniverseJourneyTest` : 5 tests, 1,455 s, XML 2026-10-20T19:26:51.902Z. `OutdoorTerrainInteractionTest` : 2 tests, 0,835 s. FortyTwoKm SDK 34 en 0,262 s, variante non paramétrée en 0,873 s. Écran des objectifs en 0,489 s. Soulevé de terre 0,260 s, squat arrière 0,094 s, traction 0,127 s. `waitForIdle` 0,039 s. Les deux échecs d'interface de la suite de `b74a07ed` ne se reproduisent pas ici.

La sortie 1 vient seulement des deux tests connectors préexistants. Aucun test n'a été modifié pour l'obtenir.
