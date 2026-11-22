# Risques futurs — l'application au repos (à partir du 23/11/2026)

L'appli va rester plusieurs mois sans maintenance. Ce document liste ce qui peut casser **sans qu'on touche au code**, comment le reconnaître et comment le réparer. Chaque ligne indique le service, ce qui casse, le symptôme visible, puis le correctif.

## 1. Services gratuits utilisés

### Carte et lieux

| Service | Ce qui casse | Symptôme | Correctif |
|---|---|---|---|
| IGN Géoplateforme `data.geopf.fr` | Changement de couche ou de clé publique | Fond Rando ou Satellite France gris, bandeau « Fond de carte indisponible » | Mettre à jour les identifiants de couches dans `MapLibreRouteRenderer` |
| OpenFreeMap `tiles.openfreemap.org` | Fermeture ou changement de schéma | Fond Routes vide, calques vectoriels (points d'eau, refuges…) absents | Basculer sur un autre fournisseur OMT, comme MapTiler gratuit ou un auto-hébergement PMTiles |
| Waymarked Trails, CyclOSM | Quota ou arrêt | Calques rando, VTT, vélo et pistes vides, carte intacte | Rien à faire, ou retirer le calque |
| EOX Sentinel-2, orthophotos nationales (USGS, PNOA, PDOK, NRW, basemap.at, swisstopo) | Changement d'URL | Satellite flou ou absent dans un pays | Corriger l'URL dans `OpenOrthophotos.kt`. Les sources sont indépendantes : une panne ne touche qu'un pays |
| Terrarium AWS `s3.amazonaws.com/elevation-tiles-prod` | Fin du jeu de données ouvert | Plus de 3D ni de relief hors modules téléchargés | Passer à une autre source d'altitude (Copernicus DEM, Mapzen mirror) |
| Photon `photon.komoot.io` | Limitation de débit | Recherche hors France vide (« recherche indisponible ») | Mettre en place un autre Photon public ou Nominatim, avec un en-tête identifiant |
| Overpass `overpass-api.de` | Saturation fréquente | L'IA ne trouve ni lieux ni points d'eau | Télécharger les régions en « Données détaillées » : la base locale est lue avant Overpass |

### Itinéraires, météo et données hors ligne

| Service | Ce qui casse | Symptôme | Correctif |
|---|---|---|---|
| BRouter `brouter.de` | Quota ou arrêt du serveur public | « Calcul impossible » pour tous les itinéraires | Pointer vers une autre instance BRouter, ou basculer sur le routage IGN |
| Open-Meteo | Quota | Météo absente des préparations de sortie | Aucun effet ailleurs |
| Geofabrik `download.geofabrik.de` | Nouvelle redirection, nouveau format de nom | « Échec » au téléchargement des Données détaillées | Le motif d'URL est dans `MapNetworkPolicy.extractPath`. Le 20/11, la redirection vers l'extrait daté a été ajoutée |

## 2. IA

- **Noms de modèles** : `mistral-medium-latest`, `mistral-small-latest`, `mistral-large-4`, `ministral-3-3b`, `claude-sonnet-5-5`, `claude-haiku-5-5`.
  - Un modèle retiré par son éditeur répond par une erreur 400 ou 404. L'appli affiche « Mistral a refusé la demande… » ou « …a répondu une erreur 404 » et passe au fournisseur suivant.
  - Correctif : changer l'identifiant dans les constantes du protocole (`MistralProtocol`, `AnthropicProtocol`).
- **Budget Mistral** : 25 €/mois. Au plafond, le texte « Mistral : plafond atteint » apparaît sous la réponse, et Claude, puis Gemma, prennent le relais.
- **Recherche web Mistral** (Conversations API, `web_search`) : c'est une fonction bêta, susceptible d'évoluer. Si elle disparaît, les réponses restent possibles mais sans sources web.
- **Gemma local** : le fichier du modèle est conservé sur le téléphone, et aucune dépendance réseau n'est nécessaire.

## 3. Android et Samsung

- **Mise à jour d'Android (16 et suivants)** : les permissions de premier plan et de santé peuvent se durcir.
  - Symptôme : la synchronisation échoue, ou l'enregistrement GPS s'arrête écran éteint.
  - Où regarder : les déclarations du service `shortService` et `Health Connect` dans le manifeste.
- **Samsung Health** : l'accès passe par Health Connect. Si Samsung change sa façon de partager les données, l'écran Santé affiche « Pas de donnée Santé enregistrée depuis le … ».
- **Signature de l'APK** : on la garde. Sans la même clé, une mise à jour exige une désinstallation, donc la perte des données locales. Faire une sauvegarde chiffrée avant toute réinstallation.

## 4. Premier geste en cas de panne

1. Ouvrir la carte, puis un itinéraire, puis l'assistant. Noter ce qui échoue et le message exact.
2. Le message dit qui a échoué (fournisseur, code). Il désigne la ligne correspondante dans ce document.
3. Les données personnelles (journal, santé, programmes) sont locales et chiffrées. Aucune panne de service extérieur ne les touche.
