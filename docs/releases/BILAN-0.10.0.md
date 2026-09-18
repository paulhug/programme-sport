# Programme Sport 0.10.0 · suivi Health Connect et reprise

Le connecteur Health Connect peut maintenant suivre les modifications après un premier import, conserver les changements en attente après fermeture et présenter les suppressions signalées par la source. Les exigences et fonctions antérieures restent conservées.

## Ajouts

- Lecture initiale de 7, 14 ou 28 jours, puis suivi par catégorie pour séances, poids, fréquence cardiaque au repos et VFC. Pas et sommeil restent des totaux journaliers du fournisseur.
- Aperçu en attente conservé chiffré. Une interruption reprend depuis la dernière page enregistrée ; la confirmation reste explicite.
- Suppressions détectées présentées avec une case initialement décochée. Seules les copies importées intactes peuvent être retirées ; les activités associées et corrections manuelles sont conservées. Chaque décision est auditable.
- Expiration du suivi signalée avec relecture de la période choisie. Une donnée absente ne devient ni zéro ni suppression présumée.
- Restauration, effacement, déconnexion et réinitialisation du suivi empêchent de reprendre un ancien aperçu. Les curseurs et données non confirmées restent exclus des exports du journal.

## Vérification

**245 tests automatisés réussis** : 135 moteur, 37 services/connecteurs et 73 Android locaux. Aucun échec ni test ignoré. Les cinq étapes de validation (tests des trois modules, APK et Lint) ont réussi. Android Lint : **0 anomalie**. L’écran de suppression a été examiné visuellement. Le conditionnement vérifie la signature de l’essai 2 et la correspondance de l’empreinte des sources avec le code testé.

Les tests utilisent des données synthétiques et des fournisseurs simulés. La base Room et le chiffrement AES-GCM sont exercés localement ; les tests injectent une clé AES, sans prétendre valider le Keystore matériel. Les appels Health Connect, les autorisations système et la reprise après arrêt forcé restent à recetter sur le Galaxy S25+.

## Versions et sauvegardes

Version Android **0.10.0, code 14** ; schéma **9** ; moteur **0.10.0** ; pack **1.3.0**. La signature de l’essai 2 est conservée. Un point de reprise a été sauvegardé pendant le développement, puis les sources, preuves et livrables vérifiés sont sauvegardés ensemble en fin de validation.

L’installation de cet incrément n’est pas nécessaire pour lire ce bilan. Avant toute mise à jour ultérieure, conserver un export JSON du journal. La signature essai 2 demeure distincte des tout premiers APK debug.

## Limites

La lecture reste déclenchée au premier plan. La planification automatique vers 15 h / 23 h, Samsung direct, Strava et la conformité V1 complète restent à poursuivre. Les suppressions antérieures à l’activation du suivi, ou manquées après expiration/réinitialisation, ne sont pas reconstituées. Un total quotidien devenu absent reste conservé jusqu’à une correction manuelle. Aucun effacement n’est déduit d’une absence de réponse.

Guide complet : `docs/HEALTH-CONNECT-0.10.0.md`. Scénarios physiques : `docs/RECETTE.md`. Exigences restantes : `docs/COUVERTURE.md`.
