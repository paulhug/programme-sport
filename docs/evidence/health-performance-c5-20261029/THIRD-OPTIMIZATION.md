# Troisième optimisation — identités exactes sans entrée par point

**Historique expérimental, retiré du runtime livré.** Décision et mesures : [EXPERIMENTS-REJECTED.md](EXPERIMENTS-REJECTED.md) ; état final [RECEPTION.md](RECEPTION.md).

Le profil hôte du runtime eae, pilote 2472 (un test dense réussi), conserve 50 échantillons CPU dans le pliage : 17 incluent HashSet.add / HashMap.putVal. Les allocations échantillonnées inclusives attribuent 65 480 400 octets aux entrées HashMap dans ce chemin. Échantillonnage JFR de faible effectif, pas une mesure CPU ART ni une preuve de gain natif. L'agrégat uniquement est conservé, sans environnement ou données du JFR brut.

Le pliage utilisait déjà un set réutilisé entre records, mais clear supprimait ses entrées : chaque point reconstruisait un nœud. Supprimer la déduplication serait incorrect : des structures JSON distinctes peuvent produire le même chemin textuel. La nouvelle collection conserve l'égalité exacte de String et la même réponse add/clear.

Les emplacements réutilisables évitent le nœud par point. Leur nombre reste borné à 65 536 références ; une chaîne de sondage de 16 ou la limite de capacité déclenche le HashSet JDK existant, avec ses protections contre les collisions. Le tableau est vidé lors de ce repli et à chaque record ; seuls des chemins du record courant peuvent être retenus. Aucun échantillon, source JSON, cache global ou modification des deux pages / deux MiB encodés du lecteur.

Le premier prototype cd9440 était exact, mais la distribution des bits bas de String provoquait un repli dès le 229e chemin structuré. Ce défaut de performance est reproduit, pas masqué par un seuil de test abaissé. Le hachage transitoire mélange maintenant les bits et le sondage triangulaire réduit les amas. L'égalité des String et la limite de 16 sondes restent les arbitres ; aucun hash persistant, révision, clé ou format d'archive n'est modifié. Les mesures du prototype restent distinctes.

Trois contre-tests différentiels vérifient la croissance et les doublons sur 200 000 insertions/requêtes, 4 096 String distincts de même hash, deux cycles de clear, les alias de chemins, Unicode et clés littérales. Les 112 cas JVM Santé du domaine sont réussis, sans erreur ou ignoré. La prescription, les corrections et les limites de décodage ne changent pas.

La recette native suivante commence par les deux mêmes scénarios Santé sur chaque côté, avant les parcours UI, afin de réduire une différence de conditionnement de l'ouverture. Les six cas restent requis, mêmes données et même runner ; le comparateur continue à refuser une campagne rouge. Aucun objectif de gain déclaré atteint avant la nouvelle mesure. Les 170 cas et quatre succès natifs eae restent historiques à leur propre SHA ; la campagne courante devra exécuter 173 cas hôte.

C0/C1/C5 documentaires, M4 PROPOSED, M6 PROXY, runtime/dispatch false, adaptateurs NOT_IMPLEMENTED et C2 fermé sont préservés.
