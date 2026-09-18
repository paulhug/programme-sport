# Coach multisport et trajectoire commune en 0.28

Cette bêta regroupe le complément Coach et les correctifs de l’audit 0.27.1. Elle conserve le cahier des charges et les demandes antérieures. Version Android et moteur 0.28.0, code37, Room16, pack1.6.0 ; certificat essai2 conservé.

## Lots intégrés

1. Un accès Coach depuis Aujourd’hui et la recherche, avec trois vues : Trajectoire actuelle, Tous mes objectifs, Analyse et progression.
2. Une sélection commune issue des candidats du moteur existant, des propositions course et des séances récentes pertinentes pour les objectifs par exercice. Les courses faciles identiques servant plusieurs objectifs sont dédoublonnées. Une séance peut servir plusieurs objectifs ; les doses de programmes indépendants ne sont pas additionnées.
3. Un horizon de cinq étapes conditionnelles quand au moins deux options sont compatibles. Une seule option compatible produit une seule étape, aucune n’en produit aucune. Le besoin peut revenir plus loin ; sa dose sera recalculée depuis le réalisé. Les étapes suivantes ne sont pas des événements réalisés et ne créent aucune fatigue ou opportunité fictive dans le journal.
4. Priorités HAUTE, MOYENNE, FAIBLE distinctes des labels d’intensité Facile, Modérée, Difficile. Les poids historiques restent lisibles ; les nouveaux choix utilisent 1,5, 1 et 0,5 en interne. Restrictions, disponibilité et vérification au démarrage restent prioritaires. L’utilité des qualités et la fatigue sont regroupées par dixième pour éviter le reclassement sur une très petite variation.
5. Objectifs par exercice : répétitions, charge pour un nombre de répétitions, durée, distance, densité et fenêtre chronométrée facultative. Charge totale de barre, par main, par objet, machine et lest restent distingués ; quantités par côté explicites. Répétitions fractionnaires, charge totale inférieure à la tare et unités incohérentes sont rejetées. Statut Abandonné ajouté, avec Actif, Entretien, En pause, Atteint et Archivé conservés.
6. Actions Pas aujourd’hui, autre sport, douleur, sans matériel et matériel indisponible. Le refus enregistre une décision non appliquée et exclut la proposition pendant au plus24h, ou jusqu’à une nouvelle activité postérieure. Il n’ajoute aucune dette et ne déplace aucune séance vers le lendemain. Le contexte sans matériel est un choix de consultation conservé lors de la recréation d’écran ; il ne réécrit pas l’inventaire.
7. Coach analytique : départ observé, dernier comparable, meilleurs historique/récent, variations, tendance, confiance, provenance, courbes et scénarios conditionnels. L’interface distingue les relations entre objectifs et les échéances proches, sans déclarer une incompatibilité physiologique certaine.
8. Stabilisation et audit conservés : références course datées, volume total couru sans minimum abusif ni ajout caché, zones de restriction inconnues, validation des sauvegardes et des dates, export GPX volumineux hors état Android, nettoyage du tableau de mot de passe.

## Réutilisation du moteur et garde-fous

Coach.build coordonne Engine.recommend, Engine.replay, PrescriptionPlanning, RunningPrograms, Validator et les contrôles de sécurité existants. Il n’entretient ni second journal ni historique sportif simulé. Les répétitions récentes retenues gardent leurs échauffements et prescriptions. Le tronc et la mobilité manquants dans un ancien modèle sont repris de la base existante, contrôlés, puis intégrés avant le retour au calme. Leur durée supplémentaire est annoncée. Toute proposition reste vérifiée depuis les dernières données au démarrage.

Les cartes exposent objectif(s), priorité, intensité, ordre, stabilité de prévision, qualités, matériel, durée approximative et raisons. Les durées n’incluent pas les transitions ; une répétition non chronométrée vaut4s dans cette estimation d’interface. Aucune précision physiologique n’en est déduite.

Les projections réutilisent Analytics.forecast : au moins6 points comparables sur28jours, direction favorable robuste, horizon plafonné à180jours, pentes médianes et quartiles. Il s’agit de scénarios conditionnels, sans date promise ni intervalle de confiance statistique. Le dernier comparable doit dater de moins de28jours. Les valeurs estimées, futures et les provenances différentes ne sont pas mélangées. Pour les séries, exercice, convention/charge, côté, fenêtre et effort sont séparés ; une dernière série de contexte ou technique inconnus ne maintient pas une projection favorable antérieure.

Les tests course suivent les mêmes versions et conditions via BenchmarkReview. Les tests guidés de force au poids du corps (tractions, pompes, dips, suspension et planche) alimentent aussi les objectifs du même exercice lorsqu’un contexte de poids corporel connu et les mêmes conditions sont disponibles. Pompes chronométrées, séries libres et lest restent séparés. Les relevés déclarés d’une distance libre restent distincts des tests standardisés et ne débloquent aucune allure spécifique. Les cibles ne changent pas les allures prescrites.

## Données et sécurité

Les nouveaux champs d’objectif et de décision sont sérialisés avec valeurs par défaut ; les anciens journaux restent lisibles. Aucun schéma SQL ni enveloppe chiffrée n’est remplacé. Les changements de priorité/statut restent des révisions ; suppression, pause et réactivation n’effacent pas les activités réalisées. Les dates internes d’objectifs sont bornées aux années civiles1–9999. Les imports malformés sont refusés avant restauration.

L’analyse actualisée des124 dépendances runtime ne renvoie aucun avis connu. Les sept coordonnées d’outillage signalées dans AUDIT-SECURITE-0.27.1.md restent ouvertes, sans présence identifiée dans l’APK. Aucune correction de ces avis n’est revendiquée.

## Limites conservées et portée

La trajectoire montre les besoins et options actuellement compatibles. Elle ne prédit pas la récupération après cinq séances et ne constitue pas une préparation périodisée complète jusqu’à une compétition. Un exercice sans prescription ou matériel fiable peut avoir un objectif, mais ne reçoit pas automatiquement une dose inventée : le parcours de repères ou le créateur permet de construire sa référence.

La fusion arbitre entre prescriptions compatibles et conserve les séances existantes servant plusieurs objectifs ; elle ne synthétise pas toutes les combinaisons possibles d’exercices. Les sports externes alimentent les qualités mais ne remplacent pas automatiquement la spécificité. Les conflits physiologiques complexes et la fatigue musculaire détaillée restent à développer.

La création d’objectifs par phrase naturelle est facultative et reste non implémentée. Les exercices personnalisés hors dictionnaire ne sont pas ajoutés par ce lot. Les intégrations Google/Samsung Calendar restent reportées conformément au complément. Samsung direct, Strava OAuth, KnowledgePack signé, accessibilité exhaustive et validation physique Health Connect/Doze restent ouverts. Les essais Robolectric ne remplacent pas une recette sur Galaxy S25+ ; les tests natifs historiques SQLCipher0.21 ne sont pas rejoués ici.

Les résultats définitifs, empreintes et recette de cette version figurent dans BILAN.md et RECETTE-BETA-0.28.md. Ce lot ne déclare pas la V1 complète ; release_go=false est conservé pour la publication publique.
