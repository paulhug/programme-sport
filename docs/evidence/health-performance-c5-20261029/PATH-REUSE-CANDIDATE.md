# Réutilisation des chemins — candidat JDK à mesurer

**Historique expérimental, retiré du runtime livré.** Décision et mesures : [EXPERIMENTS-REJECTED.md](EXPERIMENTS-REJECTED.md) ; état final [RECEPTION.md](RECEPTION.md).

La table spécialisée 5559 est fonctionnellement exacte et réduit des allocations, mais son premier résultat hôte profilé passe de 2 353,83 à 2 618,86 ms ; médiane de reconstruction 1 918,53 → 1 852,73 ms. Le faible échantillonnage JFR ne prouve pas un gain CPU : la nouvelle méthode de sondage occupe 20 des 51 échantillons du pliage, contre 17 des 50 dans HashSet auparavant. Elle n'est donc pas retenue telle quelle pour la production finale. Ses résultats restent conservés sous PATHSET-TABLE-* ; aucun gain natif revendiqué.

Le candidat suivant garde le HashMap JDK, son égalité exacte des String et ses protections contre les collisions. Une identité d'époque propre à chaque record remplace la suppression et la reconstruction de toutes les entrées. Les chemins réutilisés ont une nouvelle appartenance logique ; deux chemins identiques du même record restent un doublon, ceux de deux records distincts restent deux observations.

Seuls des chemins structurels sont mémorisés pendant ce pliage : ni valeurs Santé, ni source JSON, ni clé de record, ni provenance. Aucune collection globale ou persistante. Le budget est de 32 768 chemins et 1 048 576 caractères ; l'insertion qui dépasse ce budget déclenche immédiatement un repli sur le HashSet historique. Ce repli copie uniquement les identités du record courant, y compris cette insertion, puis libère la table des anciens chemins. Le budget de métadonnées est distinct des deux pages / deux MiB encodés du lecteur, inchangés. Le dépassement transitoire est borné à un chemin, dont la longueur reste soumise aux limites JSON existantes.

Les tests différentiels vérifient 50 000 identités distinctes, des chemins très longs, les collisions de hash, les alias de structures JSON et plusieurs époques. Les 112 cas domaine restent verts, aucune assertion métier changée. L'optimisation ne touche ni l'ingestion, ni les corrections, ni les caches mensuels persistants, ni un format ou schéma.

Ce document décrit un candidat technique : une mesure hôte puis la comparaison native sont nécessaires avant réception. C0/C1/C5 restent documentaires et C2 fermé.
