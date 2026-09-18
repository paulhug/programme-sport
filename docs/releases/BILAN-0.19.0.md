# Programme Sport — lot interne 0.19.0

Cooper et 5 km rejoignent les six tests physiques guidés. Le départ s’appuie sur une course récente enregistrée et une allure facile connue. Parcours, surface, mesure et caractère plat sont conservés, avec météo et dénivelé facultatifs.

Les échauffements sont détaillés, avec allures et doses. La distance et le temps restent à saisir : une interruption, une distance insuffisante ou un chronométrage incertain garde le relevé libre. Le meilleur 5 km correspond au temps minimal et les surfaces différentes restent séparées.

Des repères sonores facultatifs sont disponibles, avec un bouton d’essai. Ils demandent de garder l’écran ouvert ; les sons manqués ne sont pas rejoués. La correction du score, sa sauvegarde et sa restauration ne créent qu’une seule activité. Les anciens tests de musculation restent silencieux.

## Validation

528 tests applicatifs réussis : 225 moteur, 56 connecteurs et 247 Android locaux, sans échec ni test ignoré. Les neuf tests des outils de sécurité passent également.

Les cinq tâches de validation ont réussi avec vérification stricte des dépendances. Android Lint : zéro erreur, deux avertissements UseKtx déjà présents ; le nouvel avertissement de nommage a été corrigé. L’APK interne passe ses 22 contrôles statiques et sa signature correspond au certificat essai 2 sauvegardé.

Les sons réels, appels, verrouillage et reprise sur Galaxy restent à vérifier sur téléphone. Les consignes de retour au calme sont affichées mais ne valident aucune activité automatiquement. La navette à audio identifié, la batterie complète et les connexions directes Samsung/Strava restent ouvertes. Ces contrôles ne constituent pas une certification Play Protect.

Les lots 0.16–0.19 sont regroupés ; aucun petit APK intermédiaire n’est envoyé. La dernière bêta envoyée reste la 0.15. La recette commune comprend matériel min/max, charges exactes, adaptations, verrou, carte corporelle, progression et tests physiques.
