# Sécurité — lot interne 0.17.0

Les ajouts utilisent les composants Compose et le moteur local existants. Aucun nouveau SDK, domaine réseau, composant exporté ou permission Android. Les notes de douleurs restent dans le journal local et dans l’export JSON volontaire, comme les signalements existants ; elles ne sont pas envoyées par le moteur.

Les champs nouvellement importables sont contrôlés lors de l’écriture et de la restauration : vues/type perçu limités à des valeurs connues, date de réévaluation non négative, déclencheur limité à 500 caractères et avis libre à 2 000. Les textes historiques de zone et côté sont conservés, sans normalisation destructive. Aucun texte n’est exécuté ou chargé dans une WebView.

Le chiffrement de la file Health Connect, les contrôles d’import, le verrou facultatif, le refus du trafic en clair, les limites GPX/JSON/images et les restrictions des composants Android demeurent applicables. Le verrou ne chiffre pas toute la base ; l’export volontaire contient les notes de santé.

La construction conserve les dépendances verrouillées et la vérification stricte de leurs empreintes. Les rapports des cinq tâches, les neuf tests des outils de sécurité, les 22 contrôles du binaire, la correspondance exacte des sources compilées et le certificat essai 2 restent des conditions de sauvegarde finale. Le rapport OSV existant porte sur les 123 mêmes coordonnées et est daté du 16 septembre 2026 ; sa complétude, son âge et le verrou des dépendances sont contrôlés avant réutilisation.

Cette vérification locale ne fournit aucun verdict Google Play Protect. Aucun contournement de Play Protect n’est ajouté ou demandé. Les essais réels sur Galaxy et les audits externes restent distincts des tests locaux.

## Résultat de l’analyse Android

Aucune erreur et aucune nouvelle alerte. Deux recommandations de style UseKtx identiques à 0.16 restent dans AppLock et HealthAutoPreferences ; le succès de `commit()` est explicitement vérifié. Le manifeste, la politique TLS, les règles de sauvegarde et les verrous de dépendances sont identiques à l’archive 0.16 vérifiée (comparaison dans `evidence/surface-and-visual-0.17.json`).
