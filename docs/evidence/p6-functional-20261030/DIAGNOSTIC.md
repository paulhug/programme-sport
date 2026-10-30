# P6 — diagnostic initial de la chaîne réelle

Base locale/distante #209 : 9ae7b0b984a6a0432fc5ff32d46d32361fac8cb7. Branche exclusive codex/integration-experience-190-20261027, propre au démarrage. Source Claude ab208a6a96abd25227a1131aac3fb052b511f230 inchangée. Aucun moteur des PR #175/#180/#183 à réimporter.

| Maillon | État avant | Delta nécessaire |
|---|---|---|
| Intention depuis Fil | Absent : texte d’attente, aucun lancement | Commande dans la surface AVENIRS existante |
| Planning → SimulationRequest | Partiel : une hypothèse fixe FewerConditionalProposals | Choix typés, paramètres explicites, plusieurs alternatives |
| TrajectorySimulator / horizons / refus / causes | Fonctionnel, déjà reçu | Réutiliser sans nouvelle prescription |
| AppModel.trajectorySimulation | Partiel : calcul hors Main mais rapport conservé, absence d’annulation/coalescence | État par ViewModel, invalidation/révision et génération, calcul sérialisé borné |
| SimulationFutureAdapter | Fonctionnel : dates, inconnus, refus, propositions non datées | Préparer une seule fois hors Main, enrichir les écarts de budget et échéance issus du rapport |
| FutureComparison | Partiel : budget/échéance peuvent changer sans différence de barres | Afficher ces différences exactes ; ne jamais conclure « aucun écart » à tort |
| FuturesCompare2027 | Fonctionnel, choix local perdu à la recréation | Sélection partagée stable, composants/palette conservés |
| Adoption | Brouillon et vérification moteur sans voie P4 universelle | Consultation sans adoption ; aucun nouveau writer |
| Santé | Archives séparées de UserTrajectoryFacts | Aucun raccord à l’archive ou aux valeurs Santé ; consentements inchangés |
| Étendue Santé seule / DA | Réservé à Claude, déjà isolé dans P5 | Ne pas traiter dans P6 |

Autre contre-épreuve à exécuter : l’empreinte ENGAGEMENTS de TrajectoryAdoption omet movedDay/movedStartMinute des exceptions. Un déplacement peut donc échapper à la vérification pure, malgré la garde de révision du dépôt. Ne corriger qu’après reproduction.

L’état initial et les tests rouges restent archivés. Cette matrice ne vaut ni recette Android ni qualification du nouveau code.

## Contre-épreuve sur les jours déclarés

`P6ComparisonContinuityTest.movingTheSameDeclaredMinutesToOtherDaysIsNotReportedAsIdentical` a échoué réellement (1/1) : même total de 180 minutes, autres jours déclarés, mêmes engagements datés à 400 jours, et comparaison annoncée identique. Le moteur validait déjà la répartition ; SimulationArm ne transmettait que sa somme. Deux champs de lecture et leur raccord exposent maintenant cette carte validée, sans modifier WeeklyBudgets, Coach, SportPlanner ni leurs règles. Le test conserve ses assertions. Logs/XML avant correction dans `development/distribution-before/`.

Le sceau documentaire C0 de `legacy.simulator` reste celui de sa source historique. Le nouveau delta de métadonnées est épinglé séparément dans P6-RECEPTION-CONTEXT.json ; ce reçu ne transfère aucune qualification au nouveau fichier source. Les contre-tests refusent une altération du simulateur courant même lorsque la fiche propriétaire historique reste intacte.

## Échecs du pilote conservés

Les étapes intermédiaires incluent une faute de paramètre de fixture à la compilation, deux attentes de défilement/invalidation trop précoces, un accès à un Canvas dans l'arbre fusionné au lieu de l'arbre non fusionné, et une attente d'un seul écart de budget devenue fausse lorsque somme et répartition sont toutes deux montrées. Cette dernière assertion attend maintenant exactement les deux informations, sans supprimer les assertions de non-écriture ou de calcul. Les XML et sorties de chaque campagne rouge restent archivés. Ces erreurs de pilote ne sont pas présentées comme des défauts Android physiques.
