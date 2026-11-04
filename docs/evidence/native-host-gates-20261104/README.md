# Réception des contrôles hôte natifs — 4 novembre 2026

Application inchangée, source candidate `0d563e4055e755179016c2ff5bf0a2ca6112f095`. Deux outils reçus après revue indépendante : validation JSON des reçus C14/C18 et supplément APK/DEX exigeant KeyInfo v2 plus les trois sélecteurs C14/C18/CW076.

Exécution root après réception : **9 tests JSON et 25 tests du supplément réussis**. Fixtures exclusivement synthétiques ; aucun APK réel inspecté, aucune exécution Android, authentification physique, métrique FPS ou visa déduit. La revue a conservé ses contre-épreuves rouges (UTC sans heure, entier excessif et faits C18 incohérents). Le correctif root préserve aussi les neuf décimales d’Instant pour refuser une chronologie inversée sous la microseconde.

L’oracle Java des faits déterministes est joint ; root l’a réexécuté avec Java21, comptes et dates identiques. Il ne mesure aucune performance. Les bornes dépassées restent acceptables comme reçus si les booléens de dépassement concordent ; elles ne deviennent pas une qualification.

Usage : `tools/native-durability/C14-C18-RECEIPTS.md` et section du supplément dans `tools/native-durability/README.md`. Le supplément est obligatoire après admission complète de la même paire réelle ; ses tests ne prouvent aucun embarquement réel.
