# Preuves du lot de production après lot 4

[Entrée Claude](../../EXPERIENCE-2027-PRODUCTION-RESERVE.md), [rapport](../../GALAXY-0460-LOT5.md).

| Preuve conservée | Portée exacte |
| --- | --- |
| `production-jvm.xml` | 8 cas uniques, moteurs/scénarios/bridge d'outil réels sous JVM ; pas Android physique |
| `profiler-jvm.xml` | 4 contre-épreuves du journal de phases ; horloge/écriture contrôlées, pas timing SQLCipher |
| `production-python.txt` | 8 cas uniques : tous les IDs/variantes/sources, déterminisme, source périmée, reçu/artifact/HTML et échappement |
| `phases-python.txt` | 4 contre-épreuves de collecte, refus de payload/coûts/complétude invalides, cause native conservée |
| `validation.json` | Commandes, hashes des rapports/logs, échecs initiaux, compilation et frontières ; aucun nombre des lots anciens ajouté |
| `browser-limit.json` | Syntaxe JS contrôlée, Chromium/rendu absent ; essai de téléchargement borné en échec |
| `index-scan.json` | Contrôle de l'index local au moment indiqué ; **pas un audit de toutes les refs/blobs distants ni de l'historique complet** |

Les quatre JSON générés de la réserve ont leur propre reçu et manifeste de sources. Ils sont
issus de l'export Kotlin exécuté, pas des XML ou d'un comptage manuel. Export et vérification
des 201 paquets effectués ; trois seulement publiés pour éviter de doubler toutes les sources.
L'inspecteur peut être téléchargé/ouvert hors ligne ; aucune affirmation de rendu Chrome,
Android, TalkBack, thèmes ou grand texte n'est produite par la vérification de syntaxe.

Compilation `compileDebugAndroidTestKotlin` réussie ; aucun assemble/package APK. SHA-256 des
deux APK internes du **lot 4**, constatés inchangés ici : application
`3cfd7b77f1794d7fe93fb7d7b553bbfec6d4332f823e3886acd2a2ec9b14795f`, test
`a96e6ac900c617c72d0435a139729010d39b390789312e642e15cf78cdefa173`.
Ils **n'exécutent pas le nouveau profiler** : ne pas les employer comme preuve de ce source nouveau.

Pas de campagne native nouvelle, mesure de la phase >600 s, Galaxy, vrais poids Gemma, données
personnelles, Actions, livraison ou adoption Claude. Les métadonnées de tests restent des preuves
de leurs seuls périmètres. La préparation peut être rejetée/remplacée librement.
