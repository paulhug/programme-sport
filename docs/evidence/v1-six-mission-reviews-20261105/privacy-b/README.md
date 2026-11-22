# Grille V1 — confidentialité et stabilité, preuves existantes

| Parcours | Contrôle déjà acquis | Preuve et limite |
| --- | --- | --- |
| Assistant : Stop immédiat | Nom accessible et bouton réel ; arrêt appelé une fois, prochain brouillon intact | Deux vrais PASS SDK34/36 sur7e6. Ce run reste rouge pour la fixture Coach ; pas de TalkBack physique déduit. |
| Assistant : inférence locale | Stop conserve le fragment autorisé, rejette le fragment tardif puis permet un autre tour ; arrêt pendant comptage ne lance pas la génération | Tests NanoAssistant réels avec port moteur contrôlé, XML PASS surBE. Aucun délai physique AICore revendiqué. |
| Assistant : cloud et changement de propriétaire | Stop/révocation/annulation refusent les résultats d’outil tardifs et l’outil suivant ; changement de fil invalide l’ancienne présentation | XML CloudToolOwnership et AssistantContextV2 PASS surBE. Revue cloud négative déjà close, aucun nouvel arbitrage de plafond ou appel fournisseur. |
| Planning : ancien brouillon et écriture suspendue | CAS refuse l’édition périmée ; ancienne sauvegarde ne ferme pas le nouveau formulaire ; refus tardif sans contamination et vrai Undo conservé | Planning4 surBE et deux cas Planning de Trust4 sur4d897. Chaque source reste distincte ; pas de total composite. |
| Outdoor : hors ligne et propriétaire | Hit frais sans transport ; absence de réseau et révocation refusent transport ; UNKNOWN n’autorise pas de vieux contenu | XML NetworkAvailability et StalePolicy PASS surBE. Transports contrôlés, pas de preuve géographique S21. |
| Outdoor : publication retardée | Réévaluation après attente du vrai gate : échéance stale et déconnexion toujours nécessaires ; aucun rajeunissement ni réécriture | Trois XML StaleCallbackBoundary PASS surBE. Ne prouve ni pixels natifs ni réparation du SDK. |

Les identités exactes, sources et SHA256 des XML/JSON sont dans GRID.json. Le FullBE reste globalement rouge pour une fixture Grid indépendante ; cette grille reçoit seulement les méthodes nommées. Aucun résultat historique ne devient une nouvelle qualification de98fac/756308.

Stop local : AppModel appelle NanoAssistant.stop immédiatement. Le délai de quatre secondes est une grâce de fermeture du job parent, pas une attente avant cet appel ; aucune promesse d’arrêt instantané du matériel/fournisseur ne découle des tests.

Aucune lacune utilisateur V1 concrète supplémentaire établie dans ce périmètre ; aucun test additionnel ou patch proposé. Aucun Gradle, ADB, fournisseur, cloud ou déclenchement CI. Matrice native APP/HARNESS traitée séparément à réception de A.
