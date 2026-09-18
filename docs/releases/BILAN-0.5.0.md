# Programme Sport 0.5.0 · essai 2

Cette version ajoute les couches cartographiques accessibles, corrige les boucles perdues à la relance et déplace le matériel. Tes demandes complètent toujours le cahier des charges 1.9.1 ; la V1 complète reste à terminer.

## Ce qui change

- **Pentes ≥ 30°** et **Randonnée hivernale** : deux options indépendantes sous la carte, en complément du relief ombré et des courbes de niveau. Les couches restent visibles à fort zoom en agrandissant leur dernière résolution disponible.
- **Topo 25 · ouvrir chez IGN** : bouton qui ouvre le visualiseur officiel au centre et au zoom affichés. La Topo 25 est consultée dans le navigateur, pas superposée directement dans cette version. Le flux SCAN 25 nécessite un accès autorisé ; aucun accès privé n’est embarqué. Les [métadonnées IGN](https://cartes.gouv.fr/rechercher-une-donnee/dataset/IGNF_SCAN-25) et les détails figurent dans `docs/CARTES-0.5.0.md` des sources.
- **Boucles conservées entre les recherches** : « Chercher d’autres boucles » ajoute les propositions trouvées avec les mêmes critères. La sélection reste stable, y compris si la relance échoue. Deux parcours distincts ne sont plus regroupés simplement parce qu’ils partagent un long tronçon.
- **Toutes les boucles visibles** : trait épais pour la sélection, pointillés pour les autres, commande « Cadrer tous les parcours ». Le détail des cinq tentatives précise les doublons, les rejets et les interruptions. Cinq orientations ne garantissent pas cinq tracés distincts.
- **Exercices → Matériel** : onglet avec recherche et filtre « Confirmé uniquement ». Les charges et confirmations antérieures sont conservées. Le matériel a été retiré du Profil.

Les correctifs précédents restent présents : cible vélo jusqu’à 200 km, allure en minutes/km, résultats progressifs, arrêt de recherche réactif, conservation du tracé si un calcul complémentaire échoue. Les 200 fiches illustrées, le lexique, le GPX et le journal hors ligne sont maintenus.

Les propositions en cours restent disponibles tant que les critères ne changent pas. Pour les garder après fermeture complète de l’application, utiliser « Enregistrer ce parcours prévu » ou l’export GPX. Une préparation ne crée jamais de sortie effectuée dans l’historique sportif.

## Vérifications

**146 tests réussis**, sans échec ni test ignoré : 90 tests moteur, 19 tests des services et du contrôleur cartographique, 37 tests Android locaux. Android Lint ne signale aucune anomalie. La signature de l’APK est identique à celle de l’essai 2 (0.4.2/0.4.3). La construction complète a réussi en 155,35 secondes.

Les nouvelles couches ont fourni de vraies tuiles sur une zone publique du massif du Mont-Blanc : 27 tuiles du viewport reçues, fonds et surcouches compris. Les captures des couches, des cinq tracés affichés et du nouvel onglet ont été inspectées. La capture à cinq boucles utilise des géométries synthétiques pour tester le cadrage ; elle ne représente pas cinq itinéraires réellement calculés.

Pour le vélo, la réponse réelle de 210,354 km conservée lors d’un essai précédent sert aux tests de lecture, de poursuite après interruption et de GPX. Aucun nouveau calcul réseau de 200 km n’est revendiqué dans cette version. Ton constat de fonctionnement sur le téléphone est conservé comme retour utilisateur ; la disponibilité et la distance exacte dépendent du service.

Les pentes IGN sont des classes en degrés, pas le pourcentage de pente du parcours. Les traces hivernales couvrent certaines zones alpines ; une carte vide ailleurs n’indique pas nécessairement une erreur. La recette physique de cette mise à jour sur ton Galaxy S25+ reste à faire.

## Installer

**Si « Programme Sport · essai 2 » 0.4.2 ou 0.4.3 est installé :** exporter d’abord le JSON depuis Profil, puis installer `Programme-Sport-0.5.0-essai2.apk` par-dessus, sans désinstaller. Identité Android et signature conservées ; code de version 8. Aucune migration du schéma 6 n’est nécessaire et les réglages du matériel utilisent les mêmes données.

**Si tu utilises encore 0.4.1 ou un brouillon plus ancien :** exporter le journal JSON dans cette application, installer l’essai 2 à côté, puis utiliser Profil → Vérifier et restaurer un fichier JSON. La signature des premiers brouillons est différente ; conserver l’ancienne application jusqu’à vérification des données transférées.

## Suite du cahier des charges

Les intégrations Health Connect et Strava, la progression avancée, le moteur complet et les autres exigences ouvertes restent suivis dans `docs/COUVERTURE.md`. Moteur sportif 0.4.2, pack 1.3.0 et schéma local 6 inchangés. Cette livraison est un incrément d’essai, pas une déclaration de V1 complète.
