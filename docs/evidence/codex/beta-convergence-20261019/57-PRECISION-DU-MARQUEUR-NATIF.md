# Checkpoint57 — géométrie tuilée et vraie qualification sans overlay

Parent6487f9e53d2cb88cbd74e0e11f6288723e8114af. Périmètre : test natif, son inventaire et ses preuves. **Aucun code de production modifié** : ni caméra, GPS, source canonique, durée de fraîcheur, données persistées, sécurité ou dépendance. Les P1/P2 fonctionnels des checkpoints41–50 et le gate hôte3564cas au SHAa2d7c3f7 restent acquis pour leurs sources, sans attribution automatique au prochain HEAD.

## Défaut démontré du prédicat de test

Le test cherchait bien un élément rendu au pixel de la position attendue, mais exigeait ensuite que les coordonnées de sa géométrie interrogée soient égales au GPS à1e-7degré. Cette géométrie n'est pas le GeoJSON initial : dans le SDK **déjà utilisé13.6.1**, `FeatureIndex` appelle `convertFeature`, puis `convertGeometry` reconstruit latitude/longitude à partir de points entiers `Point<int16_t>` dans une tuile d'**extent8192**.

Sources réellement consultées, commit SDK **c7506d6aff3800e946f89e1a51432fc22d1a6534** (tagandroid-v13.6.1) :

- [feature_index.cpp](https://github.com/maplibre/maplibre-native/blob/c7506d6aff3800e946f89e1a51432fc22d1a6534/src/mln/geometry/feature_index.cpp) : conversion des éléments intersectant la requête rendue.
- [geometry_tile_data.cpp](https://github.com/maplibre/maplibre-native/blob/c7506d6aff3800e946f89e1a51432fc22d1a6534/src/mln/tile/geometry_tile_data.cpp) : reconstruction depuis les coordonnées entières.
- [constants.hpp](https://github.com/maplibre/maplibre-native/blob/c7506d6aff3800e946f89e1a51432fc22d1a6534/include/mln/util/constants.hpp) :8192.

Reproduction numérique Python réellement exécutée avec le point synthétique existant : zoom14/15, écart0,043838m ; zoom16,0,031142m ; zoom17/18, moins d'un centimètre. L'ancien prédicat rejette14–16 et accepte17–18. Reçu `57-PREUVE-QUANTIFICATION.json`, **calcul numérique, pas instrumentation**. La différence de timing du cadrage peut donc produire un faux rouge sans déplacement incorrect du marqueur. Le lien exact avec le rouge d'ordre reste à vérifier dans les prochains booléens natifs.

**Rectification de lecture des reçus55/56 :** `marker_matches=false` ne prouve pas l'absence du marqueur ; il peut rejeter une géométrie présente mais quantifiée. De même, `source_matches` dans la surcouche56 réutilise cette égalité et ne démontre pas une source vide. Ne pas tirer de conclusion de publication GeoJSON manquante à partir de ces seuls booléens.

## Correction et garanties conservées

`NativePlatformDurabilityTest.kt` conserve la requête native au **pixel de projection du GPS attendu**, impose un zoom de fixture>=14 avant réussite, et compare la géométrie tuilée à **25cm maximum**. À cette latitude et ce zoom, une cellule SDK représente moins de22cm de côté ; l'erreur de demi-diagonale est inférieure à16cm. Il ne s'agit pas d'une tolérance sur la mesure GPS ni d'une correction de cette mesure.

Les contrôles du point exact dans le contrôleur, de la cible caméra à1e-7degré, du retour de projection àmoins d'un mètre, des mises à jour rapides, du cycle pause/reprise, de l'image locale et de l'absence de réseau demeurent. Un marqueur absent, non ponctuel ou situé à plus de25cm échoue toujours. La borne120s n'est pas augmentée. **Aucun résultat fictif ni test ignoré.**

Nouvelle contre-épreuve ART écrite `nativeQueriedMarkerRejectsAnotherFixButAllowsSdkTileQuantization` : reconstruction SDK aux zooms14–18 ; ancien faux négatif explicitement démontré à14 ; rejet de null, d'un autre point éloigné et même d'un décalage de33cm, bien inférieur à l'accuracy synthétique4m. Cette méthode n'est pas annoncée exécutée avant résultat natif.

Trois booléens techniques dans le vrai test suivi distinguent désormais élément rendu présent / égalité historique1e-7 / écart<=25cm. Ils ne modifient pas le résultat et ne publient ni coordonnées, URLs, images ou archives. Le décodeur Python n'accepte que trois bits complets, sans payload libre.

## Exécution et reprise

Commandes locales réellement exécutées : `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **70Pythonverts** ; vérification assemblage/provenance/catalogue72décisions et CI/références/auto-déclenchement vertes. Aucun Kotlin/ART exécuté localement ; pas deSDK/KVM local exploitable.

Le workflow natif revient à **`--campaign beta`, sources exactes, sans appliquer la surcouche diagnostique**. Il sélectionne les six classes bibliothèque, les **dix** méthodes plateforme (neuf préservées+contre-épreuve), les lecteurs après force-stop et le banc Outdoor existant. Aucun ancien succès attribué à ce futur HEAD. Le gate hôte automatique qualifie également son propre SHA. Les surcouches54/56 restent archivées et refusent volontairement le nouveau blob : ne pas les appliquer avec un report flou.

Après résultat : vérifier l'ordre réellement exécuté raster→position et les trois booléens. `rendu=true/exact=false/25cm=true` établira directement le faux négatif de quantification dans l'exécution Android. Si aucun élément n'est rendu ou si l'écart dépasse25cm, le test doit rester rouge et l'investigation produit continue. Pas de correction caméra/padding ou de rechargement de style ajouté sur hypothèse. Samsung officiel, Galaxy/GPU/GPS/Doze/TalkBack et poids Gemma restent ouverts ; plan du jalon48 inchangé, aucune génération privée Preview autorisée par ce checkpoint.
