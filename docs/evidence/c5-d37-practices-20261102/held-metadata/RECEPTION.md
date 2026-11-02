# D37 — métadonnée d’adoption et placement frais

Le cas réel C4 → capture Held → écriture du seul `Goal.heldPath` → relecture C4 échouait : la nouvelle identité d’événement de la même déclaration faisait différer exigences et sources. Le rouge est conservé.

Le comparateur reçoit facultativement le document canonique et les **vraies lignes historiques** lues par Repository. Il vérifie la reconstruction exacte du document/contexte, le nouveau document exact et l’égalité intégrale du Goal (JSON métier inclus) hors `heldPath`. Seules les identités de cette déclaration D37 sont comparées comme métadonnées d’adoption. Aucune source historique n’est réécrite ; critiques, rejeu C4 intégral et P4 restent obligatoires. Sans ces références la comparaison reste stricte.

Qualification stricte, un worker : `:engine-core:test --tests com.programmesport.chemin.c5.D37HeldMetadataBoundaryTest --tests com.programmesport.chemin.c7.HeldPathPlacementTest` : 5/5 verts en 1m14. Après ajout de la garde JSON et du contre-cas autre document, seul `D37HeldMetadataBoundaryTest` rejoué : 1/1 vert en 1m02. Cinq cas distincts, zéro échec/ignoré. Le cas positif contient aussi les refus sans preuve, avec référence altérée, `modified` changé et document différent.

La première tentative sandbox avait échoué avant démarrage Gradle (wildcard IP) ; elle ne compte pas comme exécution de tests. Aucun test natif, aucune activation applicative D37 déduite de cette preuve. Le raccord transactionnel Repository et le parcours utilisateur restent à intégrer par leur propriétaire.
