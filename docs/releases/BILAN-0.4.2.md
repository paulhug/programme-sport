# Programme Sport — 0.4.2, essai 2

15 septembre 2026 · Cahier des charges 1.9.1 et demandes complémentaires conservés.

Le réessai du service vélo a permis de recevoir une boucle de **210,354 km** pour une cible de **200 km**, au départ d’un lieu public de test à Paris. Sa distance réelle et l’écart restent visibles : le calcul ne garantit pas exactement 200 km. Les autres candidats qui contenaient une interdiction vélo ont été écartés.

Cette version ajoute :

- l’affichage des boucles pendant la recherche des suivantes ;
- la conservation du parcours sélectionné lorsque de nouveaux résultats arrivent ;
- le temps écoulé, l’arrêt de la recherche avec conservation des propositions, puis la relance avec les mêmes paramètres ;
- un message adapté lorsque le service vélo interrompt son calcul ;
- une lecture plus juste des permissions explicitement accordées aux vélos, tout en conservant le rejet des passages interdits.

La carte IGN, le zoom à deux doigts, les modes course/marche/vélo, les cinq orientations, le GPX, les allures en minutes/km, les 200 fiches illustrées, le lexique de 104 termes, les minuteurs et les corrections de validation restent présents. Les réponses réseau, les limites et les détails de reprise figurent dans `docs/REPRISE-0.4.2.md`.

## Installation : une application d’essai séparée

La clé de signature de l’ancien APK a disparu avec l’environnement local et n’a pas pu être récupérée. Cet APK porte donc une **nouvelle identité**, « Programme Sport · essai 2 » (`com.programmesport.adaptive.preview`). Il s’installe à côté de l’application précédente et démarre avec un journal indépendant.

1. Dans l’ancienne application, ouvrir **Profil** et exporter le journal en JSON.
2. Installer **Programme-Sport-0.4.2-essai2.apk** et ouvrir « Programme Sport · essai 2 ».
3. Dans son **Profil**, vérifier puis restaurer le fichier JSON pour retrouver le journal.

L’ancienne application peut rester installée. La nouvelle clé de développement est conservée séparément des sources pour les prochains essais. Ce n’est pas une signature de production. Le contrat de sauvegarde reste en version 6 et le pack de contenu en version 1.3.0.

## Vérification

**128 tests réussis**, aucun échec ni test ignoré : 90 tests du moteur, 7 tests du contrôleur et du service cartographique, 31 tests Android locaux. Android Lint ne signale aucune anomalie. Les rendus contiennent 650 positions des 200 exercices et 15 captures d’interface, dont le contrôle de recherche testé isolément avec le vrai contrôleur et des réponses enregistrées. La lecture du tracé réel de 210 354 m et son export/import GPX sont vérifiés. Ces contrôles sont exécutés localement, sans téléphone physique.

Les vérifications sur téléphone physique, notamment le Galaxy S25+, restent à effectuer. L’itinéraire de test n’est pas une preuve d’accès actuel sur le terrain. L’arrêt empêche les requêtes suivantes et ignore les réponses tardives ; il ne garantit pas l’arrêt immédiat du calcul distant déjà lancé.

## Suite du cahier des charges

Le périmètre V1 reste suivi dans `docs/COUVERTURE.md` : intégrations sportives, synchronisation, pack distant signé, moteur complet de reprise et progression, reprise exhaustive des annexes, protocoles, historique avancé, accessibilité et recette physique. Cette livraison demeure un incrément du brouillon, avec toutes les demandes initiales maintenues.
