# Arrêt natif LiteRT 0.16 — réception du correctif

Le bouton Arrêter conserve la réponse partielle. L'abandon de la conversation reste une annulation. Le jeton possède la demande avant le démarrage natif ; la fermeture attend le retour terminal du moteur **et** la fin d'un `cancelProcess` concurrent. Le rappel natif ne bloque pas et une erreur tardive d'annulation reste observable.

Lot reçu de `f291149155f5abb1cb0531ca57c9d205ea1fd0bf` : dix fichiers dont les empreintes sont vérifiées dans `native-stop-final-receipt.json`. Réception sur le runtime Gradle source16, avec les overlays explicitement identifiés : **21 tests IPC/préparation/worker et 3 tests isolés d'annulation réussis**. Les échecs antérieurs sont conservés dans les dossiers `red-*` : perte de la réponse à l'arrêt volontaire, abandon perdu avant démarrage, fermeture pendant l'annulation et erreur tardive masquée.

LiteRT reste en version 0.16. Aucun changement de modèle, budget ou dépendance. Le banc autonome inclut aussi le nouveau fichier `NativeChatStop.kt` dans sa compilation explicite.

Ces preuves précèdent la compilation complète de la source intégrée suivante. Elles ne qualifient ni arrêt/reprise ni performances sur téléphone. La candidate D20 source16 n'inclut pas ce lot ; ses essais restent indépendants.
