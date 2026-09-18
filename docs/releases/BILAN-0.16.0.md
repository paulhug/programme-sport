# Programme Sport — lot interne 0.16.0

Les intégrations sont regroupées dans les sources. **Aucun nouvel APK n’est envoyé pour ce lot** ; la dernière bêta transmise reste la 0.15. La liste des essais à réaliser ensemble lors d’une prochaine livraison est dans `RECETTE-GROUPEE-0.16.md`.

## Matériel et charge précise

Dans **Exercices → Matériel**, deux champs suffisent pour les machines : minimum et maximum, par exemple **10 et 70 kg**. Lors de la préparation de l’exercice, la charge exacte peut ensuite être **52,5 kg**, sans avoir renseigné toutes les graduations. L’échauffement possède sa propre charge. Pour un appareil à tare inconnue, les valeurs restent des kilos ajoutés.

Les anciennes listes sont conservées jusqu’à l’enregistrement explicite des bornes. Changer le matériel ne réécrit aucune charge déjà réalisée. Les bornes ne deviennent pas des paliers inventés ni un maximum personnel. Les suggestions de la 0.15, leurs justifications et les aides RIR/tempo restent présentes.

## Préparation d’un exercice ajouté ou remplacé

L’adaptation propose un échauffement spécifique facultatif pour les 22 mouvements contrôlés déjà couverts par le protocole facile : 1 série de 4 répétitions, charge choisie, avant le travail. L’aperçu présente la préparation et le travail avant leur validation. Retrait, remplacement, réorganisation, annulation et répétition de séance gardent les liens cohérents et conservent les résultats effectués.

Ce protocole concerne une dose de travail facile de 4 à 10 répétitions avec au moins 4 répétitions en réserve. Les échauffements spécialisés lourds, explosifs ou complexes restent à étendre ; il ne remplace pas leurs protocoles.

## Verrouillage facultatif

Depuis **Profil**, l’utilisateur peut activer la vérification native du téléphone : biométrie forte compatible ou code système. Le retour dans l’application masque les écrans sportifs jusqu’au déverrouillage, en conservant les saisies en cours. Aucun code ni gabarit biométrique n’est stocké par l’application. L’option est désactivée par défaut ; lorsqu’elle est active, les captures d’écran sont protégées.

## Vérifications et limites

**457 tests automatisés réussis** : 189 moteur, 56 connecteurs et 212 Android locaux, sans échec ni test ignoré. Les nouveaux parcours matériels et de verrouillage passent sur les API 34, 35 et 36.

Les cinq tâches de construction ont réussi avec vérification stricte des dépendances (227.31 secondes). Android Lint : 0 erreur, 2 recommandations de style UseKtx. Les appels explicites à commit sont conservés pour contrôler le succès d’écriture ; ces recommandations ne sont pas masquées. Le conditionnement exige aussi les 22 contrôles du binaire, les 9 tests des outils de sécurité et le certificat essai 2 attendu. Résultats dans `evidence/verification.json`.

Versions internes : application 0.16.0/code 23, moteur 0.16.0, schéma 12, pack 1.3.0 ; Android minimum 14. La signature essai 2 est conservée. Aucun SDK d’exécution ni domaine réseau ajouté ; la seule nouvelle permission est `USE_BIOMETRIC` pour le dialogue système.

Les tests Android sont locaux, avec Robolectric. L’authentification réelle du Galaxy reste à essayer lors de la prochaine bêta groupée. Le verrou protège l’accès visuel et n’ajoute pas de chiffrement à toute la base. Ces contrôles ne certifient pas Google Play Protect. Les exigences V1 ouvertes, dont les connecteurs directs Samsung/Strava, restent suivies dans `COUVERTURE.md`.

Détails : `LOT-0.16.0.md`, `SECURITE-0.16.0.md`, `RECETTE.md` et `evidence/verification.json`.
