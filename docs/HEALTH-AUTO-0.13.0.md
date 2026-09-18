# Lectures Health Connect facultatives — 0.13.0

Cette étape poursuit les sections 19, 47, 48, 92, 98 et 101.6 du cahier des charges et le complément Android 14. La baseline 0.12.1/code 19 reste conservée. Identité essai 2, minimum 34/cible 37, Room 9 et moteur sportif 0.12 restent inchangés ; la candidate est 0.13.0/code 20.

## Clarification du signalement Play Protect

La capture fournie ensuite montre « Analyse d’appli recommandée » et indique que l’application est inconnue de Play Protect. Elle ne montre ni un classement malveillant, ni un verdict d’analyse terminée. L’utilisateur confirme que l’installation actuelle convient. Le message différent de la version précédente (« développeur inconnu ») n’est disponible que dans sa description. Les contrôles locaux ne constituent pas une certification Google et ne permettent pas de reconstituer cet ancien message.

## Parcours livré

Profil → Health Connect → Lectures automatiques et horaires. Activation volontaire, catégories choisies, période 7/14/28 jours. La lecture en arrière-plan est un choix séparé et requiert la capacité ainsi que la permission Android correspondante. Les réglages locaux ne valent jamais permission système ; une permission déjà accordée ne vaut jamais activation des lectures automatiques.

Deux fenêtres locales par défaut, 15:00 et 23:00, modifiables ou effaçables. Tâches WorkManager ordinaires avec batterie suffisante, délai initial et reprise exponentielle. Aucune alarme exacte ni service de premier plan. Les changements de fuseau sont repris à l’ouverture et lors de la prochaine tâche ; une fermeture forcée ou Doze peut différer les lectures. Les heures sont des opportunités, pas une garantie.

Reprise à l’ouverture, après la fin d’une séance, au retour du réseau lorsque l’application est ouverte, et tentative de fond à sa fermeture si elle est autorisée. Les lectures répétées sont espacées. Health Connect utilise des données présentes sur l’appareil ; Internet n’est donc pas une contrainte de lecture. L’arrivée des nouvelles données Samsung dépend de la synchronisation de Samsung avec Health Connect.

## Journal et concurrence

La lecture automatique prépare le même aperçu chiffré que l’import manuel. Aucun chemin d’écriture vers le journal confirmé ou une prescription depuis le worker. Un aperçu complet déjà en attente est conservé sans changement jusqu’à sa vérification ; les imports, retraits et ambiguïtés restent soumis au parcours de confirmation existant. Samsung prioritaire, exception du poids, protection des corrections et dédoublonnage sont donc conservés.

Un verrou commun évite les lectures manuelles/automatiques concurrentes et protège le rafraîchissement du statut ; une révision de consentement empêche une ancienne tâche d’écraser les réglages nouveaux. Les curseurs et pages sont conservés ensemble dans le stockage chiffré existant. Désactiver/déconnecter annule les travaux ; restauration et effacement désactivent l’automatisme avant le remplacement du journal. Les jetons et le consentement local ne sont pas restaurés depuis un export.

Les préférences privées de planification ne contiennent ni valeur de santé, ni jeton, ni identifiant de mesure. Les paramètres WorkManager se limitent à une génération de réglages, un emplacement d’horaire et sa date souhaitée. Le statut et les dates de tentative/réussite restent visibles, avec le nombre d’éléments en attente.

## Vérifications et limites

La construction stricte finale réussit avec 395 tests : 162 moteur, 56 connecteurs et 177 Android locaux. Elle inclut les corrections des catégories désélectionnées mais toujours autorisées, le signal de fin de lecture après libération du verrou et le rafraîchissement cohérent du statut. Aucun test ne reste en échec ou ignoré. L’APK et sa signature passent les 22 contrôles de sécurité ; les 9 tests des contrôles de livraison réussissent. Lint ne signale aucune erreur et conserve une suggestion de style UseKtx expliquée ci-dessous. Trois versions du point de reprise intermédiaire ont été sauvegardées avant la livraison. Essai physique des lectures de fond, verrouillage, redémarrage, Doze et module Health Connect à effectuer sur téléphone ; Robolectric ne remplace pas le fournisseur système.

Sources officielles consultées le 16 septembre 2026 :

- [Lire des données Health Connect](https://developer.android.com/health-and-fitness/health-connect/read-data)
- [Versions de WorkManager — stable 2.11.2](https://developer.android.com/jetpack/androidx/releases/work)
- [Définir une tâche différée](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)
- [Messages Play Protect pour les développeurs](https://developers.google.com/android/play-protect/warning-dev-guidance)


## Revue de sécurité spécifique

WorkManager 2.11.2 et ses dépendances de support sont les ajouts ciblés. Aucune version runtime existante n’a été remplacée. L’analyse OSV du 16 septembre 2026 porte sur 123 coordonnées Maven avec réponse complète et aucun avis connu ; cela n’est pas une garantie d’absence de vulnérabilité.

Le manifeste compilé conserve les protections de la 0.12.1 et ajoute : permission de lecture HC en arrière-plan (demandée séparément), WAKE_LOCK pour les tâches, RECEIVE_BOOT_COMPLETED pour la reprise, ACCESS_NETWORK_STATE pour les changements de connexion. Le service SystemJobService est public uniquement sous la permission système BIND_JOB_SERVICE. Les deux receivers WorkManager restent privés et non accessibles avant déverrouillage. SystemForegroundService et DiagnosticsReceiver, inutilisés, sont retirés avec FOREGROUND_SERVICE. Les contrôles sur le binaire réel passent de 20 à 22.

Une suggestion Lint « UseKtx » concerne SharedPreferences.edit : la sauvegarde utilise explicitement le résultat booléen de commit() pour détecter un échec d’écriture des consentements. Cette suggestion de style est conservée ; aucune alerte de sécurité n’est supprimée. Les réglages doivent être durables avant de replanifier.

Les métadonnées de tentative sont privées ; les erreurs affichées/logs du worker ne contiennent ni réponse fournisseur ni jeton. Pas d’entrée profonde, d’intent d’import externe, de service de premier plan, d’alarme exacte ni de nouvelle destination réseau. Les contrôles déjà présents sur GPX/JSON/CSV/images et les secrets Keystore restent requis.
