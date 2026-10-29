# Expériences non retenues et chemin candidat final

Les trois expériences de collection ont conservé les résultats métier mais ne démontrent pas d'amélioration de la première lecture hôte. Elles sont retirées du runtime candidat ; leurs commits, tests et mesures restent consultables. Aucun de leurs succès fonctionnels n'est transformé en gain de performance.

| Source | Collection testée | Première lecture hôte profilée | Décision |
|---|---|---:|---|
| 2472bbed (runtime eae) | HashSet JDK reçu | 2 353,83 ms | témoin de cette piste |
| cd9440bc | table linéaire | 2 493,95 ms | repli prématuré au 229e chemin |
| 5559a657 | table mélangée / sondage triangulaire | 2 618,86 ms | allocations réduites, pas de gain initial démontré |
| f00a4524 | entrées HashMap réutilisées par époque | 2 651,02 ms | pas de gain initial démontré |

JFR, HotSpot et Framework SQLite ; mêmes fixtures mensuelles, pas SQLCipher/ART. Les trois reconstructions gardent les caches OS/JIT ; l'échantillonnage et la charge de l'hôte ne permettent pas d'attribuer une différence fine au seul code. Ces valeurs ne sont ni des résultats Android ni une preuve d'impossibilité générale d'optimiser. Elles suffisent à refuser ces nouvelles structures comme amélioration démontrée. Aucun cache de chemins entre records n'est livré. Les trois tests spécifiques aux prototypes retirés restent dans ces commits ; les 109 tests Santé du domaine reçus à eae sont préservés.

La revue du pliage révèle également une répétition évitable, indépendante des collections : six conversions de nom de métrique et plusieurs passages de la même règle d'acceptation par point. acceptedMetric résout désormais l'alias et applique le même contrôle résumé / métrique connue / signe. Le lecteur réutilise le résultat, et l'accumulateur conserve sa propre validation avec une seule conversion. Deux conversions restent, les préconditions des deux frontières restent appliquées.

Un test différentiel supplémentaire compare 128 combinaisons de métriques/alias, signes, valeurs décimales et résumés avec l'ancienne API de preuve, ainsi que les valeurs/provenances finales. Les 110 cas domaine sont réussis. Le HashSet historique et ses règles de déduplication, bornes mémoire et protections contre les collisions restent utilisés. Aucun format, cache persistant, original, curseur, consentement ou règle de prescription n'est modifié par ce dernier raccord.

La nouvelle qualification doit exécuter 171 cas hôte (137 JVM /34 Robolectric), deux instrumentations témoins et six courantes sur le même runner. Elle commence par Santé sur les deux côtés pour le même conditionnement, puis les parcours UI. Aucun gain supplémentaire ni objectif −30 % déclaré atteint avant cette comparaison.

Le diagnostic ciblé 2472, run 40936604492, a reçu 37 cas hôte et les deux parcours natifs Copilote à code de production inchangé depuis eae. Aucune intervention système ou UI pour obtenir ces succès ; la perte de focus externe de la précédente campagne n'a pas été reproduite, donc sa cause reste inconnue. Les nouveaux booléens montrent une Activity focalisée, un appareil interactif et non verrouillé. Les assertions réelles IME, 200 %, viewport, rotation, recréation, Retour et P4 restent intactes. Ce pilote n'est pas réattribué au prochain SHA.

C5 candidat documentaire, aucune décision Claude anticipée, C2 fermé.
