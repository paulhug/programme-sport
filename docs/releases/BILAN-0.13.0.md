# Programme Sport 0.13.0 — bêta essai 2

Cette version poursuit le cahier des charges initial et tous les compléments. Elle ajoute des lectures Health Connect automatiques facultatives, avec aperçu avant confirmation. La V1 complète reste en développement.

## Nouveautés

**Profil → Configurer Health Connect → Lectures automatiques et horaires** :

- Activation volontaire et catégories choisies ; les lectures sont désactivées à la mise à jour tant que vous ne les activez pas.
- Horaires locaux 15:00 et 23:00, modifiables ou effaçables, période 7/14/28 jours.
- Permission Android distincte pour la lecture de fond, uniquement si cette capacité est disponible et choisie. Repli dans l’application si elle manque.
- Dernière tentative, dernière lecture réussie, état et nombre d’éléments en attente ; bouton **Synchroniser maintenant**.
- Reprise à l’ouverture, après une séance et au retour du réseau lorsque l’application est ouverte. Travail de fond à la fermeture et aux horaires choisis, sous réserve d’autorisation et de la batterie.

Les horaires restent approximatifs : Android peut retarder une tâche. Health Connect lit les données présentes sur le téléphone ; leur arrivée depuis Samsung dépend de Samsung. Aucun envoi de données de santé à un serveur.

**La récupération automatique prépare un aperçu chiffré.** Elle ne confirme pas un import. Un aperçu déjà prêt reste intact jusqu’à sa vérification ; il peut temporairement suspendre de nouvelles lectures. Revenez dans Health Connect pour le confirmer. Les règles Samsung prioritaire, poids de balance, dédoublonnage et protection des corrections restent actives dans cet import. Une lecture ne modifie jamais la séance en cours.

## Vérification

**395 tests automatisés réussis** : 162 pour le moteur, 56 pour les connecteurs et 177 contrôles Android locaux, sans échec ni test ignoré. Les cinq tâches de construction et vérification ont réussi avec contrôle strict des dépendances. Les correctifs de concurrence et de conservation des catégories en attente sont inclus dans ces résultats.

**22 contrôles de sécurité sur l’APK réussis**, ainsi que **9 tests des contrôles de livraison**. La signature correspond à l’identité essai 2 conservée. Android Lint : **0 erreur**, une suggestion de style « UseKtx » conservée pour pouvoir vérifier l’échec d’écriture des réglages. Analyse OSV complète du 16 septembre 2026 : 123 coordonnées Maven, aucun avis connu retourné. Ces contrôles ne garantissent pas l’absence de vulnérabilité.

Les captures des réglages ont été examinées ; les essais Android utilisent des services simulés sur API 34/35/36. La planification avec le vrai fournisseur sur téléphone et le verdict Google Play Protect ne sont pas validés ici.

Android minimum 14/API 34 ; cible et compilation API 37 stables, versionCode 20. Identité et signature essai 2 conservées. Moteur sportif 0.12.0, Room 9 et pack 1.3.0 inchangés. Nouvelle dépendance ciblée : WorkManager stable 2.11.2 ; verrous et empreintes contrôlés. Aucun autre composant runtime existant n’a été remplacé pour cette étape.

Les permissions supplémentaires servent à la lecture de fond et à la planification (reprise au démarrage, suivi réseau, maintien bref du processeur). Le service de tâches est protégé par une permission système ; aucun service de premier plan, alarme exacte, écriture Health Connect ou accès GPS n’est ajouté. Les composants historiques et inutilisés restent retirés.

La capture Play Protect fournie montre une **demande d’analyse d’application inconnue**. Elle ne montre pas une détection malveillante ni un résultat d’analyse terminée. L’utilisateur confirme l’installation actuelle ; le message différent de l’ancienne version n’est pas disponible mot pour mot. Les contrôles de cette bêta ne constituent pas une certification Google.

## Installation et essai

Exporter le journal JSON puis installer par-dessus **Programme Sport · essai 2**, sans désinstaller. Vérifier la disponibilité Health, activer les seules catégories souhaitées et les lectures automatiques. Enregistrer d’abord ces choix ; si vous choisissez la lecture de fond, accorder ensuite son autorisation dédiée. À la première lecture, vérifier l’aperçu puis confirmer l’import.

La désactivation et la déconnexion annulent les travaux planifiés. Une restauration ou un effacement du journal désactive les lectures automatiques ; les autorisations système et jetons ne sont pas rétablis par le fichier de sauvegarde.

La planification avec écran verrouillé, redémarrage, Doze, retrait des permissions et le vrai fournisseur Health Connect restent à vérifier sur le Galaxy S25+. Les tests Android locaux ne reproduisent pas ces conditions physiques. Les connexions directes Samsung/Strava, synchronisation cloud, packs signés, signature de publication durable et autres exigences ouvertes restent au suivi.
