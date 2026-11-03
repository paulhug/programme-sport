# D46 — fond cartographique permanent, réception hôte

Patch final `fc68efa8`, base `eaacc6d4` : huit sources empreintées, identiques à la reconstruction du patch figé.
Exécution sur la source19 complète, avec correctifs30 et Coach/natif5, puis D46 ; aucun D47 ni cache500Mio.
Activation par défaut, arrêt volontaire persistant, notice et accès explicite aux archives régionales qualifiés.
Une archive READY couvre sa région ; en sortie, le fond activé prend le relais, y compris le cache disponible après perte réseau.

17 cas uniques acquis par étapes ciblées : MapLayers5, OutdoorLocation8, BackgroundPolicy4.
Première étape :16/17 PASS, avec un défaut réel de notice masquée sur l'écran bare.
Après correction : les quatre BackgroundPolicy PASS ; les treize autres succès sont conservés sans rejeu.
Dernière extension : seule méthode READY/sortie/perte réseau PASS, source finale fc68,3m49s ; elle remplace sa précédente exécution dans le compte unique.
Ces17cas ne sont pas présentés comme une campagne complète unique sur un SHA publié.
Compilation AndroidTest Kotlin PASS aux étapes finales ; aucun de ces tests natifs n'a été exécuté.

Cache SDK raster maintenu à200Mio ; source OSM raster et défaut IGN de la baseline conservés.
Aucune APK, mesure physique S21+, preuve de pixels/latence réelle ou visa final déduits.
Root reçoit ces huit sources exactes puis qualifie séparément la candidateA stabilisée.
