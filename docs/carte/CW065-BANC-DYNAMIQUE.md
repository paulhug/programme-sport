# CW065 — campagne dynamique MapLibre D20

## E07 — prochaine session limitée à préparation writer puis reader OFFLINE

Cette séquence remplace, pour la prochaine session, les quatre sélecteurs D50 ci-dessous. Les acquis source02a9 (`cold915ms`, `online868ms`, `hot89ms`) ne sont pas rejoués comme campagnes. Un writer neuf est nécessaire pour la source/run admise de la nouvelle paire : sa méthode garde son verdict froid réel, sans masquer un éventuel échec, et prépare le marker public exact pour le reader indépendant. Aucun C18, suivi, KeyInfo, hot ou reader en ligne supplémentaire.

Conserver toute l'admission D20, la paire réellement signée/source exacte, `--require-d50` et `d50_packaged=true`. Les quatre méthodes restent admissibles dans le vérificateur ; cela n'ordonne pas de les exécuter toutes. Après les prérequis Windows de [D20-CAMPAIGN-COMMANDS](../operations/D20-CAMPAIGN-COMMANDS.md), préparer sur le réseau autorisé puis appliquer le mode avion extérieurement, sans clear/réinstallation/purge ni nouvelle clé :

```powershell
$MapRun='e07-'+[datetime]::UtcNow.ToString('yyyyMMdd-HHmmss')
$MapSuite='com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest'
$MapArgs=$D20+@('-e','nativeMapDynamicScenario','cw065-v1','-e','nativeMapPixelCapture','true','-e','nativeMapRealOsmNetwork','true','-e','nativeMapDynamicRun',$MapRun)
& $Adb @Device shell am force-stop $App
& $Adb @Device shell am instrument -w -r @MapArgs -e class "$MapSuite#coldProcessReopenBaselineWithPixels" "$Test/androidx.test.runner.AndroidJUnitRunner"
# Conserver le terminal writer, y compris un FAIL ; ne pas conditionner le reader à son PASS.
& $Adb @Device shell am force-stop $App
& $Adb @Device shell cmd connectivity airplane-mode enable
& $Adb @Device shell svc wifi disable
& $Adb @Device shell svc data disable
& $Adb @Device shell am instrument -w -r @MapArgs -e nativeMapOfflineProcessReopen true -e class "$MapSuite#reopenAfterActualProcessDeathOfflineWithPixels" "$Test/androidx.test.runner.AndroidJUnitRunner"
```

Le reader natif exige la baseline complète et géographique du même SHA/run, une caméra authentifiée et un PID/une naissance postérieurs au writer. Sans baseline valide, il reste refusé/non exécuté, jamais promu PASS ; aucun ancien marker ne le remplace. Un échec froid peut coexister avec une baseline valide et ne conditionne pas ce reader indépendant.

Après le reader, le banc restaure son état radio initial selon sa procédure. Archiver les deux terminaux JUnit, marker, métriques, PNG et sidecars `opening-cache-observation.json` / `after-writer-cache-inventory.json` avant toute autre action. Le marker et les métriques ne contiennent que leurs petits noms/hash ; les JSON sont dans le même dossier de scène. Un statut diagnostic indisponible est une limite explicite, jamais un cache vide ou une preuve hors ligne. SDK inner execute0 reste exigé ; les outer bridge/cache-lookup callbacks, assets glyphes, mémoire et DISC sont distingués par compteurs sans URL. `sdk_local_backend_reachable` décrit le backend SDK local, pas une connexion OS : les témoins ConnectivityManager/mode avion restent séparés.

Les diagnostics FS/JNI commencent après la fermeture de la fenêtre mesurée et ne remplacent aucun oracle pixel/géographie/caméra/temps. L'inventaire post-writer est bien une lecture de métadonnées **avant la mort puis avant le chronomètre du reader suivant** ; aucun corps/checksum n'est lu ni préchargement explicite demandé. Il peut être partiel (limites/IO), n'est pas une photographie atomique des writers et ne décide jamais de l'admissibilité d'un cache. Les catégories des headers originaux et de la politique réellement livrée sont séparées ; les dates/ETag/URL/keys/payload ne sont pas exportés. L'ambient n'est réutilisable que si ses headers le permettent : les paquets D46 restent la garantie explicite hors ligne. Aucune durée fraîche n'est prolongée pour obtenir un vert.

### Sonde de création facultative — diagnostic, pas admission de performance

Sonde intégrée et qualifiée **sur hôte** dans `aa713cc04c8182a8a2d0eb7a98b7b7f936ce0c48`, sans correction native prouvée. Le pin matériel reste f220 (writer FAIL, reader non exécuté). **Aucun appel au banc le 5 novembre, ni nouveau GO** : tout lancement futur dépend du résultat CI, puis de l’accord et de l’épingle exacte de Root.

- **Normal** : argument absent ou `nativeMapCreationTrace=false` ; sonde nulle, protocole E07 inchangé.
- **Diagnostic facultatif**, uniquement si Root le demande : ajouter une fois `-e nativeMapCreationTrace true` au lancement déjà autorisé. Préflight, garde D20/debug, source app/test, signature, UID, marqueur et données restent inchangés. Aucun nouveau droit, cache, clé ou effacement.

Activée, la sonde ajoute des lectures d’horloge/Main et de petites allocations RAM dans la fenêtre : **pas d’admission de performance en mode normal à en déduire**. Les seuils et verdicts natifs restent inchangés, tous les FAIL sont conservés. Les buckets bornés `first/last/count` et `dropped` ne sont pas une timeline exhaustive. `APP_*` et `HARNESS_*` distinguent les callbacks ; aucun listener Surface/lifecycle n’est remplacé et aucune cause native n’est ainsi prouvée.

Le terminal `cw080_opening_setup_terminal` référence le JSON privé **après le seul timeout exact de création**, sous `java_creation_failure_diagnostic` (statut, chemin, taille, SHA256) :
`no_backup/cw065-setup-failure-v1/<SOURCE>/<RUN>/<SCENARIO>-<MONOTONIC>.json`.
Exporter uniquement ce fichier neuf et le terminal original par les moyens D20 admis. La trace exige l’option active ; des diagnostics Java peuvent déjà exister en mode normal. Sans ce timeout, aucun fichier de sonde n’est promis. `null`/UNKNOWN, `MAIN_TIMEOUT`, `ARTIFACT_UNAVAILABLE` ou données tronquées ne prouvent ni absence de vue ni zéro activité SDK. Aucune URL, caméra, coordonnée ou donnée métier exportée.

Aucun rejeu d’acquis : seule la sélection future fixée par Root s’applique.

## D50 — séquence de référence historique (supplantée par E07 pour la prochaine session)

L'admission complète reste obligatoire ; ajouter `--require-d50` au supplément `verify-d20-keystore-v2-artifact.py` et exiger `d50_packaged=true` sur la paire réelle. Après les prérequis Windows de [D20-CAMPAIGN-COMMANDS](../operations/D20-CAMPAIGN-COMMANDS.md) (`$Adb`, `@Device`, `$App`, `$Test`, `$D20`, `$Source` déjà vérifiés), employer un même run neuf pour baseline/reader/offline, sans clear, réinstallation ni purge. D50 : décès du processus <1s ; retour à chaud <300ms ; chaque fenêtre conserve10s et les mêmes témoins caméra/géographie/pixels.
```powershell
$MapRun='d50-'+[datetime]::UtcNow.ToString('yyyyMMdd-HHmmss'); $MapSuite='com.programmesport.adaptive.NativeMapDynamicPerformanceDeviceTest'
$MapArgs=$D20+@('-e','nativeMapDynamicScenario','cw065-v1','-e','nativeMapPixelCapture','true','-e','nativeMapRealOsmNetwork','true','-e','nativeMapDynamicRun',$MapRun)
function Invoke-D50($Method,$Offline='false') { & $Adb @Device shell am instrument -w -r @MapArgs -e nativeMapOfflineProcessReopen $Offline -e class "$MapSuite#$Method" "$Test/androidx.test.runner.AndroidJUnitRunner" }
foreach($Method in @('coldProcessReopenBaselineWithPixels','reopenAfterActualProcessDeathWithPixels')) { & $Adb @Device shell am force-stop $App; Invoke-D50 $Method }
& $Adb @Device shell cmd connectivity airplane-mode enable
& $Adb @Device shell svc wifi disable; & $Adb @Device shell svc data disable
& $Adb @Device shell am force-stop $App; Invoke-D50 'reopenAfterActualProcessDeathOfflineWithPixels' 'true'
```
Le banc archive les terminaux JUnit (exit0 seul n'est pas PASS), reçus et compteurs, puis restaure son état radio initial avant `Invoke-D50 'returnToSeenZoneInLiveAppWithPixelsBeforeThreeHundredMs'`. Le reader en ligne conserve la caméra publique ; seul le reader hors ligne accepté nettoie son document synthétique. Aucun acquis C18/suivi/KeyInfo n'est rejoué.

## CW080 — dernière caméra et lecture après vraie mort

La session S21+ source360 a acquis le suivi à 970/973 ms : **ne pas rejouer ce groupe acquis**. La baseline a échoué avec un fond réellement visible mais au zoom14, différent du15 attendu. Le maxzoom14 de la source vectorielle ne borne pas la caméra : les captures source360 au zoom17 montrent des features valides avant/après. L’application démarrait à14 puis cadrait une origine seule à15 ; un idle natif tardif au même centre pouvait réécrire14 après ce fit. Le contrôleur protège maintenant aussi le zoom demandé jusqu’à acquittement ou geste volontaire. Cette séquence est reproduite sur le contrôleur Compose réel en JVM ; elle n’est pas présentée comme une trace chronologique complète du téléphone.

L’ancienne fixture fraîche après mort ne pouvait pas démontrer la restauration d’une caméra utilisateur : elle recréait simplement les valeurs initiales. Le nouveau couple baseline/reader emploie l’API de restauration **de production** et le même store chiffré Outdoor, dans un dossier noBackup propre à la seule fixture D20/source/run. Il réutilise exclusivement la clé Outdoor déjà existante ; son fournisseur refuse son absence et ne génère aucune clé. Aucun document propriétaire, réglage de consentement ou cache n’est effacé.

Pour que des valeurs par défaut ne puissent pas simuler une restauration, la baseline publique commence volontairement sur `(45.0007,6.0014)`, zoom14.25, orientation37°, inclinaison0°. Ce n’est pas une acceptation rétroactive du14 historique. La caméra finalement observée et confirmée par PixelCopy avant/après est écrite chiffrée puis relue exactement avant la publication du marker. Le reader vérifie une vraie mort du processus, la source, le run, le contexte et les cinq nombres authentifiés avant de monter son premier MapView ; toute absence, corruption ou divergence est un refus, sans fallback sur des valeurs initiales.

Le chronomètre commence **avant** l’accès à la clé et la lecture/décryption de la pose. Ces opérations sont hors Main et leur durée est incluse dans les pixels/300 ms, pas retirée après coup. Le host Activity est déjà créé ; une garde refuse qu’il ait créé une MapView de préchauffage. La fixture ne déplace jamais ensuite la caméra SDK pour satisfaire l’oracle. Elle vérifie la caméra effectivement restaurée, la géographie et les pixels co-localisés dans le même ROI, les bornes source/dimensions, le style, le processus et les horodatages réels.

Nouveaux identifiants : `camera_contract=cw080-exact-last-camera-v1` et profil `omt-cw080-public-restored-camera-background-geography-v1`. Le profil et l’oracle historiques du suivi `(45,6,z15,nord)` restent distincts. Les cibles restent **strictement avant 1 000 ms** pour l’ouverture et **strictement avant 300 ms** pour la réouverture. Une baseline froide tardive mais réellement visible conserve son FAILED et son témoin pour la mesure indépendante après mort.

Rejouer seulement les sélecteurs `coldProcessReopenBaselineWithPixels` puis `reopenAfterActualProcessDeathWithPixels` de `NativeMapDynamicPerformanceDeviceTest`, avec un même SHA admis et un même run neuf. Entre les deux, Codex Test Local effectue la vraie mort du seul processus D20 selon sa recette existante, sans effacement/réinstallation ni purge des caches. Les valeurs source/run/processus du marker sont obligatoires. Après un reader réussi seulement, `forgetCamera(access)` retire ce seul document synthétique ; marker, métriques et PNG restent exportables, et `camera-cleanup.json` atteste le périmètre. Un reader rouge conserve ses données de diagnostic. Aucun KeyInfo, P4 ou suivi déjà acquis n’est redemandé.


## CW078 — collecte vectorielle et mesures indépendantes

La session S21+ source7a montre un fond OpenFreeMap vectoriel à 1 315 ms, après l’objectif maintenu de **1 000 ms**. Son FAILED historique reste conservé. Le profil `omt-public-45-6-effective-background-nonuniform-geography-v1` remplace le critère raster CW069 pour les prochaines collectes vectorielles, sans modifier la caméra ni les délais. Les paragraphes de calibration raster plus bas décrivent les preuves historiques, pas le nouveau profil.

Le profil vectoriel exige des pixels opaques, différents du fond effectif du style et non uniformes, selon les règles de CW076. Il exige **en plus**, avant et après PixelCopy, des features effectivement rendues des seules couches de source `experience-vector`, un style/fond identique et une caméra/dimension strictement inchangée dans la fixture. Les couches produit sont exclues de cette requête. Un loader, un marqueur ou du texte sans fond géographique ne suffit pas ; ni le callback SDK ni les HTTP ne remplacent les pixels. Le coût réel des requêtes géographiques natives est conservé dans le témoin. Aucun seuil numérique de couverture/variance issu du raster n’est transposé au vectoriel. Le profil raster et ses originaux restent séparés et inchangés.

Les reçus ajoutent `calibrated_basemap_visible`, `first_visible_basemap_pixel_*`, `basemap_visible_before_1000ms` et les témoins géographiques avant/après. Les anciens noms contenant `raster` restent des alias de compatibilité explicitement signalés, jamais une nouvelle prétention de raster. Les cibles restent strictes : callback positif **avant 1 000 ms**, et retour de zone connue **avant 300 ms**.

Une latence froide hors cible n’interrompt plus la collecte indépendante des gestes : son assertion reste à la fin et garde le test rouge. Le sélecteur baseline écrit d’abord son témoin si une géographie a réellement été observée dans la fenêtre complète, puis rend le FAILED de latence. Le banc conserve ce rouge et peut ensuite effectuer la vraie mort du seul processus D20 et lancer le reader séparément, sur le même SHA/run, sans effacement. Une fenêtre entièrement neutre ne crée aucune baseline « zone connue ». Le reader conserve le contrôle de vrai changement de processus, source/run, dimensions, 1 000 ms et 300 ms. Il ne faut pas arrêter la campagne indépendante au seul exit non nul de la baseline froide si son témoin valable est présent.

La préparation hôte du profil ne qualifie aucun nouveau PNG ni téléphone. Les originaux source7a ont été demandés pour contre-revue ; seule une nouvelle collecte physique établit les nouveaux délais. Aucun ancien FAILED n’est renommé PASS.


Cette campagne ajoute les scénarios du complément Claude du 03/11. Les deux C10 statiques déjà réussis sur le vrai S21+ à `f17f51a6` restent acquis et ne sont pas rejoués ici. Aucun transport, cache, plafond de concurrence, service ou permission de localisation n'est changé par le banc. CW-UX27-069 corrige le critère de pixels après le faux négatif source11 ; le rouge original est conservé.

## Admission

Utiliser une source propre figée contenant `NativeMapDynamicPerformanceDeviceTest`, avec une paire D20 app/test concordante, signée par la clé Debug existante et contrôlée selon les gardes D20. Le couple installé `f17f51a6` ne contient pas ces méthodes. Sa mise à jour exige la recette locale de mise à jour isolée revue par Work ; la recette de première installation « paquets absents » n'est pas une autorisation de remplacement. Aucun paquet personnel, compte, permission Santé/GPS, clé ou cache n'est à modifier.

Chaque invocation ciblée du runner existant `com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner` exige :

- `nativePlatformFixture=true`, `nativeD20IsolatedFixture=true`, `nativeSourceSha=<SHA40 figé>` ;
- `nativeMapRealOsmNetwork=true` (vrai transport OSM de production, opt-in requis) ;
- `nativeMapDynamicScenario=cw065-v1`, `nativeMapPixelCapture=true` ;
- `nativeMapDynamicRun=<identifiant commun nouveau>`, par exemple `cw065-20261103-a`.

Identité app/test, signature, UID, trois sources et marqueur sont revérifiés par la garde existante. Un répertoire de preuves déjà présent est refusé ; choisir un nouvel identifiant pour un rejeu réellement justifié, sans effacer la preuve précédente.

## Un seul groupe utile, dans cet ordre

Après source12, suivre la [reprise ciblée](../operations/D20-CAMPAIGN-COMMANDS.md) : continuité Five hors ligne puis ce groupe carte. L'admission CW069 et son unique clear ont déjà eu lieu ; AppModel1 et Five8 sont PASS. **Aucun nouveau clear**, ni entre ouverture/baseline/reader ni après, et aucun rejeu de ces neuf succès pour corriger la fixture. Exporter les preuves carte. Les parcours Library29+reader et Large2 source11 restent acquis sur leur source.

1. `NativeMapDynamicPerformanceDeviceTest#sixtySecondFollowingThenFiveScreensAndThreeZoomLevelsWithPixels` : vraie page `NativeRouteMap`, OSM préselectionné par son paramètre public `initialLayer` avant la première composition. Le réseau reste désactivé jusqu’au vrai clic « Afficher la carte ». Il n’existe aucune seconde vue préparatoire ni préchauffage du cache avant la mesure. Position publique synthétique, suivi réel pendant 60 s à 1,4 m/s avec un point toutes les 2 s ; aucun fournisseur GPS Android. Ensuite cinq largeurs de carte (deux demi-écrans tactiles par largeur), puis trois dézooms d'un niveau via le contrôle réel de la page. Vérification de la caméra native, pas déplacement par API pour simuler un geste.
2. Arrêter seulement l'app isolée D20 avec le banc existant, puis invoquer `#coldProcessReopenBaselineWithPixels` en nouveau processus. Cette méthode ouvre le même point public et écrit le témoin privé de comparaison.
3. Après retour terminal du runner, exécuter uniquement `am force-stop com.programmesport.adaptive.d20`, sans `clear`, réinstallation, suppression ou nettoyage. Invoquer ensuite `#reopenAfterActualProcessDeathWithPixels` avec le même SHA et identifiant. Le témoin exige PID distinct et début du nouveau processus postérieur à la fin de la première observation ; recréer l'Activity ne satisfait pas cette preuve.
4. Quand le banc dispose réellement d'une connexion cellulaire limitée et validée, invoquer `#externallyLimitedCellularFollowingWithPixels`, plus `nativeMapLimitedNetwork=true` et `nativeMapDeclaredLimitKbps=<limite externe réelle>`. Le test refuse Wi-Fi, VPN et absence de réseau cellulaire validé. Il ne commute aucun réseau et ne met pas lui-même une limite : la valeur fournie est déclarée par le banc, pas mesurée par le test. Sans cette condition matérielle, rapporter ce cas non exécuté au lieu d'inventer une 4G simulée.

## Témoins et verdict

Les PNG copient le rectangle de carte de la vraie fenêtre Android D20 via `PixelCopy`, et non `MapLibreMap.snapshot` ni l'écran global. Focus, fenêtre et absence de `FLAG_SECURE` sont vérifiés avant/après ; toute protection ou perte de focus fait refuser la capture, sans contournement. CW068 : le rectangle source reste celui de la seule carte D20, mais PixelCopy le réduit à 160 pixels de large (hauteur proportionnelle, bornée de 64 à 512 pixels). Les deux géométries sont enregistrées. La cadence cible d'ouverture est de 50 ms pendant la première seconde, puis 250 ms jusqu'à la fin des **10 secondes réelles d'observation** ; les autres phases restent à 500 ms. Un callback SDK complet peut déclencher une image supplémentaire, jamais un verdict de disponibilité. Horodatages de requête et de callback PixelCopy, et plus grand écart réel sont conservés. L'encodage PNG et les écritures sont différés après la phase mesurée (durée distincte dans le reçu), avec au plus 128 bitmaps/32 Mio retenus par phase. Plafonds globaux conservés : 320 images et 192 Mio par invocation, espace libre initial au moins 256 Mio.

Preuves privées synthétiques : `no_backup/cw065-v1/<SHA>/<run>/<scénario>/` (`metrics.ndjson`, `pixels.ndjson`, PNG) ; témoin `reopen-baseline.json` dans le répertoire du groupe. Le banc peut les exporter depuis ce seul paquet D20 après le terminal du test. Aucun journal sportif n'est exporté.

Les compteurs SDK, tuiles/HTTP et observations de file/réseau sont distincts des pixels. Le témoin passif ne garde que compte/somme/max, annulations, mémoire et saturation ; il est inactif hors mesure, ne conserve aucune URL/coordonnée et compte une seule fois après le CAS accepté de `MapLoadCenter.observe`.

L'hôte synthétique appelle le composant de production `NativeRouteMap` et ses commandes ; il ne qualifie pas la navigation complète jusqu'à Outdoor. Le temps d'ouverture commence immédiatement avant `setContent`, donc avant création/exposition du premier MapView et avant ses lectures disque/mémoire, même hors ligne. L’hôte Activity est déjà créé : ce n'est pas une mesure de démarrage intégral de l'application. La création de cette première vue et l'accès à son cache sont bien inclus dans le seuil de 300 ms. Les compteurs globaux de cache/HTTP et le témoin de chargement commencent au même point ; les listeners SDK ne pouvant s'attacher qu'après création, leur retard et cette couverture partielle sont explicites dans le reçu. Comparer seulement des phases ayant la même origine temporelle ; le témoin de mort du processus prouve bien, séparément, le changement de processus et de mémoire.

**Le nouveau PASS exige des pixels de raster observés avant 1 000 ms**, après avoir collecté toute la fenêtre de 10 s même si le SDK annonce sa complétude plus tôt. Le témoin final doit avoir été demandé dans les 500 dernières millisecondes de cette fenêtre : laisser simplement passer le temps après une seule image ne la valide pas. Le reader après vraie mort exige en plus un retour de la zone déjà vue avant **300 ms**. Le verdict prend l'horodatage du callback PixelCopy comme borne supérieure conservatrice ; les métriques gardent aussi la requête du premier témoin positif et le dernier témoin non confirmé. Le reçu et les PNG sont écrits avant les assertions : un échec conserve donc sa fenêtre de diagnostic.

Le critère CW-UX27-069 remplace la reconnaissance du seul beige `#F2EFE9`, qui rejetait la vraie carte détaillée source11. Dans le rectangle intérieur conservé (10-90 % en largeur, 10-85 % en hauteur), **tous les pixels** sont examinés. Les quatre quarts sont séparés aux axes médians de l'image. Dans chacun, au moins 60 % des pixels doivent être opaques et différer du fond renderer `#F0EEE5` au-delà de la tolérance de trois niveaux par canal ; la variance RGB de l'image doit aussi franchir le seuil calibré déclaré par `NativeOpeningRasterPixels.MIN_RGB_VARIANCE`. Les nombres de pixels, neutres, non neutres, opaques et la variance sont inscrits dans chaque reçu. Le seuil de variance est confronté aux PNG détaillés source11 et aux quatre réouvertures vides source8 ; une simple couleur de fond différente ne suffit plus.

La fixture reste l'ouverture OSM publique (45,6), **zoom15**, nord en haut, inclinaison0. `NativeRouteMap.fit` cadre une origine seule à15 après mesure de la vue ; le14 de son état initial est transitoire. Le reçu physique source12 `6606995432` a confirmé15 avant/après PixelCopy et exposé l'ancienne attente14 erronée. Cette correction concerne le prédicat de fixture, jamais la caméra produit ; le FAILED source12 reste conservé. Le banc lit la caméra native, la couche et les dimensions avant et après chaque PixelCopy, sans déplacer la caméra ni attendre une notification caméra. Le reçu conserve séparément le verdict pixel et la conformité de cette vue ; seul leur accord compte dans les délais. Tolérances numériques de comparaison : latitude/longitude <0,00001°, zoom/azimut/inclinaison <0,01 ; aucun seuil temporel n'est modifié. Les dimensions doivent rester stables pendant la copie et identiques entre baseline et reader. **Ce n'est pas un détecteur universel de terrain** : les images de pan/dézoom restent à revoir visuellement. La calibration rétrospective source11 qualifie le critère de pixels, pas sa caméra non enregistrée ni un nouveau PASS téléphone.

Les compteurs SDK/HTTP ne certifient ni la visibilité, ni les FPS/GPU, ni l'efficacité du cache. Les métriques `duration_ms` d'ouverture décrivent la fenêtre fixe d'observation et non le temps de chargement : utiliser `first_visible_raster_pixel_*` pour le retour mesuré. Les phases de gestes ne sont pas des temps isolés de transport.

Contrepreuve source8 : les 238 PNG originaux ont été relus sans nouveau test appareil. L'ouverture montre le raster entre 427 et 567 ms. Les quatre images des deux réouvertures montrent seulement le fond renderer et n'attestent aucun raster visible, malgré leurs PASS SDK. Leurs fenêtres s'arrêtaient à 415/525 ms : **aucun timeout natif réel de 1 s ou 10 s n'est déduit rétroactivement**. Les nouveaux seuils doivent encore être mesurés sur la nouvelle paire physique.

Source11, reçu physique `6605647676` et décision Claude `6605778181` : la carte détaillée est visible sur PNG#0008 au plus tard900ms, alors que le critère beige80% déclarait faux. Ce FAILED reste conservé ; il ne prouve pas une carte vide pendant10s. La fenêtre et la mesure manuelle ne sont pas réécrites en PASS automatique. Suivi/pans/dézooms, baseline et reader n'ont pas été exécutés après ce rouge. Le nouveau critère doit donc servir à une nouvelle campagne réelle, surtout au retour de zone connue avant300ms ; la configuration SDK effective de200MiB reçue sur11 ne suffit pas à qualifier ce retour.

En cas de refus ou de délai dépassé, conserver le terminal et les preuves partielles. La correction produit séparée prescrite par CW-UX27-068 suit le défaut visuel déjà reproduit ; aucune garde de consentement, permission ou seuil du test n'est assoupli pour l'admettre.

Le reçu distingue aussi le cache ambiant SDK réellement configuré (taille seulement après son callback de succès), les hits du complément privé sur disque et ceux de mémoire de session. Les deltas de hits sont mesurés par phase ; une remise à zéro ou saturation reste explicite et ne devient pas un faux zéro. Ces familles ne sont ni des requêtes HTTP réelles ni des pixels visibles. Les événements SDK de tuiles et les compteurs HTTP restent séparés ; aucun sdk_httpAttempt n'est interprété comme une mesure réseau.

Les anciennes mesures source8 commençaient après préparation/choix OSM : elles ne sont pas comparées directement à cette nouvelle origine avant création. La fenêtre est refusée si son premier échantillon n’a pas été demandé dans la première seconde ; un attachement tardif ne devient pas une fausse observation de dix secondes. Les gestes de déplacement/dézoom et le clic de consentement restent réels.
