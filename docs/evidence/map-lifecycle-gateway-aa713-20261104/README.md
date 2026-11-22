# Cycle de vie, sonde et gateway HC — aa713

Source `aa713cc04c8182a8a2d0eb7a98b7b7f936ce0c48`, arbre `8f6d10243bdc14e92d0f1caf188f795fa151b1d4` : **15 tests frais PASS, zéro échec/erreur/ignoré**, cinq classes exactes. Compilation AndroidTest et Lint exécutés, zéro erreur/98 warnings/8 hints. Processus OS0, observateur clos sans cas inachevé, identités/comptes/JUnit uniques concordants et frais, source/SDK inchangés : gateTRUE. Sorties brutes et rapports, dont le XML Lint, archivés avec leurs empreintes.

Périmètres : trois nouveaux tests d’exceptions du vrai wrapper NativeMapLifecycle ; une régression existante du retrait SDK ; quatre cas Android LifecycleRegistry/requêtes sous SDK34/36 ; quatre cas de sonde RAM ; trois cas sous SDK34 du véritable AndroidBenchmarkHealthGateway avec un client HealthConnectClient contrôlé. Ces derniers exécutent pagination/requêtes UTC et origine exactes, absence de HR autorisée, révocation entre pages/après lecture et absence de distance distincte d’un vrai zéro. Les métadonnées de réponse utilisent le constructeur JVM du vrai SDK1.1.0 ; son invocation est confirmée au runtime.

Les contre-épreuves lifecycle sur f220 donnaient deux échecs réels avant les finally, puis quatre cas CLI distincts verts. La campagne présente exécute leur réception intégrée avec le LifecycleRegistry réel, sans JNI. Les deux smokes Android (SDK isolé de88 et vraie Compose83d) et le harnais/sonde APP-HARNESS compilent ici ; ils ne sont pas exécutés par les JUnit hôtes.

Aucun rendu GL, callback natif, timing S21, processus Health Connect fournisseur, propagation montre ou réutilisation de tuiles hors ligne n’est qualifié ici. La trace active coûte du temps/RAM et ne doit pas être présentée comme performance non instrumentée. Le writer physique f220 reste rouge avant callback, reader non exécuté ; le run CI375a est séparé. Les55 tests D51 et les6692 E07 restent sur leurs sources, sans total composite.

Le XML Lint04fb précédemment conservé hors archive est joint en supplément, avec sa propre source et empreinte ; il ne remplace pas le rapport aa713 présent dans l’archive. Aucun original de qualification n’a été réécrit.
