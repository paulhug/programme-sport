# Programme Sport — version d’essai 0.4.1

15 septembre 2026 · Cahier des charges 1.9.1 et demandes complémentaires

Cette mise à jour porte la cible vélo à **200 km** et simplifie la saisie des allures en **minutes par kilomètre**. Elle conserve le zoom à deux doigts, les cinq recherches de boucles, les modes course/marche/vélo, la bibliothèque de **200 exercices et variantes illustrés** et le **lexique de 104 termes**. Les instructions initiales restent applicables ; la V1 complète demeure en cours.

## Utiliser les nouveautés

| Besoin | Accès | Comportement |
| --- | --- | --- |
| Zoomer ou dézoomer | **Carte**, directement sur le fond | Écarter ou rapprocher deux doigts ; zoom continu centré entre les doigts. Les boutons + et − restent disponibles |
| Choisir l’activité | **Course / Marche / Vélo**, au-dessus de la carte | Allures séparées en minutes/km pour la course et la marche, virgule ou point acceptés ; vitesse en km/h pour le vélo |
| Préparer une longue sortie vélo | **Vélo → Distance souhaitée** | Cible de 0,5 à 200 km ; les modes course et marche restent limités à 50 km |
| Comparer les boucles | **Proposer des boucles** | Jusqu’à cinq tracés distincts ; affichage de la distance calculée et de son écart à la cible |
| Lire le relief | **Plan IGN / Photos IGN / OSM**, **Relief ombré**, **Courbes de niveau** | Fonds et couches conservés, quel que soit le mode de déplacement |
| Importer et exporter | **Importer un fichier GPX** puis **Exporter le tracé GPX** | L’import adopte le mode sélectionné ; segments distincts et altitudes connues conservés |
| Trouver un exercice | **Exercices → Exercices** | Recherche français/anglais, abréviations et accents ignorés ; filtres par famille ; affichage progressif des 200 fiches |
| Comprendre le geste | Bouton **Voir l’exercice en détail** | Croquis pour chaque fiche, matériel dessiné, positions sélectionnables, animation et agrandissement |
| Comprendre un mot | **Exercices → Lexique** | 104 termes avec définition, exemple et liens vers les mouvements concernés |
| Lire un terme pendant une séance | Fiche → **Comprendre les termes de cette fiche** | Fenêtre d’explication ; fermeture au même endroit, puis retour à la séance avec les saisies conservées |
| Corriger une erreur | Séance → **Validation par erreur ?** | Annulation de la dernière validation, réinitialisation d’un exercice ou de toute la séance ; corrections tracées |

La bibliothèque passe de 66 à 200 fiches : machines, haltères, barres, poulies, poids du corps, haltérophilie, gymnastique, portages, cardio et échauffements. Les neuf mouvements fondamentaux présentés par CrossFit sont couverts. Les variantes sont nommées séparément : strict/kipping, power/squat, sol/suspension, barre/haltères. Il existe encore des variantes de prises, de matériel et des combinaisons possibles : **200 fiches ne signifient pas toutes les variantes imaginables de ces sports**. Le catalogue et la matrice des annexes restent extensibles. [Répertoire CrossFit](https://www.crossfit.com/crossfit-movements).

Les 200 exercices restent disponibles dans le créateur de séance, sous contrôle du matériel et des restrictions. Le pack comporte 46 entrées de matériel à confirmer et conserve les 6 séances de base. Les gestes avancés sont identifiés ; leur ajout à la bibliothèque ne les ajoute pas automatiquement aux séances proposées.

## Saisir simplement l’allure

L’allure est le **temps nécessaire pour parcourir un kilomètre**. Dans Carte et dans les préférences de course, saisir directement un nombre de minutes ; la conversion apparaît sous le champ.

| Saisie | Signification |
| --- | --- |
| `5` | 5 min par km |
| `5,5` ou `5.5` | 5 min 30 s par km |
| `6,25` | 6 min 15 s par km |
| `5,30` | 5 min 18 s par km : la partie après la virgule est une fraction de minute |

L’ancien format `5:30` reste accepté pour les anciennes saisies. Les valeurs enregistrées auparavant sont conservées à la seconde. Aucun rythme n’est supposé à votre place : laisser le champ vide pour demander seulement une distance ; renseigner l’allure pour convertir une durée.

À vélo, une cible de **600 minutes à 20 km/h** correspond à **200 km**. La durée saisie peut aller jusqu’à 24 h et la distance calculée à partir de cette durée doit rester dans 200 km. La distance mesurée du tracé peut différer de la cible : l’écart reste affiché, comme auparavant.

Le service vélo dispose d’un délai de lecture de 60 s par réponse. Si la recherche d’une nouvelle boucle échoue après des propositions déjà obtenues, celles-ci restent disponibles avec une note expliquant l’interruption.

## Croquis et lexique

Toutes les fiches, y compris les échauffements et la traction scapulaire, disposent de positions clés. Les séquences complexes distinguent le départ, l’action, la réception et le retour lorsque cela est nécessaire. Les silhouettes sont plus épaisses, le côté opposé est contrasté et les machines, supports, poulies ou charges sont dessinés. La lecture peut être arrêtée sur une position ou agrandie. Il s’agit de **séquences pédagogiques dessinées**, pas de vidéos filmées ni d’une analyse de votre posture.

Le lexique inclut notamment supination, pronation, antéversion, rétroversion, omoplates, concentrique/excentrique, RIR, RPE, tempo, WOD, EMOM, AMRAP, Rx, scaled, front rack, clean, snatch, kipping et les abréviations usuelles. Les définitions sont rédigées en français avec un exemple d’usage. [Terminologie CrossFit](https://www.crossfit.com/essentials/crossfit-terms-explained), [mouvements articulaires OpenStax](https://openstax.org/books/anatomy-and-physiology-2e/pages/9-5-types-of-body-movements).

Le bouton de détail reste distinct du nom. Le retour conserve la lecture et les champs non validés. Les minuteurs restent en secondes avec conversion en minutes ; consulter une fiche ou attendre la fin d’un compteur ne valide aucun résultat.

## Calcul des parcours

Course et marche utilisent le réseau piéton IGN. Le vélo utilise **BRouter**, avec un profil vélo dédié et des données OpenStreetMap ; la Géoplateforme IGN ne publie pas de profil vélo dans les capacités vérifiées. Le profil route de BRouter privilégie un trafic réduit ; le profil balade convient aux chemins roulants. Ce n’est pas une classification technique de sentiers VTT. [Service BRouter](https://brouter.de/brouter-web/), [capacités IGN](https://data.geopf.fr/navigation/getcapabilities).

Les escaliers, ferries, autoroutes et raccords droits sont désactivés dans la requête vélo. Le lecteur refuse aussi les tronçons annoncés interdits, privés ou nécessitant de pousser le vélo. La signalisation, les fermetures et le revêtement doivent rester vérifiés sur place. Aucun moteur cartographique ne garantit une distance ou une durée exacte. Une cible en durée dépend de l’allure ou de la vitesse saisie ; feux, relief et pauses peuvent modifier le temps.

Le calcul explore cinq orientations avec une correction de distance si nécessaire et élimine les doublons. Selon le réseau, il peut trouver moins de cinq boucles, ou aucune. Les tracés sont ceux renvoyés par le moteur ; les points de recherche ne sont jamais présentés comme un chemin praticable. Le fractionné et le Luc Léger restent dans le mode Course : sélection d’un terrain et calcul de son accès ; les lignes de 20 m se mesurent sur place.

Recherches, calculs et nouvelles tuiles nécessitent Internet. Le départ recherché est envoyé à l’IGN ; les points du calcul vont à l’IGN à pied ou à BRouter à vélo. Les fiches, le lexique, les traces enregistrées et les tuiles déjà en cache restent consultables hors ligne. Le GPX conserve un tracé, pas le fond IGN. L’import de parcours n’ajoute aucune activité réalisée au journal.

## Installer la mise à jour

1. Exporter le journal JSON depuis Profil pour conserver une sauvegarde.
2. Installer **Programme-Sport-0.4.1-essai.apk** par-dessus la version précédente, sans désinstaller.
3. Ouvrir Carte pour essayer le pincement et les trois modes ; retrouver le lexique dans Exercices.

Identifiant Android inchangé : `com.programmesport.adaptive.debug`. Code de version Android 5 ; contrat de journal 6, pack 1.3.0. La signature de développement correspond à celle des APK précédents ; cette correspondance a été vérifiée. Les anciens parcours sans mode explicite gardent leur sens historique de course/piéton ; aucun historique n’est converti en activité vélo.

## Vérifications de cette livraison

Les résultats exacts exécutés, la signature et les captures sont joints dans `docs/evidence`. La construction vérifie le moteur, les sauvegardes, les migrations des schémas publiés, le GPX, les profils d’itinéraires, le pincement à deux doigts, la navigation du lexique et les séquences des 200 fiches. Les tests de carte utilisent des coordonnées de lieux publics, sans adresse de domicile.

**118 tests réussis**, aucun échec ni test ignoré ; analyse Android Lint sans anomalie signalée. Les rendus comprennent **650 positions pour les 200 exercices**, ainsi que 14 captures d’interface. Les deux profils vélo ont répondu avec un tracé réel sur un lieu public de Paris lors de la v0.4. Pour la v0.4.1, le service n’a pas répondu avant le délai d’attente, aussi bien sur la demande longue que sur une courte boucle de contrôle. La demande actuelle de 200 km est vérifiée localement, mais son calcul en ligne reste à confirmer sur téléphone connecté. Les rapports distinguent les réponses réseau enregistrées, les scénarios simulés et les essais qui restent à faire sur téléphone.

La revue visuelle contrôle les positions clés et la lisibilité des rendus locaux. Les tests d’interface sont exécutés avec Robolectric ; les nouveaux gestes ne sont pas encore recettés ici sur un Galaxy S25+ physique. L’utilisateur a confirmé le bon fonctionnement de la carte de la v0.3.

## Périmètre restant

`docs/COUVERTURE.md` conserve les points ouverts du cahier des charges initial : intégrations sportives, synchronisation, pack distant signé, moteur complet de reprise et progression, reprise exhaustive des annexes, protocoles, historique avancé, accessibilité et validation physique, signature de production. Cette livraison complète le brouillon ; elle n’est pas une certification de conformité complète de la V1.

Le cahier des charges et le prompt, lus lors de la première phase, ne sont plus présents localement dans l’espace de reprise ; aucune nouvelle lecture intégrale de fichiers absents ni certification par paragraphe n’est prétendue.
