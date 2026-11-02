# C7 — contrat du lot en développement

Base vérifiée : convergence `0dea7886f769bd7f0673958c0323e9fce002e3ad`. Références : `docs/le-chemin/C7-REVISION.md`, D35 et D36. Statut : **raccord JVM ciblé qualifié : 15 méthodes distinctes vertes ; réception de la PR source par root restant explicite**.

## Fichiers et responsabilités

- `c4_composer` : `engine-core/.../chemin/c7/` et tests associés. Réception sélective de #284, correction de la contre-épreuve douleur et façade pure. Aucun hôte, UI ou dépôt.
- `s25_backup` : `domain-model/.../HeldAmbitionPath.kt`, champ optionnel Goal.heldPath, `engine-core/.../chemin/c6/HeldPathCodec.kt`, `data-local/.../HeldPathActions.kt`, raccords Repository/P4 et tests codec/Room/backup. Correction de confidentialité IA minimale expressément attribuée par root, séparée et prouvée.
- `c3_situation` : AppModel/MainActivity/PageBinding, nouveaux AmbitionRevisionController/Binding/2027, scène AmbitionRevisionScene, extension optionnelle de PageScene/Detail et tests hôte. Aucun solveur C4/C5, contenu de pack ou IA.
- Root reçoit les lots compatibles dans #285. Aucune réception distante par ce sous-agent pour ce nouveau lot ; aucun main/#277 ou APK propriétaire.

## Document adopté

`Goal.heldPath:HeldAmbitionPath?` facultatif, versionné, absent des anciens JSON. Snapshot exact de PathProject et reconstruction exacte de SelfJournal de référence depuis les événements immuables et un referenceContext borné, via un codec DTO explicite ; aucune annotation massive des contrats C4, aucune recomposition historique et aucun parsing des notes. Le document conserve son instant, sa révision et sa provenance de pack. Aucun Input/Test/Observation/Activity complet n’est recopié dans le Goal ; tous les faits sont réhydratés depuis leurs IDs immuables. Le contexte conserve seulement les éléments initiaux nécessaires, sans chemin/historique imbriqué. La contre-épreuve gros journal 5 000 têtes / 2,33 Mo a refusé le premier format ; seul le format corrigé 469c6974d est reçu avec son préalable d3f4ce481, jamais d3 seul. Les références utilisent les véritables événements immuables du journal.

Première adoption C6 : même geste P4, même transaction, un seul Goal courant visible, undo vers l’absence. Les deux événements Goal internes nécessaires au lien de référence ne deviennent pas deux objectifs. Cas API C6 multiambition+index historique : Goal seul sans heldPath, P4/reçu disent explicitement que le chemin commun n’est pas adopté ; aucun objectif voisin n’est importé implicitement. Première adoption mono ultérieure séparée sur la page.

Ancien Goal sans document : première adoption actuelle explicitement préparée puis confirmée. Aucune rétro-adoption automatique.

## Interfaces convenues

- `Repository.readAmbitionPath(goalId, pack):HeldPathRead` : goal exact, current PathProject tenu, before SelfJournal, facts PathFacts actuels, lastDecision, history et refusedProposalIds.
- `preparePathDecision(goalId, PathDecision.ADOPT|KEEP_CURRENT|RECONFIRM_CURRENT, pack):PathDecisionReview`, puis confirm/cancel explicites ; aperçu figé, usage unique, TTL, contexte et tous heads P4 bruts.
- `PathRevisionEngine.evaluate(held, before, after:PathFacts, selections, refusedProposalIds):PathRevisionProposal?` : null sans proposition nouvelle. Le chemin tenu n’est jamais retimé ; le recalcul utilise la vraie révision des faits actuels.
- `PathRevisionIdentity.samePrescription` : comparaison centrale de la prescription, méthode/version, exigences, plan entier, enveloppe et sources ; aucune identité déduite de candidate-1 ou méthode/jour seuls.

La comparaison et son aperçu restent volatils, sans permis restaurable. « Garder » est une décision durable via P4, distincte de fermer l’aperçu sans écrire. Le même fait refusé ne déclenche pas une proposition identique. L’historique utilise les dates des événements canoniques et des références structurées, jamais Goal.modified comme preuve.

## Deux vérités distinctes

Le chemin adopté est un document conditionnel ; une Activity.PLANNED déjà placée est un fait canonique distinct. La révision ne crée, remplace ou supprime aucune activité implicitement. Une douleur retire immédiatement les candidates incompatibles en lecture seule et cela est dit. Une ancienne séance planifiée doit repasser les gardes existantes au lancement ; contre-épreuve hôte ciblée Safety passée.

La page conserve les chapitres/sceau datés du chemin adopté et les preuves C3 actuelles. Seules les candidates C4 fraîches à prescription identique peuvent alimenter un bouton de placement ; une candidate historique brute n’est jamais exécutable. Une nouvelle dose, enveloppe ou source se compare dans la révision, sans transformation silencieuse en chemin adopté.

## Frontières

Aucun changement automatique de cible, échéance ou statut du Goal ; aucun chiffre de dose, chapitre atteint ou progrès inféré d’un texte français. Les critères non évaluables sont dits non calculés. D35 n’active pas un solveur par documentation seule. D36 reste chez Claude : aucun nouvel outil ou contexte IA depuis le chemin privé. Le callback hôte ouvre uniquement un protocole guidé existant ou D35ManualProtocols.supports exact ; le lot C5 manuel complet #291 est qualifié séparément. Un protocole sans interface raccordée reste explicitement refusé.

## Raccord de placement distinct autorisé par root

`samePrescription` C7 reste strict et inchangé. `HeldPathPlacement.review` authentifie le C4 frais par replay/critique, vérifie le pack adopté, le registre et tous les faits métier, puis rend uniquement des instances fraîches dont prescription/méthode/preuves restent exactes. La date civile d’enveloppe et les textes explicatifs dérivés peuvent différer, jamais les doses/charges/instructions/limites typées. Aucun remplacement de texte français ne décide l’éligibilité. Le choix réel date/heure reste le geste P4 placement ; demain seul ne constitue pas une fausse révision de chemin.

`PathMethods.placementBlockers(candidate,facts,startAt)` est ajouté par c4_methods ; PathPlacement le rejoue après résolution de la date réelle et avant WeekAdoption, avec plafonds C5 par jour/position et activités canoniques PLANNED. Un budget en minutes ne suffit pas. Les contre-épreuves lendemain, douleur/dose/source et deux placements/plafond futur sont obligatoires pour ce raccord.

## Reconfirmation après usage normal

`PathDecision.RECONFIRM_CURRENT` est distinct d’ADOPT et de KEEP_CURRENT. Le helper HeldPathReconfirmation exige C7 STABLE, faits hors nouvelles activités réellement observées inchangés, même prescription/méthode/preuves/chapitres et replay C4 sûr. Après aperçu puis validation P4 seulement, la baseline peut être renouvelée avec les faits frais ; aucune progression n’est annoncée. Si une activité isolée modifie réellement le C4 malgré STABLE, le parcours contrôleur doit d’abord le reproduire puis déclencher une vraie proposition sourcée, sans relâchement de l’identité.

## Raccords C6 autonomes en parallèle

Le callback manuel minimal MainActivity est gelé en 489638785 pour le lot C5, sans hôte C7. Les sources consultables utilisent les dépendances autonomes 85daf4316, 99c5fb699 et 066c93c85 ; le retour d’onglet corrigé 47fdf8cee conserve seulement l’état UI dans SaveableStateProvider, aucune ancienne projection. Ces changements restent identiques dans cette branche pour éviter toute réintroduction lors de l’assemblage.

Tous les prochains Gradle emploient `flock /tmp/experience2027-gradle.lock` autour de la commande complète ; aucun run concurrent par simple accord de créneau.

## Réception ciblée

Candidat distant vérifié avant qualification : 2464e4f75cd2bffc4a6992ac12adb3ae21c4b6e4, déjà fusionné dans le lot. Les détails de commandes, XML, rouges explicatifs et réserves sont dans HOST-PROBES.md et qualification.json. Revue indépendante s25_packaging positive (lecture seule) sur les quatre premiers parcours ; les deux points supplémentaires de c4_composer ont donné un aperçu C7 documentaire sans callback d’exécution et un reçu isolé après commit, tous deux couverts par les cinq parcours hôte finaux. Aucun déplacement de convergence ou merge main par ce sous-agent.
