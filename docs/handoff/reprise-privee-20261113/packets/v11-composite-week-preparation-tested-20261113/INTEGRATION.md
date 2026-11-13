# Horloge réelle et semaine proposée

Deux sources Core possédées + un parcours de huit cas. WeekActions transmet world.now comme horloge des faits et propose seulement dans la prochaine semaine civile. SportPlanner conserve sa signature historique et son plan$default ; un overload avec proposalFromAt obligatoire borne les seuls débuts candidats. Aucun nouvel allocateur, quota, tri, schéma ni écriture automatique.

Cas causal avant : repos du dimanche appliqué au lundi suivant ; performance datée dimanche +60s et ligne future dans un PARTIAL utilisées pour prescrire parce que nowAt était avancé au lundi. Le rouge exact conserve trois échecs. Correction : l’horizon de parcours couvre aujourd’hui jusqu’à la fin de la semaine proposée, sans déplacer l’horloge d’observation ; les candidats antérieurs au début de proposition restent exclus.

Input canonique demeure la précondition : aucune validation parent depuis world.programs, liste potentiellement filtrée. Tests parent suspendu/orphelin depuis SportJournalSnapshot, et copie modèle aux listes raw goals/programs vides mais Input inchangé. Programme vraiment adopté avec heldPath et six cibles conservés. Intentions anciennes sans crédit ni rattrapage ; semaine de sept jours civils /167h au DST.

Qualification pure : Main de référence déjà compilé de trois modules (/tmp/v11-ui-pure-main-validation-20261113), puis cinq sources overlays recompilées, puis ces mêmes sources avec les tests sélectionnés. Les trois sources support exactes Engine/CoachRecovery Temporal248 et V11GeneralMethods Matériel81 sont copiées dans validation/green ; seules les trois lignes FILES.txt sont le delta de publication. Ne pas remplacer les autres Main par les underlays.

Tests acquis inchangés. La première compilation élargie manquait WeeklyBudgetPlannerAdapter ; le premier run117 manquait la ressource sportplanner-decisions-d22c283a.txt. Harnais corrigé sans modifier assertion ni source acquise. run-compiled-tests.sh rejoue les bytecodes fraîchement compilés avec la ressource exacte capturée. Pas de qualification SDK/app/data-local, ni tests domain-model/content.
