# Vérification 0.11.0

**332 tests réussis** : 153 moteur, 40 connecteurs et 139 Android locaux. Aucun échec ni test ignoré. **Lint : 0 anomalie**. Les cinq tâches finales réussissent en vérification stricte, sans réécriture des dépendances. Les **17 contrôles de l’APK** passent ; l’identité et la signature essai 2 sont vérifiées lors du conditionnement.

## Résultats locaux et limites

Les cinq tâches requises sont : moteur JVM, connecteurs, Android local, assemblage preview et Lint. Le conditionnement compare l’empreinte des sources testées, le manifeste et la signature de l’APK. Les vérifications des dépendances restent strictes et sans réécriture. Les suites `LocalIntegrationTest`, `UiJourneyTest`, `HealthJourneyTest` sont exécutées sur API 34/35/36 ; les autres tests Android utilisent API 36. Les captures des graphiques sont des données fictives de test.

| Contrôle | Scénario |
| --- | --- |
| ObservationAnalyticsTest | Unités, sources et dates séparées ; pondération des moyennes ; jours absents ; calendrier local et changement d’heure ; semaines et mois ; taux vs points de pourcentage ; zéro ; ordre déterministe ; mesures distinctes conservées ; histogrammes et grands nombres |
| ObservationProgressJourneyTest | Cinq formes avec statistiques cohérentes ; toucher un point et ouvrir les valeurs brutes ; restauration des filtres ; sélection vide ; taux en % et validation de leur saisie |
| HealthImportTest | Mise à jour devenue proche d’une autre entrée ou d’une autre source du même lot ; chevauchement d’activités longues ; unités incompatibles ; liaison interdite d’une copie déjà existante |
| HealthIntegrationTest | Mise à jour Samsung synthétique non appliquée sans choix ; conservation d’une seule valeur courante par ID, audit, export/effacement/restauration et relecture idempotente |
| HealthJourneyTest | Avertissement visible, case décochée et choix explicite du conflit ; réglages système ; parcours des autorisations et suppressions précédents |
| Suites antérieures | Journal, migrations, séances, retours aux fiches, calibration, GPX, carte/boucles/200 km, entrées malformées et contrôles de sécurité conservés |

La première exécution complète du lot de graphiques a révélé une erreur du test sur le bouton fixe Fermer : tentative de défilement sans parent défilable. L’action a été corrigée en clic direct ; les assertions de données, des cinq graphiques et du retour restent requises.


Une seconde exécution a exposé une course de synchronisation dans le test de correction de série sur API 35 : le dialogue était fermé après transaction, avant la nouvelle émission Room vers l’écran. Le test vérifie maintenant aussi la valeur réellement persistée, puis laisse avancer la boucle d’interface Robolectric pendant l’attente de la nouvelle révision affichée avant ses assertions de position et de minuteurs. Aucune assertion de conservation n’est retirée.

## Essais sur téléphone à effectuer

1. Sur Android 14/15/16, exporter puis installer par-dessus l’essai 2, sans désinstaller ; conserver séances, matériel, mesures et parcours. Priorité au S25+ Android 16.
2. Ouvrir Progrès avec les données existantes : contrôler poids/kg, taux/%, moyenne, minimum et maximum par comparaison à quelques valeurs brutes. Changer forme, période et source ; fermer et revenir. Vérifier aussi le thème sombre et les grandes polices.
3. Saisir un taux d’appareil en % ; refuser 101 et accepter une valeur connue. Aucune composition inconnue n’est à inventer. Un passage de 20 % à 18 % doit afficher −2 points et −10 % relatifs sur des données de test.
4. Lire Health Connect en autorisant uniquement les catégories souhaitées. Comparer les origines Samsung Health et autres applications, examiner les rapprochements proposés ; relire après import, puis essayer une mise à jour et une révocation de permission. Aucune fusion ni suppression sans choix.
5. Retrouver l’aperçu après fermeture et le réalisé après verrouillage/arrêt forcé. Tester hors ligne les séances, fiches, mesures et graphiques. Les fonctions réseau de carte restent facultatives.
6. Vérifier carte, surcouches, GPX, cinq tentatives de boucles et demande vélo 200 km ; reprendre une recherche incomplète sans perte des propositions existantes.

La connexion Health est confirmée par l’utilisateur ; les scénarios système détaillés ci-dessus, l’installation ADB et le Keystore physique ne sont pas attestés par Robolectric. Les détails de sécurité et les limites du scan d’avis connus restent dans `SECURITE-0.10.1.md`.

Le contrôle de conditionnement a ensuite refusé le numéro interne d’APK resté à 0.10.2/code 16. La configuration est rectifiée en 0.11.0/code 17, puis les cinq tâches et le contrôle de version sont exécutés de nouveau avant livraison. Aucun APK de version incohérente n’est distribué.
