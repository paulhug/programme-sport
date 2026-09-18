# Mesures et doublons — 0.11.0

## Lecture des graphiques

Depuis **Progrès → Vue générale**, choisir la mesure et la période. Les filtres supplémentaires permettent de choisir la provenance (manuelle/importée/estimée), la source, le regroupement et la statistique affichée. La sélection se conserve lors d’une recréation de l’écran. Si des données d’une même mesure utilisent plusieurs unités, un choix d’unité est proposé : elles ne sont jamais mélangées dans le même calcul.

| Forme | Lecture |
| --- | --- |
| Courbe | Valeurs aux dates disponibles ; les lignes facilitent la lecture mais n’ajoutent aucun point observé |
| Barres | Valeurs, avec origine verticale zéro ; pas de somme arbitraire des poids ou pourcentages |
| Points | Valeurs isolées selon leur date |
| Min–max | Étendue observée de chaque groupe et point de moyenne |
| Répartition | Nombre de mesures brutes dans huit intervalles au maximum ; dernier intervalle inclusif |

Toucher le graphique ou utiliser Précédent/Suivant pour consulter une valeur ou un groupe. Les axes indiquent unité et dates ou bornes de valeurs. Le graphique temporel affiche au plus les 180 derniers points de la sélection ; un message l’indique. Les statistiques et le tableau brut portent toujours sur toute la sélection.

Regroupements : chaque mesure, jour, semaine civile débutant lundi, mois civil ; fuseau affiché. Ces semaines sont uniquement un regroupement de lecture et n’imposent aucun calendrier d’entraînement. Aucun jour absent n’est remplacé par zéro. La moyenne globale est calculée sur toutes les observations retenues, et non sur une moyenne de moyennes de groupes de tailles différentes. La médiane n’est pas une projection. Une seule valeur ne permet pas de calculer une évolution.

La variation absolue va de la première à la dernière observation retenue. Pour une mesure en %, elle s’exprime en points de pourcentage : de 20 % à 18 %, c’est −2 points. La variation relative est distincte : −10 % dans cet exemple. Elle reste inconnue lorsque la valeur initiale est zéro. Les valeurs brutes conservent leur précision numérique et leur provenance ; leur consultation n’écrit aucun événement.

## Composition corporelle

Poids et masses grasse/musculaire/eau en kg restent distincts des trois nouvelles mesures de taux en %. Une saisie de taux doit être comprise entre 0 et 100. Les données BIA restent des estimations d’appareil, sans conversion implicite entre masses et taux ; elles ne modifient pas seules les charges prescrites. Les anciennes photos corporelles ne sont pas injectées dans le journal.

Health Connect continue de lire les six catégories existantes. Les taux et masses BIA peuvent être saisis manuellement ; cette version ne demande pas de nouvelles permissions pour les importer automatiquement. Aucune donnée personnelle n’est incluse dans les captures de test.

## Vigilance sur les doublons Health

Les identifiants source stables évitent la répétition d’un même import. Un doublon possible dans le journal ou dans le même lot reste décoché. Cela couvre désormais une **mise à jour** dont la nouvelle heure la rapproche d’une autre entrée : elle n’est plus présélectionnée comme une modification ordinaire.

Les comparaisons de mesures tiennent compte de l’unité. Les activités de sport compatible sont signalées à moins de cinq minutes, ou lorsqu’au moins 90 % de la plus courte se recouvre avec une durée variant de 10 % au maximum. Ces seuils signalent une ressemblance ; ils ne prouvent pas l’identité des activités. Les contrôles ne promettent pas la détection de tous les doublons possibles.

Les sources proches sont affichées pour permettre de comparer Samsung Health, une montre ou une saisie. Associer une nouvelle source à une activité existante conserve son réalisé. Une mise à jour déjà matérialisée ne peut pas être associée ailleurs en laissant une ancienne copie comptée : seule sa révision explicitement choisie est proposée. Les protections des corrections manuelles, tombstones, changements de journal depuis l’aperçu et suppressions source restent en place.

Pour pas et sommeil, l’application conserve les agrégats Health Connect plutôt que d’additionner les enregistrements de chaque application. Le fournisseur tient compte des priorités choisies par l’utilisateur pour les catégories prises en charge. [Documentation Android sur les agrégats et doublons](https://developer.android.com/health-and-fitness/health-connect/aggregate-data).

## Sécurité et limites

Pas de nouvelle bibliothèque graphique, permission réseau/santé, serveur ou code téléchargé. Les graphiques sont natifs et calculés localement. Le contrôle de la signature, du manifeste final et des protections 0.10.1 reste requis. Le test de vulnérabilités connues conserve le rapport du 16 septembre 2026, associé à l’empreinte identique des dépendances ; aucun changement de dépendance dans ce lot. La sécurité n’est pas une garantie de risque nul.

Le suivi automatique en arrière-plan, Samsung direct, Strava et les autres points ouverts de la V1 restent à développer. Le retour utilisateur confirme la connectivité Health ; la recette complète sur S25+ et les appareils Android 14/15 reste distincte des tests Robolectric.
