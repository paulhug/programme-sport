# Checkpoint 56 — gate hôte vert et diagnostic GeoJSON borné

Parent : 60aef0acc4fa83e96d9572d297e4433a1cf82662. Mission : achever les raccords existants, qualifier sans affaiblir les garanties. Aucun produit ni source de test Kotlin modifié par ce checkpoint. Aucun moteur, journal, GPS, permission, dépendance ou contrat persisté créé.

## Preuves acquises

Gate hôte au SHA **a2d7c3f78a8c61669f3cefd92be4200eea9500f9**, run39343883416 /job118371718964 : compilation stricte production, tests hôtes et sources instrumentées réussie ; **3564 cas /565 classes, zéro échec, erreur ou ignoré**, dont1375 app-ui. Classement par runners déclarés :1235 Robolectric,2329 JVM/JUnit. Reçu détaillé `53-RESULTAT-HOTE.json` avec chemins des classes et artefact/digest. Ce résultat appartient à ce SHA, pas au futur HEAD. Les sources Kotlin du futur checkpoint restent identiques à celles de ce SHA ; ceci ne constitue pas une nouvelle exécution Android.

Diagnostic natif au SHA **60aef0acc4fa83e96d9572d297e4433a1cf82662**, run39347270838 /job118382787847 : boot KVM et compilation stricte des fixtures debug réussis. Trois instrumentations dans le même AVD jetable, cinq exécutions : **4 vertes,1 rouge**, zéro ignoré. Raster puis position : raster passe, position dépasse la borne existante après MAP_FIRST_FIX. Position seule et Santé dense puis position passent. Reçu `55-RESULTAT-ORDRE-NATIF.json`. Les six booléens du rouge confirment caméra/projection/style/source/couche présents et corrects, mais marqueur rendu absent. Dépendance d'ordre reproduite, mécanisme encore non établi. Ni deadlock ni cause de production affirmés. La preuve native verte historique3e7e0bb1 ne ferme pas ce défaut.

Le nettoyage conditionnel du seul .NET inutilisé sur runner jetable a libéré de8516669440 à14683557888octets ; les refus de boot précédents sont résolus pour ce run. Aucun SDK Android ni donnée applicative supprimé.

## Delta diagnostique

La surcouche épinglée du seul test ajoute deux booléens : le point demandé est-il présent dans `GeoJsonSource.querySourceFeatures`, et le contrôleur possède-t-il encore ce point ? Ils complètent les six indicateurs, sans publier coordonnées, URLs, messages ou archives. Aucun prédicat, assertion, délai ou code de production modifié. Patch/blobs/digest mis à jour dans `tools/native-durability/probes/position-checks.json` ; contrôle d'application sans report flou conservé. L'exécution reste explicitement **diagnostique, non qualifiante**, même si elle devient verte. Les trois séquences restent identiques ; aucun sleep ajouté.

Commandes locales réellement exécutées : `python3 -m unittest discover -s tools/native-durability -p 'test_*.py'` : **69 tests Python verts**, dont décodage des huit booléens et rejet des marqueurs contenant d'autres informations. Ce ne sont pas des tests Android. Contrôles d'assemblage et de chaîne CI également exécutés avant publication. La nouvelle surcouche doit encore compiler et être exécutée dans Actions ; pas de SDK/ART/KVM local exploitable.

## Reprise et limites

Prochaine action : comparer présence du point dans la source et présence à l'écran après raster ; identifier le mécanisme avant toute correction produit. Si source absente, examiner la publication et les générations de style ; si source présente, examiner rendu/style natif et isolation de la fixture raster. Ne pas changer caméra, délais ou critères pour masquer le rouge. Après correction établie : contre-épreuve d'ordre puis qualification du vrai HEAD sans overlay diagnostique.

Les raccords produit du cycle sont prêts pour la réception hôte au SHA indiqué ; la clôture native est bloquée par cette intermittence reproduite. Samsung officiel/AAR, Galaxy physique/GPU/GPS/Doze/TalkBack et poids Gemma restent non validés. Plan du jalon48 conservé ; aucune bêta prête, APK utilisateur, Preview, Release ou fusion annoncée. Oki peut vérifier les reçus sur GitHub ; aucune ancienne campagne à recommencer sur la seule base d'un changement documentaire.
