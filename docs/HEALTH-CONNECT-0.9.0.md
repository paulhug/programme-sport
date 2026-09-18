# Health Connect — import manuel 0.9.0

Ce complément poursuit le cahier des charges initial et conserve les corrections de l’audit 0.7 ainsi que les fonctions des versions suivantes. Il ajoute un adaptateur Android réel en lecture seule. La synchronisation automatique, les suppressions distantes et la recette avec les données d’un téléphone physique restent à réaliser.

## Utilisation

1. Ouvrir **Profil → Configurer Health Connect**. Le programme vérifie la disponibilité du service et les autorisations réellement accordées. Cette ouverture ne lit aucune mesure.
2. Choisir les catégories souhaitées puis **Autoriser les catégories choisies**. Android présente sa demande d’autorisation. Chaque catégorie peut être refusée ; les autres fonctions du programme restent accessibles.
3. Choisir **7, 14 ou 28 jours** puis **Lire et préparer l’aperçu**. La fenêtre couvre des jours calendaires locaux, aujourd’hui compris. Un total d’aujourd’hui est donc partiel. Seules les catégories choisies et autorisées sont lues.
4. Examiner les éléments proposés, leur date et leur provenance. Décocher ceux à ignorer, puis confirmer le nombre d’éléments indiqué. Aucune donnée n’est enregistrée pendant la préparation de l’aperçu.
5. Consulter le journal et les mesures. Un nouvel import de la même période conserve un seul élément courant pour chaque identifiant source. Les anciennes révisions restent dans l’audit.

Il faut que l’autre application ait effectivement écrit les données dans Health Connect. L’absence d’une catégorie ne prouve pas l’absence d’activité ou de mesure. Ce connecteur n’accède pas directement à Samsung Health, Strava, une montre ou un compte distant.

## Données et inconnus

| Catégorie | Valeur importée | Limite conservée |
| --- | --- | --- |
| Séances sportives | Type reconnu, début, durée écoulée début→fin, titre source éventuel | Pauses comprises ; séances en cours écartées ; distance, RPE et séries inconnus ; type non reconnu conservé comme « autre » |
| Poids | Valeur en kg, instant, source | Pas de valeur actuelle inventée à partir d’une ancienne mesure |
| Pas | Agrégat du jour local fourni par Health Connect | Une catégorie sans résultat reste absente ; journée courante partielle |
| Sommeil | Agrégat du jour local, converti en heures | Sommeil réparti selon les journées interrogées ; pas de reconstruction personnelle des nuits ni de score de sommeil |
| Fréquence cardiaque au repos | Mesure en bpm, instant, source | Aucune estimation à partir de la fréquence cardiaque en effort |
| VFC | RMSSD en millisecondes, instant, source | Aucun remplacement par un autre indicateur de variabilité |

Les séances, poids, fréquence au repos et VFC conservent l’identifiant du record et sa dernière modification source. Le décalage horaire source est conservé lorsqu’il existe ; sinon, le fuseau choisi pour l’affichage est indiqué comme un remplacement d’affichage. Les agrégats ont une provenance par catégorie et par journée, avec les applications contributrices fournies par Health Connect ; le début du jour identifie le total, sans inventer une date de modification source.

Un total réellement égal à zéro peut être importé. Une réponse sans valeur ne crée jamais un zéro. Les agrégats de pas et de sommeil sont demandés séparément pour éviter de mélanger leurs provenances. Les journées respectent les changements d’heure, y compris les journées de 23 ou 25 heures.

## Doublons et corrections

- **Déjà présent** : aucune nouvelle ligne si le contenu est identique ; une mise à jour de la source remplace seulement la version courante, avec trace de la précédente.
- **Doublon possible** : décoché initialement. Deux séances proches dans le temps et de même type, ou une séance guidée possédant des séries, appellent un arbitrage. Deux totaux pas/sommeil du même jour sont également signalés. Les autres mesures utilisent une proximité de cinq minutes. Ce repérage est indicatif et ne garantit pas de reconnaître toutes les correspondances.
- **Associer à une activité existante** : ajoute la provenance à la séance choisie. Ses séries, ses charges, son RPE et ses autres valeurs restent inchangés. Aucune deuxième activité n’est créée. Les mises à jour distantes ultérieures ne remplacent pas silencieusement cette activité associée.
- **Importer séparément** : choix explicite pour deux faits que l’utilisateur considère distincts. Ils sont alors tous deux présents dans le journal.
- **Modification locale** : décochée initialement ; remplacer par la source demande un choix explicite.
- **Supprimé localement** : ne réapparaît pas par réimport, y compris si sa source avait été associée à une activité manuelle. Cette protection est conservée après sauvegarde/restauration, ainsi qu’après une remise au départ qui recrée l’activité associée. Les associations passées sont retrouvées dans l’audit ; elles ne sont pas attribuées à tort au nouveau réalisé.

Si le journal change après l’aperçu, l’import est refusé avant toute écriture. Relire alors la période pour revoir les éléments avec les dernières données. La validation de tous les choix et l’écriture du lot forment une transaction : un choix invalide ne laisse pas une moitié de lot.

## Autorisations et confidentialité

Six permissions de lecture uniquement : exercice, poids, pas, sommeil, fréquence cardiaque au repos et variabilité cardiaque. Aucune permission d’écriture dans Health Connect, de route GPS, de lecture en arrière-plan ou d’historique étendu. La notice est visible dans le programme et accessible aux écrans de permissions Android.

L’import vérifie les autorisations avant la lecture, au fil des appels, après la lecture et avant confirmation. Une révocation détectée empêche l’import et ferme l’aperçu. **Déconnecter Health Connect** retire les autorisations du programme ; les faits déjà enregistrés restent consultables et effaçables dans le journal. Une suppression locale est auditée ; seul l’effacement complet du journal supprime ses anciennes révisions.

Aucune donnée Health Connect n’est transmise par ce connecteur à un serveur, une IA ou un annonceur. Les exports JSON/CSV demandés par l’utilisateur peuvent les contenir : leur destination dépend du choix fait dans le sélecteur de fichiers Android.

## Limites de cet incrément

- Import manuel au premier plan : aucune tâche de fond ni exécution à 15 h/23 h.
- Lecture bornée à 28 jours calendaires, 5 000 éléments, continuation contrôlée et délai global de 90 secondes. Une interruption rejette l’aperçu incomplet ; il reste possible de choisir une période plus courte.
- Pas de gestion du jeton de changements, de rattrapage incrémental, de propagation des suppressions distantes ni de reprise à mi-page. Relire une période complète réutilise les identifiants existants.
- Pas de GPS de séance, séries de fréquence cardiaque d’effort, distance, énergie, nutrition, étages ou composition corporelle importés dans cette version.
- L’application peut construire et vérifier son traitement local avec des données synthétiques ; cela ne prouve pas le bon fonctionnement du fournisseur installé sur un S25+ réel. La boîte système d’autorisation et les données écrites par Samsung Health restent à recetter sur téléphone.
- Samsung Health direct, Strava et l’ensemble des autres points ouverts de la V1 restent dans `COUVERTURE.md`.

## Références techniques officielles consultées

- [Versions AndroidX Health Connect](https://developer.android.com/jetpack/androidx/releases/health-connect) : version stable 1.1.0 retenue, plutôt qu’une préversion.
- [Configuration et permissions](https://developer.android.com/health-and-fitness/health-connect/get-started) : disponibilité, déclaration des catégories et notice d’utilisation.
- [Lecture des données](https://developer.android.com/health-and-fitness/health-connect/read-data) : pagination et fenêtre de lecture.
- [Agrégation](https://developer.android.com/health-and-fitness/health-connect/aggregate-data) : absence de résultat distincte de zéro et agrégats journaliers.
- [Synchronisation](https://developer.android.com/health-and-fitness/health-connect/sync-data) : changements et suppressions, identifiés comme prochain périmètre et non déclarés terminés ici.
