> Mise à jour après la recette : le 17 septembre 2026, l’utilisateur confirme Play Protect validé sur la 0.27.0 et un fonctionnement apparemment correct. Cela remplace l’attente de verdict pour cette version, sans constituer un verdict sur le binaire interne 0.27.1.

# Play Protect — retour de recette 0.26

Capture fournie : Screenshot_20260917_192659_Google Play Store.jpg. Texte visible : « Impossible de terminer l’analyse », puis « Vérifiez votre connexion Internet, puis réessayez ». L’utilisateur confirme disposer d’un accès Internet. Aucun verdict malveillant ou réussi n’apparaît. Il serait incorrect de déclarer le Wi-Fi défaillant à partir de ce seul message.

L’APK remis 0.26 a pour SHA-256 `2b6c0fe837050dffbe5d9780602f363b3fd54709767f68c886911a02a61211ad`. Les contrôles locaux et la signature ont passé ; ils ne prouvent pas une réussite de l’analyse Google.

Google décrit l’envoi d’informations sur les applications inconnues pour une évaluation du code côté service. Une nouvelle version peut exiger une nouvelle analyse. Sources officielles consultées :
- https://developers.google.com/android/play-protect/client-protections
- https://support.google.com/googleplay/answer/2812853?hl=fr

L’application ne contrôle pas le délai, le serveur ou le verdict de cette analyse préalable à l’installation. Aucun contournement, changement de signature, ajout de permission ou désactivation de protection n’est introduit. Une nouvelle tentative plus tard ou sur un autre réseau peut distinguer une panne transitoire ou de chemin réseau ; ce sont des essais de diagnostic, pas une cause prouvée ni une correction garantie.

Statut : cause non établie, essai physique nécessaire sur le prochain APK. Le diagnostic local conserve l’identité et l’empreinte de l’application et explique cette limite.
