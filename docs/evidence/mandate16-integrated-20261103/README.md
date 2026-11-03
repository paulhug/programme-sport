# Réception intégrée source16 — 3 novembre 2026

Source `9df4092461a2496aa23cfeb12f6dea148ebe00b6`, arbre `ab084ef53d1b3b9557dc4472f3f158fe0e1dd096`. Compilation Android réelle réussie avec le SDK Samsung officiel ; tests JVM/Robolectric sur ses classes Gradle. Aucun essai sur appareil dans cette réception.

114 cas uniques : **110 réussis, 4 ignorés**, après correction du seul oracle Studio. Santé : 16 ; Assistant : 33 ; Chemin : 27 ; Studio/partition/navigation/placement : 7 ; fixtures natives : 31 dont 4 ignorés faute de privilège Windows pour créer des liens symboliques.

Le premier passage Studio conserve son échec : il attendait l'ancien message brut du dépôt, alors que la frontière AppModel publie déjà une erreur sans détail privé. Les deux cas Studio ont été rejoués avec cette attente corrigée, sur le produit source16 inchangé. Ne pas compter cette répétition comme deux nouveaux cas. Le correctif de test est livré dans la convergence suivante.

`RECEPTION.json` relie les résultats bruts, les propriétés source/arbre des XML et les empreintes des preuves. Les provenances indiquent les sélecteurs et l'éventuel overlay de test. Quatre tests de liens symboliques restent explicitement non exécutés ; aucune qualification physique ne leur est attribuée.

Le contrôle des sorties KSP absentes a été corrigé pour reconnaître un producteur exécuté avec succès sans sortie générée, en vérifiant ses déclarations réelles et les classes de test compilées. Les producteurs échoués ou non exécutés restent refusés. Aucun répertoire factice n'a été créé pour faire passer ce contrôle.

Les succès physiques source12 AppModel 1/1 et Five 8/8, reconnus par CW-UX27-070, restent acquis à leur source. La continuité après mort, la réouverture cartographique et le visa final ne sont pas déduits de ces tests hôtes.
