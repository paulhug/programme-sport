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
