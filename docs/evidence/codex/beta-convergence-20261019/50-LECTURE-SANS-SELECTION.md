# Checkpoint 50 — consulter sans remplacer la sortie ouverte

Parent : 8330345d4f845e1bf0cbb1f4cdcb2c7277d0dc78. Périmètre : intégrité du raccord fiche/trace et correction, sans nouveau moteur, GPS, table, modèle persisté ni permission.

La revue de `OutdoorRecordingRuntime.load` montre que `inspect` remplace metadata/session dès que le service est détaché, même si une session en pause existe. Les trois callbacks de simple consultation dans Main appelaient cette commande de sélection. Ils utilisent maintenant `hasTrace` via `requireOutdoorTracePresent`, puis le lecteur mesuré existant. L’ouverture volontaire d’un enregistrement dans RoutePlanner garde sa commande existante. Scénario reproductible : terminer A, démarrer B et le mettre en pause sans service attaché, consulter A, puis reprendre B ; identité et état de B doivent être conservés. Ce mécanisme est établi par lecture du code ; son contre-test est écrit, pas encore exécuté.

Le correcteur relit une activité par son identifiant dans la tête canonique du dépôt avant d’ouvrir le formulaire. Une révision supprimée ne peut pas ressusciter depuis la copie d’une fiche ; l’erreur ne contient aucune donnée personnelle. La fiche désactive la correction pendant le chargement du reçu. Ce sont des lectures du stockage existant, sans migration ni écriture supplémentaire.

Trois tests Robolectric ajoutés à la réception ciblée : consultation A pendant pause B ; trace absente sans mutation de B ; dernière correction réellement relue puis tombstone respecté et trace conservée. Aucun test ignoré et aucune assertion retirée. À l’écriture : tests Kotlin écrits, non exécutés ; qualification du nouveau SHA requise. Les contrôles locaux sont consignés après exécution, sans les confondre avec Android.

Les campagnes hôte 39336425476 (8330345d) et native 39335356792 (786a45a4) sont distinctes et en cours au lancement de ce checkpoint. Leurs résultats ne qualifient pas ce correctif. Suite : corriger les retours ciblés, gate hôte complet consolidé et native finale au SHA stabilisé ; Samsung officiel absent et Galaxy physique restent ouverts. Aucune APK utilisateur, signature Preview, Release ou fusion.

Contrôles locaux exécutés : `verify-assembly.py`, `build-coverage.py` (72/72, 401 références), `check_modal_routes.py` (16), `check_destinations.py` (19), vérification CI/références/auto-déclenchement, et `git diff --check` limité aux fichiers modifiés : verts. Le diff global rencontre un blob non matérialisé dans ce clone partiel ; aucun résultat global n’est revendiqué. Aucun test Kotlin/Android exécuté localement.
