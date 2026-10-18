# Intégration Codex — Sport 51, G51, L-CL-24

18 octobre 2026. Livraison de code **en attente de qualification Kotlin/Android**. Branche exclusive : `codex/integration-sport51-g51-lcl24-20261018`. Aucun APK, changement de version/signature, modification de CI ou fusion.

Base exacte : `f7602b1ae0a0705beafe95e2b8e7e75894ad93c7`. Destination de la PR : `work/substantial-convergence-20261017`. Commit de code publié : `dbf91c6c9e53e54a70d1382109e11773db7f7b39` ; PR [#99](https://github.com/paulhug/programme-sport/pull/99). Le commit suivant ajoute uniquement cette identification et l’inventaire, sans modifier le code. Ni Work ni Samsung ni les branches des contributeurs ne sont modifiées.

## Mandat et références

Implémenter les trois raccordements Android, en préservant Santé, Sport 48/49B, G49, le GPS, le journal, les sections hors ligne et Après la sortie.

- Sport 50 puis **Sport 51** : laboratoire PR #11/#13, référence successive `064650597465907c6feab989bff59f2fe30bce9e`. Contrats `docs/contracts/SPORT50-DUREE-ACTIVE-MISTRAL.md` et `docs/contracts/SPORT51-CONSOMMATEURS-MISTRAL.md` du laboratoire.
- G50 puis **G51** : laboratoire PR #12/#14, référence successive `417dac210f0ab40a269198387213b499179598a6`. Contrats `docs/grok/G50-WORK.md` et `docs/grok/G51-WORK.md` du laboratoire.
- L-CL-24 : **seul** snapshot admis `0cbe3338919956a701578fea3e5f07c14a7035e1` du dépôt Android ; aucune modification Claude ultérieure importée.

## Code produit et accès existants

**Journal et Sport.** `Activity` conserve tous les états Work, `corrected`, les positions des anciens paramètres et les anciens champs. Ajout final des champs optionnels `activeDuration` et `effortContinuity`. Les anciens JSON restent lisibles sans migration destructive. Le journal GPS publie le temps écoulé intact et les secondes de déplacement réellement mesurées, avec provenance. Pauses et lacunes sont distinctes. Une fusion ne transforme pas une lacune ou une pause en continuité ; conflits de durée active et corrections manuelles, y compris effacement explicite, sont conservés.

`ActiveDuration`, `EnduranceProgress`, les séances à la demande, `Engine.contribution`, `CoachRecovery`, `MultisportProgress` et `GoalProgress` utilisent les références admissibles. La sortie longue conserve la preuve Work par effort principal confirmé et peut utiliser une nouvelle continuité réellement attestée ; une sortie avec pauses, même mesurées, ne devient jamais une course continue. Une assertion du laboratoire qui autorisait précisément ce raccourci a été remplacée par deux contre-épreuves : refus avec pauses, admission de la même durée attestée continue. Aucun test ignoré.

Les types purs `MultisportJournal` et `MultisportContract`, dépendances de Sport 51 absentes du socle, sont raccordés aux `Activity.targets/sets` existants : aucune seconde persistance ni second moteur. Reconstruction des phases principales seulement, dans l'ordre de prescription ; échauffement et retour au calme ne deviennent pas des phases réalisées de progression. Les disciplines inconnues ne produisent aucun fait.

Accès : détails du journal sportif et reçu Après la sortie ; progression d'endurance ; choix des séries de discipline depuis la progression/Coach. Les détails affichent durée active mesurée et raison d'admissibilité séparément du temps écoulé. Les séries de discipline portent explicitement l'unité seconde, distincte de l'unité et de la cible globale de l'objectif. Aucun changement de navigation Coach.

**Outdoor.** `RouteNetworkRank` sépare sentier, chemin, voirie carrossable et inconnu. `RouteMath` conserve les catégories de lieux ajoutées dans Work. `RouteVariantSearch` est exécuté par le vrai `RouteService`, appelé par le contrôleur et MapLibre existants : deux sondes séquentielles au maximum, 12 s par sonde/20 s par corridor, aucune relance HTTP implicite sur ce chemin. Annulation propagée et socket `MapHttp` déconnectée. Refus HTTP 400 typé sans texte sensible. Pas de géométrie de secours. Pour un tronçon, les deux variantes distinctes réellement reçues restent sélectionnables ; pour plusieurs tronçons, le choix réel de chaque tronçon est assemblé par `RouteSegments` existant, sans combinaisons fictives. Au-delà de quatre tronçons, une seule sonde par tronçon ; au-delà de seize, refus. Le cache des tronçons conserve la variante choisie, pas toute la comparaison ; une réutilisation peut donc ne proposer que ce choix conservé.

Accès : planificateur existant et détails terrain ; lecture de la nature réelle ajoutée au composant `RouteTerrainDetails`. L'altimétrie indisponible reste inconnue. Les données synthétiques des tests ne sont pas des mesures IGN.

**Illustrations.** 63 fichiers de production du snapshot admis intégrés exactement : registre, poses, solveur, matériel et peintre. Les hôtes existants des fiches/vignettes/parcours consomment déjà ce registre. Répartition exacte : **80 AUTHORED, 5 GUIDE, 40 LEGACY, 76 NONE**, dont **44 nouvelles admissions**. Aucun NONE affiché comme image. Verrou de rendu et ses données importés, assertions de distribution renforcées dans les tests JVM et l'hôte Android.

`admission-lcl24.json` inventorie les 44 admissions et les SHA-256 des 63 fichiers de production. `tools/check_lcl24_admission.py` vérifie l'identité avec le snapshot, la répartition et l'égalité poses/admissions. Ce contrôle ne prétend pas exécuter le rendu Kotlin ni refaire la revue visuelle. Une future évolution doit repasser par admission avant mise à jour du manifeste.

## Contrôles réellement exécutés

- `git diff --check` : succès.
- `python tools/check_lcl24_admission.py` : succès, sortie dans `admission-execution.txt`.
- `python tools/check_ci_supply_chain.py` : succès, 13 workflows, zéro constat ; `controle-ci.log`.
- `python tools/check_workflow_refs.py` : succès, 13 workflows ; `controle-refs.log`.
- `python -m unittest discover -s tools -p test_check_repository.py` : **15 exécutés, 14 réussis, 1 erreur d'environnement**. Le test d'exception ZIP historique demande l'objet Git `2e9bd540312c2b9fcf2af884f186275debcec298`, absent du checkout reconstitué ; aucun échec contourné. Journal `tests-python.log`.
- Gradle 9.6.0/JDK 17, `:engine-core:compileKotlin --offline --dependency-verification=strict --no-daemon --no-build-cache --console=plain` : **échec avant compilation des sources**, dépendances hors cache ; `compilation-socle-02.log`.
- Même tâche sans `--offline` : **échec avant compilation**, HTTP 403 sur Google Maven/Maven Central, notamment serialization 1.9.0 et stdlib 2.4.20 ; `compilation-en-ligne.log`. Aucun changement de verrouillage, version ou vérification de dépendances pour forcer un résultat.
- `bash tools/v2/harness.sh test` : arrêt préalable, JAR Kotlin 2.4.20 absent ; `tests-rendu.log`. Aucune réinstallation répétée.

Les essais Gradle ont utilisé `JAVA_HOME` JDK 17 restauré, `ANDROID_HOME=/workspace/sport-sdk/android-sdk`, `ANDROID_USER_HOME=/workspace/sport-android-user`, `GRADLE_USER_HOME=/workspace/sport-build/gradle-home`, `SPORT_TEST_JAVA_HOME` JDK 21. Le message analytique Android sur le répertoire personnel est accessoire ; les échecs terminaux sont les résolutions de dépendances ci-dessus.

## Tests écrits ou adaptés, NON exécutés ici

- `ActiveDurationTest` et `ActiveConsumersTest` : décisions Sport 50/51, multisport, reprise et objectifs ; appels nommés adaptés aux constructeurs Work.
- `ActiveDurationIntegrationTest` : vrai enregistreur/journal relu, pauses sans liaison artificielle, JSON historique, provenance, correction à null et conflits de fusion.
- `OutdoorJournalJourneyTest` : vrai dépôt Room et source locale chiffrée, dose Coach limitée aux dix secondes mesurées après trois heures de pause ; réouverture du dépôt, activité identique et journal valide.
- `RouteNetworkRankTest`, `RouteVariantSearchTest` : classement et stratégie bornée du fournisseur.
- `RouteVariantTransportTest` : vrai service réseau avec transport synthétique, doublons, HTTP 400, annulation sans sleep, nombre réel de sondes et publication des deux variantes sans faux relief.
- `ActiveDurationUiTest` : vrai composant de détails du journal et vrai composant terrain Compose.
- `IllustrationRegister2027Test`, `ExerciseIllustration2027JourneyTest` et `AuthoredRenderLock2027Test` : distribution, disponibilité dans l'hôte réel, refus des non-admis et empreintes des rendus.

Aucune de ces suites n'est présentée comme compilée ou passée. **Aucune qualification JVM métier, Robolectric, réseau réel, GPS réel, KVM ou Galaxy n'a été obtenue pour ce patch.** Les contrôles Python ne remplacent pas ces validations.

## Reprise rapide, sans APK

Dans un runner possédant les dépendances officielles et le SDK attendu, sur le SHA exact de cette PR :

```sh
./gradlew :engine-core:test --tests com.programmesport.ActiveDurationTest --tests com.programmesport.ActiveConsumersTest --tests com.programmesport.ActiveDurationIntegrationTest --tests com.programmesport.RouteNetworkRankTest --tests com.programmesport.RouteVariantSearchTest --tests com.programmesport.OutdoorJournalContractTest --tests com.programmesport.OutdoorRecordingJournalTest --dependency-verification=strict --no-daemon --no-build-cache --console=plain
./gradlew :exercise-visual-2027:test --tests com.programmesport.visual.IllustrationRegister2027Test --tests com.programmesport.visual.AuthoredRenderLock2027Test --dependency-verification=strict --no-daemon --console=plain
./gradlew :connectors:testDebugUnitTest --tests com.programmesport.RouteVariantTransportTest --dependency-verification=strict --no-daemon --console=plain
./gradlew :app-ui:compileDebugKotlin :app-ui:compileDebugUnitTestKotlin --dependency-verification=strict --no-daemon --console=plain
./gradlew :app-ui:testDebugUnitTest --tests com.programmesport.adaptive.ActiveDurationUiTest --tests com.programmesport.adaptive.OutdoorJournalJourneyTest --tests com.programmesport.adaptive.ExerciseIllustration2027JourneyTest --tests com.programmesport.adaptive.RouteItineraryJourneyTest --dependency-verification=strict --no-daemon --console=plain
```

Puis seulement élargir aux régressions Sport 48/49B, Santé et Outdoor existantes. Ne pas lancer de construction APK ni de workflow de signature pour cette reprise. Les workflows présents imposent des branches particulières ; aucun n'a été modifié ou lancé sur Samsung pour contourner cette restriction.

## État, dépendances et relais

**Prêt à examiner sur GitHub :** code des trois raccordements, preuves d'admission, tests et commandes de reprise. **Pas prêt à fusionner :** compilation et suites métier/Android non qualifiées. La PR doit rester en brouillon jusqu'aux résultats du runner correctement équipé. Risque résiduel explicite : erreurs de compilation, incompatibilités ou assertions de régression encore possibles malgré la revue statique.

Dépendance immédiate : accès autorisé aux dépôts Maven et environnement Android complet ; aucune intervention parallèle de Work sur ces raccordements nécessaire. Aucun message envoyé à un autre agent.

Relais Claude : relire les libellés durée écoulée/durée active et le statut de continuité dans les détails d'activité ; la distinction sentier/chemin/inconnu dans les détails d'itinéraire ; les séries de discipline exprimées en secondes ; vérifier les 44 démonstrations dans les fiches/parcours aux grandes tailles de texte. Les ressources réellement consultables sont les poses JSON, le registre et les composants existants ; aucune nouvelle capture, maquette ou validation Galaxy n'est revendiquée.

**Prochaine action concrète :** exécuter les cinq commandes ciblées ci-dessus sur le SHA publié, corriger tout échec démontré sur cette seule branche Codex, puis sortir la PR du brouillon. La mission fonctionnelle reste en attente de cette qualification ; la publication du patch ne constitue pas une réussite des tests.
