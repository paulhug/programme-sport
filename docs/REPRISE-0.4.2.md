# Reprise et carte — 0.4.2

Cet incrément prolonge le cahier des charges 1.9.1 et toutes les demandes
complémentaires. Il ne constitue pas la livraison de la V1 complète.

## Parcours et attente

- Les boucles valides apparaissent à mesure que les orientations sont traitées.
  Une proposition peut être consultée et enregistrée pendant la suite du calcul.
- Le tri des nouvelles propositions ne change pas la boucle sélectionnée.
- Le temps écoulé est visible en secondes. « Arrêter la recherche » conserve les
  résultats obtenus. Les réponses tardives d’une demande annulée sont ignorées.
- « Réessayer avec les mêmes paramètres » conserve le départ, la distance,
  l’activité et les orientations de la dernière demande. Modifier le départ, l’activité ou la cible
  annule cette ancienne possibilité de relance.
- Une réponse de surcharge du serveur vélo est distinguée d’un point de passage
  introuvable. Elle ne devient ni un tracé vide ni une activité réalisée.
- L’autorisation explicite des vélos dans les données OpenStreetMap est prise en
  compte lorsqu’elle précise une restriction générale. Une interdiction propre
  aux vélos, la nécessité de descendre du vélo ou l’obligation d’utiliser une piste
  latérale continuent d’écarter le candidat.

La fermeture immédiate d’un calcul déjà lancé sur le serveur n’est pas garantie.
L’arrêt empêche les requêtes suivantes et les mises à jour tardives de l’écran.
L’appel réseau en cours garde ses délais de connexion et de lecture bornés.

## Réessai réel

Essais du 15 septembre 2026 au départ de la **place de la République à Paris**,
lieu public de contrôle, sans utiliser le domicile de l’utilisateur. Profil
`fastbike-verylowtraffic`, cible 200 km, cinq orientations de l’algorithme existant.

| Orientation | Résultat du service | Décision du lecteur d’accès |
| --- | --- | --- |
| 1 | 215 781 m, 5 792 points | Refus : un passage porte `bicycle=no` |
| 2 | HTTP 400, calcul interrompu par le watchdog du service | Aucun tracé utilisable reçu |
| 3 | 208 991 m, 5 870 points | Refus : plusieurs tronçons imposent une piste latérale |
| 4 | 209 425 m, 5 785 points | Refus : un passage porte `bicycle=no` |
| 5 | 210 354 m, 6 555 points | Accepté par le lecteur Kotlin ; export/import GPX vérifié |

Une première tentative a également renvoyé HTTP 400 sans corps conservé. Le
second essai de cette même orientation a fourni le tracé de 215 781 m. Une boucle
courte de contrôle a répondu : 5 394 m. Les requêtes et les réponses sont conservées
dans `docs/evidence/retry-*`. Le script `tools/probe_public_bicycle.py` permet de
répéter un essai explicite ; il ne s’exécute pas dans les tests ordinaires.

**210,354 km n’est pas 200 km exactement** : l’écart est de +10,354 km (+5,18 %).
Il reste affiché dans l’application. La limite de 200 km porte sur la cible
saisie. Ces essais ne prouvent ni une distance garantie ni l’accessibilité actuelle
sur le terrain. Ils ne constituent pas cinq boucles cyclables garanties.

## Identité de l’application d’essai

Les sources et l’APK 0.4.1 ont été récupérés et leur intégrité vérifiée après la
disparition de l’environnement local. La clé de signature debug précédente n’a
pas pu être récupérée. Une nouvelle clé ne peut pas mettre à jour cette installation.

L’essai 0.4.2 utilise donc une variante séparée :

| Élément | Version installée précédemment | Nouvel essai |
| --- | --- | --- |
| Identifiant Android | `com.programmesport.adaptive.debug` | `com.programmesport.adaptive.preview` |
| Libellé | Programme Sport · essai | Programme Sport · essai 2 |
| Signature | Clé précédente, indisponible ici | Nouvelle clé de développement, sauvegardée séparément |
| Données | Journal de l’ancienne installation | Journal indépendant, initialement vide |

Pour retrouver le journal dans l’essai 2 : exporter son JSON dans **Profil** de
l’ancienne application, puis vérifier et restaurer ce fichier dans **Profil** de
la nouvelle. L’ancienne application peut rester installée. Ne pas présenter ce
nouvel APK comme une mise à jour compatible à installer par-dessus l’ancien.

Le contrat de journal reste 6 et le pack 1.3.0. Aucun résultat sportif n’est prérempli
par le calcul d’un itinéraire. La clé d’essai n’est pas une clé de production.

## Références techniques vérifiées

- [BRouter — service et profils](https://brouter.de/brouter/).
- [Profil vélo route utilisé](https://brouter.de/brouter/profiles2/fastbike-verylowtraffic.brf) :
  un profil peut pénaliser un passage à pied sans l’exclure ; le lecteur local garde
  donc son contrôle des restrictions propres au vélo.
- [OpenStreetMap — hiérarchie des permissions d’accès](https://wiki.openstreetmap.org/wiki/Key:access) :
  un mode explicite précise la permission générale. Cette interprétation des données
  ne remplace pas la signalisation observée sur place.

Les résultats de compilation et tests exécutés sont consignés séparément dans
`RECETTE.md`. Les résultats historiques 0.4.1 restent archivés et ne constituent
pas la preuve d’exécution de la 0.4.2.
