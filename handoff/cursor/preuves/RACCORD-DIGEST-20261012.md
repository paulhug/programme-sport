# Preuve — raccord de l'empreinte sportive

12 octobre 2026, soir. Branche `cursor/android-convergence-2027`, commit `86ca44006d19924878d814db6b180fc6931abf1d`. Aucune APK. Aucune Release. Aucune fusion vers `main`. Aucune branche Mistral, Grok ou Claude modifiée. Aucune clé.

Le cycle 5 n'est pas rejoué. Les 39 tests du SHA `2e6cba8` avec la fixture du produit, les 12 tests d'admission, la compilation isolée de L-CL-05 et les deux démarrages d'émulateur restent ceux de `docs/cursor/PREUVE-CYCLE5-20261012.md`.

## Ce qui est raccordé

Source qualifiée : `2e6cba8acc3e7fcf65b050bd691ec587835d32d7` sur `mistral/sport-hardening-2027`. Verdict du cycle 5 : PRÊT À INTÉGRER sous conditions. SPORT-S-01 et SPORT-S-02 sont clôturés sur ce SHA seulement.

Fonction reprise, sans réécriture de l'algorithme : `SportDecisions.inputsDigest`. Elle vit dans le produit sous `engine-core/src/main/kotlin/com/programmesport/SportInputDigest.kt`, objet `SportInputDigest`. Le produit n'a pas reçu l'objet `SportDecisions` du laboratoire : ses types imbriqués ne sont pas le contrat `experience-2027/.../engines/SportDecisions.kt`.

Consommateurs réels :

- Aujourd'hui, l'accueil Entraînement et l'écran Coach appellent déjà `Coach.build`. Chacun retient une `ProposalStamp` (instant, empreinte, identifiants de plans). La retenue est en mémoire de processus. Elle n'est pas écrite dans le journal, les sauvegardes, ni les décisions stockées.
- L'aperçu de séance (`TrainingPreviewHost`) relit le journal à cet instant. Si l'empreinte diffère et que l'identifiant du plan fait partie de la proposition, `DecisionExplainer` fournit la phrase déjà écrite : « Décidée avant vos dernières données : elle sera recalculée. » L'écran `TrainingPreview2027` l'affiche. Aucun écran Compose du laboratoire n'est copié.

`ProposalFreshness.changed` compare avec l'instant de la proposition. Un appel plus tard avec la même photo du journal ne périme pas la proposition. L'horloge de l'écran n'entre pas dans la comparaison.

## Ce qui n'est pas raccordé

- `SportDecisions.of`, `ofMultisport`, et les fichiers moteur absents du produit (scènes, `RecoveryAdvisor`, programmes Hyrox, ponts assistant, etc.).
- Les écrans Compose du SHA `2e6cba8`. Le verdict dit qu'ils ne sont pas vérifiés.
- Le tip `de18852964b4a91d584811d20f1db32f64c089b1`. `git diff --stat 2e6cba8 de188529 -- '*.kt'` est vide. Le commit ajoute la fixture `run52-public-trek` et des documents. L'auteur annonce 1 549 tests. Cursor ne les a pas exécutés. Ce SHA n'hérite pas du verdict.
- `StoreLock`, L-GK-10 (`5720ba9b`), L-CL-07 (`2dbbe2a0`), L-CL-05 (`f7f97200`).

Les programmes, objectifs multiples, l'historique, la récupération, Samsung Health, Health Connect, les sauvegardes et les données personnelles ne sont pas réécrits. `Coach.build`, `Engine`, `SessionReducer` et le schéma du journal sont inchangés.

Limite : après un redémarrage du processus, l'empreinte n'est plus là. L'aperçu ne déclare pas une proposition périmée sans cette retenue. Un modèle de bibliothèque qui réutilise l'identifiant d'une proposition peut afficher la phrase si le journal a changé depuis. Le démarrage de séance compare toujours les pas de la prescription (`AppModel.start`) : une dose différente est refusée avec la phrase déjà en place.

## Tests exécutés ici

JDK 17, Gradle 9.6.0, `--dependency-verification=strict`. SDK hors dépôt (`/tmp/android-sdk`), `local.properties` non commité.

| Commande | Résultat |
| --- | --- |
| `:engine-core:test --tests com.programmesport.DigestCollisionsTest` | 4/4, 0 échec, 0,168 s |
| `:engine-core:test --tests com.programmesport.ProposalFreshnessTest` | 2/2, 0 échec, 0,046 s |
| `:experience-2027:test --tests com.programmesport.experience.engines.DecisionExplainerTest` | 3/3, 0 échec |
| `:experience-2027:test --tests com.programmesport.experience.training.TrainingEngineTest` | 10/10, 0 échec |
| `:app-ui:compileDebugKotlin` | BUILD SUCCESSFUL, 42 s pour l'ensemble de cette seconde commande |

Les 1 566 tests d'audit et les 1 549 annoncés par l'auteur de `de188529` ne sont pas cette exécution.

## Émulateur — diagnostic conservé, pas de nouveau démarrage

Les deux lancements du cycle 5 restent le diagnostic. AVD `outdoor34`, image `system-images/android-34/aosp_atd/x86_64`, émulateur 37.2.12, KVM présent. Les deux s'arrêtent après le streamer Bluetooth (« Hostapd main loop has stopped »). `adb` reste `offline`. Pas de `boot_completed`. Pas de bannière noyau malgré `-show-kernel`. Le système de fichiers hôte n'est pas ext4 (QuickbootFileBacked désactivé). Aucun de ces deux lancements n'est refait.

Seul système installé : `android-34/aosp_atd/x86_64`. Une autre image demanderait un téléchargement. Il n'est pas fait.

Les 10 instrumentés Outdoor ne partent que si les deux conditions sont vraies : `adb devices` montre l'état `device`, et `adb shell getprop sys.boot_completed` vaut `1`. Ensuite seulement `:app-ui:connectedDebugAndroidTest`.

Pistes non exécutées :

1. Un prochain essai, s'il a lieu, capture la série invitée (`-show-kernel -qemu -serial file:…`) et s'arrête s'il n'y a toujours pas de bannière noyau. Ce n'est pas une répétition de `-gpu off` ni de `-wipe-data -gpu swiftshader_indirect`.
2. Un appareil qui atteint déjà `boot_completed` peut lancer les 10 tests. Ce cycle ne produit pas d'APK.
3. Tant que ces conditions manquent, la preuve disponible reste JVM et `compileDebugKotlin`.

## Transmission L-CL-05

Compilation isolée du cycle 5, SHA `f7f972007f3d82f3202de1fb8385cc72b61f54d8`, `:app-ui:compileDebugKotlin`, BUILD FAILED en 2 min 4 s.

Seules erreurs : `MainActivity.kt:532`, aucun argument pour le paramètre `open` de `LiveSessionBar` ; le lambda suivant est lu comme un `Modifier`. Signature au même SHA : `LiveSessionBar(badge, restRemainingSeconds, open, modifier = Modifier)`. `ExerciseAnatomyFigure2027.kt` ne produit aucun diagnostic. Le module ne compile pas. La branche Claude n'est pas corrigée. La fiche pour Claude et Mistral Audit est `handoff/cursor/preuves/L-CL-05-MAINACTIVITY-532.md`.

## Raccords préparés, non appliqués

| Lot | SHA | Geste préparé | Condition |
| --- | --- | --- | --- |
| L-GK-10 | `5720ba9bb1d18e797b0c277a9ee7f1fec4cc4244` | `LongRoutes2027` : la paire Monter/Descendre devient `ActionPair`. Citations R10 : espaces insécables. `PlaceSearch2027` : `SportIcons.Routes` | un verdict PRÊT À INTÉGRER qui nomme ce SHA |
| L-CL-07 | `2dbbe2a0cc58757830758e837d3cfae0749085a5` | hunk `ListRow` et `DesignSystemJourneyTest`. Pas le commit `6c470f24` | le même mot sur ce SHA |
| L-GK-02 | `50c70cfc` | aucun fichier. `StoreLock` n'existe pas dans le produit | — |
| L-CL-05 | `f7f97200` | aucun fichier. Le module ne compile pas | corrigé par Claude, puis un verdict |

Après ces deux reports qualifiés : rendus 360×200 et 411×100, clair et sombre. Pas avant.

## Prochaine étape

Mistral Audit peut nommer `de188529` ou le laisser hors verdict. Cursor ne l'intègre pas sur l'annonce des 1 549 tests. Les écrans du moteur et `SportDecisions.of` attendent un consommateur qualifié distinct de l'empreinte. Les instrumentés Outdoor attendent `boot_completed`. Claude et l'audit ont la preuve `MainActivity.kt:532`.
