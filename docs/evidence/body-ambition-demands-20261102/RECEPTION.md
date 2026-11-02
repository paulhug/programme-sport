# Corps numérique — exigences des ambitions

Candidate autonome depuis 3478dd0b20a63b5e904339363135039acb3888ae. NON QUALIFIÉ : aucun test de ce lot exécuté à ce checkpoint ; aucun APK produit.

La cinquième couche lit uniquement les ambitions canoniques actives/maintenues, leur compréhension adoptée lorsqu'elle existe et leurs choix de comparaison confirmés. Une ancienne ambition sans configuration n'hérite d'aucun protocole implicite. Aucun calcul de dose, écriture, transport IA, archive Santé ou mesure planifiée n'est utilisé. C3 reste l'unique lecteur des mesures, conditions, sources et validités. Le changement des têtes retire la scène précédente avant lecture ; une lecture incohérente est refusée.

Correspondances fermées : `proposals/le-chemin/c0-v1/ontology.proposal.json`, ontology 1.1 approuvée, blob 6056ec5ac0599c63aee3e42230d9717b1790d33e, champ body_location_ids uniquement. Le pont LegacyBodyBridge et l'atlas existants fournissent les régions larges. Aucun lien capacité→muscle n'est inventé ; aucune activation C0. Une union des contours de l'atlas dessine les régions larges sans pondération physiologique. La couleur décrit la preuve de l'exigence sous ses conditions, jamais une mesure du tissu de la région. Les exigences sans correspondance restent entièrement consultables et explicitement non localisées. Les 4 anciennes couches et leurs légendes sont conservées ; les anciennes affirmations erronées « aucun test de mobilité » sont corrigées en distinction pratique/amplitude.

Palette d'identité : ordre de création canonique, y compris ambitions archivées/supprimées quand leur historique borné est récupérable. Au-delà des quatre premières, teinte neutre. Si l'ordre historique ne peut pas être établi entièrement, teinte neutre plutôt qu'une attribution fausse. Aucun nouveau stockage. Seuls couche et goalId sont saveable ; aucune phrase, preuve ni scène en Bundle.

Arbitrage Claude demandé sur le prototype : pour les capacités sans body_location_ids, notamment endurance de force D35 (pompes/tractions/dips), maintenir « Non localisée » ou fournir les correspondances fermées autorisées. Aucun transfert d'anatomie depuis le nom du protocole/exercice n'est proposé.

Raccord MainActivity : authored séparément par C3, à recevoir pour qualifier le parcours utilisateur réel. Bridge sélections isolé : base347 utilise selections(goal,pack), à remplacer explicitement par selections(goal,facts) lors de la réception phase2 ; aucun fallback silencieux.

Tests préparés : 7 purs (BodyAmbitionSceneTest3 + DigitalBodyTest4), 2 Room/C3 (BodyAmbitionBindingTest), 2 présentation synthétique 360dp/200% clair+sombre, 2 parcours Main canoniques 360dp/200% clair+sombre, 6 anciens parcours DigitalBodyJourneyTest dont assertion mobilité corrigée factuellement. Total prévu19. NON EXÉCUTÉS ; ne pas confondre fixtures synthétiques et qualification native.
