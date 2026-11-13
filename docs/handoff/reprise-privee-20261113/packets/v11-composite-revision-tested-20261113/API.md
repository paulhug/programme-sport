# CompositeTargetRevision — revue pure, à confirmer

`prepare(pack, heads, goalId, Selection(sheetGoal, targetIndex), absoluteTarget, now, zone): Review`

`replay(review, pack, currentHeads, now, zone): Review`

Les heads sont les vraies têtes canoniques, tombstones compris. Sélectionner l’objectif exact retourné par ProgramSheet.parse(goal.name, civilToday, pack.exercises), puis son palier existant. Les unités sont celles de la fiche. Un delta ne devient pas une cible absolue. Les cibles inconnues demandent une clarification/formulaire. Les écritures dont le jeton ne se démontre pas sans ambiguïté sont refusées, notamment conversions implicites de durée/allure.

Review expose sourceGoal/sourceHead/sourceRevision/sourceFingerprint, before/after, revisedPhrase, configuration, project et factsFr. La préparation ne retourne aucun Goal prêt à écrire et conserve le document historique dans sourceGoal. Après confirmation P4 et replay, Root reste propriétaire du CAS et de la capture du nouveau PathProject avec HeldPathCodec et HeldPathDecision existants, puis du Goal.copy(name=revisedPhrase, ambitionConfiguration=configuration, modified=confirmedAt, heldPath=newHeld). Les identités et autres propriétés proviennent de sourceGoal, jamais de AmbitionAdoption.goal (qui créerait une identité depuis une nouvelle phrase). Les IDs de référence de la capture sont gérés par le chemin transactionnel existant. Aucune activité ni réalisation n’est modifiée.
