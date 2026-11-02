# Raccord C2 → C4 : aucune distance réinventée

Sources combinées dans un arbre de validation séparé : C2 `cf7ee2cd49150c0d81227d88d545a07cf50cf86b` et C4 `821fc006c4786fb6659ac0618b04d774c0c36f73`. Leur assemblage sans correction est le commit `93a6dde88390c87d93d779d4e475085a7b3fef15`, portant ces deux parents. Aucune réception dans #285, aucune PR supplémentaire.

**Rouge réellement reproduit (un seul cas, 1 min 7 s)** : « Finir un marathon de 30 miles ». C2 conserve honnêtement l’absence de distance résolue ; C4 recréait pourtant une distance de 42 195 m depuis `road_marathon` et ouvrait RUN_SCOPE. XML conservé.

**Correction de production : CheminProjector uniquement, 6 lignes ajoutées / 9 retirées.** C4 ne lit ni ne reparcourt la phrase. Il consomme exclusivement les `Magnitude.DISTANCE` effectivement résolues par C2, dans les unités km/m déjà prises en charge. Quantité absente, non finie, non positive, unité inconnue ou distances contradictoires : aucun fallback par archétype. Les formats nommés sont résolus par C2, une seule fois.

**Vert : D42C2RoutingIntegrationTest, 3 tests réussis, 57 s**, Gradle `--dependency-verification=strict --max-workers=1`. Unité non résolue refusée ; quatre formats route et cibles chronométriques exactes conservés ; 30 km explicites restent 30 km et deux distances contradictoires ne sont jamais départagées arbitrairement. Aucun résultat personnel n’est créé ni dose prescrite sans référence. Les 66 preuves du lot C4 ne sont pas rejouées.

Commande : `:engine-core:test --tests com.programmesport.chemin.c4.D42C2RoutingIntegrationTest`. Compilation des classes concernées réussie ; aucune suite générale, aucun rejeu ou changement de corpus C2, aucune qualification Android native.

Le semi de 21 100 m demeure la distance nommée du texte D42, distincte des 21 097,5 m réglementaires : aucune décision nouvelle ou qualification « officielle » n’est faite ici. Les réserves de sceaux marathon/kitesurf et D41 sont inchangées. Les sources #354/#355 restent à recevoir selon leurs propres réserves ; ce correctif ne les fusionne pas dans la candidate.
