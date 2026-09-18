# Programme Sport 0.4.3 essai 2

Cette version répare les recherches de parcours interrompues. Le cahier des charges 1.9.1 et tous les ajouts précédents restent applicables ; la V1 complète n’est pas encore terminée.

## Réparations

- Une tentative de boucle interrompue par le serveur vélo n’empêche plus l’essai des orientations suivantes, dans la limite des cinq prévues.
- Arrêter une recherche libère immédiatement l’attente côté application. La relance n’attend plus l’expiration de l’ancien appel réseau ; les réponses annulées sont ignorées et ne sont pas mises en cache.
- Si une première boucle est disponible avant une panne, elle reste consultable et un bouton permet de réessayer avec les mêmes paramètres.
- Si l’ajustement de distance ou la recherche de relief échoue, le tracé déjà calculé est conservé. Une erreur de surcharge ou de limite de demandes arrête les appels suivants.
- Une limite totale de 75 secondes par appel complète les délais de connexion et de lecture. L’arrêt local ne garantit pas que le serveur termine immédiatement son propre calcul.

La carte IGN, le zoom à deux doigts, les trois activités, le GPX, la cible vélo de 200 km, l’allure en minutes/km, les 200 fiches illustrées et le lexique restent disponibles.

## Vérifications

**138 tests exécutés avec succès**, sans échec ni test ignoré : 90 tests moteur, 16 tests des services et du contrôleur cartographique, 32 tests Android locaux. Android Lint ne signale aucune anomalie. La signature de l’APK correspond à celle de l’essai 2, version 0.4.2. Le nouvel écran de recherche incomplète a été inspecté visuellement. Les contrôles sont réalisés localement ; la recette sur le Galaxy S25+ reste à effectuer.

Le nouvel essai réseau de 200 km, au départ d’un lieu public à Paris, a été interrompu par le service après 15,45 secondes. Il n’a pas produit de nouveau tracé utilisable. La boucle réelle de **210,354 km** obtenue précédemment sert désormais à vérifier que le calcul atteint bien une orientation valide après des tentatives rejetées ou interrompues. C’est un test avec réponse enregistrée, pas un nouveau succès en ligne. Une cible de 200 km ne garantit ni cette distance exacte ni la disponibilité du service.

## Installation et conservation du journal

**Si tu utilises encore la version 0.4.1 ou un brouillon antérieur :** la clé de signature de ces premiers APK n’a pas pu être récupérée après la perte de l’environnement de travail. Cette version s’installe donc à côté, sous le nom **Programme Sport · essai 2**, avec un journal initialement séparé.

1. Dans l’ancienne application, ouvrir **Profil** et exporter le journal JSON.
2. Installer **Programme-Sport-0.4.3-essai2.apk**, puis ouvrir « Programme Sport · essai 2 ».
3. Dans **Profil**, vérifier et restaurer le JSON pour retrouver le journal.
4. Conserver l’ancienne application jusqu’à avoir vérifié les données transférées.

**Si l’essai 2 version 0.4.2 est déjà installé :** sauvegarder le JSON, puis installer 0.4.3 par-dessus, sans désinstaller. L’identité Android et la signature sont les mêmes ; le code de version passe de 6 à 7.

La clé de l’essai 2 est conservée séparément des sources. Le schéma du journal reste en version 6, le moteur sportif en 0.4.2 et le pack en 1.3.0.

## Suite du travail

Les intégrations Health Connect et Strava, la progression avancée, les exigences restantes du moteur et la recette physique restent suivies dans `docs/COUVERTURE.md`. Les consignes originales récupérées sont conservées dans `docs/specification` pour assurer la continuité du développement. Les détails des corrections et des preuves figurent dans `docs/CORRECTIFS-0.4.3.md` et `docs/RECETTE.md`.
