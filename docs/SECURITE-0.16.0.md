# Revue de sécurité — lot interne 0.16.0

Ce lot ajoute des bornes de charges, une préparation d’exercice et un verrou d’affichage facultatif. La génération des propositions reste locale. Aucune dépendance d’exécution, destination réseau ou composant Android exporté supplémentaire. Seule la permission normale `android.permission.USE_BIOMETRIC` est ajoutée pour l’authentification native du téléphone.

## Verrou facultatif

Le réglage est désactivé par défaut et reste propre à l’appareil. Son activation et sa désactivation exigent une preuve fournie par `BiometricPrompt`, configuré pour la biométrie forte ou les identifiants de verrouillage du système. L’application ne reçoit ni code ni empreinte. Le journal exporté ne contient pas ce réglage ni un état déverrouillé.

À la sortie de l’application, les écrans de données et les dialogues sont retirés. `FLAG_SECURE` empêche les captures et masque l’aperçu récent quand l’option est activée. Le retour demande une nouvelle authentification ; les brouillons restent sauvegardés. Chaque demande a une identité et une durée bornée. Une annulation, un échec, une réponse périmée ou une réponse d’une autre demande ne donne pas accès aux écrans.

Le dialogue de code système peut masquer l’activité. Un succès reçu en arrière-plan n’affiche aucune donnée : il ne peut être consommé que pour la demande correspondante au retour immédiat. Les tests couvrent aussi son expiration, le redémarrage de l’activité et les échecs d’enregistrement du réglage.

Ce verrou n’ajoute pas de chiffrement à l’ensemble de la base et ne protège pas un appareil déjà compromis. Les lectures Health Connect autorisées séparément restent indépendantes du verrou ; leurs données en attente utilisent le stockage chiffré existant. Le comportement de la biométrie et du code système doit encore être essayé sur le Galaxy lors d’une prochaine bêta regroupée.

## Données et intégrité

Une plage doit avoir deux bornes finies, positives ou nulles et ordonnées, sans mélange avec une ancienne liste de graduations. Les conventions de charge restent contrôlées ; une tare inconnue ne devient pas un total. Les liens entre préparation et exercice doivent être cohérents, y compris dans les sauvegardes et après une adaptation. Une correction de matériel ne modifie jamais les résultats déjà effectués.

Le schéma 12 conserve les entrées brutes et les états santé lors de la migration. La construction exige la vérification stricte des dépendances et les cinq tâches habituelles ; le conditionnement exige des tests sans échec ni cas ignoré, la correspondance des sources au build, Android Lint, les 22 contrôles du binaire et le certificat essai 2 attendu. Les neuf tests des outils de contrôle restent requis. Aucun de ces contrôles n’a été désactivé pour préparer ce lot.

La reconstruction du cache a nécessité sept empreintes de métadonnées absentes, contrôlées auprès de Maven Central avant ajout. Aucune empreinte divergente n’a été acceptée et aucun SDK d’exécution n’a été modifié. Voir `evidence/metadata-cold-cache-0.16.json`.

Les résultats effectifs sont enregistrés après réussite dans `evidence/verification.json`, `evidence/apk-security.json` et `evidence/security-gate-tests.txt`. Le rapport d’avis de sécurité des 123 dépendances n’est réutilisé que s’il est complet, lié aux mêmes verrous et âgé de moins de sept jours. Ces contrôles ne constituent ni une certification Google Play Protect ni une garantie d’absence de vulnérabilité.

Sources de mise en œuvre : [authentification biométrique Android](https://developer.android.com/identity/sign-in/biometric-auth) et [BiometricPrompt.Builder](https://developer.android.com/reference/android/hardware/biometrics/BiometricPrompt.Builder).

## Analyse Android

Android Lint ne relève aucune erreur et conserve deux recommandations de style UseKtx, dans HealthAutoPreferences et AppLockModel. Le commit explicite permet de vérifier le résultat d’écriture et de refuser la validation si l’enregistrement échoue. Ces recommandations ne sont ni des alertes de vulnérabilité ni supprimées du rapport.
