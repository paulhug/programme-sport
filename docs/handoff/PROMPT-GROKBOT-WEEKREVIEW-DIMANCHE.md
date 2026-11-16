Mission GrokBot (repo paulhug/programme-sport) — revue de semaine du dimanche soir.

Ta relance complète est validée. Tes correctifs Extérieur (504ffa4fe) et Ambition (4f000f801) sont fusionnés.

Décision de Claude, qui tranche ton « décision produit » : le dimanche soir est le moment naturel pour préparer la semaine qui vient. La revue de semaine doit donc toujours proposer « Préparer la semaine proposée », et cette préparation doit viser la semaine suivante quand la semaine en cours n'a plus de jour planifiable.

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/weekreview-dimanche. Publie au moins toutes les 30 minutes dans docs/handoff/HELPER-WEEKREVIEW-DIMANCHE.md. Pousse sur cette branche et sur aucune autre.

À faire :
1. Reproduis l'échec de WeekReviewJourneyTest#copilotAdoptionOpensTheCanonicalPlannedActivityAndItsStartPreview un dimanche soir, sans modifier le test : exécute-le maintenant si c'est encore dimanche soir, sinon trace le calcul de période avec un horodatage de dimanche 22 h dans un test temporaire jamais commité.
2. Trouve où la proposition devient vide ou n'est plus offerte : SelfModel.sundayChapter (période de proposition), WeekActions.prepare (start = max(now, periodFrom), horizon, require(activities.isNotEmpty())) ou l'entrée « Revue de la semaine » de l'écran.
3. Corrige le code produit : quand il ne reste plus de jour planifiable dans la semaine en cours, la proposition et la préparation portent sur la semaine suivante (du lundi au dimanche, dans le fuseau de la personne). Le reste de la semaine en cours n'est jamais rempli rétroactivement.
4. Vérifie : WeekReviewJourneyTest (toute la classe) et les classes voisines WeekActions*, SundayChapter*, SelfModel*, Assistant*Week*, CapabilityCatalog*, chacune avec TZ=UTC.

Code produit uniquement, aucun test modifié, mêmes interdits que d'habitude :
- pas de stockage chiffré, de schéma, de sauvegarde, de permission ni de signature ;
- aucun fichier épinglé par tools/v2/quality ;
- uniquement des données SYNTHETIC.

Préviens quand c'est terminé.

AJOUT (16/11, 1 h 30 UTC) — même famille, la frontière de semaine :
PlanningJournalCourseJourneyTest#explicitCourseChoicePersistsThenCorrectionAndDeletionRestoreBothCourses échoue lundi 16/11 juste après minuit (vert dimanche soir) : « planning-row-done-<id> » introuvable via performScrollTo. Le test crée une activité à 00 h 05 du jour local (Europe/Paris), alors que l'hôte est en TZ=UTC. Vérifie que la semaine affichée, la date de l'activité et le jour courant sont tous calculés dans le fuseau de la personne (Settings.timeZoneId), et non dans le fuseau système. Corrige le produit, pas le test. Relance aussi la CI-like : TZ=UTC et TZ=Europe/Paris.
