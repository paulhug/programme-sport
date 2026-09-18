# Programme Sport 0.11.0 — Progression, doublons et Android 14

Le PDF `Message_Work_Android_14_Minimum.PDF` a été lu intégralement et ajouté au cadre initial. Une sauvegarde 0.10.1 a précédé les changements. Le passage minimal à Android 14 a ensuite été compilé, testé et sauvegardé séparément en 0.10.2 avant ce lot de graphiques.

## Ajouts

- **Progression : cinq formes** — courbe, barres, points, min–max avec moyenne, histogramme de répartition. Poids, masses, taux et autres mesures enregistrées peuvent être consultés avec leur unité.
- **Filtres et statistiques** — période, source, provenance, chaque mesure/jour/semaine/mois ; moyenne, médiane, minimum, maximum, dernière valeur et variations absolue/relative. Les données manquantes ne deviennent pas zéro. Les unités ne sont pas mélangées.
- **Valeurs brutes consultables**, avec date et provenance ; les choix de présentation se conservent après recréation de l’écran. Pour les séries longues, seuls les 180 derniers points sont dessinés et cela est indiqué ; les statistiques et la liste brute gardent toute la période choisie.
- **Composition corporelle en %** — trois taux supplémentaires à saisir comme estimations d’appareil, distincts des masses en kg. Aucun pourcentage n’est déduit automatiquement de mesures anciennes. Les catégories Health Connect restent les six déjà disponibles ; cette bêta n’ajoute pas leur import automatique.
- **Doublons Health renforcés** — une mise à jour ressemblant à une autre entrée reste décochée. Les sources proches sont affichées dans l’aperçu, y compris celles du même lot. Les activités longues presque entièrement superposées sont aussi signalées. Une ressemblance demande une décision, sans suppression automatique.
- **Android 14 minimum** — minSdk 34, compilation et cible API 37 stables conservées ; accès à Health Connect par les réglages système.

## Vérifications

**332 tests réussis** : 153 moteur, 40 connecteurs et 139 Android locaux. Aucun échec ni test ignoré. **Lint : 0 anomalie**. Les cinq tâches finales réussissent en vérification stricte, sans réécriture des dépendances. Les **17 contrôles de l’APK** passent ; l’identité et la signature essai 2 sont vérifiées lors du conditionnement.

La validation intermédiaire 0.10.2 avait réussi 313 tests et 17 contrôles APK. Les tests Android sont locaux avec Robolectric et des données synthétiques : les suites journal/séances/Health couvrent Android 14, 15 et 16. Les nouvelles statistiques et les parcours de graphiques ont leurs propres contrôles. La première exécution du nouveau parcours brut a échoué sur une tentative de défilement du bouton fixe Fermer ; le test a été corrigé sans désactiver de protection applicative.

Les dépendances n’ont pas changé : le rapport OSV du 16 septembre 2026, portant sur 116 coordonnées Maven runtime sans avis connu retourné, correspond toujours à l’empreinte exacte des verrous. Les protections de la bêta 0.10.1 restent activées : contrôle strict des dépendances, débogage désactivé, HTTPS et hôtes restreints, imports et images bornés, composants publics contrôlés et sauvegardes automatiques exclues. Ces contrôles ne garantissent pas un risque nul.


Une seconde exécution a exposé une course de synchronisation dans le test de correction de série sur API 35 : le dialogue était fermé après transaction, avant la nouvelle émission Room vers l’écran. Le test vérifie maintenant aussi la valeur réellement persistée, puis laisse avancer la boucle d’interface Robolectric pendant l’attente de la nouvelle révision affichée avant ses assertions de position et de minuteurs. Aucune assertion de conservation n’est retirée.

## Installation

Sur Android 14 ou plus récent, exporter le journal JSON puis installer **Programme-Sport-0.11.0-essai2.apk** par-dessus Programme Sport · essai 2, **sans désinstaller**. Même application et signature que les essais 2 depuis 0.4.2 ; versionCode 17. Base 9 et pack 1.3.0 inchangés ; moteur versionné 0.11.0 pour tracer les nouveaux calculs descriptifs et décisions d’import, sans changement des coefficients sportifs.

Ouvrir **Progrès → Vue générale**, choisir une mesure puis la forme du graphique. **Sources et calculs du graphique** donne accès aux filtres. Les mesures peuvent être ajoutées depuis la même page. Les valeurs brutes et le journal permettent de vérifier les origines avant de corriger une entrée.

## Limites et suite

Ton retour confirme que la connexion Health fonctionne sur ton téléphone. Il ne valide pas à lui seul tous les types de données, les doublons, les permissions révoquées ou le Keystore. L’installation et la recette complète du Galaxy S25+ sous Android 16 restent à réaliser ; aucun téléphone physique n’a été utilisé ici.

Les graphiques ne dédoublonnent pas silencieusement des mesures distinctes déjà conservées volontairement. Les contrôles à l’import sont prudents et ne détectent pas forcément chaque doublon. Le journal et ses corrections restent la référence.

La synchronisation automatique, Samsung direct, Strava, la signature de production durable et les autres points V1 restent ouverts. Le PDF n’annule aucun de ces objectifs. Détails : `docs/ANDROID14-0.10.2.md`, `docs/PROGRESSION-0.11.0.md`, `docs/RECETTE.md`, `docs/COUVERTURE.md`.

Le contrôle de conditionnement a ensuite refusé le numéro interne d’APK resté à 0.10.2/code 16. La configuration est rectifiée en 0.11.0/code 17, puis les cinq tâches et le contrôle de version sont exécutés de nouveau avant livraison. Aucun APK de version incohérente n’est distribué.
