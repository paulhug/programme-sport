# Lectures locales répétées — raccord à qualifier séparément

Le même JFR hôte eae, filtré cette fois sur les visiteurs de points plutôt que sur leurs seuls callbacks de pliage, contient 96 échantillons CPU : 61 incluent HashMap.getNode, 40 JsonObject.get, 24 JsonObject.containsKey. Ce faible échantillonnage local ne constitue pas une mesure CPU ART. Il montre une répétition concrète également visible dans le code : time et value sont recherchés plusieurs fois pour un même point ; iso8601 est recherché même quand l'unité n'est pas duration ; le type et chemin communs sont revérifiés pour chaque élément du même tableau.

Le raccord garde ces références dans des variables locales, calcule la garde structurelle une fois par tableau et réserve la lecture ISO au cas qui l'utilise déjà. Les formes alternatives gardent le parcours générique. Aucun cache entre records ou global, aucune rétention de source JSON dans les résultats. La construction d'un instant UTC validé utilise une seule instance avec les mêmes secondes et nanosecondes ; les formats hors garde restent traités par Instant.parse.

Le nouvel oracle compare les résultats à Instant.parse pour 184 horodatages : années 0000 à 9999, avant/après 1970, année bissextile, secondes de début/fin de minute, toutes les précisions de fraction et formes de repli (seconde intercalaire, 24 h, décalage et année étendue). Les 111 tests Santé du domaine sont réussis ; les règles, unités, sommes, sources et originaux ne changent pas. Les autres contrôles de formes/quantités restent inchangés.

La campagne 080c3444 continue jusqu'à son terme et conserve ses propres preuves. Le nouveau code doit être reçu par une autre paire indépendante, 172 cas hôte (138 JVM /34 Robolectric), deux instrumentations témoins et six courantes. Aucun résultat 080 ou eae n'est transféré au nouveau SHA, aucune comparaison de temps entre runners n'est présentée comme un gain causal. Les collections expérimentales restent retirées.

Pas de changement de format, schéma, clé/KDF, permission, signature, prescription ou UX. C5 candidat documentaire, M4 PROPOSED, runtime/dispatch false, C2 fermé.
