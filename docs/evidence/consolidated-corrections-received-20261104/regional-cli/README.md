# Vue générale régionale — fixture typée, sans changement du produit

Base full gelée :8f6d13628da50a0b129f45f19571873b9b79cd1a.
Patch test seul regional-overview-kind.patch :8c96ee8096d86596f72f6b8d8afae55a1ed1ea5975199763fac1606958be332d.

Le helper namedTile encodait tous les noms comme alpine_hut, y compris la vue générale auzoom12. La règle CW076 cache les POI outdoor avant13 ; une demande0 lit bien l’archive au minimum12, mais le faux refuge est ensuite masqué. Ce n’est ni un nom inconnu ni une corruption/index manquant.

La vue générale de cette fixture est désormais explicitement une localité town. Le helper garde alpine_hut par défaut pour toutes les tuiles détaillées. L’assertion originale [Vue générale] demeure identique, renforcée par kindtown et RoleSETTLEMENT ; les24labels détaillés sont vérifiés OUTDOOR_POI. Index12003, fenêtre25lectures, absencejointure, intégrité, surzoom, annulation et tous autres tests restent inchangés. Aucune règle de visibilité produit, notamment refuges≥13, n’est modifiée.

Preuve rouge : XML original du full réel,10tests/1échec. Rejeu vert : compilation KotlinCLI du seul test corrigé et du témoin de mort processus, contre les JAR engine/domain réellement construits par le full8f6, puis JUnitRegionalMapTest :10testsPASS/0échec. Les JAR/source témoin sont hashés avant et après ; aucun changement observé. Commandes, sortiesOS et classes exactes sont conservées. Les chiffres de durée/logs sont des témoins hôte, pas des mesures appareil.

Aucun Gradle concurrent ni modification centrale. Aucun fichier production modifié. Root réceptionne et applique seulement après clôture du full gelé.

Complément d’agrégation : case-identities.json et case-identities.txt contiennent les dix identités class#method découvertes par JUnitDescription sur la classe corrigée compilée. Ensemble identique aux dix cas du XML rouge original, aucun doublon ; découverte seule, zéro nouveau test exécuté.
