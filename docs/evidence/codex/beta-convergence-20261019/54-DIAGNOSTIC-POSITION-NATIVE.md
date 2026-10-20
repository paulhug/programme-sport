# Checkpoint 54 — position reçue, alignement natif intermittent

Parent : a2d7c3f78a8c61669f3cefd92be4200eea9500f9. Périmètre : contre-épreuve native bornée d’un défaut réellement exécuté. Aucun fichier de production, de test Kotlin ou de configuration de compilation du produit modifié dans l’arbre publié. La qualification hôte53 continue séparément ; aucune nouvelle campagne hôte entière n’est déclenchée par cet outillage.

## Constat démontré, attribution prudente

SHA **400f6fb2516a15380fee3254f56ab90ca60ebd0b**, run **39339708378**, job **118368213119**, terminé **failure** : compilation stricte, KVM/API34 et neuf tests plateforme effectivement exécutés. Huit réussissent, zéro ignoré ; `nativeMapRendersLatestInjectedAndroidFixAfterInterruptedCameraAndLifecycle` échoue en130879ms, catégorie `IllegalStateException`, dernière phase **MAP_FIRST_FIX**. Le contrôleur a reçu le point demandé ; la condition combinant cible caméra, projection aller-retour et marqueur rendu n’a pas abouti (`NativePlatformDurabilityTest.kt:246`, borne120s). Aucune preuve de deadlock. Ce résultat ne prouve pas que le cas rouge antérieur de786a45a4 était identique.

Reçu `52-RESULTAT-PLATEFORME.json`, artefact12230177233, ZIP SHA256 `0ba5b47921b21f32cb4230cd5da22c840ba3a3682ee636ef8cc5c896eb8e096c`. Bibliothèque, service, archives et guidage ne sont pas déclarés rouges sur la seule couleur de ce job ; les huit méthodes vertes et la campagne beta verte3e7e0bb1 restent à leurs SHA. L’intermittence de la position native demeure un obstacle à la stabilisation.

## Contre-épreuve publiée, pas une qualification déguisée

`tools/native-durability/probes/position-checks.patch` ajoute **17 lignes, zéro suppression** au seul test natif existant, dans le runner jetable. Les prédicats, assertions, géométries et délais restent byte-pour-byte dans leur code d’origine. Six indicateurs booléens, seulement à changement : caméra sur le point attendu ; projection cohérente ; marqueur attendu rendu ; style, source et couche présents. Aucune coordonnée, URL, valeur Santé ou message d’exception publié.

Le manifeste épingle le blob avant `03c63b9f88f18eca9b34e1d4fe411191a005a1d4`, le blob après `838381d6f304b0bf53a5894d0fc6c45c69de1e95` et le patch SHA256 `d6c00583ca38a447e1f25f05bd42c0899d255cf30ec1bf5c4147d809be33ff00`. `apply_position_probe.py` refuse un arbre suivi sale, un fichier différent, un mauvais digest, une suppression ou une modification hors de ce test. L’overlay ne change aucune branche ; il reste dans le checkout CI jetable, et son reçu dit `qualified_head:false`.

Commandes du workflow natif de ce commit :

```sh
python3 tools/native-durability/apply_position_probe.py --output build/reports/codex-beta-native/position-probe.json
./gradlew :app-ui:assembleDebug :app-ui:assembleDebugAndroidTest --max-workers=2 --dependency-verification=strict --no-daemon --no-build-cache --console=plain
python3 tools/native-durability/accelerated.py --campaign position-order --diagnostic-only --output build/reports/codex-beta-native
```

Préflight et vérifications KVM existants conservés. Trois instrumentations sur le même AVD possédé : raster et position dans la même instrumentation ; position seule ; archive Santé dense et position dans la même instrumentation. Cinq exécutions, trois méthodes distinctes ; pas de reprise du million de points ou des sauvegardes/restaurations coûteuses, ni répétition des33 tests bibliothèque/Outdoor. Chaque sélection est vérifiée ; les échecs restent rouges et les suivantes produisent leurs propres reçus. Maximum360s par paire,180s pour la position seule, aucune reprise infinie. Les frames de coroutines Kotlin sont maintenant reconnues sans publier leurs messages.

Même en succès, l’enveloppe dit **DIAGNOSTIC TERMINÉ, PAS QUALIFICATION DU HEAD**. L’APK produit provient du HEAD, l’APK de test comporte la surcouche épinglée ; ce diagnostic ne sera pas attribué à tort à un arbre source sans overlay. Il doit distinguer caméra/couche/données et un effet de précurseur avant tout correctif de production. Si le groupe ne reproduit pas, sa réussite ne ferme pas le défaut observé.

## Vérifications et suite

`python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **63 tests Python verts**. Tests ajoutés : portée et digests du patch, rejet d’un autre fichier/code modifié/suppression, confidentialité des booléens, source de coroutine et mode diagnostic jamais qualifiant, sélections d’ordre exactes. `git apply --check` et `--numstat` : patch applicable,17ajouts/0retraits ; le fichier Kotlin du dépôt n’est pas modifié. Contrôles CI/références/auto-déclenchement15workflows et assemblage/provenance verts. Ce sont des contrôles d’outillage, **aucune exécution ART de cette surcouche encore revendiquée**.

Le run hôte53 a passé compilation, contre-épreuve, ciblés, contrôles transport/visuels et transversales ; app-ui entière encore en cours à l’écriture. Suite : lire les booléens du diagnostic, reproduire le mécanisme précis, corriger minimalement puis recevoir le vrai code/test sans overlay. Samsung officiel, Galaxy et Gemma réel restent ouverts selon plan48. Aucune APK utilisateur, clé, permission, Preview, Release ni fusion.
