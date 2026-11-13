# Cloud — reçus exacts et réponses bornées

Lots `43e1b573`, `dabfc711d217c4840ad7b4d13a0b9b71330a61ca` et `62763521ebd2f269015f54a6d8daabdaa17798e0`. Aucun modèle, tarif, plafond choisi, format persistant ou appel réel à un fournisseur n'a été changé.

Quatre tours d'outils au maximum : un cinquième appel reçu est refusé avant effet, après conservation de son coût confirmé. Les réponses finales légitimes après quatre tours restent acceptées. Le coût confirmé n'est plus tronqué à une réservation sous-estimée ; son débit et le retrait de la réservation sont atomiques. Un dépassement interrompt le tour sans outil ni rejeu. Si le plafond mensuel est dépassé, les réservations futures sont refusées, y compris après redémarrage. Le règlement strict existant reste disponible pour ses autres appelants.

Les réponses SSE et JSON d'arbitrage sont bornées à4Mio avant accumulation de lignes ou décodage, avec refus de la ligne géante et acceptation de la limite exacte. Montants négatifs, débordements arithmétiques et confirmation du magasin impossible restent explicites ; aucune affirmation infondée sur l'état du disque après échec de confirmation.

Réception :33cas JVM réussis pour coût/ledger/SSE/tours/réception, puis8cas sur la classe de taille complète comprenant le complément JSON. Ne pas additionner ces exécutions comme41cas uniques : quatre cas de taille SSE sont communs. Deux rouges tours, six rouges reçus et quatre rouges tailles (SSE puis JSON) sont distingués dans les reçus. HTTP synthétique et dépendances figées de16 ; pas d'Android ni de facture réelle.

**Limite distincte encore ouverte :** la réservation avant envoi utilise une estimation caractères/3 et une marge de recherche ; elles ne sont pas démontrées comme bornes contractuelles. Les tests de reçus inattendus prouvent l'intégrité comptable, pas un dépassement nominal observé chez un fournisseur. Une garantie absolue avant envoi n'est donc pas revendiquée. Le relais à Claude doit préserver cette distinction et les garanties du propriétaire.
