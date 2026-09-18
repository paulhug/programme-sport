# Vérification 0.10.0 — changements Health Connect

**245 tests automatisés réussis** : 135 moteur, 37 services/connecteurs et 73 Android locaux. Aucun échec ni test ignoré. Les cinq étapes de validation (tests des trois modules, APK et Lint) ont réussi. Android Lint : **0 anomalie**. L’écran de suppression a été examiné visuellement. Le conditionnement vérifie la signature de l’essai 2 et la correspondance de l’empreinte des sources avec le code testé.

## Contrôles ajoutés

| Suite | Risque vérifié |
| --- | --- |
| `HealthSynchronizerTest` | Page interrompue, reprise au curseur durable, expiration, ordre mise à jour/suppression, ID inconnu, élargissement de période, continuation invalide, correction ancienne connue, donnée créée pendant la lecture, révocation, reprise sans nouvelle lecture et acquittement périmé |
| `HealthSyncIntegrationTest` | Point chiffré retrouvé après réouverture Room, exclusion des exports, nonces et authentification, restauration invalidant le suivi, retrait explicite auditable, correction et activité liée protégées, arrêt après commit avant acquittement |
| `HealthMappingTest` | Mise à jour ancienne connue autorisée sans élargir les nouveaux imports ni accepter de données futures |
| `HealthJourneyTest` | Suppression initialement décochée, affichage de la valeur locale, choix explicite, confirmation distincte de réinitialisation du suivi |
| `UpgradeTest` | Migration depuis le schéma 8 et conservation des séances/minuteurs/corrections des versions antérieures |

Les suites antérieures restent exécutées. Les contrôles Android sont locaux, avec Robolectric API 36. La crypto utilise une clé de test injectée ; le Keystore réel du téléphone n’est pas simulé comme déjà validé. Les tests de fournisseurs reproduisent les réponses/erreurs, pas un accès à des données privées.

La première compilation des nouveaux tests Android a détecté une fixture d’activité manuelle dépourvue de provenance obligatoire ; la fixture a été complétée. Il ne s’agissait pas d’un défaut du produit. La revue du code a ensuite identifié une course entre la fin de la lecture initiale et l’arrivée d’une nouvelle mesure : le flux de changements utilise maintenant l’heure de réception et les deux tests dédiés vérifient sa conservation, sans accepter une mesure future.

## Recette à effectuer sur Galaxy S25+

1. Exporter le journal, mettre à jour l’essai 2, vérifier séances, matériel, allures, historique et cartes.
2. Autoriser une catégorie Health Connect ; demander l’aperçu. Fermer l’application avant confirmation, puis rouvrir l’écran : retrouver les éléments sans lecture automatique du fournisseur.
3. Confirmer un import, le modifier dans la source, puis actualiser : obtenir une proposition de mise à jour sans seconde copie. Élargir 7 jours vers 28 jours et contrôler les éléments supplémentaires.
4. Supprimer dans la source une copie importée intacte. Actualiser : vérifier la date de détection et la case décochée. La cocher puis confirmer : disparition du journal actif, audit conservé dans le JSON.
5. Refaire le scénario avec une mesure corrigée localement, puis avec une activité manuelle associée : la valeur locale doit rester conservée, sans case de retrait.
6. Fermer pendant une lecture paginée ; reprendre. Fermer après confirmation puis rouvrir : aucun double comptage. L’étape exacte doit être instrumentée sur l’appareil pour reproduire l’arrêt entre transaction et acquittement.
7. Retirer une permission ; retrouver les autres catégories. Déconnecter ; vérifier le suivi vide et les faits confirmés conservés.
8. Préparer un aperçu, restaurer un ancien journal puis essayer cet aperçu : il doit être refusé. Refaire une lecture.
9. Réinitialiser uniquement le suivi : lire le message, annuler, puis confirmer. Vérifier le journal inchangé et la prochaine lecture complète de la période choisie.
10. Contrôler pas/sommeil autour de minuit et des changements d’heure : journée en cours indiquée partielle, absence distincte du zéro. Comparer avec les totaux du fournisseur.
11. Vérifier chiffrement/reprise avec Android Keystore réel, verrouillage/déverrouillage, rotation et caractères agrandis. Ne pas conclure que ces essais ont été effectués à partir des seuls tests Robolectric.

Expiration du token et erreurs répétées sont couvertes par des réponses contrôlées ; la recette réelle prolongée reste ouverte. Aucune synchronisation de fond n’est ajoutée dans cette étape. Voir `HEALTH-CONNECT-0.10.0.md` et les recettes archivées.
