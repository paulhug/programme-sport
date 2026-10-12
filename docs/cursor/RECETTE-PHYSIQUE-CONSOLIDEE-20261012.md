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

Le moteur consolidé `525746d` est dans l'application. Sur Robolectric, SQLite de framework, une séance finie, une séance interrompue avec ses séries, un abandon vide, une correction, une activité ancienne et un import Santé tardif survivent à la fermeture du fichier. Cela ne remplace pas le téléphone.

Succès sur Galaxy : une séance terminée se relit `réalisée`. Une séance arrêtée après des séries se relit `partiellement réalisée`, et ces séries sont encore là. Un abandon sans série se relit `abandonnée` et ne devient pas la base de la sortie suivante. Une correction de répétitions survit à la fermeture de l'application, sur la même activité. Une activité enregistrée avant ce champ `corrected` se restaure une fois. Un import Santé tardif lié à une séance partielle ne double pas les séries. La proposition suivante d'une sortie 21 km cite une durée déjà faite, au plus 150 min. Un test de suspension valide donne une prescription de grip ; un essai qui n'est pas celui du test n'en donne pas. Les textes de Santé, d'Assistant et les notes ne sont pas copiés dans le compte rendu.

## Périmètre de la prochaine APK Preview unique

À construire seulement après autorisation du propriétaire. Pas dans ce cycle.

- Source : le HEAD d'assemblage qui contient ce raccord, branche `cursor/android-convergence-2027`. Version affichée encore 0.46.0 tant qu'aucune décision de code de version n'est prise. Pas de nouveau `versionCode` inventé ici.
- Signature : clé Preview historique, même applicationId. Si Android refuse la mise à jour, on s'arrête. Pas de désinstallation pour contourner. Pas de clé nouvelle. Pas de Release. Pas de fusion vers `main`.
- Le binaire inclut le journal consolidé, la chaîne de lieu L-GK-13, CL-13, le diagnostic Gemma sans textes personnels, les portes Santé et l'agrégation déjà mesurée à 717 requêtes. Il n'inclut pas L-GK-14/15/16 ni L-GK-17, ni l'écran L-CL-12, ni la mémoire L-CL-11.
- Avant installation : noter le SHA source, le versionCode réel du manifeste, le certificat et le SHA-256 du binaire.
- Sur le Galaxy déjà utilisé : les quatre blocs ci-dessus, plus la phrase Gemma réellement générée. Le candidat installé `eaa99df1` ne contient pas ce journal. Robolectric ne le remplace pas. SQLCipher sur l'appareil reste une mesure distincte des 6 parcours fichier.
