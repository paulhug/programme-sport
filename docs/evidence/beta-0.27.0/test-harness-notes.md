# Ajustements du banc pendant la validation 0.27

- Le nouveau parcours atteignait la confirmation de suppression, mais son helper tentait de défiler un bouton sans parent défilant. Le bouton est désormais vérifié affiché puis cliqué directement.
- Le parcours passait seul mais expirait au démarrage dans la suite complète : la condition vérifiait l’état avant de pomper les sémantiques Compose. L’attente commence désormais par la lecture des sémantiques. Les deux API passent ensuite dans la suite complète.
- Le test préexistant AuditResetIntegrationTest a signalé les dossiers map-responses/map-tiles encore présents malgré le message de réussite. L’assertion vérifie désormais qu’aucun fichier ne subsiste dans ces deux arbres, y compris le fichier témoin écrit au début. Elle tolère un dossier vide ; elle ne tolère aucun fichier conservé. Le parcours ciblé passe. Le code d’effacement n’a pas été changé.
- La capture Robolectric de la confirmation de suppression est tronquée et n’est pas une preuve visuelle exploitable. Les assertions du parcours vérifient le bouton affiché, la confirmation effective, la suppression après restauration et la conservation d’une activité antérieure. Les captures des formulaires d’objectif sont exploitables.

Les tentatives échouées ne servent pas de preuve finale. La remise exige une exécution complète réussie des cinq tâches, sans filtrage des tests.
