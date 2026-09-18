# Priorité Samsung et camembert — 0.12.0

Les demandes complètent toutes les exigences antérieures, notamment le PDF Android 14 minimum. La connexion Health Connect que l’utilisateur a validée sur son téléphone est conservée.

## Provenance et doublons

Health Connect est le canal de lecture. La reconnaissance Samsung utilise le nom de paquet exact `com.sec.android.app.shealth` provenant des métadonnées Health Connect, conservé dans la provenance des faits. Un libellé libre « Samsung » ou un nom de paquet avec un suffixe ne donne aucune priorité. Les enregistrements de la propre application sont toujours exclus.

Pour les séances importées intactes : même sport connu, débuts distants de 5 minutes maximum, durées avec un rapport maximal de 1,1 et recouvrement d’au moins 90 % de la plus courte. Pour fréquence cardiaque de repos et VFC : même métrique, unité et instant exact. Ces critères proposent un rapprochement fort à vérifier ; ce ne sont pas une preuve universelle que deux applications décrivent le même fait.

Une seule candidature Samsung est requise. Les correspondances ambiguës, activités de type inconnu, valeurs locales corrigées ou activités avec réalisé détaillé ne sont pas remplacées par cette règle. Le poids et la composition corporelle n’héritent pas de cette préférence : les mesures provenant des balances et autres origines restent disponibles.

L’aperçu propose Samsung. La confirmation est une transaction : conserve le fait Samsung, archive les copies reconnues avec une révision portant l’identifiant du fait préféré, exclut les copies des calculs sans supprimer leurs valeurs brutes du journal d’audit. Elle ne supprime rien dans les applications sources. Le traitement fonctionne aussi si Strava est arrivé en premier. Les nouvelles révisions sont confrontées aux données de l’aperçu, jamais à leur ancien horaire.

Un choix explicite « donnée distincte » désactive le remplacement contradictoire et marque cette copie pour la protéger aux imports suivants. Les conflits de choix, aperçus périmés et statuts fabriqués sont rejetés avant toute écriture. Une copie écartée ne ressuscite pas lors d’une relecture. La suppression ultérieure de Samsung ne réactive pas automatiquement une copie archivée ; une réévaluation doit rester explicite.

Les copies déjà dans le journal sont rapprochées lors d’un aperçu qui contient l’une d’elles ; la mise à jour de l’APK ne lance pas de suppression globale de l’historique. Une réinitialisation du suivi puis une lecture de la période permet de revoir les éléments accessibles, sans effacer le journal.

## Pas et sommeil

Les totaux utilisent les intervalles effectivement enregistrés par Samsung. Les plages qui se chevauchent ou se touchent sont fusionnées et coupées aux frontières du jour demandé. Le total Samsung est calculé par l’API officielle sur ces plages ; hors de celles-ci, l’agrégat dédoublonné Health Connect complète la journée avec les autres sources. Une valeur Samsung nulle au sens numérique (zéro enregistré) reste prioritaire. Une absence de données reste inconnue. Les journées de 23 ou 25 heures suivent les limites calendaires locales.

Point détecté pendant l’audit : la lecture brute Android filtre le début des enregistrements, alors que l’agrégation tient compte des intervalles chevauchants. Le correctif lit aussi la veille et vérifie les trous de couverture avec un agrégat Samsung. Toute plage Samsung manquante, source changeante, erreur ou autorisation retirée annule le calcul ; aucun total incomplet n’est confirmé. Un import très fragmenté reste borné en travail et en durée. La validation des performances et des comportements exacts du fournisseur réel reste à faire sur le téléphone.

Référence : [RecordHelper du service Android Health Connect — filtres bruts et agrégés](https://android.googlesource.com/platform/packages/modules/HealthFitness/+/refs/heads/main/service/java/com/android/server/healthconnect/storage/datatypehelpers/RecordHelper.java).

## Camembert

Sixième forme du panneau de mesures de Progression. Chaque part compte les mesures présentes dans un intervalle de valeurs : nombre, part en pourcentage, unité et bornes. Les intervalles vides sont omis, le dernier comprend la borne haute ; une seule valeur donne une part de 100 %. Les parts ne sont ni une addition de kilogrammes ni un modèle de composition corporelle. Les pourcentages de légende sont arrondis.

Les filtres de métrique, unité, période, provenance et source s’appliquent avant le comptage. Les mesures absentes ne deviennent pas zéro. La sélection fonctionne par toucher ou par boutons de légende et résiste à la recréation de l’écran. Les statistiques restent calculées sur les mêmes faits.

## Sources techniques primaires

- [DataOrigin — origine renseignée par la plateforme](https://developer.android.com/reference/kotlin/androidx/health/connect/client/records/metadata/DataOrigin)
- [Agrégats et priorités système Health Connect](https://developer.android.com/health-and-fitness/health-connect/aggregate-data)
- [Lecture des données brutes](https://developer.android.com/health-and-fitness/health-connect/read-data)
- [Samsung Health — fiche officielle de l’application](https://play.google.com/store/apps/details?id=com.sec.android.app.shealth)

Aucun changement des priorités globales de Health Connect : elles restent contrôlées par l’utilisateur dans Android. Le mode préféré propre à Programme Sport est décrit ci-dessus. Pas de nouveau SDK, de nouvelle permission, ni de transmission réseau des données de santé.

## Vérification

**352 tests réussis** : 159 moteur, 47 connecteurs, 146 Android locaux. Aucun échec ni test ignoré. **Lint : 0 anomalie**. Les cinq tâches requises ont réussi en vérification stricte en 289,41 s. **17 contrôles sur l’APK réel réussis** : identité essai 2, version 0.12.0/code 18, minimum API 34, signature, permissions, composants, débogage, réseau et sauvegardes.

La recette du nouveau calcul avec le fournisseur réel sur téléphone reste distincte de ces tests.
