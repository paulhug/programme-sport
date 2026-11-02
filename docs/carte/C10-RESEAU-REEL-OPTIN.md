# C10 — observation OSM réelle, opt-in seulement

Le cas `NativeMapPerformanceDeviceTest#openingThenRealPanAndPinchWithOptInOsmNetwork` utilise MapLibre et `GuardedTileRequest()` de production, sans réponse injectée. Le cas synthétique précédent reste inchangé. Aucun réglage de concurrence, cache, rendu, permission ou GPS produit ne change.

## Banc D20 ou profil Android secondaire jetable

Exiger un clone émulateur D20, ou un profil Android secondaire explicitement jetable sur S21+, package `com.programmesport.adaptive.debug`, marqueur privé `no_backup/native-durability-disposable` égal à `fixture-only`, et APK/application de test issus du même SHA. Ne jamais créer ce marqueur sur une installation personnelle ni effacer ses données. Ce test n'initialise ni ne réinitialise le journal.

Après installation autorisée sur ce clone/profil, démarrer un processus neuf (sans effacer les caches), puis exécuter une seule fois :

```sh
adb -s SERIAL shell am instrument -w -r \
  -e nativePlatformFixture true \
  -e nativeMapRealOsmNetwork true \
  -e class 'com.programmesport.adaptive.NativeMapPerformanceDeviceTest#openingThenRealPanAndPinchWithOptInOsmNetwork' \
  com.programmesport.adaptive.debug.test/androidx.test.runner.AndroidJUnitRunner
```

Sans opt-in OSM, le nouveau cas est ignoré. Sur appareil physique, ajouter `-e nativeMapDisposablePhysicalProfile true` et cibler le profil secondaire (`am instrument --user USER_ID` selon le banc). Le garde requiert alors aussi `UserManager.isSystemUser == false` : user0 physique est refusé, même avec les flags et le marqueur. Aucun profil ni permission ne sont créés par le test ; celui-ci doit déjà être explicitement jetable. Le package, le marqueur et `nativePlatformFixture=true` restent impératifs sur tous les bancs. Le point fixe public synthétique est 45/6, jamais une position personnelle. Les requêtes utilisent réellement OSM et exposent donc cette zone publique au fournisseur ; ne pas automatiser des répétitions ni un chargement massif. Aucun GPS n'est demandé ou simulé.

Le test attend une première tuile SDK et une frame complète, exige un HTTP200 réel, effectue le même pan et le même pinch à16pas que le cas synthétique, puis attend le repos. Il ne force pas des requêtes à rester pendantes. Un cache de session complet ne vaut pas preuve réseau et provoque un refus explicite. Chaque attente de mesure est bornée à60s, sans changement du délai produit.

Les rapports `native_map_real_osm_*` contiennent des compteurs, octets, durées et intervalles uniquement : aucune URL, coordonnée, image ni journal. `MapLoadCenter` fournit seulement les huit dernières observations ; les sommes file/réseau étiquetées `last_max8` ne sont pas des totaux ni des percentiles exhaustifs. Les compteurs `process_*` sont cumulatifs. Les métriques de transport/frames proviennent du SDK : première tuile SDK ≠ premiers pixels de fond visibles ; frame complète SDK ≠ alignement correct ; intervalles de callbacks ≠ FPS/GPU/temps de rendu écran. Relever également le résultat JUnit terminal ; un rapport partiel n'est pas un scénario vert.

## Complément manuel S21+, puis Galaxy cible

Sur installation synthétique explicitement jetable et même SHA, noter appareil/réseau sans adresse ni position :
1. Sans localisation : ouvrir Carte, observer premier fond réellement visible et carte utilisable, pan puis pinch ; relever diagnostics disponibles file/réseau et symptômes visuels.
2. Après consentement de localisation réel : activer le suivi, marcher60s, observer le fond et les gestes. Aucun faux GPS ne qualifie ce passage réel. Ne pas conserver de coordonnées ou de trace dans le reçu.
3. Fermer puis rouvrir au même endroit ; relever délai visible et nouveaux compteurs de requêtes, en distinguant retour dans le même processus et redémarrage à froid. Ne pas conclure cache disque depuis le seul compteur SDK.
4. Répéter manuellement sur Wi-Fi puis mobile seulement si utile au diagnostic. Aucun changement expérimental de concurrence/cache n'est inclus dans ce lot.

Qualification sur base `41c9ee83f9bbb23df1a5c75467c333c2a404b829` : `:app-ui:compileDebugAndroidTestKotlin` strict/offline, SDK Samsung officiel, worker1 et verrou `flock`, BUILD SUCCESSFUL en20s. Le cas synthétique/imports/garde est resté identique octet pour octet. Aucun transport ADB local disponible : compilation seulement, aucun test exécuté. Après revue, la garde a été étendue au profil Android secondaire explicitement jetable (opt-in séparé), puis la seule compilation AndroidTest a été répétée avec succès en1m32s (source docs/test `54141055d` +garde corrigée, dépendances Android nécessaires recompilées) ; aucun run natif. Aucun résultat natif, réseau réel, fluidité S21/Galaxy ou objectif « moins de2s » n'est revendiqué par une compilation réussie. Référence : `DIAGNOSTIC-CARTE-LENTE-20261102.md` ; ses causes restent des hypothèses jusqu'aux mesures.

APK de référence41c9 : version59/nom historique `0.48.1-cw029`, **INTERNE**, identifié par SOURCE_REVISION complet ; aucune installation sur profil personnel. La prochaine livraison propriétaire convenue devra avoir un code supérieur à59 et un nom distinct. Reçu Debug : `../evidence/internal-debug-41c9-20261102/README.md`. **D10/C10 natif : NONE** pour ce lot préparatoire.
