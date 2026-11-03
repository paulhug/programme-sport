# CW065 — campagne dynamique MapLibre D20

Cette campagne ajoute les scénarios du complément Claude du 03/11. Les deux C10 statiques déjà réussis sur le vrai S21+ à `f17f51a6` restent acquis et ne sont pas rejoués ici. Aucun transport, cache, plafond de concurrence, service ou permission de localisation n'est changé.

## Admission

Utiliser une source propre figée contenant `NativeMapDynamicPerformanceDeviceTest`, avec une paire D20 app/test concordante, signée par la clé Debug existante et contrôlée selon les gardes D20. Le couple installé `f17f51a6` ne contient pas ces méthodes. Sa mise à jour exige la recette locale de mise à jour isolée revue par Work ; la recette de première installation « paquets absents » n'est pas une autorisation de remplacement. Aucun paquet personnel, compte, permission Santé/GPS, clé ou cache n'est à modifier.

Chaque invocation ciblée du runner existant `com.programmesport.adaptive.d20.test/androidx.test.runner.AndroidJUnitRunner` exige :

- `nativePlatformFixture=true`, `nativeD20IsolatedFixture=true`, `nativeSourceSha=<SHA40 figé>` ;
- `nativeMapRealOsmNetwork=true` (vrai transport OSM de production, opt-in requis) ;
- `nativeMapDynamicScenario=cw065-v1`, `nativeMapPixelCapture=true` ;
- `nativeMapDynamicRun=<identifiant commun nouveau>`, par exemple `cw065-20261103-a`.

Identité app/test, signature, UID, trois sources et marqueur sont revérifiés par la garde existante. Un répertoire de preuves déjà présent est refusé ; choisir un nouvel identifiant pour un rejeu réellement justifié, sans effacer la preuve précédente.

## Un seul groupe utile, dans cet ordre

1. `NativeMapDynamicPerformanceDeviceTest#sixtySecondFollowingThenFiveScreensAndThreeZoomLevelsWithPixels` : vraie page `NativeRouteMap`, choix OSM par son interface alors que le réseau reste désactivé, puis ouverture en ligne. Position publique synthétique, suivi réel pendant 60 s à 1,4 m/s avec un point toutes les 2 s ; aucun fournisseur GPS Android. Ensuite cinq largeurs de carte (deux demi-écrans tactiles par largeur), puis trois dézooms d'un niveau via le contrôle réel de la page. Vérification de la caméra native, pas déplacement par API pour simuler un geste.
2. Arrêter seulement l'app isolée D20 avec le banc existant, puis invoquer `#coldProcessReopenBaselineWithPixels` en nouveau processus. Cette méthode ouvre le même point public et écrit le témoin privé de comparaison.
3. Après retour terminal du runner, exécuter uniquement `am force-stop com.programmesport.adaptive.d20`, sans `clear`, réinstallation, suppression ou nettoyage. Invoquer ensuite `#reopenAfterActualProcessDeathWithPixels` avec le même SHA et identifiant. Le témoin exige PID distinct et début du nouveau processus postérieur à la fin de la première observation ; recréer l'Activity ne satisfait pas cette preuve.
4. Quand le banc dispose réellement d'une connexion cellulaire limitée et validée, invoquer `#externallyLimitedCellularFollowingWithPixels`, plus `nativeMapLimitedNetwork=true` et `nativeMapDeclaredLimitKbps=<limite externe réelle>`. Le test refuse Wi-Fi, VPN et absence de réseau cellulaire validé. Il ne commute aucun réseau et ne met pas lui-même une limite : la valeur fournie est déclarée par le banc, pas mesurée par le test. Sans cette condition matérielle, rapporter ce cas non exécuté au lieu d'inventer une 4G simulée.

## Témoins et verdict

Les PNG copient le rectangle de carte de la vraie fenêtre Android D20 via `PixelCopy`, et non `MapLibreMap.snapshot` ni l'écran global. Focus, fenêtre et absence de `FLAG_SECURE` sont vérifiés avant/après ; toute protection ou perte de focus fait refuser la capture, sans contournement. Cadence cible 500 ms, plus une image supplémentaire au premier callback SDK complet. Horodatages réels et plus grand écart sont conservés. Plafonds : 320 images et 192 Mio par invocation, espace libre initial au moins 256 Mio.

Preuves privées synthétiques : `no_backup/cw065-v1/<SHA>/<run>/<scénario>/` (`metrics.ndjson`, `pixels.ndjson`, PNG) ; témoin `reopen-baseline.json` dans le répertoire du groupe. Le banc peut les exporter depuis ce seul paquet D20 après le terminal du test. Aucun journal sportif n'est exporté.

Les compteurs SDK, tuiles/HTTP et observations de file/réseau sont distincts des pixels. Le témoin passif ne garde que compte/somme/max, annulations, mémoire et saturation ; il est inactif hors mesure, ne conserve aucune URL/coordonnée et compte une seule fois après le CAS accepté de `MapLoadCenter.observe`.

L'hôte synthétique appelle le composant de production `NativeRouteMap` et ses commandes ; il ne qualifie pas la navigation complète jusqu'à Outdoor. Le temps d'ouverture commence après création de l'hôte et choix OSM hors ligne, juste avant l'autorisation du fond en ligne. Ce n'est pas une mesure de démarrage intégral de l'application. Comparer seulement des phases ayant la même origine temporelle ; le témoin de mort du processus prouve bien, séparément, le changement de processus et de mémoire.

**Un PASS d'instrumentation prouve l'admission, les gestes/suivi et la collecte ; il ne certifie pas à lui seul les seuils visuels.** Relire les PNG horodatés pour les trous de plus d'une seconde et le premier terrain visible. La cadence périodique de 500 ms seule ne peut prouver « moins de 300 ms » : utiliser l'image supplémentaire réellement capturée assez tôt, sinon conclure « précision insuffisante ». Les callbacks ne sont ni des pixels visibles, ni des FPS/GPU. Les métriques d'ouverture et de comparaison se recouvrent : ne pas les additionner.

En cas de premier refus ou délai dépassé, conserver le terminal et les preuves partielles. Ne pas changer le transport/cache pour verdir ce test. Si le S21+ tient les seuils, comparer version, densité et réseau au S25+ avant toute correction de production.
