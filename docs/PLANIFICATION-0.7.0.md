# Planification et reprise — moteur 0.7.0

## Exigences et périmètre

Sections 26.3, 42.6, 83 et 101.10 du cahier des charges 1.9.1. Cette livraison applique une hausse ou une baisse d’un palier matériel dans une **nouvelle** prescription compatible. Elle adapte le travail principal après une interruption, sans modifier les événements bruts ni la séance en cours. Elle ne ferme pas l’ensemble du lot C.

## Sources de candidats

Les modèles embarqués sont conservés. Jusqu’à trois séances guidées terminées, dont l’activité courante contient du travail principal, fournissent aussi des candidats `repeat-<session-id>`. L’entrée supprimée d’une activité ne peut pas alimenter une suite. Le journal permet d’ouvrir une suite plus ancienne explicitement. Toutes les propositions passent le même filtrage de restrictions, disponibilité, espacement/fatigue, échéance et matériel, puis le validateur de prescription.

Une cible explicite du créateur `custom-` n’est pas réécrite automatiquement. Si une reprise est nécessaire, une séance habituelle incompatible est refusée ; la calibration explicite reste possible. Les propositions répétées reprennent la dernière prescription connue du même exercice, convention, matériel et comptage par côté, pour éviter de repartir de la charge d’un vieux modèle.

## Progression de charge

Le conseil de 0.6 est appliqué à la prochaine proposition ordinaire : deux activités distinctes comparables, complètes, habituelles, réussies à RIR suffisant et avec technique maîtrisée. Un seul palier supérieur confirmé, au plus 10 % selon la politique existante. Aucun palier disponible : maintien. RIR/technique nécessaires inconnus : maintien. Les repos réels renseignés au-delà du prescrit empêchent la hausse ; les repos inconnus restent inconnus.

Le recul d’un palier est autorisé lorsque les quatre dernières expositions sont comparables et que trois d’entre elles ont toutes leurs séries sous la cible. La charge seule change ; séries, répétitions et repos restent identiques. Aucun palier inférieur confirmé : abstention et message de réévaluation. Cette règle ne prétend pas que toute variation de performance constitue une régression physiologique.

Les progressions au poids du corps, par variantes et les cycles d’allure ne sont pas livrés ici.

## Reprise par exercice

L’historique est trié par instant puis identifiant. Une activité est une exposition, sans découpage à minuit. Les résultats futurs, échauffements et retours au calme n’alimentent pas l’exposition. Les conventions, matériels et quantités par côté restent distincts ; une activité de natation ne réinitialise pas l’horloge d’un exercice de force.

- 0–6 jours : aucune réduction particulière.
- 7–13 jours : 70 / 80 / 90 % de la dernière dose de référence fiable, puis proposition de la dose de référence.
- 14–27 jours : choix conservateur de la borne de réduction initiale de 30 % prévue par le cahier des charges, puis 80 / 90 % et retour à la référence selon les confirmations.
- Au moins 28 jours : une référence acquise après l’interruption est nécessaire ; les anciens records restent historiques.

La référence fiable conserve une prescription unique et un réalisé complet de même charge. Répétitions : technique maîtrisée et RIR réel au moins égal au RIR prescrit et à 3. Durée/distance : technique confirmée et RPE réel connu ; les nouvelles expositions sont comparées à cet effort déclaré, sans RPE par défaut. Le seuil RIR 3 est un garde-fou conservateur de cet incrément, versionné avec le moteur, pas une capacité mesurée.

Le volume est réduit en conservant le nombre de séries et la charge. Répétitions et secondes sont arrondies vers le bas avec minimum 1 ; la distance est multipliée par le rapport. Le pourcentage est une cible approximative : 3 répétitions peuvent donner 2, soit environ 67 %. Les doses mixtes ne sont pas transformées pour éviter de modifier plusieurs leviers silencieusement.

Une phase exige toutes les séries et la dose attendue, une technique confirmée et la marge/effort réel requis. Les contextes douleur, volontairement allégé ou maladie n’avancent pas la phase. Une correction antérieure peut retirer une confirmation ; une phase 2 effectuée ne devient pas automatiquement une phase 1 de remplacement. Une nouvelle interruption repart de la dernière dose réellement confirmée, même si elle était réduite.

Si la référence fiable manque, aucun pourcentage chiffré n’est inventé. Les prises de repères génériques restent disponibles selon leurs contraintes. Les vieux parcours chargés répétés sont écartés jusqu’à une référence exploitable.

## Conservation et démarrage

Chaque étape adaptée porte un `PrescriptionAdjustment` avec type, explication, IDs des activités utilisées et dose d’origine. Une reprise conserve aussi ancre, durée d’interruption, phase et pourcentage. Ces champs sont dans le plan et les cibles de l’activité ; le réalisé reste séparé. Une séance contenant de la reprise est identifiée comme contexte `return`, ce qui empêche de la traiter comme deux réussites habituelles pour monter la charge.

Le moteur est pur et reçoit l’instant explicitement. Consulter/recalculer plusieurs fois une proposition n’écrit rien et produit le même résultat à données/instant identiques. Avant `Repository.start`, le modèle compare les étapes approuvées aux étapes affichées. Toute différence exige un nouvel aperçu ; le dialogue reste ouvert avec une explication. Une fois démarrée, la prescription est conservée.

## Migration et limites

Schéma Room 8 sans modification des colonnes : le numéro protège le vocabulaire JSON nouvellement ajouté. Les anciens champs absents se décodent avec `adjustment = null`. Le journal brut reste inchangé lors de la migration. Sauvegarde/restauration incluent les adaptations et les corrections.

Restent notamment ouverts : modèle anatomique complet, progression des variantes et course/ruck, asymétrie unilatérale, recalage sans palier matériel, bibliothèque de séances plus vaste, connecteurs sportifs et validation physique. Un contexte de reprise déclaré manuellement sans interruption détectable ne constitue pas, à lui seul, un diagnostic ni une prescription de rééducation.
