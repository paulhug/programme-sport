# Séances prévues non renseignées — lecture sans écriture

`PlannedSessionFollowUp.read(pack, snapshot: SportJournalSnapshot, now, horizonDays=7): Reading` conserve les vraies références canoniques. L’adaptateur `read(pack, facts: UserTrajectoryFacts, now, horizonDays=7)` ne fabrique aucun ID de révision quand les têtes ne sont pas disponibles.

Reading.intentions contient Activity intacte, source, date civile/fuseau source et originPlanId exact. `next` est une vraie SportPlanner.ProposedSession recalculée depuis les faits, pas une ancienne prescription déplacée. `alreadyPlanned` indique les vraies intentions futures de la même famille moteur. Les raisons nomment l’absence de réalisation renseignée sans la convertir en échec ou en inactivité. Une seule prochaine proposition normale : quatorze dates anciennes ne multiplient aucune dose.

La famille on-demand normalise seulement le format de génération existant on-demand-{SessionKind}-{reviewClock}. Les autres identités restent exactes. SportPlanner ne propose pas automatiquement une deuxième recette future adoptée qui sert déjà l’objectif (Coach.serves), mais ne lui attribue aucun réalisé, niveau ou succès. Les réservations et budgets restent actifs.

Les intentions restent intégralement dans le journal ; aucun ABANDONED, déplacement, suppression ou calendrier nouveau n’est écrit. Une confirmation doit passer par l’aperçu actuel puis P4 existant. Le patch WeekReview ouvre AdoptWeek : il annonce un nouvel aperçu des propositions actuelles, pas l’adoption aveugle de l’ancienne ligne ou du widget. Les sources/contraintes sont relues par le backend à cet instant.

PlannedActivityRelocation rejoue maintenant la fatigue sur tous les faits d’entraînement admissibles, partiels compris. Les contrôles de prérequis reçoivent toujours seulement les activités complètes : une réalisation partielle ne devient pas une référence complète.
