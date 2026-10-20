# Studio multisport — réception hôte et ressources Android

PR brouillon #146 vers #112, base `3011d900face23e233b144ac6d8334563cd377b4`. Code applicatif qualifié sur **`10c21ca8f6b69d2d8b6083d917c16a37aecb49ec`** ; recette native sur **`d60b1f3a20bcf2816e1784d4433ddcf366bb11c5`**. Entre ces deux états, seules la documentation et la sélection du banc natif changent, aucun fichier source de l’application ou de ses tests. Les 2 381 fichiers sources/tests/outils/workflows locaux concordent avec l’arbre distant final avant publication des reçus.

Les parcours ci-dessous ont une réception sur hôte. Le nouveau verdict ART porte uniquement sur le chargement des ressources installées. Aucune recette physique n’est déduite de ces résultats. Le [reçu du premier lot](RECEPTION.md) reste attaché à ses anciens SHA.

## Gestes raccordés au produit

| Domaine | Parcours implémenté | Donnée canonique et limites explicites |
| --- | --- | --- |
| N4 Studio | Composer et conserver un modèle, ouvrir une bibliothèque paginée/recherchable, reprendre un brouillon, modifier/dupliquer/déplacer des étapes et blocs, supprimer puis annuler une suppression ; vérifier et exécuter la séance, corriger son réalisé et lire son bilan. | Modèles/brouillons dans le journal chiffré ; suppression par révision, activités conservées. Le même moteur Session exécute les étapes. Un mouvement inconnu est refusé, sans prescription inventée. |
| N4 supersets | Choisir volontairement des exercices compatibles, régler les passages et deux repos ; exécuter A1/B1/A2/B2, avec les identités réelles des séries. | Expansion déterministe avant lancement, repos entre exercices et après passage distincts, 2 à 6 exercices, dose contrôlée, limite finale 200 étapes. Aucun circuit imposé au reste du catalogue. |
| N4 disciplines | Ajouter force/mobilité/poids du corps et phases course, marche, vélo, natation ; revoir la proposition avant de commencer. | SessionOnDemand et contrats multisports existants. La course exige une référence personnelle admissible et des allures numériques ; les phases sont régénérées avec les restrictions et le matériel courants. Consentements ponctuels de piscine/vélo revérifiés. |
| N3 voix | Activer le coach, entendre une annonce courte, demander le détail, suspendre/reprendre ; partager la synthèse locale avec Outdoor et le duel. | Un seul TextToSpeech et arbitre de priorité, voix française installée hors ligne, pas de microphone ni effort validé par une annonce. Les appels/focus interrompent sans remettre l’annonce en file. L’audibilité/routage réel reste une qualification appareil. |
| N1 batteries | Créer/reprendre une batterie, lancer les épreuves existantes, conserver les résultats réels, interrompre/reprendre, corriger les liens et respecter ordre/récupération. | BatteryResultLink/BenchmarkRun canoniques. La récupération part de la fin de tentative disponible, pas du départ. Une épreuve absente ou invalidée bloque la suivante ; aucun zéro fabriqué ni minuteur concurrent. |
| N2 duel | Avant le départ GPS, préparer une cible ou une référence ; annuler sans démarrer ni écrire de choix, puis démarrer et rattacher le choix au véritable enregistrement. Pendant la course, choisir/corriger une cible personnelle ou une trace antérieure, lire les écarts et passages admissibles, retirer le choix en gardant la trace ; retrouver le choix après sauvegarde/restauration. | GPS et horodatages de l’enregistreur existant. Temps écoulé incluant les pauses. Trace différente, trou, précision insuffisante, origine absente ou interruption : pas d’écart. Référence comparée à tout le préfixe mesuré avec tolérances explicites. |
| N7 natation | Choisir respiration/alignement/coordination et longueur de bassin, confirmer autonomie et bassin surveillé, exécuter trois passages techniques, saisir une distance réellement nagée facultative, conserver le bilan et préparer l’objectif technique suivant. | Pédagogie issue de la fiche crawl du catalogue. Trois expositions déclarées maîtrisées proposent un autre objectif ; seuil logiciel, aucune certification ni détection automatique. Aucun apprentissage de la nage en autonomie pour débutant. Pas de distance déduite du chrono. |
| N8 combat | Préparer des rounds personnels de boxe sans contact, adapter durées/repos, confirmer espace et gestes déjà appris, utiliser le même écran de séance/voix/chronomètre et conserver uniquement les rounds effectués. | Moteur Session et journal existants ; pas de protocole officiel ou de contact inventé. Préparation physique possible avec le catalogue. Le planning club reste canonique. Les transferts et la fatigue spécifique du nouveau geste ne sont pas quantifiés. |
| Planning | Depuis un modèle, ouvrir le formulaire existant avec nom et discipline, choisir date/durée puis conserver un créneau. | SportEngagement existant ; ce créneau ne crée pas de réalisé et ne porte pas un lancement automatique lié au modèle. |

## Qualification finale vérifiée

[Campagne hôte39486827432](https://github.com/paulhug/programme-sport/actions/runs/39486827432), source `10c21ca8` : compilation réussie, ciblés réussis puis consolidé terminé le 20 octobre 2026 à 20:15:30 UTC. **3 822 tests, 612 classes, zéro échec, zéro erreur, zéro ignoré**, sur neuf modules. Le [reçu complet](consolidated-24-receipt.json) vient de l’archive téléchargée : `source-sha.txt` vérifié, XML comptés par module et classe, SHA-256 du ZIP identique à celui de l’envoi CI. Il reçoit les parcours Studio/batteries/duel/voix/natation/boxe et les fonctions voisines dans ce périmètre, sans prétendre couvrir tous les modules du dépôt ou un appareil.

| Module | Tests | Échecs | Erreurs | Ignorés |
| --- | ---: | ---: | ---: | ---: |
| anatomy-v2 | 40 | 0 | 0 | 0 |
| app-ui | 1411 | 0 | 0 | 0 |
| connectors | 157 | 0 | 0 | 0 |
| content | 3 | 0 | 0 | 0 |
| data-local | 36 | 0 | 0 | 0 |
| domain-model | 102 | 0 | 0 | 0 |
| engine-core | 1653 | 0 | 0 | 0 |
| exercise-visual-2027 | 71 | 0 | 0 | 0 |
| experience-2027 | 349 | 0 | 0 | 0 |

[Campagne Android native39488264503, tentative2](https://github.com/paulhug/programme-sport/actions/runs/39488264503), source `d60b1f3a` : **1 test d’instrumentation réussi, complet, aucun échec ni ignoré**, API34 x86_64 sous KVM. Le test de ressources charge réellement les **203 fiches** depuis l’application installée : 197 guides essentiels, 5 guides complets et la fiche catalogue crawl. Le nom historique `all201ExerciseSheetsLoadFromTheInstalledApplicationResources` reste conservé pour les sélecteurs, ses assertions couvrent le catalogue actuel. [Reçu natif](native-25-receipt.json) : SHA checkout/événement/workflow/banc concordants, empreintes application/test identiques aux fixtures et à celles vérifiées après installation, sélection exacte et fin d’instrumentation contrôlées. Aucun APK n’est publié.

La [première tentative native](native-25-attempt1-receipt.json) reste un échec d’environnement : archive de l’image Android officielle illisible avant compilation et instrumentation. Une seule relance du job sur un runner neuf, mêmes sources/image/contrôles, a installé l’image puis terminé le test. Ce rouge n’est pas effacé. Ce résultat ART ne qualifie pas les nouveaux parcours sportifs complets, la voix audible ou le matériel physique.

Contrôles locaux : 82 tests Python du banc natif, 3 tests de ressources sur ZIP synthétiques et contrôles CI/auto-déclenchement/journal/navigation/illustrations réussis. Catalogue : 203 exercices, 201 illustrations historiques intactes, deux absences explicites. Les 201 entrées anatomiques historiques conservent leur empreinte ; aucun coefficient de fatigue ou transfert n’est inventé pour la boxe.

## Défauts et bancs corrigés, historique conservé

- Le callback de pause du superset utilise la dernière révision de séance rendue. Les gardes de concurrence restent actives ; pause/recréation, correction, reprise et restauration passent.
- Les récupérations des batteries partent de la fin réelle de tentative disponible, avec contrôle de l’ordre et de l’instant exact au dépôt. Aucune tentative absente ou invalidée ne devient zéro.
- La voix partagée refuse les clients concurrents de priorité égale, abandonne les annonces périmées et ne laisse pas un ancien callback de focus interrompre un nouveau tour. Une reprise de focus ne rejoue pas une annonce.
- Le duel se prépare avant START sans consommer le temps de saisie. Il conserve les pauses dans le temps écoulé, écarte leurs positions géométriques et refuse les références denses ambiguës plutôt que d’inventer un écart.
- La boxe a sa fiche essentielle, ses étapes techniques et son anatomie ; les inventaires JVM, Android et de ressources suivent exactement le catalogue. Les assertions génériques restent obligatoires pour chaque exercice.
- Les fixtures laissent Main progresser pendant les accès au journal. Le test natation attend l’étape exacte avant la mesure et exécute aussi le retour au calme : le bilan COMPLETED alimente trois faits d’objectifs avec la somme exacte des durées ; une copie PARTIAL reste explicitement exclue. La règle métier n’a pas été assouplie.

Les reçus intermédiaires restent distincts : [développement](multisport-development-receipt.json), [consolidé17 : 3 779/7](consolidated-17-receipt.json), [ciblé20 : 114/1](targeted-20-receipt.json), [ciblé23 : 217/1](targeted-23-receipt.json). Le dernier échec ciblé était rédactionnel (« selon les gestes choisis » détecté comme attribution), clarifié sans modifier le contrôle. Le consolidé historique du premier lot, 3 746/3, n’est pas réécrit rétroactivement par le nouveau verdict.

## Limites vérifiées et qualifications restantes

- Brouillon Studio : temporisation de 600 ms, état en cours/conservé visible, tentative de flush à l’arrêt de l’écran. Une destruction avant écriture durable peut perdre les dernières frappes. Recréation d’Activity et sauvegarde/restauration ne prouvent pas toutes les morts de processus physiques. Les transactions des modèles et du journal restent canoniques.
- Duel : choix parmi 30 traces récentes, contrôle du préfixe réellement mesuré, des données et du relief disponibles. Passages au premier point admissible après le kilomètre, sans interpolation ; au-delà de 20 000 points ou dans une fenêtre de plus de 256 candidats proches, comparaison refusée. Le brouillon avant START est un état d’écran : une mort de processus avant l’écriture du choix peut le perdre, sans fabriquer d’écart ni perdre la trace ; choix possible ensuite pendant la course.
- Batteries : la récupération affichée se relit à la minute ; le dépôt contrôle l’instant exact. Les formulaires partiels utilisent l’état Android, sans journal concurrent.
- Natation : crawl pour nageurs déjà autonomes, bassin surveillé confirmé, longueur de bassin déclarée, respiration/alignement/coordination. Trois expositions déclarées maîtrisées suggèrent un autre objectif ; seuil logiciel, pas une certification. Aucune compétence ou distance détectée automatiquement, aucun apprentissage autonome de débutant revendiqué.
- Combat : boxe individuelle sans contact et gestes déjà appris, préparation physique via le catalogue, planning club canonique. Pas de contact, projection, clé, chute, arme ou protocole fédéral inventé. Pas de quantification de fatigue spécifique sans référence.
- La voix ne valide jamais l’effort. Les consignes visuelles restent utilisables sans voix française installée. Gants, téléphone éloigné, écran verrouillé, veille, Bluetooth, musique/appels et GPS réel nécessitent une recette matérielle ; les tests de focus sous Robolectric ne prouvent pas l’audibilité.
- Le créneau de planning est prérempli puis confirmé par l’utilisateur ; il ne crée pas de réalisé ni de lancement automatique lié au modèle.
- Le diagnostic natif journal17/17 du premier lot reste attaché à son ancien SHA ; la cause de l’ancien verrou SQLite n’est pas établie. Le nouveau test natif de ressources ne clôt pas cette réserve générale.

Aucun merge main/Samsung, Release, nouvelle permission sensible, signature de distribution ou APK utilisateur. Outdoor reste séparé : [relecture actualisée](OUTDOOR-RECEPTION.md) au HEAD documentaire `770bc03b`, sans incorporation de N5/N6/N9. N10–N17 restent réservées à 2028.
