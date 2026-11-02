# Progrès #307 — correctif Codex qualifié

Le lecteur GLM pouvait présenter comme mesurée une capacité que C3 laissait inconnue. Les trois contre-exemples reçus (contexte libre, test futur, prérequis de course présenté comme tolérance excentrique) restent inconnus avec ce correctif. La page conserve les exigences du chemin confirmé et lit leurs faits par l’unique façade C3 ; elle ne recompose aucun chemin ni méthode.

## Sources et propriété

- Base distante vérifiée au départ : `3d4a2450548e602199fbe088bce3edde90dbe97b`.
- Source GLM `ad74bcedbe9f50ed6000724b1accacbad5408dfb`, six blobs reçus exactement dans `6a8361eedfab6bf48b6bcd599c7c2bb1405824b7`. Branche GLM inchangée.
- Façade C3, blob exact de `f10c1f35a8c9844eeed0ba895685791c075f21c7`, désormais également reçue par le parent dans #321. Aucun registre ni moteur modifié.
- Seul hunk Main : une ligne fournie par son propriétaire C3, `4a6861892aa894d807b9e35d5e51206bd17db075`, reçue comme `9d9c545f248f326b255baf2dcf8a4834c63b8d4c`. Aucun AppModel modifié.
- Claude `369e578b6dd1213ea7aa3bf6327583eef4ca273e` : CW048 et reformulations #307 appliquées. Noms humains, nature en français, pas de metric/protocolId/enum ni de « contrat » affiché.

`SOURCE-RECEIPT.json` conserve les identités de blobs. Les références déclaratives restent dans les configurations ; aucun appel pack-only `selections(goal, pack)` n’est ajouté. Progrès relit les sélections complètes du projet conservé puis des PathFacts frais. Ce lot n’active aucun writer/admission B5.

## Huit fils Copilot

Les huit fils réels, encore rattachés à l’ancienne PR, sont dans `COPILOT-THREADS.json`. Le code les traite sans marquer artificiellement ces conversations comme résolues sur GitHub.

| Fil | Correction | Qualification ciblée |
| --- | --- | --- |
| 4441935677 | Sens repris des contrats des writers RunningBenchmark et ManualBenchmarkController. Deux distances de grand écart : faible=mieux ; maintien : élevé=mieux. Sans contrat reconnu, tableau sans graphe orienté ni « meilleur ». | Vrais protocoles course, grand écart, maintien et sens inconnu. |
| 4441935729 | État d’adoption retrouvé par égalité complète de CapacitySelection, conditions/facettes/métrique comprises. | Deux ambitions partageant capacité et scope, prises différentes ; leurs preuves restent distinctes. |
| 4441935769 | Seul l’observable exact fourni par C3 est présenté ; un prérequis ne devient pas une autre mesure. | Ancienne contre-épreuve course continue→excentrique désormais verte. |
| 4441935813 | Suppression du contrôle local partiel des conditions : C3 lit toute la sélection. | Cas grip/version/respect + transport exact C3 ; aucun nouveau test isolé de chaque protocole manuel revendiqué. |
| 4441935852 | Contexte, dates et admissibilité proviennent de C3. | Contexte libre et futur rejetés comme par C3 ; pas de contre-épreuve distincte « secondes » revendiquée. |
| 4441935901 | Chaque courant, ligne et point sélectionné ouvre ses SourceRef exactes via le lecteur existant. | Vraie entrée Progress2027→page→ProofSourceReader/Controller/FormDialog Room, valeur du champ contrôlée et journal inchangé. |
| 4441935936 | Consultation en feuille au-dessus de la page, sans saut vers l’historique global. | Retour à la même ambition et période ; aucune navigation simulée par booléen comme preuve de cette ouverture. |
| 4441935974 | Clé de point incluant ambition/sélection/révision ; sélection abandonnée si le point n’existe plus. Helper computed existant pour écarter immédiatement les anciens résultats sur changement de clés. | Vrai tap d’un ancien point, source exacte, correction/retrait, remplacement à effectif constant. |

La fraîcheur indécise reste « Validité non établie » ; aucune règle physiologique nouvelle n’est créée. Estimation et déclaration ne sont pas comptées comme mesures.

## Contre-épreuve supplémentaire de provenance

La revue de mon premier raccord a reproduit deux pertes dans l’adaptateur, sans défaut nouveau du moteur : deux tests identiques au même instant donnaient deux sources C3 mais une seule source courante affichée ; la date d’import d’une observation remplaçait sa date de mesure (+9 jours dans la fixture). `provenance-run2-red` conserve le rouge réel et son code. Le courant reprend maintenant nature, date, fraîcheur et bundle entier de C3 ; l’historique utilise la date de sa source primaire. Aucune valeur ni condition n’est recalculée.

## Résultat final

Un seul batch final sur les sources figées : **15 méthodes distinctes vertes**, zéro failure/error/skip dans les quatre XML de `final-green` : cinq pures auteur, cinq contre-épreuves (trois initiales + sens + sélection entière), une provenance et quatre UI SDK34/Room. Build strict réussi en 46 s, un worker et verrou `flock /tmp/experience2027-gradle.lock`. Commande, init-script de test et terminal conservés.

Les rouges intermédiaires restent séparés : compilation de mon raccord, fixtures trop larges/incorrectes, premier lancement Robolectric avec home non inscriptible, et gestes de harnais demandés avant la disponibilité d’une ligne ou sur un bouton d’actions hors scroll. Aucune garde de production ni assertion de données retirée, aucun délai produit modifié. Les derniers quinze résultats proviennent du même batch final ; les répétitions ne sont pas additionnées.

SDK Samsung officiel 1.1.0 et flags Debug/private vérifiés par le checker existant (`official-sdk-inputs.txt`). Cela ne vérifie pas l’autorisation du certificat ni une lecture Galaxy. Qualification JVM/Robolectric et Room uniquement : pas d’Android natif, de nouveau run général 557/23, de nouvel APK ou de modification main/Release/Preview.
