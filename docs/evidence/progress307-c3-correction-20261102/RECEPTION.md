# Progrès #307 — correctif Codex qualifié

Le lecteur GLM pouvait présenter comme mesurée une capacité que C3 laissait inconnue. Les trois contre-exemples reçus (contexte libre, test futur, prérequis de course présenté comme tolérance excentrique) restent inconnus avec ce correctif. La page conserve les exigences du chemin confirmé et lit leurs faits par l’unique façade C3 ; elle ne recompose aucun chemin ni méthode.

## Sources et propriété

- Base distante vérifiée au départ : `3d4a2450548e602199fbe088bce3edde90dbe97b`.
- Source GLM `ad74bcedbe9f50ed6000724b1accacbad5408dfb`, six blobs reçus exactement dans `6a8361eedfab6bf48b6bcd599c7c2bb1405824b7`. Branche GLM inchangée.
- Façade C3, blob exact de `f10c1f35a8c9844eeed0ba895685791c075f21c7`, désormais également reçue par le parent dans #321. Aucun registre ni moteur modifié.
- Hunks Main fournis par son propriétaire C3 : inspection `4a6861892aa894d807b9e35d5e51206bd17db075` reçue `9d9c545f248f326b255baf2dcf8a4834c63b8d4c`, puis trois providers Repository et Flow stable `908d0eb73` reçus `d9e5f6dbb`. Six lignes au total, aucun autre Main/AppModel modifié.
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
| 4441935974 | Clé de point incluant ambition/sélection/révision ; sélection abandonnée si le point n’existe plus. Même masque d’identité et LaunchedEffect que BodyAmbitionHost pour écarter immédiatement les anciens résultats et annuler les anciens travaux sur changement de clés. | Vrai tap d’un ancien point, source exacte, correction/retrait, remplacement à effectif constant. |

La fraîcheur indécise reste « Validité non établie » ; aucune règle physiologique nouvelle n’est créée. Estimation et déclaration ne sont pas comptées comme mesures.

## Contre-épreuve supplémentaire de provenance

La revue de mon premier raccord a reproduit deux pertes dans l’adaptateur, sans défaut nouveau du moteur : deux tests identiques au même instant donnaient deux sources C3 mais une seule source courante affichée ; la date d’import d’une observation remplaçait sa date de mesure (+9 jours dans la fixture). `provenance-run2-red` conserve le rouge réel et son code. Le courant reprend maintenant nature, date, fraîcheur et bundle entier de C3 ; l’historique utilise la date de sa source primaire. Aucune valeur ni condition n’est recalculée.

## Frontière canonique complète

La revue parent a reproduit une vraie erreur du caller après les quinze premières preuves : Dashboard exclut raw_activity, route et les tombstones. Dans `canonical-run1-red`, le vrai Repository fournit une révision `e3e97b…`, contre `4f53cd…` pour la projection du Dashboard vide. Ce chemin de production a été supprimé ; il n’existe plus de `AmbitionAdoption.facts(state.entries)` ni de bucket d’une minute dans le host.

Les seuls providers produit sont les API Repository existantes, fournis par le propriétaire Main : `ambitionFacts(pack)` exécuté sur worker, `objectSearchRevisions(Journal.kinds - setOf("assistant_turn", "conversation_meta"))` observé avec une Flow stable, puis `ambitionRevision()` contrôlé avant publication. Le Goal sélectionné est lui-même relu depuis sa tête dans les faits complets. Les identités opaques masquent l’ancien résultat dès leur changement, suivant le code Body `1bab164e`. `facts.at` est frais à chaque relecture ; aucun calcul ni horloge métier n’est inventé.

Le contretest Repository final utilise un Dashboard gelé : une tête raw et une suppression, invisibles de cette vue, déclenchent une nouvelle lecture complète de même révision que Repository. Un test ajouté à +30 s, avec horloge à +31 s dans la même minute, affiche immédiatement 45 au lieu de l’ancien 40. Le journal n’est pas modifié par la lecture. La liste de navigation initiale reste `Snapshot.goals` ; son DAO inclut les Goal non supprimés sans limite. Ce contretest authentifie une ambition déjà fournie, il ne prétend pas tester un Goal absent du caller.

## Résultat final

**16 méthodes distinctes vertes**, zéro failure/error/skip dans les cinq XML de `final-green` : onze pures (5 auteur, 5 contre-épreuves initiales/sens/sélection, 1 provenance) réutilisées depuis le kernel de calcul inchangé, et **cinq UI SDK34/Room sur les providers finaux** (les quatre parcours, plus le contretest canonique/même-minute). Le dernier batch UI strict a réussi en 1 min 12 s, un worker et verrou `flock /tmp/experience2027-gradle.lock`. Les onze pures proviennent du batch ciblé de 46 s précédant le changement de caller ; aucune fonction de calcul n’a changé depuis. Commandes, init-script de test, terminaux et étapes antérieures sont conservés ; les répétitions ne sont pas additionnées.

Les rouges intermédiaires restent séparés : compilation de mon raccord, fixtures trop larges/incorrectes, premier lancement Robolectric avec home non inscriptible, et gestes de harnais demandés avant la disponibilité d’une ligne ou sur un bouton d’actions hors scroll. Aucune garde de production ni assertion de données retirée, aucun délai produit modifié. Le premier wait de la quatrième UI pouvait reconnaître « 44 » sur l’accueil ; le harnais attend désormais le titre exact de la page et la source effective avant de changer la période. Aucun délai produit modifié ni geste remplacé par un callback direct.

SDK Samsung officiel 1.1.0 et flags Debug/private vérifiés par le checker existant (`official-sdk-inputs.txt`). Cela ne vérifie pas l’autorisation du certificat ni une lecture Galaxy. Qualification JVM/Robolectric et Room uniquement : pas d’Android natif, de nouveau run général 557/23, de nouvel APK ou de modification main/Release/Preview.

## Contrôles de checkpoint

Dernier HEAD Claude relu : `fdf0b050410118be3f82e57310ec5061c30b997b` ; aucune nouvelle reformulation #307 après CW048. Candidate distante alors à `8ca027c3b9e69be1e3edd549d568e7ca93cced64` ; aucune réception dans cette branche effectuée par ce lot. D40 est pris en compte : pas de campagne générale supplémentaire.

`git diff --check` est vert sur les onze fichiers de code. Les terminaux bruts conservent les espaces de fin émis par Gradle ; le contrôle global de whitespace les signale volontairement, leurs octets n’ont pas été réécrits pour masquer ces traces. Hook secrets : 10 360 paires chemin/blob, zéro finding.
