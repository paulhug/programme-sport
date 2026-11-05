# Confirmation Santé, détachement et sonde — preuves distinctes

**ed8ffaed7fa9bcd163950c39217cbcf16e4ce82c** : cinq tests frais PASS, zéro échec/erreur/ignoré ; deux classes exactes. Trois contre-épreuves utilisent le vrai AppModel, Repository et Room : accès refusé pendant la relecture, saisie/correction manuelle pendant cette lecture et correction dans l’intervalle précédant la vraie action SAVE. Le journal complet, la mesure corrigée et l’activité unique restent préservés. **Aucune régression de confirmation reproduite**, aucun correctif D51 spéculatif. Deux autres tests exécutent le nouveau helper de détachement après exception, réellement utilisé dans le renderer.

Le détachement possède un rouge sur le fragment exact de production avant correction, puis un vert et deux tests directs du helper : chaque retrait non fatal est tenté, première exception conservée avec suivantes suppressed, voisin préservé ; destruction finale et garde du callback tardif inchangées. Cette injection conditionnelle ne démontre ni exception native réelle ni cause du getMapAsync f220.

Sur ed8 : compilation AndroidTest et Lint exécutés, zéro erreur/98 warnings/8 hints, OS0, observateur clos, identités/XML uniques et frais, sources/SDK inchangés, gateTRUE. Les15/55/8 cas antérieurs ne sont pas rejoués ni additionnés à un total global.

**ea871246115174229b292e7d2d20b708a9c17e62** : compilation du nouveau NativeMapDisplayHypothesisTest et Lint exécutés sans erreur ; zéro JUnit, commande écran ou exécution GL demandé. Le premier collecteur comptait à tort trois tâches lintAnalyzeDebugUnitTest comme des tests : original gateFALSE et helpers gelés conservés. Le supplément corrige seulement cette classification, corroborée par commande/observer sans événement de test. Aucun rejeu ni assertion produit modifiée. La sonde émulateur-only demeure NON EXÉCUTÉE ; ses classifications futures ne vaudront pas verdict S21.

L’archive contient les originaux et rapports de chaque périmètre, avec leurs sources distinctes. Le full courant21ea et les jobs natifs restent d’autres preuves ; aucun résultat global ou matériel n’est anticipé.
