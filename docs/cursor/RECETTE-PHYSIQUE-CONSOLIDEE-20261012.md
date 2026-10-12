# Recette physique consolidée — pas une APK

12 octobre 2026. À exécuter sur le Galaxy déjà utilisé, après une autorisation explicite du propriétaire. Ce fichier ne construit pas d'APK, ne lance pas une Release, ne crée pas de clé et ne remplace pas une signature.

Le candidat déjà décrit est 0.46.0, code 56, source `eaa99df1`. Il n'a pas les correctifs postérieurs (diagnostic Gemma sans textes personnels, portes Santé, chaîne de lieu). L'archive du run 65 expire le 13 octobre 2026 à 13:14 UTC. Elle n'est pas l'APK de cette recette. Une APK Preview unique, plus tard, utiliserait la clé Preview historique, le même applicationId, et le HEAD d'assemblage alors autorisé. Si Android refuse la mise à jour, on s'arrête. On ne désinstalle pas pour contourner un refus.

## Gemma — une phrase réellement générée

G46-AI-01 reste ouvert. Le protocole détaillé est `docs/cursor/RECETTE-GEMMA-GALAXY-20261012.md`. On ne le recommence pas comme diagnostic théorique.

Succès : une réponse apparaît sous la bulle sans la mention « Réponse du moteur local, sans le modèle », et le diagnostic expurgé (bouton « Copier le diagnostic sans les textes », présent à partir de `63759c0`, absent du candidat `eaa99df1`) ne contient ni l'invite ni le texte produit. Échec qui ne compte pas : le fichier fait environ 2,41 Go, ou le bandeau dit « prêt à essayer ». Cela veut dire installé, pas généré. Si la rangée « Test brut du modèle » manque, s'arrêter. Pas de nouveau téléchargement du modèle.

## Santé — lecture et synchronisation réelles

Le coût mesuré sur Robolectric (33 264 requêtes ramenées à 717, 2 863 ms à 542 ms) n'est pas une preuve téléphone. SQLCipher n'a pas été rejoué.

Succès : Samsung Health ou Health Connect fournit une lecture réelle, l'écran dit l'état (activée, dernière lecture, reprise, erreur), une correction reste visible après réouverture, et rien n'est écrit au journal avant la relecture. Une famille trop dense ouvre l'historique déjà en place. Échec distinct : zéro mesure, écran partiel, ou somme présentée comme un total physiologique.

## Outdoor — position, parcours, tuiles, suivi

Succès, dehors, session lancée par la personne :

- Ma position s'affiche. Une autorisation approximative ou une mesure au-delà de 50 m ne devient pas une progression fiable.
- Couper l'autorisation retire la position affichée. Mettre l'écran en pause arrête l'acquisition. Pas de service de suivi permanent.
- Recherche d'une commune, d'un lieu et d'une adresse. Deux homonymes restent deux lignes, aucune n'est prise toute seule.
- Confirmer un point précis crée l'étape. Un lac ou un cours d'eau ne devient pas cette position. Annuler n'ajoute rien.
- L'étape reste après avoir quitté l'écran, et se modifie ensuite.
- Un fond hors ligne déjà préparé s'affiche sans réseau. Un fond en ligne n'est demandé qu'avec l'accord déjà prévu. Le suivi reste sur le tracé choisi.

L'émulateur de l'hôte d'assemblage ne sert pas de preuve : il a été diagnostiqué inutilisable et n'est pas relancé.

## Journal, corrections, sauvegarde

Succès : une séance partielle et une séance arrêtée ne sont pas présentées comme la même chose que le produit sait déjà en dire aujourd'hui. Une correction survit à la réouverture. Une sauvegarde chiffrée se restaure sans doublon de volume. Les textes de Santé, d'Assistant et les notes ne sont pas copiés dans le compte rendu.

## Ce qui reste pour une seule APK Preview

1. Verdicts de L-ML-08, L-ML-09 et L-ML-10, puis une seule adoption du moteur si l'audit nomme ce SHA. Pas avant.
2. Autorisation du propriétaire : construire l'APK Preview, pas une Release, clé historique, pas de clé nouvelle.
3. Noter le SHA source, le versionCode, le certificat et le SHA-256 du binaire avant installation.
4. Exécuter les quatre blocs ci-dessus sur l'appareil. Aucun bloc Robolectric ne les remplace.
