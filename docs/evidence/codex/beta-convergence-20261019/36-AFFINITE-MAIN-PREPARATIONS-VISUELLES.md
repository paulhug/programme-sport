# Affinité du propriétaire UI pendant les préparations visuelles

Mission : corriger le seul défaut révélé par la qualification ciblée de 9cd20bdf24af7c0a4297dff41d9f26fdf27a882a, sans changer les images, revues, verrous, calculs ou moteurs métier.

## Preuve disponible

Run 39305326528 / job 118240920870 : compilation élargie des sources et tests hôtes réussie ; contre-épreuve historique mobilité réellement rouge comme attendu, puis moteur courant restauré et ses deux cas verts ; 190/190 ciblés moteurs/Experience/visuels/connecteurs verts, dont les deux verrous des 80 + 54 démonstrations. Les défauts précédents sont corrigés dans leurs ciblés : constructeur mobilité, période HISTORY, budget admissible, fixture d'enregistrement, confirmation piscine et lecture des poses admises.

Ciblés app-ui : **110 exécutés, 109 réussis, un échec, zéro ignoré**. La compilation instrumentée publique passe ; aucune exécution native. Régressions transversales et app-ui entière non exécutées après le ciblé rouge. Résultats exacts dans `36-RESULTATS-9cd20bdf.json`, aucune attribution automatique au nouveau HEAD.

`ExerciseIllustration2027JourneyTest.newlyAdmittedBackSquatGuideIsAccessible` : `SnapshotStateObserver` signale previousThreadId=86, puis DefaultDispatcher-worker-2, id=91. La pile traverse `ApplyingContinuationInterceptor`, `Snapshot.sendApplyNotifications`, la reprise du `TestMonotonicFrameClock` et `Recomposer.applyChanges`. Le même cas était vert lors du gate entier de cde77a63 : défaut d'affinité intermittent, pas nouvelle admission manquante.

Recherche de fuite setMain : aucun setMain(Default) dans le groupe ciblé ; seul GpxImportOwnershipTest utilise setMain(handler Main)/resetMain et n'était pas sélectionné. Une fuite de dispatcher ou une dépendance d'ordre précise ne sont donc **pas démontrées**. Le défaut de thread est démontré sous le banc Compose ; aucun défaut équivalent sur Android physique n'est revendiqué.

## Correction préparée

Les producteurs visuels reprenaient après leurs calculs Default avant d'avoir rétabli une frontière Main. Dans le banc à continuations non confinées, la notification d'application des snapshots peut donc déjà provoquer une frame sur le worker. La seule publication finale dans withContext(Main) ne protège pas cette reprise intermédiaire.

- `VisualPreparation.kt` : le propriétaire de la continuation et de la publication est Main.immediate ; le calcul reste sur Default ; annulation vérifiée avant publication. Aucun remplacement global du dispatcher.
- `Movement3D2027.kt` : préparation de scène, lecture des angles et liste de muscles passent par cette frontière ; étude de faute appartenant explicitement à Main.
- `ExerciseIllustration2027.kt` : même frontière pour les figures rédigées, cache et calculs inchangés.
- `ExerciseExplorer2027.kt` : propriétaire Main pour le producteur entier et le collecteur confluent, y compris leurs retours de préparation. Conflation, dernière image du même exercice/thème et revalidation de la sélection restaurée conservées.

`VisualPreparationThreadTest` : trois contre-épreuves écrites avec les vrais dispatchers/handler Robolectric : calcul hors Main et publication sur Main depuis deux contextes appelants ; annulation en cours de calcul sans publication ; exception sans résultat de remplacement. Gates contrôlées et attente de terminaison bornée, aucun sleep ajouté ni setMain global. La fixture attend la fermeture de ses propres tâches. Ces nouveaux cas ne sont pas encore revendiqués exécutés dans ce checkpoint.

Les parcours réels `ExerciseIllustration2027JourneyTest` et `ExplorerConvergencePlatformTest` sont requis dans les ciblés, puis le gate app-ui entier. Les fichiers d'images/admissions/verrous restent strictement identiques au gel fbb09642 ; les opérations préparées et leurs doses ne changent pas. Aucun test désactivé, aucune assertion d'admission retirée.

## Reprise

Compiler et qualifier le nouveau SHA, corriger tout rouge démontré, puis figer pour Oki. Préparation native : checkpoint 34. SDK Samsung/ART, recette Galaxy, GPS décalé et tuiles lentes restent ouverts. CV-SANTE-5 reste un raccord partiel documenté, pas une couverture inventée. Aucune APK utilisateur, clé, signature, permission, dépendance, version, secret, Release ou fusion Samsung/main.
