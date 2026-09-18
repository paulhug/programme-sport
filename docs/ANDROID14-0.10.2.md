# Modification ciblée Android 14 minimum — étape 0.10.2

Le supplément PDF est lu intégralement et conservé dans `docs/specification/`. Il remplace uniquement le minimum Android antérieur. Tous les autres objectifs restent applicables. Les graphiques et le dédoublonnage font l’objet d’un lot suivant, demandé séparément par l’utilisateur.

## État vérifié avant modification

| Élément | Avant | Après visé |
| --- | --- | --- |
| Application minimum | Android 9 / API 28 | Android 14 / API 34 |
| targetSdk / compileSdk | 37 / 37 | 37 / 37 conservés |
| SDK installé | Android 17, API 37.0, révision 2, PreviewSdkInt 0 | Identique, stable |
| versionName / code | 0.10.1 / 15 | 0.10.2 / 16 |
| applicationId bêta | com.programmesport.adaptive.preview | Identique |
| Schéma de base / moteur / pack | 9 / 0.10.1 / 1.3.0 | Identiques dans cette étape |
| Outils | AGP 9.4.0, Gradle 9.6.0, Kotlin 2.3.21, KSP 2.3.12, Build Tools 36.0.0 | Identiques |

L’APK, les sources et le bilan 0.10.1 ont été comparés à leurs empreintes sauvegardées : concordance. Un point identifiable `Programme-Sport-avant-Android14-0.10.1.zip` est sauvegardé avant changement. La signature est conservée ; aucune clé ni aucun secret n’est reproduit ici.

## Périmètre

Minimum relevé uniquement dans le module application. Les bibliothèques internes gardent leurs bornes actuelles ; c’est le manifeste final de l’application qui interdit l’installation sur Android antérieur à 14. Aucune suppression générale d’AndroidX ou des vérifications de disponibilité. Le parcours invitant à installer l’ancienne application Health Connect est remplacé par les réglages système ; indisponibilité, permissions et saisie manuelle restent gérées.

Les règles sportives, coefficients, graphiques et données ne changent pas dans cette étape. Aucun maxSdkVersion et aucune migration destructive ne sont ajoutés. Le minimum ne remplace pas un audit de sécurité.

## Validation

313 tests réussis : 142 moteur, 40 connecteurs, 131 Android locaux. Aucun échec ni test ignoré. Les trois suites étendues exécutent 78 scénarios sur API 34/35/36 ; les autres tests Android restent sur API 36. Lint : 0 anomalie. Les cinq tâches de construction ont réussi en vérification stricte, sans réécriture des verrous. Deux captures, Aujourd’hui API 34 et aperçu Health API 36, ont été relues visuellement. Les suites de journal, de séance et de Health Connect sont étendues aux API 34, 35 et 36. Ce sont des tests locaux Robolectric ; aucun téléphone réel n’est connecté à cet environnement. L’utilisateur confirme le fonctionnement de la connexion Health sur son S25+ sous Android 16 ; ce retour ne vaut pas validation de toutes les métriques, des permissions révoquées ou de l’absence de doublons.

L’automatisation de la synchronisation était déjà non livrée dans 0.10.1. Elle demeure une exigence ouverte ; cette modification du minimum ne la supprime pas et ne la déclare pas réalisée. La recette physique complète (installation par-dessus, verrouillage, arrêt forcé, système Health et Keystore) reste à effectuer.

Références : [Android 17 stable](https://android-developers.googleblog.com/2026/06/Android-17.html) ; [Health Connect système](https://developer.android.com/health-and-fitness/health-connect/get-started).
